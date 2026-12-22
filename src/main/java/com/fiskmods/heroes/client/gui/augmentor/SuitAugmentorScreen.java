package com.fiskmods.heroes.client.gui.augmentor;

import com.fiskmods.heroes.common.augment.Augments;
import com.fiskmods.heroes.common.container.SuitAugmentorMenu;
import com.fiskmods.heroes.common.hero.AttributeEntry;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroAttribute;
import com.fiskmods.heroes.common.hero.TierProtection;
import com.fiskmods.heroes.common.item.SuitUpgradeItem;
import com.fiskmods.heroes.common.item.SuperheroArmorItem;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Original {@code GuiSuitAugmentor}: a button for each augment of the suit in the slot. Holding the mouse on one whose
 * level matches the upgrade spends it: the button swells for 15 ticks, then flips over to the new level.
 */
public class SuitAugmentorScreen extends AbstractContainerScreen<SuitAugmentorMenu> {
    private static final ResourceLocation TEXTURE = new ResourceLocation("fiskheroes", "textures/gui/container/suit_augmentor.png");
    private static final float STEP = 0.06666667f;

    private final Button[] buttons = new Button[Augments.SLOTS];

    public SuitAugmentorScreen(SuitAugmentorMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageHeight = 215;
        inventoryLabelY = imageHeight - 94;
        for (int i = 0; i < buttons.length; i++) {
            buttons[i] = new Button(i, 20 + i * 21, 80);
        }
    }

    @Override
    protected void init() {
        super.init();
        titleLabelX = (imageWidth - font.width(title)) / 2;
        updateButtons();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        updateButtons();
        for (Button button : buttons) {
            button.tick();
        }
    }

    private void updateButtons() {
        ItemStack suit = menu.suit();
        List<Augments.Augment> set = Augments.of(SuperheroArmorItem.getHero(suit));
        for (Button button : buttons) {
            button.augment = button.index < set.size() ? set.get(button.index) : null;
            int applied = Augments.level(Augments.upgrades(suit), button.index);
            button.defaulted = applied == 0;
            button.level = button.augment == null ? 0 : applied + button.augment.min();
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int mouseButton) {
        if (mouseButton == 0) {
            for (Button button : buttons) {
                if (button.augment != null && button.contains(mouseX, mouseY) && !button.upgrading && button.fits()) {
                    button.allocating = true;
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, mouseButton);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
        for (Button button : buttons) {
            if (button.augment != null && button.contains(mouseX, mouseY)) {
                graphics.renderComponentTooltip(font, describe(button), mouseX, mouseY);
            }
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight);
        if (SuperheroArmorItem.getHero(menu.suit()) == null || buttons[0].augment == null) {
            return;
        }
        if (menu.upgrade().getItem() instanceof SuitUpgradeItem) {
            Button selected = null;
            for (Button button : buttons) {
                if (button.augment != null && button.contains(mouseX, mouseY) && button.fits()) {
                    selected = button;
                    RenderSystem.setShaderColor(0.8f, 0.9f, 1.0f, 1.0f);
                    break;
                }
            }
            int max = -1;
            for (Button button : buttons) {
                if (button.augment != null && (selected == null ? button.fits() : button == selected)) {
                    graphics.blit(TEXTURE, leftPos + 16 + button.index * 21, topPos + 89, 0, 215, 8, 16);
                    graphics.blit(TEXTURE, leftPos + 10 + button.index * 21, topPos + 70, 176, 16, 20, 20);
                    max = Math.max(buttons.length - button.index - 1, max);
                }
            }
            if (max >= 0) {
                int width = 23 + max * 21;
                graphics.blit(TEXTURE, leftPos + 19 + 128 - width, topPos + 104, 8, 215, width, 4);
            }
            RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
        }
        RenderSystem.enableBlend();
        for (Button button : buttons) {
            if (button.augment != null) {
                button.draw(graphics, mouseX, mouseY, partialTick);
            }
        }
        RenderSystem.disableBlend();
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderLabels(graphics, mouseX, mouseY);
        Map<Augments.Type, double[]> values = values();
        boolean showDifference = hasShiftDown();
        for (Button button : buttons) {
            if (button.augment == null) {
                continue;
            }
            Augments.Type type = button.augment.type();
            double[] value = values.get(type);
            if (value == null) {
                continue;
            }
            double shown = showDifference ? value[1] : value[0];
            if (shown != 0.0 || showDifference) {
                int x = 11 + button.index / 3 * 79;
                int y = 20 + button.index % 3 * 14;
                graphics.drawString(font, modifier(shown, (int) value[2]), x + 16, y + 3, 0xFFFFFF, false);
                graphics.blit(TEXTURE, x, y, 176 + type.icon % 6 * 12, 36 + type.icon / 6 * 12, 12, 12);
            }
        }
    }

    /** Value, what the upgrades add to it, and the operator of each attribute of the suit in the slot. */
    private Map<Augments.Type, double[]> values() {
        Map<Augments.Type, double[]> values = new EnumMap<>(Augments.Type.class);
        ItemStack suit = menu.suit();
        Hero hero = SuperheroArmorItem.getHero(suit);
        if (hero == null) {
            return values;
        }
        double protection = TierProtection.protection(hero.getTier());
        double augmented = Augments.protection(hero, protection, suit);
        values.put(Augments.Type.DAMAGE_REDUCTION, new double[] {augmented, augmented - protection, 1});
        List<AttributeEntry> base = hero.getBaseAttributes();
        List<AttributeEntry> entries = Augments.augment(hero, base, suit);
        for (Augments.Augment augment : Augments.of(hero)) {
            HeroAttribute attribute = augment.type().attribute();
            if (attribute == null) {
                continue;
            }
            values.put(augment.type(), new double[] {0.0, 0.0, augment.type().defaultOperator});
            for (int i = 0; i < entries.size(); i++) {
                AttributeEntry entry = entries.get(i);
                if (entry.attribute() == attribute) {
                    double before = i < base.size() ? base.get(i).amount() : 0.0;
                    values.put(augment.type(), new double[] {entry.amount(), entry.amount() - before, entry.operation()});
                }
            }
        }
        return values;
    }

    private static Component modifier(double value, int operator) {
        double shown = operator == 1 || operator == 2 ? value * 100.0 : value;
        return Component.translatable("attribute.modifier." + (shown < 0.0 ? "take." : "plus.") + operator,
                ItemStack.ATTRIBUTE_MODIFIER_FORMAT.format(Math.abs(shown)), "");
    }

    private List<Component> describe(Button button) {
        MutableComponent name = Component.translatable(button.augment.type().translationKey).withStyle(ChatFormatting.GOLD);
        if (button.level > 0) {
            name.append(Component.literal(" ").append(Component.translatable("enchantment.level." + button.level))
                    .withStyle(button.defaulted ? ChatFormatting.GRAY : ChatFormatting.GOLD));
        }
        List<Component> lines = new ArrayList<>();
        lines.add(name);
        double[] value = values().get(button.augment.type());
        if (value != null) {
            lines.add(modifier(value[1], (int) value[2]));
        }
        return lines;
    }

    private void play(String sound, float pitch) {
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(
                SoundEvent.createVariableRangeEvent(new ResourceLocation("fiskheroes", sound)), pitch));
    }

    private final class Button {
        private final int index;
        private final int x;
        private final int y;
        private Augments.Augment augment;
        private int level;
        private int animationLevel;
        private float allocation;
        private float previousAllocation;
        private float flip;
        private float previousFlip;
        private boolean allocating;
        private boolean upgrading;
        private boolean defaulted;

        private Button(int index, int x, int y) {
            this.index = index;
            this.x = x;
            this.y = y;
        }

        private boolean contains(double mouseX, double mouseY) {
            double dx = mouseX - leftPos - x;
            double dy = mouseY - topPos - y;
            return dx >= -10 && dx < 11 && dy >= -9 && dy < 9;
        }

        /** The upgrade in the slot is of this augment's next level. */
        private boolean fits() {
            return augment != null && menu.upgrade().getItem() instanceof SuitUpgradeItem item
                    && item.tier == level && level < augment.max();
        }

        private void tick() {
            previousFlip = flip;
            previousAllocation = allocation;
            double mouseX = minecraft.mouseHandler.xpos() * width / minecraft.getWindow().getScreenWidth();
            double mouseY = minecraft.mouseHandler.ypos() * height / minecraft.getWindow().getScreenHeight();
            if (!allocating || !(allocating = contains(mouseX, mouseY) && minecraft.mouseHandler.isLeftPressed() && fits())) {
                allocation = previousAllocation = 0.0f;
            } else if (allocation >= 1.0f) {
                allocation = previousAllocation = 0.0f;
                allocating = false;
                upgrading = true;
                animationLevel = level;
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, index);
                play("block.suitaugmentor.whoosh", 1.0f);
            } else {
                allocation += STEP;
                play("block.suitaugmentor.invest", 0.5f + allocation / 3.0f + (level - 1) / 20.0f);
            }
            if (upgrading) {
                if (flip >= 1.0f) {
                    flip = previousFlip = 0.0f;
                    upgrading = false;
                    play("block.suitaugmentor.unlock", 0.9f + new Random().nextFloat() * 0.2f);
                } else {
                    flip += STEP;
                }
            }
        }

        private void draw(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            boolean selected = contains(mouseX, mouseY);
            boolean highlight = fits();
            PoseStack pose = graphics.pose();
            pose.pushPose();
            pose.translate(leftPos + x, topPos + y, 0.0f);
            if (allocating) {
                float f = Mth.lerp(partialTick, previousAllocation, allocation);
                float scale = 1.0f + f / 5.0f + Mth.sin((float) (f * 20.0f * Math.PI)) / 40.0f;
                pose.scale(scale, scale, 1.0f);
                face(graphics, level, selected, highlight);
            } else if (upgrading) {
                float f = Mth.lerp(partialTick, previousFlip, flip);
                float swell = Mth.sin((float) (f * Math.PI));
                float scale = 1.0f + swell;
                pose.scale(scale, scale * (1.0f - swell * 0.25f), 1.0f);
                pose.translate(0.0f, -5.0f * swell, 20.0f * swell);
                // A coin flip: the old level on the front, the new one on the back
                boolean back = f >= 0.5f;
                pose.mulPose(Axis.YP.rotationDegrees(180.0f * f - (back ? 180.0f : 0.0f)));
                face(graphics, back ? level : animationLevel, selected, highlight);
            } else {
                face(graphics, level, selected, highlight);
            }
            pose.popPose();
        }

        private void face(GuiGraphics graphics, int shownLevel, boolean selected, boolean highlight) {
            PoseStack pose = graphics.pose();
            graphics.blit(TEXTURE, -8, -8, selected && !highlight ? 212 : 196, 16, 16, 16);
            if (!highlight) {
                float shade = selected ? 0.75f : 0.5f;
                RenderSystem.setShaderColor(shade, shade, shade, 1.0f);
            }
            graphics.blit(TEXTURE, -6, -6, 176 + augment.type().icon % 6 * 12, 36 + augment.type().icon / 6 * 12, 12, 12);
            RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, defaulted ? 0.6f : 1.0f);
            if (shownLevel > 0) {
                graphics.blit(TEXTURE, -8, -8, 160 + shownLevel * 16, 0, 16, 16);
                RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
                pose.pushPose();
                pose.translate(0.0f, 0.0f, 1.0f);
                Component number = Component.translatable("enchantment.level." + shownLevel).withStyle(ChatFormatting.BOLD);
                graphics.drawString(font, number, 7 - font.width(number) / 2, 3, defaulted ? 0xC6C6C6 : 0xFFFFFF);
                if (shownLevel >= augment.max()) {
                    Component max = Component.translatable("gui.suit_augmentor.max").withStyle(ChatFormatting.BOLD);
                    graphics.drawString(font, max, -font.width(max) / 2, -14, 0xFFFFFF);
                }
                graphics.flush();
                pose.popPose();
            }
            RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
        }
    }
}

package com.fiskmods.heroes.client.gui;

import com.fiskmods.heroes.common.block.iterator.SuitIteratorMenu;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroRegistry;
import com.mojang.authlib.GameProfile;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import org.joml.Quaternionf;

import java.util.List;
import java.util.UUID;

/** Original {@code GuiSuitIterator}: the variants of the suit in a list, beside a turning figure wearing it. */
public class SuitIteratorScreen extends AbstractContainerScreen<SuitIteratorMenu> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation("fiskheroes", "textures/gui/container/suit_iterator.png");
    private static final EquipmentSlot[] PIECES =
            {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final int LIST_X = 109, LIST_Y = 18, LIST_WIDTH = 52, ROW = 10, ROWS = 7;

    private RemotePlayer wearer;
    private int scroll;

    public SuitIteratorScreen(SuitIteratorMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageHeight = 188;
        inventoryLabelY = imageHeight - 94;
    }

    @Override
    protected void init() {
        super.init();
        titleLabelX = (imageWidth - font.width(title)) / 2;
    }

    private List<Hero> looks() {
        Hero current = menu.look();
        return current == null ? List.of() : HeroRegistry.looks(current);
    }

    private static Component name(Hero look) {
        return Component.translatable(look.isVariant() ? look.getVariantName() : "hero.iteration.default");
    }

    private boolean locked(Hero look) {
        return look.isVanity() && !minecraft.player.getAbilities().instabuild;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight);
        figure(graphics, partialTick);
        List<Hero> looks = looks();
        scroll = Math.max(0, Math.min(scroll, looks.size() - ROWS));
        for (int i = 0; i < Math.min(ROWS, looks.size() - scroll); i++) {
            Hero look = looks.get(scroll + i);
            int x = leftPos + LIST_X;
            int y = topPos + LIST_Y + i * ROW;
            if (look == menu.look()) {
                graphics.fill(x, y, x + LIST_WIDTH, y + ROW, 0x80FFFFFF);
            }
            int colour = look.isVanity() ? (locked(look) ? 0x666666 : 0xFFFF55) : 0xFFFFFF;
            String text = name(look).getString();
            // Long names shrink to the width of the list
            float scale = Math.min(1.0f, (LIST_WIDTH - 2.0f) / Math.max(1, font.width(text)));
            graphics.pose().pushPose();
            graphics.pose().translate(x + 1, y + 1 + (1.0f - scale) * 4.0f, 0.0f);
            graphics.pose().scale(scale, scale, 1.0f);
            graphics.drawString(font, text, 0, 0, colour);
            graphics.pose().popPose();
        }
    }

    private void figure(GuiGraphics graphics, float partialTick) {
        if (menu.look() == null || minecraft.level == null) {
            return;
        }
        if (wearer == null) {
            wearer = new RemotePlayer(minecraft.level, new GameProfile(UUID.randomUUID(), "suit_iterator"));
            wearer.setInvisible(true);
        }
        for (int i = 0; i < 4; i++) {
            var stack = menu.getSlot(i).getItem();
            if (wearer.getItemBySlot(PIECES[i]) != stack) {
                wearer.setItemSlot(PIECES[i], stack);
            }
        }
        wearer.tickCount = minecraft.player.tickCount;
        float turn = (minecraft.player.tickCount + partialTick) * 2.0f;
        wearer.yBodyRot = wearer.yBodyRotO = 180.0f + turn;
        wearer.setYRot(180.0f + turn);
        wearer.yHeadRot = wearer.yHeadRotO = 180.0f + turn;
        Quaternionf pose = new Quaternionf().rotateZ((float) Math.PI).rotateX((float) Math.toRadians(-10.0));
        InventoryScreen.renderEntityInInventory(graphics, leftPos + 80, topPos + 85, 32, pose, null, wearer);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
        int index = row(mouseX, mouseY);
        if (index >= 0 && locked(looks().get(index))) {
            graphics.renderTooltip(font, Component.translatable("gui.suit_iterator.locked.line1")
                    .withStyle(net.minecraft.ChatFormatting.RED), mouseX, mouseY);
        }
    }

    private int row(double mouseX, double mouseY) {
        double x = mouseX - leftPos - LIST_X;
        double y = mouseY - topPos - LIST_Y;
        if (x < 0 || x >= LIST_WIDTH || y < 0 || y >= ROWS * ROW) {
            return -1;
        }
        int index = scroll + (int) (y / ROW);
        return index < looks().size() ? index : -1;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int index = row(mouseX, mouseY);
        if (index >= 0 && !locked(looks().get(index))) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, index);
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f));
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        scroll -= (int) Math.signum(delta);
        return true;
    }
}

package com.fiskmods.heroes.client.gui.fabricator;

import com.fiskmods.heroes.common.block.BlocksItemsModule;
import com.fiskmods.heroes.common.container.FabricatorActionPacket;
import com.fiskmods.heroes.common.container.SuitFabricatorMenu;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroRegistry;
import com.fiskmods.heroes.common.item.SuperheroArmorItem;
import com.fiskmods.heroes.common.network.ModNetwork;
import com.fiskmods.heroes.common.recipe.FabricatorRecipeRegistry;
import com.fiskmods.heroes.common.recipe.SuitFabricatorRecipe;
import com.fiskmods.heroes.common.suitdata.SuitDriveItem;
import com.fiskmods.heroes.common.tileentity.SuitFabricatorBlockEntity;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.joml.Quaternionf;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The original {@code GuiSuitFabricator}. */
public class SuitFabricatorScreen extends AbstractContainerScreen<SuitFabricatorMenu> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation("fiskheroes", "textures/gui/container/suit_fabricator.png");
    private static final EquipmentSlot[] PIECES =
            {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final int BUTTON_X = 92, BUTTON_Y = 73, BUTTON_W = 72, BUTTON_H = 15;

    private RemotePlayer model;
    @Nullable
    private ItemStack hoveredMissing;

    public SuitFabricatorScreen(SuitFabricatorMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = 176;
        this.imageHeight = 182;
        this.inventoryLabelY = imageHeight - 94;
    }

    @Override
    protected void init() {
        super.init();
        FabricatorRecipeRegistry.ensureLoaded();
        titleLabelX = (imageWidth - font.width(title)) / 2;
    }

    private ItemStack drive() {
        return menu.slots.get(SuitFabricatorBlockEntity.DRIVE_SLOT).getItem();
    }

    @Nullable
    private Hero result() {
        ResourceLocation id = SuitFabricatorBlockEntity.selected(drive());
        return id == null ? null : HeroRegistry.get(id);
    }

    @Nullable
    private SuitFabricatorRecipe recipe(@Nullable Hero hero) {
        return hero == null ? null : FabricatorRecipeRegistry.getRecipeForSuit(hero.getId());
    }

    private Map<ResourceLocation, Integer> missing(SuitFabricatorRecipe recipe) {
        Map<ResourceLocation, Integer> owed = new LinkedHashMap<>(recipe.getItemCosts());
        for (int i = 0; i < SuitFabricatorBlockEntity.INPUT_SLOTS; i++) {
            ItemStack stack = menu.slots.get(i).getItem();
            if (!stack.isEmpty()) {
                ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
                owed.computeIfPresent(id, (k, v) -> v > stack.getCount() ? v - stack.getCount() : null);
            }
        }
        return owed;
    }

    private boolean printable() {
        SuitFabricatorRecipe recipe = recipe(result());
        return recipe != null && menu.printTime() == 0 && !menu.hasFinishedOutput()
                && (menu.isCosmic() || !recipe.isCosmic()) && missing(recipe).isEmpty()
                && menu.slots.get(SuitFabricatorBlockEntity.CORE_SLOT).getItem()
                        .is(BlocksItemsModule.SUIT_CORE.get());
    }

    private boolean over(double mouseX, double mouseY, int x, int y, int w, int h) {
        return mouseX >= leftPos + x && mouseX < leftPos + x + w && mouseY >= topPos + y && mouseY < topPos + y + h;
    }

    private void send(FabricatorActionPacket.Action action) {
        ModNetwork.sendToServer(new FabricatorActionPacket(action, menu.getBlockPos(),
                new ResourceLocation("fiskheroes", "none")));
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f));
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && menu.printTime() == 0) {
            if (printable() && over(mouseX, mouseY, BUTTON_X, BUTTON_Y, BUTTON_W, BUTTON_H)) {
                send(FabricatorActionPacket.Action.PRINT);
                return true;
            }
            if (result() != null && over(mouseX, mouseY, 30, 65, 18, 18)) {
                send(FabricatorActionPacket.Action.CYCLE_DRIVE);
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight);
        int time = menu.printTime();
        if (time > 0 || menu.hasFinishedOutput()) {
            int width = time > 0 ? Math.min(110, 110 * time / SuitFabricatorBlockEntity.PRINT_TICKS) : 110;
            graphics.blit(TEXTURE, leftPos + 53, topPos + 60, 0, 182 + (menu.isCosmic() ? 6 : 0), width, 6);
        }
        Hero hero = result();
        SuitFabricatorRecipe recipe = recipe(hero);
        if (hero != null) {
            if (recipe != null && recipe.isCosmic() && !menu.isCosmic()) {
                graphics.blit(TEXTURE, leftPos + 17, topPos + 28, 176, 45, 26, 26);
            } else {
                preview(graphics, hero, partialTick);
            }
        }
        boolean enabled = printable();
        boolean hovered = over(mouseX, mouseY, BUTTON_X, BUTTON_Y, BUTTON_W, BUTTON_H);
        int state = !enabled ? 0 : hovered ? 2 : 1;
        graphics.blit(TEXTURE, leftPos + BUTTON_X, topPos + BUTTON_Y, 176, state * BUTTON_H, BUTTON_W, BUTTON_H);
        Component print = Component.translatable("gui.suit_fabricator.print");
        graphics.drawString(font, print, leftPos + BUTTON_X + (BUTTON_W - font.width(print)) / 2, topPos + BUTTON_Y + 4,
                !enabled ? 9539985 : hovered ? 16777120 : 6842472, false);
    }

    /** The suit of the drive, turning on a figure of the player. */
    private void preview(GuiGraphics graphics, Hero hero, float partialTick) {
        if (model == null) {
            model = new RemotePlayer(minecraft.level, minecraft.player.getGameProfile());
            model.setPos(0, -1000, 0); // too far off for a name tag
        }
        for (EquipmentSlot slot : PIECES) {
            model.setItemSlot(slot, hero.getRequiredSlots().contains(slot)
                    ? SuperheroArmorItem.createSuitPiece(hero, slot) : ItemStack.EMPTY);
        }
        float spin = Mth.wrapDegrees((minecraft.player.tickCount + partialTick) * 2);
        model.yBodyRot = model.yBodyRotO = 180 + spin;
        model.setYRot(180 + spin);
        model.yHeadRot = model.yHeadRotO = 180 + spin;
        model.setXRot(0);
        Quaternionf upright = new Quaternionf().rotateZ(Mth.PI);
        Quaternionf tilt = new Quaternionf().rotateX(10 * Mth.DEG_TO_RAD);
        upright.mul(tilt);
        InventoryScreen.renderEntityInInventory(graphics, leftPos + 30, topPos + 62, 20, upright, tilt, model);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderLabels(graphics, mouseX, mouseY);
        hoveredMissing = null;
        Hero hero = result();
        if (hero == null) {
            return;
        }
        // The chest piece is the button that goes through the drive
        boolean idle = menu.printTime() == 0;
        if (!idle || !over(mouseX, mouseY, 30, 65, 18, 18)) {
            RenderSystem.enableBlend();
            graphics.setColor(1, 1, 1, 0.5f);
        }
        graphics.renderItem(SuperheroArmorItem.createSuitPiece(hero, core(hero)), 31, 66);
        graphics.setColor(1, 1, 1, 1);

        SuitFabricatorRecipe recipe = recipe(hero);
        if (recipe == null) {
            return;
        }
        List<ItemStack> owed = new ArrayList<>();
        missing(recipe).entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).forEach(entry -> {
            ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.get(entry.getKey()));
            for (int left = entry.getValue(); left > 0; left -= 64) {
                owed.add(stack.copyWithCount(Math.min(64, left)));
            }
        });
        for (int i = 0, next = 0; i < SuitFabricatorBlockEntity.INPUT_SLOTS && next < owed.size(); i++) {
            Slot slot = menu.slots.get(i);
            if (!slot.hasItem()) {
                ghost(graphics, owed.get(next++), slot, mouseX, mouseY);
            }
        }
        Slot coreSlot = menu.slots.get(SuitFabricatorBlockEntity.CORE_SLOT);
        if (!coreSlot.hasItem()) {
            ghost(graphics, new ItemStack(BlocksItemsModule.SUIT_CORE.get()), coreSlot, mouseX, mouseY);
        }
    }

    private static EquipmentSlot core(Hero hero) {
        return hero.getRequiredSlots().contains(EquipmentSlot.CHEST) ? EquipmentSlot.CHEST
                : hero.getRequiredSlots().get(0);
    }

    /** What is still needed, shown where it would go. */
    private void ghost(GuiGraphics graphics, ItemStack stack, Slot slot, int mouseX, int mouseY) {
        graphics.fill(slot.x, slot.y, slot.x + 16, slot.y + 16, 0x55FF0000);
        RenderSystem.enableBlend();
        graphics.setColor(1, 1, 1, 0.6f);
        graphics.renderItem(stack, slot.x, slot.y);
        graphics.setColor(1, 1, 1, 1);
        graphics.renderItemDecorations(font, stack, slot.x, slot.y);
        if (over(mouseX, mouseY, slot.x - 1, slot.y - 1, 18, 18)) {
            hoveredMissing = stack;
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        if (hoveredMissing != null) {
            graphics.renderComponentTooltip(font, List.of(hoveredMissing.getHoverName(),
                    Component.translatable("gui.suit_fabricator.missing").withStyle(ChatFormatting.RED)), mouseX, mouseY);
            return;
        }
        renderTooltip(graphics, mouseX, mouseY);
        tooltips(graphics, mouseX, mouseY);
    }

    private void tooltips(GuiGraphics graphics, int mouseX, int mouseY) {
        Hero hero = result();
        SuitFabricatorRecipe recipe = recipe(hero);
        boolean noDrive = drive().isEmpty();
        boolean tooSmall = recipe != null && recipe.isCosmic() && !menu.isCosmic();
        int time = menu.printTime();
        if ((noDrive || tooSmall) && over(mouseX, mouseY, 12, 17, 36, 48)) {
            graphics.renderTooltip(font, font.split(Component.translatable(noDrive ? "gui.suit_fabricator.no_drive"
                    : "gui.suit_fabricator.not_cosmic").withStyle(ChatFormatting.RED), 180), mouseX, mouseY);
        } else if ((time > 0 || menu.hasFinishedOutput()) && over(mouseX, mouseY, 52, 59, 112, 8)) {
            int percent = time > 0 ? Math.min(100, time * 100 / SuitFabricatorBlockEntity.PRINT_TICKS) : 100;
            graphics.renderComponentTooltip(font, List.of(
                    Component.translatable("gui.suit_fabricator." + (time > 0 ? "printing" : "printed")),
                    Component.literal(percent + "%")), mouseX, mouseY);
        } else if (time == 0 && recipe != null && over(mouseX, mouseY, BUTTON_X, BUTTON_Y, BUTTON_W, BUTTON_H)) {
            List<Component> list = new ArrayList<>();
            recipe.getItemCosts().forEach((id, count) -> list.add(Component.literal(count + "x ")
                    .withStyle(ChatFormatting.YELLOW)
                    .append(new ItemStack(BuiltInRegistries.ITEM.get(id)).getHoverName().copy()
                            .withStyle(ChatFormatting.RESET))));
            graphics.renderComponentTooltip(font, list, mouseX, mouseY);
        } else if (time == 0 && hero != null && over(mouseX, mouseY, 30, 65, 18, 18)) {
            graphics.renderComponentTooltip(font, List.of(Component.translatable(hero.getName()),
                    Component.translatable("gui.suit_fabricator.slot",
                            Component.literal(String.valueOf(SuitDriveItem.getIndex(drive()) + 1))
                                    .withStyle(ChatFormatting.WHITE),
                            SuitDriveItem.get(drive()).size()).withStyle(ChatFormatting.GRAY)), mouseX, mouseY);
        }
    }
}

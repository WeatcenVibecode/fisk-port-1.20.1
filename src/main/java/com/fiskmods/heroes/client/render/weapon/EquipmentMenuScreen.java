package com.fiskmods.heroes.client.render.weapon;

import com.fiskmods.heroes.client.ClientKeyBindings;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroHelper;
import com.fiskmods.heroes.common.hero.PrimaryWeapon;
import com.fiskmods.heroes.common.hero.SuitWeapons;
import com.fiskmods.heroes.common.network.HeroKeyBindPacket;
import com.fiskmods.heroes.common.network.ModNetwork;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;

import java.util.List;

/** Original {@code GuiEquipmentMenu}: the ring of a suit's weapons, open while the weapon key is held. */
public class EquipmentMenuScreen extends Screen {
    private static final float INNER = 0.5f;
    private static final float RADIUS = 60;
    private static final float BORDER = 1;

    private final Hero hero;
    private final boolean closeOnRelease;
    private float open;
    private float prevOpen;
    private int selected = -1;

    public EquipmentMenuScreen(Hero hero) {
        this(hero, true);
    }

    /** @param closeOnRelease false for the autotest, which has no key to hold */
    public EquipmentMenuScreen(Hero hero, boolean closeOnRelease) {
        super(Component.translatable("key.equipItem"));
        this.hero = hero;
        this.closeOnRelease = closeOnRelease;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void tick() {
        prevOpen = open;
        open += (1 - open) / 2;
        if (open > 0.999f) {
            open = 1;
        }
        if (minecraft.player == null || HeroHelper.getHero(minecraft.player) != hero) {
            onClose();
            return;
        }
        InputConstants.Key key = ClientKeyBindings.EQUIP_ITEM.getKey();
        if (closeOnRelease && key.getType() == InputConstants.Type.KEYSYM
                && !InputConstants.isKeyDown(minecraft.getWindow().getWindow(), key.getValue())) {
            onClose();
        }
    }

    @Override
    public boolean keyReleased(int keyCode, int scanCode, int modifiers) {
        if (closeOnRelease && ClientKeyBindings.EQUIP_ITEM.matches(keyCode, scanCode)) {
            onClose();
            return true;
        }
        return super.keyReleased(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (closeOnRelease && ClientKeyBindings.EQUIP_ITEM.matchesMouse(button)) {
            onClose();
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && selected >= 0) {
            ModNetwork.sendToServer(new HeroKeyBindPacket(HeroKeyBindPacket.ActionType.EQUIP_SLOT, selected, true));
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f));
            onClose();
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        float progress = Mth.lerp(partialTick, prevOpen, open);
        if (minecraft.player == null || progress <= 0 || prevOpen <= 0) {
            return;
        }
        graphics.fillGradient(0, 0, width, height, (int) (8 * progress) << 24, (int) (64 * progress) << 24);
        List<PrimaryWeapon> weapons = hero.getWeapons();
        ItemStack[] stored = SuitWeapons.equipped(minecraft.player, hero);
        int count = weapons.size();
        int x = width / 2;
        int y = height / 2;
        float step = 360.0f / count * progress;
        float mouse = (mouseAngle(mouseX - x, mouseY - y) + 450) % 360;
        boolean away = (mouseX - x) * (mouseX - x) + (mouseY - y) * (mouseY - y) >= 300;
        selected = -1;
        for (int i = 0; i < count; i++) {
            if (away && mouse >= i * step && mouse < (i + 1) * step) {
                selected = i;
            }
        }

        ring(graphics, x, y, step, count, stored, 0.4f * progress);

        for (int i = 0; i < count; i++) {
            float angle = (float) Math.toRadians(-90 + i * step + (int) (step / 2));
            float outerX = x + Mth.cos(angle) * RADIUS;
            float outerY = y + Mth.sin(angle) * RADIUS;
            boolean available = stored != null && !stored[i].isEmpty();
            ItemStack stack = available ? stored[i] : weapons.get(i).create();
            if (stack.isEmpty()) {
                continue;
            }
            if (i == selected) {
                MutableComponent name = stack.getHoverName().copy();
                if (!available) {
                    name.withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC);
                }
                float side = Mth.clamp(((float) Math.toDegrees(angle) - 70) / 40, 0, 1);
                float textX = outerX - (side * font.width(name) - Mth.cos(angle) * 5);
                float textY = outerY - (font.lineHeight / 2 - Mth.sin(angle) * 5);
                graphics.drawString(font, name, (int) textX, (int) textY,
                        0xFFFFFF | Math.max(4, Math.round(255 * progress)) << 24);
            }
            float shade = available ? 1 : 0.5f;
            graphics.pose().pushPose();
            graphics.pose().translate((outerX - x) * 0.75f + x, (outerY - y) * 0.75f + y, 0);
            graphics.pose().scale(1.5f, 1.5f, 1);
            graphics.setColor(shade, shade, shade, progress * shade);
            graphics.renderItem(stack, -8, -8);
            graphics.flush();
            graphics.setColor(1, 1, 1, 1);
            graphics.pose().popPose();
        }
    }

    /** The segments of the original {@code GuiRadialMenu}, with a gap of even width between neighbours. */
    private void ring(GuiGraphics graphics, int x, int y, float step, int count, ItemStack[] stored, float alpha) {
        graphics.flush();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        Matrix4f matrix = graphics.pose().last().pose();
        BufferBuilder buffer = Tesselator.getInstance().getBuilder();
        buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        float inner = RADIUS * INNER;
        float narrowed = (360 - count * BORDER * 2) / 360;
        float shift = (1 - narrowed) * step / 2;
        for (int i = 0; i < count; i++) {
            int color = i != selected ? 0x202020 : stored != null && !stored[i].isEmpty() ? 0xFFFFFF : 0x747474;
            float start = -90 + i * step;
            for (float j = BORDER; j < step - BORDER; j++) {
                vertex(buffer, matrix, x, y, inner, start + (j + 1) * narrowed + shift, color, alpha);
                vertex(buffer, matrix, x, y, RADIUS, start + j + 1, color, alpha);
                vertex(buffer, matrix, x, y, RADIUS, start + j, color, alpha);
                vertex(buffer, matrix, x, y, inner, start + j * narrowed + shift, color, alpha);
            }
        }
        Tesselator.getInstance().end();
        RenderSystem.enableCull();
    }

    private static void vertex(BufferBuilder buffer, Matrix4f matrix, int x, int y, float radius, float degrees,
                               int color, float alpha) {
        float angle = (float) Math.toRadians(degrees);
        buffer.vertex(matrix, x + Mth.cos(angle) * radius, y + Mth.sin(angle) * radius, 0)
                .color((color >> 16 & 0xFF) / 255.0f, (color >> 8 & 0xFF) / 255.0f, (color & 0xFF) / 255.0f, alpha)
                .endVertex();
    }

    /** Degrees clockwise from the positive x axis, as the screen's y points down. */
    private static float mouseAngle(int dx, int dy) {
        float angle = (float) Math.toDegrees(Math.atan2(dy, dx));
        return angle < 0 ? angle + 360 : angle;
    }
}

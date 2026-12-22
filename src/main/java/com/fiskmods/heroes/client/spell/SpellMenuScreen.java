package com.fiskmods.heroes.client.spell;

import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.spell.Spells;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.StringUtil;
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/** The spell wheel (original {@code GuiSpellMenu} on {@code GuiRadialMenu}): held open, a left click picks. */
public class SpellMenuScreen extends Screen {
    private static final ResourceLocation ICONS = new ResourceLocation("fiskheroes", "textures/gui/icons.png");

    private final KeyMapping key;
    private final List<Spells.Spell> spells;
    private int ticks;
    private int selected = -1;

    SpellMenuScreen(KeyMapping key, List<Spells.Spell> spells) {
        super(Component.translatable("key.spellMenu"));
        this.key = key;
        this.spells = spells;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** Opening a screen lets every mapping go, so the key is read from the keyboard itself. */
    private boolean held() {
        InputConstants.Key bound = key.getKey();
        long window = minecraft.getWindow().getWindow();
        return bound.getType() == InputConstants.Type.MOUSE
                ? GLFW.glfwGetMouseButton(window, bound.getValue()) == GLFW.GLFW_PRESS
                : InputConstants.isKeyDown(window, bound.getValue());
    }

    @Override
    public void tick() {
        ticks++;
        if (!held()) {
            onClose();
        }
    }

    private int cooldown(int i) {
        IHeroData data = HeroDataProvider.get(minecraft.player).orElse(null);
        return data == null ? 0 : data.getInt(spells.get(i).type().cooldownKey());
    }

    private float radius(int i, float partialTick) {
        return Math.max(0.0f, Math.min((ticks + partialTick - i * 4.0f / spells.size()) * 40.0f, 80.0f));
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && selected >= 0 && cooldown(selected) == 0) {
            Spells.Spell spell = spells.get(selected);
            onClose();
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f));
            SpellClient.start(spell);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        int x = width / 2;
        int y = height / 2;
        float slice = 360.0f / spells.size();
        float angle = (float) ((Math.toDegrees(Math.atan2(mouseY - y, mouseX - x)) + 450.0) % 360.0);
        boolean outside = (x - mouseX) * (x - mouseX) + (y - mouseY) * (y - mouseY) >= 300;
        int color = SpellColors.of(minecraft.player, p -> p.colorGeneric, 0xFF8000);
        selected = -1;

        graphics.flush();
        Matrix4f matrix = graphics.pose().last().pose();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder buffer = Tesselator.getInstance().getBuilder();
        buffer.begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
        for (int i = 0; i < spells.size(); i++) {
            boolean hover = outside && angle >= i * slice && angle < (i + 1) * slice;
            if (hover) {
                selected = i;
            }
            float r = radius(i, partialTick);
            int cd = cooldown(i);
            int fill = cd == 0 ? (hover ? color : 0x202020) : 0x515151;
            for (int j = 0; j < (int) Math.ceil(slice); j++) {
                float a = i * slice + j - 90.0f;
                float b = i * slice + Math.min(j + 1.0f, slice) - 90.0f;
                vertex(buffer, matrix, x, y, 0, 0, fill, 0.4f);
                vertex(buffer, matrix, x, y, a, r, fill, 0.4f);
                vertex(buffer, matrix, x, y, b, r, fill, 0.4f);
            }
            if (cd > 0) {
                // The rim of a cooling spell shrinks towards its middle as it gets ready
                float f = Math.min(1.0f, cd / (float) Math.max(1, spells.get(i).cooldown()));
                float offset = slice * (i - (1.0f + f) / 2.0f) + slice - 90.0f;
                for (int j = 0; j < (int) Math.ceil(slice); j++) {
                    float a = offset + f * j;
                    float b = offset + f * Math.min(j + 1.0f, slice);
                    vertex(buffer, matrix, x, y, a, r * 0.95f, 0xFFFFFF, 0.8f);
                    vertex(buffer, matrix, x, y, a, r, 0xFFFFFF, 0.8f);
                    vertex(buffer, matrix, x, y, b, r, 0xFFFFFF, 0.8f);
                    vertex(buffer, matrix, x, y, a, r * 0.95f, 0xFFFFFF, 0.8f);
                    vertex(buffer, matrix, x, y, b, r, 0xFFFFFF, 0.8f);
                    vertex(buffer, matrix, x, y, b, r * 0.95f, 0xFFFFFF, 0.8f);
                }
            }
        }
        Tesselator.getInstance().end();
        RenderSystem.enableCull();

        for (int i = 0; i < spells.size(); i++) {
            float mid = (float) Math.toRadians(i * slice + slice / 2.0f - 90.0f);
            float r = radius(i, partialTick);
            float px = x + (float) Math.cos(mid) * r;
            float py = y + (float) Math.sin(mid) * r;
            int cd = cooldown(i);
            if (i == selected) {
                MutableComponent name = Component.translatable(spells.get(i).type().translationKey());
                if (cd > 0) {
                    name.withStyle(ChatFormatting.GRAY, ChatFormatting.STRIKETHROUGH);
                }
                int nx = (int) px - 4;
                int ny = (int) py;
                if (nx < x) {
                    nx -= font.width(name) - 8;
                }
                if (ny < y) {
                    ny -= 9;
                }
                graphics.drawString(font, name, nx, ny, 0xFFFFFF);
            }
            int ix = (int) ((px - x) * 0.6f + x);
            int iy = (int) ((py - y) * 0.6f + y);
            if (cd > 0) {
                graphics.drawCenteredString(font, ChatFormatting.GRAY + StringUtil.formatTickDuration(cd), ix,
                        iy - font.lineHeight / 2, 0xFFFFFF);
            } else {
                graphics.blit(ICONS, ix - 9, iy - 9, spells.get(i).type().ordinal() * 18, 83, 18, 18, 256, 256);
            }
        }
    }

    private static void vertex(BufferBuilder buffer, Matrix4f matrix, int x, int y, float degrees, float radius,
                               int rgb, float alpha) {
        double rad = Math.toRadians(degrees);
        buffer.vertex(matrix, x + (float) (Math.cos(rad) * radius), y + (float) (Math.sin(rad) * radius), 0.0f)
                .color((rgb >> 16 & 255) / 255.0f, (rgb >> 8 & 255) / 255.0f, (rgb & 255) / 255.0f, alpha).endVertex();
    }
}

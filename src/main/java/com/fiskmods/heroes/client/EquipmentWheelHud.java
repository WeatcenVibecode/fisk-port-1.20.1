package com.fiskmods.heroes.client;

import com.fiskmods.heroes.client.pack.HeroRenderer;
import com.fiskmods.heroes.client.pack.HeroRendererRegistry;
import com.fiskmods.heroes.client.pack.RenderScriptObjects;
import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.fiskmods.heroes.common.hero.modifier.ModifierRegistry;
import com.fiskmods.heroes.common.hero.modifier.combat.CombatHelper;
import com.fiskmods.heroes.common.hero.modifier.combat.EquipmentModifier;
import com.fiskmods.heroes.common.item.weapons.AbstractEnergyGunItem;
import com.fiskmods.heroes.common.item.weapons.BallisticGunItem;
import com.fiskmods.heroes.common.item.weapons.GrapplingGunItem;
import com.fiskmods.heroes.common.hero.HeroHelper;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

/** The utility belt: the gadget wheel while its key is held, the selected gadget otherwise ({@code HudElementUtilityBelt}). */
@Mod.EventBusSubscriber(modid = "fiskheroes", value = Dist.CLIENT)
public final class EquipmentWheelHud {
    private static final ResourceLocation ICONS = new ResourceLocation("fiskheroes", "textures/gui/icons.png");

    private record Slot(String id, int icon, int uses, float charge) {}

    private static float beltTimer, prevBeltTimer;
    private static float scroll, prevScroll;
    private static float[] highlight = new float[0], prevHighlight = new float[0];
    private static int scrollDirection;
    private static List<Slot> slots = List.of();
    private static int selected = -1;
    private static int color;

    private EquipmentWheelHud() {}

    static void scrolled(int direction) {
        scrollDirection = direction;
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END || mc.isPaused()) {
            return;
        }
        prevBeltTimer = beltTimer;
        prevScroll = scroll;
        System.arraycopy(highlight, 0, prevHighlight, 0, highlight.length);

        boolean held = update(mc);
        beltTimer = Mth.clamp(beltTimer + (held ? 0.25f : -0.25f), 0.0f, 1.0f);
        if (slots.isEmpty()) {
            beltTimer = prevBeltTimer = 0;
            return;
        }

        float increment = 360.0f / slots.size();
        if (slots.size() > 1) {
            if (selected == 0 && scrollDirection > 0 && Math.abs(scroll - (slots.size() - 1) * increment) < increment) {
                scroll -= 360;
                prevScroll = scroll;
            } else if (selected == slots.size() - 1 && scroll < increment && scrollDirection < 0) {
                scroll += 360;
                prevScroll = scroll;
            }
        }
        scroll -= (scroll - selected * increment) / 4;
        for (int i = 0; i < highlight.length; i++) {
            highlight[i] -= (highlight[i] - (i == selected ? 1 : 0)) / 4;
        }
    }

    /** Reads the gadgets of the worn suit; returns whether the belt key is held. */
    private static boolean update(Minecraft mc) {
        slots = List.of();
        LocalPlayer player = mc.player;
        Hero hero = player == null ? null : HeroHelper.getHero(player);
        IHeroData data = player == null ? null : HeroDataProvider.get(player).orElse(null);
        if (hero == null || data == null) {
            return false;
        }
        List<Slot> found = new ArrayList<>();
        for (ModifierEntry entry : HeroHelper.getActiveModifiers(hero, HeroHelper.createProxy(player, data))) {
            if (!(ModifierRegistry.get(entry.getBaseId()) instanceof EquipmentModifier modifier)) {
                continue;
            }
            JsonObject equipment = CombatHelper.getObject(entry.getConfig(), "equipment");
            for (String id : modifier.getEquipmentKeys(entry.getConfig())) {
                JsonObject config = CombatHelper.getObject(equipment, id);
                EquipmentModifier.Gadget gadget = EquipmentModifier.Gadget.of(id);
                int uses = data.getRaw(EquipmentModifier.usesKey(id)) == null ? EquipmentModifier.maxUses(id, config)
                        : data.getInt(EquipmentModifier.usesKey(id));
                float charge = 1.0f - data.getInt(EquipmentModifier.gadgetCooldownKey(id))
                        / (float) EquipmentModifier.maxCooldown(id, config);
                found.add(new Slot(id, gadget == null ? 0 : gadget.icon(), uses, Mth.clamp(charge, 0.0f, 1.0f)));
            }
        }
        if (found.isEmpty()) {
            return false;
        }
        slots = found;
        int type = data.getInt(EquipmentModifier.KEY_TYPE);
        selected = type < 0 ? -1 : Math.floorMod(type, found.size());
        if (highlight.length != found.size()) {
            highlight = new float[found.size()];
            prevHighlight = new float[found.size()];
        }
        HeroRenderer renderer = HeroRendererRegistry.get(hero.getId());
        RenderScriptObjects.RenderProperty wheel = renderer == null ? null : renderer.findProperty("fiskheroes:equipment_wheel");
        color = wheel == null ? 0 : wheel.color.rgb;

        return mc.screen == null && hero.getKeyBinds().stream().anyMatch(def -> "UTILITY_BELT".equals(def.id())
                && def.slot() > 0 && def.slot() <= ClientKeyBindings.ABILITY_KEYS.length
                && ClientKeyBindings.ABILITY_KEYS[def.slot() - 1].isDown());
    }

    @SubscribeEvent
    public static void onOverlay(RenderGuiOverlayEvent.Post event) {
        if (!event.getOverlay().id().equals(VanillaGuiOverlay.HOTBAR.id())) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || slots.isEmpty() || highlight.length != slots.size()
                || (selected < 0 && beltTimer <= 0 && prevBeltTimer <= 0)) {
            return;
        }
        Item held = mc.player.getMainHandItem().getItem();
        if (held instanceof AbstractEnergyGunItem || held instanceof BallisticGunItem || held instanceof GrapplingGunItem) {
            return;
        }
        float partial = event.getPartialTick();
        float timer = Mth.lerp(partial, prevBeltTimer, beltTimer);
        GuiGraphics graphics = event.getGuiGraphics();
        int width = mc.getWindow().getGuiScaledWidth();
        int height = mc.getWindow().getGuiScaledHeight();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        if (timer > 0) {
            wheel(graphics, mc.font, width, height, timer, partial);
        }
        if (selected >= 0 && timer < 1) {
            current(graphics, mc.font, width, height, 1 - timer);
        }
        RenderSystem.setShaderColor(1, 1, 1, 1);
    }

    private static void wheel(GuiGraphics graphics, Font font, int width, int height, float timer, float partial) {
        float increment = 360.0f / slots.size();
        float offset = 90 - increment / 2 - Mth.lerp(partial, prevScroll, scroll);
        float radius = 80 * timer;
        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(width / 2, height / 2 + 30, 0);
        pose.mulPose(Axis.XP.rotationDegrees(80));

        graphics.flush();
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        Matrix4f matrix = pose.last().pose();
        BufferBuilder buffer = Tesselator.getInstance().getBuilder();
        buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        for (int i = 0; i < slots.size(); i++) {
            float hl = Mth.lerp(partial, prevHighlight[i], highlight[i]);
            float r = ((color >> 16) & 0xFF) / 255.0f * hl;
            float g = ((color >> 8) & 0xFF) / 255.0f * hl;
            float b = (color & 0xFF) / 255.0f * hl;
            float a = 0.15f + hl * 0.4f;
            for (float f = increment; f > 0; f--) {
                float from = (offset + f + i * increment - 1) * Mth.DEG_TO_RAD;
                float to = (offset + f + i * increment) * Mth.DEG_TO_RAD;
                vertex(buffer, matrix, to, radius * 0.5f, r, g, b, a);
                vertex(buffer, matrix, to, radius, r, g, b, a);
                vertex(buffer, matrix, from, radius, r, g, b, a);
                vertex(buffer, matrix, from, radius * 0.5f, r, g, b, a);
            }
        }
        BufferUploader.drawWithShader(buffer.end());
        RenderSystem.enableCull();

        for (int i = 0; i < slots.size(); i++) {
            Slot slot = slots.get(i);
            float hl = Mth.lerp(partial, prevHighlight[i], highlight[i]);
            float scale = (0.75f + hl * 0.25f) * timer;
            int opacity = Math.round(255 * hl * timer);
            float angle = (offset + (int) (increment / 2) + i * increment) * Mth.DEG_TO_RAD;
            pose.pushPose();
            pose.translate((int) (Mth.cos(angle) * radius * 0.75), (int) (Mth.sin(angle) * radius * 0.75), 0);
            pose.mulPose(Axis.XP.rotationDegrees(-80));
            pose.translate(0, -hl * 4, 300);
            if (opacity > 3) {
                String name = I18n.get("equipment." + slot.id().replace(':', '.') + ".name");
                graphics.drawCenteredString(font, name, 0, 10, 0xFFFFFF | opacity << 24);
            }
            pose.scale(scale, scale, scale);
            pose.pushPose();
            pose.scale(2, 2, 2);
            pose.translate(0, -hl * 5, 0);
            graphics.setColor(1, 1, 1, 0.3f + hl * 0.7f);
            graphics.blit(ICONS, -9, -11, slot.icon() * 18, 65, 18, 18);
            graphics.setColor(1, 1, 1, 1);
            pose.popPose();
            pose.translate(0, 4 - hl * 8, 0);
            bar(graphics, -18, 8, 36, 2, hl * timer, slot.charge());
            if (opacity > 3) {
                String uses = (slot.uses() <= 0 ? ChatFormatting.RED.toString() : "") + slot.uses();
                graphics.drawString(font, uses, 18 - font.width(uses), -2, 0xFFFFFF | opacity << 24);
            }
            pose.popPose();
        }
        pose.popPose();
    }

    private static void current(GuiGraphics graphics, Font font, int width, int height, float alpha) {
        Slot slot = slots.get(selected);
        int opacity = Math.round(255 * alpha);
        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(width / 2, height / 2 + 25, 0);
        graphics.setColor(1, 1, 1, alpha);
        graphics.blit(ICONS, -9, -9, slot.icon() * 18, 65, 18, 18);
        graphics.setColor(1, 1, 1, 1);
        if (opacity > 3) {
            String uses = (slot.uses() <= 0 ? ChatFormatting.RED.toString() : "") + slot.uses();
            graphics.drawString(font, uses, 10 - font.width(uses), 1, 0xFFFFFF | opacity << 24);
        }
        pose.popPose();
        int x = width / 2 - 9;
        int y = height / 2 + 14;
        int a = opacity << 24;
        graphics.fill(x, y, x + 18, y + 2, a);
        graphics.fill(x, y, x + 17, y + 1, a | 0x3F3F3F);
        if (slot.charge() > 0) {
            graphics.fill(x, y, x + (int) (slot.charge() * 17), y + 1, a | 0xFFFFFF);
        }
    }

    private static void bar(GuiGraphics graphics, int x, int y, int width, int height, float alpha, float charge) {
        int a = Math.round(255 * Mth.clamp(alpha, 0.0f, 1.0f)) << 24;
        if (a == 0) {
            return;
        }
        graphics.fill(x, y, x + width, y + height, a);
        if (charge > 0) {
            graphics.fill(x, y, x + (int) (charge * width), y + height, a | 0xFFFFFF);
        }
    }

    private static void vertex(BufferBuilder buffer, Matrix4f matrix, float angle, float radius,
                               float r, float g, float b, float a) {
        buffer.vertex(matrix, Mth.cos(angle) * radius, Mth.sin(angle) * radius, 0).color(r, g, b, a).endVertex();
    }
}

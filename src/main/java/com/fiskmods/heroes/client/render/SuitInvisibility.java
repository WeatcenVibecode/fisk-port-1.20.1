package com.fiskmods.heroes.client.render;

import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroHelper;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

/**
 * How much of a suit shows while its wearer uses invisibility ({@code SHClientUtils.getInvisibility}): nothing at all,
 * except for the Martian Manhunter, who fades and can just be made out while moving.
 */
final class SuitInvisibility {
    private static final String KEY_SEE_MARTIANS = "fiskheroes:penetrate_martian_invis";

    private SuitInvisibility() {
    }

    /** How much of the suit shows: invisibility, and the fade through which a shape shifter changes. */
    static float alpha(Player player) {
        // Original ModelMartianManhunter: gone at the middle of the change, where the other face takes over
        float shifting = HeroDataProvider.get(player).map(data -> data.getFloat("fiskheroes:shape_shift_timer")).orElse(0.0f);
        return invisibility(player) * (shifting > 0.0f ? 1.0f - Mth.sin(shifting * Mth.PI) : 1.0f);
    }

    private static float invisibility(Player player) {
        float timer = HeroDataProvider.get(player).map(data -> data.getFloat("fiskheroes:invisibility_timer")).orElse(0.0f);
        if (timer <= 0.0f) {
            return 1.0f;
        }
        // /seemartians: the viewer makes out anyone invisible
        var viewer = net.minecraft.client.Minecraft.getInstance().player;
        if (viewer != null && HeroDataProvider.get(viewer).map(data -> data.getBoolean(KEY_SEE_MARTIANS)).orElse(false)) {
            return Mth.lerp(timer, 1.0f, 0.4f);
        }
        Hero hero = HeroHelper.getHero(player);
        if (hero == null || !hero.getId().getPath().startsWith("martian_manhunter")) {
            return 0.0f;
        }
        float speed = (float) player.position().subtract(player.xo, player.yo, player.zo).length();
        return Mth.lerp(timer, 1.0f, Mth.clamp(speed / 20.0f, 0.0f, 0.1f));
    }

    /** {@code buffers} with everything drawn into it faded, as the original's {@code glColor} alpha did. */
    static MultiBufferSource faded(MultiBufferSource buffers, float alpha) {
        return type -> new Faded(buffers.getBuffer(type), alpha);
    }

    private record Faded(VertexConsumer delegate, float alpha) implements VertexConsumer {
        @Override
        public VertexConsumer vertex(double x, double y, double z) {
            delegate.vertex(x, y, z);
            return this;
        }

        @Override
        public VertexConsumer color(int r, int g, int b, int a) {
            delegate.color(r, g, b, Math.round(a * alpha));
            return this;
        }

        @Override
        public VertexConsumer uv(float u, float v) {
            delegate.uv(u, v);
            return this;
        }

        @Override
        public VertexConsumer overlayCoords(int u, int v) {
            delegate.overlayCoords(u, v);
            return this;
        }

        @Override
        public VertexConsumer uv2(int u, int v) {
            delegate.uv2(u, v);
            return this;
        }

        @Override
        public VertexConsumer normal(float x, float y, float z) {
            delegate.normal(x, y, z);
            return this;
        }

        @Override
        public void endVertex() {
            delegate.endVertex();
        }

        @Override
        public void defaultColor(int r, int g, int b, int a) {
            delegate.defaultColor(r, g, b, Math.round(a * alpha));
        }

        @Override
        public void unsetDefaultColor() {
            delegate.unsetDefaultColor();
        }
    }
}

package com.fiskmods.heroes.client.particle;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

/** The two particles trailing the original {@code EntityFireBlast}: {@code FLAME_BALL} and {@code BIG_SMOKE}. */
public final class ThrownShotParticles {
    private static final ParticleRenderType FLAMES = sheet(new ResourceLocation("fiskheroes", "textures/particle/particles.png"));
    private static final ParticleRenderType SMOKE = sheet(new ResourceLocation("fiskheroes", "textures/particle/big_smoke.png"));

    private ThrownShotParticles() {
    }

    public static void fireTrail(Entity shot, @Nullable Entity owner, double x, double y, double z) {
        Minecraft mc = Minecraft.getInstance();
        // The first puff sits on the thrower's face; keep it out of their first person view
        if (mc.level == null || shot.tickCount <= 1 && owner == mc.player && mc.options.getCameraType().isFirstPerson()) {
            return;
        }
        var random = mc.level.random;
        for (int i = 0; i < 2; i++) {
            mc.particleEngine.add(new FlameBall(mc.level, x + (random.nextFloat() - 0.5f) * 0.1f,
                    y + (random.nextFloat() - 0.5f) * 0.1f, z + (random.nextFloat() - 0.5f) * 0.1f));
            mc.particleEngine.add(new BigSmoke(mc.level, x + (random.nextFloat() - 0.5f) * 0.1f,
                    y + (random.nextFloat() - 0.5f) * 0.1f, z + (random.nextFloat() - 0.5f) * 0.1f));
        }
    }

    private static ParticleRenderType sheet(ResourceLocation texture) {
        return new ParticleRenderType() {
            @Override
            public void begin(@Nonnull BufferBuilder builder, @Nonnull TextureManager textures) {
                RenderSystem.depthMask(false);
                RenderSystem.enableBlend();
                RenderSystem.defaultBlendFunc();
                RenderSystem.setShader(GameRenderer::getParticleShader);
                RenderSystem.setShaderTexture(0, texture);
                builder.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.PARTICLE);
            }

            @Override
            public void end(@Nonnull Tesselator tesselator) {
                tesselator.end();
                RenderSystem.depthMask(true);
            }

            @Override
            public String toString() {
                return "fiskheroes:" + texture.getPath();
            }
        };
    }

    /** A drifting puff that slows down and dies with its age. */
    private abstract static class Puff extends SingleQuadParticle {
        Puff(ClientLevel level, double x, double y, double z) {
            super(level, x, y, z);
            this.xd = (random.nextFloat() - 0.5f) * 0.2f;
            this.yd = (random.nextFloat() - 0.5f) * 0.2f;
            this.zd = (random.nextFloat() - 0.5f) * 0.2f;
        }

        float life(float partialTick) {
            return Math.min((this.age + partialTick) / this.lifetime, 1.0f);
        }

        @Override
        public void tick() {
            this.xo = this.x;
            this.yo = this.y;
            this.zo = this.z;
            if (++this.age >= this.lifetime) {
                this.remove();
                return;
            }
            this.move(this.xd, this.yd, this.zd);
            this.xd *= 0.96;
            this.yd *= 0.96;
            this.zd *= 0.96;
        }
    }

    private static final class FlameBall extends Puff {
        private final float baseSize;
        private final float u;

        FlameBall(ClientLevel level, double x, double y, double z) {
            super(level, x, y, z);
            this.baseSize = 0.1f * (1.3f + random.nextFloat() * 0.5f);
            this.quadSize = baseSize;
            this.lifetime = (int) (3.0f / (random.nextFloat() * 0.8f + 0.2f)) + 4;
            this.u = (2 + random.nextInt(2)) / 16.0f;
        }

        @Override
        public void render(@Nonnull VertexConsumer buffer, @Nonnull Camera camera, float partialTick) {
            float f = life(partialTick);
            this.alpha = 1.0f - f;
            this.quadSize = baseSize * (1.0f + f * f * 2.0f);
            this.setColor(1.0f, 1.0f - f * f * 0.6f, 1.0f - f * f);
            super.render(buffer, camera, partialTick);
        }

        @Override
        protected int getLightColor(float partialTick) {
            int light = super.getLightColor(partialTick);
            return Math.min((light & 0xFF) + (int) (this.alpha * 510.0f), 240) | (light >> 16 & 0xFF) << 16;
        }

        @Override
        protected float getU0() {
            return u;
        }

        @Override
        protected float getU1() {
            return u + 0.0624375f;
        }

        @Override
        protected float getV0() {
            return 1 / 16.0f;
        }

        @Override
        protected float getV1() {
            return 1 / 16.0f + 0.0624375f;
        }

        @Nonnull
        @Override
        public ParticleRenderType getRenderType() {
            return FLAMES;
        }
    }

    private static final class BigSmoke extends Puff {
        private final float baseSize;
        private int frame;

        BigSmoke(ClientLevel level, double x, double y, double z) {
            super(level, x, y, z);
            this.baseSize = 0.1f * (2.3f + random.nextFloat());
            this.quadSize = baseSize;
            this.lifetime = (int) (5.0f / (random.nextFloat() * 0.8f + 0.2f)) + 4;
        }

        @Override
        public void tick() {
            this.yd += 0.004f;
            super.tick();
        }

        @Override
        public void render(@Nonnull VertexConsumer buffer, @Nonnull Camera camera, float partialTick) {
            float f = life(partialTick);
            this.frame = Math.min((int) (f * 12.0f), 15);
            this.alpha = 1.0f - f;
            this.quadSize = baseSize * (1.0f - f * f * 0.5f);
            float grey = Math.max((1.0f - f * f * 1.2f) * 0.8f, 0.0f);
            this.setColor(grey, grey, grey);
            super.render(buffer, camera, partialTick);
        }

        @Override
        protected float getU0() {
            return (frame % 4) / 4.0f;
        }

        @Override
        protected float getU1() {
            return getU0() + 0.25f;
        }

        @Override
        protected float getV0() {
            return (frame / 4) / 4.0f;
        }

        @Override
        protected float getV1() {
            return getV0() + 0.25f;
        }

        @Nonnull
        @Override
        public ParticleRenderType getRenderType() {
            return SMOKE;
        }
    }
}

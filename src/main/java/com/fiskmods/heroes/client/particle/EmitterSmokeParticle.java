package com.fiskmods.heroes.client.particle;

import com.fiskmods.heroes.FiskHeroesMod;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import javax.annotation.Nullable;

/**
 * The smoke of the original pack emitters: {@code EntitySHMysterioSmokeFX}, {@code EntitySHBigSmokeFX} and
 * {@code EntitySHFlightSmokeFX}. The first two read a 4x4 sheet of twelve frames of their own, the last the vanilla
 * smoke frames.
 */
public final class EmitterSmokeParticle extends SingleQuadParticle {
    private enum Kind {MYSTERIO, BIG, FLIGHT, FLIGHT_SMALL}

    private static ParticleRenderType sheet(String file) {
        ResourceLocation texture = new ResourceLocation(file.startsWith("textures/particle/generic")
                ? "minecraft" : FiskHeroesMod.MOD_ID, file);
        return new ParticleRenderType() {
            @Override
            public void begin(BufferBuilder buffer, TextureManager textures) {
                RenderSystem.setShader(GameRenderer::getParticleShader);
                RenderSystem.setShaderTexture(0, texture);
                RenderSystem.depthMask(false);
                RenderSystem.enableBlend();
                RenderSystem.defaultBlendFunc();
                buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.PARTICLE);
            }

            @Override
            public void end(Tesselator tesselator) {
                tesselator.end();
                RenderSystem.depthMask(true);
            }

            @Override
            public String toString() {
                return "FISKHEROES_" + file;
            }
        };
    }

    private static final ParticleRenderType MYSTERIO_SHEET = sheet("textures/particle/mysterio_smoke.png"),
            BIG_SHEET = sheet("textures/particle/big_smoke.png");
    /** The vanilla smoke frames, a file each. */
    private static final ParticleRenderType[] PLAIN = java.util.stream.IntStream.range(0, 8)
            .mapToObj(i -> sheet("textures/particle/generic_" + i + ".png")).toArray(ParticleRenderType[]::new);

    private final Kind kind;
    private final float baseSize, grey;
    private float u0, v0, u1, v1;

    private EmitterSmokeParticle(ClientLevel level, Kind kind, double x, double y, double z, double mx, double my,
                                 double mz) {
        super(level, x, y, z);
        this.kind = kind;
        xd = mx;
        yd = my;
        zd = mz;
        float size;
        switch (kind) {
            case MYSTERIO -> {
                size = 8.0f + random.nextFloat() * 3.0f;
                lifetime = (int) (18.0f / (random.nextFloat() * 0.2f + 0.8f)) + 4;
                grey = 1.0f - random.nextFloat() * 0.1f;
            }
            case BIG -> {
                size = 2.3f + random.nextFloat();
                lifetime = (int) (5.0f / (random.nextFloat() * 0.8f + 0.2f)) + 4;
                grey = 0.8f;
            }
            default -> {
                size = (1.75f + random.nextFloat() * random.nextFloat() * 0.1f) / (kind == Kind.FLIGHT ? 1 : 1.5f);
                lifetime = (int) (3.0 / (random.nextFloat() * 0.6 + 0.4));
                grey = random.nextFloat() * 0.2f + 0.2f;
            }
        }
        baseSize = 0.1f * size;
        quadSize = baseSize;
        rCol = gCol = bCol = grey;
        setSize(0.2f, 0.2f);
        frame(0);
    }

    /** A particle of the named original type, or null if it is not one of these. */
    @Nullable
    public static EmitterSmokeParticle create(ClientLevel level, String type, double x, double y, double z, double mx,
                                              double my, double mz) {
        Kind kind = switch (type) {
            case "MYSTERIO_SMOKE" -> Kind.MYSTERIO;
            case "BIG_SMOKE" -> Kind.BIG;
            case "SMOKE" -> Kind.FLIGHT;
            case "SMOKE_SMALL" -> Kind.FLIGHT_SMALL;
            default -> null;
        };
        return kind == null ? null : new EmitterSmokeParticle(level, kind, x, y, z, mx, my, mz);
    }

    private void frame(float partialTick) {
        float done = Math.min(1.0f, (age + partialTick) / lifetime);
        if (kind == Kind.MYSTERIO || kind == Kind.BIG) {
            int i = Math.min(11, (int) (done * 12));
            u0 = i % 4 / 4.0f;
            u1 = u0 + 0.25f;
            v0 = i / 4 / 4.0f;
            v1 = v0 + 0.25f;
            alpha = 1.0f - done;
            quadSize = baseSize * (1.0f - done * done * 0.5f);
            if (kind == Kind.BIG) {
                rCol = gCol = bCol = Math.max(0, 1.0f - done * done * 1.2f) * 0.8f;
            }
        } else {
            u0 = v0 = 0;
            u1 = v1 = 1;
            quadSize = baseSize * Mth.clamp((age + partialTick) / lifetime * 32.0f, 0, 1);
        }
    }

    @Override
    public void tick() {
        xo = x;
        yo = y;
        zo = z;
        if (++age >= lifetime) {
            remove();
            return;
        }
        yd += 0.004;
        move(xd, yd, zd);
        boolean plain = kind == Kind.FLIGHT || kind == Kind.FLIGHT_SMALL;
        double drag = plain ? 0.9 : 0.96;
        xd *= drag;
        yd *= drag;
        zd *= drag;
        if (plain) {
            rCol = gCol = bCol = rCol + (0.4f - rCol) / lifetime;
            if (onGround) {
                xd *= 0.7;
                zd *= 0.7;
            }
        }
    }

    @Override
    public void render(com.mojang.blaze3d.vertex.VertexConsumer buffer, Camera camera, float partialTick) {
        frame(partialTick);
        super.render(buffer, camera, partialTick);
    }

    @Override
    public ParticleRenderType getRenderType() {
        return kind == Kind.MYSTERIO ? MYSTERIO_SHEET : kind == Kind.BIG ? BIG_SHEET
                : PLAIN[Mth.clamp(7 - age * 8 / lifetime, 0, 7)];
    }

    @Override
    protected float getU0() {
        return u0;
    }

    @Override
    protected float getU1() {
        return u1;
    }

    @Override
    protected float getV0() {
        return v0;
    }

    @Override
    protected float getV1() {
        return v1;
    }
}

package com.fiskmods.heroes.client.particle;

import com.fiskmods.heroes.FiskHeroesMod;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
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
import java.util.HashMap;
import java.util.Map;

/**
 * The particles of the original pack emitters ({@code EntitySH*FX}), with their sizes, lives, colours and frames. For
 * the coloured ones (energy smoke, firework background) the emitter's "motion" is the colour.
 */
public final class EmitterParticle extends SingleQuadParticle {
    private enum Kind {MYSTERIO, BIG, FLIGHT, FLIGHT_SMALL, CRYO, ENERGY, FIREWORK, FLAME, BLUE_FLAME, FLAME_BALL}

    private static final Map<String, ParticleRenderType> SHEETS = new HashMap<>();

    private static ParticleRenderType sheet(String namespace, String file) {
        return SHEETS.computeIfAbsent(namespace + ':' + file, key -> {
            ResourceLocation texture = new ResourceLocation(namespace, "textures/particle/" + file + ".png");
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
                    return "FISKHEROES_" + key;
                }
            };
        });
    }

    private final Kind kind;
    private final float baseSize;
    /** Which of the two flame ball frames. */
    private final int variant;
    private float u0, v0, u1 = 1, v1 = 1;

    private EmitterParticle(ClientLevel level, Kind kind, double x, double y, double z, double mx, double my,
                            double mz, float scale) {
        super(level, x, y, z);
        this.kind = kind;
        variant = random.nextInt(2);
        xd = mx;
        yd = my;
        zd = mz;
        float size;
        rCol = gCol = bCol = 1;
        switch (kind) {
            case MYSTERIO -> {
                size = 8.0f + random.nextFloat() * 3.0f;
                lifetime = (int) (18.0f / (random.nextFloat() * 0.2f + 0.8f)) + 4;
                rCol = gCol = bCol = 1.0f - random.nextFloat() * 0.1f;
                scale = 1; // the original sets its size anew every frame
            }
            case BIG -> {
                size = 2.3f + random.nextFloat();
                lifetime = (int) (5.0f / (random.nextFloat() * 0.8f + 0.2f)) + 4;
                scale = 1;
            }
            case FLIGHT, FLIGHT_SMALL -> {
                size = (1.75f + random.nextFloat() * random.nextFloat() * 0.1f) / (kind == Kind.FLIGHT ? 1 : 1.5f);
                lifetime = (int) (3.0 / (random.nextFloat() * 0.6 + 0.4));
                rCol = gCol = bCol = random.nextFloat() * 0.2f + 0.2f;
            }
            case CRYO -> {
                size = random.nextFloat() * random.nextFloat() + 1.0f;
                lifetime = (int) (8.0 / (random.nextFloat() * 0.8 + 0.2)) + 2;
                rCol = random.nextFloat() * 0.3f + 0.7f;
                xd += (random.nextDouble() * 2 - 1) * 0.05;
                yd += (random.nextDouble() * 2 - 1) * 0.05;
                zd += (random.nextDouble() * 2 - 1) * 0.05;
            }
            case ENERGY -> {
                size = random.nextFloat() * random.nextFloat() + 1.0f;
                lifetime = (int) (16.0 / (random.nextFloat() * 0.3 + 0.7)) + 2;
                rCol = (float) mx;
                gCol = (float) my;
                bCol = (float) mz;
                xd = yd = zd = 0;
            }
            case FIREWORK -> {
                size = 3.0f;
                lifetime = 6;
                rCol = (float) mx;
                gCol = (float) my;
                bCol = (float) mz;
                xd = yd = zd = 0;
            }
            case FLAME, BLUE_FLAME -> {
                size = (random.nextFloat() * 0.5f + 0.5f) * 2.0f;
                lifetime = kind == Kind.FLAME ? (int) (8.0 / (random.nextFloat() * 0.8 + 0.2)) + 4
                        : (int) (5.0 / (random.nextFloat() * 0.25 + 0.75));
            }
            default -> {
                size = 1.3f + random.nextFloat() * 0.5f;
                lifetime = (int) (3.0f / (random.nextFloat() * 0.8f + 0.2f)) + 4;
            }
        }
        baseSize = 0.1f * size * scale;
        quadSize = baseSize;
        setSize(0.2f, 0.2f);
        frame(0);
    }

    /** A particle of the named original type, or null if it is not one of these. */
    @Nullable
    public static EmitterParticle create(ClientLevel level, String type, double x, double y, double z, double mx,
                                         double my, double mz, float scale) {
        Kind kind = switch (type) {
            case "MYSTERIO_SMOKE" -> Kind.MYSTERIO;
            case "BIG_SMOKE" -> Kind.BIG;
            case "SMOKE" -> Kind.FLIGHT;
            case "SMOKE_SMALL" -> Kind.FLIGHT_SMALL;
            case "CRYO_SMOKE" -> Kind.CRYO;
            case "ENERGY_SMOKE" -> Kind.ENERGY;
            case "FIREWORK_BACKGROUND" -> Kind.FIREWORK;
            case "FLAME" -> Kind.FLAME;
            case "BLUE_FLAME" -> Kind.BLUE_FLAME;
            case "FLAME_BALL" -> Kind.FLAME_BALL;
            default -> null;
        };
        return kind == null ? null : new EmitterParticle(level, kind, x, y, z, mx, my, mz, scale);
    }

    /** Cell {@code index} of a sheet {@code cells} wide and high. */
    private void cell(int index, int cells) {
        u0 = index % cells / (float) cells;
        v0 = index / cells / (float) cells;
        u1 = u0 + 1.0f / cells;
        v1 = v0 + 1.0f / cells;
    }

    private void frame(float partialTick) {
        float done = Math.min(1.0f, (age + partialTick) / lifetime);
        switch (kind) {
            case MYSTERIO, BIG -> {
                cell(Math.min(11, (int) (done * 12)), 4);
                alpha = 1.0f - done;
                quadSize = baseSize * (1.0f - done * done * 0.5f);
                if (kind == Kind.BIG) {
                    rCol = gCol = bCol = Math.max(0, 1.0f - done * done * 1.2f) * 0.8f;
                }
            }
            case FLIGHT, FLIGHT_SMALL, CRYO -> quadSize = baseSize
                    * Mth.clamp((age + partialTick) / lifetime * 32.0f, 0, 1);
            case ENERGY -> alpha = 0.5f - done * 0.2f;
            case FIREWORK -> {
                float t = (age + partialTick - 1.0f) / lifetime;
                quadSize = baseSize * Math.max(0, Mth.sin(t * (float) Math.PI));
                alpha = Mth.clamp(0.8f - t, 0, 1);
            }
            case FLAME, BLUE_FLAME -> {
                quadSize = baseSize * (1.0f - done * done * 0.5f);
                if (kind == Kind.BLUE_FLAME) {
                    cell(0, 16);
                }
            }
            case FLAME_BALL -> {
                cell(18 + variant, 16);
                alpha = 1.0f - done;
                quadSize = baseSize * (1.0f + done * done * 2.0f);
                bCol = 1.0f - done * done;
                gCol = 1.0f - done * done * 0.6f;
            }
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
        double drag = 0.96;
        switch (kind) {
            case MYSTERIO, BIG -> yd += 0.004;
            case FLIGHT, FLIGHT_SMALL, CRYO -> {
                yd += 0.004;
                drag = 0.9;
            }
            case ENERGY -> {
                yd += 0.014 - random.nextFloat() * 0.02;
                drag = 0.9;
            }
            default -> { }
        }
        move(xd, yd, zd);
        xd *= drag;
        yd *= drag;
        zd *= drag;
        if (kind == Kind.FLIGHT || kind == Kind.FLIGHT_SMALL) {
            rCol = gCol = bCol = rCol + (0.4f - rCol) / lifetime;
        }
        if (onGround) {
            xd *= 0.7;
            zd *= 0.7;
        }
    }

    @Override
    public void render(VertexConsumer buffer, Camera camera, float partialTick) {
        frame(partialTick);
        super.render(buffer, camera, partialTick);
    }

    @Override
    protected int getLightColor(float partialTick) {
        return switch (kind) {
            case ENERGY, FIREWORK, FLAME, BLUE_FLAME, FLAME_BALL -> 0xF000F0;
            default -> super.getLightColor(partialTick);
        };
    }

    @Override
    public ParticleRenderType getRenderType() {
        return switch (kind) {
            case MYSTERIO -> sheet(FiskHeroesMod.MOD_ID, "mysterio_smoke");
            case BIG -> sheet(FiskHeroesMod.MOD_ID, "big_smoke");
            case BLUE_FLAME, FLAME_BALL -> sheet(FiskHeroesMod.MOD_ID, "particles");
            case FIREWORK -> sheet("minecraft", "flash");
            case FLAME -> sheet("minecraft", "flame");
            // Vanilla smoke, frames 7 down to 0
            default -> sheet("minecraft", "generic_" + Mth.clamp(7 - age * 8 / lifetime, 0, 7));
        };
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

package com.fiskmods.heroes.client;

import com.fiskmods.heroes.FiskHeroesMod;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterDimensionSpecialEffectsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

/** Original {@code SkyRendererMoon}: a black sky with stars, the sun, and the Earth hanging in the south. */
@Mod.EventBusSubscriber(modid = FiskHeroesMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class MoonSky extends DimensionSpecialEffects {
    private static final ResourceLocation SUN = new ResourceLocation("fiskheroes", "textures/environment/sun.png");
    private static final ResourceLocation EARTH = new ResourceLocation("fiskheroes", "textures/environment/earth.png");

    private MoonSky() {
        super(Float.NaN, false, SkyType.NONE, false, false);
    }

    @SubscribeEvent
    public static void register(RegisterDimensionSpecialEffectsEvent event) {
        event.register(new ResourceLocation("fiskheroes", "moon"), new MoonSky());
        // Original WorldProviderQR: no sky, only a green haze
        event.register(new ResourceLocation("fiskheroes", "quantum_realm"),
                new DimensionSpecialEffects(Float.NaN, false, SkyType.NONE, false, false) {
                    @Override
                    public Vec3 getBrightnessDependentFogColor(Vec3 color, float brightness) {
                        return new Vec3(0.2, 0.5, 0.3);
                    }

                    @Override
                    public boolean isFoggyAt(int x, int y) {
                        return true;
                    }
                });
    }

    @Override
    public Vec3 getBrightnessDependentFogColor(Vec3 color, float brightness) {
        return Vec3.ZERO;
    }

    @Override
    public boolean isFoggyAt(int x, int y) {
        return false;
    }

    @Override
    public boolean renderSky(ClientLevel level, int ticks, float partialTick, PoseStack pose, Camera camera,
                             Matrix4f projection, boolean foggy, Runnable setupFog) {
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        stars(pose);
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);

        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-90.0f));
        pose.mulPose(Axis.XP.rotationDegrees(level.getTimeOfDay(partialTick) * 360.0f));
        RenderSystem.blendFunc(770, 1);
        quad(pose.last().pose(), SUN, 100.0f, 24.0f);
        pose.popPose();

        pose.pushPose();
        // Turn the quad overhead down to the south, 20 degrees above the horizon
        pose.mulPose(Axis.XP.rotationDegrees(70.0f));
        float cycle = (level.getDayTime() + partialTick - 6000.0f) / 24000.0f - 0.5f;
        earth(pose.last().pose(), cycle);
        pose.popPose();

        RenderSystem.disableBlend();
        RenderSystem.depthMask(true);
        return true;
    }

    /**
     * The texture is four strips of 12 pixel rows: the land turning, the night's edge, the clouds and the glow of the
     * air around it.
     */
    private static void earth(Matrix4f matrix, float cycle) {
        float turn = (cycle / 8.0f - cycle) % 1.0f;
        float clouds = (cycle / 8.0f - cycle - cycle / 6.0f) % 1.0f;
        float shadow = (cycle / 8.0f * 2.0f + 1.0f) % 2.0f;
        float width = 0.375f;
        float w = 15.0f;
        RenderSystem.defaultBlendFunc();
        layer(matrix, -w, w, turn, turn + width, 0.0f, 1.0f);
        layer(matrix, -w, w, clouds, clouds + width, 0.5f, 0.8f);
        // Night covers the part of the disc the sun does not reach
        float from = Math.max(1.0f - shadow, 0.0f);
        float to = 1.0f - Math.min(2.0f - shadow, 1.0f);
        layer(matrix, -w + w * to * 2.0f, w - w * from * 2.0f, turn + from * width, turn + width - to * width, 0.25f, 0.9f);
        RenderSystem.blendFunc(770, 1);
        layer(matrix, -w, w, 0.0f, width, 0.75f, 1.0f);
        RenderSystem.defaultBlendFunc();
    }

    /** One strip of the Earth texture between two sides of the disc; {@code u0} is on the left as seen. */
    private static void layer(Matrix4f matrix, float low, float high, float u0, float u1, float v, float alpha) {
        if (high <= low) {
            return;
        }
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, EARTH);
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, alpha);
        BufferBuilder out = Tesselator.getInstance().getBuilder();
        out.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        out.vertex(matrix, low, 100.0f, -15.0f).uv(u1, v).endVertex();
        out.vertex(matrix, high, 100.0f, -15.0f).uv(u0, v).endVertex();
        out.vertex(matrix, high, 100.0f, 15.0f).uv(u0, v + 0.25f).endVertex();
        out.vertex(matrix, low, 100.0f, 15.0f).uv(u1, v + 0.25f).endVertex();
        Tesselator.getInstance().end();
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
    }

    private static void quad(Matrix4f matrix, ResourceLocation texture, float distance, float size) {
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, texture);
        BufferBuilder out = Tesselator.getInstance().getBuilder();
        out.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        out.vertex(matrix, -size, distance, -size).uv(0.0f, 0.0f).endVertex();
        out.vertex(matrix, size, distance, -size).uv(1.0f, 0.0f).endVertex();
        out.vertex(matrix, size, distance, size).uv(1.0f, 1.0f).endVertex();
        out.vertex(matrix, -size, distance, size).uv(0.0f, 1.0f).endVertex();
        Tesselator.getInstance().end();
    }

    private static void stars(PoseStack pose) {
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder out = Tesselator.getInstance().getBuilder();
        out.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        Matrix4f matrix = pose.last().pose();
        RandomSource random = RandomSource.create(10842L);
        for (int i = 0; i < 1500; i++) {
            Vec3 way = new Vec3(random.nextFloat() * 2 - 1, random.nextFloat() * 2 - 1, random.nextFloat() * 2 - 1);
            double length = way.lengthSqr();
            if (length >= 1.0 || length <= 0.01) {
                continue;
            }
            way = way.normalize();
            Vec3 side = way.cross(Math.abs(way.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize();
            Vec3 up = way.cross(side);
            double size = 0.15 + random.nextFloat() * 0.1;
            Vec3 middle = way.scale(100.0);
            for (Vec3 corner : new Vec3[]{middle.subtract(side.scale(size)), middle.subtract(up.scale(size)),
                    middle.add(side.scale(size)), middle.add(up.scale(size))}) {
                out.vertex(matrix, (float) corner.x, (float) corner.y, (float) corner.z).color(255, 255, 255, 220).endVertex();
            }
        }
        RenderSystem.disableCull();
        Tesselator.getInstance().end();
        RenderSystem.enableCull();
    }
}

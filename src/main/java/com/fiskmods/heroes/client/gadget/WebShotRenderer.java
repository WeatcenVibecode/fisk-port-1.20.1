package com.fiskmods.heroes.client.gadget;

import com.fiskmods.heroes.FiskHeroesMod;
import com.fiskmods.heroes.client.pack.HeroRendererRegistry;
import com.fiskmods.heroes.client.render.ClientRenderEntityBridge;
import com.fiskmods.heroes.client.render.effect.EffectRenderUtil;
import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.hero.HeroHelper;
import com.fiskmods.heroes.common.projectile.GadgetEntities;
import com.fiskmods.heroes.common.projectile.WebShotEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/** Original {@code RenderWebProjectile} and {@code RenderStickyWeb}: a shallow cone of web, opening as it lands. */
@Mod.EventBusSubscriber(modid = FiskHeroesMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class WebShotRenderer extends EntityRenderer<WebShotEntity> {
    private static final ResourceLocation SMALL = new ResourceLocation("fiskheroes", "textures/models/web.png");
    private static final ResourceLocation LARGE = new ResourceLocation("fiskheroes", "textures/models/web_24.png");
    /** Corners as (x, y) in units of the width, and their texture coordinates, centre at (0, 0). */
    private static final float[][] QUADS = {
            {-1, 0, 0, .5f}, {0, 0, .5f, .5f}, {0, 1, .5f, 0}, {-1, 1, 0, 0},
            {1, 0, 1, .5f}, {1, 1, 1, 0}, {0, 1, .5f, 0}, {0, 0, .5f, .5f},
            {-1, 0, 0, .5f}, {-1, -1, 0, 1}, {0, -1, .5f, 1}, {0, 0, .5f, .5f},
            {0, -1, .5f, 1}, {1, -1, 1, 1}, {1, 0, 1, .5f}, {0, 0, .5f, .5f}};
    private static final int[] TURNS = {0, 0, 2, 0, 3, 1};

    private WebShotRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(GadgetEntities.WEB_SHOT.get(), WebShotRenderer::new);
    }

    @Override
    public ResourceLocation getTextureLocation(WebShotEntity entity) {
        return SMALL;
    }

    @Override
    public void render(WebShotEntity web, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers,
                       int light) {
        boolean large = web.kind() == WebShotEntity.Kind.STICKY;
        float grapple = Mth.lerp(partialTick, web.prevGrapple, web.grapple);
        float in = Mth.lerp(grapple, 8.0f, -1.5f) / 16.0f;
        float width = Mth.lerp(grapple, 2.0f, large ? 12.0f : 8.0f) / 32.0f;
        float alpha = Mth.clamp(1.0f - (web.tickCount + partialTick - 20.0f) / (web.life() - 20.0f), 0.0f, 1.0f);
        pose.pushPose();
        pose.translate(0.0f, web.getBbHeight() / 2.0f, 0.0f);
        LivingEntity hooked = web.hooked();
        Direction face = web.face();
        if (hooked != null) {
            float body = Mth.rotLerp(partialTick, hooked.yBodyRotO, hooked.yBodyRot) * Mth.DEG_TO_RAD;
            var offset = web.offset();
            float side = hooked.getBbWidth() / 1.5f;
            Vec3 way = new Vec3(offset.x * side, 0.0, offset.z * side).yRot(-body);
            Vec3 at = hooked.getPosition(partialTick).add(way).add(0.0, offset.y, 0.0)
                    .subtract(web.getPosition(partialTick)).subtract(0.0, web.getBbHeight() / 2.0, 0.0);
            pose.translate(at.x, at.y, at.z);
            pose.mulPose(Axis.YP.rotation((float) Math.atan2(way.x, way.z)));
        } else if (face != null) {
            if (face.getStepY() != 0) {
                pose.mulPose(Axis.XP.rotationDegrees(-90.0f * face.getStepY()));
            } else {
                pose.mulPose(Axis.YP.rotationDegrees(90.0f * TURNS[face.get3DDataValue()]));
            }
        } else {
            pose.mulPose(Axis.YP.rotationDegrees(Mth.lerp(partialTick, web.yRotO, web.getYRot()) + 180.0f));
            pose.mulPose(Axis.XP.rotationDegrees(Mth.lerp(partialTick, web.xRotO, web.getXRot())));
        }
        pose.mulPose(Axis.ZP.rotationDegrees(web.getId() * 20 % 360));
        pose.translate(0.0f, 0.0f, -0.05875f);
        VertexConsumer out = buffers.getBuffer(RenderType.entityTranslucent(texture(web, partialTick, large)));
        Matrix4f matrix = pose.last().pose();
        Matrix3f normal = pose.last().normal();
        for (float[] corner : QUADS) {
            boolean centre = corner[0] == 0 && corner[1] == 0;
            out.vertex(matrix, corner[0] * width, corner[1] * width, centre ? 0.0f : in).color(1.0f, 1.0f, 1.0f, alpha)
                    .uv(corner[2], corner[3]).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light)
                    .normal(normal, 0.0f, 0.0f, 1.0f).endVertex();
        }
        pose.popPose();
    }

    /** The shooter's suit may bring its own web textures ({@code fiskheroes:webs}). */
    private static ResourceLocation texture(WebShotEntity web, float partialTick, boolean large) {
        ResourceLocation fallback = large ? LARGE : SMALL;
        if (!(web.getOwner() instanceof LivingEntity shooter)) {
            return fallback;
        }
        var hero = HeroHelper.getHero(shooter);
        var renderer = hero == null ? null : HeroRendererRegistry.get(hero.getId());
        var webs = renderer == null ? null : renderer.findProperty("fiskheroes:webs");
        var data = HeroDataProvider.get(shooter).orElse(null);
        String key = webs == null ? null : large ? webs.textureLarge.baseKey : webs.textureSmall.baseKey;
        if (key == null || data == null) {
            return fallback;
        }
        ResourceLocation texture = EffectRenderUtil.resolveAvailableTexture(renderer,
                ClientRenderEntityBridge.createRenderProxy(shooter, data, partialTick), key);
        return texture != null ? texture : fallback;
    }
}

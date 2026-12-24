package com.fiskmods.heroes.client.gadget;

import com.fiskmods.heroes.FiskHeroesMod;
import com.fiskmods.heroes.common.projectile.GadgetEntities;
import com.fiskmods.heroes.common.projectile.GadgetEntity;
import com.fiskmods.heroes.common.projectile.GadgetType;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Original {@code RenderBatarang, RenderThrowingStar, RenderGrenade, RenderFreezeGrenade, RenderSmokePellet}. */
@Mod.EventBusSubscriber(modid = FiskHeroesMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class GadgetRenderer extends EntityRenderer<GadgetEntity> {
    private static final ResourceLocation LIGHTS = texture("freeze_grenade_lights");

    private final ModelPart[] models = new ModelPart[GadgetType.values().length];

    private GadgetRenderer(EntityRendererProvider.Context context) {
        super(context);
        for (GadgetType type : GadgetType.values()) {
            models[type.ordinal()] = context.bakeLayer(layer(type));
        }
    }

    private static ModelLayerLocation layer(GadgetType type) {
        return new ModelLayerLocation(new ResourceLocation(FiskHeroesMod.MOD_ID, type.id), "main");
    }

    private static ResourceLocation texture(String name) {
        return new ResourceLocation(FiskHeroesMod.MOD_ID, "textures/models/" + name + ".png");
    }

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        for (GadgetType type : GadgetType.values()) {
            event.registerLayerDefinition(layer(type), () -> GadgetModels.create(type));
        }
    }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(GadgetEntities.GADGET.get(), GadgetRenderer::new);
    }

    @Override
    public ResourceLocation getTextureLocation(GadgetEntity entity) {
        return texture(entity.gadget() == GadgetType.BATARANG ? "batarang_bvs" : entity.gadget().id);
    }

    @Override
    public void render(GadgetEntity entity, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers,
                       int light) {
        GadgetType type = entity.gadget();
        float yRot = Mth.rotLerp(partialTick, entity.yRotO, entity.getYRot());
        float xRot = Mth.lerp(partialTick, entity.xRotO, entity.getXRot());
        float age = entity.tickCount + partialTick;
        ModelPart model = models[type.ordinal()];
        pose.pushPose();
        switch (type) {
            case BATARANG, THROWING_STAR -> {
                pose.mulPose(Axis.YP.rotationDegrees(yRot - 90.0f));
                pose.translate(0.0f, 0.1f, 0.0f);
                pose.mulPose(Axis.XP.rotationDegrees(180.0f));
                pose.scale(0.25f, 0.25f, 0.25f);
                float spin = Mth.lerp(partialTick, entity.prevSpin, entity.spin);
                pose.mulPose(Axis.ZP.rotationDegrees(spin * (type == GadgetType.BATARANG ? 32.0f : 64.0f)));
                pose.translate(0.0f, type == GadgetType.BATARANG ? 0.56f : 0.16f, 0.0f);
            }
            case GRENADE -> {
                pose.translate(0.0f, entity.getBbHeight() / 2.0f, 0.0f);
                pose.mulPose(Axis.YP.rotationDegrees(-90.0f));
                pose.mulPose(Axis.YP.rotationDegrees(yRot + Mth.lerp(partialTick, entity.prevSpinY, entity.spinY) * 20.0f));
                pose.mulPose(Axis.ZP.rotationDegrees(xRot + Mth.lerp(partialTick, entity.prevSpinX, entity.spinX) * 20.0f));
                pose.translate(0.0f, 2.8f, 0.0f);
                pose.scale(2.0f, -2.0f, -2.0f);
            }
            case FREEZE_GRENADE, SMOKE_PELLET -> {
                pose.translate(0.0f, entity.getBbHeight() / 2.0f, 0.0f);
                pose.mulPose(Axis.YP.rotationDegrees(-90.0f));
                pose.mulPose(Axis.YP.rotationDegrees(yRot));
                pose.mulPose(Axis.ZP.rotationDegrees(xRot - age * 20.0f));
                if (type == GadgetType.FREEZE_GRENADE) {
                    pose.translate(0.0f, 0.025f, 0.0f);
                    pose.scale(0.5f, -0.5f, -0.5f);
                } else {
                    pose.scale(0.3f, -0.3f, -0.3f);
                }
            }
        }
        VertexConsumer consumer = buffers.getBuffer(RenderType.entityCutoutNoCull(getTextureLocation(entity)));
        if (type == GadgetType.BATARANG) {
            // Original ModelBatarangBvS.render: the edge is half as thick, about its own pivot
            ModelPart edge = model.getChild("batarangEdge1");
            pose.pushPose();
            pose.translate(0.0f, 0.0f, edge.z / 16.0f);
            pose.scale(1.0f, 1.0f, 0.5f);
            pose.translate(0.0f, 0.0f, -edge.z / 16.0f);
            edge.render(pose, consumer, light, OverlayTexture.NO_OVERLAY);
            pose.popPose();
            model.getChild("batarang1").render(pose, consumer, light, OverlayTexture.NO_OVERLAY);
        } else {
            model.render(pose, consumer, light, OverlayTexture.NO_OVERLAY);
        }
        if (type == GadgetType.FREEZE_GRENADE) {
            model.render(pose, buffers.getBuffer(RenderType.entityTranslucentEmissive(LIGHTS)), 15728880, OverlayTexture.NO_OVERLAY);
        }
        pose.popPose();
        super.render(entity, yaw, partialTick, pose, buffers, light);
    }

    /** The smoke pellet by itself, as the smoke bomb arrow carries it. */
    public static net.minecraft.client.model.geom.ModelPart pellet() {
        return GadgetModels.create(com.fiskmods.heroes.common.projectile.GadgetType.SMOKE_PELLET).bakeRoot();
    }
}

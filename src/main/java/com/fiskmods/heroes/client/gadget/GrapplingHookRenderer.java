package com.fiskmods.heroes.client.gadget;

import com.fiskmods.heroes.FiskHeroesMod;
import com.fiskmods.heroes.client.render.WebRopeRenderer;
import com.fiskmods.heroes.common.projectile.GadgetEntities;
import com.fiskmods.heroes.common.projectile.GrapplingHookEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

/** Original {@code RenderGrapplingHook} with {@code ModelGrapplingHook}: the three clawed hook and its grey rope. */
@Mod.EventBusSubscriber(modid = FiskHeroesMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class GrapplingHookRenderer extends EntityRenderer<GrapplingHookEntity> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation("fiskheroes", "textures/models/grappling_hook.png");

    private final ModelPart model = bake();
    private final ModelPart[] claws = {
            model.getChild("claw1"), model.getChild("claw2"), model.getChild("claw3")};

    private GrapplingHookRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(GadgetEntities.GRAPPLING_HOOK.get(), GrapplingHookRenderer::new);
    }

    private static ModelPart bake() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition main = mesh.getRoot();
        main.addOrReplaceChild("shaft", CubeListBuilder.create().texOffs(0, 0).addBox(-0.5f, 0.0f, -0.5f, 1, 5, 1),
                PartPose.ZERO);
        float third = (float) (Math.PI * 2.0 / 3.0);
        float[] turns = {0.0f, third, -third};
        for (int i = 0; i < 3; i++) {
            PartDefinition claw = main.addOrReplaceChild("claw" + (i + 1),
                    CubeListBuilder.create().texOffs(4, 0).addBox(-0.5f, -1.0f, -4.0f, 1, 1, 4),
                    PartPose.offsetAndRotation(0.0f, 1.7f, 0.0f, 0.0f, turns[i], 0.0f));
            claw.addOrReplaceChild("tip1", CubeListBuilder.create().texOffs(0, 8).addBox(-1.0f, 0.0f, 0.0f, 1, 1, 2),
                    PartPose.offsetAndRotation(0.5f, -0.8f, -4.0f, (float) (Math.PI / 6), 0.61086524f,
                            (float) (Math.PI / 6)));
            claw.addOrReplaceChild("tip2", CubeListBuilder.create().texOffs(0, 8).mirror()
                            .addBox(0.0f, 0.0f, 0.0f, 1, 1, 2),
                    PartPose.offsetAndRotation(-0.5f, -0.8f, -4.0f, (float) (Math.PI / 6), -0.61086524f,
                            (float) (-Math.PI / 6)));
        }
        return LayerDefinition.create(mesh, 64, 32).bakeRoot();
    }

    private static ModelPart headModel;

    /** The hook by itself, as the detonator arrow carries it. */
    public static void renderHead(PoseStack pose, MultiBufferSource buffers, int light) {
        if (headModel == null) {
            headModel = bake();
        }
        headModel.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)), light,
                OverlayTexture.NO_OVERLAY);
    }

    @Override
    public ResourceLocation getTextureLocation(GrapplingHookEntity entity) {
        return TEXTURE;
    }

    @Override
    public void render(GrapplingHookEntity hook, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers,
                       int light) {
        Entity end = hook.anchor();
        if (end != null) {
            Vec3 at = hook.getPosition(partialTick);
            Vec3 to = end == hook.getOwner() && end instanceof LivingEntity shooter
                    ? WebRopeRenderer.handPoint(shooter, partialTick, false)
                    : end.getPosition(partialTick).add(0.0, end.getBbHeight() / 2.0, 0.0);
            rope(pose, buffers.getBuffer(RenderType.leash()), to.subtract(at), light);
        }
        float open = 1.0f - Mth.lerp(partialTick, hook.prevGrapple, hook.grapple);
        for (ModelPart claw : claws) {
            claw.xRot = 0.5f + 1.2f * open;
        }
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(Mth.lerp(partialTick, hook.yRotO, hook.getYRot()) - 90.0f));
        pose.mulPose(Axis.ZP.rotationDegrees(Mth.lerp(partialTick, hook.xRotO, hook.getXRot())));
        pose.mulPose(Axis.ZP.rotationDegrees(90.0f));
        pose.mulPose(Axis.YP.rotationDegrees(180.0f));
        pose.translate(0.0f, -0.3125f, 0.0f);
        model.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)), light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }

    /** Twenty four lengths of a square cord a pixel's quarter wide, in two greys. */
    private static void rope(PoseStack pose, VertexConsumer out, Vec3 way, int light) {
        Matrix4f matrix = pose.last().pose();
        Vec3 side = way.cross(new Vec3(0.0, 1.0, 0.0));
        side = (side.lengthSqr() < 1.0e-6 ? new Vec3(1.0, 0.0, 0.0) : side.normalize()).scale(0.015625);
        Vec3 up = side.cross(way).normalize().scale(0.015625);
        for (Vec3 across : new Vec3[]{side, up}) {
            for (int i = 0; i <= 24; i++) {
                Vec3 at = way.scale(i / 24.0);
                float grey = i % 2 == 0 ? 0.2f : 0.25f;
                for (int edge = -1; edge <= 1; edge += 2) {
                    out.vertex(matrix, (float) (at.x + across.x * edge), (float) (at.y + across.y * edge),
                            (float) (at.z + across.z * edge)).color(grey, grey, grey, 1.0f).uv2(light).endVertex();
                }
            }
            // A degenerate step so that the two strips do not join
            Vec3 back = way.add(across);
            out.vertex(matrix, (float) back.x, (float) back.y, (float) back.z).color(0.2f, 0.2f, 0.2f, 1.0f).uv2(light).endVertex();
        }
    }
}

package com.fiskmods.heroes.client.spell;

import com.fiskmods.heroes.FiskHeroesMod;
import com.fiskmods.heroes.common.spell.IllusionDroneEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/** Original {@code RenderIllusionDrone}: fades in out of its cloak, glows, and spits fire while shooting. */
public class IllusionDroneRenderer extends MobRenderer<IllusionDroneEntity, IllusionDroneRenderer.Model> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(FiskHeroesMod.MOD_ID, "textures/entity/illusion_drone.png");
    private static final ResourceLocation LIGHTS =
            new ResourceLocation(FiskHeroesMod.MOD_ID, "textures/entity/illusion_drone_lights.png");

    static final class Model extends HierarchicalModel<IllusionDroneEntity> {
        private final ModelPart root;
        float alpha = 1.0f;

        Model(ModelPart root) {
            super(RenderType::entityTranslucent);
            this.root = root;
        }

        @Override
        public ModelPart root() {
            return root;
        }

        @Override
        public void setupAnim(IllusionDroneEntity drone, float limbSwing, float limbAmount, float age, float yaw, float pitch) {
            float partial = age - drone.tickCount;
            alpha = Mth.clamp((drone.isTargetless() ? 10.0f - (drone.cloakTimer + partial) : age) / 10.0f, 0.0f, 1.0f);
        }

        @Override
        public void renderToBuffer(PoseStack pose, VertexConsumer buffer, int light, int overlay, float r, float g, float b,
                                   float a) {
            root.render(pose, buffer, light, overlay, r, g, b, a * alpha);
        }
    }

    public IllusionDroneRenderer(EntityRendererProvider.Context context) {
        super(context, new Model(context.bakeLayer(IllusionDroneModel.LAYER)), 1.0f);
        addLayer(new RenderLayer<>(this) {
            @Override
            public void render(PoseStack pose, MultiBufferSource buffers, int light, IllusionDroneEntity drone,
                               float limbSwing, float limbAmount, float partialTick, float age, float yaw, float pitch) {
                getParentModel().renderToBuffer(pose, buffers.getBuffer(RenderType.entityTranslucentEmissive(LIGHTS)),
                        LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 1.0f, 1.0f, 1.0f, 1.0f);
                if (drone.isShooting()) {
                    float flash = (drone.tickCount + partialTick) % 2.5f / 2.5f;
                    if (flash > 0.0f) {
                        for (int type = 0; type < IllusionDroneModel.MUZZLES.length; type++) {
                            muzzleFlash(pose, buffers, getParentModel().root(), type, flash);
                        }
                    }
                }
            }
        });
    }

    private static void muzzleFlash(PoseStack pose, MultiBufferSource buffers, ModelPart root, int type, float flash) {
        pose.pushPose();
        ModelPart part = root;
        for (String name : IllusionDroneModel.MUZZLES[type]) {
            part = part.getChild(name);
            part.translateAndRotate(pose);
        }
        float unit = 1.0f / 16.0f;
        pose.mulPose(Axis.XP.rotationDegrees(90.0f));
        pose.translate((type < 2 ? -0.5f : 0.5f) * unit, 0.5f * unit, -((type & 1) == 0 ? 0.25f : 0.75f) * unit);
        float size = unit * (1.0f - flash) * 4.0f;
        float height = flash * 7.0f;
        pose.scale(size, size, size);
        VertexConsumer buffer = buffers.getBuffer(RenderType.entityTranslucentEmissive(TextureAtlas.LOCATION_BLOCKS));
        for (int i = 0; i < 2; i++) {
            TextureAtlasSprite sprite = Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS)
                    .apply(new ResourceLocation("block/fire_" + i));
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(i * 90.0f));
            for (float z : new float[]{-0.3f, 0.3f}) {
                Matrix4f m = pose.last().pose();
                Matrix3f n = pose.last().normal();
                vertex(buffer, m, n, -0.5f, height, z, sprite.getU0(), sprite.getV0());
                vertex(buffer, m, n, -0.5f, 0.0f, z * 0.6f, sprite.getU0(), sprite.getV1());
                vertex(buffer, m, n, 0.5f, 0.0f, z * 0.6f, sprite.getU1(), sprite.getV1());
                vertex(buffer, m, n, 0.5f, height, z, sprite.getU1(), sprite.getV0());
            }
            pose.popPose();
        }
        pose.popPose();
    }

    private static void vertex(VertexConsumer buffer, Matrix4f m, Matrix3f n, float x, float y, float z, float u, float v) {
        buffer.vertex(m, x, y, z).color(1.0f, 1.0f, 1.0f, 1.0f).uv(u, v).overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(LightTexture.FULL_BRIGHT).normal(n, 0.0f, 1.0f, 0.0f).endVertex();
    }

    @Override
    protected void scale(IllusionDroneEntity drone, PoseStack pose, float partialTick) {
        pose.mulPose(Axis.XP.rotationDegrees(Mth.lerp(partialTick, drone.xRotO, drone.getXRot())));
        pose.translate(0.0f, 1.0f, 0.0f);
    }

    @Override
    public ResourceLocation getTextureLocation(IllusionDroneEntity drone) {
        return TEXTURE;
    }
}

package com.fiskmods.heroes.client.render.weapon;

import com.fiskmods.heroes.client.pack.HeroRenderer;
import com.fiskmods.heroes.client.pack.HeroRendererRegistry;
import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroHelper;
import com.fiskmods.heroes.common.quiver.QuiverSync;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

import java.util.Random;

/** Original {@code QuiverRenderer}: the equipped quiver on the back with the arrows left in it. */
final class QuiverLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final ResourceLocation QUIVER = new ResourceLocation("fiskheroes", "textures/heroes/quiver/quiver.png");
    private static final ResourceLocation ARROW = new ResourceLocation("fiskheroes", "textures/heroes/arrow/arrow.png");

    private final ModelPart body;
    private final ModelPart rightArm;
    private final ModelPart leftArm;
    private final ModelPart arrow;

    QuiverLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
        ModelPart root = quiver().bakeRoot();
        body = root.getChild("body");
        rightArm = root.getChild("rightArm");
        leftArm = root.getChild("leftArm");
        arrow = arrow().bakeRoot();
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player,
                       float limbSwing, float limbSwingAmount, float partialTick, float ageInTicks,
                       float netHeadYaw, float headPitch) {
        int packed = player.isInvisible() ? 0
                : HeroDataProvider.get(player).map(data -> data.getInt(QuiverSync.KEY)).orElse(0);
        if (packed == 0) {
            return;
        }
        Hero hero = HeroHelper.getHero(player);
        HeroRenderer renderer = hero == null ? null : HeroRendererRegistry.get(hero.getId());
        ResourceLocation quiverTexture = texture(renderer, (packed & 1 << 30) != 0 ? "quiver_auto" : "quiver", QUIVER);
        ResourceLocation arrowTexture = texture(renderer, "arrow", ARROW);

        PlayerModel<AbstractClientPlayer> model = getParentModel();
        body.copyFrom(model.body);
        rightArm.copyFrom(model.rightArm);
        leftArm.copyFrom(model.leftArm);
        VertexConsumer buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(quiverTexture));
        body.render(pose, buffer, light, OverlayTexture.NO_OVERLAY);
        rightArm.render(pose, buffer, light, OverlayTexture.NO_OVERLAY);
        leftArm.render(pose, buffer, light, OverlayTexture.NO_OVERLAY);

        pose.pushPose();
        body.translateAndRotate(pose);
        body.getChild("quiver").translateAndRotate(pose);
        pose.mulPose(Axis.ZP.rotationDegrees(180));
        buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(arrowTexture));
        Random random = new Random();
        for (int slot = 0; slot < 5; slot++) {
            int amount = packed >> slot * 6 & 63;
            pose.pushPose();
            pose.translate(0.0075f, 0.0f, -0.022f);
            for (int i = 0; i < amount; i++) {
                pose.pushPose();
                random.setSeed((i + 1) * 1000000000);
                pose.translate((random.nextFloat() - 0.5f) / 20, random.nextFloat() / 10 - 0.075f,
                        (random.nextFloat() - 0.5f) / 20);
                random.setSeed(slot * 100000000);
                pose.translate((random.nextFloat() - 0.5f) / 10, 0, (random.nextFloat() - 0.5f) / 10);
                pose.scale(0.7f, 0.7f, 0.7f);
                // The heads stay out of sight inside the quiver, only the shaft and fletching are drawn
                part(pose, buffer, light, "feather1", 0.2f, 0.5f);
                part(pose, buffer, light, "feather2", 0.2f, 0.5f);
                part(pose, buffer, light, "feather3", 0.2f, 0.5f);
                part(pose, buffer, light, "stick", 0.3f, 1.0f);
                pose.popPose();
            }
            pose.popPose();
        }
        pose.popPose();
    }

    /** An arrow part, thinned about its own pivot as the original {@code ModelArrow} did. */
    private void part(PoseStack pose, VertexConsumer buffer, int light, String name, float width, float height) {
        ModelPart part = arrow.getChild(name);
        pose.pushPose();
        pose.translate(part.x / 16, part.y / 16, part.z / 16);
        pose.scale(width, height, width);
        pose.translate(-part.x / 16, -part.y / 16, -part.z / 16);
        part.render(pose, buffer, light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }

    private static ResourceLocation texture(HeroRenderer renderer, String key, ResourceLocation fallback) {
        ResourceLocation texture = renderer == null ? null : renderer.resolveTextureKey(key);
        return texture == null ? fallback : texture;
    }

    private static LayerDefinition quiver() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(16, 16).addBox(-4, 0, -2, 8, 12, 4, new CubeDeformation(0.06f))
                .texOffs(16, 32).addBox(-4, 0, -2, 8, 12, 4, new CubeDeformation(0.56f)), PartPose.ZERO);
        body.addOrReplaceChild("quiver", CubeListBuilder.create().texOffs(0, 0).addBox(-2, 0.5f, -1.5f, 4, 11, 3),
                PartPose.offsetAndRotation(-3.75f, 0, 3.51f, 0, 0, -0.523599f));
        root.addOrReplaceChild("rightArm", CubeListBuilder.create()
                .texOffs(40, 16).addBox(-3, -2, -2, 4, 12, 4, new CubeDeformation(0.035f))
                .texOffs(40, 32).addBox(-3, -2, -2, 4, 12, 4, new CubeDeformation(0.535f)), PartPose.offset(-5, 2, 0));
        root.addOrReplaceChild("leftArm", CubeListBuilder.create()
                .texOffs(32, 48).addBox(-1, -2, -2, 4, 12, 4, new CubeDeformation(0.035f))
                .texOffs(48, 48).addBox(-1, -2, -2, 4, 12, 4, new CubeDeformation(0.535f)), PartPose.offset(5, 2, 0));
        return LayerDefinition.create(mesh, 64, 64);
    }

    private static LayerDefinition arrow() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("stick", CubeListBuilder.create().texOffs(0, 0).addBox(-0.5f, -9, -0.5f, 1, 18, 1),
                PartPose.ZERO);
        float[] yaw = {0, (float) (Math.PI * 2 / 3), (float) (-Math.PI * 2 / 3)};
        for (int i = 0; i < 3; i++) {
            PartDefinition feather = root.addOrReplaceChild("feather" + (i + 1),
                    CubeListBuilder.create().texOffs(4, 24).addBox(0.65f, -0.3f, -0.5f, 3, 7, 1),
                    PartPose.offsetAndRotation(0, 4, 0, 0, yaw[i], 0));
            feather.addOrReplaceChild("top", CubeListBuilder.create().texOffs(4, 15).addBox(-1.6f, -1, -0.5f, 3, 1, 1),
                    PartPose.offsetAndRotation(1.95f, 0.15f, 0, 0, 0, (float) (Math.PI / 9)));
            feather.addOrReplaceChild("outer", CubeListBuilder.create().texOffs(4, 17).addBox(-0.9f, 0, -0.5f, 2, 6, 1),
                    PartPose.offsetAndRotation(2.6f, 0, 0, 0, 0, -0.29670596f));
        }
        return LayerDefinition.create(mesh, 64, 32);
    }
}

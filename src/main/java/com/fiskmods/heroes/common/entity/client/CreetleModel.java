package com.fiskmods.heroes.common.entity.client;

import com.fiskmods.heroes.common.entity.CreetleEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/** Original {@code ModelCreetle}. */
public class CreetleModel extends EntityModel<CreetleEntity> {
    public static final net.minecraft.client.model.geom.ModelLayerLocation LAYER =
            new net.minecraft.client.model.geom.ModelLayerLocation(
                    new net.minecraft.resources.ResourceLocation("fiskheroes", "creetle"), "main");
    private static final float PI = (float) Math.PI;

    private final ModelPart body;
    private final ModelPart shellL;
    private final ModelPart shellR;
    private final ModelPart head;
    private final ModelPart horn;
    private final ModelPart wingL1;
    private final ModelPart wingL2;
    private final ModelPart wingR1;
    private final ModelPart wingR2;
    private final ModelPart legL1;
    private final ModelPart legL2;
    private final ModelPart legL3;
    private final ModelPart legR1;
    private final ModelPart legR2;
    private final ModelPart legR3;

    private float flight;

    public CreetleModel(ModelPart root) {
        body = root.getChild("body");
        shellL = body.getChild("shellL");
        shellR = body.getChild("shellR");
        head = body.getChild("head");
        horn = head.getChild("horn");
        wingL1 = body.getChild("wingL1");
        wingL2 = wingL1.getChild("wingL2");
        wingR1 = body.getChild("wingR1");
        wingR2 = wingR1.getChild("wingR2");
        legL1 = body.getChild("legL1");
        legL2 = body.getChild("legL2");
        legL3 = body.getChild("legL3");
        legR1 = body.getChild("legR1");
        legR2 = body.getChild("legR2");
        legR3 = body.getChild("legR3");
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).mirror(false)
                .addBox(-2.5f, -3.0f, -4.0f, 5.0f, 3.0f, 9.0f), PartPose.offsetAndRotation(0.0f, 22.5f, 0.0f, 0.0f, 0.0f, 0.0f));
        PartDefinition shellL = body.addOrReplaceChild("shellL", CubeListBuilder.create().texOffs(0, 22).mirror(false)
                .addBox(-2.5f, -1.0f, 0.0f, 3.0f, 3.0f, 7.0f), PartPose.offsetAndRotation(2.4f, -2.3f, -1.6f, 0.0872665f, 0.0174533f, 0.0872665f));
        PartDefinition shellR = body.addOrReplaceChild("shellR", CubeListBuilder.create().texOffs(0, 12).mirror(false)
                .addBox(-0.5f, -1.0f, 0.0f, 3.0f, 3.0f, 7.0f), PartPose.offsetAndRotation(-2.4f, -2.3f, -1.6f, 0.0872665f, -0.0174533f, -0.0872665f));
        PartDefinition head = body.addOrReplaceChild("head", CubeListBuilder.create().texOffs(19, 0).mirror(false)
                .addBox(-1.5f, -1.0f, -1.5f, 3.0f, 2.0f, 2.0f), PartPose.offsetAndRotation(0.0f, -1.5f, -4.0f, 0.0f, 0.0f, 0.0f));
        PartDefinition horn = head.addOrReplaceChild("horn", CubeListBuilder.create().texOffs(19, 0).mirror(false)
                .addBox(0.0f, -5.0f, -2.0f, 0.0f, 5.0f, 4.0f), PartPose.offsetAndRotation(0.0f, 0.5f, -1.5f, 0.0f, 0.0f, 0.0f));
        PartDefinition wingL1 = body.addOrReplaceChild("wingL1", CubeListBuilder.create().texOffs(-5, 4).mirror(true)
                .addBox(-3.0f, -0.5f, 0.0f, 4.0f, 0.0f, 5.0f), PartPose.offsetAndRotation(1.9f, -2.5f, -1.3f, 0.0872665f, 0.0f, 0.0872665f));
        PartDefinition wingL2 = wingL1.addOrReplaceChild("wingL2", CubeListBuilder.create().texOffs(-4, 0).mirror(true)
                .addBox(-4.0f, 0.0f, 0.0f, 4.0f, 0.0f, 4.0f), PartPose.offsetAndRotation(1.0f, -0.5f, 5.0f, 0.0f, -1.3089969f, -0.0174533f));
        PartDefinition wingR1 = body.addOrReplaceChild("wingR1", CubeListBuilder.create().texOffs(-5, 4).mirror(false)
                .addBox(-1.0f, -0.5f, 0.0f, 4.0f, 0.0f, 5.0f), PartPose.offsetAndRotation(-1.9f, -2.5f, -1.3f, 0.0872665f, 0.0f, -0.0872665f));
        PartDefinition wingR2 = wingR1.addOrReplaceChild("wingR2", CubeListBuilder.create().texOffs(-4, 0).mirror(false)
                .addBox(0.0f, 0.0f, 0.0f, 4.0f, 0.0f, 4.0f), PartPose.offsetAndRotation(-1.0f, -0.5f, 5.0f, 0.0f, 1.3089969f, 0.0174533f));
        PartDefinition legL1 = body.addOrReplaceChild("legL1", CubeListBuilder.create().texOffs(13, 12).mirror(true)
                .addBox(-1.0f, -0.5f, -0.5f, 7.0f, 1.0f, 1.0f), PartPose.offsetAndRotation(1.5f, -0.5f, 2.0f, 0.0f, -1.134464f, 0.6632251f));
        PartDefinition legL2 = body.addOrReplaceChild("legL2", CubeListBuilder.create().texOffs(13, 14).mirror(true)
                .addBox(-1.0f, -0.5f, -0.5f, 6.0f, 1.0f, 1.0f), PartPose.offsetAndRotation(2.0f, -0.5f, -0.5f, 0.0f, -0.6981317f, 0.4537856f));
        PartDefinition legL3 = body.addOrReplaceChild("legL3", CubeListBuilder.create().texOffs(13, 14).mirror(true)
                .addBox(-1.0f, -0.5f, -0.5f, 6.0f, 1.0f, 1.0f), PartPose.offsetAndRotation(1.5f, -0.5f, -2.0f, 0.0f, 0.8726646f, 0.5235988f));
        PartDefinition legR1 = body.addOrReplaceChild("legR1", CubeListBuilder.create().texOffs(13, 12).mirror(false)
                .addBox(-6.0f, -0.5f, -0.5f, 7.0f, 1.0f, 1.0f), PartPose.offsetAndRotation(-1.5f, -0.5f, 2.0f, 0.0f, 1.134464f, -0.6632251f));
        PartDefinition legR2 = body.addOrReplaceChild("legR2", CubeListBuilder.create().texOffs(13, 14).mirror(false)
                .addBox(-5.0f, -0.5f, -0.5f, 6.0f, 1.0f, 1.0f), PartPose.offsetAndRotation(-2.0f, -0.5f, -0.5f, 0.0f, 0.6981317f, -0.4537856f));
        PartDefinition legR3 = body.addOrReplaceChild("legR3", CubeListBuilder.create().texOffs(13, 14).mirror(false)
                .addBox(-5.0f, -0.5f, -0.5f, 6.0f, 1.0f, 1.0f), PartPose.offsetAndRotation(-1.5f, -0.5f, -2.0f, 0.0f, -0.8726646f, -0.5235988f));
        return LayerDefinition.create(mesh, 32, 32);
    }

    @Override
    public void prepareMobModel(CreetleEntity entity, float swing, float amount, float partialTick) {
        float t = entity.flightProgress(partialTick);
        flight = Mth.sin(t * PI / 2.0f) * Mth.sin(t * PI / 2.0f);
    }

    @Override
    public void setupAnim(CreetleEntity entity, float swing, float amount, float age, float yaw, float pitch) {
        float t = flight;
        float bob = Mth.cos(age * 0.15f) * t;
        body.y = 22.5f + Mth.sin(age * 0.15f) * t;
        body.xRot = bob * 0.05f;
        head.yRot = yaw * Mth.DEG_TO_RAD;
        head.xRot = pitch * Mth.DEG_TO_RAD;

        float f = swing * 2.0f * 0.6662f;
        float a1 = -(Mth.cos(f * 2.0f) * 0.4f + 0.2f) * amount;
        float a2 = -(Mth.cos(f * 2.0f + PI * 3.0f / 4.0f) * 0.4f + 0.2f) * amount;
        float a3 = -(Mth.cos(f * 2.0f + PI * 3.0f / 2.0f) * 0.4f + 0.2f) * amount;
        float b1 = Math.abs(Mth.sin(f) * 0.4f) * amount;
        float b2 = Math.abs(Mth.sin(f + PI * 3.0f / 4.0f) * 0.4f) * amount;
        float b3 = Math.abs(Mth.sin(f + PI * 3.0f / 2.0f) * 0.4f) * amount;
        rotate(legR1, 0.0f, 1.134464f + a1, -0.6632251f + b1);
        rotate(legR2, 0.0f, PI * 2.0f / 9.0f + a2, -0.4537856f + b2);
        rotate(legR3, 0.0f, -0.87266463f + a3, -PI / 6.0f + b3);
        rotate(legL1, 0.0f, -1.134464f - a1, 0.6632251f - b1);
        rotate(legL2, 0.0f, -PI * 2.0f / 9.0f - a2, 0.4537856f - b2);
        rotate(legL3, 0.0f, 0.87266463f - a3, PI / 6.0f - b3);

        if (t > 0.0f) {
            bob = Mth.cos(age * 0.15f + 2.0f) * t;
            float keep = 1.0f - 0.9f * t;
            float back = (0.15f + amount) * t + bob * 0.1f;
            float fold = 0.9f * t;
            for (ModelPart leg : new ModelPart[] {legR1, legR2, legR3}) {
                leg.yRot = leg.yRot * keep + back;
            }
            for (ModelPart leg : new ModelPart[] {legL1, legL2, legL3}) {
                leg.yRot = leg.yRot * keep - back;
                leg.zRot += fold;
            }
            legR1.zRot -= fold;
            legR2.zRot -= fold;
            legR3.zRot -= fold;
        }

        float open = 1.3f * t + bob * 0.1f;
        rotate(shellR, 0.08726646f + open, -PI / 180.0f - 0.2f * t, -0.08726646f - t);
        rotate(shellL, 0.08726646f + open, PI / 180.0f + 0.2f * t, 0.08726646f + t);

        float cubed = t * t * t * t;
        float beat = age * 3.0f;
        float up = (Mth.cos(beat) * 0.4f + 0.6f) * cubed;
        float sweep = (Mth.sin(beat) * 0.6f + 0.2f) * cubed;
        float roll = (-Mth.sin(beat + 1.0f) * 0.3f + 0.3f) * cubed;
        wingR2.yRot = PI * 5.0f / 12.0f * (1.0f - cubed);
        wingL2.yRot = -PI * 5.0f / 12.0f * (1.0f - cubed);
        wingR2.x = -1.0f - cubed;
        wingL2.x = 1.0f + cubed;
        rotate(wingR1, 0.08726646f + up, -sweep, -0.08726646f - roll);
        rotate(wingL1, 0.08726646f + up, sweep, 0.08726646f + roll);
    }

    private static void rotate(ModelPart part, float x, float y, float z) {
        part.xRot = x;
        part.yRot = y;
        part.zRot = z;
    }

    @Override
    public void renderToBuffer(PoseStack pose, VertexConsumer buffer, int light, int overlay, float red, float green,
                               float blue, float alpha) {
        body.render(pose, buffer, light, overlay, red, green, blue, alpha);
    }
}

package com.fiskmods.heroes.client.gadget;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/** Original {@code ModelBatarangBvS, ModelThrowingStar, ModelGrenade, ModelFreezeGrenade, ModelSmokePellet}. */
final class GadgetModels {
    private GadgetModels() {}

    static LayerDefinition create(com.fiskmods.heroes.common.projectile.GadgetType type) {
        return switch (type) {
            case BATARANG -> batarangBvS();
            case THROWING_STAR -> throwingStar();
            case GRENADE -> grenade();
            case FREEZE_GRENADE -> freezeGrenade();
            case SMOKE_PELLET -> smokePellet();
        };
    }

    private static LayerDefinition batarangBvS() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition batarangEdge1 = root.addOrReplaceChild("batarangEdge1", CubeListBuilder.create().mirror(false).texOffs(0, 0).addBox(-0.5f, -1f, -0.5f, 1, 1, 1), PartPose.offset(0f, 0f, 0f));
        PartDefinition batarangEdge16 = batarangEdge1.addOrReplaceChild("batarangEdge16", CubeListBuilder.create().mirror(true).texOffs(0, 2).addBox(-1f, -4f, -0.5f, 1, 4, 1), PartPose.offsetAndRotation(0.5f, 0f, 0f, 0f, 0f, 0.261799f));
        PartDefinition batarangEdge17 = batarangEdge16.addOrReplaceChild("batarangEdge17", CubeListBuilder.create().mirror(true).texOffs(4, 0).addBox(0f, 0f, -0.5f, 5, 1, 1), PartPose.offsetAndRotation(-1f, -4f, 0f, 0f, 0f, -0.959931f));
        PartDefinition batarangEdge18 = batarangEdge17.addOrReplaceChild("batarangEdge18", CubeListBuilder.create().mirror(true).texOffs(4, 2).addBox(0f, 0f, -0.5f, 5, 1, 1), PartPose.offsetAndRotation(5f, 0f, 0f, 0f, 0f, 0.453786f));
        PartDefinition batarangEdge19 = batarangEdge18.addOrReplaceChild("batarangEdge19", CubeListBuilder.create().mirror(true).texOffs(16, 0).addBox(0f, 0f, -0.5f, 9, 1, 1), PartPose.offsetAndRotation(5f, 0f, 0f, 0f, 0f, 0.261799f));
        PartDefinition batarangEdge20 = batarangEdge19.addOrReplaceChild("batarangEdge20", CubeListBuilder.create().mirror(true).texOffs(4, 4).addBox(0f, 0f, -0.5f, 4, 1, 1), PartPose.offsetAndRotation(9f, 0f, 0f, 0f, 0f, 0.890118f));
        PartDefinition batarangEdge21 = batarangEdge20.addOrReplaceChild("batarangEdge21", CubeListBuilder.create().mirror(true).texOffs(4, 6).addBox(-3f, 0f, -0.5f, 3, 1, 1), PartPose.offsetAndRotation(4f, 0f, 0f, 0f, 0f, 0.506146f));
        PartDefinition batarangEdge22 = batarangEdge21.addOrReplaceChild("batarangEdge22", CubeListBuilder.create().mirror(true).texOffs(4, 8).addBox(-4f, 0f, -0.5f, 4, 1, 1), PartPose.offsetAndRotation(-3f, 0f, 0f, 0f, 0f, -0.279253f));
        PartDefinition batarangEdge23 = batarangEdge22.addOrReplaceChild("batarangEdge23", CubeListBuilder.create().mirror(true).texOffs(16, 2).addBox(-5f, 0f, -0.5f, 5, 1, 1), PartPose.offsetAndRotation(-4f, 0f, 0f, 0f, 0f, -0.331613f));
        PartDefinition batarangEdge24 = batarangEdge23.addOrReplaceChild("batarangEdge24", CubeListBuilder.create().mirror(true).texOffs(14, 4).addBox(-5f, 0f, -0.5f, 5, 1, 1), PartPose.offsetAndRotation(-5f, 0f, 0f, 0f, 0f, -0.244346f));
        PartDefinition batarangEdge25 = batarangEdge24.addOrReplaceChild("batarangEdge25", CubeListBuilder.create().mirror(true).texOffs(12, 6).addBox(0f, -1f, -0.5f, 3, 1, 1), PartPose.offsetAndRotation(-5f, 1f, 0f, 0f, 0f, 0.890118f));
        PartDefinition batarangEdge26 = batarangEdge25.addOrReplaceChild("batarangEdge26", CubeListBuilder.create().mirror(true).texOffs(4, 10).addBox(-1f, 0f, -0.5f, 1, 3, 1), PartPose.offsetAndRotation(3f, -1f, 0f, 0f, 0f, -0.593412f));
        PartDefinition batarangEdge27 = batarangEdge26.addOrReplaceChild("batarangEdge27", CubeListBuilder.create().mirror(true).texOffs(0, 7).addBox(-1f, 0f, -0.5f, 1, 7, 1), PartPose.offsetAndRotation(0f, 3f, 0f, 0f, 0f, 0.610865f));
        PartDefinition batarangEdge28 = batarangEdge27.addOrReplaceChild("batarangEdge28", CubeListBuilder.create().mirror(true).texOffs(0, 15).addBox(-3f, -1f, -0.5f, 3, 1, 1), PartPose.offsetAndRotation(0f, 7f, 0f, 0f, 0f, -0.15708f));
        batarangEdge28.addOrReplaceChild("batarangEdge29", CubeListBuilder.create().mirror(true).texOffs(8, 10).addBox(0f, 0f, -0.5f, 1, 2, 1), PartPose.offset(-3f, 0f, 0f));
        PartDefinition batarangEdge2 = batarangEdge1.addOrReplaceChild("batarangEdge2", CubeListBuilder.create().mirror(false).texOffs(0, 2).addBox(0f, -4f, -0.5f, 1, 4, 1), PartPose.offsetAndRotation(-0.5f, 0f, 0f, 0f, 0f, -0.261799f));
        PartDefinition batarangEdge3 = batarangEdge2.addOrReplaceChild("batarangEdge3", CubeListBuilder.create().mirror(false).texOffs(4, 0).addBox(-5f, 0f, -0.5f, 5, 1, 1), PartPose.offsetAndRotation(1f, -4f, 0f, 0f, 0f, 0.959931f));
        PartDefinition batarangEdge4 = batarangEdge3.addOrReplaceChild("batarangEdge4", CubeListBuilder.create().mirror(false).texOffs(4, 2).addBox(-5f, 0f, -0.5f, 5, 1, 1), PartPose.offsetAndRotation(-5f, 0f, 0f, 0f, 0f, -0.453786f));
        PartDefinition batarangEdge5 = batarangEdge4.addOrReplaceChild("batarangEdge5", CubeListBuilder.create().mirror(false).texOffs(16, 0).addBox(-9f, 0f, -0.5f, 9, 1, 1), PartPose.offsetAndRotation(-5f, 0f, 0f, 0f, 0f, -0.261799f));
        PartDefinition batarangEdge6 = batarangEdge5.addOrReplaceChild("batarangEdge6", CubeListBuilder.create().mirror(false).texOffs(4, 4).addBox(-4f, 0f, -0.5f, 4, 1, 1), PartPose.offsetAndRotation(-9f, 0f, 0f, 0f, 0f, -0.890118f));
        PartDefinition batarangEdge7 = batarangEdge6.addOrReplaceChild("batarangEdge7", CubeListBuilder.create().mirror(false).texOffs(4, 6).addBox(0f, 0f, -0.5f, 3, 1, 1), PartPose.offsetAndRotation(-4f, 0f, 0f, 0f, 0f, -0.506146f));
        PartDefinition batarangEdge8 = batarangEdge7.addOrReplaceChild("batarangEdge8", CubeListBuilder.create().mirror(false).texOffs(4, 8).addBox(0f, 0f, -0.5f, 4, 1, 1), PartPose.offsetAndRotation(3f, 0f, 0f, 0f, 0f, 0.279253f));
        PartDefinition batarangEdge9 = batarangEdge8.addOrReplaceChild("batarangEdge9", CubeListBuilder.create().mirror(false).texOffs(16, 2).addBox(0f, 0f, -0.5f, 5, 1, 1), PartPose.offsetAndRotation(4f, 0f, 0f, 0f, 0f, 0.331613f));
        PartDefinition batarangEdge10 = batarangEdge9.addOrReplaceChild("batarangEdge10", CubeListBuilder.create().mirror(false).texOffs(14, 4).addBox(0f, 0f, -0.5f, 5, 1, 1), PartPose.offsetAndRotation(5f, 0f, 0f, 0f, 0f, 0.244346f));
        PartDefinition batarangEdge11 = batarangEdge10.addOrReplaceChild("batarangEdge11", CubeListBuilder.create().mirror(false).texOffs(12, 6).addBox(-3f, -1f, -0.5f, 3, 1, 1), PartPose.offsetAndRotation(5f, 1f, 0f, 0f, 0f, -0.890118f));
        PartDefinition batarangEdge12 = batarangEdge11.addOrReplaceChild("batarangEdge12", CubeListBuilder.create().mirror(false).texOffs(4, 10).addBox(0f, 0f, -0.5f, 1, 3, 1), PartPose.offsetAndRotation(-3f, -1f, 0f, 0f, 0f, 0.593412f));
        PartDefinition batarangEdge13 = batarangEdge12.addOrReplaceChild("batarangEdge13", CubeListBuilder.create().mirror(false).texOffs(0, 7).addBox(0f, 0f, -0.5f, 1, 7, 1), PartPose.offsetAndRotation(0f, 3f, 0f, 0f, 0f, -0.610865f));
        PartDefinition batarangEdge14 = batarangEdge13.addOrReplaceChild("batarangEdge14", CubeListBuilder.create().mirror(false).texOffs(0, 15).addBox(0f, -1f, -0.5f, 3, 1, 1), PartPose.offsetAndRotation(0f, 7f, 0f, 0f, 0f, 0.15708f));
        batarangEdge14.addOrReplaceChild("batarangEdge15", CubeListBuilder.create().mirror(false).texOffs(8, 10).addBox(-1f, 0f, -0.5f, 1, 2, 1), PartPose.offset(3f, 0f, 0f));
        PartDefinition batarang1 = root.addOrReplaceChild("batarang1", CubeListBuilder.create().mirror(false).texOffs(0, 25).addBox(-0.5f, -11f, -0.5f, 1, 11, 1), PartPose.offset(0f, -1.8f, 0f));
        PartDefinition batarang18 = batarang1.addOrReplaceChild("batarang18", CubeListBuilder.create().mirror(true).texOffs(0, 25).addBox(-1f, -3f, -0.5f, 1, 3, 1), PartPose.offsetAndRotation(0.5f, 0f, 0f, 0f, 0f, 0.261799f));
        PartDefinition batarang19 = batarang18.addOrReplaceChild("batarang19", CubeListBuilder.create().mirror(true).texOffs(0, 25).addBox(0f, -2f, -0.5f, 5, 3, 1), PartPose.offsetAndRotation(-1f, -3f, 0f, 0f, 0f, -0.959931f));
        PartDefinition batarang20 = batarang19.addOrReplaceChild("batarang20", CubeListBuilder.create().mirror(true).texOffs(0, 25).addBox(0f, 0f, -0.5f, 5, 1, 1), PartPose.offsetAndRotation(5f, 0f, 0f, 0f, 0f, 0.453786f));
        PartDefinition batarang21 = batarang20.addOrReplaceChild("batarang21", CubeListBuilder.create().mirror(true).texOffs(0, 25).addBox(0f, 0f, -0.5f, 10, 1, 1), PartPose.offsetAndRotation(5f, 0f, 0f, 0f, 0f, 0.261799f));
        PartDefinition batarang22 = batarang21.addOrReplaceChild("batarang22", CubeListBuilder.create().mirror(true).texOffs(0, 25).addBox(0f, 0f, -0.5f, 3, 1, 1), PartPose.offsetAndRotation(9.1f, 0f, 0f, 0f, 0f, 0.890118f));
        PartDefinition batarang23 = batarang22.addOrReplaceChild("batarang23", CubeListBuilder.create().mirror(true).texOffs(0, 25).addBox(-2f, 0f, -0.5f, 2, 1, 1), PartPose.offsetAndRotation(3f, 0f, 0f, 0f, 0f, 0.506146f));
        PartDefinition batarang24 = batarang23.addOrReplaceChild("batarang24", CubeListBuilder.create().mirror(true).texOffs(0, 25).addBox(-3f, 0f, -0.5f, 3, 2, 1), PartPose.offsetAndRotation(-2f, 0f, 0f, 0f, 0f, -0.279253f));
        PartDefinition batarang25 = batarang24.addOrReplaceChild("batarang25", CubeListBuilder.create().mirror(true).texOffs(0, 25).addBox(-5f, 0f, -0.5f, 5, 4, 1), PartPose.offsetAndRotation(-3f, 0f, 0f, 0f, 0f, -0.331613f));
        batarang25.addOrReplaceChild("batarang33", CubeListBuilder.create().mirror(true).texOffs(0, 25).addBox(0f, -1f, -0.5f, 2, 2, 1), PartPose.offsetAndRotation(-0.6f, 2.7f, 0f, 0f, 0f, -0.698132f));
        batarang25.addOrReplaceChild("batarang32", CubeListBuilder.create().mirror(true).texOffs(0, 25).addBox(-3f, -1f, -0.5f, 3, 2, 1), PartPose.offset(-4.6f, 1.7f, 0f));
        PartDefinition batarang26 = batarang25.addOrReplaceChild("batarang26", CubeListBuilder.create().mirror(true).texOffs(0, 25).addBox(-4f, 0f, -0.5f, 4, 1, 1), PartPose.offsetAndRotation(-5f, 0f, 0f, 0f, 0f, -0.244346f));
        PartDefinition batarang27 = batarang26.addOrReplaceChild("batarang27", CubeListBuilder.create().mirror(true).texOffs(0, 25).addBox(0f, -1f, -0.5f, 2, 1, 1), PartPose.offsetAndRotation(-4f, 1f, 0f, 0f, 0f, 0.890118f));
        PartDefinition batarang28 = batarang27.addOrReplaceChild("batarang28", CubeListBuilder.create().mirror(true).texOffs(0, 25).addBox(-1f, 0f, -0.5f, 5, 4, 1), PartPose.offsetAndRotation(2.5f, -1f, 0f, 0f, 0f, -0.593412f));
        PartDefinition batarang29 = batarang28.addOrReplaceChild("batarang29", CubeListBuilder.create().mirror(true).texOffs(0, 25).addBox(-1f, -5.3f, -0.5f, 4, 15, 1), PartPose.offsetAndRotation(0f, 3.6f, 0f, 0f, 0f, 0.610865f));
        PartDefinition batarang30 = batarang29.addOrReplaceChild("batarang30", CubeListBuilder.create().mirror(true).texOffs(0, 25).addBox(-3f, -1f, -0.5f, 3, 1, 1), PartPose.offsetAndRotation(0f, 7.5f, 0f, 0f, 0f, -0.15708f));
        batarang30.addOrReplaceChild("batarang31", CubeListBuilder.create().mirror(true).texOffs(0, 25).addBox(0f, 0f, -0.5f, 2, 2, 1), PartPose.offset(-3f, 0f, 0f));
        PartDefinition batarang2 = batarang1.addOrReplaceChild("batarang2", CubeListBuilder.create().mirror(false).texOffs(0, 25).addBox(0f, -3f, -0.5f, 1, 3, 1), PartPose.offsetAndRotation(-0.5f, 0f, 0f, 0f, 0f, -0.261799f));
        PartDefinition batarang3 = batarang2.addOrReplaceChild("batarang3", CubeListBuilder.create().mirror(false).texOffs(0, 25).addBox(-5f, -2f, -0.5f, 5, 3, 1), PartPose.offsetAndRotation(1f, -3f, 0f, 0f, 0f, 0.959931f));
        PartDefinition batarang4 = batarang3.addOrReplaceChild("batarang4", CubeListBuilder.create().mirror(false).texOffs(0, 25).addBox(-5f, 0f, -0.5f, 5, 1, 1), PartPose.offsetAndRotation(-5f, 0f, 0f, 0f, 0f, -0.453786f));
        PartDefinition batarang5 = batarang4.addOrReplaceChild("batarang5", CubeListBuilder.create().mirror(false).texOffs(0, 25).addBox(-10f, 0f, -0.5f, 10, 1, 1), PartPose.offsetAndRotation(-5f, 0f, 0f, 0f, 0f, -0.261799f));
        PartDefinition batarang6 = batarang5.addOrReplaceChild("batarang6", CubeListBuilder.create().mirror(false).texOffs(0, 25).addBox(-3f, 0f, -0.5f, 3, 1, 1), PartPose.offsetAndRotation(-9.1f, 0f, 0f, 0f, 0f, -0.890118f));
        PartDefinition batarang7 = batarang6.addOrReplaceChild("batarang7", CubeListBuilder.create().mirror(false).texOffs(0, 25).addBox(0f, 0f, -0.5f, 2, 1, 1), PartPose.offsetAndRotation(-3f, 0f, 0f, 0f, 0f, -0.506146f));
        PartDefinition batarang8 = batarang7.addOrReplaceChild("batarang8", CubeListBuilder.create().mirror(false).texOffs(0, 25).addBox(0f, 0f, -0.5f, 3, 2, 1), PartPose.offsetAndRotation(2f, 0f, 0f, 0f, 0f, 0.279253f));
        PartDefinition batarang9 = batarang8.addOrReplaceChild("batarang9", CubeListBuilder.create().mirror(false).texOffs(0, 25).addBox(0f, 0f, -0.5f, 5, 4, 1), PartPose.offsetAndRotation(3f, 0f, 0f, 0f, 0f, 0.331613f));
        batarang9.addOrReplaceChild("batarang17", CubeListBuilder.create().mirror(false).texOffs(0, 25).addBox(-2f, -1f, -0.5f, 2, 2, 1), PartPose.offsetAndRotation(0.6f, 2.7f, 0f, 0f, 0f, 0.698132f));
        PartDefinition batarang10 = batarang9.addOrReplaceChild("batarang10", CubeListBuilder.create().mirror(false).texOffs(0, 25).addBox(0f, 0f, -0.5f, 4, 1, 1), PartPose.offsetAndRotation(5f, 0f, 0f, 0f, 0f, 0.244346f));
        PartDefinition batarang11 = batarang10.addOrReplaceChild("batarang11", CubeListBuilder.create().mirror(false).texOffs(0, 25).addBox(-2f, -1f, -0.5f, 2, 1, 1), PartPose.offsetAndRotation(4f, 1f, 0f, 0f, 0f, -0.890118f));
        PartDefinition batarang12 = batarang11.addOrReplaceChild("batarang12", CubeListBuilder.create().mirror(false).texOffs(0, 25).addBox(-4f, 0f, -0.5f, 5, 4, 1), PartPose.offsetAndRotation(-2.5f, -1f, 0f, 0f, 0f, 0.593412f));
        PartDefinition batarang13 = batarang12.addOrReplaceChild("batarang13", CubeListBuilder.create().mirror(false).texOffs(0, 25).addBox(-3f, -5.3f, -0.5f, 4, 15, 1), PartPose.offsetAndRotation(0f, 3.6f, 0f, 0f, 0f, -0.610865f));
        PartDefinition batarang14 = batarang13.addOrReplaceChild("batarang14", CubeListBuilder.create().mirror(false).texOffs(0, 25).addBox(0f, -1f, -0.5f, 3, 1, 1), PartPose.offsetAndRotation(0f, 7.5f, 0f, 0f, 0f, 0.15708f));
        batarang14.addOrReplaceChild("batarang15", CubeListBuilder.create().mirror(false).texOffs(0, 25).addBox(-2f, 0f, -0.5f, 2, 2, 1), PartPose.offset(3f, 0f, 0f));
        batarang9.addOrReplaceChild("batarang16", CubeListBuilder.create().mirror(false).texOffs(0, 25).addBox(0f, -1f, -0.5f, 3, 2, 1), PartPose.offset(4.6f, 1.7f, 0f));
        return LayerDefinition.create(mesh, 64, 64);
    }

    private static LayerDefinition throwingStar() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition shape1 = root.addOrReplaceChild("shape1", CubeListBuilder.create().mirror(false).texOffs(0, 0).addBox(-1f, 0f, -0.5f, 2, 7, 1), PartPose.offset(0f, 0f, 0f));
        PartDefinition shape2 = shape1.addOrReplaceChild("shape2", CubeListBuilder.create().mirror(false).texOffs(0, 0).addBox(0f, 0f, -0.5f, 1, 2, 1), PartPose.offsetAndRotation(-1f, 4f, 0f, 0f, 0f, 0.359538f));
        shape2.addOrReplaceChild("shape3", CubeListBuilder.create().mirror(false).texOffs(0, 0).addBox(0f, 0f, -0.5f, 1, 3, 1), PartPose.offsetAndRotation(0f, 2f, 0f, 0f, 0f, -0.837758f));
        PartDefinition shape18 = shape1.addOrReplaceChild("shape18", CubeListBuilder.create().mirror(true).texOffs(0, 0).addBox(0f, -1f, -0.5f, 2, 1, 1), PartPose.offsetAndRotation(1f, 1f, 0f, 0f, 0f, -0.523599f));
        PartDefinition shape19 = shape18.addOrReplaceChild("shape19", CubeListBuilder.create().mirror(true).texOffs(0, 0).addBox(0f, 0f, -0.5f, 1, 4, 1), PartPose.offsetAndRotation(2f, -1f, 0f, 0f, 0f, 0.261799f));
        PartDefinition shape20 = shape19.addOrReplaceChild("shape20", CubeListBuilder.create().mirror(true).texOffs(0, 0).addBox(0f, -1f, -0.5f, 3, 1, 1), PartPose.offsetAndRotation(1f, 4f, 0f, 0f, 0f, -0.785398f));
        PartDefinition shape21 = shape20.addOrReplaceChild("shape21", CubeListBuilder.create().mirror(true).texOffs(0, 0).addBox(0f, 0f, -0.5f, 2, 1, 1), PartPose.offsetAndRotation(3f, -1f, 0f, 0f, 0f, 0.349066f));
        PartDefinition shape22 = shape21.addOrReplaceChild("shape22", CubeListBuilder.create().mirror(true).texOffs(0, 0).addBox(-3f, -3f, -0.5f, 3, 3, 1), PartPose.offsetAndRotation(2f, 0f, 0f, 0f, 0f, -0.137881f));
        PartDefinition shape23 = shape22.addOrReplaceChild("shape23", CubeListBuilder.create().mirror(true).texOffs(0, 0).addBox(-1f, -6f, -0.5f, 2, 6, 1), PartPose.offsetAndRotation(-1f, -3f, 0f, 0f, 0f, 0.349066f));
        shape23.addOrReplaceChild("shape24", CubeListBuilder.create().mirror(true).texOffs(0, 0).addBox(0f, -7f, -0.5f, 1, 7, 1), PartPose.offsetAndRotation(0f, -4f, 0f, 0f, 0f, 0.174533f));
        PartDefinition shape25 = shape18.addOrReplaceChild("shape25", CubeListBuilder.create().mirror(true).texOffs(0, 0).addBox(0f, 0f, -0.5f, 2, 1, 1), PartPose.offsetAndRotation(-0.3f, -1.3f, 0f, 0f, 0f, -0.471239f));
        shape25.addOrReplaceChild("shape28", CubeListBuilder.create().mirror(true).texOffs(0, 0).addBox(0f, 0f, -0.5f, 2, 1, 1), PartPose.offsetAndRotation(1f, 0.5f, 0f, 0f, 0f, 0.349066f));
        PartDefinition shape26 = shape25.addOrReplaceChild("shape26", CubeListBuilder.create().mirror(true).texOffs(0, 0).addBox(0f, 0f, -0.5f, 3, 1, 1), PartPose.offsetAndRotation(2f, 0f, 0f, 0f, 0f, 0.349066f));
        shape26.addOrReplaceChild("shape27", CubeListBuilder.create().mirror(true).texOffs(0, 0).addBox(0f, -5.5f, -0.5f, 1, 10, 1), PartPose.offsetAndRotation(1f, 0f, 0f, 0f, 0f, 0.21293f));
        shape1.addOrReplaceChild("shape6", CubeListBuilder.create().mirror(false).texOffs(0, 0).addBox(-1f, -3.5f, -0.5f, 2, 4, 1), PartPose.offset(0f, -8f, 0f));
        PartDefinition shape4 = shape1.addOrReplaceChild("shape4", CubeListBuilder.create().mirror(true).texOffs(0, 0).addBox(-1f, 0f, -0.5f, 1, 2, 1), PartPose.offsetAndRotation(1f, 4f, 0f, 0f, 0f, -0.361283f));
        shape4.addOrReplaceChild("shape5", CubeListBuilder.create().mirror(true).texOffs(0, 0).addBox(-1f, 0f, -0.5f, 1, 3, 1), PartPose.offsetAndRotation(0f, 2f, 0f, 0f, 0f, 0.837758f));
        PartDefinition shape7 = shape1.addOrReplaceChild("shape7", CubeListBuilder.create().mirror(false).texOffs(0, 0).addBox(-2f, -1f, -0.5f, 2, 1, 1), PartPose.offsetAndRotation(-1f, 1f, 0f, 0f, 0f, 0.523599f));
        PartDefinition shape14 = shape7.addOrReplaceChild("shape14", CubeListBuilder.create().mirror(false).texOffs(0, 0).addBox(-2f, 0f, -0.5f, 2, 1, 1), PartPose.offsetAndRotation(0.3f, -1.3f, 0f, 0f, 0f, 0.471239f));
        PartDefinition shape15 = shape14.addOrReplaceChild("shape15", CubeListBuilder.create().mirror(false).texOffs(0, 0).addBox(-3f, 0f, -0.5f, 3, 1, 1), PartPose.offsetAndRotation(-2f, 0f, 0f, 0f, 0f, -0.349066f));
        shape15.addOrReplaceChild("shape16", CubeListBuilder.create().mirror(false).texOffs(0, 0).addBox(-1f, -5.5f, -0.5f, 1, 10, 1), PartPose.offsetAndRotation(-1f, 0f, 0f, 0f, 0f, -0.21293f));
        shape14.addOrReplaceChild("shape17", CubeListBuilder.create().mirror(false).texOffs(0, 0).addBox(-2f, 0f, -0.5f, 2, 1, 1), PartPose.offsetAndRotation(-1f, 0.5f, 0f, 0f, 0f, -0.349066f));
        PartDefinition shape8 = shape7.addOrReplaceChild("shape8", CubeListBuilder.create().mirror(false).texOffs(0, 0).addBox(-1f, 0f, -0.5f, 1, 4, 1), PartPose.offsetAndRotation(-2f, -1f, 0f, 0f, 0f, -0.261799f));
        PartDefinition shape9 = shape8.addOrReplaceChild("shape9", CubeListBuilder.create().mirror(false).texOffs(0, 0).addBox(-3f, -1f, -0.5f, 3, 1, 1), PartPose.offsetAndRotation(-1f, 4f, 0f, 0f, 0f, 0.785398f));
        PartDefinition shape10 = shape9.addOrReplaceChild("shape10", CubeListBuilder.create().mirror(false).texOffs(0, 0).addBox(-2f, 0f, -0.5f, 2, 1, 1), PartPose.offsetAndRotation(-3f, -1f, 0f, 0f, 0f, -0.349066f));
        PartDefinition shape11 = shape10.addOrReplaceChild("shape11", CubeListBuilder.create().mirror(false).texOffs(0, 0).addBox(0f, -3f, -0.5f, 3, 3, 1), PartPose.offsetAndRotation(-2f, 0f, 0f, 0f, 0f, 0.137881f));
        PartDefinition shape12 = shape11.addOrReplaceChild("shape12", CubeListBuilder.create().mirror(false).texOffs(0, 0).addBox(-1f, -6f, -0.5f, 2, 6, 1), PartPose.offsetAndRotation(1f, -3f, 0f, 0f, 0f, -0.349066f));
        shape12.addOrReplaceChild("shape13", CubeListBuilder.create().mirror(false).texOffs(0, 0).addBox(-1f, -7f, -0.5f, 1, 7, 1), PartPose.offsetAndRotation(0f, -4f, 0f, 0f, 0f, -0.174533f));
        return LayerDefinition.create(mesh, 16, 16);
    }

    private static LayerDefinition grenade() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition bb_main = root.addOrReplaceChild("bb_main", CubeListBuilder.create().mirror(false).texOffs(0, 0).addBox(-0.5f, -3f, -0.5f, 1, 3, 1).mirror(false).texOffs(0, 4).addBox(-0.5039f, -1.8f, -0.5039f, 1, 2, 1, new CubeDeformation(0.1f)), PartPose.offset(0f, 24f, 0f));
        bb_main.addOrReplaceChild("cube_r1", CubeListBuilder.create().mirror(false).texOffs(2, 1).addBox(-0.5f, 0f, 0f, 1, 0, 2), PartPose.offsetAndRotation(0f, -3.3834f, 0.6725f, -1.3963f, 0f, 0f));
        bb_main.addOrReplaceChild("cube_r2", CubeListBuilder.create().mirror(false).texOffs(2, 0).addBox(-0.5f, 0f, 0f, 1, 0, 1), PartPose.offsetAndRotation(0f, -3f, -0.25f, 0.3927f, 0f, 0f));
        bb_main.addOrReplaceChild("cube_r3", CubeListBuilder.create().mirror(false).texOffs(0, 4).addBox(-0.5f, -0.8f, -0.5f, 1, 2, 1, new CubeDeformation(0.1f)), PartPose.offsetAndRotation(0f, -2f, 0f, 0f, 0f, -3.1416f));
        return LayerDefinition.create(mesh, 8, 8);
    }

    private static LayerDefinition freezeGrenade() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition shape1 = root.addOrReplaceChild("shape1", CubeListBuilder.create().mirror(false).texOffs(0, 0).addBox(-1.5f, 0f, -1.5f, 3, 8, 3), PartPose.offset(0f, 0f, 0f));
        PartDefinition shape2 = shape1.addOrReplaceChild("shape2", CubeListBuilder.create().mirror(false).texOffs(0, 11).addBox(-0.8f, -5.5f, -1f, 1, 12, 2), PartPose.offset(-1.5f, 0f, 0f));
        PartDefinition shape3 = shape2.addOrReplaceChild("shape3", CubeListBuilder.create().mirror(false).texOffs(6, 11).addBox(-1f, -3f, -0.5f, 1, 6, 1), PartPose.offset(-0.5f, -0.5f, 0f));
        shape3.addOrReplaceChild("shape5", CubeListBuilder.create().mirror(false).texOffs(9, 0).addBox(0f, 0f, -1f, 1, 1, 2), PartPose.offsetAndRotation(-1f, 3f, 0f, 0f, 0f, -0.785398f));
        shape3.addOrReplaceChild("shape4", CubeListBuilder.create().mirror(false).texOffs(9, 0).addBox(0f, -1f, -1f, 1, 1, 2), PartPose.offsetAndRotation(-1f, -3f, 0f, 0f, 0f, 0.785398f));
        shape1.addOrReplaceChild("shape11", CubeListBuilder.create().mirror(false).texOffs(0, 25).addBox(0f, 0f, -1f, 2, 3, 2), PartPose.offset(0f, -0.4f, 0f));
        shape1.addOrReplaceChild("shape10", CubeListBuilder.create().mirror(false).texOffs(6, 18).addBox(-1f, 0f, -2f, 2, 3, 4), PartPose.offset(0f, -0.4f, 0f));
        PartDefinition shape6 = shape1.addOrReplaceChild("shape6", CubeListBuilder.create().mirror(false).texOffs(12, 4).addBox(-1f, -3f, -1f, 2, 3, 2), PartPose.offset(0f, 0f, 0f));
        shape6.addOrReplaceChild("shape7", CubeListBuilder.create().mirror(false).texOffs(12, 0).addBox(-1.5f, -0.5f, -1.5f, 3, 1, 3), PartPose.offset(0f, -1.2f, 0f));
        PartDefinition shape8 = shape6.addOrReplaceChild("shape8", CubeListBuilder.create().mirror(false).texOffs(10, 9).addBox(-1.5f, -3f, -1.5f, 3, 3, 3), PartPose.offset(0f, -2f, 0f));
        shape8.addOrReplaceChild("shape9", CubeListBuilder.create().mirror(false).texOffs(10, 15).addBox(-1f, -1f, -1f, 2, 1, 2), PartPose.offset(0f, -2.7f, 0f));
        return LayerDefinition.create(mesh, 64, 32);
    }

    private static LayerDefinition smokePellet() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition shape1 = root.addOrReplaceChild("shape1", CubeListBuilder.create().mirror(false).texOffs(0, 4).addBox(-2f, -2f, -2f, 4, 4, 4), PartPose.offset(0f, 0f, 0f));
        shape1.addOrReplaceChild("shape4", CubeListBuilder.create().mirror(false).texOffs(8, 0).addBox(-1.5f, -1.5f, -2.5f, 3, 3, 1), PartPose.offsetAndRotation(0f, 0f, 0f, 0f, -1.570796f, 0f));
        shape1.addOrReplaceChild("shape3", CubeListBuilder.create().mirror(false).texOffs(24, 0).addBox(-1.5f, -1.5f, -2.5f, 3, 3, 1), PartPose.offsetAndRotation(0f, 0f, 0f, 0f, 1.570796f, 0f));
        shape1.addOrReplaceChild("shape7", CubeListBuilder.create().mirror(false).texOffs(20, 4).addBox(-1.5f, -1.5f, -2.5f, 3, 3, 1), PartPose.offsetAndRotation(0f, 0f, 0f, 1.570796f, 0f, 0f));
        shape1.addOrReplaceChild("shape6", CubeListBuilder.create().mirror(false).texOffs(12, 4).addBox(-1.5f, -1.5f, -2.5f, 3, 3, 1), PartPose.offsetAndRotation(0f, 0f, 0f, -1.570796f, 0f, 0f));
        shape1.addOrReplaceChild("shape2", CubeListBuilder.create().mirror(false).texOffs(0, 0).addBox(-1.5f, -1.5f, -2.5f, 3, 3, 1), PartPose.offset(0f, 0f, 0f));
        shape1.addOrReplaceChild("shape5", CubeListBuilder.create().mirror(false).texOffs(16, 0).addBox(-1.5f, -1.5f, -2.5f, 3, 3, 1), PartPose.offsetAndRotation(0f, 0f, 0f, 0f, 3.141593f, 0f));
        return LayerDefinition.create(mesh, 64, 32);
    }
}

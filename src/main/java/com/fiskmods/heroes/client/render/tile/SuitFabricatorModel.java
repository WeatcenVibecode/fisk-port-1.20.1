package com.fiskmods.heroes.client.render.tile;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/** The original {@code ModelSuitFabricator}: a two block long printer bed with its rails and head. */
final class SuitFabricatorModel {
    private SuitFabricatorModel() {}

    static ModelPart create() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition shape1 = mesh.getRoot().addOrReplaceChild("shape1", CubeListBuilder.create().texOffs(0, 0).mirror(false)
                .addBox(-8.5f, -2.0f, -8.0f, 17.0f, 2.0f, 32.0f), PartPose.offsetAndRotation(0.0f, 24.0f, 0.0f, 0f, 0f, 0f));
        PartDefinition shape14 = shape1.addOrReplaceChild("shape14", CubeListBuilder.create().texOffs(36, 44).mirror(false)
                .addBox(-5.5f, -12.0f, 0.0f, 11.0f, 12.0f, 2.0f), PartPose.offsetAndRotation(0.0f, -2.0f, 22.0f, 0f, 0f, 0f));
        PartDefinition shape15 = shape14.addOrReplaceChild("shape15", CubeListBuilder.create().texOffs(12, 28).mirror(false)
                .addBox(-4.0f, 0.0f, 0.0f, 4.0f, 2.0f, 2.0f), PartPose.offsetAndRotation(-5.5f, -12.0f, -0.02f, 0.0f, 0.0f, -0.7330383f));
        shape15.addOrReplaceChild("shape16", CubeListBuilder.create().texOffs(62, 44).mirror(false)
                .addBox(0.0f, 0.0f, 0.01f, 3.0f, 10.0f, 2.0f), PartPose.offsetAndRotation(-4.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7330383f));
        PartDefinition shape17 = shape14.addOrReplaceChild("shape17", CubeListBuilder.create().texOffs(12, 28).mirror(true)
                .addBox(0.0f, 0.0f, 0.0f, 4.0f, 2.0f, 2.0f), PartPose.offsetAndRotation(5.5f, -12.0f, -0.02f, 0.0f, 0.0f, 0.7330383f));
        shape17.addOrReplaceChild("shape18", CubeListBuilder.create().texOffs(62, 44).mirror(true)
                .addBox(-3.0f, 0.0f, 0.01f, 3.0f, 10.0f, 2.0f), PartPose.offsetAndRotation(4.0f, 0.0f, 0.0f, 0.0f, 0.0f, -0.7330383f));
        PartDefinition shape9 = shape1.addOrReplaceChild("shape9", CubeListBuilder.create().texOffs(0, 44).mirror(false)
                .addBox(-5.5f, -12.0f, 0.0f, 11.0f, 12.0f, 2.0f), PartPose.offsetAndRotation(0.0f, -2.0f, -8.0f, 0f, 0f, 0f));
        PartDefinition shape10 = shape9.addOrReplaceChild("shape10", CubeListBuilder.create().texOffs(0, 28).mirror(false)
                .addBox(-4.0f, 0.0f, 0.0f, 4.0f, 2.0f, 2.0f), PartPose.offsetAndRotation(-5.5f, -12.0f, 0.02f, 0.0f, 0.0f, -0.7330383f));
        shape10.addOrReplaceChild("shape11", CubeListBuilder.create().texOffs(26, 44).mirror(false)
                .addBox(0.0f, 0.0f, -0.01f, 3.0f, 10.0f, 2.0f), PartPose.offsetAndRotation(-4.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7330383f));
        PartDefinition shape12 = shape9.addOrReplaceChild("shape12", CubeListBuilder.create().texOffs(0, 28).mirror(true)
                .addBox(0.0f, 0.0f, 0.0f, 4.0f, 2.0f, 2.0f), PartPose.offsetAndRotation(5.5f, -12.0f, 0.02f, 0.0f, 0.0f, 0.7330383f));
        shape12.addOrReplaceChild("shape13", CubeListBuilder.create().texOffs(26, 44).mirror(true)
                .addBox(-3.0f, 0.0f, -0.01f, 3.0f, 10.0f, 2.0f), PartPose.offsetAndRotation(4.0f, 0.0f, 0.0f, 0.0f, 0.0f, -0.7330383f));
        PartDefinition shape2 = shape1.addOrReplaceChild("shape2", CubeListBuilder.create().texOffs(-28, 0).mirror(false)
                .addBox(-4.5f, 0.0f, 0.0f, 9.0f, 0.0f, 28.0f), PartPose.offsetAndRotation(0.0f, -13.38f, -6.0f, 0f, 0f, 0f));
        PartDefinition shape3 = shape2.addOrReplaceChild("shape3", CubeListBuilder.create().texOffs(-10, 0).mirror(false)
                .addBox(-4.0f, 0.0f, 0.0f, 4.0f, 0.0f, 28.0f), PartPose.offsetAndRotation(-4.5f, 0.0f, 0.0f, 0.0f, 0.0f, -0.5857325f));
        shape3.addOrReplaceChild("shape4", CubeListBuilder.create().texOffs(0, 6).mirror(false)
                .addBox(0.0f, 0.0f, 0.0f, 0.0f, 10.0f, 28.0f), PartPose.offsetAndRotation(-4.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.5857325f));
        shape3.addOrReplaceChild("shape5", CubeListBuilder.create().texOffs(56, 6).mirror(false)
                .addBox(0.0f, 0.0f, 0.0f, 0.0f, 10.0f, 28.0f), PartPose.offsetAndRotation(-3.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.5857325f));
        PartDefinition shape6 = shape2.addOrReplaceChild("shape6", CubeListBuilder.create().texOffs(-10, 0).mirror(true)
                .addBox(0.0f, 0.0f, 0.0f, 4.0f, 0.0f, 28.0f), PartPose.offsetAndRotation(4.5f, 0.0f, 0.0f, 0.0f, 0.0f, 0.5857325f));
        shape6.addOrReplaceChild("shape7", CubeListBuilder.create().texOffs(0, 6).mirror(true)
                .addBox(0.0f, 0.0f, 0.0f, 0.0f, 10.0f, 28.0f), PartPose.offsetAndRotation(4.0f, 0.0f, 0.0f, 0.0f, 0.0f, -0.5857325f));
        shape6.addOrReplaceChild("shape8", CubeListBuilder.create().texOffs(56, 6).mirror(true)
                .addBox(0.0f, 0.0f, 0.0f, 0.0f, 10.0f, 28.0f), PartPose.offsetAndRotation(3.0f, 0.0f, 0.0f, 0.0f, 0.0f, -0.5857325f));
        shape1.addOrReplaceChild("shape19", CubeListBuilder.create().texOffs(38, 0).mirror(false)
                .addBox(-7.0f, 0.0f, -6.0f, 14.0f, 0.0f, 28.0f), PartPose.offsetAndRotation(0.0f, -4.7f, 0.0f, 0f, 0f, 0f));
        return LayerDefinition.create(mesh, 128, 64).bakeRoot();
    }
}

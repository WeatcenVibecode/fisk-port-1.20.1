package com.fiskmods.heroes.client.spell;

import com.fiskmods.heroes.FiskHeroesMod;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;

/** Original {@code ModelIllusionDrone}, converted part for part. */
final class IllusionDroneModel {
    static final ModelLayerLocation LAYER =
            new ModelLayerLocation(new ResourceLocation(FiskHeroesMod.MOD_ID, "illusion_drone"), "main");

    /** The four gun muzzles, by the type the original passes to {@code renderMuzzleFlash}. */
    static final String[][] MUZZLES = {
            {"lHalf1", "lHalf62", "lHalf63", "lHalf64"},
            {"lHalf1", "lHalf62", "lHalf66", "lHalf67"},
            {"rHalf1", "rHalf62", "rHalf63", "rHalf64"},
            {"rHalf1", "rHalf62", "rHalf66", "rHalf67"},
    };

    private IllusionDroneModel() {}

    static LayerDefinition create() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition lHalf1 = root.addOrReplaceChild("lHalf1", CubeListBuilder.create().mirror(false).texOffs(0, 0).addBox(0f, -3.02f, -2.2f, 2, 6, 14), PartPose.offset(0f, 0f, 0f));
        PartDefinition lHalf20 = lHalf1.addOrReplaceChild("lHalf20", CubeListBuilder.create().mirror(false).texOffs(60, 0).addBox(0f, 0f, 0f, 1, 5, 4), PartPose.offset(7f, -2.5f, 4f));
        PartDefinition lHalf21 = lHalf20.addOrReplaceChild("lHalf21", CubeListBuilder.create().mirror(false).texOffs(70, 0).addBox(-1f, 0f, -4f, 1, 5, 4), PartPose.offsetAndRotation(1f, 0f, 0f, 0f, 0.261799f, 0f));
        PartDefinition lHalf22 = lHalf21.addOrReplaceChild("lHalf22", CubeListBuilder.create().mirror(false).texOffs(80, 0).addBox(-1f, 0f, -4f, 1, 5, 4), PartPose.offsetAndRotation(0f, 0f, -4f, 0f, 0.261799f, 0f));
        PartDefinition lHalf23 = lHalf22.addOrReplaceChild("lHalf23", CubeListBuilder.create().mirror(false).texOffs(50, 9).addBox(-1f, 0f, 0f, 1, 3, 3), PartPose.offsetAndRotation(0f, 1f, -4f, 0f, 0.226893f, 0f));
        PartDefinition lHalf24 = lHalf23.addOrReplaceChild("lHalf24", CubeListBuilder.create().mirror(false).texOffs(58, 9).addBox(-1f, 0f, 0f, 1, 3, 2), PartPose.offsetAndRotation(0f, 0f, 3f, 0f, -0.226893f, 0f));
        PartDefinition lHalf25 = lHalf24.addOrReplaceChild("lHalf25", CubeListBuilder.create().mirror(false).texOffs(64, 9).addBox(-1f, 0f, 0f, 1, 3, 2), PartPose.offsetAndRotation(0f, 0f, 2f, 0f, -0.15708f, 0f));
        lHalf25.addOrReplaceChild("lHalf26", CubeListBuilder.create().mirror(false).texOffs(70, 9).addBox(-1f, 0f, 0f, 1, 3, 2), PartPose.offsetAndRotation(0f, 0f, 2f, 0f, -0.174533f, 0f));
        PartDefinition lHalf40 = lHalf20.addOrReplaceChild("lHalf40", CubeListBuilder.create().mirror(true).texOffs(50, 0).addBox(0f, 0f, -4f, 1, 5, 4), PartPose.offsetAndRotation(1f, 0f, 4f, 0f, 2.879793f, 0f));
        PartDefinition lHalf41 = lHalf40.addOrReplaceChild("lHalf41", CubeListBuilder.create().mirror(true).texOffs(40, 1).addBox(0f, 0f, -4f, 1, 5, 4), PartPose.offsetAndRotation(0f, 0f, -4f, 0f, -0.261799f, 0f));
        PartDefinition lHalf42 = lHalf41.addOrReplaceChild("lHalf42", CubeListBuilder.create().mirror(true).texOffs(29, 17).addBox(0f, 0f, 0f, 1, 3, 3), PartPose.offsetAndRotation(0f, 1f, -4f, 0f, -0.226893f, 0f));
        PartDefinition lHalf43 = lHalf42.addOrReplaceChild("lHalf43", CubeListBuilder.create().mirror(true).texOffs(38, 10).addBox(0f, 0f, 0f, 1, 3, 2), PartPose.offsetAndRotation(0f, 0f, 3f, 0f, 0.226893f, 0f));
        PartDefinition lHalf44 = lHalf43.addOrReplaceChild("lHalf44", CubeListBuilder.create().mirror(true).texOffs(44, 10).addBox(0f, 0f, 0f, 1, 3, 2), PartPose.offsetAndRotation(0f, 0f, 2f, 0f, 0.15708f, 0f));
        lHalf44.addOrReplaceChild("lHalf45", CubeListBuilder.create().mirror(true).texOffs(34, 15).addBox(0f, 0f, 0f, 1, 3, 2), PartPose.offsetAndRotation(0f, 0f, 2f, 0f, 0.174533f, 0f));
        PartDefinition lHalf27 = lHalf20.addOrReplaceChild("lHalf27", CubeListBuilder.create().mirror(false).texOffs(18, 33).addBox(0f, 0f, 0f, 2, 5, 4), PartPose.offset(1f, 0f, 0f));
        PartDefinition lHalf28 = lHalf27.addOrReplaceChild("lHalf28", CubeListBuilder.create().mirror(false).texOffs(0, 51).addBox(-2f, 0f, -4f, 2, 1, 4), PartPose.offsetAndRotation(2f, 0.01f, 0f, 0f, 0.417134f, 0f));
        PartDefinition lHalf29 = lHalf28.addOrReplaceChild("lHalf29", CubeListBuilder.create().mirror(false).texOffs(8, 46).addBox(-2f, 0f, -1f, 2, 1, 1), PartPose.offsetAndRotation(0f, 0f, -4f, 0f, 0.331613f, 0f));
        lHalf29.addOrReplaceChild("lHalf30", CubeListBuilder.create().mirror(false).texOffs(12, 51).addBox(-1f, 0f, -3f, 1, 1, 4), PartPose.offset(0f, 0f, -2f));
        PartDefinition lHalf31 = lHalf27.addOrReplaceChild("lHalf31", CubeListBuilder.create().mirror(true).texOffs(0, 41).addBox(0f, 0f, -4f, 2, 1, 4), PartPose.offsetAndRotation(2f, 0.01f, 4f, 0f, -3.558726f, 0f));
        PartDefinition lHalf32 = lHalf31.addOrReplaceChild("lHalf32", CubeListBuilder.create().mirror(true).texOffs(8, 41).addBox(0f, 0f, -1f, 2, 1, 1), PartPose.offsetAndRotation(0f, 0.01f, -4f, 0f, -0.331613f, 0f));
        lHalf32.addOrReplaceChild("lHalf33", CubeListBuilder.create().mirror(true).texOffs(12, 41).addBox(0f, 0f, -3f, 1, 1, 4), PartPose.offset(0f, 0f, -2f));
        PartDefinition lHalf37 = lHalf27.addOrReplaceChild("lHalf37", CubeListBuilder.create().mirror(true).texOffs(0, 46).addBox(0f, 0f, -4f, 2, 1, 4), PartPose.offsetAndRotation(2f, 3.99f, 4f, 0f, -3.558726f, 0f));
        PartDefinition lHalf38 = lHalf37.addOrReplaceChild("lHalf38", CubeListBuilder.create().mirror(true).texOffs(8, 43).addBox(0f, 0f, -1f, 2, 1, 1), PartPose.offsetAndRotation(0f, -0.01f, -4f, 0f, -0.331613f, 0f));
        lHalf38.addOrReplaceChild("lHalf39", CubeListBuilder.create().mirror(true).texOffs(12, 46).addBox(0f, 0f, -3f, 1, 1, 4), PartPose.offset(0f, 0f, -2f));
        PartDefinition lHalf34 = lHalf27.addOrReplaceChild("lHalf34", CubeListBuilder.create().mirror(false).texOffs(0, 56).addBox(-2f, 0f, -4f, 2, 2, 4), PartPose.offsetAndRotation(2f, 4f, 0f, 0f, 0.417134f, 0f));
        PartDefinition lHalf35 = lHalf34.addOrReplaceChild("lHalf35", CubeListBuilder.create().mirror(false).texOffs(12, 56).addBox(-2f, 0f, -3f, 2, 2, 3), PartPose.offsetAndRotation(0f, 0f, -4f, 0f, 0.331613f, 0f));
        lHalf35.addOrReplaceChild("lHalf36", CubeListBuilder.create().mirror(false).texOffs(15, 33).addBox(-1f, 0f, -3f, 1, 1, 2), PartPose.offset(0f, 0f, -2f));
        PartDefinition lHalf12 = lHalf1.addOrReplaceChild("lHalf12", CubeListBuilder.create().mirror(false).texOffs(10, 0).addBox(0f, 0f, 0f, 1, 1, 1), PartPose.offset(0f, -3.5f, -3.98f));
        PartDefinition lHalf13 = lHalf12.addOrReplaceChild("lHalf13", CubeListBuilder.create().mirror(false).texOffs(0, 33).addBox(0f, 0f, 0f, 6, 1, 3), PartPose.offsetAndRotation(1f, 0.02f, 0f, 0f, -1.047198f, 0f));
        PartDefinition lHalf14 = lHalf13.addOrReplaceChild("lHalf14", CubeListBuilder.create().mirror(false).texOffs(0, 27).addBox(0f, 0f, 0f, 3, 1, 3), PartPose.offsetAndRotation(6f, -0.01f, 0f, 0f, -0.174533f, 0f));
        PartDefinition lHalf15 = lHalf14.addOrReplaceChild("lHalf15", CubeListBuilder.create().mirror(false).texOffs(18, 20).addBox(0f, 0f, 0f, 4, 1, 3), PartPose.offsetAndRotation(3f, -0.01f, 0f, 0f, -0.349066f, 0f));
        PartDefinition lHalf16 = lHalf15.addOrReplaceChild("lHalf16", CubeListBuilder.create().mirror(false).texOffs(18, 24).addBox(0f, 0f, 0f, 3, 1, 3), PartPose.offsetAndRotation(4f, 0.01f, 0f, 0f, -0.349066f, 0f));
        PartDefinition lHalf17 = lHalf16.addOrReplaceChild("lHalf17", CubeListBuilder.create().mirror(false).texOffs(0, 37).addBox(0f, 0f, 0f, 6, 1, 3), PartPose.offsetAndRotation(3f, 0.01f, 0f, 0f, -0.174533f, 0f));
        lHalf17.addOrReplaceChild("lHalf18", CubeListBuilder.create().mirror(false).texOffs(10, 2).addBox(0f, 0f, 0f, 1, 1, 1), PartPose.offsetAndRotation(6f, -0.02f, 0f, 0f, -1.047198f, 0f));
        lHalf12.addOrReplaceChild("lHalf19", CubeListBuilder.create().mirror(false).texOffs(0, 20).addBox(2f, 0f, 0f, 3, 1, 12), PartPose.offset(-2f, 0.03f, 4f));
        PartDefinition lHalf2 = lHalf1.addOrReplaceChild("lHalf2", CubeListBuilder.create().mirror(false).texOffs(32, 10).addBox(0f, 0f, 0f, 1, 3, 2), PartPose.offset(0f, 0f, -4f));
        lHalf2.addOrReplaceChild("lHalf3", CubeListBuilder.create().mirror(false).texOffs(0, 0).addBox(0f, 0f, 0f, 1, 3, 1), PartPose.offset(0f, -3f, 0.3f));
        PartDefinition lHalf4 = lHalf2.addOrReplaceChild("lHalf4", CubeListBuilder.create().mirror(false).texOffs(0, 10).addBox(0f, 0f, 0f, 6, 2, 1), PartPose.offsetAndRotation(1f, -3f, 0f, 0f, -1.047198f, 0f));
        lHalf4.addOrReplaceChild("lHalf5", CubeListBuilder.create().mirror(false).texOffs(0, 25).addBox(-5f, -1f, 0f, 5, 1, 1), PartPose.offsetAndRotation(6f, 2f, 0f, 0f, 0f, -0.244346f));
        lHalf4.addOrReplaceChild("lHalf6", CubeListBuilder.create().mirror(false).texOffs(36, 0).addBox(-2f, 0f, 0f, 2, 4, 1), PartPose.offset(2f, 2f, 0f));
        PartDefinition lHalf7 = lHalf4.addOrReplaceChild("lHalf7", CubeListBuilder.create().mirror(false).texOffs(0, 20).addBox(0f, 0f, 0f, 3, 2, 3), PartPose.offsetAndRotation(6f, -0.01f, 0f, 0f, -0.174533f, 0f));
        PartDefinition lHalf8 = lHalf7.addOrReplaceChild("lHalf8", CubeListBuilder.create().mirror(false).texOffs(18, 9).addBox(0f, 0f, 0f, 4, 2, 3), PartPose.offsetAndRotation(3f, -0.01f, 0f, 0f, -0.349066f, 0f));
        PartDefinition lHalf9 = lHalf8.addOrReplaceChild("lHalf9", CubeListBuilder.create().mirror(false).texOffs(0, 0).addBox(0f, 0f, 0f, 3, 6, 4), PartPose.offsetAndRotation(4f, 0.01f, 0f, 0f, -0.349066f, 0f));
        PartDefinition lHalf10 = lHalf9.addOrReplaceChild("lHalf10", CubeListBuilder.create().mirror(false).texOffs(18, 0).addBox(0f, 0f, 0f, 6, 6, 3), PartPose.offsetAndRotation(3f, 0.01f, 0f, 0f, -0.174533f, 0f));
        lHalf10.addOrReplaceChild("lHalf11", CubeListBuilder.create().mirror(false).texOffs(36, 5).addBox(0f, 0f, 0f, 1, 6, 1), PartPose.offsetAndRotation(6f, -0.02f, 0f, 0f, -1.047198f, 0f));
        PartDefinition lHalf62 = lHalf1.addOrReplaceChild("lHalf62", CubeListBuilder.create().mirror(true).texOffs(28, 0).addBox(0.1f, 0f, 0f, 0, 0, 0), PartPose.offset(1f, 1f, 2.5f));
        PartDefinition lHalf63 = lHalf62.addOrReplaceChild("lHalf63", CubeListBuilder.create().mirror(true).texOffs(20, 32).addBox(-1f, 0f, 0f, 1, 1, 10), PartPose.offsetAndRotation(3f, -2f, -9.5f, 0f, 0f, 0.610865f));
        lHalf63.addOrReplaceChild("lHalf64", CubeListBuilder.create().mirror(false).texOffs(18, 43).addBox(-1f, 0f, 0f, 1, 1, 10), PartPose.offset(0f, 0.5f, 0f));
        lHalf63.addOrReplaceChild("lHalf65", CubeListBuilder.create().mirror(true).texOffs(19, 54).addBox(0f, 0f, -0.3f, 2, 2, 3), PartPose.offsetAndRotation(-1.5f, 0f, 10.6f, -1.570796f, 0f, 0f));
        PartDefinition lHalf68 = lHalf62.addOrReplaceChild("lHalf68", CubeListBuilder.create().mirror(true).texOffs(23, 54).addBox(-2.5f, -0.5f, 0f, 3, 3, 6), PartPose.offset(5f, 3.5f, -4.5f));
        lHalf68.addOrReplaceChild("lHalf72", CubeListBuilder.create().mirror(true).texOffs(56, 14).addBox(-2f, 0f, 0f, 2, 2, 3), PartPose.offset(1f, 1f, 1f));
        lHalf68.addOrReplaceChild("lHalf69", CubeListBuilder.create().mirror(true).texOffs(34, 24).addBox(-0.5f, 0.1f, 0f, 1, 1, 5), PartPose.offset(-1f, 1f, -5f));
        lHalf68.addOrReplaceChild("lHalf71", CubeListBuilder.create().mirror(false).texOffs(34, 24).addBox(-0.5f, 0.1f, 0f, 1, 1, 5), PartPose.offsetAndRotation(-1f, 1f, -5f, 0f, 0f, 2.094395f));
        lHalf68.addOrReplaceChild("lHalf70", CubeListBuilder.create().mirror(true).texOffs(34, 24).addBox(-0.5f, 0.1f, 0f, 1, 1, 5), PartPose.offsetAndRotation(-1f, 1f, -5f, 0f, 0f, -2.094395f));
        lHalf68.addOrReplaceChild("lHalf73", CubeListBuilder.create().mirror(true).texOffs(8, 51).addBox(-2f, 0f, 0f, 2, 2, 2), PartPose.offset(0f, 0f, 6f));
        lHalf68.addOrReplaceChild("lHalf74", CubeListBuilder.create().mirror(true).texOffs(24, 24).addBox(0f, 0f, 0f, 2, 2, 6), PartPose.offsetAndRotation(0f, 0f, 3.5f, 0.785398f, -1.570796f, 0f));
        PartDefinition lHalf66 = lHalf62.addOrReplaceChild("lHalf66", CubeListBuilder.create().mirror(false).texOffs(20, 32).addBox(-1f, -1f, 0f, 1, 1, 10), PartPose.offsetAndRotation(3f, 2.5f, -9.5f, 0f, 0f, -0.610865f));
        lHalf66.addOrReplaceChild("lHalf67", CubeListBuilder.create().mirror(false).texOffs(18, 43).addBox(-1f, 0f, 0f, 1, 1, 10), PartPose.offset(0f, -1.5f, 0f));
        PartDefinition lHalf46 = lHalf1.addOrReplaceChild("lHalf46", CubeListBuilder.create().mirror(false).texOffs(16, 25).addBox(0f, 0f, 0f, 0, 0, 0), PartPose.offsetAndRotation(4.7f, 0f, 4.4f, 0f, 0.174533f, 0f));
        PartDefinition lHalf52 = lHalf46.addOrReplaceChild("lHalf52", CubeListBuilder.create().mirror(false).texOffs(45, 15).addBox(0f, 0f, -4f, 1, 1, 2), PartPose.offsetAndRotation(0.5f, -2f, 1f, -0.610865f, 0f, 0f));
        lHalf52.addOrReplaceChild("lHalf55", CubeListBuilder.create().mirror(false).texOffs(40, 15).addBox(0f, 0f, 0f, 1, 1, 3), PartPose.offset(-0.2f, -0.2f, -2f));
        lHalf52.addOrReplaceChild("lHalf56", CubeListBuilder.create().mirror(false).texOffs(37, 19).addBox(0f, 0f, 0f, 1, 1, 3), PartPose.offset(-0.2f, 0.2f, -2f));
        lHalf52.addOrReplaceChild("lHalf53", CubeListBuilder.create().mirror(false).texOffs(45, 19).addBox(0f, 0f, 0f, 1, 1, 3), PartPose.offset(0.2f, 0.2f, -2f));
        lHalf52.addOrReplaceChild("lHalf54", CubeListBuilder.create().mirror(false).texOffs(48, 15).addBox(0f, 0f, 0f, 1, 1, 3), PartPose.offset(0.2f, -0.2f, -2f));
        PartDefinition lHalf57 = lHalf46.addOrReplaceChild("lHalf57", CubeListBuilder.create().mirror(false).texOffs(45, 15).addBox(0f, 0f, -4f, 1, 1, 2), PartPose.offsetAndRotation(0.5f, -2.5f, 3f, -0.698132f, 0f, 0f));
        lHalf57.addOrReplaceChild("lHalf61", CubeListBuilder.create().mirror(false).texOffs(37, 19).addBox(0f, 0f, 0f, 1, 1, 3), PartPose.offset(-0.2f, 0.2f, -2f));
        lHalf57.addOrReplaceChild("lHalf58", CubeListBuilder.create().mirror(false).texOffs(45, 19).addBox(0f, 0f, 0f, 1, 1, 3), PartPose.offset(0.2f, 0.2f, -2f));
        lHalf57.addOrReplaceChild("lHalf60", CubeListBuilder.create().mirror(false).texOffs(40, 15).addBox(0f, 0f, 0f, 1, 1, 3), PartPose.offset(-0.2f, -0.2f, -2f));
        lHalf57.addOrReplaceChild("lHalf59", CubeListBuilder.create().mirror(false).texOffs(48, 15).addBox(0f, 0f, 0f, 1, 1, 3), PartPose.offset(0.2f, -0.2f, -2f));
        PartDefinition lHalf47 = lHalf46.addOrReplaceChild("lHalf47", CubeListBuilder.create().mirror(false).texOffs(45, 15).addBox(0f, 0f, -4f, 1, 1, 2), PartPose.offsetAndRotation(0.5f, -1.5f, -1f, -0.488692f, 0f, 0f));
        lHalf47.addOrReplaceChild("lHalf51", CubeListBuilder.create().mirror(false).texOffs(37, 19).addBox(0f, 0f, 0f, 1, 1, 3), PartPose.offset(-0.2f, 0.2f, -2f));
        lHalf47.addOrReplaceChild("lHalf48", CubeListBuilder.create().mirror(false).texOffs(45, 19).addBox(0f, 0f, 0f, 1, 1, 3), PartPose.offset(0.2f, 0.2f, -2f));
        lHalf47.addOrReplaceChild("lHalf50", CubeListBuilder.create().mirror(false).texOffs(40, 15).addBox(0f, 0f, 0f, 1, 1, 3), PartPose.offset(-0.2f, -0.2f, -2f));
        lHalf47.addOrReplaceChild("lHalf49", CubeListBuilder.create().mirror(false).texOffs(48, 15).addBox(0f, 0f, 0f, 1, 1, 3), PartPose.offset(0.2f, -0.2f, -2f));
        PartDefinition rHalf1 = root.addOrReplaceChild("rHalf1", CubeListBuilder.create().mirror(true).texOffs(0, 0).addBox(-2f, -3.02f, -2.2f, 2, 6, 14), PartPose.offset(0f, 0f, 0f));
        PartDefinition rHalf12 = rHalf1.addOrReplaceChild("rHalf12", CubeListBuilder.create().mirror(true).texOffs(10, 0).addBox(-1f, 0f, 0f, 1, 1, 1), PartPose.offset(0f, -3.5f, -3.98f));
        rHalf12.addOrReplaceChild("rHalf19", CubeListBuilder.create().mirror(true).texOffs(0, 20).addBox(-5f, 0f, 0f, 3, 1, 12), PartPose.offset(2f, 0.03f, 4f));
        PartDefinition rHalf13 = rHalf12.addOrReplaceChild("rHalf13", CubeListBuilder.create().mirror(true).texOffs(0, 33).addBox(-6f, 0f, 0f, 6, 1, 3), PartPose.offsetAndRotation(-1f, 0.02f, 0f, 0f, 1.047198f, 0f));
        PartDefinition rHalf14 = rHalf13.addOrReplaceChild("rHalf14", CubeListBuilder.create().mirror(true).texOffs(0, 27).addBox(-3f, 0f, 0f, 3, 1, 3), PartPose.offsetAndRotation(-6f, -0.01f, 0f, 0f, 0.174533f, 0f));
        PartDefinition rHalf15 = rHalf14.addOrReplaceChild("rHalf15", CubeListBuilder.create().mirror(true).texOffs(18, 20).addBox(-4f, 0f, 0f, 4, 1, 3), PartPose.offsetAndRotation(-3f, -0.01f, 0f, 0f, 0.349066f, 0f));
        PartDefinition rHalf16 = rHalf15.addOrReplaceChild("rHalf16", CubeListBuilder.create().mirror(true).texOffs(18, 24).addBox(-3f, 0f, 0f, 3, 1, 3), PartPose.offsetAndRotation(-4f, 0.01f, 0f, 0f, 0.349066f, 0f));
        PartDefinition rHalf17 = rHalf16.addOrReplaceChild("rHalf17", CubeListBuilder.create().mirror(true).texOffs(0, 37).addBox(-6f, 0f, 0f, 6, 1, 3), PartPose.offsetAndRotation(-3f, 0.01f, 0f, 0f, 0.174533f, 0f));
        rHalf17.addOrReplaceChild("rHalf18", CubeListBuilder.create().mirror(true).texOffs(10, 2).addBox(-1f, 0f, 0f, 1, 1, 1), PartPose.offsetAndRotation(-6f, -0.02f, 0f, 0f, 1.047198f, 0f));
        PartDefinition rHalf20 = rHalf1.addOrReplaceChild("rHalf20", CubeListBuilder.create().mirror(true).texOffs(60, 0).addBox(-1f, 0f, 0f, 1, 5, 4), PartPose.offset(-7f, -2.5f, 4f));
        PartDefinition rHalf27 = rHalf20.addOrReplaceChild("rHalf27", CubeListBuilder.create().mirror(true).texOffs(18, 33).addBox(-2f, 0f, 0f, 2, 5, 4), PartPose.offset(-1f, 0f, 0f));
        PartDefinition rHalf28 = rHalf27.addOrReplaceChild("rHalf28", CubeListBuilder.create().mirror(true).texOffs(0, 51).addBox(0f, 0f, -4f, 2, 1, 4), PartPose.offsetAndRotation(-2f, 0.01f, 0f, 0f, -0.417134f, 0f));
        PartDefinition rHalf29 = rHalf28.addOrReplaceChild("rHalf29", CubeListBuilder.create().mirror(true).texOffs(8, 46).addBox(0f, 0f, -1f, 2, 1, 1), PartPose.offsetAndRotation(0f, 0f, -4f, 0f, -0.331613f, 0f));
        rHalf29.addOrReplaceChild("rHalf30", CubeListBuilder.create().mirror(true).texOffs(12, 51).addBox(0f, 0f, -3f, 1, 1, 4), PartPose.offset(0f, 0f, -2f));
        PartDefinition rHalf37 = rHalf27.addOrReplaceChild("rHalf37", CubeListBuilder.create().mirror(false).texOffs(0, 46).addBox(-2f, 0f, -4f, 2, 1, 4), PartPose.offsetAndRotation(-2f, 3.99f, 4f, 0f, 3.558726f, 0f));
        PartDefinition rHalf38 = rHalf37.addOrReplaceChild("rHalf38", CubeListBuilder.create().mirror(false).texOffs(8, 43).addBox(-2f, 0f, -1f, 2, 1, 1), PartPose.offsetAndRotation(0f, -0.01f, -4f, 0f, 0.331613f, 0f));
        rHalf38.addOrReplaceChild("rHalf39", CubeListBuilder.create().mirror(false).texOffs(12, 46).addBox(-1f, 0f, -3f, 1, 1, 4), PartPose.offset(0f, 0f, -2f));
        PartDefinition rHalf31 = rHalf27.addOrReplaceChild("rHalf31", CubeListBuilder.create().mirror(false).texOffs(0, 41).addBox(-2f, 0f, -4f, 2, 1, 4), PartPose.offsetAndRotation(-2f, 0.01f, 4f, 0f, 3.558726f, 0f));
        PartDefinition rHalf32 = rHalf31.addOrReplaceChild("rHalf32", CubeListBuilder.create().mirror(false).texOffs(8, 41).addBox(-2f, 0f, -1f, 2, 1, 1), PartPose.offsetAndRotation(0f, 0.01f, -4f, 0f, 0.331613f, 0f));
        rHalf32.addOrReplaceChild("rHalf33", CubeListBuilder.create().mirror(false).texOffs(12, 41).addBox(-1f, 0f, -3f, 1, 1, 4), PartPose.offset(0f, 0f, -2f));
        PartDefinition rHalf34 = rHalf27.addOrReplaceChild("rHalf34", CubeListBuilder.create().mirror(true).texOffs(0, 56).addBox(0f, 0f, -4f, 2, 2, 4), PartPose.offsetAndRotation(-2f, 4f, 0f, 0f, -0.417134f, 0f));
        PartDefinition rHalf35 = rHalf34.addOrReplaceChild("rHalf35", CubeListBuilder.create().mirror(true).texOffs(12, 56).addBox(0f, 0f, -3f, 2, 2, 3), PartPose.offsetAndRotation(0f, 0f, -4f, 0f, -0.331613f, 0f));
        rHalf35.addOrReplaceChild("rHalf36", CubeListBuilder.create().mirror(true).texOffs(15, 33).addBox(0f, 0f, -3f, 1, 1, 2), PartPose.offset(0f, 0f, -2f));
        PartDefinition rHalf21 = rHalf20.addOrReplaceChild("rHalf21", CubeListBuilder.create().mirror(true).texOffs(70, 0).addBox(0f, 0f, -4f, 1, 5, 4), PartPose.offsetAndRotation(-1f, 0f, 0f, 0f, -0.261799f, 0f));
        PartDefinition rHalf22 = rHalf21.addOrReplaceChild("rHalf22", CubeListBuilder.create().mirror(true).texOffs(80, 0).addBox(0f, 0f, -4f, 1, 5, 4), PartPose.offsetAndRotation(0f, 0f, -4f, 0f, -0.261799f, 0f));
        PartDefinition rHalf23 = rHalf22.addOrReplaceChild("rHalf23", CubeListBuilder.create().mirror(true).texOffs(50, 9).addBox(0f, 0f, 0f, 1, 3, 3), PartPose.offsetAndRotation(0f, 1f, -4f, 0f, -0.226893f, 0f));
        PartDefinition rHalf24 = rHalf23.addOrReplaceChild("rHalf24", CubeListBuilder.create().mirror(true).texOffs(58, 9).addBox(0f, 0f, 0f, 1, 3, 2), PartPose.offsetAndRotation(0f, 0f, 3f, 0f, 0.226893f, 0f));
        PartDefinition rHalf25 = rHalf24.addOrReplaceChild("rHalf25", CubeListBuilder.create().mirror(true).texOffs(64, 9).addBox(0f, 0f, 0f, 1, 3, 2), PartPose.offsetAndRotation(0f, 0f, 2f, 0f, 0.15708f, 0f));
        rHalf25.addOrReplaceChild("rHalf26", CubeListBuilder.create().mirror(true).texOffs(70, 9).addBox(0f, 0f, 0f, 1, 3, 2), PartPose.offsetAndRotation(0f, 0f, 2f, 0f, 0.174533f, 0f));
        PartDefinition rHalf40 = rHalf20.addOrReplaceChild("rHalf40", CubeListBuilder.create().mirror(false).texOffs(50, 0).addBox(-1f, 0f, -4f, 1, 5, 4), PartPose.offsetAndRotation(-1f, 0f, 4f, 0f, -2.879793f, 0f));
        PartDefinition rHalf41 = rHalf40.addOrReplaceChild("rHalf41", CubeListBuilder.create().mirror(false).texOffs(40, 1).addBox(-1f, 0f, -4f, 1, 5, 4), PartPose.offsetAndRotation(0f, 0f, -4f, 0f, 0.261799f, 0f));
        PartDefinition rHalf42 = rHalf41.addOrReplaceChild("rHalf42", CubeListBuilder.create().mirror(false).texOffs(29, 17).addBox(-1f, 0f, 0f, 1, 3, 3), PartPose.offsetAndRotation(0f, 1f, -4f, 0f, 0.226893f, 0f));
        PartDefinition rHalf43 = rHalf42.addOrReplaceChild("rHalf43", CubeListBuilder.create().mirror(false).texOffs(38, 10).addBox(-1f, 0f, 0f, 1, 3, 2), PartPose.offsetAndRotation(0f, 0f, 3f, 0f, -0.226893f, 0f));
        PartDefinition rHalf44 = rHalf43.addOrReplaceChild("rHalf44", CubeListBuilder.create().mirror(false).texOffs(44, 10).addBox(-1f, 0f, 0f, 1, 3, 2), PartPose.offsetAndRotation(0f, 0f, 2f, 0f, -0.15708f, 0f));
        rHalf44.addOrReplaceChild("rHalf45", CubeListBuilder.create().mirror(false).texOffs(34, 15).addBox(-1f, 0f, 0f, 1, 3, 2), PartPose.offsetAndRotation(0f, 0f, 2f, 0f, -0.174533f, 0f));
        PartDefinition rHalf46 = rHalf1.addOrReplaceChild("rHalf46", CubeListBuilder.create().mirror(true).texOffs(16, 25).addBox(0f, 0f, 0f, 0, 0, 0), PartPose.offsetAndRotation(-4.7f, 0f, 4.4f, 0f, -0.174533f, 0f));
        PartDefinition rHalf47 = rHalf46.addOrReplaceChild("rHalf47", CubeListBuilder.create().mirror(true).texOffs(45, 15).addBox(-1f, 0f, -4f, 1, 1, 2), PartPose.offsetAndRotation(-0.5f, -1.5f, -1f, -0.488692f, 0f, 0f));
        rHalf47.addOrReplaceChild("rHalf50", CubeListBuilder.create().mirror(true).texOffs(40, 15).addBox(-1f, 0f, 0f, 1, 1, 3), PartPose.offset(0.2f, -0.2f, -2f));
        rHalf47.addOrReplaceChild("rHalf48", CubeListBuilder.create().mirror(true).texOffs(45, 19).addBox(-1f, 0f, 0f, 1, 1, 3), PartPose.offset(-0.2f, 0.2f, -2f));
        rHalf47.addOrReplaceChild("rHalf49", CubeListBuilder.create().mirror(true).texOffs(48, 15).addBox(-1f, 0f, 0f, 1, 1, 3), PartPose.offset(-0.2f, -0.2f, -2f));
        rHalf47.addOrReplaceChild("rHalf51", CubeListBuilder.create().mirror(true).texOffs(37, 19).addBox(-1f, 0f, 0f, 1, 1, 3), PartPose.offset(0.2f, 0.2f, -2f));
        PartDefinition rHalf52 = rHalf46.addOrReplaceChild("rHalf52", CubeListBuilder.create().mirror(true).texOffs(45, 15).addBox(-1f, 0f, -4f, 1, 1, 2), PartPose.offsetAndRotation(-0.5f, -2f, 1f, -0.610865f, 0f, 0f));
        rHalf52.addOrReplaceChild("rHalf54", CubeListBuilder.create().mirror(true).texOffs(48, 15).addBox(-1f, 0f, 0f, 1, 1, 3), PartPose.offset(-0.2f, -0.2f, -2f));
        rHalf52.addOrReplaceChild("rHalf55", CubeListBuilder.create().mirror(true).texOffs(40, 15).addBox(-1f, 0f, 0f, 1, 1, 3), PartPose.offset(0.2f, -0.2f, -2f));
        rHalf52.addOrReplaceChild("rHalf56", CubeListBuilder.create().mirror(true).texOffs(37, 19).addBox(-1f, 0f, 0f, 1, 1, 3), PartPose.offset(0.2f, 0.2f, -2f));
        rHalf52.addOrReplaceChild("rHalf53", CubeListBuilder.create().mirror(true).texOffs(45, 19).addBox(-1f, 0f, 0f, 1, 1, 3), PartPose.offset(-0.2f, 0.2f, -2f));
        PartDefinition rHalf57 = rHalf46.addOrReplaceChild("rHalf57", CubeListBuilder.create().mirror(true).texOffs(45, 15).addBox(-1f, 0f, -4f, 1, 1, 2), PartPose.offsetAndRotation(-0.5f, -2.5f, 3f, -0.698132f, 0f, 0f));
        rHalf57.addOrReplaceChild("rHalf58", CubeListBuilder.create().mirror(true).texOffs(45, 19).addBox(-1f, 0f, 0f, 1, 1, 3), PartPose.offset(-0.2f, 0.2f, -2f));
        rHalf57.addOrReplaceChild("rHalf61", CubeListBuilder.create().mirror(true).texOffs(37, 19).addBox(-1f, 0f, 0f, 1, 1, 3), PartPose.offset(0.2f, 0.2f, -2f));
        rHalf57.addOrReplaceChild("rHalf59", CubeListBuilder.create().mirror(true).texOffs(48, 15).addBox(-1f, 0f, 0f, 1, 1, 3), PartPose.offset(-0.2f, -0.2f, -2f));
        rHalf57.addOrReplaceChild("rHalf60", CubeListBuilder.create().mirror(true).texOffs(40, 15).addBox(-1f, 0f, 0f, 1, 1, 3), PartPose.offset(0.2f, -0.2f, -2f));
        PartDefinition rHalf2 = rHalf1.addOrReplaceChild("rHalf2", CubeListBuilder.create().mirror(true).texOffs(32, 10).addBox(-1f, 0f, 0f, 1, 3, 2), PartPose.offset(0f, 0f, -4f));
        PartDefinition rHalf4 = rHalf2.addOrReplaceChild("rHalf4", CubeListBuilder.create().mirror(true).texOffs(0, 10).addBox(-6f, 0f, 0f, 6, 2, 1), PartPose.offsetAndRotation(-1f, -3f, 0f, 0f, 1.047198f, 0f));
        rHalf4.addOrReplaceChild("rHalf6", CubeListBuilder.create().mirror(true).texOffs(36, 0).addBox(0f, 0f, 0f, 2, 4, 1), PartPose.offset(-2f, 2f, 0f));
        rHalf4.addOrReplaceChild("rHalf5", CubeListBuilder.create().mirror(true).texOffs(0, 25).addBox(0f, -1f, 0f, 5, 1, 1), PartPose.offsetAndRotation(-6f, 2f, 0f, 0f, 0f, 0.244346f));
        PartDefinition rHalf7 = rHalf4.addOrReplaceChild("rHalf7", CubeListBuilder.create().mirror(true).texOffs(0, 20).addBox(-3f, 0f, 0f, 3, 2, 3), PartPose.offsetAndRotation(-6f, -0.01f, 0f, 0f, 0.174533f, 0f));
        PartDefinition rHalf8 = rHalf7.addOrReplaceChild("rHalf8", CubeListBuilder.create().mirror(true).texOffs(18, 9).addBox(-4f, 0f, 0f, 4, 2, 3), PartPose.offsetAndRotation(-3f, -0.01f, 0f, 0f, 0.349066f, 0f));
        PartDefinition rHalf9 = rHalf8.addOrReplaceChild("rHalf9", CubeListBuilder.create().mirror(true).texOffs(0, 0).addBox(-3f, 0f, 0f, 3, 6, 4), PartPose.offsetAndRotation(-4f, 0.01f, 0f, 0f, 0.349066f, 0f));
        PartDefinition rHalf10 = rHalf9.addOrReplaceChild("rHalf10", CubeListBuilder.create().mirror(true).texOffs(18, 0).addBox(-6f, 0f, 0f, 6, 6, 3), PartPose.offsetAndRotation(-3f, 0.01f, 0f, 0f, 0.174533f, 0f));
        rHalf10.addOrReplaceChild("rHalf11", CubeListBuilder.create().mirror(true).texOffs(36, 5).addBox(-1f, 0f, 0f, 1, 6, 1), PartPose.offsetAndRotation(-6f, -0.02f, 0f, 0f, 1.047198f, 0f));
        rHalf2.addOrReplaceChild("rHalf3", CubeListBuilder.create().mirror(true).texOffs(0, 0).addBox(-1f, 0f, 0f, 1, 3, 1), PartPose.offset(0f, -3f, 0.3f));
        PartDefinition rHalf62 = rHalf1.addOrReplaceChild("rHalf62", CubeListBuilder.create().mirror(false).texOffs(28, 0).addBox(-0.1f, 0f, 0f, 0, 0, 0), PartPose.offset(-1f, 1f, 2.5f));
        PartDefinition rHalf66 = rHalf62.addOrReplaceChild("rHalf66", CubeListBuilder.create().mirror(true).texOffs(20, 32).addBox(0f, -1f, 0f, 1, 1, 10), PartPose.offsetAndRotation(-3f, 2.5f, -9.5f, 0f, 0f, 0.610865f));
        rHalf66.addOrReplaceChild("rHalf67", CubeListBuilder.create().mirror(true).texOffs(18, 43).addBox(0f, 0f, 0f, 1, 1, 10), PartPose.offset(0f, -1.5f, 0f));
        PartDefinition rHalf63 = rHalf62.addOrReplaceChild("rHalf63", CubeListBuilder.create().mirror(false).texOffs(20, 32).addBox(0f, 0f, 0f, 1, 1, 10), PartPose.offsetAndRotation(-3f, -2f, -9.5f, 0f, 0f, -0.610865f));
        rHalf63.addOrReplaceChild("rHalf65", CubeListBuilder.create().mirror(false).texOffs(19, 54).addBox(-2f, 0f, -0.3f, 2, 2, 3), PartPose.offsetAndRotation(1.5f, 0f, 10.6f, -1.570796f, 0f, 0f));
        rHalf63.addOrReplaceChild("rHalf64", CubeListBuilder.create().mirror(true).texOffs(18, 43).addBox(0f, 0f, 0f, 1, 1, 10), PartPose.offset(0f, 0.5f, 0f));
        PartDefinition rHalf68 = rHalf62.addOrReplaceChild("rHalf68", CubeListBuilder.create().mirror(false).texOffs(23, 54).addBox(-0.5f, -0.5f, 0f, 3, 3, 6), PartPose.offset(-5f, 3.5f, -4.5f));
        rHalf68.addOrReplaceChild("rHalf72", CubeListBuilder.create().mirror(false).texOffs(56, 14).addBox(0f, 0f, 0f, 2, 2, 3), PartPose.offset(-1f, 1f, 1f));
        rHalf68.addOrReplaceChild("rHalf69", CubeListBuilder.create().mirror(false).texOffs(34, 24).addBox(-0.5f, 0.1f, 0f, 1, 1, 5), PartPose.offset(1f, 1f, -5f));
        rHalf68.addOrReplaceChild("rHalf71", CubeListBuilder.create().mirror(true).texOffs(34, 24).addBox(-0.5f, 0.1f, 0f, 1, 1, 5), PartPose.offsetAndRotation(1f, 1f, -5f, 0f, 0f, -2.094395f));
        rHalf68.addOrReplaceChild("rHalf74", CubeListBuilder.create().mirror(false).texOffs(24, 24).addBox(-2f, 0f, 0f, 2, 2, 6), PartPose.offsetAndRotation(0f, 0f, 3.5f, 0.785398f, 1.570796f, 0f));
        rHalf68.addOrReplaceChild("rHalf73", CubeListBuilder.create().mirror(false).texOffs(8, 51).addBox(0f, 0f, 0f, 2, 2, 2), PartPose.offset(0f, 0f, 6f));
        rHalf68.addOrReplaceChild("rHalf70", CubeListBuilder.create().mirror(false).texOffs(34, 24).addBox(-0.5f, 0.1f, 0f, 1, 1, 5), PartPose.offsetAndRotation(1f, 1f, -5f, 0f, 0f, 2.094395f));
        return LayerDefinition.create(mesh, 128, 64);
    }
}

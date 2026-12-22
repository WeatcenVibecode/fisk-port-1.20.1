package com.fiskmods.heroes.client.treadmill;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/** Original {@code ModelTreadmill}, converted part for part. */
final class TreadmillModel {
    private TreadmillModel() {}

    static ModelPart bake() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition base = root.addOrReplaceChild("base", CubeListBuilder.create().mirror(false).texOffs(29, 0).addBox(-6f, -2f, -11.5f, 12, 2, 23), PartPose.offset(0f, 22.7f, 5f));
        PartDefinition track1 = base.addOrReplaceChild("track1", CubeListBuilder.create().mirror(false).texOffs(0, 0).addBox(-6f, -0.5f, -1f, 12, 1, 1), PartPose.offset(0f, -2.25f, 11f));
        PartDefinition track2 = track1.addOrReplaceChild("track2", CubeListBuilder.create().mirror(false).texOffs(0, 0).addBox(-6f, -0.5f, -1f, 12, 1, 1), PartPose.offset(0f, 0f, -1f));
        PartDefinition track3 = track2.addOrReplaceChild("track3", CubeListBuilder.create().mirror(false).texOffs(0, 0).addBox(-6f, -0.5f, -1f, 12, 1, 1), PartPose.offset(0f, 0f, -1f));
        PartDefinition track4 = track3.addOrReplaceChild("track4", CubeListBuilder.create().mirror(false).texOffs(0, 0).addBox(-6f, -0.5f, -1f, 12, 1, 1), PartPose.offset(0f, 0f, -1f));
        PartDefinition track5 = track4.addOrReplaceChild("track5", CubeListBuilder.create().mirror(false).texOffs(0, 0).addBox(-6f, -0.5f, -1f, 12, 1, 1), PartPose.offset(0f, 0f, -1f));
        PartDefinition track6 = track5.addOrReplaceChild("track6", CubeListBuilder.create().mirror(false).texOffs(0, 0).addBox(-6f, -0.5f, -1f, 12, 1, 1), PartPose.offset(0f, 0f, -1f));
        PartDefinition track6_1 = track6.addOrReplaceChild("track6_1", CubeListBuilder.create().mirror(false).texOffs(0, 0).addBox(-6f, -0.5f, -1f, 12, 1, 1), PartPose.offset(0f, 0f, -1f));
        PartDefinition track7 = track6_1.addOrReplaceChild("track7", CubeListBuilder.create().mirror(false).texOffs(0, 0).addBox(-6f, -0.5f, -1f, 12, 1, 1), PartPose.offset(0f, 0f, -1f));
        PartDefinition track8 = track7.addOrReplaceChild("track8", CubeListBuilder.create().mirror(false).texOffs(0, 0).addBox(-6f, -0.5f, -1f, 12, 1, 1), PartPose.offset(0f, 0f, -1f));
        PartDefinition track9 = track8.addOrReplaceChild("track9", CubeListBuilder.create().mirror(false).texOffs(0, 0).addBox(-6f, -0.5f, -1f, 12, 1, 1), PartPose.offset(0f, 0f, -1f));
        PartDefinition track10 = track9.addOrReplaceChild("track10", CubeListBuilder.create().mirror(false).texOffs(0, 0).addBox(-6f, -0.5f, -1f, 12, 1, 1), PartPose.offset(0f, 0f, -1f));
        PartDefinition track11 = track10.addOrReplaceChild("track11", CubeListBuilder.create().mirror(false).texOffs(0, 0).addBox(-6f, -0.5f, -1f, 12, 1, 1), PartPose.offset(0f, 0f, -1f));
        PartDefinition track12 = track11.addOrReplaceChild("track12", CubeListBuilder.create().mirror(false).texOffs(0, 0).addBox(-6f, -0.5f, -1f, 12, 1, 1), PartPose.offset(0f, 0f, -1f));
        PartDefinition track13 = track12.addOrReplaceChild("track13", CubeListBuilder.create().mirror(false).texOffs(0, 0).addBox(-6f, -0.5f, -1f, 12, 1, 1), PartPose.offset(0f, 0f, -1f));
        PartDefinition track14 = track13.addOrReplaceChild("track14", CubeListBuilder.create().mirror(false).texOffs(0, 0).addBox(-6f, -0.5f, -1f, 12, 1, 1), PartPose.offset(0f, 0f, -1f));
        PartDefinition track15 = track14.addOrReplaceChild("track15", CubeListBuilder.create().mirror(false).texOffs(0, 0).addBox(-6f, -0.5f, -1f, 12, 1, 1), PartPose.offset(0f, 0f, -1f));
        PartDefinition track16 = track15.addOrReplaceChild("track16", CubeListBuilder.create().mirror(false).texOffs(0, 0).addBox(-6f, -0.5f, -1f, 12, 1, 1), PartPose.offset(0f, 0f, -1f));
        PartDefinition track17 = track16.addOrReplaceChild("track17", CubeListBuilder.create().mirror(false).texOffs(0, 0).addBox(-6f, -0.5f, -1f, 12, 1, 1), PartPose.offset(0f, 0f, -1f));
        PartDefinition track18 = track17.addOrReplaceChild("track18", CubeListBuilder.create().mirror(false).texOffs(0, 0).addBox(-6f, -0.5f, -1f, 12, 1, 1), PartPose.offset(0f, 0f, -1f));
        PartDefinition track19 = track18.addOrReplaceChild("track19", CubeListBuilder.create().mirror(false).texOffs(0, 0).addBox(-6f, -0.5f, -1f, 12, 1, 1), PartPose.offset(0f, 0f, -1f));
        PartDefinition track20 = track19.addOrReplaceChild("track20", CubeListBuilder.create().mirror(false).texOffs(0, 0).addBox(-6f, -0.5f, -1f, 12, 1, 1), PartPose.offset(0f, 0f, -1f));
        PartDefinition track21 = track20.addOrReplaceChild("track21", CubeListBuilder.create().mirror(false).texOffs(0, 0).addBox(-6f, -0.5f, -1f, 12, 1, 1), PartPose.offset(0f, 0f, -1f));
        PartDefinition track22 = track21.addOrReplaceChild("track22", CubeListBuilder.create().mirror(false).texOffs(0, 0).addBox(-6f, -0.5f, -1f, 12, 1, 1), PartPose.offsetAndRotation(0f, 0f, -1f, 0.785398f, 0f, 0f));
        PartDefinition track23 = track22.addOrReplaceChild("track23", CubeListBuilder.create().mirror(false).texOffs(0, 0).addBox(-6f, -0.5f, -1f, 12, 1, 1), PartPose.offsetAndRotation(0f, 0f, -1f, 0.785398f, 0f, 0f));
        PartDefinition track24 = track23.addOrReplaceChild("track24", CubeListBuilder.create().mirror(false).texOffs(0, 0).addBox(-6f, -0.5f, -1f, 12, 1, 1), PartPose.offsetAndRotation(0f, 0f, -1f, 0.785398f, 0f, 0f));
        PartDefinition track25 = track24.addOrReplaceChild("track25", CubeListBuilder.create().mirror(false).texOffs(0, 0).addBox(-6f, -0.5f, -1f, 12, 1, 1), PartPose.offsetAndRotation(0f, 0f, -1f, 0.785398f, 0f, 0f));
        PartDefinition track26 = track25.addOrReplaceChild("track26", CubeListBuilder.create().mirror(false).texOffs(0, 0).addBox(-6f, -0.5f, -1f, 12, 1, 1), PartPose.offset(0f, 0f, -1f));
        PartDefinition track27 = track26.addOrReplaceChild("track27", CubeListBuilder.create().mirror(false).texOffs(0, 0).addBox(-6f, -0.5f, -1f, 12, 1, 1), PartPose.offset(0f, 0f, -1f));
        PartDefinition track28 = track27.addOrReplaceChild("track28", CubeListBuilder.create().mirror(false).texOffs(0, 0).addBox(-6f, -0.5f, -1f, 12, 1, 1), PartPose.offset(0f, 0f, -1f));
        PartDefinition track29 = track28.addOrReplaceChild("track29", CubeListBuilder.create().mirror(false).texOffs(0, 0).addBox(-6f, -0.5f, -1f, 12, 1, 1), PartPose.offset(0f, 0f, -1f));
        PartDefinition track30 = track29.addOrReplaceChild("track30", CubeListBuilder.create().mirror(false).texOffs(0, 0).addBox(-6f, -0.5f, -1f, 12, 1, 1), PartPose.offset(0f, 0f, -1f));
        PartDefinition track31 = track30.addOrReplaceChild("track31", CubeListBuilder.create().mirror(false).texOffs(0, 0).addBox(-6f, -0.5f, -1f, 12, 1, 1), PartPose.offset(0f, 0f, -1f));
        PartDefinition track32 = track31.addOrReplaceChild("track32", CubeListBuilder.create().mirror(false).texOffs(0, 0).addBox(-6f, -0.5f, -1f, 12, 1, 1), PartPose.offset(0f, 0f, -1f));
        PartDefinition track33 = track32.addOrReplaceChild("track33", CubeListBuilder.create().mirror(false).texOffs(0, 0).addBox(-6f, -0.5f, -1f, 12, 1, 1), PartPose.offset(0f, 0f, -1f));
        PartDefinition track34 = track33.addOrReplaceChild("track34", CubeListBuilder.create().mirror(false).texOffs(0, 0).addBox(-6f, -0.5f, -1f, 12, 1, 1), PartPose.offset(0f, 0f, -1f));
        PartDefinition track35 = track34.addOrReplaceChild("track35", CubeListBuilder.create().mirror(false).texOffs(0, 0).addBox(-6f, -0.5f, -1f, 12, 1, 1), PartPose.offset(0f, 0f, -1f));
        PartDefinition track36 = track35.addOrReplaceChild("track36", CubeListBuilder.create().mirror(false).texOffs(0, 0).addBox(-6f, -0.5f, -1f, 12, 1, 1), PartPose.offset(0f, 0f, -1f));
        PartDefinition track37 = track36.addOrReplaceChild("track37", CubeListBuilder.create().mirror(false).texOffs(0, 0).addBox(-6f, -0.5f, -1f, 12, 1, 1), PartPose.offset(0f, 0f, -1f));
        PartDefinition track38 = track37.addOrReplaceChild("track38", CubeListBuilder.create().mirror(false).texOffs(0, 0).addBox(-6f, -0.5f, -1f, 12, 1, 1), PartPose.offset(0f, 0f, -1f));
        PartDefinition track39 = track38.addOrReplaceChild("track39", CubeListBuilder.create().mirror(false).texOffs(0, 0).addBox(-6f, -0.5f, -1f, 12, 1, 1), PartPose.offset(0f, 0f, -1f));
        PartDefinition track40 = track39.addOrReplaceChild("track40", CubeListBuilder.create().mirror(false).texOffs(0, 0).addBox(-6f, -0.5f, -1f, 12, 1, 1), PartPose.offset(0f, 0f, -1f));
        PartDefinition track41 = track40.addOrReplaceChild("track41", CubeListBuilder.create().mirror(false).texOffs(0, 0).addBox(-6f, -0.5f, -1f, 12, 1, 1), PartPose.offset(0f, 0f, -1f));
        PartDefinition track42 = track41.addOrReplaceChild("track42", CubeListBuilder.create().mirror(false).texOffs(0, 0).addBox(-6f, -0.5f, -1f, 12, 1, 1), PartPose.offset(0f, 0f, -1f));
        PartDefinition track43 = track42.addOrReplaceChild("track43", CubeListBuilder.create().mirror(false).texOffs(0, 0).addBox(-6f, -0.5f, -1f, 12, 1, 1), PartPose.offset(0f, 0f, -1f));
        PartDefinition track44 = track43.addOrReplaceChild("track44", CubeListBuilder.create().mirror(false).texOffs(0, 0).addBox(-6f, -0.5f, -1f, 12, 1, 1), PartPose.offset(0f, 0f, -1f));
        PartDefinition track45 = track44.addOrReplaceChild("track45", CubeListBuilder.create().mirror(false).texOffs(0, 0).addBox(-6f, -0.5f, -1f, 12, 1, 1), PartPose.offset(0f, 0f, -1f));
        PartDefinition track46 = track45.addOrReplaceChild("track46", CubeListBuilder.create().mirror(false).texOffs(0, 0).addBox(-6f, -0.5f, -1f, 12, 1, 1), PartPose.offset(0f, 0f, -1f));
        PartDefinition track47 = track46.addOrReplaceChild("track47", CubeListBuilder.create().mirror(false).texOffs(0, 0).addBox(-6f, -0.5f, -1f, 12, 1, 1), PartPose.offsetAndRotation(0f, 0f, -1f, 0.785398f, 0f, 0f));
        PartDefinition track48 = track47.addOrReplaceChild("track48", CubeListBuilder.create().mirror(false).texOffs(0, 0).addBox(-6f, -0.5f, -1f, 12, 1, 1), PartPose.offsetAndRotation(0f, 0f, -1f, 0.785398f, 0f, 0f));
        track48.addOrReplaceChild("track49", CubeListBuilder.create().mirror(false).texOffs(0, 0).addBox(-6f, -0.5f, -1f, 12, 1, 1), PartPose.offsetAndRotation(0f, 0f, -1f, 0.785398f, 0f, 0f));
        PartDefinition baseL = base.addOrReplaceChild("baseL", CubeListBuilder.create().mirror(true).texOffs(0, 28).addBox(0.1f, -1.5f, -12f, 1, 3, 24), PartPose.offset(6f, -0.7f, 0f));
        PartDefinition lowerFrameL = baseL.addOrReplaceChild("lowerFrameL", CubeListBuilder.create().mirror(false).texOffs(0, 2).addBox(-1f, -1f, -15f, 2, 1, 25), PartPose.offset(1f, 2f, 2.5f));
        lowerFrameL.addOrReplaceChild("wheelL3", CubeListBuilder.create().mirror(true).texOffs(0, 2).addBox(0f, -1f, -1f, 1, 2, 2), PartPose.offset(-0.3f, -2.1f, -4.25f));
        PartDefinition frontFrameL = lowerFrameL.addOrReplaceChild("frontFrameL", CubeListBuilder.create().mirror(false).texOffs(6, 2).addBox(-1f, -2.6f, -1f, 2, 3, 1), PartPose.offset(0f, -1f, -14.5f));
        frontFrameL.addOrReplaceChild("upperFrameL", CubeListBuilder.create().mirror(false).texOffs(0, 2).addBox(-1f, -1f, -15f, 2, 1, 25), PartPose.offset(0f, -2.2f, 14.5f));
        lowerFrameL.addOrReplaceChild("wheelL6", CubeListBuilder.create().mirror(true).texOffs(0, 2).addBox(0f, -1f, -1f, 1, 2, 2), PartPose.offset(-0.3f, -2.1f, 7f));
        lowerFrameL.addOrReplaceChild("wheelL4", CubeListBuilder.create().mirror(true).texOffs(0, 2).addBox(0f, -1f, -1f, 1, 2, 2), PartPose.offset(-0.3f, -2.1f, -0.5f));
        lowerFrameL.addOrReplaceChild("wheelL5", CubeListBuilder.create().mirror(true).texOffs(0, 2).addBox(0f, -1f, -1f, 1, 2, 2), PartPose.offset(-0.3f, -2.1f, 3.25f));
        lowerFrameL.addOrReplaceChild("wheelL2", CubeListBuilder.create().mirror(true).texOffs(0, 2).addBox(0f, -1f, -1f, 1, 2, 2), PartPose.offset(-0.3f, -2.1f, -8.25f));
        lowerFrameL.addOrReplaceChild("wheelL1", CubeListBuilder.create().mirror(true).texOffs(0, 2).addBox(0f, -1f, -1f, 1, 2, 2), PartPose.offset(-0.3f, -2.1f, -12f));
        lowerFrameL.addOrReplaceChild("backFrameL", CubeListBuilder.create().mirror(false).texOffs(6, 2).addBox(-1f, -2.6f, 0f, 2, 3, 1), PartPose.offset(0f, -1f, 9.5f));
        PartDefinition baseR = base.addOrReplaceChild("baseR", CubeListBuilder.create().mirror(false).texOffs(0, 28).addBox(-1.1f, -1.5f, -12f, 1, 3, 24), PartPose.offset(-6f, -0.7f, 0f));
        PartDefinition lowerFrameR = baseR.addOrReplaceChild("lowerFrameR", CubeListBuilder.create().mirror(false).texOffs(0, 2).addBox(-1f, -1f, -15f, 2, 1, 25), PartPose.offset(-1f, 2f, 2.5f));
        lowerFrameR.addOrReplaceChild("wheelR2", CubeListBuilder.create().mirror(false).texOffs(0, 2).addBox(-1f, -1f, -1f, 1, 2, 2), PartPose.offset(0.3f, -2.1f, -8.25f));
        lowerFrameR.addOrReplaceChild("wheelR6", CubeListBuilder.create().mirror(false).texOffs(0, 2).addBox(-1f, -1f, -1f, 1, 2, 2), PartPose.offset(0.3f, -2.1f, 7f));
        lowerFrameR.addOrReplaceChild("backFrameR", CubeListBuilder.create().mirror(false).texOffs(6, 2).addBox(-1f, -2.6f, 0f, 2, 3, 1), PartPose.offset(0f, -1f, 9.5f));
        lowerFrameR.addOrReplaceChild("wheelR1", CubeListBuilder.create().mirror(false).texOffs(0, 2).addBox(-1f, -1f, -1f, 1, 2, 2), PartPose.offset(0.3f, -2.1f, -12f));
        lowerFrameR.addOrReplaceChild("wheelR5", CubeListBuilder.create().mirror(false).texOffs(0, 2).addBox(-1f, -1f, -1f, 1, 2, 2), PartPose.offset(0.3f, -2.1f, 3.25f));
        lowerFrameR.addOrReplaceChild("wheelR4", CubeListBuilder.create().mirror(false).texOffs(0, 2).addBox(-1f, -1f, -1f, 1, 2, 2), PartPose.offset(0.3f, -2.1f, -0.5f));
        lowerFrameR.addOrReplaceChild("wheelR3", CubeListBuilder.create().mirror(false).texOffs(0, 2).addBox(-1f, -1f, -1f, 1, 2, 2), PartPose.offset(0.3f, -2.1f, -4.25f));
        PartDefinition frontFrameR = lowerFrameR.addOrReplaceChild("frontFrameR", CubeListBuilder.create().mirror(false).texOffs(6, 2).addBox(-1f, -2.6f, -1f, 2, 3, 1), PartPose.offset(0f, -1f, -14.5f));
        PartDefinition upperFrameR = frontFrameR.addOrReplaceChild("upperFrameR", CubeListBuilder.create().mirror(false).texOffs(0, 2).addBox(-1f, -1f, -15f, 2, 1, 25), PartPose.offset(0f, -2.2f, 14.5f));
        upperFrameR.addOrReplaceChild("bar2", CubeListBuilder.create().mirror(false).texOffs(0, 6).addBox(-0.5f, -8f, 0f, 1, 8, 1), PartPose.offset(0f, -1f, 0f));
        PartDefinition bar1 = upperFrameR.addOrReplaceChild("bar1", CubeListBuilder.create().mirror(false).texOffs(0, 6).addBox(-0.5f, -8f, -1f, 1, 8, 1), PartPose.offset(0f, -1f, -5f));
        PartDefinition controlPanel = bar1.addOrReplaceChild("controlPanel", CubeListBuilder.create().mirror(false).texOffs(4, 2).addBox(0f, -3.5f, -4f, 1, 5, 8), PartPose.offsetAndRotation(0f, -7f, 2.5f, 0f, 0f, -0.436332f));
        PartDefinition controlPanelConnectorR = controlPanel.addOrReplaceChild("controlPanelConnectorR", CubeListBuilder.create().mirror(false).texOffs(4, 6).addBox(-0.5f, 0f, -0.5f, 1, 3, 1), PartPose.offsetAndRotation(0f, -1f, -3.5f, -1.570796f, 0.087266f, 0f));
        controlPanelConnectorR.addOrReplaceChild("controlPanelR", CubeListBuilder.create().mirror(false).texOffs(0, 15).addBox(0f, -2f, -2f, 1, 4, 4), PartPose.offsetAndRotation(0f, 3f, 0f, 1.570796f, 0f, 0f));
        PartDefinition controlPanelConnectorL = controlPanel.addOrReplaceChild("controlPanelConnectorL", CubeListBuilder.create().mirror(false).texOffs(4, 6).addBox(-0.5f, -3f, -0.5f, 1, 3, 1), PartPose.offsetAndRotation(0f, -1f, 3.5f, -1.570796f, -0.087266f, 0f));
        controlPanelConnectorL.addOrReplaceChild("controlPanelL", CubeListBuilder.create().mirror(false).texOffs(10, 15).addBox(0f, -2f, -2f, 1, 4, 4), PartPose.offsetAndRotation(0f, -3f, 0f, 1.570796f, 0f, 0f));
        return LayerDefinition.create(mesh, 128, 64).bakeRoot();
    }

    static ModelPart track1(ModelPart root) {
        return root.getChild("base").getChild("track1");
    }

    static ModelPart track21(ModelPart root) {
        return root.getChild("base").getChild("track1").getChild("track2").getChild("track3").getChild("track4").getChild("track5").getChild("track6").getChild("track6_1").getChild("track7").getChild("track8").getChild("track9").getChild("track10").getChild("track11").getChild("track12").getChild("track13").getChild("track14").getChild("track15").getChild("track16").getChild("track17").getChild("track18").getChild("track19").getChild("track20").getChild("track21");
    }

    static ModelPart track25(ModelPart root) {
        return root.getChild("base").getChild("track1").getChild("track2").getChild("track3").getChild("track4").getChild("track5").getChild("track6").getChild("track6_1").getChild("track7").getChild("track8").getChild("track9").getChild("track10").getChild("track11").getChild("track12").getChild("track13").getChild("track14").getChild("track15").getChild("track16").getChild("track17").getChild("track18").getChild("track19").getChild("track20").getChild("track21").getChild("track22").getChild("track23").getChild("track24").getChild("track25");
    }

    static ModelPart track46(ModelPart root) {
        return root.getChild("base").getChild("track1").getChild("track2").getChild("track3").getChild("track4").getChild("track5").getChild("track6").getChild("track6_1").getChild("track7").getChild("track8").getChild("track9").getChild("track10").getChild("track11").getChild("track12").getChild("track13").getChild("track14").getChild("track15").getChild("track16").getChild("track17").getChild("track18").getChild("track19").getChild("track20").getChild("track21").getChild("track22").getChild("track23").getChild("track24").getChild("track25").getChild("track26").getChild("track27").getChild("track28").getChild("track29").getChild("track30").getChild("track31").getChild("track32").getChild("track33").getChild("track34").getChild("track35").getChild("track36").getChild("track37").getChild("track38").getChild("track39").getChild("track40").getChild("track41").getChild("track42").getChild("track43").getChild("track44").getChild("track45").getChild("track46");
    }
}

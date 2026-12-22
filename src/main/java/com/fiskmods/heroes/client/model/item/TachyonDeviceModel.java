package com.fiskmods.heroes.client.model.item;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/** The original {@code ModelTachyonDevice}, part for part (generated from it). */
public final class TachyonDeviceModel {
    private TachyonDeviceModel() {}

    public static LayerDefinition create() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition shape1 = root.addOrReplaceChild("shape1", CubeListBuilder.create().texOffs(10, 0).addBox(-1.5F, -7.0F, -1.0F, 3F, 2F, 2F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition shape3 = shape1.addOrReplaceChild("shape3", CubeListBuilder.create().texOffs(10, 0).addBox(-1.5F, -7.0F, -1.0F, 3F, 2F, 2F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, (float) Math.PI));
        PartDefinition shape20 = shape3.addOrReplaceChild("shape20", CubeListBuilder.create().texOffs(4, 0).mirror().addBox(-1.0F, 0.0F, -0.5F, 1F, 1F, 1F),
                PartPose.offsetAndRotation(-1.5F, -6.5F, 0.0F, 0.0F, 0.0F, (float) (-Math.PI / 18)));
        PartDefinition shape21 = shape20.addOrReplaceChild("shape21", CubeListBuilder.create().texOffs(0, 0).mirror().addBox(-1.0F, 0.0F, -0.5F, 1F, 1F, 1F),
                PartPose.offsetAndRotation(-1.0F, 0.0F, 0.0F, 0.0F, 0.0F, (float) (-Math.PI / 18)));
        PartDefinition shape22 = shape21.addOrReplaceChild("shape22", CubeListBuilder.create().texOffs(0, 0).mirror().addBox(-1.0F, 0.0F, -0.5F, 1F, 1F, 1F),
                PartPose.offsetAndRotation(-1.0F, 0.0F, 0.0F, 0.0F, 0.0F, (float) (-Math.PI / 18)));
        PartDefinition shape23 = shape22.addOrReplaceChild("shape23", CubeListBuilder.create().texOffs(0, 0).mirror().addBox(-1.0F, 0.0F, -0.5F, 1F, 1F, 1F),
                PartPose.offsetAndRotation(-1.0F, 0.0F, 0.0F, 0.0F, 0.0F, (float) (-Math.PI / 18)));
        PartDefinition shape24 = shape23.addOrReplaceChild("shape24", CubeListBuilder.create().texOffs(0, 0).mirror().addBox(-1.0F, 0.0F, -0.5F, 1F, 1F, 1F),
                PartPose.offsetAndRotation(-1.0F, 0.0F, 0.0F, 0.0F, 0.0F, (float) (-Math.PI / 18)));
        PartDefinition shape25 = shape24.addOrReplaceChild("shape25", CubeListBuilder.create().texOffs(0, 0).mirror().addBox(-1.0F, 0.0F, -0.5F, 1F, 1F, 1F),
                PartPose.offsetAndRotation(-1.0F, 0.0F, 0.0F, 0.0F, 0.0F, (float) (-Math.PI / 18)));
        PartDefinition shape26 = shape25.addOrReplaceChild("shape26", CubeListBuilder.create().texOffs(0, 0).mirror().addBox(-1.0F, 0.0F, -0.5F, 1F, 1F, 1F),
                PartPose.offsetAndRotation(-1.0F, 0.0F, 0.0F, 0.0F, 0.0F, (float) (-Math.PI / 18)));
        PartDefinition shape27 = shape26.addOrReplaceChild("shape27", CubeListBuilder.create().texOffs(4, 0).mirror().addBox(-1.0F, 0.0F, -0.5F, 1F, 1F, 1F),
                PartPose.offsetAndRotation(-1.0F, 0.0F, 0.0F, 0.0F, 0.0F, (float) (-Math.PI / 18)));
        PartDefinition shape28 = shape27.addOrReplaceChild("shape28", CubeListBuilder.create().texOffs(4, 0).mirror().addBox(-1.0F, 0.0F, -0.5F, 1F, 1F, 1F),
                PartPose.offsetAndRotation(-1.0F, 0.0F, 0.0F, 0.0F, 0.0F, (float) (-Math.PI / 18)));
        PartDefinition shape29 = shape24.addOrReplaceChild("shape29", CubeListBuilder.create().texOffs(8, 0).addBox(-0.5F, -1.0F, -0.5F, 1F, 1F, 1F),
                PartPose.offsetAndRotation(-0.5F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition shape30 = shape29.addOrReplaceChild("shape30", CubeListBuilder.create().texOffs(6, 3).addBox(0.5F, -2.5F, -1.0F, 1F, 3F, 1F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -0.41887903F, 0.0F, 0.0F));
        PartDefinition shape35 = shape30.addOrReplaceChild("shape35", CubeListBuilder.create().texOffs(6, 3).mirror().addBox(-1.5F, -2.5F, -1.0F, 1F, 3F, 1F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0017453292F, 0.0F));
        PartDefinition shape31 = shape30.addOrReplaceChild("shape31", CubeListBuilder.create().texOffs(0, 2).addBox(-1.0F, -5.0F, -0.5F, 2F, 5F, 1F),
                PartPose.offsetAndRotation(0.0F, -1.5F, -0.5F, 0.0F, 0.0F, 0.0F));
        PartDefinition shape33 = shape31.addOrReplaceChild("shape33", CubeListBuilder.create().texOffs(4, 8).addBox(-1.5F, -2.0F, -1.0F, 3F, 2F, 1F),
                PartPose.offsetAndRotation(0.0F, -5.0F, 0.5F, (float) (Math.PI / 15), 0.0F, 0.0F));
        PartDefinition shape34 = shape33.addOrReplaceChild("shape34", CubeListBuilder.create().texOffs(4, 11).addBox(-1.0F, -1.0F, 0.0F, 2F, 1F, 1F),
                PartPose.offsetAndRotation(0.0F, -2.0F, -1.0F, (float) (-Math.PI / 12), 0.0F, 0.0F));
        PartDefinition shape32 = shape31.addOrReplaceChild("shape32", CubeListBuilder.create().texOffs(0, 8).addBox(-0.5F, -5.7F, -0.7F, 1F, 6F, 1F),
                PartPose.offsetAndRotation(0.0F, -0.7F, -0.5F, -0.034906585F, 0.0F, 0.0F));
        PartDefinition shape4 = shape3.addOrReplaceChild("shape4", CubeListBuilder.create().texOffs(4, 0).addBox(0.0F, 0.0F, -0.5F, 1F, 1F, 1F),
                PartPose.offsetAndRotation(1.5F, -6.5F, 0.0F, 0.0F, 0.0F, (float) (Math.PI / 18)));
        PartDefinition shape5 = shape4.addOrReplaceChild("shape5", CubeListBuilder.create().texOffs(0, 0).addBox(0.0F, 0.0F, -0.5F, 1F, 1F, 1F),
                PartPose.offsetAndRotation(1.0F, 0.0F, 0.0F, 0.0F, 0.0F, (float) (Math.PI / 18)));
        PartDefinition shape6 = shape5.addOrReplaceChild("shape6", CubeListBuilder.create().texOffs(0, 0).addBox(0.0F, 0.0F, -0.5F, 1F, 1F, 1F),
                PartPose.offsetAndRotation(1.0F, 0.0F, 0.0F, 0.0F, 0.0F, (float) (Math.PI / 18)));
        PartDefinition shape7 = shape6.addOrReplaceChild("shape7", CubeListBuilder.create().texOffs(0, 0).addBox(0.0F, 0.0F, -0.5F, 1F, 1F, 1F),
                PartPose.offsetAndRotation(1.0F, 0.0F, 0.0F, 0.0F, 0.0F, (float) (Math.PI / 18)));
        PartDefinition shape8 = shape7.addOrReplaceChild("shape8", CubeListBuilder.create().texOffs(0, 0).addBox(0.0F, 0.0F, -0.5F, 1F, 1F, 1F),
                PartPose.offsetAndRotation(1.0F, 0.0F, 0.0F, 0.0F, 0.0F, (float) (Math.PI / 18)));
        PartDefinition shape9 = shape8.addOrReplaceChild("shape9", CubeListBuilder.create().texOffs(0, 0).addBox(0.0F, 0.0F, -0.5F, 1F, 1F, 1F),
                PartPose.offsetAndRotation(1.0F, 0.0F, 0.0F, 0.0F, 0.0F, (float) (Math.PI / 18)));
        PartDefinition shape10 = shape9.addOrReplaceChild("shape10", CubeListBuilder.create().texOffs(0, 0).addBox(0.0F, 0.0F, -0.5F, 1F, 1F, 1F),
                PartPose.offsetAndRotation(1.0F, 0.0F, 0.0F, 0.0F, 0.0F, (float) (Math.PI / 18)));
        PartDefinition shape11 = shape10.addOrReplaceChild("shape11", CubeListBuilder.create().texOffs(4, 0).addBox(0.0F, 0.0F, -0.5F, 1F, 1F, 1F),
                PartPose.offsetAndRotation(1.0F, 0.0F, 0.0F, 0.0F, 0.0F, (float) (Math.PI / 18)));
        PartDefinition shape12 = shape11.addOrReplaceChild("shape12", CubeListBuilder.create().texOffs(4, 0).addBox(0.0F, 0.0F, -0.5F, 1F, 1F, 1F),
                PartPose.offsetAndRotation(1.0F, 0.0F, 0.0F, 0.0F, 0.0F, (float) (Math.PI / 18)));
        PartDefinition shape13 = shape8.addOrReplaceChild("shape13", CubeListBuilder.create().texOffs(8, 0).addBox(-0.5F, -1.0F, -0.5F, 1F, 1F, 1F),
                PartPose.offsetAndRotation(0.5F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition shape14 = shape13.addOrReplaceChild("shape14", CubeListBuilder.create().texOffs(6, 3).addBox(0.5F, -2.5F, -1.0F, 1F, 3F, 1F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -0.41887903F, 0.0F, 0.0F));
        PartDefinition shape15 = shape14.addOrReplaceChild("shape15", CubeListBuilder.create().texOffs(0, 2).addBox(-1.0F, -5.0F, -0.5F, 2F, 5F, 1F),
                PartPose.offsetAndRotation(0.0F, -1.5F, -0.5F, 0.0F, 0.0F, 0.0F));
        PartDefinition shape16 = shape15.addOrReplaceChild("shape16", CubeListBuilder.create().texOffs(0, 8).addBox(-0.5F, -5.7F, -0.7F, 1F, 6F, 1F),
                PartPose.offsetAndRotation(0.0F, -0.7F, -0.5F, -0.034906585F, 0.0F, 0.0F));
        PartDefinition shape17 = shape15.addOrReplaceChild("shape17", CubeListBuilder.create().texOffs(4, 8).addBox(-1.5F, -2.0F, -1.0F, 3F, 2F, 1F),
                PartPose.offsetAndRotation(0.0F, -5.0F, 0.5F, (float) (Math.PI / 15), 0.0F, 0.0F));
        PartDefinition shape18 = shape17.addOrReplaceChild("shape18", CubeListBuilder.create().texOffs(4, 11).addBox(-1.0F, -1.0F, 0.0F, 2F, 1F, 1F),
                PartPose.offsetAndRotation(0.0F, -2.0F, -1.0F, (float) (-Math.PI / 12), 0.0F, 0.0F));
        PartDefinition shape19 = shape14.addOrReplaceChild("shape19", CubeListBuilder.create().texOffs(6, 3).mirror().addBox(-1.5F, -2.5F, -1.0F, 1F, 3F, 1F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0017453292F, 0.0F));
        PartDefinition shape53 = shape1.addOrReplaceChild("shape53", CubeListBuilder.create().texOffs(4, 0).mirror().addBox(-1.0F, 0.0F, -0.5F, 1F, 1F, 1F),
                PartPose.offsetAndRotation(-1.5F, -6.5F, 0.0F, 0.0F, 0.0F, (float) (-Math.PI / 18)));
        PartDefinition shape54 = shape53.addOrReplaceChild("shape54", CubeListBuilder.create().texOffs(0, 0).mirror().addBox(-1.0F, 0.0F, -0.5F, 1F, 1F, 1F),
                PartPose.offsetAndRotation(-1.0F, 0.0F, 0.0F, 0.0F, 0.0F, (float) (-Math.PI / 18)));
        PartDefinition shape55 = shape54.addOrReplaceChild("shape55", CubeListBuilder.create().texOffs(0, 0).mirror().addBox(-1.0F, 0.0F, -0.5F, 1F, 1F, 1F),
                PartPose.offsetAndRotation(-1.0F, 0.0F, 0.0F, 0.0F, 0.0F, (float) (-Math.PI / 18)));
        PartDefinition shape56 = shape55.addOrReplaceChild("shape56", CubeListBuilder.create().texOffs(0, 0).mirror().addBox(-1.0F, 0.0F, -0.5F, 1F, 1F, 1F),
                PartPose.offsetAndRotation(-1.0F, 0.0F, 0.0F, 0.0F, 0.0F, (float) (-Math.PI / 18)));
        PartDefinition shape57 = shape56.addOrReplaceChild("shape57", CubeListBuilder.create().texOffs(0, 0).mirror().addBox(-1.0F, 0.0F, -0.5F, 1F, 1F, 1F),
                PartPose.offsetAndRotation(-1.0F, 0.0F, 0.0F, 0.0F, 0.0F, (float) (-Math.PI / 18)));
        PartDefinition shape62 = shape57.addOrReplaceChild("shape62", CubeListBuilder.create().texOffs(8, 0).addBox(-0.5F, -1.0F, -0.5F, 1F, 1F, 1F),
                PartPose.offsetAndRotation(-0.5F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition shape63 = shape62.addOrReplaceChild("shape63", CubeListBuilder.create().texOffs(6, 3).addBox(0.5F, -2.5F, -1.0F, 1F, 3F, 1F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -0.41887903F, 0.0F, 0.0F));
        PartDefinition shape68 = shape63.addOrReplaceChild("shape68", CubeListBuilder.create().texOffs(6, 3).mirror().addBox(-1.5F, -2.5F, -1.0F, 1F, 3F, 1F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0017453292F, 0.0F));
        PartDefinition shape64 = shape63.addOrReplaceChild("shape64", CubeListBuilder.create().texOffs(0, 2).addBox(-1.0F, -5.0F, -0.5F, 2F, 5F, 1F),
                PartPose.offsetAndRotation(0.0F, -1.5F, -0.5F, 0.0F, 0.0F, 0.0F));
        PartDefinition shape65 = shape64.addOrReplaceChild("shape65", CubeListBuilder.create().texOffs(0, 8).addBox(-0.5F, -5.7F, -0.7F, 1F, 6F, 1F),
                PartPose.offsetAndRotation(0.0F, -0.7F, -0.5F, -0.034906585F, 0.0F, 0.0F));
        PartDefinition shape66 = shape64.addOrReplaceChild("shape66", CubeListBuilder.create().texOffs(4, 8).addBox(-1.5F, -2.0F, -1.0F, 3F, 2F, 1F),
                PartPose.offsetAndRotation(0.0F, -5.0F, 0.5F, (float) (Math.PI / 15), 0.0F, 0.0F));
        PartDefinition shape67 = shape66.addOrReplaceChild("shape67", CubeListBuilder.create().texOffs(4, 11).addBox(-1.0F, -1.0F, 0.0F, 2F, 1F, 1F),
                PartPose.offsetAndRotation(0.0F, -2.0F, -1.0F, (float) (-Math.PI / 12), 0.0F, 0.0F));
        PartDefinition shape58 = shape57.addOrReplaceChild("shape58", CubeListBuilder.create().texOffs(0, 0).mirror().addBox(-1.0F, 0.0F, -0.5F, 1F, 1F, 1F),
                PartPose.offsetAndRotation(-1.0F, 0.0F, 0.0F, 0.0F, 0.0F, (float) (-Math.PI / 18)));
        PartDefinition shape59 = shape58.addOrReplaceChild("shape59", CubeListBuilder.create().texOffs(0, 0).mirror().addBox(-1.0F, 0.0F, -0.5F, 1F, 1F, 1F),
                PartPose.offsetAndRotation(-1.0F, 0.0F, 0.0F, 0.0F, 0.0F, (float) (-Math.PI / 18)));
        PartDefinition shape60 = shape59.addOrReplaceChild("shape60", CubeListBuilder.create().texOffs(4, 0).mirror().addBox(-1.0F, 0.0F, -0.5F, 1F, 1F, 1F),
                PartPose.offsetAndRotation(-1.0F, 0.0F, 0.0F, 0.0F, 0.0F, (float) (-Math.PI / 18)));
        PartDefinition shape61 = shape60.addOrReplaceChild("shape61", CubeListBuilder.create().texOffs(4, 0).mirror().addBox(-1.0F, 0.0F, -0.5F, 1F, 1F, 1F),
                PartPose.offsetAndRotation(-1.0F, 0.0F, 0.0F, 0.0F, 0.0F, (float) (-Math.PI / 18)));
        PartDefinition shape36 = shape1.addOrReplaceChild("shape36", CubeListBuilder.create().texOffs(10, 4).addBox(-1.0F, -7.2F, -1.0F, 2F, 2F, 2F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, (float) (-Math.PI / 2)));
        PartDefinition shape2 = shape1.addOrReplaceChild("shape2", CubeListBuilder.create().texOffs(10, 4).addBox(-1.0F, -7.2F, -1.0F, 2F, 2F, 2F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, (float) (Math.PI / 2)));
        PartDefinition shape37 = shape1.addOrReplaceChild("shape37", CubeListBuilder.create().texOffs(4, 0).addBox(0.0F, 0.0F, -0.5F, 1F, 1F, 1F),
                PartPose.offsetAndRotation(1.5F, -6.5F, 0.0F, 0.0F, 0.0F, (float) (Math.PI / 18)));
        PartDefinition shape38 = shape37.addOrReplaceChild("shape38", CubeListBuilder.create().texOffs(0, 0).addBox(0.0F, 0.0F, -0.5F, 1F, 1F, 1F),
                PartPose.offsetAndRotation(1.0F, 0.0F, 0.0F, 0.0F, 0.0F, (float) (Math.PI / 18)));
        PartDefinition shape39 = shape38.addOrReplaceChild("shape39", CubeListBuilder.create().texOffs(0, 0).addBox(0.0F, 0.0F, -0.5F, 1F, 1F, 1F),
                PartPose.offsetAndRotation(1.0F, 0.0F, 0.0F, 0.0F, 0.0F, (float) (Math.PI / 18)));
        PartDefinition shape40 = shape39.addOrReplaceChild("shape40", CubeListBuilder.create().texOffs(0, 0).addBox(0.0F, 0.0F, -0.5F, 1F, 1F, 1F),
                PartPose.offsetAndRotation(1.0F, 0.0F, 0.0F, 0.0F, 0.0F, (float) (Math.PI / 18)));
        PartDefinition shape41 = shape40.addOrReplaceChild("shape41", CubeListBuilder.create().texOffs(0, 0).addBox(0.0F, 0.0F, -0.5F, 1F, 1F, 1F),
                PartPose.offsetAndRotation(1.0F, 0.0F, 0.0F, 0.0F, 0.0F, (float) (Math.PI / 18)));
        PartDefinition shape46 = shape41.addOrReplaceChild("shape46", CubeListBuilder.create().texOffs(8, 0).addBox(-0.5F, -1.0F, -0.5F, 1F, 1F, 1F),
                PartPose.offsetAndRotation(0.5F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition shape47 = shape46.addOrReplaceChild("shape47", CubeListBuilder.create().texOffs(6, 3).addBox(0.5F, -2.5F, -1.0F, 1F, 3F, 1F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -0.41887903F, 0.0F, 0.0F));
        PartDefinition shape52 = shape47.addOrReplaceChild("shape52", CubeListBuilder.create().texOffs(6, 3).mirror().addBox(-1.5F, -2.5F, -1.0F, 1F, 3F, 1F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0017453292F, 0.0F));
        PartDefinition shape48 = shape47.addOrReplaceChild("shape48", CubeListBuilder.create().texOffs(0, 2).addBox(-1.0F, -5.0F, -0.5F, 2F, 5F, 1F),
                PartPose.offsetAndRotation(0.0F, -1.5F, -0.5F, 0.0F, 0.0F, 0.0F));
        PartDefinition shape50 = shape48.addOrReplaceChild("shape50", CubeListBuilder.create().texOffs(4, 8).addBox(-1.5F, -2.0F, -1.0F, 3F, 2F, 1F),
                PartPose.offsetAndRotation(0.0F, -5.0F, 0.5F, (float) (Math.PI / 15), 0.0F, 0.0F));
        PartDefinition shape51 = shape50.addOrReplaceChild("shape51", CubeListBuilder.create().texOffs(4, 11).addBox(-1.0F, -1.0F, 0.0F, 2F, 1F, 1F),
                PartPose.offsetAndRotation(0.0F, -2.0F, -1.0F, (float) (-Math.PI / 12), 0.0F, 0.0F));
        PartDefinition shape49 = shape48.addOrReplaceChild("shape49", CubeListBuilder.create().texOffs(0, 8).addBox(-0.5F, -5.7F, -0.7F, 1F, 6F, 1F),
                PartPose.offsetAndRotation(0.0F, -0.7F, -0.5F, -0.034906585F, 0.0F, 0.0F));
        PartDefinition shape42 = shape41.addOrReplaceChild("shape42", CubeListBuilder.create().texOffs(0, 0).addBox(0.0F, 0.0F, -0.5F, 1F, 1F, 1F),
                PartPose.offsetAndRotation(1.0F, 0.0F, 0.0F, 0.0F, 0.0F, (float) (Math.PI / 18)));
        PartDefinition shape43 = shape42.addOrReplaceChild("shape43", CubeListBuilder.create().texOffs(0, 0).addBox(0.0F, 0.0F, -0.5F, 1F, 1F, 1F),
                PartPose.offsetAndRotation(1.0F, 0.0F, 0.0F, 0.0F, 0.0F, (float) (Math.PI / 18)));
        PartDefinition shape44 = shape43.addOrReplaceChild("shape44", CubeListBuilder.create().texOffs(4, 0).addBox(0.0F, 0.0F, -0.5F, 1F, 1F, 1F),
                PartPose.offsetAndRotation(1.0F, 0.0F, 0.0F, 0.0F, 0.0F, (float) (Math.PI / 18)));
        PartDefinition shape45 = shape44.addOrReplaceChild("shape45", CubeListBuilder.create().texOffs(4, 0).addBox(0.0F, 0.0F, -0.5F, 1F, 1F, 1F),
                PartPose.offsetAndRotation(1.0F, 0.0F, 0.0F, 0.0F, 0.0F, (float) (Math.PI / 18)));
        return LayerDefinition.create(mesh, 64, 32);
    }
}

package com.fiskmods.heroes.client.model.item;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/** The original {@code ModelTachyonPrototype}, part for part (generated from it). */
public final class TachyonPrototypeModel {
    private TachyonPrototypeModel() {}

    public static LayerDefinition create() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition innerRing1 = root.addOrReplaceChild("innerRing1", CubeListBuilder.create().texOffs(36, 0).addBox(-1.5F, -3.0F, 2.62F, 3F, 3F, 1F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.3F, (float) (Math.PI / 2), 0.0F, 0.0F));
        PartDefinition innerRing2 = innerRing1.addOrReplaceChild("innerRing2", CubeListBuilder.create().texOffs(36, 0).addBox(-1.5F, -3.0F, 2.62F, 3F, 3F, 1F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, (float) (Math.PI / 4), 0.0F));
        PartDefinition innerRing8 = innerRing1.addOrReplaceChild("innerRing8", CubeListBuilder.create().texOffs(36, 0).addBox(-1.5F, -3.0F, 2.62F, 3F, 3F, 1F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, (float) (-Math.PI / 4), 0.0F));
        PartDefinition innerRing4 = innerRing1.addOrReplaceChild("innerRing4", CubeListBuilder.create().texOffs(36, 0).addBox(-1.5F, -3.0F, 2.62F, 3F, 3F, 1F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, (float) (Math.PI * 3.0 / 4.0), 0.0F));
        PartDefinition innerRing6 = innerRing1.addOrReplaceChild("innerRing6", CubeListBuilder.create().texOffs(36, 0).addBox(-1.5F, -3.0F, 2.62F, 3F, 3F, 1F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, (float) (-Math.PI * 3.0 / 4.0), 0.0F));
        PartDefinition innerRing3 = innerRing1.addOrReplaceChild("innerRing3", CubeListBuilder.create().texOffs(36, 0).addBox(-1.5F, -3.0F, 2.62F, 3F, 3F, 1F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, (float) (Math.PI / 2), 0.0F));
        PartDefinition innerRing5 = innerRing1.addOrReplaceChild("innerRing5", CubeListBuilder.create().texOffs(36, 0).addBox(-1.5F, -3.0F, 2.62F, 3F, 3F, 1F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, (float) Math.PI, 0.0F));
        PartDefinition innerRing7 = innerRing1.addOrReplaceChild("innerRing7", CubeListBuilder.create().texOffs(36, 0).addBox(-1.5F, -3.0F, 2.62F, 3F, 3F, 1F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, (float) (-Math.PI / 2), 0.0F));
        PartDefinition outerRing1 = root.addOrReplaceChild("outerRing1", CubeListBuilder.create().texOffs(36, 0).addBox(-1.5F, -2.0F, 2.62F, 3F, 2F, 1F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.3F, (float) (Math.PI / 2), 0.0F, 0.0F));
        PartDefinition outerRing7 = outerRing1.addOrReplaceChild("outerRing7", CubeListBuilder.create().texOffs(36, 0).addBox(-1.5F, -2.0F, 2.62F, 3F, 2F, 1F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, (float) (-Math.PI / 2), 0.0F));
        PartDefinition outerRing5 = outerRing1.addOrReplaceChild("outerRing5", CubeListBuilder.create().texOffs(36, 0).addBox(-1.5F, -2.0F, 2.62F, 3F, 2F, 1F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, (float) Math.PI, 0.0F));
        PartDefinition outerRing2 = outerRing1.addOrReplaceChild("outerRing2", CubeListBuilder.create().texOffs(36, 0).addBox(-1.5F, -2.0F, 2.62F, 3F, 2F, 1F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, (float) (Math.PI / 4), 0.0F));
        PartDefinition outerRing6 = outerRing1.addOrReplaceChild("outerRing6", CubeListBuilder.create().texOffs(36, 0).addBox(-1.5F, -2.0F, 2.62F, 3F, 2F, 1F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, (float) (-Math.PI * 3.0 / 4.0), 0.0F));
        PartDefinition outerRing8 = outerRing1.addOrReplaceChild("outerRing8", CubeListBuilder.create().texOffs(36, 0).addBox(-1.5F, -2.0F, 2.62F, 3F, 2F, 1F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, (float) (-Math.PI / 4), 0.0F));
        PartDefinition outerRing4 = outerRing1.addOrReplaceChild("outerRing4", CubeListBuilder.create().texOffs(36, 0).addBox(-1.5F, -2.0F, 2.62F, 3F, 2F, 1F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, (float) (Math.PI * 3.0 / 4.0), 0.0F));
        PartDefinition outerRing3 = outerRing1.addOrReplaceChild("outerRing3", CubeListBuilder.create().texOffs(36, 0).addBox(-1.5F, -2.0F, 2.62F, 3F, 2F, 1F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, (float) (Math.PI / 2), 0.0F));
        PartDefinition shape1 = root.addOrReplaceChild("shape1", CubeListBuilder.create().texOffs(6, 0).addBox(-2.0F, -9.5F, -1.5F, 4F, 2F, 3F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition shape69 = shape1.addOrReplaceChild("shape69", CubeListBuilder.create().texOffs(20, 0).addBox(-3.0F, -9.0F, -2.5F, 6F, 1F, 4F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, (float) (-Math.PI / 4)));
        PartDefinition shape72 = shape69.addOrReplaceChild("shape72", CubeListBuilder.create().texOffs(0, 0).addBox(-2.0F, -15.0F, 0.0F, 1F, 15F, 2F),
                PartPose.offsetAndRotation(0.0F, -9.0F, -1.5F, -0.38397244F, 0.0F, 0.0F));
        PartDefinition shape73 = shape72.addOrReplaceChild("shape73", CubeListBuilder.create().texOffs(0, 0).mirror().addBox(1.0F, -15.0F, 0.0F, 1F, 15F, 2F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition shape77 = shape72.addOrReplaceChild("shape77", CubeListBuilder.create().texOffs(14, 8).addBox(0.0F, -1.5F, -0.5F, 2F, 3F, 1F),
                PartPose.offsetAndRotation(-1.0F, -7.9F, 1.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition shape80 = shape72.addOrReplaceChild("shape80", CubeListBuilder.create().texOffs(4, 17).addBox(-0.5F, -4.5F, -0.5F, 3F, 5F, 1F),
                PartPose.offsetAndRotation(-1.0F, -14.0F, 1.0F, -0.33161256F, 0.0F, 0.0F));
        PartDefinition shape81 = shape80.addOrReplaceChild("shape81", CubeListBuilder.create().texOffs(4, 23).addBox(-1.0F, 0.0F, 0.0F, 2F, 5F, 1F),
                PartPose.offsetAndRotation(1.0F, -4.5F, -0.5F, -0.38397244F, 0.0F, 0.0F));
        PartDefinition shape82 = shape80.addOrReplaceChild("shape82", CubeListBuilder.create().texOffs(25, 5).addBox(-1.0F, -3.0F, 0.0F, 2F, 3F, 1F),
                PartPose.offsetAndRotation(1.0F, -4.5F, -0.5F, -0.55850536F, 0.0F, 0.0F));
        PartDefinition shape78 = shape72.addOrReplaceChild("shape78", CubeListBuilder.create().texOffs(17, 0).addBox(0.0F, -0.5F, -0.5F, 2F, 1F, 1F),
                PartPose.offsetAndRotation(-1.0F, -10.4F, 1.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition shape79 = shape78.addOrReplaceChild("shape79", CubeListBuilder.create().texOffs(20, 7).addBox(-0.5F, -2.0F, -0.5F, 1F, 2F, 1F),
                PartPose.offsetAndRotation(1.0F, -0.5F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition shape75 = shape72.addOrReplaceChild("shape75", CubeListBuilder.create().texOffs(17, 0).addBox(0.0F, -0.5F, -0.5F, 2F, 1F, 1F),
                PartPose.offsetAndRotation(-1.0F, -4.1F, 1.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition shape74 = shape72.addOrReplaceChild("shape74", CubeListBuilder.create().texOffs(6, 14).addBox(0.0F, -1.0F, -0.5F, 2F, 2F, 1F),
                PartPose.offsetAndRotation(-1.0F, -2.0F, 1.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition shape76 = shape72.addOrReplaceChild("shape76", CubeListBuilder.create().texOffs(17, 0).addBox(0.0F, -0.5F, -0.5F, 2F, 1F, 1F),
                PartPose.offsetAndRotation(-1.0F, -5.4F, 1.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition shape71 = shape69.addOrReplaceChild("shape71", CubeListBuilder.create().texOffs(11, 5).mirror().addBox(0.0F, 0.0F, -1.0F, 2F, 1F, 2F),
                PartPose.offsetAndRotation(3.0F, -8.5F, 0.0F, 0.0F, 0.0F, (float) (Math.PI / 4)));
        PartDefinition shape83 = shape69.addOrReplaceChild("shape83", CubeListBuilder.create().texOffs(17, 5).addBox(-1.5F, -1.0F, -0.5F, 3F, 1F, 1F),
                PartPose.offsetAndRotation(0.0F, -9.0F, -1.7F, 0.0F, 0.0F, 0.0F));
        PartDefinition shape84 = shape83.addOrReplaceChild("shape84", CubeListBuilder.create().texOffs(0, 17).addBox(-0.5F, -14.0F, -0.5F, 1F, 14F, 1F),
                PartPose.offsetAndRotation(0.0F, -1.0F, 0.0F, -0.38397244F, 0.0F, 0.0F));
        PartDefinition shape70 = shape69.addOrReplaceChild("shape70", CubeListBuilder.create().texOffs(11, 5).addBox(-2.0F, 0.0F, -1.0F, 2F, 1F, 2F),
                PartPose.offsetAndRotation(-3.0F, -8.5F, 0.0F, 0.0F, 0.0F, (float) (-Math.PI / 4)));
        PartDefinition shape85 = shape1.addOrReplaceChild("shape85", CubeListBuilder.create().texOffs(4, 30).addBox(-8.0F, -0.5F, -0.5F, 16F, 1F, 1F),
                PartPose.offsetAndRotation(0.0F, 0.0F, -0.1F, 0.0F, 0.0F, 0.0F));
        PartDefinition shape86 = shape85.addOrReplaceChild("shape86", CubeListBuilder.create().texOffs(4, 30).addBox(-8.0F, -0.5F, -0.5F, 16F, 1F, 1F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, (float) (Math.PI / 2)));
        PartDefinition shape21 = shape1.addOrReplaceChild("shape21", CubeListBuilder.create().texOffs(20, 0).addBox(-3.0F, -9.0F, -2.5F, 6F, 1F, 4F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, (float) (Math.PI / 4)));
        PartDefinition shape22 = shape21.addOrReplaceChild("shape22", CubeListBuilder.create().texOffs(11, 5).addBox(-2.0F, 0.0F, -1.0F, 2F, 1F, 2F),
                PartPose.offsetAndRotation(-3.0F, -8.5F, 0.0F, 0.0F, 0.0F, (float) (-Math.PI / 4)));
        PartDefinition shape35 = shape21.addOrReplaceChild("shape35", CubeListBuilder.create().texOffs(17, 5).addBox(-1.5F, -1.0F, -0.5F, 3F, 1F, 1F),
                PartPose.offsetAndRotation(0.0F, -9.0F, -1.7F, 0.0F, 0.0F, 0.0F));
        PartDefinition shape36 = shape35.addOrReplaceChild("shape36", CubeListBuilder.create().texOffs(0, 17).addBox(-0.5F, -14.0F, -0.5F, 1F, 14F, 1F),
                PartPose.offsetAndRotation(0.0F, -1.0F, 0.0F, -0.38397244F, 0.0F, 0.0F));
        PartDefinition shape23 = shape21.addOrReplaceChild("shape23", CubeListBuilder.create().texOffs(11, 5).mirror().addBox(0.0F, 0.0F, -1.0F, 2F, 1F, 2F),
                PartPose.offsetAndRotation(3.0F, -8.5F, 0.0F, 0.0F, 0.0F, (float) (Math.PI / 4)));
        PartDefinition shape24 = shape21.addOrReplaceChild("shape24", CubeListBuilder.create().texOffs(0, 0).addBox(-2.0F, -15.0F, 0.0F, 1F, 15F, 2F),
                PartPose.offsetAndRotation(0.0F, -9.0F, -1.5F, -0.38397244F, 0.0F, 0.0F));
        PartDefinition shape25 = shape24.addOrReplaceChild("shape25", CubeListBuilder.create().texOffs(0, 0).mirror().addBox(1.0F, -15.0F, 0.0F, 1F, 15F, 2F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition shape32 = shape24.addOrReplaceChild("shape32", CubeListBuilder.create().texOffs(4, 17).addBox(-0.5F, -4.5F, -0.5F, 3F, 5F, 1F),
                PartPose.offsetAndRotation(-1.0F, -14.0F, 1.0F, -0.33161256F, 0.0F, 0.0F));
        PartDefinition shape33 = shape32.addOrReplaceChild("shape33", CubeListBuilder.create().texOffs(4, 23).addBox(-1.0F, 0.0F, 0.0F, 2F, 5F, 1F),
                PartPose.offsetAndRotation(1.0F, -4.5F, -0.5F, -0.38397244F, 0.0F, 0.0F));
        PartDefinition shape34 = shape32.addOrReplaceChild("shape34", CubeListBuilder.create().texOffs(25, 5).addBox(-1.0F, -3.0F, 0.0F, 2F, 3F, 1F),
                PartPose.offsetAndRotation(1.0F, -4.5F, -0.5F, -0.55850536F, 0.0F, 0.0F));
        PartDefinition shape30 = shape24.addOrReplaceChild("shape30", CubeListBuilder.create().texOffs(17, 0).addBox(0.0F, -0.5F, -0.5F, 2F, 1F, 1F),
                PartPose.offsetAndRotation(-1.0F, -10.4F, 1.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition shape31 = shape30.addOrReplaceChild("shape31", CubeListBuilder.create().texOffs(20, 7).addBox(-0.5F, -2.0F, -0.5F, 1F, 2F, 1F),
                PartPose.offsetAndRotation(1.0F, -0.5F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition shape29 = shape24.addOrReplaceChild("shape29", CubeListBuilder.create().texOffs(14, 8).addBox(0.0F, -1.5F, -0.5F, 2F, 3F, 1F),
                PartPose.offsetAndRotation(-1.0F, -7.9F, 1.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition shape27 = shape24.addOrReplaceChild("shape27", CubeListBuilder.create().texOffs(17, 0).addBox(0.0F, -0.5F, -0.5F, 2F, 1F, 1F),
                PartPose.offsetAndRotation(-1.0F, -4.1F, 1.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition shape28 = shape24.addOrReplaceChild("shape28", CubeListBuilder.create().texOffs(17, 0).addBox(0.0F, -0.5F, -0.5F, 2F, 1F, 1F),
                PartPose.offsetAndRotation(-1.0F, -5.4F, 1.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition shape26 = shape24.addOrReplaceChild("shape26", CubeListBuilder.create().texOffs(6, 14).addBox(0.0F, -1.0F, -0.5F, 2F, 2F, 1F),
                PartPose.offsetAndRotation(-1.0F, -2.0F, 1.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition shape53 = shape1.addOrReplaceChild("shape53", CubeListBuilder.create().texOffs(20, 0).addBox(-3.0F, -9.0F, -2.5F, 6F, 1F, 4F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, (float) (-Math.PI * 3.0 / 4.0)));
        PartDefinition shape55 = shape53.addOrReplaceChild("shape55", CubeListBuilder.create().texOffs(11, 5).mirror().addBox(0.0F, 0.0F, -1.0F, 2F, 1F, 2F),
                PartPose.offsetAndRotation(3.0F, -8.5F, 0.0F, 0.0F, 0.0F, (float) (Math.PI / 4)));
        PartDefinition shape54 = shape53.addOrReplaceChild("shape54", CubeListBuilder.create().texOffs(11, 5).addBox(-2.0F, 0.0F, -1.0F, 2F, 1F, 2F),
                PartPose.offsetAndRotation(-3.0F, -8.5F, 0.0F, 0.0F, 0.0F, (float) (-Math.PI / 4)));
        PartDefinition shape67 = shape53.addOrReplaceChild("shape67", CubeListBuilder.create().texOffs(17, 5).addBox(-1.5F, -1.0F, -0.5F, 3F, 1F, 1F),
                PartPose.offsetAndRotation(0.0F, -9.0F, -1.7F, 0.0F, 0.0F, 0.0F));
        PartDefinition shape68 = shape67.addOrReplaceChild("shape68", CubeListBuilder.create().texOffs(0, 17).addBox(-0.5F, -14.0F, -0.5F, 1F, 14F, 1F),
                PartPose.offsetAndRotation(0.0F, -1.0F, 0.0F, -0.38397244F, 0.0F, 0.0F));
        PartDefinition shape56 = shape53.addOrReplaceChild("shape56", CubeListBuilder.create().texOffs(0, 0).addBox(-2.0F, -15.0F, 0.0F, 1F, 15F, 2F),
                PartPose.offsetAndRotation(0.0F, -9.0F, -1.5F, -0.38397244F, 0.0F, 0.0F));
        PartDefinition shape59 = shape56.addOrReplaceChild("shape59", CubeListBuilder.create().texOffs(17, 0).addBox(0.0F, -0.5F, -0.5F, 2F, 1F, 1F),
                PartPose.offsetAndRotation(-1.0F, -4.1F, 1.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition shape60 = shape56.addOrReplaceChild("shape60", CubeListBuilder.create().texOffs(17, 0).addBox(0.0F, -0.5F, -0.5F, 2F, 1F, 1F),
                PartPose.offsetAndRotation(-1.0F, -5.4F, 1.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition shape64 = shape56.addOrReplaceChild("shape64", CubeListBuilder.create().texOffs(4, 17).addBox(-0.5F, -4.5F, -0.5F, 3F, 5F, 1F),
                PartPose.offsetAndRotation(-1.0F, -14.0F, 1.0F, -0.33161256F, 0.0F, 0.0F));
        PartDefinition shape65 = shape64.addOrReplaceChild("shape65", CubeListBuilder.create().texOffs(4, 23).addBox(-1.0F, 0.0F, 0.0F, 2F, 5F, 1F),
                PartPose.offsetAndRotation(1.0F, -4.5F, -0.5F, -0.38397244F, 0.0F, 0.0F));
        PartDefinition shape66 = shape64.addOrReplaceChild("shape66", CubeListBuilder.create().texOffs(25, 5).addBox(-1.0F, -3.0F, 0.0F, 2F, 3F, 1F),
                PartPose.offsetAndRotation(1.0F, -4.5F, -0.5F, -0.55850536F, 0.0F, 0.0F));
        PartDefinition shape61 = shape56.addOrReplaceChild("shape61", CubeListBuilder.create().texOffs(14, 8).addBox(0.0F, -1.5F, -0.5F, 2F, 3F, 1F),
                PartPose.offsetAndRotation(-1.0F, -7.9F, 1.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition shape57 = shape56.addOrReplaceChild("shape57", CubeListBuilder.create().texOffs(0, 0).mirror().addBox(1.0F, -15.0F, 0.0F, 1F, 15F, 2F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition shape58 = shape56.addOrReplaceChild("shape58", CubeListBuilder.create().texOffs(6, 14).addBox(0.0F, -1.0F, -0.5F, 2F, 2F, 1F),
                PartPose.offsetAndRotation(-1.0F, -2.0F, 1.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition shape62 = shape56.addOrReplaceChild("shape62", CubeListBuilder.create().texOffs(17, 0).addBox(0.0F, -0.5F, -0.5F, 2F, 1F, 1F),
                PartPose.offsetAndRotation(-1.0F, -10.4F, 1.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition shape63 = shape62.addOrReplaceChild("shape63", CubeListBuilder.create().texOffs(20, 7).addBox(-0.5F, -2.0F, -0.5F, 1F, 2F, 1F),
                PartPose.offsetAndRotation(1.0F, -0.5F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition shape16 = shape1.addOrReplaceChild("shape16", CubeListBuilder.create().texOffs(6, 0).addBox(-2.0F, -9.5F, -1.5F, 4F, 2F, 3F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, (float) (-Math.PI / 2)));
        PartDefinition shape19 = shape16.addOrReplaceChild("shape19", CubeListBuilder.create().texOffs(6, 5).mirror().addBox(0.0F, 0.0F, -1.5F, 1F, 2F, 3F),
                PartPose.offsetAndRotation(-2.0F, -9.5F, 0.0F, 0.0F, 0.0F, (float) (Math.PI / 4)));
        PartDefinition shape20 = shape19.addOrReplaceChild("shape20", CubeListBuilder.create().texOffs(6, 10).addBox(-1.0F, -1.0F, -1.5F, 1F, 1F, 3F),
                PartPose.offsetAndRotation(1.0F, 2.0F, 0.0F, 0.0F, 0.0F, 0.6632251F));
        PartDefinition shape17 = shape16.addOrReplaceChild("shape17", CubeListBuilder.create().texOffs(6, 5).addBox(-1.0F, 0.0F, -1.5F, 1F, 2F, 3F),
                PartPose.offsetAndRotation(2.0F, -9.5F, 0.0F, 0.0F, 0.0F, (float) (-Math.PI / 4)));
        PartDefinition shape18 = shape17.addOrReplaceChild("shape18", CubeListBuilder.create().texOffs(6, 10).mirror().addBox(0.0F, -1.0F, -1.5F, 1F, 1F, 3F),
                PartPose.offsetAndRotation(-1.0F, 2.0F, 0.0F, 0.0F, 0.0F, -0.6632251F));
        PartDefinition shape4 = shape1.addOrReplaceChild("shape4", CubeListBuilder.create().texOffs(6, 5).mirror().addBox(0.0F, 0.0F, -1.5F, 1F, 2F, 3F),
                PartPose.offsetAndRotation(-2.0F, -9.5F, 0.0F, 0.0F, 0.0F, (float) (Math.PI / 4)));
        PartDefinition shape5 = shape4.addOrReplaceChild("shape5", CubeListBuilder.create().texOffs(6, 10).addBox(-1.0F, -1.0F, -1.5F, 1F, 1F, 3F),
                PartPose.offsetAndRotation(1.0F, 2.0F, 0.0F, 0.0F, 0.0F, 0.6632251F));
        PartDefinition shape11 = shape1.addOrReplaceChild("shape11", CubeListBuilder.create().texOffs(6, 0).addBox(-2.0F, -9.5F, -1.5F, 4F, 2F, 3F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, (float) Math.PI));
        PartDefinition shape12 = shape11.addOrReplaceChild("shape12", CubeListBuilder.create().texOffs(6, 5).addBox(-1.0F, 0.0F, -1.5F, 1F, 2F, 3F),
                PartPose.offsetAndRotation(2.0F, -9.5F, 0.0F, 0.0F, 0.0F, (float) (-Math.PI / 4)));
        PartDefinition shape13 = shape12.addOrReplaceChild("shape13", CubeListBuilder.create().texOffs(6, 10).mirror().addBox(0.0F, -1.0F, -1.5F, 1F, 1F, 3F),
                PartPose.offsetAndRotation(-1.0F, 2.0F, 0.0F, 0.0F, 0.0F, -0.6632251F));
        PartDefinition shape14 = shape11.addOrReplaceChild("shape14", CubeListBuilder.create().texOffs(6, 5).mirror().addBox(0.0F, 0.0F, -1.5F, 1F, 2F, 3F),
                PartPose.offsetAndRotation(-2.0F, -9.5F, 0.0F, 0.0F, 0.0F, (float) (Math.PI / 4)));
        PartDefinition shape15 = shape14.addOrReplaceChild("shape15", CubeListBuilder.create().texOffs(6, 10).addBox(-1.0F, -1.0F, -1.5F, 1F, 1F, 3F),
                PartPose.offsetAndRotation(1.0F, 2.0F, 0.0F, 0.0F, 0.0F, 0.6632251F));
        PartDefinition shape2 = shape1.addOrReplaceChild("shape2", CubeListBuilder.create().texOffs(6, 5).addBox(-1.0F, 0.0F, -1.5F, 1F, 2F, 3F),
                PartPose.offsetAndRotation(2.0F, -9.5F, 0.0F, 0.0F, 0.0F, (float) (-Math.PI / 4)));
        PartDefinition shape3 = shape2.addOrReplaceChild("shape3", CubeListBuilder.create().texOffs(6, 10).mirror().addBox(0.0F, -1.0F, -1.5F, 1F, 1F, 3F),
                PartPose.offsetAndRotation(-1.0F, 2.0F, 0.0F, 0.0F, 0.0F, -0.6632251F));
        PartDefinition shape6 = shape1.addOrReplaceChild("shape6", CubeListBuilder.create().texOffs(6, 0).addBox(-2.0F, -9.5F, -1.5F, 4F, 2F, 3F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, (float) (Math.PI / 2)));
        PartDefinition shape7 = shape6.addOrReplaceChild("shape7", CubeListBuilder.create().texOffs(6, 5).addBox(-1.0F, 0.0F, -1.5F, 1F, 2F, 3F),
                PartPose.offsetAndRotation(2.0F, -9.5F, 0.0F, 0.0F, 0.0F, (float) (-Math.PI / 4)));
        PartDefinition shape8 = shape7.addOrReplaceChild("shape8", CubeListBuilder.create().texOffs(6, 10).mirror().addBox(0.0F, -1.0F, -1.5F, 1F, 1F, 3F),
                PartPose.offsetAndRotation(-1.0F, 2.0F, 0.0F, 0.0F, 0.0F, -0.6632251F));
        PartDefinition shape9 = shape6.addOrReplaceChild("shape9", CubeListBuilder.create().texOffs(6, 5).mirror().addBox(0.0F, 0.0F, -1.5F, 1F, 2F, 3F),
                PartPose.offsetAndRotation(-2.0F, -9.5F, 0.0F, 0.0F, 0.0F, (float) (Math.PI / 4)));
        PartDefinition shape10 = shape9.addOrReplaceChild("shape10", CubeListBuilder.create().texOffs(6, 10).addBox(-1.0F, -1.0F, -1.5F, 1F, 1F, 3F),
                PartPose.offsetAndRotation(1.0F, 2.0F, 0.0F, 0.0F, 0.0F, 0.6632251F));
        PartDefinition shape37 = shape1.addOrReplaceChild("shape37", CubeListBuilder.create().texOffs(20, 0).addBox(-3.0F, -9.0F, -2.5F, 6F, 1F, 4F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, (float) (Math.PI * 3.0 / 4.0)));
        PartDefinition shape39 = shape37.addOrReplaceChild("shape39", CubeListBuilder.create().texOffs(11, 5).mirror().addBox(0.0F, 0.0F, -1.0F, 2F, 1F, 2F),
                PartPose.offsetAndRotation(3.0F, -8.5F, 0.0F, 0.0F, 0.0F, (float) (Math.PI / 4)));
        PartDefinition shape51 = shape37.addOrReplaceChild("shape51", CubeListBuilder.create().texOffs(17, 5).addBox(-1.5F, -1.0F, -0.5F, 3F, 1F, 1F),
                PartPose.offsetAndRotation(0.0F, -9.0F, -1.7F, 0.0F, 0.0F, 0.0F));
        PartDefinition shape52 = shape51.addOrReplaceChild("shape52", CubeListBuilder.create().texOffs(0, 17).addBox(-0.5F, -14.0F, -0.5F, 1F, 14F, 1F),
                PartPose.offsetAndRotation(0.0F, -1.0F, 0.0F, -0.38397244F, 0.0F, 0.0F));
        PartDefinition shape38 = shape37.addOrReplaceChild("shape38", CubeListBuilder.create().texOffs(11, 5).addBox(-2.0F, 0.0F, -1.0F, 2F, 1F, 2F),
                PartPose.offsetAndRotation(-3.0F, -8.5F, 0.0F, 0.0F, 0.0F, (float) (-Math.PI / 4)));
        PartDefinition shape40 = shape37.addOrReplaceChild("shape40", CubeListBuilder.create().texOffs(0, 0).addBox(-2.0F, -15.0F, 0.0F, 1F, 15F, 2F),
                PartPose.offsetAndRotation(0.0F, -9.0F, -1.5F, -0.38397244F, 0.0F, 0.0F));
        PartDefinition shape44 = shape40.addOrReplaceChild("shape44", CubeListBuilder.create().texOffs(17, 0).addBox(0.0F, -0.5F, -0.5F, 2F, 1F, 1F),
                PartPose.offsetAndRotation(-1.0F, -5.4F, 1.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition shape41 = shape40.addOrReplaceChild("shape41", CubeListBuilder.create().texOffs(0, 0).mirror().addBox(1.0F, -15.0F, 0.0F, 1F, 15F, 2F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition shape42 = shape40.addOrReplaceChild("shape42", CubeListBuilder.create().texOffs(6, 14).addBox(0.0F, -1.0F, -0.5F, 2F, 2F, 1F),
                PartPose.offsetAndRotation(-1.0F, -2.0F, 1.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition shape43 = shape40.addOrReplaceChild("shape43", CubeListBuilder.create().texOffs(17, 0).addBox(0.0F, -0.5F, -0.5F, 2F, 1F, 1F),
                PartPose.offsetAndRotation(-1.0F, -4.1F, 1.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition shape48 = shape40.addOrReplaceChild("shape48", CubeListBuilder.create().texOffs(4, 17).addBox(-0.5F, -4.5F, -0.5F, 3F, 5F, 1F),
                PartPose.offsetAndRotation(-1.0F, -14.0F, 1.0F, -0.33161256F, 0.0F, 0.0F));
        PartDefinition shape50 = shape48.addOrReplaceChild("shape50", CubeListBuilder.create().texOffs(25, 5).addBox(-1.0F, -3.0F, 0.0F, 2F, 3F, 1F),
                PartPose.offsetAndRotation(1.0F, -4.5F, -0.5F, -0.55850536F, 0.0F, 0.0F));
        PartDefinition shape49 = shape48.addOrReplaceChild("shape49", CubeListBuilder.create().texOffs(4, 23).addBox(-1.0F, 0.0F, 0.0F, 2F, 5F, 1F),
                PartPose.offsetAndRotation(1.0F, -4.5F, -0.5F, -0.38397244F, 0.0F, 0.0F));
        PartDefinition shape46 = shape40.addOrReplaceChild("shape46", CubeListBuilder.create().texOffs(17, 0).addBox(0.0F, -0.5F, -0.5F, 2F, 1F, 1F),
                PartPose.offsetAndRotation(-1.0F, -10.4F, 1.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition shape47 = shape46.addOrReplaceChild("shape47", CubeListBuilder.create().texOffs(20, 7).addBox(-0.5F, -2.0F, -0.5F, 1F, 2F, 1F),
                PartPose.offsetAndRotation(1.0F, -0.5F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition shape45 = shape40.addOrReplaceChild("shape45", CubeListBuilder.create().texOffs(14, 8).addBox(0.0F, -1.5F, -0.5F, 2F, 3F, 1F),
                PartPose.offsetAndRotation(-1.0F, -7.9F, 1.0F, 0.0F, 0.0F, 0.0F));
        return LayerDefinition.create(mesh, 64, 32);
    }
}

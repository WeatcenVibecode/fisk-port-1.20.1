package com.fiskmods.heroes.client.bullet;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/** The original {@code ModelBulletPress} (generated from it). */
public final class BulletPressModel {
    private BulletPressModel() {}

    public static LayerDefinition create() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition block = root.addOrReplaceChild("block", CubeListBuilder.create()
                .texOffs(36, 58).mirror(false).addBox(-6.5F, -19.0F, 3.5F, 4, 7, 4)
                .texOffs(0, 0).mirror(false).addBox(2.5F, -19.0F, 3.5F, 4, 7, 4)
                .texOffs(0, 0).mirror(false).addBox(-8.0F, -12.0F, -8.0F, 16, 12, 16),
                PartPose.offsetAndRotation(0.0F, 24.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition top = block.addOrReplaceChild("top", CubeListBuilder.create()
                .texOffs(52, 62).mirror(false).addBox(2.5F, -30.0F, 3.5F, 4, 2, 4)
                .texOffs(18, 61).mirror(false).addBox(-6.5F, -30.0F, 3.5F, 4, 2, 4)
                .texOffs(0, 28).mirror(false).addBox(-7.0F, -35.0F, -7.0F, 14, 5, 15)
                .texOffs(28, 49).mirror(false).addBox(-5.0F, -29.0F, -5.5F, 10, 2, 7)
                .texOffs(48, 0).mirror(false).addBox(-6.5F, -30.0F, -6.0F, 13, 1, 8)
                .texOffs(43, 33).mirror(false).addBox(-6.0F, -28.0F, 4.0F, 3, 6, 3)
                .texOffs(0, 28).mirror(false).addBox(3.0F, -28.0F, 4.0F, 3, 6, 3),
                PartPose.offsetAndRotation(0.0F, 3.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition topScrews = top.addOrReplaceChild("topScrews", CubeListBuilder.create()
                .texOffs(8, 11).mirror(false).addBox(-3.75F, -12.75F, 5.25F, 1, 1, 1)
                .texOffs(12, 0).mirror(false).addBox(2.75F, -12.75F, 5.25F, 1, 1, 1)
                .texOffs(12, 2).mirror(false).addBox(2.75F, -12.75F, -6.25F, 1, 1, 1)
                .texOffs(11, 12).mirror(false).addBox(-3.75F, -12.75F, -6.25F, 1, 1, 1),
                PartPose.offsetAndRotation(0.0F, -17.0F, -2.0F, 0.0F, 1.5708F, 0.0F));
        PartDefinition bench = block.addOrReplaceChild("bench", CubeListBuilder.create()
                .texOffs(4, 11).mirror(false).addBox(2.75F, -13.25F, -7.25F, 1, 1, 1)
                .texOffs(0, 11).mirror(false).addBox(2.75F, -13.25F, 6.25F, 1, 1, 1)
                .texOffs(0, 2).mirror(false).addBox(-3.75F, -13.25F, 6.25F, 1, 1, 1)
                .texOffs(0, 0).mirror(false).addBox(-3.75F, -13.25F, -7.25F, 1, 1, 1)
                .texOffs(0, 61).mirror(false).addBox(-3.5F, -17.0F, 3.75F, 7, 4, 2)
                .texOffs(48, 9).mirror(false).addBox(-3.5F, -17.0F, -5.75F, 7, 4, 2)
                .texOffs(57, 53).mirror(false).addBox(-3.5F, -17.0F, -2.5F, 7, 4, 5)
                .texOffs(0, 48).mirror(false).addBox(-4.0F, -18.0F, -6.0F, 8, 1, 12)
                .texOffs(43, 33).mirror(false).addBox(-4.0F, -13.0F, -7.5F, 8, 1, 15)
                .texOffs(43, 28).mirror(false).addBox(-2.5F, -20.0F, -1.5F, 5, 2, 3)
                .texOffs(58, 22).mirror(false).addBox(-1.0F, -19.0F, -3.0F, 2, 2, 6),
                PartPose.offsetAndRotation(0.0F, 0.0F, -2.0F, 0.0F, -1.5708F, 0.0F));
        return LayerDefinition.create(mesh, 128, 128);
    }
}

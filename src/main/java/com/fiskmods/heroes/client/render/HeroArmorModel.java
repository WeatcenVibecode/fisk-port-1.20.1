package com.fiskmods.heroes.client.render;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.world.entity.LivingEntity;

/**
 * The geometry of {@code ModelBipedMultiLayer}: every body part drawn twice from a 64x64 skin, close to the body
 * (0.05 pixels out, arms 0.025) with its overlay half a pixel further. Arms are always four pixels wide.
 */
public final class HeroArmorModel {
    private static final float BASE = 0.05f;
    private static final float ARM = BASE / 2.0f;
    private static final float OVERLAY = BASE + 0.5f;
    private static final float ARM_OVERLAY = ARM + 0.5f;

    private static PlayerModel<LivingEntity> shared;
    private static ModelPart flatHat;

    private HeroArmorModel() {
    }

    public static <T extends LivingEntity> PlayerModel<T> bake() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        add(root, "head", 0, 0, -4, -8, -4, 8, 8, 8, BASE, PartPose.ZERO);
        add(root, "hat", 32, 0, -4, -8, -4, 8, 8, 8, OVERLAY, PartPose.ZERO);
        add(root, "body", 16, 16, -4, 0, -2, 8, 12, 4, BASE, PartPose.ZERO);
        add(root, "jacket", 16, 32, -4, 0, -2, 8, 12, 4, OVERLAY, PartPose.ZERO);
        add(root, "right_arm", 40, 16, -3, -2, -2, 4, 12, 4, ARM, PartPose.offset(-5.0f, 2.0f, 0.0f));
        add(root, "right_sleeve", 40, 32, -3, -2, -2, 4, 12, 4, ARM_OVERLAY, PartPose.offset(-5.0f, 2.0f, 0.0f));
        add(root, "left_arm", 32, 48, -1, -2, -2, 4, 12, 4, ARM, PartPose.offset(5.0f, 2.0f, 0.0f));
        add(root, "left_sleeve", 48, 48, -1, -2, -2, 4, 12, 4, ARM_OVERLAY, PartPose.offset(5.0f, 2.0f, 0.0f));
        add(root, "right_leg", 0, 16, -2, 0, -2, 4, 12, 4, BASE, PartPose.offset(-1.9f, 12.0f, 0.0f));
        add(root, "right_pants", 0, 32, -2, 0, -2, 4, 12, 4, OVERLAY, PartPose.offset(-1.9f, 12.0f, 0.0f));
        add(root, "left_leg", 16, 48, -2, 0, -2, 4, 12, 4, BASE, PartPose.offset(1.9f, 12.0f, 0.0f));
        add(root, "left_pants", 0, 48, -2, 0, -2, 4, 12, 4, OVERLAY, PartPose.offset(1.9f, 12.0f, 0.0f));
        root.addOrReplaceChild("ear", CubeListBuilder.create(), PartPose.ZERO);
        root.addOrReplaceChild("cloak", CubeListBuilder.create(), PartPose.ZERO);
        return new PlayerModel<>(LayerDefinition.create(mesh, 64, 64).bakeRoot(), false);
    }

    private static void add(PartDefinition root, String name, int u, int v, float x, float y, float z, float w, float h,
            float d, float inflate, PartPose pose) {
        root.addOrReplaceChild(name,
                CubeListBuilder.create().texOffs(u, v).addBox(x, y, z, w, h, d, new CubeDeformation(inflate)), pose);
    }

    /** The model for drawing suit arms outside an entity's render, as in first person. */
    public static PlayerModel<LivingEntity> shared() {
        if (shared == null) {
            shared = bake();
            // A new model counts as a baby: drawing the whole of it, as overlays do, would shrink and shift it
            shared.young = false;
        }
        return shared;
    }

    /** The skin's hat layer pressed flat, which suits with {@code fixHatLayer} use so it cannot poke through. */
    public static ModelPart flatHat() {
        if (flatHat == null) {
            MeshDefinition mesh = new MeshDefinition();
            add(mesh.getRoot(), "hat", 32, 0, -4, -8, -4, 8, 8, 8, BASE / 2.0f, PartPose.ZERO);
            flatHat = LayerDefinition.create(mesh, 64, 64).bakeRoot().getChild("hat");
        }
        return flatHat;
    }
}

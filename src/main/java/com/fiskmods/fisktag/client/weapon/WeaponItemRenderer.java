package com.fiskmods.fisktag.client.weapon;

import com.fiskmods.fisktag.FiskTagWeaponDef;
import com.fiskmods.fisktag.FiskTagWeaponItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;

/**
 * Port of {@code RenderItemFTWeapon}: every view of a FiskTag weapon is its renderer script's model, placed by the
 * original transforms on top of the 1.7.10 item transforms they were written against.
 */
public final class WeaponItemRenderer extends BlockEntityWithoutLevelRenderer {
    private static WeaponItemRenderer instance;

    private WeaponItemRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    public static WeaponItemRenderer instance() {
        if (instance == null) {
            instance = new WeaponItemRenderer();
        }
        return instance;
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose, MultiBufferSource buffers,
                             int light, int overlay) {
        WeaponRenderer renderer = WeaponRenderers.of(stack);
        if (renderer == null || !(stack.getItem() instanceof FiskTagWeaponItem weapon)) {
            return;
        }
        FiskTagWeaponDef def = weapon.getDefinition(stack);
        Minecraft mc = Minecraft.getInstance();
        float partial = mc.getFrameTime();
        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5); // ItemRenderer has moved the item's unit cube to the origin
        switch (context) {
            case FIRST_PERSON_RIGHT_HAND, FIRST_PERSON_LEFT_HAND -> {
                boolean mirrored = context == ItemDisplayContext.FIRST_PERSON_LEFT_HAND;
                legacyEquipped(pose, mirrored);
                firstPerson(pose, buffers, renderer, def, mc.player, mirrored, light, partial);
            }
            case THIRD_PERSON_RIGHT_HAND, THIRD_PERSON_LEFT_HAND -> {
                boolean mirrored = context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND;
                float side = mirrored ? -1 : 1;
                // Back to the arm's frame: undo ItemInHandLayer's offset and rotations
                pose.translate(-side / 16.0, -0.125, 0.625);
                pose.mulPose(Axis.YP.rotationDegrees(-180));
                pose.mulPose(Axis.XP.rotationDegrees(90));
                thirdPerson(pose, buffers, renderer, def, WeaponClientEvents.renderedEntity(), mirrored, light, partial);
            }
            case GUI -> {
                // The 1.7.10 inventory block view the original transforms start from
                pose.scale(0.625f, 0.625f, 0.625f);
                pose.mulPose(Axis.XP.rotationDegrees(30));
                pose.mulPose(Axis.YP.rotationDegrees(-45));
                inventory(pose, buffers, renderer, def, mc.player, light, partial);
            }
            case FIXED -> {
                pose.scale(1.25f, 1.25f, 1.25f);
                pose.translate(0, 0.05, 0);
                pose.mulPose(Axis.YP.rotationDegrees(-90));
                dropped(pose, buffers, renderer, def, light, partial);
            }
            default -> {
                pose.translate(0, -0.25, 0); // ItemEntityRenderer lifts by a quarter the scale, 1.7.10 did not
                pose.scale(0.5f, 0.5f, 0.5f);
                dropped(pose, buffers, renderer, def, light, partial);
            }
        }
        pose.popPose();
    }

    /** {@code ForgeHooksClient.renderEquippedItem} of 1.7.10, mirrored as {@code IDualItemRenderer} does for the left. */
    public static void legacyEquipped(PoseStack pose, boolean mirrored) {
        float side = mirrored ? -1 : 1;
        pose.translate(0, -0.3, 0);
        pose.scale(1.5f, 1.5f, 1.5f);
        pose.mulPose(Axis.YP.rotationDegrees(side * 50));
        pose.mulPose(Axis.ZP.rotationDegrees(mirrored ? 25 : 335));
        pose.translate(side * -0.9375, -0.0625, 0);
    }

    /** The 1.7.10 first person arm: where the hand holds the item, with the swing and re-equip movement. */
    public static void legacyFirstPersonArm(PoseStack pose, float side, float equip, float swing) {
        float root = Mth.sin(Mth.sqrt(swing) * Mth.PI);
        pose.translate(-side * root * 0.4f, Mth.sin(Mth.sqrt(swing) * Mth.PI * 2) * 0.2f, -Mth.sin(swing * Mth.PI) * 0.2f);
        pose.translate(side * 0.56, -0.52 - equip * 0.6, -0.72);
        pose.mulPose(Axis.YP.rotationDegrees(side * 45));
        pose.mulPose(Axis.YP.rotationDegrees(-side * Mth.sin(swing * swing * Mth.PI) * 20));
        pose.mulPose(Axis.ZP.rotationDegrees(-side * root * 20));
        pose.mulPose(Axis.XP.rotationDegrees(-root * 80));
        pose.scale(0.4f, 0.4f, 0.4f);
    }

    static void firstPerson(PoseStack pose, MultiBufferSource buffers, WeaponRenderer renderer, FiskTagWeaponDef def,
                            @Nullable LivingEntity entity, boolean mirrored, int light, float partial) {
        if (entity == null) {
            return;
        }
        float m = mirrored ? -1 : 1;
        float aiming = curve(WeaponClientState.aiming(entity, partial));
        float scope = WeaponClientState.scope(entity, partial);
        float cs = 0;
        if (scope > 0) {
            cs = 1 - Mth.cos(scope * Mth.PI / 2);
            scope = Mth.sin(scope * Mth.PI / 2);
        }

        if (isDouble(def)) {
            pose.translate(0.6f + aiming * (-0.05f - scope * 1.525f), 0.2f + aiming * (0.1f - scope * 0.2f),
                    -0.5f + aiming * (0.1f - scope * 0.6925f));
            pose.mulPose(Axis.XP.rotationDegrees(-10 + aiming * (5 + scope * 6)));
            pose.mulPose(Axis.ZP.rotationDegrees(200 + aiming * (5 - scope * 10)));
            pose.mulPose(Axis.YP.rotationDegrees(50 + aiming * (50 - scope * 5)));
            pose.translate(0, scope * 0.2f, -scope * 1.2f);
        } else {
            pose.translate(m * (0.8f - aiming * 0.1f - scope * 0.05f), 0.3f + aiming * 0.2f + scope * 0.15f,
                    0.1f - aiming * 0.5f - scope * 0.537f);
            pose.mulPose(Axis.ZP.rotationDegrees(m * 190));
            pose.mulPose(Axis.YP.rotationDegrees(m * (110 - aiming * 15 + scope * 0.5f)));
            pose.mulPose(Axis.XP.rotationDegrees(-10 - aiming * 5));
            if (scope > 0) {
                pose.mulPose(Axis.ZP.rotationDegrees(m * -scope * 1.5f));
            }
        }
        renderer.render(pose, buffers, entity, "EQUIPPED_FIRST_PERSON", cs, WeaponClientState.recoil(entity, partial), mirrored,
                light, partial);
    }

    static void thirdPerson(PoseStack pose, MultiBufferSource buffers, WeaponRenderer renderer, FiskTagWeaponDef def,
                            @Nullable LivingEntity entity, boolean mirrored, int light, float partial) {
        float side = mirrored ? -1 : 1;
        // RenderPlayer.renderEquippedItems of 1.7.10 for an item that is neither a block nor "full 3D"
        pose.translate(side * -0.0625, 0.4375, 0.0625);
        pose.translate(side * 0.25, 0.1875, -0.1875);
        pose.scale(0.375f, 0.375f, 0.375f);
        pose.mulPose(Axis.ZP.rotationDegrees(side * 60));
        pose.mulPose(Axis.XP.rotationDegrees(-90));
        pose.mulPose(Axis.ZP.rotationDegrees(side * 20));
        legacyEquipped(pose, mirrored);

        float aiming = entity == null ? 0 : curve(WeaponClientState.aiming(entity, partial));
        if (isDouble(def)) {
            float f = entity == null ? 0 : aiming * Mth.lerp(partial, entity.xRotO, entity.getXRot()) / 90;
            pose.translate(0.35f, 0.2f, -0.2f);
            pose.mulPose(Axis.YP.rotationDegrees(40 * (1 - aiming)));
            pose.mulPose(Axis.ZP.rotationDegrees(15));
            pose.mulPose(Axis.XP.rotationDegrees(-195 - aiming * 15 + Math.max(f - 0.4f, 0) * 60));
        } else {
            pose.mulPose(Axis.ZP.rotationDegrees(side * 195));
            pose.mulPose(Axis.YP.rotationDegrees(side * 168));
            pose.mulPose(Axis.XP.rotationDegrees(15 - (mirrored ? 10 * aiming : 0)));
            pose.translate(side * 0.43f, 0, 0.05f);
        }
        pose.scale(1.2f, 1.2f, 1.2f);
        float recoil = entity == null ? 0 : WeaponClientState.recoil(entity, partial);
        renderer.render(pose, buffers, entity, "EQUIPPED", 0, recoil, mirrored, light, partial);
    }

    private static void inventory(PoseStack pose, MultiBufferSource buffers, WeaponRenderer renderer, FiskTagWeaponDef def,
                                  @Nullable LivingEntity entity, int light, float partial) {
        float scale = 0.9f;
        if (isDouble(def)) {
            pose.translate(-0.1f, -0.5f, -0.5f);
            pose.mulPose(Axis.XP.rotationDegrees(180));
            pose.mulPose(Axis.YP.rotationDegrees(90));
            pose.scale(scale, scale, scale);
        } else if (isDual(def)) {
            pose.translate(-0.15f, -0.35f, -0.1f);
            pose.mulPose(Axis.YP.rotationDegrees(-90));
            pose.scale(scale, -scale, -scale);
            renderer.render(pose, buffers, entity, "INVENTORY", 0, 0, true, light, partial);
            pose.translate(-0.7f / scale, 0, 0);
        } else {
            pose.translate(-0.15f, -0.45f, -0.5f);
            pose.mulPose(Axis.YP.rotationDegrees(-90));
            pose.scale(scale, -scale, -scale);
        }
        renderer.render(pose, buffers, entity, "INVENTORY", 0, 0, false, light, partial);
    }

    private static void dropped(PoseStack pose, MultiBufferSource buffers, WeaponRenderer renderer, FiskTagWeaponDef def,
                                int light, float partial) {
        if (isDouble(def)) {
            pose.translate(0, -0.05f, -0.5f);
            pose.mulPose(Axis.XP.rotationDegrees(180));
        } else if (isDual(def)) {
            pose.translate(0.2f, 0, -0.2f);
            pose.scale(1, -1, -1);
            renderer.render(pose, buffers, null, "ENTITY", 0, 0, true, light, partial);
            pose.translate(-0.4f, 0, 0);
        } else {
            pose.translate(0, 0, -0.2f);
            pose.scale(1, -1, -1);
        }
        renderer.render(pose, buffers, null, "ENTITY", 0, 0, false, light, partial);
    }

    static boolean isDouble(FiskTagWeaponDef def) {
        return "DOUBLE".equals(def.holdingPose());
    }

    static boolean isDual(FiskTagWeaponDef def) {
        return "DUAL".equals(def.holdingPose());
    }

    /** Original {@code FiskMath.curve}. */
    public static float curve(float x) {
        return (Mth.sin((x * 2 - 1) * Mth.PI / 2) + 1) / 2;
    }
}

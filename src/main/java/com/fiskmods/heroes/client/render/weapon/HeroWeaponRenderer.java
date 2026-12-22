package com.fiskmods.heroes.client.render.weapon;

import net.minecraft.world.phys.Vec3;
import com.fiskmods.heroes.common.hero.modifier.EnergyManipulationModifier;
import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.fisktag.client.weapon.WeaponItemRenderer;
import com.fiskmods.heroes.FiskHeroesMod;
import com.fiskmods.heroes.client.model.TabulaModel;
import com.fiskmods.heroes.client.pack.HeroRenderer;
import com.fiskmods.heroes.client.pack.HeroRendererRegistry;
import com.fiskmods.heroes.client.pack.RenderScriptObjects;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroAttribute;
import com.fiskmods.heroes.common.hero.HeroHelper;
import com.fiskmods.heroes.common.item.weapons.AbstractEnergyGunItem;
import com.fiskmods.heroes.common.item.weapons.CapsShieldItem;
import com.fiskmods.heroes.common.item.weapons.ColdGunItem;
import com.fiskmods.heroes.common.item.weapons.CompoundBowItem;
import com.fiskmods.heroes.common.item.weapons.WeaponRaycastHelper;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexMultiConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import javax.annotation.Nullable;

/**
 * Port of the original {@code client/render/item/weapon} renderers. Every view starts from the transforms 1.7.10
 * applied before calling an item renderer, so each weapon's own numbers are the original ones.
 */
public final class HeroWeaponRenderer extends BlockEntityWithoutLevelRenderer {
    private static HeroWeaponRenderer instance;
    private static final int FULL_BRIGHT = 0xF000F0;

    private HeroWeaponRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    public static HeroWeaponRenderer instance() {
        if (instance == null) {
            instance = new HeroWeaponRenderer();
        }
        return instance;
    }

    /** Everything one draw of one weapon needs. */
    private record Draw(PoseStack pose, MultiBufferSource buffers, HeroWeapon weapon, ItemStack stack,
                        @Nullable LivingEntity entity, int light, float partial) {
        void translate(double x, double y, double z) {
            pose.translate(x, y, z);
        }

        void rotX(float degrees) {
            pose.mulPose(Axis.XP.rotationDegrees(degrees));
        }

        void rotY(float degrees) {
            pose.mulPose(Axis.YP.rotationDegrees(degrees));
        }

        void rotZ(float degrees) {
            pose.mulPose(Axis.ZP.rotationDegrees(degrees));
        }

        void scale(float x, float y, float z) {
            pose.scale(x, y, z);
        }

        void scale(float s) {
            pose.scale(s, s, s);
        }

        boolean using() {
            return entity != null && entity.isUsingItem() && entity.getUseItem() == stack;
        }

        float swing() {
            return entity == null ? 0 : entity.getAttackAnim(partial);
        }
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose, MultiBufferSource buffers,
                             int light, int overlay) {
        HeroWeapon weapon = HeroWeapon.of(stack);
        if (weapon == null) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        float partial = mc.getFrameTime();
        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5); // ItemRenderer has moved the item's unit cube to the origin
        switch (context) {
            case FIRST_PERSON_RIGHT_HAND, FIRST_PERSON_LEFT_HAND -> {
                boolean mirrored = context == ItemDisplayContext.FIRST_PERSON_LEFT_HAND;
                WeaponItemRenderer.legacyEquipped(pose, mirrored);
                firstPerson(pose, buffers, weapon, stack, mc.player, mirrored, light, partial);
            }
            case THIRD_PERSON_RIGHT_HAND, THIRD_PERSON_LEFT_HAND -> {
                boolean mirrored = context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND;
                float side = mirrored ? -1 : 1;
                // Back to the arm's frame: undo ItemInHandLayer's offset and rotations
                pose.translate(-side / 16.0, -0.125, 0.625);
                pose.mulPose(Axis.YP.rotationDegrees(-180));
                pose.mulPose(Axis.XP.rotationDegrees(90));
                thirdPerson(pose, buffers, weapon, stack, HeroWeaponClient.renderedEntity(), mirrored, light, partial);
            }
            case GUI -> {
                // 1.7.10 drew inventory renderers in slot pixels, from the top left corner with y down
                pose.scale(1 / 16.0f, -1 / 16.0f, 1 / 16.0f);
                pose.translate(-8, -8, 0);
                inventory(new Draw(pose, buffers, weapon, stack, mc.player, light, partial));
            }
            case FIXED -> {
                pose.scale(1.25f, 1.25f, 1.25f);
                pose.translate(0, 0.05, 0);
                pose.mulPose(Axis.YP.rotationDegrees(-90));
                dropped(new Draw(pose, buffers, weapon, stack, null, light, partial));
            }
            default -> {
                pose.translate(0, -0.25, 0); // ItemEntityRenderer lifts by a quarter the scale, 1.7.10 did not
                pose.scale(0.5f, 0.5f, 0.5f);
                dropped(new Draw(pose, buffers, weapon, stack, null, light, partial));
            }
        }
        pose.popPose();
    }

    /** A stored weapon on the suit: the original renderers' {@code EQUIPPED_SUIT} branch. */
    public void onSuit(PoseStack pose, MultiBufferSource buffers, ItemStack stack, @Nullable LivingEntity wearer, int light,
                float partial) {
        HeroWeapon weapon = HeroWeapon.of(stack);
        if (weapon == null) {
            return;
        }
        Draw d = new Draw(pose, buffers, weapon, stack, wearer, light, partial);
        switch (weapon) {
            case SHIELD -> shield(d, false);
            case KATANA, CHOKUTO, SCIMITAR -> sword(d);
            case TONFA -> model(d, "tonfa", "handle");
            case BO_STAFF -> staff(d, 1);
            case SCYTHE -> scythe(d);
            case GRAPPLING_GUN -> model(d, "grappling_gun", "shape1");
            case COLD_GUN -> coldGun(d);
            case HEAT_GUN -> heatGun(d);
            case RIPS_GUN -> ripsGun(d);
            case CHRONOS_RIFLE -> model(d, "chronos_rifle", "shape1", HeroLivery.modelWithLights("chronos_rifle"));
            case DESERT_EAGLE, BERETTA -> pistol(d, 0);
            case COMPOUND_BOW -> compoundBow(d, false);
        }
    }

    // ===== First person =====

    void firstPerson(PoseStack pose, MultiBufferSource buffers, HeroWeapon weapon, ItemStack stack,
                     @Nullable LivingEntity entity, boolean mirrored, int light, float partial) {
        if (entity == null) {
            return;
        }
        Draw d = new Draw(pose, buffers, weapon, stack, entity, light, partial);
        float m = mirrored ? -1 : 1;
        float aim = WeaponItemRenderer.curve(HeroWeaponClient.aiming(entity, partial));
        switch (weapon) {
            case SHIELD -> {
                d.translate(0.6f, 0.45f, 0.2f);
                d.rotZ(130);
                d.rotX(-50);
                d.translate(-0.1f, 0.5f, -0.1f);
                float f = Mth.sin(d.swing() * Mth.PI);
                d.rotZ(10 * f);
                d.translate(0.2f * f, 0.2f * f, 0.6f * f);
                d.rotX(-30 * f);
                d.rotZ(50 * f);
                if (d.using()) {
                    d.rotX(-40);
                    d.rotY(-90);
                    d.rotZ(50);
                    d.rotY(15);
                    d.translate(0, 0.3f, -0.1f);
                }
                d.rotY(90);
                shield(d, false);
            }
            case KATANA, CHOKUTO -> {
                d.rotY(m * 80);
                d.rotX(150);
                d.rotZ(m * -10);
                d.translate(m * 0.1f, -0.03125f, -0.725f);
                if (d.using()) {
                    d.translate(m * 0.3f, 0.1f, 0);
                }
                d.scale(0.6f);
                sword(d);
            }
            case SCIMITAR -> {
                d.rotY(80);
                d.rotX(150);
                d.rotZ(-10);
                d.translate(0.1f, -0.03125f, -0.775f);
                if (d.using()) {
                    d.translate(0.3f, 0.1f, 0);
                }
                d.scale(0.7f);
                sword(d);
            }
            case TONFA -> {
                d.rotY(m * 85);
                d.rotX(150);
                d.rotZ(m * -2);
                d.translate(m * 0.05f, 0.1f, -0.75f);
                d.rotX(-5);
                d.rotY(-m * tonfaAngle(d, mirrored));
                d.scale(1.4f);
                model(d, "tonfa", "handle");
            }
            case BO_STAFF -> {
                d.translate(0.9f, 0.4f, 0.25f);
                d.rotY(70);
                float swing = d.swing();
                if (swing > 0) {
                    d.rotZ(-90 * Mth.sin(swing * Mth.PI));
                }
                d.scale(1.25f, -1.25f, -1.25f);
                staff(d, 1);
            }
            case SCYTHE -> {
                d.translate(0.9f, 0.4f, 0.25f);
                d.rotY(80);
                d.rotX(-20);
                d.scale(1.2f, -1.2f, -1.2f);
                scythe(d);
            }
            case GRAPPLING_GUN -> {
                d.translate(0.9f, 0.4f, 0.25f);
                d.rotY(70);
                d.rotX(-30);
                d.scale(1.5f, -1.5f, -1.5f);
                model(d, "grappling_gun", "shape1");
            }
            case COLD_GUN -> {
                if (ColdGunItem.MODE_GRENADE.equals(((AbstractEnergyGunItem) stack.getItem()).getMode(stack))) {
                    float f1 = 1 - Math.min((1 - cooldown(d)) * 5, 1);
                    d.translate(1.4f - aim * 0.4f - f1 * 0.2f, aim * 0.2f - f1 * 0.1f, 0.3f - aim * 0.8f);
                    d.rotX(-5 + aim * 3);
                    d.rotZ(200 + aim * 10);
                    d.rotY(105 - aim * 13);
                } else {
                    d.translate(1.4f - aim * 0.2f, aim * 0.3f, 0.3f - aim * 0.25f);
                    d.rotX(-5);
                    d.rotZ(200 + aim * 10);
                    d.rotY(105 - aim * 10);
                }
                d.scale(1.4f);
                coldGun(d);
            }
            case HEAT_GUN -> {
                d.translate(1.1f - aim * 0.3f, 0.3f + aim * 0.2f, 0.1f - aim * 0.25f);
                d.rotX(-10 + aim * 5);
                d.rotZ(200 + aim * 10);
                d.rotY(115 - aim * 20);
                d.scale(1.3f);
                heatGun(d);
            }
            case RIPS_GUN -> {
                float recoil = cooldown(d);
                d.translate(1.2f - aim * 0.2f - recoil * 0.05f, aim * 0.3f, 0.25f - aim * 0.5f);
                d.rotX(-10 + aim * 5);
                d.rotZ(200 + aim * 10 + recoil * 5);
                d.rotY(115 - aim * 20);
                d.scale(0.7f);
                ripsGun(d);
            }
            case CHRONOS_RIFLE -> {
                // The original also raises it to the eye while scoping, which this port does not have
                float recoil = 1 - Math.min((1 - cooldown(d)) * 4, 1);
                d.translate(0.6f - aim * 0.05f - recoil * 0.3f, 0.2f + aim * 0.1f - recoil * 0.1f, -0.5f + aim * 0.1f);
                d.rotX(-10 + aim * 5);
                d.rotZ(200 + aim * (5 - recoil * 5));
                d.rotY(50 + aim * 50);
                model(d, "chronos_rifle", "shape1", HeroLivery.modelWithLights("chronos_rifle"));
            }
            case DESERT_EAGLE, BERETTA -> {
                boolean eagle = weapon == HeroWeapon.DESERT_EAGLE;
                int hand = mirrored ? HeroWeaponClient.LEFT : HeroWeaponClient.RIGHT;
                float recoil = HeroWeaponClient.gunRecoil(entity, hand, partial);
                d.translate(m * (0.8f - aim * 0.1f), (eagle ? 0.3f : 0.4f) + aim * 0.2f, 0.1f - aim * 0.5f);
                d.rotZ(m * 190);
                d.rotY(m * (110 - aim * 15));
                d.rotX(-10 - aim * 5);
                pose.pushPose();
                if (recoil > 0) {
                    d.rotX(-recoil * 20);
                    d.translate(m * 0.02f * recoil, -0.02f * recoil, Mth.sin(Mth.PI * recoil) * 0.1f - recoil * 0.15f);
                }
                d.scale(eagle ? 1.3f : 1.17f);
                {
                    float flash = HeroWeaponClient.muzzleFlash(entity, hand, partial);
                    pistol(d, flash);
                    muzzleFlash(d, flash);
                }
                pose.popPose();
            }
            case COMPOUND_BOW -> {
                float horizontal = HeroWeaponClient.horizontalBow(entity, partial);
                d.translate(0.75f, 0.5f, 0);
                d.rotX(-5);
                d.rotZ(230);
                d.rotY(100);
                d.rotX(-5);
                d.scale(0.375f);
                if (horizontal > 0) {
                    d.translate(-0.2f * horizontal, -0.4f * horizontal, -0.1f * horizontal);
                    d.rotZ(70 * horizontal);
                    d.rotY(-10 * horizontal);
                    if (d.using()) {
                        d.translate(0.2f * horizontal, 0.3f * horizontal, -0.2f * horizontal);
                        d.rotZ(20 * horizontal);
                        d.rotX(-10 * horizontal);
                    }
                }
                compoundBow(d, true);
            }
        }
    }

    // ===== Third person =====

    void thirdPerson(PoseStack pose, MultiBufferSource buffers, HeroWeapon weapon, ItemStack stack,
                     @Nullable LivingEntity entity, boolean mirrored, int light, float partial) {
        Draw d = new Draw(pose, buffers, weapon, stack, entity, light, partial);
        float m = mirrored ? -1 : 1;
        float aim = WeaponItemRenderer.curve(HeroWeaponClient.aiming(entity, partial));
        equippedByPlayer(d, mirrored);
        switch (weapon) {
            case SHIELD -> {
                if (d.using()) {
                    d.rotX(-95);
                    d.rotY(-15);
                    d.rotZ(-57);
                    d.translate(0.1f, 0.22f, -0.05f);
                } else {
                    d.rotY(12);
                    d.rotZ(-75);
                    d.rotY(-77.5f);
                    d.rotZ(8);
                    d.translate(-0.175f, 0.24f, -0.1625f);
                }
                d.scale(1.825f);
                shield(d, !d.using());
            }
            case KATANA, CHOKUTO -> {
                d.rotY(m * 85);
                d.rotX(150);
                d.rotZ(m * -2);
                d.translate(m * 0.0625f, -0.05f, -0.725f);
                if (d.using()) {
                    d.translate(m * 0.05f, 0.1f, 0);
                    d.rotX(-20);
                }
                d.scale(0.65f);
                sword(d);
            }
            case SCIMITAR -> {
                d.rotY(85);
                d.rotX(150);
                d.rotZ(-2);
                d.translate(0.0625f, -0.05f, -0.725f);
                if (d.using()) {
                    d.translate(0.05f, 0.1f, 0);
                    d.rotX(-20);
                }
                d.scale(0.75f);
                sword(d);
            }
            case TONFA -> {
                d.rotY(m * 85);
                d.rotX(142);
                d.rotZ(m * -2);
                d.translate(m * 0.05f, 0.4f, -0.725f);
                float angle = tonfaAngle(d, mirrored);
                d.rotX(180);
                d.rotY(-m * angle);
                d.scale(-1.2f, -1.2f, -1.2f);
                model(d, "tonfa", "handle");
            }
            case BO_STAFF -> {
                d.rotY(45);
                d.rotX(-70);
                d.translate(0, -0.9f, 0.9f);
                float swing = d.swing();
                if (swing > 0) {
                    float f1 = Mth.sin(swing * Mth.PI);
                    d.rotX(-20 * f1);
                    d.rotZ(40 * f1);
                }
                d.scale(2.25f);
                staff(d, 1);
            }
            case SCYTHE -> {
                d.rotY(45);
                d.rotX(100);
                d.rotY(180);
                d.translate(0, 0.8f, 0.75f);
                d.scale(1.6f);
                scythe(d);
            }
            case GRAPPLING_GUN -> {
                d.translate(0.425f, 0.125f, 0);
                d.rotX(180);
                d.rotY(-12);
                d.rotZ(-13);
                d.scale(1.5f);
                model(d, "grappling_gun", "shape1");
            }
            case COLD_GUN -> {
                d.rotZ(-335);
                d.rotY(-50);
                d.rotZ(-20);
                d.rotX(90);
                d.rotZ(-60);
                d.rotX(73 + aim * 17);
                d.translate(0.425f, 0.25f, -0.35f);
                d.scale(1.175f);
                coldGun(d);
            }
            case HEAT_GUN -> {
                d.translate(0.425f, 0.175f, 0.05f);
                d.rotY(11);
                d.rotZ(15);
                d.rotX(-170);
                d.scale(1.2f);
                heatGun(d);
            }
            case RIPS_GUN -> {
                d.translate(0.425f, 0.075f, -0.2f);
                d.rotY(12);
                d.rotZ(15);
                d.rotX(-170);
                d.scale(0.6f);
                ripsGun(d);
            }
            case CHRONOS_RIFLE -> {
                float pitch = entity == null ? 0 : aim * Mth.lerp(partial, entity.xRotO, entity.getXRot()) / 90;
                d.translate(0.35f, 0.2f, -0.2f);
                d.rotY(40 * (1 - aim));
                d.rotZ(15);
                d.rotX(-195 - aim * 15 + Math.max(pitch - 0.4f, 0) * 60);
                d.scale(1.2f);
                model(d, "chronos_rifle", "shape1", HeroLivery.modelWithLights("chronos_rifle"));
            }
            case DESERT_EAGLE, BERETTA -> {
                boolean eagle = weapon == HeroWeapon.DESERT_EAGLE;
                int hand = mirrored ? HeroWeaponClient.LEFT : HeroWeaponClient.RIGHT;
                d.rotZ(m * 195);
                d.rotY(m * 168);
                d.rotX(15 - (mirrored ? 10 * aim : 0));
                d.translate(m * 0.43f, eagle ? 0 : -0.0675f, eagle ? 0.05f : 0.025f);
                d.rotX(-10 * HeroWeaponClient.gunRecoil(entity, hand, partial));
                d.scale(eagle ? 1.4f : 1.26f);
                {
                    float flash = HeroWeaponClient.muzzleFlash(entity, hand, partial);
                    pistol(d, flash);
                    muzzleFlash(d, flash);
                }
            }
            case COMPOUND_BOW -> {
                float horizontal = HeroWeaponClient.horizontalBow(entity, partial);
                d.rotY(90);
                d.rotX(140);
                d.translate(-0.035f, 0.4f, -0.68f);
                d.rotX(180);
                d.scale(-0.4f, -0.4f, -0.4f);
                if (horizontal > 0) {
                    d.translate(-0.3f * horizontal, -0.1f * horizontal, 0);
                    d.rotZ(50 * horizontal);
                }
                compoundBow(d, true);
            }
        }
    }

    /** 1.7.10's {@code RenderPlayer.renderEquippedItems}, and Forge's {@code renderEquippedItem} after it. */
    private static void equippedByPlayer(Draw d, boolean mirrored) {
        float side = mirrored ? -1 : 1;
        d.translate(side * -0.0625, 0.4375, 0.0625);
        switch (d.weapon().hold) {
            case NORMAL -> {
                d.translate(side * 0.25, 0.1875, -0.1875);
                d.scale(0.375f);
                d.rotZ(side * 60);
                d.rotX(-90);
                d.rotZ(side * 20);
                WeaponItemRenderer.legacyEquipped(d.pose(), mirrored);
            }
            case FULL_3D -> {
                if (d.using() && d.stack().getUseAnimation() == net.minecraft.world.item.UseAnim.BLOCK) {
                    d.translate(side * 0.05f, 0, -0.1f);
                    d.rotY(side * -50);
                    d.rotX(-10);
                    d.rotZ(side * -60);
                }
                d.translate(0, 0.1875, 0);
                d.scale(0.625f, -0.625f, 0.625f);
                d.rotX(-100);
                d.rotY(side * 45);
                WeaponItemRenderer.legacyEquipped(d.pose(), mirrored);
            }
            case BLOCK -> {
                d.translate(0, 0.1875, -0.3125);
                d.rotX(20);
                d.rotY(side * 45);
                d.scale(-0.375f, -0.375f, 0.375f);
                d.translate(-0.5, -0.5, -0.5);
            }
        }
    }

    // ===== Inventory =====

    private static void inventory(Draw d) {
        boolean dual = d.weapon().isDual(d.stack());
        switch (d.weapon()) {
            case SHIELD -> {
                d.translate(-2, 3, 0);
                d.scale(10);
                d.translate(1, 0.5, 1);
                d.scale(1, 1, -1);
                d.rotX(210);
                d.rotY(45);
                d.rotY(-90);
                d.rotY(45);
                d.rotX(60);
                d.scale(1.7f, -1.7f, -1.7f);
                shield(d, false);
            }
            case KATANA, CHOKUTO -> {
                d.pose().pushPose();
                d.translate(5, 10.5, 0);
                d.rotY(90);
                d.rotX(-42);
                d.rotZ(-20);
                d.scale(8);
                sword(d);
                d.pose().popPose();
                if (dual) {
                    d.translate(11, 10.5, 0);
                    d.rotY(-90);
                    d.rotX(-42);
                    d.rotZ(20);
                    d.scale(8);
                    sword(d);
                }
            }
            case SCIMITAR -> {
                d.translate(4.5, 10.5, 0);
                d.rotY(90);
                d.rotX(-42);
                d.rotZ(-20);
                d.rotX(5);
                d.scale(10);
                sword(d);
            }
            case COMPOUND_BOW -> {} // a flat icon, see the item model
            default -> {
                // The block view the other renderers asked Forge for
                d.translate(-2, 3, 0);
                d.scale(10);
                d.translate(1, 0.5, 1);
                d.scale(1, 1, -1);
                d.rotX(210);
                d.rotY(45);
                d.rotY(-90);
                inventoryBlock(d, dual);
            }
        }
    }

    private static void inventoryBlock(Draw d, boolean dual) {
        switch (d.weapon()) {
            case TONFA -> {
                d.rotY(90);
                if (dual) {
                    d.translate(0, -0.05f, -0.2f);
                    d.pose().pushPose();
                    d.translate(0.4f, 0, 0);
                    d.scale(1.7f, -1.7f, -1.7f);
                    model(d, "tonfa", "handle");
                    d.pose().popPose();
                    d.translate(-0.4f, 0, 0);
                    d.scale(1.7f, -1.7f, -1.7f);
                } else {
                    d.translate(0, -0.1f, -0.25f);
                    d.scale(2.2f, -2.2f, -2.2f);
                }
                model(d, "tonfa", "handle");
            }
            case BO_STAFF -> {
                d.rotY(-45);
                d.rotX(-40);
                d.rotY(-25);
                d.scale(1.8f, -1.8f, -1.8f);
                staff(d, 0);
            }
            case SCYTHE -> {
                d.rotY(-45);
                d.rotX(-40);
                d.rotY(-25);
                d.scale(0.5f, -0.5f, -0.5f);
                scythe(d);
            }
            case GRAPPLING_GUN -> {
                d.translate(0, -0.2f, -0.2f);
                d.rotX(180);
                d.rotY(90);
                d.scale(1.7f);
                model(d, "grappling_gun", "shape1");
            }
            case COLD_GUN -> {
                d.translate(0.25f, -0.1f, 0);
                d.rotX(180);
                d.rotY(90);
                d.scale(1.3f);
                coldGun(d);
            }
            case HEAT_GUN -> {
                d.translate(0, -0.1f, 0);
                d.rotX(180);
                d.rotY(90);
                d.scale(1.4f);
                heatGun(d);
            }
            case RIPS_GUN -> {
                d.translate(0, -0.5f, -0.5f);
                d.rotX(180);
                d.rotY(90);
                d.scale(0.7f);
                ripsGun(d);
            }
            case CHRONOS_RIFLE -> {
                d.translate(-0.1f, -0.5f, -0.5f);
                d.rotX(180);
                d.rotY(90);
                d.scale(0.9f);
                model(d, "chronos_rifle", "shape1", HeroLivery.modelWithLights("chronos_rifle"));
            }
            case DESERT_EAGLE -> {
                float scale = dual ? 1.8f : 2.2f;
                d.translate(-0.15f, dual ? -0.35f : -0.45f, dual ? -0.1f : -0.5f);
                d.rotY(-90);
                d.scale(scale, -scale, -scale);
                pistol(d, 0);
                if (dual) {
                    d.translate(-0.7f / scale, 0, 0);
                    pistol(d, 0);
                }
            }
            case BERETTA -> {
                float scale = dual ? 1.5f : 1.8f;
                d.translate(dual ? -0.1f : 0.25f, dual ? -0.15f : 0.1f, 0);
                d.rotY(-90);
                d.scale(scale, -scale, -scale);
                pistol(d, 0);
                if (dual) {
                    d.translate(-0.7f / scale, 0, 0);
                    pistol(d, 0);
                }
            }
            default -> {}
        }
    }

    // ===== Dropped and framed =====

    private static void dropped(Draw d) {
        boolean dual = d.weapon().isDual(d.stack());
        switch (d.weapon()) {
            case SHIELD -> {
                d.rotX(90);
                d.rotZ(-90);
                d.translate(0, 0, -0.03f);
                d.scale(1, -1, -1);
                shield(d, false);
            }
            case KATANA, CHOKUTO -> {
                d.rotZ(90);
                d.translate(0, -0.35f, dual ? 0.15f : 0);
                d.scale(1, -1, -1);
                sword(d);
                if (dual) {
                    d.translate(0, 0, 0.3f);
                    sword(d);
                }
            }
            case SCIMITAR -> {
                d.rotZ(90);
                d.translate(0, -0.35f, 0);
                d.scale(1.2f, -1.2f, -1.2f);
                sword(d);
            }
            case TONFA -> {
                d.rotY(-90);
                if (dual) {
                    d.pose().pushPose();
                    d.translate(0.25f, 0, -0.2f);
                    d.scale(1.8f, -1.8f, -1.8f);
                    model(d, "tonfa", "handle");
                    d.pose().popPose();
                    d.translate(-0.25f, 0, -0.2f);
                } else {
                    d.translate(0, 0, -0.2f);
                }
                d.scale(1.8f, -1.8f, -1.8f);
                model(d, "tonfa", "handle");
            }
            case BO_STAFF -> {
                d.rotX(90);
                staff(d, 1);
            }
            case SCYTHE -> {
                d.translate(0, 0, -0.2f);
                d.rotX(90);
                d.rotY(90);
                scythe(d);
            }
            case GRAPPLING_GUN -> {
                d.translate(0, 0, -0.1f);
                d.rotX(180);
                model(d, "grappling_gun", "shape1");
            }
            case COLD_GUN -> {
                d.translate(0, -0.1f, -0.2f);
                d.rotX(180);
                coldGun(d);
            }
            case HEAT_GUN -> {
                d.rotX(180);
                heatGun(d);
            }
            case RIPS_GUN -> {
                d.translate(0, -0.05f, -0.3f);
                d.rotX(180);
                d.scale(0.4f);
                ripsGun(d);
            }
            case CHRONOS_RIFLE -> {
                d.translate(0, -0.05f, -0.5f);
                d.rotX(180);
                model(d, "chronos_rifle", "shape1", HeroLivery.modelWithLights("chronos_rifle"));
            }
            case DESERT_EAGLE, BERETTA -> {
                boolean eagle = d.weapon() == HeroWeapon.DESERT_EAGLE;
                float scale = eagle ? 1.5f : 1.15f;
                float y = eagle ? 0 : 0.1f;
                d.translate(dual ? 0.2f : 0, y, -0.2f);
                d.scale(scale, -scale, -scale);
                pistol(d, 0);
                if (dual) {
                    d.translate(-0.4f / scale, 0, 0);
                    pistol(d, 0);
                }
            }
            case COMPOUND_BOW -> {} // a flat icon, see the item model
        }
    }

    // ===== The weapons themselves =====

    private static void shield(Draw d, boolean straps) {
        int strapFlag = CapsShieldItem.isElectromagnetic(d.stack()) ? 0 : (straps ? 1 : 2);
        HeroLivery skin = HeroLivery.of(d.entity(), "SHIELD", HeroLivery.model("captain_americas_shield"));
        CapsShieldShape shape = CapsShieldShape.INSTANCE;
        TabulaModel.BakedTabulaModel model = HeroWeaponModels.get("captain_americas_shield");
        layers(d, skin, null, (buffer, tint, light) -> {
            // The disc is drawn with its back faces culled, the straps as they come
            CapsShieldShape.render(shape.disc, d.pose(), buffer, 3.0874999f / 16, light);
        }, true);
        layers(d, skin, null, (buffer, tint, light) -> {
            CapsShieldShape.render(shape.straps, d.pose(), buffer, 1 / 16.0f, light);
            if (strapFlag == 1 && model != null) {
                render(HeroWeaponModels.part(model, "strapWrist"), d, buffer, light, 0xFFFFFF);
                render(HeroWeaponModels.part(model, "strapGrip"), d, buffer, light, 0xFFFFFF);
            }
        }, false);
    }

    private static void sword(Draw d) {
        switch (d.weapon()) {
            case KATANA -> model(d, "katana", "sword");
            case CHOKUTO -> model(d, "chokuto", "sword");
            default -> model(d, "scimitar", "root");
        }
    }

    /** The staff is one half drawn twice; {@code extension} 0 folds it up. */
    private static void staff(Draw d, float extension) {
        TabulaModel.BakedTabulaModel model = HeroWeaponModels.get("bo_staff");
        if (model == null) {
            return;
        }
        ModelPart middle = HeroWeaponModels.part(model, "shape2");
        ModelPart end = HeroWeaponModels.part(model, "shape3");
        middle.y = Mth.lerp(extension, 0.5f, 8);
        middle.xScale = middle.zScale = 0.85f;
        end.y = Mth.lerp(extension, 1, 16);
        end.xScale = end.zScale = 0.7f;
        HeroLivery skin = HeroLivery.of(d.entity(), "BO_STAFF", HeroLivery.model("bo_staff"));
        layers(d, skin, null, (buffer, tint, light) -> {
            for (int half = 0; half < 2; half++) {
                d.pose().pushPose();
                if (half == 1) {
                    d.rotX(180);
                }
                render(middle, d, buffer, light, 0xFFFFFF);
                render(end, d, buffer, light, 0xFFFFFF);
                render(HeroWeaponModels.part(model, "shape1"), d, buffer, light, 0xFFFFFF);
                d.pose().popPose();
            }
        }, false);
    }

    private static void coldGun(Draw d) {
        model(d, "cold_gun", "shape1", HeroLivery.modelWithLights("cold_gun"));
        float alpha = timer(d, "fiskheroes:aiming_timer");
        if (alpha <= 0) {
            return;
        }
        // Original RenderItemColdGun: sparks round the muzzle while aiming
        float u = 0.0625f;
        Vec3 v1 = new Vec3(0, 1.75f * u, 13.5f * u);
        Vec3 v2 = new Vec3(1.1f * u, 3.5f * u, 13.5f * u);
        Vec3 v3 = new Vec3(-1.1f * u, 3.5f * u, 13.5f * u);
        int color = sparkColor(d, "fiskheroes:cold_gun", 0x4CB5FF);
        EnergyStatic sparks = new EnergyStatic(d.entity().tickCount, d.partial());
        Vec3[][] edges = {{v1, v2}, {v2, v3}, {v3, v1}};
        for (Vec3[] edge : edges) {
            sparks.draw(d.pose(), d.buffers(), edge[0], edge[1], 1.5f, 0.5f, 0.325f, 3, color, alpha, 1);
        }
    }

    /** Original {@code RenderItemRuptureScythe}: energy crawls over the blade and shaft as it charges. */
    private static void scythe(Draw d) {
        model(d, "ruptures_scythe", "handle1");
        float f = timer(d, EnergyManipulationModifier.KEY_CHARGE);
        if (f <= 0) {
            return;
        }
        Vec3[][] edges = {{new Vec3(0, 1.4, -0.3), new Vec3(0, 1.2, 1.025)}, {new Vec3(0, 1.2, 0), new Vec3(0, -0.1, 0)}};
        int color = sparkColor(d, "fiskheroes:energy_manipulation", 0xFF0000);
        EnergyStatic sparks = new EnergyStatic(d.entity().tickCount, d.partial());
        for (Vec3[] edge : edges) {
            for (int i = 0; i < 3; i++) {
                sparks.draw(d.pose(), d.buffers(), edge[0], edge[1], 1 + f * 2, 0.5f, 0.1f + 0.4f * f, 4, color, f,
                        0.5f + 0.5f * f);
            }
        }
    }

    private static float timer(Draw d, String key) {
        return d.entity() == null ? 0 : Math.min(1, HeroDataProvider.get(d.entity())
                .map(data -> data.getFloat(key)).orElse(0.0f));
    }

    private static int sparkColor(Draw d, String property, int fallback) {
        Hero hero = HeroHelper.getHero(d.entity());
        HeroRenderer renderer = hero == null ? null : HeroRendererRegistry.get(hero.getId());
        var bound = renderer == null ? null : renderer.findProperty(property);
        return bound == null || bound.color == null ? fallback : bound.color.rgb;
    }

    private static void heatGun(Draw d) {
        TabulaModel.BakedTabulaModel model = HeroWeaponModels.get("heat_gun");
        if (model == null) {
            return;
        }
        String[] parts = {"wire1_1", "canister1", "wire2_1", "gun1", "wire3_1"};
        float[] scales = {0.5f, 0.7f, 0.5f, 1, 0.5f};
        for (int i = 0; i < parts.length; i++) {
            ModelPart part = HeroWeaponModels.part(model, parts[i]);
            part.xScale = part.yScale = part.zScale = scales[i];
        }
        HeroLivery skin = HeroLivery.of(d.entity(), "HEAT_GUN", HeroLivery.modelWithLights("heat_gun"));
        layers(d, skin, null, (buffer, tint, light) -> {
            for (String name : parts) {
                render(HeroWeaponModels.part(model, name), d, buffer, light, 0xFFFFFF);
            }
        }, false);
    }

    private static void ripsGun(Draw d) {
        TabulaModel.BakedTabulaModel model = HeroWeaponModels.get("rip_hunters_gun");
        if (model == null) {
            return;
        }
        HeroWeaponModels.part(model, "shape50").zRot = Mth.PI / 6 * (1 + (d.entity() == null ? 0 : cooldown(d) * 2));
        HeroLivery skin = HeroLivery.of(d.entity(), "RIPS_GUN", HeroLivery.modelWithLights("rip_hunters_gun"));
        // Its lights take the colour of the wearer's energy bolts
        int color = propertyColor(d.entity(), "fiskheroes:energy_bolt", 0x005EFF);
        layers(d, skin, color, (buffer, tint, light) ->
                render(HeroWeaponModels.part(model, "shape1"), d, buffer, light, tint), false);
    }

    private static void pistol(Draw d, float flash) {
        boolean eagle = d.weapon() == HeroWeapon.DESERT_EAGLE;
        String name = eagle ? "desert_eagle" : "beretta_93r";
        TabulaModel.BakedTabulaModel model = HeroWeaponModels.get(name);
        if (model == null) {
            return;
        }
        float x = Mth.sin(Mth.PI * flash * flash);
        if (eagle) {
            HeroWeaponModels.part(model, "chamber").z = -0.7f + x * 2;
            HeroWeaponModels.part(model, "hammer").xRot = -0.5236f - x * 2;
        } else {
            HeroWeaponModels.part(model, "chamber").z = 6.462f + x * 3;
            HeroWeaponModels.part(model, "hammer").xRot = -0.5236f - (float) Math.log1p(x * 20) * 0.325f;
            HeroWeaponModels.part(model, "cube_r3").xRot = -0.7854f;
        }
        HeroLivery skin = HeroLivery.of(d.entity(), d.weapon().livery, HeroLivery.model(name));
        layers(d, skin, null, (buffer, tint, light) ->
                render(HeroWeaponModels.part(model, "root"), d, buffer, light, 0xFFFFFF), false);
    }

    /** Original {@code SHRenderHooks.renderMuzzleFlash} for gunpowder, the suit pistols' propellant. */
    private static void muzzleFlash(Draw d, float flash) {
        if (flash <= 0 || d.entity() == null) {
            return;
        }
        float progress = 1 - flash;
        float f = 1 - (float) Math.pow(progress, 5);
        float scale = 0.0625f;
        float ticks = d.entity().tickCount + d.partial();
        boolean eagle = d.weapon() == HeroWeapon.DESERT_EAGLE;
        d.pose().pushPose();
        d.translate(0, (eagle ? -2.35f : -1.3f) * scale, (eagle ? -7.8f : -10.2f) * scale);
        d.rotX(90);
        float x = scale * Mth.sin(Mth.PI * f) * 4;
        fire(d, x, f * f * f * 10, ticks);
        d.rotX(-180);
        fire(d, x, 0.5f, ticks);
        x = scale * Mth.sin(Mth.PI * progress) * 2;
        float y = scale * Mth.sin(Mth.PI * progress * progress) * 40;
        d.rotX(90);
        for (int i = 0; i < 4; i++) {
            d.pose().pushPose();
            d.rotX(45);
            fire(d, x, y, ticks);
            d.pose().popPose();
            d.rotZ(90);
        }
        d.pose().popPose();
    }

    private static void fire(Draw d, float scale, float scaleY, float ticks) {
        com.fiskmods.heroes.client.render.effect.ModelDetailsEffectRenderer.renderFire(d.pose(), d.buffers(), scale,
                scaleY, ticks, 0.7f);
    }

    private static void compoundBow(Draw d, boolean withArrow) {
        LivingEntity entity = d.entity();
        float drawback = 0;
        if (entity instanceof Player player && d.using()) {
            double time = Math.max(1, WeaponRaycastHelper.getHeroReducedAttribute(player, HeroAttribute.BOW_DRAWBACK, 30));
            drawback = (float) Math.min((player.getTicksUsingItem() + d.partial()) / time, 1);
        }
        drawback = Mth.sin(drawback * 1.5f) / 1.5f;
        float z = 0.625f + Mth.sin(1.075f + drawback) - 0.9f;
        Vector3f wheel1 = new Vector3f(0, 0.15f, 0.17f);
        Vector3f end1 = new Vector3f(0, 0.91f - 0.55f * drawback, z);
        Vector3f wheel2 = new Vector3f(0, -1.63125f, 0.05f);
        Vector3f end2 = new Vector3f(0, -2.3f + 0.55f * drawback, z);

        if (!CompoundBowItem.isBroken(d.stack())) {
            Vector3f nock = new Vector3f(end1).add(end2).mul(0.5f).add(0, -0.15f, drawback * 1.3f);
            VertexConsumer lines = d.buffers().getBuffer(RenderType.lines());
            line(d.pose(), lines, wheel1, end1);
            line(d.pose(), lines, wheel2, end2);
            line(d.pose(), lines, end1, nock);
            line(d.pose(), lines, nock, end2);
        }

        TabulaModel.BakedTabulaModel model = HeroWeaponModels.get("compound_bow");
        if (model != null) {
            HeroWeaponModels.part(model, "archBottom1").xRot = 0.1308997f - drawback;
            HeroWeaponModels.part(model, "archTop1").xRot = 0.18151425f - drawback;
            HeroLivery skin = HeroLivery.of(entity, "COMPOUND_BOW", HeroLivery.model("compound_bow"));
            layers(d, skin, null, (buffer, tint, light) -> {
                for (String name : new String[]{"archBottom1", "base1", "archTop1"}) {
                    render(HeroWeaponModels.part(model, name), d, buffer, light, 0xFFFFFF);
                }
            }, false);
        }

        if (withArrow && d.using()) {
            d.pose().pushPose();
            d.rotY(90);
            d.rotZ(90);
            d.translate((end1.y + end2.y) / 2 - 0.15f, (end1.z + end2.z) / 2 + drawback * 1.3f, 0);
            d.scale(2.3f);
            d.translate(0, -0.5625f, 0);
            arrow(d);
            d.pose().popPose();
        }
    }

    /** The original {@code ModelArrow}: a long thin arrow with a small head. */
    private static void arrow(Draw d) {
        TabulaModel.BakedTabulaModel model = HeroWeaponModels.get("arrow");
        if (model == null) {
            return;
        }
        String[] parts = {"arrowHeadBase", "featherMain2", "featherMain1", "featherMain3", "stick"};
        float[][] scales = {{0.3f, 0.4f, 0.15f}, {0.2f, 0.5f, 0.2f}, {0.2f, 0.5f, 0.2f}, {0.2f, 0.5f, 0.2f}, {0.3f, 1, 0.3f}};
        for (int i = 0; i < parts.length; i++) {
            ModelPart part = HeroWeaponModels.part(model, parts[i]);
            part.xScale = scales[i][0];
            part.yScale = scales[i][1];
            part.zScale = scales[i][2];
        }
        HeroLivery skin = HeroLivery.of(d.entity(), "ARROW", new HeroLivery(
                new ResourceLocation(FiskHeroesMod.MOD_ID, "textures/heroes/arrow/arrow.png"), null));
        layers(d, skin, null, (buffer, tint, light) -> {
            for (String name : parts) {
                render(HeroWeaponModels.part(model, name), d, buffer, light, 0xFFFFFF);
            }
        }, false);
    }

    // ===== Drawing =====

    private static void model(Draw d, String name, String root) {
        model(d, name, root, HeroLivery.model(name));
    }

    /** A model with one root part, painted with the wearer's livery for this weapon or its own textures. */
    private static void model(Draw d, String name, String root, HeroLivery fallback) {
        TabulaModel.BakedTabulaModel model = HeroWeaponModels.get(name);
        if (model == null) {
            return;
        }
        HeroLivery skin = HeroLivery.of(d.entity(), d.weapon().livery, fallback);
        layers(d, skin, null, (buffer, tint, light) ->
                render(HeroWeaponModels.part(model, root), d, buffer, light, 0xFFFFFF), false);
    }

    private interface Geometry {
        /** @param color what to tint this layer with */
        void render(VertexConsumer buffer, int color, int light);
    }

    /** The texture, then the lights over it at full brightness ({@code TexturePair.render}). */
    private static void layers(Draw d, HeroLivery skin, @Nullable Integer lightsColor, Geometry geometry, boolean cull) {
        RenderType type = cull ? RenderType.entityCutout(skin.texture()) : RenderType.entityCutoutNoCull(skin.texture());
        VertexConsumer buffer = d.buffers().getBuffer(type);
        if (d.stack().hasFoil()) {
            buffer = VertexMultiConsumer.create(d.buffers().getBuffer(RenderType.entityGlintDirect()), buffer);
        }
        geometry.render(buffer, 0xFFFFFF, d.light());
        if (skin.lights() != null) {
            geometry.render(d.buffers().getBuffer(RenderType.text(skin.lights())),
                    lightsColor == null ? 0xFFFFFF : lightsColor, FULL_BRIGHT);
        }
    }

    private static void render(ModelPart part, Draw d, VertexConsumer buffer, int light, int color) {
        part.render(d.pose(), buffer, light, OverlayTexture.NO_OVERLAY,
                (color >> 16 & 255) / 255.0f, (color >> 8 & 255) / 255.0f, (color & 255) / 255.0f, 1);
    }

    private static void line(PoseStack pose, VertexConsumer buffer, Vector3f from, Vector3f to) {
        Matrix4f matrix = pose.last().pose();
        Matrix3f normals = pose.last().normal();
        Vector3f normal = new Vector3f(to).sub(from).normalize();
        normals.transform(normal);
        for (Vector3f point : new Vector3f[]{from, to}) {
            buffer.vertex(matrix, point.x, point.y, point.z).color(0, 0, 0, 255)
                    .normal(normal.x, normal.y, normal.z).endVertex();
        }
    }

    /** {@code Vars.RECOIL} of the energy weapons: 1 when fired, back to 0 as the cooldown runs out. */
    private static float cooldown(Draw d) {
        return d.entity() instanceof Player player
                ? player.getCooldowns().getCooldownPercent(d.stack().getItem(), d.partial()) : 0;
    }

    /** The original's tonfa spin: half a turn with every swing, from whichever end it was left on. */
    private static float tonfaAngle(Draw d, boolean mirrored) {
        LivingEntity entity = d.entity();
        if (entity == null) {
            return 1;
        }
        InteractionHand swinging = mirrored ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        boolean inProgress = entity.swinging && entity.swingingArm == swinging;
        float f = inProgress ? entity.getAttackAnim(d.partial()) : 0;
        if (f == 0 && !inProgress) {
            f = 1;
        }
        f = Math.min(f * 1.5f, 1);
        if (HeroWeaponClient.tonfaTurned(entity, mirrored)) {
            f--;
        }
        return 1 + f * 180;
    }

    private static int propertyColor(@Nullable LivingEntity entity, String type, int fallback) {
        Hero hero = entity == null ? null : HeroHelper.getHero(entity);
        HeroRenderer renderer = hero == null ? null : HeroRendererRegistry.get(hero.getId());
        RenderScriptObjects.RenderProperty property = renderer == null ? null : renderer.findProperty(type);
        return property == null ? fallback : property.color.rgb;
    }
}

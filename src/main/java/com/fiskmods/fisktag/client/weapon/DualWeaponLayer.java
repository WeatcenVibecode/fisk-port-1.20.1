package com.fiskmods.fisktag.client.weapon;

import com.fiskmods.fisktag.FiskTagWeaponAnimation;
import com.fiskmods.fisktag.FiskTagWeaponDef;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.HumanoidArm;

/** The second pistol of a dual weapon, in the free hand (original {@code SHRenderHooks.renderItemIn3rdPerson}). */
final class DualWeaponLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    DualWeaponLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing,
                       float limbSwingAmount, float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
        FiskTagWeaponDef def = FiskTagWeaponAnimation.heldWeapon(player);
        if (def == null || !WeaponItemRenderer.isDual(def) || !player.getOffhandItem().isEmpty() || player.isInvisible()) {
            return;
        }
        WeaponRenderer renderer = WeaponRenderers.of(player.getMainHandItem());
        if (renderer == null) {
            return;
        }
        HumanoidArm arm = player.getMainArm().getOpposite();
        pose.pushPose();
        getParentModel().translateToHand(arm, pose);
        WeaponItemRenderer.thirdPerson(pose, buffers, renderer, def, player, arm == HumanoidArm.LEFT, light,
                Minecraft.getInstance().getFrameTime());
        pose.popPose();
    }
}

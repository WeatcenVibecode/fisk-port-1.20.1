package com.fiskmods.fisktag.client.weapon;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

/** Hooks the weapon item into the custom renderer and the original first person arm. */
public enum WeaponClientExtensions implements IClientItemExtensions {
    INSTANCE;

    private int usedAt = Integer.MIN_VALUE;

    /**
     * The local player pulled the trigger. Vanilla lowers the item after every use, which the original weapons did not.
     */
    public static void used(Player player) {
        INSTANCE.usedAt = player.tickCount;
    }

    @Override
    public BlockEntityWithoutLevelRenderer getCustomRenderer() {
        return WeaponItemRenderer.instance();
    }

    @Override
    public boolean applyForgeHandTransform(PoseStack poseStack, LocalPlayer player, HumanoidArm arm, ItemStack itemInHand,
                                           float partialTick, float equipProcess, float swingProcess) {
        int since = player.tickCount - usedAt;
        float equip = since >= 0 && since <= 4 ? 0.0f : equipProcess;
        WeaponItemRenderer.legacyFirstPersonArm(poseStack, arm == HumanoidArm.RIGHT ? 1 : -1, equip, swingProcess);
        return true;
    }
}

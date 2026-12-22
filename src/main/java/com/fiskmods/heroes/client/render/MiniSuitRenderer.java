package com.fiskmods.heroes.client.render;

import com.fiskmods.heroes.common.item.MiniSuitItem;
import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

import java.util.UUID;

/** Original {@code RenderItemMiniSuit}: the suit worn by a small stand-in nobody sees. */
public final class MiniSuitRenderer {
    private static RemotePlayer wearer;

    private MiniSuitRenderer() {}

    public static IClientItemExtensions extension() {
        return new IClientItemExtensions() {
            private BlockEntityWithoutLevelRenderer renderer;

            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (renderer == null) {
                    renderer = new BlockEntityWithoutLevelRenderer(null, null) {
                        @Override
                        public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose,
                                                 MultiBufferSource buffers, int light, int overlay) {
                            draw(stack, pose, buffers, light);
                        }
                    };
                }
                return renderer;
            }
        };
    }

    private static void draw(ItemStack stack, PoseStack pose, MultiBufferSource buffers, int light) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        if (wearer == null || wearer.level() != level) {
            wearer = new RemotePlayer(level, new GameProfile(UUID.randomUUID(), "mini_suit"));
            wearer.setInvisible(true);
        }
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS,
                EquipmentSlot.FEET}) {
            wearer.setItemSlot(slot, MiniSuitItem.piece(stack, slot));
        }
        wearer.setOnGround(true);
        if (Minecraft.getInstance().player != null) {
            wearer.setPos(Minecraft.getInstance().player.position());
        }
        EntityRenderDispatcher dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
        pose.pushPose();
        pose.translate(0.5, 0.02, 0.5);
        pose.scale(0.48f, 0.48f, 0.48f);
        dispatcher.setRenderShadow(false);
        dispatcher.render(wearer, 0.0, 0.0, 0.0, 0.0f, 1.0f, pose, buffers, light);
        dispatcher.setRenderShadow(true);
        pose.popPose();
    }
}

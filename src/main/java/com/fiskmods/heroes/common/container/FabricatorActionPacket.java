package com.fiskmods.heroes.common.container;

import com.fiskmods.heroes.common.recipe.FabricatorUnlockManager;
import com.fiskmods.heroes.common.tileentity.DisplayStandBlockEntity;
import com.fiskmods.heroes.common.tileentity.SuitFabricatorBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Client-to-server packet for Suit Fabricator actions (unlock node, fabricate suit, auto-fill)
 * and Display Stand actions (swap suit, rotate).
 */
public class FabricatorActionPacket {
    public enum Action {
        UNLOCK_NODE,
        FABRICATE_SUIT,
        AUTO_FILL,
        DISPLAY_SWAP_SUIT,
        DISPLAY_ROTATE
    }

    private final Action action;
    private final BlockPos pos;
    private final ResourceLocation targetId;

    public FabricatorActionPacket(Action action, BlockPos pos, ResourceLocation targetId) {
        this.action = action;
        this.pos = pos;
        this.targetId = targetId;
    }

    public static void encode(FabricatorActionPacket pkt, FriendlyByteBuf buf) {
        buf.writeEnum(pkt.action);
        buf.writeBlockPos(pkt.pos);
        buf.writeResourceLocation(pkt.targetId);
    }

    public static FabricatorActionPacket decode(FriendlyByteBuf buf) {
        return new FabricatorActionPacket(buf.readEnum(Action.class), buf.readBlockPos(), buf.readResourceLocation());
    }

    public static void handle(FabricatorActionPacket pkt, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer player = ctx.getSender();
            if (player == null) return;
            if (player.distanceToSqr(pkt.pos.getX() + 0.5, pkt.pos.getY() + 0.5, pkt.pos.getZ() + 0.5) > 64.0) {
                return;
            }

            BlockEntity be = player.level().getBlockEntity(pkt.pos);
            switch (pkt.action) {
                case UNLOCK_NODE -> {
                    if (be instanceof SuitFabricatorBlockEntity fab && player.containerMenu instanceof SuitFabricatorMenu) {
                        FabricatorUnlockManager.CheckResult res = fab.tryUnlockNode(player, pkt.targetId);
                        if (!res.ok() && !res.messageKey().isEmpty()) {
                            player.displayClientMessage(Component.translatable(res.messageKey()), true);
                        }
                    }
                }
                case FABRICATE_SUIT -> {
                    if (be instanceof SuitFabricatorBlockEntity fab && player.containerMenu instanceof SuitFabricatorMenu) {
                        FabricatorUnlockManager.CheckResult res = fab.tryFabricateSuit(player, pkt.targetId);
                        if (res.ok()) {
                            player.displayClientMessage(Component.translatable("gui.suit_fabricator.printed"), true);
                        } else if (!res.messageKey().isEmpty()) {
                            player.displayClientMessage(Component.translatable(res.messageKey()), true);
                        }
                    }
                }
                case AUTO_FILL -> {
                    if (be instanceof SuitFabricatorBlockEntity fab && player.containerMenu instanceof SuitFabricatorMenu) {
                        fab.autoFillFromPlayer(player, pkt.targetId);
                    }
                }
                case DISPLAY_SWAP_SUIT -> {
                    if (be instanceof DisplayStandBlockEntity stand && player.containerMenu instanceof DisplayStandMenu) {
                        stand.swapSuitWithPlayer(player);
                    }
                }
                case DISPLAY_ROTATE -> {
                    if (be instanceof DisplayStandBlockEntity stand && player.containerMenu instanceof DisplayStandMenu) {
                        if (stand.canModify(player)) {
                            stand.cycleRotation();
                        }
                    }
                }
            }
        });
        ctx.setPacketHandled(true);
    }
}

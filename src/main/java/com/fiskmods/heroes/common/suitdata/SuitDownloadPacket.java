package com.fiskmods.heroes.common.suitdata;

import com.fiskmods.heroes.common.block.BlocksItemsModule;
import com.fiskmods.heroes.common.recipe.FabricatorUnlockManager;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

/** The suits chosen on the database screen, to be written to the drive in hand. */
public record SuitDownloadPacket(BlockPos pos, List<ResourceLocation> suits) {
    public static void encode(SuitDownloadPacket packet, FriendlyByteBuf buf) {
        buf.writeBlockPos(packet.pos);
        buf.writeCollection(packet.suits, FriendlyByteBuf::writeResourceLocation);
    }

    public static SuitDownloadPacket decode(FriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        return new SuitDownloadPacket(pos, buf.readCollection(ArrayList::new, FriendlyByteBuf::readResourceLocation));
    }

    public static void handle(SuitDownloadPacket packet, Supplier<NetworkEvent.Context> context) {
        context.get().enqueueWork(() -> apply(context.get().getSender(), packet));
        context.get().setPacketHandled(true);
    }

    public static void apply(ServerPlayer player, SuitDownloadPacket packet) {
        if (player == null || player.distanceToSqr(packet.pos.getX() + 0.5, packet.pos.getY() + 0.5,
                packet.pos.getZ() + 0.5) > 64.0
                || !player.level().getBlockState(packet.pos).is(BlocksItemsModule.SUIT_DATABASE.get())) {
            return;
        }
        ItemStack drive = player.getMainHandItem();
        if (!(drive.getItem() instanceof SuitDriveItem)) {
            return;
        }
        Set<ResourceLocation> unlocked = FabricatorUnlockManager.getUnlockedNodes(player);
        SuitDriveItem.set(drive, packet.suits.stream().distinct().limit(256)
                .filter(id -> player.isCreative() || unlocked.contains(id)).toList());
        if (!SuitDriveItem.get(drive).isEmpty()) {
            com.fiskmods.heroes.common.event.Achievements.grant(player, "download_suit");
        }
        player.level().playSound(null, packet.pos, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.6f, 1.2f);
    }
}

package com.fiskmods.heroes.common.treadmill;

import com.fiskmods.heroes.common.speed.SpeedExperience;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** What the runner's rhythm game tells the server: the belt speeds up, runs down, or a streak was completed. */
public record TreadmillPacket(BlockPos pos, Step step) {
    public enum Step { GOOD, MISSED, STREAK }

    public static void encode(TreadmillPacket packet, FriendlyByteBuf buf) {
        buf.writeBlockPos(packet.pos);
        buf.writeEnum(packet.step);
    }

    public static TreadmillPacket decode(FriendlyByteBuf buf) {
        return new TreadmillPacket(buf.readBlockPos(), buf.readEnum(Step.class));
    }

    public static void handle(TreadmillPacket packet, Supplier<NetworkEvent.Context> context) {
        ServerPlayer player = context.get().getSender();
        context.get().enqueueWork(() -> {
            if (player != null) {
                apply(player, packet);
            }
        });
        context.get().setPacketHandled(true);
    }

    public static void apply(ServerPlayer player, TreadmillPacket packet) {
        if (!player.level().isLoaded(packet.pos)
                || !(player.level().getBlockEntity(packet.pos) instanceof TreadmillBlockEntity treadmill)
                || treadmill.runner() != player) {
            return;
        }
        if (packet.step != Step.STREAK) {
            treadmill.setSlowing(packet.step == Step.MISSED);
        } else if (player.level().getGameTime() - treadmill.lastReward >= 10) { // a streak takes longer than this
            treadmill.lastReward = player.level().getGameTime();
            SpeedExperience.add(player, 1);
        }
    }
}

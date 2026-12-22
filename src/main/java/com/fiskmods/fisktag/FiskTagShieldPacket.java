package com.fiskmods.fisktag;

import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

/** A right click with an empty hand on nothing, which only the client notices: the support class's shield. */
public record FiskTagShieldPacket() {
    public static void encode(FiskTagShieldPacket packet, FriendlyByteBuf buf) {
    }

    public static FiskTagShieldPacket decode(FriendlyByteBuf buf) {
        return new FiskTagShieldPacket();
    }

    public static void handle(FiskTagShieldPacket packet, Supplier<NetworkEvent.Context> context) {
        context.get().enqueueWork(() -> {
            ServerPlayer player = context.get().getSender();
            if (player != null) {
                FiskTagShieldEntity.tryPlace(player);
            }
        });
        context.get().setPacketHandled(true);
    }
}

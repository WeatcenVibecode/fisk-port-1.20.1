package com.fiskmods.heroes.common.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Server to client: play a sound event at an entity (original {@code MessageSoundDispatch}). */
public record SoundEventPacket(int entityId, String soundId) {
    public static void encode(SoundEventPacket packet, FriendlyByteBuf buf) {
        buf.writeVarInt(packet.entityId);
        buf.writeUtf(packet.soundId);
    }

    public static SoundEventPacket decode(FriendlyByteBuf buf) {
        return new SoundEventPacket(buf.readVarInt(), buf.readUtf());
    }

    public static void handle(SoundEventPacket packet, Supplier<NetworkEvent.Context> context) {
        context.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> com.fiskmods.heroes.client.sound.ClientSounds.play(packet.entityId, packet.soundId)));
        context.get().setPacketHandled(true);
    }
}

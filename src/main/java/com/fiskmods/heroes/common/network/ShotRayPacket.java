package com.fiskmods.heroes.common.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Original {@code MessageProjectile.Cast}: a shot ray for clients to draw. */
public record ShotRayPacket(int shooterId, Vec3 origin, Vec3 target, float duration, float radius, int trail) {
    public static void encode(ShotRayPacket pkt, FriendlyByteBuf buf) {
        buf.writeVarInt(pkt.shooterId);
        write(buf, pkt.origin);
        write(buf, pkt.target);
        buf.writeFloat(pkt.duration);
        buf.writeFloat(pkt.radius);
        buf.writeByte(pkt.trail);
    }

    public static ShotRayPacket decode(FriendlyByteBuf buf) {
        return new ShotRayPacket(buf.readVarInt(), read(buf), read(buf), buf.readFloat(), buf.readFloat(), buf.readByte());
    }

    private static void write(FriendlyByteBuf buf, Vec3 v) {
        buf.writeDouble(v.x);
        buf.writeDouble(v.y);
        buf.writeDouble(v.z);
    }

    private static Vec3 read(FriendlyByteBuf buf) {
        return new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
    }

    public static void handle(ShotRayPacket pkt, Supplier<NetworkEvent.Context> context) {
        context.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> com.fiskmods.heroes.client.render.projectile.ShotEffects.add(pkt)));
        context.get().setPacketHandled(true);
    }
}

package com.fiskmods.fisktag;

import com.fiskmods.fisktag.client.weapon.WeaponShots;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** A FiskTag weapon was fired: clients kick its recoil and draw the shots (original {@code SFXGunShoot}). */
public record FiskTagShotPacket(int shooterId, List<Vec3> ends, List<Vec3> arcs) {
    private static final int MAX_ENDS = 64;

    public static void encode(FiskTagShotPacket packet, FriendlyByteBuf buf) {
        buf.writeVarInt(packet.shooterId);
        write(buf, packet.ends);
        write(buf, packet.arcs);
    }

    public static FiskTagShotPacket decode(FriendlyByteBuf buf) {
        return new FiskTagShotPacket(buf.readVarInt(), read(buf), read(buf));
    }

    private static void write(FriendlyByteBuf buf, List<Vec3> points) {
        int count = Math.min(MAX_ENDS, points.size());
        buf.writeVarInt(count);
        for (int i = 0; i < count; i++) {
            Vec3 point = points.get(i);
            buf.writeDouble(point.x);
            buf.writeDouble(point.y);
            buf.writeDouble(point.z);
        }
    }

    private static List<Vec3> read(FriendlyByteBuf buf) {
        int count = Math.min(MAX_ENDS, buf.readVarInt());
        List<Vec3> points = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            points.add(new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()));
        }
        return points;
    }

    public static void handle(FiskTagShotPacket packet, Supplier<NetworkEvent.Context> context) {
        context.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> WeaponShots.shot(packet.shooterId, packet.ends, packet.arcs)));
        context.get().setPacketHandled(true);
    }
}

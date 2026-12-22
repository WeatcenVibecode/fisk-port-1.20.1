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
public record FiskTagShotPacket(int shooterId, List<Vec3> ends) {
    private static final int MAX_ENDS = 64;

    public static void encode(FiskTagShotPacket packet, FriendlyByteBuf buf) {
        buf.writeVarInt(packet.shooterId);
        int count = Math.min(MAX_ENDS, packet.ends.size());
        buf.writeVarInt(count);
        for (int i = 0; i < count; i++) {
            Vec3 end = packet.ends.get(i);
            buf.writeDouble(end.x);
            buf.writeDouble(end.y);
            buf.writeDouble(end.z);
        }
    }

    public static FiskTagShotPacket decode(FriendlyByteBuf buf) {
        int shooter = buf.readVarInt();
        int count = Math.min(MAX_ENDS, buf.readVarInt());
        List<Vec3> ends = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            ends.add(new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()));
        }
        return new FiskTagShotPacket(shooter, ends);
    }

    public static void handle(FiskTagShotPacket packet, Supplier<NetworkEvent.Context> context) {
        context.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> WeaponShots.shot(packet.shooterId, packet.ends)));
        context.get().setPacketHandled(true);
    }
}

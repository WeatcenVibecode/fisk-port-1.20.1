package com.fiskmods.heroes.common.network;

import com.fiskmods.heroes.common.entity.TentacleEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import javax.annotation.Nullable;
import java.util.function.Supplier;

/** Where a tentacle holds on to a block, or that it let go (original {@code MessageTentacle.Anchor}). */
public record TentacleAnchorPacket(int entityId, @Nullable Vec3 point, @Nullable Direction side) {
    public static void writeAnchor(FriendlyByteBuf buf, @Nullable Vec3 point, @Nullable Direction side) {
        buf.writeBoolean(point != null && side != null);
        if (point != null && side != null) {
            buf.writeDouble(point.x);
            buf.writeDouble(point.y);
            buf.writeDouble(point.z);
            buf.writeByte(side.get3DDataValue());
        }
    }

    public static void encode(TentacleAnchorPacket packet, FriendlyByteBuf buf) {
        buf.writeVarInt(packet.entityId);
        writeAnchor(buf, packet.point, packet.side);
    }

    public static TentacleAnchorPacket decode(FriendlyByteBuf buf) {
        int id = buf.readVarInt();
        if (!buf.readBoolean()) {
            return new TentacleAnchorPacket(id, null, null);
        }
        Vec3 point = new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
        return new TentacleAnchorPacket(id, point, Direction.from3DDataValue(buf.readByte()));
    }

    public static void handle(TentacleAnchorPacket packet, Supplier<NetworkEvent.Context> context) {
        context.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> {
            var level = net.minecraft.client.Minecraft.getInstance().level;
            if (level != null && level.getEntity(packet.entityId) instanceof TentacleEntity tentacle) {
                tentacle.setAnchorPoint(packet.point, packet.side, BlockPos.ZERO);
            }
        }));
        context.get().setPacketHandled(true);
    }
}

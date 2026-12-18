package com.fiskmods.heroes.common.network;

import com.fiskmods.heroes.client.ClientPacketHandler;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class SyncHeroDataPacket {
    private final int entityId;
    private final CompoundTag dataTag;

    public SyncHeroDataPacket(int entityId, CompoundTag dataTag) {
        this.entityId = entityId;
        this.dataTag = dataTag != null ? dataTag : new CompoundTag();
    }

    public static void encode(SyncHeroDataPacket pkt, FriendlyByteBuf buf) {
        buf.writeVarInt(pkt.entityId);
        buf.writeNbt(pkt.dataTag);
    }

    public static SyncHeroDataPacket decode(FriendlyByteBuf buf) {
        int entityId = buf.readVarInt();
        CompoundTag tag = buf.readNbt();
        return new SyncHeroDataPacket(entityId, tag);
    }

    public static void handle(SyncHeroDataPacket pkt, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                ClientPacketHandler.handleSyncHeroData(pkt.entityId, pkt.dataTag)));
        ctx.setPacketHandled(true);
    }
}

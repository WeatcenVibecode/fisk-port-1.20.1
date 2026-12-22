package com.fiskmods.heroes.common.network;

import com.fiskmods.heroes.common.animation.PlayerAnimation;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import javax.annotation.Nullable;
import java.util.function.Supplier;

/** Original {@code MessagePlayAnimation}: an animation the server decided on (leap, web gadget shot). */
public class PlayAnimationPacket {
    private final int entityId;
    private final PlayerAnimation animation;
    private final int ticks;
    @Nullable
    private final PlayerAnimation next;
    private final int nextTicks;

    public PlayAnimationPacket(int entityId, PlayerAnimation animation, int ticks, @Nullable PlayerAnimation next, int nextTicks) {
        this.entityId = entityId;
        this.animation = animation;
        this.ticks = ticks;
        this.next = next;
        this.nextTicks = nextTicks;
    }

    public static void send(Entity entity, PlayerAnimation animation, int ticks) {
        send(entity, animation, ticks, null, 0);
    }

    public static void send(Entity entity, PlayerAnimation animation, int ticks, @Nullable PlayerAnimation next, int nextTicks) {
        ModNetwork.sendToTrackingAndSelf(entity, new PlayAnimationPacket(entity.getId(), animation, ticks, next, nextTicks));
    }

    public static void encode(PlayAnimationPacket pkt, FriendlyByteBuf buf) {
        buf.writeVarInt(pkt.entityId);
        buf.writeEnum(pkt.animation);
        buf.writeVarInt(pkt.ticks);
        buf.writeBoolean(pkt.next != null);
        if (pkt.next != null) {
            buf.writeEnum(pkt.next);
            buf.writeVarInt(pkt.nextTicks);
        }
    }

    public static PlayAnimationPacket decode(FriendlyByteBuf buf) {
        int id = buf.readVarInt();
        PlayerAnimation animation = buf.readEnum(PlayerAnimation.class);
        int ticks = buf.readVarInt();
        if (!buf.readBoolean()) {
            return new PlayAnimationPacket(id, animation, ticks, null, 0);
        }
        return new PlayAnimationPacket(id, animation, ticks, buf.readEnum(PlayerAnimation.class), buf.readVarInt());
    }

    public static void handle(PlayAnimationPacket pkt, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                com.fiskmods.heroes.client.animation.ClientAnimations.play(pkt.entityId, pkt.animation, pkt.ticks, pkt.next, pkt.nextTicks)));
        ctx.setPacketHandled(true);
    }
}

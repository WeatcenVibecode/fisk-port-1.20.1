package com.fiskmods.heroes.common.network;

import com.fiskmods.heroes.common.flight.ControlledFlightServer;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Client to server messages for {@code controlled_flight}. Movement is client-authoritative in 1.20, so the client reports its
 * input-driven state changes (toggle, dive, barrel roll) and collision numbers; the server validates and applies them.
 */
public class ControlledFlightPacket {
    public static final int KIND_FLYING = 0;
    public static final int KIND_DIVING = 1;
    public static final int KIND_GLIDING = 2;

    public enum Op {
        SET_FLYING,
        DIVE,
        ROLL,
        IMPACT,
        SET_GLIDING
    }

    public final Op op;
    /** SET_FLYING: 0/1; ROLL: -1/+1; IMPACT: kind. */
    public final int value;
    public final boolean flag;
    public final float vel;
    public final float mx;
    public final float my;
    public final float mz;

    public ControlledFlightPacket(Op op, int value, boolean flag, float vel, float mx, float my, float mz) {
        this.op = op;
        this.value = value;
        this.flag = flag;
        this.vel = vel;
        this.mx = mx;
        this.my = my;
        this.mz = mz;
    }

    public static ControlledFlightPacket setFlying(boolean flying) {
        return new ControlledFlightPacket(Op.SET_FLYING, flying ? 1 : 0, false, 0, 0, 0, 0);
    }

    public static ControlledFlightPacket setGliding(boolean gliding) {
        return new ControlledFlightPacket(Op.SET_GLIDING, gliding ? 1 : 0, false, 0, 0, 0, 0);
    }

    public static ControlledFlightPacket dive() {
        return new ControlledFlightPacket(Op.DIVE, 0, false, 0, 0, 0, 0);
    }

    public static ControlledFlightPacket roll(int direction) {
        return new ControlledFlightPacket(Op.ROLL, direction, false, 0, 0, 0, 0);
    }

    public static ControlledFlightPacket impact(int kind, boolean horizontalCollision, double vel, Vec3 motion) {
        return new ControlledFlightPacket(Op.IMPACT, kind, horizontalCollision, (float) vel,
                (float) motion.x, (float) motion.y, (float) motion.z);
    }

    public static void encode(ControlledFlightPacket p, FriendlyByteBuf buf) {
        buf.writeEnum(p.op);
        buf.writeVarInt(p.value + 1);
        buf.writeBoolean(p.flag);
        buf.writeFloat(p.vel);
        buf.writeFloat(p.mx);
        buf.writeFloat(p.my);
        buf.writeFloat(p.mz);
    }

    public static ControlledFlightPacket decode(FriendlyByteBuf buf) {
        return new ControlledFlightPacket(buf.readEnum(Op.class), buf.readVarInt() - 1, buf.readBoolean(),
                buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat());
    }

    public static void handle(ControlledFlightPacket pkt, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer player = ctx.getSender();
            if (player != null) {
                ControlledFlightServer.apply(player, pkt);
            }
        });
        ctx.setPacketHandled(true);
    }
}

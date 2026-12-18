package com.fiskmods.fisktag;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * S2C packet syncing FiskTag match scoreboard, timer, and personal stats to the client HUD.
 */
public record SyncFiskTagHudPacket(
        boolean active,
        String modeId,
        String teamId,
        int redScore,
        int blueScore,
        int remainingTicks,
        int kills,
        int deaths,
        int points,
        boolean alive,
        String feedMessage
) {
    public static SyncFiskTagHudPacket fromMatch(FiskTagMatch match, FiskTagPlayerStats stats) {
        return new SyncFiskTagHudPacket(
                match.getState() == FiskTagMatch.State.ACTIVE,
                match.getMode().getId(),
                stats.getTeam().getId(),
                match.getTeamScore(FiskTagTeam.RED),
                match.getTeamScore(FiskTagTeam.BLUE),
                match.getRemainingTicks(),
                stats.getKills(),
                stats.getDeaths(),
                stats.getPoints(),
                stats.isAlive(),
                match.getLastFeedMessage()
        );
    }

    public static SyncFiskTagHudPacket inactive() {
        return new SyncFiskTagHudPacket(false, "deathmatch", "none", 0, 0, 0, 0, 0, 0, true, "");
    }

    public static void encode(SyncFiskTagHudPacket pkt, FriendlyByteBuf buf) {
        buf.writeBoolean(pkt.active);
        buf.writeUtf(pkt.modeId, 64);
        buf.writeUtf(pkt.teamId, 16);
        buf.writeVarInt(pkt.redScore);
        buf.writeVarInt(pkt.blueScore);
        buf.writeVarInt(pkt.remainingTicks);
        buf.writeVarInt(pkt.kills);
        buf.writeVarInt(pkt.deaths);
        buf.writeVarInt(pkt.points);
        buf.writeBoolean(pkt.alive);
        buf.writeUtf(pkt.feedMessage, 128);
    }

    public static SyncFiskTagHudPacket decode(FriendlyByteBuf buf) {
        return new SyncFiskTagHudPacket(
                buf.readBoolean(),
                buf.readUtf(64),
                buf.readUtf(16),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readBoolean(),
                buf.readUtf(128)
        );
    }

    public static void handle(SyncFiskTagHudPacket pkt, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> {
            FiskTagTeam parsedTeam = FiskTagTeam.fromId(pkt.teamId);
            FiskTagClientState.update(
                    pkt.active,
                    pkt.modeId,
                    parsedTeam != null ? parsedTeam : FiskTagTeam.NONE,
                    pkt.redScore,
                    pkt.blueScore,
                    pkt.remainingTicks,
                    pkt.kills,
                    pkt.deaths,
                    pkt.points,
                    pkt.alive,
                    pkt.feedMessage
            );
        }));
        ctx.setPacketHandled(true);
    }
}

package com.fiskmods.heroes.common.network;

import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.spell.Spells;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * C2S: how far the key sequence of a spell has got, and at its end the spell to cast. A finished or dropped
 * sequence sends fraction 0; {@code spell} is its id, "?" for a wrong key, empty while still typing.
 */
public class SpellCastPacket {
    private final float fraction;
    private final String spell;

    public SpellCastPacket(float fraction, String spell) {
        this.fraction = fraction;
        this.spell = spell;
    }

    public static void encode(SpellCastPacket pkt, FriendlyByteBuf buf) {
        buf.writeFloat(pkt.fraction);
        buf.writeUtf(pkt.spell, 64);
    }

    public static SpellCastPacket decode(FriendlyByteBuf buf) {
        return new SpellCastPacket(buf.readFloat(), buf.readUtf(64));
    }

    public static void handle(SpellCastPacket pkt, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer player = ctx.getSender();
            if (player == null) return;
            HeroDataProvider.get(player).ifPresent(data -> {
                if (Spells.entry(player, data) == null) return;
                float fraction = pkt.fraction > 0.0f ? Math.min(pkt.fraction, 1.0f) : 0.0f;
                data.set("fiskheroes:spell_fraction", fraction, false);
                if (!pkt.spell.isEmpty()) {
                    Spells.cast(player, data, pkt.spell);
                }
                if (data.isDirty()) {
                    ModNetwork.sendToTrackingAndSelf(player, new SyncHeroDataPacket(player.getId(), data.popDirtyTag()));
                }
            });
        });
        ctx.setPacketHandled(true);
    }
}

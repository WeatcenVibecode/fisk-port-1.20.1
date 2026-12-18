package com.fiskmods.heroes.common.network;

import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.data.HeroEntityProxy;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroHelper;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.fiskmods.heroes.common.hero.modifier.combat.CombatModifiers;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * C2S packet submitting a completed WASD spell key sequence (e.g. Mysterio / Doctor Strange).
 */
public class SpellCastPacket {
    private final String sequence;

    public SpellCastPacket(String sequence) {
        this.sequence = sequence != null ? sequence : "";
    }

    public static void encode(SpellCastPacket pkt, FriendlyByteBuf buf) {
        buf.writeUtf(pkt.sequence, 32);
    }

    public static SpellCastPacket decode(FriendlyByteBuf buf) {
        return new SpellCastPacket(buf.readUtf(32));
    }

    public static void handle(SpellCastPacket pkt, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer player = ctx.getSender();
            if (player == null) return;
            Hero hero = HeroHelper.getHero(player);
            if (hero == null) return;

            HeroDataProvider.get(player).ifPresent(data -> {
                HeroEntityProxy proxy = HeroHelper.createProxy(player, data);
                for (ModifierEntry entry : HeroHelper.getActiveModifiers(hero, proxy)) {
                    if ("spellcasting".equals(entry.getBaseId().getPath())) {
                        CombatModifiers.SPELLCASTING.submitSpellSequence(player, entry, data, pkt.sequence);
                        break;
                    }
                }
                if (data.isDirty()) {
                    ModNetwork.sendToTrackingAndSelf(player, new SyncHeroDataPacket(player.getId(), data.popDirtyTag()));
                }
            });
        });
        ctx.setPacketHandled(true);
    }
}

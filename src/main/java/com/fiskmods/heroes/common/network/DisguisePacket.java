package com.fiskmods.heroes.common.network;

import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.hero.HeroHelper;
import com.fiskmods.heroes.common.hero.modifier.combat.ShapeShiftingModifier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** To the client: open the disguise window. To the server: the name picked in it. */
public record DisguisePacket(String name) {
    public static void encode(DisguisePacket packet, FriendlyByteBuf buf) {
        buf.writeUtf(packet.name, 16);
    }

    public static DisguisePacket decode(FriendlyByteBuf buf) {
        return new DisguisePacket(buf.readUtf(16));
    }

    public static void handle(DisguisePacket packet, Supplier<NetworkEvent.Context> context) {
        NetworkEvent.Context ctx = context.get();
        ctx.enqueueWork(() -> {
            ServerPlayer sender = ctx.getSender();
            if (sender == null) {
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> com.fiskmods.heroes.client.DisguiseScreen::open);
                return;
            }
            var hero = HeroHelper.getHero(sender);
            if (hero != null && !packet.name.isEmpty()
                    && hero.getKeyBinds().stream().anyMatch(def -> "SHAPE_SHIFT".equals(def.id()))) {
                HeroDataProvider.get(sender).ifPresent(data -> ShapeShiftingModifier.shift(data, packet.name));
            }
        });
        ctx.setPacketHandled(true);
    }
}

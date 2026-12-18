package com.fiskmods.heroes.common.network;

import com.fiskmods.heroes.common.data.HeroDataManagerProxy;
import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.data.HeroEntityProxy;
import com.fiskmods.heroes.common.hero.AttributeEntry;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroAttribute;
import com.fiskmods.heroes.common.hero.HeroHelper;
import com.fiskmods.heroes.common.hero.KeyBindDef;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.fiskmods.heroes.common.hero.modifier.IHeroModifier;
import com.fiskmods.heroes.common.hero.modifier.ModifierRegistry;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class HeroKeyBindPacket {
    public enum ActionType {
        ABILITY_SLOT,
        MASK_TOGGLE,
        SPEED_DELTA,
        EQUIP_ITEM
    }

    private final ActionType action;
    private final int value;
    private final boolean pressed;

    public HeroKeyBindPacket(ActionType action, int value, boolean pressed) {
        this.action = action;
        this.value = value;
        this.pressed = pressed;
    }

    public static void encode(HeroKeyBindPacket pkt, FriendlyByteBuf buf) {
        buf.writeEnum(pkt.action);
        buf.writeVarInt(pkt.value);
        buf.writeBoolean(pkt.pressed);
    }

    public static HeroKeyBindPacket decode(FriendlyByteBuf buf) {
        return new HeroKeyBindPacket(buf.readEnum(ActionType.class), buf.readVarInt(), buf.readBoolean());
    }

    public static void handle(HeroKeyBindPacket pkt, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer player = ctx.getSender();
            if (player == null) return;
            Hero hero = HeroHelper.getHero(player);
            if (hero == null) return;

            HeroDataProvider.get(player).ifPresent(data -> {
                HeroEntityProxy proxy = HeroHelper.createProxy(player, data);

                switch (pkt.action) {
                    case MASK_TOGGLE -> {
                        if (pkt.pressed) {
                            boolean open = !data.getBoolean("fiskheroes:mask_open");
                            data.set("fiskheroes:mask_open", open, true);
                        }
                    }
                    case EQUIP_ITEM -> {
                        if (pkt.pressed) {
                            boolean equipped = !data.getBoolean("fiskheroes:weapon_equipped");
                            data.set("fiskheroes:weapon_equipped", equipped, true);
                            for (ModifierEntry entry : HeroHelper.getActiveModifiers(hero, proxy)) {
                                IHeroModifier mod = ModifierRegistry.get(entry.getBaseId());
                                mod.onKeyBind(player, hero, entry, data, "USE_EQUIPMENT", true);
                            }
                        }
                    }
                    case SPEED_DELTA -> {
                        if (pkt.pressed) {
                            int maxLevels = 5;
                            for (AttributeEntry attr : hero.getBaseAttributes()) {
                                if (attr.attribute() == HeroAttribute.BASE_SPEED_LEVELS) {
                                    maxLevels = Math.max(1, (int) Math.round(attr.amount()));
                                }
                            }
                            int current = data.getInt("fiskheroes:speed");
                            int next = Math.max(0, Math.min(maxLevels, current + pkt.value));
                            data.set("fiskheroes:speed", next, true);
                            if (next == 0) {
                                data.set("fiskheroes:speeding", false, true);
                            }
                        }
                    }
                    case ABILITY_SLOT -> {
                        for (KeyBindDef def : hero.getKeyBinds()) {
                            if (def.slot() == pkt.value && hero.isKeyBindEnabled(proxy, def.id())) {
                                // Check JS func_* action first
                                Hero.KeyBindAction jsAction = hero.getKeyBindActions().get(def.id());
                                if (jsAction != null && pkt.pressed) {
                                    jsAction.onPress(proxy, new HeroDataManagerProxy());
                                }
                                // Dispatch to active modifiers
                                for (ModifierEntry entry : HeroHelper.getActiveModifiers(hero, proxy)) {
                                    IHeroModifier mod = ModifierRegistry.get(entry.getBaseId());
                                    mod.onKeyBind(player, hero, entry, data, def.id(), pkt.pressed);
                                }
                            }
                        }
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

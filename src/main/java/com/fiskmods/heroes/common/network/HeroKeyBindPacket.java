package com.fiskmods.heroes.common.network;

import com.fiskmods.heroes.common.hero.modifier.combat.CombatModifiers;
import com.fiskmods.heroes.common.hero.modifier.combat.EquipmentModifier;
import com.fiskmods.heroes.common.data.HeroDataManagerProxy;
import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.data.HeroEntityProxy;
import com.fiskmods.heroes.common.hero.AttributeEntry;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroAttribute;
import com.fiskmods.heroes.common.hero.HeroHelper;
import com.fiskmods.heroes.common.hero.KeyBindDef;
import com.fiskmods.heroes.common.hero.SuitWeapons;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.fiskmods.heroes.common.hero.modifier.IHeroModifier;
import com.fiskmods.heroes.common.hero.modifier.ModifierRegistry;
import com.fiskmods.heroes.common.hero.modifier.combat.CombatHelper;
import com.fiskmods.heroes.common.hero.modifier.combat.TentaclesModifier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.List;
import java.util.function.Supplier;

public class HeroKeyBindPacket {
    public enum ActionType {
        ABILITY_SLOT,
        MASK_TOGGLE,
        SPEED_DELTA,
        /** The weapon key, for a suit holding a single weapon. */
        EQUIP_ITEM,
        /** A place of the weapon menu was clicked: value is its index. */
        EQUIP_SLOT,
        AIM_FIRE,
        SHIELD_BLOCK,
        /** A use click: value 1 if a block is targeted (original {@code RIGHT_CLICK_AIR/BLOCK}). */
        RIGHT_CLICK,
        TENTACLE_LIFT,
        /** Scroll wheel with the belt key held: value is the direction. */
        EQUIPMENT_SCROLL,
        /** Right click with a gadget taken out and an empty hand. */
        USE_GADGET,
        /** Right click with an empty hand while web swinging. */
        WEB_SHOOT,
        /** Scroll wheel while rappelling: value is the direction. */
        WEB_RAPPEL,
        /** The local client attached to (value 1) or let go of (0) a ceiling. */
        CEILING_CRAWL,
        /** Scroll wheel while a tentacle holds something: value is the direction. */
        TENTACLE_SCROLL,
        /** Scroll wheel with the gravity key held: value is the direction. */
        GRAVITY_SCROLL,
        /** Scroll wheel while telekinesis holds something: value is the direction. */
        TELEKINESIS_SCROLL,
        /** Scroll wheel while the size key is held: value is the direction. */
        SIZE_SCROLL,
        /** Scroll wheel with a bow in hand and the quiver key or sneak held: value is the direction. */
        QUIVER_SCROLL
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
            apply(player, pkt);
        });
        ctx.setPacketHandled(true);
    }

    /** Server-side handling of a key press/release; also used by the autotest harness to simulate input. */
    public static void apply(ServerPlayer player, HeroKeyBindPacket pkt) {
        {
            Hero hero = HeroHelper.getHero(player);
            if (hero == null) return;
            if (player.hasEffect(com.fiskmods.heroes.common.bullet.TutridiumPoison.EFFECT.get())) return;

            HeroDataProvider.get(player).ifPresent(data -> {
                HeroEntityProxy proxy = HeroHelper.createProxy(player, data);

                switch (pkt.action) {
                    case MASK_TOGGLE -> {
                        if (pkt.pressed) {
                            boolean allowed = hero.getHasProperty() != null && hero.getHasProperty().test(proxy, "MASK_TOGGLE");
                            // Original KeyPressMaskOpen: not while the suit is open, and only once the mask came to rest
                            float maskTimer = data.getFloat("fiskheroes:mask_open_timer");
                            boolean atRest = data.getBoolean("fiskheroes:mask_open") ? maskTimer >= 1.0f : maskTimer <= 0.0f;
                            if (allowed && atRest && data.getFloat("fiskheroes:suit_open_timer") <= 0.0f) {
                                boolean open = !data.getBoolean("fiskheroes:mask_open");
                                data.set("fiskheroes:mask_open", open, true);
                            }
                        }
                    }
                    case AIM_FIRE -> {
                        if (pkt.pressed && data.getBoolean("fiskheroes:aiming")) {
                            for (ModifierEntry entry : HeroHelper.getActiveModifiers(hero, proxy)) {
                                IHeroModifier mod = ModifierRegistry.get(entry.getBaseId());
                                mod.onKeyBind(player, hero, entry, data, "AIM_FIRE", true);
                            }
                        }
                    }
                    case RIGHT_CLICK -> com.fiskmods.heroes.common.combat.ClickAbilities.use(player, hero, data, proxy, pkt.value == 1);
                    case SHIELD_BLOCK -> {
                        boolean blocking = pkt.pressed && data.getBoolean("fiskheroes:shield");
                        if (data.getBoolean("fiskheroes:shield_blocking") != blocking) {
                            data.set("fiskheroes:shield_blocking", blocking, true);
                        }
                    }
                    case EQUIPMENT_SCROLL -> {
                        for (ModifierEntry entry : HeroHelper.getActiveModifiers(hero, proxy)) {
                            if (ModifierRegistry.get(entry.getBaseId()) instanceof EquipmentModifier equipment
                                    && equipment.cycleEquipment(player, entry, data, pkt.value)) {
                                data.set(EquipmentModifier.KEY_SCROLLED, true, false);
                            }
                        }
                    }
                    case USE_GADGET -> {
                        if (player.getMainHandItem().isEmpty()) {
                            for (ModifierEntry entry : HeroHelper.getActiveModifiers(hero, proxy)) {
                                if (ModifierRegistry.get(entry.getBaseId()) instanceof EquipmentModifier equipment) {
                                    equipment.useSelectedEquipment(player, entry, data);
                                }
                            }
                        }
                    }
                    case EQUIP_ITEM -> {
                        // Original KeyPressEquipWeapon with a single weapon; several are picked from the menu
                        if (pkt.pressed && hero.getWeapons().size() == 1 && !player.isUsingItem()
                                && !data.getBoolean("fiskheroes:aiming") && SuitWeapons.canEquip(player, hero)) {
                            SuitWeapons.swap(player, hero, 0);
                        }
                    }
                    case EQUIP_SLOT -> SuitWeapons.swap(player, hero, pkt.value);
                    case TENTACLE_LIFT -> {
                        ModifierEntry tentacles = TentaclesModifier.entry(player, hero);
                        if (tentacles != null && TentaclesModifier.isDeployed(data)) {
                            data.set(TentaclesModifier.KEY_LIFT, pkt.value != 0, true);
                        }
                    }
                    case GRAVITY_SCROLL -> {
                        for (ModifierEntry entry : HeroHelper.getActiveModifiers(hero, proxy)) {
                            if (ModifierRegistry.get(entry.getBaseId()) == CombatModifiers.GRAVITY_MANIPULATION) {
                                CombatModifiers.GRAVITY_MANIPULATION.scroll(player, entry, data, pkt.value);
                                break;
                            }
                        }
                    }
                    case QUIVER_SCROLL -> {
                        net.minecraft.world.item.ItemStack quiver = com.fiskmods.heroes.common.item.weapons.QuiverItem.findQuiverWithArrows(player);
                        if (quiver != null) {
                            com.fiskmods.heroes.common.item.weapons.QuiverItem.cycleSlot(quiver, -pkt.value);
                            com.fiskmods.heroes.common.hero.modifier.combat.CombatHelper.playSound(player,
                                    "fiskheroes:quiver_cycle", 0.7f, 1.0f);
                        }
                    }
                    case SIZE_SCROLL -> {
                        for (ModifierEntry entry : HeroHelper.getActiveModifiers(hero, proxy)) {
                            if (ModifierRegistry.get(entry.getBaseId())
                                    instanceof com.fiskmods.heroes.common.hero.modifier.movement.SizeManipulationModifier size) {
                                size.scroll(player, hero, entry, data, pkt.value);
                                break;
                            }
                        }
                    }
                    case TELEKINESIS_SCROLL -> {
                        for (ModifierEntry entry : HeroHelper.getActiveModifiers(hero, proxy)) {
                            if (ModifierRegistry.get(entry.getBaseId())
                                    instanceof com.fiskmods.heroes.common.hero.modifier.combat.TelekinesisModifier tk) {
                                tk.scroll(data, entry, pkt.value);
                                break;
                            }
                        }
                    }
                    case TENTACLE_SCROLL -> {
                        ModifierEntry tentacles = TentaclesModifier.entry(player, hero);
                        if (tentacles != null) {
                            TentaclesModifier.scroll(data, tentacles, pkt.value);
                        }
                    }
                    case SPEED_DELTA -> {
                        if (pkt.pressed) {
                            int maxLevels = com.fiskmods.heroes.common.speed.SpeedBars.max(player);
                            int current = data.getInt("fiskheroes:speed");
                            int next = Math.max(1, Math.min(maxLevels, current + pkt.value));
                            data.set("fiskheroes:speed", next, true);
                            data.set("fiskheroes:speed_toggle_off", false, false);
                        }
                    }
                    case WEB_SHOOT -> {
                        if (pkt.pressed) {
                            com.fiskmods.heroes.common.web.WebSwing.shoot(player, hero, data);
                        }
                    }
                    case WEB_RAPPEL -> {
                        com.fiskmods.heroes.common.web.WebRopeEntity rope = com.fiskmods.heroes.common.web.WebSwing.ropeOf(player, data);
                        if (rope != null && rope.getOwner() == player && data.getFloat("fiskheroes:web_rappel_timer") >= 1.0f) {
                            rope.rappel(Integer.signum(pkt.value));
                        }
                    }
                    case CEILING_CRAWL -> {
                        boolean attach = pkt.value != 0;
                        if (!attach || com.fiskmods.heroes.common.web.WebSwing.findModifier(player, "wall_crawling") != null
                                && !data.getBoolean("fiskheroes:wall_crawling_disabled")) {
                            com.fiskmods.heroes.common.flight.CeilingCrawl.set(data, attach);
                        }
                    }
                    case ABILITY_SLOT -> {
                        // Snapshot active modifiers before processing slot keybinds so dual-keybind slots (e.g. MK85 BLADE + SHIELD) both dispatch cleanly
                        List<ModifierEntry> activeModifiers = HeroHelper.getActiveModifiers(hero, proxy);
                        boolean anyAimDef = false;
                        KeyBindDef deferredAim = null;

                        for (KeyBindDef def : hero.getKeyBinds()) {
                            if (def.slot() != pkt.value) continue;
                            boolean enabled = hero.isKeyBindEnabled(proxy, def.id());
                            // Always deliver key release so hold abilities (AIM, SHIELD, CHARGED_BEAM, ENERGY_PROJECTION, SPELL_MENU) cannot get stuck
                            if (!enabled && pkt.pressed) continue;

                            if ("AIM".equals(def.id())) {
                                anyAimDef = true;
                                if (pkt.pressed) {
                                    boolean canAim = true;
                                    if (hero.getSuppliedFunctions().containsKey("canAim")) {
                                        canAim = !Boolean.FALSE.equals(hero.getSuppliedFunctions().get("canAim").invoke(proxy));
                                    }
                                    if (!canAim) {
                                        deferredAim = def;
                                        continue;
                                    }
                                    data.set("fiskheroes:aiming", true, true);
                                }
                            }

                            if ("MINIATURIZE_SUIT".equals(def.id()) && pkt.pressed) {
                                com.fiskmods.heroes.common.item.MiniSuitItem.shrink(player);
                            }

                            Hero.KeyBindAction jsAction = hero.getKeyBindActions().get(def.id());
                            if (jsAction != null && pkt.pressed) {
                                jsAction.onPress(proxy, new HeroDataManagerProxy());
                            }

                            for (ModifierEntry entry : activeModifiers) {
                                IHeroModifier mod = ModifierRegistry.get(entry.getBaseId());
                                mod.onKeyBind(player, hero, entry, data, def.id(), pkt.pressed);
                            }
                        }

                        // Another bind of the same key may be what allows aiming (the original checked canAim while held)
                        if (deferredAim != null && hero.getSuppliedFunctions().containsKey("canAim")
                                && !Boolean.FALSE.equals(hero.getSuppliedFunctions().get("canAim").invoke(proxy))) {
                            data.set("fiskheroes:aiming", true, true);
                        }

                        if (!pkt.pressed && anyAimDef && data.getBoolean("fiskheroes:aiming")) {
                            data.set("fiskheroes:aiming", false, true);
                        }
                    }
                }

                if (data.isDirty()) {
                    ModNetwork.sendToTrackingAndSelf(player, new SyncHeroDataPacket(player.getId(), data.popDirtyTag()));
                }
            });
        }
    }
}

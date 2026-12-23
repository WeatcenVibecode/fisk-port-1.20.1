package com.fiskmods.heroes.common.hero.modifier.combat;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.DamageProfile;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.google.gson.JsonObject;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * {@code fiskheroes:equipment} — Utility belt gadget selection, per-gadget uses/cooldowns,
 * and gadget deployment (batarangs, throwing stars, grenades, freeze grenades, smoke pellets).
 */
public class EquipmentModifier extends AbstractCombatModifier {
    public static final String KEY_TYPE = "fiskheroes:utility_belt_type";
    public static final String KEY_PREV_TYPE = "fiskheroes:prev_utility_belt_type";
    public static final String KEY_SCROLLED = "fiskheroes:utility_belt_scrolled";

    /** Original {@code EquipmentType}: its icon index in {@code gui/icons.png}, default uses and recharge ticks. */
    public enum Gadget {
        BATARANG(3, 40), FREEZE_GRENADE(1, 400), SMOKE_PELLET(2, 400), THROWING_STAR(2, 60), GRENADE(1, 400),
        STICKY_WEB(6, 100), IMPACT_WEB(6, 100), RAPID_WEBS(6, 100), RICOCHET_WEB(6, 100);

        public final int uses;
        public final int cooldown;

        Gadget(int uses, int cooldown) {
            this.uses = uses;
            this.cooldown = cooldown;
        }

        /** 0 is the bare fists. */
        public int icon() {
            return ordinal() + 1;
        }

        @Nullable
        public static Gadget of(String equipId) {
            String path = equipId.substring(equipId.indexOf(':') + 1);
            for (Gadget gadget : values()) {
                if (gadget.name().equalsIgnoreCase(path)) {
                    return gadget;
                }
            }
            return null;
        }
    }

    public static int maxUses(String equipId, @Nullable JsonObject config) {
        Gadget gadget = Gadget.of(equipId);
        return Math.max(1, CombatHelper.getInt(config, "uses", gadget == null ? 1 : gadget.uses));
    }

    public static int maxCooldown(String equipId, @Nullable JsonObject config) {
        Gadget gadget = Gadget.of(equipId);
        return Math.max(1, CombatHelper.getInt(config, "cooldown", gadget == null ? 100 : gadget.cooldown));
    }

    public EquipmentModifier() {
        super("equipment");
    }

    @Override
    public void tick(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data) {
        List<String> keys = getEquipmentKeys(entry.getConfig());
        if (keys.isEmpty()) return;

        JsonObject equipMap = CombatHelper.getObject(entry.getConfig(), "equipment");
        if (entity != null && !entity.level().isClientSide()) {
            volley(entity, data, equipMap);
        }
        for (String equipId : keys) {
            JsonObject gadgetCfg = CombatHelper.getObject(equipMap, equipId);
            int maxUses = maxUses(equipId, gadgetCfg);
            int rechargeTicks = maxCooldown(equipId, gadgetCfg);

            String usesKey = usesKey(equipId);
            String cdKey = gadgetCooldownKey(equipId);
            if (data.getRaw(usesKey) == null) {
                data.set(usesKey, maxUses, false);
            }
            int currentUses = data.getInt(usesKey);
            if (currentUses < maxUses) {
                int cd = data.getInt(cdKey);
                if (cd > 1) {
                    data.set(cdKey, cd - 1, false);
                } else {
                    data.set(usesKey, currentUses + 1, false);
                    data.set(cdKey, currentUses + 1 < maxUses ? rechargeTicks : 0, false);
                }
            }
        }
    }

    public List<String> getEquipmentKeys(JsonObject config) {
        JsonObject equipMap = CombatHelper.getObject(config, "equipment");
        if (equipMap == null) return List.of();
        return new ArrayList<>(equipMap.keySet());
    }

    @Nullable
    public String getSelectedEquipment(ModifierEntry entry, IHeroData data) {
        List<String> keys = getEquipmentKeys(entry.getConfig());
        if (keys.isEmpty() || data.getInt(KEY_TYPE) < 0) return null; // -1: the belt is closed (bare fists)
        int idx = Math.floorMod(data.getInt(KEY_TYPE), keys.size());
        return keys.get(idx);
    }

    /** Original {@code KeyReleaseEquipment}: close the belt, or take out the gadget used last. */
    public boolean toggleBelt(LivingEntity entity, ModifierEntry entry, IHeroData data) {
        if (getEquipmentKeys(entry.getConfig()).isEmpty()) return false;
        int current = data.getInt(KEY_TYPE);
        if (current < 0) {
            data.set(KEY_TYPE, Math.max(0, data.getInt(KEY_PREV_TYPE)), true);
        } else {
            data.set(KEY_PREV_TYPE, current, false);
            data.set(KEY_TYPE, -1, true);
        }
        CombatHelper.playConfiguredSound(entity, entry.getConfig(), "SWITCH", 0.8f, 1.0f);
        return true;
    }

    public boolean cycleEquipment(LivingEntity entity, ModifierEntry entry, IHeroData data) {
        return cycleEquipment(entity, entry, data, 1);
    }

    /** Scroll wheel while the belt key is held (original {@code ModifierEquipment.onScrollWheel}). */
    public boolean cycleEquipment(LivingEntity entity, ModifierEntry entry, IHeroData data, int direction) {
        List<String> keys = getEquipmentKeys(entry.getConfig());
        if (keys.isEmpty()) return false;
        int current = Math.floorMod(data.getInt(KEY_TYPE), keys.size());
        int next = Math.floorMod(current + Integer.signum(direction), keys.size());
        data.set(KEY_PREV_TYPE, current, false);
        data.set(KEY_TYPE, next, true);
        CombatHelper.playConfiguredSound(entity, entry.getConfig(), "SWITCH", 0.8f, 1.0f);
        return true;
    }

    public boolean useSelectedEquipment(LivingEntity user, ModifierEntry entry, IHeroData data) {
        String selected = getSelectedEquipment(entry, data);
        if (selected == null) return false;

        JsonObject equipMap = CombatHelper.getObject(entry.getConfig(), "equipment");
        JsonObject gadgetCfg = CombatHelper.getObject(equipMap, selected);
        if (gadgetCfg == null) return false;

        int maxUses = maxUses(selected, gadgetCfg);
        int cooldown = maxCooldown(selected, gadgetCfg);
        String usesKey = usesKey(selected);
        int uses = data.getRaw(usesKey) != null ? data.getInt(usesKey) : maxUses;
        if (uses <= 0) {
            return false;
        }

        data.set(usesKey, uses - 1, false);
        if (data.getInt(gadgetCooldownKey(selected)) <= 0) {
            data.set(gadgetCooldownKey(selected), cooldown, false);
        }

        CombatHelper.playConfiguredSound(user, gadgetCfg, "USE", 0.9f, 1.0f);
        int wrist = 0;
        if (selected.contains("web") && user.level() != null) {
            var animation = com.fiskmods.heroes.common.data.AnimationVars.onWebShot(data);
            com.fiskmods.heroes.common.network.PlayAnimationPacket.send(user, animation, 4);
            wrist = animation == com.fiskmods.heroes.common.animation.PlayerAnimation.WEB_SHOOT_LEFT ? 1 : 0;
        }

        Vec3 origin = user.getEyePosition();
        Vec3 dir = user.getLookAngle().normalize();
        DamageProfile profile = CombatHelper.getDamageProfile(gadgetCfg, selected);
        ResourceLocation gadgetRl = ResourceLocation.tryParse(selected);

        if (gadgetRl != null && shootWeb(user, data, gadgetRl.getPath(), gadgetCfg, profile, wrist)) {
            return true;
        }

        com.fiskmods.heroes.common.projectile.GadgetType thrown = gadgetRl == null ? null
                : com.fiskmods.heroes.common.projectile.GadgetType.byId(gadgetRl.getPath());
        if (thrown != null) {
            if (!user.level().isClientSide()) {
                com.fiskmods.heroes.common.projectile.GadgetEntity.throwFrom(user, thrown, profile, gadgetCfg);
            }
            return true;
        }

        CombatEntityHooks.ProjectileLauncher hook = CombatEntityHooks.getProjectileLauncher();
        if (hook != null && gadgetRl != null && hook.launch(user, gadgetRl, profile, gadgetCfg, origin, dir)) {
            return true;
        }

        executeGadgetFallback(user, selected, gadgetCfg, profile, origin, dir);
        return true;
    }

    private static final String RAPID_LEFT = "fiskheroes:rapid_webs";

    /** The four web gadgets of the original; a volley of rapid webs follows over the next ticks. */
    private static boolean shootWeb(LivingEntity user, IHeroData data, String gadget, JsonObject cfg,
                                    @Nullable DamageProfile profile, int wrist) {
        var kind = switch (gadget) {
            case "impact_web" -> com.fiskmods.heroes.common.projectile.WebShotEntity.Kind.IMPACT;
            case "sticky_web" -> com.fiskmods.heroes.common.projectile.WebShotEntity.Kind.STICKY;
            case "ricochet_web" -> com.fiskmods.heroes.common.projectile.WebShotEntity.Kind.RICOCHET;
            case "rapid_webs" -> com.fiskmods.heroes.common.projectile.WebShotEntity.Kind.RAPID;
            default -> null;
        };
        if (kind == null) {
            return false;
        }
        if (user.level().isClientSide()) {
            return true;
        }
        if (kind == com.fiskmods.heroes.common.projectile.WebShotEntity.Kind.RAPID) {
            data.set(RAPID_LEFT, CombatHelper.getInt(cfg, "quantity", 5), false);
        } else {
            com.fiskmods.heroes.common.projectile.WebShotEntity.shoot(user, kind, profile, wrist,
                    CombatHelper.getInt(cfg, "dissolveTime", 120));
        }
        return true;
    }

    /** Original {@code SHPlayerData.rapidWebs}: one web every other tick until the volley is spent. */
    private static void volley(LivingEntity user, IHeroData data, JsonObject equipMap) {
        if (data.getRaw(RAPID_LEFT) == null || data.getInt(RAPID_LEFT) <= 0 || user.tickCount % 2 != 0) {
            return;
        }
        JsonObject cfg = CombatHelper.getObject(equipMap, "fiskheroes:rapid_webs");
        if (cfg == null) {
            data.set(RAPID_LEFT, 0, false);
            return;
        }
        data.set(RAPID_LEFT, data.getInt(RAPID_LEFT) - 1, false);
        CombatHelper.playConfiguredSound(user, cfg, "SHOOT", 0.9f, 1.0f);
        com.fiskmods.heroes.common.projectile.WebShotEntity.shoot(user,
                com.fiskmods.heroes.common.projectile.WebShotEntity.Kind.RAPID,
                CombatHelper.getDamageProfile(cfg, "rapid_webs"), 0, 120);
    }

    private static void executeGadgetFallback(LivingEntity user, String selected, JsonObject gadgetCfg,
                                              @Nullable DamageProfile profile, Vec3 origin, Vec3 dir) {
        CombatHelper.RaycastTarget hit = CombatHelper.raycast(user, 28.0, 0.25);
        if (hit.entity() != null) {
            CombatHelper.applyDamageProfile(user, hit.entity(), profile, 8.0f, 1.0f, dir, 0.2f);
        }
    }

    @Override
    public void onKeyBind(ServerPlayer player, Hero hero, ModifierEntry entry, IHeroData data, String keyBindId, boolean pressed) {
        if (matchesKeyBind(entry, keyBindId, "UTILITY_BELT")) {
            if (pressed) {
                data.set(KEY_SCROLLED, false, false);
            } else if (!data.getBoolean(KEY_SCROLLED)) {
                toggleBelt(player, entry, data);
            }
        }
    }

    public static String usesKey(String equipId) {
        return "fiskheroes:equip_uses/" + equipId;
    }

    public static String gadgetCooldownKey(String equipId) {
        return "fiskheroes:equip_cd/" + equipId;
    }
}

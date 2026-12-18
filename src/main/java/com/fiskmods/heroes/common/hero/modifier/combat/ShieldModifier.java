package com.fiskmods.heroes.common.hero.modifier.combat;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.google.gson.JsonObject;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/**
 * {@code fiskheroes:shield} — Directional/omnidirectional energy or nanite shield with health pool,
 * regeneration, recovery delay, disarm cooldown, knockback deflection, and toggle/hold modes.
 */
public class ShieldModifier extends AbstractCombatModifier {
    public static final String KEY_SHIELD = "fiskheroes:shield";
    public static final String KEY_SHIELD_TIMER = "fiskheroes:shield_timer";
    public static final String KEY_BLOCKING = "fiskheroes:shield_blocking";
    public static final String KEY_BLOCKING_TIMER = "fiskheroes:shield_blocking_timer";
    public static final String KEY_HEALTH = "fiskheroes:shield_health";
    public static final String KEY_COOLDOWN = "fiskheroes:shield_cooldown";
    public static final String KEY_RECOVERY = "fiskheroes:shield_recovery_delay";

    public ShieldModifier() {
        super("shield");
    }

    @Override
    public void tick(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data) {
        JsonObject cfg = entry.getConfig();
        JsonObject shieldCfg = CombatHelper.getObject(cfg, "shield");
        float maxHealth = CombatHelper.getFloat(shieldCfg, "health", 100.0f);
        float regenPerSec = CombatHelper.getFloat(shieldCfg, "regeneration", 15.0f);

        int cd = data.getInt(KEY_COOLDOWN);
        if (cd > 0) {
            data.set(KEY_COOLDOWN, cd - 1, false);
            if (cd - 1 == 0 && data.getFloat(KEY_HEALTH) <= 0.0f) {
                data.set(KEY_HEALTH, maxHealth * 0.5f, false);
            }
        } else if (data.getRaw(KEY_HEALTH) == null) {
            data.set(KEY_HEALTH, maxHealth, false);
        }

        int recovery = data.getInt(KEY_RECOVERY);
        if (recovery > 0) {
            data.set(KEY_RECOVERY, recovery - 1, false);
        } else if (cd == 0) {
            float hp = data.getFloat(KEY_HEALTH);
            if (hp < maxHealth) {
                float next = Math.min(maxHealth, hp + (regenPerSec / 20.0f));
                data.set(KEY_HEALTH, next, false);
            }
        }

        boolean deployed = data.getBoolean(KEY_SHIELD) && cd == 0;
        boolean blocking = deployed && (data.getBoolean(KEY_BLOCKING) || !CombatHelper.getBoolean(cfg, "isToggle", true));
        data.incrementData(KEY_SHIELD_TIMER, 4, 4, deployed);
        data.incrementData(KEY_BLOCKING_TIMER, 3, 3, blocking);
    }

    @Override
    public float modifyIncomingDamage(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data,
                                      DamageSource source, float amount) {
        if (amount <= 0.0f || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || source.is(DamageTypeTags.BYPASSES_SHIELD)) {
            return amount;
        }
        Vec3 srcPos = source.getSourcePosition();
        if (srcPos == null && source.getEntity() != null) {
            srcPos = source.getEntity().position();
        }
        LivingEntity attacker = source.getEntity() instanceof LivingEntity le ? le : null;
        return absorbAttack(entity, entry, data, srcPos, attacker, amount);
    }

    public float absorbAttack(LivingEntity defender, ModifierEntry entry, IHeroData data,
                              @Nullable Vec3 sourcePos, @Nullable LivingEntity attacker, float amount) {
        if (amount <= 0.0f || data.getInt(KEY_COOLDOWN) > 0) {
            return amount;
        }
        boolean active = data.getBoolean(KEY_SHIELD) || data.getBoolean(KEY_BLOCKING);
        if (!active) {
            return amount;
        }

        JsonObject cfg = entry.getConfig();
        JsonObject cov = CombatHelper.getObject(cfg, "coverage");
        float yawRadius = CombatHelper.getFloat(cov, "yawRadius", 50.0f);
        float pitchRadius = CombatHelper.getFloat(cov, "pitchRadius", 50.0f);
        float yawOffset = CombatHelper.getFloat(cov, "yawOffset", 0.0f);
        float pitchOffset = CombatHelper.getFloat(cov, "pitchOffset", 0.0f);

        if (sourcePos != null && !CombatHelper.isWithinShieldCoverage(defender, sourcePos, yawOffset, pitchOffset, yawRadius, pitchRadius)) {
            return amount;
        }

        JsonObject shieldCfg = CombatHelper.getObject(cfg, "shield");
        float maxHealth = CombatHelper.getFloat(shieldCfg, "health", 100.0f);
        int recoveryDelay = Math.max(0, CombatHelper.getInt(shieldCfg, "recoveryDelay", 60));
        int disarmCooldown = Math.max(1, CombatHelper.getInt(shieldCfg, "cooldown", 100));
        float knockback = CombatHelper.getFloat(cfg, "knockback", 0.2f);

        float hp = data.getRaw(KEY_HEALTH) != null ? data.getFloat(KEY_HEALTH) : maxHealth;
        data.set(KEY_RECOVERY, recoveryDelay, false);

        if (hp > amount) {
            data.set(KEY_HEALTH, hp - amount, false);
            CombatHelper.playConfiguredSound(defender, cfg, "DEFLECT", 0.9f, 1.0f);
            applyDeflectKnockback(defender, attacker, knockback);
            return 0.0f;
        }

        float overflow = Math.max(0.0f, amount - hp);
        data.set(KEY_HEALTH, 0.0f, false);
        data.set(KEY_COOLDOWN, disarmCooldown, false);
        data.set(KEY_SHIELD, false, true);
        data.set(KEY_BLOCKING, false, true);
        CombatHelper.playConfiguredSound(defender, cfg, "DISARM", 1.0f, 1.0f);
        return overflow;
    }

    private static void applyDeflectKnockback(LivingEntity defender, @Nullable Entity attacker, float knockback) {
        if (attacker == null || knockback <= 0.0f) return;
        Vec3 away = attacker.position().subtract(defender.position());
        if (away.lengthSqr() > 1e-6) {
            Vec3 n = away.normalize();
            attacker.push(n.x * knockback, 0.15, n.z * knockback);
            attacker.hurtMarked = true;
        }
    }

    @Override
    public void onKeyBind(ServerPlayer player, Hero hero, ModifierEntry entry, IHeroData data, String keyBindId, boolean pressed) {
        if (!matchesKeyBind(entry, keyBindId, "SHIELD")) return;
        if (data.getInt(KEY_COOLDOWN) > 0) return;

        JsonObject cfg = entry.getConfig();
        boolean isToggle = CombatHelper.getBoolean(cfg, "isToggle", true);
        if (isToggle) {
            if (!pressed) return;
            boolean next = !data.getBoolean(KEY_SHIELD);
            data.set(KEY_SHIELD, next, true);
            data.set(KEY_BLOCKING, next, true);
            CombatHelper.playConfiguredSound(player, cfg, next ? "ENABLE" : "DISABLE", 0.9f, 1.0f);
        } else {
            boolean prev = data.getBoolean(KEY_SHIELD);
            data.set(KEY_SHIELD, pressed, true);
            data.set(KEY_BLOCKING, pressed, true);
            if (pressed && !prev) {
                CombatHelper.playConfiguredSound(player, cfg, "BLOCK_START", 0.9f, 1.0f);
                CombatHelper.playConfiguredSound(player, cfg, "ENABLE", 0.9f, 1.0f);
            } else if (!pressed && prev) {
                CombatHelper.playConfiguredSound(player, cfg, "BLOCK_STOP", 0.9f, 1.0f);
                CombatHelper.playConfiguredSound(player, cfg, "DISABLE", 0.9f, 1.0f);
            }
        }
    }
}

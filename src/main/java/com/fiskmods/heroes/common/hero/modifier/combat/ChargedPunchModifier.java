package com.fiskmods.heroes.common.hero.modifier.combat;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * {@code fiskheroes:charged_punch} — Toggles punch mode and builds charge over {@code chargeTime} ticks
 * until {@code fiskheroes:punch_charged} becomes true for empowered melee strikes.
 */
public class ChargedPunchModifier extends AbstractCombatModifier {
    public static final String KEY_PUNCH_MODE = "fiskheroes:punchmode";
    public static final String KEY_PUNCH_CHARGE = "fiskheroes:punch_charge";
    public static final String KEY_PUNCH_CHARGED = "fiskheroes:punch_charged";

    public ChargedPunchModifier() {
        super("charged_punch");
    }

    @Override
    public void tick(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data) {
        boolean mode = data.getBoolean(KEY_PUNCH_MODE);
        int chargeTime = Math.max(1, CombatHelper.getInt(entry.getConfig(), "chargeTime", 3));
        // Original: the fist charges while its wearer sneaks, and stays charged until it lands
        boolean sneaking = entity == null || entity.isShiftKeyDown();
        boolean full = data.getBoolean(KEY_PUNCH_CHARGED);
        data.incrementData(KEY_PUNCH_CHARGE, chargeTime, 2, mode && (sneaking || full));
        boolean charged = mode && (full || sneaking && data.getFloat(KEY_PUNCH_CHARGE) >= 1.0f);
        if (data.getBoolean(KEY_PUNCH_CHARGED) != charged) {
            data.set(KEY_PUNCH_CHARGED, charged, true);
        }
    }

    @Override
    public float modifyOutgoingDamage(LivingEntity attacker, LivingEntity target, Hero hero, ModifierEntry entry,
            IHeroData data, net.minecraft.world.damagesource.DamageSource source, float amount) {
        // The extra damage itself comes from the suit's attribute profile; the punch only spends the charge
        if (attacker != null && !attacker.level().isClientSide() && data.getBoolean(KEY_PUNCH_CHARGED)) {
            data.set(KEY_PUNCH_CHARGE, 0.0f, true);
            data.set(KEY_PUNCH_CHARGED, false, true);
            CombatHelper.playConfiguredSound(attacker, entry.getConfig(), "PUNCH", 1.0f, 1.0f);
        }
        return amount;
    }

    /**
     * Consumes the charged punch state when landing a melee hit, returning extra knockback applied.
     */
    public float consumeChargedStrike(LivingEntity attacker, LivingEntity target, IHeroData data) {
        if (!data.getBoolean(KEY_PUNCH_CHARGED)) {
            return 0.0f;
        }
        data.set(KEY_PUNCH_CHARGE, 0.0f, false);
        data.set(KEY_PUNCH_CHARGED, false, true);
        if (attacker != null && target != null) {
            Vec3 dir = target.position().subtract(attacker.position());
            if (dir.lengthSqr() > 1e-6) {
                Vec3 n = dir.normalize();
                target.push(n.x * 1.1, 0.35, n.z * 1.1);
                target.hurtMarked = true;
            }
        }
        return 2.5f;
    }

    @Override
    public void onKeyBind(ServerPlayer player, Hero hero, ModifierEntry entry, IHeroData data, String keyBindId, boolean pressed) {
        if (pressed && matchesKeyBind(entry, keyBindId, "CHARGED_PUNCH")) {
            boolean next = !data.getBoolean(KEY_PUNCH_MODE);
            data.set(KEY_PUNCH_MODE, next, true);
            if (!next) {
                data.set(KEY_PUNCH_CHARGED, false, true);
            }
        }
    }
}

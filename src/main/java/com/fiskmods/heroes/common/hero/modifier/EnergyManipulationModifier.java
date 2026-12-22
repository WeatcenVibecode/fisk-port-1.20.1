package com.fiskmods.heroes.common.hero.modifier;

import com.fiskmods.heroes.common.data.HeroEntityProxy;
import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.DamageProfile;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroHelper;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.fiskmods.heroes.common.hero.modifier.combat.CombatHelper;
import com.google.gson.JsonObject;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/**
 * {@code fiskheroes:energy_manipulation} — Charges energy while {@code CHARGE_ENERGY} is held
 * and discharges via melee bonus damage or a ranged raycast blast on release.
 */
public class EnergyManipulationModifier implements IHeroModifier {
    public static final String KEY_CHARGING = "fiskheroes:energy_charging";
    public static final String KEY_CHARGE = "fiskheroes:energy_charge";

    private static final ResourceLocation ID = new ResourceLocation("fiskheroes", "energy_manipulation");

    @Override
    public ResourceLocation getId() {
        return ID;
    }

    @Override
    public void tick(@Nullable LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data) {
        if (data == null) {
            return;
        }
        JsonObject cfg = entry != null ? entry.getConfig() : null;
        int chargeTime = Math.max(1, CombatHelper.getInt(cfg, "chargeTime", 15));
        boolean charging = data.getBoolean(KEY_CHARGING);
        data.incrementData(KEY_CHARGE, chargeTime, chargeTime * 4, charging);
    }

    @Override
    public void onKeyBind(ServerPlayer player, Hero hero, ModifierEntry entry, IHeroData data, String keyBindId, boolean pressed) {
        if (data == null || !"CHARGE_ENERGY".equals(keyBindId)) {
            return;
        }
        JsonObject cfg = entry != null ? entry.getConfig() : null;
        if (pressed) {
            data.set(KEY_CHARGING, true, true);
            if (player != null) {
            }
            return;
        }

        data.set(KEY_CHARGING, false, true);
    }

    /** Original {@code InteractionEnergyDischarge}: a use click with a full charge lets it go. */
    public void discharge(ServerPlayer player, Hero hero, ModifierEntry entry, IHeroData data) {
        JsonObject cfg = entry != null ? entry.getConfig() : null;
        float charge = data.getFloat(KEY_CHARGE);
        if (player == null || charge < 0.99f || !canDischarge(player, hero, data)) {
            return;
        }

        double range = CombatHelper.getDouble(cfg, "range", 48.0);
        DamageProfile profile = CombatHelper.getDamageProfile(cfg, "energy_manipulation");
        CombatHelper.RaycastTarget hit = CombatHelper.raycast(player, range, 0.5);
        Vec3 eye = player.getEyePosition();
        CombatHelper.spawnParticleLine(player.level(), ParticleTypes.ELECTRIC_SPARK, eye, hit.hitPos(),
                Math.max(8, (int) (eye.distanceTo(hit.hitPos()) * 2.0)));
        com.fiskmods.heroes.common.combat.BlastEffect.cast(player, data, "fiskheroes:energy_manipulation", hit.hitPos());

        if (hit.hitEntity()) {
            CombatHelper.applyDamageProfile(player, hit.entity(), profile, 12.0f, charge,
                    hit.hitPos().subtract(eye), 0.5f);
        }
        CombatHelper.playConfiguredSound(player, cfg, "SHOOT", 1.0f, 1.0f);
        player.level().playSound(null, hit.hitPos().x, hit.hitPos().y, hit.hitPos().z,
                SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 0.8f, 1.2f);
        data.set(KEY_CHARGE, 0.0f, true);
    }

    @Override
    public float modifyOutgoingDamage(
            @Nullable LivingEntity attacker,
            @Nullable LivingEntity target,
            Hero hero,
            ModifierEntry entry,
            IHeroData data,
            @Nullable DamageSource source,
            float amount
    ) {
        if (data == null) {
            return amount;
        }
        if (attacker != null && attacker.level().isClientSide()) {
            return amount;
        }
        if (source != null && attacker != null) {
            if (source.getDirectEntity() != attacker || source.is(DamageTypeTags.IS_PROJECTILE)) {
                return amount;
            }
        }

        float charge = data.getFloat(KEY_CHARGE);
        if (charge <= 0.0f) {
            return amount;
        }

        JsonObject cfg = entry != null ? entry.getConfig() : null;
        float maxBonus = 4.0f; // original Rule.DMG_ENERGYCHARGEBONUS

        data.set(KEY_CHARGE, 0.0f, true);
        data.set(KEY_CHARGING, false, true);

        if (attacker != null && target != null && attacker.level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.ELECTRIC_SPARK,
                    target.getX(), target.getY() + target.getBbHeight() * 0.5, target.getZ(),
                    16, 0.35, 0.35, 0.35, 0.1);
            CombatHelper.playConfiguredSound(attacker, cfg, "DISCHARGE", 0.9f, 1.1f);
        }

        return amount + maxBonus * charge;
    }

    private static boolean canDischarge(@Nullable LivingEntity entity, @Nullable Hero hero, IHeroData data) {
        if (entity == null || hero == null) {
            return true;
        }
        Hero.SuppliedFunction fn = hero.getSuppliedFunctions().get("canDischargeEnergy");
        if (fn == null) {
            return true;
        }
        HeroEntityProxy proxy = HeroHelper.createProxy(entity, data);
        return !Boolean.FALSE.equals(fn.invoke(proxy));
    }
}

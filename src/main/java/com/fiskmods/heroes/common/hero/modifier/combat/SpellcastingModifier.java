package com.fiskmods.heroes.common.hero.modifier.combat;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.DamageProfile;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Map;

/**
 * {@code fiskheroes:spellcasting} — Sequence-based spell casting supporting Eldritch Magic
 * ({@code whip}, {@code atmospheric}, {@code earth_swallowing}, {@code duplication}) and
 * Mysterio Drone Illusions ({@code drones}, {@code duplication}, {@code blindness}).
 */
public class SpellcastingModifier extends AbstractCombatModifier {
    public static final String KEY_MENU = "fiskheroes:spell_menu";
    public static final String KEY_SEQUENCE = "fiskheroes:spell_sequence";
    public static final String KEY_LAST_SPELL = "fiskheroes:last_spell";
    public static final String KEY_WHIP_TICKS = "fiskheroes:spell_whip_ticks";
    public static final String KEY_DUPLICATION_COUNT = "fiskheroes:duplication_count";

    public SpellcastingModifier() {
        super("spellcasting");
    }

    @Override
    public void tick(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data) {
        JsonObject spells = CombatHelper.getObject(entry.getConfig(), "spells");
        if (spells != null) {
            for (String spellId : spells.keySet()) {
                String cdKey = spellCooldownKey(spellId);
                int cd = data.getInt(cdKey);
                if (cd > 0) {
                    data.set(cdKey, cd - 1, false);
                }
            }
        }

        int whipTicks = data.getInt(KEY_WHIP_TICKS);
        if (whipTicks > 0) {
            data.set(KEY_WHIP_TICKS, whipTicks - 1, false);
            if (!entity.level().isClientSide() && whipTicks % 10 == 0 && spells != null) {
                JsonObject whipCfg = CombatHelper.getObject(spells, "fiskheroes:whip");
                JsonObject burnCfg = CombatHelper.getObject(whipCfg, "whipBurn");
                DamageProfile burnProfile = CombatHelper.getDamageProfile(burnCfg, "whip_burn");
                CombatHelper.RaycastTarget hit = CombatHelper.raycast(entity, 8.0, 0.4);
                if (hit.entity() != null) {
                    CombatHelper.applyDamageProfile(entity, hit.entity(), burnProfile, 0.5f, 1.0f,
                            entity.getLookAngle(), 0.0f);
                }
            }
        }
    }

    @Nullable
    public String findMatchingSpell(JsonObject config, String sequence) {
        if (sequence == null || sequence.isEmpty()) return null;
        JsonObject spells = CombatHelper.getObject(config, "spells");
        if (spells == null) return null;

        String normalized = sequence.trim().toLowerCase();
        for (Map.Entry<String, JsonElement> e : spells.entrySet()) {
            if (!e.getValue().isJsonObject()) continue;
            String expected = CombatHelper.getString(e.getValue().getAsJsonObject(), "sequence", "");
            if (!expected.isEmpty() && expected.equalsIgnoreCase(normalized)) {
                return e.getKey();
            }
        }
        return null;
    }

    public boolean submitSpellSequence(LivingEntity caster, ModifierEntry entry, IHeroData data, String sequence) {
        String spellId = findMatchingSpell(entry.getConfig(), sequence);
        data.set(KEY_SEQUENCE, "", false);
        if (spellId == null) {
            CombatHelper.playConfiguredSound(caster, entry.getConfig(), "CAST_FAIL", 0.8f, 1.0f);
            return false;
        }
        return castSpell(caster, entry, data, spellId);
    }

    public boolean castSpell(LivingEntity caster, ModifierEntry entry, IHeroData data, String spellId) {
        JsonObject cfg = entry.getConfig();
        JsonObject spells = CombatHelper.getObject(cfg, "spells");
        JsonObject spellCfg = CombatHelper.getObject(spells, spellId);
        if (spellCfg == null) {
            CombatHelper.playConfiguredSound(caster, cfg, "CAST_FAIL", 0.8f, 1.0f);
            return false;
        }

        String cdKey = spellCooldownKey(spellId);
        if (data.getInt(cdKey) > 0) {
            CombatHelper.playConfiguredSound(caster, cfg, "CAST_FAIL", 0.8f, 1.0f);
            return false;
        }

        // A targeted spell with nobody to take it does not go off (original canTrigger)
        List<LivingEntity> targets = targets(caster, spellId, spellCfg);
        if (targets != null && targets.isEmpty()) {
            CombatHelper.playConfiguredSound(caster, cfg, "CAST_FAIL", 0.8f, 1.0f);
            return false;
        }

        int cooldown = Math.max(1, CombatHelper.getInt(spellCfg, "cooldown", 40));
        data.set(cdKey, cooldown, false);
        data.set(KEY_LAST_SPELL, spellId, true);
        CombatHelper.playConfiguredSound(caster, cfg, "CAST", 0.9f, 1.0f);

        executeSpellEffect(caster, spellId, spellCfg, data, targets);
        return true;
    }

    /** Who a targeted spell would take, or null for a spell that needs nobody. */
    private static List<LivingEntity> targets(LivingEntity caster, String spellId, JsonObject spellCfg) {
        if ("fiskheroes:blindness".equals(spellId)) {
            var hit = CombatHelper.raycast(caster, CombatHelper.getDouble(spellCfg, "range", 48.0), 0.5);
            return hit.entity() != null && !hit.entity().isAlliedTo(caster) ? List.of(hit.entity()) : List.of();
        }
        if ("fiskheroes:earth_swallowing".equals(spellId)) {
            var hit = CombatHelper.raycast(caster, CombatHelper.getDouble(spellCfg, "range", 48.0), 0.5);
            double radius = CombatHelper.getDouble(spellCfg, "radius", 6.0);
            return caster.level().getEntitiesOfClass(LivingEntity.class,
                    new AABB(hit.hitPos(), hit.hitPos()).inflate(radius),
                    e -> e != caster && e.isAlive() && !e.isAlliedTo(caster));
        }
        return null;
    }

    private void executeSpellEffect(LivingEntity caster, String spellId, JsonObject spellCfg, IHeroData data,
                                    List<LivingEntity> targets) {
        DamageProfile profile = CombatHelper.getDamageProfile(spellCfg, spellId);
        Vec3 look = caster.getLookAngle().normalize();

        CombatEntityHooks.SummonHandler summon = CombatEntityHooks.getSummonHandler();
        ResourceLocation spellRl = ResourceLocation.tryParse(spellId);

        switch (spellId) {
            case "fiskheroes:atmospheric" -> {
                // Original SpellAtmospheric: a narrow cone of wind, weaker the farther the body
                float push = CombatHelper.getFloat(spellCfg, "pushPower", 1.0f);
                AABB box = caster.getBoundingBox().expandTowards(look.scale(34.0)).inflate(1.0);
                for (net.minecraft.world.entity.Entity target : caster.level().getEntities(caster, box,
                        net.minecraft.world.entity.Entity::isPickable)) {
                    Vec3 to = new Vec3(target.getX() - caster.getX(), target.getEyeY() - caster.getEyeY(),
                            target.getZ() - caster.getZ());
                    double length = to.length();
                    double d = Math.pow(target.distanceTo(caster), 0.25) / 2.0;
                    if (length < 1.0e-4 || look.dot(to.normalize()) <= 1.0 - 0.9 / length
                            || !caster.hasLineOfSight(target) || d >= 1.2 * push) {
                        continue;
                    }
                    if (target instanceof LivingEntity living) {
                        living.invulnerableTime = 0;
                        CombatHelper.applyDamageProfile(caster, living, profile, 2.0f, (float) (1.0 / d), look, 0.0f);
                    }
                    target.setDeltaMovement(target.getDeltaMovement().add(look.scale(push / d)));
                    target.hurtMarked = true;
                }
            }
            case "fiskheroes:whip" -> {
                CombatHelper.RaycastTarget hit = CombatHelper.raycast(caster, 10.0, 0.4);
                CombatHelper.spawnParticleLine(caster.level(), ParticleTypes.FLAME, caster.getEyePosition(), hit.hitPos(), 8);
                if (hit.entity() != null) {
                    CombatHelper.applyDamageProfile(caster, hit.entity(), profile, 5.0f, 1.0f, look, 0.3f);
                }
                data.set(KEY_WHIP_TICKS, 60, false);
            }
            case "fiskheroes:earth_swallowing" -> {
                for (LivingEntity target : targets) {
                    CombatHelper.applyDamageProfile(caster, target, profile, 14.0f, 1.0f, new Vec3(0, -1, 0), 0.2f);
                    if (caster.level() instanceof ServerLevel sl) {
                        sl.sendParticles(ParticleTypes.EXPLOSION, target.getX(), target.getY(), target.getZ(), 3,
                                0.6, 0.2, 0.6, 0.02);
                    }
                }
            }
            case "fiskheroes:blindness" -> {
                int duration = Math.max(20, CombatHelper.getInt(spellCfg, "duration", 400));
                for (LivingEntity target : targets) {
                    target.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, duration, 0));
                    if (caster.level() instanceof ServerLevel sl) {
                        sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, target.getX(), target.getEyeY(), target.getZ(), 10, 0.4, 0.4, 0.4, 0.02);
                        sl.sendParticles(ParticleTypes.SMOKE, target.getX(), target.getEyeY(), target.getZ(), 8, 0.4, 0.4, 0.4, 0.02);
                    }
                }
            }
            case "fiskheroes:drones" -> {
                if (summon == null || spellRl == null || !summon.handleSummon(caster, spellRl, "CAST", spellCfg, caster.position())) {
                    int quantity = Math.max(1, CombatHelper.getInt(spellCfg, "quantity", 2));
                    double range = CombatHelper.getDouble(spellCfg, "range", 24.0);
                    AABB area = caster.getBoundingBox().inflate(range);
                    List<LivingEntity> near = caster.level().getEntitiesOfClass(LivingEntity.class, area,
                            e -> e != caster && e.isAlive() && e.distanceToSqr(caster) <= range * range);
                    Vec3 right = look.cross(new Vec3(0, 1, 0));
                    if (right.lengthSqr() < 1e-4) right = new Vec3(1, 0, 0);
                    right = right.normalize();

                    for (int i = 0; i < quantity; i++) {
                        double side = (i % 2 == 0 ? -1.4 : 1.4) * (1 + i / 2);
                        Vec3 droneOrigin = caster.getEyePosition().add(right.scale(side)).add(0, 0.8, 0);
                        if (caster.level() instanceof ServerLevel sl) {
                            sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, droneOrigin.x, droneOrigin.y, droneOrigin.z, 6, 0.15, 0.15, 0.15, 0.01);
                        }
                        if (!near.isEmpty()) {
                            LivingEntity t = near.get(i % near.size());
                            CombatHelper.spawnParticleLine(caster.level(), ParticleTypes.HAPPY_VILLAGER, droneOrigin, t.getEyePosition(), 12);
                            CombatHelper.applyDamageProfile(caster, t, profile, 1.5f, 1.0f,
                                    t.position().subtract(caster.position()), 0.0f);
                        } else {
                            Vec3 beamEnd = droneOrigin.add(look.scale(10.0));
                            CombatHelper.spawnParticleLine(caster.level(), ParticleTypes.HAPPY_VILLAGER, droneOrigin, beamEnd, 10);
                        }
                    }
                }
            }
            case "fiskheroes:duplication" -> {
                int quantity = Math.max(1, CombatHelper.getInt(spellCfg, "quantity", 5));
                data.set(KEY_DUPLICATION_COUNT, quantity, false);
                caster.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 60, 0, false, false));
                caster.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 60, 1, false, false));
                for (net.minecraft.world.entity.Mob mob : caster.level().getEntitiesOfClass(
                        net.minecraft.world.entity.Mob.class, caster.getBoundingBox().inflate(16.0))) {
                    if (mob.getTarget() == caster) {
                        mob.setTarget(null);
                    }
                }
                if (caster.level() instanceof ServerLevel sl) {
                    com.fiskmods.heroes.common.hero.Hero casterHero = com.fiskmods.heroes.common.hero.HeroHelper.getHero(caster);
                    String heroId = casterHero != null ? casterHero.getId().toString() : "fiskheroes:mysterio";
                    for (int i = 0; i < quantity; i++) {
                        double ang = (2.0 * Math.PI * i) / quantity;
                        double dx = caster.getX() + Math.cos(ang) * 2.5;
                        double dz = caster.getZ() + Math.sin(ang) * 2.5;
                        sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, dx, caster.getY() + 1.0, dz, 14, 0.25, 0.7, 0.25, 0.02);
                        sl.sendParticles(ParticleTypes.CLOUD, dx, caster.getY() + 0.9, dz, 8, 0.25, 0.5, 0.25, 0.01);
                        com.fiskmods.heroes.common.entity.SentryEntity clone = new com.fiskmods.heroes.common.entity.SentryEntity(sl, caster, heroId);
                        clone.moveTo(dx, caster.getY(), dz, caster.getYRot(), caster.getXRot());
                        clone.setMaxLifetimeTicks(200);
                        sl.addFreshEntity(clone);
                    }
                }
                if (summon != null && spellRl != null) {
                    summon.handleSummon(caster, spellRl, "CAST", spellCfg, caster.position());
                }
            }
            default -> {
                if (summon != null && spellRl != null) {
                    summon.handleSummon(caster, spellRl, "CAST", spellCfg, caster.position());
                }
            }
        }
    }

    @Override
    public void onKeyBind(ServerPlayer player, Hero hero, ModifierEntry entry, IHeroData data, String keyBindId, boolean pressed) {
        if (!matchesKeyBind(entry, keyBindId, "SPELL_MENU")) return;
        if (pressed) {
            data.set(KEY_MENU, true, true);
        } else {
            data.set(KEY_MENU, false, true);
            String seq = data.getRaw(KEY_SEQUENCE) instanceof String s ? s : "";
            if (!seq.isEmpty()) {
                submitSpellSequence(player, entry, data, seq);
            }
        }
    }

    public static String spellCooldownKey(String spellId) {
        return "fiskheroes:spell_cd/" + spellId;
    }
}

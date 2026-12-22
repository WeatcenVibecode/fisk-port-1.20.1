package com.fiskmods.heroes.common.hero.modifier.combat;

import com.fiskmods.heroes.common.hero.DamageProfile;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.core.BlockPos;
import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.google.gson.JsonObject;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * {@code fiskheroes:earthquake} — Sustained seismic tremor pulsing AoE damage and knockback
 * to grounded targets over {@code duration} ticks.
 */
public class EarthquakeModifier extends AbstractAoEModifier {
    public static final String KEY_ACTIVE = "fiskheroes:earthquake";
    public static final String KEY_TICKS = "fiskheroes:earthquake_ticks";
    private static final String KEY_CENTRE = "fiskheroes:earthquake_centre";

    public EarthquakeModifier() {
        super("earthquake");
    }

    @Override
    public void tick(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data) {
        tickCooldown(data);

        int remaining = data.getInt(KEY_TICKS);
        if (remaining > 0) {
            if (entity != null && entity.level() instanceof ServerLevel level) {
                quake(level, entity, entry.getConfig(), data);
            }
            data.set(KEY_TICKS, remaining - 1, false);
            if (remaining <= 1) {
                data.set(KEY_ACTIVE, false, true);
            }
        } else if (data.getBoolean(KEY_ACTIVE)) {
            data.set(KEY_ACTIVE, false, true);
        }
    }

    /** Original {@code EntityEarthquake.onUpdate}: bursts on random ground and a jitter for whoever stands on it. */
    private void quake(ServerLevel level, LivingEntity caster, JsonObject cfg, IHeroData data) {
        var random = level.getRandom();
        int duration = Math.max(1, CombatHelper.getInt(cfg, "duration", 100));
        int age = duration - data.getInt(KEY_TICKS) + 1;
        if (age % (random.nextInt(5) + 1) != 0) {
            return;
        }
        Vec3 centre = data.getRaw(KEY_CENTRE) instanceof String text ? parse(text, caster.position()) : caster.position();
        float radius = CombatHelper.getFloat(cfg, "radius", 20.0f);
        float knockback = CombatHelper.getFloat(cfg, "knockback", 1.0f);
        int r = (int) radius;
        BlockPos origin = BlockPos.containing(centre);
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-r, -r, -r), origin.offset(r, r, r))) {
            if (random.nextInt(200) == 0 && level.isEmptyBlock(pos) && !level.isEmptyBlock(pos.below())) {
                double x = pos.getX() + random.nextDouble();
                double y = pos.getY() + random.nextDouble();
                double z = pos.getZ() + random.nextDouble();
                level.sendParticles(ParticleTypes.EXPLOSION, x, y, z, 1, 0.0, 0.0, 0.0, 0.0);
                level.playSound(null, x, y, z, SoundEvents.GENERIC_EXPLODE, SoundSource.BLOCKS, 0.5f,
                        1.0f - random.nextFloat() * 0.5f);
            }
        }
        DamageProfile profile = CombatHelper.getDamageProfile(cfg, "earthquake");
        AABB area = new AABB(centre, centre).inflate(radius, radius / 2.0f, radius);
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, area,
                e -> e.isAlive() && e != caster && e.onGround())) {
            target.setDeltaMovement(target.getDeltaMovement().add((random.nextDouble() - 0.5) * knockback,
                    random.nextDouble() * knockback * 0.5, (random.nextDouble() - 0.5) * knockback));
            target.hurtMarked = true;
            target.invulnerableTime = 0;
            CombatHelper.applyDamageProfile(caster, target, profile, 1.0f, 1.0f, Vec3.ZERO, 0.0f,
                    level.damageSources().explosion(null, caster));
        }
    }

    private static Vec3 parse(String text, Vec3 fallback) {
        String[] v = text.split(";");
        return v.length == 3 ? new Vec3(Double.parseDouble(v[0]), Double.parseDouble(v[1]), Double.parseDouble(v[2]))
                : fallback;
    }

    public boolean triggerEarthquake(LivingEntity entity, ModifierEntry entry, IHeroData data) {
        return triggerEarthquake(entity, entry, data, entity == null ? null : entity.position());
    }

    public boolean triggerEarthquake(LivingEntity entity, ModifierEntry entry, IHeroData data, Vec3 centre) {
        if (entity == null || centre == null || getCooldown(data) > 0 || data.getInt(KEY_TICKS) > 0) return false;

        JsonObject cfg = entry.getConfig();
        int duration = Math.max(1, CombatHelper.getInt(cfg, "duration", 100));
        int cooldown = Math.max(1, CombatHelper.getInt(cfg, "cooldownTime", 160));

        data.set(KEY_CENTRE, centre.x + ";" + centre.y + ";" + centre.z, false);
        data.set(KEY_ACTIVE, true, true);
        data.set(KEY_TICKS, duration, false);
        setCooldown(data, cooldown);
        return true;
    }

    /** Original: the quake starts with a use click on a block while the key is held. */
    @Override
    public void onKeyBind(ServerPlayer player, Hero hero, ModifierEntry entry, IHeroData data, String keyBindId, boolean pressed) {
        if (matchesKeyBind(entry, keyBindId, "EARTHQUAKE")) {
            data.set("fiskheroes:key_earthquake", pressed, false);
        }
    }
}

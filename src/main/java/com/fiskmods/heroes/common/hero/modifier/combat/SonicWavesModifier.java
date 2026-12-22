package com.fiskmods.heroes.common.hero.modifier.combat;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.DamageProfile;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.google.gson.JsonObject;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * {@code fiskheroes:sonic_waves} — Projects a forward sonic cone that damages targets,
 * applies knockback, and shatters glass blocks when {@code canBreakGlass} is enabled.
 */
public class SonicWavesModifier extends AbstractBeamModifier {
    public static final String KEY_ACTIVE = "fiskheroes:sonic_waves";
    public static final String KEY_TIMER = "fiskheroes:sonic_waves_timer";
    private static final double CONE_RANGE = 16.0;
    private static final double CONE_DOT_THRESHOLD = 0.78;

    public SonicWavesModifier() {
        super("sonic_waves");
    }

    @Override
    public void tick(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data) {
        boolean active = data.getBoolean(KEY_ACTIVE);
        data.incrementData(KEY_TIMER, 4, 4, active);
        if (!active) return;
        if (!(entity instanceof net.minecraft.world.entity.player.Player player && player.getAbilities().flying)) {
            entity.fallDistance = Math.max(entity.fallDistance - 0.4f * Math.max(entity.getXRot() - 45.0f, 0.0f) / 45.0f, 0.0f);
        }

        JsonObject cfg = entry.getConfig();
        DamageProfile profile = CombatHelper.getDamageProfile(cfg, id.getPath());
        float knockback = CombatHelper.getFloat(cfg, "knockback", 0.025f);
        boolean canBreakGlass = CombatHelper.getBoolean(cfg, "canBreakGlass", true);

        Vec3 start = entity.getEyePosition();
        Vec3 look = entity.getLookAngle().normalize();

        CombatEntityHooks.ProjectileLauncher hook = CombatEntityHooks.getProjectileLauncher();
        if (hook != null && hook.launch(entity, id, profile, cfg, start, look)) {
            return;
        }

        if (entity.tickCount % 4 == 0) {
            CombatHelper.spawnParticleLine(entity.level(), ParticleTypes.SONIC_BOOM,
                    start.add(look.scale(1.2)), start.add(look.scale(10.0)), 4);
        }

        if (!entity.level().isClientSide()) {
            AABB box = entity.getBoundingBox().expandTowards(look.scale(CONE_RANGE)).inflate(4.0);
            List<LivingEntity> candidates = entity.level().getEntitiesOfClass(LivingEntity.class, box,
                    e -> e != entity && e.isAlive() && !e.isSpectator());
            for (LivingEntity target : candidates) {
                Vec3 toTarget = target.getEyePosition().subtract(start);
                double dist = toTarget.length();
                if (dist <= CONE_RANGE && dist > 1e-4) {
                    Vec3 dir = toTarget.normalize();
                    if (dir.dot(look) >= CONE_DOT_THRESHOLD) {
                        CombatHelper.applyDamageProfile(entity, target, profile, defaultDamage(), 1.0f, dir, knockback);
                    }
                }
            }

            if (canBreakGlass && entity.tickCount % 3 == 0) {
                for (double d = 2.0; d <= 12.0; d += 3.0) {
                    CombatHelper.breakGlassInRadius(entity, start.add(look.scale(d)), 1.5);
                }
            }
        }
    }

    @Override
    public void onKeyBind(ServerPlayer player, Hero hero, ModifierEntry entry, IHeroData data, String keyBindId, boolean pressed) {
        if (!matchesKeyBind(entry, keyBindId, "SONIC_WAVES")) return;
        data.set(KEY_ACTIVE, pressed, true);
    }

    @Override
    protected float defaultDamage() {
        return 7.0f;
    }
}

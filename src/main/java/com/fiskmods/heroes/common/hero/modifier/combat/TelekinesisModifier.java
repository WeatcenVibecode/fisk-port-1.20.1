package com.fiskmods.heroes.common.hero.modifier.combat;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.google.gson.JsonObject;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Optional;

/**
 * {@code fiskheroes:telekinesis} — Grabs, levitates, and launches entities matching {@code canGrab}
 * within {@code range}, tracking grabbed entity id in {@code fiskheroes:grab_id}.
 */
public class TelekinesisModifier extends AbstractCombatModifier {
    public static final String KEY_ACTIVE = "fiskheroes:telekinesis";
    public static final String KEY_GRAB_ID = "fiskheroes:grab_id";
    public static final String KEY_GRAB_DIST = "fiskheroes:grab_distance";

    public TelekinesisModifier() {
        super("telekinesis");
    }

    @Override
    public void tick(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data) {
        if (data.getRaw(KEY_GRAB_ID) == null) {
            data.set(KEY_GRAB_ID, -1, false);
        }

        int grabId = data.getInt(KEY_GRAB_ID);
        boolean active = data.getBoolean(KEY_ACTIVE);
        if (!active || grabId <= -1) {
            if (grabId > -1 && !active) {
                releaseTarget(entity, entry.getConfig(), data, false);
            }
            return;
        }

        if (entity.level().isClientSide()) return;

        Entity target = entity.level().getEntity(grabId);
        double range = CombatHelper.getDouble(entry.getConfig(), "range", 10.0);
        if (target == null || !target.isAlive() || target.distanceToSqr(entity) > (range + 8.0) * (range + 8.0)) {
            releaseTarget(entity, entry.getConfig(), data, false);
            return;
        }

        float dist = Math.max(2.0f, Math.min((float) range, data.getFloat(KEY_GRAB_DIST)));
        Vec3 focal = entity.getEyePosition().add(entity.getLookAngle().normalize().scale(dist));
        Vec3 vel = focal.subtract(target.position()).scale(0.35);
        target.setDeltaMovement(vel);
        target.fallDistance = 0.0f;
        target.hurtMarked = true;

        JsonObject tkCfg = CombatHelper.getObject(entry.getConfig(), "telekinesis");
        if (tkCfg != null && CombatHelper.getBoolean(tkCfg, "explodeCreepers", false) && target instanceof Creeper creeper) {
            creeper.ignite();
        }
    }

    public boolean tryGrab(LivingEntity user, ModifierEntry entry, IHeroData data) {
        if (user == null) return false;
        JsonObject cfg = entry.getConfig();
        double range = CombatHelper.getDouble(cfg, "range", 10.0);

        Entity target = findGrabbableTarget(user, cfg, range);
        if (target == null) {
            return false;
        }
        data.set(KEY_GRAB_ID, target.getId(), true);
        data.set(KEY_GRAB_DIST, (float) Math.max(2.5, Math.min(range, user.distanceTo(target))), false);
        data.set(KEY_ACTIVE, true, true);
        CombatHelper.playConfiguredSound(user, cfg, "GRAB", 0.9f, 1.0f);
        return true;
    }

    public void releaseTarget(LivingEntity user, JsonObject cfg, IHeroData data, boolean throwForward) {
        int grabId = data.getInt(KEY_GRAB_ID);
        if (grabId > -1 && !user.level().isClientSide()) {
            Entity target = user.level().getEntity(grabId);
            if (target != null && throwForward) {
                Vec3 impulse = user.getLookAngle().normalize().scale(1.4);
                target.setDeltaMovement(impulse);
                target.hurtMarked = true;
            }
        }
        data.set(KEY_GRAB_ID, -1, true);
        data.set(KEY_ACTIVE, false, true);
        CombatHelper.playConfiguredSound(user, cfg, "RELEASE", 0.8f, 1.0f);
    }

    @Nullable
    private static Entity findGrabbableTarget(LivingEntity user, JsonObject cfg, double range) {
        Vec3 start = user.getEyePosition();
        Vec3 look = user.getLookAngle().normalize();
        Vec3 end = start.add(look.scale(range));
        AABB box = user.getBoundingBox().expandTowards(look.scale(range)).inflate(1.0);
        List<Entity> candidates = user.level().getEntities(user, box,
                e -> e != user && e.isAlive() && canGrabEntity(e, cfg));

        Entity best = null;
        double bestDistSq = range * range;
        for (Entity c : candidates) {
            Optional<Vec3> hit = c.getBoundingBox().inflate(0.35).clip(start, end);
            if (hit.isPresent()) {
                double dSq = start.distanceToSqr(hit.get());
                if (dSq < bestDistSq) {
                    bestDistSq = dSq;
                    best = c;
                }
            }
        }
        return best;
    }

    public static boolean canGrabEntity(Entity entity, JsonObject cfg) {
        JsonObject canGrab = CombatHelper.getObject(cfg, "canGrab");
        if (canGrab == null) {
            return entity instanceof LivingEntity;
        }
        if (entity instanceof ItemEntity) {
            return CombatHelper.getBoolean(canGrab, "items", true);
        }
        if (entity instanceof Projectile) {
            return CombatHelper.getBoolean(canGrab, "projectiles", false);
        }
        if (entity instanceof ArmorStand) {
            return CombatHelper.getBoolean(canGrab, "inanimates", false);
        }
        if (entity instanceof LivingEntity) {
            return CombatHelper.getBoolean(canGrab, "mobs", true);
        }
        return CombatHelper.getBoolean(canGrab, "inanimates", false);
    }

    @Override
    public void onKeyBind(ServerPlayer player, Hero hero, ModifierEntry entry, IHeroData data, String keyBindId, boolean pressed) {
        if (matchesKeyBind(entry, keyBindId, "TELEKINESIS")) {
            if (pressed) {
                if (data.getInt(KEY_GRAB_ID) > -1) {
                    releaseTarget(player, entry.getConfig(), data, true);
                } else {
                    tryGrab(player, entry, data);
                }
            }
        } else if ("AIM".equals(keyBindId)) {
            data.set("fiskheroes:aiming", pressed, true);
            if (!pressed && data.getInt(KEY_GRAB_ID) > -1) {
                releaseTarget(player, entry.getConfig(), data, true);
            }
        }
    }
}

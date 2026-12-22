package com.fiskmods.heroes.common.hero.modifier.combat;

import com.fiskmods.heroes.common.hero.DamageProfile;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Shared utility methods for combat modifier configuration parsing, raycasting,
 * coverage math, sound playback, particle emission, and {@link DamageProfile} application.
 */
public final class CombatHelper {
    private CombatHelper() {}

    public record RaycastTarget(Vec3 hitPos, @Nullable LivingEntity entity, @Nullable BlockPos blockPos) {
        public boolean hitEntity() {
            return entity != null;
        }

        public boolean hitBlock() {
            return blockPos != null && entity == null;
        }
    }

    public static int getInt(JsonObject obj, String key, int def) {
        if (obj != null && obj.has(key) && obj.get(key).isJsonPrimitive()) {
            try {
                return obj.get(key).getAsInt();
            } catch (Exception ignored) {}
        }
        return def;
    }

    public static float getFloat(JsonObject obj, String key, float def) {
        if (obj != null && obj.has(key) && obj.get(key).isJsonPrimitive()) {
            try {
                return obj.get(key).getAsFloat();
            } catch (Exception ignored) {}
        }
        return def;
    }

    public static double getDouble(JsonObject obj, String key, double def) {
        if (obj != null && obj.has(key) && obj.get(key).isJsonPrimitive()) {
            try {
                return obj.get(key).getAsDouble();
            } catch (Exception ignored) {}
        }
        return def;
    }

    public static boolean getBoolean(JsonObject obj, String key, boolean def) {
        if (obj != null && obj.has(key) && obj.get(key).isJsonPrimitive()) {
            try {
                return obj.get(key).getAsBoolean();
            } catch (Exception ignored) {}
        }
        return def;
    }

    public static String getString(JsonObject obj, String key, String def) {
        if (obj != null && obj.has(key) && obj.get(key).isJsonPrimitive()) {
            try {
                return obj.get(key).getAsString();
            } catch (Exception ignored) {}
        }
        return def;
    }

    @Nullable
    public static JsonObject getObject(JsonObject obj, String key) {
        if (obj != null && obj.has(key) && obj.get(key).isJsonObject()) {
            return obj.getAsJsonObject(key);
        }
        return null;
    }

    @Nullable
    public static DamageProfile getDamageProfile(JsonObject config, String name) {
        JsonObject dp = getObject(config, "damageProfile");
        return dp != null ? DamageProfile.fromJson(name, dp) : null;
    }

    public static void playConfiguredSound(LivingEntity entity, JsonObject config, String eventKey, float volume, float pitch) {
        if (entity == null || entity.level().isClientSide()) return;
        com.fiskmods.heroes.common.sound.FiskSoundEvents.play(entity,
                com.fiskmods.heroes.common.sound.HeroSounds.modifier(entity, config, eventKey));
    }

    public static void playSound(LivingEntity entity, @Nullable String soundId, float volume, float pitch) {
        com.fiskmods.heroes.common.sound.FiskSoundEvents.play(entity, soundId, volume, pitch);
    }

    public static RaycastTarget raycast(LivingEntity shooter, double range, double radius) {
        Vec3 start = shooter.getEyePosition();
        Vec3 look = shooter.getLookAngle().normalize();
        Vec3 end = start.add(look.scale(range));
        Level level = shooter.level();

        BlockHitResult blockHit = level.clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, shooter));
        double maxDist = range;
        Vec3 blockHitPos = end;
        BlockPos hitBlockPos = null;
        if (blockHit.getType() != HitResult.Type.MISS) {
            blockHitPos = blockHit.getLocation();
            maxDist = start.distanceTo(blockHitPos);
            hitBlockPos = blockHit.getBlockPos();
        }

        Vec3 searchEnd = start.add(look.scale(maxDist));
        AABB box = shooter.getBoundingBox().expandTowards(look.scale(maxDist)).inflate(Math.max(0.5, radius + 0.5));
        List<Entity> candidates = level.getEntities(shooter, box,
                e -> e instanceof LivingEntity le && le.isAlive() && !le.isSpectator() && e != shooter);

        LivingEntity closest = null;
        Vec3 closestHitPos = blockHitPos;
        double bestDistSq = maxDist * maxDist;

        for (Entity candidate : candidates) {
            AABB entityBox = candidate.getBoundingBox().inflate(radius + candidate.getPickRadius());
            Optional<Vec3> hit = entityBox.clip(start, searchEnd);
            if (hit.isPresent()) {
                double dSq = start.distanceToSqr(hit.get());
                if (dSq < bestDistSq) {
                    bestDistSq = dSq;
                    closest = (LivingEntity) candidate;
                    closestHitPos = hit.get();
                }
            }
        }

        return new RaycastTarget(closestHitPos, closest, closest == null ? hitBlockPos : null);
    }

    private static final ThreadLocal<Map<String, Double>> HIT_TYPES = new ThreadLocal<>();

    /** Share of the given type in the damage profile of the hit being dealt right now. */
    public static float hitType(String type) {
        Map<String, Double> types = HIT_TYPES.get();
        Double share = types != null ? types.get(type) : null;
        return share != null ? share.floatValue() : 0.0f;
    }

    public static boolean applyDamageProfile(LivingEntity attacker, LivingEntity target, @Nullable DamageProfile profile,
                                              float fallbackDamage, float damageScale, Vec3 knockbackDir, float extraKnockback) {
        return applyDamageProfile(attacker, target, profile, fallbackDamage, damageScale, knockbackDir, extraKnockback, null);
    }

    /** As above with the source given, for hits whose original source the profile's types do not describe. */
    public static boolean applyDamageProfile(LivingEntity attacker, LivingEntity target, @Nullable DamageProfile profile,
                                              float fallbackDamage, float damageScale, Vec3 knockbackDir, float extraKnockback,
                                              @Nullable DamageSource given) {
        if (attacker == null || target == null || !target.isAlive() || attacker.level().isClientSide()) {
            return false;
        }
        float baseDamage = profile != null ? (float) profile.getDamage() : fallbackDamage;
        float amount = Math.max(0.0f, baseDamage * damageScale);
        if (amount <= 0.0f) {
            return false;
        }

        // Original DamagePropertyDropoff: hits that follow one another closely deal less
        if (profile != null && target.invulnerableTime > 0) {
            double dropoff = parseNumericProperty(profile.getProperties().get("DAMAGE_DROPOFF"), 0.0);
            amount = (float) Math.max(0.0, amount * (1.0 - dropoff * target.invulnerableTime / target.invulnerableDuration));
        }

        if (profile != null && profile.getProperties().containsKey("HIT_COOLDOWN")) {
            double hitCd = parseNumericProperty(profile.getProperties().get("HIT_COOLDOWN"), -1.0);
            if (hitCd >= 0.0 && hitCd <= 0.01) {
                target.invulnerableTime = 0;
            }
        }

        DamageSource source = given != null ? given : resolveDamageSource(attacker, profile);
        // Defences and weaknesses ask what the hit is made of while it lands
        Map<String, Double> outer = HIT_TYPES.get();
        HIT_TYPES.set(profile != null ? profile.getTypes() : null);
        boolean hurt;
        try {
            hurt = target.hurt(source, amount);
        } finally {
            HIT_TYPES.set(outer);
        }
        if (!hurt) {
            return false;
        }
        // Original ModifierArchery: a shuriken breaks a bow held sideways to block it
        if (profile != null && profile.getTypes().containsKey("SHURIKEN")
                && target.getMainHandItem().getItem() instanceof com.fiskmods.heroes.common.item.weapons.CompoundBowItem
                && com.fiskmods.heroes.common.data.HeroDataProvider.get(target)
                        .map(d -> d.getBoolean(ArcheryModifier.KEY_HORIZONTAL_BOW)).orElse(false)) {
            com.fiskmods.heroes.common.item.weapons.CompoundBowItem.setBroken(target.getMainHandItem(), true);
            target.level().playSound(null, target.getX(), target.getY(), target.getZ(),
                    net.minecraft.sounds.SoundEvents.ITEM_BREAK, target.getSoundSource(), 0.8f,
                    0.8f + target.getRandom().nextFloat() * 0.4f);
        }

        if (profile != null) {
            Map<String, Object> props = profile.getProperties();
            double heatTransfer = parseNumericProperty(props.get("HEAT_TRANSFER"), 0.0);
            if (heatTransfer > 0.0) {
                com.fiskmods.heroes.common.hero.modifier.MetalSkinModifier.applyHeatTransfer(target, heatTransfer);
            }
            int igniteSeconds = (int) Math.round(parseNumericProperty(props.get("IGNITE"), 0.0));
            if (igniteSeconds > 0) {
                target.setSecondsOnFire(igniteSeconds);
            } else if (parseBooleanProperty(props.get("COOK_ENTITY"), false)) {
                double heat = parseNumericProperty(props.get("HEAT_TRANSFER"), 20.0);
                int secs = Math.max(1, (int) Math.round(heat / 40.0));
                target.setSecondsOnFire(secs);
            }

            double lightningChance = parseNumericProperty(props.get("LIGHTNING_STRIKE"), 0.0);
            if (lightningChance > 0.0 && target.level() instanceof ServerLevel serverLevel
                    && target.getRandom().nextDouble() < lightningChance) {
                LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(serverLevel);
                if (bolt != null) {
                    bolt.moveTo(target.getX(), target.getY(), target.getZ());
                    bolt.setVisualOnly(false);
                    serverLevel.addFreshEntity(bolt);
                }
            }

            double addKb = parseNumericProperty(props.get("ADD_KNOCKBACK"), 0.0);
            double redKb = parseNumericProperty(props.get("REDUCE_KNOCKBACK"), 0.0);
            double totalKb = Math.max(0.0, (extraKnockback + addKb) * (1.0 - Mth.clamp(redKb, 0.0, 1.0)));
            if (totalKb > 0.0 && knockbackDir != null && knockbackDir.lengthSqr() > 1e-6) {
                Vec3 dir = knockbackDir.normalize();
                target.push(dir.x * totalKb * 0.5, Math.min(0.45, 0.1 + totalKb * 0.12), dir.z * totalKb * 0.5);
                target.hurtMarked = true;
            }
        } else if (extraKnockback > 0.0f && knockbackDir != null && knockbackDir.lengthSqr() > 1e-6) {
            Vec3 dir = knockbackDir.normalize();
            target.push(dir.x * extraKnockback * 0.5, Math.min(0.45, 0.1 + extraKnockback * 0.12), dir.z * extraKnockback * 0.5);
            target.hurtMarked = true;
        }

        return true;
    }

    public static DamageSource resolveDamageSource(LivingEntity attacker, @Nullable DamageProfile profile) {
        Level level = attacker.level();
        if (profile != null && !profile.getTypes().isEmpty()) {
            String primaryType = null;
            double maxWeight = -1.0;
            for (Map.Entry<String, Double> e : profile.getTypes().entrySet()) {
                if (e.getValue() > maxWeight) {
                    maxWeight = e.getValue();
                    primaryType = e.getKey();
                }
            }
            if (primaryType != null) {
                switch (primaryType.toUpperCase()) {
                    case "FIRE" -> {
                        return level.damageSources().onFire();
                    }
                    case "ELECTRICITY" -> {
                        return level.damageSources().lightningBolt();
                    }
                    case "MAGIC", "COSMIC", "ENERGY", "SOUND" -> {
                        return level.damageSources().indirectMagic(attacker, attacker);
                    }
                    case "EXPLOSION" -> {
                        return level.damageSources().explosion(attacker, attacker);
                    }
                    case "COLD" -> {
                        return level.damageSources().freeze();
                    }
                    case "CACTUS" -> {
                        return level.damageSources().cactus();
                    }
                    default -> {}
                }
            }
        }
        return attacker instanceof Player player
                ? level.damageSources().playerAttack(player)
                : level.damageSources().mobAttack(attacker);
    }

    public static boolean isWithinShieldCoverage(LivingEntity defender, Vec3 attackSourcePos,
                                                  float yawOffset, float pitchOffset,
                                                  float yawRadius, float pitchRadius) {
        if (yawRadius >= 180.0f && pitchRadius >= 180.0f) {
            return true;
        }
        Vec3 toAttacker = attackSourcePos.subtract(defender.getEyePosition());
        if (toAttacker.lengthSqr() < 1e-6) {
            return true;
        }
        double horiz = Math.sqrt(toAttacker.x * toAttacker.x + toAttacker.z * toAttacker.z);
        float attackYaw = (float) Math.toDegrees(Math.atan2(-toAttacker.x, toAttacker.z));
        float attackPitch = (float) Math.toDegrees(-Math.atan2(toAttacker.y, horiz));

        float shieldYaw = defender.getYRot() + yawOffset;
        float shieldPitch = defender.getXRot() + pitchOffset;
        return isAngleWithinCoverage(attackYaw, attackPitch, shieldYaw, shieldPitch, yawRadius, pitchRadius);
    }

    public static boolean isAngleWithinCoverage(float attackYaw, float attackPitch,
                                                float shieldYaw, float shieldPitch,
                                                float yawRadius, float pitchRadius) {
        float dYaw = Math.abs(Mth.wrapDegrees(attackYaw - shieldYaw));
        float dPitch = Math.abs(attackPitch - shieldPitch);
        return dYaw <= yawRadius && dPitch <= pitchRadius;
    }

    public static double distanceSqPointToSegment(Vec3 point, Vec3 segStart, Vec3 segEnd) {
        Vec3 seg = segEnd.subtract(segStart);
        double lenSq = seg.lengthSqr();
        if (lenSq < 1e-8) {
            return point.distanceToSqr(segStart);
        }
        double t = Mth.clamp(point.subtract(segStart).dot(seg) / lenSq, 0.0, 1.0);
        Vec3 proj = segStart.add(seg.scale(t));
        return point.distanceToSqr(proj);
    }

    public static boolean isGlassBlock(BlockState state) {
        return state.is(Blocks.GLASS) || state.is(Blocks.GLASS_PANE)
                || state.is(Blocks.TINTED_GLASS)
                || state.is(Blocks.WHITE_STAINED_GLASS) || state.is(Blocks.WHITE_STAINED_GLASS_PANE)
                || state.is(Blocks.BLACK_STAINED_GLASS) || state.is(Blocks.BLACK_STAINED_GLASS_PANE)
                || state.is(Blocks.BLUE_STAINED_GLASS) || state.is(Blocks.BLUE_STAINED_GLASS_PANE)
                || state.is(Blocks.RED_STAINED_GLASS) || state.is(Blocks.RED_STAINED_GLASS_PANE)
                || state.is(Blocks.GREEN_STAINED_GLASS) || state.is(Blocks.GREEN_STAINED_GLASS_PANE)
                || state.is(Blocks.YELLOW_STAINED_GLASS) || state.is(Blocks.YELLOW_STAINED_GLASS_PANE)
                || state.is(Blocks.CYAN_STAINED_GLASS) || state.is(Blocks.CYAN_STAINED_GLASS_PANE)
                || state.is(Blocks.LIGHT_BLUE_STAINED_GLASS) || state.is(Blocks.LIGHT_BLUE_STAINED_GLASS_PANE)
                || state.is(Blocks.LIGHT_GRAY_STAINED_GLASS) || state.is(Blocks.LIGHT_GRAY_STAINED_GLASS_PANE)
                || state.is(Blocks.GRAY_STAINED_GLASS) || state.is(Blocks.GRAY_STAINED_GLASS_PANE)
                || state.is(Blocks.PURPLE_STAINED_GLASS) || state.is(Blocks.PURPLE_STAINED_GLASS_PANE)
                || state.is(Blocks.MAGENTA_STAINED_GLASS) || state.is(Blocks.MAGENTA_STAINED_GLASS_PANE)
                || state.is(Blocks.ORANGE_STAINED_GLASS) || state.is(Blocks.ORANGE_STAINED_GLASS_PANE)
                || state.is(Blocks.PINK_STAINED_GLASS) || state.is(Blocks.PINK_STAINED_GLASS_PANE)
                || state.is(Blocks.LIME_STAINED_GLASS) || state.is(Blocks.LIME_STAINED_GLASS_PANE)
                || state.is(Blocks.BROWN_STAINED_GLASS) || state.is(Blocks.BROWN_STAINED_GLASS_PANE);
    }

    public static void breakGlassInRadius(LivingEntity entity, Vec3 center, double radius) {
        if (entity.level().isClientSide() || !canGrief(entity)) return;
        Level level = entity.level();
        int r = Mth.ceil(radius);
        BlockPos base = BlockPos.containing(center);
        double rSq = radius * radius;
        for (int dx = -r; dx <= r; dx++) {
            for (int dy = -r; dy <= r; dy++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (dx * dx + dy * dy + dz * dz > rSq) continue;
                    BlockPos pos = base.offset(dx, dy, dz);
                    if (isGlassBlock(level.getBlockState(pos))) {
                        level.destroyBlock(pos, false, entity);
                    }
                }
            }
        }
    }

    public static boolean canGrief(LivingEntity entity) {
        if (entity instanceof Player player) {
            return player.mayBuild();
        }
        return entity.level().getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING);
    }

    public static void spawnParticleLine(Level level, ParticleOptions particle, Vec3 start, Vec3 end, int steps) {
        if (!(level instanceof ServerLevel serverLevel) || steps <= 0) return;
        Vec3 delta = end.subtract(start);
        for (int i = 1; i <= steps; i++) {
            double t = (double) i / steps;
            Vec3 p = start.add(delta.scale(t));
            serverLevel.sendParticles(particle, p.x, p.y, p.z, 1, 0.02, 0.02, 0.02, 0.0);
        }
    }

    /** A few particles at one point (beam impact), instead of a dense line along the whole beam. */
    public static void spawnImpactParticles(Level level, ParticleOptions particle, Vec3 pos, int count) {
        if (!(level instanceof ServerLevel serverLevel) || count <= 0) return;
        serverLevel.sendParticles(particle, pos.x, pos.y, pos.z, count, 0.06, 0.06, 0.06, 0.01);
    }

    public static double parseNumericProperty(@Nullable Object raw, double def) {
        if (raw == null) return def;
        if (raw instanceof Number n) return n.doubleValue();
        try {
            return Double.parseDouble(String.valueOf(raw));
        } catch (NumberFormatException ignored) {
            return def;
        }
    }

    public static boolean parseBooleanProperty(@Nullable Object raw, boolean def) {
        if (raw == null) return def;
        if (raw instanceof Boolean b) return b;
        return Boolean.parseBoolean(String.valueOf(raw));
    }
}

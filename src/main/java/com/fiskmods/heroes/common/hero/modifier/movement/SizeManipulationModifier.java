package com.fiskmods.heroes.common.hero.modifier.movement;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.fiskmods.heroes.common.hero.modifier.IHeroModifier;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

import javax.annotation.Nullable;

/**
 * Size manipulation modifier ({@code fiskheroes:size_manipulation}, including {@code small} and {@code giant} variants).
 * Maintains {@code fiskheroes:scale} (float, default {@code 1.0f} or hero's {@code defaultScale})
 * and {@code fiskheroes:size_state} (int: {@code -1} small/shrinking, {@code 0} normal/idle, {@code 1} giant/growing).
 */
public class SizeManipulationModifier implements IHeroModifier {
    public static final ResourceLocation ID = MovementHelper.id("size_manipulation");
    public static final String DATA_SCALE = "fiskheroes:scale";
    public static final String DATA_SIZE_STATE = "fiskheroes:size_state";

    private static final float DEFAULT_SCALE = 1.0f;
    private static final float DEFAULT_MIN_SIZE = 0.0625f;
    private static final float DEFAULT_MAX_SIZE = 1.0f;
    private static final float EPSILON = 1e-4f;
    private static final int GRADUAL_TRANSITION_TICKS = 20;

    @Override
    public ResourceLocation getId() {
        return ID;
    }

    @Override
    public void tick(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data) {
        if (data == null) return;

        float baseScale = getDefaultScale(hero);
        if (data.getRaw(DATA_SCALE) == null || data.getFloat(DATA_SCALE) <= 0.0f) {
            data.set(DATA_SCALE, baseScale, false);
        }

        int sizeState = data.getInt(DATA_SIZE_STATE);
        // Original: no changing size inside the quantum realm
        if (sizeState == 0 || entity != null && entity.level().dimension()
                == com.fiskmods.heroes.common.world.moon.QuantumRealm.LEVEL) {
            return;
        }

        JsonObject cfg = entry != null ? entry.getConfig() : null;
        boolean isInstant = MovementHelper.getBoolean(cfg, "isInstant", true);
        float minSize = getMinSize(cfg, baseScale);
        float maxSize = getMaxSize(cfg, baseScale);
        float currentScale = data.getFloat(DATA_SCALE);

        float nextScale = stepScale(currentScale, sizeState, minSize, maxSize, isInstant);
        boolean finished = (sizeState < 0 && nextScale <= minSize + EPSILON)
                || (sizeState > 0 && nextScale >= maxSize - EPSILON);

        // Original: no growing into a wall or ceiling
        if (entity != null && nextScale > currentScale && currentScale > 0.0f && !fits(entity, nextScale / currentScale)) {
            data.set(DATA_SIZE_STATE, 0, true);
            return;
        }

        if (Math.abs(nextScale - currentScale) > EPSILON) {
            data.set(DATA_SCALE, nextScale, true);
            // Original getHealthScale: health grows and shrinks with a body larger than normal
            if (entity != null && !entity.level().isClientSide()) {
                entity.setHealth((float) (entity.getHealth() * Math.cbrt(Math.max(nextScale, 1.0f))
                        / Math.cbrt(Math.max(currentScale, 1.0f))));
            }
            if (entity != null) {
                entity.refreshDimensions();
            }
        }

        if (finished) {
            data.set(DATA_SIZE_STATE, 0, true);
        }
    }

    private static boolean fits(LivingEntity entity, float factor) {
        var box = entity.getBoundingBox();
        double w = box.getXsize() * (factor - 1.0f) / 2.0;
        double h = box.getYsize() * (factor - 1.0f);
        var grown = box.inflate(w, 0.0, w).expandTowards(0.0, h, 0.0).deflate(1.0e-3);
        return entity.level().noCollision(entity, grown)
                || entity.level().noCollision(entity, grown.move(0.0, -h / 2.0, 0.0));
    }

    /** Original {@code canTakeDamage}: a creature's blow mostly misses a wearer smaller than a quarter. */
    @Override
    public float modifyIncomingDamage(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data,
            net.minecraft.world.damagesource.DamageSource source, float amount) {
        float scale = data.getRaw(DATA_SCALE) == null ? 1.0f : data.getFloat(DATA_SCALE);
        boolean mob = source.getEntity() instanceof LivingEntity attacker && attacker == source.getDirectEntity()
                && !(attacker instanceof net.minecraft.world.entity.player.Player);
        return entity instanceof net.minecraft.world.entity.player.Player && scale > 0.0f && scale < 0.25f && mob
                && entity.getRandom().nextInt(3) != 0 ? 0.0f : amount;
    }

    @Override
    public void onKeyBind(ServerPlayer player, Hero hero, ModifierEntry entry, IHeroData data, String keyBindId, boolean pressed) {
        if (data == null) return;
        if (!MovementHelper.matchesKey(entry, keyBindId, "SIZE_MANIPULATION")) return;

        JsonObject cfg = entry != null ? entry.getConfig() : null;
        boolean isInstant = MovementHelper.getBoolean(cfg, "isInstant", true);
        float baseScale = getDefaultScale(hero);
        float minSize = getMinSize(cfg, baseScale);
        float maxSize = getMaxSize(cfg, baseScale);

        if (!pressed) {
            if (!isInstant && data.getInt(DATA_SIZE_STATE) != 0) {
                data.set(DATA_SIZE_STATE, 0, true);
            }
            return;
        }

        float currentScale = data.getRaw(DATA_SCALE) != null ? data.getFloat(DATA_SCALE) : baseScale;
        boolean sneaking = player != null && player.isShiftKeyDown();
        int nextState = chooseNextSizeState(currentScale, baseScale, minSize, maxSize, sneaking);
        data.set(DATA_SIZE_STATE, nextState, true);
    }

    public static float getDefaultScale(@Nullable Hero hero) {
        if (hero != null && hero.getDefaultScale() > 0.0f) {
            return hero.getDefaultScale();
        }
        return DEFAULT_SCALE;
    }

    public static float getMinSize(@Nullable JsonObject cfg, float defaultScale) {
        float min = MovementHelper.getFloat(cfg, "minSize", DEFAULT_MIN_SIZE);
        return Math.max(0.01f, min);
    }

    public static float getMaxSize(@Nullable JsonObject cfg, float defaultScale) {
        float fallback = Math.max(DEFAULT_MAX_SIZE, defaultScale);
        float max = MovementHelper.getFloat(cfg, "maxSize", fallback);
        return Math.max(0.05f, max);
    }

    public static int chooseNextSizeState(float currentScale, float defaultScale, float minSize, float maxSize, boolean sneaking) {
        boolean canShrinkBelowDefault = minSize < defaultScale - EPSILON;
        if (canShrinkBelowDefault) {
            return currentScale > minSize + EPSILON ? -1 : 1;
        }
        if (sneaking || currentScale >= maxSize - EPSILON) {
            return -1;
        }
        return 1;
    }

    public static float stepScale(float currentScale, int sizeState, float minSize, float maxSize, boolean isInstant) {
        if (sizeState == 0) {
            return currentScale;
        }
        if (isInstant) {
            return sizeState < 0 ? minSize : maxSize;
        }
        float step = Math.max(0.02f, (maxSize - minSize) / GRADUAL_TRANSITION_TICKS);
        if (sizeState < 0) {
            float next = Math.max(minSize, currentScale - step);
            return next <= minSize + EPSILON ? minSize : next;
        }
        float next = Math.min(maxSize, currentScale + step);
        return next >= maxSize - EPSILON ? maxSize : next;
    }
}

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
        if (sizeState == 0) {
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

        if (Math.abs(nextScale - currentScale) > EPSILON) {
            data.set(DATA_SCALE, nextScale, true);
            if (entity != null) {
                entity.refreshDimensions();
            }
        }

        if (finished) {
            data.set(DATA_SIZE_STATE, 0, true);
            if (!isInstant && sizeState > 0) {
                MovementHelper.playSoundEvent(entity, hero, entry, "GROW_STOP");
            }
        }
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
                int prevState = data.getInt(DATA_SIZE_STATE);
                data.set(DATA_SIZE_STATE, 0, true);
                if (prevState > 0) {
                    MovementHelper.playSoundEvent(player, hero, entry, "GROW_STOP");
                }
            }
            return;
        }

        float currentScale = data.getRaw(DATA_SCALE) != null ? data.getFloat(DATA_SCALE) : baseScale;
        boolean sneaking = player != null && player.isShiftKeyDown();
        int nextState = chooseNextSizeState(currentScale, baseScale, minSize, maxSize, sneaking);
        data.set(DATA_SIZE_STATE, nextState, true);

        if (nextState < 0) {
            MovementHelper.playSoundEvent(player, hero, entry, "SHRINK");
        } else if (nextState > 0) {
            MovementHelper.playSoundEvent(player, hero, entry, "GROW");
        }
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

package com.fiskmods.heroes.common.hero.modifier.movement;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.fiskmods.heroes.common.hero.modifier.IHeroModifier;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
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
            // Original getHealthScale: a body larger than normal has more health, the same share of it filled
            if (entity != null && !entity.level().isClientSide()) {
                float health = (float) (entity.getHealth() * Math.cbrt(Math.max(nextScale, 1.0f))
                        / Math.cbrt(Math.max(currentScale, 1.0f)));
                updateMaxHealth(entity, nextScale);
                entity.setHealth(health);
            }
            if (entity != null) {
                entity.refreshDimensions();
            }
        }

        if (finished) {
            data.set(DATA_SIZE_STATE, 0, true);
        }
    }

    private static final java.util.UUID SCALE_HEALTH =
            java.util.UUID.fromString("7a0f3c52-9d1e-4f6b-8a43-5c2f1b9e6d07");

    /**
     * Original {@code SHAttributes}: max health times the cube root of a scale above one. The modifier is permanent so
     * the health of a giant survives a relog.
     */
    public static void updateMaxHealth(LivingEntity entity, float scale) {
        var instance = entity.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
        if (instance == null) {
            return;
        }
        double amount = Math.cbrt(Math.max(scale, 1.0f)) - 1.0;
        var current = instance.getModifier(SCALE_HEALTH);
        if (current == null ? amount == 0.0 : Math.abs(current.getAmount() - amount) < 1.0e-6) {
            return;
        }
        instance.removeModifier(SCALE_HEALTH);
        if (amount > 0.0) {
            instance.addPermanentModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(SCALE_HEALTH,
                    "fiskheroes:scale_health", amount,
                    net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.MULTIPLY_BASE));
        }
        if (entity.getHealth() > entity.getMaxHealth()) {
            entity.setHealth(entity.getMaxHealth());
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

    /**
     * Original {@code onScrollWheel}: with the key held, the wheel up grows and down shrinks. An instant change runs
     * to its end; a gradual one goes on until the end or until the wheel turned the other way stops it.
     */
    public void scroll(@Nullable LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data, int direction) {
        int previous = data.getInt(DATA_SIZE_STATE);
        int step = Integer.signum(direction);
        if (step == 0 || previous == step || entity != null && entity.level().dimension()
                == com.fiskmods.heroes.common.world.moon.QuantumRealm.LEVEL) {
            return;
        }
        JsonObject cfg = entry != null ? entry.getConfig() : null;
        boolean isInstant = MovementHelper.getBoolean(cfg, "isInstant", true);
        float baseScale = getDefaultScale(hero);
        float maxSize = getMaxSize(cfg, baseScale);
        float scale = data.getRaw(DATA_SCALE) != null ? data.getFloat(DATA_SCALE) : baseScale;
        if (isInstant && (previous != 0 || step > 0 && entity != null && !fits(entity, maxSize / scale))) {
            return;
        }
        if (step > 0 && scale >= maxSize - EPSILON || step < 0 && scale <= getMinSize(cfg, baseScale) + EPSILON) {
            return;
        }
        data.set(DATA_SIZE_STATE, Mth.clamp(previous + step, -1, 1), true);
    }

    /** Original {@code damageDealt}: a small fist hits harder, a large one by the cube root of its size. */
    @Override
    public float modifyOutgoingDamage(LivingEntity attacker, LivingEntity target, Hero hero, ModifierEntry entry,
            IHeroData data, net.minecraft.world.damagesource.DamageSource source, float amount) {
        if (!(attacker instanceof net.minecraft.world.entity.player.Player) || source.getDirectEntity() != attacker) {
            return amount;
        }
        float scale = data.getRaw(DATA_SCALE) == null ? 1.0f : data.getFloat(DATA_SCALE);
        if (scale > 0.0f && scale < 1.0f) {
            float min = getMinSize(entry.getConfig(), getDefaultScale(hero));
            return amount * (1.0f + min / scale * 0.25f);
        }
        return scale > 1.0f ? amount * (float) Math.cbrt(scale) : amount;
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

    /** Original increments: a seventh of the range a tick when instant, else a sixtieth, shrinking twice as fast. */
    public static float stepScale(float currentScale, int sizeState, float minSize, float maxSize, boolean isInstant) {
        if (sizeState == 0) {
            return currentScale;
        }
        float step = (maxSize - minSize) / (isInstant ? 7.0f : 60.0f);
        if (!isInstant && sizeState < 0) {
            step *= 2.0f;
        }
        float next = Mth.clamp(currentScale + (sizeState < 0 ? -step : step), minSize, maxSize);
        return Math.abs(next - minSize) < EPSILON ? minSize : Math.abs(next - maxSize) < EPSILON ? maxSize : next;
    }
}

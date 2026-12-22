package com.fiskmods.heroes.common.hook;

import com.fiskmods.heroes.FiskHeroesMod;
import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.util.LazyOptional;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Shared runtime helpers and callback registries invoked by SpongePowered Mixins.
 * Designed to remain strictly common-side (no direct client-only class imports)
 * so dedicated servers can load it safely.
 */
public final class MixinHooks {
    public static final String KEY_INTANGIBLE = "fiskheroes:intangible";
    public static final String KEY_SCALE = "fiskheroes:scale";
    public static final String KEY_WALL_CRAWLING = "fiskheroes:wall_crawling";
    public static final String KEY_SLOW_MOTION = "fiskheroes:slow_motion";
    public static final String KEY_SPEEDING = "fiskheroes:speeding";
    public static final String KEY_FLYING = "fiskheroes:flying";

    public static final float MIN_SCALE = 0.0625f;
    public static final float MAX_SCALE = 16.0f;
    public static final float DEFAULT_SCALE = 1.0f;
    public static final float SLOW_MOTION_FACTOR = 0.25f;
    public static final float SLOW_MOTION_SOUND_PITCH = 0.25f;

    @FunctionalInterface
    public interface PoseCallback {
        /**
         * Invoked after {@code HumanoidModel.setupAnim(...)} completes.
         * {@code model} is the {@code HumanoidModel<?>} instance passed as {@code Object}
         * so common code avoids loading client-only model classes.
         */
        void onSetupAnim(
                Object model,
                LivingEntity entity,
                float limbSwing,
                float limbSwingAmount,
                float ageInTicks,
                float netHeadYaw,
                float headPitch
        );
    }

    private static final List<PoseCallback> POSE_CALLBACKS = new CopyOnWriteArrayList<>();

    private MixinHooks() {}

    @Nullable
    public static IHeroData getHeroData(@Nullable Entity entity) {
        if (!(entity instanceof LivingEntity living)) {
            return null;
        }
        try {
            LazyOptional<IHeroData> optional = HeroDataProvider.get(living);
            return optional.isPresent() ? optional.orElse(null) : null;
        } catch (Exception e) {
            return null;
        }
    }

    public static boolean isIntangible(@Nullable IHeroData data) {
        return data != null && data.getBoolean(KEY_INTANGIBLE);
    }

    public static boolean isIntangible(@Nullable Entity entity) {
        return isIntangible(getHeroData(entity));
    }

    /**
     * Determines whether an intangible entity should bypass solid block collision at {@code pos}.
     * Horizontal walls and ceilings are always bypassed; blocks beneath the entity's feet are
     * bypassed only while sneaking or flying, and never below the world's minimum build height.
     */
    public static boolean shouldBypassBlockCollision(
            @Nullable Entity entity,
            @Nullable BlockGetter level,
            @Nullable BlockPos pos
    ) {
        if (entity == null || level == null || pos == null) {
            return false;
        }
        IHeroData data = getHeroData(entity);
        if (!isIntangible(data)) {
            return false;
        }
        if (pos.getY() <= level.getMinBuildHeight()) {
            return false;
        }
        if (entity.isShiftKeyDown() || data.getBoolean(KEY_FLYING)) {
            return true;
        }
        return pos.getY() >= Mth.floor(entity.getY() + 0.05);
    }

    public static float clampScale(float scale) {
        if (!Float.isFinite(scale)) {
            return DEFAULT_SCALE;
        }
        return Math.max(MIN_SCALE, Math.min(MAX_SCALE, scale));
    }

    public static float getScale(@Nullable IHeroData data) {
        if (data == null) {
            return DEFAULT_SCALE;
        }
        Object raw = data.getRaw(KEY_SCALE);
        if (!(raw instanceof Number n)) {
            return DEFAULT_SCALE;
        }
        return clampScale(n.floatValue());
    }

    public static float getScale(@Nullable Entity entity) {
        if (!(entity instanceof LivingEntity living)) {
            return DEFAULT_SCALE;
        }
        try {
            IHeroData data = getHeroData(living);
            if (data != null && data.getRaw(KEY_SCALE) instanceof Number n) {
                return clampScale(n.floatValue());
            }
            Hero hero = HeroHelper.getHero(living);
            if (hero != null && hero.getDefaultScale() > 0.0f) {
                return clampScale(hero.getDefaultScale());
            }
        } catch (Exception e) {
            return DEFAULT_SCALE;
        }
        return DEFAULT_SCALE;
    }

    /**
     * Original {@code PlayerSize.updateTick}: while gliding or boosting in flight the wearer is a third as tall
     * (hitbox and eyes alike), following the respective timer. 1.0 otherwise.
     */
    public static float getFlatFactor(@Nullable Entity entity) {
        if (!(entity instanceof LivingEntity living)) {
            return 1.0f;
        }
        IHeroData data = getHeroData(living);
        if (data == null) {
            return 1.0f;
        }
        float f = data.getFloat("fiskheroes:gliding_timer");
        if (f <= 0.0f) {
            f = data.getFloat("fiskheroes:flight_boost_timer");
        }
        f = Math.max(0.0f, Math.min(1.0f, f));
        return 0.33333334f * f + (1.0f - f);
    }

    /** Original {@code PlayerSize}: hanging from a ceiling the hitbox is half as wide again. */
    public static float getWidthFactor(@Nullable Entity entity) {
        return isCeilingCrawling(entity) && getFlatFactor(entity) >= 1.0f ? 1.4999999f : 1.0f;
    }

    /** Original {@code PlayerPerspective.eyeHeight}: flat poses, hanging from a ceiling and rappelling upside down. */
    public static float getEyeFactor(@Nullable Entity entity) {
        // The eyes drop along FiskMath.curve of the same timer the hitbox shrinks by
        float flat = (1.0f - getFlatFactor(entity)) / (1.0f - 0.33333334f);
        float curved = (float) ((Math.sin((flat * 2.0 - 1.0) * Math.PI / 2.0) + 1.0) / 2.0);
        float factor = 0.33333334f * curved + (1.0f - curved);
        if (factor >= 1.0f && isCeilingCrawling(entity)) {
            factor = 0.65f;
        }
        if (entity instanceof LivingEntity living) {
            IHeroData data = getHeroData(living);
            if (data != null) {
                float rappel = Math.max(0.0f, Math.min(1.0f, data.getFloat("fiskheroes:web_rappel_timer")));
                factor *= 0.22222224f * rappel + (1.0f - rappel);
            }
        }
        return factor;
    }

    public static boolean isCeilingCrawling(@Nullable Entity entity) {
        if (!(entity instanceof LivingEntity living)) {
            return false;
        }
        IHeroData data = getHeroData(living);
        return data != null && data.getBoolean("fiskheroes:ceiling_crawl");
    }

    public static boolean isWallCrawling(@Nullable IHeroData data) {
        return data != null && data.getBoolean(KEY_WALL_CRAWLING);
    }

    public static boolean isWallCrawling(@Nullable Entity entity) {
        return isWallCrawling(getHeroData(entity));
    }

    public static boolean canWallClimb(@Nullable LivingEntity entity) {
        if (entity == null || entity.level() == null || entity.isSpectator() || !isWallCrawling(entity)) {
            return false;
        }
        if (entity.horizontalCollision) {
            return true;
        }
        try {
            AABB box = entity.getBoundingBox();
            double yShrink = Math.min(0.05, box.getYsize() * 0.25);
            AABB probe = box.inflate(0.06, -yShrink, 0.06);
            return !entity.level().noCollision(entity, probe);
        } catch (Exception e) {
            return false;
        }
    }

    /** The longest "fiskheroes:fire_resistance" of the worn suit, in ticks. */
    public static int fireResistanceTicks(net.minecraft.world.entity.player.Player player) {
        com.fiskmods.heroes.common.hero.Hero hero = com.fiskmods.heroes.common.hero.HeroHelper.getHero(player);
        IHeroData data = getHeroData(player);
        if (hero == null || data == null) {
            return 0;
        }
        int ticks = 0;
        for (var entry : com.fiskmods.heroes.common.hero.HeroHelper.getActiveModifiers(hero,
                com.fiskmods.heroes.common.hero.HeroHelper.createProxy(player, data))) {
            if (entry.getBaseId().getPath().equals("fire_resistance") && entry.getConfig().has("duration")) {
                ticks = Math.max(ticks, entry.getConfig().get("duration").getAsInt());
            }
        }
        return ticks;
    }

    public static boolean isSlowMotion(@Nullable IHeroData data) {
        return data != null && data.getBoolean(KEY_SLOW_MOTION);
    }

    public static boolean isSlowMotion(@Nullable Entity entity) {
        return isSlowMotion(getHeroData(entity));
    }

    public static boolean isSpeeding(@Nullable IHeroData data) {
        return data != null && data.getBoolean(KEY_SPEEDING);
    }

    /** Slow motion of one's own, or someone else's field. */
    private static boolean isSlowed(@Nullable IHeroData data) {
        return data != null && (isSlowMotion(data)
                || data.getBoolean(com.fiskmods.heroes.common.hero.modifier.movement.TimeField.KEY_SLOWED));
    }

    public static float getSlowMotionFactor(@Nullable IHeroData data) {
        if (!isSlowed(data)) {
            return 1.0f;
        }
        return SLOW_MOTION_FACTOR;
    }

    public static float getSlowMotionFactor(@Nullable Entity entity) {
        return getSlowMotionFactor(getHeroData(entity));
    }

    public static float getSoundPitchScale(@Nullable IHeroData data) {
        if (!isSlowed(data)) {
            return 1.0f;
        }
        return SLOW_MOTION_SOUND_PITCH;
    }

    public static float getSoundPitchScale(@Nullable Entity entity) {
        return getSoundPitchScale(getHeroData(entity));
    }

    public static void registerPoseCallback(PoseCallback callback) {
        Objects.requireNonNull(callback, "callback");
        if (!POSE_CALLBACKS.contains(callback)) {
            POSE_CALLBACKS.add(callback);
        }
    }

    public static boolean unregisterPoseCallback(PoseCallback callback) {
        return callback != null && POSE_CALLBACKS.remove(callback);
    }

    public static void clearPoseCallbacks() {
        POSE_CALLBACKS.clear();
    }

    public static int getPoseCallbackCount() {
        return POSE_CALLBACKS.size();
    }

    public static void dispatchPoseCallbacks(
            @Nullable Object model,
            @Nullable LivingEntity entity,
            float limbSwing,
            float limbSwingAmount,
            float ageInTicks,
            float netHeadYaw,
            float headPitch
    ) {
        if (model == null || POSE_CALLBACKS.isEmpty()) {
            return;
        }
        for (PoseCallback callback : POSE_CALLBACKS) {
            try {
                callback.onSetupAnim(model, entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
            } catch (Exception e) {
                FiskHeroesMod.LOGGER.error("Error in HumanoidModel pose callback {}", callback.getClass().getName(), e);
            }
        }
    }
}

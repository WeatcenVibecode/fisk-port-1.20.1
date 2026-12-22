package com.fiskmods.heroes.common.hero.modifier.combat;

import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.entity.TentacleEntity;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroHelper;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * {@code fiskheroes:tentacles}: a port of the original {@code ModifierTentacles} and its key presses. The arms themselves
 * are {@link TentacleEntity}; this holds the wearer's side: which arms are out, the extending timer, lifting and the
 * grabbed entity.
 */
public class TentaclesModifier extends AbstractCombatModifier {
    /** Entity ids of the arms, comma separated; unset while they are put away (original {@code TENTACLES}). */
    public static final String KEY_TENTACLES = "fiskheroes:tentacles";
    public static final String KEY_RETRACTING = "fiskheroes:tentacles_retracting";
    public static final String KEY_EXTEND_TIMER = "fiskheroes:tentacle_extend_timer";
    public static final String KEY_PREV_EXTEND_TIMER = "fiskheroes:prev_tentacle_extend_timer";
    /** Original {@code TENTACLE_LIFT}: toggled by double-tapping jump; only then do the arms hold on to blocks. */
    public static final String KEY_LIFT = "fiskheroes:tentacle_lift";
    private static final String KEY_GRAB_ID = "fiskheroes:grab_id";
    private static final String KEY_GRAB_DISTANCE = "fiskheroes:grab_distance";

    public TentaclesModifier() {
        super("tentacles");
    }

    @Nullable
    public static ModifierEntry entry(LivingEntity entity, Hero hero) {
        IHeroData data = HeroDataProvider.get(entity).orElse(null);
        if (data == null) {
            return null;
        }
        for (ModifierEntry entry : HeroHelper.getActiveModifiers(hero, HeroHelper.createProxy(entity, data))) {
            if ("tentacles".equals(entry.getBaseId().getPath())) {
                return entry;
            }
        }
        return null;
    }

    public static boolean isDeployed(IHeroData data) {
        return data.getRaw(KEY_TENTACLES) instanceof String list && !list.isEmpty();
    }

    public static List<Integer> ids(IHeroData data) {
        if (!(data.getRaw(KEY_TENTACLES) instanceof String list) || list.isEmpty()) {
            return List.of();
        }
        return Arrays.stream(list.split(",")).map(Integer::valueOf).collect(Collectors.toList());
    }

    public static List<Integer> ids(LivingEntity entity) {
        return HeroDataProvider.get(entity).map(TentaclesModifier::ids).orElse(List.of());
    }

    public static List<TentacleEntity> tentacles(LivingEntity entity) {
        List<TentacleEntity> out = new ArrayList<>(4);
        for (int id : ids(entity)) {
            if (entity.level().getEntity(id) instanceof TentacleEntity tentacle && !tentacle.isRemoved()) {
                out.add(tentacle);
            }
        }
        return out;
    }

    /** Puts the arms away at once; their entities remove themselves. */
    public static void clear(IHeroData data) {
        if (data.getRaw(KEY_TENTACLES) == null) {
            return;
        }
        data.set(KEY_TENTACLES, null, true);
        data.set(KEY_RETRACTING, false, true);
        data.set(KEY_LIFT, false, true);
        data.set(KEY_EXTEND_TIMER, 0.0f, true);
        data.set(KEY_PREV_EXTEND_TIMER, 0.0f, true);
        data.set(KEY_GRAB_ID, -1, true);
        data.set(KEY_GRAB_DISTANCE, 0.0f, true);
    }

    public static void retract(LivingEntity entity) {
        HeroDataProvider.get(entity).ifPresent(TentaclesModifier::clear);
    }

    /** Held up by at least {@code minAnchorPoints} arms (original condition for climbing with them). */
    public static boolean isClimbing(LivingEntity entity, IHeroData data, JsonObject config) {
        JsonObject climbing = CombatHelper.getObject(config, "climbing");
        if (climbing == null || CombatHelper.getDouble(climbing, "range", 3.0) <= 0.0
                || data.getFloat(KEY_EXTEND_TIMER) < 1.0f || entity instanceof Player player && player.getAbilities().flying) {
            return false;
        }
        return tentacles(entity).stream().filter(TentacleEntity::isAnchored).count()
                >= CombatHelper.getInt(climbing, "minAnchorPoints", -1);
    }

    /** The gravity cancelling part of the climb, shared by both sides. */
    public static void lift(LivingEntity entity) {
        Vec3 m = entity.getDeltaMovement();
        double y = m.y + (entity.isInWater() ? 0.02 : 0.078);
        entity.setDeltaMovement(m.x * 0.9, y * 0.9, m.z * 0.9);
        entity.fallDistance = 0.0f;
    }

    @Override
    public void tick(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data) {
        if (entity == null || entity.level().isClientSide) {
            return;
        }
        if (!isDeployed(data)) {
            return;
        }
        data.set(KEY_PREV_EXTEND_TIMER, data.getFloat(KEY_EXTEND_TIMER), true);
        List<TentacleEntity> tentacles = tentacles(entity);
        if (tentacles.isEmpty()) {
            clear(data);
            return;
        }
        if (data.getBoolean(KEY_LIFT) && isClimbing(entity, data, entry.getConfig())) {
            if (entity instanceof Player) {
                entity.fallDistance = 0.0f; // the player's own client moves itself
            } else {
                lift(entity);
            }
        }

        int grabId = data.getInt(KEY_GRAB_ID);
        Entity grabbed = grabId < 0 ? null : entity.level().getEntity(grabId);
        if (grabbed != null && grabbed.isAlive()) {
            float scale = data.getFloat("fiskheroes:scale");
            float range = (float) CombatHelper.getDouble(entry.getConfig(), "range", 8.0);
            double distance = (grabbed instanceof ItemEntity ? 1.0 : 2.0 + (range - 2.0) * data.getFloat(KEY_GRAB_DISTANCE)) * scale;
            Vec3 aim = entity.getEyePosition().add(entity.getLookAngle().scale(distance));
            Vec3 pull = aim.subtract(grabbed.getBoundingBox().getCenter());
            grabbed.setDeltaMovement(grabbed.getDeltaMovement().scale(0.2).add(pull.scale(0.2)));
            grabbed.fallDistance = 0.0f;
            grabbed.hurtMarked = true;
        } else if (grabId > -1) {
            tentacles.stream().filter(TentacleEntity::isHooked).forEach(t -> t.hook(null));
            data.set(KEY_GRAB_ID, -1, true);
        }

        data.incrementData(KEY_EXTEND_TIMER, 10, 10, !data.getBoolean(KEY_RETRACTING));
        if (data.getBoolean(KEY_RETRACTING) && data.getFloat(KEY_EXTEND_TIMER) <= 0.0f) {
            clear(data);
        }
    }

    private static void deploy(ServerPlayer player, ModifierEntry entry, IHeroData data) {
        JsonArray positions = entry.getConfig().getAsJsonArray("tentacles");
        if (positions == null) {
            return;
        }
        List<Integer> ids = new ArrayList<>();
        for (int i = 0; i < positions.size(); i++) {
            TentacleEntity tentacle = new TentacleEntity(player, entry, i);
            player.level().addFreshEntity(tentacle);
            ids.add(tentacle.getId());
        }
        data.set(KEY_EXTEND_TIMER, 0.0f, true);
        data.set(KEY_PREV_EXTEND_TIMER, 0.0f, true);
        data.set(KEY_GRAB_ID, -1, true);
        data.set(KEY_RETRACTING, false, true);
        data.set(KEY_TENTACLES, ids.stream().map(String::valueOf).collect(Collectors.joining(",")), true);
    }

    /** A random arm that is free starts the action. */
    private static void act(LivingEntity player, int type) {
        List<TentacleEntity> free = tentacles(player).stream().filter(TentacleEntity::isAvailable).toList();
        if (!free.isEmpty()) {
            free.get(player.getRandom().nextInt(free.size())).startJab(type);
        }
    }

    @Override
    public void onKeyBind(ServerPlayer player, Hero hero, ModifierEntry entry, IHeroData data, String keyBindId, boolean pressed) {
        switch (keyBindId) {
            case "TENTACLES" -> {
                // Not while the arms are still moving out or in
                if (pressed && data.getFloat(KEY_EXTEND_TIMER) == (isDeployed(data) ? 1.0f : 0.0f)) {
                    if (isDeployed(data)) {
                        data.set(KEY_RETRACTING, true, true);
                    } else {
                        deploy(player, entry, data);
                    }
                }
            }
            case "TENTACLE_JAB" -> {
                if (pressed) {
                    act(player, 0);
                }
            }
            case "TENTACLE_STRIKE" -> {
                if (pressed) {
                    act(player, TentacleEntity.TYPE_STRIKE);
                } else {
                    tentacles(player).stream().filter(TentacleEntity::isStriking).forEach(TentacleEntity::finishStrike);
                }
            }
            case "TENTACLE_GRAB" -> {
                if (!pressed || !isDeployed(data)) {
                    return;
                }
                if (data.getInt(KEY_GRAB_ID) > -1) {
                    tentacles(player).stream().filter(TentacleEntity::isHooked).forEach(t -> t.hook(null));
                } else {
                    act(player, TentacleEntity.TYPE_GRAB);
                }
            }
            default -> {
            }
        }
    }

    /** The mouse wheel moves what is held closer or further (original {@code onScrollWheel}). */
    public static void scroll(IHeroData data, ModifierEntry entry, int direction) {
        if (isDeployed(data) && data.getInt(KEY_GRAB_ID) > -1) {
            float range = (float) CombatHelper.getDouble(entry.getConfig(), "range", 8.0);
            float distance = data.getFloat(KEY_GRAB_DISTANCE) + Integer.signum(direction) / range * 2.0f;
            data.set(KEY_GRAB_DISTANCE, Math.max(0.0f, Math.min(1.0f, distance)), true);
        }
    }
}

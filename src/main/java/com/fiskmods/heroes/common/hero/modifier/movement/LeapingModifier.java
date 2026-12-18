package com.fiskmods.heroes.common.hero.modifier.movement;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.fiskmods.heroes.common.hero.modifier.IHeroModifier;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/**
 * Super-leaping modifier ({@code fiskheroes:leaping}, including {@code fiskheroes:leaping|springboard}).
 * Reads {@code leapAmount: [horizontal, vertical]} from power JSON and applies a directional
 * forward + upward leap impulse on sprint-jump or springboard jump.
 */
public class LeapingModifier implements IHeroModifier {
    public static final ResourceLocation ID = MovementHelper.id("leaping");
    public static final String DATA_WAS_ON_GROUND = "fiskheroes:leaping_was_on_ground";
    public static final String DATA_LEAP_ACTIVE = "fiskheroes:leaping_active";
    public static final String DATA_PREV_Y = "fiskheroes:leaping_prev_y";

    private static final double DEFAULT_HORIZONTAL = 1.0;
    private static final double DEFAULT_VERTICAL = 0.2;

    @Override
    public ResourceLocation getId() {
        return ID;
    }

    @Override
    public void tick(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data) {
        if (entity == null || data == null) return;

        boolean onGround = entity.onGround();
        boolean wasOnGround = data.getBoolean(DATA_WAS_ON_GROUND);
        double prevY = data.getRaw(DATA_PREV_Y) instanceof Number n ? n.doubleValue() : entity.getY();
        double deltaY = entity.getY() - prevY;
        data.set(DATA_WAS_ON_GROUND, onGround, false);
        data.set(DATA_PREV_Y, entity.getY(), false);

        if (onGround) {
            if (data.getBoolean(DATA_LEAP_ACTIVE)) {
                data.set(DATA_LEAP_ACTIVE, false, false);
            }
            return;
        }

        boolean isSpringboard = entry != null && "springboard".equals(entry.getVariant());
        Vec3 vel = entity.getDeltaMovement();
        if (wasOnGround && isUpwardJump(vel.y, deltaY) && !entity.isInWater() && !data.getBoolean("fiskheroes:flying")) {
            if (entity.isSprinting() || isSpringboard) {
                double[] amounts = parseLeapAmount(entry);
                Vec3 baseVel = new Vec3(vel.x, Math.max(vel.y, Math.min(0.42, deltaY)), vel.z);
                Vec3 boosted = computeLeapVelocity(baseVel, entity.getLookAngle(), amounts[0], amounts[1]);
                entity.setDeltaMovement(boosted);
                entity.hurtMarked = true;
                data.set(DATA_LEAP_ACTIVE, true, false);
                MovementHelper.playSoundEvent(entity, hero, entry, "LEAP");
            }
        }
    }

    public static boolean isUpwardJump(double velY, double deltaY) {
        return velY > 0.05 || deltaY > 0.05;
    }

    @Override
    public void onKeyBind(ServerPlayer player, Hero hero, ModifierEntry entry, IHeroData data, String keyBindId, boolean pressed) {
        if (!pressed || player == null || data == null) return;
        if (!MovementHelper.matchesKey(entry, keyBindId, "LEAP")) return;

        if (player.onGround() && !player.isInWater()) {
            double[] amounts = parseLeapAmount(entry);
            Vec3 boosted = computeLeapVelocity(player.getDeltaMovement(), player.getLookAngle(), amounts[0], Math.max(0.35, amounts[1]));
            player.setDeltaMovement(boosted);
            player.hurtMarked = true;
            data.set(DATA_LEAP_ACTIVE, true, false);
            MovementHelper.playSoundEvent(player, hero, entry, "LEAP");
        }
    }

    public static double[] parseLeapAmount(@Nullable ModifierEntry entry) {
        double horiz = DEFAULT_HORIZONTAL;
        double vert = DEFAULT_VERTICAL;
        if (entry != null) {
            JsonObject cfg = entry.getConfig();
            if (cfg.has("leapAmount") && cfg.get("leapAmount").isJsonArray()) {
                JsonArray arr = cfg.getAsJsonArray("leapAmount");
                if (arr.size() >= 1 && arr.get(0).isJsonPrimitive()) {
                    horiz = arr.get(0).getAsDouble();
                }
                if (arr.size() >= 2 && arr.get(1).isJsonPrimitive()) {
                    vert = arr.get(1).getAsDouble();
                }
            }
        }
        return new double[]{horiz, vert};
    }

    public static Vec3 computeLeapVelocity(Vec3 currentVel, Vec3 lookDir, double horizontalAmount, double verticalAmount) {
        Vec3 horiz = new Vec3(lookDir.x, 0.0, lookDir.z);
        if (horiz.lengthSqr() > 1e-6) {
            horiz = horiz.normalize();
        } else {
            horiz = Vec3.ZERO;
        }
        double forwardBoost = horizontalAmount * 0.55;
        double verticalBoost = verticalAmount * 0.55;
        return new Vec3(
                currentVel.x + horiz.x * forwardBoost,
                currentVel.y + verticalBoost,
                currentVel.z + horiz.z * forwardBoost
        );
    }
}

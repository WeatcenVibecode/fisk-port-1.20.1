package com.fiskmods.heroes.common.item.weapons;

import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.data.HeroEntityProxy;
import com.fiskmods.heroes.common.hero.AttributeEntry;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroAttribute;
import com.fiskmods.heroes.common.hero.HeroHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Shared raycast and hero-stat helper for FiskHeroes primary weapons.
 */
public final class WeaponRaycastHelper {
    private WeaponRaycastHelper() {}

    public record RaycastTarget(Vec3 endPos, @Nullable EntityHitResult entityHit, @Nullable BlockHitResult blockHit) {}

    public static RaycastTarget raycast(Level level, Player player, double range) {
        Vec3 eye = player.getEyePosition(1.0f);
        Vec3 look = player.getLookAngle();
        Vec3 maxEnd = eye.add(look.scale(range));

        BlockHitResult blockHit = level.clip(new ClipContext(eye, maxEnd, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        Vec3 effectiveEnd = blockHit.getType() != HitResult.Type.MISS ? blockHit.getLocation() : maxEnd;
        double maxDistSqr = eye.distanceToSqr(effectiveEnd);

        AABB searchBox = player.getBoundingBox().expandTowards(look.scale(range)).inflate(1.0);
        EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(
                level, player, eye, effectiveEnd, searchBox,
                e -> e instanceof LivingEntity && !e.isSpectator() && e.isPickable() && e != player,
                0.3f
        );

        if (entityHit != null && eye.distanceToSqr(entityHit.getLocation()) < maxDistSqr) {
            return new RaycastTarget(entityHit.getLocation(), entityHit, null);
        }
        return new RaycastTarget(effectiveEnd, null, blockHit.getType() != HitResult.Type.MISS ? blockHit : null);
    }

    public static List<LivingEntity> raycastPiercingEntities(Level level, Player player, double range, double inflateRadius) {
        Vec3 eye = player.getEyePosition(1.0f);
        Vec3 look = player.getLookAngle();
        Vec3 maxEnd = eye.add(look.scale(range));
        BlockHitResult blockHit = level.clip(new ClipContext(eye, maxEnd, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        Vec3 effectiveEnd = blockHit.getType() != HitResult.Type.MISS ? blockHit.getLocation() : maxEnd;

        AABB box = player.getBoundingBox().expandTowards(effectiveEnd.subtract(eye)).inflate(1.5);
        List<LivingEntity> hits = new ArrayList<>();
        for (Entity candidate : level.getEntities(player, box, e -> e instanceof LivingEntity && !e.isSpectator() && e.isPickable())) {
            AABB entityBox = candidate.getBoundingBox().inflate(inflateRadius);
            if (entityBox.clip(eye, effectiveEnd).isPresent()) {
                hits.add((LivingEntity) candidate);
            }
        }
        hits.sort((a, b) -> Double.compare(a.distanceToSqr(player), b.distanceToSqr(player)));
        return hits;
    }

    public static float getHeroAttributeBonus(Player player, HeroAttribute targetAttr) {
        Hero hero = HeroHelper.getHero(player);
        if (hero == null) return 0.0f;

        AtomicReference<Float> bonus = new AtomicReference<>(0.0f);
        HeroDataProvider.get(player).ifPresent(data -> {
            HeroEntityProxy proxy = HeroHelper.createProxy(player, data);
            double sum = 0.0;
            for (AttributeEntry entry : hero.resolveAttributes(proxy)) {
                if (entry.attribute() == targetAttr) {
                    sum += entry.amount();
                }
            }
            bonus.set((float) sum);
        });
        return bonus.get();
    }

    /** {@link com.fiskmods.heroes.common.hero.AttributeMath#reduced} with the attributes of the player's suit. */
    public static double getHeroReducedAttribute(Player player, HeroAttribute attribute, double base) {
        Hero hero = HeroHelper.getHero(player);
        if (hero == null) return base;
        return HeroDataProvider.get(player)
                .map(data -> com.fiskmods.heroes.common.hero.AttributeMath.reduced(
                        hero.resolveAttributes(HeroHelper.createProxy(player, data)), attribute, base))
                .orElse(base);
    }

    public static boolean hasHeroPermission(Player player, String permission) {
        Hero hero = HeroHelper.getHero(player);
        if (hero == null || hero.getHasPermission() == null) {
            return true;
        }
        final boolean[] allowed = {false};
        HeroDataProvider.get(player).ifPresent(data -> {
            HeroEntityProxy proxy = HeroHelper.createProxy(player, data);
            allowed[0] = hero.getHasPermission().test(proxy, permission);
        });
        return allowed[0];
    }
}

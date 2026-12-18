package com.fiskmods.heroes.common.hero.modifier.combat;

import com.fiskmods.heroes.common.hero.DamageProfile;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/**
 * Optional integration hooks allowing unmerged modules (such as {@code common.entity}
 * or {@code common.projectile}) to bind custom entities/projectiles to combat modifiers
 * without creating compile-time dependencies.
 */
public final class CombatEntityHooks {

    @FunctionalInterface
    public interface ProjectileLauncher {
        /**
         * Attempts to spawn a custom projectile or beam entity.
         *
         * @return {@code true} if the hook handled spawning, {@code false} to use built-in fallback mechanics.
         */
        boolean launch(LivingEntity shooter, ResourceLocation abilityId, @Nullable DamageProfile profile,
                       JsonObject config, Vec3 origin, Vec3 direction);
    }

    @FunctionalInterface
    public interface SummonHandler {
        /**
         * Attempts to spawn or recall a custom summon/entity (e.g. shadow dome, sentry suit, drones, shield).
         *
         * @return {@code true} if handled by external entity module, {@code false} for built-in fallback.
         */
        boolean handleSummon(LivingEntity owner, ResourceLocation abilityId, String action,
                             JsonObject config, Vec3 position);
    }

    @Nullable
    private static volatile ProjectileLauncher projectileLauncher;
    @Nullable
    private static volatile SummonHandler summonHandler;

    private CombatEntityHooks() {}

    public static void registerProjectileLauncher(@Nullable ProjectileLauncher launcher) {
        projectileLauncher = launcher;
    }

    @Nullable
    public static ProjectileLauncher getProjectileLauncher() {
        return projectileLauncher;
    }

    public static void registerSummonHandler(@Nullable SummonHandler handler) {
        summonHandler = handler;
    }

    @Nullable
    public static SummonHandler getSummonHandler() {
        return summonHandler;
    }

    public static void clearHooks() {
        projectileLauncher = null;
        summonHandler = null;
    }
}

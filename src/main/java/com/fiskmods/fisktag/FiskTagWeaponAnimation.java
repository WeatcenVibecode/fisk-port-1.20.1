package com.fiskmods.fisktag;

import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.data.IHeroData;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;

/**
 * The data variables weapon renderers read, ticked on the server with the other animation variables: the original
 * {@code SCOPE_TIMER}, {@code WEAPON_ANIMATION_TIMER} and {@code WEAPON_ANIMATION_SPIN_TIMER}, and the aiming rule of
 * an active FiskTag match.
 */
public final class FiskTagWeaponAnimation {
    public static final String SCOPE_TIMER = "fiskheroes:scope_timer";
    public static final String ANIMATION_TIMER = "fiskheroes:weapon_animation_timer";
    public static final String SPIN_TIMER = "fiskheroes:weapon_animation_spin_timer";
    public static final String TEAM = "fiskheroes:dyn/fisktag_team";
    private static final String FIRING = "fiskheroes:dyn/fisktag_firing";

    private FiskTagWeaponAnimation() {}

    @Nullable
    public static FiskTagWeaponDef heldWeapon(@Nullable LivingEntity entity) {
        if (entity == null) {
            return null;
        }
        ItemStack stack = entity.getMainHandItem();
        return stack.getItem() instanceof FiskTagWeaponItem weapon ? weapon.getDefinition(stack) : null;
    }

    public static FiskTagTeam teamOf(@Nullable LivingEntity entity) {
        IHeroData data = entity == null ? null : HeroDataProvider.get(entity).orElse(null);
        Object name = data == null ? null : data.getRaw(TEAM);
        for (FiskTagTeam team : FiskTagTeam.values()) {
            if (team.name().equals(name)) {
                return team;
            }
        }
        return FiskTagTeam.NONE;
    }

    /** In a match the weapon rules aiming, whether the player wears a suit or not. */
    public static boolean aimsWithoutSuit(Player player) {
        return heldWeapon(player) != null && matchStats(player) != null;
    }

    /**
     * Call before the aim timers are advanced. In a match the original aims with any weapon that can fire, without an
     * aim key ({@code ClientInputHandler}: not sprinting, not empty, not reloading).
     */
    public static void tickAimRule(Player player, IHeroData data) {
        FiskTagPlayerStats stats = matchStats(player);
        String team = stats == null ? FiskTagTeam.NONE.name() : stats.getTeam().name();
        if (data.getRaw(TEAM) != null || stats != null) {
            data.set(TEAM, team, false);
        }
        FiskTagWeaponDef def = heldWeapon(player);
        if (stats == null || def == null) {
            return;
        }
        ItemStack stack = player.getMainHandItem();
        boolean canFire = def.ammoCapacity() <= 0
                || FiskTagWeaponItem.getAmmo(stack, def) > 0 && FiskTagWeaponItem.getReloadTicks(stack) <= 0;
        data.set("fiskheroes:aiming", canFire && !player.isSprinting(), false);
    }

    public static void tick(Player player, IHeroData data) {
        FiskTagWeaponDef def = heldWeapon(player);
        // Outside the match controls, the original scopes by sneaking with the weapon fully raised
        boolean scoping = def != null && def.hasScope() && player.isShiftKeyDown()
                && data.getFloat("fiskheroes:aiming_timer") >= 1.0f;
        if (scoping || data.getRaw(SCOPE_TIMER) != null) {
            data.incrementData(SCOPE_TIMER, 6, scoping);
        }

        int firing = data.getRaw(FIRING) == null ? 0 : data.getInt(FIRING);
        if (firing > 0) {
            data.set(FIRING, firing - 1, false);
        }
        float timer = data.getFloat(ANIMATION_TIMER);
        if (def == null) {
            if (timer != 0) {
                data.set(ANIMATION_TIMER, 0.0f, false);
            }
            return;
        }
        float next = decay(def, spinUp(def, timer, firing > 0));
        if (def.activation().isCharged()) {
            // Original ActivationCharged: the timer is the charge while held, and stays full once precharged
            if (player.getMainHandItem().getOrCreateTag().getBoolean(FiskTagWeaponItem.TAG_CHARGED)) {
                next = 1.0f;
            } else if (player.isUsingItem()) {
                next = Math.min(1.0f, (float) player.getTicksUsingItem() / def.activation().chargeTime());
            }
        }
        if (next != timer) {
            data.set(ANIMATION_TIMER, next, false);
        }
        if (next != 0) {
            data.set(SPIN_TIMER, data.getFloat(SPIN_TIMER) + next, false);
        }
    }

    /** A shot was fired; the port's trigger is a single right click, repeated while the button is held. */
    public static void onShot(Player player, FiskTagWeaponDef def) {
        HeroDataProvider.get(player).ifPresent(data -> {
            data.set(FIRING, def.cooldownTicks() + 1, false);
            if ("AUTO".equals(def.activation().type()) && !def.activation().spinAnimation()) {
                data.set(ANIMATION_TIMER, data.getFloat(ANIMATION_TIMER) + 1.0f, false);
            } else if ("PRECHARGED".equals(def.activation().type())) {
                data.set(ANIMATION_TIMER, 1.0f, false);
            }
        });
    }

    /**
     * Original {@code ActivationAuto.onUsingTick} of a spinning weapon. It passes the new value to {@code incr}, which
     * adds it to the old one, so the timer climbs past one; kept, as the spin speed comes from it.
     */
    static float spinUp(FiskTagWeaponDef def, float timer, boolean firing) {
        if (!firing || !"AUTO".equals(def.activation().type()) || !def.activation().spinAnimation() || timer >= 1.0f) {
            return timer;
        }
        float step = def.activation().windup() > 0 ? 0.1f / def.activation().windup() : 1.0f;
        return timer + (timer + step);
    }

    /** Original {@code Activation.onUpdate} of the held weapon. */
    static float decay(FiskTagWeaponDef def, float timer) {
        float next = "AUTO".equals(def.activation().type()) && def.activation().spinAnimation() ? timer * 0.9f : timer / 2.0f;
        return next < 1.0e-3f ? 0.0f : next;
    }

    @Nullable
    private static FiskTagPlayerStats matchStats(Player player) {
        FiskTagMatch match = FiskTagGameManager.getMatch();
        return match.getState() == FiskTagMatch.State.ACTIVE ? match.getPlayer(player.getUUID()) : null;
    }
}

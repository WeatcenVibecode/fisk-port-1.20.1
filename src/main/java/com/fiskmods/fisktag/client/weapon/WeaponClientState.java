package com.fiskmods.fisktag.client.weapon;

import com.fiskmods.fisktag.FiskTagWeaponAnimation;
import com.fiskmods.fisktag.FiskTagWeaponDef;
import com.fiskmods.fisktag.FiskTagWeaponItem;
import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.data.IHeroData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Client-side weapon state: the previous and current value of the synced timers for interpolation, the recoil of the
 * original {@code GunEffectManager}, the camera shake and the crosshair spread of {@code HudElementWeaponOverlay}.
 */
public final class WeaponClientState {
    private static final String[] KEYS = {"fiskheroes:aiming_timer", FiskTagWeaponAnimation.SCOPE_TIMER,
            FiskTagWeaponAnimation.ANIMATION_TIMER, FiskTagWeaponAnimation.SPIN_TIMER};

    private static final class Timers {
        final float[] prev = new float[KEYS.length];
        final float[] current = new float[KEYS.length];
        float recoil, prevRecoil;
        /** The original {@code RECOIL} variable: 1 on a shot, draining over the weapon's cooldown. */
        float cooldown, prevCooldown, cooldownStep = 1.0f;
        boolean seeded;
    }

    private static final Map<LivingEntity, Timers> TIMERS = new WeakHashMap<>();
    private static float shakePitch, prevShakePitch, shakeSide, prevShakeSide;
    private static float crosshairOffset, prevCrosshairOffset;

    private WeaponClientState() {}

    static boolean isInterpolated(String key) {
        for (String candidate : KEYS) {
            if (candidate.equals(key)) {
                return true;
            }
        }
        return false;
    }

    public static float interpolated(LivingEntity entity, String key, float partialTick) {
        Timers timers = TIMERS.get(entity);
        for (int i = 0; i < KEYS.length; i++) {
            if (KEYS[i].equals(key)) {
                if (timers != null && timers.seeded) {
                    return Mth.lerp(partialTick, timers.prev[i], timers.current[i]);
                }
                IHeroData data = HeroDataProvider.get(entity).orElse(null);
                return data == null ? 0.0f : data.getFloat(key);
            }
        }
        return 0.0f;
    }

    public static float aiming(LivingEntity entity, float partialTick) {
        return interpolated(entity, KEYS[0], partialTick);
    }

    public static float scope(LivingEntity entity, float partialTick) {
        return interpolated(entity, FiskTagWeaponAnimation.SCOPE_TIMER, partialTick);
    }

    public static float recoil(LivingEntity entity, float partialTick) {
        Timers timers = TIMERS.get(entity);
        return timers == null ? 0.0f : Mth.lerp(partialTick, timers.prevRecoil, timers.recoil);
    }

    public static float cooldown(LivingEntity entity, float partialTick) {
        Timers timers = TIMERS.get(entity);
        return timers == null ? 0.0f : Mth.lerp(partialTick, timers.prevCooldown, timers.cooldown);
    }

    static void onShot(LivingEntity shooter, FiskTagWeaponDef def) {
        Timers timers = TIMERS.computeIfAbsent(shooter, k -> new Timers());
        timers.recoil += 1.0f;
        timers.cooldown = 1.0f;
        timers.cooldownStep = 1.0f / Math.max(1, def.cooldownTicks());

        LocalPlayer player = Minecraft.getInstance().player;
        if (shooter == player) {
            // Original Recoil.apply: the aim climbs, and the view is kicked
            player.setXRot(Mth.clamp(player.getXRot() - def.recoil().amount(), -90.0f, 90.0f));
            shakePitch += def.recoil().cameraShake();
            shakeSide += def.recoil().cameraShake() * (player.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT ? -1 : 1);
        }
    }

    /** Camera angle offsets of {@code GunEffectManager.rotateCamera}: {pitch, yaw, roll} in degrees. */
    static float[] cameraShake(float partialTick) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return new float[3];
        }
        float side = Mth.lerp(partialTick, prevShakeSide, shakeSide);
        float pitch = Mth.lerp(partialTick, prevShakePitch, shakePitch);
        float scope = scope(player, partialTick);
        return new float[]{-pitch * 1.5f * (1 - scope * 0.4f), side * 0.25f * (1 - scope), -side * 0.25f * (1 - scope)};
    }

    static float crosshairOffset(float partialTick) {
        return Mth.lerp(partialTick, prevCrosshairOffset, crosshairOffset);
    }

    static void tick(Minecraft mc) {
        if (mc.level == null || mc.player == null) {
            TIMERS.clear();
            return;
        }
        for (LivingEntity entity : mc.level.players()) {
            tick(entity, TIMERS.computeIfAbsent(entity, k -> new Timers()));
        }
        prevShakePitch = shakePitch;
        prevShakeSide = shakeSide;
        shakePitch *= 0.5f;
        shakeSide *= 0.5f;
        tickCrosshair(mc.player);
    }

    private static void tick(LivingEntity entity, Timers timers) {
        IHeroData data = HeroDataProvider.get(entity).orElse(null);
        for (int i = 0; i < KEYS.length; i++) {
            float value = data == null ? 0.0f : data.getFloat(KEYS[i]);
            timers.prev[i] = timers.seeded ? timers.current[i] : value;
            timers.current[i] = value;
        }
        timers.seeded = true;
        timers.prevRecoil = timers.recoil;
        timers.recoil *= 0.35f;
        timers.prevCooldown = timers.cooldown;
        timers.cooldown = Math.max(0.0f, timers.cooldown - timers.cooldownStep);
    }

    private static void tickCrosshair(LocalPlayer player) {
        float target = 0.0f;
        ItemStack stack = player.getMainHandItem();
        WeaponRenderer renderer = WeaponRenderers.of(stack);
        if (renderer != null && stack.getItem() instanceof FiskTagWeaponItem weapon) {
            WeaponResources.Crosshair c = renderer.script().crosshair;
            float spread = spread(player, weapon.getDefinition(stack).spread());
            target = (float) (c.baseDistance
                    + (spread < 1 ? -c.compressionDistance * (1 - spread) : c.dilationDistance * (spread - 1)));
        }
        prevCrosshairOffset = crosshairOffset;
        crosshairOffset += (target - crosshairOffset) / 3.0f;
        if (Math.abs(crosshairOffset - target) < 1.0e-6f) {
            crosshairOffset = target;
        }
    }

    /** Original {@code Spread.get}: how much less accurate the wearer currently is. */
    private static float spread(LocalPlayer player, FiskTagWeaponDef.Spread factors) {
        float accuracy = factors.base();
        float scope = scope(player, 1.0f);
        if (factors.scoping() != 1.0f && scope > 0) {
            float rest = 1.0f - scope;
            accuracy *= Mth.lerp(1.0f - rest * rest * rest, 1.0f, factors.scoping());
        }
        double dx = player.getX() - player.xo, dy = player.getY() - player.yo, dz = player.getZ() - player.zo;
        if (dx * dx + dy * dy + dz * dz > 1.0e-6) {
            accuracy *= factors.moving();
        }
        if (player.isShiftKeyDown()) {
            accuracy *= factors.sneaking();
        }
        if (player.isSprinting()) {
            accuracy *= factors.sprinting();
        }
        if (!player.onGround() && !player.getAbilities().flying) {
            accuracy *= factors.falling();
        }
        return accuracy;
    }
}

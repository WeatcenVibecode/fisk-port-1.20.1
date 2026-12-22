package com.fiskmods.heroes.client;

import com.fiskmods.heroes.client.pack.HeroRenderer;
import com.fiskmods.heroes.client.pack.HeroRendererRegistry;
import com.fiskmods.heroes.client.pack.RenderEntityProxy;
import com.fiskmods.heroes.client.pack.RenderScriptObjects;
import com.fiskmods.heroes.client.render.ClientRenderEntityBridge;
import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;

import java.util.Random;

/**
 * What the original did to the view while a hero moves fast: the screen banks into turns during boosted flight and the
 * mouse follows the tilt ({@code FlightMouseManager}), and the worn suit can shake the camera ({@code CameraHandler}).
 */
public final class HeroCamera {
    private static final String BOOST = "fiskheroes:flight_boost_timer";
    private static final long SHAKE_SEED = new Random().nextLong();

    private static float roll;
    private static float prevRoll;
    private static float rollTarget;
    private static float prevBoost;
    private static Vec3 prevMotion = Vec3.ZERO;

    private HeroCamera() {
    }

    public static float roll() {
        return roll;
    }

    public static void onClientTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.START) {
            return;
        }
        if (mc.player == null) {
            roll = prevRoll = rollTarget = prevBoost = 0.0f;
            prevMotion = Vec3.ZERO;
        } else if (!mc.isPaused()) {
            prevRoll = roll;
            prevGunRecoil = gunRecoil;
            prevGunShake = gunShake;
            gunRecoil *= 0.5f;
            gunShake *= 0.5f;
            rollTarget *= 0.4f;
            prevBoost = boost(mc.player);
            prevMotion = motion(mc.player);
        }
    }

    /** The mouse turning the view left or right: it also leans the screen while boosting. */
    public static double mouseYaw(double yaw) {
        if (isBoosting()) {
            rollTarget = Mth.clamp(rollTarget + (float) yaw / 8.0f, -180.0f, 180.0f);
        }
        return yaw;
    }

    /** With the screen tilted, up and down on the mouse moves the view by less. */
    public static double mousePitch(double pitch) {
        return isBoosting() ? pitch * Math.cos(Math.toRadians(roll)) : pitch;
    }

    private static float gunRecoil, prevGunRecoil, gunShake, prevGunShake;

    /** A shot of the client's own gun: the view jolts, and the aim climbs by {@code climb} degrees. */
    public static void gunShot(net.minecraft.world.entity.player.Player player, int side, float climb) {
        if (player == Minecraft.getInstance().player) {
            gunRecoil += 1.0f;
            gunShake += side;
            player.setXRot(player.getXRot() - climb);
        }
    }

    public static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.getCameraEntity() != player) {
            return;
        }
        float partial = (float) event.getPartialTick();
        bank(player, partial);
        if (roll != 0.0f) {
            event.setRoll(event.getRoll() + Mth.lerp(partial, prevRoll, roll));
        }
        shake(event, player, partial);
        if (mc.options.getCameraType().isFirstPerson()) {
            // Original GunEffectManager.rotateCamera
            float s = Mth.lerp(partial, prevGunShake, gunShake);
            float r = Mth.lerp(partial, prevGunRecoil, gunRecoil);
            event.setRoll(event.getRoll() - s * 0.25f);
            event.setYaw(event.getYaw() + s * 0.25f);
            event.setPitch(event.getPitch() - r * 1.5f);
        }
    }

    private static void bank(LocalPlayer player, float partial) {
        float f = Mth.lerp(partial, prevBoost, boost(player));
        if (f > 0.0f) {
            f = (float) ((Math.sin((f * 2.0 - 1.0) * Math.PI / 2.0) + 1.0) / 2.0); // FiskMath.curve
            Vec3 look = player.getViewVector(partial);
            Vec3 motion = prevMotion.lerp(motion(player), partial);
            double vel = motion.x * motion.x + motion.z * motion.z;
            double dir = look.x * look.x + look.z * look.z;
            if (vel > 0.0 && dir > 0.0) {
                double cos = (motion.x * look.x + motion.z * look.z) / Math.sqrt(vel * dir);
                double side = motion.x * look.z - motion.z * look.x;
                rollTarget = (float) (Math.signum(side) * Math.toDegrees(Math.acos(Mth.clamp(cos, -1.0, 1.0)))
                        * Math.min(vel, 1.0) / 2.5);
            } else {
                rollTarget *= 0.8f;
            }
        }
        if (Float.isNaN(rollTarget)) {
            rollTarget = 0.0f;
        }
        rollTarget = f * Mth.clamp(rollTarget, -90.0f, 90.0f);
        roll = (rollTarget + roll * 2.0f) / 3.0f;
    }

    /** "fiskheroes:camera_shake": up to {@code factor} degrees, scaled by speed to the power of {@code intensity}. */
    private static void shake(ViewportEvent.ComputeCameraAngles event, LocalPlayer player, float partial) {
        Hero hero = HeroHelper.getHero(player);
        HeroRenderer renderer = hero == null ? null : HeroRendererRegistry.get(hero.getId());
        IHeroData data = HeroDataProvider.get(player).orElse(null);
        if (renderer == null || data == null) {
            return;
        }
        RenderEntityProxy proxy = null;
        for (RenderScriptObjects.RenderProperty property : renderer.getBoundProperties()) {
            if (!"fiskheroes:camera_shake".equals(property.type)) {
                continue;
            }
            if (proxy == null) {
                proxy = ClientRenderEntityBridge.createRenderProxy(player, data, partial);
            }
            if (!property.isConditionMet(proxy) || !(property.factor > 0.0)) {
                continue;
            }
            double speed = prevMotion.lerp(motion(player), partial).length();
            float f = (float) (property.factor * Math.pow(speed, property.intensity));
            Random curr = new Random(SHAKE_SEED + player.tickCount * 44133L);
            Random prev = new Random(SHAKE_SEED + (player.tickCount - 1) * 44133L);
            event.setRoll(event.getRoll() + jolt(curr, prev, partial) * f);
            event.setYaw(event.getYaw() + jolt(curr, prev, partial) * f);
            event.setPitch(event.getPitch() + jolt(curr, prev, partial) * f);
        }
    }

    private static float jolt(Random curr, Random prev, float partial) {
        float next = Mth.lerp(partial, prev.nextFloat(), curr.nextFloat()) * 2.0f - 1.0f;
        return 1.0f - next * 2.0f;
    }

    private static boolean isBoosting() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player != null && boost(player) > 0.0f;
    }

    private static float boost(LocalPlayer player) {
        return HeroDataProvider.get(player).map(data -> data.getFloat(BOOST)).orElse(0.0f);
    }

    private static Vec3 motion(LocalPlayer player) {
        return player.position().subtract(player.xo, player.yo, player.zo);
    }
}

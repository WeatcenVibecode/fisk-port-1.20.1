package com.fiskmods.fisktag.client.weapon;

import com.fiskmods.fisktag.FiskTagWeaponAnimation;
import com.fiskmods.fisktag.FiskTagWeaponDef;
import com.fiskmods.heroes.client.model.BeamModelDefinition;
import com.fiskmods.heroes.client.render.BodyTransformHook;
import com.fiskmods.heroes.client.render.LegacyBeamRenderer;
import com.fiskmods.heroes.common.hook.MixinHooks;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector4f;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Shot tracers (original {@code FTLaserProjectileRenderer}): the weapon's beam leaves its muzzle and travels to the hit
 * point at the projectile's speed, its tail following {@code trail} ticks behind.
 */
public final class WeaponShots {
    private static final class Tracer {
        final Vec3 from, to;
        final double duration;
        final int trail;
        final BeamModelDefinition beam;
        final int rgb;
        final double width, height;
        final long seed;
        final float scale;
        int progress;

        Tracer(Vec3 from, Vec3 to, double duration, int trail, BeamModelDefinition beam, int rgb, double[] size, long seed,
               float scale) {
            this.from = from;
            this.to = to;
            this.duration = duration;
            this.trail = trail;
            this.beam = beam;
            this.rgb = rgb;
            this.width = size[0];
            this.height = size[1];
            this.seed = seed;
            this.scale = scale;
        }
    }

    private static final List<Tracer> TRACERS = new ArrayList<>();

    private WeaponShots() {}

    /** A {@code FiskTagShotPacket} arrived. */
    public static void shot(int shooterId, List<Vec3> ends, List<Vec3> arcs) {
        Minecraft mc = Minecraft.getInstance();
        Entity entity = mc.level == null ? null : mc.level.getEntity(shooterId);
        if (!(entity instanceof LivingEntity shooter)) {
            return;
        }
        FiskTagWeaponDef def = FiskTagWeaponAnimation.heldWeapon(shooter);
        WeaponRenderer renderer = WeaponRenderers.of(shooter.getMainHandItem());
        if (def == null || renderer == null) {
            return;
        }
        WeaponClientState.onShot(shooter, def);

        FiskTagWeaponDef.ProjectileDef projectile = def.projectiles().stream()
                .filter(p -> "BEAM".equalsIgnoreCase(p.type())).findFirst().orElse(null);
        if (projectile == null || ends.isEmpty()) {
            return;
        }
        double speed = Math.max(0.1, projectile.speed());
        int trail = Math.max(1, projectile.trail());
        boolean firstPerson = shooter == mc.player && mc.getCameraEntity() == shooter && mc.options.getCameraType().isFirstPerson();
        float scale = MixinHooks.getScale(shooter);
        for (WeaponRenderer.Beam beam : renderer.activeBeams(shooter, mc.getFrameTime())) {
            for (WeaponResources.Beam entry : beam.entries()) {
                Vec3 from = WeaponMuzzle.of(shooter, firstPerson);
                if (from == null) {
                    from = muzzle(shooter, entry.offsetFor(firstPerson), firstPerson, scale);
                }
                for (Vec3 end : ends) {
                    double duration = Math.max(1.0e-3, shooter.getEyePosition().distanceTo(end) / speed);
                    TRACERS.add(new Tracer(from, end, duration, trail, beam.definition(), beam.rgb(), entry.size, entry.seed,
                            scale / 16.0f));
                }
                // Each jump starts when the shot before it has arrived
                if (projectile.arc() != null) {
                    double delay = shooter.getEyePosition().distanceTo(ends.get(0)) / speed;
                    for (int i = 0; i + 1 < arcs.size(); i += 2) {
                        double duration = Math.max(1.0e-3,
                                arcs.get(i).distanceTo(arcs.get(i + 1)) / Math.max(0.1, projectile.arc().speed()));
                        Tracer jump = new Tracer(arcs.get(i), arcs.get(i + 1), duration, Math.max(1, projectile.arc().trail()),
                                beam.definition(), beam.rgb(), entry.size, entry.seed + i, scale / 16.0f);
                        jump.progress = -(int) delay;
                        TRACERS.add(jump);
                        delay += duration;
                    }
                }
            }
        }
    }

    /** Where the beam starts: the offset turned with the view in first person, or held by the right arm. */
    @SuppressWarnings("unchecked")
    private static Vec3 muzzle(LivingEntity shooter, WeaponResources.Point offset, boolean firstPerson, float scale) {
        double s = scale / 16.0;
        if (firstPerson) {
            // 1.7.10 frame: +Z forward and +X to the player's left, rotated by pitch and yaw
            Vec3 v = new Vec3(offset.x * s, -offset.y * s, -offset.z * s);
            Vec3 turned = v.xRot(-shooter.getXRot() * Mth.DEG_TO_RAD).yRot(-shooter.getYRot() * Mth.DEG_TO_RAD);
            // The original lowers its origin by 0.21 and adds it back here: the offset is from the eyes
            return shooter.getEyePosition().add(turned);
        }
        Vec3 pos = shooter.position();
        Minecraft mc = Minecraft.getInstance();
        if (!(mc.getEntityRenderDispatcher().getRenderer(shooter) instanceof LivingEntityRenderer<?, ?> renderer)
                || !(renderer.getModel() instanceof HumanoidModel<?> humanoid)) {
            return shooter.getEyePosition();
        }
        HumanoidModel<LivingEntity> model = (HumanoidModel<LivingEntity>) humanoid;
        float limbAmount = shooter.walkAnimation.speed();
        float limbSwing = shooter.walkAnimation.position();
        model.attackTime = 0.0f;
        model.riding = shooter.isPassenger();
        model.young = false;
        model.crouching = shooter.isCrouching();
        model.rightArmPose = HumanoidModel.ArmPose.ITEM;
        model.setupAnim(shooter, limbSwing, limbAmount, shooter.tickCount, shooter.yHeadRot - shooter.yBodyRot, shooter.getXRot());
        ModelPart arm = model.rightArm;
        PoseStack pose = new PoseStack();
        if (shooter.isCrouching()) {
            pose.translate(0.0, -0.125 * scale, 0.0);
        }
        pose.scale(scale, scale, scale);
        pose.mulPose(Axis.YP.rotationDegrees(180.0f - shooter.yBodyRot));
        BodyTransformHook.apply(shooter, 1.0f, pose);
        pose.scale(-1.0f, -1.0f, 1.0f);
        pose.scale(0.9375f, 0.9375f, 0.9375f);
        pose.translate(0.0f, -1.501f, 0.0f);
        arm.translateAndRotate(pose);
        Vector4f point = pose.last().pose().transform(
                new Vector4f((float) offset.x / 16.0f, (float) offset.y / 16.0f, (float) offset.z / 16.0f, 1.0f));
        return pos.add(point.x(), point.y(), point.z());
    }

    static void tick() {
        for (Iterator<Tracer> it = TRACERS.iterator(); it.hasNext(); ) {
            Tracer tracer = it.next();
            if (++tracer.progress > tracer.duration + tracer.trail) {
                it.remove();
            }
        }
    }

    static void clear() {
        TRACERS.clear();
    }

    static void render(PoseStack pose, MultiBufferSource buffers, Vec3 camera, float partialTick) {
        for (Tracer tracer : TRACERS) {
            double progress = tracer.progress - 1 + partialTick;
            if (progress <= 0) {
                continue;
            }
            Vec3 tail = tracer.from.lerp(tracer.to, Mth.clamp(progress - tracer.trail, 0, tracer.duration) / tracer.duration);
            Vec3 head = tracer.from.lerp(tracer.to, Mth.clamp(progress, 0, tracer.duration) / tracer.duration);
            if (tail.distanceToSqr(head) <= 1.0e-6) {
                continue;
            }
            float fade = (float) (1.0 - Math.max(progress - tracer.duration, 0.0) / tracer.trail);
            float f = (float) (0.25 + 2.0 * Math.sin(Math.PI * Math.min(progress / 6.0, 1.0)));
            float tailAlpha = fade - Math.min(f / 2.5f, 1.0f);
            LegacyBeamRenderer.render(pose, buffers, tracer.beam, tracer.rgb, (float) tracer.width, (float) tracer.height,
                    tail.subtract(camera), head.subtract(camera),
                    new LegacyBeamRenderer.Taper(Math.max(0, tailAlpha), Math.max(0, fade), 1.0f, f), (float) progress,
                    tracer.seed, tracer.scale);
        }
    }

    static boolean isEmpty() {
        return TRACERS.isEmpty();
    }
}

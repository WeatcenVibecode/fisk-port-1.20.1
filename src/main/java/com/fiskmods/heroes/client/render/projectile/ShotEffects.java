package com.fiskmods.heroes.client.render.projectile;

import net.minecraft.client.renderer.RenderType;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.fiskmods.heroes.FiskHeroesMod;
import com.fiskmods.heroes.client.model.BeamModelDefinition;
import com.fiskmods.heroes.client.model.RenderAssetsRegistry;
import com.fiskmods.heroes.client.pack.HeroRenderer;
import com.fiskmods.heroes.client.pack.HeroRendererRegistry;
import com.fiskmods.heroes.client.pack.RenderScriptObjects;
import com.fiskmods.heroes.client.render.LegacyBeamRenderer;
import com.fiskmods.heroes.client.render.effect.EffectRenderUtil;
import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroHelper;
import com.fiskmods.heroes.common.network.ShotRayPacket;
import com.fiskmods.heroes.common.projectile.ShotRay;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Client side of the shot rays: the original {@code ProjectileTracker} and {@code LaserProjectileRenderer}. Each entry of
 * the suit's beam constellation gets its own segment, starting at that entry's offset from the hand.
 */
@Mod.EventBusSubscriber(modid = FiskHeroesMod.MOD_ID, value = Dist.CLIENT)
public final class ShotEffects {
    private static final String REPULSOR = "fiskheroes:repulsor_blast";
    private static final int REPULSOR_COLOR = 0xFFC462;

    /** One segment of a shot: where it starts and how it looks. */
    private record Source(Vec3 from, BeamModelDefinition beam, int color, float width, float height) {
    }

    private record Shot(ShotRay ray, int shooterId, List<Source> sources, @Nullable Vec3 muzzle) {
    }

    private static final List<Shot> SHOTS = new ArrayList<>();
    private static Object level;

    private ShotEffects() {
    }

    public static void add(ShotRayPacket pkt) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        if (level != mc.level) {
            SHOTS.clear();
            level = mc.level;
        }
        ShotRay ray = new ShotRay(pkt.origin(), pkt.target(), pkt.duration(), pkt.radius(), pkt.trail());
        Entity shooter = mc.level.getEntity(pkt.shooterId());
        if (pkt.radius() < 0 && shooter != null) {
            // Original EntitySHGunSmokeFX: a puff drifting along the aim
            Vec3 barrel = muzzle(shooter, ray);
            Vec3 drift = shooter.getViewVector(1.0f).scale(0.05);
            shooter.level().addParticle(net.minecraft.core.particles.ParticleTypes.SMOKE, barrel.x, barrel.y, barrel.z,
                    drift.x, drift.y, drift.z);
            BulletCasings.spawn(muzzle(shooter, ray),
                    shooter.getYRot(), shooter.getXRot());
        }
        SHOTS.add(new Shot(ray, pkt.shooterId(), pkt.radius() < 0 ? List.of() : sources(shooter, ray),
                pkt.radius() < 0 ? muzzle(shooter, ray) : null));
    }

    /** Roughly where the barrel of a held pistol is: below and right of the eyes. */
    private static Vec3 muzzle(@Nullable Entity shooter, ShotRay ray) {
        if (shooter == null) {
            return ray.origin;
        }
        return new Vec3(-0.25, -0.2, 0.6).xRot(-shooter.getXRot() * Mth.DEG_TO_RAD)
                .yRot(-shooter.getYRot() * Mth.DEG_TO_RAD).add(shooter.getEyePosition());
    }

    /** Original {@code BulletProjectileRenderer}: a six-sided grey cone from the bullet fading out towards its tail. */
    private static void bullet(PoseStack poseStack, VertexConsumer out, Vec3 head, Vec3 tail, float fade) {
        Vec3 line = tail.subtract(head);
        if (line.lengthSqr() < 1.0e-6) {
            return;
        }
        Vec3 side = line.cross(Math.abs(line.normalize().y) > 0.99 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0))
                .normalize().scale(0.1);
        Vec3 up = line.cross(side).normalize().scale(0.1);
        var matrix = poseStack.last().pose();
        for (int i = 0; i < 6; i++) {
            Vec3[] ring = new Vec3[2];
            for (int k = 0; k < 2; k++) {
                double angle = (i + k) * Math.PI / 3;
                ring[k] = tail.add(side.scale(Math.sin(angle))).add(up.scale(Math.cos(angle)));
            }
            for (Vec3 v : new Vec3[] {head, head, ring[0], ring[1]}) {
                out.vertex(matrix, (float) v.x, (float) v.y, (float) v.z)
                        .color(0.8f, 0.8f, 0.8f, v == head ? 0.6f * fade : 0.0f).endVertex();
            }
        }
    }

    private static List<Source> sources(@Nullable Entity shooter, ShotRay ray) {
        Minecraft mc = Minecraft.getInstance();
        BeamModelDefinition fallback = RenderAssetsRegistry.getBeam(REPULSOR);
        List<Source> sources = new ArrayList<>();
        if (shooter instanceof LivingEntity living) {
            RenderScriptObjects.RenderProperty prop = property(living);
            if (prop != null && prop.constellation != null) {
                BeamModelDefinition beam = prop.beamRenderer != null && prop.beamRenderer.definition != null
                        ? prop.beamRenderer.definition : fallback;
                boolean firstPerson = living == mc.player && mc.options.getCameraType().isFirstPerson()
                        && mc.getCameraEntity() == living;
                float size = HeroDataProvider.get(living).map(d -> d.getFloat("fiskheroes:scale")).orElse(1.0f);
                for (Map<String, Object> entry : prop.constellation.beams) {
                    double[] off = EffectRenderUtil.toDoubleTriple(
                            entry.get(firstPerson && entry.containsKey("firstPerson") ? "firstPerson" : "offset"), 0.0);
                    double[] widths = EffectRenderUtil.toDoubleTriple(entry.get("size"), 1.0);
                    String bone = entry.get("anchor") instanceof String s ? s : prop.anchor.bone;
                    Vec3 from;
                    if (firstPerson) {
                        // Camera space of the original: +X left, +Y up, +Z forward
                        from = new Vec3(off[0], -off[1], -off[2]).scale((size > 0.0f ? size : 1.0f) / 16.0)
                                .xRot(-living.getXRot() * Mth.DEG_TO_RAD)
                                .yRot(-living.getYRot() * Mth.DEG_TO_RAD)
                                .add(living.getEyePosition());
                    } else {
                        from = BonePoses.attachment(living, bone, off, mc.getFrameTime());
                        if (from == null) {
                            from = BonePoses.estimate(living, bone);
                        }
                    }
                    sources.add(new Source(from, beam, prop.color.rgb, (float) widths[0], (float) widths[1]));
                }
            }
        }
        if (sources.isEmpty() && fallback != null) {
            sources.add(new Source(ray.origin.add(0.0, -0.2, 0.0), fallback, REPULSOR_COLOR, 1.5f, 1.5f));
        }
        return sources;
    }

    @Nullable
    private static RenderScriptObjects.RenderProperty property(LivingEntity entity) {
        Hero hero = HeroHelper.getHero(entity);
        HeroRenderer renderer = hero == null ? null : HeroRendererRegistry.get(hero.getId());
        return renderer == null ? null : renderer.findProperty(REPULSOR);
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END || mc.isPaused()) {
            return;
        }
        if (mc.level == null || level != mc.level) {
            BulletCasings.clear();
            SHOTS.clear();
            return;
        }
        BulletCasings.tick(mc.level);
        SHOTS.removeIf(shot -> !shot.ray.tick(mc.level, mc.level.getEntity(shot.shooterId), hit -> { }));
    }

    @SubscribeEvent
    public static void onRender(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        Vec3 camera = event.getCamera().getPosition();
        float partial = event.getPartialTick();
        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        for (Shot shot : SHOTS) {
            ShotRay ray = shot.ray;
            double t = Mth.lerp((double) partial, ray.prevProgress, ray.progress);
            double end = ray.maxProgress >= 0.0 ? ray.maxProgress : ray.duration;
            float fade = (float) (1.0 - Math.max(t - end, 0.0) / Math.max(1, ray.trail));
            float flare = (float) (0.25 + 2.0 * Math.sin(Math.PI * Math.min(t / 6.0, 1.0)));
            LegacyBeamRenderer.Taper taper = new LegacyBeamRenderer.Taper(
                    Mth.clamp(fade - Math.min(flare / 2.5f, 1.0f), 0.0f, 1.0f), Mth.clamp(fade, 0.0f, 1.0f), 1.0f, flare);
            if (shot.muzzle != null) {
                bullet(poseStack, buffers.getBuffer(RenderType.debugQuads()),
                        ray.position(shot.muzzle, 0.0, partial).subtract(camera),
                        ray.position(shot.muzzle, -ray.trail, partial).subtract(camera), Math.max(fade, 0.0f));
            }
            int seed = 0;
            for (Source source : shot.sources) {
                Vec3 src = ray.position(source.from, -ray.trail, partial).subtract(camera);
                Vec3 dst = ray.position(source.from, 0.0, partial).subtract(camera);
                LegacyBeamRenderer.render(poseStack, buffers, source.beam, source.color, source.width, source.height, src, dst,
                        taper, (float) t, shot.shooterId * 31L + ++seed, 1.0f / 16.0f);
            }
        }
        BulletCasings.render(poseStack, buffers, Minecraft.getInstance().level, camera, partial);
        buffers.endBatch();
    }
}

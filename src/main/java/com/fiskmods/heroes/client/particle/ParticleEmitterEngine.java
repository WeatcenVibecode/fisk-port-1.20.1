package com.fiskmods.heroes.client.particle;

import com.fiskmods.heroes.client.render.BodyTransformHook;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import org.joml.Vector4f;
import com.fiskmods.heroes.client.pack.HeroRenderer;
import com.fiskmods.heroes.client.pack.HeroRendererRegistry;
import com.fiskmods.heroes.client.pack.RenderEntityProxy;
import com.fiskmods.heroes.client.pack.RenderScriptObjects;
import com.fiskmods.heroes.client.render.ClientRenderEntityBridge;
import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroHelper;
import com.fiskmods.heroes.common.hero.modifier.combat.CombatHelper;
import com.fiskmods.heroes.common.hook.MixinHooks;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.ForgeRegistries;
import org.joml.Vector3f;

import javax.annotation.Nullable;

/**
 * Client-side driver of the pack particle emitters bound with {@code utils.bindParticles(renderer, id)}
 * ({@code fiskheroes:particles} property): every tick it spawns vanilla particles around the hero's body parts.
 */
public final class ParticleEmitterEngine {
    private static final int MAX_PER_EMITTER_PER_TICK = 8;
    private static final Vector3f MYSTERIO_GREEN = new Vector3f(0.25f, 0.9f, 0.45f);
    private static final Vector3f BOOSTER_SMOKE = new Vector3f(0.86f, 0.89f, 0.94f);
    private static final Vector3f BOOSTER_SMOKE_LARGE = new Vector3f(0.90f, 0.92f, 0.96f);

    private ParticleEmitterEngine() {}

    public static void tick(Minecraft mc) {
        ClientLevel level = mc.level;
        if (level == null || mc.isPaused()) {
            return;
        }
        for (AbstractClientPlayer player : level.players()) {
            if (player.isSpectator()) continue;
            Hero hero = HeroHelper.getHero(player);
            if (hero == null) continue;
            HeroRenderer renderer = HeroRendererRegistry.get(hero.getId());
            if (renderer == null) continue;
            HeroDataProvider.get(player).ifPresent(data -> {
                RenderEntityProxy proxy = ClientRenderEntityBridge.createRenderProxy(player, data, 1.0f);
                if (!proxy.isWearingFullSuit()) return;
                flameBlast(level, player, hero, data);
                boolean firstPerson = player == mc.player && mc.options.getCameraType().isFirstPerson();
                for (RenderScriptObjects.RenderProperty prop : renderer.getBoundProperties()) {
                    if (prop.particles != null && prop.particles.definition != null) {
                        beamImpact(level, player, hero, data, proxy, prop);
                    }
                    if (!"fiskheroes:particles".equals(prop.type) || prop.particles == null
                            || prop.particles.definition == null || !prop.isConditionMet(proxy)) {
                        continue;
                    }
                    for (JsonObject def : prop.particles.definition.particles()) {
                        emit(mc, level, player, proxy, def, firstPerson);
                    }
                }
            });
        }
    }

    /**
     * Original {@code IBeamModifier.doParticles}: where a beam ends on a block or a body, the renderer's emitter for
     * that beam goes off, turned to face back along the look.
     */
    /**
     * Original {@code ModifierFlameBlast}: while aiming, a stream of short flames from the right hand to the point aimed
     * at, loosening with the aim timer.
     */
    private static void flameBlast(ClientLevel level, AbstractClientPlayer player, Hero hero,
                                   com.fiskmods.heroes.common.data.IHeroData data) {
        if (!data.getBoolean("fiskheroes:aiming")) {
            return;
        }
        for (var entry : com.fiskmods.heroes.common.hero.HeroHelper.getActiveModifiers(hero,
                com.fiskmods.heroes.common.hero.HeroHelper.createProxy(player, data))) {
            if (!"flame_blast".equals(entry.getBaseId().getPath())) {
                continue;
            }
            double range = com.fiskmods.heroes.common.hero.modifier.combat.CombatHelper
                    .getDouble(entry.getConfig(), "range", 10.0);
            double length = com.fiskmods.heroes.common.hero.modifier.combat.CombatHelper.raycast(player, range, 0.4)
                    .hitPos().distanceTo(player.getEyePosition());
            float aiming = data.getFloat("fiskheroes:aiming_timer");
            Vec3 look = player.getLookAngle();
            Vec3 right = look.cross(new Vec3(0.0, 1.0, 0.0)).normalize();
            Vec3 up = right.cross(look);
            Vec3 from = player.getEyePosition().add(right.scale(0.375)).add(up.scale(-0.2)).add(look.scale(0.6));
            Vec3 to = player.getEyePosition().add(look.scale(length));
            Vec3 path = to.subtract(from);
            var random = player.getRandom();
            double spread = 0.4 * aiming;
            double motion = 0.05 * aiming;
            var engine = Minecraft.getInstance().particleEngine;
            for (double point = 0.0; point <= path.length(); point += 0.15) {
                Vec3 at = from.add(path.normalize().scale(point));
                var flame = engine.createParticle(net.minecraft.core.particles.ParticleTypes.FLAME,
                        at.x + (random.nextDouble() - 0.5) * spread, at.y + (random.nextDouble() - 0.5) * spread,
                        at.z + (random.nextDouble() - 0.5) * spread, (random.nextDouble() - 0.5) * motion,
                        (random.nextDouble() - 0.5) * motion, (random.nextDouble() - 0.5) * motion);
                if (flame != null) {
                    flame.setLifetime(3 + random.nextInt(4));
                }
            }
        }
    }

    private static void beamImpact(ClientLevel level, AbstractClientPlayer player, Hero hero,
                                   com.fiskmods.heroes.common.data.IHeroData data, RenderEntityProxy proxy,
                                   RenderScriptObjects.RenderProperty prop) {
        String active = switch (prop.type) {
            case "fiskheroes:charged_beam" -> "fiskheroes:beam_shooting";
            case "fiskheroes:energy_projection" -> "fiskheroes:energy_projection";
            case "fiskheroes:heat_vision" -> "fiskheroes:heat_vision";
            default -> null;
        };
        if (active == null || !data.getBoolean(active)) {
            return;
        }
        double range = 32.0;
        double radius = 0.1;
        for (var entry : HeroHelper.getActiveModifiers(hero, HeroHelper.createProxy(player, data))) {
            if (prop.type.equals("fiskheroes:" + entry.getBaseId().getPath())) {
                range = CombatHelper.getDouble(entry.getConfig(), "range", range);
                radius = CombatHelper.getDouble(entry.getConfig(), "radius", radius);
            }
        }
        float scale = MixinHooks.getScale(player);
        CombatHelper.RaycastTarget hit = CombatHelper.raycast(player, range * scale, radius * scale);
        if (hit.entity() == null && hit.blockPos() == null) {
            return;
        }
        float pitch = (float) Math.toRadians(player.getXRot());
        float yaw = (float) Math.toRadians(player.getYRot());
        RandomSource rng = level.random;
        for (JsonObject def : prop.particles.definition.particles()) {
            String type = def.has("type") ? def.get("type").getAsString() : "SMOKE";
            ParticleOptions options = resolveType(type);
            if (options == null || def.has("condition") && def.get("condition").isJsonPrimitive()
                    && !ParticleExpressions.evaluate(def.get("condition").getAsString(), proxy, false, true)) {
                continue;
            }
            JsonElement amount = def.get("amount");
            int count = amount != null && amount.isJsonPrimitive() ? amount.getAsInt() : 1;
            double[] offset = ParticleEmitterMath.triple(def.get("offset"), 0.0);
            double[] motion = ParticleEmitterMath.triple(def.get("motion"), 0.0);
            double[] randOffset = ParticleEmitterMath.triple(def.get("randOffset"), 0.0);
            double[] randMotion = ParticleEmitterMath.triple(def.get("randMotion"), 0.0);
            for (int i = 0; i < count; i++) {
                Vec3 at = new Vec3(offset[0] + (rng.nextDouble() * 2 - 1) * randOffset[0],
                        offset[1] + (rng.nextDouble() * 2 - 1) * randOffset[1],
                        offset[2] + (rng.nextDouble() * 2 - 1) * randOffset[2])
                        .xRot(pitch).yRot(-yaw).scale(scale).add(hit.hitPos());
                Vec3 speed = new Vec3(motion[0] + (rng.nextDouble() * 2 - 1) * randMotion[0],
                        motion[1] + (rng.nextDouble() * 2 - 1) * randMotion[1],
                        motion[2] + (rng.nextDouble() * 2 - 1) * randMotion[2])
                        .xRot(pitch).yRot(-yaw).scale(scale);
                spawn(level, type, options, at.x, at.y, at.z, speed.x, speed.y, speed.z, scale);
            }
        }
    }

    /** The original SPARK is a small orange ember that falls; vanilla's crit particle recoloured behaves so. */
    private static void spawn(ClientLevel level, String type, ParticleOptions options, double x, double y, double z,
                              double mx, double my, double mz, float scale) {
        var own = EmitterParticle.create(level, type, x, y, z, mx, my, mz, scale);
        if (own != null) {
            Minecraft.getInstance().particleEngine.add(own);
            return;
        }
        if (!"SPARK".equals(type)) {
            level.addParticle(options, x, y, z, mx, my, mz);
            return;
        }
        var spark = Minecraft.getInstance().particleEngine.createParticle(ParticleTypes.CRIT, x, y, z, 0.0, 0.0, 0.0);
        if (spark != null) {
            spark.setColor(1.0f, 0.1f + level.random.nextFloat() * 0.5f, 0.0f);
            spark.setParticleSpeed(mx, my, mz);
            spark.scale(0.6f);
        }
    }

    private static void emit(Minecraft mc, ClientLevel level, AbstractClientPlayer player, RenderEntityProxy proxy,
                             JsonObject def, boolean firstPerson) {
        double maxDist = def.has("maxDistance") ? def.get("maxDistance").getAsDouble() : 64.0;
        if (mc.gameRenderer.getMainCamera().getPosition().distanceToSqr(player.position()) > maxDist * maxDist) {
            return;
        }
        if (def.has("condition") && def.get("condition").isJsonPrimitive()
                && !ParticleExpressions.evaluate(def.get("condition").getAsString(), proxy, firstPerson, true)) {
            return;
        }
        ParticleOptions options = resolveType(def.has("type") ? def.get("type").getAsString() : "SMOKE");
        if (options == null) {
            return;
        }
        RandomSource rng = level.random;
        JsonElement amountEl = ParticleEmitterMath.tpFp(def.get("amount"), firstPerson);
        double amount = amountEl != null && amountEl.isJsonPrimitive() ? amountEl.getAsDouble() : 1.0;
        int count = Math.min(MAX_PER_EMITTER_PER_TICK, ParticleEmitterMath.particleCount(amount, rng.nextDouble()));
        if (count <= 0) {
            return;
        }
        // Without an anchor the offset is in blocks about the entity; with one, in model pixels about that part
        String anchor = def.has("anchor") ? def.get("anchor").getAsString() : null;
        float scale = MixinHooks.getScale(player);
        if (firstPerson && scale < 1.0f) {
            return;
        }
        String type = def.has("type") ? def.get("type").getAsString() : "SMOKE";
        // The motion of the coloured types is their colour, not a direction
        boolean colour = "ENERGY_SMOKE".equals(type) || "FIREWORK_BACKGROUND".equals(type);
        double[] offset = ParticleEmitterMath.triple(ParticleEmitterMath.tpFp(def.get("offset"), firstPerson), 0.0);
        double[] motion = ParticleEmitterMath.triple(ParticleEmitterMath.tpFp(def.get("motion"), firstPerson), 0.0);
        double[] randOffset = ParticleEmitterMath.triple(ParticleEmitterMath.tpFp(def.get("randOffset"), firstPerson), 0.0);
        double[] randMotion = ParticleEmitterMath.triple(ParticleEmitterMath.tpFp(def.get("randMotion"), firstPerson), 0.0);

        boolean mirror = false;
        JsonElement mirrorEl = def.get("mirror");
        if (mirrorEl != null && mirrorEl.isJsonPrimitive()) {
            mirror = mirrorEl.getAsJsonPrimitive().isBoolean()
                    ? mirrorEl.getAsBoolean()
                    : ParticleExpressions.evaluate(mirrorEl.getAsString(), proxy, firstPerson, false);
        }
        float yaw = player.yBodyRot;
        if (firstPerson && def.has("lockFPYaw") && ParticleExpressions.evaluate(def.get("lockFPYaw").getAsString(),
                proxy, true, false)) {
            yaw = player.getYRot();
        }
        float turn = (float) Math.toRadians(-yaw);
        // Original RenderPropParticles.setup: in third person the anchor follows the body rotations (gliding, flight)
        PoseStack body = null;
        if (!firstPerson) {
            body = new PoseStack();
            body.mulPose(Axis.YP.rotationDegrees(180.0f - yaw));
            BodyTransformHook.apply(player, 1.0f, body);
        }
        for (int pass = 0; pass < (mirror ? 2 : 1); pass++) {
            boolean mirrored = pass == 1;
            String useAnchor = mirrored ? ParticleEmitterMath.mirrorAnchor(anchor) : anchor;
            double side = mirrored ? -1.0 : 1.0;
            Vec3 speed = colour ? new Vec3(motion[0], motion[1], motion[2])
                    : new Vec3(-side * motion[0], motion[1], motion[2]).yRot(turn);
            double grow = colour ? 1.0 : scale;
            for (int i = 0; i < count; i++) {
                Vec3 pos;
                if (firstPerson) {
                    // About the eyes, whatever the anchor: offset right, down and back
                    double unit = anchor == null ? scale : scale / 16.0;
                    pos = player.getEyePosition().add(new Vec3(-side * offset[0] * unit, -offset[1] * unit,
                            -offset[2] * unit).yRot(turn));
                } else {
                    // In third person the point rides the drawn pose: an arm swept back in flight takes its flames along
                    pos = "head".equals(useAnchor) || "body".equals(useAnchor) || "rightArm".equals(useAnchor)
                            || "leftArm".equals(useAnchor)
                            ? com.fiskmods.heroes.client.render.projectile.BonePoses.attachment(player, useAnchor,
                                    new double[]{side * offset[0], offset[1], offset[2]}, 1.0f)
                            : null;
                    if (pos == null) {
                        // A yaw of 180 leaves the point in the renderer's local space, ready for the body transform
                        Vec3 local = useAnchor == null
                                ? new Vec3(side * offset[0] * scale, (1.41 - offset[1]) * scale, offset[2] * scale)
                                : ParticleEmitterMath.worldPosition(Vec3.ZERO, 180.0f, useAnchor, offset, mirrored);
                        Vector4f point = new Vector4f((float) local.x, (float) local.y, (float) local.z, 1.0f);
                        body.last().pose().transform(point);
                        pos = player.position().add(point.x(), point.y(), point.z());
                    }
                }
                spawn(level, type, options,
                        pos.x + (rng.nextDouble() * 2 - 1) * randOffset[0] * scale,
                        pos.y + (rng.nextDouble() * 2 - 1) * randOffset[1] * scale,
                        pos.z + (rng.nextDouble() * 2 - 1) * randOffset[2] * scale,
                        speed.x * grow + (rng.nextDouble() * 2 - 1) * randMotion[0] * grow,
                        speed.y * grow + (rng.nextDouble() * 2 - 1) * randMotion[1] * grow,
                        speed.z * grow + (rng.nextDouble() * 2 - 1) * randMotion[2] * grow, scale);
            }
        }
    }

    /** Maps 1.7.10 pack particle names to 1.20.1 particle types. */
    @Nullable
    public static ParticleOptions resolveType(String type) {
        return switch (type) {
            case "SMOKE", "SMOKE_SMALL" -> new DustParticleOptions(BOOSTER_SMOKE, 0.35f);
            case "BIG_SMOKE", "minecraft:largesmoke" -> new DustParticleOptions(BOOSTER_SMOKE_LARGE, 0.58f);
            case "CRYO_SMOKE" -> ParticleTypes.SNOWFLAKE;
            case "BLUE_FLAME" -> ParticleTypes.SOUL_FIRE_FLAME;
            case "FLAME_BALL" -> ParticleTypes.FLAME;
            case "SPARK", "ENERGY_SMOKE" -> ParticleTypes.ELECTRIC_SPARK;
            case "FIREWORK_BACKGROUND" -> ParticleTypes.FIREWORK;
            case "MYSTERIO_SMOKE" -> new DustParticleOptions(MYSTERIO_GREEN, 1.5f);
            case "minecraft:largeexplode" -> ParticleTypes.EXPLOSION;
            default -> {
                if (type.startsWith("minecraft:")) {
                    var pt = ForgeRegistries.PARTICLE_TYPES.getValue(new ResourceLocation(type));
                    yield pt instanceof ParticleOptions po ? po : null;
                }
                yield null;
            }
        };
    }
}

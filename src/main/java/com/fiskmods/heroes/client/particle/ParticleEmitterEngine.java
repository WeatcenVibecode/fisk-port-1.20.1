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
                boolean firstPerson = player == mc.player && mc.options.getCameraType().isFirstPerson();
                for (RenderScriptObjects.RenderProperty prop : renderer.getBoundProperties()) {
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
        String anchor = def.has("anchor") ? def.get("anchor").getAsString() : "body";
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
            for (int i = 0; i < count; i++) {
                Vec3 pos;
                if (body == null) {
                    pos = ParticleEmitterMath.worldPosition(player.position(), yaw, useAnchor, offset, mirrored);
                } else {
                    // A yaw of 180 leaves the point in the renderer's local space, ready for the body transform
                    Vec3 local = ParticleEmitterMath.worldPosition(Vec3.ZERO, 180.0f, useAnchor, offset, mirrored);
                    Vector4f point = new Vector4f((float) local.x, (float) local.y, (float) local.z, 1.0f);
                    body.last().pose().transform(point);
                    pos = player.position().add(point.x(), point.y(), point.z());
                }
                level.addParticle(options,
                        pos.x + (rng.nextDouble() * 2 - 1) * randOffset[0],
                        pos.y + (rng.nextDouble() * 2 - 1) * randOffset[1],
                        pos.z + (rng.nextDouble() * 2 - 1) * randOffset[2],
                        motion[0] + (rng.nextDouble() * 2 - 1) * randMotion[0],
                        motion[1] + (rng.nextDouble() * 2 - 1) * randMotion[1],
                        motion[2] + (rng.nextDouble() * 2 - 1) * randMotion[2]);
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

package com.fiskmods.heroes.common.world.moon;

import com.fiskmods.heroes.FiskHeroesMod;
import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroHelper;
import com.mojang.serialization.Codec;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.animal.AbstractGolem;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.DeferredRegister;

import java.util.UUID;

/** The Moon dimension: a fifth of the gravity, no air, and the way there and back. */
@Mod.EventBusSubscriber(modid = FiskHeroesMod.MOD_ID)
public final class Moon {
    public static final ResourceKey<Level> LEVEL =
            ResourceKey.create(Registries.DIMENSION, new ResourceLocation(FiskHeroesMod.MOD_ID, "moon"));

    /** Original {@code WorldHelper.getGravityFactor}. */
    public static final float GRAVITY = 0.2f;

    private static final DeferredRegister<Codec<? extends ChunkGenerator>> GENERATORS =
            DeferredRegister.create(Registries.CHUNK_GENERATOR, FiskHeroesMod.MOD_ID);
    private static final UUID GRAVITY_ID = UUID.fromString("6f0d2c55-1f3e-4a8a-9b0e-6c1f4b2a7d31");

    static {
        GENERATORS.register("moon", () -> MoonChunkGenerator.CODEC);
        GENERATORS.register("quantum_realm", () -> QuantumChunkGenerator.CODEC);
    }

    private Moon() {}

    public static void register(IEventBus modBus) {
        GENERATORS.register(modBus);
    }

    @SubscribeEvent
    public static void onLivingTick(LivingEvent.LivingTickEvent event) {
        LivingEntity entity = event.getEntity();
        float pull = gravityOf(entity.level());
        boolean airless = pull < 1.0f;
        AttributeInstance gravity = entity.getAttribute(ForgeMod.ENTITY_GRAVITY.get());
        if (gravity != null) {
            boolean light = airless && !(entity instanceof Player player && player.getAbilities().flying);
            if (light != (gravity.getModifier(GRAVITY_ID) != null)) {
                if (light) {
                    gravity.addTransientModifier(new AttributeModifier(GRAVITY_ID, "Moon gravity", pull - 1.0,
                            AttributeModifier.Operation.MULTIPLY_TOTAL));
                } else {
                    gravity.removeModifier(GRAVITY_ID);
                }
            }
        }
        if (airless && !entity.level().isClientSide() && !canBreathe(entity)) {
            entity.hurt(entity.damageSources().drown(), 2.0f);
        }
    }

    /** Original {@code WorldHelper.getGravityFactor}; both airless places are the ones below 1. */
    private static float gravityOf(Level level) {
        return level.dimension() == LEVEL ? GRAVITY : level.dimension() == QuantumRealm.LEVEL ? 0.25f : 1.0f;
    }

    /** Falls are as soft as the pull is weak. */
    @SubscribeEvent
    public static void onFall(LivingFallEvent event) {
        Level level = event.getEntity().level();
        if (level.dimension() == LEVEL) {
            event.setDistance(event.getDistance() * GRAVITY);
        } else if (level.dimension() == QuantumRealm.LEVEL) {
            event.setDistance(0.0f);
        }
    }

    /** Original {@code WorldHelper.canBreatheInSpace}. */
    private static boolean canBreathe(LivingEntity entity) {
        if (entity.getMobType() == MobType.UNDEAD || entity instanceof AbstractGolem || entity instanceof ArmorStand
                || entity instanceof Player player && (player.isCreative() || player.isSpectator())) {
            return true;
        }
        Hero hero = HeroHelper.getHero(entity);
        return hero != null && hero.getHasProperty() != null && HeroDataProvider.get(entity)
                .map(data -> hero.getHasProperty().test(HeroHelper.createProxy(entity, data), "BREATHE_SPACE"))
                .orElse(false);
    }

    /** The way the moon stands in the overworld sky. */
    private static Vec3 moonDirection(Level level) {
        double angle = level.getTimeOfDay(1.0f) * Math.PI * 2.0;
        return new Vec3(Math.sin(angle), -Math.cos(angle), 0.0);
    }

    /** Where the Earth hangs in the moon's sky: south, 20 degrees up (original yaw 0, pitch -20). */
    public static Vec3 earthDirection() {
        return Vec3.directionFromRotation(-20.0f, 0.0f);
    }

    /** Looking at the moon from the overworld, or at the Earth from the moon, with nothing in the way. */
    public static boolean aimsAcross(ServerPlayer player) {
        boolean onMoon = player.level().dimension() == LEVEL;
        if (!onMoon && player.level().dimension() != Level.OVERWORLD) {
            return false;
        }
        Vec3 body = onMoon ? earthDirection() : moonDirection(player.level());
        double wide = Math.cos(Math.toRadians(onMoon ? 10.0 : 3.0));
        if (body.y <= 0.02 || player.getLookAngle().dot(body) < wide) {
            return false;
        }
        Vec3 eye = player.getEyePosition();
        return player.level().clip(new ClipContext(eye, eye.add(player.getLookAngle().scale(500.0)),
                ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS;
    }

    /** Original {@code TeleporterMoon}: somewhere on the moon; back to the bed or the world's spawn. */
    public static void travel(ServerPlayer player) {
        var server = player.server;
        if (player.level().dimension() == LEVEL) {
            ServerLevel home = server.getLevel(player.getRespawnDimension());
            var bed = player.getRespawnPosition();
            if (home == null || bed == null) {
                home = server.overworld();
                bed = home.getSharedSpawnPos();
            }
            home.getChunk(bed.getX() >> 4, bed.getZ() >> 4);
            int y = Math.max(bed.getY(), home.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bed.getX(), bed.getZ()));
            player.teleportTo(home, bed.getX() + 0.5, y, bed.getZ() + 0.5, player.getYRot(), 0.0f);
        } else {
            ServerLevel moon = server.getLevel(LEVEL);
            if (moon == null) {
                return;
            }
            int x = player.getRandom().nextInt(2001) - 1000;
            int z = player.getRandom().nextInt(2001) - 1000;
            moon.getChunk(x >> 4, z >> 4);
            int y = moon.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
            player.teleportTo(moon, x + 0.5, y, z + 0.5, player.getYRot(), 0.0f);
        }
        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance = 0.0f;
    }
}

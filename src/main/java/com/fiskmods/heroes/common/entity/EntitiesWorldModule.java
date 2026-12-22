package com.fiskmods.heroes.common.entity;

import com.fiskmods.heroes.FiskHeroesMod;
import com.fiskmods.heroes.common.entity.client.EnergyProjectileRenderer;
import com.fiskmods.heroes.common.entity.client.GrapplingHookRenderer;
import com.fiskmods.heroes.common.entity.client.SentryRenderer;
import com.fiskmods.heroes.common.entity.client.ShadowDomeRenderer;
import com.fiskmods.heroes.common.entity.client.TentacleRenderer;
import com.fiskmods.heroes.common.entity.client.ThrownShieldRenderer;
import com.fiskmods.heroes.common.entity.client.TrickArrowRenderer;
import com.fiskmods.heroes.common.projectile.EnergyProjectileEntity;
import com.fiskmods.heroes.common.projectile.GrapplingHookEntity;
import com.fiskmods.heroes.common.projectile.ThrownShieldEntity;
import com.fiskmods.heroes.common.projectile.TrickArrowEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * Central registration module for all Fisk's Superheroes custom entities, projectiles,
 * entity attributes, and client entity renderers.
 */
public final class EntitiesWorldModule {
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, FiskHeroesMod.MOD_ID);

    public static final RegistryObject<EntityType<com.fiskmods.heroes.common.pizza.RottenTomatoEntity>> ROTTEN_TOMATO =
            ENTITY_TYPES.register("rotten_tomato", () -> EntityType.Builder
                    .<com.fiskmods.heroes.common.pizza.RottenTomatoEntity>of(
                            com.fiskmods.heroes.common.pizza.RottenTomatoEntity::new, net.minecraft.world.entity.MobCategory.MISC)
                    .sized(0.25f, 0.25f).clientTrackingRange(4).updateInterval(10).build("rotten_tomato"));

    public static final RegistryObject<EntityType<TrickArrowEntity>> TRICK_ARROW = ENTITY_TYPES.register(
            "trick_arrow",
            () -> EntityType.Builder.<TrickArrowEntity>of(TrickArrowEntity::new, MobCategory.MISC)
                    .sized(0.5f, 0.5f)
                    .clientTrackingRange(8)
                    .updateInterval(10)
                    .build("trick_arrow")
    );

    public static final RegistryObject<EntityType<EnergyProjectileEntity>> ENERGY_PROJECTILE = ENTITY_TYPES.register(
            "energy_projectile",
            () -> EntityType.Builder.<EnergyProjectileEntity>of(EnergyProjectileEntity::new, MobCategory.MISC)
                    .sized(0.25f, 0.25f)
                    .clientTrackingRange(8)
                    .updateInterval(20)
                    .build("energy_projectile")
    );

    public static final RegistryObject<EntityType<GrapplingHookEntity>> GRAPPLE_HOOK = ENTITY_TYPES.register(
            "grappling_hook",
            () -> EntityType.Builder.<GrapplingHookEntity>of(GrapplingHookEntity::new, MobCategory.MISC)
                    .sized(0.3f, 0.3f)
                    .clientTrackingRange(10)
                    .updateInterval(2)
                    .build("grappling_hook")
    );

    public static final RegistryObject<EntityType<ThrownShieldEntity>> THROWN_SHIELD = ENTITY_TYPES.register(
            "thrown_shield",
            () -> EntityType.Builder.<ThrownShieldEntity>of(ThrownShieldEntity::new, MobCategory.MISC)
                    .sized(0.75f, 0.25f)
                    .clientTrackingRange(8)
                    .updateInterval(4)
                    .build("thrown_shield")
    );

    public static final RegistryObject<EntityType<TentacleEntity>> TENTACLE = ENTITY_TYPES.register(
            "tentacle",
            () -> EntityType.Builder.<TentacleEntity>of(TentacleEntity::new, MobCategory.MISC)
                    .sized(0.4f, 0.4f)
                    .clientTrackingRange(4)
                    .updateInterval(20)
                    .setShouldReceiveVelocityUpdates(true)
                    .fireImmune()
                    .noSave()
                    .noSummon()
                    .build("tentacle")
    );

    public static final RegistryObject<EntityType<ShadowDomeEntity>> SHADOW_DOME = ENTITY_TYPES.register(
            "shadow_dome",
            () -> EntityType.Builder.<ShadowDomeEntity>of(ShadowDomeEntity::new, MobCategory.MISC)
                    .sized(1.0f, 1.0f)
                    .clientTrackingRange(12)
                    .updateInterval(10)
                    .build("shadow_dome")
    );

    public static final RegistryObject<EntityType<SentryEntity>> SENTRY = ENTITY_TYPES.register(
            "sentry",
            () -> EntityType.Builder.<SentryEntity>of(SentryEntity::new, MobCategory.CREATURE)
                    .sized(0.6f, 1.8f)
                    .clientTrackingRange(10)
                    .updateInterval(3)
                    .build("sentry")
    );

    public static final RegistryObject<EntityType<com.fiskmods.heroes.common.web.WebRopeEntity>> WEB_ROPE = ENTITY_TYPES.register(
            "web_rope",
            () -> EntityType.Builder.<com.fiskmods.heroes.common.web.WebRopeEntity>of(
                            com.fiskmods.heroes.common.web.WebRopeEntity::new, MobCategory.MISC)
                    .sized(0.5f, 0.5f)
                    .clientTrackingRange(12)
                    .updateInterval(1)
                    .noSave()
                    .build("web_rope")
    );

    public static final RegistryObject<EntityType<GravityWaveEntity>> GRAVITY_WAVE = ENTITY_TYPES.register(
            "gravity_wave",
            () -> EntityType.Builder.<GravityWaveEntity>of(GravityWaveEntity::new, MobCategory.MISC)
                    .sized(0.1f, 0.1f)
                    .clientTrackingRange(4)
                    .updateInterval(20)
                    .noSave()
                    .noSummon()
                    .build("gravity_wave")
    );

    public static final RegistryObject<EntityType<CreetleEntity>> CREETLE = ENTITY_TYPES.register(
            "creetle",
            () -> EntityType.Builder.<CreetleEntity>of(CreetleEntity::new, MobCategory.MONSTER)
                    .sized(0.7f, 0.3f)
                    .clientTrackingRange(8)
                    .build("creetle")
    );

    private EntitiesWorldModule() {}

    /**
     * Registers all entity types and attribute creation listeners onto the mod event bus.
     */
    public static void register(IEventBus modBus) {
        ENTITY_TYPES.register(modBus);
        modBus.addListener(EntitiesWorldModule::registerAttributes);
        modBus.addListener((net.minecraftforge.event.entity.SpawnPlacementRegisterEvent event) -> event.register(
                CREETLE.get(), net.minecraft.world.entity.SpawnPlacements.Type.ON_GROUND,
                net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, CreetleEntity::canSpawn,
                net.minecraftforge.event.entity.SpawnPlacementRegisterEvent.Operation.REPLACE));
    }

    public static void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(CREETLE.get(), CreetleEntity.createAttributes().build());
        if (SENTRY.isPresent()) {
            event.put(SENTRY.get(), SentryEntity.createAttributes().build());
        }
    }

    /**
     * Registers 1.20.1 client renderers for all custom entities and projectiles.
     */
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        if (!TRICK_ARROW.isPresent()) {
            return;
        }
        event.registerEntityRenderer(TRICK_ARROW.get(), TrickArrowRenderer::new);
        event.registerEntityRenderer(CREETLE.get(), com.fiskmods.heroes.common.entity.client.CreetleRenderer::new);
        event.registerEntityRenderer(ENERGY_PROJECTILE.get(), EnergyProjectileRenderer::new);
        event.registerEntityRenderer(GRAPPLE_HOOK.get(), GrapplingHookRenderer::new);
        event.registerEntityRenderer(THROWN_SHIELD.get(), ThrownShieldRenderer::new);
        event.registerEntityRenderer(TENTACLE.get(), TentacleRenderer::new);
        event.registerEntityRenderer(SHADOW_DOME.get(), ShadowDomeRenderer::new);
        event.registerEntityRenderer(SENTRY.get(), SentryRenderer::new);
        event.registerEntityRenderer(WEB_ROPE.get(), com.fiskmods.heroes.client.render.WebRopeRenderer::new);
        event.registerEntityRenderer(GRAVITY_WAVE.get(), com.fiskmods.heroes.common.entity.client.GravityWaveRenderer::new);
    }
}

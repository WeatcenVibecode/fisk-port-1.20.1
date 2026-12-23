package com.fiskmods.heroes.common.projectile;

import com.fiskmods.heroes.FiskHeroesMod;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class GadgetEntities {
    private static final DeferredRegister<EntityType<?>> TYPES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, FiskHeroesMod.MOD_ID);

    public static final RegistryObject<EntityType<GadgetEntity>> GADGET = TYPES.register("gadget",
            () -> EntityType.Builder.<GadgetEntity>of(GadgetEntity::new, MobCategory.MISC)
                    .sized(0.2f, 0.2f).clientTrackingRange(6).updateInterval(2).build("gadget"));

    public static final RegistryObject<EntityType<SonicWaveEntity>> SONIC_WAVE = TYPES.register("sonic_wave",
            () -> EntityType.Builder.<SonicWaveEntity>of(SonicWaveEntity::new, MobCategory.MISC)
                    .sized(0.25f, 0.25f).clientTrackingRange(6).updateInterval(2).build("sonic_wave"));

    public static final RegistryObject<EntityType<BlastArcEntity>> BLAST_ARC = TYPES.register("blast_arc",
            () -> EntityType.Builder.<BlastArcEntity>of(BlastArcEntity::new, MobCategory.MISC)
                    .sized(0.1f, 0.1f).clientTrackingRange(6).updateInterval(20).build("blast_arc"));

    public static final RegistryObject<EntityType<GrapplingHookEntity>> GRAPPLING_HOOK = TYPES.register("grappling_hook",
            () -> EntityType.Builder.<GrapplingHookEntity>of(GrapplingHookEntity::new, MobCategory.MISC)
                    .sized(0.25f, 0.25f).clientTrackingRange(8).updateInterval(1).build("grappling_hook"));

    private GadgetEntities() {}

    public static void register(IEventBus bus) {
        TYPES.register(bus);
    }
}

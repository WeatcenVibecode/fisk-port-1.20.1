package com.fiskmods.heroes.common.spell;

import com.fiskmods.heroes.FiskHeroesMod;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class SpellEntities {
    private static final DeferredRegister<EntityType<?>> TYPES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, FiskHeroesMod.MOD_ID);

    public static final RegistryObject<EntityType<SpellWhipEntity>> WHIP = TYPES.register("spell_whip",
            () -> EntityType.Builder.<SpellWhipEntity>of(SpellWhipEntity::new, MobCategory.MISC)
                    .sized(0.25f, 0.25f).clientTrackingRange(6).updateInterval(2).build("spell_whip"));
    public static final RegistryObject<EntityType<SpellWaveEntity>> WAVE = TYPES.register("spell_wave",
            () -> EntityType.Builder.<SpellWaveEntity>of(SpellWaveEntity::new, MobCategory.MISC)
                    .sized(0.1f, 0.1f).clientTrackingRange(6).updateInterval(100).build("spell_wave"));
    public static final RegistryObject<EntityType<EarthCrackEntity>> EARTH_CRACK = TYPES.register("earth_crack",
            () -> EntityType.Builder.<EarthCrackEntity>of(EarthCrackEntity::new, MobCategory.MISC)
                    .sized(0.1f, 0.1f).clientTrackingRange(6).updateInterval(20).build("earth_crack"));
    public static final RegistryObject<EntityType<SpellDuplicateEntity>> DUPLICATE = TYPES.register("spell_duplicate",
            () -> EntityType.Builder.<SpellDuplicateEntity>of(SpellDuplicateEntity::new, MobCategory.MISC)
                    .sized(0.6f, 1.8f).clientTrackingRange(8).updateInterval(2).build("spell_duplicate"));
    public static final RegistryObject<EntityType<IllusionDroneEntity>> DRONE = TYPES.register("illusion_drone",
            () -> EntityType.Builder.<IllusionDroneEntity>of(IllusionDroneEntity::new, MobCategory.MISC)
                    .sized(1.0f, 0.75f).clientTrackingRange(8).updateInterval(2).fireImmune().build("illusion_drone"));

    private SpellEntities() {}

    public static void register(IEventBus bus) {
        TYPES.register(bus);
        bus.addListener((EntityAttributeCreationEvent event) -> {
            event.put(DUPLICATE.get(), SpellDuplicateEntity.attributes().build());
            event.put(DRONE.get(), IllusionDroneEntity.attributes().build());
        });
    }
}

package com.fiskmods.heroes.common.bullet;

import com.fiskmods.heroes.FiskHeroesMod;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Original {@code TUTRIDIUM_POISON}: the suit's abilities do not answer while it lasts. */
public final class TutridiumPoison {
    private static final DeferredRegister<MobEffect> EFFECTS =
            DeferredRegister.create(ForgeRegistries.MOB_EFFECTS, FiskHeroesMod.MOD_ID);
    public static final RegistryObject<MobEffect> EFFECT = EFFECTS.register("tutridium_poison",
            () -> new MobEffect(MobEffectCategory.HARMFUL, 0x2AA198) {
            });

    private TutridiumPoison() {}

    public static void register(IEventBus modBus) {
        EFFECTS.register(modBus);
    }
}

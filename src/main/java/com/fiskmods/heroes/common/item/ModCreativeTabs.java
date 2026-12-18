package com.fiskmods.heroes.common.item;

import com.fiskmods.fisktag.SideModulesBootstrap;
import com.fiskmods.heroes.FiskHeroesMod;
import com.fiskmods.heroes.common.block.BlocksItemsModule;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroRegistry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

public final class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, FiskHeroesMod.MOD_ID);

    public static final RegistryObject<CreativeModeTab> FISK_HEROES_TAB = TABS.register("fiskheroes", () ->
            CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.fiskheroes"))
                    .icon(() -> {
                        Hero cap = HeroRegistry.get(new ResourceLocation(FiskHeroesMod.MOD_ID, "captain_america"));
                        return cap != null
                                ? SuperheroArmorItem.createSuitPiece(cap, EquipmentSlot.CHEST)
                                : new ItemStack(ModItems.SUPERHERO_CHESTPLATE.get());
                    })
                    .displayItems((params, output) -> {
                        for (Hero hero : HeroRegistry.getAll()) {
                            if (hero.isHidden()) continue;
                            for (EquipmentSlot slot : hero.getRequiredSlots()) {
                                output.accept(SuperheroArmorItem.createSuitPiece(hero, slot));
                            }
                        }
                        for (Item item : BlocksItemsModule.getAllItems()) {
                            output.accept(item);
                        }
                        for (Item item : SideModulesBootstrap.getAllItems()) {
                            output.accept(item);
                        }
                    })
                    .build()
    );

    private ModCreativeTabs() {}

    public static void register(IEventBus modBus) {
        TABS.register(modBus);
    }
}

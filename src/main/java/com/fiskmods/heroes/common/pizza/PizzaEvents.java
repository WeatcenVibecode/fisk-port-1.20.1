package com.fiskmods.heroes.common.pizza;

import com.fiskmods.heroes.FiskHeroesMod;
import com.fiskmods.heroes.common.block.BlocksItemsModule;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.monster.ZombifiedPiglin;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.SetItemCountFunction;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;
import net.minecraft.world.level.storage.loot.providers.number.UniformGenerator;
import net.minecraftforge.event.LootTableLoadEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Where the first tomato comes from: zombies now and then, and the pantry of village houses. */
@Mod.EventBusSubscriber(modid = FiskHeroesMod.MOD_ID)
public final class PizzaEvents {
    private PizzaEvents() {}

    @SubscribeEvent
    public static void onDrops(LivingDropsEvent event) {
        if (event.getEntity() instanceof Zombie zombie && !(zombie instanceof ZombifiedPiglin) && !zombie.isBaby()
                && event.isRecentlyHit()
                && zombie.getRandom().nextInt(200) - event.getLootingLevel() < 5) {
            event.getDrops().add(new ItemEntity(zombie.level(), zombie.getX(), zombie.getY(), zombie.getZ(),
                    new ItemStack(BlocksItemsModule.TOMATO.get())));
        }
    }

    private static LootItem.Builder<?> entry(ItemLike item, int max, int weight) {
        return (LootItem.Builder<?>) LootItem.lootTableItem(item).setWeight(weight)
                .apply(SetItemCountFunction.setCount(UniformGenerator.between(1, max)));
    }

    @SubscribeEvent
    public static void onLootTable(LootTableLoadEvent event) {
        String path = event.getName().getPath();
        // Original ModChestGen: now and then a game cartridge in dungeons and pyramids
        if (event.getName().getNamespace().equals("minecraft")
                && (path.equals("chests/simple_dungeon") || path.equals("chests/desert_pyramid"))) {
            var cartridge = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(
                    new net.minecraft.resources.ResourceLocation("fiskheroes", "gameboii_cartridge"));
            event.getTable().addPool(LootPool.lootPool().name("fiskheroes_cartridge").setRolls(ConstantValue.exactly(1))
                    .add(LootItem.lootTableItem(cartridge))
                    .add(LootItem.lootTableItem(Items.AIR).setWeight(path.endsWith("dungeon") ? 24 : 49))
                    .build());
        }
        // Original ModChestGen: tutridium in desert pyramids, weight 2 of the chest
        if (event.getName().getNamespace().equals("minecraft") && path.equals("chests/desert_pyramid")) {
            event.getTable().addPool(LootPool.lootPool().name("fiskheroes_tutridium").setRolls(ConstantValue.exactly(3))
                    .add(entry(BlocksItemsModule.TUTRIDIUM_GEM.get(), 2, 4))
                    .add(LootItem.lootTableItem(Items.AIR).setWeight(230))
                    .build());
            return;
        }
        if (!event.getName().getNamespace().equals("minecraft") || !path.startsWith("chests/village/village_")
                || !path.endsWith("_house")) {
            return;
        }
        // The original's pizzeria chest; its villager and his shop have no 1.20 counterpart here
        event.getTable().addPool(LootPool.lootPool().name("fiskheroes_pizzeria").setRolls(ConstantValue.exactly(2))
                .add(entry(BlocksItemsModule.TOMATO.get(), 2, 4))
                .add(entry(BlocksItemsModule.TOMATO_SEEDS.get(), 5, 6))
                .add(entry(BlocksItemsModule.PIZZA_DOUGH.get(), 3, 3))
                .add(entry(BlocksItemsModule.TOMATO_SAUCE.get(), 1, 2))
                .add(entry(Items.WHEAT, 3, 3))
                .add(LootItem.lootTableItem(Items.AIR).setWeight(10))
                .build());
    }
}

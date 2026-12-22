package com.fiskmods.heroes.common.tool;

import com.fiskmods.heroes.FiskHeroesMod;
import com.fiskmods.heroes.common.block.BlocksItemsModule;
import com.fiskmods.heroes.common.item.weapons.CapsShieldItem;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeTier;
import net.minecraftforge.event.AnvilUpdateEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

/**
 * Original {@code MATERIAL_TUTRIDIUM} and what only it can do: eternium and nexus stone bite back at other tools.
 * Also the anvil step that makes Captain America's shield electromagnetic.
 */
@Mod.EventBusSubscriber(modid = FiskHeroesMod.MOD_ID)
public final class Tutridium {
    public static final Tier TIER = new ForgeTier(3, 1652, 10.0f, 2.0f, 8, BlockTags.NEEDS_DIAMOND_TOOL,
            () -> Ingredient.of(BlocksItemsModule.TUTRIDIUM_GEM.get()));

    private Tutridium() {}

    private static boolean isProtected(Block block) {
        return List.of(BlocksItemsModule.ETERNIUM_ORE.get(), BlocksItemsModule.DEEPSLATE_ETERNIUM_ORE.get(),
                BlocksItemsModule.ETERNIUM_STONE.get(), BlocksItemsModule.ETERNIUM_BLOCK.get(),
                BlocksItemsModule.SUPERCHARGED_ETERNIUM.get(), BlocksItemsModule.NEXUS_BRICKS.get(),
                BlocksItemsModule.NEXUS_BRICK_STAIRS.get(), BlocksItemsModule.NEXUS_BRICK_SLAB.get(),
                BlocksItemsModule.NEXUS_SOIL.get()).contains(block);
    }

    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent event) {
        Player player = event.getPlayer();
        ItemStack held = player.getMainHandItem();
        if (player.getAbilities().instabuild || !isProtected(event.getState().getBlock())
                || held.is(BlocksItemsModule.TUTRIDIUM_PICKAXE.get()) || held.is(BlocksItemsModule.TUTRIDIUM_SHOVEL.get())) {
            return;
        }
        event.setCanceled(true);
        if (!(event.getLevel() instanceof ServerLevel level) || !(player instanceof ServerPlayer server)) {
            return;
        }
        BlockPos pos = event.getPos();
        Vec3 centre = Vec3.atCenterOf(pos);
        Vec3 away = server.position().subtract(centre);
        double distance = Math.max(0.5, away.length());
        server.setDeltaMovement(away.scale(1.0 / (distance * distance / 2.0)));
        server.hurtMarked = true;
        server.sendSystemMessage(Component.translatable("message.eternium.needTutridium." + (1 + level.random.nextInt(4)))
                .withStyle(ChatFormatting.RED));
        level.explode(null, centre.x, centre.y, centre.z, 2.0f, Level.ExplosionInteraction.NONE);
    }

    @SubscribeEvent
    public static void onAnvil(AnvilUpdateEvent event) {
        ItemStack shield = event.getLeft();
        if (shield.is(BlocksItemsModule.CAPTAIN_AMERICAS_SHIELD.get()) && !CapsShieldItem.isElectromagnetic(shield)
                && event.getRight().is(BlocksItemsModule.ELECTROMAGNET.get())) {
            ItemStack result = shield.copy();
            CapsShieldItem.setElectromagnetic(result, true);
            event.setOutput(result);
            event.setMaterialCost(1);
            event.setCost(30);
        }
    }
}

package com.fiskmods.heroes.common.quiver;

import com.fiskmods.heroes.FiskHeroesMod;
import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.item.weapons.QuiverItem;
import com.fiskmods.heroes.common.network.ModNetwork;
import com.fiskmods.heroes.common.network.SyncHeroDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

/**
 * The equipped quiver is the first one in the inventory (original {@code InventoryQuiver.locate}); what it holds is
 * told to everyone who sees the player, packed into one int: bit 31 for a quiver, bit 30 for an automatic one and
 * six bits of arrow count for each of the five slots.
 */
@Mod.EventBusSubscriber(modid = FiskHeroesMod.MOD_ID)
public final class QuiverSync {
    public static final String KEY = "fiskheroes:quiver_contents";

    private QuiverSync() {
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)
                || player.tickCount % 4 != 0) {
            return;
        }
        int packed = pack(player);
        HeroDataProvider.get(player).ifPresent(data -> {
            if (data.getInt(KEY) != packed) {
                data.set(KEY, packed, true);
                ModNetwork.sendToTrackingAndSelf(player, new SyncHeroDataPacket(player.getId(), data.popDirtyTag()));
            }
        });
    }

    private static int pack(ServerPlayer player) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.getItem() instanceof QuiverItem) {
                int packed = 1 << 31 | (QuiverItem.isAuto(stack) ? 1 << 30 : 0);
                List<ItemStack> slots = QuiverItem.getSlots(stack);
                for (int slot = 0; slot < slots.size(); slot++) {
                    packed |= Math.min(slots.get(slot).getCount(), 63) << slot * 6;
                }
                return packed;
            }
        }
        return 0;
    }
}

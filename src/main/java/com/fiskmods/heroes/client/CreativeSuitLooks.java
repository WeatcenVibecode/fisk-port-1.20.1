package com.fiskmods.heroes.client;

import com.fiskmods.heroes.FiskHeroesMod;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroRegistry;
import com.fiskmods.heroes.common.item.ModCreativeTabs;
import com.fiskmods.heroes.common.item.SuperheroArmorItem;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

/**
 * As the original: scrolling the wheel over a suit in the suits tab goes through its variants (skins), all four
 * pieces at once.
 */
@Mod.EventBusSubscriber(modid = FiskHeroesMod.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class CreativeSuitLooks {
    private CreativeSuitLooks() {}

    /** The suit piece under the pointer of the suits tab, or null. */
    private static Hero hovered(Slot slot) {
        if (slot == null || slot.container instanceof Inventory) {
            return null;
        }
        Hero hero = SuperheroArmorItem.getHero(slot.getItem());
        return hero != null && HeroRegistry.looks(hero).size() > 1 ? hero : null;
    }

    private static boolean suitsTab(CreativeModeInventoryScreen screen) {
        return screen.getMenu().items.size() > 0 && ModCreativeTabs.isSuitsTabOpen();
    }

    @SubscribeEvent
    public static void onScroll(ScreenEvent.MouseScrolled.Pre event) {
        if (!(event.getScreen() instanceof CreativeModeInventoryScreen screen) || !suitsTab(screen)) {
            return;
        }
        Slot slot = screen.getSlotUnderMouse();
        Hero hero = hovered(slot);
        if (hero == null || event.getScrollDelta() == 0) {
            return;
        }
        event.setCanceled(true);
        Hero look = ModCreativeTabs.cycleLook(hero, event.getScrollDelta() > 0 ? 1 : -1);
        replace(screen.getMenu().items, hero, look);
        // The visible slots too, without moving the list
        for (Slot shown : screen.getMenu().slots) {
            if (!(shown.container instanceof Inventory)) {
                ItemStack next = replacement(shown.getItem(), hero, look);
                if (next != null) {
                    shown.set(next);
                }
            }
        }
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.3f));
    }

    private static void replace(List<ItemStack> items, Hero hero, Hero look) {
        for (int i = 0; i < items.size(); i++) {
            ItemStack next = replacement(items.get(i), hero, look);
            if (next != null) {
                items.set(i, next);
            }
        }
    }

    private static ItemStack replacement(ItemStack stack, Hero hero, Hero look) {
        Hero worn = stack.getItem() instanceof SuperheroArmorItem ? SuperheroArmorItem.getHero(stack) : null;
        if (worn == null || worn.base() != hero.base()) {
            return null;
        }
        return SuperheroArmorItem.createSuitPiece(look, ((SuperheroArmorItem) stack.getItem()).getEquipmentSlot());
    }

    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent event) {
        if (!(Minecraft.getInstance().screen instanceof CreativeModeInventoryScreen screen) || !suitsTab(screen)) {
            return;
        }
        Slot slot = screen.getSlotUnderMouse();
        Hero hero = slot != null && slot.getItem() == event.getItemStack() ? hovered(slot) : null;
        if (hero != null) {
            List<Hero> looks = HeroRegistry.looks(hero);
            event.getToolTip().add(Component.translatable("tooltip.suit.cycleAlt")
                    .withStyle(ChatFormatting.DARK_AQUA, ChatFormatting.ITALIC)
                    .append(Component.literal(" (" + (looks.indexOf(hero) + 1) + "/" + looks.size() + ")")
                            .withStyle(ChatFormatting.AQUA)));
        }
    }
}

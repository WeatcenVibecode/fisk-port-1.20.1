package com.fiskmods.heroes.mixin.client;

import com.fiskmods.heroes.common.item.ModCreativeTabs;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.EffectRenderingInventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.CreativeModeTab;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Replaces the Fisk's Superheroes creative tab grid with the two-suits-per-row layout
 * separated by an empty center column. Search and other mods still see the normal item list.
 */
@Mixin(CreativeModeInventoryScreen.class)
public abstract class CreativeModeInventoryScreenMixin extends EffectRenderingInventoryScreen<CreativeModeInventoryScreen.ItemPickerMenu> {
    protected CreativeModeInventoryScreenMixin(CreativeModeInventoryScreen.ItemPickerMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Inject(method = "selectTab", at = @At("TAIL"))
    private void fiskheroes$layoutHeroesTab(CreativeModeTab tab, CallbackInfo ci) {
        ModCreativeTabs.setSuitsTabOpen(tab == ModCreativeTabs.FISK_HEROES_TAB.get());
        if (tab == ModCreativeTabs.FISK_HEROES_TAB.get()) {
            this.menu.items.clear();
            this.menu.items.addAll(ModCreativeTabs.buildSpacedDisplayItems());
            this.menu.scrollTo(0.0f);
        }
    }
}

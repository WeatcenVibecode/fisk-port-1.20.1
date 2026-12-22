package com.fiskmods.heroes.client.gui.fabricator;

import com.fiskmods.heroes.common.block.BlocksItemsModule;
import net.minecraft.client.gui.screens.MenuScreens;

/**
 * Client-only screen registration helper for Workstream 3 menus.
 */
public final class FabricatorClientScreens {
    private FabricatorClientScreens() {}

    public static void register() {
        MenuScreens.register(BlocksItemsModule.SUIT_FABRICATOR_MENU.get(), SuitFabricatorScreen::new);
        MenuScreens.register(BlocksItemsModule.DISPLAY_STAND_MENU.get(), DisplayStandScreen::new);
        MenuScreens.register(BlocksItemsModule.SUIT_ITERATOR_MENU.get(), com.fiskmods.heroes.client.gui.SuitIteratorScreen::new);
        MenuScreens.register(BlocksItemsModule.ALLOY_SMELTERY_MENU.get(), com.fiskmods.heroes.client.gui.AlloySmelteryScreen::new);
        MenuScreens.register(BlocksItemsModule.SUIT_AUGMENTOR_MENU.get(),
                com.fiskmods.heroes.client.gui.augmentor.SuitAugmentorScreen::new);
    }
}

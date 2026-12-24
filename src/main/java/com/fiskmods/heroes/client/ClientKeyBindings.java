package com.fiskmods.heroes.client;

import com.fiskmods.heroes.FiskHeroesMod;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid = FiskHeroesMod.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ClientKeyBindings {
    private static final String CATEGORY = "key.categories.fiskheroes";

    // Adapted from 1.7.10 FiskHeroes defaults: C -> Z (OptiFine Zoom / Save Hotbar), F -> R (1.20.1 Offhand Swap)
    public static final KeyMapping ABILITY_1 = create("key.suitAbility1", GLFW.GLFW_KEY_Z);
    public static final KeyMapping ABILITY_2 = create("key.suitAbility2", GLFW.GLFW_KEY_V);
    public static final KeyMapping ABILITY_3 = create("key.suitAbility3", GLFW.GLFW_KEY_B);
    public static final KeyMapping ABILITY_4 = create("key.suitAbility4", GLFW.GLFW_KEY_R);
    public static final KeyMapping ABILITY_5 = create("key.suitAbility5", GLFW.GLFW_KEY_G);
    /**
     * Dedicated "Aim" key for abilities bound to slot {@value #AIM_SLOT}. Default Y: free in vanilla 1.20.1 (X/C are the
     * hotbar load/save keys, F is the offhand swap) and not used by any other mapping of this mod.
     */
    public static final KeyMapping ABILITY_AIM = create("key.fiskheroes.aim", GLFW.GLFW_KEY_Y);
    public static final int AIM_SLOT = -1;
    public static final KeyMapping MASK_TOGGLE = create("key.openMask", GLFW.GLFW_KEY_RIGHT_SHIFT);
    public static final KeyMapping EQUIP_ITEM = create("key.equipItem", GLFW.GLFW_KEY_LEFT_ALT);
    public static final KeyMapping SPEED_UP = create("key.fiskheroes.speed_up", GLFW.GLFW_KEY_RIGHT_BRACKET);
    public static final KeyMapping SPEED_DOWN = create("key.fiskheroes.speed_down", GLFW.GLFW_KEY_LEFT_BRACKET);

    /** Opens the mod's recipe guide. */
    public static final KeyMapping RECIPE_GUIDE = create("key.fiskheroes.recipes", GLFW.GLFW_KEY_J);
    public static final KeyMapping[] ABILITY_KEYS = new KeyMapping[]{
            ABILITY_1, ABILITY_2, ABILITY_3, ABILITY_4, ABILITY_5
    };

    private ClientKeyBindings() {}

    private static KeyMapping create(String name, int keyCode) {
        return new KeyMapping(name, KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, keyCode, CATEGORY);
    }

    @SubscribeEvent
    public static void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(ABILITY_AIM);
        event.register(MASK_TOGGLE);
        event.register(RECIPE_GUIDE);
        event.register(EQUIP_ITEM);
        for (KeyMapping key : ABILITY_KEYS) {
            event.register(key);
        }
        event.register(SPEED_UP);
        event.register(SPEED_DOWN);
    }
}

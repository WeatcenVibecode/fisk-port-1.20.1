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

    public static final KeyMapping ABILITY_1 = create("key.fiskheroes.ability_1", GLFW.GLFW_KEY_R);
    public static final KeyMapping ABILITY_2 = create("key.fiskheroes.ability_2", GLFW.GLFW_KEY_F);
    public static final KeyMapping ABILITY_3 = create("key.fiskheroes.ability_3", GLFW.GLFW_KEY_G);
    public static final KeyMapping ABILITY_4 = create("key.fiskheroes.ability_4", GLFW.GLFW_KEY_V);
    public static final KeyMapping ABILITY_5 = create("key.fiskheroes.ability_5", GLFW.GLFW_KEY_C);
    public static final KeyMapping MASK_TOGGLE = create("key.fiskheroes.mask_toggle", GLFW.GLFW_KEY_M);
    public static final KeyMapping SPEED_UP = create("key.fiskheroes.speed_up", GLFW.GLFW_KEY_RIGHT_BRACKET);
    public static final KeyMapping SPEED_DOWN = create("key.fiskheroes.speed_down", GLFW.GLFW_KEY_LEFT_BRACKET);

    public static final KeyMapping[] ABILITY_KEYS = new KeyMapping[]{
            ABILITY_1, ABILITY_2, ABILITY_3, ABILITY_4, ABILITY_5
    };

    private ClientKeyBindings() {}

    private static KeyMapping create(String name, int keyCode) {
        return new KeyMapping(name, KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, keyCode, CATEGORY);
    }

    @SubscribeEvent
    public static void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
        for (KeyMapping key : ABILITY_KEYS) {
            event.register(key);
        }
        event.register(MASK_TOGGLE);
        event.register(SPEED_UP);
        event.register(SPEED_DOWN);
    }
}

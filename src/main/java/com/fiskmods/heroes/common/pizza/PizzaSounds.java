package com.fiskmods.heroes.common.pizza;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.common.util.ForgeSoundType;

public final class PizzaSounds {
    public static final SoundEvent DIG = of("block.pizza.dig");
    public static final SoundEvent STEP = of("block.pizza.step");
    public static final SoundEvent OPEN = of("block.pizzabox.open");
    public static final SoundEvent CLOSE = of("block.pizzabox.close");
    public static final ForgeSoundType PIZZA = new ForgeSoundType(1.0f, 1.0f, () -> DIG, () -> STEP, () -> DIG,
            () -> DIG, () -> STEP);

    private PizzaSounds() {}

    private static SoundEvent of(String name) {
        return SoundEvent.createVariableRangeEvent(new ResourceLocation("fiskheroes", name));
    }
}

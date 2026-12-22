package com.fiskmods.heroes.mixin;

import com.fiskmods.heroes.common.hero.modifier.RegenerationModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** Suit regeneration: food heals more often, both the saturated and the ordinary way. */
@Mixin(FoodData.class)
public abstract class FoodDataMixin {
    @ModifyConstant(method = "tick", constant = @Constant(intValue = 10, ordinal = 0))
    private int fiskheroes$saturatedRate(int rate, Player player) {
        return RegenerationModifier.healRate(player, rate);
    }

    @ModifyConstant(method = "tick", constant = @Constant(intValue = 80, ordinal = 0))
    private int fiskheroes$healRate(int rate, Player player) {
        return RegenerationModifier.healRate(player, rate);
    }
}

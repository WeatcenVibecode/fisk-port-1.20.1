package com.fiskmods.heroes.client;

import com.fiskmods.heroes.FiskHeroesMod;
import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.event.HeroEventHandler;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ComputeFovModifierEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Original {@code ClientRenderHandler.onFOVUpdate}: the speedster modifier does not widen the view by itself
 * (only the actual velocity does, by up to 0.5), otherwise the field of view would explode at high speed levels.
 */
@Mod.EventBusSubscriber(modid = FiskHeroesMod.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class SpeedsterFovHandler {
    private SpeedsterFovHandler() {}

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onFov(ComputeFovModifierEvent event) {
        Player player = event.getPlayer();
        AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        float walking = player.getAbilities().getWalkingSpeed();
        if (speed == null || walking == 0.0f || speed.getModifier(HeroEventHandler.SPEEDSTER_UUID) == null) {
            return;
        }
        AttributeModifier speedster = speed.getModifier(HeroEventHandler.SPEEDSTER_UUID);
        speed.removeModifier(speedster);
        double without = speed.getValue();
        speed.addTransientModifier(speedster);

        float fov = player.getAbilities().flying ? 1.1f : 1.0f;
        fov *= (float) ((without / walking + 1.0) / 2.0);

        int level = HeroDataProvider.get(player).map(d -> d.getInt("fiskheroes:speed")).orElse(0);
        double velocity = player.position().subtract(player.xo, player.yo, player.zo).length();
        double topSpeed = level < 1 ? 1.0 : Math.max(20.0f, level * 50.0f) * 50.0 / 60.0 / 60.0;
        fov += (float) (0.5 * Math.min(velocity / topSpeed, 1.0));

        if (player.isUsingItem() && player.getUseItem().is(Items.BOW)) {
            float draw = Math.min(player.getTicksUsingItem() / 20.0f, 1.0f);
            fov *= 1.0f - draw * draw * 0.15f;
        }
        event.setNewFovModifier(Float.isFinite(fov) ? fov : 1.0f);
    }
}

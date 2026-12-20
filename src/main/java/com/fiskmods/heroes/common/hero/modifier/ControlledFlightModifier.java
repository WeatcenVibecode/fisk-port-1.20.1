package com.fiskmods.heroes.common.hero.modifier;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.flight.ControlledFlightServer;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/** {@code fiskheroes:controlled_flight}: movement lives in {@code common.flight} and the {@code LivingEntity.travel} mixin. */
public class ControlledFlightModifier implements IHeroModifier {
    private final ResourceLocation id;

    public ControlledFlightModifier(ResourceLocation id) {
        this.id = id;
    }

    @Override
    public ResourceLocation getId() {
        return id;
    }

    @Override
    public void tick(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data) {
        if (entity instanceof ServerPlayer player) {
            ControlledFlightServer.tick(player, hero, entry, data);
        }
    }
}

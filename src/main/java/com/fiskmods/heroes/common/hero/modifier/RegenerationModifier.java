package com.fiskmods.heroes.common.hero.modifier;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;

public class RegenerationModifier implements IHeroModifier {
    private final ResourceLocation id;

    public RegenerationModifier(ResourceLocation id) {
        this.id = id;
    }

    @Override
    public ResourceLocation getId() {
        return id;
    }

    @Override
    public void tick(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data) {
        if (entity.level().isClientSide() || entity.getHealth() >= entity.getMaxHealth()) return;

        int factor = entry.getConfig().has("factor") ? Math.max(1, entry.getConfig().get("factor").getAsInt()) : 2;
        int interval = Math.max(5, 40 / factor);
        if (entity.tickCount % interval == 0) {
            entity.heal(1.0f);
        }
    }
}

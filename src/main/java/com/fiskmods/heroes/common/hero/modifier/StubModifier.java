package com.fiskmods.heroes.common.hero.modifier;

import net.minecraft.resources.ResourceLocation;

public class StubModifier implements IHeroModifier {
    private final ResourceLocation id;

    public StubModifier(ResourceLocation id) {
        this.id = id;
    }

    @Override
    public ResourceLocation getId() {
        return id;
    }

    @Override
    public boolean isImplemented() {
        return false;
    }
}

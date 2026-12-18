package com.fiskmods.heroes.common.hero;

import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import java.util.Collections;
import java.util.List;

public class Power {
    private final ResourceLocation id;
    private final String name;
    private final List<ModifierEntry> modifiers;
    private final List<JsonObject> hudElements;

    public Power(ResourceLocation id, String name, List<ModifierEntry> modifiers, List<JsonObject> hudElements) {
        this.id = id;
        this.name = name;
        this.modifiers = Collections.unmodifiableList(modifiers);
        this.hudElements = Collections.unmodifiableList(hudElements);
    }

    public ResourceLocation getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public List<ModifierEntry> getModifiers() {
        return modifiers;
    }

    public List<JsonObject> getHudElements() {
        return hudElements;
    }
}

package com.fiskmods.heroes.common.hero;

import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import javax.annotation.Nullable;
import java.util.Collections;
import java.util.List;

public class FabricatorNodeDefinition {
    private final ResourceLocation id;
    @Nullable
    private final ResourceLocation suit;
    private final List<String> requirements;
    private final JsonObject rawJson;

    public FabricatorNodeDefinition(ResourceLocation id, @Nullable ResourceLocation suit, List<String> requirements, JsonObject rawJson) {
        this.id = id;
        this.suit = suit;
        this.requirements = Collections.unmodifiableList(requirements);
        this.rawJson = rawJson;
    }

    public ResourceLocation getId() {
        return id;
    }

    @Nullable
    public ResourceLocation getSuit() {
        return suit;
    }

    public List<String> getRequirements() {
        return requirements;
    }

    public JsonObject getRawJson() {
        return rawJson;
    }
}

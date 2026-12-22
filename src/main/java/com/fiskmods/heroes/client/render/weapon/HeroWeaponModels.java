package com.fiskmods.heroes.client.render.weapon;

import com.fiskmods.heroes.FiskHeroesMod;
import com.fiskmods.heroes.client.model.TabulaModel;
import com.fiskmods.heroes.client.model.TabulaModelLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;

import javax.annotation.Nullable;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * The hero weapon models, converted from the original {@code client/model/item} classes into
 * {@code models/weapons/*.json} (Tabula's model.json layout). The top level cubes are the parts their
 * {@code render()} draws.
 */
final class HeroWeaponModels {
    private static final Map<String, TabulaModel.BakedTabulaModel> CACHE = new HashMap<>();

    private HeroWeaponModels() {}

    /** The model with every part back in its built pose, or null if it cannot be loaded. */
    @Nullable
    static TabulaModel.BakedTabulaModel get(String name) {
        TabulaModel.BakedTabulaModel model = CACHE.computeIfAbsent(name, HeroWeaponModels::load);
        if (model != null) {
            model.resetPoses();
        }
        return model;
    }

    @Nullable
    private static TabulaModel.BakedTabulaModel load(String name) {
        ResourceLocation location = new ResourceLocation(FiskHeroesMod.MOD_ID, "models/weapons/" + name + ".json");
        Resource resource = Minecraft.getInstance().getResourceManager().getResource(location).orElse(null);
        if (resource == null) {
            FiskHeroesMod.LOGGER.error("[FiskHeroes] Missing weapon model {}", location);
            return null;
        }
        try (InputStream in = resource.open()) {
            return TabulaModelLoader.parseModelJson(new String(in.readAllBytes(), StandardCharsets.UTF_8), null).bake();
        } catch (IOException | RuntimeException e) {
            FiskHeroesMod.LOGGER.error("[FiskHeroes] Failed to load weapon model {}", location, e);
            return null;
        }
    }

    static ModelPart part(TabulaModel.BakedTabulaModel model, String name) {
        ModelPart part = model.getPartsByName().get(name);
        if (part == null) {
            throw new IllegalStateException("Weapon model has no part " + name);
        }
        return part;
    }
}

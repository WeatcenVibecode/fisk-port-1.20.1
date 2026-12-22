package com.fiskmods.fisktag;

import com.fiskmods.fisktag.client.weapon.GlProxy;
import com.fiskmods.fisktag.client.weapon.WeaponEntity;
import com.fiskmods.fisktag.client.weapon.WeaponRenderer;
import com.fiskmods.fisktag.client.weapon.WeaponRenderers;
import com.fiskmods.fisktag.client.weapon.WeaponResources;
import com.fiskmods.heroes.client.pack.RenderPackLoader;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Every FiskTag weapon renderer script compiles, finds its model, beams and textures and runs in every view. */
class FiskTagWeaponRendererTest {
    private static final List<String> WEAPONS = List.of("automatic", "burst_rifle", "mortar", "pistols", "railgun", "rifle",
            "rocket_launcher", "scatter_blaster", "shotgun", "sniper", "tesla_gun");

    @BeforeAll
    static void loadPacks() {
        RenderPackLoader.LoadReport report = RenderPackLoader.loadFromClasspath();
        assertFalse(report.hasErrors(), () -> "RenderPackLoader errors: " + report.errors());
        FiskTagConfigRegistry.loadFromClasspath();
    }

    @Test
    void allWeaponRenderersLoadAndRender() throws IOException {
        for (String id : WEAPONS) {
            WeaponRenderer renderer = WeaponRenderers.load(id);
            assertNotNull(renderer.script().model(), id + " has no model");
            assertNotNull(renderer.script().model().definition, id + " model is not loaded");
            assertTexture(renderer, renderer.script().model().texture.baseKey);
            assertTexture(renderer, renderer.script().crosshair.texture.baseKey);
            for (WeaponResources.BeamProperty beam : renderer.script().beams()) {
                assertTrue(beam.isComplete(), id + " has an incomplete beam");
            }
            for (String view : List.of("EQUIPPED_FIRST_PERSON", "EQUIPPED", "INVENTORY", "ENTITY", "HUD")) {
                renderer.setup(new WeaponEntity(null, 0), GlProxy.NONE, view, 0.5f, 0.5f, false);
                assertFalse(renderer.hasFailed(), id + " failed to render " + view);
            }
            assertNotNull(FiskTagConfigRegistry.getWeapon(id), id + " has no definition");
        }
    }

    private static void assertTexture(WeaponRenderer renderer, String key) {
        ResourceLocation texture = renderer.texture(key);
        assertNotNull(texture, "Unknown texture key " + key);
        String path = "assets/" + texture.getNamespace() + "/" + texture.getPath();
        assertNotNull(FiskTagWeaponRendererTest.class.getClassLoader().getResource(path), "Missing texture " + path);
    }
}

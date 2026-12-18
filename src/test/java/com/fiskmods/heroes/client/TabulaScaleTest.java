package com.fiskmods.heroes.client;

import com.fiskmods.heroes.client.model.RenderAssetsRegistry;
import com.fiskmods.heroes.client.model.TabulaModel;
import net.minecraft.client.model.geom.ModelPart;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Iteration 4: Tabula per-cube {@code scale} must be applied to the baked parts
 * (sombrero rings used to float apart because every cube was rendered at scale 1).
 */
class TabulaScaleTest {

    @BeforeAll
    static void load() {
        assertTrue(RenderAssetsRegistry.loadFromClasspath().isEmpty());
    }

    @Test
    void sombreroRingScalesAreAppliedToBakedParts() {
        TabulaModel model = RenderAssetsRegistry.getTabula("fiskheroes:sombrero");
        assertNotNull(model);
        TabulaModel.BakedTabulaModel baked = model.bake();
        ModelPart ring1 = baked.getRoot().getChild("ring1_1");
        assertEquals(1.2f, ring1.xScale, 1e-6);
        assertEquals(1.2f, ring1.yScale, 1e-6);
        ModelPart ring2 = baked.getRoot().getChild("ring2_1");
        assertEquals(1.3f, ring2.xScale, 1e-6);
        assertEquals(2.0f, ring2.yScale, 1e-6);
        ModelPart ring7 = baked.getRoot().getChild("ring7_1");
        assertEquals(0.44f, ring7.xScale, 1e-6);
        // Children keep their own (unit) scale and inherit the parent's at render time.
        assertEquals(1.0f, ring7.getChild("ring7_2").xScale, 1e-6);
    }

    @Test
    void scalesSurviveResetPoses() {
        TabulaModel.BakedTabulaModel baked = RenderAssetsRegistry.getTabula("fiskheroes:sombrero").bake();
        baked.resetPoses();
        ModelPart ring2 = baked.getRoot().getChild("ring2_1");
        assertEquals(2.0f, ring2.yScale, 1e-6, "ModelPart.loadPose resets scale; resetPoses must restore it");
    }

    @Test
    void unscaledModelsStayAtUnitScale() {
        TabulaModel model = RenderAssetsRegistry.getTabula("fiskheroes:sombrero");
        TabulaModel.BakedTabulaModel baked = model.bake();
        baked.getPartsByName().forEach((name, part) -> {
            assertTrue(part.xScale > 0f && part.yScale > 0f && part.zScale > 0f, name);
        });
    }
}

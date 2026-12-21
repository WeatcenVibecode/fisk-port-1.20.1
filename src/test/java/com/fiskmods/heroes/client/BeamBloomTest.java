package com.fiskmods.heroes.client;

import com.fiskmods.heroes.client.model.BeamModelDefinition;
import com.fiskmods.heroes.client.render.LegacyBeamRenderer;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The beam definitions drive the 1:1 port of the original bloom layers and lightning strands. */
class BeamBloomTest {

    private static BeamModelDefinition load(String name) {
        String path = "/assets/fiskheroes/models/beams/" + name + ".json";
        try (InputStream in = BeamBloomTest.class.getResourceAsStream(path)) {
            return BeamModelDefinition.parse(new ResourceLocation("fiskheroes", name),
                    new String(in.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Test
    void layerStackFollowsOriginalFormula() {
        BeamModelDefinition.Aspect a = load("charged_beam").getAspects().get(0);
        LegacyBeamRenderer.Layer[] layers = LegacyBeamRenderer.layers(16, true, a.bloomStrength(), a.bloomSpread(),
                a.bloomDropoff(), a.bloomQuality(), a.hasCore());
        assertEquals(16, layers.length);
        assertEquals(0.85f / 16, layers[0].alpha(), 1e-6f);
        assertEquals(3.5 / 16, layers[0].size(), 1e-6);
        assertEquals(3.5 * 15 / 16, layers[14].size(), 1e-6);
        assertTrue(layers[15].core());
        assertEquals(1.0f, layers[15].alpha(), 0.0f);
    }

    @Test
    void corelessBeamDropsTheLastLayer() {
        BeamModelDefinition.Aspect a = load("mysterio_beam").getAspects().get(0);
        assertEquals(15, LegacyBeamRenderer.layers(16, true, a.bloomStrength(), a.bloomSpread(), a.bloomDropoff(),
                a.bloomQuality(), a.hasCore()).length);
    }

    @Test
    void mysterioBeamHasJaggedLightningStrands() {
        BeamModelDefinition def = load("mysterio_beam");
        assertEquals("LIGHTNING", def.getAspects().get(1).type());
        BeamModelDefinition.Extra x = def.getExtra(1);
        assertEquals(3, x.amount());
        assertEquals(4, x.segmentsMin());
        assertEquals(1.5, x.segmentSpacing(), 1e-9);
        assertEquals(1.5, x.intensity(), 1e-9);
        assertEquals(1.5f, x.bounds()[0], 0.0f);
    }
}

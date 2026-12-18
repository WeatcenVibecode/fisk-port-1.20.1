package com.fiskmods.heroes.client;

import com.fiskmods.heroes.client.model.BeamModelDefinition;
import com.fiskmods.heroes.client.render.BeamTrailRenderer;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Iteration 4 regression tests for VISUAL_REPORT.md bugs 1 and 2: the beam glow must stay thin
 * and must not saturate to white (additive layers stack), for every shipped beam model.
 */
public class BeamBloomTest {
    private static final float PIXEL = 1.0f / 16.0f;

    private static BeamModelDefinition load(String name) throws Exception {
        String path = "/assets/fiskheroes/models/beams/" + name + ".json";
        try (var in = BeamBloomTest.class.getResourceAsStream(path)) {
            assertNotNull(in, "missing " + path);
            return BeamModelDefinition.parse(new ResourceLocation("fiskheroes", name),
                    new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
    }

    @Test
    void repulsorBlastGlowIsThinAndNotSaturated() throws Exception {
        BeamModelDefinition.Aspect a = load("repulsor_blast").getAspects().get(0);
        float hw = 1.5f * PIXEL * 0.5f;
        List<BeamTrailRenderer.BloomShell> shells = BeamTrailRenderer.computeBloomShells(
                hw, hw, a.opacity(), a.bloomStrength(), a.bloomSpread(), a.bloomDropoff(), 1.0f);
        assertEquals(BeamTrailRenderer.BLOOM_SHELLS, shells.size());
        float outer = shells.get(shells.size() - 1).halfWidth();
        // Total beam thickness must stay well under a quarter block (it was ~0.8 blocks before).
        assertTrue(outer * 2 <= 0.35f, "repulsor beam too thick: " + outer * 2);
        assertTrue(outer <= hw + BeamTrailRenderer.MAX_GLOW_BLOCKS + 1e-4f);
        float sumAlpha = 0f;
        for (var s : shells) sumAlpha += s.alpha();
        assertTrue(sumAlpha <= 0.40f, "additive glow can saturate: " + sumAlpha);
    }

    @Test
    void everyShippedBeamModelStaysBoundedForAllSizes() throws Exception {
        for (String name : new String[]{"repulsor_blast", "charged_beam", "mysterio_beam", "heat_vision",
                "energy_projection", "cold_beam", "crab_cannon", "lightning_cast", "energy_discharge", "line"}) {
            BeamModelDefinition def = load(name);
            for (BeamModelDefinition.Aspect a : def.getAspects()) {
                for (float sizePx : new float[]{1.5f, 2.0f, 4.0f}) {
                    float hw = sizePx * PIXEL * 0.5f * 1.35f; // max pulse
                    float bs = a.bloomStrength() > 0 ? a.bloomStrength() : 0.8f;
                    float sp = a.bloomSpread() > 0 ? a.bloomSpread() : 3.0f;
                    float dr = a.bloomDropoff() > 0 ? a.bloomDropoff() : 1.0f;
                    var shells = BeamTrailRenderer.computeBloomShells(hw, hw, a.opacity(), bs, sp, dr,
                            a.bloomScaleToSize() ? sizePx : 1.0f);
                    float last = shells.get(shells.size() - 1).halfWidth();
                    assertTrue(last - hw <= BeamTrailRenderer.MAX_GLOW_BLOCKS + 1e-4f, name + " glow too wide");
                    float sum = 0;
                    for (var s : shells) sum += s.alpha();
                    assertTrue(sum <= 0.45f, name + " alpha " + sum);
                    for (var s : shells) assertTrue(s.alpha() > 0f);
                }
            }
        }
    }

    @Test
    void mysterioBeamHasNoCoreAndKeepsVisibleGlow() throws Exception {
        BeamModelDefinition.Aspect a = load("mysterio_beam").getAspects().get(0);
        assertFalse(a.hasCore());
        var shells = BeamTrailRenderer.computeBloomShells(0.05f, 0.05f, a.opacity(), a.bloomStrength(),
                a.bloomSpread(), a.bloomDropoff(), 1.0f);
        assertTrue(shells.get(0).alpha() >= 0.02f);
    }
}

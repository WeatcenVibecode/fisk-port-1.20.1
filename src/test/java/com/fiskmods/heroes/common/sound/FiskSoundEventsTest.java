package com.fiskmods.heroes.common.sound;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class FiskSoundEventsTest {
    @Test
    void resolvesKeySuitSoundEventsToExistingSoundsJsonEntries() throws Exception {
        JsonObject soundsJson;
        try (InputStream in = getClass().getClassLoader().getResourceAsStream("assets/fiskheroes/sounds.json")) {
            assertNotNull(in, "assets/fiskheroes/sounds.json must exist on classpath");
            soundsJson = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }

        String[] checks = {
                "fiskheroes:iron_man_mask_open",
                "fiskheroes:mk50_mask_open",
                "fiskheroes:mysterio_mask_open",
                "fiskheroes:mysterio_charged_beam_start",
                "fiskheroes:repulsor_blast"
        };
        for (String id : checks) {
            FiskSoundEvents.ResolvedSound resolved = FiskSoundEvents.resolve(id);
            assertNotNull(resolved.soundId(), "Failed to resolve " + id);
            assertTrue(resolved.fromEventDef(), "Expected event JSON definition for " + id);
            assertTrue(soundsJson.has(resolved.soundId().getPath()),
                    "Resolved key " + resolved.soundId() + " missing in sounds.json");
        }
    }
}

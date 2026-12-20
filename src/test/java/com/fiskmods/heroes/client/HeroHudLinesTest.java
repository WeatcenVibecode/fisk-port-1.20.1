package com.fiskmods.heroes.client;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HeroHudLinesTest {
    @SuppressWarnings("unchecked")
    @Test
    void identicalKeyLinesAreListedOnce() throws Exception {
        Method m = Class.forName("com.fiskmods.heroes.client.HeroHudOverlay").getDeclaredMethod("dedupeLines", List.class);
        m.setAccessible(true);
        List<String> out = (List<String>) m.invoke(null, List.of(
                "[Z] Charged Beam", "[V] Energy Projection", "[V] Energy Projection", "[B] Illusion Wheel"));
        assertEquals(List.of("[Z] Charged Beam", "[V] Energy Projection", "[B] Illusion Wheel"), out);
    }
}

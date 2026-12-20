package com.fiskmods.heroes.client;

import com.fiskmods.heroes.client.render.AdditiveVertexConsumer;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AdditiveVertexConsumerTest {
    @Test
    void premultiplyBakesAlphaIntoColour() {
        assertEquals(255, AdditiveVertexConsumer.premultiply(255, 255));
        assertEquals(0, AdditiveVertexConsumer.premultiply(255, 0));
        assertEquals(128, AdditiveVertexConsumer.premultiply(255, 128));
        assertEquals(51, AdditiveVertexConsumer.premultiply(102, 128), 1);
        // out-of-range alpha is clamped
        assertEquals(255, AdditiveVertexConsumer.premultiply(255, 999));
        assertEquals(0, AdditiveVertexConsumer.premultiply(255, -5));
    }
}

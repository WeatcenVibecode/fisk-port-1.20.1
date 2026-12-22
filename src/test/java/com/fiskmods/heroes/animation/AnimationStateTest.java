package com.fiskmods.heroes.animation;

import com.fiskmods.heroes.client.animation.AnimationState;
import com.fiskmods.heroes.common.animation.PlayerAnimation;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Timing of the ported 1.7.10 {@code AnimationState}. */
class AnimationStateTest {
    private static final class Wearer implements AnimationState.Wearer {
        boolean airborne = true;

        @Override
        public boolean allows(PlayerAnimation anim) {
            return anim != PlayerAnimation.SWING_DIVE || airborne;
        }

        @Override
        public float override(PlayerAnimation anim) {
            return -1.0f;
        }

        @Override
        public float multiplier(PlayerAnimation anim, float partialTick) {
            return 1.0f;
        }
    }

    @Test
    void finishedAnimationHandsOverToItsSuccessorWhichFadesWhenStopped() {
        Wearer wearer = new Wearer();
        AnimationState state = new AnimationState();
        state.add(PlayerAnimation.SWING_LEAP, 4, PlayerAnimation.SWING_DIVE, 5);
        for (int i = 0; i < 4; i++) {
            state.update(wearer);
            assertTrue(state.contains(PlayerAnimation.SWING_LEAP), "tick " + i);
        }
        state.update(wearer);
        assertFalse(state.contains(PlayerAnimation.SWING_LEAP));
        assertTrue(state.contains(PlayerAnimation.SWING_DIVE));

        for (int i = 0; i < 20; i++) {
            state.update(wearer);
        }
        AnimationState.Entry dive = state.iterator().next();
        assertEquals(1.0f, dive.timer(wearer, 1.0f), 1.0e-6f, "a persistent animation holds its pose");

        wearer.airborne = false;
        state.update(wearer);
        assertEquals(0.8f, dive.timer(wearer, 1.0f), 1.0e-6f, "and fades out after landing");
        for (int i = 0; i < 6; i++) {
            state.update(wearer);
        }
        assertTrue(state.isEmpty());
    }
}

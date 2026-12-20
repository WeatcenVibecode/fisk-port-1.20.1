package com.fiskmods.heroes.client.render;

import com.fiskmods.fsk.FskEvalContext;
import com.mojang.blaze3d.vertex.PoseStack;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BodyTransformHookTest {
    private static FskEvalContext.BodyOp rotate(float angle, float x, float y, float z) {
        return new FskEvalContext.BodyOp(FskEvalContext.BodyOp.Kind.ROTATE, x, y, z, angle, false);
    }

    private static FskEvalContext.BodyOp translate(float x, float y, float z, boolean firstPerson) {
        return new FskEvalContext.BodyOp(FskEvalContext.BodyOp.Kind.TRANSLATE, x, y, z, 0f, firstPerson);
    }

    @Test
    void directivesApplyInScriptOrderAndSkipFirstPersonOps() {
        PoseStack ps = new PoseStack();
        BodyTransformHook.applyOps(List.of(rotate(90f, 1, 0, 0), translate(0, 1, 0, false), translate(5, 5, 5, true)), 1.0f, ps);
        // M = R * T: the translation happens in the rotated frame, so +Y becomes +Z after a 90 degree turn about X
        Vector3f v = ps.last().pose().transformPosition(new Vector3f(0, 0, 0));
        assertEquals(0f, v.x, 1e-5f);
        assertEquals(0f, v.y, 1e-5f);
        assertEquals(1f, v.z, 1e-5f);
    }

    @Test
    void pivotShiftsRotationCentre() {
        PoseStack ps = new PoseStack();
        BodyTransformHook.applyOps(List.of(
                new FskEvalContext.BodyOp(FskEvalContext.BodyOp.Kind.PIVOT, 0, 1, 0, 0f, false),
                rotate(180f, 0, 0, 1)), 1.0f, ps);
        // rotating the origin 180 degrees about Z around a pivot at y = 1.8 lands it at y = 3.6
        Vector3f v = ps.last().pose().transformPosition(new Vector3f(0, 0, 0));
        assertEquals(3.6f, v.y, 1e-4f);
    }
}

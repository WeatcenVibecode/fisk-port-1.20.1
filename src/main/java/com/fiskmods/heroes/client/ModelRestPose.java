package com.fiskmods.heroes.client;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Puts back the part offsets that hero animations move and vanilla {@code setupAnim} never restores (original
 * {@code ModelHelper.setRotationAngles}, which reset them every frame). Without it an offset such as the hovering
 * legs adds up frame after frame, and it would stay on the model, which other wearers and players share.
 */
final class ModelRestPose {
    private static final Map<HumanoidModel<?>, float[]> REST = new WeakHashMap<>();

    private ModelRestPose() {}

    /** Call before a hero pose touches {@code model}; the first call records its untouched values. */
    static void remember(HumanoidModel<?> model) {
        REST.computeIfAbsent(model, m -> {
            ModelPart head = m.head, body = m.body;
            return new float[]{head.x, head.z, head.zRot, body.x, body.z, body.zRot, m.rightLeg.x, m.leftLeg.x};
        });
    }

    static void restore(HumanoidModel<?> model) {
        float[] rest = REST.get(model);
        if (rest == null) {
            return;
        }
        model.head.x = rest[0];
        model.head.z = rest[1];
        model.head.zRot = rest[2];
        model.body.x = rest[3];
        model.body.z = rest[4];
        model.body.zRot = rest[5];
        model.rightLeg.x = rest[6];
        model.leftLeg.x = rest[7];
        model.hat.x = rest[0];
        model.hat.z = rest[1];
        model.hat.zRot = rest[2];
    }
}

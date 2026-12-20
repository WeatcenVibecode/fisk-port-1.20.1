package com.fiskmods.fsk;

import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Mutable evaluation context for {@link FskScript} animations.
 * Stores scalar variables (inputs, temporaries, and bone parameters) and collects {@code out} transforms.
 */
public final class FskEvalContext {

    public static final class BoneTransform {
        public float posX;
        public float posY;
        public float posZ;
        public float rotX;
        public float rotY;
        public float rotZ;
        public float flexY;
        public float flexZ;

        public boolean isZero() {
            return posX == 0f && posY == 0f && posZ == 0f
                    && rotX == 0f && rotY == 0f && rotZ == 0f
                    && flexY == 0f && flexZ == 0f;
        }
    }

    public record RotateOp(float angleDeg, float axisX, float axisY, float axisZ) {}

    /**
     * One ordered {@code out} directive (original {@code BodyAnimation.listen}): {@code PIVOT} sets the pivot (x,y,z),
     * {@code ROTATE} turns by {@code angle} degrees around (x,y,z) about the pivot, {@code TRANSLATE} moves by (x,y,z).
     * {@code firstPerson} is the value of the script's {@code out "firstPerson"} flag when the directive ran.
     */
    public record BodyOp(Kind kind, float x, float y, float z, float angle, boolean firstPerson) {
        public enum Kind { PIVOT, ROTATE, TRANSLATE }
    }

    public static final class OutTransform {
        public boolean firstPerson;
        public float pivotX;
        public float pivotY;
        public float pivotZ;
        public float translateX;
        public float translateY;
        public float translateZ;
        public final List<RotateOp> rotations = new ArrayList<>();
        public final List<BodyOp> ops = new ArrayList<>();

        public void reset() {
            ops.clear();
            firstPerson = false;
            pivotX = pivotY = pivotZ = 0f;
            translateX = translateY = translateZ = 0f;
            rotations.clear();
        }
    }

    private final Map<String, Double> variables = new HashMap<>();
    private final OutTransform out = new OutTransform();

    public void reset() {
        variables.clear();
        out.reset();
    }

    public double get(String name) {
        return variables.getOrDefault(name, 0.0);
    }

    public void set(String name, double value) {
        if (Double.isNaN(value) || Double.isInfinite(value)) {
            value = 0.0;
        }
        variables.put(name, value);
    }

    public boolean has(String name) {
        return variables.containsKey(name);
    }

    public Map<String, Double> getVariables() {
        return Collections.unmodifiableMap(variables);
    }

    public OutTransform getOut() {
        return out;
    }

    /**
     * Extracts all bone transforms whose variables were written/present in this context.
     * Supports standard humanoid bones ({@code head}, {@code body}, {@code rightArm}, {@code leftArm},
     * {@code rightLeg}, {@code leftLeg}), wing bones ({@code right}, {@code left}), and arbitrary Tabula cube names.
     */
    public Map<String, BoneTransform> extractBoneTransforms() {
        Map<String, BoneTransform> bones = new LinkedHashMap<>();
        for (Map.Entry<String, Double> entry : variables.entrySet()) {
            String key = entry.getKey();
            int idx = key.lastIndexOf('_');
            if (idx <= 0 || idx >= key.length() - 1) {
                continue;
            }
            String prop = key.substring(idx + 1);
            String bone = key.substring(0, idx);
            float val = entry.getValue().floatValue();
            BoneTransform bt = switch (prop) {
                case "posX", "posY", "posZ", "rotX", "rotY", "rotZ", "flexY", "flexZ" ->
                        bones.computeIfAbsent(bone, k -> new BoneTransform());
                default -> null;
            };
            if (bt == null) {
                continue;
            }
            switch (prop) {
                case "posX" -> bt.posX = val;
                case "posY" -> bt.posY = val;
                case "posZ" -> bt.posZ = val;
                case "rotX" -> bt.rotX = val;
                case "rotY" -> bt.rotY = val;
                case "rotZ" -> bt.rotZ = val;
                case "flexY" -> bt.flexY = val;
                case "flexZ" -> bt.flexZ = val;
            }
        }
        return bones;
    }
}

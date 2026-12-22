package com.fiskmods.fisktag.client.weapon;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.joml.Vector4f;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Where each shooter's gun muzzle was last drawn. Shots start there; the original's fixed offsets do not meet its own
 * models, so they are only used for a shooter that has not been drawn.
 */
final class WeaponMuzzle {
    private record Drawn(Vec3 offset, boolean firstPerson, long time) {}

    private static final Map<LivingEntity, Drawn> DRAWN = new WeakHashMap<>();
    /** Vertical scale of the world's projection, to carry a point of the hand's narrower one over. */
    static float worldProjection;

    private WeaponMuzzle() {}

    /** The model has just been drawn with {@code pose}, in view space. */
    static void drawn(LivingEntity entity, PoseStack pose, ModelPart root, boolean firstPerson) {
        Vector3f tip = tip(root);
        Minecraft mc = Minecraft.getInstance();
        if (tip == null || mc.level == null) {
            return;
        }
        Vector4f view = pose.last().pose().transform(new Vector4f(tip, 1.0f));
        float k = firstPerson && worldProjection > 0 ? RenderSystem.getProjectionMatrix().m11() / worldProjection : 1.0f;
        Camera camera = mc.gameRenderer.getMainCamera();
        Vec3 world = camera.getPosition()
                .add(new Vec3(camera.getLeftVector()).scale(-view.x() * k))
                .add(new Vec3(camera.getUpVector()).scale(view.y() * k))
                .add(new Vec3(camera.getLookVector()).scale(-view.z()));
        DRAWN.put(entity, new Drawn(world.subtract(entity.getPosition(mc.getFrameTime())), firstPerson,
                mc.level.getGameTime()));
    }

    @Nullable
    static Vec3 of(LivingEntity entity, boolean firstPerson) {
        Drawn drawn = DRAWN.get(entity);
        if (drawn == null || drawn.firstPerson != firstPerson || entity.level().getGameTime() - drawn.time > 3) {
            return null;
        }
        return entity.position().add(drawn.offset);
    }

    /** The middle of the model's foremost face: guns point towards -Z. */
    @Nullable
    private static Vector3f tip(ModelPart root) {
        List<Vector3f> corners = new ArrayList<>();
        root.visit(new PoseStack(), (last, path, index, cube) -> {
            for (int i = 0; i < 8; i++) {
                Vector4f p = last.pose().transform(new Vector4f(((i & 1) == 0 ? cube.minX : cube.maxX) / 16.0f,
                        ((i & 2) == 0 ? cube.minY : cube.maxY) / 16.0f, ((i & 4) == 0 ? cube.minZ : cube.maxZ) / 16.0f, 1.0f));
                corners.add(new Vector3f(p.x(), p.y(), p.z()));
            }
        });
        float front = Float.MAX_VALUE;
        for (Vector3f corner : corners) {
            front = Math.min(front, corner.z());
        }
        Vector3f sum = new Vector3f();
        int count = 0;
        for (Vector3f corner : corners) {
            if (corner.z() < front + 0.0625f) {
                sum.add(corner);
                count++;
            }
        }
        return count == 0 ? null : sum.div(count);
    }
}

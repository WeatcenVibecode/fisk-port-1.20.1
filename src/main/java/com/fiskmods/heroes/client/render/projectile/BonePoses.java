package com.fiskmods.heroes.client.render.projectile;

import com.fiskmods.heroes.FiskHeroesMod;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import javax.annotation.Nullable;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Where the body parts of drawn wearers are in the world, so that shots can leave from a hand in third person (the original
 * reconstructed this with its {@code Mocap} helper). Taken while the suit is drawn, so it follows flight and aim poses.
 */
@Mod.EventBusSubscriber(modid = FiskHeroesMod.MOD_ID, value = Dist.CLIENT)
public final class BonePoses {
    /** Each matrix maps the part's local space (in blocks) to world offsets from the wearer's position. */
    private record Pose(Matrix4f head, Matrix4f body, Matrix4f rightArm, Matrix4f leftArm) {
    }

    private static final Map<LivingEntity, Pose> POSES = new WeakHashMap<>();
    private static Matrix4f view;

    private BonePoses() {
    }

    @SubscribeEvent
    public static void onStage(RenderLevelStageEvent event) {
        // Entities are drawn between these two stages; outside them a model is in a menu, not in the world
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_SOLID_BLOCKS) {
            view = new Matrix4f(event.getPoseStack().last().pose());
        } else if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            view = null;
        }
    }

    public static void capture(LivingEntity entity, HumanoidModel<?> model, PoseStack poseStack, float partialTick) {
        if (view == null) {
            return;
        }
        Vec3 camera = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        Vec3 offset = camera.subtract(entity.getPosition(partialTick));
        Matrix4f toEntity = new Matrix4f().translation((float) offset.x, (float) offset.y, (float) offset.z)
                .mul(new Matrix4f(view).invert()).mul(poseStack.last().pose());
        POSES.put(entity, new Pose(part(toEntity, model.head), part(toEntity, model.body), part(toEntity, model.rightArm),
                part(toEntity, model.leftArm)));
    }

    private static Matrix4f part(Matrix4f base, ModelPart part) {
        PoseStack stack = new PoseStack();
        part.translateAndRotate(stack);
        return new Matrix4f(base).mul(stack.last().pose());
    }

    /**
     * @param offset original pixel offset in the space of the part
     * @return the point in the world, or null if the wearer has not been drawn yet
     */
    @Nullable
    public static Vec3 attachment(LivingEntity entity, String bone, double[] offset, float partialTick) {
        Pose pose = POSES.get(entity);
        if (pose == null) {
            return null;
        }
        Matrix4f matrix = switch (bone) {
            case "head" -> pose.head;
            case "leftArm" -> pose.leftArm;
            case "body" -> pose.body;
            default -> pose.rightArm;
        };
        Vector3f p = matrix.transformPosition(new Vector3f((float) offset[0], (float) offset[1], (float) offset[2]).div(16.0f));
        return entity.getPosition(partialTick).add(p.x, p.y, p.z);
    }

    /** Fallback for a wearer that is not on screen: beside the chest, level with the eyes. */
    public static Vec3 estimate(LivingEntity entity, String bone) {
        float side = "leftArm".equals(bone) ? 0.35f : "rightArm".equals(bone) ? -0.35f : 0.0f;
        return new Vec3(side, entity.getEyeHeight() - 0.25, 0.3)
                .yRot(-entity.yBodyRot * Mth.DEG_TO_RAD).add(entity.position());
    }
}

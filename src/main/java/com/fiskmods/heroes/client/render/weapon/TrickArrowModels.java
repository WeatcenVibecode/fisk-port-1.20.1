package com.fiskmods.heroes.client.render.weapon;

import com.fiskmods.heroes.FiskHeroesMod;
import com.fiskmods.heroes.client.model.TabulaModel;
import com.fiskmods.heroes.common.projectile.TrickArrowType;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.registries.ForgeRegistries;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import javax.annotation.Nullable;
import java.util.Random;

/**
 * The original {@code ArrowRenderer}s: the archer's thin arrow with whatever the trick is stuck on it. The arrow
 * points down its own -y axis.
 */
public final class TrickArrowModels {
    private static final String[] PARTS = {"arrowHeadBase", "featherMain2", "featherMain1", "featherMain3", "stick"};
    private static final float[][] SCALES = {{0.3f, 0.4f, 0.15f}, {0.2f, 0.5f, 0.2f}, {0.2f, 0.5f, 0.2f},
            {0.2f, 0.5f, 0.2f}, {0.3f, 1, 0.3f}};

    private static ModelPart glove;
    private static ModelPart pellet;
    private static ModelPart knot;

    private TrickArrowModels() {}

    /**
     * @param shooter whose suit paints the arrow, if it does
     * @param age     in ticks, for the arrows that move
     */
    public static void render(PoseStack pose, MultiBufferSource buffers, int light, TrickArrowType type,
                              @Nullable LivingEntity shooter, float age, ItemStack cargo) {
        if (type == TrickArrowType.TRIPLE || type == TrickArrowType.TRIPLE_EXPLOSIVE) {
            TrickArrowType each = type == TrickArrowType.TRIPLE ? TrickArrowType.NORMAL : TrickArrowType.EXPLOSIVE;
            for (int i = -1; i <= 1; i++) {
                pose.pushPose();
                pose.translate(-0.01 + (i == 0 ? 0 : i * 0.03), 0, 0);
                pose.mulPose(Axis.ZP.rotationDegrees(i * 3.5f));
                pose.mulPose(Axis.XP.rotationDegrees(i * 2));
                render(pose, buffers, light, each, shooter, age, cargo);
                pose.popPose();
            }
            return;
        }
        pose.pushPose();
        String tip = switch (type) {
            case VIBRANIUM -> "vibranium";
            case KRYPTONITE -> "tutridium";
            case BLAZE -> "blaze";
            default -> null;
        };
        boolean head = tip == null && type != TrickArrowType.TORCH && type != TrickArrowType.EMP
                && type != TrickArrowType.DETONATOR;
        if (type == TrickArrowType.GLITCH) {
            // Now and then it falls apart into copies of itself
            Random random = new Random(-28964355487L + (long) age * 100000L);
            if (random.nextFloat() >= 0.75f) {
                for (int i = random.nextInt(3) + 2; i > 0; i--) {
                    pose.pushPose();
                    pose.translate((random.nextFloat() * 2 - 1) * 0.2f, 0, (random.nextFloat() * 2 - 1) * 0.2f);
                    arrow(pose, buffers, light, shooter, true);
                    pose.popPose();
                }
                pose.popPose();
                return;
            }
        }
        arrow(pose, buffers, light, shooter, head);
        if (tip != null) {
            head(pose, buffers, type == TrickArrowType.BLAZE ? LightTexture.FULL_BRIGHT : light,
                    texture("textures/models/arrow_head_" + tip + ".png"));
        }
        switch (type) {
            case EXPLOSIVE -> sticks(pose, buffers, light, 0.1f);
            case GRAPPLE -> {
                pose.scale(0.2f, 0.2f, 0.2f);
                pose.mulPose(Axis.ZP.rotationDegrees(180));
                pose.translate(0, 2.1, 0);
                block(pose, buffers, light, Blocks.STICKY_PISTON);
            }
            case CARROT -> {
                pose.translate(-0.03, -0.8, -0.013);
                pose.scale(0.3f, 0.3f, 0.3f);
                pose.mulPose(Axis.ZP.rotationDegrees(205));
                pose.mulPose(Axis.XP.rotationDegrees(180));
                pose.mulPose(Axis.YP.rotationDegrees(-50));
                item(pose, buffers, light, new ItemStack(Items.CARROT));
            }
            case FIREWORK -> {
                flip(pose);
                pose.translate(0.23, 0.5, 0.0125);
                tilt(pose, 0.4f);
                item(pose, buffers, light, new ItemStack(Items.FIREWORK_ROCKET));
            }
            case VIAL -> {
                pose.scale(0.3f, 0.3f, 0.3f);
                pose.mulPose(Axis.ZP.rotationDegrees(180));
                pose.mulPose(Axis.XP.rotationDegrees(180));
                pose.translate(0.58, -2.3, 0.035);
                pose.mulPose(Axis.ZP.rotationDegrees(-335));
                pose.mulPose(Axis.YP.rotationDegrees(-50));
                item(pose, buffers, light, cargo.isEmpty() ? new ItemStack(Items.SPLASH_POTION) : cargo);
            }
            case CACTUS -> {
                pose.scale(0.2f, 0.2f, 0.2f);
                pose.mulPose(Axis.ZP.rotationDegrees(180));
                pose.translate(0, 1.4, 0);
                for (int i = 0; i < 2; i++) {
                    pose.translate(0, 1, 0);
                    block(pose, buffers, light, Blocks.CACTUS);
                }
            }
            case BOXING_GLOVE -> {
                pose.mulPose(Axis.YP.rotationDegrees(90));
                pose.scale(0.75f, 0.75f, 0.75f);
                pose.translate(0, -0.5, 0);
                glove().render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(skin(shooter).texture())), light,
                        OverlayTexture.NO_OVERLAY);
            }
            case EXCESSIVE -> {
                pose.translate(0.0625, 0.55, 0.0125);
                flip(pose);
                pose.translate(0.1125, 0.59, 0.01);
                pose.mulPose(Axis.ZP.rotationDegrees(-380));
                pose.mulPose(Axis.YP.rotationDegrees(-50));
                pose.scale(0.5f, 0.5f, 0.5f);
                item(pose, buffers, light, new ItemStack(Items.GOLDEN_SWORD));
            }
            case GROSS -> {
                flip(pose);
                for (int i = 0; i < 5; i++) {
                    pose.pushPose();
                    pose.mulPose(Axis.YP.rotationDegrees(i * i * 137));
                    pose.scale(1, 1, 1.5f);
                    pose.translate(0.1125, 0.4 - i * 0.06, 0.01);
                    tilt(pose, 0.21f);
                    item(pose, buffers, light, new ItemStack(Items.NETHER_WART));
                    pose.popPose();
                }
            }
            case FIRE, FIREBALL -> ball(pose, buffers, light, Items.FIRE_CHARGE.getDefaultInstance());
            case SLIME -> ball(pose, buffers, light, Items.SLIME_BALL.getDefaultInstance());
            case ENDER_PEARL -> ball(pose, buffers, light, Items.ENDER_PEARL.getDefaultInstance());
            case PUFFERFISH, EXPLOSIVE_PUFFERFISH -> {
                pose.pushPose();
                pose.scale(1, 1, 2);
                ball(pose, buffers, light, Items.PUFFERFISH.getDefaultInstance());
                pose.popPose();
                if (type == TrickArrowType.EXPLOSIVE_PUFFERFISH) {
                    sticks(pose, buffers, light, 0.1f);
                }
            }
            case TORCH, EMP -> {
                pose.scale(0.6f, 0.6f, 0.6f);
                pose.mulPose(Axis.ZP.rotationDegrees(180));
                pose.translate(0, 1, 0);
                block(pose, buffers, light, type == TrickArrowType.TORCH ? Blocks.TORCH : Blocks.REDSTONE_TORCH);
            }
            case DETONATOR -> {
                sticks(pose, buffers, light, 0.1f);
                pose.scale(0.75f, 0.75f, 0.75f);
                pose.translate(0, -1, 0);
                com.fiskmods.heroes.client.gadget.GrapplingHookRenderer.renderHead(pose, buffers, light);
            }
            case SMOKE -> {
                pose.scale(0.25f, 0.25f, 0.25f);
                pose.translate(0, -0.8, 0);
                pose.mulPose(Axis.ZP.rotationDegrees(90));
                pose.mulPose(Axis.XP.rotationDegrees(90));
                pellet().render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(
                        texture("textures/models/smoke_pellet.png"))), light, OverlayTexture.NO_OVERLAY);
            }
            case VINE -> {
                pose.scale(0.25f, 0.25f, 0.25f);
                pose.translate(0, -1, 0);
                VertexConsumer buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(
                        texture("textures/models/vine_knot.png")));
                for (int i = 0; i < 2; i++) {
                    pose.translate(0, -0.5, 0);
                    knot().render(pose, buffer, light, OverlayTexture.NO_OVERLAY);
                }
            }
            case PHANTOM -> {
                pose.translate(0, -0.625, 0);
                pose.scale(0.1f, 0.1f, 0.1f);
                pose.mulPose(Axis.ZP.rotationDegrees(90));
                Block matter = ForgeRegistries.BLOCKS.getValue(
                        new ResourceLocation(FiskHeroesMod.MOD_ID, "unstable_quantum_matter"));
                for (int i = 0; i < 3; i++) {
                    pose.translate(1, 0, 0);
                    block(pose, buffers, light, matter);
                }
                pose.translate(-1, 0, 0);
                rings(pose, buffers, age);
            }
            default -> {}
        }
        pose.popPose();
    }

    private static ResourceLocation texture(String path) {
        return new ResourceLocation(FiskHeroesMod.MOD_ID, path);
    }

    private static HeroLivery skin(@Nullable LivingEntity shooter) {
        return HeroLivery.of(shooter, "ARROW", new HeroLivery(texture("textures/heroes/arrow/arrow.png"), null));
    }

    @Nullable
    private static TabulaModel.BakedTabulaModel model() {
        TabulaModel.BakedTabulaModel model = HeroWeaponModels.get("arrow");
        if (model != null) {
            for (int i = 0; i < PARTS.length; i++) {
                ModelPart part = HeroWeaponModels.part(model, PARTS[i]);
                part.xScale = SCALES[i][0];
                part.yScale = SCALES[i][1];
                part.zScale = SCALES[i][2];
            }
        }
        return model;
    }

    private static void arrow(PoseStack pose, MultiBufferSource buffers, int light, @Nullable LivingEntity shooter,
                              boolean head) {
        TabulaModel.BakedTabulaModel model = model();
        if (model == null) {
            return;
        }
        HeroLivery skin = skin(shooter);
        VertexConsumer buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(skin.texture()));
        for (int i = head ? 0 : 1; i < PARTS.length; i++) {
            HeroWeaponModels.part(model, PARTS[i]).render(pose, buffer, light, OverlayTexture.NO_OVERLAY);
        }
        if (skin.lights() != null) {
            VertexConsumer lights = buffers.getBuffer(RenderType.entityTranslucentEmissive(skin.lights()));
            for (int i = head ? 0 : 1; i < PARTS.length; i++) {
                HeroWeaponModels.part(model, PARTS[i]).render(pose, lights, LightTexture.FULL_BRIGHT,
                        OverlayTexture.NO_OVERLAY);
            }
        }
    }

    private static void head(PoseStack pose, MultiBufferSource buffers, int light, ResourceLocation texture) {
        TabulaModel.BakedTabulaModel model = model();
        if (model != null) {
            HeroWeaponModels.part(model, PARTS[0]).render(pose,
                    buffers.getBuffer(RenderType.entityCutoutNoCull(texture)), light, OverlayTexture.NO_OVERLAY);
        }
    }

    private static void flip(PoseStack pose) {
        pose.mulPose(Axis.XP.rotationDegrees(180));
        pose.mulPose(Axis.YP.rotationDegrees(180));
    }

    private static void tilt(PoseStack pose, float scale) {
        pose.mulPose(Axis.ZP.rotationDegrees(-335));
        pose.mulPose(Axis.YP.rotationDegrees(-50));
        pose.scale(scale, scale, scale);
    }

    private static void ball(PoseStack pose, MultiBufferSource buffers, int light, ItemStack stack) {
        pose.pushPose();
        flip(pose);
        pose.translate(0.1125, 0.59, 0.01);
        tilt(pose, 0.21f);
        item(pose, buffers, light, stack);
        pose.popPose();
    }

    /** The three sticks of dynamite of the explosive arrows. */
    private static void sticks(PoseStack pose, MultiBufferSource buffers, int light, float scale) {
        pose.pushPose();
        pose.scale(scale, scale, scale);
        pose.mulPose(Axis.ZP.rotationDegrees(90));
        for (int i = 0; i < 3; i++) {
            pose.translate(-1, 0, 0);
            block(pose, buffers, light, Blocks.TNT);
        }
        pose.popPose();
    }

    /** A flat item as 1.7.10's {@code ItemRenderer.renderItem} laid it out. */
    private static void item(PoseStack pose, MultiBufferSource buffers, int light, ItemStack stack) {
        pose.pushPose();
        com.fiskmods.fisktag.client.weapon.WeaponItemRenderer.legacyEquipped(pose, false);
        pose.translate(0.5, 0.5, -1 / 32.0);
        Minecraft mc = Minecraft.getInstance();
        mc.getItemRenderer().renderStatic(stack, ItemDisplayContext.NONE, light, OverlayTexture.NO_OVERLAY, pose,
                buffers, mc.level, 0);
        pose.popPose();
    }

    private static void block(PoseStack pose, MultiBufferSource buffers, int light, @Nullable Block block) {
        if (block == null) {
            return;
        }
        pose.pushPose();
        pose.translate(-0.5, -0.5, -0.5);
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(block.defaultBlockState(), pose, buffers, light,
                OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }

    /** The three spinning rings of the phantom arrow. */
    private static void rings(PoseStack pose, MultiBufferSource buffers, float age) {
        float offset = age * 2;
        float range = (5 + (1 - Mth.sin(age / 10))) / 6;
        int red = 54 + (int) (Mth.sin(age / 10) * 25);
        VertexConsumer lines = buffers.getBuffer(RenderType.lines());
        Matrix4f matrix = pose.last().pose();
        for (int i = 0; i < 3; i++) {
            Vector3f before = null;
            for (int j = 0; j <= 36; j++) {
                float turn = (i * 120 + offset) * Mth.DEG_TO_RAD;
                Vector3f at = new Vector3f(0, range, 0).rotateX(-(j * 10 + offset) * Mth.DEG_TO_RAD).rotateY(-turn)
                        .rotateZ(-turn);
                if (before != null) {
                    Vector3f normal = new Vector3f(at).sub(before).normalize();
                    pose.last().normal().transform(normal);
                    for (Vector3f point : new Vector3f[]{before, at}) {
                        lines.vertex(matrix, point.x, point.y, point.z).color(red, 84, 181, 255)
                                .normal(normal.x, normal.y, normal.z).endVertex();
                    }
                }
                before = at;
            }
        }
    }

    private static ModelPart knot() {
        if (knot == null) {
            knot = Minecraft.getInstance().getEntityModels().bakeLayer(ModelLayers.LEASH_KNOT);
        }
        return knot;
    }

    private static ModelPart pellet() {
        if (pellet == null) {
            pellet = com.fiskmods.heroes.client.gadget.GadgetRenderer.pellet();
        }
        return pellet;
    }

    /** The original {@code ModelBoxingGlove}. */
    private static ModelPart glove() {
        if (glove == null) {
            MeshDefinition mesh = new MeshDefinition();
            PartDefinition shape1 = part(mesh.getRoot(), "shape1", 50, 9, 0, 0, 0, -1.5f, -3, -2, 3, 3, 4, 0, 0, 0);
            PartDefinition shape2 = part(shape1, "shape2", 46, 0, 0, -3, 0, -2, -4, -2.5f, 4, 4, 5, 0, 0, 0);
            PartDefinition shape6 = part(shape2, "shape6", 46, 9, -1, 0, -1.5f, -1, -2, -1, 2, 2, 2,
                    (float) (Math.PI * 2 / 9), (float) (Math.PI / 9), (float) (-Math.PI / 9));
            part(shape6, "shape7", 43, 0, 0, -2, -1, -1, -3, 0, 2, 3, 2, (float) (-Math.PI / 4), 0, 0);
            PartDefinition shape3 = part(shape2, "shape3", 50, 16, 2, -4, 0, -2, -2, -2.5f, 2, 2, 5, 0, 0,
                    (float) (-Math.PI * 2 / 9));
            PartDefinition shape4 = part(shape3, "shape4", 43, 13, 0, -2, 0, -1, -2, -2.5f, 1, 2, 5, 0, 0,
                    (float) (-Math.PI / 4));
            part(shape4, "shape5", 50, 23, 0, -2, 0, -2, -2, -2.5f, 2, 2, 5, 0, 0, -0.80285144f);
            glove = LayerDefinition.create(mesh, 64, 32).bakeRoot();
        }
        return glove;
    }

    private static PartDefinition part(PartDefinition parent, String name, int u, int v, float x, float y, float z,
                                       float bx, float by, float bz, int w, int h, int d, float rx, float ry, float rz) {
        return parent.addOrReplaceChild(name, CubeListBuilder.create().texOffs(u, v).addBox(bx, by, bz, w, h, d),
                PartPose.offsetAndRotation(x, y, z, rx, ry, rz));
    }
}

package com.fiskmods.heroes.client.pizza;

import com.fiskmods.heroes.common.block.BlocksItemsModule;
import com.fiskmods.heroes.common.entity.EntitiesWorldModule;
import com.fiskmods.heroes.common.pizza.MasonryOvenBlock;
import com.fiskmods.heroes.common.pizza.MasonryOvenBlockEntity;
import com.fiskmods.heroes.common.pizza.PizzaBlockEntity;
import com.fiskmods.heroes.common.pizza.PizzaBoxBlock;
import com.fiskmods.heroes.common.pizza.PizzaItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

/** Original {@code RenderPizza}, {@code RenderPizzaBox} and {@code RenderPizzaOven}. */
public final class PizzaClient {
    private static final ResourceLocation PIZZA = texture("pizza"), BOX = texture("pizza_box"), MINI = texture("mini_pizza");
    /** {@code ModelPizza}: the outline of what is left after each slice, as corners of the unit square. */
    private static final float[][][] SLICES = {
            {{0, 0, 0, 1, 1, 1, 1, 0}},
            {{0, 0, 0, 1, .5f, 1, .5f, 0}, {.5f, .5f, .5f, 1, 1, 1, 1, 0}},
            {{0, 0, 0, 1, .5f, 1, .5f, 0}, {.5f, .5f, .5f, 1, 1, 1, 1, .5f}},
            {{0, 0, 0, 1, .5f, 1, .5f, 0}, {.5f, .5f, .5f, 1, 1, 1}},
            {{0, 0, 0, 1, .5f, 1, .5f, 0}},
            {{0, 0, 0, 1, .5f, .5f, .5f, 0}},
            {{0, 0, 0, .5f, .5f, .5f, .5f, 0}},
            {{0, 0, .5f, .5f, .5f, 0}}};
    private static ModelPart box;

    private PizzaClient() {}

    private static ResourceLocation texture(String name) {
        return new ResourceLocation("fiskheroes", "textures/models/tiles/" + name + ".png");
    }

    public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(BlocksItemsModule.PIZZA_BE.get(), context -> new Lying());
        event.registerBlockEntityRenderer(BlocksItemsModule.MASONRY_OVEN_BE.get(), context -> new Oven());
        event.registerEntityRenderer(EntitiesWorldModule.ROTTEN_TOMATO.get(), ThrownItemRenderer::new);
    }

    /** Pixel coordinates on a 32x16 sheet. */
    private static void vertex(VertexConsumer out, PoseStack pose, float x, float y, float z, float u, float v, float alpha,
                               int light, int overlay) {
        out.vertex(pose.last().pose(), x / 16.0f, y / 16.0f, z / 16.0f).color(1.0f, 1.0f, 1.0f, alpha)
                .uv(u / 32.0f, v / 16.0f).overlayCoords(overlay).uv2(light)
                .normal(pose.last().normal(), 0.0f, 1.0f, 0.0f).endVertex();
    }

    private static void slices(int bites, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(PIZZA));
        float w = 13, h = 1, half = w / 2;
        for (float[] a : SLICES[Mth.clamp(bites, 0, 7)]) {
            int corners = a.length / 2;
            for (int c = 0; c < 4; c++) { // a triangle repeats its last corner
                int j = Math.min(c, corners - 1) * 2;
                vertex(out, pose, a[j] * w - half, h, a[j + 1] * w - half, a[j] * w, a[j + 1] * w, 1, light, overlay);
            }
            for (int c = 0; c < 4; c++) {
                int j = Math.min(c, corners - 1) * 2;
                vertex(out, pose, a[j] * w - half, 0, a[j + 1] * w - half, a[j] * w + w, a[j + 1] * w, 1, light, overlay);
            }
            for (int i = 0; i < a.length; i += 2) {
                float minU = a[i], maxU = a[i + 1], minV = a[(i + 2) % a.length], maxV = a[(i + 3) % a.length];
                float width = Math.min((float) Math.hypot(minU - minV, maxU - maxV), 1.0f) * w;
                boolean cornerMinU = minU == 0 || minU == 1, cornerMaxU = maxU == 0 || maxU == 1;
                boolean cornerMinV = minV == 0 || minV == 1, cornerMaxV = maxV == 0 || maxV == 1;
                float offset = width < w && cornerMinV && cornerMaxV ? w - width : 0;
                if ((minU != minV || !cornerMinU) && (maxU != maxV || !cornerMaxU)) {
                    offset += w; // a cut face, not crust
                }
                vertex(out, pose, minV * w - half, h, maxV * w - half, width + offset, w, 1, light, overlay);
                vertex(out, pose, minU * w - half, h, maxU * w - half, offset, w, 1, light, overlay);
                vertex(out, pose, minU * w - half, 0, maxU * w - half, offset, w + h, 1, light, overlay);
                vertex(out, pose, minV * w - half, 0, maxV * w - half, width + offset, w + h, 1, light, overlay);
            }
        }
    }

    private static ModelPart box() {
        if (box == null) {
            MeshDefinition mesh = new MeshDefinition();
            float tilt = 0.08726646f, lean = (float) (Math.PI / 18);
            PartDefinition base = mesh.getRoot().addOrReplaceChild("base",
                    CubeListBuilder.create().texOffs(-14, 0).addBox(-7, 0, -7, 14, 0, 14), PartPose.ZERO);
            PartDefinition left = base.addOrReplaceChild("left", CubeListBuilder.create().texOffs(0, 2)
                    .addBox(0, -2, -7, 0, 2, 14), PartPose.offsetAndRotation(-7, 0, 0, 0, 0, -tilt));
            left.addOrReplaceChild("leftTab", CubeListBuilder.create().texOffs(28, 18).addBox(0, -2, 0, 2, 2, 0),
                    PartPose.offsetAndRotation(0, 0, 7, 0, tilt, 0));
            PartDefinition right = base.addOrReplaceChild("right", CubeListBuilder.create().mirror().texOffs(0, 2)
                    .addBox(0, -2, -7, 0, 2, 14), PartPose.offsetAndRotation(7, 0, 0, 0, 0, tilt));
            right.addOrReplaceChild("rightTab", CubeListBuilder.create().mirror().texOffs(28, 18).addBox(-2, -2, 0, 2, 2, 0),
                    PartPose.offsetAndRotation(0, 0, 7, 0, -tilt, 0));
            base.addOrReplaceChild("front", CubeListBuilder.create().texOffs(0, 14).addBox(-7, -2, 0, 14, 2, 0),
                    PartPose.offset(0, 0, -7));
            PartDefinition back = base.addOrReplaceChild("back", CubeListBuilder.create().texOffs(0, 18)
                    .addBox(-7, -2, 0, 14, 2, 0), PartPose.offsetAndRotation(0, 0, 7, -1.2217305f, 0, 0));
            PartDefinition lid = back.addOrReplaceChild("lid", CubeListBuilder.create().texOffs(14, 0)
                    .addBox(-7, 0, -14, 14, 0, 14), PartPose.offsetAndRotation(0, -2, 0, -0.61086524f, 0, 0));
            lid.addOrReplaceChild("lidLeft", CubeListBuilder.create().texOffs(28, 2).addBox(0, 0, -14, 0, 2, 14),
                    PartPose.offsetAndRotation(-7, 0, 0, 0, 0, lean));
            lid.addOrReplaceChild("lidRight", CubeListBuilder.create().mirror().texOffs(28, 2).addBox(0, 0, -14, 0, 2, 14),
                    PartPose.offsetAndRotation(7, 0, 0, 0, 0, -lean));
            lid.addOrReplaceChild("lidFront", CubeListBuilder.create().texOffs(28, 14).addBox(-7, 0, 0, 14, 2, 0),
                    PartPose.offsetAndRotation(0, 0, -14, lean, 0, 0));
            box = LayerDefinition.create(mesh, 64, 32).bakeRoot();
        }
        return box;
    }

    /** The box round its own middle, {@code open} from shut to fully raised. */
    private static void drawBox(float open, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        ModelPart base = box().getChild("base");
        ModelPart back = base.getChild("back");
        ModelPart lid = back.getChild("lid");
        back.xRot = -1.2217305f * open;
        lid.xRot = -0.61086524f * open;
        base.getChild("left").zRot = -0.08726646f * open;
        base.getChild("right").zRot = 0.08726646f * open;
        lid.getChild("lidLeft").zRot = Mth.lerp(open, -0.08726646f, (float) (Math.PI / 18));
        lid.getChild("lidRight").zRot = Mth.lerp(open, 0.08726646f, (float) (-Math.PI / 18));
        pose.pushPose();
        pose.scale(-1.0f, -1.0f, 1.0f);
        pose.translate(0.0f, 0.01f, 0.0f);
        base.render(pose, buffers.getBuffer(RenderType.entityCutout(BOX)), light, overlay);
        pose.popPose();
    }

    private static final class Lying implements BlockEntityRenderer<PizzaBlockEntity> {
        @Override
        public void render(PizzaBlockEntity pizza, float partialTick, PoseStack pose, MultiBufferSource buffers, int light,
                           int overlay) {
            BlockState state = pizza.getBlockState();
            if (!state.hasProperty(com.fiskmods.heroes.common.pizza.PizzaBlock.BITES)) {
                return;
            }
            int bites = state.getValue(com.fiskmods.heroes.common.pizza.PizzaBlock.BITES);
            pose.pushPose();
            if (state.getBlock() instanceof PizzaBoxBlock) {
                pose.translate(0.5, 0.02, 0.5);
                pose.mulPose(Axis.YP.rotationDegrees(-state.getValue(PizzaBoxBlock.FACING).toYRot()));
                if (!state.getValue(PizzaBoxBlock.EMPTY)) {
                    slices(bites, pose, buffers, light, overlay);
                }
                float shut = 1.0f - Mth.lerp(partialTick, pizza.prevLid, pizza.lid);
                drawBox(1.0f - shut * shut, pose, buffers, light, overlay);
            } else {
                pose.translate(0.5, 0.0, 0.5);
                slices(bites, pose, buffers, light, overlay);
            }
            pose.popPose();
        }
    }

    private static final class Oven implements BlockEntityRenderer<MasonryOvenBlockEntity> {
        @Override
        public void render(MasonryOvenBlockEntity oven, float partialTick, PoseStack pose, MultiBufferSource buffers,
                           int light, int overlay) {
            ItemStack input = oven.getItem(MasonryOvenBlockEntity.INPUT);
            BlockState state = oven.getBlockState();
            if (input.isEmpty() || !state.hasProperty(MasonryOvenBlock.FACING)) {
                return;
            }
            float cooked = oven.cookTime > 0 ? Math.min(1.0f, (oven.cookTime - 1 + partialTick) / MasonryOvenBlockEntity.COOKED)
                    : 0.0f;
            cooked = -(Mth.cos(Mth.PI * cooked) - 1) / 2;
            pose.pushPose();
            pose.translate(0.5, 0.0, 0.5);
            pose.mulPose(Axis.YP.rotationDegrees(-state.getValue(MasonryOvenBlock.FACING).getOpposite().toYRot()));
            if (input.is(Items.CHARCOAL)) {
                lay(oven, input, pose, buffers, 0, 0, 0.75f, light, overlay);
            } else if (input.is(BlocksItemsModule.PIZZA_BOTTOM.get())) {
                int count = 0;
                for (int i = MasonryOvenBlockEntity.TOPPING; i < MasonryOvenBlockEntity.SIZE; i++) {
                    count += oven.getItem(i).isEmpty() ? 0 : 1;
                }
                for (int i = 0; i < count; i++) {
                    float angle = count == 1 ? 0 : Mth.TWO_PI / count * (i + 1.0f / 3);
                    float reach = count == 1 ? 0 : 0.6875f * 0.25f;
                    lay(oven, oven.getItem(MasonryOvenBlockEntity.TOPPING + i), pose, buffers, Mth.sin(angle) * reach,
                            Mth.cos(angle) * reach, 0.25f, light, overlay);
                }
                mini(10, 1.0f, pose, buffers, light, overlay);
                if (cooked > 0) {
                    mini(0, cooked, pose, buffers, light, overlay);
                }
            } else {
                mini(0, 1.0f, pose, buffers, light, overlay);
            }
            pose.popPose();
        }

        private static void lay(MasonryOvenBlockEntity oven, ItemStack stack, PoseStack pose, MultiBufferSource buffers,
                                float x, float z, float scale, int light, int overlay) {
            pose.pushPose();
            pose.translate(x, 6.0 / 16 + scale / 32, z);
            pose.mulPose(Axis.XP.rotationDegrees(90));
            pose.scale(scale, scale, scale);
            Minecraft.getInstance().getItemRenderer().renderStatic(stack, ItemDisplayContext.NONE, light, overlay, pose,
                    buffers, oven.getLevel(), 0);
            pose.popPose();
        }

        /** {@code ModelMiniPizza}: a small disc on the hearth, raw from u=10 and baked from u=0. */
        private static void mini(float u, float alpha, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            VertexConsumer out = buffers.getBuffer(alpha < 1 ? RenderType.entityTranslucent(MINI)
                    : RenderType.entityCutoutNoCull(MINI));
            float r = 5 + (alpha < 1 ? 0.01f : 0), y0 = 5, y1 = alpha < 1 ? 6.01f : 6;
            vertex(out, pose, -r, y1, r, u, 10, alpha, light, overlay);
            vertex(out, pose, r, y1, r, u + 10, 10, alpha, light, overlay);
            vertex(out, pose, r, y1, -r, u + 10, 0, alpha, light, overlay);
            vertex(out, pose, -r, y1, -r, u, 0, alpha, light, overlay);
            float[][] sides = {{r, r, -r, r}, {-r, -r, r, -r}, {r, -r, r, r}, {-r, r, -r, -r}};
            for (float[] s : sides) {
                vertex(out, pose, s[0], y0, s[1], u + 10, 11, alpha, light, overlay);
                vertex(out, pose, s[0], y1, s[1], u + 10, 10, alpha, light, overlay);
                vertex(out, pose, s[2], y1, s[3], u, 10, alpha, light, overlay);
                vertex(out, pose, s[2], y0, s[3], u, 11, alpha, light, overlay);
            }
        }
    }

    public static IClientItemExtensions itemRenderer() {
        return new IClientItemExtensions() {
            private BlockEntityWithoutLevelRenderer renderer;

            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (renderer == null) {
                    renderer = new BlockEntityWithoutLevelRenderer(null, null) {
                        @Override
                        public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose,
                                                 MultiBufferSource buffers, int light, int overlay) {
                            pose.pushPose();
                            pose.translate(0.5, 0.0, 0.5);
                            if (stack.is(BlocksItemsModule.BOXED_PIZZA_ITEM.get())) {
                                drawBox(0.0f, pose, buffers, light, OverlayTexture.NO_OVERLAY);
                            } else {
                                slices(PizzaItem.bites(stack), pose, buffers, light, OverlayTexture.NO_OVERLAY);
                            }
                            pose.popPose();
                        }
                    };
                }
                return renderer;
            }
        };
    }
}

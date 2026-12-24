package com.fiskmods.heroes.client.render.tile;

import com.fiskmods.heroes.FiskHeroesMod;
import com.fiskmods.heroes.common.block.BlocksItemsModule;
import com.fiskmods.heroes.common.block.CosmicSuitFabricatorBlock;
import com.fiskmods.heroes.common.block.SuitFabricatorBlock;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroRegistry;
import com.fiskmods.heroes.common.item.SuperheroArmorItem;
import com.fiskmods.heroes.common.tileentity.SuitFabricatorBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The original {@code RenderSuitFabricator}: the printer's model, the suit growing on its bed under a sheet of light
 * and two beams from the head, and the finished one lying there.
 */
public class SuitFabricatorRenderer implements BlockEntityRenderer<SuitFabricatorBlockEntity> {
    private static final EquipmentSlot[] PIECES =
            {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final float SCALE = 0.875f, TALL = 1.75f, LEFT = -0.4375f, RIGHT = 0.4375f, LOW = -0.1875f,
            HIGH = 0.25f;

    private static ModelPart model;
    private static RemotePlayer figure;

    @Mod.EventBusSubscriber(modid = FiskHeroesMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class Registration {
        @SubscribeEvent
        public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
            event.registerBlockEntityRenderer(BlocksItemsModule.SUIT_FABRICATOR_BE.get(),
                    context -> new SuitFabricatorRenderer());
        }
    }

    private static ResourceLocation texture(boolean cosmic, String suffix) {
        return new ResourceLocation(FiskHeroesMod.MOD_ID,
                "textures/models/tiles/" + (cosmic ? "cosmic_" : "") + "suit_fabricator" + suffix + ".png");
    }

    private static void machine(PoseStack pose, MultiBufferSource buffers, int light, boolean cosmic) {
        if (model == null) {
            model = SuitFabricatorModel.create();
        }
        model.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(texture(cosmic, ""))), light,
                OverlayTexture.NO_OVERLAY);
        model.render(pose, buffers.getBuffer(RenderType.eyes(texture(cosmic, "_lights"))), LightTexture.FULL_BRIGHT,
                OverlayTexture.NO_OVERLAY);
    }

    public static IClientItemExtensions itemRenderer() {
        return new IClientItemExtensions() {
            private BlockEntityWithoutLevelRenderer renderer;

            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (renderer == null) {
                    Minecraft mc = Minecraft.getInstance();
                    renderer = new BlockEntityWithoutLevelRenderer(mc.getBlockEntityRenderDispatcher(), mc.getEntityModels()) {
                        @Override
                        public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose,
                                                 MultiBufferSource buffers, int light, int overlay) {
                            pose.pushPose();
                            pose.translate(0.5, 0.5, 0.5);
                            pose.scale(1, -1, -1);
                            // The two blocks of it, centred on the item
                            pose.translate(0, -1, -0.5);
                            machine(pose, buffers, light, net.minecraft.world.level.block.Block.byItem(stack.getItem())
                                    instanceof CosmicSuitFabricatorBlock);
                            pose.popPose();
                        }
                    };
                }
                return renderer;
            }
        };
    }

    @Override
    public void render(SuitFabricatorBlockEntity tile, float partialTick, PoseStack pose, MultiBufferSource buffers,
                       int light, int overlay) {
        BlockState state = tile.getBlockState();
        if (!(state.getBlock() instanceof SuitFabricatorBlock) || state.getValue(SuitFabricatorBlock.FRONT)) {
            return;
        }
        boolean cosmic = tile.isCosmic();
        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        pose.scale(1, -1, -1);
        pose.mulPose(Axis.YP.rotationDegrees(state.getValue(SuitFabricatorBlock.FACING).get2DDataValue() * 90 + 180));
        if (state.getValue(SuitFabricatorBlock.VERTICAL)) {
            pose.mulPose(Axis.XP.rotationDegrees(90));
        }
        pose.pushPose();
        pose.translate(0, -1, 0);
        machine(pose, buffers, light, cosmic);
        pose.popPose();
        suit(tile, partialTick, pose, buffers, light, cosmic);
        pose.popPose();
    }

    private void suit(SuitFabricatorBlockEntity tile, float partialTick, PoseStack pose, MultiBufferSource buffers,
                      int light, boolean cosmic) {
        Minecraft mc = Minecraft.getInstance();
        float warmup = Mth.lerp(partialTick, tile.prevWarmup, tile.warmup);
        ItemStack[] pieces = new ItemStack[4];
        boolean any = false;
        Hero hero = tile.isPrinting() ? HeroRegistry.get(SuitFabricatorBlockEntity.selected(
                tile.getItem(SuitFabricatorBlockEntity.DRIVE_SLOT))) : null;
        for (int i = 0; i < 4; i++) {
            pieces[i] = hero != null ? hero.getRequiredSlots().contains(PIECES[i])
                    ? SuperheroArmorItem.createSuitPiece(hero, PIECES[i]) : ItemStack.EMPTY
                    : tile.getItem(SuitFabricatorBlockEntity.OUTPUT_SLOT + i);
            any |= !pieces[i].isEmpty();
        }
        if (!any || mc.level == null) {
            return;
        }
        if (figure == null || figure.level() != mc.level) {
            figure = new RemotePlayer(mc.level, mc.player.getGameProfile());
            figure.setInvisible(true); // only the suit, not who it is modelled on
        }
        for (int i = 0; i < 4; i++) {
            figure.setItemSlot(PIECES[i], pieces[i]);
        }
        figure.setPos(mc.player.getX(), mc.player.getY(), mc.player.getZ());
        figure.yBodyRot = figure.yBodyRotO = 0;
        figure.yHeadRot = figure.yHeadRotO = 0;
        figure.setYRot(0);
        pose.pushPose();
        pose.translate(0, 0.05, -0.375);
        pose.mulPose(Axis.XP.rotationDegrees(90));
        Matrix4f frame = new Matrix4f(pose.last().pose());
        boolean finished = !tile.isPrinting() && warmup < 1.0e-4f;
        float done = tile.isPrinting() ? Math.min(1, (tile.printTime() - 1 + partialTick)
                / SuitFabricatorBlockEntity.PRINT_TICKS) : 1;
        float height = finished ? TALL : Mth.clamp(TALL * done, 0.01f, TALL);
        figure(pose, new Clipped(buffers, frame, 0, height, -1), light, partialTick);
        if (!finished) {
            int colour = cosmic ? 15428607 : 7851263;
            // The layer being printed glows
            figure(pose, new Clipped(buffers, frame, height - 0.02f, height, colour), LightTexture.FULL_BRIGHT,
                    partialTick);
            beams(pose, buffers.getBuffer(RenderType.lightning()), colour, height, warmup,
                    mc.player.tickCount + partialTick);
        }
        pose.popPose();
    }

    private static void figure(PoseStack pose, MultiBufferSource buffers, int light, float partialTick) {
        pose.pushPose();
        pose.scale(SCALE, SCALE, SCALE);
        var dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
        dispatcher.setRenderShadow(false);
        dispatcher.render(figure, 0, 0.029296875 * SCALE, 0, 0, partialTick, pose, buffers, light);
        dispatcher.setRenderShadow(true);
        pose.popPose();
    }

    /** The sheet of light at the print front, and the two beams sweeping it from the head. */
    private static void beams(PoseStack pose, VertexConsumer buffer, int colour, float height, float warmup,
                              float ticks) {
        Matrix4f matrix = pose.last().pose();
        int edge = 127, middle = 32;
        if (warmup < 1) {
            middle = (int) (middle * warmup);
            edge = (int) (edge * warmup * warmup);
        }
        float y = height - 0.01f;
        quad(buffer, matrix, colour, new float[][]{{LEFT, y, HIGH}, {0, y, HIGH}, {0, y, LOW}, {LEFT, y, LOW}},
                new int[]{edge, middle, middle, edge});
        quad(buffer, matrix, colour, new float[][]{{0, y, HIGH}, {RIGHT, y, HIGH}, {RIGHT, y, LOW}, {0, y, LOW}},
                new int[]{middle, edge, edge, middle});
        if (warmup <= 0) {
            return;
        }
        float t = Math.min(warmup * 2, 1);
        float sourceZ = 0.08125f, source = TALL + 0.03125f;
        float across = Mth.lerp((float) (1 + Math.sin(ticks / 0.25 * Math.PI) * t) / 2, LEFT, RIGHT);
        float along = Mth.lerp((float) (1 + Math.sin((ticks / 0.25 + 0.5) * Math.PI) * t) / 2, LOW, HIGH);
        float to = Mth.lerp(t, TALL, y);
        float[] from = {0, source, sourceZ};
        quad(buffer, matrix, colour, new float[][]{from, {Mth.lerp(t, 0, LEFT), to, along},
                {Mth.lerp(t, 0, RIGHT), to, along}, from}, new int[]{127, 64, 64, 127});
        quad(buffer, matrix, colour, new float[][]{from, {across, to, Mth.lerp(t, 0, LOW)},
                {across, to, Mth.lerp(t, 0, HIGH)}, from}, new int[]{127, 64, 64, 127});
    }

    private static void quad(VertexConsumer buffer, Matrix4f matrix, int colour, float[][] at, int[] alpha) {
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < 4; i++) {
                int j = pass == 0 ? i : 3 - i; // seen from both sides
                buffer.vertex(matrix, at[j][0], at[j][1], at[j][2])
                        .color(colour >> 16 & 255, colour >> 8 & 255, colour & 255, alpha[j]).endVertex();
            }
        }
    }

    /**
     * The original cut the suit with clip planes; here every vertex beyond the cut is pressed onto it, so that only the
     * slab between {@code low} and {@code high} has any size.
     */
    private record Clipped(MultiBufferSource buffers, Matrix4f frame, float low, float high, int colour)
            implements MultiBufferSource {
        @Override
        public VertexConsumer getBuffer(RenderType type) {
            VertexConsumer out = buffers.getBuffer(type);
            Matrix4f inverse = new Matrix4f(frame).invert();
            return new VertexConsumer() {
                @Override
                public VertexConsumer vertex(double x, double y, double z) {
                    Vector3f local = inverse.transformPosition(new Vector3f((float) x, (float) y, (float) z));
                    local.set(Mth.clamp(local.x, LEFT, RIGHT), Mth.clamp(local.y, low, high),
                            Mth.clamp(local.z, LOW, HIGH));
                    Vector3f back = frame.transformPosition(local);
                    out.vertex(back.x, back.y, back.z);
                    return this;
                }

                @Override
                public VertexConsumer color(int r, int g, int b, int a) {
                    if (colour < 0) {
                        out.color(r, g, b, a);
                    } else {
                        out.color(colour >> 16 & 255, colour >> 8 & 255, colour & 255, a);
                    }
                    return this;
                }

                @Override
                public VertexConsumer uv(float u, float v) {
                    out.uv(u, v);
                    return this;
                }

                @Override
                public VertexConsumer overlayCoords(int u, int v) {
                    out.overlayCoords(u, v);
                    return this;
                }

                @Override
                public VertexConsumer uv2(int u, int v) {
                    out.uv2(u, v);
                    return this;
                }

                @Override
                public VertexConsumer normal(float x, float y, float z) {
                    out.normal(x, y, z);
                    return this;
                }

                @Override
                public void endVertex() {
                    out.endVertex();
                }

                @Override
                public void defaultColor(int r, int g, int b, int a) {
                    out.defaultColor(r, g, b, a);
                }

                @Override
                public void unsetDefaultColor() {
                    out.unsetDefaultColor();
                }
            };
        }
    }

    @Override
    public boolean shouldRenderOffScreen(SuitFabricatorBlockEntity tile) {
        return true;
    }
}

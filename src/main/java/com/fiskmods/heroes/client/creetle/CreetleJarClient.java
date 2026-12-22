package com.fiskmods.heroes.client.creetle;

import com.fiskmods.heroes.common.block.BlocksItemsModule;
import com.fiskmods.heroes.common.creetle.CreetleJarBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

/** Original {@code RenderCreetleJar}: the creetle, and the glass and lid round it. */
public final class CreetleJarClient {
    private static final ResourceLocation TEXTURE = new ResourceLocation("fiskheroes", "textures/models/tiles/creetle_jar.png");
    private static ModelPart jar;

    private CreetleJarClient() {}

    public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(BlocksItemsModule.CREETLE_JAR_BE.get(), context -> new Jar());
    }

    private static void glass(PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (jar == null) {
            MeshDefinition mesh = new MeshDefinition();
            mesh.getRoot().addOrReplaceChild("jar", CubeListBuilder.create().texOffs(0, 0).addBox(-6, 0, -6, 12, 12, 12),
                    PartPose.offset(0, 12, 0)).addOrReplaceChild("lid", CubeListBuilder.create().texOffs(0, 24)
                    .addBox(-4, -2, -4, 8, 2, 8), PartPose.ZERO);
            jar = LayerDefinition.create(mesh, 64, 64).bakeRoot();
        }
        pose.pushPose();
        pose.translate(0.5, 1.5, 0.5);
        pose.scale(-1.0f, -1.0f, 1.0f);
        jar.render(pose, buffers.getBuffer(RenderType.entityTranslucent(TEXTURE)), light, overlay);
        pose.popPose();
    }

    private static final class Jar implements BlockEntityRenderer<CreetleJarBlockEntity> {
        @Override
        public void render(CreetleJarBlockEntity tile, float partialTick, PoseStack pose, MultiBufferSource buffers,
                           int light, int overlay) {
            if (tile.creetle() != null) {
                float scale = tile.creetleScale();
                EntityRenderDispatcher dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
                pose.pushPose();
                pose.translate(0.5, 0.0, 0.5);
                pose.scale(scale, scale, scale);
                dispatcher.setRenderShadow(false);
                dispatcher.render(tile.creetle(), 0.0, 0.0, 0.0, tile.creetle().getYRot(), partialTick, pose, buffers, light);
                dispatcher.setRenderShadow(true);
                pose.popPose();
            }
            glass(pose, buffers, light, overlay);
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
                            glass(pose, buffers, light, overlay);
                        }
                    };
                }
                return renderer;
            }
        };
    }
}

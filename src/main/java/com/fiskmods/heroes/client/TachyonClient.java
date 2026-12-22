package com.fiskmods.heroes.client;

import com.fiskmods.heroes.FiskHeroesMod;
import com.fiskmods.heroes.client.model.item.TachyonDeviceModel;
import com.fiskmods.heroes.client.model.item.TachyonPrototypeModel;
import com.fiskmods.heroes.common.block.BlocksItemsModule;
import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.hero.HeroHelper;
import com.fiskmods.heroes.common.speed.Tachyon;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

/** The tachyon device and prototype: the items, and the device worn on the chest (original {@code TachyonDeviceRenderer}). */
@Mod.EventBusSubscriber(modid = FiskHeroesMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class TachyonClient {
    private static final ResourceLocation TEXTURE = texture("tachyon_device_flash");
    private static final ResourceLocation GLOW = texture("tachyon_device_glow");

    private static ModelPart device;
    private static ModelPart prototype;

    private TachyonClient() {}

    private static ResourceLocation texture(String name) {
        return new ResourceLocation("fiskheroes", "textures/models/" + name + ".png");
    }

    @SubscribeEvent
    public static void addLayers(EntityRenderersEvent.AddLayers event) {
        for (String skin : event.getSkins()) {
            if (event.getSkin(skin) instanceof PlayerRenderer renderer) {
                renderer.addLayer(new Layer(renderer));
            }
        }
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
                            render(stack, context, pose, buffers, light, overlay);
                        }
                    };
                }
                return renderer;
            }
        };
    }

    private static void render(ItemStack stack, ItemDisplayContext context, PoseStack pose, MultiBufferSource buffers,
                               int light, int overlay) {
        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        float scale = 1.5f;
        if (context == ItemDisplayContext.GUI) {
            scale = 1.72f; // the original's 2.75 in its 10-pixel inventory units
            pose.mulPose(Axis.XP.rotationDegrees(30.0f));
            pose.mulPose(Axis.YP.rotationDegrees(45.0f));
        }
        pose.scale(scale, -scale, -scale);
        if (stack.is(BlocksItemsModule.TACHYON_PROTOTYPE.get())) {
            renderPrototype(pose, buffers, light, overlay);
        } else {
            renderDevice(pose, buffers, light, overlay);
        }
        pose.popPose();
    }

    private static void renderDevice(PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (device == null) {
            device = TachyonDeviceModel.create().bakeRoot();
        }
        part(device, "shape1", 0.35f, pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)), light, overlay);
    }

    private static void renderPrototype(PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (prototype == null) {
            prototype = TachyonPrototypeModel.create().bakeRoot();
        }
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        part(prototype, "innerRing1", 0.25f, pose, vc, light, overlay);
        part(prototype, "outerRing1", 0.45f, pose, vc, light, overlay);
        part(prototype, "shape1", 0.25f, pose, vc, light, overlay);
    }

    /** One root part, shrunk about its own pivot as the original does. */
    private static void part(ModelPart root, String name, float scale, PoseStack pose, VertexConsumer vc,
                             int light, int overlay) {
        ModelPart part = root.getChild(name);
        pose.pushPose();
        pose.translate(part.x / 16.0f, part.y / 16.0f, part.z / 16.0f);
        pose.scale(scale, scale, scale);
        pose.translate(-part.x / 16.0f, -part.y / 16.0f, -part.z / 16.0f);
        part.render(pose, vc, light, overlay);
        pose.popPose();
    }

    private static final class Layer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
        private Layer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player,
                           float limbSwing, float limbSwingAmount, float partialTick, float age, float yaw, float pitch) {
            var data = HeroDataProvider.get(player).orElse(null);
            if (data == null || player.isInvisible() || !data.getBoolean(Tachyon.KEY_DEVICE)) {
                return;
            }
            ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
            float deeper = chest.isEmpty() ? 0.0f : HeroHelper.getHero(player) != null ? 0.025f : 0.05f;
            pose.pushPose();
            getParentModel().body.translateAndRotate(pose);
            pose.translate(0.0f, 0.225f, -0.175f - deeper);
            renderDevice(pose, buffers, light, OverlayTexture.NO_OVERLAY);
            float charge = data.getFloat(Tachyon.KEY_CHARGE);
            if (charge > 0.0f) {
                float size = 0.3f;
                float alpha = 0.4f * charge;
                VertexConsumer vc = buffers.getBuffer(RenderType.eyes(GLOW));
                Matrix4f matrix = pose.last().pose();
                float[][] corners = {{-size, size, 0, 1}, {size, size, 1, 1}, {size, -size, 1, 0}, {-size, -size, 0, 0}};
                for (float[] corner : corners) {
                    vc.vertex(matrix, corner[0], corner[1], -0.01f).color(0.2f * alpha, 0.4f * alpha, alpha, 1.0f)
                            .uv(corner[2], corner[3]).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(0xF000F0)
                            .normal(pose.last().normal(), 0.0f, 0.0f, -1.0f).endVertex();
                }
            }
            pose.popPose();
        }
    }
}

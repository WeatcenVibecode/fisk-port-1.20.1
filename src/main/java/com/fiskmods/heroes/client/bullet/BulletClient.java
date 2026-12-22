package com.fiskmods.heroes.client.bullet;

import com.fiskmods.heroes.FiskHeroesMod;
import com.fiskmods.heroes.common.block.BlocksItemsModule;
import com.fiskmods.heroes.common.bullet.AmmoBagMenu;
import com.fiskmods.heroes.common.bullet.Bullet;
import com.fiskmods.heroes.common.bullet.BulletPressBlock;
import com.fiskmods.heroes.common.bullet.BulletPressBlockEntity;
import com.fiskmods.heroes.common.bullet.BulletPressMenu;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

/** Screens, renderers and item looks of the ammunition. */
@Mod.EventBusSubscriber(modid = FiskHeroesMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class BulletClient {
    private static final ResourceLocation PRESS = new ResourceLocation("fiskheroes", "textures/models/tiles/bullet_press.png");
    private static ModelPart model;

    private BulletClient() {}

    @SubscribeEvent
    public static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            MenuScreens.register(BlocksItemsModule.BULLET_PRESS_MENU.get(), PressScreen::new);
            MenuScreens.register(BlocksItemsModule.AMMO_BAG_MENU.get(), BagScreen::new);
            // The bullet's look: its casing under its tip (matches the generated model overrides)
            ItemProperties.register(BlocksItemsModule.BULLET.get(), new ResourceLocation("fiskheroes", "bullet"),
                    (stack, level, entity, seed) -> {
                        Bullet bullet = Bullet.get(stack);
                        return (bullet.tip().ordinal() * 8 + bullet.casing().ordinal()) / 1000.0f;
                    });
        });
    }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(BlocksItemsModule.BULLET_PRESS_BE.get(), context -> new PressRenderer());
        com.fiskmods.heroes.client.stand.StandRenderer.register(event);
        com.fiskmods.heroes.client.pizza.PizzaClient.register(event);
        com.fiskmods.heroes.client.treadmill.TreadmillClient.register(event);
        com.fiskmods.heroes.client.creetle.CreetleJarClient.register(event);
    }

    private static void renderPress(float stamp, float angle, PoseStack pose, MultiBufferSource buffers, int light,
                                    int overlay) {
        if (model == null) {
            model = BulletPressModel.create().bakeRoot();
        }
        pose.pushPose();
        pose.translate(0.5, 1.5, 0.5);
        pose.scale(-1.0f, -1.0f, 1.0f);
        pose.mulPose(Axis.YP.rotationDegrees(angle));
        model.getChild("block").getChild("top").y = 3.0f + stamp * 4.5f;
        model.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(PRESS)), light, overlay);
        pose.popPose();
    }

    private static final class PressRenderer implements BlockEntityRenderer<BulletPressBlockEntity> {
        @Override
        public void render(BulletPressBlockEntity press, float partialTick, PoseStack pose, MultiBufferSource buffers,
                           int light, int overlay) {
            var state = press.getBlockState();
            Direction facing = state.hasProperty(BulletPressBlock.FACING) ? state.getValue(BulletPressBlock.FACING)
                    : Direction.NORTH;
            renderPress(Mth.lerp(partialTick, press.previousPress, press.press), facing.toYRot() - 180.0f, pose,
                    buffers, light, overlay);
        }
    }

    public static IClientItemExtensions pressItem() {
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
                            pose.scale(0.6f, 0.6f, 0.6f);
                            pose.translate(-0.5, -1.0, -0.5);
                            renderPress(0.0f, 0.0f, pose, buffers, light, overlay);
                            pose.popPose();
                        }
                    };
                }
                return renderer;
            }
        };
    }

    private static final class PressScreen extends AbstractContainerScreen<BulletPressMenu> {
        private static final ResourceLocation TEXTURE =
                new ResourceLocation("fiskheroes", "textures/gui/container/bullet_press.png");
        private static final int[] BARS = {0x55FF55, 0xFFFF55, 0xFFAA00, 0xFF5555, 0xAA0000};

        private PressScreen(BulletPressMenu menu, Inventory inventory, Component title) {
            super(menu, inventory, title);
            imageHeight = 168;
            inventoryLabelY = imageHeight - 94;
        }

        @Override
        protected void init() {
            super.init();
            titleLabelX = (imageWidth - font.width(title)) / 2;
        }

        @Override
        public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            renderBackground(graphics);
            super.render(graphics, mouseX, mouseY, partialTick);
            renderTooltip(graphics, mouseX, mouseY);
            Bullet.Casing casing = Bullet.casingOf(menu.part(1));
            Bullet.Propellant propellant = Bullet.propellantOf(menu.part(2));
            int x = mouseX - leftPos;
            int y = mouseY - topPos;
            if (x >= 69 && x < 99 && y >= 42 && y < 53 && casing != null) {
                graphics.renderTooltip(font, Component.translatable("gui.bullet_press.tolerance", casing.tolerance), mouseX, mouseY);
            } else if (x >= 69 && x < 99 && y >= 53 && y < 64 && propellant != null) {
                graphics.renderTooltip(font, Component.translatable("gui.bullet_press.power", propellant.power), mouseX, mouseY);
            }
        }

        @Override
        protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
            graphics.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight);
            Bullet.Casing casing = Bullet.casingOf(menu.part(1));
            Bullet.Propellant propellant = Bullet.propellantOf(menu.part(2));
            if (casing != null) {
                bar(graphics, 44, casing.tolerance);
            }
            if (propellant != null) {
                bar(graphics, 55, propellant.power);
                if (casing != null && propellant.power > casing.tolerance) {
                    graphics.blit(TEXTURE, leftPos + 73, topPos + 19, 176, 0, 28, 21);
                }
            }
        }

        private void bar(GuiGraphics graphics, int y, int strength) {
            int color = BARS[strength - 1];
            float r = (color >> 16 & 0xFF) / 255.0f;
            float g = (color >> 8 & 0xFF) / 255.0f;
            float b = (color & 0xFF) / 255.0f;
            graphics.setColor(r, g, b, 1.0f);
            graphics.blit(TEXTURE, leftPos + 71, topPos + y, 176, 21, strength * 5, 6);
            graphics.setColor(r / 4.0f, g / 4.0f, b / 4.0f, 1.0f);
            graphics.blit(TEXTURE, leftPos + 71, topPos + y, 176, 27, strength * 5, 6);
            graphics.setColor(1.0f, 1.0f, 1.0f, 1.0f);
        }
    }

    private static final class BagScreen extends AbstractContainerScreen<AmmoBagMenu> {
        private static final ResourceLocation TEXTURE =
                new ResourceLocation("fiskheroes", "textures/gui/container/ammo_bag.png");

        private BagScreen(AmmoBagMenu menu, Inventory inventory, Component title) {
            super(menu, inventory, title);
            imageHeight = 133;
            inventoryLabelY = imageHeight - 94;
        }

        @Override
        protected void init() {
            super.init();
            titleLabelX = (imageWidth - font.width(title)) / 2;
        }

        @Override
        public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            renderBackground(graphics);
            super.render(graphics, mouseX, mouseY, partialTick);
            renderTooltip(graphics, mouseX, mouseY);
        }

        @Override
        protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
            graphics.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight);
        }
    }
}

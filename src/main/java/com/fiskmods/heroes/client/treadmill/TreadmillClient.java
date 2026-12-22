package com.fiskmods.heroes.client.treadmill;

import com.fiskmods.heroes.FiskHeroesMod;
import com.fiskmods.heroes.common.block.BlocksItemsModule;
import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.network.ModNetwork;
import com.fiskmods.heroes.common.speed.SpeedExperience;
import com.fiskmods.heroes.common.treadmill.TreadmillBlock;
import com.fiskmods.heroes.common.treadmill.TreadmillBlockEntity;
import com.fiskmods.heroes.common.treadmill.TreadmillPacket;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Original {@code RenderTreadmill} and {@code HudElementTreadmill}: the belt, and the left-right game that drives it. */
public final class TreadmillClient {
    private static final ResourceLocation TEXTURE = new ResourceLocation("fiskheroes", "textures/models/tiles/treadmill.png");
    private static final ResourceLocation ICONS = new ResourceLocation("fiskheroes", "textures/gui/icons.png");
    private static ModelPart model;

    private static BlockPos ridden;
    private static float timer, prevTimer;
    private static int streak;
    private static boolean rising, stepped, leftHeld, rightHeld, nextRight;

    private TreadmillClient() {}

    public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(BlocksItemsModule.TREADMILL_BE.get(), context -> new Belt());
    }

    /** The treadmill the player is running on, or null. */
    private static TreadmillBlockEntity ridden(LocalPlayer player) {
        BlockPos pos = player.blockPosition();
        for (BlockPos near : new BlockPos[]{pos, pos.north(), pos.south(), pos.west(), pos.east()}) {
            if (player.level().getBlockEntity(near) instanceof TreadmillBlockEntity treadmill && treadmill.runner() == player) {
                return treadmill;
            }
        }
        return null;
    }

    private static int needed() {
        return 2 + (int) (2.0f * Mth.sqrt(SpeedExperience.level(Minecraft.getInstance().player)));
    }

    private static void send(TreadmillPacket.Step step) {
        ModNetwork.sendToServer(new TreadmillPacket(ridden, step));
    }

    private static void press(boolean right) {
        if (right == nextRight && timer >= 0.66f && !stepped) {
            streak++;
            nextRight = !right;
            stepped = true;
            send(TreadmillPacket.Step.GOOD);
        } else {
            streak = 0;
            nextRight = false;
        }
    }

    @Mod.EventBusSubscriber(modid = FiskHeroesMod.MOD_ID, value = Dist.CLIENT)
    public static final class Game {
        @SubscribeEvent
        public static void onTick(TickEvent.ClientTickEvent event) {
            Minecraft mc = Minecraft.getInstance();
            if (event.phase != TickEvent.Phase.END || mc.player == null || mc.isPaused()) {
                return;
            }
            TreadmillBlockEntity treadmill = ridden(mc.player);
            if (treadmill == null) {
                ridden = null;
                timer = prevTimer = 0;
                streak = 0;
                rising = stepped = nextRight = false;
                return;
            }
            ridden = treadmill.getBlockPos();
            KeyMapping left = mc.options.keyLeft, right = mc.options.keyRight;
            if (left.isDown() && !leftHeld) {
                press(false);
            }
            if (right.isDown() && !rightHeld) {
                press(true);
            }
            leftHeld = left.isDown();
            rightHeld = right.isDown();

            float step = 0.15f * (1.0f + SpeedExperience.level(mc.player) / 20.0f);
            prevTimer = timer;
            timer = Mth.clamp(timer + (rising ? step : -step), 0.0f, 1.0f);
            if (timer >= 1.0f) {
                rising = false;
            } else if (timer <= 0.0f) {
                rising = true;
            }
            if (timer == 0.0f) {
                stepped = false;
            }
            if (!rising && timer < 0.66f && prevTimer >= 0.66f && !stepped) { // the window closed unused
                streak = 0;
                nextRight = false;
            }
            if (timer == 0.0f && streak >= needed()) {
                streak = 0;
                send(TreadmillPacket.Step.STREAK);
            } else if (timer == 0.0f && streak == 0) {
                send(TreadmillPacket.Step.MISSED);
            }
        }
    }

    @Mod.EventBusSubscriber(modid = FiskHeroesMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class Hud {
        @SubscribeEvent
        public static void register(RegisterGuiOverlaysEvent event) {
            event.registerAboveAll("treadmill", (gui, graphics, partialTick, width, height) ->
                    draw(graphics, width, partialTick));
        }

        private static void draw(GuiGraphics graphics, int width, float partialTick) {
            Minecraft mc = Minecraft.getInstance();
            if (ridden == null || mc.player == null || mc.options.hideGui) {
                return;
            }
            IHeroData data = HeroDataProvider.get(mc.player).orElse(null);
            if (data == null) {
                return;
            }
            int x = width / 2, y = 10, level = data.getInt(SpeedExperience.KEY_LEVEL);
            int filled = (int) (data.getFloat(SpeedExperience.KEY_BAR) * 183);
            graphics.blit(ICONS, x - 91, y, 0, 9, 182, 5);
            if (filled > 0) {
                graphics.blit(ICONS, x - 91, y, 0, 14, filled, 5);
            }
            if (level > 0) {
                String text = Integer.toString(level);
                outlined(graphics, text, x - (mc.font.width(text) + 8) / 2, y - 1, 16566021);
            }
            graphics.blit(ICONS, x - 45, y + 12, 0, 19, 91, 5);
            graphics.blit(ICONS, x - 45, y + 12, 0, 24, (int) (Mth.lerp(partialTick, prevTimer, timer) * 91), 5);
            Component key = (nextRight ? mc.options.keyRight : mc.options.keyLeft).getTranslatedKeyMessage();
            outlined(graphics, key.getString(), x - 48 - mc.font.width(key), y + 11, -1);
            outlined(graphics, Component.translatable("gui.treadmill.streak", streak, needed()).getString(), x + 50, y + 11, -1);
        }

        private static void outlined(GuiGraphics graphics, String text, int x, int y, int color) {
            var font = Minecraft.getInstance().font;
            for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                graphics.drawString(font, text, x + d[0], y + d[1], 0, false);
            }
            graphics.drawString(font, text, x, y, color, false);
        }
    }

    /** The model about the near block's middle, the belt {@code run} strides on. */
    private static void draw(float run, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (model == null) {
            model = TreadmillModel.bake();
        }
        float f = run % 1.0f, turn = Mth.PI / 4 * f;
        TreadmillModel.track1(model).z = 11.0f - f;
        TreadmillModel.track21(model).xRot = turn;
        TreadmillModel.track25(model).xRot = Mth.PI / 4 - turn;
        TreadmillModel.track46(model).xRot = turn;
        pose.scale(1.225f, 1.225f, 1.225f);
        pose.translate(0.0f, -0.275f, 0.1f);
        model.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)), light, overlay);
    }

    private static final class Belt implements BlockEntityRenderer<TreadmillBlockEntity> {
        @Override
        public void render(TreadmillBlockEntity treadmill, float partialTick, PoseStack pose, MultiBufferSource buffers,
                           int light, int overlay) {
            if (!treadmill.getBlockState().hasProperty(TreadmillBlock.FACING)) {
                return;
            }
            pose.pushPose();
            pose.translate(0.5, 1.5, 0.5);
            pose.scale(1.0f, -1.0f, -1.0f);
            // 1.7.10 metadata counted the quarter turns from south
            pose.mulPose(Axis.YP.rotationDegrees(treadmill.getBlockState().getValue(TreadmillBlock.FACING).toYRot() + 180));
            draw(Mth.lerp(partialTick, treadmill.prevProgress, treadmill.progress) * 2.0f, pose, buffers, light, overlay);
            pose.popPose();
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
                            pose.translate(0.5, 1.5, 0.5);
                            pose.scale(1.0f, -1.0f, -1.0f);
                            draw(0, pose, buffers, light, overlay);
                            pose.popPose();
                        }
                    };
                }
                return renderer;
            }
        };
    }
}

package com.fiskmods.heroes.client.stand;

import com.fiskmods.heroes.common.block.BlocksItemsModule;
import com.fiskmods.heroes.common.block.DisplayStandBlock;
import com.fiskmods.heroes.common.tileentity.DisplayStandBlockEntity;
import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/** Original {@code RenderDisplayStand}: a mannequin, and the suit worn by a stand-in nobody sees. */
public class StandRenderer implements BlockEntityRenderer<DisplayStandBlockEntity> {
    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS,
            EquipmentSlot.FEET, EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND};
    private static final Map<DisplayStandBlockEntity, RemotePlayer> WEARERS = new WeakHashMap<>();
    private static ModelPart mannequin;

    public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(BlocksItemsModule.DISPLAY_STAND_BE.get(), context -> new StandRenderer());
    }

    /** The 1.7.10 biped with a 64x64 skin: no outer layers but the hat, half a pixel out. */
    private static ModelPart mannequin() {
        if (mannequin == null) {
            MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0.0f);
            mesh.getRoot().addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(32, 48)
                    .addBox(-1, -2, -2, 4, 12, 4), PartPose.offset(5, 2, 0));
            mesh.getRoot().addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(16, 48)
                    .addBox(-2, 0, -2, 4, 12, 4), PartPose.offset(1.9f, 12, 0));
            mannequin = LayerDefinition.create(mesh, 64, 64).bakeRoot();
            mannequin.getChild("right_arm").zRot = 0.1f; // the idle arms of a biped that was never animated
            mannequin.getChild("left_arm").zRot = -0.1f;
        }
        return mannequin;
    }

    /** Feet at the origin, facing south. */
    static void drawMannequin(BlockState state, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (!(state.getBlock() instanceof DisplayStandBlock stand)) {
            return;
        }
        ResourceLocation texture = new ResourceLocation("fiskheroes",
                "textures/models/tiles/display_stand/" + stand.texture(state) + ".png");
        pose.pushPose();
        pose.translate(0.0, 1.49, 0.0);
        pose.scale(1.0f, -1.0f, -1.0f);
        pose.scale(0.9375f, 0.9375f, 0.9375f);
        pose.translate(0.0f, 0.0921875f, 0.0f);
        mannequin().render(pose, buffers.getBuffer(RenderType.entityTranslucent(texture)), light, overlay);
        pose.popPose();
    }

    @Override
    public void render(DisplayStandBlockEntity stand, float partialTick, PoseStack pose, MultiBufferSource buffers,
                       int light, int overlay) {
        BlockState state = stand.getBlockState();
        if (!(state.getBlock() instanceof DisplayStandBlock block) || block.isHolographic()
                || !(stand.getLevel() instanceof ClientLevel level)) {
            return;
        }
        float yaw = state.getValue(DisplayStandBlock.FACING).toYRot() + stand.getRotationStep() * 22.5f;
        // The block entity's own light is that of the floor; the mannequin stands mostly in the block above
        light = net.minecraft.client.renderer.LevelRenderer.getLightColor(level, stand.getBlockPos().above());
        pose.pushPose();
        pose.translate(0.5, 0.0, 0.5);
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-yaw));
        drawMannequin(state, pose, buffers, light, overlay);
        pose.popPose();

        RemotePlayer wearer = wearer(level, stand, yaw);
        boolean worn = false;
        for (int i = 0; i < SLOTS.length; i++) {
            ItemStack stack = stand.getItem(i);
            worn |= !stack.isEmpty();
            if (wearer.getItemBySlot(SLOTS[i]) != stack) {
                wearer.setItemSlot(SLOTS[i], stack);
            }
        }
        if (worn) {
            EntityRenderDispatcher dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
            dispatcher.setRenderShadow(false);
            dispatcher.render(wearer, 0.0, 0.0, 0.0, yaw, partialTick, pose, buffers, light);
            dispatcher.setRenderShadow(true);
        }
        pose.popPose();
    }

    private static RemotePlayer wearer(ClientLevel level, DisplayStandBlockEntity stand, float yaw) {
        RemotePlayer wearer = WEARERS.get(stand);
        if (wearer == null || wearer.level() != level) {
            wearer = new RemotePlayer(level, new GameProfile(UUID.randomUUID(), "display_stand"));
            wearer.setInvisible(true);
            WEARERS.put(stand, wearer);
        }
        var pos = stand.getBlockPos();
        wearer.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        wearer.xo = wearer.xOld = wearer.getX();
        wearer.yo = wearer.yOld = wearer.getY();
        wearer.zo = wearer.zOld = wearer.getZ();
        wearer.yBodyRot = wearer.yBodyRotO = wearer.yHeadRot = wearer.yHeadRotO = yaw;
        wearer.setOnGround(true);
        wearer.tickCount = stand.isIdleAnimations() ? (int) level.getGameTime() : 0;
        return wearer;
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
                            if (stack.getItem() instanceof BlockItem item) {
                                Block block = item.getBlock();
                                BlockState state = block.defaultBlockState();
                                if (block instanceof DisplayStandBlock stand) {
                                    state = stand.withVariant(state, DisplayStandBlock.variant(stack, stand));
                                }
                                pose.pushPose();
                                pose.translate(0.5, 0.0, 0.5);
                                drawMannequin(state, pose, buffers, light, OverlayTexture.NO_OVERLAY);
                                pose.popPose();
                            }
                        }
                    };
                }
                return renderer;
            }
        };
    }
}

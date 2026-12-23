package com.fiskmods.heroes.client.render;

import com.fiskmods.fsk.FskEvalContext;
import com.fiskmods.heroes.client.animation.HeroPoseEvaluator;
import com.fiskmods.heroes.client.pack.HeroRenderer;
import com.fiskmods.heroes.client.pack.HeroRendererRegistry;
import com.fiskmods.heroes.client.pack.RenderEntityProxy;
import com.fiskmods.heroes.client.pack.RenderScriptObjects;
import com.fiskmods.heroes.common.data.HeroDataImpl;
import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroHelper;
import com.fiskmods.heroes.common.item.SuperheroArmorItem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.ItemStack;

/**
 * Draws the worn suit the way the original {@code ModelBipedMultiLayer} did, helmet to boots, each piece's texture and
 * lights followed by its effects, then the forcefield and active beams.
 */
public class HeroArmorLayer<T extends LivingEntity, M extends HumanoidModel<T>> extends RenderLayer<T, M> {
    private static final HeroDataImpl FALLBACK_DATA = new HeroDataImpl();
    private static final EquipmentSlot[] RENDER_SLOTS = new EquipmentSlot[]{
            EquipmentSlot.HEAD,
            EquipmentSlot.CHEST,
            EquipmentSlot.LEGS,
            EquipmentSlot.FEET
    };

    private final M armorModel;

    public HeroArmorLayer(RenderLayerParent<T, M> parent, M armorModel) {
        super(parent);
        this.armorModel = armorModel;
    }

    @Override
    public void render(
            PoseStack poseStack,
            MultiBufferSource source,
            int packedLight,
            T entity,
            float limbSwing,
            float limbSwingAmount,
            float partialTick,
            float ageInTicks,
            float netHeadYaw,
            float headPitch
    ) {
        boolean hasAnySuitPiece = false;
        for (EquipmentSlot slot : RENDER_SLOTS) {
            if (SuperheroArmorItem.getHero(entity.getItemBySlot(slot)) != null) {
                hasAnySuitPiece = true;
                break;
            }
        }
        if (!hasAnySuitPiece) {
            return;
        }
        if (entity instanceof Player wearer
                && com.fiskmods.heroes.common.hero.modifier.combat.ShapeShiftingModifier.disguiseOf(wearer) != null) {
            return;
        }
        float shown = entity instanceof Player player ? SuitInvisibility.alpha(player) : 1.0f;
        if (shown <= 0.0f) {
            return;
        }
        MultiBufferSource buffers = shown < 1.0f ? SuitInvisibility.faded(source, shown) : source;

        IHeroData data = HeroDataProvider.get(entity).orElse(FALLBACK_DATA);
        RenderEntityProxy proxy = ClientRenderEntityBridge.createRenderProxy(entity, data, partialTick);

        this.getParentModel().copyPropertiesTo(armorModel);
        syncPlayerOuterLayerPoses(armorModel);

        Hero fullHero = HeroHelper.getHero(entity);
        HeroRenderer fullRenderer = fullHero != null ? HeroRendererRegistry.get(fullHero.getId()) : null;

        // Apply hero custom .fsk animations only as fallback if HumanoidModelMixin pose callback is not active
        if (fullRenderer != null && !fullRenderer.getCustomAnimations().isEmpty()
                && com.fiskmods.heroes.common.hook.MixinHooks.getPoseCallbackCount() == 0) {
            applyAnimations(fullRenderer, armorModel, entity, data, proxy, limbSwing, limbSwingAmount, partialTick);
        }

        float opacity = 1.0f;
        if (fullRenderer != null) {
            RenderScriptObjects.RenderProperty opacityProp = fullRenderer.findProperty("fiskheroes:opacity");
            if (opacityProp != null && opacityProp.isConditionMet(proxy)) {
                opacity = (float) Math.max(0.0, Math.min(1.0, opacityProp.resolveOpacity(proxy, "CHESTPLATE")));
            }
        }

        if (opacity >= 1.0f && shown >= 1.0f) {
            renderFlatHat(poseStack, buffers, packedLight, entity);
        }
        int overlay = LivingEntityRenderer.getOverlayCoords(entity, 0.0f); // the suit flashes red with its wearer

        for (EquipmentSlot slot : RENDER_SLOTS) {
            ItemStack stack = entity.getItemBySlot(slot);
            Hero slotHero = SuperheroArmorItem.getHero(stack);
            if (slotHero == null) continue;
            HeroRenderer slotRenderer = HeroRendererRegistry.get(slotHero.getId());
            String layerName = toRenderLayerName(slot);

            if (slotRenderer != null) {
                applySlotPartVisibility(armorModel, slotRenderer, layerName);
            } else {
                applyDefaultSlotVisibility(armorModel, layerName);
            }

            if (opacity > 0.01f) {
                HeroArmorTextures textures = HeroArmorTextures.resolve(slotRenderer, proxy, slotHero, slot);
                textures.draw(buffers, packedLight, overlay, opacity, (vc, light, hurt, alpha) ->
                        armorModel.renderToBuffer(poseStack, vc, light, hurt, 1f, 1f, 1f, alpha));
                if (stack.hasFoil() && textures.base() != null) {
                    armorModel.renderToBuffer(poseStack, buffers.getBuffer(RenderType.armorEntityGlint()), packedLight,
                            OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, opacity);
                }
            }

            if (slotRenderer != null) {
                HeroEffectsRenderer.renderEffects(poseStack, buffers, packedLight, armorModel, slotRenderer, proxy, layerName, false, ageInTicks);
            }
        }

        // Render bound forcefields & active beams when full suit is active
        if (fullRenderer != null) {
            RenderScriptObjects.RenderProperty ff = fullRenderer.findProperty("fiskheroes:forcefield");
            if (ff != null && ff.isConditionMet(proxy) && ff.opacity > 0.01) {
                poseStack.pushPose();
                poseStack.translate(ff.offsetX / 16.0, ff.offsetY / 16.0, ff.offsetZ / 16.0);
                poseStack.mulPose(com.mojang.math.Axis.ZP.rotationDegrees((float) ff.rotZ));
                poseStack.mulPose(com.mojang.math.Axis.YP.rotationDegrees((float) ff.rotY));
                poseStack.mulPose(com.mojang.math.Axis.XP.rotationDegrees((float) ff.rotX));
                BeamTrailRenderer.renderForceFieldSphere(poseStack, buffers, ff.color.rgb, (float) ff.opacity, (float) ff.scale, ff.shapeSlices, ff.shapeStacks);
                poseStack.popPose();
            }
            HeroEffectsRenderer.renderActiveBeams(poseStack, buffers, armorModel, fullRenderer, entity, data, proxy, false, ageInTicks);
            // The arms are drawn in the world later; they only need to know how the back is posed
            com.fiskmods.heroes.client.render.effect.TentacleEffectRenderer.captureBody(entity, armorModel.body);
            com.fiskmods.heroes.client.render.projectile.BonePoses.capture(entity, armorModel, poseStack, partialTick);
        }
    }

    private static <T extends LivingEntity, M extends HumanoidModel<T>> void applyAnimations(
            HeroRenderer renderer,
            M model,
            T entity,
            IHeroData data,
            RenderEntityProxy proxy,
            float limbSwing,
            float limbSwingAmount,
            float partialTick
    ) {
        FskEvalContext ctx = new FskEvalContext();
        HeroPoseEvaluator.seedHumanoidBones(ctx, model);
        ClientRenderEntityBridge.populateFskContext(ctx, entity, data, limbSwing, limbSwingAmount, partialTick);
        HeroPoseEvaluator.evaluateWithEvents(renderer, data, proxy, ctx);
        HeroPoseEvaluator.applyToHumanoidModel(ctx, model);
        syncPlayerOuterLayerPoses(model);
    }

    /** Original {@code fixHatLayer}: the skin's hat layer drawn just off the head, under the suit. */
    private void renderFlatHat(PoseStack poseStack, MultiBufferSource buffers, int packedLight, T entity) {
        if (entity instanceof AbstractClientPlayer player && player.isModelPartShown(PlayerModelPart.HAT)
                && hasFixedHatLayer(player) && this.getParentModel().head.visible) {
            ModelPart hat = HeroArmorModel.flatHat();
            hat.copyFrom(this.getParentModel().head);
            hat.render(poseStack, buffers.getBuffer(RenderType.entityTranslucent(player.getSkinTextureLocation())),
                    packedLight, LivingEntityRenderer.getOverlayCoords(entity, 0.0f));
        }
    }

    /** Whether any worn piece flattens the hat layer of the skin beneath it. */
    static boolean hasFixedHatLayer(LivingEntity entity) {
        for (EquipmentSlot slot : RENDER_SLOTS) {
            Hero hero = SuperheroArmorItem.getHero(entity.getItemBySlot(slot));
            HeroRenderer renderer = hero == null ? null : HeroRendererRegistry.get(hero.getId());
            if (renderer != null && renderer.hasFixedHatLayer(toRenderLayerName(slot))) {
                return true;
            }
        }
        return false;
    }

    private static void syncPlayerOuterLayerPoses(HumanoidModel<?> model) {
        if (model instanceof PlayerModel<?> pm) {
            pm.jacket.copyFrom(pm.body);
            pm.leftSleeve.copyFrom(pm.leftArm);
            pm.rightSleeve.copyFrom(pm.rightArm);
            pm.leftPants.copyFrom(pm.leftLeg);
            pm.rightPants.copyFrom(pm.rightLeg);
        }
    }

    private static void applySlotPartVisibility(HumanoidModel<?> model, HeroRenderer renderer, String layerName) {
        model.setAllVisible(false);
        // The overlay follows its part: "headwear" alone shows nothing, as in the original
        model.head.visible = renderer.isModelPartVisible(layerName, "head");
        model.hat.visible = model.head.visible;
        model.body.visible = renderer.isModelPartVisible(layerName, "body");
        model.rightArm.visible = renderer.isModelPartVisible(layerName, "rightArm");
        model.leftArm.visible = renderer.isModelPartVisible(layerName, "leftArm");
        model.rightLeg.visible = renderer.isModelPartVisible(layerName, "rightLeg");
        model.leftLeg.visible = renderer.isModelPartVisible(layerName, "leftLeg");
        syncPlayerOuterLayers(model);
    }

    private static void applyDefaultSlotVisibility(HumanoidModel<?> model, String layerName) {
        model.setAllVisible(false);
        switch (layerName) {
            case "HELMET" -> {
                model.head.visible = true;
                model.hat.visible = true;
            }
            case "CHESTPLATE" -> {
                model.body.visible = true;
                model.rightArm.visible = true;
                model.leftArm.visible = true;
            }
            case "LEGGINGS" -> {
                model.body.visible = true;
                model.rightLeg.visible = true;
                model.leftLeg.visible = true;
            }
            case "BOOTS" -> {
                model.rightLeg.visible = true;
                model.leftLeg.visible = true;
            }
            default -> model.setAllVisible(true);
        }
        syncPlayerOuterLayers(model);
    }

    private static void syncPlayerOuterLayers(HumanoidModel<?> model) {
        if (model instanceof PlayerModel<?> pm) {
            pm.jacket.visible = model.body.visible;
            pm.rightSleeve.visible = model.rightArm.visible;
            pm.leftSleeve.visible = model.leftArm.visible;
            pm.rightPants.visible = model.rightLeg.visible;
            pm.leftPants.visible = model.leftLeg.visible;
        }
    }

    private static String toRenderLayerName(EquipmentSlot slot) {
        return switch (slot) {
            case HEAD -> "HELMET";
            case CHEST -> "CHESTPLATE";
            case LEGS -> "LEGGINGS";
            case FEET -> "BOOTS";
            default -> "CHESTPLATE";
        };
    }
}

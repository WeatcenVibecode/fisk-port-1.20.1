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
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;

/**
 * 1.20.1 {@link RenderLayer} responsible for rendering Rhino-scripted 64x64 hero armor layers,
 * emissive light masks, {@code .fsk} pose overrides, Tabula attachments, capes, wings,
 * beams, and forcefields.
 */
public class HeroArmorLayer<T extends LivingEntity, M extends HumanoidModel<T>> extends RenderLayer<T, M> {
    private static final HeroDataImpl FALLBACK_DATA = new HeroDataImpl();
    private static final EquipmentSlot[] RENDER_SLOTS = new EquipmentSlot[]{
            EquipmentSlot.LEGS,
            EquipmentSlot.FEET,
            EquipmentSlot.CHEST,
            EquipmentSlot.HEAD
    };

    private final M innerArmorModel;
    private final M outerArmorModel;

    public HeroArmorLayer(RenderLayerParent<T, M> parent, M armorModel) {
        this(parent, armorModel, armorModel);
    }

    public HeroArmorLayer(RenderLayerParent<T, M> parent, M innerArmorModel, M outerArmorModel) {
        super(parent);
        this.innerArmorModel = innerArmorModel;
        this.outerArmorModel = outerArmorModel;
    }

    @Override
    public void render(
            PoseStack poseStack,
            MultiBufferSource buffers,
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

        IHeroData data = HeroDataProvider.get(entity).orElse(FALLBACK_DATA);
        RenderEntityProxy proxy = ClientRenderEntityBridge.createRenderProxy(entity, data, partialTick);

        this.getParentModel().copyPropertiesTo(innerArmorModel);
        syncPlayerOuterLayerPoses(innerArmorModel);
        if (outerArmorModel != innerArmorModel) {
            this.getParentModel().copyPropertiesTo(outerArmorModel);
            syncPlayerOuterLayerPoses(outerArmorModel);
        }

        Hero fullHero = HeroHelper.getHero(entity);
        HeroRenderer fullRenderer = fullHero != null ? HeroRendererRegistry.get(fullHero.getId()) : null;

        // Apply hero custom .fsk animations only as fallback if HumanoidModelMixin pose callback is not active
        if (fullRenderer != null && !fullRenderer.getCustomAnimations().isEmpty()
                && com.fiskmods.heroes.common.hook.MixinHooks.getPoseCallbackCount() == 0) {
            applyAnimations(fullRenderer, outerArmorModel, entity, data, proxy, limbSwing, limbSwingAmount, partialTick);
            if (innerArmorModel != outerArmorModel) {
                applyAnimations(fullRenderer, innerArmorModel, entity, data, proxy, limbSwing, limbSwingAmount, partialTick);
            }
        }

        float opacity = 1.0f;
        if (fullRenderer != null) {
            RenderScriptObjects.RenderProperty opacityProp = fullRenderer.findProperty("fiskheroes:opacity");
            if (opacityProp != null && opacityProp.isConditionMet(proxy)) {
                opacity = (float) Math.max(0.0, Math.min(1.0, opacityProp.resolveOpacity(proxy, "CHESTPLATE")));
            }
        }

        ResourceManager resourceManager = Minecraft.getInstance().getResourceManager();

        for (EquipmentSlot slot : RENDER_SLOTS) {
            Hero slotHero = SuperheroArmorItem.getHero(entity.getItemBySlot(slot));
            if (slotHero == null) continue;
            HeroRenderer slotRenderer = HeroRendererRegistry.get(slotHero.getId());

            M slotModel = (slot == EquipmentSlot.LEGS) ? innerArmorModel : outerArmorModel;
            String layerName = toRenderLayerName(slot);

            if (slotRenderer != null) {
                applySlotPartVisibility(slotModel, slotRenderer, layerName);
            } else {
                applyDefaultSlotVisibility(slotModel, layerName);
            }

            if (opacity > 0.01f) {
                ResourceLocation tex = slotRenderer != null ? slotRenderer.resolveTexture(proxy, layerName) : null;
                if (tex != null) {
                    tex = DynamicTxTextureManager.resolve(tex, proxy);
                }
                if (tex == null || (!DynamicTxTextureManager.isGenerated(tex) && resourceManager.getResource(tex).isEmpty())) {
                    tex = SuperheroArmorItem.resolveFallbackHeroTexture(slotHero, slot);
                }
                if (tex != null && (DynamicTxTextureManager.isGenerated(tex) || resourceManager.getResource(tex).isPresent())) {
                    VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(tex));
                    slotModel.renderToBuffer(poseStack, vc, packedLight, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, opacity);
                }

                ResourceLocation lightsTex = slotRenderer != null ? slotRenderer.resolveLightsTexture(proxy, layerName) : null;
                if (lightsTex != null) {
                    lightsTex = DynamicTxTextureManager.resolve(lightsTex, proxy);
                }
                if (lightsTex != null && (DynamicTxTextureManager.isGenerated(lightsTex) || resourceManager.getResource(lightsTex).isPresent())) {
                    if (slot == EquipmentSlot.HEAD && lightsTex.getPath().contains("mysterio_mask")) {
                        // Mysterio's fishbowl mask is translucent pearlescent glass, NOT additive glow
                        VertexConsumer gvc = buffers.getBuffer(RenderType.entityTranslucent(lightsTex));
                        slotModel.renderToBuffer(poseStack, gvc, packedLight, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, opacity * 0.85f);
                        // Also render Mysterio's green suit lights on the helmet layer so they stay lit while masked
                        ResourceLocation suitLights = new ResourceLocation(slotHero.getId().getNamespace(), "textures/heroes/mysterio_lights_layer1.png");
                        if (resourceManager.getResource(suitLights).isPresent()) {
                            VertexConsumer lvc = AdditiveVertexConsumer.of(buffers, suitLights);
                            slotModel.renderToBuffer(poseStack, lvc, 0xF000F0, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, opacity);
                        }
                    } else {
                        VertexConsumer lvc = AdditiveVertexConsumer.of(buffers, lightsTex);
                        slotModel.renderToBuffer(poseStack, lvc, 0xF000F0, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, opacity);
                    }
                }
            }

            if (slotRenderer != null) {
                HeroEffectsRenderer.renderEffects(poseStack, buffers, packedLight, slotModel, slotRenderer, proxy, layerName, false, ageInTicks);
            }
        }

        // Render bound forcefields & active beams when full suit is active
        if (fullRenderer != null) {
            RenderScriptObjects.RenderProperty ff = fullRenderer.findProperty("fiskheroes:forcefield");
            if (ff != null && ff.isConditionMet(proxy) && ff.opacity > 0.01) {
                poseStack.pushPose();
                poseStack.translate(ff.offsetX / 16.0, ff.offsetY / 16.0, ff.offsetZ / 16.0);
                BeamTrailRenderer.renderForceFieldSphere(poseStack, buffers, ff.color.rgb, (float) ff.opacity, (float) ff.scale, ff.shapeSlices, ff.shapeStacks);
                poseStack.popPose();
            }
            HeroEffectsRenderer.renderActiveBeams(poseStack, buffers, outerArmorModel, fullRenderer, entity, data, proxy, false, ageInTicks);
            HeroEffectsRenderer.renderTentacles(poseStack, buffers, packedLight, outerArmorModel, fullRenderer, proxy, data, entity, partialTick, ageInTicks);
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
        model.head.visible = renderer.isModelPartVisible(layerName, "head");
        model.hat.visible = renderer.isModelPartVisible(layerName, "headwear") || renderer.hasFixedHatLayer(layerName);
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

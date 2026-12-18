package com.fiskmods.heroes.client.render;

import com.fiskmods.fsk.FskEvalContext;
import com.fiskmods.heroes.client.animation.HeroPoseEvaluator;
import com.fiskmods.heroes.client.pack.HeroRenderer;
import com.fiskmods.heroes.client.pack.HeroRendererRegistry;
import com.fiskmods.heroes.client.pack.RenderEntityProxy;
import com.fiskmods.heroes.client.pack.RenderScriptObjects;
import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroHelper;
import com.fiskmods.heroes.common.item.SuperheroArmorItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;

/**
 * 1.20.1 {@link RenderLayer} responsible for rendering Rhino-scripted hero armor layers,
 * emissive light masks, {@code .fsk} pose overrides, Tabula attachments, capes, wings,
 * beams, and forcefields.
 */
public class HeroArmorLayer<T extends LivingEntity, M extends HumanoidModel<T>> extends RenderLayer<T, M> {
    private final M armorModel;

    public HeroArmorLayer(RenderLayerParent<T, M> parent, M armorModel) {
        super(parent);
        this.armorModel = armorModel;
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
        Hero hero = HeroHelper.getHero(entity);
        if (hero == null) {
            return;
        }
        HeroRenderer heroRenderer = HeroRendererRegistry.get(hero.getId());
        if (heroRenderer == null) {
            return;
        }

        IHeroData data = HeroDataProvider.get(entity).orElse(null);
        if (data == null) {
            return;
        }

        RenderEntityProxy proxy = ClientRenderEntityBridge.createRenderProxy(entity, data, partialTick);
        this.getParentModel().copyPropertiesTo(armorModel);

        // Apply hero custom .fsk animations on top of vanilla humanoid pose
        if (!heroRenderer.getCustomAnimations().isEmpty()) {
            FskEvalContext ctx = new FskEvalContext();
            HeroPoseEvaluator.seedHumanoidBones(ctx, armorModel);
            ClientRenderEntityBridge.populateFskContext(ctx, entity, data, limbSwing, limbSwingAmount, partialTick);
            HeroPoseEvaluator.evaluateAnimations(heroRenderer.getCustomAnimations().values(), proxy, ctx);
            HeroPoseEvaluator.applyToHumanoidModel(ctx, armorModel);
        }

        float opacity = 1.0f;
        RenderScriptObjects.RenderProperty opacityProp = heroRenderer.findProperty("fiskheroes:opacity");
        if (opacityProp != null && opacityProp.isConditionMet(proxy)) {
            opacity = (float) Math.max(0.0, Math.min(1.0, opacityProp.resolveOpacity(proxy, "CHESTPLATE")));
        }

        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            Hero slotHero = SuperheroArmorItem.getHero(entity.getItemBySlot(slot));
            if (slotHero == null) continue;
            HeroRenderer slotRenderer = HeroRendererRegistry.get(slotHero.getId());
            if (slotRenderer == null) continue;

            String layerName = toRenderLayerName(slot);
            applySlotPartVisibility(armorModel, slotRenderer, layerName);

            if (opacity > 0.01f) {
                ResourceLocation tex = slotRenderer.resolveTexture(proxy, layerName);
                if (tex != null) {
                    VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(tex));
                    armorModel.renderToBuffer(poseStack, vc, packedLight, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, opacity);
                }

                ResourceLocation lightsTex = slotRenderer.resolveLightsTexture(proxy, layerName);
                if (lightsTex != null) {
                    VertexConsumer lvc = buffers.getBuffer(RenderType.eyes(lightsTex));
                    armorModel.renderToBuffer(poseStack, lvc, 0xF000F0, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, opacity);
                }
            }

            HeroEffectsRenderer.renderEffects(poseStack, buffers, packedLight, armorModel, slotRenderer, proxy, layerName, false, ageInTicks);
        }

        // Render bound forcefields
        RenderScriptObjects.RenderProperty ff = heroRenderer.findProperty("fiskheroes:forcefield");
        if (ff != null && ff.isConditionMet(proxy) && ff.opacity > 0.01) {
            poseStack.pushPose();
            poseStack.translate(ff.offsetX / 16.0, ff.offsetY / 16.0, ff.offsetZ / 16.0);
            BeamTrailRenderer.renderForceFieldSphere(poseStack, buffers, ff.color.rgb, (float) ff.opacity, (float) ff.scale, ff.shapeSlices, ff.shapeStacks);
            poseStack.popPose();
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

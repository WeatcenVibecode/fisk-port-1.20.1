package com.fiskmods.heroes.client.render.effect;

import com.fiskmods.fsk.FskEvalContext;
import com.fiskmods.heroes.client.animation.HeroPoseEvaluator;
import com.fiskmods.heroes.client.model.TabulaModel;
import com.fiskmods.heroes.client.pack.HeroRenderer;
import com.fiskmods.heroes.client.pack.RenderEntityProxy;
import com.fiskmods.heroes.client.render.DynamicTxTextureManager;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import org.joml.Matrix4f;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Shared helpers for modular hero effect renderers (textures, anchors, Tabula bake cache, quads).
 */
public final class EffectRenderUtil {
    public static final ResourceLocation WHITE_TEX = new ResourceLocation("minecraft", "textures/misc/white.png");
    private static final Map<TabulaModel, TabulaModel.BakedTabulaModel> BAKED_CACHE = new WeakHashMap<>();

    private EffectRenderUtil() {}

    public static TabulaModel.BakedTabulaModel getOrBake(TabulaModel model) {
        return BAKED_CACHE.computeIfAbsent(model, TabulaModel::bake);
    }

    public static void evaluateTabulaAnimations(
            TabulaModel.BakedTabulaModel baked,
            java.util.Collection<? extends com.fiskmods.heroes.client.animation.AnimationResource> animations,
            RenderEntityProxy entityProxy
    ) {
        if (animations.isEmpty()) {
            return;
        }
        FskEvalContext ctx = new FskEvalContext();
        for (Map.Entry<String, ModelPart> partEntry : baked.getPartsByName().entrySet()) {
            String boneName = partEntry.getKey();
            if (boneName.contains("#")) continue;
            ModelPart part = partEntry.getValue();
            ctx.set(boneName + "_rotX", part.xRot);
            ctx.set(boneName + "_rotY", part.yRot);
            ctx.set(boneName + "_rotZ", part.zRot);
            ctx.set(boneName + "_posX", part.x);
            ctx.set(boneName + "_posY", part.y);
            ctx.set(boneName + "_posZ", part.z);
        }
        HeroPoseEvaluator.evaluateAnimations(List.copyOf(animations), entityProxy, ctx);
        HeroPoseEvaluator.applyToNamedParts(ctx, baked.getPartsByName());
    }

    @Nullable
    public static ResourceLocation resolveAvailableTexture(
            HeroRenderer heroRenderer,
            RenderEntityProxy entityProxy,
            @Nullable String textureKey
    ) {
        ResourceLocation tex = heroRenderer.resolveTextureKey(textureKey);
        if (tex == null) {
            return null;
        }
        tex = DynamicTxTextureManager.resolve(tex, entityProxy);
        if (DynamicTxTextureManager.isGenerated(tex)) {
            return tex;
        }
        ResourceManager rm = Minecraft.getInstance().getResourceManager();
        return rm.getResource(tex).isPresent() ? tex : null;
    }

    @Nullable
    public static ResourceLocation resolveLayerTexture(
            HeroRenderer heroRenderer,
            RenderEntityProxy entityProxy,
            String renderLayer
    ) {
        ResourceLocation tex = heroRenderer.resolveTexture(entityProxy, renderLayer);
        if (tex == null) return null;
        tex = DynamicTxTextureManager.resolve(tex, entityProxy);
        if (DynamicTxTextureManager.isGenerated(tex)) return tex;
        ResourceManager rm = Minecraft.getInstance().getResourceManager();
        return rm.getResource(tex).isPresent() ? tex : null;
    }

    @Nullable
    public static ResourceLocation resolveLayerLightsTexture(
            HeroRenderer heroRenderer,
            RenderEntityProxy entityProxy,
            String renderLayer
    ) {
        ResourceLocation tex = heroRenderer.resolveLightsTexture(entityProxy, renderLayer);
        if (tex == null) return null;
        tex = DynamicTxTextureManager.resolve(tex, entityProxy);
        if (DynamicTxTextureManager.isGenerated(tex)) return tex;
        ResourceManager rm = Minecraft.getInstance().getResourceManager();
        return rm.getResource(tex).isPresent() ? tex : null;
    }

    public static String mirrorAnchor(String anchor) {
        return switch (anchor) {
            case "rightArm" -> "leftArm";
            case "leftArm" -> "rightArm";
            case "rightLeg" -> "leftLeg";
            case "leftLeg" -> "rightLeg";
            default -> anchor;
        };
    }

    @Nullable
    public static ModelPart resolveAnchorPart(@Nullable HumanoidModel<?> model, String anchor) {
        if (model == null) return null;
        return switch (anchor) {
            case "head" -> model.head;
            case "body" -> model.body;
            case "rightArm" -> model.rightArm;
            case "leftArm" -> model.leftArm;
            case "rightLeg" -> model.rightLeg;
            case "leftLeg" -> model.leftLeg;
            default -> model.body;
        };
    }

    public static double[] toDoubleTriple(@Nullable Object raw, double def) {
        double[] out = new double[]{def, def, def};
        if (raw instanceof List<?> list) {
            for (int i = 0; i < Math.min(3, list.size()); i++) {
                if (list.get(i) instanceof Number n) {
                    out[i] = n.doubleValue();
                }
            }
        } else if (raw instanceof double[] arr) {
            System.arraycopy(arr, 0, out, 0, Math.min(3, arr.length));
        }
        return out;
    }

    public static void drawTexturedQuad(
            VertexConsumer vc,
            Matrix4f mat,
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            float x2, float y2, float z2,
            float x3, float y3, float z3,
            float u0, float v0, float u1, float v1,
            float r, float g, float b, float a,
            int light
    ) {
        vc.vertex(mat, x0, y0, z0).color(r, g, b, a).uv(u0, v0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(0f, 0f, 1f).endVertex();
        vc.vertex(mat, x1, y1, z1).color(r, g, b, a).uv(u0, v1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(0f, 0f, 1f).endVertex();
        vc.vertex(mat, x2, y2, z2).color(r, g, b, a).uv(u1, v1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(0f, 0f, 1f).endVertex();
        vc.vertex(mat, x3, y3, z3).color(r, g, b, a).uv(u1, v0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(0f, 0f, 1f).endVertex();
    }
}

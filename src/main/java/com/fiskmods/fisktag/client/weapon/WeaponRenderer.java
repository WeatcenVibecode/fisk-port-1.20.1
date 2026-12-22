package com.fiskmods.fisktag.client.weapon;

import com.fiskmods.heroes.FiskHeroesMod;
import com.fiskmods.heroes.client.animation.HeroPoseEvaluator;
import com.fiskmods.heroes.client.model.BeamModelDefinition;
import com.fiskmods.heroes.client.model.RenderAssetsRegistry;
import com.fiskmods.heroes.client.model.TabulaModel;
import com.fiskmods.heroes.client.pack.RenderScriptEngine;
import com.fiskmods.heroes.client.pack.RenderScriptObjects;
import com.fiskmods.heroes.client.render.LegacyBeamRenderer;
import com.fiskmods.heroes.client.render.effect.EffectRenderUtil;
import com.fiskmods.fsk.FskEvalContext;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.Function;
import org.mozilla.javascript.Scriptable;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** One compiled weapon renderer script (original {@code WeaponRenderer}). */
public final class WeaponRenderer {
    private static final float PIXEL = 1.0f / 16.0f;

    private final ResourceLocation id;
    private final WeaponScript script;
    private final Scriptable scope;
    @Nullable private final Function renderFunction;
    private final Map<String, String> textures;
    private boolean failed;

    WeaponRenderer(ResourceLocation id, WeaponScript script, Scriptable scope, @Nullable Function renderFunction,
                   Map<String, String> textures) {
        this.id = id;
        this.script = script;
        this.scope = scope;
        this.renderFunction = renderFunction;
        this.textures = textures;
    }

    public WeaponScript script() {
        return script;
    }

    /** Whether the script's {@code render} has thrown; it is not called again after that. */
    public boolean hasFailed() {
        return failed;
    }

    /** A {@code loadTextures} key, resolved in {@code textures/fisktag/weapons/}. */
    @Nullable
    public ResourceLocation texture(@Nullable String key) {
        String path = key == null ? null : textures.get(key);
        if (path == null) {
            return null;
        }
        ResourceLocation raw = new ResourceLocation(path);
        return new ResourceLocation(raw.getNamespace(), "textures/fisktag/weapons/" + raw.getPath() + ".png");
    }

    /** Runs the script's {@code render}: it moves the pose and sets textures, opacity, overlay and line effects. */
    public void setup(WeaponEntity entity, GlProxy gl, String renderType, float scopeTimer, float recoil, boolean leftSide) {
        if (failed || renderFunction == null) {
            return;
        }
        Context cx = RenderScriptEngine.enterContext();
        try {
            renderFunction.call(cx, scope, scope, new Object[]{
                    Context.javaToJS(script, scope), Context.javaToJS(entity, scope), Context.javaToJS(gl, scope),
                    renderType, (double) scopeTimer, (double) recoil, leftSide});
        } catch (Exception e) {
            failed = true;
            FiskHeroesMod.LOGGER.error("[FiskTag] Weapon renderer {} failed", id, e);
        } finally {
            Context.exit();
        }
    }

    public void render(PoseStack pose, MultiBufferSource buffers, @Nullable LivingEntity entity, String renderType,
                       float scopeTimer, float recoil, boolean leftSide, int light, float partialTick) {
        pose.pushPose();
        WeaponEntity view = new WeaponEntity(entity, partialTick);
        setup(view, new GlProxy(pose, leftSide), renderType, scopeTimer, recoil, leftSide);
        float opacity = (float) Math.min(1.0, script.opacity);
        RenderScriptObjects.ModelResource model = script.model;
        if (model != null && model.definition != null && opacity > 0) {
            TabulaModel.BakedTabulaModel baked = EffectRenderUtil.getOrBake(model.definition);
            baked.resetPoses();
            animate(baked, model.animations, view);
            ModelPart root = baked.getRoot();
            ResourceLocation base = texture(model.texture.baseKey);
            ResourceLocation lights = texture(model.texture.lightsKey);
            if (base != null) {
                RenderType type = opacity < 1 ? RenderType.entityTranslucent(base) : RenderType.entityCutoutNoCull(base);
                root.render(pose, buffers.getBuffer(type), light, OverlayTexture.NO_OVERLAY, 1, 1, 1, opacity);
            }
            if (lights != null) {
                // Unlit and alpha blended like TexturePair.renderLights; "eyes" would add the white of clear pixels
                root.render(pose, buffers.getBuffer(RenderType.text(lights)), 0xF000F0, OverlayTexture.NO_OVERLAY, 1, 1, 1, opacity);
            }
            float time = entity == null ? partialTick : entity.tickCount + partialTick;
            drawLines(pose, buffers, time);
            if (entity != null && !script.beams.isEmpty() && !leftSide && renderType.startsWith("EQUIPPED")) {
                WeaponMuzzle.drawn(entity, pose, root, renderType.equals("EQUIPPED_FIRST_PERSON"));
            }
        }
        for (WeaponResources.LineEffect line : script.lines) {
            line.pending = false;
        }
        pose.popPose();
    }

    private static void animate(TabulaModel.BakedTabulaModel baked,
                                List<RenderScriptObjects.JsAnimationResource> animations, WeaponEntity entity) {
        if (animations.isEmpty()) {
            return;
        }
        FskEvalContext ctx = new FskEvalContext();
        baked.getPartsByName().forEach((name, part) -> {
            if (name.contains("#")) {
                return;
            }
            ctx.set(name + "_rotX", part.xRot);
            ctx.set(name + "_rotY", part.yRot);
            ctx.set(name + "_rotZ", part.zRot);
            ctx.set(name + "_posX", part.x);
            ctx.set(name + "_posY", part.y);
            ctx.set(name + "_posZ", part.z);
        });
        HeroPoseEvaluator.evaluateAnimations(new ArrayList<>(animations), entity, ctx);
        HeroPoseEvaluator.applyToNamedParts(ctx, baked.getPartsByName());
    }

    /** Original {@code WeaponLineEffect.renderAll}: every aspect of the beam along every line, grown by {@code progress}. */
    private void drawLines(PoseStack pose, MultiBufferSource buffers, float time) {
        for (WeaponResources.LineEffect effect : script.lines) {
            if (!effect.pending) {
                continue;
            }
            BeamModelDefinition beam = effect.beamRenderer != null && effect.beamRenderer.definition != null
                    ? effect.beamRenderer.definition : RenderAssetsRegistry.getBeam("fiskheroes:heat_vision");
            if (beam == null) {
                continue;
            }
            pose.pushPose();
            pose.translate(-effect.offset.x * PIXEL, effect.offset.y * PIXEL, effect.offset.z * PIXEL);
            if (effect.rotation.x != 0) pose.mulPose(Axis.XP.rotationDegrees((float) effect.rotation.x));
            if (effect.rotation.y != 0) pose.mulPose(Axis.YP.rotationDegrees((float) effect.rotation.y));
            if (effect.rotation.z != 0) pose.mulPose(Axis.ZP.rotationDegrees((float) effect.rotation.z));
            pose.scale((float) effect.scale.x, (float) effect.scale.y, (float) effect.scale.z);
            float alpha = (float) Math.min(1.0, effect.opacity);
            for (WeaponResources.Line line : effect.shape.lines) {
                Vec3 start = new Vec3(line.start.x, line.start.y, line.start.z).scale(PIXEL);
                Vec3 end = new Vec3(line.end.x, line.end.y, line.end.z).scale(PIXEL);
                end = start.lerp(end, Math.min(1.0, effect.progress));
                LegacyBeamRenderer.render(pose, buffers, beam, effect.color.rgb, (float) line.size[0], (float) line.size[1],
                        start, end, alpha, time, line.seed, PIXEL);
            }
            pose.popPose();
        }
    }

    /** The bound beam that is active for {@code entity}, with its colour; shots are drawn with it. */
    public List<Beam> activeBeams(LivingEntity entity, float partialTick) {
        List<Beam> out = new ArrayList<>();
        WeaponEntity view = new WeaponEntity(entity, partialTick);
        for (WeaponResources.BeamProperty property : script.beams) {
            if (property.constellation != null && property.beamRenderer != null && property.beamRenderer.definition != null
                    && property.isActive(view)) {
                out.add(new Beam(property.beamRenderer.definition, property.color.rgb, property.constellation.beams));
            }
        }
        return out;
    }

    public record Beam(BeamModelDefinition definition, int rgb, List<WeaponResources.Beam> entries) {}
}

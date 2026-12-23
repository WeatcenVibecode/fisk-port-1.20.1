package com.fiskmods.heroes.client.pack;

import com.fiskmods.heroes.FiskHeroesMod;
import com.fiskmods.heroes.client.animation.AnimationData;
import com.fiskmods.heroes.client.animation.AnimationRegistry;
import com.fiskmods.heroes.client.animation.AnimationResource;
import com.fiskmods.heroes.client.model.BeamModelDefinition;
import com.fiskmods.heroes.client.model.MeshDefinition;
import com.fiskmods.heroes.client.model.ParticleDefinitions;
import com.fiskmods.heroes.client.model.RenderAssetsRegistry;
import com.fiskmods.heroes.client.model.ShapeModelDefinition;
import com.fiskmods.heroes.client.model.TabulaModel;
import com.fiskmods.heroes.client.model.TrailModelDefinition;
import net.minecraft.resources.ResourceLocation;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.Function;
import org.mozilla.javascript.NativeArray;
import org.mozilla.javascript.Scriptable;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Runtime rendering objects exposed to FiskHeroes renderer JS scripts:
 * textures, colors, anchors, resources, effects, and bound properties.
 */
public final class RenderScriptObjects {
    private RenderScriptObjects() {}

    public static final class AnchorRef {
        public String bone = "body";
        public double offsetX, offsetY, offsetZ;
        public boolean ignored = false;

        public boolean hasMirror() {
            return "rightArm".equals(bone) || "leftArm".equals(bone) || "rightLeg".equals(bone) || "leftLeg".equals(bone);
        }

        public AnchorRef set(String bone) {
            this.bone = bone != null ? bone : "body";
            return this;
        }

        public AnchorRef ignoreAnchor(boolean flag) {
            this.ignored = flag;
            return this;
        }

        public AnchorRef set(String bone, Object offsetObj) {
            set(bone);
            if (offsetObj instanceof double[] arr && arr.length >= 3) {
                this.offsetX = arr[0];
                this.offsetY = arr[1];
                this.offsetZ = arr[2];
            } else if (offsetObj instanceof List<?> list && list.size() >= 3) {
                this.offsetX = ((Number) list.get(0)).doubleValue();
                this.offsetY = ((Number) list.get(1)).doubleValue();
                this.offsetZ = ((Number) list.get(2)).doubleValue();
            }
            return this;
        }
    }

    public static final class TextureRef {
        @Nullable public String baseKey;
        @Nullable public String lightsKey;

        public TextureRef set(@Nullable String baseKey) {
            this.baseKey = baseKey;
            this.lightsKey = null;
            return this;
        }

        public TextureRef set(@Nullable String baseKey, @Nullable String lightsKey) {
            this.baseKey = baseKey;
            this.lightsKey = lightsKey;
            return this;
        }
    }

    public static final class ColorRef {
        public int rgb = 0xFFFFFF;

        public boolean isNull() {
            return false;
        }

        public ColorRef setRGB(double r, double g, double b) {
            this.rgb = channel(r) << 16 | channel(g) << 8 | channel(b);
            return this;
        }

        public ColorRef setHSB(double hue, double saturation, double brightness) {
            this.rgb = java.awt.Color.HSBtoRGB((float) hue, (float) saturation, (float) brightness) & 0xFFFFFF;
            return this;
        }

        /** 0..1, as the original's {@code CachedColor}, or 0..255. */
        private static int channel(double value) {
            return (int) Math.max(0, Math.min(255, value <= 1.0 ? value * 255.0 : value));
        }

        public ColorRef set(Object val) {
            if (val instanceof Number n) {
                this.rgb = n.intValue();
            } else if (val != null) {
                this.rgb = BeamModelDefinition.parseHexColor(Context.toString(val), 0xFFFFFF);
            }
            return this;
        }
    }

    public static final class JsAnimationResource extends AnimationResource {
        private final Scriptable scope;

        public JsAnimationResource(String id, @Nullable com.fiskmods.fsk.FskAnimation anim, Scriptable scope) {
            super(id, anim);
            this.scope = scope;
        }

        public JsAnimationResource setData(org.mozilla.javascript.Function fn) {
            if (fn != null) {
                super.setData((entity, data) -> invokeJs(scope, fn, entity, data));
            }
            return this;
        }

        public JsAnimationResource setCondition(org.mozilla.javascript.Function fn) {
            if (fn != null) {
                super.setCondition(entity -> invokeJsBoolean(scope, fn, entity, true));
            }
            return this;
        }
    }

    public static final class AnimationEventResource {
        public record Entry(AnimationResource anim, double weight) {}
        public final List<Entry> entries = new ArrayList<>();
        /** Order against the other animations: lower plays first. */
        public double priority;

        public void bindAnimation(AnimationResource anim, double weight) {
            if (anim != null) {
                entries.add(new Entry(anim, weight));
            }
        }
    }

    public static final class BeamConstellationResource {
        public final List<Map<String, Object>> beams = new ArrayList<>();

        @SuppressWarnings("unchecked")
        public void bindBeam(Object entry) {
            if (entry instanceof Map<?, ?> map) {
                beams.add((Map<String, Object>) map);
            }
        }
    }

    public static final class BeamRendererResource {
        public final String id;
        @Nullable public final BeamModelDefinition definition;

        public BeamRendererResource(String id, @Nullable BeamModelDefinition definition) {
            this.id = id;
            this.definition = definition;
        }
    }

    public static final class CapePhysicsResource {
        private final Scriptable scope;
        // Defaults of the original CapePhysicsHolder
        public double weight = 1.4;
        public double maxFlare = 0.1;
        public double flareDegree = 1.0;
        public double flareFactor = 1.0;
        public double flareElasticity = 3.0;
        public double headingAngle = 90.0;
        public double restAngle = 0.0;
        public double restFlare = 0.0;
        public double idleFlutter = 0.15;
        public double flutterSpeed = 0.5;
        public double flutterFactor = 1.0;
        @Nullable private org.mozilla.javascript.Function tickHandler;

        public CapePhysicsResource(Scriptable scope) {
            this.scope = scope;
        }

        public void setTickHandler(org.mozilla.javascript.Function fn) {
            this.tickHandler = fn;
        }

        /** Original {@code CapePhysicsHolder} members some packs call; the port's cape needs neither. */
        public void setSlot(Object slot) {}

        public double getCurve(Object entity) {
            return 0.0;
        }

        public double getFlutter(Object entity) {
            if (tickHandler != null) {
                invokeJs(scope, tickHandler, entity);
            }
            if (entity instanceof RenderEntityProxy p && p.wearer() != null) {
                return com.fiskmods.heroes.client.render.effect.CapeSimulation.tick(p.wearer(), this).flutter(p.partialTicks());
            }
            return idleFlutter;
        }

        public double getFlare(Object entity) {
            if (entity instanceof RenderEntityProxy p && p.wearer() != null) {
                return com.fiskmods.heroes.client.render.effect.CapeSimulation.tick(p.wearer(), this).flare(p.partialTicks());
            }
            return restFlare;
        }
    }

    public static final class IconResource {
        public final String pattern;
        public IconResource(String pattern) { this.pattern = pattern; }
    }

    public static final class MeshResource {
        public final String id;
        @Nullable public final MeshDefinition definition;
        public final Map<String, Object> lastData = new LinkedHashMap<>();

        public MeshResource(String id, @Nullable MeshDefinition definition) {
            this.id = id;
            this.definition = definition;
        }

        public void setData(Object dataObj) {
            lastData.clear();
            if (dataObj instanceof Map<?, ?> map) {
                for (Map.Entry<?, ?> e : map.entrySet()) {
                    if (e.getKey() != null) {
                        lastData.put(e.getKey().toString(), e.getValue());
                    }
                }
            }
        }
    }

    public static final class ModelResource {
        public final String id;
        @Nullable public final TabulaModel definition;
        public final TextureRef texture = new TextureRef();
        public final List<JsAnimationResource> animations = new ArrayList<>();
        private final Scriptable scope;

        public ModelResource(String id, @Nullable TabulaModel definition, Scriptable scope) {
            this.id = id;
            this.definition = definition;
            this.scope = scope;
        }

        public JsAnimationResource bindAnimation(String animId) {
            JsAnimationResource res = new JsAnimationResource(animId, AnimationRegistry.get(animId), scope);
            animations.add(res);
            return res;
        }

        /** The original builds a mirrored copy here; effects mirror on their own via {@code mirror}. */
        public ModelResource generateMirror() { return this; }

        public double[] getCubeOffset(String... cubeNames) {
            if (definition == null || cubeNames == null || cubeNames.length == 0) {
                return new double[]{0.0, 0.0, 0.0};
            }
            double sx = 0, sy = 0, sz = 0;
            int found = 0;
            for (String target : cubeNames) {
                com.fiskmods.heroes.client.model.TabulaCube cube = findCube(definition.getRootCubes(), target);
                if (cube != null) {
                    sx += cube.getPosition()[0] + cube.getOffset()[0] + cube.getDimensions()[0] * 0.5;
                    sy += cube.getPosition()[1] + cube.getOffset()[1] + cube.getDimensions()[1] * 0.5;
                    sz += cube.getPosition()[2] + cube.getOffset()[2] + cube.getDimensions()[2] * 0.5;
                    found++;
                }
            }
            if (found == 0) return new double[]{0.0, 0.0, 0.0};
            return new double[]{sx / found, sy / found, sz / found};
        }

        @Nullable
        private static com.fiskmods.heroes.client.model.TabulaCube findCube(
                List<com.fiskmods.heroes.client.model.TabulaCube> cubes, String name) {
            for (var cube : cubes) {
                if (name.equals(cube.getName())) return cube;
                var nested = findCube(cube.getChildren(), name);
                if (nested != null) return nested;
            }
            return null;
        }
    }

    public static final class ParticleCloudResource {
        public final String id;
        @Nullable public final ParticleDefinitions.CloudDefinition definition;
        public ParticleCloudResource(String id, @Nullable ParticleDefinitions.CloudDefinition definition) {
            this.id = id;
            this.definition = definition;
        }
    }

    public static final class ParticleEmitterResource {
        public final String id;
        @Nullable public final ParticleDefinitions.EmitterDefinition definition;
        public ParticleEmitterResource(String id, @Nullable ParticleDefinitions.EmitterDefinition definition) {
            this.id = id;
            this.definition = definition;
        }
    }

    public static final class ShapeResource {
        public final String id;
        @Nullable public final ShapeModelDefinition definition;
        public final List<Map<String, Object>> boundLines = new ArrayList<>();

        public ShapeResource(String id, @Nullable ShapeModelDefinition definition) {
            this.id = id;
            this.definition = definition;
        }

        @SuppressWarnings("unchecked")
        public Object bindLine(Object entry) {
            if (entry instanceof Map<?, ?> map) {
                boundLines.add((Map<String, Object>) map);
            }
            return entry;
        }
    }

    public static final class TrailResource {
        public final String id;
        @Nullable public final TrailModelDefinition definition;
        public TrailResource(String id, @Nullable TrailModelDefinition definition) {
            this.id = id;
            this.definition = definition;
        }
    }

    /**
     * Draw snapshot captured whenever an effect's {@code render()} is invoked inside a hero script.
     */
    public record EffectDrawCall(
            String type,
            @Nullable String baseTextureKey,
            @Nullable String lightsTextureKey,
            String anchor,
            int colorRgb,
            double unfold,
            double opacity,
            double progress,
            double length,
            double width,
            double height,
            double scaleX,
            double scaleY,
            double scaleZ,
            double offsetX,
            double offsetY,
            double offsetZ,
            double rotX,
            double rotY,
            double rotZ,
            double curveX,
            double curveY,
            double angle,
            double inset,
            double extrude,
            double yOffset,
            String side,
            boolean mirror,
            boolean large,
            boolean ignoreAnchor,
            @Nullable ModelResource model,
            @Nullable MeshResource mesh,
            @Nullable ShapeResource shape,
            @Nullable BeamRendererResource beamRenderer,
            @Nullable IconResource icon,
            List<JsAnimationResource> animations,
            double flutter,
            double speedScale,
            double rigid,
            double shieldUnfold
    ) {}

    private static final ThreadLocal<List<EffectDrawCall>> ACTIVE_DRAW_COLLECTOR = new ThreadLocal<>();

    public static void beginRenderCollection(List<EffectDrawCall> collector) {
        ACTIVE_DRAW_COLLECTOR.set(collector);
    }

    public static void endRenderCollection() {
        ACTIVE_DRAW_COLLECTOR.remove();
    }

    public static final class RenderEffect {
        public final String type;
        private final Scriptable scope;
        public final TextureRef texture = new TextureRef();
        public final AnchorRef anchor = new AnchorRef();
        public final ColorRef color = new ColorRef();

        public double unfold = 1.0;
        public double opacity = 1.0;
        public double progress = 1.0;
        public double flutter = 1.0; // original HeroEffectBooster default
        public double speedScale = 1.0;
        public double length = 24.0;
        public double rigid = 0.0;
        public double shieldUnfold = 0.0;
        public double angle = 0.0;
        public double inset = 0.0;
        public double width = 1.0;
        public double height = 1.0;
        public double extrude = 0.0;
        public double yOffset = 0.0;
        public double offset = 0.0;
        public int segments = 1;
        public boolean mirror = false;
        public boolean large = false;
        public boolean firstPerson = false;
        public boolean ignoreAnchor = false;
        public String side = "BOTH";

        public double offsetX, offsetY, offsetZ;
        public double rotX, rotY, rotZ;
        public double scaleX = 1.0, scaleY = 1.0, scaleZ = 1.0;
        public double curveX, curveY;

        @Nullable public ModelResource model;
        @Nullable public MeshResource mesh;
        @Nullable public ShapeResource shape;
        @Nullable public BeamRendererResource beamRenderer;
        @Nullable public IconResource icon;
        public final List<JsAnimationResource> animations = new ArrayList<>();
        public final List<RenderEffect> includedEffects = new ArrayList<>();

        public RenderEffect(String type, Scriptable scope) {
            this.type = type;
            this.scope = scope;
            if ("fiskheroes:booster".equals(type)) {
                // HeroEffectBooster's default flame size
                this.width = 2.0;
                this.height = 4.0;
            } else if ("fiskheroes:cape".equals(type)) {
                this.width = 10.0;
                this.length = 24.0;
                this.anchor.set("body");
            } else if ("fiskheroes:ears".equals(type) || "fiskheroes:antennae".equals(type) || "fiskheroes:opening_mask".equals(type)) {
                this.anchor.set("head");
            } else if ("fiskheroes:chest".equals(type) || "fiskheroes:wings".equals(type) || "fiskheroes:wingsuit".equals(type)) {
                this.anchor.set("body");
            }
        }

        public RenderEffect setRotationOrder(String order) { return this; }
        public RenderEffect setModel(ModelResource model) { this.model = model; return this; }
        public RenderEffect setMesh(MeshResource mesh) { this.mesh = mesh; return this; }
        public RenderEffect setShape(ShapeResource shape) { this.shape = shape; return this; }
        public RenderEffect setRenderer(BeamRendererResource beam) { this.beamRenderer = beam; return this; }
        public RenderEffect setIcon(IconResource icon) { this.icon = icon; return this; }
        public RenderEffect setOffset(double x, double y, double z) { this.offsetX = x; this.offsetY = y; this.offsetZ = z; return this; }
        public RenderEffect setRotation(double rx, double ry, double rz) { this.rotX = rx; this.rotY = ry; this.rotZ = rz; return this; }
        public RenderEffect setScale(double s) { this.scaleX = this.scaleY = this.scaleZ = s; return this; }
        public RenderEffect setScale(double sx, double sy, double sz) { this.scaleX = sx; this.scaleY = sy; this.scaleZ = sz; return this; }
        public RenderEffect setCurve(double cx, double cy) { this.curveX = cx; this.curveY = cy; return this; }
        public RenderEffect setSize(double w, double h) { this.width = w; this.height = h; return this; }
        public RenderEffect setSide(String side) { this.side = side; return this; }
        public RenderEffect setExtrude(double e) { this.extrude = e; return this; }
        public RenderEffect setYOffset(double y) { this.yOffset = y; return this; }
        public RenderEffect setSegments(int segments) { this.segments = segments; return this; }
        public RenderEffect setFirstPerson(boolean fp) { this.firstPerson = fp; return this; }
        public RenderEffect ignoreAnchor(boolean flag) { this.ignoreAnchor = flag; this.anchor.ignored = flag; return this; }

        public RenderEffect includeEffects(Object... effects) {
            for (Object o : effects) {
                if (o instanceof RenderEffect re) {
                    includedEffects.add(re);
                }
            }
            return this;
        }

        public JsAnimationResource bindAnimation(String animId) {
            JsAnimationResource res = new JsAnimationResource(animId, AnimationRegistry.get(animId), scope);
            animations.add(res);
            return res;
        }

        public void render() {
            List<EffectDrawCall> collector = ACTIVE_DRAW_COLLECTOR.get();
            if (collector != null) {
                String baseKey = texture.baseKey != null ? texture.baseKey : (model != null ? model.texture.baseKey : null);
                String lightsKey = texture.lightsKey != null ? texture.lightsKey : (model != null ? model.texture.lightsKey : null);
                List<JsAnimationResource> anims = new ArrayList<>(animations);
                if (model != null) {
                    anims.addAll(model.animations);
                }
                collector.add(new EffectDrawCall(
                        type, baseKey, lightsKey, anchor.bone, color.rgb,
                        unfold, opacity, progress, length, width, height,
                        scaleX, scaleY, scaleZ, offsetX, offsetY, offsetZ,
                        rotX, rotY, rotZ, curveX, curveY,
                        angle, inset, extrude, yOffset, side != null ? side : "BOTH",
                        mirror, large, ignoreAnchor || anchor.ignored,
                        model, mesh, shape, beamRenderer, icon, anims, flutter, speedScale, rigid, shieldUnfold
                ));
            }
        }
    }

    public static final class RenderProperty {
        public final String type;
        private final Scriptable scope;
        public final ColorRef color = new ColorRef();
        public final ColorRef colorGeneric = new ColorRef();
        public final ColorRef colorEarthCrack = new ColorRef();
        public final ColorRef colorAtmosphere = new ColorRef();
        public final ColorRef colorWhip = new ColorRef();
        public final TextureRef texture = new TextureRef();
        public final AnchorRef anchor = new AnchorRef();

        // Night vision settings of the original, kept for packs that set them
        public boolean firstPersonOnly = false;
        public boolean underwaterOnly = false;
        public double fogStrength = 0.0;
        public double intensity = 0.0;
        public double factor = 1.0;
        public double opacity = 1.0;
        public String weaponType = "";
        public double segmentLength = 1.0;
        public int segments = 12;
        public int slotIndex = 0;
        public int shapeSlices = 16;
        public int shapeStacks = 16;
        public double rotX, rotY, rotZ;
        // Original RenderPropWebs
        public final TextureRef textureSmall = new TextureRef();
        public final TextureRef textureLarge = new TextureRef();
        public final TextureRef textureRope = new TextureRef();
        public final TextureRef textureRopeBase = new TextureRef();
        public double offsetX, offsetY, offsetZ;
        public double firstPersonX, firstPersonY, firstPersonZ;
        public double scale = 1.0;

        @Nullable private org.mozilla.javascript.Function conditionFn;
        @Nullable private org.mozilla.javascript.Function opacityFn;
        @Nullable public BeamConstellationResource constellation;
        @Nullable public BeamRendererResource beamRenderer;
        @Nullable public ParticleEmitterResource particles;
        @Nullable public ParticleCloudResource cloud;
        @Nullable public TrailResource trail;
        @Nullable public ModelResource segmentModel;
        @Nullable public ModelResource headModel;
        public final List<Map<String, Object>> items = new ArrayList<>();
        public final List<Map<String, Object>> tentacles = new ArrayList<>();
        public final Map<String, double[]> itemOffsets = new LinkedHashMap<>();

        public RenderProperty(String type, Scriptable scope) {
            this.type = type;
            this.scope = scope;
        }

        public RenderProperty setCondition(org.mozilla.javascript.Function fn) { this.conditionFn = fn; return this; }
        public RenderProperty setAnchor(String a) { this.anchor.set(a); return this; }
        public RenderProperty setConstellation(BeamConstellationResource c) { this.constellation = c; return this; }
        public RenderProperty setRenderer(BeamRendererResource r) { this.beamRenderer = r; return this; }
        public RenderProperty setParticles(ParticleEmitterResource p) { this.particles = p; return this; }
        public RenderProperty setCloud(ParticleCloudResource c) { this.cloud = c; return this; }
        public RenderProperty setTrail(TrailResource t) { this.trail = t; return this; }
        public RenderProperty setOpacity(org.mozilla.javascript.Function fn) { this.opacityFn = fn; return this; }
        public RenderProperty setRotation(double x, double y, double z) { this.rotX = x; this.rotY = y; this.rotZ = z; return this; }
        public RenderProperty setShape(int slices, int stacks) { this.shapeSlices = slices; this.shapeStacks = stacks; return this; }
        public RenderProperty setOffset(double x, double y, double z) { this.offsetX = x; this.offsetY = y; this.offsetZ = z; return this; }
        public RenderProperty setFirstPerson(double x, double y, double z) { this.firstPersonX = x; this.firstPersonY = y; this.firstPersonZ = z; return this; }
        public RenderProperty setScale(double s) { this.scale = s; return this; }
        public RenderProperty setScale(double sx, double sy, double sz) { this.scale = sx; return this; }
        public RenderProperty setSegmentModel(ModelResource m) { this.segmentModel = m; return this; }
        public RenderProperty setHeadModel(ModelResource m) { this.headModel = m; return this; }

        @SuppressWarnings("unchecked")
        public RenderProperty setItems(Object arrObj) {
            items.clear();
            if (arrObj instanceof Iterable<?> it) {
                for (Object el : it) {
                    if (el instanceof Map<?, ?> m) items.add((Map<String, Object>) m);
                }
            }
            return this;
        }

        public RenderProperty addOffset(String itemType, double x, double y, double z) {
            itemOffsets.put(itemType, new double[]{x, y, z});
            return this;
        }

        @SuppressWarnings("unchecked")
        public RenderProperty setTentacles(Object arrObj) {
            tentacles.clear();
            if (arrObj instanceof Iterable<?> it) {
                for (Object el : it) {
                    if (el instanceof Map<?, ?> m) tentacles.add((Map<String, Object>) m);
                }
            }
            return this;
        }

        public boolean isConditionMet(RenderEntityProxy entity) {
            return conditionFn == null || invokeJsBoolean(scope, conditionFn, entity, true);
        }

        public double resolveOpacity(RenderEntityProxy entity, String renderLayer) {
            if (opacityFn == null) return opacity;
            return invokeJsNumber(scope, opacityFn, entity, renderLayer, opacity);
        }
    }

    public static Object createResource(String type, @Nullable String id, Scriptable scope) {
        return switch (type) {
            case "ANIMATION" -> new JsAnimationResource(id != null ? id : "", id != null ? AnimationRegistry.get(id) : null, scope);
            case "ANIMATION_EVENT" -> new AnimationEventResource();
            case "BEAM_CONSTELLATION" -> new BeamConstellationResource();
            case "BEAM_RENDERER" -> new BeamRendererResource(id != null ? id : "", id != null ? RenderAssetsRegistry.getBeam(id) : null);
            case "CAPE_PHYSICS" -> new CapePhysicsResource(scope);
            case "ICON" -> new IconResource(id != null ? id : "");
            case "MESH" -> new MeshResource(id != null ? id : "", id != null ? RenderAssetsRegistry.getMesh(id) : null);
            case "MODEL" -> new ModelResource(id != null ? id : "", id != null ? RenderAssetsRegistry.getTabula(id) : null, scope);
            case "PARTICLE_CLOUD" -> new ParticleCloudResource(id != null ? id : "", id != null ? RenderAssetsRegistry.getCloud(id) : null);
            case "PARTICLE_EMITTER" -> new ParticleEmitterResource(id != null ? id : "", id != null ? RenderAssetsRegistry.getEmitter(id) : null);
            case "SHAPE" -> new ShapeResource(id != null ? id : "", id != null ? RenderAssetsRegistry.getShape(id) : null);
            case "TRAIL" -> new TrailResource(id != null ? id : "", id != null ? RenderAssetsRegistry.getTrail(id) : null);
            default -> {
                FiskHeroesMod.LOGGER.warn("[FiskHeroes] Unknown renderer resource type: {}", type);
                yield new Object();
            }
        };
    }

    public static void invokeJs(Scriptable scope, org.mozilla.javascript.Function fn, Object... javaArgs) {
        boolean entered = Context.getCurrentContext() == null;
        Context cx = entered ? RenderScriptEngine.enterContext() : Context.getCurrentContext();
        try {
            Object[] jsArgs = new Object[javaArgs.length];
            for (int i = 0; i < javaArgs.length; i++) {
                jsArgs[i] = Context.javaToJS(javaArgs[i], scope);
            }
            fn.call(cx, scope, scope, jsArgs);
        } catch (Exception e) {
            FiskHeroesMod.LOGGER.error("[FiskHeroes] Error in renderer JS callback", e);
        } finally {
            if (entered) Context.exit();
        }
    }

    public static boolean invokeJsBoolean(Scriptable scope, org.mozilla.javascript.Function fn, Object arg, boolean fallback) {
        boolean entered = Context.getCurrentContext() == null;
        Context cx = entered ? RenderScriptEngine.enterContext() : Context.getCurrentContext();
        try {
            Object res = fn.call(cx, scope, scope, new Object[]{Context.javaToJS(arg, scope)});
            return Context.toBoolean(res);
        } catch (Exception e) {
            FiskHeroesMod.LOGGER.error("[FiskHeroes] Error in renderer JS boolean callback", e);
            return fallback;
        } finally {
            if (entered) Context.exit();
        }
    }

    public static double invokeJsNumber(Scriptable scope, org.mozilla.javascript.Function fn, Object arg1, Object arg2, double fallback) {
        boolean entered = Context.getCurrentContext() == null;
        Context cx = entered ? RenderScriptEngine.enterContext() : Context.getCurrentContext();
        try {
            Object res = fn.call(cx, scope, scope, new Object[]{
                    Context.javaToJS(arg1, scope),
                    Context.javaToJS(arg2, scope)
            });
            return Context.toNumber(res);
        } catch (Exception e) {
            FiskHeroesMod.LOGGER.error("[FiskHeroes] Error in renderer JS numeric callback", e);
            return fallback;
        } finally {
            if (entered) Context.exit();
        }
    }
}

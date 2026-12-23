package com.fiskmods.heroes.client.pack;

import com.fiskmods.heroes.FiskHeroesMod;
import com.fiskmods.heroes.client.animation.AnimationResource;
import net.minecraft.resources.ResourceLocation;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.Function;
import org.mozilla.javascript.Scriptable;
import org.mozilla.javascript.Undefined;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;

/**
 * Compiled client renderer for a single hero suit, produced by {@link RenderScriptEngine}.
 */
public final class HeroRenderer {
    private final ResourceLocation id;
    private final Map<String, ResourceLocation> textures;
    private final Map<String, Set<String>> visibleModels;
    private final Set<String> fixedHatLayers;
    private final Map<String, String> itemIcons;
    private final Map<String, AnimationResource> customAnimations;
    private final Map<String, Integer> defaultAnimPriorities;
    private final Map<String, RenderScriptObjects.AnimationEventResource> animationEvents;
    private final List<RenderScriptObjects.RenderProperty> boundProperties;
    private final List<RenderScriptObjects.RenderEffect> createdEffects;
    @Nullable
    private final BiFunction<RenderEntityProxy, String, String> textureSelector;
    @Nullable
    private final BiFunction<RenderEntityProxy, String, String> lightsSelector;
    @Nullable
    private final Function renderCallback;
    private final Scriptable scope;

    public HeroRenderer(
            ResourceLocation id,
            Map<String, ResourceLocation> textures,
            Map<String, Set<String>> visibleModels,
            Set<String> fixedHatLayers,
            Map<String, String> itemIcons,
            Map<String, AnimationResource> customAnimations,
            Map<String, Integer> defaultAnimPriorities,
            Map<String, RenderScriptObjects.AnimationEventResource> animationEvents,
            List<RenderScriptObjects.RenderProperty> boundProperties,
            List<RenderScriptObjects.RenderEffect> createdEffects,
            @Nullable BiFunction<RenderEntityProxy, String, String> textureSelector,
            @Nullable BiFunction<RenderEntityProxy, String, String> lightsSelector,
            @Nullable Function renderCallback,
            Scriptable scope
    ) {
        this.id = id;
        this.textures = Collections.unmodifiableMap(textures);
        this.visibleModels = Collections.unmodifiableMap(visibleModels);
        this.fixedHatLayers = Collections.unmodifiableSet(fixedHatLayers);
        this.itemIcons = Collections.unmodifiableMap(itemIcons);
        this.customAnimations = Collections.unmodifiableMap(customAnimations);
        this.defaultAnimPriorities = Collections.unmodifiableMap(defaultAnimPriorities);
        this.animationEvents = Collections.unmodifiableMap(animationEvents);
        this.boundProperties = Collections.unmodifiableList(boundProperties);
        this.createdEffects = Collections.unmodifiableList(createdEffects);
        this.textureSelector = textureSelector;
        this.lightsSelector = lightsSelector;
        this.renderCallback = renderCallback;
        this.scope = scope;
    }

    public ResourceLocation getId() { return id; }
    public Map<String, ResourceLocation> getTextures() { return textures; }
    public Map<String, Set<String>> getVisibleModels() { return visibleModels; }
    public Set<String> getFixedHatLayers() { return fixedHatLayers; }
    public Map<String, String> getItemIcons() { return itemIcons; }
    public Map<String, AnimationResource> getCustomAnimations() { return customAnimations; }
    public Map<String, Integer> getDefaultAnimPriorities() { return defaultAnimPriorities; }
    public Map<String, RenderScriptObjects.AnimationEventResource> getAnimationEvents() { return animationEvents; }
    public List<RenderScriptObjects.RenderProperty> getBoundProperties() { return boundProperties; }
    public List<RenderScriptObjects.RenderEffect> getCreatedEffects() { return createdEffects; }

    @Nullable
    public ResourceLocation resolveTexture(RenderEntityProxy entity, String renderLayer) {
        if (textureSelector == null) {
            if ("LEGGINGS".equals(renderLayer) && textures.containsKey("layer2")) {
                return textures.get("layer2");
            }
            return textures.get("layer1");
        }
        String key = textureSelector.apply(entity, renderLayer);
        return resolveTextureKey(key);
    }

    @Nullable
    public ResourceLocation resolveLightsTexture(RenderEntityProxy entity, String renderLayer) {
        if (lightsSelector == null) {
            return null;
        }
        String key = lightsSelector.apply(entity, renderLayer);
        return resolveTextureKey(key);
    }

    @Nullable
    public ResourceLocation resolveTextureKey(@Nullable String key) {
        if (key == null || key.isEmpty() || "null".equals(key)) {
            return null;
        }
        ResourceLocation mapped = textures.get(key);
        if (mapped != null) {
            return mapped;
        }
        if (key.contains(":")) {
            return textureReference(key);
        }
        return null;
    }

    public boolean isModelPartVisible(String renderLayer, String partName) {
        Set<String> parts = visibleModels.get(renderLayer);
        if (parts != null) {
            return parts.contains(partName);
        }
        return switch (renderLayer) {
            case "HELMET" -> "head".equals(partName) || "headwear".equals(partName);
            case "CHESTPLATE" -> "body".equals(partName) || "rightArm".equals(partName) || "leftArm".equals(partName);
            case "LEGGINGS" -> "body".equals(partName) || "rightLeg".equals(partName) || "leftLeg".equals(partName);
            case "BOOTS" -> "rightLeg".equals(partName) || "leftLeg".equals(partName);
            default -> true;
        };
    }

    public boolean hasFixedHatLayer(String renderLayer) {
        return fixedHatLayers.contains(renderLayer);
    }

    public List<RenderScriptObjects.EffectDrawCall> renderEffects(RenderEntityProxy entity, String renderLayer, boolean isFirstPersonArm) {
        if (renderCallback == null) {
            return Collections.emptyList();
        }
        List<RenderScriptObjects.EffectDrawCall> calls = new ArrayList<>();
        RenderScriptObjects.beginRenderCollection(calls);
        boolean entered = Context.getCurrentContext() == null;
        Context cx = entered ? RenderScriptEngine.enterContext() : Context.getCurrentContext();
        try {
            renderCallback.call(cx, scope, scope, new Object[]{
                    Context.javaToJS(entity, scope),
                    renderLayer,
                    isFirstPersonArm
            });
        } catch (Exception e) {
            FiskHeroesMod.LOGGER.error("[FiskHeroes] Error in renderer.render() for {}: {}", id, e.getMessage());
        } finally {
            RenderScriptObjects.endRenderCollection();
            if (entered) {
                Context.exit();
            }
        }
        return calls;
    }

    @Nullable
    public RenderScriptObjects.RenderProperty findProperty(String propertyType) {
        for (RenderScriptObjects.RenderProperty prop : boundProperties) {
            if (propertyType.equals(prop.type)) {
                return prop;
            }
        }
        return null;
    }

    public static ResourceLocation normalizeHeroTextureLocation(String raw) {
        ResourceLocation rl = raw.contains(":") ? new ResourceLocation(raw) : new ResourceLocation("fiskheroes", raw);
        String path = rl.getPath();
        if (path.endsWith(".tx.json")) {
            path = path.substring(0, path.length() - ".tx.json".length());
        }
        if (!path.startsWith("textures/")) {
            path = "textures/heroes/" + path;
        }
        if (!path.endsWith(".png")) {
            path = path + ".png";
        }
        return new ResourceLocation(rl.getNamespace(), path);
    }

    /**
     * The texture a renderer names. "x.tx.json" (generated from a description) and plain "x" are different textures even
     * when both files exist, so the former keeps its suffix until {@code DynamicTxTextureManager.resolve}.
     */
    private static ResourceLocation textureReference(String raw) {
        ResourceLocation png = normalizeHeroTextureLocation(raw);
        if (!raw.endsWith(".tx.json")) {
            return png;
        }
        String path = png.getPath();
        return new ResourceLocation(png.getNamespace(), path.substring(0, path.length() - ".png".length()) + ".tx.json");
    }

    public static final class Builder {
        private final ResourceLocation id;
        private final Scriptable scope;
        private final Map<String, ResourceLocation> textures = new LinkedHashMap<>();
        private final Map<String, Set<String>> visibleModels = new LinkedHashMap<>();
        private final Set<String> fixedHatLayers = new LinkedHashSet<>();
        private final Map<String, String> itemIcons = new LinkedHashMap<>();
        private final Map<String, AnimationResource> customAnimations = new LinkedHashMap<>();
        private final Map<String, Integer> defaultAnimPriorities = new LinkedHashMap<>();
        private final Map<String, RenderScriptObjects.AnimationEventResource> animationEvents = new LinkedHashMap<>();
        private final List<RenderScriptObjects.RenderProperty> boundProperties = new ArrayList<>();
        private final List<RenderScriptObjects.RenderEffect> createdEffects = new ArrayList<>();
        @Nullable private BiFunction<RenderEntityProxy, String, String> textureSelector;
        @Nullable private BiFunction<RenderEntityProxy, String, String> lightsSelector;

        public Builder(ResourceLocation id, Scriptable scope) {
            this.id = id;
            this.scope = scope;
        }

        public void mergeTextures(Map<String, String> map) {
            for (Map.Entry<String, String> e : map.entrySet()) {
                if (e.getKey() != null && e.getValue() != null) {
                    textures.put(e.getKey(), textureReference(e.getValue()));
                }
            }
        }

        public void setTexture(Function fn) {
            if (fn == null) {
                this.textureSelector = null;
                return;
            }
            this.textureSelector = (entity, layer) -> invokeString(scope, fn, entity, layer);
        }

        /** Accepted so that a pack loads: an unused resource costs nothing. */
        public void unbindResource(Object resource) {}

        public void setLights(Function fn) {
            if (fn == null) {
                this.lightsSelector = null;
                return;
            }
            this.lightsSelector = (entity, layer) -> invokeString(scope, fn, entity, layer);
        }

        public void setItemIcon(String slot, String icon) {
            if (slot != null && icon != null) {
                itemIcons.put(slot, icon);
            }
        }

        public void setItemIcons(String helmet, String chest, String legs, String boots) {
            setItemIcon("HELMET", helmet);
            setItemIcon("CHESTPLATE", chest);
            setItemIcon("LEGGINGS", legs);
            setItemIcon("BOOTS", boots);
        }

        public void showModel(String renderLayer, String... parts) {
            Set<String> set = new LinkedHashSet<>();
            for (String p : parts) {
                if (p != null) set.add(p);
            }
            visibleModels.put(renderLayer, set);
        }

        public void fixHatLayer(String... layers) {
            for (String layer : layers) {
                if (layer != null) fixedHatLayers.add(layer);
            }
        }

        public Object createResource(String type, @Nullable String resourceId) {
            return RenderScriptObjects.createResource(type, resourceId, scope);
        }

        public RenderScriptObjects.RenderEffect createEffect(String type) {
            RenderScriptObjects.RenderEffect effect = new RenderScriptObjects.RenderEffect(type, scope);
            createdEffects.add(effect);
            return effect;
        }

        public RenderScriptObjects.RenderProperty bindProperty(String type) {
            RenderScriptObjects.RenderProperty prop = new RenderScriptObjects.RenderProperty(type, scope);
            boundProperties.add(prop);
            return prop;
        }

        public void addCustomAnimation(String key, AnimationResource anim) {
            if (key != null && anim != null) {
                customAnimations.put(key, anim);
            }
        }

        public void removeCustomAnimation(String key) {
            if (key != null) {
                customAnimations.remove(key);
            }
        }

        public void reprioritizeDefaultAnimation(String key, int priority) {
            if (key != null) {
                defaultAnimPriorities.put(key, priority);
            }
        }

        public void addAnimationEvent(String key, RenderScriptObjects.AnimationEventResource event) {
            if (key != null && event != null) {
                animationEvents.put(key, event);
            }
        }

        public HeroRenderer build(@Nullable Function renderCallback) {
            return new HeroRenderer(
                    id, textures, visibleModels, fixedHatLayers, itemIcons,
                    customAnimations, defaultAnimPriorities, animationEvents,
                    boundProperties, createdEffects,
                    textureSelector, lightsSelector, renderCallback, scope
            );
        }

        @Nullable
        private static String invokeString(Scriptable scope, Function fn, RenderEntityProxy entity, String layer) {
            boolean entered = Context.getCurrentContext() == null;
            Context cx = entered ? RenderScriptEngine.enterContext() : Context.getCurrentContext();
            try {
                Object res = fn.call(cx, scope, scope, new Object[]{
                        Context.javaToJS(entity, scope),
                        layer
                });
                if (res == null || res == Undefined.instance) {
                    return null;
                }
                return Context.toString(res);
            } catch (Exception e) {
                FiskHeroesMod.LOGGER.error("[FiskHeroes] Error in renderer string callback", e);
                return null;
            } finally {
                if (entered) Context.exit();
            }
        }
    }
}

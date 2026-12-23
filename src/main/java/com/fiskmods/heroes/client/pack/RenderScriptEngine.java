package com.fiskmods.heroes.client.pack;

import net.minecraft.resources.ResourceLocation;
import org.mozilla.javascript.BaseFunction;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.Function;
import org.mozilla.javascript.NativeJavaObject;
import org.mozilla.javascript.Scriptable;
import org.mozilla.javascript.ScriptableObject;
import org.mozilla.javascript.WrapFactory;

import javax.annotation.Nullable;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Rhino JavaScript engine that compiles FiskHeroes {@code renderers/heroes/*.js} scripts,
 * resolving {@code extend(...)}, {@code implement(...)}, {@code loadTextures(...)}, and {@code $SUIT_NAME}.
 */
public class RenderScriptEngine {

    @FunctionalInterface
    public interface ScriptSourceResolver {
        @Nullable
        String resolve(String resourcePath) throws IOException;
    }

    private final ScriptSourceResolver resolver;
    private final String scriptDir;

    public RenderScriptEngine(ScriptSourceResolver resolver) {
        this(resolver, "renderers/heroes/");
    }

    /** @param scriptDir folder that {@code extend} and {@code implement} ids are resolved in (heroes, weapons) */
    public RenderScriptEngine(ScriptSourceResolver resolver, String scriptDir) {
        this.resolver = resolver;
        this.scriptDir = scriptDir;
    }

    /** A script evaluated with its {@code extend} chain, before {@code init} runs. */
    public record LoadedScript(ScriptableObject scope, Map<String, String> textures) {}

    /** Evaluates a script for renderers other than heroes; the caller must be inside {@link #enterContext()}. */
    public LoadedScript evaluateScript(Context cx, ResourceLocation id, String scriptSource) {
        Map<String, String> textures = new LinkedHashMap<>();
        ScriptableObject scope = evaluateRecursive(cx, cx.initSafeStandardObjects(), id, scriptSource, textures, new ArrayList<>(), 0);
        return new LoadedScript(scope, textures);
    }

    public static Context enterContext() {
        Context cx = Context.enter();
        cx.setLanguageVersion(Context.VERSION_ES6);
        cx.setOptimizationLevel(-1);
        cx.setWrapFactory(new RenderWrapFactory());
        return cx;
    }

    private static final class RenderWrapFactory extends WrapFactory {
        RenderWrapFactory() {
            setJavaPrimitiveWrap(false);
        }

        @Override
        public Scriptable wrapAsJavaObject(Context cx, Scriptable scope, Object javaObject, Class<?> staticType) {
            if (javaObject instanceof RenderScriptObjects.RenderEffect effect) {
                return new NativeJavaObject(scope, effect, staticType) {
                    @Override
                    public void put(String name, Scriptable start, Object value) {
                        if ("texture".equals(name) && value instanceof String s) {
                            effect.texture.set(s);
                            return;
                        }
                        super.put(name, start, numeric(effect, name, value));
                    }
                };
            }
            // Nashorn let scripts write true or false into numbers ("effect.opacity = !hidden")
            if (javaObject != null && javaObject.getClass().getName().startsWith("com.fiskmods.")) {
                return new NativeJavaObject(scope, javaObject, staticType) {
                    @Override
                    public void put(String name, Scriptable start, Object value) {
                        super.put(name, start, numeric(javaObject, name, value));
                    }
                };
            }
            return super.wrapAsJavaObject(cx, scope, javaObject, staticType);
        }
    }

    private static Object numeric(Object target, String field, Object value) {
        if (value instanceof Boolean flag) {
            try {
                Class<?> type = target.getClass().getField(field).getType();
                if (type == double.class || type == float.class || type == int.class) {
                    return flag ? 1 : 0;
                }
            } catch (NoSuchFieldException ignored) {
                // a property or a method: leave it to Rhino
            }
        }
        return value;
    }

    public HeroRenderer loadRenderer(ResourceLocation id, String scriptSource) {
        Context cx = enterContext();
        try {
            ScriptableObject baseScope = cx.initSafeStandardObjects();
            List<ScriptableObject> chain = new ArrayList<>();
            Map<String, String> mergedTextures = new LinkedHashMap<>();

            ScriptableObject leafScope = evaluateRecursive(cx, baseScope, id, scriptSource, mergedTextures, chain, 0);

            // Snapshot original lifecycle functions in each parent and route unqualified ancestor calls
            // (e.g. hero_basic.init calling initEffects/initAnimations, or iron_man_base calling hasFoldingHelmet)
            // to the most-derived override on leafScope.
            java.util.Set<String> fnNames = new java.util.LinkedHashSet<>();
            for (ScriptableObject scope : chain) {
                for (Object idObj : scope.getIds()) {
                    if (idObj instanceof String key
                            && !"parent".equals(key) && !"extend".equals(key)
                            && !"implement".equals(key) && !"loadTextures".equals(key)
                            && !"init".equals(key) && !"$SUIT_NAME".equals(key)) {
                        fnNames.add(key);
                    }
                }
            }
            for (String fnName : fnNames) {
                Object resolved = ScriptableObject.getProperty(leafScope, fnName);
                if (resolved instanceof Function) {
                    for (int i = 0; i < chain.size() - 1; i++) {
                        ScriptableObject ancestor = chain.get(i);
                        ancestor.put(fnName, ancestor, resolved);
                    }
                }
            }

            HeroRenderer.Builder builder = new HeroRenderer.Builder(id, leafScope);
            builder.mergeTextures(mergedTextures);

            Object initObj = ScriptableObject.getProperty(leafScope, "init");
            if (initObj instanceof Function initFn) {
                initFn.call(cx, leafScope, leafScope, new Object[]{Context.javaToJS(builder, leafScope)});
            }

            Object renderObj = ScriptableObject.getProperty(leafScope, "render");
            Function renderFn = renderObj instanceof Function f ? f : null;
            return builder.build(renderFn);
        } finally {
            Context.exit();
        }
    }

    /**
     * Evaluates an external utility module ({@code renderers/heroes/external/*.js}) in isolation
     * to verify syntax and runtime validity.
     */
    public Scriptable loadExternalModule(ResourceLocation id, String scriptSource) {
        Context cx = enterContext();
        try {
            ScriptableObject root = cx.initSafeStandardObjects();
            injectGlobals(root, id, new LinkedHashMap<>(), new ArrayList<>(), 0);
            cx.evaluateString(root, scriptSource, id + ".js", 1, null);
            return root;
        } finally {
            Context.exit();
        }
    }

    private ScriptableObject evaluateRecursive(
            Context cx,
            ScriptableObject baseScope,
            ResourceLocation id,
            String scriptSource,
            Map<String, String> mergedTextures,
            List<ScriptableObject> chain,
            int depth
    ) {
        if (depth > 12) {
            throw new IllegalStateException("Renderer extend() recursion exceeded depth 12 at " + id);
        }

        ScriptableObject scope = (ScriptableObject) cx.newObject(baseScope);
        scope.setPrototype(baseScope);
        scope.setParentScope(null);

        injectGlobals(scope, id, mergedTextures, chain, depth);
        cx.evaluateString(scope, scriptSource, id + ".js", 1, null);
        chain.add(scope);
        return scope;
    }

    private void injectGlobals(
            ScriptableObject scope,
            ResourceLocation suitId,
            Map<String, String> mergedTextures,
            List<ScriptableObject> chain,
            int depth
    ) {
        // The name a worn piece of this suit gives to suitType()
        var suit = com.fiskmods.heroes.common.hero.HeroRegistry.get(suitId);
        ScriptableObject.putProperty(scope, "$SUIT_NAME", suit != null ? suit.suitName() : suitId.toString());

        ScriptableObject.putProperty(scope, "extend", new BaseFunction() {
            @Override
            public Object call(Context callCx, Scriptable s, Scriptable thisObj, Object[] args) {
                if (args.length < 1 || args[0] == null) {
                    throw Context.reportRuntimeError("extend() requires a renderer id");
                }
                String parentRaw = Context.toString(args[0]);
                ResourceLocation parentId = parseLocation(parentRaw);
                String path = resolveRendererPath(parentId);
                try {
                    String parentSrc = resolver.resolve(path);
                    if (parentSrc == null) {
                        throw Context.reportRuntimeError("Parent renderer not found: " + path + " (from " + parentRaw + ")");
                    }
                    ScriptableObject parentScope = evaluateRecursive(callCx, (ScriptableObject) scope.getPrototype(), parentId, parentSrc, mergedTextures, chain, depth + 1);
                    Scriptable parentView = snapshotLifecycle(callCx, parentScope);
                    scope.setPrototype(parentScope);
                    ScriptableObject.putProperty(scope, "parent", parentView);
                    return parentView;
                } catch (IOException e) {
                    throw Context.reportRuntimeError("Failed reading parent renderer " + path + ": " + e.getMessage());
                }
            }
        });

        ScriptableObject.putProperty(scope, "implement", new BaseFunction() {
            @Override
            public Object call(Context callCx, Scriptable s, Scriptable thisObj, Object[] args) {
                if (args.length < 1 || args[0] == null) {
                    throw Context.reportRuntimeError("implement() requires a module id");
                }
                String modRaw = Context.toString(args[0]);
                ResourceLocation modId = parseLocation(modRaw);
                String path = resolveRendererPath(modId);
                try {
                    String extSrc = resolver.resolve(path);
                    if (extSrc == null) {
                        throw Context.reportRuntimeError("External renderer module not found: " + path + " (from " + modRaw + ")");
                    }
                    Scriptable extScope = callCx.newObject(scope);
                    extScope.setPrototype(scope);
                    extScope.setParentScope(null);
                    callCx.evaluateString(extScope, extSrc, path, 1, null);
                    return extScope;
                } catch (IOException e) {
                    throw Context.reportRuntimeError("Failed reading external renderer module " + path + ": " + e.getMessage());
                }
            }
        });

        ScriptableObject.putProperty(scope, "loadTextures", new BaseFunction() {
            @Override
            public Object call(Context callCx, Scriptable s, Scriptable thisObj, Object[] args) {
                if (args.length >= 1 && args[0] instanceof Map<?, ?> map) {
                    for (Map.Entry<?, ?> entry : map.entrySet()) {
                        if (entry.getKey() != null && entry.getValue() != null) {
                            mergedTextures.put(Context.toString(entry.getKey()), Context.toString(entry.getValue()));
                        }
                    }
                }
                return null;
            }
        });
    }

    private static Scriptable snapshotLifecycle(Context cx, ScriptableObject parentScope) {
        Scriptable view = cx.newObject(parentScope);
        for (Object idObj : parentScope.getIds()) {
            if (idObj instanceof String key
                    && !"parent".equals(key) && !"extend".equals(key)
                    && !"implement".equals(key) && !"loadTextures".equals(key)
                    && !"$SUIT_NAME".equals(key)) {
                Object val = parentScope.get(key, parentScope);
                if (val != Scriptable.NOT_FOUND) {
                    view.put(key, view, val);
                }
            }
        }
        return view;
    }

    private static ResourceLocation parseLocation(String raw) {
        return raw.contains(":") ? new ResourceLocation(raw) : new ResourceLocation("fiskheroes", raw);
    }

    private String resolveRendererPath(ResourceLocation rl) {
        String path = rl.getPath();
        if (!path.endsWith(".js")) {
            path = path + ".js";
        }
        return "assets/" + rl.getNamespace() + "/" + scriptDir + path;
    }
}

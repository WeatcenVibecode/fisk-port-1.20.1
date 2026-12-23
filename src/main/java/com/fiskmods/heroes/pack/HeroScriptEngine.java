package com.fiskmods.heroes.pack;

import com.fiskmods.heroes.FiskHeroesMod;
import com.fiskmods.heroes.common.data.HeroDataManagerProxy;
import com.fiskmods.heroes.common.data.HeroEntityProxy;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import net.minecraft.resources.ResourceLocation;
import org.mozilla.javascript.BaseFunction;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.Function;
import org.mozilla.javascript.Scriptable;
import org.mozilla.javascript.ScriptableObject;
import org.mozilla.javascript.Undefined;

import javax.annotation.Nullable;
import java.io.IOException;
import java.util.function.BiFunction;

public class HeroScriptEngine {

    @FunctionalInterface
    public interface ScriptSourceResolver {
        @Nullable
        String resolve(String resourcePath) throws IOException;
    }

    private final ScriptSourceResolver resolver;

    public HeroScriptEngine(ScriptSourceResolver resolver) {
        this.resolver = resolver;
    }

    public static Context enterContext() {
        Context cx = Context.enter();
        cx.setLanguageVersion(Context.VERSION_ES6);
        cx.setOptimizationLevel(-1);
        cx.getWrapFactory().setJavaPrimitiveWrap(false);
        return cx;
    }

    public Hero loadHero(ResourceLocation id, String scriptSource) {
        Context cx = enterContext();
        try {
            ScriptableObject rootScope = cx.initSafeStandardObjects();

            // Inject implement(moduleId) function used by hero scripts
            ScriptableObject.putProperty(rootScope, "implement", new BaseFunction() {
                @Override
                public Object call(Context callCx, Scriptable scope, Scriptable thisObj, Object[] args) {
                    if (args.length < 1 || args[0] == null) {
                        throw Context.reportRuntimeError("implement() requires a module id");
                    }
                    String moduleId = Context.toString(args[0]);
                    String path = resolveExternalModulePath(moduleId);
                    try {
                        String extSource = resolver.resolve(path);
                        if (extSource == null) {
                            throw Context.reportRuntimeError("External hero module not found: " + path + " (from " + moduleId + ")");
                        }
                        Scriptable extScope = callCx.newObject(rootScope);
                        extScope.setPrototype(rootScope);
                        extScope.setParentScope(null);
                        callCx.evaluateString(extScope, extSource, path, 1, null);
                        return extScope;
                    } catch (IOException e) {
                        throw Context.reportRuntimeError("Failed to read external hero module " + path + ": " + e.getMessage());
                    }
                }
            });

            // Original PackLoader, of which hero scripts ask the side they run on
            ScriptableObject.putProperty(rootScope, "PackLoader", Context.javaToJS(new PackLoaderView(), rootScope));

            cx.evaluateString(rootScope, scriptSource, id.toString() + ".js", 1, null);
            Object initObj = rootScope.get("init", rootScope);
            if (!(initObj instanceof Function initFn)) {
                throw new IllegalStateException("Hero script " + id + " does not define function init(hero)");
            }

            HeroBuilder builder = new HeroBuilder(id, rootScope);
            Object jsBuilder = Context.javaToJS(builder, rootScope);
            initFn.call(cx, rootScope, rootScope, new Object[]{jsBuilder});
            return builder.build();
        } finally {
            Context.exit();
        }
    }

    public static final class PackLoaderView {
        public String getSide() {
            return net.minecraftforge.fml.util.thread.EffectiveSide.get().isClient() ? "CLIENT" : "SERVER";
        }
    }

    private static String resolveExternalModulePath(String moduleId) {
        ResourceLocation rl = moduleId.contains(":")
                ? new ResourceLocation(moduleId)
                : new ResourceLocation("fiskheroes", moduleId);
        String path = rl.getPath();
        if (!path.endsWith(".js")) {
            path = path + ".js";
        }
        return "assets/" + rl.getNamespace() + "/data/heroes/" + path;
    }

    public static Hero.TickHandler wrapTickHandler(Scriptable scope, Function fn) {
        return (entity, manager) -> {
            Context cx = enterContext();
            try {
                Object[] args = new Object[]{
                        Context.javaToJS(entity, scope),
                        Context.javaToJS(manager, scope)
                };
                fn.call(cx, scope, scope, args);
            } catch (Exception e) {
                FiskHeroesMod.LOGGER.error("Error in hero tickHandler", e);
            } finally {
                Context.exit();
            }
        };
    }

    public static Hero.ModifierPredicate wrapModifierPredicate(Scriptable scope, Function fn) {
        return (entity, modifier) -> invokeBoolean(scope, fn, entity, modifier, true);
    }

    public static Hero.KeyBindPredicate wrapKeyBindPredicate(Scriptable scope, Function fn) {
        return (entity, keyBind) -> invokeBoolean(scope, fn, entity, keyBind, true);
    }

    public static Hero.KeyBindAction wrapKeyBindAction(Scriptable scope, Function fn) {
        return (player, manager) -> invokeBoolean(scope, fn, player, manager, false);
    }

    public static Hero.StringPredicate wrapStringPredicate(Scriptable scope, Function fn) {
        return (entity, key) -> invokeBoolean(scope, fn, entity, key, false);
    }

    public static java.util.function.Predicate<net.minecraft.world.item.ItemStack> wrapItemPredicate(Scriptable scope, Function fn) {
        return stack -> {
            Context cx = enterContext();
            try {
                return Context.toBoolean(fn.call(cx, scope, scope,
                        new Object[]{Context.javaToJS(new ScriptItemStack(stack), scope)}));
            } catch (Exception e) {
                FiskHeroesMod.LOGGER.error("Error in hero weapon predicate", e);
                return false;
            } finally {
                Context.exit();
            }
        };
    }

    public static Hero.TierOverride wrapTierOverride(Scriptable scope, Function fn) {
        return entity -> {
            Context cx = enterContext();
            try {
                Object res = fn.call(cx, scope, scope, new Object[]{Context.javaToJS(entity, scope)});
                return (int) Math.round(Context.toNumber(res));
            } catch (Exception e) {
                FiskHeroesMod.LOGGER.error("Error in hero tierOverride", e);
                return 0;
            } finally {
                Context.exit();
            }
        };
    }

    public static Hero.ProfileSelector wrapProfileSelector(Scriptable scope, Function fn) {
        return entity -> {
            Context cx = enterContext();
            try {
                Object res = fn.call(cx, scope, scope, new Object[]{Context.javaToJS(entity, scope)});
                if (res == null || res == Undefined.instance) {
                    return null;
                }
                return Context.toString(res);
            } catch (Exception e) {
                FiskHeroesMod.LOGGER.error("Error in hero profileSelector", e);
                return null;
            } finally {
                Context.exit();
            }
        };
    }

    public static Hero.SuppliedFunction wrapSuppliedFunction(Scriptable scope, Function fn) {
        return entity -> {
            Context cx = enterContext();
            try {
                Object res = fn.call(cx, scope, scope, new Object[]{Context.javaToJS(entity, scope)});
                if (res == null || res == Undefined.instance) {
                    return null;
                }
                return Context.jsToJava(res, Object.class);
            } catch (Exception e) {
                FiskHeroesMod.LOGGER.error("Error in hero suppliedFunction", e);
                return null;
            } finally {
                Context.exit();
            }
        };
    }

    private static boolean invokeBoolean(Scriptable scope, Function fn, Object arg1, Object arg2, boolean fallback) {
        Context cx = enterContext();
        try {
            Object[] args = new Object[]{
                    Context.javaToJS(arg1, scope),
                    Context.javaToJS(arg2, scope)
            };
            Object res = fn.call(cx, scope, scope, args);
            return Context.toBoolean(res);
        } catch (Exception e) {
            FiskHeroesMod.LOGGER.error("Error invoking hero JS predicate", e);
            return fallback;
        } finally {
            Context.exit();
        }
    }

    public static <T> T callWithCurrentOrNewContext(BiFunction<Context, Scriptable, T> body, Scriptable scope) {
        boolean entered = Context.getCurrentContext() == null;
        Context cx = entered ? enterContext() : Context.getCurrentContext();
        try {
            return body.apply(cx, scope);
        } finally {
            if (entered) {
                Context.exit();
            }
        }
    }
}

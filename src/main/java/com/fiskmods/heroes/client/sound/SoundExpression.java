package com.fiskmods.heroes.client.sound;

import com.fiskmods.heroes.FiskHeroesMod;
import com.fiskmods.heroes.client.pack.RenderScriptEngine;
import com.google.gson.JsonElement;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.NativeObject;
import org.mozilla.javascript.Script;
import org.mozilla.javascript.Scriptable;
import org.mozilla.javascript.ScriptableObject;

import javax.annotation.Nullable;
import java.util.regex.Pattern;

/**
 * A condition, volume or pitch of a sound event: a constant, the name of a data variable, or a script with {@code entity}
 * and {@code context} bound (original {@code BoolData}/{@code FloatData} with {@code JSVarInterpreter}).
 */
@FunctionalInterface
public interface SoundExpression {
    Object apply(SoundEntity entity, @Nullable Object context);

    java.util.Map<String, SoundExpression> EVALUATED = new java.util.concurrent.ConcurrentHashMap<>();

    /** Evaluates a source with {@code entity} bound, compiling it once. */
    @Nullable
    static Object evaluate(String source, net.minecraft.world.entity.Entity entity) {
        SoundExpression expression = EVALUATED.computeIfAbsent(source, text -> {
            SoundExpression read = read(new com.google.gson.JsonPrimitive(text));
            return read != null ? read : (e, context) -> null;
        });
        return expression.apply(new SoundEntity(entity), null);
    }

    static boolean asBoolean(@Nullable Object value, boolean fallback) {
        if (value instanceof Boolean b) {
            return b;
        }
        if (value instanceof CharSequence s) {
            return "true".contentEquals(s);
        }
        return value instanceof Number n ? n.doubleValue() > 0.0 : fallback;
    }

    @Nullable
    static SoundExpression read(@Nullable JsonElement element) {
        if (element == null || !element.isJsonPrimitive()) {
            return null;
        }
        var primitive = element.getAsJsonPrimitive();
        if (primitive.isBoolean()) {
            Boolean value = primitive.getAsBoolean();
            return (entity, context) -> value;
        }
        if (primitive.isNumber()) {
            Float value = primitive.getAsFloat();
            return (entity, context) -> value;
        }
        String source = primitive.getAsString();
        if (Scripts.DATA_KEY.matcher(source).matches()) {
            return (entity, context) -> entity.getData(source);
        }
        return Scripts.compile(source);
    }

    final class Scripts {
        private static final Pattern DATA_KEY = Pattern.compile("^\\w+?:\\w+$|^\\w+?:dyn/\\w+$");
        private static ScriptableObject globals;

        private Scripts() {
        }

        static ScriptableObject globals(Context cx) {
            if (globals == null) {
                globals = cx.initSafeStandardObjects();
            }
            return globals;
        }

        @Nullable
        private static SoundExpression compile(String source) {
            Script script;
            Context cx = RenderScriptEngine.enterContext();
            try {
                script = cx.compileString(source, "sound expression", 1, null);
            } catch (Exception e) {
                FiskHeroesMod.LOGGER.warn("[FiskHeroes] Bad sound expression '{}': {}", source, e.toString());
                return null;
            } finally {
                Context.exit();
            }
            boolean[] failed = {false};
            return (entity, context) -> {
                Context run = RenderScriptEngine.enterContext();
                try {
                    Scriptable shared = globals(run);
                    NativeObject scope = new NativeObject();
                    scope.setPrototype(shared);
                    scope.setParentScope(null);
                    ScriptableObject.putProperty(scope, "entity", Context.javaToJS(entity, scope));
                    ScriptableObject.putProperty(scope, "context", context == null ? null : Context.javaToJS(context, scope));
                    return script.exec(run, scope);
                } catch (Exception e) {
                    if (!failed[0]) {
                        failed[0] = true;
                        FiskHeroesMod.LOGGER.warn("[FiskHeroes] Sound expression '{}' failed: {}", source, e.toString());
                    }
                    return null;
                } finally {
                    Context.exit();
                }
            };
        }
    }
}

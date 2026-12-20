package com.fiskmods.heroes.client.particle;

import com.fiskmods.heroes.client.pack.RenderEntityProxy;
import com.fiskmods.heroes.client.pack.RenderScriptEngine;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.Script;
import org.mozilla.javascript.Scriptable;
import org.mozilla.javascript.ScriptableObject;

import java.util.HashMap;
import java.util.Map;

/** Evaluates the small JS boolean expressions used by emitter {@code condition}/{@code mirror} fields. */
public final class ParticleExpressions {
    private static final Map<String, Script> CACHE = new HashMap<>();

    private ParticleExpressions() {}

    public static boolean evaluate(String expression, RenderEntityProxy entity, boolean firstPerson, boolean def) {
        Context cx = RenderScriptEngine.enterContext();
        try {
            Script script = CACHE.get(expression);
            if (script == null) {
                script = cx.compileString(expression, "particle-expression", 1, null);
                CACHE.put(expression, script);
            }
            Scriptable scope = cx.initSafeStandardObjects();
            ScriptableObject.putProperty(scope, "entity", Context.javaToJS(entity, scope));
            ScriptableObject.putProperty(scope, "firstPerson", firstPerson);
            return Context.toBoolean(script.exec(cx, scope));
        } catch (RuntimeException e) {
            return def;
        } finally {
            Context.exit();
        }
    }
}

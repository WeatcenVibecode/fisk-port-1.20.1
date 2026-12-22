package com.fiskmods.heroes.client.sound;

import net.minecraft.resources.ResourceLocation;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.Function;
import org.mozilla.javascript.Scriptable;

import javax.annotation.Nullable;

/** One resolved {@code assets/<domain>/events/sounds/*.json} (original {@code JsonSound}). */
public record SoundEventDef(ResourceLocation id, ResourceLocation sound, @Nullable SoundExpression start,
                            @Nullable SoundExpression cont, @Nullable SoundExpression volume, @Nullable SoundExpression pitch,
                            boolean loop, boolean scale, boolean isStatic, int delay, int fadeIn, int fadeOut,
                            @Nullable Override override) {
    /** {@code continuePlaying(entity, sound)} of an {@code events/sounds/funcs} script. */
    public record Override(Scriptable scope, Function function) {
        boolean continuePlaying(Context cx, SoundEntity entity, EventSoundInstance.Handle sound) {
            Object result = function.call(cx, scope, scope,
                    new Object[]{Context.javaToJS(entity, scope), Context.javaToJS(sound, scope)});
            return SoundExpression.asBoolean(result, false);
        }
    }

    boolean shouldStart(SoundEntity entity) {
        return start == null || SoundExpression.asBoolean(start.apply(entity, null), true);
    }

    boolean shouldContinue(SoundEntity entity) {
        return cont == null || SoundExpression.asBoolean(cont.apply(entity, null), true);
    }

    float volume(SoundEntity entity) {
        return number(volume, entity);
    }

    float pitch(SoundEntity entity) {
        return number(pitch, entity);
    }

    private static float number(@Nullable SoundExpression expression, SoundEntity entity) {
        return expression != null && expression.apply(entity, entity) instanceof Number n ? n.floatValue() : 1.0f;
    }
}

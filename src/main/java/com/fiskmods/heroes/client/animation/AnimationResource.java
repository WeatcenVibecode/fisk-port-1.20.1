package com.fiskmods.heroes.client.animation;

import com.fiskmods.fsk.FskAnimation;
import com.fiskmods.fsk.FskEvalContext;

import javax.annotation.Nullable;
import java.util.function.BiConsumer;
import java.util.function.Predicate;

/**
 * Runtime animation resource bound to a hero renderer or effect.
 */
public class AnimationResource {
    private final String id;
    @Nullable
    private final FskAnimation animation;
    @Nullable
    private BiConsumer<Object, AnimationData> dataLoader;
    @Nullable
    private Predicate<Object> condition;
    public int priority = 0;

    public AnimationResource(String id, @Nullable FskAnimation animation) {
        this.id = id;
        this.animation = animation;
    }

    public String getId() {
        return id;
    }

    @Nullable
    public FskAnimation getAnimation() {
        return animation;
    }

    public AnimationResource setData(@Nullable BiConsumer<Object, AnimationData> loader) {
        this.dataLoader = loader;
        return this;
    }

    public AnimationResource setCondition(@Nullable Predicate<Object> condition) {
        this.condition = condition;
        return this;
    }

    public boolean isConditionMet(Object entityProxy) {
        return condition == null || condition.test(entityProxy);
    }

    /**
     * A hero renderer's custom animation (original {@code HeroRendererJS.collectAnimations}): it plays only when its
     * data function supplies at least one non-zero value, so an idle animation never overwrites the pose.
     */
    public void evaluateCustom(Object entityProxy, FskEvalContext ctx) {
        if (animation == null || dataLoader == null || !isConditionMet(entityProxy)) {
            return;
        }
        for (String name : new String[]{"data", "data_0", "data_1", "data_2", "data_3"}) {
            ctx.set(name, 0.0); // values of the previous animation must not leak into this one
        }
        AnimationData data = new AnimationData(ctx);
        dataLoader.accept(entityProxy, data);
        if (data.isActive()) {
            animation.evaluate(ctx);
        }
    }

    /** An animation event: {@code timer} is its only data. */
    public void evaluateEvent(float timer, Object entityProxy, FskEvalContext ctx) {
        if (animation == null) {
            return;
        }
        for (String name : new String[]{"data", "data_0", "data_1", "data_2", "data_3"}) {
            ctx.set(name, 0.0);
        }
        ctx.set("data", timer);
        animation.evaluate(ctx);
    }

    public void evaluate(Object entityProxy, FskEvalContext ctx) {
        if (animation == null || !isConditionMet(entityProxy)) {
            return;
        }
        if (dataLoader != null) {
            dataLoader.accept(entityProxy, new AnimationData(ctx));
        }
        animation.evaluate(ctx);
    }
}

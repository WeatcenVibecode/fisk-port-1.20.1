package com.fiskmods.heroes.client.animation;

import com.fiskmods.heroes.common.animation.PlayerAnimation;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** The animations one entity is playing: 1.7.10's {@code AnimationState} and {@code AnimationEntry}. */
public class AnimationState implements Iterable<AnimationState.Entry> {
    /** What the behaviour of an entry needs to know about its wearer. */
    public interface Wearer {
        /** Whether the animation may keep playing. */
        boolean allows(PlayerAnimation anim);

        /** The value that drives the animation instead of its own clock, or a negative number for none. */
        float override(PlayerAnimation anim);

        /** Factor applied to the timer when it is read. */
        float multiplier(PlayerAnimation anim, float partialTick);
    }

    public static final class Entry {
        public final PlayerAnimation anim;
        public final int maxTicks;
        @Nullable
        private final Entry next;
        private float timer;
        private float prevTimer;
        private int ticks;
        private boolean stopped;
        private boolean top;
        /** The renderer animation picked from the event's pool, chosen once per entry. */
        @Nullable
        public AnimationResource chosen;

        public Entry(PlayerAnimation anim, int maxTicks, @Nullable Entry next) {
            this.anim = anim;
            this.maxTicks = maxTicks;
            this.next = next;
        }

        public float timer(Wearer wearer, float partialTick) {
            return (prevTimer + (timer - prevTimer) * partialTick) * wearer.multiplier(anim, partialTick);
        }

        private boolean update(AnimationState state, Wearer wearer) {
            prevTimer = timer;
            if (!stopped && !wearer.allows(anim)) {
                stopped = true;
            }
            if (stopped) {
                if (!anim.persist || timer <= 0.0f) {
                    return finish(state);
                }
                timer = Math.max(timer - 1.0f / maxTicks, 0.0f);
            } else {
                float override = wearer.override(anim);
                timer = override >= 0.0f ? override : Math.min((float) ticks / maxTicks, 1.0f);
            }
            return ticks <= maxTicks && ++ticks > maxTicks && !anim.persist && finish(state);
        }

        private boolean finish(AnimationState state) {
            if (top && next != null) {
                state.queue(next);
            }
            return true;
        }
    }

    private final List<Entry> entries = new ArrayList<>();
    private final List<Entry> queue = new ArrayList<>();

    public void update(Wearer wearer) {
        entries.removeIf(e -> e.update(this, wearer));
        entries.addAll(queue);
        queue.clear();
    }

    public boolean contains(PlayerAnimation anim) {
        return entries.stream().anyMatch(e -> e.anim == anim);
    }

    public boolean isEmpty() {
        return entries.isEmpty() && queue.isEmpty();
    }

    public void removeSwings() {
        entries.removeIf(e -> e.anim.isSwing());
    }

    public void add(PlayerAnimation anim, int maxTicks) {
        add(anim, maxTicks, null, 0);
    }

    public void add(PlayerAnimation anim, int maxTicks, @Nullable PlayerAnimation next, int nextTicks) {
        if (!contains(anim)) {
            Entry entry = new Entry(anim, maxTicks, next != null ? new Entry(next, nextTicks, null) : null);
            entries.forEach(e -> e.top = false);
            entries.add(entry);
            entry.top = true;
        }
    }

    private void queue(Entry entry) {
        if (!contains(entry.anim)) {
            entries.forEach(e -> e.top = false);
            queue.forEach(e -> e.top = false);
            queue.add(entry);
            entry.top = true;
        }
    }

    @Override
    public Iterator<Entry> iterator() {
        return entries.iterator();
    }
}

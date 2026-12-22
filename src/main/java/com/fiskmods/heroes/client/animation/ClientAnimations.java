package com.fiskmods.heroes.client.animation;

import com.fiskmods.heroes.common.animation.PlayerAnimation;
import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.flight.CeilingCrawl;
import com.fiskmods.heroes.common.sound.FiskSoundEvents;
import com.fiskmods.heroes.common.web.WebRopeEntity;
import com.fiskmods.heroes.common.web.WebSwing;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import javax.annotation.Nullable;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Client side of the animation events: keeps every wearer's {@link AnimationState}, ticks it and starts the
 * animations that follow from synced data (dive, ceiling crawl) or from the web ropes.
 */
public final class ClientAnimations implements WebSwing.ClientListener {
    private static final class Holder {
        final AnimationState state = new AnimationState();
        boolean diving;
        boolean ceiling;
        float swingTimer;
        /** 0 upright, 1 hanging from the ceiling (original {@code WallCrawling.invertTimer}). */
        float invert;
        float prevInvert;
    }

    private static final Map<LivingEntity, Holder> HOLDERS = new WeakHashMap<>();

    private ClientAnimations() {}

    public static void init() {
        WebSwing.clientListener = new ClientAnimations();
    }

    private static Holder holder(LivingEntity entity) {
        return HOLDERS.computeIfAbsent(entity, e -> new Holder());
    }

    public static void tick(Minecraft mc) {
        if (mc.level == null) {
            HOLDERS.clear();
            return;
        }
        if (mc.isPaused()) {
            return;
        }
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity instanceof LivingEntity living) {
                IHeroData data = HeroDataProvider.get(living).orElse(null);
                if (data != null) {
                    tick(living, data);
                }
            }
        }
    }

    private static void tick(LivingEntity entity, IHeroData data) {
        boolean diving = data.getBoolean("fiskheroes:flight_diving");
        boolean ceiling = data.getBoolean(CeilingCrawl.DATA_CEILING);
        float swingTimer = data.getFloat(WebSwing.DATA_SWING_TIMER);
        Holder holder = HOLDERS.get(entity);
        if (holder == null) {
            if (!diving && !ceiling && swingTimer <= 0.0f) {
                return;
            }
            holder = holder(entity);
        }
        if (diving && !holder.diving) {
            holder.state.add(PlayerAnimation.FLIGHT_DIVE, 8);
            holder.state.add(PlayerAnimation.FLIGHT_DIVE_ROLL, 18);
        }
        if (ceiling && !holder.ceiling) {
            holder.state.add(PlayerAnimation.CEILING_CRAWL, 6);
        }
        if (swingTimer >= 1.0f && holder.swingTimer < 1.0f) {
            playSwingSound(entity); // original DataVarWebSwingTimer
        }
        holder.diving = diving;
        holder.ceiling = ceiling;
        holder.swingTimer = swingTimer;
        holder.prevInvert = holder.invert;
        holder.invert = Math.max(0.0f, Math.min(1.0f, holder.invert + (ceiling ? 1.0f : -1.0f) / 6.0f));
        holder.state.update(wearer(entity, data, holder));
    }

    private static void playSwingSound(LivingEntity entity) {
        for (String sound : WebSwing.modifierSounds(entity, "web_swinging", "SWING")) {
            FiskSoundEvents.playLocal(entity, sound, 1.0f, 1.0f);
        }
    }

    private static AnimationState.Wearer wearer(LivingEntity entity, IHeroData data, Holder holder) {
        return new AnimationState.Wearer() {
            @Override
            public boolean allows(PlayerAnimation anim) {
                return switch (anim) {
                    case WEB_ZIP -> !entity.onGround();
                    case SWING_DIVE -> !entity.onGround() && data.getFloat(WebSwing.DATA_SWING_TIMER) == 0.0f
                            && data.getFloat("fiskheroes:gliding_timer") < 0.5f;
                    case WALL_CRAWL -> false; // the original only ever crawls on ceilings
                    case FLIGHT_DIVE -> data.getBoolean("fiskheroes:flight_diving");
                    default -> true;
                };
            }

            @Override
            public float override(PlayerAnimation anim) {
                if (anim.isSwing()) {
                    return data.getFloat(WebSwing.DATA_SWING_TIMER);
                }
                return anim == PlayerAnimation.CEILING_CRAWL ? holder.invert : -1.0f;
            }

            @Override
            public float multiplier(PlayerAnimation anim, float partialTick) {
                return anim == PlayerAnimation.SWING_SHOOT_LEFT || anim == PlayerAnimation.SWING_SHOOT_RIGHT
                        ? 1.0f - swingTimer(data, partialTick) : 1.0f;
            }
        };
    }

    /** {@code fiskheroes:web_swinging_timer} between the previous and the current tick. */
    public static float swingTimer(IHeroData data, float partialTick) {
        float now = data.getFloat(WebSwing.DATA_SWING_TIMER);
        float prev = data.getRaw(WebSwing.DATA_PREV_SWING_TIMER) != null ? data.getFloat(WebSwing.DATA_PREV_SWING_TIMER) : now;
        return prev + (now - prev) * partialTick;
    }

    /** How far the entity has turned upside down on a ceiling. */
    public static float invertTimer(LivingEntity entity, float partialTick) {
        Holder holder = HOLDERS.get(entity);
        return holder == null ? 0.0f : holder.prevInvert + (holder.invert - holder.prevInvert) * partialTick;
    }

    @Nullable
    public static AnimationState stateOf(LivingEntity entity) {
        Holder holder = HOLDERS.get(entity);
        return holder == null || holder.state.isEmpty() ? null : holder.state;
    }

    /** The wearer as the given state's entries see it, for reading timers while rendering. */
    @Nullable
    public static AnimationState.Wearer wearerOf(LivingEntity entity) {
        Holder holder = HOLDERS.get(entity);
        IHeroData data = HeroDataProvider.get(entity).orElse(null);
        return holder == null || data == null ? null : wearer(entity, data, holder);
    }

    public static void play(int entityId, PlayerAnimation anim, int ticks, @Nullable PlayerAnimation next, int nextTicks) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null && mc.level.getEntity(entityId) instanceof LivingEntity living) {
            holder(living).state.add(anim, ticks, next, nextTicks);
        }
    }

    @Override
    public void webShot(WebRopeEntity rope) {
        LivingEntity shooter = rope.shooter();
        if (shooter == null || rope.pullWeb || rope.arm() == null) {
            return;
        }
        AnimationState state = holder(shooter).state;
        state.removeSwings();
        state.add(rope.arm() == WebRopeEntity.Arm.LEFT ? PlayerAnimation.SWING_SHOOT_LEFT : PlayerAnimation.SWING_SHOOT_RIGHT, 15);
        state.add(switch (rope.arm()) {
            case LEFT -> PlayerAnimation.SWING_LEFT;
            case RIGHT -> PlayerAnimation.SWING_RIGHT;
            default -> PlayerAnimation.SWING_DEFAULT;
        }, -1);
    }

    @Override
    public void webTrick(Player player, WebRopeEntity.Arm arm, float horizontalDistance) {
        PlayerAnimation anim = PlayerAnimation.SWING_TRICK;
        if (arm != WebRopeEntity.Arm.DEFAULT && player.getRandom().nextDouble() > 0.3) {
            anim = arm == WebRopeEntity.Arm.RIGHT ? PlayerAnimation.SWING_TRICK_RIGHT : PlayerAnimation.SWING_TRICK_LEFT;
        }
        holder(player).state.add(anim, (int) (30.0f - Math.min(horizontalDistance + 0.5f, 3.0f) * 4.0f), PlayerAnimation.SWING_DIVE, 5);
    }
}

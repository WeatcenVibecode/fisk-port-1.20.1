package com.fiskmods.heroes.common.hero.modifier.movement;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.fiskmods.heroes.common.hero.modifier.IHeroModifier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Slow-motion perception modifier ({@code fiskheroes:slow_motion}).
 * Supports both toggle mode (default, speedsters) and hold mode ({@code isToggle: false}, Spider-Man),
 * updating {@code fiskheroes:slow_motion} and {@code fiskheroes:slow_motion_timer}.
 */
public class SlowMotionModifier implements IHeroModifier {
    public static final ResourceLocation ID = MovementHelper.id("slow_motion");
    public static final String DATA_SLOW_MOTION = "fiskheroes:slow_motion";
    public static final String DATA_SLOW_MOTION_TIMER = "fiskheroes:slow_motion_timer";

    private static final int TIMER_TICKS = 4;
    private static final double DILATION_RADIUS = 12.0;

    @Override
    public ResourceLocation getId() {
        return ID;
    }

    @Override
    public void tick(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data) {
        if (data == null) return;

        boolean active = data.getBoolean(DATA_SLOW_MOTION);
        data.incrementData(DATA_SLOW_MOTION_TIMER, TIMER_TICKS, active);

        if (entity == null || entity.level() == null || entity.level().isClientSide() || !active) {
            return;
        }

        // Apply subtle local time-dilation effect on nearby projectiles and hostile mobs
        AABB box = entity.getBoundingBox().inflate(DILATION_RADIUS);
        List<Entity> nearby = entity.level().getEntities(entity, box, e -> e != entity && e.isAlive());
        for (Entity other : nearby) {
            if (other instanceof Projectile proj && !proj.onGround()) {
                Vec3 v = proj.getDeltaMovement();
                proj.setDeltaMovement(v.scale(0.65));
            } else if (other instanceof LivingEntity living && !(other instanceof ServerPlayer)) {
                living.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 5, 1, false, false, false));
            }
        }
    }

    @Override
    public void onKeyBind(ServerPlayer player, Hero hero, ModifierEntry entry, IHeroData data, String keyBindId, boolean pressed) {
        if (data == null) return;
        if (!MovementHelper.matchesKey(entry, keyBindId, "SLOW_MOTION")) return;

        boolean isToggle = isToggleMode(entry);
        boolean current = data.getBoolean(DATA_SLOW_MOTION);
        boolean next;

        if (isToggle) {
            if (!pressed) return;
            next = !current;
        } else {
            if (pressed == current) return;
            next = pressed;
        }

        data.set(DATA_SLOW_MOTION, next, true);
        MovementHelper.playSoundEvent(player, hero, entry, next ? "ENABLE" : "DISABLE");
    }

    public static boolean isToggleMode(@Nullable ModifierEntry entry) {
        return entry == null || MovementHelper.getBoolean(entry.getConfig(), "isToggle", true);
    }
}

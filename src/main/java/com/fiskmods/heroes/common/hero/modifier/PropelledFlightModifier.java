package com.fiskmods.heroes.common.hero.modifier;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.fiskmods.heroes.common.hook.MixinHooks;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Port of original 1.7.10 {@code ModifierPropelledFlight}:
 * jetpack thrust (adds 0.18 when falling or 0.12 when ascending + 0.15 horizontal moveRelative)
 * and hover stabilization (gentle sine bob scaled by entity scale), updating {@code fiskheroes:jetpacking_timer}.
 */
public class PropelledFlightModifier implements IHeroModifier {
    public static final String JETPACKING = "fiskheroes:jetpacking";
    public static final String HOVERING = "fiskheroes:hovering";
    public static final String JETPACKING_TIMER = "fiskheroes:jetpacking_timer";

    private final ResourceLocation id;

    public PropelledFlightModifier() {
        this.id = new ResourceLocation("fiskheroes", "propelled_flight");
    }

    @Override
    public ResourceLocation getId() {
        return id;
    }

    @Override
    public void tick(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data) {
        if (!(entity instanceof Player player)) {
            return;
        }
        boolean hovering = !player.getAbilities().flying && data.getBoolean(HOVERING);
        boolean jetpacking = !player.getAbilities().flying && data.getBoolean(JETPACKING);
        boolean applied = applyMotion(entity, hovering, jetpacking);
        if (applied || entity.getDeltaMovement().y >= 0.0) {
            entity.fallDistance = 0.0f;
        }
        data.incrementData(JETPACKING_TIMER, 2, jetpacking || hovering);
    }

    /** Pure motion step matching original {@code ModifierPropelledFlight.applyMotion}. */
    static boolean applyMotion(LivingEntity entity, boolean hovering, boolean jetpacking) {
        Vec3 motion = entity.getDeltaMovement();
        if (hovering) {
            float scale = MixinHooks.getScale(entity);
            float f = Math.max(scale, 1.0f);
            double my = motion.y;
            if (my < -0.15f * f) {
                my += 0.15f * f;
            } else if (my > 0.05f * f) {
                my -= 0.05f * f;
            } else {
                float s = scale < 1.0f ? (1.0f - scale) / 2.0f : scale;
                my = Math.sin(entity.tickCount / 10.0f) * 0.025f * s;
            }
            entity.setDeltaMovement(motion.x, my, motion.z);
            return true;
        }
        if (jetpacking) {
            double boost = motion.y < 0.0 ? 0.18 : 0.12;
            entity.setDeltaMovement(motion.x, motion.y + boost, motion.z);
            entity.moveRelative(0.15f, new Vec3(entity.xxa, 0.0, entity.zza));
            return true;
        }
        return false;
    }
}

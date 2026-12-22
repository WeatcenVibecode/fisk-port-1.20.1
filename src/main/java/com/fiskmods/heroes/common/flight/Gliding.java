package com.fiskmods.heroes.common.flight;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroHelper;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.fiskmods.heroes.common.hook.MixinHooks;
import com.fiskmods.heroes.common.network.ControlledFlightPacket;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/** Entity-facing part of the gliding port; like controlled flight it moves the local player on its own client. */
public final class Gliding {
    public static final String GLIDING = "fiskheroes:gliding";

    private Gliding() {}

    @Nullable
    public static ModifierEntry findEntry(LivingEntity entity, IHeroData data) {
        Hero hero = HeroHelper.getHero(entity);
        if (hero == null) {
            return null;
        }
        for (ModifierEntry entry : HeroHelper.getActiveModifiers(hero, HeroHelper.createProxy(entity, data))) {
            if ("gliding".equals(entry.getBaseId().getPath())) {
                return entry;
            }
        }
        return null;
    }

    /** Original {@code ModifierGliding.shouldDisable}. */
    public static boolean shouldDisable(Player player, boolean powered) {
        return player.getAbilities().flying || player.onGround() || player.isShiftKeyDown() || player.isPassenger()
                || !powered && player.isInWater();
    }

    /** Mixin hook for {@code LivingEntity.travel}; {@code true} when gliding replaced the vanilla movement. */
    public static boolean travel(LivingEntity self) {
        if (!(self instanceof Player player) || !player.isLocalPlayer() || player.getAbilities().flying
                || player.isPassenger() || self.isInLava()) {
            return false;
        }
        IHeroData data = MixinHooks.getHeroData(self);
        if (data == null || !data.getBoolean(GLIDING)) {
            return false;
        }
        ModifierEntry entry = findEntry(self, data);
        if (entry == null) {
            return false;
        }
        GlidePhysics.Config cfg = GlidePhysics.Config.fromJson(entry.getConfig());
        if (cfg.controlled()) {
            return false;
        }
        Vec3 look = self.getLookAngle();
        Vec3 d = self.getDeltaMovement();
        double[] m = {d.x, d.y, d.z};
        GlidePhysics.Step step = GlidePhysics.step(m, look.x, look.y, look.z, self.getXRot(), self.isSprinting(), cfg);
        if (step.resetFall()) {
            self.fallDistance = 0.0f;
        }
        self.setDeltaMovement(m[0], m[1], m[2]);
        self.move(MoverType.SELF, self.getDeltaMovement());
        ControlledFlight.sendImpact(self, ControlledFlightPacket.KIND_GLIDING, step.speed(), FlightConfig.fromJson(entry.getConfig()));
        self.calculateEntityAnimation(false);
        return true;
    }
}

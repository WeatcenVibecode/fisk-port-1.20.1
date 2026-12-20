package com.fiskmods.heroes.common.flight;

import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroHelper;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.fiskmods.heroes.common.hero.modifier.combat.CombatHelper;
import com.fiskmods.heroes.common.hook.MixinHooks;
import com.fiskmods.heroes.common.network.ControlledFlightPacket;
import com.fiskmods.heroes.common.network.ModNetwork;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/**
 * Entity-facing part of the controlled-flight port (original {@code ModifierControlledFlight.moveEntityWithHeading},
 * {@code handleHovering}, {@code handleBoost}). 1.20 players are moved by their own client, so this runs on the local player only
 * and reports collisions to the server through {@link ControlledFlightPacket}.
 */
public final class ControlledFlight {
    public static final String FLYING = "fiskheroes:flying";
    public static final String DIVING = "fiskheroes:flight_diving";
    public static final String ROLL_TIMER = "fiskheroes:barrel_roll_timer";
    public static final String FLIGHT_TIMER = "fiskheroes:flight_timer";
    public static final String BOOST_TIMER = "fiskheroes:flight_boost_timer";
    public static final String MODIFIER_PATH = "controlled_flight";

    private ControlledFlight() {}

    @Nullable
    public static ModifierEntry findEntry(LivingEntity entity, IHeroData data) {
        Hero hero = HeroHelper.getHero(entity);
        if (hero == null) {
            return null;
        }
        for (ModifierEntry entry : HeroHelper.getActiveModifiers(hero, HeroHelper.createProxy(entity, data))) {
            if (MODIFIER_PATH.equals(entry.getBaseId().getPath())) {
                return entry;
            }
        }
        return null;
    }

    /** Original {@code ModifierControlledFlight.shouldDisable}. */
    public static boolean shouldDisable(Player player) {
        return player.getAbilities().flying || player.onGround() || player.isShiftKeyDown() || player.isPassenger();
    }

    public static float gravityFactor(LivingEntity entity) {
        // Original: WorldHelper.getGravityFactor(entity) * SHMapData.getGravity(entity); the port has no gravity zones/attribute yet.
        return 1.0f;
    }

    /**
     * Mixin hook for {@code LivingEntity.travel}. Returns {@code true} when flight handled the movement and vanilla travel must be
     * skipped.
     */
    public static boolean travel(LivingEntity self, Vec3 input) {
        if (!(self instanceof Player player) || !player.isLocalPlayer() || player.getAbilities().flying || player.isPassenger()) {
            return false;
        }
        IHeroData data = MixinHooks.getHeroData(self);
        if (data == null || !data.getBoolean(FLYING)) {
            return false;
        }
        ModifierEntry entry = findEntry(self, data);
        if (entry == null) {
            return false;
        }
        FlightConfig cfg = FlightConfig.fromJson(entry.getConfig());

        float scale = MixinHooks.getScale(self);
        float gravity = gravityFactor(self);
        boolean inFluid = self.isInWater() || self.isInLava();
        Vec3 d = self.getDeltaMovement();
        double[] m = {d.x, d.y, d.z};
        float strafe = (float) input.x;
        float forward = (float) input.z;

        boolean boost = self.isSprinting() && cfg.canBoost();
        double vel;
        if (boost) {
            Vec3 look = self.getLookAngle();
            if (FlightPhysics.boostResetsFallDistance(m[1], cfg.boostSpeed(), scale)) {
                self.fallDistance = 0.0f;
            }
            vel = FlightPhysics.boostPreMove(m, look.x, look.y, look.z, self.getXRot(), cfg.boostSpeed(), inFluid, scale,
                    data.getFloat(ROLL_TIMER), cfg.rollSpeed(), cfg.rollDrag());
            self.setDeltaMovement(m[0], m[1], m[2]);
            self.move(net.minecraft.world.entity.MoverType.SELF, self.getDeltaMovement());
            Vec3 after = self.getDeltaMovement();
            m = new double[]{after.x, after.y, after.z};
            FlightPhysics.boostPostMove(m, FlightPhysics.gravityAcceleration(gravity));
            self.setDeltaMovement(m[0], m[1], m[2]);
            sendImpact(self, ControlledFlightPacket.KIND_FLYING, vel, cfg);
        } else {
            FlightPhysics.Hover h = FlightPhysics.hoverPreMove(m[1], self.getXRot(), forward, cfg.speed(), cfg.boostSpeed(),
                    self.isSprinting(), cfg.canBoost(), inFluid, scale, gravity, self.tickCount);
            self.setDeltaMovement(m[0], h.motionY(), m[2]);
            self.moveRelative(h.friction(), new Vec3(strafe, 0.0, h.forward()));
            self.move(net.minecraft.world.entity.MoverType.SELF, self.getDeltaMovement());
            Vec3 after = self.getDeltaMovement();
            m = new double[]{after.x, after.y, after.z};
            FlightPhysics.hoverPostMove(m, gravity);
            self.setDeltaMovement(m[0], m[1], m[2]);
        }

        // Original limb swing update: f = min(sqrt(dx^2+dz^2)*4, 1); amount += (f - amount) * 0.4
        self.calculateEntityAnimation(false);
        return true;
    }

    /**
     * Client side of {@code SHHelper.doFlightCollision}: the server owns damage, so the client only reports when the original would
     * have found something to do (a hard wall hit, or entities in the inflated bounding box while moving fast enough).
     */
    public static void sendImpact(LivingEntity self, int kind, double vel, FlightConfig cfg) {
        if (!cfg.anyCollision() || self.noPhysics) {
            return;
        }
        Vec3 m = self.getDeltaMovement();
        double newVel = Math.sqrt(m.x * m.x + m.y * m.y + m.z * m.z);
        boolean wall = self.horizontalCollision && (cfg.blocksTakeDamage() || cfg.blocksStopFlying())
                && FlightPhysics.wallDamage(vel, newVel) > 0.0f;
        boolean entities = cfg.entitiesDealDamage() && FlightPhysics.entityDamage(newVel) > 0.0f
                && !self.level().getEntitiesOfClass(LivingEntity.class, impactBox(self), e -> e != self).isEmpty();
        if (wall || entities) {
            ModNetwork.sendToServer(ControlledFlightPacket.impact(kind, self.horizontalCollision, vel, m));
        }
    }

    /** Original: {@code boundingBox.copy().expand(width, 0, width)}. */
    public static net.minecraft.world.phys.AABB impactBox(LivingEntity self) {
        return self.getBoundingBox().inflate(self.getBbWidth(), 0.0, self.getBbWidth());
    }

    /** Applies an attribute-style (operation 0 add, 1 multiply base, 2 multiply total) list to {@code base}. */
    public static float applyAttribute(java.util.List<com.fiskmods.heroes.common.hero.AttributeEntry> entries,
                                       com.fiskmods.heroes.common.hero.HeroAttribute attribute, float base) {
        double add = 0.0;
        double mul1 = 0.0;
        double mul2 = 1.0;
        for (com.fiskmods.heroes.common.hero.AttributeEntry e : entries) {
            if (e.attribute() != attribute) continue;
            switch (e.operation()) {
                case 0 -> add += e.amount();
                case 1 -> mul1 += e.amount();
                default -> mul2 *= 1.0 + e.amount();
            }
        }
        return (float) ((base + add) * (1.0 + mul1) * mul2);
    }

    public static void playSound(LivingEntity entity, @Nullable Hero hero, ModifierEntry entry, String key) {
        java.util.List<String> ids = com.fiskmods.heroes.common.hero.modifier.movement.MovementHelper.resolveSoundIds(hero, entry, key);
        if (!ids.isEmpty()) {
            CombatHelper.playSound(entity, ids.get(ids.size() == 1 ? 0 : entity.getRandom().nextInt(ids.size())), 1.0f, 1.0f);
        }
    }

    public static boolean isFlying(@Nullable LivingEntity entity) {
        if (entity == null) return false;
        return HeroDataProvider.get(entity).map(d -> d.getBoolean(FLYING)).orElse(false);
    }
}

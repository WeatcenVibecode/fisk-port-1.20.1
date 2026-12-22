package com.fiskmods.heroes.common.flight;

import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroAttribute;
import com.fiskmods.heroes.common.hero.HeroHelper;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.fiskmods.heroes.mixin.ServerGamePacketListenerAccess;
import com.fiskmods.heroes.common.network.ControlledFlightPacket;
import com.fiskmods.heroes.common.network.ModNetwork;
import com.fiskmods.heroes.common.network.SyncHeroDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Server half of {@code controlled_flight}: validates the client-reported toggles / collisions and runs the parts of the original
 * {@code ModifierControlledFlight.onUpdate} that do not depend on input (timers, fall distance, dive and roll bookkeeping).
 */
public final class ControlledFlightServer {
    private static final String BOOSTING = "fiskheroes:flight_boosting";
    private static final float MAX_SPEED = 10.0f;

    private ControlledFlightServer() {}

    public static void apply(ServerPlayer player, ControlledFlightPacket pkt) {
        Hero hero = HeroHelper.getHero(player);
        if (hero == null) {
            return;
        }
        HeroDataProvider.get(player).ifPresent(data -> {
            if (pkt.op == ControlledFlightPacket.Op.SET_GLIDING
                    || pkt.op == ControlledFlightPacket.Op.IMPACT && pkt.value == ControlledFlightPacket.KIND_GLIDING) {
                applyGliding(player, hero, data, pkt);
                return;
            }
            ModifierEntry entry = ControlledFlight.findEntry(player, data);
            if (entry == null) {
                return;
            }
            FlightConfig cfg = FlightConfig.fromJson(entry.getConfig());
            switch (pkt.op) {
                case SET_FLYING -> {
                    boolean want = pkt.value != 0;
                    boolean flying = data.getBoolean(ControlledFlight.FLYING);
                    if (want && !flying && !player.isShiftKeyDown() && !player.isPassenger() && !player.getAbilities().flying) {
                        data.set(ControlledFlight.FLYING, true, true);
                        data.set(ControlledFlight.DIVING, false, true);
                        ControlledFlight.playSound(player, hero, entry, "ENABLE");
                    } else if (!want && flying) {
                        data.set(ControlledFlight.FLYING, false, true);
                    }
                }
                case DIVE -> {
                    if (cfg.diveSpeedRetention() > 0.0f && cfg.canBoost() && !data.getBoolean(ControlledFlight.FLYING)
                            && !data.getBoolean(ControlledFlight.DIVING)) {
                        data.set(ControlledFlight.DIVING, true, true);
                        ControlledFlight.playSound(player, hero, entry, "DIVE");
                    }
                }
                case ROLL -> {
                    int dir = Integer.signum(pkt.value);
                    if (dir != 0 && data.getBoolean(ControlledFlight.FLYING) && cfg.canBoost() && cfg.rollDuration() != 0
                            && data.getFloat(ControlledFlight.ROLL_TIMER) == 0.0f) {
                        data.set(ControlledFlight.ROLL_TIMER, (float) dir, true);
                        ControlledFlight.playSound(player, hero, entry, "ROLL");
                    }
                }
                case IMPACT -> impact(player, hero, entry, data, cfg, pkt);
                case SET_GLIDING -> {}
            }
            if (data.isDirty()) {
                ModNetwork.sendToTrackingAndSelf(player, new SyncHeroDataPacket(player.getId(), data.popDirtyTag()));
            }
        });
    }

    private static void applyGliding(ServerPlayer player, Hero hero, IHeroData data, ControlledFlightPacket pkt) {
        ModifierEntry entry = Gliding.findEntry(player, data);
        if (entry == null) {
            return;
        }
        if (pkt.op == ControlledFlightPacket.Op.IMPACT) {
            impact(player, hero, entry, data, FlightConfig.fromJson(entry.getConfig()), pkt);
        } else {
            boolean want = pkt.value != 0;
            boolean powered = GlidePhysics.Config.fromJson(entry.getConfig()).powered();
            if (want != data.getBoolean(Gliding.GLIDING) && (!want || !Gliding.shouldDisable(player, powered))) {
                data.set(Gliding.GLIDING, want, true);
                ControlledFlight.playSound(player, hero, entry, want ? "ENABLE" : "DISABLE");
            }
        }
        if (data.isDirty()) {
            ModNetwork.sendToTrackingAndSelf(player, new SyncHeroDataPacket(player.getId(), data.popDirtyTag()));
        }
    }

    /** Port of {@code SHHelper.doFlightCollision}, fed with the numbers the client measured. */
    private static void impact(ServerPlayer player, Hero hero, ModifierEntry entry, IHeroData data, FlightConfig cfg,
                               ControlledFlightPacket pkt) {
        String var = switch (pkt.value) {
            case ControlledFlightPacket.KIND_DIVING -> ControlledFlight.DIVING;
            case ControlledFlightPacket.KIND_GLIDING -> Gliding.GLIDING;
            default -> ControlledFlight.FLYING;
        };
        if (!data.getBoolean(var) || !cfg.anyCollision() || player.noPhysics) {
            return;
        }
        if (!Float.isFinite(pkt.vel) || !Float.isFinite(pkt.mx) || !Float.isFinite(pkt.my) || !Float.isFinite(pkt.mz)) {
            return;
        }
        Vec3 motion = new Vec3(pkt.mx, pkt.my, pkt.mz);
        double newVel = motion.length();
        double vel = pkt.vel;
        if (newVel > MAX_SPEED || vel < 0.0 || vel > MAX_SPEED) {
            return;
        }

        boolean flag = true;
        if (pkt.flag) {
            float f = FlightPhysics.wallDamage(vel, newVel);
            if (f > 0.0f) {
                if (cfg.blocksTakeDamage()) {
                    player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                            f > 4.0f ? SoundEvents.PLAYER_BIG_FALL : SoundEvents.PLAYER_SMALL_FALL, SoundSource.PLAYERS, 1.0f, 1.0f);
                    player.hurt(player.damageSources().flyIntoWall(), f);
                }
                if (cfg.blocksStopFlying()) {
                    flag = false;
                    data.set(var, false, true);
                }
                ControlledFlight.playSound(player, hero, entry, "IMPACT_BLOCK");
            }
        }

        float damage = FlightPhysics.entityDamage(newVel);
        if (flag && cfg.entitiesDealDamage() && damage > 0.0f) {
            damage = ControlledFlight.applyAttribute(hero.resolveAttributes(HeroHelper.createProxy(player, data)),
                    HeroAttribute.IMPACT_DAMAGE, damage);
            DamageSource source = player.damageSources().playerAttack(player);
            flag = false;
            for (LivingEntity target : player.level().getEntitiesOfClass(LivingEntity.class, ControlledFlight.impactBox(player),
                    e -> e != player && e.isAlive() && !e.isSpectator())) {
                if (target.hurt(source, damage)) {
                    if (cfg.knockback() > 0.0f) {
                        target.setDeltaMovement(target.getDeltaMovement().add(
                                motion.x * cfg.knockback(), motion.y * cfg.knockback() + 0.1, motion.z * cfg.knockback()));
                        target.hurtMarked = true;
                    }
                    flag = true;
                }
            }
            if (flag) {
                player.invulnerableTime = 20;
                player.fallDistance = 0.0f;
                if (cfg.entitiesStopFlying()) {
                    data.set(var, false, true);
                }
                ControlledFlight.playSound(player, hero, entry, "IMPACT_ENTITY");
            }
        }
    }

    /** Server-side {@code onUpdate} (enabled, END phase) minus the client-only input handling. */
    public static void tick(ServerPlayer player, Hero hero, ModifierEntry entry, IHeroData data) {
        FlightConfig cfg = FlightConfig.fromJson(entry.getConfig());
        boolean flying = data.getBoolean(ControlledFlight.FLYING);
        boolean sprinting = player.isSprinting();
        boolean boosting = flying && cfg.canBoost() && sprinting;

        if (flying) {
            // Original: motionY >= 0 / non-boost flight clears the fall distance; boosting only does so unless diving steeply.
            double dy = player.getY() - player.yo;
            boolean reset = !boosting || FlightPhysics.boostResetsFallDistance(dy, cfg.boostSpeed(), com.fiskmods.heroes.common.hook.MixinHooks.getScale(player));
            if (reset) {
                player.fallDistance = 0.0f;
            }
        } else if (player.getY() - player.yo >= 0.0) {
            player.fallDistance = 0.0f;
        }

        if (data.getBoolean(ControlledFlight.DIVING) && (flying || player.onGround() || player.isShiftKeyDown())) {
            data.set(ControlledFlight.DIVING, false, true);
        }

        data.set("fiskheroes:prev_flight_timer", data.getFloat(ControlledFlight.FLIGHT_TIMER), false);
        data.set("fiskheroes:prev_flight_boost_timer", data.getFloat(ControlledFlight.BOOST_TIMER), false);
        data.set(ControlledFlight.ROLL_TIMER, FlightPhysics.rollDecay(data.getFloat(ControlledFlight.ROLL_TIMER), cfg.rollDuration()), false);
        data.incrementData(ControlledFlight.FLIGHT_TIMER, 10, flying);
        data.incrementData(ControlledFlight.BOOST_TIMER, 8, boosting);

        if (boosting != data.getBoolean(BOOSTING)) {
            data.set(BOOSTING, boosting, false);
            if (boosting) {
                ControlledFlight.playSound(player, hero, entry, "BOOST");
            }
        }

        if (flying || data.getBoolean(ControlledFlight.DIVING)) {
            // The client moves itself; without this the vanilla "Flying is not enabled on this server" check kicks after ~4s.
            ((ServerGamePacketListenerAccess) player.connection).fiskheroes$setAboveGroundTickCount(0);
        }
    }

    /** Called while the hero has no controlled_flight modifier enabled (mask off, suit removed...). */
    public static void tickInactive(IHeroData data) {
        if (data.getBoolean(ControlledFlight.FLYING)) {
            data.set(ControlledFlight.FLYING, false, true);
        }
        if (data.getBoolean(ControlledFlight.DIVING)) {
            data.set(ControlledFlight.DIVING, false, true);
        }
        data.set(ControlledFlight.ROLL_TIMER, 0.0f, false);
        data.set(BOOSTING, false, false);
        data.incrementData(ControlledFlight.FLIGHT_TIMER, 10, false);
        data.incrementData(ControlledFlight.BOOST_TIMER, 8, false);
    }
}

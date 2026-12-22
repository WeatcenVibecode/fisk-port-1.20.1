package com.fiskmods.heroes.common.projectile;

import com.fiskmods.heroes.FiskHeroesMod;
import com.fiskmods.heroes.common.network.ModNetwork;
import com.fiskmods.heroes.common.network.ShotRayPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Server side of the shot rays (original {@code ProjectileSimulator}). */
@Mod.EventBusSubscriber(modid = FiskHeroesMod.MOD_ID)
public final class ShotRays {
    private record Active(ServerLevel level, Entity shooter, ShotRay ray, Consumer<Entity> onHit) {
    }

    private static final List<Active> ACTIVE = new ArrayList<>();

    private ShotRays() {
    }

    public static void fire(Entity shooter, ShotRay ray, Consumer<Entity> onHit) {
        if (shooter.level() instanceof ServerLevel level) {
            ACTIVE.add(new Active(level, shooter, ray, onHit));
            ModNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> shooter),
                    new ShotRayPacket(shooter.getId(), ray.origin, ray.target, (float) ray.duration, (float) ray.radius, ray.trail));
        }
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || ACTIVE.isEmpty()) {
            return;
        }
        for (Active shot : List.copyOf(ACTIVE)) {
            if (shot.level == event.level && !shot.ray.tick(shot.level, shot.shooter, shot.onHit)) {
                ACTIVE.remove(shot);
            }
        }
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        ACTIVE.clear();
    }
}

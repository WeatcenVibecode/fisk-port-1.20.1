package com.fiskmods.heroes.common.entity;

import com.fiskmods.heroes.FiskHeroesMod;
import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroHelper;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.fiskmods.heroes.common.hero.modifier.combat.TentaclesModifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.entity.EntityTeleportEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** When the arms are put away or let go regardless of the wearer's keys (original {@code CommonEventHandler}). */
@Mod.EventBusSubscriber(modid = FiskHeroesMod.MOD_ID)
public final class TentacleEvents {
    private TentacleEvents() {
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        TentaclesModifier.retract(event.getEntity()); // ids saved by a server that stopped mean nothing now
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        TentaclesModifier.retract(event.getEntity());
    }

    @SubscribeEvent
    public static void onChangeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        TentaclesModifier.retract(event.getEntity());
    }

    /** Teleporting with an ender pearl gets the victim out of an arm's grip. */
    @SubscribeEvent
    public static void onEnderTeleport(EntityTeleportEvent.EnderEntity event) {
        Entity held = event.getEntity();
        if (held.level().isClientSide) {
            return;
        }
        AABB around = held.getBoundingBox().inflate(32.0);
        for (LivingEntity holder : held.level().getEntitiesOfClass(LivingEntity.class, around)) {
            for (TentacleEntity tentacle : TentaclesModifier.tentacles(holder)) {
                if (tentacle.getHookedEntity() == held) {
                    tentacle.hook(null);
                }
            }
        }
    }

    /** Hanging from the arms (or flying) is as good as standing when mining. */
    @SubscribeEvent
    public static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        Player player = event.getEntity();
        IHeroData data = HeroDataProvider.get(player).orElse(null);
        if (data != null && !player.onGround() && isHeld(player, data)) {
            event.setNewSpeed(event.getNewSpeed() * 5.0f);
        }
    }

    private static boolean isHeld(Player player, IHeroData data) {
        if (player.getAbilities().flying || data.getBoolean("fiskheroes:hovering") || data.getBoolean("fiskheroes:flying")) {
            return true;
        }
        if (!data.getBoolean(TentaclesModifier.KEY_LIFT)) {
            return false;
        }
        Hero hero = HeroHelper.getHero(player);
        ModifierEntry entry = hero == null ? null : TentaclesModifier.entry(player, hero);
        return entry != null && TentaclesModifier.isClimbing(player, data, entry.getConfig());
    }
}

package com.fiskmods.heroes.client;

import com.fiskmods.heroes.common.block.BlocksItemsModule;
import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroHelper;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.fiskmods.heroes.common.hero.modifier.IHeroModifier;
import com.fiskmods.heroes.common.hero.modifier.ModifierRegistry;
import com.fiskmods.heroes.common.hero.modifier.combat.AbstractProjectileAbilityModifier;
import com.fiskmods.heroes.common.projectile.EnergyProjectileEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.phys.AABB;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * {@code shot_<ability>_<view>} scenarios: the suit aims, then fires its ability through the server code a key press would
 * reach, a few ticks before the screenshot so the shot is still in the air.
 */
final class ShotAutotestScript {
    private static final Logger LOGGER = LoggerFactory.getLogger("FiskHeroes-Autotest");
    static final int FIRE_TICK = 30;

    private ShotAutotestScript() {
    }

    static void tick(Minecraft mc, int t, String fileName) {
        var server = mc.getSingleplayerServer();
        if (server == null || mc.player == null || mc.level == null) {
            return;
        }
        if (t == 1) {
            server.execute(() -> {
                ServerPlayer sp = server.getPlayerList().getPlayers().get(0);
                sp.teleportTo(sp.serverLevel(), 0.5, -60.0, 0.5, 0.0f, 0.0f);
                Item gun = gun(fileName);
                if (gun != null) {
                    sp.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(gun));
                }
                // Held aim also feeds other abilities (Firestorm's flame), so the damage check aims only as it fires
                aim(sp, !fileName.endsWith("_hit.png"));
            });
        }
        if (t == FIRE_TICK) {
            server.execute(() -> {
                ServerPlayer sp = server.getPlayerList().getPlayers().get(0);
                Item gun = gun(fileName);
                if (gun != null && !ability(fileName).equals("shield_throwing")) {
                    sp.getCooldowns().removeCooldown(gun);
                    sp.getMainHandItem().use(sp.level(), sp, InteractionHand.MAIN_HAND);
                } else {
                    aim(sp, true);
                    fire(sp, ability(fileName));
                    aim(sp, !fileName.endsWith("_hit.png"));
                }
            });
        }
        if (fileName.endsWith("_hit.png")) {
            checkTarget(server, t, fileName);
        }
        if (ability(fileName).equals("shield_throwing") && t > FIRE_TICK && t <= FIRE_TICK + 30) {
            for (var entity : mc.level.entitiesForRendering()) {
                if (entity instanceof com.fiskmods.heroes.common.projectile.ThrownShieldEntity shield) {
                    LOGGER.info("[FiskHeroes-Autotest] SHIELD {} t={} rel=({}, {}, {}) speed={} returning={}", fileName, t,
                            shield.getX() - mc.player.getX(), shield.getY() - mc.player.getY(),
                            shield.getZ() - mc.player.getZ(), shield.getDeltaMovement().length(), shield.isReturning());
                }
            }
        }
        if (t > FIRE_TICK && t <= FIRE_TICK + 5) {
            for (var entity : mc.level.entitiesForRendering()) {
                if (entity instanceof EnergyProjectileEntity shot) {
                    LOGGER.info("[FiskHeroes-Autotest] SHOT {} t={} kind={} rel=({}, {}, {}) speed={}", fileName, t,
                            shot.getKind(), shot.getX() - mc.player.getX(), shot.getY() - mc.player.getY(),
                            shot.getZ() - mc.player.getZ(), shot.getDeltaMovement().length());
                    break;
                }
            }
        }
    }

    private static void aim(ServerPlayer sp, boolean aiming) {
        HeroDataProvider.get(sp).ifPresent(d -> {
            d.set("fiskheroes:dyn/nanites", true, true);
            d.set("fiskheroes:dyn/nanite_timer", 1.0f, true);
            d.set("fiskheroes:aiming", aiming, true);
            d.set("fiskheroes:aiming_timer", aiming ? 1.0f : 0.0f, true);
            d.set("fiskheroes:aimed_timer", aiming ? 1.0f : 0.0f, true);
        });
    }

    /** A villager in the line of fire; its health before and after shows whether the shot lands. */
    private static void checkTarget(MinecraftServer server, int t, String fileName) {
        if (t != 2 && t != FIRE_TICK - 1 && t != FIRE_TICK + 15) {
            return;
        }
        server.execute(() -> {
            ServerPlayer sp = server.getPlayerList().getPlayers().get(0);
            var level = sp.serverLevel();
            AABB area = new AABB(-4.0, -61.0, 2.0, 5.0, -56.0, 12.0);
            if (t == 2) {
                level.getEntitiesOfClass(Villager.class, area.inflate(40.0)).forEach(Entity::discard);
                Villager villager = EntityType.VILLAGER.create(level);
                if (villager != null) {
                    villager.moveTo(0.34, -60.0, 6.5, 180.0f, 0.0f);
                    villager.setNoAi(true);
                    level.addFreshEntity(villager);
                }
                return;
            }
            for (Villager villager : level.getEntitiesOfClass(Villager.class, area)) {
                LOGGER.info("[FiskHeroes-Autotest] SHOT target {} t={} health={}", fileName, t, villager.getHealth());
                return;
            }
            LOGGER.info("[FiskHeroes-Autotest] SHOT target {} t={} gone", fileName, t);
        });
    }

    private static String ability(String fileName) {
        return fileName.substring("shot_".length(), fileName.lastIndexOf('_'));
    }

    /** The weapon of a scenario that fires one, null for suit abilities. */
    private static Item gun(String fileName) {
        return switch (ability(fileName)) {
            case "chronos_rifle" -> BlocksItemsModule.CHRONOS_RIFLE.get();
            case "rips_gun" -> BlocksItemsModule.RIP_HUNTERS_GUN.get();
            case "shield_throwing" -> BlocksItemsModule.CAPTAIN_AMERICAS_SHIELD.get();
            default -> null;
        };
    }

    private static void fire(ServerPlayer sp, String ability) {
        Hero hero = HeroHelper.getHero(sp);
        HeroDataProvider.get(sp).ifPresent(data -> {
            for (ModifierEntry entry : HeroHelper.getActiveModifiers(hero, HeroHelper.createProxy(sp, data))) {
                IHeroModifier modifier = ModifierRegistry.get(entry.getBaseId());
                if (entry.getBaseId().getPath().equals(ability) && modifier instanceof AbstractProjectileAbilityModifier m) {
                    data.set("fiskheroes:aimed_timer", 1.0f, false);
                    boolean fired = m.tryFire(sp, hero, entry, data);
                    LOGGER.info("[FiskHeroes-Autotest] SHOT fired {} = {}", ability, fired);
                }
            }
        });
    }
}

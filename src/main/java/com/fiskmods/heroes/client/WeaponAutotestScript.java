package com.fiskmods.heroes.client;

import com.fiskmods.fisktag.FiskTagGameManager;
import com.fiskmods.fisktag.FiskTagGameMode;
import com.fiskmods.fisktag.FiskTagTeam;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

/**
 * FiskTag weapon shots for the autotest harness: {@code weapon_<id>} holds the weapon (first person, third person
 * front and side), {@code weapon_scope_<id>} scopes in a match, {@code weapon_shot_<id>} fires, {@code weapon_gui} and
 * {@code weapon_ground} show the item outside the hand. The suit weapons: {@code weapon_hero_<item>[_dual]},
 * {@code weapon_use_<item>} with the use button held, {@code weapon_fire_<item>} just after firing,
 * {@code weapon_livery_<item>} in the suit the scenario wears, {@code weapon_hero_gui} and {@code weapon_hero_ground}.
 */
final class WeaponAutotestScript {
    static final List<String> WEAPONS = List.of("rifle", "pistols", "sniper", "shotgun", "scatter_blaster", "automatic",
            "tesla_gun", "railgun", "rocket_launcher", "mortar", "burst_rifle");
    static final List<String> HERO_WEAPONS = List.of("captain_americas_shield", "katana", "chokuto", "scimitar",
            "tactical_tonfa", "bo_staff", "ruptures_scythe", "cold_gun", "heat_gun", "rip_hunters_gun", "chronos_rifle",
            "grappling_gun", "desert_eagle", "beretta_93r", "compound_bow");

    private static final Logger LOGGER = LoggerFactory.getLogger("FiskHeroes-Autotest");
    private static ArmorStand camera;
    /** The inventory shot needs survival; the following scenarios get back whatever mode they would have had. */
    private static GameType previousMode = GameType.SURVIVAL;

    private WeaponAutotestScript() {}

    static void tick(Minecraft mc, int t, String fileName) {
        LocalPlayer p = mc.player;
        if (p == null) {
            return;
        }
        String prefix = fileName.substring(0, fileName.length() - 4);
        if (t <= 20 || !prefix.endsWith("_gui")) {
            p.setYRot(0.0f);
            p.setXRot(prefix.endsWith("_ground") ? 40.0f : 0.0f);
        }
        if (prefix.startsWith("weapon_wheel_")) {
            wheel(mc, p, t, prefix);
        } else if (prefix.startsWith("weapon_scope_")) {
            scope(mc, t, prefix, prefix.substring("weapon_scope_".length()));
        } else if (prefix.startsWith("weapon_shot_")) {
            shotFired(mc, p, t, prefix, prefix.substring("weapon_shot_".length()));
        } else if (prefix.equals("weapon_gui")) {
            gui(mc, p, t, prefix, WEAPONS);
        } else if (prefix.equals("weapon_hero_gui")) {
            gui(mc, p, t, prefix, HERO_WEAPONS);
        } else if (prefix.equals("weapon_ground")) {
            ground(mc, p, t, prefix, WEAPONS);
        } else if (prefix.equals("weapon_hero_ground")) {
            ground(mc, p, t, prefix, HERO_WEAPONS);
        } else if (prefix.startsWith("armor_")) {
            armor(mc, p, t, prefix);
        } else if (prefix.startsWith("weapon_suit_")) {
            suit(mc, p, t, prefix);
        } else if (prefix.startsWith("weapon_menu_")) {
            menu(mc, p, t, prefix);
        } else if (prefix.startsWith("weapon_hero_")) {
            hold(mc, p, t, prefix, prefix.substring("weapon_hero_".length()));
        } else if (prefix.startsWith("weapon_livery_")) {
            // weapon_livery_<item>__<suit>
            String item = prefix.substring("weapon_livery_".length());
            hold(mc, p, t, prefix, item.substring(0, item.indexOf("__")));
        } else if (prefix.startsWith("weapon_use_")) {
            if (t == 2) {
                server(mc, sp -> sp.getInventory().setItem(9, new ItemStack(net.minecraft.world.item.Items.ARROW, 16)));
            }
            if (t == 12) mc.options.keyUse.setDown(true);
            hold(mc, p, t, prefix, prefix.substring("weapon_use_".length()));
            // Once more with the item long raised: the equip dip is over
            grab(mc, t, 33, prefix + "_held.png");
            if (t == 33) mc.options.keyUse.setDown(false);
        } else if (prefix.startsWith("weapon_fire_")) {
            if (t == 2) {
                server(mc, sp -> give(sp, prefix.substring("weapon_fire_".length())));
            }
            mc.options.keyAttack.setDown(t >= 6 && t <= 16); // taking aim
            if (t == 12) KeyMapping.click(mc.options.keyUse.getKey());
            // A grab holds the frame drawn before this tick, so the shot (made in tick 13) shows from 14 on
            grab(mc, t, 14, prefix + "_flash.png");
            grab(mc, t, 15, prefix + "_recoil.png");
        } else {
            hold(mc, p, t, prefix, prefix.substring("weapon_".length()));
        }
    }

    private static void hold(Minecraft mc, LocalPlayer p, int t, String prefix, String weapon) {
        if (t == 2) {
            server(mc, sp -> give(sp, weapon));
        }
        if (t == 14) mc.options.setCameraType(CameraType.FIRST_PERSON);
        grab(mc, t, 16, prefix + "_fp.png");
        // Third person from in front and from the side, through a free camera
        camera(mc, p, t, 18, 24, 0.0, 0.1, 2.2, 180.0f);
        grab(mc, t, 22, prefix + "_front.png");
        camera(mc, p, t, 26, 32, -2.2, 0.1, 0.3, -90.0f);
        grab(mc, t, 30, prefix + "_side.png");
    }

    /** One suit close up from the front and the back, then its arm in first person. */
    private static void armor(Minecraft mc, LocalPlayer p, int t, String prefix) {
        if (t == 14) mc.options.setCameraType(CameraType.FIRST_PERSON);
        camera(mc, p, t, 18, 26, 0.0, 0.0, 1.9, 180.0f);
        grab(mc, t, 24, prefix + "_front.png");
        camera(mc, p, t, 28, 36, 0.0, 0.0, -1.9, 0.0f);
        grab(mc, t, 34, prefix + "_back.png");
        grab(mc, t, 42, prefix + "_fp.png");
    }

    /** The stored weapons on the suit, then the first one taken into the hand with the weapon key. */
    private static void suit(Minecraft mc, LocalPlayer p, int t, String prefix) {
        if (t == 14) mc.options.setCameraType(CameraType.FIRST_PERSON);
        camera(mc, p, t, 18, 24, 0.0, 0.1, 2.2, 180.0f);
        grab(mc, t, 22, prefix + "_front.png");
        camera(mc, p, t, 26, 32, 0.0, 0.1, -2.2, 0.0f);
        grab(mc, t, 30, prefix + "_back.png");
        camera(mc, p, t, 34, 40, -2.2, 0.1, 0.3, -90.0f);
        grab(mc, t, 38, prefix + "_side.png");
        var hero = com.fiskmods.heroes.common.hero.HeroHelper.getHero(p);
        if (t == 42 && hero != null) {
            if (hero.getWeapons().size() == 1) {
                KeyMapping.click(ClientKeyBindings.EQUIP_ITEM.getKey());
            } else {
                server(mc, sp -> com.fiskmods.heroes.common.network.HeroKeyBindPacket.apply(sp,
                        new com.fiskmods.heroes.common.network.HeroKeyBindPacket(
                                com.fiskmods.heroes.common.network.HeroKeyBindPacket.ActionType.EQUIP_SLOT, 0, true)));
            }
        }
        camera(mc, p, t, 48, 54, 0.0, 0.1, -2.2, 0.0f);
        grab(mc, t, 52, prefix + "_drawn_back.png");
        camera(mc, p, t, 56, 62, 0.0, 0.1, 2.2, 180.0f);
        grab(mc, t, 60, prefix + "_drawn_front.png");
    }

    /** The weapon menu of a suit with several weapons. */
    private static void menu(Minecraft mc, LocalPlayer p, int t, String prefix) {
        var hero = com.fiskmods.heroes.common.hero.HeroHelper.getHero(p);
        if (t == 14 && hero != null) {
            mc.setScreen(new com.fiskmods.heroes.client.render.weapon.EquipmentMenuScreen(hero, false));
        }
        grab(mc, t, 26, prefix + "_open.png");
        if (t == 28) {
            mc.setScreen(null);
        }
    }

    /** The utility belt key held, the wheel turned once, the key released. */
    private static void wheel(Minecraft mc, LocalPlayer p, int t, String prefix) {
        var hero = com.fiskmods.heroes.common.hero.HeroHelper.getHero(p);
        if (hero == null) {
            return;
        }
        KeyMapping key = hero.getKeyBinds().stream().filter(def -> "UTILITY_BELT".equals(def.id()) && def.slot() > 0)
                .map(def -> ClientKeyBindings.ABILITY_KEYS[def.slot() - 1]).findFirst().orElse(null);
        if (key == null) {
            return;
        }
        if (t == 6) key.setDown(true);
        if (t == 14) {
            com.fiskmods.heroes.common.network.ModNetwork.sendToServer(new com.fiskmods.heroes.common.network.HeroKeyBindPacket(
                    com.fiskmods.heroes.common.network.HeroKeyBindPacket.ActionType.EQUIPMENT_SCROLL, 1, true));
            EquipmentWheelHud.scrolled(1);
        }
        grab(mc, t, 28, prefix + "_open.png");
        if (t == 30) key.setDown(false);
        grab(mc, t, 42, prefix + "_current.png");
    }

    private static void scope(Minecraft mc, int t, String prefix, String weapon) {
        if (t == 2) {
            server(mc, sp -> {
                give(sp, weapon);
                var match = FiskTagGameManager.getMatch();
                match.joinPlayer(sp.getUUID(), sp.getScoreboardName(), FiskTagTeam.RED);
                match.start(600, FiskTagGameMode.DEATHMATCH);
                FiskTagGameManager.syncAllMatchPlayers(sp.server);
            });
        }
        grab(mc, t, 16, prefix + "_aim.png");
        if (t == 18) mc.options.keyShift.setDown(true);
        grab(mc, t, 34, prefix + "_scoped.png");
        if (t == 36) {
            mc.options.keyShift.setDown(false);
            server(mc, sp -> {
                FiskTagGameManager.getMatch().resetToIdle();
                FiskTagGameManager.getMatch().leavePlayer(sp.getUUID());
                FiskTagGameManager.clearClientHud(sp);
            });
        }
    }

    private static void shotFired(Minecraft mc, LocalPlayer p, int t, String prefix, String weapon) {
        boolean firstPerson = prefix.endsWith("_fp");
        if (firstPerson) {
            weapon = weapon.substring(0, weapon.length() - 3);
        }
        String id = weapon;
        if (t == 2) {
            server(mc, sp -> give(sp, id));
        }
        if (id.equals("automatic")) {
            if (t == 12) {
                KeyMapping.click(mc.options.keyUse.getKey());
            }
            if (t >= 12 && t <= 32) {
                mc.options.keyUse.setDown(t < 32);
            }
            grab(mc, t, 29, prefix + "_burst.png");
            grab(mc, t, 37, prefix + "_after.png");
            return;
        }
        if (id.equals("wpx")) {
            String[] heroes = {"tgheroes:thor", "tgheroes:cable", "tgheroes:loki"};
            int n = (t - 10) / 100, k = (t - 10) % 100;
            if (t >= 10 && n < heroes.length) {
                var hero = com.fiskmods.heroes.common.hero.HeroRegistry.get(new net.minecraft.resources.ResourceLocation(heroes[n]));
                if (hero == null) return;
                if (k == 0) server(mc, sp -> {
                    sp.getInventory().clearContent();
                    for (var slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET})
                        sp.setItemSlot(slot, hero.getRequiredSlots().contains(slot) ? com.fiskmods.heroes.common.item.SuperheroArmorItem.createSuitPiece(hero, slot) : ItemStack.EMPTY);
                });
                if (k == 15) server(mc, sp -> org.slf4j.LoggerFactory.getLogger("LT").info("{} weapons={} swapped={}", hero.getId(), hero.getWeapons().size(), com.fiskmods.heroes.common.hero.SuitWeapons.swap(sp, hero, 0)));
                if (k == 40) org.slf4j.LoggerFactory.getLogger("LT").info("held={} tag={} name={}", p.getMainHandItem().getItem(), p.getMainHandItem().getTag(), p.getMainHandItem().getHoverName().getString());
                if (k == 45) grab(mc, t, t, "wp_" + n + "_fp.png");
                if (k == 50) mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
                if (k == 75) grab(mc, t, t, "wp_" + n + "_tp.png");
                if (k == 80) mc.options.setCameraType(CameraType.FIRST_PERSON);
            }
            return;
        }
        // The railgun fires when the held button is let go after its charge
        if (id.equals("railgun")) {
            if (t == 12) {
                KeyMapping.click(mc.options.keyUse.getKey());
            }
            if (t >= 12 && t <= 46) {
                mc.options.keyUse.setDown(t < 46);
            }
            camera(mc, p, t, 11, 52, -7.0, 0.6, 4.0, -90.0f);
            grab(mc, t, 44, prefix + "_charging.png");
            grab(mc, t, 51, prefix + "_tracer.png");
            return;
        }
        mc.options.keyAttack.setDown(t >= 6 && t <= 16); // pistols only fire while aiming
        if (t == 12) {
            KeyMapping.click(mc.options.keyUse.getKey());
        }
        if (firstPerson) {
            grab(mc, t, 15, prefix + "_tracer.png");
            grab(mc, t, 17, prefix + "_after.png");
        } else {
            camera(mc, p, t, 11, 19, -7.0, 0.6, 4.0, -90.0f);
            grab(mc, t, 15, prefix + "_tracer.png");
            grab(mc, t, 17, prefix + "_after.png");
        }
    }

    private static void gui(Minecraft mc, LocalPlayer p, int t, String prefix, List<String> weapons) {
        if (t == 2) {
            server(mc, sp -> {
                previousMode = sp.gameMode.getGameModeForPlayer();
                sp.setGameMode(GameType.SURVIVAL);
                for (int i = 0; i < weapons.size(); i++) {
                    sp.getInventory().setItem(i, stack(weapons.get(i)));
                }
            });
        }
        if (t == 10) mc.setScreen(new InventoryScreen(p));
        grab(mc, t, 18, prefix + "_inventory.png");
        if (t == 20) {
            mc.setScreen(null);
            server(mc, sp -> sp.setGameMode(previousMode));
        }
    }

    private static void ground(Minecraft mc, LocalPlayer p, int t, String prefix, List<String> weapons) {
        if (t == 2) {
            server(mc, sp -> {
                for (int i = 0; i < weapons.size(); i++) {
                    ItemEntity item = new ItemEntity(sp.level(), 2.9 - (i % 6) * 1.1, -59.9, 2.4 + (i / 6) * 1.3,
                            stack(weapons.get(i)), 0, 0, 0);
                    item.setNeverPickUp();
                    sp.level().addFreshEntity(item);
                }
            });
        }
        if (t == 14) mc.options.setCameraType(CameraType.FIRST_PERSON);
        grab(mc, t, 24, prefix + "_items.png");
        if (t == 26) {
            server(mc, sp -> sp.serverLevel().getEntitiesOfClass(ItemEntity.class, sp.getBoundingBox().inflate(16.0))
                    .forEach(ItemEntity::discard));
        }
    }

    private static ItemStack stack(String weapon) {
        boolean dual = weapon.endsWith("_dual");
        String id = dual ? weapon.substring(0, weapon.length() - "_dual".length()) : weapon;
        ItemStack stack = new ItemStack(ForgeRegistries.ITEMS.getValue(
                new ResourceLocation("fiskheroes", HERO_WEAPONS.contains(id) ? id : "fisktag_" + id)));
        if (dual) {
            stack.getOrCreateTag().putBoolean("Dual", true);
        }
        return stack;
    }

    private static void give(ServerPlayer sp, String weapon) {
        ItemStack stack = stack(weapon);
        if (stack.isEmpty()) {
            LOGGER.warn("[FiskHeroes-Autotest] No item for weapon '{}'", weapon);
        }
        sp.setItemSlot(EquipmentSlot.MAINHAND, stack);
    }

    private static void camera(Minecraft mc, LocalPlayer p, int t, int from, int to, double side, double up,
                               double forward, float yaw) {
        if (t >= from && t < to) {
            if (camera == null || camera.level() != mc.level) {
                camera = new ArmorStand(mc.level, 0, 0, 0);
                camera.setInvisible(true);
                camera.setNoGravity(true);
            }
            double x = p.getX() + side;
            double y = p.getY() + up - 0.4;
            double z = p.getZ() + forward;
            camera.moveTo(x, y, z, yaw, 0.0f);
            camera.setYHeadRot(yaw);
            camera.xo = camera.xOld = x;
            camera.yo = camera.yOld = y;
            camera.zo = camera.zOld = z;
            camera.yRotO = yaw;
            camera.yHeadRotO = yaw;
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.setCameraEntity(camera);
            mc.gameRenderer.setRenderHand(false);
        }
        if (t == to) {
            mc.setCameraEntity(p);
            mc.gameRenderer.setRenderHand(true);
        }
    }

    private static void grab(Minecraft mc, int t, int at, String name) {
        if (t == at) {
            Screenshot.grab(mc.gameDirectory, name, mc.getMainRenderTarget(),
                    msg -> LOGGER.info("[FiskHeroes-Autotest] Saved screenshot '{}'", name));
        }
    }

    private static void server(Minecraft mc, java.util.function.Consumer<ServerPlayer> action) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayers().get(0)));
    }
}

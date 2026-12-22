package com.fiskmods.heroes.client;

import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.entity.TentacleEntity;
import com.fiskmods.heroes.common.hero.modifier.combat.TentaclesModifier;
import com.fiskmods.heroes.common.network.HeroKeyBindPacket;
import com.fiskmods.heroes.common.network.ModNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.block.Blocks;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Scripted input for the {@code ock_*} scenarios: the arms are worked with the same key packets a player sends. */
final class OckAutotestScript {
    private static final Logger LOGGER = LoggerFactory.getLogger("FiskHeroes-Autotest");
    /** Villagers of the running scenario; removed when the next one starts. */
    private static final java.util.List<Villager> TARGETS = new java.util.ArrayList<>();

    private OckAutotestScript() {
    }

    static void tick(Minecraft mc, int t, String fileName) {
        if (mc.player == null || mc.getSingleplayerServer() == null) {
            return;
        }
        var server = mc.getSingleplayerServer();
        if (t == 1) {
            server.execute(() -> {
                TARGETS.forEach(Villager::discard);
                TARGETS.clear();
                ServerPlayer sp = server.getPlayerList().getPlayers().get(0);
                sp.teleportTo(sp.serverLevel(), 0.5, -60.0, 0.5, 0.0f, 0.0f);
            });
        }
        if (t == 3) {
            key(5, true);
        }
        if (t == 4) {
            key(5, false);
        }
        if (t == 20 && (fileName.contains("jab") || fileName.contains("strike") || fileName.contains("grab"))) {
            server.execute(() -> {
                ServerPlayer sp = server.getPlayerList().getPlayers().get(0);
                Villager target = new Villager(EntityType.VILLAGER, sp.level());
                target.setNoAi(true);
                target.setSilent(true);
                target.setPersistenceRequired();
                target.setInvulnerable(!fileName.contains("strike"));
                target.moveTo(0.5, -60.0, 4.5, 180.0f, 0.0f);
                sp.level().addFreshEntity(target);
                TARGETS.add(target);
            });
        }
        if (fileName.contains("jab") && t == 30) {
            key(1, true);
        }
        if (fileName.contains("strike")) {
            if (t == 30) {
                key(3, true);
            }
            if (t == 62) {
                key(3, false);
            }
        }
        if (fileName.contains("grab") && t == 30) {
            key(2, true);
        }
        if (fileName.contains("retract") && t == 30) {
            key(5, true);
        }
        if (fileName.contains("lift")) {
            // A real double tap turns the lift on; holding jump afterwards climbs
            if (t == 25 || t == 29 || t == 45) {
                mc.options.keyJump.setDown(true);
            }
            if (t == 27 || t == 31 || t == 55) {
                mc.options.keyJump.setDown(false);
            }
        }
        if (t % 5 == 0 || t > 30 && t < 40) {
            log(mc, t, fileName);
        }
    }

    private static void key(int slot, boolean pressed) {
        ModNetwork.sendToServer(new HeroKeyBindPacket(HeroKeyBindPacket.ActionType.ABILITY_SLOT, slot, pressed));
    }

    private static void log(Minecraft mc, int t, String fileName) {
        IHeroData data = HeroDataProvider.get(mc.player).orElse(null);
        if (data == null) {
            return;
        }
        StringBuilder arms = new StringBuilder();
        for (TentacleEntity arm : TentaclesModifier.tentacles(mc.player)) {
            arms.append(String.format(java.util.Locale.ROOT, " [%d jab=%d rel=(%.2f,%.2f,%.2f)%s%s]", arm.getIndex(),
                    arm.getJabbing(), arm.getX() - mc.player.getX(), arm.getY() - mc.player.getY(), arm.getZ() - mc.player.getZ(),
                    arm.isAnchored() ? " anchored" : "", arm.isHooked() ? " holds" : ""));
        }
        String health = TARGETS.isEmpty() ? "" : " target=" + TARGETS.get(0).getHealth();
        LOGGER.info("[FiskHeroes-Autotest] OCK {} t={} y={} extend={} grab_id={} lift={}{}{}", fileName, t,
                String.format(java.util.Locale.ROOT, "%.2f", mc.player.getY()), data.getFloat(TentaclesModifier.KEY_EXTEND_TIMER),
                data.getRaw("fiskheroes:grab_id"), data.getBoolean(TentaclesModifier.KEY_LIFT), health, arms);
    }
}

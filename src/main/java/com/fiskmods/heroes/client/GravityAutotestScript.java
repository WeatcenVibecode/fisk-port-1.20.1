package com.fiskmods.heroes.client;

import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.network.HeroKeyBindPacket;
import com.fiskmods.heroes.common.network.ModNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * {@code grav_<low|high>_<view>} scenarios: the gravity key is held and the wheel turned to the end, then a pig and an item
 * are dropped into the field and their fall is logged.
 */
final class GravityAutotestScript {
    private static final Logger LOGGER = LoggerFactory.getLogger("FiskHeroes-Autotest");

    private GravityAutotestScript() {
    }

    static void tick(Minecraft mc, int t, String fileName) {
        var server = mc.getSingleplayerServer();
        if (server == null || mc.player == null || mc.level == null) {
            return;
        }
        if (t == 2) {
            server.execute(() -> {
                ServerPlayer sp = server.getPlayerList().getPlayers().get(0);
                sp.teleportTo(sp.serverLevel(), 0.5, -60.0, 0.5, 0.0f, 12.0f);
                for (Entity old : sp.serverLevel().getEntitiesOfClass(Entity.class, new AABB(sp.blockPosition()).inflate(40.0),
                        e -> e instanceof Pig || e instanceof ItemEntity)) {
                    old.discard();
                }
            });
        }
        if (t == 10) ClientKeyBindings.ABILITY_KEYS[1].setDown(true);
        if (t >= 14 && t <= 16) {
            ModNetwork.sendToServer(new HeroKeyBindPacket(HeroKeyBindPacket.ActionType.GRAVITY_SCROLL,
                    fileName.startsWith("grav_high") ? 1 : -1, true));
        }
        if (t == 36) {
            server.execute(() -> {
                ServerPlayer sp = server.getPlayerList().getPlayers().get(0);
                var level = sp.serverLevel();
                Pig pig = EntityType.PIG.spawn(level, sp.blockPosition().offset(2, 6, 6), MobSpawnType.COMMAND);
                if (pig != null) pig.fallDistance = 0.0f;
                ItemEntity item = new ItemEntity(level, -1.5, -54.0, 6.5, new ItemStack(Items.DIAMOND), 0.0, 0.0, 0.0);
                level.addFreshEntity(item);
            });
        }
        if (t >= 36 && t <= 56 && t % 4 == 0) {
            StringBuilder out = new StringBuilder();
            for (Entity e : mc.level.entitiesForRendering()) {
                if (e instanceof Pig || e instanceof ItemEntity) {
                    out.append(' ').append(e.getType().toShortString()).append(" y=")
                            .append(String.format(java.util.Locale.ROOT, "%.3f", e.getY()));
                }
            }
            HeroDataProvider.get(mc.player).ifPresent(data -> LOGGER.info(
                    "[FiskHeroes-Autotest] GRAV {} t={} manip={} amount={} aiming={} playerGravity={}{}", fileName, t,
                    data.getBoolean("fiskheroes:gravity_manip"), data.getFloat("fiskheroes:gravity_amount"),
                    data.getBoolean("fiskheroes:aiming"),
                    mc.player.getAttributeValue(net.minecraftforge.common.ForgeMod.ENTITY_GRAVITY.get()), out));
        }
    }
}

package com.fiskmods.heroes.client;

import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.network.HeroKeyBindPacket;
import com.fiskmods.heroes.common.network.ModNetwork;
import com.fiskmods.heroes.common.web.WebRopeEntity;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Scripted web-slinger scenarios for the autotest harness: {@code web_swing*} (shot, swing, release trick, dive),
 * {@code web_ceiling*} (attach, crawl, let go) and {@code web_zip*}.
 */
final class WebAutotestScript {
    private static final Logger LOGGER = LoggerFactory.getLogger("FiskHeroes-Autotest");
    private static ArmorStand camera;

    private WebAutotestScript() {}

    static void tick(Minecraft mc, int t, String fileName) {
        LocalPlayer p = mc.player;
        if (p == null) {
            return;
        }
        String prefix = fileName.substring(0, fileName.length() - 4);
        if (t % 4 == 0) {
            log(p, t, prefix);
        }
        if (fileName.startsWith("web_ceiling")) {
            ceiling(mc, p, t, prefix);
        } else if (fileName.startsWith("web_zip")) {
            zip(mc, p, t, prefix);
        } else {
            swing(mc, p, t, prefix);
        }
    }

    private static void swing(Minecraft mc, LocalPlayer p, int t, String prefix) {
        boolean firstPerson = prefix.endsWith("_fp");
        if (t <= 8) {
            p.setXRot(-40.0f);
            p.setYRot(0.0f);
        }
        if (t == 2) {
            server(mc, sp -> {
                fill(sp, -3, 3, 118, -4, 60, Blocks.STONE.defaultBlockState());
                sp.teleportTo(sp.serverLevel(), 0.5, 100.0, 0.5, 0.0f, -40.0f);
                HeroDataProvider.get(sp).ifPresent(d -> d.set("fiskheroes:web_swinging", true, true));
            });
        }
        if (t == 7) KeyMapping.click(mc.options.keyUse.getKey());
        if (t == 24) {
            p.setXRot(10.0f);
        }
        if (t == 30) KeyMapping.click(mc.options.keyAttack.getKey());
        shot(mc, p, t, 9, prefix + "_shoot.png", firstPerson, 4.5, 0.0, 1.0);
        shot(mc, p, t, 20, prefix + "_swing.png", firstPerson, 4.5, 0.0, 1.0);
        shot(mc, p, t, 36, prefix + "_release.png", firstPerson, 4.5, 0.0, 1.0);
        shot(mc, p, t, 56, prefix + "_dive.png", firstPerson, 4.5, 0.0, 1.0);
        if (t == 60) {
            server(mc, sp -> {
                fill(sp, -3, 3, 118, -4, 60, Blocks.AIR.defaultBlockState());
                HeroDataProvider.get(sp).ifPresent(d -> d.set("fiskheroes:web_swinging", false, true));
                sp.teleportTo(sp.serverLevel(), 0.5, -60.0, 0.5, 0.0f, 0.0f);
                sp.setGameMode(GameType.SURVIVAL); // the following scenarios expect it
            });
        }
    }

    private static void ceiling(Minecraft mc, LocalPlayer p, int t, String prefix) {
        boolean firstPerson = prefix.endsWith("_fp");
        if (t <= 20) {
            p.setXRot(-70.0f);
            p.setYRot(0.0f);
        } else if (t == 21) {
            p.setXRot(0.0f);
        }
        if (t == 2) {
            server(mc, sp -> {
                fill(sp, -4, 4, -58, -4, 24, Blocks.STONE.defaultBlockState());
                sp.teleportTo(sp.serverLevel(), 0.5, -60.0, 0.5, 0.0f, -70.0f);
            });
        }
        if (t == 6) {
            mc.options.keyShift.setDown(true);
            mc.options.keyJump.setDown(true);
        }
        if (t == 10) mc.options.keyJump.setDown(false);
        if (t == 20) mc.options.keyShift.setDown(false);
        shot(mc, p, t, 30, prefix + "_hang.png", firstPerson, 4.0, 0.6, 0.0);
        if (t == 32) mc.options.keyUp.setDown(true);
        shot(mc, p, t, 42, prefix + "_crawl.png", firstPerson, 4.0, 0.6, 0.0);
        if (t == 44) mc.options.keyUp.setDown(false);
        if (t == 50) mc.options.keyJump.setDown(true);
        if (t == 52) mc.options.keyJump.setDown(false);
        shot(mc, p, t, 62, prefix + "_dropped.png", firstPerson, 4.0, 0.6, 0.0);
        if (t == 66) {
            server(mc, sp -> {
                fill(sp, -4, 4, -58, -4, 24, Blocks.AIR.defaultBlockState());
                sp.setGameMode(GameType.SURVIVAL);
            });
        }
    }

    private static void zip(Minecraft mc, LocalPlayer p, int t, String prefix) {
        if (t <= 12) {
            p.setXRot(-20.0f);
            p.setYRot(0.0f);
        }
        if (t == 2) {
            server(mc, sp -> {
                for (int y = -60; y < -44; y++) {
                    fill(sp, -4, 4, y, 24, 25, Blocks.STONE.defaultBlockState());
                }
                sp.teleportTo(sp.serverLevel(), 0.5, -60.0, 0.5, 0.0f, -20.0f);
            });
        }
        if (t == 8) ModNetwork.sendToServer(new HeroKeyBindPacket(HeroKeyBindPacket.ActionType.ABILITY_SLOT, 2, true));
        if (t == 9) ModNetwork.sendToServer(new HeroKeyBindPacket(HeroKeyBindPacket.ActionType.ABILITY_SLOT, 2, false));
        shot(mc, p, t, 13, prefix + "_pull.png", false, 4.5, 0.0, 1.0);
        if (t == 30) {
            server(mc, sp -> {
                for (int y = -60; y < -44; y++) {
                    fill(sp, -4, 4, y, 24, 25, Blocks.AIR.defaultBlockState());
                }
                sp.teleportTo(sp.serverLevel(), 0.5, -60.0, 0.5, 0.0f, 0.0f);
                sp.setGameMode(GameType.SURVIVAL);
            });
        }
    }

    /** Takes a frame at tick {@code at}, from the side ({@code third person}) or through the player's own eyes. */
    private static void shot(Minecraft mc, LocalPlayer p, int t, int at, String name, boolean firstPerson,
                             double side, double up, double forward) {
        if (!firstPerson && (t == at - 1 || t == at)) {
            if (camera == null || camera.level() != mc.level) {
                camera = new ArmorStand(mc.level, 0, 0, 0);
                camera.setInvisible(true);
                camera.setNoGravity(true);
            }
            double x = p.getX() + side;
            double y = p.getY() + up - 0.4;
            double z = p.getZ() + forward;
            camera.moveTo(x, y, z, 90.0f, 0.0f);
            camera.setYHeadRot(90.0f);
            camera.xo = camera.xOld = x;
            camera.yo = camera.yOld = y;
            camera.zo = camera.zOld = z;
            camera.yRotO = 90.0f;
            camera.yHeadRotO = 90.0f;
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.setCameraEntity(camera);
            mc.gameRenderer.setRenderHand(false);
        }
        if (t == at) {
            Screenshot.grab(mc.gameDirectory, name, mc.getMainRenderTarget(),
                    msg -> LOGGER.info("[FiskHeroes-Autotest] Saved screenshot '{}'", name));
        }
        if (t == at + 1) {
            mc.setCameraEntity(p);
            mc.gameRenderer.setRenderHand(true);
            mc.options.setCameraType(firstPerson ? CameraType.FIRST_PERSON : CameraType.THIRD_PERSON_BACK);
        }
    }

    private static void server(Minecraft mc, java.util.function.Consumer<ServerPlayer> action) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> {
            ServerPlayer sp = server.getPlayerList().getPlayers().get(0);
            sp.setGameMode(GameType.CREATIVE);
            sp.getAbilities().flying = false;
            sp.onUpdateAbilities();
            action.accept(sp);
        });
    }

    private static void fill(ServerPlayer sp, int x0, int x1, int y, int z0, int z1, BlockState state) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                sp.serverLevel().setBlockAndUpdate(new net.minecraft.core.BlockPos(x, y, z), state);
            }
        }
    }

    private static void log(LocalPlayer p, int t, String prefix) {
        Vec3 m = p.getDeltaMovement();
        HeroDataProvider.get(p).ifPresent(d -> LOGGER.info(
                "[FiskHeroes-Autotest] WEB {} t={} pos=({},{},{}) motion=({},{},{}) ground={} rope={} swingT={} ceiling={} ropes={}",
                prefix, t, f(p.getX()), f(p.getY()), f(p.getZ()), f(m.x), f(m.y), f(m.z), p.onGround(),
                d.getInt("fiskheroes:web_rope_id"), d.getFloat("fiskheroes:web_swinging_timer"),
                d.getBoolean("fiskheroes:ceiling_crawl"),
                p.level().getEntitiesOfClass(WebRopeEntity.class, p.getBoundingBox().inflate(128.0)).size()));
        var state = com.fiskmods.heroes.client.animation.ClientAnimations.stateOf(p);
        if (state != null) {
            StringBuilder names = new StringBuilder();
            state.forEach(e -> names.append(e.anim).append(' '));
            LOGGER.info("[FiskHeroes-Autotest] WEB {} t={} animations: {}", prefix, t, names);
        }
    }

    private static String f(double v) {
        return String.format(java.util.Locale.ROOT, "%.2f", v);
    }
}

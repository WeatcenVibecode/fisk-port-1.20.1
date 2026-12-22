package com.fiskmods.heroes.client;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.flight.GlidePhysics;
import com.fiskmods.heroes.common.flight.Gliding;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.fiskmods.heroes.common.network.ControlledFlightPacket;
import com.fiskmods.heroes.common.network.ModNetwork;
import net.minecraft.client.player.LocalPlayer;

/** Input half of the original {@code ModifierGliding.onUpdate}: jump opens or folds the wings. */
public final class GlideClient {
    private static final int TOGGLE_WINDOW = 7;
    private static boolean prevJumping;
    private static int toggleTimer;

    private GlideClient() {}

    public static void tick(LocalPlayer player, IHeroData data) {
        ModifierEntry entry = Gliding.findEntry(player, data);
        boolean jump = player.input.jumping;
        if (entry != null) {
            GlidePhysics.Config cfg = GlidePhysics.Config.fromJson(entry.getConfig());
            boolean gliding = data.getBoolean(Gliding.GLIDING);
            if (toggleTimer > 0) {
                toggleTimer--;
            }
            if (Gliding.shouldDisable(player, cfg.powered())) {
                if (gliding) {
                    set(data, false);
                }
            } else if (jump && !prevJumping) {
                if (toggleTimer > 0 || !gliding && (player.getDeltaMovement().y < 0.0 || player.isInWater()) && cfg.jumpActivate()) {
                    set(data, !gliding);
                }
                if (toggleTimer == 0) {
                    toggleTimer = TOGGLE_WINDOW;
                }
            }
            if (cfg.powered() && data.getBoolean(Gliding.GLIDING)) {
                player.setSprinting(player.input.forwardImpulse > 0.0f);
            }
        }
        prevJumping = jump;
    }

    private static void set(IHeroData data, boolean gliding) {
        data.set(Gliding.GLIDING, gliding, false);
        ModNetwork.sendToServer(ControlledFlightPacket.setGliding(gliding));
    }
}

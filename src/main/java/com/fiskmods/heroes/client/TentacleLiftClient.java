package com.fiskmods.heroes.client;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroHelper;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.fiskmods.heroes.common.hero.modifier.combat.CombatHelper;
import com.fiskmods.heroes.common.hero.modifier.combat.TentaclesModifier;
import com.fiskmods.heroes.common.network.HeroKeyBindPacket;
import com.fiskmods.heroes.common.network.ModNetwork;
import com.google.gson.JsonObject;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Client half of the original {@code ModifierTentacles.onUpdate}: double-tap jump toggles {@code TENTACLE_LIFT}; while lifting
 * next to enough anchor points the player floats, climbs with jump / sneak and can move in the air.
 */
public final class TentacleLiftClient {
    private static int toggleTimer;
    private static boolean prevJump;

    private TentacleLiftClient() {}

    public static void tick(LocalPlayer player, Hero hero, IHeroData data) {
        ModifierEntry entry = null;
        if (data.getBoolean(TentaclesModifier.KEY_TENTACLES)) {
            for (ModifierEntry e : HeroHelper.getActiveModifiers(hero, HeroHelper.createProxy(player, data))) {
                if ("tentacles".equals(e.getBaseId().getPath())) {
                    entry = e;
                    break;
                }
            }
        }
        if (entry == null) {
            toggleTimer = 0;
            prevJump = false;
            return;
        }
        JsonObject cfg = entry.getConfig();
        JsonObject climb = CombatHelper.getObject(cfg, "climbing");
        if (climb == null) {
            return;
        }
        boolean lift = data.getBoolean(TentaclesModifier.KEY_LIFT);
        if (toggleTimer > 0) {
            toggleTimer--;
        }
        boolean jump = player.input.jumping;
        if (jump && !prevJump) {
            if (toggleTimer > 0) {
                lift = !lift;
                data.set(TentaclesModifier.KEY_LIFT, lift, false);
                ModNetwork.sendToServer(new HeroKeyBindPacket(HeroKeyBindPacket.ActionType.TENTACLE_LIFT, lift ? 1 : 0, true));
                if (lift && player.getAbilities().flying) {
                    player.getAbilities().flying = false;
                    player.onUpdateAbilities();
                }
            }
            if (toggleTimer == 0) {
                toggleTimer = 7;
            }
        }
        prevJump = jump;

        if (!lift || player.getAbilities().flying || !TentaclesModifier.isClimbing(player, cfg)) {
            return;
        }
        float speed = (float) CombatHelper.getDouble(climb, "speed", 0.1);
        if (player.isInWater()) {
            speed *= 0.7f;
        }
        // Shared part of the original: cancel gravity and damp the motion
        Vec3 m = player.getDeltaMovement();
        double y = m.y + (player.isInWater() ? 0.02 : 0.078);
        player.setDeltaMovement(m.x * 0.9, y * 0.9, m.z * 0.9);
        player.fallDistance = 0.0f;
        // Client input part
        m = player.getDeltaMovement();
        double vy = m.y;
        if (jump) {
            vy += speed;
        }
        if (player.input.shiftKeyDown) {
            vy -= speed;
        }
        player.setDeltaMovement(m.x, vy, m.z);
        if (player.isSprinting()) {
            speed *= 1.2f;
        }
        player.moveRelative(speed, new Vec3(player.xxa, 0.0, player.zza));
    }
}

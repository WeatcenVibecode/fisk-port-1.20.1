package com.fiskmods.heroes.client;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroHelper;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.fiskmods.heroes.common.hero.modifier.combat.TentaclesModifier;
import com.fiskmods.heroes.common.hero.modifier.combat.CombatHelper;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

/** Original {@code ModifierFlight} on the flyer's side, and no vanilla creative flight in suits that move by their own. */
public final class PlainFlightClient {
    private PlainFlightClient() {}

    public static void tick(LocalPlayer player, Hero hero, IHeroData data) {
        boolean ownMovement = false;
        ModifierEntry flight = null;
        for (ModifierEntry entry : HeroHelper.getActiveModifiers(hero, HeroHelper.createProxy(player, data))) {
            switch (entry.getBaseId().getPath()) {
                case "flight" -> {
                    flight = entry;
                    ownMovement = true;
                }
                case "controlled_flight", "propelled_flight" -> ownMovement = true;
                case "tentacles" -> ownMovement |= TentaclesModifier.isDeployed(data);
                default -> {
                }
            }
        }
        if (ownMovement && player.getAbilities().flying && !player.isSpectator()) {
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
        }
        if (flight == null || player.onGround() || player.getAbilities().flying || player.isPassenger()) {
            return;
        }

        Vec3 motion = player.getDeltaMovement();
        double y = motion.y;
        // Falling is all but stopped
        if (!player.isInWater() && y < 0.0) {
            y += 0.07;
        }
        float speed = (float) CombatHelper.getDouble(flight.getConfig(), "speed", 0.1) / 0.1f;
        boolean hovering = data.getBoolean("fiskheroes:hovering");
        if (hovering) {
            speed *= 0.2f;
        }
        if (data.getBoolean("fiskheroes:speeding")) {
            speed *= data.getInt("fiskheroes:speed") * 1.1f;
        }
        if (player.isSprinting()) {
            speed *= 1.2f;
        }
        float rise = 1.0f + (speed - 1.0f) / 3.0f;
        if (player.input.jumping) {
            y += (hovering ? 0.2f : 0.125f) * rise;
        }
        if (player.input.shiftKeyDown) {
            y -= (hovering ? 0.125f : 0.075f) * rise;
        }
        player.setDeltaMovement(motion.x, y, motion.z);
        player.moveRelative(0.075f * speed, new Vec3(player.xxa, 0.0, player.zza));
    }
}

package com.fiskmods.heroes.common.hero.modifier;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import com.fiskmods.heroes.common.flight.GlidePhysics;
import com.fiskmods.heroes.common.flight.Gliding;

public class GlidingModifier implements IHeroModifier {
    private static final ResourceLocation ID = new ResourceLocation("fiskheroes", "gliding");

    @Override
    public ResourceLocation getId() {
        return ID;
    }

    /** Server half: the movement itself runs on the gliding player's client ({@code Gliding.travel}). */
    @Override
    public void tick(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data) {
        if (!(entity instanceof net.minecraft.world.entity.player.Player player) || !data.getBoolean(Gliding.GLIDING)) {
            return;
        }
        GlidePhysics.Config cfg = GlidePhysics.Config.fromJson(entry.getConfig());
        if (Gliding.shouldDisable(player, cfg.powered())) {
            data.set(Gliding.GLIDING, false, true);
            return;
        }
        if (entity.getY() - entity.yo > -0.5 * cfg.gravity()) {
            entity.fallDistance = 0.0f;
        }
        if (player instanceof net.minecraft.server.level.ServerPlayer server) {
            // The client moves itself; keep the vanilla floating check from kicking it
            ((com.fiskmods.heroes.mixin.ServerGamePacketListenerAccess) server.connection).fiskheroes$setAboveGroundTickCount(0);
        }
    }

    @Override
    public void onKeyBind(ServerPlayer player, Hero hero, ModifierEntry entry, IHeroData data, String keyBindId, boolean pressed) {
        if (!pressed) return;
        if ("GLIDE".equals(keyBindId) || "WEB_WINGS".equals(keyBindId)) {
            if (!player.onGround() && !player.isInWater()) {
                data.set("fiskheroes:gliding", !data.getBoolean("fiskheroes:gliding"), true);
            }
        }
    }
}

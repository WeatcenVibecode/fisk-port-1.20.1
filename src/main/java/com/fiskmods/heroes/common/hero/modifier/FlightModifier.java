package com.fiskmods.heroes.common.hero.modifier;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

public class FlightModifier implements IHeroModifier {
    private final ResourceLocation id;

    public FlightModifier(ResourceLocation id) {
        this.id = id;
    }

    @Override
    public ResourceLocation getId() {
        return id;
    }

    @Override
    public void tick(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data) {
        if (!(entity instanceof Player player)) return;

        if ("flight".equals(id.getPath())) {
            // The flying itself is the original's physics on the flyer's client (PlainFlightClient); no abilities
            player.fallDistance = 0.0f;
            if (!player.onGround() && player instanceof ServerPlayer server) {
                ((com.fiskmods.heroes.mixin.ServerGamePacketListenerAccess) server.connection)
                        .fiskheroes$setAboveGroundTickCount(0);
            }
            return;
        }
        if ("hover".equals(id.getPath())) {
            return;
        }

        boolean isControlled = "controlled_flight".equals(id.getPath()) || "propelled_flight".equals(id.getPath());
        boolean flying = data.getBoolean("fiskheroes:flying");
        boolean canBoost = entry.getConfig().has("canBoost") && entry.getConfig().get("canBoost").getAsBoolean();
        boolean boosting = flying && canBoost && player.isSprinting();

        data.incrementData("fiskheroes:flight_boost_timer", 4, boosting);

        if (player.getAbilities().mayfly || player.isCreative() || player.isSpectator()) {
            // Keep creative/spectator abilities untouched, only apply directional boost if active
            if (boosting && player.getAbilities().flying) {
                applyDirectionalFlight(player, entry.getConfig(), true);
            }
            return;
        }

        if (flying) {
            if (!player.getAbilities().mayfly) {
                player.getAbilities().mayfly = true;
            }
            player.getAbilities().flying = true;
            if (isControlled && (player.zza != 0 || player.isSprinting())) {
                applyDirectionalFlight(player, entry.getConfig(), boosting);
            }
            player.fallDistance = 0.0f;
            player.onUpdateAbilities();
        } else {
            if (player.getAbilities().flying) {
                player.getAbilities().flying = false;
                player.onUpdateAbilities();
            }
        }

        if (player.onGround() && flying && !isControlled) {
            data.set("fiskheroes:flying", false, true);
        }
    }

    private static void applyDirectionalFlight(Player player, JsonObject config, boolean boosting) {
        double baseSpeed = config.has("speed") ? config.get("speed").getAsDouble() : 0.1;
        double boostSpeed = config.has("boostSpeed") ? config.get("boostSpeed").getAsDouble() : baseSpeed * 2.2;
        double speed = (boosting ? boostSpeed : baseSpeed) * 4.5;

        if (player.zza > 0) {
            Vec3 look = player.getLookAngle().normalize().scale(speed);
            player.setDeltaMovement(player.getDeltaMovement().scale(0.65).add(look.scale(0.35)));
            player.hurtMarked = true;
        }
    }

    @Override
    public void onKeyBind(ServerPlayer player, Hero hero, ModifierEntry entry, IHeroData data, String keyBindId, boolean pressed) {
        if (!pressed) return;
        String boundKey = entry.getConfig().has("key") ? entry.getConfig().get("key").getAsString() : "FLIGHT";
        // Original KeyPressToggleHover: only in the air, and not while flying the creative way
        if ("HOVER".equals(keyBindId) && !player.onGround() && !player.getAbilities().flying) {
            data.set("fiskheroes:hovering", !data.getBoolean("fiskheroes:hovering"), true);
            return;
        }
        if ("flight".equals(id.getPath()) || "hover".equals(id.getPath())) {
            return;
        }
        if (keyBindId.equals(boundKey) || "FLIGHT".equals(keyBindId) || "HOVER".equals(keyBindId)) {
            boolean next = !data.getBoolean("fiskheroes:flying");
            data.set("fiskheroes:flying", next, true);
            if (!next && !player.isCreative() && !player.isSpectator()) {
                player.getAbilities().flying = false;
                player.getAbilities().mayfly = false;
                player.onUpdateAbilities();
            }
        }
    }
}

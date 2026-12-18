package com.fiskmods.heroes.common.hero.modifier;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

public class GlidingModifier implements IHeroModifier {
    private static final ResourceLocation ID = new ResourceLocation("fiskheroes", "gliding");

    @Override
    public ResourceLocation getId() {
        return ID;
    }

    @Override
    public void tick(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data) {
        if (entity.onGround() || entity.isInWater()) {
            if (data.getBoolean("fiskheroes:gliding")) {
                data.set("fiskheroes:gliding", false, true);
            }
            return;
        }
        if (data.getBoolean("fiskheroes:gliding")) {
            Vec3 vel = entity.getDeltaMovement();
            double speedMult = 1.0;
            if (entry.getConfig().has("gliding") && entry.getConfig().get("gliding").isJsonObject()) {
                var g = entry.getConfig().getAsJsonObject("gliding");
                if (g.has("speed")) speedMult = g.get("speed").getAsDouble();
            }
            if (vel.y < -0.12) {
                Vec3 look = entity.getLookAngle();
                double horizSpeed = 0.04 * speedMult;
                entity.setDeltaMovement(vel.x * 0.96 + look.x * horizSpeed, Math.max(vel.y * 0.65, -0.12), vel.z * 0.96 + look.z * horizSpeed);
                entity.fallDistance = 0.0f;
                entity.hurtMarked = true;
            }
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

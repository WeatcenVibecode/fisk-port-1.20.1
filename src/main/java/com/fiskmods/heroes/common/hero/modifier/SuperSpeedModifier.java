package com.fiskmods.heroes.common.hero.modifier;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

public class SuperSpeedModifier implements IHeroModifier {
    private static final ResourceLocation ID = new ResourceLocation("fiskheroes", "super_speed");

    @Override
    public ResourceLocation getId() {
        return ID;
    }

    @Override
    public void tick(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data) {
        boolean speeding = data.getBoolean("fiskheroes:speeding");
        int maxLevels = com.fiskmods.heroes.common.speed.SpeedBars.max(entity);
        int speedLevel = data.getInt("fiskheroes:speed");
        if (speedLevel <= 0 && speeding) {
            speedLevel = maxLevels; // original: an unset speed setting starts at the maximum
            data.set("fiskheroes:speed", speedLevel, true);
        } else if (speedLevel > maxLevels) {
            data.set("fiskheroes:speed", maxLevels, true);
        }

        data.set("fiskheroes:speed_sprinting", speeding && entity.isSprinting(), false);

        // Simple water-running when speeding at high speed
        if (speeding && speedLevel >= 2 && entity.isSprinting() && entity.isInWater() && entity.getDeltaMovement().y <= 0.05) {
            Vec3 vel = entity.getDeltaMovement();
            entity.setDeltaMovement(vel.x, 0.08, vel.z);
            entity.hurtMarked = true;
        }
    }

    @Override
    public void onKeyBind(ServerPlayer player, Hero hero, ModifierEntry entry, IHeroData data, String keyBindId, boolean pressed) {
        if (!"SUPER_SPEED".equals(keyBindId)) return;
        // Switching on is immediate; switching off waits for the release, so that the key can be held and the
        // wheel turned (original KeyReleaseToggleSpeed with ModifierSuperSpeed.speedChanged)
        if (pressed) {
            boolean speeding = data.getBoolean("fiskheroes:speeding");
            data.set("fiskheroes:speed_toggle_off", speeding, false);
            if (!speeding) {
                data.set("fiskheroes:speeding", true, true);
            }
        } else if (data.getBoolean("fiskheroes:speed_toggle_off")) {
            data.set("fiskheroes:speed_toggle_off", false, false);
            data.set("fiskheroes:speeding", false, true);
        }
    }
}

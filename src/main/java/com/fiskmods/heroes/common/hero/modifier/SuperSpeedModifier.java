package com.fiskmods.heroes.common.hero.modifier;

import com.fiskmods.heroes.common.hero.HeroHelper;
import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.AttributeEntry;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroAttribute;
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
        int maxLevels = 5;
        for (AttributeEntry attr : hero.resolveAttributes(HeroHelper.createProxy(entity, data))) {
            if (attr.attribute() == HeroAttribute.BASE_SPEED_LEVELS) {
                maxLevels = Math.max(1, (int) Math.floor(attr.amount() + 1.0e-6));
            }
        }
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
        if (!pressed) return;
        if ("SUPER_SPEED".equals(keyBindId)) {
            boolean next = !data.getBoolean("fiskheroes:speeding");
            data.set("fiskheroes:speeding", next, true);
        }
    }
}

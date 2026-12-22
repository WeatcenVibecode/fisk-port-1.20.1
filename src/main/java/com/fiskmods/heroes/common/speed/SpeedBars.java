package com.fiskmods.heroes.common.speed;

import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.hero.AttributeEntry;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroAttribute;
import com.fiskmods.heroes.common.hero.HeroHelper;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;

import java.util.ArrayList;
import java.util.List;

/** Original {@code SpeedsterHelper.getSpeedSettingList}: the speeds that can be chosen, lowest first. */
public final class SpeedBars {
    public enum Bar {
        SUIT(-1), NATURAL(8434176), TACHYON(11678515), VELOCITY9(3355520);

        /** Original colour; -1 takes the colour of the suit's own trail. */
        public final int color;

        Bar(int color) {
            this.color = color;
        }
    }

    private SpeedBars() {}

    public static boolean isSpeedster(Hero hero) {
        return HeroHelper.getActiveModifiers(hero, null).stream()
                .anyMatch(entry -> "super_speed".equals(entry.getBaseId().getPath()));
    }

    public static List<Bar> list(LivingEntity entity) {
        Hero hero = HeroHelper.getHero(entity);
        List<Bar> bars = new ArrayList<>();
        if (isSpeedster(hero)) {
            int levels = 5;
            var heroData = HeroDataProvider.get(entity).orElse(null);
            if (heroData != null) {
                for (AttributeEntry attribute : hero.resolveAttributes(HeroHelper.createProxy(entity, heroData))) {
                    if (attribute.attribute() == HeroAttribute.BASE_SPEED_LEVELS) {
                        levels = Math.max(1, (int) Math.floor(attribute.amount() + 1.0e-6));
                    }
                }
            }
            for (int i = 0; i < levels; i++) {
                bars.add(Bar.SUIT);
            }
        }
        // The speeds run for on the treadmill, on top of the suit's own
        if (isSpeedster(hero) && (entity.hasEffect(Velocity9.EFFECT.get()) || HeroHelper.getActiveModifiers(hero, null).stream()
                .anyMatch(entry -> entry.getConfig().has("canUseTreadmill")
                        && entry.getConfig().get("canUseTreadmill").getAsBoolean()))) {
            for (int i = 0; i < SpeedExperience.level(entity); i++) {
                bars.add(Bar.NATURAL);
            }
        }
        MobEffectInstance running = entity.getEffect(Velocity9.EFFECT.get());
        if (running != null) {
            for (int i = 0; i < (running.getAmplifier() + 1) * 3; i++) {
                bars.add(Bar.VELOCITY9);
            }
        }
        // Sickness takes speeds away from the bottom of the list
        MobEffectInstance sick = entity.getEffect(Velocity9.SICKNESS.get());
        if (sick != null) {
            for (int i = 0; i <= sick.getAmplifier() && !bars.isEmpty(); i++) {
                bars.remove(0);
            }
        }
        // Tachyons come on top, and sickness does not take them
        var data = HeroDataProvider.get(entity).orElse(null);
        if (isSpeedster(hero) && data != null) {
            if (data.getBoolean(Tachyon.KEY_DEVICE)) {
                for (int i = 0; i < (int) Math.floor(4.0f * data.getFloat(Tachyon.KEY_CHARGE) + 1.0e-4f); i++) {
                    bars.add(Bar.TACHYON);
                }
            }
            float suit = Tachyon.suitCharge(entity, hero);
            if (suit > 0.0f) {
                for (int i = 0; i < (int) Math.floor(Math.min(suit * 2.0f, 1.0f) * 3.0f + 1.0f); i++) {
                    bars.add(Bar.TACHYON);
                }
            }
        }
        return bars;
    }

    public static int max(LivingEntity entity) {
        return list(entity).size();
    }
}

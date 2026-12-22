package com.fiskmods.heroes.common.speed;

import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.data.IHeroData;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/** Original {@code DataManager.addSpeedExperience}: up to thirty speeds earned on the treadmill. */
public final class SpeedExperience {
    public static final String KEY_LEVEL = "fiskheroes:speed_experience_level";
    public static final String KEY_BAR = "fiskheroes:speed_experience_bar";
    public static final int MAX = 30;

    private SpeedExperience() {}

    public static int level(LivingEntity entity) {
        return HeroDataProvider.get(entity).map(data -> data.getInt(KEY_LEVEL)).orElse(0);
    }

    private static int cap(int level) {
        return 20 + (int) (6.0f * Mth.sqrt(level));
    }

    public static void add(Player player, int amount) {
        IHeroData data = HeroDataProvider.get(player).orElse(null);
        if (data == null) {
            return;
        }
        int level = data.getInt(KEY_LEVEL);
        if (level >= MAX) {
            return;
        }
        float bar = data.getFloat(KEY_BAR) + (float) amount / cap(level);
        while (bar >= 1.0f && level < MAX) {
            bar = (bar - 1.0f) * cap(level);
            level++;
            bar /= cap(level);
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_LEVELUP,
                    SoundSource.PLAYERS, level / (float) MAX * 0.75f, 1.0f);
        }
        data.set(KEY_LEVEL, level, true);
        data.set(KEY_BAR, level >= MAX ? 0.0f : bar, true);
    }
}

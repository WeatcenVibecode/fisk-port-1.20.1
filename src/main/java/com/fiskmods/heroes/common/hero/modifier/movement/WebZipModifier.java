package com.fiskmods.heroes.common.hero.modifier.movement;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.fiskmods.heroes.common.hero.modifier.IHeroModifier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * Web-zip modifier ({@code fiskheroes:web_zip}), original {@code KeyPressWebZip}: shoots a short rope that pulls the
 * wearer to what it hits ({@link com.fiskmods.heroes.common.web.WebRopeEntity}).
 */
public class WebZipModifier implements IHeroModifier {
    public static final ResourceLocation ID = MovementHelper.id("web_zip");
    public static final String DATA_COOLDOWN = "fiskheroes:web_zip_cooldown";

    private static final double DEFAULT_RANGE = 48.0;
    private static final int DEFAULT_COOLDOWN = 20;

    @Override
    public ResourceLocation getId() {
        return ID;
    }

    @Override
    public void tick(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data) {
        if (data == null) return;
        int cooldown = data.getInt(DATA_COOLDOWN);
        if (cooldown > 0) {
            data.set(DATA_COOLDOWN, cooldown - 1, false);
        }
    }

    @Override
    public void onKeyBind(ServerPlayer player, Hero hero, ModifierEntry entry, IHeroData data, String keyBindId, boolean pressed) {
        if (!pressed || data == null || player == null) return;
        if (!MovementHelper.matchesKey(entry, keyBindId, "WEB_ZIP")) return;
        if (data.getInt(DATA_COOLDOWN) > 0 || !player.getMainHandItem().isEmpty()) return; // original: needs an empty hand

        double range = entry != null ? MovementHelper.getDouble(entry.getConfig(), "range", DEFAULT_RANGE) : DEFAULT_RANGE;
        int cooldown = entry != null ? Math.max(0, MovementHelper.getInt(entry.getConfig(), "cooldownTime", DEFAULT_COOLDOWN))
                : DEFAULT_COOLDOWN;
        data.set(DATA_COOLDOWN, cooldown, false);
        com.fiskmods.heroes.common.web.WebSwing.zip(player, hero, entry, data, (float) range);
    }
}

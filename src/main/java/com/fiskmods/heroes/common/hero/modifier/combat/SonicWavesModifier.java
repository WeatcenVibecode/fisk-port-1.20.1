package com.fiskmods.heroes.common.hero.modifier.combat;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.DamageProfile;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.google.gson.JsonObject;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

import java.util.List;

/**
 * {@code fiskheroes:sonic_waves} — Emits a {@code SonicWaveEntity} ring every tick
 * that damages, pushes and shatters glass blocks when {@code canBreakGlass} is enabled.
 */
public class SonicWavesModifier extends AbstractBeamModifier {
    public static final String KEY_ACTIVE = "fiskheroes:sonic_waves";
    public static final String KEY_TIMER = "fiskheroes:sonic_waves_timer";

    public SonicWavesModifier() {
        super("sonic_waves");
    }

    @Override
    public void tick(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data) {
        boolean active = data.getBoolean(KEY_ACTIVE);
        data.incrementData(KEY_TIMER, 4, 4, active);
        if (!active) return;
        if (!(entity instanceof net.minecraft.world.entity.player.Player player && player.getAbilities().flying)) {
            entity.fallDistance = Math.max(entity.fallDistance - 0.4f * Math.max(entity.getXRot() - 45.0f, 0.0f) / 45.0f, 0.0f);
        }

        JsonObject cfg = entry.getConfig();
        DamageProfile profile = CombatHelper.getDamageProfile(cfg, id.getPath());
        float knockback = CombatHelper.getFloat(cfg, "knockback", 0.025f);
        boolean canBreakGlass = CombatHelper.getBoolean(cfg, "canBreakGlass", true);

        if (!entity.level().isClientSide()) {
            com.fiskmods.heroes.common.projectile.SonicWaveEntity.emit(entity, profile, knockback, canBreakGlass);
            // The original cry is silent; the pack's scream was asked for
            if (entity.tickCount % 20 == 0) {
                scream(entity);
            }
        }
    }

    private static void scream(LivingEntity entity) {
        com.fiskmods.heroes.common.sound.FiskSoundEvents.play(entity, List.of("fiskheroes:batfish.scream"));
    }

    @Override
    public void onKeyBind(ServerPlayer player, Hero hero, ModifierEntry entry, IHeroData data, String keyBindId, boolean pressed) {
        if (!matchesKeyBind(entry, keyBindId, "SONIC_WAVES")) return;
        if (pressed && player != null && !data.getBoolean(KEY_ACTIVE) && player.tickCount % 20 != 0) {
            scream(player);
        }
        data.set(KEY_ACTIVE, pressed, true);
    }

    @Override
    protected float defaultDamage() {
        return 7.0f;
    }
}

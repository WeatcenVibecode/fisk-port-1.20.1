package com.fiskmods.heroes.common.hero.modifier.combat;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.google.gson.JsonObject;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * {@code fiskheroes:ground_smash} — Cooldown-gated radial ground impact slamming nearby entities
 * and optionally disrupting fragile blocks when {@code canDoGriefing} is enabled.
 */
public class GroundSmashModifier extends AbstractAoEModifier {

    public GroundSmashModifier() {
        super("ground_smash");
    }

    @Override
    public void tick(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data) {
        tickCooldown(data);
    }

    public boolean triggerSmash(LivingEntity entity, ModifierEntry entry, IHeroData data) {
        if (entity == null || getCooldown(data) > 0) return false;

        JsonObject cfg = entry.getConfig();
        int cooldown = Math.max(1, CombatHelper.getInt(cfg, "cooldownTime", 40));
        float radius = CombatHelper.getFloat(cfg, "radius", 3.0f);
        boolean canGrief = CombatHelper.getBoolean(cfg, "canDoGriefing", true);

        applyRadialAoE(entity, entity.position(), cfg, 15.0f, 3.0f, 3.0f, false);

        if (entity.level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ParticleTypes.EXPLOSION, entity.getX(), entity.getY() + 0.2, entity.getZ(),
                    Math.max(4, (int) (radius * 2)), radius * 0.4, 0.2, radius * 0.4, 0.02);
            if (canGrief && CombatHelper.canGrief(entity)) {
                disruptSurfaceBlocks(serverLevel, entity, entity.blockPosition(), (int) Math.ceil(radius));
            }
        }

        CombatHelper.playConfiguredSound(entity, cfg, "SMASH", 1.0f, 0.9f);
        setCooldown(data, cooldown);
        return true;
    }

    private static void disruptSurfaceBlocks(Level level, LivingEntity source, BlockPos center, int r) {
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                if (dx * dx + dz * dz > r * r) continue;
                BlockPos pos = center.offset(dx, 0, dz);
                BlockState state = level.getBlockState(pos);
                if (CombatHelper.isGlassBlock(state) || state.is(Blocks.SNOW)) {
                    level.destroyBlock(pos, false, source);
                }
            }
        }
    }

    @Override
    public void onKeyBind(ServerPlayer player, Hero hero, ModifierEntry entry, IHeroData data, String keyBindId, boolean pressed) {
        if (pressed && matchesKeyBind(entry, keyBindId, "GROUND_SMASH")) {
            triggerSmash(player, entry, data);
        }
    }
}

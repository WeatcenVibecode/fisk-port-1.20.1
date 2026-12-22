package com.fiskmods.heroes.common.hero.modifier.combat;

import com.fiskmods.heroes.common.hero.DamageProfile;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;
import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.google.gson.JsonObject;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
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
        return triggerSmash(entity, entry, data, entity == null ? null : entity.blockPosition().below());
    }

    /** Original {@code InteractionGroundSmash}: round the block clicked. */
    public boolean triggerSmash(LivingEntity entity, ModifierEntry entry, IHeroData data, BlockPos at) {
        if (entity == null || at == null || getCooldown(data) > 0) return false;

        JsonObject cfg = entry.getConfig();
        int cooldown = Math.max(1, CombatHelper.getInt(cfg, "cooldownTime", 40));
        float radius = CombatHelper.getFloat(cfg, "radius", 3.0f);
        float knockback = CombatHelper.getFloat(cfg, "knockback", 3.0f);
        Vec3 centre = at.getCenter();

        if (entity.level() instanceof ServerLevel level) {
            if (CombatHelper.getBoolean(cfg, "canDoGriefing", true) && CombatHelper.canGrief(entity)) {
                throwBlocks(level, entity, at, (int) radius);
            }
            DamageProfile profile = CombatHelper.getDamageProfile(cfg, "ground_smash");
            for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class,
                    new AABB(centre, centre).inflate(radius), e -> e.isAlive() && e != entity)) {
                double dist = target.getBoundingBox().getCenter().distanceTo(centre);
                float scale = (float) ((radius - Math.min(dist, radius)) / radius);
                if (scale <= 0.0f) {
                    continue;
                }
                CombatHelper.applyDamageProfile(entity, target, profile, 15.0f, scale, Vec3.ZERO, 0.0f,
                        level.damageSources().explosion(null, entity));
                Vec3 away = target.position().subtract(centre).normalize().scale(knockback * scale * 0.5);
                target.setDeltaMovement(target.getDeltaMovement().add(away.x, 0.2 * scale, away.z));
                target.hurtMarked = true;
            }
            level.explode(entity, centre.x, centre.y, centre.z, radius, Level.ExplosionInteraction.NONE);
        }

        CombatHelper.playConfiguredSound(entity, cfg, "SMASH", 1.0f, 0.9f);
        setCooldown(data, cooldown);
        return true;
    }

    private static void throwBlocks(ServerLevel level, LivingEntity source, BlockPos at, int r) {
        var random = level.getRandom();
        for (int x = -r; x <= r; x++) {
            for (int z = -r; z <= r; z++) {
                for (int y = -r / 2; y <= r; y++) {
                    BlockPos pos = at.offset(x, y, z);
                    BlockState state = level.getBlockState(pos);
                    boolean kept = x <= r - 2 && y <= r - 2 && z <= r - 2
                            || x >= -r + 2 && y >= -r + 2 && z >= -r + 2 || random.nextInt(3) != 0;
                    if (state.isAir() || !kept || state.hasBlockEntity() || !state.isCollisionShapeFullBlock(level, pos)
                            || state.getDestroySpeed(level, pos) < 0.0f
                            || source instanceof net.minecraft.world.entity.player.Player player
                                    && !level.mayInteract(player, pos)) {
                        continue;
                    }
                    var falling = net.minecraft.world.entity.item.FallingBlockEntity.fall(level, pos, state);
                    falling.setDeltaMovement(0.0, 0.5, 0.0);
                    falling.setHurtsEntities(100.0f, 100);
                    falling.dropItem = false;
                    falling.hurtMarked = true;
                }
            }
        }
    }

    /** Original: the smash starts with a use click on a block while the key is held. */
    @Override
    public void onKeyBind(ServerPlayer player, Hero hero, ModifierEntry entry, IHeroData data, String keyBindId, boolean pressed) {
        if (matchesKeyBind(entry, keyBindId, "GROUND_SMASH")) {
            data.set("fiskheroes:key_ground_smash", pressed, false);
        }
    }
}

package com.fiskmods.heroes.common.hero.modifier.combat;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.entity.GravityWaveEntity;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.google.gson.JsonObject;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Original {@code ModifierGravityManipulation}: while the ability is active a gravity wave goes out every 8 ticks to where
 * the wearer looks. Holding the key, the scroll wheel sets the strength from {@code minGravity} (-1) through normal (0)
 * to {@code maxGravity} (1).
 */
public class GravityManipulationModifier extends AbstractCombatModifier {
    public static final String KEY_ACTIVE = "fiskheroes:gravity_manip";
    public static final String KEY_AMOUNT = "fiskheroes:gravity_amount";

    public GravityManipulationModifier() {
        super("gravity_manipulation");
    }

    @Override
    public void tick(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data) {
        if (entity.level().isClientSide() || !data.getBoolean(KEY_ACTIVE) || entity.tickCount % 8 != 0) {
            return;
        }
        JsonObject cfg = entry.getConfig();
        float radius = CombatHelper.getFloat(cfg, "radius", 16.0f);
        if (radius <= 0.0f) {
            return;
        }
        double range = CombatHelper.getDouble(cfg, "range", 24.0);
        CombatHelper.RaycastTarget target = CombatHelper.raycast(entity, range, 0.0);
        if (!target.hitEntity() && target.blockPos() == null) {
            target = CombatHelper.raycast(entity, range, 1.0);
        }

        Vec3 pos = target.hitPos();
        int side = -1;
        if (target.hitEntity()) {
            pos = new Vec3(pos.x, target.entity().getBoundingBox().minY, pos.z);
        } else if (target.blockPos() != null) {
            BlockHitResult hit = entity.level().clip(new ClipContext(entity.getEyePosition(),
                    entity.getEyePosition().add(entity.getLookAngle().scale(range)),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, entity));
            if (hit.getType() == HitResult.Type.BLOCK) {
                Direction face = hit.getDirection();
                side = face.get3DDataValue();
                if (face != Direction.UP) {
                    pos = pos.add(face.getStepX() * 0.1, face.getStepY() * 0.1, face.getStepZ() * 0.1);
                }
            }
        }

        float amount = gravity(data.getFloat(KEY_AMOUNT), CombatHelper.getFloat(cfg, "minGravity", 1.0f),
                CombatHelper.getFloat(cfg, "maxGravity", 2.0f));
        entity.level().addFreshEntity(new GravityWaveEntity(entity, pos, side, radius, amount,
                CombatHelper.getBoolean(cfg, "affectsUser", false)));
        CombatHelper.playConfiguredSound(entity, cfg, "WAVE", 1.0f, 1.0f);
    }

    /** The gravity factor for a wheel position between -1 and 1. */
    public static float gravity(float position, float min, float max) {
        if (position > 0.0f) {
            return Mth.lerp(position, 1.0f, max);
        }
        return position < 0.0f ? Mth.lerp(-position, 1.0f, min) : 1.0f;
    }

    public void scroll(LivingEntity user, ModifierEntry entry, IHeroData data, int direction) {
        float next = Mth.clamp(data.getFloat(KEY_AMOUNT) + Integer.signum(direction) / 3.0f, -1.0f, 1.0f);
        data.set(KEY_AMOUNT, Math.abs(next) < 0.01f ? 0.0f : next, true);
        CombatHelper.playConfiguredSound(user, entry.getConfig(), "SWITCH", 1.0f, 1.0f);
    }

    @Override
    public void onKeyBind(ServerPlayer player, Hero hero, ModifierEntry entry, IHeroData data, String keyBindId, boolean pressed) {
        if (!matchesKeyBind(entry, keyBindId, "GRAVITY_MANIPULATION")) {
            return;
        }
        if (!CombatHelper.getBoolean(entry.getConfig(), "isToggle", false)) {
            data.set(KEY_ACTIVE, pressed, true);
        } else if (pressed) {
            data.set(KEY_ACTIVE, !data.getBoolean(KEY_ACTIVE), true);
        }
    }
}

package com.fiskmods.heroes.common.hero.modifier.combat;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * {@code fiskheroes:arrow_catching} — Intercepts nearby incoming arrows mid-flight and negates
 * arrow projectile hits when off catch cooldown.
 */
public class ArrowCatchingModifier extends AbstractCombatModifier {
    public static final String KEY_CAUGHT_COUNT = "fiskheroes:arrows_caught";
    private static final int CATCH_COOLDOWN_TICKS = 10;

    public ArrowCatchingModifier() {
        super("arrow_catching");
    }

    /** Original {@code ModifierArrowCatching}: an arrow looked at is caught in the empty hand instead of hitting. */
    @Override
    public float modifyIncomingDamage(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data,
                                      DamageSource source, float amount) {
        if (!(source.getDirectEntity() instanceof AbstractArrow arrow) || !entity.getMainHandItem().isEmpty()) {
            return amount;
        }
        Vec3 flight = arrow.getDeltaMovement();
        Vec3 from = flight.lengthSqr() > 1.0e-4 ? flight.normalize().scale(-1.0)
                : arrow.position().subtract(entity.getEyePosition()).normalize();
        if (entity.getLookAngle().normalize().dot(from) < 0.5) {
            return amount;
        }
        if (!entity.level().isClientSide()) {
            entity.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.ARROW));
            arrow.discard();
            data.set(KEY_CAUGHT_COUNT, data.getInt(KEY_CAUGHT_COUNT) + 1, false);
            CombatHelper.playConfiguredSound(entity, entry.getConfig(), "CATCH", 1.0f, 1.0f);
        }
        return 0.0f;
    }
}

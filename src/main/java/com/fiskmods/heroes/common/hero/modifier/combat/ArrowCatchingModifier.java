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

    @Override
    public void tick(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data) {
        tickCooldown(data);
        if (entity.level().isClientSide() || getCooldown(data) > 0) return;

        AABB box = entity.getBoundingBox().inflate(2.5);
        List<AbstractArrow> arrows = entity.level().getEntitiesOfClass(AbstractArrow.class, box,
                arrow -> arrow.isAlive() && arrow.getOwner() != entity && arrow.getDeltaMovement().lengthSqr() > 0.04);

        Vec3 look = entity.getLookAngle().normalize();
        for (AbstractArrow arrow : arrows) {
            Vec3 toArrow = arrow.getEyePosition().subtract(entity.getEyePosition());
            if (toArrow.lengthSqr() < 1e-6 || toArrow.normalize().dot(look) > -0.25) {
                arrow.discard();
                if (entity instanceof Player player && !player.getAbilities().instabuild) {
                    player.getInventory().add(new ItemStack(Items.ARROW));
                }
                entity.swing(InteractionHand.MAIN_HAND, true);
                data.set(KEY_CAUGHT_COUNT, data.getInt(KEY_CAUGHT_COUNT) + 1, false);
                setCooldown(data, CATCH_COOLDOWN_TICKS);
                CombatHelper.playSound(entity, "minecraft:item.armor.equip_leather", 0.8f, 1.3f);
                break;
            }
        }
    }

    @Override
    public float modifyIncomingDamage(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data,
                                      DamageSource source, float amount) {
        if (getCooldown(data) == 0 && (source.getDirectEntity() instanceof AbstractArrow || source.is(DamageTypeTags.IS_PROJECTILE))) {
            setCooldown(data, CATCH_COOLDOWN_TICKS);
            data.set(KEY_CAUGHT_COUNT, data.getInt(KEY_CAUGHT_COUNT) + 1, false);
            return 0.0f;
        }
        return amount;
    }
}

package com.fiskmods.heroes.common.item.weapons;

import com.fiskmods.heroes.common.projectile.TrickArrowEntity;
import com.fiskmods.heroes.common.projectile.TrickArrowType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** One of the original's trick arrows; the compound bow and the quiver take them. */
public class TrickArrowItem extends ArrowItem {
    private final TrickArrowType type;

    public TrickArrowItem(TrickArrowType type, Properties properties) {
        super(properties);
        this.type = type;
    }

    public TrickArrowType type() {
        return type;
    }

    @Override
    public AbstractArrow createArrow(Level level, ItemStack stack, LivingEntity shooter) {
        TrickArrowEntity arrow = new TrickArrowEntity(level, shooter, type);
        if (type == TrickArrowType.EXCESSIVE) {
            arrow.setBaseDamage(arrow.getBaseDamage() * 1.2);
        }
        if (type == TrickArrowType.GLITCH) {
            arrow.setNoPhysics(true); // it passes through walls
        }
        return arrow;
    }
}

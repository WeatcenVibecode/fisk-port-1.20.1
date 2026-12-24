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

    /** What the arrow carries: the potion of a vial arrow, the rocket of a firework arrow. */
    public static ItemStack cargo(ItemStack arrow) {
        return arrow.hasTag() && arrow.getTag().contains("Cargo")
                ? ItemStack.of(arrow.getTag().getCompound("Cargo")) : ItemStack.EMPTY;
    }

    public static void setCargo(ItemStack arrow, ItemStack cargo) {
        ItemStack one = cargo.copyWithCount(1);
        arrow.getOrCreateTag().put("Cargo", one.save(new net.minecraft.nbt.CompoundTag()));
    }

    @Override
    public void appendHoverText(ItemStack stack, @javax.annotation.Nullable Level level,
                                java.util.List<net.minecraft.network.chat.Component> tooltip,
                                net.minecraft.world.item.TooltipFlag flag) {
        ItemStack cargo = cargo(stack);
        if (cargo.getItem() instanceof net.minecraft.world.item.PotionItem) {
            net.minecraft.world.item.alchemy.PotionUtils.addPotionTooltip(cargo, tooltip, 1.0f);
        } else if (!cargo.isEmpty()) {
            cargo.getItem().appendHoverText(cargo, level, tooltip, flag);
        }
    }

    @Override
    public AbstractArrow createArrow(Level level, ItemStack stack, LivingEntity shooter) {
        TrickArrowEntity arrow = new TrickArrowEntity(level, shooter, type);
        arrow.setCargo(cargo(stack));
        if (type == TrickArrowType.EXCESSIVE) {
            arrow.setBaseDamage(arrow.getBaseDamage() * 1.2);
        }
        if (type == TrickArrowType.GLITCH) {
            arrow.setNoPhysics(true); // it passes through walls
        }
        return arrow;
    }
}

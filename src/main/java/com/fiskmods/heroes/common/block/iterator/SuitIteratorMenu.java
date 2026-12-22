package com.fiskmods.heroes.common.block.iterator;

import com.fiskmods.heroes.common.block.BlocksItemsModule;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroRegistry;
import com.fiskmods.heroes.common.item.SuperheroArmorItem;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;

/** Original {@code ContainerSuitIterator}: four armour places, or those of the display stand above the block. */
public class SuitIteratorMenu extends AbstractContainerMenu {
    private static final EquipmentSlot[] PIECES =
            {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    private final Container input;
    private final boolean own;
    @Nullable private final Level level;
    @Nullable private final BlockPos pos;

    public SuitIteratorMenu(int id, Inventory inventory) {
        this(id, inventory, null, null, null);
    }

    public SuitIteratorMenu(int id, Inventory inventory, @Nullable Container stand, @Nullable Level level,
                            @Nullable BlockPos pos) {
        super(BlocksItemsModule.SUIT_ITERATOR_MENU.get(), id);
        this.own = stand == null;
        this.input = stand != null ? stand : new SimpleContainer(4);
        this.level = level;
        this.pos = pos;
        for (int i = 0; i < 4; i++) {
            EquipmentSlot piece = PIECES[i];
            addSlot(new Slot(input, i, 15, 18 + i * 18) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return stack.getItem() instanceof ArmorItem armor && armor.getEquipmentSlot() == piece;
                }

                @Override
                public int getMaxStackSize() {
                    return 1;
                }
            });
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inventory, col + row * 9 + 9, 8 + col * 18, 106 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(inventory, col, 8 + col * 18, 164));
        }
    }

    /** The suit in the armour places, as it looks now. */
    @Nullable
    public Hero look() {
        for (int i = 0; i < 4; i++) {
            Hero hero = SuperheroArmorItem.getHero(slots.get(i).getItem());
            if (hero != null) {
                return hero;
            }
        }
        return null;
    }

    /** A button is the index of a look in {@link HeroRegistry#looks}. Rewards are for creative mode. */
    @Override
    public boolean clickMenuButton(Player player, int button) {
        Hero current = look();
        if (current == null) {
            return false;
        }
        var looks = HeroRegistry.looks(current);
        if (button < 0 || button >= looks.size()) {
            return false;
        }
        Hero look = looks.get(button);
        if (look.isVanity() && !player.getAbilities().instabuild) {
            return false;
        }
        Looks.apply(input, look);
        broadcastChanges();
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack before = stack.copy();
        boolean moved = index < 4 ? moveItemStackTo(stack, 4, slots.size(), true) : moveItemStackTo(stack, 0, 4, false);
        if (!moved) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.set(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return before;
    }

    @Override
    public boolean stillValid(Player player) {
        return level == null || pos == null || level.getBlockState(pos).getBlock() instanceof SuitIteratorBlock
                && player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 64.0;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (own && !player.level().isClientSide) {
            clearContainer(player, input);
        }
    }
}

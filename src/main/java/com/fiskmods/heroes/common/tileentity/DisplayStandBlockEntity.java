package com.fiskmods.heroes.common.tileentity;

import com.fiskmods.heroes.common.block.BlocksItemsModule;
import com.fiskmods.heroes.common.block.DisplayCaseBlock;
import com.fiskmods.heroes.common.block.DisplayStandBlock;
import com.fiskmods.heroes.common.container.DisplayStandMenu;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.item.SuperheroArmorItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;
import java.util.UUID;

/**
 * BlockEntity storing a displayed superhero suit (4 armor slots + 2 held weapon slots) and metadata.
 */
public class DisplayStandBlockEntity extends BlockEntity implements Container, MenuProvider {
    public static final int SLOT_HEAD = 0;
    public static final int SLOT_CHEST = 1;
    public static final int SLOT_LEGS = 2;
    public static final int SLOT_FEET = 3;
    public static final int SLOT_MAINHAND = 4;
    public static final int SLOT_OFFHAND = 5;
    public static final int TOTAL_SLOTS = 6;

    private final NonNullList<ItemStack> items = NonNullList.withSize(TOTAL_SLOTS, ItemStack.EMPTY);
    @Nullable
    private UUID ownerUuid;
    private String ownerName = "";
    private int rotationStep = 0;
    private boolean idleAnimations = true;

    public DisplayStandBlockEntity(BlockPos pos, BlockState state) {
        super(BlocksItemsModule.DISPLAY_STAND_BE.get(), pos, state);
    }

    /** The mannequin stands into the block above. */
    @Override
    public net.minecraft.world.phys.AABB getRenderBoundingBox() {
        return new net.minecraft.world.phys.AABB(worldPosition).expandTowards(0, 1.5, 0).inflate(0.5);
    }

    public boolean isDisplayCase() {
        return getBlockState().getBlock() instanceof DisplayCaseBlock;
    }

    public boolean isHologram() {
        Block block = getBlockState().getBlock();
        return block instanceof DisplayStandBlock stand && stand.isHolographic();
    }

    public void setOwner(Player player) {
        this.ownerUuid = player.getUUID();
        this.ownerName = player.getName().getString();
        setChanged();
    }

    @Nullable
    public UUID getOwnerUuid() {
        return ownerUuid;
    }

    public String getOwnerName() {
        return ownerName;
    }

    public boolean canModify(Player player) {
        return ownerUuid == null || ownerUuid.equals(player.getUUID()) || player.isCreative() || player.hasPermissions(2);
    }

    public int getRotationStep() {
        return rotationStep;
    }

    public void cycleRotation() {
        rotationStep = (rotationStep + 1) % 16;
        syncToClient();
    }

    public boolean isIdleAnimations() {
        return idleAnimations;
    }

    public void setIdleAnimations(boolean idleAnimations) {
        this.idleAnimations = idleAnimations;
        syncToClient();
    }

    @Nullable
    public Hero getDisplayedHero() {
        for (int i = 0; i <= SLOT_FEET; i++) {
            Hero h = SuperheroArmorItem.getHero(items.get(i));
            if (h != null) return h;
        }
        return null;
    }

    /**
     * Quick-swaps all 4 armor slots + mainhand between the player and the display stand.
     */
    public boolean swapSuitWithPlayer(Player player) {
        if (!canModify(player)) {
            player.displayClientMessage(Component.translatable("message.displayStand.notOwner"), true);
            return false;
        }

        swapSlotWithEquipment(player, SLOT_HEAD, EquipmentSlot.HEAD);
        swapSlotWithEquipment(player, SLOT_CHEST, EquipmentSlot.CHEST);
        swapSlotWithEquipment(player, SLOT_LEGS, EquipmentSlot.LEGS);
        swapSlotWithEquipment(player, SLOT_FEET, EquipmentSlot.FEET);

        ItemStack standWeapon = items.get(SLOT_MAINHAND).copy();
        ItemStack playerWeapon = player.getMainHandItem().copy();
        if (!standWeapon.isEmpty() || !playerWeapon.isEmpty()) {
            if (playerWeapon.isEmpty() || !(playerWeapon.getItem() instanceof ArmorItem)) {
                items.set(SLOT_MAINHAND, playerWeapon);
                player.setItemInHand(InteractionHand.MAIN_HAND, standWeapon);
            }
        }

        if (level != null && !level.isClientSide()) {
            level.playSound(null, worldPosition, SoundEvents.ARMOR_EQUIP_IRON, SoundSource.BLOCKS, 0.8f, 1.0f);
        }
        syncToClient();
        return true;
    }

    /**
     * Equips or swaps the single item the player is currently holding into the appropriate slot.
     */
    public boolean handleDirectItemInteraction(Player player, InteractionHand hand) {
        if (!canModify(player)) {
            player.displayClientMessage(Component.translatable("message.displayStand.notOwner"), true);
            return true;
        }
        ItemStack held = player.getItemInHand(hand);
        if (held.isEmpty()) {
            return false;
        }
        if (held.getItem() instanceof ArmorItem armor) {
            int targetSlot = slotForEquipment(armor.getEquipmentSlot());
            if (targetSlot >= 0) {
                ItemStack prev = items.get(targetSlot).copy();
                items.set(targetSlot, held.split(1));
                if (!prev.isEmpty()) {
                    if (held.isEmpty()) {
                        player.setItemInHand(hand, prev);
                    } else if (!player.getInventory().add(prev)) {
                        player.drop(prev, false);
                    }
                }
                if (level != null && !level.isClientSide()) {
                    level.playSound(null, worldPosition, SoundEvents.ARMOR_EQUIP_IRON, SoundSource.BLOCKS, 0.8f, 1.1f);
                }
                syncToClient();
                return true;
            }
        }
        return false;
    }

    private void swapSlotWithEquipment(Player player, int standSlot, EquipmentSlot eqSlot) {
        ItemStack standStack = items.get(standSlot).copy();
        ItemStack wornStack = player.getItemBySlot(eqSlot).copy();
        items.set(standSlot, wornStack);
        player.setItemSlot(eqSlot, standStack);
    }

    public static int slotForEquipment(EquipmentSlot slot) {
        return switch (slot) {
            case HEAD -> SLOT_HEAD;
            case CHEST -> SLOT_CHEST;
            case LEGS -> SLOT_LEGS;
            case FEET -> SLOT_FEET;
            case MAINHAND -> SLOT_MAINHAND;
            case OFFHAND -> SLOT_OFFHAND;
        };
    }

    public void syncToClient() {
        setChanged();
        if (level != null && !level.isClientSide()) {
            BlockState state = getBlockState();
            level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_ALL);
        }
    }

    @Override
    public Component getDisplayName() {
        if (isDisplayCase()) {
            return Component.translatable("item.display_case.name");
        }
        return Component.translatable(isHologram() ? "gui.display_hologram" : "gui.display_stand");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new DisplayStandMenu(containerId, playerInventory, this);
    }

    /** Original: a tachyon prototype on the stand moves its charge into the speedster suit, one a second. */
    public static void serverTick(net.minecraft.world.level.Level level, net.minecraft.core.BlockPos pos,
                                  net.minecraft.world.level.block.state.BlockState state, DisplayStandBlockEntity stand) {
        if (level.getGameTime() % 20 != 0) {
            return;
        }
        ItemStack prototype = stand.items.get(SLOT_OFFHAND);
        if (!prototype.is(com.fiskmods.heroes.common.block.BlocksItemsModule.TACHYON_PROTOTYPE.get())) {
            prototype = stand.items.get(SLOT_MAINHAND);
        }
        int charge = com.fiskmods.heroes.common.speed.Tachyon.charge(prototype);
        com.fiskmods.heroes.common.hero.Hero hero =
                com.fiskmods.heroes.common.item.SuperheroArmorItem.getHero(stand.items.get(SLOT_CHEST));
        if (charge <= 0 || !prototype.is(com.fiskmods.heroes.common.block.BlocksItemsModule.TACHYON_PROTOTYPE.get())
                || !com.fiskmods.heroes.common.speed.SpeedBars.isSpeedster(hero)) {
            return;
        }
        boolean fed = false;
        for (int i = SLOT_HEAD; i <= SLOT_FEET; i++) {
            ItemStack piece = stand.items.get(i);
            fed |= com.fiskmods.heroes.common.speed.Tachyon.setCharge(piece,
                    com.fiskmods.heroes.common.speed.Tachyon.charge(piece) + 1);
        }
        if (fed) {
            com.fiskmods.heroes.common.speed.Tachyon.setCharge(prototype, charge - 1);
            stand.setChanged();
        }
    }

    @Override
    public int getContainerSize() {
        return TOTAL_SLOTS;
    }

    @Override
    public boolean isEmpty() {
        for (ItemStack stack : items) {
            if (!stack.isEmpty()) return false;
        }
        return true;
    }

    @Override
    public ItemStack getItem(int slot) {
        return slot >= 0 && slot < TOTAL_SLOTS ? items.get(slot) : ItemStack.EMPTY;
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        ItemStack removed = ContainerHelper.removeItem(items, slot, amount);
        if (!removed.isEmpty()) {
            syncToClient();
        }
        return removed;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        return ContainerHelper.takeItem(items, slot);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        if (slot < 0 || slot >= TOTAL_SLOTS) return;
        items.set(slot, stack);
        if (stack.getCount() > 1 && slot <= SLOT_FEET) {
            stack.setCount(1);
        }
        syncToClient();
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        if (slot <= SLOT_FEET && stack.getItem() instanceof ArmorItem armor) {
            return slotForEquipment(armor.getEquipmentSlot()) == slot;
        }
        return slot > SLOT_FEET;
    }

    @Override
    public boolean stillValid(Player player) {
        if (level == null || level.getBlockEntity(worldPosition) != this) {
            return false;
        }
        return player.distanceToSqr(worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5) <= 64.0;
    }

    @Override
    public void clearContent() {
        items.clear();
        syncToClient();
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        ContainerHelper.saveAllItems(tag, items);
        if (ownerUuid != null) {
            tag.putUUID("OwnerUUID", ownerUuid);
        }
        if (!ownerName.isEmpty()) {
            tag.putString("OwnerName", ownerName);
        }
        tag.putInt("RotationStep", rotationStep);
        tag.putBoolean("IdleAnimations", idleAnimations);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        items.clear();
        ContainerHelper.loadAllItems(tag, items);
        ownerUuid = tag.hasUUID("OwnerUUID") ? tag.getUUID("OwnerUUID") : null;
        ownerName = tag.getString("OwnerName");
        rotationStep = tag.getInt("RotationStep");
        idleAnimations = !tag.contains("IdleAnimations") || tag.getBoolean("IdleAnimations");
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = super.getUpdateTag();
        saveAdditional(tag);
        return tag;
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}

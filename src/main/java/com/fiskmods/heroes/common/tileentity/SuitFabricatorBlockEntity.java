package com.fiskmods.heroes.common.tileentity;

import com.fiskmods.heroes.common.block.BlocksItemsModule;
import com.fiskmods.heroes.common.block.CosmicSuitFabricatorBlock;
import com.fiskmods.heroes.common.container.SuitFabricatorMenu;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroRegistry;
import com.fiskmods.heroes.common.item.SuperheroArmorItem;
import com.fiskmods.heroes.common.recipe.FabricatorNodeInfo;
import com.fiskmods.heroes.common.recipe.FabricatorRecipeRegistry;
import com.fiskmods.heroes.common.recipe.FabricatorUnlockManager;
import com.fiskmods.heroes.common.recipe.SuitFabricatorRecipe;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * BlockEntity backing both the Suit Fabricator and Cosmic Suit Fabricator.
 * Slots 0..5 are material inputs; slots 6..9 are armor piece outputs (Helmet, Chestplate, Leggings, Boots).
 */
public class SuitFabricatorBlockEntity extends BlockEntity implements WorldlyContainer, MenuProvider {
    public static final int INPUT_SLOTS = 6;
    public static final int OUTPUT_SLOTS = 4;
    /** The suit data drive the fabricator reads what to build from. */
    public static final int DRIVE_SLOT = INPUT_SLOTS + OUTPUT_SLOTS;
    public static final int TOTAL_SLOTS = DRIVE_SLOT + 1;

    private static final int[] INPUT_INDICES = {0, 1, 2, 3, 4, 5};
    private static final int[] OUTPUT_INDICES = {6, 7, 8, 9};

    private final NonNullList<ItemStack> items = NonNullList.withSize(TOTAL_SLOTS, ItemStack.EMPTY);
    private int lastActionTick;

    private final ContainerData dataAccess = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> isCosmic() ? 1 : 0;
                case 1 -> lastActionTick;
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            if (index == 1) {
                lastActionTick = value;
            }
        }

        @Override
        public int getCount() {
            return 2;
        }
    };

    public SuitFabricatorBlockEntity(BlockPos pos, BlockState state) {
        super(BlocksItemsModule.SUIT_FABRICATOR_BE.get(), pos, state);
    }

    public boolean isCosmic() {
        return getBlockState().getBlock() instanceof CosmicSuitFabricatorBlock;
    }

    public ContainerData getDataAccess() {
        return dataAccess;
    }

    public FabricatorUnlockManager.CheckResult tryUnlockNode(ServerPlayer player, ResourceLocation nodeId) {
        FabricatorNodeInfo node = FabricatorRecipeRegistry.getNode(nodeId);
        if (node == null) {
            return FabricatorUnlockManager.CheckResult.failure("commands.fiskheroes.fabricator.unknownNode");
        }

        Set<ResourceLocation> unlocked = FabricatorUnlockManager.getUnlockedNodes(player);
        Map<ResourceLocation, Integer> available = FabricatorUnlockManager.countItems(this, player.getInventory());
        boolean creative = player.isCreative();

        FabricatorUnlockManager.CheckResult check = FabricatorUnlockManager.canUnlock(
                node, unlocked, available, player.experienceLevel, isCosmic(), creative);
        if (!check.ok()) {
            return check;
        }

        if (!creative) {
            String deed = com.fiskmods.heroes.common.recipe.FabricatorCriteria.missing(player, nodeId, unlocked);
            if (deed != null) {
                return FabricatorUnlockManager.CheckResult.failure(deed);
            }
            Map<ResourceLocation, Integer> itemCost = new LinkedHashMap<>();
            if (node.getTutridiumCost() > 0) {
                itemCost.put(FabricatorUnlockManager.ITEM_TUTRIDIUM_GEM, node.getTutridiumCost());
            }
            if (node.getIridGoldCost() > 0) {
                itemCost.put(FabricatorUnlockManager.ITEM_IRIDESCENT_GOLD, node.getIridGoldCost());
            }
            if (!itemCost.isEmpty() && !FabricatorUnlockManager.consumeItems(itemCost, this, player.getInventory())) {
                return FabricatorUnlockManager.CheckResult.failure("gui.suit_database.missing");
            }
            if (node.getXpLevelsCost() > 0) {
                player.giveExperienceLevels(-node.getXpLevelsCost());
            }
        }

        FabricatorUnlockManager.grantNode(player, nodeId);
        playFabricatorSound(true);
        setChanged();
        return FabricatorUnlockManager.CheckResult.success();
    }

    public FabricatorUnlockManager.CheckResult tryFabricateSuit(ServerPlayer player, ResourceLocation suitId) {
        SuitFabricatorRecipe recipe = FabricatorRecipeRegistry.getRecipeForSuit(suitId);
        if (recipe == null) {
            return FabricatorUnlockManager.CheckResult.failure("commands.suit.notFound");
        }
        Hero hero = HeroRegistry.get(suitId);
        if (hero == null) {
            return FabricatorUnlockManager.CheckResult.failure("commands.suit.notFound");
        }

        FabricatorNodeInfo node = FabricatorRecipeRegistry.getNode(suitId);
        Set<ResourceLocation> unlocked = FabricatorUnlockManager.getUnlockedNodes(player);
        Map<ResourceLocation, Integer> available = FabricatorUnlockManager.countItems(this, player.getInventory());
        boolean creative = player.isCreative();

        FabricatorUnlockManager.CheckResult check = FabricatorUnlockManager.canFabricate(
                recipe, node, unlocked, available, isCosmic(), creative);
        if (!check.ok()) {
            return check;
        }

        // The original builds only what is on the drive in the machine
        if (!creative && !com.fiskmods.heroes.common.suitdata.SuitDriveItem.get(items.get(DRIVE_SLOT)).contains(suitId)) {
            return FabricatorUnlockManager.CheckResult.failure("gui.suit_fabricator.noDrive");
        }

        if (!creative && !FabricatorUnlockManager.consumeItems(recipe.getItemCosts(), this, player.getInventory())) {
            return FabricatorUnlockManager.CheckResult.failure("gui.suit_fabricator.missing");
        }

        List<EquipmentSlot> requiredSlots = hero.getRequiredSlots();
        for (EquipmentSlot slot : requiredSlots) {
            ItemStack piece = SuperheroArmorItem.createSuitPiece(hero, slot);
            if (piece.isEmpty()) continue;

            int outputIdx = outputSlotIndexFor(slot);
            if (outputIdx >= INPUT_SLOTS && items.get(outputIdx).isEmpty()) {
                items.set(outputIdx, piece);
            } else if (!player.getInventory().add(piece)) {
                player.drop(piece, false);
            }
        }

        playFabricatorSound(false);
        setChanged();
        return FabricatorUnlockManager.CheckResult.success();
    }

    public void autoFillFromPlayer(ServerPlayer player, ResourceLocation targetId) {
        Map<ResourceLocation, Integer> needed = new LinkedHashMap<>();
        SuitFabricatorRecipe recipe = FabricatorRecipeRegistry.getRecipeForSuit(targetId);
        if (recipe != null) {
            needed.putAll(recipe.getItemCosts());
        } else {
            FabricatorNodeInfo node = FabricatorRecipeRegistry.getNode(targetId);
            if (node != null) {
                if (node.getTutridiumCost() > 0) {
                    needed.put(FabricatorUnlockManager.ITEM_TUTRIDIUM_GEM, node.getTutridiumCost());
                }
                if (node.getIridGoldCost() > 0) {
                    needed.put(FabricatorUnlockManager.ITEM_IRIDESCENT_GOLD, node.getIridGoldCost());
                }
            }
        }
        if (needed.isEmpty()) return;

        Map<ResourceLocation, Integer> inMachine = new LinkedHashMap<>();
        for (int i = 0; i < INPUT_SLOTS; i++) {
            ItemStack s = items.get(i);
            if (!s.isEmpty()) {
                inMachine.merge(BuiltInRegistries.ITEM.getKey(s.getItem()), s.getCount(), Integer::sum);
            }
        }

        Inventory playerInv = player.getInventory();
        for (Map.Entry<ResourceLocation, Integer> req : needed.entrySet()) {
            int remaining = req.getValue() - inMachine.getOrDefault(req.getKey(), 0);
            if (remaining <= 0) continue;

            for (int pSlot = 0; pSlot < playerInv.getContainerSize() && remaining > 0; pSlot++) {
                ItemStack pStack = playerInv.getItem(pSlot);
                if (!pStack.isEmpty() && req.getKey().equals(BuiltInRegistries.ITEM.getKey(pStack.getItem()))) {
                    int moved = insertIntoInputSlots(pStack, remaining);
                    remaining -= moved;
                    if (pStack.isEmpty()) {
                        playerInv.setItem(pSlot, ItemStack.EMPTY);
                    }
                }
            }
        }
        playerInv.setChanged();
        setChanged();
    }

    private int insertIntoInputSlots(ItemStack source, int maxTransfer) {
        int transferred = 0;
        for (int i = 0; i < INPUT_SLOTS && transferred < maxTransfer && !source.isEmpty(); i++) {
            ItemStack existing = items.get(i);
            if (!existing.isEmpty() && ItemStack.isSameItemSameTags(existing, source)) {
                int space = Math.min(existing.getMaxStackSize() - existing.getCount(), maxTransfer - transferred);
                if (space > 0) {
                    int move = Math.min(space, source.getCount());
                    existing.grow(move);
                    source.shrink(move);
                    transferred += move;
                }
            }
        }
        for (int i = 0; i < INPUT_SLOTS && transferred < maxTransfer && !source.isEmpty(); i++) {
            if (items.get(i).isEmpty()) {
                int move = Math.min(source.getMaxStackSize(), Math.min(source.getCount(), maxTransfer - transferred));
                items.set(i, source.split(move));
                transferred += move;
            }
        }
        return transferred;
    }

    private static int outputSlotIndexFor(EquipmentSlot slot) {
        return switch (slot) {
            case HEAD -> INPUT_SLOTS;
            case CHEST -> INPUT_SLOTS + 1;
            case LEGS -> INPUT_SLOTS + 2;
            case FEET -> INPUT_SLOTS + 3;
            default -> -1;
        };
    }

    private void playFabricatorSound(boolean unlock) {
        if (level != null && !level.isClientSide()) {
            lastActionTick = (int) (level.getGameTime() & 0x7FFF);
            level.playSound(null, worldPosition,
                    unlock ? SoundEvents.PLAYER_LEVELUP : SoundEvents.ANVIL_USE,
                    SoundSource.BLOCKS, 0.7f, unlock ? 1.3f : 1.1f);
        }
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable(isCosmic() ? "gui.cosmic_suit_fabricator" : "gui.suit_fabricator");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new SuitFabricatorMenu(containerId, playerInventory, this);
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return side == Direction.DOWN ? OUTPUT_INDICES : INPUT_INDICES;
    }

    @Override
    public boolean canPlaceItemThroughFace(int index, ItemStack stack, @Nullable Direction direction) {
        return index >= 0 && index < INPUT_SLOTS;
    }

    @Override
    public boolean canTakeItemThroughFace(int index, ItemStack stack, Direction direction) {
        return index >= INPUT_SLOTS && index < DRIVE_SLOT;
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
        ItemStack result = ContainerHelper.removeItem(items, slot, amount);
        if (!result.isEmpty()) {
            setChanged();
        }
        return result;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        return ContainerHelper.takeItem(items, slot);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        if (slot < 0 || slot >= TOTAL_SLOTS) return;
        items.set(slot, stack);
        if (stack.getCount() > getMaxStackSize()) {
            stack.setCount(getMaxStackSize());
        }
        setChanged();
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
        setChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        ContainerHelper.saveAllItems(tag, items);
        tag.putInt("LastActionTick", lastActionTick);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        items.clear();
        ContainerHelper.loadAllItems(tag, items);
        lastActionTick = tag.getInt("LastActionTick");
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

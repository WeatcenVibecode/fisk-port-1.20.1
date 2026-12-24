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
    /** The original {@code TileEntitySuitFabricator}: ten materials, the drive, the suit core, the printed suit. */
    public static final int INPUT_SLOTS = 10;
    public static final int DRIVE_SLOT = 10;
    public static final int CORE_SLOT = 11;
    public static final int OUTPUT_SLOT = 12;
    public static final int TOTAL_SLOTS = OUTPUT_SLOT + 4;
    public static final int PRINT_TICKS = 1200;

    private static final EquipmentSlot[] PIECES =
            {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final int[] MACHINE_INDICES = {0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11};
    private static final int[] OUTPUT_INDICES = {12, 13, 14, 15};

    private final NonNullList<ItemStack> items = NonNullList.withSize(TOTAL_SLOTS, ItemStack.EMPTY);
    private int printTime;
    private int redstonePower;
    /** Client side: the head spinning up and down, and whether its hum is playing. */
    public float warmup, prevWarmup;
    public boolean humming;

    public int printTime() {
        return printTime;
    }

    public int progressSignal() {
        return net.minecraft.util.Mth.ceil(15.0f * printTime / PRINT_TICKS);
    }

    /** Original {@code onReceiveUpdate}: a full pulse prints, the weakest turns to the next suit of the drive. */
    public void redstone(int power) {
        if (power != redstonePower) {
            if (power > 1 && redstonePower <= 1) {
                startPrinting();
            } else if (power == 1) {
                cycleDrive();
            }
            redstonePower = power;
        }
    }

    /** What the renderer draws from: sent to whoever can see the machine. */
    private void sync() {
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
            level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        }
    }

    public static void clientTick(net.minecraft.world.level.Level level, BlockPos pos, BlockState state,
                                  SuitFabricatorBlockEntity machine) {
        machine.prevWarmup = machine.warmup;
        machine.warmup += ((machine.isPrinting() ? 1 : 0) - machine.warmup) / 3.0f;
        if (machine.isPrinting()) {
            machine.printTime = Math.min(PRINT_TICKS, machine.printTime + 1);
            if (!machine.humming) {
                machine.humming = true;
                net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT,
                        () -> () -> com.fiskmods.heroes.client.render.tile.SuitFabricatorSound.play(machine));
            }
        }
    }

    @Override
    public net.minecraft.world.phys.AABB getRenderBoundingBox() {
        return new net.minecraft.world.phys.AABB(worldPosition).inflate(1, 1, 1);
    }

    private final ContainerData dataAccess = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> isCosmic() ? 1 : 0;
                case 1 -> printTime;
                case 2 -> hasFinishedOutput() ? 1 : 0;
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            if (index == 1) {
                printTime = value;
            }
        }

        @Override
        public int getCount() {
            return 3;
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

    public boolean isPrinting() {
        return printTime > 0;
    }

    public boolean hasFinishedOutput() {
        for (int i = 0; i < 4; i++) {
            if (!items.get(OUTPUT_SLOT + i).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    /** The suit the drive points at, or null. */
    @Nullable
    public static ResourceLocation selected(ItemStack drive) {
        java.util.List<ResourceLocation> suits = com.fiskmods.heroes.common.suitdata.SuitDriveItem.get(drive);
        return suits.isEmpty() ? null
                : suits.get(com.fiskmods.heroes.common.suitdata.SuitDriveItem.getIndex(drive) % suits.size());
    }

    /** A click on the suit's icon: the next one on the drive. */
    public void cycleDrive() {
        ItemStack drive = items.get(DRIVE_SLOT);
        int size = com.fiskmods.heroes.common.suitdata.SuitDriveItem.get(drive).size();
        if (!isPrinting() && size > 1) {
            com.fiskmods.heroes.common.suitdata.SuitDriveItem.setIndex(drive,
                    (com.fiskmods.heroes.common.suitdata.SuitDriveItem.getIndex(drive) + 1) % size);
            sync();
        }
    }

    public boolean canPrint() {
        ResourceLocation suit = selected(items.get(DRIVE_SLOT));
        SuitFabricatorRecipe recipe = suit == null ? null : FabricatorRecipeRegistry.getRecipeForSuit(suit);
        if (recipe == null || HeroRegistry.get(suit) == null || hasFinishedOutput() || recipe.isCosmic() && !isCosmic()
                || !items.get(CORE_SLOT).is(BlocksItemsModule.SUIT_CORE.get())) {
            return false;
        }
        Map<ResourceLocation, Integer> held = new LinkedHashMap<>();
        for (int i = 0; i < INPUT_SLOTS; i++) {
            ItemStack stack = items.get(i);
            if (!stack.isEmpty()) {
                held.merge(BuiltInRegistries.ITEM.getKey(stack.getItem()), stack.getCount(), Integer::sum);
            }
        }
        return recipe.getItemCosts().entrySet().stream()
                .allMatch(cost -> held.getOrDefault(cost.getKey(), 0) >= cost.getValue());
    }

    public void startPrinting() {
        if (!isPrinting() && canPrint()) {
            printTime = 1;
            sync();
        }
    }

    public static void serverTick(net.minecraft.world.level.Level level, BlockPos pos, BlockState state,
                                  SuitFabricatorBlockEntity machine) {
        if (!machine.isPrinting()) {
            return;
        }
        if (!machine.canPrint()) {
            machine.printTime = 0;
            machine.sync();
        } else if (++machine.printTime > PRINT_TICKS) {
            machine.finish();
        }
        machine.setChanged();
    }

    private void finish() {
        ResourceLocation suit = selected(items.get(DRIVE_SLOT));
        Hero hero = HeroRegistry.get(suit);
        SuitFabricatorRecipe recipe = FabricatorRecipeRegistry.getRecipeForSuit(suit);
        for (int i = 0; i < 4; i++) {
            items.set(OUTPUT_SLOT + i, hero.getRequiredSlots().contains(PIECES[i])
                    ? SuperheroArmorItem.createSuitPiece(hero, PIECES[i]) : ItemStack.EMPTY);
        }
        Map<ResourceLocation, Integer> owed = new LinkedHashMap<>(recipe.getItemCosts());
        for (int i = INPUT_SLOTS - 1; i >= 0; i--) {
            ItemStack stack = items.get(i);
            if (stack.isEmpty()) {
                continue;
            }
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
            int take = Math.min(stack.getCount(), owed.getOrDefault(id, 0));
            if (take > 0) {
                stack.shrink(take);
                owed.merge(id, -take, Integer::sum);
            }
        }
        items.get(CORE_SLOT).shrink(1);
        printTime = 0;
        sync();
        if (level != null) {
            level.playSound(null, worldPosition, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.7f, 1.1f);
        }
    }

    /** Right click on a machine with a finished suit: it goes to the clicker. */
    public boolean takeOutput(Player player) {
        if (!hasFinishedOutput()) {
            return false;
        }
        for (int i = 0; i < 4; i++) {
            ItemStack stack = items.get(OUTPUT_SLOT + i);
            if (!stack.isEmpty()) {
                if (!player.getInventory().add(stack)) {
                    player.drop(stack, false);
                }
                items.set(OUTPUT_SLOT + i, ItemStack.EMPTY);
            }
        }
        sync();
        return true;
    }

    /** Unlocking a node of the tree at the suit database, paid from the player's inventory. */
    public static FabricatorUnlockManager.CheckResult unlockNode(ServerPlayer player, ResourceLocation nodeId) {
        FabricatorNodeInfo node = FabricatorRecipeRegistry.getNode(nodeId);
        if (node == null) {
            return FabricatorUnlockManager.CheckResult.failure("commands.fiskheroes.fabricator.unknownNode");
        }
        Set<ResourceLocation> unlocked = FabricatorUnlockManager.getUnlockedNodes(player);
        boolean creative = player.isCreative();
        FabricatorUnlockManager.CheckResult check = FabricatorUnlockManager.canUnlock(node, unlocked,
                FabricatorUnlockManager.countItems(player.getInventory()), player.experienceLevel, true, creative);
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
            if (!itemCost.isEmpty() && !FabricatorUnlockManager.consumeItems(itemCost, player.getInventory())) {
                return FabricatorUnlockManager.CheckResult.failure("gui.suit_database.missing");
            }
            if (node.getXpLevelsCost() > 0) {
                player.giveExperienceLevels(-node.getXpLevelsCost());
            }
        }
        FabricatorUnlockManager.grantNode(player, nodeId);
        com.fiskmods.heroes.common.event.Achievements.unlocked(player, FabricatorUnlockManager.getUnlockedNodes(player));
        player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 0.7f, 1.3f);
        return FabricatorUnlockManager.CheckResult.success();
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
        return side == Direction.DOWN ? OUTPUT_INDICES : MACHINE_INDICES;
    }

    @Override
    public boolean canPlaceItemThroughFace(int index, ItemStack stack, @Nullable Direction direction) {
        return canPlaceItem(index, stack);
    }

    @Override
    public boolean canPlaceItem(int index, ItemStack stack) {
        if (isPrinting() || index >= OUTPUT_SLOT) {
            return false;
        }
        if (index == DRIVE_SLOT) {
            return stack.getItem() instanceof com.fiskmods.heroes.common.suitdata.SuitDriveItem;
        }
        return index != CORE_SLOT || stack.is(BlocksItemsModule.SUIT_CORE.get());
    }

    @Override
    public boolean canTakeItemThroughFace(int index, ItemStack stack, Direction direction) {
        return !isPrinting();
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
            if (slot >= DRIVE_SLOT) {
                sync();
            } else {
                setChanged();
            }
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
        if (slot >= DRIVE_SLOT) {
            sync();
        } else {
            setChanged();
        }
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
        tag.putInt("PrintTime", printTime);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        items.clear();
        ContainerHelper.loadAllItems(tag, items);
        printTime = tag.getInt("PrintTime");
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

package com.fiskmods.heroes.common.speed;

import com.fiskmods.heroes.FiskHeroesMod;
import com.fiskmods.heroes.common.block.BlocksItemsModule;
import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroHelper;
import com.fiskmods.heroes.common.item.SuperheroArmorItem;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import javax.annotation.Nullable;
import java.util.List;
import java.util.function.Consumer;

/**
 * Original tachyons ({@code ItemTachyonDevice}, {@code SpeedsterHelper.updateTachyon}): charge held by the worn device
 * or by the suit itself adds speeds, and is spent while they are used.
 */
@Mod.EventBusSubscriber(modid = FiskHeroesMod.MOD_ID)
public final class Tachyon {
    public static final String TAG = "TachyonCharge";
    public static final String KEY_DEVICE = "fiskheroes:tachyon_device";
    public static final String KEY_CHARGE = "fiskheroes:tachyon_charge";
    private static final EquipmentSlot[] ARMOR =
            {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    private static final DeferredRegister<RecipeSerializer<?>> RECIPES =
            DeferredRegister.create(ForgeRegistries.RECIPE_SERIALIZERS, FiskHeroesMod.MOD_ID);
    private static final RegistryObject<RecipeSerializer<Recharge>> RECHARGE =
            RECIPES.register("tachyon_recharge", () -> new SimpleCraftingRecipeSerializer<>(Recharge::new));

    private Tachyon() {}

    public static void register(IEventBus modBus) {
        RECIPES.register(modBus);
    }

    /** The device and its prototype: 1000 charge, crafted empty. */
    public static class Device extends Item {
        public Device(Properties properties) {
            super(properties);
        }

        // Called from Item's constructor, on the client only
        @Override
        public void initializeClient(Consumer<net.minecraftforge.client.extensions.common.IClientItemExtensions> consumer) {
            consumer.accept(com.fiskmods.heroes.client.TachyonClient.itemRenderer());
        }

        @Override
        public boolean isBarVisible(ItemStack stack) {
            return true;
        }

        @Override
        public int getBarWidth(ItemStack stack) {
            return Math.round(13.0f * charge(stack) / 1000.0f);
        }

        @Override
        public int getBarColor(ItemStack stack) {
            return 0x3366FF;
        }

        @Override
        public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
            tooltip.add(Component.translatable("tooltip.tachyonCharge", charge(stack), maxCharge(stack)));
        }
    }

    public static int maxCharge(ItemStack stack) {
        return stack.getItem() instanceof Device ? 1000 : stack.getItem() instanceof SuperheroArmorItem ? 200 : 0;
    }

    public static int charge(ItemStack stack) {
        return stack.hasTag() ? stack.getTag().getInt(TAG) : 0;
    }

    /** @return whether all of {@code charge} fitted. */
    public static boolean setCharge(ItemStack stack, int charge) {
        int max = maxCharge(stack);
        if (max == 0) {
            return false;
        }
        int fitted = Math.max(0, Math.min(max, charge));
        if (fitted != charge(stack)) {
            stack.getOrCreateTag().putInt(TAG, fitted);
        }
        return fitted == charge;
    }

    /** The suit's own charge: 1 is 200 on every piece. */
    public static float suitCharge(LivingEntity entity, Hero hero) {
        if (hero == null) {
            return 0.0f;
        }
        float sum = 0.0f;
        for (EquipmentSlot slot : ARMOR) {
            sum += charge(entity.getItemBySlot(slot));
        }
        return sum / Math.max(1, hero.getRequiredSlots().size()) / 200.0f;
    }

    /** The first device carried, one with charge preferred; a device in the hand is not worn. */
    private static ItemStack equipped(Player player) {
        ItemStack found = ItemStack.EMPTY;
        for (ItemStack stack : player.getInventory().items) {
            if (stack.is(BlocksItemsModule.TACHYON_DEVICE.get()) && stack != player.getMainHandItem()) {
                if (charge(stack) > 0) {
                    return stack;
                }
                if (found.isEmpty()) {
                    found = stack;
                }
            }
        }
        return found;
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) {
            return;
        }
        IHeroData data = HeroDataProvider.get(player).orElse(null);
        if (data == null) {
            return;
        }
        Hero hero = HeroHelper.getHero(player);
        ItemStack device = equipped(player);
        boolean speedster = SpeedBars.isSpeedster(hero);
        boolean worn = !device.isEmpty();
        boolean on = speedster && worn && charge(device) > 0;
        if (data.getBoolean(KEY_DEVICE) != worn) {
            data.set(KEY_DEVICE, worn, true);
        }
        float current = data.getFloat(KEY_CHARGE);
        float next = !worn ? 0.0f
                : Math.max(0.0f, Math.min(1.0f, current + (on && suitCharge(player, hero) == 0.0f ? 0.1f : -0.1f)));
        if (next != current) {
            data.set(KEY_CHARGE, next, true);
        }
        if (speedster && player.tickCount % 40 == 0 && data.getBoolean("fiskheroes:speeding")) {
            long untouched = SpeedBars.list(player).stream().filter(bar -> bar != SpeedBars.Bar.TACHYON).count();
            if (data.getInt("fiskheroes:speed") <= untouched) {
                return;
            }
            if (suitCharge(player, hero) > 0.0f) {
                for (EquipmentSlot slot : ARMOR) {
                    ItemStack piece = player.getItemBySlot(slot);
                    if (charge(piece) > 0) {
                        setCharge(piece, charge(piece) - 1);
                    }
                }
            } else if (on && next >= 1.0f) {
                setCharge(device, charge(device) - 1);
            }
        }
    }

    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        if (stack.getItem() instanceof SuperheroArmorItem && charge(stack) > 0) {
            event.getToolTip().add(Component.translatable("tooltip.tachyonCharge", charge(stack), 200));
        }
    }

    /** Original {@code RecipesTachyonRecharge}: a device and particle cores, 20 charge a core. */
    public static class Recharge extends CustomRecipe {
        public Recharge(ResourceLocation id, CraftingBookCategory category) {
            super(id, category);
        }

        @Override
        public boolean matches(CraftingContainer inventory, Level level) {
            return !assemble(inventory, null).isEmpty();
        }

        @Override
        public ItemStack assemble(CraftingContainer inventory, @Nullable RegistryAccess access) {
            ItemStack device = ItemStack.EMPTY;
            int cores = 0;
            for (int i = 0; i < inventory.getContainerSize(); i++) {
                ItemStack stack = inventory.getItem(i);
                if (stack.isEmpty()) {
                    continue;
                }
                if (stack.is(BlocksItemsModule.TACHYONIC_PARTICLE_CORE.get().asItem())) {
                    cores++;
                } else if (stack.getItem() instanceof Device && device.isEmpty()) {
                    device = stack;
                } else {
                    return ItemStack.EMPTY;
                }
            }
            if (device.isEmpty() || cores == 0) {
                return ItemStack.EMPTY;
            }
            ItemStack result = device.copyWithCount(1);
            setCharge(result, charge(result) + cores * 20);
            return result;
        }

        @Override
        public boolean canCraftInDimensions(int width, int height) {
            return width * height >= 2;
        }

        @Override
        public RecipeSerializer<?> getSerializer() {
            return RECHARGE.get();
        }
    }
}

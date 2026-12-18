package com.fiskmods.heroes.common.item.weapons;

import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroRegistry;
import com.fiskmods.heroes.common.item.SuperheroArmorItem;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Flash Ring capable of compressing, storing, and instantly deploying a 4-piece superhero suit via NBT.
 */
public class FlashRingItem extends Item {
    public static final String TAG_STORED_SUIT = "StoredSuit";
    public static final String TAG_HERO_ID = "HeroId";

    private static final EquipmentSlot[] ARMOR_SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };

    public FlashRingItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    public static boolean hasStoredSuit(ItemStack ring) {
        CompoundTag tag = ring.getTag();
        if (tag == null) return false;
        if (tag.contains(TAG_STORED_SUIT, Tag.TAG_COMPOUND)) {
            CompoundTag stored = tag.getCompound(TAG_STORED_SUIT);
            for (EquipmentSlot slot : ARMOR_SLOTS) {
                if (stored.contains(slot.getName(), Tag.TAG_COMPOUND)) {
                    return true;
                }
            }
        }
        return tag.contains(TAG_HERO_ID, Tag.TAG_STRING) && !tag.getString(TAG_HERO_ID).isEmpty();
    }

    @Nullable
    public static ResourceLocation getStoredHeroId(ItemStack ring) {
        CompoundTag tag = ring.getTag();
        if (tag == null) return null;
        if (tag.contains(TAG_HERO_ID, Tag.TAG_STRING)) {
            ResourceLocation rl = ResourceLocation.tryParse(tag.getString(TAG_HERO_ID));
            if (rl != null) return rl;
        }
        if (tag.contains(TAG_STORED_SUIT, Tag.TAG_COMPOUND)) {
            CompoundTag stored = tag.getCompound(TAG_STORED_SUIT);
            for (EquipmentSlot slot : ARMOR_SLOTS) {
                if (stored.contains(slot.getName(), Tag.TAG_COMPOUND)) {
                    ItemStack piece = ItemStack.of(stored.getCompound(slot.getName()));
                    Hero h = SuperheroArmorItem.getHero(piece);
                    if (h != null) return h.getId();
                }
            }
        }
        return null;
    }

    public static void setPresetHero(ItemStack ring, ResourceLocation heroId) {
        ring.getOrCreateTag().putString(TAG_HERO_ID, heroId.toString());
    }

    public static boolean storeWornSuit(ItemStack ring, Player player) {
        boolean anyWorn = false;
        CompoundTag stored = new CompoundTag();
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack worn = player.getItemBySlot(slot);
            if (!worn.isEmpty()) {
                stored.put(slot.getName(), worn.copy().save(new CompoundTag()));
                anyWorn = true;
            }
        }
        if (!anyWorn) {
            return false;
        }

        for (EquipmentSlot slot : ARMOR_SLOTS) {
            player.setItemSlot(slot, ItemStack.EMPTY);
        }
        CompoundTag tag = ring.getOrCreateTag();
        tag.put(TAG_STORED_SUIT, stored);
        tag.remove(TAG_HERO_ID);
        return true;
    }

    public static boolean deployOrSwapSuit(ItemStack ring, Player player) {
        if (!hasStoredSuit(ring)) {
            return false;
        }

        CompoundTag tag = ring.getOrCreateTag();
        CompoundTag nextStored = new CompoundTag();
        boolean hadPlayerArmor = false;

        if (tag.contains(TAG_STORED_SUIT, Tag.TAG_COMPOUND)) {
            CompoundTag stored = tag.getCompound(TAG_STORED_SUIT);
            for (EquipmentSlot slot : ARMOR_SLOTS) {
                ItemStack currentWorn = player.getItemBySlot(slot).copy();
                if (!currentWorn.isEmpty()) {
                    nextStored.put(slot.getName(), currentWorn.save(new CompoundTag()));
                    hadPlayerArmor = true;
                }
                ItemStack toEquip = stored.contains(slot.getName(), Tag.TAG_COMPOUND)
                        ? ItemStack.of(stored.getCompound(slot.getName()))
                        : ItemStack.EMPTY;
                player.setItemSlot(slot, toEquip);
            }
        } else if (tag.contains(TAG_HERO_ID, Tag.TAG_STRING)) {
            ResourceLocation heroId = ResourceLocation.tryParse(tag.getString(TAG_HERO_ID));
            Hero hero = heroId != null ? HeroRegistry.get(heroId) : null;
            if (hero == null) return false;
            for (EquipmentSlot slot : ARMOR_SLOTS) {
                ItemStack currentWorn = player.getItemBySlot(slot).copy();
                if (!currentWorn.isEmpty()) {
                    nextStored.put(slot.getName(), currentWorn.save(new CompoundTag()));
                    hadPlayerArmor = true;
                }
                if (hero.getRequiredSlots().contains(slot)) {
                    player.setItemSlot(slot, SuperheroArmorItem.createSuitPiece(hero, slot));
                } else {
                    player.setItemSlot(slot, ItemStack.EMPTY);
                }
            }
            tag.remove(TAG_HERO_ID);
        }

        if (hadPlayerArmor) {
            tag.put(TAG_STORED_SUIT, nextStored);
        } else {
            tag.remove(TAG_STORED_SUIT);
        }
        return true;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack ring = player.getItemInHand(hand);
        if (!level.isClientSide()) {
            boolean changed;
            if (player.isShiftKeyDown() && !hasStoredSuit(ring)) {
                changed = storeWornSuit(ring, player);
            } else if (hasStoredSuit(ring)) {
                changed = deployOrSwapSuit(ring, player);
            } else {
                changed = storeWornSuit(ring, player);
            }
            if (changed) {
                level.playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.ARMOR_EQUIP_GOLD, SoundSource.PLAYERS, 0.8f, 1.4f);
                return InteractionResultHolder.success(ring);
            }
            return InteractionResultHolder.pass(ring);
        }
        return InteractionResultHolder.sidedSuccess(ring, true);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        ResourceLocation heroId = getStoredHeroId(stack);
        if (heroId != null) {
            Hero hero = HeroRegistry.get(heroId);
            Component name = hero != null ? Component.translatable(hero.getName()) : Component.literal(heroId.toString());
            tooltip.add(Component.translatable("tooltip.suitDrive.stored").append(" ").append(name).withStyle(ChatFormatting.GOLD));
        } else if (hasStoredSuit(stack)) {
            tooltip.add(Component.literal("Stored Armor Set Ready").withStyle(ChatFormatting.GOLD));
        } else {
            tooltip.add(Component.translatable("tooltip.suitDrive.empty").withStyle(ChatFormatting.GRAY));
        }
        tooltip.add(Component.literal("Right-Click: Deploy / Swap Suit").withStyle(ChatFormatting.DARK_GRAY));
    }
}

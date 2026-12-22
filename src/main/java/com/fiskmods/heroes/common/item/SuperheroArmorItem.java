package com.fiskmods.heroes.common.item;

import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraft.client.gui.screens.Screen;
import com.fiskmods.heroes.common.augment.Augments;
import com.fiskmods.heroes.common.hero.SuitWeapons;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroRegistry;
import com.fiskmods.heroes.common.hero.Power;
import com.fiskmods.heroes.common.hero.PowerRegistry;
import com.fiskmods.heroes.pack.HeroPackLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

public class SuperheroArmorItem extends ArmorItem {
    public static final String TAG_HERO = "Hero";

    public SuperheroArmorItem(ArmorItem.Type type, Properties properties) {
        super(FiskArmorMaterial.INSTANCE, type, properties);
    }

    public static ItemStack createSuitPiece(Hero hero, EquipmentSlot slot) {
        ItemStack stack = switch (slot) {
            case HEAD -> new ItemStack(ModItems.SUPERHERO_HELMET.get());
            case CHEST -> new ItemStack(ModItems.SUPERHERO_CHESTPLATE.get());
            case LEGS -> new ItemStack(ModItems.SUPERHERO_LEGGINGS.get());
            case FEET -> new ItemStack(ModItems.SUPERHERO_BOOTS.get());
            default -> ItemStack.EMPTY;
        };
        if (!stack.isEmpty() && hero != null) {
            setHero(stack, hero.getId());
        }
        return stack;
    }

    public static void setHero(ItemStack stack, ResourceLocation heroId) {
        stack.getOrCreateTag().putString(TAG_HERO, heroId.toString());
    }

    @Nullable
    public static Hero getHero(ItemStack stack) {
        if (stack.isEmpty() || !(stack.getItem() instanceof SuperheroArmorItem)) {
            return null;
        }
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.contains(TAG_HERO)) {
            return null;
        }
        ResourceLocation rl = ResourceLocation.tryParse(tag.getString(TAG_HERO));
        return rl != null ? HeroRegistry.get(rl) : null;
    }

    @Override
    public Component getName(ItemStack stack) {
        Hero hero = getHero(stack);
        if (hero != null) {
            String pieceKey = hero.getPieceKey(this.type.getSlot());
            Component heroName = Component.translatable(hero.getName());
            if (pieceKey != null && !pieceKey.isEmpty()) {
                return Component.empty().append(heroName).append(" ").append(Component.translatable(pieceKey));
            }
            return heroName;
        }
        return super.getName(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        Hero hero = getHero(stack);
        if (hero == null) return;

        // Original: the variant's name under the suit's
        if (hero.getVariantName() != null) {
            tooltip.add(Component.translatable(hero.getVariantName())
                    .withStyle(hero.isVanity() ? ChatFormatting.YELLOW : ChatFormatting.DARK_AQUA));
        }
        tooltip.add(Component.translatable("tooltip.fiskheroes.tier", hero.getTier()).withStyle(ChatFormatting.GOLD));
        if (hero.getVersion() != null) {
            tooltip.add(Component.translatable(hero.getVersion()).withStyle(ChatFormatting.GRAY));
        }
        if (!hero.getPowers().isEmpty()) {
            tooltip.add(Component.translatable("tooltip.fiskheroes.powers").withStyle(ChatFormatting.DARK_AQUA));
            for (ResourceLocation powerId : hero.getPowers()) {
                Power p = PowerRegistry.get(powerId);
                Component pName = p != null ? Component.translatable(p.getName()) : Component.literal(powerId.toString());
                tooltip.add(Component.literal(" - ").append(pName).withStyle(ChatFormatting.AQUA));
            }
        }
        // Original: an upgraded core piece says so while Ctrl is held
        int upgrades = Augments.upgrades(stack);
        if (upgrades != 0 && Augments.isCore(stack)) {
            if (FMLEnvironment.dist.isClient() && Screen.hasControlDown()) {
                tooltip.add(Component.translatable(Augments.isMaxed(Augments.of(hero), upgrades)
                        ? "tooltip.suit.augmented.max" : "tooltip.suit.augmented")
                        .withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC));
            } else {
                tooltip.add(Component.translatable("tooltip.suit.augmentInfo")
                        .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
            }
        }
        // The weapons stored in this piece (the chestplate carries them)
        if (getEquipmentSlot() == EquipmentSlot.CHEST && !hero.getWeapons().isEmpty()) {
            tooltip.add(Component.translatable("tooltip.suit.equipment"));
            for (ItemStack weapon : SuitWeapons.get(stack, hero)) {
                if (!weapon.isEmpty()) {
                    tooltip.add(weapon.getHoverName().copy().withStyle(ChatFormatting.DARK_GREEN));
                }
            }
        }
    }

    @Override
    public boolean isDamageable(ItemStack stack) {
        return false;
    }

    @Override
    public @Nullable String getArmorTexture(ItemStack stack, Entity entity, EquipmentSlot slot, String type) {
        // Vanilla's HumanoidArmorLayer uses 64x32 armor UVs; FiskHeroes suits use 64x64 textures
        // rendered cleanly by HeroArmorLayer, so return a 100% transparent texture here.
        return "fiskheroes:textures/heroes/empty_armor.png";
    }

    public static ResourceLocation resolveFallbackHeroTexture(@Nullable Hero hero, EquipmentSlot slot) {
        if (hero != null) {
            String ns = hero.getId().getNamespace();
            String slug = hero.getId().getPath();
            String layerSuffix = slot == EquipmentSlot.LEGS ? "_layer2.png" : "_layer1.png";
            String[] candidates = new String[]{
                    "assets/" + ns + "/textures/heroes/" + slug + layerSuffix,
                    "assets/" + ns + "/textures/heroes/" + slug + "_suit.png",
                    "assets/" + ns + "/textures/heroes/" + slug + (slot == EquipmentSlot.LEGS ? "_pants.png" : slot == EquipmentSlot.FEET ? "_boots.png" : "_chest.png"),
                    "assets/" + ns + "/textures/heroes/" + slug + (slot == EquipmentSlot.LEGS ? "_pants.png" : "_jacket.png"),
                    "assets/" + ns + "/textures/heroes/" + slug + "_coat.png"
            };
            for (String candidate : candidates) {
                if (HeroPackLoader.hasHeroTexture(candidate)) {
                    int secondSlash = candidate.indexOf('/', "assets/".length());
                    return new ResourceLocation(
                            candidate.substring("assets/".length(), secondSlash),
                            candidate.substring(secondSlash + 1)
                    );
                }
            }
        }
        return new ResourceLocation("fiskheroes", slot == EquipmentSlot.LEGS
                ? "textures/heroes/captain_america_layer2.png"
                : "textures/heroes/captain_america_layer1.png");
    }
}

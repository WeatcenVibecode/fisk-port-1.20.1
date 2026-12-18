package com.fiskmods.heroes.common.hero;

import com.fiskmods.heroes.common.data.HeroEntityProxy;
import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.data.LivingEntityBridge;
import com.fiskmods.heroes.common.item.SuperheroArmorItem;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class HeroHelper {
    private HeroHelper() {}

    @Nullable
    public static Hero getHero(@Nullable LivingEntity entity) {
        if (entity == null) return null;
        if (entity instanceof Player player && player.getInventory() == null) {
            return null;
        }

        try {
            Hero candidate = null;
            for (EquipmentSlot slot : List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)) {
                ItemStack stack = entity.getItemBySlot(slot);
                if (stack == null || stack.isEmpty()) continue;
                Hero h = SuperheroArmorItem.getHero(stack);
                if (h != null) {
                    candidate = h;
                    break;
                }
            }
            if (candidate == null) return null;

            List<EquipmentSlot> required = candidate.getRequiredSlots();
            if (required.isEmpty()) return null;

            for (EquipmentSlot slot : required) {
                ItemStack stack = entity.getItemBySlot(slot);
                if (stack == null || stack.isEmpty()) {
                    return null;
                }
                Hero worn = SuperheroArmorItem.getHero(stack);
                if (worn == null || !worn.getId().equals(candidate.getId())) {
                    return null;
                }
            }
            return candidate;
        } catch (NullPointerException e) {
            // Entity subclass fields (e.g. Mob.armorItems / Player.inventory) may not be initialized yet during Entity.<init>
            return null;
        }
    }

    public static HeroEntityProxy createProxy(LivingEntity entity, IHeroData data) {
        return new HeroEntityProxy(new LivingEntityBridge(entity, data));
    }

    public static List<ModifierEntry> getActiveModifiers(Hero hero, @Nullable HeroEntityProxy proxy) {
        if (hero == null) return Collections.emptyList();
        List<ModifierEntry> result = new ArrayList<>();
        for (ResourceLocation powerId : hero.getPowers()) {
            Power power = PowerRegistry.get(powerId);
            if (power == null) continue;
            for (ModifierEntry entry : power.getModifiers()) {
                if (hero.isModifierEnabled(proxy, entry)) {
                    result.add(entry);
                }
            }
        }
        return result;
    }
}

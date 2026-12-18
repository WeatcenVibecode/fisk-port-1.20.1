package com.fiskmods.heroes.common.hero.modifier;

import com.fiskmods.heroes.common.block.BlocksItemsModule;
import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.fiskmods.heroes.common.hero.modifier.combat.CombatHelper;
import com.google.gson.JsonObject;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import javax.annotation.Nullable;

/**
 * {@code fiskheroes:eternium_weakness} — Detects nearby Eternium blocks or items
 * and inflicts weakness, slowness, and mining fatigue.
 */
public class EterniumWeaknessModifier implements IHeroModifier {
    public static final String KEY_WEAK = "fiskheroes:eternium_weakness";
    public static final String KEY_TIMER = "fiskheroes:eternium_weakness_timer";

    private static final ResourceLocation ID = new ResourceLocation("fiskheroes", "eternium_weakness");

    @Override
    public ResourceLocation getId() {
        return ID;
    }

    @Override
    public void tick(@Nullable LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data) {
        if (data == null || entity == null || entity.level().isClientSide()) {
            return;
        }
        JsonObject cfg = entry != null ? entry.getConfig() : null;
        double radius = CombatHelper.getDouble(cfg, "radius", 3.0);
        int duration = Math.max(1, CombatHelper.getInt(cfg, "duration", 120));

        boolean exposed = false;
        if (entity.tickCount % 5 == 0) {
            exposed = hasNearbyEterniumBlock(entity.level(), entity.blockPosition(), radius)
                    || hasNearbyEterniumItem(entity, radius);
        } else if (data.getInt(KEY_TIMER) > 0 && hasEterniumInInventory(entity)) {
            exposed = true;
        }

        if (exposed) {
            boolean wasWeak = data.getBoolean(KEY_WEAK);
            data.set(KEY_WEAK, true, !wasWeak);
            data.set(KEY_TIMER, duration, false);
            entity.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 40, 1, true, true));
            entity.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 1, true, true));
            entity.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 40, 1, true, true));
            if (!wasWeak) {
                CombatHelper.playConfiguredSound(entity, cfg, "INFLICT", 0.9f, 1.0f);
            }
        } else {
            int remaining = data.getInt(KEY_TIMER);
            if (remaining > 0) {
                remaining--;
                data.set(KEY_TIMER, remaining, false);
                if (remaining == 0) {
                    data.set(KEY_WEAK, false, true);
                }
            }
        }
    }

    private static boolean hasNearbyEterniumBlock(Level level, BlockPos center, double radius) {
        int r = Mth.ceil(radius);
        double rSq = radius * radius;
        for (int dx = -r; dx <= r; dx++) {
            for (int dy = -r; dy <= r; dy++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (dx * dx + dy * dy + dz * dz > rSq) continue;
                    BlockState state = level.getBlockState(center.offset(dx, dy, dz));
                    if (state.is(BlocksItemsModule.ETERNIUM_ORE.get())
                            || state.is(BlocksItemsModule.DEEPSLATE_ETERNIUM_ORE.get())
                            || state.is(BlocksItemsModule.ETERNIUM_BLOCK.get())
                            || state.is(BlocksItemsModule.SUPERCHARGED_ETERNIUM.get())) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static boolean hasNearbyEterniumItem(LivingEntity entity, double radius) {
        if (hasEterniumInInventory(entity)) {
            return true;
        }
        AABB box = entity.getBoundingBox().inflate(radius);
        for (LivingEntity nearby : entity.level().getEntitiesOfClass(LivingEntity.class, box)) {
            if (nearby != entity && hasEterniumInInventory(nearby)) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasEterniumInInventory(LivingEntity entity) {
        if (isEterniumItem(entity.getMainHandItem()) || isEterniumItem(entity.getOffhandItem())) {
            return true;
        }
        if (entity instanceof Player player) {
            for (ItemStack stack : player.getInventory().items) {
                if (isEterniumItem(stack)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean isEterniumItem(ItemStack stack) {
        if (stack.isEmpty()) return false;
        Item item = stack.getItem();
        return item == BlocksItemsModule.ETERNIUM_SHARD.get()
                || item == BlocksItemsModule.ETERNIUM_ORE.get().asItem()
                || item == BlocksItemsModule.DEEPSLATE_ETERNIUM_ORE.get().asItem()
                || item == BlocksItemsModule.ETERNIUM_BLOCK.get().asItem()
                || item == BlocksItemsModule.SUPERCHARGED_ETERNIUM.get().asItem();
    }
}

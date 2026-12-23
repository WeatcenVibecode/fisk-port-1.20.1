package com.fiskmods.heroes.common.data;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.level.block.state.BlockState;

public class LivingEntityBridge implements IEntityBridge {
    private final LivingEntity entity;
    private final IHeroData heroData;

    public LivingEntityBridge(LivingEntity entity, IHeroData heroData) {
        this.entity = entity;
        this.heroData = heroData;
    }

    @Override
    public net.minecraft.world.entity.LivingEntity entity() {
        return entity;
    }

    @Override
    public IHeroData getHeroData() {
        return heroData;
    }

    @Override
    public boolean isSprinting() {
        return entity.isSprinting();
    }

    @Override
    public boolean isSneaking() {
        return entity.isShiftKeyDown();
    }

    @Override
    public boolean isOnGround() {
        return entity.onGround();
    }

    @Override
    public boolean isInWater() {
        return entity.isInWater();
    }

    @Override
    public boolean isWet() {
        return entity.isInWaterOrRain();
    }

    @Override
    public boolean isPunching() {
        return entity.swinging;
    }

    @Override
    public boolean isUsingItem() {
        return entity.isUsingItem();
    }

    @Override
    public boolean isInvulnerable() {
        return entity.isInvulnerable();
    }

    @Override
    public boolean isBlocking() {
        return entity.isBlocking();
    }

    @Override
    public double getMotionY() {
        // Players move themselves: on the server only the position delta shows the real fall speed
        if (entity instanceof net.minecraft.server.level.ServerPlayer) {
            return entity.getY() - entity.yo;
        }
        return entity.getDeltaMovement().y;
    }

    @Override
    public double getX() {
        return entity.getX();
    }

    @Override
    public double getY() {
        return entity.getY();
    }

    @Override
    public double getZ() {
        return entity.getZ();
    }

    @Override
    public boolean isBlockSolidAt(int x, int y, int z) {
        BlockPos pos = new BlockPos(x, y, z);
        BlockState state = entity.level().getBlockState(pos);
        return !state.isAir() && state.blocksMotion();
    }

    @Override
    public boolean hasStatusEffect(String effectId) {
        if (effectId == null || effectId.isEmpty()) return false;
        ResourceLocation rl = ResourceLocation.tryParse(effectId);
        if (rl == null) return false;
        MobEffect effect = BuiltInRegistries.MOB_EFFECT.get(rl);
        return effect != null && entity.hasEffect(effect);
    }

    @Override
    public void playSound(String soundId, float volume, float pitch) {
        com.fiskmods.heroes.common.sound.FiskSoundEvents.play(entity, soundId, volume, pitch);
    }

    private ItemStack held() {
        return entity.getItemInHand(InteractionHand.MAIN_HAND);
    }

    @Override
    public String getHeldItemName() {
        ItemStack stack = held();
        if (stack.isEmpty()) return "";
        // Every FiskTag weapon is the one item "fisktag:weapon" to the scripts, as in the original
        if (stack.getItem() instanceof com.fiskmods.fisktag.FiskTagWeaponItem) return "fisktag:weapon";
        ResourceLocation key = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return key != null ? key.toString() : "";
    }

    @Override
    public boolean isHeldItemEmpty() {
        return held().isEmpty();
    }

    @Override
    public boolean isHeldItemGun() {
        return isGunItem(held());
    }

    /** Crossbows and the mod's ballistic/energy guns count as "guns" for pack scripts ({@code isGun()}). */
    public static boolean isGunItem(ItemStack stack) {
        return stack.getItem() instanceof CrossbowItem
                || stack.getItem() instanceof com.fiskmods.heroes.common.item.weapons.BallisticGunItem
                || stack.getItem() instanceof com.fiskmods.heroes.common.item.weapons.AbstractEnergyGunItem;
    }

    @Override
    public boolean isHeldItemWeapon() {
        ItemStack stack = held();
        return stack.getItem() instanceof SwordItem
                || stack.getItem() instanceof BowItem
                || isGunItem(stack)
                || stack.getItem() instanceof TridentItem;
    }

    @Override
    public boolean doesHeldItemNeedTwoHands() {
        return needsTwoHands(held());
    }

    /** Original {@code JSItem.isRifle}: Chronos' rifle and the two handed FiskTag weapons. */
    public static boolean isRifle(ItemStack stack) {
        return stack.getItem() instanceof com.fiskmods.heroes.common.item.weapons.ChronosRifleItem
                || stack.getItem() instanceof com.fiskmods.fisktag.FiskTagWeaponItem weapon
                && "DOUBLE".equalsIgnoreCase(weapon.getDefinition(stack).holdingPose());
    }

    /** Original {@code JSItem.doesNeedTwoHands}: a dual pair, or a rifle. */
    public static boolean needsTwoHands(ItemStack stack) {
        return stack.hasTag() && stack.getTag().getBoolean("Dual") || isRifle(stack);
    }

    @Override
    public boolean getHeldItemNbtBoolean(String key) {
        CompoundTag tag = held().getTag();
        return tag != null && tag.getBoolean(key);
    }

    @Override
    public int getHeldItemNbtInt(String key) {
        CompoundTag tag = held().getTag();
        return tag != null ? tag.getInt(key) : 0;
    }

    @Override
    public String getHeldItemNbtString(String key) {
        CompoundTag tag = held().getTag();
        return tag != null ? tag.getString(key) : "";
    }
}

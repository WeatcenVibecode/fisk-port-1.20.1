package com.fiskmods.heroes.common.data;

public interface IEntityBridge {
    IHeroData getHeroData();

    /** The wearer, if there is one behind the proxy. */
    @javax.annotation.Nullable
    default net.minecraft.world.entity.LivingEntity entity() {
        return null;
    }

    boolean isSprinting();

    boolean isSneaking();

    boolean isOnGround();

    boolean isInWater();

    boolean isWet();

    boolean isPunching();

    boolean isUsingItem();

    double getMotionY();

    default boolean isInvulnerable() {
        return false;
    }

    default boolean isBlocking() {
        return false;
    }

    double getX();

    double getY();

    double getZ();

    boolean isBlockSolidAt(int x, int y, int z);

    boolean hasStatusEffect(String effectId);

    void playSound(String soundId, float volume, float pitch);

    String getHeldItemName();

    boolean isHeldItemEmpty();

    boolean isHeldItemGun();

    boolean isHeldItemWeapon();

    boolean doesHeldItemNeedTwoHands();

    boolean getHeldItemNbtBoolean(String key);

    int getHeldItemNbtInt(String key);

    String getHeldItemNbtString(String key);
}

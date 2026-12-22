package com.fiskmods.heroes.common.data;

import net.minecraft.util.Mth;

public class HeroEntityProxy {
    private final IEntityBridge bridge;

    public HeroEntityProxy(IEntityBridge bridge) {
        this.bridge = bridge;
    }

    public IEntityBridge getBridge() {
        return bridge;
    }

    public Object getData(String key) {
        return bridge.getHeroData().getForScript(key);
    }

    public boolean isSprinting() {
        return bridge.isSprinting();
    }

    public boolean isAlive() {
        return bridge.entity() == null || bridge.entity().isAlive();
    }

    public boolean isSneaking() {
        return bridge.isSneaking();
    }

    public boolean isOnGround() {
        return bridge.isOnGround();
    }

    public boolean isInWater() {
        return bridge.isInWater();
    }

    public boolean isWet() {
        return bridge.isWet();
    }

    public boolean isPunching() {
        return bridge.isPunching();
    }

    public boolean isInvulnerable() {
        return bridge.isInvulnerable();
    }

    public boolean isBlocking() {
        return bridge.isBlocking();
    }

    public boolean isBookPlayer() {
        return false;
    }

    public double motionY() {
        return bridge.getMotionY();
    }

    public boolean hasStatusEffect(String effectId) {
        return bridge.hasStatusEffect(effectId);
    }

    public void playSound(String soundId, double volume, double pitch) {
        bridge.playSound(soundId, (float) volume, (float) pitch);
    }

    public HeroEntityProxy as(String type) {
        return this;
    }

    public boolean isUsingItem() {
        return bridge.isUsingItem();
    }

    public Vec3Proxy pos() {
        return new Vec3Proxy(bridge.getX(), bridge.getY(), bridge.getZ());
    }

    public WorldProxy world() {
        return new WorldProxy(bridge);
    }

    public ItemStackProxy getHeldItem() {
        return new ItemStackProxy(bridge);
    }

    public static class Vec3Proxy {
        public final double x;
        public final double y;
        public final double z;

        public Vec3Proxy(double x, double y, double z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }

        public Vec3Proxy add(double dx, double dy, double dz) {
            return new Vec3Proxy(x + dx, y + dy, z + dz);
        }

        public int blockX() {
            return Mth.floor(x);
        }

        public int blockY() {
            return Mth.floor(y);
        }

        public int blockZ() {
            return Mth.floor(z);
        }
    }

    public static class WorldProxy {
        private final IEntityBridge bridge;

        public WorldProxy(IEntityBridge bridge) {
            this.bridge = bridge;
        }

        public BlockProxy blockAt(Vec3Proxy pos) {
            if (pos == null) return new BlockProxy(false);
            return new BlockProxy(bridge.isBlockSolidAt(pos.blockX(), pos.blockY(), pos.blockZ()));
        }

        public BlockProxy blockAt(int x, int y, int z) {
            return new BlockProxy(bridge.isBlockSolidAt(x, y, z));
        }
    }

    public static class BlockProxy {
        private final boolean solid;

        public BlockProxy(boolean solid) {
            this.solid = solid;
        }

        public boolean isSolid() {
            return solid;
        }
    }

    public static class ItemStackProxy {
        private final IEntityBridge bridge;

        public ItemStackProxy(IEntityBridge bridge) {
            this.bridge = bridge;
        }

        public String name() {
            return bridge.getHeldItemName();
        }

        public boolean isEmpty() {
            return bridge.isHeldItemEmpty();
        }

        public boolean isGun() {
            return bridge.isHeldItemGun();
        }

        public boolean isWeapon() {
            return bridge.isHeldItemWeapon();
        }

        public boolean doesNeedTwoHands() {
            return bridge.doesHeldItemNeedTwoHands();
        }

        public NbtProxy nbt() {
            return new NbtProxy(bridge);
        }
    }

    public static class NbtProxy {
        private final IEntityBridge bridge;

        public NbtProxy(IEntityBridge bridge) {
            this.bridge = bridge;
        }

        public boolean getBoolean(String key) {
            return bridge.getHeldItemNbtBoolean(key);
        }

        public int getInteger(String key) {
            return bridge.getHeldItemNbtInt(key);
        }

        public int getInt(String key) {
            return bridge.getHeldItemNbtInt(key);
        }

        public String getString(String key) {
            return bridge.getHeldItemNbtString(key);
        }
    }
}

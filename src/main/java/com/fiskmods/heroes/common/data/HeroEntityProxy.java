package com.fiskmods.heroes.common.data;


public class HeroEntityProxy extends ScriptEntity {
    private final IEntityBridge bridge;

    public HeroEntityProxy(IEntityBridge bridge) {
        this.bridge = bridge;
    }

    @Override
    public net.minecraft.world.entity.LivingEntity raw() {
        return bridge.entity();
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

    public boolean isUsingItem() {
        return bridge.isUsingItem();
    }

    @Override
    public ScriptVector pos() {
        return new ScriptVector(bridge.getX(), bridge.getY(), bridge.getZ());
    }

    public WorldProxy world() {
        return new WorldProxy(bridge);
    }

    public ItemStackProxy getHeldItem() {
        return new ItemStackProxy(bridge);
    }

    public static class WorldProxy {
        private final IEntityBridge bridge;

        public WorldProxy(IEntityBridge bridge) {
            this.bridge = bridge;
        }

        @javax.annotation.Nullable
        private net.minecraft.world.level.Level level() {
            return bridge.entity() == null ? null : bridge.entity().level();
        }

        /** Another entity, as scripts see the one they are asked about. */
        private static final ScriptEntity NOBODY = new ScriptEntity() {
            @Override
            public net.minecraft.world.entity.LivingEntity raw() {
                return null;
            }

            @Override
            public Object getData(String key) {
                return 0;
            }
        };

        private static HeroEntityProxy view(net.minecraft.world.entity.LivingEntity entity) {
            return com.fiskmods.heroes.common.hero.HeroHelper.createProxy(entity,
                    HeroDataProvider.get(entity).orElseGet(HeroDataImpl::new));
        }

        /** Never null, as the original's {@code JSEntity.NULL}: an unknown id gives a view of nothing. */
        public ScriptEntity getEntityById(int id) {
            return level() != null && level().getEntity(id) instanceof net.minecraft.world.entity.LivingEntity living
                    ? view(living) : NOBODY;
        }

        public HeroEntityProxy[] getEntitiesInRangeOf(ScriptVector at, double radius) {
            if (level() == null || at == null) {
                return new HeroEntityProxy[0];
            }
            var centre = new net.minecraft.world.phys.Vec3(at.x(), at.y(), at.z());
            var box = new net.minecraft.world.phys.AABB(centre, centre).inflate(radius);
            return level().getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, box,
                            e -> e.isAlive() && e.position().distanceToSqr(centre) <= radius * radius)
                    .stream().map(WorldProxy::view).toArray(HeroEntityProxy[]::new);
        }

        public boolean isDaytime() { return level() != null && level().isDay(); }
        public boolean isRaining() { return level() != null && level().isRaining(); }
        public boolean isThundering() { return level() != null && level().isThundering(); }

        /** 1.7.10 numbering: overworld 0, nether -1, end 1. */
        public int getDimension() {
            if (level() == null) return 0;
            return level().dimension() == net.minecraft.world.level.Level.NETHER ? -1
                    : level().dimension() == net.minecraft.world.level.Level.END ? 1 : 0;
        }

        public String getBlock(int x, int y, int z) {
            return level() == null ? "minecraft:air" : net.minecraft.core.registries.BuiltInRegistries.BLOCK
                    .getKey(level().getBlockState(new net.minecraft.core.BlockPos(x, y, z)).getBlock()).toString();
        }

        public String getBlock(ScriptVector pos) {
            return getBlock(pos.blockX(), pos.blockY(), pos.blockZ());
        }

        public BlockProxy blockAt(ScriptVector pos) {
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

    public static class ItemStackProxy extends ScriptStack {
        private final IEntityBridge bridge;

        public ItemStackProxy(IEntityBridge bridge) {
            super((net.minecraft.world.item.ItemStack) null); // read from the wearer when asked
            this.bridge = bridge;
        }

        @Override
        protected net.minecraft.world.item.ItemStack stack() {
            return bridge.entity() == null ? net.minecraft.world.item.ItemStack.EMPTY : bridge.entity().getMainHandItem();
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

        @Override
        public NbtProxy nbt() {
            return new NbtProxy(bridge);
        }
    }

    public static class NbtProxy extends ScriptNbt {
        private final IEntityBridge bridge;

        public NbtProxy(IEntityBridge bridge) {
            super(null);
            this.bridge = bridge;
        }

        @Override
        protected net.minecraft.nbt.CompoundTag tag() {
            var entity = bridge.entity();
            var tag = entity == null ? null : entity.getMainHandItem().getTag();
            return tag != null ? tag : new net.minecraft.nbt.CompoundTag();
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

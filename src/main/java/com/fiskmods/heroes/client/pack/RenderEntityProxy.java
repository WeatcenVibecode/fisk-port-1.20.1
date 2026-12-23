package com.fiskmods.heroes.client.pack;

import com.fiskmods.heroes.common.data.HeroEntityProxy;

/**
 * Extended entity proxy passed to Rhino renderer JS callbacks ({@code setTexture}, {@code render},
 * {@code setCondition}, {@code animation.setData}, etc.).
 */
public class RenderEntityProxy extends com.fiskmods.heroes.common.data.ScriptEntity {
    private final HeroEntityProxy heroProxy;
    private net.minecraft.world.entity.LivingEntity wearer;
    private final String suitName;
    private final float partialTick;
    private final float tickCount;
    private final float rotPitch;
    private final double motionSpeed;
    private final float punchTimer;
    private final boolean display;
    private final String displayType;
    private final boolean displayStatic;
    private final boolean wearingFullSuit;
    private final boolean heldRifle;
    private final int tentacleIndex;
    private final float tentacleGrabTimer;
    private final float tentacleStrikeTimer;

    public RenderEntityProxy(HeroEntityProxy heroProxy, String suitName) {
        this(heroProxy, suitName, 0.0f, 0.0f, 0.0f, 0.0, 0.0f, false, "NONE", false, true, false, 0, 0.0f, 0.0f);
    }

    public RenderEntityProxy(
            HeroEntityProxy heroProxy,
            String suitName,
            float partialTick,
            float tickCount,
            float rotPitch,
            double motionSpeed,
            float punchTimer,
            boolean display,
            String displayType,
            boolean displayStatic,
            boolean wearingFullSuit,
            boolean heldRifle,
            int tentacleIndex,
            float tentacleGrabTimer,
            float tentacleStrikeTimer
    ) {
        this.heroProxy = heroProxy;
        this.suitName = suitName;
        this.partialTick = partialTick;
        this.tickCount = tickCount;
        this.rotPitch = rotPitch;
        this.motionSpeed = motionSpeed;
        this.punchTimer = punchTimer;
        this.display = display;
        this.displayType = displayType;
        this.displayStatic = displayStatic;
        this.wearingFullSuit = wearingFullSuit;
        this.heldRifle = heldRifle;
        this.tentacleIndex = tentacleIndex;
        this.tentacleGrabTimer = tentacleGrabTimer;
        this.tentacleStrikeTimer = tentacleStrikeTimer;
    }

    /** Copy of this proxy that additionally describes one suit tentacle (see {@code entity.as("TENTACLE")}). */
    public RenderEntityProxy withTentacle(int index, float grabTimer, float strikeTimer) {
        RenderEntityProxy copy = new RenderEntityProxy(heroProxy, suitName, partialTick, tickCount, rotPitch, motionSpeed, punchTimer,
                display, displayType, displayStatic, wearingFullSuit, heldRifle, index, grabTimer, strikeTimer);
        copy.wearer = wearer;
        return copy;
    }

    /** The rendered entity, for client-side physics (cape); {@code null} for displays. */
    public net.minecraft.world.entity.LivingEntity wearer() {
        return wearer;
    }

    public void attachWearer(net.minecraft.world.entity.LivingEntity entity) {
        this.wearer = entity;
    }

    @Override
    public net.minecraft.world.entity.LivingEntity raw() {
        return wearer != null ? wearer : heroProxy.raw();
    }

    @Override
    protected float partial() {
        return partialTick;
    }

    @Override
    public com.fiskmods.heroes.common.data.ScriptVector pos() { return heroProxy.pos(); }
    public HeroEntityProxy.WorldProxy world() { return heroProxy.world(); }
    public boolean hasStatusEffect(String effectId) { return heroProxy.hasStatusEffect(effectId); }
    public void playSound(String soundId, double volume, double pitch) { heroProxy.playSound(soundId, volume, pitch); }

    public float partialTicks() {
        return partialTick;
    }

    public Object getData(String key) {
        return heroProxy.getData(key);
    }

    public double getInterpolatedData(String key) {
        Object val = heroProxy.getData(key);
        if (val instanceof Number n) return n.doubleValue();
        if (val instanceof Boolean b) return b ? 1.0 : 0.0;
        return 0.0;
    }

    public boolean isSprinting() { return heroProxy.isSprinting(); }
    public boolean isAlive() { return heroProxy.isAlive(); }
    public TeamProxy team() {
        var team = wearer != null ? wearer.getTeam() : null;
        return new TeamProxy(team != null ? team.getName() : "");
    }

    /** The scoreboard team, as scripts see it ({@code entity.team().name()}). */
    public static final class TeamProxy {
        private final String name;

        TeamProxy(String name) { this.name = name; }

        public String name() { return name; }
    }

    public boolean isSneaking() { return heroProxy.isSneaking(); }
    public boolean isOnGround() { return heroProxy.isOnGround(); }
    public boolean isInWater() { return heroProxy.isInWater(); }
    public boolean isWet() { return heroProxy.isWet(); }
    public boolean isPunching() { return heroProxy.isPunching(); }
    public boolean isUsingItem() { return heroProxy.isUsingItem(); }
    public boolean isBookPlayer() { return heroProxy.isBookPlayer(); }
    public boolean isInvulnerable() { return heroProxy.isInvulnerable(); }
    public boolean isBlocking() { return wearer != null && wearer.isBlocking(); }
    public boolean isWearingFullSuit() { return wearingFullSuit; }
    public float rotPitch() { return rotPitch; }
    public double getPunchTimerInterpolated() { return punchTimer; }

    public double loop(double period) {
        if (period <= 0.0) return 0.0;
        return (tickCount + partialTick) / period % 1.0; // original loopClient: the phase from 0 to 1
    }

    public double ticksExisted() {
        return tickCount + partialTick;
    }

    /** As long as the interpolated speed, along the way the entity moves. */
    @Override
    public com.fiskmods.heroes.common.data.ScriptVector motionInterpolated() {
        var way = motion().normalized();
        return way.length() == 0 ? new com.fiskmods.heroes.common.data.ScriptVector(motionSpeed, 0, 0)
                : way.multiply(motionSpeed);
    }

    public boolean is(String type) {
        if ("DISPLAY".equalsIgnoreCase(type)) return display;
        if ("TENTACLE".equalsIgnoreCase(type)) return tentacleIndex >= 0;
        return super.is(type);
    }

    public Object as(String type) {
        if ("DISPLAY".equalsIgnoreCase(type)) {
            return new DisplayView(displayType, displayStatic);
        }
        if ("TENTACLE".equalsIgnoreCase(type)) {
            return new TentacleView(this, tentacleIndex, tentacleGrabTimer, tentacleStrikeTimer);
        }
        return this;
    }

    /** Suit previews have no entity to take the pieces from: they show the suit they stand for. */
    @Override
    public com.fiskmods.heroes.common.data.ScriptStack getEquipmentInSlot(int slot) {
        return raw() != null ? super.getEquipmentInSlot(slot) : new com.fiskmods.heroes.common.data.ScriptStack(
                net.minecraft.world.item.ItemStack.EMPTY, slot > 0 ? suitName : null);
    }

    public HeldItemView getHeldItem() {
        return new HeldItemView(heroProxy.getHeldItem(), heldRifle);
    }

    public static final class DisplayView {
        private final String displayType;
        private final boolean staticFlag;
        public DisplayView(String displayType, boolean staticFlag) {
            this.displayType = displayType;
            this.staticFlag = staticFlag;
        }
        public String getDisplayType() { return displayType; }
        public boolean isStatic() { return staticFlag; }
        public boolean isSkinShown() { return true; }
    }

    public static final class TentacleView {
        private final RenderEntityProxy caster;
        private final int index;
        private final float grabTimer;
        private final float strikeTimer;
        public TentacleView(RenderEntityProxy caster, int index, float grabTimer, float strikeTimer) {
            this.caster = caster;
            this.index = index;
            this.grabTimer = grabTimer;
            this.strikeTimer = strikeTimer;
        }
        public RenderEntityProxy getCaster() { return caster; }
        public int getIndex() { return index; }
        public float getGrabTimer() { return grabTimer; }
        public float getStrikeTimer() { return strikeTimer; }
    }

    public static final class HeldItemView extends com.fiskmods.heroes.common.data.ScriptStack {
        private final HeroEntityProxy.ItemStackProxy delegate;
        private final boolean rifle;
        public HeldItemView(HeroEntityProxy.ItemStackProxy delegate, boolean rifle) {
            super((net.minecraft.world.item.ItemStack) null); // read from the wearer when asked
            this.delegate = delegate;
            this.rifle = rifle;
        }
        public String name() { return delegate.name(); }
        public boolean isEmpty() { return delegate.isEmpty(); }
        public boolean isGun() { return delegate.isGun(); }
        public boolean isWeapon() { return delegate.isWeapon(); }
        public boolean doesNeedTwoHands() { return delegate.doesNeedTwoHands(); }
        public boolean isRifle() { return rifle; }
        @Override
        public HeroEntityProxy.NbtProxy nbt() { return delegate.nbt(); }
        @Override
        public String displayName() { return delegate.displayName(); }
        @Override
        public int stackSize() { return delegate.stackSize(); }
        @Override
        public int damage() { return delegate.damage(); }
        @Override
        public int maxDamage() { return delegate.maxDamage(); }
        @Override
        public boolean isEnchanted() { return delegate.isEnchanted(); }
        @Override
        public int getEnchantmentLevel(Object id) { return delegate.getEnchantmentLevel(id); }
    }
}

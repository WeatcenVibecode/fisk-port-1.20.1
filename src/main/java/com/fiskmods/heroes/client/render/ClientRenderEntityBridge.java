package com.fiskmods.heroes.client.render;

import com.fiskmods.fsk.FskEvalContext;
import com.fiskmods.heroes.client.pack.RenderEntityProxy;
import com.fiskmods.heroes.common.data.HeroEntityProxy;
import com.fiskmods.heroes.common.data.IEntityBridge;
import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroHelper;
import com.fiskmods.heroes.common.item.SuperheroArmorItem;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.phys.Vec3;

/**
 * Bridges a live Minecraft 1.20.1 {@link LivingEntity} to {@link IEntityBridge}, {@link RenderEntityProxy},
 * and {@link FskEvalContext} for client rendering and {@code .fsk} pose evaluation.
 */
public final class ClientRenderEntityBridge implements IEntityBridge {
    private final LivingEntity entity;
    private final IHeroData data;

    public ClientRenderEntityBridge(LivingEntity entity, IHeroData data) {
        this.entity = entity;
        this.data = data;
    }

    public static RenderEntityProxy createRenderProxy(LivingEntity entity, IHeroData data, float partialTick) {
        ClientRenderEntityBridge bridge = new ClientRenderEntityBridge(entity, data);
        HeroEntityProxy heroProxy = new HeroEntityProxy(bridge);

        Hero hero = HeroHelper.getHero(entity);
        String suitName = hero != null ? hero.getId().toString() : "";
        float pitch = Mth.lerp(partialTick, entity.xRotO, entity.getXRot());
        float punch = entity.getAttackAnim(partialTick);

        boolean fullSuit = true;
        if (hero != null) {
            for (EquipmentSlot slot : hero.getRequiredSlots()) {
                Hero slotHero = SuperheroArmorItem.getHero(entity.getItemBySlot(slot));
                if (slotHero == null || !slotHero.getId().equals(hero.getId())) {
                    fullSuit = false;
                    break;
                }
            }
        }
        ItemStack held = entity.getMainHandItem();
        boolean isRifle = held.getItem() instanceof CrossbowItem;

        RenderEntityProxy proxy = new RenderEntityProxy(
                heroProxy,
                suitName,
                partialTick,
                entity.tickCount,
                pitch,
                new Vec3(entity.getX() - entity.xo, entity.getY() - entity.yo, entity.getZ() - entity.zo).length(),
                punch,
                false,
                "NONE",
                false,
                fullSuit,
                isRifle,
                -1,
                0.0f,
                0.0f
        );
        proxy.attachWearer(entity);
        return proxy;
    }

    public static void populateFskContext(
            FskEvalContext ctx,
            LivingEntity entity,
            IHeroData data,
            float limbSwing,
            float limbSwingAmount,
            float partialTick
    ) {
        Vec3 delta = entity.getDeltaMovement();
        Vec3 look = entity.getViewVector(partialTick);
        float yaw = Mth.lerp(partialTick, entity.yRotO, entity.getYRot());
        float bodyYaw = Mth.lerp(partialTick, entity.yBodyRotO, entity.yBodyRot);
        float pitch = Mth.lerp(partialTick, entity.xRotO, entity.getXRot());

        ctx.set("motX", delta.x);
        ctx.set("motY", delta.y);
        ctx.set("motZ", delta.z);
        ctx.set("lookX", look.x);
        ctx.set("lookY", look.y);
        ctx.set("lookZ", look.z);
        ctx.set("ticks", entity.tickCount + partialTick);
        ctx.set("yaw", yaw);
        ctx.set("bodyYaw", bodyYaw);
        ctx.set("pitch", pitch);
        ctx.set("limbSwing", limbSwing);
        ctx.set("limbSwingAmount", limbSwingAmount);
        ctx.set("scale", Math.max(0.05f, data.getFloat("fiskheroes:scale") > 0 ? data.getFloat("fiskheroes:scale") : 1.0f));
    }

    @Override public IHeroData getHeroData() { return data; }
    @Override public LivingEntity entity() { return entity; }
    @Override public boolean isSprinting() { return entity.isSprinting(); }
    @Override public boolean isSneaking() { return entity.isCrouching(); }
    @Override public boolean isOnGround() { return entity.onGround(); }
    @Override public boolean isInWater() { return entity.isInWater(); }
    @Override public boolean isWet() { return entity.isInWaterOrRain(); }
    @Override public boolean isPunching() { return entity.swinging; }
    @Override public boolean isUsingItem() { return entity.isUsingItem(); }
    @Override public double getMotionY() { return entity.getDeltaMovement().y; }
    @Override public double getX() { return entity.getX(); }
    @Override public double getY() { return entity.getY(); }
    @Override public double getZ() { return entity.getZ(); }

    @Override
    public boolean isBlockSolidAt(int x, int y, int z) {
        return entity.level().getBlockState(new BlockPos(x, y, z)).isSolid();
    }

    @Override
    public boolean hasStatusEffect(String effectId) {
        ResourceLocation rl = ResourceLocation.tryParse(effectId);
        if (rl == null) return false;
        return entity.getActiveEffects().stream().anyMatch(e -> rl.equals(net.minecraftforge.registries.ForgeRegistries.MOB_EFFECTS.getKey(e.getEffect())));
    }

    @Override
    public void playSound(String soundId, float volume, float pitch) {
        // Client render bridge never plays server sounds directly
    }

    @Override
    public String getHeldItemName() {
        ResourceLocation key = net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(entity.getMainHandItem().getItem());
        return key != null ? key.toString() : "";
    }

    @Override public boolean isHeldItemEmpty() { return entity.getMainHandItem().isEmpty(); }
    @Override public boolean isHeldItemGun() { return com.fiskmods.heroes.common.data.LivingEntityBridge.isGunItem(entity.getMainHandItem()); }
    @Override public boolean isHeldItemWeapon() { return entity.getMainHandItem().getItem() instanceof SwordItem || entity.getMainHandItem().getItem() instanceof BowItem; }
    @Override public boolean doesHeldItemNeedTwoHands() { return entity.getMainHandItem().getItem() instanceof BowItem || entity.getMainHandItem().getItem() instanceof CrossbowItem; }
    @Override public boolean getHeldItemNbtBoolean(String key) { return entity.getMainHandItem().hasTag() && entity.getMainHandItem().getTag().getBoolean(key); }
    @Override public int getHeldItemNbtInt(String key) { return entity.getMainHandItem().hasTag() ? entity.getMainHandItem().getTag().getInt(key) : 0; }
    @Override public String getHeldItemNbtString(String key) { return entity.getMainHandItem().hasTag() ? entity.getMainHandItem().getTag().getString(key) : ""; }
}

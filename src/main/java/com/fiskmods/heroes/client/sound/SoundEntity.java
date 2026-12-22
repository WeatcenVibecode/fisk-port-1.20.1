package com.fiskmods.heroes.client.sound;

import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.item.SuperheroArmorItem;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** The {@code entity} of a sound event's expressions and scripts (the parts of the original {@code JSEntity} they use). */
public final class SoundEntity {
    /** Longest beam the original heat vision draws. */
    private static final double BEAM_RANGE = 64.0;

    private final Entity entity;
    /** Null for sounds on entities that are not alive, such as the tentacles. */
    private final LivingEntity living;

    SoundEntity(Entity entity) {
        this.entity = entity;
        this.living = entity instanceof LivingEntity alive ? alive : null;
    }

    public Object getData(String key) {
        if ("fiskheroes:moving".equals(key)) {
            return isMoving(entity);
        }
        if ("fiskheroes:heat_vision_length".equals(key)) {
            return beamLength(entity);
        }
        IHeroData data = living == null ? null : HeroDataProvider.get(living).orElse(null);
        return data == null ? 0 : data.getForScript(key);
    }

    public Object getInterpolatedData(String key) {
        return getData(key);
    }

    static boolean isMoving(Entity entity) {
        return entity.distanceToSqr(entity.xOld, entity.yOld, entity.zOld) > 1.0E-6;
    }

    static double beamLength(Entity entity) {
        Vec3 from = entity.getEyePosition();
        HitResult hit = entity.level().clip(new ClipContext(from, from.add(entity.getLookAngle().scale(BEAM_RANGE)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, entity));
        return hit.getLocation().distanceTo(from);
    }

    public double getHealth() {
        return living == null ? 0 : living.getHealth();
    }

    public double getMaxHealth() {
        return living == null ? 0 : living.getMaxHealth();
    }

    public boolean isSprinting() {
        return entity.isSprinting();
    }

    public boolean isSneaking() {
        return entity.isCrouching();
    }

    public boolean isOnGround() {
        return entity.onGround();
    }

    public boolean isInWater() {
        return entity.isInWater();
    }

    public boolean isUsingItem() {
        return living != null && living.isUsingItem();
    }

    public boolean isInControlPoint() {
        return false;
    }

    public boolean isWearingFullSuit() {
        Hero hero = com.fiskmods.heroes.common.hero.HeroHelper.getHero(living);
        return hero != null;
    }

    public Object as(String type) {
        return this;
    }

    /** Velocity in blocks per tick: the local player's own motion, the change of position for everyone else. */
    public Motion motion() {
        if (entity == Minecraft.getInstance().player) {
            Vec3 motion = entity.getDeltaMovement();
            return new Motion(motion.x, motion.y, motion.z);
        }
        return new Motion(entity.getX() - entity.xOld, entity.getY() - entity.yOld, entity.getZ() - entity.zOld);
    }

    public HeldItem getHeldItem() {
        return new HeldItem(living == null ? ItemStack.EMPTY : living.getMainHandItem());
    }

    public ArmorPiece getWornChestplate() {
        Hero hero = SuperheroArmorItem.getHero(living == null ? ItemStack.EMPTY : living.getItemBySlot(EquipmentSlot.CHEST));
        return new ArmorPiece(hero == null ? "" : hero.getId().toString());
    }

    public static final class Motion {
        private final double x;
        private final double y;
        private final double z;

        Motion(double x, double y, double z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }

        public double x() {
            return x;
        }

        public double y() {
            return y;
        }

        public double z() {
            return z;
        }

        public double length() {
            return Math.sqrt(x * x + y * y + z * z);
        }
    }

    public static final class HeldItem {
        private final ItemStack stack;

        HeldItem(ItemStack stack) {
            this.stack = stack;
        }

        public String name() {
            return stack.getItem() instanceof com.fiskmods.fisktag.FiskTagWeaponItem ? "fisktag:weapon"
                    : BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        }

        public boolean isEmpty() {
            return stack.isEmpty();
        }
    }

    public static final class ArmorPiece {
        private final String suit;

        ArmorPiece(String suit) {
            this.suit = suit;
        }

        public String suitType() {
            return suit;
        }
    }
}

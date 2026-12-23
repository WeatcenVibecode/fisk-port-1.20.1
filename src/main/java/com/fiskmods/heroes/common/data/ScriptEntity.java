package com.fiskmods.heroes.common.data;

import com.fiskmods.heroes.common.hero.HeroHelper;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/**
 * What the original's {@code JSEntity}, {@code JSEntityLiving} and {@code JSPlayer} offer scripts, shared by the hero
 * script and the renderer views of an entity. Without a real entity (suit previews, tests) everything reads as empty.
 */
public abstract class ScriptEntity {
    @Nullable
    public abstract LivingEntity raw();

    public abstract Object getData(String key);

    protected float partial() {
        return 1.0f;
    }

    public boolean exists() { return raw() != null; }
    public boolean isLivingEntity() { return raw() != null; }
    public boolean isPlayer() { return raw() instanceof Player; }
    public ScriptEntity asPlayer() { return this; }
    public boolean isDisplayStand() { return false; }
    public boolean isBookPlayer() { return false; }

    public String type() { return isPlayer() ? "PLAYER" : raw() != null ? "LIVING" : "ENTITY"; }

    public boolean is(String type) {
        return "ENTITY".equalsIgnoreCase(type) || "LIVING".equalsIgnoreCase(type) && raw() != null
                || "PLAYER".equalsIgnoreCase(type) && isPlayer();
    }

    public Object as(String type) { return this; }

    public double posX() { return raw() == null ? 0 : raw().getX(); }
    public double posY() { return raw() == null ? 0 : raw().getY(); }
    public double posZ() { return raw() == null ? 0 : raw().getZ(); }
    public double eyeHeight() { return raw() == null ? 0 : raw().getEyeHeight(); }
    public ScriptVector pos() { return new ScriptVector(posX(), posY(), posZ()); }
    public ScriptVector eyePos() { return new ScriptVector(posX(), posY() + eyeHeight(), posZ()); }

    public ScriptVector motion() {
        LivingEntity e = raw();
        // Position change, which is also right for other players on a client
        return e == null ? new ScriptVector(0, 0, 0) : new ScriptVector(e.getX() - e.xo, e.getY() - e.yo, e.getZ() - e.zo);
    }

    public ScriptVector motionInterpolated() { return motion(); }
    public double motionX() { return motion().x(); }
    public double motionY() { return motion().y(); }
    public double motionZ() { return motion().z(); }

    public float rotPitch() { return raw() == null ? 0 : raw().getXRot(); }
    public double rotYaw() { return raw() == null ? 0 : raw().getYRot(); }
    public double rotBodyYaw() { return raw() == null ? 0 : raw().yBodyRot; }

    public double rotBodyYawInterpolated() {
        return raw() == null ? 0 : Mth.rotLerp(partial(), raw().yBodyRotO, raw().yBodyRot);
    }

    public ScriptVector rotation() { return new ScriptVector(rotPitch(), rotYaw(), 0); }

    public ScriptVector rotationInterpolated() {
        return raw() == null ? rotation() : new ScriptVector(raw().getViewXRot(partial()), raw().getViewYRot(partial()), 0);
    }

    public ScriptVector getLookVector() {
        Vec3 look = raw() == null ? Vec3.ZERO : raw().getLookAngle();
        return new ScriptVector(look.x, look.y, look.z);
    }

    public double getPunchTimer() { return raw() == null ? 0 : raw().attackAnim; }
    public double getPunchTimerInterpolated() { return raw() == null ? 0 : raw().getAttackAnim(partial()); }
    public double ticksExisted() { return raw() == null ? 0 : raw().tickCount; }
    public double loop(double period) { return period <= 0 ? 0 : (ticksExisted() / period) % 1.0; }

    public double getHealth() { return raw() == null ? 0 : raw().getHealth(); }
    public double getMaxHealth() { return raw() == null ? 0 : raw().getMaxHealth(); }
    public double getAbsorptionAmount() { return raw() == null ? 0 : raw().getAbsorptionAmount(); }
    public int getAir() { return raw() == null ? 0 : raw().getAirSupply(); }
    public boolean isChild() { return raw() != null && raw().isBaby(); }
    public boolean isBurning() { return raw() != null && raw().isOnFire(); }
    public boolean isArthropod() { return raw() != null && raw().getMobType() == MobType.ARTHROPOD; }
    public boolean isUndead() { return raw() != null && raw().getMobType() == MobType.UNDEAD; }

    public boolean canSee(ScriptEntity other) {
        return raw() != null && other != null && other.raw() != null && raw().hasLineOfSight(other.raw());
    }

    public String getName() { return raw() == null ? "null" : raw().getName().getString(); }
    public String getUUID() { return raw() == null ? "null" : raw().getStringUUID(); }

    public String getEntityName() {
        return raw() == null ? "null" : isPlayer() ? "Player"
                : BuiltInRegistries.ENTITY_TYPE.getKey(raw().getType()).toString();
    }

    /** By the numerical ids of 1.7.10, which the vanilla effects still have. */
    public boolean hasPotionEffect(int id) {
        MobEffect effect = BuiltInRegistries.MOB_EFFECT.byId(id);
        return raw() != null && effect != null && raw().hasEffect(effect);
    }

    public Object getDataOrDefault(String key, Object fallback) {
        Object value = getData(key);
        return value != null ? value : fallback;
    }

    public Object getInterpolatedDataOrDefault(String key, Object fallback) {
        return getDataOrDefault(key, fallback);
    }

    public double getInterpolatedData(String key) {
        Object value = getData(key);
        return value instanceof Number n ? n.doubleValue() : value instanceof Boolean b && b ? 1.0 : 0.0;
    }

    // Views of other entity kinds, so that a script asking one of a plain entity gets nothing instead of an error
    public double getGrabTimer() { return 0; }
    public double getStrikeTimer() { return 0; }
    public int getIndex() { return 0; }
    public boolean isDissolving() { return false; }
    public ScriptEntity getCaster() { return this; }
    public int getMaxDuration() { return 0; }
    public java.util.List<ScriptEntity> getContainedEntities() { return java.util.List.of(); }

    public boolean isWearingFullSuit() { return HeroHelper.getHero(raw()) != null; }

    /** 0 is the held item, 1 to 4 the armour from the boots up. */
    public ScriptStack getEquipmentInSlot(int slot) {
        EquipmentSlot[] slots = {EquipmentSlot.MAINHAND, EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST,
                EquipmentSlot.HEAD};
        return new ScriptStack(raw() == null || slot < 0 || slot >= slots.length ? ItemStack.EMPTY
                : raw().getItemBySlot(slots[slot]));
    }

    public ScriptStack getWornHelmet() { return getEquipmentInSlot(4); }
    public ScriptStack getWornChestplate() { return getEquipmentInSlot(3); }
    public ScriptStack getWornLeggings() { return getEquipmentInSlot(2); }
    public ScriptStack getWornBoots() { return getEquipmentInSlot(1); }

    public boolean isCreativeMode() { return raw() instanceof Player p && p.getAbilities().instabuild; }
    public int getFoodLevel() { return raw() instanceof Player p ? p.getFoodData().getFoodLevel() : 0; }
    public float getFoodSaturation() { return raw() instanceof Player p ? p.getFoodData().getSaturationLevel() : 0; }
    public int getExperience() { return raw() instanceof Player p ? p.totalExperience : 0; }
    public int getExperienceLevel() { return raw() instanceof Player p ? p.experienceLevel : 0; }
    public boolean isInControlPoint() { return false; }

    public void addChatMessage(Object message) {
        if (raw() instanceof Player p) {
            p.sendSystemMessage(Component.literal(String.valueOf(message)));
        }
    }

    public void hurt(Object hero, String damageProfile, String deathMessage, float amount) {
        hurtByAttacker(hero, damageProfile, deathMessage, amount, null);
    }

    public void hurtByAttacker(Object hero, String damageProfile, String deathMessage, float amount,
                               @Nullable ScriptEntity attacker) {
        LivingEntity target = raw();
        if (target == null || target.level().isClientSide()) {
            return;
        }
        LivingEntity by = attacker == null ? null : attacker.raw();
        target.hurt(by != null ? target.damageSources().mobAttack(by) : target.damageSources().generic(), amount);
    }
}

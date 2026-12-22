package com.fiskmods.heroes.common.item.weapons;

import com.fiskmods.heroes.common.bullet.Bullet;
import net.minecraftforge.network.PacketDistributor;
import net.minecraft.world.phys.Vec3;
import com.fiskmods.heroes.common.network.ShotRayPacket;
import com.fiskmods.heroes.common.network.ModNetwork;
import com.fiskmods.heroes.common.hero.HeroAttribute;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import java.util.function.Consumer;

/**
 * Ballistic firearm supporting single/dual-wield NBT ("Dual"), magazine ammo, burst/single mode, and reload.
 */
public class BallisticGunItem extends Item {
    public static final String TAG_DUAL = "Dual";
    public static final String TAG_AMMO = "Ammo";
    public static final String TAG_BURST = "Burst";

    private final int magazineSize;
    private final float baseDamage;
    private final double range;
    private final int cooldownTicks;
    private final boolean supportsBurst;
    private final String dualTranslationKey;

    public BallisticGunItem(
            Properties properties,
            int magazineSize,
            float baseDamage,
            double range,
            int cooldownTicks,
            boolean supportsBurst,
            String dualTranslationKey
    ) {
        super(properties.stacksTo(1));
        this.magazineSize = magazineSize;
        this.baseDamage = baseDamage;
        this.range = range;
        this.cooldownTicks = cooldownTicks;
        this.supportsBurst = supportsBurst;
        this.dualTranslationKey = dualTranslationKey;
    }

    public static boolean isDual(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag != null && tag.getBoolean(TAG_DUAL);
    }

    public static void setDual(ItemStack stack, boolean dual) {
        stack.getOrCreateTag().putBoolean(TAG_DUAL, dual);
    }

    public int getEffectiveMaxAmmo(ItemStack stack) {
        return isDual(stack) ? magazineSize * 2 : magazineSize;
    }

    public int getAmmo(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        int max = getEffectiveMaxAmmo(stack);
        if (tag == null || !tag.contains(TAG_AMMO)) {
            return 0;
        }
        return Math.max(0, Math.min(max, tag.getInt(TAG_AMMO)));
    }

    public void setAmmo(ItemStack stack, int ammo) {
        stack.getOrCreateTag().putInt(TAG_AMMO, Math.max(0, Math.min(getEffectiveMaxAmmo(stack), ammo)));
    }

    public static boolean isBurstMode(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag != null && tag.getBoolean(TAG_BURST);
    }

    public static void setBurstMode(ItemStack stack, boolean burst) {
        stack.getOrCreateTag().putBoolean(TAG_BURST, burst);
    }

    @Override
    public Component getName(ItemStack stack) {
        if (isDual(stack)) {
            return Component.translatable(dualTranslationKey);
        }
        return super.getName(stack);
    }

    private static final String TAG_TYPE = "AmmoType";

    private static Bullet loaded(ItemStack stack) {
        return stack.hasTag() ? new Bullet(stack.getTag().getInt(TAG_TYPE)) : Bullet.DEFAULT;
    }

    private static void hit(Player player, LivingEntity target, Bullet bullet, float damage) {
        // Penetrating rounds are not a projectile to whatever is immune to those
        target.hurt(bullet.tip().has(Bullet.Modifier.PENETRATING) ? player.damageSources().playerAttack(player)
                : player.damageSources().mobProjectile(player, player), damage);
        if (bullet.tip().has(Bullet.Modifier.TUTRIDIUM)) {
            target.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                    com.fiskmods.heroes.common.bullet.TutridiumPoison.EFFECT.get(), 80));
        }
        if (bullet.tip().has(Bullet.Modifier.ETERNIUM)) {
            var hero = com.fiskmods.heroes.common.hero.HeroHelper.getHero(target);
            if (hero != null && com.fiskmods.heroes.common.hero.HeroHelper.getActiveModifiers(hero, null).stream()
                    .anyMatch(entry -> "eternium_weakness".equals(entry.getBaseId().getPath()))) {
                com.fiskmods.heroes.common.data.HeroDataProvider.get(target).ifPresent(data -> {
                    data.set("fiskheroes:eternium_weakness", true, true);
                    data.set("fiskheroes:eternium_weakness_timer", 80, false);
                });
            }
        }
    }

    /** Original {@code ItemGun.reload}: bullets come from the ammo bag, then the inventory, one kind at a time. */
    private boolean reload(ItemStack gun, Player player) {
        int ammo = getAmmo(gun);
        int space = getEffectiveMaxAmmo(gun) - ammo;
        Bullet type = ammo > 0 ? loaded(gun) : null;
        for (ItemStack bag : player.getInventory().items) {
            if (space > 0 && bag.getItem() instanceof com.fiskmods.heroes.common.bullet.AmmoBagItem) {
                var contents = com.fiskmods.heroes.common.bullet.AmmoBagItem.contents(bag);
                for (int i = 0; i < contents.getContainerSize() && space > 0; i++) {
                    ItemStack rounds = contents.getItem(i);
                    if (fits(rounds, type)) {
                        type = Bullet.get(rounds);
                        int taken = Math.min(space, rounds.getCount());
                        if (!player.getAbilities().instabuild) {
                            rounds.shrink(taken);
                            contents.setChanged();
                        }
                        space -= taken;
                        ammo += taken;
                    }
                }
                break;
            }
        }
        for (ItemStack rounds : player.getInventory().items) {
            if (space > 0 && fits(rounds, type)) {
                type = Bullet.get(rounds);
                int taken = Math.min(space, rounds.getCount());
                if (!player.getAbilities().instabuild) {
                    rounds.shrink(taken);
                }
                space -= taken;
                ammo += taken;
            }
        }
        if (player.getAbilities().instabuild) {
            ammo = getEffectiveMaxAmmo(gun);
            type = type != null ? type : Bullet.DEFAULT;
        }
        if (type == null || ammo <= getAmmo(gun)) {
            return false;
        }
        setAmmo(gun, ammo);
        gun.getOrCreateTag().putInt(TAG_TYPE, type.hash());
        return true;
    }

    private static boolean fits(ItemStack rounds, @Nullable Bullet type) {
        return rounds.getItem() instanceof com.fiskmods.heroes.common.bullet.BulletItem
                && (type == null || type.equals(Bullet.get(rounds)));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown()) {
            if (!level.isClientSide()) {
                if (getAmmo(stack) < getEffectiveMaxAmmo(stack) && reload(stack, player)) {
                    player.getCooldowns().addCooldown(this, 16);
                    level.playSound(null, player.getX(), player.getY(), player.getZ(),
                            SoundEvents.IRON_DOOR_CLOSE, SoundSource.PLAYERS, 0.7f, 1.5f);
                } else if (supportsBurst) {
                    boolean next = !isBurstMode(stack);
                    setBurstMode(stack, next);
                    player.displayClientMessage(Component.translatable("tooltip.mode",
                            Component.translatable(next ? "tooltip.beretta_93r.mode.burst" : "tooltip.beretta_93r.mode.single")), true);
                }
            }
            return InteractionResultHolder.consume(stack);
        }

        if (!canShoot(player)) {
            return InteractionResultHolder.pass(stack);
        }

        if (player.getCooldowns().isOnCooldown(this)) {
            return InteractionResultHolder.fail(stack);
        }

        int ammo = getAmmo(stack);
        int shots = (supportsBurst && isBurstMode(stack)) ? Math.min(3, Math.max(1, ammo)) : 1;
        if (ammo <= 0 && !player.getAbilities().instabuild) {
            if (!level.isClientSide()) {
                level.playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.DISPENSER_FAIL, SoundSource.PLAYERS, 0.6f, 1.5f);
            }
            return InteractionResultHolder.fail(stack);
        }

        if (level.isClientSide()) {
            com.fiskmods.heroes.client.render.weapon.HeroWeaponClient.shot(player, isDual(stack));
        }
        if (!level.isClientSide()) {
            Bullet bullet = loaded(stack);
            // The original: the gun's multiplier times what the bullet does
            float damage = baseDamage * bullet.damage()
                    + WeaponRaycastHelper.getHeroAttributeBonus(player, HeroAttribute.WEAPON_DAMAGE);
            if (isDual(stack)) {
                damage *= 1.2f;
            }
            for (int i = 0; i < shots; i++) {
                WeaponRaycastHelper.RaycastTarget hit = WeaponRaycastHelper.raycast(level, player, range * bullet.range());
                Vec3 eye = player.getEyePosition();
                if (level instanceof ServerLevel sl) {
                    sl.sendParticles(ParticleTypes.SMOKE, hit.endPos().x, hit.endPos().y, hit.endPos().z, 3, 0.05, 0.05, 0.05, 0.01);
                    // The tracer: original bullets fly 25 blocks a tick with a two tick trail; radius -1 marks a bullet
                    ModNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player),
                            new ShotRayPacket(player.getId(), eye, hit.endPos(),
                                    (float) (eye.distanceTo(hit.endPos()) / (25.0 * bullet.speed())), -1.0f, 2));
                }
                java.util.List<LivingEntity> targets = new java.util.ArrayList<>();
                if (hit.entityHit() != null && hit.entityHit().getEntity() instanceof LivingEntity target) {
                    targets.add(target);
                }
                if (bullet.tip().has(Bullet.Modifier.PIERCING) && !targets.isEmpty()) {
                    Vec3 end = eye.add(player.getLookAngle().scale(range * bullet.range()));
                    for (LivingEntity other : level.getEntitiesOfClass(LivingEntity.class,
                            new net.minecraft.world.phys.AABB(eye, end).inflate(1.0))) {
                        if (other != player && !targets.contains(other) && other.getBoundingBox().inflate(0.3).clip(eye, end).isPresent()) {
                            targets.add(other);
                        }
                    }
                }
                for (LivingEntity target : targets) {
                    hit(player, target, bullet, damage);
                }
                if (bullet.tip().has(Bullet.Modifier.EXPLODE)) {
                    level.explode(player, hit.endPos().x, hit.endPos().y, hit.endPos().z, 1.5f,
                            net.minecraft.world.level.Level.ExplosionInteraction.NONE);
                }
            }
            if (!player.getAbilities().instabuild) {
                setAmmo(stack, ammo - shots);
            }
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, 0.8f, 1.6f);
        }

        player.getCooldowns().addCooldown(this, cooldownTicks);
        return InteractionResultHolder.consume(stack);
    }

    /** Original {@code ItemGun.canUseGun}: a suit that knows guns, taking aim. */
    private static boolean canShoot(Player player) {
        var hero = com.fiskmods.heroes.common.hero.HeroHelper.getHero(player);
        var data = com.fiskmods.heroes.common.data.HeroDataProvider.get(player).orElse(null);
        return hero != null && data != null && data.getBoolean("fiskheroes:aiming")
                && hero.getHasPermission() != null && hero.getHasPermission().test(
                        com.fiskmods.heroes.common.hero.HeroHelper.createProxy(player, data), "USE_GUN");
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        int max = getEffectiveMaxAmmo(stack);
        tooltip.add(Component.translatable("tooltip.gun.ammo", getAmmo(stack), max).withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.translatable("tooltip.gun.damage", baseDamage).withStyle(ChatFormatting.AQUA));
        if (supportsBurst) {
            tooltip.add(Component.translatable("tooltip.mode",
                    Component.translatable(isBurstMode(stack) ? "tooltip.beretta_93r.mode.burst" : "tooltip.beretta_93r.mode.single"))
                    .withStyle(ChatFormatting.GRAY));
        }
        tooltip.add(Component.literal("Shift + Right-Click: Reload / Mode").withStyle(ChatFormatting.DARK_GRAY));
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(com.fiskmods.heroes.client.render.weapon.HeroWeaponClient.INSTANCE);
    }
}

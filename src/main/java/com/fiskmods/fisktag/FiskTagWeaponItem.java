package com.fiskmods.fisktag;

import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import javax.annotation.Nullable;
import java.util.function.Consumer;
import java.util.ArrayList;
import java.util.List;

/**
 * FiskTag laser-tag weapon item driven by JSON definitions in {@link FiskTagConfigRegistry}.
 */
public class FiskTagWeaponItem extends Item {
    public static final String TAG_AMMO = "FiskTagAmmo";
    public static final String TAG_CHARGED = "Charged";
    public static final String TAG_COOLDOWN = "FiskTagCooldown";
    public static final String TAG_RELOAD = "FiskTagReload";

    private final String weaponId;

    public FiskTagWeaponItem(String weaponId, Properties properties) {
        super(properties);
        this.weaponId = weaponId;
    }

    /** The original's tag: which weapon the one {@code fisktag:weapon} item of hero packs is. */
    public static final String TAG_TYPE = "WeaponType";

    public String getWeaponId(ItemStack stack) {
        if (weaponId != null) {
            return weaponId;
        }
        CompoundTag tag = stack.getTag();
        String type = tag == null ? "" : tag.getString(TAG_TYPE);
        return type.startsWith("fisktag:") ? type.substring("fisktag:".length()) : type.isEmpty() ? "rifle" : type;
    }

    public FiskTagWeaponDef getDefinition(ItemStack stack) {
        String weaponId = getWeaponId(stack);
        FiskTagWeaponDef def = FiskTagConfigRegistry.getWeapon(weaponId);
        if (def != null) {
            return def;
        }
        return new FiskTagWeaponDef(weaponId, "weapon.fisktag." + weaponId + ".name",
                "DOUBLE", 12, 1.0f, 10, 20, 0.5f, true, 1.0f, List.of(), null, FiskTagWeaponDef.Activation.NORMAL,
                FiskTagWeaponDef.Recoil.DEFAULT, FiskTagWeaponDef.Spread.DEFAULT);
    }

    @Override
    public net.minecraft.network.chat.Component getName(ItemStack stack) {
        return weaponId != null ? super.getName(stack)
                : net.minecraft.network.chat.Component.translatable(getDefinition(stack).translationKey());
    }

    /** A weapon with {@code melee.attackDamage} hits that hard. */
    @Override
    public com.google.common.collect.Multimap<net.minecraft.world.entity.ai.attributes.Attribute,
            net.minecraft.world.entity.ai.attributes.AttributeModifier> getAttributeModifiers(
            net.minecraft.world.entity.EquipmentSlot slot, ItemStack stack) {
        float damage = slot == net.minecraft.world.entity.EquipmentSlot.MAINHAND
                ? FiskTagConfigRegistry.meleeDamage(getWeaponId(stack)) : 0.0f;
        if (damage <= 0.0f) {
            return super.getAttributeModifiers(slot, stack);
        }
        return com.google.common.collect.ImmutableMultimap.of(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE,
                new net.minecraft.world.entity.ai.attributes.AttributeModifier(BASE_ATTACK_DAMAGE_UUID, "Weapon modifier",
                        damage - 1.0, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADDITION));
    }

    public static int getAmmo(ItemStack stack, FiskTagWeaponDef def) {
        if (def.ammoCapacity() <= 0) {
            return Integer.MAX_VALUE;
        }
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.contains(TAG_AMMO)) {
            return def.ammoCapacity();
        }
        return Math.max(0, Math.min(def.ammoCapacity(), tag.getInt(TAG_AMMO)));
    }

    public static void setAmmo(ItemStack stack, int ammo) {
        stack.getOrCreateTag().putInt(TAG_AMMO, Math.max(0, ammo));
    }

    public static int getCooldownTicks(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag != null ? Math.max(0, tag.getInt(TAG_COOLDOWN)) : 0;
    }

    public static int getReloadTicks(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag != null ? Math.max(0, tag.getInt(TAG_RELOAD)) : 0;
    }

    public static void startReload(ItemStack stack, FiskTagWeaponDef def) {
        if (def.ammoCapacity() > 0 && getReloadTicks(stack) <= 0) {
            stack.getOrCreateTag().putInt(TAG_RELOAD, Math.max(1, def.reloadTimeTicks()));
        }
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        FiskTagWeaponDef def = getDefinition(stack);

        if (getReloadTicks(stack) > 0 || getCooldownTicks(stack) > 0) {
            return InteractionResultHolder.fail(stack);
        }

        int ammo = getAmmo(stack, def);
        if (def.ammoCapacity() > 0 && ammo <= 0) {
            if (!level.isClientSide) {
                startReload(stack, def);
                level.playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.DISPENSER_FAIL, SoundSource.PLAYERS, 0.8f, 1.4f);
            }
            return InteractionResultHolder.fail(stack);
        }

        if (def.activation().isCharged() && !stack.getOrCreateTag().getBoolean(TAG_CHARGED)) {
            player.startUsingItem(hand);
            if (!level.isClientSide) {
                com.fiskmods.heroes.common.sound.FiskSoundEvents.play(player, def.activation().startSounds());
            }
            return InteractionResultHolder.consume(stack);
        }

        // Original ActivationAuto: the weapon is "used" while the button is held and fires from the use ticks
        if (def.activation().isAuto()) {
            player.startUsingItem(hand);
            if (!level.isClientSide) {
                com.fiskmods.heroes.common.sound.FiskSoundEvents.play(player, def.activation().startSounds());
            }
            return InteractionResultHolder.consume(stack);
        }

        if (!level.isClientSide && level instanceof ServerLevel serverLevel) {
            stack.getOrCreateTag().remove(TAG_CHARGED);
            fireWeapon(serverLevel, player, stack, def, 1.0f);
        }
        if (level.isClientSide) {
            com.fiskmods.fisktag.client.weapon.WeaponClientExtensions.used(player);
        }

        // No arm swing: the shot is shown by the weapon's recoil
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return 72000;
    }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remaining) {
        FiskTagWeaponDef def = getDefinition(stack);
        FiskTagWeaponDef.Activation activation = def.activation();
        int held = getUseDuration(stack) - remaining;
        if (activation.isAuto()) {
            autoTick(level, entity, stack, def, held);
        } else if (!level.isClientSide && held == activation.chargeTime()) {
            com.fiskmods.heroes.common.sound.FiskSoundEvents.play(entity, activation.chargedSounds());
        }
    }

    /** Original {@code ActivationAuto.onUsingTick}: the rate picks up over the wind-up. */
    private void autoTick(Level level, LivingEntity entity, ItemStack stack, FiskTagWeaponDef def, int held) {
        FiskTagWeaponDef.Activation activation = def.activation();
        int offset = (int) Math.max(activation.rate() + activation.windup() - held / 10.0f, activation.rate());
        boolean fires = offset == 1 || held % offset == offset - 1;
        boolean empty = def.ammoCapacity() > 0 && (getAmmo(stack, def) <= 0 || getReloadTicks(stack) > 0);
        if (fires && !empty) {
            if (level instanceof ServerLevel serverLevel && entity instanceof Player player) {
                fireWeapon(serverLevel, player, stack, def, 1.0f);
            } else if (level.isClientSide && entity instanceof Player player) {
                com.fiskmods.fisktag.client.weapon.WeaponClientExtensions.used(player);
            }
        }
        if (!level.isClientSide && (fires && empty || held >= activation.maxDuration() - 1)) {
            entity.releaseUsingItem();
        }
    }

    /** The stack changes with every shot; that must not end the burst. */
    @Override
    public boolean canContinueUsing(ItemStack oldStack, ItemStack newStack) {
        return oldStack.getItem() == newStack.getItem();
    }

    /** Original {@code ActivationCharged}/{@code ActivationPreCharged.onPlayerStoppedUsing}. */
    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity entity, int remaining) {
        FiskTagWeaponDef def = getDefinition(stack);
        int held = getUseDuration(stack) - remaining;
        if (def.activation().isAuto()) {
            // Original onPlayerStoppedUsing: the cooldown starts and the weapon winds down
            stack.getOrCreateTag().putInt(TAG_COOLDOWN, Math.max(1, def.cooldownTicks()));
            if (!level.isClientSide) {
                com.fiskmods.heroes.common.sound.FiskSoundEvents.play(entity, def.activation().stopSounds());
            }
        } else if ("PRECHARGED".equals(def.activation().type())) {
            if (held > def.activation().chargeTime()) {
                stack.getOrCreateTag().putBoolean(TAG_CHARGED, true);
            }
        } else if (def.activation().isCharged() && held >= def.activation().minTime()
                && entity instanceof Player player && level instanceof ServerLevel serverLevel) {
            float f = (float) held / def.activation().chargeTime();
            fireWeapon(serverLevel, player, stack, def, Math.min((f * f + f * 2.0f) / 3.0f, 1.0f));
        }
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(com.fiskmods.fisktag.client.weapon.WeaponClientExtensions.INSTANCE);
    }

    /** Cooldown and ammo change the stack's tag while it is held, which must not lower and raise the weapon. */
    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || oldStack.getItem() != newStack.getItem();
    }

    private void fireWeapon(ServerLevel level, Player shooter, ItemStack stack, FiskTagWeaponDef def, float power) {
        FiskTagMatch match = FiskTagGameManager.getMatch();
        FiskTagPlayerStats shooterStats = match.getPlayer(shooter.getUUID());
        FiskTagTeam team = shooterStats != null ? shooterStats.getTeam() : FiskTagTeam.NONE;

        int colorInt = team.getGameColor();
        Vector3f beamColor = new Vector3f(
                ((colorInt >> 16) & 0xFF) / 255.0f,
                ((colorInt >> 8) & 0xFF) / 255.0f,
                (colorInt & 0xFF) / 255.0f
        );
        DustParticleOptions particle = new DustParticleOptions(beamColor, 1.1f);

        Vec3 eyePos = shooter.getEyePosition();
        Vec3 baseLook = shooter.getLookAngle();
        List<FiskTagWeaponDef.ProjectileDef> projDefs = def.projectiles().isEmpty()
                ? List.of(new FiskTagWeaponDef.ProjectileDef("BEAM", 1, 0.5f, 64.0f, 32.0f, null, 0.0f, 0, false, 1, null))
                : def.projectiles();

        List<Vec3> beamEnds = new ArrayList<>();
        List<Vec3> arcs = new ArrayList<>();
        for (FiskTagWeaponDef.ProjectileDef proj : projDefs) {
            int count = Math.max(1, proj.count());
            float range = proj.range() > 0 ? proj.range() : 64.0f;
            for (int i = 0; i < count; i++) {
                Vec3 dir = applySpread(baseLook, proj.spread(), level);
                Vec3 end = eyePos.add(dir.scale(range));

                BlockHitResult blockHit = level.clip(new ClipContext(
                        eyePos, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, shooter));
                Vec3 clippedEnd = blockHit.getType() != HitResult.Type.MISS ? blockHit.getLocation() : end;

                AABB searchBox = shooter.getBoundingBox().expandTowards(dir.scale(range)).inflate(1.25);
                EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(
                        level, shooter, eyePos, clippedEnd, searchBox,
                        e -> e instanceof LivingEntity && !e.isSpectator() && e != shooter && e.isPickable());

                Vec3 beamEnd = entityHit != null ? entityHit.getLocation() : clippedEnd;

                // The other team's shield walls stop the shot, and take the damage in the target's place
                FiskTagShieldEntity wall = null;
                for (FiskTagShieldEntity shield : level.getEntitiesOfClass(FiskTagShieldEntity.class, searchBox,
                        s -> s.isStanding() && (team == FiskTagTeam.NONE || s.team() != team))) {
                    Vec3 at = shield.getBoundingBox().clip(eyePos, beamEnd).orElse(null);
                    if (at != null) {
                        wall = shield;
                        beamEnd = at;
                    }
                }
                if (wall != null) {
                    wall.damage(def.damage() * power);
                    entityHit = null;
                }
                if ("BEAM".equalsIgnoreCase(proj.type())) {
                    beamEnds.add(beamEnd); // drawn by the clients with the weapon renderer's beam
                } else {
                    spawnBeamParticles(level, particle, eyePos.add(0, -0.1, 0), beamEnd);
                }

                if (entityHit != null && entityHit.getEntity() instanceof LivingEntity target) {
                    boolean headshot = def.allowHeadshots() && entityHit.getLocation().y >= (target.getEyeY() - 0.35);
                    float hitDamage = (def.damage() + (headshot ? def.headshotDamageBonus() : 0.0f)) * power;
                    applyLaserHit(level, shooter, target, headshot, hitDamage, match);
                }

                if (proj.arc() != null && wall == null && (entityHit != null || blockHit.getType() != HitResult.Type.MISS)) {
                    Entity struck = entityHit != null ? entityHit.getEntity() : null;
                    Vec3 from = struck != null ? beamEnd
                            : beamEnd.add(Vec3.atLowerCornerOf(blockHit.getDirection().getNormal()).scale(0.1));
                    arc(level, shooter, team, proj, struck, from, def.damage() * power, match, arcs);
                }

                if ("EXPLOSION".equalsIgnoreCase(proj.impactType()) && proj.impactRadius() > 0) {
                    level.explode(shooter, beamEnd.x, beamEnd.y, beamEnd.z,
                            Math.min(4.0f, proj.impactRadius()), Level.ExplosionInteraction.NONE);
                }
            }
        }

        FiskTagWeaponAnimation.onShot(shooter, def);
        if (shooter instanceof ServerPlayer serverShooter) {
            FiskTagNetwork.sendToTrackingAndSelf(serverShooter, new FiskTagShotPacket(shooter.getId(), beamEnds, arcs));
        }

        com.fiskmods.heroes.common.sound.FiskSoundEvents.play(shooter, def.shootSound(), 1.0f, 1.0f);

        stack.getOrCreateTag().putInt(TAG_COOLDOWN, Math.max(1, def.cooldownTicks()));
        if (def.ammoCapacity() > 0) {
            int remaining = getAmmo(stack, def) - 1;
            setAmmo(stack, remaining);
            if (remaining <= 0) {
                startReload(stack, def);
            }
        }
    }

    /** Jumps from body to body, each at most once; a shot that struck a body first reaches farther. */
    private void arc(ServerLevel level, Player shooter, FiskTagTeam team, FiskTagWeaponDef.ProjectileDef proj,
                     @Nullable Entity struck, Vec3 from, float damage, FiskTagMatch match, List<Vec3> segments) {
        float reach = struck != null ? proj.arc().rangeOnHit() : proj.arc().range();
        java.util.Set<Entity> done = new java.util.HashSet<>();
        if (struck != null) {
            done.add(struck);
        }
        Vec3 at = from;
        for (int bounce = 0; bounce <= proj.maxArcs(); bounce++) {
            Vec3 source = at;
            LivingEntity next = level.getEntitiesOfClass(LivingEntity.class, new AABB(source, source).inflate(reach),
                            e -> e != shooter && e.isAlive() && !e.isSpectator() && !done.contains(e)
                                    && !e.isAlliedTo(shooter)
                                    && (team == FiskTagTeam.NONE || !(e instanceof Player p)
                                            || match.getPlayer(p.getUUID()) == null
                                            || match.getPlayer(p.getUUID()).getTeam() != team)
                                    && level.clip(new ClipContext(source, e.getBoundingBox().getCenter(),
                                            ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, shooter))
                                            .getType() == HitResult.Type.MISS)
                    .stream()
                    .min(java.util.Comparator.comparingDouble(e -> e.getBoundingBox().getCenter().distanceToSqr(source)))
                    .orElse(null);
            if (next == null) {
                return;
            }
            done.add(next);
            at = next.getBoundingBox().getCenter();
            segments.add(source);
            segments.add(at);
            next.invulnerableTime = 0;
            applyLaserHit(level, shooter, next, false, damage, match);
        }
    }

    private void applyLaserHit(ServerLevel level, Player shooter, LivingEntity target,
                               boolean headshot, float damage, FiskTagMatch match) {
        if (target instanceof ServerPlayer victimPlayer && match.getState() == FiskTagMatch.State.ACTIVE) {
            FiskTagMatch.HitResult res = match.recordHit(shooter.getUUID(), victimPlayer.getUUID(), headshot, damage);
            if (res.accepted()) {
                if (shooter instanceof ServerPlayer sp) {
                    sp.displayClientMessage(Component.literal(
                            headshot ? "[FiskTag] HEADSHOT! +" + res.pointsAwarded() + " pts"
                                    : "[FiskTag] Tag hit! +" + res.pointsAwarded() + " pts"), true);
                }
                if (res.eliminated()) {
                    FiskTagPlayerStats victimStats = match.getPlayer(victimPlayer.getUUID());
                    if (victimStats != null && match.getMode().isSingleLifeElimination()) {
                        victimPlayer.displayClientMessage(Component.literal("[FiskTag] Eliminated!"), true);
                    } else {
                        victimPlayer.displayClientMessage(Component.literal("[FiskTag] Tagged! Respawning in 3s..."), true);
                    }
                }
                if (level.getServer() != null) {
                    FiskTagGameManager.syncAllMatchPlayers(level.getServer());
                }
                return;
            }
        }
        target.hurt(level.damageSources().playerAttack(shooter), damage * 2.0f);
    }

    private static Vec3 applySpread(Vec3 dir, float spreadDeg, ServerLevel level) {
        if (spreadDeg <= 0.01f) {
            return dir;
        }
        double rad = Math.toRadians(spreadDeg) * 0.5;
        double dx = (level.random.nextDouble() * 2.0 - 1.0) * rad;
        double dy = (level.random.nextDouble() * 2.0 - 1.0) * rad;
        double dz = (level.random.nextDouble() * 2.0 - 1.0) * rad;
        return dir.add(dx, dy, dz).normalize();
    }

    private static void spawnBeamParticles(ServerLevel level, DustParticleOptions particle, Vec3 start, Vec3 end) {
        double dist = start.distanceTo(end);
        int steps = Math.min(80, Math.max(4, (int) (dist * 2.0)));
        for (int i = 1; i <= steps; i++) {
            double t = (double) i / steps;
            Vec3 p = start.lerp(end, t);
            level.sendParticles(particle, p.x, p.y, p.z, 1, 0.0, 0.0, 0.0, 0.0);
        }
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slotId, boolean isSelected) {
        if (level.isClientSide) return;
        CompoundTag tag = stack.getTag();
        if (tag == null) return;

        int cooldown = tag.getInt(TAG_COOLDOWN);
        if (cooldown > 0) {
            tag.putInt(TAG_COOLDOWN, cooldown - 1);
        }

        int reload = tag.getInt(TAG_RELOAD);
        if (reload > 0) {
            reload--;
            tag.putInt(TAG_RELOAD, reload);
            if (reload == 0) {
                FiskTagWeaponDef def = getDefinition(stack);
                setAmmo(stack, def.ammoCapacity());
            }
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        FiskTagWeaponDef def = getDefinition(stack);
        tooltip.add(Component.translatable(def.translationKey()).withStyle(s -> s.withColor(0x55FFFF)));
        tooltip.add(Component.literal(String.format("Damage: %.1f | Range: %.0fm", def.damage(), def.primaryRange()))
                .withStyle(s -> s.withColor(0xAAAAAA)));
        if (def.ammoCapacity() > 0) {
            tooltip.add(Component.literal("Ammo: " + getAmmo(stack, def) + "/" + def.ammoCapacity())
                    .withStyle(s -> s.withColor(0xFFAA15)));
        }
    }
}

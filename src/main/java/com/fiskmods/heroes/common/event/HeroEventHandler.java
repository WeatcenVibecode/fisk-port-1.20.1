package com.fiskmods.heroes.common.event;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import com.fiskmods.heroes.common.hero.AttributeMath;
import com.fiskmods.heroes.FiskHeroesMod;
import com.fiskmods.heroes.common.data.HeroDataManagerProxy;
import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.data.HeroEntityProxy;
import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.AttributeEntry;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroAttribute;
import com.fiskmods.heroes.common.hero.HeroHelper;
import com.fiskmods.heroes.common.hero.TierProtection;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.fiskmods.heroes.common.hero.modifier.IHeroModifier;
import com.fiskmods.heroes.common.hero.modifier.ModifierRegistry;
import com.fiskmods.heroes.common.network.ModNetwork;
import com.fiskmods.heroes.common.network.SyncHeroDataPacket;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

@Mod.EventBusSubscriber(modid = FiskHeroesMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class HeroEventHandler {
    private static final UUID UUID_MAX_HEALTH = uuid("max_health");
    private static final UUID UUID_PUNCH_DAMAGE = uuid("punch_damage");
    private static final UUID UUID_MOVE_SPEED = uuid("move_speed");
    private static final UUID UUID_MOVE_SPEED_TOTAL = UUID.fromString("6f0b8a55-9f0e-4c35-9a36-2f6f0d2f7b11");
    /** Same id as the original {@code SHAttributes.UUID_SPEEDSTER_MOD}; the client FOV handler looks for it. */
    public static final UUID SPEEDSTER_UUID = UUID.fromString("388b19ef-9685-4881-be63-04bc862dca2d");
    private static final UUID UUID_REACH = uuid("scale_reach");
    private static final UUID UUID_ENTITY_REACH = uuid("scale_entity_reach");
    private static final UUID UUID_SCALE_SPEED = uuid("scale_speed");
    private static final UUID UUID_STEP_HEIGHT = uuid("step_height");
    private static final UUID UUID_KNOCKBACK = uuid("knockback");

    private static final HeroDataManagerProxy MANAGER_PROXY = new HeroDataManagerProxy();

    private HeroEventHandler() {}

    private static UUID uuid(String name) {
        return UUID.nameUUIDFromBytes(("fiskheroes:" + name).getBytes(StandardCharsets.UTF_8));
    }

    @SubscribeEvent
    public static void onAttachCapabilities(AttachCapabilitiesEvent<Entity> event) {
        if (event.getObject() instanceof LivingEntity) {
            HeroDataProvider provider = new HeroDataProvider();
            event.addCapability(HeroDataProvider.CAPABILITY_ID, provider);
            event.addListener(provider::invalidate);
        }
    }

    @SubscribeEvent
    public static void onPlayerClone(PlayerEvent.Clone event) {
        Player original = event.getOriginal();
        Player clone = event.getEntity();
        original.reviveCaps();
        try {
            HeroDataProvider.get(original).ifPresent(oldData ->
                    HeroDataProvider.get(clone).ifPresent(newData -> newData.copyFrom(oldData)));
        } finally {
            original.invalidateCaps();
        }
    }

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            HeroDataProvider.get(sp).ifPresent(data ->
                    ModNetwork.sendToPlayer(sp, new SyncHeroDataPacket(sp.getId(), data.serializeNBT())));
        }
    }

    /** The client builds a new player on arriving in another dimension or respawning: tell it everything again. */
    @SubscribeEvent
    public static void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        resync(event.getEntity());
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        resync(event.getEntity());
    }

    private static void resync(Player player) {
        if (player instanceof ServerPlayer sp) {
            HeroDataProvider.get(sp).ifPresent(data ->
                    ModNetwork.sendToPlayer(sp, new SyncHeroDataPacket(sp.getId(), data.serializeNBT())));
        }
    }

    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer sp && event.getTarget() instanceof LivingEntity target) {
            HeroDataProvider.get(target).ifPresent(data -> {
                CompoundTag full = data.serializeNBT();
                if (!full.isEmpty()) {
                    ModNetwork.sendToPlayer(sp, new SyncHeroDataPacket(target.getId(), full));
                }
            });
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.player.level().isClientSide()) {
            return;
        }
        Player player = event.player;
        Hero hero = HeroHelper.getHero(player);

        HeroDataProvider.get(player).ifPresent(data -> {
            com.fiskmods.heroes.common.hero.modifier.movement.SizeManipulationModifier.updateMaxHealth(player, scaleOf(data));
            if (hero == null) {
                clearHeroAttributes(player);
                com.fiskmods.heroes.common.flight.ControlledFlightServer.tickInactive(data);
                com.fiskmods.heroes.common.data.AnimationVars.tick(player, null, data);
                float prevScale = data.getRaw("fiskheroes:scale") instanceof Number n ? n.floatValue() : 1.0f;
                if (Math.abs(prevScale - 1.0f) > 1e-4f) {
                    data.set("fiskheroes:scale", 1.0f, true);
                    player.refreshDimensions();
                }
                data.set("fiskheroes:size_state", 0, false);
                data.set("fiskheroes:intangible", false, false);
                data.set("fiskheroes:gravity_manip", false, false);
                data.set("fiskheroes:gravity_amount", 0.0f, false);
                data.set("fiskheroes:wall_crawling", false, false);
                com.fiskmods.heroes.common.flight.CeilingCrawl.set(data, false);
                data.set("fiskheroes:slow_motion", false, false);
                data.set("fiskheroes:slow_motion_timer", 0.0f, false);
                data.set("fiskheroes:web_swinging", false, false);
                data.set("fiskheroes:web_attached", false, false);
                data.set("fiskheroes:frost_walking", false, false);
                data.set("fiskheroes:speeding", false, false);
                data.set("fiskheroes:shield", false, false);
                data.set("fiskheroes:shield_blocking", false, false);
                data.set("fiskheroes:blade", false, false);
                // A FiskTag weapon aims without a suit during a match
                boolean armed = com.fiskmods.fisktag.FiskTagWeaponAnimation.aimsWithoutSuit(player);
                if (!armed) {
                    data.set("fiskheroes:aiming", false, false);
                }
                data.set("fiskheroes:beam_charging", false, false);
                data.set("fiskheroes:beam_shooting", false, false);
                data.set("fiskheroes:energy_projection", false, false);
                data.set("fiskheroes:heat_vision", false, false);
                data.set("fiskheroes:spell_fraction", 0.0f, false);
                data.set("fiskheroes:spellcast_timer", 0.0f, false);
                for (String key : com.fiskmods.heroes.pack.PackData.resetWithoutSuit()) {
                    if (data.getRaw(key) != null) {
                        data.set(key, com.fiskmods.heroes.pack.PackData.defaultOf(key), true);
                    }
                }
                data.set("fiskheroes:mask_open", false, false);
                data.set("fiskheroes:mask_open_timer", 0.0f, false);
                data.set("fiskheroes:mask_open_timer2", 0.0f, false);
                data.set("fiskheroes:suit_open", false, false);
                data.set("fiskheroes:suit_open_timer", 0, false);
                if (data.getBoolean("fiskheroes:dyn/nanites")) {
                    com.fiskmods.heroes.FiskHeroesMod.LOGGER.warn("[FiskHeroes] Clearing dyn/nanites because hero==null on tick (chest={})",
                            player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST));
                }
                data.set("fiskheroes:dyn/nanites", false, false);
                data.set("fiskheroes:dyn/nanite_timer", 0.0f, false);
                data.set("fiskheroes:dyn/nanite_cooldown", 0.0f, true);
                com.fiskmods.heroes.common.hero.modifier.combat.TentaclesModifier.clear(data);
                data.set("fiskheroes:shield_timer", 0.0f, false);
                data.set("fiskheroes:shield_blocking_timer", 0.0f, false);
                data.set("fiskheroes:blade_timer", 0.0f, false);
                if (!armed) {
                    data.set("fiskheroes:aiming_timer", 0.0f, false);
                    data.set("fiskheroes:aimed_timer", 0.0f, false);
                }
                data.set("fiskheroes:beam_charge", 0.0f, false);
                data.set("fiskheroes:beam_shooting_timer", 0.0f, false);
                data.set("fiskheroes:energy_projection_timer", 0.0f, false);
                // Players without a suit are slowed by others' slow motion too
                com.fiskmods.heroes.common.hero.modifier.movement.TimeField.update(player, data);
                if (data.isDirty()) {
                    ModNetwork.sendToTrackingAndSelf(player, new SyncHeroDataPacket(player.getId(), data.popDirtyTag()));
                }
                return;
            }

            boolean maskOpen = data.getBoolean("fiskheroes:mask_open");
            if (!maskOpen) {
                if (data.getFloat("fiskheroes:mask_open_timer") < 0.02f) {
                    data.set("fiskheroes:mask_open_timer", 0.0f, false);
                }
                if (data.getFloat("fiskheroes:mask_open_timer2") < 0.02f) {
                    data.set("fiskheroes:mask_open_timer2", 0.0f, false);
                }
            } else {
                if (data.getFloat("fiskheroes:mask_open_timer") > 0.98f) {
                    data.set("fiskheroes:mask_open_timer", 1.0f, false);
                }
                if (data.getFloat("fiskheroes:mask_open_timer2") > 0.98f) {
                    data.set("fiskheroes:mask_open_timer2", 1.0f, false);
                }
            }
            data.set("fiskheroes:time_since_damaged", Math.min(2000, data.getInt("fiskheroes:time_since_damaged") + 1), false);

            HeroEntityProxy proxy = HeroHelper.createProxy(player, data);

            com.fiskmods.heroes.common.data.AnimationVars.tick(player, hero, data);

            boolean aiming = data.getBoolean("fiskheroes:aiming");
            if (aiming && hero.getSuppliedFunctions().containsKey("canAim")) {
                Object allowed = hero.getSuppliedFunctions().get("canAim").invoke(proxy);
                if (Boolean.FALSE.equals(allowed)) {
                    aiming = false;
                    data.set("fiskheroes:aiming", false, true);
                }
            }

            if (hero.getTickHandler() != null) {
                hero.getTickHandler().tick(proxy, MANAGER_PROXY);
            }

            List<ModifierEntry> activeModifiers = HeroHelper.getActiveModifiers(hero, proxy);
            boolean hasShield = false;
            boolean hasBlade = false;
            boolean hasChargedBeam = false;
            boolean hasEnergyProj = false;
            boolean hasSizeManip = false;
            boolean hasIntangibility = false;
            boolean hasWallCrawl = false;
            boolean hasSlowMo = false;
            boolean hasFrostWalk = false;
            boolean hasTentacles = false;
            boolean hasAnyFlight = false;
            boolean hasGravity = false;
            for (ModifierEntry entry : activeModifiers) {
                String modPath = entry.getBaseId().getPath();
                if ("controlled_flight".equals(modPath) || "flight".equals(modPath) || "hover".equals(modPath)
                        || "propelled_flight".equals(modPath)) hasAnyFlight = true;
                if ("shield".equals(modPath)) hasShield = true;
                else if ("blade".equals(modPath)) hasBlade = true;
                else if ("charged_beam".equals(modPath)) hasChargedBeam = true;
                else if ("energy_projection".equals(modPath)) hasEnergyProj = true;
                else if ("size_manipulation".equals(modPath)) hasSizeManip = true;
                else if ("intangibility".equals(modPath)) hasIntangibility = true;
                else if ("wall_crawling".equals(modPath)) hasWallCrawl = true;
                else if ("slow_motion".equals(modPath)) hasSlowMo = true;
                else if ("frost_walking".equals(modPath)) hasFrostWalk = true;
                else if ("tentacles".equals(modPath)) hasTentacles = true;
                else if ("gravity_manipulation".equals(modPath)) hasGravity = true;
                IHeroModifier modifier = ModifierRegistry.get(entry.getBaseId());
                modifier.tick(player, hero, entry, data);
            }

            if (!hasAnyFlight && data.getInt("fiskheroes:dyn/flight_super_boost") != 1) {
                com.fiskmods.heroes.common.flight.ControlledFlightServer.tickInactive(data);
            }

            if (!hasGravity) {
                data.set("fiskheroes:gravity_manip", false, false);
            }
            if (!hasShield) {
                data.set("fiskheroes:shield", false, false);
                data.set("fiskheroes:shield_blocking", false, false);
                data.incrementData("fiskheroes:shield_timer", 10, false);
                data.incrementData("fiskheroes:shield_blocking_timer", 5, false);
            }
            if (!hasBlade) {
                data.set("fiskheroes:blade", false, false);
                data.incrementData("fiskheroes:blade_timer", 8, false);
            }
            if (!hasChargedBeam) {
                data.set("fiskheroes:beam_charging", false, false);
                data.set("fiskheroes:beam_shooting", false, false);
                data.incrementData("fiskheroes:beam_charge", 4, false);
                data.incrementData("fiskheroes:beam_shooting_timer", 4, false);
            }
            if (!hasEnergyProj) {
                data.set("fiskheroes:energy_projection", false, false);
                data.incrementData("fiskheroes:energy_projection_timer", 4, false);
            }
            if (!hasSizeManip) {
                float targetScale = hero.getDefaultScale() > 0.0f ? hero.getDefaultScale() : 1.0f;
                float currentScale = data.getRaw("fiskheroes:scale") instanceof Number n ? n.floatValue() : 1.0f;
                if (Math.abs(currentScale - targetScale) > 1e-4f) {
                    data.set("fiskheroes:scale", targetScale, true);
                    player.refreshDimensions();
                }
                data.set("fiskheroes:size_state", 0, false);
            }
            if (!hasTentacles) {
                com.fiskmods.heroes.common.hero.modifier.combat.TentaclesModifier.clear(data);
            }
            if (!hasIntangibility && data.getBoolean("fiskheroes:intangible")) {
                data.set("fiskheroes:intangible", false, true);
            }
            if (!hasWallCrawl && data.getBoolean("fiskheroes:wall_crawling")) {
                data.set("fiskheroes:wall_crawling", false, true);
            }
            if (!hasWallCrawl) {
                com.fiskmods.heroes.common.flight.CeilingCrawl.set(data, false);
            }
            if (!hasSlowMo && data.getBoolean("fiskheroes:slow_motion")) {
                data.set("fiskheroes:slow_motion", false, true);
            }
            if (!hasFrostWalk && data.getBoolean("fiskheroes:frost_walking")) {
                data.set("fiskheroes:frost_walking", false, true);
            }

            applyHeroAttributes(player, hero, proxy, data);
            com.fiskmods.heroes.common.hero.modifier.movement.TimeField.update(player, data);

            if (data.isDirty()) {
                ModNetwork.sendToTrackingAndSelf(player, new SyncHeroDataPacket(player.getId(), data.popDirtyTag()));
            }
        });
    }

    /** Original {@code CommonEventHandler.onPlayerBreakSpeed}: flight, super speed and a grown body dig faster. */
    @SubscribeEvent
    public static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        Player player = event.getEntity();
        HeroDataProvider.get(player).ifPresent(data -> {
            float speed = event.getNewSpeed();
            // Vanilla divides by five off the ground; hovering on a suit's flight counts as standing
            if (!player.onGround() && (data.getBoolean("fiskheroes:flying") || data.getBoolean("fiskheroes:hovering"))) {
                speed *= 5.0f;
            }
            if (data.getBoolean("fiskheroes:speeding")) {
                speed *= 2.0f;
            }
            float scale = com.fiskmods.heroes.common.hook.MixinHooks.getScale(player);
            if (scale > 1.0f) {
                speed *= (float) Math.cbrt(scale);
            }
            event.setNewSpeed(speed);
        });
    }

    @SubscribeEvent
    public static void onLivingFall(LivingFallEvent event) {
        LivingEntity entity = event.getEntity();
        Hero hero = HeroHelper.getHero(entity);
        if (hero == null) return;

        HeroDataProvider.get(entity).ifPresent(data -> {
            HeroEntityProxy proxy = HeroHelper.createProxy(entity, data);
            // Original: the flight modifier (not controlled flight) takes all fall damage away, flying or not
            boolean flight = HeroHelper.getActiveModifiers(hero, proxy).stream()
                    .anyMatch(e -> "flight".equals(e.getBaseId().getPath()));
            if (flight) {
                event.setCanceled(true);
                return;
            }
            float distance = (float) AttributeMath.reduced(hero.resolveAttributes(proxy), HeroAttribute.FALL_RESISTANCE,
                    event.getDistance());
            float scale = scaleOf(data);
            event.setDistance(scale > 1.0f ? distance / scale : distance);
        });
    }

    /** Vanilla bows draw faster with the suit's bow drawback attribute (original {@code ASMHooks}, 20 ticks). */
    @SubscribeEvent
    public static void onArrowLoose(net.minecraftforge.event.entity.player.ArrowLooseEvent event) {
        Player player = event.getEntity();
        double drawTime = com.fiskmods.heroes.common.item.weapons.WeaponRaycastHelper
                .getHeroReducedAttribute(player, HeroAttribute.BOW_DRAWBACK, 20.0);
        if (drawTime < 20.0) {
            event.setCharge((int) Math.round(event.getCharge() * 20.0 / Math.max(1.0, drawTime)));
        }
    }

    @SubscribeEvent
    public static void onLivingJump(LivingEvent.LivingJumpEvent event) {
        LivingEntity entity = event.getEntity();
        Hero hero = HeroHelper.getHero(entity);
        if (hero == null) return;

        HeroDataProvider.get(entity).ifPresent(data -> {
            HeroEntityProxy proxy = HeroHelper.createProxy(entity, data);
            springboard(entity, data);
            double jump = 0.15 * (AttributeMath.value(hero.resolveAttributes(proxy), HeroAttribute.JUMP_HEIGHT, 1.0) - 1.0)
                    + 0.185 * (scaleOf(data) - 1.0);
            if (jump != 0.0) {
                Vec3 vel = entity.getDeltaMovement();
                entity.setDeltaMovement(vel.x, vel.y + jump, vel.z);
            }
        });
    }

    /** Original {@code CommonSuitHandler}: jumping right after a swing flips off into a dive. */
    private static void springboard(LivingEntity entity, IHeroData data) {
        if (entity.level().isClientSide() || data.getInt("fiskheroes:ticks_since_swinging") >= 5
                || com.fiskmods.heroes.common.web.WebSwing.findModifier(entity, "web_swinging") == null
                && com.fiskmods.heroes.common.web.WebSwing.findModifier(entity, "web_zip") == null) {
            return;
        }
        com.fiskmods.heroes.common.web.WebRopeEntity rope = com.fiskmods.heroes.common.web.WebSwing.ropeOf(entity, data);
        if (!(data.getFloat("fiskheroes:web_swinging_timer") > 0.0f) || rope == null || rope.isDetached()) {
            com.fiskmods.heroes.common.network.PlayAnimationPacket.send(entity,
                    com.fiskmods.heroes.common.animation.PlayerAnimation.SWING_LEAP, 17,
                    com.fiskmods.heroes.common.animation.PlayerAnimation.SWING_DIVE, 5);
        }
        data.set("fiskheroes:ticks_since_swinging", 5, true);
    }

    @SubscribeEvent
    public static void onLivingHurt(LivingHurtEvent event) {
        LivingEntity target = event.getEntity();
        float[] amountBox = new float[]{event.getAmount()};

        if (event.getSource().getEntity() instanceof LivingEntity attacker && attacker != target) {
            Hero attackerHero = HeroHelper.getHero(attacker);
            if (attackerHero != null) {
                HeroDataProvider.get(attacker).ifPresent(attackerData -> {
                    HeroEntityProxy attackerProxy = HeroHelper.createProxy(attacker, attackerData);
                    float current = amountBox[0];
                    for (ModifierEntry entry : HeroHelper.getActiveModifiers(attackerHero, attackerProxy)) {
                        IHeroModifier modifier = ModifierRegistry.get(entry.getBaseId());
                        current = modifier.modifyOutgoingDamage(attacker, target, attackerHero, entry, attackerData, event.getSource(), current);
                    }
                    amountBox[0] = current;
                    if (attackerData.isDirty() && !attacker.level().isClientSide()) {
                        ModNetwork.sendToTrackingAndSelf(attacker, new SyncHeroDataPacket(attacker.getId(), attackerData.popDirtyTag()));
                    }
                });
            }
        }

        event.setAmount(amountBox[0]);

        Hero hero = HeroHelper.getHero(target);
        if (hero != null) {
            HeroDataProvider.get(target).ifPresent(data -> {
                data.set("fiskheroes:time_since_damaged", 0, false);
                HeroEntityProxy proxy = HeroHelper.createProxy(target, data);
                float amount = event.getAmount();
                for (ModifierEntry entry : HeroHelper.getActiveModifiers(hero, proxy)) {
                    IHeroModifier modifier = ModifierRegistry.get(entry.getBaseId());
                    amount = modifier.modifyIncomingDamage(target, hero, entry, data, event.getSource(), amount);
                    if (amount <= 0.0f) {
                        event.setCanceled(true);
                        if (data.isDirty() && !target.level().isClientSide()) {
                            ModNetwork.sendToTrackingAndSelf(target, new SyncHeroDataPacket(target.getId(), data.popDirtyTag()));
                        }
                        return;
                    }
                }
                // Tier protection (original CommonSuitHandler.onLivingHurt): amount *= 1 - damageReduction(1 - mult).
                float reduction = TierProtection.reductionFor(
                        com.fiskmods.heroes.common.augment.Augments.protection(hero,
                                TierProtection.protection(hero.resolveTier(proxy)), hero.augmentCore(proxy)),
                        event.getSource());
                if (reduction > 0.0f) {
                    for (ModifierEntry entry : HeroHelper.getActiveModifiers(hero, proxy)) {
                        reduction = ModifierRegistry.get(entry.getBaseId())
                                .modifyDamageReduction(target, hero, entry, event.getSource(), reduction);
                    }
                    amount *= 1.0f - reduction;
                }
                event.setAmount(amount);
                if (data.isDirty() && !target.level().isClientSide()) {
                    ModNetwork.sendToTrackingAndSelf(target, new SyncHeroDataPacket(target.getId(), data.popDirtyTag()));
                }
            });
        }
    }

    private static void applyHeroAttributes(Player player, Hero hero, HeroEntityProxy proxy, IHeroData data) {
        List<AttributeEntry> entries = hero.resolveAttributes(proxy);
        double maxHealth = AttributeMath.value(entries, HeroAttribute.MAX_HEALTH, 20.0) - 20.0;
        double knockback = AttributeMath.value(entries, HeroAttribute.KNOCKBACK, 0.0);
        double stepHeight = AttributeMath.value(entries, HeroAttribute.STEP_HEIGHT, 0.5) - 0.5;

        // Original SHHelper damage: a held weapon gets the weapon bonus, otherwise the punch bonus applies
        ItemStack held = player.getMainHandItem();
        double damageBonus;
        double baseDamage = 1.0 + weaponDamageOf(held);
        if (weaponDamageOf(held) > 0.0) {
            double bonus = AttributeMath.value(entries, HeroAttribute.WEAPON_DAMAGE, baseDamage) - baseDamage;
            boolean own = isHeroEquipment(hero, held);
            damageBonus = bonus > 0.0 && !own || bonus < 0.0 && own ? bonus / 2.0 : bonus;
        } else {
            damageBonus = AttributeMath.value(entries, HeroAttribute.PUNCH_DAMAGE, baseDamage) - baseDamage;
        }

        // Speed: base speed always, sprint speed while sprinting, speedster mode on top (SHAttributes)
        double speedBase = AttributeMath.sum(entries, HeroAttribute.BASE_SPEED, 1);
        double speedTotal = AttributeMath.sum(entries, HeroAttribute.BASE_SPEED, 2);
        if (player.isSprinting()) {
            speedBase += AttributeMath.sum(entries, HeroAttribute.SPRINT_SPEED, 1);
            speedTotal += AttributeMath.sum(entries, HeroAttribute.SPRINT_SPEED, 2);
        }
        double speedster = 0.0;
        if (data.getBoolean("fiskheroes:speeding") && data.getInt("fiskheroes:speed") > 0) {
            float topSpeed = Math.max(20.0f, data.getInt("fiskheroes:speed") * 50.0f);
            speedster = 0.0049467960817423 * (topSpeed - 20.0f);
            stepHeight = Math.max(stepHeight, 0.4);
        }
        // Original: a grown body steps over half its scale
        if (scaleOf(data) > 1.0f) {
            stepHeight = Math.max(stepHeight, scaleOf(data) * 0.5 - 0.5);
        }

        setTransientModifier(player, Attributes.MAX_HEALTH, UUID_MAX_HEALTH, "fiskheroes:max_health", maxHealth, AttributeModifier.Operation.ADDITION);
        setTransientModifier(player, Attributes.ATTACK_DAMAGE, UUID_PUNCH_DAMAGE, "fiskheroes:punch_damage", damageBonus, AttributeModifier.Operation.ADDITION);
        setTransientModifier(player, Attributes.MOVEMENT_SPEED, UUID_MOVE_SPEED, "fiskheroes:move_speed", speedBase, AttributeModifier.Operation.MULTIPLY_BASE);
        setTransientModifier(player, Attributes.MOVEMENT_SPEED, UUID_MOVE_SPEED_TOTAL, "fiskheroes:move_speed_total", speedTotal, AttributeModifier.Operation.MULTIPLY_TOTAL);
        setTransientModifier(player, Attributes.MOVEMENT_SPEED, SPEEDSTER_UUID, "fiskheroes:speedster", speedster, AttributeModifier.Operation.ADDITION);
        setTransientModifier(player, ForgeMod.STEP_HEIGHT_ADDITION.get(), UUID_STEP_HEIGHT, "fiskheroes:step_height", stepHeight, AttributeModifier.Operation.ADDITION);
        setTransientModifier(player, Attributes.ATTACK_KNOCKBACK, UUID_KNOCKBACK, "fiskheroes:knockback", knockback, AttributeModifier.Operation.ADDITION);

        // Original SHHelper.getReachDistance and SHAttributes: a grown body reaches further and walks faster
        float scale = scaleOf(data);
        double reach = scale > 1.0f ? (scale - 1.0f) * 0.35 : 0.0;
        double stride = scale > 1.0f ? Math.cbrt(scale) - 1.0 : 0.0;
        setTransientModifier(player, ForgeMod.BLOCK_REACH.get(), UUID_REACH, "fiskheroes:scale_reach", reach, AttributeModifier.Operation.MULTIPLY_TOTAL);
        setTransientModifier(player, ForgeMod.ENTITY_REACH.get(), UUID_ENTITY_REACH, "fiskheroes:scale_entity_reach", reach, AttributeModifier.Operation.MULTIPLY_TOTAL);
        setTransientModifier(player, Attributes.MOVEMENT_SPEED, UUID_SCALE_SPEED, "fiskheroes:scale_speed", stride, AttributeModifier.Operation.MULTIPLY_BASE);
    }

    private static float scaleOf(IHeroData data) {
        float scale = data.getFloat("fiskheroes:scale");
        return scale > 0.0f ? scale : 1.0f;
    }

    /** Attack damage the item itself adds; above zero means the original treats it as a weapon. */
    private static double weaponDamageOf(ItemStack stack) {
        double damage = 0.0;
        for (AttributeModifier m : stack.getAttributeModifiers(EquipmentSlot.MAINHAND).get(Attributes.ATTACK_DAMAGE)) {
            if (m.getOperation() == AttributeModifier.Operation.ADDITION) {
                damage += m.getAmount();
            }
        }
        return damage;
    }

    private static boolean isHeroEquipment(Hero hero, ItemStack stack) {
        ResourceLocation item = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return hero.getEquipment().stream().anyMatch(spec -> {
            int brace = spec.indexOf('{');
            return item.toString().equals(brace < 0 ? spec : spec.substring(0, brace));
        });
    }

    private static void clearHeroAttributes(Player player) {
        removeModifier(player, Attributes.MAX_HEALTH, UUID_MAX_HEALTH);
        removeModifier(player, Attributes.ATTACK_DAMAGE, UUID_PUNCH_DAMAGE);
        removeModifier(player, Attributes.MOVEMENT_SPEED, UUID_MOVE_SPEED);
        removeModifier(player, Attributes.MOVEMENT_SPEED, UUID_MOVE_SPEED_TOTAL);
        removeModifier(player, Attributes.MOVEMENT_SPEED, SPEEDSTER_UUID);
        removeModifier(player, ForgeMod.STEP_HEIGHT_ADDITION.get(), UUID_STEP_HEIGHT);
        removeModifier(player, Attributes.ATTACK_KNOCKBACK, UUID_KNOCKBACK);
        removeModifier(player, ForgeMod.BLOCK_REACH.get(), UUID_REACH);
        removeModifier(player, ForgeMod.ENTITY_REACH.get(), UUID_ENTITY_REACH);
        removeModifier(player, Attributes.MOVEMENT_SPEED, UUID_SCALE_SPEED);
    }

    private static void setTransientModifier(LivingEntity entity, Attribute attribute, UUID uuid, String name, double value, AttributeModifier.Operation op) {
        AttributeInstance instance = entity.getAttribute(attribute);
        if (instance == null) return;
        AttributeModifier existing = instance.getModifier(uuid);
        if (Math.abs(value) < 1e-6) {
            if (existing != null) instance.removeModifier(uuid);
            return;
        }
        if (existing != null && Math.abs(existing.getAmount() - value) < 1e-6 && existing.getOperation() == op) {
            return;
        }
        if (existing != null) {
            instance.removeModifier(uuid);
        }
        instance.addTransientModifier(new AttributeModifier(uuid, name, value, op));
    }

    private static void removeModifier(LivingEntity entity, Attribute attribute, UUID uuid) {
        AttributeInstance instance = entity.getAttribute(attribute);
        if (instance != null && instance.getModifier(uuid) != null) {
            instance.removeModifier(uuid);
        }
    }
}

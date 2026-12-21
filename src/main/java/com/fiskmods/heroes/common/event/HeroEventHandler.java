package com.fiskmods.heroes.common.event;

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
            if (hero == null) {
                clearHeroAttributes(player);
                com.fiskmods.heroes.common.flight.ControlledFlightServer.tickInactive(data);
                float prevScale = data.getRaw("fiskheroes:scale") instanceof Number n ? n.floatValue() : 1.0f;
                if (Math.abs(prevScale - 1.0f) > 1e-4f) {
                    data.set("fiskheroes:scale", 1.0f, true);
                    player.refreshDimensions();
                }
                data.set("fiskheroes:size_state", 0, false);
                data.set("fiskheroes:intangible", false, false);
                data.set("fiskheroes:wall_crawling", false, false);
                data.set("fiskheroes:slow_motion", false, false);
                data.set("fiskheroes:slow_motion_timer", 0.0f, false);
                data.set("fiskheroes:web_swinging", false, false);
                data.set("fiskheroes:web_attached", false, false);
                data.set("fiskheroes:web_zip", false, false);
                data.set("fiskheroes:frost_walking", false, false);
                data.set("fiskheroes:speeding", false, false);
                data.set("fiskheroes:shield", false, false);
                data.set("fiskheroes:shield_blocking", false, false);
                data.set("fiskheroes:blade", false, false);
                data.set("fiskheroes:aiming", false, false);
                data.set("fiskheroes:beam_charging", false, false);
                data.set("fiskheroes:beam_shooting", false, false);
                data.set("fiskheroes:energy_projection", false, false);
                data.set("fiskheroes:heat_vision", false, false);
                data.set("fiskheroes:spell_menu", false, false);
                data.set("fiskheroes:mask_open", false, false);
                data.set("fiskheroes:mask_open_timer", 0.0f, false);
                data.set("fiskheroes:mask_open_timer2", 0.0f, false);
                if (data.getBoolean("fiskheroes:dyn/nanites")) {
                    com.fiskmods.heroes.FiskHeroesMod.LOGGER.warn("[FiskHeroes] Clearing dyn/nanites because hero==null on tick (chest={})",
                            player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST));
                }
                data.set("fiskheroes:dyn/nanites", false, false);
                data.set("fiskheroes:dyn/nanite_timer", 0.0f, false);
                data.set("fiskheroes:dyn/nanite_cooldown", 0.0f, true);
                data.set("fiskheroes:shield_timer", 0.0f, false);
                data.set("fiskheroes:shield_blocking_timer", 0.0f, false);
                data.set("fiskheroes:blade_timer", 0.0f, false);
                data.set("fiskheroes:aiming_timer", 0.0f, false);
                data.set("fiskheroes:aimed_timer", 0.0f, false);
                data.set("fiskheroes:beam_charge", 0.0f, false);
                data.set("fiskheroes:beam_shooting_timer", 0.0f, false);
                data.set("fiskheroes:energy_projection_timer", 0.0f, false);
                if (data.isDirty()) {
                    ModNetwork.sendToTrackingAndSelf(player, new SyncHeroDataPacket(player.getId(), data.popDirtyTag()));
                }
                return;
            }

            boolean maskOpen = data.getBoolean("fiskheroes:mask_open");
            data.incrementData("fiskheroes:mask_open_timer", 5, maskOpen);
            data.incrementData("fiskheroes:mask_open_timer2", 20, maskOpen);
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

            boolean aiming = data.getBoolean("fiskheroes:aiming");
            if (aiming && hero.getSuppliedFunctions().containsKey("canAim")) {
                Object allowed = hero.getSuppliedFunctions().get("canAim").invoke(proxy);
                if (Boolean.FALSE.equals(allowed)) {
                    aiming = false;
                    data.set("fiskheroes:aiming", false, true);
                }
            }
            data.incrementData("fiskheroes:aiming_timer", 4, 4, aiming);
            data.incrementData("fiskheroes:aimed_timer", 4, 2, aiming && data.getFloat("fiskheroes:aiming_timer") >= 1.0f);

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
            boolean hasAnyFlight = false;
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
                IHeroModifier modifier = ModifierRegistry.get(entry.getBaseId());
                modifier.tick(player, hero, entry, data);
            }

            if (!hasAnyFlight && data.getInt("fiskheroes:dyn/flight_super_boost") != 1) {
                com.fiskmods.heroes.common.flight.ControlledFlightServer.tickInactive(data);
            }

            if (!hasShield) {
                data.set("fiskheroes:shield", false, false);
                data.set("fiskheroes:shield_blocking", false, false);
                data.incrementData("fiskheroes:shield_timer", 4, false);
                data.incrementData("fiskheroes:shield_blocking_timer", 4, false);
            }
            if (!hasBlade) {
                data.set("fiskheroes:blade", false, false);
                data.incrementData("fiskheroes:blade_timer", 4, false);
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
            if (!hasIntangibility && data.getBoolean("fiskheroes:intangible")) {
                data.set("fiskheroes:intangible", false, true);
            }
            if (!hasWallCrawl && data.getBoolean("fiskheroes:wall_crawling")) {
                data.set("fiskheroes:wall_crawling", false, true);
            }
            if (!hasSlowMo && data.getBoolean("fiskheroes:slow_motion")) {
                data.set("fiskheroes:slow_motion", false, true);
            }
            if (!hasFrostWalk && data.getBoolean("fiskheroes:frost_walking")) {
                data.set("fiskheroes:frost_walking", false, true);
            }

            applyHeroAttributes(player, hero, proxy, data);

            if (data.isDirty()) {
                ModNetwork.sendToTrackingAndSelf(player, new SyncHeroDataPacket(player.getId(), data.popDirtyTag()));
            }
        });
    }

    @SubscribeEvent
    public static void onLivingFall(LivingFallEvent event) {
        LivingEntity entity = event.getEntity();
        Hero hero = HeroHelper.getHero(entity);
        if (hero == null) return;

        HeroDataProvider.get(entity).ifPresent(data -> {
            if (data.getBoolean("fiskheroes:gliding")) {
                event.setCanceled(true);
                return;
            }
            HeroEntityProxy proxy = HeroHelper.createProxy(entity, data);
            double fallRes = getAttributeSum(hero.resolveAttributes(proxy), HeroAttribute.FALL_RESISTANCE);
            if (fallRes > 0) {
                event.setDistance(Math.max(0.0f, event.getDistance() - (float) fallRes));
            }
        });
    }

    @SubscribeEvent
    public static void onLivingJump(LivingEvent.LivingJumpEvent event) {
        LivingEntity entity = event.getEntity();
        Hero hero = HeroHelper.getHero(entity);
        if (hero == null) return;

        HeroDataProvider.get(entity).ifPresent(data -> {
            HeroEntityProxy proxy = HeroHelper.createProxy(entity, data);
            double jumpHeight = getAttributeSum(hero.resolveAttributes(proxy), HeroAttribute.JUMP_HEIGHT);
            if (jumpHeight > 0) {
                Vec3 vel = entity.getDeltaMovement();
                entity.setDeltaMovement(vel.x, vel.y + jumpHeight * 0.1, vel.z);
            }
        });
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
                        TierProtection.protection(hero.resolveTier(proxy)), event.getSource());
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
        double maxHealth = 0.0;
        double punchDamage = 0.0;
        double sprintSpeed = 0.0;
        double baseSpeed = 0.0;
        double stepHeight = 0.0;
        double knockback = 0.0;

        for (AttributeEntry entry : entries) {
            switch (entry.attribute()) {
                case MAX_HEALTH -> maxHealth += entry.amount();
                case PUNCH_DAMAGE -> punchDamage += entry.amount();
                case SPRINT_SPEED -> sprintSpeed += entry.amount();
                case BASE_SPEED -> baseSpeed += entry.amount();
                case STEP_HEIGHT -> stepHeight += entry.amount();
                case KNOCKBACK -> knockback += entry.amount();
                default -> {}
            }
        }

        double speedBonus = 0.0;
        if (player.isSprinting() && sprintSpeed != 0.0) {
            speedBonus += sprintSpeed;
        }
        if (data.getBoolean("fiskheroes:speeding")) {
            int speedLevel = Math.max(1, data.getInt("fiskheroes:speed"));
            double perLevel = baseSpeed > 0 ? baseSpeed : 0.25;
            speedBonus += perLevel * speedLevel;
            stepHeight = Math.max(stepHeight, 0.5);
        }

        setTransientModifier(player, Attributes.MAX_HEALTH, UUID_MAX_HEALTH, "fiskheroes:max_health", maxHealth, AttributeModifier.Operation.ADDITION);
        setTransientModifier(player, Attributes.ATTACK_DAMAGE, UUID_PUNCH_DAMAGE, "fiskheroes:punch_damage", punchDamage, AttributeModifier.Operation.ADDITION);
        setTransientModifier(player, Attributes.MOVEMENT_SPEED, UUID_MOVE_SPEED, "fiskheroes:move_speed", speedBonus, AttributeModifier.Operation.MULTIPLY_BASE);
        setTransientModifier(player, ForgeMod.STEP_HEIGHT_ADDITION.get(), UUID_STEP_HEIGHT, "fiskheroes:step_height", stepHeight, AttributeModifier.Operation.ADDITION);
        setTransientModifier(player, Attributes.ATTACK_KNOCKBACK, UUID_KNOCKBACK, "fiskheroes:knockback", knockback, AttributeModifier.Operation.ADDITION);
    }

    private static void clearHeroAttributes(Player player) {
        removeModifier(player, Attributes.MAX_HEALTH, UUID_MAX_HEALTH);
        removeModifier(player, Attributes.ATTACK_DAMAGE, UUID_PUNCH_DAMAGE);
        removeModifier(player, Attributes.MOVEMENT_SPEED, UUID_MOVE_SPEED);
        removeModifier(player, ForgeMod.STEP_HEIGHT_ADDITION.get(), UUID_STEP_HEIGHT);
        removeModifier(player, Attributes.ATTACK_KNOCKBACK, UUID_KNOCKBACK);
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

    private static double getAttributeSum(List<AttributeEntry> entries, HeroAttribute target) {
        double sum = 0.0;
        for (AttributeEntry e : entries) {
            if (e.attribute() == target) {
                sum += e.amount();
            }
        }
        return sum;
    }
}

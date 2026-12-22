package com.fiskmods.heroes.common.gravity;

import com.fiskmods.heroes.FiskHeroesMod;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.FlyingMob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * Original {@code SHMapData} gravity entries with the hooks of {@code ASMHooks}: for 16 ticks an entity caught in a gravity
 * wave falls with its gravity multiplied. Living entities take it through Forge's gravity attribute, which flight and the
 * movement code read; the other entities the original patched get the difference added to their velocity.
 */
@Mod.EventBusSubscriber(modid = FiskHeroesMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class GravityFields {
    private static final int DURATION = 16;
    private static final UUID MODIFIER = UUID.fromString("6f3c5b0e-8a53-4a6e-9a51-2a0b0c9d7e14");
    /** Per level; the client and the server thread each only touch their own. */
    private static final Map<Level, Map<Integer, Field>> FIELDS = Collections.synchronizedMap(new WeakHashMap<>());

    private static final class Field {
        private final Entity entity;
        private float factor;
        private int ticks;

        private Field(Entity entity) {
            this.entity = entity;
        }
    }

    private GravityFields() {
    }

    public static void set(Entity entity, float factor) {
        Field field = FIELDS.computeIfAbsent(entity.level(), level -> new HashMap<>())
                .computeIfAbsent(entity.getId(), id -> new Field(entity));
        field.factor = factor;
        field.ticks = DURATION;
    }

    public static void tick(Level level) {
        Map<Integer, Field> fields = FIELDS.get(level);
        if (fields == null || fields.isEmpty()) {
            return;
        }
        for (Iterator<Field> it = fields.values().iterator(); it.hasNext(); ) {
            Field field = it.next();
            boolean over = --field.ticks < 0 || field.entity.isRemoved() || field.entity.level() != level;
            if (over) {
                it.remove();
            }
            apply(field.entity, over ? 1.0f : field.factor);
        }
    }

    private static void apply(Entity entity, float factor) {
        if (entity instanceof LivingEntity living) {
            attribute(living, factor);
            // Flying mobs ignore the attribute; the original only ever pulled them down
            if (living instanceof FlyingMob && factor > 1.0f) {
                pull(living, 0.08 * (factor - 1.0f));
            }
            return;
        }
        double gravity = entity instanceof ItemEntity || entity instanceof FallingBlockEntity || entity instanceof PrimedTnt
                || entity instanceof AbstractMinecart ? 0.04
                : entity instanceof AbstractArrow ? 0.05
                : entity instanceof ThrowableProjectile || entity instanceof ExperienceOrb ? 0.03
                : entity instanceof FireworkRocketEntity ? 0.08 : 0.0;
        if (gravity > 0.0 && factor != 1.0f && !entity.isNoGravity()) {
            pull(entity, gravity * (factor - 1.0f));
        }
    }

    private static void pull(Entity entity, double amount) {
        entity.setDeltaMovement(entity.getDeltaMovement().add(0.0, -amount, 0.0));
    }

    /** The server's modifier is synced to the clients. */
    private static void attribute(LivingEntity entity, float factor) {
        if (entity.level().isClientSide()) {
            return;
        }
        AttributeInstance gravity = entity.getAttribute(ForgeMod.ENTITY_GRAVITY.get());
        if (gravity == null) {
            return;
        }
        AttributeModifier current = gravity.getModifier(MODIFIER);
        if (current != null && current.getAmount() == factor - 1.0) {
            return;
        }
        gravity.removeModifier(MODIFIER);
        if (factor != 1.0f) {
            gravity.addTransientModifier(new AttributeModifier(MODIFIER, "Fisk gravity field", factor - 1.0,
                    AttributeModifier.Operation.MULTIPLY_TOTAL));
        }
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase == TickEvent.Phase.END && !event.level.isClientSide()) {
            tick(event.level);
        }
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof Level level) {
            FIELDS.remove(level);
        }
    }
}

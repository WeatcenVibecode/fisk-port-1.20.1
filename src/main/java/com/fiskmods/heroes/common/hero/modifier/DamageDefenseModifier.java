package com.fiskmods.heroes.common.hero.modifier;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.fiskmods.heroes.common.hero.modifier.combat.CombatHelper;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

import javax.annotation.Nullable;

import java.util.Locale;

public class DamageDefenseModifier implements IHeroModifier {
    private final ResourceLocation id;

    public DamageDefenseModifier(ResourceLocation id) {
        this.id = id;
    }

    @Override
    public ResourceLocation getId() {
        return id;
    }

    @Override
    public float modifyIncomingDamage(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data, DamageSource source, float amount) {
        String path = id.getPath();
        JsonObject cfg = entry.getConfig();
        String damageType = cfg.has("damageType") ? cfg.get("damageType").getAsString() : "";

        // An overheated metal skin no longer shrugs off fire
        if ("fire_immunity".equals(path) && source != null && source.is(DamageTypeTags.IS_FIRE)
                && (data == null || data.getInt(MetalSkinModifier.KEY_COOLDOWN) <= 0)) {
            return 0.0f;
        }
        // "fire_resistance" delays catching fire rather than lowering damage, see PlayerFireMixin
        // Original ModifierProjectileImmunity: arrows and bullets glance off, other projectiles still hurt
        if ("projectile_immunity".equals(path) && source != null && source.is(DamageTypeTags.IS_PROJECTILE)
                && !(source.getDirectEntity() instanceof net.minecraft.world.entity.projectile.Projectile projectile
                        && !(projectile instanceof net.minecraft.world.entity.projectile.AbstractArrow))) {
            if (entity != null && !entity.level().isClientSide()) {
                CombatHelper.playConfiguredSound(entity, cfg,
                        "DEFLECT", 1.0f, 1.0f);
            }
            return 0.0f;
        }
        if ("damage_immunity".equals(path) && matchesType(source, damageType, data)) {
            // A hit that is only partly of this type is only partly shrugged off
            float share = CombatHelper.hitType(damageType.toUpperCase(Locale.ROOT));
            return share > 0.0f ? amount * (1.0f - Math.min(share, 1.0f)) : 0.0f;
        }
        if ("damage_resistance".equals(path) && matchesType(source, damageType, data)) {
            float factor = cfg.has("factor") ? cfg.get("factor").getAsFloat() : 0.5f;
            return amount * Math.max(0.0f, 1.0f - factor);
        }
        return amount;
    }

    public static boolean matchesType(@Nullable DamageSource source, String damageType) {
        return matchesType(source, damageType, null);
    }

    public static boolean matchesType(@Nullable DamageSource source, String damageType, @Nullable IHeroData targetData) {
        if (damageType == null || damageType.isEmpty()) {
            return true;
        }
        String upper = damageType.toUpperCase(Locale.ROOT);
        if ("ETERNIUM".equals(upper)) {
            if (targetData != null && targetData.getBoolean("fiskheroes:eternium_weakness")) {
                return true;
            }
            if (source != null && source.getMsgId() != null && source.getMsgId().toLowerCase(Locale.ROOT).contains("eternium")) {
                return true;
            }
            return source != null && source.getEntity() instanceof LivingEntity attacker && hasEterniumWeapon(attacker);
        }
        if (source == null) {
            return false;
        }
        // Original DamageType: apart from the vanilla kinds, a hit has the types its damage profile names
        if (CombatHelper.hitType(upper) > 0.0f) {
            return true;
        }
        return switch (upper) {
            case "BULLET", "PROJECTILE", "ARROW" -> source.is(DamageTypeTags.IS_PROJECTILE);
            case "FIRE", "HEAT", "BURN" -> source.is(DamageTypeTags.IS_FIRE);
            case "EXPLOSION" -> source.is(DamageTypeTags.IS_EXPLOSION);
            case "FALL" -> source.is(DamageTypeTags.IS_FALL);
            case "ELECTRICITY", "LIGHTNING" -> source.is(DamageTypeTags.IS_LIGHTNING);
            case "COLD", "FREEZE" -> source.is(DamageTypeTags.IS_FREEZING);
            case "MAGIC" -> source.is(DamageTypeTags.WITCH_RESISTANT_TO);
            case "CACTUS" -> source.is(net.minecraft.world.damagesource.DamageTypes.CACTUS);
            default -> false;
        };
    }

    private static boolean hasEterniumWeapon(LivingEntity attacker) {
        try {
            var main = attacker.getMainHandItem();
            if (!main.isEmpty()) {
                var key = net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(main.getItem());
                if (key != null && key.getPath().contains("eternium")) {
                    return true;
                }
            }
        } catch (Throwable ignored) {
            // Headless unit test safety when Forge registries are not bootstrapped
        }
        return false;
    }
}

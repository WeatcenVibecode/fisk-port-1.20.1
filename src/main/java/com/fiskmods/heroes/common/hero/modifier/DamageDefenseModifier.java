package com.fiskmods.heroes.common.hero.modifier;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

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

        if ("fire_immunity".equals(path) && source.is(DamageTypeTags.IS_FIRE)) {
            return 0.0f;
        }
        if ("fire_resistance".equals(path) && source.is(DamageTypeTags.IS_FIRE)) {
            float factor = cfg.has("factor") ? cfg.get("factor").getAsFloat() : 0.5f;
            return amount * Math.max(0.0f, 1.0f - factor);
        }
        if ("projectile_immunity".equals(path) && source.is(DamageTypeTags.IS_PROJECTILE)) {
            return 0.0f;
        }
        if ("damage_immunity".equals(path) && matchesType(source, damageType)) {
            return 0.0f;
        }
        if ("damage_resistance".equals(path) && matchesType(source, damageType)) {
            float factor = cfg.has("factor") ? cfg.get("factor").getAsFloat() : 0.5f;
            return amount * Math.max(0.0f, 1.0f - factor);
        }
        return amount;
    }

    private static boolean matchesType(DamageSource source, String damageType) {
        if (damageType == null || damageType.isEmpty()) return true;
        return switch (damageType.toUpperCase()) {
            case "BULLET", "PROJECTILE", "ARROW" -> source.is(DamageTypeTags.IS_PROJECTILE);
            case "FIRE", "HEAT", "BURN" -> source.is(DamageTypeTags.IS_FIRE);
            case "EXPLOSION" -> source.is(DamageTypeTags.IS_EXPLOSION);
            case "FALL" -> source.is(DamageTypeTags.IS_FALL);
            case "ELECTRICITY", "LIGHTNING" -> source.is(DamageTypeTags.IS_LIGHTNING);
            case "COLD", "FREEZE" -> source.is(DamageTypeTags.IS_FREEZING);
            case "MAGIC" -> source.is(DamageTypeTags.WITCH_RESISTANT_TO);
            default -> !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
        };
    }
}

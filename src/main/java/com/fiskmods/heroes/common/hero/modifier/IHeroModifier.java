package com.fiskmods.heroes.common.hero.modifier;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

public interface IHeroModifier {

    ResourceLocation getId();

    default void tick(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data) {
    }

    default void onKeyBind(ServerPlayer player, Hero hero, ModifierEntry entry, IHeroData data, String keyBindId, boolean pressed) {
    }

    /**
     * Adjusts the tier damage reduction (a fraction 0..1) before it is applied; original
     * {@code Modifier.damageReduction}, e.g. fire weakness halves it against fire.
     */
    default float modifyDamageReduction(LivingEntity entity, Hero hero, ModifierEntry entry, DamageSource source, float reduction) {
        return reduction;
    }

    default float modifyIncomingDamage(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data, DamageSource source, float amount) {
        return amount;
    }

    default float modifyOutgoingDamage(LivingEntity attacker, LivingEntity target, Hero hero, ModifierEntry entry, IHeroData data, DamageSource source, float amount) {
        return amount;
    }

    default boolean isImplemented() {
        return true;
    }
}

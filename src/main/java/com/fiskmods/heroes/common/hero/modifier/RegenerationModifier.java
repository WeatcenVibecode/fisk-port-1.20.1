package com.fiskmods.heroes.common.hero.modifier;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;

public class RegenerationModifier implements IHeroModifier {
    private final ResourceLocation id;

    public RegenerationModifier(ResourceLocation id) {
        this.id = id;
    }

    @Override
    public ResourceLocation getId() {
        return id;
    }

    @Override
    public void tick(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data) {
        // "regeneration" speeds up natural healing instead, see FoodDataMixin
        if (!id.getPath().equals("healing_factor") || entity.level().isClientSide()
                || entity.getHealth() >= entity.getMaxHealth()) {
            return;
        }
        // Original ModifierHealingFactor: a health point every tick once unhurt for "delay" ticks
        int delay = entry.getConfig().has("delay") ? entry.getConfig().get("delay").getAsInt() : 0;
        int unhurt = data.getInt("fiskheroes:time_since_damaged");
        if (unhurt >= delay) {
            entity.heal(1.0f);
            if (unhurt == delay) {
                com.fiskmods.heroes.common.hero.modifier.combat.CombatHelper.playConfiguredSound(entity,
                        entry.getConfig(), "HEAL", 1.0f, 1.0f);
            }
        }
    }

    /** Original {@code ASMHooks.getHealRate}: the ticks between natural heals, divided by the suit's factor. */
    public static int healRate(net.minecraft.world.entity.player.Player player, int rate) {
        Hero hero = com.fiskmods.heroes.common.hero.HeroHelper.getHero(player);
        IHeroData data = com.fiskmods.heroes.common.data.HeroDataProvider.get(player).orElse(null);
        if (hero == null || data == null) {
            return rate;
        }
        var proxy = com.fiskmods.heroes.common.hero.HeroHelper.createProxy(player, data);
        double best = -1.0;
        for (ModifierEntry entry : com.fiskmods.heroes.common.hero.HeroHelper.getActiveModifiers(hero, proxy)) {
            if (entry.getBaseId().getPath().equals("regeneration") && entry.getConfig().has("factor")) {
                best = Math.max(best, entry.getConfig().get("factor").getAsDouble());
            }
        }
        return best < 0.0 ? rate : best == 0.0 ? Integer.MAX_VALUE : (int) Math.ceil(rate / best);
    }
}

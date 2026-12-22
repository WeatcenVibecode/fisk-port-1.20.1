package com.fiskmods.heroes.common.hero.modifier.combat;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.fiskmods.heroes.common.spell.Spells;
import net.minecraft.world.entity.LivingEntity;

/** {@code fiskheroes:spellcasting}; the spells themselves are in {@link Spells}, the menu on the client. */
public class SpellcastingModifier extends AbstractCombatModifier {
    public SpellcastingModifier() {
        super("spellcasting");
    }

    @Override
    public void tick(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data) {
        if (!entity.level().isClientSide()) {
            Spells.tick(entity, data);
        }
    }
}

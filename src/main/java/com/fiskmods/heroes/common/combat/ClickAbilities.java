package com.fiskmods.heroes.common.combat;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.data.HeroEntityProxy;
import com.fiskmods.heroes.common.hero.HeroHelper;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.fiskmods.heroes.common.hero.modifier.IHeroModifier;
import com.fiskmods.heroes.common.hero.modifier.ModifierRegistry;
import com.fiskmods.heroes.common.hero.modifier.combat.CombatModifiers;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * The abilities the original fires with the use button ({@code InteractionBase}, mostly {@code RIGHT_CLICK_AIR}), with
 * the requirements of each original interaction class.
 */
public final class ClickAbilities {
    private ClickAbilities() {}

    public static void use(ServerPlayer player, Hero hero, IHeroData data, HeroEntityProxy proxy, boolean onBlock) {
        boolean empty = player.getMainHandItem().isEmpty();
        boolean sneaking = player.isShiftKeyDown();
        boolean aiming = data.getBoolean("fiskheroes:aiming");
        for (ModifierEntry entry : HeroHelper.getActiveModifiers(hero, proxy)) {
            IHeroModifier modifier = ModifierRegistry.get(entry.getBaseId());
            String bind = switch (entry.getBaseId().getPath()) {
                case "fireball", "lightning_cast" -> !onBlock && empty && !sneaking && !aiming ? "SHOOT" : null;
                case "icicles" -> !onBlock && empty && !sneaking && !data.getBoolean("fiskheroes:cryo_charging")
                        ? "SHOOT" : null;
                case "cactus_recruitment" -> !sneaking ? "RECRUIT_CACTUS" : null;
                default -> null;
            };
            if (modifier instanceof com.fiskmods.heroes.common.hero.modifier.EnergyManipulationModifier energy) {
                if (!onBlock) {
                    energy.discharge(player, hero, entry, data);
                }
            } else if (modifier instanceof com.fiskmods.heroes.common.hero.modifier.combat.SpikeBurstModifier spikes) {
                if (!onBlock && empty) {
                    spikes.cone(player, entry, data);
                }
            } else if (bind != null) {
                modifier.onKeyBind(player, hero, entry, data, bind, true);
            } else if (onBlock && data.getBoolean("fiskheroes:key_earthquake")
                    && "earthquake".equals(entry.getBaseId().getPath())) {
                BlockHitResult hit = target(player);
                if (hit != null && CombatModifiers.EARTHQUAKE.triggerEarthquake(player, entry, data,
                        hit.getBlockPos().getCenter())) {
                    player.swing(InteractionHand.MAIN_HAND, true);
                }
            } else if (onBlock && data.getBoolean("fiskheroes:key_ground_smash")
                    && "ground_smash".equals(entry.getBaseId().getPath())) {
                BlockHitResult hit = target(player);
                if (hit != null && CombatModifiers.GROUND_SMASH.triggerSmash(player, entry, data, hit.getBlockPos())) {
                    player.swing(InteractionHand.MAIN_HAND, true);
                }
            }
        }
    }

    private static BlockHitResult target(ServerPlayer player) {
        return player.pick(player.getBlockReach() + 1.0, 1.0f, false) instanceof BlockHitResult hit
                && hit.getType() == HitResult.Type.BLOCK ? hit : null;
    }
}

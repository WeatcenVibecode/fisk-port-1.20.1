package com.fiskmods.fisktag;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

import javax.annotation.Nullable;
import java.util.List;

/**
 * FiskTag tactical equipment items (Energy Shield Projector & Tag Pulse Grenade).
 */
public class FiskTagEquipmentItem extends Item {
    public enum Kind {
        SHIELD_PROJECTOR,
        PULSE_GRENADE
    }

    private final Kind kind;

    public FiskTagEquipmentItem(Kind kind, Properties properties) {
        super(properties);
        this.kind = kind;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.getCooldowns().isOnCooldown(this)) {
            return InteractionResultHolder.fail(stack);
        }

        if (!level.isClientSide && level instanceof ServerLevel serverLevel) {
            if (kind == Kind.SHIELD_PROJECTOR) {
                FiskTagPlayerStats stats = FiskTagGameManager.getMatch().getPlayer(player.getUUID());
                if (stats != null) {
                    stats.setShieldHealth(2.0f);
                }
                player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 100, 1, false, false));
                serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.7f, 1.4f);
                player.getCooldowns().addCooldown(this, 160);
            } else {
                var targetCenter = player.getEyePosition().add(player.getLookAngle().scale(8.0));
                AABB area = new AABB(targetCenter, targetCenter).inflate(4.5);
                FiskTagMatch match = FiskTagGameManager.getMatch();
                for (LivingEntity target : serverLevel.getEntitiesOfClass(LivingEntity.class, area, e -> e != player)) {
                    if (target instanceof ServerPlayer victim && match.getState() == FiskTagMatch.State.ACTIVE) {
                        match.recordHit(player.getUUID(), victim.getUUID(), false, 2.0f);
                    } else {
                        target.hurt(serverLevel.damageSources().playerAttack(player), 4.0f);
                    }
                }
                serverLevel.explode(player, targetCenter.x, targetCenter.y, targetCenter.z, 2.5f, Level.ExplosionInteraction.NONE);
                player.getCooldowns().addCooldown(this, 120);
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        if (kind == Kind.SHIELD_PROJECTOR) {
            tooltip.add(Component.literal("Projects temporary FiskTag energy shield").withStyle(s -> s.withColor(0x55FFFF)));
        } else {
            tooltip.add(Component.literal("Detonates a laser-tag AoE pulse").withStyle(s -> s.withColor(0xFFAA15)));
        }
    }
}

package com.fiskmods.heroes.common.hero.modifier;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.entity.SentryEntity;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.fiskmods.heroes.common.hero.modifier.combat.CombatHelper;
import com.google.gson.JsonObject;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/**
 * {@code fiskheroes:cactus_recruitment} — Converts a targeted cactus column into an allied cactus minion.
 */
public class CactusRecruitmentModifier implements IHeroModifier {
    public static final String KEY_COOLDOWN = "fiskheroes:cactus_recruit_cooldown";

    private static final ResourceLocation ID = new ResourceLocation("fiskheroes", "cactus_recruitment");

    @Override
    public ResourceLocation getId() {
        return ID;
    }

    @Override
    public void tick(@Nullable net.minecraft.world.entity.LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data) {
        if (data == null) {
            return;
        }
        int cd = data.getInt(KEY_COOLDOWN);
        if (cd > 0) {
            data.set(KEY_COOLDOWN, cd - 1, false);
        }
    }

    @Override
    public void onKeyBind(@Nullable ServerPlayer player, Hero hero, ModifierEntry entry, IHeroData data, String keyBindId, boolean pressed) {
        if (data == null || !pressed || (!"AIM".equals(keyBindId) && !"RECRUIT_CACTUS".equals(keyBindId))) {
            return;
        }
        if (data.getInt(KEY_COOLDOWN) > 0) {
            return;
        }

        JsonObject cfg = entry != null ? entry.getConfig() : null;
        double range = CombatHelper.getDouble(cfg, "range", 16.0);
        int cooldownSeconds = Math.max(1, CombatHelper.getInt(cfg, "cooldownTime", 5));
        int cooldownTicks = cooldownSeconds * 20;

        if (player == null) {
            data.set(KEY_COOLDOWN, cooldownTicks, true);
            return;
        }

        Level level = player.level();
        Vec3 start = player.getEyePosition();
        Vec3 end = start.add(player.getLookAngle().normalize().scale(range));
        BlockHitResult hit = level.clip(new ClipContext(start, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        if (hit.getType() != HitResult.Type.BLOCK) {
            return;
        }

        BlockPos hitPos = hit.getBlockPos();
        if (!level.getBlockState(hitPos).is(Blocks.CACTUS)) {
            return;
        }

        int yMin = hitPos.getY();
        while (yMin > level.getMinBuildHeight() && level.getBlockState(new BlockPos(hitPos.getX(), yMin - 1, hitPos.getZ())).is(Blocks.CACTUS)) {
            yMin--;
        }
        int yMax = hitPos.getY();
        while (yMax < level.getMaxBuildHeight() - 1 && level.getBlockState(new BlockPos(hitPos.getX(), yMax + 1, hitPos.getZ())).is(Blocks.CACTUS)) {
            yMax++;
        }

        int height = Math.max(1, yMax - yMin + 1);
        for (int y = yMax; y >= yMin; y--) {
            level.removeBlock(new BlockPos(hitPos.getX(), y, hitPos.getZ()), false);
        }

        Vec3 targetCenter = new Vec3(hitPos.getX() + 0.5, yMin + height * 0.5, hitPos.getZ() + 0.5);
        CombatHelper.spawnParticleLine(level, ParticleTypes.HAPPY_VILLAGER, start, targetCenter,
                Math.max(8, (int) (start.distanceTo(targetCenter) * 3.0)));
        CombatHelper.playConfiguredSound(player, cfg, "RECRUIT", 0.9f, 1.0f);
        level.playSound(null, hitPos.getX() + 0.5, yMin, hitPos.getZ() + 0.5,
                SoundEvents.WOOD_BREAK, SoundSource.BLOCKS, 0.8f, 1.0f);

        SentryEntity minion = new SentryEntity(level, player, "fiskheroes:senor_cactus");
        minion.equipHeroArmor("fiskheroes:senor_cactus");
        minion.moveTo(hitPos.getX() + 0.5, yMin, hitPos.getZ() + 0.5, player.getYRot() + 180.0f, 0.0f);
        minion.setCustomName(Component.literal("Señor Cactus Minion"));
        AttributeInstance maxHealth = minion.getAttribute(Attributes.MAX_HEALTH);
        if (maxHealth != null) {
            double hp = Math.max(20.0, 20.0 * height);
            maxHealth.setBaseValue(hp);
            minion.setHealth((float) hp);
        }
        level.addFreshEntity(minion);

        data.set(KEY_COOLDOWN, cooldownTicks, true);
    }
}

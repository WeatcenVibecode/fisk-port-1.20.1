package com.fiskmods.heroes.common.world.moon;

import com.fiskmods.heroes.FiskHeroesMod;
import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.hero.HeroHelper;
import com.fiskmods.heroes.common.hero.modifier.movement.SizeManipulationModifier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * The quantum realm: whoever stays shrunk for a minute falls into it (original {@code CommonSuitHandler}), and leaves
 * through a density anomaly, back to where they came from.
 */
@Mod.EventBusSubscriber(modid = FiskHeroesMod.MOD_ID)
public final class QuantumRealm {
    public static final ResourceKey<Level> LEVEL =
            ResourceKey.create(Registries.DIMENSION, new ResourceLocation(FiskHeroesMod.MOD_ID, "quantum_realm"));

    /** Original {@code Rule.TICKS_QRTIMER}. */
    private static final int TICKS = 1200;
    /** Original {@code qrSpread}. */
    private static final int SPREAD = 8000;
    private static final String TIMER = "fiskheroesQrTimer";
    private static final String ORIGIN = "fiskheroesQrOrigin";

    private QuantumRealm() {}

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)
                || player.level().dimension() == LEVEL) {
            return;
        }
        var hero = HeroHelper.getHero(player);
        float normal = SizeManipulationModifier.getDefaultScale(hero);
        boolean shrunk = hero != null && HeroDataProvider.get(player)
                .map(data -> data.getRaw(SizeManipulationModifier.DATA_SCALE) != null
                        && data.getFloat(SizeManipulationModifier.DATA_SCALE) > 0.0f
                        && data.getFloat(SizeManipulationModifier.DATA_SCALE) < normal - 1.0e-3f)
                .orElse(false);
        CompoundTag tag = player.getPersistentData();
        int timer = Math.max(0, Math.min(TICKS, tag.getInt(TIMER) + (shrunk ? 1 : -1)));
        tag.putInt(TIMER, timer);
        if (timer >= TICKS) {
            cross(player);
        }
    }

    /** Nothing can be mined in there. */
    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (event.getPlayer().level().dimension() == LEVEL && !event.getPlayer().isCreative()) {
            event.setCanceled(true);
        }
    }

    /** Original {@code SHHelper.setInQuantumRealm}: in from anywhere, or back out from inside. */
    public static void cross(ServerPlayer player) {
        boolean leaving = player.level().dimension() == LEVEL;
        CompoundTag tag = player.getPersistentData();
        CompoundTag stored = tag.getCompound(ORIGIN);
        CompoundTag here = new CompoundTag();
        here.putString("dimension", player.level().dimension().location().toString());
        here.putInt("x", player.getBlockX());
        here.putInt("y", player.getBlockY());
        here.putInt("z", player.getBlockZ());

        ServerLevel target = null;
        BlockPos pos = null;
        ResourceLocation saved = ResourceLocation.tryParse(stored.getString("dimension"));
        if (saved != null && !stored.getString("dimension").isEmpty()
                && leaving != LEVEL.location().equals(saved)) {
            target = player.server.getLevel(ResourceKey.create(Registries.DIMENSION, saved));
            pos = new BlockPos(stored.getInt("x"), stored.getInt("y"), stored.getInt("z"));
        }
        if (target == null) {
            var random = player.getRandom();
            target = leaving ? player.server.overworld() : player.server.getLevel(LEVEL);
            pos = leaving ? player.server.overworld().getSharedSpawnPos()
                    : new BlockPos(random.nextInt(SPREAD * 2 + 1) - SPREAD, 32 + random.nextInt(192),
                            random.nextInt(SPREAD * 2 + 1) - SPREAD);
        }
        if (target == null) {
            return;
        }
        tag.put(ORIGIN, here);
        tag.putInt(TIMER, 0);
        target.getChunk(pos.getX() >> 4, pos.getZ() >> 4);
        if (!leaving) {
            // Room to arrive in
            for (BlockPos clear : BlockPos.betweenClosed(pos.offset(-2, 0, -2), pos.offset(2, 3, 2))) {
                target.setBlock(clear, Blocks.AIR.defaultBlockState(), 2);
            }
        }
        player.setPortalCooldown();
        player.teleportTo(target, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, player.getYRot(), player.getXRot());
        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance = 0.0f;
        HeroDataProvider.get(player).ifPresent(data -> {
            var hero = HeroHelper.getHero(player);
            float normal = SizeManipulationModifier.getDefaultScale(hero);
            data.set(SizeManipulationModifier.DATA_SIZE_STATE, 0, true);
            data.set(SizeManipulationModifier.DATA_SCALE, normal, true);
            player.refreshDimensions();
        });
    }
}

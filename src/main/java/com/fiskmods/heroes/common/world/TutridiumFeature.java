package com.fiskmods.heroes.common.world;

import com.fiskmods.heroes.FiskHeroesMod;
import com.fiskmods.heroes.common.block.BlocksItemsModule;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

/** The original {@code WorldGenTutridium}: one gem ore in a ragged shell of tutridium stone. */
public class TutridiumFeature extends Feature<OreConfiguration> {
    private static final DeferredRegister<Feature<?>> FEATURES =
            DeferredRegister.create(ForgeRegistries.FEATURES, FiskHeroesMod.MOD_ID);

    static {
        FEATURES.register("tutridium_ore", TutridiumFeature::new);
    }

    private TutridiumFeature() {
        super(OreConfiguration.CODEC);
    }

    public static void register(IEventBus modBus) {
        FEATURES.register(modBus);
    }

    @Override
    public boolean place(FeaturePlaceContext<OreConfiguration> context) {
        RandomSource random = context.random();
        BlockState there = context.level().getBlockState(context.origin());
        for (OreConfiguration.TargetBlockState target : context.config().targetStates) {
            if (target.target.test(there, random)) {
                context.level().setBlock(context.origin(), target.state, 2);
                shell(context, context.origin(), 0);
                return true;
            }
        }
        return false;
    }

    private static void shell(FeaturePlaceContext<OreConfiguration> context, BlockPos from, int depth) {
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        for (Direction side : Direction.values()) {
            if (depth >= random.nextFloat() * 1.5f) {
                continue;
            }
            BlockPos at = from.relative(side);
            BlockState there = level.getBlockState(at);
            if (context.config().targetStates.stream().noneMatch(target -> target.target.test(there, random))) {
                continue;
            }
            if (random.nextInt(4) == 0) {
                level.setBlock(at, BlocksItemsModule.TUTRIDIUM_STONE.get().defaultBlockState(), 2);
            }
            shell(context, at, depth + 1);
        }
    }
}

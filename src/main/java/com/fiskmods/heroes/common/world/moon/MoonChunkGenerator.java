package com.fiskmods.heroes.common.world.moon;

import com.fiskmods.heroes.common.block.BlocksItemsModule;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.Noises;
import net.minecraft.world.level.levelgen.PositionalRandomFactory;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.synth.NormalNoise;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

/**
 * The Moon (original {@code ChunkProviderMoon}): a high airless plain of lunar soil over rock, with the rare wide
 * bowls of {@code MapGenMoonCrater} and ores underground.
 */
public class MoonChunkGenerator extends ChunkGenerator {
    public static final Codec<MoonChunkGenerator> CODEC = RecordCodecBuilder.create(instance -> instance
            .group(BiomeSource.CODEC.fieldOf("biome_source").forGetter(generator -> generator.biomeSource))
            .apply(instance, MoonChunkGenerator::new));

    private static final int HEIGHT = 256;
    private static final int BASE = 100;
    /** The widest crater reaches this many chunks from its middle. */
    private static final int REACH = 11;

    private record Crater(double x, double z, double floor, double radius, double depth) {}

    public MoonChunkGenerator(BiomeSource biomes) {
        super(biomes);
    }

    @Override
    protected Codec<? extends ChunkGenerator> codec() {
        return CODEC;
    }

    private static PositionalRandomFactory random(RandomState state) {
        return state.getOrCreateRandomFactory(new ResourceLocation("fiskheroes", "moon"));
    }

    private static List<Crater> craters(RandomState state, int chunkX, int chunkZ) {
        PositionalRandomFactory factory = random(state);
        List<Crater> craters = new ArrayList<>();
        for (int cx = chunkX - REACH; cx <= chunkX + REACH; cx++) {
            for (int cz = chunkZ - REACH; cz <= chunkZ + REACH; cz++) {
                RandomSource random = factory.at(cx, 7, cz);
                if (random.nextInt(500) != 0) {
                    continue;
                }
                float size = 32.0f + random.nextFloat() * 128.0f;
                double x = cx * 16 + random.nextInt(16);
                double z = cz * 16 + random.nextInt(16);
                double y = BASE - random.nextInt((int) (size / 6.0f));
                double radius = 1.5 + size;
                craters.add(new Crater(x, z, y, radius, radius * (0.125 + random.nextDouble() / 4.0)));
            }
        }
        return craters;
    }

    /** The highest solid block of a column. */
    private static int surface(RandomState state, List<Crater> craters, int x, int z) {
        NormalNoise noise = state.getOrCreateNoise(Noises.SURFACE);
        double height = BASE + noise.getValue(x * 0.35, 0.0, z * 0.35) * 5.0 + noise.getValue(x * 2.0, 31.0, z * 2.0);
        for (Crater crater : craters) {
            double dx = x + 0.5 - crater.x;
            double dz = z + 0.5 - crater.z;
            double r2 = (dx * dx + dz * dz) / (crater.radius * crater.radius);
            if (r2 < 1.0) {
                height = Math.min(height, crater.floor + crater.depth * r2);
            }
        }
        return Math.max(8, Math.min(HEIGHT - 8, (int) height));
    }

    @Override
    public CompletableFuture<ChunkAccess> fillFromNoise(Executor executor, Blender blender, RandomState state,
                                                        StructureManager structures, ChunkAccess chunk) {
        int chunkX = chunk.getPos().x;
        int chunkZ = chunk.getPos().z;
        List<Crater> craters = craters(state, chunkX, chunkZ);
        RandomSource random = random(state).at(chunkX, 0, chunkZ);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        Heightmap floor = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
        Heightmap top = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                int surface = surface(state, craters, chunkX * 16 + x, chunkZ * 16 + z);
                int filler = 3 + random.nextInt(3);
                for (int y = 0; y <= surface; y++) {
                    BlockState block = y <= random.nextInt(5) ? Blocks.BEDROCK.defaultBlockState()
                            : y == surface ? BlocksItemsModule.LUNAR_SOIL.get().defaultBlockState()
                            : y >= surface - filler ? BlocksItemsModule.COMPACTED_LUNAR_SOIL.get().defaultBlockState()
                            : BlocksItemsModule.LUNAR_ROCK.get().defaultBlockState();
                    chunk.setBlockState(pos.set(x, y, z), block, false);
                    floor.update(x, y, z, block);
                    top.update(x, y, z, block);
                }
            }
        }
        veins(chunk, random, BlocksItemsModule.LUNAR_IRON_ORE.get().defaultBlockState(), 16, 8, 64);
        veins(chunk, random, BlocksItemsModule.LUNAR_TITANIUM_ORE.get().defaultBlockState(), 10, 6, 48);
        veins(chunk, random, BlocksItemsModule.LUNAR_REDSTONE_ORE.get().defaultBlockState(), 6, 6, 16);
        veins(chunk, random, BlocksItemsModule.LUNAR_OLIVINE_ORE.get().defaultBlockState(), 2, 5, 40);
        return CompletableFuture.completedFuture(chunk);
    }

    /** Short random walks through the rock, kept inside the chunk. */
    private static void veins(ChunkAccess chunk, RandomSource random, BlockState ore, int count, int size, int maxY) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int i = 0; i < count; i++) {
            int x = random.nextInt(16);
            int y = 5 + random.nextInt(maxY - 5);
            int z = random.nextInt(16);
            for (int j = 0; j < size; j++) {
                if (chunk.getBlockState(pos.set(x, y, z)).is(BlocksItemsModule.LUNAR_ROCK.get())) {
                    chunk.setBlockState(pos, ore, false);
                }
                switch (random.nextInt(3)) {
                    case 0 -> x = Math.max(0, Math.min(15, x + (random.nextBoolean() ? 1 : -1)));
                    case 1 -> y = Math.max(5, y + (random.nextBoolean() ? 1 : -1));
                    default -> z = Math.max(0, Math.min(15, z + (random.nextBoolean() ? 1 : -1)));
                }
            }
        }
    }

    @Override
    public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor level, RandomState state) {
        return surface(state, craters(state, x >> 4, z >> 4), x, z) + 1;
    }

    @Override
    public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState state) {
        int height = getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, state);
        BlockState[] column = new BlockState[height];
        java.util.Arrays.fill(column, BlocksItemsModule.LUNAR_ROCK.get().defaultBlockState());
        return new NoiseColumn(0, column);
    }

    @Override
    public void applyCarvers(WorldGenRegion region, long seed, RandomState state, BiomeManager biomes,
                             StructureManager structures, ChunkAccess chunk, GenerationStep.Carving step) {
    }

    @Override
    public void buildSurface(WorldGenRegion region, StructureManager structures, RandomState state, ChunkAccess chunk) {
    }

    @Override
    public void spawnOriginalMobs(WorldGenRegion region) {
    }

    @Override
    public int getGenDepth() {
        return HEIGHT;
    }

    @Override
    public int getSeaLevel() {
        return 0;
    }

    @Override
    public int getMinY() {
        return 0;
    }

    @Override
    public void addDebugScreenInfo(List<String> info, RandomState state, BlockPos pos) {
    }
}

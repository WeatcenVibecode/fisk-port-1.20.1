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

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

/**
 * Original {@code ChunkProviderQR}: endless shells of quantum matter with veins of the unstable kind, closed by
 * bedrock above and below, and here and there a density anomaly to leave by.
 */
public class QuantumChunkGenerator extends ChunkGenerator {
    public static final Codec<QuantumChunkGenerator> CODEC = RecordCodecBuilder.create(instance -> instance
            .group(BiomeSource.CODEC.fieldOf("biome_source").forGetter(generator -> generator.biomeSource))
            .apply(instance, QuantumChunkGenerator::new));

    private static final int HEIGHT = 256;

    public QuantumChunkGenerator(BiomeSource biomes) {
        super(biomes);
    }

    @Override
    protected Codec<? extends ChunkGenerator> codec() {
        return CODEC;
    }

    private static boolean solid(NormalNoise noise, int x, int y, int z) {
        double shell = Math.cos(noise.getValue(x * 0.3, y * 0.45, z * 0.3) * Math.PI * 4.0);
        return shell - 0.1 * Math.max(Math.max(16 - y, y - 240), 0) < -0.4;
    }

    @Override
    public CompletableFuture<ChunkAccess> fillFromNoise(Executor executor, Blender blender, RandomState state,
                                                        StructureManager structures, ChunkAccess chunk) {
        int chunkX = chunk.getPos().x;
        int chunkZ = chunk.getPos().z;
        NormalNoise shells = state.getOrCreateNoise(Noises.SURFACE);
        RandomSource random = state.getOrCreateRandomFactory(new ResourceLocation("fiskheroes", "quantum_realm"))
                .at(chunkX, 0, chunkZ);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                int wx = chunkX * 16 + x;
                int wz = chunkZ * 16 + z;
                for (int y = 0; y < HEIGHT; y++) {
                    if (y == 0 || y == HEIGHT - 1) {
                        chunk.setBlockState(pos.set(x, y, z), Blocks.BEDROCK.defaultBlockState(), false);
                    } else if (y == 1 || solid(shells, wx, y, wz)) {
                        chunk.setBlockState(pos.set(x, y, z), BlocksItemsModule.QUANTUM_MATTER.get().defaultBlockState(), false);
                    }
                }
            }
        }
        // Original: 24 long veins and 32 small blobs of the glowing kind in every chunk
        for (int i = 0; i < 56; i++) {
            vein(chunk, random, pos, random.nextInt(16), i < 24 ? 16 + random.nextInt(240) : random.nextInt(256),
                    random.nextInt(16), i < 24 ? 16 : 8,
                    (i < 24 ? BlocksItemsModule.UNSTABLE_QUANTUM_MATTER : BlocksItemsModule.TACHYONIC_PARTICLE_CORE).get());
        }
        for (int i = 0; i < 10; i++) {
            vein(chunk, random, pos, random.nextInt(16), random.nextInt(256), random.nextInt(16), 3,
                    BlocksItemsModule.TUTRITE_ORE.get());
        }
        // Original: a chunk in sixteen holds an anomaly
        if (random.nextInt(16) == 0) {
            int x = 1 + random.nextInt(14);
            int z = 1 + random.nextInt(14);
            int y = 16 + random.nextInt(224);
            chunk.setBlockState(pos.set(x, y, z), BlocksItemsModule.DENSITY_ANOMALY.get().defaultBlockState(), false);
        }
        return CompletableFuture.completedFuture(chunk);
    }

    /** A wandering thread of unstable matter through the stable one, kept inside the chunk. */
    private static void vein(ChunkAccess chunk, RandomSource random, BlockPos.MutableBlockPos pos, int x, int y, int z,
                             int size, net.minecraft.world.level.block.Block block) {
        for (int i = 0; i < size; i++) {
            if (x >= 0 && x < 16 && z >= 0 && z < 16 && y > 1 && y < HEIGHT - 1
                    && chunk.getBlockState(pos.set(x, y, z)).is(BlocksItemsModule.QUANTUM_MATTER.get())) {
                chunk.setBlockState(pos, block.defaultBlockState(), false);
            }
            x += random.nextInt(3) - 1;
            y += random.nextInt(3) - 1;
            z += random.nextInt(3) - 1;
        }
    }

    @Override
    public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor level, RandomState state) {
        return HEIGHT;
    }

    @Override
    public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState state) {
        return new NoiseColumn(0, new BlockState[0]);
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

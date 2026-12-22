package com.fiskmods.heroes.common.world.moon;

import com.fiskmods.heroes.common.block.BlocksItemsModule;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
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
        ravines(chunk, state);
        veins(chunk, random, BlocksItemsModule.LUNAR_IRON_ORE.get().defaultBlockState(), 16, 8, 64);
        veins(chunk, random, BlocksItemsModule.LUNAR_TITANIUM_ORE.get().defaultBlockState(), 10, 6, 48);
        veins(chunk, random, BlocksItemsModule.LUNAR_REDSTONE_ORE.get().defaultBlockState(), 6, 6, 16);
        veins(chunk, random, BlocksItemsModule.LUNAR_OLIVINE_ORE.get().defaultBlockState(), 2, 5, 40);
        moonshrooms(chunk, random);
        return CompletableFuture.completedFuture(chunk);
    }

    /** Original {@code MapGenMoonRavine}: a chunk in two hundred starts a long winding cleft. */
    private static void ravines(ChunkAccess chunk, RandomState state) {
        PositionalRandomFactory factory = random(state);
        int chunkX = chunk.getPos().x;
        int chunkZ = chunk.getPos().z;
        for (int cx = chunkX - 8; cx <= chunkX + 8; cx++) {
            for (int cz = chunkZ - 8; cz <= chunkZ + 8; cz++) {
                RandomSource random = factory.at(cx, 11, cz);
                if (random.nextInt(200) == 0) {
                    double x = cx * 16 + random.nextInt(16);
                    double y = random.nextInt(random.nextInt(90) + 8) + 40;
                    double z = cz * 16 + random.nextInt(16);
                    float yaw = random.nextFloat() * (float) Math.PI * 2.0f;
                    float pitch = (random.nextFloat() - 0.5f) * 2.0f / 8.0f;
                    float width = (random.nextFloat() * 2.0f + random.nextFloat()) * 2.0f;
                    ravine(chunk, RandomSource.create(random.nextLong()), x, y, z, width, yaw, pitch);
                }
            }
        }
    }

    private static void ravine(ChunkAccess chunk, RandomSource random, double x, double y, double z, float width,
                               float yaw, float pitch) {
        int chunkX = chunk.getPos().x;
        int chunkZ = chunk.getPos().z;
        double middleX = chunkX * 16 + 8;
        double middleZ = chunkZ * 16 + 8;
        int length = 7 * 16 - random.nextInt(7 * 16 / 4);
        float yawDrift = 0.0f;
        float pitchDrift = 0.0f;
        float[] ledges = new float[HEIGHT];
        float ledge = 1.0f;
        for (int i = 0; i < HEIGHT; i++) {
            if (i == 0 || random.nextInt(3) == 0) {
                ledge = 1.0f + random.nextFloat() * random.nextFloat();
            }
            ledges[i] = ledge * ledge;
        }
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int step = 0; step < length; step++) {
            double across = 1.5 + Mth.sin(step * (float) Math.PI / length) * width;
            double down = across * 3.0;
            across *= random.nextFloat() * 0.25 + 0.75;
            down *= random.nextFloat() * 0.25 + 0.75;
            x += Mth.cos(yaw) * Mth.cos(pitch);
            y += Mth.sin(pitch);
            z += Mth.sin(yaw) * Mth.cos(pitch);
            pitch = pitch * 0.7f + pitchDrift * 0.05f;
            yaw += yawDrift * 0.05f;
            pitchDrift = pitchDrift * 0.8f + (random.nextFloat() - random.nextFloat()) * random.nextFloat() * 2.0f;
            yawDrift = yawDrift * 0.5f + (random.nextFloat() - random.nextFloat()) * random.nextFloat() * 4.0f;
            if (random.nextInt(4) == 0 || Math.abs(x - middleX) > 16.0 + across * 2.0
                    || Math.abs(z - middleZ) > 16.0 + across * 2.0) {
                continue;
            }
            int minX = Math.max(0, Mth.floor(x - across) - chunkX * 16 - 1);
            int maxX = Math.min(16, Mth.floor(x + across) - chunkX * 16 + 1);
            int minZ = Math.max(0, Mth.floor(z - across) - chunkZ * 16 - 1);
            int maxZ = Math.min(16, Mth.floor(z + across) - chunkZ * 16 + 1);
            int minY = Math.max(6, Mth.floor(y - down) - 1);
            int maxY = Math.min(248, Mth.floor(y + down) + 1);
            for (int bx = minX; bx < maxX; bx++) {
                double dx = (bx + chunkX * 16 + 0.5 - x) / across;
                for (int bz = minZ; bz < maxZ; bz++) {
                    double dz = (bz + chunkZ * 16 + 0.5 - z) / across;
                    if (dx * dx + dz * dz >= 1.0) {
                        continue;
                    }
                    for (int by = maxY - 1; by >= minY; by--) {
                        double dy = (by + 0.5 - y) / down;
                        double shallow = 1.0 - Math.min((by - 5) / 48.0, 1.0);
                        if ((dx * dx + dz * dz) * ledges[by] + dy * dy / 6.0 < 1.0 - shallow * shallow
                                && !chunk.getBlockState(pos.set(bx, by, bz)).is(Blocks.BEDROCK)) {
                            chunk.setBlockState(pos, Blocks.AIR.defaultBlockState(), false);
                        }
                    }
                }
            }
        }
    }

    /** Patches of small mushrooms on whatever lunar floor lies open below the plain. */
    private static void moonshrooms(ChunkAccess chunk, RandomSource random) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int i = 0; i < 32; i++) {
            int x = random.nextInt(16);
            int z = random.nextInt(16);
            int y = 4 + random.nextInt(48) + random.nextInt(4) * random.nextInt(8);
            for (int j = 0; j < 32; j++) {
                int px = x + random.nextInt(8) - random.nextInt(8);
                int py = y + random.nextInt(4) - random.nextInt(4);
                int pz = z + random.nextInt(8) - random.nextInt(8);
                if (px >= 0 && px < 16 && pz >= 0 && pz < 16 && py > 1
                        && chunk.getBlockState(pos.set(px, py, pz)).isAir()
                        && MoonshroomBlock.isLunar(chunk.getBlockState(pos.below()))) {
                    chunk.setBlockState(pos.set(px, py, pz), BlocksItemsModule.MOONSHROOM.get().defaultBlockState()
                            .setValue(MoonshroomBlock.SHAPE, random.nextInt(5)), false);
                }
            }
        }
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

package com.fiskmods.heroes.common.world.nexus;

import com.fiskmods.heroes.common.block.BlocksItemsModule;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/** Original {@code StructureNexus}, block for block. */
public class NexusPiece extends StructurePiece {
    private static final int WALL = 5;
    /** The widest it gets: rooms of up to 9 and a shell of 5 around them. */
    private static final int REACH = 15;
    /** 1.7.10 stair metadata 0 to 3. */
    private static final Direction[] STAIRS = {Direction.EAST, Direction.WEST, Direction.SOUTH, Direction.NORTH};

    private final BlockPos center;
    private final long seed;

    NexusPiece(BlockPos center, long seed) {
        super(EternityNexus.PIECE.get(), 0, new BoundingBox(center.getX() - REACH, center.getY() - 1 - WALL,
                center.getZ() - REACH, center.getX() + REACH, center.getY() + 8 + WALL, center.getZ() + REACH));
        this.center = center;
        this.seed = seed;
    }

    NexusPiece(CompoundTag tag) {
        super(EternityNexus.PIECE.get(), tag);
        this.center = new BlockPos(tag.getInt("X"), tag.getInt("Y"), tag.getInt("Z"));
        this.seed = tag.getLong("Seed");
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putInt("X", center.getX());
        tag.putInt("Y", center.getY());
        tag.putInt("Z", center.getZ());
        tag.putLong("Seed", seed);
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator,
                            RandomSource ignored, BoundingBox box, ChunkPos chunk, BlockPos pivot) {
        // Every chunk runs the whole build from the same seed and keeps only its own blocks
        new Builder(level, box, RandomSource.create(seed)).build();
    }

    private final class Builder {
        private final WorldGenLevel level;
        private final BoundingBox box;
        private final RandomSource random;
        private boolean mirrorX;
        private boolean mirrorZ;

        private Builder(WorldGenLevel level, BoundingBox box, RandomSource random) {
            this.level = level;
            this.box = box;
            this.random = random;
        }

        private void build() {
            int height = 7 + random.nextInt(2);
            int xR = 7 + random.nextInt(3);
            int zR = 7 + random.nextInt(3);
            int minX = -xR - 1;
            int minZ = -zR - 1;
            int maxX = xR + 1;
            int maxZ = zR + 1;
            BlockState stone = BlocksItemsModule.ETERNIUM_STONE.get().defaultBlockState();
            BlockState bricks = BlocksItemsModule.NEXUS_BRICKS.get().defaultBlockState();

            for (int x = minX - WALL; x <= maxX + WALL; x++) {
                for (int y = -1 - WALL; y <= height + WALL; y++) {
                    for (int z = minZ - WALL; z <= maxZ + WALL; z++) {
                        boolean outside = x < minX || y < -1 || z < minZ || x > maxX || y > height || z > maxZ;
                        if (x != minX && y != -1 && z != minZ && x != maxX && y != height && z != maxZ) {
                            if (outside) {
                                // The shell thins out the farther it is from the room
                                int i = Math.max(Math.max(Math.max(minX - x, 0), Math.max(-1 - y, minZ - z)),
                                        Math.max(Math.max(x - maxX, y - height), z - maxZ));
                                if (i <= random.nextInt(WALL)) {
                                    set(x, y, z, stone);
                                }
                            } else {
                                set(x, y, z, Blocks.AIR.defaultBlockState());
                            }
                        } else if (!outside) {
                            set(x, y, z, stone);
                        }
                    }
                }
            }

            for (int i = 0; i <= height - 7; i++) {
                set(0, 3 + i, 0, BlocksItemsModule.SUPERCHARGED_ETERNIUM.get().defaultBlockState());
            }

            for (int x = minX + 1; x < maxX; x++) {
                for (int z = minZ + 1; z < maxZ; z++) {
                    set(x, 0, z, BlocksItemsModule.NEXUS_SOIL.get().defaultBlockState());
                    set(x, height - 1, z, slab(true));
                    if (x == 0 || z == 0) {
                        set(x, 1, z, bricks);
                        set(x, height - 1, z, bricks);
                        if (x == 0) {
                            mirror(true, false);
                            set(x + 1, 1, z, stairs(1));
                        } else {
                            mirror(false, true);
                            set(x, 1, z + 1, stairs(3));
                        }
                        mirror(false, false);
                    }
                }
            }

            for (int x = -2; x <= 2; x++) {
                for (int z = -2; z <= 2; z++) {
                    set(x, 1, z, bricks);
                    set(x, height - 1, z, bricks);
                }
            }

            set(0, 2, 0, bricks);
            mirror(true, true);
            set(1, 2, 0, bricks);
            set(1, 2, 1, slab(false));
            set(2, 2, 0, stairs(1));
            set(4, 1, 4, slab(false));
            set(4, 1, 3, stairs(0));
            set(3, 1, 4, stairs(2));
            set(6, 1, 3, stairs(1));
            set(3, 1, 6, stairs(3));
            for (int i = 1; i < height; i++) {
                set(5, i, 3, bricks);
                set(3, i, 5, bricks);
            }

            mirror(true, false);
            for (int i = 1; i < height; i++) {
                set(xR, height - i, zR, Blocks.LAVA.defaultBlockState());
                set(xR, height - i, -zR, Blocks.LAVA.defaultBlockState());
            }
            for (int i = 0; i <= 4; i += 4) {
                int y = i > 0 ? height - 1 : 1;
                set(xR - 1, y, zR, stairs(i));
                set(xR, y, zR - 1, stairs(i + 2));
                set(xR - 1, y, -zR, stairs(i));
                set(xR, y, -zR + 1, stairs(i + 3));
            }
        }

        private void mirror(boolean x, boolean z) {
            mirrorX = x;
            mirrorZ = z;
        }

        private void set(int x, int y, int z, BlockState state) {
            if (mirrorX && mirrorZ) {
                if (x != 0 || z != 0) {
                    place(z, y, -x, state.rotate(Rotation.COUNTERCLOCKWISE_90));
                    place(-z, y, x, state.rotate(Rotation.CLOCKWISE_90));
                    place(-x, y, -z, state.rotate(Rotation.CLOCKWISE_180));
                }
            } else {
                if (mirrorX && x != 0) {
                    place(-x, y, z, state.mirror(Mirror.FRONT_BACK));
                }
                if (mirrorZ && z != 0) {
                    place(x, y, -z, state.mirror(Mirror.LEFT_RIGHT));
                }
            }
            place(x, y, z, state);
        }

        /** Some of the brickwork has crumbled into steps and slabs. */
        private void place(int x, int y, int z, BlockState state) {
            Block block = state.getBlock();
            if (block == BlocksItemsModule.NEXUS_BRICKS.get() && random.nextFloat() < 0.15f) {
                state = random.nextFloat() < 0.25f ? slab(random.nextBoolean()) : stairs(random.nextInt(8));
            } else if (block == BlocksItemsModule.NEXUS_BRICK_STAIRS.get() && random.nextFloat() < 0.15f) {
                state = slab(state.getValue(StairBlock.HALF) == Half.TOP);
            }
            BlockPos pos = center.offset(x, y, z);
            if (box.isInside(pos) && level.getBlockState(pos).getDestroySpeed(level, pos) != -1.0f) {
                level.setBlock(pos, state, 2);
            }
        }

        private BlockState slab(boolean top) {
            return BlocksItemsModule.NEXUS_BRICK_SLAB.get().defaultBlockState()
                    .setValue(SlabBlock.TYPE, top ? SlabType.TOP : SlabType.BOTTOM);
        }

        private BlockState stairs(int meta) {
            return BlocksItemsModule.NEXUS_BRICK_STAIRS.get().defaultBlockState()
                    .setValue(StairBlock.FACING, STAIRS[meta & 3])
                    .setValue(StairBlock.HALF, (meta & 4) != 0 ? Half.TOP : Half.BOTTOM);
        }
    }
}

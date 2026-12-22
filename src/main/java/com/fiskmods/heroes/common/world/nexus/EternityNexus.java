package com.fiskmods.heroes.common.world.nexus;

import com.fiskmods.heroes.FiskHeroesMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

import java.util.Optional;

/** Registration of the Eternity Nexus, the one structure of the original. */
public final class EternityNexus {
    public static final ResourceKey<Structure> KEY = ResourceKey.create(Registries.STRUCTURE,
            new ResourceLocation(FiskHeroesMod.MOD_ID, "eternity_nexus"));

    private static final DeferredRegister<StructureType<?>> TYPES =
            DeferredRegister.create(Registries.STRUCTURE_TYPE, FiskHeroesMod.MOD_ID);
    private static final DeferredRegister<StructurePieceType> PIECES =
            DeferredRegister.create(Registries.STRUCTURE_PIECE, FiskHeroesMod.MOD_ID);

    static final RegistryObject<StructureType<NexusStructure>> TYPE =
            TYPES.register("eternity_nexus", () -> () -> NexusStructure.CODEC);
    static final RegistryObject<StructurePieceType> PIECE = PIECES.register("eternity_nexus",
            () -> (StructurePieceType.ContextlessType) NexusPiece::new);

    private EternityNexus() {}

    public static void register(IEventBus modBus) {
        TYPES.register(modBus);
        PIECES.register(modBus);
    }

    /** Original {@code NexusStructure.findGenerationPoint}: deep under the middle of its chunk. */
    static final class NexusStructure extends Structure {
        static final com.mojang.serialization.Codec<NexusStructure> CODEC = simpleCodec(NexusStructure::new);

        NexusStructure(StructureSettings settings) {
            super(settings);
        }

        @Override
        protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
            BlockPos center = new BlockPos(context.chunkPos().getMiddleBlockX(), -56 + context.random().nextInt(32),
                    context.chunkPos().getMiddleBlockZ());
            long seed = context.random().nextLong();
            return Optional.of(new GenerationStub(center, pieces -> pieces.addPiece(new NexusPiece(center, seed))));
        }

        @Override
        public StructureType<?> type() {
            return TYPE.get();
        }
    }
}

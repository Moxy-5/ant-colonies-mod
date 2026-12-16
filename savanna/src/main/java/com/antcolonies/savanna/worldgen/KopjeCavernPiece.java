package com.antcolonies.savanna.worldgen;

import com.antcolonies.debug.Perf;
import com.antcolonies.savanna.registry.SavannaStructures;
import com.antcolonies.savanna.worldgen.kopje.KopjeCavernPlacer;
import com.antcolonies.savanna.worldgen.kopje.KopjeCavernShape;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/**
 * One multi-chamber Kopje Cavern network in new land ({@link KopjeCavernStructure}): saved compactly by
 * archetype, seed, rotation, and surface anchor so every overlapping chunk rebuilds the exact same
 * deterministic cavern and places its own slice cleanly.
 */
public class KopjeCavernPiece extends StructurePiece {
    private final KopjeCavernShape.Archetype archetype;
    private final int seed;
    private final int turn;
    private final BlockPos origin;

    public KopjeCavernPiece(KopjeCavernShape.Archetype archetype, int seed, int turn, BlockPos origin) {
        super(SavannaStructures.KOPJE_CAVERN_PIECE.get(), 0, KopjeCavernPlacer.box(origin, turn));
        this.archetype = archetype;
        this.seed = seed;
        this.turn = turn & 3;
        this.origin = origin;
    }

    public KopjeCavernPiece(CompoundTag tag) {
        super(SavannaStructures.KOPJE_CAVERN_PIECE.get(), tag);
        this.archetype = KopjeCavernShape.Archetype.valueOf(tag.getString("archetype"));
        this.seed = tag.getInt("seed");
        this.turn = tag.getInt("turn") & 3;
        this.origin = new BlockPos(tag.getInt("x"), tag.getInt("y"), tag.getInt("z"));
    }

    public KopjeCavernShape.Archetype archetype() {
        return archetype;
    }

    public int seed() {
        return seed;
    }

    public int turn() {
        return turn;
    }

    public BlockPos origin() {
        return origin;
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putString("archetype", archetype.name());
        tag.putInt("seed", seed);
        tag.putInt("turn", turn);
        tag.putInt("x", origin.getX());
        tag.putInt("y", origin.getY());
        tag.putInt("z", origin.getZ());
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator, RandomSource random,
                            BoundingBox box, ChunkPos chunkPos, BlockPos pivot) {
        long start = System.nanoTime();
        try {
            KopjeCavernShape cavern = KopjeCavernShape.generate(archetype, seed);
            KopjeCavernPlacer.put(level, cavern, origin, turn, box, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        } finally {
            Perf.newLand(Perf.NewLand.PLACING, System.nanoTime() - start);
        }
    }
}

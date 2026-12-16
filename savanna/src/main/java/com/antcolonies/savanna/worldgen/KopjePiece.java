package com.antcolonies.savanna.worldgen;

import com.antcolonies.debug.Perf;
import com.antcolonies.savanna.registry.SavannaStructures;
import com.antcolonies.savanna.worldgen.kopje.Kopje;
import com.antcolonies.savanna.worldgen.kopje.KopjePlacer;
import com.antcolonies.savanna.worldgen.kopje.KopjeShape;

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

/** One kopje in new land ({@link KopjeStructure}): saved as its pick and its foot, so each chunk it crosses builds the same one and puts in its own part. */
public class KopjePiece extends StructurePiece {
    private final Kopje.Pick pick;
    private final BlockPos foot;
    private final boolean wet;

    public KopjePiece(Kopje.Pick pick, BlockPos foot, boolean wet) {
        super(SavannaStructures.KOPJE_PIECE.get(), 0, KopjePlacer.box(Kopje.of(pick), foot));
        this.pick = pick;
        this.foot = foot;
        this.wet = wet;
    }

    public KopjePiece(CompoundTag tag) {
        super(SavannaStructures.KOPJE_PIECE.get(), tag);
        pick = new Kopje.Pick(KopjeShape.Kind.valueOf(tag.getString("kind")), tag.getInt("seed"), tag.getInt("turn"), tag.getBoolean("mirror"));
        foot = new BlockPos(tag.getInt("x"), tag.getInt("y"), tag.getInt("z"));
        wet = tag.getBoolean("wet");
    }

    public Kopje.Pick pick() {
        return pick;
    }

    public BlockPos foot() {
        return foot;
    }

    public boolean wet() {
        return wet;
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putString("kind", pick.kind().name());
        tag.putInt("seed", pick.seed());
        tag.putInt("turn", pick.turn());
        tag.putBoolean("mirror", pick.mirror());
        tag.putInt("x", foot.getX());
        tag.putInt("y", foot.getY());
        tag.putInt("z", foot.getZ());
        tag.putBoolean("wet", wet);
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator, RandomSource random, BoundingBox box, ChunkPos chunkPos, BlockPos pivot) {
        long start = System.nanoTime();
        try {
            KopjePlacer.put(level, Kopje.of(pick), foot, box, TreePlacer.madeGround(level, foot, box), wet, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        } finally {
            Perf.newLand(Perf.NewLand.PLACING, System.nanoTime() - start);
        }
    }
}

package com.antcolonies.savanna.worldgen;

import com.antcolonies.debug.Perf;
import com.antcolonies.savanna.registry.GroundBlocks;
import com.antcolonies.savanna.registry.SavannaStructures;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/** A kopje's spring and its stream in new land ({@link KopjeSpring}): its columns as they were worked out, each chunk laying its own. The water is put as it comes to rest, so none has to run. */
public class KopjeSpringPiece extends StructurePiece {
    /** How deep under its bed the land is made solid. */
    private static final int SOLID = 8;
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private final int[] columns;

    public KopjeSpringPiece(KopjeSpring.Spring spring) {
        super(SavannaStructures.KOPJE_SPRING_PIECE.get(), 0, box(spring.columns()));
        this.columns = spring.columns();
    }

    public KopjeSpringPiece(CompoundTag tag) {
        super(SavannaStructures.KOPJE_SPRING_PIECE.get(), tag);
        columns = tag.getIntArray("columns");
    }

    /** Its columns ({@link KopjeSpring#EACH} numbers each). */
    public int[] columns() {
        return columns;
    }

    private static BoundingBox box(int[] c) {
        int x0 = c[0], x1 = c[0], z0 = c[1], z1 = c[1], y0 = c[2], y1 = c[2];
        for (int i = 0; i < c.length; i += KopjeSpring.EACH) {
            x0 = Math.min(x0, c[i]);
            x1 = Math.max(x1, c[i]);
            z0 = Math.min(z0, c[i + 1]);
            z1 = Math.max(z1, c[i + 1]);
            y0 = Math.min(y0, c[i + 2]);
            y1 = Math.max(y1, Math.max(c[i + 2], c[i + 4]));
        }
        return new BoundingBox(x0, y0 - SOLID, z0, x1, y1 + 4, z1);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putIntArray("columns", columns);
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random, BoundingBox box, ChunkPos chunk, BlockPos pivot) {
        long start = System.nanoTime();
        try {
            BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
            for (int i = 0; i < columns.length; i += KopjeSpring.EACH) {
                int x = columns[i], z = columns[i + 1];
                if (x >= box.minX() && x <= box.maxX() && z >= box.minZ() && z <= box.maxZ()) {
                    column(level, at, x, z, columns[i + 2], columns[i + 3], columns[i + 4], columns[i + 5]);
                }
            }
        } finally {
            Perf.newLand(Perf.NewLand.PLACING, System.nanoTime() - start);
        }
    }

    private static void column(WorldGenLevel level, BlockPos.MutableBlockPos at, int x, int z, int ground, int water, int over, int kind) {
        BlockState stone = GroundBlocks.BEDROCK_PAVEMENT.get().defaultBlockState(), wet = GroundBlocks.WET_GRANITE.get().defaultBlockState();
        double dice = Highland.hash(x, z, 512);
        if (kind != KopjeSpring.INTO) {
            int top = level.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z) - 1;
            if (kind == KopjeSpring.STREAM) {
                for (int y = top; y > ground; y--) {
                    level.setBlock(at.set(x, y, z), Blocks.AIR.defaultBlockState(), FLAGS);
                }
                level.setBlock(at.set(x, ground, z), dice > .8 ? Blocks.COBBLESTONE.defaultBlockState() : dice > .55 ? wet : GroundBlocks.STEPPE_RIVERBED.get().defaultBlockState(), FLAGS);
            } else {
                // a bank: raised where the land lies lower than the water beside it, else the land as it is, stony here and there
                for (int y = Math.max(top + 1, ground - SOLID); y <= ground; y++) {
                    level.setBlock(at.set(x, y, z), y == ground && dice > .6 ? wet : stone, FLAGS);
                }
                if (top >= ground && dice > .45) {
                    level.setBlock(at.set(x, top, z), dice > .8 ? wet : stone, FLAGS);
                }
            }
            for (int y = ground; y > ground - SOLID; y--) {
                if (!level.getBlockState(at.set(x, y, z)).blocksMotion()) {
                    level.setBlock(at, stone, FLAGS);
                }
            }
        }
        if (kind == KopjeSpring.STREAM) {
            level.setBlock(at.set(x, water, z), Blocks.WATER.defaultBlockState(), FLAGS);
        }
        for (int y = water + 1; y <= over; y++) {
            if (!level.getBlockState(at.set(x, y, z)).blocksMotion()) {
                level.setBlock(at, Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, y == over ? 1 : 8), FLAGS);
            }
        }
    }
}

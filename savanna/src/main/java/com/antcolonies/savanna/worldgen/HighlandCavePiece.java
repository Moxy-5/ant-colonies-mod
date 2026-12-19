package com.antcolonies.savanna.worldgen;

import com.antcolonies.debug.Perf;
import com.antcolonies.savanna.registry.GroundBlocks;
import com.antcolonies.savanna.registry.SavannaStructures;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/** One of the highland's caves in new land ({@link HighlandCaves}): its blocks as they were worked out, each chunk laying its own; the rock round them last, so no cave of Minecraft's lets its water out. */
public class HighlandCavePiece extends StructurePiece {
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE, EACH = HighlandCaves.EACH;
    /** How far over the land as it was worked out an opening is cleared to the sky. */
    private static final int OVER = 3;
    private final int[] runs;

    public HighlandCavePiece(int[] runs) {
        super(SavannaStructures.HIGHLAND_CAVE_PIECE.get(), 0, box(runs));
        this.runs = runs;
    }

    public HighlandCavePiece(CompoundTag tag) {
        super(SavannaStructures.HIGHLAND_CAVE_PIECE.get(), tag);
        runs = tag.getIntArray("runs");
    }

    private static BoundingBox box(int[] r) {
        int x0 = r[0], x1 = r[0], z0 = r[1], z1 = r[1], y0 = r[2], y1 = r[3];
        for (int i = 0; i < r.length; i += EACH) {
            x0 = Math.min(x0, r[i]);
            x1 = Math.max(x1, r[i]);
            z0 = Math.min(z0, r[i + 1]);
            z1 = Math.max(z1, r[i + 1]);
            y0 = Math.min(y0, r[i + 2]);
            y1 = Math.max(y1, r[i + 3]);
        }
        return new BoundingBox(x0, y0, z0, x1, y1 + OVER, z1);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putIntArray("runs", runs);
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random, BoundingBox box, ChunkPos chunk, BlockPos pivot) {
        long start = System.nanoTime();
        try {
            BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos(), by = new BlockPos.MutableBlockPos();
            for (int i = 0; i < runs.length; i += EACH) {
                int x = runs[i], z = runs[i + 1];
                if (x >= box.minX() && x <= box.maxX() && z >= box.minZ() && z <= box.maxZ()) {
                    run(level, at, by, x, z, runs[i + 2], runs[i + 3], runs[i + 4]);
                }
            }
        } finally {
            Perf.newLand(Perf.NewLand.PLACING, System.nanoTime() - start);
        }
    }

    private static void run(WorldGenLevel level, BlockPos.MutableBlockPos at, BlockPos.MutableBlockPos by, int x, int z, int from, int to, int what) {
        BlockState air = Blocks.AIR.defaultBlockState(), water = Blocks.WATER.defaultBlockState();
        for (int y = from; y <= to; y++) {
            at.set(x, y, z);
            switch (what) {
                case HighlandCaves.WATER -> level.setBlock(at, water, FLAGS);
                case HighlandCaves.FALL -> level.setBlock(at, water.setValue(LiquidBlock.LEVEL, y == to ? 1 : 8), FLAGS);
                case HighlandCaves.SPILL -> {
                    if (!level.getBlockState(at).blocksMotion() && level.getFluidState(at).isEmpty()) {
                        level.setBlock(at, water.setValue(LiquidBlock.LEVEL, y == to ? 1 : 8), FLAGS);
                    }
                }
                case HighlandCaves.SKIN -> level.setBlock(at, skin(level, at, by, x, y, z), FLAGS);
                case HighlandCaves.RIM -> level.setBlock(at, SteppeRiverCarver.band(x, y, z), FLAGS);
                default -> level.setBlock(at, air, FLAGS);
            }
        }
        for (int y = to + 1; what == HighlandCaves.OPEN && y <= to + OVER; y++) {
            if (level.getFluidState(at.set(x, y, z)).isEmpty()) {
                level.setBlock(at, air, FLAGS);
            }
        }
    }

    /** The rock of a cave's walls, floor and roof: the highland's own bands; grit and small stones underfoot, wet and dark by the water. */
    private static BlockState skin(WorldGenLevel level, BlockPos at, BlockPos.MutableBlockPos by, int x, int y, int z) {
        boolean wet = false;
        for (Direction way : Direction.values()) {
            wet |= way != Direction.DOWN && !level.getFluidState(by.setWithOffset(at, way)).isEmpty();
        }
        double dice = Highland.hash(x * 31 + y, z, 515);
        if (wet) {
            return (dice > .25 ? GroundBlocks.WET_GRANITE.get() : Blocks.COBBLESTONE).defaultBlockState();
        }
        if (!level.getBlockState(by.setWithOffset(at, Direction.UP)).blocksMotion()) {
            double n = Highland.fbm(x * .13, z * .13, 204);
            return (dice > .94 ? Blocks.COBBLESTONE : n > .52 ? GroundBlocks.BEDROCK_PAVEMENT.get() : GroundBlocks.STEPPE_GRIT.get()).defaultBlockState();
        }
        return SteppeRiverCarver.band(x, y, z);
    }
}

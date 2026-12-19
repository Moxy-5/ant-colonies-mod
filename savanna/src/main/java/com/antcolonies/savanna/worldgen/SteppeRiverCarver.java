package com.antcolonies.savanna.worldgen;

import com.antcolonies.savanna.registry.GroundBlocks;

import java.util.function.Function;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.CarvingMask;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.carver.CarverConfiguration;
import net.minecraft.world.level.levelgen.carver.CarvingContext;
import net.minecraft.world.level.levelgen.carver.WorldCarver;

/**
 * Cuts the highland's rivers into new land and fills them ({@link HighlandRivers} says where; {@code docs/plans/highland.md},
 * step 3): the gorge, the banks, the still pools and the falling water between them. It runs where Minecraft digs its caves,
 * so a chunk has its river before any plant, tree or animal of its own or its neighbours' is laid, and each chunk cuts only
 * its own columns. Its water's biome, the steppe river, is put there at the same time.
 */
public final class SteppeRiverCarver extends WorldCarver<CarverConfiguration> {
    /** How far under the ground beside the water the land is made solid, over any cave. */
    private static final int SOLID = 14;
    /** How deep a bank's rock goes: past any step of its wall. */
    private static final int ROCK_DEEP = 8;
    /** How far out from the water a filled hollow is the river's bank. */
    private static final double SHAPED = 16;
    /** Water so far out still has the river's biome round it (the colour is blurred over a few blocks). */
    private static final double TINTED = 4;

    SteppeRiverCarver() {
        super(CarverConfiguration.CODEC.codec());
    }

    @Override
    public boolean isStartChunk(CarverConfiguration config, RandomSource random) {
        return true;
    }

    @Override
    public boolean carve(CarvingContext context, CarverConfiguration config, ChunkAccess chunk, Function<BlockPos, Holder<Biome>> biomes, RandomSource random, Aquifer aquifer,
            ChunkPos from, CarvingMask mask) {
        if (!from.equals(chunk.getPos())) {
            return false;
        }
        HighlandRivers rivers = Highland.rivers(context.randomState());
        HighlandRivers.Square square = rivers == null ? null : rivers.chunk(from.x, from.z);
        if (square == null) {
            return false;
        }
        boolean wet = cut(chunk, square);
        if (wet) {
            Holder<Biome> river = context.registryAccess().registryOrThrow(Registries.BIOME).getHolderOrThrow(Drylands.STEPPE_RIVER);
            boolean[] tinted = tinted(square, from);
            chunk.fillBiomesFromNoise((x, y, z, sampler) -> y >= QuartPos.fromBlock(HighlandRivers.SEA - 6) && tinted[(x & 3) * 4 + (z & 3)] ? river : chunk.getNoiseBiome(x, y, z),
                    context.randomState().sampler());
        }
        return true;
    }

    /** Which of the chunk's 4 by 4 squares have the river's water in them or close by. */
    private static boolean[] tinted(HighlandRivers.Square square, ChunkPos at) {
        boolean[] out = new boolean[16];
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                int i = square.at(at.getMinBlockX() + x, at.getMinBlockZ() + z);
                out[(x >> 2) * 4 + (z >> 2)] |= square.away()[i] < TINTED && square.level()[i] > HighlandRivers.SEA;
            }
        }
        return out;
    }

    /** The highland's own rock, in level bands. */
    static BlockState band(int x, int y, int z) {
        double n = Highland.hash(Math.floorDiv(y, 2), Math.floorDiv(x + z, 9), 721);
        return (n > 0.62 ? Blocks.ANDESITE : n > 0.24 ? Blocks.DRIPSTONE_BLOCK : Blocks.TUFF).defaultBlockState(); // (as the highland's ledges: DryGroundFeature)
    }

    /** What a river's column is topped with. */
    private static BlockState skin(HighlandRivers.Square square, int i, int x, int y, int z) {
        double away = square.away()[i], dice = Highland.hash(x, z, 511);
        boolean spray = square.pool()[i] > 0.35;
        switch (square.kind()[i]) {
            case HighlandRivers.WATER -> {
                boolean lip = y == square.water()[i] - 1 && lower(square, i);
                return (lip || spray && dice > 0.5 ? GroundBlocks.WET_GRANITE.get() : dice > 0.72 ? Blocks.COBBLESTONE : GroundBlocks.STEPPE_RIVERBED.get()).defaultBlockState();
            }
            case HighlandRivers.ROCK -> {
                return GroundBlocks.WET_GRANITE.get().defaultBlockState();
            }
            default -> {
                if (away < 3) {
                    return (spray || away < 1.35 && dice > 0.45 ? GroundBlocks.WET_GRANITE.get() : GroundBlocks.BEDROCK_PAVEMENT.get()).defaultBlockState();
                }
                double n = Highland.fbm(x * .11, z * .11, 202);
                return n > 0.56 ? band(x, y, z) : (n > 0.36 ? GroundBlocks.BEDROCK_PAVEMENT.get() : GroundBlocks.STEPPE_GRIT.get()).defaultBlockState();
            }
        }
    }

    /** Whether lower water lies beside a column's. */
    private static boolean lower(HighlandRivers.Square square, int i) {
        int n = square.side();
        for (int way : new int[] {n, -n, 1, -1}) {
            int k = i + way;
            if (k >= 0 && k < n * n && square.water()[k] != 0 && square.water()[k] < square.water()[i]) {
                return true;
            }
        }
        return false;
    }

    /** Cuts one chunk's columns and fills its water; whether it has any over the savanna's own rivers. */
    public static boolean cut(ChunkAccess chunk, HighlandRivers.Square square) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        BlockState air = Blocks.AIR.defaultBlockState(), water = Blocks.WATER.defaultBlockState();
        int x0 = chunk.getPos().getMinBlockX(), z0 = chunk.getPos().getMinBlockZ(), n = square.side();
        boolean wet = false;
        for (int x = x0; x < x0 + 16; x++) {
            for (int z = z0; z < z0 + 16; z++) {
                int i = square.at(x, z), top = chunk.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z), ground = square.top(i, top), kind = square.kind()[i];
                boolean shaped = kind != HighlandRivers.LAND || square.away()[i] < SHAPED && ground != top;
                if (!shaped && ground == top) {
                    continue;
                }
                at.set(x, top, z);
                boolean turf = chunk.getBlockState(at).is(Blocks.GRASS_BLOCK);
                for (int y = top; y > ground; y--) {
                    chunk.setBlockState(at.setY(y), air, false);
                }
                int w = square.water()[i];
                if (kind == HighlandRivers.LAND) {
                    for (int y = ground; y > ground - SOLID; y--) {
                        BlockState soil = y == ground && turf ? Blocks.GRASS_BLOCK.defaultBlockState() : y > ground - 4 ? Blocks.DIRT.defaultBlockState() : Blocks.STONE.defaultBlockState();
                        if (y > ground - 4 || !chunk.getBlockState(at.setY(y)).blocksMotion()) {
                            chunk.setBlockState(at.setY(y), soil, false);
                        }
                    }
                    continue;
                }
                boolean own = kind != HighlandRivers.WATER || w > HighlandRivers.SEA;
                for (int y = ground; own && y > ground - SOLID - (kind == HighlandRivers.BANK ? Math.max(0, ground - square.level()[i]) : 0); y--) {
                    if (y == ground) {
                        chunk.setBlockState(at.setY(y), skin(square, i, x, y, z), false);
                    } else if (y > ground - ROCK_DEEP) {
                        chunk.setBlockState(at.setY(y), kind == HighlandRivers.WATER && y == ground - 1 ? GroundBlocks.STEPPE_RIVERBED.get().defaultBlockState() : band(x, y, z), false);
                    } else if (!chunk.getBlockState(at.setY(y)).blocksMotion()) {
                        chunk.setBlockState(at, Blocks.STONE.defaultBlockState(), false);
                    }
                }
                if (w == 0) {
                    continue;
                }
                wet |= own;
                for (int y = ground + 1; y <= w; y++) {
                    chunk.setBlockState(at.setY(y), water, false);
                }
                // the fall: water coming down this column from the pool beside and over it, as it would stand had it run there by itself
                int over = Math.max(Math.max(square.water()[i + n], square.water()[i - n]), Math.max(square.water()[i + 1], square.water()[i - 1]));
                for (int y = w + 1; y <= over; y++) {
                    chunk.setBlockState(at.setY(y), water.setValue(LiquidBlock.LEVEL, y == over ? 1 : 8), false);
                }
            }
        }
        return wet;
    }

    /** (Minecraft's own way of digging, a tunnel at a time, is not used.) */
    @Override
    protected boolean canReplaceBlock(CarverConfiguration config, BlockState state) {
        return false;
    }
}

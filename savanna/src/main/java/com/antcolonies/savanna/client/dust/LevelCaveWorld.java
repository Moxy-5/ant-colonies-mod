package com.antcolonies.savanna.client.dust;

import java.util.Set;

import com.antcolonies.savanna.registry.GroundBlocks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * {@link CaveBeamVolume.World} backed by any Minecraft {@link Level} ({@code ClientLevel} in live play or {@code ServerLevel} in game tests).
 * Recognizes Kopje grottos, Kopje caverns, and all natural Overworld caves (stone, deepslate, dripstone, lush caves, sandstone, terracotta,
 * granite, andesite, tuff, dirt-topped caves) while rejecting tree canopies, wooden buildings, and glass roofs.
 */
public final class LevelCaveWorld implements CaveBeamVolume.World {
    private static final Set<Block> EXTRA_CAVE_ROOF = Set.of(
            Blocks.CALCITE, Blocks.DRIPSTONE_BLOCK, Blocks.POINTED_DRIPSTONE,
            Blocks.COBBLESTONE, Blocks.MOSSY_COBBLESTONE, Blocks.COBBLED_DEEPSLATE,
            Blocks.SANDSTONE, Blocks.RED_SANDSTONE, Blocks.SMOOTH_SANDSTONE, Blocks.CHISELED_SANDSTONE,
            Blocks.PACKED_MUD, Blocks.MUD, Blocks.CLAY, Blocks.GRAVEL,
            Blocks.BASALT, Blocks.SMOOTH_BASALT, Blocks.BLACKSTONE,
            Blocks.AMETHYST_BLOCK, Blocks.BUDDING_AMETHYST, Blocks.MOSS_BLOCK,
            Blocks.STONE_SLAB, Blocks.STONE_STAIRS, Blocks.COBBLESTONE_SLAB, Blocks.COBBLESTONE_STAIRS,
            Blocks.COBBLED_DEEPSLATE_SLAB, Blocks.COBBLED_DEEPSLATE_STAIRS,
            Blocks.SANDSTONE_SLAB, Blocks.SANDSTONE_STAIRS, Blocks.RED_SANDSTONE_SLAB, Blocks.RED_SANDSTONE_STAIRS);

    private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
    private Level level;

    public void begin(Level level) {
        this.level = level;
    }

    /** True if {@code state} is natural cave, cavern, or kopje rock/earth roof material (never wood, leaves, glass, or wool). */
    public static boolean isCaveRoof(BlockState state) {
        if (state.isAir() || !state.blocksMotion()) {
            return false;
        }
        if (state.is(BlockTags.LEAVES) || state.is(BlockTags.LOGS) || state.is(BlockTags.PLANKS) || state.is(BlockTags.WOOL)) {
            return false;
        }
        if (LevelSteppe.rock(state) || EXTRA_CAVE_ROOF.contains(state.getBlock())) {
            return true;
        }
        if (state.is(BlockTags.BASE_STONE_OVERWORLD)
                || state.is(BlockTags.TERRACOTTA)
                || state.is(BlockTags.DIRT)
                || state.is(BlockTags.SAND)
                || state.is(BlockTags.COAL_ORES)
                || state.is(BlockTags.IRON_ORES)
                || state.is(BlockTags.COPPER_ORES)
                || state.is(BlockTags.GOLD_ORES)
                || state.is(BlockTags.REDSTONE_ORES)
                || state.is(BlockTags.LAPIS_ORES)
                || state.is(BlockTags.DIAMOND_ORES)
                || state.is(BlockTags.EMERALD_ORES)) {
            return true;
        }
        return state.is(GroundBlocks.ROCK_POOL.get())
                || state.is(GroundBlocks.BEDROCK_PAVEMENT.get())
                || state.is(GroundBlocks.STEPPE_GRIT.get());
    }

    @Override
    public boolean open(int x, int y, int z) {
        if (y < level.getMinBuildHeight() || y >= level.getMaxBuildHeight()) {
            return y >= level.getMaxBuildHeight();
        }
        LevelChunk chunk = level.getChunkSource().getChunk(x >> 4, z >> 4, false);
        if (chunk == null) {
            return false;
        }
        pos.set(x, y, z);
        BlockState s = chunk.getBlockState(pos);
        if (s.isAir()) {
            return true;
        }
        return s.getFluidState().isEmpty() && !s.isSolidRender(level, pos) && s.getCollisionShape(level, pos).isEmpty();
    }

    @Override
    public boolean caveRoof(int x, int y, int z) {
        if (y < level.getMinBuildHeight() || y >= level.getMaxBuildHeight()) {
            return false;
        }
        LevelChunk chunk = level.getChunkSource().getChunk(x >> 4, z >> 4, false);
        if (chunk == null) {
            return false;
        }
        return isCaveRoof(chunk.getBlockState(pos.set(x, y, z)));
    }

    @Override
    public boolean water(int x, int y, int z) {
        if (y < level.getMinBuildHeight() || y >= level.getMaxBuildHeight()) {
            return false;
        }
        LevelChunk chunk = level.getChunkSource().getChunk(x >> 4, z >> 4, false);
        if (chunk == null) {
            return false;
        }
        return chunk.getBlockState(pos.set(x, y, z)).getFluidState().is(Fluids.WATER);
    }

    @Override
    public int surfaceY(int x, int z) {
        LevelChunk chunk = level.getChunkSource().getChunk(x >> 4, z >> 4, false);
        if (chunk == null) {
            return Integer.MIN_VALUE;
        }
        int high = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x & 15, z & 15);
        int min = level.getMinBuildHeight();
        for (int y = high; y >= min; y--) {
            BlockState s = chunk.getBlockState(pos.set(x, y, z));
            if (s.isAir() || s.is(BlockTags.LEAVES)) {
                continue;
            }
            if (s.getFluidState().is(Fluids.WATER) || s.blocksMotion()) {
                return y;
            }
        }
        return Integer.MIN_VALUE;
    }

    @Override
    public double surfaceTop(int x, int y, int z) {
        LevelChunk chunk = level.getChunkSource().getChunk(x >> 4, z >> 4, false);
        if (chunk == null) {
            return y + 1.0;
        }
        pos.set(x, y, z);
        BlockState s = chunk.getBlockState(pos);
        if (s.getFluidState().is(Fluids.WATER)) {
            return y + 0.88;
        }
        VoxelShape shape = s.getCollisionShape(level, pos);
        if (shape.isEmpty()) {
            return y + 1.0;
        }
        return y + shape.max(Direction.Axis.Y);
    }

    @Override
    public boolean skyOpenAbove(int x, int y, int z) {
        LevelChunk chunk = level.getChunkSource().getChunk(x >> 4, z >> 4, false);
        if (chunk == null) {
            return false;
        }
        int high = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x & 15, z & 15);
        for (int yy = Math.max(y, level.getMinBuildHeight()); yy <= high; yy++) {
            BlockState s = chunk.getBlockState(pos.set(x, yy, z));
            if (s.isAir()) {
                continue;
            }
            if (s.is(BlockTags.LEAVES) || s.blocksMotion() || s.isSolidRender(level, pos)) {
                return false;
            }
        }
        return true;
    }

    @Override
    public int minY() {
        return level.getMinBuildHeight();
    }

    @Override
    public int maxY() {
        return level.getMaxBuildHeight();
    }
}

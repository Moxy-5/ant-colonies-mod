package com.antcolonies.worldgen;

import java.util.function.Predicate;

import com.antcolonies.mixin.ColumnMixin;

import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;

/**
 * One column of land not made yet, looked at from the top down only as far as its ground (night of 2026-12-22): both the
 * surface (water counts) and the bed (it does not), as Minecraft's own {@code getBaseColumn} shows them, without working
 * out the 100 blocks and more of stone and caves below. (Not the idea BUGS 685 took out twice: that asked Minecraft for a
 * shorter column, which changed its water and its ground; this is the whole column's own walk, stopped at the answer.)
 */
public final class LandColumn implements Predicate<BlockState> {
    private static final Predicate<BlockState> SURFACE = Heightmap.Types.WORLD_SURFACE_WG.isOpaque(), BED = Heightmap.Types.OCEAN_FLOOR_WG.isOpaque();

    private int y;
    /** The first free height over the surface and over the bed; the lowest height of the world where there is none. */
    private int surface, bed;
    private boolean surfaceFound;

    private LandColumn(int top, int bottom) {
        y = top;
        surface = bottom;
        bed = bottom;
    }

    /** Looks down the column at (x, z). */
    public static LandColumn at(ChunkGenerator generator, int x, int z, LevelHeightAccessor heights, RandomState random) {
        LandColumn found = new LandColumn(heights.getMaxBuildHeight(), heights.getMinBuildHeight());
        if (generator.getClass() == NoiseBasedChunkGenerator.class && generator instanceof ColumnMixin walk
                && fills(((NoiseBasedChunkGenerator) generator), heights)) {
            walk.antcolonies$walkDown(heights, random, x, z, null, found);
        } else {
            NoiseColumn column = generator.getBaseColumn(x, z, heights, random);
            while (found.y > heights.getMinBuildHeight() && !found.test(column.getBlock(found.y - 1))) {
                // (each look goes one block down)
            }
        }
        return found;
    }

    /** Whether the land's own height is the whole world's (else the walk starts lower than the world's top). */
    private static boolean fills(NoiseBasedChunkGenerator generator, LevelHeightAccessor heights) {
        var land = generator.generatorSettings().value().noiseSettings().clampToHeightAccessor(heights);
        return land.minY() + land.height() == heights.getMaxBuildHeight() && land.minY() == heights.getMinBuildHeight() && land.height() % land.getCellHeight() == 0;
    }

    /** One block further down; true once the bed is found, and the walk ends. */
    @Override
    public boolean test(BlockState state) {
        if (!surfaceFound && SURFACE.test(state)) {
            surfaceFound = true;
            surface = y;
        }
        if (BED.test(state)) {
            bed = y;
            return true;
        }
        y--;
        return false;
    }

    /** The first free height over the ground or the water on it. */
    public int surface() {
        return surface;
    }

    /** The first free height over the ground, under the water. */
    public int bed() {
        return bed;
    }
}

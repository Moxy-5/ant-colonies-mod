package com.antcolonies.worldgen;

import java.util.Arrays;
import java.util.concurrent.atomic.AtomicReferenceArray;

import net.minecraft.world.level.levelgen.NoiseSettings;

/**
 * What single columns of land not made yet have worked out, kept for the columns beside them (night of 2026-12-22). A tree's
 * foot asks for up to 25 columns, a kopje's for hundreds, each blended from the four edges of its cell of 4 by 4 blocks,
 * and each edge belongs to four cells: so most of a column's work has been done by the one before it. The numbers hang on the
 * world's seed and the place alone.
 *
 * <p>One for each world, beside its {@link RoughSurface}. Any thread may read and fill an edge: two that work out the same
 * number write the same number. A newer edge takes an older one's room.
 */
public final class CornerColumns {
    /** Edges kept: about 5 MB when full. */
    private static final int SIZE = 1 << 13;

    /** One number's corners up one edge, from the bottom of the world to its top; NaN where not worked out yet. */
    private record Edge(int number, int cellX, int cellZ, double[] corners) {
    }

    private final AtomicReferenceArray<Edge> kept = new AtomicReferenceArray<>(SIZE);
    private final int levels;

    public CornerColumns(NoiseSettings settings) {
        levels = Math.floorDiv(settings.height(), settings.getCellHeight()) + 1;
    }

    /** The edge at this corner of the cells' grid for the recipe's nth blended number. */
    public double[] edge(int number, int cellX, int cellZ) {
        int room = (int) (((cellX * 31L + cellZ) * 31L + number) * 0x9E3779B97F4A7C15L >>> 51);
        Edge edge = kept.get(room);
        if (edge == null || edge.cellX != cellX || edge.cellZ != cellZ || edge.number != number) {
            double[] corners = new double[levels];
            Arrays.fill(corners, Double.NaN);
            edge = new Edge(number, cellX, cellZ, corners);
            kept.set(room, edge);
        }
        return edge.corners;
    }
}

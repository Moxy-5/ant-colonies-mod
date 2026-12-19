package com.antcolonies.savanna.tree.cube;

import java.util.List;

import com.antcolonies.savanna.tree.acacia.JsMath;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import net.minecraft.core.BlockPos;

/**
 * How Neon's pages draw a tree of quarter-block cubes ({@code TreeVoxelGrid}, {@code hash3}: the same on the steppe's page and the
 * river groves'): brushes along bent lines, and a number for a place. Held to the pages by the trees' own build checks.
 */
public final class CubeBrush {
    private CubeBrush() {
    }

    /** The page's {@code stampBrush}: a cube so many quarters wide round a place, a thicker piece already there kept. */
    public static void brush(Long2IntOpenHashMap cells, double x, double y, double z, int quarters, int tier) {
        int x0 = JsMath.round(x * 4 - quarters * 0.5), y0 = JsMath.round(y * 4 - quarters * 0.5), z0 = JsMath.round(z * 4 - quarters * 0.5);
        for (int dy = 0; dy < quarters; dy++) {
            for (int dz = 0; dz < quarters; dz++) {
                for (int dx = 0; dx < quarters; dx++) {
                    long c = BlockPos.asLong(x0 + dx, y0 + dy, z0 + dz);
                    if (cells.get(c) < tier) {
                        cells.put(c, tier);
                    }
                }
            }
        }
    }

    /** The page's {@code taperPath}: brushes along bent lines, thick up to {@code split} of the way, then thin. */
    public static void taper(Long2IntOpenHashMap cells, List<double[]> at, int thick, int thin, double split) {
        double whole = 0, done = 0;
        double[] long_ = new double[at.size() - 1];
        for (int i = 0; i < long_.length; i++) {
            double[] a = at.get(i), b = at.get(i + 1);
            whole += long_[i] = JsMath.hypot(b[0] - a[0], b[1] - a[1], b[2] - a[2]);
        }
        if (whole < 0.01) {
            return;
        }
        for (int i = 0; i < long_.length; i++) {
            double[] a = at.get(i), b = at.get(i + 1);
            int steps = Math.max(3, (int) Math.ceil(long_[i] * 8));
            for (int s = 0; s <= steps; s++) {
                double u = s / (double) steps;
                int quarters = (done + long_[i] * u) / whole <= split ? thick : thin;
                brush(cells, a[0] + (b[0] - a[0]) * u, a[1] + (b[1] - a[1]) * u, a[2] + (b[2] - a[2]) * u, quarters, quarters >= 4 ? 16 : quarters == 3 ? 12 : 8);
            }
            done += long_[i];
        }
    }

    /** The page's own {@code hash3}: a number from 0 to 1 for a place. */
    public static double hash(int x, int y, int z, int seed) {
        int h = x * 374761393 ^ y * (int) 2654435761L ^ z * 668265263 ^ seed * 1442695041;
        h = (h ^ h >>> 13) * 1274126177;
        return Integer.toUnsignedLong(h ^ h >>> 16) / 4294967295.0;
    }
}

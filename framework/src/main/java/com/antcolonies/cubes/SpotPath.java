package com.antcolonies.cubes;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.jetbrains.annotations.Nullable;

/**
 * The spots ({@link Spots}) an insect passes inside the ways its route goes through: the shortest line of neighbouring
 * spots from the first way to the last. The route planner only says which ways; this says where in them.
 */
public final class SpotPath {
    /** One way of the route: its block and its spots. */
    public record Stretch(int x, int y, int z, long way) {
    }

    /** One spot of the path: its lowest corner in cubes of the whole world, and the stretch it is in. */
    public record Step(int x, int y, int z, int stretch) {
    }

    /** What it costs (in cubes walked) to start at, or end on, a spot given by its lowest corner in cubes of the world. */
    @FunctionalInterface
    public interface EndCost {
        /** {@link Double#POSITIVE_INFINITY}: not there. */
        double of(int x, int y, int z);
    }

    /** A slanting step costs a hair more than the two straight ones it saves: a bend's corner is gone through, and the line rounds it. */
    static final double SLANT = 2.01;

    private SpotPath() {
    }

    /** The shortest path through all the stretches in their order, or null if two of them are not linked (or no end allows it). */
    @Nullable
    public static List<Step> find(List<Stretch> stretches, EndCost start, EndCost end) {
        int n = stretches.size();
        double[][] cost = new double[n][64];
        int[][] from = new int[n][64];
        for (int i = 0; i < n; i++) {
            Arrays.fill(cost[i], Double.POSITIVE_INFINITY);
            Arrays.fill(from[i], -1);
        }
        Stretch first = stretches.get(0);
        for (long left = first.way; left != 0; left &= left - 1) {
            int spot = Long.numberOfTrailingZeros(left);
            cost[0][spot] = start.of(4 * first.x + CubeMask.x(spot), 4 * first.y + CubeMask.y(spot), 4 * first.z + CubeMask.z(spot));
        }
        for (int i = 0; i < n; i++) {
            Stretch here = stretches.get(i), next = i + 1 < n ? stretches.get(i + 1) : null;
            // Within the way: until no spot is reached cheaper (few spots, so over all of them again).
            for (boolean better = true; better;) {
                better = false;
                for (long left = here.way; left != 0; left &= left - 1) {
                    better |= spread(cost, from, i, Long.numberOfTrailingZeros(left), here, i, here);
                }
            }
            if (next != null) {
                for (long left = Spots.facing(here.way, next.x - here.x, next.y - here.y, next.z - here.z); left != 0; left &= left - 1) {
                    spread(cost, from, i, Long.numberOfTrailingZeros(left), here, i + 1, next);
                }
            }
        }
        Stretch last = stretches.get(n - 1);
        int best = -1;
        double least = Double.POSITIVE_INFINITY;
        for (long left = last.way; left != 0; left &= left - 1) {
            int spot = Long.numberOfTrailingZeros(left);
            double c = cost[n - 1][spot] + end.of(4 * last.x + CubeMask.x(spot), 4 * last.y + CubeMask.y(spot), 4 * last.z + CubeMask.z(spot));
            if (c < least) {
                least = c;
                best = spot;
            }
        }
        if (best < 0) {
            return null;
        }
        List<Step> path = new ArrayList<>();
        for (int at = (n - 1) << 6 | best; at >= 0; at = from[at >> 6][at & 63]) {
            Stretch s = stretches.get(at >> 6);
            int spot = at & 63;
            path.add(new Step(4 * s.x + CubeMask.x(spot), 4 * s.y + CubeMask.y(spot), 4 * s.z + CubeMask.z(spot), at >> 6));
        }
        return path.reversed();
    }

    /** From one spot to its neighbours in the stretch {@code to}; whether any is reached cheaper than before. */
    private static boolean spread(double[][] cost, int[][] from, int i, int spot, Stretch here, int to, Stretch there) {
        double c = cost[i][spot];
        if (c == Double.POSITIVE_INFINITY) {
            return false;
        }
        boolean better = false;
        int dx = 4 * (there.x - here.x), dy = 4 * (there.y - here.y), dz = 4 * (there.z - here.z);
        for (int s = 0; s < Spots.STEP_COUNT; s++) {
            int x = CubeMask.x(spot) + Spots.stepX(s) - dx, y = CubeMask.y(spot) + Spots.stepY(s) - dy, z = CubeMask.z(spot) + Spots.stepZ(s) - dz;
            if (((x | y | z) & ~3) != 0 || (there.way >>> (x | z << 2 | y << 4) & 1) == 0) {
                continue;
            }
            int next = x | z << 2 | y << 4;
            double total = c + (s < 6 ? 1.0 : SLANT);
            if (total < cost[to][next] - 1.0E-9) {
                cost[to][next] = total;
                from[to][next] = i << 6 | spot;
                better = true;
            }
        }
        return better;
    }
}

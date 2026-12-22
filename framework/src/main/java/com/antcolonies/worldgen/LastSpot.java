package com.antcolonies.worldgen;

import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;

/**
 * A costly part of the land's recipe that remembers its last answers, one for each height up a column (night of
 * 2026-12-22). Minecraft's rough three-dimensional noise is a third of the work on the land's shape, and the recipe asks for
 * it two or three times at the very same spot: first to see whether the spot is underground, then again for its worth. The
 * answer hangs on the spot alone, so it is worked out once. Made for one chunk's making ({@code mixin/NoiseChunkMixin}), which
 * is one thread's own.
 */
public final class LastSpot implements DensityFunction.SimpleFunction {
    /** Heights are asked 8 blocks apart, 49 of them from the bottom of the world to its top. */
    private static final int ROOMS = 64;

    private final DensityFunction part;
    private final int[] xs = new int[ROOMS], ys = new int[ROOMS], zs = new int[ROOMS];
    private final double[] answers = new double[ROOMS];
    private final boolean[] known = new boolean[ROOMS];

    public LastSpot(DensityFunction part) {
        this.part = part;
    }

    @Override
    public double compute(FunctionContext context) {
        int x = context.blockX(), y = context.blockY(), z = context.blockZ(), room = y >> 3 & ROOMS - 1;
        if (known[room] && ys[room] == y && xs[room] == x && zs[room] == z) {
            return answers[room];
        }
        double answer = part.compute(context);
        xs[room] = x;
        ys[room] = y;
        zs[room] = z;
        known[room] = true;
        answers[room] = answer;
        return answer;
    }

    @Override
    public double minValue() {
        return part.minValue();
    }

    @Override
    public double maxValue() {
        return part.maxValue();
    }

    @Override
    public KeyDispatchDataCodec<? extends DensityFunction> codec() {
        return part.codec();
    }
}

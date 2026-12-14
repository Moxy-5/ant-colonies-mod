package com.antcolonies.savanna.worldgen;

import net.minecraft.core.Direction;

/**
 * Where the deadwood flats' blown dust has settled ({@code docs/plans/drylands-wind.md}, part 1): on the side of a rock, a dead trunk
 * or a step of the ground that the wind does not reach ({@link DrylandsWind#LEE}), deepest against it and thinning out over
 * {@link #REACH} blocks, narrower than what it lies behind. One rule a column, from what stands upwind of it alone, so it comes
 * out the same whichever chunk is made first. The depths are my picks. Dead wood has it only here and there ({@link DeadForest#dusty}).
 */
public final class DustDrifts {
    /** A pile reaches so many blocks behind what stopped the wind. */
    public static final int REACH = 3;
    /** The deepest pile, in layers of 2 pixels. */
    public static final int DEEPEST = 4;
    /** Layers by how far behind it lies: behind a rock or trunk two blocks high or more, behind a lower one, behind a step. */
    private static final double[] TALL = {4.5, 3.3, 1.7}, LOW = {3.7, 2.3, 0.9}, STEP = {3.3, 2.0, 0.8};
    /** How much of that what stands aslant upwind gives, to each side, by how far behind it lies: the dust narrows to a tongue, its edges ragged. */
    private static final double[] ASLANT = {0.25, 0.19, 0.10};
    /** How uneven it lies, in layers. */
    private static final double ROUGH = 1.0;
    /** A step has dust only in stretches, the size of these lumps of noise and from this much of it: along all of it the dust would draw the land's contour lines. */
    private static final double STRETCH = 9, STRETCH_FROM = 0.50, STRETCH_FULL = 0.62;

    /** What stops the wind in a block. */
    public enum Stops {
        NOTHING, ROCK, GROUND, WOOD
    }

    /** Asks the land what stops the wind in a block. */
    @FunctionalInterface
    public interface Land {
        Stops at(int x, int y, int z);
    }

    private DustDrifts() {
    }

    /** How deep the dust lies in a block on the ground, in layers: 0 (none) to {@link #DEEPEST}. */
    public static int layers(long seed, int x, int y, int z, Land land) {
        int ux = -DrylandsWind.LEE.getStepX(), uz = -DrylandsWind.LEE.getStepZ();
        Direction side = DrylandsWind.LEE.getClockWise();
        double most = 0;
        for (int d = 1; d <= REACH; d++) {
            double deep = 0;
            for (int s = -1; s <= 1; s++) {
                int bx = x + d * ux + s * side.getStepX(), bz = z + d * uz + s * side.getStepZ();
                Stops stops = land.at(bx, y, bz);
                if (stops != Stops.NOTHING) {
                    deep += (s == 0 ? 1 - 2 * ASLANT[d - 1] : ASLANT[d - 1]) * (stops == Stops.GROUND ? STEP[d - 1] * stretch(seed, x, z)
                            : (land.at(bx, y + 1, bz) == stops ? TALL : LOW)[d - 1] * (stops == Stops.WOOD ? DeadForest.dusty(seed, x, z) : 1));
                }
            }
            most = Math.max(most, deep);
        }
        return most <= 0 ? 0 : (int) Math.clamp(Math.round(most + ROUGH * (DryGround.hash(seed, x, z, 520) - 0.5)), 0, DEEPEST);
    }

    private static double stretch(long seed, int x, int z) {
        return DryGround.smooth((DryGround.noise(seed, x, z, STRETCH, 521) - STRETCH_FROM) / (STRETCH_FULL - STRETCH_FROM));
    }
}

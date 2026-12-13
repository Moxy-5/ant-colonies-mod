package com.antcolonies.savanna.block.ground;

import net.minecraft.core.Direction;

/**
 * How a dust pile runs on into the block of the rock or dead trunk it lies against, which fills only part of its block: in quarter blocks,
 * at the pile's height, till it meets the stone or wood. Plain numbers, so that it is drawn ({@code client/DustAtFootModel}) and
 * looked at offline by the same rule.
 */
public final class DustFill {
    /** The sides a pile may lie on, in the order their depths are given. */
    public static final Direction[] SIDES = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
    /** The block's quarters across. */
    public static final int ACROSS = 4;
    /** For a side where a whole block stands: no dust comes from there and none is seen from there. */
    public static final int WALL = 7;
    /** Where nothing stops it, the dust runs so many quarters in. */
    private static final int OPEN = 2;

    /** Whether there is stone or wood at a point of the block (0 to 1 each way). */
    @FunctionalInterface
    public interface Solid {
        boolean at(double x, double y, double z);
    }

    private DustFill() {
    }

    /**
     * How deep the dust lies in each of the block's 16 columns ({@code x + 4 z}), in layers, {@code beyond} the depth of the pile
     * on each side (0: none; {@link #WALL}); null if there is none.
     */
    public static int[] columns(int[] beyond, Solid solid) {
        int[] deep = null;
        for (int k = 0; k < 4; k++) {
            if (beyond[k] == WALL || beyond[k] == 0) {
                continue;
            }
            double y = (beyond[k] * DustDriftBlock.THICK - 1) / 16.0; // (just under the dust's top: a piece no higher than it is covered)
            for (int row = 0; row < ACROSS; row++) {
                int in = 0;
                while (in < ACROSS && !solid(solid, column(k, row, in), y)) {
                    in++;
                }
                for (int i = 0; i < (in == ACROSS ? OPEN : in); i++) {
                    int c = column(k, row, i);
                    deep = deep == null ? new int[ACROSS * ACROSS] : deep;
                    deep[c] = Math.max(deep[c], beyond[k]);
                }
            }
        }
        return deep;
    }

    /** The column {@code in} quarters in from side {@code k}, {@code row} along it. */
    private static int column(int k, int row, int in) {
        return switch (SIDES[k]) {
            case NORTH -> row + ACROSS * in;
            case SOUTH -> row + ACROSS * (ACROSS - 1 - in);
            case WEST -> in + ACROSS * row;
            default -> ACROSS - 1 - in + ACROSS * row;
        };
    }

    private static boolean solid(Solid solid, int column, double y) {
        return solid.at((column % ACROSS + 0.5) / ACROSS, y, (column / ACROSS + 0.5) / ACROSS);
    }
}

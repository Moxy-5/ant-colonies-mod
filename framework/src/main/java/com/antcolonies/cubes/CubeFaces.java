package com.antcolonies.cubes;

/**
 * Which little faces of a half dug block can be seen, joined into few rectangles (half-size tunnels, the cube block,
 * {@code docs/plans/half-tunnels.md}). Plain numbers only, no Minecraft: tested by itself.
 *
 * <p>Sides are numbered as Minecraft numbers them: 0 down, 1 up, 2 north (z small), 3 south, 4 west (x small), 5 east.
 * A side's 16 cubes are 16 bits, bit = a + 4 b: on the top and bottom a is x and b is z; on north and south a is x and
 * b is y; on west and east a is z and b is y. Both blocks that share a side count its bits the same way.
 */
public final class CubeFaces {
    public static final int SIDES = 6;
    /** All 16 cubes of a side. */
    public static final int WHOLE_SIDE = 0xFFFF;

    private CubeFaces() {
    }

    /** The side across from this one. */
    public static int opposite(int side) {
        return side ^ 1;
    }

    /**
     * The 16 cubes of one layer, {@code layer} 0 to 3 counted from the low end of the side's own direction (from the
     * bottom for up and down, from the north for north and south, from the west for west and east).
     */
    public static int layer(long cubes, int side, int layer) {
        int bits = 0;
        switch (side >> 1) {
            case 0 -> bits = (int) (cubes >>> 16 * layer) & 0xFFFF;
            case 1 -> {
                for (int y = 0; y < 4; y++) {
                    bits |= (int) (cubes >>> 16 * y + 4 * layer & 15) << 4 * y;
                }
            }
            default -> {
                for (int y = 0; y < 4; y++) {
                    for (int z = 0; z < 4; z++) {
                        bits |= (int) (cubes >>> 16 * y + 4 * z + layer & 1) << 4 * y + z;
                    }
                }
            }
        }
        return bits;
    }

    /** The cubes lying on the block's outside on that side (16 bits). */
    public static int onSide(long cubes, int side) {
        return layer(cubes, side, (side & 1) == 0 ? 0 : 3);
    }

    /** Which sides still have all their 16 cubes: bit = the side's number. */
    public static int wholeSides(long cubes) {
        int whole = 0;
        for (int side = 0; side < SIDES; side++) {
            if (onSide(cubes, side) == WHOLE_SIDE) {
                whole |= 1 << side;
            }
        }
        return whole;
    }

    /**
     * Takes one rectangle of seen faces on {@code side}: {@code plane} 0 to 4 is how far from the block's low end it
     * lies, in cubes (0 or 4: on the block's own outside), and it reaches from (a0, b0) up to, not including, (a1, b1).
     */
    @FunctionalInterface
    public interface FaceTaker {
        void take(int side, int plane, int a0, int b0, int a1, int b1);
    }

    /**
     * Every face of {@code cubes} with nothing before it, joined into rectangles. {@code covered}: for each side, the 16
     * bits of what lies against it from the next block (null: nothing round it).
     */
    public static void faces(long cubes, int[] covered, FaceTaker taker) {
        for (int side = 0; side < SIDES; side++) {
            boolean up = (side & 1) == 1;
            for (int layer = 0; layer < 4; layer++) {
                boolean outside = layer == (up ? 3 : 0);
                int before = outside ? covered == null ? 0 : covered[side] : layer(cubes, side, up ? layer + 1 : layer - 1);
                rectangles(layer(cubes, side, layer) & ~before, side, up ? layer + 1 : layer, taker);
            }
        }
    }

    private static void rectangles(int bits, int side, int plane, FaceTaker taker) {
        while (bits != 0) {
            int first = Integer.numberOfTrailingZeros(bits);
            int a0 = first & 3;
            int b0 = first >> 2;
            int a1 = a0 + 1;
            while (a1 < 4 && (bits >> b0 * 4 + a1 & 1) != 0) {
                a1++;
            }
            int row = (1 << a1) - (1 << a0);
            int b1 = b0;
            while (b1 < 4 && (bits >> b1 * 4 & row) == row) {
                bits &= ~(row << b1 * 4);
                b1++;
            }
            taker.take(side, plane, a0, b0, a1, b1);
        }
    }
}

package com.antcolonies.cubes;

import java.util.Arrays;
import java.util.Map;
import java.util.TreeMap;

import net.minecraft.core.Direction;

/**
 * A shape to dig: which cubes go, in one block or in several. Half-size tunnels are 8 by 8 pixels (2 by 2 cubes) and run
 * along the middle of the block, cubes 1 and 2, so every piece meets every other whichever way it is turned. {@code floor}
 * is how many cubes of soil stay under the way in the block the piece is laid at, 0 to 3; where the way is higher than the block,
 * the shape goes on in the block above. A slope climbs a whole number of cubes each block, so the piece after it starts at
 * the floor it says.
 *
 * <p>A piece is laid at the block where its way starts (for a slope or shaft the lowest). The places {@link #dx}, {@link #dy},
 * {@link #dz} of its blocks are counted from that one, which is not always number 0 in the list. Always go through all of
 * them: a ceiling can reach into the next block.
 */
public final class CubeShape {
    /** Height and width of the way, in cubes. */
    private static final int BORE = 2;
    /** The longest slope or shaft in one piece. */
    public static final int MOST_BLOCKS = 64;

    private final int[] places;     // dx, dy, dz of each block, one after another
    private final long[] cubes;

    private CubeShape(int[] places, long[] cubes) {
        this.places = places;
        this.cubes = cubes;
    }

    // --- the shapes ------------------------------------------------------------------------------------------------------

    /** A level straight tunnel through one block, toward {@code way} (and just as well back): 16 cubes. */
    public static CubeShape straight(Direction way, int floor) {
        checkFloor(floor);
        Maker m = new Maker();
        for (int i = 0; i < 4; i++) {
            m.way(level(way), i, floor, BORE);
        }
        return m.make();
    }

    /** A level right-angle bend in one block, from its side {@code in} to its side {@code out}: 16 cubes. */
    public static CubeShape bend(Direction in, Direction out, int floor) {
        checkFloor(floor);
        if (level(in).getAxis() == level(out).getAxis()) {
            throw new IllegalArgumentException("Not a right angle: " + in + " to " + out);
        }
        Maker m = new Maker();
        for (int i = 1; i < 4; i++) {
            m.way(in, i, floor, BORE);
            m.way(out, i, floor, BORE);
        }
        return m.make();
    }

    /**
     * A slope of steps going up toward {@code up}, one cube up for two along, over so many blocks: it climbs 2 cubes a
     * block, so the way goes on at {@code floor + 2 blocks}. One cube more of headroom in front of every step's edge, the
     * last edge (where the next piece starts) too: 20 cubes a block.
     */
    public static CubeShape slope(Direction up, int floor, int blocks) {
        return steps(up, floor, blocks, 2);
    }

    /** The steep slope, one cube up for one along: it climbs 4 cubes, a whole block, each block. 24 cubes a block. */
    public static CubeShape steepSlope(Direction up, int floor, int blocks) {
        return steps(up, floor, blocks, 1);
    }

    private static CubeShape steps(Direction up, int floor, int blocks, int run) {
        checkFloor(floor);
        checkBlocks(blocks);
        Maker m = new Maker();
        for (int i = 0; i < 4 * blocks; i++) {
            boolean edge = i % run == run - 1;
            m.way(level(up), i, floor + i / run, edge ? BORE + 1 : BORE);
        }
        return m.make();
    }

    /**
     * A straight shaft up through so many blocks, with the end of the tunnel that comes in at its foot from the side {@code
     * foot} and the start of the one that leaves at its head to the side {@code head}, {@code 4 blocks} cubes higher. Both
     * ends have the wider cut measured in the sixth round (docs/reviews/half-tunnels-answer-to-astra.md), 16 cubes: at the
     * foot the inside corner, one cube higher; at the head the ceiling one cube higher over the shaft and the first 8
     * pixels of the tunnel, and the shaft's far wall one cube back, from one cube under the upper floor to the tunnel's
     * ceiling. Measured for two tunnels that go on the same way, foot and head on opposite sides, 2 blocks up.
     */
    public static CubeShape shaft(Direction foot, Direction head, int floor, int blocks) {
        checkFloor(floor);
        checkBlocks(blocks);
        level(foot);
        level(head);
        int upper = floor + 4 * blocks;
        Maker m = new Maker();
        for (int i = 1; i <= 2; i++) {
            m.way(foot, i, floor, upper + BORE - floor);        // the shaft itself
        }
        m.way(foot, 3, floor, BORE + 1);                        // the lower tunnel, and the inside corner
        m.way(head, 3, upper, BORE);                            // the upper tunnel
        for (int i = 1; i <= 4; i++) {
            m.way(head, i, upper + BORE, 1);                    // the ceiling over the shaft and 8 pixels of tunnel
        }
        m.way(head, 0, upper - 1, BORE + 1);                    // the far wall
        return m.make();
    }

    private static Direction level(Direction way) {
        if (way.getAxis() == Direction.Axis.Y) {
            throw new IllegalArgumentException("Tunnels run level, not " + way + "; up and down is a shaft");
        }
        return way;
    }

    private static void checkFloor(int floor) {
        if (floor < 0 || floor > 3) {
            throw new IllegalArgumentException("A floor of 0 to 3 cubes, not " + floor);
        }
    }

    private static void checkBlocks(int blocks) {
        if (blocks < 1 || blocks > MOST_BLOCKS) {
            throw new IllegalArgumentException("1 to " + MOST_BLOCKS + " blocks, not " + blocks);
        }
    }

    // --- what it holds ---------------------------------------------------------------------------------------------------

    /** How many blocks the shape digs in. */
    public int blocks() {
        return cubes.length;
    }

    /** Where its block number {@code i} lies, from the block the shape is laid at. */
    public int dx(int i) {
        return places[3 * i];
    }

    public int dy(int i) {
        return places[3 * i + 1];
    }

    public int dz(int i) {
        return places[3 * i + 2];
    }

    /** The cubes that go in its block number {@code i}, as a {@link CubeMask}; never none. */
    public long cubes(int i) {
        return cubes[i];
    }

    /** The cubes that go in the block at that place, from the block the shape is laid at: none where it has no part. */
    public long cubesAt(int dx, int dy, int dz) {
        for (int i = 0; i < cubes.length; i++) {
            if (dx(i) == dx && dy(i) == dy && dz(i) == dz) {
                return cubes[i];
            }
        }
        return CubeMask.EMPTY;
    }

    /** How many cubes the whole shape takes out of untouched soil. */
    public int count() {
        int n = 0;
        for (long c : cubes) {
            n += CubeMask.count(c);
        }
        return n;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof CubeShape s && Arrays.equals(places, s.places) && Arrays.equals(cubes, s.cubes);
    }

    @Override
    public int hashCode() {
        return 31 * Arrays.hashCode(places) + Arrays.hashCode(cubes);
    }

    /** Puts a shape together cube by cube, over block borders. */
    private static final class Maker {
        /** By place (y, z, x), so that the same shape is always the same list. */
        private final Map<Place, Long> blocks = new TreeMap<>();

        private record Place(int x, int y, int z) implements Comparable<Place> {
            @Override
            public int compareTo(Place o) {
                return y != o.y ? Integer.compare(y, o.y) : z != o.z ? Integer.compare(z, o.z) : Integer.compare(x, o.x);
            }
        }

        /**
         * One slice of a way through the middle of the block toward {@code toward}: the two cubes across, {@code along}
         * cubes from the side the way comes from (0 to 3 in the first block, more in the next), from {@code bottom} up.
         */
        void way(Direction toward, int along, int bottom, int height) {
            int at = toward.getAxisDirection() == Direction.AxisDirection.POSITIVE ? along : 3 - along;
            for (int across = 1; across <= 2; across++) {
                int x = toward.getAxis() == Direction.Axis.X ? at : across;
                int z = toward.getAxis() == Direction.Axis.X ? across : at;
                for (int y = bottom; y < bottom + height; y++) {
                    blocks.merge(new Place(x >> 2, y >> 2, z >> 2), CubeMask.bit(x & 3, y & 3, z & 3), (a, b) -> a | b);
                }
            }
        }

        CubeShape make() {
            int[] places = new int[3 * blocks.size()];
            long[] cubes = new long[blocks.size()];
            int i = 0;
            for (Map.Entry<Place, Long> e : blocks.entrySet()) {
                places[3 * i] = e.getKey().x();
                places[3 * i + 1] = e.getKey().y();
                places[3 * i + 2] = e.getKey().z();
                cubes[i++] = e.getValue();
            }
            return new CubeShape(places, cubes);
        }
    }
}

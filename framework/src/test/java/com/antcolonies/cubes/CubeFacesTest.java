package com.antcolonies.cubes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;

import org.junit.jupiter.api.Test;

class CubeFacesTest {
    private static final int[][] STEP = {{0, -1, 0}, {0, 1, 0}, {0, 0, -1}, {0, 0, 1}, {-1, 0, 0}, {1, 0, 0}};

    /** The slow, plain way: every cube's six faces looked at one by one, as side, plane, a, b. */
    private static Set<String> seen(long cubes, int[] covered) {
        Set<String> out = new HashSet<>();
        for (int i = 0; i < 64; i++) {
            if ((cubes >>> i & 1) == 0) {
                continue;
            }
            int[] p = {CubeMask.x(i), CubeMask.y(i), CubeMask.z(i)};
            for (int side = 0; side < 6; side++) {
                int x = p[0] + STEP[side][0], y = p[1] + STEP[side][1], z = p[2] + STEP[side][2];
                int a = side < 4 ? p[0] : p[2], b = side < 2 ? p[2] : p[1];
                boolean inside = x >= 0 && x < 4 && y >= 0 && y < 4 && z >= 0 && z < 4;
                boolean hidden = inside ? CubeMask.has(cubes, x, y, z) : covered != null && (covered[side] >> a + 4 * b & 1) != 0;
                if (!hidden) {
                    int along = p[side < 2 ? 1 : side < 4 ? 2 : 0];
                    out.add(side + " " + (along + (side & 1)) + " " + a + " " + b);
                }
            }
        }
        return out;
    }

    @Test
    void rectanglesAreExactlyTheSeenFaces() {
        Random random = new Random(7);
        for (int n = 0; n < 3000; n++) {
            long cubes = switch (n % 3) {
                case 0 -> random.nextLong();
                case 1 -> random.nextLong() | random.nextLong() | random.nextLong();
                default -> ~CubeMask.box(random.nextInt(3), random.nextInt(3), random.nextInt(3), 3, 4, 4);
            };
            int[] covered = n % 2 == 0 ? null : random.ints(6, 0, 0x10000).toArray();
            Set<String> drawn = new HashSet<>();
            CubeFaces.faces(cubes, covered, (side, plane, a0, b0, a1, b1) -> {
                for (int a = a0; a < a1; a++) {
                    for (int b = b0; b < b1; b++) {
                        assertEquals(true, drawn.add(side + " " + plane + " " + a + " " + b), "a face drawn twice");
                    }
                }
            });
            assertEquals(seen(cubes, covered), drawn);
        }
    }

    @Test
    void fewRectanglesForTheShapesOfATunnel() {
        assertEquals(6, count(CubeMask.FULL, null));
        assertEquals(0, count(CubeMask.EMPTY, null));
        int[] soilRound = {0xFFFF, 0xFFFF, 0xFFFF, 0xFFFF, 0xFFFF, 0xFFFF};
        // 8 by 8 pixels along z, in the middle of the block, all soil round it: four walls and nothing else.
        assertEquals(4, count(~CubeMask.box(1, 1, 0, 3, 3, 4), soilRound));
    }

    private static int count(long cubes, int[] covered) {
        int[] n = {0};
        CubeFaces.faces(cubes, covered, (side, plane, a0, b0, a1, b1) -> n[0]++);
        return n[0];
    }

    @Test
    void wholeSides() {
        assertEquals(63, CubeFaces.wholeSides(CubeMask.FULL));
        assertEquals(63, CubeFaces.wholeSides(~CubeMask.box(1, 1, 1, 3, 3, 3)));      // hollow inside only
        long bitten = ~CubeMask.bit(1, 3, 0);                                         // on top, at the north edge
        assertEquals(63 & ~(1 << 1) & ~(1 << 2), CubeFaces.wholeSides(bitten));
        assertFalse((CubeFaces.wholeSides(~CubeMask.box(1, 1, 0, 3, 3, 4)) & 0b1100) != 0); // through from north to south
    }
}

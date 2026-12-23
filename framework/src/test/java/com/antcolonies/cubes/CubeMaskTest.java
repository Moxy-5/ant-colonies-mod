package com.antcolonies.cubes;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

/** Written from the promises alone, without the code. */
class CubeMaskTest {
    static long bitOf(int x, int y, int z) {
        return 1L << (x + 4 * z + 16 * y);
    }

    @Test
    void constants() {
        assertEquals(0L, CubeMask.EMPTY);
        assertEquals(-1L, CubeMask.FULL);
        assertEquals(4, CubeMask.SIDE);
        assertEquals(64, CubeMask.CUBES);
        assertEquals(4, CubeMask.CUBE_PIXELS);
    }

    @Test
    void indexGoesThereAndBack() {
        for (int x = 0; x < 4; x++) for (int y = 0; y < 4; y++) for (int z = 0; z < 4; z++) {
            int i = CubeMask.index(x, y, z);
            assertEquals(x + 4 * z + 16 * y, i);
            assertEquals(List.of(x, y, z), List.of(CubeMask.x(i), CubeMask.y(i), CubeMask.z(i)));
            assertEquals(bitOf(x, y, z), CubeMask.bit(x, y, z));
            assertTrue(CubeMask.has(bitOf(x, y, z), x, y, z));
            assertFalse(CubeMask.has(~bitOf(x, y, z), x, y, z));
        }
    }

    @Test
    void outsideTheBlockThrows() {
        for (int[] c : new int[][] {{-1, 0, 0}, {4, 0, 0}, {0, -1, 0}, {0, 4, 0}, {0, 0, -1}, {0, 0, 4}}) {
            assertThrows(IllegalArgumentException.class, () -> CubeMask.index(c[0], c[1], c[2]));
            assertThrows(IllegalArgumentException.class, () -> CubeMask.bit(c[0], c[1], c[2]));
            assertThrows(IllegalArgumentException.class, () -> CubeMask.has(-1L, c[0], c[1], c[2]));
        }
    }

    @Test
    void countEmptyFull() {
        assertEquals(0, CubeMask.count(0L));
        assertEquals(64, CubeMask.count(-1L));
        assertEquals(2, CubeMask.count(bitOf(0, 0, 0) | bitOf(3, 3, 3)));      // (the sign bit counts too)
        assertTrue(CubeMask.isEmpty(0L) && CubeMask.isFull(-1L));
        assertFalse(CubeMask.isEmpty(bitOf(3, 3, 3)) || CubeMask.isFull(~bitOf(3, 3, 3)) || CubeMask.isFull(0L) || CubeMask.isEmpty(-1L));
    }

    @Test
    void everyBox() {
        for (int x0 = 0; x0 <= 4; x0++) for (int x1 = x0; x1 <= 4; x1++)
            for (int y0 = 0; y0 <= 4; y0++) for (int y1 = y0; y1 <= 4; y1++)
                for (int z0 = 0; z0 <= 4; z0++) for (int z1 = z0; z1 <= 4; z1++)
                    assertEquals(slowBox(x0, y0, z0, x1, y1, z1), CubeMask.box(x0, y0, z0, x1, y1, z1));
    }

    @Test
    void boxCornersOutsideThrow() {
        List<List<Integer>> passed = new ArrayList<>();
        for (int i = 0; i < 6; i++) for (int bad : new int[] {-1, 5}) {
            int[] c = {0, 0, 0, 4, 4, 4};
            c[i] = bad;
            try {
                CubeMask.box(c[0], c[1], c[2], c[3], c[4], c[5]);
                passed.add(List.of(c[0], c[1], c[2], c[3], c[4], c[5]));
            } catch (IllegalArgumentException right) {
                // as promised
            }
        }
        assertEquals(List.of(), passed);
    }

    @Test
    void boxesAreExactlyTheMask() {
        assertEquals(List.of(), taken(0L));
        assertEquals(List.of(List.of(0, 0, 0, 4, 4, 4)), taken(-1L));
        Random r = new Random(1);
        for (int n = 0; n < 3000; n++) {
            long mask = switch (n % 3) { case 0 -> r.nextLong(); case 1 -> r.nextLong() & r.nextLong() & r.nextLong(); default -> r.nextLong() | r.nextLong() | r.nextLong(); };
            long sum = 0;
            for (List<Integer> b : taken(mask)) {
                long box = slowBox(b.get(0), b.get(1), b.get(2), b.get(3), b.get(4), b.get(5));
                assertTrue(box != 0 && (sum & box) == 0, "empty or overlapping");
                sum |= box;
            }
            assertEquals(mask, sum);
            assertEquals(taken(mask), taken(mask));
        }
    }

    private static List<List<Integer>> taken(long mask) {
        List<List<Integer>> all = new ArrayList<>();
        CubeMask.boxes(mask, (x0, y0, z0, x1, y1, z1) -> all.add(List.of(x0, y0, z0, x1, y1, z1)));
        return all;
    }

    private static long slowBox(int x0, int y0, int z0, int x1, int y1, int z1) {
        long m = 0;
        for (int x = x0; x < x1; x++) for (int y = y0; y < y1; y++) for (int z = z0; z < z1; z++) m |= bitOf(x, y, z);
        return m;
    }
}

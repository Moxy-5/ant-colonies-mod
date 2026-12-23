package com.antcolonies.cubes;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

/** The shapes, cube by cube, worked out from the plan's text. */
class CubeShapeTest {
    static final Direction[] AROUND = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};

    /** Cubes counted from the first block's corner, told along a direction: a = 0 is where one walks in, 3 the last cube of the block, 4 the next block. Always the two middle cubes wide. */
    private static final class Cubes {
        final Set<List<Integer>> all = new HashSet<>();

        Cubes add(Direction way, int a, int fromY, int toY) {
            for (int y = fromY; y < toY; y++) for (int c = 1; c <= 2; c++) all.add(switch (way) {
                case EAST -> List.of(a, y, c);
                case WEST -> List.of(3 - a, y, c);
                case SOUTH -> List.of(c, y, a);
                default -> List.of(c, y, 3 - a);
            });
            return this;
        }

        Map<List<Integer>, Long> blocks() {
            Map<List<Integer>, Long> m = new HashMap<>();
            for (List<Integer> c : all) {
                int x = c.get(0), y = c.get(1), z = c.get(2);
                m.merge(List.of(Math.floorDiv(x, 4), Math.floorDiv(y, 4), Math.floorDiv(z, 4)),
                        CubeMaskTest.bitOf(Math.floorMod(x, 4), Math.floorMod(y, 4), Math.floorMod(z, 4)), (p, q) -> p | q);
            }
            return m;
        }
    }

    private static void same(Cubes want, CubeShape got, String what) {
        Map<List<Integer>, Long> m = new HashMap<>();
        for (int i = 0; i < got.blocks(); i++) {
            assertNotEquals(0L, got.cubes(i), what + ": a block with nothing to dig");
            assertNull(m.put(List.of(got.dx(i), got.dy(i), got.dz(i)), got.cubes(i)), what + ": a block told twice");
        }
        assertEquals(want.blocks(), m, what);
        assertEquals(want.all.size(), got.count(), what);
        for (int x = -5; x <= 5; x++) for (int y = -2; y <= 6; y++) for (int z = -5; z <= 5; z++)
            assertEquals(m.getOrDefault(List.of(x, y, z), 0L), got.cubesAt(x, y, z), what);
    }

    @Test
    void straight() {
        for (Direction d : AROUND) for (int f = 0; f < 4; f++) {
            Cubes c = new Cubes();
            for (int a = 0; a < 4; a++) c.add(d, a, f, f + 2);
            same(c, CubeShape.straight(d, f), d + " " + f);
            assertEquals(16, CubeShape.straight(d, f).count());
            assertEquals(f == 3 ? 2 : 1, CubeShape.straight(d, f).blocks());
        }
        assertEquals(CubeMask.box(0, 1, 1, 4, 3, 3), CubeShape.straight(Direction.EAST, 1).cubesAt(0, 0, 0));
        assertEquals(CubeMask.box(1, 0, 0, 3, 1, 4), CubeShape.straight(Direction.NORTH, 3).cubesAt(0, 1, 0));
    }

    @Test
    void bend() {
        for (Direction in : AROUND) for (Direction out : AROUND) for (int f = 0; f < 4; f++) {
            if (in.getAxis() == out.getAxis()) {
                int floor = f;
                assertThrows(IllegalArgumentException.class, () -> CubeShape.bend(in, out, floor));
                continue;
            }
            Cubes c = new Cubes().add(in, 1, f, f + 2).add(in, 2, f, f + 2).add(in, 3, f, f + 2).add(out, 3, f, f + 2);
            same(c, CubeShape.bend(in, out, f), in + " " + out + " " + f);
            assertEquals(16, CubeShape.bend(in, out, f).count());
        }
        assertEquals(CubeMask.box(0, 0, 1, 3, 2, 3) | CubeMask.box(1, 0, 3, 3, 2, 4), CubeShape.bend(Direction.WEST, Direction.SOUTH, 0).cubesAt(0, 0, 0));
    }

    @Test
    void slope() {
        for (Direction d : AROUND) for (int f = 0; f < 4; f++) for (int n = 1; n <= 4; n++) {
            Cubes c = new Cubes();
            for (int a = 0; a < 4 * n; a++) {
                int floor = f + a / 2;
                c.add(d, a, floor, floor + (a % 2 == 1 ? 3 : 2));       // (the next cube is a step up: one more overhead)
            }
            same(c, CubeShape.slope(d, f, n), d + " " + f + " " + n);
            assertEquals(20 * n, CubeShape.slope(d, f, n).count());
        }
        assertEquals(CubeMask.box(0, 0, 1, 2, 2, 3) | CubeMask.box(1, 2, 1, 2, 3, 3) | CubeMask.box(2, 1, 1, 4, 3, 3) | CubeMask.box(3, 3, 1, 4, 4, 3),
                CubeShape.slope(Direction.EAST, 0, 1).cubesAt(0, 0, 0));
    }

    @Test
    void steepSlope() {
        for (Direction d : AROUND) for (int f = 0; f < 4; f++) for (int n = 1; n <= 4; n++) {
            Cubes c = new Cubes();
            for (int a = 0; a < 4 * n; a++) c.add(d, a, f + a, f + a + 3);
            same(c, CubeShape.steepSlope(d, f, n), d + " " + f + " " + n);
            assertEquals(24 * n, CubeShape.steepSlope(d, f, n).count());
        }
    }

    @Test
    void shaft() {
        for (Direction foot : AROUND) for (Direction head : AROUND) for (int f = 0; f < 4; f++) for (int n = 1; n <= 3; n++) {
            int top = f + 4 * n;
            Cubes c = new Cubes().add(foot, 3, f, f + 2).add(head, 3, top, top + 2);
            for (int a = 1; a <= 2; a++) c.add(foot, a, f, top + 2);
            assertEquals(16 * n + 16, c.all.size());
            c.add(foot, 3, f + 2, f + 3);                                       // foot: the inside corner
            for (int a = 1; a <= 4; a++) c.add(head, a, top + 2, top + 3);      // head: the ceiling over 16 px, the last 4 in the next block
            c.add(head, 0, top - 1, top + 2);                                   // head: the far wall, 12 px high
            String what = foot + " " + head + " " + f + " " + n;
            assertEquals(16 * n + 32, c.all.size(), what);                      // (the cut is 16 cubes, a quarter of a block)
            same(c, CubeShape.shaft(foot, head, f, n), what);
        }
    }

    @Test
    void shaftByHand() {
        // In from the south, out to the north, as in the film: the far wall is on the south side.
        CubeShape s = CubeShape.shaft(Direction.SOUTH, Direction.NORTH, 0, 1);
        assertEquals(CubeMask.box(1, 0, 1, 3, 4, 3) | CubeMask.box(1, 0, 3, 3, 3, 4) | CubeMask.box(1, 3, 3, 3, 4, 4), s.cubesAt(0, 0, 0));
        assertEquals(CubeMask.box(1, 0, 0, 3, 3, 3) | CubeMask.box(1, 0, 3, 3, 2, 4), s.cubesAt(0, 1, 0));
        assertEquals(CubeMask.box(1, 2, 3, 3, 3, 4), s.cubesAt(0, 1, -1));
        assertEquals(48, s.count());
        assertEquals(3, s.blocks());
    }

    @Test
    void wrongAsksThrow() {
        Direction e = Direction.EAST, n = Direction.NORTH;
        for (Direction v : new Direction[] {Direction.UP, Direction.DOWN}) {
            no(() -> CubeShape.straight(v, 0));
            no(() -> CubeShape.bend(v, e, 0));
            no(() -> CubeShape.bend(e, v, 0));
            no(() -> CubeShape.slope(v, 0, 1));
            no(() -> CubeShape.steepSlope(v, 0, 1));
            no(() -> CubeShape.shaft(v, e, 0, 1));
            no(() -> CubeShape.shaft(e, v, 0, 1));
        }
        for (int f : new int[] {-1, 4}) {
            no(() -> CubeShape.straight(e, f));
            no(() -> CubeShape.bend(e, n, f));
            no(() -> CubeShape.slope(e, f, 1));
            no(() -> CubeShape.steepSlope(e, f, 1));
            no(() -> CubeShape.shaft(e, n, f, 1));
        }
        for (int b : new int[] {0, -1, 65, 1 << 29}) {
            no(() -> CubeShape.slope(e, 0, b));
            no(() -> CubeShape.steepSlope(e, 0, b));
            no(() -> CubeShape.shaft(e, n, 0, b));
        }
    }

    private static void no(Runnable ask) {
        assertThrows(IllegalArgumentException.class, ask::run);
    }

    @Test
    void equalByContent() {
        for (int f = 0; f < 4; f++) {
            equal(CubeShape.straight(Direction.EAST, f), CubeShape.straight(Direction.WEST, f));    // (the same cubes walked the other way)
            equal(CubeShape.bend(Direction.EAST, Direction.NORTH, f), CubeShape.bend(Direction.NORTH, Direction.EAST, f));
            equal(CubeShape.shaft(Direction.EAST, Direction.NORTH, f, 2), CubeShape.shaft(Direction.EAST, Direction.NORTH, f, 2));
            equal(CubeShape.slope(Direction.WEST, f, 3), CubeShape.slope(Direction.WEST, f, 3));
        }
        assertNotEquals(CubeShape.straight(Direction.EAST, 0), CubeShape.straight(Direction.EAST, 1));
        assertNotEquals(CubeShape.straight(Direction.EAST, 0), CubeShape.straight(Direction.NORTH, 0));
        assertNotEquals(CubeShape.slope(Direction.EAST, 0, 1), CubeShape.slope(Direction.EAST, 0, 2));
        assertNotEquals(CubeShape.straight(Direction.EAST, 0), null);
    }

    private static void equal(CubeShape a, CubeShape b) {
        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
    }
}

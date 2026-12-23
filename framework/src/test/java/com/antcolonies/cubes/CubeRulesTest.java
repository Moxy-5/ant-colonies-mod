package com.antcolonies.cubes;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

/** The room rules, against numbers worked out by hand and against a slow search written from the promises alone (the "slow" methods). */
class CubeRulesTest {
    private static final Direction N = Direction.NORTH, E = Direction.EAST, S = Direction.SOUTH, W = Direction.WEST, U = Direction.UP, D = Direction.DOWN;
    private static final double[][] BODIES = {{3.3, 3.1}, {3.7, 3.8}, {5.7, 3.1}, {6.8, 3.8}, {3.1, 5.7}, {7.9, 7.9}, {8.1, 3.9}, {12, 7}};
    private static final int[][] CORNERS = {{0, 0, 0}, {15, 15, 15}, {-1, -1, -1}, {-17, 63, 31}, {1000000, -64, -1000001}};

    // ---- a pretend ground

    static final class Soil implements CubeGround {
        final Map<List<Integer>, Long> blocks = new HashMap<>();

        @Override
        public long cubes(int x, int y, int z) {
            return blocks.getOrDefault(List.of(x, y, z), -1L);
        }

        /** Everything here in cubes: block * 4 + 0..3. */
        boolean soil(int x, int y, int z) {
            return (cubes(x >> 2, y >> 2, z >> 2) & CubeMaskTest.bitOf(x & 3, y & 3, z & 3)) != 0;
        }

        Soil set(boolean soil, int x, int y, int z) {
            long bit = CubeMaskTest.bitOf(x & 3, y & 3, z & 3), old = cubes(x >> 2, y >> 2, z >> 2);
            blocks.put(List.of(x >> 2, y >> 2, z >> 2), soil ? old | bit : old & ~bit);
            return this;
        }

        Soil box(boolean soil, int x0, int y0, int z0, int x1, int y1, int z1) {
            for (int x = x0; x < x1; x++) for (int y = y0; y < y1; y++) for (int z = z0; z < z1; z++) set(soil, x, y, z);
            return this;
        }

        Soil dig(int x0, int y0, int z0, int x1, int y1, int z1) {
            return box(false, x0, y0, z0, x1, y1, z1);
        }

        Soil dig(CubeShape s, int x, int y, int z) {
            for (int i = 0; i < s.blocks(); i++) {
                int bx = x + s.dx(i), by = y + s.dy(i), bz = z + s.dz(i);
                blocks.put(List.of(bx, by, bz), cubes(bx, by, bz) & ~s.cubes(i));
            }
            return this;
        }
    }

    // ---- the slow reference

    /** The cube just inside the side's face, at square u, v. */
    private static int[] inside(int x, int y, int z, Direction side, int u, int v) {
        int[] c = switch (side) {
            case NORTH -> new int[] {u, v, 0};
            case SOUTH -> new int[] {u, v, 3};
            case WEST -> new int[] {0, v, u};
            case EAST -> new int[] {3, v, u};
            case DOWN -> new int[] {u, 0, v};
            case UP -> new int[] {u, 3, v};
        };
        return new int[] {4 * x + c[0], 4 * y + c[1], 4 * z + c[2]};
    }

    private static int slowHole(Soil g, int x, int y, int z, Direction s) {
        int hole = 0;
        for (int q = 0; q < 16; q++) {
            int[] c = inside(x, y, z, s, q & 3, q >> 2);
            if (!g.soil(c[0], c[1], c[2]) && !g.soil(c[0] + s.getStepX(), c[1] + s.getStepY(), c[2] + s.getStepZ())) hole |= 1 << q;
        }
        return hole;
    }

    private static Set<Opening> slowOpenings(Soil g, int x, int y, int z, Direction s) {
        int left = slowHole(g, x, y, z, s);
        Set<Opening> all = new HashSet<>();
        while (left != 0) {
            int one = Integer.lowestOneBit(left), before = 0;
            while (one != before) {
                before = one;
                for (int q = 0; q < 16; q++) if ((one >> q & 1) != 0) for (int p = 0; p < 16; p++)
                    if (Math.abs((p & 3) - (q & 3)) + Math.abs((p >> 2) - (q >> 2)) == 1 && (left >> p & 1) != 0) one |= 1 << p;
            }
            all.add(new Opening(x, y, z, s, one));
            left &= ~one;
        }
        return all;
    }

    private static long slowReachable(Soil g, int x, int y, int z, Direction from, List<Integer> stands) {
        int nx = x + from.getStepX(), ny = y + from.getStepY(), nz = z + from.getStepZ();
        Set<List<Integer>> seen = new HashSet<>();
        ArrayDeque<List<Integer>> open = new ArrayDeque<>();
        for (int s : stands) {
            List<Integer> c = List.of(4 * nx + (s & 3), 4 * ny + (s >> 4), 4 * nz + (s >> 2 & 3));
            if (!g.soil(c.get(0), c.get(1), c.get(2)) && seen.add(c)) open.add(c);
        }
        long bite = 0;
        while (!open.isEmpty()) {
            List<Integer> c = open.poll();
            for (Direction d : Direction.values()) {
                int cx = c.get(0) + d.getStepX(), cy = c.get(1) + d.getStepY(), cz = c.get(2) + d.getStepZ();
                boolean here = cx >> 2 == x && cy >> 2 == y && cz >> 2 == z, there = cx >> 2 == nx && cy >> 2 == ny && cz >> 2 == nz;
                if (g.soil(cx, cy, cz)) bite |= here ? CubeMaskTest.bitOf(cx & 3, cy & 3, cz & 3) : 0;
                else if ((here || there) && seen.add(List.of(cx, cy, cz))) open.add(List.of(cx, cy, cz));
            }
        }
        return bite;
    }

    /** A slice of a body: its lowest cube, the axis it walks along, the axis its width lies on. The third axis holds its height. */
    private record Slice(int x, int y, int z, int along, int wide) { }

    /** The whole search for a body w cubes wide and h high: along its way one cube at a time, and any turn whose whole box is free. */
    private static final class Slow {
        final Soil g;
        final int w, h;
        final int[] lo = new int[3], hi = new int[3];

        Slow(Soil g, Opening a, Opening b, int w, int h) {
            this.g = g;
            this.w = w;
            this.h = h;
            int[][] p = {{a.x(), a.y(), a.z()}, {a.x() + a.side().getStepX(), a.y() + a.side().getStepY(), a.z() + a.side().getStepZ()},
                    {b.x(), b.y(), b.z()}, {b.x() + b.side().getStepX(), b.y() + b.side().getStepY(), b.z() + b.side().getStepZ()}};
            for (int i = 0; i < 3; i++) {
                lo[i] = 4 * Math.min(Math.min(p[0][i], p[1][i]), Math.min(p[2][i], p[3][i]));
                hi[i] = 4 * Math.max(Math.max(p[0][i], p[1][i]), Math.max(p[2][i], p[3][i])) + 4;
            }
        }

        boolean free(int[] at, int[] size) {
            for (int i = 0; i < 3; i++) if (at[i] < lo[i] || at[i] + size[i] > hi[i]) return false;
            for (int x = 0; x < size[0]; x++) for (int y = 0; y < size[1]; y++) for (int z = 0; z < size[2]; z++)
                if (g.soil(at[0] + x, at[1] + y, at[2] + z)) return false;
            return true;
        }

        int[] size(int along, int wide) {
            int[] s = {h, h, h};
            s[along] = 1;
            s[wide] = w;
            return s;
        }

        /** Where the slice stands in the opening, on its inner side, all of it in squares that are open now. */
        Set<Slice> in(Opening o) {
            Set<Slice> all = new HashSet<>();
            int live = o.cubes() & slowHole(g, o.x(), o.y(), o.z(), o.side());
            int along = o.side().getAxis().ordinal(), uAxis = along == 0 ? 2 : 0, vAxis = 3 - along - uAxis;
            for (int wide : new int[] {uAxis, vAxis}) {
                int nu = wide == uAxis ? w : h, nv = wide == uAxis ? h : w;
                for (int u = 0; u + nu <= 4; u++) for (int v = 0; v + nv <= 4; v++) if (full(live, u, v, nu, nv)) {
                    int[] c = inside(o.x(), o.y(), o.z(), o.side(), u, v);
                    all.add(new Slice(c[0], c[1], c[2], along, wide));
                }
            }
            return all;
        }

        boolean joined(Opening a, Opening b) {
            Set<Slice> goal = in(b), seen = in(a);
            if (goal.isEmpty()) return false;
            ArrayDeque<Slice> open = new ArrayDeque<>(seen);
            while (!open.isEmpty()) {
                Slice s = open.poll();
                if (goal.contains(s)) return true;
                int[] at = {s.x, s.y, s.z}, size = size(s.along, s.wide);
                int high = 3 - s.along - s.wide;
                for (int step = -1; step <= 1; step += 2) {
                    int[] to = at.clone();
                    to[s.along] += step;
                    if (free(to, size)) go(to, s.along, s.wide, seen, open);
                }
                turn(at, size, s.along, s.wide, w, s.wide, s.along, seen, open);                    // sideways
                turn(at, size, s.along, high, h, high, s.wide, seen, open);                         // up or down
            }
            return false;
        }

        /** Every free box round the slice, big by big on axes p and q; in it she may come to stand anywhere in the new way. */
        void turn(int[] at, int[] size, int p, int q, int big, int along, int wide, Set<Slice> seen, ArrayDeque<Slice> open) {
            int[] box = size.clone(), to = size(along, wide);
            box[p] = box[q] = big;
            for (int i = 0; i <= big - size[p]; i++) for (int j = 0; j <= big - size[q]; j++) {
                int[] from = at.clone();
                from[p] -= i;
                from[q] -= j;
                if (!free(from, box)) continue;
                for (int k = 0; k <= big - to[p]; k++) for (int m = 0; m <= big - to[q]; m++) {
                    int[] put = from.clone();
                    put[p] += k;
                    put[q] += m;
                    go(put, along, wide, seen, open);
                }
            }
        }

        static void go(int[] to, int along, int wide, Set<Slice> seen, ArrayDeque<Slice> open) {
            Slice s = new Slice(to[0], to[1], to[2], along, wide);
            if (seen.add(s)) open.add(s);
        }
    }

    private static boolean full(int squares, int u, int v, int nu, int nv) {
        for (int i = 0; i < nu; i++) for (int j = 0; j < nv; j++) if ((squares >> (u + i + 4 * (v + j)) & 1) == 0) return false;
        return true;
    }

    /** One-cube bodies: plain flooding of air through faces, with nothing of the slices above. */
    private static boolean slowLinked(Soil g, Opening a, Opening b) {
        Slow box = new Slow(g, a, b, 1, 1);
        Set<List<Integer>> seen = new HashSet<>(), goal = new HashSet<>();
        for (Slice s : box.in(a)) seen.add(List.of(s.x, s.y, s.z));
        for (Slice s : box.in(b)) goal.add(List.of(s.x, s.y, s.z));
        ArrayDeque<List<Integer>> open = new ArrayDeque<>(seen);
        while (!open.isEmpty()) {
            List<Integer> c = open.poll();
            if (goal.contains(c)) return true;
            for (Direction d : Direction.values()) {
                int[] to = {c.get(0) + d.getStepX(), c.get(1) + d.getStepY(), c.get(2) + d.getStepZ()};
                if (box.free(to, new int[] {1, 1, 1}) && seen.add(List.of(to[0], to[1], to[2]))) open.add(List.of(to[0], to[1], to[2]));
            }
        }
        return false;
    }

    // ---- sizes, holes

    @Test
    void cubesForItsBorders() {
        double[] px = {0.5, 3.3, 3.8, 4, 4.0005, 4.01, 5.7, 7.9, 8, 8.01, 12, 12.01, 16, 16.0005, 16.1, 1000, Double.POSITIVE_INFINITY, Double.NaN};
        int[] want = {1, 1, 1, 1, 1, 2, 2, 2, 2, 3, 3, 4, 4, 4, 5, 5, 5, 5};
        for (int i = 0; i < px.length; i++) assertEquals(want[i], CubeRules.cubesFor(px[i]), px[i] + " px");
    }

    @Test
    void openingToldFromBehind() {
        assertEquals(new Opening(-1, 15, 3, E, 0x8001), new Opening(0, 15, 3, W, 0x8001).fromBehind());
        assertEquals(new Opening(2, 16, 3, D, 6), new Opening(2, 15, 3, U, 6).fromBehind());
        for (Direction d : Direction.values()) {
            Opening o = new Opening(-1, 0, 16, d, 0x1234);
            assertEquals(o, o.fromBehind().fromBehind());
        }
        assertThrows(IllegalArgumentException.class, () -> new Opening(0, 0, 0, N, 0x10000));
        assertThrows(IllegalArgumentException.class, () -> new Opening(0, 0, 0, N, -1));
    }

    @Test
    void openingBitsByHand() {
        // One cube each side of the border, off the middle, so that a swapped u and v shows.
        Soil g = new Soil().dig(3, 1, 2, 5, 2, 3);
        assertEquals(List.of(new Opening(0, 0, 0, E, 1 << 2 + 4)), CubeRules.openings(g, 0, 0, 0, E));
        assertEquals(List.of(new Opening(1, 0, 0, W, 1 << 2 + 4)), CubeRules.openings(g, 1, 0, 0, W));
        g = new Soil().dig(1, 2, -1, 2, 3, 1);
        assertEquals(1 << 1 + 8, CubeRules.hole(g, 0, 0, 0, N));
        assertEquals(1 << 1 + 8, CubeRules.hole(g, 0, 0, -1, S));
        g = new Soil().dig(1, 63, 3, 2, 65, 4);                                 // (y 15 to 16)
        assertEquals(1 << 1 + 12, CubeRules.hole(g, 0, 15, 0, U));
        assertEquals(1 << 1 + 12, CubeRules.hole(g, 0, 16, 0, D));
        assertEquals(List.of(), CubeRules.openings(g, 0, 15, 0, D));
    }

    @Test
    void touchingAtACornerIsTwoHoles() {
        Soil g = new Soil().dig(3, 0, 0, 5, 1, 1).dig(3, 1, 1, 5, 2, 2);
        assertEquals(Set.of(new Opening(0, 0, 0, E, 1), new Opening(0, 0, 0, E, 1 << 5)), Set.copyOf(CubeRules.openings(g, 0, 0, 0, E)));
        // the end of one row and the start of the next are no neighbours
        g = new Soil().dig(3, 0, 3, 5, 1, 4).dig(3, 1, 0, 5, 2, 1);
        assertEquals(2, CubeRules.openings(g, 0, 0, 0, E).size());
        assertEquals(1 << 3 | 1 << 4, CubeRules.hole(g, 0, 0, 0, E));
    }

    @Test
    void fitsByHand() {
        Opening tunnel = new Opening(0, 0, 0, E, 0x0066), low = new Opening(0, 0, 0, E, 0x0006), tall = new Opening(0, 0, 0, E, 0x0022), whole = new Opening(0, 0, 0, E, 0xFFFF);
        for (double[] b : new double[][] {{3.3, 3.1}, {3.7, 3.8}, {5.7, 3.1}, {6.8, 3.8}, {7.9, 7.9}, {8, 8}}) assertTrue(CubeRules.fits(tunnel, b[0], b[1]));
        assertFalse(CubeRules.fits(tunnel, 8.1, 3));
        assertTrue(CubeRules.fits(low, 6.8, 3.8) && CubeRules.fits(tall, 6.8, 3.8) && CubeRules.fits(low, 3.8, 6.8));        // (on its side too)
        assertFalse(CubeRules.fits(low, 6.8, 4.01) || CubeRules.fits(tall, 7.9, 7.9));
        assertTrue(CubeRules.fits(low, 8, 4));
        assertTrue(CubeRules.fits(whole, 16, 16));
        assertFalse(CubeRules.fits(whole, 16.1, 1) || CubeRules.fits(whole, 1, 16.1) || CubeRules.fits(whole, Double.NaN, 1) || CubeRules.fits(whole, 1, Double.NaN));
        assertFalse(CubeRules.fits(new Opening(0, 0, 0, E, 0), 1, 1));
        assertFalse(CubeRules.fits(new Opening(0, 0, 0, E, 1 << 3 | 1 << 4), 5, 3));      // (two row ends side by side in the number)
    }

    @Test
    void fitsEveryHole() {
        for (int c = 0; c < 65536; c++) {
            Opening o = new Opening(0, 0, 0, N, c);
            for (int w = 1; w <= 4; w++) for (int h = w; h <= 4; h++) {
                boolean want = false;
                for (int u = 0; u < 4 && !want; u++) for (int v = 0; v < 4 && !want; v++)
                    want = u + w <= 4 && v + h <= 4 && full(c, u, v, w, h) || u + h <= 4 && v + w <= 4 && full(c, u, v, h, w);
                if (want != CubeRules.fits(o, 4 * w, 4 * h) || want != CubeRules.fits(o, 4 * h, 4 * w)) fail(Integer.toHexString(c) + " " + w + " by " + h);
            }
        }
    }

    // ---- digging

    @Test
    void reachableByHand() {
        Soil g = new Soil().dig(4, 0, 0, 8, 4, 4);                              // the block to the east is open, this one whole
        assertEquals(-1L, CubeRules.remaining(g, 0, 0, 0));
        assertEquals(0L, CubeRules.remaining(g, 1, 0, 0));
        assertEquals(CubeMask.box(3, 0, 0, 4, 4, 4), CubeRules.reachable(g, 0, 0, 0, E));
        assertEquals(CubeMask.box(3, 0, 0, 4, 4, 4), CubeRules.reachable(g, 0, 0, 0, E, 63));
        assertEquals(0L, CubeRules.reachable(g, 0, 0, 0, W));
        assertEquals(0L, CubeRules.reachable(g, 0, 0, 0, W, 0));                // she would stand in soil
        g.dig(3, 1, 1, 4, 2, 2);                                                // one cube bitten: the one behind it, and its four sides
        assertEquals(CubeMask.box(3, 0, 0, 4, 4, 4) & ~CubeMask.bit(3, 1, 1) | CubeMask.bit(2, 1, 1), CubeRules.reachable(g, 0, 0, 0, E, 0));
        for (int bad : new int[] {-1, 64}) assertThrows(IllegalArgumentException.class, () -> CubeRules.reachable(new Soil(), 0, 0, 0, E, bad));
    }

    @Test
    void aWallKeepsHerFromTheOtherHalf() {
        Soil g = new Soil().dig(4, 0, 0, 8, 4, 4).box(true, 4, 0, 2, 8, 4, 3);  // a wall across the open block, z 2
        assertEquals(CubeMask.box(3, 0, 0, 4, 4, 2), CubeRules.reachable(g, 0, 0, 0, E, CubeMask.index(0, 0, 0)));
        assertEquals(CubeMask.box(3, 0, 3, 4, 4, 4), CubeRules.reachable(g, 0, 0, 0, E, CubeMask.index(0, 0, 3)));
        assertEquals(CubeMask.box(3, 0, 0, 4, 4, 4) & ~CubeMask.box(3, 0, 2, 4, 4, 3), CubeRules.reachable(g, 0, 0, 0, E));
        g.dig(4, 0, 8, 12, 4, 9).dig(8, 0, 0, 9, 4, 9);                          // a way round it outside the two blocks does not count
        assertEquals(CubeMask.box(3, 0, 0, 4, 4, 2), CubeRules.reachable(g, 0, 0, 0, E, 0));
    }

    @Test
    void shapeDoneOnlyWhenAllOfIt() {
        long shape = CubeMask.box(1, 0, 1, 3, 2, 3);
        assertTrue(CubeRules.shapeDone(~shape, shape) && CubeRules.shapeDone(0L, shape));
        assertFalse(CubeRules.shapeDone(~shape | CubeMask.bit(1, 0, 1), shape));
        CubeShape shaft = CubeShape.shaft(W, N, 3, 2);
        for (int[] at : CORNERS) {
            Soil g = new Soil();
            assertFalse(CubeRules.shapeDone(g, at[0], at[1], at[2], shaft));
            g.dig(shaft, at[0], at[1], at[2]);
            assertTrue(CubeRules.shapeDone(g, at[0], at[1], at[2], shaft));
            for (int i = 0; i < shaft.blocks(); i++) {                           // one cube back in any of its blocks
                List<Integer> b = List.of(at[0] + shaft.dx(i), at[1] + shaft.dy(i), at[2] + shaft.dz(i));
                long was = g.blocks.get(b);
                g.blocks.put(b, was | Long.highestOneBit(shaft.cubes(i)));
                assertFalse(CubeRules.shapeDone(g, at[0], at[1], at[2], shaft));
                g.blocks.put(b, was);
            }
        }
    }

    // ---- putting down

    @Test
    void roomToPutDownByHand() {
        Soil g = new Soil().dig(-4, 60, -4, 4, 64, 4);                          // a room 32 px wide over the borders at 0
        assertTrue(CubeRules.roomToPutDown(g, -2, 60, -2, 16, 16, 16));
        assertFalse(CubeRules.roomToPutDown(g, -2, 60, -2, 16.1, 4, 4) || CubeRules.roomToPutDown(g, -2, 60, -2, 4, 4, Double.NaN));
        assertFalse(CubeRules.roomToPutDown(g, 1, 60, 0, 16, 4, 4));            // into the wall
        assertFalse(CubeRules.roomToPutDown(g, 0, 61, 0, 4, 4, 4));             // in the air
        assertFalse(CubeRules.roomToPutDown(g, 0, 61, 0, 4, 16, 4));            // through the ceiling
        assertFalse(CubeRules.roomToPutDown(g, 0, 59, 0, 4, 4, 4));             // in the floor
        g.set(false, 1, 59, 1);                                                 // a hole under one corner
        assertFalse(CubeRules.roomToPutDown(g, 0, 60, 0, 8, 4, 8));
        assertTrue(CubeRules.roomToPutDown(g, 0, 60, 0, 8, 4, 4));
        assertFalse(CubeRules.soilAt(g, -1, 60, -4) || CubeRules.soilAt(g, 1, 59, 1));
        assertTrue(CubeRules.soilAt(g, -5, 60, -4) && CubeRules.soilAt(g, -1, 59, -1));
    }

    // ---- against the slow search, on random grounds

    @Test
    void randomReachable() {
        Random r = new Random(2);
        for (int n = 0; n < 1500; n++) {
            int[] at = CORNERS[n % CORNERS.length];
            Direction from = Direction.values()[r.nextInt(6)];
            Soil g = new Soil();
            for (Direction d : Direction.values()) g.blocks.put(List.of(at[0] + d.getStepX(), at[1] + d.getStepY(), at[2] + d.getStepZ()), mask(r, n));
            g.blocks.put(List.of(at[0], at[1], at[2]), mask(r, n / 3));
            int stand = r.nextInt(64);
            List<Integer> all = new ArrayList<>();
            for (int i = 0; i < 64; i++) all.add(i);
            assertEquals(slowReachable(g, at[0], at[1], at[2], from, List.of(stand)), CubeRules.reachable(g, at[0], at[1], at[2], from, stand), "ground " + n);
            assertEquals(slowReachable(g, at[0], at[1], at[2], from, all), CubeRules.reachable(g, at[0], at[1], at[2], from), "ground " + n);
        }
    }

    private static long mask(Random r, int n) {
        return switch (n % 3) { case 0 -> r.nextLong(); case 1 -> r.nextLong() & r.nextLong(); default -> r.nextLong() | r.nextLong(); };
    }

    @Test
    void randomOpenings() {
        Random r = new Random(3);
        for (int n = 0; n < 1000; n++) {
            int[] at = CORNERS[n % CORNERS.length];
            Soil g = new Soil();
            g.blocks.put(List.of(at[0], at[1], at[2]), r.nextLong() & r.nextLong());
            for (Direction d : Direction.values()) g.blocks.put(List.of(at[0] + d.getStepX(), at[1] + d.getStepY(), at[2] + d.getStepZ()), r.nextLong() & r.nextLong());
            for (Direction d : Direction.values()) {
                List<Opening> got = CubeRules.openings(g, at[0], at[1], at[2], d);
                assertEquals(slowOpenings(g, at[0], at[1], at[2], d), new HashSet<>(got), "ground " + n + " " + d);
                assertEquals(got.size(), new HashSet<>(got).size());
                assertEquals(slowHole(g, at[0], at[1], at[2], d), CubeRules.hole(g, at[0], at[1], at[2], d));
            }
        }
    }

    @Test
    void randomPutDown() {
        Random r = new Random(4);
        double[] sizes = {3.3, 4, 4.01, 5.7, 8, 12, 16, 16.1};
        int yes = 0;
        for (int n = 0; n < 4000; n++) {
            int[] at = CORNERS[n % CORNERS.length];
            int cx = 4 * at[0] + 2, cy = 4 * at[1] + 2, cz = 4 * at[2] + 2;
            Soil g = new Soil().dig(cx, cy, cz, cx + 1 + r.nextInt(4), cy + 1 + r.nextInt(4), cz + 1 + r.nextInt(4));
            if (n % 4 == 0) g.set(r.nextBoolean(), cx + r.nextInt(3), cy - r.nextInt(2), cz + r.nextInt(3));
            double sx = sizes[r.nextInt(8)], sy = sizes[r.nextInt(8)], sz = sizes[r.nextInt(8)];
            boolean want = sx <= 16 && sy <= 16 && sz <= 16;
            for (int x = 0; x < Math.ceil(sx / 4); x++) for (int z = 0; z < Math.ceil(sz / 4); z++) {
                want &= g.soil(cx + x, cy - 1, cz + z);
                for (int y = 0; y < Math.ceil(sy / 4); y++) want &= !g.soil(cx + x, cy + y, cz + z);
            }
            yes += want ? 1 : 0;
            assertEquals(want, CubeRules.roomToPutDown(g, cx, cy, cz, sx, sy, sz), "ground " + n);
        }
        assertTrue(yes > 200, "too few yes: " + yes);
    }

    /** Two blocks each way, boxes dug at random, a few cubes put back. */
    private static Soil caves(Random r, int[] at, int boxes, int back) {
        Soil g = new Soil();
        for (int i = 0; i < boxes; i++) {
            int[] lo = new int[3], hi = new int[3];
            for (int k = 0; k < 3; k++) {
                lo[k] = r.nextInt(7);
                hi[k] = Math.min(8, lo[k] + 1 + r.nextInt(5));
            }
            g.dig(4 * at[0] + lo[0], 4 * at[1] + lo[1], 4 * at[2] + lo[2], 4 * at[0] + hi[0], 4 * at[1] + hi[1], 4 * at[2] + hi[2]);
        }
        for (int i = 0; i < back; i++) g.set(true, 4 * at[0] + r.nextInt(8), 4 * at[1] + r.nextInt(8), 4 * at[2] + r.nextInt(8));
        return g;
    }

    private static List<Opening> openingsIn(Soil g, int[] at) {
        List<Opening> all = new ArrayList<>();
        for (int i = 0; i < 8; i++) for (Direction d : Direction.values())
            all.addAll(slowOpenings(g, at[0] + (i & 1), at[1] + (i >> 1 & 1), at[2] + (i >> 2), d));
        return all;
    }

    @Test
    void randomJoinedOneCube() {
        Random r = new Random(5);
        int yes = 0, no = 0;
        for (int n = 0; n < 500; n++) {
            Soil g = caves(r, CORNERS[n % CORNERS.length], 5 + r.nextInt(5), r.nextInt(60));
            List<Opening> all = openingsIn(g, CORNERS[n % CORNERS.length]);
            for (int k = 0; k < 8 && !all.isEmpty(); k++) {
                Opening a = all.get(r.nextInt(all.size())), b = all.get(r.nextInt(all.size()));
                boolean want = slowLinked(g, a, b);
                if (want) yes++; else no++;
                assertEquals(want, CubeRules.joined(g, a, b, 3.7, 3.8), () -> "ground " + a + " to " + b);
                assertEquals(want, CubeRules.joined(g, b.fromBehind(), a, 4, 3.1));
            }
        }
        assertTrue(yes > 300 && no > 300, yes + " yes, " + no + " no");
    }

    @Test
    void randomJoinedBigger() {
        Random r = new Random(6);
        Map<String, int[]> seen = new HashMap<>();
        List<String> wrong = new ArrayList<>();
        for (int n = 0; n < 500; n++) {
            Soil g = caves(r, CORNERS[n % CORNERS.length], 5 + r.nextInt(6), r.nextInt(12));
            List<Opening> all = openingsIn(g, CORNERS[n % CORNERS.length]);
            double[] body = BODIES[2 + n % 6];
            int w = (int) Math.ceil(body[0] / 4), h = (int) Math.ceil(body[1] / 4);
            all.removeIf(o -> !CubeRules.fits(o, body[0], body[1]));
            for (int k = 0; k < 4 && !all.isEmpty(); k++) {
                Opening a = all.get(r.nextInt(all.size())), b = all.get(r.nextInt(all.size()));
                boolean want = new Slow(g, a, b, w, h).joined(a, b);
                seen.computeIfAbsent(w + "x" + h, x -> new int[2])[want ? 1 : 0]++;
                if (want != CubeRules.joined(g, a, b, body[0], body[1])) wrong.add("ground " + n + ", " + w + "x" + h + ", want " + want + ": " + a + " to " + b);
            }
        }
        assertEquals(List.of(), wrong);
        seen.forEach((k, v) -> assertTrue(v[0] > 5 && v[1] > 5, k + ": " + v[0] + " no, " + v[1] + " yes"));
    }

    /** A to B and B to C is A to C, when the box round A and C is the whole ground. */
    @Test
    void joinedHandsOn() {
        Random r = new Random(7);
        int used = 0;
        for (int n = 0; n < 400; n++) {
            int[] at = CORNERS[n % CORNERS.length];
            Soil g = caves(r, at, 9, 40).dig(4 * at[0] + 1, 4 * at[1] + 1, 4 * at[2] + 3, 4 * at[0] + 2, 4 * at[1] + 2, 4 * at[2] + 5)
                    .dig(4 * at[0] + 6, 4 * at[1] + 6, 4 * at[2] + 3, 4 * at[0] + 7, 4 * at[1] + 7, 4 * at[2] + 5);
            List<Opening> as = CubeRules.openings(g, at[0], at[1], at[2], S), cs = CubeRules.openings(g, at[0] + 1, at[1] + 1, at[2] + 1, N);
            Opening a = as.get(0), c = cs.get(0);
            for (Opening b : openingsIn(g, at)) if (CubeRules.joined(g, a, b, 3, 3) && CubeRules.joined(g, b, c, 3, 3)) {
                used++;
                assertTrue(CubeRules.joined(g, a, c, 3, 3), "ground " + n + " by way of " + b);
            }
        }
        assertTrue(used > 100, "only " + used);
    }

    // ---- joined by hand

    /** The first opening on that side; the tests below dig only one there. */
    private static Opening at(CubeGround g, int x, int y, int z, Direction side) {
        List<Opening> all = CubeRules.openings(g, x, y, z, side);
        assertFalse(all.isEmpty(), "no opening at " + x + " " + y + " " + z + " " + side);
        return all.get(0);
    }

    @Test
    void aFilledOpeningIsJoinedWithNothing() {
        Soil g = new Soil().dig(-8, 1, 1, 12, 3, 3);
        Opening a = at(g, -1, 0, 0, E), b = at(g, 1, 0, 0, E);
        for (double[] body : new double[][] {{3.3, 3.1}, {6.8, 3.8}, {7.9, 7.9}, {8, 8}}) {
            assertTrue(CubeRules.joined(g, a, b, body[0], body[1]) && CubeRules.joined(g, b, a, body[0], body[1]));
            assertTrue(CubeRules.joined(g, a, a, body[0], body[1]) && CubeRules.joined(g, a, a.fromBehind(), body[0], body[1]));
        }
        for (double[] body : new double[][] {{8.1, 3}, {3, 8.1}, {16.1, 1}, {1, 16.1}, {Double.NaN, 3}, {3, Double.NaN}}) assertFalse(CubeRules.joined(g, a, b, body[0], body[1]));
        g.box(true, 0, 1, 1, 1, 2, 3);                                          // the lower half of a filled: a wide one still goes, a tall one not
        assertTrue(CubeRules.joined(g, a, b, 3.3, 3.1) && CubeRules.joined(g, a, b, 6.8, 3.8));
        assertFalse(CubeRules.joined(g, a, b, 7.9, 7.9));
        g.set(true, 0, 2, 1);                                                   // one square left
        assertTrue(CubeRules.joined(g, a, b, 3.3, 3.1));
        assertFalse(CubeRules.joined(g, a, b, 5.7, 3.1));
        g.set(true, 0, 2, 2);
        assertFalse(CubeRules.joined(g, a, b, 3.3, 3.1) || CubeRules.joined(g, a, a, 3.3, 3.1) || CubeRules.joined(g, b, a, 3.3, 3.1));
    }

    @Test
    void aCornerIsNoWay() {
        Soil g = new Soil().dig(-2, 0, 0, 2, 1, 1).dig(2, 0, 1, 6, 1, 2);       // two rows that touch at an edge only
        assertFalse(CubeRules.joined(g, at(g, 0, 0, 0, W), at(g, 0, 0, 0, E), 3, 3));
        g.set(false, 2, 0, 0);
        assertTrue(CubeRules.joined(g, at(g, 0, 0, 0, W), at(g, 0, 0, 0, E), 3, 3));
    }

    @Test
    void aWayOutsideTheBoxDoesNotCount() {
        // Blocks 0, 1, 2 in a row, block 1 shut, a way round it one block to the south.
        Soil g = new Soil().dig(-4, 1, 1, 4, 3, 3).dig(8, 1, 1, 16, 3, 3).dig(1, 1, 1, 3, 3, 7).dig(9, 1, 1, 11, 3, 7).dig(1, 1, 5, 11, 3, 7);
        Opening a = at(g, 0, 0, 0, W), b = at(g, 2, 0, 0, E);
        for (double[] body : BODIES) assertFalse(CubeRules.joined(g, a, b, body[0], body[1]));
        Opening south = at(g, 2, 0, 0, S);                                      // its other side lies in the south row, so the box holds the way
        assertTrue(CubeRules.joined(g, a, south, 3.3, 3.1) && CubeRules.joined(g, a, south, 7.9, 7.9));
    }

    @Test
    void neverMoreThan16BlocksApart() {
        Soil g = new Soil().dig(-72, 1, 1, 144, 3, 3).dig(1, -72, 1, 3, 144, 3);
        for (int from : new int[] {-16, -1, 0}) {
            Opening a = at(g, from, 0, 0, W), d = at(g, 0, from, 0, D);
            assertTrue(CubeRules.joined(g, a, at(g, from + 15, 0, 0, W), 3.3, 3.1));
            assertTrue(CubeRules.joined(g, a, at(g, from + 16, 0, 0, W), 6.8, 3.8));
            assertTrue(CubeRules.joined(g, d, at(g, 0, from + 16, 0, D), 3.3, 3.1));
            for (double[] body : BODIES) {
                assertFalse(CubeRules.joined(g, a, at(g, from + 17, 0, 0, W), body[0], body[1]));
                assertFalse(CubeRules.joined(g, at(g, 0, from + 17, 0, D), d, body[0], body[1]));
            }
        }
    }

    @Test
    void ontoItsSideNeedsRoom() {
        // A slit two high and one wide, then one two wide and one high, met in one cube only; then a room of 2 by 2 between them.
        Soil g = new Soil().dig(-2, 1, 1, 2, 3, 2).dig(2, 1, 1, 6, 2, 3);
        Opening a = at(g, 0, 0, 0, W), b = at(g, 0, 0, 0, E);
        assertTrue(CubeRules.fits(a, 5.7, 3.1) && CubeRules.fits(b, 5.7, 3.1));
        assertTrue(CubeRules.joined(g, a, b, 3.3, 3.1));
        assertFalse(CubeRules.joined(g, a, b, 5.7, 3.1));
        g.dig(1, 1, 1, 2, 3, 3);
        assertTrue(CubeRules.joined(g, a, b, 5.7, 3.1) && CubeRules.joined(g, a, b, 3.1, 5.7));
    }

    @Test
    void aBigRoomDoesNotHang() {
        // The dearest ask there is: a wide body, open air 17 blocks each way, and a goal shut in a pocket of its own.
        Soil g = new Soil().dig(0, 0, 0, 68, 68, 68);
        g.box(true, 64, 64, 64, 68, 68, 68).dig(65, 65, 65, 72, 67, 67);
        Opening a = at(g, 0, 0, 0, E), b = at(g, 16, 16, 16, E);
        assertTimeout(java.time.Duration.ofSeconds(5), () -> assertFalse(CubeRules.joined(g, a, b, 5.7, 3.1)));     // (it took 0.8 s once, now a few hundredths)
    }

    @Test
    void bitesFromInsideTheBlock() {
        Soil g = new Soil().dig(5, 1, 1, 7, 3, 3).dig(4, 0, 0, 5, 1, 1).dig(0, 0, 0, 4, 4, 4);
        long[] want = {0};
        for (int i = 0; i < 64; i++) {      // the soil round the 2 by 2 by 2 hole, but not that round the shut-off corner
            int x = i & 3, y = i >> 4, z = i >> 2 & 3, off = 0;
            for (int c : new int[] {x - 1, y - 1, z - 1}) off += c < 0 ? -c : c > 1 ? c - 1 : 0;
            if (off == 1) want[0] |= 1L << i;
        }
        assertEquals(24, Long.bitCount(want[0]));
        assertEquals(want[0], CubeRules.reachableInside(g, 1, 0, 0, CubeMask.index(1, 1, 1)));
        assertEquals(0, CubeRules.reachableInside(g, 1, 0, 0, CubeMask.index(3, 3, 3)));       // (she stands in soil)
        assertThrows(IllegalArgumentException.class, () -> CubeRules.reachableInside(g, 1, 0, 0, 64));
    }

    // ---- end to end

    /** Digs pieces one after another, each where the last one came out. */
    private static final class Digger {
        final Soil g = new Soil();
        final List<int[]> plugs = new ArrayList<>();       // (a cube of each cut across the way, and its axis)
        final int turn;
        int x, y, z, floor;
        Direction way;

        Digger(int[] at, int turn, int floor) {
            x = at[0];
            y = at[1];
            z = at[2];
            this.turn = turn;
            this.floor = floor;
            way = turned(E);
        }

        Direction turned(Direction d) {
            for (int i = 0; i < turn; i++) d = d.getClockWise();
            return d;
        }

        void add(CubeShape s, int blocks, int climb, Direction out) {
            g.dig(s, x, y, z);
            assertTrue(CubeRules.shapeDone(g, x, y, z, s));
            x += way.getStepX() * (blocks - 1) + out.getStepX();
            z += way.getStepZ() * (blocks - 1) + out.getStepZ();
            floor += climb;
            y += floor >> 2;
            floor &= 3;
            way = out;
            plugs.add(new int[] {x, y, z, floor, way.getAxis().ordinal()});
        }

        /** The two openings (floor 3: the lower of them) by which the last piece was left. */
        Opening behind() {
            return at(g, x, y, z, way.getOpposite());
        }

        void all() {
            add(CubeShape.straight(way, floor), 1, 0, way);
            add(CubeShape.straight(way, floor), 1, 0, way);
            add(CubeShape.bend(way.getOpposite(), turned(S), floor), 1, 0, turned(S));
            add(CubeShape.slope(way, floor, 2), 2, 4, way);
            add(CubeShape.steepSlope(way, floor, 1), 1, 4, way);
            add(CubeShape.shaft(way.getOpposite(), turned(E), floor, 2), 1, 8, turned(E));
            add(CubeShape.straight(way, floor), 1, 0, way);
            g.dig(CubeShape.straight(way, floor), x, y, z);
        }
    }

    @Test
    void aWholeTunnelIsJoined() {
        for (int[] at : CORNERS) for (int turn = 0; turn < 4; turn++) for (int floor = 0; floor < 4; floor++) {
            Digger d = new Digger(new int[] {at[0] - 1, at[1], at[2]}, turn, floor);
            Direction first = d.way;
            d.all();
            Opening a = at(d.g, at[0] - 1, at[1], at[2], first), b = d.behind();
            String what = List.of(at[0], at[1], at[2]) + " turned " + turn + " floor " + floor;
            assertEquals(at[1] + 4, d.y, what);
            for (int i = 0; i < 5; i++) {
                assertTrue(CubeRules.joined(d.g, a, b, BODIES[i][0], BODIES[i][1]), what);
                assertTrue(CubeRules.joined(d.g, b, a, BODIES[i][0], BODIES[i][1]), what);
            }
            for (int[] p : d.plugs.subList(1, 6)) {                              // two by two cubes back, in the first slice after each piece
                List<int[]> cubes = new ArrayList<>();
                Direction.Axis axis = Direction.Axis.values()[p[4]];
                // the slice on the side she comes from is cube 0 of the block or cube 3, by the way she goes; both are shut
                for (int s : new int[] {0, 3}) for (int c = 1; c <= 2; c++) for (int y = 0; y < 3; y++)
                    cubes.add(new int[] {4 * p[0] + (axis == Direction.Axis.X ? s : c), 4 * p[1] + p[3] + y, 4 * p[2] + (axis == Direction.Axis.X ? c : s)});
                Map<List<Integer>, Long> was = new HashMap<>(d.g.blocks);
                for (int[] c : cubes) d.g.set(true, c[0], c[1], c[2]);
                for (double[] body : BODIES) assertFalse(CubeRules.joined(d.g, a, b, body[0], body[1]), what + " shut at " + List.of(p[0], p[1], p[2]));
                d.g.blocks.clear();
                d.g.blocks.putAll(was);
            }
            assertTrue(CubeRules.joined(d.g, a, b, 3.3, 3.1), what);
        }
    }

    /** Each piece alone and every body, against the slow search: whatever the rule says of a tall one on the steps, the library says too. */
    @Test
    void everyPieceAndBody() {
        for (int[] at : CORNERS) for (int floor = 0; floor < 4; floor++) for (int kind = 0; kind < 5; kind++) {
            Digger d = new Digger(at, floor + kind, floor);
            Direction in = d.way.getOpposite(), right = d.way.getClockWise();
            d.g.dig(CubeShape.straight(d.way, floor), at[0] + in.getStepX(), at[1], at[2] + in.getStepZ());
            switch (kind) {
                case 0 -> d.add(CubeShape.straight(d.way, floor), 1, 0, d.way);
                case 1 -> d.add(CubeShape.bend(in, right, floor), 1, 0, right);
                case 2 -> d.add(CubeShape.slope(d.way, floor, 2), 2, 4, d.way);
                case 3 -> d.add(CubeShape.steepSlope(d.way, floor, 1), 1, 4, d.way);
                default -> d.add(CubeShape.shaft(in, right, floor, 2), 1, 8, right);
            }
            d.g.dig(CubeShape.straight(d.way, d.floor), d.x, d.y, d.z);
            Opening a = at(d.g, at[0], at[1], at[2], in), b = d.behind();
            for (double[] body : BODIES) {
                int w = (int) Math.ceil(body[0] / 4), h = (int) Math.ceil(body[1] / 4);
                boolean want = new Slow(d.g, a, b, w, h).joined(a, b);
                String what = "piece " + kind + " floor " + floor + " body " + body[0] + " by " + body[1];
                if (Math.min(w, h) == 1 && Math.max(w, h) <= 2) assertTrue(want, what);
                if (Math.max(w, h) > 2) assertFalse(want, what);
                assertEquals(want, CubeRules.joined(d.g, a, b, body[0], body[1]), what);
            }
        }
    }
}

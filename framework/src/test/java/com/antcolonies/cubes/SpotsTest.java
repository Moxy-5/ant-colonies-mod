package com.antcolonies.cubes;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

/** Spots and ways, against slow versions that look at one cube after another, and on every shape as it is laid in soil. */
class SpotsTest {
    static final Direction[] AROUND = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};

    // ---- a tunnel as it is dug

    /** A way of one block. */
    record Node(int x, int y, int z, long way) {
        SpotPath.Stretch stretch() {
            return new SpotPath.Stretch(x, y, z, way);
        }
    }

    /** Pieces laid one after another in full soil: each starts at the block and floor where the one before it ends. */
    static final class Tunnel {
        final CubeRulesTest.Soil soil = new CubeRulesTest.Soil();
        final String name;
        Direction way;
        int x = -1, y = -1, z = -1, floor;
        /** The first and the last spot, in cubes of the world. */
        final int[] first;
        int[] last;

        Tunnel(String name, Direction way, int floor) {
            this.name = name + " " + way + " floor " + floor;
            this.way = way;
            this.floor = floor;
            first = spot(0);
            straight(2);
        }

        /** The spot over cubes {@code a} and {@code a + 1} along the way in this block. */
        private int[] spot(int a) {
            int c = way.getAxisDirection() == Direction.AxisDirection.POSITIVE ? a : 2 - a;
            boolean alongX = way.getAxis() == Direction.Axis.X;
            return new int[] {4 * x + (alongX ? c : 1), 4 * y + floor, 4 * z + (alongX ? 1 : c)};
        }

        /** Digs a piece, and goes on where it ends: so many blocks on toward {@code out}, so many cubes higher. */
        private Tunnel lay(CubeShape s, Direction out, int blocks, int climb) {
            soil.dig(s, x, y, z);
            way = out;
            last = null;
            x += blocks * out.getStepX();
            z += blocks * out.getStepZ();
            y += floor + climb >> 2;
            floor = floor + climb & 3;
            return this;
        }

        Tunnel straight(int n) {
            for (int i = 0; i < n; i++) {
                int[] end = spot(2);
                lay(CubeShape.straight(way, floor), way, 1, 0);
                last = end;
            }
            return this;
        }

        Tunnel bend(Direction out) {
            return lay(CubeShape.bend(way.getOpposite(), out, floor), out, 1, 0);
        }

        Tunnel slope(int blocks) {
            return lay(CubeShape.slope(way, floor, blocks), way, blocks, 2 * blocks);
        }

        Tunnel steep(int blocks) {
            return lay(CubeShape.steepSlope(way, floor, blocks), way, blocks, 4 * blocks);
        }

        Tunnel shaft(Direction head, int blocks) {
            return lay(CubeShape.shaft(way.getOpposite(), head, floor, blocks), head, 1, 4 * blocks);
        }

        /** The ways from the first spot to the last, found over the links; null if there is no going through. */
        List<Node> route() {
            Node start = nodeAt(first), goal = nodeAt(last);
            Map<Node, Node> from = new HashMap<>(Map.of(start, start));
            ArrayDeque<Node> open = new ArrayDeque<>(from.keySet());
            while (!open.isEmpty() && !from.containsKey(goal)) {
                Node n = open.poll();
                for (int[] d : around()) {
                    for (long w : Spots.ways(Spots.at(soil, n.x + d[0], n.y + d[1], n.z + d[2]))) {
                        Node next = new Node(n.x + d[0], n.y + d[1], n.z + d[2], w);
                        if (Spots.linked(n.way, w, d[0], d[1], d[2]) && from.putIfAbsent(next, n) == null) open.add(next);
                    }
                }
            }
            if (!from.containsKey(goal)) return null;
            List<Node> route = new ArrayList<>(List.of(goal));
            while (route.get(0) != start) route.add(0, from.get(route.get(0)));
            return route;
        }

        private Node nodeAt(int[] s) {
            int bx = s[0] >> 2, by = s[1] >> 2, bz = s[2] >> 2;
            long way = Spots.wayOf(Spots.ways(Spots.at(soil, bx, by, bz)), CubeMask.index(s[0] & 3, s[1] & 3, s[2] & 3));
            assertNotEquals(0, way, name + ": no spot at " + Arrays.toString(s));
            return new Node(bx, by, bz, way);
        }
    }

    /** Every shape in every direction and at every floor, two straight blocks before it and two after. */
    static List<Tunnel> tunnels() {
        List<Tunnel> all = new ArrayList<>();
        for (Direction d : AROUND) for (int f = 0; f < 4; f++) {
            all.add(new Tunnel("straight", d, f).straight(2));
            for (int n = 1; n <= 3; n++) {
                all.add(new Tunnel("slope " + n, d, f).slope(n).straight(2));
                all.add(new Tunnel("steep " + n, d, f).steep(n).straight(2));
            }
            for (Direction out : AROUND) {
                if (out.getAxis() != d.getAxis()) all.add(new Tunnel("bend to " + out, d, f).bend(out).straight(2));
                for (int n = 1; n <= 3; n++) all.add(new Tunnel("shaft " + n + " to " + out, d, f).shaft(out, n).straight(2));
            }
        }
        return all;
    }

    /** The 26 blocks around one. */
    static List<int[]> around() {
        List<int[]> all = new ArrayList<>();
        for (int x = -1; x <= 1; x++) for (int y = -1; y <= 1; y++) for (int z = -1; z <= 1; z++) if ((x | y | z) != 0) all.add(new int[] {x, y, z});
        return all;
    }

    // ---- the slow versions

    /** Free, and soil at one of the 20 cubes under it or beside it. */
    static boolean slowSpot(CubeRulesTest.Soil g, int x, int y, int z) {
        boolean held = false;
        for (int a = -1; a <= 2; a++) for (int b = -1; b <= 1; b++) for (int c = -1; c <= 2; c++) {
            boolean outX = a < 0 || a > 1, outY = b < 0, outZ = c < 0 || c > 1;
            int outside = (outX ? 1 : 0) + (outY ? 1 : 0) + (outZ ? 1 : 0);
            if (outside < 2 && g.soil(x + a, y + b, z + c)) {
                if (outside == 0) return false;
                held = true;
            }
        }
        return held;
    }

    /** One cube apart along one or two axes. */
    static boolean near(int dx, int dy, int dz) {
        int far = dx * dx + dy * dy + dz * dz;
        return far == 1 || far == 2;
    }

    static boolean near(int a, int b, int dx, int dy, int dz) {
        return near(4 * dx + CubeMask.x(b) - CubeMask.x(a), 4 * dy + CubeMask.y(b) - CubeMask.y(a), 4 * dz + CubeMask.z(b) - CubeMask.z(a));
    }

    private static List<Long> slowWays(long spots) {
        List<Long> all = new ArrayList<>();
        for (int s = 0; s < 64; s++) {
            int spot = s;
            if ((spots >>> s & 1) == 0 || all.stream().anyMatch(w -> (w >>> spot & 1) != 0)) continue;
            long way = 1L << s;
            ArrayDeque<Integer> open = new ArrayDeque<>(List.of(s));
            while (!open.isEmpty()) {
                int a = open.poll();
                for (int b = 0; b < 64; b++) if ((spots & ~way) >>> b << 63 != 0 && near(a, b, 0, 0, 0)) {
                    way |= 1L << b;
                    open.add(b);
                }
            }
            all.add(way);
        }
        all.sort(Comparator.comparingInt(w -> -Long.bitCount(w)));      // (keeps the lowest first among equals)
        return all;
    }

    /** Each bit set with this chance. */
    static long random(Random r, double chance) {
        long m = 0;
        for (int i = 0; i < 64; i++) if (r.nextDouble() < chance) m |= 1L << i;
        return m;
    }

    // ---- the tests

    @Test
    void spotsAsTheSlowWayFindsThem() {
        Random r = new Random(1);
        int found = 0;
        for (double soil : new double[] {0, 0.01, 0.03, 0.08, 0.15, 0.3, 0.5}) for (int round = 0; round < 150; round++) {
            int bx = r.nextInt(5) - 3, by = r.nextInt(5) - 3, bz = r.nextInt(5) - 3;
            CubeRulesTest.Soil g = new CubeRulesTest.Soil();
            for (int x = -1; x <= 1; x++) for (int y = -1; y <= 1; y++) for (int z = -1; z <= 1; z++) {
                int whole = r.nextInt(8);                   // now and then a block all soil or all air
                g.blocks.put(List.of(bx + x, by + y, bz + z), whole == 0 ? -1L : whole == 1 ? 0L : random(r, soil));
            }
            long want = 0;
            for (int s = 0; s < 64; s++) {
                int x = 4 * bx + CubeMask.x(s), y = 4 * by + CubeMask.y(s), z = 4 * bz + CubeMask.z(s);
                boolean spot = slowSpot(g, x, y, z);
                assertEquals(spot, Spots.isSpot(g, x, y, z));
                if (spot) want |= 1L << s;
            }
            assertEquals(Long.toHexString(want), Long.toHexString(Spots.at(g, bx, by, bz)), "soil " + soil + ", round " + round);
            found += Long.bitCount(want);
        }
        assertTrue(found > 1000, "only " + found + " spots: nothing tested");
    }

    @Test
    void waysAsTheSlowWayFindsThem() {
        Random r = new Random(2);
        int crowded = 0;
        for (int round = 0; round < 4000; round++) {
            long spots = random(r, new double[] {0.03, 0.08, 0.15, 0.3, 0.6}[round % 5]);
            List<Long> want = slowWays(spots);
            if (want.size() > 4) {
                crowded++;
                want = want.subList(0, 4);
            }
            long[] got = Spots.ways(spots);
            assertEquals(want, Arrays.stream(got).boxed().toList(), Long.toHexString(spots));
            for (int s = 0; s < 64; s++) {
                long holds = 0, called = 0;
                for (long w : want) if ((w >>> s & 1) != 0) {
                    holds = w;
                    if ((w & (1L << s) - 1) == 0) {
                        called = w;
                        assertEquals(s, Spots.name(w));
                    }
                }
                assertEquals(holds, Spots.wayOf(got, s));
                assertEquals(called, Spots.named(got, s));
            }
        }
        assertTrue(crowded > 100);
        assertEquals(0, Spots.ways(0).length);
    }

    @Test
    void facingAndLinksAsTheSlowWayFindsThem() {
        Random r = new Random(3);
        int links = 0;
        for (int round = 0; round < 300; round++) {
            long a = random(r, 0.06), b = random(r, 0.06);
            for (int[] d : around()) {
                boolean linked = false;
                long facing = 0;
                for (int s = 0; s < 64; s++) for (int t = 0; t < 64 && (a >>> s & 1) != 0; t++) if (near(s, t, d[0], d[1], d[2])) {
                    facing |= 1L << s;
                    linked |= (b >>> t & 1) != 0;
                }
                assertEquals(linked, Spots.linked(a, b, d[0], d[1], d[2]));
                if (d[0] * d[1] * d[2] == 0) assertEquals(facing, Spots.facing(a, d[0], d[1], d[2]));
                if (linked) links++;
            }
        }
        assertTrue(links > 200);
    }

    @Test
    void theStepsAreTheEighteen() {
        Set<List<Integer>> steps = new HashSet<>();
        for (int s = 0; s < Spots.STEP_COUNT; s++) {
            assertTrue(near(Spots.stepX(s), Spots.stepY(s), Spots.stepZ(s)));
            assertEquals(s < 6, Math.abs(Spots.stepX(s)) + Math.abs(Spots.stepY(s)) + Math.abs(Spots.stepZ(s)) == 1, "the straight ones first");
            steps.add(List.of(Spots.stepX(s), Spots.stepY(s), Spots.stepZ(s)));
        }
        assertEquals(18, steps.size());
    }

    @Test
    void everyShapeIsOneTunnelFromEndToEnd() {
        for (Tunnel t : tunnels()) {
            List<Node> route = t.route();
            assertNotNull(route, t.name + ": not connected");
            Set<Spots.Kind> kinds = new HashSet<>();
            for (List<Integer> b : t.soil.blocks.keySet()) for (int[] d : around()) {
                int ways = Spots.ways(Spots.at(t.soil, b.get(0) + d[0], b.get(1) + d[1], b.get(2) + d[2])).length;
                assertTrue(ways <= 1, t.name + ": " + ways + " ways in one block");
            }
            for (Node n : route) kinds.add(Spots.kind(n.way));
            // A piece that lies only partly in a block can look tamer there than it is, but never wilder.
            Spots.Kind most = t.name.startsWith("shaft") ? Spots.Kind.SHAFT : t.name.startsWith("steep") ? Spots.Kind.STEEP
                    : t.name.startsWith("slope") ? Spots.Kind.GENTLE : Spots.Kind.LEVEL;
            for (Spots.Kind k : kinds) assertTrue(k.compareTo(most) <= 0, t.name + ": " + kinds);
            if (!t.name.startsWith("slope 1")) assertTrue(kinds.contains(most), t.name + ": " + kinds);
        }
    }
}

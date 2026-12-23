package com.antcolonies.cubes;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.PriorityQueue;
import java.util.Random;
import org.junit.jupiter.api.Test;

/** The shortest chain of spots, against a plain Dijkstra search. */
class SpotPathTest {
    /** The least cost over all chains that go through the stretches in their order; infinite if there is none. */
    private static double slow(List<SpotPath.Stretch> way, SpotPath.EndCost start, SpotPath.EndCost end) {
        double[] cost = new double[64 * way.size()];
        Arrays.fill(cost, Double.POSITIVE_INFINITY);
        PriorityQueue<double[]> open = new PriorityQueue<>((a, b) -> Double.compare(a[0], b[0]));
        for (int s = 0; s < 64; s++) if (holds(way.get(0), s)) open.add(new double[] {cost[s] = cost(start, way.get(0), s), s});
        double best = Double.POSITIVE_INFINITY;
        while (!open.isEmpty()) {
            double[] top = open.poll();
            int at = (int) top[1], i = at / 64, s = at % 64;
            if (top[0] > cost[at]) continue;
            if (i == way.size() - 1) best = Math.min(best, top[0] + cost(end, way.get(i), s));
            for (int j = i; j <= i + 1 && j < way.size(); j++) for (int t = 0; t < 64; t++) {
                SpotPath.Stretch a = way.get(i), b = way.get(j);
                int dx = b.x() - a.x(), dy = b.y() - a.y(), dz = b.z() - a.z();
                if (!holds(b, t) || !SpotsTest.near(s, t, dx, dy, dz)) continue;
                double far = far(sq(4 * dx + CubeMask.x(t) - CubeMask.x(s)) + sq(4 * dy + CubeMask.y(t) - CubeMask.y(s)) + sq(4 * dz + CubeMask.z(t) - CubeMask.z(s)));
                if (top[0] + far < cost[64 * j + t] - 1e-9) open.add(new double[] {cost[64 * j + t] = top[0] + far, 64 * j + t});
            }
        }
        return best;
    }

    /** What a step costs, by the square of its length: a slanting one a hair more than two straight ones. */
    private static double far(double square) {
        return square > 1.5 ? SpotPath.SLANT : square;
    }

    private static double sq(double d) {
        return d * d;
    }

    private static boolean holds(SpotPath.Stretch s, int spot) {
        return (s.way() >>> spot & 1) != 0;
    }

    private static double cost(SpotPath.EndCost c, SpotPath.Stretch s, int spot) {
        return c.of(4 * s.x() + CubeMask.x(spot), 4 * s.y() + CubeMask.y(spot), 4 * s.z() + CubeMask.z(spot));
    }

    @Test
    void costsNoMoreThanItMust() {
        Random r = new Random(4);
        int found = 0, none = 0;
        for (int round = 0; round < 1500; round++) {
            List<SpotPath.Stretch> way = new ArrayList<>();
            int x = -1, y = 0, z = -1;
            for (int n = 1 + r.nextInt(4); n > 0; n--) {
                long[] ways = Spots.ways(SpotsTest.random(r, 0.15 + 0.3 * r.nextDouble()));
                way.add(new SpotPath.Stretch(x, y, z, ways[r.nextInt(5) == 0 ? ways.length - 1 : 0]));
                int step = r.nextInt(Spots.STEP_COUNT);
                x += Spots.stepX(step);
                y += Spots.stepY(step);
                z += Spots.stepZ(step);
            }
            int a = r.nextInt(7), b = r.nextInt(7);
            SpotPath.EndCost start = (px, py, pz) -> (px + 2 * py + 3 * pz & 7) == a ? Double.POSITIVE_INFINITY : (5 * px + py + pz & 3) * 0.7;
            SpotPath.EndCost end = (px, py, pz) -> (3 * px + py + 2 * pz & 7) > b ? Double.POSITIVE_INFINITY : (px + 3 * py + pz & 3) * 1.1;
            double want = slow(way, start, end);
            List<SpotPath.Step> path = SpotPath.find(way, start, end);
            if (want == Double.POSITIVE_INFINITY) {
                assertNull(path);
                none++;
                continue;
            }
            assertNotNull(path);
            found++;
            SpotPath.Step first = path.get(0), last = path.get(path.size() - 1);
            assertEquals(0, first.stretch());
            assertEquals(way.size() - 1, last.stretch());
            double got = start.of(first.x(), first.y(), first.z()) + end.of(last.x(), last.y(), last.z());
            for (int i = 0; i < path.size(); i++) {
                SpotPath.Step p = path.get(i);
                SpotPath.Stretch in = way.get(p.stretch());
                assertTrue(p.x() >> 2 == in.x() && p.y() >> 2 == in.y() && p.z() >> 2 == in.z() && holds(in, CubeMask.index(p.x() & 3, p.y() & 3, p.z() & 3)));
                if (i == 0) continue;
                SpotPath.Step o = path.get(i - 1);
                assertTrue(p.stretch() == o.stretch() || p.stretch() == o.stretch() + 1);
                assertTrue(SpotsTest.near(p.x() - o.x(), p.y() - o.y(), p.z() - o.z()));
                got += far(sq(p.x() - o.x()) + sq(p.y() - o.y()) + sq(p.z() - o.z()));
            }
            assertEquals(want, got, 1e-6);
        }
        assertTrue(found > 300 && none > 100, found + " found, " + none + " not");
    }

    @Test
    void noPathWhereTheWaysAreNotLinked() {
        SpotPath.EndCost free = (x, y, z) -> 0;
        SpotPath.Stretch west = new SpotPath.Stretch(0, 0, 0, 1L), next = new SpotPath.Stretch(1, 0, 0, 1L), far = new SpotPath.Stretch(2, 0, 0, 1L);
        assertNull(SpotPath.find(List.of(west, next), free, free));
        assertNull(SpotPath.find(List.of(west, far), free, free));
        assertEquals(1, SpotPath.find(List.of(west), free, free).size());
        assertNull(SpotPath.find(List.of(west), free, (x, y, z) -> Double.POSITIVE_INFINITY));
    }
}

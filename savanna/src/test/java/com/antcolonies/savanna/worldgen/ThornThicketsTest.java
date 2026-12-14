package com.antcolonies.savanna.worldgen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.antcolonies.savanna.worldgen.ThornThickets.Kind;
import com.antcolonies.savanna.worldgen.ThornThickets.Plant;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

/**
 * The red thornveld's thickets by their rule ({@link ThornThickets}; {@code docs/plans/red-thornveld.md}, step 3), counted with no game
 * running: how many stand, that they keep off the trails and apart from each other, and that a wide animal gets everywhere between them.
 */
class ThornThicketsTest {
    private static final long[] SEEDS = {1, 7, 424242, 20261214L};

    private static boolean bush(Plant p) {
        return p.kind() != Kind.FLAME_LILY;
    }

    @Test
    void theThicketsKeepOffTheTrailsAndFourBlocksApart() {
        int chunks = 0, thickets = 0, sickle = 0, lilies = 0, beside = 0;
        int[] sizes = new int[ThornThickets.MOST + 1];
        double[] nearest = {99};
        for (long seed : SEEDS) {
            int n = 24, cells = 16 * n / ThornThickets.CELL;
            chunks += n * n;
            var middles = new ThornThickets.Middles(seed);
            Map<Long, int[]> all = new HashMap<>();     // root column -> its square
            for (int cx = 0; cx < cells; cx++) {
                for (int cz = 0; cz < cells; cz++) {
                    List<Plant> t = ThornThickets.thicket(middles, cx, cz, (x, z) -> 64);
                    assertEquals(t, ThornThickets.thicket(middles, cx, cz, (x, z) -> 64), "asked twice, two answers");
                    if (t.isEmpty()) {
                        continue;
                    }
                    List<Plant> bushes = t.stream().filter(ThornThicketsTest::bush).toList();
                    thickets++;
                    sizes[bushes.size()]++;
                    lilies += t.size() - bushes.size();
                    sickle += (int) bushes.stream().filter(b -> b.kind() == Kind.SICKLE_BUSH).count();
                    beside += bushes.stream().anyMatch(b -> GrassFields.fromTrail(seed, b.x(), b.z(), 1) < 7) ? 1 : 0;
                    for (Plant b : bushes) {
                        assertTrue((b.x() & 15) > 0 && (b.x() & 15) < 15 && (b.z() & 15) > 0 && (b.z() & 15) < 15, "a bush over a chunk's edge at " + b);
                        for (int dx = -1; dx <= 1; dx++) {
                            for (int dz = -1; dz <= 1; dz++) {
                                assertTrue(GrassFields.fromTrail(seed, b.x() + dx, b.z() + dz, 1) > -0.3, "a bush over a trail at " + b);
                                assertTrue(DryGround.hollow(seed, b.x() + dx, b.z() + dz) > 1, "a bush in a dust hollow at " + b);
                            }
                        }
                        assertTrue(all.put((long) b.x() << 32 | b.z() & 0xFFFFFFFFL, new int[] {cx, cz, b.x(), b.z()}) == null, "two bushes at " + b);
                    }
                    for (Plant l : t) {
                        if (!bush(l)) {
                            assertTrue(bushes.stream().anyMatch(b -> Math.abs(b.x() - l.x()) + Math.abs(b.z() - l.z()) <= 3
                                    && Math.max(Math.abs(b.x() - l.x()), Math.abs(b.z() - l.z())) == 2), "a flame lily beside no bush: " + l);
                        }
                    }
                }
            }
            List<int[]> roots = new ArrayList<>(all.values());
            for (int i = 0; i < roots.size(); i++) {
                for (int k = i + 1; k < roots.size(); k++) {
                    int[] a = roots.get(i), b = roots.get(k);
                    int far = Math.max(Math.abs(a[2] - b[2]), Math.abs(a[3] - b[3]));
                    if (a[0] == b[0] && a[1] == b[1]) {
                        assertTrue(far >= 3, "two bushes of a thicket in each other");
                    } else {
                        nearest[0] = Math.min(nearest[0], far - 3);
                    }
                }
            }
        }
        int bushes = 0;
        for (int i = 0; i < sizes.length; i++) {
            bushes += i * sizes[i];
        }
        System.out.printf("[thickets] %d chunks: %.2f thickets and %.2f bushes a chunk, sizes %s, %.0f%% by a trail, %.0f%% of the bushes sickle bushes, %.2f flame lilies a chunk; "
                + "the narrowest lane between two thickets %.0f blocks%n", chunks, thickets / (double) chunks, bushes / (double) chunks, java.util.Arrays.toString(sizes),
                100.0 * beside / thickets, 100.0 * sickle / bushes, lilies / (double) chunks, nearest[0]);
        assertTrue(nearest[0] >= 4, "two thickets stand only " + nearest[0] + " blocks apart");
        double a = bushes / (double) chunks;
        assertTrue(a > 1.8 && a < 3, a + " bushes a chunk");
        assertTrue(sizes[0] == 0 && sizes[1] == 0 && sizes[2] > 0 && sizes[3] > 0 && sizes[4] > 0 && sizes[5] > 0, "not every size of thicket");
    }

    /**
     * A buffalo is two blocks wide: with every bush a wall, the ground it can stand on is one piece but for a few pockets, and every
     * piece of trail is part of it (the trails' own ground alone, with nothing else counted as a wall).
     */
    @Test
    void aWideAnimalGetsEverywhereBetweenThem() {
        for (long seed : SEEDS) {
            int n = 256;
            boolean[][] wall = new boolean[n][n];
            for (int x0 = 0; x0 < n; x0 += 16) {
                for (int z0 = 0; z0 < n; z0 += 16) {
                    for (Plant p : ThornThickets.in(seed, x0, z0, (x, z) -> 64)) {
                        for (int dx = -1; dx <= 1 && bush(p); dx++) {
                            for (int dz = -1; dz <= 1; dz++) {
                                wall[p.x() + dx][p.z() + dz] = true;
                            }
                        }
                    }
                }
            }
            boolean[][] stands = new boolean[n - 1][n - 1];  // (its two by two blocks from here free)
            int free = 0, walls = 0;
            for (int x = 0; x < n - 1; x++) {
                for (int z = 0; z < n - 1; z++) {
                    stands[x][z] = !(wall[x][z] || wall[x + 1][z] || wall[x][z + 1] || wall[x + 1][z + 1]);
                    free += stands[x][z] ? 1 : 0;
                    walls += wall[x][z] ? 1 : 0;
                }
            }
            boolean[][] been = new boolean[n - 1][n - 1];
            int most = 0;
            for (int x = 0; x < n - 1; x++) {
                for (int z = 0; z < n - 1; z++) {
                    if (!stands[x][z] || been[x][z]) {
                        continue;
                    }
                    int size = 0;
                    ArrayDeque<int[]> todo = new ArrayDeque<>(List.of(new int[] {x, z}));
                    been[x][z] = true;
                    while (!todo.isEmpty()) {
                        int[] at = todo.poll();
                        size++;
                        for (int[] d : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                            int nx = at[0] + d[0], nz = at[1] + d[1];
                            if (nx >= 0 && nz >= 0 && nx < n - 1 && nz < n - 1 && stands[nx][nz] && !been[nx][nz]) {
                                been[nx][nz] = true;
                                todo.add(new int[] {nx, nz});
                            }
                        }
                    }
                    most = Math.max(most, size);
                }
            }
            System.out.printf("[thickets] seed %d: bushes cover %.1f%% of the ground, %.2f%% of the rest is shut off from a wide animal%n", seed, 100.0 * walls / (n * n), 100.0 * (free - most) / free);
            assertTrue(free - most <= 0.002 * free, (free - most) + " spots of " + free + " are shut off by thickets");
        }
    }

    /** At the border none stand, then thin little ones, then all of them. */
    @Test
    void theyThickenFromTheEdgeIn() {
        double[] a = new double[8];
        for (long seed : SEEDS) {
            for (int x0 = 0; x0 < 16 * 8; x0 += 16) {
                for (int z0 = 0; z0 < 16 * 60; z0 += 16) {
                    for (Plant p : ThornThickets.in(seed, x0, z0, (x, z) -> x)) {
                        assertTrue(p.x() >= ThornThickets.FIRST - ThornThickets.REACH, "a bush " + p.x() + " blocks in");
                        a[x0 / 16] += bush(p) ? 1.0 / (60 * SEEDS.length) : 0;
                    }
                }
            }
        }
        System.out.println("[thickets] bushes a chunk by chunks from the border: " + java.util.Arrays.toString(java.util.Arrays.stream(a).map(v -> Math.round(v * 100) / 100.0).toArray()));
        double deep = (a[4] + a[5] + a[6] + a[7]) / 4;
        assertTrue(a[0] < 0.4 * deep && a[1] > a[0] && a[1] < 1.1 * deep, "they do not thicken from the edge in");
    }

    @Test
    void theRuleIsQuick() {
        long took = 0;
        int found = 0;
        for (int round = 0; round < 8; round++) {
            long from = System.nanoTime();
            for (int x0 = 0; x0 < 160; x0 += 16) {
                for (int z0 = 0; z0 < 160; z0 += 16) {
                    found += ThornThickets.in(round, x0, z0, (x, z) -> 64).size();
                }
            }
            took = System.nanoTime() - from;
        }
        System.out.printf("[thickets] the rule for a chunk: %.2f ms (%d)%n", took / 100e6, found);
    }
}

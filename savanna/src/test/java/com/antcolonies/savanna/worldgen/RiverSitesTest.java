package com.antcolonies.savanna.worldgen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

/**
 * The river sites' pick ({@link RiverSites}, BUGS 649): looking at the better-ranked chunks best first gives exactly the
 * sites the old look in rows gave, while testing far fewer chunks (in rows, each look walked chains of ever better ranks
 * across thousands of chunks, and a new world's first chunk took 80 to 125 s). Made-up land: a chunk is a candidate by a
 * hash of its place, at several densities and the real kinds' spacings.
 */
class RiverSitesTest {
    private static final long SEED = 3334051728358600492L;

    @Test
    void bestFirstGivesTheSameSitesAsRowsAndTestsFewerChunks() {
        int[] aparts = {55, 110, 155, 160};
        double[] densities = {0.3, 0.6, 0.9};
        int side = 48; // the window asked about, in chunks
        for (int apart : aparts) {
            for (double density : densities) {
                long salt = apart * 31L + (long) (density * 100);
                AtomicInteger newTests = new AtomicInteger();
                RiverSites sites = new RiverSites(apart, salt, (b, s, seed, cx, cz) -> {
                    newTests.incrementAndGet();
                    return candidate(seed, salt, cx, cz, density);
                });
                InRows rows = new InRows(sites, apart, salt, density);
                Set<Long> found = new HashSet<>(), foundInRows = new HashSet<>();
                for (int cx = 0; cx < side; cx++) {
                    for (int cz = 0; cz < side; cz++) {
                        if (sites.site(null, null, SEED, cx, cz)) {
                            found.add(key(cx, cz));
                        }
                        if (rows.site(cx, cz)) {
                            foundInRows.add(key(cx, cz));
                        }
                    }
                }
                String what = "apart " + apart + ", " + (int) (density * 100) + "% candidates";
                assertEquals(foundInRows, found, what + ": the same sites");
                assertTrue(!found.isEmpty(), what + ": some sites");
                // one chunk asked from nothing known, as a new world's first chunk is: how far the look spreads
                AtomicInteger coldTests = new AtomicInteger();
                RiverSites cold = new RiverSites(apart, salt, (b, s, seed, cx, cz) -> {
                    coldTests.incrementAndGet();
                    return candidate(seed, salt, cx, cz, density);
                });
                InRows coldRows = new InRows(cold, apart, salt, density);
                int coldSites = 0;
                for (int i = 0; i < 20; i++) { // 20 single asks, far apart, each from nothing known
                    int cx = i * 1000, cz = -i * 700;
                    boolean a = cold.site(null, null, SEED, cx, cz), b = coldRows.site(cx, cz);
                    assertEquals(b, a, what + ": the same answer for a single ask");
                    coldSites += a ? 1 : 0;
                }
                System.out.printf("[river sites] %s: %d sites; window: chunks tested %d best first, %d in rows; 20 single asks"
                        + " (%d sites): %d best first, %d in rows%n", what, found.size(), newTests.get(), rows.tests, coldSites,
                        coldTests.get(), coldRows.tests);
                assertTrue(newTests.get() <= rows.tests, what + ": no more chunks tested than in rows");
                assertTrue(coldTests.get() * 2 < coldRows.tests, what + ": a single ask tests under half the chunks it did in rows");
            }
        }
    }

    private static boolean candidate(long seed, long salt, int cx, int cz, double density) {
        long h = seed * 0x9E3779B97F4A7C15L ^ salt ^ cx * 0xC2B2AE3D27D4EB4FL ^ cz * 0x165667B19E3779F9L;
        h ^= h >>> 29;
        h *= 0xBF58476D1CE4E5B9L;
        h ^= h >>> 32;
        return (h & 0xFFFF) < density * 0x10000;
    }

    private static long key(int cx, int cz) {
        return (long) cx << 32 ^ (cz & 0xFFFFFFFFL);
    }

    /** The old look, in rows (as it was till 2026-12-10), with the same ranks and candidates, counting its tests. */
    private static final class InRows {
        final RiverSites ranks;
        final int apart;
        final long salt;
        final double density;
        final Map<Long, Boolean> candidates = new HashMap<>(), sites = new HashMap<>();
        int tests;

        InRows(RiverSites ranks, int apart, long salt, double density) {
            this.ranks = ranks;
            this.apart = apart;
            this.salt = salt;
            this.density = density;
        }

        boolean candidate(int cx, int cz) {
            return candidates.computeIfAbsent(key(cx, cz), k -> {
                tests++;
                return RiverSitesTest.candidate(SEED, salt, cx, cz, density);
            });
        }

        boolean site(int cx, int cz) {
            if (!candidate(cx, cz)) {
                return false;
            }
            Boolean known = sites.get(key(cx, cz));
            if (known != null) {
                return known;
            }
            long own = ranks.rank(SEED, cx, cz);
            int r = (apart + 15) / 16;
            boolean is = true;
            for (int dx = -r; dx <= r && is; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (dx == 0 && dz == 0 || dx * dx + dz * dz > (apart / 16.0) * (apart / 16.0)) {
                        continue;
                    }
                    if (ranks.rank(SEED, cx + dx, cz + dz) > own && site(cx + dx, cz + dz)) {
                        is = false;
                        break;
                    }
                }
            }
            sites.put(key(cx, cz), is);
            return is;
        }
    }
}

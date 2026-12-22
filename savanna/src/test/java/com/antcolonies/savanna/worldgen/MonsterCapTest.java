package com.antcolonies.savanna.worldgen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * A player's monster limit near a savanna (BUGS 615, {@link MonsterCap#limit}): Minecraft's 70 for every 289 chunks, counted
 * over the land in reach where monsters may spawn, so a strip beside a savanna holds as many monsters as any land of its size
 * (it held all 70 of the player's); away from savannas Minecraft's own 70 untouched.
 */
class MonsterCapTest {
    private static final int CAP = 70;
    /** The middle of chunk 0, 0. */
    private static final double X = 8, Z = 8;

    /** The chunks whose middle is in a player's reach at {@link #X}, {@link #Z}, open to monsters where {@code open} says. */
    private static int inReach(java.util.function.IntPredicate openX) {
        int n = 0;
        for (int cx = -9; cx <= 9; cx++) {
            for (int cz = -9; cz <= 9; cz++) {
                double mx = cx * 16 + 8 - X, mz = cz * 16 + 8 - Z;
                if (mx * mx + mz * mz < MonsterCap.REACH * MonsterCap.REACH && openX.test(cx)) {
                    n++;
                }
            }
        }
        return n;
    }

    @Test
    void awayFromSavannasMinecraftsLimitStands() {
        assertEquals(CAP, MonsterCap.limit(X, Z, CAP, (cx, cz) -> 1.0));
        // chunks not loaded hold no spawning and change nothing
        assertEquals(CAP, MonsterCap.limit(X, Z, CAP, (cx, cz) -> cx < 0 ? -1 : 1.0));
    }

    @Test
    void deepInASavannaWithNoCavesThereAreNone() {
        assertEquals(0, MonsterCap.limit(X, Z, CAP, (cx, cz) -> 0.0));
    }

    @Test
    void aStripBesideASavannaGetsTheCrowdOfAnyLandItsSize() {
        // the user's report: a few chunks of beach at the edge of reach, the rest savanna
        for (int from : new int[] {7, 6, 4, 0, -4}) {
            int open = inReach(cx -> cx >= from);
            int all = inReach(cx -> true);
            int limit = MonsterCap.limit(X, Z, CAP, (cx, cz) -> cx >= from ? 1.0 : 0.0);
            assertEquals((int) Math.ceil(CAP * open / (double) MonsterCap.CHUNKS_PER_CAP), limit, "strip from chunk " + from);
            // as many to a chunk as Minecraft gives a lone player on land with no savanna (70 for every 289 chunks)
            double perChunk = limit / (double) open, usual = CAP * all / (double) MonsterCap.CHUNKS_PER_CAP / all;
            assertTrue(perChunk <= usual + 1.0 / open, "strip from chunk " + from + ": " + perChunk + " a chunk, usually " + usual);
        }
        // four beach chunks: where all 70 crowded, about one
        assertTrue(MonsterCap.limit(X, Z, CAP, (cx, cz) -> cx >= 7 && Math.abs(cz) <= 1 ? 1.0 : 0.0) <= 2);
    }

    @Test
    void theCavesUnderASavannaKeepTheirShare() {
        int all = inReach(cx -> true);
        int limit = MonsterCap.limit(X, Z, CAP, (cx, cz) -> 0.25);
        assertEquals((int) Math.ceil(CAP * 0.25 * all / MonsterCap.CHUNKS_PER_CAP), limit);
        assertTrue(limit > 0);
    }
}

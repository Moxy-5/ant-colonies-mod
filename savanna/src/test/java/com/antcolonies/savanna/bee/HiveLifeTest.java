package com.antcolonies.savanna.bee;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.antcolonies.savanna.block.hive.HiveStage;
import com.antcolonies.savanna.block.hive.HiveWall;

import net.minecraft.core.BlockPos;

/**
 * The hive's sums against the plan's balance (the bees' plan, stage 2; {@link HiveLife}): a woodland hive (52 flower
 * points, the woodland's count within 48 blocks) grows from a new swarm to mature in about 10 days and fills its store;
 * an open-savanna hive (12 points) stops part grown; with no flowers a hive eats its store, thins and dies out; the
 * sums come out the same lived an hour a step or a few seconds a step (time away is caught up with them).
 */
class HiveLifeTest {
    static final int WOODLAND = 52, SAVANNA = 12;
    /** A step of the hive book in sight: two seconds of a 20-minute day. */
    static final double SIGHT = 40 / 24000.0;

    private static Hive at(int comb) {
        Hive h = new Hive(BlockPos.ZERO);
        HiveLife.startAt(h, comb);
        return h;
    }

    /** The day it reached a comb, or -1. */
    private static double dayReached(Hive h, int flowers, int comb, double most, int cap) {
        for (double day = 0; day < most; day += 0.25) {
            if (h.comb >= comb) {
                return day;
            }
            HiveLife.live(h, 0.25, flowers, cap);
        }
        return -1;
    }

    @Test
    void aWoodlandSwarmIsMatureInAboutTenDaysAndFillsItsStore() {
        Hive h = at(0);
        double mature = dayReached(h, WOODLAND, HiveLife.MATURE, 30, HiveLife.MATURE);
        assertTrue(mature >= 8 && mature <= 14, "mature on day " + mature);
        HiveLife.live(h, 12, WOODLAND, HiveLife.MATURE);
        assertEquals(HiveLife.room(h), h.bees, 1, "its comb full of bees");
        assertEquals(HiveLife.store(h), h.honey, 0.01, "its store full");
        h.flowers = WOODLAND;
        assertEquals("full", HiveLife.doing(h));
    }

    @Test
    void eachStageTakesOneToTwoAndAHalfDaysInTheWoodland() {
        Hive h = at(0);
        for (int comb = 1; comb <= HiveLife.MATURE; comb++) {
            double days = dayReached(h, WOODLAND, comb, 30, HiveLife.MATURE);   // from the last stage reached
            assertTrue(days >= 1 && days <= 2.5, "stage " + comb + " took " + days + " days");
        }
    }

    @Test
    void anOpenSavannaHiveStopsPartGrown() {
        Hive h = at(0);
        HiveLife.live(h, 60, SAVANNA, HiveLife.MATURE);
        assertTrue(!HiveLife.diedOut(h), "it lives");
        assertTrue(h.comb >= 2 && h.comb <= 4, "comb " + h.comb);
        assertEquals(HiveWall.FULL, HiveLife.wallFor(h, HiveWall.FULL), "its comb well filled");
    }

    @Test
    void withNoFlowersAHiveEatsItsStoreThinsAndDiesOut() {
        Hive h = at(HiveLife.MATURE);
        double day = 0, store = -1, thinned = -1;
        HiveWall wall = HiveWall.FULL;
        while (!HiveLife.diedOut(h) && day < 60) {
            HiveLife.live(h, 0.25, 0, HiveLife.MATURE);
            day += 0.25;
            if (store < 0 && h.honey <= 0) {
                store = day;
            }
            wall = HiveLife.wallFor(h, wall);
            if (thinned < 0 && wall == HiveWall.THINNED) {
                thinned = day;
            }
        }
        assertTrue(store >= 5 && store <= 10, "its store lasted " + store + " days");
        assertTrue(thinned > store, "it thinned on day " + thinned + ", after its store ran out");
        assertTrue(day >= 12 && day <= 25, "a mature hive died out on day " + day);
        assertEquals(HiveLife.MATURE, h.comb, "its comb stays (left empty)");

        Hive swarm = at(0);
        day = 0;
        while (!HiveLife.diedOut(swarm) && day < 60) {
            HiveLife.live(swarm, 0.25, 0, HiveLife.MATURE);
            day += 0.25;
        }
        assertTrue(day >= 5 && day <= 15, "a swarm with no flowers died out on day " + day);
    }

    @Test
    void aCombWithNoRoomUnderItStopsAtStageTwo() {
        Hive h = at(0);
        HiveLife.live(h, 40, WOODLAND, 2);
        assertEquals(2, h.comb);
        assertTrue(h.bees <= HiveLife.room(h) + 1e-6 && !HiveLife.diedOut(h));
    }

    @Test
    void timeAwayCaughtUpInOneGoComesOutAsLivedInSight() {
        for (int flowers : new int[] {WOODLAND, SAVANNA, 0}) {
            Hive away = at(1), seen = at(1);
            HiveLife.live(away, 9, flowers, HiveLife.MATURE);
            for (int i = 0; i < Math.round(9 / SIGHT); i++) {
                HiveLife.live(seen, SIGHT, flowers, HiveLife.MATURE);
            }
            assertEquals(seen.comb, away.comb, flowers + " points: comb");
            assertEquals(seen.bees, away.bees, Math.max(50, seen.bees * 0.03), flowers + " points: bees");
            assertEquals(seen.honey, away.honey, Math.max(0.1, seen.honey * 0.05), flowers + " points: honey");
        }
    }

    @Test
    void theNumbersStayInBounds() {
        for (int flowers : new int[] {0, 5, SAVANNA, 30, WOODLAND, 500}) {
            Hive h = at(0);
            for (int day = 0; day < 40 && !HiveLife.diedOut(h); day++) {
                HiveLife.live(h, 1, flowers, HiveLife.MATURE);
                assertTrue(h.honey >= 0 && h.honey <= HiveLife.store(h) + 1e-9, flowers + ": honey " + h.honey);
                assertTrue(h.bees <= HiveLife.room(h) + 1e-6, flowers + ": bees " + h.bees);
                assertTrue(h.building >= 0 && h.building < 1, flowers + ": building " + h.building);
            }
        }
    }

    @Test
    void theBlocksStageFollowsTheComb() {
        for (int comb = 0; comb <= HiveLife.MATURE; comb++) {
            assertEquals(comb, HiveLife.combOf(HiveLife.stageFor(comb, false)), "hanging comb " + comb);
            assertTrue(HiveStage.CAVITY.contains(HiveLife.stageFor(comb, true)), "a hollow's stage for comb " + comb);
        }
        assertEquals(HiveStage.STAGE_3, HiveLife.stageFor(4, true));
        assertEquals(HiveLife.MATURE, HiveLife.combOf(HiveStage.STAGE_7));
    }
}

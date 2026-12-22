package com.antcolonies.savanna.bee;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.antcolonies.savanna.block.hive.HiveStage;
import com.antcolonies.savanna.block.hive.HiveWall;

import com.antcolonies.season.Seasons.Season;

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
        h.time = 0;
        h.settledAt = 0;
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
        HiveLife.live(h, 12, WOODLAND, HiveLife.MATURE);     // (it may raise queen cups on the way: stage 6)
        assertEquals(HiveLife.room(h), h.bees, 1, "its comb full of bees");
        assertTrue(h.honey >= HiveLife.SWARM_STORE * HiveLife.store(h) - 0.01, "its store filled: " + h.honey);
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
    void withNoFlowersAHiveEatsItsStoreAndLeaves() {
        // stage 2 had it thin and die out; since stage 6 it leaves whole (absconds) when its store is nearly gone
        Hive h = at(HiveLife.MATURE);
        double day = 0;
        while (HiveLife.due(h, 0, Season.RAINS) == HiveLife.Due.NONE && !HiveLife.diedOut(h) && day < 60) {
            HiveLife.live(h, 0.25, 0, HiveLife.MATURE);
            day += 0.25;
        }
        assertEquals(HiveLife.Due.LEAVE, HiveLife.due(h, 0, Season.RAINS), "it leaves (day " + day + ")");
        assertTrue(day >= 4 && day <= 9, "a mature hive with no flowers left on day " + day);
        assertTrue(h.honey < HiveLife.STARVING * HiveLife.store(h), "its store nearly gone: " + h.honey);
        assertTrue(h.bees > HiveLife.room(h) * 0.8, "with nearly all its bees: " + h.bees);

        Hive swarm = at(0);           // a new swarm somewhere bare: it gets its 3 days, then leaves again
        day = 0;
        while (HiveLife.due(swarm, 0, Season.RAINS) == HiveLife.Due.NONE && !HiveLife.diedOut(swarm) && day < 60) {
            HiveLife.live(swarm, 0.25, 0, HiveLife.MATURE);
            day += 0.25;
        }
        assertEquals(HiveLife.Due.LEAVE, HiveLife.due(swarm, 0, Season.RAINS));
        assertTrue(day >= HiveLife.SETTLE_DAYS && day <= HiveLife.SETTLE_DAYS + 0.5, "a bare new swarm left on day " + day);
    }

    // ---------------------------------------------------------------- swarming and leaving (stage 6)

    /** Lives a quarter day at a time till something is due (or {@code most} days). Returns the day. */
    private static double untilDue(Hive h, int flowers, double most, Season season) {
        double day = 0;
        while (HiveLife.due(h, flowers, season) == HiveLife.Due.NONE && day < most) {
            HiveLife.live(h, 0.25, flowers, HiveLife.MATURE, season);
            day += 0.25;
        }
        return day;
    }

    @Test
    void aWoodlandHiveRaisesQueenCupsAndSwarmsTwoDaysLater() {
        Hive h = at(0);
        double day = 0, cups = -1;
        while (HiveLife.due(h, WOODLAND, Season.RAINS) == HiveLife.Due.NONE && day < 60) {
            HiveLife.live(h, 0.25, WOODLAND, HiveLife.MATURE);
            day += 0.25;
            if (cups < 0 && h.cupsSince != Long.MIN_VALUE) {
                cups = day;
            }
        }
        assertEquals(HiveLife.Due.SWARM, HiveLife.due(h, WOODLAND, Season.RAINS));
        assertTrue(cups >= 11 && cups <= 22, "queen cups on day " + cups + " (mature about day 10, then its store 80% full)");
        assertEquals(HiveLife.CUPS_DAYS, day - cups, 0.3, "the swarm due two days after the cups");
        double bees = h.bees, honey = h.honey;
        HiveLife.swarmed(h);
        assertEquals(bees * (1 - HiveLife.SWARM_SHARE), h.bees, 1);
        assertEquals(honey * (1 - HiveLife.SWARM_HONEY), h.honey, 1e-6);
        assertEquals(HiveWall.THINNED, HiveLife.wallFor(h, HiveWall.FULL), "the hive left behind thins");
        assertEquals(Long.MIN_VALUE, h.cupsSince);
        assertEquals(HiveLife.MATURE, h.comb, "its comb stays");
        assertEquals(1, h.swarms);
        double next = untilDue(h, WOODLAND, 60, Season.RAINS);
        assertTrue(next >= HiveLife.SWARM_GAP + HiveLife.CUPS_DAYS && next <= HiveLife.SWARM_GAP + HiveLife.CUPS_DAYS + 4,
                "it swarms again " + next + " days later");
    }

    @Test
    void anOpenSavannaHiveAndTheDrySeasonNeverSwarm() {
        Hive savanna = at(0);
        assertEquals(80, untilDue(savanna, SAVANNA, 80, Season.RAINS), 1e-9, "the open savanna's hive never swarms");
        Hive dry = at(0);
        assertEquals(80, untilDue(dry, WOODLAND, 80, Season.DRY), 1e-9, "no queen cups in the dry season");
        assertEquals(Long.MIN_VALUE, dry.cupsSince);
        assertTrue(!HiveLife.leavesInDry(Season.DRY, dry, 0), "the dry season's leaving is only a socket today");
    }

    @Test
    void theCupsAreTornDownWhenTheFlowersFail() {
        Hive h = at(HiveLife.MATURE);
        h.honey = HiveLife.store(h);
        h.bees = HiveLife.room(h);
        h.settledAt = -100 * 24000L;
        HiveLife.live(h, 0.25, WOODLAND, HiveLife.MATURE);
        assertTrue(h.cupsSince != Long.MIN_VALUE, "cups on a full fed mature hive");
        HiveLife.live(h, 0.25, 0, HiveLife.MATURE);
        assertEquals(Long.MIN_VALUE, h.cupsSince, "no flowers: the cups torn down");
    }

    @Test
    void robbedTooOftenItLeavesButATakeADayGoesOnForEver() {
        Hive h = at(HiveLife.MATURE);
        h.settledAt = 1000 * 24000L;         // (no swarming in this test)
        for (int day = 0; day < 30; day++) {
            h.robbed++;                      // a take a day (stage 5)
            HiveLife.live(h, 1, WOODLAND, HiveLife.MATURE);
            assertTrue(h.robbed < HiveLife.ROBBED, "a take a day never drives it out: " + h.robbed);
        }
        Hive robbed = at(HiveLife.MATURE);
        robbed.robbed = 6;                   // six at once
        assertEquals(HiveLife.Due.LEAVE, HiveLife.due(robbed, WOODLAND, Season.RAINS));
        robbed.robbed = 5;
        assertEquals(HiveLife.Due.NONE, HiveLife.due(robbed, WOODLAND, Season.RAINS));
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

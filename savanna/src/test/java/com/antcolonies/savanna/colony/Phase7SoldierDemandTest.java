package com.antcolonies.savanna.colony;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.antcolonies.savanna.colony.Phase7SoldierDemand.BodyUsage;
import com.antcolonies.savanna.colony.Phase7SoldierDemand.Ranks;

class Phase7SoldierDemandTest {
    private static final Ranks NONE = new Ranks(0, 0);
    private static final BodyUsage EMPTY_BODIES = new BodyUsage(0, NONE, 0, NONE);

    private static Phase7SoldierDemand demand(int workers, Ranks living, Ranks committed) {
        return Phase7SoldierDemand.evaluate(workers, living, committed, true, true, 3, EMPTY_BODIES);
    }

    @Test
    void demographyRoundsTotalOnceAndPreservesTheFoundingFive() {
        assertEquals(NONE, demand(0, NONE, NONE).target());
        assertEquals(NONE, demand(4, NONE, NONE).target());
        assertEquals(new Ranks(1, 0), demand(5, NONE, NONE).target());
        assertEquals(new Ranks(2, 1), demand(12, NONE, NONE).target());
        assertEquals(new Ranks(4, 1), demand(20, NONE, NONE).target());
        assertEquals(new Ranks(8, 2), demand(40, NONE, NONE).target());
        assertEquals(new Ranks(19, 6), demand(100, NONE, NONE).target());
        var mature = demand(200, NONE, NONE);
        assertEquals(new Ranks(38, 12), mature.target());
        assertEquals(200 + mature.target().total(), 5 * mature.target().total());
    }

    @Test
    void commitmentsCountLikeAdultsForDeficitButAreNotAdultBodies() {
        var demand = demand(200, new Ranks(35, 11), new Ranks(2, 1));
        assertEquals(50, demand.target().total());
        assertEquals(1, demand.remainingTotal());
        assertEquals(new Ranks(1, 0), demand.deficit());
        assertEquals(new Ranks(1, 0), demand.eligible());
        assertEquals(new Ranks(35, 11), demand.living());
        assertEquals(new Ranks(2, 1), demand.committed());
        assertEquals(0, demand.bodies().visibleTotal());
        assertEquals(demand.deficit(), demand(200, new Ranks(37, 12), NONE).deficit());
        assertEquals(NONE, demand(200, new Ranks(38, 12), NONE).deficit());
        assertEquals(NONE, demand(200, new Ranks(38, 11), new Ranks(0, 1)).deficit());
        assertEquals(new Ranks(0, 1), demand(200, new Ranks(38, 11), NONE).deficit());
    }

    @Test
    void unevenRanksCannotCommitMoreThanRemainingTotalAndAdultsAreNotRemoved() {
        assertEquals(new Ranks(0, 3), demand(200, new Ranks(40, 7), NONE).deficit());
        assertEquals(new Ranks(5, 0), demand(200, new Ranks(31, 14), NONE).deficit());
        assertEquals(new Ranks(0, 2), demand(200, new Ranks(40, 7), new Ranks(1, 0)).deficit());
        assertEquals(NONE, demand(200, new Ranks(40, 10), NONE).deficit());
        var oversupply = demand(200, new Ranks(51, 0), NONE);
        assertEquals(NONE, oversupply.deficit());
        assertEquals(new Ranks(51, 0), oversupply.living());
    }

    @Test
    void growthAndProvisioningGateEligibilityNotDemographicDeficit() {
        Ranks noneHardened = new Ranks(2, 0);
        assertEquals(new Ranks(0, 1), demand(12, NONE, noneHardened).deficit());
        assertEquals(NONE, demand(12, NONE, noneHardened).eligible());
        Ranks twoHardened = new Ranks(2, 0);
        assertEquals(new Ranks(0, 1), demand(12, twoHardened, NONE).eligible());
        for (int tips : new int[] {0, 1, 2}) {
            var result = Phase7SoldierDemand.evaluate(12, twoHardened, NONE, true, true, tips, EMPTY_BODIES);
            assertEquals(new Ranks(0, 1), result.deficit());
            assertEquals(NONE, result.eligible());
        }
        var noHarvestMeal = Phase7SoldierDemand.evaluate(12, NONE, NONE, true, false, 20, EMPTY_BODIES);
        var oneWorkerForm = Phase7SoldierDemand.evaluate(12, NONE, NONE, false, true, 20, EMPTY_BODIES);
        assertEquals(NONE, noHarvestMeal.eligible());
        assertEquals(NONE, oneWorkerForm.eligible());
        assertEquals(new Ranks(1, 0), Phase7SoldierDemand.evaluate(5, NONE, NONE, true, true, 1, EMPTY_BODIES).eligible());
    }

    @Test
    void boundedDeficitNeverOvershootsTotalOrEitherRank() {
        for (int workers = 0; workers <= 200; workers++) {
            for (int minor = 0; minor <= 54; minor += 3) {
                for (int major = 0; major <= 18; major += 3) {
                    Ranks living = new Ranks(minor, major);
                    Ranks committed = new Ranks(workers % 4, workers % 3);
                    var snapshot = demand(workers, living, committed);
                    long outstanding = Math.max(0, snapshot.target().total() - living.total() - committed.total());
                    assertEquals(outstanding, snapshot.remainingTotal());
                    assertTrue(snapshot.deficit().total() <= outstanding);
                    assertTrue(snapshot.deficit().minor() <= Math.max(0, snapshot.target().minor() - minor - committed.minor()));
                    assertTrue(snapshot.deficit().major() <= Math.max(0, snapshot.target().major() - major - committed.major()));
                    assertTrue(snapshot.eligible().total() <= snapshot.deficit().total());
                }
            }
        }
    }

    @Test
    void bodiesUseSlotsButDoNotChangeTheDemographicTargetOrDeficit() {
        var bodies = new BodyUsage(36, new Ranks(9, 3), 2, NONE);
        var demand = Phase7SoldierDemand.evaluate(200, new Ranks(35, 11), new Ranks(2, 1), true, true, 3, bodies);
        assertEquals(48, demand.bodies().visibleTotal());
        assertEquals(50, demand.bodies().totalSlots());
        assertEquals(50, demand.target().total());
        assertEquals(new Ranks(1, 0), demand.deficit());
    }
}

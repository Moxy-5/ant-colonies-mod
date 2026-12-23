package com.antcolonies.cubes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class AreaClockTest {
    @Test
    void movesOnAChangeAndOnlyThere() {
        AreaClock clock = new AreaClock();
        long one = clock.version(1, 4, 24, true), above = clock.version(1, 5, 24, true), beside = clock.version(2, 4, 24, true);
        assertEquals(one, clock.version(1, 4, 24, true));
        clock.mark(1, 4);
        assertTrue(clock.version(1, 4, 24, true) > Math.max(one, Math.max(above, beside)));
        assertEquals(above, clock.version(1, 5, 24, true));
        assertEquals(beside, clock.version(2, 4, 24, true));
    }

    @Test
    void anAnswerMadeWhileLandWasMissingIsNeverStillTrue() {
        AreaClock clock = new AreaClock();
        long missing = clock.version(1, 4, 24, false);
        assertTrue(clock.version(1, 4, 24, false) > missing);
        long there = clock.version(1, 4, 24, true);     // (it has loaded, and nobody marked anything)
        assertTrue(there > missing);
        clock.forget(1);
        assertTrue(clock.version(1, 4, 24, true) > there);
        assertEquals(1, clock.remembered());
    }

    @Test
    void marksWhereNobodyAskedCostNothing() {
        AreaClock clock = new AreaClock();
        clock.mark(7, 3);
        clock.version(1, 4, 24, true);
        clock.mark(1, 99);
        assertEquals(1, clock.remembered());
    }
}

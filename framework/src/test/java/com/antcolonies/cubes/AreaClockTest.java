package com.antcolonies.cubes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class AreaClockTest {
    @Test
    void movesOnAChangeAndOnlyThere() {
        AreaClock clock = new AreaClock();
        clock.mark(1);
        long one = clock.version(1), two = clock.version(2);
        clock.mark(1);
        assertTrue(clock.version(1) > one);
        assertEquals(two, clock.version(2));
    }

    @Test
    void forgottenLandNeverLooksUnchangedAfterAChange() {
        AreaClock clock = new AreaClock();
        clock.mark(1);
        long before = clock.version(1);
        clock.mark(1);
        clock.forget(1);
        assertNotEquals(before, clock.version(1));
        assertEquals(0, clock.remembered());
        long after = clock.version(1);
        clock.forget(3); // (never marked: nothing to forget)
        assertEquals(after, clock.version(1));
        clock.mark(1);
        assertTrue(clock.version(1) > after);
    }
}

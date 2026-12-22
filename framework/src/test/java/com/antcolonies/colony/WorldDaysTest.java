package com.antcolonies.colony;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** The world's days counted on when the clock is set back ({@link WorldDays}, review R20-3). */
class WorldDaysTest {
    private static final long DAY = 24000L;

    @Test
    void setBackItIsTheSameHourOfTheNextDay() {
        long last = 30 * DAY + 13000;                       // an evening of day 30, "/time set day"
        assertEquals(31 * DAY, WorldDays.aheadAt(1000, 0, last));
        assertEquals(32 * DAY, WorldDays.aheadAt(1000, 31 * DAY, 31 * DAY + 13000), "each evening again: a day more");
        assertEquals(30 * DAY, WorldDays.aheadAt(14000, 0, 30 * DAY + 13000), "a later hour: the same day");
    }

    @Test
    void goingOnOrPutBackALittleAddsNoDay() {
        assertEquals(0, WorldDays.aheadAt(500, 0, Long.MIN_VALUE), "a new world");
        assertEquals(DAY, WorldDays.aheadAt(5 * DAY, DAY, 3 * DAY), "a jump forward");
        assertEquals(DAY, WorldDays.aheadAt(6000, DAY, DAY + 6001), "a command that holds the sun at noon");
    }
}

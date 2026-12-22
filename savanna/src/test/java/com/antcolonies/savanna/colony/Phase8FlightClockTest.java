package com.antcolonies.savanna.colony;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.antcolonies.savanna.colony.Phase8FlightClock.LaunchGates;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

class Phase8FlightClockTest {
    private static final LaunchGates READY = new LaunchGates(true, true, true, false);
    private static final long FIRST_DUSK = 36000;

    /** Isolated samples, real decision path: no edits to a server's time/weather. */
    private static final class Weather {
        Phase8FlightClock clock = new Phase8FlightClock();
        long next;

        void until(long endInclusive, boolean raining) {
            while (next <= endInclusive) {
                clock.observe(next, next, raining);
                next++;
            }
        }

        void qualifies(int dryTicks, int rainTicks) {
            until(dryTicks - 1, false);
            until(dryTicks + rainTicks - 1, true);
        }

        void reload() {
            CompoundTag saved = clock.save();
            clock = Phase8FlightClock.read(saved.copy(), next - 1).orElseThrow();
            assertEquals(saved, clock.save());
        }
    }

    @Test
    void dryDayAndRainBoundaries() {
        for (int rainTicks : new int[] {1199, 1200, 1201}) {
            Weather w = new Weather();
            w.qualifies(24000, rainTicks);
            assertEquals(rainTicks >= 1200, w.clock.soakingRain(w.next - 1));
            w.reload();
            w.until(FIRST_DUSK, false);
            assertEquals(rainTicks >= 1200, w.clock.permitsDeparture(FIRST_DUSK, READY));
            assertEquals(rainTicks >= 1200 ? 24000L + rainTicks : -1L, w.clock.spell());
        }
        Weather shortDry = new Weather();
        shortDry.qualifies(23999, 1201);
        shortDry.until(FIRST_DUSK, false);
        assertFalse(shortDry.clock.permitsDeparture(FIRST_DUSK, READY));
    }

    @Test
    void continuousRainCannotOpenDuskAndOnlyTwoClearDusksAreAvailable() {
        Weather w = new Weather();
        w.qualifies(24000, 1200);
        w.until(FIRST_DUSK, true);
        assertFalse(w.clock.permitsDeparture(FIRST_DUSK, READY));
        assertEquals(0, w.clock.windowsUsed());
        w.until(FIRST_DUSK + 1, false);
        assertEquals(1, w.clock.windowsUsed());
        assertTrue(w.clock.permitsDeparture(FIRST_DUSK + 1, READY));
        w.until(37799, false);
        assertTrue(w.clock.permitsDeparture(37799, READY));
        w.until(37800, false);
        assertFalse(w.clock.permitsDeparture(37800, READY));
        w.reload();
        w.until(60000, false);
        assertEquals(2, w.clock.windowsUsed());
        assertTrue(w.clock.permitsDeparture(60000, READY));
        w.until(84000, false);
        assertFalse(w.clock.permitsDeparture(84000, READY));
        assertEquals(2, w.clock.windowsUsed());
        assertEquals(-1L, w.clock.firstDeparture(), "a missed window is not a departure");
    }

    @Test
    void preparationSurvivesTheClearLullButNotAnExpiredBurstOrSecondDusk() {
        Weather w = new Weather();
        w.qualifies(24000, 1200);
        assertTrue(w.clock.mayPrepare(w.next - 1), "a wet spell can schedule physical work");
        w.reload();
        assertFalse(w.clock.mayPrepare(w.next - 1), "reload waits for a fresh observation");
        w.until(25200, false);
        assertTrue(w.clock.mayPrepare(25200), "real builders may finish before clear dusk");
        w.until(FIRST_DUSK, false);
        assertTrue(w.clock.recordDeparture(FIRST_DUSK, READY));
        w.until(FIRST_DUSK + 599, false);
        assertTrue(w.clock.mayPrepare(FIRST_DUSK + 599));
        w.until(FIRST_DUSK + 600, false);
        assertFalse(w.clock.mayPrepare(FIRST_DUSK + 600));

        Weather unused = new Weather();
        unused.qualifies(24000, 1200);
        unused.until(60000, false);
        assertTrue(unused.clock.mayPrepare(60000), "second eligible dusk still prepares");
        unused.until(61800, false);
        assertFalse(unused.clock.mayPrepare(61800));
    }

    @Test
    void failedGatesAndReloadCannotSpendOrRenewBurst() {
        Weather w = new Weather();
        w.qualifies(24000, 1200);
        w.until(FIRST_DUSK - 1, false);
        assertFalse(w.clock.recordDeparture(FIRST_DUSK - 1, READY));
        w.until(FIRST_DUSK, false);
        for (LaunchGates closed : new LaunchGates[] {
                new LaunchGates(false, true, true, false),
                new LaunchGates(true, false, true, false),
                new LaunchGates(true, true, false, false),
                new LaunchGates(true, true, true, true)
        }) {
            assertFalse(w.clock.recordDeparture(FIRST_DUSK, closed));
            assertEquals(-1L, w.clock.firstDeparture());
        }
        assertTrue(w.clock.recordDeparture(FIRST_DUSK, READY));
        w.until(FIRST_DUSK + 300, true);
        assertFalse(w.clock.permitsDeparture(FIRST_DUSK + 300, READY));
        w.reload();
        assertFalse(w.clock.recordDeparture(FIRST_DUSK + 300, READY));
        w.until(FIRST_DUSK + 599, false);
        assertTrue(w.clock.recordDeparture(FIRST_DUSK + 599, READY));
        assertEquals(FIRST_DUSK, w.clock.firstDeparture());
        w.until(FIRST_DUSK + 600, false);
        assertFalse(w.clock.recordDeparture(FIRST_DUSK + 600, READY));
        w.until(60000, false);
        assertFalse(w.clock.recordDeparture(60000, READY), "one successful burst per spell");
    }

    @Test
    void aLaterObservedSoakingSpellCanStartASeparateBurst() {
        Weather w = new Weather();
        w.qualifies(24000, 1200);
        w.until(FIRST_DUSK, false);
        assertTrue(w.clock.recordDeparture(FIRST_DUSK, READY));
        long oldSpell = w.clock.spell();
        w.until(50000, false);
        w.until(51200, true);
        w.until(60000, false);
        assertEquals(51201, w.clock.spell());
        assertTrue(w.clock.spell() > oldSpell);
        assertTrue(w.clock.recordDeparture(60000, READY));
    }

    @Test
    void aGapDoesNotProveDryWeatherOrReopenLostDusk() {
        Weather notDry = new Weather();
        notDry.until(20000, false);
        notDry.next = 24000; // ticks occurred elsewhere without trial observation
        notDry.until(25200, true);
        notDry.until(FIRST_DUSK, false);
        assertFalse(notDry.clock.permitsDeparture(FIRST_DUSK, READY));

        Weather w = new Weather();
        w.qualifies(24000, 1200);
        w.until(FIRST_DUSK, false);
        w.reload();
        assertFalse(w.clock.permitsDeparture(FIRST_DUSK, READY), "the saved sample is not fresh");
        w.until(FIRST_DUSK + 1, false);
        assertTrue(w.clock.recordDeparture(FIRST_DUSK + 1, READY));
        w.next += 10;
        w.until(FIRST_DUSK + 12, false);
        assertFalse(w.clock.recordDeparture(FIRST_DUSK + 12, READY));
        assertEquals(FIRST_DUSK + 1, w.clock.firstDeparture(), "interruption must not erase the stamp");
        w.reload();
        w.until(60000, false);
        assertFalse(w.clock.permitsDeparture(60000, READY));
    }

    @Test
    void regressionsAndDuplicateSamplesCannotFakeClearDusk() {
        Weather w = new Weather();
        w.qualifies(24000, 1200);
        w.until(FIRST_DUSK, false);
        w.clock.observe(FIRST_DUSK, FIRST_DUSK, false);
        assertTrue(w.clock.permitsDeparture(FIRST_DUSK, READY));
        w.clock.observe(FIRST_DUSK, FIRST_DUSK, true);
        assertFalse(w.clock.permitsDeparture(FIRST_DUSK, READY));
        w.clock.observe(FIRST_DUSK, FIRST_DUSK, false);
        assertFalse(w.clock.permitsDeparture(FIRST_DUSK, READY));
        w.clock.observe(FIRST_DUSK + 1, 38000, false);
        assertFalse(w.clock.permitsDeparture(FIRST_DUSK + 1, READY));
        w.clock.observe(FIRST_DUSK + 2, FIRST_DUSK, false);
        assertFalse(w.clock.permitsDeparture(FIRST_DUSK + 2, READY));
    }

    @Test
    void jumpingPastCandidateDusksDoesNotCreateAFirstOpportunity() {
        Weather w = new Weather();
        w.qualifies(24000, 1200);
        w.until(25200, false);
        assertEquals(25200, w.clock.spell());
        assertEquals(0, w.clock.windowsUsed());
        w.clock.observe(25201, 108000, false);
        assertFalse(w.clock.permitsDeparture(25201, READY));
        w.clock.observe(25202, 108001, false);
        assertFalse(w.clock.permitsDeparture(25202, READY));
        assertEquals(0, w.clock.windowsUsed());
        assertEquals(25200, w.clock.spell());
        assertTrue(Phase8FlightClock.read(w.clock.save(), 25202).isPresent());
    }

    @Test
    void rejectsImpossibleRainRowsThatCouldEraseAnExistingBurst() {
        Weather w = new Weather();
        w.qualifies(34800, 1200);
        w.until(FIRST_DUSK, false);
        assertEquals(FIRST_DUSK, w.clock.spell());
        assertTrue(w.clock.recordDeparture(FIRST_DUSK, READY));
        CompoundTag good = w.clock.save();

        CompoundTag contradictory = good.copy();
        contradictory.putBoolean("rain", true);
        contradictory.putInt("weatherTicks", 1200);
        contradictory.putBoolean("rainAfterDry", true);
        CompoundTag before = contradictory.copy();
        assertTrue(Phase8FlightClock.read(contradictory, FIRST_DUSK).isEmpty(),
                "a spell cannot qualify as clear and already have 1200 uninterrupted rain ticks on its own start");
        assertEquals(before, contradictory);

        CompoundTag lackedDryDay = contradictory.copy();
        lackedDryDay.putLong("last", FIRST_DUSK + 1200);
        assertTrue(Phase8FlightClock.read(lackedDryDay, FIRST_DUSK + 1200).isEmpty(),
                "a second qualifying rain requires a full dry day after the first spell");
        CompoundTag rainTimeDeparture = lackedDryDay.copy();
        rainTimeDeparture.putBoolean("rainAfterDry", false);
        rainTimeDeparture.putLong("firstDeparture", FIRST_DUSK + 1);
        assertTrue(Phase8FlightClock.read(rainTimeDeparture, FIRST_DUSK + 1200).isEmpty(),
                "a launch cannot have occurred in a recorded unbroken rain interval");
        CompoundTag falseClearPast = good.copy();
        falseClearPast.putInt("weatherTicks", 2);
        assertTrue(Phase8FlightClock.read(falseClearPast, FIRST_DUSK).isEmpty(),
                "the clear interval that qualified the saved spell cannot start before that spell");

        w.reload(); // a first departure coinciding with the first clear tick IS valid
        w.until(FIRST_DUSK + 1, true);
        w.reload(); // renewed rain immediately afterward is valid, but cannot erase the old stamp
        assertEquals(FIRST_DUSK, w.clock.firstDeparture());
        w.until(FIRST_DUSK + 2, false);
        assertEquals(FIRST_DUSK, w.clock.spell());
        assertTrue(w.clock.permitsDeparture(FIRST_DUSK + 2, READY));
    }

    @Test
    void rejectsMalformedUnsupportedAndFutureStateWithoutChangingIt() {
        Weather w = new Weather();
        w.qualifies(24000, 1200);
        w.until(FIRST_DUSK, false);
        assertTrue(w.clock.recordDeparture(FIRST_DUSK, READY));
        CompoundTag saved = w.clock.save();
        assertTrue(Phase8FlightClock.read(saved, FIRST_DUSK - 1).isEmpty());
        for (String field : saved.getAllKeys()) {
            CompoundTag bad = saved.copy();
            bad.putString(field, "wrong type");
            CompoundTag before = bad.copy();
            assertTrue(Phase8FlightClock.read(bad, FIRST_DUSK).isEmpty(), field);
            assertEquals(before, bad);
        }
        CompoundTag future = saved.copy();
        future.putInt("v", 2);
        assertTrue(Phase8FlightClock.read(future, FIRST_DUSK).isEmpty());
        CompoundTag impossible = saved.copy();
        impossible.putLong("firstDeparture", 0);
        assertTrue(Phase8FlightClock.read(impossible, FIRST_DUSK).isEmpty());
        assertTrue(Phase8FlightClock.read(new Phase8FlightClock().save(), 0).isPresent());
    }
}

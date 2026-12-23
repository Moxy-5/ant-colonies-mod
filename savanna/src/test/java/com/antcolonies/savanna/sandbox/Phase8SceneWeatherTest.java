package com.antcolonies.savanna.sandbox;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

import com.antcolonies.savanna.colony.Phase8FlightClock;

class Phase8SceneWeatherTest {
    @Test
    void firstAndNextSpellUseTrueElapsedTimeAcrossSceneDecodeAndMissingSamples() {
        long begin = 211_276;
        var sky = Phase8SceneWeather.begin(begin, 3_010_000);
        assertTrue(sky.at(begin).sky() >= 3_010_000);
        assertFalse(sky.at(begin).raining());
        assertFalse(sky.at(begin + Phase8SceneWeather.RAIN_START - 1).raining());
        assertTrue(sky.at(begin + Phase8SceneWeather.RAIN_START).raining());
        var reopened = new Phase8SceneWeather(sky.beganAt(), sky.skyBase());
        assertTrue(reopened.at(begin + Phase8SceneWeather.CLEAR_AFTER - 1).raining());
        assertFalse(reopened.at(begin + Phase8SceneWeather.CLEAR_AFTER).raining());
        assertEquals(12_000, reopened.at(begin + Phase8SceneWeather.CLEAR_AFTER).sky() % 24_000);
        assertTrue(reopened.at(begin + Phase8SceneWeather.PERIOD + Phase8SceneWeather.RAIN_START).raining());
        assertEquals(12_000, reopened.at(begin + Phase8SceneWeather.PERIOD + Phase8SceneWeather.CLEAR_AFTER).sky() % 24_000);

        var continuous = new Phase8FlightClock();
        var interrupted = new Phase8FlightClock();
        var readiness = new Phase8FlightClock.LaunchGates(true, true, true, false);
        var noPreparedOverride = new Phase8FlightClock.LaunchGates(true, false, true, false);
        for (long n = 0; n <= Phase8SceneWeather.CLEAR_AFTER + Phase8SceneWeather.PERIOD; n++) {
            var sample = (n < 12_000 ? sky : reopened).at(begin + n);
            continuous.observe(begin + n, sample.sky(), sample.raining());
            if (n < Phase8SceneWeather.RAIN_START || n >= Phase8SceneWeather.CLEAR_AFTER) {
                interrupted.observe(begin + n, sample.sky(), sample.raining());
            }
            if (n == Phase8SceneWeather.CLEAR_AFTER) {
                assertTrue(continuous.permitsDeparture(begin + n, readiness));
                assertFalse(continuous.permitsDeparture(begin + n, noPreparedOverride));
                assertFalse(interrupted.permitsDeparture(begin + n, readiness));
                continuous = Phase8FlightClock.read(continuous.save(), begin + n).orElseThrow();
            }
        }
        long secondClear = begin + Phase8SceneWeather.CLEAR_AFTER + Phase8SceneWeather.PERIOD;
        assertTrue(continuous.permitsDeparture(secondClear, readiness));
        assertFalse(continuous.permitsDeparture(secondClear, noPreparedOverride));
    }
}

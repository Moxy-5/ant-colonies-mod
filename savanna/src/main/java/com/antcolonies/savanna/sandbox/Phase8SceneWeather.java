package com.antcolonies.savanna.sandbox;

/** Reproducible private weather for an 8B demo even when its launcher freezes the dimension clock. */
record Phase8SceneWeather(long beganAt, long skyBase) {
    static final long RAIN_START = 24_001, CLEAR_AFTER = RAIN_START + 1_200, PERIOD = 48_000;

    Phase8SceneWeather {
        if (beganAt < 0 || skyBase < 0 || skyBase > Long.MAX_VALUE - CLEAR_AFTER
                || Math.floorMod(skyBase + CLEAR_AFTER, 24_000) != 12_000)
            throw new IllegalArgumentException("Unsupported private weather clock.");
    }

    static Phase8SceneWeather begin(long now, long actualDay) {
        long sky = Math.max(0, actualDay);
        if (sky > Long.MAX_VALUE - 120_000) throw new IllegalStateException("The clock cannot safely start another trial period.");
        // Align first clear tick to dusk without rewinding the currently visible sky phase.
        return new Phase8SceneWeather(now, (sky / 24_000 + 2) * 24_000 + 12_000 - CLEAR_AFTER);
    }

    Sample at(long now) {
        if (now < beganAt) throw new IllegalArgumentException("Private sky has not started yet.");
        long elapsed = now - beganAt;
        long spell = elapsed % PERIOD;
        return new Sample(elapsed > Long.MAX_VALUE - skyBase ? Long.MAX_VALUE : skyBase + elapsed,
                spell >= RAIN_START && spell < CLEAR_AFTER);
    }

    record Sample(long sky, boolean raining) {}
}

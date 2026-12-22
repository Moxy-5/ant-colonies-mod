package com.antcolonies.savanna.animal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** The martial eagle's planned flights (2026-11-29): the speed worked out tick by tick when a flight is planned. */
class EagleFlightTest {
    /**
     * A stoop's steps add up to its curve's length exactly, its last step is the end's own speed (the duet's first step),
     * slowed at most by the one step's share the scaling takes off every step (under 1 percent for a stoop of 15 blocks
     * ending at 0.12 a tick), no step is ever faster than the cruise, and it speeds up and brakes smoothly.
     */
    @Test
    void aPlannedFlightEndsOnAWholeTickAtTheEndsSpeed() {
        for (double total : new double[] {3.0, 11.3, 18.75, 40.0}) {
            for (double v1 : new double[] {0.05, 0.12, 0.25}) {
                double[] steps = EagleFlight.steps(total, 0.25, 0.55, v1);
                double sum = 0.0;
                for (double s : steps) {
                    sum += s;
                    assertTrue(s <= 0.55 + 1.0E-9, "a step of " + s + " over the cruise");
                }
                assertEquals(total, sum, 1.0E-9, "the steps of a flight of " + total);
                double last = steps[steps.length - 1];
                assertTrue(last <= v1 + 1.0E-9 && last >= v1 * (1.0 - v1 / total) - 1.0E-9,
                        "the last step " + last + " of a flight of " + total + " ending at " + v1);
                for (int i = 1; i < steps.length; i++) {
                    assertTrue(Math.abs(steps[i] - steps[i - 1]) < 0.035, "a jump of speed at step " + i + " of " + total);
                }
            }
        }
    }
}

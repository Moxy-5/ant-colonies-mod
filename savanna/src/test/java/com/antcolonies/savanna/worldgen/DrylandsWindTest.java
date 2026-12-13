package com.antcolonies.savanna.worldgen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import net.minecraft.core.Direction;

/** The drylands' one wind ({@link DrylandsWind}): it keeps its side, gusts and lulls as on the approved pages, and is weaker at night. */
class DrylandsWindTest {
    @Test
    void itKeepsItsSideAndWanders() {
        double least = 1, left = 0, right = 0;
        for (int t = 0; t < 20 * 60 * 60; t += 7) {
            double x = DrylandsWind.x(t), z = DrylandsWind.z(t);
            assertEquals(1, Math.hypot(x, z), 1e-9);
            double along = x * DrylandsWind.LEE.getStepX() + z * DrylandsWind.LEE.getStepZ();
            least = Math.min(least, along);
            left = Math.min(left, DrylandsWind.turned(t));
            right = Math.max(right, DrylandsWind.turned(t));
            // never a jump: less than a degree a second
            assertTrue(Math.abs(DrylandsWind.turned(t + 20) - DrylandsWind.turned(t)) < Math.toRadians(1.5), "the wind jumps at " + t);
        }
        assertEquals(Direction.WEST, DrylandsWind.LEE, "the steady wind comes from the east");
        assertTrue(least >= Math.cos(DrylandsWind.WANDER) - 1e-9, "the wind turned too far off its side: " + least);
        assertTrue(left < -0.8 * DrylandsWind.WANDER && right > 0.8 * DrylandsWind.WANDER, "it wanders only from " + left + " to " + right);
    }

    @Test
    void itGustsAndLulls() {
        int lulls = 0, gusts = 0, all = 0, turns = 0;
        boolean strong = false;
        for (int t = 0; t < 20 * 60 * 20; t++) {
            double g = DrylandsWind.gust(t);
            assertTrue(g >= DrylandsWind.LULL && g <= DrylandsWind.FULL);
            lulls += g < 0.35 ? 1 : 0;
            gusts += g > 0.75 ? 1 : 0;
            all++;
            if (strong ? g < 0.35 : g > 0.75) {
                strong = !strong;
                turns++;
            }
            assertEquals(g, DrylandsWind.gust(t, 6000), 1e-9, "by day the wind is at its full strength");
            assertEquals(g * DrylandsWind.NIGHT, DrylandsWind.gust(t, 18000), 1e-9, "at midnight it is calmer");
        }
        assertTrue(lulls > all / 5 && gusts > all / 5, "of " + all + " ticks " + lulls + " are lulls and " + gusts + " gusts");
        double each = 2.0 * all / 20 / turns;
        assertTrue(each > 10 && each < 20, "a gust and its lull take " + each + " seconds");
    }
}

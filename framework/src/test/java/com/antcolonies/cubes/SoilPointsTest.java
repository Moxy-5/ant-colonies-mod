package com.antcolonies.cubes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import net.minecraft.nbt.CompoundTag;

class SoilPointsTest {
    @Test
    void aWholeBlockIsFivePelletsHoweverItIsBitten() {
        for (int bite = 1; bite <= 64; bite++) {
            SoilPoints points = new SoilPoints();
            int pellets = 0;
            for (int left = 64; left > 0; left -= bite) {
                pellets += points.add(Math.min(bite, left));
                assertTrue(points.left() >= 0 && points.left() < 64);
            }
            assertEquals(5, pellets, bite + " cubes a bite");
            assertEquals(0, points.left());
        }
    }

    @Test
    void aBlockOfTunnelIsAPelletAndAQuarter() {
        SoilPoints points = new SoilPoints();
        assertEquals(1, points.add(16));
        assertEquals(16, points.left());
    }

    @Test
    void theRestIsSavedAndNeverAWholePellet() {
        SoilPoints points = new SoilPoints();
        points.add(7);
        CompoundTag tag = new CompoundTag();
        points.save(tag);
        SoilPoints again = new SoilPoints();
        again.load(tag);
        assertEquals(35, again.left());
        tag.putInt("soilPoints", 900);
        again.load(tag);
        assertEquals(63, again.left());
        again.load(new CompoundTag());
        assertEquals(0, again.left());
    }
}

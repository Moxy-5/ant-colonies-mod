package com.antcolonies.client;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class EggClutchTest {
    @Test void upperEggHasSupportAndNoPhantomSlots() {
        for (int size = 1; size <= 4; size++) {
            int count = size;
            assertThrows(IllegalArgumentException.class, () -> EggClutch.slot(count, count));
            for (int i = 0; i < size; i++) {
                var a = EggClutch.slot(size, i);
                assertEquals(size >= 3 && i == size - 1 ? .75 : .25, a.y());
                for (int j = 0; j < i; j++) {
                    var b = EggClutch.slot(size, j);
                    assertTrue(a.y() - b.y() >= .5 || Math.abs(a.z() - b.z()) >= .5);
                }
            }
        }
    }

    @Test void onlyIncubatingEggsNearHatchingMove() {
        assertEquals(0F, EggClutch.twitch(4, 0, -1, 0));
        assertEquals(0F, EggClutch.twitch(4, 0, 205, 0));
        assertEquals(0F, EggClutch.twitch(4, 0, 4, 0));
        assertTrue(EggClutch.twitch(4, 0, 100, 0) > 0);
        assertEquals(0F, EggClutch.twitch(4, 0, 100, 20));
    }
}

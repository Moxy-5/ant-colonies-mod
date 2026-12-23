package com.antcolonies.savanna.colony;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.UUID;

import com.antcolonies.colony.LineageBrood.Sex;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

class Phase8DawnCutoffTest {
    private static final long SPELL = 25_201;

    @Test void bothExactDuskWindowsHaveOneImmutableFirstDawnAcrossSaveAndLateLanding() {
        for (long window : new long[] {0, 24_000}) {
            for (long into : new long[] {0, 1, 1_799}) {
                var flight = row(SPELL, SPELL + window + into);
                long dawn = window + 36_201;
                assertEquals(dawn, flight.dawnCutoff());
                var late = flight.advance(Phase8FlightProgress.Stage.CRUISE, dawn + 1_000).orElseThrow()
                        .advance(Phase8FlightProgress.Stage.DESCEND, dawn + 1_010).orElseThrow()
                        .advance(Phase8FlightProgress.Stage.GROUNDED, dawn + 1_020).orElseThrow();
                var restored = Phase8FlightProgress.read(late.save(), dawn + 48_000).orElseThrow();
                assertEquals(dawn, restored.dawnCutoff());
                assertEquals(late.save(), restored.save());
            }
        }
    }

    @Test void impossibleSlotsAndOverflowDoNotAuthorizeEitherDisposition() {
        for (long dt : new long[] {1_800, 11_000, 23_999, 25_800, 48_000})
            assertEquals(-1, row(SPELL, SPELL + dt).dawnCutoff());
        assertEquals(-1, row(Long.MAX_VALUE - 1_000, Long.MAX_VALUE - 999).dawnCutoff());
    }

    private static Phase8FlightProgress row(long spell, long at) {
        var mound = new BlockPos(20, 40, 12);
        var course = new Phase8FlightProgress.Course(mound, mound.west(8), mound.west(19), 55);
        return Phase8FlightProgress.departure(UUID.randomUUID(), UUID.randomUUID(), Sex.FEMALE, 1, spell, at, course, null);
    }
}

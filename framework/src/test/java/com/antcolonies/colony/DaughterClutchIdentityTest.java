package com.antcolonies.colony;

import static org.junit.jupiter.api.Assertions.*;

import java.util.UUID;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

class DaughterClutchIdentityTest {
    @Test void immutableBirthAndAbsoluteOrdinalRetainTheSameIdentityAcrossSavedCopies() {
        var daughter = birth(new UUID(31, 4), 502);
        var loaded = RoyalLineage.load(RoyalLineage.bornFrom(daughter).save(daughter.daughter(), daughter.site()),
                daughter.daughter(), daughter.site(), daughter.queenBody()).birth();
        assertNotSame(daughter, loaded);
        var sites = IntStream.rangeClosed(1, 7).mapToObj(i -> Brood.daughterClutchMember(daughter, i)).toList();
        assertEquals(7L, sites.stream().distinct().count(), "original and rescue both need exclusive absolute ordinals");
        for (int ordinal = 1; ordinal <= 7; ordinal++)
            assertEquals(sites.get(ordinal - 1), Brood.daughterClutchMember(loaded, ordinal));
        assertNotEquals(sites.get(4), Brood.daughterClutchMember(birth(new UUID(32, 4), 502), 5));
        assertNotEquals(sites.get(4), Brood.daughterClutchMember(birth(daughter.daughter(), 503), 5));
    }

    private static RoyalLineage.BirthOrigin birth(UUID child, long at) {
        return new RoyalLineage.BirthOrigin(new UUID(31, 1), 1, new UUID(31, 2), child, 87,
                new UUID(31, 3), new UUID(31, 5), new UUID(31, 6), new UUID(31, 7),
                new UUID(31, 8), new UUID(31, 9), new UUID(31, 10), 23, 3, 280, 300, 500, at);
    }
}

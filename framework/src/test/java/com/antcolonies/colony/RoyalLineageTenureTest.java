package com.antcolonies.colony;

import static org.junit.jupiter.api.Assertions.*;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class RoyalLineageTenureTest {
    private static RoyalLineage restored() {
        UUID q = UUID.randomUUID(), k = UUID.randomUUID();
        return RoyalLineage.newPair(q, k)
                .confirmLoss(RoyalLineage.Role.QUEEN, q, 1, 77, 2200)
                .confirmLoss(RoyalLineage.Role.KING, k, 1, 78, 2200)
                .openAttempt(48000).reserve(79, UUID.randomUUID(), UUID.randomUUID())
                .restored(100, UUID.randomUUID(), UUID.randomUUID());
    }

    @Test
    void exactRestorationTickIsInclusiveButEarlierEventsAreImpossible() {
        var pair = restored();
        var home = UUID.randomUUID();
        var paid = pair.notePaidEgg(UUID.randomUUID(), 100);
        var dead = paid.confirmLoss(RoyalLineage.Role.QUEEN, pair.queen(), 2, 100, 2200);
        assertEquals(dead, RoyalLineage.load(dead.save(home, 0), home, 0, pair.queen()));
        var oldDeath = dead.save(home, 0);
        oldDeath.putLong("queenDiedAt", 99);
        assertThrows(IllegalArgumentException.class, () -> RoyalLineage.load(oldDeath, home, 0, pair.queen()));
        var oldReceipt = paid.save(home, 0);
        oldReceipt.getCompound("firstPaidEgg").putLong("at", 99);
        assertThrows(IllegalArgumentException.class, () -> RoyalLineage.load(oldReceipt, home, 0, pair.queen()));
    }

    @Test
    void paidOffspringCannotBeAnIncumbentAndFertilityEndIsExclusive() {
        var pair = restored();
        for (var id : java.util.List.of(pair.kingMember(), pair.queenMember(), pair.queen(), pair.king())) {
            assertSame(pair, pair.notePaidEgg(id, 101));
        }
        var widowed = pair.confirmLoss(RoyalLineage.Role.KING, pair.king(), 2, 101, 2200);
        assertSame(widowed, widowed.notePaidEgg(UUID.randomUUID(), 2301));
        assertNotNull(widowed.notePaidEgg(UUID.randomUUID(), 2300).firstPaidEgg());
    }
}

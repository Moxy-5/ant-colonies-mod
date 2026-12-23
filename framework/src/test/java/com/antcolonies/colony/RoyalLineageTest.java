package com.antcolonies.colony;

import static org.junit.jupiter.api.Assertions.*;

import java.util.UUID;

import org.junit.jupiter.api.Test;

class RoyalLineageTest {
    private final UUID queen = UUID.randomUUID();
    private final UUID king = UUID.randomUUID();
    private final UUID home = UUID.randomUUID();

    @Test
    void onlyConfirmedMatchingOccupantChangesGenerationState() {
        var pair = RoyalLineage.newPair(queen, king);
        assertTrue(pair.hasLivingPair());
        assertSame(pair, pair.confirmLoss(RoyalLineage.Role.QUEEN, null, 1, 200, 2200));
        assertSame(pair, pair.confirmLoss(RoyalLineage.Role.QUEEN, king, 1, 200, 2200));
        assertSame(pair, pair.confirmLoss(RoyalLineage.Role.QUEEN, queen, 0, 200, 2200));
        assertTrue(pair.canLayViable(400));
        var widow = pair.confirmLoss(RoyalLineage.Role.KING, king, 1, 400, 2200);
        assertFalse(widow.hasLivingPair());
        assertFalse(widow.bothLost());
        assertTrue(widow.canLayViable(2599));
        assertFalse(widow.canLayViable(2600));
        var loaded = RoyalLineage.load(widow.save(home, 23), home, 23, queen);
        assertEquals(widow, loaded);
        assertSame(loaded, loaded.confirmLoss(RoyalLineage.Role.KING, king, 1, 1000, 2200));
        assertSame(loaded, loaded.confirmLoss(RoyalLineage.Role.QUEEN, queen, 1, 399, 2200));
        assertFalse(loaded.canLayViable(2600));
        var ended = loaded.confirmLoss(RoyalLineage.Role.QUEEN, queen, 1, 3000, 2200);
        assertTrue(ended.bothLost());
        assertFalse(ended.canLayViable(3000));
        assertEquals(2600, ended.fertilityEndsAt());
    }

    @Test
    void sameTickLossInBothOrdersIsTheSameState() {
        var pair = RoyalLineage.newPair(queen, king);
        var widower = pair.confirmLoss(RoyalLineage.Role.QUEEN, queen, 1, 400, 2200);
        assertFalse(widower.canLayViable(400));
        assertFalse(widower.bothLost());
        var endedA = widower.confirmLoss(RoyalLineage.Role.KING, king, 1, 400, 2200);
        var endedB = pair.confirmLoss(RoyalLineage.Role.KING, king, 1, 400, 2200)
                .confirmLoss(RoyalLineage.Role.QUEEN, queen, 1, 400, 2200);
        assertEquals(endedA, endedB);
        assertEquals(endedA, RoyalLineage.load(endedB.save(home, 65), home, 65, queen));
    }

    @Test
    void oneAttemptRetainsIdentitiesAndDoesNotRenewDeadline() {
        var original = RoyalLineage.newPair(queen, king);
        var waiting = original.confirmLoss(RoyalLineage.Role.QUEEN, queen, 1, 100, 2200)
                .confirmLoss(RoyalLineage.Role.KING, king, 1, 110, 2200).openAttempt(10000);
        assertEquals(RoyalLineage.Status.WAITING, waiting.attempt().status());
        assertEquals(10110, waiting.attempt().dueAt());
        assertSame(waiting, waiting.openAttempt(30000));
        var female = UUID.randomUUID();
        var male = UUID.randomUUID();
        assertSame(waiting, waiting.reserve(120, female, female));
        var raising = waiting.reserve(120, female, male);
        assertTrue(raising.attempt().reserves(female));
        assertTrue(raising.attempt().reserves(male));
        assertEquals(raising, RoyalLineage.load(raising.save(home, 23), home, 23, queen));

        var declined = raising.fail(180);
        assertEquals(RoyalLineage.Status.FAILED, declined.attempt().status());
        assertSame(declined, declined.openAttempt(10000));
        assertSame(declined, declined.reserve(190, UUID.randomUUID(), UUID.randomUUID()));
        assertFalse(declined.attempt().reserves(female));

        var queenBody = UUID.randomUUID();
        var kingBody = UUID.randomUUID();
        assertSame(raising, raising.restored(10110, queenBody, kingBody));
        var restored = raising.restored(300, queenBody, kingBody);
        assertTrue(restored.hasLivingPair());
        assertEquals(2, restored.generation());
        assertEquals(female, restored.queenMember());
        assertEquals(male, restored.kingMember());
        assertEquals(RoyalLineage.Status.RESTORED, restored.attempt().status());
        assertSame(restored, restored.confirmLoss(RoyalLineage.Role.QUEEN, queen, 2, 325, 2200));
        assertSame(restored, restored.confirmLoss(RoyalLineage.Role.KING, kingBody, 1, 325, 2200));
        var paid = restored.notePaidEgg(UUID.randomUUID(), 400);
        assertEquals(400, paid.firstPaidEgg().at());
        assertEquals(paid, RoyalLineage.load(paid.save(home, 23), home, 23, queenBody));
        assertSame(paid, paid.notePaidEgg(UUID.randomUUID(), 600));
        var another = paid.confirmLoss(RoyalLineage.Role.KING, kingBody, 2, 500, 2200)
                .confirmLoss(RoyalLineage.Role.QUEEN, queenBody, 2, 550, 2200).openAttempt(10000);
        assertEquals(2, another.attempt().generation());
        assertEquals(10550, another.attempt().dueAt());
        assertEquals(RoyalLineage.Status.WAITING, another.attempt().status());
    }

    @Test
    void daughterBirthRetainsStableNatalMembersThroughNativeSuccessionAndRejectsBorrowedAnchor() {
        UUID female = UUID.randomUUID();
        UUID male = UUID.randomUUID();
        var birth = new RoyalLineage.BirthOrigin(UUID.randomUUID(), 1, UUID.randomUUID(), home, 87,
                UUID.randomUUID(), female, UUID.randomUUID(), male, queen, king, UUID.randomUUID(),
                23, 3, 280, 300, 500, 501);
        var child = RoyalLineage.bornFrom(birth);
        assertEquals(1, child.generation());
        assertEquals(female, child.queenMember());
        assertEquals(male, child.kingMember());
        assertEquals(queen, child.queen());
        assertEquals(king, child.king());
        assertEquals(child, RoyalLineage.load(child.save(home, 87), home, 87, queen));

        var malformed = child.save(home, 87);
        malformed.getCompound("birth").putLong("site", 20);
        assertThrows(IllegalArgumentException.class, () -> RoyalLineage.load(malformed, home, 87, queen));
        var partial = child.save(home, 87);
        partial.remove("birth");
        assertThrows(IllegalArgumentException.class, () -> RoyalLineage.load(partial, home, 87, queen));
        var changedStarter = child.save(home, 87);
        changedStarter.getCompound("birth").putLong("starterObservedAt", 301);
        assertThrows(IllegalArgumentException.class, () -> RoyalLineage.load(changedStarter, home, 87, queen));
        var future = child.save(home, 87);
        future.getCompound("birth").putLong("boundAt", 502);
        assertThrows(IllegalArgumentException.class, () -> RoyalLineage.load(future, home, 87, queen));

        UUID nextQueen = UUID.randomUUID();
        UUID nextKing = UUID.randomUUID();
        var changed = child.confirmLoss(RoyalLineage.Role.QUEEN, queen, 1, 600, 2200)
                .confirmLoss(RoyalLineage.Role.KING, king, 1, 601, 2200).openAttempt(10000)
                .reserve(602, UUID.randomUUID(), UUID.randomUUID()).restored(610, nextQueen, nextKing);
        assertEquals(2, changed.generation());
        assertEquals(birth, changed.birth());
        assertEquals(changed, RoyalLineage.load(changed.save(home, 87), home, 87, nextQueen));
    }
}

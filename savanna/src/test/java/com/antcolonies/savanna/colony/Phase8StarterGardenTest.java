package com.antcolonies.savanna.colony;

import static org.junit.jupiter.api.Assertions.*;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.antcolonies.colony.LineageBrood.Sex;
import com.antcolonies.colony.RoyalLineage.BirthOrigin;
import com.antcolonies.savanna.colony.Phase8StarterGarden.Status;

import net.minecraft.core.BlockPos;

class Phase8StarterGardenTest {
    private final BlockPos site = new BlockPos(20, 70, 10);
    private final BlockPos bed = site.below(3).north(3);
    private final BlockPos plant = site.east(4);
    private final BirthOrigin birth = birth(UUID.randomUUID(), UUID.randomUUID());

    @Test
    void onlySameBirthAndNativePackingProofCanSpendOnce() {
        var ledger = Phase8StarterGarden.dormant(birth);
        var fragment = UUID.randomUUID();
        var cutter = UUID.randomUUID();
        var major = UUID.randomUUID();
        assertEquals(Status.DORMANT, ledger.status(birth, 101));
        assertNull(ledger.launchPacking(birth, fragment, major, bed, 101)); // no paid plant or observed handoff
        assertFalse(ledger.sawCut(birth, birth.starter(), cutter, plant, 101)); // token is not plant food
        assertTrue(ledger.sawCut(birth, fragment, cutter, plant, 102));
        assertFalse(ledger.transferred(birth, fragment, UUID.randomUUID(), major, 103));
        assertTrue(ledger.transferred(birth, fragment, cutter, major, 110));
        assertFalse(ledger.transferred(birth, fragment, cutter, major, 111));
        assertNull(ledger.launchPacking(birth, fragment, cutter, bed, 115));
        assertNull(ledger.launchPacking(birth, fragment, major, bed.east(30), 115));

        // These are ledger fixtures, not reports of a game's physical packing or a spawned daughter.
        var encodedPending = ledger.save();
        var reopened = Phase8StarterGarden.load(encodedPending);
        assertEquals(encodedPending, reopened.save());
        assertEquals(Status.HELD, reopened.status(birth, 109));
        assertEquals(Status.HELD, reopened.status(birth(UUID.randomUUID(), birth.kingMember()), 111));
        var permit = reopened.launchPacking(birth, fragment, major, bed, 130);
        assertNotNull(permit);
        assertFalse(ledger.packed(birth, permit, 130, 0, 1, 0));
        assertFalse(reopened.packed(birth, permit, 131, 0, 1, 0));
        assertFalse(reopened.packed(birth, permit, 130, 0, 1, 1)); // no free edible credit
        assertFalse(reopened.packed(birth, permit, 130, 1, 2, 0)); // already-built comb is not evidence
        assertTrue(reopened.packed(birth, permit, 130, 0, 1, 0));
        assertFalse(reopened.packed(birth, permit, 130, 0, 1, 0));
        assertTrue(reopened.wasPacked(birth, fragment, 130));
        assertFalse(reopened.wasPacked(birth, UUID.randomUUID(), 130));
        assertEquals(major, reopened.firstComb(birth, 130).processor());
        assertEquals(cutter, reopened.firstComb(birth, 130).cutter());
        assertEquals(plant, reopened.firstComb(birth, 130).plant());
        assertEquals(birth.starter(), reopened.firstComb(birth, 130).starter());
        assertFalse(reopened.sawThreads(birth, bed.east(), 170, 1, 1, 1));
        assertFalse(reopened.sawThreads(birth, bed, 170, 1, 1, 2));
        assertTrue(reopened.sawThreads(birth, bed, 170, 1, 1, 1));
        var finalized = reopened.save();
        var again = Phase8StarterGarden.load(finalized);
        assertEquals(finalized, again.save());
        assertEquals(170, again.firstComb(birth, 190).threadsAt());
        assertFalse(again.sawCut(birth, UUID.randomUUID(), major, plant, 190));
        assertNull(again.launchPacking(birth, fragment, major, bed, 190));

        var unknown = finalized.copy();
        unknown.getCompound("comb").putInt("future", 7);
        assertThrows(IllegalArgumentException.class, () -> Phase8StarterGarden.load(unknown));
        var backwards = finalized.copy();
        backwards.getCompound("comb").putLong("packed", 105);
        assertThrows(IllegalArgumentException.class, () -> Phase8StarterGarden.load(backwards));
        var unsupported = encodedPending.copy();
        unsupported.putInt("format", 2);
        assertThrows(IllegalArgumentException.class, () -> Phase8StarterGarden.load(unsupported));

        // A well-typed mismatched receipt still cannot open or rearm this exact child's starter.
        var other = finalized.copy();
        other.getCompound("origin").putUUID("starter", UUID.randomUUID());
        var held = Phase8StarterGarden.load(other);
        assertEquals(Status.HELD, held.status(birth, 180));
        assertEquals(other, held.save());
    }

    @Test
    void threadAttributionSurvivesOnlyContinuousTopDeposits() {
        var garden = Phase8StarterGarden.dormant(birth);
        var cut = UUID.randomUUID();
        var actor = UUID.randomUUID();
        assertTrue(garden.sawCut(birth, cut, actor, plant, 110));
        var permit = garden.launchPacking(birth, cut, actor, bed, 120);
        assertNotNull(permit);
        assertTrue(garden.packed(birth, permit, 120, 0, 1, 0));
        garden.changedStack(bed, 0, 1, true);
        garden.changedStack(bed.east(), 1, 0, false);
        garden.changedStack(bed, 1, 2, false);
        var snapshot = garden.save();
        var again = Phase8StarterGarden.load(snapshot);
        assertEquals(snapshot, again.save());
        assertFalse(again.sawThreads(birth, bed, 130, 1, 1, 1));
        assertTrue(again.sawThreads(birth, bed, 130, 2, 1, 2));
        assertEquals(130, again.firstComb(birth, 131).threadsAt());
        assertTrue(Phase8StarterGarden.load(snapshot).sawThreads(birth, bed, 130, 2, 2, 2));
        assertFalse(again.sawThreads(birth, bed, 132, 2, 1, 2));
        garden.changedStack(bed, 2, 1, false);
        garden.changedStack(bed, 1, 2, false);
        assertFalse(Phase8StarterGarden.load(garden.save()).sawThreads(birth, bed, 141, 2, 1, 2));
        assertEquals(Status.CONSUMED, garden.status(birth, 142));
        for (int wrong : new int[]{-1, 0, 5}) {
            var bad = snapshot.copy();
            bad.getCompound("comb").putInt("freshStack", wrong);
            assertThrows(IllegalArgumentException.class, () -> Phase8StarterGarden.load(bad));
        }
        var contradictory = again.save();
        contradictory.getCompound("comb").putInt("freshStack", 2);
        assertThrows(IllegalArgumentException.class, () -> Phase8StarterGarden.load(contradictory));
        snapshot.getCompound("comb").remove("freshStack");
        var legacy = Phase8StarterGarden.load(snapshot);
        assertEquals(snapshot, legacy.save());
        assertEquals(Status.CONSUMED, legacy.status(birth, 132));
        assertFalse(legacy.sawThreads(birth, bed, 133, 2, 1, 2));
    }

    @Test
    void dropAndExpiredUnverifiedCargoCannotReturnAsFirstCombProof() {
        var ledger = Phase8StarterGarden.dormant(birth);
        var fragment = UUID.randomUUID();
        var carrier = UUID.randomUUID();
        assertTrue(ledger.sawCut(birth, fragment, carrier, plant, 110));
        assertFalse(ledger.dropped(birth, fragment, UUID.randomUUID(), 111));
        assertTrue(ledger.dropped(birth, fragment, carrier, 111));
        assertNull(ledger.launchPacking(birth, fragment, carrier, bed, 130));
        var freshFragment = UUID.randomUUID();
        assertTrue(ledger.sawCut(birth, freshFragment, carrier, plant, 149));
        assertNull(ledger.launchPacking(birth, freshFragment, carrier, bed, 6_150));
        assertEquals(Status.DORMANT, ledger.status(birth, 6_150));
        assertNull(ledger.firstComb(birth, 6_150));
    }

    private BirthOrigin birth(UUID daughter, UUID kingMember) {
        UUID natal = UUID.randomUUID();
        UUID starter = Phase8DepartureAuthority.starterToken(new Phase8DepartureAuthority.Member(natal, kingMember, Sex.MALE));
        return new BirthOrigin(natal, 1, UUID.randomUUID(), daughter, site.asLong(),
                natal, UUID.randomUUID(), natal, kingMember, UUID.randomUUID(), UUID.randomUUID(),
                starter, new BlockPos(-5, 67, -6).asLong(), 1, 42, 45, 98, 100);
    }
}

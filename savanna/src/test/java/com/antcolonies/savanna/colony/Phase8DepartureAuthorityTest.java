package com.antcolonies.savanna.colony;

import static org.junit.jupiter.api.Assertions.*;

import java.util.UUID;

import com.antcolonies.colony.LineageBrood.Sex;
import com.antcolonies.colony.RoyalLineage;
import com.antcolonies.savanna.colony.Phase8DepartureAuthority.DepartureKey;
import com.antcolonies.savanna.colony.Phase8DepartureAuthority.Member;
import com.antcolonies.savanna.colony.Phase8DepartureAuthority.StarterReceipt;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

class Phase8DepartureAuthorityTest {
    private final Member male = new Member(UUID.randomUUID(), UUID.randomUUID(), Sex.MALE);
    private final Member female = new Member(male.natal(), UUID.randomUUID(), Sex.FEMALE);
    private final BlockPos bed = new BlockPos(15, 3, -17);

    @Test
    void confirmedLossOrReservationWinsBeforeDepartureAndMissingOwnershipNeverRefillsHome() {
        UUID queen = UUID.randomUUID(), king = UUID.randomUUID();
        var paired = new RoyalLineage(1, queen, king, -1, -1, -1, 8, queen, king, null, null);
        var widow = new RoyalLineage(1, queen, king, -1, 10, 2210, 10, queen, king, null, null);
        var widower = new RoyalLineage(1, queen, king, 10, -1, -1, 10, queen, king, null, null);
        assertTrue(Phase8DepartureAuthority.liveUnreservedPair(paired, 10, false, true, true, true));
        assertFalse(Phase8DepartureAuthority.liveUnreservedPair(paired, 7, false, true, true, true));
        assertFalse(Phase8DepartureAuthority.liveUnreservedPair(widow, 10, false, true, true, true));
        assertFalse(Phase8DepartureAuthority.liveUnreservedPair(widower, 10, false, true, true, true));
        assertFalse(Phase8DepartureAuthority.liveUnreservedPair(paired, 10, true, true, true, true));
        assertFalse(Phase8DepartureAuthority.liveUnreservedPair(paired, 10, false, false, true, true));
        assertFalse(Phase8DepartureAuthority.liveUnreservedPair(paired, 10, false, true, false, true));
        assertFalse(Phase8DepartureAuthority.liveUnreservedPair(paired, 10, false, true, true, false));
    }

    @Test
    void stableOnePerMaleStarterCannotBeObscuredByDifferentBedOrGeneration() {
        UUID token = Phase8DepartureAuthority.starterToken(male);
        var first = new StarterReceipt(token, new DepartureKey(male, 2, 8000), bed, 7800);
        assertEquals(first, StarterReceipt.load(first.save()));
        var contested = new StarterReceipt(token, new DepartureKey(male, 3, 10000), bed.above(), 10000);
        assertNotEquals(first, contested);
        assertEquals(first.token(), contested.token());
        assertNotEquals(token, Phase8DepartureAuthority.starterToken(new Member(male.natal(), UUID.randomUUID(), Sex.MALE)));
        assertThrows(IllegalArgumentException.class, () -> Phase8DepartureAuthority.starterToken(female));
        assertThrows(IllegalArgumentException.class, () -> new StarterReceipt(UUID.randomUUID(), first.key(), bed, 7800));
        assertThrows(IllegalArgumentException.class, () -> new StarterReceipt(token, new DepartureKey(female, 2, 8000), bed, 7800));
        for (String field : new String[] {"format", "token", "natal", "member", "generation", "departedAt", "source", "observedAt"}) {
            var raw = first.save();
            raw.remove(field);
            assertThrows(IllegalArgumentException.class, () -> StarterReceipt.load(raw), field);
        }
        var extra = first.save();
        extra.putBoolean("meal", true);
        assertThrows(IllegalArgumentException.class, () -> StarterReceipt.load(extra));
        assertTrue(Phase8DepartureAuthority.freshContact(10, 1209));
        assertTrue(Phase8DepartureAuthority.freshContact(10, 1210));
        assertFalse(Phase8DepartureAuthority.freshContact(10, 1211));
        assertFalse(Phase8DepartureAuthority.freshContact(Long.MAX_VALUE, 10));
        assertFalse(Phase8DepartureAuthority.freshContact(-1, 0));
    }

    @Test
    void exactSealRemainsOneBirthEvenWithSharedNatalAndLaterAbsentChild() {
        var starter = new StarterReceipt(Phase8DepartureAuthority.starterToken(male),
                new DepartureKey(male, 1, 80), bed, 70);
        var seal = new Phase8DaughterBinding.SealIdentity(UUID.randomUUID(), 0, UUID.randomUUID(),
                UUID.randomUUID(), bed.offset(6, 0, 0), female, male, starter.token(), 940);
        var birth = new Phase8DaughterBinding.Birth(seal, UUID.randomUUID(), UUID.randomUUID());
        assertEquals(Phase8DaughterBinding.Disposition.STAGE_ONCE, Phase8DaughterBinding.disposition(seal, null, null));
        assertTrue(seal.matchesStarter(starter, bed, 1, 80));
        assertFalse(seal.matchesStarter(starter, bed.above(), 1, 80));
        assertFalse(seal.matchesStarter(starter, bed, 2, 80));
        assertFalse(seal.matchesStarter(starter, bed, 1, 81));
        assertEquals(Phase8DaughterBinding.Disposition.ALREADY_BOUND,
                Phase8DaughterBinding.disposition(seal, seal.daughter(), birth));
        assertEquals(Phase8DaughterBinding.Disposition.BLOCKED,
                Phase8DaughterBinding.disposition(seal, null, birth));
        assertEquals(Phase8DaughterBinding.Disposition.BLOCKED,
                Phase8DaughterBinding.disposition(seal, seal.daughter(), null));
        assertEquals(Phase8DaughterBinding.Disposition.BLOCKED,
                Phase8DaughterBinding.disposition(seal, UUID.randomUUID(), birth));
        var changed = new Phase8DaughterBinding.SealIdentity(seal.arena(), seal.plot(), UUID.randomUUID(),
                seal.daughter(), seal.center(), female, male, starter.token(), seal.sealedAt());
        assertEquals(Phase8DaughterBinding.Disposition.BLOCKED,
                Phase8DaughterBinding.disposition(changed, seal.daughter(), birth));
        assertThrows(IllegalArgumentException.class, () -> new Phase8DaughterBinding.Birth(seal, male.id(), UUID.randomUUID()));
        assertEquals(female, birth.queenMember());
        assertEquals(male, birth.kingMember());
    }
}

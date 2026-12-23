package com.antcolonies.savanna.colony;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Set;
import java.util.UUID;

import com.antcolonies.colony.LineageBrood.Sex;
import com.antcolonies.colony.RoyalLineage;
import com.antcolonies.savanna.colony.Phase8DepartureAuthority.DepartureKey;
import com.antcolonies.savanna.colony.Phase8DepartureAuthority.Member;
import com.antcolonies.savanna.colony.Phase8DepartureAuthority.StarterReceipt;
import com.antcolonies.savanna.colony.Phase8FlightClock.LaunchGates;
import com.antcolonies.savanna.colony.Phase8FlightProgress.Course;
import com.antcolonies.savanna.colony.Phase8FlightProgress.Stage;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;

class Phase8DepartureLedgerTest {
    private static final UUID NATAL = new UUID(1, 8), ARENA = new UUID(1, 9), MEMBER = new UUID(1, 10);
    private static final BlockPos MOUND = new BlockPos(20, 5, -30);
    private static final Course COURSE = new Course(MOUND, MOUND.east(8), MOUND.east(22), 21);
    private static final LaunchGates READY = new LaunchGates(true, true, true, false);
    private static final long DUSK = 36000;

    private static Phase8DepartureLedger atDusk() {
        return atDusk(NATAL, MOUND);
    }

    private static Phase8DepartureLedger atDusk(UUID natal, BlockPos mound) {
        var ledger = new Phase8DepartureLedger(natal, ARENA, mound);
        for (long tick = 0; tick <= DUSK; tick++) ledger.observe(tick, tick, tick >= 24000 && tick < 25200);
        assertTrue(ledger.clockView(DUSK, READY).mayDepart());
        return ledger;
    }

    private static StarterReceipt starter(UUID member) {
        var identity = new Member(NATAL, member, Sex.MALE);
        return new StarterReceipt(Phase8DepartureAuthority.starterToken(identity), new DepartureKey(identity, 1, DUSK),
                MOUND.below(4), DUSK - 12);
    }

    private static Phase8FlightProgress flight(Phase8DepartureLedger ledger, UUID member, Sex sex, UUID token) {
        return Phase8FlightProgress.departure(member, NATAL, sex, 1, ledger.clockView(DUSK, READY).spell(),
                DUSK, COURSE, token);
    }

    @Test
    void wrongStarterOrClosedGateDoesNotSpendTheWeatherStamp() {
        var ledger = atDusk();
        var real = starter(MEMBER);
        var other = starter(new UUID(1, 19));
        var outbound = flight(ledger, MEMBER, Sex.MALE, real.token());
        assertFalse(ledger.commitDeparture(outbound, other, DUSK, READY));
        assertFalse(ledger.commitDeparture(outbound, null, DUSK, READY));
        assertFalse(ledger.commitDeparture(outbound, real, DUSK, new LaunchGates(true, true, true, true)));
        assertEquals(-1L, ledger.clockView(DUSK, READY).firstDeparture());
        assertEquals(0, ledger.size());
        assertTrue(ledger.commitDeparture(outbound, real, DUSK, READY));
        assertEquals(DUSK, ledger.clockView(DUSK, READY).firstDeparture());
        assertFalse(ledger.commitDeparture(outbound, real, DUSK, READY));
        assertEquals(1, ledger.size());
    }

    @Test
    void exactStagesAndOneShedSurviveReloadWithSameMember() {
        var ledger = atDusk();
        var start = flight(ledger, MEMBER, Sex.FEMALE, null);
        assertTrue(ledger.commitDeparture(start, null, DUSK, READY));
        var cruise = start.advance(Stage.CRUISE, DUSK + 4).orElseThrow();
        assertTrue(ledger.compareAndAdvance(start, cruise, DUSK + 4));
        assertFalse(ledger.compareAndAdvance(start, cruise, DUSK + 4));
        ledger = Phase8DepartureLedger.read(ledger.save(), NATAL, ARENA, MOUND, DUSK + 4, Set.of()).orElseThrow();
        var descent = cruise.advance(Stage.DESCEND, DUSK + 27).orElseThrow();
        assertTrue(ledger.compareAndAdvance(cruise, descent, DUSK + 27));
        var land = descent.advance(Stage.GROUNDED, DUSK + 34).orElseThrow();
        assertTrue(ledger.compareAndAdvance(descent, land, DUSK + 34));
        assertEquals(DUSK + 34, ledger.entry(MEMBER).orElseThrow().progress().shedAt());
        assertFalse(ledger.compareAndAdvance(descent, land, DUSK + 34));
        assertTrue(land.advance(Stage.CRUISE, DUSK + 35).isEmpty());
        var pair = new UUID(3, 1);
        var daughter = new UUID(3, 2);
        var seal = new Phase8DepartureLedger.SealPointer(ARENA, 1, pair, daughter, DUSK + 100, DUSK + 100);
        assertFalse(ledger.acknowledgeVerifiedSeal(MEMBER, seal, DUSK + 99));
        assertTrue(ledger.acknowledgeVerifiedSeal(MEMBER, seal, DUSK + 100));
        assertTrue(ledger.acknowledgeVerifiedSeal(MEMBER, seal, DUSK + 101)); // idempotence, not a second claim
        assertFalse(ledger.acknowledgeVerifiedSeal(MEMBER,
                new Phase8DepartureLedger.SealPointer(ARENA, 1, pair, new UUID(3, 3), DUSK + 100, DUSK + 100), DUSK + 101));
        var finalSave = ledger.save();
        var restored = Phase8DepartureLedger.read(finalSave, NATAL, ARENA, MOUND, DUSK + 131, Set.of()).orElseThrow();
        assertEquals(finalSave, restored.save());
        assertEquals(MEMBER, restored.entry(MEMBER).orElseThrow().progress().member());
        assertEquals(NATAL, restored.entry(MEMBER).orElseThrow().progress().natal());
        assertEquals(seal, restored.entry(MEMBER).orElseThrow().seal());
    }

    @Test
    void observedTerminalDeathDoesNotInferShedOrEraseDeparture() {
        var ledger = atDusk();
        var outgoing = flight(ledger, MEMBER, Sex.FEMALE, null);
        assertTrue(ledger.commitDeparture(outgoing, null, DUSK, READY));
        assertFalse(ledger.recordObservedDeath(MEMBER, DUSK - 1));
        assertTrue(ledger.recordObservedDeath(MEMBER, DUSK + 35));
        assertTrue(ledger.activeEntries().isEmpty());
        assertFalse(ledger.compareAndAdvance(outgoing, outgoing.advance(Stage.CRUISE, DUSK + 36).orElseThrow(), DUSK + 36));
        var copy = Phase8DepartureLedger.read(ledger.save(), NATAL, ARENA, MOUND, DUSK + 36, Set.of()).orElseThrow();
        assertEquals(DUSK + 35, copy.entry(MEMBER).orElseThrow().diedAt());
        assertEquals(-1, copy.entry(MEMBER).orElseThrow().progress().shedAt());
        assertEquals(Sex.FEMALE, copy.issuedMembers().get(MEMBER));
    }

    private static void land(Phase8DepartureLedger ledger, Phase8FlightProgress start) {
        var cruise = start.advance(Stage.CRUISE, DUSK + 5).orElseThrow();
        var down = cruise.advance(Stage.DESCEND, DUSK + 17).orElseThrow();
        var ground = down.advance(Stage.GROUNDED, DUSK + 26).orElseThrow();
        assertTrue(ledger.compareAndAdvance(start, cruise, DUSK + 5));
        assertTrue(ledger.compareAndAdvance(cruise, down, DUSK + 17));
        assertTrue(ledger.compareAndAdvance(down, ground, DUSK + 26));
    }

    @Test
    void mixedParentSnapshotsReconcileOnePublishedChildWithoutErasingDeath() {
        var f = atDusk();
        var mNatal = new UUID(3, 40);
        var mMember = new UUID(3, 41);
        var mMound = MOUND.east(40);
        var m = atDusk(mNatal, mMound);
        var fProgress = flight(f, MEMBER, Sex.FEMALE, null);
        var mIdentity = new Member(mNatal, mMember, Sex.MALE);
        var receipt = new StarterReceipt(Phase8DepartureAuthority.starterToken(mIdentity),
                new DepartureKey(mIdentity, 1, DUSK), mMound.below(4), DUSK - 12);
        var mProgress = Phase8FlightProgress.departure(mMember, mNatal, Sex.MALE, 1, m.clockView(DUSK, READY).spell(), DUSK,
                new Course(mMound, mMound.west(8), mMound.west(22), 21), receipt.token());
        assertTrue(f.commitDeparture(fProgress, null, DUSK, READY));
        assertTrue(m.commitDeparture(mProgress, receipt, DUSK, READY));
        land(f, fProgress);
        land(m, mProgress);
        var pair = new UUID(3, 42);
        var child = new UUID(3, 43);
        long sealedAt = DUSK + 80, boundAt = DUSK + 110, now = DUSK + 131;
        var proof = new Phase8DepartureLedger.SealPointer(ARENA, 1, pair, child, sealedAt, boundAt);
        var youngerMale = m.save();
        assertTrue(f.acknowledgeVerifiedSeal(MEMBER, proof, boundAt));
        assertTrue(m.recordObservedDeath(mMember, boundAt + 7));

        // These parent saves may be from different writes. The C4/C1 publication proof,
        // independently obtained by the caller, permits this domain repair without bodies.
        f = Phase8DepartureLedger.read(f.save(), NATAL, ARENA, MOUND, now, Set.of()).orElseThrow();
        m = Phase8DepartureLedger.read(m.save(), mNatal, ARENA, mMound, now, Set.of()).orElseThrow();
        assertTrue(Phase8DepartureLedger.acknowledgeVerifiedPair(f, MEMBER, m, mMember, proof, now));
        assertEquals(proof, m.entry(mMember).orElseThrow().seal());
        assertEquals(receipt, m.entry(mMember).orElseThrow().starter());
        assertEquals(boundAt + 7, m.entry(mMember).orElseThrow().diedAt());
        var committed = m.save();
        assertTrue(Phase8DepartureLedger.acknowledgeVerifiedPair(f, MEMBER, m, mMember, proof, now));
        assertEquals(committed, m.save(), "repeating acknowledgment cannot repeat ownership or change bytes");

        var prebirthDeath = Phase8DepartureLedger.read(youngerMale, mNatal, ARENA, mMound, now, Set.of()).orElseThrow();
        assertTrue(prebirthDeath.recordObservedDeath(mMember, boundAt - 2));
        var held = prebirthDeath.save();
        assertFalse(Phase8DepartureLedger.acknowledgeVerifiedPair(f, MEMBER, prebirthDeath, mMember, proof, now));
        assertEquals(held, prebirthDeath.save(), "contradictory prepublication death must stay untouched");
        assertEquals(committed, Phase8DepartureLedger.read(committed, mNatal, ARENA, mMound, now, Set.of()).orElseThrow().save());
    }

    @Test
    void copiedTypedPointerCannotAuthorizeTheWrongOriginatingBody() {
        var ledger = atDusk();
        var exactReceipt = starter(MEMBER);
        var original = flight(ledger, MEMBER, Sex.MALE, exactReceipt.token());
        assertTrue(ledger.commitDeparture(original, exactReceipt, DUSK, READY));
        land(ledger, original);
        var actual = ledger.entry(MEMBER).orElseThrow();
        long sealAt = DUSK + 80, boundAt = DUSK + 110;
        var pair = new UUID(9, 1);
        var daughter = new UUID(9, 2);
        var otherNatal = new UUID(9, 3);
        var queenMember = new UUID(9, 4);
        var pointer = new Phase8DepartureLedger.SealPointer(ARENA, 1, pair, daughter, sealAt, boundAt);
        var published = new RoyalLineage.BirthOrigin(ARENA, 1, pair, daughter, MOUND.west(15).asLong(),
                otherNatal, queenMember, NATAL, MEMBER, new UUID(9, 5), new UUID(9, 6),
                exactReceipt.token(), exactReceipt.source().asLong(), 1, exactReceipt.observedAt(), DUSK, sealAt, boundAt);
        var authoritativelySettled = new Phase8DepartureLedger.Entry(actual.progress(), exactReceipt, pointer, -1);
        assertTrue(Phase8Development.samePublishedMember(authoritativelySettled, published));
        var otherProofTime = new StarterReceipt(exactReceipt.token(), exactReceipt.key(), exactReceipt.source(),
                exactReceipt.observedAt() - 1);
        assertFalse(Phase8Development.samePublishedMember(
                new Phase8DepartureLedger.Entry(actual.progress(), otherProofTime, pointer, -1), published),
                "same token + member + pointer does not authorize a different contact receipt");

        var differentMale = new UUID(9, 7);
        var differentReceipt = starter(differentMale);
        var differentDeparture = flight(ledger, differentMale, Sex.MALE, differentReceipt.token());
        assertTrue(ledger.commitDeparture(differentDeparture, differentReceipt, DUSK, READY));
        land(ledger, differentDeparture);
        assertFalse(Phase8Development.samePublishedMember(new Phase8DepartureLedger.Entry(
                ledger.entry(differentMale).orElseThrow().progress(), differentReceipt, pointer, -1), published),
                "copied valid pointer must not retire another grounded body from same natal colony");

        var wrongSex = flight(ledger, MEMBER, Sex.FEMALE, null)
                .advance(Stage.CRUISE, DUSK + 5).orElseThrow()
                .advance(Stage.DESCEND, DUSK + 17).orElseThrow()
                .advance(Stage.GROUNDED, DUSK + 26).orElseThrow();
        assertFalse(Phase8Development.samePublishedMember(new Phase8DepartureLedger.Entry(wrongSex, null, pointer, -1),
                published), "original member ID with altered role is not the sealed body");
    }

    @Test
    void failedGroundAndBlockedFlightCanWithdrawAliveExactlyOnceWithoutInventingDeath() {
        for (Stage failure : new Stage[] { Stage.FAILED, Stage.FAILED_GROUNDED }) {
            var ledger = atDusk();
            var start = flight(ledger, MEMBER, Sex.FEMALE, null);
            assertTrue(ledger.commitDeparture(start, null, DUSK, READY));
            assertFalse(ledger.withdrawObservedAlive(ledger.entry(MEMBER).orElseThrow(), DUSK + 100));
            if (failure == Stage.FAILED_GROUNDED) land(ledger, start);
            var previous = ledger.entry(MEMBER).orElseThrow().progress();
            long stop = DUSK + 60, withdraw = stop + 20;
            var positiveFailure = previous.advance(failure, stop).orElseThrow();
            assertTrue(ledger.compareAndAdvance(previous, positiveFailure, stop));
            assertTrue(ledger.activeEntries().isEmpty(), "never eligible for another route, mate or settlement");
            assertTrue(ledger.hasAwaitingFailedLanding(), "unknown ground is not an exit receipt");
            var beforeGround = ledger.save();
            var recovered = Phase8DepartureLedger.read(beforeGround, NATAL, ARENA, MOUND, stop, Set.of()).orElseThrow();
            var exact = recovered.entry(MEMBER).orElseThrow();
            assertFalse(recovered.withdrawObservedAlive(exact, stop));
            assertEquals(beforeGround, recovered.save(), "refusal must not erase or change the pending owner");
            assertTrue(recovered.withdrawObservedAlive(exact, withdraw));
            assertFalse(recovered.withdrawObservedAlive(exact, withdraw + 1));
            assertFalse(recovered.recordObservedDeath(MEMBER, withdraw + 1));
            assertFalse(recovered.hasAwaitingFailedLanding());
            var durable = recovered.save();
            var finalRecord = Phase8DepartureLedger.read(durable, NATAL, ARENA, MOUND, withdraw, Set.of())
                    .orElseThrow().entry(MEMBER).orElseThrow();
            assertEquals(failure, finalRecord.progress().stage());
            assertEquals(withdraw, finalRecord.withdrawnAt());
            assertEquals(-1, finalRecord.diedAt());
            assertNull(finalRecord.seal());
            assertEquals(previous.shedAt(), finalRecord.progress().shedAt(), "withdrawal cannot create another shed event");
            var malformed = durable.copy();
            malformed.getList("departed", Tag.TAG_COMPOUND).getCompound(0).putInt("withdrawnAt", (int) withdraw);
            assertTrue(Phase8DepartureLedger.read(malformed, NATAL, ARENA, MOUND, withdraw, Set.of()).isEmpty());
        }
    }

    @Test
    void malformedUnknownAndHomeAliasCannotBecomeAnActiveDeparture() {
        var ledger = atDusk();
        var real = starter(MEMBER);
        assertTrue(ledger.commitDeparture(flight(ledger, MEMBER, Sex.MALE, real.token()), real, DUSK, READY));
        var good = ledger.save();
        assertTrue(Phase8DepartureLedger.read(good, NATAL, ARENA, MOUND, DUSK, Set.of(MEMBER)).isEmpty());
        assertTrue(Phase8DepartureLedger.read(good, NATAL, ARENA, MOUND, DUSK - 1, Set.of()).isEmpty());
        assertTrue(Phase8DepartureLedger.read(good, NATAL, UUID.randomUUID(), MOUND, DUSK, Set.of()).isEmpty());
        var copy = good.copy();
        var row = copy.getList("departed", Tag.TAG_COMPOUND).getCompound(0);
        row.putString("unknownFutureOwner", "opaque");
        var before = copy.copy();
        assertTrue(Phase8DepartureLedger.read(copy, NATAL, ARENA, MOUND, DUSK, Set.of()).isEmpty());
        assertEquals(before, copy, "decoder must not mutate opaque raw state");
        var duplicate = good.copy();
        var rows = duplicate.getList("departed", Tag.TAG_COMPOUND);
        rows.add(rows.getCompound(0).copy());
        assertTrue(Phase8DepartureLedger.read(duplicate, NATAL, ARENA, MOUND, DUSK, Set.of()).isEmpty());
    }
}

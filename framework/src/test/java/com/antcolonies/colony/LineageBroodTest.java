package com.antcolonies.colony;

import static com.antcolonies.colony.Brood.WorkerPath.*;
import static com.antcolonies.colony.LineageBrood.CandidateStage.*;
import static com.antcolonies.colony.LineageBrood.Sex.*;
import static org.junit.jupiter.api.Assertions.*;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.UUID;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import org.junit.jupiter.api.Test;

class LineageBroodTest {
    private static final UUID MEMBER = UUID.fromString("a08a08a0-0015-0006-0002-000000000001");

    @Test
    void savedPathsKeepTheirOriginalOrdinalsAndMeanings() {
        assertEquals(List.of(UNDECIDED, FEMALE_FIRST, MALE_SECOND, FEMALE_OPEN,
                FEMALE_MINOR_SOLDIER, FEMALE_MAJOR_SOLDIER), List.of(Brood.WorkerPath.values()).subList(0, 6));
        assertNull(LineageBrood.sex(new Brood.Commitment(MEMBER, UNDECIDED)));
        assertNull(LineageBrood.sex(null));
        assertEquals(MALE, LineageBrood.sex(new Brood.Commitment(MEMBER, MALE_SECOND)));
        assertEquals(FEMALE, LineageBrood.sex(new Brood.Commitment(MEMBER, FEMALE_MINOR_SOLDIER)));
    }

    @Test
    void onlyViableOpenFirstStageOfTheRequiredSexCanBeCommitted() {
        var male = new Brood.Commitment(MEMBER, LINEAGE_MALE_OPEN);
        assertNull(LineageBrood.reproductiveChoice(male, VIABLE_EGG, FEMALE));
        assertNull(LineageBrood.reproductiveChoice(male, INELIGIBLE, MALE));
        var chosen = LineageBrood.reproductiveChoice(male, VIABLE_EGG, MALE);
        assertEquals(new Brood.Commitment(MEMBER, LINEAGE_MALE_REPRODUCTIVE), chosen);
        assertNull(LineageBrood.reproductiveChoice(chosen, VIABLE_FIRST_LARVA, MALE));
        var female = new Brood.Commitment(MEMBER, LINEAGE_FEMALE_OPEN);
        assertEquals(new Brood.Commitment(MEMBER, LINEAGE_FEMALE_REPRODUCTIVE),
                LineageBrood.reproductiveChoice(female, VIABLE_FIRST_LARVA, FEMALE));
        assertNull(LineageBrood.reproductiveChoice(female, INELIGIBLE, FEMALE));
        for (var legacy : List.of(UNDECIDED, FEMALE_FIRST, MALE_SECOND, FEMALE_OPEN,
                FEMALE_MINOR_SOLDIER, FEMALE_MAJOR_SOLDIER)) {
            var commitment = new Brood.Commitment(MEMBER, legacy);
            assertNull(LineageBrood.reproductiveChoice(commitment, VIABLE_EGG, FEMALE));
            assertNull(LineageBrood.reproductiveChoice(commitment, VIABLE_FIRST_LARVA, MALE));
        }
    }

    @Test
    void supportedRecordNamesDoNotLoseIdentityAcrossSaveAndCopy() {
        for (var path : List.of(LINEAGE_FEMALE_OPEN, LINEAGE_MALE_OPEN,
                LINEAGE_FEMALE_REPRODUCTIVE, LINEAGE_MALE_REPRODUCTIVE)) {
            var original = new Brood.Commitment(MEMBER, path);
            var carrier = Brood.Young.egg(37).withCommitment(original);
            CompoundTag tag = new CompoundTag();
            Brood.Commitment.save(tag, carrier.commitment());
            var restored = Brood.Commitment.load(tag.copy());
            assertEquals(original, restored);
            assertEquals(original, Brood.Young.larva(2, 21, null).withCommitment(restored).commitment());
            assertTrue(LineageBrood.isProtectedSaveName(tag.getString("workerPath")));
        }
        assertFalse(LineageBrood.isProtectedSaveName("UNDECIDED"));
        assertThrows(IllegalArgumentException.class, () -> {
            var future = new CompoundTag();
            future.putUUID("broodId", MEMBER);
            future.putString("workerPath", "LINEAGE_FUTURE");
            Brood.Commitment.load(future);
        });
    }

    @Test
    void legacyRawRowCannotFlattenFutureLineageNamesEvenWithoutAValidId() throws IOException {
        var row = new CompoundTag();
        row.putUUID("broodId", MEMBER);
        row.putBoolean("egg", true);
        row.putLong("left", 37L);
        row.putString("workerPath", "LINEAGE_FUTURE");
        var before = new ByteArrayOutputStream();
        NbtIo.write(row, new DataOutputStream(before));
        var restored = NbtIo.read(new DataInputStream(new ByteArrayInputStream(before.toByteArray())),
                NbtAccounter.unlimitedHeap());

        assertEquals(row, restored);
        assertThrows(IllegalArgumentException.class,
                () -> LineageBrood.requireInertSaveName(restored.getString("workerPath")));
        var after = new ByteArrayOutputStream();
        NbtIo.write(restored, new DataOutputStream(after));
        assertArrayEquals(before.toByteArray(), after.toByteArray());

        restored.remove("broodId");
        assertThrows(IllegalArgumentException.class,
                () -> LineageBrood.requireInertSaveName(restored.getString("workerPath")));
        restored.putString("workerPath", "LEGACY_UNKNOWN");
        assertDoesNotThrow(() -> LineageBrood.requireInertSaveName(restored.getString("workerPath")));
    }
}

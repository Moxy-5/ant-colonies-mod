package com.antcolonies.savanna.colony;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;

import com.antcolonies.colony.LineageBrood.Sex;
import com.antcolonies.savanna.colony.Phase8FlightProgress.Course;
import com.antcolonies.savanna.colony.Phase8FlightProgress.Stage;
import com.antcolonies.savanna.colony.Phase8Tandem.Member;
import com.antcolonies.savanna.colony.Phase8Tandem.Pair;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

class Phase8DepartureStateTest {
    private static final UUID NATAL = UUID.randomUUID();
    private static final UUID MEMBER = UUID.randomUUID();
    private static final UUID STARTER = UUID.randomUUID();
    private static final BlockPos MOUND = new BlockPos(100, 50, 100);
    private static final Course COURSE = new Course(MOUND, MOUND.east(8), MOUND.east(21).south(14), 65);

    @Test
    void validatesMonotonicOwnershipAndSingleSheddingAcrossEveryStage() {
        var a = Phase8FlightProgress.departure(MEMBER, NATAL, Sex.MALE, 2, 35000, 36000, COURSE, STARTER);
        assertTrue(a.advance(Stage.CRUISE, a.departedAt()).isEmpty());
        assertTrue(a.advance(Stage.GROUNDED, 36001).isEmpty());
        var b = a.advance(Stage.CRUISE, 36001).orElseThrow();
        var c = b.advance(Stage.DESCEND, 36100).orElseThrow();
        var d = c.advance(Stage.GROUNDED, 36200).orElseThrow();
        for (var row : new Phase8FlightProgress[]{a, b, c, d}) {
            assertEquals(row, Phase8FlightProgress.read(row.save(), row.changedAt()).orElseThrow());
            assertEquals(MEMBER, row.member());
            assertEquals(NATAL, row.natal());
            assertEquals(Sex.MALE, row.sex());
            assertEquals(STARTER, row.starter());
            assertEquals(36000, row.departedAt());
        }
        assertEquals(36200, d.shedAt());
        assertTrue(d.advance(Stage.ASCEND, 37000).isEmpty());
        assertTrue(d.advance(Stage.GROUNDED, 37000).isEmpty());
    }

    @Test
    void witnessedUnpairedDawnClosesGroundSearchWithoutRecreatingWings() {
        var a = Phase8FlightProgress.departure(MEMBER, NATAL, Sex.FEMALE, 2, 35000, 36000, COURSE, null);
        assertTrue(a.failGrounded(36001).isEmpty());
        var grounded = a.advance(Stage.CRUISE, 36001).orElseThrow().advance(Stage.DESCEND, 36100).orElseThrow()
                .advance(Stage.GROUNDED, 36200).orElseThrow();
        var terminal = grounded.failGrounded(47000).orElseThrow();
        assertEquals(Stage.FAILED_GROUNDED, terminal.stage());
        assertEquals(grounded.shedAt(), terminal.shedAt());
        assertEquals(terminal, Phase8FlightProgress.read(terminal.save(), 47000).orElseThrow());
        assertTrue(terminal.advance(Stage.ASCEND, 47001).isEmpty());
        assertTrue(terminal.failGrounded(47001).isEmpty());
    }

    @Test
    void futureAndContradictoryDepartureRecordsStayUnread() {
        var p = Phase8FlightProgress.departure(MEMBER, NATAL, Sex.FEMALE, 1, 35000, 36000, COURSE, null);
        assertTrue(Phase8FlightProgress.read(p.save(), 35999).isEmpty());
        for (String key : p.save().getAllKeys()) {
            var bad = p.save();
            bad.remove(key);
            var before = bad.copy();
            assertTrue(Phase8FlightProgress.read(bad, 37000).isEmpty(), key);
            assertEquals(before, bad);
        }
        var future = p.save();
        future.putInt("v", 2);
        assertTrue(Phase8FlightProgress.read(future, 37000).isEmpty());
        var femaleToken = p.save();
        femaleToken.putUUID("starter", STARTER);
        assertTrue(Phase8FlightProgress.read(femaleToken, 37000).isEmpty());
        var noLanding = p.save();
        noLanding.putString("stage", "GROUNDED");
        assertTrue(Phase8FlightProgress.read(noLanding, 37000).isEmpty());
        noLanding.putString("stage", "FUTURE");
        assertTrue(Phase8FlightProgress.read(noLanding, 37000).isEmpty());
        assertThrows(IllegalArgumentException.class, () ->
                Phase8FlightProgress.departure(MEMBER, NATAL, Sex.MALE, 1, 35000, 36000, COURSE, null));
    }

    @Test
    void geometryMustUseAuthoredSideAndRemainInsideBoundedDispersal() {
        for (BlockPos impossible : new BlockPos[]{MOUND.east(15), MOUND.east(49), MOUND.west(24), MOUND.east(24).below(13)}) {
            assertThrows(IllegalArgumentException.class, () -> new Course(MOUND, MOUND.east(8), impossible, 65));
        }
        assertThrows(IllegalArgumentException.class, () -> new Course(MOUND, MOUND.east(7), MOUND.east(20), 65));
        assertThrows(IllegalArgumentException.class, () -> new Course(MOUND, MOUND.east(8), MOUND.east(20), 64));
        assertEquals(MOUND.east(16), new Course(MOUND, MOUND.east(8), MOUND.east(16), 65).landing());
        assertEquals(MOUND.east(48), new Course(MOUND, MOUND.east(8), MOUND.east(48), 65).landing());
    }

    @Test
    void reciprocalRecordDoesNotRejectSameOriginButRejectsAliasAndForgedSeparation() {
        var f = new Member(MEMBER, NATAL, Sex.FEMALE);
        var m = new Member(UUID.randomUUID(), NATAL, Sex.MALE);
        UUID id = UUID.randomUUID();
        var together = new Pair(id, f, m, 40000, 40001, -1, MOUND);
        var apart = new Pair(id, f, m, 40000, 40200, 40001, MOUND);
        assertEquals(together, Pair.read(together.save(), 40001).orElseThrow());
        assertEquals(apart, Pair.read(apart.save(), 40200).orElseThrow());
        assertThrows(IllegalArgumentException.class, () -> new Pair(id, f, m, 40000, 40201, 40001, MOUND));
        var alias = apart.save();
        alias.putUUID("male", f.id());
        assertTrue(Pair.read(alias, 40200).isEmpty());
        assertTrue(Pair.read(apart.save(), 40199).isEmpty());
        CompoundTag unknown = apart.save();
        unknown.putBoolean("silentNewOwner", true);
        assertTrue(Pair.read(unknown, 40200).isEmpty());
        assertFalse(together.female().id().equals(together.male().id()));
    }
}

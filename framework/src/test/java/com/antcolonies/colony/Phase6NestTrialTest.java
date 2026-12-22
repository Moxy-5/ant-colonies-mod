package com.antcolonies.colony;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;

class Phase6NestTrialTest {
    private static CompoundTag colonyTag() {
        CompoundTag tag = new CompoundTag();
        tag.putString("species", "antcolonies:macrotermes");
        tag.putInt(Colony.VERSION_KEY, 1);
        return tag;
    }

    @Test
    void missingIsLegacyNotATrial() {
        CompoundTag tag = new CompoundTag();
        assertTrue(Nest.canReadPhase6(tag));
        assertFalse(Nest.hasPhase6Record(tag));
        assertNull(Phase6NestTrial.read(tag));
        assertTrue(Nest.canReadPhase6(colonyTag()));
        assertNull(Phase6NestTrial.read(colonyTag()));
    }

    @Test
    void twoLayoutsKeepTheSameSignedSeedAndDistinctIdentity() {
        for (boolean cathedral : new boolean[] { false, true }) {
            Phase6NestTrial original = new Phase6NestTrial(cathedral, Long.MIN_VALUE + 42);
            CompoundTag tag = colonyTag();
            tag.put(Nest.PHASE6_KEY, original.save());
            assertTrue(Nest.canReadPhase6(tag));
            assertTrue(Nest.hasPhase6Record(tag));
            assertEquals(original, Phase6NestTrial.read(tag));
            assertEquals(original.save(), Phase6NestTrial.read(tag).save());
        }
    }

    @Test
    void partialDigIsBoundedAndRequiresACathedralIdentity() {
        CompoundTag tag = colonyTag();
        ListTag digs = new ListTag();
        CompoundTag bite = new CompoundTag();
        bite.putLong("at", 17L);
        bite.putFloat("progress", 0.5F);
        digs.add(bite);
        tag.put("nestPhase6Dig", digs);
        assertFalse(Nest.canReadPhase6(tag));
        tag.put(Nest.PHASE6_KEY, new Phase6NestTrial(false, 42L).save());
        assertFalse(Nest.canReadPhase6(tag));
        tag.put(Nest.PHASE6_KEY, new Phase6NestTrial(true, 42L).save());
        assertTrue(Nest.canReadPhase6(tag));
        bite.putFloat("progress", Float.NaN);
        assertFalse(Nest.canReadPhase6(tag));
        bite.putFloat("progress", 2.0F);
        assertFalse(Nest.canReadPhase6(tag));
        bite.putFloat("progress", 1.0F);
        assertTrue(Nest.canReadPhase6(tag));
        digs.add(bite.copy());
        assertFalse(Nest.canReadPhase6(tag));
    }

    @Test
    void malformedOrFutureVersionCannotFallBackToOrdinaryNest() {
        CompoundTag tag = colonyTag();
        tag.putString(Nest.PHASE6_KEY, "not a record");
        assertTrue(Nest.hasPhase6Record(tag));
        assertFalse(Nest.canReadPhase6(tag));

        CompoundTag record = new Phase6NestTrial(true, 42L).save();
        tag.put(Nest.PHASE6_KEY, record);
        record.putInt("format", 2);
        assertFalse(Nest.canReadPhase6(tag));
        record.putInt("format", 1);
        record.putInt("seed", 42);
        assertFalse(Nest.canReadPhase6(tag));
        record.putLong("seed", 42L);
        record.remove("cathedral");
        assertFalse(Nest.canReadPhase6(tag));
        record.putByte("cathedral", (byte) 2);
        assertFalse(Nest.canReadPhase6(tag));
        record.putBoolean("cathedral", true);
        record.putInt("unknown", 7);
        assertFalse(Nest.canReadPhase6(tag));
        record.remove("unknown");
        assertTrue(Nest.canReadPhase6(tag));

        tag.remove(Colony.VERSION_KEY);
        assertFalse(Nest.canReadPhase6(tag));
        tag.putString(Colony.VERSION_KEY, "1");
        assertFalse(Nest.canReadPhase6(tag));
        tag.putInt(Colony.VERSION_KEY, 1);
        tag.putString("species", "antcolonies:matabele");
        assertFalse(Nest.canReadPhase6(tag));
    }
}

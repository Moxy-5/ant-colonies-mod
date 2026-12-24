package com.antcolonies.savanna.colony;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.antcolonies.savanna.block.MoundSoil;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;

/** When a chunk's mound blocks get older ({@link DryingTimes}): the waits, steps missed while away, saving. */
class DryingTimesTest {
    private static final long KEY = DryingTimes.key(3, 70, 9);

    /** The owner's bounds: 18,000 to 24,000 ticks, then 48,000 to 54,000, then 144,000 to 150,000, both ends included. */
    @Test
    void everyWaitLiesBetweenItsBounds() {
        long[][] bounds = {{18000, 24000}, {48000, 54000}, {144000, 150000}};
        RandomSource random = RandomSource.create(7);
        for (int age = 0; age < bounds.length; age++) {
            long least = Long.MAX_VALUE, most = 0;
            for (int i = 0; i < 200000; i++) {
                int wait = MoundSoil.waitTicks(age, random);
                least = Math.min(least, wait);
                most = Math.max(most, wait);
            }
            assertEquals(bounds[age][0], least);
            assertEquals(bounds[age][1], most);
        }
    }

    /** Not a tick early; looked at late, the next wait still counts from when the step was due, and only one is picked. */
    @Test
    void aStepSeenLateDoesNotPushTheNextOneBack() {
        RandomSource random = RandomSource.create(11);
        DryingTimes times = new DryingTimes();
        times.put(KEY, 0, 1000);
        assertEquals(0, times.advance(KEY, 999, random));
        assertEquals(1000, times.due(KEY));
        assertEquals(1, times.advance(KEY, 1000 + 30000, random));
        long due = times.due(KEY);
        assertTrue(due >= 1000 + 48000 && due <= 1000 + 54000, "due at " + due);
        assertEquals(1, times.advance(KEY, due - 1, random));
        assertEquals(due, times.due(KEY), "a new wait was picked with none due");
        assertEquals(2, times.advance(KEY, due, random));
    }

    /** A block nobody looked at for a long time takes every step it missed at once, and an old one has no time left. */
    @Test
    void aLongTimeAwayTakesEveryStepMissed() {
        RandomSource random = RandomSource.create(13);
        for (int i = 0; i < 1000; i++) {
            DryingTimes times = new DryingTimes();
            times.put(KEY, 0, 1000);
            assertEquals(2, times.advance(KEY, 1000 + 54000, random));
            times.put(KEY, 0, 1000);
            assertEquals(MoundSoil.OLDEST, times.advance(KEY, 1000 + 54000 + 150000, random));
            assertTrue(times.isEmpty());
        }
    }

    /** Saved and loaded the times are the same, below height 0 too, and a key names its block again. */
    @Test
    void theTimesAreSavedAndLoaded() {
        ChunkPos chunk = new ChunkPos(-3, 5);
        BlockPos low = new BlockPos(chunk.getMinBlockX() + 15, -61, chunk.getMinBlockZ());
        BlockPos high = new BlockPos(chunk.getMinBlockX(), 310, chunk.getMinBlockZ() + 15);
        DryingTimes times = new DryingTimes();
        times.put(DryingTimes.key(low), 2, 9_000_000_123L);
        times.put(DryingTimes.key(high), 0, 45);
        Tag saved = DryingTimes.CODEC.encodeStart(NbtOps.INSTANCE, times).getOrThrow();
        DryingTimes loaded = DryingTimes.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
        assertEquals(low, DryingTimes.pos(DryingTimes.key(low), chunk));
        assertEquals(high, DryingTimes.pos(DryingTimes.key(high), chunk));
        assertEquals(2, loaded.age(DryingTimes.key(low)));
        assertEquals(9_000_000_123L, loaded.due(DryingTimes.key(low)));
        assertEquals(0, loaded.age(DryingTimes.key(high)));
        assertEquals(45, loaded.next());
    }

    /** The first time due is found again when blocks are gone, and no more blocks are handed out than asked for. */
    @Test
    void theBlocksDueAreFound() {
        DryingTimes times = new DryingTimes();
        for (int y = 0; y < 50; y++) {
            times.put(DryingTimes.key(1, y, 1), 0, 100 + y);
        }
        assertEquals(20, times.dueBy(1000, 20).size());
        assertEquals(10, times.dueBy(109, 20).size());
        assertTrue(times.keepOnly(key -> key >> 8 >= 30));
        times.findNext();
        assertEquals(130, times.next());
        assertTrue(times.remove(DryingTimes.key(1, 30, 1)));
        assertEquals(-1, times.age(DryingTimes.key(1, 30, 1)));
    }
}

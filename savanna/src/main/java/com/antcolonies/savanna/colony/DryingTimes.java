package com.antcolonies.savanna.colony;

import java.util.function.LongPredicate;
import java.util.stream.LongStream;

import com.antcolonies.savanna.block.MoundSoil;
import com.mojang.serialization.Codec;

import it.unimi.dsi.fastutil.longs.Long2LongMap;
import it.unimi.dsi.fastutil.longs.Long2LongMaps;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;

/**
 * When each drying mound block of one chunk gets a step older ({@link MoundDrying}): the game time picked for its next
 * step, and the age it waits in. Saved with the chunk, so a block and its time are always written together. Knows no
 * world: only numbers.
 */
final class DryingTimes {
    /** No block waits: later than any game time. */
    static final long NEVER = Long.MAX_VALUE;
    private static final long NONE = -1;

    /** Saved as a flat list of numbers, two for each block: where it is, then its time and age. */
    static final Codec<DryingTimes> CODEC = Codec.LONG_STREAM.xmap(DryingTimes::read, DryingTimes::write);

    /** By the block's place in the chunk ({@link #key}): the time of its next step, times 4, plus its age (0 to 2). */
    private final Long2LongOpenHashMap times = new Long2LongOpenHashMap();
    /** No block is due before this (it may be too early after a block was taken away, never too late). */
    private long next = NEVER;

    DryingTimes() {
        times.defaultReturnValue(NONE);
    }

    /** A block's place within its chunk column. */
    static long key(int x, int y, int z) {
        return (long) y << 8 | (z & 15) << 4 | x & 15;
    }

    static long key(BlockPos pos) {
        return key(pos.getX(), pos.getY(), pos.getZ());
    }

    static BlockPos pos(long key, ChunkPos chunk) {
        return new BlockPos(chunk.getMinBlockX() + (int) (key & 15), (int) (key >> 8), chunk.getMinBlockZ() + (int) (key >> 4 & 15));
    }

    /** The age the block waits in, or -1 if it has no time here. */
    int age(long key) {
        long packed = times.get(key);
        return packed == NONE ? -1 : (int) (packed & 3);
    }

    /** The game time of the block's next step, or {@link #NEVER} if it has none here. */
    long due(long key) {
        long packed = times.get(key);
        return packed == NONE ? NEVER : packed >> 2;
    }

    void put(long key, int age, long due) {
        times.put(key, due << 2 | age);
        next = Math.min(next, due);
    }

    /** True if the block had a time here. */
    boolean remove(long key) {
        return times.remove(key) != NONE;
    }

    /** Drops every block this does not hold for. True if any was dropped. */
    boolean keepOnly(LongPredicate kept) {
        LongArrayList gone = new LongArrayList();
        for (Long2LongMap.Entry entry : Long2LongMaps.fastIterable(times)) {
            if (!kept.test(entry.getLongKey())) {
                gone.add(entry.getLongKey());
            }
        }
        for (int i = 0; i < gone.size(); i++) {
            times.remove(gone.getLong(i));
        }
        return !gone.isEmpty();
    }

    boolean isEmpty() {
        return times.isEmpty();
    }

    /** No block is due before this game time. */
    long next() {
        return next;
    }

    /** At most {@code most} of the blocks due by now. */
    LongArrayList dueBy(long now, int most) {
        LongArrayList due = new LongArrayList();
        for (Long2LongMap.Entry entry : Long2LongMaps.fastIterable(times)) {
            if (due.size() >= most) {
                break;
            }
            if (entry.getLongValue() >> 2 <= now) {
                due.add(entry.getLongKey());
            }
        }
        return due;
    }

    /** Looks again for the first time any block is due (after some were dealt with). */
    void findNext() {
        next = NEVER;
        for (Long2LongMap.Entry entry : Long2LongMaps.fastIterable(times)) {
            next = Math.min(next, entry.getLongValue() >> 2);
        }
    }

    /**
     * Takes a block through every step due by now and returns its age after them. A wait is picked once for each step,
     * and counts from when the step before was due, not from when it was looked at: a block whose land was not loaded for
     * a long time comes back as old as it would have been, with the rest of its wait still to go. An old block has no
     * time any more.
     */
    int advance(long key, long now, RandomSource random) {
        int age = age(key);
        long due = due(key);
        while (age < MoundSoil.OLDEST && due <= now) {
            age++;
            if (age < MoundSoil.OLDEST) {
                due += MoundSoil.waitTicks(age, random);
            }
        }
        if (age >= MoundSoil.OLDEST) {
            times.remove(key);
        } else {
            put(key, age, due);
        }
        return age;
    }

    private static DryingTimes read(LongStream saved) {
        DryingTimes read = new DryingTimes();
        long[] numbers = saved.toArray();
        for (int i = 0; i + 1 < numbers.length; i += 2) {
            read.times.put(numbers[i], numbers[i + 1]);
        }
        read.findNext();
        return read;
    }

    private LongStream write() {
        LongStream.Builder numbers = LongStream.builder();
        for (Long2LongMap.Entry entry : Long2LongMaps.fastIterable(times)) {
            numbers.add(entry.getLongKey()).add(entry.getLongValue());
        }
        return numbers.build();
    }
}

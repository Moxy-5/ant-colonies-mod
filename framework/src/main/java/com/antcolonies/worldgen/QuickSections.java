package com.antcolonies.worldgen;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.concurrent.ConcurrentHashMap;

import com.antcolonies.ColonyFrameworkMod;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.util.BitStorage;
import net.minecraft.util.Mth;
import net.minecraft.util.SimpleBitStorage;
import net.minecraft.util.ZeroBitStorage;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.HashMapPalette;
import net.minecraft.world.level.chunk.LinearPalette;
import net.minecraft.world.level.chunk.Palette;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.SingleValuePalette;

/**
 * The blocks of a chunk section made ready for saving, the same as Minecraft makes them but quicker. While a player flies
 * over new land this was a quarter of the server's tick: Minecraft writes out 4,096 numbers for every section, though most
 * sections are nothing but air, and works out each block's saved name and properties anew every time.
 *
 * <p>What is saved is exactly Minecraft's (its {@code PalettedContainer.pack} and block codec): the kinds of block in the
 * order they are first met, each once, and the numbers renumbered to match. Anything not known here (another mod's kind of
 * storage or list, more than 256 kinds in one section, a number with no block, a block that cannot be written) is left to
 * Minecraft: {@link #pack} then answers null. Hooked in by {@code mixin/QuickSectionsMixin}.
 */
public final class QuickSections {
    private static final int SIZE = 16 * 16 * 16;
    /** To compare: {@code -Dantcolonies.quickSections=off} is Minecraft's own way; {@code check} saves Minecraft's, makes both and logs every difference and the time of each. */
    private static final String MODE = System.getProperty("antcolonies.quickSections", "on");
    private static final boolean ON = !MODE.equals("off");
    private static final boolean CHECK = MODE.equals("check");

    /** Each block state as Minecraft's own codec writes it, made once. Only copies are given out: another mod may change what it finds in a chunk about to be saved. */
    private static final ConcurrentHashMap<BlockState, CompoundTag> WRITTEN = new ConcurrentHashMap<>();
    /** Sections packed here since the game started (the test sees by it that the hook is in). */
    private static volatile long packed;

    private QuickSections() {
    }

    public static long packed() {
        return packed;
    }

    /** What Minecraft's {@code codec.encodeStart(NbtOps.INSTANCE, section)} answers, or null to let Minecraft do it. */
    public static DataResult<Tag> encode(Codec<PalettedContainer<BlockState>> codec, PalettedContainer<BlockState> section) {
        if (!ON) {
            return null;
        }
        if (CHECK) {
            return Check.both(codec, section);
        }
        CompoundTag tag = pack(section);
        return tag == null ? null : DataResult.success(tag);
    }

    /** The section's blocks as they are saved, or null when this is one for Minecraft's own way. */
    public static CompoundTag pack(PalettedContainer<BlockState> section) {
        CompoundTag tag;
        section.acquire(); // (as Minecraft does: it stops the game with a report if another thread is changing the section)
        try {
            PalettedContainer.Data<BlockState> data = section.data;
            tag = pack(data.storage(), data.palette());
        } catch (RuntimeException | LinkageError e) {
            tag = null;            // (Minecraft's own way meets the same trouble and reports it as it always did)
        } finally {
            section.release();
        }
        if (tag != null) {
            packed++;              // (only a sign of life: a count lost between two threads does no harm)
        }
        return tag;
    }

    private static CompoundTag pack(BitStorage storage, Palette<BlockState> palette) {
        if (storage.getSize() != SIZE) {
            return null;
        }
        if (storage.getClass() == ZeroBitStorage.class && palette.getClass() == SingleValuePalette.class) {
            ListTag one = new ListTag();
            return add(one, palette.valueFor(0)) ? tag(one, null) : null;
        }
        int bits = storage.getBits();
        if (storage.getClass() != SimpleBitStorage.class || bits > 8
                || palette.getClass() != LinearPalette.class && palette.getClass() != HashMapPalette.class) {
            return null;
        }

        // First the kinds of block, in the order they are met. A kind listed twice (a removed mod's blocks all turn to air) counts once.
        long[] words = storage.getRaw();
        int each = 64 / bits;
        int mask = (1 << bits) - 1;
        int[] to = new int[mask + 1];
        Arrays.fill(to, -1);
        BlockState[] kinds = new BlockState[mask + 1];
        ListTag list = new ListTag();
        int count = 0;
        int left = palette.getSize();
        long before = ~words[0];
        for (int w = 0; w < words.length && left > 0; w++) {
            long word = words[w];
            if (word == before) {
                continue;
            }
            before = word;
            for (int n = Math.min(each, SIZE - w * each); n > 0; n--, word >>>= bits) {
                int from = (int) word & mask;
                if (to[from] >= 0) {
                    continue;
                }
                BlockState state = palette.valueFor(from);
                int number = 0;
                while (number < count && kinds[number] != state) {
                    number++;
                }
                if (number == count) {
                    if (!add(list, state)) {
                        return null;
                    }
                    kinds[count++] = state;
                }
                to[from] = number;
                left--;
            }
        }

        // Then the numbers, renumbered, packed as tightly as Minecraft saves them.
        int newBits = Math.max(4, Mth.ceillog2(count));
        long[] saved = renumber(words, bits, newBits, to);
        return saved == null ? null : tag(list, count == 1 ? null : saved);
    }

    /** The 4,096 numbers of {@code words} each turned into {@code to[number]}, in {@code newBits} bits; null if one has nothing to turn into. */
    private static long[] renumber(long[] words, int bits, int newBits, int[] to) {
        int each = 64 / bits;
        int newEach = 64 / newBits;
        int mask = (1 << bits) - 1;
        long[] saved = new long[(SIZE + newEach - 1) / newEach];
        int none = 0;                        // (goes below 0 with the first number that stands for no block)
        int out = 0;
        int shift = 0;
        long made = 0;
        long next = ~words[0];
        for (int w = 0; w < words.length; w++) {
            long last = next;                // (kept, never read a second time: it may have been changed since by a thread that takes no lock)
            long word = next = words[w];
            int n = Math.min(each, SIZE - w * each);
            if (bits == newBits && w > 0 && n == each && word == last) {
                saved[w] = saved[w - 1];     // (rows of one block: most of a section)
                out = w + 1;
                continue;
            }
            for (; n > 0; n--, word >>>= bits) {
                int number = to[(int) word & mask];
                none |= number;
                made |= (long) number << shift;
                shift += newBits;
                if (shift + newBits > 64) {
                    saved[out++] = made;
                    made = 0;
                    shift = 0;
                }
            }
        }
        if (shift > 0) {
            saved[out] = made;
        }
        return none < 0 ? null : saved;
    }

    private static CompoundTag tag(ListTag palette, long[] data) {
        CompoundTag tag = new CompoundTag();
        tag.put("palette", palette);
        if (data != null) {
            tag.put("data", new LongArrayTag(data));
        }
        return tag;
    }

    private static boolean add(ListTag list, BlockState state) {
        CompoundTag written = WRITTEN.get(state);
        if (written == null) {
            if (!(BlockState.CODEC.encodeStart(NbtOps.INSTANCE, state).result().orElse(null) instanceof CompoundTag tag)) {
                return false;
            }
            WRITTEN.put(state, tag);
            written = tag;
        }
        list.add(copy(written));
        return true;
    }

    /** (Not {@code CompoundTag.copy}: that one makes a smaller table, and the names would land in the file in another order than Minecraft's.) */
    private static CompoundTag copy(CompoundTag tag) {
        CompoundTag copy = new CompoundTag();
        for (String key : tag.getAllKeys()) {
            Tag value = tag.get(key);
            copy.put(key, value instanceof CompoundTag inside ? copy(inside) : value.copy());
        }
        return copy;
    }

    /** Both ways for every section saved, compared by value and byte for byte as they go into the file. */
    private static final class Check {
        private static long sections;
        private static long one;
        private static long left;
        private static long different;
        private static int most;
        private static long theirs;
        private static long ours;

        static synchronized DataResult<Tag> both(Codec<PalettedContainer<BlockState>> codec, PalettedContainer<BlockState> section) {
            boolean first = (sections & 1) == 0; // (whichever runs second finds the numbers already in the processor's memory: take turns)
            long a = System.nanoTime();
            CompoundTag quick = first ? pack(section) : null;
            long b = System.nanoTime();
            DataResult<Tag> plain = codec.encodeStart(NbtOps.INSTANCE, section);
            long c = System.nanoTime();
            if (!first) {
                quick = pack(section);
                ours += System.nanoTime() - c;
            } else {
                ours += b - a;
            }
            theirs += c - b;
            sections++;
            Tag right = plain.result().orElse(null);
            if (quick == null) {
                left++;
            } else if (!quick.equals(right) || !Arrays.equals(bytes(quick), bytes((CompoundTag) right))) {
                if (different++ < 10) {
                    ColonyFrameworkMod.LOGGER.error("[sections] different: Minecraft {} ours {}", right, quick);
                }
            }
            if (right instanceof CompoundTag tag) {
                int kinds = tag.getList("palette", Tag.TAG_COMPOUND).size();
                most = Math.max(most, kinds);
                if (kinds == 1) {
                    one++;
                }
            }
            if (sections % 10_000 == 0) {
                ColonyFrameworkMod.LOGGER.info("[sections] {} saved both ways ({} of one block, at most {} kinds), {} different, {} left to Minecraft; a section: Minecraft {} us, ours {} us",
                        sections, one, most, different, left, String.format("%.2f", theirs / 1e3 / 10_000), String.format("%.2f", ours / 1e3 / 10_000));
                theirs = 0;
                ours = 0;
            }
            return plain;
        }

        private static byte[] bytes(CompoundTag tag) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            try {
                NbtIo.write(tag, new DataOutputStream(out));
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
            return out.toByteArray();
        }
    }
}

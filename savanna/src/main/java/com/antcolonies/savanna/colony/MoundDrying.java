package com.antcolonies.savanna.colony;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Supplier;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.colony.LandReady;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.MoundPieceBlock;
import com.antcolonies.savanna.block.MoundSoil;
import com.antcolonies.savanna.block.MudCastBlock;
import com.antcolonies.savanna.block.TermiteMoundBlock;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * The one clock mound soil dries by. Every finished block of a mound (soil, tunnel, spire piece, mouth, ramp, in a
 * colony's mound or standing on its own) has a time of its own for its next step (fresh, setting, dry, old), picked once
 * between two bounds ({@link MoundSoil#waitTicks}) and counted in game time. So a block never waits longer than the
 * bound, wherever the players are, and never sets early. It takes no random ticks and no catching up by the colony:
 * nothing else makes a mound block older.
 *
 * <p>The times are saved with the block's chunk ({@link DryingTimes}). While the chunk is not loaded nothing happens and
 * nothing is loaded for it; when it comes back, the blocks take the steps they missed, each from when it was due.
 *
 * <p>When a block's wait begins and ends: a block finished, put down or given another age picks a new wait; one carved or
 * reshaped with its age kept (soil into a tunnel, a window opened) keeps the one it has; one taken away or replaced by
 * anything else loses it. A block with no time yet (new land, a world from before this clock) keeps its age and picks a
 * wait when its chunk is loaded.
 *
 * <p>Mud crust and mud casts are not part of the mound and still dry by random ticks ({@link MoundSoil#age}).
 */
public final class MoundDrying {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES,
            SavannaMod.MODID);
    /** On a chunk: when each of its drying mound blocks gets a step older. */
    private static final Supplier<AttachmentType<DryingTimes>> TIMES = ATTACHMENTS.register("mound_drying",
            () -> AttachmentType.builder(() -> new DryingTimes()).serialize(DryingTimes.CODEC).build());

    /** At most this many blocks of a world change in one tick (400 a second): a big mound back after a long time away. */
    private static final int MOST_PER_TICK = 20;
    /** A chunk on its way in or out is looked at again after this long (ticks). */
    private static final int LOOK_AGAIN_TICKS = 20;

    /** Its own dice (the world's random is the game's; the colonies' are theirs). */
    private static final RandomSource RANDOM = RandomSource.create();
    /** The loaded chunks with drying blocks, by world. Server thread only. */
    private static final Map<ServerLevel, Watch> WATCHES = new WeakHashMap<>();

    private static final class Watch {
        private final LongOpenHashSet chunks = new LongOpenHashSet();
        /** No block of these chunks is due before this game time: until then a tick costs one comparison. */
        private long next = DryingTimes.NEVER;

        private void add(ChunkPos chunk, long due) {
            chunks.add(chunk.toLong());
            next = Math.min(next, due);
        }
    }

    private MoundDrying() {
    }

    /** Whether this is a finished block of a mound that still gets older. */
    public static boolean dries(BlockState state) {
        Block block = state.getBlock();
        boolean finished = block instanceof TermiteMoundBlock ? TermiteMoundBlock.isFinished(state)
                : block instanceof MoundPieceBlock && !(block instanceof MudCastBlock);
        return finished && state.getValue(MoundSoil.AGE) < MoundSoil.OLDEST;
    }

    // ---- what the blocks tell it ----

    /** A mound block was put here or changed ({@code Block.onPlace}). */
    public static void placed(Level level, BlockPos pos, BlockState state) {
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        LevelChunk chunk = chunkAt(server, pos);
        if (chunk == null) {
            return; // (still coming in: chunkLoaded finds the block)
        }
        if (!dries(state)) {
            forget(chunk, pos);
            return;
        }
        long key = DryingTimes.key(pos);
        if (chunk.getData(TIMES).age(key) != state.getValue(MoundSoil.AGE)) {
            start(server, chunk, key, state.getValue(MoundSoil.AGE));
        }
    }

    /** A mound block gave way to something else ({@code Block.onRemove}; also called when it only changed). */
    public static void removed(Level level, BlockPos pos, BlockState now) {
        if (level instanceof ServerLevel server && !dries(now)) {
            LevelChunk chunk = chunkAt(server, pos);
            if (chunk != null) {
                forget(chunk, pos);
            }
        }
    }

    // ---- chunks and ticks ----

    /**
     * A chunk comes into the game: its times are set against the blocks that really stand in it (a time with no such
     * block is dropped, a block with no time gets one), and it is watched. Reads and writes this chunk only.
     */
    public static void chunkLoaded(ServerLevel level, ChunkAccess loaded) {
        if (!(loaded instanceof LevelChunk chunk)) {
            return;
        }
        Long2IntOpenHashMap found = new Long2IntOpenHashMap();
        LevelChunkSection[] sections = chunk.getSections();
        for (int i = 0; i < sections.length; i++) {
            LevelChunkSection section = sections[i];
            if (section.hasOnlyAir() || !section.maybeHas(MoundDrying::dries)) {
                continue; // (told by the section's list of kinds: plain ground costs almost nothing)
            }
            int y0 = SectionPos.sectionToBlockCoord(chunk.getSectionYFromSectionIndex(i));
            for (int y = 0; y < 16; y++) {
                for (int z = 0; z < 16; z++) {
                    for (int x = 0; x < 16; x++) {
                        BlockState state = section.getBlockState(x, y, z);
                        if (dries(state)) {
                            found.put(DryingTimes.key(x, y0 + y, z), (int) state.getValue(MoundSoil.AGE));
                        }
                    }
                }
            }
        }
        if (found.isEmpty() && !chunk.hasData(TIMES)) {
            return;
        }
        DryingTimes times = chunk.getData(TIMES);
        if (times.keepOnly(found::containsKey)) {
            chunk.setUnsaved(true);
        }
        long now = level.getGameTime();
        for (long key : found.keySet().toLongArray()) {
            int age = found.get(key);
            // (a time further off than any wait can be: the world's clock was set back)
            if (times.age(key) != age || times.due(key) - now > MoundSoil.mostWaitTicks(age)) {
                start(level, chunk, key, age);
            }
        }
        if (!times.isEmpty()) {
            times.findNext();
            WATCHES.computeIfAbsent(level, l -> new Watch()).add(chunk.getPos(), times.next());
        }
    }

    /** A chunk leaves the game: its times go with it. */
    public static void chunkUnloaded(ServerLevel level, ChunkPos chunk) {
        Watch watch = WATCHES.get(level);
        if (watch != null) {
            watch.chunks.remove(chunk.toLong());
        }
    }

    /** The server has stopped: nothing of this world is kept for the next one opened. */
    public static void clear() {
        WATCHES.clear();
    }

    /** Every tick, from the level's tick: the blocks due now get older. */
    public static void tick(ServerLevel level) {
        Watch watch = WATCHES.get(level);
        long now = level.getGameTime();
        if (watch == null || now < watch.next) {
            return;
        }
        watch.next = DryingTimes.NEVER;
        long next = DryingTimes.NEVER;
        int left = MOST_PER_TICK;
        for (long at : watch.chunks.toLongArray()) {
            int cx = ChunkPos.getX(at);
            int cz = ChunkPos.getZ(at);
            LevelChunk chunk = LandReady.chunk(level, cx, cz) ? level.getChunkSource().getChunkNow(cx, cz) : null;
            if (chunk == null) {
                next = Math.min(next, now + LOOK_AGAIN_TICKS); // (on its way in or out; never loaded for this)
                continue;
            }
            DryingTimes times = chunk.getData(TIMES);
            if (times.isEmpty()) {
                watch.chunks.remove(at);
                continue;
            }
            if (times.next() <= now && left > 0) {
                LongArrayList due = times.dueBy(now, left);
                left -= due.size();
                for (int i = 0; i < due.size(); i++) {
                    dry(level, chunk, times, due.getLong(i), now);
                }
                times.findNext();
            }
            next = Math.min(next, times.next()); // (some left over: still due, so on the next tick)
        }
        watch.next = Math.min(watch.next, next);
    }

    /** One block due now takes its step (or steps, after a time away). */
    private static void dry(ServerLevel level, LevelChunk chunk, DryingTimes times, long key, long now) {
        BlockPos pos = DryingTimes.pos(key, chunk.getPos());
        BlockState state = chunk.getBlockState(pos);
        chunk.setUnsaved(true);
        if (!dries(state)) {
            times.remove(key);
            return;
        }
        if (times.age(key) != state.getValue(MoundSoil.AGE)) {
            start(level, chunk, key, state.getValue(MoundSoil.AGE));
            return;
        }
        // The times first, then the block: the block's onPlace finds its new age waiting already and picks nothing.
        int age = times.advance(key, now, RANDOM);
        // Nothing beside it follows its age, so the blocks round it are not asked: that could load the chunk next door.
        level.setBlock(pos, state.setValue(MoundSoil.AGE, age), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    /** The block begins to wait in this age now. */
    private static void start(ServerLevel level, LevelChunk chunk, long key, int age) {
        long due = level.getGameTime() + MoundSoil.waitTicks(age, RANDOM);
        chunk.getData(TIMES).put(key, age, due);
        chunk.setUnsaved(true);
        WATCHES.computeIfAbsent(level, l -> new Watch()).add(chunk.getPos(), due);
    }

    private static void forget(LevelChunk chunk, BlockPos pos) {
        if (chunk.hasData(TIMES) && chunk.getData(TIMES).remove(DryingTimes.key(pos))) {
            chunk.setUnsaved(true);
        }
    }

    /** The chunk of this block if it is made and loaded, never loading it. */
    @Nullable
    private static LevelChunk chunkAt(ServerLevel level, BlockPos pos) {
        return level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
    }

    // ---- for testing ----

    /** Tests only: how long (ticks) until this block's next step, or -1 if it waits for none. */
    public static long ticksLeftForTests(ServerLevel level, BlockPos pos) {
        LevelChunk chunk = level.getChunkAt(pos);
        long due = chunk.hasData(TIMES) ? chunk.getData(TIMES).due(DryingTimes.key(pos)) : DryingTimes.NEVER;
        return due == DryingTimes.NEVER ? -1 : due - level.getGameTime();
    }

    /** Tests only: this block has waited this many ticks more; {@link #tick} finds it as after a real wait. */
    public static void waitedForTests(ServerLevel level, BlockPos pos, long ticks) {
        LevelChunk chunk = level.getChunkAt(pos);
        long key = DryingTimes.key(pos);
        DryingTimes times = chunk.getData(TIMES);
        if (times.age(key) >= 0) {
            times.put(key, times.age(key), times.due(key) - ticks);
            WATCHES.computeIfAbsent(level, l -> new Watch()).add(chunk.getPos(), times.next());
        }
    }

    /** Tests only: {@link #waitedForTests}, and the block takes the steps due by then at once. */
    public static void passForTests(ServerLevel level, BlockPos pos, long ticks) {
        waitedForTests(level, pos, ticks);
        LevelChunk chunk = level.getChunkAt(pos);
        long key = DryingTimes.key(pos);
        DryingTimes times = chunk.getData(TIMES);
        if (times.due(key) <= level.getGameTime()) {
            dry(level, chunk, times, key, level.getGameTime());
        }
    }

    /** Tests only: the block's time is lost, as for a block of new land or of a world from before this clock. */
    public static void loseForTests(ServerLevel level, BlockPos pos) {
        forget(level.getChunkAt(pos), pos);
    }
}

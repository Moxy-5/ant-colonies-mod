package com.antcolonies.savanna.bee;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.annotation.Nullable;

import com.antcolonies.colony.LandReady;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.hive.CavityHiveBlock;
import com.antcolonies.savanna.block.hive.HiveBlock;
import com.antcolonies.savanna.block.hive.HiveStage;
import com.antcolonies.savanna.block.hive.HiveWall;

import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * The hive book (the bees' plan {@code docs/plans/honey-bees-game.md}, stage 2): a saved page for every wild hive
 * ({@link Hive}), as the tree book keeps its trees. A hive put down (by its item, the command, later a swarm or new land)
 * gets a page with its stage's numbers; taken away, its page goes.
 *
 * <p>Every two seconds each hive in loaded land is worked on: its look round its land for flowers goes on a few chunks
 * (once a game day, {@link FlowerSurvey}), its numbers are lived from the last time to now ({@link HiveLife}), and its
 * block is made to show them (its stage from its comb, its wall full or thinned from its bees, parted while it is smoked,
 * {@link HiveSmoke}; stage 7 while it raises queen cups; the wall of a hive whose swarm is out left to its defence,
 * {@link HiveDefence}, and of one a calm swarm is landing on to the swarm). A swarm or a leaving that comes due on the way
 * is acted on by {@link HiveSwarming} (stage 6); a fire near it drives it out at once. Its land unloaded, nothing at all is done; loaded again, the
 * time away is caught up by the same sums in one go. The clock is the world's day clock, so a night slept through passes
 * for the hives too, and a stopped day stops them (the films).
 */
public final class HiveBook extends SavedData {
    private static final String DATA_NAME = SavannaMod.MODID + "_hives";
    /** How often the hives are worked on (ticks), and how many chunks of its look each takes a time. */
    static final int EVERY = 40, LOOK_CHUNKS = 4;

    private final Long2ObjectLinkedOpenHashMap<Hive> hives = new Long2ObjectLinkedOpenHashMap<>();
    /** Old combs left empty (abandoned) and the comb each had: homes for a later swarm (stage 6). */
    private final it.unimi.dsi.fastutil.longs.Long2IntLinkedOpenHashMap empty = new it.unimi.dsi.fastutil.longs.Long2IntLinkedOpenHashMap();
    /**
     * Hives new land has laid and the book has not taken in yet (stage 7): their upper block and the days since each was
     * founded, saved, taken in once their land is ready ({@link #takeIn}).
     */
    private final it.unimi.dsi.fastutil.longs.Long2IntLinkedOpenHashMap pending = new it.unimi.dsi.fastutil.longs.Long2IntLinkedOpenHashMap();
    /** New land's hives, written in by world making threads, taken into the book on the server thread. */
    private static final java.util.concurrent.ConcurrentLinkedQueue<Laid> LAID = new java.util.concurrent.ConcurrentLinkedQueue<>();

    private record Laid(net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension, long pos, int daysAgo) {
    }

    /** Looks round their land under way (not saved: a look cut off by a save starts again). */
    private final Map<Long, FlowerSurvey.Look> looking = new HashMap<>();

    public static HiveBook get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(HiveBook::new, HiveBook::load, null), DATA_NAME);
    }

    /** The one shared day clock at a hive (the world's day clock; a game test's own clock on the test server). */
    static long clock(ServerLevel level, BlockPos pos) {
        return com.antcolonies.colony.Colony.dayTimeAt(level, pos);
    }

    static long today(ServerLevel level, BlockPos pos) {
        return Math.floorDiv(clock(level, pos), 24000L);
    }

    @Nullable
    public Hive at(BlockPos upper) {
        return hives.get(upper.asLong());
    }

    public List<Hive> all() {
        return new ArrayList<>(hives.values());
    }

    // ---------------------------------------------------------------- a hive put down and taken away

    /**
     * A hive's upper block was put down (not a change of its own state): a page with its stage's numbers, unless it is
     * empty or raided (nothing lives in it until the later stages say so).
     */
    public static void placed(ServerLevel level, BlockPos upper, BlockState state) {
        if (!(state.getBlock() instanceof HiveBlock hive)) {
            return;
        }
        HiveStage stage = hive.stage(state);
        HiveBook book = get(level);
        book.forget(upper);
        book.takeEmpty(upper);
        if (stage == HiveStage.ABANDONED) {
            book.addEmpty(upper, HiveLife.MATURE);     // an old comb put down: a home for a swarm (drawn as a mature comb)
            return;
        }
        if (stage == HiveStage.RAIDED) {
            return;
        }
        Hive h = new Hive(upper);
        HiveLife.startAt(h, HiveLife.combOf(stage));
        if (state.getValue(HiveBlock.WALL) == HiveWall.THINNED) {
            h.bees = HiveLife.room(h) * 0.45;   // put down thinned: as few bees as its wall shows
        }
        h.time = clock(level, upper);
        h.settledAt = h.time;
        book.hives.put(upper.asLong(), h);
        book.setDirty();
    }

    /** A hive's upper block was taken away (not a change of its own state). */
    public static void removed(ServerLevel level, BlockPos upper) {
        HiveBook book = get(level);
        book.forget(upper);
        book.takeEmpty(upper);
    }

    /** The page of the hive at {@code upper}, made empty if it has none (a swarm founding a hive there, stage 6). */
    Hive page(BlockPos upper) {
        Hive h = hives.get(upper.asLong());
        if (h == null) {
            h = new Hive(upper);
            hives.put(upper.asLong(), h);
            setDirty();
        }
        return h;
    }

    // ---- the old combs left empty (stage 6)

    void addEmpty(BlockPos upper, int comb) {
        empty.put(upper.asLong(), comb);
        setDirty();
    }

    void takeEmpty(BlockPos upper) {
        if (empty.containsKey(upper.asLong())) {
            empty.remove(upper.asLong());
            setDirty();
        }
    }

    /** The comb the old empty comb at {@code upper} had (a mature comb if it is not known). */
    int emptyComb(BlockPos upper) {
        return empty.getOrDefault(upper.asLong(), HiveLife.MATURE);
    }

    /** The old empty combs it knows of (one no longer there is dropped when a swarm looks at it). */
    public List<BlockPos> emptyHomes() {
        List<BlockPos> out = new ArrayList<>();
        for (long at : empty.keySet()) {
            out.add(BlockPos.of(at));
        }
        return out;
    }

    /**
     * Its bees have left it or died out: its page goes, its comb is left empty ({@code abandoned}, an old home for a later
     * swarm), or a small hanging comb (one block) is gone.
     */
    void leaveEmpty(ServerLevel level, Hive h) {
        BlockState upper = level.getBlockState(h.pos);
        forget(h.pos);
        if (!(upper.getBlock() instanceof HiveBlock hive)) {
            return;
        }
        if (!(hive instanceof CavityHiveBlock) && h.comb <= 2) {
            HiveBlock.take(level, h.pos);
        } else {
            restate(level, h.pos, upper, hive, HiveStage.ABANDONED, HiveWall.FULL);
            addEmpty(h.pos, h.comb);
        }
    }

    void forget(BlockPos upper) {
        looking.remove(upper.asLong());
        if (hives.remove(upper.asLong()) != null) {
            setDirty();
        }
    }

    // ---------------------------------------------------------------- new land's hives (stage 7)

    /**
     * New land laid a hive with its upper block at {@code upper}, founded {@code daysAgo} days before (any thread,
     * {@code worldgen/WildHives}): the book takes it in on the server thread, once its land is ready.
     */
    public static void laid(ServerLevel level, BlockPos upper, int daysAgo) {
        LAID.add(new Laid(level.dimension(), upper.asLong(), daysAgo));
    }

    /**
     * A hive's page (or its place on the list of empty combs) dropped, its block left standing: a hive put into loaded land
     * as new land lays it, with no page yet (the {@code hive wild} command, the tests), to be taken in by {@link #takeIn}.
     */
    public void unbook(BlockPos upper) {
        forget(upper);
        takeEmpty(upper);
    }

    /** The hives new land laid that wait for their land (the tests). */
    public int pendingCount() {
        return pending.size();
    }

    /**
     * A world is closing, after its last save (review R15-2, as {@code NewLandMounds.closing}): the hives laid since the
     * last look (the world stops ticking when the pause menu opens, while land already asked for goes on being made) go
     * onto the saved list, or they would hang there without a page for good.
     */
    public static void closing(ServerLevel level) {
        if (get(level).takeLaid(level)) {
            level.getDataStorage().save();
        }
    }

    /** The server has stopped: nothing laid is kept for the next world opened. */
    public static void forgetAll() {
        LAID.clear();
    }

    /** This world's new hives from the world making threads into the saved waiting list; whether there were any. */
    private boolean takeLaid(ServerLevel level) {
        boolean any = false;
        for (java.util.Iterator<Laid> it = LAID.iterator(); it.hasNext(); ) {
            Laid l = it.next();
            if (l.dimension() == level.dimension()) {
                pending.put(l.pos(), l.daysAgo());
                it.remove();
                setDirty();
                any = true;
            }
        }
        return any;
    }

    /**
     * Whether the land round a hive (or a spot for one) is made now: every chunk within {@link HiveSwarming#FIRE} blocks
     * of it. The bees' one land check (stage 7), for everything that reads or changes a hive's blocks: a block changed
     * there updates its neighbours and the fire check reads 6 round, and asked of the hive's own chunk only, either
     * reached into a chunk still being made and froze the server till it was (1.6 and 5.4 s on the flight run over new
     * land). Never waits: what is not made yet is asked again on a later turn.
     */
    public static boolean landReady(net.minecraft.world.level.LevelReader level, BlockPos pos) {
        return LandReady.round(level, pos, HiveSwarming.FIRE);
    }

    /** Each waiting hive whose land is ready taken in. */
    private void takeInReady(ServerLevel level) {
        if (pending.isEmpty()) {
            return;
        }
        for (long at : pending.keySet().toLongArray()) {
            BlockPos pos = BlockPos.of(at);
            if (landReady(level, pos)) {
                int days = pending.remove(at);
                setDirty();
                takeIn(level, pos, days);
            }
        }
    }

    /**
     * A hive new land laid at {@code upper} taken into the book: an old empty comb onto the list of empty combs; a living
     * hive gets its page (its stage's numbers, {@link HiveLife#startAt}), founded {@code daysAgo} days before, unless a
     * living hive is within {@link HiveHomes#SPACING} blocks: then it is taken away again (two hives' chases never
     * overlap, as stage 6 keeps them; left as empty combs they came to more than the living hives, the plan's balance), a
     * hollow leaving its tree hole empty. Public for the tests.
     */
    public static void takeIn(ServerLevel level, BlockPos upper, int daysAgo) {
        takeIn(level, upper, daysAgo, HiveHomes.SPACING);
    }

    /** {@link #takeIn} with its own spacing (the tests, inside an arena). */
    public static void takeIn(ServerLevel level, BlockPos upper, int daysAgo, int spacing) {
        BlockState state = level.getBlockState(upper);
        HiveBook book = get(level);
        if (!(state.getBlock() instanceof HiveBlock hive) || !HiveBlock.upper(state) || book.at(upper) != null) {
            return;
        }
        HiveStage stage = hive.stage(state);
        if (stage != HiveStage.ABANDONED && stage != HiveStage.RAIDED && !HiveHomes.spaced(book, upper, spacing)) {
            if (hive instanceof CavityHiveBlock) {
                // a hollow is a tree hole with combs in it: taken away, the hole is left empty (the tree holes' step 4; it
                // left two blocks of air in the trunk)
                com.antcolonies.savanna.tree.TreeHoles.put(level, upper, state.getValue(HiveBlock.FACING));
            } else {
                HiveBlock.take(level, upper);
            }
            com.antcolonies.savanna.worldgen.WildHives.count(com.antcolonies.savanna.worldgen.WildHives.Count.TOO_NEAR);
            return;
        }
        if (stage != HiveStage.ABANDONED && stage != HiveStage.RAIDED) {
            com.antcolonies.savanna.worldgen.WildHives.count(com.antcolonies.savanna.worldgen.WildHives.Count.LIVING_TAKEN_IN);
        }
        placed(level, upper, level.getBlockState(upper));
        Hive h = book.at(upper);
        if (h != null) {
            h.settledAt = h.time - daysAgo * 24000L;
            book.setDirty();
        }
    }

    // ---------------------------------------------------------------- the server's clock

    public static void tick(ServerLevel level) {
        if (level.getGameTime() % EVERY != 13) {
            return;
        }
        HiveBook book = get(level);
        book.takeLaid(level);
        book.takeInReady(level);
        if (book.hives.isEmpty()) {
            return;
        }
        for (Hive h : book.all()) {
            if (landReady(level, h.pos)) {      // (not yet: its clock catches up when it is)
                book.work(level, h);
            }
        }
    }

    /** One hive's turn: its block still there, its look goes on, its numbers lived to now, its block made to show them. */
    void work(ServerLevel level, Hive h) {
        BlockState state = level.getBlockState(h.pos);
        if (!(state.getBlock() instanceof HiveBlock) || !HiveBlock.upper(state)) {
            forget(h.pos);
            return;
        }
        long now = clock(level, h.pos);
        if (now < h.time) {
            h.clockBack(now);
            setDirty();
        }
        if (h.bivouac) {
            // a swarm's cluster: it lives on what it carries, looks for nothing, and sets off the next morning (stage 6)
            h.time = now;
            if (now >= h.leaveAt) {
                boolean seen = HiveSwarming.watched(level, h.pos);
                if (!seen || HiveSwarming.flyingWeather(level, h.pos)) {
                    HiveSwarming.go(level, h, HiveSwarming.Why.CLUSTER, seen);
                    return;
                }
            }
            show(level, h);
            return;
        }
        if (HiveSwarming.fireNear(level, h.pos)) {
            HiveSwarming.go(level, h, HiveSwarming.Why.LEAVE, HiveSwarming.watched(level, h.pos));   // a fire: out at once
            return;
        }
        look(level, h, LOOK_CHUNKS);
        if (h.flowers >= 0) {
            // (with a still clock nothing is lived, but what has come due, a robbed hive's leaving, still goes)
            if (!liveFor(level, h, (now - h.time) / 24000.0, true)) {
                return;
            }
            setDirty();
        }
        if (at(h.pos) == h) {
            show(level, h);
        }
    }

    /**
     * Lives a hive {@code days} days, acting on each swarm or leaving that comes due on the way (stage 6): seen by a player
     * ({@code mayFly}), it waits for the hours a swarm flies (and its angry bees home) and goes out as a real swarm, the rest lived on its next turns;
     * unseen, it is done by the sums and the rest lived on. False when its page is gone (it left).
     */
    private boolean liveFor(ServerLevel level, Hive h, double days, boolean mayFly) {
        com.antcolonies.season.Seasons.Season season = com.antcolonies.season.Seasons.now(level, h.pos);
        for (int guard = 0; guard < 64; guard++) {
            double left = HiveLife.live(h, days, h.flowers, combCap(level, h, level.getBlockState(h.pos)), season);
            if (left <= 0) {
                return at(h.pos) == h;
            }
            HiveSwarming.Why why = HiveLife.due(h, h.flowers, season) == HiveLife.Due.SWARM ? HiveSwarming.Why.SWARM : HiveSwarming.Why.LEAVE;
            if (mayFly && HiveSwarming.watched(level, h.pos)) {
                // (an angry hive's bees are out: it waits till they are home, or they were seen twice, review R20-55)
                if (HiveSwarming.flyingWeather(level, h.pos) && !HiveDefence.holdsWall(level, h.pos)) {
                    HiveSwarming.go(level, h, why, true);
                }
                return at(h.pos) == h;
            }
            HiveSwarming.go(level, h, why, false);
            if (at(h.pos) != h) {
                return false;
            }
            days = left;
        }
        return at(h.pos) == h;
    }

    /** Its look round its land goes on by up to {@code chunks} chunks, once a game day (or until its first is done). */
    void look(ServerLevel level, Hive h, int chunks) {
        long today = today(level, h.pos);
        FlowerSurvey.Look look = looking.get(h.pos.asLong());
        if (look == null) {
            if (h.lookedDay >= today && h.flowers >= 0) {
                return;
            }
            look = FlowerSurvey.start(h.pos, FlowerSurvey.REACH);
            looking.put(h.pos.asLong(), look);
        }
        if (FlowerSurvey.step(level, look, chunks)) {
            looking.remove(h.pos.asLong());
            boolean first = h.flowers < 0;
            if (!look.enough() && !first) {
                // Much of its land was not loaded (the player flying past): that is no land without flowers. It keeps its
                // number and looks again. (Before, all the days away were lived on the part seen, and the hive starved
                // among flowers, review R15-5.)
                return;
            }
            h.flowers = look.points();
            h.spots.clear();
            h.spots.addAll(look.spots());
            h.water = look.water();
            h.lookedDay = look.enough() ? today : today - 1;
            if (first) {
                h.time = clock(level, h.pos);    // it lives from its first look on (the time before it had no flowers to go on)
            }
            setDirty();
        }
    }

    /** The most comb it can build: a hanging comb needs the block under it free (or its own) to grow past stage 2. */
    static int combCap(ServerLevel level, Hive h, BlockState upper) {
        if (upper.getBlock() instanceof CavityHiveBlock || h.comb >= 3) {
            return HiveLife.MATURE;
        }
        BlockState below = level.getBlockState(h.pos.below());
        return below.canBeReplaced() || below.getBlock() == upper.getBlock() ? HiveLife.MATURE : 2;
    }

    /**
     * Its block made to show its numbers, both halves changed in place: its stage from its comb (a hanging hive taking
     * the block under it from stage 3), its wall full or thinned. Died out, it is left empty, or a small hanging comb
     * (one block) is gone, and its page goes.
     */
    public void show(ServerLevel level, Hive h) {
        BlockState upper = level.getBlockState(h.pos);
        if (!(upper.getBlock() instanceof HiveBlock hive)) {
            return;
        }
        boolean hollow = hive instanceof CavityHiveBlock;
        HiveStage now = hive.stage(upper);
        if (HiveLife.diedOut(h)) {
            leaveEmpty(level, h);
            return;
        }
        // queen cups on a mature comb (stage 6): stage 7 till it swarms
        HiveStage stage = h.cupsSince != Long.MIN_VALUE && h.comb == HiveLife.MATURE ? HiveStage.STAGE_7 : HiveLife.stageFor(h.comb, hollow);
        // the wall of a hive whose swarm is out stays as its eruption set it (stage 4); smoked, it is parted (stage 5);
        // else full or thinned by its bees (a wall parted by smoke now gone judged afresh)
        HiveWall was = upper.getValue(HiveBlock.WALL);
        HiveWall wall = HiveDefence.holdsWall(level, h.pos) || h.landing ? was
                : HiveSmoke.smoked(level, h.pos) ? HiveWall.PARTED
                : HiveLife.wallFor(h, was == HiveWall.PARTED ? HiveWall.FULL : was);
        if (stage != now || wall != upper.getValue(HiveBlock.WALL)) {
            restate(level, h.pos, upper, hive, stage, wall);
        }
    }

    /** Both halves of a hive set to a stage and wall in place (the upper first: a growing hanging comb's lower hangs from it). */
    static void restate(ServerLevel level, BlockPos pos, BlockState upper, HiveBlock hive, HiveStage stage, HiveWall wall) {
        BlockState top = upper.setValue(hive.stageProperty(), stage).setValue(HiveBlock.WALL, wall);
        level.setBlock(pos, top, Block.UPDATE_ALL);
        if (hive.twoBlocks(top)) {
            level.setBlock(pos.below(), top.setValue(HiveBlock.HALF, DoubleBlockHalf.LOWER), Block.UPDATE_ALL);
        }
    }

    // ---------------------------------------------------------------- the command's and the tests' ways

    /**
     * Lives a hive {@code days} days at once (the command, the tests): its first look done now if it has none, then the
     * same sums as time away, then its block made to show them.
     */
    public void days(ServerLevel level, Hive h, double days) {
        if (h.bivouac) {
            h.leaveAt -= Math.round(days * 24000);      // a cluster: its morning that much nearer
            setDirty();
            return;
        }
        if (h.flowers < 0) {
            look(level, h, Integer.MAX_VALUE);
        }
        // lived ahead of the world's clock by the sums (a swarm or a leaving on the way done unseen), then put back in step
        long start = h.time;
        boolean kept = liveFor(level, h, days, false);
        setDirty();
        if (kept) {
            h.shift(start - h.time);
            show(level, h);
        }
    }

    /** A whole look round its land now (the command, the tests). */
    public void lookNow(ServerLevel level, Hive h) {
        looking.remove(h.pos.asLong());
        h.lookedDay = Long.MIN_VALUE;
        look(level, h, Integer.MAX_VALUE);
    }

    // ---------------------------------------------------------------- saving

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Hive h : hives.values()) {
            list.add(h.save());
        }
        tag.put("hives", list);
        long[] olds = new long[empty.size() * 2];
        int i = 0;
        for (var e : empty.long2IntEntrySet()) {
            olds[i++] = e.getLongKey();
            olds[i++] = e.getIntValue();
        }
        tag.putLongArray("empty", olds);
        long[] waiting = new long[pending.size() * 2];
        i = 0;
        for (var e : pending.long2IntEntrySet()) {
            waiting[i++] = e.getLongKey();
            waiting[i++] = e.getIntValue();
        }
        tag.putLongArray("pending", waiting);
        return tag;
    }

    private static HiveBook load(CompoundTag tag, HolderLookup.Provider registries) {
        HiveBook book = new HiveBook();
        for (Tag t : tag.getList("hives", Tag.TAG_COMPOUND)) {
            Hive h = Hive.load((CompoundTag) t);
            book.hives.put(h.pos.asLong(), h);
        }
        long[] olds = tag.getLongArray("empty");
        for (int i = 0; i + 1 < olds.length; i += 2) {
            book.empty.put(olds[i], (int) olds[i + 1]);
        }
        long[] waiting = tag.getLongArray("pending");
        for (int i = 0; i + 1 < waiting.length; i += 2) {
            book.pending.put(waiting[i], (int) waiting[i + 1]);
        }
        return book;
    }
}

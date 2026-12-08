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
 * {@link HiveSmoke}; the stages 7 and raided are left to the later stages, and the wall of a hive whose swarm is out to its
 * defence, {@link HiveDefence}). Its land unloaded, nothing at all is done; loaded again, the
 * time away is caught up by the same sums in one go. The clock is the world's day clock, so a night slept through passes
 * for the hives too, and a stopped day stops them (the films).
 */
public final class HiveBook extends SavedData {
    private static final String DATA_NAME = SavannaMod.MODID + "_hives";
    /** How often the hives are worked on (ticks), and how many chunks of its look each takes a time. */
    static final int EVERY = 40, LOOK_CHUNKS = 4;

    private final Long2ObjectLinkedOpenHashMap<Hive> hives = new Long2ObjectLinkedOpenHashMap<>();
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
        if (stage == HiveStage.ABANDONED || stage == HiveStage.RAIDED) {
            return;
        }
        Hive h = new Hive(upper);
        HiveLife.startAt(h, HiveLife.combOf(stage));
        if (state.getValue(HiveBlock.WALL) == HiveWall.THINNED) {
            h.bees = HiveLife.room(h) * 0.45;   // put down thinned: as few bees as its wall shows
        }
        h.time = clock(level, upper);
        book.hives.put(upper.asLong(), h);
        book.setDirty();
    }

    /** A hive's upper block was taken away (not a change of its own state). */
    public static void removed(ServerLevel level, BlockPos upper) {
        get(level).forget(upper);
    }

    private void forget(BlockPos upper) {
        looking.remove(upper.asLong());
        if (hives.remove(upper.asLong()) != null) {
            setDirty();
        }
    }

    // ---------------------------------------------------------------- the server's clock

    public static void tick(ServerLevel level) {
        if (level.getGameTime() % EVERY != 13) {
            return;
        }
        HiveBook book = get(level);
        if (book.hives.isEmpty()) {
            return;
        }
        for (Hive h : book.all()) {
            if (LandReady.at(level, h.pos)) {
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
        look(level, h, LOOK_CHUNKS);
        long now = clock(level, h.pos);
        if (now < h.time) {
            h.time = now;        // the clock was set back
        }
        if (h.flowers >= 0 && now > h.time) {
            HiveLife.live(h, (now - h.time) / 24000.0, h.flowers, combCap(level, h, state));
            h.time = now;
            setDirty();
        }
        show(level, h);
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
            h.flowers = look.points();
            h.spots.clear();
            h.spots.addAll(look.spots());
            h.water = look.water();
            h.lookedDay = today;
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
            forget(h.pos);
            if (!hollow && h.comb <= 2) {
                HiveBlock.take(level, h.pos);
            } else {
                restate(level, h.pos, upper, hive, HiveStage.ABANDONED, HiveWall.FULL);
            }
            return;
        }
        HiveStage stage = now == HiveStage.STAGE_7 && h.comb == HiveLife.MATURE ? now : HiveLife.stageFor(h.comb, hollow);
        // the wall of a hive whose swarm is out stays as its eruption set it (stage 4); smoked, it is parted (stage 5);
        // else full or thinned by its bees (a wall parted by smoke now gone judged afresh)
        HiveWall was = upper.getValue(HiveBlock.WALL);
        HiveWall wall = HiveDefence.holdsWall(level, h.pos) ? was
                : HiveSmoke.smoked(level, h.pos) ? HiveWall.PARTED
                : HiveLife.wallFor(h, was == HiveWall.PARTED ? HiveWall.FULL : was);
        if (stage != now || wall != upper.getValue(HiveBlock.WALL)) {
            restate(level, h.pos, upper, hive, stage, wall);
        }
    }

    /** Both halves of a hive set to a stage and wall in place (the upper first: a growing hanging comb's lower hangs from it). */
    private static void restate(ServerLevel level, BlockPos pos, BlockState upper, HiveBlock hive, HiveStage stage, HiveWall wall) {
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
        if (h.flowers < 0) {
            look(level, h, Integer.MAX_VALUE);
        }
        BlockState state = level.getBlockState(h.pos);
        HiveLife.live(h, days, h.flowers, combCap(level, h, state));
        setDirty();
        show(level, h);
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
        return tag;
    }

    private static HiveBook load(CompoundTag tag, HolderLookup.Provider registries) {
        HiveBook book = new HiveBook();
        for (Tag t : tag.getList("hives", Tag.TAG_COMPOUND)) {
            Hive h = Hive.load((CompoundTag) t);
            book.hives.put(h.pos.asLong(), h);
        }
        return book;
    }
}

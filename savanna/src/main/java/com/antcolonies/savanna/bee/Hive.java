package com.antcolonies.savanna.bee;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;

/**
 * One wild hive's page in the hive book ({@link HiveBook}; the bees' plan {@code docs/plans/honey-bees-game.md}, stage
 * 2): the numbers its life is worked on ({@link HiveLife}) and what it last found round its land ({@link FlowerSurvey}).
 * Its block (kind, facing, stage, wall) is in the world; the page says what the block should show.
 */
public final class Hive {
    /** The hive's upper block. */
    public final BlockPos pos;
    /** Workers (with their brood): about 4,000 in a new swarm, 12,000 in a mature hive (my picks, inspired by the real bee). */
    public double bees;
    /** Honey stored, in kg. */
    public double honey;
    /** Comb built: 0, a cluster with none yet, to 6, a mature hive ({@link HiveLife#ROOM}). */
    public int comb;
    /** How much of the next stage's comb is built (0 to 1). */
    public double building;
    /** Flower points within its reach at its last look ({@link FlowerSurvey}); -1 before its first look. */
    public int flowers = -1;
    /** The nearest plants in flower at its last look (the real bees fly to them, the plan's stage 3). */
    public final List<BlockPos> spots = new ArrayList<>();
    /** The nearest open water with a bank at its last look (a water carrier drinks there, stage 3), or null. */
    @javax.annotation.Nullable
    public BlockPos water;
    /** The day of its last look round its land. */
    public long lookedDay = Long.MIN_VALUE;
    /** The world's day clock when its numbers were last worked (time away is caught up from here). */
    public long time;
    /**
     * Honey taken from it by a player (stage 5, {@link HiveHarvest}): every cut of comb, bottle filled and breaking into
     * its hollow counts one. Stage 6 reads them (a hive robbed too often goes hungry and leaves).
     */
    public int cuts;
    /** The day clock at its last take ({@link #cuts}), or {@link Long#MIN_VALUE} if never. */
    public long lastCut = Long.MIN_VALUE;
    /**
     * How robbed it feels (stage 6): each take adds one, a day takes one off ({@link HiveLife}); at
     * {@link HiveLife#ROBBED} it leaves.
     */
    public double robbed;
    /** The day clock when it was founded or last swarmed (stage 6: it swarms again {@link HiveLife#SWARM_GAP} days on). */
    public long settledAt = Long.MIN_VALUE;
    /** The day clock its queen cups were started ({@code stage_7}), or {@link Long#MIN_VALUE} for none. */
    public long cupsSince = Long.MIN_VALUE;
    /** How many times it has swarmed (each time a new queen took over). */
    public int swarms;
    /**
     * A swarm's cluster hanging on its way to a new home (stage 6, Neon's bivouac, {@code stage_0}): it does not forage,
     * build or look round, and leaves at {@link #leaveAt}.
     */
    public boolean bivouac;
    /** A cluster's morning to leave (the day clock). */
    public long leaveAt;
    /** Its swarm landing on it now (not saved: its wall stays as the landing set it). */
    public transient boolean landing;

    public Hive(BlockPos pos) {
        this.pos = pos.immutable();
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putLong("pos", pos.asLong());
        tag.putDouble("bees", bees);
        tag.putDouble("honey", honey);
        tag.putInt("comb", comb);
        tag.putDouble("building", building);
        tag.putInt("flowers", flowers);
        long[] at = new long[spots.size()];
        for (int i = 0; i < at.length; i++) {
            at[i] = spots.get(i).asLong();
        }
        tag.putLongArray("spots", at);
        if (water != null) {
            tag.putLong("water", water.asLong());
        }
        tag.putLong("looked", lookedDay);
        tag.putLong("time", time);
        tag.putInt("cuts", cuts);
        tag.putLong("last_cut", lastCut);
        tag.putDouble("robbed", robbed);
        tag.putLong("settled", settledAt);
        tag.putLong("cups", cupsSince);
        tag.putInt("swarms", swarms);
        tag.putBoolean("bivouac", bivouac);
        tag.putLong("leave_at", leaveAt);
        return tag;
    }

    public static Hive load(CompoundTag tag) {
        Hive h = new Hive(BlockPos.of(tag.getLong("pos")));
        h.bees = tag.getDouble("bees");
        h.honey = tag.getDouble("honey");
        h.comb = tag.getInt("comb");
        h.building = tag.getDouble("building");
        h.flowers = tag.getInt("flowers");
        for (long at : tag.getLongArray("spots")) {
            h.spots.add(BlockPos.of(at));
        }
        h.water = tag.contains("water") ? BlockPos.of(tag.getLong("water")) : null;
        h.lookedDay = tag.getLong("looked");
        h.time = tag.getLong("time");
        h.cuts = tag.getInt("cuts");
        h.lastCut = tag.contains("last_cut") ? tag.getLong("last_cut") : Long.MIN_VALUE;
        h.robbed = tag.getDouble("robbed");
        h.settledAt = tag.contains("settled") ? tag.getLong("settled") : h.time;    // a page from before stage 6: from now
        h.cupsSince = tag.contains("cups") ? tag.getLong("cups") : Long.MIN_VALUE;
        h.swarms = tag.getInt("swarms");
        h.bivouac = tag.getBoolean("bivouac");
        h.leaveAt = tag.getLong("leave_at");
        return h;
    }

    /** Every clock on its page moved by {@code ticks} (a hive lived ahead of the world's clock, then put back in step). */
    public void shift(long ticks) {
        time += ticks;
        settledAt = settledAt == Long.MIN_VALUE ? settledAt : settledAt + ticks;
        cupsSince = cupsSince == Long.MIN_VALUE ? cupsSince : cupsSince + ticks;
        lastCut = lastCut == Long.MIN_VALUE ? lastCut : lastCut + ticks;
    }

    /**
     * The day clock was set back to {@code now} ({@code /time set day}): its whole page goes back with it. With only its
     * {@link #time} put back, its other clocks stood in the future and it neither looked round, swarmed nor left for as
     * many days as the world had run (review R15-1).
     */
    void clockBack(long now) {
        long by = now - time;
        shift(by);
        leaveAt += by;
        lookedDay = lookedDay == Long.MIN_VALUE ? lookedDay : lookedDay + Math.floorDiv(by, 24000L);
    }
}

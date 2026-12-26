package com.antcolonies.savanna.driver.trail;

import com.antcolonies.colony.LandReady;
import com.antcolonies.nav.AntPathFinder;
import com.antcolonies.nav.LevelCellMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * One trail of smell on the ground ({@code docs/plans/driver-ants-behaviour.md}, step 1). Nobody plans it: every ant that
 * walks it leaves a little smell in each block she comes through, it fades by itself, and it is gone where the ground is
 * gone or something stands on it. The ants read two things from it: how strong it smells, and which way is home
 * ({@link Mark#far}, the blocks to walk from there to where they come from, along the smell only).
 */
public final class SmellTrail {
    /** Half of the smell is gone after this long (ticks), and under this much of it no ant finds it any more (my picks). */
    static final int HALVES = 800;
    static final float FAINT = 0.1F;
    /** What more than this lies on is a road that many walk: it lasts so many times as long, till no more than this is left of it (my picks). */
    static final float ROAD = 4.0F;
    static final int LASTS = 3;
    /**
     * One ant leaves 1; it never smells stronger than this (my pick). High enough that of two ways the busier one goes on
     * smelling stronger; the busiest road is gone some thirteen minutes after the last ant.
     */
    static final float STRONGEST = 100.0F;
    /** How often the ground under it is looked at and the ways home are counted anew (ticks). */
    private static final int LOOKS = 20;
    /** Where an ant walked so lately (ticks) there is ground: it need not be looked at. */
    private static final int WALKED = 100;
    /** The front is what lies within this of its farthest end (blocks). A way that does not lead there is a dead end, and its smell counts for so little at a fork (my picks). */
    static final double FRONT = 12.0;
    private static final double DEAD_END = 0.02;
    /** {@link Mark#far} of a piece that is cut off from home. */
    static final int CUT_OFF = Integer.MAX_VALUE;

    private static final class Mark {
        float smell;
        long at;
        int far = CUT_OFF;
        /** How far from home one gets who walks outward from here (blocks, as the crow flies). */
        double leads;

        Mark(float smell, long at) {
            this.smell = smell;
            this.at = at;
        }

        float now(long now) {
            double halves = Math.max(0, now - at) / (double) HALVES;
            if (smell > ROAD) {
                double asRoad = LASTS * Math.log(smell / ROAD) / Math.log(2.0);
                return halves < asRoad ? smell * (float) Math.pow(0.5, halves / LASTS) : ROAD * (float) Math.pow(0.5, halves - asRoad);
            }
            return smell * (float) Math.pow(0.5, halves);
        }
    }

    public final UUID id;
    private final BlockPos home;
    private final Long2ObjectOpenHashMap<Mark> marks = new Long2ObjectOpenHashMap<>();
    private long lookedAt = Long.MIN_VALUE / 2;
    private boolean changed = true;
    /** Which way it goes as a whole (radians, 0 is east, a quarter turn on is south); NaN: wherever its ants take it. */
    private double heading = Double.NaN;
    /** How far from home it smells, as the crow flies (blocks). */
    private double front;

    SmellTrail(UUID id, BlockPos home) {
        this.id = id;
        this.home = home.immutable();
    }

    public BlockPos home() {
        return home;
    }

    public double heading() {
        return heading;
    }

    /** From now on it goes this way as a whole (radians, see {@link #heading}). */
    public void setHeading(double heading) {
        this.heading = heading;
    }

    /** How far its farthest end is from home, as the crow flies (blocks). */
    public double front() {
        return front;
    }

    /** How far that is from home, as the crow flies and not counting the height (blocks). */
    double from(BlockPos at) {
        return Math.hypot(at.getX() - home.getX(), at.getZ() - home.getZ());
    }

    /** How far beside the straight line that leaves home on its heading that lies (blocks, to one side less than 0). */
    double beside(BlockPos at, double heading) {
        return (at.getZ() - home.getZ()) * Math.cos(heading) - (at.getX() - home.getX()) * Math.sin(heading);
    }

    /** An ant is in this block: it smells a little more of them. */
    void lay(BlockPos cell, long now) {
        Mark mark = marks.get(cell.asLong());
        if (mark == null) {
            mark = new Mark(1.0F, now);
            marks.put(cell.asLong(), mark);
            changed = true;
        } else {
            mark.smell = Math.min(STRONGEST, mark.now(now) + 1.0F);
            mark.at = now;
        }
        if (mark.far == CUT_OFF) {
            for (BlockPos next : beside(cell)) {
                int far = far(next);
                if (far != CUT_OFF) {
                    mark.far = Math.min(mark.far, far + 1); // (good enough till the next look counts them all)
                    mark.leads = from(cell);
                    changed = true;
                }
            }
        }
    }

    /** An ant comes back through this block from where it led nowhere: half of the smell is gone, so fewer take that way. */
    void spoil(BlockPos cell, long now) {
        Mark mark = marks.get(cell.asLong());
        if (mark != null) {
            mark.smell = mark.now(now) * 0.5F;
            mark.at = now;
        }
    }

    /** Nothing smells here any more (home itself always does). */
    void clear(BlockPos cell) {
        if (!cell.equals(home) && marks.remove(cell.asLong()) != null) {
            changed = true;
        }
    }

    public boolean smellsAt(BlockPos cell) {
        return marks.containsKey(cell.asLong());
    }

    /** Blocks to walk home from here along the smell; {@link #CUT_OFF} if there is none here, or none that leads home. */
    public int far(BlockPos cell) {
        Mark mark = marks.get(cell.asLong());
        return mark == null ? CUT_OFF : mark.far;
    }

    /** The blocks from home to its farthest end, and how many smell at all (for tests and the command). */
    public int longest() {
        return marks.values().stream().mapToInt(mark -> mark.far).filter(far -> far != CUT_OFF).max().orElse(0);
    }

    public int size() {
        return marks.size();
    }

    /** Once a second at most: what has faded or lost its ground goes, and the ways home are counted anew. */
    void look(ServerLevel level, long now) {
        if (now - lookedAt < LOOKS && now >= lookedAt) {
            return;
        }
        lookedAt = now;
        LevelCellMap map = new LevelCellMap(level);
        changed |= marks.long2ObjectEntrySet().removeIf(entry -> {
            BlockPos cell = BlockPos.of(entry.getLongKey());
            return entry.getValue().now(now) < FAINT || now - entry.getValue().at > WALKED && LandReady.at(level, cell) && AntPathFinder.footholdsIn(map, cell).isEmpty();
        });
        if (changed) {
            count();
        }
    }

    /** How far each block of it is from home, counted outward from there. */
    private void count() {
        changed = false;
        front = 0.0;
        marks.values().forEach(mark -> mark.far = CUT_OFF);
        ArrayDeque<BlockPos> open = new ArrayDeque<>();
        List<BlockPos> outward = new ArrayList<>();
        Mark first = marks.computeIfAbsent(home.asLong(), key -> new Mark(1.0F, lookedAt)); // (home itself never fades)
        first.far = 0;
        open.add(home);
        while (!open.isEmpty()) {
            BlockPos cell = open.poll();
            int far = marks.get(cell.asLong()).far;
            outward.add(cell);
            for (BlockPos next : beside(cell)) {
                Mark mark = marks.get(next.asLong());
                if (mark != null && mark.far == CUT_OFF) {
                    mark.far = far + 1;
                    open.add(next);
                }
            }
        }
        for (int i = outward.size() - 1; i >= 0; i--) { // (from the far ends home)
            Mark mark = marks.get(outward.get(i).asLong());
            mark.leads = from(outward.get(i));
            for (BlockPos next : beside(outward.get(i))) {
                Mark on = marks.get(next.asLong());
                if (on != null && on.far == mark.far + 1) {
                    mark.leads = Math.max(mark.leads, on.leads);
                }
            }
        }
        front = first.leads;
    }

    /** Whether the smell goes on outward from here to the front. */
    boolean leadsOn(BlockPos cell) {
        Mark mark = marks.get(cell.asLong());
        return mark != null && mark.far != CUT_OFF && leadsOn(mark);
    }

    private boolean leadsOn(Mark mark) {
        return mark.leads >= front - FRONT;
    }

    /** Whether that is near its farthest end. */
    boolean atFront(BlockPos at) {
        return from(at) >= front - FRONT;
    }

    /** The blocks an ant can come to from this one in one step: beside it, straight up or down a wall, and over an edge. */
    private static List<BlockPos> beside(BlockPos cell) {
        List<BlockPos> next = new ArrayList<>(14);
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos there = cell.relative(side);
            next.add(there);
            next.add(there.above());
            next.add(there.below());
        }
        next.add(cell.above());
        next.add(cell.below());
        return next;
    }

    /**
     * The way along the smell from here, outward or home, at most {@code most} blocks of it; empty at its end, or where
     * nothing smells. Outward at a fork she mostly takes the way that smells stronger,
     * and hardly ever one that others came back from (Pharaoh's ants mark such a branch at the fork, to keep the others out of it);
     * on a raid, which has a {@link #heading}, also hardly ever one that does not lead to the front.
     */
    List<BlockPos> along(BlockPos from, boolean outward, int most, long now, RandomSource random) {
        List<BlockPos> way = new ArrayList<>();
        BlockPos here = from;
        int far = far(here);
        while (far != CUT_OFF && way.size() < most) {
            BlockPos best = null;
            double all = 0.0;
            for (BlockPos next : beside(here)) {
                Mark mark = marks.get(next.asLong());
                if (mark == null || mark.far != far + (outward ? 1 : -1)) {
                    continue;
                }
                double smells = Math.pow(mark.now(now), 2.0) * (outward && !Double.isNaN(heading) && !leadsOn(mark) ? DEAD_END : 1.0);
                all += smells;
                if (random.nextDouble() * all <= smells) {
                    best = next;
                }
            }
            if (best == null) {
                break;
            }
            way.add(best);
            here = best;
            far += outward ? 1 : -1;
        }
        return way;
    }

    /** Every block of it within so many blocks that leads home; or, {@code cutOff}, every one that no longer does. */
    List<BlockPos> near(BlockPos cell, double reach, boolean cutOff) {
        List<BlockPos> near = new ArrayList<>();
        marks.long2ObjectEntrySet().forEach(entry -> {
            BlockPos at = BlockPos.of(entry.getLongKey());
            if (entry.getValue().far == CUT_OFF == cutOff && at.closerThan(cell, reach)) {
                near.add(at);
            }
        });
        return near;
    }


    /** When an ant last asked about it. */
    long lookedAt() {
        return lookedAt;
    }

    CompoundTag save(long now) {
        CompoundTag tag = new CompoundTag();
        tag.putUUID("id", id);
        tag.putLong("home", home.asLong());
        if (!Double.isNaN(heading)) {
            tag.putDouble("heading", heading);
        }
        ListTag list = new ListTag();
        marks.long2ObjectEntrySet().forEach(entry -> {
            if (entry.getValue().now(now) < FAINT) {
                return; // (faded since an ant last asked about this trail)
            }
            CompoundTag mark = new CompoundTag();
            mark.putLong("cell", entry.getLongKey());
            mark.putFloat("smell", entry.getValue().smell);
            mark.putLong("at", entry.getValue().at);
            list.add(mark);
        });
        tag.put("marks", list);
        return tag;
    }

    static SmellTrail load(CompoundTag tag) {
        SmellTrail trail = new SmellTrail(tag.getUUID("id"), BlockPos.of(tag.getLong("home")));
        trail.heading = tag.contains("heading") ? tag.getDouble("heading") : Double.NaN;
        for (Tag one : tag.getList("marks", Tag.TAG_COMPOUND)) {
            CompoundTag mark = (CompoundTag) one;
            trail.marks.put(mark.getLong("cell"), new Mark(mark.getFloat("smell"), mark.getLong("at")));
        }
        return trail;
    }
}

package com.antcolonies.savanna.animal;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * A warthog going into and out of its burrow (step 2, part B, {@code docs/plans/warthog-game.md}): at dusk the piglets go
 * down head first a second apart and the sow (or a lone boar) backs in last, each to its own place in the chamber
 * ({@link WarthogBurrow#SOW_BED}, {@link WarthogBurrow#PIGLET_BEDS}); from 7:00 she walks up the tunnel, sniffs at the
 * mouth, trots out and looks round, and the piglets follow her one by one. The lines are the approved preview's
 * ({@code references/warthog_burrow_preview.html}, scenes {@code dusk} and {@code morning}), in the burrow's frame.
 * <p>
 * On a line, and asleep inside, a warthog is moved by its line alone: no route planning, no pushing, no falling and no
 * suffocation (Minecraft's {@code noPhysics}), and its box is slim ({@link WarthogEntity#getDefaultDimensions}). Its own
 * box comes back on the grass at the line's end. Its height is the burrow's floor under it ({@link WarthogBurrow#floor}).
 * <p>
 * The steps: {@code WALK} to a point facing the way it goes (turning at most {@link #WALK_TURN} a tick), {@code BACK} to a
 * point keeping its heading (the walk played backwards), {@code TURN} on the spot, {@code DO} a clip of its own,
 * {@code UP} to its feet, {@code AFTER} its leader is out (and its own wait), {@code LIE} down at its place.
 */
public final class WarthogDen {
    /** Where it is (synced: the drawing and its box follow it). */
    public static final byte OUT = 0, GOING = 1, BACKING = 2, INSIDE = 3;

    /** It turns at most this much a tick walking (degrees), and this much turning on the spot (half a turn in a second, the preview's). */
    static final float WALK_TURN = 15.0F, SPOT_TURN = 9.0F;
    /** The paces of the lines (blocks a second, the preview's): in head first, backing in, out up the tunnel, the trot out. */
    static final double IN_PACE = 1.8, BACK_PACE = 1.2, BACK_SLOW = 1.0, UP_PACE = 1.6, OUT_TROT = 3.5, FOLLOW_TROT = 4.0;
    /** The piglets go in this far apart (ticks: about a second, the preview's), and out this far apart after their mother. */
    static final int IN_APART = 20, OUT_APART = 24;
    /** The sow waits at the top this long at most for her piglets (ticks), then backs in. */
    static final int WAIT_AT_TOP = 600;
    /** She looks round this long after her last piglet has gone down (ticks; the preview's about 5 s, my pick 3). */
    static final int LAST_IN_WAIT = 60;
    /** The sow waits beside the trench's top here (frame), looking round while her piglets go in. */
    static final double WAIT_X = -0.7, WAIT_Z = -3.8;
    /** A piglet starts its line in from here (frame: on the grass before the trench's top). */
    static final double ENTRY_X = 0.5, ENTRY_Z = -1.6;
    /** It is at a point it walks to when this near (blocks). */
    static final double THERE = 0.9;

    /** A fourth piglet's place (my pick: the chamber's near corner on the far side, facing the others). */
    static final WarthogBurrow.Bed FOURTH_BED = new WarthogBurrow.Bed(2.4, 9.7, -150.0F);
    /** Each piglet place's way in from the tunnel's foot (frame points, the preview's curves). */
    static final double[][][] BED_WAYS = {{{0.7, 10.4}, {1.1, 10.9}}, {{1.1, 9.8}}, {{0.55, 10.5}, {1.1, 10.9}, {2.4, 10.95}},
            {{1.2, 9.6}}};
    /** Where each piglet waits in the tunnel to follow its mother out (frame z, the preview's), and where it stops outside. */
    static final double[] QUEUE_Z = {9.4, 8.2, 10.5, 9.4};
    static final double[][] OUT_SPOTS = {{-0.5, -3.6}, {1.7, -3.2}, {0.5, -2.6}, {1.4, -4.4}};

    enum Kind { WALK, BACK, TURN, DO, UP, AFTER, LIE }

    /** One step of a line: a point and pace, a heading, a doing and its ticks. */
    record Step(Kind kind, double x, double z, double pace, float yaw, byte doing, int ticks) {
        static Step walk(double x, double z, double pace) {
            return new Step(Kind.WALK, x, z, pace, 0, (byte) 0, 0);
        }

        static Step back(double x, double z, double pace) {
            return new Step(Kind.BACK, x, z, pace, 0, (byte) 0, 0);
        }

        static Step turn(float yaw) {
            return new Step(Kind.TURN, 0, 0, 0, yaw, (byte) 0, 0);
        }

        static Step act(byte doing, int ticks) {
            return new Step(Kind.DO, 0, 0, 0, 0, doing, ticks);
        }

        static Step up() {
            return new Step(Kind.UP, 0, 0, 0, 0, (byte) 0, 0);
        }

        static Step after(int ticks) {
            return new Step(Kind.AFTER, 0, 0, 0, 0, (byte) 0, ticks);
        }

        static Step lie(float yaw) {
            return new Step(Kind.LIE, 0, 0, 0, yaw, (byte) 0, 0);
        }
    }

    // --- one warthog's den: its line and where it is ------------------------------------------------------------------

    /** Its line now (null: on none). */
    @Nullable
    List<Step> line;
    int step, stepTicks;
    /** Where it is in the frame (x, z) and its heading there, while on a line or inside. */
    double fx, fz;
    float fyaw;
    /** Waiting at the top for its piglets to go in (the leader; server only), since this tick. */
    boolean waiting;
    int waitSince;
    /** When it last started a line (its family reads it: one piglet in at a time). */
    int startedAt = -10000;
    /** Read from a save while in the burrow: set at its place on its first tick. */
    boolean placeOnLoad;
    /** Whether its burrow was whole when last looked (once a second). */
    boolean whole;
    int wholeAt = -100;

    // --- who leads, who sleeps where ----------------------------------------------------------------------------------

    /** Its family's leader: the grown one of its burrow first by id (the sow, or a lone boar); null if none is near. */
    @Nullable
    static WarthogEntity leader(WarthogEntity w) {
        WarthogBurrow.Site site = w.burrow();
        if (site == null) {
            return null;
        }
        WarthogEntity best = w.grownUp() ? w : null;
        for (WarthogEntity o : w.family()) {
            if (o.grownUp() && site.equals(o.burrow()) && (best == null || o.getUUID().compareTo(best.getUUID()) < 0)) {
                best = o;
            }
        }
        return best;
    }

    /** Whether it goes into the burrow at night: its leader, or a young one of its family. Other grown ones sleep out. */
    static boolean sleepsIn(WarthogEntity w) {
        return w.burrow() != null && (!w.grownUp() || leader(w) == w);
    }

    /** A young one's place among its family's young (by id). */
    static int rank(WarthogEntity w) {
        int r = 0;
        for (WarthogEntity o : w.family()) {
            if (!o.grownUp() && o.getUUID().compareTo(w.getUUID()) < 0) {
                r++;
            }
        }
        return r % 4;
    }

    /** Its sleeping place: the doorway for the leader, a piglet's place by its rank. */
    static WarthogBurrow.Bed bed(WarthogEntity w) {
        if (w.grownUp()) {
            return WarthogBurrow.SOW_BED;
        }
        int r = rank(w);
        return r < WarthogBurrow.PIGLET_BEDS.size() ? WarthogBurrow.PIGLET_BEDS.get(r) : FOURTH_BED;
    }

    /** Whether its burrow is whole (looked at once a second). */
    boolean whole(WarthogEntity w) {
        WarthogBurrow.Site site = w.burrow();
        if (site == null) {
            return false;
        }
        if (w.tickCount - wholeAt >= 20 || w.tickCount < wholeAt) {
            wholeAt = w.tickCount;
            whole = WarthogBurrow.whole(w.level(), site);
        }
        return whole;
    }

    // --- the lines ----------------------------------------------------------------------------------------------------

    /** A piglet's line in from the trench's top: head first down the trench and tunnel, round to its place, down. */
    static List<Step> pigletIn(WarthogEntity w) {
        int r = w.grownUp() ? 0 : rank(w);
        WarthogBurrow.Bed bed = bed(w);
        List<Step> l = new ArrayList<>();
        l.add(Step.walk(0.5, -1.0, IN_PACE));
        l.add(Step.walk(0.5, 5.9, IN_PACE));
        l.add(Step.walk(0.5, 9.4, IN_PACE));
        for (double[] p : BED_WAYS[r]) {
            l.add(Step.walk(p[0], p[1], 1.2));
        }
        l.add(Step.walk(bed.x(), bed.z(), 1.0));
        l.add(Step.lie(bed.frameYaw()));
        return l;
    }

    /** The leader's line in: to the trench's top facing in, round to face out, backing down and in to the doorway. */
    static List<Step> backIn(WarthogEntity w) {
        WarthogBurrow.Bed bed = bed(w);
        return List.of(Step.walk(0.5, -1.9, UP_PACE), Step.turn(180.0F), Step.back(0.5, 7.0, BACK_PACE),
                Step.back(bed.x(), bed.z(), BACK_SLOW), Step.lie(bed.frameYaw()));
    }

    /** The leader's line out: up from the doorway, up the tunnel to the mouth, a sniff, the trot out, a look round. */
    static List<Step> leadOut() {
        return List.of(Step.up(), Step.walk(0.5, 6.0, UP_PACE), Step.act(WarthogEntity.SNIFF_GRUNT, 50),
                Step.walk(0.5, -1.8, OUT_TROT), Step.walk(0.5, -4.8, OUT_TROT), Step.act(WarthogEntity.MOOD_ALERT, 40));
    }

    /** A piglet's line out: up, round to its place in the tunnel's queue, then after its mother, out to a spot near her. */
    static List<Step> followOut(WarthogEntity w) {
        int r = rank(w);
        double[] spot = OUT_SPOTS[r];
        List<Step> l = new ArrayList<>();
        l.add(Step.up());
        double[][] way = BED_WAYS[r];
        for (int i = way.length - 1; i >= 0; i--) {
            l.add(Step.walk(way[i][0], way[i][1], 1.2));
        }
        l.add(Step.walk(0.5, QUEUE_Z[r], 1.2));
        l.add(Step.turn(180.0F));
        l.add(Step.after(r * OUT_APART));
        l.add(Step.walk(0.5, -1.0, FOLLOW_TROT));
        l.add(Step.walk(spot[0], spot[1], 2.5));
        return l;
    }

    // --- the tick -----------------------------------------------------------------------------------------------------

    /** Its den's tick (server, its own mind free): its line, or what starts one. */
    void tick(WarthogEntity w) {
        WarthogBurrow.Site site = w.burrow();
        if (placeOnLoad) {
            placeOnLoad = false;
            if (site != null && whole(w)) {
                settle(w, site);
            } else {
                leave(w, site);
            }
            return;
        }
        if (line != null) {
            if (site == null || !whole(w)) {
                leave(w, site);                              // its burrow gone under it (part D: the run out)
                return;
            }
            follow(w, site);
            return;
        }
        byte where = w.den();
        if (where == INSIDE) {
            if (site == null || !whole(w)) {
                leave(w, site);
                return;
            }
            w.setDeltaMovement(Vec3.ZERO);
            if (w.outTime()) {
                if (w.grownUp()) {
                    start(w, site, leadOut());
                } else {
                    WarthogEntity lead = leader(w);
                    if (lead == null || lead.den() != INSIDE) {
                        start(w, site, followOut(w));        // its mother is up and going (or gone): it gets up too
                    }
                }
            } else {
                w.want(WarthogEntity.REST);
            }
            return;
        }
        // out: the leader waiting at the top sends her piglets in one by one, then backs in herself
        if (waiting) {
            if (w.outTime() || site == null || !whole(w)) {
                waiting = false;
                return;
            }
            boolean pigletsOut = false;
            int lastIn = -10000;
            for (WarthogEntity o : w.family()) {
                if (!o.grownUp() && site.equals(o.burrow()) && o.den() == OUT && o.distanceTo(w) < 24.0) {
                    pigletsOut = true;
                }
                if (!o.grownUp() && o.den() != OUT) {
                    lastIn = Math.max(lastIn, w.tickCount - (o.tickCount - o.den.startedAt));
                }
            }
            if ((!pigletsOut && w.tickCount - lastIn >= LAST_IN_WAIT) || w.tickCount - waitSince > WAIT_AT_TOP) {
                waiting = false;
                start(w, site, backIn(w));
            }
        }
    }

    /** Whether a young one may start in now: its leader waits at the top (or is in), and no young one started this second. */
    static boolean mayGoIn(WarthogEntity w) {
        WarthogEntity lead = leader(w);
        if (lead == null || !(lead.den.waiting || lead.den() != OUT)) {
            return false;
        }
        for (WarthogEntity o : w.family()) {
            if (!o.grownUp() && w.tickCount - o.den.startedAt < IN_APART && o.tickCount - o.den.startedAt < IN_APART) {
                return false;
            }
        }
        return true;
    }

    /** Where the leader waits at the top, and where a young one starts its line in (world points). */
    static Vec3 waitSpot(WarthogBurrow.Site site) {
        return site.point(WAIT_X, 0, WAIT_Z);
    }

    static Vec3 entry(WarthogBurrow.Site site) {
        return site.point(ENTRY_X, 0, ENTRY_Z);
    }

    /** Starts a line from where it stands. */
    void start(WarthogEntity w, WarthogBurrow.Site site, List<Step> steps) {
        double[] f = frame(site, w.position());
        fx = f[0];
        fz = f[1];
        fyaw = Mth.wrapDegrees(w.getYRot() - site.facing().toYRot());
        line = steps;
        step = 0;
        stepTicks = 0;
        startedAt = w.tickCount;
        w.getNavigation().stop();
        w.setDen(GOING);
    }

    /** The frame point (x, z) of a world point. */
    static double[] frame(WarthogBurrow.Site site, Vec3 at) {
        var side = site.facing().getCounterClockWise();
        double dx = at.x - (site.origin().getX() + 0.5), dz = at.z - (site.origin().getZ() + 0.5);
        return new double[] {dx * side.getStepX() + dz * side.getStepZ() + 0.5, dx * site.facing().getStepX() + dz * site.facing().getStepZ() + 0.5};
    }

    /** A step of its line this tick. */
    private void follow(WarthogEntity w, WarthogBurrow.Site site) {
        Step s = line.get(step);
        stepTicks++;
        boolean done = switch (s.kind()) {
            case WALK, BACK -> {
                double dx = s.x() - fx, dz = s.z() - fz, left = Math.sqrt(dx * dx + dz * dz);
                double go = s.pace() / 20.0;
                if (s.kind() == Kind.WALK && left > 1.0E-3) {
                    float want = (float) Math.toDegrees(Math.atan2(-dx, dz));
                    fyaw += Mth.clamp(Mth.wrapDegrees(want - fyaw), -WALK_TURN, WALK_TURN);
                }
                if (left <= go) {
                    fx = s.x();
                    fz = s.z();
                    yield true;
                }
                fx += dx / left * go;
                fz += dz / left * go;
                yield false;
            }
            case TURN, LIE -> {
                float d = Mth.wrapDegrees(s.yaw() - fyaw);
                fyaw += Mth.clamp(d, -SPOT_TURN, SPOT_TURN);
                if (Math.abs(d) > SPOT_TURN) {
                    yield false;
                }
                fyaw = s.yaw();
                yield s.kind() == Kind.TURN || w.want(WarthogEntity.REST);
            }
            case DO -> {
                if (stepTicks == 1) {
                    w.setDoing(s.doing());
                }
                yield stepTicks >= Math.max(s.ticks(), WarthogEntity.doingTicks(s.doing()));
            }
            case UP -> w.onFeet();
            case AFTER -> {
                WarthogEntity lead = leader(w);
                boolean out = lead == null || lead == w || lead.den() == OUT || lead.den.fz < -1.0;
                if (!out) {
                    stepTicks = 0;
                }
                yield out && stepTicks >= s.ticks();
            }
        };
        byte shown = s.kind() == Kind.BACK && !done ? BACKING : GOING;
        if (w.den() != shown) {
            w.setDen(shown);
        }
        place(w, site);
        if (done) {
            step++;
            stepTicks = 0;
            if (s.kind() == Kind.LIE) {
                line = null;
                w.setDen(INSIDE);
            } else if (step >= line.size()) {
                line = null;
                w.setDen(OUT);
                w.standOnGround();
            }
        }
    }

    /** Puts it where its line has it: the floor under its frame point, its heading. */
    void place(WarthogEntity w, WarthogBurrow.Site site) {
        Vec3 at = site.point(fx, WarthogBurrow.floor(fx, fz), fz);
        w.setDeltaMovement(Vec3.ZERO);
        w.setPos(at.x, at.y, at.z);
        float yaw = site.yaw(fyaw);
        w.setYRot(yaw);
        w.setYBodyRot(yaw);
        w.setYHeadRot(yaw);
    }

    /** At its place in the chamber, lying (a save read mid-line, or a test). */
    void settle(WarthogEntity w, WarthogBurrow.Site site) {
        WarthogBurrow.Bed bed = bed(w);
        fx = bed.x();
        fz = bed.z();
        fyaw = bed.frameYaw();
        line = null;
        w.setDen(INSIDE);
        place(w, site);
        w.setDoing(WarthogEntity.REST);
    }

    /** Out on the grass at its burrow's top (its burrow gone, or no line to finish). */
    void leave(WarthogEntity w, @Nullable WarthogBurrow.Site site) {
        line = null;
        waiting = false;
        if (w.den() != OUT) {
            if (site != null) {
                Vec3 top = site.point(0.5, 0, -1.5);
                w.setPos(top.x, top.y, top.z);
            }
            w.setDen(OUT);
            w.standOnGround();
        }
    }

    // --- saving -------------------------------------------------------------------------------------------------------

    void save(WarthogEntity w, CompoundTag tag) {
        if (w.den() != OUT) {
            tag.putBoolean("InBurrow", true);
        }
    }

    void load(WarthogEntity w, CompoundTag tag) {
        if (tag.getBoolean("InBurrow")) {
            placeOnLoad = true;
            w.setDen(INSIDE);
        }
    }
}

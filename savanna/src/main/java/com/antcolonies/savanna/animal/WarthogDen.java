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

    // --- part C: the flight and the night (all my picks unless said) ---
    /** The spin at the top: half a turn in half a second (the preview's flight). */
    static final float SPIN_TURN = 18.0F;
    /** The flight's paces (blocks a second, the preview's): a piglet diving down the trench, on down the tunnel; the sow reversing in. */
    static final double DIVE_PACE = 5.8, DIVE_ON = 3.5, REVERSE_PACE = 2.9, REVERSE_SLOW = 2.0;
    /** A family runs for its burrow from this near (blocks; its whole grazing range). */
    static final double RUN_HOME_FROM = 40.0;
    /** The sow holds at the top this long at most for her piglets to dive in first (ticks). */
    static final int SPIN_WAIT = 60;
    /** The sow spins round here (frame: on the grass a step before the trench's top). */
    static final double SPIN_X = 0.5, SPIN_Z = -2.6;
    /** Hidden, they wait till nothing has come within this of the burrow's top for this long (ticks: 30 s), then she peeks. */
    static final double WATCH_REACH = 16.0;
    static final int CLEAR_FOR = 600;
    /** At night she comes up to the mouth for anything standing within this of it (blocks). */
    static final double NIGHT_WATCH = 8.0;
    /** She bursts out at a survival player in the trench within this of the hole (blocks), and snorts again this often while watching (ticks). */
    static final double BURST_REACH = 2.5;
    static final int SNORT_EVERY = 60;
    /** Watching at the mouth, she goes back down once nothing has been within reach this long (ticks). */
    static final int GONE_FOR = 60;

    /** A fourth piglet's place (my pick: the chamber's near corner on the far side, facing the others). */
    static final WarthogBurrow.Bed FOURTH_BED = new WarthogBurrow.Bed(2.4, 9.7, -150.0F);
    /** Each piglet place's way in from the tunnel's foot (frame points, the preview's curves). */
    static final double[][][] BED_WAYS = {{{0.7, 10.4}, {1.1, 10.9}}, {{1.1, 9.8}}, {{0.55, 10.5}, {1.1, 10.9}, {2.4, 10.95}},
            {{1.2, 9.6}}, {}, {}, {}, {}};
    /** The fifth to eighth young's places (a second litter born beside a half grown one; my picks): between the others', lying close. */
    static final List<WarthogBurrow.Bed> MORE_BEDS = List.of(new WarthogBurrow.Bed(0.65, 11.55, -90.0F), new WarthogBurrow.Bed(1.45, 9.55, -160.0F),
            new WarthogBurrow.Bed(2.65, 10.4, 100.0F), new WarthogBurrow.Bed(2.0, 11.6, -95.0F));
    /** The tunnel's foot in the chamber (frame z, at x 0.5): every way out goes by it, never through the chamber's wall. */
    static final double FOOT_Z = 9.4;
    /** Where each piglet waits in the tunnel to follow its mother out (frame z, the preview's), and where it stops outside. */
    static final double[] QUEUE_Z = {9.4, 8.2, 10.5, 9.4};
    static final double[][] OUT_SPOTS = {{-0.5, -3.6}, {1.7, -3.2}, {0.5, -2.6}, {1.4, -4.4}};

    enum Kind { WALK, BACK, TURN, DO, UP, AFTER, LIE, HIDE, PEEK, WATCH }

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

        /** Turns to this heading fast (the spin at the top), as {@code TURN} at its own rate. */
        static Step spin(float yaw) {
            return new Step(Kind.TURN, 0, 0, SPIN_TURN, yaw, (byte) 0, 0);
        }

        /** Stands at its place hidden (the line ends inside, standing, watchful). */
        static Step hide(float yaw) {
            return new Step(Kind.HIDE, 0, 0, 0, yaw, (byte) 0, 0);
        }

        static Step peek() {
            return new Step(Kind.PEEK, 0, 0, 0, 0, (byte) 0, 0);
        }

        static Step watch() {
            return new Step(Kind.WATCH, 0, 0, 0, 0, (byte) 0, 0);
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
    /** Hidden after a flight (standing at its place till it is clear), and when a danger was last near the top. */
    boolean hiding;
    int dangerAt;
    /** Holding at the top in a flight since this tick (-1: not). */
    int spinWait = -1;
    /** It found no way to its burrow: it does not run for it till this tick, and tonight it sleeps where it is. */
    int noWayUntil;
    boolean sleepsOut;
    /** Struck below: on its line out at a run ({@link #rushOut}). */
    boolean rushing;
    /** On its line out ahead of its piglets (they follow it out). */
    boolean leading;
    /** What it watches at the mouth by night (null: nothing), and when anything was last within reach. */
    @Nullable
    net.minecraft.world.entity.Entity watched;
    int watchedAt;
    /** Whether its burrow was whole when last looked (once a second; till it has looked, taken to be). */
    boolean whole = true;
    int wholeAt = -100;

    // --- who leads, who sleeps where ----------------------------------------------------------------------------------

    /**
     * Its family's leader: of the grown ones of its burrow one that is in it already, then a sow before a boar, then the first
     * by id; never a grown daughter while her mother lives in the family ({@link WarthogBirths#underMother}: the mother keeps
     * the doorway, and her litters); null if none is near.
     */
    @Nullable
    static WarthogEntity leader(WarthogEntity w) {
        WarthogBurrow.Site site = w.burrow();
        if (site == null) {
            return null;
        }
        WarthogEntity best = w.grownUp() && !WarthogBirths.underMother(w) ? w : null;
        for (WarthogEntity o : w.family()) {
            if (o.grownUp() && site.equals(o.burrow()) && !WarthogBirths.underMother(o)
                    && (best == null || before(o, best))) {
                best = o;
            }
        }
        return best;
    }

    /** Whether this grown one leads before that one: in the burrow already (the doorway is taken), a sow, the first by id. */
    private static boolean before(WarthogEntity a, WarthogEntity b) {
        if ((a.den() != OUT) != (b.den() != OUT)) {
            return a.den() != OUT;
        }
        if (a.life().isMale() != b.life().isMale()) {
            return b.life().isMale();
        }
        return a.getUUID().compareTo(b.getUUID()) < 0;
    }

    /** Whether it goes into the burrow at night: its leader, or a young one of its family. Other grown ones sleep out. */
    static boolean sleepsIn(WarthogEntity w) {
        return w.burrow() != null && (!w.grownUp() || leader(w) == w);
    }

    /** A young one's place among its family's young (by id; one that grew up since it lay down counts till it is out). */
    static int rank(WarthogEntity w) {
        int r = 0;
        for (WarthogEntity o : w.family()) {
            if ((!o.grownUp() || o.den() != OUT && leader(o) != o) && o.getUUID().compareTo(w.getUUID()) < 0) {
                r++;
            }
        }
        return r;
    }

    /** Its sleeping place: the doorway for the leader, a piglet's place by its rank (eight of them; a ninth shares the first's). */
    static WarthogBurrow.Bed bed(WarthogEntity w) {
        if (w.grownUp() && leader(w) == w) {
            return WarthogBurrow.SOW_BED;
        }
        int r = rank(w) % BED_WAYS.length;
        return r < WarthogBurrow.PIGLET_BEDS.size() ? WarthogBurrow.PIGLET_BEDS.get(r) : r == 3 ? FOURTH_BED : MORE_BEDS.get(r - 4);
    }

    /** Whether it is on a line now (into or out of its burrow, or a look out). */
    public boolean onLine() {
        return line != null;
    }

    /**
     * Whether its burrow is whole and its way in open (covered over, it is no burrow to them, review R20-49). Looked at once
     * a second; its land not loaded, as it was last: a look there would make the server wait for that land from disk (R14-6).
     */
    boolean whole(WarthogEntity w) {
        WarthogBurrow.Site site = w.burrow();
        if (site == null) {
            return false;
        }
        if (w.tickCount - wholeAt >= 20 || w.tickCount < wholeAt) {
            wholeAt = w.tickCount;
            if (WarthogBurrow.ready(w.level(), site)) {
                whole = WarthogBurrow.whole(w.level(), site) && WarthogBurrow.open(w.level(), site);
            }
        }
        return whole;
    }

    // --- the lines ----------------------------------------------------------------------------------------------------

    /** A piglet's line in from the trench's top: head first down the trench and tunnel, round to its place, down. */
    static List<Step> pigletIn(WarthogEntity w) {
        int r = rank(w) % BED_WAYS.length;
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
        return List.of(Step.up(), Step.walk(0.5, FOOT_Z, UP_PACE), Step.walk(0.5, 6.0, UP_PACE), Step.act(WarthogEntity.SNIFF_GRUNT, 50),
                Step.walk(0.5, -1.8, OUT_TROT), Step.walk(0.5, -4.8, OUT_TROT), Step.act(WarthogEntity.MOOD_ALERT, 40));
    }

    /** A piglet's dive in from the trench's top in a flight: down at a run, round to its place, standing there hidden. */
    static List<Step> pigletDive(WarthogEntity w) {
        int r = rank(w) % BED_WAYS.length;
        WarthogBurrow.Bed bed = bed(w);
        List<Step> l = new ArrayList<>();
        l.add(Step.walk(0.5, -1.0, DIVE_PACE));
        l.add(Step.walk(0.5, 6.0, DIVE_PACE));
        l.add(Step.walk(0.5, 9.4, DIVE_ON));
        for (double[] p : BED_WAYS[r]) {
            l.add(Step.walk(p[0], p[1], 2.0));
        }
        l.add(Step.walk(bed.x(), bed.z(), 2.0));
        l.add(Step.hide(bed.frameYaw()));
        return l;
    }

    /** The leader's flight in: to the top, the spin round, reversing in at a trot to the doorway, standing there facing out. */
    static List<Step> spinIn(WarthogEntity w) {
        WarthogBurrow.Bed bed = bed(w);
        return List.of(Step.walk(SPIN_X, SPIN_Z, 4.0), Step.spin(180.0F), Step.back(0.5, 7.0, REVERSE_PACE),
                Step.back(bed.x(), bed.z(), REVERSE_SLOW), Step.hide(bed.frameYaw()));
    }

    /** Hidden: up to the mouth for a look out (the peek decides: out, or back down). */
    static List<Step> peekOut() {
        return List.of(Step.up(), Step.walk(0.5, FOOT_Z, UP_PACE), Step.walk(0.5, 6.0, UP_PACE), Step.act(WarthogEntity.SNIFF_GRUNT, 50),
                Step.peek());
    }

    /** At night: up to the mouth, a warning snort, watching what is there. */
    static List<Step> nightWatch() {
        return List.of(Step.up(), Step.walk(0.5, FOOT_Z, UP_PACE), Step.walk(0.5, 6.0, UP_PACE), Step.act(WarthogEntity.SNIFF_GRUNT, 30),
                Step.watch());
    }

    /** From the mouth back down to its place (backing: she still faces out). */
    static List<Step> backDown(WarthogEntity w, boolean lie) {
        WarthogBurrow.Bed bed = bed(w);
        return List.of(Step.back(0.5, FOOT_Z, BACK_SLOW), Step.back(bed.x(), bed.z(), BACK_SLOW), lie ? Step.lie(bed.frameYaw()) : Step.hide(bed.frameYaw()));
    }

    /** From the mouth out (the morning's or a clear peek's): the trot out and the look round. */
    static List<Step> outFromMouth() {
        return List.of(Step.walk(0.5, -1.8, OUT_TROT), Step.walk(0.5, -4.8, OUT_TROT), Step.act(WarthogEntity.MOOD_ALERT, 40));
    }

    /** The charge at a player in the trench: out at a run, the squeal and the tusk hook, backing in to watch again. */
    static List<Step> burst() {
        return List.of(Step.walk(0.5, 3.4, 6.0), Step.act(WarthogEntity.THREAT_CHARGE, 0), Step.act(WarthogEntity.TUSK_GORE, 0),
                Step.back(0.5, 6.0, REVERSE_SLOW), Step.watch());
    }

    /** A piglet's line out: up, round to its place in the tunnel's queue, then after its mother, out to a spot near her. */
    static List<Step> followOut(WarthogEntity w) {
        int place = rank(w), r = place % BED_WAYS.length;
        double[] spot = OUT_SPOTS[place % OUT_SPOTS.length];
        List<Step> l = new ArrayList<>();
        l.add(Step.up());
        double[][] way = BED_WAYS[r];
        for (int i = way.length - 1; i >= 0; i--) {
            l.add(Step.walk(way[i][0], way[i][1], 1.2));
        }
        if (way.length == 0) {
            l.add(Step.walk(0.5, FOOT_Z, 1.2));
        }
        l.add(Step.walk(0.5, QUEUE_Z[place % QUEUE_Z.length], 1.2));
        l.add(Step.turn(180.0F));
        l.add(Step.after(place * OUT_APART));
        l.add(Step.walk(0.5, -1.0, FOLLOW_TROT));
        l.add(Step.walk(spot[0], spot[1], 2.5));
        return l;
    }

    /**
     * Struck in the burrow, or on a line (it or one of its family): up and out at a run, by the tunnel's foot when it is in
     * the chamber, and on away from who struck (no run back in for {@link WarthogGoals#NO_WAY_FOR}). A grown one with a
     * player who struck in reach of its tusks turns and hooks at them first.
     */
    void rushOut(WarthogEntity w, WarthogBurrow.Site site, @Nullable net.minecraft.world.entity.Entity by, @Nullable Vec3 at,
            @Nullable net.minecraft.world.entity.player.Player striker) {
        if (rushing || placeOnLoad) {
            return;
        }
        waiting = false;
        leading = false;
        hiding = false;
        watched = null;
        noWayUntil = w.tickCount + WarthogGoals.NO_WAY_FOR;
        w.startFleeing(by, at);
        List<Step> l = new ArrayList<>();
        l.add(Step.up());
        if (striker != null && w.grownUp() && w.distanceTo(striker) <= w.goreReach() + striker.getBbWidth() * 0.5) {
            w.foe = striker;
            double yaw = Math.toDegrees(Math.atan2(striker.getZ() - w.getZ(), striker.getX() - w.getX())) - 90.0;
            l.add(Step.spin((float) Mth.wrapDegrees(yaw - site.facing().toYRot())));
            l.add(Step.act(WarthogEntity.TUSK_GORE, 0));
        }
        int place = rank(w) % OUT_SPOTS.length;
        double pace = DIVE_PACE - place * 0.5;               // (strung out, not one clump)
        if (frame(site, w.position())[1] > FOOT_Z) {
            l.add(Step.walk(0.5, FOOT_Z, 2.5));
        }
        l.add(Step.walk(0.5, -1.0, pace));
        l.add(Step.walk(OUT_SPOTS[place][0], OUT_SPOTS[place][1], pace));
        start(w, site, l);
        rushing = true;
    }

    /** Out after {@link #rushOut}: it runs on. */
    private void rushedOut(WarthogEntity w) {
        rushing = false;
        w.foe = null;
        w.fleeUntil = w.tickCount + WarthogEntity.FLEE_TICKS;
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
            if (w.position().distanceToSqr(site.point(fx, WarthogBurrow.floor(fx, fz), fz)) > 1.0E-4) {
                place(w, site);                              // shifted (a lead, a blow): back on its place
            }
            boolean leads = w.grownUp() && leader(w) == w;   // (one grown up since it lay down follows out like the young)
            if (w.outTime()) {
                if (leads) {
                    if (!hiding) {
                        leading = true;
                        start(w, site, leadOut());
                    } else if (clear(w, site)) {
                        start(w, site, peekOut());           // clear for 30 s: a look out
                    }
                } else if (!WarthogBirths.nestling(w)) {     // a newborn stays below its first days
                    WarthogEntity lead = leader(w);
                    boolean led = lead != null && lead.den.leading;
                    if (led || (lead == null || lead.den() == OUT) && (!hiding || clear(w, site))) {
                        hiding = false;
                        start(w, site, followOut(w));        // its mother is going out (or gone, and it is clear): it gets up too
                    }
                }
            } else {
                hiding = false;                              // in for the night now
                w.want(WarthogEntity.REST);
                if (leads && (w.tickCount + w.getId()) % 10 == 0) {
                    net.minecraft.world.entity.Entity e = dangerNear(w, site, NIGHT_WATCH, true);
                    if (e != null) {
                        watched = e;
                        watchedAt = w.tickCount;
                        start(w, site, nightWatch());        // something at the mouth: up to look
                    }
                }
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

    /** Hidden: whether no danger has been near its burrow's mouth for {@link #CLEAR_FOR}. */
    private boolean clear(WarthogEntity w, WarthogBurrow.Site site) {
        if (dangerNear(w, site, WATCH_REACH, false) != null) {
            dangerAt = w.tickCount;
        }
        return w.tickCount - dangerAt >= CLEAR_FOR;
    }

    /**
     * The nearest danger within this of its burrow's mouth (at night only one standing up: not a crouching player; never
     * a creative player at night, as everywhere its tusks are concerned), or null.
     */
    @Nullable
    static net.minecraft.world.entity.Entity dangerNear(WarthogEntity w, WarthogBurrow.Site site, double reach, boolean night) {
        Vec3 mouth = site.point(0.5, -1.0, 4.5);
        net.minecraft.world.entity.Entity best = null;
        double bestD = reach;
        for (net.minecraft.world.entity.Entity e : w.level().getEntities(w, new net.minecraft.world.phys.AABB(mouth, mouth).inflate(reach, 6.0, reach),
                WarthogEntity::danger)) {
            if (night && e instanceof net.minecraft.world.entity.player.Player p && (p.isCreative() || p.isCrouching())) {
                continue;
            }
            double d = e.position().distanceTo(mouth);
            if (e instanceof AfricanElephantEntity && d >= w.noticeReach(e)) {
                continue;                                    // one feeding by keeps nobody down: it is minded only close to
            }
            if (d < bestD) {
                bestD = d;
                best = e;
            }
        }
        return best;
    }

    /** Whether this player stands in the trench within {@link #BURST_REACH} of the hole. */
    static boolean inTrenchByHole(WarthogBurrow.Site site, net.minecraft.world.entity.Entity p) {
        double[] f = frame(site, p.position());
        return f[0] > -0.2 && f[0] < 1.2 && f[1] > 0.0 && f[1] < 5.0 && 5.0 - f[1] <= BURST_REACH && p.getY() < site.origin().getY() - 0.4;
    }

    /**
     * A flight home (part C): the young one starts its dive at the top; the leader holds at the top till her young near
     * her have dived in (at most {@link #SPIN_WAIT}), then spins. False until it is there.
     */
    static boolean runHome(WarthogEntity w, WarthogBurrow.Site site) {
        Vec3 at = w.grownUp() ? site.point(SPIN_X, 0, SPIN_Z) : entry(site);
        if (Math.hypot(at.x - w.getX(), at.z - w.getZ()) > 1.8) {    // (a route ends a block short at times)
            w.den.spinWait = -1;
            return false;
        }
        if (w.grownUp()) {
            if (w.den.spinWait < 0) {
                w.den.spinWait = w.tickCount;
            }
            boolean youngOut = false;
            for (WarthogEntity o : w.family()) {
                if (!o.grownUp() && site.equals(o.burrow()) && o.den() == OUT && o.distanceTo(w) < 16.0) {
                    youngOut = true;
                }
            }
            if (youngOut && w.tickCount - w.den.spinWait < SPIN_WAIT) {
                w.getNavigation().stop();
                w.standStill();
                return true;                                 // her piglets first
            }
            w.den.spinWait = -1;
        }
        w.den.start(w, site, w.grownUp() ? spinIn(w) : pigletDive(w));
        return true;
    }

    /** Whether it runs for its burrow in a flight: it sleeps in it, it is whole, its top is within reach, and it has not just found no way there. */
    static boolean runsHome(WarthogEntity w) {
        WarthogBurrow.Site site = w.burrow();
        return site != null && w.tickCount >= w.den.noWayUntil
                && site.top().getCenter().distanceTo(w.position()) <= RUN_HOME_FROM && sleepsIn(w) && w.den.whole(w);
    }

    /** Whether a young one may start in now: its leader waits at the top (or is in, or it has none left), and no young one started this second. */
    static boolean mayGoIn(WarthogEntity w) {
        WarthogEntity lead = leader(w);
        if (lead != null && !lead.den.waiting && lead.den() == OUT) {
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

    /** On a line out, how far ahead of its middle it looks for a fence (blocks: about its box's half). */
    private static final double AHEAD = 0.5;

    /** Whether its line ends out on the grass (not lying, hidden, watching or peeking). */
    private boolean goingOut() {
        Kind last = line.get(line.size() - 1).kind();
        return last == Kind.WALK || last == Kind.DO;
    }

    /** A step of its line this tick. */
    private void follow(WarthogEntity w, WarthogBurrow.Site site) {
        Step s = line.get(step);
        stepTicks++;
        boolean done = switch (s.kind()) {
            case WALK, BACK -> {
                double dx = s.x() - fx, dz = s.z() - fz, left = Math.sqrt(dx * dx + dz * dz);
                double go = s.pace() / 20.0;
                if (s.kind() == Kind.WALK && fz < -1.0 && left > go && goingOut()
                        && WarthogBurrow.barred(w.level(), site, fx + dx / left * (go + AHEAD), fz + dz / left * (go + AHEAD))) {
                    step = line.size() - 1;                  // a fence across its way: out here, it walks on as any animal (R21-23)
                    yield true;
                }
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
            case TURN, LIE, HIDE -> {
                float rate = s.pace() > 0 ? (float) s.pace() : SPOT_TURN;
                float d = Mth.wrapDegrees(s.yaw() - fyaw);
                fyaw += Mth.clamp(d, -rate, rate);
                if (Math.abs(d) > rate) {
                    yield false;
                }
                fyaw = s.yaw();
                yield s.kind() != Kind.LIE || w.want(WarthogEntity.REST);
            }
            case DO -> {
                if (stepTicks == 1) {
                    w.setDoing(s.doing());
                    if (s.doing() == WarthogEntity.SNIFF_GRUNT && watched != null) {
                        w.snort();                           // the warning snort at what is there
                    } else if (s.doing() == WarthogEntity.THREAT_CHARGE) {
                        w.squeal();
                    }
                }
                if (s.doing() == WarthogEntity.TUSK_GORE && w.clipTick() == WarthogEntity.GORE_HIT_TICK) {
                    w.goreLands();
                }
                yield stepTicks >= Math.max(s.ticks(), WarthogEntity.doingTicks(s.doing()));
            }
            case PEEK -> {
                if (dangerNear(w, site, WATCH_REACH, false) != null) {
                    line = new ArrayList<>(backDown(w, false));  // still there: back down to wait again
                } else {
                    line = new ArrayList<>(outFromMouth());      // clear: out, her piglets after her
                    leading = true;
                    hiding = false;
                }
                step = -1;
                yield true;
            }
            case WATCH -> {
                net.minecraft.world.entity.Entity e = dangerNear(w, site, NIGHT_WATCH, true);
                if (e != null) {
                    watched = e;
                    watchedAt = w.tickCount;
                    w.getLookControl().setLookAt(e, 30.0F, 30.0F);
                    if (stepTicks % SNORT_EVERY == 0) {
                        w.setDoing(WarthogEntity.SNIFF_GRUNT);
                        w.snort();
                    }
                    if (e instanceof net.minecraft.world.entity.player.Player p && !p.isCreative() && inTrenchByHole(site, p)) {
                        w.foe = p;
                        w.foeUntil = w.tickCount + WarthogEntity.FOE_TICKS;
                        line = new ArrayList<>(burst());     // into the trench by her hole: she bursts out at it
                        step = -1;
                        yield true;
                    }
                }
                if (w.outTime() || w.tickCount - watchedAt >= GONE_FOR) {
                    watched = null;
                    w.foe = null;
                    line = new ArrayList<>(backDown(w, !w.outTime()));   // gone: back down to sleep
                    step = -1;
                    yield true;
                }
                yield false;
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
        if ((s.kind() == Kind.WALK || s.kind() == Kind.BACK) && w.doing() != WarthogEntity.CALM && !w.down()) {
            w.setDoing(WarthogEntity.CALM);                  // moving: its gait, not the standing clip it had
        }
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
                watched = null;
                w.setDen(INSIDE);
            } else if (s.kind() == Kind.HIDE) {
                line = null;
                hiding = true;
                dangerAt = w.tickCount;
                w.setDen(INSIDE);
            } else if (step >= line.size()) {
                line = null;
                leading = false;
                hiding = false;
                w.setDen(OUT);
                w.standOnGround();
                if (rushing) {
                    rushedOut(w);
                }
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
    public void settle(WarthogEntity w, WarthogBurrow.Site site) {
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
        if (rushing) {
            rushedOut(w);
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

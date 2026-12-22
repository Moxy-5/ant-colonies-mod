package com.antcolonies.savanna.climb;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import javax.annotation.Nullable;

/**
 * The climb's ready-made clips laid on a real tree, the offline {@code Layer} of {@code tools/badger_lay.py}: each holding
 * paw's grip is looked for on the real wood round where the clip would put it, then his body is fitted to all the grips as
 * smooth curves through the whole climb and kept out of the wood, that three times; then the last grips are judged on every
 * tick they hold and looked for again within his finished body's reach. The swinging paws are eased from grip to grip, and
 * his tail lifts off the wood. Change the rule there first, look at it on the page, then here (ClimbRuleTest holds the two
 * together).
 */
final class ClimbLayer {
    /** A quarter's face a paw may grip: within this of the wood under it in the clip (degrees). */
    private static final double TILT = 50.0;
    /** A swinging paw's pull on his body at the middle of its swing (a holding paw pulls 1). */
    private static final double SWING = 0.25;
    /** How hard his body keeps the guide's turn, and each paw's sole turns him square to the wood it grips. */
    private static final double KEEP_TURN = 0.02, SOLE = 0.03;
    /** A leg reaching past this share of its length pulls his body harder. */
    private static final double STRETCH = 0.95;
    static final int ROUNDS = 3;
    /** How hard his chest and hips keep in line with his middle, and the most they bend against it on the clip's own (degrees). */
    private static final double KEEP_BEND = 0.05, MOST_BEND = 25.0;
    /** How hard his body is kept out of the wood and his legs within reach, and how deep in the wood it may lie (px). */
    private static final double KEEP_OUT = 4.0, AIM = 0.1;
    /** The points each kept bone is kept out of the wood by, and how often his body is solved and looked at again. */
    private static final int KEEP_POINTS = 16, BODY_ROUNDS = 4;
    /** His tail lifts or settles at most this many degrees a tick. */
    private static final double TAIL_RATE = 4.0;
    /** A swinging paw hangs from its forearm turned no further than this (degrees). */
    private static final double[] HANGS = {85.0, 45.0, 50.0};
    /** Where round the stride's spot a grip is tried (px): near, then further out, and every half px for the last look. */
    private static final double[][] RING = ring(new double[] {1.5, 3}, true), WIDE = ring(new double[] {4.5, 6}, false),
            FINE = fine();

    /** A hold's grip: the wrist, the paw's turn, the wood's way out, how far lifted and moved (px); none: no wood fits there. */
    record Grip(double[] wrist, double[] turn, double[] out, double lifted, double moved, boolean none) {
    }

    /** What pulls his body at a tick: a place on him (px, unbent) toward a place (px, against the guide), and a sole's way. */
    private record Pull(double[] from, double[] to, double hard, double[] sole, double[] soleTo, double soleHard) {
    }

    /** What his body must still move: the half it bends with (-1: his middle), its place unbent, where it is wanted. */
    private record Push(int half, double[] from, double[] to) {
    }

    /** A laid tick: where his body stands and his bones' degrees; each paw's place, turn and the wood's way out, and which hold. */
    record Laid(Stance body, double[] turns, double[][] wrist, double[][] paw, double[][] out, boolean[] holds, boolean[] loose) {
    }

    final Moves moves;
    final Wood wood;
    final PlainClimb plain;
    final int n;
    /** The guide: the plain climb bent onto the real tree; his middle as fitted to the grips. */
    final Stance[] guide, middle;
    /** His chest's and hips' bends, each tick (turns in his middle's axes). */
    final double[][][] bend = new double[2][][];
    /** Each paw's holds: first and last tick; and the grip of each. */
    final int[][][] holds = new int[4][][];
    final Grip[][] grips = new Grip[4][];
    /** Each paw and tick: the hold it is in, or minus one less the number of holds before it. */
    private final int[][] where;
    private final Paw[] paws = new Paw[4];
    /** As the clip made him: each paw against his body (px), its turn and sole, each leg's root; his joints and middle. */
    private final double[][][] rel0, turn0, sole0, root0, joint0;
    private final double[][] middle0;
    /** The same as his body bends now. */
    private final double[][][] rel, turn, sole, root, pole;
    private final double[][] turns;
    private final Posture[] posture;
    /** Each leg's shortest and whole length. */
    private final double[][] span = new double[4][];

    ClimbLayer(Moves moves, Wood wood, PlainClimb plain) {
        this.moves = moves;
        this.wood = wood;
        this.plain = plain;
        n = plain.steps.size();
        guide = new Stance[n];
        rel0 = new double[4][n][];
        turn0 = new double[4][n][];
        sole0 = new double[4][n][];
        root0 = new double[4][n][];
        joint0 = new double[2][n][];
        middle0 = new double[n][];
        rel = new double[4][n][];
        turn = new double[4][n][];
        sole = new double[4][n][];
        root = new double[4][n][];
        pole = new double[4][n][];
        where = new int[4][n];
        turns = new double[n][];
        posture = new Posture[n];
        for (int i = 0; i < n; i++) {
            PlainClimb.Step s = plain.steps.get(i);
            guide[i] = plain.bent(s.body());
            Posture p = new Posture(moves, s.tick().turns(), s.tick().shifts());
            middle0[i] = p.turn(moves.middle);
            for (int h = 0; h < 2; h++) {
                joint0[h][i] = p.place(moves.halves[h].joint());
            }
            for (int t = 0; t < 4; t++) {
                rel0[t][i] = s.body().model(s.wrist()[t]);
                turn0[t][i] = Space.mulBack(s.body().turn(), s.paw()[t]);
                sole0[t][i] = s.body().toModel(s.out()[t]);
                root0[t][i] = p.place(moves.legs[t].upper());
            }
        }
        middle = guide.clone();
        for (int h = 0; h < 2; h++) {
            bend[h] = new double[n][];
            Arrays.fill(bend[h], Space.still());
        }
        for (int t = 0; t < 4; t++) {
            paws[t] = new Paw(moves, t);
            Moves.Leg l = moves.legs[t];
            span[t] = new double[] {Math.abs(l.l0() - l.l1()) + 0.3, l.l0() + l.l1()};
            List<int[]> hs = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                boolean on = plain.steps.get(i).tick().holds()[t];
                if (on && (i == 0 || !plain.steps.get(i - 1).tick().holds()[t])) {
                    hs.add(new int[] {i, i});
                } else if (on) {
                    hs.get(hs.size() - 1)[1] = i;
                }
                where[t][i] = on ? hs.size() - 1 : -1 - hs.size();
            }
            holds[t] = hs.toArray(int[][]::new);
            grips[t] = new Grip[hs.size()];
        }
        join();
    }

    private static double[][] ring(double[] radii, boolean middle) {
        List<double[]> out = new ArrayList<>();
        if (middle) {
            out.add(new double[] {0, 0});
        }
        for (double r : radii) {
            for (int k = 0; k < 8; k++) {
                out.add(new double[] {r * Math.cos(k * Math.PI / 4), r * Math.sin(k * Math.PI / 4)});
            }
        }
        return out.toArray(double[][]::new);
    }

    private static double[][] fine() {
        List<double[]> out = new ArrayList<>();
        for (int x = -8; x <= 8; x++) {
            for (int y = -8; y <= 8; y++) {
                if (x * x + y * y <= 64) {
                    out.add(new double[] {x * 0.5, y * 0.5});
                }
            }
        }
        return out.toArray(double[][]::new);
    }

    private boolean held(int t, int i) {
        return where[t][i] >= 0;
    }

    // ---------------------------------------------------------------- the grips

    /** How far his leg is past the checks' lines holding a grip, his body where it is now: summed over some ticks. */
    private double strain(LegReach leg, int t, double[] wrist, double[] turned, int from, int to) {
        double sum = 0.0;
        for (int i = from; i <= to; i++) {
            sum += strain(leg, t, wrist, turned, i);
        }
        return sum;
    }

    private double strain(LegReach leg, int t, double[] wrist, double[] turned, int i) {
        return leg.strain(posture[i], t, middle[i].model(wrist), Space.mulBack(middle[i].turn(), turned), pole[t][i]);
    }

    private record Try(double score, double[] at, double[] out, double[] turn) {
    }

    /** Where a hold's grip is looked for: the clip's spot at the middle of the hold on his body now, and its sole's way. */
    private final class Spot {
        final int t, a, b, mid;
        final double[] w, n0, r0, e1, e2;
        final double h0;

        Spot(int t, int hold) {
            this.t = t;
            a = holds[t][hold][0];
            b = holds[t][hold][1];
            mid = (a + b) / 2;
            Stance f = middle[mid];
            w = f.world(rel[t][mid]);
            n0 = Space.unit(f.toWorld(sole[t][mid]));
            r0 = Space.mul(f.turn(), turn[t][mid]);
            e1 = Space.unit(Space.cross(n0, Math.abs(n0[0]) < 0.9 ? Space.v(1, 0, 0) : Space.v(0, 0, 1)));
            e2 = Space.cross(n0, e1);
            h0 = Space.dot(w, n0);
        }

        /** The wood met dropping onto a spot so far (px) beside a place, or null. */
        @Nullable
        Wood.Hit drop(double[] place, double[] beside) {
            double[] p = Space.add(Space.add(Space.add(place, e1, beside[0] * Space.PX), e2, beside[1] * Space.PX), n0, 6 * Space.PX);
            return wood.cast(p, Space.scale(n0, -1.0), 0.75);
        }

        /** The ways a sole may lie there: flat on the face it met, or as the clip has it. */
        List<double[]> ways(double[] face) {
            List<double[]> out = new ArrayList<>(2);
            double same = Space.dot(face, n0);
            if (same >= Math.cos(Math.toRadians(TILT))) {
                out.add(face);
            }
            if (same < Math.cos(Math.toRadians(5.0))) {
                out.add(n0);
            }
            return out;
        }

        double off(double[] wrist) {
            return (Space.dot(wrist, n0) - h0) / Space.PX;
        }
    }

    /** A hold's grip: the spots round the clip's are dropped onto the wood and seated; the best that touches is taken. */
    @Nullable
    private Grip grip(LegReach leg, int t, int hold, boolean whole) {
        Spot s = new Spot(t, hold);
        for (double[][] ring : new double[][][] {RING, WIDE}) {   // further out only where nothing near holds
            List<Try> tries = new ArrayList<>();
            for (double[] d : ring) {
                Wood.Hit hit = s.drop(s.w, d);
                if (hit == null) {
                    continue;
                }
                for (double[] out : s.ways(hit.normal())) {
                    double[] turned = Space.mul(Space.least(s.n0, out), s.r0);
                    Paw.Seat seat = paws[t].seat(wood, hit.at(), turned, out, true, 16);
                    if (seat.lifted() > 3.0) {
                        continue;
                    }
                    double off = s.off(seat.wrist());
                    double bad = strain(leg, t, seat.wrist(), turned, s.a) + strain(leg, t, seat.wrist(), turned, s.mid)
                            + strain(leg, t, seat.wrist(), turned, s.b);
                    tries.add(new Try(10.0 * bad + d[0] * d[0] + d[1] * d[1] + 0.25 * off * off + 4.0 * seat.lifted(),
                            hit.at(), out, turned));
                }
            }
            tries.sort(Comparator.comparingDouble(Try::score));
            Grip best = null;
            double least = 0;
            for (Try c : tries.subList(0, Math.min(tries.size(), whole ? 8 : 4))) {
                Paw.Seat seat = paws[t].seat(wood, c.at, c.turn, c.out, false, 16);
                if (seat.lifted() > 3.0 || paws[t].gap(wood, seat.wrist(), c.turn, c.out) > 0.45) {
                    continue;
                }
                Grip g = new Grip(seat.wrist(), c.turn, c.out, seat.lifted(), Space.apart(seat.wrist(), s.w) / Space.PX, false);
                if (!whole) {
                    return g;
                }
                double score = score(leg, s, g);
                if (best == null || score < least) {
                    best = g;
                    least = score;
                }
            }
            if (best != null) {
                return best;
            }
        }
        return null;
    }

    /** A grip's worth over its whole hold: his leg's comfort, how far from the stride's spot, how far lifted. */
    private double score(LegReach leg, Spot s, Grip g) {
        double off = s.off(g.wrist), over = strain(leg, s.t, g.wrist, g.turn, s.a, s.b) * 3.0 / (s.b - s.a + 1);
        return 10.0 * over + g.moved * g.moved + 0.25 * off * off + 4.0 * g.lifted;
    }

    void pickGrips(boolean whole) {
        LegReach leg = new LegReach(moves);
        for (int t = 0; t < 4; t++) {
            for (int k = 0; k < holds[t].length; k++) {
                Grip g = grip(leg, t, k, whole);
                if (g == null) {   // no wood fits round the stride's spot: the clip's own place
                    Spot s = new Spot(t, k);
                    g = new Grip(s.w, s.r0, s.n0, 0.0, 0.0, true);
                }
                grips[t][k] = g;
            }
        }
    }

    /** Whether his leg reaches a grip at every tick of its hold, his body where it is now. */
    private boolean inReach(int t, double[] wrist, int a, int b) {
        for (int i = a; i <= b; i++) {
            double d = Space.apart(wrist, middle[i].world(root[t][i])) / Space.PX;
            if (d > LegReach.MOST * span[t][1] || d < span[t][0]) {
                return false;
            }
        }
        return true;
    }

    /** Whether a paw gripping there stays out of his own body at every tick of its hold. */
    private boolean free(int t, double[] wrist, double[] turned, int a, int b) {
        double[] at = paws[t].turned(turned, false), ball = Space.add(wrist, Space.turn(turned, paws[t].middle));
        for (int i = a; i <= b; i++) {
            double[] c = middle[i].model(ball);
            if (!posture[i].nearHimself(c[0], c[1], c[2], paws[t].radius)) {
                continue;
            }
            double[] m = middle[i].turn(), o = Space.sub(wrist, middle[i].at());
            for (int k = 0; k < at.length; k += 3) {
                double x = (o[0] + at[k]) * 16.0, y = (o[1] + at[k + 1]) * 16.0, z = (o[2] + at[k + 2]) * 16.0;
                if (posture[i].insideHimself(m[0] * x + m[3] * y + m[6] * z, m[1] * x + m[4] * y + m[7] * z,
                        m[2] * x + m[5] * y + m[8] * z, 1.0)) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * Grips last: after his last body, each hold his leg cannot reach through, whose paw is inside himself, or that holds
     * past the checks' lines somewhere, looks again: a grip within reach and out of himself is taken where the old one was
     * not, or where his leg is better off. His body is not moved again after.
     */
    void lastGrips() {
        LegReach leg = new LegReach(moves);
        for (int t = 0; t < 4; t++) {
            for (int k = 0; k < holds[t].length; k++) {
                Grip g0 = grips[t][k];
                if (g0.none) {
                    continue;
                }
                int a = holds[t][k][0], b = holds[t][k][1];
                boolean ok = inReach(t, g0.wrist, a, b) && free(t, g0.wrist, g0.turn, a, b);
                double was = strain(leg, t, g0.wrist, g0.turn, a, b);
                if (ok && was <= 0.0) {
                    continue;
                }
                Grip g = lastGrip(leg, t, k, g0);
                if (g != null && (!ok || strain(leg, t, g.wrist, g.turn, a, b) < was)) {
                    grips[t][k] = g;
                }
            }
        }
    }

    /** A place on the wood to a 512th of a block, so one spot met twice is tried once. */
    private record Place(int x, int y, int z) {
        static Place of(double[] p) {
            return new Place((int) Math.rint(p[0] * 512), (int) Math.rint(p[1] * 512), (int) Math.rint(p[2] * 512));
        }
    }

    /** One hold's last look: every half px round its grip and the clip's spot, then the wide ring. */
    @Nullable
    private Grip lastGrip(LegReach leg, int t, int hold, Grip g0) {
        Spot s = new Spot(t, hold);
        Set<Place> seen = new HashSet<>();
        for (int wide = 0; wide < 2; wide++) {
            List<Try> tries = new ArrayList<>();
            for (double[] round : wide == 0 ? new double[][] {g0.wrist, s.w} : new double[][] {s.w}) {
                for (double[] d : wide == 0 ? FINE : WIDE) {
                    Wood.Hit hit = s.drop(round, d);
                    if (hit == null || !seen.add(Place.of(hit.at()))) {
                        continue;
                    }
                    for (double[] out : s.ways(hit.normal())) {
                        double[] turned = Space.mul(Space.least(s.n0, out), s.r0);
                        Paw.Seat seat = paws[t].seat(wood, hit.at(), turned, out, true, 16);
                        if (seat.lifted() <= 3.0 && inReach(t, seat.wrist(), s.a, s.b)) {
                            double off = s.off(seat.wrist()), moved = Space.apart(seat.wrist(), s.w) / Space.PX;
                            tries.add(new Try(moved * moved + 0.25 * off * off + 4.0 * seat.lifted(), hit.at(), out, turned));
                        }
                    }
                }
            }
            tries.sort(Comparator.comparingDouble(Try::score));
            Grip best = null;
            double least = 0;
            for (Try c : tries.subList(0, Math.min(tries.size(), 12))) {
                Paw.Seat seat = paws[t].seat(wood, c.at, c.turn, c.out, false, 16);
                if (seat.lifted() > 3.0 || !inReach(t, seat.wrist(), s.a, s.b)
                        || paws[t].gap(wood, seat.wrist(), c.turn, c.out) > 0.45 || !free(t, seat.wrist(), c.turn, s.a, s.b)) {
                    continue;
                }
                Grip g = new Grip(seat.wrist(), c.turn, c.out, seat.lifted(), Space.apart(seat.wrist(), s.w) / Space.PX, false);
                double score = score(leg, s, g);
                if (best == null || score < least) {
                    best = g;
                    least = score;
                }
            }
            if (best != null) {
                return best;
            }
        }
        return null;
    }

    // ---------------------------------------------------------------- his body

    /** How far a paw's grip lies from its place on his body at a tick of the guide (px, his own axes). */
    private double[] miss(int t, int hold, int i) {
        return Space.sub(guide[i].model(grips[t][hold].wrist), rel0[t][i]);
    }

    /** The turn a grip's wood asks of a paw's sole at a tick of the guide (his own axes). */
    private double[] ask(int t, int hold, int i) {
        return Space.least(Space.unit(sole0[t][i]), Space.unit(guide[i].toModel(grips[t][hold].out)));
    }

    /**
     * What a paw asks of his body at a tick, against the guide: a holding paw wants its grip, and his body square to the
     * wood; between two holds both are eased from the last grip to the next (so his body never jumps as a paw lifts or
     * lands), softer at the middle of the swing.
     */
    private Pull pull(int t, int i) {
        double[] from = rel0[t][i], a = sole0[t][i];
        int w = where[t][i];
        if (w >= 0) {
            Grip g = grips[t][w];
            return new Pull(from, guide[i].model(g.wrist), 1.0, a, guide[i].toModel(g.out), SOLE);
        }
        int k0 = -2 - w, k1 = k0 + 1;   // the holds before and after (either may be missing)
        boolean before = k0 >= 0, after = k1 < holds[t].length;
        if (!before && !after) {
            return new Pull(from, from, SWING, a, a, 0.0);
        }
        if (!before || !after) {
            int k = before ? k0 : k1, j = before ? holds[t][k0][1] : holds[t][k1][0];
            return new Pull(from, Space.add(from, miss(t, k, j)), 1.0, a, Space.turn(ask(t, k, j), a), SOLE);
        }
        int b0 = holds[t][k0][1], a1 = holds[t][k1][0];
        double u = (double) (i - b0) / (a1 - b0), e = Space.smoothstep(0.0, 1.0, u);
        double soft = 1.0 - (1.0 - SWING) * Math.sin(Math.PI * u);
        return new Pull(from, Space.add(from, Space.lerp(miss(t, k0, b0), miss(t, k1, a1), e)), soft, a,
                Space.turn(Space.between(ask(t, k0, b0), ask(t, k1, a1), e), a), SOLE * soft);
    }

    /**
     * His body as smooth curves through the whole climb: his middle's turn and shift against the guide, and his chest's and
     * hips' bends at their soft joints, each fitted to every paw's pull at once; then what he still has in the wood, and
     * each holding leg stretched too far, is pushed out from where it lies, and all is solved again.
     */
    void fitBody() {
        Pull[][] pulls = new Pull[n][4];
        for (int i = 0; i < n; i++) {
            for (int t = 0; t < 4; t++) {
                pulls[i][t] = pull(t, i);
            }
        }
        double[][] r = new double[n][], q = new double[n][3], stiff = new double[2][n];
        Arrays.fill(r, Space.still());
        for (int h = 0; h < 2; h++) {
            bend[h] = r.clone();
            Arrays.fill(stiff[h], 1.0);
        }
        List<List<Push>> push = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            push.add(new ArrayList<>());
        }
        for (int round = 0; round < BODY_ROUNDS; round++) {
            for (int k = 0; k < 2; k++) {
                solveMiddle(pulls, push, r, q);
                for (int h = 0; h < 2; h++) {
                    solveBend(pulls, push, r, q, h, stiff[h]);
                }
            }
            for (int i = 0; i < n; i++) {
                middle[i] = new Stance(guide[i].world(q[i]), Space.mul(guide[i].turn(), r[i]));
            }
            join();
            if (round < BODY_ROUNDS - 1) {   // what was pushed once is kept where it was pushed, so it never springs back
                for (int i = 0; i < n; i++) {
                    stillToMove(i, pulls[i], push.get(i));
                    for (int h = 0; h < 2; h++) {
                        stiff[h][i] *= 1.0 + 3.0 * Math.max(0.0, Space.angle(bend[h][i]) - MOST_BEND) / MOST_BEND;
                    }
                }
            }
        }
    }

    /** What his body as it lies must still move at a tick: each point in the wood out, each leg too long toward its paw. */
    private void stillToMove(int i, Pull[] pulls, List<Push> push) {
        Stance f = middle[i], g = guide[i];
        double[][] back = {Space.atMost(bend[0][i], MOST_BEND), Space.atMost(bend[1][i], MOST_BEND)};
        double[] p = new double[3];
        for (int b = 0; b < moves.keep.length; b++) {
            int bone = moves.keep[b], half = moves.keepHalf[b], all = moves.kinds[bone].length, step = Math.max(1, all / KEEP_POINTS);
            for (int k = 0; k < all; k += step) {
                posture[i].point(bone, k, p);
                double[] w = f.world(p);
                int out = wood.out(w[0], w[1], w[2], true);
                double deep = Wood.deep(out);
                double[] way = Wood.way(out);
                if (deep > AIM && way != null) {   // (none: over 4 px deep, no way out to push it by)
                    push.add(new Push(half, unbent(half, i, back, p), Space.add(g.model(w), g.toModel(way), deep - AIM)));
                }
            }
        }
        for (int t = 0; t < 4; t++) {
            if (!held(t, i) || plain.steps.get(i).tick().loose()[t]) {
                continue;
            }
            int half = moves.legs[t].half();
            double[] s = g.model(f.world(root[t][i])), to = pulls[t].to;
            double d = Space.apart(to, s);
            if (d < 1e-6) {
                continue;
            }
            double[] u = Space.scale(Space.sub(to, s), 1.0 / d);
            double far = d - STRETCH * span[t][1], near = span[t][0] + 0.2 - d;
            if (far > 0.0) {
                push.add(new Push(half, unbent(half, i, back, root[t][i]), Space.add(s, u, far)));
            } else if (near > 0.0) {
                push.add(new Push(half, unbent(half, i, back, root[t][i]), Space.add(s, u, -near)));
            }
        }
    }

    /** A place on him (px) with his chest's or hips' bend taken out. */
    private double[] unbent(int half, int i, double[][] back, double[] p) {
        return half < 0 ? p.clone() : Space.add(joint0[half][i], Space.turnBack(back[half], Space.sub(p, joint0[half][i])));
    }

    private double[] bent(int half, int i, double[] p) {
        return half < 0 ? p : Space.add(joint0[half][i], Space.turn(bend[half][i], Space.sub(p, joint0[half][i])));
    }

    /** His middle's curves, one step: each tick's turn (a small one on top of r) and shift q, the bends as they are. */
    private void solveMiddle(Pull[][] pulls, List<List<Push>> push, double[][] r, double[][] q) {
        Curve c = new Curve(n, 6);
        for (int i = 0; i < n; i++) {
            for (int t = 0; t < 4; t++) {
                int half = moves.legs[t].half();
                Pull p = pulls[i][t];
                double[] v = Space.turn(r[i], bent(half, i, p.from));
                c.point(i, v, Space.sub(p.to, v), p.hard / 256.0, false);
                if (p.soleHard > 0.0) {
                    double[] u = Space.turn(r[i], Space.turn(bend[half][i], p.sole));
                    c.point(i, u, Space.sub(p.soleTo, u), p.soleHard, true);
                }
            }
            for (Push p : push.get(i)) {
                double[] v = Space.turn(r[i], bent(p.half, i, p.from));
                c.point(i, v, Space.sub(p.to, v), KEEP_OUT / 256.0, false);
            }
            double[] w = Space.asWay(r[i]);
            for (int d = 0; d < 3; d++) {
                c.keep(i, d, -w[d], KEEP_TURN);
                c.keep(i, 3 + d, 0.0, 1e-6);
            }
        }
        double[][] x = c.solve();
        for (int i = 0; i < n; i++) {
            r[i] = Space.mul(Space.ofWay(x[i][0], x[i][1], x[i][2]), r[i]);
            q[i] = new double[] {x[i][3], x[i][4], x[i][5]};
        }
    }

    /** A half's bend's curve, one step: each tick's turn of his chest or hips about its joint on his middle. */
    private void solveBend(Pull[][] pulls, List<List<Push>> push, double[][] r, double[][] q, int half, double[] stiff) {
        Curve c = new Curve(n, 3);
        for (int i = 0; i < n; i++) {
            double[] j = joint0[half][i], b = bend[half][i];
            for (int t : moves.halves[half].legs()) {
                Pull p = pulls[i][t];
                bendTo(c, i, j, b, r[i], q[i], p.from, p.to, p.hard / 256.0);
                if (p.soleHard > 0.0) {
                    double[] u = Space.turn(b, p.sole);
                    c.point(i, u, Space.turnBack(r[i], Space.sub(p.soleTo, Space.turn(r[i], u))), p.soleHard, true);
                }
            }
            for (Push p : push.get(i)) {
                if (p.half == half) {
                    bendTo(c, i, j, b, r[i], q[i], p.from, p.to, KEEP_OUT / 256.0);
                }
            }
            double[] w = Space.asWay(b);
            for (int d = 0; d < 3; d++) {
                c.keep(i, d, -w[d], KEEP_BEND * stiff[i]);
            }
        }
        double[][] x = c.solve();
        double[][] out = new double[n][];
        for (int i = 0; i < n; i++) {
            out[i] = Space.mul(Space.ofWay(x[i][0], x[i][1], x[i][2]), bend[half][i]);
        }
        bend[half] = out;
    }

    private static void bendTo(Curve c, int i, double[] j, double[] b, double[] r, double[] q, double[] from, double[] to, double hard) {
        double[] v = Space.turn(b, Space.sub(from, j));
        c.point(i, v, Space.turnBack(r, Space.sub(Space.sub(to, q), Space.turn(r, Space.add(j, v)))), hard, true);
    }

    /** His bones as his chest and hips bend, and each paw's and leg's place on him so. */
    private void join() {
        for (int i = 0; i < n; i++) {
            Moves.Tick tick = plain.steps.get(i).tick();
            double[] own = tick.turns().clone(), rp = middle0[i];
            for (int h = 0; h < 2; h++) {
                Moves.Half half = moves.halves[h];
                double[] d = Space.atMost(bend[h][i], MOST_BEND), j = joint0[h][i];
                int b = half.joint() * 3;
                Space.degrees(Space.mul(Space.mulBack(rp, Space.mul(d, rp)), Space.euler(own[b], own[b + 1], own[b + 2])), 0, own, b);
                for (int t : half.legs()) {
                    rel[t][i] = Space.add(j, Space.turn(d, Space.sub(rel0[t][i], j)));
                    turn[t][i] = Space.mul(d, turn0[t][i]);
                    sole[t][i] = Space.turn(d, sole0[t][i]);
                    root[t][i] = Space.add(j, Space.turn(d, Space.sub(root0[t][i], j)));
                    pole[t][i] = Space.turn(d, tick.pole()[t]);
                }
            }
            turns[i] = own;
            posture[i] = new Posture(moves, own, tick.shifts());
        }
    }

    // ---------------------------------------------------------------- the laid climb

    /** A paw at a tick: the wrist (blocks), the paw's turn, the wood's way out under it. */
    private record Placed(double[] wrist, double[] turn, double[] out) {
    }

    /** A paw between two holds: eased from its last grip to its next against his body, along the clip's own swing. */
    private Placed swing(int t, int i, double wide) {
        int k0 = -2 - where[t][i], k1 = k0 + 1;
        boolean before = k0 >= 0, after = k1 < holds[t].length;
        double[] at = rel[t][i], shift, out, by;
        if (before && after) {
            int b0 = holds[t][k0][1], a1 = holds[t][k1][0];
            double u = (double) (i - b0) / (a1 - b0), e = Space.smoothstep(0.0, 1.0, u);
            shift = Space.lerp(end(t, k0, b0), end(t, k1, a1), e);
            by = Space.between(endTurn(t, k0, b0), endTurn(t, k1, a1), e);
            out = Space.unit(Space.add(grips[t][k0].out, grips[t][k1].out));
            if (wide != 1.0) {   // round his side only so far
                double x = rel[t][b0][0] + (rel[t][a1][0] - rel[t][b0][0]) * u;
                at = new double[] {x + wide * (at[0] - x), at[1], at[2]};
            }
        } else if (before || after) {
            int k = before ? k0 : k1, j = before ? holds[t][k0][1] : holds[t][k1][0];
            shift = end(t, k, j);
            by = endTurn(t, k, j);
            out = grips[t][k].out;
        } else {
            shift = new double[3];
            by = Space.still();
            out = middle[i].toWorld(Space.v(0, 1, 0));
        }
        return new Placed(middle[i].world(Space.add(at, shift)), Space.mul(middle[i].turn(), Space.mul(by, turn[t][i])), out);
    }

    private double[] end(int t, int k, int i) {
        return Space.sub(middle[i].model(grips[t][k].wrist), rel[t][i]);
    }

    private double[] endTurn(int t, int k, int i) {
        return Space.mulByBack(Space.mulBack(middle[i].turn(), grips[t][k].turn), turn[t][i]);
    }

    /**
     * The laid climb, every tick: holding paws on their grips, the others swinging between them, kept out of the wood (out
     * round his side only as far as leaves room, then lifted), his tail lifted off the wood, and each leg solved to its paw.
     */
    List<Laid> laid() {
        Placed[][] paw = new Placed[4][n];
        for (int t = 0; t < 4; t++) {
            for (int i = 0; i < n; i++) {
                if (held(t, i)) {
                    Grip g = grips[t][where[t][i]];
                    paw[t][i] = new Placed(g.wrist, g.turn, g.out);
                } else {
                    paw[t][i] = swing(t, i, 1.0);
                }
            }
            for (int k = 0; k + 1 < holds[t].length; k++) {
                clear(paw[t], t, holds[t][k][1] + 1, holds[t][k + 1][0]);
            }
        }
        double[] lifts = tailLifts();
        List<Laid> out = new ArrayList<>(n);
        LegReach leg = new LegReach(moves);
        for (int i = 0; i < n; i++) {
            double[] own = turns[i].clone();
            for (int k = 0; k < moves.tail.length; k++) {
                own[moves.tail[k] * 3] += moves.tailShare[k] * lifts[i];
            }
            double[][] wrist = new double[4][], turned = new double[4][], ways = new double[4][];
            boolean[] on = new boolean[4];
            for (int t = 0; t < 4; t++) {
                Placed s = paw[t][i];
                wrist[t] = s.wrist;
                turned[t] = s.turn;
                ways[t] = s.out;
                on[t] = held(t, i);
                leg.solve(posture[i], t, middle[i].model(s.wrist), Space.mulBack(middle[i].turn(), s.turn), pole[t][i]);
                for (int d = 0; d < 3 && !on[t]; d++) {
                    leg.paw[d] = Math.max(-HANGS[d], Math.min(HANGS[d], leg.paw[d]));
                }
                leg.into(own, t);
            }
            out.add(new Laid(middle[i], own, wrist, turned, ways, on, plain.steps.get(i).tick().loose()));
        }
        return out;
    }

    private void clear(Placed[] paw, int t, int a, int b) {
        Placed[] best = null;
        double[] need = null;
        double least = 0;
        for (double wide : new double[] {1.0, 0.5, 0.0}) {
            Placed[] got = new Placed[b - a];
            double[] lift = new double[b - a];
            double worst = 0;
            for (int i = a; i < b; i++) {
                if (!plain.steps.get(i).tick().loose()[t]) {
                    Placed s = got[i - a] = swing(t, i, wide);
                    lift[i - a] = paws[t].needLift(wood, s.wrist, s.turn, s.out);
                    worst = Math.max(worst, lift[i - a]);
                }
            }
            if (best == null || worst < least - 1e-9) {
                best = got;
                need = lift;
                least = worst;
            }
            if (worst == 0.0) {
                break;
            }
        }
        for (int i = a; i < b; i++) {
            Placed s = best[i - a];
            if (s != null) {
                double peak = 0;
                for (int j = Math.max(a, i - 2); j <= Math.min(b - 1, i + 2); j++) {
                    peak = Math.max(peak, need[j - a]);
                }
                double lift = Math.max(need[i - a], peak * Math.sqrt(Math.sin(Math.PI * (i - a + 1) / (b - a + 1))));
                paw[i] = new Placed(Space.add(s.wrist, s.out, lift * Space.PX), s.turn, s.out);
            }
        }
    }

    /** How far his tail must lift off the wood at each tick (degrees), eased. */
    private double[] tailLifts() {
        double[] need = new double[n], p = new double[3];
        for (int i = 0; i < n; i++) {
            double[] own = turns[i].clone();
            int lift = 0;
            while (lift < 90) {
                for (int k = 0; k < moves.tail.length; k++) {
                    own[moves.tail[k] * 3] = turns[i][moves.tail[k] * 3] + moves.tailShare[k] * lift;
                }
                if (!tailInWood(new Posture(moves, own, plain.steps.get(i).tick().shifts()), middle[i], p)) {
                    break;
                }
                lift += 5;
            }
            need[i] = lift;
        }
        double[] out = new double[n];
        int reach = (int) (90 / TAIL_RATE) + 1;
        for (int i = 0; i < n; i++) {
            out[i] = Double.NEGATIVE_INFINITY;
            for (int j = Math.max(0, i - reach); j <= Math.min(n - 1, i + reach); j++) {
                out[i] = Math.max(out[i], need[j] - TAIL_RATE * Math.abs(i - j));
            }
        }
        return out;
    }

    private boolean tailInWood(Posture body, Stance at, double[] p) {
        for (int b : moves.tail) {
            for (int k = 0; k < moves.kinds[b].length; k++) {
                body.point(b, k, p);
                double[] w = at.world(p);
                if (Wood.deep(wood.out(w[0], w[1], w[2], false)) > 0.25) {
                    return true;
                }
            }
        }
        return false;
    }

    /** The whole rule, in its order. */
    List<Laid> run() {
        for (int i = 0; i < ROUNDS; i++) {
            pickGrips(false);
            fitBody();
        }
        pickGrips(true);
        fitBody();
        lastGrips();
        return laid();
    }

    /** Each laid tick's faults ({@link ClimbCheck}), and into {@code off} how far out of place the worst of him is (px). */
    int[] faults(List<Laid> laid, double[] off) {
        ClimbCheck check = new ClimbCheck(moves, wood);
        int[] out = new int[n];
        for (int i = 0; i < n; i++) {
            Laid l = laid.get(i);
            double[][] asked = l.wrist.clone();
            for (int t = 0; t < 4; t++) {
                asked[t] = l.loose[t] && !l.holds[t] ? null : asked[t];
            }
            Moves.Tick tick = plain.steps.get(i).tick();
            out[i] = check.faults(new Posture(moves, l.turns, tick.shifts()), l.body, asked, l.out, l.holds, tick.air(), false);
            off[i] = check.off;
        }
        return out;
    }
}

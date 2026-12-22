package com.antcolonies.savanna.climb;

/**
 * A leg solved to put its paw at a place, turned a way: his rig's own sums ({@code tools/honey_badger_anims.py}'s
 * {@code solve_leg_exact}, the two pieces found from their lengths, the elbow or knee toward its pole), and how the leg lies
 * then, for the checks. One object serves many tries in turn: its answers are the last one's.
 */
final class LegReach {
    /** A leg is planned to this share of its length, its wrist inside these turns (degrees): a little inside the checks' lines. */
    private static final double PLAN = 0.94;
    private static final double[] PLAN_WRIST = {88.0, 48.0, 53.0};
    /** A leg never straightens past this share of its length. */
    static final double MOST = 0.985;

    private final Moves moves;
    /** The three bones' degrees. */
    final double[] upper = new double[3], lower = new double[3], paw = new double[3];
    /** The shoulder or hip, elbow or knee, wrist or ankle (px, the model's frame). */
    double[] root, knee, wrist;
    private double[] parentTurn;
    /** How far the elbow or knee is bent (degrees), its way out of the leg's line (px), and how much of that is backward (1 all). */
    double flex, off, backward;

    LegReach(Moves moves) {
        this.moves = moves;
    }

    /** Solves leg t of a body to put its paw's pivot at a place (px, the model's frame), turned so. */
    void solve(Posture body, int t, double[] target, double[] pawTurn, double[] pole) {
        Moves.Leg leg = moves.legs[t];
        double[] rp = body.turn(leg.parent());
        root = Space.add(body.place(leg.parent()), Space.turn(rp, Space.sub(moves.pivot[leg.upper()], moves.pivot[leg.parent()])));
        parentTurn = rp;
        double[] rel = Space.turnBack(rp, Space.sub(target, root)), poleIn = Space.turnBack(rp, pole);
        double l0 = leg.l0(), l1 = leg.l1(), most = (l0 + l1) * MOST, least = Math.abs(l0 - l1) + 0.30, d = Space.len(rel);
        if (d > most && d > 1e-5) {
            rel = Space.scale(rel, most / d);
        } else if (d < least && d > 1e-5) {
            rel = Space.scale(rel, least / d);
        }
        d = Math.max(Space.len(rel), Math.max(Math.abs(l0 - l1) * 1.02, 1e-6));
        double[] line = Space.scale(rel, 1.0 / d);
        double a = (l0 * l0 - l1 * l1 + d * d) / (2 * d), h = Math.sqrt(Math.max(0.0, l0 * l0 - a * a));
        double[] bend = Space.add(Space.scale(line, a), Space.bendWay(poleIn, line), h);
        double[] m = new double[9];
        Space.aim(leg.way0(), Space.unit(bend), m);
        Space.degrees(m, 0, upper, 0);
        Space.aim(leg.way1(), Space.turnBack(m, Space.unit(Space.sub(rel, bend))), m);
        Space.degrees(m, 0, lower, 0);
        double[] r1 = Space.mul(rp, Space.euler(upper[0], upper[1], upper[2]));
        knee = Space.add(root, Space.turn(r1, Space.sub(moves.pivot[leg.lower()], moves.pivot[leg.upper()])));
        double[] r2 = Space.mul(r1, Space.euler(lower[0], lower[1], lower[2]));
        wrist = Space.add(knee, Space.turn(r2, Space.sub(moves.pivot[leg.paw()], moves.pivot[leg.lower()])));
        Space.degrees(Space.mulBack(r2, pawTurn), 0, paw, 0);
    }

    /** Works out {@link #flex}, {@link #off} and {@link #backward} of the leg as solved. */
    void judge() {
        judge(root, knee, wrist, parentTurn);
    }

    void judge(double[] p1, double[] p2, double[] p3, double[] rp) {
        double[] a = Space.sub(p2, p1);
        flex = Math.toDegrees(Math.acos(Math.max(-1.0, Math.min(1.0, Space.dot(Space.unit(a), Space.unit(Space.sub(p3, p2)))))));
        double[] line = Space.unit(Space.sub(p3, p1));
        double[] out = Space.add(a, line, -Space.dot(a, line));
        off = Space.len(out);
        backward = Space.turnBack(rp, out)[2] / (off == 0.0 ? 1.0 : off);
    }

    /** How far the leg reaching a place so is past the checks' lines (0: comfortable). */
    double strain(Posture body, int t, double[] target, double[] pawTurn, double[] pole) {
        solve(body, t, target, pawTurn, pole);
        Moves.Leg leg = moves.legs[t];
        double e = 20.0 * Math.max(0.0, Space.apart(target, root) - PLAN * (leg.l0() + leg.l1()));
        e += 20.0 * Math.max(0.0, Space.apart(wrist, target) - 0.05);
        judge();
        e += Math.max(0.0, flex - 150.0);
        if (off >= 0.3 && backward < -0.25) {
            e += 30.0 + 100.0 * (-0.25 - backward);
        }
        double w = 0.0;
        for (int i = 0; i < 3; i++) {
            w += Math.max(0.0, Math.abs(paw[i]) - PLAN_WRIST[i]);
        }
        return e + w;
    }

    /** Puts the solved leg's degrees into a body's. */
    void into(double[] turns, int t) {
        Moves.Leg leg = moves.legs[t];
        System.arraycopy(upper, 0, turns, leg.upper() * 3, 3);
        System.arraycopy(lower, 0, turns, leg.lower() * 3, 3);
        System.arraycopy(paw, 0, turns, leg.paw() * 3, 3);
    }
}

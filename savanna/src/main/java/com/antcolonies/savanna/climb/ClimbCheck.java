package com.antcolonies.savanna.climb;

/**
 * The checks every pose on the wood must pass ({@code tools/badger_raid_poses.py}'s check and
 * {@code badger_clips.py}'s check_tick), one bit a fault: each leg reaches its paw and bends the right way, each holding paw
 * touches the wood with only its claws in it and does not slide, at least three paws hold, no paw is in his own body, and
 * nothing else of him is in the wood.
 */
final class ClimbCheck {
    static final int REACH = 1, KNEE = 1 << 1, WRIST = 1 << 2, TOUCHING = 1 << 3, PADS = 1 << 4, CLAWS = 1 << 5,
            IN_HIMSELF = 1 << 6, HOLDING = 1 << 7, BODY = 1 << 8, SWINGING = 1 << 9, SLIDES = 1 << 10;
    static final String[] SAID = {"reach", "elbow or knee", "wrist or ankle", "touching", "pads in", "claws in", "in himself",
            "paws holding", "body in the wood", "swinging paw in the wood", "slides"};

    private final Moves moves;
    private final Wood wood;
    private final LegReach leg;
    private final double[] p = new double[3];
    /** Where each paw was the tick before, and whether it held there. */
    private final double[][] last = new double[4][];
    private final boolean[] held = new boolean[4];
    /**
     * How far out of place the worst of him is in the last pose looked at (px): himself in the wood, a paw off its hold or in
     * the wood, a planted paw's slide. The faults' own lines are finer than an eye: most are a belly pressed half a
     * pixel into the bark.
     */
    double off;

    ClimbCheck(Moves moves, Wood wood) {
        this.moves = moves;
        this.wood = wood;
        this.leg = new LegReach(moves);
    }

    /**
     * The faults of a pose: the body posed, where it stands, where each paw was asked to be (blocks; null for one that hangs
     * loose) and the wood's way out under it, which paws hold; air: he is off the wood in this one (no paw need hold).
     */
    int faults(Posture body, Stance at, double[][] asked, double[][] out, boolean[] holds, boolean air, boolean first) {
        int bad = 0, holding = 0;
        off = 0.0;
        for (int t = 0; t < 4; t++) {
            Moves.Leg l = moves.legs[t];
            double[] p1 = body.place(l.upper()), p2 = body.place(l.lower()), p3 = body.place(l.paw());
            double miss = asked[t] == null ? 0.0 : Space.apart(p3, at.model(asked[t]));
            off = Math.max(off, miss);
            bad |= miss > 0.05 ? REACH : 0;
            leg.judge(p1, p2, p3, body.turn(l.parent()));
            if (leg.flex > 150.0 || leg.off >= 0.3 && leg.backward < -0.25) {
                bad |= KNEE;
            }
            int w = l.paw() * 3;
            if (Math.abs(body.turns[w]) > 90.5 || Math.abs(body.turns[w + 1]) > 50 || Math.abs(body.turns[w + 2]) > 55) {
                bad |= WRIST;
            }
            byte[] kinds = moves.kinds[l.paw()];
            double near = 3.0, pad = 0.0, claw = 0.0, deep = 0.0;
            for (int k = 0; k < kinds.length; k++) {
                body.point(l.paw(), k, p);
                if ((bad & IN_HIMSELF) == 0 && body.insideHimself(p[0], p[1], p[2], 1.0)) {
                    bad |= IN_HIMSELF;
                }
                world(at);
                if (holds[t]) {
                    double h = wood.height(p[0], p[1], p[2], out[t]);
                    near = Math.min(near, h);
                    if (kinds[k] == Moves.PAD) {
                        pad = Math.max(pad, -h);
                    } else if (kinds[k] == Moves.CLAW) {
                        claw = Math.max(claw, -h);
                    }
                } else {
                    deep = Math.max(deep, Wood.deep(wood.out(p[0], p[1], p[2], false)));
                }
            }
            if (holds[t]) {
                holding++;
                off = Math.max(off, Math.max(near, pad));
                bad |= (near > 0.5 ? TOUCHING : 0) | (pad > 0.1 ? PADS : 0) | (claw > 0.9 ? CLAWS : 0);
            } else {
                off = Math.max(off, deep);
                bad |= deep > 0.3 ? SWINGING : 0;
            }
            double[] got = at.world(p3);
            double slid = last[t] != null && held[t] && holds[t] ? Space.apart(got, last[t]) / Space.PX : 0.0;
            off = Math.max(off, slid);
            bad |= slid > 0.15 ? SLIDES : 0;
            last[t] = got;
            held[t] = holds[t];
            if (first && bad != 0) {
                return bad;
            }
        }
        if (!air && holding < (holds[2] || holds[3] ? 3 : 2)) {   // both hind feet off: the front pair hangs on
            bad |= HOLDING;
        }
        return bad | (bodyInWood(body, at) ? BODY : 0);
    }

    private void world(Stance at) {
        double x = p[0], y = p[1], z = p[2];
        double[] m = at.turn(), a = at.at();
        p[0] = a[0] + Space.PX * (m[0] * x + m[1] * y + m[2] * z);
        p[1] = a[1] + Space.PX * (m[3] * x + m[4] * y + m[5] * z);
        p[2] = a[2] + Space.PX * (m[6] * x + m[7] * y + m[8] * z);
    }

    /** Whether anything of him but his paws is more than 0.3 px in the wood or the wax (a forearm or shin 0.5). */
    private boolean bodyInWood(Posture body, Stance at) {
        boolean in = false;
        for (int b = 0; b < moves.bones; b++) {
            double allow = 0.3;
            boolean paw = false;
            for (Moves.Leg l : moves.legs) {
                paw |= l.paw() == b;
                allow = l.lower() == b ? 0.5 : allow;
            }
            if (paw) {
                continue;
            }
            for (int k = 0; k < moves.kinds[b].length; k++) {
                body.point(b, k, p);
                world(at);
                double deep = Wood.deep(wood.out(p[0], p[1], p[2], true));
                off = Math.max(off, deep);
                in |= deep > allow;
            }
        }
        return in;
    }

    static String said(int faults) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < SAID.length; i++) {
            if ((faults >> i & 1) != 0) {
                b.append(b.isEmpty() ? "" : ", ").append(SAID[i]);
            }
        }
        return b.toString();
    }
}

package com.antcolonies.savanna.climb;

import java.util.ArrayList;
import java.util.List;

/**
 * The whole climb laid end to end from the ready-made clips on a plain tree sized to the real one (the offline
 * {@code whole}, {@code std_line} and {@code prepare} of {@code tools/badger_clips.py} and {@code badger_lay.py}), and how every
 * place on that tree lies on the real one: a straight trunk with one flat face, and (or not) a limb leaving its top edge.
 */
final class PlainClimb {
    /** How far ahead of his middle his front paws reach on the limb (blocks): his walk ends this short of his way's end. */
    private static final double AHEAD = 0.6;

    /** A tick of the climb on the plain tree: which clip it is of, and its body and paws in the plain tree's world. */
    record Step(String clip, Moves.Tick tick, Stance body, double[][] wrist, double[][] paw, double[][] out) {
    }

    final Moves moves;
    final List<Step> steps = new ArrayList<>();
    /** The plain tree's edge height, and how many hitches up, limb steps, and hitches down the climb has. */
    double height;
    int up, limb, down;
    /** The plain tree's line and the real one's, and which lengths on them belong together. */
    Rail plain, real;
    double[][] marks;

    private PlainClimb(Moves moves) {
        this.moves = moves;
    }

    /** The climb for a real tree's way, pausing so many ticks at its end. */
    static PlainClimb on(Moves moves, ClimbWay.Route way, int pause) {
        PlainClimb c = new PlainClimb(moves);
        Rail real = c.real = way.rail();
        double foot = real.locate(way.foot()), end = real.length - AHEAD;
        double[] low = Space.v(-1.0, 0.375, 0.0);
        if (way.edge() == null) {   // up the bark to beside the comb: a plain trunk, sized so his stop lands at the way's end
            double h = 0.375 + (end - foot);
            double[] stop = null;
            for (int i = 0; i < 2; i++) {
                c.lay(h, 0, pause, false);
                stop = c.steps.stream().filter(s -> s.clip.equals(PAUSE)).findFirst().orElseThrow().body.at();
                h += (end - foot) - (stop[1] - 0.375);
            }
            c.line(0);
            c.marks = new double[][] {{c.plain.locate(low), foot}, {c.plain.locate(stop), end}};
            return c;
        }
        double edge = real.locate(way.edge());
        Moves.Clip limb = moves.clips.get(Moves.LIMB);
        int n = (int) Math.max(0, Math.rint((end - edge - moves.limbStart) / Space.len(limb.advance().at())));
        c.lay(0.375 + (edge - foot), n, pause, true);
        Stance top = c.limbAt(moves.limbStart);
        for (int i = 0; i < n; i++) {
            top = top.out(limb.advance());
        }
        c.line(Space.apart(top.at(), c.edge()) + 1.2);
        c.marks = new double[][] {{c.plain.locate(low), foot}, {c.plain.locate(c.edge()), edge}, {c.plain.locate(top.at()), end}};
        return c;
    }

    static final String PAUSE = "pause", LIMB_BACK = "limb_back", HAUL_DOWN = "haul_down";

    private double[] edge() {
        return Space.v(-1.0, height, 0.0);
    }

    private double[] along() {
        double a = Math.toRadians(moves.angle);
        return Space.v(Math.cos(a), Math.sin(a), 0.0);
    }

    private double[] square() {
        double a = Math.toRadians(moves.angle);
        return Space.v(-Math.sin(a), Math.cos(a), 0.0);
    }

    /** The limb's shape s blocks along its top from the edge. */
    private Stance limbAt(double s) {
        return Stance.of(Space.add(edge(), along(), s), along(), square());
    }

    /** The west face's shape at a height. */
    private static Stance faceAt(double y) {
        return Stance.of(Space.v(-1.0, y, 0.0), Space.v(0, 1, 0), Space.v(-1, 0, 0));
    }

    /** Lays the clips on a plain tree about h blocks to its edge (a little taller, so the hitches end at the haul). */
    private void lay(double h, int limbs, int pause, boolean hasLimb) {
        steps.clear();
        Moves.Clip climb = moves.clips.get(Moves.UP), walk = moves.clips.get(Moves.LIMB), fall = moves.clips.get(Moves.DOWN);
        double stride = climb.shape().out(climb.advance()).at()[1] - climb.shape().at()[1];
        double haul = moves.haulStart + (h - moves.height);
        up = (int) Math.max(0, Math.rint((haul - moves.upStart) / stride));
        limb = hasLimb ? limbs : 0;
        height = h + (moves.upStart + up * stride - haul);
        Stance dn = moves.clips.get(Moves.TURN).downFrom().moved(0, height - moves.height, 0);
        Stance bottom = moves.clips.get(Moves.HOP).shape();
        double drop = dn.out(fall.advance()).at()[1] - dn.at()[1], far = bottom.at()[1] - dn.at()[1];
        down = (int) Math.max(1, Math.rint(far / drop));
        double scale = far / (down * drop);
        put(Moves.REAR, faceAt(0.0), 1.0, false);
        put(Moves.START, faceAt(0.0), 1.0, false);
        Stance s = climb.shape();
        for (int i = 0; i < up; i++) {
            put(Moves.UP, s, 1.0, false);
            s = s.out(climb.advance());
        }
        Stance edge = faceAt(height);
        if (hasLimb) {
            put(Moves.HAUL, edge, 1.0, false);
            List<Stance> shapes = new ArrayList<>();
            s = limbAt(moves.limbStart);
            for (int i = 0; i < limb; i++) {
                shapes.add(s);
                put(Moves.LIMB, s, 1.0, false);
                s = s.out(walk.advance());
            }
            wait(walk.ticks()[0], s, pause);
            for (int i = limb - 1; i >= 0; i--) {
                put(LIMB_BACK, shapes.get(i), 1.0, true);
            }
            put(HAUL_DOWN, edge, 1.0, true);
        } else {
            wait(moves.clips.get(Moves.HAUL).ticks()[0], edge, pause);
        }
        put(Moves.TURN, edge, 1.0, false);
        steps.remove(steps.size() - moves.clips.get(Moves.TURN).ticks().length);   // its first tick is the one he stands in
        s = dn;
        Stance on = new Stance(Space.scale(fall.advance().at(), scale), fall.advance().turn());
        for (int i = 0; i < down; i++) {
            put(Moves.DOWN, s, scale, false);
            s = s.out(on);
        }
        put(Moves.HOP, bottom, 1.0, false);
    }

    private void wait(Moves.Tick t, Stance shape, int ticks) {
        Step s = step(PAUSE, t, shape, t.body());
        for (int i = 0; i < ticks; i++) {
            steps.add(s);
        }
    }

    private void put(String name, Stance shape, double scale, boolean back) {
        Moves.Clip c = moves.clips.get(name.equals(LIMB_BACK) ? Moves.LIMB : name.equals(HAUL_DOWN) ? Moves.HAUL : name);
        int n = c.ticks().length;
        for (int i = 0; i < n; i++) {
            Moves.Tick t = c.ticks()[back ? n - 1 - i : i];
            Stance body = t.body();
            if (c.advance() != null && scale != 1.0) {   // a loop stretched along its stride: each tick moved by its share of it
                body = new Stance(Space.add(body.at(), c.advance().at(), (scale - 1.0) * i / n), body.turn());
            }
            steps.add(step(name, t, shape, body));
        }
    }

    private static Step step(String name, Moves.Tick t, Stance shape, Stance body) {
        double[][] wrist = new double[4][], paw = new double[4][], out = new double[4][];
        for (int i = 0; i < 4; i++) {
            wrist[i] = shape.out(t.wrist()[i]);
            paw[i] = Space.mul(shape.turn(), t.paw()[i]);
            out[i] = shape.toWorld(t.out()[i]);
        }
        return new Step(name, t, shape.out(body), wrist, paw, out);
    }

    /** The plain tree's line, laid as a real tree's is: the ground before the face, up its middle, so far up the limb's top. */
    private void line(double limbTo) {
        List<double[]> pts = new ArrayList<>(), backs = new ArrayList<>();
        double[] up = Space.v(0, 1, 0), west = Space.v(-1, 0, 0), d = along(), n = square(), e = edge();
        for (int j = 8; j > 0; j--) {
            double far = (ClimbWay.LEAD + 0.5) * j / 8;
            if (far <= ClimbWay.LEAD) {
                pts.add(Space.v(-1.125 - far, 0, 0));
                backs.add(up);
            }
        }
        pts.add(Space.v(-1.125, 0, 0));
        backs.add(up);
        for (double y = 0.375; y < height; y += 0.25) {
            pts.add(Space.v(-1.0, y, 0));
            backs.add(west);
        }
        for (double s = 0.125; s < limbTo; s += 0.25) {
            pts.add(Space.add(e, d, s));
            backs.add(n);
        }
        // the trunk two blocks thick, the limb a beam leaving its west edge, the ground under it all
        double long0 = limbTo > 0 ? limbTo - 1.2 + 1.5 : 0;
        plain = new Rail(moves, (x, y, z) -> {
            if (y < 0 || Math.abs(x) < 1 && y < height && Math.abs(z) < 1) {
                return true;
            }
            double a = (x - e[0]) * d[0] + (y - e[1]) * d[1], b = (x - e[0]) * n[0] + (y - e[1]) * n[1];
            return a > 0 && a < long0 && b < 0 && b > -moves.thick && Math.abs(z) < moves.wide / 2;
        }, pts, backs);
    }

    /** The length along the real line that a length along the plain one belongs to. */
    private double onReal(double s) {
        double[][] m = marks;
        if (s <= m[0][0]) {
            return m[0][1] + s - m[0][0];
        }
        for (int i = 1; i < m.length; i++) {
            if (s <= m[i][0]) {
                return m[i - 1][1] + (s - m[i - 1][0]) * (m[i][1] - m[i - 1][1]) / (m[i][0] - m[i - 1][0]);
            }
        }
        return m[m.length - 1][1] + s - m[m.length - 1][0];
    }

    /** A stance on the plain tree moved onto the real one. */
    Stance bent(Stance s) {
        double on = plain.locate(s.at());
        Rail.Spot a = plain.at(on), b = real.at(onReal(on));
        double[] from = a.turn(), to = b.turn();
        return new Stance(Space.add(b.at(), Space.turn(to, Space.turnBack(from, Space.sub(s.at(), a.at())))),
                Space.mul(Space.mulByBack(to, from), s.turn()));
    }
}

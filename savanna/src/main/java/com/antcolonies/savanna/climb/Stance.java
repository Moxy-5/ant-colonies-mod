package com.antcolonies.savanna.climb;

/**
 * Where the model is in the world: its origin (blocks) and which way its x, y and z go (the turn's columns). The
 * model's own places are in pixels, 16 to a block, its head toward -z and its back toward +y.
 */
record Stance(double[] at, double[] turn) {
    /** At a point, the head toward fwd, the back toward back (squared to the head). */
    static Stance of(double[] at, double[] fwd, double[] back) {
        double[] f = Space.unit(fwd);
        double[] y = Space.unit(Space.add(back, f, -Space.dot(back, f)));
        double[] z = Space.scale(f, -1.0);
        return new Stance(at.clone(), Space.axes(Space.cross(y, z), y, z));
    }

    /** A model point (px) in the world (blocks). */
    double[] world(double[] p) {
        return Space.add(at, Space.turn(turn, p), Space.PX);
    }

    /** A world point (blocks) in the model (px). */
    double[] model(double[] p) {
        return Space.scale(Space.turnBack(turn, Space.sub(p, at)), 16.0);
    }

    double[] toModel(double[] way) {
        return Space.turnBack(turn, way);
    }

    double[] toWorld(double[] way) {
        return Space.turn(turn, way);
    }

    /** A place given in this stance's own axes, in blocks (a clip's places against its shape). */
    double[] out(double[] p) {
        return Space.add(at, Space.turn(turn, p));
    }

    /** The stance given in this one's axes (blocks). */
    Stance out(Stance s) {
        return new Stance(out(s.at), Space.mul(turn, s.turn));
    }

    /** Moved by blocks, its turn kept. */
    Stance moved(double x, double y, double z) {
        return new Stance(Space.v(at[0] + x, at[1] + y, at[2] + z), turn);
    }
}

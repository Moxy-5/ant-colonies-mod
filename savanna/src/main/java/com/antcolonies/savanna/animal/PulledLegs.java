package com.antcolonies.savanna.animal;

import org.joml.Vector3d;

/** Drawing only: how far each leg is drawn to the jaws that hold it, and where those jaws are ({@code client/HeldLegs}). */
public final class PulledLegs {
    /** 0: as its clip has it, 1: right at the jaws. */
    public final double[] share;
    /** Where the jaws are, or were as they opened (the model's own space, model pixels). */
    public final Vector3d[] at;
    /** When it was last drawn (its ticks; -1: never). */
    public double drawn;

    /** {@code held}: what is held as it is first drawn is right at the jaws at once (a dead bug that has just been swapped for its body in pieces). */
    public PulledLegs(int legs, boolean held) {
        share = new double[legs];
        at = java.util.stream.Stream.generate(Vector3d::new).limit(legs).toArray(Vector3d[]::new);
        drawn = held ? -1.0 : 0.0;
    }
}

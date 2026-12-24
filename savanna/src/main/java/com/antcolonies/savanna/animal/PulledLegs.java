package com.antcolonies.savanna.animal;

import org.joml.Vector3d;

/** Drawing only: how far each of six legs is drawn to the jaws that hold it, and where those jaws are ({@code client/HeldLegs}). */
public final class PulledLegs {
    /** 0: as its clip has it, 1: right at the jaws. */
    public final double[] share = new double[6];
    /** Where the jaws are, or were as they opened (the model's own space, model pixels). */
    public final Vector3d[] at = {new Vector3d(), new Vector3d(), new Vector3d(), new Vector3d(), new Vector3d(), new Vector3d()};
    /** When it was last drawn (its ticks). */
    public double drawn;
}

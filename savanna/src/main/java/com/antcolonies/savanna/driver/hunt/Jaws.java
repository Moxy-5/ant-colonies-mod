package com.antcolonies.savanna.driver.hunt;

import net.minecraft.world.phys.Vec3;

/** The driver ants that have a small creature by its legs, as that creature feels them: what its defence works on ({@link Catch}). */
public interface Jaws {
    /** Whether jaws have closed on that leg (left front, right front, and so on to the right hind one). */
    boolean has(int leg);

    /** So long they have held it down in all, and so long it has been working itself loose this time (ticks). */
    int heldFor();

    int looseFor();

    /** How often it tore loose. */
    int tears();

    /** Whoever has that leg is thrown off, or lets go, and plays that clip. */
    void throwOff(int leg, String act);

    /** The middle of those who have it. */
    Vec3 middle();
}

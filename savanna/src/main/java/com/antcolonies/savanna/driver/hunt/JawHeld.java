package com.antcolonies.savanna.driver.hunt;

import com.antcolonies.savanna.animal.PulledLegs;
import net.minecraft.world.phys.Vec3;

/** Something with legs that driver ants may have in their jaws, alive or dead: what {@code client/HeldLegs} must know to draw each held foot there. */
public interface JawHeld {
    /** Null: nobody ever has it by a leg. */
    @org.jetbrains.annotations.Nullable
    PreyBug preyBug();

    /** Whose jaws have that leg (her number in the game, 0: nobody's); both sides. */
    int pulledBy(int leg);

    PulledLegs pulledLegs();

    /** How big it is drawn (1: its kind's usual size). */
    double drawnSize();

    Vec3 drawnAt(float partialTick);

    float drawnYaw(float partialTick);

    /** Its ticks, for how long a leg has been held. */
    int ticks();
}

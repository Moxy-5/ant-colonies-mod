package com.antcolonies.speed;

/**
 * Land that is held anyway is not asked for again.
 *
 * <p>Minecraft remembers the last four chunks it was asked for; for any other it writes itself a ticket on that chunk ("keep
 * it one more tick"), goes through the chunk's making to find it finished, and strikes the ticket out again a tick later.
 * With many animals and the spawner jumping about the land this happens over a thousand times a tick, nearly always for land
 * a player's own ticket holds. There the finished chunk is now handed over at once. Land at the very edge (held by nothing
 * stronger than such a one-tick ticket could) goes Minecraft's own way, so whatever a touch kept loaded it still keeps.
 *
 * <p>Switched in by {@code mixin/HeldLandMixin}.
 */
public final class HeldLand {
    /** Whether held land is handed over at once (false: Minecraft's own way). */
    public static boolean on = !Boolean.getBoolean("antcolonies.heldLandOff");
    /** The weakest ticket level a finished chunk can have, the one a touch gives: anything under it is held by more. */
    public static final int TOUCH = 33;

    private HeldLand() {
    }
}

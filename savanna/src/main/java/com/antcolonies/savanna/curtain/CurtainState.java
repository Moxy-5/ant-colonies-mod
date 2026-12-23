package com.antcolonies.savanna.curtain;

import org.joml.Vector3f;

/**
 * What a living curtain is doing, as few numbers as {@link CurtainMotion} needs to say where each of its ants is at any
 * moment: the server and every player's game work the same places out from it, so no ant's movement is sent.
 *
 * @param from       how many hung before the last change
 * @param to         how many shall hang now
 * @param changeAt   when that change began (game time, ticks)
 * @param dropAt     when it was last frightened and let go (game time), or {@link #NEVER}
 * @param dropPoint  where the fright came from (in the room)
 * @param missing    the roof's blocks that are gone, a bit each ({@link #roofCell}): nobody hangs under them
 * @param fell       of those, the ones whose breaking was the fright: who hung there falls with the rest
 * @param mended     the roof's blocks that were put back at {@code mendedAt}
 * @param passingFrom who comes and goes ({@link CurtainMotion#passing}) set off after this (game time)
 */
public record CurtainState(int from, int to, long changeAt, long dropAt, Vector3f dropPoint, int missing, int fell, int mended, long mendedAt, long passingFrom) {
    public static final long NEVER = Long.MIN_VALUE;
    public static final int COLUMNS = 4, ROWS = 3;

    public static CurtainState still(int ants) {
        return new CurtainState(ants, ants, 0, NEVER, new Vector3f(), 0, 0, 0, 0, NEVER);
    }

    /** The roof block over a place in the room: its bit in {@link #missing}. */
    public static int roofCell(float x, float z) {
        int column = Math.clamp((int) Math.floor(x + COLUMNS / 2.0F), 0, COLUMNS - 1);
        int row = Math.clamp((int) Math.floor(z + ROWS / 2.0F), 0, ROWS - 1);
        return row * COLUMNS + column;
    }

    public boolean dropping() {
        return dropAt != NEVER;
    }
}

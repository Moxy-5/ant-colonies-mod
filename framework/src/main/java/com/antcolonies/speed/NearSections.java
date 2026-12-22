package com.antcolonies.speed;

import java.util.function.LongPredicate;

import net.minecraft.core.SectionPos;
import net.minecraft.world.phys.AABB;

/**
 * Who is near: only the cubes of land near are looked into.
 *
 * <p>Minecraft keeps the animals by 16-block cube of land. Asked who is in a box, it goes through every cube with
 * anything in it from the world's north end to its south end along each 16-block strip the box touches, and picks out those near.
 * Every animal asks at least once a tick (who pushes me), colonies many times. Here the few cubes near are looked up by their place, in
 * the very order Minecraft would have come to them, so the answer is the same down to its order.
 *
 * <p>Switched in by {@code mixin/NearSectionsMixin}, on the server and on the player's side.
 */
public final class NearSections {
    /** Whether the cubes are looked up (false: Minecraft's own way). */
    public static boolean on = !Boolean.getBoolean("antcolonies.nearSectionsOff");
    /** A box over more cubes than this goes Minecraft's own way: so many look-ups cost as much. */
    private static final int MOST = 64;

    private NearSections() {
    }

    /**
     * The cubes a box can have something in (Minecraft's own margins), in its order: by x, then z, then y, with those
     * under nought after the others (it sorts by the packed place). False: too many, nothing was done.
     *
     * @param stop asked for each cube's packed place; true ends the round
     */
    public static boolean each(AABB box, LongPredicate stop) {
        int x0 = SectionPos.posToSectionCoord(box.minX - 2.0), x1 = SectionPos.posToSectionCoord(box.maxX + 2.0);
        int y0 = SectionPos.posToSectionCoord(box.minY - 4.0), y1 = SectionPos.posToSectionCoord(box.maxY);
        int z0 = SectionPos.posToSectionCoord(box.minZ - 2.0), z1 = SectionPos.posToSectionCoord(box.maxZ + 2.0);
        if ((long) (x1 - x0 + 1) * (y1 - y0 + 1) * (z1 - z0 + 1) > MOST || x1 - x0 >= MOST || y1 - y0 >= MOST || z1 - z0 >= MOST) {
            return false;
        }
        for (int x = x0; x <= x1; x++) {
            for (int z = first(z0, z1), i = z0; i <= z1; i++, z = next(z, z0, z1)) {
                for (int y = first(y0, y1), j = y0; j <= y1; j++, y = next(y, y0, y1)) {
                    if (stop.test(SectionPos.asLong(x, y, z))) {
                        return true;
                    }
                }
            }
        }
        return true;
    }

    private static int first(int from, int to) {
        return from < 0 && to >= 0 ? 0 : from;
    }

    private static int next(int at, int from, int to) {
        return at == to ? from : at + 1;
    }
}

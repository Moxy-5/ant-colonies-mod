package com.antcolonies.cubes;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * A soil block that is told when it has been dug away in cubes ({@link CutSoils}), or by a player who took the rest of a cut one.
 * Taken whole, it hears of it as any block does. Insects that take whole blocks out of the world tell nobody.
 */
public interface DugAway {
    /** Nothing of it is left at {@code pos} now. */
    void dugAway(ServerLevel level, BlockPos pos);
}

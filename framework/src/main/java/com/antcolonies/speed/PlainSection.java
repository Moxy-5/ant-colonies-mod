package com.antcolonies.speed;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A 16-block cube of land that remembers whether it may hold a block that reaches out of its own cell (a fence, a wall, a
 * moving piston). Put on Minecraft's sections by {@code mixin/PlainSectionMixin};
 * asked by {@link PlainGround}.
 */
public interface PlainSection {
    /** False only when no block in it reaches out of its cell. Looked up in the section's list of kinds once, then kept until such a block is set. */
    boolean antcolonies$mayReachOut();

    /** The blocks a search for what stands in the way looks for one cell further out: exactly the two questions it asks of a cell there. */
    static boolean reachesOut(BlockState state) {
        return state.hasLargeCollisionShape() || state.is(Blocks.MOVING_PISTON);
    }
}

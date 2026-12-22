package com.antcolonies.savanna.block.bush;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A plant drawn whole by its root block, with {@link PlantGuardBlock}s keeping the blocks round and over it that its
 * model reaches into (the raisin bush, the river lily, the impala lily): what a guard asks its plant.
 */
public interface GuardedPlant {
    /**
     * The plant's outline seen from the block at (ox, oy, oz) from its root block (a guard there), in that block's own
     * coordinates: the whole plant's, so it is outlined and clicked as one wherever it is pointed at.
     */
    VoxelShape outlineFrom(BlockState root, int ox, int oy, int oz);

    /** Whether the guard at (ox, oy, oz) from the root is a wall to routes (the raisin bush's all are; a lily's trunk). */
    default boolean guardWall(BlockState root, int ox, int oy, int oz) {
        return false;
    }

    /** Something walked into one of its guards. */
    default void insideGuard(BlockState root, Entity entity) {
    }
}

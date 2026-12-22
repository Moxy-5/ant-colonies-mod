package com.antcolonies.savanna.block.plant;

import java.util.List;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * A plant the honey bees forage at (the bees' plan {@code docs/plans/honey-bees-game.md}, stage 2): how much of it is in
 * flower now, read by a hive's look round its land ({@code bee/FlowerSurvey}). Answered by a plant's root block only
 * (its guards answer nothing, so a plant counts once). A new flowering plant joins the bees' food by answering it.
 */
public interface Blooming {
    /** A plant with a few flowers open (a woodland flower, a lily, the lotus, the horned melon's vine). */
    int FLOWER = 1;
    /** A bush or the impala lily covered in flowers (my pick: three flowers' worth). */
    int BUSH = 3;

    /** Its flower points now: 0 out of flower, else {@link #FLOWER} or {@link #BUSH}. */
    int blooms(BlockState state);

    /**
     * Where a bee lands on it to sip (stage 3): its open flowers' middles, in blocks from its root block's lowest corner
     * (none out of flower). A plant with flower perches answers with theirs; any other, the middle of its block.
     */
    default List<Vec3> flowers(BlockState state) {
        return blooms(state) > 0 ? List.of(new Vec3(0.5, 0.5, 0.5)) : List.of();
    }
}

package com.antcolonies.savanna.block.plant;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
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
     * Whether the death's-head hawk moth drinks at this plant when it is in flower ({@code DeathsHeadHawkMothEntity}): the
     * river lily, the flame lily, the black thorn and the sickle bush.
     */
    default boolean feedsMoths() {
        return false;
    }

    /** Whether the moth finds nectar in it now, at its {@link #flowers}. */
    default boolean nightNectar(BlockState state) {
        return feedsMoths() && blooms(state) > 0;
    }

    /** This plant a sip of nectar less (as it is, where no sip empties it: a bush in flower). */
    default BlockState sipped(BlockState state) {
        return state;
    }

    /** A sip of nectar taken from the plant whose root block is at pos (a moth at one of its flowers): whether there was one. */
    static boolean sip(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof Blooming plant) || !plant.nightNectar(state)) {
            return false;
        }
        BlockState left = plant.sipped(state);
        if (left != state) {
            level.setBlock(pos, left, Block.UPDATE_CLIENTS);
        }
        return true;
    }

    /**
     * Where a bee lands on it to sip (stage 3): its open flowers' middles, in blocks from its root block's lowest corner
     * (none out of flower). A plant with flower perches answers with theirs; any other, the middle of its block.
     */
    default List<Vec3> flowers(BlockState state) {
        return blooms(state) > 0 ? List.of(new Vec3(0.5, 0.5, 0.5)) : List.of();
    }
}

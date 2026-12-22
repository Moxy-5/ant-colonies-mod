package com.antcolonies.savanna.animal;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What the players' computers need to draw a cloud of bees (the bees' plan {@code docs/plans/honey-bees-game.md}, stages
 * 4 and 6): the one way a swarm is drawn ({@code client/bee/SwarmRenderer}) and buzzes ({@code client/SwarmBuzzSound}),
 * whichever mind moves it: an angry hive's chase ({@link AngryBeeSwarm}) or a calm swarm's journey to a new home
 * ({@link BeeSwarm}). The cloud's middle is its entity's own place.
 */
public interface SwarmCloud {
    /** How its bees are drawn now: a warning's tight ring, pouring off their slots, out in the cloud, landing, settled. */
    byte WARN = 0, POUR = 1, OUT = 2, LAND = 3, SETTLED = 4;

    byte cloudLook();

    /** How many bees it holds now. */
    int bees();

    /** How many of its first bees were already in the air when it poured (a warning's guards). */
    default int warned() {
        return 0;
    }

    /** Its bees on the warning's tighter ring, sitting a bee's thickness proud of a wall that still shows them. */
    default boolean tight() {
        return false;
    }

    /** Whether it is angry (its buzz). */
    boolean angry();

    /** Its buzz on the players' computers (the client's own object, unknown here), or null before it has one. */
    @Nullable
    Object clientBuzz();

    void clientBuzz(Object buzz);

    /** How long since its look last changed, on the players' computers (ticks). */
    int stateAge();

    /** The hive whose slots its bees pour off or land on now (its upper block). */
    BlockPos slotsAt();

    /** That hive's state to read the slots from (the block may already have changed), or null for none. */
    @Nullable
    BlockState slotsState(Level level);

    /** Whether every bee of that hive pours (a whole colony leaving), not only its launchers. */
    default boolean allSlots() {
        return false;
    }
}

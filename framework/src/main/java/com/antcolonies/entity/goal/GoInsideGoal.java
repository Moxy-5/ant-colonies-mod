package com.antcolonies.entity.goal;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.colony.Colony;
import com.antcolonies.entity.AbstractAntEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.Level;

/**
 * An insect whose colony keeps a schedule (termites: out only at night and in the rain) and that is still outside when
 * it is time to stay in goes back inside: to the nearest spot inside the nest or the mound past the doorway (through a
 * foraging hole while one is open, otherwise any way in there is, such as a chimney), never stopping in the doorway itself.
 * An insect that keeps to the rooms ({@link AbstractAntEntity#restsInRooms}) goes on down into a room, and one inside
 * but out of the rooms (in the shaft or a tunnel) is taken there too.
 */
public class GoInsideGoal extends Goal {
    /** If it is not inside after this long (ticks) it stops trying for now (it tries again a little later). */
    private static final int GIVE_UP_TICKS = 1200;
    /** After finding no way in, it waits this long (ticks) before looking again (a nest not dug yet has no inside). */
    private static final int RETRY_TICKS = 200;

    private final AbstractAntEntity ant;
    /** The walk in (with no way in it waits a while before looking again, see {@link #nextTry}). */
    private final Errand<BlockPos> errand;
    @Nullable
    private Colony colony;
    private int ticks;
    /** The game time before which it does not look for a way in again (after it found none). */
    private long nextTry;

    public GoInsideGoal(AbstractAntEntity ant) {
        this.ant = ant;
        this.errand = new Errand<>(ant);
        setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        if (ant.getRandom().nextInt(10) != 0) return false;
        colony = ant.getColony();
        if (colony == null || (ant.mayGoOut() && !(ant.restsNearEntrance() > 0 && ant.isIdle())
                && !colony.foodMap().needsToReport(ant))) {
            return false;
        }
        Level level = ant.level();
        if (level.getGameTime() < nextTry) {
            return false;
        }
        Set<BlockPos> rooms = ant.restsInRooms() ? new HashSet<>(colony.nest().getAllRoomCells(level)) : Set.of();
        if (rooms.isEmpty() ? colony.nest().isHomeDestination(level, ant.blockPosition()) : rooms.contains(ant.blockPosition())) {
            return false;
        }
        // Not to a doorway (the entrance or a foraging hole): one that stops there blocks it from being plugged.
        Colony home = colony;
        boolean going = rooms.isEmpty()
                ? errand.setOff(at -> home.nest().isHomeDestination(level, at.cell()) && !home.foragingHoles().isDoorway(level, at.cell()), colony.getCenter().below(), 1.0)
                : errand.setOff(at -> rooms.contains(at.cell()), colony.getCenter().below(), 1.0);
        if (!going) {
            nextTry = level.getGameTime() + RETRY_TICKS;
            com.antcolonies.ColonyFrameworkMod.LOGGER.debug("[go-inside] {} at {} ({}) found no way in", ant.getId(), ant.blockPosition().toShortString(),
                    ant.position());
        }
        return going;
    }

    @Override
    public boolean canContinueToUse() {
        return colony != null && errand.isWalking() && ticks < GIVE_UP_TICKS;
    }

    @Override
    public void start() {
        ticks = 0;
        errand.begin();
    }

    @Override
    public void tick() {
        ticks++;
    }

    @Override
    public void stop() {
        errand.stop();
        colony = null;
    }
}

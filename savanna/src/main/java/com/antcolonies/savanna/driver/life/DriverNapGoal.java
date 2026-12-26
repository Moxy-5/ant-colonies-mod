package com.antcolonies.savanna.driver.life;

import java.util.EnumSet;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.colony.Colony;
import com.antcolonies.savanna.entity.DriverAnt;
import com.antcolonies.savanna.entity.DriverAntEntity;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.goal.Goal;

/**
 * She naps on the floor of the room when long nothing was to do and nobody is near: she folds her feelers and sinks down.
 * One who bumps into her may wake her, and so does dusk, when the hunt sets out. (Real ants sleep in many short naps, and a
 * bump may wake them: Cassill 2009, on fire ants.)
 */
public class DriverNapGoal extends Goal {
    /** One free ant in so many checks lies down; how long she sleeps (ticks, from and to); at most one in so many naps at once. My picks. */
    private static final int CHANCE = 120, FROM = 300, TO = 900, ONE_IN = 8;
    /** Nobody is nearer when she lies down, and who walks by this near may wake her (blocks between their boxes); one touch in so many ticks does. */
    private static final double FREE = 0.1, BUMP = 0.02;
    private static final int WAKES = 40;
    /** How far from the queen: on the same floor, out of the crowd at her side (blocks). */
    private static final double NEAREST = 0.9, FARTHEST = 4.0, FLOOR = 0.1;

    private enum Part { DOWN, ASLEEP, UP }

    private final DriverAntEntity ant;
    @Nullable
    private DriverRaid raid;
    private Part part = Part.DOWN;
    private String clip = "";
    private int left, sleeps;
    private boolean done;

    public DriverNapGoal(DriverAntEntity ant) {
        this.ant = ant;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (ant.getRandom().nextInt(CHANCE) != 0 || ant.isActing() || !ant.onGround() || ant.hasFullMandibles() || !ant.getNavigator().isDone()
                || !(ant.level() instanceof ServerLevel level) || !DriverRules.hasRoom(ant)) {
            return false;
        }
        Colony colony = ant.getColony();
        raid = colony == null ? null : DriverRaid.of(colony).orElse(null);
        Entity queen = colony == null ? null : colony.getQueen(level);
        if (raid == null || raid.goesOut() || queen == null || Math.abs(queen.getY() - ant.getY()) > FLOOR
                || queen.distanceToSqr(ant) < NEAREST * NEAREST || queen.distanceToSqr(ant) > FARTHEST * FARTHEST || somebodyWithin(FREE, false)) {
            return false;
        }
        return asleep(level, colony) < colony.population().realMembers(level).size() / ONE_IN;
    }

    /** How many of the real ants nap now. */
    static long asleep(ServerLevel level, Colony colony) {
        return colony.population().realMembers(level).stream().filter(member -> member instanceof DriverAnt one && one.acts().startsWith("doze")).count();
    }

    /** Another ant so near; {@code walks}: one on her way. */
    private boolean somebodyWithin(double blocks, boolean walks) {
        return !ant.level().getEntitiesOfClass(DriverAnt.class, ant.getBoundingBox().inflate(blocks, 0.05, blocks),
                other -> other != ant && other.isAlive() && (!walks || !other.getNavigator().isDone())).isEmpty();
    }

    @Override
    public void start() {
        done = false;
        sleeps = Mth.nextInt(ant.getRandom(), FROM, TO);
        play(Part.DOWN, "doze_down");
    }

    private void play(Part next, String name) {
        part = next;
        clip = name;
        left = ant.act(name);
        done |= left == 0; // (she has no such clip)
    }

    @Override
    public boolean canContinueToUse() {
        return !done && ant.acts().equals(clip); // (struck, she flinches, and that is another clip)
    }

    @Override
    public void tick() {
        left--;
        sleeps--;
        ant.getNavigator().stepToward(ant.position(), 1.0); // (as one closed in: nobody shuffles her aside)
        if (part == Part.ASLEEP && (sleeps <= 0 || raid.goesOut() || ant.getRandom().nextInt(WAKES) == 0 && somebodyWithin(BUMP, true))) {
            play(Part.UP, "wake_up");
        } else if (left <= 1) { // (the next clip is asked for a tick before this one ends, so she never stands up in between)
            if (part == Part.UP) {
                done = true;
            } else {
                play(Part.ASLEEP, "doze");
            }
        }
    }

    @Override
    public void stop() {
        if (ant.acts().equals(clip)) {
            ant.stopActing();
        }
        ant.getNavigator().stop();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }
}

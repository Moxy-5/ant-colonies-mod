package com.antcolonies.savanna.driver.hunt;

import com.antcolonies.savanna.entity.DriverAntEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

/**
 * Two carry one part: an ant with empty jaws comes by one who has a part that is too heavy for her, takes the other side of it and goes along.
 * The part stays the first one's all the while; the second is only where the first one takes her ({@link DriverAntEntity#goesWith}), and at a
 * climb, a hole or the part's end she is an ant by herself again. Nothing of it is saved. Every number is my pick.
 */
public class HelpCarryGoal extends Goal {
    /** She comes to help from this near (blocks), looks so often, and gives up when she could not get hold of it for so long (ticks). */
    private static final double NEAR = 3.0;
    private static final int LOOKS = 10, TRIES = 100, NOT_AGAIN = 60;
    private static final double RUNS = 1.5;

    /** Those with a part too heavy for them (the server's). */
    private static final List<DriverAntEntity> HEAVY = new ArrayList<>();

    private final DriverAntEntity ant;
    @Nullable
    private DriverAntEntity first;
    private int nextLook, tries, plannedAt;

    public HelpCarryGoal(DriverAntEntity ant) {
        this.ant = ant;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    /** She has taken up a part: does she want help? */
    public static void tookUp(DriverAntEntity ant) {
        if (needsHelp(ant) && !HEAVY.contains(ant)) {
            HEAVY.add(ant);
        }
    }

    public static void clear() {
        HEAVY.clear();
    }

    private static boolean needsHelp(DriverAntEntity ant) {
        return ant.isAlive() && !ant.isRemoved() && BugLoads.heldBy(ant) instanceof BugLoads.Held held && held.part().weight() > ant.strength();
    }

    @Override
    public boolean canUse() {
        if (ant.tickCount < nextLook || HEAVY.isEmpty() || ant.hasFullMandibles() || ant.isActing() || !ant.carriesParts() || !ant.onGround() || ant.isClimbing()) {
            return false;
        }
        nextLook = ant.tickCount + LOOKS;
        HEAVY.removeIf(one -> !needsHelp(one));
        first = null;
        double least = NEAR * NEAR;
        for (DriverAntEntity one : HEAVY) {
            double far = one.distanceToSqr(ant);
            if (one.level() == ant.level() && far < least && !one.isHelped() && one.takesAlong() && java.util.Objects.equals(one.trail(), ant.trail())) {
                least = far;
                first = one;
            }
        }
        return first != null;
    }

    @Override
    public void start() {
        tries = 0;
        plannedAt = 0;
        ant.getNavigator().stop();
    }

    @Override
    public boolean canContinueToUse() {
        return first != null && needsHelp(first) && first.level() == ant.level() && tries < TRIES && !ant.isActing();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void stop() {
        ant.goesWith(null);
        ant.getNavigator().stop();
        nextLook = ant.tickCount + NOT_AGAIN;
        first = null;
    }

    @Override
    public void tick() {
        first.helpComes(ant.strength());
        if (!first.takesAlong()) { // (up a wall, or in a hole: each by herself)
            ant.goesWith(null);
            follow();
            return;
        }
        Vec3 beside = first.beside(ant, 1.0F);
        if (ant.goesWith() || JawReach.far(ant, beside) < 0.05 && Math.abs(beside.y - ant.getY()) < 0.1) {
            if (ant.level().noCollision(ant, ant.getBoundingBox().move(beside.subtract(ant.position())).deflate(1.0E-3))) {
                ant.goesWith(first);
                tries = 0;
                return;
            }
            ant.goesWith(null);
        }
        follow();
    }

    private void follow() {
        tries++;
        if (JawReach.far(ant, first.position()) < 0.7 && Math.abs(first.getY() - ant.getY()) < 0.2 && ant.onGround() && first.takesAlong()) {
            JawReach.goTo(ant, first.beside(ant, 1.0F), first.position(), 0.3, first.position());
        } else if (ant.tickCount - plannedAt >= LOOKS) {
            plannedAt = ant.tickCount;
            ant.getNavigator().moveTo(first.blockPosition(), RUNS);
        }
    }
}

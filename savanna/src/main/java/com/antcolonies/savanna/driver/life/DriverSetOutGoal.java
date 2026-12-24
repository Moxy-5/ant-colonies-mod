package com.antcolonies.savanna.driver.life;

import com.antcolonies.colony.Colony;
import com.antcolonies.savanna.driver.nest.DriverHome;
import com.antcolonies.savanna.entity.DriverAntEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.Goal;

import org.jetbrains.annotations.Nullable;
import java.util.EnumSet;

/**
 * Up out of the nest to the mouth of the hole where tonight's raid begins ({@link DriverRaid}), the first time or again after she laid down what she brought.
 * From there on the smell leads her ({@code SmellTrailGoal}). Every number is my pick.
 */
public class DriverSetOutGoal extends Goal {
    private static final int FAILS = 3, AGAIN = 10, NEAR = 1;

    private final DriverAntEntity ant;
    @Nullable
    private DriverRaid raid;
    @Nullable
    private BlockPos mouth;
    private int fails, wait;
    private boolean done;

    public DriverSetOutGoal(DriverAntEntity ant) {
        this.ant = ant;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (ant.getRandom().nextInt(10) != 0 || ant.isActing() || ant.hasFullMandibles() || !ant.onGround() && !ant.isClimbing()
                || !(ant.level() instanceof ServerLevel level)) {
            return false;
        }
        Colony colony = ant.getColony();
        raid = DriverRaid.of(colony).orElse(null);
        DriverHome home = colony == null ? null : DriverHome.of(colony).orElse(null);
        if (raid == null || home == null || !colony.nest().isInside(level, ant.blockPosition())) {
            return false;
        }
        if (raid.isOut(ant)) {
            if (!raid.goesOut()) {
                ant.setTrail(null); // (home, and it is over)
                return false;
            }
        } else if (!raid.goesOut() || home.isWorking(ant.getUUID()) || !raid.setOut(level, ant, home)) {
            return false;
        }
        mouth = raid.begins(level);
        return mouth != null && ant.blockPosition().distManhattan(mouth) > NEAR;
    }

    @Override
    public void start() {
        fails = 0;
        wait = 0;
        done = false;
    }

    @Override
    public boolean canContinueToUse() {
        return !done && raid.isOut(ant);
    }

    @Override
    public void stop() {
        ant.getNavigator().stop();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        if (ant.blockPosition().distManhattan(mouth) <= NEAR || !raid.goesOut()) {
            done = true;
            return;
        }
        if (--wait > 0 || !ant.getNavigator().isDone()) {
            return;
        }
        wait = AGAIN;
        if (++fails > FAILS) {
            ant.setTrail(null); // (no way out for her tonight just now)
            done = true;
        } else {
            ant.getNavigator().moveTo(mouth, 1.0);
        }
    }
}

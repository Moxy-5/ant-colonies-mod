package com.antcolonies.savanna.driver.life;

import java.util.EnumSet;

import com.antcolonies.savanna.entity.DriverAntEntity;

import net.minecraft.world.entity.ai.goal.Goal;

/** One ant's part of the hunt. (Step 0: never starts.) */
public class DriverTrailGoal extends Goal {
    private final DriverAntEntity ant;

    public DriverTrailGoal(DriverAntEntity ant) {
        this.ant = ant;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        return false;
    }
}

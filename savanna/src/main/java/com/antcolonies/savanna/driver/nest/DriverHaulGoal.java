package com.antcolonies.savanna.driver.nest;

import java.util.EnumSet;

import com.antcolonies.savanna.entity.DriverAntEntity;

import net.minecraft.world.entity.ai.goal.Goal;

/** (Step 0: never starts; the digging session's.) */
public class DriverHaulGoal extends Goal {
    private final DriverAntEntity ant;

    public DriverHaulGoal(DriverAntEntity ant) {
        this.ant = ant;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        return false;
    }
}

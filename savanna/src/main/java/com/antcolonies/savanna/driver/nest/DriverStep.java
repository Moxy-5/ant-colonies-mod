package com.antcolonies.savanna.driver.nest;

import com.antcolonies.savanna.entity.DriverAnt;

import net.minecraft.world.phys.Vec3;

/** Our own small steps over flat floor. (Step 0: none; the digging session's.) */
public final class DriverStep {
    private DriverStep() {
    }

    /** False when the space is not free. */
    public static boolean toward(DriverAnt ant, Vec3 point, double blocksATick) {
        return false;
    }
}

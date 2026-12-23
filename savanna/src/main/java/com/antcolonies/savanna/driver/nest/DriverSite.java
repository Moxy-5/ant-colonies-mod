package com.antcolonies.savanna.driver.nest;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;

/** Finds the place for a nest, under a tree. (Step 0: where one stands, whatever is there; the digging session's.) */
public final class DriverSite {
    public record Found(@Nullable DriverPlan plan, String why) {
    }

    private DriverSite() {
    }

    public static Found near(ServerLevel level, BlockPos feet, long seed) {
        return new Found(new DriverPlan(feet, Direction.NORTH, seed, (seed & 1) == 0, 4, 4, feet.north()), "here");
    }
}

package com.antcolonies.savanna.driver.nest;

import com.antcolonies.savanna.registry.CurtainBlocks;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A window into a driver ants' nest: a cut in the ground before it that one can walk down into, clear glass in the room's
 * front wall, and hidden light outside the glass. The front columns that are not dug yet are glass too
 * ({@link DriverHome#glaze}), so one looks in at twenty ants already; their soil comes back when it is their turn.
 */
public final class DriverWindow {
    /** The cut: how wide (x of the room), and how far its flat bottom goes before it climbs. */
    private static final int FROM = DriverPlan.X0 - 1, TO = DriverPlan.X1 + 1, FLAT = 3;
    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_SUPPRESS_DROPS;

    private DriverWindow() {
    }

    public static void open(ServerLevel level, DriverHome home) {
        DriverPlan plan = home.plan();
        if (plan == null) {
            return;
        }
        for (int z = DriverPlan.GLASS_Z + 1; z <= DriverPlan.GLASS_Z + FLAT - DriverPlan.FLOOR; z++) {
            int floor = DriverPlan.FLOOR + Math.max(0, z - DriverPlan.GLASS_Z - FLAT);
            for (int x = FROM; x <= TO; x++) {
                for (int y = floor; y <= 2; y++) {
                    BlockPos at = plan.cell(x, y, z);
                    if (!DriverSite.isWood(level.getBlockState(at))) {
                        level.setBlock(at, Blocks.AIR.defaultBlockState(), QUIET);
                    }
                }
            }
        }
        glass(level, plan);
        home.glaze(level);
    }

    /** The panes and the light before them. */
    static void glass(ServerLevel level, DriverPlan plan) {
        for (int x = DriverPlan.X0; x <= DriverPlan.X1; x++) {
            for (int y = DriverPlan.FLOOR; y <= DriverPlan.UPPER; y++) {
                level.setBlock(plan.cell(x, y, DriverPlan.GLASS_Z), CurtainBlocks.CLEAR_GLASS.get().defaultBlockState(), QUIET);
                BlockPos before = plan.cell(x, y, DriverPlan.GLASS_Z + 1);
                if (level.getBlockState(before).isAir()) {
                    level.setBlock(before, light(13), QUIET);
                }
            }
        }
    }

    private static BlockState light(int strong) {
        return Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, strong);
    }
}

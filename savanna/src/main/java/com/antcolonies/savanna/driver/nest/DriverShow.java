package com.antcolonies.savanna.driver.nest;

import java.util.ArrayList;
import java.util.List;

import com.antcolonies.colony.Colony;
import com.antcolonies.savanna.curtain.CurtainRoom;
import com.antcolonies.savanna.driver.life.DriverColonies;
import com.antcolonies.savanna.registry.GroundBlocks;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * The whole nest to look at on any flat ground: the living curtain's bank with its old rock fig ({@link CurtainRoom}), its
 * hollow filled with soil again, and in it a real nest, dug by the plan and lived in, or a queen and twenty workers that dig
 * it before one's eyes. (A flat world has only three blocks of soil, the nest needs five.)
 */
public final class DriverShow {
    /** The room's own blocks: the ground's first open one over the hollow, and the row the window stands in. */
    private static final int TOP = 4, FACE = DriverPlan.GLASS_Z;
    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

    public record Shown(@Nullable DriverHome home, String why) {
    }

    private DriverShow() {
    }

    /**
     * @param foot  the open block on the flat ground where the middle of the window's foot will be
     * @param front the way the window looks
     * @param ants  0: twenty arrive and dig; else so many live in the finished nest; -1: the bank alone, a plan and no ants
     */
    public static Shown build(ServerLevel level, BlockPos foot, Direction front, int ants, long seed) {
        CurtainRoom.build(level, foot, front);
        BlockPos ground = foot.above(TOP).relative(front, -FACE);
        DriverPlan whole = new DriverPlan(ground, front, seed, (seed & 1) == 0, DriverPlan.MOST_RAMP, DriverPlan.MOST_RAMP, ground);
        fill(level, whole);
        DriverPlan plan = null;
        String why = "";
        for (int t = 0; t < 2 && plan == null; t++) {
            boolean left = (seed & 1) == 0 == (t == 0);
            plan = DriverSite.at(level, ground, front, left, seed);
            why = DriverSite.whyNot(level, ground, front, left, seed);
        }
        if (plan == null) {
            return new Shown(null, why);
        }
        if (ants < 0) {
            DriverHome home = new DriverHome(null);
            home.begin(level, plan);
            return new Shown(home, "");
        }
        Colony colony = DriverColonies.make(level, arriving(level, plan), plan, ants == 0 ? 20 : ants, ants > 0);
        if (colony == null) {
            return new Shown(null, "the queen could not be made");
        }
        DriverHome home = DriverHome.of(colony).orElseThrow();
        DriverWindow.glass(level, plan);
        home.glaze(level);
        return new Shown(home, "");
    }

    /** Where they come from: behind the tree, a few steps from the waiting place. */
    private static Vec3 arriving(ServerLevel level, DriverPlan plan) {
        Vec3 from = Vec3.atBottomCenterOf(plan.waitPlace());
        return new Vec3(from.x, DriverSite.isFree(level, plan.waitPlace()) ? plan.waitPlace().getY() : from.y + 1, from.z);
    }

    /** The bank becomes whole again: soil where the hollow, its niches, its burrows and what hung in them were; the ground over the slopes is swept. */
    private static void fill(ServerLevel level, DriverPlan plan) {
        BlockState soil = GroundBlocks.RED_EARTH.get().defaultBlockState();
        List<BlockPos> free = new ArrayList<>();
        for (int x = DriverPlan.X0 - 8; x <= DriverPlan.X1 + 8; x++) {
            for (int z = DriverPlan.Z0 - 3; z <= FACE; z++) {
                boolean pane = z == FACE && x >= DriverPlan.X0 && x <= DriverPlan.X1;
                // the highest soil of this column: over it is the open air
                int top = DriverPlan.FLOOR - 1;
                for (int y = 1; y >= DriverPlan.FLOOR && top < DriverPlan.FLOOR; y--) {
                    top = DriverSite.isSoil(level.getBlockState(plan.cell(x, y, z))) ? y : top;
                }
                for (int y = DriverPlan.FLOOR; y <= top; y++) {
                    BlockPos at = plan.cell(x, y, z);
                    BlockState state = level.getBlockState(at);
                    // (the room's own walls are of one soil: a pale slab in the back wall draws the eye off the queen)
                    boolean wall = y <= DriverPlan.UPPER && z < FACE && x >= DriverPlan.X0 - 1 && x <= DriverPlan.X1 + 1
                            && (z == DriverPlan.Z0 - 1 || z >= DriverPlan.Z0 && (x == DriverPlan.X0 - 1 || x == DriverPlan.X1 + 1));
                    if (wall || !DriverSite.isSoil(state) && !(pane && y <= DriverPlan.UPPER) && !DriverSite.isWood(state) || DriverSite.isWood(state) && z < FACE && y < 0) {
                        level.setBlock(at, soil, QUIET);
                    }
                }
                boolean slope = z == DriverPlan.Z0 && (x < DriverPlan.X0 || x > DriverPlan.X1);
                for (int y = top + 1; y <= top + 3; y++) {
                    BlockPos at = plan.cell(x, y, z);
                    BlockState state = level.getBlockState(at);
                    if (state.is(GroundBlocks.RED_DUST_DRIFT.get()) || slope && !state.isAir()) {
                        free.add(at);
                    }
                }
            }
        }
        // and a level place behind the tree, where the queen waits
        for (int x = DriverPlan.X0; x <= DriverPlan.X1; x++) {
            for (int z = DriverPlan.Z0 - 4; z < DriverPlan.Z0; z++) {
                if (!DriverSite.isSoil(level.getBlockState(plan.cell(x, -1, z)))) {
                    level.setBlock(plan.cell(x, -1, z), soil, QUIET);
                }
                if (z < DriverPlan.Z0 - 1) {
                    free.add(plan.cell(x, 0, z));
                    free.add(plan.cell(x, 1, z));
                }
            }
        }
        for (BlockPos at : free) {
            level.setBlock(at, Blocks.AIR.defaultBlockState(), QUIET);
        }
    }
}

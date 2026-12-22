package com.antcolonies.savanna.gametest;

import com.antcolonies.entity.body.BlockMoves;
import com.antcolonies.entity.body.MoveRider;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * A lane with a one-block step for the long bodies' block moves (2026-12-03, the buffalo and the lions on the shared
 * {@link MoveRider}): the animal is sent up the step and back down, and every tick its box is checked out of the blocks
 * and every move it starts is checked to play to its end (never cut).
 */
final class StepScene {
    /** The low ground's top block and the step's top block (relative y); where feet stand on each. */
    static final int GROUND = 1, TOP = 2, LOW_FEET = 2, TOP_FEET = 3;
    /** The lane runs along x from 0 to {@link #END}, z from 0 to {@link #WIDE}; the step's face at x = {@link #STEP_X}. */
    static final int END = 34, WIDE = 10, STEP_X = 16;
    /** Its middle line (z) and where it is sent: up onto the step, then back down. */
    static final double MIDDLE = 5.0, UP_TO = 27.0, DOWN_TO = 5.0;

    private StepScene() {
    }

    /**
     * Lays the lane: stone under grass, the ground a block higher from the step's face on; and, if given, a row of
     * leaves across the lane this high (relative y) over the step's top from its face for {@code roofLong} blocks (a low
     * branch).
     */
    static void lane(GameTestHelper helper, int roofY, int roofLong) {
        ServerLevel level = helper.getLevel();
        for (int x = 0; x <= END; x++) {
            for (int z = 0; z <= WIDE; z++) {
                level.setBlock(helper.absolutePos(new BlockPos(x, 0, z)), Blocks.STONE.defaultBlockState(), 2);
                boolean top = x >= STEP_X;
                level.setBlock(helper.absolutePos(new BlockPos(x, GROUND, z)),
                        (top ? Blocks.STONE : Blocks.GRASS_BLOCK).defaultBlockState(), 2);
                if (top) {
                    level.setBlock(helper.absolutePos(new BlockPos(x, TOP, z)), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
                }
                if (roofLong > 0 && x >= STEP_X && x < STEP_X + roofLong) {
                    level.setBlock(helper.absolutePos(new BlockPos(x, roofY, z)),
                            Blocks.OAK_LEAVES.defaultBlockState().setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true), 2);
                }
            }
        }
    }

    /** Where it starts: on the low ground, its middle on the lane's middle line, facing up the lane. */
    static Vec3 start() {
        return new Vec3(4.0, LOW_FEET, MIDDLE);
    }

    /**
     * Sends it up the step and back down at {@code pace} (its route's speed), checking each tick that its box is in no
     * block and that a move ends on its own (never cut); passes back on the low ground once it went up and down, with
     * its moves both ways ({@code moves}: false, it must have played none, the old step).
     */
    static void upAndDown(GameTestHelper helper, PathfinderMob mob, MoveRider rider, double pace, boolean moves, String who) {
        upAndDown(helper, mob, rider, pace, moves, who, UP_TO, DOWN_TO);
    }

    /**
     * As {@link #upAndDown(GameTestHelper, PathfinderMob, MoveRider, double, boolean, String)}, sent up to {@code upTo} and
     * back down to {@code downTo} (along x; a short lane for slow walkers, 2026-12-03: the small creatures).
     */
    static void upAndDown(GameTestHelper helper, PathfinderMob mob, MoveRider rider, double pace, boolean moves, String who,
            double upTo, double downTo) {
        upAndDown(helper, mob, rider, pace, moves ? MoveRider.Edge.UP : null, moves ? MoveRider.Edge.DOWN : null, who, upTo, downTo);
    }

    /**
     * As above, its moves up and down named: it must play exactly these two kinds going up and down (a walking or a
     * running move: 2026-12-06, the impala's trot), or, both null, none.
     */
    static void upAndDown(GameTestHelper helper, PathfinderMob mob, MoveRider rider, double pace, @javax.annotation.Nullable MoveRider.Edge upEdge,
            @javax.annotation.Nullable MoveRider.Edge downEdge, String who, double upTo, double downTo) {
        boolean moves = upEdge != null;
        java.util.Set<MoveRider.Edge> played = java.util.EnumSet.noneOf(MoveRider.Edge.class);
        ServerLevel level = helper.getLevel();
        int top = helper.absolutePos(new BlockPos(0, TOP_FEET, 0)).getY(), low = helper.absolutePos(new BlockPos(0, LOW_FEET, 0)).getY();
        boolean[] wentUp = {false}, sawUp = {false}, sawDown = {false};
        BlockMoves.Play[] last = {null};
        String[] cut = {null};
        helper.onEachTick(() -> {
            Vec3 rel = mob.position().subtract(Vec3.atLowerCornerOf(helper.absolutePos(BlockPos.ZERO)));
            helper.assertTrue(level.noCollision(mob, mob.getBoundingBox().deflate(0.01)), who + " is inside a block at " + rel);
            BlockMoves.Play play = rider.play();
            if (play != null && rider.clipOn()) {
                MoveRider.Edge edge = rider.edge(play);
                if (edge != null) {
                    played.add(edge);
                }
                sawUp[0] |= edge == MoveRider.Edge.UP || edge == MoveRider.Edge.RUN_UP;
                sawDown[0] |= edge == MoveRider.Edge.DOWN || edge == MoveRider.Edge.RUN_DOWN;
            }
            if (last[0] != null && play == null && rider.endedWithin(2) == null && cut[0] == null) {
                cut[0] = who + "'s " + rider.edge(last[0]) + " move was cut short at " + rel;
            }
            last[0] = play;
            if (!wentUp[0] && play == null && mob.onGround() && Math.abs(mob.getY() - top) < 0.05 && rel.x > STEP_X + 3) {
                wentUp[0] = true;
                mob.getNavigation().stop();
            }
            if (play == null && mob.getNavigation().isDone()) {
                BlockPos goal = helper.absolutePos(BlockPos.containing(wentUp[0] ? downTo : upTo, wentUp[0] ? LOW_FEET : TOP_FEET, MIDDLE));
                mob.getNavigation().moveTo(goal.getX() + 0.5, goal.getY(), goal.getZ() + 0.5, pace);
            }
        });
        helper.succeedWhen(() -> {
            Vec3 rel = mob.position().subtract(Vec3.atLowerCornerOf(helper.absolutePos(BlockPos.ZERO)));
            helper.assertTrue(cut[0] == null, String.valueOf(cut[0]));
            helper.assertTrue(wentUp[0] && rider.play() == null && mob.onGround() && Math.abs(mob.getY() - low) < 0.05 && rel.x < STEP_X - 4,
                    who + " has not been up the step and back down yet: at " + rel + ", went up " + wentUp[0]);
            if (moves) {
                helper.assertTrue(sawUp[0] && sawDown[0], who + " did not play its moves both ways: up " + sawUp[0] + ", down " + sawDown[0]);
                helper.assertTrue(played.equals(java.util.EnumSet.of(upEdge, downEdge)), who + " played " + played + ", not "
                        + upEdge + " and " + downEdge);
            } else {
                helper.assertTrue(!sawUp[0] && !sawDown[0], who + " started a move with no room for its body: up " + sawUp[0] + ", down " + sawDown[0]);
            }
        });
    }

    /** Places it at the lane's start facing up the lane. */
    static <T extends PathfinderMob> T face(T mob) {
        mob.setYRot(-90.0F);
        mob.yBodyRot = -90.0F;
        mob.yHeadRot = -90.0F;
        return mob;
    }
}

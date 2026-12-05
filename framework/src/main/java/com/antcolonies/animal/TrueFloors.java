package com.antcolonies.animal;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.AmphibiousPathNavigation;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.AmphibiousNodeEvaluator;
import net.minecraft.world.level.pathfinder.PathFinder;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Minecraft's route finders reading a square's floor truly (BUGS 567, 2026-12-04; the rock python's own fix of the same
 * day, BUGS 565, the player's report "giant python got permanently stuck here", made a shared socket for every animal). Minecraft
 * takes a square's floor from the block under it only, so a low piece lying in the square itself (a tree's root step, a
 * slab, a fallen branch) counts for nothing: a root step on top of a full block, 1.2 to 1.6 blocks up, is planned as a
 * one-block climb, and an animal whose legs step one block and never jump (or jump about 1.25) is sent into it and
 * presses there for good (at a sycamore fig's foot 89 of 126 root steps were such a climb from some side). Here a
 * square's floor is the top of a low piece lying in it, if any, so a route never asks for a climb Minecraft's own step and
 * jump cannot make; it goes round. Only the route changes: an animal's legs, steps and clips are its own as before.
 * <p>
 * An animal takes it in its {@code createNavigation}: {@link #ground} in place of Minecraft's ground route finder (the
 * default), {@link #amphibious} in place of its amphibious one.
 */
public final class TrueFloors {
    private TrueFloors() {
    }

    /**
     * A square's floor (its height, absolute): Minecraft's own ({@code minecrafts}, the top of the block under it), or the
     * top of a low piece standing on the square's bottom, if that is higher. A piece reaching a full block or more, or
     * hanging off the bottom (a top slab), is left to Minecraft's own reading.
     */
    public static double floor(BlockGetter level, BlockPos pos, double minecrafts) {
        VoxelShape here = level.getBlockState(pos).getCollisionShape(level, pos);
        if (!here.isEmpty() && here.min(Direction.Axis.Y) < 1.0E-6 && here.max(Direction.Axis.Y) < 1.0) {
            return Math.max(minecrafts, pos.getY() + here.max(Direction.Axis.Y));
        }
        return minecrafts;
    }

    /** Minecraft's ground route finder (a land animal's default) on true floors. */
    public static GroundPathNavigation ground(Mob mob, Level level) {
        return new Ground(mob, level);
    }

    /** Minecraft's amphibious route finder (land and water) on true floors. */
    public static AmphibiousPathNavigation amphibious(Mob mob, Level level) {
        return new Amphibious(mob, level);
    }

    private static final class Ground extends GroundPathNavigation {
        Ground(Mob mob, Level level) {
            super(mob, level);
        }

        @Override
        protected PathFinder createPathFinder(int maxVisitedNodes) {
            nodeEvaluator = new WalkSquares();                // (Minecraft's own: a walk evaluator that may pass doors)
            nodeEvaluator.setCanPassDoors(true);
            return new PathFinder(nodeEvaluator, maxVisitedNodes);
        }
    }

    private static final class WalkSquares extends WalkNodeEvaluator {
        @Override
        protected double getFloorLevel(BlockPos pos) {
            return floor(currentContext.level(), pos, super.getFloorLevel(pos));
        }
    }

    private static final class Amphibious extends AmphibiousPathNavigation {
        Amphibious(Mob mob, Level level) {
            super(mob, level);
        }

        @Override
        protected PathFinder createPathFinder(int maxVisitedNodes) {
            nodeEvaluator = new AmphibiousSquares();          // (Minecraft's own: amphibious squares, not preferring the shallows, may pass doors)
            nodeEvaluator.setCanPassDoors(true);
            return new PathFinder(nodeEvaluator, maxVisitedNodes);
        }
    }

    private static final class AmphibiousSquares extends AmphibiousNodeEvaluator {
        AmphibiousSquares() {
            super(false);
        }

        @Override
        protected double getFloorLevel(BlockPos pos) {
            return floor(currentContext.level(), pos, super.getFloorLevel(pos));
        }
    }
}

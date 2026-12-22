package com.antcolonies.savanna.animal;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.AmphibiousPathNavigation;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.AmphibiousNodeEvaluator;
import net.minecraft.world.level.pathfinder.PathFinder;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The rock python's route finder (2026-12-04, BUGS 565, the user's report "giant python got permanently stuck here"): Minecraft's
 * amphibious one, reading a square's floor truly. Minecraft takes a square's floor from the block under it only, so a
 * low piece lying in the square itself (a tree's root step on a block, a slab, a path block's lip) counts for nothing:
 * at a sycamore fig's foot it sent the python up onto a block topped by a root step, 1.3 blocks up, as if it were one
 * (a jumping mob's climb), and the python, which never jumps and flows up one block at most, pressed into it for
 * minutes. Here a square's floor is the top of what lies in it, so the route never asks for a climb its body cannot
 * make. Only the route changes: its legs, its rail and its clips are as they were.
 */
final class PythonNavigation extends AmphibiousPathNavigation {
    PythonNavigation(Mob mob, Level level) {
        super(mob, level);
    }

    @Override
    protected PathFinder createPathFinder(int maxVisitedNodes) {
        nodeEvaluator = new TrueFloors();
        nodeEvaluator.setCanPassDoors(true);
        return new PathFinder(nodeEvaluator, maxVisitedNodes);
    }

    /** Minecraft's amphibious squares, each one's floor the top of a low piece lying in it, if any. */
    static final class TrueFloors extends AmphibiousNodeEvaluator {
        TrueFloors() {
            super(false);
        }

        @Override
        protected double getFloorLevel(BlockPos pos) {
            double floor = super.getFloorLevel(pos);
            BlockGetter level = currentContext.level();
            VoxelShape here = level.getBlockState(pos).getCollisionShape(level, pos);
            if (!here.isEmpty() && here.min(Direction.Axis.Y) < 1.0E-6 && here.max(Direction.Axis.Y) < 1.0) {
                return Math.max(floor, pos.getY() + here.max(Direction.Axis.Y));
            }
            return floor;
        }
    }
}

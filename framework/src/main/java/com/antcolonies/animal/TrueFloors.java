package com.antcolonies.animal;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.AmphibiousPathNavigation;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.WaterBoundPathNavigation;
import net.minecraft.world.level.PathNavigationRegion;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.AmphibiousNodeEvaluator;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathFinder;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.PathfindingContext;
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
 * <p>
 * A small animal may also slip through blocks that are walls to every other animal's routes but have nothing to bump
 * into (a cricket under a bush, 2026-12-09): {@link #ground(Mob, Level, Predicate)}. Minecraft keeps one reading of each
 * block for every animal (its route types are asked of a block with no animal named, and kept for the whole world), so
 * the difference is made in that animal's own route finder.
 * <p>
 * An animal already standing in such a wall with nothing to bump into (it leapt or was knocked into a bush) finds its way
 * out through it ({@link WayOut}, 2026-12-21): two squares wide, every square round it was half in the bush, so it stood
 * there for good (a lioness of the wildlife count, five days).
 * <p>
 * These legs, and a fish's ({@link #water}), also remember a search that led nowhere ({@link NoWay}).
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
        return new Ground(mob, level, null);
    }

    /**
     * {@link #ground(Mob, Level)} for an animal that slips through the blocks it names (each a wall to Minecraft's routes,
     * with nothing to bump into): such a block reads as open air to its routes, both as a square it walks in and as the
     * square under one (so never a floor).
     */
    public static GroundPathNavigation ground(Mob mob, Level level, Predicate<BlockState> slipsThrough) {
        return new Ground(mob, level, slipsThrough);
    }

    /** Minecraft's amphibious route finder (land and water) on true floors. */
    public static AmphibiousPathNavigation amphibious(Mob mob, Level level) {
        return new Amphibious(mob, level);
    }

    /** Minecraft's water route finder (a fish's default), remembering a search that led nowhere. */
    public static PathNavigation water(Mob mob, Level level) {
        return new Water(mob, level);
    }

    /**
     * The last search that led nowhere: the animal already stood on the nearest square it can reach. A goal that asks for a
     * way each time its route is done then asks at every turn, and each time the whole land round was searched again
     * (review R20-32). Asked again from the same square within {@link #HOLDS}, for a target no more than a block off the
     * one before, it gets the same answer without a search: it stands there either way.
     */
    private static final class NoWay {
        /** How long the answer holds (ticks; my pick): a gate opened is found half a second late at most. */
        private static final int HOLDS = 10;
        @Nullable
        private BlockPos from;
        private BlockPos target = BlockPos.ZERO;
        private int accuracy, until;
        private float range;
        private List<Node> nodes = List.of();

        /** The same answer again, or null: it must be searched. */
        @Nullable
        Path again(Mob mob, Set<BlockPos> targets, int accuracy, float range) {
            if (from == null || mob.tickCount >= until || targets.size() != 1 || accuracy != this.accuracy || range != this.range
                    || !from.equals(mob.blockPosition())) {
                return null;
            }
            BlockPos to = targets.iterator().next();
            boolean near = Math.abs(to.getX() - target.getX()) <= 1 && Math.abs(to.getY() - target.getY()) <= 1 && Math.abs(to.getZ() - target.getZ()) <= 1;
            return near ? new Path(new ArrayList<>(nodes), to, false) : null;
        }

        /** Remembers this answer if it led nowhere (forgets the one before if there was a search). */
        @Nullable
        Path keep(boolean searched, Mob mob, Set<BlockPos> targets, int accuracy, float range, @Nullable Path found) {
            if (searched) {
                from = null;
                if (found != null && !found.canReach() && found.getNodeCount() == 1 && targets.size() == 1) {
                    from = mob.blockPosition();
                    target = targets.iterator().next().immutable();
                    this.accuracy = accuracy;
                    this.range = range;
                    until = mob.tickCount + HOLDS;
                    nodes = List.of(found.getNode(0));
                }
            }
            return found;
        }
    }

    private static final class Water extends WaterBoundPathNavigation {
        private final NoWay noWay = new NoWay();

        Water(Mob mob, Level level) {
            super(mob, level);
        }

        @Override
        @Nullable
        protected Path createPath(Set<BlockPos> targets, int regionOffset, boolean offsetUpward, int accuracy, float followRange) {
            boolean searches = canUpdatePath() && (path == null || path.isDone());
            Path same = searches ? noWay.again(mob, targets, accuracy, followRange) : null;
            return same != null ? same
                    : noWay.keep(searches, mob, targets, accuracy, followRange, super.createPath(targets, regionOffset, offsetUpward, accuracy, followRange));
        }
    }

    private static final class Ground extends GroundPathNavigation {
        private final NoWay noWay = new NoWay();

        Ground(Mob mob, Level level, @Nullable Predicate<BlockState> slipsThrough) {
            super(mob, level);                            // (makes its route finder, below, before anything of its own is set)
            ((WalkSquares) nodeEvaluator).slipsThrough = slipsThrough;
        }

        @Override
        @Nullable
        protected Path createPath(Set<BlockPos> targets, int regionOffset, boolean offsetUpward, int accuracy, float followRange) {
            boolean searches = canUpdatePath() && (path == null || path.isDone());
            Path same = searches ? noWay.again(mob, targets, accuracy, followRange) : null;
            return same != null ? same
                    : noWay.keep(searches, mob, targets, accuracy, followRange, super.createPath(targets, regionOffset, offsetUpward, accuracy, followRange));
        }

        @Override
        protected PathFinder createPathFinder(int maxVisitedNodes) {
            nodeEvaluator = new WalkSquares();                // (Minecraft's own: a walk evaluator that may pass doors)
            nodeEvaluator.setCanPassDoors(true);
            return new PathFinder(nodeEvaluator, maxVisitedNodes);
        }
    }

    /** Which walls with nothing to bump into are open to this search. */
    private interface Lets {
        boolean through(PathfindingContext context, int x, int y, int z);
    }

    /**
     * The way out of a wall with nothing to bump into (a bush's blocks) that the animal's box stands in as a search begins:
     * such walls within a few squares of it are open to that search. Standing clear of them, none is.
     */
    private static final class WayOut implements Lets {
        private final BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        private boolean in;
        private int x, y, z, reach;

        /**
         * Looks whether the animal stands in one (as its search begins). What it slips through anyway does not count: a
         * cricket in a bush needs no way out, and a burrow's mouth close by stays shut to it.
         */
        void look(PathfindingContext context, Mob mob, @Nullable Predicate<BlockState> slipsThrough) {
            in = false;
            x = mob.getBlockX();
            y = mob.getBlockY();
            z = mob.getBlockZ();
            reach = (int) Math.ceil(mob.getBbWidth()) + 2;    // (a bush is three squares across)
            for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(mob.getBoundingBox().getMinPosition()),
                    BlockPos.containing(mob.getBoundingBox().getMaxPosition()))) {
                if (soft(context, p.getX(), p.getY(), p.getZ()) && (slipsThrough == null || !slipsThrough.test(context.getBlockState(p)))) {
                    in = true;
                    return;
                }
            }
        }

        @Override
        public boolean through(PathfindingContext context, int bx, int by, int bz) {
            return in && Math.abs(bx - x) <= reach && Math.abs(bz - z) <= reach && Math.abs(by - y) <= reach && soft(context, bx, by, bz);
        }

        private boolean soft(PathfindingContext context, int bx, int by, int bz) {
            return context.getPathTypeFromState(bx, by, bz) == PathType.BLOCKED
                    && context.getBlockState(at.set(bx, by, bz)).getCollisionShape(context.level(), at).isEmpty();
        }
    }

    /** The block's own route type (Minecraft's, kept for the world), open where it is a wall this search is let through. */
    private static PathType blockType(PathfindingContext context, int x, int y, int z, Lets lets) {
        PathType type = context.getPathTypeFromState(x, y, z);
        return type == PathType.BLOCKED && lets.through(context, x, y, z) ? PathType.OPEN : type;
    }

    /** Minecraft's own reading of a square ({@code getPathTypeStatic}), with the walls this search is let through read as air. */
    private static PathType squareType(PathfindingContext context, int x, int y, int z, Lets lets) {
        PathType here = blockType(context, x, y, z, lets);
        if (here != PathType.OPEN || y < context.level().getMinBuildHeight() + 1) {
            return here;
        }
        return switch (blockType(context, x, y - 1, z, lets)) {
            case OPEN, WATER, LAVA, WALKABLE -> PathType.OPEN;
            case DAMAGE_FIRE -> PathType.DAMAGE_FIRE;
            case DAMAGE_OTHER -> PathType.DAMAGE_OTHER;
            case STICKY_HONEY -> PathType.STICKY_HONEY;
            case POWDER_SNOW -> PathType.DANGER_POWDER_SNOW;
            case DAMAGE_CAUTIOUS -> PathType.DAMAGE_CAUTIOUS;
            case TRAPDOOR -> PathType.DANGER_TRAPDOOR;
            default -> WalkNodeEvaluator.checkNeighbourBlocks(context, x, y, z, PathType.WALKABLE);
        };
    }

    private static final class WalkSquares extends WalkNodeEvaluator {
        /** What it slips through (null: nothing). */
        @Nullable
        Predicate<BlockState> slipsThrough;
        private final BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        private final WayOut out = new WayOut();
        private final Lets lets = (context, x, y, z) -> slipsThrough != null && slipsThrough.test(context.getBlockState(at.set(x, y, z)))
                || out.through(context, x, y, z);

        @Override
        public void prepare(PathNavigationRegion level, Mob mob) {
            super.prepare(level, mob);
            out.look(currentContext, mob, slipsThrough);
        }

        @Override
        protected double getFloorLevel(BlockPos pos) {
            return floor(currentContext.level(), pos, super.getFloorLevel(pos));
        }

        @Override
        public PathType getPathType(PathfindingContext context, int x, int y, int z) {
            return slipsThrough == null && !out.in ? super.getPathType(context, x, y, z) : squareType(context, x, y, z, lets);
        }
    }

    private static final class Amphibious extends AmphibiousPathNavigation {
        private final NoWay noWay = new NoWay();

        Amphibious(Mob mob, Level level) {
            super(mob, level);
        }

        @Override
        @Nullable
        protected Path createPath(Set<BlockPos> targets, int regionOffset, boolean offsetUpward, int accuracy, float followRange) {
            boolean searches = canUpdatePath() && (path == null || path.isDone());
            Path same = searches ? noWay.again(mob, targets, accuracy, followRange) : null;
            return same != null ? same
                    : noWay.keep(searches, mob, targets, accuracy, followRange, super.createPath(targets, regionOffset, offsetUpward, accuracy, followRange));
        }

        @Override
        protected PathFinder createPathFinder(int maxVisitedNodes) {
            nodeEvaluator = new AmphibiousSquares();          // (Minecraft's own: amphibious squares, not preferring the shallows, may pass doors)
            nodeEvaluator.setCanPassDoors(true);
            return new PathFinder(nodeEvaluator, maxVisitedNodes);
        }
    }

    private static final class AmphibiousSquares extends AmphibiousNodeEvaluator {
        private final WayOut out = new WayOut();

        AmphibiousSquares() {
            super(false);
        }

        @Override
        public void prepare(PathNavigationRegion level, Mob mob) {
            super.prepare(level, mob);
            out.look(currentContext, mob, null);
        }

        @Override
        public PathType getPathType(PathfindingContext context, int x, int y, int z) {
            return out.through(context, x, y, z) ? squareType(context, x, y, z, out) : super.getPathType(context, x, y, z);
        }

        @Override
        protected double getFloorLevel(BlockPos pos) {
            return floor(currentContext.level(), pos, super.getFloorLevel(pos));
        }
    }
}

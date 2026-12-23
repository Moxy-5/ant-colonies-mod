package com.antcolonies.nav;

import com.antcolonies.colony.LandReady;
import com.antcolonies.cubes.CubeGround;
import com.antcolonies.cubes.CubeMask;
import com.antcolonies.cubes.CutSoilBlock;
import com.antcolonies.cubes.CutSoils;
import com.antcolonies.cubes.Spots;
import com.antcolonies.entity.AbstractAntEntity;
import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The real game world, seen as cells for the route planner. Seen through the eyes of one insect if it is given: a block
 * that lets it through (a termite chimney block for termites) is an open cell for it, a doorway, and nothing to stand
 * or cling on, because it would fall into it (except the sides of a column that can be climbed, {@link ClimbShape}).
 * A slope ({@link Slope}) is a floor in its own cell, and so is a flat part-block the body rests on (a path, farmland,
 * a bottom slab, a carpet: {@link #lowTop}). A block with a channel ({@link Channel}) is never an open cell: an
 * insect that fits crawls through its channel. Species-neutral: what lets whom through is up to the block.
 */
public final class LevelCellMap implements CellMap {
    private final Level level;
    private final CollisionContext context;
    @Nullable
    private final Entity insect;
    /** The ground by cubes, made when first asked for. */
    @Nullable
    private CubeGround cubes;
    /** A side of a cut block still holds an insect with this many of its 16 squares left (a hole of a steep tunnel takes 6; a pick). */
    private static final int HOLDS = 10;

    public LevelCellMap(Level level) {
        this(level, null);
    }

    public LevelCellMap(Level level, @Nullable Entity insect) {
        this.level = level;
        this.context = insect == null ? CollisionContext.empty() : CollisionContext.of(insect);
        this.insect = insect;
    }

    @Override
    public boolean isOpen(BlockPos pos) {
        if (!LandReady.at(level, pos)) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof Channel) {
            return false; // only ever crawled through by its channel (see channelSides)
        }
        if (com.antcolonies.fight.HeldCells.barred(level, pos, insect)) {
            return false; // a foe holds it (the held mouth): a wall to this insect while the holder lives
        }
        return state.getCollisionShape(level, pos, context).isEmpty()
                && state.getFluidState().isEmpty()
                && !state.is(BlockTags.FIRE)
                && !state.is(Blocks.COBWEB)
                && !state.is(Blocks.SWEET_BERRY_BUSH)
                && !state.is(Blocks.POWDER_SNOW);
    }

    /** A full face, or a side of a column that can be climbed ({@link ClimbShape}, even one the insect may pass through). */
    @Override
    public boolean isSolidFace(BlockPos pos, Direction face) {
        if (!LandReady.at(level, pos)) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof ClimbShape shape && face.getAxis().isHorizontal()) {
            return shape.isClimbable(state);
        }
        if (state.getBlock() instanceof CutSoilBlock) {
            return CubeMask.count(CutSoils.remaining(level, pos) & Spots.side(face.getStepX(), face.getStepY(), face.getStepZ())) >= HOLDS;
        }
        return state.isFaceSturdy(level, pos, face) && !state.getCollisionShape(level, pos, context).isEmpty();
    }

    /** The ground's own cost ({@link SoftGround}) of the block this foothold holds on to. */
    @Override
    public double footCost(Foothold at) {
        if (at.isChannel()) {
            return 0.0;
        }
        BlockPos solid = at.cell().relative(at.surface());
        if (!LandReady.at(level, solid)) {
            return 0.0;
        }
        BlockState state = level.getBlockState(solid);
        return state.getBlock() instanceof SoftGround ground ? ground.insectCost(state) : 0.0;
    }

    @Override
    public int channelSides(BlockPos cell) {
        if (!LandReady.at(level, cell)) {
            return 0;
        }
        BlockState state = level.getBlockState(cell);
        return state.getBlock() instanceof Channel channel && channel.fits(insect) ? channel.openSides(level, cell, state) : 0;
    }

    private CubeGround cubes() {
        if (cubes == null) {
            cubes = CutSoils.ground(level);
        }
        return cubes;
    }

    @Override
    public long[] ways(BlockPos cell) {
        if (!(insect instanceof AbstractAntEntity ant) || !LandReady.at(level, cell) || !(level.getBlockState(cell).getBlock() instanceof CutSoilBlock)
                || !ant.fitsSmallTunnels() || com.antcolonies.fight.HeldCells.barred(level, cell, insect)) {
            return Spots.NONE;
        }
        return Spots.ways(Spots.at(cubes(), cell.getX(), cell.getY(), cell.getZ()));
    }

    @Override
    @Nullable
    public double[] cutHole(BlockPos floorCell) {
        BlockPos below = floorCell.below();
        if (!LandReady.at(level, below) || !(level.getBlockState(below).getBlock() instanceof CutSoilBlock)) {
            return null;
        }
        long open = ~CutSoils.remaining(level, below) & Spots.side(0, 1, 0);
        if (CubeMask.count(open) < Spots.SIZE * Spots.SIZE) {
            return null;                        // (a dent, not a way down)
        }
        int west = 4, north = 4, east = 0, south = 0;
        for (long left = open; left != 0; left &= left - 1) {
            int cube = Long.numberOfTrailingZeros(left);
            west = Math.min(west, CubeMask.x(cube));
            east = Math.max(east, CubeMask.x(cube) + 1);
            north = Math.min(north, CubeMask.z(cube));
            south = Math.max(south, CubeMask.z(cube) + 1);
        }
        return new double[] {below.getX() + west / 4.0, below.getZ() + north / 4.0, below.getX() + east / 4.0, below.getZ() + south / 4.0};
    }

    @Override
    public boolean hasDoor(BlockPos cell, long way, Direction side) {
        return Spots.hasDoor(cubes(), cell.getX(), cell.getY(), cell.getZ(), way, side.getStepX(), side.getStepY(), side.getStepZ());
    }

    @Override
    public boolean isMouth(BlockPos cell) {
        return doorway(cell) != null && channelSides(cell) != 0;
    }

    @Override
    public Doorway doorway(BlockPos cell) {
        return LandReady.at(level, cell) ? Doorway.at(level, cell, insect) : null;
    }

    @Override
    public int slopeHeight(BlockPos cell, int u, int w) {
        if (!LandReady.at(level, cell)) {
            return -1;
        }
        BlockState state = level.getBlockState(cell);
        return state.getBlock() instanceof Slope slope ? slope.surfaceHeight(state, u, w) : lowTop(cell, state);
    }

    /**
     * A part-block with a flat top the body really rests on (a dirt path, farmland, a bottom slab, a carpet, snow
     * layers): the height of that top in pixels, so the planner treats it as a flat slope, a floor in the block's own
     * cell (the user, 2026-11-26: these are plain ground). -1 for everything else: air, a full block or one whose top
     * is a sturdy face (a floor for the cell above already), a block not as wide as its cell (a fence, a pot), one in
     * water, a campfire, and the blocks with a walking rule of their own (a channel, a column that is climbed).
     */
    private int lowTop(BlockPos cell, BlockState state) {
        if (state.isAir() || state.isCollisionShapeFullBlock(level, cell) || !state.getFluidState().isEmpty()
                || state.getBlock() instanceof Channel || state.getBlock() instanceof ClimbShape
                || state.is(BlockTags.CAMPFIRES)) {
            return -1;
        }
        VoxelShape shape = state.getCollisionShape(level, cell, context);
        if (shape.isEmpty() || state.isFaceSturdy(level, cell, Direction.UP)) {
            return -1;
        }
        double top = shape.max(Direction.Axis.Y);
        if (top >= 1.0 || shape.min(Direction.Axis.Y) > 0.0
                || shape.min(Direction.Axis.X) > 0.0 || shape.max(Direction.Axis.X) < 1.0
                || shape.min(Direction.Axis.Z) > 0.0 || shape.max(Direction.Axis.Z) < 1.0
                || shape.toAabbs().size() != 1) {
            return -1;
        }
        return Math.max(1, (int) Math.round(top * Slope.PIXELS));
    }
}

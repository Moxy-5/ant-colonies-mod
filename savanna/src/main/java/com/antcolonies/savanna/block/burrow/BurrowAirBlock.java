package com.antcolonies.savanna.block.burrow;

import java.util.Map;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Shadow air (the warthog burrow, step 2, part A; the approved preview's fix "the dark"): the invisible block filling a
 * burrow's tunnel and chamber. You can walk and crawl through it (no collision, no outline: you click through it to the
 * walls), but it takes {@link #LIGHT_BLOCK} light levels a block where air takes 1, so the tunnel is black about 4 blocks
 * in, as a real hole is; monsters cannot spawn in it ({@code minecraft:prevent_mob_spawning_inside}); other animals'
 * route planning treats it as a wall (the warthogs walk their own fixed lines); termites dig round it
 * ({@code colonyframework:keeps_digging_off}). Its model draws the soil trims that round the top corners where it meets
 * a solid side under a solid roof ({@link #TRIMS}, kept by {@link #updateShape}, one judge). A broken roof turns it all to
 * plain air (part D).
 */
public class BurrowAirBlock extends Block {
    /** Light levels a block of it takes (air takes 1: so 2 more a block). */
    public static final int LIGHT_BLOCK = 3;
    /** A trim along each side: the side solid, under a solid roof. */
    public static final Map<Direction, BooleanProperty> TRIMS = Map.of(Direction.NORTH, PipeBlock.NORTH,
            Direction.EAST, PipeBlock.EAST, Direction.SOUTH, PipeBlock.SOUTH, Direction.WEST, PipeBlock.WEST);

    public BurrowAirBlock(Properties properties) {
        super(properties);
        BlockState state = stateDefinition.any();
        for (BooleanProperty p : TRIMS.values()) {
            state = state.setValue(p, false);
        }
        registerDefaultState(state);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        TRIMS.values().forEach(builder::add);
    }

    /** This shadow air with its trims as the blocks round {@code pos} say. */
    public BlockState trimmed(BlockState state, BlockGetter level, BlockPos pos) {
        boolean roof = solid(level, pos.above());
        for (Map.Entry<Direction, BooleanProperty> t : TRIMS.entrySet()) {
            state = state.setValue(t.getValue(), roof && solid(level, pos.relative(t.getKey())));
        }
        return state;
    }

    private static boolean solid(BlockGetter level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        return !(s.getBlock() instanceof BurrowAirBlock) && s.isCollisionShapeFullBlock(level, pos);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighborState, LevelAccessor level,
            BlockPos pos, BlockPos neighborPos) {
        return direction == Direction.DOWN ? state : trimmed(state, level, pos);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    protected int getLightBlock(BlockState state, BlockGetter level, BlockPos pos) {
        return LIGHT_BLOCK;
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return false;
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    @Override
    public @Nullable PathType getBlockPathType(BlockState state, BlockGetter level, BlockPos pos, @Nullable Mob mob) {
        return PathType.BLOCKED;
    }

    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 1.0F;
    }
}

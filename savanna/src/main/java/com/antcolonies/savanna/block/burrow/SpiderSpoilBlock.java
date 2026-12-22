package com.antcolonies.savanna.block.burrow;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The balls of soil a king baboon spider flicks out of its dig (the dig plan's step 4, part A, {@code docs/plans/spider-dig.md};
 * the look the user approved on its page, 2026-12-05): 1 to 5 little clods of the dug earth lying flat on the ground,
 * each block of them turned a random quarter by its model file (so blocks side by side do not repeat). Nothing to bump
 * into; anything put there takes its place; it needs ground under it, and crumbles a ball at a time on random ticks,
 * about one every 2 game days (my pick). Breaks to nothing.
 */
public class SpiderSpoilBlock extends Block {
    /** How many balls lie on it. */
    public static final IntegerProperty BALLS = IntegerProperty.create("balls", 1, 5);
    /**
     * One random tick in this many crumbles a ball: a block is random-ticked about every 68 s at Minecraft's default
     * speed (3 of each 4096 blocks a tick), so a ball goes about every 2 game days (48,000 ticks; my pick).
     */
    public static final int CRUMBLE = 35;
    private static final VoxelShape SHAPE = Block.box(2, 0, 2, 14, 2, 14);

    public SpiderSpoilBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(BALLS, 1));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BALLS);
    }

    /** The block with {@code balls} balls on it (1 to 5). */
    public BlockState with(int balls) {
        return defaultBlockState().setValue(BALLS, Math.max(1, Math.min(5, balls)));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighborState, LevelAccessor level,
            BlockPos pos, BlockPos neighborPos) {
        return direction == Direction.DOWN && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState()
                : super.updateShape(state, direction, neighborState, level, pos, neighborPos);
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return true;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (random.nextInt(CRUMBLE) == 0) {
            crumble(level, pos, state);
        }
    }

    /** One ball crumbles away (the last one takes the block with it). */
    public static void crumble(LevelAccessor level, BlockPos pos, BlockState state) {
        int balls = state.getValue(BALLS);
        level.setBlock(pos, balls > 1 ? state.setValue(BALLS, balls - 1) : Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
    }
}

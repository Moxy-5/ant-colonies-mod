package com.antcolonies.savanna.block.burrow;

import com.antcolonies.savanna.block.ground.Turf;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.core.Direction;

/**
 * Dug earth (the warthog burrow's bank, step 2, part A; the user, 2026-12-03): loose, freshly turned earth in 8 layers of
 * 2 pixels, as snow is, always with the fresh texture ("it's Minecraft"). New land's banks are laid with it and digging
 * adds 2 layers a plume where the earth lands (part D). It goes back into the ground a layer at a time, the same on every
 * block, so the thin rim goes first and the bank shrinks in to the trench: on a random tick it loses a layer with a chance
 * of 1 in {@link #SETTLE_ONE_IN}, about a layer every {@link #DAYS_A_LAYER} Minecraft days at the default tick speed (my
 * pick). Like crops it ages only near a player. The grass under it stays (registered with {@code noOcclusion}, so it never shades it dead), and when the last layer
 * goes a tuft may grow there again.
 */
public class SpoilBlock extends Block {
    public static final int MAX_LAYERS = 8;
    public static final IntegerProperty LAYERS = IntegerProperty.create("layers", 1, MAX_LAYERS);
    /** About a layer every this many Minecraft days (my pick: a whole bank gone in about 90). */
    public static final int DAYS_A_LAYER = 11;
    /**
     * A block gets a random tick about every 4096 / 3 ticks at the default speed (3 a section of 16 x 16 x 16 a tick), so
     * one in this many of them takes a layer: 11 days of 24000 ticks over 1365.
     */
    public static final int SETTLE_ONE_IN = Math.round(DAYS_A_LAYER * 24000F / (4096F / 3F));
    /** When the last layer goes off grass, a tuft grows there again one time in this many (my pick). */
    static final int TUFT_ONE_IN = 3;
    private static final VoxelShape[] SHAPES = new VoxelShape[MAX_LAYERS + 1];

    static {
        for (int i = 1; i <= MAX_LAYERS; i++) {
            SHAPES[i] = Block.box(0, 0, 0, 16, i * 2, 16);
        }
    }

    public SpoilBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(LAYERS, 1));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LAYERS);
    }

    /** Dug earth this many layers deep (1 to 8). */
    public BlockState layers(int layers) {
        return defaultBlockState().setValue(LAYERS, Math.max(1, Math.min(MAX_LAYERS, layers)));
    }

    /** How many layers of dug earth stand at a block (0 for anything else). */
    public static int layersAt(BlockState state) {
        return state.getBlock() instanceof SpoilBlock ? state.getValue(LAYERS) : 0;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(LAYERS)];
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return type == PathComputationType.LAND && state.getValue(LAYERS) < 5;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockState below = level.getBlockState(pos.below());
        return below.getBlock() instanceof SpoilBlock ? below.getValue(LAYERS) == MAX_LAYERS
                : Block.isFaceFull(below.getCollisionShape(level, pos.below()), Direction.UP);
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
        if (random.nextInt(SETTLE_ONE_IN) != 0) {
            return;
        }
        settle(level, pos, state, random);
    }

    /** One layer goes back into the ground (the game tests' way in too). */
    public static void settle(LevelAccessor level, BlockPos pos, BlockState state, RandomSource random) {
        int layers = state.getValue(LAYERS);
        if (layers > 1) {
            level.setBlock(pos, state.setValue(LAYERS, layers - 1), Block.UPDATE_ALL);
            return;
        }
        boolean grass = Turf.is(level.getBlockState(pos.below()));
        level.setBlock(pos, grass && random.nextInt(TUFT_ONE_IN) == 0 ? Blocks.SHORT_GRASS.defaultBlockState()
                : Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
    }
}

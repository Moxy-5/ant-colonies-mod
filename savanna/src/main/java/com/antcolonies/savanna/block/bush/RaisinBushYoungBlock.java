package com.antcolonies.savanna.block.bush;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.season.Seasons;
import com.antcolonies.savanna.registry.RaisinBushBlocks;
import com.antcolonies.savanna.registry.SavannaItems;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A raisin bush sprout (a few leaves) or a young bush (one block, knee high, its sprays reaching a little past its sides;
 * the plan's step 2): walked through like tall grass. Each grows on Minecraft's random ticks, a sprout into a young bush
 * in about {@link #SPROUT_DAYS} days, a young bush into a grown one in about {@link #YOUNG_DAYS} more when the grown
 * bush's 17 other blocks give way ({@link RaisinBushBlock#unfit}); in the dry season (the shared {@link Seasons}, today
 * always the rains) neither grows. It keeps its shape and turn as it grows. Bone meal grows it one look on, where it has room.
 */
public class RaisinBushYoungBlock extends Block implements BonemealableBlock {
    public static final IntegerProperty SHAPE = RaisinBushBlock.SHAPE;
    public static final DirectionProperty FACING = RaisinBushBlock.FACING;

    /** How long each grows before its next look, on average in game days (my picks). */
    public static final float SPROUT_DAYS = 3F, YOUNG_DAYS = 6F;

    private final RaisinBushShape.Kind kind;

    public RaisinBushYoungBlock(RaisinBushShape.Kind kind, Properties properties) {
        super(properties);
        this.kind = kind;
        registerDefaultState(stateDefinition.any().setValue(SHAPE, 0).setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SHAPE, FACING);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return RaisinBushShape.of(kind, state.getValue(SHAPE)).outline(RaisinBushShape.quarters(state.getValue(FACING)), 0, 0, 0);
    }

    /** Planted from a berry: any of the bush's shapes, any way round; not in water. */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        RandomSource random = context.getLevel().getRandom();
        return !RaisinBushBlock.free(context.getLevel().getBlockState(context.getClickedPos())) ? null : defaultBlockState()
                .setValue(SHAPE, random.nextInt(RaisinBushShape.SHAPES)).setValue(FACING, Direction.from2DDataValue(random.nextInt(4)));
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return new ItemStack(SavannaItems.RAISIN_BERRIES.get());
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return RaisinBushBlock.soilUnder(level, pos);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbour, LevelAccessor level,
            BlockPos pos, BlockPos neighbourPos) {
        return direction == Direction.DOWN && !state.canSurvive(level, pos) ? Blocks.AIR.defaultBlockState()
                : super.updateShape(state, direction, neighbour, level, pos, neighbourPos);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (Seasons.now(level, pos) == Seasons.Season.DRY) {
            return;
        }
        float days = kind == RaisinBushShape.Kind.SPROUT ? SPROUT_DAYS : YOUNG_DAYS;
        if (random.nextFloat() * days * RaisinBushBlock.TICKS_A_DAY < 1F) {
            grow(level, pos, state);
        }
    }

    /** Whether it has room for its next look (a sprout always; a young bush needs the grown one's). */
    private boolean canGrow(LevelReader level, BlockPos pos) {
        return kind == RaisinBushShape.Kind.SPROUT || RaisinBushBlock.unfit(level, pos) == null;
    }

    /** It grows into its next look now, if it can ({@link #canGrow}); whether it did. */
    public boolean grow(ServerLevel level, BlockPos pos, BlockState state) {
        if (!canGrow(level, pos)) {
            return false;
        }
        if (kind == RaisinBushShape.Kind.SPROUT) {
            level.setBlock(pos, RaisinBushBlocks.RAISIN_BUSH_YOUNG.get().defaultBlockState()
                    .setValue(SHAPE, state.getValue(SHAPE)).setValue(FACING, state.getValue(FACING)), Block.UPDATE_ALL);
            return true;
        }
        RaisinBushBlock.plant(level, pos, RaisinBushBlocks.RAISIN_BUSH.get().defaultBlockState()
                .setValue(RaisinBushBlock.SHAPE, state.getValue(SHAPE)).setValue(RaisinBushBlock.FACING, state.getValue(FACING)));
        return true;
    }

    // ---- bone meal: one look on (a grown bush takes none) ----

    @Override
    public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state) {
        return canGrow(level, pos);
    }

    @Override
    public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state) {
        return true;
    }

    @Override
    public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state) {
        grow(level, pos, state);
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }
}

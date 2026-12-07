package com.antcolonies.savanna.block.lily;

import com.antcolonies.season.Seasons;
import com.antcolonies.savanna.registry.LilyBlocks;
import com.antcolonies.savanna.registry.SavannaItems;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A young savanna lily ({@code docs/plans/lilies-and-moth.md}, step 2): the river lily's sprout (one small fan) and young
 * clump (three fans), the impala lily's seedling (a little knob, a stem and a tuft) and young plant; each one block,
 * walked through, drawn in its form's own way ({@link LilyShape}). Each grows on Minecraft's random ticks, the small one
 * into the young in about {@link #smallDays} days, the young into the grown in about {@link #youngDays} more when the
 * grown one's guards' blocks give way ({@link GrownLilyBlock#unfit}); a river lily does not grow in the dry season (the
 * shared {@link Seasons}, today always the rains). It keeps its form and turn as it grows, but by a wall it takes its
 * species' one-sided form leaning away from it ({@link LilyRoom}, asked at each step, so a wall built beside it turns it).
 */
public class LilyYoungBlock extends Block {
    public static final IntegerProperty SHAPE = GrownLilyBlock.SHAPE;
    public static final DirectionProperty FACING = GrownLilyBlock.FACING;

    private final String species, size;

    public LilyYoungBlock(String species, String size, Properties properties) {
        super(properties);
        this.species = species;
        this.size = size;
        registerDefaultState(stateDefinition.any().setValue(SHAPE, 0).setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SHAPE, FACING);
    }

    private boolean river() {
        return species.equals("river_lily");
    }

    private boolean small() {
        return !size.equals("young");
    }

    /** How long the small one grows before it is young, on average in game days (my picks: the river lily fast, the impala lily, a succulent, slow). */
    public float smallDays() {
        return river() ? 2F : 4F;
    }

    /** How long the young one grows before it is grown. */
    public float youngDays() {
        return river() ? 3F : 8F;
    }

    /** The grown block it becomes. */
    public GrownLilyBlock grown() {
        return river() ? LilyBlocks.RIVER_LILY.get() : LilyBlocks.IMPALA_LILY.get();
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return LilyShape.of(species, size, state.getValue(SHAPE)).outline("leafy", GrownLilyBlock.quarters(state), 0, 0, 0);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return grown().soilUnder(level, pos);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbour, LevelAccessor level,
            BlockPos pos, BlockPos neighbourPos) {
        return direction == Direction.DOWN && !state.canSurvive(level, pos) ? Blocks.AIR.defaultBlockState()
                : super.updateShape(state, direction, neighbour, level, pos, neighbourPos);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (river() && Seasons.now(level, pos) == Seasons.Season.DRY) {
            return;
        }
        float days = small() ? smallDays() : youngDays();
        if (random.nextFloat() * days * GrownLilyBlock.TICKS_A_DAY < 1F) {
            grow(level, pos, state);
        }
    }

    /** It grows into its next look now, if it can (a young one needs room for the grown one's guards); whether it did. */
    public boolean grow(ServerLevel level, BlockPos pos, BlockState state) {
        GrownLilyBlock grown = grown();
        LilyRoom.Choice c = LilyRoom.choose(level, pos, grown, state.getValue(SHAPE), state.getValue(FACING), level.random);
        if (small()) {
            Block young = river() ? LilyBlocks.RIVER_LILY_YOUNG.get() : LilyBlocks.IMPALA_LILY_YOUNG.get();
            level.setBlock(pos, LilyRoom.apply(young.defaultBlockState(), c), Block.UPDATE_ALL);
            return true;
        }
        BlockState next = LilyRoom.apply(grown.defaultBlockState(), c);
        if (grown.unfit(level, pos, next) != null) {
            return false;
        }
        grown.plant(level, pos, next, Block.UPDATE_ALL);
        return true;
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return new ItemStack(river() ? SavannaItems.RIVER_LILY_CORM.get() : SavannaItems.IMPALA_LILY_SEED.get());
    }
}

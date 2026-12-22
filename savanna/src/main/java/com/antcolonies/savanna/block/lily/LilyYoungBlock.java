package com.antcolonies.savanna.block.lily;

import java.util.List;
import java.util.function.Supplier;

import com.antcolonies.season.Seasons;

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
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A young savanna lily ({@code docs/plans/lilies-and-moth.md}, step 2): the river lily's sprout (one small fan) and young
 * clump (three fans), the impala lily's seedling (a little knob, a stem and a tuft) and young plant; and the woodland
 * plants' sprouts and young ({@code docs/plans/woodland-color.md}). Each one block, walked through, drawn in its form's
 * own way ({@link LilyShape}). Each grows on Minecraft's random ticks, the small one into the young in about its grown
 * one's {@link GrownLilyBlock#smallDays} days, the young into the grown in about {@link GrownLilyBlock#youngDays} more
 * when the grown one's guards' blocks give way ({@link GrownLilyBlock#unfit}); some rest in the dry season
 * ({@link GrownLilyBlock#youngRestWhenDry}, the shared {@link Seasons}, today always the rains). It keeps its form and
 * turn as it grows, but by a wall a plant that leans takes its species' one-sided form leaning away from it
 * ({@link LilyRoom}, asked at each step, so a wall built beside it turns it).
 */
public class LilyYoungBlock extends Block {
    public static final IntegerProperty SHAPE = GrownLilyBlock.SHAPE;
    public static final DirectionProperty FACING = GrownLilyBlock.FACING;

    private final Supplier<? extends GrownLilyBlock> grown;
    private final String size;

    public LilyYoungBlock(Supplier<? extends GrownLilyBlock> grown, String size, Properties properties) {
        super(properties);
        this.grown = grown;
        this.size = size;
        registerDefaultState(stateDefinition.any().setValue(shapeProperty(), 0).setValue(FACING, Direction.NORTH));
    }

    /** Its form's property, as its grown one's (a static one: this is asked while the block is being made). */
    public IntegerProperty shapeProperty() {
        return SHAPE;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(shapeProperty(), FACING);
    }

    private boolean small() {
        return !size.equals("young");
    }

    /** The grown block it becomes. */
    public GrownLilyBlock grown() {
        return grown.get();
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return LilyShape.of(grown().species(), size, state.getValue(shapeProperty())).outline("leafy", GrownLilyBlock.quarters(state), 0, 0, 0);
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
        GrownLilyBlock grown = grown();
        if (grown.youngRestWhenDry() && Seasons.now(level, pos) == Seasons.Season.DRY) {
            return;
        }
        float days = small() ? grown.smallDays() : grown.youngDays();
        if (random.nextFloat() * days * GrownLilyBlock.TICKS_A_DAY < 1F) {
            grow(level, pos, state);
        }
    }

    /** It grows into its next look now, if it can (a young one needs room for the grown one's guards); whether it did. */
    public boolean grow(ServerLevel level, BlockPos pos, BlockState state) {
        GrownLilyBlock grown = grown();
        int form = state.getValue(shapeProperty());
        Direction facing = state.getValue(FACING);
        LilyRoom.Choice c = grown.leansFromWalls() ? LilyRoom.choose(level, pos, grown, form, facing, level.random) : null;
        if (small()) {
            Block young = grown.youngBlock();
            BlockState next = c != null ? LilyRoom.apply(young.defaultBlockState(), c)
                    : young.defaultBlockState().setValue(((LilyYoungBlock) young).shapeProperty(), form).setValue(FACING, facing);
            level.setBlock(pos, next, Block.UPDATE_ALL);
            return true;
        }
        BlockState next = c != null ? LilyRoom.apply(grown.defaultBlockState(), c)
                : grown.defaultBlockState().setValue(grown.shapeProperty(), form).setValue(GrownLilyBlock.FACING, facing);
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

    /** Broken it gives its seed back, as a sapling does (review R18-14). */
    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return List.of(new ItemStack(grown().seedItem()));
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return new ItemStack(grown().seedItem());
    }
}

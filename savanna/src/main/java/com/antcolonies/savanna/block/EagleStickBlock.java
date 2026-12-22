package com.antcolonies.savanna.block;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A small dead stick lying on the ground under an acacia (2026-11-30 night, {@code docs/plans/eagle-nest.md} step 4;
 * Neon's four looks): a forked stick, a thorny one, a green sprig and a scatter of twigs, each four ways round. Grown
 * umbrella and camel thorns drop them (laid with the land and shed day by day, {@code tree/BranchShedding}); termites eat
 * them as small food (real Macrotermes forage dead twigs), and the martial eagles carry them home to build their nests.
 * Nothing bumps into it; it breaks at once (a stick drops) and needs solid ground under it.
 */
public class EagleStickBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<EagleStickBlock> CODEC = simpleCodec(EagleStickBlock::new);

    /** Its look (Neon's models {@code eagle_stick_<look>}). */
    public enum Look implements StringRepresentable {
        FORK("fork"), THORN("thorn"), GREEN("green"), SCATTER("scatter");

        private final String name;

        Look(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public static final EnumProperty<Look> VARIANT = EnumProperty.create("variant", Look.class);
    private static final VoxelShape SHAPE = Block.box(1.0, 0.0, 1.0, 15.0, 3.0, 15.0);

    public EagleStickBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(VARIANT, Look.FORK));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, VARIANT);
    }

    /** A stick lying this way, of this look. */
    public static BlockState lying(Block block, Look look, Direction facing) {
        return block.defaultBlockState().setValue(VARIANT, look).setValue(FACING, facing);
    }

    /** A dropped stick, its look and way round by the dice (the scatter of twigs less often than a whole stick). */
    public static BlockState dropped(Block block, RandomSource dice) {
        int r = dice.nextInt(10);
        Look look = r < 4 ? Look.FORK : r < 7 ? Look.THORN : r < 9 ? Look.SCATTER : Look.GREEN;
        return lying(block, look, Direction.Plane.HORIZONTAL.getRandomDirection(dice));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockPos below = pos.below();
        return level.getBlockState(below).isFaceSturdy(level, below, Direction.UP);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level, BlockPos pos,
            BlockPos neighborPos) {
        return direction == Direction.DOWN && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState()
                : super.updateShape(state, direction, neighbor, level, pos, neighborPos);
    }

    /** Whether a stick may lie in this cell: an open one (air, or a plant it lies over), on solid ground. */
    public static boolean fits(LevelReader level, BlockPos pos) {
        BlockState here = level.getBlockState(pos);
        boolean open = here.isAir() || here.canBeReplaced() && here.getFluidState().isEmpty()
                && !(here.getBlock() instanceof net.minecraft.world.level.block.DoublePlantBlock);
        BlockPos below = pos.below();
        return open && level.getBlockState(below).isFaceSturdy(level, below, Direction.UP);
    }
}

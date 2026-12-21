package com.antcolonies.savanna.block.kopje;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import org.jetbrains.annotations.Nullable;

/**
 * A rock fig's root hanging through a grotto's roof ({@code docs/plans/rocky-steppe.md}, step 5; Neon's model): a fig on a kopje sends its
 * roots down every crack to water, and in a cave they hang pale and bare to the floor. A thick {@code top} under the rock, a thinner
 * {@code mid}, a pointed {@code tip}, each worked out from the blocks above and below; it hangs from rock or from more root and falls
 * with what it hangs from. Climbable (tag {@code minecraft:climbable}), nothing to bump into.
 */
public class CaveRootBlock extends Block {
    public static final MapCodec<CaveRootBlock> CODEC = simpleCodec(CaveRootBlock::new);

    public enum Part implements StringRepresentable {
        TOP("top"), MID("mid"), TIP("tip");

        private final String name;

        Part(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);
    private static final VoxelShape TOP = Block.box(5, 0, 5, 11, 16, 11), MID = Block.box(6, 0, 6, 10, 16, 10), TIP = Block.box(6.5, 3, 6.5, 9.5, 16, 9.5);

    public CaveRootBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(PART, Part.TIP));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PART);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(PART)) {
            case TOP -> TOP;
            case MID -> MID;
            case TIP -> TIP;
        };
    }

    /** Which part a root block is with these above and below it. */
    public Part part(boolean rootAbove, boolean rootBelow) {
        return !rootBelow ? Part.TIP : rootAbove ? Part.MID : Part.TOP;
    }

    private Part part(LevelReader level, BlockPos pos) {
        return part(level.getBlockState(pos.above()).is(this), level.getBlockState(pos.below()).is(this));
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockState above = level.getBlockState(pos.above());
        // (a grotto's vault is often cut to an upper half slab or an upside-down stair there: rock over it all the same, review R17-6)
        return above.is(this) || above.isFaceSturdy(level, pos.above(), Direction.DOWN)
                || above.getBlock() instanceof SlabBlock && above.getValue(SlabBlock.TYPE) == SlabType.TOP
                || above.getBlock() instanceof StairBlock && above.getValue(StairBlock.HALF) == Half.TOP;
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbour, LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        if (direction.getAxis() != Direction.Axis.Y) {
            return state;
        }
        if (!canSurvive(state, level, pos)) {
            return Blocks.AIR.defaultBlockState();
        }
        return state.setValue(PART, part(level, pos));
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = defaultBlockState().setValue(PART, part(context.getLevel(), context.getClickedPos()));
        return canSurvive(state, context.getLevel(), context.getClickedPos()) ? state : null;
    }
}

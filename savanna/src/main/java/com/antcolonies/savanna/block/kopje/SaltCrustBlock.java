package com.antcolonies.savanna.block.kopje;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Sparkling crystalline mineral salt floor crust ({@code antcolonies:kopje_salt_crust})
 * ringing Kitum Salt-Lick Pillars and evaporating rimstone pool edges.
 */
public class SaltCrustBlock extends Block {
    public static final MapCodec<SaltCrustBlock> CODEC = simpleCodec(SaltCrustBlock::new);

    public enum Stage implements StringRepresentable {
        THIN("thin"), THICK("thick"), CLUSTER("cluster");

        private final String name;

        Stage(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public static final EnumProperty<Stage> STAGE = EnumProperty.create("stage", Stage.class);
    private static final VoxelShape THIN_SHAPE = Block.box(1, 0, 1, 15, 2, 15);
    private static final VoxelShape THICK_SHAPE = Block.box(0.5, 0, 0.5, 15.5, 5, 15.5);
    private static final VoxelShape CLUSTER_SHAPE = Block.box(1, 0, 1, 15, 8, 15);

    public SaltCrustBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(STAGE, Stage.THIN));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(STAGE);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(STAGE)) {
            case THIN -> THIN_SHAPE;
            case THICK -> THICK_SHAPE;
            case CLUSTER -> CLUSTER_SHAPE;
        };
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbour, LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        if (direction == Direction.DOWN && !canSurvive(state, level, pos)) {
            return Blocks.AIR.defaultBlockState();
        }
        return state;
    }
}

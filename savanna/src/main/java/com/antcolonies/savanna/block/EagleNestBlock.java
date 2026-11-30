package com.antcolonies.savanna.block;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The martial eagle's nest (2026-11-30, {@code docs/plans/eagle-nest.md}; Neon's look, approved by the user): a big
 * platform of sticks in its tree's main fork, one block whose model reaches a block past its cell on every side (up to
 * 3 blocks across). Four {@link #STAGE}s: 0 a few sticks across the fork, 1 the stick platform, 2 the finished nest lined
 * with dry grass, down and green sprigs, 3 an old one built up over the years. Its solid part is the middle cell up to
 * the cup's floor, where a bird (or a player) stands; an egg lies in the cell over it ({@link EagleEggBlock}).
 */
public class EagleNestBlock extends Block {
    public static final MapCodec<EagleNestBlock> CODEC = simpleCodec(EagleNestBlock::new);
    public static final IntegerProperty STAGE = IntegerProperty.create("stage", 0, 3);
    /** The lined stage, the first an egg is laid in. */
    public static final int LINED = 2;
    /**
     * Each stage's floor (pixels over the block's foot): the sticks across the fork, the platform's top, the cup's straw
     * (Neon's models: 3.5, 10, 12.2 and 16.7; an old nest's cup is a little over its block, its floor kept at the top).
     */
    private static final double[] FLOOR = {3.0, 10.0, 12.0, 16.0};
    private static final VoxelShape[] SHAPES = new VoxelShape[FLOOR.length];

    static {
        for (int i = 0; i < FLOOR.length; i++) {
            SHAPES[i] = Block.box(0, 0, 0, 16, FLOOR[i], 16);
        }
    }

    public EagleNestBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(STAGE, LINED));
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
        return SHAPES[state.getValue(STAGE)];
    }

    /** The cup's floor, where a bird stands (blocks over the block's foot). */
    public static double floor(BlockState state) {
        return FLOOR[state.getValue(STAGE)] / 16.0;
    }

    /** Whether an egg may be laid in it: a lined nest (or an old one). */
    public static boolean lined(BlockState state) {
        return state.getBlock() instanceof EagleNestBlock && state.getValue(STAGE) >= LINED;
    }
}

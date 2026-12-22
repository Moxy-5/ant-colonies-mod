package com.antcolonies.savanna.block;

import com.antcolonies.savanna.registry.AcaciaBlocks;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A root step on the ground beside a new acacia's trunk (Neon's V2, the remake's step 4; Neon's models
 * {@code <kind>_root_step_<1..3>[_dead]}): step 1 the tallest, next to the trunk, step 3 the lowest, farthest out.
 */
public class AcaciaRootBlock extends Block {
    public static final MapCodec<AcaciaRootBlock> CODEC = simpleCodec(AcaciaRootBlock::new);
    public static final IntegerProperty STEP = IntegerProperty.create("step", 1, 3);
    public static final BooleanProperty DEAD = BooleanProperty.create("dead");
    /** Neon's boxes: step 1 9 px high, step 2 6, step 3 3.2 and narrower. */
    private static final VoxelShape[] SHAPES = { box(1, 0, 1, 15, 9, 15), box(1, 0, 1, 15, 6, 15), box(2.5, 0, 2.5, 13.5, 3.2, 13.5) };

    public AcaciaRootBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(STEP, 1).setValue(DEAD, false).setValue(AcaciaTrunkBlock.CHARRED, false));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(STEP, DEAD, AcaciaTrunkBlock.CHARRED);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(STEP) - 1];
    }

    /** Creative's middle mouse button gives its tree's log: it has no item of its own (review R21-56). */
    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return new ItemStack(AcaciaBlocks.log(state.is(AcaciaBlocks.UMBRELLA_THORN.root().get()), state.getValue(DEAD), AcaciaTrunkBlock.isCharred(state)));
    }
}

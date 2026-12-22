package com.antcolonies.savanna.block;

import com.antcolonies.savanna.registry.AcaciaBlocks;
import com.antcolonies.savanna.registry.TreeBlocks;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A wisp of leaves, thorns or pods hanging in the cell under a new acacia's leaf (Neon's V2, the remake's step 4): two
 * crossed planes, as the page draws them; gone with the leaf over it (review R18-9: it hung on in the air).
 */
public class AcaciaHangingBlock extends Block {
    public static final MapCodec<AcaciaHangingBlock> CODEC = simpleCodec(AcaciaHangingBlock::new);
    private static final VoxelShape SHAPE = box(2, 1, 2, 14, 16, 14);

    public AcaciaHangingBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    /** Creative's middle mouse button gives the thorns or pods it is, a wisp of leaves what it hangs from: it has no item of its own (review R21-56). */
    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        if (state.is(AcaciaBlocks.HANGING_THORNS.get())) {
            return new ItemStack(TreeBlocks.THORNY_TWIG);
        }
        if (state.is(AcaciaBlocks.CAMEL_THORN_HANGING_PODS.get())) {
            return new ItemStack(TreeBlocks.CAMEL_THORN_PODS);
        }
        BlockState over = level.getBlockState(pos.above());
        return over.getBlock().getCloneItemStack(level, pos.above(), over);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockState over = level.getBlockState(pos.above());
        return over.is(BlockTags.LEAVES) || over.getBlock() instanceof AcaciaLeavesBlock || over.getBlock() instanceof AcaciaLimbBlock;
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState beside, LevelAccessor level, BlockPos pos, BlockPos besidePos) {
        return side == Direction.UP && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState() : super.updateShape(state, side, beside, level, pos, besidePos);
    }
}

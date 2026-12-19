package com.antcolonies.savanna.block;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Wine-red oat grass (after red oat grass, <i>Themeda triandra</i>; the user's approved look, 2026-12-17, "that look amazing";
 * {@code docs/plans/whole-steppes.md}): the gold plain's own blades, gold at the foot and wine red above. It grows in patches on the
 * rocky steppe's silver turf ({@code worldgen/GrassFields#steppe}) and stays as it was laid. Not termite food, and the termites'
 * lists do not know it (the user, 2026-12-14: nothing of theirs changes before Termites 2.0).
 */
public class WineGrassBlock extends BushBlock implements SwayingPlant {
    public static final MapCodec<WineGrassBlock> CODEC = simpleCodec(WineGrassBlock::new);
    /** Which of its four drawn shapes. */
    public static final IntegerProperty VARIANT = IntegerProperty.create("variant", 0, 3);
    private static final VoxelShape SHAPE = Block.box(2.0, 0.0, 2.0, 14.0, 13.0, 14.0);

    public WineGrassBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(VARIANT, 0));
    }

    @Override
    protected MapCodec<? extends BushBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(VARIANT);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        Vec3 offset = state.getOffset(level, pos);
        return SHAPE.move(offset.x, offset.y, offset.z);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(VARIANT, context.getLevel().getRandom().nextInt(4));
    }

    // How it bends in the wind ({@code client/LilySway}): as our other grass.

    @Override
    public Feel feel() {
        return Feel.GRASS;
    }

    @Override
    public double swayTop(BlockState state) {
        return 1;
    }

    @Override
    public double swaySpread(BlockState state) {
        return 0.5;
    }

    // Fire takes it as Minecraft's grass.

    @Override
    public int getFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return 100;
    }

    @Override
    public int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return 60;
    }
}

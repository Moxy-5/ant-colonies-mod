package com.antcolonies.savanna.block.steppe;

import com.antcolonies.savanna.block.SwayingPlant;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Silver Bushman grass, the pale feathery tufts in the kopjes' gravel pockets ({@code docs/plans/rocky-steppe.md}, step 3; Neon's look, two
 * heights, both one block). It stays as it was laid; bone meal grows a short one tall. Not termite food (nothing of theirs changes
 * before Termites 2.0).
 */
public class SilverBushmanGrassBlock extends BushBlock implements BonemealableBlock, SwayingPlant {
    public static final MapCodec<SilverBushmanGrassBlock> CODEC = simpleCodec(SilverBushmanGrassBlock::new);

    public enum Form implements StringRepresentable {
        TALL("tall"), SHORT("short");

        private final String name;

        Form(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public static final EnumProperty<Form> FORM = EnumProperty.create("form", Form.class);
    private static final VoxelShape TALL = Block.box(2, 0, 2, 14, 15, 14), SHORT = Block.box(3, 0, 3, 13, 9, 13);

    public SilverBushmanGrassBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FORM, Form.TALL));
    }

    @Override
    protected MapCodec<? extends BushBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FORM);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(FORM) == Form.TALL ? TALL : SHORT;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FORM, context.getLevel().getRandom().nextInt(3) == 0 ? Form.SHORT : Form.TALL);
    }

    @Override
    public Feel feel() {
        return Feel.GRASS;
    }

    @Override
    public double swayTop(BlockState state) {
        return state.getValue(FORM) == Form.TALL ? 1 : 0.6;
    }

    @Override
    public double swaySpread(BlockState state) {
        return 0.5;
    }

    @Override
    public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state) {
        return state.getValue(FORM) == Form.SHORT;
    }

    @Override
    public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state) {
        return true;
    }

    @Override
    public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state) {
        level.setBlock(pos, state.setValue(FORM, Form.TALL), Block.UPDATE_CLIENTS);
    }

    @Override
    public int getFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return 100;
    }

    @Override
    public int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return 60;
    }
}

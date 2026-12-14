package com.antcolonies.savanna.block;

import com.antcolonies.savanna.registry.SavannaBlocks;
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
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Pink rose plume grass (Neon's, after Natal redtop, <i>Melinis repens</i>; {@code docs/plans/red-thornveld.md}): the grass that comes
 * up where soil was torn open, so it lines the red thornveld's trails ({@code worldgen/GrassFields#thornveld}). Its plumes go from wine
 * red through dusty pink to silver ({@link Stage}); new land has patches of each, and it stays as it was laid: it will turn with the
 * gold grass once there are seasons. Not termite food, and the termites' lists do not know it (the user, 2026-12-14: nothing of theirs
 * changes before Termites 2.0). Bone meal grows it tall.
 */
public class RosePlumeGrassBlock extends BushBlock implements BonemealableBlock, SwayingPlant {
    public static final MapCodec<RosePlumeGrassBlock> CODEC = simpleCodec(RosePlumeGrassBlock::new);

    /** How far through its year its plumes are. */
    public enum Stage implements StringRepresentable {
        FRESH("fresh"), DRYING("drying"), BLEACHED("bleached");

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
    /** Which of its drawn shapes: three short ones; the tall plant has two. */
    public static final IntegerProperty VARIANT = IntegerProperty.create("variant", 0, 2);
    private static final VoxelShape SHAPE = Block.box(2.0, 0.0, 2.0, 14.0, 13.0, 14.0);

    public RosePlumeGrassBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(STAGE, Stage.FRESH).setValue(VARIANT, 0));
    }

    @Override
    protected MapCodec<? extends BushBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(STAGE, VARIANT);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        Vec3 offset = state.getOffset(level, pos);
        return SHAPE.move(offset.x, offset.y, offset.z);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(VARIANT, context.getLevel().getRandom().nextInt(3));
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

    @Override
    public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state) {
        return level.getBlockState(pos.above()).isAir();
    }

    @Override
    public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state) {
        return true;
    }

    @Override
    public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state) {
        BlockState tall = SavannaBlocks.TALL_ROSE_PLUME_GRASS.get().defaultBlockState().setValue(STAGE, state.getValue(STAGE))
                .setValue(TallRosePlumeGrassBlock.VARIANT, random.nextInt(2));
        if (tall.canSurvive(level, pos) && level.isEmptyBlock(pos.above())) {
            DoublePlantBlock.placeAt(level, tall, pos, 2);
        }
    }

    // Fire takes it as Minecraft's grass, half as well while it is fresh (as DryGrassBlock).

    @Override
    public int getFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return flammability(state);
    }

    @Override
    public int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return fireSpread(state);
    }

    static int flammability(BlockState state) {
        return state.getValue(STAGE) == Stage.FRESH ? 50 : 100;
    }

    static int fireSpread(BlockState state) {
        return state.getValue(STAGE) == Stage.FRESH ? 30 : 60;
    }
}

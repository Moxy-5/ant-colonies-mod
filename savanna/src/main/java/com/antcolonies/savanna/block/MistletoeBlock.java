package com.antcolonies.savanna.block;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.savanna.block.plant.Blooming;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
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
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The matchstick mistletoe (<i>Tapinanthus</i>): a green clump growing on a tree, hanging under its leaves or wood or sitting on the
 * side of its trunk ({@link #FACING}: the way to the trunk), in leaf, in orange flower, then in red berry, round again on random ticks
 * (about 10 days a round, my pick, as the raisin bush's). It drops off when what it grows on goes.
 */
public class MistletoeBlock extends Block implements Blooming {
    public static final MapCodec<MistletoeBlock> CODEC = simpleCodec(MistletoeBlock::new);

    public enum Mount implements StringRepresentable {
        HANGING("hanging"), SIDE("side");

        private final String name;

        Mount(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public enum Stage implements StringRepresentable {
        LEAFY("leafy"), BLOOM("bloom"), BERRIES("berries");

        private final String name;

        Stage(String name) {
            this.name = name;
        }

        public Stage next() {
            return values()[(ordinal() + 1) % values().length];
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public static final EnumProperty<Mount> MOUNT = EnumProperty.create("mount", Mount.class);
    public static final EnumProperty<Stage> STAGE = EnumProperty.create("stage", Stage.class);
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    /** One random tick in this many moves it on a stage (a block gets one about every 68 seconds near a player: about 3.3 days a stage). */
    private static final int MOVES_ON_ONE_IN = 60;
    private static final VoxelShape HANGS = box(2, 2, 2, 14, 16, 14);
    private static final VoxelShape[] SIDES = {box(2, 2, 4, 14, 14, 16), box(0, 2, 2, 12, 14, 14), box(2, 2, 0, 14, 14, 12), box(4, 2, 2, 16, 14, 14)}; // south, west, north, east

    public MistletoeBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(MOUNT, Mount.HANGING).setValue(STAGE, Stage.BLOOM).setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(MOUNT, STAGE, FACING);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(MOUNT) == Mount.HANGING ? HANGS : SIDES[state.getValue(FACING).get2DDataValue()];
    }

    /** The way to what it grows on. */
    private static Direction host(BlockState state) {
        return state.getValue(MOUNT) == Mount.HANGING ? Direction.UP : state.getValue(FACING);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockState on = level.getBlockState(pos.relative(host(state)));
        return on.is(BlockTags.LOGS) || on.is(com.antcolonies.savanna.registry.TreeBlocks.TREE_WOOD)
                || state.getValue(MOUNT) == Mount.HANGING && (on.is(BlockTags.LEAVES) || on.is(com.antcolonies.savanna.registry.TreeBlocks.TREE_LEAVES));
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return direction == host(state) && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState()
                : super.updateShape(state, direction, neighbor, level, pos, neighborPos);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        for (Direction d : context.getNearestLookingDirections()) {
            BlockState state = d == Direction.UP ? defaultBlockState() : d.getAxis().isHorizontal() ? defaultBlockState().setValue(MOUNT, Mount.SIDE).setValue(FACING, d) : null;
            if (state != null && state.canSurvive(context.getLevel(), context.getClickedPos())) {
                return state;
            }
        }
        return null;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (random.nextInt(MOVES_ON_ONE_IN) == 0) {
            level.setBlock(pos, state.setValue(STAGE, state.getValue(STAGE).next()), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public int blooms(BlockState state) {
        return state.getValue(STAGE) == Stage.BLOOM ? FLOWER : 0;
    }

    @Override
    public List<Vec3> flowers(BlockState state) {
        return blooms(state) > 0 ? List.of(new Vec3(0.5, 0.3, 0.5)) : List.of();
    }
}

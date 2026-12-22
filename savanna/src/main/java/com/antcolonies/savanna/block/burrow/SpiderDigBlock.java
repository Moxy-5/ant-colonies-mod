package com.antcolonies.savanna.block.burrow;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.savanna.animal.SpiderBurrow;
import com.antcolonies.savanna.animal.SpiderDig;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The earth a king baboon spider is digging (the dig plan's step 4, part A, {@code docs/plans/spider-dig.md}; the look the
 * user approved on its page, 2026-12-05): one block with three ways of being cut, as the ring's own rule
 * ({@link SpiderBurrowRing#dugHeight}). {@link Cut#TOP_GRASS}: the mouth's grass block dug down from its top in the
 * opening's shape, its floor {@link #DEPTH} x 4 pixels down (4 is through, the mouth before its lining). {@link Cut#TOP}:
 * the same in the shaft's plain earth. {@link Cut#SIDE}: the chamber's earth, a tunnel 8 pixels wide cut in from its
 * {@link #FACING} side (the shaft's way). Only the face being dug is fresh earth; the walls are the finished blocks' own.
 * Light comes in as through the burrow's mouth, the guard stands over the mouth's dig from the first trip, and broken (not
 * dug on), the whole dig is filled back ({@link SpiderDig#spoiled}). Breaks to dirt.
 */
public class SpiderDigBlock extends Block {
    /** How the block is being dug. */
    public enum Cut implements StringRepresentable {
        TOP_GRASS("top_grass"), TOP("top"), SIDE("side");

        private final String name;

        Cut(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public static final EnumProperty<Cut> CUT = EnumProperty.create("cut", Cut.class);
    /** How far it is dug, in quarter blocks (1 to 4). */
    public static final IntegerProperty DEPTH = IntegerProperty.create("depth", 1, 4);
    /** A side cut's open side (the shaft's way); the top cuts keep it at west. */
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;

    public SpiderDigBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(CUT, Cut.TOP_GRASS).setValue(DEPTH, 1).setValue(FACING, Direction.WEST));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(CUT, DEPTH, FACING);
    }

    /** The block at a cut and depth (a side cut open toward {@code facing}). */
    public BlockState at(Cut cut, int depth, Direction facing) {
        return defaultBlockState().setValue(CUT, cut).setValue(DEPTH, Math.max(1, Math.min(4, depth)))
                .setValue(FACING, cut == Cut.SIDE ? facing : Direction.WEST);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SpiderBurrowRing.dug(state.getValue(CUT) == Cut.SIDE, state.getValue(DEPTH), state.getValue(FACING));
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (state.getValue(CUT) == Cut.TOP_GRASS) {
            SpiderBurrow.guard(level, pos);
        }
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighborBlock, BlockPos neighborPos,
            boolean movedByPiston) {
        super.neighborChanged(state, level, pos, neighborBlock, neighborPos, movedByPiston);
        if (state.getValue(CUT) == Cut.TOP_GRASS && neighborPos.equals(pos.above())) {
            SpiderBurrow.guard(level, pos);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && !SpiderDig.partOfADig(newState)) {
            SpiderDig.spoiled(level, pos, state);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    public SoundType getSoundType(BlockState state, LevelReader level, BlockPos pos, @Nullable Entity entity) {
        return state.getValue(CUT) == Cut.TOP_GRASS ? SoundType.GRASS : SoundType.GRAVEL;
    }

    @Override
    protected int getLightBlock(BlockState state, BlockGetter level, BlockPos pos) {
        return BurrowAirBlock.LIGHT_BLOCK;
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return false;
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    @Override
    public @Nullable PathType getBlockPathType(BlockState state, BlockGetter level, BlockPos pos, @Nullable Mob mob) {
        return PathType.BLOCKED;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.getValue(CUT) == Cut.SIDE ? state.setValue(FACING, rotation.rotate(state.getValue(FACING))) : state;
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.getValue(CUT) == Cut.SIDE ? state.rotate(mirror.getRotation(state.getValue(FACING))) : state;
    }
}

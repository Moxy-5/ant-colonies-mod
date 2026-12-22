package com.antcolonies.savanna.block.hole;

import com.antcolonies.savanna.tree.TreeHoles;
import com.mojang.serialization.MapCodec;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/**
 * A hole in a tree's trunk (the tree holes' plan {@code docs/plans/tree-holes.md}, step 1; its look approved by the user on
 * the page {@code references/tree_hole_look.html}, 2026-12-09: "that looks perfect"): two blocks of a trunk, the lower and
 * the upper, its almond-shaped opening across both, facing out. It is a hole, not a hive: bees moving in swap its two
 * blocks for their hollow ({@link #setPair}), and it is home to nothing yet.
 *
 * <p>It keeps no data of its own. Its bark and paint are the trunk's, picked when it is drawn ({@code client/TrunkLook}):
 * an umbrella thorn's, a camel thorn's, a baobab's, a dead tree's silver or a burnt one's black, so it changes with its
 * tree by itself. Its upper block put down signs the hole into the holes' list ({@link TreeHoles}), taken away signs it
 * out, so the list never drifts from the world.
 *
 * <p>The two halves go together: one gone, the other goes too. A whole block to walk into and for routes; light gets in
 * ({@code noOcclusion}), so its inside is drawn lit from its own cell. Not tree wood by tag (a bracket fungus would grow
 * in its mouth and a moth cling to its front); the few rules that read a trunk ask {@link #is} too.
 */
public class TreeHoleBlock extends Block {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;
    public static final MapCodec<TreeHoleBlock> CODEC = simpleCodec(TreeHoleBlock::new);

    public TreeHoleBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(HALF, DoubleBlockHalf.LOWER));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, HALF);
    }

    /** Whether a block is a tree hole (either half). */
    public static boolean is(@Nullable BlockState state) {
        return state != null && state.getBlock() instanceof TreeHoleBlock;
    }

    public static boolean upper(BlockState state) {
        return state.getValue(HALF) == DoubleBlockHalf.UPPER;
    }

    /** A hole's half, facing out this way. */
    public BlockState half(Direction facing, boolean upper) {
        return defaultBlockState().setValue(FACING, facing).setValue(HALF, upper ? DoubleBlockHalf.UPPER : DoubleBlockHalf.LOWER);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level,
            BlockPos pos, BlockPos neighborPos) {
        if (upper(state) ? direction == Direction.DOWN && !(neighbor.is(this) && !upper(neighbor))
                : direction == Direction.UP && !(neighbor.is(this) && upper(neighbor))) {
            return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, direction, neighbor, level, pos, neighborPos);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        if (!upper(state)) {
            return true;
        }
        BlockState below = level.getBlockState(pos.below());
        return below.is(this) && !upper(below);
    }

    /** Put down (not a change of its own state): the hole joins the holes' list. */
    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        super.onPlace(state, level, pos, old, moved);
        if (level instanceof ServerLevel server && upper(state) && !(old.is(this) && upper(old))) {
            TreeHoles.get(server).placed(pos, state.getValue(FACING));
        }
    }

    /** Taken away (not a change of its own state): it leaves the holes' list. */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moved) {
        if (level instanceof ServerLevel server && upper(state) && !(now.is(this) && upper(now))) {
            TreeHoles.get(server).removed(pos);
        }
        super.onRemove(state, level, pos, now, moved);
    }

    /**
     * Puts two blocks paired as halves (a hole's, a bee hollow's, or the trunk back) at {@code upper} and the block under
     * it at once: neither half's pairing check runs till both are in, so none is lost on the way (one half put alone
     * finds the other's old half beside it and drops to air, its partner after it: the critic's finding, 2026-12-09).
     * The world round them is told after.
     */
    public static void setPair(LevelAccessor level, BlockPos upper, BlockState upperState, BlockState lowerState) {
        BlockPos lower = upper.below();
        int quiet = Block.UPDATE_ALL | Block.UPDATE_KNOWN_SHAPE;
        level.setBlock(lower, lowerState, quiet);
        level.setBlock(upper, upperState, quiet);
        for (BlockPos p : new BlockPos[] {lower, upper}) {
            level.getBlockState(p).updateNeighbourShapes(level, p, Block.UPDATE_ALL);
        }
    }
}

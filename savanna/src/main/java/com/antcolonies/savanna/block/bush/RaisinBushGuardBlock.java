package com.antcolonies.savanna.block.bush;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * One of a grown raisin bush's 17 guards (the plan's step 2): invisible, nothing to bump into, light passing as through
 * air; its block state says where its bush's root block is. It is part of the bush: its outline is the whole bush's (so
 * the bush is outlined and clicked as one wherever it is pointed at), using it picks the bush, breaking it breaks the
 * bush, and when it goes any other way (water, a piston) the bush goes with it. A wall to Minecraft's route planning, two
 * blocks tall (the spider burrow's lesson: a "blocked" block one tall makes the space over it look like ground), so
 * routes go round the bush and nothing walks into it.
 */
public class RaisinBushGuardBlock extends Block {
    /** Its place round its bush's root block: x and z from -1 to 1 (stored plus 1), y 0 or 1. */
    public static final IntegerProperty OX = IntegerProperty.create("ox", 0, 2);
    public static final IntegerProperty OY = IntegerProperty.create("oy", 0, 1);
    public static final IntegerProperty OZ = IntegerProperty.create("oz", 0, 2);

    public RaisinBushGuardBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(OX, 0).setValue(OY, 0).setValue(OZ, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(OX, OY, OZ);
    }

    /** The guard at offset o from its bush's root block. */
    public BlockState around(Vec3i o) {
        return defaultBlockState().setValue(OX, o.getX() + 1).setValue(OY, o.getY()).setValue(OZ, o.getZ() + 1);
    }

    /** Its bush's root block. */
    public static BlockPos root(BlockPos pos, BlockState state) {
        return pos.offset(1 - state.getValue(OX), -state.getValue(OY), 1 - state.getValue(OZ));
    }

    /**
     * Whether a guard at feet level is part of a living (unburned) bush: cover beside it for the scrub hare
     * ({@code ScrubHareGoals.coverAt}).
     */
    public static boolean leafyAt(BlockGetter level, BlockPos pos, BlockState state) {
        if (!(state.getBlock() instanceof RaisinBushGuardBlock) || state.getValue(OY) != 0) {
            return false;
        }
        BlockState bush = bush(level, root(pos, state));
        return bush != null && RaisinBushBlock.living(bush);
    }

    /** Its bush's state, or null when the bush is gone. */
    private static @Nullable BlockState bush(BlockGetter level, BlockPos root) {
        BlockState b = level.getBlockState(root);
        return b.getBlock() instanceof RaisinBushBlock ? b : null;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        BlockPos root = root(pos, state);
        BlockState bush = bush(level, root);
        if (bush == null) {
            return Shapes.empty();
        }
        return RaisinBushBlock.shapeOf(bush).outline(RaisinBushShape.quarters(bush.getValue(RaisinBushBlock.FACING)),
                pos.getX() - root.getX(), pos.getY() - root.getY(), pos.getZ() - root.getZ());
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        BlockPos root = root(pos, state);
        BlockState bush = bush(level, root);
        return bush == null ? InteractionResult.PASS : bush.useWithoutItem(level, player, hit.withPosition(root));
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        BlockPos root = root(pos, state);
        if (!level.isClientSide && bush(level, root) != null) {
            level.destroyBlock(root, !player.isCreative(), player);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!newState.is(this) && !level.isClientSide) {
            BlockPos root = root(pos, state);
            if (bush(level, root) != null) {
                level.destroyBlock(root, true);
            }
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        RaisinBushBlock.slow(state, entity);
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    @Override
    public @Nullable PathType getBlockPathType(BlockState state, BlockGetter level, BlockPos pos, @Nullable Mob mob) {
        return PathType.BLOCKED;
    }
}

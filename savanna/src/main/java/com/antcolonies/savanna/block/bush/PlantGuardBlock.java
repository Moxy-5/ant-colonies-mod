package com.antcolonies.savanna.block.bush;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealableBlock;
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
 * One of a plant's guards (the raisin bush's 17, the lilies' few; {@link GuardedPlant}): invisible, nothing to bump
 * into, light passing as through air; its block state says where its plant's root block is (x and z from -1 to 1, y 0
 * or 1). It is part of the plant: its outline is the whole plant's, using it uses the plant, breaking it breaks the
 * plant, bone meal on it goes to the plant, and when it goes any other way (water, a piston) the plant goes with it. A
 * wall to Minecraft's route planning when its plant says so ({@link GuardedPlant#guardWall}; every raisin bush guard, {@link #walls}), else walked through.
 */
public class PlantGuardBlock extends Block implements BonemealableBlock {
    /** Its place round its plant's root block: x and z from -1 to 1 (stored plus 1), y 0 or 1. */
    public static final IntegerProperty OX = IntegerProperty.create("ox", 0, 2);
    public static final IntegerProperty OY = IntegerProperty.create("oy", 0, 1);
    public static final IntegerProperty OZ = IntegerProperty.create("oz", 0, 2);

    /** Whether every guard of this block is a wall to routes, whatever its plant (the raisin bush's). */
    private final boolean walls;

    public PlantGuardBlock(Properties properties, boolean walls) {
        super(properties);
        this.walls = walls;
        registerDefaultState(stateDefinition.any().setValue(OX, 0).setValue(OY, 0).setValue(OZ, 0));
    }

    /** Whether every guard of this block is a wall to routes (a bush's). */
    public boolean walls() {
        return walls;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(OX, OY, OZ);
    }

    /** The guard at offset o from its plant's root block. */
    public BlockState around(Vec3i o) {
        return defaultBlockState().setValue(OX, o.getX() + 1).setValue(OY, o.getY()).setValue(OZ, o.getZ() + 1);
    }

    /** Its plant's root block. */
    public static BlockPos root(BlockPos pos, BlockState state) {
        return pos.offset(1 - state.getValue(OX), -state.getValue(OY), 1 - state.getValue(OZ));
    }

    /** Its plant's root block state, or null when the plant is gone. */
    public static @Nullable BlockState plant(BlockGetter level, BlockPos root) {
        BlockState b = level.getBlockState(root);
        return b.getBlock() instanceof GuardedPlant ? b : null;
    }

    /** Puts a plant's guards at these offsets from its root block. */
    public void guard(LevelAccessor level, BlockPos root, Iterable<? extends Vec3i> offsets, int flags) {
        for (Vec3i o : offsets) {
            level.setBlock(root.offset(o), around(o), flags);
        }
    }

    /** Takes away every guard round and over root that points back at it (its plant gone or changed). */
    public static void unguard(Level level, BlockPos root) {
        for (int y = 0; y <= 1; y++) {
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    BlockPos p = root.offset(x, y, z);
                    BlockState g = level.getBlockState(p);
                    if (g.getBlock() instanceof PlantGuardBlock && root(p, g).equals(root)) {
                        level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    }
                }
            }
        }
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        BlockPos root = root(pos, state);
        BlockState plant = plant(level, root);
        if (plant == null) {
            return Shapes.empty();
        }
        return ((GuardedPlant) plant.getBlock()).outlineFrom(plant, pos.getX() - root.getX(), pos.getY() - root.getY(),
                pos.getZ() - root.getZ());
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        BlockPos root = root(pos, state);
        BlockState plant = plant(level, root);
        return plant == null ? InteractionResult.PASS : plant.useWithoutItem(level, player, hit.withPosition(root));
    }

    // ---- bone meal: its plant's, if that takes any (a horned melon's sprout, pointed at through its guards) ----

    @Override
    public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state) {
        BlockPos root = root(pos, state);
        BlockState plant = plant(level, root);
        return plant != null && plant.getBlock() instanceof BonemealableBlock b && b.isValidBonemealTarget(level, root, plant);
    }

    @Override
    public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state) {
        return true;
    }

    @Override
    public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state) {
        BlockPos root = root(pos, state);
        BlockState plant = plant(level, root);
        if (plant != null && plant.getBlock() instanceof BonemealableBlock b) {
            b.performBonemeal(level, random, root, plant);
        }
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        BlockPos root = root(pos, state);
        if (!level.isClientSide && plant(level, root) != null) {
            level.destroyBlock(root, !player.isCreative(), player);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!newState.is(this) && !level.isClientSide) {
            BlockPos root = root(pos, state);
            if (plant(level, root) != null) {
                level.destroyBlock(root, true);
            }
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        BlockState plant = plant(level, root(pos, state));
        if (plant != null) {
            ((GuardedPlant) plant.getBlock()).insideGuard(plant, entity);
        }
    }

    /** Creative's middle mouse button gives what its plant gives (review R18-15). */
    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        BlockPos root = root(pos, state);
        BlockState plant = plant(level, root);
        return plant == null ? ItemStack.EMPTY : plant.getBlock().getCloneItemStack(level, root, plant);
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return !walls && super.isPathfindable(state, type);
    }

    @Override
    public @Nullable PathType getBlockPathType(BlockState state, BlockGetter level, BlockPos pos, @Nullable Mob mob) {
        if (walls) {
            return PathType.BLOCKED;
        }
        BlockPos root = root(pos, state);
        BlockState plant = plant(level, root);
        return plant != null && ((GuardedPlant) plant.getBlock()).guardWall(plant, pos.getX() - root.getX(),
                pos.getY() - root.getY(), pos.getZ() - root.getZ()) ? PathType.BLOCKED : null;
    }
}

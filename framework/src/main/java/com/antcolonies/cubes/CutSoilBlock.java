package com.antcolonies.cubes;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.util.TriState;

/**
 * A block of any soil with some of its 64 cubes dug away (half-size tunnels; {@code docs/plans/half-tunnels.md}, "The cube
 * block"). Its soil and cubes are in its {@link CutSoilBlockEntity}; the block state only says which of the six sides are
 * still whole. That much must be in the state: Minecraft remembers by state alone which faces hide each other, what stops
 * light and what a torch can hang on, and works out light on a thread that cannot see block entities.
 *
 * <p>So it has two shapes. Asked for a place in the world, the real cubes. Asked without one (the answers Minecraft
 * remembers), the {@link #hull}: a layer of cubes on each whole side, always part of the real shape.
 */
public final class CutSoilBlock extends Block implements EntityBlock {
    static final BooleanProperty UP = BlockStateProperties.UP;
    /** "This side still has all its 16 cubes", by {@link Direction#get3DDataValue}. */
    private static final BooleanProperty[] WHOLE = {BlockStateProperties.DOWN, UP, BlockStateProperties.NORTH, BlockStateProperties.SOUTH,
            BlockStateProperties.WEST, BlockStateProperties.EAST};
    /** By the six bits of {@link CubeFaces#wholeSides}. */
    private static final VoxelShape[] HULLS = new VoxelShape[64];

    static {
        for (int sides = 0; sides < 64; sides++) {
            long cubes = 0;
            for (int side = 0; side < 6; side++) {
                if ((sides >> side & 1) != 0) {
                    cubes |= CubeRules.LAYER[side];
                }
            }
            HULLS[sides] = CutSoilBlockEntity.shapeOf(cubes);
        }
    }

    /** A cut block is as much as this many times quicker to break than its whole soil. */
    private static final float QUICKEST = 8.0F;
    /** A player gets the soil's own drops from a block with this many cubes left, nothing from less (a pick). */
    private static final int WORTH_KEEPING = 32;

    public CutSoilBlock(Properties properties) {
        super(properties);
        BlockState whole = stateDefinition.any();
        for (BooleanProperty side : WHOLE) {
            whole = whole.setValue(side, true);
        }
        registerDefaultState(whole);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(WHOLE);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CutSoilBlockEntity(pos, state);
    }

    /** The state of a cut block with these cubes left. */
    static BlockState stateFor(long cubes) {
        int whole = CubeFaces.wholeSides(cubes);
        BlockState state = CutSoils.BLOCK.get().defaultBlockState();
        for (int side = 0; side < WHOLE.length; side++) {
            state = state.setValue(WHOLE[side], (whole >> side & 1) != 0);
        }
        return state;
    }

    /** Whether a cut block of this state may hold these cubes: 1 to 63, and its sides told right. */
    static boolean fits(BlockState state, long cubes) {
        return !CubeMask.isEmpty(cubes) && !CubeMask.isFull(cubes) && sides(state) == CubeFaces.wholeSides(cubes);
    }

    private static int sides(BlockState state) {
        int sides = 0;
        for (int side = 0; side < WHOLE.length; side++) {
            if (state.getValue(WHOLE[side])) {
                sides |= 1 << side;
            }
        }
        return sides;
    }

    /** The soil and cubes of the cut block at {@code pos}; whole dirt when it has no data (yet). */
    public static CutSoilBlockEntity.Cut cut(BlockGetter level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof CutSoilBlockEntity entity ? entity.cut() : CutSoilBlockEntity.Cut.NONE;
    }

    private static BlockState soil(BlockGetter level, BlockPos pos) {
        return cut(level, pos).soil();
    }

    // --- its shape -------------------------------------------------------------------------------------------------------

    static VoxelShape hull(BlockState state) {
        return HULLS[sides(state)];
    }

    /** What is bumped into and aimed at: the cubes. */
    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return level.getBlockEntity(pos) instanceof CutSoilBlockEntity entity ? entity.shape() : hull(state);
    }

    @Override
    protected VoxelShape getOcclusionShape(BlockState state, BlockGetter level, BlockPos pos) {
        return hull(state);
    }

    @Override
    protected VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) {
        return hull(state);
    }

    // --- light -----------------------------------------------------------------------------------------------------------

    /** Light passes the sides that are not whole. */
    @Override
    protected boolean useShapeForLightOcclusion(BlockState state) {
        return true;
    }

    /** Daylight weakens on its way through, as every light: else it would fall at full strength through holes that do not meet. */
    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return false;
    }

    /** How much it darkens the corners beside it: the more of its sides are open, the less. */
    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 1.0F - 0.8F * Integer.bitCount(sides(state)) / WHOLE.length;
    }

    // --- animals ---------------------------------------------------------------------------------------------------------

    /** Minecraft's animals take it for a solid block: the holes are too small for them. */
    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    @Override
    public PathType getBlockPathType(BlockState state, BlockGetter level, BlockPos pos, @Nullable Mob mob) {
        return PathType.BLOCKED;
    }

    // --- its soil answers ------------------------------------------------------------------------------------------------

    @Override
    protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        CutSoilBlockEntity.Cut cut = cut(level, pos);
        return cut.soil().getDestroyProgress(player, level, pos) * Math.min(QUICKEST, (float) CubeMask.CUBES / Math.max(1, CubeMask.count(cut.cubes())));
    }

    @Override
    public boolean canHarvestBlock(BlockState state, BlockGetter level, BlockPos pos, Player player) {
        return soil(level, pos).canHarvestBlock(level, pos, player);
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof CutSoilBlockEntity entity
                && CubeMask.count(entity.cut().cubes()) >= WORTH_KEEPING ? entity.cut().soil().getDrops(params) : List.of();
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
        return soil(level, pos).getCloneItemStack(target, level, pos, player);
    }

    @Override
    public float getExplosionResistance(BlockState state, BlockGetter level, BlockPos pos, Explosion explosion) {
        return soil(level, pos).getExplosionResistance(level, pos, explosion);
    }

    @Override
    public SoundType getSoundType(BlockState state, LevelReader level, BlockPos pos, @Nullable Entity entity) {
        return soil(level, pos).getSoundType(level, pos, entity);
    }

    @Override
    public float getFriction(BlockState state, LevelReader level, BlockPos pos, @Nullable Entity entity) {
        return soil(level, pos).getFriction(level, pos, entity);
    }

    @Override
    public MapColor getMapColor(BlockState state, BlockGetter level, BlockPos pos, MapColor defaultColor) {
        return soil(level, pos).getMapColor(level, pos);
    }

    /** The rest of it taken by a player: its soil hears of it as of the last cube. */
    @Override
    public boolean onDestroyedByPlayer(BlockState state, Level level, BlockPos pos, Player player, boolean willHarvest, net.minecraft.world.level.material.FluidState fluid) {
        BlockState soil = soil(level, pos);
        boolean gone = super.onDestroyedByPlayer(state, level, pos, player, willHarvest, fluid);
        if (gone && level instanceof net.minecraft.server.level.ServerLevel server && soil.getBlock() instanceof DugAway told) {
            told.dugAway(server, pos);
        }
        return gone;
    }

    /** The dust and sound of a player breaking it: its soil's. */
    @Override
    protected void spawnDestroyParticles(Level level, Player player, BlockPos pos, BlockState state) {
        super.spawnDestroyParticles(level, player, pos, soil(level, pos));
    }

    /** What grew on the whole block stays while its top is whole; nothing on an open one. New plants: by the block's tags, as on any soil. */
    @Override
    public TriState canSustainPlant(BlockState state, BlockGetter level, BlockPos pos, Direction facing, BlockState plant) {
        if (facing != Direction.UP) {
            return TriState.DEFAULT;
        }
        return !state.getValue(UP) ? TriState.FALSE : level.getBlockState(pos.above()) == plant ? TriState.TRUE : TriState.DEFAULT;
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        CutSoils.settle(level, pos);
    }
}

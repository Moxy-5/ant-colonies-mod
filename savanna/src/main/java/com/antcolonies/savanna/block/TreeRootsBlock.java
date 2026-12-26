package com.antcolonies.savanna.block;

import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.LandReady;
import com.antcolonies.cubes.CutSoilBlock;
import com.antcolonies.savanna.SavannaSpecies;
import com.antcolonies.savanna.driver.nest.DriverHome;
import com.antcolonies.savanna.registry.RootBlocks;
import com.antcolonies.savanna.registry.TreeBlocks;
import com.mojang.serialization.MapCodec;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Thin roots of a tree hanging in a hollow that was dug in rooted soil (the user's idea, 2026-12-23). They hang from soil or
 * from the tree's wood, and go when it goes; one walks through them, and one blow takes them away. Drawn by
 * {@code client/curtain/TreeRootsRenderer}, in the shapes of the roots the driver ants' curtain holds on to.
 *
 * <p>In a driver ants' room they are the curtain's very own roots ({@link Where}), so that these are there one after the other
 * as the room is dug, long before the curtain, and nothing jumps when it comes.
 */
public class TreeRootsBlock extends BaseEntityBlock {
    public static final MapCodec<TreeRootsBlock> CODEC = simpleCodec(TreeRootsBlock::new);

    /**
     * Which roots hang here. The curtain's all come out of the roof along the room's middle, over four cells; the outer two
     * keep some soil under the roof, where no block of roots has room: their roots are drawn with their neighbour's
     * ({@code _WIDE}), once those cells are dug too.
     */
    public enum Where implements StringRepresentable {
        /** Anywhere under a tree. */
        LOOSE("loose", 0, false),
        LEFT("left", -1, false), LEFT_WIDE("left_wide", -1, true), RIGHT("right", 0, false), RIGHT_WIDE("right_wide", 0, true);

        private final String name;
        /** The cell of the room (x in the nest's own cells), and whether the outer cell's roots hang here too. */
        public final int x;
        public final boolean wide;

        Where(String name, int x, boolean wide) {
            this.name = name;
            this.x = x;
            this.wide = wide;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public static final EnumProperty<Where> WHERE = EnumProperty.create("where", Where.class);
    /** The side one looks into the room from (only in a nest). */
    public static final DirectionProperty FRONT = HorizontalDirectionalBlock.FACING;
    private static final VoxelShape SHAPE = Block.box(3, 3, 3, 13, 16, 13), IN_NEST = Block.box(4, 10, 4, 12, 16, 12);
    /** A mound with its cellar reaches this far; digging there is its insects' own affair, and leaves no roots in their rooms. */
    private static final double MOUND = 13.0, MOUND_DEEP = 24.0;

    public TreeRootsBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(WHERE, Where.LOOSE).setValue(FRONT, Direction.SOUTH));
    }

    // ---------------------------------------------------------------- how they come

    /** The rooted soil at {@code pos} was just dug away: a moment later (the game is still at work on that block) roots hang there, if there is anything to hang from. */
    public static void letDown(ServerLevel level, BlockPos pos) {
        level.getServer().tell(new TickTask(level.getServer().getTickCount() + 1, () -> hang(level, pos)));
    }

    private static void hang(ServerLevel level, BlockPos pos) {
        if (!LandReady.at(level, pos) || !level.getBlockState(pos).isAir() || !holds(level, pos.above()) || isOthers(level, pos)) {
            return;
        }
        BlockState roots = DriverHome.rootsAt(level, pos, RootBlocks.TREE_ROOTS.get().defaultBlockState());
        if (roots != null) {
            level.setBlock(pos, roots, Block.UPDATE_ALL);
            level.playSound(null, pos, SoundEvents.HANGING_ROOTS_PLACE, SoundSource.BLOCKS, 0.3F, 0.9F + 0.2F * level.random.nextFloat());
        }
    }

    /** Whether termites or Matabele ants live here: their rooms stay as they build them, whoever digs into them. */
    private static boolean isOthers(ServerLevel level, BlockPos pos) {
        for (Colony colony : ColonyManager.get(level).getColonies()) {
            BlockPos at = colony.getCenter();
            if (!colony.getSpecies().equals(SavannaSpecies.DORYLUS) && Math.abs(at.getY() - pos.getY()) < MOUND_DEEP
                    && Math.hypot(at.getX() - pos.getX(), at.getZ() - pos.getZ()) <= MOUND) {
                return true;
            }
        }
        return false;
    }

    /** Whether roots can hang from the block at {@code pos}: soil, whole or partly dug, or the tree itself. */
    public static boolean holds(BlockGetter level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.is(BlockTags.DIRT) || state.getBlock() instanceof CutSoilBlock || state.is(TreeBlocks.TREE_WOOD);
    }

    // ---------------------------------------------------------------- the block

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(WHERE, FRONT);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new TreeRootsBlockEntity(pos, state);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(WHERE) == Where.LOOSE ? SHAPE : IN_NEST;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return holds(level, pos.above());
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState beside, LevelAccessor level, BlockPos pos, BlockPos besidePos) {
        return side == Direction.UP && !holds(level, besidePos) ? Blocks.AIR.defaultBlockState() : state;
    }

    /** A few crumbs of bark where they were: a broken block's own are far too many for so thin a thing. */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moved) {
        if (!now.is(this) && level instanceof ServerLevel server) {
            server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.OAK_LOG.defaultBlockState()), pos.getX() + 0.5, pos.getY() + 0.7, pos.getZ() + 0.5, 5, 0.2, 0.2, 0.2, 0.0);
        }
        super.onRemove(state, level, pos, now, moved);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        return holds(context.getLevel(), context.getClickedPos().above()) ? defaultBlockState() : null;
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 1.0F;
    }
}

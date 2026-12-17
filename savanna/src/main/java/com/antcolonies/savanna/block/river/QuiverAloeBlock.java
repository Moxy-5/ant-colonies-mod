package com.antcolonies.savanna.block.river;

import java.util.Arrays;
import java.util.List;

import com.antcolonies.savanna.block.bush.RaisinBushBlock;
import com.antcolonies.savanna.block.plant.Blooming;
import com.antcolonies.savanna.registry.SavannaTags;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import org.jetbrains.annotations.Nullable;

/**
 * The quiver aloe (the quiver tree, <i>Aloidendron dichotomum</i>; {@code docs/plans/highland.md}, step 7): Neon's little tree with a pale
 * trunk, forked arms and teal heads, in flower once it is grown. A column of blocks, each drawing the piece of it at its height
 * ({@code tools/river_plants.js}); the trunk is solid, the arms and heads are not. It grows from young to old over about a month; take
 * any of it and it all goes.
 */
public class QuiverAloeBlock extends Block implements Blooming {
    /** How big it stands: its blocks, how much bigger than Neon's it is drawn (as in the tool), and its days till the next size (0: it grows no more). */
    public enum Size implements StringRepresentable {
        YOUNG("young", 2, 0.65, 10), GROWN("grown", 4, 1.3, 20), OLD("old", 7, 2.1, 0);

        private final String name;
        public final int blocks;
        final double big;
        final int days;

        Size(String name, int blocks, double big, int days) {
            this.name = name;
            this.blocks = blocks;
            this.big = big;
            this.days = days;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public static final int MOST = Size.OLD.blocks;
    public static final EnumProperty<Size> SIZE = EnumProperty.create("size", Size.class);
    /** Which block of it this is, from its foot. */
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, MOST - 1);
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** Neon's trunk: its foot's half width and height, then the stem's; and the middles of its two flower heads, all in blocks at Neon's size. */
    private static final double FOOT_WIDE = 0.265, FOOT_HIGH = 0.459, STEM_WIDE = 0.184, STEM_HIGH = 1.326;
    private static final Vec3[] FLOWERS = {new Vec3(0.426, 2.85, 0.537), new Vec3(-0.537, 2.67, 0.077)};
    private static final VoxelShape CROWN = Block.box(1, 0, 1, 15, 15, 15);
    private static final VoxelShape[][] TRUNK = new VoxelShape[Size.values().length][MOST];

    static {
        for (Size size : Size.values()) {
            for (int part = 0; part < MOST; part++) {
                TRUNK[size.ordinal()][part] = Shapes.or(post(FOOT_WIDE, FOOT_HIGH, size.big, part), post(STEM_WIDE, STEM_HIGH, size.big, part));
            }
        }
    }

    /** The piece of a square post so wide and high that stands in one of the blocks. */
    private static VoxelShape post(double wide, double high, double big, int part) {
        double w = Math.min(0.5, wide * big), top = Math.min(1, high * big - part);
        return top <= 0.02 ? Shapes.empty() : Shapes.box(0.5 - w, 0, 0.5 - w, 0.5 + w, top, 0.5 + w);
    }

    public QuiverAloeBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(SIZE, Size.YOUNG).setValue(PART, 0).setValue(FACING, Direction.SOUTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SIZE, PART, FACING);
    }

    // ---- standing ----

    /** Whether one of this size has room with its foot at pos: ground under it, nothing (or a smaller one of its kind) in its column. */
    public boolean fits(LevelReader level, BlockPos pos, Size size) {
        if (!level.getBlockState(pos.below()).is(SavannaTags.RIVER_PLANTS_ROOT_IN) || level.isOutsideBuildHeight(pos.above(size.blocks))) {
            return false;
        }
        for (int up = 0; up < size.blocks; up++) {
            BlockState there = level.getBlockState(pos.above(up));
            boolean own = there.is(this) && there.getValue(PART) == up;
            if (!own && !(there.canBeReplaced() && there.getFluidState().isEmpty())) {
                return false;
            }
        }
        return true;
    }

    /** Stands one of this size, its foot at pos. */
    public void stand(LevelAccessor level, BlockPos pos, Size size, Direction facing) {
        for (int up = 0; up < size.blocks; up++) {
            level.setBlock(pos.above(up), defaultBlockState().setValue(SIZE, size).setValue(PART, up).setValue(FACING, facing), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        return fits(context.getLevel(), context.getClickedPos(), Size.YOUNG) ? defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite()) : null;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        stand(level, pos, state.getValue(SIZE), state.getValue(FACING));
    }

    private boolean goesOn(BlockState other, BlockState state, int part) {
        return other.is(this) && other.getValue(PART) == part && other.getValue(SIZE) == state.getValue(SIZE);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockState under = level.getBlockState(pos.below());
        return state.getValue(PART) == 0 ? under.is(SavannaTags.RIVER_PLANTS_ROOT_IN) : goesOn(under, state, state.getValue(PART) - 1);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState other, LevelAccessor level, BlockPos pos, BlockPos otherPos) {
        int part = state.getValue(PART);
        boolean whole = switch (side) {
            case DOWN -> state.canSurvive(level, pos);
            case UP -> part == state.getValue(SIZE).blocks - 1 || goesOn(other, state, part + 1);
            default -> true;
        };
        return whole ? state : Blocks.AIR.defaultBlockState();
    }

    /** Broken by a creative player it drops nothing: its foot, which holds the drop, goes first. */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        BlockPos foot = pos.below(state.getValue(PART));
        if (!level.isClientSide && player.isCreative() && !foot.equals(pos) && level.getBlockState(foot).is(this)) {
            level.setBlock(foot, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    // ---- growing and flowering ----

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return state.getValue(PART) == 0 && state.getValue(SIZE) != Size.OLD;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        Size size = state.getValue(SIZE);
        if (random.nextFloat() * size.days * RaisinBushBlock.TICKS_A_DAY < 1F) {
            grow(level, pos);
        }
    }

    /** The one whose foot is at pos a size bigger, if there is room. */
    public boolean grow(LevelAccessor level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!isRandomlyTicking(state)) {
            return false;
        }
        Size next = Size.values()[state.getValue(SIZE).ordinal() + 1];
        if (!fits(level, pos, next)) {
            return false;
        }
        stand(level, pos, next, state.getValue(FACING));
        return true;
    }

    @Override
    public int blooms(BlockState state) {
        return state.getValue(PART) == 0 && state.getValue(SIZE) != Size.YOUNG ? FLOWER : 0;
    }

    @Override
    public List<Vec3> flowers(BlockState state) {
        if (blooms(state) == 0) {
            return List.of();
        }
        double big = state.getValue(SIZE).big;
        float turn = -state.getValue(FACING).get2DDataValue() * (float) Math.PI / 2; // (a quarter clockwise from above each, from the south)
        return Arrays.stream(FLOWERS).map(f -> f.scale(big).yRot(turn).add(0.5, 0, 0.5)).toList();
    }

    // ---- its shape ----

    private static VoxelShape trunk(BlockState state) {
        return TRUNK[state.getValue(SIZE).ordinal()][state.getValue(PART)];
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        VoxelShape trunk = trunk(state);
        return trunk.isEmpty() ? CROWN : trunk;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return trunk(state);
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return trunk(state).isEmpty();
    }

    @Override
    public @Nullable PathType getBlockPathType(BlockState state, BlockGetter level, BlockPos pos, @Nullable Mob mob) {
        return trunk(state).isEmpty() ? null : PathType.BLOCKED;
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }
}

package com.antcolonies.savanna.block.bush;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.season.Seasons;
import com.antcolonies.savanna.registry.RaisinBushBlocks;
import com.antcolonies.savanna.registry.SavannaItems;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A grown raisin bush (velvet raisin, Grewia flava; the plan's step 2, {@code docs/plans/raisin-bush.md}): one block, its
 * root block, draws the whole bush (about 3 blocks across and 1.6 tall, the model reaching a block past its own), and
 * the 17 blocks round and over it hold its guards ({@link RaisinBushGuardBlock}) so routes go round it, nothing is put
 * into it, and clicking any of it is clicking the bush. Its block state says which of the three shapes it is and its
 * turn (both chosen when it is put down, so the server knows where its perches are), its stage and its fruit left.
 * <ul>
 * <li><b>Its round:</b> Minecraft's random ticks move it on ({@link RaisinStage}, about 10 days a round); in the dry
 * season (the shared {@link Seasons}, today always the rains) a leafy bush does not flower.</li>
 * <li><b>Picking:</b> using a bush with fruit gives its berries or raisins (an item for every 3 bites left, 4 from a full
 * bush) and leaves it leafy; breaking it gives the same and a stick or two.</li>
 * <li><b>Walking in:</b> nothing to bump into; anything living over half a block wide is slowed as in a sweet berry bush
 * (no harm); insects and the hare pass under it.</li>
 * </ul>
 */
public class RaisinBushBlock extends Block implements com.antcolonies.block.EatenInStages, GuardedPlant, com.antcolonies.savanna.block.plant.Blooming {
    public static final IntegerProperty SHAPE = IntegerProperty.create("shape", 0, RaisinBushShape.SHAPES - 1);
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<RaisinStage> STAGE = EnumProperty.create("stage", RaisinStage.class);
    public static final IntegerProperty BITES = IntegerProperty.create("bites", 0, RaisinStage.FULL);

    /** Random ticks a block gets in a game day at Minecraft's default speed (3 of each 4096 blocks a tick): about 17.6. */
    public static final float TICKS_A_DAY = 24000F * 3F / 4096F;
    /** The bites one picked item is worth (my pick): a full bush gives 4 berries (8 food) or 4 raisins (12). */
    static final int BITES_AN_ITEM = 3;
    /** How walking in it slows: as a sweet berry bush, without the thorns. */
    private static final Vec3 SLOW = new Vec3(0.8, 0.75, 0.8);

    /** The 17 guards' places round and over the root block: the 8 round it and the 9 over those and it. */
    public static final List<Vec3i> AROUND;
    static {
        List<Vec3i> around = new ArrayList<>();
        for (int y = 0; y <= 1; y++) {
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    if (x != 0 || y != 0 || z != 0) {
                        around.add(new Vec3i(x, y, z));
                    }
                }
            }
        }
        AROUND = List.copyOf(around);
    }

    public RaisinBushBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(SHAPE, 0).setValue(FACING, Direction.NORTH)
                .setValue(STAGE, RaisinStage.LEAFY).setValue(BITES, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SHAPE, FACING, STAGE, BITES);
    }

    /** The bush's shape data (its outline, perches and climbing lines) for its block state. */
    public static RaisinBushShape shapeOf(BlockState state) {
        return RaisinBushShape.of(RaisinBushShape.Kind.GROWN, state.getValue(SHAPE));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return outlineFrom(state, 0, 0, 0);
    }

    @Override
    public VoxelShape outlineFrom(BlockState root, int ox, int oy, int oz) {
        return shapeOf(root).outline(RaisinBushShape.quarters(root.getValue(FACING)), ox, oy, oz);
    }

    @Override
    public boolean guardWall(BlockState root, int ox, int oy, int oz) {
        return true;
    }

    @Override
    public void insideGuard(BlockState root, Entity entity) {
        slow(root, entity);
    }

    // ---- standing ----

    /**
     * Whether the ground under pos holds a bush, this one or a woodland one (any soil: grass, dirt, coarse dirt and the rest
     * of the tag; and hoed soil, as Minecraft's bushes). New land asks for plain soil itself, so it lays none on a village's fields.
     */
    public static boolean soilUnder(LevelReader level, BlockPos pos) {
        BlockState under = level.getBlockState(pos.below());
        return under.is(BlockTags.DIRT) || under.getBlock() instanceof FarmBlock;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return soilUnder(level, pos);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbour, LevelAccessor level,
            BlockPos pos, BlockPos neighbourPos) {
        return direction == Direction.DOWN && !state.canSurvive(level, pos) ? Blocks.AIR.defaultBlockState()
                : super.updateShape(state, direction, neighbour, level, pos, neighbourPos);
    }

    /** Whether a guard can go into a block: air, or a plant or anything else that gives way (no water). */
    public static boolean free(BlockState state) {
        return state.isAir() || state.canBeReplaced() && state.getFluidState().isEmpty();
    }

    /**
     * Why a grown bush cannot stand with its root block at pos (null when it can): no soil under it, or something in one
     * of its 18 blocks that does not give way (another bush's guards never do). The root block may hold a young bush.
     */
    public static @Nullable String unfit(LevelReader level, BlockPos pos) {
        if (!soilUnder(level, pos)) {
            return "no soil under it at " + pos.below().toShortString();
        }
        BlockState here = level.getBlockState(pos);
        if (!free(here) && !here.is(RaisinBushBlocks.RAISIN_BUSH_YOUNG.get())) {
            return "something in the way at " + pos.toShortString();
        }
        for (Vec3i o : AROUND) {
            BlockPos p = pos.offset(o);
            if (!free(level.getBlockState(p))) {
                return "something in the way at " + p.toShortString();
            }
        }
        return null;
    }

    /** Puts a grown bush with its root block at pos and its 17 guards round and over it (plants there cleared). */
    public static void plant(Level level, BlockPos pos, BlockState bush) {
        plant(level, pos, bush, Block.UPDATE_ALL);
    }

    /** {@link #plant(Level, BlockPos, BlockState)} with these update flags (new land: {@link Block#UPDATE_CLIENTS}). */
    public static void plant(LevelAccessor level, BlockPos pos, BlockState bush, int flags) {
        level.setBlock(pos, bush, flags);
        RaisinBushGuardBlock guard = RaisinBushBlocks.RAISIN_BUSH_GUARD.get();
        for (Vec3i o : AROUND) {
            level.setBlock(pos.offset(o), guard.around(o), flags);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!newState.is(this)) {
            for (Vec3i o : AROUND) {
                BlockPos p = pos.offset(o);
                BlockState g = level.getBlockState(p);
                if (g.getBlock() instanceof RaisinBushGuardBlock && RaisinBushGuardBlock.root(p, g).equals(pos)) {
                    level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                }
            }
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    // ---- its round ----

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        RaisinStage stage = state.getValue(STAGE);
        if ((stage == RaisinStage.LEAFY || stage == RaisinStage.BURNED) && Seasons.now(level, pos) == Seasons.Season.DRY) {
            return;                                     // no flowers in the dry season, nor new shoots
        }
        if (random.nextFloat() * stage.days * TICKS_A_DAY < 1F) {
            if (stage == RaisinStage.BURNED) {
                resprout(level, pos, state);
            } else {
                level.setBlock(pos, moveOn(state), Block.UPDATE_CLIENTS);
            }
        }
    }

    // ---- fire (the plan's step 3) ----

    /** Whether a bush is still alive above ground (not burned). */
    public static boolean living(BlockState bush) {
        return bush.getValue(STAGE) != RaisinStage.BURNED;
    }

    /**
     * A block just changed at pos ({@code SavannaEvents}' neighbour notice): if it is a fire, every bush it touches is
     * top-killed at once, as the giant trees char the moment a fire appears beside them ({@code tree/TreeFire}). The
     * bush never burns away nor passes the fire on (its blocks do not burn; my pick, one rule).
     */
    public static void fireBeside(Level level, BlockPos pos, BlockState state) {
        if (!(state.getBlock() instanceof BaseFireBlock)) {
            return;
        }
        for (Direction d : Direction.values()) {
            BlockPos p = pos.relative(d);
            BlockState there = level.getBlockState(p);
            if (there.getBlock() instanceof RaisinBushGuardBlock) {
                burn(level, RaisinBushGuardBlock.root(p, there));
            } else if (there.getBlock() instanceof RaisinBushBlock) {
                burn(level, p);
            }
        }
    }

    /** The bush whose root block is at pos top-killed by a fire: burned, its fruit gone, its root crown alive. */
    public static void burn(LevelAccessor level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof RaisinBushBlock && living(state)) {
            level.setBlock(pos, state.setValue(STAGE, RaisinStage.BURNED).setValue(BITES, 0), Block.UPDATE_CLIENTS);
        }
    }

    /** A burned bush sprouting again from its root crown: a young bush of its shape and turn (its guards go). */
    public static void resprout(Level level, BlockPos pos, BlockState state) {
        level.setBlock(pos, young(state), Block.UPDATE_ALL);
    }

    /** The young bush a burned one sprouts again as. */
    static BlockState young(BlockState state) {
        return RaisinBushBlocks.RAISIN_BUSH_YOUNG.get().defaultBlockState()
                .setValue(RaisinBushYoungBlock.SHAPE, state.getValue(SHAPE)).setValue(RaisinBushYoungBlock.FACING, state.getValue(FACING));
    }

    // ---- termites eat a burned bush (its dead wood; macrotermes.json's food) ----

    @Override
    public BlockState eatenTo(BlockState state, int cut, int pieces) {
        return state;                                   // it looks the same till the last piece
    }

    @Override
    public int eatenAlready(BlockState state, int pieces) {
        return 0;
    }

    /** Its dead wood eaten, its root crown sprouts at once. */
    @Override
    public BlockState afterLastPiece(BlockState state) {
        return state.getValue(STAGE) == RaisinStage.BURNED ? young(state) : null;
    }

    /**
     * The bush's next stage: ripe with its full fruit, raisins with the berries left on it, leafy again after (and leafy
     * at once when nothing is left to dry).
     */
    public static BlockState moveOn(BlockState state) {
        RaisinStage next = state.getValue(STAGE).next();
        int bites = next == RaisinStage.RIPE ? RaisinStage.FULL : next == RaisinStage.RAISINS ? state.getValue(BITES) : 0;
        if (next.fruiting() && bites == 0) {
            next = RaisinStage.LEAFY;
        }
        return state.setValue(STAGE, next).setValue(BITES, bites);
    }

    // ---- its fruit ----

    /**
     * Takes up to bites of the fruit of the bush whose root block is at pos (a player picks them all); returns the bites
     * taken. With none left it is leafy again till its next flowers.
     */
    public static int eat(Level level, BlockPos pos, int bites) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof RaisinBushBlock) || !state.getValue(STAGE).fruiting()) {
            return 0;
        }
        int left = state.getValue(BITES), took = Math.min(left, bites);
        if (took <= 0) {
            return 0;
        }
        level.setBlock(pos, left > took ? state.setValue(BITES, left - took)
                : state.setValue(STAGE, RaisinStage.LEAFY).setValue(BITES, 0), Block.UPDATE_CLIENTS);
        return took;
    }

    /** The items so many bites of a stage's fruit make (one for every 3 bites, rounded up). */
    public static ItemStack fruit(RaisinStage stage, int bites) {
        int n = (bites + BITES_AN_ITEM - 1) / BITES_AN_ITEM;
        if (n <= 0 || !stage.fruiting()) {
            return ItemStack.EMPTY;
        }
        return new ItemStack(stage == RaisinStage.RIPE ? SavannaItems.RAISIN_BERRIES.get() : SavannaItems.RAISINS.get(), n);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        RaisinStage stage = state.getValue(STAGE);
        if (!stage.fruiting() || state.getValue(BITES) == 0) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            ItemStack picked = fruit(stage, eat(level, pos, RaisinStage.FULL));
            // the fruit comes off where the bush was clicked, a little toward the picker
            Vec3 at = hit.getLocation();
            Vec3 toward = player.getEyePosition().subtract(at);
            if (toward.lengthSqr() > 1.0E-4) {
                at = at.add(toward.normalize().scale(0.3));
            }
            ItemEntity item = new ItemEntity(level, at.x, at.y, at.z, picked);
            item.setDefaultPickUpDelay();
            level.addFreshEntity(item);
            level.playSound(null, pos, SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES, SoundSource.BLOCKS, 1.0F,
                    0.8F + level.random.nextFloat() * 0.4F);
            level.gameEvent(GameEvent.BLOCK_CHANGE, pos, GameEvent.Context.of(player, level.getBlockState(pos)));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return new ItemStack(SavannaItems.RAISIN_BERRIES.get());
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        List<ItemStack> drops = new ArrayList<>(super.getDrops(state, params));
        ItemStack fruit = fruit(state.getValue(STAGE), state.getValue(BITES));
        if (!fruit.isEmpty()) {
            drops.add(fruit);
        }
        return drops;
    }

    // ---- walking in it ----

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        slow(state, entity);
    }

    /** Slows anything living over half a block wide that walks into a bush (insects and the hare pass under it). */
    public static void slow(BlockState state, Entity entity) {
        slow(state, entity, SLOW.x);
    }

    /** The same, walking on at {@code drag} of its speed. */
    public static void slow(BlockState state, Entity entity, double drag) {
        if (entity instanceof LivingEntity && entity.getBbWidth() > 0.45F) {
            entity.makeStuckInBlock(state, new Vec3(drag, SLOW.y, drag));
        }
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

    /** Its flower points for the honey bees' food (the bees' plan, stage 2). */
    @Override
    public int blooms(BlockState state) {
        return state.getValue(STAGE) == RaisinStage.FLOWERS ? BUSH : 0;
    }

    /** A bee lands at its sprays' fruit places (the flowers open where the berries come). */
    @Override
    public java.util.List<net.minecraft.world.phys.Vec3> flowers(BlockState state) {
        if (blooms(state) <= 0) {
            return java.util.List.of();
        }
        return shapeOf(state).perches(RaisinBushShape.quarters(state.getValue(FACING))).stream().map(RaisinBushShape.Perch::berry).toList();
    }
}

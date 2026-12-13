package com.antcolonies.savanna.block.lily;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.savanna.block.SwayingPlant;
import com.antcolonies.savanna.block.bush.GuardedPlant;
import com.antcolonies.savanna.block.bush.PlantGuardBlock;
import com.antcolonies.savanna.block.bush.RaisinBushBlock;
import com.antcolonies.savanna.block.bush.RaisinBushShape;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A grown savanna lily ({@code docs/plans/lilies-and-moth.md}, step 2): one block, its root block, draws the whole plant
 * (the model reaching up to a block past its own), and the blocks round and over it that its model reaches into hold its
 * guards ({@link PlantGuardBlock}, the shape's own list, {@link LilyShape#guards}), so nothing is put into it and clicking
 * any of it is clicking the plant. Its block state says which of the five forms it is and its turn (both chosen when it
 * is put down, so the server knows where its perches are) and its stage ({@link RiverLilyBlock}, {@link ImpalaLilyBlock}).
 * The woodland plants are built on it too ({@code docs/plans/woodland-color.md}: the flowers with five forms, the bushes
 * with three, {@link #shapeProperty}); what a young one asks its grown one (how fast it grows, its looks, its seed) is
 * here, so one young block serves them all ({@link LilyYoungBlock}).
 */
public abstract class GrownLilyBlock extends Block implements GuardedPlant, SwayingPlant {
    public static final IntegerProperty SHAPE = IntegerProperty.create("shape", 0, LilyShape.FORMS - 1);
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** Random ticks a block gets in a game day at Minecraft's default speed (as the raisin bush's). */
    public static final float TICKS_A_DAY = RaisinBushBlock.TICKS_A_DAY;

    protected GrownLilyBlock(Properties properties) {
        super(properties);
    }

    /** Its species' name (river_lily or impala_lily): its data folder. */
    public abstract String species();

    /** Its stage's name (the tool's stage). */
    public abstract String stageName(BlockState state);

    /** Whether the ground under pos holds it. */
    public abstract boolean soilUnder(LevelReader level, BlockPos pos);

    /** Its guard block. */
    protected abstract PlantGuardBlock guardBlock();

    /** The young look it grows from (a grown one may take that one's place). */
    public abstract Block youngBlock();

    /** Its form's property: the lilies' and flowers' five forms ({@link #SHAPE}); a woodland bush has three. */
    public IntegerProperty shapeProperty() {
        return SHAPE;
    }

    /** How many forms it has. */
    public int forms() {
        return shapeProperty().getPossibleValues().size();
    }

    /** Its shape data for its block state. */
    public LilyShape shapeOf(BlockState state) {
        return LilyShape.of(species(), "grown", state.getValue(shapeProperty()));
    }

    /** Its smallest look (a sprout or seedling), planted from its seed. */
    public abstract Block smallBlock();

    /** How long its smallest look grows before it is young, on average in game days. */
    public abstract float smallDays();

    /** How long its young look grows before it is grown (when its guards' blocks give way). */
    public abstract float youngDays();

    /** The item that plants it (its seed, corm or rhizome). */
    public abstract Item seedItem();

    /** Whether its young rest in the dry season (the shared {@code Seasons}, today always the rains). */
    public boolean youngRestWhenDry() {
        return true;
    }

    /** Whether it takes its one-sided form leaning away from a wall it grows by ({@link LilyRoom}). */
    public boolean leansFromWalls() {
        return true;
    }

    /** Whether it sways when a body pushes through it or a dust devil passes ({@code client/LilySway}). */
    @Override
    public boolean sways() {
        return true;
    }

    /** Whether its sway is the river lily's soft, whippy one (else the impala lily's stiff shudder). */
    public boolean softSway() {
        return false;
    }

    @Override
    public Feel feel() {
        return softSway() ? Feel.SOFT : Feel.STIFF;
    }

    @Override
    public double swayTop(BlockState state) {
        return shapeOf(state).top(stageName(state));
    }

    /** Its stage's outline ({@link LilyShape#reach}). */
    @Override
    public double swaySpread(BlockState state) {
        return Math.max(0.25, shapeOf(state).reach(stageName(state)));
    }

    /** The i-th mote a brush shakes from one of its open flowers ({@code client/LilySway}; the impala lily's petals). */
    public ParticleOptions puff(int i) {
        return ParticleTypes.CHERRY_LEAVES;
    }

    /**
     * Its open flowers' middles (its perches' flowers), in blocks from its root block's lowest corner: where a honey bee
     * lands to sip (the bees' plan, stage 3; the {@code Blooming} plants built on this answer with it).
     */
    public java.util.List<net.minecraft.world.phys.Vec3> flowers(BlockState state) {
        return shapeOf(state).perches(stageName(state), quarters(state)).stream().map(LilyShape.Perch::flower).toList();
    }

    /**
     * Its floating pads' tops, in blocks from its root block's lowest corner: where a dragonfly perches (the lotus's; none
     * for a plant with no pads; the prey batch 2 plan, step 3).
     */
    public java.util.List<net.minecraft.world.phys.Vec3> pads(BlockState state) {
        return shapeOf(state).pads(stageName(state), quarters(state));
    }

    /** Its quarter turns (clockwise from above) from its facing. */
    public static int quarters(BlockState state) {
        return RaisinBushShape.quarters(state.getValue(FACING));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return outlineFrom(state, 0, 0, 0);
    }

    @Override
    public VoxelShape outlineFrom(BlockState root, int ox, int oy, int oz) {
        return shapeOf(root).outline(stageName(root), quarters(root), ox, oy, oz);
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

    /**
     * Why a grown one (this state) cannot stand with its root block at pos (null when it can): no soil under it, or
     * something in its root block or one of its guards' blocks that does not give way (another plant's guards never do).
     * The root block may hold a young or small one of its species.
     */
    public @Nullable String unfit(LevelReader level, BlockPos pos, BlockState grown) {
        if (!soilUnder(level, pos)) {
            return "no ground for it under " + pos.toShortString();
        }
        BlockState here = level.getBlockState(pos);
        boolean ownYoung = here.getBlock() instanceof LilyYoungBlock young && young.grown() == this;
        if (!RaisinBushBlock.free(here) && !ownYoung && !here.is(this)) {
            return "something in the way at " + pos.toShortString();
        }
        for (Vec3i o : shapeOf(grown).guards(quarters(grown))) {
            BlockPos p = pos.offset(o);
            BlockState there = level.getBlockState(p);
            boolean ours = there.getBlock() instanceof PlantGuardBlock && PlantGuardBlock.root(p, there).equals(pos);
            if (!ours && !RaisinBushBlock.free(there)) {
                return "something in the way at " + p.toShortString();
            }
        }
        return null;
    }

    /** Puts a grown one (this state) with its root block at pos and its guards (plants there cleared). */
    public void plant(LevelAccessor level, BlockPos pos, BlockState grown, int flags) {
        level.setBlock(pos, grown, flags);
        guardBlock().guard(level, pos, shapeOf(grown).guards(quarters(grown)), flags);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!newState.is(this) && !level.isClientSide) {
            PlantGuardBlock.unguard(level, pos);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }
}

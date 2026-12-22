package com.antcolonies.savanna.block.lily;

import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import com.antcolonies.season.Seasons;
import com.antcolonies.savanna.block.bush.PlantGuardBlock;
import com.antcolonies.savanna.registry.LilyBlocks;
import com.antcolonies.savanna.registry.SavannaItems;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/**
 * A grown river lily (the crimson flag, Hesperantha coccinea; {@code docs/plans/lilies-and-moth.md}, step 2): a clump of
 * iris fans in one of five forms ({@link LilyShape}), walked through like a flower, its guards holding the blocks its
 * spikes and leaves reach into (Neon's V2.2 models since 2026-12-07: every form one over it). Poisonous: nothing grazes it.
 * <ul>
 * <li><b>Its round:</b> Minecraft's random ticks move it on ({@link RiverLilyStage}, about 12 days a round); in the dry
 * season (the shared {@link Seasons}, today always the rains) a leafy one does not flower.</li>
 * <li><b>Nectar:</b> open flowers hold {@link #FULL} sips (filled when they open and again each morning), kept in the
 * plant so the moth and later the bees read the same nectar ({@link #sip}).</li>
 * <li><b>Leaning to the water:</b> a one-sided one put down by water is turned to lean over it ({@link #facingToward});
 * by a wall it takes the one-sided form leaning away from the wall ({@link LilyRoom}).</li>
 * <li><b>Fire</b> burns its leaves to a stub: it is a sprout again, growing back ({@link #fireBeside}).</li>
 * <li>Broken, a grown one gives its corm ({@link SavannaItems#RIVER_LILY_CORM}), which plants a young one by water.</li>
 * </ul>
 */
public class RiverLilyBlock extends GrownLilyBlock implements com.antcolonies.savanna.block.plant.Blooming {
    public static final EnumProperty<RiverLilyStage> STAGE = EnumProperty.create("stage", RiverLilyStage.class);
    /** The sips of nectar a plant in flower holds (the plan's 3). */
    public static final int FULL = 3;
    public static final IntegerProperty NECTAR = IntegerProperty.create("nectar", 0, FULL);
    /** How far from water a corm takes and a one-sided plant looks for the water to lean over (the plan's 4 blocks). */
    public static final int WATER_REACH = 4;

    public RiverLilyBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(SHAPE, 0).setValue(FACING, Direction.NORTH)
                .setValue(STAGE, RiverLilyStage.LEAFY).setValue(NECTAR, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SHAPE, FACING, STAGE, NECTAR);
    }

    @Override
    public String species() {
        return "river_lily";
    }

    @Override
    public String stageName(BlockState state) {
        return state.getValue(STAGE).getSerializedName();
    }

    /** Whether the ground under pos holds a river lily: grass, dirt, mud and the rest of the dirt tag. */
    public static boolean soil(LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.below()).is(BlockTags.DIRT);
    }

    @Override
    public boolean soilUnder(LevelReader level, BlockPos pos) {
        return soil(level, pos);
    }

    @Override
    protected PlantGuardBlock guardBlock() {
        return LilyBlocks.RIVER_LILY_GUARD.get();
    }

    @Override
    public Block youngBlock() {
        return LilyBlocks.RIVER_LILY_YOUNG.get();
    }

    @Override
    public Block smallBlock() {
        return LilyBlocks.RIVER_LILY_SPROUT.get();
    }

    /** Fast (my picks): a sprout young in about 2 days, grown in about 3 more. */
    @Override
    public float smallDays() {
        return 2F;
    }

    @Override
    public float youngDays() {
        return 3F;
    }

    @Override
    public Item seedItem() {
        return SavannaItems.RIVER_LILY_CORM.get();
    }

    @Override
    public boolean softSway() {
        return true;
    }

    private static final DustParticleOptions POLLEN = new DustParticleOptions(
            new Vector3f(0.95F, 0.78F, 0.25F), 0.55F);
    private static final DustParticleOptions SCARLET = new DustParticleOptions(
            new Vector3f(0.86F, 0.12F, 0.08F), 0.5F);

    /** A mote of pollen first, then scarlet petal dust. */
    @Override
    public ParticleOptions puff(int i) {
        return i == 0 ? POLLEN : SCARLET;
    }

    // ---- its round ----

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        RiverLilyStage stage = state.getValue(STAGE);
        if (stage.open() && state.getValue(NECTAR) < FULL && morning(level, pos)) {
            state = state.setValue(NECTAR, FULL);
            level.setBlock(pos, state, Block.UPDATE_CLIENTS);
        }
        if (stage == RiverLilyStage.LEAFY && Seasons.now(level, pos) == Seasons.Season.DRY) {
            return;                                     // no flowers in the dry season
        }
        if (random.nextFloat() * stage.days * TICKS_A_DAY < 1F) {
            level.setBlock(pos, moveOn(state), Block.UPDATE_CLIENTS);
        }
    }

    /** Whether it is morning (6:00 to 12:00) at pos by the one shared day clock, when open flowers fill with nectar again. */
    public static boolean morning(Level level, BlockPos pos) {
        return Math.floorMod(com.antcolonies.colony.Colony.dayTimeAt(level, pos), 24000L) < 6000L;
    }

    /** Its next stage: full of nectar as its first flowers open, none once the last have faded. */
    public static BlockState moveOn(BlockState state) {
        RiverLilyStage next = state.getValue(STAGE).next();
        int nectar = next == RiverLilyStage.EARLY ? FULL : next.open() ? state.getValue(NECTAR) : 0;
        return state.setValue(STAGE, next).setValue(NECTAR, nectar);
    }

    /** A sip of nectar taken from the plant whose root block is at pos (a moth at one of its flowers): whether there was one. */
    public static boolean sip(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof RiverLilyBlock) || !state.getValue(STAGE).open() || state.getValue(NECTAR) == 0) {
            return false;
        }
        level.setBlock(pos, state.setValue(NECTAR, state.getValue(NECTAR) - 1), Block.UPDATE_CLIENTS);
        return true;
    }

    // ---- leaning over the water ----

    /** The nearest water within {@link #WATER_REACH} blocks of pos (at its level or a block down), or null. */
    public static @Nullable BlockPos waterNear(LevelReader level, BlockPos pos) {
        BlockPos best = null;
        double bestD = Double.MAX_VALUE;
        for (int dy = -1; dy <= 0; dy++) {
            for (int dx = -WATER_REACH; dx <= WATER_REACH; dx++) {
                for (int dz = -WATER_REACH; dz <= WATER_REACH; dz++) {
                    BlockPos p = pos.offset(dx, dy, dz);
                    double d = dx * dx + dz * dz;
                    if (d < bestD && d <= WATER_REACH * WATER_REACH && level.getFluidState(p).is(FluidTags.WATER)) {
                        best = p;
                        bestD = d;
                    }
                }
            }
        }
        return best;
    }

    /**
     * The way a river lily of this form put down at pos is turned: a one-sided one leaning over the nearest water (the
     * quarter turn that brings its lean nearest the water's way), any other (or one with no water near) at random.
     */
    public static Direction facingToward(LevelReader level, BlockPos pos, int shape, RandomSource random) {
        LilyShape s = LilyShape.of("river_lily", "grown", shape);
        BlockPos water = s.oneSided() ? waterNear(level, pos) : null;
        if (water == null) {
            return Direction.from2DDataValue(random.nextInt(4));
        }
        return LilyRoom.facingFor(s.leaning(), Math.toDegrees(Math.atan2(water.getZ() - pos.getZ(), water.getX() - pos.getX())));
    }

    // ---- fire ----

    /**
     * A block just changed at pos ({@code SavannaEvents}' neighbour notice): if it is a fire, every river lily it touches
     * (grown or young) is burned to a stub, a sprout of its form again; its blocks never burn nor pass the fire on (my
     * pick, as the raisin bush).
     */
    public static void fireBeside(Level level, BlockPos pos, BlockState state) {
        if (!(state.getBlock() instanceof BaseFireBlock)) {
            return;
        }
        for (Direction d : Direction.values()) {
            BlockPos p = pos.relative(d);
            BlockState there = level.getBlockState(p);
            if (there.getBlock() instanceof PlantGuardBlock) {
                BlockPos root = PlantGuardBlock.root(p, there);
                if (level.getBlockState(root).getBlock() instanceof RiverLilyBlock) {
                    burn(level, root);
                }
            } else {
                burn(level, p);
            }
        }
    }

    /** The river lily at pos (grown or young) burned to a stub: a sprout of its form and turn. */
    public static void burn(LevelAccessor level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof RiverLilyBlock || state.is(LilyBlocks.RIVER_LILY_YOUNG.get())) {
            level.setBlock(pos, LilyBlocks.RIVER_LILY_SPROUT.get().defaultBlockState().setValue(SHAPE, state.getValue(SHAPE))
                    .setValue(FACING, state.getValue(FACING)), Block.UPDATE_ALL);
        }
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return new ItemStack(SavannaItems.RIVER_LILY_CORM.get());
    }

    /** Its flower points for the honey bees' food (the bees' plan, stage 2). */
    @Override
    public int blooms(BlockState state) {
        return state.getValue(STAGE).open() ? FLOWER : 0;
    }
}

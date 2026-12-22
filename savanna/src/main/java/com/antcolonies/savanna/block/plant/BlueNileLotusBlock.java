package com.antcolonies.savanna.block.plant;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import com.antcolonies.colony.Colony;
import com.antcolonies.season.Seasons;
import com.antcolonies.savanna.block.bush.PlantGuardBlock;
import com.antcolonies.savanna.block.lily.GrownLilyBlock;
import com.antcolonies.savanna.registry.SavannaItems;
import com.antcolonies.savanna.registry.WoodlandPlantBlocks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.loot.LootParams;

/**
 * The blue Nile lotus ({@code docs/plans/woodland-color.md}, step 4; Neon's {@code docs/handoff/woodland_plants.md}): a
 * water lily of the savanna's pans, its notched pads floating on still water and a sky-blue star of a flower held up over
 * them. Like a lily pad its root block is the air on the water, and its guards (the blocks round it its pads reach into)
 * lie on the water too. Three forms, any turn; walked and swum through; its flower nods when something wades through it
 * ({@code client/LilySway}, the soft feel).
 * <ul>
 * <li><b>Its stages:</b> {@code pad} (leaves only), {@code bud} (a flower shut) and {@code open}. A flower comes up as a
 * bud at night, opens at sunrise and shuts at dusk by the shared day clock ({@link Colony#dayTimeAt}), for about
 * {@link #FLOWER_DAYS} days, then sinks at night and it is pads again for about {@link #PAD_DAYS}; no new flowers in the
 * dry season (the shared {@link Seasons}). Each lotus opens and shuts up to {@link #RIPPLE} ticks after the clock's
 * turn, its own fixed delay, so a pan's flowers open one by one (my pick).</li>
 * <li><b>Planted</b> from its rhizome on still water (a water source, as a lily pad), every guard over a water source
 * too; it goes when the water under it does.</li>
 * <li><b>Broken,</b> its rhizome.</li>
 * </ul>
 * The real flower (Nymphaea caerulea) opens mid-morning and shuts in the afternoon, each flower for about three days; the
 * user's plan has it open sunrise to dusk (fun first: open while the player is about).
 */
public class BlueNileLotusBlock extends GrownLilyBlock implements Blooming {
    public static final String ID = "blue_nile_lotus";
    public static final StageProperty STAGE = new StageProperty(List.of("pad", "bud", "open"));
    /** Its three forms. */
    public static final net.minecraft.world.level.block.state.properties.IntegerProperty SHAPE3 = WoodlandBushBlock.SHAPE3;
    /** How long it stays pads before a flower comes up, and how long a flower lasts, on average in game days (my picks). */
    public static final float PAD_DAYS = 4F, FLOWER_DAYS = 3F;
    /** The most a lotus opens or shuts after the clock's sunrise or dusk, in ticks (30 s). */
    public static final int RIPPLE = 600;
    /** The longest a flower waits between two looks at the clock (a minute; a clock set by a command is caught up then). */
    static final int LOOK_AGAIN = 1200;
    /** A flower just put down or just come up looks at the clock this soon (ticks). */
    static final int FIRST_LOOK = 20;

    private static final DustParticleOptions POLLEN = new DustParticleOptions(new Vector3f(0.98F, 0.82F, 0.2F), 0.55F);
    private static final DustParticleOptions PETAL = new DustParticleOptions(new Vector3f(0.45F, 0.65F, 0.98F), 0.5F);

    public BlueNileLotusBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(SHAPE3, 0).setValue(FACING, Direction.NORTH).setValue(STAGE, "pad"));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SHAPE3, FACING, STAGE);
    }

    @Override
    public net.minecraft.world.level.block.state.properties.IntegerProperty shapeProperty() {
        return SHAPE3;
    }

    @Override
    public String species() {
        return ID;
    }

    @Override
    public String stageName(BlockState state) {
        return state.getValue(STAGE);
    }

    /** This lotus at a stage. */
    public BlockState at(BlockState state, String stage) {
        return state.setValue(STAGE, stage);
    }

    /** Whether it is in flower (a bud or open). */
    public static boolean flowering(BlockState state) {
        return !state.getValue(STAGE).equals("pad");
    }

    // ---- on still water ----

    /** Still water under pos (a water source, as a lily pad). */
    public static boolean stillWaterUnder(LevelReader level, BlockPos pos) {
        return level.getFluidState(pos.below()).getType() == Fluids.WATER
                && level.getFluidState(pos).isEmpty();
    }

    @Override
    public boolean soilUnder(LevelReader level, BlockPos pos) {
        return stillWaterUnder(level, pos);
    }

    /** As every grown one's ({@link GrownLilyBlock#unfit}), and still water under each of its guards (its pads lie on it). */
    @Override
    public @Nullable String unfit(LevelReader level, BlockPos pos, BlockState grown) {
        String why = super.unfit(level, pos, grown);
        if (why != null) {
            return why;
        }
        for (Vec3i o : shapeOf(grown).guards(quarters(grown))) {
            if (!stillWaterUnder(level, pos.offset(o))) {
                return "no still water under " + pos.offset(o).toShortString();
            }
        }
        return null;
    }

    @Override
    protected PlantGuardBlock guardBlock() {
        return WoodlandPlantBlocks.LOTUS_GUARD.get();
    }

    /** It has no young look: its rhizome puts its pads straight on the water. */
    @Override
    public Block youngBlock() {
        return this;
    }

    @Override
    public Block smallBlock() {
        return this;
    }

    @Override
    public float smallDays() {
        return PAD_DAYS;
    }

    @Override
    public float youngDays() {
        return PAD_DAYS;
    }

    @Override
    public Item seedItem() {
        return SavannaItems.BLUE_NILE_LOTUS_RHIZOME.get();
    }

    @Override
    public boolean leansFromWalls() {
        return false;
    }

    @Override
    public boolean softSway() {
        return true;
    }

    @Override
    public ParticleOptions puff(int i) {
        return i == 0 ? POLLEN : PETAL;
    }

    // ---- put from its rhizome (a lily pad's item, PlaceOnWaterBlockItem) ----

    /** A form and turn at random; none when its pads do not all fit on still water there. */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        RandomSource random = level.random;
        BlockState state = defaultBlockState().setValue(SHAPE3, random.nextInt(forms()))
                .setValue(FACING, Direction.from2DDataValue(random.nextInt(4)));
        for (int tries = 0; tries < 12; tries++) {
            if (unfit(level, pos, state) == null) {
                return state;
            }
            state = state.setValue(SHAPE3, random.nextInt(forms())).setValue(FACING, Direction.from2DDataValue(random.nextInt(4)));
        }
        return null;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable net.minecraft.world.entity.LivingEntity placer,
            ItemStack stack) {
        if (!level.isClientSide) {
            plant(level, pos, state, Block.UPDATE_ALL);
        }
    }

    // ---- open by day, shut by night ----

    /** Its own delay after the clock's sunrise and dusk (fixed by its place), ticks. */
    static int ripple(BlockPos pos) {
        return (int) Math.floorMod((pos.asLong() * 0x9E3779B97F4A7C15L) >>> 40, (long) RIPPLE);
    }

    /** The clock's time of day at pos less its delay (0 is its sunrise, 12000 its dusk). */
    static long clock(Level level, BlockPos pos) {
        return Math.floorMod(Colony.dayTimeAt(level, pos) - ripple(pos), 24000L);
    }

    /** Whether its flower is open now by the day clock (sunrise to dusk). */
    public static boolean openNow(Level level, BlockPos pos) {
        return clock(level, pos) < 12000L;
    }

    /** Ticks until its flower should next open or shut (at most {@link #LOOK_AGAIN}). */
    static int untilTurn(Level level, BlockPos pos) {
        long t = clock(level, pos);
        long next = t < 12000L ? 12000L - t : 24000L - t;
        return (int) Math.max(1, Math.min(LOOK_AGAIN, next + 1));
    }

    /** A flower open by day and shut by night, as the clock says now; whether it changed. */
    public boolean followTheSun(ServerLevel level, BlockPos pos, BlockState state) {
        if (!flowering(state)) {
            return false;
        }
        String want = openNow(level, pos) ? "open" : "bud";
        if (!want.equals(stageName(state))) {
            level.setBlock(pos, at(state, want), Block.UPDATE_CLIENTS);
            return true;
        }
        return false;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        super.onPlace(state, level, pos, old, moved);
        if (!level.isClientSide && flowering(state) && !level.getBlockTicks().hasScheduledTick(pos, this)) {
            level.scheduleTick(pos, this, Math.min(untilTurn(level, pos), FIRST_LOOK));   // (put down shut by day: open in a second)
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (flowering(state)) {
            followTheSun(level, pos, state);
            level.scheduleTick(pos, this, untilTurn(level, pos));
        }
    }

    /**
     * Its days (random ticks): at night only, a flower comes up as a bud from pads (it opens at sunrise), and an old one
     * sinks back to pads. A night is half the random ticks of a day, so each night tick counts twice.
     */
    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (openNow(level, pos)) {
            return;
        }
        boolean flowering = flowering(state);
        if (!flowering && Seasons.now(level, pos) == Seasons.Season.DRY) {
            return;                                     // no flowers in the dry season
        }
        float days = flowering ? FLOWER_DAYS : PAD_DAYS;
        if (random.nextFloat() * days * TICKS_A_DAY / 2F < 1F) {
            level.setBlock(pos, at(state, flowering ? "pad" : "bud"), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        List<ItemStack> drops = new ArrayList<>(super.getDrops(state, params));
        drops.add(new ItemStack(seedItem()));
        return drops;
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return new ItemStack(seedItem());
    }

    /** Its flower points for the honey bees' food (the bees' plan, stage 2). */
    @Override
    public int blooms(BlockState state) {
        return flowering(state) ? FLOWER : 0;
    }
}

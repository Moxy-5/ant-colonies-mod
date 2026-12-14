package com.antcolonies.savanna.block.plant;

import java.util.ArrayList;
import java.util.List;

import org.joml.Vector3f;

import com.antcolonies.season.Seasons;
import com.antcolonies.savanna.block.bush.PlantGuardBlock;
import com.antcolonies.savanna.block.lily.GrownLilyBlock;
import com.antcolonies.savanna.block.lily.RiverLilyBlock;
import com.antcolonies.savanna.registry.WoodlandPlantBlocks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A grown woodland flower ({@code docs/plans/woodland-color.md}, step 2; Neon's {@code docs/handoff/woodland_flowers.md}):
 * the sodom apple, lion's ear, sun daisy and African lily, and the red thornveld's flame lily, one class, each its row of {@link WoodlandPlant}. Built on the
 * lilies' base ({@link GrownLilyBlock}): five forms (one leaning away from a wall, the flame lily's one climbing a bush,
 * {@code LilyRoom}), its guards where its
 * model reaches, walked through, swaying when brushed ({@code client/LilySway}, the river lily's soft
 * feel or the impala lily's stiff one).
 * <ul>
 * <li><b>Its round:</b> Minecraft's random ticks move it on, each stage its row's days; a leafy one does not flower in
 * the dry season (the shared {@link Seasons}, today always the rains).</li>
 * <li><b>Nectar</b> ({@link #NECTAR}, for the bees later): full as its flowers open and again each morning while they
 * are open (the river lily's rule), none once they close. The hawk moth sips the flame lily's ({@link WoodlandPlant#feedsMoths}).</li>
 * <li><b>Dying back:</b> a flame lily in the dry season goes back to its sprout, its tuber waiting for the rains
 * ({@link WoodlandPlant#diesBack}).</li>
 * <li><b>Fruit:</b> a sodom apple in fruit gives its apples when used (poisonous; it is leafy after).</li>
 * <li><b>Broken,</b> it gives its seed (three when it is in seed or pods) and its fruit.</li>
 * <li><b>Fire</b> burns it to a sprout of its form, as the river lily ({@link WoodlandPlants#fireBeside}).</li>
 * </ul>
 */
public class WoodlandFlowerBlock extends GrownLilyBlock implements Blooming {
    public static final IntegerProperty NECTAR = RiverLilyBlock.NECTAR;
    public static final int FULL = RiverLilyBlock.FULL;

    private static final DustParticleOptions POLLEN = new DustParticleOptions(new Vector3f(0.95F, 0.78F, 0.25F), 0.55F);

    private final WoodlandPlant plant;
    private final DustParticleOptions petal;

    public WoodlandFlowerBlock(WoodlandPlant plant, Properties properties) {
        super(WoodlandPlant.building(plant, properties));
        WoodlandPlant.BUILDING.remove();
        this.plant = plant;
        int c = plant.petal();
        this.petal = new DustParticleOptions(new Vector3f(((c >> 16) & 255) / 255F, ((c >> 8) & 255) / 255F, (c & 255) / 255F), 0.5F);
        registerDefaultState(stateDefinition.any().setValue(SHAPE, 0).setValue(FACING, Direction.NORTH)
                .setValue(plant.stage(), plant.first()).setValue(NECTAR, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SHAPE, FACING, WoodlandPlant.built().stage(), NECTAR);
    }

    public WoodlandPlant plant() {
        return plant;
    }

    @Override
    public String species() {
        return plant.id();
    }

    @Override
    public String stageName(BlockState state) {
        return state.getValue(plant.stage());
    }

    /** This flower at a stage, its nectar as it would be (full when open). */
    public BlockState at(BlockState state, String stage) {
        return state.setValue(plant.stage(), stage).setValue(NECTAR, plant.open().contains(stage) ? FULL : 0);
    }

    /** Whether the ground under pos holds it: grass, dirt and the rest of the dirt tag. */
    @Override
    public boolean soilUnder(LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.below()).is(BlockTags.DIRT);
    }

    @Override
    protected PlantGuardBlock guardBlock() {
        return WoodlandPlantBlocks.of(plant).guard().get();
    }

    @Override
    public Block youngBlock() {
        return WoodlandPlantBlocks.of(plant).young().get();
    }

    @Override
    public Block smallBlock() {
        return WoodlandPlantBlocks.of(plant).sprout().get();
    }

    @Override
    public float smallDays() {
        return plant.smallDays();
    }

    @Override
    public float youngDays() {
        return plant.youngDays();
    }

    @Override
    public Item seedItem() {
        return plant.seed().get();
    }

    @Override
    public boolean softSway() {
        return plant.soft();
    }

    /** A mote of pollen first, then its petals' colour. */
    @Override
    public ParticleOptions puff(int i) {
        return i == 0 ? POLLEN : petal;
    }

    // ---- its round ----

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        String stage = stageName(state);
        if (plant.open().contains(stage) && state.getValue(NECTAR) < FULL && RiverLilyBlock.morning(level, pos)) {
            state = state.setValue(NECTAR, FULL);
            level.setBlock(pos, state, Block.UPDATE_CLIENTS);
        }
        if (stage.equals(plant.first()) && Seasons.now(level, pos) == Seasons.Season.DRY) {
            if (plant.diesBack()) {
                WoodlandPlants.backToSprout(level, pos, state, smallBlock());
            }
            return;                                     // no flowers in the dry season
        }
        if (random.nextFloat() * plant.daysOf(stage) * TICKS_A_DAY < 1F) {
            level.setBlock(pos, moveOn(state), Block.UPDATE_CLIENTS);
        }
    }

    /** Its next stage: full of nectar as its flowers open, keeping what is left while they stay open, none once closed. */
    public BlockState moveOn(BlockState state) {
        String now = stageName(state), next = plant.next(now);
        boolean wasOpen = plant.open().contains(now), isOpen = plant.open().contains(next);
        int nectar = !isOpen ? 0 : wasOpen ? state.getValue(NECTAR) : FULL;
        return state.setValue(plant.stage(), next).setValue(NECTAR, nectar);
    }

    // ---- its fruit ----

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        ItemStack picked = plant.picked(stageName(state));
        if (picked.isEmpty()) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            level.setBlock(pos, state.setValue(plant.stage(), plant.first()).setValue(NECTAR, 0), Block.UPDATE_CLIENTS);
            WoodlandPlant.dropPicked(level, pos, player, hit, picked);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        List<ItemStack> drops = new ArrayList<>(super.getDrops(state, params));
        String stage = stageName(state);
        drops.add(new ItemStack(seedItem(), plant.seedsAt(stage)));
        ItemStack fruit = plant.picked(stage);
        if (!fruit.isEmpty()) {
            drops.add(fruit);
        }
        return drops;
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return new ItemStack(seedItem());
    }

    @Override
    public boolean feedsMoths() {
        return plant.feedsMoths();
    }

    /** Open, and not sipped dry since this morning. */
    @Override
    public boolean nightNectar(BlockState state) {
        return feedsMoths() && blooms(state) > 0 && state.getValue(NECTAR) > 0;
    }

    @Override
    public BlockState sipped(BlockState state) {
        return state.setValue(NECTAR, state.getValue(NECTAR) - 1);
    }

    /** Its flower points for the honey bees' food (the bees' plan, stage 2). */
    @Override
    public int blooms(BlockState state) {
        return plant.open().contains(stageName(state)) ? FLOWER : 0;
    }
}

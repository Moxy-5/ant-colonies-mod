package com.antcolonies.savanna.block.plant;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.season.Seasons;
import com.antcolonies.savanna.block.bush.PlantGuardBlock;
import com.antcolonies.savanna.block.bush.RaisinBushBlock;
import com.antcolonies.savanna.block.lily.GrownLilyBlock;
import com.antcolonies.savanna.block.lily.LilyYoungBlock;
import com.antcolonies.savanna.registry.WoodlandPlantBlocks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A grown woodland bush ({@code docs/plans/woodland-color.md}, step 2; Neon's {@code docs/handoff/woodland_plants.md}):
 * the woodland bush, natal plum, kei apple and popcorn cassia, one class, each its row of {@link WoodlandPlant}. About 2
 * blocks tall and 3 across, the raisin bush's craft: its root block draws the whole bush and its guards (from Neon's
 * data, {@code LilyShape}) hold the blocks round and over it. Three forms, any turn; it does not sway nor lean from walls.
 * <ul>
 * <li><b>Walls to routes</b> (every guard), walked into and slowed as in the raisin bush (insects and the hare pass
 * under).</li>
 * <li><b>Its round:</b> random ticks, each stage its row's days; a leafy one does not flower in the dry season.</li>
 * <li><b>Fruit:</b> a ripe natal plum or kei apple gives its fruit when used (4, or 2 from a half-eaten one) and is
 * leafy after; the impala's bites come with the impala.</li>
 * <li><b>Fire</b> top-kills it ({@code burned}, its fruit gone; {@link WoodlandPlants#fireBeside}); it sprouts again as
 * a young bush of its form in about 8 days. Nothing eats the burned wood (only the raisin bush's is termite food).</li>
 * <li><b>Broken,</b> its seed, a stick or two and its fruit.</li>
 * </ul>
 */
public class WoodlandBushBlock extends GrownLilyBlock implements Blooming {
    /** Its three forms. */
    public static final IntegerProperty SHAPE3 = IntegerProperty.create("shape", 0, 2);

    private final WoodlandPlant plant;

    public WoodlandBushBlock(WoodlandPlant plant, Properties properties) {
        super(WoodlandPlant.building(plant, properties));
        WoodlandPlant.BUILDING.remove();
        this.plant = plant;
        registerDefaultState(stateDefinition.any().setValue(SHAPE3, 0).setValue(FACING, Direction.NORTH)
                .setValue(plant.stage(), plant.first()));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SHAPE3, FACING, WoodlandPlant.built().stage());
    }

    @Override
    public IntegerProperty shapeProperty() {
        return SHAPE3;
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

    /** This bush at a stage. */
    public BlockState at(BlockState state, String stage) {
        return state.setValue(plant.stage(), stage);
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
    public boolean leansFromWalls() {
        return false;
    }

    @Override
    public boolean sways() {
        return false;
    }

    // ---- a wall to routes, slowing what walks in ----

    @Override
    public boolean guardWall(BlockState root, int ox, int oy, int oz) {
        return true;
    }

    @Override
    public void insideGuard(BlockState root, Entity entity) {
        slow(root, entity);
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        slow(state, entity);
    }

    /** Slowed as in any bush, in a black thorn more ({@link WoodlandPlant#drag}): its hooks hold, and hurt nobody. */
    private void slow(BlockState state, Entity entity) {
        RaisinBushBlock.slow(state, entity, plant.drag());
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    @Override
    public @Nullable PathType getBlockPathType(BlockState state, BlockGetter level, BlockPos pos, @Nullable Mob mob) {
        return PathType.BLOCKED;
    }

    // ---- its round ----

    /** Whether it is alive above ground (not burned). */
    public boolean living(BlockState state) {
        return !stageName(state).equals(WoodlandPlant.BURNED);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        String stage = stageName(state);
        boolean resting = stage.equals(plant.first()) || !living(state);
        if (resting && Seasons.now(level, pos) == Seasons.Season.DRY) {
            return;                                     // no flowers in the dry season, nor new shoots
        }
        if (random.nextFloat() * plant.daysOf(stage) * TICKS_A_DAY < 1F) {
            if (living(state)) {
                level.setBlock(pos, at(state, plant.next(stage)), Block.UPDATE_CLIENTS);
            } else {
                level.setBlock(pos, young(state), Block.UPDATE_ALL);      // sprouting again from its root crown
            }
        }
    }

    /** Top-killed by a fire: burned, its fruit gone, its guards kept (the dead sticks stand). */
    public void burn(LevelAccessor level, BlockPos pos, BlockState state) {
        if (living(state)) {
            level.setBlock(pos, at(state, WoodlandPlant.BURNED), Block.UPDATE_CLIENTS);
        }
    }

    /** The young bush of its form and turn it sprouts again as. */
    public BlockState young(BlockState state) {
        LilyYoungBlock young = (LilyYoungBlock) youngBlock();
        return young.defaultBlockState().setValue(young.shapeProperty(), state.getValue(SHAPE3))
                .setValue(LilyYoungBlock.FACING, state.getValue(FACING));
    }

    // ---- its fruit ----

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        ItemStack picked = plant.picked(stageName(state));
        if (picked.isEmpty()) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            level.setBlock(pos, at(state, plant.first()), Block.UPDATE_CLIENTS);
            WoodlandPlant.dropPicked(level, pos, player, hit, picked);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        List<ItemStack> drops = new ArrayList<>(super.getDrops(state, params));
        String stage = stageName(state);
        drops.add(new ItemStack(seedItem(), plant.seedsAt(stage)));
        RandomSource random = params.getLevel().getRandom();
        drops.add(new ItemStack(Items.STICK, 1 + random.nextInt(2)));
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

    /** (In flower a bush gives as a moth will: no sip empties it.) */
    @Override
    public boolean feedsMoths() {
        return plant.feedsMoths();
    }

    /** Its flower points for the honey bees' food (the bees' plan, stage 2). */
    @Override
    public int blooms(BlockState state) {
        return plant.open().contains(stageName(state)) ? BUSH : 0;
    }
}

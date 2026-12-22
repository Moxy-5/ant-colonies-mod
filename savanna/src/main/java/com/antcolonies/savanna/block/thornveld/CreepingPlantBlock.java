package com.antcolonies.savanna.block.thornveld;

import java.util.ArrayList;
import java.util.List;

import com.antcolonies.season.Seasons;
import com.antcolonies.savanna.block.lily.GrownLilyBlock;
import com.antcolonies.savanna.block.plant.Blooming;
import com.antcolonies.savanna.block.plant.FruitPlant;
import com.antcolonies.savanna.block.plant.WoodlandPlant;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A plant of the red thornveld that lies flat on the ground ({@link CreepingPlant}): the tsamma melon, the devil's claw. One block,
 * walked through, too low to bend; its model is turned one of four ways by its place.
 * <ul>
 * <li><b>Its round:</b> Minecraft's random ticks move it on, each stage its row's days: leaves, flowers (none in the dry season, the shared
 * {@link Seasons}), fruit, and the fruit left lying dries up and it is leaves again. Bone meal grows a sprout into its leaves, and no
 * further.</li>
 * <li><b>Picked</b> in fruit: what is drawn on it (two melons, one pod), and it is in leaf again, to fruit anew.</li>
 * <li><b>Eaten:</b> a grazer that comes by a ripe melon eats both ({@code animal/Grazing}); the vine stays.</li>
 * <li><b>Broken,</b> a seed (three in fruit), and its fruit.</li>
 * <li>In flower it is bee food ({@link Blooming}).</li>
 * </ul>
 * Not termite food.
 */
public class CreepingPlantBlock extends Block implements Blooming, FruitPlant, BonemealableBlock {
    private static final float TICKS_A_DAY = GrownLilyBlock.TICKS_A_DAY;

    private final CreepingPlant plant;
    private final VoxelShape small = Block.box(4, 0, 4, 12, 2, 12), flat = Block.box(1, 0, 1, 15, 2, 15), full;

    public CreepingPlantBlock(CreepingPlant plant, Properties properties) {
        super(CreepingPlant.building(plant, properties));
        CreepingPlant.BUILDING.remove();
        this.plant = plant;
        this.full = Block.box(1, 0, 1, 15, plant.tall(), 15);
        registerDefaultState(stateDefinition.any().setValue(plant.stage(), plant.sprout()));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(CreepingPlant.BUILDING.get().stage());
    }

    public CreepingPlant plant() {
        return plant;
    }

    public String stageName(BlockState state) {
        return state.getValue(plant.stage());
    }

    /** This plant at a stage. */
    public BlockState at(String stage) {
        return defaultBlockState().setValue(plant.stage(), stage);
    }

    public boolean inFruit(BlockState state) {
        return stageName(state).equals(plant.fruit());
    }

    /** Whether a grazer finds something to eat on it now: ripe melons. */
    @Override
    public boolean feeds(BlockState state) {
        return plant.eaten() && inFruit(state);
    }

    /** Its fruit is gone (picked, or eaten): leaves again. */
    @Override
    public void bare(Level level, BlockPos pos) {
        level.setBlock(pos, at(plant.leaves()), Block.UPDATE_CLIENTS);
    }

    // ---- where it lies ----

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockState under = level.getBlockState(pos.below());
        return under.is(BlockTags.DIRT) || under.is(BlockTags.SAND) || under.getBlock() instanceof FarmBlock;
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return direction == Direction.DOWN && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState()
                : super.updateShape(state, direction, neighbor, level, pos, neighborPos);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return canSurvive(defaultBlockState(), context.getLevel(), context.getClickedPos()) ? defaultBlockState() : null;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        String stage = stageName(state);
        return stage.equals(plant.sprout()) ? small : stage.equals(plant.leaves()) ? flat : full;
    }

    // ---- its round ----

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        String now = stageName(state);
        if (now.equals(plant.leaves()) && Seasons.now(level, pos) == Seasons.Season.DRY) {
            return;                                     // no flowers in the dry season
        }
        if (random.nextFloat() * plant.days().get(now) * TICKS_A_DAY < 1F) {
            moveOn(level, pos, state);
        }
    }

    /** On to its next stage. */
    private void moveOn(ServerLevel level, BlockPos pos, BlockState state) {
        level.setBlock(pos, at(plant.next(stageName(state))), Block.UPDATE_CLIENTS);
    }

    // ---- bone meal: a sprout into its leaves (then it is grown: its flowers and fruit come in their own time) ----

    @Override
    public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state) {
        return stageName(state).equals(plant.sprout());
    }

    @Override
    public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state) {
        return true;
    }

    @Override
    public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state) {
        moveOn(level, pos, state);
    }

    // ---- picking and breaking ----

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!inFruit(state)) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            bare(level, pos);
            WoodlandPlant.dropPicked(level, pos, player, hit, plant.picked().get());
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        List<ItemStack> drops = new ArrayList<>();
        drops.add(new ItemStack(plant.seed().get(), inFruit(state) ? 3 : 1));
        if (inFruit(state)) {
            drops.add(plant.picked().get());
        }
        return drops;
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return new ItemStack(plant.seed().get());
    }

    @Override
    public int blooms(BlockState state) {
        return stageName(state).equals(plant.flowers()) ? FLOWER : 0;
    }
}

package com.antcolonies.savanna.block.flats;

import java.util.ArrayList;
import java.util.List;

import com.antcolonies.savanna.block.SwayingPlant;
import com.antcolonies.savanna.block.plant.Blooming;
import com.antcolonies.savanna.block.plant.WoodlandPlant;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A one-block plant of the drylands ({@link FlatsPlant}): the deadwood flats' carrion starfish flower, alkali samphire and balloon
 * milkweed, the rocky steppe's aloe and sansevieria. One block from sprout to its grown round, walked through, bending
 * when brushed ({@code client/LilySway}).
 * <ul>
 * <li><b>Its round:</b> Minecraft's random ticks move it on, each stage its row's days. Growing up from a young one it takes one of
 * its shapes: beside a rock, a log, a bone or any wall the one that hugs it, turned to stand against it ({@link #grownAt}).</li>
 * <li><b>Picking:</b> a grown samphire gives a sprig (and is young again); a burst milkweed its silk and a seed (leafy again).</li>
 * <li><b>Broken,</b> it gives what plants it (three from a stage in seed).</li>
 * <li>The milkweed in flower is bee food ({@link Blooming}); the starfish flower smells of carrion and is not.</li>
 * </ul>
 * Not termite food.
 */
public class FlatsPlantBlock extends Block implements SwayingPlant, Blooming {
    /** The way it looks; one that hugs a wall looks away from it (Neon's files: east unturned). */
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    private static final float TICKS_A_DAY = com.antcolonies.savanna.block.lily.GrownLilyBlock.TICKS_A_DAY;

    private final FlatsPlant plant;
    private final VoxelShape sprout = Block.box(5, 0, 5, 11, 5, 11), young = Block.box(4, 0, 4, 12, 7, 12), grown;

    public FlatsPlantBlock(FlatsPlant plant, Properties properties) {
        super(FlatsPlant.building(plant, properties));
        FlatsPlant.BUILDING.remove();
        this.plant = plant;
        this.grown = Block.box(2, 0, 2, 14, plant.tall(), 14);
        registerDefaultState(stateDefinition.any().setValue(plant.stage(), FlatsPlant.SPROUT).setValue(plant.form(), 0).setValue(FACING, Direction.EAST));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        FlatsPlant p = FlatsPlant.BUILDING.get();
        builder.add(p.stage(), p.form(), FACING);
    }

    public FlatsPlant plant() {
        return plant;
    }

    public String stageName(BlockState state) {
        return state.getValue(plant.stage());
    }

    // ---- where it stands ----

    /** Whether the ground under pos holds it ({@link FlatsPlant#ground}). */
    public boolean soil(LevelReader level, BlockPos pos) {
        return plant.ground().test(level.getBlockState(pos.below()));
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return soil(level, pos);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return direction == Direction.DOWN && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState()
                : super.updateShape(state, direction, neighbor, level, pos, neighborPos);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        String stage = stageName(state);
        return stage.equals(FlatsPlant.SPROUT) ? sprout : stage.equals(FlatsPlant.YOUNG) ? young : grown;
    }

    /** A sprout (what a seed plants). */
    public BlockState sprout() {
        return defaultBlockState();
    }

    /**
     * The grown plant at a stage to stand at pos: against a wall (a side whose block at its foot is in the way: a rock, a trunk, a
     * hollow log, a bone) the shape that hugs it, looking away from it; in the open one of its other shapes, turned any way.
     */
    public BlockState grownAt(LevelReader level, BlockPos pos, String stage, RandomSource random) {
        List<Direction> walls = new ArrayList<>();
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos side = pos.relative(d);
            if (!level.getBlockState(side).getCollisionShape(level, side).isEmpty()) {
                walls.add(d);
            }
        }
        BlockState state = defaultBlockState().setValue(plant.stage(), stage);
        if (walls.isEmpty()) {
            return state.setValue(plant.form(), random.nextInt(plant.wallForm())).setValue(FACING, Direction.from2DDataValue(random.nextInt(4)));
        }
        return state.setValue(plant.form(), plant.wallForm()).setValue(FACING, walls.get(random.nextInt(walls.size())).getOpposite());
    }

    /**
     * A seed plants a sprout; the plant's own block (the creative list's, and a plant with no seed but itself) a grown one.
     * (Never asked by {@code asItem()}: with two items for a block Minecraft answers the seed, review R18-8.)
     */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        if (!soil(context.getLevel(), context.getClickedPos())) {
            return null;
        }
        return context.getItemInHand().is(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(this)))
                ? grownAt(context.getLevel(), context.getClickedPos(), plant.first(), context.getLevel().getRandom()) : sprout();
    }

    // ---- its round ----

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (random.nextFloat() * plant.days().getOrDefault(stageName(state), 4F) * TICKS_A_DAY < 1F) {
            level.setBlock(pos, moveOn(level, pos, state, random), Block.UPDATE_CLIENTS);
        }
    }

    /** Its next stage; a young one growing up takes its shape ({@link #grownAt}). */
    public BlockState moveOn(LevelReader level, BlockPos pos, BlockState state, RandomSource random) {
        String now = stageName(state), next = plant.next(now);
        return now.equals(FlatsPlant.YOUNG) ? grownAt(level, pos, next, random) : state.setValue(plant.stage(), next);
    }

    // ---- picking and breaking ----

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!plant.picks().contains(stageName(state))) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            String after = plant.afterPick();
            level.setBlock(pos, plant.grown(after) ? state.setValue(plant.stage(), after) : defaultBlockState().setValue(plant.stage(), after), Block.UPDATE_CLIENTS);
            for (ItemStack stack : plant.picked().get()) {
                WoodlandPlant.dropPicked(level, pos, player, hit, stack);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        String stage = stageName(state);
        List<ItemStack> drops = new ArrayList<>();
        drops.add(new ItemStack(plant.seed().get(), plant.seedy().contains(stage) ? 3 : 1));
        if (plant.picks().contains(stage)) {
            drops.addAll(plant.picked().get());
        }
        return drops;
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return new ItemStack(plant.seed().get());
    }

    // ---- the bees, and how it bends ----

    @Override
    public int blooms(BlockState state) {
        return plant.open().contains(stageName(state)) ? FLOWER : 0;
    }

    @Override
    public Feel feel() {
        return plant.feel();
    }

    @Override
    public double swayTop(BlockState state) {
        String stage = stageName(state);
        return (stage.equals(FlatsPlant.SPROUT) ? 5 : stage.equals(FlatsPlant.YOUNG) ? 7 : plant.tall() + 4) / 16.0;
    }

    @Override
    public double swaySpread(BlockState state) {
        return 0.4;
    }
}

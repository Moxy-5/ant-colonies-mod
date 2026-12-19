package com.antcolonies.savanna.block.steppe;

import java.util.ArrayList;
import java.util.List;

import com.antcolonies.savanna.block.SwayingPlant;
import com.antcolonies.savanna.block.lily.GrownLilyBlock;
import com.antcolonies.savanna.block.plant.Blooming;
import com.antcolonies.savanna.block.plant.FruitPlant;
import com.antcolonies.savanna.block.plant.StageProperty;
import com.antcolonies.savanna.block.plant.WoodlandPlant;
import com.antcolonies.savanna.registry.SavannaItems;
import com.antcolonies.savanna.registry.SavannaTags;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The rock-berry shrub that hugs a kopje's foot ({@code docs/plans/rocky-steppe.md}, step 3; Neon's model, one block): a round of leaf,
 * flower and fruit on Minecraft's random ticks. A hand picks its berries, the animals that eat melons eat them too ({@link FruitPlant}), a hare
 * lies up in it by day ({@code #antcolonies:hare_cover}), bees go to its flowers. Not termite food.
 */
public class BerryShrubBlock extends Block implements SwayingPlant, Blooming, FruitPlant {
    public static final String LEAFY = "leafy", FLOWERING = "flowering", FRUITING = "fruiting";
    public static final StageProperty STAGE = new StageProperty(List.of(LEAFY, FLOWERING, FRUITING));
    /** How long each stage lasts on average, in game days. My picks. */
    private static final float[] DAYS = {5, 2, 4};
    private static final VoxelShape SHAPE = Block.box(2, 0, 2, 14, 14, 14);

    public BerryShrubBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(STAGE, LEAFY));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(STAGE);
    }

    /** It at any stage of its round, each as likely as it lasts. */
    public BlockState any(RandomSource random) {
        float roll = random.nextFloat() * (DAYS[0] + DAYS[1] + DAYS[2]);
        return defaultBlockState().setValue(STAGE, roll < DAYS[0] ? LEAFY : roll < DAYS[0] + DAYS[1] ? FLOWERING : FRUITING);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        int now = STAGE.names().indexOf(state.getValue(STAGE));
        if (random.nextFloat() * DAYS[now] * GrownLilyBlock.TICKS_A_DAY < 1F) {
            level.setBlock(pos, state.setValue(STAGE, STAGE.names().get((now + 1) % DAYS.length)), Block.UPDATE_CLIENTS);
        }
    }

    // ---- its berries ----

    @Override
    public boolean feeds(BlockState state) {
        return state.getValue(STAGE).equals(FRUITING);
    }

    @Override
    public void bare(Level level, BlockPos pos) {
        level.setBlock(pos, defaultBlockState(), Block.UPDATE_CLIENTS);
    }

    private static ItemStack berries() {
        return new ItemStack(SavannaItems.KOPJE_BERRY.get(), 3);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!feeds(state)) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            bare(level, pos);
            WoodlandPlant.dropPicked(level, pos, player, hit, berries());
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        List<ItemStack> drops = new ArrayList<>(List.of(new ItemStack(this)));
        if (feeds(state)) {
            drops.add(berries());
        }
        return drops;
    }

    // ---- where it stands ----

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockState under = level.getBlockState(pos.below());
        return under.is(BlockTags.DIRT) || under.is(SavannaTags.PLANTS_ROOT_IN_ROCK);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return direction == Direction.DOWN && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState()
                : super.updateShape(state, direction, neighbor, level, pos, neighborPos);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public int getFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return 60;
    }

    @Override
    public int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return 30;
    }

    // ---- the bees, and how it bends ----

    @Override
    public int blooms(BlockState state) {
        return state.getValue(STAGE).equals(FLOWERING) ? BUSH : 0;
    }

    @Override
    public Feel feel() {
        return Feel.STIFF;
    }

    @Override
    public double swayTop(BlockState state) {
        return 1;
    }

    @Override
    public double swaySpread(BlockState state) {
        return 0.45;
    }
}

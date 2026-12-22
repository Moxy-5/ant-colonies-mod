package com.antcolonies.savanna.block.plant;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.season.Seasons;
import com.antcolonies.savanna.block.bush.PlantGuardBlock;
import com.antcolonies.savanna.block.bush.RaisinBushBlock;
import com.antcolonies.savanna.block.lily.GrownLilyBlock;
import com.antcolonies.savanna.registry.SavannaItems;
import com.antcolonies.savanna.registry.WoodlandPlantBlocks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The horned melon ({@code docs/plans/woodland-color.md}, step 4; Neon's {@code docs/handoff/woodland_plants.md}): the
 * kiwano, a low trailing vine about two blocks across with yellow flowers and spiky orange melons. One block draws the
 * whole vine from the sprout on and its guards hold the blocks round it (Neon's data, {@code LilyShape}), so it is
 * planted with room for the grown vine. Three forms, any turn; walked through; too low to sway.
 * <ul>
 * <li><b>Its round</b> (random ticks, {@link #DAYS}, my picks): {@code sprout}, {@code vine}, {@code flowering},
 * {@code unripe}, {@code ripe}; ripe melons left unpicked fall off and rot and it is a vine again, flowering anew. A vine
 * does not flower in the dry season (the shared {@link Seasons}). Bone meal grows a sprout into a vine, and no further.</li>
 * <li><b>Picked</b> when ripe: 2 or 3 horned melons, and it is a vine again (Neon's card). A melon is cut into slices
 * (crafting), a slice into its seeds, as Minecraft's melon.</li>
 * <li><b>Broken,</b> one seed (three when ripe) and its ripe melons.</li>
 * <li><b>Fire</b> burns it back to a sprout of its form and turn ({@link WoodlandPlants#fireBeside}).</li>
 * </ul>
 */
public class HornedMelonBlock extends GrownLilyBlock implements Blooming, BonemealableBlock {
    public static final String ID = "horned_melon";
    public static final StageProperty STAGE = new StageProperty(List.of("sprout", "vine", "flowering", "unripe", "ripe"));
    public static final IntegerProperty SHAPE3 = WoodlandBushBlock.SHAPE3;
    /** How long each stage lasts on average, in game days (my picks: a sprout to ripe melons in about 12). */
    public static final Map<String, Float> DAYS = Map.of("sprout", 3F, "vine", 3F, "flowering", 3F, "unripe", 3F, "ripe", 4F);

    public HornedMelonBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(SHAPE3, 0).setValue(FACING, Direction.NORTH).setValue(STAGE, "sprout"));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SHAPE3, FACING, STAGE);
    }

    @Override
    public IntegerProperty shapeProperty() {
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

    /** This vine at a stage. */
    public BlockState at(BlockState state, String stage) {
        return state.setValue(STAGE, stage);
    }

    /** Its next stage (ripe goes back to vine). */
    public static String next(String now) {
        return switch (now) {
            case "sprout" -> "vine";
            case "vine" -> "flowering";
            case "flowering" -> "unripe";
            case "unripe" -> "ripe";
            default -> "vine";
        };
    }

    @Override
    public boolean soilUnder(LevelReader level, BlockPos pos) {
        return RaisinBushBlock.soilUnder(level, pos);
    }

    @Override
    protected PlantGuardBlock guardBlock() {
        return WoodlandPlantBlocks.MELON_GUARD.get();
    }

    /** It has no young block: its sprout is a stage of its own block. */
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
        return DAYS.get("sprout");
    }

    @Override
    public float youngDays() {
        return DAYS.get("vine");
    }

    @Override
    public Item seedItem() {
        return SavannaItems.HORNED_MELON_SEEDS.get();
    }

    @Override
    public boolean leansFromWalls() {
        return false;
    }

    @Override
    public boolean sways() {
        return false;
    }

    /** A sprout at pos with room for the grown vine (a form and turn that fit, tried at random), or null. */
    public @Nullable BlockState sproutFor(LevelReader level, BlockPos pos, RandomSource random) {
        for (int tries = 0; tries < 12; tries++) {
            BlockState state = defaultBlockState().setValue(SHAPE3, random.nextInt(forms()))
                    .setValue(FACING, Direction.from2DDataValue(random.nextInt(4)));
            if (unfit(level, pos, state) == null) {
                return state;
            }
        }
        return null;
    }

    // ---- its round ----

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        String stage = stageName(state);
        if (stage.equals("vine") && Seasons.now(level, pos) == Seasons.Season.DRY) {
            return;                                     // no flowers in the dry season
        }
        if (random.nextFloat() * DAYS.get(stage) * TICKS_A_DAY < 1F) {
            moveOn(level, pos, state);
        }
    }

    /** On to its next stage (its guards stand from the sprout on, so it always has the room). */
    private void moveOn(ServerLevel level, BlockPos pos, BlockState state) {
        level.setBlock(pos, at(state, next(stageName(state))), Block.UPDATE_CLIENTS);
    }

    // ---- bone meal: a sprout into a vine (a vine is grown: its flowers and melons come in their own time) ----

    @Override
    public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state) {
        return stageName(state).equals("sprout");
    }

    @Override
    public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state) {
        return true;
    }

    @Override
    public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state) {
        moveOn(level, pos, state);
    }

    /** Burned back to a sprout of its form and turn (its guards kept: the sprout stands in the grown vine's room). */
    public void burn(LevelAccessor level, BlockPos pos, BlockState state) {
        if (!stageName(state).equals("sprout")) {
            level.setBlock(pos, at(state, "sprout"), Block.UPDATE_CLIENTS);
        }
    }

    // ---- its melons ----

    /** What picking it gives: 2 or 3 melons when ripe, else nothing. */
    public static ItemStack picked(String stage, RandomSource random) {
        return stage.equals("ripe") ? new ItemStack(SavannaItems.HORNED_MELON.get(), 2 + random.nextInt(2)) : ItemStack.EMPTY;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!stageName(state).equals("ripe")) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            level.setBlock(pos, at(state, "vine"), Block.UPDATE_CLIENTS);
            WoodlandPlant.dropPicked(level, pos, player, hit, picked("ripe", level.random));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        List<ItemStack> drops = new ArrayList<>(super.getDrops(state, params));
        String stage = stageName(state);
        drops.add(new ItemStack(seedItem(), stage.equals("ripe") ? 3 : 1));
        ItemStack melons = picked(stage, params.getLevel().getRandom());
        if (!melons.isEmpty()) {
            drops.add(melons);
        }
        return drops;
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return new ItemStack(seedItem());
    }

    /** Its flower points for the honey bees' food (the bees' plan, stage 2). */
    @Override
    public int blooms(BlockState state) {
        return "flowering".equals(state.getValue(STAGE)) ? FLOWER : 0;
    }
}

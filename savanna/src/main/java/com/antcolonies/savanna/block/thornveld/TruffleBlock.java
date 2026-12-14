package com.antcolonies.savanna.block.thornveld;

import java.util.List;

import com.antcolonies.savanna.block.plant.WoodlandPlant;
import com.antcolonies.savanna.registry.SavannaItems;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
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
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A place where Kalahari truffles come up ({@code docs/plans/red-thornveld.md}, step 4; Neon's {@code docs/handoff/red_thornveld_extras.md}):
 * a star of cracks in the red earth, then a crown of truffle showing through, then two lying bare. Real: the desert truffle lives on the
 * roots of the plants round it and swells after the rains till the ground over it cracks; the people of the Kalahari look for the cracks.
 * <ul>
 * <li>It swells <b>only while it rains</b>: a day of rain moves it on about one stage ({@link #SWELLS_ONE_IN}, my pick).</li>
 * <li><b>Picked by hand</b> once one shows: that one, or the two lying bare. The place stays, cracks again, and gives more after the next rains.</li>
 * <li><b>Dug up</b> (broken; a shovel is quickest), cracks and all: the truffle under it, or both, and the place is gone.</li>
 * </ul>
 * There is nothing to plant: nobody has ever got it to grow where he wants it. Not termite food.
 */
public class TruffleBlock extends Block {
    public enum Stage implements StringRepresentable {
        BLISTER("blister", 2), PEEKING("peeking", 3), EXPOSED("exposed", 4);

        private final String name;
        private final VoxelShape shape;

        Stage(String name, int tall) {
            this.name = name;
            this.shape = Block.box(4, 0, 4, 13, tall, 12);
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public static final EnumProperty<Stage> STAGE = EnumProperty.create("stage", Stage.class);
    /** One random tick in so many moves it on while it rains (about 18 come in a whole day of rain). */
    public static final int SWELLS_ONE_IN = 16;

    public TruffleBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(STAGE, Stage.BLISTER));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(STAGE);
    }

    /** How many truffles show at a stage. */
    private static int showing(BlockState state) {
        return state.getValue(STAGE).ordinal();
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.below()).is(BlockTags.DIRT);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return direction == Direction.DOWN && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState()
                : super.updateShape(state, direction, neighbor, level, pos, neighborPos);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(STAGE).shape;
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return state.getValue(STAGE) != Stage.EXPOSED;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.isRaining() && random.nextInt(SWELLS_ONE_IN) == 0) {
            level.setBlock(pos, state.cycle(STAGE), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (showing(state) == 0) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            level.setBlock(pos, state.setValue(STAGE, Stage.BLISTER), Block.UPDATE_CLIENTS);
            WoodlandPlant.dropPicked(level, pos, player, hit, new ItemStack(SavannaItems.KALAHARI_TRUFFLE.get(), showing(state)));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return List.of(new ItemStack(SavannaItems.KALAHARI_TRUFFLE.get(), Math.max(1, showing(state))));
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return new ItemStack(SavannaItems.KALAHARI_TRUFFLE.get());
    }
}

package com.antcolonies.savanna.block;

import com.antcolonies.savanna.registry.SavannaItems;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

/** A waterberry's leaves: the fruiting ones (tone {@code top}) give their berries to a hand, and have new ones in a day or two. */
public class WaterberryLeavesBlock extends AcaciaLeavesBlock {
    public static final MapCodec<WaterberryLeavesBlock> CODEC = simpleCodec(WaterberryLeavesBlock::new);
    public static final BooleanProperty PICKED = BooleanProperty.create("picked");
    /** The berries of one block, and how seldom a random tick (about one in 68 seconds) brings new ones: a day and a half in the middle (my picks). */
    private static final int BERRIES_LEAST = 1, BERRIES_MOST = 3, RIPE_ONE_IN = 25;

    public WaterberryLeavesBlock(Properties properties) {
        super(false, properties);
        registerDefaultState(defaultBlockState().setValue(PICKED, false));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(PICKED);
    }

    /** Whether ripe berries hang in it. */
    public static boolean fruiting(BlockState state) {
        return state.getValue(TONE) == Tone.TOP && !state.getValue(PICKED) && !state.getValue(TreeLeavesBlock.SCORCHED);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!fruiting(state)) {
            return super.useWithoutItem(state, level, pos, player, hit);
        }
        if (!level.isClientSide) {
            popResourceFromFace(level, pos, hit.getDirection(), new ItemStack(SavannaItems.WATERBERRY.get(), BERRIES_LEAST + level.random.nextInt(BERRIES_MOST - BERRIES_LEAST + 1)));
            level.playSound(null, pos, SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES, SoundSource.BLOCKS, 1, 0.8F + level.random.nextFloat() * 0.4F);
            level.setBlock(pos, state.setValue(PICKED, true), UPDATE_CLIENTS);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return state.getValue(PICKED) || super.isRandomlyTicking(state);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(TreeLeavesBlock.SCORCHED)) {
            super.randomTick(state, level, pos, random);
        } else if (random.nextInt(RIPE_ONE_IN) == 0) {
            level.setBlock(pos, state.setValue(PICKED, false), UPDATE_CLIENTS);
        }
    }
}

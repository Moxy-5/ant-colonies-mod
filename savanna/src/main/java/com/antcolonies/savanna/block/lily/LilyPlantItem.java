package com.antcolonies.savanna.block.lily;

import com.antcolonies.savanna.block.bush.RaisinBushBlock;
import com.antcolonies.savanna.registry.LilyBlocks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;

/**
 * The lilies' planting items ({@code docs/plans/lilies-and-moth.md}, "What it does"): the river lily's corm plants a
 * young river lily on grass or dirt with water within {@link RiverLilyBlock#WATER_REACH} blocks (a one-sided one turned
 * to lean over the water); the impala lily's seed plants a seedling on dry ground (dirt or sand) like a sapling. The form
 * is picked at random.
 */
public class LilyPlantItem extends Item {
    private final boolean corm;

    public LilyPlantItem(boolean corm, Properties properties) {
        super(properties);
        this.corm = corm;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos clicked = context.getClickedPos();
        BlockPos pos = level.getBlockState(clicked).canBeReplaced() ? clicked : clicked.relative(context.getClickedFace());
        GrownLilyBlock grown = corm ? LilyBlocks.RIVER_LILY.get() : LilyBlocks.IMPALA_LILY.get();
        if (!RaisinBushBlock.free(level.getBlockState(pos)) || !grown.soilUnder(level, pos)) {
            return InteractionResult.FAIL;
        }
        Player player = context.getPlayer();
        if (corm && RiverLilyBlock.waterNear(level, pos) == null) {
            if (player != null && level.isClientSide) {
                player.displayClientMessage(Component.translatable("item.antcolonies.river_lily_corm.needs_water"), true);
            }
            return InteractionResult.FAIL;
        }
        if (!level.isClientSide) {
            int shape = level.random.nextInt(LilyShape.FORMS);
            Direction facing = corm ? RiverLilyBlock.facingToward(level, pos, shape, level.random)
                    : Direction.from2DDataValue(level.random.nextInt(4));
            Block young = corm ? LilyBlocks.RIVER_LILY_YOUNG.get() : LilyBlocks.IMPALA_LILY_SEEDLING.get();
            BlockState planted = young.defaultBlockState().setValue(LilyYoungBlock.SHAPE, shape).setValue(LilyYoungBlock.FACING, facing);
            level.setBlock(pos, planted, Block.UPDATE_ALL);
            level.playSound(null, pos, SoundEvents.CROP_PLANTED, SoundSource.BLOCKS, 1.0F, 1.0F);
            level.gameEvent(GameEvent.BLOCK_PLACE, pos, GameEvent.Context.of(player, planted));
            if (player == null || !player.getAbilities().instabuild) {
                context.getItemInHand().shrink(1);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}

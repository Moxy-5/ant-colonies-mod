package com.antcolonies.savanna.block.plant;

import java.util.function.Supplier;

import com.antcolonies.savanna.block.bush.RaisinBushBlock;
import com.antcolonies.savanna.block.lily.GrownLilyBlock;
import com.antcolonies.savanna.block.lily.LilyRoom;
import com.antcolonies.savanna.block.lily.LilyYoungBlock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
 * A woodland plant's seed or rhizome ({@code docs/plans/woodland-color.md}, step 2): plants its sprout on grass or dirt
 * like a sapling. A flower's form is picked as a planted lily's is, its one-sided form leaning away from a wall beside it
 * ({@link LilyRoom}); a bush's form and turn at random.
 */
public class WoodlandSeedItem extends Item {
    private final Supplier<? extends GrownLilyBlock> plant;

    public WoodlandSeedItem(Supplier<? extends GrownLilyBlock> plant, Properties properties) {
        super(properties);
        this.plant = plant;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos clicked = context.getClickedPos();
        BlockPos pos = level.getBlockState(clicked).canBeReplaced() ? clicked : clicked.relative(context.getClickedFace());
        GrownLilyBlock grown = plant.get();
        if (!RaisinBushBlock.free(level.getBlockState(pos)) || !grown.soilUnder(level, pos)) {
            return InteractionResult.FAIL;
        }
        if (grown instanceof HornedMelonBlock melon) {
            return plantMelon(context, level, pos, melon);
        }
        if (!level.isClientSide) {
            BlockState planted = sprout(level, pos, grown);
            level.setBlock(pos, planted, Block.UPDATE_ALL);
            level.playSound(null, pos, SoundEvents.CROP_PLANTED, SoundSource.BLOCKS, 1.0F, 1.0F);
            Player player = context.getPlayer();
            level.gameEvent(GameEvent.BLOCK_PLACE, pos, GameEvent.Context.of(player, planted));
            if (player == null || !player.getAbilities().instabuild) {
                context.getItemInHand().shrink(1);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** A horned melon's sprout, its block the grown vine's with its guards: only where the grown vine has room. */
    private static InteractionResult plantMelon(UseOnContext context, Level level, BlockPos pos, HornedMelonBlock melon) {
        BlockState planted = melon.sproutFor(level, pos, level.random);
        if (planted == null) {
            return InteractionResult.FAIL;
        }
        if (!level.isClientSide) {
            melon.plant(level, pos, planted, Block.UPDATE_ALL);
            level.playSound(null, pos, SoundEvents.CROP_PLANTED, SoundSource.BLOCKS, 1.0F, 1.0F);
            Player player = context.getPlayer();
            level.gameEvent(GameEvent.BLOCK_PLACE, pos, GameEvent.Context.of(player, planted));
            if (player == null || !player.getAbilities().instabuild) {
                context.getItemInHand().shrink(1);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** The sprout a seed puts at pos: its form and turn chosen as a planted one's are. */
    public static BlockState sprout(Level level, BlockPos pos, GrownLilyBlock grown) {
        LilyYoungBlock small = (LilyYoungBlock) grown.smallBlock();
        if (grown.leansFromWalls()) {
            return LilyRoom.apply(small.defaultBlockState(), LilyRoom.chooseNew(level, pos, grown, level.random));
        }
        return small.defaultBlockState().setValue(small.shapeProperty(), level.random.nextInt(grown.forms()))
                .setValue(LilyYoungBlock.FACING, Direction.from2DDataValue(level.random.nextInt(4)));
    }
}

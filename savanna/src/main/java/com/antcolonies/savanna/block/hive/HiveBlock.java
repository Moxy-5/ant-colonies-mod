package com.antcolonies.savanna.block.hive;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A wild honey bee hive (the bees' plan {@code docs/plans/honey-bees-game.md}, stage 1; Neon's models and block states,
 * {@code docs/handoff/east_african_honey_bee.md}): an upper block and, when the hive is big enough, the block under it,
 * each with Neon's comb and its share of the wall of bees drawn into its picture ({@code client/bee/HiveWallModel}).
 * Nothing in it ticks: a change of stage or wall is a change of the block's state, made by the hive book from the hive's
 * numbers ({@code bee/HiveBook}, stage 2). Its upper block put down gives the hive a page in the book; taken away, the
 * page goes.
 *
 * <p>The two halves go together: one gone, the other goes too. Light gets in ({@code noOcclusion}), because the wall's
 * bees are lit from the hive block's own cell (on a full solid cube they came out black on Fable's bench).
 */
public abstract class HiveBlock extends Block {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;
    public static final EnumProperty<HiveWall> WALL = EnumProperty.create("wall", HiveWall.class);

    protected HiveBlock(Properties properties) {
        super(properties);
    }

    /** This block's stage property (the cavity hive has fewer stages than the hanging one). */
    public abstract EnumProperty<HiveStage> stageProperty();

    /** Whether this hive (its upper block's state) takes the block under its upper block too. */
    public abstract boolean twoBlocks(BlockState upper);

    /** The stage the block item puts down (the mature hive, for looking at). */
    protected HiveStage placedStage() {
        return HiveStage.STAGE_6;
    }

    /** Whether an upper block of this hive may stand at {@code upper}: a hanging hive needs something to hang from. */
    public abstract boolean standsAt(BlockGetter level, BlockPos upper);

    public HiveStage stage(BlockState state) {
        return state.getValue(stageProperty());
    }

    public static boolean upper(BlockState state) {
        return state.getValue(HALF) == DoubleBlockHalf.UPPER;
    }

    /** This hive's state with the given stage, facing and wall, as its upper block. */
    public BlockState upperState(HiveStage stage, Direction facing, HiveWall wall) {
        return defaultBlockState().setValue(stageProperty(), stage).setValue(FACING, facing).setValue(WALL, wall)
                .setValue(HALF, DoubleBlockHalf.UPPER);
    }

    /**
     * Whether the block at {@code above} holds a hanging comb: its wood (or rock) reaches down to its cell's underside
     * at the middle, where Neon's propolis collar meets it flush (a gap would show). Not leaves: real combs hang from
     * branches and overhangs, not from foliage.
     */
    public static boolean holds(BlockGetter level, BlockPos above) {
        BlockState s = level.getBlockState(above);
        if (s.isAir() || s.is(BlockTags.LEAVES) || s.getBlock() instanceof HiveBlock) {
            return false;
        }
        for (AABB box : s.getCollisionShape(level, above).toAabbs()) {
            if (box.minY < 1.0 / 16 && box.minX <= 0.5 && box.maxX >= 0.5 && box.minZ <= 0.5 && box.maxZ >= 0.5) {
                return true;
            }
        }
        return false;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return HiveModels.shape(state);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level,
            BlockPos pos, BlockPos neighborPos) {
        if (!upper(state)) {
            if (direction == Direction.UP && !(neighbor.is(this) && upper(neighbor))) {
                return net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
            }
        } else {
            if (direction == Direction.DOWN && twoBlocks(state) && !(neighbor.is(this) && !upper(neighbor))) {
                return net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
            }
            if (direction == Direction.UP && !standsAt(level, pos)) {
                return net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
            }
        }
        return super.updateShape(state, direction, neighbor, level, pos, neighborPos);
    }

    /** Put down (not a change of its own state): the hive gets its page in the hive book. */
    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        super.onPlace(state, level, pos, old, moved);
        if (level instanceof net.minecraft.server.level.ServerLevel server && upper(state) && !(old.is(this) && upper(old))) {
            com.antcolonies.savanna.bee.HiveBook.placed(server, pos, state);
        }
    }

    /** Taken away (not a change of its own state): its page in the hive book goes. */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moved) {
        if (level instanceof net.minecraft.server.level.ServerLevel server && upper(state) && !(now.is(this) && upper(now))) {
            com.antcolonies.savanna.bee.HiveBook.removed(server, pos);
        }
        super.onRemove(state, level, pos, now, moved);
    }

    /**
     * Shears or an empty bottle on its comb (stage 5, {@code bee/HiveHarvest}): comb or honey out of the hive's store, the
     * hive angered unless smoked. A closed hollow's comb is inside its bark: nothing to take.
     */
    @Override
    protected net.minecraft.world.ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            net.minecraft.world.entity.player.Player player, net.minecraft.world.InteractionHand hand, net.minecraft.world.phys.BlockHitResult hit) {
        boolean shears = stack.canPerformAction(net.neoforged.neoforge.common.ItemAbilities.SHEARS_HARVEST);
        boolean bottle = stack.is(net.minecraft.world.item.Items.GLASS_BOTTLE);
        if ((!shears && !bottle) || !com.antcolonies.savanna.bee.HiveHarvest.reachable(state)) {
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        }
        if (level instanceof net.minecraft.server.level.ServerLevel server) {
            ItemStack got = com.antcolonies.savanna.bee.HiveHarvest.take(server, pos,
                    shears ? com.antcolonies.savanna.bee.HiveHarvest.Take.COMB : com.antcolonies.savanna.bee.HiveHarvest.Take.BOTTLE, player);
            if (got == null) {
                return net.minecraft.world.ItemInteractionResult.CONSUME;
            }
            player.awardStat(net.minecraft.stats.Stats.ITEM_USED.get(stack.getItem()));
            if (shears) {
                popResource(level, pos, got);
                stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
            } else {
                player.setItemInHand(hand, net.minecraft.world.item.ItemUtils.createFilledResult(stack, player, got));
            }
        }
        return net.minecraft.world.ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    /**
     * Broken by a player (stage 5): a closed hollow's bark breaks open instead ({@code opened}, both blocks; on the
     * client too, so it never flickers away); anything else is taken away and, unless in creative, drops its comb's wax.
     */
    @Override
    public boolean onDestroyedByPlayer(BlockState state, Level level, BlockPos pos, net.minecraft.world.entity.player.Player player,
            boolean willHarvest, net.minecraft.world.level.material.FluidState fluid) {
        if (this instanceof CavityHiveBlock && !state.getValue(CavityHiveBlock.OPENED)) {
            if (level instanceof net.minecraft.server.level.ServerLevel server) {
                com.antcolonies.savanna.bee.HiveHarvest.breakInto(server, pos, state);
            }
            return false;
        }
        BlockPos top = upper(state) ? pos : pos.above();
        BlockState upperState = level.getBlockState(top);
        int wax = upperState.getBlock() instanceof HiveBlock h && upper(upperState) ? com.antcolonies.savanna.bee.HiveHarvest.wax(h, upperState) : 0;
        boolean removed = super.onDestroyedByPlayer(state, level, pos, player, willHarvest, fluid);
        if (removed && wax > 0 && !level.isClientSide && !player.isCreative()) {
            popResource(level, pos, new ItemStack(net.minecraft.world.item.Items.HONEYCOMB, wax));
        }
        return removed;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (upper(state) && twoBlocks(state)) {
            level.setBlock(pos.below(), state.setValue(HALF, DoubleBlockHalf.LOWER), Block.UPDATE_ALL);
        } else if (!upper(state)) {
            level.setBlock(pos.above(), state.setValue(HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
        }
    }

    // ---------------------------------------------------------------- putting a whole hive down

    /**
     * Puts a whole hive with its upper block at {@code upper} (the command's and the tests' way; later the hive's life):
     * a hive already there is taken away first (its lower block too), then the upper block and, if the hive needs it,
     * the lower one. Returns null when done, else why not: nothing to hang from, or a block in the way that does not
     * give way.
     */
    @Nullable
    public String put(Level level, BlockPos upper, HiveStage stage, Direction facing, HiveWall wall, boolean opened) {
        BlockState top = upperState(stage, facing, wall);
        if (top.hasProperty(CavityHiveBlock.OPENED)) {
            top = top.setValue(CavityHiveBlock.OPENED, opened);
        }
        if (!standsAt(level, upper)) {
            return "nothing above " + upper.toShortString() + " to hang a comb from (wood or rock reaching down to the block's underside, not leaves)";
        }
        boolean two = twoBlocks(top);
        for (BlockPos p : two ? new BlockPos[] {upper, upper.below()} : new BlockPos[] {upper}) {
            BlockState there = level.getBlockState(p);
            if (!(there.getBlock() instanceof HiveBlock) && !there.canBeReplaced() && !(this instanceof CavityHiveBlock)) {
                return "the block at " + p.toShortString() + " (" + there.getBlock().getName().getString() + ") is in the way";
            }
        }
        take(level, upper);
        BlockState bottom = top.setValue(HALF, DoubleBlockHalf.LOWER);
        if (this instanceof CavityHiveBlock) {
            level.setBlock(upper.below(), bottom, Block.UPDATE_ALL);   // the lower first: the upper sits on it
            level.setBlock(upper, top, Block.UPDATE_ALL);
        } else {
            level.setBlock(upper, top, Block.UPDATE_ALL);              // the upper first: the lower hangs from it
            if (two) {
                level.setBlock(upper.below(), bottom, Block.UPDATE_ALL);
            }
        }
        return null;
    }

    /** Takes away the hive (any kind) whose upper block is at {@code upper}, both halves, with no drops. */
    public static void take(Level level, BlockPos upper) {
        BlockState below = level.getBlockState(upper.below());
        if (below.getBlock() instanceof HiveBlock && !upper(below)) {
            level.setBlock(upper.below(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
        }
        if (level.getBlockState(upper).getBlock() instanceof HiveBlock) {
            level.setBlock(upper, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
        }
    }
}

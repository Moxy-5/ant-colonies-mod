package com.antcolonies.savanna.bee;

import javax.annotation.Nullable;

import com.antcolonies.savanna.block.hive.CavityHiveBlock;
import com.antcolonies.savanna.block.hive.HiveBlock;
import com.antcolonies.savanna.block.hive.HiveStage;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;

/**
 * Taking from a wild hive (the bees' plan {@code docs/plans/honey-bees-game.md}, stage 5, parts C, D and F; fun first,
 * every number my pick). Minecraft's own items, so every recipe players know works: shears cut comb ({@link #COMB} of
 * Minecraft's honeycomb for {@link #CUT_KG} of the hive's honey, as its own beehive gives 3), an empty bottle takes
 * honey (a honey bottle for {@link #BOTTLE_KG}). Both come out of the hive book's store, so it goes down; each take is
 * counted on the hive's page ({@link Hive#cuts}) for stage 6. Unsmoked ({@link HiveSmoke}), the take still comes and the
 * hive erupts at the taker (stage 4). The comb must be reachable: a hanging comb's, or an opened hollow's (a closed
 * hollow's is inside its bark). An empty or raided hive (no page) is only old wax: shears take all of it.
 */
public final class HiveHarvest {
    /** Honeycomb a cut gives, and what a cut and a bottle take from the store (kg). */
    public static final int COMB = 3;
    public static final double CUT_KG = 1.0, BOTTLE_KG = 0.5;
    /** Honeycomb a block of comb gives when the hive is broken or its old comb cut down. */
    public static final int WAX_A_BLOCK = 3;

    public enum Take {
        COMB, BOTTLE
    }

    private HiveHarvest() {
    }

    /** Whether the comb of the hive in this state (either half) can be reached to cut: a hanging comb, an opened hollow. */
    public static boolean reachable(BlockState state) {
        return !(state.getBlock() instanceof CavityHiveBlock) || state.getValue(CavityHiveBlock.OPENED);
    }

    /** The upper block of the hive at {@code pos} (either half). */
    static BlockPos upperOf(BlockState state, BlockPos pos) {
        return HiveBlock.upper(state) ? pos : pos.above();
    }

    /**
     * {@code by} takes from the hive at {@code pos} (either half): comb with shears or honey with a bottle. Returns what
     * it gave (honeycomb or a honey bottle; for a bottle, handed to the player by the caller), or null when nothing comes
     * (the comb out of reach, too little honey, a bottle at dry old wax). {@code by} null or a spectator: taken with no
     * anger (the command's film camera).
     */
    @Nullable
    public static ItemStack take(ServerLevel level, BlockPos pos, Take take, @Nullable Player by) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof HiveBlock hive) || !reachable(state)) {
            return null;
        }
        BlockPos upper = upperOf(state, pos);
        BlockState top = level.getBlockState(upper);
        HiveBook book = HiveBook.get(level);
        Hive h = book.at(upper);
        if (h == null) {
            // old wax only (empty or raided): shears take all of it, a bottle gets nothing
            HiveStage stage = hive.stage(top);
            if (take != Take.COMB || stage == HiveStage.STAGE_0) {
                return null;
            }
            int blocks = hive.twoBlocks(top) ? 2 : 1;
            cutDown(level, upper, top, hive);
            sound(level, pos, take);
            return new ItemStack(Items.HONEYCOMB, WAX_A_BLOCK * blocks);
        }
        double kg = take == Take.COMB ? CUT_KG : BOTTLE_KG;
        if (h.honey < kg) {
            return null;
        }
        h.honey -= kg;
        h.cuts++;
        h.robbed++;              // (stage 6: robbed too often it leaves)
        h.lastCut = HiveBook.clock(level, upper);
        book.setDirty();
        sound(level, pos, take);
        drip(level, pos);
        if (by != null) {
            level.gameEvent(by, take == Take.COMB ? GameEvent.SHEAR : GameEvent.FLUID_PICKUP, pos);
            if (!HiveSmoke.smoked(level, upper)) {
                HiveDefence.provoke(level, upper, by, false);
            }
        }
        return take == Take.COMB ? new ItemStack(Items.HONEYCOMB, COMB) : new ItemStack(Items.HONEY_BOTTLE);
    }

    /**
     * A closed hollow broken into ({@code CavityHiveBlock}): both blocks opened in place, counted as a take on its page.
     * (Its anger came with the break itself, stage 4, unless it is smoked.)
     */
    public static void breakInto(ServerLevel level, BlockPos pos, BlockState state) {
        BlockPos upper = upperOf(state, pos);
        BlockState top = level.getBlockState(upper);
        if (!(top.getBlock() instanceof CavityHiveBlock hive)) {
            return;
        }
        level.levelEvent(2001, pos, Block.getId(state));
        BlockState opened = top.setValue(CavityHiveBlock.OPENED, true);
        level.setBlock(upper.below(), opened.setValue(HiveBlock.HALF, DoubleBlockHalf.LOWER), Block.UPDATE_ALL);
        level.setBlock(upper, opened, Block.UPDATE_ALL);
        HiveBook book = HiveBook.get(level);
        Hive h = book.at(upper);
        if (h != null) {
            h.cuts++;
            h.robbed++;              // (stage 6: robbed too often it leaves)
            h.lastCut = HiveBook.clock(level, upper);
            book.setDirty();
        }
    }

    /** The honeycomb a hive broken and taken away drops: its comb's wax, {@link #WAX_A_BLOCK} a block (a cluster none). */
    public static int wax(HiveBlock hive, BlockState upper) {
        if (hive.stage(upper) == HiveStage.STAGE_0) {
            return 0;
        }
        return WAX_A_BLOCK * (hive.twoBlocks(upper) ? 2 : 1);
    }

    /**
     * Old comb cut down whole: a hanging comb taken away; a hollow's two blocks filled with the trunk's own wood (the
     * block above or below it that is not a hive), else air.
     */
    static void cutDown(ServerLevel level, BlockPos upper, BlockState top, HiveBlock hive) {
        if (!(hive instanceof CavityHiveBlock)) {
            HiveBlock.take(level, upper);
            return;
        }
        BlockState wood = level.getBlockState(upper.above());
        if (wood.isAir() || wood.getBlock() instanceof HiveBlock || !wood.isCollisionShapeFullBlock(level, upper.above())) {
            wood = level.getBlockState(upper.below(2));
        }
        if (wood.isAir() || wood.getBlock() instanceof HiveBlock || !wood.isCollisionShapeFullBlock(level, upper.below(2))) {
            wood = Blocks.AIR.defaultBlockState();
        }
        HiveBlock.take(level, upper);
        level.setBlock(upper.below(), wood, Block.UPDATE_ALL);
        level.setBlock(upper, wood, Block.UPDATE_ALL);
    }

    private static void sound(ServerLevel level, BlockPos pos, Take take) {
        level.playSound(null, pos, take == Take.COMB ? SoundEvents.BEEHIVE_SHEAR : SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 1.0F, 1.0F);
    }

    /** Honey dripping off the cut comb. */
    private static void drip(ServerLevel level, BlockPos pos) {
        Vec3 at = Vec3.atCenterOf(pos);
        level.sendParticles(ParticleTypes.DRIPPING_HONEY, at.x, at.y - 0.2, at.z, 8, 0.25, 0.3, 0.25, 0.0);
        level.sendParticles(ParticleTypes.FALLING_HONEY, at.x, at.y - 0.4, at.z, 4, 0.2, 0.1, 0.2, 0.0);
    }
}

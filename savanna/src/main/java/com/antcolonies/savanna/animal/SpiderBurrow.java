package com.antcolonies.savanna.animal;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.savanna.block.burrow.BurrowAirBlock;
import com.antcolonies.savanna.block.burrow.SpiderBurrowShaftBlock;
import com.antcolonies.savanna.registry.BurrowBlocks;
import com.antcolonies.savanna.registry.SpiderBurrowBlocks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/**
 * The king baboon spider's burrow (the hunt plan's part A1, {@code docs/plans/spider-hunt.md}; the look the user approved
 * on its page, 2026-12-03): a shaft 2 blocks down from a mouth in the grass layer, a chamber a block big off the shaft's
 * foot, silk threads on the 8 blocks round the mouth and the invisible guard over its opening (two blocks tall: Minecraft's
 * route planning takes a "blocked" block for ground to stand on, so a guard one block tall had a cricket plan to hop
 * onto it and drop through the hole; nothing walking jumps two). Laid whole
 * ({@link #lay}); a broken mouth or shaft ends it ({@link #end}): the chamber's shadow air turns to plain air (as the
 * warthogs'). The spider's own life in it (its places in the burrow and its moves between them) is part A2.
 */
public final class SpiderBurrow {
    private SpiderBurrow() {
    }

    /** A burrow's place: its mouth (the grass layer's block with the opening) and its chamber's way off the shaft's foot. */
    public record Site(BlockPos mouth, Direction chamber) {
        /** The burrow whose mouth is under the feet at {@code feet}. */
        public static Site under(BlockPos feet, Direction chamber) {
            return new Site(feet.below().immutable(), chamber);
        }

        public BlockPos shaft() {
            return mouth.below();
        }

        public BlockPos room() {
            return shaft().relative(chamber);
        }

        /** The guard's place, over the opening (the ground's top, where a walker's feet are). */
        public BlockPos guardAt() {
            return mouth.above();
        }

        /** The guard's top block, over its first. */
        public BlockPos guardTop() {
            return mouth.above(2);
        }
    }

    /** Why a burrow cannot be laid here (null: it can): its blocks must be whole ground, the chamber closed round. */
    @Nullable
    public static String unfit(BlockGetter level, Site site) {
        if (!clearable(level, site.guardAt()) || !clearable(level, site.guardTop())) {
            return "something stands on the mouth's place";
        }
        BlockPos room = site.room();
        BlockPos[] ground = {site.mouth(), site.shaft(), site.shaft().below(), room, room.above(), room.below(),
                room.relative(site.chamber()), room.relative(site.chamber().getClockWise()),
                room.relative(site.chamber().getCounterClockWise())};
        for (BlockPos p : ground) {
            BlockState s = level.getBlockState(p);
            if (!s.isCollisionShapeFullBlock(level, p) || !s.getFluidState().isEmpty()) {
                return "the ground at " + p.toShortString() + " is not solid (" + s.getBlock().getName().getString() + ")";
            }
        }
        return null;
    }

    /** Whether the place can be cleared for the guard or the silk: air, or a plant or anything else that gives way. */
    private static boolean clearable(BlockGetter level, BlockPos p) {
        BlockState s = level.getBlockState(p);
        return s.isAir() || s.canBeReplaced() && s.getFluidState().isEmpty();
    }

    /**
     * Lays the whole burrow (with {@code flags}: {@link Block#UPDATE_CLIENTS} is world making's way, no neighbour
     * updates). The plants on the mouth and round it are taken away first (so none drops or floats); the silk goes on
     * every block round the mouth with ground under it and nothing in the way.
     */
    public static void lay(LevelAccessor level, Site site, int flags) {
        clear(level, site.guardAt(), flags);
        clear(level, site.guardTop(), flags);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (dx != 0 || dz != 0) {
                    clear(level, site.guardAt().offset(dx, 0, dz), flags);
                }
            }
        }
        level.setBlock(site.shaft(), SpiderBurrowBlocks.SPIDER_BURROW_SHAFT.get().defaultBlockState()
                .setValue(SpiderBurrowShaftBlock.FACING, site.chamber()), flags);
        BurrowAirBlock air = BurrowBlocks.BURROW_AIR.get();
        level.setBlock(site.room(), air.trimmed(air.defaultBlockState(), level, site.room()), flags);
        level.setBlock(site.mouth(), SpiderBurrowBlocks.SPIDER_BURROW_MOUTH.get().defaultBlockState(), flags);
        level.setBlock(site.guardAt(), SpiderBurrowBlocks.SPIDER_BURROW_GUARD.get().defaultBlockState(), flags);
        level.setBlock(site.guardTop(), SpiderBurrowBlocks.SPIDER_BURROW_GUARD.get().defaultBlockState(), flags);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) {
                    continue;
                }
                BlockPos p = site.guardAt().offset(dx, 0, dz);
                BlockState silk = SpiderBurrowBlocks.SPIDER_SILK.get().round(dx, dz);
                if (level.getBlockState(p).isAir() && silk.canSurvive(level, p)) {
                    level.setBlock(p, silk, flags);
                }
            }
        }
    }

    /** Takes away a plant (both halves of a tall one) or anything else that gives way, so none drops or floats. */
    private static void clear(LevelAccessor level, BlockPos p, int flags) {
        BlockState s = level.getBlockState(p);
        if (s.isAir() || !clearable(level, p)) {
            return;
        }
        if (s.getBlock() instanceof DoublePlantBlock && s.getValue(DoublePlantBlock.HALF) == DoubleBlockHalf.LOWER
                && level.getBlockState(p.above()).is(s.getBlock())) {
            level.setBlock(p.above(), Blocks.AIR.defaultBlockState(), flags);
        }
        level.setBlock(p, Blocks.AIR.defaultBlockState(), flags);
    }

    /**
     * Whether the burrow stands whole: its mouth, its shaft open the chamber's way and the chamber. Not its guard, which
     * gives way to whatever is put over the hole and comes back after it ({@link #covered}; R16-2: a torch set over the
     * hole for a second once cost the spider its burrow for good).
     */
    public static boolean whole(BlockGetter level, Site site) {
        BlockState shaft = level.getBlockState(site.shaft());
        return level.getBlockState(site.mouth()).is(SpiderBurrowBlocks.SPIDER_BURROW_MOUTH.get())
                && shaft.is(SpiderBurrowBlocks.SPIDER_BURROW_SHAFT.get()) && shaft.getValue(SpiderBurrowShaftBlock.FACING) == site.chamber()
                && level.getBlockState(site.room()).is(BurrowBlocks.BURROW_AIR.get());
    }

    /** Whether something stands (or flows) over the hole, where its guard should be. */
    public static boolean covered(BlockGetter level, Site site) {
        BlockState s = level.getBlockState(site.guardAt());
        return !s.isAir() && !s.is(SpiderBurrowBlocks.SPIDER_BURROW_GUARD.get());
    }

    /**
     * Puts the guard back over a mouth where its air is empty, both blocks of it (the mouth's own call as it is placed or
     * the air over it changes, and the guard's as the air over it changes).
     */
    public static void guard(Level level, BlockPos mouth) {
        if (level.isClientSide) {
            return;
        }
        BlockState guard = SpiderBurrowBlocks.SPIDER_BURROW_GUARD.get().defaultBlockState();
        if (level.getBlockState(mouth.above()).isAir()) {
            level.setBlock(mouth.above(), guard, Block.UPDATE_ALL);
        }
        if (level.getBlockState(mouth.above()).is(guard.getBlock()) && level.getBlockState(mouth.above(2)).isAir()) {
            level.setBlock(mouth.above(2), guard, Block.UPDATE_ALL);
        }
    }

    /** The mouth broken: the burrow ends, its chamber turned to plain air and the guard gone. */
    public static void end(Level level, BlockPos mouth) {
        if (level.isClientSide) {
            return;
        }
        BlockState shaft = level.getBlockState(mouth.below());
        if (shaft.is(SpiderBurrowBlocks.SPIDER_BURROW_SHAFT.get())) {
            endFromShaft(level, mouth.below(), shaft.getValue(SpiderBurrowShaftBlock.FACING));
        }
        for (int up = 2; up >= 1; up--) {
            if (level.getBlockState(mouth.above(up)).is(SpiderBurrowBlocks.SPIDER_BURROW_GUARD.get())) {
                level.setBlock(mouth.above(up), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
    }

    /** The shaft broken (or the mouth over it): the chamber off its foot turned to plain air. */
    public static void endFromShaft(Level level, BlockPos shaft, Direction chamber) {
        if (level.isClientSide) {
            return;
        }
        BlockPos room = shaft.relative(chamber);
        if (level.getBlockState(room).is(BurrowBlocks.BURROW_AIR.get())) {
            level.setBlock(room, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
    }
}

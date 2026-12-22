package com.antcolonies.savanna.animal;

import com.antcolonies.savanna.block.ground.Turf;
import com.antcolonies.savanna.block.burrow.BurrowAirBlock;
import com.antcolonies.savanna.block.burrow.SpiderBurrowShaftBlock;
import com.antcolonies.savanna.block.burrow.SpiderDigBlock;
import com.antcolonies.savanna.block.burrow.SpiderDigBlock.Cut;
import com.antcolonies.savanna.block.burrow.SpiderSilkBlock;
import com.antcolonies.savanna.block.burrow.SpiderSpoilBlock;
import com.antcolonies.savanna.registry.BurrowBlocks;
import com.antcolonies.savanna.registry.SpiderBurrowBlocks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/**
 * A king baboon spider's burrow being dug (the dig plan's step 4, {@code docs/plans/spider-dig.md}): the blocks each of its
 * 16 stages leaves, as the page drew them and the clips were made against ({@code tools/spider_dig_clips.py},
 * {@code dug_solid}). The blocks are the dig's memory: its stage is read back from them ({@link #stage}).
 * <ul>
 * <li>0: the spot, plain ground (its tuft still on it).</li>
 * <li>1 to 4 (the trips that dig the mouth): the mouth's grass block dug 4, 8, 12 pixels and through
 * ({@code spider_dig[cut=top_grass]}); the guard over it from the first.</li>
 * <li>5 to 8: the shaft's earth under it the same ({@code cut=top}).</li>
 * <li>9: the shaft's side opened into the chamber: the finished shaft ({@code spider_burrow_shaft}).</li>
 * <li>10 to 12: the chamber's earth dug in from the shaft 4, 8, 12 pixels ({@code cut=side}).</li>
 * <li>13: the chamber hollowed: the warthogs' shadow air. 14: the mouth lined (the finished mouth). 15: the threads round
 * it: exactly the burrow {@link SpiderBurrow#lay} lays (read back as any thread round the mouth).</li>
 * </ul>
 * Each trip flicks a ball of soil out: they lie 2 blocks from the hole on the side away from the chamber, filling 3
 * blocks in turn (the middle, then the one clockwise of the chamber's way from it, then the other), at most 5 a block.
 */
public final class SpiderDig {
    /** The trips (one ball of soil each). */
    public static final int TRIPS = 13;
    /** The stage at which the mouth is lined, and the last (the threads laid). */
    public static final int LINED = 14, DONE = 15;
    /**
     * The 3 blocks of spoil in the order they fill (across the chamber's way: 0 the middle, then 1 its clockwise side, then
     * -1): the order the flicks throw them, straight, right, left (the clips' land marks, checked by
     * {@code SpiderDigTests}; part A had the two sides the other way round, 2026-12-05).
     */
    private static final int[] SPOIL_ORDER = {0, 1, -1};

    /** True while the dig's own blocks are being changed, so a block changing is not taken for a dig spoiled. */
    private static boolean quiet;

    private SpiderDig() {
    }

    private static SpiderDigBlock dig() {
        return SpiderBurrowBlocks.SPIDER_DIG.get();
    }

    /** Whether a block is one of a dig's or a burrow's (a dig going on changes into them; nothing else spoils it). */
    public static boolean partOfADig(BlockState s) {
        return s.is(SpiderBurrowBlocks.SPIDER_DIG.get()) || s.is(SpiderBurrowBlocks.SPIDER_BURROW_MOUTH.get())
                || s.is(SpiderBurrowBlocks.SPIDER_BURROW_SHAFT.get()) || s.is(BurrowBlocks.BURROW_AIR.get());
    }

    /** Whether the mouth's place holds a dig's mouth (dug from its top, not yet lined). */
    public static boolean digMouth(BlockState s) {
        return s.is(SpiderBurrowBlocks.SPIDER_DIG.get()) && s.getValue(SpiderDigBlock.CUT) == Cut.TOP_GRASS;
    }

    /** The mouth's block at a stage. */
    public static BlockState mouthAt(int stage) {
        if (stage <= 0) {
            return Blocks.GRASS_BLOCK.defaultBlockState();
        }
        return stage < LINED ? dig().at(Cut.TOP_GRASS, Math.min(stage, 4), Direction.WEST)
                : SpiderBurrowBlocks.SPIDER_BURROW_MOUTH.get().defaultBlockState();
    }

    /** The shaft's block at a stage. */
    public static BlockState shaftAt(int stage, Direction chamber) {
        if (stage <= 4) {
            return Blocks.DIRT.defaultBlockState();
        }
        return stage <= 8 ? dig().at(Cut.TOP, stage - 4, Direction.WEST)
                : SpiderBurrowBlocks.SPIDER_BURROW_SHAFT.get().defaultBlockState().setValue(SpiderBurrowShaftBlock.FACING, chamber);
    }

    /** The chamber's block at a stage (shadow air trimmed to its place once hollowed). */
    public static BlockState roomAt(int stage, Direction chamber, BlockGetter level, BlockPos room) {
        if (stage <= 9) {
            return Blocks.DIRT.defaultBlockState();
        }
        if (stage <= 12) {
            return dig().at(Cut.SIDE, stage - 9, chamber.getOpposite());
        }
        BurrowAirBlock air = BurrowBlocks.BURROW_AIR.get();
        return air.trimmed(air.defaultBlockState(), level, room);
    }

    /** The stage a dig stands at, read from its blocks (0 when its mouth's place is plain ground or anything else). */
    public static int stage(LevelReader level, SpiderBurrow.Site site) {
        BlockState m = level.getBlockState(site.mouth());
        if (m.is(SpiderBurrowBlocks.SPIDER_BURROW_MOUTH.get())) {
            return threadsLaid(level, site) ? DONE : LINED;
        }
        if (!digMouth(m)) {
            return 0;
        }
        int d = m.getValue(SpiderDigBlock.DEPTH);
        if (d < 4) {
            return d;
        }
        BlockState s = level.getBlockState(site.shaft());
        if (s.is(dig()) && s.getValue(SpiderDigBlock.CUT) == Cut.TOP) {
            return 4 + s.getValue(SpiderDigBlock.DEPTH);
        }
        if (!s.is(SpiderBurrowBlocks.SPIDER_BURROW_SHAFT.get()) || s.getValue(SpiderBurrowShaftBlock.FACING) != site.chamber()) {
            return 4;
        }
        BlockState r = level.getBlockState(site.room());
        if (r.is(dig()) && r.getValue(SpiderDigBlock.CUT) == Cut.SIDE && r.getValue(SpiderDigBlock.FACING) == site.chamber().getOpposite()) {
            return Math.min(12, 9 + r.getValue(SpiderDigBlock.DEPTH));
        }
        return r.is(BurrowBlocks.BURROW_AIR.get()) ? 13 : 9;
    }

    /**
     * Whether any thread lies round the mouth (the finished dig; a lined mouth with none is stage 14, as is a burrow whose
     * threads were all broken: ready for its threads again).
     */
    private static boolean threadsLaid(BlockGetter level, SpiderBurrow.Site site) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if ((dx != 0 || dz != 0) && level.getBlockState(site.guardAt().offset(dx, 0, dz)).getBlock() instanceof SpiderSilkBlock) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Where ball {@code n} (1 to 13) of a dig lands: 2 blocks from the hole away from the chamber, 3 blocks in turn. */
    public static BlockPos spoilAt(SpiderBurrow.Site site, int n) {
        return spoilBlock(site, (n - 1) % 3);
    }

    /** The spoil's block {@code i} (0 the middle, 1 and 2 either side: the order they fill). */
    public static BlockPos spoilBlock(SpiderBurrow.Site site, int i) {
        return site.guardAt().relative(site.chamber().getOpposite(), 2).relative(site.chamber().getClockWise(), SPOIL_ORDER[i]);
    }

    /** How many of {@code total} balls lie on the spoil's block {@code i}. */
    public static int ballsOn(int total, int i) {
        return Math.min(5, total / 3 + (total % 3 > i ? 1 : 0));
    }

    /**
     * Lays a dig at a stage (with {@code flags}; {@link Block#UPDATE_CLIENTS} is world making's way): its three blocks, the
     * guard from the first trip, the balls of soil its trips have flicked out, and from stage 15 the whole burrow
     * {@link SpiderBurrow#lay} lays. The plants on its mouth and on the spoil's blocks are taken away first.
     */
    public static void lay(LevelAccessor level, SpiderBurrow.Site site, int stage, int flags) {
        boolean was = quiet;
        quiet = true;
        try {
            stage = Math.max(0, Math.min(DONE, stage));
            if (stage >= DONE) {
                SpiderBurrow.lay(level, site, flags);
            } else {
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        BlockPos p = site.guardAt().offset(dx, 0, dz);
                        if ((dx != 0 || dz != 0) && level.getBlockState(p).getBlock() instanceof SpiderSilkBlock) {
                            level.setBlock(p, Blocks.AIR.defaultBlockState(), flags);
                        }
                    }
                }
                blocks(level, site, stage, flags);
            }
            int balls = Math.min(stage, TRIPS);
            SpiderSpoilBlock spoil = SpiderBurrowBlocks.SPIDER_SPOIL.get();
            for (int i = 0; i < 3; i++) {
                BlockPos p = spoilBlock(site, i);
                int n = ballsOn(balls, i);
                if (n > 0) {
                    clear(level, p, flags);
                    BlockState there = level.getBlockState(p);
                    if ((there.isAir() || there.is(spoil)) && spoil.with(n).canSurvive(level, p)) {
                        level.setBlock(p, spoil.with(n), flags);
                    }
                } else if (level.getBlockState(p).is(spoil)) {
                    level.setBlock(p, Blocks.AIR.defaultBlockState(), flags);
                }
            }
        } finally {
            quiet = was;
        }
    }

    /** The dig's own blocks at a stage below {@link #DONE}: the guard from the first trip, the mouth, the shaft, the chamber. */
    private static void blocks(LevelAccessor level, SpiderBurrow.Site site, int stage, int flags) {
        if (stage >= 1) {
            clear(level, site.guardAt(), flags);
            clear(level, site.guardTop(), flags);
        } else {
            for (BlockPos g : new BlockPos[] {site.guardTop(), site.guardAt()}) {
                if (level.getBlockState(g).is(SpiderBurrowBlocks.SPIDER_BURROW_GUARD.get())) {
                    level.setBlock(g, Blocks.AIR.defaultBlockState(), flags);
                }
            }
        }
        // the mouth first: a finished mouth replaced ends its burrow (its chamber's air and the guard), so the shaft and
        // chamber are laid after it
        level.setBlock(site.mouth(), stage <= 0 ? Turf.of(level, site.mouth()) : mouthAt(stage), flags);
        level.setBlock(site.shaft(), shaftAt(stage, site.chamber()), flags);
        level.setBlock(site.room(), roomAt(stage, site.chamber(), level, site.room()), flags);
        if (stage >= 1) {
            BlockState guard = SpiderBurrowBlocks.SPIDER_BURROW_GUARD.get().defaultBlockState();
            level.setBlock(site.guardAt(), guard, flags);
            level.setBlock(site.guardTop(), guard, flags);
        }
    }

    /**
     * The spider's dig moves on to a stage (part B: its take mark, the floor a quarter block down; its lining mark, the
     * mouth lined): the mouth, shaft, chamber and guard as {@link #lay} leaves them at that stage, the balls of soil and
     * the threads left as they are (each comes with its own move: {@link #addBall}, {@link #thread}).
     */
    public static void step(Level level, SpiderBurrow.Site site, int stage) {
        boolean was = quiet;
        quiet = true;
        try {
            blocks(level, site, Math.max(0, Math.min(LINED, stage)), Block.UPDATE_ALL);
        } finally {
            quiet = was;
        }
    }

    /**
     * A thread laid on a block round the mouth (part B: a {@code thread} mark of {@code lay_threads}): its silk turned to
     * face the mouth, a plant there giving way, as {@link SpiderBurrow#lay} lays them; nothing on a block not round the
     * mouth, with no ground, or with something solid on it. True when the silk lies there now.
     */
    public static boolean thread(Level level, SpiderBurrow.Site site, BlockPos p) {
        BlockPos g = site.guardAt();
        int dx = p.getX() - g.getX(), dz = p.getZ() - g.getZ();
        if (p.getY() != g.getY() || Math.abs(dx) > 1 || Math.abs(dz) > 1 || dx == 0 && dz == 0) {
            return false;
        }
        BlockState silk = SpiderBurrowBlocks.SPIDER_SILK.get().round(dx, dz);
        if (level.getBlockState(p).is(silk.getBlock())) {
            return true;
        }
        boolean was = quiet;
        quiet = true;
        try {
            clear(level, p, Block.UPDATE_ALL);
            if (level.getBlockState(p).isAir() && silk.canSurvive(level, p)) {
                level.setBlock(p, silk, Block.UPDATE_ALL);
                return true;
            }
            return false;
        } finally {
            quiet = was;
        }
    }

    /** A ball of soil lands on a spoil block: one more there (a plant there is buried; on no ground it is lost). */
    public static void addBall(Level level, BlockPos p) {
        SpiderSpoilBlock spoil = SpiderBurrowBlocks.SPIDER_SPOIL.get();
        BlockState s = level.getBlockState(p);
        if (s.is(spoil)) {
            level.setBlock(p, spoil.with(s.getValue(SpiderSpoilBlock.BALLS) + 1), Block.UPDATE_ALL);
            return;
        }
        clear(level, p, Block.UPDATE_ALL);
        if (level.getBlockState(p).isAir() && spoil.with(1).canSurvive(level, p)) {
            level.setBlock(p, spoil.with(1), Block.UPDATE_ALL);
        }
    }

    /** Takes away a plant (both halves of a tall one) or anything else that gives way, as the burrow's laying does. */
    private static void clear(LevelAccessor level, BlockPos p, int flags) {
        BlockState s = level.getBlockState(p);
        if (s.isAir() || !s.canBeReplaced() || !s.getFluidState().isEmpty() || s.is(SpiderBurrowBlocks.SPIDER_SPOIL.get())) {
            return;
        }
        if (s.getBlock() instanceof DoublePlantBlock && s.getValue(DoublePlantBlock.HALF) == DoubleBlockHalf.LOWER
                && level.getBlockState(p.above()).is(s.getBlock())) {
            level.setBlock(p.above(), Blocks.AIR.defaultBlockState(), flags);
        }
        level.setBlock(p, Blocks.AIR.defaultBlockState(), flags);
    }

    /**
     * A block of a dig broken or replaced by something not the dig's (the plan's "a dig spoiled"): the rest of its dug
     * blocks go back to the ground they were at once (grass on top, dirt below), no half-dug hole left, and the guard
     * goes. The block broken stays as its breaker left it.
     */
    public static void spoiled(Level level, BlockPos pos, BlockState was) {
        if (quiet || level.isClientSide) {
            return;
        }
        BlockPos mouth;
        if (was.is(SpiderBurrowBlocks.SPIDER_DIG.get())) {
            mouth = switch (was.getValue(SpiderDigBlock.CUT)) {
                case TOP_GRASS -> pos;
                case TOP -> pos.above();
                case SIDE -> pos.relative(was.getValue(SpiderDigBlock.FACING)).above();
            };
        } else {
            mouth = pos.above();                     // the finished shaft under a dig's mouth
        }
        quiet = true;
        try {
            // from the bottom up: a finished shaft taken away would turn its chamber's shadow air to plain air
            BlockPos shaft = mouth.below();
            for (Direction d : Direction.Plane.HORIZONTAL) {
                BlockPos room = shaft.relative(d);
                BlockState r = level.getBlockState(room);
                boolean dug = r.is(SpiderBurrowBlocks.SPIDER_DIG.get()) && r.getValue(SpiderDigBlock.CUT) == Cut.SIDE
                        && r.getValue(SpiderDigBlock.FACING) == d.getOpposite();
                if (dug || r.is(BurrowBlocks.BURROW_AIR.get())) {
                    level.setBlock(room, Blocks.DIRT.defaultBlockState(), Block.UPDATE_ALL);
                }
            }
            BlockState s = level.getBlockState(shaft);
            if (s.is(SpiderBurrowBlocks.SPIDER_DIG.get()) || s.is(SpiderBurrowBlocks.SPIDER_BURROW_SHAFT.get())) {
                level.setBlock(shaft, Blocks.DIRT.defaultBlockState(), Block.UPDATE_ALL);
            }
            if (digMouth(level.getBlockState(mouth))) {
                level.setBlock(mouth, Turf.of(level, mouth), Block.UPDATE_ALL);
            }
            for (int up = 2; up >= 1; up--) {
                if (level.getBlockState(mouth.above(up)).is(SpiderBurrowBlocks.SPIDER_BURROW_GUARD.get())) {
                    level.setBlock(mouth.above(up), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                }
            }
        } finally {
            quiet = false;
        }
    }
}

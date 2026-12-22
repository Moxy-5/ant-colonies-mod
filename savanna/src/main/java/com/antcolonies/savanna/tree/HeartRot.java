package com.antcolonies.savanna.tree;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import com.antcolonies.savanna.block.BracketFungusBlock;
import com.antcolonies.savanna.registry.TreeBlocks;
import com.antcolonies.savanna.worldgen.TreePlacer;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Dead wood for the raids, part 4 (docs/plans/dead-wood-for-raids.md): heart rot, trees rotting from the inside. Real: a
 * trunk's core (heartwood) is already dead wood; heart rot fungi (<i>Ganoderma</i>, <i>Phellinus</i>) get in through
 * wounds (a broken limb, a fire scar, a lightning scar, termite galleries) and eat the core while the tree stays green.
 * Shelf fungi on the bark show it is far along; a hollow tree lives on, weaker, shedding limbs, until it dies young or
 * a storm brings it down. So a tree with fire, lightning and termites round it dies young, an untouched one grows old.
 * <ol>
 * <li><b>Infection</b> ({@link Forest.Tree#rotFrom}, the day it got in): a chance from each wound: a shed limb, a fire on
 * the trunk it lived through, a lightning strike it lived through, termites in it (each day), old age (each day).</li>
 * <li><b>Hidden rot</b> (from day 0): only the wound shows, a sunken scar low on the trunk beaded with gum
 * ({@link RotMarks.Mark#WOUND}); the tree ages half again as fast.</li>
 * <li><b>Brackets</b> (from {@link #BRACKETS_FROM}): shelf fungi on the trunk's bark, growing from a white knob to an old
 * spore-dusted hoof ({@link BracketFungusBlock#AGE}), dusting the bark under them; it ages twice as fast.</li>
 * <li><b>Hollow core</b> (from {@link #HOLLOW_FROM}): the trunk is a shell up to the fork round a core of rotten wood and
 * air, open through one limb hole ({@code TreeShapes.hollowOut}); more brackets; fire and lightning kill it as surely as
 * a termite-hollowed tree; it sheds limbs twice as often, and a thunderstorm may kill it outright.</li>
 * <li><b>The end:</b> its own dead stages (step 5): withering, the snag, the fall, the hollow log.</li>
 * </ol>
 * Baobabs are left out: they hollow with age on their own (already in their shapes). The new acacias rot as today's
 * trees (the remake's step 7) but with no hollow drawn (their hollows are off, the user's call 2026-12-01): a core
 * rotted as long ({@link Stage#HOLLOW}) weakens the tree and ends it as pulp the same, but its shape stays whole and
 * it never snaps at the hollow. All numbers my picks.
 */
public final class HeartRot {
    /** {@link Forest.Tree#rotFrom}: no heart rot. */
    public static final long NONE = Long.MIN_VALUE;
    /** Days after the rot gets in that the brackets show, and the core is hollow (my picks: "a few days" each). */
    public static final double BRACKETS_FROM = 6, HOLLOW_FROM = 16;
    /** The chance each wound lets the rot in (my picks): a shed limb, a fire lived through, a lightning strike lived through. */
    static final double SHED_CHANCE = 1 / 80.0, FIRE_CHANCE = 0.5, LIGHTNING_CHANCE = 0.75;
    /** The chance a day: termites in the tree (they carry it in), and an ancient tree (by how old, from just grown). */
    static final double TERMITE_CHANCE = 0.1, OLD_AGE_CHANCE = 0.01;
    /** How many brackets show on the bark: once they show, and once hollow. */
    static final int BRACKETS_SHOWN = 2, BRACKETS_HOLLOW = 4;
    /** Each second of a thunderstorm over a living hollow tree: the chance it is killed (my pick: about 2 minutes of thunder). */
    static final int STORM_ONE_IN = 2400;
    /**
     * Of the living grown-looking trees in new land, the share already rotting: {@code NEW_LAND_SHARE} at the end of the
     * young look, rising to {@code NEW_LAND_SHARE_OLD} at ancient (my picks, 2026-10-26; real: most old savanna acacias
     * have some heart rot, as every wound over decades may let it in).
     */
    static final double NEW_LAND_SHARE = 0.25, NEW_LAND_SHARE_OLD = 2 / 3.0;
    /**
     * A rotting tree of new land got the rot up to this many days before, so new land shows every stage: about 1 in 10 a
     * hidden wound, 1 in 6 young brackets, the rest hollow with more and older brackets the longer it has rotted (my pick,
     * 2026-10-26, from 30: the user saw too few far-gone trees).
     */
    static final double NEW_LAND_DAYS = 60;
    /** A hollow tree's brackets: {@link #BRACKETS_HOLLOW} once hollow, one more every this many days, up to {@link #BRACKETS_MOST}. */
    static final double DAYS_A_BRACKET = 8;
    static final int BRACKETS_MOST = 8;
    /**
     * A log of a tree the rot killed crumbles to pulp: from {@code CRUMBLE_AFTER} to {@code CRUMBLE_AFTER + CRUMBLE_SPREAD}
     * days after it was due down (by its dice), over {@code CRUMBLE_DAYS} days, its far end first and the stump last (my
     * picks, 2026-10-26; real: a log hollowed and softened by heart rot is broken down by termites and fungi far faster
     * than sound wood, into a heap of punk).
     */
    static final double CRUMBLE_AFTER = 2, CRUMBLE_SPREAD = 4, CRUMBLE_DAYS = 3;

    /**
     * A sound fallen log weathers away in the end, crumbling the same way: so many days after it was due down, each log
     * by its own dice (the user's call, 2026-11-26, review R7-13: logs stayed for good and piled up round a long-lived
     * base; my picks, long enough that the termites and the player get their wood first).
     */
    static final double WEATHER_DAYS = 90, WEATHER_SPREAD = 60;

    public enum Stage { NONE, HIDDEN, BRACKETS, HOLLOW }

    private HeartRot() {
    }

    /**
     * Whether a tree can get heart rot: an acacia past its young look, with a trunk thick enough to have heartwood (the
     * little ones die of other things; baobabs hollow on their own). The new acacias too since the remake's step 7, their
     * rot with no hollow drawn. Until 2026-10-26 only fully grown ones (age 1).
     */
    public static boolean canRot(Forest.Tree t) {
        return canRot(t.treeKind(), t.age);
    }

    /** {@link #canRot(Forest.Tree)} by a tree's kind and age. */
    static boolean canRot(TreeKind kind, double age) {
        return age >= TreeLife.YOUNG_END && (kind.hollowsOut() || kind.isAcaciaV2());
    }

    /** The rot's stage as the command tells it: a new acacia's rotted core is no hollow. */
    public static String stageName(Forest.Tree t, double day) {
        Stage s = stage(t, day);
        return s == Stage.HOLLOW && !t.treeKind().hollowsOut() ? "rotten core (no hollow drawn)" : s.name().toLowerCase(java.util.Locale.ROOT);
    }

    /** How far from the end of the young look (0) to ancient (1) a tree is. */
    static double maturity(double age) {
        return Math.clamp((age - TreeLife.YOUNG_END) / (TreeShapes.ANCIENT - TreeLife.YOUNG_END), 0, 1);
    }

    /** How far the rot is on this day. */
    public static Stage stage(Forest.Tree t, double day) {
        if (t.rotFrom == NONE) {
            return Stage.NONE;
        }
        double days = day - t.rotFrom;
        return days >= HOLLOW_FROM ? Stage.HOLLOW : days >= BRACKETS_FROM ? Stage.BRACKETS : Stage.HIDDEN;
    }

    /** Whether the trunk is hollow by now (its shape is the rotted one). */
    public static boolean hollow(Forest.Tree t) {
        return stage(t, t.lastDay) == Stage.HOLLOW;
    }

    /** The days of life a rotting tree uses up each day over a sound one's 1. */
    public static double extraAgeing(Forest.Tree t) {
        return switch (stage(t, t.lastDay)) {
            case NONE -> 0;
            case HIDDEN -> 0.5;
            default -> 1;
        };
    }

    /** A wound with this chance of letting the rot in, on this day. Returns whether it got in now. */
    public static boolean wound(Forest.Tree t, long day, double chance, Random dice) {
        if (t.rotFrom != NONE || !t.living() || !canRot(t) || dice.nextDouble() >= chance) {
            return false;
        }
        t.rotFrom = day;
        return true;
    }

    /** Each day a tree lives: the rot may get in with the termites or with old age. */
    static boolean daily(Forest.Tree t, long day) {
        double chance = (t.termites ? TERMITE_CHANCE : 0) + OLD_AGE_CHANCE * maturity(t.age);
        return wound(t, day, chance, TreeLife.dice(t.seed, day * 53 + 29));
    }

    /** A tree of new land, written into the book today: an old one may be rotting already. */
    public static void newLand(Forest.Tree t, long today) {
        double days = newLandRotDays(t.treeKind(), t.seed, t.age, t.living());
        if (!Double.isNaN(days)) {
            t.rotFrom = today - (long) days;
        }
    }

    /**
     * How many days a tree of new land has been rotting as it joins the book (NaN: sound), from its seed alone, so new
     * land can lay what the rot has made (the tree holes, step 2) before the book rolls it.
     */
    public static double newLandRotDays(TreeKind kind, long seed, double age, boolean living) {
        if (!living || !canRot(kind, age)) {
            return Double.NaN;
        }
        Random dice = TreeLife.dice(seed, -21);
        double share = NEW_LAND_SHARE + (NEW_LAND_SHARE_OLD - NEW_LAND_SHARE) * maturity(age);
        return dice.nextDouble() < share ? (long) (dice.nextDouble() * NEW_LAND_DAYS) : Double.NaN;
    }

    /** Whether a thunderstorm kills a living hollow tree this second. */
    static boolean stormKills(ServerLevel level, Forest.Tree t) {
        return t.living() && hollow(t) && level.isThundering() && level.getBiome(t.foot).value().hasPrecipitation()
                && level.getRandom().nextInt(STORM_ONE_IN) == 0;
    }

    /** How many brackets should be on the bark by now. */
    static int bracketsWanted(Forest.Tree t) {
        return switch (stage(t, t.lastDay)) {
            case BRACKETS -> BRACKETS_SHOWN;
            case HOLLOW -> Math.min(BRACKETS_MOST, BRACKETS_HOLLOW + (int) ((t.lastDay - t.rotFrom - HOLLOW_FROM) / DAYS_A_BRACKET));
            default -> 0;
        };
    }

    /** Days a bracket spends at each age before the next (as {@link BracketFungusBlock}'s growing, my picks). */
    static final double[] DAYS_AT_AGE = {1, 3, 10};

    /** The age of a bracket that came out {@code days} ago (a tree of new land, or one rotting while nobody was near). */
    static int ageAfter(double days) {
        int age = 0;
        double until = 0;
        while (age < DAYS_AT_AGE.length && days >= (until += DAYS_AT_AGE[age])) {
            age++;
        }
        return age;
    }

    /**
     * Puts up to {@code count} brackets on the bark of the tree standing as {@code shape}: on the outside of its lower
     * trunk (1 to 5 blocks up), in air, facing out, as old as brackets out for about {@code days} days (a few days more or
     * less each); grown ones may have tiers and dust the bark under them. Returns how many were placed.
     */
    static int placeBrackets(ServerLevel level, BlockPos foot, TreePlacer.Placed shape, int count, double days, Random dice) {
        List<BlockPos> spots = new ArrayList<>();
        List<Direction> faces = new ArrayList<>();
        for (int i = 0; i < shape.size(); i++) {
            int x = shape.xs()[i], y = shape.ys()[i], z = shape.zs()[i];
            if (y < 1 || y > 5 || x * x + z * z > 25 || !shape.states()[i].is(TreeBlocks.TREE_WOOD)) {
                continue;
            }
            for (Direction d : Direction.Plane.HORIZONTAL) {
                if (d.getStepX() * x + d.getStepZ() * z < 0) {
                    continue; // only out from the trunk's middle
                }
                BlockPos wood = foot.offset(x, y, z), at = wood.relative(d);
                if (BracketFungusBlock.holdsOn(level.getBlockState(wood)) && level.getBlockState(at).isAir()) {
                    spots.add(at);
                    faces.add(d);
                }
            }
        }
        int placed = 0;
        while (placed < count && !spots.isEmpty()) {
            int i = dice.nextInt(spots.size());
            BlockPos at = spots.remove(i);
            Direction d = faces.remove(i);
            if (level.getBlockState(at).isAir()) {
                int age = ageAfter(days + (dice.nextDouble() - 0.5) * 6);
                BlockState bracket = TreeBlocks.BRACKET_FUNGUS.get().aged(d, age, dice.nextDouble() < 1 / 3.0);
                level.setBlock(at, bracket, Block.UPDATE_ALL);
                if (age >= BracketFungusBlock.GROWN) {
                    BracketFungusBlock.dust(level, at, bracket);
                }
                placed++;
            }
        }
        return placed;
    }

    /**
     * The brackets on the bark of the tree standing as {@code shape} catch up with the clock: each grows to the age of a
     * bracket out about {@code days} days (a few days more or less each, by where it sits), never younger than it is; a
     * grown one dusts the bark under it. Brackets grow by themselves only while near a player ({@link BracketFungusBlock}'s
     * random ticks), so after the clock jumps ({@code /time add}) or the land was away they are brought up to date here.
     */
    static void ageBrackets(ServerLevel level, BlockPos foot, TreePlacer.Placed shape, double days) {
        for (int i = 0; i < shape.size(); i++) {
            int x = shape.xs()[i], y = shape.ys()[i], z = shape.zs()[i];
            if (y < 1 || y > 5 || x * x + z * z > 25 || !shape.states()[i].is(TreeBlocks.TREE_WOOD)) {
                continue;
            }
            for (Direction d : Direction.Plane.HORIZONTAL) {
                BlockPos at = foot.offset(x, y, z).relative(d);
                BlockState there = level.getBlockState(at);
                if (!there.is(TreeBlocks.BRACKET_FUNGUS.get()) || there.getValue(BracketFungusBlock.FACING) != d) {
                    continue;
                }
                int age = ageAfter(days + (new Random(at.asLong()).nextDouble() - 0.5) * 6);
                if (age > there.getValue(BracketFungusBlock.AGE)) {
                    BlockState grown = there.setValue(BracketFungusBlock.AGE, age);
                    level.setBlock(at, grown, Block.UPDATE_ALL);
                    if (age >= BracketFungusBlock.GROWN) {
                        BracketFungusBlock.dust(level, at, grown);
                    }
                }
            }
        }
    }

    /**
     * Whether a dead tree, now lying, came down snapped at its rotted hollow (its fallen shape is the snapped one); never a
     * baobab or a new acacia (no hollow drawn).
     */
    public static boolean snapped(Forest.Tree t) {
        return t.treeKind().hollowsOut() && hollow(t);
    }

    /**
     * Whether a dead tree died of the rot (the user, 2026-10-26: those end as pulp, not as a log for good): it was hollow
     * when its life ran out, or a storm broke it at the hollow.
     */
    public static boolean diedOfRot(Forest.Tree t) {
        return t.rotFrom != NONE && ("rot".equals(t.cause) || "storm".equals(t.cause));
    }

    /** The day (with its part) a rot-killed log starts crumbling. */
    static double crumbleFrom(Forest.Tree t) {
        if (!diedOfRot(t)) {
            return t.died + TreeLife.stageFrom(t.treeKind(), t.seed, TreeStage.FALLEN) + TreeLife.RAIN_WAIT + WEATHER_DAYS
                    + WEATHER_SPREAD * TreeLife.dice(t.seed, -67).nextDouble();
        }
        return t.died + TreeLife.stageFrom(t.treeKind(), t.seed, TreeStage.FALLEN) + TreeLife.RAIN_WAIT + CRUMBLE_AFTER
                + CRUMBLE_SPREAD * TreeLife.dice(t.seed, -67).nextDouble();
    }

    /**
     * The columns (x, z, the shape's top y there) of a lying tree's shape, in the order they crumble: the farthest from
     * the foot first (the thin top end goes first, the stump last).
     */
    static List<int[]> crumbleOrder(TreePlacer.Placed lying) {
        it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap top = new it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap();
        top.defaultReturnValue(Integer.MIN_VALUE);
        for (int i = 0; i < lying.size(); i++) {
            long key = BlockPos.asLong(lying.xs()[i], 0, lying.zs()[i]);
            top.put(key, Math.max(top.get(key), lying.ys()[i]));
        }
        List<int[]> columns = new ArrayList<>();
        for (var e : top.long2IntEntrySet()) {
            columns.add(new int[] {BlockPos.getX(e.getLongKey()), BlockPos.getZ(e.getLongKey()), e.getIntValue()});
        }
        columns.sort((a, b) -> Integer.compare(b[0] * b[0] + b[1] * b[1], a[0] * a[0] + a[1] * a[1]));
        return columns;
    }

    /** Whether a block is part of a dead tree that crumbles (its wood, root steps, branches, rotten core, frass and the brackets on it). */
    private static boolean crumbles(BlockState state) {
        return state.is(TreeBlocks.TREE_WOOD) || state.getBlock() instanceof com.antcolonies.savanna.block.AcaciaRootBlock
                || state.getBlock() instanceof com.antcolonies.savanna.block.TreeBranchBlock || state.is(TreeBlocks.ROTTEN_WOOD.get()) || state.is(TreeBlocks.FRASS.get()) || state.is(TreeBlocks.BRACKET_FUNGUS.get());
    }

    /** Whether a block that crumbles is this log's: what grows or lies on it, or wood its shape has in this column (eaten or not). */
    private static boolean itsOwn(BlockState there, TreePlacer.Placed laid, int[] column) {
        if (!there.is(TreeBlocks.TREE_WOOD) && !(there.getBlock() instanceof com.antcolonies.savanna.block.AcaciaRootBlock)
                || com.antcolonies.savanna.block.DeadTreeWoodBlock.isEaten(there)) {
            return true;
        }
        for (int i = 0; i < laid.size(); i++) {
            if (laid.xs()[i] == column[0] && laid.zs()[i] == column[1] && TreePlacer.same(there, laid.states()[i])) {
                return true;
            }
        }
        return false;
    }

    /**
     * One column of a rot-killed log crumbles: its wood, from the shape's top down to the ground under it (at the stump
     * never below the foot, its buried roots stay), goes, and a pulp heap lies where it lay, 2 layers for each block of
     * wood (a lone branch block only half the time). Only the log's own kinds of wood ({@code laid}, its shape as it
     * lies): a living tree or a build of logs it lies against stays (review R20-73). What lies on the log (a fallen branch, a
     * torch) is passed by and drops by its own rule (review R21-55); a root step leaves no pulp. Returns the heaps placed (0 or 1).
     */
    static int crumbleColumn(ServerLevel level, BlockPos foot, TreePlacer.Placed laid, int[] column, Random dice) {
        int x = foot.getX() + column[0], z = foot.getZ() + column[1];
        boolean stump = column[0] * column[0] + column[1] * column[1] <= 9;
        int wood = 0, lowest = Integer.MAX_VALUE;
        int under = Integer.MAX_VALUE; // (the lowest place the log has here, as it lies)
        for (int i = 0; i < laid.size(); i++) {
            if (laid.xs()[i] == column[0] && laid.zs()[i] == column[1]) {
                under = Math.min(under, foot.getY() + laid.ys()[i]);
            }
        }
        for (int y = foot.getY() + column[2] + 1; y >= foot.getY() + column[2] - 24; y--) {
            if (stump && y < foot.getY()) {
                break;
            }
            BlockPos at = new BlockPos(x, y, z);
            BlockState there = level.getBlockState(at);
            boolean wooden = crumbles(there);
            if (wooden && !itsOwn(there, laid, column)) {
                continue;
            }
            if (wooden) {
                if (!there.is(TreeBlocks.BRACKET_FUNGUS.get()) && !there.is(TreeBlocks.FRASS.get())
                        && !(there.getBlock() instanceof com.antcolonies.savanna.block.AcaciaRootBlock)) {
                    wood++;
                }
                lowest = y;
                level.setBlock(at, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            } else if (wood == 0 && there.is(com.antcolonies.savanna.registry.SavannaBlocks.MUD_CRUST.get())) {
                // The termites' mud cased over the log falls in with it.
                level.setBlock(at, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            } else if (!there.isAir() && !there.canBeReplaced() && (wood > 0 || y < under)) {
                break; // the ground under the log
            }
        }
        if (wood == 0 || wood == 1 && dice.nextBoolean()) {
            return 0;
        }
        for (int y = lowest; y > lowest - 4; y--) {
            BlockPos at = new BlockPos(x, y, z);
            if (!level.getBlockState(at).isAir() && !level.getBlockState(at).canBeReplaced()) {
                return 0;
            }
            if (level.getBlockState(at.below()).isFaceSturdy(level, at.below(), Direction.UP)) {
                level.setBlock(at, TreeBlocks.PULP_HEAP.get().withLayers(Math.min(8, wood * 2)), Block.UPDATE_ALL);
                return 1;
            }
        }
        return 0;
    }

    /**
     * A hollow tree just snapped and its top landed (lying as {@code lying}): the rotten heartwood spills out as pulp
     * heaps on the ground, 4 to 7 round the stump's foot (2 to 6 layers) and 2 to 4 round the far end of the lying top
     * (1 to 4 layers), my picks. Returns how many heaps.
     */
    static int spillPulp(ServerLevel level, BlockPos foot, TreePlacer.Placed lying, Random dice) {
        double stump = 0, far = 0;
        int farI = -1;
        for (int i = 0; i < lying.size(); i++) {
            if (!lying.states()[i].is(TreeBlocks.TREE_WOOD)) {
                continue;
            }
            double d = Math.hypot(lying.xs()[i], lying.zs()[i]);
            if (lying.ys()[i] == 1 && d < 6) {
                stump = Math.max(stump, d);
            }
            if (d > far) {
                far = d;
                farI = i;
            }
        }
        int heaps = spill(level, foot, stump + 1, stump + 3, 4 + dice.nextInt(4), 2, 6, dice);
        if (farI >= 0 && far > stump + 4) {
            heaps += spill(level, foot.offset(lying.xs()[farI], lying.ys()[farI], lying.zs()[farI]), 0.8, 2.5, 2 + dice.nextInt(3), 1, 4, dice);
        }
        return heaps;
    }

    private static int spill(ServerLevel level, BlockPos centre, double from, double to, int count, int least, int most, Random dice) {
        int placed = 0;
        for (int tries = 0; tries < count * 5 && placed < count; tries++) {
            double a = dice.nextDouble() * Math.PI * 2, d = from + dice.nextDouble() * (to - from);
            int x = centre.getX() + (int) Math.round(Math.cos(a) * d), z = centre.getZ() + (int) Math.round(Math.sin(a) * d);
            for (int y = centre.getY() + 3; y >= centre.getY() - 4; y--) {
                BlockPos at = new BlockPos(x, y, z);
                BlockState there = level.getBlockState(at);
                if (!there.isAir() && !there.canBeReplaced()) {
                    break; // wood or ground here: no room on this spot
                }
                BlockState under = level.getBlockState(at.below());
                if (under.is(TreeBlocks.TREE_WOOD) || under.is(TreeBlocks.PULP_HEAP.get())) {
                    break; // it falls to the ground, not onto the log
                }
                if (under.isFaceSturdy(level, at.below(), Direction.UP)) {
                    level.setBlock(at, TreeBlocks.PULP_HEAP.get().withLayers(least + dice.nextInt(most - least + 1)), Block.UPDATE_ALL);
                    placed++;
                    break;
                }
            }
        }
        return placed;
    }

    /**
     * The wound where the rot got in: a log of the tree standing as {@code shape} low on its trunk (0 to 2 blocks up),
     * with open air in front of it, turns to its wound look. Returns whether one did (false: no such log, try again later).
     */
    static boolean placeWound(ServerLevel level, BlockPos foot, TreePlacer.Placed shape, Random dice) {
        List<BlockPos> spots = new ArrayList<>();
        for (int i = 0; i < shape.size(); i++) {
            int x = shape.xs()[i], y = shape.ys()[i], z = shape.zs()[i];
            if (y < 0 || y > 2 || x * x + z * z > 25) {
                continue;
            }
            BlockPos wood = foot.offset(x, y, z);
            BlockState there = level.getBlockState(wood);
            if (RotMarks.marked(there, RotMarks.Mark.WOUND) == null) {
                continue;
            }
            for (Direction d : Direction.Plane.HORIZONTAL) {
                if (d.getStepX() * x + d.getStepZ() * z >= 0 && level.getBlockState(wood.relative(d)).isAir()) {
                    spots.add(wood);
                    break;
                }
            }
        }
        if (spots.isEmpty()) {
            return false;
        }
        BlockPos at = spots.get(dice.nextInt(spots.size()));
        level.setBlock(at, RotMarks.marked(level.getBlockState(at), RotMarks.Mark.WOUND), Block.UPDATE_ALL);
        return true;
    }
}

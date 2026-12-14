package com.antcolonies.savanna.gametest;

import static com.antcolonies.savanna.gametest.TermiteMoundTests.SURFACE;

import java.util.ArrayList;
import java.util.List;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.FallenBranchBlock;
import com.antcolonies.savanna.block.BracketFungusBlock;
import com.antcolonies.savanna.registry.TreeBlocks;
import com.antcolonies.savanna.tree.RotMarks;
import com.antcolonies.savanna.tree.Forest;
import com.antcolonies.savanna.tree.TreeFall;
import com.antcolonies.savanna.tree.TreeLife;
import com.antcolonies.savanna.tree.TreeStage;
import com.antcolonies.savanna.worldgen.TreePlacer;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The giant trees growing in play (M7.5 step 4, {@link Forest}): a tree grows a step a day and only adds wood, never
 * into a player's block, and a tree cut through at its foot leaves the book; bone meal grows a seedling and a young tree
 * but never past young; seedlings come up after rain, scattered, not under a crown; little trees die (a seedling
 * vanishes, a young tree leaves a fallen branch); and a tree away for many days catches up at once. Each test makes
 * its own days (the test world's clock stands still) and forgets its trees when done.
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class TreeGrowthTests {
    private static final int MIDDLE = 32;

    /** A seed whose tree, from this age on day {@code base}, lives (or, {@code dies}, dies on exactly the last day) for so many days. */
    static long seedFor(double age, long base, int days, boolean dies) {
        for (long seed = 1; seed < 1_000_000; seed++) {
            double a = age, speed = TreeLife.speed(seed);
            int died = -1;
            for (int d = 1; d <= days; d++) {
                double next = TreeLife.grow(a, speed);
                if (TreeLife.dice(seed, base + d).nextDouble() < TreeLife.deathChance(a, next)) {
                    died = d;
                    break;
                }
                a = next;
            }
            if (dies ? died == days : died < 0) {
                return seed;
            }
        }
        throw new IllegalStateException("no seed found");
    }

    /** How many blocks of a tree's shape at its placed age (above the ground) are in the world. */
    private static int blocksThere(ServerLevel level, Forest.Tree t) {
        return count(level, t, true);
    }

    /** How many blocks of a tree's shape at its placed age (above the ground) are missing (the arena's ceiling aside). */
    private static int missing(ServerLevel level, Forest.Tree t) {
        return count(level, t, false);
    }

    private static int count(ServerLevel level, Forest.Tree t, boolean there) {
        TreePlacer.Placed shape = TreePlacer.placed(t.kind, t.seed, t.placedAge, t.stage);
        int n = 0;
        for (int i = 0; i < shape.size(); i++) {
            if (shape.ys()[i] < 0) {
                continue;
            }
            BlockState state = level.getBlockState(t.foot.offset(shape.xs()[i], shape.ys()[i], shape.zs()[i]));
            boolean is = state.is(shape.states()[i].getBlock());
            // a tree hole the tree opened in its trunk is the tree's (the tree holes' step 2: a grown baobab has 1 to 3)
            boolean hole = com.antcolonies.savanna.block.hole.TreeHoleBlock.is(state);
            n += there ? (is ? 1 : 0) : (is || hole || state.is(Blocks.BARRIER) ? 0 : 1);
        }
        return n;
    }

    /** Open grassland over the whole 65-block arena (it starts empty): grass on 2 blocks of dirt. */
    private static void grassland(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (int x = 0; x < 65; x++) {
            for (int z = 0; z < 65; z++) {
                BlockPos top = helper.absolutePos(new BlockPos(x, SURFACE - 1, z));
                level.setBlock(top.below(2), Blocks.DIRT.defaultBlockState(), 2);
                level.setBlock(top.below(), Blocks.DIRT.defaultBlockState(), 2);
                level.setBlock(top, Blocks.GRASS_BLOCK.defaultBlockState(), 2);
            }
        }
    }

    /** The blocks from 4 over to 4 under a place, for a failure's message. */
    private static String column(ServerLevel level, BlockPos pos) {
        StringBuilder out = new StringBuilder();
        for (int y = 4; y >= -4; y--) {
            out.append(y).append('=').append(level.getBlockState(pos.above(y)).getBlock().getDescriptionId().replace("block.", "")).append(' ');
        }
        return out.toString();
    }

    /** The trees in the book with their foot in this test's arena. */
    private static List<Forest.Tree> inArena(GameTestHelper helper, Forest forest, BlockPos middle) {
        List<Forest.Tree> out = new ArrayList<>();
        for (Forest.Tree t : forest.near(middle, 48)) {
            if (helper.getBounds().contains(net.minecraft.world.phys.Vec3.atCenterOf(t.foot))) {
                out.add(t);
            }
        }
        return out;
    }

    /**
     * A young umbrella thorn grows a step every day for 12 days: older and bigger each day, its trunk and log wood never
     * gone, and a player's glass block where its new wood or leaves would go is left alone. Then its trunk is cut through
     * at the foot and the next day it is no longer in the book. Also times the work of a day's step, young and grown.
     */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void aTreeGrowsAStepADayAroundAPlayersBlock(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        grassland(helper);
        Forest.shapesAtOnce = true;
        Forest forest = Forest.get(level);
        long base = Forest.today(level);
        int days = 12;
        long seed = seedFor(0.2, base, days, false);
        BlockPos foot = helper.absolutePos(new BlockPos(MIDDLE, SURFACE, MIDDLE));
        Forest.Tree t = forest.add(new Forest.Tree("umbrella_thorn_v2", foot, seed, 0.2, TreeStage.LIVING, -1, base));
        forest.update(level, t, base);
        helper.assertTrue(t.placedAge == 0.2, "the young tree was not placed: " + t.placedAge);
        // The player's block: where the tree will have a block in 12 days but has none now.
        double end = 0.2;
        for (int d = 0; d < days; d++) {
            end = TreeLife.grow(end, TreeLife.speed(seed));
        }
        TreePlacer.Placed first = TreePlacer.placed("umbrella_thorn_v2", seed, 0.2, TreeStage.LIVING);
        TreePlacer.Placed last = TreePlacer.placed("umbrella_thorn_v2", seed, TreeLife.shapeAge(end), TreeStage.LIVING);
        java.util.Set<Long> before = new java.util.HashSet<>();
        for (int i = 0; i < first.size(); i++) {
            before.add(BlockPos.asLong(first.xs()[i], first.ys()[i], first.zs()[i]));
        }
        BlockPos glass = null;
        for (int i = 0; i < last.size() && glass == null; i++) {
            if (last.ys()[i] > 2 && !before.contains(BlockPos.asLong(last.xs()[i], last.ys()[i], last.zs()[i]))) {
                glass = foot.offset(last.xs()[i], last.ys()[i], last.zs()[i]);
            }
        }
        helper.assertTrue(glass != null, "the tree does not grow in 12 days");
        level.setBlockAndUpdate(glass, Blocks.GLASS.defaultBlockState());
        List<BlockPos> logs = new ArrayList<>();
        for (int i = 0; i < first.size(); i++) {
            if (first.states()[i].getBlock() instanceof com.antcolonies.savanna.block.AcaciaTrunkBlock && first.ys()[i] >= 0) {
                logs.add(foot.offset(first.xs()[i], first.ys()[i], first.zs()[i]));
            }
        }
        int blocks = blocksThere(level, t);
        double age = t.age;
        long worst = 0;
        for (int d = 1; d <= days; d++) {
            long start = System.nanoTime();
            forest.update(level, t, base + d);
            worst = Math.max(worst, System.nanoTime() - start);
            helper.assertTrue(forest.at(foot) == t, "the tree died on day " + d + " (its seed should live)");
            helper.assertTrue(t.age > age, "day " + d + ": the tree did not grow");
            helper.assertTrue(t.placedAge == TreeLife.shapeAge(t.age), "day " + d + ": its shape in the world is behind");
            age = t.age;
            for (BlockPos log : logs) {
                helper.assertTrue(level.getBlockState(log).is(TreeBlocks.TREE_WOOD), "day " + d + ": log wood gone at " + log);
            }
        }
        int grownTo = blocksThere(level, t);
        helper.assertTrue(grownTo > blocks + 20, "the tree hardly grew: " + blocks + " blocks to " + grownTo);
        helper.assertTrue(level.getBlockState(glass).is(Blocks.GLASS), "the tree grew into the player's glass block");
        // A grown tree's step, timed once its two shapes are worked out (the first time costs the shape maker).
        long shapes = System.nanoTime();
        TreePlacer.placed("umbrella_thorn_v2", 77, 1.0, TreeStage.LIVING);
        TreePlacer.placed("umbrella_thorn_v2", 77, 1.01, TreeStage.LIVING);
        shapes = System.nanoTime() - shapes;
        SavannaMod.LOGGER.info("[trees] a young tree's day: worst {} ms; a grown umbrella thorn's two shapes worked out in {} ms",
                String.format("%.2f", worst / 1e6), String.format("%.1f", shapes / 1e6));
        // Cut through at the foot: the book forgets it the next day.
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                BlockState there = level.getBlockState(foot.offset(x, 0, z));
                if (there.is(TreeBlocks.TREE_WOOD)) {
                    level.setBlockAndUpdate(foot.offset(x, 0, z), Blocks.AIR.defaultBlockState());
                }
            }
        }
        forest.update(level, t, base + days + 1);
        // (review R7-31: a little tree goes with what was left of it; one past young falls and lies as a log. Nothing hangs.)
        Forest.Tree cut = forest.at(foot);
        helper.assertTrue(cut == null || cut.fell || cut.toppling, "a tree cut through at its foot still stands in the book");
        // (the fall itself is aGrownTreeCutThroughAtTheFootFalls' to check)
        int hanging = cut != null ? 0 : countAround(level, foot, 2, 30, b -> b.is(TreeBlocks.TREE_WOOD) || b.is(TreeBlocks.TREE_LEAVES));
        helper.assertTrue(hanging == 0, hanging + " blocks of the cut little tree hang in the air");
        forest.forgetInside(helper.getBounds());
        helper.succeed();
    }

    /**
     * A seedling planted (a camel thorn) grows with bone meal: a young tree after a few, and never past the young look
     * however much more it gets (bone meal then does nothing). Bone meal on a grown tree does nothing either.
     */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void boneMealGrowsLittleTreesButNotPastYoung(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        grassland(helper);
        Forest.shapesAtOnce = true;
        Forest forest = Forest.get(level);
        long base = Forest.today(level);
        BlockPos foot = helper.absolutePos(new BlockPos(MIDDLE, SURFACE, MIDDLE));
        level.setBlockAndUpdate(foot, TreeBlocks.CAMEL_THORN.seedling().get().defaultBlockState());
        Forest.Tree t = forest.addSeedling("camel_thorn_v2", foot, 4242, base, true);
        int meals = 0;
        while (t.age < TreeLife.YOUNG && meals < 10) {
            helper.assertTrue(forest.boneMeal(level, foot), "bone meal did nothing to the seedling");
            meals++;
        }
        helper.assertTrue(meals >= 2 && meals <= 5, "the seedling became young after " + meals + " bone meals");
        helper.assertTrue(level.getBlockState(foot).is(TreeBlocks.TREE_WOOD), "no stem at the young tree's foot: " + level.getBlockState(foot));
        while (forest.boneMeal(level, foot) && meals < 100) {
            meals++;
        }
        helper.assertTrue(t.age == TreeLife.YOUNG_END, "bone meal stopped at age " + t.age + ", not the end of young");
        helper.assertTrue(blocksThere(level, t) > 30, "the young tree is only " + blocksThere(level, t) + " blocks");
        // A grown one: bone meal does nothing.
        BlockPos other = helper.absolutePos(new BlockPos(8, SURFACE, 8));
        Forest.Tree grown = forest.add(new Forest.Tree("umbrella_thorn_v2", other, 5, 1.0, TreeStage.LIVING, 1.0, base));
        helper.assertTrue(!forest.boneMeal(level, other), "bone meal grew a grown tree");
        helper.assertTrue(grown.age == 1.0, "bone meal changed a grown tree's age");
        forest.forgetInside(helper.getBounds());
        helper.succeed();
    }

    /**
     * Seedlings come up the morning after rain over open savanna, scattered across the land, and none after a dry day;
     * none under a tree's crown or beside its foot. Seedlings of rain days missed while away come up (or have died)
     * when the land is caught up.
     */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void seedlingsComeUpAfterRainScattered(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        grassland(helper);
        Forest.shapesAtOnce = true;
        Forest forest = Forest.get(level);
        long base = Forest.today(level) + 5000; // rain days of their own, far from other tests'
        BlockPos corner = helper.absolutePos(new BlockPos(0, SURFACE, 0));
        BlockPos far = helper.absolutePos(new BlockPos(64, SURFACE + 1, 64));
        level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack().withSuppressedOutput().withLevel(level),
                "fillbiome " + corner.getX() + " " + (corner.getY() - 2) + " " + corner.getZ() + " " + far.getX() + " " + far.getY() + " "
                        + far.getZ() + " minecraft:savanna");
        BlockPos probe = helper.absolutePos(new BlockPos(5, SURFACE, 5));
        helper.assertTrue(forest.sproutSite(level, probe.getX(), probe.getZ()) != null, "open savanna ground is no place for a seedling: biome "
                + level.getBiome(probe).unwrapKey().map(k -> k.location().toString()).orElse("?") + ", column " + column(level, probe));
        // A young tree with its crown in the middle: no seedling under it.
        BlockPos parent = helper.absolutePos(new BlockPos(MIDDLE, SURFACE, MIDDLE));
        Forest.Tree tree = forest.add(new Forest.Tree("umbrella_thorn_v2", parent, seedFor(0.4, base, 0, false), 0.4, TreeStage.LIVING, -1, base));
        forest.update(level, tree, base);
        int count = 0;
        for (int d = 0; d < 40; d++) {
            boolean rain = d % 2 == 0;
            if (rain) {
                forest.rainedOn(base + d);
            }
            int came = forest.sproutIn(level, corner.getX(), corner.getZ(), base + d, base + d + 1);
            helper.assertTrue(rain || came == 0, came + " seedlings after a dry day");
            count += came;
        }
        List<Forest.Tree> seedlings = inArena(helper, forest, parent);
        seedlings.remove(tree);
        helper.assertTrue(count >= 5, "only " + count + " seedlings after 20 days of rain");
        helper.assertTrue(seedlings.size() == count, count + " came up but " + seedlings.size() + " are in the book");
        double spread = 0;
        for (Forest.Tree s : seedlings) {
            helper.assertTrue(level.getBlockState(s.foot).getBlock() == TreeBlocks.KINDS.stream().filter(k -> Forest.seedlingKind(k.name()).equals(s.kind))
                    .findFirst().orElseThrow().seedling().get(), "no seedling block at " + s.foot);
            helper.assertTrue(!s.foot.closerThan(parent, 4), "a seedling at the parent's foot");
            for (int y = 1; y < 24; y++) {
                helper.assertTrue(!level.getBlockState(s.foot.above(y)).is(TreeBlocks.TREE_LEAVES), "a seedling under a crown at " + s.foot);
            }
            spread += Math.sqrt(s.foot.distSqr(parent));
        }
        helper.assertTrue(spread / seedlings.size() > 12, "the seedlings are bunched round the tree: on average " + spread / seedlings.size() + " blocks off");
        // Away: land last brought up to date 30 days ago gets the seedlings of the rain days since, which have lived
        // since they came up (most of them died).
        forest.forgetInside(helper.getBounds());
        tree = forest.add(new Forest.Tree("umbrella_thorn_v2", parent, tree.seed, 0.4, TreeStage.LIVING, 0.4, base + 40));
        for (int d = 40; d < 70; d++) {
            forest.rainedOn(base + d);
        }
        int before = forest.sprouted, deaths = forest.deaths;
        forest.sproutIn(level, corner.getX(), corner.getZ(), base + 40, base + 70);
        int came = forest.sprouted - before, died = forest.deaths - deaths;
        int living = inArena(helper, forest, parent).size() - 1;
        helper.assertTrue(came >= 5, "only " + came + " seedlings for 30 rain days away");
        helper.assertTrue(died > came / 2, "of " + came + " seedlings away only " + died + " died");
        helper.assertTrue(living == came - died, "the book holds " + living + " of the " + (came - died) + " that lived");
        forest.forgetInside(helper.getBounds());
        // Review R7-13 (the user's call, 2026-11-26): a square that holds new land's own trees (1 grown, 3 young) is
        // full, no seedling comes up in it; when a young one has gone, one seedling does and fills it again.
        forest.add(new Forest.Tree("umbrella_thorn_v2", parent, tree.seed, 1.0, TreeStage.LIVING, 1.0, base + 70));
        List<Forest.Tree> young = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            young.add(forest.add(new Forest.Tree("umbrella_thorn_v2", parent.offset(12 + 6 * i, 0, -20), tree.seed + 1 + i, 0.4, TreeStage.LIVING, 0.4, base + 70)));
        }
        for (int d = 70; d < 80; d++) {
            forest.rainedOn(base + d);
        }
        before = forest.sprouted;
        forest.sproutIn(level, corner.getX(), corner.getZ(), base + 70, base + 71);
        helper.assertTrue(forest.sprouted == before, (forest.sprouted - before) + " seedlings came up in a full square");
        forest.remove(young.get(0));
        for (int d = 71; d < 80 && forest.sprouted == before; d++) {
            forest.sproutIn(level, corner.getX(), corner.getZ(), base + d, base + d + 1);
        }
        helper.assertTrue(forest.sprouted == before + 1, (forest.sprouted - before) + " seedlings came up for one free place");
        forest.forgetInside(helper.getBounds());
        helper.succeed();
    }

    /**
     * The gold grass plains (the user, 2026-12-13: a tree there stands alone): no seedling comes up after rain while a
     * living tree stands within {@link Forest#LONE_ROOM}, though its square has room; with that one gone, one comes up, and
     * no second while it lives. A shepherd's tree counts only close by ({@link Forest#SHEPHERD_ROOM}). In its own batch, as any other test's tree within 160 blocks would hold the seedlings off.
     */
    @GameTest(template = "arena", timeoutTicks = 200, batch = "lone_seedling")
    public static void aSeedlingOfTheGoldPlainsStandsAlone(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        grassland(helper);
        Forest.shapesAtOnce = true;
        DryGroundTests.land(helper, "antcolonies:dry_savanna");
        Forest forest = Forest.get(level);
        forest.forgetInside(helper.getBounds().inflate(Forest.LONE_ROOM + 70)); // (what earlier batches left near)
        long base = Forest.today(level) + 9000; // rain days of their own, far from other tests'
        BlockPos corner = helper.absolutePos(new BlockPos(0, SURFACE, 0)), middle = helper.absolutePos(new BlockPos(MIDDLE, SURFACE, MIDDLE));
        Forest.Tree lone = forest.add(new Forest.Tree("camel_thorn_v2", middle.offset(Forest.LONE_ROOM - 40, 0, 0), 5, 1.0, TreeStage.LIVING, 1.0, base));
        for (int d = 0; d < 40; d++) {
            forest.rainedOn(base + d);
        }
        int before = forest.sprouted;
        for (int d = 0; d < 10; d++) {
            forest.sproutIn(level, corner.getX(), corner.getZ(), base + d, base + d + 1);
        }
        helper.assertTrue(forest.sprouted == before, (forest.sprouted - before) + " seedlings came up near a lone tree of the plains");
        forest.remove(lone);
        Forest.Tree low = forest.add(new Forest.Tree("shepherds_tree", middle, 5, 1.0, TreeStage.LIVING, 1.0, base)); // (the arena's corners are 45 off)
        for (int d = 0; d < 10; d++) {
            forest.sproutIn(level, corner.getX(), corner.getZ(), base + d, base + d + 1);
        }
        helper.assertTrue(forest.sprouted == before, (forest.sprouted - before) + " seedlings came up beside a shepherd's tree");
        forest.remove(low);
        forest.add(new Forest.Tree("shepherds_tree", middle.offset(Forest.SHEPHERD_ROOM + 50, 0, 0), 5, 1.0, TreeStage.LIVING, 1.0, base));
        int most = 0;
        for (int d = 10; d < 40; d++) {
            forest.sproutIn(level, corner.getX(), corner.getZ(), base + d, base + d + 1);
            most = Math.max(most, (int) inArena(helper, forest, middle).stream().filter(Forest.Tree::living).count());
        }
        helper.assertTrue(forest.sprouted > before && most == 1, (forest.sprouted - before) + " seedlings came up on the open plain, " + most + " living at once");
        forest.forgetInside(helper.getBounds());
        DryGroundTests.land(helper, "minecraft:savanna");
        helper.succeed();
    }

    /**
     * The red thornveld (its plan, step 4): among its mopanes, which fill no square, a camel thorn or a baobab seedling comes up after rain where no other giant
     * lives within {@link Forest#THORNVELD_ROOM}, one at a time, {@link Forest#MOPANE_ROOM} off every mopane; while one lives nearer, none; never any other kind.
     */
    @GameTest(template = "arena", timeoutTicks = 200, batch = "thornveld_seedling")
    public static void aGiantsSeedlingComesUpAmongTheMopanes(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        grassland(helper);
        Forest.shapesAtOnce = true;
        DryGroundTests.land(helper, "antcolonies:red_thornveld");
        Forest forest = Forest.get(level);
        forest.forgetInside(helper.getBounds().inflate(Forest.LONE_ROOM + 70));
        long base = Forest.today(level) + 9100; // rain days of their own, far from other tests'
        BlockPos corner = helper.absolutePos(new BlockPos(0, SURFACE, 0)), middle = helper.absolutePos(new BlockPos(MIDDLE, SURFACE, MIDDLE));
        List<BlockPos> mopanes = List.of(middle.offset(-14, 0, -12), middle.offset(12, 0, -14), middle.offset(0, 0, 16));
        mopanes.forEach(p -> forest.add(new Forest.Tree("mopane", p, 5, 1.0, TreeStage.LIVING, 1.0, base)));
        Forest.Tree giant = forest.add(new Forest.Tree("camel_thorn_v2", middle.offset(Forest.THORNVELD_ROOM - 40, 0, 0), 5, 1.0, TreeStage.LIVING, 1.0, base));
        for (int d = 0; d < 60; d++) {
            forest.rainedOn(base + d);
        }
        int before = forest.sprouted;
        for (int d = 0; d < 10; d++) {
            forest.sproutIn(level, corner.getX(), corner.getZ(), base + d, base + d + 1);
        }
        helper.assertTrue(forest.sprouted == before, (forest.sprouted - before) + " seedlings came up near a giant of the thornveld");
        forest.remove(giant);
        int most = 0;
        for (int d = 10; d < 60; d++) {
            forest.sproutIn(level, corner.getX(), corner.getZ(), base + d, base + d + 1);
            List<Forest.Tree> young = inArena(helper, forest, middle).stream().filter(t -> t.living() && !t.kind.equals("mopane")).toList();
            most = Math.max(most, young.size());
            for (Forest.Tree t : young) {
                helper.assertTrue((t.kind.equals("camel_thorn_v2") || t.kind.equals("baobab")) && mopanes.stream().noneMatch(p -> p.closerThan(t.foot, Forest.MOPANE_ROOM)),
                        "a " + t.kind + " came up at " + t.foot.toShortString() + " by the mopanes " + mopanes);
            }
        }
        helper.assertTrue(forest.sprouted > before && most == 1, (forest.sprouted - before) + " seedlings came up among the mopanes, " + most + " living at once");
        forest.forgetInside(helper.getBounds());
        DryGroundTests.land(helper, "minecraft:savanna");
        helper.succeed();
    }

    /**
     * Little trees die: a seedling whose day has come vanishes, a young tree whose day has come is taken away and
     * leaves a fallen branch. Both leave the book.
     */
    @GameTest(template = "arena", timeoutTicks = 100)
    public static void littleTreesDieAndAYoungOneLeavesABranch(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        grassland(helper);
        Forest.shapesAtOnce = true;
        Forest forest = Forest.get(level);
        long base = Forest.today(level);
        BlockPos seedlingFoot = helper.absolutePos(new BlockPos(16, SURFACE, 16));
        Forest.Tree seedling = forest.add(new Forest.Tree("umbrella_thorn_v2", seedlingFoot, seedFor(0, base, 2, true), 0, TreeStage.LIVING, -1, base));
        forest.update(level, seedling, base);
        helper.assertTrue(level.getBlockState(seedlingFoot).is(TreeBlocks.UMBRELLA_THORN.seedling().get()), "the seedling did not come up");
        forest.update(level, seedling, base + 1);
        helper.assertTrue(forest.at(seedlingFoot) == seedling, "the seedling died a day early");
        forest.update(level, seedling, base + 2);
        helper.assertTrue(forest.at(seedlingFoot) == null, "the dead seedling is still in the book");
        helper.assertTrue(level.getBlockState(seedlingFoot).isAir(), "the dead seedling is still there: " + level.getBlockState(seedlingFoot));

        BlockPos youngFoot = helper.absolutePos(new BlockPos(MIDDLE, SURFACE, MIDDLE));
        Forest.Tree young = forest.add(new Forest.Tree("camel_thorn_v2", youngFoot, seedFor(0.25, base, 3, true), 0.25, TreeStage.LIVING, -1, base));
        forest.update(level, young, base);
        int blocks = blocksThere(level, young);
        helper.assertTrue(blocks > 20, "the young tree was not placed");
        forest.update(level, young, base + 3);
        helper.assertTrue(forest.at(youngFoot) == null, "the dead young tree is still in the book");
        helper.assertTrue(blocksThere(level, young) == 0, blocksThere(level, young) + " blocks of the dead young tree are left");
        int branches = 0;
        for (BlockPos pos : BlockPos.betweenClosed(youngFoot.offset(-4, -1, -4), youngFoot.offset(4, 2, 4))) {
            if (level.getBlockState(pos).getBlock() instanceof FallenBranchBlock) {
                branches++;
            }
        }
        helper.assertTrue(branches > 0, "the dead young tree left no fallen branch; column " + column(level, youngFoot) + " east " + column(level, youngFoot.east(2)));
        forest.forgetInside(helper.getBounds());
        helper.succeed();
    }

    /**
     * A young tree whose land was away for 15 days catches up at once when it is next looked at: it has lived every day
     * (the same age as if it had grown day by day) and its whole shape at that age is in the world. A record saved and
     * loaded is the same tree.
     */
    @GameTest(template = "arena", timeoutTicks = 100)
    public static void aTreeAwayCatchesUpAtOnce(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        grassland(helper);
        Forest.shapesAtOnce = true;
        Forest forest = Forest.get(level);
        long base = Forest.today(level);
        int days = 15;
        long seed = seedFor(0.1, base, days, false);
        BlockPos foot = helper.absolutePos(new BlockPos(MIDDLE, SURFACE, MIDDLE));
        Forest.Tree t = forest.add(new Forest.Tree("baobab", foot, seed, 0.1, TreeStage.LIVING, -1, base));
        forest.update(level, t, base);
        double expected = 0.1;
        for (int d = 0; d < days; d++) {
            expected = TreeLife.grow(expected, TreeLife.speed(seed));
        }
        forest.update(level, t, base + days);
        helper.assertTrue(Math.abs(t.age - expected) < 1e-9, "caught up to age " + t.age + ", not " + expected);
        helper.assertTrue(t.placedAge == TreeLife.shapeAge(expected), "its shape in the world is at " + t.placedAge);
        TreePlacer.Placed shape = TreePlacer.placed("baobab", seed, t.placedAge, TreeStage.LIVING);
        helper.assertTrue(shape.size() > 30, "the caught-up baobab is only " + shape.size() + " blocks");
        helper.assertTrue(missing(level, t) == 0, missing(level, t) + " blocks of the caught-up tree missing");
        Forest.Tree copy = Forest.Tree.load(t.save());
        helper.assertTrue(copy.kind.equals(t.kind) && copy.foot.equals(t.foot) && copy.seed == t.seed && copy.age == t.age
                && copy.placedAge == t.placedAge && copy.stage == t.stage && copy.lastDay == t.lastDay, "a saved and loaded tree differs");
        forest.forgetInside(helper.getBounds());
        helper.succeed();
    }

    // ---------------------------------------------------------------- step 5: death and the fall

    /** How many blocks round a tree's foot (30 each way sideways, minY to maxY over it) are like this. */
    private static int countAround(ServerLevel level, BlockPos foot, int minY, int maxY, java.util.function.Predicate<BlockState> like) {
        int n = 0;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = -30; x <= 30; x++) {
            for (int z = -30; z <= 30; z++) {
                for (int y = minY; y <= maxY; y++) {
                    if (like.test(level.getBlockState(pos.set(foot.getX() + x, foot.getY() + y, foot.getZ() + z)))) {
                        n++;
                    }
                }
            }
        }
        return n;
    }

    /** Green leaves: today's leaf blocks (the baobab's), the new acacias' canopy and rim, a limb block's leaf. */
    private static boolean livingLeaves(BlockState s) {
        if (s.getBlock() instanceof com.antcolonies.savanna.block.AcaciaLeavesBlock) {
            return s.getValue(com.antcolonies.savanna.block.AcaciaLeavesBlock.TONE) != com.antcolonies.savanna.block.AcaciaLeavesBlock.Tone.DRY
                    && !s.getValue(com.antcolonies.savanna.block.TreeLeavesBlock.SCORCHED);
        }
        if (s.getBlock() instanceof com.antcolonies.savanna.block.AcaciaLimbBlock) {
            com.antcolonies.savanna.block.AcaciaLimbBlock.Leaf leaf = s.getValue(com.antcolonies.savanna.block.AcaciaLimbBlock.LEAF);
            return leaf != com.antcolonies.savanna.block.AcaciaLimbBlock.Leaf.NONE && leaf.dried() != leaf
                    && !s.getValue(com.antcolonies.savanna.block.TreeLeavesBlock.SCORCHED);
        }
        return s.getBlock() instanceof com.antcolonies.savanna.block.TreeLeavesBlock && !deadLeaves(s);
    }

    /**
     * Brown leaves: today's dead leaf blocks, or the new acacias' leaves and leafy limbs dried (step 6) or scorched by a
     * fire (step 7).
     */
    private static boolean deadLeaves(BlockState s) {
        if (s.getBlock() instanceof com.antcolonies.savanna.block.AcaciaLeavesBlock) {
            return s.getValue(com.antcolonies.savanna.block.AcaciaLeavesBlock.TONE) == com.antcolonies.savanna.block.AcaciaLeavesBlock.Tone.DRY
                    || s.getValue(com.antcolonies.savanna.block.TreeLeavesBlock.SCORCHED);
        }
        if (s.getBlock() instanceof com.antcolonies.savanna.block.AcaciaLimbBlock) {
            com.antcolonies.savanna.block.AcaciaLimbBlock.Leaf leaf = s.getValue(com.antcolonies.savanna.block.AcaciaLimbBlock.LEAF);
            return leaf != com.antcolonies.savanna.block.AcaciaLimbBlock.Leaf.NONE
                    && (leaf.dried() == leaf || s.getValue(com.antcolonies.savanna.block.TreeLeavesBlock.SCORCHED));
        }
        return net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath().endsWith("_dead_leaves");
    }

    /** Blocks like this within {@code r} of the foot, from {@code minY} to {@code maxY} over it. */
    private static int countNear(ServerLevel level, BlockPos foot, int r, int minY, int maxY, java.util.function.Predicate<BlockState> like) {
        int n = 0;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = -r; x <= r; x++) {
            for (int z = -r; z <= r; z++) {
                for (int y = minY; y <= maxY; y++) {
                    if (like.test(level.getBlockState(pos.set(foot.getX() + x, foot.getY() + y, foot.getZ() + z)))) {
                        n++;
                    }
                }
            }
        }
        return n;
    }

    /** Clears a big tree's blocks over the ground (a test with sky access would leave them standing over the next test). */
    private static void clearAbove(GameTestHelper helper, BlockPos foot) {
        ServerLevel level = helper.getLevel();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = -30; x <= 30; x++) {
            for (int z = -30; z <= 30; z++) {
                for (int y = 0; y <= 50; y++) {
                    pos.set(foot.getX() + x, foot.getY() + y, foot.getZ() + z);
                    BlockState there = level.getBlockState(pos);
                    if (!there.isAir() && !there.is(Blocks.BARRIER)) {
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
                    }
                }
            }
        }
    }

    /** Dead tree wood: the new acacias' dead trunk (their limb blocks' cubes aside), today's bleached logs and branches. */
    private static boolean deadWood(BlockState s) {
        return s.getBlock() instanceof com.antcolonies.savanna.block.AcaciaDeadTrunkBlock
                || s.is(TreeBlocks.BLEACHED_WOOD.get()) || s.is(TreeBlocks.BLEACHED_LOG.get()) || s.is(TreeBlocks.PEELING_BLEACHED_LOG.get())
                || s.is(TreeBlocks.BLEACHED_BRANCH.get());
    }

    /** A dead tree's wood: its dead trunk or bleached wood, and a new acacia's limb blocks (a dead tree's limbs are all dead). */
    private static boolean deadTreeWood(BlockState s) {
        return deadWood(s) || s.getBlock() instanceof com.antcolonies.savanna.block.AcaciaLimbBlock;
    }

    /** How many blocks of a shape are a dead tree's wood ({@link #deadTreeWood}), from {@code minY} up. */
    private static int deadTreeWoodIn(TreePlacer.Placed shape, int minY) {
        int n = 0;
        for (int i = 0; i < shape.size(); i++) {
            n += shape.ys()[i] >= minY && deadTreeWood(shape.states()[i]) ? 1 : 0;
        }
        return n;
    }

    private static boolean livingWood(BlockState s) {
        return s.is(TreeBlocks.TREE_WOOD) && !deadWood(s);
    }

    private static boolean leaves(BlockState s) {
        return s.is(TreeBlocks.TREE_LEAVES);
    }

    /**
     * Step 5: a grown umbrella thorn that has lived its lifespan (75 to 125 days) dies of old age, and its dead stages
     * follow day by day as decided: the day it dies it still stands as it was (withering), then a bare silver snag (no
     * leaves, no living wood), termite mud climbing it, the limbs broken off and lying round it, and the fall: nothing
     * stands above the stump and the hollow log lies on the ground. A fallen log then stays in the book as it is.
     */
    @GameTest(template = "arena", timeoutTicks = 300, skyAccess = true)
    public static void aGrownTreeDiesOfOldAgeAndFalls(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        grassland(helper);
        Forest.shapesAtOnce = true;
        Forest forest = Forest.get(level);
        long base = Forest.today(level);
        long seed = 11;
        com.antcolonies.savanna.tree.TreeKind kind = TreePlacer.kind("umbrella_thorn_v2");
        BlockPos foot = helper.absolutePos(new BlockPos(MIDDLE, SURFACE, MIDDLE));
        Forest.Tree t = forest.add(new Forest.Tree("umbrella_thorn_v2", foot, seed, 1.0, TreeStage.LIVING, -1, base));
        forest.update(level, t, base);
        helper.assertTrue(t.placedAge == 1.0, "the grown tree was not placed");
        int leafCount = countAround(level, foot, 0, 40, TreeGrowthTests::leaves);
        helper.assertTrue(leafCount > 300, "the grown tree has only " + leafCount + " leaves");
        // Step 6b: a grown tree sheds dead branches under its own crown, at most 3 lying there; young trees none.
        helper.assertTrue(com.antcolonies.savanna.tree.BranchShedding.chance(0.3) == 0 && com.antcolonies.savanna.tree.BranchShedding.chance(1.0) >= 0.3
                && com.antcolonies.savanna.tree.BranchShedding.chance(com.antcolonies.savanna.tree.TreeShapes.ANCIENT) >= 0.99, "the shedding chances");
        TreePlacer.Placed upright = TreePlacer.placed("umbrella_thorn_v2", seed, 1.0, TreeStage.LIVING);
        int dropped = 0;
        for (int i = 0; i < 12; i++) {
            if (com.antcolonies.savanna.tree.BranchShedding.shed(level, foot, upright, new java.util.Random(i), false)) {
                dropped++;
            }
        }
        int lying = com.antcolonies.savanna.tree.BranchShedding.lyingUnder(level, foot, upright);
        helper.assertTrue(dropped >= 1 && lying == dropped && lying <= com.antcolonies.savanna.tree.BranchShedding.MAX_UNDER_TREE,
                "the grown tree dropped " + dropped + " branches, " + lying + " lie under it");
        for (BlockPos pos : BlockPos.betweenClosed(foot.offset(upright.minX(), -2, upright.minZ()), foot.offset(upright.maxX(), 2, upright.maxZ()))) {
            if (level.getBlockState(pos).getBlock() instanceof com.antcolonies.savanna.block.FallenBranchBlock) {
                helper.assertTrue(level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), net.minecraft.core.Direction.UP),
                        "a shed branch does not lie on the ground at " + pos);
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2); // cleared for the rest of the test
            }
        }
        double life = TreeLife.lifespan(kind, seed);
        helper.assertTrue(life >= 75 && life <= 125, "an umbrella thorn's lifespan is " + life);
        // It has lived nearly all its days: it dies of old age on the next one.
        t.lived = life - 0.5;
        forest.update(level, t, base + 1);
        helper.assertTrue(t.dead() && t.died == base + 1 && t.cause.equals("age"), "it did not die of old age: died " + t.died + " " + t.cause);
        helper.assertTrue(t.stage == TreeStage.LIVING && countAround(level, foot, 0, 40, TreeGrowthTests::leaves) == leafCount,
                "the moment it died it should still stand as it was: " + t.stage.id);
        // Step 5b: through the day it dies, the leaves turn brown and drop bit by bit.
        forest.update(level, t, base + 1, base + 1.5);
        int green = countAround(level, foot, 0, 40, TreeGrowthTests::livingLeaves), brown = countAround(level, foot, 0, 40, TreeGrowthTests::deadLeaves);
        helper.assertTrue(t.stage == TreeStage.LIVING && t.placedStep == TreeLife.STEPS / 2, "half a day after death: " + t.stage.id + " step " + t.placedStep);
        helper.assertTrue(green < leafCount && brown > 0 && green + brown < leafCount,
                "half a day after death: " + green + " green and " + brown + " brown leaves of " + leafCount);
        forest.update(level, t, base + 1, base + 1.95);
        int still = countAround(level, foot, 0, 40, TreeGrowthTests::leaves);
        helper.assertTrue(still == 0, "the day it died is nearly over and " + still + " leaves still hang");
        // A chicken under a limb that will break off (step 5b: a falling limb hits what is under it).
        net.minecraft.world.entity.animal.Chicken chicken = null;
        TreePlacer.Placed mudShape = TreePlacer.placed("umbrella_thorn_v2", seed, 1.0, TreeStage.MUD);
        TreePlacer.Placed shedShape = TreePlacer.placed("umbrella_thorn_v2", seed, 1.0, TreeStage.SHED);
        java.util.Set<Long> kept = new java.util.HashSet<>();
        for (int i = 0; i < shedShape.size(); i++) {
            kept.add(BlockPos.asLong(shedShape.xs()[i], shedShape.ys()[i], shedShape.zs()[i]));
        }
        for (int i = 0; i < mudShape.size() && chicken == null; i++) {
            BlockPos under = foot.offset(mudShape.xs()[i], 0, mudShape.zs()[i]);
            if (mudShape.ys()[i] < 8 || kept.contains(BlockPos.asLong(mudShape.xs()[i], mudShape.ys()[i], mudShape.zs()[i]))
                    || !level.getBlockState(under).isAir() || !level.getBlockState(under.above()).isAir() || Math.abs(mudShape.xs()[i]) + Math.abs(mudShape.zs()[i]) < 6) {
                continue;
            }
            chicken = net.minecraft.world.entity.EntityType.CHICKEN.create(level);
            chicken.moveTo(under.getX() + 0.5, under.getY(), under.getZ() + 0.5, 0, 0);
            chicken.setNoAi(true);
            level.addFreshEntity(chicken);
        }
        helper.assertTrue(chicken != null, "no place under a limb that breaks off");
        java.util.EnumSet<TreeStage> seen = java.util.EnumSet.noneOf(TreeStage.class);
        int snagWoodHigh = -1, firstMud = -1, lastMud = -1, lastHigh = Integer.MAX_VALUE, highChanges = 0;
        TreeStage before = TreeStage.LIVING;
        for (double time = base + 2; time <= base + 26; time += 0.25) {
            forest.update(level, t, (long) Math.floor(time), time);
            double daysDead = time - t.died;
            TreeStage want = TreeLife.deadStage(kind, seed, daysDead);
            int step = TreeLife.deadStep(kind, seed, daysDead);
            if (want == TreeStage.FALLEN && daysDead < TreeLife.stageFrom(kind, seed, TreeStage.FALLEN) + TreeLife.RAIN_WAIT) {
                // Step 5c: due to fall, it stands shed waiting for a storm (none in the test) for up to 3 days.
                want = TreeStage.SHED;
                step = TreeLife.fullStep(TreeStage.SHED);
            }
            double at = daysDead;
            helper.assertTrue(t.stage == want && t.placedStage == want && t.placedStep == step, at + " days after death: " + t.stage.id + " placed "
                    + t.placedStage.id + " step " + t.placedStep + ", not " + want.id + " step " + step);
            if (before == TreeStage.MUD && want != TreeStage.MUD) {
                // No mud on a dead tree no termite fed on (the user, 2026-11-13: mud is the sign termites were there).
                helper.assertTrue(firstMud == 0 && lastMud == 0, "mud on a dead tree no termite fed on: " + firstMud + " plates at first, " + lastMud + " at the end");
            }
            if (before == TreeStage.SHED && want != TreeStage.SHED) {
                helper.assertTrue(highChanges >= 3, "the limbs did not break off one by one: the wood up high changed " + highChanges + " times");
            }
            before = want;
            if (want == TreeStage.MUD) {
                int mud = countAround(level, foot, 0, 30, b -> b.is(com.antcolonies.savanna.registry.SavannaBlocks.MUD_CRUST.get()));
                firstMud = firstMud < 0 ? mud : firstMud;
                lastMud = mud;
            }
            if (want == TreeStage.SHED) {
                int high = countAround(level, foot, 9, 40, TreeGrowthTests::deadTreeWood);
                helper.assertTrue(high <= lastHigh, "dead wood up high grew back while shedding: " + high + " after " + lastHigh);
                highChanges += high < lastHigh && lastHigh != Integer.MAX_VALUE ? 1 : 0;
                lastHigh = high;
            }
            if (!seen.add(want)) {
                continue;
            }
            // The first look at each stage.
            switch (want) {
                case SNAG -> {
                    int left = countAround(level, foot, 0, 40, TreeGrowthTests::leaves);
                    helper.assertTrue(left == 0, "the snag still has " + left + " leaves");
                    int living = countAround(level, foot, 0, 40, b -> livingWood(b) && !(b.getBlock() instanceof com.antcolonies.savanna.block.AcaciaLimbBlock));
                    helper.assertTrue(living == 0, "the snag still has " + living + " living wood blocks");
                    snagWoodHigh = countAround(level, foot, 9, 40, TreeGrowthTests::deadTreeWood);
                    int snagShapeHigh = deadTreeWoodIn(TreePlacer.placed("umbrella_thorn_v2", seed, 1.0, TreeStage.SNAG), 9);
                    helper.assertTrue(snagWoodHigh > 20 && snagWoodHigh == snagShapeHigh, "the snag has " + snagWoodHigh
                            + " dead wood blocks up high, its shape " + snagShapeHigh);
                }
                case SHED -> {
                    int high = countAround(level, foot, 9, 40, TreeGrowthTests::deadTreeWood);
                    helper.assertTrue(high <= snagWoodHigh, "more dead wood up high than the snag had: " + high + " after " + snagWoodHigh);
                }
                case FALLEN -> {
                    helper.assertTrue(!chicken.isAlive() || chicken.getHealth() < chicken.getMaxHealth(), "the chicken under a breaking limb was not hit");
                    chicken.discard();
                    int fallen = countAround(level, foot, 0, 1, b -> b.getBlock() instanceof FallenBranchBlock);
                    helper.assertTrue(lastHigh < snagWoodHigh, "the limbs did not break off: " + lastHigh + " dead wood blocks up high, the snag had " + snagWoodHigh);
                    helper.assertTrue(fallen > 0 || seen.contains(TreeStage.FALLEN), "no fallen branches round the shed tree");
                    int standing = countAround(level, foot, 9, 40, TreeGrowthTests::deadTreeWood);
                    helper.assertTrue(standing == 0, standing + " dead wood blocks still stand above the stump");
                    int log = countAround(level, foot, 0, 8, b -> deadTreeWood(b) || b.is(TreeBlocks.ROTTEN_WOOD.get()));
                    int logShape = deadTreeWoodIn(TreePlacer.placed("umbrella_thorn_v2", seed, 1.0, TreeStage.FALLEN), 0);
                    helper.assertTrue(log > 20 && log >= logShape * 9 / 10, "the fallen log is " + log + " blocks, its shape " + logShape);
                    // The stump: wood round the foot (an old one is hollow, frass in the middle).
                    int stump = countNear(level, foot, 4, 0, 2, b -> b.is(TreeBlocks.TREE_WOOD));
                    helper.assertTrue(stump > 4, "no stump at the foot (" + stump + " wood blocks): " + column(level, foot));
                    // (Which way it fell: today's trees fell toward their heavier side; the new acacias fall the way Neon's
                    // page says, its own fallAz, the remake's step 6: NewAcaciaTests checks the log against the page.)
                }
                default -> {
                }
            }
        }
        helper.assertTrue(seen.containsAll(java.util.List.of(TreeStage.SNAG, TreeStage.MUD, TreeStage.SHED, TreeStage.FALLEN)),
                "stages seen: " + seen);
        helper.assertTrue(forest.at(foot) == t, "the fallen log left the book");
        clearAbove(helper, foot);
        forest.forgetInside(helper.getBounds());
        helper.succeed();
    }

    /**
     * Review R7-31 (the user's call, 2026-11-26): a grown living tree cut through at the foot dies and falls, as a dead
     * one does; nothing of its trunk or crown is left hanging over the stump.
     */
    @GameTest(template = "arena", timeoutTicks = 400, skyAccess = true)
    public static void aGrownTreeCutThroughAtTheFootFalls(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        grassland(helper);
        Forest.shapesAtOnce = true;
        Forest forest = Forest.get(level);
        long base = Forest.today(level);
        BlockPos foot = helper.absolutePos(new BlockPos(MIDDLE, SURFACE, MIDDLE));
        Forest.Tree t = forest.add(new Forest.Tree("umbrella_thorn_v2", foot, 11, 1.0, TreeStage.LIVING, -1, base));
        forest.update(level, t, base);
        helper.assertTrue(t.placedAge == 1.0 && t.living(), "the grown tree was not placed");
        for (int x = -4; x <= 4; x++) {
            for (int z = -4; z <= 4; z++) {
                if (level.getBlockState(foot.offset(x, 0, z)).is(TreeBlocks.TREE_WOOD)) {
                    level.setBlockAndUpdate(foot.offset(x, 0, z), Blocks.AIR.defaultBlockState());
                }
            }
        }
        forest.update(level, t, base);
        helper.assertTrue(forest.at(foot) == t && t.dead() && "cut".equals(t.cause), "the cut tree did not die of the cut: " + t.cause);
        helper.assertTrue(forest.falling(t), "the cut tree is not falling");
        helper.runAfterDelay(TreeFall.CREAK + TreeFall.DROP + 10, () -> {
            helper.assertTrue(!forest.falling(t) && t.placedStage == TreeStage.FALLEN, "it did not land: " + t.placedStage.id);
            int high = countAround(level, foot, 9, 40, b -> b.is(TreeBlocks.TREE_WOOD) || b.is(TreeBlocks.TREE_LEAVES) || deadWood(b));
            helper.assertTrue(high == 0, high + " blocks of the cut tree still hang up high");
            clearAbove(helper, foot);
            forest.forgetInside(helper.getBounds());
            helper.succeed();
        });
    }

    /**
     * BUGS 655: a grown tree on a step stands into the higher ground, its whole foot layer in the soil there, as new land
     * puts it. It stands through the next dawns; cut through where the trunk comes out of the ground, it falls.
     */
    @GameTest(template = "arena", timeoutTicks = 400, skyAccess = true)
    public static void aTreeOnAStepStandsTillItIsCut(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        grassland(helper);
        int rise = 2;
        for (int x = 0; x <= MIDDLE + 2; x++) { // the higher ground: under the whole trunk, the low ground just east of it
            for (int z = 0; z < 65; z++) {
                for (int y = 0; y < rise; y++) {
                    helper.setBlock(new BlockPos(x, SURFACE + y, z), y == rise - 1 ? Blocks.GRASS_BLOCK : Blocks.DIRT);
                }
            }
        }
        Forest.shapesAtOnce = true;
        Forest forest = Forest.get(level);
        long base = Forest.today(level);
        BlockPos foot = helper.absolutePos(new BlockPos(MIDDLE, SURFACE, MIDDLE));
        Forest.Tree t = forest.add(new Forest.Tree("umbrella_thorn_v2", foot, seedFor(1.0, base, 3, false), 1.0, TreeStage.LIVING, -1, base));
        forest.update(level, t, base);
        helper.assertTrue(t.placedAge == 1.0 && t.living(), "the grown tree was not placed");
        helper.assertTrue(level.getBlockState(foot).is(Blocks.DIRT) && level.getBlockState(foot.above(rise)).is(TreeBlocks.TREE_WOOD),
                "the scene: its foot is not in the soil (" + column(level, foot) + ")");
        for (int d = 1; d <= 3; d++) {
            forest.update(level, t, base + d);
            helper.assertTrue(forest.at(foot) == t && t.living() && !forest.falling(t), "the tree on the step came down by itself on day " + d + ": " + t.cause);
        }
        for (int x = -4; x <= 4; x++) {
            for (int z = -4; z <= 4; z++) {
                if (level.getBlockState(foot.offset(x, rise, z)).is(TreeBlocks.TREE_WOOD)) {
                    level.setBlockAndUpdate(foot.offset(x, rise, z), Blocks.AIR.defaultBlockState());
                }
            }
        }
        forest.update(level, t, base + 3);
        helper.assertTrue(forest.at(foot) == t && t.dead() && "cut".equals(t.cause) && forest.falling(t), "cut through over the ground, it did not fall: " + t.cause);
        helper.runAfterDelay(TreeFall.CREAK + TreeFall.DROP + 10, () -> {
            clearAbove(helper, foot);
            forest.forgetInside(helper.getBounds());
            helper.succeed();
        });
    }

    /**
     * Step 5c, the fall in sight: a shed umbrella thorn creaks, then its standing wood swings over drawn by block
     * displays (the blocks taken away), and crashes: the hollow log lies where the shape puts it. On the way it crushes
     * what is under it: a chicken where the log comes down dies, a glass block in its path is smashed, a stone block stays
     * (the log has a gap there). A fallen tree stays fallen.
     */
    @GameTest(template = "arena", timeoutTicks = 400, skyAccess = true)
    public static void aFallingTreeCrushesWhatIsUnderIt(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        grassland(helper);
        Forest.shapesAtOnce = true;
        Forest forest = Forest.get(level);
        long base = Forest.today(level);
        long seed = 11;
        BlockPos foot = helper.absolutePos(new BlockPos(MIDDLE, SURFACE, MIDDLE));
        Forest.Tree t = forest.add(new Forest.Tree("umbrella_thorn_v2", foot, seed, 1.0, TreeStage.SHED, -1, base));
        forest.update(level, t, base);
        helper.assertTrue(t.placedStage == TreeStage.SHED && t.placedAge == 1.0, "the shed tree was not placed: " + t.placedStage.id);
        int standingHigh = countAround(level, foot, 9, 40, TreeGrowthTests::deadTreeWood);
        helper.assertTrue(standingHigh > 0, "the shed tree has no dead wood up high");
        TreePlacer.Placed shed = TreePlacer.placed("umbrella_thorn_v2", seed, 1.0, TreeStage.SHED);
        TreePlacer.Placed lying = TreePlacer.placed("umbrella_thorn_v2", seed, 1.0, TreeStage.FALLEN);
        // Places on the log's line, out past the crown's middle: a chicken, a glass block and a stone block.
        java.util.Set<Long> standing = new java.util.HashSet<>();
        for (int i = 0; i < shed.size(); i++) {
            standing.add(BlockPos.asLong(shed.xs()[i], shed.ys()[i], shed.zs()[i]));
        }
        List<BlockPos> spots = new ArrayList<>();
        for (int i = 0; i < lying.size(); i++) {
            int x = lying.xs()[i], y = lying.ys()[i], z = lying.zs()[i];
            BlockPos at = foot.offset(x, y, z);
            if (y >= 0 && y <= 1 && x * x + z * z >= 25 && x * x + z * z <= 225 && !standing.contains(BlockPos.asLong(x, y, z))
                    && level.getBlockState(at).isAir() && level.getBlockState(at.above()).isAir()) {
                boolean apart = true;
                for (BlockPos o : spots) {
                    apart &= o.distManhattan(at) >= 3;
                }
                if (apart) {
                    spots.add(at);
                }
            }
        }
        helper.assertTrue(spots.size() >= 3, "only " + spots.size() + " places on the log's line");
        BlockPos chickenAt = spots.get(0), glass = spots.get(1), stone = spots.get(2);
        net.minecraft.world.entity.animal.Chicken chicken = net.minecraft.world.entity.EntityType.CHICKEN.create(level);
        chicken.moveTo(chickenAt.getX() + 0.5, chickenAt.getY(), chickenAt.getZ() + 0.5, 0, 0);
        chicken.setNoAi(true);
        level.addFreshEntity(chicken);
        level.setBlock(glass, Blocks.GLASS.defaultBlockState(), 3);
        level.setBlock(stone, Blocks.STONE.defaultBlockState(), 3);
        // It comes down now, in sight (a test has no player: the fall is started as the testing command does).
        helper.assertTrue(forest.fellNow(level, t), "the shed tree would not fall");
        helper.assertTrue(!forest.fellNow(level, t), "a falling tree was made to fall again");
        // (counted again here: the command first puts the tree into its finished shed shape, and a new-land shed tree may
        // stand a little before that, its death day a whole day inside the stage, BUGS 134)
        int creakHigh = countAround(level, foot, 9, 40, TreeGrowthTests::deadTreeWood);
        helper.runAfterDelay(TreeFall.CREAK - 5, () -> {
            int high = countAround(level, foot, 9, 40, TreeGrowthTests::deadTreeWood);
            helper.assertTrue(high == creakHigh, "the tree went before its creak was over: " + high + " of " + creakHigh);
        });
        helper.runAfterDelay(TreeFall.CREAK + 10, () -> {
            int high = countAround(level, foot, 9, 40, TreeGrowthTests::deadTreeWood);
            helper.assertTrue(high == 0, high + " standing wood blocks left while it falls (they should be displays now)");
            int drawn = level.getEntitiesOfClass(net.minecraft.world.entity.Display.BlockDisplay.class, new net.minecraft.world.phys.AABB(foot).inflate(40),
                    d -> d.getTags().contains(TreeFall.TAG)).size();
            helper.assertTrue(drawn >= creakHigh, "only " + drawn + " displays draw the falling tree (" + creakHigh + " wood blocks stood up high)");
            helper.assertTrue(forest.falling(t), "the tree is not falling");
        });
        helper.runAfterDelay(TreeFall.CREAK + TreeFall.DROP + 10, () -> {
            helper.assertTrue(!forest.falling(t) && t.placedStage == TreeStage.FALLEN && !t.toppling, "it did not land: " + t.placedStage.id);
            int drawn = level.getEntitiesOfClass(net.minecraft.world.entity.Display.BlockDisplay.class, new net.minecraft.world.phys.AABB(foot).inflate(40),
                    d -> d.getTags().contains(TreeFall.TAG)).size();
            helper.assertTrue(drawn == 0, drawn + " displays left after the crash");
            int log = countAround(level, foot, 0, 8, b -> deadTreeWood(b) || b.is(TreeBlocks.ROTTEN_WOOD.get()));
            int logShape = deadTreeWoodIn(lying, 0);
            helper.assertTrue(log >= logShape * 9 / 10, "the fallen log is " + log + " blocks, its shape " + logShape);
            helper.assertTrue(!chicken.isAlive(), "the chicken under the falling tree lived");
            helper.assertTrue(!level.getBlockState(glass).is(Blocks.GLASS), "the glass in its way was not smashed");
            helper.assertTrue(level.getBlockState(stone).is(Blocks.STONE), "the stone in its way was smashed");
            // Fallen it stays, whatever the clock says.
            forest.update(level, t, Forest.today(level));
            helper.assertTrue(t.stage == TreeStage.FALLEN && t.placedStage == TreeStage.FALLEN, "it stood up again: " + t.stage.id);
            // Review R7-19: the log's record stays while anything of the log lies there, and ends once it is all gone.
            forest.lookForLogNow(level, t);
            helper.assertTrue(forest.at(foot) == t, "the record of a log still lying was ended");
            BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
            for (int x = -40; x <= 40; x++) {
                for (int z = -40; z <= 40; z++) {
                    for (int y = -4; y <= 12; y++) {
                        p.set(foot.getX() + x, foot.getY() + y, foot.getZ() + z);
                        BlockState there = level.getBlockState(p);
                        if (there.getBlock() instanceof com.antcolonies.savanna.block.AcaciaTrunkBlock || there.getBlock() instanceof com.antcolonies.savanna.block.AcaciaLimbBlock) { // its trunk and limbs
                            level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
                        }
                    }
                }
            }
            forest.lookForLogNow(level, t);
            helper.assertTrue(forest.at(foot) == null, "the record of a log taken away whole was kept");
            chicken.discard();
            clearAbove(helper, foot);
            forest.forgetInside(helper.getBounds());
            helper.succeed();
        });
    }

    /**
     * The user's report 2026-10-19: fallen giants on a slope stood on walls of wood or floated. A fallen log lies on the
     * land (TreePlacer.rest): fitted over made-up land (down a slope, up one, across one, over a cliff) no part of it goes
     * down to meet the ground, every column of it sits on the ground (none hangs, none sinks more than MAX_SINK) and keeps
     * its full thickness (the user's rule, 2026-10-19), and its fallen branches lie on the ground. Then
     * a real tree falls down a real hill (its foot on the top) and up into a real bowl: no walls, little floating.
     */
    @GameTest(template = "arena", timeoutTicks = 400, skyAccess = true)
    public static void aFallenTreeLiesOnTheSlopeDownhill(GameTestHelper helper) {
        BlockPos origin = BlockPos.ZERO;
        for (String kind : new String[] {"umbrella_thorn_v2", "camel_thorn_v2"}) {
            for (long seed = 1; seed <= 4; seed++) {
                TreePlacer.Placed flat = TreePlacer.placed(kind, seed, seed % 2 == 0 ? 1.0 : 1.2, TreeStage.FALLEN);
                helper.assertTrue(flat.lying() != null, kind + " " + seed + ": a fallen tree with no lying");
                double[] way = side(flat, 0, 3);
                double len = Math.hypot(way[0], way[1]), dx = way[0] / len, dz = way[1] / len;
                String[] names = {"down", "up", "across", "cliff"};
                TreePlacer.Ground[] lands = {
                    (x, z) -> -(int) Math.floor(Math.max(0, x * dx + z * dz) * 0.6),
                    (x, z) -> (int) Math.floor(Math.max(0, x * dx + z * dz) * 0.5),
                    (x, z) -> (int) Math.floor((-x * dz + z * dx) * 0.7),
                    (x, z) -> x * dx + z * dz > 12 ? -10 : 0,
                };
                for (int l = 0; l < lands.length; l++) {
                    String what = kind + " seed " + seed + " " + names[l];
                    TreePlacer.Ground land = lands[l];
                    TreePlacer.Placed lies = TreePlacer.rest(flat, origin, land);
                    helper.assertTrue(lies.lying() == null && TreePlacer.rest(lies, origin, land) == lies, what + ": fitted twice");
                    int[] slice = flat.lying().slice();
                    // Each column of the log: its underside and its height, before and after.
                    java.util.Map<Long, int[]> cols = new java.util.HashMap<>();
                    for (int i = 0; i < flat.size(); i++) {
                        int g = land.freeY(flat.xs()[i], flat.zs()[i]);
                        if (slice[i] == TreePlacer.LOOSE) {
                            helper.assertTrue(lies.ys()[i] == flat.ys()[i] + g, what + ": a loose piece not on the ground");
                        }
                        if (slice[i] < 0) {
                            continue;
                        }
                        helper.assertTrue(!lies.holds()[i], what + ": a lying block goes down to meet the ground");
                        long key = ((long) slice[i] << 40) ^ ((long) (flat.xs()[i] & 0xFFFFF) << 20) ^ (flat.zs()[i] & 0xFFFFF);
                        int[] c = cols.computeIfAbsent(key, k -> new int[] {Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE, g});
                        c[0] = Math.min(c[0], flat.ys()[i]);
                        c[1] = Math.max(c[1], flat.ys()[i]);
                        c[2] = Math.min(c[2], lies.ys()[i]);
                        c[3] = Math.max(c[3], lies.ys()[i]);
                    }
                    helper.assertTrue(!cols.isEmpty(), what + ": no log");
                    for (int[] c : cols.values()) {
                        helper.assertTrue(c[3] - c[2] == c[1] - c[0], what + ": a column of the log lost its thickness");
                        helper.assertTrue(c[2] <= c[4], what + ": a column of the log hangs " + (c[2] - c[4]) + " over the ground");
                        helper.assertTrue(c[2] >= c[4] - TreePlacer.MAX_SINK, what + ": a column of the log sank " + (c[4] - c[2]) + " into the ground");
                    }
                }
            }
        }
        fallOnLand(helper, true);
    }

    /** The log falling up into a bowl (see {@link #aFallenTreeLiesOnTheSlopeDownhill}). */
    @GameTest(template = "arena", timeoutTicks = 400, skyAccess = true)
    public static void aFallenTreeLiesOnTheSlopeUphill(GameTestHelper helper) {
        fallOnLand(helper, false);
    }

    /**
     * A shed umbrella thorn on a hill's top ({@code hill}) or a bowl's floor falls in sight: once down, no column of its
     * log stands taller than the log is thick (no wall of wood), and none hangs over the ground (the user's rule).
     */
    private static void fallOnLand(GameTestHelper helper, boolean hill) {
        ServerLevel level = helper.getLevel();
        grassland(helper);
        for (int x = 0; x < 65; x++) {
            for (int z = 0; z < 65; z++) {
                double r = Math.hypot(x - MIDDLE, z - MIDDLE);
                int h = hill ? (int) Math.max(0, 12 - Math.floor(Math.max(0, r - 5) * 0.6)) : (int) Math.min(12, Math.floor(Math.max(0, r - 6) * 0.5));
                for (int y = 0; y < h; y++) {
                    BlockPos at = helper.absolutePos(new BlockPos(x, SURFACE + y, z));
                    level.setBlock(at.below(), Blocks.DIRT.defaultBlockState(), 2);
                    level.setBlock(at, Blocks.GRASS_BLOCK.defaultBlockState(), 2);
                }
            }
        }
        Forest.shapesAtOnce = true;
        Forest forest = Forest.get(level);
        long base = Forest.today(level);
        long seed = 11;
        BlockPos foot = helper.absolutePos(new BlockPos(MIDDLE, SURFACE + (hill ? 12 : 0), MIDDLE));
        Forest.Tree t = forest.add(new Forest.Tree("umbrella_thorn_v2", foot, seed, 1.0, TreeStage.SHED, -1, base));
        forest.update(level, t, base);
        helper.assertTrue(t.placedStage == TreeStage.SHED, "the shed tree was not placed");
        if (hill) {
            // The broken limbs lying round the standing dead tree, down the hill: on the ground, not on walls of wood. (A new
            // acacia's boughs lie as fallen branches; one put straight into its shed shape has them as new land lays them.)
            TreePlacer.Placed boughs = com.antcolonies.savanna.worldgen.GiantTreePiece.litter(
                    new com.antcolonies.savanna.worldgen.GiantTreeStructure.Pick("umbrella_thorn_v2", seed, 1.0, TreeStage.SHED), foot, TreePlacer.ground(level, foot));
            helper.assertTrue(boughs.size() > 0, "a shed new acacia of new land has no broken boughs lying under it");
            TreePlacer.place(level, boughs, foot, net.minecraft.world.level.levelgen.structure.BoundingBox.infinite(), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
            int pieces = 0;
            for (int x = -30; x <= 30; x++) {
                for (int z = -30; z <= 30; z++) {
                    if (x * x + z * z <= 49) {
                        continue;
                    }
                    int n = 0;
                    for (int y = -14; y < 0; y++) {
                        BlockState b = level.getBlockState(foot.offset(x, y, z));
                        n += deadTreeWood(b) || b.is(TreeBlocks.ROTTEN_WOOD.get()) || b.getBlock() instanceof FallenBranchBlock ? 1 : 0;
                    }
                    pieces += n;
                    helper.assertTrue(n <= 3, "a broken limb down the hill stands on " + n + " blocks of wood: " + column(level, foot.offset(x, -4, z)));
                }
            }
            helper.assertTrue(pieces > 0, "no broken limbs lie down the hill round the shed tree");
        }
        if (!hill) {
            // docs/BUGS.md 62: beside other tests the bowl's ground sometimes goes from under these three columns before the
            // log lands on them (never alone): the log then hangs there. The first tick it is gone and the tests round it.
            BlockPos[] spots = {foot.offset(5, 3, 19), foot.offset(6, 3, 19), foot.offset(5, 3, 20)};
            boolean[] seen = {false};
            helper.onEachTick(() -> {
                if (seen[0] || helper.getTick() >= TreeFall.CREAK + TreeFall.DROP + 10) {
                    return;
                }
                for (BlockPos spot : spots) {
                    if (level.getBlockState(spot).isAir() || level.getBlockState(spot.above(2)).isAir()) {
                        seen[0] = true;
                        SavannaMod.LOGGER.warn("[bowl-ground] the ground under the log went at tick {} ({}), tests within 40 blocks: {}", helper.getTick(),
                                column(level, spot), com.antcolonies.gametest.TestIsolation.describeTestsNear(spot, 40));
                        return;
                    }
                }
            });
        }
        helper.assertTrue(forest.fellNow(level, t), "the shed tree would not fall");
        helper.runAfterDelay(TreeFall.CREAK + TreeFall.DROP + 10, () -> {
            helper.assertTrue(!forest.falling(t) && t.placedStage == TreeStage.FALLEN, "it did not land: " + t.placedStage.id);
            TreePlacer.Placed flat = TreePlacer.placed("umbrella_thorn_v2", seed, 1.0, TreeStage.FALLEN);
            int thick = flat.maxY() + 2;
            int columns = 0, tall = 0, hanging = 0, wood = 0;
            String worst = "";
            StringBuilder hangs = new StringBuilder();
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            for (int x = -30; x <= 30; x++) {
                for (int z = -30; z <= 30; z++) {
                    if (x * x + z * z <= 36) {
                        continue; // the stump
                    }
                    int lowest = Integer.MAX_VALUE, n = 0;
                    for (int y = -16; y <= 30; y++) {
                        pos.set(foot.getX() + x, foot.getY() + y, foot.getZ() + z);
                        BlockState b = level.getBlockState(pos);
                        if (deadTreeWood(b) || b.is(TreeBlocks.ROTTEN_WOOD.get())) {
                            lowest = Math.min(lowest, y);
                            n++;
                        } else if (b.is(TreeBlocks.FRASS.get())) {
                            lowest = Math.min(lowest, y); // the hollow's floor, rotted to frass: part of the log
                        }
                    }
                    if (n == 0) {
                        continue;
                    }
                    columns++;
                    wood += n;
                    if (n > thick) {
                        tall++;
                        worst = column(level, foot.offset(x, lowest + 4, z));
                    }
                    pos.set(foot.getX() + x, foot.getY() + lowest - 1, foot.getZ() + z);
                    if (level.getBlockState(pos).isAir()) {
                        hanging++;
                        if (hanging <= 6) {
                            hangs.append(" (").append(x).append(' ').append(lowest).append(' ').append(z).append(": ").append(column(level, pos)).append(')');
                        }
                    }
                }
            }
            String where = hill ? "down the hill" : "up the bowl";
            int shapeWood = 0; // the log's wood out past the stump, as the shape lays it on flat ground
            for (int i = 0; i < flat.size(); i++) {
                shapeWood += flat.xs()[i] * flat.xs()[i] + flat.zs()[i] * flat.zs()[i] > 36 && deadTreeWood(flat.states()[i]) ? 1 : 0;
            }
            helper.assertTrue(wood > 10 && wood >= shapeWood * 9 / 10, "the log " + where + " is " + wood + " blocks, its shape " + shapeWood);
            helper.assertTrue(tall == 0, tall + " columns of the log " + where + " are taller than the log is thick (" + thick + "), e.g. " + worst);
            helper.assertTrue(hanging == 0, hanging + " of " + columns + " columns of the log " + where + " hang over the ground:" + hangs);
            for (int x = 0; x < 65; x++) {
                for (int z = 0; z < 65; z++) {
                    for (int y = 0; y <= 50; y++) {
                        BlockPos at = helper.absolutePos(new BlockPos(x, SURFACE + y, z));
                        if (!level.getBlockState(at).isAir() && !level.getBlockState(at).is(Blocks.BARRIER)) {
                            level.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
                        }
                    }
                }
            }
            forest.forgetInside(helper.getBounds());
            helper.succeed();
        });
    }

    /**
     * Step 5d, fire: a fire next to a giant tree chars its bark black and scorches its green leaves brown, and never
     * burns them away. A young tree it touches dies. A grown tree whose trunk burns dies by its own dice for the day
     * (once a day only): an ancient one killed smoulders and its dead stages are black, not silver; a younger grown one
     * the dice spare lives on with a scar.
     */
    @GameTest(template = "arena", timeoutTicks = 200, skyAccess = true)
    public static void fireCharsBarkKillsYoungTreesAndSomeGrownOnes(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        grassland(helper);
        Forest.shapesAtOnce = true;
        Forest forest = Forest.get(level);
        long base = Forest.today(level);
        long killedSeed = 0, sparedSeed = 0;
        for (long s = 1; s < 500 && (killedSeed == 0 || sparedSeed == 0); s++) {
            if (killedSeed == 0 && TreeLife.fireKills(s, base, 1.25)) {
                killedSeed = s;
            }
            if (sparedSeed == 0 && !TreeLife.fireKills(s, base, 0.6)) {
                sparedSeed = s;
            }
        }
        helper.assertTrue(TreeLife.smoulders(1.25) && !TreeLife.smoulders(1.0), "only old hollow trunks should smoulder");
        BlockPos oldFoot = helper.absolutePos(new BlockPos(MIDDLE, SURFACE, MIDDLE));
        BlockPos sparedFoot = helper.absolutePos(new BlockPos(10, SURFACE, 10));
        BlockPos youngFoot = helper.absolutePos(new BlockPos(54, SURFACE, 12));
        Forest.Tree old = forest.add(new Forest.Tree("umbrella_thorn_v2", oldFoot, killedSeed, 1.25, TreeStage.LIVING, -1, base));
        Forest.Tree spared = forest.add(new Forest.Tree("umbrella_thorn_v2", sparedFoot, sparedSeed, 0.6, TreeStage.LIVING, -1, base));
        Forest.Tree young = forest.add(new Forest.Tree("camel_thorn_v2", youngFoot, 3, 0.25, TreeStage.LIVING, -1, base));
        for (Forest.Tree t : List.of(old, spared, young)) {
            forest.update(level, t, base);
            helper.assertTrue(t.placedAge >= 0, "a tree was not placed");
        }
        // A fire on the grass by each trunk.
        BlockPos sparedBark = lightBy(helper, sparedFoot);
        helper.assertTrue(TreePlacer.isCharred(level.getBlockState(sparedBark)), "the bark by the fire is not charred: " + level.getBlockState(sparedBark));
        helper.assertTrue(spared.living(), "the dice should have spared this tree today");
        lightBy(helper, sparedFoot); // a second fire the same day (on another side): no second roll
        helper.assertTrue(spared.living(), "a second fire the same day rolled again");
        helper.assertTrue(level.getBlockState(youngFoot).is(TreeBlocks.TREE_WOOD) && TreePlacer.isSoil(level.getBlockState(youngFoot.below())),
                "the young tree does not stand on the ground: " + level.getBlockState(youngFoot) + " on " + level.getBlockState(youngFoot.below()));
        lightBy(helper, youngFoot);
        helper.assertTrue(forest.at(youngFoot) == null, "the young tree in the fire is still in the book");
        // Review R7-17: the dead little tree leaves no stick sunk in a pit; the soil closes over its stem.
        helper.assertTrue(TreePlacer.isSoil(level.getBlockState(youngFoot.below())), "where the young tree died its stem is still in the ground: "
                + level.getBlockState(youngFoot.below()));
        int youngLeft = countNear(level, youngFoot, 6, 1, 12, b -> b.is(TreeBlocks.TREE_WOOD) || b.is(TreeBlocks.TREE_LEAVES));
        helper.assertTrue(youngLeft == 0, youngLeft + " blocks of the burnt young tree are left");
        lightBy(helper, oldFoot);
        helper.assertTrue(old.dead() && "fire".equals(old.cause), "the ancient tree was not killed by the fire: " + old.cause);
        helper.assertTrue(forest.smouldering(old), "the ancient hollow trunk does not smoulder");
        // A fire under a green leaf of the spared tree (on a block, as a fire in thin air goes out at once) scorches it.
        BlockPos leaf = null;
        for (BlockPos pos : BlockPos.betweenClosed(sparedFoot.offset(-8, 3, -8), sparedFoot.offset(8, 20, 8))) {
            if (livingLeaves(level.getBlockState(pos)) && level.getBlockState(pos.below()).isAir() && level.getBlockState(pos.below(2)).isAir()) {
                leaf = pos.immutable();
                break;
            }
        }
        helper.assertTrue(leaf != null, "no green leaf over open air on the spared tree");
        level.setBlock(leaf.below(2), Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(leaf.below(), Blocks.FIRE.defaultBlockState(), 3);
        helper.assertTrue(deadLeaves(level.getBlockState(leaf)), "the leaf by the fire was not scorched: " + level.getBlockState(leaf));
        // Review R7-10 (the user: scorch, then regreen): a scorched leaf never burns away, and greens again once the fire is out.
        BlockState scorched = level.getBlockState(leaf);
        helper.assertTrue(scorched.getValue(com.antcolonies.savanna.block.TreeLeavesBlock.SCORCHED), "the scorched leaf is not marked scorched: " + scorched);
        helper.assertTrue(scorched.getFlammability(level, leaf, Direction.DOWN) == 0, "a scorched leaf on a living tree can burn away");
        BlockState withered = scorched.setValue(com.antcolonies.savanna.block.TreeLeavesBlock.SCORCHED, false);
        if (withered.getBlock() instanceof com.antcolonies.savanna.block.AcaciaLeavesBlock) {
            withered = withered.setValue(com.antcolonies.savanna.block.AcaciaLeavesBlock.TONE, com.antcolonies.savanna.block.AcaciaLeavesBlock.Tone.DRY);
        } else if (withered.getBlock() instanceof com.antcolonies.savanna.block.AcaciaLimbBlock) {
            withered = withered.setValue(com.antcolonies.savanna.block.AcaciaLimbBlock.LEAF, withered.getValue(com.antcolonies.savanna.block.AcaciaLimbBlock.LEAF).dried());
        }
        helper.assertTrue(withered.getFlammability(level, leaf, Direction.DOWN) > 0, "a dead tree's withered leaves no longer burn");
        helper.assertTrue(!com.antcolonies.savanna.block.TreeLeavesBlock.regreen(scorched, level, leaf), "a leaf greened again with the fire still under it");
        BlockPos burnt = leaf;
        BlockPos scar = sparedBark;
        helper.runAfterDelay(100, () -> {
            helper.assertTrue(deadLeaves(level.getBlockState(burnt)), "the scorched leaf did not last the fire: " + level.getBlockState(burnt));
            level.setBlock(burnt.below(), Blocks.AIR.defaultBlockState(), 3);
            helper.assertTrue(com.antcolonies.savanna.block.TreeLeavesBlock.regreen(level.getBlockState(burnt), level, burnt)
                    && livingLeaves(level.getBlockState(burnt)), "the scorched leaf did not green again: " + level.getBlockState(burnt));
            helper.assertTrue(TreePlacer.isCharred(level.getBlockState(scar)), "the charred bark burnt away: " + level.getBlockState(scar));
            // The tree killed by fire stands black: its snag's dead wood is charred, none of it silver.
            double snag = TreeLife.stageFrom(TreePlacer.kind("umbrella_thorn_v2"), old.seed, TreeStage.SNAG);
            forest.update(level, old, old.died + (long) Math.ceil(snag) + 1);
            helper.assertTrue(old.placedStage == TreeStage.SNAG, "the burnt tree is not a snag: " + old.placedStage.id);
            int black = countAround(level, oldFoot, 4, 40, TreePlacer::isCharred), silver = countAround(level, oldFoot, 4, 40, b -> deadWood(b) && !TreePlacer.isCharred(b));
            helper.assertTrue(black > 50 && silver == 0, "the burnt snag has " + black + " charred and " + silver + " silver wood blocks");
            helper.assertTrue(spared.living(), "the spared tree died later");
            clearAbove(helper, oldFoot);
            clearAbove(helper, sparedFoot);
            forest.forgetInside(helper.getBounds());
            helper.succeed();
        });
    }

    /**
     * Step 5e, lightning: a strike near a big tree is pulled to its top; a scar of charred bark runs down one side of the
     * trunk, a fire is lit at its foot, and (by this tree's dice for the day) the strike kills it. A strike beyond the
     * tree's reach stays where it was.
     */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void lightningIsDrawnToABigTreeAndScarsIt(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        grassland(helper);
        Forest.shapesAtOnce = true;
        Forest forest = Forest.get(level);
        long base = Forest.today(level);
        long seed = 0;
        for (long s = 1; s < 500 && seed == 0; s++) {
            TreeLife.Strike strike = TreeLife.strike(s, base);
            if (strike.lit() && strike.kills() && !TreeLife.fireKills(s, base, 1.0)) {
                seed = s;
            }
        }
        BlockPos foot = helper.absolutePos(new BlockPos(MIDDLE, SURFACE, MIDDLE));
        Forest.Tree t = forest.add(new Forest.Tree("umbrella_thorn_v2", foot, seed, 1.0, TreeStage.LIVING, -1, base));
        forest.update(level, t, base);
        helper.assertTrue(t.placedAge == 1.0, "the tree was not placed");
        // Out of reach: it stays.
        BlockPos far = helper.absolutePos(new BlockPos(62, SURFACE, 62));
        net.minecraft.world.entity.LightningBolt missed = net.minecraft.world.entity.EntityType.LIGHTNING_BOLT.create(level);
        missed.moveTo(net.minecraft.world.phys.Vec3.atBottomCenterOf(far));
        level.addFreshEntity(missed);
        helper.assertTrue(missed.blockPosition().equals(far), "a strike out of reach was moved to " + missed.blockPosition());
        missed.discard();
        helper.assertTrue(t.living(), "a strike out of reach hurt the tree");
        // Within reach: drawn to the top.
        net.minecraft.world.entity.LightningBolt bolt = net.minecraft.world.entity.EntityType.LIGHTNING_BOLT.create(level);
        bolt.moveTo(net.minecraft.world.phys.Vec3.atBottomCenterOf(foot.offset(14, 0, 9)));
        level.addFreshEntity(bolt);
        int up = bolt.blockPosition().getY() - foot.getY();
        int out = (int) Math.hypot(bolt.blockPosition().getX() - foot.getX(), bolt.blockPosition().getZ() - foot.getZ());
        bolt.discard();
        helper.assertTrue(up >= 10 && out <= 30, "the strike was not drawn to the tree's top: " + up + " up, " + out + " out");
        int scar = countNear(level, foot, 5, 0, up, TreePlacer::isCharred);
        helper.assertTrue(scar >= 5, "the scar down the trunk is only " + scar + " charred blocks");
        int fires = countNear(level, foot, 6, 0, 2, b -> b.is(Blocks.FIRE));
        helper.assertTrue(fires > 0, "no fire at the foot of the scar");
        helper.assertTrue(t.dead() && "lightning".equals(t.cause), "the strike did not kill the tree: " + t.cause);
        // The same storm: the tree draws no second strike (review R7-12).
        net.minecraft.world.entity.LightningBolt second = net.minecraft.world.entity.EntityType.LIGHTNING_BOLT.create(level);
        BlockPos beside = foot.offset(14, 0, 9);
        second.moveTo(net.minecraft.world.phys.Vec3.atBottomCenterOf(beside));
        level.addFreshEntity(second);
        helper.assertTrue(second.blockPosition().equals(beside), "the tree drew a second strike in the same storm, to " + second.blockPosition());
        second.discard();
        clearAbove(helper, foot);
        forest.forgetInside(helper.getBounds());
        helper.succeed();
    }

    /**
     * Dead wood for the raids, part 4, heart rot: a grown tree with the rot in it shows nothing at first but ages half again
     * as fast; then bracket fungi come out on its bark and it ages twice as fast; then its core is rotten (no hollow drawn
     * in the new acacias, the user's call; until the acacias remake's step 8 today's umbrella thorn was hollowed here and
     * snapped at the hollow) with more brackets; a bracket drops when the wood behind it is gone. The looks picked
     * 2026-10-26: the wound shows low on the trunk from the start; brackets come out as knobs and young shelves, later
     * ones grown, dusting the bark under them; a bracket grows from knob to old; a heart rot mark is the tree's own wood
     * and goes with it when it dies or burns. (The new acacias' own: {@code NewAcaciaTests.heartRotMarksANewAcaciaWithNoHollow};
     * a rot-killed log crumbling: {@link #aRottenLogLyingUpASlopeCrumblesAwayWhole}.)
     */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void heartRotShowsBracketsThenRotsTheCore(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        grassland(helper);
        Forest.shapesAtOnce = true;
        Forest forest = Forest.get(level);
        long base = Forest.today(level);
        BlockPos foot = helper.absolutePos(new BlockPos(MIDDLE, SURFACE, MIDDLE));
        Forest.Tree t = forest.add(new Forest.Tree("umbrella_thorn_v2", foot, 5, 1.0, TreeStage.LIVING, -1, base));
        forest.update(level, t, base);
        helper.assertTrue(t.placedAge >= 0, "the tree was not placed");
        java.util.function.Predicate<BlockState> rotten = b -> b.is(TreeBlocks.ROTTEN_WOOD.get());
        java.util.function.Predicate<BlockState> bracket = b -> b.is(TreeBlocks.BRACKET_FUNGUS.get());
        // Hidden rot: nothing to see, half a day more of its life a day.
        t.rotFrom = base + 1;
        double lived = t.lived;
        forest.update(level, t, base + 1);
        helper.assertTrue(t.lived == lived + 1.5, "a tree with hidden rot aged " + (t.lived - lived) + " days in a day, not 1.5");
        helper.assertTrue(countNear(level, foot, 6, 0, 7, bracket) == 0, "brackets showed while the rot was hidden");
        java.util.function.Predicate<BlockState> wound = b -> RotMarks.mark(b) == RotMarks.Mark.WOUND;
        java.util.function.Predicate<BlockState> spores = b -> RotMarks.mark(b) == RotMarks.Mark.SPORES;
        helper.assertTrue(t.woundShown && countNear(level, foot, 6, 0, 2, wound) == 1,
                "no wound low on the trunk: " + countNear(level, foot, 6, 0, 2, wound) + " (shown " + t.woundShown + ")");
        // Brackets: on the bark, facing out; two days a day.
        t.rotFrom = base + 2 - (long) com.antcolonies.savanna.tree.HeartRot.BRACKETS_FROM;
        lived = t.lived;
        forest.update(level, t, base + 2);
        helper.assertTrue(t.lived == lived + 2, "a tree with brackets aged " + (t.lived - lived) + " days in a day, not 2");
        int shown = countNear(level, foot, 6, 1, 5, bracket);
        helper.assertTrue(shown >= 1 && shown == t.brackets, "no brackets on the bark: " + shown + " (the book says " + t.brackets + ")");
        helper.assertTrue(countNear(level, foot, 6, 1, 5, b -> bracket.test(b) && b.getValue(BracketFungusBlock.AGE) <= BracketFungusBlock.YOUNG) == shown,
                "new brackets are not knobs or young shelves");
        // The core rotten (no hollow drawn: its trunk stays whole), more brackets.
        t.rotFrom = base + 3 - (long) com.antcolonies.savanna.tree.HeartRot.HOLLOW_FROM;
        forest.update(level, t, base + 3);
        helper.assertTrue(com.antcolonies.savanna.tree.HeartRot.hollow(t) && countNear(level, foot, 4, 0, 10, rotten) == 0,
                "the core is not rotten (" + com.antcolonies.savanna.tree.HeartRot.hollow(t) + ") or a hollow was drawn in it");
        int more = countNear(level, foot, 6, 1, 5, bracket);
        helper.assertTrue(more > shown, "no more brackets once hollow: " + more);
        helper.assertTrue(countNear(level, foot, 6, 1, 5, b -> bracket.test(b) && b.getValue(BracketFungusBlock.AGE) >= BracketFungusBlock.GROWN) >= 1,
                "brackets out 10 days are none of them grown");
        helper.assertTrue(countNear(level, foot, 6, 0, 5, spores) >= 1, "no spore-dusted bark under a grown bracket");
        helper.assertTrue(countNear(level, foot, 6, 0, 2, wound) == 1, "the wound went when the trunk hollowed");
        // A bracket drops when the wood behind it is gone.
        BlockPos one = null;
        for (BlockPos pos : BlockPos.betweenClosed(foot.offset(-6, 1, -6), foot.offset(6, 5, 6))) {
            if (level.getBlockState(pos).is(TreeBlocks.BRACKET_FUNGUS.get())) {
                one = pos.immutable();
                break;
            }
        }
        BlockPos behind = one.relative(level.getBlockState(one).getValue(BracketFungusBlock.FACING).getOpposite());
        // It grows: a knob turns young, grown, then old, and its spores dust the bark below the wood it grows from.
        level.setBlock(behind.below(), com.antcolonies.savanna.registry.AcaciaBlocks.UMBRELLA_THORN.trunk().get().defaultBlockState(), 3);
        level.setBlock(one, TreeBlocks.BRACKET_FUNGUS.get().aged(level.getBlockState(one).getValue(BracketFungusBlock.FACING), BracketFungusBlock.KNOB, false), 3);
        for (int i = 0; i < 20000 && level.getBlockState(one).getValue(BracketFungusBlock.AGE) < BracketFungusBlock.OLD; i++) {
            level.getBlockState(one).randomTick(level, one, level.getRandom());
        }
        helper.assertTrue(level.getBlockState(one).getValue(BracketFungusBlock.AGE) == BracketFungusBlock.OLD, "a knob never grew old: " + level.getBlockState(one));
        helper.assertTrue(spores.test(level.getBlockState(behind.below())), "a grown bracket left the bark under it clean: " + level.getBlockState(behind.below()));
        level.setBlock(behind, Blocks.AIR.defaultBlockState(), 3);
        helper.assertTrue(level.getBlockState(one).isAir(), "a bracket stayed on with no wood behind it");
        // After a jump of the clock (/time add, nobody near to random-tick them) the brackets catch up (2026-10-26).
        BlockPos knob = null;
        for (BlockPos pos : BlockPos.betweenClosed(foot.offset(-6, 1, -6), foot.offset(6, 5, 6))) {
            if (level.getBlockState(pos).is(TreeBlocks.BRACKET_FUNGUS.get())) {
                knob = pos.immutable();
                break;
            }
        }
        helper.assertTrue(knob != null, "no bracket left to grow");
        level.setBlock(knob, TreeBlocks.BRACKET_FUNGUS.get().aged(level.getBlockState(knob).getValue(BracketFungusBlock.FACING), BracketFungusBlock.KNOB, false), 3);
        forest.update(level, t, base + 12);
        helper.assertTrue(level.getBlockState(knob).getValue(BracketFungusBlock.AGE) == BracketFungusBlock.OLD,
                "a bracket out 19 days did not catch up after the clock jumped: " + level.getBlockState(knob));
        // Any tree past its young look can rot, not only the grown (the user's report 2026-10-26); and in new land a
        // share of them already are, more of the older.
        helper.assertTrue(com.antcolonies.savanna.tree.HeartRot.canRot(new Forest.Tree("umbrella_thorn_v2", foot, 7, 0.5, TreeStage.LIVING, -1, base))
                && !com.antcolonies.savanna.tree.HeartRot.canRot(new Forest.Tree("umbrella_thorn_v2", foot, 7, 0.3, TreeStage.LIVING, -1, base))
                && !com.antcolonies.savanna.tree.HeartRot.canRot(new Forest.Tree("baobab", foot, 7, 1.0, TreeStage.LIVING, -1, base)),
                "the wrong trees can rot");
        int[] rotting = new int[2];
        int[] stages = new int[com.antcolonies.savanna.tree.HeartRot.Stage.values().length];
        for (int seed = 0; seed < 400; seed++) {
            for (int i = 0; i < 2; i++) {
                Forest.Tree n = new Forest.Tree("camel_thorn_v2", foot, seed, i == 0 ? 0.5 : com.antcolonies.savanna.tree.TreeShapes.ANCIENT, TreeStage.LIVING, -1, base);
                com.antcolonies.savanna.tree.HeartRot.newLand(n, base);
                rotting[i] += n.rotFrom != com.antcolonies.savanna.tree.HeartRot.NONE ? 1 : 0;
                stages[com.antcolonies.savanna.tree.HeartRot.stage(n, base).ordinal()]++;
            }
        }
        helper.assertTrue(rotting[0] > 60 && rotting[0] < 150 && rotting[1] > 220 && rotting[1] < 310,
                "new land's rotting trees of 400: " + rotting[0] + " young-looking (about 100), " + rotting[1] + " ancient (about 270)");
        // ... at every stage, most far gone (the user, 2026-10-26: "more variety on the trees that are rotted").
        int rotted = rotting[0] + rotting[1];
        helper.assertTrue(stages[1] > rotted / 20 && stages[2] > rotted / 10 && stages[3] > rotted / 2,
                "new land's rotting trees by stage (hidden, brackets, hollow): " + stages[1] + ", " + stages[2] + ", " + stages[3]);
        // Marked wood is the tree's own, and its mark goes with it as the wood dies or burns.
        BlockState umbrellaWound = RotMarks.marked(TreeBlocks.UMBRELLA_THORN.wood().get().defaultBlockState(), RotMarks.Mark.WOUND);
        helper.assertTrue(TreePlacer.same(umbrellaWound, TreeBlocks.UMBRELLA_THORN.wood().get().defaultBlockState()), "wounded wood is not the tree's own");
        helper.assertTrue(RotMarks.keep(umbrellaWound, TreeBlocks.BLEACHED_WOOD.get().defaultBlockState()).is(TreeBlocks.ROT_BARKS.get(2).wound().get()),
                "the wound went when the tree died");
        helper.assertTrue(TreePlacer.charred(umbrellaWound).is(TreeBlocks.ROT_BARKS.get(3).wound().get()), "the wound went in a fire");
        clearAbove(helper, foot);
        forest.forgetInside(helper.getBounds());
        helper.succeed();
    }

    /** Lights a fire on open grass next to a tree's trunk (a side not yet burning); returns the trunk block beside it. */
    private static BlockPos lightBy(GameTestHelper helper, BlockPos foot) {
        ServerLevel level = helper.getLevel();
        for (int r = 1; r <= 5; r++) {
            for (Direction d : Direction.Plane.HORIZONTAL) {
                BlockPos at = foot.relative(d, r);
                BlockPos bark = at.relative(d.getOpposite());
                BlockState b = level.getBlockState(bark);
                if (level.getBlockState(at).isAir() && b.is(TreeBlocks.TREE_WOOD) && !TreePlacer.isCharred(b)) {
                    level.setBlock(at, Blocks.FIRE.defaultBlockState(), 3);
                    return bark;
                }
            }
        }
        throw new net.minecraft.gametest.framework.GameTestAssertException("no open grass next to unburnt bark at " + foot);
    }

    /** The mean place of a shape's wood (and mud on it) from the foot (from {@code minY} up, farther out than {@code minR}). */
    private static double[] side(TreePlacer.Placed shape, int minY, int minR) {
        double sx = 0, sz = 0, n = 0;
        for (int i = 0; i < shape.size(); i++) {
            int x = shape.xs()[i], z = shape.zs()[i];
            BlockState st = shape.states()[i];
            if (shape.ys()[i] >= minY && x * x + z * z > minR * minR && (deadWood(st) || st.is(com.antcolonies.savanna.registry.SavannaBlocks.MUD_CRUST.get()))) {
                sx += x;
                sz += z;
                n++;
            }
        }
        return n == 0 ? new double[] {0, 0} : new double[] {sx / n, sz / n};
    }

    /**
     * Step 5: a dead baobab slumps, becomes a wet fibre heap, a dried heap, and then is gone: nothing of it left and its
     * record ended. And a dead tree of new land (written in as a mud-climbed snag) gets a death day inside that stage, so
     * it goes on from there; a saved and loaded dead tree is the same.
     */
    @GameTest(template = "arena", timeoutTicks = 300, skyAccess = true)
    public static void aDeadBaobabSlumpsIntoAHeapAndIsGone(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        grassland(helper);
        Forest.shapesAtOnce = true;
        Forest forest = Forest.get(level);
        long base = Forest.today(level);
        long seed = 21;
        com.antcolonies.savanna.tree.TreeKind kind = TreePlacer.kind("baobab");
        BlockPos foot = helper.absolutePos(new BlockPos(MIDDLE, SURFACE, MIDDLE));
        Forest.Tree t = forest.add(new Forest.Tree("baobab", foot, seed, 1.0, TreeStage.LIVING, -1, base));
        forest.update(level, t, base);
        helper.assertTrue(t.placedAge == 1.0, "the grown baobab was not placed");
        forest.kill(t, base, "test");
        java.util.EnumSet<TreeStage> seen = java.util.EnumSet.noneOf(TreeStage.class);
        int firstDry = -1, lastDry = Integer.MAX_VALUE;
        for (double time = base + 1; time <= base + 60; time += 0.5) {
            forest.update(level, t, (long) Math.floor(time), time);
            if (forest.at(foot) != t) {
                break;
            }
            double d = time - base;
            TreeStage want = TreeLife.deadStage(kind, seed, d);
            helper.assertTrue(t.stage == want && t.placedStage == want, "day " + d + ": " + t.stage.id + ", not " + want.id);
            if (want == TreeStage.HEAP_DRY) {
                // Step 5b: the dried heap shrinks from the top as it goes.
                int dry = countAround(level, foot, 0, 20, b -> b.is(TreeBlocks.BAOBAB_FIBRE.get()));
                helper.assertTrue(dry <= lastDry, "the dried heap grew: " + dry + " after " + lastDry);
                firstDry = firstDry < 0 ? dry : firstDry;
                lastDry = dry;
            }
            if (seen.add(want) && want == TreeStage.HEAP) {
                int heap = countAround(level, foot, 0, 20, b -> b.is(TreeBlocks.BAOBAB_FIBRE.get()));
                helper.assertTrue(heap > 50, "the fibre heap is only " + heap + " blocks");
                int standing = countAround(level, foot, 12, 40, b -> b.is(TreeBlocks.TREE_WOOD));
                helper.assertTrue(standing == 0, standing + " baobab wood blocks still stand over the heap");
            }
        }
        helper.assertTrue(seen.containsAll(java.util.List.of(TreeStage.SLUMP, TreeStage.HEAP, TreeStage.HEAP_DRY)), "stages seen: " + seen);
        helper.assertTrue(forest.at(foot) == null, "the dried heap was never gone");
        helper.assertTrue(lastDry < firstDry, "the dried heap did not shrink: " + firstDry + " blocks at first, " + lastDry + " at the end");
        int left = countAround(level, foot, 0, 30, b -> b.is(TreeBlocks.BAOBAB_FIBRE.get()) || b.is(TreeBlocks.TREE_WOOD));
        helper.assertTrue(left == 0, left + " blocks of the dead baobab are left");
        // A dead tree of new land: a mud-climbed snag, its death day worked out inside that stage.
        BlockPos other = helper.absolutePos(new BlockPos(10, SURFACE, 10));
        Forest.Tree snag = forest.add(new Forest.Tree("camel_thorn_v2", other, 33, 0.8, TreeStage.MUD, -1, base));
        helper.assertTrue(snag.dead() && snag.died == Forest.DIED_UNKNOWN, "a new land snag is not dead");
        forest.update(level, snag, base);
        helper.assertTrue(snag.died <= base && snag.stage == TreeStage.MUD && snag.placedStage == TreeStage.MUD,
                "the new land snag's death day " + (snag.died - base) + " moved it to " + snag.stage.id);
        Forest.Tree copy = Forest.Tree.load(snag.save());
        helper.assertTrue(copy.died == snag.died && copy.placedStage == snag.placedStage && copy.lived == snag.lived,
                "a saved and loaded dead tree differs");
        clearAbove(helper, foot);
        forest.forgetInside(helper.getBounds());
        helper.succeed();
    }

    /**
     * Review round 7's tree book. A tree living many missed days at once counts the branches under its crown once, not
     * once a day (R7-1: a hitch as each big tree's land came back). A tree of new land still on the waiting list when the
     * world closes goes into the book (R7-15: it stood frozen for good). A falling tree does not break a termite mound
     * (R7-11, the user: the log rests on it), though it still smashes other soft things.
     */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void missedDaysCountBranchesOnceNewLandTreesAreKeptAndMoundsStopAFall(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        grassland(helper);
        Forest.shapesAtOnce = true;
        Forest forest = Forest.get(level);
        long base = Forest.today(level);
        BlockPos foot = helper.absolutePos(new BlockPos(MIDDLE, SURFACE, MIDDLE));
        Forest.Tree t = forest.add(new Forest.Tree("umbrella_thorn_v2", foot, 11, 1.0, TreeStage.LIVING, -1, base));
        forest.update(level, t, base);
        helper.assertTrue(t.placedAge == 1.0, "the grown tree was not placed");
        int before = com.antcolonies.savanna.tree.BranchShedding.counts;
        forest.update(level, t, base + 40);
        int counted = com.antcolonies.savanna.tree.BranchShedding.counts - before;
        TreePlacer.Placed upright = TreePlacer.placed("umbrella_thorn_v2", 11, 1.0, TreeStage.LIVING);
        int lying = com.antcolonies.savanna.tree.BranchShedding.lyingUnder(level, foot, upright);
        helper.assertTrue(counted <= 1, "40 missed days counted the ground under the crown " + counted + " times");
        helper.assertTrue(lying >= 1 && lying <= com.antcolonies.savanna.tree.BranchShedding.MAX_UNDER_TREE, lying + " branches lie under it after 40 days");

        BlockPos late = helper.absolutePos(new BlockPos(6, SURFACE, 6));
        Forest.queue(level, "camel_thorn_v2", late, 5, 0.5, TreeStage.LIVING);
        helper.assertTrue(forest.at(late) == null, "the waiting tree is in the book before its time");
        Forest.closing(level);
        helper.assertTrue(forest.at(late) != null, "a tree of new land was lost as the world closed");
        // A tree read from its chunk's own record (after a crash the book never had it): taken in while it stands,
        // left out when nothing stands on its foot (its record ended long ago).
        BlockPos standing = helper.absolutePos(new BlockPos(10, SURFACE, 6));
        BlockPos gone = helper.absolutePos(new BlockPos(12, SURFACE, 6));
        level.setBlock(standing, Blocks.ACACIA_LOG.defaultBlockState(), 2);
        level.setBlock(gone, Blocks.AIR.defaultBlockState(), 2);
        Forest.found(level, "camel_thorn_v2", standing, 6, 0.5, TreeStage.LIVING);
        Forest.found(level, "camel_thorn_v2", gone, 7, 0.5, TreeStage.LIVING);
        // (nor where only the branch lies that a little one left as it died: each load of its land dropped one more, BUGS 659)
        BlockPos branch = helper.absolutePos(new BlockPos(14, SURFACE, 6)), own = helper.absolutePos(new BlockPos(16, SURFACE, 6));
        level.setBlock(branch, com.antcolonies.savanna.registry.SavannaBlocks.FALLEN_BRANCH.get().defaultBlockState(), 2);
        level.setBlock(own, com.antcolonies.savanna.registry.ShepherdBlocks.FALLEN_BRANCH.get().defaultBlockState(), 2);
        Forest.found(level, "camel_thorn_v2", branch, 8, 0.2, TreeStage.LIVING);
        Forest.found(level, "shepherds_tree", own, 9, 0.2, TreeStage.LIVING);
        Forest.closing(level);
        helper.assertTrue(forest.at(branch) == null && forest.at(own) == null, "a dead little tree came back into the book from the branch it left");
        helper.assertTrue(forest.at(standing) != null, "a standing tree the book did not know was not written in from its chunk");
        helper.assertTrue(forest.at(gone) == null, "a tree long gone came back into the book from its chunk's record");
        level.setBlock(standing, Blocks.AIR.defaultBlockState(), 2);

        BlockPos spot = helper.absolutePos(new BlockPos(8, SURFACE + 3, 8));
        for (var block : List.of(com.antcolonies.savanna.registry.SavannaBlocks.TERMITE_MOUND.get(), com.antcolonies.savanna.registry.SavannaBlocks.FUNGUS_COMB.get(),
                com.antcolonies.savanna.registry.SavannaBlocks.TERMITE_SPIRE.get(), com.antcolonies.savanna.registry.SavannaBlocks.TERMITE_TUNNEL.get())) {
            level.setBlock(spot, block.defaultBlockState(), 2);
            helper.assertTrue(!TreeFall.smashes(level, spot, level.getBlockState(spot)), "a falling tree breaks " + block.getDescriptionId());
        }
        level.setBlock(spot, Blocks.GLASS.defaultBlockState(), 2);
        helper.assertTrue(TreeFall.smashes(level, spot, level.getBlockState(spot)), "a falling tree no longer smashes glass");
        level.setBlock(spot, Blocks.AIR.defaultBlockState(), 2);
        clearAbove(helper, foot);
        forest.forgetInside(helper.getBounds());
        helper.succeed();
    }

    /**
     * Review R7-16: a rot-killed log lying up the side of a bowl crumbles away whole. The columns' tops were taken from
     * the log's flat-ground shape, so where the land lifted the log its upper wood was left hanging over the pulp.
     */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void aRottenLogLyingUpASlopeCrumblesAwayWhole(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        grassland(helper);
        for (int x = 0; x < 65; x++) {
            for (int z = 0; z < 65; z++) {
                int h = (int) Math.min(12, Math.floor(Math.max(0, Math.hypot(x - MIDDLE, z - MIDDLE) - 3) * 0.6));
                for (int y = 0; y < h; y++) {
                    BlockPos at = helper.absolutePos(new BlockPos(x, SURFACE + y, z));
                    level.setBlock(at.below(), Blocks.DIRT.defaultBlockState(), 2);
                    level.setBlock(at, Blocks.GRASS_BLOCK.defaultBlockState(), 2);
                }
            }
        }
        Forest.shapesAtOnce = true;
        Forest forest = Forest.get(level);
        long base = Forest.today(level);
        BlockPos foot = helper.absolutePos(new BlockPos(MIDDLE, SURFACE, MIDDLE));
        Forest.Tree t = forest.add(new Forest.Tree("umbrella_thorn_v2", foot, 11, 1.0, TreeStage.FALLEN, -1, base));
        t.died = base - 400;
        t.cause = "rot";
        t.rotFrom = base - 500;
        forest.update(level, t, base);
        helper.assertTrue(t.placedStage == TreeStage.FALLEN && com.antcolonies.savanna.tree.HeartRot.diedOfRot(t), "no rot-killed log lies in the bowl");
        java.util.function.Predicate<BlockState> wood = b -> b.is(TreeBlocks.TREE_WOOD) || b.getBlock() instanceof com.antcolonies.savanna.block.TreeBranchBlock;
        int lifted = 0;
        for (BlockPos pos : BlockPos.betweenClosed(foot.offset(-50, 3, -50), foot.offset(50, 30, 50))) {
            lifted += wood.test(level.getBlockState(pos)) ? 1 : 0;
        }
        helper.assertTrue(lifted > 8, "the log does not lie up the bowl's side: " + lifted + " wood blocks 3 or more over its foot");
        for (int sec = 0; sec < 4000 && forest.all().contains(t); sec++) {
            forest.crumble(level, t);
        }
        helper.assertTrue(!forest.all().contains(t), "the rotted log never finished crumbling: " + t.crumbled + " columns");
        int left = 0;
        StringBuilder where = new StringBuilder();
        for (BlockPos pos : BlockPos.betweenClosed(foot.offset(-50, 0, -50), foot.offset(50, 30, 50))) {
            if (wood.test(level.getBlockState(pos))) {
                left++;
                if (where.length() < 300) {
                    BlockPos d = pos.subtract(foot);
                    where.append(" ").append(d.getX()).append(",").append(d.getY()).append(",").append(d.getZ());
                }
            }
        }
        helper.assertTrue(left == 0, left + " blocks of wood were left hanging where the rotted log lay:" + where);
        clearAbove(helper, foot);
        forest.forgetInside(helper.getBounds());
        helper.succeed();
    }
}

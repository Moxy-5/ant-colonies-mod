package com.antcolonies.savanna.gametest;

import static com.antcolonies.savanna.gametest.TermiteMoundTests.MIDDLE;
import static com.antcolonies.savanna.gametest.TermiteMoundTests.SURFACE;

import java.util.Map;

import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.NestPlan;
import com.antcolonies.gametest.TestScenes;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.DeadCombBlock;
import com.antcolonies.savanna.block.FungusCombBlock;
import com.antcolonies.savanna.colony.DeadMounds;
import com.antcolonies.savanna.colony.MoundPlan;
import com.antcolonies.savanna.colony.NewLandMounds;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.entity.TermiteKingEntity;
import com.antcolonies.savanna.tree.Forest;
import com.antcolonies.savanna.worldgen.TermiteMoundStructure;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The termite mounds of new land (M8 step 1b, {@code colony/NewLandMounds}): each kind put in on flat ground as world
 * generation would, and checked as it stands.
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class TermiteNewLandTests {
    /**
     * The whole 65-block arena flat ground (room for the dead tree beside a full mound), the dead tree's foot and low parts
     * fenced inside it (a cathedral's foot reaches about 12 and its tree stands up to 30 past that, past the arena's
     * side: only places inside are taken).
     */
    private static void flatArena(GameTestHelper helper) {
        TestScenes.shapeGround(helper, 65, (x, z) -> 0);
        net.minecraft.world.phys.AABB b = helper.getBounds();
        NewLandMounds.fenceForTests(new net.minecraft.world.level.levelgen.structure.BoundingBox((int) b.minX, (int) b.minY, (int) b.minZ,
                (int) b.maxX - 1, (int) b.maxY - 1, (int) b.maxZ - 1));
    }

    /**
     * Like {@link #flatArena}, but past 12 blocks from the middle the land rolls gently, up and down by 1 to 2 blocks as
     * savanna does ({@code docs/BUGS.md} 81: in the user's world 16 mounds of 21 found no room for their dead tree, as a
     * trunk's foot on ground rising a block beside it counted as "in the way"); flat round the mound itself.
     */
    private static void rollingArena(GameTestHelper helper) {
        TestScenes.shapeGround(helper, 65, (x, z) -> {
            double fade = Math.max(0, Math.min(1, (Math.hypot(x - 32, z - 32) - 12) / 6.0));
            return (int) Math.round(fade * (1.3 * Math.sin(x * 0.4) + 1.3 * Math.sin(z * 0.33 + 1)));
        });
        net.minecraft.world.phys.AABB b = helper.getBounds();
        NewLandMounds.fenceForTests(new net.minecraft.world.level.levelgen.structure.BoundingBox((int) b.minX, (int) b.minY, (int) b.minZ,
                (int) b.maxX - 1, (int) b.maxY - 1, (int) b.maxZ - 1));
    }

    /**
     * The dead wood for the raids, part 3: a dead tree beside the mound, 10 to 30 blocks past its foot (the user's ask,
     * 2026-10-25), in the tree book (dead), its wood in the world.
     */
    private static void deadTreeIsThere(GameTestHelper helper, NewLandMounds book, BlockPos center) {
        ServerLevel level = helper.getLevel();
        BlockPos foot = book.lastDeadTreeForTests();
        helper.assertTrue(foot != null, "no dead tree by the mound");
        double off = Math.sqrt(foot.distSqr(new BlockPos(center.getX(), foot.getY(), center.getZ())));
        int reach = book.lastDeadTreeReachForTests();
        helper.assertTrue(off >= reach + NewLandMounds.DEAD_TREE_NEAREST - 1 && off <= reach + NewLandMounds.DEAD_TREE_FARTHEST + 1,
                "the dead tree stands " + Math.round(off) + " blocks from the mound's middle, " + Math.round(off - reach) + " past its foot (it reaches " + reach + ")");
        Forest.Tree tree = Forest.get(level).at(foot);
        helper.assertTrue(tree != null && !tree.living(), "the dead tree at " + foot.toShortString() + " is not a dead tree in the tree book");
        long wood = BlockPos.betweenClosedStream(foot.offset(-20, -2, -20), foot.offset(20, 20, 20))
                .filter(pos -> deadTreeWood(level.getBlockState(pos))).count();
        helper.assertTrue(wood >= 10, "only " + wood + " blocks of dead wood by the mound");
    }

    /**
     * Whether the colony's works reach the dead wood at {@code wood}: a gallery piece or new tunnel dug out to it, or a
     * runway of mud from a hole near it (the way real Macrotermes feed at wood near a hole).
     */
    private static boolean galleryNear(GameTestHelper helper, Colony colony, BlockPos wood) {
        com.antcolonies.colony.FoodWays ways = colony.nest().foodWays();
        java.util.function.Predicate<BlockPos> ofIt = food -> near(food, wood, 16) // (any block of the same dead tree: the far log and the tree stand well apart)
                && deadTreeWood(helper.getLevel().getBlockState(food));
        return ways.getRunways().stream().anyMatch(r -> ofIt.test(r.food())) || ways.getNewTunnels().stream().anyMatch(t -> ofIt.test(t.food()));
    }

    /** A dead tree's wood: the new acacias' dead trunk (new land's acacias since the remake's step 8), or today's bleached logs. */
    private static boolean deadTreeWood(net.minecraft.world.level.block.state.BlockState state) {
        return state.getBlock() instanceof com.antcolonies.savanna.block.AcaciaDeadTrunkBlock
                || state.getBlock() instanceof com.antcolonies.savanna.block.DeadTreeWoodBlock;
    }

    private static boolean near(BlockPos a, BlockPos b, double within) {
        return Math.hypot(a.getX() - b.getX(), a.getZ() - b.getZ()) <= within;
    }

    private static BlockPos middle(GameTestHelper helper) {
        return helper.absolutePos(new BlockPos(MIDDLE, SURFACE, MIDDLE));
    }

    /**
     * A full living colony: the queen, swollen, and the king together in the royal chamber; hundreds of workers and
     * their soldiers in the numbers; the nest dug; comb in the gardens; the mound near full height; its builders' time
     * waiting to grow the galleries out of sight; a dead tree beside it, in the tree book and known to the colony (the
     * dead wood for the raids, part 3). A second mound 20 blocks off is refused (too near). Then its galleries reach the
     * dead tree, 10 to 30 blocks past the mound's foot, and big dead wood 30 past it.
     */
    @GameTest(template = "arena", timeoutTicks = 9000, skyAccess = true)
    public static void aFullColonyOfNewLandIsAWholeLivingColony(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TestScenes.deepGround(helper);
        NewLandMounds book = NewLandMounds.get(level);
        flatArena(helper);
        BlockPos at = helper.absolutePos(new BlockPos(32, SURFACE, 32)); // (the arena's middle: room all round for the dead tree)
        Colony colony = book.put(level, at, NewLandMounds.pickFor("full", 0, 1234L));
        NewLandMounds.fenceForTests(null);
        helper.assertTrue(colony != null, "no colony put in");
        deadTreeIsThere(helper, book, colony.getCenter());
        BlockPos wood = book.lastDeadWoodForTests();
        helper.assertTrue(wood != null && colony.foodMap().knows(wood, null), "the living colony does not know its dead tree's wood");
        helper.assertTrue(colony.getQueen(level) != null, "no queen");
        NestPlan.Chamber home = colony.nest().getHomeChamber(level);
        helper.assertTrue(home != null, "no royal chamber");
        helper.assertTrue(level.getBlockState(home.center()).isAir(), "the royal chamber is not dug");
        helper.assertTrue(colony.getQueen(level).blockPosition().distManhattan(home.center()) <= 3,
                "the queen is at " + colony.getQueen(level).blockPosition().toShortString() + ", not in her chamber at " + home.center().toShortString());
        int kings = level.getEntitiesOfClass(TermiteKingEntity.class, new AABB(home.center()).inflate(4),
                king -> colony.getId().equals(king.getColonyId())).size();
        helper.assertTrue(kings == 1, kings + " kings by the queen");
        helper.assertTrue(colony.getMemberCount() >= 200, "only " + colony.getMemberCount() + " members");
        long comb = colony.nest().getGardenCells(level).stream()
                .filter(cell -> level.getBlockState(cell).getBlock() instanceof FungusCombBlock).count();
        helper.assertTrue(comb >= 4, "only " + comb + " garden cells hold comb");
        int stood = TermiteMoundTests.highest(TermiteMoundTests.snapshot(level, colony.getCenter()), colony.getCenter());
        helper.assertTrue(stood >= 26, "the mound stands only " + stood + " tall");
        helper.assertTrue(colony.building().hasWork(), "no builders' time left for the galleries");
        Colony second = book.put(level, at.offset(20, 0, 0), NewLandMounds.pickFor("young", 0, 99L));
        helper.assertTrue(second == null, "a second colony put in 20 blocks off");
        // Then the galleries grown as the builders' time grows them out of sight (dug at once here), the colony living on
        // (a way it found no route to yet is tried again after 5 minutes): a piece or a runway goes out to the dead tree's
        // wood, and to big dead wood as far as a dead tree may stand, 30 past the cathedral's foot between two arms
        // (toward the arena's corner; 27 blocks of bleached log the colony knows).
        int reach = book.lastDeadTreeReachForTests();
        double diagonal = (reach + NewLandMounds.DEAD_TREE_FARTHEST) / Math.sqrt(2);
        BlockPos far = new BlockPos(colony.getCenter().getX() + (int) Math.round(diagonal), helper.absolutePos(new BlockPos(0, SURFACE, 0)).getY(),
                colony.getCenter().getZ() + (int) Math.round(diagonal));
        helper.assertTrue(far.getX() <= (int) helper.getBounds().maxX - 3 && far.getZ() <= (int) helper.getBounds().maxZ - 3,
                "the farthest dead wood at " + far.toShortString() + " is past the arena");
        boolean farPut = level.getBlockState(far).isAir();
        if (farPut) {
            for (BlockPos log : BlockPos.betweenClosed(far.offset(-1, 0, -1), far.offset(1, 2, 1))) {
                level.setBlock(log, com.antcolonies.savanna.registry.TreeBlocks.BLEACHED_LOG.get().defaultBlockState(), 3);
            }
            colony.foodMap().learn(far);
        }
        level.getServer().tickRateManager().setTickRate(2000.0F);
        com.antcolonies.savanna.colony.Galleries galleries = com.antcolonies.savanna.colony.Galleries.of(colony);
        helper.onEachTick(() -> {
            for (NestPlan.ForagingTunnel tunnel : colony.foragingHoles().tunnels(level)) {
                for (BlockPos cell : galleries.digCells(tunnel)) {
                    if (!com.antcolonies.colony.Nest.isDugOut(level, cell)) {
                        level.setBlock(cell, Blocks.AIR.defaultBlockState(), 3);
                    }
                }
            }
            if (helper.getTick() % 20 == 0) {
                galleries.growNow(level);
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(galleryNear(helper, colony, wood), "no gallery out to the dead tree's wood at " + wood.toShortString() + " ("
                    + Math.round(Math.sqrt(wood.distSqr(new BlockPos(colony.getCenter().getX(), wood.getY(), colony.getCenter().getZ())))) + " blocks out):"
                    + galleries.describe(level) + colony.foragingHoles().whyNoRunway(level, wood));
            helper.assertTrue(!farPut || galleryNear(helper, colony, far), "no gallery out to the big dead wood at " + far.toShortString() + " ("
                    + Math.round(Math.sqrt(far.distSqr(new BlockPos(colony.getCenter().getX(), far.getY(), colony.getCenter().getZ())))) + " blocks out):"
                    + galleries.describe(level));
            // The dead wood for the raids, part 5: the living colony ends with a feeding spot fed at by day (a gallery
            // under dead wood or a runway of mud sheeting closed all round), what a Matabele raid needs (looked at every
            // 2 seconds: the count looks at the mud round each spot).
            helper.assertTrue(helper.getTick() % 40 == 0, "(the feeding spots are counted every 2 seconds)");
            java.util.List<com.antcolonies.savanna.colony.FeedingSpots.Spot> spots = com.antcolonies.savanna.colony.FeedingSpots.of(level, colony);
            helper.assertTrue(com.antcolonies.savanna.colony.FeedingSpots.byDay(spots) >= 1, "no feeding spot fed at by day: " + spots);
        });
    }

    /**
     * Review R5-59: beside a grown colony the builders' time runs the galleries' step every second
     * ({@code BuildLife.growGalleries} into {@code GalleryCatchUp.growNow}), and it started the new-holes check by hand
     * each time ("food first"), though once the web has used up its length nothing grows: measured 2026-11-28, the step
     * took 1.2 to 1.9 ms on average, about 1 ms of it the check, every second, for the same answer. A full living colony
     * of new land grows its galleries out (dug at once) till no step plans a piece, with known logs past the web's
     * reach. Then 200 more steps, one a tick: the check runs only on its own clock (every 10 seconds, about once here),
     * not with every step; the steps' time goes to the log.
     */
    @GameTest(template = "arena", timeoutTicks = 12000, skyAccess = true)
    public static void aGrownWebsGalleryStepDoesNotAskForFoodEverySecond(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TestScenes.deepGround(helper);
        NewLandMounds book = NewLandMounds.get(level);
        flatArena(helper);
        Colony colony = book.put(level, helper.absolutePos(new BlockPos(32, SURFACE, 32)), NewLandMounds.pickFor("full", 0, 1234L));
        NewLandMounds.fenceForTests(null);
        helper.assertTrue(colony != null, "no colony put in");
        // known dead wood past the web's reach, in each corner of the arena (the grown colony's usual state)
        int[][] corners = {{3, 3}, {3, 61}, {61, 3}, {61, 61}};
        for (int[] corner : corners) {
            BlockPos log = helper.absolutePos(new BlockPos(corner[0], SURFACE, corner[1]));
            level.setBlock(log, com.antcolonies.savanna.registry.TreeBlocks.BLEACHED_LOG.get().defaultBlockState(), 3);
            colony.foodMap().learn(log);
        }
        com.antcolonies.savanna.colony.Galleries galleries = com.antcolonies.savanna.colony.Galleries.of(colony);
        int[] still = {0};
        int[] steps = {0};
        int[] checksBefore = {-1};
        long[] timed = {0, 0, 0}; // count, total ns, most ns
        helper.onEachTick(() -> {
            for (NestPlan.ForagingTunnel tunnel : colony.foragingHoles().tunnels(level)) {
                for (BlockPos cell : galleries.digCells(tunnel)) {
                    if (!com.antcolonies.colony.Nest.isDugOut(level, cell)) {
                        level.setBlock(cell, Blocks.AIR.defaultBlockState(), 3);
                    }
                }
            }
            if (still[0] < 20) {
                int[] grown = galleries.growNow(level);
                steps[0]++;
                still[0] = grown[0] == 0 ? still[0] + 1 : 0;
                return;
            }
            if (checksBefore[0] < 0) {
                checksBefore[0] = colony.foragingHoles().checksRunForTests();
            }
            if (timed[0] < 200) {
                long started = System.nanoTime();
                galleries.growNow(level);
                long took = System.nanoTime() - started;
                timed[0]++;
                timed[1] += took;
                timed[2] = Math.max(timed[2], took);
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(timed[0] >= 200, "still growing: " + steps[0] + " steps, " + galleries.describe(level));
            int checks = colony.foragingHoles().checksRunForTests() - checksBefore[0];
            SavannaMod.LOGGER.info("[R5-59] grown in {} steps; 200 steps with nothing to grow: {} ms on average, {} ms at most, {} new-holes check(s) run",
                    steps[0], String.format("%.3f", timed[1] / 1.0e6 / timed[0]), String.format("%.3f", timed[2] / 1.0e6), checks);
            helper.assertTrue(checks <= 3, "the new-holes check ran " + checks + " times in 200 steps with nothing to grow (its own clock: every 200 ticks)");
        });
    }

    /**
     * docs/BUGS.md 146: a colony new land puts in far from every player goes away before its first second here. The brain
     * must still know its queen is in her chamber and its garden holds comb (one last look as it goes away), or no nurse
     * feeds the royal pair while away and they starve.
     */
    @GameTest(template = "arena", timeoutTicks = 600, skyAccess = true)
    public static void aColonyOfNewLandBornFarFromPlayersKnowsItsQueenAndGarden(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TestScenes.deepGround(helper);
        flatArena(helper);
        Colony colony = NewLandMounds.get(level).put(level, helper.absolutePos(new BlockPos(32, SURFACE, 32)), NewLandMounds.pickFor("half", 0, 4321L));
        NewLandMounds.fenceForTests(null);
        helper.assertTrue(colony != null, "no colony put in");
        // Far at once, before the colony's first second (as in a world: nobody within 64 blocks when it goes in).
        colony.away().setOnForTests(true);
        colony.away().setFarForTests(true);
        colony.away().setNearForTests(false);
        colony.away().setGraceForTests(40L);
        com.antcolonies.savanna.colony.FungusGarden garden = colony.part(SavannaParts.FUNGUS_GARDEN).orElseThrow();
        helper.succeedWhen(() -> {
            helper.assertTrue(colony.away().isAway(level), "not away yet");
            helper.assertTrue(colony.life().queenHomeAsSeen(), "away, the brain thinks the queen is out of her chamber (no nurse would feed her)");
            int layers = garden.freshKnown() + garden.ripeKnown() + garden.oldKnown();
            helper.assertTrue(layers > 0, "away, the brain knows no comb in the garden (no nurse food, no nodules growing)");
        });
    }

    /**
     * The way world generation hands a place over: queued, its mound's shape grown in the background while it waits, then
     * put in on a look, quickly (the game never stops for the second the growing takes).
     */
    @GameTest(template = "arena", timeoutTicks = 400, skyAccess = true)
    public static void aQueuedMoundIsGrownAsideThenPutInQuickly(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TestScenes.deepGround(helper);
        BlockPos middle = middle(helper);
        NewLandMounds.queue(level, middle, NewLandMounds.pickFor("half", 0, 4321L));
        helper.succeedWhen(() -> {
            Colony colony = ColonyManager.get(level).getColonies().stream()
                    .filter(c -> c.getCenter().closerThan(middle, 3)).findFirst().orElse(null);
            if (colony == null) {
                MoundPlan.awaitGrowingForTests(10_000); // (the test server's ticks outrun the second of growing: BUGS 73)
            }
            helper.assertTrue(colony != null, "not put in yet");
            double millis = NewLandMounds.get(level).lastMillisForTests();
            helper.assertTrue(millis < 400, "putting it in took " + millis + " ms");
            // Its dead tree goes in on its own once its land is loaded, after the mound (docs/plans/savanna-loading.md).
            helper.assertTrue(NewLandMounds.get(level).treesWaitingForTests() == 0, "its dead tree still waits");
        });
    }

    /**
     * Review R5-54: a gallery block no termite digs (a player's cobblestone and glass put into a piece) does not stop
     * the web: the other tips grow on. Before, every block of every piece had to be dug out first, for ever.
     */
    @GameTest(template = "arena", timeoutTicks = 3000, skyAccess = true, batch = "newLandBlockedGallery")
    public static void aGalleryBlockNoTermiteDigsDoesNotStopTheWeb(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TestScenes.deepGround(helper);
        flatArena(helper);
        Colony colony = NewLandMounds.get(level).put(level, helper.absolutePos(new BlockPos(32, SURFACE, 32)), NewLandMounds.pickFor("half", 0, 4324L));
        NewLandMounds.fenceForTests(null);
        helper.assertTrue(colony != null, "no colony put in");
        level.getServer().tickRateManager().setTickRate(2000.0F);
        com.antcolonies.savanna.colony.Galleries galleries = com.antcolonies.savanna.colony.Galleries.of(colony);
        java.util.Set<BlockPos> blocked = new java.util.HashSet<>();
        int[] armsThen = {-1};
        helper.onEachTick(() -> {
            if (armsThen[0] < 0 && galleries.arms().size() >= 3) {
                NestPlan.ForagingTunnel last = galleries.arms().get(galleries.arms().size() - 1);
                java.util.List<BlockPos> cells = galleries.digCells(last);
                if (cells.size() >= 3) {
                    blocked.add(cells.get(cells.size() / 2));
                    blocked.add(cells.get(cells.size() / 2 + 1));
                    level.setBlock(cells.get(cells.size() / 2), Blocks.COBBLESTONE.defaultBlockState(), 3);
                    level.setBlock(cells.get(cells.size() / 2 + 1), Blocks.GLASS.defaultBlockState(), 3);
                    armsThen[0] = galleries.arms().size();
                }
            }
            for (NestPlan.ForagingTunnel tunnel : colony.foragingHoles().tunnels(level)) {
                for (BlockPos cell : galleries.digCells(tunnel)) {
                    if (!blocked.contains(cell) && !com.antcolonies.colony.Nest.isDugOut(level, cell)) {
                        level.setBlock(cell, Blocks.AIR.defaultBlockState(), 3);
                    }
                }
            }
            if (helper.getTick() % 20 == 0) {
                galleries.growNow(level);
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(armsThen[0] >= 0, "no piece blocked yet (" + galleries.arms().size() + " pieces)");
            helper.assertTrue(galleries.arms().size() >= armsThen[0] + 3, "the web stopped at " + galleries.arms().size()
                    + " pieces (" + armsThen[0] + " when one was blocked):" + galleries.describe(level));
        });
    }

    /**
     * Review R5-7: the biggest mounds new land has, a full living one and an old dead hump, go in the way world
     * generation hands them over without a hitch (the test above times a half mound).
     */
    @GameTest(template = "arena", timeoutTicks = 600, skyAccess = true, batch = "newLandFull")
    public static void aFullLivingMoundOfNewLandGoesInQuickly(GameTestHelper helper) {
        putInQuickly(helper, NewLandMounds.pickFor("full", 0, 4322L), NewLandMounds.pickFor("full", 0, 4332L));
    }

    @GameTest(template = "arena", timeoutTicks = 600, skyAccess = true, batch = "newLandHump")
    public static void anOldDeadHumpOfNewLandGoesInQuickly(GameTestHelper helper) {
        putInQuickly(helper, NewLandMounds.pickFor("dead", 120, 4323L), NewLandMounds.pickFor("dead", 120, 4333L));
    }

    /**
     * A first mound of the same kind goes in at the arena's side and is not timed: the first of a sitting takes 300 to
     * 400 ms, nearly all of it Java loading and warming the code (measured 2026-11-27), which no mound after it pays.
     */
    private static void putInQuickly(GameTestHelper helper, com.antcolonies.savanna.worldgen.TermiteMoundStructure.Pick first,
            com.antcolonies.savanna.worldgen.TermiteMoundStructure.Pick timed) {
        ServerLevel level = helper.getLevel();
        TestScenes.deepGround(helper);
        TestScenes.shapeGround(helper, 65, (x, z) -> 0);
        NewLandMounds book = NewLandMounds.get(level);
        int before = book.putInForTests();
        boolean[] second = new boolean[1];
        NewLandMounds.queue(level, helper.absolutePos(new BlockPos(11, SURFACE, 32)), first);
        helper.succeedWhen(() -> {
            int put = book.putInForTests() - before;
            if (put >= 1 && !second[0]) {
                second[0] = true;
                NewLandMounds.queue(level, helper.absolutePos(new BlockPos(53, SURFACE, 32)), timed);
            }
            if (put < 2) {
                MoundPlan.awaitGrowingForTests(10_000);
            }
            helper.assertTrue(put >= 2, "only " + put + " of the two put in yet");
            double millis = book.lastMillisForTests();
            helper.assertTrue(millis < QUICK_MILLIS, "putting it in took " + millis + " ms (" + book.lastLapsForTests() + ")");
        });
    }

    /**
     * What one mound may take to put in: a game tick is 50 ms; the test servers run six at once on one PC, so the
     * check allows four ticks (my pick; measured alone, warm: a half mound 31 ms, an old hump 77 ms).
     */
    private static final double QUICK_MILLIS = 200;

    /**
     * Review R8-11: a place world generation hands over just before the world closes (no tick left to look at it) still
     * reaches the world's book, and nothing of this world is left behind for the next world opened in the same sitting.
     */
    @GameTest(template = "arena", timeoutTicks = 40, skyAccess = true)
    public static void aMoundHandedOverAsTheWorldClosesIsNotLost(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        NewLandMounds book = NewLandMounds.get(level);
        // Far off, in land that is never loaded here: it waits in the book and no mound is ever put in.
        BlockPos far = middle(helper).offset(1_000_000, 0, 0);
        NewLandMounds.queue(level, far, NewLandMounds.pickFor("half", 0, 811L));
        helper.assertFalse(book.waitsForTests(far), "the place is in the book before any look");
        NewLandMounds.closing(level);
        boolean kept = book.waitsForTests(far);
        book.dropForTests(far);
        helper.assertTrue(kept, "a place handed over as the world closed was lost");
        helper.assertTrue(NewLandMounds.stillWaiting(level, far, 4) == 0, "a place stayed behind for the next world");
        helper.succeed();
    }

    /** A freshly dead mound (1 day): no colony left, the dead mound in the book, the spires still standing, Xylaria on the comb. */
    @GameTest(template = "arena", timeoutTicks = 200, skyAccess = true)
    public static void aFreshDeadMoundOfNewLandStillStands(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TestScenes.deepGround(helper);
        NewLandMounds book = NewLandMounds.get(level);
        Colony fresh = book.put(level, middle(helper), NewLandMounds.pickFor("dead", 1, 77L));
        helper.assertTrue(fresh != null, "no fresh dead mound put in");
        BlockPos center = fresh.getCenter();
        helper.assertTrue(ColonyManager.get(level).getColony(fresh.getId()) == null, "the colony of a dead mound lives on");
        DeadMounds.DeadMound dead = DeadMounds.get(level).get(fresh.getId());
        helper.assertTrue(dead != null, "no dead mound in the book");
        helper.assertTrue(Math.abs(dead.days(level) - 1) < 0.2, "the dead mound is " + dead.days(level) + " days dead, not 1");
        Map<BlockPos, BlockState> whole = TermiteMoundTests.snapshot(level, center);
        int stood = TermiteMoundTests.highest(whole, center);
        helper.assertTrue(stood >= 20, "a mound a day dead stands only " + stood + " tall");
        boolean xylaria = BlockPos.betweenClosedStream(center.offset(-12, -12, -12), center.offset(12, 0, 12))
                .anyMatch(pos -> level.getBlockState(pos).getBlock() instanceof DeadCombBlock);
        helper.assertTrue(xylaria, "no Xylaria on the dead comb");
        helper.succeed();
    }

    /**
     * An old hump (120 days dead): low and grassy, its trees in the tree book, an aardvark's burrow open at its foot; its
     * dead tree found on the gently rolling land round it ({@code docs/BUGS.md} 81).
     */
    @GameTest(template = "arena", timeoutTicks = 200, skyAccess = true)
    public static void anOldHumpOfNewLandIsGrassyWithTreesAndABurrow(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TestScenes.deepGround(helper);
        NewLandMounds book = NewLandMounds.get(level);
        long seed = 3L; // (woods: 1 + 3 mod 3 = a thicket)
        rollingArena(helper);
        Colony old = book.put(level, helper.absolutePos(new BlockPos(32, SURFACE, 32)), NewLandMounds.pickFor("dead", 120, seed)); // (the arena's middle: room all round for the dead tree)
        NewLandMounds.fenceForTests(null);
        helper.assertTrue(old != null, "no old hump put in");
        deadTreeIsThere(helper, book, old.getCenter());
        BlockPos center = old.getCenter();
        int hump = TermiteMoundTests.highest(TermiteMoundTests.snapshot(level, center), center);
        helper.assertTrue(hump >= 1 && hump <= 6, "an old hump stands " + hump + " tall");
        long grass = BlockPos.betweenClosedStream(center.offset(-9, -1, -9), center.offset(9, 8, 9))
                .filter(pos -> level.getBlockState(pos).hasProperty(com.antcolonies.savanna.block.DryGrassBlock.GROWTH)
                        && level.getBlockState(pos).getValue(com.antcolonies.savanna.block.DryGrassBlock.GROWTH) == com.antcolonies.savanna.block.DryGrassBlock.Growth.LUSH).count();
        helper.assertTrue(grass >= 20, "only " + grass + " lush grass on the hump");
        helper.assertTrue(!book.lastTreesForTests().isEmpty(), "no trees on the hump (pick " + TermiteMoundStructure.THICKET + ")");
        for (BlockPos foot : book.lastTreesForTests()) {
            helper.assertTrue(Forest.get(level).at(foot) != null, "the tree at " + foot.toShortString() + " is not in the tree book");
        }
        BlockPos mouth = book.lastBurrowForTests();
        helper.assertTrue(mouth != null, "no aardvark burrow");
        helper.assertTrue(level.getBlockState(mouth).isAir() && level.getBlockState(mouth.above()).isAir(),
                "the burrow's mouth at " + mouth.toShortString() + " is not open");
        helper.succeed();
    }

    /**
     * The same old hump on the gold grass plains (the user, 2026-12-13: thorns rare out there, so that one tree sticks out
     * in a big field): no trees on it, and the dead wood by it a fallen log, low in the grass, still the termites' food.
     */
    @GameTest(template = "arena", timeoutTicks = 200, skyAccess = true)
    public static void aMoundOfTheGoldPlainsHasALogAndNoStandingTree(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TestScenes.deepGround(helper);
        NewLandMounds book = NewLandMounds.get(level);
        BlockPos middle = helper.absolutePos(new BlockPos(32, SURFACE, 32));
        String was = level.getBiome(middle).unwrapKey().orElseThrow().location().toString();
        DryGroundTests.land(helper, "antcolonies:dry_savanna");
        rollingArena(helper);
        Colony old = book.put(level, middle, NewLandMounds.pickFor("dead", 120, 3L)); // (woods: a thicket, as above)
        NewLandMounds.fenceForTests(null);
        DryGroundTests.land(helper, was);
        helper.assertTrue(old != null, "no old hump put in");
        deadTreeIsThere(helper, book, old.getCenter());
        Forest.Tree log = Forest.get(level).at(book.lastDeadTreeForTests());
        helper.assertTrue(log.stage == com.antcolonies.savanna.tree.TreeStage.FALLEN, "a " + log.kind + " stands (" + log.stage.id + ") by a mound of the plains");
        helper.assertTrue(book.lastTreesForTests().isEmpty(), book.lastTreesForTests().size() + " trees on a hump of the plains");
        helper.succeed();
    }
}

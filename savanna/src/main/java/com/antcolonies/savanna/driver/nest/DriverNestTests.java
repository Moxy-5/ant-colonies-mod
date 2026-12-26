package com.antcolonies.savanna.driver.nest;

import java.util.function.Consumer;

import com.antcolonies.colony.Caste;
import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.driver.life.DriverColonies;
import com.antcolonies.savanna.driver.life.DriverQueenGoal;
import com.antcolonies.savanna.entity.DriverAntEntity;
import com.antcolonies.savanna.entity.DriverAntQueenEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The driver ants' nest and its digging (docs/plans/driver-ants-game/nest-plan.md, section 9): what could break unseen. A
 * box of soil with a tree on it stands in for the land; they dig {@link #PACE} times as quickly as in the game.
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class DriverNestTests {
    private static final int PACE = 6;
    private static final int MOST = 24000;

    /** A box of soil, a tree on its middle, and 20 driver ants with their queen that begin to dig there. */
    private static Colony arrive(GameTestHelper helper, long seed, int ants) {
        DriverHome.pace = PACE;
        for (int x = 12; x < 53; x++) {
            for (int z = 12; z < 53; z++) {
                for (int y = 1; y < 8; y++) {
                    helper.setBlock(x, y, z, y == 7 ? Blocks.GRASS_BLOCK : Blocks.DIRT);
                }
            }
        }
        for (int y = 8; y < 12; y++) {
            helper.setBlock(32, y, 32, Blocks.ACACIA_LOG);
        }
        ServerLevel level = helper.getLevel();
        DriverPlan plan = null;
        String why = "";
        for (int t = 0; t < 4 && plan == null; t++) {
            Direction front = Direction.from2DDataValue((int) (seed + t & 3));
            plan = DriverSite.at(level, helper.absolutePos(new BlockPos(32, 8, 32)), front, (seed & 1) == 0, seed);
            why = DriverSite.whyNot(level, helper.absolutePos(new BlockPos(32, 8, 32)), front, (seed & 1) == 0, seed);
        }
        helper.assertTrue(plan != null, "no nest fits: " + why);
        BlockPos from = plan.waitPlace().relative(plan.front(), 3);
        Colony colony = DriverColonies.make(level, new Vec3(from.getX() + 0.5, helper.absolutePos(new BlockPos(0, 8, 0)).getY(), from.getZ() + 0.5), plan, ants, false);
        helper.assertTrue(colony != null, "no colony");
        return colony;
    }

    private static DriverHome home(Colony colony) {
        return DriverHome.of(colony).orElseThrow();
    }

    private static boolean liesHome(GameTestHelper helper, Colony colony) {
        return home(colony).roomReady() && colony.getQueen(helper.getLevel()) instanceof DriverAntQueenEntity queen && DriverQueenGoal.liesAt(queen, home(colony).plan());
    }

    /** Every cube that was dug lies on a pile, on the heap, or is on its way there; and nobody is caught in the ground. */
    private static void nothingLost(GameTestHelper helper, Colony colony) {
        int[] soil = home(colony).soilCount();
        long carried = colony.population().realMembers(helper.getLevel()).stream().filter(a -> a instanceof DriverAntEntity ant && ant.getCarriedBlock() != null).count();
        int away = soil[0] - soil[1] - soil[2] - soil[3];
        helper.assertTrue(away >= 0 && away <= carried * DriverScoop.load(DriverAntEntity.Build.SOLDIER) * PACE, "dug " + soil[0] + " cubes, " + soil[1] + " on piles, " + soil[2] + " on the heap, " + soil[3]
                + " lost, and " + carried + " ants carry");
        helper.assertTrue(soil[3] <= soil[0] / 20, soil[3] + " of " + soil[0] + " cubes found no way to the heap");
        helper.assertTrue(home(colony).freed() == 0, home(colony).freed() + " ants were caught in the ground and had to be set free");
    }

    /** Nobody down there stands in the soil three seconds in a row (the rescue's count does not see those who are buried in a slope). */
    private static void nobodyBuried(GameTestHelper helper, Colony colony, java.util.Map<java.util.UUID, Integer> since) {
        if (helper.getTick() % 20 != 0) {
            return;
        }
        for (var member : colony.population().realMembers(helper.getLevel())) {
            boolean in = member instanceof DriverAntEntity ant && !ant.isClimbing() && !ant.isPassenger() && ant.getNavigator().getTunnelPose() == null && ant.getY() < home(colony).highest() - 0.01
                    && !helper.getLevel().noCollision(ant, ant.getBoundingBox().deflate(1.0E-3));
            int seconds = in ? since.merge(member.getUUID(), 1, Integer::sum) : 0;
            if (!in) {
                since.remove(member.getUUID());
            }
            helper.assertTrue(seconds < 4, "an ant stands in the soil at " + member.position() + " and does not come out");
        }
    }

    private static void end(GameTestHelper helper, Colony colony) {
        ColonyManager.get(helper.getLevel()).kill(helper.getLevel(), colony);
        helper.succeed();
    }

    private static void untilHome(GameTestHelper helper, Colony colony, Consumer<Colony> then) {
        boolean[] done = {false};
        helper.onEachTick(() -> {
            if (!done[0] && helper.getTick() % 20 == 0 && liesHome(helper, colony)) {
                done[0] = true;
                then.accept(colony);
            }
            if (!done[0] && helper.getTick() == MOST - 100) {
                helper.fail("no room yet: " + home(colony).describe(helper.getLevel()));
            }
        });
    }

    /** Twenty arrive, dig the first slope and the start of the room, and the queen lies down in it; the soil is on the heap. */
    @GameTest(template = "arena", timeoutTicks = MOST, skyAccess = true)
    public static void twentyDigTheFirstRoomAndTheQueenLiesInIt(GameTestHelper helper) {
        Colony colony = arrive(helper, 21L, 20);
        untilHome(helper, colony, c -> {
            nothingLost(helper, c);
            // (the tree's roots came out as the soil went: the curtain will hang on them)
            int roots = 0;
            for (int x = -1; x <= 0; x++) {
                roots += helper.getLevel().getBlockState(home(c).plan().cell(x, DriverPlan.UPPER, 0)).is(com.antcolonies.savanna.registry.RootBlocks.TREE_ROOTS.get()) ? 1 : 0;
            }
            helper.assertTrue(roots > 0, "no roots hang in the room");
            end(helper, c);
        });
    }

    /** Saved and loaded in the middle of a block, with soil on a pile: it goes on as before. */
    @GameTest(template = "arena", timeoutTicks = MOST, skyAccess = true)
    public static void theDiggingGoesOnAfterASaveInTheMiddleOfIt(GameTestHelper helper) {
        Colony colony = arrive(helper, 34L, 20);
        boolean[] saved = {false};
        java.util.Map<java.util.UUID, Integer> buried = new java.util.HashMap<>();
        helper.onEachTick(() -> {
            nobodyBuried(helper, colony, buried);
            int[] soil = home(colony).soilCount();
            // (in the middle of a swipe: the cubes are out of the wall, their bits still seem to stand in it)
            if (!saved[0] && soil[0] > 100 && soil[1] > 0 && !home(colony).halfway().isEmpty()) {
                saved[0] = true;
                CompoundTag tag = new CompoundTag();
                home(colony).save(tag);
                home(colony).load(tag);
                int[] back = home(colony).soilCount();
                helper.assertTrue(java.util.Arrays.equals(soil, back), "the soil came back as " + java.util.Arrays.toString(back) + ", not " + java.util.Arrays.toString(soil));
            }
        });
        untilHome(helper, colony, c -> {
            helper.assertTrue(saved[0], "never saved");
            nothingLost(helper, c);
            end(helper, c);
        });
    }

    /** Again and again one is called away in the middle of her swipe: no soil is lost, every piece is finished, no edge stays standing. */
    @GameTest(template = "arena", timeoutTicks = MOST, skyAccess = true)
    public static void noSoilIsLostWhenTheyStopInTheMiddleOfASwipe(GameTestHelper helper) {
        Colony colony = arrive(helper, 21L, 20);
        int[] stopped = {0};
        java.util.Map<java.util.UUID, Integer> buried = new java.util.HashMap<>();
        helper.onEachTick(() -> {
            nobodyBuried(helper, colony, buried);
            if (helper.getTick() % 7 == 0 && !liesHome(helper, colony)) {
                for (DriverHome.Place place : home(colony).halfway()) {
                    home(colony).leave(helper.getLevel(), place);
                    stopped[0]++;
                }
            }
        });
        untilHome(helper, colony, c -> {
            helper.assertTrue(stopped[0] > 20, "only " + stopped[0] + " were stopped");
            nothingLost(helper, c);
            int ragged = home(c).raggedLeft(helper.getLevel());
            helper.assertTrue(ragged == 0, ragged + " cubes of ragged edge still stand at finished pieces");
            end(helper, c);
        });
    }

    /** A digger with too much soil behind her calls and others come; again and again one is called away with her arms half full: no soil is lost. */
    @GameTest(template = "arena", timeoutTicks = MOST, skyAccess = true)
    public static void whoCallsIsHelpedAndHalfALoadIsNeverLost(GameTestHelper helper) {
        Colony colony = arrive(helper, 21L, 20);
        int[] stopped = {0};
        helper.onEachTick(() -> {
            if (helper.getTick() % 90 == 0 && !liesHome(helper, colony)) {
                stopped[0] += home(colony).callsAScooperAway() ? 1 : 0;
            }
        });
        untilHome(helper, colony, c -> {
            helper.assertTrue(home(c).helped() > 0, "nobody was called");
            helper.assertTrue(stopped[0] > 0, "nobody was called away with her arms half full");
            nothingLost(helper, c);
            end(helper, c);
        });
    }

    /** The player goes away before the room is done: when somebody is back it is dug, its soil lies outside, and she lies in it. */
    @GameTest(template = "arena", timeoutTicks = 4000, skyAccess = true)
    public static void theRoomIsDoneWhenThePlayerComesBack(GameTestHelper helper) {
        Colony colony = arrive(helper, 55L, 20);
        boolean[] away = {false};
        helper.onEachTick(() -> {
            if (!away[0] && helper.getTick() >= 280 && (helper.getTick() == 380 || !home(colony).halfway().isEmpty())) { // (in the middle of a swipe)
                away[0] = true;
                home(colony).tickAway(helper.getLevel());
            }
        });
        helper.runAfterDelay(400, () -> helper.assertTrue(home(colony).roomReady(), "not dug: " + home(colony).describe(helper.getLevel())));
        helper.runAfterDelay(500, () -> helper.succeedWhen(() -> {
            helper.assertTrue(liesHome(helper, colony), "the queen does not lie in her room: " + home(colony).describe(helper.getLevel()));
            helper.assertTrue(colony.getCount(Caste.WORKER) == 20, colony.getCount(Caste.WORKER) + " workers left of 20");
            helper.assertTrue(home(colony).raggedLeft(helper.getLevel()) == 0, home(colony).raggedLeft(helper.getLevel()) + " cubes of ragged edge still stand");
            ColonyManager.get(helper.getLevel()).kill(helper.getLevel(), colony);
        }));
    }

    /** A stone in the way of the room: they dig round it, she still gets her place, nobody is caught. */
    @GameTest(template = "arena", timeoutTicks = MOST, skyAccess = true)
    public static void aStoneInTheRoomStopsNobody(GameTestHelper helper) {
        Colony colony = arrive(helper, 8L, 20);
        DriverPlan plan = home(colony).plan();
        int far = plan.firstHole() == DriverPlan.LEFT ? DriverPlan.X1 : DriverPlan.X0;
        helper.getLevel().setBlockAndUpdate(plan.cell(far, DriverPlan.UPPER, DriverPlan.Z0), Blocks.STONE.defaultBlockState());
        untilHome(helper, colony, c -> {
            helper.assertTrue(home(c).freed() == 0, "ants were caught");
            end(helper, c);
        });
    }

    /** With a window in the front wall they grow from 20 to 110: the second hole opens and the columns behind the glass are dug. */
    @GameTest(template = "arena", timeoutTicks = MOST, skyAccess = true)
    public static void aGrowingColonyDigsTheRestBehindTheWindow(GameTestHelper helper) {
        Colony colony = arrive(helper, 13L, 20);
        home(colony).cutNow(helper.getLevel(), 20);
        DriverWindow.glass(helper.getLevel(), home(colony).plan());
        home(colony).glaze(helper.getLevel());
        colony.population().addNewMembers(Caste.WORKER, helper.getLevel().getGameTime() - colony.profile().worker().nurseUntilTicks(), 95);
        boolean[] done = {false};
        helper.onEachTick(() -> {
            if (done[0] || helper.getTick() % 40 != 0) {
                return;
            }
            DriverHome home = home(colony);
            if (home.holeOpen(1 - home.plan().firstHole()) && home.toDig(helper.getLevel()) == 0) {
                done[0] = true;
                helper.assertTrue(home.openRoom().getZsize() > 2.9 && home.openRoom().getXsize() > 3.9, "the room is only " + home.openRoom());
                helper.assertTrue(liesHome(helper, colony), "the queen lies in her place no more");
                nothingLost(helper, colony);
                end(helper, colony);
            } else if (helper.getTick() > 12000) { // (it takes about 6000; the way to the second hole is over a thousand, DriverHeadway)
                helper.fail(home.describe(helper.getLevel()));
            }
        });
    }

    // ---------------------------------------------------------------- the show, by command

    private static final BlockPos ASKS = new BlockPos(32, 2, 20);

    private static void flat(GameTestHelper helper) {
        for (int x = 10; x < 55; x++) {
            for (int z = 10; z < 50; z++) {
                helper.setBlock(x, 1, z, Blocks.DIRT);
            }
        }
    }

    /** As a player standing (or flying) there and looking south types it. 0: refused. */
    private static int typed(GameTestHelper helper, BlockPos from, String command) {
        ServerLevel level = helper.getLevel();
        try {
            return level.getServer().getCommands().getDispatcher().execute(command, level.getServer().createCommandSourceStack().withLevel(level)
                    .withPosition(Vec3.atBottomCenterOf(helper.absolutePos(from))).withRotation(net.minecraft.world.phys.Vec2.ZERO).withSuppressedOutput());
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            helper.fail(command + ": " + e.getMessage());
            return 0;
        }
    }

    private static java.util.List<Colony> here(GameTestHelper helper) {
        return ColonyManager.get(helper.getLevel()).getColonies().stream().filter(c -> c.getCenter().closerThan(helper.absolutePos(ASKS), 40)).toList();
    }

    /** A chest in the way: refused, the chest and the older colony stay. Else the new nest takes the old one's place, at the same height, with one queen and one curtain. */
    @GameTest(template = "arena", timeoutTicks = 400, skyAccess = true)
    public static void theShowTakesNoChestAndTellsWhomItReplaces(GameTestHelper helper) {
        flat(helper);
        ServerLevel level = helper.getLevel();
        BlockPos chest = new BlockPos(41, 2, 34);
        helper.setBlock(chest, Blocks.CHEST);
        ((net.minecraft.world.Container) level.getBlockEntity(helper.absolutePos(chest))).setItem(3, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND));
        Runnable untouched = () -> helper.assertTrue(level.getBlockEntity(helper.absolutePos(chest)) instanceof net.minecraft.world.Container c && c.getItem(3).is(net.minecraft.world.item.Items.DIAMOND),
                "the chest was emptied");
        for (String command : new String[] {"antcolonies driver show 20 4", "antcolonies curtain room"}) {
            helper.assertTrue(typed(helper, ASKS, command) == 0, command + " was not refused");
            untouched.run();
            helper.assertBlockPresent(Blocks.AIR, new BlockPos(32, 2, 27));
        }
        helper.setBlock(chest, Blocks.AIR);
        // the bank brings the soil: a nest fits into it whatever its seed
        BlockPos foot = helper.absolutePos(ASKS.south(6));
        DriverShow.build(level, foot, Direction.NORTH, -1, 1L);
        for (long seed = 0; seed < 60; seed++) {
            BlockPos ground = foot.above(4).south(DriverPlan.GLASS_Z);
            helper.assertTrue(DriverSite.at(level, ground, Direction.NORTH, true, seed) != null || DriverSite.at(level, ground, Direction.NORTH, false, seed) != null,
                    "no nest fits with seed " + seed + ": " + DriverSite.whyNot(level, ground, Direction.NORTH, true, seed));
        }
        helper.assertTrue(typed(helper, ASKS.north(), "antcolonies curtain room") == 1, "no room"); // (a look at a queen with nobody, one block off)
        helper.assertTrue(typed(helper, ASKS, "antcolonies driver show 20 4") == 1, "no show");
        Colony old = here(helper).get(0);
        int high = home(old).plan().ground().getY();
        helper.setBlock(chest, Blocks.CHEST);
        ((net.minecraft.world.Container) level.getBlockEntity(helper.absolutePos(chest))).setItem(3, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND));
        helper.assertTrue(typed(helper, ASKS, "antcolonies driver show 150 5") == 0, "the second show was not refused");
        untouched.run();
        helper.assertTrue(here(helper).equals(java.util.List.of(old)), "the old colony was ended for nothing");
        helper.setBlock(chest, Blocks.AIR);
        helper.runAfterDelay(60, () -> {
            helper.assertTrue(typed(helper, ASKS.above(9), "antcolonies driver show 70 5") == 1, "no second show");
            helper.assertTrue(here(helper).size() == 1 && here(helper).get(0) != old, here(helper).size() + " colonies are there");
            helper.assertTrue(home(here(helper).get(0)).plan().ground().getY() == high, "the second bank stands higher or lower than the first");
        });
        helper.runAfterDelay(110, () -> { // (from on top of the bank, and somebody's hut of our own planks in the way)
            BlockPos top = ASKS.offset(0, 4, 11);
            helper.setBlock(new BlockPos(24, 2, 34), com.antcolonies.savanna.registry.TreeBlocks.BAOBAB_PLANKS.get());
            helper.assertTrue(typed(helper, top, "antcolonies driver show 30 5") == 0, "planks were not seen");
            helper.setBlock(new BlockPos(24, 2, 34), Blocks.AIR);
            helper.assertTrue(typed(helper, top, "antcolonies driver show 30 5") == 1, "no third show");
            helper.assertTrue(home(here(helper).get(0)).plan().ground().getY() == high, "from on top of the bank the next one is built higher");
        });
        helper.runAfterDelay(200, () -> {
            net.minecraft.world.phys.AABB about = new net.minecraft.world.phys.AABB(foot).inflate(30.0);
            int queens = level.getEntitiesOfClass(DriverAntQueenEntity.class, about).size(), curtains = level.getEntitiesOfClass(com.antcolonies.savanna.curtain.LivingCurtain.class, about).size();
            helper.assertTrue(queens == 1 && curtains == 1, queens + " queens and " + curtains + " curtains");
            end(helper, here(helper).get(0));
        });
    }

    /** Somebody looks in at the window: those held as numbers come in by the slopes, none appears in the room before his eyes. */
    @GameTest(template = "arena", timeoutTicks = 2000, skyAccess = true)
    public static void theNumbersComeInByTheSlopesWhileSomebodyLooksIn(GameTestHelper helper) {
        flat(helper);
        ServerLevel level = helper.getLevel();
        helper.assertTrue(typed(helper, ASKS, "antcolonies driver show 40 4") == 1, "no show");
        Colony colony = here(helper).get(0);
        DriverPlan plan = home(colony).plan();
        colony.population().setViewersForTests(java.util.List.of(plan.point(0.0, 1.2, 4.5)));
        colony.population().setOnForTests(true);
        java.util.Set<java.util.UUID> known = new java.util.HashSet<>();
        colony.population().realMembers(level).forEach(ant -> known.add(ant.getUUID()));
        helper.assertTrue(known.size() >= 40, "only " + known.size() + " real at once");
        colony.population().addNewMembers(Caste.WORKER, level.getGameTime() - colony.profile().worker().nurseUntilTicks(), 20);
        helper.onEachTick(() -> {
            for (var ant : colony.population().realMembers(level)) {
                if (known.add(ant.getUUID())) {
                    int[] at = plan.local(ant.blockPosition());
                    helper.assertTrue(at[0] < DriverPlan.X0 || at[0] > DriverPlan.X1, "one appeared in the room at " + java.util.Arrays.toString(at));
                }
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(known.size() >= 60, "only " + known.size() + " of 60 have come out");
            ColonyManager.get(level).kill(level, colony);
        });
    }

    /** A slope of theirs that is broken away is made good; a pit dug where the second hole is only planned stays a pit, and a torch stays a torch. */
    @GameTest(template = "arena", timeoutTicks = 1200, skyAccess = true)
    public static void slopesAreMendedOnlyWhereTheyDug(GameTestHelper helper) {
        Colony colony = arrive(helper, 21L, 20);
        ServerLevel level = helper.getLevel();
        home(colony).cutNow(level, 20);
        DriverPlan plan = home(colony).plan();
        int first = plan.firstHole(), second = 1 - first;
        BlockPos broken = plan.ramp(first, 1), torch = plan.ramp(first, 0);
        for (int n = 1; n < plan.ramps(second); n++) {
            for (BlockPos at = plan.ramp(second, n); at.getY() < plan.ground().getY(); at = at.above()) {
                level.setBlockAndUpdate(at, Blocks.AIR.defaultBlockState());
            }
        }
        level.setBlockAndUpdate(broken, Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(torch, Blocks.TORCH.defaultBlockState());
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(level.getBlockState(broken).getBlock() instanceof com.antcolonies.block.SoilRampBlock, "the broken slope is not mended"))
                .thenIdle(200).thenExecute(() -> {
                    helper.assertTrue(level.getBlockState(torch).is(Blocks.TORCH), "the torch is gone");
                    for (int n = 1; n < plan.ramps(second); n++) {
                        helper.assertTrue(level.getBlockState(plan.ramp(second, n)).isAir(), "a slope came up in the pit");
                    }
                    ColonyManager.get(level).kill(level, colony);
                }).thenSucceed();
    }
}

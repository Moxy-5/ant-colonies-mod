package com.antcolonies.savanna.gametest;

import static com.antcolonies.gametest.TestScenes.SURFACE;

import java.util.ArrayList;
import java.util.List;

import com.antcolonies.colony.Colony;
import com.antcolonies.gametest.CrowdWatch;
import com.antcolonies.gametest.TestAnts;
import com.antcolonies.gametest.TestClock;
import com.antcolonies.gametest.IdleWatch;
import com.antcolonies.gametest.TestScenes;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.watch.GeneralRules;
import com.antcolonies.watch.Watch;
import com.antcolonies.savanna.colony.NewLandMounds;
import com.antcolonies.savanna.colony.PreyPile;
import com.antcolonies.savanna.colony.Raid;
import com.antcolonies.savanna.colony.Raids;
import com.antcolonies.savanna.colony.Scouts;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.command.MatabeleCommands;
import com.antcolonies.savanna.entity.MatabeleEntity;
import com.antcolonies.savanna.entity.MatabeleLoads;
import com.antcolonies.savanna.entity.TermiteSoldierEntity;
import com.antcolonies.savanna.entity.TermiteWorkerEntity;
import com.antcolonies.savanna.species.SavannaNumbers;
import com.antcolonies.savanna.registry.SavannaBlocks;
import com.antcolonies.savanna.registry.SavannaEntities;
import com.antcolonies.savanna.registry.TreeBlocks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * M8 step 3, the Matabele raids ({@code colony.Raids}). Step 3a, the scouts; step 3b, the column ({@code colony.Raid});
 * step 3c, home with the prey (the stung termites carried home onto the prey pile, the empty raid spreading out, limpers).
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class MatabeleRaidTests {
    /**
     * BUGS 354: an ant going home walks each walk to its end before it takes the next place. Its place is asked afresh
     * every tick (a little ahead of it along the trail); taking each new answer at once, a walk was dropped and begun
     * again every block or two, and where the answer jumped (beside a bend, at the trail's end) an ant on the lip of a
     * step began the step again for good. Here: one sent home along a trail with a bend drops no walk under way.
     */
    @GameTest(template = "arena", timeoutTicks = 3000, skyAccess = true, batch = "matabele_way_home")
    public static void anAntGoingHomeWalksEachWalkToItsEnd(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int middle = TestScenes.MIDDLE;
        TestScenes.deepGround(helper);
        TestClock.still(helper, 13.0); // (between the raid hours: no scout's find starts a raid)
        MatabeleScenes.deadMound(helper, middle, middle);
        Colony colony = MatabeleScenes.colony(helper, middle + 9, middle, 30);
        Raids raids = colony.part(SavannaParts.RAIDS).orElseThrow();
        List<BlockPos> line = new ArrayList<>();
        for (int i = 8; i <= 34; i++) { // (the nest end first: east along the row, then slanting off south)
            line.add(helper.absolutePos(new BlockPos(middle + i, SURFACE + 1, middle + Math.max(0, i - 20))));
        }
        MatabeleEntity[] out = new MatabeleEntity[1];
        BlockPos[] walking = new BlockPos[1];
        int[] walks = {0}, dropped = {0};
        helper.onEachTick(() -> {
            if (helper.getTick() < 5) {
                return;
            }
            if (out[0] == null) {
                out[0] = com.antcolonies.gametest.TestIsolation.insectsOf(level, colony, MatabeleEntity.class).stream()
                        .filter(mob -> mob.nestCaste() != null && mob.isAlive() && !raids.scouts().isScouting(mob.getUUID()))
                        .findFirst().orElse(null);
                helper.assertTrue(out[0] != null, "the colony has no real worker that is no scout");
                BlockPos end = line.get(line.size() - 1);
                raids.trails().lay(level, colony.getCenter(), end, line, level.getGameTime(), false);
                out[0].teleportTo(end.getX() + 0.5, end.getY(), end.getZ() + 0.5);
                raids.sendHome(level, out[0], "test");
                helper.assertTrue(raids.isGoingHome(out[0].getUUID()), "the ant out in the field was not sent home");
                return;
            }
            if (!raids.isGoingHome(out[0].getUUID())) {
                return;
            }
            BlockPos goal = out[0].getNavigator().isDone() ? null : out[0].getNavigator().getGoal();
            if (goal != null && !goal.equals(walking[0])) {
                walks[0]++;
                // (a walk that ended and the next begun in one tick is no drop: a dropped one's end was still far off)
                if (walking[0] != null && Math.sqrt(out[0].blockPosition().distSqr(walking[0])) > 3.0) {
                    dropped[0]++;
                }
            }
            walking[0] = goal;
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(out[0] != null && out[0].isAlive() && !raids.isGoingHome(out[0].getUUID()),
                    "the ant sent home along the trail is not home yet (" + walks[0] + " walks, " + dropped[0] + " dropped; at "
                            + (out[0] == null ? "?" : out[0].blockPosition().toShortString()) + ", the nest " + colony.getCenter().toShortString() + ")");
            helper.assertTrue(walks[0] >= 3, "it was to come home along the trail in several walks, not " + walks[0]);
            helper.assertTrue(dropped[0] == 0, dropped[0] + " of its " + walks[0] + " walks home were dropped under way for a new one");
        });
    }

    /** The nest's middle in this scene (away from the arena's edges, so every slice round it has ground). */
    private static final int NEST = 20;

    /**
     * A raider crippled on the march (3 legs gone) leaves the column and limps home along the trail by itself;
     * M8 step 3S: so does one badly wounded (below 40 percent of its health, every leg kept).
     * (The raid rewrite, 2026-11-24: this was the empty raid's test too, a raid to a log the termites had left, which
     * spread out round the spot and came home empty. No raid sets out to such a spot any more, and a spot that empties
     * on the march means a short look and home: both are scenes of {@code MatabeleRaidChainTests}. The termites stay
     * here, so the raid attacks and the checks below stand.)
     * The raid code review, finding 4: a survival player stands on the entrance while the raid forms: raiders milling
     * there are called away to defend the nest, stay in the column and rejoin it once the player is gone, and at the
     * spot the raid's own fight orders stand (the nest's defence never ends them).
     */
    @GameTest(template = "arena", timeoutTicks = 14000, skyAccess = true, batch = "matabele_raids")
    public static void aLimperFollowsTheTrailHomeAndRaidersCalledToDefendRejoinTheRaid(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        level.getServer().tickRateManager().setTickRate(2000.0F);
        TestScenes.shapeGround(helper, 45, (x, z) -> 0);
        Colony dead = MatabeleScenes.deadMound(helper, NEST, NEST);
        List<TermiteWorkerEntity> feeding = MatabeleScenes.feedingUnderALog(helper, 36, NEST + 4);
        BlockPos at = feeding.get(0).blockPosition();
        Colony colony = MatabeleScenes.colony(helper, NEST + 6, NEST, 20);
        Raids raids = colony.part(SavannaParts.RAIDS).orElse(null);
        helper.assertTrue(raids != null, "a Matabele colony has no raids part");
        Raid[] column = {null};
        Raids.Find[] find = {null};
        MatabeleEntity[] limper = {null};
        MatabeleEntity[] wounded = {null};
        int[] columnOrders = {0};
        net.minecraft.server.level.ServerPlayer player = MatabeleDefenceTests.survivalPlayer(helper);
        MatabeleDefenceTests.stand(player, colony.getCenter().offset(0, 0, 40));
        helper.onEachTick(() -> {
            Raid raid = column[0];
            if (raid != null && raid.stage() == Raid.Stage.ATTACK && raid.attackedAt() >= 0 && level.getGameTime() - raid.attackedAt() >= 40) {
                int holding = 0;
                for (java.util.UUID id : raid.members()) {
                    if (level.getEntity(id) instanceof MatabeleEntity ant && raid.fightsForTheColumn(ant)) {
                        holding++;
                    }
                }
                columnOrders[0] = Math.max(columnOrders[0], holding);
            }
        });
        helper.startSequence()
                .thenIdle(40)
                .thenExecute(() -> {
                    BlockPos entrance = colony.getCenter();
                    MatabeleEntity scout = colony.population().realMembers(level).stream()
                            .filter(ant -> ant instanceof MatabeleEntity matabele && matabele.hasMajorBody() && !raids.scouts().isScouting(ant.getUUID()))
                            .map(ant -> (MatabeleEntity) ant)
                            .findFirst().orElse(null);
                    helper.assertTrue(scout != null, "no real major to be the scout");
                    List<BlockPos> trail = new ArrayList<>();
                    int steps = (int) Math.ceil(Math.hypot(at.getX() - entrance.getX(), at.getZ() - entrance.getZ()) / 2.0);
                    for (int i = 0; i <= steps; i++) {
                        double t = i / (double) steps;
                        int x = entrance.getX() + (int) Math.round((at.getX() - entrance.getX()) * t);
                        int z = entrance.getZ() + (int) Math.round((at.getZ() - entrance.getZ()) * t);
                        trail.add(level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                                new BlockPos(x, entrance.getY(), z)));
                    }
                    Raid raid = raids.raidForTests(level, at, 2, trail, scout.getUUID());
                    helper.assertTrue(raid != null, "no raid set out; " + raids.describe(level));
                    column[0] = raid;
                    find[0] = raid.find();
                    MatabeleDefenceTests.stand(player, MatabeleDefenceTests.beside(level, colony.getCenter())); // (on the entrance as it forms)
                })
                .thenWaitUntil(() -> helper.assertTrue(column[0].members().stream().anyMatch(column[0]::isDrafted),
                        "no raider milling at the entrance was called to defend the nest; " + raids.describe(level) + column[0].describe()))
                .thenExecute(() -> {
                    helper.assertTrue(column[0].stage() == Raid.Stage.MUSTER || column[0].stage() == Raid.Stage.MARCH_OUT,
                            "the raid was at " + column[0].stage() + " when its raiders were called to defend");
                    MatabeleDefenceTests.stand(player, colony.getCenter().offset(0, 0, 40)); // (gone: the defence ends)
                })
                .thenWaitUntil(() -> helper.assertTrue(column[0].members().stream().noneMatch(column[0]::isDrafted),
                        "a raider called to defend did not come back to the column; " + column[0].describe()))
                .thenWaitUntil(() -> helper.assertTrue(column[0].stage() == Raid.Stage.MARCH_OUT
                        && level.getEntity(column[0].leader()) instanceof MatabeleEntity leader && column[0].alongOut(leader.blockPosition()) > 6.0,
                        "the column is not well out on the march yet; " + raids.describe(level)))
                .thenExecute(() -> {
                    Raid raid = column[0];
                    for (java.util.UUID id : raid.members()) {
                        if (!id.equals(raid.leader()) && level.getEntity(id) instanceof MatabeleEntity ant && ant.isAlive()) {
                            if (limper[0] == null) {
                                limper[0] = ant;
                            } else {
                                wounded[0] = ant;
                                break;
                            }
                        }
                    }
                    helper.assertTrue(limper[0] != null && wounded[0] != null, "no two raiders to cripple and to wound");
                    limper[0].setLostLegsForTests(0b000111, 0);
                    wounded[0].setHealth(wounded[0].getMaxHealth() * 0.3F);
                    helper.assertTrue(wounded[0].badlyWounded() && wounded[0].fightsNoMore(), "a raider at 30 percent health should fight no more");
                })
                .thenWaitUntil(() -> helper.assertTrue(raids.isGoingHome(limper[0].getUUID()),
                        "the crippled raider was not sent limping home; " + raids.describe(level)))
                .thenWaitUntil(() -> helper.assertTrue(!wounded[0].isAlive() || raids.isGoingHome(wounded[0].getUUID())
                        || !column[0].members().contains(wounded[0].getUUID()),
                        "the badly wounded raider was not sent home; " + raids.describe(level)))
                .thenWaitUntil(() -> helper.assertTrue(raids.column() == null, "the raid is not home yet; " + raids.describe(level)))
                .thenExecute(() -> {
                    Raid raid = column[0];
                    helper.assertTrue(raid.cameHome() >= 1, "nobody came home with the column: " + raid.endedWhy());
                    helper.assertTrue(raid.wentToNumbers() == 0, raid.wentToNumbers() + " raider(s) of a raid in sight went over to the numbers: " + raid.endedWhy());
                    helper.assertTrue(columnOrders[0] >= 1, "at the spot no raider held the raid's own fight order (the nest's defence ended them?)");
                    SavannaMod.LOGGER.info("[empty raid test] home at {}: {}", helper.getTick(), raids.describe(level));
                })
                .thenWaitUntil(() -> helper.assertTrue(!limper[0].isAlive() || !raids.isGoingHome(limper[0].getUUID()),
                        "the limper is still on its way home, at " + limper[0].blockPosition().toShortString()))
                .thenWaitUntil(() -> helper.assertTrue(!wounded[0].isAlive() || !raids.isGoingHome(wounded[0].getUUID()),
                        "the wounded raider is still on its way home, at " + wounded[0].blockPosition().toShortString()))
                .thenExecute(() -> {
                    if (limper[0].isAlive()) {
                        BlockPos entrance = colony.getCenter();
                        helper.assertTrue(flat(limper[0].blockPosition(), entrance) <= 9.0 || colony.nest().isInside(level, limper[0].blockPosition()),
                                "the limper gave up short of home, at " + limper[0].blockPosition().toShortString());
                    }
                    if (wounded[0].isAlive()) {
                        BlockPos entrance = colony.getCenter();
                        helper.assertTrue(flat(wounded[0].blockPosition(), entrance) <= 9.0 || colony.nest().isInside(level, wounded[0].blockPosition()),
                                "the wounded raider gave up short of home, at " + wounded[0].blockPosition().toShortString());
                    }
                })
                .thenSucceed();
    }

    /**
     * The raid test bench, B1 and B2 ({@code docs/plans/raid-test-bench.md}): the rules catch a raid stage hanging (the
     * attack of BUGS 111 never ending) and save a report: a folder with the summary, the black box's diary (the raid's
     * own {@code [raid]} lines in it) and the place as a structure. And the not-walled-in rule's pocket finder: a hollow in
     * stone is a closed pocket, a hollow with a way up to the sky is not.
     */
    @GameTest(template = "arena", timeoutTicks = 12000, skyAccess = true, batch = "matabele_raids")
    public static void theRulesCatchAHangingRaidAndSaveAReport(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        level.getServer().tickRateManager().setTickRate(2000.0F);
        TestClock.moving(helper, 7.0);
        TestScenes.shapeGround(helper, 45, (x, z) -> 0);
        Colony dead = MatabeleScenes.deadMound(helper, NEST, NEST);
        MatabeleScenes.feedingUnderALog(helper, 36, NEST + 5);
        Colony colony = MatabeleScenes.colony(helper, NEST + 6, NEST, 60);
        Raids raids = colony.part(SavannaParts.RAIDS).orElse(null);
        helper.assertTrue(raids != null, "a Matabele colony has no raids part");
        Watch.watchForTests(colony);
        scoutsHeadToward(helper, colony, 37, NEST + 5);

        // The pocket finder: a hollow walled in stone, and the same with a shaft up to the sky.
        BlockPos hollow = new BlockPos(6, SURFACE - 4, 6);
        for (int dx = -1; dx <= 2; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    helper.setBlock(hollow.offset(dx, dy, dz), Blocks.STONE);
                }
            }
        }
        helper.setBlock(hollow, Blocks.AIR);
        helper.setBlock(hollow.east(), Blocks.AIR);
        int closed = GeneralRules.closedPocket(level, colony, helper.absolutePos(hollow));
        helper.assertTrue(closed == 2, "a 2-cell hollow walled in stone counted as a pocket of " + closed + " (0: open)");
        for (int y = hollow.getY() + 1; y <= SURFACE + 1; y++) {
            helper.setBlock(hollow.getX(), y, hollow.getZ(), Blocks.AIR);
        }
        int open = GeneralRules.closedPocket(level, colony, helper.absolutePos(hollow));
        helper.assertTrue(open == 0, "a hollow with a shaft to the sky counted as a closed pocket of " + open);

        Raid[] column = {null};
        helper.startSequence()
                .thenExecute(() -> helper.assertTrue(raids.scouts().sendNow(level) != null, "the scout command found no fit major"))
                .thenWaitUntil(() -> {
                    column[0] = raids.column();
                    helper.assertTrue(column[0] != null && column[0].stage() != Raid.Stage.MUSTER,
                            "no raid on its way yet; " + raids.describe(level));
                })
                .thenExecute(() -> {
                    // A hang, as BUGS 111 left one: the raid no longer worked out, its stage long past its longest.
                    column[0].hangForTests();
                    column[0].ageStageForTests(column[0].stageMostTicks() + 2000);
                })
                .thenWaitUntil(() -> helper.assertTrue(Watch.breaches(colony).stream().anyMatch(breach -> breach.rule().equals("stage-limit")),
                        "the stage-limit rule did not see the raid's stage aged past its longest; broken: " + Watch.breaches(colony)))
                .thenWaitUntil(() -> {
                    Watch.Breach breach = Watch.breaches(colony).stream().filter(b -> b.rule().equals("stage-limit")).findFirst().orElseThrow();
                    helper.assertTrue(breach.report() != null, "the stage-limit rule broke but saved no report");
                    java.nio.file.Path dir = com.antcolonies.watch.Reports.folder(level).resolve(breach.report().substring("reports/".length()));
                    for (String file : List.of("report.txt", "diary.txt", "colonies.nbt", "place.nbt")) {
                        helper.assertTrue(java.nio.file.Files.exists(dir.resolve(file)), "the report " + dir + " has no " + file + " (yet)");
                    }
                    try {
                        String diary = java.nio.file.Files.readString(dir.resolve("diary.txt"));
                        String report = java.nio.file.Files.readString(dir.resolve("report.txt"));
                        helper.assertTrue(diary.contains("[raid]"), "the report's diary holds no [raid] line");
                        helper.assertTrue(diary.contains("[rule] stage-limit"), "the report's diary holds no [rule] line");
                        helper.assertTrue(report.contains("stage-limit broken") && report.contains("matabele"),
                                "the report's summary names neither the rule nor the raiders");
                    } catch (java.io.IOException e) {
                        helper.fail("could not read the report: " + e);
                    }
                })
                .thenSucceed();
    }

    /**
     * BUGS 362 (the BUGS 351 replay, 2026-11-25): the raids' "can stand here" ({@code RaidGround.canStand}, which picks
     * every place a raider is sent to: the halt, the regroup, the march home, a hop) was "anything solid under the cell",
     * and took the top of a termite's upright plate of mud crust for ground; the legs never stand there, so raiders sent
     * there stood with no route. Now it asks the legs ({@code AntPathFinder.floorCell}): the cell over an upright plate is
     * no place to stand, and the cells over a plate lying on the ground, a slab and plain ground are, and a raider walks to
     * each of them (the legs end a walk asked over a low block on that block, where the body really rests).
     */
    @GameTest(template = "arena", timeoutTicks = 1200, skyAccess = true)
    public static void raidersAreSentOnlyWhereTheirLegsCanStand(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TestScenes.shapeGround(helper, 20, (x, z) -> 0);
        int z = 6;
        com.antcolonies.savanna.block.MudCrustBlock crust = SavannaBlocks.MUD_CRUST.get();
        BlockState upright = crust.withFace(crust.withFace(crust.defaultBlockState(), Direction.NORTH), Direction.WEST);
        BlockState lying = crust.withFace(crust.defaultBlockState(), Direction.DOWN);
        helper.setBlock(new BlockPos(4, SURFACE, z), upright);
        helper.setBlock(new BlockPos(7, SURFACE, z), lying);
        helper.setBlock(new BlockPos(10, SURFACE, z), Blocks.OAK_SLAB);
        BlockPos overUpright = helper.absolutePos(new BlockPos(4, SURFACE + 1, z));
        List<BlockPos> places = List.of(helper.absolutePos(new BlockPos(7, SURFACE + 1, z)), helper.absolutePos(new BlockPos(10, SURFACE + 1, z)),
                helper.absolutePos(new BlockPos(13, SURFACE, z)));
        helper.assertTrue(!com.antcolonies.savanna.colony.RaidGround.canStand(level, overUpright),
                "the top of an upright plate of mud crust counts as a place to stand");
        BlockPos picked = com.antcolonies.savanna.colony.RaidGround.standAt(level, overUpright.getX() + 0.5, overUpright.getZ() + 0.5, overUpright.getY());
        helper.assertTrue(!overUpright.equals(picked), "a place was picked on top of an upright plate of mud crust");
        for (BlockPos place : places) {
            helper.assertTrue(com.antcolonies.savanna.colony.RaidGround.canStand(level, place),
                    "no place to stand at " + helper.relativePos(place).toShortString() + " over " + level.getBlockState(place.below()));
        }
        MatabeleEntity raider = TestAnts.lone(helper, SavannaEntities.MATABELE_MINOR.get(), 15, SURFACE, z);
        int[] next = {0};
        boolean[] walking = {false};
        helper.onEachTick(() -> {
            if (next[0] >= places.size() || helper.getTick() < 10) {
                return;
            }
            BlockPos place = places.get(next[0]);
            if (!walking[0]) {
                helper.assertTrue(raider.getNavigator().moveTo(place, 1.0), "a raider found no way to its place at "
                        + helper.relativePos(place).toShortString() + " over " + level.getBlockState(place.below()));
                walking[0] = true;
                return;
            }
            // (at its place by the raid goal's own rule: within 1.2 blocks flat and 1.5 up or down)
            if (raider.getNavigator().isDone() && Math.hypot(raider.getX() - place.getX() - 0.5, raider.getZ() - place.getZ() - 0.5) <= 1.2
                    && Math.abs(raider.getY() - place.getY()) <= 1.5) {
                next[0]++;
                walking[0] = false;
            }
        });
        helper.succeedWhen(() -> helper.assertTrue(next[0] >= places.size(), "the raider got to " + next[0] + " of " + places.size()
                + " places; it is at " + helper.relativePos(raider.blockPosition()).toShortString()));
    }

    private static void streamMarch(GameTestHelper helper, int deadDays) {
        ServerLevel level = helper.getLevel();
        level.getServer().tickRateManager().setTickRate(2000.0F);
        TestClock.moving(helper, 7.0);
        TestScenes.shapeGround(helper, 65, (x, z) -> 0); // (the whole arena: a 40-block trail, so the stream has room to form)
        Colony dead = MatabeleScenes.deadMound(helper, NEST, NEST, deadDays);
        Colony colony = MatabeleScenes.colony(helper, NEST + 6, NEST, 120);
        Raids raids = colony.part(SavannaParts.RAIDS).orElse(null);
        helper.assertTrue(raids != null, "a Matabele colony has no raids part");
        Raid[] column = {null};
        long[] startedAt = {-1};
        long[] marchFrom = {-1};
        long[] milled = {-1};
        int[] members = {0};
        CrowdWatch crowd = new CrowdWatch(ant -> !colony.nest().isInside(level, ant.blockPosition()));
        long[] crowdUntil = {Long.MAX_VALUE};
        // What the march is measured by (from the column leaving till the front reaches the end of its trail):
        java.util.Set<java.util.UUID> setOut = new java.util.HashSet<>(); // every raider seen out of the nest
        java.util.List<String> standFaults = new java.util.ArrayList<>(); // raiders out told to stand
        int[] standCount = {0};
        long[] frontMovedAt = {-1};
        net.minecraft.world.phys.Vec3[] frontAnchor = {null};
        long[] frontLongestStill = {0};
        int[] aheadTicks = {0};
        int[] watchedTicks = {0};
        double[] worstAhead = {0.0};
        // the stream, sampled every 10 ticks past the first blocks: raiders counted, samples with more than 3 side by
        // side somewhere, raiders standing in such a bunch, raiders more than a block and a half off the trail
        int[] streamAnts = {0};
        int[] tooWide = {0};
        int[] inWideBunch = {0};
        int[] streamSamples = {0};
        int[] offTrail = {0};
        // The march's speed (the user, 2026-11-08: the column crawled at about a block a second, bunched at the back): the
        // front's speed along the trail from 3 blocks out to the end, and how long the column is behind it as it gets there.
        long[] speedFrom = {-1};
        double[] speedFromAlong = {0.0};
        double[] lastFrontAlong = {0.0};
        long[] lastFrontAt = {-1};
        double[] lastLength = {0.0};
        double[] groundY = {Double.NaN}; // (the ground's height at the hump's foot: the front's, 3 blocks past it)
        long[] lastHigh = {-1}; // (the last tick a raider out stood more than a block over that ground: still coming down)
        // The way out, raider by raider (the user, 2026-11-08: count the crowding on the hump): the tick each came out of the
        // nest, its height every tick after, and the ticks it stood held for the crowd high on the hump.
        java.util.Map<java.util.UUID, Long> outAt = new java.util.HashMap<>();
        java.util.Map<java.util.UUID, List<double[]>> heights = new java.util.HashMap<>();
        java.util.Map<java.util.UUID, Integer> heldHigh = new java.util.HashMap<>();
        // The scout first out (the user's plan of 2026-11-08): when the front first came out, and raiders out before it.
        long[] frontOutAt = {-1};
        java.util.Set<java.util.UUID> outBeforeFront = new java.util.HashSet<>();
        // Crowding on the flat (the user, 2026-11-08: "add a way to check crowding in the test", so the march's model can
        // count it): every tick, for each raider on the ground past the hump's foot, how far along the trail it got against
        // the pace it was told (its speed asked: the front's own free speed per pace times its pace), split into raiders
        // catching up (more than two places behind their place) and those keeping their place; the ticks it stood held for the
        // crowd; and every 10 ticks each one's nearest raider (flat distance).
        double[] frontFree = {0.0, 0.0}; // the front on the flat: blocks along, pace summed over its ticks
        double[] catchUp = {0.0, 0.0, 0.0}; // raiders catching up: blocks along, pace summed, ticks
        double[] keeping = {0.0, 0.0, 0.0}; // raiders at their place
        int[] flatTicks = {0};
        int[] flatHeld = {0};
        List<Double> nearest = new ArrayList<>();
        java.util.Map<java.util.UUID, Double> lastAlong = new java.util.HashMap<>();
        double[] lastFront = {Double.NaN};
        long[] frontFootAt = {-1}; // (when the front first stood on the ground past the hump's foot)
        // The column's length (the front to the hindmost raider out, along the trail) as the front passes 10, 20 and 30
        // blocks past the hump's foot: the march model's numbers, to compare.
        double[] lengthAt = {Double.NaN, Double.NaN, Double.NaN};
        helper.onEachTick(() -> {
            Raid raid = column[0];
            if (raid == null || raid.stage() != Raid.Stage.MARCH_OUT) {
                return;
            }
            long now = helper.getTick();
            if (marchFrom[0] < 0) {
                marchFrom[0] = now;
            }
            if (!(level.getEntity(raid.leader()) instanceof MatabeleEntity lead)) {
                return;
            }
            boolean frontOut = raid.isOutForTests(level, lead);
            // (the scout comes out of the nest first: the march is judged from then on)
            if (frontOut && frontOutAt[0] < 0) {
                frontOutAt[0] = now;
            }
            // The climb out, traced (2026-11-08, the user: "they keep beating the scout, check if the test is accurate"):
            // every second while the scout is still in, where it is (height, flat blocks from the entrance's column),
            // whether the crowd holds it, and every raider still in that is higher than it or nearer the entrance's column.
            if (frontOutAt[0] < 0 && (now - marchFrom[0]) % 20 == 0) {
                BlockPos mouth = colony.getCenter();
                double scoutFlat = Math.hypot(lead.getX() - (mouth.getX() + 0.5), lead.getZ() - (mouth.getZ() + 0.5));
                StringBuilder ahead = new StringBuilder();
                int inside = 0;
                for (java.util.UUID id : raid.members()) {
                    if (id.equals(raid.leader()) || !(level.getEntity(id) instanceof MatabeleEntity ant)) {
                        continue;
                    }
                    if (raid.isOutForTests(level, ant)) {
                        ahead.append(String.format(java.util.Locale.ROOT, " OUT %s y%.1f", id.toString().substring(0, 4), ant.getY()));
                        continue;
                    }
                    inside++;
                    double flat = Math.hypot(ant.getX() - (mouth.getX() + 0.5), ant.getZ() - (mouth.getZ() + 0.5));
                    if (ant.getY() > lead.getY() + 0.5 || flat < scoutFlat - 0.5 && ant.getY() > lead.getY() - 0.5) {
                        ahead.append(String.format(java.util.Locale.ROOT, " %s y%.1f f%.1f%s", id.toString().substring(0, 4), ant.getY(), flat,
                                ant.getNavigator().heldForCrowd() ? " held" : ""));
                    }
                }
                Raid.Order fo = raid.orderNow(lead.getUUID());
                SavannaMod.LOGGER.info("[march test] climb at {} s: scout y{} f{} pace {} {} going to {}; {} in the nest; higher or nearer the shaft:{}",
                        (now - marchFrom[0]) / 20, String.format(java.util.Locale.ROOT, "%.1f", lead.getY()),
                        String.format(java.util.Locale.ROOT, "%.1f", scoutFlat), fo == null ? "-" : String.format(java.util.Locale.ROOT, "%.2f", fo.pace()),
                        lead.getNavigator().heldForCrowd() ? "HELD" : "free",
                        fo == null || fo.to() == null ? "-" : fo.to().toShortString(), inside, ahead);
            }
            boolean ledOff = frontOut;
            if (!ledOff) {
                frontAnchor[0] = null;
            }
            // The front never stops: the longest it stood within a quarter block of one place since it led off.
            if (frontOut && ledOff) {
                if (frontAnchor[0] == null || lead.position().distanceTo(frontAnchor[0]) >= 0.25) {
                    frontAnchor[0] = lead.position();
                    frontMovedAt[0] = now;
                }
                frontLongestStill[0] = Math.max(frontLongestStill[0], now - frontMovedAt[0]);
            }
            double frontAlong = raid.alongOut(lead.position());
            List<MatabeleEntity> out = new ArrayList<>();
            for (java.util.UUID id : raid.members()) {
                if (level.getEntity(id) instanceof MatabeleEntity ant && raid.isOutForTests(level, ant)) {
                    if (!id.equals(raid.leader())) {
                        out.add(ant);
                        setOut.add(id);
                        if (frontOutAt[0] < 0) {
                            outBeforeFront.add(id);
                        }
                    }
                    // Nobody out is told to stand while the column marches (the trail is never broken here, so no casting;
                    // the first ones down may stand behind the scout while it waits at the hump's foot).
                    Raid.Order order = raid.orderFor(level, ant);
                    if (ledOff && order != null && order.to() == null && !raid.isCasting(id)) {
                        standCount[0]++;
                        if (standFaults.size() < 8) {
                            standFaults.add(id.toString().substring(0, 4) + " at " + ant.blockPosition().toShortString() + " ("
                                    + (now - marchFrom[0]) / 20 + " s)");
                        }
                    }
                }
            }
            if (frontAlong >= 3.0 && ledOff) {
                if (speedFrom[0] < 0) {
                    speedFrom[0] = now;
                    speedFromAlong[0] = frontAlong;
                }
                lastFrontAlong[0] = frontAlong;
                lastFrontAt[0] = now;
                lastLength[0] = frontAlong - out.stream().mapToDouble(ant -> raid.alongOut(ant.position())).min().orElse(frontAlong);
            }
            // The front ahead of every raider out (half a block's slack).
            if (frontOut) {
                watchedTicks[0]++;
                double most = out.stream().mapToDouble(ant -> raid.alongOut(ant.position())).max().orElse(-1.0);
                if (most <= frontAlong + 0.5) {
                    aheadTicks[0]++;
                } else {
                    worstAhead[0] = Math.max(worstAhead[0], most - frontAlong);
                }
            }
            double hump = raid.humpEndForTests(level);
            if (Double.isNaN(groundY[0]) && frontAlong >= hump + 3.0 && lead.onGround()) {
                groundY[0] = lead.getY();
            }
            // Crowding on the flat (past the hump's foot, on the ground), and the column's length 10, 20, 30 blocks out.
            if (frontOut && lead.onGround() && frontAlong >= hump + 1.0) {
                if (!Double.isNaN(lastFront[0])) {
                    Raid.Order fo = raid.orderNow(lead.getUUID());
                    frontFree[0] += frontAlong - lastFront[0];
                    frontFree[1] += fo == null ? 1.0 : fo.pace();
                }
                lastFront[0] = frontAlong;
                if (frontFootAt[0] < 0) {
                    frontFootAt[0] = now;
                }
                for (int m = 0; m < 3; m++) {
                    if (Double.isNaN(lengthAt[m]) && frontAlong >= hump + 10.0 * (m + 1)) {
                        lengthAt[m] = frontAlong - out.stream().mapToDouble(ant -> raid.alongOut(ant.position())).min().orElse(frontAlong);
                    }
                }
            } else {
                lastFront[0] = Double.NaN;
            }
            List<MatabeleEntity> onFlat = new ArrayList<>();
            for (MatabeleEntity ant : out) {
                double along = raid.alongOut(ant.position());
                java.util.UUID id = ant.getUUID();
                Double before = lastAlong.put(id, along);
                if (along < hump + 1.0 || !ant.onGround()) {
                    lastAlong.remove(id);
                    continue;
                }
                onFlat.add(ant);
                Raid.Order order = raid.orderNow(id);
                double behind = raid.behindPlaceForTests(id);
                if (before == null || order == null || order.to() == null || Double.isNaN(behind)) {
                    continue;
                }
                double[] sum = behind > 0.6 ? catchUp : keeping; // (two places in the stream: catching up past that)
                sum[0] += along - before;
                sum[1] += order.pace();
                sum[2]++;
                flatTicks[0]++;
                flatHeld[0] += ant.getNavigator().heldForCrowd() ? 1 : 0;
            }
            if ((now - marchFrom[0]) % 10 == 0) {
                for (MatabeleEntity a : onFlat) {
                    double best = Double.MAX_VALUE;
                    for (MatabeleEntity b : onFlat) {
                        if (a != b) {
                            best = Math.min(best, Math.hypot(a.getX() - b.getX(), a.getZ() - b.getZ()));
                        }
                    }
                    if (best < Double.MAX_VALUE) {
                        nearest.add(best);
                    }
                }
            }
            if (frontAlong >= hump + 8.0 && (now - marchFrom[0]) % 10 == 0) {
                // The stream: the raiders 3 blocks past the hump's foot and a little behind the front.
                List<double[]> places = new ArrayList<>();
                for (MatabeleEntity ant : out) {
                    double along = raid.alongOut(ant.position());
                    if (along >= hump + 3.0 && along <= frontAlong - 0.4 && ant.onGround()) {
                        places.add(new double[] {along, raid.sideOfTrail(ant.position()), ant.getY() - lead.getY()});
                    }
                }
                if (places.size() >= 4) {
                    streamSamples[0]++;
                    boolean wide = false;
                    for (double[] a : places) {
                        int mates = 0;
                        for (double[] b : places) {
                            if (a != b && Math.abs(a[0] - b[0]) <= 0.25 && Math.abs(a[1] - b[1]) <= 1.0) {
                                mates++;
                            }
                        }
                        streamAnts[0]++;
                        wide |= mates > 2; // (4 or more level with one another within a block to the side)
                        inWideBunch[0] += mates > 2 ? 1 : 0;
                        offTrail[0] += Math.abs(a[1]) > 1.5 ? 1 : 0;
                    }
                    tooWide[0] += wide ? 1 : 0;
                }
            }
            // Closing up, every second from when the front is out (2026-11-08: how far behind its place each raider out is,
            // against the column's length; the crowd never lets every one within a place of its own):
            if (frontOut && (now - marchFrom[0]) % 20 == 0 && !out.isEmpty()) {
                List<Double> behinds = new ArrayList<>();
                for (MatabeleEntity ant : out) {
                    double b = raid.behindPlaceForTests(ant.getUUID());
                    if (!Double.isNaN(b)) {
                        behinds.add(b);
                    }
                }
                behinds.sort(java.util.Comparator.reverseOrder());
                double row = raid.perfectLengthForTests(1); // (one place in the stream)
                SavannaMod.LOGGER.info("[march test] behind at {} s: front {} past the hump's foot, column {} long, {} out of {}; worst behind its place {}, 2nd {}, 5th {}; more than 1 place behind {}, 2 places {}, 4 places {}",
                        (now - marchFrom[0]) / 20, String.format(java.util.Locale.ROOT, "%.1f", frontAlong - raid.humpEndForTests(level)),
                        String.format(java.util.Locale.ROOT, "%.1f", frontAlong - out.stream().mapToDouble(ant -> raid.alongOut(ant.position())).min().orElse(frontAlong)),
                        out.size(), raid.members().size() - 1,
                        behinds.isEmpty() ? "-" : String.format(java.util.Locale.ROOT, "%.1f", behinds.get(0)),
                        behinds.size() < 2 ? "-" : String.format(java.util.Locale.ROOT, "%.1f", behinds.get(1)),
                        behinds.size() < 5 ? "-" : String.format(java.util.Locale.ROOT, "%.1f", behinds.get(4)),
                        behinds.stream().filter(b -> b > row).count(), behinds.stream().filter(b -> b > 2 * row).count(),
                        behinds.stream().filter(b -> b > 4 * row).count());
            }
            if ((now - marchFrom[0]) % 100 == 0) {
                StringBuilder line = new StringBuilder("front along " + String.format("%.1f", frontAlong) + (frontOut ? "" : " (in the nest)"));
                out.stream().sorted(java.util.Comparator.comparingDouble(ant -> -raid.alongOut(ant.position()))).forEach(ant ->
                        line.append(String.format("; %.1f %+.2f", raid.alongOut(ant.position()), raid.sideOfTrail(ant.position()))));
                SavannaMod.LOGGER.info("[march test] march at {} s: {}", (now - marchFrom[0]) / 20, line);
                // the 3 hindmost raiders out: their orders (the march's tail, where a column strings out)
                out.stream().sorted(java.util.Comparator.comparingDouble(ant -> raid.alongOut(ant.position()))).limit(3).forEach(ant -> {
                    Raid.Order order = raid.orderNow(ant.getUUID());
                    SavannaMod.LOGGER.info("[march test]   tail {} at {} (y {}), along {}, order {} pace {}, walking {}, speed {}, held for the crowd {}, on the ground {}",
                            ant.getId(), ant.blockPosition().toShortString(), String.format("%.2f", ant.getY()),
                            String.format("%.1f", raid.alongOut(ant.position())), order == null || order.to() == null ? "-" : order.to().toShortString(),
                            order == null ? "-" : String.format("%.2f", order.pace()), !ant.getNavigator().isDone(),
                            String.format("%.3f", ant.getDeltaMovement().horizontalDistance()), ant.getNavigator().heldForCrowd(),
                            ant.onGround());
                });
            }
        });
        helper.onEachTick(() -> {
            // (the stopwatch for the way down runs on past the march, until every raider out is down on the ground)
            Raid raid = column[0];
            if (raid == null || marchFrom[0] < 0 || Double.isNaN(groundY[0])) {
                return;
            }
            for (java.util.UUID id : raid.members()) {
                if (level.getEntity(id) instanceof MatabeleEntity ant && raid.isOutForTests(level, ant) && ant.getY() > groundY[0] + 1.0) {
                    lastHigh[0] = helper.getTick();
                    return;
                }
            }
        });
        helper.onEachTick(() -> {
            Raid raid = column[0];
            if (raid == null || marchFrom[0] < 0 || lastHigh[0] >= 0 && helper.getTick() - lastHigh[0] > 40) {
                return;
            }
            long now = helper.getTick();
            for (java.util.UUID id : raid.members()) {
                if (id.equals(raid.leader()) || !(level.getEntity(id) instanceof MatabeleEntity ant) || !raid.isOutForTests(level, ant)) {
                    continue;
                }
                outAt.putIfAbsent(id, now);
                heights.computeIfAbsent(id, k -> new ArrayList<>()).add(new double[] {now, ant.getY()});
                if (ant.getNavigator().heldForCrowd() && (Double.isNaN(groundY[0]) || ant.getY() > groundY[0] + 1.0)) {
                    heldHigh.merge(id, 1, Integer::sum);
                }
            }
        });
        helper.onEachTick(() -> {
            Raid raid = column[0];
            if (raid == null || helper.getTick() > crowdUntil[0]) {
                return;
            }
            List<com.antcolonies.entity.AbstractAntEntity> raiders = new ArrayList<>();
            for (java.util.UUID id : raid.members()) {
                if (level.getEntity(id) instanceof com.antcolonies.entity.AbstractAntEntity ant) {
                    raiders.add(ant);
                }
            }
            crowd.tick(raiders);
        });
        helper.onEachTick(() -> {
            Raid raid = column[0];
            if (raid == null || milled[0] >= 0) {
                return;
            }
            if (raid.stage() != Raid.Stage.MUSTER) {
                milled[0] = level.getGameTime() - raid.startedAt();
                crowdUntil[0] = helper.getTick() + 200;
                return;
            }
        });
        helper.startSequence()
                .thenIdle(40)
                .thenExecute(() -> {
                    BlockPos entrance = colony.getCenter();
                    MatabeleEntity scout = colony.population().realMembers(level).stream()
                            .filter(ant -> ant instanceof MatabeleEntity matabele && matabele.hasMajorBody() && !raids.scouts().isScouting(ant.getUUID())
                                    && !colony.nest().isInside(level, ant.blockPosition()))
                            .map(ant -> (MatabeleEntity) ant)
                            .findFirst().orElse(null);
                    helper.assertTrue(scout != null, "no real major outside to be the scout");
                    BlockPos by = com.antcolonies.savanna.colony.RaidGround.standAt(level, entrance.getX() + 2.5, entrance.getZ() + 0.5, entrance.getY());
                    helper.assertTrue(by != null, "no ground to stand on by the entrance");
                    scout.moveTo(by.getX() + 2.5, by.getY(), by.getZ() + 0.5); // (home from its find, a little way from the entrance)
                    // The rest at home in the rooms down the chimney, where idle Matabele settle (M8 step 3Q), so they come out
                    // through the hole one after another as in the user's game.
                    List<BlockPos> rooms = colony.nest().getAllRoomCells(level).stream()
                            .filter(cell -> com.antcolonies.savanna.colony.RaidGround.canStand(level, cell)).toList();
                    helper.assertTrue(!rooms.isEmpty(), "the dead mound's nest has no rooms to stand in");
                    int k = 0;
                    for (var ant : colony.population().realMembers(level)) {
                        if (ant != scout) {
                            BlockPos cell = rooms.get(k++ % rooms.size());
                            ant.moveTo(cell.getX() + 0.2 + 0.6 * ((k * 7) % 10) / 10.0, cell.getY(), cell.getZ() + 0.2 + 0.6 * ((k * 3) % 10) / 10.0);
                        }
                    }
                    // (the trail out the way farthest from the dead mound's dead tree, so the stream is measured on open ground).
                    // BUGS 363: the tree is found by its own wood on the ground of this test's arena. It was the world's "last
                    // dead tree", which beside other tests was another test's (474 blocks off), so the trail could run into
                    // this one's fallen log and the stream went round it, a different check failing each time.
                    List<BlockPos> wood = new ArrayList<>();
                    for (BlockPos p : BlockPos.betweenClosed(helper.absolutePos(new BlockPos(0, SURFACE, 0)), helper.absolutePos(new BlockPos(64, SURFACE + 2, 64)))) {
                        if (level.getBlockState(p).is(TreeBlocks.TREE_WOOD)) {
                            wood.add(p.immutable());
                        }
                    }
                    BlockPos at = null;
                    double clearest = -1.0;
                    for (BlockPos to : List.of(new BlockPos(NEST + 40, SURFACE, NEST), new BlockPos(NEST, SURFACE, NEST + 40),
                            new BlockPos(NEST + 28, SURFACE, NEST + 28))) {
                        BlockPos end = helper.absolutePos(to);
                        double clear = wood.stream().mapToDouble(block -> offSegment(block, entrance, end)).min().orElse(99.0);
                        if (clear > clearest) {
                            clearest = clear;
                            at = end;
                        }
                    }
                    SavannaMod.LOGGER.info("[march test] the dead tree: {} blocks of wood on the ground, the trail to {}, {} blocks clear of them",
                            wood.size(), at.toShortString(), Math.round(clearest));
                    List<BlockPos> trail = new ArrayList<>();
                    int steps = (int) Math.ceil(Math.hypot(at.getX() - entrance.getX(), at.getZ() - entrance.getZ()) / 2.0);
                    for (int i = 0; i <= steps; i++) {
                        double t = i / (double) steps;
                        int x = entrance.getX() + (int) Math.round((at.getX() - entrance.getX()) * t);
                        int z = entrance.getZ() + (int) Math.round((at.getZ() - entrance.getZ()) * t);
                        trail.add(level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                                new BlockPos(x, entrance.getY(), z)));
                    }
                    MatabeleScenes.termitesAt(helper, at);
                    Raid raid = raids.raidForTests(level, at, 6, trail, scout.getUUID());
                    helper.assertTrue(raid != null, "no raid set out; " + raids.describe(level));
                    column[0] = raid;
                    startedAt[0] = helper.getTick();
                    members[0] = raid.members().size();
                    SavannaMod.LOGGER.info("[march test] {} raiders, entrance {}, {} rooms", members[0], entrance.toShortString(), rooms.size());
                })
                .thenWaitUntil(() -> helper.assertTrue(milled[0] >= 0, "still forming; " + column[0].describe()))
                .thenExecute(() -> {
                    Raid raid = column[0];
                    SavannaMod.LOGGER.info("[march test] the muster lasted {} ticks", milled[0]);
                    // (the raid rewrite: the muster ends with everyone out or at its deadline, never later; the raid is
                    // worked out every 5 ticks)
                    helper.assertTrue(milled[0] <= raid.columnNumbers().musterTicks() + 10,
                            "the muster lasted " + milled[0] / 20 + " s, past its deadline: " + raid.describe());
                })
                .thenIdle(200)
                .thenExecute(() -> {
                    SavannaMod.LOGGER.info("[march test] personal space: {}", crowd.describe());
                    helper.assertTrue(crowd.keptApart(), "raiders stood inside one another: " + crowd.describe());
                })
                .thenWaitUntil(() -> helper.assertTrue(column[0].stage().ordinal() > Raid.Stage.MARCH_OUT.ordinal(),
                        "the front did not reach the end of its trail; " + column[0].describe()))
                .thenWaitUntil(() -> helper.assertTrue(lastHigh[0] >= 0 && helper.getTick() - lastHigh[0] > 40,
                        "raiders still coming down the hump"))
                .thenExecute(() -> {
                    Raid raid = column[0];
                    long dropped = setOut.stream().filter(id -> !raid.members().contains(id)).count();
                    double ahead = watchedTicks[0] == 0 ? 0.0 : aheadTicks[0] / (double) watchedTicks[0];
                    double offShare = streamAnts[0] == 0 ? 0.0 : offTrail[0] / (double) streamAnts[0];
                    double wideShare = streamAnts[0] == 0 ? 0.0 : inWideBunch[0] / (double) streamAnts[0];
                    SavannaMod.LOGGER.info("[march test] the march took {} s: {} of {} raiders came out, {} left the column; told to stand {} time(s) {};"
                                    + " the front stood still at most {} ticks, ahead {} of {} ticks (worst {} blocks behind someone);"
                                    + " the stream: {} samples, {} raider places, {} samples more than 3 abreast somewhere, {} of the raiders in such a bunch, {} more than a block and a half off the trail; {}",
                            (helper.getTick() - marchFrom[0]) / 20, setOut.size(), members[0], dropped, standCount[0], standFaults,
                            frontLongestStill[0], aheadTicks[0], watchedTicks[0], String.format("%.1f", worstAhead[0]),
                            streamSamples[0], streamAnts[0], tooWide[0], String.format("%.2f", wideShare), String.format("%.2f", offShare),
                            raid.describe());
                    double seconds = (lastFrontAt[0] - speedFrom[0]) / 20.0;
                    double frontSpeed = seconds <= 0.0 ? 0.0 : (lastFrontAlong[0] - speedFromAlong[0]) / seconds;
                    SavannaMod.LOGGER.info("[march test] march speed: the front {} blocks a second over {} blocks; the column {} blocks long behind it at the end, {} raiders;"
                                    + " the hump ends {} along, the scout out of the nest {} s into the march, the last raider out down on the ground {} s into the march",
                            String.format("%.2f", frontSpeed), String.format("%.1f", lastFrontAlong[0] - speedFromAlong[0]),
                            String.format("%.1f", lastLength[0]), setOut.size(), String.format("%.1f", raid.humpEndForTests(level)),
                            String.format("%.1f", (frontOutAt[0] - marchFrom[0]) / 20.0),
                            String.format("%.1f", (lastHigh[0] - marchFrom[0]) / 20.0));
                    // Closing up and crowding, in two lines the march model reads (tools/march_model.py).
                    java.util.Locale root = java.util.Locale.ROOT;
                    double hump = raid.humpEndForTests(level);
                    double perfect = raid.perfectLengthForTests(setOut.size()); // (the front to its last raider, a spacing apart)
                    double free = frontFree[1] <= 0.0 ? Double.NaN : frontFree[0] / frontFree[1]; // (blocks a tick at pace 1)
                    double catchEff = catchUp[1] <= 0.0 ? Double.NaN : catchUp[0] / (free * catchUp[1]);
                    double keepEff = keeping[1] <= 0.0 ? Double.NaN : keeping[0] / (free * keeping[1]);
                    List<Double> near = new ArrayList<>(nearest);
                    java.util.Collections.sort(near);
                    double nearMin = near.isEmpty() ? Double.NaN : near.get(0);
                    double nearLow = near.isEmpty() ? Double.NaN : near.get(near.size() / 10);
                    double nearMid = near.isEmpty() ? Double.NaN : near.get(near.size() / 2);
                    long inside = near.stream().filter(d -> d < 0.4).count();
                    SavannaMod.LOGGER.info("[march test] closing up: front_foot_s {} perfect {} length_at_10 {} length_at_20 {} length_at_30 {} length_end {} raiders {}",
                            String.format(root, "%.1f", (frontFootAt[0] - marchFrom[0]) / 20.0), String.format(root, "%.1f", perfect),
                            String.format(root, "%.1f", lengthAt[0]), String.format(root, "%.1f", lengthAt[1]),
                            String.format(root, "%.1f", lengthAt[2]), String.format(root, "%.1f", lastLength[0]), setOut.size());
                    SavannaMod.LOGGER.info("[march test] crowding: free_speed {} catch_up_got {} catch_up_ticks {} keeping_got {} keeping_ticks {} held_share {} nearest_min {} nearest_p10 {} nearest_median {} nearest_under_0.4 {} of {}",
                            String.format(root, "%.3f", free * 20.0), String.format(root, "%.2f", catchEff), (int) catchUp[2],
                            String.format(root, "%.2f", keepEff), (int) keeping[2],
                            String.format(root, "%.3f", flatTicks[0] == 0 ? 0.0 : flatHeld[0] / (double) flatTicks[0]),
                            String.format(root, "%.2f", nearMin), String.format(root, "%.2f", nearLow),
                            String.format(root, "%.2f", nearMid), inside, near.size());
                    // The way out, timed raider by raider: out of the nest, then down the hump to the ground.
                    List<double[]> ways = new ArrayList<>(); // out (s into the march), down (s), held high (s)
                    for (var e : outAt.entrySet()) {
                        double down = Double.NaN;
                        for (double[] h : heights.get(e.getKey())) {
                            if (h[1] <= groundY[0] + 1.0) {
                                down = h[0];
                                break;
                            }
                        }
                        if (!Double.isNaN(down)) {
                            ways.add(new double[] {(e.getValue() - marchFrom[0]) / 20.0, (down - marchFrom[0]) / 20.0,
                                    heldHigh.getOrDefault(e.getKey(), 0) / 20.0});
                        }
                    }
                    ways.sort(java.util.Comparator.comparingDouble(w -> w[0]));
                    StringBuilder each = new StringBuilder();
                    for (double[] w : ways) {
                        each.append(String.format(" %.1f>%.1f(%.1f)", w[0], w[1], w[2]));
                    }
                    SavannaMod.LOGGER.info("[march test] the way out, raider by raider (out of the nest > down on the ground (held for the crowd up on the hump), s into the march), ground y {}, entrance y {}:{}",
                            String.format("%.1f", groundY[0]), colony.getCenter().getY(), each);
                    helper.assertTrue(standCount[0] == 0, "raiders out were told to stand while the column marched: " + standFaults);
                    // The user's plan of 2026-11-08: the scout comes out of the nest first and the raiders coming out close up
                    // behind it on the way (a perfect stream is the raiders times the spacing; 1.4 times that 20 blocks past the
                    // hump's foot, the same bound the ribbon had).
                    helper.assertTrue(outBeforeFront.isEmpty(), outBeforeFront.size() + " raider(s) came out of the nest before the scout");
                    helper.assertTrue(!Double.isNaN(lengthAt[1]) && lengthAt[1] <= perfect * 1.4, "the column was "
                            + String.format("%.1f", lengthAt[1]) + " blocks long 20 blocks past the hump's foot (a perfect stream of "
                            + setOut.size() + " is " + String.format("%.1f", perfect) + "): the raiders coming out did not close up behind the scout");
                    helper.assertTrue(frontLongestStill[0] <= 30, "the front stood still " + frontLongestStill[0] + " ticks while marching");
                    helper.assertTrue(ahead >= 0.9, "the front was ahead of every raider only " + Math.round(ahead * 100)
                            + " percent of the march (worst " + String.format("%.1f", worstAhead[0]) + " blocks behind)");
                    helper.assertTrue(streamSamples[0] >= 5, "too few looks at the stream (" + streamSamples[0] + "): the raiders did not follow the front out");
                    // A stream 1 to 3 wide, bunching and stretching as real columns do (Longhurst and Howse 1979): a moment's
                    // bunch of 4 somewhere along 15 blocks is real; most of the column in such bunches would be a blob. (The
                    // ribbon's check, at most 1 look in 10 with any 4 level, meant its rows; a stream's raiders are 0.3 apart.)
                    helper.assertTrue(wideShare <= 0.2, Math.round(wideShare * 100) + " percent of the raiders stood in a bunch more than 3 side by side ("
                            + tooWide[0] + " of " + streamSamples[0] + " looks had one somewhere)");
                    helper.assertTrue(offShare <= 0.1, Math.round(offShare * 100) + " percent of the raiders were more than a block and a half off the trail");
                    helper.assertTrue(setOut.size() * 10 >= members[0] * 8, "only " + setOut.size() + " of " + members[0] + " raiders came out of the nest");
                    // (one raider walking but getting nowhere on the hump's side for 15 s, sent home stuck, is BUGS 166)
                    helper.assertTrue(dropped <= 1, dropped + " raider(s) out of the nest left the column (sent home stuck): " + raid.describe());
                })
                .thenWaitUntil(() -> helper.assertTrue(column[0].stage().ordinal() >= Raid.Stage.ATTACK.ordinal(),
                        "the raid did not attack; " + column[0].describe()))
                .thenSucceed();
    }

    /** How far (flat) this place lies from the straight line through a and b. */
    private static double offLine(BlockPos p, BlockPos a, BlockPos b) {
        double dx = b.getX() - a.getX(), dz = b.getZ() - a.getZ();
        double length = Math.hypot(dx, dz);
        if (length < 1.0E-6) {
            return flat(p, a);
        }
        return Math.abs((p.getX() - a.getX()) * dz - (p.getZ() - a.getZ()) * dx) / length;
    }

    /**
     * Raid rework R4, the scent trail lost: a raid led by an ant that never scouted (no former scout in the column) meets
     * a gap in its trail too wide to pick up (a wall put on 8 blocks of it): it stops, casts about, gives up and turns
     * home, and the spot is no empty check (it was never reached). The trails are saved with their age; once this one
     * has faded and the ant that led there is gone, nobody knows the way: no raid sets out to the spot. The raid code
     * review, finding 6: turned round, the ant nearest home leads and the column walks home at once (no freeze). Finding
     * 1: a second raid whose ants are all out of sight past the minute's grace ends "lost from sight"; its spot is no
     * empty check, and every one of its ants, seen again, goes home along the trail by itself.
     */
    @GameTest(template = "arena", timeoutTicks = 20000, skyAccess = true, batch = "matabele_raids")
    public static void aRaidWithNoFormerScoutTurnsHomeAtAWideGapAndAFadedTrailWithNobodyWhoKnowsTheWayMeansNoRaid(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        level.getServer().tickRateManager().setTickRate(2000.0F);
        TestClock clock = TestClock.still(helper, 21.0); // (night: no scout sets out by itself, so the colony has no former scouts)
        TestScenes.shapeGround(helper, 45, (x, z) -> 0);
        Colony dead = MatabeleScenes.deadMound(helper, NEST, NEST);
        Colony colony = MatabeleScenes.colony(helper, NEST + 6, NEST, 20);
        Raids raids = colony.part(SavannaParts.RAIDS).orElse(null);
        helper.assertTrue(raids != null, "a Matabele colony has no raids part");
        BlockPos at = helper.absolutePos(new BlockPos(52, SURFACE, NEST + 4));
        List<java.util.UUID> lostOnes = new ArrayList<>();
        long[] hiddenSince = {-1};
        Raid[] column = {null};
        boolean[] cast = {false};
        long[] turned = {-1};
        long[] progressAt = {-1};
        double[] best = {Double.MAX_VALUE};
        helper.onEachTick(() -> {
            Raid raid = column[0];
            if (raid != null && raid.isCasting(raid.leader())) {
                cast[0] = true;
            }
            if (raid == null || !raid.lostTrail() || raid.stage() != Raid.Stage.MARCH_HOME) {
                return;
            }
            BlockPos entrance = colony.getCenter();
            if (turned[0] < 0) {
                // Finding 6: the ant nearest home leads the way back.
                turned[0] = helper.getTick();
                progressAt[0] = helper.getTick();
                double nearest = Double.MAX_VALUE;
                for (java.util.UUID id : raid.members()) {
                    if (level.getEntity(id) instanceof MatabeleEntity ant) {
                        nearest = Math.min(nearest, flat(ant.blockPosition(), entrance));
                    }
                }
                if (level.getEntity(raid.leader()) instanceof MatabeleEntity front && flat(front.blockPosition(), entrance) > nearest + 3.0) {
                    helper.fail("turned round, the column is led by an ant " + Math.round(flat(front.blockPosition(), entrance))
                            + " from home while one is " + Math.round(nearest) + " from it");
                }
            }
            if (level.getEntity(raid.leader()) instanceof MatabeleEntity front) {
                double now = flat(front.blockPosition(), entrance);
                if (now < best[0] - 1.0) {
                    best[0] = now;
                    progressAt[0] = helper.getTick();
                }
            }
            if (best[0] > 9.0 && helper.getTick() - progressAt[0] > 400) {
                helper.fail("the column froze after turning back: its front made no headway home for 20 s; " + raid.describe());
            }
        });
        helper.startSequence()
                .thenIdle(40)
                .thenExecute(() -> {
                    BlockPos entrance = colony.getCenter();
                    List<BlockPos> trail = new ArrayList<>();
                    int steps = (int) Math.ceil(Math.hypot(at.getX() - entrance.getX(), at.getZ() - entrance.getZ()) / 2.0);
                    for (int i = 0; i <= steps; i++) {
                        double t = i / (double) steps;
                        int x = entrance.getX() + (int) Math.round((at.getX() - entrance.getX()) * t);
                        int z = entrance.getZ() + (int) Math.round((at.getZ() - entrance.getZ()) * t);
                        trail.add(level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                                new BlockPos(x, entrance.getY(), z)));
                    }
                    MatabeleScenes.termitesAt(helper, at);
                    Raid raid = raids.raidForTests(level, at, 2, trail, null);
                    helper.assertTrue(raid != null, "no raid set out; " + raids.describe(level));
                    helper.assertTrue(!raids.scouts().isVeteran(raid.leader()), "the raid's leader is a former scout");
                    // R7: set out by hand at 21:00, outside the raid hours, it keeps no hours (dusk does not turn it)
                    helper.assertTrue(raids.isDusk(level) && raid.keepsNoHours(), "a raid set out by hand at night does not keep no hours");
                    // A wall on the trail from 10 to 18 blocks out: a gap of about 10 blocks, past casting reach.
                    for (BlockPos p : raid.trail().points()) {
                        double out = flat(p, entrance);
                        if (out >= 10.0 && out <= 18.0) {
                            level.setBlockAndUpdate(p, Blocks.STONE.defaultBlockState());
                        }
                    }
                    column[0] = raid;
                })
                .thenWaitUntil(() -> helper.assertTrue(column[0].lostTrail(), "the raid did not turn home at the wide gap; " + raids.describe(level)))
                .thenWaitUntil(() -> helper.assertTrue(raids.column() == null, "the raid is not home yet; " + raids.describe(level)))
                .thenExecute(() -> {
                    Raid raid = column[0];
                    helper.assertTrue(cast[0], "the front never cast about at the gap");
                    helper.assertTrue(raid.gapsCrossed() == 0, "the raid crossed a gap too wide to pick up, with no former scout");
                    helper.assertTrue(raid.attackedAt() < 0, "the raid attacked after losing its trail");
                    Raids.Find find = raid.find();
                    helper.assertTrue(raids.finds().contains(find) && raids.missesAt(find.at()) == 0,
                            "a raid that lost its trail counted as an empty check of the spot; " + raids.describe(level));
                    helper.assertTrue(raid.trail().brokenCount() > 0, "the wall's trail points are not broken");
                    // The trail fades and the ant that led there is gone: nobody knows the way.
                    raid.trail().ageForTests(raid.trail().lasting(raids.trailNumbers()) + 1);
                    if (find.scout() != null && level.getEntity(find.scout()) != null) {
                        level.getEntity(find.scout()).discard();
                    }
                    Raid again = raids.raidNow(level);
                    helper.assertTrue(again == null, "a raid set out along a faded trail with nobody who knows the way");
                    helper.assertTrue(raids.whyNoRaid() != null && raids.whyNoRaid().contains("faded"),
                            "no raid, but not for the faded trail: " + raids.whyNoRaid());
                })
                // Finding 1: a second raid, to a spot the other way, out of sight as a whole on the march.
                .thenExecute(() -> {
                    BlockPos entrance = colony.getCenter();
                    BlockPos there = helper.absolutePos(new BlockPos(NEST + 6, SURFACE, 52));
                    List<BlockPos> trail = new ArrayList<>();
                    int steps = (int) Math.ceil(Math.hypot(there.getX() - entrance.getX(), there.getZ() - entrance.getZ()) / 2.0);
                    for (int i = 0; i <= steps; i++) {
                        double t = i / (double) steps;
                        int x = entrance.getX() + (int) Math.round((there.getX() - entrance.getX()) * t);
                        int z = entrance.getZ() + (int) Math.round((there.getZ() - entrance.getZ()) * t);
                        trail.add(level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                                new BlockPos(x, entrance.getY(), z)));
                    }
                    MatabeleScenes.termitesAt(helper, there);
                    Raid raid = raids.raidForTests(level, there, 2, trail, null);
                    helper.assertTrue(raid != null, "no second raid set out; " + raids.describe(level));
                    column[0] = raid;
                    lostOnes.addAll(raid.members());
                })
                .thenWaitUntil(() -> helper.assertTrue(column[0].stage() == Raid.Stage.MARCH_OUT
                        && level.getEntity(column[0].leader()) instanceof MatabeleEntity leader && column[0].alongOut(leader.blockPosition()) > 4.0,
                        "the second raid is not out on the march yet; " + raids.describe(level)))
                .thenExecute(() -> {
                    lostOnes.clear();
                    lostOnes.addAll(column[0].members());
                    lostOnes.forEach(column[0]::hideForTests);
                    hiddenSince[0] = level.getGameTime();
                })
                // The raid rewrite, step 4: a raid whose raiders are all out of sight is no longer dropped ("lost from
                // sight", its ants left to walk home: 14 of 46 raids in the soak of step 1). Kept the grace first, as
                // before; then every raider goes over to the raid's numbers, the same raid goes on from its stage out of
                // sight and ends in done, and the spot is no empty check (finding 1's old rule, kept).
                .thenWaitUntil(() -> helper.assertTrue(column[0].wentToNumbers() > 0, "no raider out of sight went over to the numbers; " + raids.describe(level)))
                .thenExecute(() -> {
                    Raid raid = column[0];
                    helper.assertTrue(level.getGameTime() - hiddenSince[0] >= com.antcolonies.colony.AwayLife.GRACE_TICKS,
                            "the raiders went over to the numbers " + (level.getGameTime() - hiddenSince[0]) + " ticks after going out of sight, before the grace");
                    helper.assertTrue(raid.goesAsNumbers() && raids.column() == raid && raid.stage() != Raid.Stage.DONE,
                            "the raid out of sight does not go on as numbers: " + raid.describe());
                    for (java.util.UUID id : lostOnes) {
                        helper.assertTrue(!(level.getEntity(id) instanceof MatabeleEntity ant) || !ant.isAlive(),
                                "an ant of the raid gone over to the numbers still stands in the world: " + id);
                    }
                })
                .thenWaitUntil(() -> helper.assertTrue(raids.column() == null, "the raid out of sight did not end; " + raids.describe(level)))
                .thenExecute(() -> {
                    Raid raid = column[0];
                    helper.assertTrue(raid.stage() == Raid.Stage.DONE && raid.cameHome() > 0, "the raid as numbers did not come home: " + raid.endedWhy());
                    Raids.Find find = raid.find();
                    helper.assertTrue(raids.finds().contains(find) && raids.missesAt(find.at()) == 0,
                            "a raid gone out of sight counted as an empty check of the spot; " + raids.describe(level));
                    // (its raiders are numbers in the nest now; the next raids of this test need real ants again)
                    List<BlockPos> cells = colony.nest().getAllRoomCells(level).stream()
                            .filter(cell -> com.antcolonies.savanna.colony.RaidGround.canStand(level, cell)).toList();
                    helper.assertTrue(!cells.isEmpty(), "the nest has no room cell to stand in");
                    for (int i = 0; i < lostOnes.size(); i++) {
                        colony.population().comeOutAt(level, com.antcolonies.colony.Caste.WORKER, cells.get(i % cells.size()));
                    }
                })
                .thenIdle(40)
                // Raid rework R7, dusk: a raid set out at 17:45, in the evening raid hours (they end at 18:00, review R11-17), keeps them; at 19:30 on the
                // march it turns home where it is, attacks nothing, and the spot is no empty check (never reached).
                .thenExecute(() -> {
                    clock.skipTo(17.75);
                    helper.assertTrue(raids.isRaidTime(level) && !raids.isDusk(level), "17:45 is not in the raid hours");
                    BlockPos entrance = colony.getCenter();
                    BlockPos there = helper.absolutePos(new BlockPos(52, SURFACE, 52));
                    List<BlockPos> trail = new ArrayList<>();
                    int steps = (int) Math.ceil(Math.hypot(there.getX() - entrance.getX(), there.getZ() - entrance.getZ()) / 2.0);
                    for (int i = 0; i <= steps; i++) {
                        double t = i / (double) steps;
                        int x = entrance.getX() + (int) Math.round((there.getX() - entrance.getX()) * t);
                        int z = entrance.getZ() + (int) Math.round((there.getZ() - entrance.getZ()) * t);
                        trail.add(level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                                new BlockPos(x, entrance.getY(), z)));
                    }
                    MatabeleScenes.termitesAt(helper, there);
                    Raid raid = raids.raidForTests(level, there, 2, trail, null);
                    helper.assertTrue(raid != null, "no dusk raid set out; " + raids.describe(level));
                    helper.assertTrue(!raid.keepsNoHours(), "a raid set out in the raid hours keeps no hours");
                    column[0] = raid;
                })
                .thenWaitUntil(() -> helper.assertTrue(column[0].stage() == Raid.Stage.MARCH_OUT
                        && level.getEntity(column[0].leader()) instanceof MatabeleEntity leader && column[0].alongOut(leader.blockPosition()) > 4.0,
                        "the dusk raid is not out on the march yet; " + raids.describe(level)))
                .thenExecute(() -> clock.skipTo(19.5))
                .thenWaitUntil(() -> helper.assertTrue(column[0].turnedAtDusk(), "the raid out at 19:30 did not turn home at dusk; " + raids.describe(level)))
                .thenWaitUntil(() -> helper.assertTrue(raids.column() == null, "the raid turned home at dusk is not home yet; " + raids.describe(level)))
                .thenExecute(() -> {
                    Raid raid = column[0];
                    helper.assertTrue(raid.attackedAt() < 0, "the raid turned home at dusk on the march attacked");
                    helper.assertTrue(raid.cameHome() >= 1, "nobody came home with the dusk raid: " + raid.endedWhy());
                    Raids.Find find = raid.find();
                    helper.assertTrue(raids.finds().contains(find) && raids.missesAt(find.at()) == 0,
                            "a raid turned home at dusk counted as an empty check of the spot; " + raids.describe(level));
                    helper.assertTrue("dusk".equals(raid.turnedBy()), "the dusk raid says it turned for " + raid.turnedBy());
                    // R7, unloaded land: no raid sets out to a spot in land not loaded (the find is only remembered).
                    BlockPos far = colony.getCenter().offset(600, 0, 0);
                    Raid none = raids.raidForTests(level, far, 2, List.of(colony.getCenter(), far), null);
                    helper.assertTrue(none == null && raids.whyNoRaid() != null && raids.whyNoRaid().contains("not loaded"),
                            "a raid set out to land not loaded, or not for that: " + raids.whyNoRaid());
                })
                // M8 step 3e, rain: the next morning a raid sets out dry in the raid hours (one more of the day's raids);
                // rain begins while it marches: it turns home where it is, like dusk, attacks nothing, and the spot is no
                // empty check. No raid may set out in the rain (the raid hours stop).
                .thenExecute(() -> {
                    clock.skipTo(7.0);
                    helper.assertTrue(raids.isRaidTime(level) && !raids.isDusk(level), "7:00 is not in the raid hours");
                    int before = raids.raidsToday(level);
                    BlockPos entrance = colony.getCenter();
                    BlockPos there = helper.absolutePos(new BlockPos(52, SURFACE, 52));
                    List<BlockPos> trail = new ArrayList<>();
                    int steps = (int) Math.ceil(Math.hypot(there.getX() - entrance.getX(), there.getZ() - entrance.getZ()) / 2.0);
                    for (int i = 0; i <= steps; i++) {
                        double t = i / (double) steps;
                        int x = entrance.getX() + (int) Math.round((there.getX() - entrance.getX()) * t);
                        int z = entrance.getZ() + (int) Math.round((there.getZ() - entrance.getZ()) * t);
                        trail.add(level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                                new BlockPos(x, entrance.getY(), z)));
                    }
                    Raid raid = raids.raidForTests(level, there, 2, trail, null);
                    helper.assertTrue(raid != null, "no morning raid set out; " + raids.describe(level));
                    helper.assertTrue(!raid.keepsNoHours(), "a raid set out in the morning raid hours keeps no hours");
                    helper.assertTrue(raids.raidsToday(level) == before + 1, "the morning raid was not counted as one of the day's raids ("
                            + before + " before, " + raids.raidsToday(level) + " after)");
                    column[0] = raid;
                })
                .thenWaitUntil(() -> helper.assertTrue(column[0].stage() == Raid.Stage.MARCH_OUT
                        && level.getEntity(column[0].leader()) instanceof MatabeleEntity leader && column[0].alongOut(leader.blockPosition()) > 4.0,
                        "the morning raid is not out on the march yet; " + raids.describe(level)))
                .thenExecute(() -> {
                    colony.setRainForTests(true);
                    helper.assertTrue(!raids.isRaidTime(level), "the raid hours go on in the rain");
                })
                .thenWaitUntil(() -> helper.assertTrue(column[0].turnedAtDusk() && "rain".equals(column[0].turnedBy()),
                        "the raid out in the rain did not turn home for it (" + column[0].turnedBy() + "); " + raids.describe(level)))
                .thenWaitUntil(() -> helper.assertTrue(raids.column() == null, "the raid turned home by rain is not home yet; " + raids.describe(level)))
                .thenExecute(() -> {
                    Raid raid = column[0];
                    colony.setRainForTests(null);
                    helper.assertTrue(raid.attackedAt() < 0, "the raid turned home by rain on the march attacked");
                    helper.assertTrue(raid.cameHome() >= 1, "nobody came home with the rain raid: " + raid.endedWhy());
                    helper.assertTrue(raids.finds().contains(raid.find()) && raids.missesAt(raid.find().at()) == 0,
                            "a raid turned home by rain counted as an empty check of the spot; " + raids.describe(level));
                    // BUGS 172: a raid the raid command sets out is not one of the colony's own raids of the day (to the
                    // rain raid's spot: the first spot's trail was faded on purpose above, so nobody knows the way there).
                    int before = raids.raidsToday(level);
                    Raid commanded = raids.raidByCommandForTests(level, raid.find());
                    helper.assertTrue(commanded != null, "the raid command set out no raid: " + raids.whyNoRaid());
                    helper.assertTrue(raids.raidsToday(level) == before, "the raid command's raid was counted among the day's raids ("
                            + before + " before, " + raids.raidsToday(level) + " after)");
                })
                .thenSucceed();
    }

    /**
     * BUGS 360 (BUGS 351's cause): a raid follows the line its scout laid on its latest walk home, never an older trail to
     * the same spot still smelt (there the termites had cased a fallen branch in mud since, and every raid stood at it).
     * A scout's first find lays its line; a column walks it (a column's trail, lasting longer); a scout home later from
     * the same spot by another way lays its new line, the old one is dropped, and the next raid there follows the new.
     */
    @GameTest(template = "arena", timeoutTicks = 1200, skyAccess = true, batch = "matabele_raids")
    public static void aRaidFollowsItsScoutsNewestLineNotAnOlderTrailToTheSameSpot(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TestClock clock = TestClock.still(helper, 21.0); // (night: the colony sets out no raid by itself to the finds)
        TestScenes.shapeGround(helper, 45, (x, z) -> 0);
        MatabeleScenes.deadMound(helper, NEST, NEST);
        Colony colony = MatabeleScenes.colony(helper, NEST + 6, NEST, 20);
        Raids raids = colony.part(SavannaParts.RAIDS).orElse(null);
        helper.assertTrue(raids != null, "a Matabele colony has no raids part");
        BlockPos at = helper.absolutePos(new BlockPos(46, SURFACE, NEST + 4));
        BlockPos bend = helper.absolutePos(new BlockPos(36, SURFACE, NEST + 14)); // (the newer way bows 10 blocks aside)
        helper.startSequence()
                .thenIdle(40)
                .thenExecute(() -> {
                    BlockPos entrance = colony.getCenter();
                    List<BlockPos> straight = groundLine(level, List.of(entrance, at));
                    List<BlockPos> bowed = groundLine(level, List.of(entrance, bend, at));
                    raids.found(level, at, 2, straight, null);
                    Raids.Find find = raids.finds().stream().filter(one -> one.at().equals(at)).findFirst().orElse(null);
                    helper.assertTrue(find != null, "the scout's find was not remembered; " + raids.describe(level));
                    helper.assertTrue(raids.column() == null, "a raid set out at night by itself");
                    helper.assertTrue(raids.trails().all().size() == 1, "the scout's line was not laid as one trail; " + raids.describe(level));
                    com.antcolonies.savanna.colony.ScentTrails.Trail old = raids.trails().all().get(0);
                    old.walked(level.getGameTime()); // (a column walked it: a column's trail, fresher and longer lasting)
                    raids.found(level, at, 2, bowed, null);
                    helper.assertTrue(!raids.trails().all().contains(old), "the find's old trail was kept beside its scout's new line");
                    MatabeleScenes.termitesAt(helper, at); // (no raid sets out to a spot with no termites)
                    Raid raid = raids.raidByCommandForTests(level, find);
                    helper.assertTrue(raid != null, "no raid set out; " + raids.whyNoRaid());
                    helper.assertTrue(raid.trail() != old, "the raid follows the older trail, not its scout's newest line");
                    double nearBend = raid.trail().points().stream().mapToDouble(p -> flat(p, bend)).min().orElse(99);
                    helper.assertTrue(nearBend <= 1.5, "the raid's trail does not run the scout's new way (nearest point "
                            + Math.round(nearBend) + " from its bend)");
                })
                .thenSucceed();
    }

    /**
     * BUGS 478 (the 4-server soak of 2026-11-27: a spot whose termites always fled down their gallery was raided again
     * and again, every raid home empty, and the colony starved from 54 to 4): a spot's empty checks are kept by the place,
     * not on the find. A scout smelling termites there again does not clear them (only a raid home with termites does);
     * after {@code spot_misses} in a row the find is forgotten and the place given up: termites smelt there, or a few
     * blocks off, are worth no raid however many, and a find made there again starts with its misses. The place is saved,
     * and fades {@code spot_fade_ticks} after its last empty check; a place farther off is untouched.
     */
    @GameTest(template = "arena", timeoutTicks = 1200, skyAccess = true, batch = "matabele_raids")
    public static void aPlaceWhereRaidsKeepComingHomeEmptyIsGivenUpEvenWhenAScoutFindsItAgain(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TestClock clock = TestClock.still(helper, 21.0); // (night: the colony sets out no raid by itself to the finds)
        TestScenes.shapeGround(helper, 45, (x, z) -> 0);
        MatabeleScenes.deadMound(helper, NEST, NEST);
        Colony colony = MatabeleScenes.colony(helper, NEST + 6, NEST, 20);
        Raids raids = colony.part(SavannaParts.RAIDS).orElse(null);
        helper.assertTrue(raids != null, "a Matabele colony has no raids part");
        SavannaNumbers.ScoutNumbers numbers = raids.numbers();
        helper.assertTrue(numbers != null && numbers.spotMisses() == 2, "this test is written for spot_misses 2");
        BlockPos at = helper.absolutePos(new BlockPos(46, SURFACE, NEST + 4));
        BlockPos near = at.offset(3, 0, -2); // (the same patch, a scout's find a few blocks over)
        BlockPos elsewhere = helper.absolutePos(new BlockPos(NEST + 6, SURFACE, 52));
        helper.startSequence()
                .thenIdle(40)
                .thenExecute(() -> {
                    List<BlockPos> line = groundLine(level, List.of(colony.getCenter(), at));
                    raids.found(level, at, 60, line, null);
                    Raids.Find find = raids.finds().stream().filter(one -> one.at().equals(at)).findFirst().orElse(null);
                    helper.assertTrue(find != null && raids.missesAt(at) == 0, "the scout's find was not remembered fresh; " + raids.describe(level));
                    raids.foundEmpty(level, find); // (a raid there came home with nothing)
                    helper.assertTrue(raids.finds().contains(find) && raids.missesAt(at) == 1, "one empty raid: the find should be kept with 1 miss, it has "
                            + raids.missesAt(at) + "; " + raids.describe(level));
                    raids.found(level, near, 60, groundLine(level, List.of(colony.getCenter(), near)), null);
                    helper.assertTrue(raids.missesAt(at) == 1, "a scout smelling termites there again cleared the raids' empty check");
                    raids.foundEmpty(level, find); // (the next raid home empty too)
                    helper.assertTrue(!raids.finds().contains(find), "two empty raids in a row: the find is still remembered");
                    helper.assertTrue(raids.givenUp(at) && raids.givenUp(near), "two empty raids in a row: the place is not given up");
                    helper.assertTrue(!raids.worthARaid(at, 999) && !raids.worthARaid(near, 999), "termites at a given-up place are worth a raid");
                    helper.assertTrue(!raids.givenUp(elsewhere) && raids.worthARaid(elsewhere, 999), "a place 30 blocks off was given up with it");
                    raids.reloadForTests();
                    helper.assertTrue(raids.givenUp(at) && raids.missesAt(near) == 2, "the given-up place was not saved");
                    raids.ageMissesForTests(numbers.spotFadeTicks() + 1); // (three days with no empty check there)
                })
                .thenIdle(30) // (the raids' once-a-second clock)
                .thenExecute(() -> {
                    helper.assertTrue(!raids.givenUp(at) && raids.missesAt(at) == 0, "the given-up place never faded");
                    helper.assertTrue(raids.worthARaid(at, 999), "a faded place is still worth no raid");
                })
                .thenSucceed();
    }

    /**
     * BUGS 614 (the user's report 2026-12-08, "all these matabele ants are stuck"): a scout's line laid out of sight has
     * only a guessed height, straight from the nest's (a dead mound's top) to the find's (the top of a standing dead trunk
     * 8 blocks up); laid as a trail, every point of the way lies on ground an ant can stand on, on the grass, never in
     * the air over it (where the raid shown there fell off its trail and stood with no way to it) nor on the trunk.
     */
    @GameTest(template = "arena", timeoutTicks = 200, skyAccess = true)
    public static void aLineLaidOutOfSightLiesOnTheGround(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int middle = TestScenes.MIDDLE;
        TestScenes.deepGround(helper);
        TestClock.still(helper, 13.0); // (between the raid hours: no raid sets out by itself)
        MatabeleScenes.deadMound(helper, middle, middle);
        Colony colony = MatabeleScenes.colony(helper, middle + 9, middle, 30);
        Raids raids = colony.part(SavannaParts.RAIDS).orElseThrow();
        for (int up = 0; up < 8; up++) {
            helper.setBlock(new BlockPos(40, SURFACE + up, 36), TreeBlocks.BLEACHED_LOG.get().defaultBlockState());
        }
        BlockPos find = helper.absolutePos(new BlockPos(40, SURFACE + 7, 36)); // (the trunk's top block, as a dead trunk's food is known)
        BlockPos entrance = colony.getCenter();
        int ground = helper.absolutePos(new BlockPos(0, SURFACE, 0)).getY();
        helper.runAfterDelay(5, () -> {
            raids.rememberForTests(find, 12, level.getGameTime());
            Raids.Find remembered = raids.finds().stream().filter(f -> f.at().equals(find)).findFirst().orElseThrow();
            List<BlockPos> guess = remembered.trail();
            long hanging = guess.stream().filter(p -> p.getY() >= ground + 3).count();
            helper.assertTrue(hanging >= guess.size() / 2, "the guessed line should hang over the grass (" + hanging + " of " + guess.size()
                    + " points 3 or more up): the scene does not show the bug " + guess);
            var trail = raids.trails().lay(level, entrance, find, guess, level.getGameTime(), false);
            List<String> wrong = new ArrayList<>();
            for (BlockPos p : trail.points()) {
                if (com.antcolonies.savanna.colony.RaidGround.flat(p, entrance) <= 2.5 || com.antcolonies.savanna.colony.RaidGround.flat(p, find) <= 2.0) {
                    continue; // (the entrance's own points are kept as laid; the find itself is no place on the way)
                }
                boolean onTrunk = level.getBlockState(p.below()).is(TreeBlocks.TREE_WOOD);
                if (!com.antcolonies.savanna.colony.RaidGround.canStand(level, p) || onTrunk) {
                    wrong.add(helper.relativePos(p).toShortString() + (onTrunk ? " on the trunk" : " in the air"));
                }
            }
            helper.assertTrue(wrong.isEmpty(), wrong.size() + " point(s) of the way off the ground: " + wrong);
            helper.succeed();
        });
    }

    /** A scent line on the ground through these places, a point every 2 blocks (flat), the first place first. */
    private static List<BlockPos> groundLine(ServerLevel level, List<BlockPos> through) {
        List<BlockPos> line = new ArrayList<>();
        for (int leg = 0; leg + 1 < through.size(); leg++) {
            BlockPos from = through.get(leg), to = through.get(leg + 1);
            int steps = (int) Math.ceil(Math.hypot(to.getX() - from.getX(), to.getZ() - from.getZ()) / 2.0);
            for (int i = leg == 0 ? 0 : 1; i <= steps; i++) {
                double t = i / (double) steps;
                line.add(level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                        new BlockPos(from.getX() + (int) Math.round((to.getX() - from.getX()) * t), from.getY(),
                                from.getZ() + (int) Math.round((to.getZ() - from.getZ()) * t))));
            }
        }
        return line;
    }

    /**
     * Raid scouts search like real ants (2026-11-04, in place of R5's rings and slices), the scouts' memory asked of the
     * colony directly (no ant walks; at 3:00 no scout sets out by itself). Three new scouts get their own ways out,
     * spread round the nest (40 degrees or more apart), and each keeps its way trip after trip; a trip walks out a share
     * of the scout's reach (the first range at first). The search range bug in its new form: a scout that only set out
     * and came back, or came home after searching less than {@code searched_share} of its trip time, learns nothing, its
     * reach and way unchanged. A trip it really searched empty grows its reach by {@code range_step} (its way drifting a
     * little) up to {@code most_range}; then its way swings instead. The colony's reach is its scouts' farthest. A find
     * 20 blocks out turns its way to the find and its reach back to the first range. Choosiness (kept from R5): a find
     * needs more worth the farther it is, and less the hungrier the colony.
     */
    @GameTest(template = "arena", timeoutTicks = 600, skyAccess = true, batch = "matabele_scouts")
    public static void eachScoutKeepsItsOwnWayAndItsReachGrowsOnlyAfterTripsItReallySearchedThenShrinksToItsFind(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TestClock.still(helper, 3.0); // (night: no scout sets out by itself; the scouts' trips are the test's own)
        TestScenes.shapeGround(helper, 45, (x, z) -> 0);
        Colony dead = MatabeleScenes.deadMound(helper, NEST, NEST);
        Colony colony = MatabeleScenes.colony(helper, NEST + 6, NEST, 20);
        Raids raids = colony.part(SavannaParts.RAIDS).orElse(null);
        PreyPile pile = colony.part(SavannaParts.PREY_PILE).orElse(null);
        helper.assertTrue(raids != null && pile != null, "a Matabele colony has no raids part or prey pile");
        helper.startSequence()
                .thenIdle(20)
                .thenExecute(() -> {
                    SavannaNumbers.ScoutNumbers numbers = raids.numbers();
                    SavannaNumbers.SearchNumbers search = raids.scouts().search();
                    int first = numbers.firstRange();
                    int step = numbers.rangeStep();
                    int most = numbers.mostRange();
                    List<MatabeleEntity> majors = colony.population().realMembers(level).stream()
                            .filter(ant -> ant instanceof MatabeleEntity matabele && matabele.hasMajorBody())
                            .map(ant -> (MatabeleEntity) ant).limit(3).toList();
                    helper.assertTrue(majors.size() == 3, "fewer than 3 real majors in the colony: " + majors.size());
                    MatabeleEntity a = majors.get(0);
                    helper.assertTrue(raids.scouts().range() == first, "the colony's reach starts at " + raids.scouts().range());

                    // each new scout its own way, spread from the others'; each keeps it
                    List<Double> ways = new ArrayList<>();
                    for (MatabeleEntity major : majors) {
                        Scouts.Trip trip = raids.scouts().plan(level, major);
                        helper.assertTrue(trip != null && trip.find() == null && trip.reach() == first, "a new scout's first trip is " + trip);
                        helper.assertTrue(trip.out() >= Math.floor(first * search.outNear()) - 1 && trip.out() <= Math.ceil(first * search.outFar()) + 1,
                                "a trip walks out " + trip.out() + " blocks of a reach of " + first);
                        helper.assertTrue(major.scoutMemory().hasHeading() && Math.abs(Scouts.turnBetween(trip.heading(), major.scoutMemory().heading())) < 1e-6,
                                "the trip does not go the scout's own way");
                        ways.add(trip.heading());
                    }
                    for (int i = 0; i < ways.size(); i++) {
                        for (int j = i + 1; j < ways.size(); j++) {
                            double gap = Math.toDegrees(Math.abs(Scouts.turnBetween(ways.get(i), ways.get(j))));
                            helper.assertTrue(gap >= 40, "two new scouts' ways are only " + Math.round(gap) + " degrees apart: " + ways);
                        }
                    }
                    double aWay = a.scoutMemory().heading();
                    Scouts.Trip trip = raids.scouts().plan(level, a);
                    helper.assertTrue(trip != null && Math.abs(Scouts.turnBetween(trip.heading(), aWay)) < 1e-6, "the scout's next trip changed its way");

                    // the search range bug, in its new form: setting out is not searching
                    raids.scouts().setOut(a, trip);
                    raids.scouts().back(a);
                    helper.assertTrue(a.scoutMemory().reach(first) == first && raids.scouts().range() == first,
                            "a scout's reach grew from only setting out: " + a.scoutMemory().reach(first));
                    int least = (int) Math.ceil(numbers.tripTicks() * search.searchedShare());
                    helper.assertTrue(!raids.scouts().cameHomeEmpty(level, a, trip, least - 20, "the test"),
                            "a trip cut short counted as searched empty");
                    helper.assertTrue(a.scoutMemory().reach(first) == first && Math.abs(Scouts.turnBetween(a.scoutMemory().heading(), aWay)) < 1e-6,
                            "a trip cut short changed the scout's reach or way");

                    // trips really searched empty: farther each time, the way drifting a little
                    helper.assertTrue(raids.scouts().cameHomeEmpty(level, a, trip, least, "the test"), "a trip searched long enough did not count");
                    helper.assertTrue(a.scoutMemory().reach(first) == first + step && raids.scouts().range() == first + step,
                            "after a trip searched empty the scout's reach is " + a.scoutMemory().reach(first) + ", the colony's " + raids.scouts().range());
                    double drift = Math.toDegrees(Math.abs(Scouts.turnBetween(aWay, a.scoutMemory().heading())));
                    helper.assertTrue(drift < 90, "the scout's way swung " + Math.round(drift) + " degrees after one empty trip (it drifts)");
                    for (int i = 0; i < 40 && a.scoutMemory().reach(first) < most; i++) {
                        raids.scouts().cameHomeEmpty(level, a, raids.scouts().plan(level, a), numbers.tripTicks(), "the test");
                        var misses = a.scoutMemory().emptyWays();
                        helper.assertTrue(misses.size() == Math.min(3, i + 2)
                                && Scouts.gapTo(a.scoutMemory().heading(), misses) >= Math.toRadians(i == 0 ? 82 : 52),
                                "Repeated empty sector after " + misses + " heading " + a.scoutMemory().heading());
                    }
                    helper.assertTrue(a.scoutMemory().reach(first) == most && raids.scouts().range() == most,
                            "the reach did not grow to the most, " + most + ": " + a.scoutMemory().reach(first));
                    Scouts.Trip far = raids.scouts().plan(level, a);
                    helper.assertTrue(far != null && far.reach() == most && far.out() <= Math.ceil(most * search.outFar()) + 1,
                            "a trip at the most reach is " + far);
                    raids.scouts().cameHomeEmpty(level, a, far, numbers.tripTicks(), "the test");
                    helper.assertTrue(a.scoutMemory().reach(first) == most, "the reach grew past the most: " + a.scoutMemory().reach(first));
                    helper.assertTrue(a.scoutMemory().emptyTrips() >= (most - first) / step + 1, "empty trips counted " + a.scoutMemory().emptyTrips());

                    // choosiness (Frank and Linsenmair 2017)
                    BlockPos center = colony.getCenter();
                    double near = raids.need(center.offset(10, 0, 0));
                    double farNeed = raids.need(center.offset(60, 0, 0));
                    helper.assertTrue(near < farNeed, "a find 10 blocks out needs " + near + ", one 60 out " + farNeed + ": not more the farther");
                    helper.assertTrue(pile.stock(level, 2) == 2, "the pile did not take 2 layers");
                    double fedFar = raids.need(center.offset(60, 0, 0));
                    helper.assertTrue(fedFar > farNeed, "fed, a find 60 out needs " + fedFar + ", hungry " + farNeed + ": not less the hungrier");
                    // (the user's report, 2026-11-08: scouts passed over mud-covered branches and trees) a feeding place fed
                    // at by day is a rich site, worth a raid at the scouts' whole reach even for a fed colony
                    double placeWorth = 3.0 * raids.choosing().byDayTermites();
                    double fedEdge = raids.need(center.offset(most, 0, 0));
                    helper.assertTrue(placeWorth >= fedEdge, "a feeding place is worth " + placeWorth + " but a fed colony needs "
                            + fedEdge + " at its whole reach, " + most + " blocks: scouts would pass feeding places over");

                    // a find 20 blocks out to the east: its way turns to the find, its reach shrinks back
                    raids.scouts().foundBy(level, a, center.offset(20, 0, 0));
                    helper.assertTrue(a.scoutMemory().reach(first) == Math.max(first, 20 + search.findMargin()) && a.scoutMemory().emptyTrips() == 0
                            && a.scoutMemory().emptyWays().isEmpty(),
                            "after a find 20 out the scout's reach is " + a.scoutMemory().reach(first));
                    helper.assertTrue(Math.abs(Scouts.turnBetween(a.scoutMemory().heading(), 0.0)) < 0.05,
                            "after a find to the east the scout's way is " + Math.round(Math.toDegrees(a.scoutMemory().heading())) + " degrees");
                    helper.assertTrue(raids.scouts().range() == first, "after the find the colony's reach is " + raids.scouts().range());
                    Scouts.Trip after = raids.scouts().plan(level, a);
                    helper.assertTrue(after != null && after.reach() == first && Math.abs(Scouts.turnBetween(after.heading(), 0.0)) < 0.05,
                            "the trip after the find is " + after);

                    // review R6-3: a major with an open wound is no scout (the raid's own rule: the hurt rest until
                    // the wound closes); the scout command passes every wounded major over and takes the whole one
                    List<MatabeleEntity> all = colony.population().realMembers(level).stream()
                            .filter(ant -> ant instanceof MatabeleEntity matabele && matabele.hasMajorBody())
                            .map(ant -> (MatabeleEntity) ant).toList();
                    MatabeleEntity whole = all.get(all.size() - 1);
                    all.stream().filter(major -> major != whole).forEach(major -> major.wounds().setForTests(20, null));
                    MatabeleEntity sent = raids.scouts().sendNow(level);
                    helper.assertTrue(sent == whole, "with every other major freshly wounded the scout command sent "
                            + (sent == null ? "nobody" : sent.wounds().isOpen() ? "a wounded major" : "another major") + " of " + all.size());
                    helper.assertTrue(raids.scouts().mayScout(level, whole), "the whole major the command sent may not scout");
                    whole.wounds().setForTests(20, null);
                    helper.assertTrue(!raids.scouts().mayScout(level, whole), "a major with a fresh wound may set out scouting");
                })
                .thenSucceed();
    }

    /**
     * Raid scouts search like real ants, on real walks: a hungry colony of 150 (3 scouts) on an empty plain, no termites
     * anywhere. The scouts set out their own ways, spread round the nest; each walks out, then searches on a winding path
     * (steps turning this way and that, not a straight line or a neat sweep); with nothing found they come home empty,
     * and a scout that really searched goes farther next time (its reach grows past the first range).
     */
    @GameTest(template = "arena", timeoutTicks = 16000, skyAccess = true, batch = "matabele_scouts")
    public static void scoutsSetOutTheirOwnWaysSearchOnWindingPathsAndReachFartherAfterEmptyTrips(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        level.getServer().tickRateManager().setTickRate(2000.0F);
        TestClock.still(helper, 13.0); // (scouts search all day)
        TestScenes.shapeGround(helper, 65, (x, z) -> 0);
        Colony dead = MatabeleScenes.deadMound(helper, 30, 32);
        Colony colony = MatabeleScenes.colony(helper, 34, 32, 150);
        Raids raids = colony.part(SavannaParts.RAIDS).orElse(null);
        helper.assertTrue(raids != null, "a Matabele colony has no raids part");
        int first = raids.numbers().firstRange();
        java.util.Map<java.util.UUID, List<BlockPos>> paths = new java.util.HashMap<>();
        helper.onEachTick(() -> {
            for (var insect : colony.population().realMembers(level)) {
                if (insect instanceof MatabeleEntity ant && ant.scoutGoalForTests() != null && ant.scoutGoalForTests().isSearchingForTests()) {
                    List<BlockPos> steps = ant.scoutGoalForTests().searchStepsForTests();
                    if (steps.size() > paths.getOrDefault(ant.getUUID(), List.of()).size()) {
                        paths.put(ant.getUUID(), steps);
                    }
                }
            }
        });
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(raids.scouts().headingsForTests().size() >= 3,
                        "not 3 scouts out yet: " + raids.scouts().headingsForTests().size() + "; " + raids.describe(level)))
                .thenExecute(() -> {
                    List<Double> ways = new ArrayList<>(raids.scouts().headingsForTests().values());
                    double smallest = 360;
                    for (int i = 0; i < ways.size(); i++) {
                        for (int j = i + 1; j < ways.size(); j++) {
                            smallest = Math.min(smallest, Math.toDegrees(Math.abs(Scouts.turnBetween(ways.get(i), ways.get(j)))));
                        }
                    }
                    helper.assertTrue(smallest >= 30, "two scouts of one colony set out only " + Math.round(smallest) + " degrees apart");
                })
                .thenWaitUntil(() -> helper.assertTrue(paths.values().stream().anyMatch(steps -> steps.size() >= 12),
                        "no scout has searched 12 steps yet"))
                .thenExecute(() -> {
                    List<BlockPos> steps = paths.values().stream().max(java.util.Comparator.comparingInt(List::size)).orElseThrow();
                    double walked = 0;
                    int turns = 0;
                    for (int i = 1; i < steps.size(); i++) {
                        walked += flat(steps.get(i - 1), steps.get(i));
                        if (i >= 2) {
                            double before = Math.atan2(steps.get(i - 1).getZ() - steps.get(i - 2).getZ(), steps.get(i - 1).getX() - steps.get(i - 2).getX());
                            double now = Math.atan2(steps.get(i).getZ() - steps.get(i - 1).getZ(), steps.get(i).getX() - steps.get(i - 1).getX());
                            if (Math.abs(Scouts.turnBetween(before, now)) > Math.toRadians(15)) {
                                turns++;
                            }
                        }
                    }
                    double straight = flat(steps.get(0), steps.get(steps.size() - 1));
                    helper.assertTrue(walked > straight * 1.5, "the search path is not winding: walked " + Math.round(walked)
                            + " blocks to get " + Math.round(straight) + " from its start");
                    helper.assertTrue(turns * 3 >= steps.size() - 2, "the search path turned at only " + turns + " of " + (steps.size() - 2) + " steps");
                })
                .thenWaitUntil(() -> helper.assertTrue(colony.population().realMembers(level).stream()
                                .anyMatch(ant -> ant instanceof MatabeleEntity matabele && matabele.scoutMemory().reach(first) > first),
                        "no scout's reach grew after an empty trip; " + raids.describe(level)))
                .thenSucceed();
    }

    /** The march test: how far (flat) a place is from the segment from a to b. */
    private static double offSegment(BlockPos p, BlockPos a, BlockPos b) {
        double dx = b.getX() - a.getX(), dz = b.getZ() - a.getZ();
        double t = net.minecraft.util.Mth.clamp(((p.getX() - a.getX()) * dx + (p.getZ() - a.getZ()) * dz) / Math.max(1.0E-6, dx * dx + dz * dz), 0.0, 1.0);
        return Math.hypot(p.getX() - (a.getX() + t * dx), p.getZ() - (a.getZ() + t * dz));
    }

    private static double flat(BlockPos a, BlockPos b) {
        return Math.hypot(a.getX() - b.getX(), a.getZ() - b.getZ());
    }

    /**
     * Every real major of the colony takes the way toward this place (the scene's) as its own way out: the scene's
     * termites lie that way (raid scouts search like real ants: a new scout's way is random, and a scene with one scout
     * could otherwise wait many trips for it to turn there).
     */
    private static void scoutsHeadToward(GameTestHelper helper, Colony colony, int x, int z) {
        BlockPos center = colony.getCenter();
        BlockPos to = helper.absolutePos(new BlockPos(x, SURFACE, z));
        double way = Math.atan2(to.getZ() - center.getZ(), to.getX() - center.getX());
        for (var insect : colony.population().realMembers(helper.getLevel())) {
            if (insect instanceof MatabeleEntity ant && ant.hasMajorBody()) {
                ant.scoutMemory().setHeading(way);
            }
        }
    }

    /** The colony's real ant with this id (null none). */
    @org.jetbrains.annotations.Nullable
    private static MatabeleEntity scoutNamed(ServerLevel level, Colony colony, @org.jetbrains.annotations.Nullable java.util.UUID id) {
        for (var insect : colony.population().realMembers(level)) {
            if (insect instanceof MatabeleEntity ant && ant.getUUID().equals(id)) {
                return ant;
            }
        }
        return null;
    }

    /** A stage may last this much past its own longest time (ticks): the column works itself out every few ticks. */
    private static final long SLACK = 300;

    /** Raid flow: raiders in a raid's waits still at least this share of the time (they shuffle a step now and then). */
    private static final double RAID_WAIT_STILL = 0.6;

    /** How the game holds the chunk at {@code pos} (for a failure message): forced, its status, entities running. */
    private static String chunkState(ServerLevel level, BlockPos pos) {
        net.minecraft.world.level.ChunkPos chunk = new net.minecraft.world.level.ChunkPos(pos);
        net.minecraft.world.level.chunk.LevelChunk now = level.getChunkSource().getChunkNow(chunk.x, chunk.z);
        return chunk + " forced " + level.getForcedChunks().contains(chunk.toLong()) + ", status "
                + (now == null ? "not loaded" : now.getFullStatus()) + ", entities running " + level.isPositionEntityTicking(pos)
                + ", entities loaded " + level.areEntitiesLoaded(chunk.toLong()) + ", game tick " + level.getGameTime();
    }

    /**
     * The march on real lumpy ground (the user's raid of 2026-11-08 at 19:43, "a bungled mess the whole way there and very
     * slow"): the user's own savanna, Matabele colony and termites put back from their report
     * ({@code data/antcolonies/test_places/raid_bumps}), every raider home in the nest, a raid to the colony's own find
     * about 100 blocks out over bumps and holes. Every earlier march test ran on flat ground, where none of this showed.
     * The column must get there whole: no raider out standing still in one spot 10 s while the front walks on (the
     * report: about 15 piled at one grass bump with a hole beside it), at most one left behind stuck, most of the column
     * near the front when it gets there, and the attack soon after.
     */
    @GameTest(template = "arena", timeoutTicks = 9000, skyAccess = true, batch = "matabele_bumps")
    public static void aRaidMarchesOverTheUsersLumpySavannaWithoutPilingUp(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        com.antcolonies.watch.Replay replay;
        try {
            replay = readTestPlace("raid_bumps");
        } catch (RuntimeException e) {
            helper.fail("the lumpy savanna could not be read: " + e.getMessage());
            return;
        }
        level.getServer().tickRateManager().setTickRate(2000.0F);
        long homeGameTime = level.getGameTime();
        long startTick = helper.getTick();
        long before = level.getGameTime();
        com.antcolonies.watch.Replay.Put put = replay.put(level, 0x5EED_B0B5L);
        com.antcolonies.gametest.ReplayRun.shiftTestClock(helper.testInfo, level.getGameTime() - before);
        TestClock.movingOver(helper, replay.area(), replay.dayTime());
        Colony colony = put.colonies().stream().map(id -> com.antcolonies.colony.ColonyManager.get(level).getColony(id))
                .filter(c -> c != null && c.getSpecies().getPath().equals("megaponera_analis")).findFirst().orElse(null);
        Runnable cleanUp = () -> {
            replay.clear(level, put);
            long jumped = level.getGameTime();
            level.getServer().getWorldData().overworldData().setGameTime(homeGameTime + (helper.getTick() - startTick));
            com.antcolonies.gametest.ReplayRun.shiftTestClock(helper.testInfo, level.getGameTime() - jumped);
            level.setWeatherParameters(24000, 0, false, false);
        };
        if (colony == null) {
            cleanUp.run();
            helper.fail("no Matabele colony in the lumpy savanna");
            return;
        }
        // The place's creatures run only once the game has taken its chunks in; an ant moved before that drops out of
        // sight (BUGS 195: after other tests on the same server it took longer than this test's first 2 ticks).
        long waitFrom = helper.getTick();
        helper.startSequence()
                .thenWaitUntil(() -> {
                    if (!replay.running(level) && helper.getTick() - waitFrom < 2400) {
                        throw new net.minecraft.gametest.framework.GameTestAssertException("the lumpy savanna's creatures not running yet");
                    }
                })
                .thenExecute(() -> {
                    if (!replay.running(level)) {
                        cleanUp.run();
                        helper.fail("the lumpy savanna's creatures were still not running 2400 ticks after it was put back");
                        return;
                    }
                    SavannaMod.LOGGER.info("[bumps test] the lumpy savanna's creatures running {} ticks after it was put back", helper.getTick() - waitFrom);
                    marchOverBumps(helper, level, replay, colony, cleanUp);
                });
    }

    /** The bumps test once its place runs ({@link #aRaidMarchesOverTheUsersLumpySavannaWithoutPilingUp}). */
    private static void marchOverBumps(GameTestHelper helper, ServerLevel level, com.antcolonies.watch.Replay replay, Colony colony, Runnable cleanUp) {
        Raids raids = colony.part(SavannaParts.RAIDS).orElse(null);
        BlockPos reportFind = new BlockPos(2358, 71, -1413);
        Raids.Find find = raids == null ? null : raids.finds().stream()
                .min(java.util.Comparator.comparingDouble(f -> f.at().distSqr(reportFind))).orElse(null);
        if (find == null || find.trail().size() < 5) {
            cleanUp.run();
            helper.fail("the colony remembers no find with a trail; " + (raids == null ? "no raids part" : raids.describe(level)));
            return;
        }
        // Every raider home: the scout a few blocks out along its own trail (home from its find), the rest down in the rooms.
        List<MatabeleEntity> ants = level.getEntitiesOfClass(MatabeleEntity.class, replay.box(),
                ant -> ant.isAlive() && colony.getId().equals(ant.getColonyId()));
        List<BlockPos> rooms = colony.nest().getAllRoomCells(level).stream()
                .filter(cell -> com.antcolonies.savanna.colony.RaidGround.canStand(level, cell)).toList();
        MatabeleEntity scout = ants.stream().filter(ant -> ant.getUUID().equals(find.scout())).findFirst()
                .orElse(ants.stream().filter(MatabeleEntity::hasMajorBody).findFirst().orElse(null));
        if (scout == null || rooms.isEmpty()) {
            cleanUp.run();
            helper.fail("no scout (" + ants.size() + " Matabele) or no rooms (" + rooms.size() + ") in the lumpy savanna's dead mound");
            return;
        }
        BlockPos home = find.trail().get(Math.min(3, find.trail().size() - 1));
        BlockPos by = com.antcolonies.savanna.colony.RaidGround.standAt(level, home.getX() + 0.5, home.getZ() + 0.5, home.getY());
        BlockPos scoutAt = by != null ? by : home;
        scout.moveTo(scoutAt.getX() + 0.5, scoutAt.getY(), scoutAt.getZ() + 0.5);
        int k = 0;
        for (MatabeleEntity ant : ants) {
            if (ant != scout) {
                BlockPos cell = rooms.get(k++ % rooms.size());
                ant.moveTo(cell.getX() + 0.2 + 0.6 * ((k * 7) % 10) / 10.0, cell.getY(), cell.getZ() + 0.2 + 0.6 * ((k * 3) % 10) / 10.0);
                ant.getNavigator().stop();
            }
        }
        scout.getNavigator().stop();
        double trailLength = 0.0;
        for (int i = 1; i < find.trail().size(); i++) {
            trailLength += Math.sqrt(find.trail().get(i).distSqr(find.trail().get(i - 1)));
        }
        SavannaMod.LOGGER.info("[bumps test] {} Matabele, {} rooms, the find at {} worth {}, its trail {} points, {} blocks; the scout at {}",
                ants.size(), rooms.size(), find.at().toShortString(), find.worth(), find.trail().size(), Math.round(trailLength),
                scoutAt.toShortString());
        Raid[] column = {null};
        long[] marchFrom = {-1};
        long[] frontOutAt = {-1};
        long[] gatherAt = {-1};
        long[] attackAt = {-1};
        double[] frontAlongAtGather = {0.0};
        java.util.Set<java.util.UUID> setOut = new java.util.HashSet<>();
        java.util.Map<java.util.UUID, net.minecraft.world.phys.Vec3> anchor = new java.util.HashMap<>();
        java.util.Map<java.util.UUID, Long> anchoredAt = new java.util.HashMap<>();
        java.util.Map<java.util.UUID, Double> frontAlongAtAnchor = new java.util.HashMap<>();
        java.util.Set<java.util.UUID> stalledNow = new java.util.HashSet<>();
        List<String> stalls = new ArrayList<>();
        java.util.Map<BlockPos, Integer> stallSpots = new java.util.HashMap<>();
        int[] nearFront = {0, 0};
        double[] spreadAtGather = {0.0};
        helper.onEachTick(() -> {
            Raid raid = column[0];
            if (raid == null) {
                return;
            }
            long now = helper.getTick();
            Raid.Stage stage = raids.column() == raid ? raid.stage() : null;
            if (stage == Raid.Stage.MARCH_OUT && marchFrom[0] < 0) {
                marchFrom[0] = now;
            }
            if (attackAt[0] < 0 && (stage == null || stage.ordinal() >= Raid.Stage.ATTACK.ordinal())) {
                attackAt[0] = now;
            }
            if (!(level.getEntity(raid.leader()) instanceof MatabeleEntity lead)) {
                return;
            }
            if (stage == Raid.Stage.HALT && gatherAt[0] < 0) {
                gatherAt[0] = now;
                frontAlongAtGather[0] = raid.alongOut(lead.position());
                // How much of the column came with the front: raiders out within 15 blocks of it as it got there.
                double farthest = 0.0;
                for (java.util.UUID id : raid.members()) {
                    if (!id.equals(raid.leader()) && level.getEntity(id) instanceof MatabeleEntity ant && setOut.contains(id)) {
                        double d = ant.position().distanceTo(lead.position());
                        farthest = Math.max(farthest, d);
                        nearFront[1]++;
                        if (d <= 15.0) {
                            nearFront[0]++;
                        }
                    }
                }
                spreadAtGather[0] = farthest;
            }
            if (stage != Raid.Stage.MARCH_OUT) {
                return;
            }
            boolean frontOut = raid.isOutForTests(level, lead);
            if (frontOut && frontOutAt[0] < 0) {
                frontOutAt[0] = now;
            }
            double frontAlong = raid.alongOut(lead.position());
            for (java.util.UUID id : raid.members()) {
                if (id.equals(raid.leader()) || !(level.getEntity(id) instanceof MatabeleEntity ant) || !raid.isOutForTests(level, ant)) {
                    continue;
                }
                setOut.add(id);
                if (frontOutAt[0] < 0) {
                    continue; // (while the scout is still in the nest, the raiders out wait for it at the trail's start)
                }
                net.minecraft.world.phys.Vec3 at = ant.position();
                net.minecraft.world.phys.Vec3 was = anchor.get(id);
                if (was == null || at.distanceTo(was) > 1.5) {
                    anchor.put(id, at);
                    anchoredAt.put(id, now);
                    frontAlongAtAnchor.put(id, frontAlong);
                    stalledNow.remove(id);
                    continue;
                }
                // Stuck in one spot 10 s while the front walked on 5 blocks or more: a pile-up (once per spot).
                if (now - anchoredAt.get(id) >= 200 && frontAlong - frontAlongAtAnchor.get(id) >= 5.0 && stalledNow.add(id)) {
                    BlockPos cell = ant.blockPosition();
                    stallSpots.merge(cell, 1, Integer::sum);
                    if (stalls.size() < 12) {
                        Raid.Order order = raid.orderNow(id);
                        stalls.add(id.toString().substring(0, 4) + " at " + String.format(java.util.Locale.ROOT, "%.1f,%.1f,%.1f", at.x, at.y, at.z)
                                + " (" + (now - marchFrom[0]) / 20 + " s, " + Math.round(raid.alongOut(at)) + " along, the front "
                                + Math.round(frontAlong) + "; going to " + (order == null || order.to() == null ? "-" : order.to().toShortString())
                                + "; under it " + level.getBlockState(cell.below()).getBlock().getName().getString() + ")");
                    }
                }
            }
        });
        helper.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    // (the raid rewrite: the saved place holds no termites, and no raid sets out to a spot with none)
                    MatabeleScenes.termitesAt(helper, find.at());
                    Raid raid = raids.raidByCommandForTests(level, find);
                    if (raid == null && raids.column() != null) {
                        raid = raids.column(); // (the colony set one out by itself to the same find in the raid hours)
                    }
                    if (raid == null) {
                        String why = raids.whyNoRaid() + "; " + raids.describe(level) + "; real Matabele of the colony "
                                + colony.population().realMembers(level).size() + " (centre " + colony.getCenter().toShortString()
                                + ", reach " + colony.foragingRadius() + "); the test's own " + ants.size() + ": "
                                + ants.stream().limit(3).map(ant -> ant.blockPosition().toShortString() + " alive " + ant.isAlive()
                                        + " removed " + ant.getRemovalReason() + " in level " + (level.getEntity(ant.getUUID()) == ant)
                                        + " colony " + colony.getId().equals(ant.getColonyId())).toList()
                                + "; colony in the manager " + (com.antcolonies.colony.ColonyManager.get(level).getColony(colony.getId()) == colony)
                                + "; the scout's chunk: " + chunkState(level, scout.blockPosition());
                        cleanUp.run();
                        helper.fail("no raid set out: " + why);
                        return;
                    }
                    column[0] = raid;
                    SavannaMod.LOGGER.info("[bumps test] the raid: {} raiders to {}", raid.members().size(), find.at().toShortString());
                })
                .thenWaitUntil(() -> helper.assertTrue(attackAt[0] >= 0, "the raid did not get to the attack; "
                        + (column[0] == null ? "no column" : column[0].describe())))
                .thenExecute(() -> {
                    Raid raid = column[0];
                    long dropped = setOut.stream().filter(id -> !raid.members().contains(id)).count();
                    double marchS = gatherAt[0] < 0 || frontOutAt[0] < 0 ? Double.NaN : (gatherAt[0] - frontOutAt[0]) / 20.0;
                    double speed = Double.isNaN(marchS) || marchS <= 0.0 ? Double.NaN : frontAlongAtGather[0] / marchS;
                    double together = nearFront[1] == 0 ? 0.0 : nearFront[0] / (double) nearFront[1];
                    int stuck = stallSpots.values().stream().mapToInt(Integer::intValue).sum();
                    long pileSpots = stallSpots.values().stream().filter(n -> n >= 3).count();
                    SavannaMod.LOGGER.info("[bumps test] the march: the scout out {} s after it began, the front there {} s later ({} blocks a second over {} blocks);"
                                    + " {} raiders came out, {} left the column; {} of {} within 15 blocks of the front as it got there (the farthest {} blocks back);"
                                    + " the attack {} s after the gathering; {} raider(s) stuck 10 s in one spot while the front walked on, {} spot(s) with 3 or more: {}; {}",
                            frontOutAt[0] < 0 ? "-" : (frontOutAt[0] - marchFrom[0]) / 20, String.format(java.util.Locale.ROOT, "%.1f", marchS),
                            String.format(java.util.Locale.ROOT, "%.2f", speed), Math.round(frontAlongAtGather[0]), setOut.size(), dropped,
                            nearFront[0], nearFront[1], Math.round(spreadAtGather[0]),
                            gatherAt[0] < 0 ? "-" : String.format(java.util.Locale.ROOT, "%.1f", (attackAt[0] - gatherAt[0]) / 20.0),
                            stuck, pileSpots, stalls, raid.describe());
                    List<String> faults = new ArrayList<>();
                    if (stuck > 2) {
                        faults.add(stuck + " raiders stood stuck 10 s in one spot while the front walked on: " + stalls);
                    }
                    if (dropped > 1) {
                        faults.add(dropped + " raiders left the column (sent home stuck)");
                    }
                    if (gatherAt[0] < 0) {
                        faults.add("the front never got to the gathering place");
                    } else if (together < 0.75) {
                        faults.add("only " + nearFront[0] + " of " + nearFront[1] + " raiders were within 15 blocks of the front as it got there");
                    }
                    if (gatherAt[0] >= 0 && attackAt[0] - gatherAt[0] > 30 * 20) {
                        faults.add("the attack came " + (attackAt[0] - gatherAt[0]) / 20 + " s after the front got there");
                    }
                    if (setOut.size() * 10 < raid.members().size() * 8) {
                        faults.add("only " + setOut.size() + " of the raiders came out of the nest");
                    }
                    cleanUp.run();
                    if (faults.isEmpty()) {
                        helper.succeed();
                    } else {
                        helper.fail(String.join("; ", faults));
                    }
                });
    }

    /** A place saved for a test in {@code data/antcolonies/test_places/<name>} ({@code place.nbt}, {@code colonies.nbt}). */
    private static com.antcolonies.watch.Replay readTestPlace(String name) {
        java.nio.file.Path folder = net.neoforged.fml.ModList.get().getModFileById(SavannaMod.MODID).getFile()
                .findResource("data", SavannaMod.MODID, "test_places", name);
        try (java.io.InputStream place = java.nio.file.Files.newInputStream(folder.resolve("place.nbt"));
             java.io.InputStream colonies = java.nio.file.Files.newInputStream(folder.resolve("colonies.nbt"))) {
            return com.antcolonies.watch.Replay.read(name, place, colonies, "");
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e.getMessage(), e);
        }
    }
}

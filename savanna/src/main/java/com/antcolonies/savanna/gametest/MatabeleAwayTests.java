package com.antcolonies.savanna.gametest;

import static com.antcolonies.gametest.TestScenes.MIDDLE;
import static com.antcolonies.gametest.TestScenes.SURFACE;

import com.antcolonies.colony.AwayReport;
import com.antcolonies.colony.Caste;
import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.gametest.TestClock;
import com.antcolonies.gametest.TestScenes;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.SavannaSpecies;
import com.antcolonies.savanna.colony.NewLandMounds;
import com.antcolonies.savanna.colony.PreyPile;
import com.antcolonies.savanna.colony.Raids;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.command.MatabeleCommands;
import com.antcolonies.savanna.registry.SavannaEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * M8 step 3f, out of sight: a Matabele colony nobody is near (the far rule: it lives as numbers) still raids. Its prey
 * pile empty and a termite feeding spot remembered, no raid leaves at 13:00 (between the raid hours); in the evening raid
 * hours a raid sets out as numbers, takes termites from the termite colony there and brings them home: the pile fills,
 * the termites have fewer workers, and the away report counts it.
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class MatabeleAwayTests {

    /**
     * The brain while away, step 2 ({@code docs/plans/brain-away-raids.md}): one rule for "is this colony watched". A
     * watcher 84 blocks from the nest (past the far rule's 80) but near one of the colony's ants walking home from the
     * field keeps the colony here and the ant real, past the grace; once the ant is home and nothing of the colony is
     * out near the watcher, the colony goes over to numbers as any far colony does.
     */
    @GameTest(template = "arena", timeoutTicks = 6000, skyAccess = true, batch = "matabele_away_watched")
    public static void aWatcherNearAnAntOutInTheFieldWatchesItsColony(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TestScenes.deepGround(helper);
        TestClock.still(helper, 13.0); // (between the raid hours: no scout's find starts a raid)
        MatabeleScenes.deadMound(helper, MIDDLE, MIDDLE);
        Colony colony = MatabeleScenes.colony(helper, MIDDLE + 9, MIDDLE, 30);
        Raids raids = colony.part(SavannaParts.RAIDS).orElseThrow();
        com.antcolonies.savanna.entity.MatabeleEntity[] out = new com.antcolonies.savanna.entity.MatabeleEntity[1];
        int[] stage = {0};
        long[] stageAt = new long[1];
        helper.onEachTick(() -> {
            long now = helper.getTick();
            BlockPos nest = colony.getCenter();
            switch (stage[0]) {
                case 0 -> {
                    if (now < 5) {
                        return;
                    }
                    // one of the colony's real workers, put 27 blocks out in the field and sent home from there
                    out[0] = com.antcolonies.gametest.TestIsolation.insectsOf(level, colony, com.antcolonies.savanna.entity.MatabeleEntity.class)
                            .stream().filter(mob -> mob.nestCaste() != null && mob.isAlive()).findFirst().orElse(null);
                    helper.assertTrue(out[0] != null, "the colony has no real worker");
                    BlockPos field = helper.absolutePos(new BlockPos(MIDDLE + 36, SURFACE + 1, MIDDLE));
                    out[0].teleportTo(field.getX() + 0.5, field.getY(), field.getZ() + 0.5);
                    raids.sendHome(level, out[0], "test");
                    helper.assertTrue(raids.isGoingHome(out[0].getUUID()), "the ant out in the field was not sent home");
                    colony.away().setOnForTests(true);
                    colony.away().setFarForTests(true);
                    colony.away().setGraceForTests(40L);
                    colony.away().setWatcherForTests(nest.offset(84, 0, 0)); // (the ant is between the watcher and the nest)
                    stage[0] = 1;
                    stageAt[0] = now;
                }
                case 1 -> {
                    if (now - stageAt[0] < 100) { // (well past the grace)
                        return;
                    }
                    double far = Math.sqrt(out[0].blockPosition().distSqr(nest));
                    helper.assertTrue(out[0].isAlive() && !out[0].isRemoved() && raids.isGoingHome(out[0].getUUID()) && far > 8,
                            "the ant was to be still walking home here: " + Math.round(far) + " blocks out, going home " + raids.isGoingHome(out[0].getUUID()));
                    helper.assertTrue(colony.away().isHere(level) && !colony.away().isAway(level),
                            "a watcher 84 blocks from the nest but near the colony's ant in the field does not watch the colony");
                    stage[0] = 2;
                    stageAt[0] = now;
                }
                case 2 -> {
                    if (colony.away().isAway(level) && level.getEntity(out[0].getUUID()) == null) {
                        helper.succeed(); // (home, nothing out near the watcher: far, its real ants folded into the numbers)
                    }
                }
                default -> {
                }
            }
        });
    }

    /**
     * The brain while away, step 3 ({@code docs/plans/brain-away-raids.md}): a raid that set out as numbers is shown as
     * real ants when a watcher comes near where it is. The far scene (a remembered find 39 blocks out at a termite
     * colony's feeding place, the colony far from every watcher); once the raid is out, a watcher stands 56 blocks past
     * the spot, so the raid comes within the far rule's 64 blocks of it over its last 8 blocks, never within the 50
     * where it could be seen appearing. On the way out: a real column marching, its front near the spot, nobody left
     * at the nest end, the raid counted once.
     */
    @GameTest(template = "arena", timeoutTicks = 12000, skyAccess = true, batch = "matabele_away_shown_out")
    public static void aRaidOutAsNumbersIsShownOnItsWayOutWhenAWatcherComesNear(GameTestHelper helper) {
        aRaidOutAsNumbersIsShown(helper, false);
    }

    /**
     * The same, the watcher coming only after the raid has attacked as numbers: the raiders stand regrouping at the spot
     * with the catch in their jaws and walk home; out of the watcher's reach they are numbers again, from where they
     * were (never back at the spot), and the catch reaches the prey pile.
     */
    @GameTest(template = "arena", timeoutTicks = 12000, skyAccess = true, batch = "matabele_away_shown_home")
    public static void aRaidOutAsNumbersIsShownWithItsCatchAfterItsAttack(GameTestHelper helper) {
        aRaidOutAsNumbersIsShown(helper, true);
    }

    private static void aRaidOutAsNumbersIsShown(GameTestHelper helper, boolean afterAttack) {
        ServerLevel level = helper.getLevel();
        level.getServer().tickRateManager().setTickRate(2000.0F);
        TestScenes.deepGround(helper);
        TestClock.still(helper, 8.0); // (the morning raid hours)
        MatabeleScenes.deadMound(helper, MIDDLE, MIDDLE);
        Colony colony = MatabeleScenes.colony(helper, MIDDLE + 9, MIDDLE, 100);
        Raids raids = colony.part(SavannaParts.RAIDS).orElseThrow();
        PreyPile pile = colony.part(SavannaParts.PREY_PILE).orElseThrow();
        BlockPos queenAt = helper.absolutePos(new BlockPos(54, SURFACE, 54));
        helper.spawn(SavannaEntities.TERMITE_QUEEN.get(), 54, SURFACE, 54);
        BlockPos spot = helper.absolutePos(new BlockPos(44, SURFACE, 44));
        int[] stage = {0};
        long[] stageAt = new long[1];
        int[] shown = new int[1];
        int[] caught = new int[1];
        helper.onEachTick(() -> {
            long now = helper.getTick();
            BlockPos nest = colony.getCenter();
            double far = Math.sqrt(nest.distSqr(spot));
            // 56 blocks past the spot, on the line from the nest through it
            BlockPos watcher = BlockPos.containing(spot.getX() + (spot.getX() - nest.getX()) / far * 56, spot.getY(), spot.getZ() + (spot.getZ() - nest.getZ()) / far * 56);
            switch (stage[0]) {
                case 0 -> {
                    if (now < 10) {
                        return;
                    }
                    Colony termites = ColonyManager.get(level).getColonies().stream()
                            .filter(other -> SavannaSpecies.MACROTERMES.equals(other.getSpecies()) && other.getCenter().closerThan(queenAt, 6))
                            .findFirst().orElse(null);
                    helper.assertTrue(termites != null, "no termite colony founded by the queen");
                    termites.population().setOnForTests(true);
                    termites.population().addNewMembers(Caste.WORKER, level.getGameTime(), 200);
                    farToo(termites);
                    raids.rememberForTests(spot, 12, level.getGameTime());
                    helper.assertTrue(raids.isHungry(), "the Matabele colony is not hungry with an empty pile");
                    colony.population().setOnForTests(true);
                    colony.away().setOnForTests(true);
                    colony.away().setFarForTests(true);
                    colony.away().setGraceForTests(40L);
                    colony.away().setWatcherForTests(nest.offset(0, 0, -600)); // (nobody near)
                    stage[0] = 1;
                    stageAt[0] = now;
                }
                case 1 -> {
                    if (!raids.away().isOut()) {
                        helper.assertTrue(now - stageAt[0] < 4000, "no raid set out as numbers from the far colony");
                        return;
                    }
                    helper.assertTrue(raids.column() != null && raids.column().goesAsNumbers() && raids.column().members().isEmpty(),
                            "the far colony's raid set out with real ants in the world");
                    if (!afterAttack) {
                        colony.away().setWatcherForTests(watcher);
                    }
                    stage[0] = afterAttack ? 2 : 3;
                    stageAt[0] = now;
                }
                case 2 -> {
                    if (raids.away().hasAttacked()) {
                        // The raid rewrite, step 4: a raid is saved in any stage. Written down and read back here, in
                        // its attack as numbers, it is made again at the colony's next tick and goes on from there
                        // (shown, it stands regrouping with its catch, and it ends in done below).
                        caught[0] = raids.column().hiddenCatch();
                        raids.reloadForTests();
                        helper.assertTrue(raids.column() == null && raids.away().isOut(), "the raid read from the save does not wait to be made");
                        colony.away().setWatcherForTests(watcher);
                        stage[0] = 3;
                        stageAt[0] = now;
                    } else {
                        helper.assertTrue(raids.away().isOut(), "the raid out as numbers ended before its attack");
                    }
                }
                case 3 -> {
                    com.antcolonies.savanna.colony.Raid column = raids.column();
                    if (column == null || column.goesAsNumbers()) {
                        helper.assertTrue(raids.away().isOut(), "the raid out as numbers came home without being shown to the watcher by its trail");
                        return;
                    }
                    helper.assertFalse(raids.away().isOut(), "the raid is real ants and numbers at once");
                    helper.assertTrue(raids.away().raidsToday() == 1, "the shown raid was counted " + raids.away().raidsToday() + " times today");
                    helper.assertTrue(column.members().size() >= 10, "only " + column.members().size() + " raiders were shown");
                    shown[0] = column.members().size();
                    // (review R11-9, R11-7: the raid is as big as its real ants and its numbers, and the shown ants'
                    // places in a bunch are numbered from the middle, the leader there)
                    helper.assertTrue(column.size() == shown[0] + column.numbersAlong(), "the shown raid says it is " + column.size() + " strong, with "
                            + shown[0] + " real ant(s) and " + column.numbersAlong() + " as numbers");
                    helper.assertTrue(column.bunchNumberForTests(column.leader()) == 0, "the shown raid's leader has bunch place "
                            + column.bunchNumberForTests(column.leader()) + ", not the middle");
                    for (java.util.UUID id : column.members()) {
                        helper.assertTrue(column.bunchNumberForTests(id) >= 0 && column.bunchNumberForTests(id) < shown[0],
                                "a shown raider has bunch place " + column.bunchNumberForTests(id) + " of " + shown[0]);
                    }
                    int held = 0;
                    for (java.util.UUID id : column.members()) {
                        helper.assertTrue(level.getEntity(id) instanceof com.antcolonies.savanna.entity.MatabeleEntity, "a shown raider is not in the world");
                        com.antcolonies.savanna.entity.MatabeleEntity ant = (com.antcolonies.savanna.entity.MatabeleEntity) level.getEntity(id);
                        double toSpot = Math.sqrt(ant.blockPosition().distSqr(spot));
                        double toWatcher = Math.hypot(ant.getX() - watcher.getX(), ant.getZ() - watcher.getZ());
                        helper.assertTrue(toSpot <= far + 4 && toWatcher >= 50, "a shown raider stands " + Math.round(toSpot) + " blocks from the spot, "
                                + Math.round(toWatcher) + " from the watcher (it should be on the trail between nest and spot, out of the watcher's sight)");
                        held += com.antcolonies.savanna.entity.MatabeleLoads.termitesHeldBy(ant);
                    }
                    SavannaMod.LOGGER.info("[shown raid test] shown at {}: {} raiders, stage {}, {} termite(s) held, carried {}",
                            now, shown[0], column.stage(), held, column.carried());
                    if (!afterAttack) {
                        helper.assertTrue(column.stage() == com.antcolonies.savanna.colony.Raid.Stage.MARCH_OUT, "shown on its way out, the column is "
                                + column.stage() + ", not marching");
                        helper.assertTrue(held == 0, "raiders on their way out hold termites");
                        helper.succeed();
                        return;
                    }
                    helper.assertTrue(column.stage() == com.antcolonies.savanna.colony.Raid.Stage.REGROUP
                            || column.stage() == com.antcolonies.savanna.colony.Raid.Stage.MARCH_HOME, "shown after its attack, the column is " + column.stage());
                    helper.assertTrue(held > 0 && held == column.carried(), "the raiders shown after the attack hold " + held + " termite(s), the column counts "
                            + column.carried());
                    helper.assertTrue(held + column.hiddenCatch() >= caught[0], "the raid had caught " + caught[0] + " termite(s) when it was saved; read back and shown it has "
                            + (held + column.hiddenCatch()));
                    // the watcher leaves again: the same raid goes on as numbers from where it stands
                    colony.away().setWatcherForTests(nest.offset(0, 0, -600));
                    stage[0] = 4;
                    stageAt[0] = now;
                }
                case 4 -> {
                    // hidden again, the raiders are numbers once more, the same raid: it ends in done, everyone home, and
                    // what they held in their jaws comes home with the numbers
                    com.antcolonies.savanna.colony.Raid last = raids.lastRaid();
                    if (last == null) {
                        helper.assertTrue(now - stageAt[0] < 6000, "the raid shown and hidden again never came home; " + raids.describe(level));
                        return;
                    }
                    helper.assertTrue(last.stage() == com.antcolonies.savanna.colony.Raid.Stage.DONE && last.find().at().equals(spot) && last.turned() == null,
                            "the raid shown and hidden again did not end in done: " + last.endedWhy());
                    helper.assertTrue(last.wasOutOfSight(), "the shown raiders never went over to the numbers again: " + last.endedWhy());
                    helper.assertTrue(last.cameHome() >= shown[0], "of " + shown[0] + " raiders shown and hidden again only " + last.cameHome() + " came home: " + last.endedWhy());
                    helper.assertTrue(pile.broughtIn() >= caught[0] && caught[0] > 0, "the raid had caught " + caught[0] + " termite(s) when it was saved, but "
                            + pile.broughtIn() + " reached the pile" + pile.describe(level));
                    helper.succeed();
                }
                default -> {
                }
            }
        });
    }

    /**
     * Review R1-28: an insect folded into the numbers holding a species' own load (a stray, a far colony's sweep, one
     * frozen in unloaded land) lost it with its body: the framework knew only its own loads. Now the load's row says
     * what it becomes as numbers: a Matabele folded in with 3 stung termites has walked home with them, so the prey
     * pile counts 3 brought in.
     */
    @GameTest(template = "arena", timeoutTicks = 200, skyAccess = true)
    public static void aMatabeleFoldedIntoTheNumbersBringsItsStungTermitesHome(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TestScenes.deepGround(helper);
        TestClock.still(helper, 13.0); // (between the raid hours)
        MatabeleScenes.deadMound(helper, MIDDLE, MIDDLE);
        Colony colony = MatabeleScenes.colony(helper, MIDDLE + 9, MIDDLE, 30);
        PreyPile pile = colony.part(SavannaParts.PREY_PILE).orElseThrow();
        helper.runAfterDelay(10, () -> {
            var ant = com.antcolonies.gametest.TestIsolation.insectsOf(level, colony, com.antcolonies.savanna.entity.MatabeleEntity.class)
                    .stream().filter(mob -> mob.nestCaste() != null && mob.isAlive()).findFirst().orElse(null);
            helper.assertTrue(ant != null, "the colony has no real worker");
            int before = pile.broughtIn();
            int members = colony.getMemberCount();
            ant.setLoad(com.antcolonies.savanna.entity.MatabeleLoads.termites(3));
            helper.assertTrue(colony.away().foldInStray(level, ant), "the worker was not folded into the numbers");
            helper.assertTrue(ant.isRemoved() && colony.getMemberCount() == members, "folded in, it should be gone from the world and still counted");
            helper.assertTrue(pile.broughtIn() == before + 3, "the 3 stung termites it held are lost: " + (pile.broughtIn() - before)
                    + " counted onto the pile" + pile.describe(level));
            helper.succeed();
        });
    }

    /**
     * Review R6-21 (R3-36's Matabele side): a worker folded into the numbers in the 3 seconds it holds its meal, a
     * termite off the pile, folded as an ant carrying nurse food, and the pile counted a whole new termite in. Now the
     * meal counts as eaten: the pile has no more good termites after the fold than before it, and the worker is fed.
     */
    @GameTest(template = "arena", timeoutTicks = 1200, skyAccess = true)
    public static void aMatabeleFoldedIntoTheNumbersMidMealHasEatenItsTermite(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TestScenes.deepGround(helper);
        TestClock.still(helper, 13.0); // (between the raid hours)
        MatabeleScenes.deadMound(helper, MIDDLE, MIDDLE);
        Colony colony = MatabeleScenes.colony(helper, MIDDLE + 9, MIDDLE, 4);
        PreyPile pile = colony.part(SavannaParts.PREY_PILE).orElseThrow();
        long[] hungrySince = new long[1];
        com.antcolonies.savanna.entity.MatabeleEntity[] eater = new com.antcolonies.savanna.entity.MatabeleEntity[1];
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(colony.nest().getFinishedRoomCenter(level) != null, "the queen's room is not open yet"))
                .thenExecute(() -> {
                    pile.stock(level, 4);
                    hungrySince[0] = level.getGameTime() - 30000; // (a day and a quarter: hungry)
                    for (var ant : com.antcolonies.gametest.TestIsolation.insectsOf(level, colony, com.antcolonies.savanna.entity.MatabeleEntity.class)) {
                        ant.setLastMeal(hungrySince[0]);
                    }
                })
                .thenWaitUntil(() -> {
                    eater[0] = com.antcolonies.gametest.TestIsolation.insectsOf(level, colony, com.antcolonies.savanna.entity.MatabeleEntity.class)
                            .stream().filter(ant -> ant.isAlive() && ant.runsGoal(com.antcolonies.entity.goal.EatGoal.class)
                                    && !ant.getCarriedSeed().isEmpty()).findFirst().orElse(null);
                    helper.assertTrue(eater[0] != null, "no hungry worker is eating from the pile" + pile.describe(level));
                })
                .thenExecute(() -> {
                    int good = pile.edible();
                    helper.assertTrue(colony.away().foldInStray(level, eater[0]), "the eating worker was not folded into the numbers");
                    helper.assertTrue(pile.edible() == good, "the meal it was eating came back onto the pile: " + good + " good termites before the fold, "
                            + pile.edible() + " after" + pile.describe(level));
                })
                .thenSucceed();
    }

    /**
     * Review R3-38: a Matabele that lost legs came back whole once it went into the numbers (its legs lived only on the
     * body), so a crippled ant raided again after the player walked away. Now the numbers keep the legs: a worker with
     * three legs gone (crippled, its wound closed) folded in is one of those inside with legs gone; every member coming
     * out after, one by one, gives back exactly one with those three legs gone and its limp's clock; a raid shown from the
     * numbers never takes it (it never raids again), and with only it inside none comes out to fight.
     */
    @GameTest(template = "arena", timeoutTicks = 200, skyAccess = true)
    public static void aMatabeleThatLostLegsKeepsThemInTheNumbersAndNeverRaidsFromThem(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TestScenes.deepGround(helper);
        TestClock.still(helper, 13.0); // (between the raid hours)
        MatabeleScenes.deadMound(helper, MIDDLE, MIDDLE);
        Colony colony = MatabeleScenes.colony(helper, MIDDLE + 9, MIDDLE, 30);
        helper.runAfterDelay(10, () -> {
            var population = colony.population();
            var ant = com.antcolonies.gametest.TestIsolation.insectsOf(level, colony, com.antcolonies.savanna.entity.MatabeleEntity.class)
                    .stream().filter(mob -> mob.nestCaste() != null && mob.isAlive()).findFirst().orElse(null);
            helper.assertTrue(ant != null, "the colony has no real worker");
            String caste = ant.nestCaste();
            int threeLegs = 0b000111;
            ant.setLostLegsForTests(threeLegs, 3000);
            long lostAt = ant.lostLegAt();
            helper.assertTrue(ant.isCrippled() && !ant.wounds().isOpen() && !ant.staysABody(), "the test's ant is not crippled with its wound closed");
            helper.assertTrue(colony.away().foldInStray(level, ant), "the crippled worker was not folded into the numbers");
            helper.assertTrue(population.withLegsGoneInside(caste) == 1, "the numbers forgot the legs it lost: "
                    + population.withLegsGoneInside(caste) + " inside with legs gone");
            helper.assertTrue(population.fitInside(caste) == population.inside(caste) - 1, "the crippled one counts as fit to raid: "
                    + population.fitInside(caste) + " fit of " + population.inside(caste));
            java.util.List<BlockPos> cells = colony.nest().getAllRoomCells(level).stream()
                    .filter(cell -> com.antcolonies.savanna.colony.RaidGround.canStand(level, cell)).toList();
            helper.assertTrue(!cells.isEmpty(), "the nest has no room cell to come out in");
            int fighters = 0;
            while (population.fitInside(caste) > 0) {
                var out = population.comeOutAt(level, caste, cells.get(fighters % cells.size()), true);
                helper.assertTrue(out != null, "a fit one inside did not come out to fight");
                helper.assertTrue(out.lostLegs() == 0 || !out.isCrippled(), "a crippled one came out of the numbers to fight");
                fighters++;
            }
            helper.assertTrue(population.inside(caste) == 1 && population.comeOutAt(level, caste, cells.get(0), true) == null,
                    "with only the crippled one inside, one came out to fight (" + population.inside(caste) + " inside)");
            var last = population.comeOutAt(level, caste, cells.get(0));
            helper.assertTrue(last != null && last.lostLegs() == threeLegs && last.lostLegAt() == lostAt && last.isCrippled(),
                    "the crippled one came out of the numbers whole or changed: legs " + (last == null ? "none" : Integer.toBinaryString(last.lostLegs())));
            helper.assertTrue(population.withLegsGoneInside(caste) == 0, "its legs are still written down inside after it came out");
            helper.succeed();
        });
    }

    /** The termite colony lives as numbers too (nobody near it either), so the raid's judge takes its own word for who feeds at the spot. */
    private static void farToo(Colony termites) {
        termites.away().setOnForTests(true);
        termites.away().setFarForTests(true);
        termites.away().setNearForTests(false);
        termites.away().setGraceForTests(40L);
    }
}

package com.antcolonies.savanna.gametest;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.ColonyNews;
import com.antcolonies.colony.ColonyRole;
import com.antcolonies.savanna.block.FungusCombBlock;
import com.antcolonies.block.SeedPileBlock;
import com.antcolonies.gametest.TestClock;
import com.antcolonies.entity.goal.FeedQueenGoal;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.colony.Galleries;
import com.antcolonies.savanna.colony.FoodCycle;
import com.antcolonies.savanna.colony.Phase7Trial;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.entity.TermiteQueenEntity;
import com.antcolonies.savanna.entity.TermiteWorkerEntity;
import com.antcolonies.savanna.sandbox.TermiteGrowthScene;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public final class Phase6NestExcavationTests {
    private Phase6NestExcavationTests() {}

    /** Prepared native chambers and eligible builders, but unexcavated routes, no forced dig and no supplied soil. */
    @GameTest(template = "arena", timeoutTicks = 4000, skyAccess = true)
    public static void phase6NestRealExcavation(GameTestHelper h) {
        TestClock.still(h, 12);
        var level = h.getLevel();
        var origin = h.absolutePos(new BlockPos(32, 14, 32));
        var manager = ColonyManager.get(level);
        var id = TermiteGrowthScene.start(level, origin, UUID.randomUUID(), true, 42L);
        var colony = manager.getColony(id);
        var nest = colony.nest();
        colony.population().setOnForTests(false);
        Galleries.of(colony).setSwitchForTests(false);
        for (var garden : nest.getGardens(level).subList(1, 4)) {
            for (BlockPos pos : garden.cells()) {
                level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            }
        }
        for (var tunnel : nest.getForagingTunnels(level)) {
            for (BlockPos pos : tunnel.tunnel()) {
                level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            }
        }
        nest.waysChanged();
        var west = nest.phase6LinkCells(level, -1);
        var east = nest.phase6LinkCells(level, 1);
        h.assertTrue(west.size() == 6 && east.size() == 6 && colony.getCount(com.antcolonies.colony.Caste.WORKER) == 12,
                "Missing the prepared 12-worker trial");
        var first = west.getFirst();
        h.assertTrue(west.stream().allMatch(p -> level.getBlockState(p).is(Blocks.DIRT))
                && east.stream().allMatch(p -> level.getBlockState(p).is(Blocks.DIRT))
                && west.stream().noneMatch(nest.phase6ReachableFloor(level)::contains)
                && east.stream().noneMatch(nest.phase6ReachableFloor(level)::contains),
                "Planned join starts excavated or counted as reachable");
        var stands = nest.phase6LinkStandSpots(level, first);
        h.assertTrue(!stands.isEmpty(), "Missing starting face for a real dig");
        var face = stands.getFirst();
        level.setBlockAndUpdate(first.above(), Blocks.AIR.defaultBlockState());
        h.assertTrue(!nest.phase6CanBiteLink(level, first, face), "Bite allowed through missing roof");
        level.setBlockAndUpdate(first.above(), Blocks.WATER.defaultBlockState());
        h.assertTrue(!nest.phase6CanBiteLink(level, first, face), "Bite allowed under water");
        level.setBlockAndUpdate(first.above(), Blocks.DIRT.defaultBlockState());
        // Do not signal the edit first: the committed bite must recheck the cached route directly.
        level.setBlockAndUpdate(origin.below(), Blocks.STONE.defaultBlockState());
        h.assertTrue(!nest.phase6CanCommitLinkBite(level, first, face),
                "Definitive bite accepted a same-tick shaft closure through an old cached path");
        h.assertTrue(nest.phase6ReachableFloor(level).isEmpty()
                && !nest.phase6CanBiteLink(level, first, face), "Closed shaft left cached eligible bite");
        level.setBlockAndUpdate(origin.below(), Blocks.AIR.defaultBlockState());
        nest.waysChanged();
        h.assertTrue(nest.phase6CanBiteLink(level, first, face), "Restored shaft did not reopen the first bite");
        BlockPos floor = nest.getShaftBottom(level).below();
        var beforeQuarry = level.getBlockState(floor);
        level.setBlockAndUpdate(floor, Blocks.AIR.defaultBlockState());
        nest.waysChanged();
        h.assertTrue(nest.phase6ReachableFloor(level).contains(face) && nest.phase6CanCommitLinkBite(level, first, face),
                "Native shaft wall ceased to be climbable after digging for soil below");
        level.setBlockAndUpdate(floor, beforeQuarry);
        nest.waysChanged();

        Set<BlockPos> committed = new HashSet<>();
        colony.news().listen(ColonyNews.BLOCK_DUG, 900, "phase6-nest-test", (world, event) -> {
            BlockPos cell = event.where();
            if (west.contains(cell) || east.contains(cell)) {
                h.assertTrue(world.getBlockState(cell).isAir() && committed.add(cell),
                        "Excavation credit preceded real clearance or was repeated");
                var observed = world.getEntitiesOfClass(TermiteWorkerEntity.class, new AABB(cell).inflate(2.0),
                        worker -> id.equals(worker.getColonyId()) && worker.blockPosition().distManhattan(cell) == 1);
                h.assertTrue(!observed.isEmpty(), "No colony worker present at the committed bite");
                SavannaMod.LOGGER.info("[p6-link] seed=42 tick={} cell={} nearby={} distinctCommits={}", h.getTick(),
                        cell.subtract(origin), observed.stream().map(TermiteWorkerEntity::getUUID).toList(), committed.size());
            }
        });

        h.onEachTick(() -> {
            if (!committed.contains(first)) {
                return;
            }
            h.assertTrue(nest.phase6ReachableFloor(level).contains(first),
                    "Just-excavated cell did not appear in same-tick traversable snapshot");
            if (committed.size() < 2) {
                return;
            }
            h.assertTrue(committed.stream().allMatch(nest.phase6ReachableFloor(level)::contains),
                    "Connected link absent after actual excavation");
            h.assertTrue(!nest.phase6ReachableFloor(level).contains(east.getLast())
                    && level.getBlockState(east.getLast()).is(Blocks.DIRT),
                    "Workers below the 16 threshold excavated the second cross-door");
            manager.removeColony(id);
            h.succeed();
        });
    }
    @GameTest(template = "arena", timeoutTicks = 4400, skyAccess = true)
    public static void phase6NestWestClosureReturn(GameTestHelper h) {
        mirroredReturn(h, -1, true);
    }

    @GameTest(template = "arena", timeoutTicks = 3600, skyAccess = true)
    public static void phase6NestEastClosureReturn(GameTestHelper h) {
        mirroredReturn(h, 1, false);
    }

    /** Prepared late floor and loads. Returner AI chooses its real route; one guided real nurse goal isolates care. */
    private static void mirroredReturn(GameTestHelper h, int side, boolean reopenAndNurse) {
        mirroredReturn(h, side, reopenAndNurse, false);
    }

    /** The original real-route control on a separately Phase 7-marked Colony; no active raid is implied. */
    @GameTest(template = "arena", timeoutTicks = 4400, skyAccess = true)
    public static void phase7CathedralG6ClosureKeepsRealReturnAndCare(GameTestHelper h) {
        mirroredReturn(h, -1, true, true);
    }

    private static void mirroredReturn(GameTestHelper h, int side, boolean reopenAndNurse, boolean defenseTrial) {
        TestClock.still(h, 0); // dry midnight: leave the competing daytime entrance-plug job out of this staged care test
        var level = h.getLevel();
        var origin = h.absolutePos(new BlockPos(32, 14, 32));
        var manager = ColonyManager.get(level);
        var id = TermiteGrowthScene.start(level, origin, UUID.randomUUID(), true, 42L);
        var colony = manager.getColony(id);
        if (defenseTrial) Phase7Trial.enable(colony, Phase7Trial.Layout.TWO_ROUTE);
        var nest = colony.nest();
        colony.setRainForTests(false);
        colony.population().setOnForTests(false);
        colony.away().setOnForTests(false);
        colony.setHungerOn(true);
        Galleries.of(colony).setSwitchForTests(false);
        var gardens = nest.getGardens(level);
        for (var room : gardens.subList(1, 6)) {
            for (BlockPos pos : room.cells()) level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        }
        for (int leg : new int[] {-1, 1}) {
            for (BlockPos pos : nest.phase6LinkCells(level, leg)) level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        }
        // The royal pair remains present; prevent unrelated births or moving destinations in the late-floor test.
        var queen = (TermiteQueenEntity) colony.getQueen(level);
        queen.setSize(1.0F);
        queen.setNoAi(true);
        colony.getKing(level).setNoAi(true);
        var agents = level.getEntitiesOfClass(TermiteWorkerEntity.class, new AABB(origin).inflate(16),
                worker -> id.equals(worker.getColonyId()));
        // Keep all real age assignments registered even while unrelated bodies are held still.
        agents.forEach(worker -> {
            colony.roleOf(level, worker);
            worker.setNoAi(true);
        });
        var carrier = agents.stream().filter(TermiteWorkerEntity::secondWorkerForm).findFirst()
                .orElseThrow(() -> new IllegalStateException("No physical major in prepared floor"));
        var nurse = agents.stream().filter(worker -> !worker.secondWorkerForm()
                        && worker.getAgeTicks() < colony.profile().worker().nurseUntilTicks())
                .min(java.util.Comparator.comparingLong(TermiteWorkerEntity::getAgeTicks)).orElseThrow(() -> new IllegalStateException("No young physical worker in prepared floor"));
        for (var bed : colony.part(SavannaParts.FUNGUS_GARDEN).orElseThrow().getCombs(level)) {
            level.setBlockAndUpdate(bed, level.getBlockState(bed).setValue(FungusCombBlock.NODULES, 0));
        }
        nest.waysChanged();
        BlockPos target = gardens.get(side < 0 ? 3 : 4).room().stream()
                .filter(nest.phase6PreferredBeds(level)::contains).findFirst().orElseThrow(() ->
                        new IllegalStateException("No preferred far corner: bypass=" + nest.phase6ReturnBypass(level).size()
                                + " open=" + nest.phase6ReachableFloor(level).size() + " beds=" + nest.phase6PreferredBeds(level).size()));
        BlockPos g6 = gardens.get(5).center();
        BlockPos g6Door = gardens.get(5).cells().getFirst();
        h.assertTrue(colony.food().depositSeed(level, g6), "Could not prepare G6 stock");
        var stranded = level.getBlockState(g6).setValue(FungusCombBlock.NODULES, 1);
        level.setBlockAndUpdate(g6, stranded);
        Set<BlockPos> full = new HashSet<>(nest.phase6PreferredBeds(level));
        full.remove(target);
        for (BlockPos bed : full) {
            if (level.getBlockState(bed).isAir()) h.assertTrue(colony.food().depositSeed(level, bed), "Could not prepare full comparison corner");
            // All four layers start fresh, so this vacancy control cannot manufacture ripe tips.
            level.setBlockAndUpdate(bed, level.getBlockState(bed).setValue(SeedPileBlock.LAYERS, FungusCombBlock.MAX_COMB_LAYERS)
                    .setValue(FungusCombBlock.OLD, 0).setValue(FungusCombBlock.FRESH, FungusCombBlock.MAX_COMB_LAYERS)
                    .setValue(FungusCombBlock.NODULES, 0));
        }
        BlockPos closed = nest.phase6LinkCells(level, side).get(4);
        BlockPos opposite = nest.phase6LinkCells(level, -side).get(4);
        BlockPos transferDoor = nest.phase6LinkCells(level, side).getLast();
        level.setBlockAndUpdate(closed, Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(g6Door, Blocks.STONE.defaultBlockState());
        nest.waysChanged();
        var garden = colony.part(SavannaParts.FUNGUS_GARDEN).orElseThrow();
        garden.setAgeingSpeedForTests(0.0F); // single starting tip; no spontaneous new tips before the challenge ends
        var royal = nest.getPlannedChambers(level).getFirst().room();
        h.assertTrue(!nest.phase6ReturnBypass(level).contains(g6) && garden.getCombs(level).contains(g6)
                && garden.findFood(level, colony.random()) == null && garden.available(level) == 1
                && nest.phase6HasStrandedComb(level)
                && nest.phase6ReturnBypass(level).contains(target) && nest.phase6ReturnBypass(level).contains(transferDoor),
                "Before the trip the isolation or cross-door topology does not match the fixture");
        BlockPos nearBed = garden.getCombs(level).stream()
                .filter(nest.phase6ReachableFloor(level)::contains).findFirst().orElseThrow();
        var dryBed = level.getBlockState(nearBed);
        var withTip = dryBed.setValue(FungusCombBlock.NODULES, 1);
        level.setBlockAndUpdate(nearBed, withTip);
        colony.ledger().addNurseFood(-1);
        h.assertTrue(garden.takeFoodAt(level, nearBed, true).isEmpty() && level.getBlockState(nearBed).equals(withTip)
                && colony.ledger().nurseFood() == -1 && !garden.putBack(level, g6, false)
                && level.getBlockState(g6).equals(stranded), "An addressless debt or crop crossed the sealed door");
        colony.ledger().addNurseFood(1);
        level.setBlockAndUpdate(nearBed, dryBed); // restore the single-tip transport comparison
        var spawn = nurse.position();
        nurse.moveTo(g6.getX() + 0.5, g6.getY() + 0.2, g6.getZ() + 0.5, 0.0F, 0.0F);
        nurse.swallowToPassOn(garden.piece());
        h.assertTrue(garden.putDownWhereItStands(level, nurse)
                && level.getBlockState(g6).getValue(FungusCombBlock.NODULES) == 2,
                "Trapped nurse could not save the crop at its actual occupied bed");
        nurse.setCarriedSeed(net.minecraft.world.item.ItemStack.EMPTY); // existing goal does this after a successful restore
        nurse.moveTo(spawn.x, spawn.y, spawn.z, 0.0F, 0.0F);
        level.setBlockAndUpdate(g6, stranded); // remove only the fixture-supplied additional tip
        var start = nest.getShaftBottom(level);
        carrier.moveTo(start.getX() + 0.5, start.getY() + 0.05, start.getZ() + 0.5, 0.0F, 0.0F);
        carrier.setGrownUpAt(level.getGameTime() - 220_000);
        carrier.setCarriedSeed(colony.food().harvestedPiece());
        carrier.setNoAi(false);
        var counters = colony.food().sampleForTests();
        int initialDeposits = counters.deposits;
        int initialQueenMeals = FoodCycle.nutrition(colony).queenMeals();
        int initialBread = colony.queenCare().getQueenBread();
        h.assertTrue(queen.getSize() == 1.0F && carrier.isCarryingSeed()
                && colony.food().phase6FoodTargets(level, true, carrier).equals(java.util.List.of(target)),
                "Must start with an actual loaded major, full-size queen and one viable preferred bed");

        h.onEachTick(new Runnable() {
            boolean usedOpposite, crossed, delivered, sawCrop;
            BlockPos last;
            long nurseStarted;
            FeedQueenGoal care;
            boolean careRunning;

            public void run() {
                if (!delivered) {
                    var at = carrier.blockPosition();
                    if (carrier.isCarryingSeed()) {
                        h.assertTrue(!royal.contains(at) && !closed.equals(at), "Loaded carrier used the queen's room or closed cell");
                        usedOpposite |= opposite.equals(at);
                        crossed |= transferDoor.equals(at);
                    }
                    if (counters.deposits == initialDeposits) {
                        h.assertTrue(carrier.isCarryingSeed(), "Carrier lost cargo before a receipt");
                        return;
                    }
                    delivered = true;
                    h.assertTrue(usedOpposite && crossed && !carrier.isCarryingSeed()
                            && counters.deposits == initialDeposits + 1 && level.getBlockState(target).getBlock() instanceof FungusCombBlock,
                            "No physical return through opposite side and G1, or wrong receipt: opposite=" + usedOpposite + " crossed=" + crossed);
                    SavannaMod.LOGGER.info("[p6-return] seed=42 tick={} side={} carrier={} opposite={} cross={} bed={} receipts={} isolatedTips=1",
                            h.getTick(), side, carrier.getUUID(), opposite.subtract(origin), transferDoor.subtract(origin),
                            target.subtract(origin), counters.deposits - initialDeposits);
                    BlockPos otherSource = garden.findFood(level, colony.random());
                    h.assertTrue(level.getBlockState(g6).equals(stranded) && otherSource == null,
                            "G6 mismatch after physical return: expected=" + stranded + " actual=" + level.getBlockState(g6)
                                    + " otherAvailable=" + otherSource);
                    if (!reopenAndNurse) {
                        manager.removeColony(id);
                        h.succeed();
                        return;
                    }
                    carrier.setNoAi(true);
                    level.setBlockAndUpdate(closed, Blocks.AIR.defaultBlockState());
                    level.setBlockAndUpdate(g6Door, Blocks.AIR.defaultBlockState());
                    nest.waysChanged();
                    h.assertTrue(!nest.phase6HasStrandedComb(level) && nest.phase6ReturnBypass(level).contains(g6)
                            && g6.equals(garden.findFood(level, colony.random())),
                            "Reopened door did not restore the exact waiting nodule");
                    colony.queenCare().setQueenLastFed(level.getGameTime() - 500);
                    h.assertTrue(colony.queenCare().needsFeeding(level) && nurse.hasRole(ColonyRole.NURSE),
                            "Full-size queen must actually accept care and youngest worker must be a real nurse");
                    // Stage an existing young nurse inside G6 at its reopened doorway. Neither the tip nor the
                    // crop is supplied to the nurse; the return to the actual queen must be genuine.
                    BlockPos station = gardens.get(5).room().stream().filter(p -> p.distManhattan(g6Door) == 1)
                            .findFirst().orElseThrow();
                    nurse.moveTo(station.getX() + 0.5, station.getY() + 0.02, station.getZ() + 0.5, 0.0F, 0.0F);
                    nurseStarted = h.getTick();
                    // Select the real care goal without daytime plug/build competition. Its normal guard, actual
                    // navigation, acquisition, and delivery still run; there is no fixture debit or payout.
                    nurse.forgetGoalsForFilm();
                    nurse.setNoAi(false);
                    care = new FeedQueenGoal(nurse);
                }
                if (careRunning && !care.canContinueToUse()) {
                    care.stop();
                    careRunning = false;
                }
                if (!careRunning && care.canUse()) {
                    care.start();
                    careRunning = true;
                }
                if (careRunning) care.tick();
                sawCrop |= nurse.isFoodInCrop();
                last = nurse.blockPosition();
                if ((h.getTick() - nurseStarted) % 200 == 0) {
                    SavannaMod.LOGGER.info("[p6-return-care] tick={} nurse={} pos={} careRunning={} crop={} g6Tips={} queenHome={} bread={}",
                            h.getTick(), nurse.getUUID(), last.subtract(origin), careRunning, nurse.isFoodInCrop(),
                            level.getBlockState(g6).getValue(FungusCombBlock.NODULES),
                            colony.queenCare().isQueenHome(level), colony.queenCare().getQueenBread());
                }
                if (FoodCycle.nutrition(colony).queenMeals() != initialQueenMeals) {
                    h.assertTrue(sawCrop && FoodCycle.nutrition(colony).queenMeals() == initialQueenMeals + 1
                            && colony.queenCare().getQueenBread() == initialBread + 1
                            && level.getBlockState(g6).getValue(FungusCombBlock.NODULES) == 0,
                            "Missing real nurse/queen transfer or more than the one reopened tip spent");
                    SavannaMod.LOGGER.info("[p6-return] seed=42 tick={} nurse={} last={} reopened={} queen={} queenMeals=1",
                            h.getTick(), nurse.getUUID(), last.subtract(origin), g6Door.subtract(origin), queen.getUUID());
                    manager.removeColony(id);
                    h.succeed();
                }
            }
        });
    }

}

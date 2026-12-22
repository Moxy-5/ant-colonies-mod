package com.antcolonies.savanna.sandbox;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.ColonyRole;
import com.antcolonies.colony.ForagingHoles;
import com.antcolonies.entity.AbstractAntEntity;
import com.antcolonies.entity.AntLarvaEntity;
import com.antcolonies.gametest.TestClock;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.FungusCombBlock;
import com.antcolonies.savanna.colony.FeedingSpots;
import com.antcolonies.savanna.colony.FoodCycle;
import com.antcolonies.savanna.colony.Raid;
import com.antcolonies.savanna.colony.Phase7Trial;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.entity.MatabeleEntity;
import com.antcolonies.savanna.entity.TermiteSoldierEntity;
import com.antcolonies.savanna.entity.TermiteWorkerEntity;
import com.antcolonies.savanna.registry.SavannaBlocks;
import com.antcolonies.savanna.sandbox.TermiteSandboxSession.Kind;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Prepared scene and ownership only: not evidence of a live raid or food transfer. */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public final class Phase7DefenseSceneTests {
    @GameTest(template = "arena", batch = "p7_bank_ownership", timeoutTicks = 200, skyAccess = true)
    public static void phase7SandboxDefenseScenesAreMatchedAndOwned(GameTestHelper h) {
        var level = h.getLevel();
        var session = TermiteSandboxSession.get(level);
        var manager = ColonyManager.get(level);
        var origin = h.absolutePos(new BlockPos(32, 14, 18));
        var outside = origin.east(TermiteDefenseScene.EDGE + 1).above();
        var antHome = TermiteDefenseScene.home(origin);
        var notOwned = antHome.above();
        level.setBlock(outside, Blocks.EMERALD_BLOCK.defaultBlockState(), 3);
        try {
            // Verify a failed expansion leaves the existing scene and its old ownership record unchanged.
            var fork = session.build(level, origin, Kind.FORK);
            level.setBlock(notOwned, Blocks.DIAMOND_BLOCK.defaultBlockState(), 3);
            boolean refused = false;
            try {
                session.validateReplacement(level, fork, Kind.DEFENSE, null);
            } catch (IllegalStateException expected) {
                refused = true;
            }
            h.assertTrue(refused && session.scene().equals(fork) && session.colony(level) != null
                    && level.getBlockState(notOwned).is(Blocks.DIAMOND_BLOCK), "defense claimed unowned ground during a switch");
            level.setBlock(notOwned, Blocks.AIR.defaultBlockState(), 3);
            session.clearForReset(level);
            for (Kind kind : new Kind[]{Kind.DEFENSE, Kind.DEFENSE_SINGLE, Kind.DEFENSE_EMPTY}) {
                var scene = session.build(level, origin, kind);
                var termites = session.colony(level);
                var ants = session.matabele(level);
                h.assertTrue(termites != null && ants != null && termites.getQueen(level) != null && ants.getQueen(level) != null
                        && !termites.isFounding() && !ants.isFounding(), "the matched prepared pair did not register");
                h.assertTrue(Phase7Trial.layout(termites) == kind.defenseLayout && !Phase7Trial.active(ants),
                        "defense marker activated the wrong colony");
                h.assertTrue(termites.getCount(TermiteWorkerEntity.CASTE) == TermiteDefenseScene.INITIAL_WORKERS
                        && termites.getCount(TermiteSoldierEntity.Rank.MINOR.caste()) == TermiteDefenseScene.INITIAL_MINORS
                        && termites.getCount(TermiteSoldierEntity.Rank.MAJOR.caste()) == TermiteDefenseScene.INITIAL_MAJORS
                        && ants.getCount(MatabeleEntity.CASTE) == TermiteDefenseScene.INITIAL_ANTS,
                        "prepared demographic counts are not matched");
                var garden = termites.part(SavannaParts.FUNGUS_GARDEN).orElseThrow();
                h.assertTrue(garden.countCombLayers(level) == 2 && garden.available(level) == 6
                        && FoodCycle.acceptedHarvestBroodMeals(termites) == 0, "starting comb must not count as a real transfer");
                for (boolean east : new boolean[]{true, false}) for (int z = 0; z < 3; z++)
                    h.assertTrue(level.getBlockState(TermiteDefenseScene.patch(origin, east, z)).is(Blocks.HAY_BLOCK),
                            "matched food bank was altered");
                boolean eastOpen = kind != Kind.DEFENSE_EMPTY, westOpen = kind == Kind.DEFENSE;
                h.assertTrue(ForagingHoles.isOpen(level, TermiteDefenseScene.hole(origin, true)) == eastOpen
                        && ForagingHoles.isOpen(level, TermiteDefenseScene.hole(origin, false)) == westOpen
                        && termites.nest().foodWays().getRunways().size() == (eastOpen ? 1 : 0) + (westOpen ? 1 : 0),
                        "wrong physical access for the comparison");
                var places = FeedingSpots.byDayPlaces(level, termites);
                var waysIn = places.stream().map(place -> place.cells().stream()
                        .map(cell -> MatabeleEntity.wayIntoKind(level, cell)).toList()).toList();
                h.assertTrue(places.size() == (eastOpen ? 1 : 0) + (westOpen ? 1 : 0)
                        && waysIn.stream().allMatch(ways -> ways.stream().noneMatch(w -> w == MatabeleEntity.WayIn.WALK_IN)
                                && ways.stream().anyMatch(MatabeleEntity.WayIn::wayIn)),
                        "ordinary by-day feeding/raider reach doesn't match the physical arms: " + places + " ways=" + waysIn);
                var raids = ants.part(SavannaParts.RAIDS).orElseThrow();
                var map = new com.antcolonies.nav.LevelCellMap(level, ants.getQueen(level));
                int edge = TermiteDefenseScene.EDGE;
                for (int x = -edge; x <= edge; x++) {
                    for (int z = TermiteDefenseScene.NORTH; z <= TermiteDefenseScene.SOUTH; z++) {
                        var at = origin.offset(x, 0, z);
                        if (Math.abs(x) != edge && z != TermiteDefenseScene.NORTH && z != TermiteDefenseScene.SOUTH) continue;
                        h.assertTrue(!level.isEmptyBlock(at.below()), "Unsupported edge " + at);
                        for (int y = 0; y < TermiteDefenseScene.WALL_HEIGHT; y++) {
                            var cell = at.above(y);
                            h.assertTrue(!map.isOpen(cell), "Gap in perimeter " + cell);
                            for (var face : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                                h.assertTrue(!map.isSolidFace(cell, face), "Climbable perimeter " + cell);
                            }
                        }
                    }
                }
                h.assertTrue(map.isOpen(origin.offset(-17, 0, 24)) && !map.isOpen(origin.offset(-17, -1, 24)),
                        "No footing over the original west escape");
                var scentAt = TermiteDefenseScene.patch(origin, true, 1);
                var counted = Raid.termitesThere(level, ants, scentAt);
                h.assertTrue(counted.any() == eastOpen && (!eastOpen || counted.underCover()),
                        "ordinary raid admission scored wrong coverage: " + counted);
                if (!eastOpen) {
                    // Model a prior scout's now-stale report, then use the unchanged real admission path.
                    long old = level.getGameTime() - 3000;
                    raids.rememberForTests(scentAt, 20, old);
                    h.assertTrue(raids.raidByCommandForTests(level, raids.finds().getFirst()) == null
                            && raids.column() == null && raids.whyNoRaid().contains("no termite there now")
                            && raids.finds().isEmpty(), "stale evidence called or recruited a column");
                }
                SavannaMod.LOGGER.info("[p7-bank] kind={} seed={} tick={} byDayPlaces={} judge={} why={}",
                        kind, level.getSeed(), level.getGameTime(), places.size(), counted, raids.whyNoRaid());
                if (eastOpen) {
                    var breakAt = TermiteDefenseScene.cover(origin, true);
                    h.assertTrue(level.getBlockState(breakAt).is(SavannaBlocks.MUD_CRUST.get())
                            && level.isEmptyBlock(breakAt.above()), "the trial's reachable native cover is obstructed");
                }
                var tag = session.save(new CompoundTag(), level.registryAccess());
                h.assertTrue(TermiteDefenseScene.observe(level, scene, termites, ants, "raid").contains("no active column")
                        && TermiteDefenseScene.observe(level, scene, termites, ants, "carriers").endsWith("none")
                        && TermiteDefenseScene.observe(level, scene, termites, ants, "defense").contains("committed seals []")
                        && tag.equals(session.save(new CompoundTag(), level.registryAccess())),
                        "an initial read granted activity or a transfer");
                var restored = TermiteSandboxSession.load(tag, level.registryAccess());
                h.assertTrue(tag.getInt("format") == 5 && scene.equals(restored.scene()) && restored.colony(level) == termites
                        && restored.matabele(level) == ants && !restored.isRetired(termites.getId()) && !restored.isRetired(ants.getId()),
                        "round-trip did not resolve both exact live members");
                var legacy = tag.copy();
                legacy.putInt("format", 4);
                legacy.putLong("min", origin.offset(-12, -12, -12).asLong());
                legacy.putLong("max", origin.offset(12, 5, 34).asLong());
                var old = TermiteSandboxSession.load(legacy, level.registryAccess());
                h.assertTrue(old.scene() != null && !old.scene().bounds().contains(origin.east(13).getCenter())
                        && legacy.equals(old.save(new CompoundTag(), level.registryAccess())), "Old defense ownership expanded");
                var edited = tag.copy();
                edited.putUUID("matabele", UUID.randomUUID());
                var unread = TermiteSandboxSession.load(edited, level.registryAccess());
                h.assertTrue(unread.scene() == null && edited.equals(unread.save(new CompoundTag(), level.registryAccess())),
                        "untrusted pair data authorized new ownership");
                session.clearForReset(level);
                h.assertTrue(manager.getColony(termites.getId()) == null && manager.getColony(ants.getId()) == null
                        && session.isRetired(termites.getId()) && session.isRetired(ants.getId())
                        && level.getBlockState(outside).is(Blocks.EMERALD_BLOCK),
                        "reset did not retire the exact pair or touched unrelated world");
            }
        } finally {
            level.setBlock(notOwned, Blocks.AIR.defaultBlockState(), 3);
            if (session.scene() != null) session.clearForReset(level);
            level.setBlock(outside, Blocks.AIR.defaultBlockState(), 3);
        }
        h.succeed();
    }

    @GameTest(template = "arena", batch = "p7_guided_day", timeoutTicks = 4000, skyAccess = true)
    public static void phase7DefenseGuidedDayCarrierAndNursery(GameTestHelper h) {
        var level = h.getLevel();
        var origin = h.absolutePos(new BlockPos(32, 14, 18));
        var termiteId = UUID.randomUUID();
        var antId = UUID.randomUUID();
        TermiteDefenseScene.start(level, origin, termiteId, antId, Phase7Trial.Layout.TWO_ROUTE);
        var manager = ColonyManager.get(level);
        var colony = manager.getColony(termiteId);
        var ants = manager.getColony(antId);
        h.assertTrue(colony != null && ants != null, "prepared defense colonies missing");
        TestClock.still(h, 7.0);
        colony.setRainForTests(false);
        ants.setRainForTests(false);
        // Guided knowledge only. A live worker must still select the route, approach and cut the real plant.
        for (boolean east : new boolean[]{true, false}) for (int z = 0; z < 3; z++)
            colony.foodMap().knowForTests(TermiteDefenseScene.patch(origin, east, z));
        var antBodies = level.getEntitiesOfClass(MatabeleEntity.class, new AABB(ants.getCenter()).inflate(12),
                a -> a.isAlive() && antId.equals(a.getColonyId()));
        antBodies.sort(Comparator.comparing(AbstractAntEntity::getUUID));
        var majors = antBodies.stream().filter(MatabeleEntity::hasMajorBody).limit(2).toList();
        h.assertTrue(majors.size() == 2, "not enough prepared majors for the controlled openings");
        // These two directed openings are not a scout, a column, a capture or a free-play run.
        antBodies.forEach(a -> a.setNoAi(true));
        var sample = colony.food().sampleForTests();
        var stagedNurse = workers(level, colony).stream().filter(w -> colony.roleOf(level, w) == ColonyRole.NURSE)
                .findFirst().orElse(null);
        h.assertTrue(stagedNurse != null && !stagedNurse.hasFullMandibles() && !stagedNurse.isFoodInCrop(),
                "the initial separated nurse was not empty");
        stagedNurse.setNoAi(true);

        h.onEachTick(new Runnable() {
            TermiteWorkerEntity carrier;
            List<TermiteWorkerEntity> opposed;
            AntLarvaEntity larva;
            TermiteWorkerEntity careNurse;
            List<TermiteWorkerEntity> heldNurses = List.of();
            long start = -1, carrierStart, seenNurseFedAt;
            UUID observedNurse;
            boolean releasedCarrier;
            final long[] breakAt = {-1, -1};

            @Override public void run() {
                var healthyWorkers = workers(level, colony);
                if (carrier == null) {
                    if (h.getTick() % 400 == 0) SavannaMod.LOGGER.info("[p7-guided] needle t={}, selections={}, failed={}, cuts={}, deposits={}",
                            h.getTick(), sample.selections, sample.failures, sample.cuts, sample.deposits);
                    if (sample.cuts == 0) return;
                    carrier = healthyWorkers.stream().filter(w -> !w.isFoodInCrop() && w.isCarryingSeed()
                            && ItemStack.isSameItemSameComponents(w.getCarriedSeed(), colony.food().harvestedPiece())).findFirst().orElse(null);
                    if (carrier == null) return;
                    h.assertTrue(!colony.isForagingTime(level) && !carrier.isFoodInCrop(), "not a real covered daytime jaw load");
                    carrierStart = h.getTick();
                    // Hold only this specimen's movement to keep the real plant cargo through two repeatable openings.
                    carrier.setNoAi(true);
                    carrier.getNavigator().stop();
                    opposed = healthyWorkers.stream().filter(w -> w != carrier
                            && colony.assignedRole(w.getUUID()).orElse(null) != ColonyRole.NURSE)
                            .limit(2).toList();
                    h.assertTrue(opposed.size() == 2, "not enough separate real workers for the controlled openings");
                    SavannaMod.LOGGER.info("[p7-guided] seed={} carrier={} firstCut={} cell={} cargo={} cutCount={}",
                            level.getSeed(), carrier.getUUID(), carrierStart, carrier.blockPosition().subtract(origin),
                            carrier.getCarriedSeed().getCount(), sample.cuts);
                    for (int i = 0; i < 2; i++) {
                        var termite = opposed.get(i);
                        termite.setNoAi(true);
                        termite.getNavigator().stop();
                        place(termite, TermiteDefenseScene.runwayCell(origin, i == 0, 0));
                        place(majors.get(i), origin.offset(i == 0 ? 6 : -6, 0, 0));
                    }
                    start = h.getTick();
                }
                if (h.getTick() - start > 2400) {
                    h.fail("guided openings/care stalled: " + breakAt[0] + "/" + breakAt[1]
                            + "; larva fed=" + (larva == null ? 0 : larva.getFed()) + "; active " + colony.part(SavannaParts.RAID_DEFENCE).orElseThrow().describe(level));
                    return;
                }
                for (int i = 0; i < 2; i++) {
                    var cover = TermiteDefenseScene.cover(origin, i == 0);
                    if (breakAt[i] >= 0) continue;
                    if (!level.getBlockState(cover).is(SavannaBlocks.MUD_CRUST.get())) {
                        breakAt[i] = level.getGameTime();
                        opposed.get(i).setNoAi(false);
                        SavannaMod.LOGGER.info("[p7-guided] open t={} side={} ant={} bait={} at={}", breakAt[i],
                                i == 0 ? "east" : "west", majors.get(i).getUUID(), opposed.get(i).getUUID(), cover.subtract(origin));
                    } else {
                        var ant = majors.get(i);
                        if (h.getTick() == start + 20 || (h.getTick() - start) % 400 == 200)
                            SavannaMod.LOGGER.info("[p7-guided-debug] tick={} side={} ant={} grounded={} fight={} poses={} inside={} "
                                            + "biteReach={} bait={} hoe={} larva={} available={} nurses={}",
                                    h.getTick(), i, ant.blockPosition().subtract(origin), ant.onGround(), ant.standsToFight(),
                                    ant.runningGoals(), MatabeleEntity.wayIntoKind(level, opposed.get(i).blockPosition()),
                                    ant.inBiteReach(cover), opposed.get(i).blockPosition().subtract(origin), level.getBlockState(cover),
                                    larva == null ? 0 : larva.getFed(), colony.nurseFood().available(level),
                                    healthyWorkers.stream().filter(w -> colony.assignedRole(w.getUUID()).orElse(null) == ColonyRole.NURSE)
                                            .map(w -> w.blockPosition().subtract(origin) + ":" + w.runningGoals()).toList());
                        // No-AI does not run the normal on-ground update. The fixture's floor is real and held fixed.
                        var floor = ant.blockPosition().below();
                        h.assertTrue(level.getBlockState(floor).isCollisionShapeFullBlock(level, floor),
                                "guided biter left its physical stand");
                        ant.setOnGround(true);
                        ant.openWayTo(level, opposed.get(i));
                    }
                }
                if (breakAt[0] >= 0 && breakAt[1] >= 0 && !releasedCarrier) {
                    h.assertTrue(carrier.isCarryingSeed(), "the observed cut did not hold through the two real openings");
                    var incidents = colony.part(SavannaParts.RAID_DEFENCE).orElseThrow().incidents();
                    h.assertTrue(incidents.size() == 2 && incidents.stream().map(i -> i.incident()).distinct().count() == 2
                            && incidents.stream().anyMatch(i -> i.breach().equals(TermiteDefenseScene.cover(origin, true)))
                            && incidents.stream().anyMatch(i -> i.breach().equals(TermiteDefenseScene.cover(origin, false))),
                            "the controlled live side bites did not create two separate route incidents: " + incidents);
                    SavannaMod.LOGGER.info("[p7-guided] separate incident keys and target stands {}",
                            incidents.stream().map(i -> i.incident().subtract(origin)
                                    + " -> " + i.stand().subtract(origin) + ", due " + i.due()).toList());
                    carrier.setNoAi(false);
                    releasedCarrier = true;
                    // Controlled fed nursery: use real comb stock, not a credited meal or a loaded nurse.
                    // Keep one observed nurse separate from other nurse bodies, the carrier and both contact workers.
                    var garden = colony.nest().getGardens(level).getFirst();
                    var cells = garden.room().stream().filter(cell -> level.isEmptyBlock(cell)
                            && level.getBlockState(cell.below()).isCollisionShapeFullBlock(level, cell.below())
                            && AbstractAntEntity.shelteredAt(level, colony, cell)).toList();
                    h.assertTrue(cells.size() >= 5, "no protected, dry stands in the prepared nurse chamber");
                    for (var bed : cells.subList(0, 3)) {
                        h.assertTrue(colony.food().depositSeed(level, bed), "could not prepare physical reserve");
                        var state = level.getBlockState(bed);
                        level.setBlockAndUpdate(bed, state.setValue(FungusCombBlock.NODULES, 3));
                    }
                    var cell = cells.get(3);
                    larva = colony.brood().spawnLarva(level, cell.getX() + 0.5, cell.getY(), cell.getZ() + 0.5);
                    larva.setLastFed(level.getGameTime());
                    careNurse = stagedNurse;
                    h.assertTrue(careNurse.isAlive() && !careNurse.hasFullMandibles() && !careNurse.isFoodInCrop()
                            && larva.getFed() == 0, "no empty live nurse or new hungry dependent");
                    heldNurses = healthyWorkers.stream().filter(w -> w != careNurse && !w.isNoAi()
                            && colony.assignedRole(w.getUUID()).orElse(null) == ColonyRole.NURSE).toList();
                    heldNurses.forEach(w -> {
                        w.getNavigator().stop();
                        w.setNoAi(true);
                    });
                    careNurse.getNavigator().stop();
                    place(careNurse, cells.get(4));
                    careNurse.setNoAi(false);
                    SavannaMod.LOGGER.info("[p7-guided] fed-room fixture t={} beds={} nurse={} start={} dependent={} cell={} available={}",
                            level.getGameTime(), cells.subList(0, 3).stream().map(p -> p.subtract(origin)).toList(),
                            careNurse.getUUID(), careNurse.blockPosition().subtract(origin), larva.getUUID(),
                            cell.subtract(origin), colony.nurseFood().available(level));
                }
                if (larva == null) return;
                for (var nurse : healthyWorkers) {
                    if (nurse != careNurse || !nurse.isFoodInCrop() || !nurse.isCarryingBread() || nurse.distanceToSqr(larva) > 4
                            || !nurse.runningGoals().contains("FeedLarva")) continue;
                    observedNurse = nurse.getUUID();
                    seenNurseFedAt = h.getTick();
                }
                if (breakAt[0] >= 0 && breakAt[1] >= 0 && observedNurse != null && larva.getFed() > 0
                        && larva.getLastFed() >= Math.max(breakAt[0], breakAt[1])) {
                    h.assertTrue(AbstractAntEntity.shelteredAt(level, colony, larva.blockPosition()),
                            "the protected nursery stopped being sheltered");
                    SavannaMod.LOGGER.info("[p7-guided] seed={} breachTicks={}/{} carrier={} living={} jawNow={} "
                                    + "nurse={} nearAt={} larva={} fed={} mealTick={} sample={}/{}",
                            level.getSeed(), breakAt[0], breakAt[1], carrier.getUUID(), carrier.isAlive(),
                            carrier.getCarriedSeed().getCount(), observedNurse, seenNurseFedAt, larva.getUUID(),
                            larva.getFed(), larva.getLastFed(), sample.cuts, sample.deposits);
                    heldNurses.forEach(w -> w.setNoAi(false));
                    h.succeed();
                }
            }
        });
    }

    private static List<TermiteWorkerEntity> workers(ServerLevel level, Colony colony) {
        var found = level.getEntitiesOfClass(TermiteWorkerEntity.class, new AABB(colony.getCenter()).inflate(18),
                w -> w.isAlive() && colony.getId().equals(w.getColonyId()));
        found.sort(Comparator.comparing(AbstractAntEntity::getUUID));
        return found;
    }

    private static void place(AbstractAntEntity insect, BlockPos cell) {
        insect.moveTo(cell.getX() + 0.5, cell.getY(), cell.getZ() + 0.5, 0, 0);
    }

}

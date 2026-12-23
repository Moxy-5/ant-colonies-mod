package com.antcolonies.savanna.gametest;

import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.antcolonies.colony.AwayLife;
import com.antcolonies.colony.Brood;
import com.antcolonies.colony.Brood.WorkerPath;
import com.antcolonies.colony.Caste;
import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.ColonyRole;
import com.antcolonies.colony.NurseFood;
import com.antcolonies.entity.AntLarvaEntity;
import com.antcolonies.gametest.TestIsolation;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.SavannaSpecies;
import com.antcolonies.savanna.block.FungusCombBlock;
import com.antcolonies.savanna.colony.FoodCycle;
import com.antcolonies.savanna.colony.LarvalStage;
import com.antcolonies.savanna.colony.Phase7Trial;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.entity.TermiteSoldierEntity.Rank;
import com.antcolonies.savanna.entity.TermiteWorkerEntity;
import com.antcolonies.savanna.registry.SavannaEntities;
import com.antcolonies.savanna.sandbox.TermiteForkScene;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class Phase7SoldierDevelopmentTests {
    static Colony prepared(GameTestHelper h) {
        var level = h.getLevel();
        var id = TermiteForkScene.start(level, h.absolutePos(new BlockPos(32, 12, 32)));
        Colony c = ColonyManager.get(level).getColony(id);
        FoodCycle.enable(c);
        Phase7Trial.enable(c, Phase7Trial.Layout.TWO_ROUTE);
        // Six visible adults plus six legitimately counted adults, no fictitious headcount.
        long now = level.getGameTime();
        c.population().addNewMembers(Caste.WORKER, now, 3);
        c.population().addSecondWorkers(now, 3);
        c.population().setOnForTests(false); // keep the prepared bodies, let observed young emerge in-world
        h.assertTrue(c.getCount(Caste.WORKER) == 12, "wrong prepared adult cohort");
        return c;
    }

    static AntLarvaEntity hatchPrepared(GameTestHelper h, Colony c, WorkerPath sex, WorkerPath expected) {
        var level = h.getLevel();
        return hatchPrepared(h, c, sex, expected, c.brood().pickEggSpot(level, level.getRandom()));
    }

    private static AntLarvaEntity hatchPrepared(GameTestHelper h, Colony c, WorkerPath sex, WorkerPath expected, BlockPos p) {
        var level = h.getLevel();
        h.assertTrue(p != null, "no place for prepared egg");
        double height = Brood.restingHeight(level, p);
        h.assertTrue(height >= 0, "prepared egg has no surface");
        var e = c.brood().spawnEgg(level, p.getX() + .5, p.getY() + height, p.getZ() + .5);
        var id = UUID.randomUUID();
        e.setCommitment(new Brood.Commitment(id, sex));
        h.assertTrue(c.brood().hatchEgg(level, e) && !c.brood().hatchEgg(level, e), "wrong hatch count " + id);
        var larva = c.brood().getLarvae(level).stream().filter(l -> id.equals(l.commitment().id())).findFirst().orElseThrow();
        h.assertTrue(larva.commitment().path() == expected, "wrong committed path " + larva.commitment());
        return larva;
    }

    /** Prepared cohort, accelerated garden, queen held out of her room and selected ready eggs.
     * All larval portions and molts here are real: no synthetic receipts, feed calls, adult soldiers,
     * clock changes, or direct adult hatches. This does not measure unrestricted queen/brood competition. */
    @GameTest(template = "arena", timeoutTicks = 17000, skyAccess = true)
    public static void phase7NursedFirstMinorThenMajor(GameTestHelper h) {
        var level = h.getLevel();
        Colony c = prepared(h);
        c.setHungerOn(true);
        var queen = c.getQueen(level);
        queen.setNoAi(true);
        queen.setNoGravity(true);
        // The real queen lays and accepts feeding even with NoAI when she is in her room. This
        // controlled fixture sets her outside it to isolate the actual nurse and selected brood.
        var perch = c.getCenter().above(8);
        queen.moveTo(perch.getX() + .5, perch.getY(), perch.getZ() + .5, queen.getYRot(), 0);
        h.assertTrue(!c.queenCare().isQueenHome(level), "fixture queen still accepting meals or laying");
        c.getKing(level).setNoAi(true);
        var workers = TestIsolation.insectsOf(level, c, TermiteWorkerEntity.class);
        var nurse = workers.stream().filter(w -> !w.secondWorkerForm() && w.hasRole(ColonyRole.NURSE)).findFirst().orElseThrow();
        workers.forEach(w -> w.setNoAi(w != nurse));
        var garden = c.part(SavannaParts.FUNGUS_GARDEN).orElseThrow();
        var soldiers = c.part(SavannaParts.SOLDIERS).orElseThrow();
        var care = FoodCycle.nutrition(c);
        level.removeBlock(garden.getCombs(level).getFirst(), false);
        c.food().used(1);
        h.assertTrue(garden.available(level) == 0 && c.food().getFood() == 0 && c.brood().soldierWanted(level) == null,
                "starter or premature demand");
        var beds = c.nest().getFoodStoreCells(level).stream().filter(p -> level.getBlockState(p).isAir()).limit(11).toList();
        h.assertTrue(beds.size() == 11, "not enough garden beds");
        for (var bed : beds) for (int i = 0; i < 3; i++)
            h.assertTrue(c.food().depositCarried(level, bed, c.food().harvestedPiece()), "prepared harvest deposit refused");
        c.random().setSeed(20261215L);
        garden.setAgeingSpeedForTests(100000);
        garden.grow(level);
        garden.setAgeingSpeedForTests(0);
        for (int n = 0; n < 10000 && garden.available(level) < 33; n++) garden.grow(level);
        h.assertTrue(garden.harvestTips() == 33 && garden.available(level) == 33 && c.brood().soldierWanted(level) == null,
                "stock alone unlocked recruitment");
        var opener = hatchPrepared(h, c, WorkerPath.FEMALE_OPEN, WorkerPath.FEMALE_FIRST,
                nearestSpot(h, c, nurse.blockPosition()));
        var openingId = opener.commitment().id();
        var careSite = opener.blockPosition();
        SavannaMod.LOGGER.info("[p7-molts] seed={} opener={} careSite={} nurse={} royalPerch={}",
                level.getSeed(), openingId, careSite, nurse.getUUID(), perch);

        h.onEachTick(new Runnable() {
            final Map<UUID, Integer> portions = new HashMap<>();
            final Map<UUID, Integer> stages = new HashMap<>();
            final Map<UUID, Long> finalMeals = new HashMap<>();
            UUID firstMinor, secondMinor, major;
            long firstMinorAt = -1;

            public void run() {
                if (h.getTick() % 1000 == 0) SavannaMod.LOGGER.info(
                        "[p7-molts] t={} stock={} counted={} meals={}/{} demand={}", h.getTick(), garden.available(level),
                        c.nurseFood().counted(level), care.harvestedBroodMeals(), care.broodMeals(), soldiers.phase7Demand(level));
                if (firstMinor == null && care.firstBrood() != null) {
                    h.assertTrue(openingId.equals(care.firstBrood()) && opener.getFed() >= 1, "wrong harvest-fed opener");
                    firstMinor = hatchPrepared(h, c, WorkerPath.FEMALE_OPEN, WorkerPath.FEMALE_MINOR_SOLDIER,
                            nearestSpot(h, c, careSite)).commitment().id();
                    secondMinor = hatchPrepared(h, c, WorkerPath.FEMALE_OPEN, WorkerPath.FEMALE_MINOR_SOLDIER,
                            nearestSpot(h, c, careSite)).commitment().id();
                    var d = soldiers.phase7Demand(level);
                    h.assertTrue(d.committed().minor() == 2 && d.deficit().major() == 1 && d.eligible().major() == 0
                            && c.brood().soldierWanted(level) == null, "committed minors unlocked first major");
                }
                if (firstMinor == null) return;
                for (var young : c.brood().getLarvae(level)) {
                    if (young.commitment() == null) continue;
                    UUID id = young.commitment().id();
                    if (!id.equals(firstMinor) && !id.equals(secondMinor) && !id.equals(major)) continue;
                    int fed = young.getFed(), stage = LarvalStage.of(young);
                    Integer prev = portions.put(id, fed);
                    if (prev == null || prev != fed) {
                        h.assertTrue(prev == null ? fed == 0 : fed == prev + 1, "lost dependent meal for " + id);
                        SavannaMod.LOGGER.info("[p7-molts] t={} young={} path={} meal={} stage={} lastFed={}", h.getTick(),
                                id, young.commitment().path(), fed, stage, young.getLastFed());
                    }
                    stages.merge(id, 1 << stage, (a, b) -> a | b);
                    if (young.isFull()) finalMeals.putIfAbsent(id, young.getLastFed());
                }
                if (soldiers.count(Rank.MINOR) == 0) {
                    h.assertTrue(soldiers.phase7Demand(level).eligible().major() == 0, "major eligible before minor hardened");
                    return;
                }
                if (major == null) {
                    var first = soldiers.getSoldiers(level).stream().filter(g -> g.getRank() == Rank.MINOR).findFirst().orElseThrow();
                    firstMinorAt = first.getGrownUpAt();
                    h.assertTrue(java.util.stream.Stream.of(firstMinor, secondMinor).anyMatch(id ->
                            stages.getOrDefault(id, 0) == 62 && finalMeals.containsKey(id)
                                    && firstMinorAt - finalMeals.get(id) >= Brood.HARDEN_TICKS), "no nursed minor adult proof");
                    h.assertTrue(Rank.MAJOR.caste().equals(c.brood().soldierWanted(level)), "supported adult minor did not unlock major");
                    major = hatchPrepared(h, c, WorkerPath.FEMALE_OPEN, WorkerPath.FEMALE_MAJOR_SOLDIER,
                            nearestSpot(h, c, careSite)).commitment().id();
                    SavannaMod.LOGGER.info("[p7-molts] t={} adultMinor={} firstMinorAdultAt={} majorCommitment={}", h.getTick(),
                            first.getUUID(), firstMinorAt, major);
                }
                if (soldiers.count(Rank.MAJOR) == 0) return;
                var adult = soldiers.getSoldiers(level).stream().filter(g -> g.getRank() == Rank.MAJOR).findFirst().orElseThrow();
                int allMajorStages = (1 << 1) | (1 << 2) | (1 << 3) | (1 << LarvalStage.MAJOR_SOFT_PRECURSOR)
                        | (1 << LarvalStage.MAJOR_PRESOLDIER) | (1 << LarvalStage.MAJOR_HARDENING);
                h.assertTrue(portions.getOrDefault(major, -1) == 10 && stages.getOrDefault(major, 0) == allMajorStages
                        && adult.getGrownUpAt() - finalMeals.get(major) >= Brood.HARDEN_TICKS
                        && adult.getGrownUpAt() > firstMinorAt && soldiers.count(Rank.MAJOR) == 1
                        && soldiers.phase7Demand(level).committed().major() == 0 && care.broodMeals() == care.harvestedBroodMeals(),
                        "missing major care, stage, or adult conversion");
                SavannaMod.LOGGER.info("[p7-molts] t={} youngMajor={} adultMajor={} adultAt={} lastMeal={} totalRealHarvestMeals={} stock={}",
                        h.getTick(), major, adult.getUUID(), adult.getGrownUpAt(), finalMeals.get(major),
                        care.harvestedBroodMeals(), garden.available(level));
                h.succeed();
            }
        });
    }

    private static BlockPos nearestSpot(GameTestHelper h, Colony c, BlockPos near) {
        return c.brood().eggSpots(h.getLevel()).stream()
                .min(Comparator.comparingDouble((BlockPos p) -> p.distSqr(near)).thenComparingLong(BlockPos::asLong))
                .orElseThrow();
    }

    /** Controlled headcounts and stock to isolate mature replacement from ordinary provisioning. */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void phase7MatureLossDoesNotRedirectWorkers(GameTestHelper h) {
        var level = h.getLevel();
        Colony c = prepared(h);
        long now = level.getGameTime();
        var soldiers = c.part(SavannaParts.SOLDIERS).orElseThrow();
        c.population().addNewMembers(Caste.WORKER, now, 94);
        c.population().addSecondWorkers(now, 94);
        c.population().addNewMembers(Rank.MINOR.caste(), now, 35);
        c.population().addNewMembers(Rank.MAJOR.caste(), now, 11);
        FoodCycle.nutrition(c).served(level, NurseFood.Recipient.BROOD, UUID.randomUUID(), true, false, 0, 1);
        for (var rank : java.util.List.of(Rank.MINOR, Rank.MINOR, Rank.MAJOR)) {
            var path = rank == Rank.MINOR ? WorkerPath.FEMALE_MINOR_SOLDIER : WorkerPath.FEMALE_MAJOR_SOLDIER;
            c.brood().addInsideForTests(new Brood.Young(false, 0, 0, rank.caste(), new Brood.Commitment(UUID.randomUUID(), path)));
        }
        var demand = soldiers.phase7Demand(level);
        h.assertTrue(demand.workers() == 200 && demand.remainingTotal() == 1
                && demand.eligible().minor() == 1 && demand.eligible().major() == 0, "mature demand miscount");
        var committed = hatchPrepared(h, c, WorkerPath.FEMALE_OPEN, WorkerPath.FEMALE_MINOR_SOLDIER);
        var worker = hatchPrepared(h, c, WorkerPath.FEMALE_OPEN, WorkerPath.FEMALE_FIRST);
        while (worker.wantsFood()) worker.takeFood();
        h.assertTrue(!c.brood().hatchLarva(level, worker) && c.brood().soldierWanted(level) == null,
                "one allocation created a second soldier or worker at cap");
        c.brood().starveLarva(level, committed);
        var bed = c.nurseFood().findFood(level, level.getRandom());
        var state = level.getBlockState(bed);
        level.setBlock(bed, state.setValue(FungusCombBlock.NODULES, 0), 3);
        h.assertTrue(soldiers.phase7Demand(level).deficit().minor() == 1 && c.brood().soldierWanted(level) == null,
                "empty garden did not withhold new commitment");
        var withheld = hatchPrepared(h, c, WorkerPath.FEMALE_OPEN, WorkerPath.FEMALE_FIRST);
        level.setBlock(bed, state, 3);
        var next = hatchPrepared(h, c, WorkerPath.FEMALE_OPEN, WorkerPath.FEMALE_MINOR_SOLDIER);
        h.assertTrue(!next.commitment().id().equals(committed.commitment().id()) && next.getFed() == 0
                && worker.getGrowsInto(c) == null && withheld.getGrowsInto(c) == null, "replacement redirected prior brood");
        while (next.wantsFood()) next.takeFood();
        next.setLastFed(now - Brood.HARDEN_TICKS);
        h.assertTrue(c.brood().hatchLarva(level, next) && soldiers.count(Rank.MINOR) == 36 && soldiers.count(Rank.MAJOR) == 11
                && soldiers.phase7Demand(level).remainingTotal() == 0 && c.getCount(Caste.WORKER) == 200,
                "replacement did not reconcile the adult and remaining intent");
        h.succeed();
    }

    /** Artificial dense roster isolates emergence from a running benchmark or normal body swapping. */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void phase7VisibleMoltRespectsBodyCap(GameTestHelper h) {
        var level = h.getLevel();
        Colony c = prepared(h);
        var soldiers = c.part(SavannaParts.SOLDIERS).orElseThrow();
        c.population().addNewMembers(Rank.MINOR.caste(), level.getGameTime(), 2);
        FoodCycle.nutrition(c).served(level, NurseFood.Recipient.BROOD, UUID.randomUUID(), true, false, 0, 1);
        var young = hatchPrepared(h, c, WorkerPath.FEMALE_OPEN, WorkerPath.FEMALE_MAJOR_SOLDIER);
        while (young.wantsFood()) young.takeFood();
        young.setLastFed(level.getGameTime() - Brood.HARDEN_TICKS);
        c.population().setOnForTests(true);
        c.population().setViewersForTests(java.util.List.of(new Vec3(young.getX(), young.getY() + .8, young.getZ())));
        int cap = c.profile().colony().realCap();
        int existing = (int) soldiers.phase7Demand(level).bodies().totalSlots();
        TermiteWorkerEntity last = null;
        for (int i = 0; i < cap - existing; i++) {
            var placed = c.getCenter().offset(i % 8 - 4, 5, i / 8 - 4);
            var worker = new TermiteWorkerEntity(SavannaEntities.TERMITE_WORKER.get(), level);
            worker.moveTo(placed.getX() + .5, placed.getY(), placed.getZ() + .5, 0, 0);
            worker.joinColony(c);
            worker.setNoAi(true);
            h.assertTrue(level.addFreshEntity(worker), "prepared body was not accepted");
            last = worker;
        }
        h.assertTrue(last != null && cap == 50 && soldiers.phase7Demand(level).bodies().totalSlots() == cap,
                "fixture did not occupy all normal body slots");
        boolean hatchedAtCap = c.brood().hatchLarva(level, young);
        SavannaMod.LOGGER.info("[p7-cap] visible=true cap={} hatchAtCap={} realSlots={} major={}", cap,
                hatchedAtCap, soldiers.phase7Demand(level).bodies().totalSlots(), soldiers.count(Rank.MAJOR));
        h.assertTrue(!hatchedAtCap && young.isAlive() && soldiers.count(Rank.MAJOR) == 0
                && soldiers.phase7Demand(level).bodies().totalSlots() == cap, "visible hardening exceeded the real body cap");
        c.away().foldInNow(level, last);
        h.assertTrue(soldiers.phase7Demand(level).bodies().totalSlots() == cap - 1
                && c.brood().hatchLarva(level, young)
                && soldiers.count(Rank.MAJOR) == 1 && soldiers.phase7Demand(level).bodies().totalSlots() == cap,
                "one freed slot did not allow exactly one original commitment to harden");
        h.succeed();
    }

    @GameTest(template = "arena", timeoutTicks = 160, skyAccess = true)
    public static void phase7UnsupportedMajorTagsAreRetained(GameTestHelper h) {
        var level = h.getLevel();
        Colony c = prepared(h);
        var valid = c.save();
        var young = new CompoundTag();
        young.putBoolean("egg", false);
        young.putInt("fed", 6);
        young.putLong("left", 1);
        young.putString("rank", Brood.savedAs(c, Rank.MAJOR.caste()));
        var key = new Brood.Commitment(UUID.randomUUID(), WorkerPath.FEMALE_MAJOR_SOLDIER);
        Brood.Commitment.save(young, key);
        valid.getList("youngInside", Tag.TAG_COMPOUND).add(young);
        h.assertTrue(Colony.load(valid).brood().youngInsideForTests().getFirst().commitment().equals(key),
                "a valid major lost its commitment");
        var twoInside = valid.copy();
        twoInside.getList("youngInside", Tag.TAG_COMPOUND).add(young.copy());
        retains(h, "two-inside", twoInside);
        var mixedPath = valid.copy();
        var legacyAlias = young.copy();
        legacyAlias.putString("rank", Brood.savedAs(c, Rank.MINOR.caste()));
        Brood.Commitment.save(legacyAlias, new Brood.Commitment(key.id(), WorkerPath.FEMALE_MINOR_SOLDIER));
        mixedPath.getList("youngInside", Tag.TAG_COMPOUND).add(legacyAlias);
        retains(h, "inside-old-path-alias", mixedPath);
        var insideAndWaiting = valid.copy();
        var waiting = frozenMajor(young, false);
        putFrozen(insideAndWaiting, waiting);
        retains(h, "inside-and-unfolded", insideAndWaiting);
        var twoWaiting = c.save();
        putFrozen(twoWaiting, waiting, frozenMajor(young, false));
        retains(h, "two-unfolded", twoWaiting);
        var foldedAlias = valid.copy();
        putFrozen(foldedAlias, frozenMajor(young, true));
        var acceptedAlias = Colony.load(foldedAlias);
        h.assertTrue(acceptedAlias.brood().youngInsideForTests().size() == 1
                && key.equals(acceptedAlias.brood().youngInsideForTests().getFirst().commitment())
                && acceptedAlias.away().waitingYoung(Rank.MAJOR.caste()) == 0,
                "legitimate folded tombstone either invalidated or duplicated the active brood");
        SavannaMod.LOGGER.info("[p7-major-scope] case=folded-tombstone inside=1 unfolding=0 broodId={}", key.id());
        var noMarker = valid.copy();
        noMarker.remove("phase7Defense");
        noMarker.remove("phase7IncidentClock"); // isolate the unsupported major tag, not stale incident metadata
        retains(h, "without-marker", noMarker);
        var rankMismatch = valid.copy();
        rankMismatch.getList("youngInside", Tag.TAG_COMPOUND).getCompound(0).putString("rank", Brood.savedAs(c, Rank.MINOR.caste()));
        retains(h, "rank-mismatch", rankMismatch);
        var missingIdentity = valid.copy();
        missingIdentity.getList("youngInside", Tag.TAG_COMPOUND).getCompound(0).remove("broodId");
        retains(h, "no-brood-id", missingIdentity);
        var badFrozen = c.save();
        var wrongFrozen = frozenMajor(young, false);
        wrongFrozen.putString("rank", Brood.savedAs(c, Rank.MINOR.caste()));
        putFrozen(badFrozen, wrongFrozen);
        retains(h, "frozen-rank-mismatch", badFrozen);
        var carried = c.save();
        var misplaced = young.copy();
        misplaced.putUUID("carrier", UUID.randomUUID());
        var carriers = new ListTag();
        carriers.add(misplaced);
        carried.put("carriedEggs", carriers);
        retains(h, "already-allocated-egg", carried);

        var legacy = new Colony(UUID.randomUUID(), SavannaSpecies.MACROTERMES, UUID.randomUUID(), c.getCenter()).save();
        var priorMajor = young.copy();
        priorMajor.remove("broodId");
        priorMajor.remove("workerPath");
        legacy.getList("youngInside", Tag.TAG_COMPOUND).add(priorMajor);
        h.assertTrue(Rank.MAJOR.caste().equals(Colony.load(legacy).brood().youngInsideForTests().getFirst().growsInto()),
                "legacy ranked young no longer load");
        Brood.Commitment.save(priorMajor, key);
        retains(h, "invalid-new-path-in-legacy", legacy);

        // A detached malformed body is preserved but excluded from feeding, fold and growth.
        var cell = c.brood().pickEggSpot(level, level.getRandom());
        var limbo = c.brood().spawnLarva(level, cell.getX() + .5, cell.getY() + Brood.restingHeight(level, cell), cell.getZ() + .5);
        limbo.setCommitment(key);
        limbo.setGrowsInto(c, Rank.MINOR.caste());
        limbo.setMeal(6);
        limbo.setFed(6);
        limbo.setLastFed(level.getGameTime() - Brood.HARDEN_TICKS);
        c.away().setOnForTests(true);
        c.away().freeze(level, limbo);
        h.assertTrue(!c.away().isFrozen(limbo.getUUID()) && !c.brood().getLarvae(level).contains(limbo)
                && !c.brood().hatchLarva(level, limbo), "unsupported larva became authoritative");
        h.runAfterDelay(100, () -> {
            h.assertTrue(limbo.isAlive() && key.equals(limbo.commitment()) && limbo.getFed() == 6
                    && !limbo.trialSoldier() && c.getCount(Rank.MAJOR.caste()) == 0 && c.getCount(Rank.MINOR.caste()) == 0,
                    "unsupported entity was aged, promoted, or rewritten");
            h.succeed();
        });
    }

    private static CompoundTag frozenMajor(CompoundTag young, boolean folded) {
        var frozen = young.copy();
        frozen.putUUID("id", UUID.randomUUID());
        frozen.putString("kind", "LARVA");
        frozen.putString("load", "NONE");
        frozen.putBoolean("folded", folded);
        return frozen;
    }

    private static void putFrozen(CompoundTag colony, CompoundTag... frozen) {
        var away = colony.getCompound("away");
        var rows = new ListTag();
        for (var row : frozen) rows.add(row);
        away.put("frozen", rows);
        colony.put("away", away);
    }

    private static void retains(GameTestHelper h, String scenario, CompoundTag original) {
        var list = new ListTag();
        list.add(original.copy());
        var input = new CompoundTag();
        input.put("colonies", list);
        var manager = ColonyManager.loadForTests(input);
        var saved = manager.save(new CompoundTag(), h.getLevel().registryAccess()).getList("colonies", Tag.TAG_COMPOUND);
        boolean active = manager.getColony(original.getUUID("id")) != null;
        boolean same = saved.size() == 1 && original.equals(saved.getCompound(0));
        SavannaMod.LOGGER.info("[p7-major-scope] case={} unread={} active={} rawUnchanged={}", scenario, manager.unreadCount(), active, same);
        h.assertTrue(manager.unreadCount() == 1 && !active && same, "invalid major record lost or activated: " + scenario);
    }

    /** Controlled receipt and meals isolate the simulated handoff; not evidence of nurse delivery. */
    @GameTest(template = "arena", timeoutTicks = 200, skyAccess = true)
    public static void phase7MajorFrozenHardensOnce(GameTestHelper h) {
        var level = h.getLevel();
        Colony c = prepared(h);
        var soldiers = c.part(SavannaParts.SOLDIERS).orElseThrow();
        c.population().addNewMembers(Rank.MINOR.caste(), level.getGameTime(), 2);
        var simulatedReceipt = UUID.randomUUID();
        FoodCycle.nutrition(c).served(level, NurseFood.Recipient.BROOD, simulatedReceipt, true, false, 0, 1);
        var male = hatchPrepared(h, c, WorkerPath.MALE_SECOND, WorkerPath.MALE_SECOND);
        h.assertTrue(male.getGrowsInto(c) == null && Rank.MAJOR.caste().equals(c.brood().soldierWanted(level)),
                "male egg consumed major vacancy");
        var young = hatchPrepared(h, c, WorkerPath.FEMALE_OPEN, WorkerPath.FEMALE_MAJOR_SOLDIER);
        var key = young.commitment();
        h.assertTrue(young.getMeal() == 10 && c.brood().soldierWanted(level) == null, "missing or duplicate major demand");
        // Make the final major meal only after there is actual elapsed server time.
        h.runAfterDelay(20, () -> {
            while (young.wantsFood()) young.takeFood();
            h.assertTrue(LarvalStage.of(young) == LarvalStage.MAJOR_HARDENING && !c.brood().hatchLarva(level, young),
                    "major skipped hardening");
            c.away().setOnForTests(true);
            c.away().setGraceForTests(0L);
            c.away().setFarForTests(false);
            c.away().setAwayForTests(true);
            c.away().freeze(level, young);
            h.assertTrue(soldiers.phase7Demand(level).committed().major() == 1, "frozen major counted twice");
            h.assertTrue(AwayLife.backFromFrozen(level, young, c.getId()), "major did not fold");
            var saved = Colony.load(c.save());
            var folded = saved.brood().youngInsideForTests().stream().filter(y -> key.equals(y.commitment())).findFirst().orElseThrow();
            h.assertTrue(folded.fed() == 10 && folded.left() < Brood.HARDEN_TICKS && Rank.MAJOR.caste().equals(folded.growsInto())
                    && Phase7Trial.active(saved) && soldiers.phase7Demand(level).committed().major() == 1,
                    "folded major lost rank, meal, clock, or commitment");
            SavannaMod.LOGGER.info("[p7-molts-sim] t={} major={} folded={} adult=0", h.getTick(), key, folded);
        });
        h.runAfterDelay(30, () -> h.assertTrue(soldiers.count(Rank.MAJOR) == 0, "simulated duty before hardening"));
        h.runAfterDelay(100, () -> {
            h.assertTrue(soldiers.count(Rank.MAJOR) == 1 && c.population().inside(Rank.MAJOR.caste()) == 1
                    && soldiers.phase7Demand(level).committed().major() == 0
                    && soldiers.getSoldiers(level).stream().noneMatch(g -> g.getRank() == Rank.MAJOR),
                    "simulated adult missing, duplicated, or materialized");
            SavannaMod.LOGGER.info("[p7-molts-sim] t={} major={} one simulated adult", h.getTick(), key);
            h.succeed();
        });
    }
}

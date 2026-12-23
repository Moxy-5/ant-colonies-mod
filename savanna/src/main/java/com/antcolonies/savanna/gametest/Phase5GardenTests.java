package com.antcolonies.savanna.gametest;

import static com.antcolonies.gametest.TestScenes.MIDDLE;
import static com.antcolonies.gametest.TestScenes.SURFACE;

import com.antcolonies.colony.Caste;
import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.NurseFood;
import com.antcolonies.gametest.TestClock;
import com.antcolonies.gametest.TestIsolation;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.FungusCombBlock;
import com.antcolonies.savanna.colony.FoodCycle;
import com.antcolonies.savanna.colony.FungusGarden;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.entity.TermiteWorkerEntity;
import com.antcolonies.savanna.registry.SavannaBlocks;
import com.antcolonies.savanna.registry.SavannaEntities;
import com.antcolonies.savanna.sandbox.TermiteForkScene;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Isolate one delivery in the fork, then test its conversions without supplying any extra plant cuts. */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class Phase5GardenTests {
    private static final long SEED = 20261215L;

    private static FungusGarden garden(Colony c) {
        return c.part(SavannaParts.FUNGUS_GARDEN).orElseThrow();
    }

    private static Colony empty(GameTestHelper h, boolean process) {
        var level = h.getLevel();
        TestClock.still(h, 0.0);
        var id = TermiteForkScene.start(level, h.absolutePos(new BlockPos(MIDDLE, SURFACE, MIDDLE)));
        var original = ColonyManager.get(level).getColony(id);
        var bed = garden(original).getCombs(level).getFirst();
        level.removeBlock(bed, false);
        TestIsolation.insectsOf(level, original, TermiteWorkerEntity.class).forEach(TermiteWorkerEntity::discard);
        original.setCount(Caste.WORKER, 0);
        var state = original.save();
        state.putInt("food", 0);
        state.putBoolean("hadFood", false);
        state.putInt("eggsLaid", 5);
        var c = Colony.load(state);
        ColonyManager.get(level).replaceForTests(c);
        if (process) FoodCycle.enableProcessing(c);
        else FoodCycle.enable(c);
        c.random().setSeed(SEED);
        for (boolean left : new boolean[]{true, false})
            level.removeBlock(TermiteForkScene.patch(c.getCenter(), left), false);
        h.assertTrue(!c.food().hasHadFood() && garden(c).countCombLayers(level) == 0 && garden(c).available(level) == 0,
                "not an empty garden");
        return c;
    }

    private static TermiteWorkerEntity worker(ServerLevel level, Colony c, BlockPos at, boolean major) {
        var worker = SavannaEntities.TERMITE_WORKER.get().create(level);
        worker.restoreWorkerForm(c, major);
        worker.joinColony(c);
        worker.setGrownUpAt(level.getGameTime());
        worker.setLastAte(level.getGameTime());
        worker.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
        level.addFreshEntity(worker);
        c.roleOf(level, worker);
        return worker;
    }

    @GameTest(template = "arena", timeoutTicks = 4600, skyAccess = true)
    public static void phase5GardenControl(GameTestHelper h) {
        oneTrip(h, false);
    }

    @GameTest(template = "arena", timeoutTicks = 4600, skyAccess = true)
    public static void phase5GardenProcessing(GameTestHelper h) {
        oneTrip(h, true);
    }

    private static void oneTrip(GameTestHelper h, boolean process) {
        var level = h.getLevel();
        var c = empty(h, process);
        var plant = TermiteForkScene.patch(c.getCenter(), true);
        level.setBlock(plant.below(), Blocks.GRASS_BLOCK.defaultBlockState(), 3);
        level.setBlock(plant, SavannaBlocks.DRY_GRASS.get().defaultBlockState(), 3);
        c.food().rescanPlantsSoon();
        h.assertTrue(c.food().piecesOf(level.getBlockState(plant)) == 4 && !c.foodMap().isKnown(plant), "wrong source");
        var major = worker(level, c, c.getCenter().below(2).east(3), true);
        var sample = c.food().sampleForTests();
        h.onEachTick(new Runnable() {
            long cut = -1, arrival = -1;
            boolean claim;

            public void run() {
                claim |= plant.equals(c.food().claimedPlant(level, major.getUUID()));
                if (sample.cuts > 0 && cut == -1) {
                    h.assertTrue(claim && major.isCarryingSeed() && c.food().getPiecesCut(plant) == 1, "missing real cut");
                    cut = h.getTick();
                }
                if (sample.arrivals > 0 && arrival == -1) arrival = h.getTick();
                if (sample.deposits == 0) {
                    h.assertTrue(!c.food().hasHadFood() && garden(c).countCombLayers(level) == 0
                            && (cut < 0 || major.isCarryingSeed()), "early comb or missing raw cargo");
                    return;
                }
                var bed = garden(c).getCombs(level).getFirst();
                h.assertTrue(cut > 0 && arrival > cut && sample.cuts == 1 && sample.deposits == 1
                        && !major.isCarryingSeed() && major.isAlive() && c.food().getFood() == 1
                        && FungusCombBlock.fresh(level.getBlockState(bed)) == 1 && garden(c).harvestLayers() == 1
                        && sample.processed == (process ? 1 : 0) && (process ? h.getTick() - arrival >= 20 : h.getTick() == arrival),
                        "one claimed cut should become exactly one fresh layer by the selected path");
                SavannaMod.LOGGER.info("[p5-bed] processing={} colonySeed={} plant={} remaining=3 major={} cut={} arrival={} bed={} deposit={} fresh=1",
                        process, SEED, plant, major.getUUID(), cut, arrival, bed, h.getTick());
                h.succeed();
            }
        });
    }

    /** One controlled fresh layer. Step the existing one-second clock, with an NBT round trip while ripe. */
    @GameTest(template = "arena", timeoutTicks = 200, skyAccess = true)
    public static void phase5GardenLifecycle(GameTestHelper h) {
        var level = h.getLevel();
        var c = empty(h, true);
        var bed = c.food().pickFoodSpot(level, c.random());
        h.assertTrue(bed != null && c.food().depositCarried(level, bed, c.food().harvestedPiece())
                && garden(c).harvestLayers() == 1 && c.food().findMealPile(level, c.random()) == null,
                "fresh layer missing or already edible");
        int seconds = 0;
        c.random().setSeed(SEED);
        while (FungusCombBlock.fresh(level.getBlockState(bed)) == 1 && seconds < 10000) {
            garden(c).grow(level);
            seconds++;
        }
        h.assertTrue(FungusCombBlock.ripe(level.getBlockState(bed)) == 1 && garden(c).available(level) == 0,
                "expected one ripe layer before a tip");
        int ripe = seconds;
        c = Colony.load(c.save());
        ColonyManager.get(level).replaceForTests(c);
        var g = garden(c);
        c.random().setSeed(SEED);
        while (g.available(level) == 0 && seconds < 12000 && FungusCombBlock.ripe(level.getBlockState(bed)) == 1) {
            g.grow(level);
            seconds++;
        }
        h.assertTrue(g.harvestLayers() == 1 && g.harvestTips() == 1 && g.available(level) == 1
                && FungusCombBlock.old(level.getBlockState(bed)) == 1, "unproved nodule after ripening and reload");
        // Compare the same saved state with a counted consumer. One physical pool, fully verified, no debt.
        var away = Colony.load(c.save());
        away.away().setAwayForTests(true);
        h.assertTrue(g.nextHarvested(level) && garden(away).nextHarvested(level)
                && away.life().takeNurseFood(level) && away.ledger().nurseFood() == -1
                && !garden(away).nextHarvested(level) && garden(away).counted(level) == 0
                && garden(away).takeFoodAt(level, bed, false).isEmpty(), "unproved or repeated counted withdrawal");
        ItemStack tip = g.takeFoodAt(level, bed, false);
        h.assertTrue(NurseFood.harvested(tip) && g.harvestTips() == 0 && g.takeFoodAt(level, bed, false).isEmpty(),
                "lost or double withdrawal");
        h.assertTrue(g.putBack(level, bed, false, tip) && g.harvestTips() == 1, "interrupted nurse lost provenance");
        h.assertTrue(g.putBack(level, bed, false) && !g.nextHarvested(level),
                "one anonymous reserve must invalidate counted proof");
        tip = g.takeFoodAt(level, bed, false);
        var reserve = g.takeFoodAt(level, bed, false);
        h.assertTrue(NurseFood.harvested(tip) && !reserve.isEmpty() && !NurseFood.harvested(reserve),
                "wrong physical origin order");
        h.assertTrue(g.putBack(level, bed, false, tip), "could not restore matched bed");
        h.assertTrue(!c.food().eatSeedAt(level, bed, c.getId()).isEmpty() && c.food().getFood() == 0
                && g.available(level) == 0 && g.getNodulesLost() == 1 && g.harvestTips() == 0,
                "unsupported tip or uneaten old layer");
        h.assertTrue(c.refuse().setDown(level, bed) && c.food().depositCarried(level, bed,
                c.food().forDrop(c.food().harvestedPiece())) && g.harvestLayers() == 1, "corpse or loose-piece miscredit");
        int depleted = 0;
        while (g.countCombLayers(level) > 0 && depleted < 60000) {
            g.grow(level);
            depleted++;
            h.assertTrue(g.harvestTips() == 0, "false positive from indirect material");
        }
        h.assertTrue(g.getLayersCrumbled() == 2 && c.food().getFood() == 0 && g.available(level) == 0
                && c.food().depositCarried(level, bed, c.food().harvestedPiece()) && g.harvestLayers() == 2
                && c.food().getFood() == 1, "no recovery after running dry");
        SavannaMod.LOGGER.info("[p5-bed] isolated seed={} bed={} ripeSecond={} tipSecond={} countedCopy=1 mixedReserve=1 returned=2 oldEaten=1 tipsLost=1"
                + " corpse=1 loose=1 dryAfterSeconds={} crumbled=2 replenished=1", SEED, bed, ripe, seconds, depleted);
        h.succeed();
    }

    /** A minor holds one loose piece at a bed. No processor is available for the first 80 ticks. */
    @GameTest(template = "arena", timeoutTicks = 1800, skyAccess = true)
    public static void phase5GardenHandoff(GameTestHelper h) {
        var level = h.getLevel();
        var c = empty(h, true);
        var sample = c.food().sampleForTests();
        var home = c.nest().getHomeChamber(level).center();
        var minor = worker(level, c, home, false);
        var major = worker(level, c, home.east(), true);
        major.setNoAi(true);
        minor.setCarriedSeed(c.food().cutPiece());
        h.onEachTick(new Runnable() {
            long arrived = -1, handed = -1;
            public void run() {
                if (sample.arrivals > 0 && arrived < 0) arrived = h.getTick();
                if (arrived < 0 || h.getTick() - arrived < 80) {
                    h.assertTrue(minor.isCarryingSeed() && !major.isCarryingSeed() && !c.food().hasHadFood(),
                            "busy major consumed or credited the waiting fragment");
                    return;
                }
                major.setNoAi(false);
                if (sample.deposits == 0) {
                    h.assertTrue(minor.isCarryingSeed() != major.isCarryingSeed() && !c.food().hasHadFood(),
                            "handoff needs exactly one owner");
                    if (major.isCarryingSeed() && handed < 0) handed = h.getTick();
                    return;
                }
                h.assertTrue(handed > arrived && sample.handoffs == 1 && sample.processed == 1 && sample.deposits == 1
                        && garden(c).harvestLayers() == 0 && !minor.isCarryingSeed() && !major.isCarryingSeed()
                        && c.food().getFood() == 1, "not exactly one processed loose piece");
                SavannaMod.LOGGER.info("[p5-bed] minor={} waiting={} major={} transfer={} accepted={} verifiedCuts=0",
                        minor.getUUID(), arrived, major.getUUID(), handed, h.getTick());
                h.succeed();
            }
        });
    }

    /** A blocked store takes no ownership. When it opens, killing the working major drops just its own piece. */
    @GameTest(template = "arena", timeoutTicks = 1800, skyAccess = true)
    public static void phase5GardenBlockedAndDeath(GameTestHelper h) {
        var level = h.getLevel();
        var c = empty(h, true);
        var home = c.nest().getHomeChamber(level).center();
        var major = worker(level, c, home, true);
        var cells = c.nest().getFoodStoreCells(level).stream().filter(p -> level.getBlockState(p).isAir()).toList();
        h.assertTrue(!cells.isEmpty(), "missing receiving floor");
        for (var cell : cells) level.setBlock(cell, Blocks.RED_CONCRETE.defaultBlockState(), 3);
        var sample = c.food().sampleForTests();
        major.setCarriedSeed(c.food().harvestedPiece());
        h.assertTrue(!c.away().foldInStray(level, major) && major.isCarryingSeed() && c.ledger().store() == 0,
                "raw piece folded into store");
        h.onEachTick(new Runnable() {
            long killed = -1;
            public void run() {
                h.assertTrue(sample.deposits == 0 && !c.food().hasHadFood() && c.ledger().store() == 0
                        && garden(c).harvestLayers() == 0, "phantom deposit");
                if (killed < 0) {
                    h.assertTrue(major.isCarryingSeed(), "lost waiting fragment");
                    if (h.getTick() < 100) {
                        h.assertTrue(sample.arrivals == 0, "working on blocked bed");
                        return;
                    }
                    if (h.getTick() == 100)
                        for (var cell : cells) level.removeBlock(cell, false);
                    if (sample.arrivals == 0) return;
                    killed = h.getTick();
                    major.kill();
                    return;
                }
                if (h.getTick() < killed + 30) return;
                int loose = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                        h.getBounds().inflate(3)).stream()
                        .filter(i -> c.getId().equals(com.antcolonies.colony.FoodStore.plotOwner(i.getItem())))
                        .mapToInt(i -> i.getItem().getCount()).sum();
                h.assertTrue(loose == 1 && !major.isCarryingSeed() && sample.processed == 0, "expected one loose piece");
                SavannaMod.LOGGER.info("[p5-bed] blocked=100 worker={} killedAtBed={} loose=1 deposits=0", major.getUUID(), killed);
                h.succeed();
            }
        });
    }

    /** The physical tip is still visible while its counted withdrawal is pending. It cannot feed twice. */
    @GameTest(template = "arena", timeoutTicks = 200, skyAccess = true)
    public static void phase5GardenReservedTip(GameTestHelper h) {
        var level = h.getLevel();
        var c = empty(h, true);
        var bed = c.food().pickFoodSpot(level, c.random());
        var g = garden(c);
        c.away().setOnForTests(true);
        h.assertTrue(c.food().depositSeed(level, bed) && g.putBack(level, bed, false)
                && c.life().takeNurseFood(level) && c.ledger().nurseFood() == -1, "missing counted tip debt");
        h.assertTrue(g.available(level) == 1 && g.counted(level) == 0 && g.takeFoodAt(level, bed, false).isEmpty()
                && g.available(level) == 1, "visible nurse spent the reserved tip again");
        h.succeedWhen(() -> {
            h.assertTrue(c.ledger().nurseFood() == 0 && g.available(level) == 0,
                    "reconciliation did not remove the single reserved tip");
            h.assertTrue(g.putBack(level, bed, false) && !g.takeFoodAt(level, bed, false).isEmpty()
                    && g.available(level) == 0 && g.counted(level) == 0, "fresh withdrawal failed after repayment");
            SavannaMod.LOGGER.info("[p5-bed] reservation=1 deniedSecondSpend=true reconciled={} retry=1", h.getTick());
        });
    }

    /** The away clock receives a single old layer with one tip, no mouths and no further supply. */
    @GameTest(template = "arena", timeoutTicks = 200, skyAccess = true)
    public static void phase5GardenAwayLastSupport(GameTestHelper h) {
        var level = h.getLevel();
        var c = empty(h, true);
        var bed = c.food().pickFoodSpot(level, c.random());
        var g = garden(c);
        h.assertTrue(c.food().depositSeed(level, bed), "no fixture layer");
        level.setBlock(bed, FungusCombBlock.ageOne(FungusCombBlock.ripenOne(level.getBlockState(bed))), 3);
        h.assertTrue(g.putBack(level, bed, false), "no fixture tip");
        for (var look : c.hooks().all(com.antcolonies.colony.ColonyHooks.LOOK_ON_LEAVING)) look.work(level);
        c.away().setAwayForTests(true);
        h.assertTrue(g.oldKnown() == 1 && g.counted(level) == 1, "wrong away snapshot");
        int seconds = 0;
        while (g.oldKnown() > 0 && seconds < 4000) {
            for (var work : c.hooks().all(com.antcolonies.colony.ColonyHooks.AWAY_AFTER_NURSES)) work.work(level);
            seconds++;
        }
        h.assertTrue(g.oldKnown() == 0 && g.counted(level) == 0 && c.ledger().store() == -1
                        && c.ledger().nurseFood() == -1 && c.food().getFood() == 0 && !c.life().takeNurseFood(level),
                "away lost its final layer but kept an edible tip");
        var copy = Colony.load(c.save());
        copy.away().setAwayForTests(true);
        h.assertTrue(garden(copy).counted(level) == 0 && copy.ledger().nurseFood() == -1,
                "reload recreated unsupported tip");
        SavannaMod.LOGGER.info("[p5-bed] awayOldStart=1 tipStart=1 drySecond={} edible=0 storeDebt=-1 tipDebt=-1", seconds);
        h.succeed();
    }

    /** The explicit, unconditional fold is not a route home. In loaded land one unsettled piece must drop. */
    @GameTest(template = "arena", timeoutTicks = 200, skyAccess = true)
    public static void phase5GardenForcedFold(GameTestHelper h) {
        var level = h.getLevel();
        var c = empty(h, true);
        var major = worker(level, c, c.getCenter().below(2).east(3), true);
        major.setCarriedSeed(c.food().harvestedPiece());
        c.away().foldInNow(level, major);
        int loose = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                h.getBounds().inflate(3)).stream()
                .filter(i -> c.getId().equals(com.antcolonies.colony.FoodStore.plotOwner(i.getItem())))
                .mapToInt(i -> i.getItem().getCount()).sum();
        h.assertTrue(major.isRemoved() && loose == 1 && c.population().insideTotal() == 1
                && !c.food().hasHadFood() && c.ledger().store() == 0 && garden(c).harvestLayers() == 0,
                "forced fold must not deposit raw cargo");
        SavannaMod.LOGGER.info("[p5-bed] forced worker={} folded=1 loose=1 credit=0", major.getUUID());
        h.succeed();
    }

    /** One pending old-layer debit across two beds: no arbitrary tip loss or spending before its address is known. */
    @GameTest(template = "arena", timeoutTicks = 240, skyAccess = true)
    public static void phase5GardenPartialSupport(GameTestHelper h) {
        var level = h.getLevel();
        var c = empty(h, true);
        var g = garden(c);
        var beds = c.food().foodSpots(level, c.random()).stream().distinct().limit(2).toList();
        h.assertTrue(beds.size() == 2, "need two supports");
        for (var bed : beds) {
            h.assertTrue(c.food().depositSeed(level, bed), "no fixture layer");
            level.setBlock(bed, FungusCombBlock.ageOne(FungusCombBlock.ripenOne(level.getBlockState(bed))), 3);
            h.assertTrue(g.putBack(level, bed, false), "no fixture tip");
        }
        for (var look : c.hooks().all(com.antcolonies.colony.ColonyHooks.LOOK_ON_LEAVING)) look.work(level);
        c.away().setOnForTests(true);
        c.away().setAwayForTests(true);
        c.food().takeCounted(false);
        h.assertTrue(g.oldKnown() == 1 && g.counted(level) == 0 && !c.life().takeNurseFood(level)
                && c.ledger().nurseFood() == 0, "ambiguous tip was spent or deleted");
        c.away().setAwayForTests(false);
        h.assertTrue(g.available(level) == 2 && g.takeFoodAt(level, beds.getFirst(), false).isEmpty(),
                "unreconciled tip was eaten or lost");
        h.succeedWhen(() -> {
            h.assertTrue(c.ledger().store() == 0 && g.available(level) == 1 && g.counted(level) == 1
                    && g.getNodulesLost() == 1 && g.countCombLayers(level) == 1, "unresolved partial support");
            SavannaMod.LOGGER.info("[p5-bed] two beds held=2 reconciled={} layers=1 discarded=1 spendable=1", h.getTick());
        });
    }

    @GameTest(template = "arena", timeoutTicks = 200, skyAccess = true)
    public static void phase5GardenSafeSupport(GameTestHelper h) {
        var level = h.getLevel();
        var c = empty(h, false);
        var g = garden(c);
        var bed = c.food().foodSpots(level, c.random()).getFirst();
        for (int i = 0; i < 3; i++) {
            h.assertTrue(c.food().depositSeed(level, bed), "no layer");
            level.setBlock(bed, FungusCombBlock.ageOne(FungusCombBlock.ripenOne(level.getBlockState(bed))), 3);
        }
        h.assertTrue(g.putBack(level, bed, false), "no tip");
        for (var look : c.hooks().all(com.antcolonies.colony.ColonyHooks.LOOK_ON_LEAVING)) look.work(level);
        c.away().setOnForTests(true);
        c.away().setAwayForTests(true);
        c.food().takeCounted(false);
        h.assertTrue(g.oldKnown() == 2 && g.counted(level) == 1 && c.life().takeNurseFood(level)
                && !c.life().takeNurseFood(level), "safe tip unavailable or spent twice");
        var copy = Colony.load(c.save());
        copy.away().setAwayForTests(true);
        h.assertTrue(garden(copy).counted(level) == 0, "reload restored a consumed tip");
        h.succeed();
    }

    @GameTest(template = "arena", timeoutTicks = 300, skyAccess = true)
    public static void phase5GardenRemainingProvenance(GameTestHelper h) {
        var level = h.getLevel();
        var c = empty(h, false);
        var g = garden(c);
        var bed = c.food().foodSpots(level, c.random()).getFirst();
        for (int i = 0; i < 4; i++) {
            h.assertTrue(c.food().depositCarried(level, bed, c.food().harvestedPiece()), "no layer");
        }
        for (int i = 0; i < 12000 && g.available(level) < 2; i++) g.grow(level);
        h.assertTrue(g.available(level) == 2 && g.harvestTips() == 2, "need two marked tips, got " + g.harvestTips());
        for (var look : c.hooks().all(com.antcolonies.colony.ColonyHooks.LOOK_ON_LEAVING)) look.work(level);
        c.away().setOnForTests(true);
        c.away().setAwayForTests(true);
        boolean proved = g.nextHarvested(level);
        h.assertTrue(c.life().takeNurseFood(level), "failed to feed");
        h.assertTrue(proved && g.nextHarvested(level) && g.counted(level) == 1, "lost remaining tip");
        var copy = Colony.load(c.save());
        copy.away().setAwayForTests(true);
        var restored = garden(copy);
        h.assertTrue(restored.nextHarvested(level) && restored.counted(level) == 1
                && copy.life().takeNurseFood(level) && !restored.nextHarvested(level),
                "reload lost provenance or double counted tips");
        c.away().setAwayForTests(false);
        h.succeedWhen(() -> {
            h.assertTrue(c.ledger().nurseFood() == 0, "waiting settlement");
            h.assertTrue(g.available(level) == 1 && g.harvestTips() == 1 && g.nextHarvested(level)
                    && NurseFood.harvested(g.takeFoodAt(level, bed, false)) && g.counted(level) == 0,
                    "physical settlement lost or duplicated a verified portion");
        });
    }
}

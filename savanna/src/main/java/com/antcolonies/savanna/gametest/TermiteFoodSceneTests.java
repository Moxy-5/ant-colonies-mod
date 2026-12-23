package com.antcolonies.savanna.gametest;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import com.antcolonies.colony.ColonyManager;
import com.antcolonies.entity.AntLarvaEntity;
import com.antcolonies.gametest.TestClock;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.colony.FoodCycle;
import com.antcolonies.savanna.colony.LarvalStage;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.entity.TermiteWorkerEntity;
import com.antcolonies.savanna.registry.SavannaBlocks;
import com.antcolonies.savanna.sandbox.TermiteFoundingScene;
import com.antcolonies.savanna.sandbox.TermiteSandboxSession;
import com.antcolonies.savanna.sandbox.TermiteSandboxSession.Kind;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Separate the command/ownership check from the longer, unscripted food observations. */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public final class TermiteFoodSceneTests {
    @GameTest(template = "arena", timeoutTicks = 200, skyAccess = true)
    public static void trialFoodSceneReset(GameTestHelper h) {
        var level = h.getLevel();
        var session = TermiteSandboxSession.get(level);
        var origin = h.absolutePos(new BlockPos(32, 12, 32));
        h.assertTrue(session.scene() == null, "Expected a disposable arena");
        var scene = session.build(level, origin, Kind.SHORTAGE);
        try {
            var saved = session.save(new CompoundTag(), level.registryAccess());
            var resumed = TermiteSandboxSession.load(saved, level.registryAccess());
            h.assertTrue(resumed.visit(level, Kind.SHORTAGE).equals(scene)
                    && FoodCycle.active(resumed.colony(level)), "Lost the control on visit");
            saved.putString("kind", "founding");
            var forged = TermiteSandboxSession.load(saved, level.registryAccess());
            try {
                forged.clearForReset(level);
                h.fail("Mismatched scene authorized a reset");
            } catch (IllegalStateException expected) {
                h.assertTrue(session.visit(level, Kind.SHORTAGE).equals(scene)
                        && level.getBlockState(origin.south(6)).is(SavannaBlocks.DRY_GRASS.get()), "Edited old plot");
            }
            var growth = session.build(level, session.clearForReset(level), Kind.FOUNDING);
            h.assertTrue(!growth.colonyId().equals(scene.colonyId()) && FoodCycle.active(session.colony(level))
                    && level.getBlockState(origin.east(2).south(8)).is(SavannaBlocks.DRY_GRASS.get()), "No growth trial");
            var manager = ColonyManager.get(level);
            var valid = session.colony(level);
            var future = valid.save();
            future.getCompound("foodCycleTrial").putInt("format", 999);
            var rows = new ListTag();
            rows.add(future);
            var payload = new CompoundTag();
            payload.put("colonies", rows);
            var inactive = ColonyManager.loadForTests(payload);
            h.assertTrue(inactive.getColony(growth.colonyId()) == null && inactive.inactiveVersion(growth.colonyId())
                    && inactive.unreadCount() == 1
                    && inactive.save(new CompoundTag(), level.registryAccess()).getList("colonies", Tag.TAG_COMPOUND)
                            .getCompound(0).equals(future), "Future food trial became active or lost saved data");
            // No live colony is available in that case. Exercise the stale reference
            // refusal without swapping out the other tests' shared dimension manager.
            manager.removeColony(growth.colonyId());
            try {
                session.clearForReset(level);
                h.fail("Missing live colony authorized a reset");
            } catch (IllegalStateException expected) {
                h.assertTrue(session.colony(level) == null && level.getBlockState(origin.south(6)).is(SavannaBlocks.DRY_GRASS.get()),
                        "Unread data did not fail closed");
            } finally {
                manager.replaceForTests(valid);
            }
            var fork = session.build(level, session.clearForReset(level), Kind.FORK);
            h.assertTrue(!FoodCycle.active(session.colony(level)) && level.getBlockState(fork.patch(true)).is(Blocks.HAY_BLOCK),
                    "The food trial leaked into the fork");
        } finally {
            if (session.scene() != null) session.clearForReset(level);
        }
        h.succeed();
    }

    @GameTest(template = "arena", timeoutTicks = 36000, skyAccess = true)
    public static void trialFoodSceneShortage(GameTestHelper h) {
        observe(h, true, 35000);
    }

    @GameTest(template = "arena", timeoutTicks = 96000, skyAccess = true)
    public static void trialFoodSceneGrowth(GameTestHelper h) {
        observe(h, false, 95000);
    }

    private static void observe(GameTestHelper h, boolean shortage, int end) {
        var level = h.getLevel();
        TestClock.still(h, 0);
        var origin = h.absolutePos(new BlockPos(32, 12, 32));
        var id = TermiteFoundingScene.startFoodTrial(level, origin, UUID.randomUUID(), shortage);
        var colony = ColonyManager.get(level).getColony(id);
        var garden = colony.part(SavannaParts.FUNGUS_GARDEN).orElseThrow();
        var nutrition = FoodCycle.nutrition(colony);
        var food = colony.food();
        var sample = food.sampleForTests();
        var plants = food.plants(level).stream().filter(p -> level.getBlockState(p).is(SavannaBlocks.DRY_GRASS.get())).toList();
        int stock = plants.stream().mapToInt(p -> food.piecesOf(level.getBlockState(p))).sum();
        h.assertTrue(stock == (shortage ? 4 : 84) && plants.size() == stock / 4
                && plants.stream().noneMatch(colony.foodMap()::isKnown)
                && FoodCycle.active(colony) && !FoodCycle.processing(colony)
                && garden.countCombLayers(level) == 0 && garden.available(level) == 0
                && food.getFood() == 0 && colony.getCount(TermiteWorkerEntity.CASTE) == 0
                && colony.brood().countBrood(level) == 0, "Expected two founders, dry grass and no stores");
        for (var room : colony.nest().getGardens(level).stream().limit(3).toList())
            h.assertTrue(room.cells().stream().allMatch(p -> level.getBlockState(p).is(Blocks.DIRT)
                    && level.getBlockState(p.above()).is(Blocks.GLASS) && level.getBlockState(p.above(2)).is(Blocks.GLASS)),
                    "Pre-dug garden or opaque window");
        var plot = new AABB(origin).inflate(15);
        var run = shortage ? "B" : "F";
        SavannaMod.LOGGER.info("[food-scene {}] seed={} colony={} origin={} stock={} initial layers=0 tips=0",
                run, level.getSeed(), id, origin.toShortString(), stock);
        h.onEachTick(new Runnable() {
            int cuts, deposits, meals, grown, regrowth;
            final Set<BlockPos> bare = new HashSet<>();
            final Set<UUID> inbound = new HashSet<>();
            UUID carrier;
            boolean received, five;
            AntLarvaEntity watched;
            int fed = -1;
            UUID adult;

            @Override
            public void run() {
                long tick = h.getTick();
                int count = colony.getCount(TermiteWorkerEntity.CASTE);
                if (count == 5 && !five && colony.nest().isEntranceOpen(level)) {
                    var majors = level.getEntitiesOfClass(TermiteWorkerEntity.class, plot,
                            w -> id.equals(w.getColonyId()) && w.secondWorkerForm());
                    h.assertTrue(majors.size() == 2, "Expected three minors and two majors");
                    five = true;
                    SavannaMod.LOGGER.info("[food-scene {}] t={} five=3+2 exit=open", run, tick);
                }
                for (var p : plants) {
                    if (!level.getBlockState(p).is(SavannaBlocks.DRY_GRASS.get())) bare.add(p);
                    else if (bare.remove(p)) regrowth++;
                }
                if (sample.cuts != cuts || sample.deposits != deposits) {
                    var loaded = level.getEntitiesOfClass(TermiteWorkerEntity.class, plot,
                            w -> id.equals(w.getColonyId()) && w.isCarryingSeed());
                    if (deposits == 0 && sample.deposits == 1) {
                        var emptied = inbound.stream().filter(u -> level.getEntity(u) instanceof TermiteWorkerEntity worker
                                && !worker.isCarryingSeed()).toList();
                        if (emptied.size() == 1) carrier = emptied.getFirst();
                        received = carrier != null && garden.harvestLayers() == 1 && garden.countCombLayers(level) == 1
                                && garden.getCombs(level).size() == 1;
                    }
                    if (sample.deposits == 0) loaded.forEach(w -> inbound.add(w.getUUID()));
                    cuts = sample.cuts;
                    deposits = sample.deposits;
                    SavannaMod.LOGGER.info("[food-scene {}] t={} cut={} loads={} deposit={} firstCarrier={} received={} beds={}",
                            run, tick, cuts, loaded.stream().map(w -> w.getUUID() + "@" + w.blockPosition().toShortString()).toList(),
                            deposits, carrier, received, garden.getCombs(level));
                }
                h.assertTrue(deposits <= cuts && cuts <= stock + 4 * regrowth, "More transfers than supplied pieces");
                boolean served = meals != FoodCycle.acceptedHarvestBroodMeals(colony);
                if (served) {
                    meals = FoodCycle.acceptedHarvestBroodMeals(colony);
                    if (watched == null) {
                        watched = level.getEntitiesOfClass(AntLarvaEntity.class, plot, l -> id.equals(l.getColonyId())
                                && l.commitment() != null && l.commitment().id().equals(nutrition.firstBrood()))
                                .stream().findFirst().orElse(null);
                    }
                }
                if (watched != null && fed != watched.getFed()) {
                    fed = watched.getFed();
                    SavannaMod.LOGGER.info("[food-scene {}] t={} young={} fed={}/{} size={} pos={}", run, tick,
                            watched.commitment(), fed, watched.getMeal(), LarvalStage.of(watched), watched.blockPosition());
                }
                // A new adult has a new UUID. Correlate the first observation after the
                // full worker larva vanished with exactly one newborn in its place.
                if (watched != null && watched.isRemoved() && watched.isFull() && watched.getGrowsIntoNumber() == 0) {
                    var births = level.getEntitiesOfClass(TermiteWorkerEntity.class, plot, w -> id.equals(w.getColonyId())
                            && w.getGrownUpAt() >= level.getGameTime() - 1 && w.distanceToSqr(watched) < 0.25);
                    h.assertTrue(births.size() == 1, "Could not identify the worker replacing " + watched.commitment());
                    adult = births.getFirst().getUUID();
                }
                boolean done = tick >= end || adult != null;
                if (done || served || tick % 5000 == 0 || grown != garden.getNodulesGrown()
                        || meals > 0 && tick % 1000 == 0) {
                    grown = garden.getNodulesGrown();
                    if (served || done) {
                        SavannaMod.LOGGER.info("[food-scene {}] t={} harvestLayers={} markedTips={} youngNow={}", run,
                                tick, garden.harvestLayers(), garden.harvestTips(), colony.brood().getLarvae(level).stream()
                                        .map(y -> y.commitment() + ":" + y.getFed() + "/" + y.getMeal()).toList());
                    }
                    SavannaMod.LOGGER.info("[food-scene {}] t={} cuts={} deposits={} regrownTufts={} layers={} tips={} grown={} lost={} "
                            + "crumbled={} queen={} king={} brood={} verified={} young={} adult={} workers={} eggs={} complete={}",
                            run, tick, cuts, deposits, regrowth, garden.countCombLayers(level), garden.available(level), grown,
                            garden.getNodulesLost(), garden.getLayersCrumbled(), nutrition.queenMeals(), nutrition.kingMeals(),
                            nutrition.broodMeals(), meals, nutrition.firstBrood(), adult, count, colony.queenCare().getEggsLaid(), done);
                }
                if (!done) return;
                h.assertTrue(five && received && deposits > 0 && cuts > 0, "No natural five or first physical delivery");
                if (shortage) h.assertTrue(regrowth == 0 && adult == null && count <= 5, "Unexplained extra growth");
                else h.assertTrue(meals > 0 && adult != null, "No verified first harvest-fed worker reached adulthood; see trace");
                h.succeed();
            }
        });
    }
}

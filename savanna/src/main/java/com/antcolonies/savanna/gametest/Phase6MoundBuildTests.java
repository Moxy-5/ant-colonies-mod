package com.antcolonies.savanna.gametest;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.antcolonies.colony.AwayLife;
import com.antcolonies.colony.AwayReport;
import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyHooks;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.ColonyRole;
import com.antcolonies.colony.Nest;
import com.antcolonies.entity.goal.DigGoal;
import com.antcolonies.gametest.TestClock;
import com.antcolonies.nav.Foothold;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.SavannaSpecies;
import com.antcolonies.savanna.block.TermiteMoundBlock;
import com.antcolonies.savanna.block.TermiteRampBlock;
import com.antcolonies.savanna.block.TermiteTunnelBlock;
import com.antcolonies.savanna.block.MoundSoil;
import com.antcolonies.savanna.colony.DeadMounds;
import com.antcolonies.savanna.colony.MatabeleNest;
import com.antcolonies.savanna.colony.Mound;
import com.antcolonies.savanna.colony.MoundPlan;
import com.antcolonies.savanna.colony.MoundGrowth;
import com.antcolonies.savanna.colony.MoundReach;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.command.MatabeleCommands;
import com.antcolonies.savanna.entity.MatabeleQueenEntity;
import com.antcolonies.savanna.entity.TermiteWorkerEntity;
import com.antcolonies.savanna.entity.goal.ShapeMoundGoal;
import com.antcolonies.savanna.registry.SavannaBlocks;
import com.antcolonies.savanna.sandbox.TermiteGrowthScene;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.StairsShape;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@EventBusSubscriber(modid = SavannaMod.MODID)
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class Phase6MoundBuildTests {
    /** Prepared mature founding chamber and workers; no supplied pellets, mound cells or forced AI. */
    @GameTest(template = "arena", timeoutTicks = 18000, skyAccess = true)
    public static void phase6BuildersPressOpenRing(GameTestHelper h) {
        var level = h.getLevel();
        TestClock.still(h, 0);
        var origin = h.absolutePos(new BlockPos(32, 14, 32));
        var id = TermiteGrowthScene.start(level, origin, UUID.randomUUID(), true, 42L);
        var colony = ColonyManager.get(level).getColony(id);
        Mound mound = colony.part(SavannaParts.MOUND).orElseThrow();
        var parts = mound.partsNow(level);
        h.assertTrue(mound.getStage(level) == 1 && parts.size() == 9 && parts.get(origin) == MoundPlan.Part.OPEN,
                "The proposed stage one is not an open 3x3 ring");
        Set<BlockPos> ring = new HashSet<>(parts.keySet());
        ring.remove(origin);
        for (BlockPos pos : ring) {
            h.assertTrue(onRing(origin, pos) && layers(level.getBlockState(pos)) == 0
                    && TermiteMoundBlock.canStartAt(level, pos), "Ring has prebuilt soil, bad coordinates or no support " + pos);
        }

        var plot = new AABB(origin).inflate(14);
        Set<UUID> seenWithSoil = new HashSet<>();
        int[] presses = {0};
        mound.observePhase6PressForTests(press -> {
            h.assertTrue(ring.contains(press.at()) && layers(press.after()) == layers(press.before()) + 1,
                    "Unexpected ring destination or layer delta");
            h.assertTrue(level.getEntity(press.worker()) instanceof TermiteWorkerEntity w
                    && id.equals(w.getColonyId()) && !w.isCarrying() && seenWithSoil.contains(press.worker())
                    && MoundReach.isHollowInside(level, colony, press.from()), "No observed in-shaft carrier payment for the press");
            presses[0]++;
            SavannaMod.LOGGER.info("[p6-ring] tick={} seed=42 worker={} from={} target={} layer={} total={}",
                    h.getTick(), press.worker(), press.from().subtract(origin), press.at().subtract(origin), layers(press.after()), presses[0]);
        });
        h.onEachTick(() -> {
            level.getEntitiesOfClass(TermiteWorkerEntity.class, plot, w -> id.equals(w.getColonyId()) && w.getCarriedBlock() != null)
                    .forEach(w -> seenWithSoil.add(w.getUUID()));
            h.assertTrue(level.isEmptyBlock(origin), "The center of the ring must stay open");
            int layers = ring.stream().mapToInt(p -> layers(level.getBlockState(p))).sum();
            h.assertTrue(layers == presses[0], "The world changed without a physical press: " + layers + " vs " + presses[0]);
            if (h.getTick() % 2000 == 0) {
                SavannaMod.LOGGER.info("[p6-ring] t={} presses={} carriers={} allowance={} activeWorkers={} spots={}",
                        h.getTick(), layers, seenWithSoil.size(), mound.getAllowance(level),
                        colony.getCount(TermiteWorkerEntity.CASTE), mound.getBuildSpots(level).size());
            }
            if (layers == 40) {
                h.assertTrue(ring.stream().allMatch(p -> layers(level.getBlockState(p)) == TermiteMoundBlock.FINISHED),
                        "Forty presses did not finish precisely these eight cells");
                mound.observePhase6PressForTests(null);
                h.succeed();
            }
        });
    }

    /** Malformed trial companions must remain unread, exactly preserved, rather than borrow the legacy mound. */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void phase6MoundCompanionsQuarantine(GameTestHelper h) {
        var level = h.getLevel();
        var origin = h.absolutePos(new BlockPos(32, 14, 32));
        var manager = ColonyManager.get(level);
        var id = UUID.randomUUID();
        var colony = manager.createTrial(SavannaSpecies.MACROTERMES, id, UUID.randomUUID(), origin, SavannaParts.TERMITE_TRIAL);
        try {
            h.assertTrue(!Colony.load(colony.save()).nest().phase6Active(), "A true legacy mound must load");
            colony.nest().configurePhase6Trial(true, 42L);
            var known = colony.save();
            var validDig = new CompoundTag();
            validDig.putLong("pos", origin.below().asLong());
            validDig.putInt("count", 3);
            var validList = new ListTag();
            validList.add(validDig);
            known.put("phase6MoundPartialDigs", validList);
            var restored = Colony.load(known);
            h.assertTrue(restored.nest().phase6Cathedral() && validList.equals(restored.save().get("phase6MoundPartialDigs")),
                    "A sound trial mound and its partial source must load intact");
            for (int i = 0; i < 13; i++) {
                var broken = known.copy();
                var digs = broken.getList("phase6MoundPartialDigs", Tag.TAG_COMPOUND);
                switch (i) {
                    case 0 -> broken.remove(Nest.PHASE6_KEY);
                    case 1 -> broken.remove("phase6MoundSeed");
                    case 2 -> broken.remove("phase6MoundCathedral");
                    case 3 -> broken.putInt("phase6MoundSeed", 42);
                    case 4 -> broken.putLong("phase6MoundSeed", 43L);
                    case 5 -> broken.putInt("phase6MoundCathedral", 1);
                    case 6 -> broken.putByte("phase6MoundCathedral", (byte) 2);
                    case 7 -> broken.putBoolean("phase6MoundCathedral", false);
                    case 8 -> digs.add(validDig.copy());
                    case 9 -> digs.getCompound(0).putInt("count", 6);
                    case 10 -> digs.getCompound(0).putInt("pos", 0);
                    case 11 -> {
                        var wrongElements = new ListTag();
                        wrongElements.add(StringTag.valueOf("invalid"));
                        broken.put("phase6MoundPartialDigs", wrongElements);
                    }
                    case 12 -> broken.putInt("phase6MoundFutureCompanion", 17);
                    default -> throw new AssertionError(i);
                }
                broken.putString("futureUnrelatedState", "preserve exactly");
                var world = new CompoundTag();
                var records = new ListTag();
                records.add(broken);
                world.put("colonies", records);
                var held = ColonyManager.loadForTests(world);
                var again = held.save(new CompoundTag(), level.registryAccess()).getList("colonies", Tag.TAG_COMPOUND);
                h.assertTrue(held.getColony(id) == null && held.inactiveVersion(id)
                        && held.unreadCount() == 1 && again.size() == 1 && broken.equals(again.getCompound(0)),
                        "Malformed trial mound became active or changed (case " + i + ")");
            }
            h.succeed();
        } finally {
            manager.removeColony(id);
        }
    }

    /** A controlled shaft source is left by catch-up, then completed by actual bites without role/pathfinding variance. */
    @GameTest(template = "arena", timeoutTicks = 1200, skyAccess = true)
    public static void phase6AwayWaitsForOwnedSoil(GameTestHelper h) {
        var level = h.getLevel();
        TestClock.still(h, 12); // working by day prevents the selected digger substituting a night's hole-opening job

        var origin = h.absolutePos(new BlockPos(32, 14, 32));
        var id = TermiteGrowthScene.start(level, origin, UUID.randomUUID(), true, 42L);
        var colony = ColonyManager.get(level).getColony(id);
        var mound = colony.part(SavannaParts.MOUND).orElseThrow();
        var workers = level.getEntitiesOfClass(TermiteWorkerEntity.class, new AABB(origin).inflate(14), w -> id.equals(w.getColonyId()));
        workers.forEach(w -> w.setNoAi(true));
        h.assertTrue(!workers.isEmpty() && !colony.isFounding(), "Needs an established colony with real diggers");
        var source = origin.below();
        h.assertTrue(level.setBlockAndUpdate(source, Blocks.DIRT.defaultBlockState())
                && source.equals(colony.nest().findDigTarget(level)), "Controlled source is not the next native shaft dig");
        var carrier = workers.getFirst();
        h.assertTrue(mound.takePellet(level, source, carrier.getUUID()), "Could not reserve a real first pellet");
        carrier.setCarriedBlock(Blocks.DIRT.defaultBlockState());
        colony.nest().addDigProgress(source, 1.0F / (12.0F * level.getBlockState(source).getDestroySpeed(level, source)));
        long work = 8_000;
        colony.away().setOnForTests(true);
        colony.away().setAwayForTests(false);
        colony.population().setOnForTests(false);
        colony.population().setViewersForTests(List.of());
        colony.building().setWorkForTests(work);
        h.assertTrue(colony.away().nestLoaded(level) && colony.away().isHere(level)
                && !willDigAway(level, colony, source) && willDigAway(level, colony, source.below()),
                "Away work should wait on the partial source only");
        h.runAfterDelay(40, () -> {
            h.assertTrue(level.getBlockState(source).is(Blocks.DIRT) && !willDigAway(level, colony, source)
                    && colony.building().work() == work && colony.away().report().get(AwayReport.What.DUG) == 0
                    && carrier.getCarriedBlock() != null, "Catch-up consumed an already owned soil source");
            // Clear only the test's artificial time credit. A paused real worker did not choose
            // to approach this rebuilt shaft from above, so isolate the real DigGoal lifecycle.
            colony.building().setWorkForTests(0);
            SavannaMod.LOGGER.info("[p6-owned-soil] tick={} source={} catch-up waited; original pellet still carried by {}",
                    h.getTick(), source.subtract(origin), carrier.getUUID());
        });
        h.onEachTick(new Runnable() {
            final Set<UUID> paid = new HashSet<>(Set.of(carrier.getUUID()));
            int next = 1;
            DigGoal goal;
            TermiteWorkerEntity digger;
            boolean started;

            @Override
            public void run() {
                if (h.getTick() <= 40) return;
                if (goal == null) {
                    h.assertTrue(next < workers.size(), "Too many workers took soil from the same source");
                    digger = workers.get(next++);
                    digger.moveTo(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5, 0, 0);
                    goal = new DigGoal(digger, () -> true);
                    started = false;
                }
                if (!started) {
                    if (!goal.canUse()) return;
                    goal.start();
                    started = true;
                }
                h.assertTrue(goal.canContinueToUse(), "Digger lost access to the controlled source before biting");
                goal.tick();
                if (digger.getCarriedBlock() != null) {
                    h.assertTrue(paid.add(digger.getUUID()) && paid.size() <= 5, "A source paid more than five pellets");
                    goal.stop();
                    // Retain every load, but clear the top face for the next controlled digger.
                    digger.moveTo(origin.getX() + 3.5, origin.getY(), origin.getZ() + 0.5 + paid.size(), 0, 0);
                    goal = null;
                }
                if (level.isEmptyBlock(source)) {
                    if (goal != null) goal.stop();
                    h.assertTrue(willDigAway(level, colony, source) && paid.size() == 5
                            && workers.stream().filter(w -> w.getCarriedBlock() != null).count() == 5,
                            "Physical completion did not clear the source record with exactly five retained pellets");
                    SavannaMod.LOGGER.info("[p6-owned-soil] tick={} source={} controlled real DigGoal completion; retained={}",
                            h.getTick(), source.subtract(origin), paid.size());
                    h.succeed();
                }
            }
        });
    }

    /** Prepared actors and loads: exercise the same final commit as the autonomous worker. */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void phase6BuildRejectsHazardsAndReleasesCargo(GameTestHelper h) {
        var level = h.getLevel();
        TestClock.still(h, 0);
        var origin = h.absolutePos(new BlockPos(32, 14, 32));
        var id = TermiteGrowthScene.start(level, origin, UUID.randomUUID(), true, 42L);
        var c = ColonyManager.get(level).getColony(id);
        var mound = c.part(SavannaParts.MOUND).orElseThrow();
        var ants = ringWorkers(level, c);
        ants.forEach(w -> w.setNoAi(true));
        var builder = ants.get(0);
        var rival = ants.get(1);
        var stand = origin.below();
        var hold = new Foothold(stand, Direction.EAST);
        for (var w : List.of(builder, rival)) {
            w.moveTo(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5, 0, 0);
            w.getNavigator().restoreHold(hold, 0);
            h.assertTrue(mound.takePellet(level, origin.offset(3, -1, 1), w.getUUID()), "Could not fund prepared load");
            w.setCarriedBlock(Blocks.DIRT.defaultBlockState());
        }
        var spot = mound.pickBuildSpot(level, builder);
        h.assertTrue(spot != null && onRing(origin, spot) && mound.phase6Press(level, rival, spot, null, null) == null
                && rival.isCarrying() && layers(level.getBlockState(spot)) == 0, "Rival paid without owning the claim");
        rival.moveTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, 0, 0);
        h.assertTrue(mound.phase6Press(level, builder, spot, null, null) == null && builder.isCarrying()
                && layers(level.getBlockState(spot)) == 0, "Occupied target spent the pellet");
        var retreat = origin.offset(3, 0, -4);
        rival.moveTo(retreat.getX() + 0.5, retreat.getY(), retreat.getZ() + 0.5, 0, 0);
        var beneath = spot.below();
        BlockState prior = level.getBlockState(beneath);
        var wet = SavannaBlocks.TERMITE_MOUND.get().defaultBlockState()
                .setValue(TermiteMoundBlock.LAYERS, TermiteMoundBlock.FINISHED).setValue(MoundSoil.AGE, 0);
        level.setBlockAndUpdate(beneath, wet);
        h.assertTrue(mound.phase6Press(level, builder, spot, null, null) == null && builder.isCarrying()
                && layers(level.getBlockState(spot)) == 0, "Wet footing was treated as a set support");
        level.setBlockAndUpdate(beneath, prior);

        var down = stand.below();
        h.assertTrue(level.isEmptyBlock(down), "Expected usable lower shaft");
        level.setBlockAndUpdate(down, Blocks.STONE.defaultBlockState());
        h.assertTrue(mound.phase6Press(level, builder, spot, null, null) == null && builder.isCarrying()
                && layers(level.getBlockState(spot)) == 0, "Press spent a pellet with the only home route cut");
        level.setBlockAndUpdate(down, Blocks.AIR.defaultBlockState());
        h.assertTrue(mound.phase6Press(level, builder, spot, null, null) != null && !builder.isCarrying()
                && layers(level.getBlockState(spot)) == 1, "Reopened site did not commit a single real pellet");
        var drops = new AABB(origin).inflate(14);
        int before = dirtDrops(level, drops);
        rival.hurt(level.damageSources().generic(), 10000);
        builder.hurt(level.damageSources().generic(), 10000);
        h.assertTrue(!rival.isAlive() && !builder.isAlive() && !rival.isCarrying()
                && dirtDrops(level, drops) == before + 1 && layers(level.getBlockState(spot)) == 1,
                "Death before vs after the press did not yield exactly one loose pellet and one fixed layer");
        var drop = level.getEntitiesOfClass(ItemEntity.class, drops, e -> id.equals(AwayLife.phase6PelletOwner(e))).stream()
                .findFirst().orElseThrow();
        var clone = net.minecraft.world.entity.EntityType.ITEM.create(level);
        clone.load(drop.saveWithoutId(new CompoundTag()));
        h.assertTrue(id.equals(AwayLife.phase6PelletOwner(clone)) && id.equals(clone.getTarget())
                && ItemStack.isSameItemSameComponents(clone.getItem(), new ItemStack(Items.DIRT)),
                "The dropped item entity must carry persistent cleanup ownership but its dirt stack remains plain");
        SavannaMod.LOGGER.info("[p6-build-hazards] rival={}, builder={}, refused unowned/occupied/wet/closed-return; reopening paid 1 layer, two deaths dropped 1 owner-tagged plain stack",
                rival.getUUID(), builder.getUUID());
        h.succeed();
    }

    /** Controlled disconnected interior body: inside classification cannot certify a safe seal. */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void phase6ApertureDefersNearStrandedWorker(GameTestHelper h) {
        var level = h.getLevel();
        TestClock.still(h, 0);
        var origin = h.absolutePos(new BlockPos(32, 14, 32));
        var id = TermiteGrowthScene.start(level, origin, UUID.randomUUID(), true, 42L);
        var c = ColonyManager.get(level).getColony(id);
        var mound = c.part(SavannaParts.MOUND).orElseThrow();
        var workers = ringWorkers(level, c);
        for (var w : workers) {
            w.setNoAi(true);
            w.moveTo(origin.getX() + 12.5, origin.getY(), origin.getZ() + 1.5, 0, 0);
        }
        var builder = workers.get(0);
        var patient = workers.get(1);
        var stand = origin.below(2);
        var tunnel = origin.east();
        level.setBlockAndUpdate(tunnel, SavannaBlocks.TERMITE_TUNNEL.get().defaultBlockState());
        for (var side : Direction.values()) level.setBlockAndUpdate(stand.relative(side), Blocks.STONE.defaultBlockState());
        patient.moveTo(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5, 0, 0);
        patient.getNavigator().restoreHold(new Foothold(stand, Direction.EAST), 0);
        h.assertTrue(c.nest().isInside(level, stand) && !c.nest().isInside(level, tunnel.east()),
                "Expected a physically disconnected but catalogued interior and an exterior window");
        h.assertTrue(mound.phase6OpenWindow(level, builder, tunnel, Direction.EAST, 120), "Could not prepare work aperture");
        mound.phase6ReleaseWindow(level, builder, tunnel, Direction.EAST);
        var east = TermiteTunnelBlock.OPEN.get(Direction.EAST);
        h.assertTrue(level.getBlockState(tunnel).getValue(east), "An inside worker with no verified alternative was ignored");
        patient.moveTo(origin.getX() + 12.5, origin.getY(), origin.getZ() + 2.5, 0, 0);
        h.assertTrue(mound.phase6OpenWindow(level, builder, tunnel, Direction.EAST, 120), "Could not reacquire a released aperture");
        mound.phase6ReleaseWindow(level, builder, tunnel, Direction.EAST);
        h.assertTrue(!level.getBlockState(tunnel).getValue(east), "An unoccupied aperture did not settle");
        SavannaMod.LOGGER.info("[p6-aperture] interior={} worker={} deferred; local worker moved clear and aperture closed",
                stand.subtract(origin), patient.getUUID());
        h.succeed();
    }

    private static int dirtDrops(ServerLevel level, AABB area) {
        return level.getEntitiesOfClass(ItemEntity.class, area, e -> e.getItem().is(Items.DIRT))
                .stream().mapToInt(e -> e.getItem().getCount()).sum();
    }

    /**
     * Prepared 13-stage Variant 6, not a replay of the planner trace. Break only the target work
     * cells and let the existing builder goals choose, travel, carve, press and withdraw.
     */
    @GameTest(template = "arena", timeoutTicks = 6000, skyAccess = true)
    public static void phase6MatureJobsFromInside(GameTestHelper h) {
        var level = h.getLevel();
        TestClock.still(h, 0);
        var origin = h.absolutePos(new BlockPos(32, 14, 32));
        var id = TermiteGrowthScene.start(level, origin, UUID.randomUUID(), true, 42L);
        var c = ColonyManager.get(level).getColony(id);
        var mound = c.part(SavannaParts.MOUND).orElseThrow();
        var workers = ringWorkers(level, c);
        h.assertTrue(workers.size() >= 8, "Prepared scene has too few workers");
        for (var w : workers) w.setNoAi(true);
        mound.buildInstantly(level, 13);
        var carveFrom = origin.offset(-3, 0, 2);
        var tunnel = origin.offset(-3, 0, 3);
        var ramp = origin.offset(-3, 1, 3);
        var cap = origin.above(12);
        var parts = mound.partsNow(level);
        h.assertTrue(mound.getStage(level) == 13 && parts.get(tunnel) == MoundPlan.Part.TUNNEL
                && parts.get(ramp) == MoundPlan.Part.RAMP && parts.get(cap) == MoundPlan.Part.MOUTH
                && level.getBlockState(cap).is(SavannaBlocks.TERMITE_COMPACT_MOUTH.get()), "Wrong mature seeded plan");
        var settledSoil = SavannaBlocks.TERMITE_MOUND.get().defaultBlockState()
                .setValue(TermiteMoundBlock.LAYERS, TermiteMoundBlock.FINISHED).setValue(MoundSoil.AGE, 3);
        level.setBlockAndUpdate(tunnel, settledSoil);
        level.setBlockAndUpdate(ramp, Blocks.AIR.defaultBlockState());
        h.assertTrue(mound.shaping().shapeJobAt(level, tunnel) == MoundGrowth.Job.CARVE
                && level.getBlockState(carveFrom).is(SavannaBlocks.TERMITE_TUNNEL.get()), "Expected job 456 at the real tunnel face");

        h.onEachTick(new Runnable() {
            final Set<Integer> ascent = new HashSet<>();
            final Set<Integer> descent = new HashSet<>();
            TermiteWorkerEntity builder;
            int phase;
            long phaseStarted;
            boolean shapingFromInside;
            boolean reachedFlankWindow;
            long blockedAt = -1;
            BlockState originalSpire;
            boolean reopened;
            final BlockPos cut = origin.above(10);
            final BlockPos repair = origin.offset(1, 0, 1);

            @Override
            public void run() {
                if (builder == null) {
                    // The chamber/workforce is prepared; actual game retirement/age assignment chooses a minor builder.
                    builder = workers.stream().filter(w -> !w.secondWorkerForm() && w.hasRole(ColonyRole.BUILDER)).findFirst().orElse(null);
                    if (builder == null) return;
                    for (var w : workers) if (w != builder) {
                        w.moveTo(origin.getX() + 13.5, origin.getY(), origin.getZ() + 12.5, 0, 0);
                    }
                    putInChannel(builder, carveFrom);
                    builder.setNoAi(false);
                    phaseStarted = h.getTick();
                    SavannaMod.LOGGER.info("[p6-mature] prepared seed=42 stage=13 worker={} no full trajectory claimed", builder.getUUID());
                    return;
                }
                h.assertTrue(builder.isAlive(), "The working minor died");
                var nav = builder.getNavigator();
                var at = nav.getFoothold();
                var evidence = mound.lastPhase6Press();
                switch (phase) {
                    case 0 -> {
                        if (at != null && at.isChannel() && at.cell().equals(carveFrom) && builder.runsGoal(ShapeMoundGoal.class))
                            shapingFromInside = true;
                        if (!level.getBlockState(tunnel).is(SavannaBlocks.TERMITE_TUNNEL.get())) break;
                        h.assertTrue(shapingFromInside && !builder.isCarrying(), "456 must be an unladen shaping job from the inside");
                        SavannaMod.LOGGER.info("[p6-mature] job=456 t={} worker={} from={} carve={}", h.getTick(), builder.getUUID(),
                                carveFrom.subtract(origin), tunnel.subtract(origin));
                        fundPreparedPellet(h, mound, origin.offset(7, -2, 0), builder);
                        phaseStarted = h.getTick();
                        phase++;
                    }
                    case 1 -> {
                        if (at != null && at.equals(Foothold.channel(tunnel))
                                && level.getBlockState(tunnel).getValue(TermiteTunnelBlock.OPEN.get(Direction.UP))
                                && builder.getCarriedBlock() != null) reachedFlankWindow = true;
                        if (evidence == null) break;
                        var now = level.getBlockState(ramp);
                        h.assertTrue(reachedFlankWindow && evidence.worker().equals(builder.getUUID()) && evidence.at().equals(ramp)
                                && evidence.from().equals(tunnel) && !builder.isCarrying() && now.is(SavannaBlocks.TERMITE_RAMP.get())
                                && now.getValue(TermiteRampBlock.FACING) == Direction.EAST
                                && now.getValue(TermiteRampBlock.SHAPE) == StairsShape.OUTER_LEFT,
                                "457 was not a paid overhead east/outer-left ramp from the carved tunnel");
                        SavannaMod.LOGGER.info("[p6-mature] job=457 t={} worker={} from={} ramp={} cargo=one-to-zero",
                                h.getTick(), builder.getUUID(), tunnel.subtract(origin), ramp.subtract(origin));
                        phaseStarted = h.getTick();
                        phase++;
                    }
                    case 2 -> {
                        if (at == null || at.cell().equals(tunnel) || !nav.isDone() || !c.nest().isInside(level, at.cell())) break;
                        SavannaMod.LOGGER.info("[p6-mature] withdrew from 457 at {} onto {}", h.getTick(), at.cell().subtract(origin));
                        // Prepare the final missing piece only after the prior withdrawal. Put the worker in
                        // the shaft below the mound; the existing route/build goals must do the whole climb.
                        level.setBlockAndUpdate(cap, Blocks.AIR.defaultBlockState());
                        var shaft = origin.below();
                        builder.moveTo(shaft.getX() + 0.55, shaft.getY() + 0.20, shaft.getZ() + 0.5, 0, 0);
                        nav.restoreHold(new Foothold(shaft, Direction.EAST), 0);
                        fundPreparedPellet(h, mound, origin.offset(8, -2, 0), builder);
                        phaseStarted = h.getTick();
                        phase++;
                    }
                    case 3 -> {
                        trackAxial(origin, at, ascent);
                        if (blockedAt < 0 && at != null && at.equals(Foothold.channel(cap.below()))
                                && builder.getCarriedBlock() != null) {
                            h.assertTrue(level.isEmptyBlock(cap), "Cap was paid before the interruption could be injected");
                            originalSpire = level.getBlockState(cut);
                            level.setBlockAndUpdate(cut, Blocks.STONE.defaultBlockState());
                            blockedAt = h.getTick();
                        }
                        if (blockedAt >= 0 && !reopened) {
                            h.assertTrue(level.isEmptyBlock(cap) && builder.getCarriedBlock() != null,
                                    "The cap spent the original pellet without the only inward route");
                            if (h.getTick() - blockedAt < 36) break;
                            level.setBlockAndUpdate(cut, originalSpire);
                            reopened = true;
                            SavannaMod.LOGGER.info("[p6-mature] cap from inside held the original pellet for 36 ticks with inward spire leg blocked, then path reopened");
                        }
                        if (evidence == null || !evidence.at().equals(cap)) break;
                        h.assertTrue(reopened && evidence.worker().equals(builder.getUUID()) && evidence.from().equals(cap.below())
                                && level.getBlockState(cap).is(SavannaBlocks.TERMITE_COMPACT_MOUTH.get()) && level.isEmptyBlock(cap.above())
                                && !builder.isCarrying() && ascent.containsAll(Set.of(7, 8, 9, 10, 11)),
                                "458 was not a paid compact cap from inside after climbing the shaft/spires");
                        SavannaMod.LOGGER.info("[p6-mature] job=458 t={} worker={} from={} cap={} inside ascent tiers={} cargo=one-to-zero",
                                h.getTick(), builder.getUUID(), cap.below().subtract(origin), cap.subtract(origin), ascent);
                        phaseStarted = h.getTick();
                        phase++;
                    }
                    case 4 -> {
                        trackAxial(origin, at, descent);
                        h.assertTrue(builder.getY() < cap.getY() + 0.01, "The builder exited on top of the cap instead of withdrawing");
                        if (at == null || at.cell().getY() >= origin.getY() || !nav.isDone()) break;
                        h.assertTrue(descent.containsAll(Set.of(7, 8, 9, 10)) && c.nest().isInside(level, at.cell()),
                                "Cap builder did not actually descend the same interior channel");
                        h.assertTrue(level.getBlockState(cap).getValue(MoundSoil.AGE) < TermiteMoundBlock.OLDEST,
                                "Fresh cap was already old before controlled drying");
                        mound.dryForTests(level, 24000L * 14L);
                        h.assertTrue(level.getBlockState(cap).getValue(MoundSoil.AGE) >= 1, "The paid compact cap did not set");
                        SavannaMod.LOGGER.info("[p6-mature] cap withdrew to {} through tiers {} t={}, controlled dry-weather ageing set the cap",
                                at.cell().subtract(origin), descent, h.getTick());
                        var wall = level.getBlockState(repair);
                        h.assertTrue(parts.get(repair) == MoundPlan.Part.WALL && layers(wall) == TermiteMoundBlock.FINISHED,
                                "The mature repair cell is not sound");
                        level.setBlockAndUpdate(repair, wall.setValue(TermiteMoundBlock.LAYERS, TermiteMoundBlock.FINISHED - 1));
                        fundPreparedPellet(h, mound, origin.offset(9, -2, 0), builder);
                        phaseStarted = h.getTick();
                        phase++;
                    }
                    case 5 -> {
                        if (evidence == null || !evidence.at().equals(repair)) break;
                        h.assertTrue(evidence.worker().equals(builder.getUUID())
                                && layers(evidence.before()) == 4 && layers(evidence.after()) == 5
                                && layers(level.getBlockState(repair)) == 5 && !builder.isCarrying(),
                                "Repair did not make one paid replacement layer");
                        SavannaMod.LOGGER.info("[p6-mature] repaired a worn wall layer t={} worker={} target={} paid one",
                                h.getTick(), builder.getUUID(), repair.subtract(origin));
                        h.succeed();
                    }
                    default -> throw new AssertionError(phase);
                }
                if (h.getTick() - phaseStarted >= 900 && (h.getTick() - phaseStarted) % 300 == 0)
                    SavannaMod.LOGGER.info("[p6-mature] waiting phase={} t={} footing={} nav={} goals={} cargo={} ramp={} cap={}",
                            phase, h.getTick(), at, nav.isDone(), builder.runningGoals(), builder.isCarrying(),
                            level.getBlockState(ramp), level.getBlockState(cap));
            }
        });
    }

    private static void putInChannel(TermiteWorkerEntity actor, BlockPos channel) {
        actor.moveTo(channel.getX() + 0.5, channel.getY() + 0.45, channel.getZ() + 0.5, 0, 0);
        actor.getNavigator().restoreHold(Foothold.channel(channel), 0);
    }

    private static void trackAxial(BlockPos center, Foothold at, Set<Integer> tiers) {
        if (at != null && at.isChannel() && at.cell().getX() == center.getX() && at.cell().getZ() == center.getZ()) {
            tiers.add(at.cell().getY() - center.getY());
        }
    }

    private static void fundPreparedPellet(GameTestHelper h, Mound mound, BlockPos source, TermiteWorkerEntity builder) {
        h.assertTrue(!builder.isCarrying() && h.getLevel().getBlockState(source).is(Blocks.DIRT)
                && mound.takePellet(h.getLevel(), source, builder.getUUID()), "Could not fund the prepared one-pellet job");
        builder.setCarriedBlock(Blocks.DIRT.defaultBlockState());
    }

    /** Prepared adult colony and accelerated weathering, then a real Matabele takeover of that exact plot. */
    @GameTest(template = "arena", timeoutTicks = 3000, skyAccess = true)
    public static void phase6WornCathedralHostsMatabele(GameTestHelper h) {
        var level = h.getLevel();
        TestClock.still(h, 7);
        var origin = h.absolutePos(new BlockPos(32, 14, 32));
        var manager = ColonyManager.get(level);
        var id = TermiteGrowthScene.start(level, origin, UUID.randomUUID(), true, 42L);
        var c = manager.getColony(id);
        var mound = c.part(SavannaParts.MOUND).orElseThrow();
        mound.buildInstantly(level, 13);
        var cap = origin.above(12);
        h.assertTrue(level.getBlockState(cap).is(SavannaBlocks.TERMITE_COMPACT_MOUTH.get()), "Prepared cap missing");
        manager.kill(level, c);
        var deadMounds = DeadMounds.get(level);
        var dead = deadMounds.get(id);
        h.assertTrue(dead != null && dead.wears() && manager.getColony(id) == null,
                "Ending the trial did not register its physical geometry with the wear system");
        deadMounds.updateForTests(level, dead, 0.1);
        h.assertTrue(level.getBlockState(cap).is(SavannaBlocks.TERMITE_COMPACT_MOUTH.get()), "The compact tip disappeared immediately");
        deadMounds.agedForNewLand(level, id, 30);
        h.assertTrue(level.isEmptyBlock(cap) && level.isEmptyBlock(origin.below())
                && BlockPos.betweenClosedStream(origin.offset(-4, 0, -4), origin.offset(4, 6, 4))
                        .anyMatch(p -> level.getBlockState(p).is(Blocks.GRASS_BLOCK)),
                "Weathering did not remove the cap and retain a grassed mound with accessible shaft");

        var approach = origin.offset(0, 0, -10);
        var withWindows = MatabeleNest.pick(level, approach);
        // These player lookouts are not a natural nest roof: glass transmits sky light, whereas
        // the inherited Matabele takeover deliberately requires a sheltered chamber. Close the
        // non-natural inspection windows for the ordinary-roof reuse experiment, not raid logic.
        int roofs = 0;
        for (var pos : BlockPos.betweenClosed(origin.offset(-12, -2, -12), origin.offset(12, -1, 12))) {
            if (level.getBlockState(pos).is(Blocks.GLASS) && level.setBlockAndUpdate(pos, Blocks.DIRT.defaultBlockState())) roofs++;
        }
        h.assertTrue(roofs > 0, "The prepared player layout had no observation glass to cover");
        int covered = roofs;
        h.runAfterDelay(40, () -> {
            var unmodifiedPick = MatabeleNest.pick(level, approach);
            SavannaMod.LOGGER.info("[p6-wear] glass={} after covering {} actual observation cells and waiting for light={} worn shaft={}",
                    withWindows == null ? "refused" : withWindows.entrance().subtract(origin), covered,
                    unmodifiedPick == null ? "refused" : unmodifiedPick.entrance().subtract(origin), wearColumn(level, origin));

            // Control the usable *underground* chamber, as the inherited dead-site fixture does.
            // Some observation plots are only partly excavated, and neither a covered cell nor an
            // open shaft alone establishes the old selector's sky-dark connected 2x2 room.
            // The worn mound, chimney above original ground, identity and weather remain untouched.
            var bottom = origin.below(3);
            for (int y = 1; y <= 3; y++) level.setBlockAndUpdate(origin.below(y), Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(bottom.below(), Blocks.DIRT.defaultBlockState());
            for (int x = -1; x <= 1; x++) {
                for (int z = -4; z <= -1; z++) {
                    var cell = bottom.offset(x, 0, z);
                    level.setBlockAndUpdate(cell, Blocks.AIR.defaultBlockState());
                    level.setBlockAndUpdate(cell.below(), Blocks.DIRT.defaultBlockState());
                    level.setBlockAndUpdate(cell.above(), Blocks.DIRT.defaultBlockState());
                    level.setBlockAndUpdate(cell.above(2), Blocks.DIRT.defaultBlockState());
                }
            }
            h.runAfterDelay(40, () -> {
                var site = MatabeleNest.pick(level, approach);
                h.assertTrue(site != null, "Worn Cathedral has no entry even to the connected, covered control chamber; shaft="
                        + wearColumn(level, origin) + ", roomSky=" + level.canSeeSky(bottom.north(3)));
                var settled = MatabeleCommands.makeColony(level, approach, 10);
                h.assertTrue(settled != null && MatabeleNest.IN_A_MOUND.equals(settled.nest().site())
                        && settled.getCenter().getX() == origin.getX() && settled.getCenter().getZ() == origin.getZ()
                        && !settled.nest().phase6Active(), "Matabele did not reuse precisely this worn mound, or inherited its trial identity");
                h.succeedWhen(() -> {
                    var chamber = settled.nest().getFinishedRoomCenter(level);
                    var queen = settled.getQueen(level);
                    h.assertTrue(chamber != null && queen instanceof MatabeleQueenEntity && queen.blockPosition().closerThan(chamber, 2.5),
                            "Matabele queen has not entered the old chamber: " + chamber + " queen " + (queen == null ? null : queen.blockPosition()));
                    SavannaMod.LOGGER.info("[p6-wear] t={} old colony={} age=30, cap gone, Matabele={} queen reached controlled chamber={}",
                            h.getTick(), id, settled.getId(), chamber.subtract(origin));
                });
            });
        });
    }

    private static List<String> wearColumn(ServerLevel level, BlockPos origin) {
        var result = new ArrayList<String>();
        for (int y = -3; y <= 13; y++) {
            var at = origin.above(y);
            var block = level.getBlockState(at);
            if (!block.isAir()) result.add(y + ":" + block.getBlock().builtInRegistryHolder().key().location().getPath());
        }
        return result;
    }

    private static final String RING_STEP = System.getenv("TERMITE_P6_RING");
    private static final String RING_RECORD = "p6-ring.txt";
    private static List<String> savedRing;

    @SubscribeEvent
    public static void restoreRingClock(ServerStartedEvent event) throws IOException {
        if (!("resume".equals(RING_STEP) || "verify".equals(RING_STEP)) || !(event.getServer() instanceof GameTestServer server)) return;
        if (!server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().equals(Path.of("world").toAbsolutePath()))
            throw new IllegalStateException("Expected disposable GameTest shard");
        savedRing = Files.readAllLines(Path.of(RING_RECORD));
        server.getWorldData().overworldData().setGameTime(Long.parseLong(savedRing.get(2)));
    }

    private static List<TermiteWorkerEntity> ringWorkers(ServerLevel level, Colony c) {
        return level.getEntitiesOfClass(TermiteWorkerEntity.class, new AABB(c.getCenter()).inflate(24),
                w -> c.getId().equals(w.getColonyId()));
    }

    private static String ringLayers(ServerLevel level, BlockPos center) {
        var cells = new ArrayList<String>();
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
            if (x != 0 || z != 0) cells.add(Integer.toString(layers(level.getBlockState(center.offset(x, 0, z)))));
        }
        return String.join(",", cells);
    }

    private static int ringSum(ServerLevel level, BlockPos center) {
        int total = 0;
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
            if (x != 0 || z != 0) total += layers(level.getBlockState(center.offset(x, 0, z)));
        }
        return total;
    }

    private static String partialSources(Colony c) {
        var state = c.save();
        var digs = state.getList("phase6MoundPartialDigs", Tag.TAG_COMPOUND);
        var progress = state.getList("nestPhase6Dig", Tag.TAG_COMPOUND);
        var sorted = new ArrayList<String>();
        for (int i = 0; i < digs.size(); i++) {
            var dig = digs.getCompound(i);
            sorted.add("pellets:" + dig.getLong("pos") + ":" + dig.getInt("count"));
        }
        for (int i = 0; i < progress.size(); i++) {
            var dig = progress.getCompound(i);
            sorted.add("bites:" + dig.getLong("at") + ":" + Float.toHexString(dig.getFloat("progress")));
        }
        sorted.sort(Comparator.naturalOrder());
        return String.join(",", sorted);
    }

    private static String pellet(TermiteWorkerEntity carrier) {
        var soil = carrier.getCarriedBlock();
        return soil == null ? "-" : soil.toString();
    }

    private static void saveRing(GameTestHelper h, Colony c, TermiteWorkerEntity carrier) {
        var path = Path.of("checkpoint").toAbsolutePath();
        var level = h.getLevel();
        var sum = ringSum(level, c.getCenter());
        h.assertTrue(level.isEmptyBlock(c.getCenter()) && sum == ("third".equals(RING_STEP) ? 3 : 40),
                "Wrong ring balances at checkpoint");
        ringWorkers(level, c).forEach(w -> {
            w.setNoAi(true);
            w.getNavigator().stop();
        });
        try {
            TermiteJourneyTests.saveCheckpoint(level, path);
            Files.write(path.resolve(RING_RECORD), List.of(c.getId().toString(), carrier.getUUID().toString(),
                    Long.toString(level.getGameTime()), pellet(carrier), ringLayers(level, c.getCenter()), partialSources(c)));
            SavannaMod.LOGGER.info("[p6-ring-replay] save={} t={} colony={} carrier={} cargo={} layers={} remaining={} partial={}",
                    RING_STEP, h.getTick(), c.getId(), carrier.getUUID(), pellet(carrier), sum, 40 - sum, partialSources(c));
            h.succeed();
        } catch (IOException ex) {
            h.fail(ex.toString());
        }
    }

    /** Three subprocesses: exactly three real presses, 37 real presses after reopen, then a stable completed ring. */
    @GameTest(template = "arena", timeoutTicks = 14000, skyAccess = true)
    public static void stressPhase6RingRestart(GameTestHelper h) {
        var level = h.getLevel();
        if ("third".equals(RING_STEP)) {
            TestClock.still(h, 0);
            var origin = h.absolutePos(new BlockPos(32, 14, 32));
            var id = TermiteGrowthScene.start(level, origin, UUID.randomUUID(), true, 42L);
            var c = ColonyManager.get(level).getColony(id);
            var mound = c.part(SavannaParts.MOUND).orElseThrow();
            var carrier = new TermiteWorkerEntity[1];
            var presses = new int[1];
            h.assertTrue(ringSum(level, origin) == 0 && level.isEmptyBlock(origin), "Expected empty ring");
            h.onEachTick(() -> {
                if (carrier[0] != null) return;
                for (var w : ringWorkers(level, c)) {
                    if (w.getCarriedBlock() == null) continue;
                    // This is a real pickup, parked purely to guarantee a live mid-carry input at the third press.
                    w.setNoAi(true);
                    w.getNavigator().stop();
                    carrier[0] = w;
                    SavannaMod.LOGGER.info("[p6-ring-replay] parked loaded carrier={} t={}", w.getUUID(), h.getTick());
                    break;
                }
            });
            mound.observePhase6PressForTests(press -> {
                presses[0]++;
                if (presses[0] != 3) return;
                var held = carrier[0];
                String partial = partialSources(c);
                h.assertTrue(held != null && held.getCarriedBlock() != null && partial.contains("pellets:") && partial.contains("bites:"),
                        "Third press must coexist with its parked carrier, unspent bites and a partly granted source");
                // Stop additional claims in this very tick; save after the block/entity tick has completed.
                ringWorkers(level, c).forEach(w -> w.setNoAi(true));
                mound.observePhase6PressForTests(null);
                h.runAfterDelay(1, () -> saveRing(h, c, held));
            });
            return;
        }

        h.assertTrue(savedRing != null, "Use tools/termite-p6-ring.ps1 and a fresh GameTest shard");
        var manager = ColonyManager.get(level);
        var c = manager.getColony(UUID.fromString(savedRing.get(0)));
        var carrierId = UUID.fromString(savedRing.get(1));
        h.assertTrue(c != null && c.nest().phase6Cathedral() && c.nest().phase6Seed() == 42L, "Lost trial identity");
        var origin = c.getCenter();
        var chunk = new ChunkPos(origin);
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) level.setChunkForced(chunk.x + x, chunk.z + z, true);
        TestClock.movingOver(h, new AABB(origin).inflate(24), 18000);
        var mound = c.part(SavannaParts.MOUND).orElseThrow();
        boolean resume = "resume".equals(RING_STEP);
        h.onEachTick(new Runnable() {
            long loadedAt = -1;
            int committed;
            boolean originalPressed;

            @Override
            public void run() {
                if (!(level.getEntity(carrierId) instanceof TermiteWorkerEntity carrier) || c.getQueen(level) == null) return;
                if (loadedAt < 0) {
                    var sum = ringSum(level, origin);
                    h.assertTrue(sum == (resume ? 3 : 40) && level.isEmptyBlock(origin)
                            && savedRing.get(4).equals(ringLayers(level, origin))
                            && savedRing.get(5).equals(partialSources(c)) && savedRing.get(3).equals(pellet(carrier))
                            && carrier.isNoAi() && c.getId().equals(carrier.getColonyId())
                            && (!resume || carrier.getCarriedBlock() != null), "Reopen lost a body, pellet, partial source or ring");
                    loadedAt = h.getTick();
                    mound.observePhase6PressForTests(press -> {
                        committed++;
                        if (carrierId.equals(press.worker())) originalPressed = true;
                    });
                    ringWorkers(level, c).forEach(w -> w.setNoAi(false));
                    SavannaMod.LOGGER.info("[p6-ring-replay] open={} t={} carrier={} cargo={} layers={} remaining={}",
                            RING_STEP, loadedAt, carrierId, pellet(carrier), sum, 40 - sum);
                }
                var sum = ringSum(level, origin);
                h.assertTrue(level.isEmptyBlock(origin) && sum == (resume ? 3 : 40) + committed && sum <= 40,
                        "A layer appeared without a real physical press, or the center closed");
                if (resume && sum == 40) {
                    h.assertTrue(committed == 37 && originalPressed, "Missing 37 real presses or the original carrier's physical delivery");
                    mound.observePhase6PressForTests(null);
                    saveRing(h, c, carrier);
                } else if (!resume && h.getTick() - loadedAt >= 100) {
                    h.assertTrue(committed == 0, "Completed ring reissued a press");
                    mound.observePhase6PressForTests(null);
                    SavannaMod.LOGGER.info("[p6-ring-replay] complete reopened, carrier={} stable layers=40 for 100 ticks", carrierId);
                    h.succeed();
                }
            }
        });
    }

    private static boolean willDigAway(net.minecraft.server.level.ServerLevel level, Colony colony, BlockPos source) {
        return colony.hooks().all(ColonyHooks.AWAY_BUILDER).stream()
                .allMatch(builder -> builder.readyToDig(level, colony.building(), source));
    }

    private static boolean onRing(BlockPos center, BlockPos pos) {
        return pos.getY() == center.getY() && Math.abs(pos.getX() - center.getX()) <= 1
                && Math.abs(pos.getZ() - center.getZ()) <= 1 && !pos.equals(center);
    }

    private static int layers(BlockState state) {
        return state.is(SavannaBlocks.TERMITE_MOUND.get()) ? state.getValue(TermiteMoundBlock.LAYERS) : 0;
    }
}

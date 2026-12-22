package com.antcolonies.savanna.gametest;

import com.antcolonies.nav.Foothold;
import com.antcolonies.gametest.TestIsolation;
import com.antcolonies.gametest.AwayKit;
import com.antcolonies.gametest.TestClock;
import com.antcolonies.gametest.TestScenes;
import static com.antcolonies.gametest.AwayKit.*;
import static com.antcolonies.gametest.TestScenes.*;
import static com.antcolonies.gametest.TestScenes.MIDDLE;
import static com.antcolonies.gametest.TestScenes.SURFACE;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.colony.AwayReport;
import com.antcolonies.colony.Brood;
import com.antcolonies.colony.Caste;
import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.NestPlan;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.entity.AbstractAntEntity;
import com.antcolonies.savanna.entity.TermiteSoldierEntity;
import com.antcolonies.savanna.registry.SavannaEntities;

import com.antcolonies.savanna.species.SavannaNumbers;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;


/**
 * The brain, part 2 and on: colonies that live while the player is away ({@code AwayLife}, {@code NestLife},
 * {@code Meals}, {@code NestLedger}). Their own category, {@code away} (the user's rule, 2026-10-15): run it after
 * every new feature or change to how colonies live, as well as the category the change touches. The shared helpers are
 * in {@link AwayKit} and {@link TestScenes}.
 * The termites' scenes (the red harvester ant's left with it, 2026-11-23; its shared checks moved here).
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class TermiteAwayTests {
    @GameTest(template = "arena", timeoutTicks = 1800, skyAccess = true)
    public static void trialFinderKeepsGrassUntilReturning(GameTestHelper helper) {
        interruptedReturn(helper, false);
    }

    @GameTest(template = "arena", timeoutTicks = 1800, skyAccess = true)
    public static void trialHiddenCarrierKeepsGrassUntilReturning(GameTestHelper helper) {
        interruptedReturn(helper, true);
    }

    @GameTest(template = "arena", timeoutTicks = 500, skyAccess = true)
    public static void trialTwoBreachesLeaveTheThirdTunnelClosed(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TermiteScenes.colony(helper, TermiteScenes.spots(5, i -> new BlockPos(MIDDLE - 2 + i, SURFACE, MIDDLE - 2)), original -> {
            TestClock.still(helper, 12.0);
            TermiteScenes.digNestAtOnce(level, original);
            CompoundTag tag = original.save();
            tag.putInt(Colony.VERSION_KEY, SavannaParts.TERMITE_TRIAL);
            // The starter nest has two foraging tunnels. Add a parallel, sealed control
            // to the disposable plan so an unrelated trip can be observed in the same colony.
            var fitted = tag.getList("fittedTunnels", net.minecraft.nbt.Tag.TAG_COMPOUND);
            helper.assertTrue(fitted.size() == 2, "expected two starter tunnels");
            var control = fitted.getCompound(0).copy();
            var side = original.foragingHoles().tunnels(level).getFirst().side().getClockWise();
            long[] cells = control.getLongArray("cells");
            for (int i = 0; i < cells.length; i++) {
                var p = BlockPos.of(cells[i]).relative(side, 10);
                level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
                cells[i] = p.asLong();
            }
            control.putLongArray("cells", cells);
            control.putLong("hole", BlockPos.of(control.getLong("hole")).relative(side, 10).asLong());
            fitted.add(control);
            Colony trial = Colony.load(tag);
            ColonyManager.get(level).replaceForTests(trial);
            var trips = trial.part(SavannaParts.HIDDEN_TRIPS).orElseThrow();
            trips.setOnForTests(true);
            trips.ways(level);
            List<List<BlockPos>> runs = new ArrayList<>();
            for (var tunnel : trial.foragingHoles().tunnels(level)) {
                List<BlockPos> run = new ArrayList<>();
                for (BlockPos p : tunnel.tunnel()) {
                    if (!trips.isHidden(p) || !level.getBlockState(p).isAir()
                            || !level.getBlockState(p.below()).isSolidRender(level, p.below())) {
                        run.clear();
                        continue;
                    }
                    run.add(p);
                    if (run.size() == 4) {
                        runs.add(run);
                        break;
                    }
                }
                if (runs.size() == 3) break;
            }
            helper.assertTrue(runs.size() == 3 && runs.stream().flatMap(List::stream).distinct().count() == 12,
                    "need three separate closed runs, got " + runs);
            List<UUID> ids = new ArrayList<>();
            for (var run : runs) {
                var worker = SavannaEntities.TERMITE_WORKER.get().create(level);
                BlockPos start = run.getFirst();
                worker.moveTo(start.getX() + 0.5, start.getY(), start.getZ() + 0.5, 0, 0);
                worker.joinColony(trial);
                worker.setNoAi(true);
                worker.setCarriedSeed(new net.minecraft.world.item.ItemStack(com.antcolonies.savanna.registry.SavannaItems.FORAGE.get()));
                helper.assertTrue(level.addFreshEntity(worker), "worker spawn failed");
                ids.add(worker.getUUID());
                helper.assertTrue(trips.goUnder(worker, run.stream().map(Foothold::floor).toList(),
                        ids.size() == 2 ? 600 : 300), "hidden trip refused");
            }
            Colony copy = Colony.load(trial.save());
            ColonyManager.get(level).replaceForTests(copy);
            copy.population().setOnForTests(false);
            copy.away().setOnForTests(true);
            copy.away().setGraceForTests(40L);
            copy.away().setAwayForTests(true);
            int count = copy.getCount(Caste.WORKER);
            var saved = copy.part(SavannaParts.HIDDEN_TRIPS).orElseThrow();
            helper.runAfterDelay(220, () -> {
                helper.assertTrue(copy.away().isAway(level) && saved.brokenInto() == 0, "early breach");
                for (UUID id : ids) helper.assertTrue(saved.isTravelling(id) && level.getEntity(id) == null, "lost trip");
                for (int i = 0; i < 2; i++) {
                    helper.assertTrue(level.setBlock(runs.get(i).getLast().above(), Blocks.AIR.defaultBlockState(), 3),
                            "failed to open roof");
                }
            });
            // Three steps in 300 or 600 ticks. The two workers should have advanced two and one.
            for (int delay : List.of(241, 280)) helper.runAfterDelay(delay, () -> {
                helper.assertTrue(copy.away().isAway(level) && saved.brokenInto() == 2 && saved.arrived() == 0
                        && saved.isTravelling(ids.get(2)) && level.getEntity(ids.get(2)) == null, "wrong trips interrupted");
                for (int i = 0; i < 2; i++) {
                    UUID id = ids.get(i);
                    helper.assertTrue(!saved.isTravelling(id) && level.getEntity(id) instanceof AbstractAntEntity worker
                            && worker.isCarryingSeed() && copy.getId().equals(worker.getColonyId())
                            && worker.blockPosition().equals(runs.get(i).get(2 - i)), "incorrect return for " + id);
                }
                helper.assertTrue(copy.getCount(Caste.WORKER) == count && copy.food().getFood() == 0
                        && copy.ledger().store() == 0, "population or store changed");
                if (delay == 280) helper.succeed();
            });
        });
    }

    private static void interruptedReturn(GameTestHelper helper, boolean hidden) {
        ServerLevel level = helper.getLevel();
        CompoundTag[] body = new CompoundTag[1];
        BlockPos[] hay = new BlockPos[1];
        UUID[] finder = new UUID[1];
        int[] before = new int[2];
        TermiteScenes.colony(helper, TermiteScenes.spots(5, i -> new BlockPos(MIDDLE - 2 + i, SURFACE, MIDDLE - 2)), original -> {
            TestClock.still(helper, 12.0);
            TermiteScenes.digNestAtOnce(level, original);
            CompoundTag tag = original.save();
            tag.putInt(Colony.VERSION_KEY, 1);
            Colony trial = Colony.load(tag);
            ColonyManager.get(level).replaceForTests(trial);
            trial.population().setOnForTests(false);
            BlockPos plant = helper.absolutePos(new BlockPos(MIDDLE + 13, SURFACE, MIDDLE + 3));
            hay[0] = plant;
            if (!hidden) {
                level.setBlock(plant, Blocks.HAY_BLOCK.defaultBlockState(), 3);
                trial.food().rescanPlantsSoon();
            }
            var worker = SavannaEntities.TERMITE_WORKER.get().create(level);
            worker.moveTo(plant.getX() - 0.5, plant.getY(), plant.getZ() + 0.5, 0, 0);
            worker.joinColony(trial);
            level.addFreshEntity(worker);
            finder[0] = worker.getUUID();
            trial.foodMap().tick(level);
            if (!hidden) {
                helper.assertTrue(trial.foodMap().isFoundButUntold(plant), "finder never saw hay");
            }
            worker.setCarriedSeed(new net.minecraft.world.item.ItemStack(com.antcolonies.savanna.registry.SavannaItems.FORAGE.get()));
            trial.away().setOnForTests(true);
            if (hidden) {
                // The open roof must expose this worker during grace, before the observer returns.
                worker.setNoAi(true);
                var trips = trial.part(SavannaParts.HIDDEN_TRIPS).orElseThrow();
                helper.assertTrue(trips.goUnder(worker, List.of(Foothold.floor(plant.west()),
                        Foothold.floor(plant.west(2))), 80), "failed to start hidden trip");
            } else {
                body[0] = freezeAndUnload(trial, level, worker);
            }
            Colony copy = Colony.load(trial.save());
            ColonyManager.get(level).replaceForTests(copy);
            copy.population().setOnForTests(false);
            copy.away().setOnForTests(true);
            copy.away().setGraceForTests(40L);
            copy.away().setAwayForTests(true);
            before[0] = copy.food().getFood();
            before[1] = copy.getCount(Caste.WORKER);
        });
        if (hidden) helper.runAfterDelay(44, () -> {
            Colony c = TermiteMoundTests.colony(helper);
            helper.assertTrue(!c.away().isAway(level) && c.away().isComingBack()
                    && level.getEntity(finder[0]) != null, "missed breach during grace");
        });
        helper.runAfterDelay(120, () -> {
            Colony copy = TermiteMoundTests.colony(helper);
            helper.assertTrue(copy.away().isAway(level), "never entered away simulation");
            if (hidden) {
                var trips = copy.part(SavannaParts.HIDDEN_TRIPS).orElseThrow();
                helper.assertTrue(!trips.isTravelling(finder[0]) && trips.brokenInto() == 1
                        && level.getEntity(finder[0]) instanceof AbstractAntEntity worker && worker.isCarryingSeed(),
                        "open roof did not reveal the carrier during absence");
                ((AbstractAntEntity) level.getEntity(finder[0])).setNoAi(false);
            } else {
                helper.assertTrue(copy.away().isFrozen(finder[0]) && !copy.away().isFoldedIn(finder[0]), "lost frozen trip");
                copy.foodMap().tick(level);
                helper.assertTrue(copy.foodMap().knows(hay[0], finder[0]) && !copy.foodMap().knows(hay[0], null),
                        "private find lost or published early");
            }
            helper.assertTrue(copy.food().getFood() == before[0] && copy.away().getFoodOwed() == 0, "early grass credit");
            copy.away().setAwayForTests(false);
            if (!hidden) {
                loadAgain(level, body[0]);
            }
        });
        helper.runAfterDelay(145, () -> {
            AbstractAntEntity worker = (AbstractAntEntity) level.getEntity(finder[0]);
            helper.assertTrue(worker != null && worker.isCarryingSeed(), "original carrier or cargo missing");
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(helper.getTick() > 150, "waiting for return");
            Colony copy = TermiteMoundTests.colony(helper);
            if (!hidden) {
                helper.assertTrue(copy.foodMap().isKnown(hay[0]) && !copy.foodMap().isFoundButUntold(hay[0]), "no report");
            }
            helper.assertTrue(level.getEntity(finder[0]) instanceof AbstractAntEntity worker && !worker.isCarryingSeed(),
                    "original worker still carrying or absent");
            helper.assertTrue(copy.food().getFood() == before[0] + 1 && copy.away().getFoodOwed() == 0, "expected one deposit");
            helper.assertTrue(copy.getCount(Caste.WORKER) == before[1] && copy.population().inside(Caste.WORKER) == 0,
                    "worker counted twice");
        });
    }

    private enum Ground { UP, DOWN, SHORT, BROKEN, RAMP, RAMP_DOWN, REVERSED, WALL_LOSS, RAMP_LOSS, REOPEN, WALL_SURVIVE }

    @GameTest(template = "arena", timeoutTicks = 350, skyAccess = true)
    public static void trialTerrainClimbsWall(GameTestHelper h) {
        acrossTerrain(h, Ground.UP);
    }

    @GameTest(template = "arena", timeoutTicks = 350, skyAccess = true)
    public static void trialTerrainDescendsWall(GameTestHelper h) {
        acrossTerrain(h, Ground.DOWN);
    }

    @GameTest(template = "arena", timeoutTicks = 350, skyAccess = true)
    public static void trialTerrainWaitsBeforePartialClimb(GameTestHelper h) {
        acrossTerrain(h, Ground.SHORT);
    }

    @GameTest(template = "arena", timeoutTicks = 350, skyAccess = true)
    public static void trialTerrainStopsAtMissingHold(GameTestHelper h) {
        acrossTerrain(h, Ground.BROKEN);
    }

    @GameTest(template = "arena", timeoutTicks = 350, skyAccess = true)
    public static void trialTerrainCrossesRamp(GameTestHelper h) {
        acrossTerrain(h, Ground.RAMP);
    }

    @GameTest(template = "arena", timeoutTicks = 350, skyAccess = true)
    public static void trialTerrainDescendsRamp(GameTestHelper h) {
        acrossTerrain(h, Ground.RAMP_DOWN);
    }

    @GameTest(template = "arena", timeoutTicks = 350, skyAccess = true)
    public static void trialTerrainRejectsReversedRamp(GameTestHelper h) {
        acrossTerrain(h, Ground.REVERSED);
    }

    @GameTest(template = "arena", timeoutTicks = 350, skyAccess = true)
    public static void trialTerrainDropsBeforeExposedDescent(GameTestHelper h) {
        acrossTerrain(h, Ground.WALL_LOSS);
    }

    @GameTest(template = "arena", timeoutTicks = 350, skyAccess = true)
    public static void trialTerrainDropsBeforeExposedRamp(GameTestHelper h) {
        acrossTerrain(h, Ground.RAMP_LOSS);
    }

    @GameTest(template = "arena", timeoutTicks = 350, skyAccess = true)
    public static void trialTerrainSurvivesExposedDescent(GameTestHelper h) {
        acrossTerrain(h, Ground.WALL_SURVIVE);
    }

    @GameTest(template = "arena", timeoutTicks = 350, skyAccess = true)
    public static void trialTerrainPaysRiskOnlyAfterRampReopens(GameTestHelper h) {
        acrossTerrain(h, Ground.REOPEN);
    }

    private static void acrossTerrain(GameTestHelper h, Ground mode) {
        var level = h.getLevel();
        var origin = h.absolutePos(new BlockPos(MIDDLE + 11, SURFACE, MIDDLE + 6));
        boolean wallRisk = mode == Ground.WALL_LOSS || mode == Ground.WALL_SURVIVE;
        boolean rampRisk = mode == Ground.RAMP_LOSS || mode == Ground.REOPEN;
        boolean ramp = mode == Ground.RAMP || mode == Ground.RAMP_DOWN || mode == Ground.REVERSED || rampRisk;
        boolean down = mode == Ground.DOWN || mode == Ground.RAMP_DOWN || wallRisk;
        var start = down ? origin.above(ramp ? 1 : 2) : origin;
        var end = origin.west(6).above(down ? 0 : ramp ? 1 : 2);
        var state = new Object() { Colony colony; CompoundTag body; UUID id; };
        TermiteScenes.colony(h, List.of(), original -> {
            TestClock.still(h, 12.0);
            var tag = original.save();
            tag.putInt(Colony.VERSION_KEY, SavannaParts.TERMITE_TRIAL);
            var c = state.colony = pressure(level, tag);
            for (int x = 0; x <= 7; x++) for (int z = -3; z <= 3; z++) {
                BlockPos p = origin.offset(-x, 0, z);
                if (down ? x < 3 : x >= 3) {
                    level.setBlock(p, Blocks.STONE.defaultBlockState(), 3);
                    if (!ramp) level.setBlock(p.above(), Blocks.STONE.defaultBlockState(), 3);
                }
                if (ramp && x == (down ? 3 : 2))
                    level.setBlock(p, rampFacing(down ? net.minecraft.core.Direction.EAST : net.minecraft.core.Direction.WEST), 3);
            }
            var worker = SavannaEntities.TERMITE_WORKER.get().create(level);
            worker.moveTo(start.getX() + 0.5, start.getY(), start.getZ() + 0.5, 0, 0);
            worker.joinColony(c);
            level.addFreshEntity(worker);
            state.id = worker.getUUID();
            worker.setCarriedSeed(new net.minecraft.world.item.ItemStack(com.antcolonies.savanna.registry.SavannaItems.FORAGE.get()));
            h.assertTrue(worker.getNavigator().moveTo(end, 1.0), "no route for " + mode);
            var route = worker.getNavigator().getPlannedRoute();
            state.body = freezeAndUnload(c, level, worker);
            long[] cells = state.body.getLongArray("ReturnWalk");
            h.assertTrue(cells.length > 1 && cells[cells.length - 1] == end.asLong()
                    && state.body.contains("ReturnFaces") != ramp, "unexpected saved route " + route.steps());
            state.colony = pressure(level, c.save());
            state.colony.away().setAwayForTests(true);
        });
        h.runAfterDelay(mode == Ground.SHORT ? 58 : 150, () -> {
            Colony c = state.colony;
            if (mode == Ground.BROKEN) level.setBlock(origin.west(3).above(), Blocks.AIR.defaultBlockState(), 3);
            if (mode == Ground.REVERSED || mode == Ground.REOPEN)
                level.setBlock(origin.west(2), rampFacing(net.minecraft.core.Direction.EAST), 3);
            if (wallRisk || rampRisk) {
                // The six-block danger radius starts on the wall face or ramp, never on the approach.
                int edge = wallRisk ? 3 : 2;
                BlockPos hazard = origin.west(edge + 4).south(4);
                var husk = h.spawn(EntityType.HUSK, MIDDLE + 11 - edge - 4, SURFACE, MIDDLE + 10);
                husk.setNoAi(true);
                for (int i = 0; i < 6; i++) c.danger().seen(level, hazard, UUID.randomUUID(), "husk");
                h.assertTrue(c.danger().lossChance(level, start.west(edge - 1), null) == 0
                        && c.danger().lossChance(level, start.west(edge), null) == 0.5, "misplaced danger home=" + c.getCenter() + " hazard=" + hazard + " husk=" + husk.blockPosition()
                        + " before=" + c.danger().lossChance(level, start.west(edge - 1), null)
                        + " at=" + c.danger().lossChance(level, start.west(edge), null));
            }
            loadAgain(level, state.body);
            var worker = (AbstractAntEntity) level.getEntity(state.id);
            h.assertTrue(worker != null && c.away().isFrozen(state.id), "missing frozen worker");
            if (wallRisk || rampRisk) c.random().setSeed(mode == Ground.WALL_SURVIVE ? 0L : 4096L);
            com.antcolonies.colony.AwayLife.backFromFrozen(level, worker, c.getId());
            if (mode == Ground.REOPEN) {
                h.assertTrue(worker.isAlive() && worker.isCarryingSeed() && worker.blockPosition().equals(origin.west())
                        && c.food().getFood() == 0 && c.ledger().store() == 0, "crossed the reversed ramp");
                level.setBlock(origin.west(2), rampFacing(net.minecraft.core.Direction.WEST), 3);
                h.assertTrue(worker.getNavigator().moveTo(end, 1.0), "no route after repair");
                state.body = freezeAndUnload(c, level, worker);
                h.assertTrue(!state.body.getBoolean("ReturnRiskChecked") && state.body.contains("ReturnWalk"),
                        "blocked approach spent risk or lost the new walk");
                state.colony = pressure(level, c.save());
                state.colony.away().setAwayForTests(true);
                return;
            }
            if (mode == Ground.WALL_LOSS || mode == Ground.RAMP_LOSS) {
                checkTerrainLoss(h, c, worker, start.west(wallRisk ? 2 : 1));
                return;
            }
            if (mode == Ground.WALL_SURVIVE)
                h.assertTrue(worker.isAlive() && worker.saveWithoutId(new CompoundTag()).getBoolean("ReturnRiskChecked"),
                        "missing survival decision");
            BlockPos expected = switch (mode) {
                case SHORT, BROKEN -> origin.west(2);
                case REVERSED -> origin.west();
                default -> end;
            };
            h.assertTrue(worker.blockPosition().equals(expected), mode + " expected " + expected + " got " + worker.blockPosition());
            h.assertTrue(worker.isCarryingSeed() && c.food().getFood() == 0 && c.ledger().store() == 0
                    && c.getCount(Caste.WORKER) == 1 && c.population().inside(Caste.WORKER) == 0,
                    "cargo or worker duplicated on " + mode);
            h.succeed();
        });
        if (mode == Ground.REOPEN) h.runAfterDelay(270, () -> {
            Colony c = state.colony;
            loadAgain(level, state.body);
            var worker = (AbstractAntEntity) level.getEntity(state.id);
            h.assertTrue(worker != null && c.away().isFrozen(state.id)
                    && c.danger().lossChance(level, origin.west(2), null) == 0.5, "lost second exposure");
            c.random().setSeed(4096L);
            com.antcolonies.colony.AwayLife.backFromFrozen(level, worker, c.getId());
            checkTerrainLoss(h, c, worker, origin.west());
        });
    }

    private static void checkTerrainLoss(GameTestHelper h, Colony c, AbstractAntEntity worker, BlockPos floor) {
        var items = h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                new AABB(floor).inflate(8), item -> item.getItem().is(com.antcolonies.savanna.registry.SavannaItems.FORAGE.get()));
        h.assertTrue(!worker.isAlive() && !worker.isCarryingSeed() && items.size() == 1
                && items.getFirst().getItem().getCount() == 1 && items.getFirst().blockPosition().equals(floor)
                && c.getCount(Caste.WORKER) == 0 && c.food().getFood() == 0 && c.ledger().store() == 0,
                "expected one drop at " + floor + " got " + items + " worker at " + worker.blockPosition());
        h.succeed();
    }

    private static net.minecraft.world.level.block.state.BlockState rampFacing(net.minecraft.core.Direction direction) {
        return com.antcolonies.savanna.registry.SavannaBlocks.TERMITE_RAMP.get().defaultBlockState()
                .setValue(com.antcolonies.savanna.block.TermiteRampBlock.FACING, direction)
                .setValue(com.antcolonies.savanna.block.MoundSoil.AGE, 2);
    }

    private enum Walk { CLEAR, BLOCKED, LOSS, SURVIVE }

    @GameTest(template = "arena", timeoutTicks = 1500, skyAccess = true)
    public static void trialWalkPaysForElapsedSteps(GameTestHelper h) {
        timedWalk(h, Walk.CLEAR);
    }

    @GameTest(template = "arena", timeoutTicks = 1500, skyAccess = true)
    public static void trialWalkStopsBeforeNewWall(GameTestHelper h) {
        timedWalk(h, Walk.BLOCKED);
    }

    @GameTest(template = "arena", timeoutTicks = 1500, skyAccess = true)
    public static void trialWalkLosesOnlyTheExposedWorker(GameTestHelper h) {
        timedWalk(h, Walk.LOSS);
    }

    @GameTest(template = "arena", timeoutTicks = 1500, skyAccess = true)
    public static void trialWalkDoesNotRerollRisk(GameTestHelper h) {
        timedWalk(h, Walk.SURVIVE);
    }

    private static void timedWalk(GameTestHelper h, Walk mode) {
        ServerLevel level = h.getLevel();
        BlockPos start = h.absolutePos(new BlockPos(MIDDLE + 14, SURFACE, MIDDLE + 3));
        var state = new Object() { Colony c; UUID id; CompoundTag body; long froze; };
        TermiteScenes.colony(h, TermiteScenes.spots(5, i -> new BlockPos(MIDDLE - 2 + i, SURFACE, MIDDLE - 2)), original -> {
            TestClock.still(h, 12.0);
            TermiteScenes.digNestAtOnce(level, original);
            CompoundTag tag = original.save();
            tag.putInt(Colony.VERSION_KEY, SavannaParts.TERMITE_TRIAL);
            Colony trial = Colony.load(tag);
            ColonyManager.get(level).replaceForTests(trial);
            trial.away().setOnForTests(true);
            for (int x = 13; x <= 16; x++) for (int z = 2; z <= 5; z++)
                h.setBlock(MIDDLE + x, SURFACE - 1, MIDDLE + z, Blocks.GRASS_BLOCK);
            var worker = SavannaEntities.TERMITE_WORKER.get().create(level);
            worker.moveTo(start.getX() + 0.5, start.getY(), start.getZ() + 0.5, 0, 0);
            worker.joinColony(trial);
            level.addFreshEntity(worker);
            state.id = worker.getUUID();
            level.setBlock(start.east(), Blocks.HAY_BLOCK.defaultBlockState(), 3);
            trial.food().rescanPlantsSoon();
            trial.foodMap().tick(level);
            h.assertTrue(trial.foodMap().isFoundButUntold(start.east()), "no private discovery");
            worker.setCarriedSeed(new net.minecraft.world.item.ItemStack(com.antcolonies.savanna.registry.SavannaItems.FORAGE.get()));
            h.assertTrue(worker.getNavigator().moveTo(start.west(6), 1.0), "no return route");
            state.froze = level.getGameTime();
            state.body = freezeAndUnload(trial, level, worker);
            h.assertTrue(state.body.getLongArray("ReturnWalk").length == 7, "expected six planned steps");
            state.c = pressure(level, trial.save());
            state.c.away().setGraceForTests(null);
            state.c.away().setAwayForTests(true);
        });
        h.runAfterDelay(1236, () -> {
            Colony c = state.c;
            h.assertTrue(c.away().isAway(level) && c.away().isFrozen(state.id) && !c.away().isFoldedIn(state.id),
                    "trip did not survive normal grace");
            h.assertTrue(level.getGameTime() - state.froze == 1226, "expected grace plus 26 ticks");
            if (mode == Walk.BLOCKED) level.setBlock(start.west(2), Blocks.STONE.defaultBlockState(), 3);
            for (int i = 0; i < 6; i++) c.danger().seen(level, start, UUID.randomUUID(), "husk");
            h.assertTrue(c.danger().lossChance(level, start, null) == 0, "memory alone killed a worker in loaded land");
            if (mode == Walk.LOSS || mode == Walk.SURVIVE) {
                var husk = h.spawn(EntityType.HUSK, MIDDLE + 15, SURFACE, MIDDLE + 4);
                husk.setNoAi(true);
                husk.setPersistenceRequired();
                h.assertTrue(c.danger().lossChance(level, start, null) == 0.5, "expected capped danger");
            }
            loadAgain(level, state.body);
            var worker = (AbstractAntEntity) level.getEntity(state.id);
            h.assertTrue(worker != null, "missing reloaded worker");
            // Java's first draws for these seeds fall below and above the profile's 0.5 cap.
            c.random().setSeed(mode == Walk.SURVIVE ? 0L : 4096L);
            com.antcolonies.colony.AwayLife.backFromFrozen(level, worker, c.getId());
            h.assertTrue(c.food().getFood() == 0 && c.ledger().store() == 0 && !c.foodMap().isKnown(start.east()),
                    "travel settled a deposit or report");
            if (mode == Walk.LOSS) {
                int dropped = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                        new AABB(start).inflate(5)).stream()
                        .filter(item -> item.getItem().is(com.antcolonies.savanna.registry.SavannaItems.FORAGE.get()))
                        .mapToInt(item -> item.getItem().getCount()).sum();
                h.assertTrue(!worker.isAlive() && !worker.isCarryingSeed() && dropped == 1
                        && c.getCount(Caste.WORKER) == 5 && !c.foodMap().isFoundButUntold(start.east()), "unbalanced loss");
            } else {
                int steps = mode == Walk.BLOCKED ? 1 : 3;
                h.assertTrue(worker.isAlive() && worker.isCarryingSeed() && worker.blockPosition().equals(start.west(steps))
                        && c.getCount(Caste.WORKER) == 6 && c.foodMap().isFoundButUntold(start.east()),
                        "wrong return position or cargo " + worker.blockPosition() + " from " + start);
                if (mode == Walk.SURVIVE) {
                    h.assertTrue(worker.getNavigator().moveTo(start.west(6), 1.0), "no second leg");
                    state.body = freezeAndUnload(c, level, worker);
                    h.assertTrue(state.body.getBoolean("ReturnRiskChecked"), "risk decision lost");
                    state.c = pressure(level, c.save());
                    state.c.away().setAwayForTests(true);
                    return;
                }
            }
            h.succeed();
        });
        if (mode == Walk.SURVIVE) h.runAfterDelay(1286, () -> {
            Colony c = state.c;
            loadAgain(level, state.body);
            var worker = (AbstractAntEntity) level.getEntity(state.id);
            h.assertTrue(c.danger().lossChance(level, start.west(3), null) == 0.5, "second leg no longer exposed");
            c.random().setSeed(4096L);
            com.antcolonies.colony.AwayLife.backFromFrozen(level, worker, c.getId());
            h.assertTrue(worker.isAlive() && worker.isCarryingSeed() && worker.blockPosition().equals(start.west(6))
                    && c.getCount(Caste.WORKER) == 6 && c.food().getFood() == 0, "risk repeated or cargo settled");
            h.succeed();
        });
    }

    private enum FinderOutcome { RETURN, DEATH, CAPTURE, DEPLETION }

    @GameTest(template = "arena", timeoutTicks = 600, skyAccess = true)
    public static void trialEmptyFinderSurvivesRepeatedSwaps(GameTestHelper helper) {
        finderUnderPressure(helper, FinderOutcome.RETURN);
    }

    @GameTest(template = "arena", timeoutTicks = 600, skyAccess = true)
    public static void trialDeadFinderLeavesNoReport(GameTestHelper helper) {
        finderUnderPressure(helper, FinderOutcome.DEATH);
    }

    @GameTest(template = "arena", timeoutTicks = 600, skyAccess = true)
    public static void trialCapturedFinderLeavesNoReport(GameTestHelper helper) {
        finderUnderPressure(helper, FinderOutcome.CAPTURE);
    }

    @GameTest(template = "arena", timeoutTicks = 600, skyAccess = true)
    public static void trialFinderForgetsDepletedSource(GameTestHelper helper) {
        finderUnderPressure(helper, FinderOutcome.DEPLETION);
    }

    private static Colony pressure(ServerLevel level, CompoundTag tag) {
        Colony c = Colony.load(tag);
        ColonyManager.get(level).replaceForTests(c);
        c.population().setOnForTests(true);
        c.population().setViewersForTests(List.of());
        c.population().setCrewForTests(0);
        c.away().setOnForTests(true);
        c.away().setGraceForTests(20L);
        c.away().setAwayForTests(false);
        return c;
    }

    private static void finderUnderPressure(GameTestHelper h, FinderOutcome outcome) {
        ServerLevel level = h.getLevel();
        BlockPos hay = h.absolutePos(new BlockPos(MIDDLE + 13, SURFACE, MIDDLE + 3));
        var state = new Object() { Colony c; UUID finder; CompoundTag body; int total; };
        TermiteScenes.colony(h, TermiteScenes.spots(5, i -> new BlockPos(MIDDLE - 2 + i, SURFACE, MIDDLE - 2)), original -> {
            TestClock.still(h, 12.0);
            TermiteScenes.digNestAtOnce(level, original);
            CompoundTag tag = original.save();
            tag.putInt(Colony.VERSION_KEY, SavannaParts.TERMITE_TRIAL);
            Colony c = state.c = pressure(level, tag);
            level.setBlock(hay, Blocks.HAY_BLOCK.defaultBlockState(), 3);
            c.food().rescanPlantsSoon();
            var worker = SavannaEntities.TERMITE_WORKER.get().create(level);
            worker.moveTo(hay.getX() - 0.5, hay.getY(), hay.getZ() + 0.5, 0, 0);
            worker.joinColony(c);
            worker.setNoAi(true);
            level.addFreshEntity(worker);
            state.finder = worker.getUUID();
            state.total = c.getCount(Caste.WORKER);
            c.foodMap().tick(level);
            h.assertTrue(state.total == 6 && c.foodMap().knows(hay, state.finder) && !c.foodMap().isKnown(hay),
                    "expected six workers and a private discovery");
        });
        for (int i = 0; i < 3; i++) {
            int start = 90 + i * 100;
            h.runAfterDelay(start, () -> {
                Colony c = state.c;
                var worker = (AbstractAntEntity) level.getEntity(state.finder);
                h.assertTrue(worker != null && worker.mayGoIntoNest() && !worker.isCarryingSeed(),
                        "empty finder missing or otherwise ineligible for swap");
                h.assertTrue(c.population().inside(Caste.WORKER) == state.total - 1, "other workers did not convert");
                state.body = freezeAndUnload(c, level, worker);
                state.c = pressure(level, c.save());
                state.c.away().setAwayForTests(true);
            });
            h.runAfterDelay(start + 60, () -> {
                Colony c = state.c;
                h.assertTrue(c.away().isAway(level) && c.away().isFrozen(state.finder)
                        && !c.away().isFoldedIn(state.finder), "missing unresolved frozen finder");
                c.foodMap().tick(level);
                var rows = c.save().getList("pendingFinds", net.minecraft.nbt.Tag.TAG_COMPOUND);
                h.assertTrue(rows.size() == 1 && rows.getCompound(0).getUUID("finder").equals(state.finder)
                        && rows.getCompound(0).getLongArray("plants").length == 1, "private records lost or multiplied");
                h.assertTrue(!c.foodMap().isKnown(hay) && c.foodMap().knows(hay, state.finder), "premature or lost report");
                c.away().setAwayForTests(false);
                loadAgain(level, state.body);
            });
        }
        h.runAfterDelay(390, () -> {
            Colony c = state.c;
            var worker = (AbstractAntEntity) level.getEntity(state.finder);
            h.assertTrue(worker != null && c.foodMap().knows(hay, state.finder) && !c.foodMap().isKnown(hay),
                    "finder lost private report on return to view");
            switch (outcome) {
                case RETURN -> {
                    BlockPos room = c.nest().getFinishedRoomCenter(level);
                    h.assertTrue(room != null && c.nest().isInside(level, room), "missing connected room");
                    worker.teleportTo(room.getX() + 0.5, room.getY(), room.getZ() + 0.5);
                }
                case DEATH -> worker.kill();
                case CAPTURE -> {
                    worker.paralyseForTests();
                    worker.carriedOff(level);
                }
                case DEPLETION -> {
                    level.setBlock(hay, Blocks.AIR.defaultBlockState(), 3);
                    // The cached scan still lists the hay. The worker is out of detection range.
                    level.setBlock(hay.east(8).below(), Blocks.GRASS_BLOCK.defaultBlockState(), 3);
                    worker.teleportTo(hay.getX() + 8.5, hay.getY(), hay.getZ() + 0.5);
                }
            }
        });
        h.runAfterDelay(425, () -> {
            if (outcome != FinderOutcome.DEPLETION) return;
            Colony c = state.c;
            var worker = (AbstractAntEntity) level.getEntity(state.finder);
            h.assertTrue(worker != null && c.foodMap().knows(hay, state.finder) && !c.foodMap().isKnown(hay),
                    "worker learned of depletion at a distance");
            worker.teleportTo(hay.getX() - 0.5, hay.getY(), hay.getZ() + 0.5);
        });
        h.runAfterDelay(495, () -> {
            Colony c = state.c;
            h.assertTrue(!c.save().contains("pendingFinds"), "stale finder after " + outcome);
            Colony copy = Colony.load(c.save());
            h.assertTrue(copy.foodMap().isKnown(hay) == (outcome == FinderOutcome.RETURN), "wrong report after " + outcome);
            int lost = outcome == FinderOutcome.DEATH || outcome == FinderOutcome.CAPTURE ? 1 : 0;
            h.assertTrue(copy.population().inside(Caste.WORKER) == copy.getCount(Caste.WORKER)
                    && copy.getCount(Caste.WORKER) == state.total - lost && level.getEntity(state.finder) == null,
                    "unbalanced workers after " + outcome);
            h.assertTrue(copy.food().getFood() == 0 && copy.ledger().store() == 0, "empty finder generated food");
            h.succeed();
        });
    }

    private static double flat(BlockPos a, BlockPos b) {
        return Math.hypot(a.getX() - b.getX(), a.getZ() - b.getZ());
    }

    /**
     * An open spot on the ground (air over a grass block, off every hole and tunnel, inside the arena) {@code minOut} to
     * {@code maxOut} blocks from {@code from} that {@code ok} accepts, or null.
     */
    private static BlockPos groundSpot(GameTestHelper helper, Colony colony, BlockPos from, double minOut, double maxOut,
            java.util.function.Predicate<BlockPos> ok) {
        ServerLevel level = helper.getLevel();
        int y = helper.absolutePos(new BlockPos(0, SURFACE, 0)).getY();
        Set<Long> columns = new HashSet<>();
        for (NestPlan.ForagingTunnel tunnel : colony.foragingHoles().tunnels(level)) {
            columns.add(BlockPos.asLong(tunnel.hole().getX(), 0, tunnel.hole().getZ()));
            tunnel.tunnel().forEach(cell -> columns.add(BlockPos.asLong(cell.getX(), 0, cell.getZ())));
        }
        AABB inside = helper.getBounds().inflate(-3, 0, -3);
        for (double r = minOut; r <= maxOut; r += 0.5) {
            for (int a = 0; a < 360; a += 7) {
                BlockPos at = new BlockPos((int) Math.round(from.getX() + r * Math.cos(Math.toRadians(a))), y,
                        (int) Math.round(from.getZ() + r * Math.sin(Math.toRadians(a))));
                double out = flat(at, from);
                if (out >= minOut && out <= maxOut && inside.contains(at.getX() + 0.5, inside.minY + 1, at.getZ() + 0.5)
                        && !columns.contains(BlockPos.asLong(at.getX(), 0, at.getZ())) && level.getBlockState(at).isAir()
                        && level.getBlockState(at.below()).is(Blocks.GRASS_BLOCK) && ok.test(at)) {
                    return at;
                }
            }
        }
        return null;
    }

    /** How many gallery pieces are dug all through. */
    private static int dugPieces(ServerLevel level, com.antcolonies.savanna.colony.Galleries galleries) {
        int dug = 0;
        for (BlockPos piece : galleries.pieceHoles()) {
            if (galleries.digCells(galleries.pieceAt(piece)).stream().allMatch(cell -> com.antcolonies.colony.Nest.isDugOut(level, cell))) {
                dug++;
            }
        }
        return dug;
    }

    /** A tuft of dry grass (on a grass block) with 2 of its 4 pieces cut already, which the colony knows. */
    static BlockPos knownDryTuft(GameTestHelper helper, Colony colony, int x, int z) {
        BlockPos tuft = helper.absolutePos(new BlockPos(x, SURFACE, z));
        helper.getLevel().setBlock(tuft.below(), Blocks.GRASS_BLOCK.defaultBlockState(), 3);
        helper.getLevel().setBlock(tuft, com.antcolonies.savanna.registry.SavannaBlocks.DRY_GRASS.get().defaultBlockState(), 3);
        colony.food().setPiecesCutForTests(tuft, 2);
        colony.foodMap().knowForTests(tuft);
        colony.food().rescanPlantsSoon();
        return tuft;
    }

    /** The comb blocks' layers by age and their nodules, added up: fresh, ripe, old, nodules, layers. */
    static int[] combTotals(ServerLevel level, Colony colony) {
        int[] totals = new int[5];
        for (BlockPos pos : colony.part(SavannaParts.FUNGUS_GARDEN).orElseThrow().getCombs(level)) {
            var state = level.getBlockState(pos);
            totals[0] += com.antcolonies.savanna.block.FungusCombBlock.fresh(state);
            totals[1] += com.antcolonies.savanna.block.FungusCombBlock.ripe(state);
            totals[2] += com.antcolonies.savanna.block.FungusCombBlock.old(state);
            totals[3] += state.getValue(com.antcolonies.savanna.block.FungusCombBlock.NODULES);
            totals[4] += com.antcolonies.savanna.block.FungusCombBlock.layers(state);
        }
        return totals;
    }

    /** Step 2d in the termite scene (see above): nothing while the player looks, then the mound out of sight. */
    private static void moundOnReturn(GameTestHelper helper, Colony colony, long[] phase) {
        ServerLevel level = helper.getLevel();
        long since = level.getGameTime() - phase[1];
        AwayReport report = colony.away().report();
        if (phase[0] == 1 && since >= 60) {
            SavannaMod.LOGGER.info("[away-test] 2d termites back, watched: mound {}, {}", colony.part(SavannaParts.MOUND).orElseThrow().countFinished(level),
                    colony.away().describe(level));
            helper.assertTrue(colony.part(SavannaParts.MOUND).orElseThrow().countFinished(level) == 0 && report.get(AwayReport.What.MOUND_BUILT) == 0,
                    "nothing of the mound should go up while a player looks: " + colony.part(SavannaParts.MOUND).orElseThrow().countFinished(level) + " built");
            colony.population().setViewersForTests(List.of());
            phase[0] = 2;
            phase[1] = level.getGameTime();
        } else if (phase[0] == 2 && (!colony.building().hasWork() || since >= 300)) {
            int finished = colony.part(SavannaParts.MOUND).orElseThrow().countFinished(level);
            SavannaMod.LOGGER.info("[away-test] 2d termites back: mound {} blocks, stage {}, {}", finished, colony.part(SavannaParts.MOUND).orElseThrow().getStage(level),
                    colony.away().describe(level));
            helper.assertTrue(finished > 0 && report.get(AwayReport.What.MOUND_BUILT) > 0, "the mound should have gone up out of sight: "
                    + finished + " blocks, " + report.describe());
            for (BlockPos pos : colony.part(SavannaParts.MOUND).orElseThrow().getParts(level).keySet()) {
                var state = level.getBlockState(pos);
                if (state.getBlock() instanceof com.antcolonies.savanna.block.TermiteMoundBlock) {
                    helper.assertTrue(com.antcolonies.savanna.block.TermiteMoundBlock.isFinished(state)
                            && state.getValue(com.antcolonies.savanna.block.TermiteMoundBlock.AGE) >= 1, "a mound block built while away should be finished and set: "
                                    + pos + " " + state);
                }
            }
            helper.assertTrue(report.get(AwayReport.What.DUG) >= finished, "its soil should have been dug (the galleries under it): "
                    + report.describe());
            helper.succeed();
        }
    }

    /**
     * Step 2c, the termites. 60 old workers in the numbers, no real workers, and 4 tufts of dry grass round the mound,
     * each with 2 of its 4 pieces cut already; the colony knows 3 of them (the 4th nobody has found). By day nothing is
     * foraged (dry grass cannot be eaten from inside). At night the numbers eat the 3 known tufts up (6 pieces into the
     * comb's count); they vanish out of sight and are remembered to grow back 3 days after they were eaten; the unknown
     * tuft is left.
     * <p>Brain part 3, in the same scene: then the species' own rule decides (the profile's {@code forage_at}, with a
     * test clock and a pretend rain): on a dry day 2 more known tufts are left; in the rain by day they are eaten (real Macrotermes forage
     * in the wet); on a dry night with the alarm at 2 nothing is foraged; the alarm calmed but the store full (as the
     * brain last saw it), nothing either; with room again, 2 more tufts are eaten up.
     */
    /**
     * Review R1-37: numbers that join without a known meal (a colony new land puts in, the population command) all got
     * the same meal minute, so a day later all ate in one second (200 workers: a block's worth of comb in a tick) or
     * starved together. Now they are spread over the last meal's length. 120 worker numbers put in at once: about a
     * quarter are due after a quarter of the day, half after half.
     */
    /**
     * R5-2: the comb is a conveyor while away too. The brain knows of 4 old layers; the colony eats all 4 and its
     * foragers bring 6 pieces in. The brain then knows of 6 fresh layers and no old one (before, a piece brought in and
     * a layer eaten cancelled in the one number owed to the blocks, and only 2 fresh layers were known). And with no
     * comb block ever seen (a pair put down and left), the pieces laid away are comb all the same: they ripen and a
     * nodule grows from them.
     */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void aGardenAwayKnowsEveryPieceBroughtInAsFreshCombThoughAsManyOldLayersAreEaten(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TestScenes.deepGround(helper);
        helper.spawn(SavannaEntities.TERMITE_QUEEN.get(), MIDDLE, SURFACE, MIDDLE);
        helper.runAfterDelay(10, () -> {
            Colony colony = TermiteMoundTests.colony(helper);
            helper.assertTrue(colony != null, "no termite colony");
            var garden = colony.part(SavannaParts.FUNGUS_GARDEN).orElseThrow();
            helper.assertTrue(garden.freshKnown() == 0 && garden.ripeKnown() == 0 && garden.oldKnown() == 0, "the new pair should have no comb");
            var ledger = colony.ledger();
            ledger.addStore(4);
            ledger.addRipened(4);
            ledger.addAged(4);
            helper.assertTrue(garden.oldKnown() == 4 && garden.freshKnown() == 0, "4 old layers should be known, not " + garden.oldKnown());
            ledger.addStore(-4); // the workers eat every old layer
            ledger.addStore(6); // and the foragers bring 6 pieces in
            helper.assertTrue(garden.freshKnown() == 6 && garden.ripeKnown() == 0 && garden.oldKnown() == 0, "6 fresh layers and nothing else should be known, not "
                    + garden.freshKnown() + " fresh, " + garden.ripeKnown() + " ripe, " + garden.oldKnown() + " old");
            helper.assertTrue(colony.away().getFoodOwed() == 6, "the blocks are owed the net, 6 layers, not " + colony.away().getFoodOwed());
            int grown = garden.getNodulesGrown();
            garden.setAgeingSpeedForTests(20.0F); // (ripe in seconds; going old stays slow beside the nodules)
            for (int second = 0; second < 3000 && garden.getNodulesGrown() == grown; second++) {
                for (var work : colony.hooks().all(com.antcolonies.colony.ColonyHooks.AWAY_AFTER_NURSES)) {
                    work.work(level);
                }
            }
            helper.assertTrue(garden.getNodulesGrown() > grown, "no nodule grew from the pieces laid away (no comb block was ever seen)");
            helper.succeed();
        });
    }

    @GameTest(template = "arena", timeoutTicks = 200, skyAccess = true)
    public static void termiteNumbersPutInTogetherAreDueTheirMealsSpreadOverADay(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TestScenes.deepGround(helper);
        helper.spawn(SavannaEntities.TERMITE_QUEEN.get(), MIDDLE, SURFACE, MIDDLE);
        helper.onEachTick(() -> noRealWorkers(helper));
        helper.runAfterDelay(10, () -> {
            Colony colony = TermiteMoundTests.colony(helper);
            helper.assertTrue(colony != null, "no termite colony");
            colony.population().setOnForTests(false);
            colony.population().addNewMembers(Caste.WORKER, level.getGameTime(), 120);
        });
        helper.runAfterDelay(60, () -> {
            Colony colony = TermiteMoundTests.colony(helper);
            long now = level.getGameTime();
            long day = colony.profile().worker().mealIntervalTicks();
            int soon = colony.population().hungryAtForTests(level, now + day / 4);
            int half = colony.population().hungryAtForTests(level, now + day / 2);
            int all = colony.population().hungryAtForTests(level, now + day + 2400);
            helper.assertTrue(all >= 120, "only " + all + " of the 120 worker numbers have a meal clock");
            helper.assertTrue(soon >= 20 && soon <= 45 && half >= 50 && half <= 75,
                    "120 numbers put in together should be due their meals evenly over the day: " + soon + " after a quarter of it, "
                            + half + " after half, " + all + " after it all (one meal minute for all: review R1-37)");
            helper.succeed();
        });
    }

    /**
     * Review R1-46: a colony whose queen is gone without having died (discarded, lost with a chunk) while a player is
     * by it was skipped for ever: nothing ticked, and it never died out. Now, missing from loaded, ticking land for the
     * wait, she counts as dead and the colony carries on queenless.
     */
    @GameTest(template = "arena", timeoutTicks = 400, skyAccess = true)
    public static void aTermiteColonyWhoseQueenIsGoneFromLoadedLandCarriesOnQueenless(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TestScenes.deepGround(helper);
        helper.spawn(SavannaEntities.TERMITE_QUEEN.get(), MIDDLE, SURFACE, MIDDLE);
        Colony[] found = new Colony[1];
        helper.runAfterDelay(10, () -> {
            Colony colony = TermiteMoundTests.colony(helper);
            helper.assertTrue(colony != null, "no termite colony");
            found[0] = colony;
            colony.population().setOnForTests(false);
            colony.population().addNewMembers(Caste.WORKER, level.getGameTime(), 30);
            colony.setQueenLostAfterForTests(60L);
            colony.getQueen(level).discard(); // (gone, not killed: nobody told the colony)
        });
        helper.runAfterDelay(50, () -> helper.assertTrue(!found[0].isQueenless(), "the queen counts as dead before the wait is over"));
        helper.runAfterDelay(60, () -> helper.succeedWhen(() -> helper.assertTrue(found[0].isQueenless(),
                "the colony still waits for a queen that is nowhere in its loaded land")));
    }

    /**
     * Review R1-36, the user's call (2026-11-25): the builder numbers work beside a player too, out of sight. A termite
     * colony here (never away) with its workers all in the numbers and its nest not dug. With the near work off (as
     * before the change) the numbers dig nothing and bank no time; with it on they dig the nest, which is out of
     * every player's sight underground.
     */
    @GameTest(template = "arena", timeoutTicks = 900, skyAccess = true)
    public static void termiteBuilderNumbersDigBesideAPlayerOutOfSight(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TestScenes.deepGround(helper);
        helper.spawn(SavannaEntities.TERMITE_QUEEN.get(), MIDDLE, SURFACE, MIDDLE);
        helper.onEachTick(() -> noRealWorkers(helper));
        helper.runAfterDelay(10, () -> {
            Colony colony = TermiteMoundTests.colony(helper);
            helper.assertTrue(colony != null, "no termite colony");
            colony.population().setOnForTests(false);
            colony.population().setViewersForTests(List.of());
            for (long age : new long[] {250000, 100000, 50000, 20000, 5000}) {
                colony.population().addNewMembers(Caste.WORKER, level.getGameTime() - age, 20);
            }
            helper.assertTrue(colony.building().buildersInside(level) > 0, "no builders among the numbers");
            colony.building().setNearForTests(false);
        });
        helper.runAfterDelay(200, () -> {
            Colony colony = TermiteMoundTests.colony(helper);
            helper.assertTrue(colony.away().report().get(AwayReport.What.DUG) == 0 && !colony.building().hasWork(),
                    "with the near work off the numbers should dig nothing: " + colony.away().report().get(AwayReport.What.DUG));
            colony.building().setNearForTests(true);
        });
        helper.runAfterDelay(500, () -> {
            Colony colony = TermiteMoundTests.colony(helper);
            helper.assertTrue(colony.away().report().get(AwayReport.What.DUG) > 0, "the builder numbers should dig the nest beside a player: "
                    + colony.away().describe(level) + ", work " + colony.building().work());
            helper.succeed();
        });
    }

    /**
     * Review R1-35, the user's call (2026-11-25): a night the player slept through is foraged by the numbers. The scene
     * of the test below at midday: 60 old workers in the numbers and 3 known dry tufts with 2 of their 4 pieces left.
     * By day nothing is foraged. Then a night of 500 seconds is jumped over (as a bed does): in that one pass the
     * numbers bring the 6 pieces in, and the tufts vanish out of sight after.
     * <p>Review R5-52, the same scene: the day clock's jump is read whole (a bed's jump forward, and {@code /time set
     * day} at night, a jump many days back, both give the rest of the night; a clock that just runs gives nothing),
     * and before the night is jumped the day clock stands still at midday for 90 seconds: the numbers forage a night's
     * share of that time, so pieces come in with no night at all.
     */
    @GameTest(template = "arena", timeoutTicks = 2700, skyAccess = true)
    public static void aNightSleptThroughIsForagedByTheTermiteNumbers(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TestScenes.deepGround(helper);
        helper.spawn(SavannaEntities.TERMITE_QUEEN.get(), MIDDLE, SURFACE, MIDDLE);
        List<BlockPos> tufts = new ArrayList<>();
        int[] foodBefore = new int[1];
        TestClock.still(helper, 12.0); // midday, and it stays midday
        helper.onEachTick(() -> noRealWorkers(helper));
        helper.runAfterDelay(10, () -> {
            Colony colony = TermiteMoundTests.colony(helper);
            helper.assertTrue(colony != null, "no termite colony");
            colony.population().setOnForTests(false);
            colony.population().setViewersForTests(List.of());
            TermiteScenes.digNestAtOnce(level, colony);
            colony.population().addNewMembers(Caste.WORKER, level.getGameTime() - 250000, 60);
            com.antcolonies.savanna.colony.Galleries.of(colony).setSwitchForTests(false);
            int[][] spots = {{MIDDLE + 6, MIDDLE}, {MIDDLE - 6, MIDDLE}, {MIDDLE, MIDDLE + 6}};
            for (int[] spot : spots) {
                BlockPos tuft = helper.absolutePos(new BlockPos(spot[0], SURFACE, spot[1]));
                level.setBlock(tuft.below(), Blocks.GRASS_BLOCK.defaultBlockState(), 3);
                level.setBlock(tuft, com.antcolonies.savanna.registry.SavannaBlocks.DRY_GRASS.get().defaultBlockState(), 3);
                colony.food().setPiecesCutForTests(tuft, 2);
                colony.foodMap().knowForTests(tuft);
                tufts.add(tuft);
            }
            colony.food().rescanPlantsSoon();
            foodBefore[0] = colony.food().getFood();
            colony.field().setOnForTests(true);
        });
        helper.runAfterDelay(300, () -> {
            Colony colony = TermiteMoundTests.colony(helper);
            helper.assertTrue(!colony.isForagingTime(level) && colony.food().getFood() == foodBefore[0], "nothing should be foraged by day: "
                    + colony.food().getFood() + ", was " + foodBefore[0]);
            helper.assertTrue(colony.foragingTicksBetween(level, 13000, 23000) >= 8000 && colony.foragingTicksBetween(level, 1000, 11000) == 0,
                    "a night should count as the termites' foraging time and a day not: " + colony.foragingTicksBetween(level, 13000, 23000)
                            + " and " + colony.foragingTicksBetween(level, 1000, 11000));
            long[] bed = com.antcolonies.colony.FieldLife.clockJump(24000L * 5 + 15000, 100, 24000L * 6, 120);
            long[] setDay = com.antcolonies.colony.FieldLife.clockJump(24000L * 5 + 15000, 100, 1000, 120);
            helper.assertTrue(bed != null && colony.foragingTicksBetween(level, bed[0], bed[1]) >= 6000,
                    "a bed's jump from 21:00 to the morning should give the rest of the night");
            helper.assertTrue(setDay != null && colony.foragingTicksBetween(level, setDay[0], setDay[1]) >= 6000,
                    "/time set day at 21:00 (a jump back to the first day) should give the rest of the night too");
            helper.assertTrue(com.antcolonies.colony.FieldLife.clockJump(24000L * 5 + 15000, 100, 24000L * 5 + 15020, 120) == null,
                    "a day clock that just runs has not jumped");
            colony.field().setClockStandsForTests(true); // the daylight cycle is switched off at midday
        });
        helper.runAfterDelay(2100, () -> {
            Colony colony = TermiteMoundTests.colony(helper);
            helper.assertTrue(!colony.isForagingTime(level) && colony.food().getFood() > foodBefore[0],
                    "with the day clock standing still at midday the numbers should forage a night's share: " + colony.food().getFood() + ", was " + foodBefore[0]);
            colony.field().setClockStandsForTests(null);
            colony.field().forageSkippedNight(level, 500);
            helper.assertTrue(colony.food().getFood() == foodBefore[0] + 6, "the night slept through should bring the 6 pieces in: "
                    + colony.food().getFood() + ", was " + foodBefore[0]);
        });
        helper.runAfterDelay(2400, () -> {
            for (BlockPos tuft : tufts) {
                helper.assertTrue(level.getBlockState(tuft).isAir(), "a tuft eaten up in the night slept through should be gone: " + tuft);
            }
            helper.succeed();
        });
    }

    @GameTest(template = "arena", timeoutTicks = 4900, skyAccess = true)
    public static void termiteNumbersForageKnownDryGrassOnlyAtNightOrInTheRain(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TestScenes.deepGround(helper);
        helper.spawn(SavannaEntities.TERMITE_QUEEN.get(), MIDDLE, SURFACE, MIDDLE);
        List<BlockPos> tufts = new ArrayList<>();
        int[] foodBefore = new int[1];
        long[] nightFrom = new long[1];
        List<BlockPos> more = new ArrayList<>(); // (brain part 3: the tufts of the later phases)
        TestClock clock = TestClock.moving(helper, 12.0); // midday
        helper.onEachTick(() -> noRealWorkers(helper));
        helper.runAfterDelay(10, () -> {
            Colony colony = TermiteMoundTests.colony(helper);
            helper.assertTrue(colony != null, "no termite colony");
            colony.population().setOnForTests(false); // no swapping: the numbers stay numbers
            colony.population().setViewersForTests(List.of());
            TermiteScenes.digNestAtOnce(level, colony);
            colony.population().addNewMembers(Caste.WORKER, level.getGameTime() - 250000, 60);
            // (This test counts food coming in: all have just eaten, so none eats comb meanwhile. Numbers put in
            // together are due their meals spread over the day since review R1-37.)
            colony.population().setLastAteForTests(level, Caste.WORKER, level.getGameTime());
            // Step 2c's rule with the 2 holes of before (the galleries' night holes have their own scene, step 4 below).
            com.antcolonies.savanna.colony.Galleries.of(colony).setSwitchForTests(false);
            int[][] spots = {{MIDDLE + 6, MIDDLE}, {MIDDLE - 6, MIDDLE}, {MIDDLE, MIDDLE + 6}, {MIDDLE, MIDDLE - 6}};
            for (int[] spot : spots) {
                BlockPos tuft = helper.absolutePos(new BlockPos(spot[0], SURFACE, spot[1]));
                level.setBlock(tuft.below(), Blocks.GRASS_BLOCK.defaultBlockState(), 3);
                level.setBlock(tuft, com.antcolonies.savanna.registry.SavannaBlocks.DRY_GRASS.get().defaultBlockState(), 3);
                colony.food().setPiecesCutForTests(tuft, 2);
                tufts.add(tuft);
            }
            for (int i = 0; i < 3; i++) {
                colony.foodMap().knowForTests(tufts.get(i));
            }
            colony.food().rescanPlantsSoon();
            foodBefore[0] = colony.food().getFood();
            colony.field().setOnForTests(true);
        });
        helper.runAfterDelay(500, () -> {
            Colony colony = TermiteMoundTests.colony(helper);
            SavannaMod.LOGGER.info("[away-test] 2c termites by day: food {}{}", colony.food().getFood(), colony.field().describe());
            for (BlockPos tuft : tufts) {
                helper.assertTrue(colony.food().getPiecesCut(tuft) == 2, "nothing should be foraged by day: " + tuft + " cut "
                        + colony.food().getPiecesCut(tuft));
            }
            helper.assertTrue(colony.field().remembers(tufts.get(0)) && !colony.field().remembers(tufts.get(3)),
                    "the brain should remember the known tufts only");
            helper.assertTrue(colony.food().getFood() == foodBefore[0], "no food by day: " + colony.food().getFood());
            clock.skipTo(colony, TestClock.Phase.NIGHT); // sunset
            nightFrom[0] = level.getGameTime();
        });
        helper.runAfterDelay(1500, () -> {
            Colony colony = TermiteMoundTests.colony(helper);
            SavannaMod.LOGGER.info("[away-test] 2c termites at night: food {}{}", colony.food().getFood(), colony.field().describe());
            long regrowth = colony.profile().section(SavannaNumbers.REGROWTH).orElseThrow().ticks();
            for (int i = 0; i < 3; i++) {
                BlockPos tuft = tufts.get(i);
                helper.assertTrue(level.getBlockState(tuft).isAir(), "a known tuft should be eaten up at night and gone: " + tuft);
                long growsAt = colony.part(com.antcolonies.savanna.colony.SavannaParts.BARE_PATCHES).orElseThrow().growsAtForTests(tuft);
                helper.assertTrue(growsAt > nightFrom[0] + regrowth && growsAt <= level.getGameTime() + regrowth,
                        "the tuft should grow back 3 days after it was eaten: " + growsAt);
                helper.assertTrue(!colony.foodMap().isKnown(tuft), "an eaten-up tuft should be forgotten: " + tuft);
            }
            helper.assertTrue(level.getBlockState(tufts.get(3)).is(com.antcolonies.savanna.registry.SavannaBlocks.DRY_GRASS.get())
                    && colony.food().getPiecesCut(tufts.get(3)) == 2, "the tuft nobody found should be left: cut " + colony.food().getPiecesCut(tufts.get(3)));
            helper.assertTrue(colony.food().getFood() == foodBefore[0] + 6, "6 pieces should have come in: " + colony.food().getFood()
                    + ", was " + foodBefore[0]);
            // Brain part 3: the species' own rule with rain too: a dry day first (the next sunrise), 2 more known tufts.
            clock.skipTo(colony, TestClock.Phase.DAY);
            colony.setRainForTests(false);
            more.add(knownDryTuft(helper, colony, MIDDLE + 6, MIDDLE + 6));
            more.add(knownDryTuft(helper, colony, MIDDLE - 6, MIDDLE - 6));
        });
        helper.runAfterDelay(1800, () -> {
            Colony colony = TermiteMoundTests.colony(helper);
            helper.assertTrue(!colony.isForagingTime(level), "a dry day should be no foraging time for termites");
            for (BlockPos tuft : more) {
                helper.assertTrue(colony.field().remembers(tuft) && colony.food().getPiecesCut(tuft) == 2,
                        "a known tuft should be remembered and left on a dry day: " + tuft + " cut " + colony.food().getPiecesCut(tuft));
            }
            colony.setRainForTests(true); // rain by day: real Macrotermes forage in the wet too
            foodBefore[0] = colony.food().getFood();
        });
        helper.runAfterDelay(2900, () -> {
            Colony colony = TermiteMoundTests.colony(helper);
            SavannaMod.LOGGER.info("[away-test] part 3 termites in the rain: food {}{}", colony.food().getFood(), colony.field().describe());
            helper.assertTrue(colony.isForagingTime(level), "rain should be foraging time for termites, by day too");
            for (BlockPos tuft : more) {
                helper.assertTrue(level.getBlockState(tuft).isAir(), "a known tuft should be eaten up in the rain: " + tuft);
            }
            helper.assertTrue(colony.food().getFood() == foodBefore[0] + 4, "4 pieces should have come in during the rain: "
                    + colony.food().getFood() + ", was " + foodBefore[0]);
            // A dry night, but an enemy at the foragers there: the alarm keeps the ground round it unforaged (the rework,
            // step 3: only where the trouble is felt, not the whole colony).
            more.clear();
            more.add(knownDryTuft(helper, colony, MIDDLE + 6, MIDDLE - 6));
            more.add(knownDryTuft(helper, colony, MIDDLE - 6, MIDDLE + 6));
            clock.skipTo(colony, TestClock.Phase.NIGHT); // a dry night
            colony.setRainForTests(false);
            colony.part(SavannaParts.ALARM).orElseThrow().trouble(level, com.antcolonies.savanna.colony.Alarm.Kind.FOE, colony.getCenter());
            foodBefore[0] = colony.food().getFood();
        });
        helper.runAfterDelay(3200, () -> {
            Colony colony = TermiteMoundTests.colony(helper);
            for (BlockPos tuft : more) {
                helper.assertTrue(colony.part(SavannaParts.ALARM).orElseThrow().keepsIn(level, tuft), "the alarm should still be felt at " + tuft);
                helper.assertTrue(colony.field().remembers(tuft) && colony.food().getPiecesCut(tuft) == 2,
                        "nothing should be foraged while the alarm keeps everyone in: " + tuft + " cut " + colony.food().getPiecesCut(tuft));
            }
            // The alarm calms, but the food store is full (as the brain last saw it).
            colony.part(SavannaParts.ALARM).orElseThrow().calmForTests();
            colony.food().setRoomForTests(0);
        });
        helper.runAfterDelay(3500, () -> {
            Colony colony = TermiteMoundTests.colony(helper);
            helper.assertTrue(colony.isForagingTime(level), "a calm night should be foraging time");
            for (BlockPos tuft : more) {
                helper.assertTrue(colony.food().getPiecesCut(tuft) == 2, "nothing should be foraged while the store has no room: " + tuft
                        + " cut " + colony.food().getPiecesCut(tuft));
            }
            helper.assertTrue(colony.food().getFood() == foodBefore[0], "no food with the store full: " + colony.food().getFood());
            colony.food().setRoomForTests(null); // room again
        });
        helper.runAfterDelay(4600, () -> {
            Colony colony = TermiteMoundTests.colony(helper);
            for (BlockPos tuft : more) {
                helper.assertTrue(level.getBlockState(tuft).isAir(), "with room again the tuft should be eaten up: " + tuft);
            }
            helper.assertTrue(colony.food().getFood() == foodBefore[0] + 4, "4 pieces should have come in: " + colony.food().getFood()
                    + ", was " + foodBefore[0]);
            helper.succeed();
        });
    }

    /**
     * Termites underground step 4, away and speed (the user's answers, 2026-10-17). A Macrotermes colony with its nest
     * and its 4 arms of gallery dug, 38 worker numbers (30 old enough to forage), the galleries reaching 26 blocks. By
     * the farthest hole: a dry tuft the colony knows with 1 piece left, and one it does not know (the brain sees it
     * round the hole: its picture of the land). Far from every hole: another known tuft. The queen is frozen and the
     * colony goes away.
     * <p>A night away: the night's holes are picked from the holes the brain remembers dug, the one by known food among
     * them, the others from the outer half of the web first (the far holes); the numbers graze only round them (the far
     * tuft is left, the one by the hole eaten up); the unknown tuft by the hole is found; the report counts the night,
     * the holes and the find. Then 600 young builders join, and hay the colony knows lies far from every hole.
     * <p>Back: the builders' time grows the galleries out of sight: a piece out to the hay first, then more, each dug,
     * within the workers' budget and the reach; the report counts them.
     * <p>Away again: 11 days go by, a known tuft with 1 piece left lies by a grown far piece, and at night the numbers
     * eat it up from that piece's hole. Back: every far piece that led to no food is filled in at once (not one every 10
     * seconds), the piece foraged from while away stays, and the report counts the fills.
     */
    @GameTest(template = "arena", timeoutTicks = 9000, skyAccess = true)
    public static void aTermiteColonyAwayForagesFromTheNightsHolesAndGrowsItsGalleriesOnReturn(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        level.getServer().tickRateManager().setTickRate(2000.0F);
        int mid = 32;
        int reach = 26;
        for (int x = 0; x <= 64; x++) {
            for (int z = 0; z <= 64; z++) {
                for (int y = 0; y < SURFACE - 1; y++) {
                    helper.setBlock(x, y, z, Blocks.DIRT);
                }
                helper.setBlock(x, SURFACE - 1, z, Blocks.GRASS_BLOCK);
            }
        }
        helper.spawn(SavannaEntities.TERMITE_QUEEN.get(), mid, SURFACE, mid);
        TestClock clock = TestClock.still(helper, 12); // midday: the foragers stay in
        helper.onEachTick(() -> noRealWorkers(helper));
        Colony[] the = {null};
        CompoundTag[] queenOnDisk = {null};
        int[] stage = {0};
        long[] since = {0};
        BlockPos[] far = {null}; // the farthest hole
        BlockPos[] spot = new BlockPos[5]; // the known tuft by it, the unknown tuft by it, the far known tuft, the hay, the tuft by a grown piece
        BlockPos[] grown = {null}; // the grown far piece foraged from while away
        int[] dugBefore = {0};
        int[] lastLength = {-1};
        long[] agedAt = {0};
        int[] fillsBefore = {0};
        Set<BlockPos> piecesBefore = new HashSet<>();
        helper.runAfterDelay(10, () -> {
            Colony colony = TermiteMoundTests.colony(helper);
            helper.assertTrue(colony != null, "no termite colony");
            the[0] = colony;
            colony.population().setOnForTests(false); // no swapping: the numbers stay numbers
            colony.population().setViewersForTests(List.of());
            long now = level.getGameTime();
            colony.population().addNewMembers(Caste.WORKER, now - colony.profile().worker().builderUntilTicks() - 1000, 30);
            colony.population().addNewMembers(Caste.WORKER, now - colony.profile().worker().nurseUntilTicks() - 1000, 8);
            TermiteScenes.digNestAtOnce(level, colony); // (the nest of a colony with workers, not the founders' chamber)
            com.antcolonies.savanna.colony.Galleries.of(colony).setSwitchForTests(true);
            com.antcolonies.savanna.colony.Galleries.of(colony).setReachForTests(reach);
            colony.field().setOnForTests(true);
            stage[0] = 1;
        });
        helper.onEachTick(() -> {
            Colony colony = the[0];
            if (colony == null || stage[0] == 0) {
                return;
            }
            com.antcolonies.savanna.colony.Galleries galleries = com.antcolonies.savanna.colony.Galleries.of(colony);
            List<NestPlan.ForagingTunnel> tunnels = colony.foragingHoles().tunnels(level);
            BlockPos center = colony.getCenter();
            int graze = colony.profile().section(SavannaNumbers.GALLERIES).orElseThrow().foodRadius();
            int pieceLength = colony.profile().section(SavannaNumbers.GALLERIES).orElseThrow().pieceLength();
            List<BlockPos> holes = tunnels.stream().map(NestPlan.ForagingTunnel::hole).distinct().toList();
            AwayReport report = colony.away().report();
            long tick = helper.getTick();
            if (tick % 200 == 0) {
                SavannaMod.LOGGER.info("[step4-test] tick {}: stage {}{} | {}", tick, stage[0], galleries.describe(level), report.describe());
            }
            switch (stage[0]) {
                case 1 -> { // the arms planned and dug (by the test, at once): then the tufts
                    for (NestPlan.ForagingTunnel tunnel : tunnels) {
                        for (BlockPos cell : galleries.digCells(tunnel)) {
                            if (!com.antcolonies.colony.Nest.isDugOut(level, cell)) {
                                level.setBlock(cell, Blocks.AIR.defaultBlockState(), 3);
                            }
                        }
                    }
                    if (galleries.tipCount() < 3 || !galleries.dugHolesForTests().containsAll(holes)) {
                        helper.assertTrue(tick < 1500, "the arms were not planned and dug, or the brain does not remember their holes dug:"
                                + galleries.describe(level) + " remembered " + galleries.dugHolesForTests().size() + " of " + holes.size());
                        since[0] = 0;
                        return;
                    }
                    if (++since[0] < 60) {
                        return;
                    }
                    // The farthest hole with room beside it for a tuft no other hole grazes.
                    for (BlockPos hole : holes.stream().sorted(java.util.Comparator.comparingDouble(hole -> -flat(hole, center))).toList()) {
                        spot[0] = groundSpot(helper, colony, hole, 2, 4,
                                at -> holes.stream().allMatch(other -> other.equals(hole) || flat(other, at) > graze + 0.5));
                        if (spot[0] != null && flat(hole, center) >= galleries.reach() / 2.0) {
                            far[0] = hole;
                            break;
                        }
                    }
                    helper.assertTrue(far[0] != null, "no room for a tuft by a far hole:" + galleries.describe(level));
                    spot[1] = groundSpot(helper, colony, far[0], 2, 4, at -> flat(at, spot[0]) >= 2);
                    spot[2] = groundSpot(helper, colony, center, 9, 20, at -> holes.stream().allMatch(hole -> flat(hole, at) > graze + 2.5));
                    helper.assertTrue(spot[1] != null && spot[2] != null, "no room for the other tufts");
                    for (int i = 0; i < 3; i++) {
                        level.setBlock(spot[i], com.antcolonies.savanna.registry.SavannaBlocks.DRY_GRASS.get().defaultBlockState(), 3);
                        colony.food().setPiecesCutForTests(spot[i], i == 0 ? 3 : 2);
                        if (i != 1) {
                            colony.foodMap().knowForTests(spot[i]);
                        }
                    }
                    colony.food().rescanPlantsSoon();
                    SavannaMod.LOGGER.info("[step4-test] tick {}: far hole {}, tufts {}", tick, helper.relativePos(far[0]),
                            java.util.Arrays.stream(spot, 0, 3).map(helper::relativePos).toList());
                    since[0] = 0;
                    stage[0] = 2;
                }
                case 2 -> { // the brain has looked: then away
                    if (!colony.field().remembers(spot[0]) || !colony.field().remembers(spot[2]) || !colony.field().seesUnknown(spot[1])) {
                        helper.assertTrue(++since[0] < 600, "the brain did not see the tufts (known " + colony.field().remembers(spot[0]) + "/"
                                + colony.field().remembers(spot[2]) + ", the unknown one in its picture " + colony.field().seesUnknown(spot[1]) + ")");
                        return;
                    }
                    helper.assertTrue(!colony.foodMap().isKnown(spot[1]), "the colony should not know the tuft nobody found");
                    colony.away().setOnForTests(true);
                    colony.away().setGraceForTests(20L);
                    queenOnDisk[0] = freezeAndUnload(colony, level, colony.getQueen(level));
                    colony.away().setAwayForTests(true);
                    since[0] = 0;
                    stage[0] = 3;
                }
                case 3 -> { // away: a night
                    if (!colony.away().isAway(level)) {
                        helper.assertTrue(++since[0] < 400, "the colony did not go away");
                        return;
                    }
                    clock.skipTo(colony, TestClock.Phase.NIGHT);
                    lastLength[0] = galleries.length();
                    since[0] = 0;
                    stage[0] = 4;
                }
                case 4 -> { // the night's holes, the graze round them, the find
                    // (the tuft eaten up takes the numbers a while: 400 ticks were not always enough, 2 runs in 4 cut 3 of
                    // its 4 pieces by then, docs/BUGS.md 50; they get up to 2000, as in stage 9)
                    boolean tuftEaten = colony.food().getPiecesCut(spot[0]) >= 4 || level.getBlockState(spot[0]).isAir();
                    if (++since[0] < 400 || !tuftEaten && since[0] < 2000) {
                        return;
                    }
                    Set<BlockPos> tonight = galleries.tonight();
                    SavannaMod.LOGGER.info("[step4-test] tick {}: tonight's holes {}, field {}", tick, tonight.stream().map(helper::relativePos).toList(),
                            colony.field().describe());
                    helper.assertTrue(!tonight.isEmpty() && galleries.dugHolesForTests().containsAll(tonight),
                            "the night's holes while away should be picked from the holes remembered dug: " + tonight);
                    helper.assertTrue(tonight.contains(far[0]), "the hole by the known tuft should open first: " + tonight);
                    List<BlockPos> unfed = tonight.stream().filter(hole -> flat(hole, spot[0]) > graze && flat(hole, spot[2]) > graze).toList();
                    boolean outerLeft = holes.stream().anyMatch(hole -> !hole.equals(far[0]) && flat(hole, center) >= galleries.reach() / 2.0);
                    helper.assertTrue(unfed.isEmpty() || !outerLeft || unfed.stream().anyMatch(hole -> flat(hole, center) >= galleries.reach() / 2.0),
                            "the holes opened to explore should come from the outer half first: " + unfed.stream().map(helper::relativePos).toList());
                    // (eaten up: every piece cut; the block goes once the land is shown again)
                    helper.assertTrue(colony.food().getPiecesCut(spot[0]) >= 4 || level.getBlockState(spot[0]).isAir(),
                            "the known tuft by the open hole should be eaten up: cut " + colony.food().getPiecesCut(spot[0]));
                    helper.assertTrue(colony.field().remembers(spot[2]) && colony.food().getPiecesCut(spot[2]) == 2,
                            "the known tuft far from every hole should be left (no hole open near it): cut " + colony.food().getPiecesCut(spot[2]));
                    helper.assertTrue(!colony.field().seesUnknown(spot[1]) && (colony.foodMap().isKnown(spot[1]) || level.getBlockState(spot[1]).isAir()
                            || colony.food().getPiecesCut(spot[1]) > 2), "the tuft by the open hole should have been found");
                    helper.assertTrue(report.get(AwayReport.What.FORAGING_NIGHTS) >= 1 && report.get(AwayReport.What.HOLES_OPENED) >= tonight.size()
                            && report.get(AwayReport.What.FOUND_FROM_HOLES) >= 1, "the report should count the night, its holes and the find: "
                            + report.describe());
                    // 600 young builders join, and hay the colony knows lies far from every hole.
                    clock.skipTo(colony, TestClock.Phase.DAY);
                    colony.population().addNewMembers(Caste.WORKER, level.getGameTime() - colony.profile().worker().nurseUntilTicks() - 1000, 600);
                    spot[3] = groundSpot(helper, colony, center, 17, 22, at -> holes.stream().allMatch(hole -> flat(hole, at) > 12) && flat(at, spot[2]) > 10);
                    helper.assertTrue(spot[3] != null, "no room for the hay far from every hole");
                    level.setBlock(spot[3], Blocks.HAY_BLOCK.defaultBlockState(), 3);
                    colony.foodMap().knowForTests(spot[3]);
                    since[0] = 0;
                    stage[0] = 5;
                }
                case 5 -> { // the builders work the time away: then back
                    if (++since[0] < 400) {
                        return;
                    }
                    helper.assertTrue(galleries.length() == lastLength[0], "the galleries grew while away (the land is not loaded then):"
                            + galleries.describe(level));
                    dugBefore[0] = dugPieces(level, galleries);
                    lastLength[0] = galleries.length();
                    colony.away().setAwayForTests(false);
                    loadAgain(level, queenOnDisk[0]);
                    SavannaMod.LOGGER.info("[step4-test] tick {}: back, {} pieces dug", tick, dugBefore[0]);
                    since[0] = 0;
                    stage[0] = 6;
                }
                case 6 -> { // the galleries grow out of sight with the builders' time
                    if (galleries.length() != lastLength[0]) {
                        lastLength[0] = galleries.length();
                        since[0] = 0;
                        return;
                    }
                    if (++since[0] < 300) {
                        return;
                    }
                    int pieces = report.get(AwayReport.What.GALLERY_PIECES);
                    helper.assertTrue(pieces >= 2 && report.get(AwayReport.What.GALLERY_BLOCKS) >= pieces,
                            "the builders' time should have grown the galleries on return: " + report.describe() + galleries.describe(level));
                    // (The piece to the known hay is planned on the tick the colony is back, by the catch-up or by the
                    // colony's own food check, whichever runs first; since the catch-up runs in slices across the second
                    // (tick spikes, 2026-11-10) it is the food check, so the away report need not count it.)
                    com.antcolonies.colony.FoodWays.NewTunnel toHay = colony.nest().foodWays().getNewTunnels().stream()
                            .filter(tunnel -> tunnel.food().equals(spot[3])).findFirst().orElse(null);
                    helper.assertTrue(toHay != null || report.get(AwayReport.What.GALLERY_TO_FOOD) >= 1,
                            "a piece should have grown out to the known hay first: " + report.describe());
                    helper.assertTrue(toHay != null && galleries.hasPiece(toHay.tunnel().hole()), "no gallery piece out to the hay:"
                            + galleries.describe(level));
                    helper.assertTrue(galleries.digCells(galleries.pieceAt(toHay.tunnel().hole())).stream()
                            .allMatch(cell -> com.antcolonies.colony.Nest.isDugOut(level, cell)), "the piece out to the hay should be dug out of sight");
                    int dug = dugPieces(level, galleries);
                    helper.assertTrue(dug >= dugBefore[0] + pieces - 1, "the pieces grown should be dug out of sight: " + dug + " dug, "
                            + dugBefore[0] + " before, " + pieces + " grown");
                    helper.assertTrue(galleries.length() <= galleries.lengthAllowed() + 2 * (pieceLength + 3),
                            "the galleries grew past what the workers allow:" + galleries.describe(level));
                    for (NestPlan.ForagingTunnel tunnel : tunnels) {
                        helper.assertTrue(flat(tunnel.hole(), center) <= reach + 2.5, "a hole at " + helper.relativePos(tunnel.hole())
                                + " lies past the reach of " + reach);
                    }
                    // Away again: a known tuft with 1 piece left by the farthest grown piece that leads on from no other, dug out
                    // (one grown piece may still wait to be dug, see above, and a hole not dug never opens).
                    for (BlockPos piece : galleries.pieceHoles()) {
                        piecesBefore.add(piece);
                        boolean pieceDug = galleries.digCells(galleries.pieceAt(piece)).stream().allMatch(cell -> com.antcolonies.colony.Nest.isDugOut(level, cell));
                        if (pieceDug && !galleries.isFirstArm(piece) && galleries.isLeaf(piece) && !piece.equals(toHay.tunnel().hole())
                                && (grown[0] == null || flat(piece, center) > flat(grown[0], center))) {
                            grown[0] = piece;
                        }
                    }
                    helper.assertTrue(grown[0] != null, "no grown far piece:" + galleries.describe(level));
                    spot[4] = groundSpot(helper, colony, grown[0], 2, 3.5, at -> true);
                    helper.assertTrue(spot[4] != null, "no room for a tuft by the grown piece " + helper.relativePos(grown[0]));
                    level.setBlock(spot[4], com.antcolonies.savanna.registry.SavannaBlocks.DRY_GRASS.get().defaultBlockState(), 3);
                    colony.food().setPiecesCutForTests(spot[4], 3);
                    colony.foodMap().knowForTests(spot[4]);
                    colony.food().rescanPlantsSoon();
                    colony.population().addNewMembers(Caste.WORKER, level.getGameTime() - colony.profile().worker().builderUntilTicks() - 1000, 300);
                    SavannaMod.LOGGER.info("[step4-test] tick {}: grown {}; a tuft by the piece to {}", tick, report.describe(), helper.relativePos(grown[0]));
                    since[0] = 0;
                    stage[0] = 7;
                }
                case 7 -> { // the brain has seen the tuft: away again
                    if (!colony.field().remembers(spot[4])) {
                        helper.assertTrue(++since[0] < 600, "the brain did not see the tuft by the grown piece");
                        return;
                    }
                    queenOnDisk[0] = freezeAndUnload(colony, level, colony.getQueen(level));
                    colony.away().setAwayForTests(true);
                    since[0] = 0;
                    stage[0] = 8;
                }
                case 8 -> { // away: 11 days go by, then a night
                    if (!colony.away().isAway(level)) {
                        helper.assertTrue(++since[0] < 400, "the colony did not go away again");
                        return;
                    }
                    galleries.ageForTests(11 * 24000L);
                    agedAt[0] = level.getGameTime();
                    fillsBefore[0] = galleries.fills();
                    clock.skipTo(colony, TestClock.Phase.NIGHT);
                    since[0] = 0;
                    stage[0] = 9;
                }
                case 9 -> { // the numbers eat the tuft from the grown piece's hole (the hay first, it is richer): then back
                    boolean eaten = colony.food().getPiecesCut(spot[4]) >= 4 || level.getBlockState(spot[4]).isAir();
                    if (++since[0] < 100 || !eaten && since[0] < 2000) {
                        return;
                    }
                    helper.assertTrue(galleries.tonight().contains(grown[0]), "the grown piece's hole by known food should open: "
                            + galleries.tonight().stream().map(helper::relativePos).toList());
                    helper.assertTrue(colony.food().getPiecesCut(spot[4]) >= 4 || level.getBlockState(spot[4]).isAir(),
                            "the tuft by the grown piece should be eaten up: cut " + colony.food().getPiecesCut(spot[4]));
                    helper.assertTrue(galleries.fills() == fillsBefore[0], "nothing should be filled in while away (the land waits for the return)");
                    clock.skipTo(colony, TestClock.Phase.DAY);
                    colony.away().setAwayForTests(false);
                    loadAgain(level, queenOnDisk[0]);
                    since[0] = 0;
                    stage[0] = 10;
                }
                case 10 -> { // back: every branch due filled in at once
                    if (++since[0] < 200) {
                        return;
                    }
                    SavannaMod.LOGGER.info("[step4-test] tick {}: back again, {} filled in{} | {}", tick, galleries.fills() - fillsBefore[0],
                            galleries.describe(level), report.describe());
                    helper.assertTrue(galleries.hasPiece(grown[0]), "the piece the numbers foraged from while away was filled in");
                    int filled = galleries.fills() - fillsBefore[0];
                    helper.assertTrue(filled >= 1 && report.get(AwayReport.What.FILLED_IN) == filled && report.get(AwayReport.What.FILLED_BLOCKS) > 0,
                            "the branches due should be filled in on return and counted: " + filled + " filled; " + report.describe());
                    for (BlockPos piece : galleries.pieceHoles()) {
                        helper.assertTrue(!piecesBefore.contains(piece) || galleries.isFirstArm(piece) || galleries.lastUsed(piece) >= agedAt[0],
                                "the piece to " + helper.relativePos(piece) + " led to no food for 11 days and was not filled in at once:"
                                        + galleries.describe(level));
                    }
                    helper.succeed();
                }
                default -> {
                }
            }
        });
    }

    /**
     * Brain step 4g, step 4, harm out of sight (the user's decisions of 2026-10-18), the termites. 60 old worker numbers,
     * galleries off, and a place 10 blocks east where hostiles were seen 6 times (strength 6: not an attack, so no hole
     * closes and the termites still graze there). At night, with no hostile really there (loaded land), the numbers eat
     * two known tufts by it and nobody is lost: nobody dies of a mere memory. Then a husk stands there (out of sight):
     * at the next tufts some numbers are lost (no piece from those trips), the headcount drops by as many, and a body
     * found by nestmates (likely 10 blocks out) counts in the memory as a death. With the husk gone, the chance is 0 again.
     */
    @GameTest(template = "arena", timeoutTicks = 3000, skyAccess = true)
    public static void termiteNumbersAreLostOutOfSightOnlyWhereAHostileReallyIs(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TestScenes.deepGround(helper);
        helper.spawn(SavannaEntities.TERMITE_QUEEN.get(), MIDDLE, SURFACE, MIDDLE);
        BlockPos place = helper.absolutePos(new BlockPos(MIDDLE + 10, SURFACE, MIDDLE));
        List<BlockPos> first = new ArrayList<>();
        List<BlockPos> second = new ArrayList<>();
        int[] before = new int[2];
        net.minecraft.world.entity.Mob[] husk = new net.minecraft.world.entity.Mob[1];
        TestClock clock = TestClock.moving(helper, 12.0);
        helper.onEachTick(() -> noRealWorkers(helper));
        helper.runAfterDelay(10, () -> {
            Colony colony = TermiteMoundTests.colony(helper);
            helper.assertTrue(colony != null, "no termite colony");
            colony.population().setOnForTests(false); // no swapping: the numbers stay numbers
            colony.population().setViewersForTests(List.of());
            TermiteScenes.digNestAtOnce(level, colony);
            colony.population().addNewMembers(Caste.WORKER, level.getGameTime() - 250000, 60);
            com.antcolonies.savanna.colony.Galleries.of(colony).setSwitchForTests(false);
            for (int i = 0; i < 6; i++) {
                colony.danger().seen(level, place, UUID.randomUUID(), "husk"); // seen only: not an attack
            }
            first.add(knownDryTuft(helper, colony, MIDDLE + 10, MIDDLE - 3));
            first.add(knownDryTuft(helper, colony, MIDDLE + 10, MIDDLE + 3));
            colony.field().setOnForTests(true);
            before[0] = colony.getCount(Caste.WORKER);
            clock.skipTo(colony, TestClock.Phase.NIGHT);
        });
        helper.runAfterDelay(1100, () -> {
            Colony colony = TermiteMoundTests.colony(helper);
            SavannaMod.LOGGER.info("[away-test] 4g step 4, no hostile there: {}{}", colony.field().describe(), colony.danger().describe(level));
            for (BlockPos tuft : first) {
                helper.assertTrue(level.getBlockState(tuft).isAir(), "the tufts by the remembered place should be eaten (no hole closes for a sighting): " + tuft);
            }
            helper.assertTrue(colony.danger().lostOutOfSight() == 0 && colony.getCount(Caste.WORKER) == before[0],
                    "nobody should be lost where no hostile really is: " + colony.danger().describe(level));
            helper.assertTrue(colony.danger().lossChance(level, place, null) == 0, "no loss chance without a hostile there");
            // Now a husk really stands there, out of sight.
            husk[0] = helper.spawn(EntityType.HUSK, MIDDLE + 12, SURFACE, MIDDLE);
            husk[0].setNoAi(true);
            husk[0].setPersistenceRequired();
            helper.assertTrue(colony.danger().lossChance(level, place, null) >= 0.5, "a hostile there should make the full loss chance: "
                    + colony.danger().lossChance(level, place, null));
            int[][] spots = {{MIDDLE + 9, MIDDLE - 1}, {MIDDLE + 9, MIDDLE + 1}, {MIDDLE + 11, MIDDLE - 1}, {MIDDLE + 11, MIDDLE + 1}, {MIDDLE + 8, MIDDLE + 4}};
            for (int[] spot : spots) {
                second.add(knownDryTuft(helper, colony, spot[0], spot[1]));
            }
            before[1] = colony.getCount(Caste.WORKER);
        });
        helper.runAfterDelay(2400, () -> {
            Colony colony = TermiteMoundTests.colony(helper);
            int lost = colony.danger().lostOutOfSight();
            SavannaMod.LOGGER.info("[away-test] 4g step 4, a husk there: {} lost, {}{}", lost, colony.field().describe(), colony.danger().describe(level));
            helper.assertTrue(lost >= 1, "some numbers should be lost where a hostile really is: " + colony.danger().describe(level));
            helper.assertTrue(colony.getCount(Caste.WORKER) == before[1] - lost, "the headcount should drop by the lost: "
                    + colony.getCount(Caste.WORKER) + ", was " + before[1] + ", lost " + lost);
            boolean found = colony.danger().places().stream().anyMatch(p -> p.deaths() > 0);
            SavannaMod.LOGGER.info("[away-test] 4g step 4: a body {}", found ? "was found (a death remembered)" : "was never found");
            husk[0].discard();
            helper.assertTrue(colony.danger().lossChance(level, place, null) == 0, "with the husk gone nobody should be lost there");
            helper.succeed();
        });
    }

    /**
     * Step 2b, the termite side. A Macrotermes colony with its nest dug, 100 worker numbers (40 young, 60 old), 2 minor
     * and 1 major soldier numbers, all just fed, and a garden of aged comb (each block: 2 old layers, a ripe one, a fresh
     * one, 3 nodules). The queen, full-grown, lies in the royal chamber; she is frozen and the colony goes away. While
     * away (the ageing sped up 100 times): the fresh layers ripen, ripe layers go old (by themselves and when a nodule
     * grows from them), nodules grow, old layers crumble (out of the food count), all as counts owed to the blocks; the
     * known ages still add up to the layers counted; the nurses feed the queen nodules and she lays her stream. Then the
     * workers' and soldiers' meals come due: the young share eat nodules, the old ones old comb (4 meals a piece), the
     * soldiers a nodule each, and nobody is left hungry. The king lies beside the queen, a day and more since his last
     * nodule (brain part 4, the king fix): the nurse numbers feed him too, and he lives. Then (brain part 3) the game is
     * saved and loaded again while away, and the loaded copy carries on. Back in range, the blocks catch up: the ledger empties and the comb blocks
     * hold just the ages and nodules the brain counted.
     * <p>Step 2d in the same scene: the colony has earned the mound's second stage and nothing of it is built. While away
     * nothing is built (the land is not loaded), the builders' time is counted. Back in range a pretend player looks at the
     * mound's place: nothing goes up while it is seen. The player gone: the mound goes up out of sight, every block of it
     * finished and set (it had time to dry), its soil dug from the galleries under it, and the report counts it.
     */
    @GameTest(template = "arena", timeoutTicks = 1600)
    public static void aTermiteColonyAwayAgesItsCombFeedsItsQueenAndEatsAsNumbers(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TestScenes.deepGround(helper);
        helper.spawn(SavannaEntities.TERMITE_QUEEN.get(), MIDDLE, SURFACE, MIDDLE);
        helper.runAfterDelay(2, () -> helper.spawn(SavannaEntities.TERMITE_KING.get(), MIDDLE + 1, SURFACE, MIDDLE));
        var foods = com.antcolonies.species.SpeciesProfile.MealFood.values();
        UUID[] queen = new UUID[1];
        UUID[] king = new UUID[1];
        long[] kingHungrySince = new long[1];
        CompoundTag[] queenOnDisk = new CompoundTag[1];
        CompoundTag[] kingOnDisk = new CompoundTag[1];
        int[] eggsLaid = new int[1];
        int[] foodBefore = new int[1];
        int[] grownBefore = new int[1];
        int[] lostBefore = new int[1];
        int[] eatenBefore = new int[2];
        int[] expected = new int[5]; // fresh, ripe, old, nodules, layers: what the brain counted when the colony came back
        boolean[] back = {false};
        long[] phase = {0, 0}; // step 2d after the comb: 1 watched, 2 the player gone; when it started
        helper.runAfterDelay(10, () -> {
            Colony colony = TermiteMoundTests.colony(helper);
            helper.assertTrue(colony != null, "no termite colony");
            TestClock.still(helper, 12.0); // midday: the foragers stay in
            colony.setHungerOn(true);
            colony.population().setOnForTests(false); // no swapping: the numbers stay numbers
            colony.population().setViewersForTests(List.of());
            TermiteScenes.digNestAtOnce(level, colony);
            BlockPos room = colony.nest().getFinishedRoomCenter(level);
            helper.assertTrue(room != null, "the royal chamber should be dug");
            AbstractAntEntity theQueen = colony.getQueen(level);
            theQueen.teleportTo(room.getX() + 0.5, room.getY(), room.getZ() + 0.5);
            ((com.antcolonies.savanna.entity.TermiteQueenEntity) theQueen).setSize(1.0F); // full-grown: an egg every 15 seconds
            long now = level.getGameTime();
            colony.population().addNewMembers(Caste.WORKER, now, 40);
            colony.population().addNewMembers(Caste.WORKER, now - 250000, 60);
            colony.population().addNewMembers(TermiteSoldierEntity.Rank.MINOR.caste(), now, 2);
            colony.population().addNewMembers(TermiteSoldierEntity.Rank.MAJOR.caste(), now, 1);
            for (int i = 0; i < 40; i++) {
                BlockPos spot = colony.food().pickFoodSpot(level, level.getRandom());
                if (spot == null) {
                    break;
                }
                colony.food().depositSeed(level, spot);
            }
            for (BlockPos comb : colony.part(SavannaParts.FUNGUS_GARDEN).orElseThrow().getCombs(level)) {
                if (com.antcolonies.savanna.block.FungusCombBlock.layers(level.getBlockState(comb)) < 4) {
                    continue; // (a comb not full yet stays all fresh)
                }
                // Aged comb: 2 old layers at the bottom, a ripe one, a fresh one on top; 3 nodules.
                level.setBlock(comb, level.getBlockState(comb).setValue(com.antcolonies.savanna.block.FungusCombBlock.NODULES, 3)
                        .setValue(com.antcolonies.savanna.block.FungusCombBlock.OLD, 2).setValue(com.antcolonies.savanna.block.FungusCombBlock.FRESH, 1), 3);
            }
            helper.assertTrue(colony.part(SavannaParts.FUNGUS_GARDEN).orElseThrow().getCombs(level).size() >= 5, "only " + colony.part(SavannaParts.FUNGUS_GARDEN).orElseThrow().getCombs(level).size() + " comb blocks");
            helper.assertTrue(colony.food().getFood() == combTotals(level, colony)[4], "the food count " + colony.food().getFood()
                    + " is not the " + combTotals(level, colony)[4] + " layers of comb");
        });
        helper.runAfterDelay(60, () -> {
            Colony colony = TermiteMoundTests.colony(helper);
            helper.assertTrue(colony.queenCare().isQueenHome(level), "the queen should be in the royal chamber");
            helper.assertTrue(!colony.isFounding(), "the colony should have workers");
            AbstractAntEntity theQueen = colony.getQueen(level);
            queen[0] = theQueen.getUUID();
            // The king, a day and more since his last nodule: he wants one.
            var theKing = TestIsolation.insectsOf(helper, com.antcolonies.savanna.entity.TermiteKingEntity.class,
                    mob -> colony.getId().equals(mob.getColonyId())).stream().findFirst().orElse(null);
            helper.assertTrue(theKing != null && colony.getCount(com.antcolonies.savanna.entity.TermiteKingEntity.CASTE) == 1, "the king should have joined");
            theKing.teleportTo(theQueen.getX() + 1.0, theQueen.getY(), theQueen.getZ());
            king[0] = theKing.getUUID();
            kingHungrySince[0] = level.getGameTime() - colony.profile().worker().mealIntervalTicks() - 100;
            colony.part(SavannaParts.KING_CARE).orElseThrow().setLastFed(kingHungrySince[0]);
            helper.assertTrue(colony.part(SavannaParts.KING_CARE).orElseThrow().wantsFood(level), "the king should want a nodule");
            eggsLaid[0] = colony.queenCare().getEggsLaid();
            colony.queenCare().setQueenLastFed(level.getGameTime());
            int[] blocks = combTotals(level, colony);
            helper.assertTrue(colony.part(SavannaParts.FUNGUS_GARDEN).orElseThrow().freshKnown() == blocks[0] && colony.part(SavannaParts.FUNGUS_GARDEN).orElseThrow().ripeKnown() == blocks[1]
                    && colony.part(SavannaParts.FUNGUS_GARDEN).orElseThrow().oldKnown() == blocks[2], "the brain should have seen the comb as it is: " + java.util.Arrays.toString(blocks)
                            + " vs " + colony.part(SavannaParts.FUNGUS_GARDEN).orElseThrow().freshKnown() + "/" + colony.part(SavannaParts.FUNGUS_GARDEN).orElseThrow().ripeKnown() + "/" + colony.part(SavannaParts.FUNGUS_GARDEN).orElseThrow().oldKnown());
            foodBefore[0] = colony.food().getFood();
            grownBefore[0] = colony.part(SavannaParts.FUNGUS_GARDEN).orElseThrow().getNodulesGrown();
            colony.part(SavannaParts.FUNGUS_GARDEN).orElseThrow().setAgeingSpeedForTests(100.0F);
            colony.part(SavannaParts.MOUND).orElseThrow().setStage(level, 2);
            helper.assertTrue(colony.part(SavannaParts.MOUND).orElseThrow().countFinished(level) == 0, "no mound built yet");
            colony.away().setOnForTests(true);
            colony.away().setGraceForTests(20L);
            queenOnDisk[0] = freezeAndUnload(colony, level, theQueen);
            kingOnDisk[0] = freezeAndUnload(colony, level, theKing);
            colony.away().setAwayForTests(true);
        });
        helper.runAfterDelay(420, () -> {
            Colony colony = java.util.Objects.requireNonNull(com.antcolonies.gametest.TestIsolation.colonyOfQueen(level, queen[0]), "no colony of the queen");
            SavannaMod.LOGGER.info("[away-test] termites away: {}{} | known comb {}/{}/{}, nodules {}, food {}, queen food {}",
                    colony.population().describe(level), colony.away().describe(level), colony.part(SavannaParts.FUNGUS_GARDEN).orElseThrow().freshKnown(), colony.part(SavannaParts.FUNGUS_GARDEN).orElseThrow().ripeKnown(),
                    colony.part(SavannaParts.FUNGUS_GARDEN).orElseThrow().oldKnown(), colony.life().nurseFoodLeft(level), colony.food().getFood(), colony.queenCare().getQueenBread());
            helper.assertTrue(colony.away().isAway(level), "the colony should be away");
            var ledger = colony.ledger();
            helper.assertTrue(ledger.ripened() > 0, "fresh comb should have ripened while away: " + ledger.describe());
            helper.assertTrue(ledger.aged() > 0, "ripe comb should have gone old while away: " + ledger.describe());
            helper.assertTrue(colony.part(SavannaParts.FUNGUS_GARDEN).orElseThrow().getNodulesGrown() > grownBefore[0], "nodules should have grown while away");
            helper.assertTrue(ledger.store() < 0 && colony.food().getFood() == foodBefore[0] + ledger.store(),
                    "old comb should have crumbled, out of the food count: " + colony.food().getFood() + " food, was " + foodBefore[0] + "; "
                            + ledger.describe());
            int known = colony.part(SavannaParts.FUNGUS_GARDEN).orElseThrow().freshKnown() + colony.part(SavannaParts.FUNGUS_GARDEN).orElseThrow().ripeKnown() + colony.part(SavannaParts.FUNGUS_GARDEN).orElseThrow().oldKnown();
            helper.assertTrue(known == colony.food().getFood(), "the known ages (" + known + " layers) should add up to the "
                    + colony.food().getFood() + " counted");
            helper.assertTrue(ledger.nurseFood() < 0 && colony.queenCare().getQueenBread() + 2 * (colony.queenCare().getEggsLaid() - eggsLaid[0]) > 0,
                    "the nurses should have fed the queen nodules: " + ledger.describe() + ", she holds " + colony.queenCare().getQueenBread());
            helper.assertTrue(colony.away().report().get(AwayReport.What.KING_FED) >= 1 && colony.part(SavannaParts.KING_CARE).orElseThrow().getLastFed() > kingHungrySince[0]
                    && !colony.part(SavannaParts.KING_CARE).orElseThrow().wantsFood(level), "the nurses should have fed the king a nodule while away: " + colony.away().report().describe());
            helper.assertTrue(!colony.away().report().didKingStarve(), "the king should not starve");
            // The meals come due: the workers' and the soldiers'.
            long due = level.getGameTime() - colony.profile().worker().mealIntervalTicks() - 30;
            colony.population().setLastAteForTests(level, Caste.WORKER, due);
            for (TermiteSoldierEntity.Rank rank : TermiteSoldierEntity.Rank.values()) {
                colony.population().setLastAteForTests(level, rank.caste(), due);
            }
            eatenBefore[0] = colony.workerFood().getPiecesEaten(foods[0]);
            eatenBefore[1] = colony.workerFood().getPiecesEaten(foods[1]);
        });
        helper.runAfterDelay(480, () -> {
            Colony colony = java.util.Objects.requireNonNull(com.antcolonies.gametest.TestIsolation.colonyOfQueen(level, queen[0]), "no colony of the queen");
            int comb = colony.workerFood().getPiecesEaten(com.antcolonies.species.SpeciesProfile.MealFood.STORE) - eatenBefore[0];
            int nodules = colony.workerFood().getPiecesEaten(com.antcolonies.species.SpeciesProfile.MealFood.NURSE_FOOD) - eatenBefore[1];
            SavannaMod.LOGGER.info("[away-test] termites away ate {} layers of comb and {} nodules: {}{}", comb, nodules,
                    colony.population().describe(level), colony.away().describe(level));
            helper.assertTrue(comb >= 13 && comb <= 16, "the 60 old worker numbers should eat about 15 layers of old comb, ate " + comb);
            helper.assertTrue(nodules >= 8 && nodules <= 11, "the 40 young worker numbers should eat about 10 nodules, ate " + nodules);
            helper.assertTrue(colony.population().hungry(level) == 0, "every number should have eaten, the soldiers too: "
                    + colony.population().describe(level));
            helper.assertTrue(colony.population().inside(Caste.WORKER) == 100, "a worker number died: "
                    + colony.population().inside(Caste.WORKER));
            helper.assertTrue(colony.queenCare().getEggsLaid() > eggsLaid[0], "the queen should have laid her stream while away");
            helper.assertTrue(colony.brood().youngInsideForTests().stream().anyMatch(Brood.Young::isEgg), "her eggs should be numbers: "
                    + colony.brood().youngInsideForTests());
            int known = colony.part(SavannaParts.FUNGUS_GARDEN).orElseThrow().freshKnown() + colony.part(SavannaParts.FUNGUS_GARDEN).orElseThrow().ripeKnown() + colony.part(SavannaParts.FUNGUS_GARDEN).orElseThrow().oldKnown();
            helper.assertTrue(known == colony.food().getFood(), "after the meals the known ages (" + known + " layers) should still add up to the "
                    + colony.food().getFood() + " counted");
            // Brain part 3: the game is saved and loaded again while away; the loaded colony comes back below (the comb
            // blocks must then show what the copy counted, and the mound must go up from the copy's building time).
            Colony original = colony;
            colony = saveAndLoad(helper, colony);
            colony.setHungerOn(true);
            colony.population().setOnForTests(false);
            colony.population().setViewersForTests(List.of());
            colony.away().setOnForTests(true);
            colony.away().setGraceForTests(20L);
            colony.away().setAwayForTests(true);
            helper.assertTrue(colony.part(SavannaParts.FUNGUS_GARDEN).orElseThrow().freshKnown() == original.part(SavannaParts.FUNGUS_GARDEN).orElseThrow().freshKnown() && colony.part(SavannaParts.FUNGUS_GARDEN).orElseThrow().ripeKnown() == original.part(SavannaParts.FUNGUS_GARDEN).orElseThrow().ripeKnown()
                    && colony.part(SavannaParts.FUNGUS_GARDEN).orElseThrow().oldKnown() == original.part(SavannaParts.FUNGUS_GARDEN).orElseThrow().oldKnown() && colony.life().nurseFoodLeft(level) == original.life().nurseFoodLeft(level)
                    && colony.food().getFood() == original.food().getFood() && colony.building().work() == original.building().work()
                    && colony.queenCare().getEggsLaid() == original.queenCare().getEggsLaid()
                    && colony.brood().insideCount() == original.brood().insideCount() && colony.population().hungry(level) == 0,
                    "the loaded colony should know its comb, nodules, food, eggs, young, meals and building time as before the save");
            // Back in range: what the brain counted is what the blocks must show once they have caught up.
            helper.assertTrue(!colony.ledger().isEmpty(), "the blocks should owe something");
            helper.assertTrue(colony.part(SavannaParts.MOUND).orElseThrow().countFinished(level) == 0 && colony.building().hasWork(),
                    "nothing of the mound should be built while away, but the builders' time counted: " + colony.building().work());
            colony.building().setWorkForTests(colony.building().work() + 100000); // (longer away than the test waits)
            // A pretend player looks at the mound's place from 7 blocks off.
            colony.population().setViewersForTests(List.of(Vec3.atCenterOf(colony.getCenter().offset(7, 2, 0))));
            expected[0] = colony.part(SavannaParts.FUNGUS_GARDEN).orElseThrow().freshKnown();
            expected[1] = colony.part(SavannaParts.FUNGUS_GARDEN).orElseThrow().ripeKnown();
            expected[2] = colony.part(SavannaParts.FUNGUS_GARDEN).orElseThrow().oldKnown();
            expected[3] = colony.life().nurseFoodLeft(level);
            expected[4] = colony.food().getFood();
            grownBefore[0] = colony.part(SavannaParts.FUNGUS_GARDEN).orElseThrow().getNodulesGrown();
            lostBefore[0] = colony.part(SavannaParts.FUNGUS_GARDEN).orElseThrow().getNodulesLost();
            colony.part(SavannaParts.FUNGUS_GARDEN).orElseThrow().setAgeingSpeedForTests(0.0F); // (only nodules may still grow: counted below)
            helper.assertTrue(colony.part(SavannaParts.KING_CARE).orElseThrow().getLastFed() == original.part(SavannaParts.KING_CARE).orElseThrow().getLastFed(), "the loaded colony should know when the king ate");
            colony.away().setAwayForTests(false);
            loadAgain(level, queenOnDisk[0]);
            loadAgain(level, kingOnDisk[0]);
            back[0] = true;
        });
        helper.onEachTick(() -> {
            if (!back[0]) {
                return;
            }
            Colony colony = TermiteMoundTests.colony(helper);
            if (colony == null || !colony.ledger().isEmpty()) {
                return;
            }
            if (phase[0] > 0) {
                moundOnReturn(helper, colony, phase);
                return;
            }
            int[] blocks = combTotals(level, colony);
            int grown = colony.part(SavannaParts.FUNGUS_GARDEN).orElseThrow().getNodulesGrown() - grownBefore[0]; // (each turned a ripe layer old)
            int lost = colony.part(SavannaParts.FUNGUS_GARDEN).orElseThrow().getNodulesLost() - lostBefore[0]; // (on comb eaten or crumbled right away)
            SavannaMod.LOGGER.info("[away-test] termites back: blocks {} (fresh, ripe, old, nodules, layers), counted {}, {} nodules grown since, {} lost",
                    java.util.Arrays.toString(blocks), java.util.Arrays.toString(expected), grown, lost);
            helper.assertTrue(blocks[4] == expected[4] && blocks[4] == colony.food().getFood(), "the comb should have " + expected[4]
                    + " layers as counted: " + java.util.Arrays.toString(blocks) + ", food " + colony.food().getFood());
            helper.assertTrue(blocks[0] == expected[0] && blocks[1] == expected[1] - grown && blocks[2] == expected[2] + grown,
                    "the comb's ages should be as counted: blocks " + java.util.Arrays.toString(blocks) + ", counted " + java.util.Arrays.toString(expected)
                            + ", " + grown + " nodules grown since");
            helper.assertTrue(blocks[3] == expected[3] + grown - lost, "the nodules should be as counted: blocks " + java.util.Arrays.toString(blocks)
                    + ", counted " + java.util.Arrays.toString(expected) + ", " + grown + " grown since, " + lost + " lost with used-up comb");
            Entity theKing = level.getEntity(king[0]);
            helper.assertTrue(theKing != null && theKing.isAlive() && colony.getCount(com.antcolonies.savanna.entity.TermiteKingEntity.CASTE) == 1,
                    "the king, fed while away, should be alive when his land loads: " + theKing);
            colony.part(SavannaParts.FUNGUS_GARDEN).orElseThrow().setAgeingSpeedForTests(1.0F);
            phase[0] = 1;
            phase[1] = level.getGameTime();
        });
    }

    /**
     * Brain part 4, the king fix: a starving termite royal pair while away (real Macrotermes kings and queens are fed
     * mouth to mouth and die without it). A Macrotermes colony with its nest dug, 20 worker numbers (just fed), a comb
     * of fresh forage but not one nodule, the queen in the royal chamber and the king beside her, both long unfed. While
     * away the nurses have nothing to give them: the queen starves, and the king too by her rule (his hunger clock is
     * the brain's, so it runs on while he is frozen); the workers live. The report says so. Back in range both die as
     * their land loads and the colony carries on queenless.
     */
    @GameTest(template = "arena", timeoutTicks = 900)
    public static void aStarvingTermitePairAwayDieWhenTheirLandLoads(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TestScenes.deepGround(helper);
        helper.spawn(SavannaEntities.TERMITE_QUEEN.get(), MIDDLE, SURFACE, MIDDLE);
        helper.runAfterDelay(2, () -> helper.spawn(SavannaEntities.TERMITE_KING.get(), MIDDLE + 1, SURFACE, MIDDLE));
        UUID[] id = new UUID[1];
        UUID[] royals = new UUID[2];
        Map<UUID, CompoundTag> unloaded = new HashMap<>();
        helper.runAfterDelay(10, () -> {
            Colony colony = TermiteMoundTests.colony(helper);
            helper.assertTrue(colony != null, "no termite colony");
            id[0] = colony.getId();
            TestClock.still(helper, 12.0); // midday: the foragers stay in
            colony.setHungerOn(true);
            colony.population().setOnForTests(false);
            colony.population().setViewersForTests(List.of());
            TermiteScenes.digNestAtOnce(level, colony);
            BlockPos room = colony.nest().getFinishedRoomCenter(level);
            helper.assertTrue(room != null, "the royal chamber should be dug");
            colony.getQueen(level).teleportTo(room.getX() + 0.5, room.getY(), room.getZ() + 0.5);
            colony.population().addNewMembers(Caste.WORKER, level.getGameTime(), 20);
            BlockPos spot = colony.food().pickFoodSpot(level, level.getRandom());
            helper.assertTrue(spot != null, "no spot for comb in the garden");
            colony.food().depositSeed(level, spot); // (fresh forage: the colony has had its first comb, so its royals get hungry)
        });
        helper.runAfterDelay(60, () -> {
            Colony colony = byId(helper, id[0]);
            helper.assertTrue(colony.queenCare().isQueenHome(level), "the queen should be in the royal chamber");
            helper.assertTrue(colony.life().nurseFoodLeft(level) == 0, "there should be no nodule: " + colony.life().nurseFoodLeft(level));
            AbstractAntEntity theQueen = colony.getQueen(level);
            var theKing = TestIsolation.insectsOf(helper, com.antcolonies.savanna.entity.TermiteKingEntity.class,
                    mob -> colony.getId().equals(mob.getColonyId())).stream().findFirst().orElse(null);
            helper.assertTrue(theKing != null, "the king should have joined");
            theKing.teleportTo(theQueen.getX() + 1.0, theQueen.getY(), theQueen.getZ());
            royals[0] = theQueen.getUUID();
            royals[1] = theKing.getUUID();
            long now = level.getGameTime();
            colony.queenCare().setQueenLastFed(now - colony.profile().queen().starveTicks() + 200);
            colony.part(SavannaParts.KING_CARE).orElseThrow().setLastFed(now - colony.profile().worker().mealIntervalTicks() - colony.profile().queen().starveTicks() + 300);
            helper.assertTrue(!colony.part(SavannaParts.KING_CARE).orElseThrow().starves(level), "the king should not have starved yet");
            colony.away().setOnForTests(true);
            colony.away().setGraceForTests(20L);
            unloaded.put(royals[0], freezeAndUnload(colony, level, theQueen));
            unloaded.put(royals[1], freezeAndUnload(colony, level, theKing));
            colony.away().setAwayForTests(true);
            // The young too (the red harvester ant's check until 2026-11-23, the shared brood's rule): 3 nymphs as numbers,
            // 2 of them almost their whole starve time without food.
            long starve = colony.profile().brood().larvaStarveTicks();
            colony.brood().addInsideForTests(Brood.Young.larva(0, starve - 100, null));
            colony.brood().addInsideForTests(Brood.Young.larva(0, starve - 100, null));
            colony.brood().addInsideForTests(Brood.Young.larva(0, 0, null));
        });
        helper.runAfterDelay(500, () -> {
            Colony colony = byId(helper, id[0]);
            AwayReport report = colony.away().report();
            SavannaMod.LOGGER.info("[away-test] king fix, starving pair: {}{}", colony.population().describe(level), colony.away().describe(level));
            helper.assertTrue(colony.away().isAway(level), "the colony should be away");
            helper.assertTrue(report.get(AwayReport.What.YOUNG_STARVED) == 2 && report.get(AwayReport.What.YOUNG_FED) == 0,
                    "the 2 long-hungry nymphs should starve, nobody fed: " + report.describe());
            List<Brood.Young> young = colony.brood().youngInsideForTests();
            helper.assertTrue(young.size() == 1 && !young.get(0).isEgg(), "the third nymph should live on: " + young);
            helper.assertTrue(report.describe().contains("the queen starved") && report.didKingStarve() && report.describe().contains("the king starved"),
                    "the queen and the king should starve while away: " + report.describe());
            helper.assertTrue(report.get(AwayReport.What.QUEEN_FED) == 0 && report.get(AwayReport.What.KING_FED) == 0,
                    "there was nothing to feed them: " + report.describe());
            helper.assertTrue(colony.getCount(Caste.WORKER) == 20 && report.get(AwayReport.What.STARVED) == 0,
                    "the workers, just fed, should live: " + colony.getCount(Caste.WORKER));
            colony.away().setAwayForTests(false);
            unloaded.values().forEach(tag -> loadAgain(level, tag));
        });
        helper.runAfterDelay(650, () -> {
            Colony colony = byId(helper, id[0]);
            Entity theQueen = level.getEntity(royals[0]);
            Entity theKing = level.getEntity(royals[1]);
            SavannaMod.LOGGER.info("[away-test] king fix, starving pair back: queen {}, king {}, {}", theQueen, theKing, colony.away().describe(level));
            helper.assertTrue(theQueen == null || !theQueen.isAlive(), "the queen who starved while away should die as her land loads");
            helper.assertTrue(theKing == null || !theKing.isAlive(), "the king who starved while away should die as his land loads");
            helper.assertTrue(colony.isQueenless() && colony.getCount(com.antcolonies.savanna.entity.TermiteKingEntity.CASTE) == 0,
                    "the colony should carry on without them: kings " + colony.getCount(com.antcolonies.savanna.entity.TermiteKingEntity.CASTE));
            helper.succeed();
        });
    }

    @GameTest(template = "arena", timeoutTicks = 60000, skyAccess = true)
    public static void trialFirstFiveReturnFromAway(GameTestHelper helper) {
        foundsWhileAway(helper, new AwayKit.Founders(com.antcolonies.savanna.SavannaSpecies.MACROTERMES, h -> {
            TermiteTests.trialQueen(h);
            h.runAfterDelay(5, () -> h.spawn(SavannaEntities.TERMITE_KING.get(), MIDDLE + 2, SURFACE, MIDDLE + 1));
        }, com.antcolonies.savanna.entity.TermiteKingEntity.class, com.antcolonies.savanna.entity.TermiteKingEntity.CASTE, true),
                colony -> {
                    var workers = com.antcolonies.gametest.TestIsolation.insectsOf(helper.getLevel(), colony,
                            com.antcolonies.savanna.entity.TermiteWorkerEntity.class);
                    helper.assertTrue(workers.size() == 5 && workers.stream().filter(w -> w.secondWorkerForm()).count() == 2,
                            "expected three minors and two majors on return");
                });
    }

    /** Brain part 3: a termite royal pair raise their first workers while away (see {@link #foundsWhileAway}). */
    @GameTest(template = "arena", timeoutTicks = 60000, skyAccess = true)
    public static void aFoundingTermitePairRaiseTheirFirstWorkersWhileAway(GameTestHelper helper) {
        foundsWhileAway(helper, new AwayKit.Founders(com.antcolonies.savanna.SavannaSpecies.MACROTERMES, h -> {
            h.spawn(SavannaEntities.TERMITE_QUEEN.get(), MIDDLE, SURFACE, MIDDLE);
            h.runAfterDelay(5, () -> h.spawn(SavannaEntities.TERMITE_KING.get(), MIDDLE + 2, SURFACE, MIDDLE + 1));
        }, com.antcolonies.savanna.entity.TermiteKingEntity.class, com.antcolonies.savanna.entity.TermiteKingEntity.CASTE, true));
    }

    /**
     * Far colonies (the user, 2026-11-04, for speed): a colony whose nest is loaded but has no player within 64 blocks is
     * away. After the grace its real workers fold into the numbers and leave the world, the headcount kept and the queen
     * still real; once a player is near again it is back and real workers come out of the nest again.
     */
    @GameTest(template = "arena", timeoutTicks = 3000, skyAccess = true)
    public static void aFarTermiteColonyLivesAsNumbersAndComesOutWhenAPlayerIsNear(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int[] stage = {0};
        int[] headcount = new int[1];
        long[] farAt = new long[1];
        TermiteScenes.colony(helper, List.of(), colony -> {
            helper.assertTrue(colony != null, "no termite colony");
            TermiteScenes.digNestAtOnce(level, colony);
            colony.population().setOnForTests(true);
            colony.population().setViewersForTests(List.of()); // nobody watching: workers come out anywhere unseen
            colony.population().addNewMembers(Caste.WORKER, level.getGameTime(), 120);
            colony.population().setStress(15);
            stage[0] = 1;
        });
        helper.onEachTick(() -> {
            Colony colony = TermiteMoundTests.colony(helper);
            if (colony == null || stage[0] == 0) {
                return;
            }
            List<AbstractAntEntity> real = com.antcolonies.gametest.TestIsolation.insectsOf(level, colony, AbstractAntEntity.class)
                    .stream().filter(mob -> mob.nestCaste() != null && mob.isAlive()).toList();
            switch (stage[0]) {
                case 1 -> {
                    if (real.size() >= 8) {
                        // Far: the away rule on, nobody near, a short grace.
                        headcount[0] = colony.population().insideTotal() + real.size();
                        colony.away().setOnForTests(true);
                        colony.away().setFarForTests(true);
                        colony.away().setNearForTests(false);
                        colony.away().setGraceForTests(40L);
                        stage[0] = 2;
                    }
                }
                case 2 -> {
                    if (real.isEmpty() && colony.away().isAway(level)) {
                        helper.assertTrue(colony.away().isHere(level) == false, "a far colony counts as here");
                        int now = colony.population().insideTotal();
                        helper.assertTrue(now == headcount[0], "the headcount changed when the far colony's workers were folded in: "
                                + headcount[0] + " before, " + now + " after");
                        helper.assertTrue(colony.getQueen(level) != null, "the queen of a far colony left the world");
                        farAt[0] = level.getGameTime();
                        stage[0] = 3;
                    }
                }
                case 3 -> {
                    // Far colonies' speed (2026-11-09): while her colony is far the queen rests as in unloaded land (she
                    // and goals do not run), and lays no real eggs (the away brain lays them as numbers).
                    if (level.getGameTime() - farAt[0] >= 60) {
                        AbstractAntEntity queen = colony.getQueen(level);
                        helper.assertTrue(queen != null, "the queen of a far colony left the world");
                        helper.assertTrue(queen.isRestingFar(), "the queen of a far colony does not rest (on the ground " + queen.onGround()
                                + ", hurt " + queen.hurtTime + ", in water " + queen.isInWater() + ")");
                        int eggs = com.antcolonies.gametest.TestIsolation.insectsOf(helper, com.antcolonies.entity.AntEggEntity.class).size();
                        helper.assertTrue(eggs == 0, "a far colony has " + eggs + " real eggs in the world");
                        colony.away().setNearForTests(true); // a player comes near
                        stage[0] = 4;
                    }
                }
                case 4 -> {
                    AbstractAntEntity queen = colony.getQueen(level);
                    if (!colony.away().isComingBack() && real.size() >= 3 && queen != null && !queen.isRestingFar()) {
                        helper.succeed(); // (back, real workers out again, and the queen carries on)
                    }
                }
                default -> {
                }
            }
        });
    }

    /**
     * Step 2a (the red harvester ant's test until 2026-11-23; the rule is the shared {@code AwayLife}'s). A termite nest
     * goes out of range with 3 real workers (one carrying a piece of forage), an egg and 2 nymphs (one fed 3 pieces), and
     * 4 old workers in the numbers about to die; the queen just fed. After the grace minute (shortened for the test) the
     * colony is away: the 3 workers are numbers (headcount still 3), the young are numbers, the old ones have died (4
     * bodies owed), the piece is owed. Back in range, the frozen insects load again and leave the world on their first
     * tick; the queen is alive; the egg and the nymphs are real again (the fed one still fed 3), the 4 bodies are
     * settled (termites eat their dead: none lies about) and the piece is in the store. Then two stragglers frozen at the edge while the colony is here: one back
     * after a moment carries on, one back after more than the grace has walked home (it is one of the numbers).
     */
    /**
     * Review R1-42 (R1-2 and R1-30): a saved colony that cannot be read (its species' mod gone) costs only itself, and
     * is written back as it was; a species file with a mistake keeps the numbers the species had, and with none to
     * keep the loading stops, naming the file. Before, the first threw away every colony of the world and the second
     * left the species with no numbers at all.
     */
    @GameTest(template = "arena", timeoutTicks = 400)
    public static void aColonyThatCannotBeReadIsKeptAndABrokenSpeciesFileKeepsItsNumbers(GameTestHelper helper) {
        TermiteScenes.colony(helper, List.of(), colony -> {
            helper.assertTrue(colony != null, "no termite colony");
            CompoundTag stranger = colony.save();
            stranger.putUUID("id", UUID.randomUUID());
            stranger.putString("species", "nowhere:gone");
            net.minecraft.nbt.ListTag list = new net.minecraft.nbt.ListTag();
            list.add(stranger);
            list.add(colony.save());
            CompoundTag file = new CompoundTag();
            file.put("colonies", list);
            com.antcolonies.colony.ColonyManager opened = com.antcolonies.colony.ColonyManager.loadForTests(file);
            helper.assertTrue(opened.getColony(colony.getId()) != null, "the good colony was lost beside one that could not be read");
            helper.assertTrue(opened.unreadCount() == 1, "the colony of a species nobody knows should be kept unread: " + opened.unreadCount());
            net.minecraft.nbt.ListTag again = opened.save(new CompoundTag(), null).getList("colonies", net.minecraft.nbt.Tag.TAG_COMPOUND);
            helper.assertTrue(again.size() == 2 && again.stream().anyMatch(saved -> ((CompoundTag) saved).getString("species").equals("nowhere:gone")),
                    "the unread colony was not written back: " + again.size() + " colonies saved");

            net.minecraft.resources.ResourceLocation species = colony.getSpecies();
            com.google.gson.JsonObject typo = new com.google.gson.JsonObject();
            typo.addProperty("castes", "oops");
            Map<net.minecraft.resources.ResourceLocation, com.google.gson.JsonElement> files = Map.of(species, typo);
            helper.assertTrue(com.antcolonies.species.SpeciesProfiles.readForTests(files, Map.of(species, colony.profile())).get(species) == colony.profile(),
                    "a species file with a mistake should keep the numbers the species had");
            boolean stopped = false;
            try {
                com.antcolonies.species.SpeciesProfiles.readForTests(files, Map.of());
            } catch (IllegalStateException expected) {
                stopped = expected.getMessage().contains(species.toString());
            }
            helper.assertTrue(stopped, "a species file with a mistake and no numbers to keep should stop the loading, naming the file");
            helper.succeed();
        });
    }

    @GameTest(template = "arena", timeoutTicks = 900, skyAccess = true)
    public static void aTermiteColonyAwayFoldsItsFrozenInsectsIntoTheNumbersAndPutsThingsBackOnReturn(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<UUID> workers = new ArrayList<>();
        List<UUID> stragglers = new ArrayList<>();
        Map<UUID, CompoundTag> unloaded = new HashMap<>();
        UUID[] queen = new UUID[1];
        int[] foodBefore = new int[1];
        TermiteScenes.colony(helper, List.of(), colony -> {
            helper.assertTrue(colony != null, "no termite colony");
            TermiteScenes.digNestAtOnce(level, colony);
            TestClock.still(helper, 12.0); // midday: nobody goes out foraging
            colony.population().setOnForTests(false); // no swapping: the numbers stay where the test puts them
            colony.population().setViewersForTests(List.of());
            colony.setHungerOn(true);
            for (int i = 0; i < 3; i++) {
                workers.add(helper.spawn(SavannaEntities.TERMITE_WORKER.get(), MIDDLE + 2 + i, SURFACE, MIDDLE + 2).getUUID());
            }
            BlockPos eggSpot = colony.brood().pickEggSpot(level, level.getRandom());
            helper.assertTrue(eggSpot != null && colony.brood().placeEgg(level, eggSpot), "no room for the egg");
            for (int i = 0; i < 2; i++) {
                BlockPos spot = colony.brood().pickEggSpot(level, level.getRandom());
                helper.assertTrue(spot != null, "no room for a nymph");
                com.antcolonies.entity.AntLarvaEntity nymph = colony.brood().spawnLarva(level, spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
                if (i == 0) {
                    nymph.setFed(3);
                }
            }
        });
        helper.runAfterDelay(40, () -> {
            Colony colony = TermiteMoundTests.colony(helper);
            helper.assertTrue(colony.getCount(Caste.WORKER) == 3, "3 workers expected, " + colony.getCount(Caste.WORKER));
            AbstractAntEntity theQueen = colony.getQueen(level);
            queen[0] = theQueen.getUUID();
            colony.away().setOnForTests(true);
            colony.away().setGraceForTests(100L);
            colony.queenCare().setQueenLastFed(level.getGameTime());
            ((AbstractAntEntity) level.getEntity(workers.get(0))).setCarriedSeed(new net.minecraft.world.item.ItemStack(com.antcolonies.savanna.registry.SavannaItems.FORAGE.get()));
            foodBefore[0] = colony.food().getFood();
            // Out of range: every insect of the colony is frozen and unloaded (the queen too: she is no number).
            List<Entity> all = new ArrayList<>();
            for (UUID id : workers) {
                all.add(level.getEntity(id));
            }
            all.addAll(colony.brood().getEggs(level));
            all.addAll(colony.brood().getLarvae(level));
            all.add(theQueen);
            for (Entity entity : all) {
                unloaded.put(entity.getUUID(), freezeAndUnload(colony, level, entity));
            }
            colony.away().setAwayForTests(true);
            long lifespan = colony.profile().worker().lifespanTicks();
            colony.population().addNewMembers(Caste.WORKER, level.getGameTime() - lifespan * 12 / 10, 4);
        });
        helper.runAfterDelay(200, () -> {
            Colony colony = java.util.Objects.requireNonNull(TestIsolation.colonyOfQueen(level, queen[0]), "no colony of the queen");
            SavannaMod.LOGGER.info("[away-test] away: {}{}", colony.population().describe(level), colony.away().describe(level));
            helper.assertTrue(colony.away().isAway(level), "the colony should be away");
            for (UUID id : unloaded.keySet()) {
                helper.assertTrue(id.equals(queen[0]) != colony.away().isFoldedIn(id), "every frozen insect but the queen should be folded in: " + id);
            }
            helper.assertTrue(colony.getCount(Caste.WORKER) == 3 && colony.population().inside(Caste.WORKER) == 3,
                    "the 3 frozen workers should be numbers and the 4 old ones dead: " + colony.getCount(Caste.WORKER) + " counted, "
                            + colony.population().inside(Caste.WORKER) + " inside");
            helper.assertTrue(colony.brood().insideCount() == 3, "the egg and 2 nymphs should be numbers: " + colony.brood().insideCount());
            helper.assertTrue(colony.away().getBodiesOwed() == 4 && colony.away().getFoodOwed() == 1,
                    "4 bodies and 1 piece owed expected: " + colony.away().describe(level));
            // Review R1-43: a folded insect's chunk is loaded again in land where nothing ticks (so its body never
            // gets its turn to leave) and goes out of range once more: it stays the one number it is, not folded twice.
            Entity untouched = net.minecraft.world.entity.EntityType.loadEntityRecursive(unloaded.get(workers.get(1)), level, loaded -> loaded);
            colony.away().freeze(level, untouched);
            helper.assertTrue(colony.away().isFoldedIn(workers.get(1)), "a folded insect frozen again would be folded into the numbers a second time");
            // Back in range: the chunks load again, with everything that was frozen in them.
            colony.away().setAwayForTests(false);
            unloaded.values().forEach(tag -> loadAgain(level, tag));
        });
        helper.runAfterDelay(240, () -> {
            Colony colony = TermiteMoundTests.colony(helper);
            helper.assertTrue(colony != null, "the queen should be back and alive");
            colony.queenCare().setQueenLastFed(level.getGameTime()); // (fed: the rest of the test is not about her)
            for (UUID id : unloaded.keySet()) {
                if (!id.equals(queen[0])) {
                    helper.assertTrue(level.getEntity(id) == null, "a folded insect should leave the world when it loads: " + level.getEntity(id));
                }
            }
            SavannaMod.LOGGER.info("[away-test] back: {}{}", colony.population().describe(level), colony.away().describe(level));
            helper.assertTrue(colony.brood().countEggs(level) == 1 && colony.brood().countLarvae(level) == 2 && colony.brood().insideCount() == 0,
                    "the egg and the 2 nymphs should be real again: " + colony.brood().countEggs(level) + " eggs, " + colony.brood().countLarvae(level)
                            + " nymphs, " + colony.brood().insideCount() + " inside");
            helper.assertTrue(colony.brood().getLarvae(level).stream().anyMatch(nymph -> nymph.getFed() == 3), "the fed nymph should still be fed 3");
            int bodies = TestIsolation.insectsOf(helper, com.antcolonies.entity.AntCorpseEntity.class,
                    corpse -> corpse.isAlive() && colony.getId().equals(corpse.getColonyId())).size();
            // Termites eat their dead (the species file's refuse rule): the 4 bodies owed are settled with none left lying.
            helper.assertTrue(bodies == 0 && colony.away().getBodiesOwed() == 0, "the 4 bodies owed should be eaten, none lying: " + bodies
                    + " lying, " + colony.away().getBodiesOwed() + " still owed");
            helper.assertTrue(colony.food().getFood() == foodBefore[0] + 1 && colony.away().getFoodOwed() == 0,
                    "the carried piece should be in the store: " + colony.food().getFood() + " food, was " + foodBefore[0]);
            helper.assertTrue(colony.getCount(Caste.WORKER) == 3 && colony.population().inside(Caste.WORKER) == 3,
                    "still 3 workers, all numbers: " + colony.getCount(Caste.WORKER) + ", " + colony.population().inside(Caste.WORKER));
            // Two stragglers at the edge of the loaded land while the colony is here.
            for (int i = 0; i < 2; i++) {
                stragglers.add(helper.spawn(SavannaEntities.TERMITE_WORKER.get(), MIDDLE + 6 + i, SURFACE, MIDDLE - 4).getUUID());
            }
        });
        helper.runAfterDelay(260, () -> {
            Colony colony = TermiteMoundTests.colony(helper);
            helper.assertTrue(colony.getCount(Caste.WORKER) == 5, "5 workers expected: " + colony.getCount(Caste.WORKER));
            for (UUID id : stragglers) {
                unloaded.put(id, freezeAndUnload(colony, level, level.getEntity(id)));
            }
        });
        helper.runAfterDelay(280, () -> loadAgain(level, unloaded.get(stragglers.get(0)))); // back after a moment
        helper.runAfterDelay(400, () -> loadAgain(level, unloaded.get(stragglers.get(1)))); // back after more than the grace
        helper.runAfterDelay(440, () -> {
            Colony colony = TermiteMoundTests.colony(helper);
            Entity first = level.getEntity(stragglers.get(0));
            helper.assertTrue(first != null && first.isAlive() && !colony.away().isFrozen(stragglers.get(0)),
                    "the straggler back after a moment should carry on");
            helper.assertTrue(level.getEntity(stragglers.get(1)) == null, "the straggler back after the grace should have walked home");
            helper.assertTrue(colony.getCount(Caste.WORKER) == 5 && colony.population().inside(Caste.WORKER) == 4,
                    "5 workers, 4 of them numbers expected: " + colony.getCount(Caste.WORKER) + ", " + colony.population().inside(Caste.WORKER));
            helper.succeed();
        });
    }

    /**
     * Step 2c's other half (the red harvester ant's test until 2026-11-23; the rule is the shared {@code FieldLife}'s: the
     * numbers forage always, but only out of every player's sight). 60 old termite workers in the numbers, no real
     * workers, night, and two dry tufts the colony knows, 6 blocks east and west of the mound, each with 2 of its 4 pieces
     * cut. A pretend player stands 5 blocks east of the east tuft, looking at it; a stone wall hides the
     * west one. The numbers eat the west tuft up (2 pieces in, the tuft gone and forgotten); the east
     * one is left as it was, still remembered, for the real foragers. The player gone, it is eaten too.
     */
    @GameTest(template = "arena", timeoutTicks = 2600, skyAccess = true)
    public static void termiteNumbersForageOnlyOutOfSight(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TestScenes.deepGround(helper);
        helper.spawn(SavannaEntities.TERMITE_QUEEN.get(), MIDDLE, SURFACE, MIDDLE);
        BlockPos seen = helper.absolutePos(new BlockPos(MIDDLE + 6, SURFACE, MIDDLE));
        BlockPos hidden = helper.absolutePos(new BlockPos(MIDDLE - 6, SURFACE, MIDDLE));
        int[] foodBefore = new int[1];
        TestClock.still(helper, 23.0); // night: the termites' foraging time
        helper.onEachTick(() -> noRealWorkers(helper));
        helper.runAfterDelay(10, () -> {
            Colony colony = TermiteMoundTests.colony(helper);
            helper.assertTrue(colony != null, "no termite colony");
            colony.population().setOnForTests(false); // no swapping: the numbers stay numbers
            TermiteScenes.digNestAtOnce(level, colony);
            colony.population().addNewMembers(Caste.WORKER, level.getGameTime() - 250000, 60);
            com.antcolonies.savanna.colony.Galleries.of(colony).setSwitchForTests(false);
            for (BlockPos tuft : List.of(seen, hidden)) {
                level.setBlock(tuft.below(), Blocks.GRASS_BLOCK.defaultBlockState(), 3);
                level.setBlock(tuft, com.antcolonies.savanna.registry.SavannaBlocks.DRY_GRASS.get().defaultBlockState(), 3);
                colony.food().setPiecesCutForTests(tuft, 2);
                colony.foodMap().knowForTests(tuft);
            }
            // The pretend player stands 5 blocks east of the east tuft; a wall of stone hides the west one.
            for (int dz = -3; dz <= 3; dz++) {
                for (int dy = 0; dy < 4; dy++) {
                    level.setBlock(helper.absolutePos(new BlockPos(MIDDLE - 4, SURFACE + dy, MIDDLE + dz)), Blocks.STONE.defaultBlockState(), 3);
                }
            }
            colony.population().setViewersForTests(List.of(Vec3.atCenterOf(helper.absolutePos(new BlockPos(MIDDLE + 11, SURFACE + 2, MIDDLE)))));
            colony.food().rescanPlantsSoon();
            foodBefore[0] = colony.food().getFood();
            colony.field().setOnForTests(true);
        });
        helper.runAfterDelay(1200, () -> {
            Colony colony = TermiteMoundTests.colony(helper);
            SavannaMod.LOGGER.info("[away-test] out of sight: food {}{}", colony.food().getFood(), colony.field().describe());
            helper.assertTrue(level.getBlockState(hidden).isAir() && !colony.foodMap().isKnown(hidden),
                    "the tuft out of sight should be eaten up, gone and forgotten: cut " + colony.food().getPiecesCut(hidden));
            helper.assertTrue(level.getBlockState(seen).is(com.antcolonies.savanna.registry.SavannaBlocks.DRY_GRASS.get())
                    && colony.food().getPiecesCut(seen) == 2, "the tuft in the player's sight should be left alone: cut " + colony.food().getPiecesCut(seen));
            helper.assertTrue(colony.field().remembers(seen), "the brain should still remember the tuft in sight");
            helper.assertTrue(colony.food().getFood() == foodBefore[0] + 2, "2 pieces should have come in: " + colony.food().getFood() + ", was " + foodBefore[0]);
            colony.population().setViewersForTests(List.of()); // the player gone
        });
        helper.runAfterDelay(2400, () -> {
            Colony colony = TermiteMoundTests.colony(helper);
            helper.assertTrue(level.getBlockState(seen).isAir(), "with nobody looking the other tuft should be eaten too: cut " + colony.food().getPiecesCut(seen));
            helper.assertTrue(colony.food().getFood() == foodBefore[0] + 4, "4 pieces in all expected: " + colony.food().getFood() + ", was " + foodBefore[0]);
            helper.succeed();
        });
    }
}

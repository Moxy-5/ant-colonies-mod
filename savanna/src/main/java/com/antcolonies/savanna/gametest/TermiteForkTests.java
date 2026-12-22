package com.antcolonies.savanna.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.ColonyRole;
import com.antcolonies.entity.AbstractAntEntity;
import com.antcolonies.entity.goal.ClipGrassGoal;
import com.antcolonies.gametest.TestClock;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.FungusCombBlock;
import com.antcolonies.savanna.colony.Galleries;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.entity.TermiteWorkerEntity;
import com.antcolonies.savanna.registry.SavannaBlocks;
import com.antcolonies.savanna.registry.SavannaEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Controlled approach failures. Only the selected forager and nurse are released. */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class TermiteForkTests {
    @GameTest(template = "arena", timeoutTicks = 2600, skyAccess = true)
    public static void trialForkWestClosed(GameTestHelper h) {
        fork(h, -1, Case.ISOLATED);
    }

    @GameTest(template = "arena", timeoutTicks = 2600, skyAccess = true)
    public static void trialForkEastClosed(GameTestHelper h) {
        fork(h, 1, Case.ISOLATED);
    }

    @GameTest(template = "arena", timeoutTicks = 2600, skyAccess = true)
    public static void trialForkConnected(GameTestHelper h) {
        fork(h, -1, Case.CONNECTED);
    }

    @GameTest(template = "arena", timeoutTicks = 3000, skyAccess = true)
    public static void trialForkBothClosed(GameTestHelper h) {
        fork(h, -1, Case.BOTH);
    }

    @GameTest(template = "arena", timeoutTicks = 2600, skyAccess = true)
    public static void trialForkReopensEarly(GameTestHelper h) {
        fork(h, -1, Case.REPAIR);
    }

    @GameTest(template = "arena", timeoutTicks = 2600, skyAccess = true)
    public static void trialForkLiveForager(GameTestHelper h) {
        fork(h, -1, Case.LIVE);
    }

    @GameTest(template = "arena", timeoutTicks = 2600, skyAccess = true)
    public static void trialForkLegacyWait(GameTestHelper h) {
        fork(h, -1, Case.LEGACY);
    }

    @GameTest(template = "arena", timeoutTicks = 2600, skyAccess = true)
    public static void trialForkUnknownApproach(GameTestHelper h) {
        fork(h, -1, Case.UNKNOWN);
    }

    @GameTest(template = "arena", timeoutTicks = 2600, skyAccess = true)
    public static void trialForkLocalExpiry(GameTestHelper h) {
        fork(h, -1, Case.EXPIRY);
    }

    @GameTest(template = "arena", timeoutTicks = 2600, skyAccess = true)
    public static void trialForkLastPiece(GameTestHelper h) {
        fork(h, -1, Case.LAST);
    }

    @GameTest(template = "arena", timeoutTicks = 2600, skyAccess = true)
    public static void trialForkWorkerSwitchesSides(GameTestHelper h) {
        fork(h, -1, Case.SWITCH);
    }

    @GameTest(template = "arena", timeoutTicks = 2600, skyAccess = true)
    public static void trialForkAlarmCarrier(GameTestHelper h) {
        fork(h, -1, Case.ALARM);
    }

    @GameTest(template = "arena", timeoutTicks = 2600, skyAccess = true)
    public static void trialForkAlarmControl(GameTestHelper h) {
        fork(h, -1, Case.ALARM_CONTROL);
    }

    @GameTest(template = "arena", timeoutTicks = 1000, skyAccess = true)
    public static void trialForkRichLastPiece(GameTestHelper h) {
        fork(h, -1, Case.RICH);
    }

    @GameTest(template = "arena", timeoutTicks = 1000, skyAccess = true)
    public static void trialForkRichLegacy(GameTestHelper h) {
        fork(h, 1, Case.RICH_LEGACY);
    }

    @GameTest(template = "arena", timeoutTicks = 2600, skyAccess = true)
    public static void trialForkInvestigateWest(GameTestHelper h) {
        fork(h, -1, Case.INVESTIGATE);
    }

    @GameTest(template = "arena", timeoutTicks = 2600, skyAccess = true)
    public static void trialForkInvestigateEast(GameTestHelper h) {
        fork(h, 1, Case.INVESTIGATE);
    }

    @GameTest(template = "arena", timeoutTicks = 2600, skyAccess = true)
    public static void trialForkInvestigateGone(GameTestHelper h) {
        fork(h, 1, Case.GONE);
    }

    @GameTest(template = "arena", timeoutTicks = 2600, skyAccess = true)
    public static void trialForkPrivateWest(GameTestHelper h) {
        fork(h, -1, Case.PRIVATE);
    }

    @GameTest(template = "arena", timeoutTicks = 2600, skyAccess = true)
    public static void trialForkPrivateEast(GameTestHelper h) {
        fork(h, 1, Case.PRIVATE);
    }

    @GameTest(template = "arena", timeoutTicks = 2600, skyAccess = true)
    public static void trialForkPrivateExpiry(GameTestHelper h) {
        fork(h, -1, Case.ABANDONED);
    }

    @GameTest(template = "arena", timeoutTicks = 2600, skyAccess = true)
    public static void trialForkPrivateNoMajor(GameTestHelper h) {
        fork(h, 1, Case.NO_MAJOR);
    }

    @GameTest(template = "arena", timeoutTicks = 2600, skyAccess = true)
    public static void trialForkPrivatePair(GameTestHelper h) {
        fork(h, -1, Case.PAIR);
    }

    @GameTest(template = "arena", timeoutTicks = 2600, skyAccess = true)
    public static void trialForkPrivateOneMajor(GameTestHelper h) {
        fork(h, 1, Case.ONE_MAJOR);
    }

    @GameTest(template = "arena", timeoutTicks = 3000, skyAccess = true)
    public static void trialForkCompetingWest(GameTestHelper h) {
        fork(h, -1, Case.COMPETE);
    }

    @GameTest(template = "arena", timeoutTicks = 3000, skyAccess = true)
    public static void trialForkCompetingEast(GameTestHelper h) {
        fork(h, 1, Case.COMPETE);
    }

    @GameTest(template = "arena", timeoutTicks = 3000, skyAccess = true)
    public static void trialForkSplitAlarmWest(GameTestHelper h) {
        fork(h, -1, Case.SPLIT_ALARM);
    }

    @GameTest(template = "arena", timeoutTicks = 3000, skyAccess = true)
    public static void trialForkSplitAlarmEast(GameTestHelper h) {
        fork(h, 1, Case.SPLIT_ALARM);
    }

    @GameTest(template = "arena", timeoutTicks = 3000, skyAccess = true)
    public static void trialForkEscapeWest(GameTestHelper h) {
        fork(h, -1, Case.ESCAPE);
    }

    @GameTest(template = "arena", timeoutTicks = 3000, skyAccess = true)
    public static void trialForkEscapeEast(GameTestHelper h) {
        fork(h, 1, Case.ESCAPE);
    }

    private enum Case { ESCAPE, COMPETE, SPLIT_ALARM, ONE_MAJOR, PAIR, PRIVATE, ABANDONED, NO_MAJOR, GONE, INVESTIGATE, RICH, RICH_LEGACY, ALARM, ALARM_CONTROL, CONNECTED, ISOLATED, BOTH, REPAIR, LIVE, LEGACY, UNKNOWN, EXPIRY, LAST, SWITCH }

    private static void fork(GameTestHelper h, int side, Case mode) {
        boolean legacy = mode == Case.RICH_LEGACY || mode == Case.LEGACY || mode == Case.ALARM_CONTROL;
        boolean alarm = mode == Case.ALARM || mode == Case.ALARM_CONTROL;
        boolean connected = mode == Case.CONNECTED;
        var level = h.getLevel();
        Runnable[] check = {() -> {}};
        h.onEachTick(() -> check[0].run());
        TermiteScenes.colony(h, List.of(), original -> {
            TestClock.still(h, 0.0);
            TermiteScenes.digNestAtOnce(level, original);
            var tag = original.save();
            if (!legacy) tag.putInt(Colony.VERSION_KEY, SavannaParts.TERMITE_TRIAL);
            Colony c = Colony.load(tag);
            ColonyManager.get(level).replaceForTests(c);
            c.setRainForTests(false);
            c.population().setOnForTests(false);
            Galleries.of(c).setSwitchForTests(false);
            var center = c.getCenter();
            var tuft = center.south(10);
            buildLoop(level, center);
            boolean independent = switch (mode) {
                case PAIR, PRIVATE, ABANDONED, NO_MAJOR, ONE_MAJOR -> true;
                default -> false;
            };
            boolean competing = mode == Case.ESCAPE || mode == Case.COMPETE || mode == Case.SPLIT_ALARM;
            boolean investigate = competing || independent || mode == Case.INVESTIGATE || mode == Case.GONE;
            boolean rich = investigate || mode == Case.RICH || mode == Case.RICH_LEGACY;
            level.setBlock(tuft, rich ? Blocks.HAY_BLOCK.defaultBlockState() : SavannaBlocks.DRY_GRASS.get().defaultBlockState(), 3);
            c.food().rescanPlantsSoon();
            if (investigate) {
                c.foodMap().enableInvestigationsForTests();
                c.foodMap().setTestArea(new net.minecraft.world.phys.AABB(tuft));
            } else c.foodMap().knowForTests(tuft);
            int before = mode == Case.LAST ? 3 : 0;
            if (before > 0) c.food().setPiecesCutForTests(tuft, before);
            // The pre-existing layer supplies the nurse. Count only the additional deposit.
            var bed = c.food().pickFoodSpot(level, level.getRandom());
            h.assertTrue(bed != null && c.food().depositSeed(level, bed), "no receiving bed");
            level.setBlock(bed, level.getBlockState(bed).setValue(FungusCombBlock.NODULES, 3), 3);
            c.part(SavannaParts.FUNGUS_GARDEN).orElseThrow().setAgeingSpeedForTests(0.0F);
            var spot = c.brood().pickEggSpot(level, level.getRandom());
            h.assertTrue(spot != null, "no nursery");
            var young = c.brood().spawnLarva(level, spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
            List<AbstractAntEntity> workers = new ArrayList<>();
            for (int i = 0; i < (mode == Case.PAIR ? 2 : 6); i++) {
                var w = SavannaEntities.TERMITE_WORKER.get().create(level);
                w.moveTo(center.getX() + 0.5, center.getY(), center.getZ() - 1.5, 0, 0);
                if (independent) {
                    boolean major = mode == Case.ONE_MAJOR ? i == 5 : mode != Case.NO_MAJOR && i > 0;
                    w.restoreWorkerForm(c, major);
                } else if ((investigate || mode == Case.RICH) && i > 0) w.restoreWorkerForm(c, true);
                w.joinColony(c);
                w.setGrownUpAt(level.getGameTime() - (i == 0 ? 1000 : 210000 + i));
                w.setLastAte(level.getGameTime());
                w.setNoAi(true);
                level.addFreshEntity(w);
                workers.add(w);
            }
            h.runAfterDelay(25, () -> {
                // Each first role query registers a worker and can rebalance the earlier ones.
                workers.forEach(w -> c.roleOf(level, w));
                if (mode == Case.PAIR) {
                    check[0] = privateFind(h, c, tuft, workers.getLast(), null, workers.getFirst(), young::getFed, side, mode);
                    return;
                }
                var foragers = workers.stream().filter(w -> w.hasRole(ColonyRole.FORAGER)).toList();
                h.assertTrue(foragers.size() >= 2, "need two foragers");
                var first = foragers.getFirst();
                var other = foragers.get(1);
                var nurse = workers.stream().filter(w -> w.hasRole(ColonyRole.NURSE)).findFirst().orElseThrow();
                var arm = center.offset(3 * side, 0, 6);
                var opposite = center.offset(-3 * side, 0, 6);
                if (mode == Case.ONE_MAJOR) {
                    h.assertTrue(foragers.contains(workers.getLast()) && nurse == workers.getFirst(), "wrong role balance");
                    check[0] = privateFind(h, c, tuft, workers.getLast(), null, nurse, young::getFed, side, mode);
                    return;
                }
                if (independent) {
                    check[0] = privateFind(h, c, tuft, first, other, nurse, young::getFed, side, mode);
                    return;
                }
                if (competing) {
                    check[0] = competingPatches(h, c, tuft, first, other, nurse, young::getFed, side, mode);
                    return;
                }
                if (investigate) {
                    check[0] = investigation(h, c, tuft, workers.getFirst(), first, other, arm, opposite, mode == Case.GONE);
                    return;
                }
                place(first, arm);
                place(other, opposite);
                if (rich) {
                    if (!legacy) {
                        for (var w : List.of(first, other))
                            h.assertTrue(((TermiteWorkerEntity) w).secondWorkerForm(), "expected major forager");
                    }
                    // Hay normally admits four foragers. Probe a known patch from both arms.
                    int total = c.food().piecesOf(level.getBlockState(tuft));
                    for (int remaining : List.of(2, 1)) {
                        c.food().setPiecesCutForTests(tuft, total - remaining);
                        h.assertTrue(eligible(c, first, tuft) && eligible(c, other, tuft), "hay unavailable before claim");
                        var claim = new ClipGrassGoal(first);
                        first.getRandom().setSeed(0L);
                        h.assertTrue(claim.canUse() && c.food().hasGrassClaimForTests(first.getUUID()), "first claim missing");
                        boolean second = eligible(c, other, tuft);
                        SavannaMod.LOGGER.info("[phase3] {} remaining={} secondEligible={}", mode, remaining, second);
                        h.assertTrue(second == (legacy || remaining > 1), "wrong hay claim limit at " + remaining);
                        claim.stop();
                        h.assertTrue(eligible(c, other, tuft), "cancelled claim blocked replacement");
                    }
                    h.succeed();
                    return;
                }
                var door = arm.south(2);
                var alternate = opposite.south(2);
                int length = -1;
                for (var w : List.of(first, other)) {
                    h.assertTrue(eligible(c, w, tuft), "not selectable before closure " + level.getBlockState(tuft));
                    h.assertTrue(w.getNavigator().moveTo(tuft, 1.0), "no initial route");
                    var path = w.getNavigator().getRoute();
                    h.assertTrue(path.contains(w == first ? door : alternate), "wrong initial arm " + path);
                    h.assertTrue(length < 0 || path.size() == length, "arms differ in length");
                    length = path.size();
                    SavannaMod.LOGGER.info("[fork] initial {}", path);
                    w.getNavigator().stop();
                }
                first.setNoAi(false);
                // Seed the first work check so the approach always closes after a successful claim.
                var clip = new ClipGrassGoal(first);
                first.getRandom().setSeed(0L);
                h.assertTrue(clip.canUse(), "could not claim tuft time=" + c.timeOfDay(level) + " out=" + c.isForagingTime(level)
                        + " alarm=" + c.isAlarmed(level, first.blockPosition()) + " full=" + first.hasFullMandibles()
                        + " eligible=" + eligible(c, first, tuft) + " role=" + c.roleOf(level, first));
                h.assertTrue(c.food().hasGrassClaimForTests(first.getUUID()), "initial claim missing");
                clip.start();
                level.setBlock(door, Blocks.STONE.defaultBlockState(), 3);
                if (!connected) level.setBlock(arm.north(), Blocks.STONE.defaultBlockState(), 3);
                if (mode == Case.UNKNOWN) {
                    // A partial collision shape still seals the passage but cannot prove separation.
                    level.setBlock(arm.above(), Blocks.OAK_SLAB.defaultBlockState()
                            .setValue(net.minecraft.world.level.block.SlabBlock.TYPE,
                                    net.minecraft.world.level.block.state.properties.SlabType.TOP), 3);
                }
                clip.tick();
                if (connected) {
                    var route = first.getNavigator().getRoute();
                    h.assertTrue(clip.canContinueToUse() && route != null && route.contains(alternate), "missed detour " + route);
                    SavannaMod.LOGGER.info("[fork] detour {}", route);
                } else {
                    h.assertTrue(!clip.canContinueToUse(), "isolated search did not fail");
                }
                clip.stop();
                first.setNoAi(true);
                h.assertTrue(!c.food().hasGrassClaimForTests(first.getUUID()), "claim retained");
                h.assertTrue(other.getNavigator().moveTo(tuft, 1.0), "other route also blocked");
                other.getNavigator().stop();
                nurse.setNoAi(false);
                long start = level.getGameTime();
                int food = c.food().getFood();
                var sample = c.food().sampleForTests();
                var active = connected ? first : other;
                if (mode == Case.BOTH) {
                    level.setBlock(alternate, Blocks.STONE.defaultBlockState(), 3);
                    level.setBlock(opposite.north(), Blocks.STONE.defaultBlockState(), 3);
                }
                if (mode == Case.LIVE) other.setNoAi(false);
                boolean shared = legacy || mode == Case.UNKNOWN;
                int wait = switch (mode) {
                    case ALARM_CONTROL, LEGACY, UNKNOWN, EXPIRY -> 400;
                    case BOTH -> 240;
                    case REPAIR -> 80;
                    default -> 2;
                };
                h.assertTrue(eligible(c, other, tuft) != shared && eligible(c, first, tuft) == connected,
                        "unexpected immediate eligibility, shared failures=" + c.food().sharedFailuresForTests());
                h.assertTrue(c.food().sharedFailuresForTests() == (mode == Case.UNKNOWN ? 1 : 0), "wrong fallback count");
                if (!connected && !shared) {
                    h.assertTrue(!tuft.equals(c.food().findGrass(level, arm.south(), Set.of(), other.getUUID(), false)),
                            "neighbor in the same passage ignored its failure");
                }
                if (mode == Case.REPAIR || mode == Case.LEGACY || mode == Case.UNKNOWN) {
                    c.food().missedScout(level, arm, tuft);
                    h.assertTrue(c.food().blocksScout(level, arm.south(), opposite) == (mode == Case.REPAIR)
                            && !c.food().blocksScout(level, opposite, tuft)
                            && !c.food().blocksScout(level, arm, arm.south()), "incorrect scout exclusion");
                }
                if (mode == Case.SWITCH) {
                    // The colony can offer this side, but the original errand still avoids the plant.
                    place(first, opposite.north());
                    first.getRandom().setSeed(0L);
                    h.assertTrue(eligible(c, first, tuft) && !clip.canUse(), "personal avoidance lost on switch");
                    place(first, arm);
                }
                if (mode == Case.LAST) {
                    // Missing land gives a shared indoor failure only. Always undo the simulated unload.
                    try {
                        com.antcolonies.colony.LandReady.pretendNotReadyForTests(tuft, 0, true);
                        c.food().noWayTo(level, tuft, opposite, true, 400);
                    } finally {
                        com.antcolonies.colony.LandReady.pretendNotReadyForTests(tuft, 0, false);
                    }
                    h.assertTrue(c.food().sharedFailuresForTests() == 1 && eligible(c, other, tuft),
                            "indoor fallback closed outdoor approach");
                }
                var result = new Object() {
                    boolean carried, passed, nursing;
                    long alerted = -1, fled = -1, safe = -1;
                    int failures = connected ? 0 : 1;
                    BlockPos previous;
                };
                check[0] = () -> {
                    long elapsed = level.getGameTime() - start;
                    if (alarm) {
                        int cargo = active.isCarryingSeed() ? 1 : 0;
                        h.assertTrue(active.isAlive() && sample.cuts <= 1 && sample.cuts == sample.deposits + cargo,
                                "carrier mismatch cuts=" + sample.cuts + " deposits=" + sample.deposits + " held=" + cargo);
                    }
                    if (nurse.runsGoal(com.antcolonies.entity.goal.FeedLarvaGoal.class)) result.nursing = true;
                    if (mode == Case.REPAIR && elapsed == 39)
                        h.assertTrue(c.food().blocksScout(level, arm, tuft), "early scout retry");
                    if (mode == Case.REPAIR && elapsed == 40)
                        h.assertTrue(!c.food().blocksScout(level, arm, tuft), "scout retry did not expire");
                    if (mode == Case.REPAIR && elapsed == 80) {
                        c.food().missedScout(level, arm, tuft);
                        h.assertTrue(c.food().blocksScout(level, arm, tuft), "missing second scout wait");
                        level.setBlock(door, Blocks.AIR.defaultBlockState(), 3);
                        level.setBlock(arm.north(), Blocks.AIR.defaultBlockState(), 3);
                        h.assertTrue(!c.food().blocksScout(level, arm, tuft), "repair left scout wait");
                        h.assertTrue(first.getNavigator().moveTo(tuft, 1.0), "repair did not restore the path");
                        first.getNavigator().stop();
                    }
                    if (mode == Case.BOTH && elapsed == 1) {
                        // A separate approach can try immediately. This one is now sealed too.
                        var retry = new ClipGrassGoal(other);
                        other.getRandom().setSeed(0L);
                        h.assertTrue(retry.canUse(), "opposite approach suppressed");
                        retry.start();
                        retry.tick();
                        h.assertTrue(!retry.canContinueToUse(), "second blocked arm found a path");
                        retry.stop();
                        result.failures++;
                        h.assertTrue(!c.food().hasGrassClaimForTests(other.getUUID()), "retry held claim");
                    }
                    if (mode == Case.BOTH && elapsed == wait) {
                        level.setBlock(alternate, Blocks.AIR.defaultBlockState(), 3);
                        level.setBlock(opposite.north(), Blocks.AIR.defaultBlockState(), 3);
                    }
                    if (elapsed > 0 && elapsed < wait && mode != Case.LIVE && !connected) {
                        boolean bothBlocked = shared || mode == Case.BOTH;
                        h.assertTrue(c.food().getPiecesCut(tuft) == before && c.foodMap().knows(tuft, other.getUUID())
                                && eligible(c, other, tuft) != bothBlocked && !eligible(c, first, tuft),
                                "wrong scope at " + elapsed);
                    }
                    if (elapsed == wait) {
                        if (mode != Case.LIVE) h.assertTrue(eligible(c, other, tuft), "open arm excluded");
                        if (mode == Case.REPAIR || mode == Case.EXPIRY) {
                            h.assertTrue(eligible(c, first, tuft), "local wait did not clear");
                            c.food().claimGrass(level, tuft, first.getUUID());
                            h.assertTrue(!eligible(c, other, tuft), "second probe bypassed claim");
                            c.food().releaseGrass(first.getUUID());
                        }
                        if (mode == Case.BOTH) h.assertTrue(!eligible(c, first, tuft), "repair cleared both sides");
                        SavannaMod.LOGGER.info("[fork] mode={} side={} wait={} failures={} fed={}", mode, side,
                                elapsed, result.failures, young.getFed());
                        active.setNoAi(false);
                    }
                    if (!active.blockPosition().equals(result.previous)) {
                        result.previous = active.blockPosition();
                        SavannaMod.LOGGER.info("[fork] mode={} side={} tick={} at={} cargo={}", mode, side, elapsed,
                                result.previous.subtract(center), active.isCarryingSeed());
                    }
                    // After repair either arm is valid. Count only an observed crossing of an open cell.
                    if (active.blockPosition().equals(alternate) && level.isEmptyBlock(alternate)
                            || mode == Case.REPAIR && elapsed >= 80 && active.blockPosition().equals(door)
                            && level.isEmptyBlock(door)) result.passed = true;
                    boolean cut = mode == Case.LAST ? !c.food().isFoodPlant(level.getBlockState(tuft))
                            : c.food().getPiecesCut(tuft) == 1;
                    if (active.isCarryingSeed()) {
                        h.assertTrue(result.passed && cut, "pickup bypassed open arm");
                        if (!result.carried) h.assertTrue(!eligible(c, other, tuft), "cut rest ignored");
                        if (alarm && !result.carried) {
                            h.assertTrue(!c.nest().isInside(level, active.blockPosition()), "cut inside");
                            c.part(SavannaParts.ALARM).orElseThrow().trouble(level,
                                    com.antcolonies.savanna.colony.Alarm.Kind.FOE, active.blockPosition());
                            h.assertTrue(c.isAlarmed(level, active.blockPosition()), "alarm did not reach carrier");
                            result.alerted = elapsed;
                        }
                        if (alarm && result.fled < 0 && active.runsGoal(com.antcolonies.entity.goal.FleeGoal.class))
                            result.fled = elapsed;
                        if (alarm && result.safe < 0 && active.isSheltered()) result.safe = elapsed;
                        result.carried = true;
                    }
                    if (result.carried && !active.isCarryingSeed() && c.food().getFood() == food + 1) {
                        active.setNoAi(true);
                        h.assertTrue(cut && c.ledger().store() == 0, "wrong cut or credit");
                        if (result.nursing && young.getFed() > 0) {
                            if (alarm) {
                                SavannaMod.LOGGER.info("[carrier] {} alarm={} flee={} shelter={} delivered={}",
                                        mode, result.alerted, result.fled, result.safe, elapsed);
                                h.assertTrue(result.safe > result.alerted, "never sheltered with cargo");
                                // The legacy control can walk home without ever starting FleeGoal.
                                if (!legacy) h.assertTrue(result.fled > result.alerted && result.fled <= result.safe
                                        && result.fled - result.alerted <= 60, "missed first alarm with cargo");
                            }
                            SavannaMod.LOGGER.info("[fork] delivered side={} mode={} elapsed={} fed={} cuts=1", side,
                                    mode, level.getGameTime() - start, young.getFed());
                            h.succeed();
                        }
                    }
                };
            });
        });
    }

    private static Runnable competingPatches(GameTestHelper h, Colony c, BlockPos middle, AbstractAntEntity first,
            AbstractAntEntity other, AbstractAntEntity nurse, java.util.function.IntSupplier fed, int side, Case mode) {
        var level = h.getLevel();
        var map = c.foodMap();
        var food = c.food();
        var sample = food.sampleForTests();
        var rich = middle.offset(2 * side, 0, 0);
        var spare = middle.offset(-2 * side, 0, 0);
        var near = middle.offset(3 * side, 0, -7);
        var far = middle.offset(-3 * side, 0, -7);
        level.setBlock(middle, Blocks.STONE.defaultBlockState(), 3);
        splitMouths(level, middle, near, far);
        // A roofed cross passage gives a fleeing carrier a real choice of exits.
        boolean escape = mode == Case.ESCAPE;
        if (escape) for (int x = -2; x <= 2; x++)
            level.setBlock(middle.offset(x, 0, -3), Blocks.AIR.defaultBlockState(), 3);
        for (var plant : List.of(rich, spare)) {
            level.setBlock(plant, Blocks.HAY_BLOCK.defaultBlockState(), 3);
            level.setBlock(plant.above(), level.getBlockState(middle.above()), 3);
        }
        map.setTestArea(new net.minecraft.world.phys.AABB(rich).minmax(new net.minecraft.world.phys.AABB(spare)));
        food.rescanPlantsSoon();
        int prior = food.piecesOf(level.getBlockState(spare)) / 2;
        food.setPiecesCutForTests(spare, prior);
        place(first, rich.offset(side, 0, 0));
        place(other, spare.offset(-side, 0, 0));
        nurse.setNoAi(false);
        return new Runnable() {
            long start = -1, switched = -1, alert = -1, passed = -1, delivered = -1;
            boolean nursing, secondClaim, released;
            long fled = -1, diverted = -1, richHome = -1, spareHome = -1, richDeposit = -1;

            public void run() {
                long t = h.getTick();
                nursing |= nurse.runsGoal(com.antcolonies.entity.goal.FeedLarvaGoal.class);
                h.assertTrue(!food.hasGrassClaimForTests(nurse.getUUID()), "nurse claimed a patch");
                if (start < 0) {
                    if (!map.knows(spare, first.getUUID()) || !map.knows(rich, other.getUUID())) {
                        h.assertTrue(t < 300, "both patches not discovered");
                        return;
                    }
                    h.assertTrue(eligible(c, first, rich) && eligible(c, other, rich), "no shared preference");
                    start = t;
                    first.setNoAi(false);
                }
                if (switched < 0 && food.hasGrassClaimForTests(first.getUUID())) {
                    h.assertTrue(eligible(c, other, spare), "occupied patch blocked alternate");
                    switched = t;
                    other.setNoAi(false);
                }
                secondClaim |= food.hasGrassClaimForTests(other.getUUID());
                boolean a = first.isCarryingSeed(), b = other.isCarryingSeed();
                h.assertTrue(sample.cuts <= 2 && sample.cuts == sample.deposits + (a ? 1 : 0) + (b ? 1 : 0),
                        "two-patch cargo imbalance");
                if (alert < 0) {
                    h.assertTrue(!map.isKnown(rich) && !map.isKnown(spare) && sample.deposits == 0, "early report");
                    if (a) first.setNoAi(true);
                    if (b) other.setNoAi(true);
                    if (!a || !b) return;
                    h.assertTrue(secondClaim && switched >= start && food.getPiecesCut(rich) == 1
                            && food.getPiecesCut(spare) == prior + 1 && first.blockPosition().distSqr(rich) <= 3
                            && other.blockPosition().distSqr(spare) <= 3, "wrong cutter or source");
                    alert = t;
                    if (mode == Case.COMPETE) level.setBlock(rich, Blocks.AIR.defaultBlockState(), 3);
                    else {
                        // Place the edge of the foe's radius between the two arms.
                        c.part(SavannaParts.ALARM).orElseThrow().trouble(level,
                                com.antcolonies.savanna.colony.Alarm.Kind.FOE, middle.offset(15 * side, 0, -4));
                        h.assertTrue(c.isAlarmed(level, near) && c.isAlarmed(level, rich)
                                && !c.isAlarmed(level, far) && !c.isAlarmed(level, spare), "alarm did not split fork");
                    }
                    if (escape) {
                        h.assertTrue(c.isAlarmed(level, first.blockPosition()) && !c.isAlarmed(level, other.blockPosition()),
                                "wrong carrier exposed");
                        first.setNoAi(false);
                    }
                    other.setNoAi(false);
                }
                if (b && other.blockPosition().equals(far) && passed < 0) {
                    h.assertTrue(!c.isAlarmed(level, far) && (mode == Case.COMPETE || c.isAlarmed(level, near)),
                            "did not cross during split alarm");
                    passed = t;
                }
                h.assertTrue(map.successfulReturns(spare) <= 1 && map.successfulReturns(rich) <= 1, "duplicate return");
                if (escape) {
                    if (first.runsGoal(com.antcolonies.entity.goal.FleeGoal.class) && fled < 0) fled = t;
                    h.assertTrue(!other.runsGoal(com.antcolonies.entity.goal.FleeGoal.class), "safe carrier fled");
                    if (a && first.blockPosition().equals(far) && diverted < 0) {
                        h.assertTrue(c.isAlarmed(level, near) && !c.isAlarmed(level, far), "detour after alarm faded");
                        diverted = t;
                    }
                    if ((a && first.blockPosition().equals(near)) || (t - alert) % 200 == 0)
                        SavannaMod.LOGGER.info("[escape] side={} elapsed={} first={} other={} fled={} nearAlarm={} deposits={}",
                                side, t - alert, first.blockPosition().subtract(middle), other.blockPosition().subtract(middle),
                                fled, c.isAlarmed(level, near), sample.deposits);
                    h.assertTrue(!first.blockPosition().equals(near) || !c.isAlarmed(level, near), "crossed alarmed exit");
                    if (map.confirmed(rich) && richHome < 0) {
                        h.assertTrue(diverted >= alert && c.nest().isInside(level, first.blockPosition()), "wrong rich return");
                        richHome = t;
                    }
                    if (map.confirmed(spare) && spareHome < 0) {
                        h.assertTrue(passed >= alert && c.nest().isInside(level, other.blockPosition()), "wrong spare return");
                        spareHome = t;
                    }
                    // Stop only after each completed handoff so neither starts a third cut.
                    if (!a && richDeposit < 0) {
                        h.assertTrue(richHome >= alert, "rich load lost");
                        richDeposit = t;
                        first.setNoAi(true);
                    }
                    if (!b && delivered < 0) {
                        h.assertTrue(spareHome >= alert, "alternate load lost");
                        delivered = t;
                        other.setNoAi(true);
                    }
                    if (a || b || !nursing || fed.getAsInt() == 0) return;
                    h.assertTrue(fled >= alert && fled - alert <= 60 && diverted >= fled && sample.deposits == 2
                            && map.confirmed(rich) && map.confirmed(spare), "incomplete autonomous retreat");
                    SavannaMod.LOGGER.info("[escape] side={} alert={} fled={} diverted={} passed={} homes={}/{} deposits={}/{} fed={}",
                            side, alert, fled, diverted, passed, richHome, spareHome, richDeposit, delivered, fed.getAsInt());
                    h.succeed();
                    return;
                }
                if (delivered < 0) {
                    // The other major can report both sightings, but only its own cut is evidence.
                    h.assertTrue(a && !map.confirmed(rich), "other trip confirmed held patch");
                    if (map.isKnown(rich)) h.assertTrue(mode == Case.SPLIT_ALARM && map.confirmed(spare),
                            "reported missing source or reported before returning");
                    if (b) return;
                    h.assertTrue(passed >= alert && map.confirmed(spare) && sample.deposits == 1, "missing alternate delivery");
                    delivered = t;
                    other.setNoAi(true);
                }
                if (!released) {
                    if (c.isAlarmed(level, near) || c.isAlarmed(level, rich)) return;
                    h.assertTrue(a && map.isKnown(rich) == (mode == Case.SPLIT_ALARM) && !map.confirmed(rich)
                            && eligible(c, other, spare)
                            && food.findGrass(level, other.blockPosition(), Set.of(spare), other.getUUID()) == null,
                            "spare unavailable or held patch reopened");
                    SavannaMod.LOGGER.info("[patches] {} side={} release={} richKnown={} richReturns={} spareReturns={}",
                            mode, side, t, map.isKnown(rich), map.successfulReturns(rich), map.successfulReturns(spare));
                    first.setNoAi(false);
                    released = true;
                }
                if (a) return;
                first.setNoAi(true);
                h.assertTrue(sample.deposits == 2 && map.confirmed(spare) && map.confirmed(rich) == (mode == Case.SPLIT_ALARM)
                        && map.isKnown(rich) == map.confirmed(rich), "wrong final credits");
                if (!nursing || fed.getAsInt() == 0) return;
                SavannaMod.LOGGER.info("[patches] {} side={} start={} switch={} bothLoaded={} crossed={} spareDeposit={} end={} richReturns={} fed={}",
                        mode, side, start, switched, alert, passed, delivered, t, map.successfulReturns(rich), fed.getAsInt());
                h.succeed();
            }
        };
    }

    private static void splitMouths(net.minecraft.server.level.ServerLevel level, BlockPos hay, BlockPos closed, BlockPos open) {
        level.setBlock(hay.north(7), Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(hay.north(6), Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(closed, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(open, Blocks.AIR.defaultBlockState(), 3);
    }

    private static Runnable privateFind(GameTestHelper h, Colony c, BlockPos hay, AbstractAntEntity first,
            AbstractAntEntity other, AbstractAntEntity nurse, java.util.function.IntSupplier fed, int side, Case mode) {
        var level = h.getLevel();
        var map = c.foodMap();
        var sample = c.food().sampleForTests();
        // Split the near crossbar. Each arm now has its own mouth, and the
        // only connection between the arms is at the food end of the tunnel.
        var closed = hay.offset(3 * side, 0, -7);
        var open = hay.offset(-3 * side, 0, -7);
        splitMouths(level, hay, closed, open);
        place(first, hay.offset(side, 0, 0));
        // A full hay block divides the far lane. Provide a roofed bypass behind it.
        for (int x = -1; x <= 1; x++) {
            level.setBlock(hay.offset(x, 0, 1), Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(hay.offset(x, 0, 2), Blocks.STONE.defaultBlockState(), 3);
        }
        if (other != null) place(other, hay.offset(-side, 0, 0));
        nurse.setNoAi(false);
        return new Runnable() {
            long found = -1, cut = -1, home = -1;
            boolean nursing, crossed, claimed;
            long delivered = -1;

            public void run() {
                long t = h.getTick();
                nursing |= nurse.runsGoal(com.antcolonies.entity.goal.FeedLarvaGoal.class);
                h.assertTrue(!c.food().hasGrassClaimForTests(nurse.getUUID()), "nurse pulled into cutting");
                if (found < 0) {
                    if (!map.knows(hay, first.getUUID()) || other != null && !map.knows(hay, other.getUUID())) return;
                    found = t;
                    h.assertTrue(!map.isKnown(hay) && !map.knows(hay, nurse.getUUID()), "private find leaked");
                    if (mode == Case.NO_MAJOR) {
                        first.setNoAi(false);
                        other.setNoAi(false);
                    } else {
                        h.assertTrue(eligible(c, first, hay) && (other == null || eligible(c, other, hay)), "independent finds unavailable");
                        if (mode == Case.ABANDONED) c.food().claimGrass(level, hay, first.getUUID());
                        else first.setNoAi(false);
                    }
                }
                long elapsed = t - found;
                if (elapsed % 400 == 0) SavannaMod.LOGGER.info("[private] {} elapsed={} claimed={} cut={} at={} load={} home={} fed={}",
                        mode, elapsed, claimed, cut, first.blockPosition().subtract(hay), first.isCarryingSeed(), home, fed.getAsInt());
                if (mode == Case.NO_MAJOR) {
                    h.assertTrue(!eligible(c, first, hay) && !eligible(c, other, hay) && sample.cuts == 0
                            && sample.deposits == 0 && !map.confirmed(hay), "minor substituted for missing cutter");
                    if (elapsed >= 650 && nursing && fed.getAsInt() > 0) {
                        SavannaMod.LOGGER.info("[private] no major elapsed={} cuts=0 fed={}", elapsed, fed.getAsInt());
                        h.succeed();
                    }
                    return;
                }
                if (mode == Case.ABANDONED) {
                    h.assertTrue(eligible(c, other, hay) == (elapsed >= 600), "wrong claim expiry at " + elapsed);
                    if (elapsed >= 600) {
                        h.assertTrue(!map.isKnown(hay) && !map.confirmed(hay) && sample.cuts == 0, "claim gave credit");
                        SavannaMod.LOGGER.info("[private] expired={} cuts=0 returns=0", elapsed);
                        h.succeed();
                    }
                    return;
                }
                claimed |= c.food().hasGrassClaimForTests(first.getUUID());
                if (first.isCarryingSeed() && cut < 0) {
                    cut = t;
                    h.assertTrue(claimed && !map.isKnown(hay), "no independent cut");
                    level.setBlock(closed, Blocks.STONE.defaultBlockState(), 3);
                    first.setNoAi(true);
                    var copy = Colony.load(c.save());
                    h.assertTrue(!copy.foodMap().isKnown(hay) && copy.foodMap().knows(hay, first.getUUID())
                            && (other == null || copy.foodMap().knows(hay, other.getUUID())), "private identities lost");
                }
                if (cut >= 0 && t - cut == 80) first.setNoAi(false);
                if (first.isCarryingSeed() && first.blockPosition().equals(open)) crossed = true;
                h.assertTrue(sample.cuts <= 1 && sample.cuts == sample.deposits + (first.isCarryingSeed() ? 1 : 0),
                        "unbalanced independent load");
                if (!map.confirmed(hay)) {
                    h.assertTrue(!map.isKnown(hay) && !map.knows(hay, null), "shared without loaded return");
                    if (claimed && other != null) h.assertTrue(!eligible(c, other, hay), "second independent cutter recruited");
                    return;
                }
                if (home < 0) {
                    home = t;
                    h.assertTrue(crossed && map.isKnown(hay) && (other == null || eligible(c, other, hay))
                            && c.nest().isInside(level, first.blockPosition()) && sample.deposits == 0,
                            "return did not confirm through open arm");
                }
                h.assertTrue(map.successfulReturns(hay) == 1 && level.getBlockState(closed).is(Blocks.STONE), "replayed return");
                if (sample.deposits == 1) {
                    first.setNoAi(true);
                    if (delivered < 0) delivered = t;
                    // Two workers are below the species' nurse threshold. Founders can still feed the young.
                    if ((mode == Case.PAIR || nursing) && fed.getAsInt() > 0) {
                        SavannaMod.LOGGER.info("[private] {} side={} found={} cut={} home={} deposit={} fed={} nurseGoal={}",
                                mode, side, found, cut, home, delivered, fed.getAsInt(), nursing);
                        h.succeed();
                    }
                }
            }
        };
    }

    private static Runnable investigation(GameTestHelper h, Colony c, BlockPos hay, AbstractAntEntity scout,
            AbstractAntEntity first, AbstractAntEntity other, BlockPos arm, BlockPos opposite, boolean remove) {
        var level = h.getLevel();
        var map = c.foodMap();
        var sample = c.food().sampleForTests();
        var clock = TestClock.still(h, 0);
        place(scout, arm.getX() < hay.getX() ? hay.west() : hay.east());
        return new Runnable() {
            long found = -1, reported = -1, claimed = -1, cut = -1, returned = -1;

            public void run() {
                long t = h.getTick();
                if (found < 0) {
                    h.assertTrue(!map.isKnown(hay), "public before discovery");
                    if (!map.knows(hay, scout.getUUID())) return;
                    found = t;
                    h.assertTrue(!eligible(c, scout, hay), "minor offered cutting work");
                }
                if (reported < 0) {
                    if (t - found < 60) {
                        h.assertTrue(!map.isKnown(hay) && !eligible(c, first, hay), "recruited before report");
                        return;
                    }
                    if (t - found == 60) {
                        clock.skipTo(12);
                        scout.setNoAi(false);
                    }
                    if (!map.isKnown(hay)) return;
                    h.assertTrue(c.nest().isInside(level, scout.blockPosition()), "reported outside nest");
                    scout.setNoAi(true);
                    clock.skipTo(0);
                    reported = t;
                    place(first, arm);
                    place(other, opposite);
                    h.assertTrue(eligible(c, first, hay) && eligible(c, other, hay) && !eligible(c, scout, hay),
                            "wrong investigators");
                    first.setNoAi(false);
                    SavannaMod.LOGGER.info("[investigation] scout={} investigator={} waiting={} hay={}",
                            scout.getUUID(), first.getUUID(), other.getUUID(), hay);
                }
                if (claimed < 0 && c.food().hasGrassClaimForTests(first.getUUID())) claimed = t;
                h.assertTrue(sample.cuts <= 1 && sample.cuts == sample.deposits + (first.isCarryingSeed() ? 1 : 0),
                        "unbalanced investigation");
                if (cut < 0 && first.isCarryingSeed()) {
                    cut = t;
                    h.assertTrue(claimed >= reported && first.blockPosition().distSqr(hay) <= 3, "no contact");
                    first.setNoAi(true);
                    var copy = Colony.load(c.save());
                    h.assertTrue(!copy.foodMap().confirmed(hay) && copy.save().getList("trialInvestigations", 10)
                            .getCompound(0).getUUID("cutter").equals(first.getUUID()), "lost returning cutter");
                    // A lost load frees the investigation without confirming the patch.
                    copy.food().releaseStorePlace(first.getUUID());
                    h.assertTrue(!copy.foodMap().confirmed(hay) && !copy.save().getList("trialInvestigations", 10)
                            .getCompound(0).hasUUID("cutter"), "abandoned load held the investigation");
                }
                if (cut >= 0 && t - cut == 40 && remove) level.setBlock(hay, Blocks.AIR.defaultBlockState(), 3);
                if (cut >= 0 && t - cut == 80) first.setNoAi(false);
                if (remove && cut >= 0 && t - cut >= 40) {
                    h.assertTrue(!map.confirmed(hay) && !eligible(c, other, hay), "recruited to missing plant");
                    if (sample.deposits == 1) {
                        h.assertTrue(!map.isKnown(hay), "stale report");
                        SavannaMod.LOGGER.info("[investigation] missing source cut={} deposit={} confirmed=false", cut, t);
                        h.succeed();
                    }
                    return;
                }
                if (!map.confirmed(hay)) {
                    h.assertTrue(!map.knows(hay, null), "early background recruitment");
                    if (claimed >= 0) h.assertTrue(!eligible(c, other, hay), "second cutter before confirmation");
                    return;
                }
                if (returned < 0) {
                    returned = t;
                    h.assertTrue(cut >= 0 && t - cut > 80 && c.nest().isInside(level, first.blockPosition())
                            && sample.deposits == 0 && eligible(c, other, hay), "invalid confirmation");
                    h.assertTrue(Colony.load(c.save()).foodMap().confirmed(hay), "lost confirmation");
                    h.assertTrue(!eligible(c, scout, hay) && map.knows(hay, null), "wrong follow-up access");
                }
                if (sample.deposits == 1) {
                    SavannaMod.LOGGER.info("[investigation] arm={} found={} report={} claim={} cut={} return={} deposit={}",
                            arm, found, reported, claimed, cut, returned, t);
                    h.succeed();
                }
            }
        };
    }

    static void buildLoop(net.minecraft.server.level.ServerLevel level, BlockPos center) {
        var tuft = center.south(10);
        // A one-block-high rectangular loop. The only entrance faces the nest.
        for (int x = -4; x <= 4; x++) for (int z = 3; z <= 11; z++) {
            BlockPos p = center.offset(x, 0, z);
            boolean lane = (Math.abs(x) == 3 && z >= 4 && z <= 10)
                    || (Math.abs(x) <= 3 && (z == 4 || z == 10)) || (x == 0 && z == 3);
            level.setBlock(p, (lane ? Blocks.AIR : Blocks.STONE).defaultBlockState(), 3);
            if (!p.equals(tuft)) level.setBlock(p.above(), Blocks.STONE.defaultBlockState(), 3);
        }
        // The plant scanner sees through a crown. Close the roof so a climber cannot cut from above.
        level.setBlock(tuft.above(), Blocks.OAK_LEAVES.defaultBlockState()
                .setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true), 3);
    }

    private static void place(AbstractAntEntity w, BlockPos p) {
        w.teleportTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5);
    }

    private static boolean eligible(Colony c, AbstractAntEntity w, BlockPos tuft) {
        return tuft.equals(c.food().findGrass(w.level(), w.blockPosition(), Set.of(), w.getUUID(), false));
    }
}

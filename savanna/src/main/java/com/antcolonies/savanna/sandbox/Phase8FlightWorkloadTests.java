package com.antcolonies.savanna.sandbox;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import com.antcolonies.savanna.colony.Alarm;
import com.antcolonies.colony.Caste;
import com.antcolonies.colony.RoyalLineage;
import com.antcolonies.debug.Perf;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.colony.Phase8Development;
import com.antcolonies.savanna.colony.Phase8FlankTrial;
import com.antcolonies.savanna.colony.Phase8FlankTrial.Side;
import com.antcolonies.savanna.colony.Phase8FlightClock.LaunchGates;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.entity.TermiteAlateEntity;
import com.antcolonies.savanna.entity.TermiteSoldierEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public final class Phase8FlightWorkloadTests {
    private static final int WARMUP = 24_001, SAMPLE = 3_000;
    private static final String MINOR = TermiteSoldierEntity.Rank.MINOR.caste();
    private static final String MAJOR = TermiteSoldierEntity.Rank.MAJOR.caste();
    private static final LaunchGates CLOCK_OBSERVER = new LaunchGates(true, true, true, false);

    @GameTest(template = "arena", batch = "p8_workload", timeoutTicks = WARMUP + SAMPLE + 100, skyAccess = true)
    public static void phase8MatchedFlightWorkload(GameTestHelper h) {
        String mode = System.getenv("P8_FLIGHT_WORKLOAD");
        h.assertTrue(mode != null && List.of("prepared-one", "prepared-two", "free-one", "free-two").contains(mode),
                "Supply a single named workload from a fresh server process");
        boolean prepared = mode.startsWith("prepared-"), two = mode.endsWith("-two");
        var level = h.getLevel();
        var session = TermiteSandboxSession.get(level);
        var origin = h.absolutePos(new BlockPos(32, 30, 24));
        var scene = session.startLineage(level, origin, two ? TermiteSandboxSession.Kind.LINEAGE_FLIGHT_PAIR
                : TermiteSandboxSession.Kind.LINEAGE_FLIGHT);
        var host = session.activeFlight();
        var parents = host.parents(level);
        h.assertTrue(parents.size() == (two ? 2 : 1), "Wrong number of live households");
        var observer = Vec3.atCenterOf(Phase8Arena.observation(origin).above(2));
        for (int i = 0; i < parents.size(); i++) {
            var c = parents.get(i);
            h.assertTrue(c.getCount(Caste.WORKER) == 12 && c.getCount(MINOR) == 1 && c.getCount(MAJOR) == 1,
                    "Each initial mound must have the same 12 workers, minor and major");
            // One fixed analytical viewer at the same actual arena coordinates in both cases.
            // This is not an in-game frame-rate or a matched performance A/B on an old scene.
            c.population().setViewersForTests(List.of(observer));
            if (prepared) session.prepareRetainedPair(level, i != 0);
        }
        if (prepared) session.prepareFlightWeather(level);
        long start = level.getGameTime();
        long[] times = new long[SAMPLE], counters = {-1, -1};
        int[] bodies = {Integer.MAX_VALUE, 0, 0, 0, 0}; // min/max, remaining parent, open, home
        var observedPairs = new HashSet<UUID>();
        SavannaMod.LOGGER.info("[p8-workload-setup] mode={} pid={} mounds={} worldSeed={} moundSeed={} warmup={} sample={} "
                        + "workerStartPerMound=12 minorStartPerMound=1 majorStartPerMound=1 preparedRetainedPerMound={} "
                        + "observer={} instrumentation=GameTest-full-server-MSPT-not-TPS pathCounters=framework-only",
                mode, ProcessHandle.current().pid(), parents.size(), level.getSeed(), Phase8Household.SEED,
                WARMUP, SAMPLE, prepared ? 2 : 0, observer.subtract(Vec3.atBottomCenterOf(origin)));
        h.onEachTick(() -> {
            int t = (int) h.getTick() - WARMUP;
            if (t < 0) return;
            if (t == 0) {
                counters[0] = Perf.searchesForTests();
                counters[1] = Perf.failuresForTests();
            } else {
                var server = level.getServer();
                var ring = server.getTickTimesNanos();
                times[t - 1] = ring[Math.floorMod(server.getTickCount() - 1, ring.length)];
            }
            if (t % 100 == 0) {
                int bodyCount = 0, open = 0, home = 0;
                var live = host.parents(level);
                for (var parent : live) {
                    var retained = Phase8Development.loadedHomeAdults(level, parent);
                    home += retained.size();
                    bodyCount += retained.size() + parent.population().realMembers(level).stream()
                            .filter(a -> a.isAlive() && !a.isNoAi()).count();
                    for (Side side : Side.values()) if (host.outletOpen(level, parent, side)) open++;
                }
                bodyCount += level.getEntitiesOfClass(TermiteAlateEntity.class, scene.bounds().inflate(0, 8, 0),
                        a -> Phase8Development.departedBody(level, a) != null).size();
                bodies[0] = Math.min(bodies[0], bodyCount);
                bodies[1] = Math.max(bodies[1], bodyCount);
                bodies[2] = live.size();
                bodies[3] = Math.max(bodies[3], open);
                bodies[4] = Math.max(bodies[4], home);
                for (var pair : host.pairs()) observedPairs.add(pair.id());
            }
            if (t != SAMPLE) return;
            int issued = 0, shed = 0, deaths = 0, withdrawn = 0, sealed = 0, unknown = 0, active = 0;
            for (var parent : parents) {
                var roster = Phase8Development.issuedDepartureMembers(level, parent, host.id());
                if (roster == null) { unknown++; continue; }
                for (UUID member : roster.keySet()) {
                    issued++;
                    var e = Phase8Development.departureFor(level, parent.getId(), member);
                    if (e == null) { unknown++; continue; }
                    if (e.progress().shedAt() >= 0) shed++;
                    if (e.seal() != null) sealed++;
                    if (e.diedAt() >= 0) deaths++;
                    if (e.withdrawnAt() >= 0) withdrawn++;
                    if (e.activeBody()) active++;
                }
            }
            Arrays.sort(times);
            h.assertTrue(times[0] > 0 && bodies[1] > 0, "No measurable runtime workload");
            double median = (times[SAMPLE / 2 - 1] / 2.0 + times[SAMPLE / 2] / 2.0) / 1e6;
            SavannaMod.LOGGER.info(String.format(Locale.ROOT,
                    "[p8-workload-result] %s n=%d minGameTick=%d maxGameTick=%d medianMs=%.3f p95Ms=%.3f maxMs=%.3f over50=%d "
                    + "frameworkSearches=%d frameworkSearchFailures=%d minLiveBodies=%d maxLiveBodies=%d remainingParents=%d "
                    + "openPeak=%d retainedPeak=%d departureReceipts=%d shedReceipts=%d deathReceipts=%d withdrawnReceipts=%d "
                    + "activeReceipts=%d sealedMemberReceipts=%d unknownOwnerOrMember=%d sampledPairIds=%d",
                    mode, SAMPLE, start + WARMUP, level.getGameTime(), median, times[(int) Math.ceil(SAMPLE * .95) - 1] / 1e6,
                    times[SAMPLE - 1] / 1e6, Arrays.stream(times).filter(ns -> ns > 50_000_000L).count(),
                    Perf.searchesForTests() - counters[0], Perf.failuresForTests() - counters[1], bodies[0], bodies[1], bodies[2],
                    bodies[3], bodies[4], issued, shed, deaths, withdrawn, active, sealed, unknown, observedPairs.size()));
            // Report missed opportunities exactly. A failure to depart/contact is not a harness failure or biological death.
            h.succeed();
        });
    }

    @GameTest(template = "arena", batch = "p8_flight_stimuli", timeoutTicks = 75000, skyAccess = true)
    public static void phase8NativeFlightOpeningRefusesAdverseConditions(GameTestHelper h) {
        String stimulus = System.getenv("P8_FLIGHT_STIMULUS");
        h.assertTrue(stimulus != null && List.of("renewed-rain", "alarm", "foreign-cover", "lost-royal").contains(stimulus),
                "Select one isolated natural-boundary stimulus");
        ServerLevel level = h.getLevel();
        var session = TermiteSandboxSession.get(level);
        var scene = session.startLineage(level, h.absolutePos(new BlockPos(32, 30, 24)), TermiteSandboxSession.Kind.LINEAGE_FLIGHT);
        var host = session.activeFlight();
        var parent = session.lineageColony(level, false);
        h.assertTrue(parent != null, "No live 8B parent");
        session.prepareRetainedPair(level, false);
        session.prepareFlightWeather(level);
        var trialRoster = Phase8Development.loadedHomeAdults(level, parent).stream()
                .map(TermiteAlateEntity::getUUID).toList();
        long start = level.getGameTime();
        var flanks = Arrays.stream(Side.values()).map(side -> Phase8FlankTrial.flank(parent.getCenter(), side)).toList();
        boolean rainLane = "renewed-rain".equals(stimulus);
        long[] restartedRain = {-1};
        h.onEachTick(() -> {
            long elapsed = level.getGameTime() - start;
            if (rainLane) {
                // Not a scripted mid-clear weather override. Observe the SECOND actual private rain event.
                if (elapsed < Phase8SceneWeather.PERIOD + Phase8SceneWeather.RAIN_START) return;
                var sample = host.weather(level, parent);
                var clock = Phase8Development.flightClock(level, parent, scene.colonyId(), CLOCK_OBSERVER);
                if (!sample.raining()) return;
                if (restartedRain[0] < 0) restartedRain[0] = level.getGameTime();
                h.assertTrue(clock != null && !clock.mayDepart(), "Renewed observed rain permitted another launch");
                for (UUID member : trialRoster) {
                    var row = Phase8Development.departureFor(level, parent.getId(), member);
                    h.assertTrue(row == null || row.progress().departedAt() < restartedRain[0], "Renewed rain handed out a new departure");
                }
                if (level.getGameTime() - restartedRain[0] < 49) return;
                SavannaMod.LOGGER.info("[p8-flight-stimulus] mode={} observedTick={} firstRenewedTick={} clock={} launch=false",
                        stimulus, level.getGameTime(), restartedRain[0], clock);
                h.succeed();
                return;
            }
            if (elapsed == 25190) {
                if ("lost-royal".equals(stimulus))
                    session.challengeRoyalLoss(level, false, RoyalLineage.Role.KING);
                if ("foreign-cover".equals(stimulus)) for (var f : flanks) {
                    var lid = f.plug().above();
                    h.assertTrue(level.isEmptyBlock(lid) && level.setBlock(lid, Blocks.EMERALD_BLOCK.defaultBlockState(),
                            Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE), "Could not place exact controlled obstruction");
                }
            }
            if ("alarm".equals(stimulus) && elapsed >= 25190 && elapsed % 20 == 10) {
                var alarm = parent.part(SavannaParts.ALARM).orElseThrow();
                for (var f : flanks) alarm.trouble(level, Alarm.Kind.FOE, f.plug());
            }
            if (elapsed < 25220 || elapsed > 25620) return;
            h.assertTrue(Phase8Development.issuedDepartureMembers(level, parent, scene.colonyId()).isEmpty(),
                    "The native parent launched during an observed adverse control");
            switch (stimulus) {
                case "alarm" -> h.assertTrue(flanks.stream().allMatch(f -> parent.isAlarmed(level, f.plug())),
                        "The exact native flanks are not currently alarmed");
                case "foreign-cover" -> h.assertTrue(flanks.stream().allMatch(f -> level.getBlockState(f.plug().above()).is(Blocks.EMERALD_BLOCK)),
                        "Native behavior overwrote the unrelated physical obstruction");
                case "lost-royal" -> h.assertTrue(parent.royalLineage().orElseThrow().kingDiedAt() >= 0,
                        "The control did not see the exact king's positive loss");
                default -> throw new AssertionError("Unsupported stimulus");
            }
            if (elapsed == 25620) {
                SavannaMod.LOGGER.info("[p8-flight-stimulus] mode={} t={} start={} clock={} departures=0 prepared=2 "
                                + "scope={} openWest={} openEast={}", stimulus, level.getGameTime(), start,
                        Phase8Development.flightClock(level, parent, scene.colonyId(), CLOCK_OBSERVER), host.id(),
                        host.outletOpen(level, parent, Side.WEST), host.outletOpen(level, parent, Side.EAST));
                h.succeed();
            }
        });
    }
}

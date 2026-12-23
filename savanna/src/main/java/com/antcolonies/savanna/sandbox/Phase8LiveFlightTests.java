package com.antcolonies.savanna.sandbox;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ForagingHoles;
import com.antcolonies.colony.LineageBrood.Sex;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.colony.Phase8Development;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.colony.Phase8FlankTrial;
import com.antcolonies.savanna.colony.Phase8FlankTrial.Side;
import com.antcolonies.savanna.colony.Phase8FlightClock;
import com.antcolonies.savanna.colony.Phase8FlightProgress.Stage;
import com.antcolonies.savanna.entity.TermiteAlateEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public final class Phase8LiveFlightTests {
    /** Female smoke ONLY. Prepared biological threshold, adults and marked stock; no assigned mate. */
    @GameTest(template = "arena", batch = "phase8_live_departure", timeoutTicks = 34000, skyAccess = true)
    public static void phase8PreparedLiveArenaUsesNativeDeparture(GameTestHelper h) {
        smoke(h, false);
    }

    @GameTest(template = "arena", batch = "p8_smoke_negative", timeoutTicks = 34000, skyAccess = true)
    public static void stressPhase8LostFemaleDoesNotPassSmoke(GameTestHelper h) {
        smoke(h, true);
    }

    private static void smoke(GameTestHelper h, boolean loseFemale) {
        var level = h.getLevel();
        var session = TermiteSandboxSession.get(level);
        var scene = session.startLineage(level, h.absolutePos(new BlockPos(32, 30, 24)),
                TermiteSandboxSession.Kind.LINEAGE_FLIGHT);
        var parent = session.lineageColony(level, false);
        h.assertTrue(parent != null && scene.colonyId().equals(session.flightArenaFor(level, parent)),
                "ordinary or incomplete arena cannot be used for 8B");
        session.prepareRetainedPair(level, false);
        var originalFemale = Phase8Development.loadedHomeAdults(level, parent).stream()
                .filter(a -> a.sex() == Sex.FEMALE).findFirst().orElseThrow();
        Set<UUID> home = Phase8Development.loadedHomeAdults(level, parent).stream()
                .map(TermiteAlateEntity::getUUID).collect(Collectors.toSet());
        h.assertTrue(home.size() == 2, "expected two exact actual prepared retained bodies");
        session.prepareFlightWeather(level);
        long start = level.getGameTime();
        h.runAfterDelay(24000, () -> prepareStock(level, parent));
        Map<UUID, Stage> stages = new HashMap<>();
        long[] sawLandAt = {-1};
        UUID[] observedFemale = {null};
        Set<Side> sawGuardedOpen = java.util.EnumSet.noneOf(Side.class);
        h.onEachTick(() -> {
            long now = level.getGameTime();
            var host = session.activeFlight();
            var sky = host.weather(level, parent);
            var departures = Phase8Development.departures(level, parent, scene.colonyId());
            for (Side side : Side.values()) {
                var f = Phase8FlankTrial.flank(parent.getCenter(), side);
                if (host.outletOpen(level, parent, side) && sawGuardedOpen.add(side)) {
                    h.assertTrue(TermiteSandboxSession.currentFlightOutlet(level, parent, f.plug())
                            && !TermiteSandboxSession.currentFlightOutlet(level, parent, f.plug().above())
                            && ForagingHoles.isOpen(level, f.plug()), "ownership must not hide an actual open aperture");
                    h.assertTrue(!parent.foragingHoles().wantsPlugged(level, f.plug())
                            && !parent.foragingHoles().plug(level, f.plug(), f.worker())
                            && ForagingHoles.isOpen(level, f.plug()), "an ordinary writer reclaimed the live trial outlet");
                }
            }
            if (h.getTick() % 2000 == 0 || h.getTick() >= 24000 && h.getTick() % 100 == 0 && h.getTick() <= 26100) {
                var time = Phase8Development.flightClock(level, parent, scene.colonyId(),
                        new Phase8FlightClock.LaunchGates(true, true, true, false));
                SavannaMod.LOGGER.info("[p8-live-flight-controls] t={} elapsed={} sky={} rain={} clock={} outlets={},{} blocks={},{} home={}",
                        now, now - start, sky.skyTime(), sky.raining(), time,
                        host.outletOpen(level, parent, Side.WEST), host.outletOpen(level, parent, Side.EAST),
                        level.getBlockState(Phase8FlankTrial.flank(parent.getCenter(), Side.WEST).plug()),
                        level.getBlockState(Phase8FlankTrial.flank(parent.getCenter(), Side.EAST).plug()),
                        Phase8Development.loadedHomeAdults(level, parent).stream()
                                .map(a -> a.getUUID() + "@" + a.position() + ":floor=" + a.onGround()).toList());
            }
            if (now - start < 25201) h.assertTrue(departures.isEmpty(), "a body launched before the actual rain duration and dusk");
            for (var entry : departures) {
                var p = entry.progress();
                h.assertTrue(home.contains(p.member()) && p.natal().equals(parent.getId())
                        && p.departedAt() >= start + 25201 && level.getEntity(p.member()) instanceof TermiteAlateEntity,
                        "launch recreated an alate or ignored birth/actual dry and rain time");
                Stage previous = stages.put(p.member(), p.stage());
                if (previous != p.stage()) {
                    SavannaMod.LOGGER.info("[p8-live-flight-controls] t={} member={} stage={} spell={} starter={} shed={}",
                            now, p.member(), p.stage(), p.spell(), p.starter(), p.shedAt());
                }
                if (p.stage() == Stage.GROUNDED && p.sex() == Sex.FEMALE && sawLandAt[0] < 0) {
                    sawLandAt[0] = now;
                    observedFemale[0] = p.member();
                    Phase8FlightReplayTests.observeExact(level, session, parent.getId(), p.member(), "first-grounded");
                }
            }
            if (sawLandAt[0] >= 0 && now > sawLandAt[0]
                    && (now - sawLandAt[0] <= 8 || (now - sawLandAt[0]) % 100 == 0)) {
                Phase8FlightReplayTests.observeExact(level, session, parent.getId(), observedFemale[0], "ground-follow-up");
            }
            if (loseFemale && sawLandAt[0] >= 0 && now - sawLandAt[0] == 10) {
                h.assertTrue(Phase8MilestoneTests.liveShed(level, originalFemale, Sex.FEMALE, sawLandAt[0])
                        && originalFemale.hurt(level.damageSources().genericKill(), Float.MAX_VALUE) && !originalFemale.isAlive(),
                        "Expected a real controlled female loss after landing");
            }
            // Let actual free contact occur or miss; this test does not stage a landing partner or require one by fiat.
            if (sawLandAt[0] >= 0 && now - sawLandAt[0] >= 400) {
                boolean live = originalFemale.getUUID().equals(observedFemale[0])
                        && Phase8MilestoneTests.liveShed(level, originalFemale, Sex.FEMALE, sawLandAt[0]);
                if (loseFemale) {
                    var row = Phase8Development.departureFor(level, parent.getId(), originalFemale.getUUID());
                    h.assertTrue(!live && row != null && row.diedAt() == sawLandAt[0] + 10 && row.seal() == null,
                            "A dead female should fail the same +400 predicate even with a successful first landing");
                    SavannaMod.LOGGER.info("[p8-smoke-negative] t={} exactFemale={} landing={} confirmedLoss={} liveAt400={}",
                            now, originalFemale.getUUID(), sawLandAt[0], row.diedAt(), live);
                    h.succeed();
                    return;
                }
                h.assertTrue(live,
                        "Female smoke requires the same live registered shed female after 400 ticks, not a past landing");
                h.assertTrue(!sawGuardedOpen.isEmpty(), "no physical scoped outlet reached the ordinary writer fence");
                SavannaMod.LOGGER.info("[p8-live-flight-controls] scope=female-smoke-only observed t={} departed={} femaleGrounded={} maleStarterDeparture={} paired={}",
                        now, departures.size(), departures.stream().anyMatch(d -> d.grounded() && d.progress().sex() == Sex.FEMALE),
                        departures.stream().anyMatch(d -> d.starter() != null && d.progress().sex() == Sex.MALE), host.pairs().size());
                h.succeed();
            }
        });
    }

    /** Same explicitly stocked first-window fixture; never called by the player or hands-off paths. */
    static void prepareStock(ServerLevel level, Colony parent) {
        prepareStock(level, parent, 8, 3, 12);
    }

    /** Separate near-dusk supply contrast. Never used for the historical +24,000 smoke or the player route. */
    static void prepareLateStock(ServerLevel level, Colony parent) {
        prepareStock(level, parent, 14, 4, 42);
    }

    private static void prepareStock(ServerLevel level, Colony parent, int bedLimit, int layers, int tips) {
        // Prepared stock is not autonomous forage. A male must still walk to an actual marked
        // natal comb and collect C1's live contact proof; no starter token or meal is injected.
        var garden = parent.part(SavannaParts.FUNGUS_GARDEN).orElseThrow();
        var beds = parent.nest().getFoodStoreCells(level).stream()
                .filter(level::isEmptyBlock).limit(bedLimit).toList();
        int placed = 0;
        for (var bed : beds) for (int i = 0; i < layers; i++) {
            if (parent.food().depositCarried(level, bed, parent.food().harvestedPiece())) placed++;
        }
        garden.setAgeingSpeedForTests(100000);
        garden.grow(level);
        garden.setAgeingSpeedForTests(0);
        for (int i = 0; i < 10000 && garden.harvestTips() < Math.min(tips, placed); i++) garden.grow(level);
        garden.setAgeingSpeedForTests(1);
        SavannaMod.LOGGER.info("[p8-live-flight-controls] prepared-stock t={} beds={} placed={} markedTips={} limits={}/{}/{}",
                level.getGameTime(), beds.size(), placed, garden.harvestTips(), bedLimit, layers, tips);
    }
}

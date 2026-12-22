package com.antcolonies.savanna.sandbox;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.antcolonies.colony.LineageBrood.Sex;
import com.antcolonies.entity.AbstractAntEntity;
import com.antcolonies.savanna.entity.TermiteSoldierEntity;
import com.antcolonies.savanna.entity.TermiteWorkerEntity;
import com.antcolonies.savanna.colony.Phase8HomeRouteTests;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.colony.Phase8Development;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.block.FungusCombBlock;
import com.antcolonies.savanna.colony.Phase8FlankTrial;
import com.antcolonies.savanna.colony.Phase8FlankTrial.Side;
import com.antcolonies.savanna.colony.Phase8FlightClock;
import com.antcolonies.savanna.colony.Phase8FlightRuntime;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** One disposable scene per server. No closure is credited as departure or as a free-weather opportunity. */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public final class Phase8LaunchRepairTests {
    public static Phase8FlightRuntime.Scope setup(GameTestHelper h) {
        var l = h.getLevel();
        var session = TermiteSandboxSession.get(l);
        session.startLineage(l, h.absolutePos(new BlockPos(32, 30, 24)), TermiteSandboxSession.Kind.LINEAGE_FLIGHT);
        session.prepareRetainedPair(l, false);
        return session.activeFlight();
    }

    public static void shadow(GameTestHelper h, com.antcolonies.colony.Colony parent,
            com.antcolonies.savanna.entity.TermiteAlateEntity male, int layers) {
        Phase8LaunchObservationTests.trace(h.getLevel(), parent, male, layers);
    }

    /**
     * Continuous observation only. A positive count means a visible, marked, currently usable
     * candidate, not a held reservation, a path to the body, a successful contact or a launch.
     */
    @GameTest(template = "arena", batch = "p8_supply", timeoutTicks = 27200, skyAccess = true)
    public static void stressPhase8LaunchSupplyTimeline(GameTestHelper h) {
        var l = h.getLevel();
        var host = (Phase8FlightScene) setup(h);
        var c = host.parents(l).getFirst();
        var garden = c.part(SavannaParts.FUNGUS_GARDEN).orElseThrow();
        var male = Phase8Development.loadedHomeAdults(l, c).stream().filter(a -> a.sex() == Sex.MALE)
                .findFirst().orElseThrow();
        var mode = System.getenv().getOrDefault("P8_C2_SUPPLY", "prepared-one");
        h.assertTrue(mode.equals("prepared-one") || mode.equals("stock-one"), "Unknown supply recipe");
        TermiteSandboxSession.get(l).prepareFlightWeather(l);
        long start = l.getGameTime();
        if (mode.equals("stock-one")) h.runAfterDelay(24000, () -> Phase8LaunchObservationTests.stock(l, c));
        Map<BlockPos, Long> since = new HashMap<>();
        long[] longest = {-1}, bestDusk = {-1};
        int[] samples = {0}, none = {0}, available = {0};
        SavannaMod.LOGGER.info("[p8-supply] mode={} parent={} male={} start={} center={} seed={} decisionModulo={}",
                mode, c.getId(), male.getUUID(), start, c.getCenter(), l.getSeed(), Math.floorMod(c.getId().hashCode(), 20));
        h.onEachTick(() -> {
            long dt = l.getGameTime() - start;
            if (dt < 24001 || dt > 27001) return;
            samples[0]++;
            var beds = Phase8Development.starterBeds(l, c).stream()
                    .filter(b -> c.nest().phase6RouteStillClear(l, b)).toList();
            since.keySet().retainAll(beds);
            for (var p : beds) {
                long age = dt - since.computeIfAbsent(p, ignored -> dt);
                longest[0] = Math.max(longest[0], age);
                if (dt >= 25201 && dt < 27001) bestDusk[0] = Math.max(bestDusk[0], age);
            }
            if (beds.isEmpty()) none[0]++;
            if (dt >= 25201 && dt < 27001 && !beds.isEmpty()) available[0]++;
            if (l.getGameTime() % 20 == Math.floorMod(c.getId().hashCode(), 20)
                    || dt == 24001 || dt == 25201 || dt == 27001) {
                SavannaMod.LOGGER.info("[p8-supply] dt={} verifiedTips={} candidates={} maleFeet={} {}",
                        dt, garden.harvestTips(), beds.stream().map(b -> {
                            var state = l.getBlockState(b);
                            return b.subtract(c.getCenter()).toShortString() + ":layers=" + FungusCombBlock.layers(state)
                                    + ":tips=" + state.getValue(FungusCombBlock.NODULES) + ":continuous=" + (dt - since.get(b));
                        }).toList(), male.position(), host.diagnostics(c.getId()));
            }
            if (dt == 27001) {
                SavannaMod.LOGGER.info("[p8-supply-end] mode={} samples={} empty={} availableDusk={} longestElapsed={} "
                                + "longestAtDusk={} maleLaunch={}", mode, samples[0], none[0], available[0], longest[0],
                        bestDusk[0], host.getLaunch(male.getUUID()));
                h.assertTrue(samples[0] == 3001, "Missing supply observations");
                h.succeed();
            }
        });
    }

    @GameTest(template = "arena", batch = "p8_home_legacy", timeoutTicks = 250, skyAccess = true)
    public static void phase8LegacyLineageDoesNotAcquireShelves(GameTestHelper h) {
        var l = h.getLevel();
        var session = TermiteSandboxSession.get(l);
        session.startLineage(l, h.absolutePos(new BlockPos(32, 30, 24)), TermiteSandboxSession.Kind.LINEAGE);
        var c = session.lineageColony(l, false);
        h.runAfterDelay(5, () -> {
            h.assertTrue(c != null && session.flightArenaFor(l, c) == null && session.activeFlight() == null,
                    "Existing 8A parent entered flight");
            for (int d : new int[]{-1, 1}) {
                var shelf = c.getCenter().offset(2 * d, -2, -1);
                h.assertTrue(!c.nest().nestCells(l).contains(shelf) && l.getBlockState(shelf).is(Blocks.DIRT),
                        "Legacy trial acquired a flight-only shelf");
            }
            h.succeed();
        });
    }

    @GameTest(template = "arena", batch = "p8_close_visitor", timeoutTicks = 4400, skyAccess = true)
    public static void phase8CrewRestoresAfterVisitor(GameTestHelper h) {
        var l = h.getLevel();
        var host = (Phase8FlightScene) setup(h);
        var parent = host.parents(l).getFirst();
        var side = Side.WEST;
        var flank = Phase8FlankTrial.flank(parent.getCenter(), side);
        var cell = flank.plug();
        var packed = l.getBlockState(cell);
        var taper = parent.getCenter().below();
        var initial = l.getBlockState(taper);
        h.assertTrue(host.writeOutlet(l, parent, side, true), "Cannot stage one already-open authorized outlet");
        var visitor = EntityType.ARMOR_STAND.create(l);
        visitor.moveTo(cell.getX() + .5, cell.getY() + .2, cell.getZ() + .5, 0, 0);
        visitor.setNoGravity(true);
        h.assertTrue(l.addFreshEntity(visitor), "Could not stage a living visitor in the aperture");
        long start = l.getGameTime();
        long[] closed = {-1};
        h.onEachTick(() -> {
            long dt = l.getGameTime() - start;
            if (dt < 300) {
                h.assertTrue(visitor.isAlive() && host.outletOpen(l, parent, side) && l.isEmptyBlock(cell),
                        "Closure packed over a visitor");
                return;
            }
            if (dt == 300) {
                SavannaMod.LOGGER.info("[p8-close-test] visitor={} dt={} {}", visitor.getUUID(), dt, host.diagnostics(parent.getId()));
                h.assertTrue(host.diagnostics(parent.getId()).contains("occupied-mouth"), "Missing independent occupancy veto");
                visitor.discard();
            }
            if (l.isEmptyBlock(cell)) {
                h.assertTrue(closed[0] < 0, "Closed aperture reopened outside a flight");
                if (dt % 200 == 0) SavannaMod.LOGGER.info("[p8-close-test] dt={} {}", dt, host.diagnostics(parent.getId()));
                return;
            }
            h.assertTrue(dt >= 340 && l.getBlockState(cell) == packed && !host.outletOpen(l, parent, side)
                    && host.ownsFlank(l, parent, side) && !host.outletOpen(l, parent, Side.EAST),
                    "Expected a single fully paid closure after the obstruction cleared");
            if (closed[0] == -1) {
                closed[0] = dt;
                SavannaMod.LOGGER.info("[p8-close-test] closed={} visitorCleared=300 {}", dt, host.diagnostics(parent.getId()));
            }
            if (dt - closed[0] >= 80) {
                h.assertTrue(initial == l.getBlockState(taper) && Phase8Development.issuedDepartureMembers(l, parent, host.id()).isEmpty(),
                        "Fixture changed the taper or issued a launch in dry weather");
                h.succeed();
            }
        });
    }

    /** Divert an actual worker + guard by a competing order when the female is already at their
     * post. Do not move, pause or disable a body, force a launch, or close either opening. */
    @GameTest(template = "arena", batch = "p8_order_held", timeoutTicks = 27200, skyAccess = true)
    public static void stressPhase8StaffInterruptionAndAlternate(GameTestHelper h) {
        var l = h.getLevel();
        var host = (Phase8FlightScene) setup(h);
        var c = host.parents(l).getFirst();
        var female = Phase8Development.loadedHomeAdults(l, c).stream()
                .filter(a -> a.sex() == Sex.FEMALE).findFirst().orElseThrow();
        TermiteSandboxSession.get(l).prepareFlightWeather(l);
        long start = l.getGameTime();
        Side[] diverted = {null};
        AbstractAntEntity[] interrupted = new AbstractAntEntity[2];
        long[] challenged = {-1};
        h.onEachTick(() -> {
            long dt = l.getGameTime() - start;
            if (dt < 24700) return;
            if (diverted[0] == null) {
                h.assertTrue(dt <= 25200, "No first-window overlap at an occupied post: " + host.diagnostics(c.getId()));
                if (!host.diagnostics(c.getId()).contains("W=ready E=ready")) return;
                var side = female.getX() < c.getCenter().getX() ? Side.WEST : Side.EAST;
                var f = Phase8FlankTrial.flank(c.getCenter(), side);
                if (!female.onGround() || !female.blockPosition().equals(f.worker())) return;
                for (var a : c.population().realMembers(l)) if (a.onGround() && Phase8HomeRouteTests.onDuty(a)) {
                    if (a instanceof TermiteWorkerEntity && a.blockPosition().equals(f.worker())) interrupted[0] = a;
                    if (a instanceof TermiteSoldierEntity && a.blockPosition().equals(f.guard())) interrupted[1] = a;
                }
                if (interrupted[0] == null || interrupted[1] == null) {
                    interrupted[0] = interrupted[1] = null;
                    return;
                }
                challenged[0] = dt;
                diverted[0] = side;
                SavannaMod.LOGGER.info("[p8-interrupt] dt={} side={} female={}:{} worker={}:{} guard={}:{} {}",
                        dt, side, female.getUUID(), female.position(), interrupted[0].getUUID(), interrupted[0].runningGoals(),
                        interrupted[1].getUUID(), interrupted[1].runningGoals(), host.diagnostics(c.getId()));
                for (var a : interrupted) a.orderToFight(f.guard(), start + 27001);
                return;
            }
            if (dt <= challenged[0] + 1) return;
            for (var a : interrupted) h.assertTrue(!a.isAlive() || a.getFightSpot() == null || !Phase8HomeRouteTests.onDuty(a),
                    "A competing order was overridden by the outlet");
            var seen = host.getLaunch(female.getUUID());
            h.assertTrue(dt <= 27000, "No alternate before dusk ended: " + host.diagnostics(c.getId()));
            if (seen == null) return;
            h.assertTrue(seen.side() != diverted[0] && !seen.worker().equals(interrupted[0].getUUID())
                            && !seen.guard().equals(interrupted[1].getUUID()) && seen.departedAt() - start >= 25201
                            && Phase8Development.departureFor(l, c.getId(), female.getUUID()) != null,
                    "Unstaffed side departed despite the competing orders: " + seen);
            SavannaMod.LOGGER.info("[p8-interrupt] dt={} diverted={} handoff={} {}", dt, diverted[0], seen,
                    host.diagnostics(c.getId()));
            h.succeed();
        });
    }

    /** Hold both openings under foreign covers during window one. Only one becomes usable before dusk two. */
    @GameTest(template = "arena", batch = "p8_flank_retry", timeoutTicks = 51600, skyAccess = true)
    public static void phase8LateDuskUsesOnlyClearGuardedExit(GameTestHelper h) {
        var l = h.getLevel();
        var host = (Phase8FlightScene) setup(h);
        var c = host.parents(l).getFirst();
        var session = TermiteSandboxSession.get(l);
        session.prepareFlightWeather(l);
        UUID female = Phase8Development.loadedHomeAdults(l, c).stream().filter(a -> a.sex() == Sex.FEMALE)
                .findFirst().orElseThrow().getUUID();
        var west = Phase8FlankTrial.flank(c.getCenter(), Side.WEST).plug().above();
        var east = Phase8FlankTrial.flank(c.getCenter(), Side.EAST).plug().above();
        long start = l.getGameTime();
        h.runAfterDelay(23980, () -> {
            for (var lid : java.util.List.of(west, east)) {
                h.assertTrue(l.isEmptyBlock(lid) && l.setBlockAndUpdate(lid, Blocks.EMERALD_BLOCK.defaultBlockState()),
                        "Could not place foreign cover");
            }
        });
        h.runAfterDelay(48000, () -> {
            h.assertTrue(l.getBlockState(east).is(Blocks.EMERALD_BLOCK) && l.setBlockAndUpdate(east, Blocks.AIR.defaultBlockState()),
                    "Fixture could not remove its own east cover");
            Phase8LaunchObservationTests.stock(l, c);
        });
        h.onEachTick(() -> {
            long dt = l.getGameTime() - start;
            if (dt < 24001) return;
            h.assertTrue(l.getBlockState(west).is(Blocks.EMERALD_BLOCK), "Foreign cover changed");
            if (dt < 49201) {
                h.assertTrue(Phase8Development.issuedDepartureMembers(l, c, host.id()).isEmpty(), "Premature departure");
                return;
            }
            var row = Phase8Development.departureFor(l, c.getId(), female);
            if (row == null) return;
            var seen = host.getLaunch(female);
            var clock = Phase8Development.flightClock(l, c, host.id(), new Phase8FlightClock.LaunchGates(true, true, true, false));
            h.assertTrue(clock.windows() == 2 && seen != null && seen.side() == Side.EAST && row.progress().course().outlet().equals(east)
                            && seen.departedAt() >= start + 49201 && seen.departedAt() < start + 51001
                            && !seen.worker().equals(seen.guard()) && seen.source() == null,
                    "Expected real, staffed east handoff in the unspent second window");
            SavannaMod.LOGGER.info("[p8-late-test] dt={} female={} clock={} diagnost={}", dt, seen, clock, host.diagnostics(c.getId()));
            h.succeed();
        });
    }
}

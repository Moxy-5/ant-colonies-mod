package com.antcolonies.savanna.sandbox;

import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.LineageBrood.Sex;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.colony.Phase8DepartureAuthority;
import com.antcolonies.savanna.colony.Phase8DepartureHistoryTests;
import com.antcolonies.savanna.colony.Phase8Development;
import com.antcolonies.savanna.colony.Phase8FlankTrial;
import com.antcolonies.savanna.colony.Phase8FlightClock.LaunchGates;
import com.antcolonies.savanna.colony.Phase8FlightMotion;
import com.antcolonies.savanna.colony.Phase8FlightProgress;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Synthetic exits 1..32; 33 is a real registered HOME at a deliberately opened, staged aperture.
 * The crew/readiness booleans are supplied here. Not a crew, pathfinding, meal, or free-flight gate. */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public final class Phase8PressureAdmissionTests {
    private Phase8PressureAdmissionTests() {}

    @GameTest(template = "arena", batch = "p8_admission_33", skyAccess = true, timeoutTicks = 26500)
    public static void phase8RealOwnerAtExitThirtyThree(GameTestHelper h) {
        var level = h.getLevel();
        var session = TermiteSandboxSession.get(level);
        var scene = session.startLineage(level, h.absolutePos(new BlockPos(32, 30, 24)),
                TermiteSandboxSession.Kind.LINEAGE_FLIGHT);
        var original = session.lineageColony(level, false);
        for (int x = scene.min().getX() >> 4; x <= scene.max().getX() >> 4; ++x)
            for (int z = scene.min().getZ() >> 4; z <= scene.max().getZ() >> 4; ++z) level.setChunkForced(x, z, true);
        h.runAtTickTime(25442, () -> {
            var host = session.activeFlight();
            long now = level.getGameTime();
            var f = session.save(new CompoundTag(), level.registryAccess()).getCompound("flight");
            var sky = new Phase8SceneWeather(f.getLong("beganAt"), f.getLong("skyBase"));
            var center = original.getCenter();
            var source = original.nest().getGardenCells(level).getFirst();
            var raw = Phase8DepartureHistoryTests.pressureSchedule(new CompoundTag(), original.getId(), host.id(),
                    center, source, 31, now - 16, sky.beganAt(), t -> sky.at(t).sky(), t -> sky.at(t).raining());
            var full = Phase8DepartureHistoryTests.pressureSchedule(raw, original.getId(), host.id(), center, source,
                    32, now - 8, sky.beganAt(), t -> sky.at(t).sky(), t -> sky.at(t).raining());
            var snapshot = original.save();
            var dev = development(snapshot);
            h.assertTrue(dev.getList("home", Tag.TAG_COMPOUND).isEmpty()
                    && Phase8Development.issuedDepartureMembers(level, original, host.id()).isEmpty(),
                    "Refuse to overwrite actual prior members");
            dev.putInt("format", 3);
            dev.putLong("clock", now);
            dev.put("departures", full);
            var parent = Colony.load(snapshot);
            ColonyManager.get(level).replaceForTests(parent);
            session.prepareFlightWeather(level);
            var side = Phase8FlankTrial.Side.EAST;
            var flank = Phase8FlankTrial.flank(center, side);
            h.assertTrue((host.outletOpen(level, parent, side) || host.writeOutlet(level, parent, side, true))
                    && host.outletOpen(level, parent, side), "No exact controlled aperture");
            var id = Phase8DepartureHistoryTests.member(33);
            var body = Phase8Development.seedHomeAdultForTests(level, parent, id, Sex.FEMALE, flank.worker());
            h.assertTrue(body != null && Phase8Development.ownsBody(level, body), "Fresh female was not registered HOME");
            h.runAfterDelay(3, () -> {
                long at = level.getGameTime();
                var permit = Phase8DepartureAuthority.authorize(level, parent, body, null).orElseThrow();
                var ready = new LaunchGates(true, true, true, false);
                var weather = host.weather(level, parent);
                h.assertTrue(Phase8Development.observeFlightClock(level, parent, host.id(), weather.skyTime(), weather.raining()),
                        "No fresh private weather");
                var clock = Phase8Development.flightClock(level, parent, host.id(), ready);
                var route = Phase8FlightMotion.inspectPlan(level, body, center, flank.plug().above(), clock.spell(), host.bounds());
                h.assertTrue(clock.mayDepart() && route.course() != null && host.outletOpen(level, parent, side),
                        "No positive clearance at controlled aperture: " + route.reason() + " " + body.position() + " " + clock);
                var progress = Phase8FlightProgress.departure(id, parent.getId(), Sex.FEMALE, permit.key().generation(),
                        clock.spell(), at, route.course(), null);
                var before = development(parent.save());
                var alarm = new LaunchGates(true, true, true, true);
                h.assertTrue(!Phase8Development.commitDeparture(level, parent, body, host.id(), permit, progress, alarm)
                        && before.equals(development(parent.save())) && Phase8Development.ownsBody(level, body),
                        "A veto spent the HOME or compacted history");
                h.assertTrue(Phase8Development.commitDeparture(level, parent, body, host.id(), permit, progress, ready)
                        && !Phase8Development.commitDeparture(level, parent, body, host.id(), permit, progress, ready)
                        && Phase8Development.departedBody(level, body).progress().equals(progress)
                        && !Phase8Development.ownsBody(level, body)
                        && Phase8Development.issuedDepartureMembers(level, parent, host.id()).size() == 33
                        && Phase8Development.departures(level, parent, host.id()).size() == 1
                        && Phase8Development.departureCapacity(level, parent, host.id()) == 31,
                        "New physical owner did not transfer exactly once");
                double y = body.getY();
                h.runAfterDelay(15, () -> {
                    h.assertTrue(body.isAlive() && body.getY() > y + 1 && Phase8Development.departedBody(level, body) != null
                            && Phase8Development.departureFor(level, parent.getId(), Phase8DepartureHistoryTests.member(1)).diedAt() >= 0
                            && Phase8Development.departureFor(level, parent.getId(), Phase8DepartureHistoryTests.member(2)).withdrawnAt() >= 0,
                            "No post-commit ascent, or old death/withdrawal lost");
                    SavannaMod.LOGGER.info("[p8-pressure-live] synthetic=32 controlled gates/stand; registered={} "
                            + "actualPermit={} transfer={} rise={} oldestDeath=true maleWithdrawal=true", id, permit.key(),
                            progress.departedAt(), body.getY() - y);
                    h.succeed();
                });
            });
        });
    }

    private static CompoundTag development(CompoundTag snapshot) {
        return snapshot.getCompound("foodCycleTrial").getCompound("lineageDevelopment");
    }
}

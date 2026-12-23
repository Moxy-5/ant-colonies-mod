package com.antcolonies.savanna.sandbox;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.colony.Phase8Development;
import com.antcolonies.savanna.colony.Phase8FlightClock;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public final class Phase8DepartureGraftTests {
    @GameTest(template = "arena", batch = "p8_graft_scope", timeoutTicks = 160, skyAccess = true)
    public static void phase8DepartureGraftCannotStainEightA(GameTestHelper h) {
        var level = h.getLevel();
        var session = TermiteSandboxSession.get(level);
        var scene = session.startLineage(level, h.absolutePos(new BlockPos(32, 30, 24)), TermiteSandboxSession.Kind.LINEAGE);
        var colony = session.lineageColony(level, false);
        h.assertTrue(colony != null && colony.royalLineage().isPresent(), "expected actual owned 8A scene");
        h.assertTrue(session.prepareRetainedPair(level, false).contains("Controlled route"), "expected real retained siblings");
        var before = Phase8Development.issuedHomeMembers(level, colony);
        var gate = new Phase8FlightClock.LaunchGates(true, true, true, false);
        h.assertTrue(before != null && before.size() == 2
                        && !Phase8Development.observeFlightClock(level, colony, scene.colonyId(), 12000, false)
                        && Phase8Development.flightClock(level, colony, scene.colonyId(), gate) == null
                        && Phase8Development.departures(level, colony, scene.colonyId()).isEmpty()
                        && Phase8Development.issuedDepartureMembers(level, colony, scene.colonyId()) == null,
                "8A received weather or departure authority");
        var saved = colony.save().getCompound("foodCycleTrial").getCompound("lineageDevelopment");
        h.assertTrue(saved.getInt("format") == 2 && !saved.contains("departures")
                        && before.equals(Phase8Development.issuedHomeMembers(level, colony)),
                "wrong scope mutated save or member ownership");
        h.succeed();
    }
}

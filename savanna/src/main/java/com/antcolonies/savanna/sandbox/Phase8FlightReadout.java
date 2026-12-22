package com.antcolonies.savanna.sandbox;

import java.util.EnumMap;
import java.util.List;
import java.util.UUID;

import com.antcolonies.colony.Caste;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.LineageBrood.Sex;
import com.antcolonies.savanna.colony.Phase8Development;
import com.antcolonies.savanna.colony.Phase8FlightClock;
import com.antcolonies.savanna.entity.TermiteAlateEntity;

import net.minecraft.server.level.ServerLevel;

/** On demand only. Never sample the sky into the clock, acquire a route, transition an owner or load a chunk. */
final class Phase8FlightReadout {
    private Phase8FlightReadout() {}

    private static final class Count {
        int home, issued, flying, shed, unknown, ended;
    }

    static String describe(ServerLevel level, Phase8FlightScene host, List<UUID> owners) {
        var out = new StringBuilder();
        // Do not sample or reserve terrain in a readout. Show what the journal establishes,
        // not an assumption that a second claim must be reachable or a missing mate is dead.
        var claims = host.plots();
        long first = Long.MAX_VALUE;
        int unreserved = 0;
        for (var link : host.pairs()) if (claims.stream().noneMatch(p -> p.pair().equals(link.id()))) {
            unreserved++;
            first = Math.min(first, link.pairedAt());
        }
        if (unreserved > 0) {
            out.append("; links without a plot ").append(unreserved).append(", oldest since tick ").append(first);
            if (claims.stream().anyMatch(p -> p.plot() == 1 && "BOUND".equals(p.stage())))
                out.append(" (the center daughter can exclude both neighboring sites)");
        }
        for (int i = 0; i < owners.size(); ++i) {
            var id = owners.get(i);
            out.append(i == 0 ? "\nFirst: " : "\nSecond: ");
            var parent = ColonyManager.get(level).getColony(id);
            var issued = parent == null ? null : Phase8Development.issuedDepartureMembers(level, parent, host.id());
            if (issued == null) {
                out.append("ledger unavailable; no progress assumed");
                continue;
            }
            if (!host.controlled())
                out.append("workers ").append(parent.getCount(Caste.WORKER)).append('/')
                        .append(Phase8Development.WORKER_THRESHOLD).append(" required for reproduction; ");
            var counts = new EnumMap<Sex, Count>(Sex.class);
            for (var sex : Sex.values()) counts.put(sex, new Count());
            for (var body : Phase8Development.loadedHomeAdults(level, parent)) counts.get(body.sex()).home++;
            for (var sex : issued.values()) counts.get(sex).issued++;
            // Only the bounded active slots require entity lookups. History is not a count of current bodies.
            for (var row : Phase8Development.departures(level, parent, host.id())) {
                var p = row.progress();
                var c = counts.get(p.sex());
                if (!(level.getEntity(p.member()) instanceof TermiteAlateEntity body) || !body.isAlive()
                        || Phase8Development.departedBody(level, body) != row) c.unknown++;
                else if (row.airborne()) c.flying++;
                else c.shed++;
            }
            for (var c : counts.values()) c.ended = c.issued - c.flying - c.shed - c.unknown;
            var f = counts.get(Sex.FEMALE);
            var m = counts.get(Sex.MALE);
            out.append("loaded HOME F/M ").append(f.home).append('/').append(m.home)
                    .append(", issued F/M ").append(f.issued).append('/').append(m.issued)
                    .append(", flying ").append(f.flying).append('/').append(m.flying)
                    .append(", shed ").append(f.shed).append('/').append(m.shed)
                    .append(", unresolved active ").append(f.unknown + m.unknown)
                    .append(", inactive receipts ").append(f.ended + m.ended);
            var room = Phase8Development.departureCapacity(level, parent, host.id());
            var history = Phase8Development.remainingHomeHistory(level, parent);
            out.append("; free departure slots ").append(room < 0 ? "unknown" : Integer.toString(room))
                    .append(", HOME history left ").append(history < 0 ? "unknown" : Integer.toString(history));
            if (room == 0 || history == 0) out.append(" (limit reached; keep this save, try a fresh sandbox)");
            var weather = Phase8Development.flightClock(level, parent, host.id(),
                    new Phase8FlightClock.LaunchGates(false, false, false, true));
            if (weather != null && weather.spell() >= 0) {
                out.append("; clear dusks used ").append(weather.windows()).append('/').append(Phase8FlightClock.MAX_WINDOWS);
                if (weather.firstDeparture() >= 0) out.append(", burst spent at tick ").append(weather.firstDeparture());
            }
            out.append("; ").append(host.diagnostics(id));
        }
        return out.toString();
    }
}

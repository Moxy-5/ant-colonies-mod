package com.antcolonies.savanna.watch;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import net.minecraft.world.entity.Mob;

/**
 * Who hunted and killed what in a wildlife count ({@link WildSoak}), as one table at its end. Hunts begun and given up are
 * the hunters' own words ({@link WildTally}); kills are taken from the deaths, whoever says what; a hunt without one has failed.
 * It asks nothing of the
 * hunters' classes, so their hunts can be rebuilt under it.
 */
final class WildHunts {
    static final Set<String> HUNTERS = Set.of("lion", "lioness", "lion_cub", "cheetah", "spotted_hyena");
    private static final Set<String> LIONS = Set.of("lion", "lioness", "lion_cub");
    private static final List<String> PREY = List.of("buffalo", "impala", "gemsbok", "warthog", "scrub_hare");

    /** A row of the table: a hunter, and for the lions what they hunt. */
    private enum Row {
        LION_BUFFALO("lions on buffalo", LIONS), LION_IMPALA("lions on impala", LIONS), LION_OTHER("lions on others", LIONS),
        CHEETAH("cheetah", Set.of("cheetah")), HYENA("hyenas", Set.of("spotted_hyena"));

        private final String words;
        private final Set<String> who;
        private int begun, kills;
        private final Map<String, Integer> why = new TreeMap<>(), killed = new TreeMap<>();

        Row(String words, Set<String> who) {
            this.words = words;
            this.who = who;
        }
    }

    private static final Map<String, Integer> LOST = new TreeMap<>();
    private static Map<String, Integer> atStart = Map.of();
    /** When a kind last said this (a clan's hunt ends for each of them in the same tick: one hunt). */
    private static final Map<String, Long> SAID = new HashMap<>();

    private WildHunts() {
    }

    static void start(List<Mob> animals) {
        atStart = numbers(animals);
    }

    private static Map<String, Integer> numbers(List<Mob> animals) {
        Map<String, Integer> n = new TreeMap<>();
        animals.forEach(m -> n.merge(WildTally.name(m), 1, Integer::sum));
        return n;
    }

    /** What a hunter says of its hunt ({@link WildTally} has the words); whether it is counted. */
    static boolean told(String hunter, String what, long now) {
        boolean begun = what.contains("begun"), failed = what.contains("gives up") || what.contains("given up") || what.contains("got away") || what.contains("cut short")
                || what.contains("leaves the hunt");
        Row row = LIONS.contains(hunter) ? what.contains("ambush") || what.contains("impala") ? Row.LION_IMPALA : Row.LION_BUFFALO
                : hunter.equals("cheetah") ? Row.CHEETAH : hunter.equals("spotted_hyena") ? Row.HYENA : null;
        if (row == null || !begun && !failed) {
            return false;
        }
        Long before = SAID.put(hunter + what, now);
        if (failed && before != null && before == now) {
            return false;
        }
        if (begun) {
            row.begun++;
        } else {
            row.why.merge(what, 1, Integer::sum);
        }
        return true;
    }

    /** One of the counted animals is gone ({@code killer}: who killed it, or null). */
    static void gone(String who, String killer, String why) {
        if (HUNTERS.contains(who)) {
            LOST.merge(who + " " + why, 1, Integer::sum);
        } else if (killer != null && PREY.contains(who)) {
            Row row = LIONS.contains(killer) ? who.equals("buffalo") ? Row.LION_BUFFALO : who.equals("impala") ? Row.LION_IMPALA : Row.LION_OTHER
                    : killer.equals("cheetah") ? Row.CHEETAH : killer.equals("spotted_hyena") ? Row.HYENA : null;
            if (row != null) {
                row.kills++;
                row.killed.merge(who, 1, Integer::sum);
            }
        }
    }

    /** The table: a row for each hunter that lives there (its columns are the ones of {@code tools/wild_soak.sh}'s heading). */
    static String table(String land, double days, int asked, int side, List<Mob> animals) {
        Map<String, Integer> now = numbers(animals);
        StringBuilder rows = new StringBuilder(), more = new StringBuilder();
        for (Row r : Row.values()) {
            int then = sum(atStart, r.who), left = sum(now, r.who);
            long out = animals.stream().filter(m -> r.who.contains(WildTally.name(m)) && !WildSoak.live(m)).count();
            if (r.begun + r.kills == 0 && (then + left == 0 || r == Row.LION_OTHER)) {
                continue;
            }
            rows.append(String.format(Locale.ROOT, "  %-15s %-17s %5d %7.2f %9d %6d %7.2f   %d -> %d%s%n", land, r.words, r.begun, perDay(r.begun, days), Math.max(0, r.begun - r.kills),
                    r.kills, perDay(r.kills, days), then, left, out == 0 ? "" : " (" + out + " of them out of the live land, standing still)"));
            if (!r.killed.isEmpty()) {
                more.append("    ").append(r.words).append(" killed: ").append(r.killed).append(System.lineSeparator());
            }
            if (!r.why.isEmpty()) {
                more.append("    ").append(r.words).append(" gave up (each one that says so): ").append(r.why).append(System.lineSeparator());
            }
        }
        StringBuilder prey = new StringBuilder("    prey, start -> end:");
        for (String p : PREY) {
            int then = atStart.getOrDefault(p, 0), left = now.getOrDefault(p, 0);
            if (then + left > 0) {
                prey.append(String.format(Locale.ROOT, " %s %d -> %d,", p, then, left));
            }
        }
        return rows + prey.toString() + System.lineSeparator() + more
                + "    hunters lost: " + (LOST.isEmpty() ? "none" : LOST) + System.lineSeparator()
                + String.format(Locale.ROOT, "    %s: %.2f of %d game days run, live land %d blocks a side%n", land, days, asked, side);
    }

    private static int sum(Map<String, Integer> n, Set<String> who) {
        return who.stream().mapToInt(w -> n.getOrDefault(w, 0)).sum();
    }

    private static double perDay(int n, double days) {
        return days <= 0.0 ? 0.0 : n / days;
    }
}

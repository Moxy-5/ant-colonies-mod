package com.antcolonies.savanna.watch;

import java.util.Map;
import java.util.TreeMap;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;

/**
 * What the hunters tried, counted for the wildlife count ({@link WildSoak}): a hunter says here that a hunt began or why it
 * ended. Does nothing in a normal game. (Kills are not said here: the count takes them from the deaths themselves.)
 * <p>
 * The words matter, the summary reads them ({@link WildHunts#told}): a hunt that starts says "begun"; one that fails "gives
 * up", "given up", "got away" or "cut short", one of a pride out of it "leaves the hunt"; a lion's on impala says "ambush" or "impala", any other of hers is on buffalo.
 */
public final class WildTally {
    static final boolean ON = WildSoak.DAYS > 0;
    /** "lioness | hunt begun": how often. */
    static final Map<String, Integer> COUNTS = new TreeMap<>();

    private WildTally() {
    }

    public static void note(Entity hunter, String what) {
        if (ON && !hunter.level().isClientSide && WildSoak.running()) {
            if (tell(hunter, what)) {
                WildSoak.note((net.minecraft.server.level.ServerLevel) hunter.level(), "* " + name(hunter) + ": " + what);
            }
        }
    }

    /** The same, with a line of its own in the count's list of events: what is different each time (how long, how far). */
    public static void note(Entity hunter, String what, String about) {
        if (ON && !hunter.level().isClientSide && WildSoak.running()) {
            tell(hunter, what);
            WildSoak.note((net.minecraft.server.level.ServerLevel) hunter.level(), "* " + name(hunter) + ": " + what + ": " + about);
        }
    }

    /** Counts it; whether it is a hunt's start or end that the summary counts. */
    private static boolean tell(Entity hunter, String what) {
        add(name(hunter) + " | " + what, 1);
        return WildHunts.told(name(hunter), what, hunter.level().getGameTime());
    }

    static void add(String key, int n) {
        COUNTS.merge(key, n, Integer::sum);
    }

    static String name(Entity e) {
        return BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath();
    }
}

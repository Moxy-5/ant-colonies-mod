package com.antcolonies.savanna.block.hive;

/**
 * The wall bees' wings, drawn hard-edged (cut out, the default) or see-through in the chunk's sorted layer: the user picks
 * by eye (the bees' plan, stage 1; {@code docs/research/bee-cost.md}). Set by {@code /antcolonies hive wings}; read by
 * the client's wall ({@code client/bee/HiveWallModel}), which draws the chunks again when it changes. A look-picking
 * switch, in one game (single player, where the command's server and the picture share the game); taken out once the
 * user has picked.
 */
public final class HiveLooks {
    private static volatile boolean seeThroughWings;
    private static volatile int changes;

    private HiveLooks() {
    }

    public static boolean seeThroughWings() {
        return seeThroughWings;
    }

    public static void seeThroughWings(boolean on) {
        seeThroughWings = on;
        changes++;
    }

    /** How many times the look was changed (the client draws the chunks again when this moves on). */
    public static int changes() {
        return changes;
    }
}

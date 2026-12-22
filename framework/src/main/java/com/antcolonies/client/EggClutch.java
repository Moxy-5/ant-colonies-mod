package com.antcolonies.client;

/** A visual arrangement in shell lengths. Each occupied slot represents one live egg. */
final class EggClutch {
    record Slot(double x, double y, double z, float yaw) {}

    static Slot slot(int count, int index) {
        if (count < 1 || count > 4 || index < 0 || index >= count) throw new IllegalArgumentException();
        if (count == 1) return new Slot(0, .25, 0, 0);
        int base = count == 4 ? 3 : 2;
        if (index == base) return new Slot(.02, .75, 0, 90);
        double row = index - (base - 1) * .5;
        return new Slot(index % 2 == 0 ? -.07 : .08, .25, row * .545, (float) (row * 4));
    }

    // Brief, independently phased movements during the last ten seconds of incubation.
    static float twitch(long now, float partial, long due, int seed) {
        long left = due - now;
        if (due < 0 || left > 200 || left <= 0) return 0;
        double phase = (Math.floorMod(now + seed, 53) + partial) / 12.0;
        if (phase >= 1) return 0;
        return (float) (4 * Math.sin(phase * Math.PI * 2) * Math.sin(phase * Math.PI));
    }
}

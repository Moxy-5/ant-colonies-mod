package com.antcolonies.entity.body;

import net.minecraft.world.level.BlockGetter;

/**
 * The body only, one per animal on each screen: a long animal's body kept on its {@link SnakeRail} tick by tick
 * (2026-12-02, {@code docs/plans/python-rail.md}). The animal's tick gives it where the head's box is, its gait and its
 * route's next points; the model asks for the joints at any moment between two ticks. It lays the line anew when the
 * animal is first seen, changes size at once by over a tenth (growing up keeps it), or its head
 * jumps (a teleport); a body gathered by a clip (a coil) is laid out straight behind its head again ({@link #restart}). Species-neutral.
 */
public final class RailedSnake {
    private final SnakeRail.Body body;
    private final SnakeRail.Rules rules = new SnakeRail.Rules();
    /** Nose to tail tip (blocks at size 1). */
    private final double length;
    private final BlockColumns columns = new BlockColumns(null);
    private SnakeRail rail;
    private double[] now, before;
    private final double[] guess = new double[3 * 128];
    private boolean fresh = true, straight;
    private double lastX, lastY, lastZ;
    /** Lying still, it looks every so many ticks whether the ground under it is still the same; how long it has lain still. */
    private static final int LOOK_AGAIN = 20;
    private int still;
    /** A change of size at once by more than this share is no growing up (a command, another animal's size): laid anew. */
    private static final double REGROWN = 0.1;
    /** What the rails cost on this screen, all animals together (for the film's checks): ticks worked and their time. */
    private static long spentTicks, spentNanos, worstNanos;

    /** The rails' cost so far: the mean and the worst tick (microseconds), and how many ticks. */
    public static String cost() {
        return spentTicks == 0 ? "" : String.format(java.util.Locale.ROOT, "%.0f mean, %.0f worst, %d ticks", spentNanos / 1000.0 / spentTicks,
                worstNanos / 1000.0, spentTicks);
    }

    /** @param floatUnder in water the belly lies this far under the surface (blocks at size 1) */
    public RailedSnake(SnakeRail.Body body, double floatUnder) {
        this.body = body;
        this.length = (body.jz()[body.joints() - 1] - body.jz()[0]) / 16.0;
        rules.floatUnder = floatUnder;
        now = new double[body.joints() * 4];
        before = new double[body.joints() * 4];
    }

    /** The rules' numbers (to change before the first tick). */
    public SnakeRail.Rules rules() {
        return rules;
    }

    /** At its next tick the line is laid anew, straight behind the head (a clip gathered the body and laid it out so). */
    public void restart() {
        fresh = true;
        straight = true;
    }

    /**
     * One tick: the head's box is here now.
     *
     * @param yaw      its heading (Minecraft's yaw, degrees)
     * @param scale    its drawn size
     * @param gait     the gait it lays its wave in now
     * @param lying    the wave a body lies in that has not crawled yet (first seen)
     * @param nodes    its route's next points, x and z each ({@code count} of them; 0: none)
     * @param reach    how far on its route its move control steers for (blocks)
     * @param walked   how far it goes a tick (blocks)
     * @param lastTurn the most it turns a tick on its route's last stretch (degrees)
     */
    public void tick(BlockGetter level, double hx, double hy, double hz, float yaw, double scale, SnakeRail.Gait gait, SnakeRail.Gait lying,
            double[] nodes, int count, double reach, double walked, float lastTurn) {
        long began = System.nanoTime();
        if (rail == null || Math.abs(rules.scale - scale) > REGROWN * rules.scale) {
            rules.scale = scale;
            rail = new SnakeRail(columns, body, rules);
            fresh = true;
        } else if (Math.abs(rules.scale - scale) > 1.0E-3) {
            rail.grown(scale);                               // (laid anew at every step of its growth, its body jumped: R21-48)
        }
        columns.around(level, hy);
        double far = 2.0 * Math.max(1.0, scale);
        boolean jumped = !fresh && (hx - lastX) * (hx - lastX) + (hy - lastY) * (hy - lastY) + (hz - lastZ) * (hz - lastZ) > far * far;
        boolean anew = fresh || jumped;
        if (anew) {
            double r = Math.toRadians(yaw);
            rail.start(hx, hy, hz, -Math.sin(r), Math.cos(r), length * scale + 1.0, straight ? null : lying);
            fresh = false;
            straight = false;
        }
        if (anew || hx != lastX || hy != lastY || hz != lastZ) {
            still = 0;
        } else if (++still % LOOK_AGAIN == 0) {
            rail.lookAgain();
        }
        lastX = hx;
        lastY = hy;
        lastZ = hz;
        int guessed = SnakeWay.guess(columns, hx, hy, hz, yaw, nodes, count, reach, walked, lastTurn,
                rules.ahead * Math.max(1.0, scale) + 1.0, body.nosePx() / 16.0 * scale, rules.floatUnder * scale, guess);
        rail.update(hx, hy, hz, gait, guess, guessed);
        rail.trim(length * scale + 6.0);
        double[] swap = before;
        before = now;
        now = swap;
        rail.joints(now);
        if (anew) {
            System.arraycopy(now, 0, before, 0, now.length);
        }
        long took = System.nanoTime() - began;
        spentTicks++;
        spentNanos += took;
        worstNanos = Math.max(worstNanos, took);
    }

    /** Whether it has been ticked (its joints mean something). */
    public boolean ready() {
        return rail != null && !fresh;
    }

    public int joints() {
        return body.joints();
    }

    /**
     * Its joints between its last two ticks ({@code partial} 0 to 1), from the nose back: x, y, z each, less the place
     * given (the animal's drawn place, so the numbers stay small), then from {@code 3 * joints} how flat each is pressed.
     */
    public double[] joints(float partial, double ox, double oy, double oz, double[] out) {
        int n = body.joints();
        for (int i = 0; i < n; i++) {
            out[3 * i] = before[3 * i] + (now[3 * i] - before[3 * i]) * partial - ox;
            out[3 * i + 1] = before[3 * i + 1] + (now[3 * i + 1] - before[3 * i + 1]) * partial - oy;
            out[3 * i + 2] = before[3 * i + 2] + (now[3 * i + 2] - before[3 * i + 2]) * partial - oz;
            out[3 * n + i] = before[3 * n + i] + (now[3 * n + i] - before[3 * n + i]) * partial;
        }
        return out;
    }

    /** How far the head may swing to its left (true) or right before it would meet a block or an edge there (blocks). */
    public double roomAtHead(boolean left) {
        return rail == null || fresh ? 0.0 : rail.roomAtHead(left);
    }

    /** How many times the rope's sums did not settle (for the checks). */
    public int fallbacks() {
        return rail == null ? 0 : rail.fallbacks;
    }
}

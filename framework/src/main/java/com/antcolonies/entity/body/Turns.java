package com.antcolonies.entity.body;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.annotation.Nullable;

import com.google.gson.JsonObject;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animation.AnimationController;

/**
 * Turns that carry themselves (the Motion Studio phase 3, part C step 5, 2026-11-28; {@code docs/plans/motion-studio-phase3.md}).
 * The turning bench (step 4) measured every turn's planted feet sliding 20 to over 100 times the straight walk's: the move
 * control spun the body up to 20 degrees a tick over feet the walk clip had planted straight. A sharp turn is now a clip:
 * its gait walked round a curve (the motion kit's {@code TurnPath} and {@code TurnSteps}), each foot set down where it
 * will be needed and held there in the world, its heading a game tick in its "arc" note ({@link Clips#arc}).
 * <p>
 * The server starts a turn when the way ahead on the route lies {@link #from} degrees or more off the heading, and hands
 * the animal the clip's share of the turn tick by tick, at the gait's play rate, scaled to the turn it wants; its move
 * control pushes the box on along that heading as always, so the box goes round the clip's own curve (both by the
 * distance gone). Each screen draws the turn clip made to start nearest where its own drawn gait is ({@link Shown}): the
 * server cannot know a screen's stride, so a turn is made to be entered at several points of it. The clip ends on the
 * gait's first frame, so the gait goes on from its start.
 * <p>
 * Species-neutral: any animal whose body plan has a {@code turns} section. The plan's numbers: {@code from} (degrees),
 * per gait the angle its clips are made for and its clips each way with the share of the stride each starts at.
 */
public final class Turns {
    /** One turn clip and the share of its gait's stride (0 to 1) it is made to start at. */
    public record Entry(String clip, double phase) {
    }

    /** A gait's turns: the gait, the angle its clips turn (degrees), its clips each way. */
    public record Gait(String gait, double angle, List<Entry> left, List<Entry> right) {
        /** The clip to enter turning this way from this share of the gait's stride: the nearest start, round the loop. */
        public Entry nearest(boolean toLeft, double phase) {
            Entry best = null;
            double gap = Double.MAX_VALUE;
            for (Entry e : toLeft ? left : right) {
                double d = Math.abs(phase - e.phase()) % 1.0;
                d = Math.min(d, 1.0 - d);
                if (d < gap) {
                    gap = d;
                    best = e;
                }
            }
            return best;
        }

        /** The share of the stride a turn clip of this gait starts at, or -1 for a clip that is not one. */
        public double phaseOf(String clip) {
            for (List<Entry> side : List.of(left, right)) {
                for (Entry e : side) {
                    if (e.clip().equals(clip)) {
                        return e.phase();
                    }
                }
            }
            return -1.0;
        }
    }

    /**
     * How far a turn's clip goes while it turns (blocks at size 1, at its gait's speed {@code perTick} blocks a clip
     * tick): the clip's heading from its start to where it has turned all but a hundredth. The way ahead is judged that
     * far on (a corner at a walker's feet then reads as the turn it is; a stride on read 67 degrees of a 90 degree corner).
     */
    public static double turnsOver(float[] heading, double perTick) {
        float end = heading[heading.length - 1];
        for (int i = 0; i < heading.length; i++) {
            if (Math.abs(heading[i]) >= 0.99F * Math.abs(end)) {
                return i * perTick;
            }
        }
        return (heading.length - 1) * perTick;
    }

    /** A turn this sharp or sharper (degrees) is a move; gentler ones the move control steers. */
    private final double from;
    private final Map<String, Gait> byGait;

    private Turns(double from, Map<String, Gait> byGait) {
        this.from = from;
        this.byGait = Map.copyOf(byGait);
    }

    public double from() {
        return from;
    }

    /** The gait's turns, or null when it has none. */
    @Nullable
    public Gait of(String gait) {
        return byGait.get(gait);
    }

    /** The gait whose turn this clip is, or null. */
    @Nullable
    public Gait ofClip(String clip) {
        for (Gait g : byGait.values()) {
            if (g.phaseOf(clip) >= 0) {
                return g;
            }
        }
        return null;
    }

    /**
     * Reads a plan's turns, or null when it has no {@code turns} section: {@code from} (degrees) and each gait's
     * {@code angle} and its {@code left} and {@code right} clips, each with the share of the stride it starts at.
     */
    @Nullable
    static Turns read(JsonObject plan) {
        if (!plan.has("turns")) {
            return null;
        }
        JsonObject turns = plan.getAsJsonObject("turns");
        Map<String, Gait> gaits = new LinkedHashMap<>();
        for (String key : turns.keySet()) {
            if (key.equals("about") || key.equals("from")) {
                continue;
            }
            JsonObject g = turns.getAsJsonObject(key);
            gaits.put(key, new Gait(key, g.get("angle").getAsDouble(), entries(g, "left"), entries(g, "right")));
        }
        return new Turns(turns.get("from").getAsDouble(), gaits);
    }

    private static List<Entry> entries(JsonObject gait, String side) {
        List<Entry> out = new ArrayList<>();
        gait.getAsJsonObject(side).entrySet().forEach(e -> out.add(new Entry(e.getKey(), e.getValue().getAsDouble())));
        if (out.isEmpty()) {
            throw new IllegalStateException("a gait's turns need a clip each way");
        }
        return List.copyOf(out);
    }

    /**
     * How far off its heading the way ahead of a walker lies (degrees, + to its left; Minecraft's yaw goes down for a
     * left turn): toward the point of its route {@code reach} blocks on from where it stands, along the route from its next
     * point (so the grid's zigzags are smoothed, and a corner is seen as the turn it is). NaN: no route, or less than
     * {@code room} blocks of it left (a turn near the route's end would circle its last point). {@code heading}: the yaw
     * to measure from (its heading before this tick's steering).
     */
    public static double aheadOff(Mob mob, float heading, double reach, double room) {
        Path path = mob.getNavigation().getPath();
        if (path == null || path.isDone()) {
            return Double.NaN;
        }
        double x = mob.getX(), z = mob.getZ(), px = x, pz = z, left = reach, along = 0.0;
        double ax = Double.NaN, az = Double.NaN;
        for (int i = path.getNextNodeIndex(); i < path.getNodeCount(); i++) {
            Vec3 n = path.getEntityPosAtNode(mob, i);
            double d = Math.hypot(n.x - px, n.z - pz);
            if (Double.isNaN(ax) && d >= left) {
                ax = px + (n.x - px) * left / d;
                az = pz + (n.z - pz) * left / d;
            }
            left -= d;
            along += d;
            px = n.x;
            pz = n.z;
        }
        if (along < room) {
            return Double.NaN;
        }
        if (Double.isNaN(ax)) {
            ax = px;
            az = pz;
        }
        double dx = ax - x, dz = az - z;
        if (dx * dx + dz * dz < 1.0E-4) {
            return Double.NaN;
        }
        float want = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
        return -Mth.wrapDegrees(want - heading);
    }

    /**
     * A turn playing, worked out on the server (the heading is the server's; each screen draws its clip): where it set
     * off facing, the turn it wants (degrees, + left), its clip's heading a tick (the share of the clip's own turn), and
     * how far into its clip it is (clip ticks, from {@code -lead}: the screens' blend into the clip comes first).
     */
    public static final class Move {
        private final float startYaw;
        private final double angle;
        private final float[] heading;
        private final int length;
        private double ticks;
        private boolean wasTurned;

        /**
         * @param heading the clip's heading a tick (its arc note), turning the gait's angle
         * @param length  the clip's whole length (ticks): the turn is over once the clip has played out
         * @param lead    the ticks the screens blend into the clip, which the heading waits for
         */
        public Move(float startYaw, double angle, float[] heading, int length, int lead) {
            this.startYaw = startYaw;
            this.angle = angle;
            this.heading = heading;
            this.length = length;
            this.ticks = -lead;
        }

        /** Plays on by the gait's play rate (clip ticks this tick); its heading now (Minecraft's yaw). */
        public float step(double rate) {
            wasTurned = turned();
            ticks += rate;
            return yaw();
        }

        /** Whether its whole turn was handed this step (the route is then planned again from where the curve took it). */
        public boolean justTurned() {
            return turned() && !wasTurned;
        }

        /** Its heading now: where it set off facing, turned the share of its turn its clip has turned (yaw down = left). */
        public float yaw() {
            return startYaw - (float) (angle * share(ticks));
        }

        /** The share of the clip's own turn at that clip time (0 before it, 1 after). */
        double share(double t) {
            float end = heading[heading.length - 1];
            if (t <= 0.0 || end == 0.0F) {
                return 0.0;
            }
            if (t >= heading.length - 1) {
                return 1.0;
            }
            int k = (int) t;
            double f = t - k;
            return (heading[k] + (heading[k + 1] - heading[k]) * f) / end;
        }

        /** Whether its whole turn has been handed (the clip may still walk on straight to its end). */
        public boolean turned() {
            return ticks >= heading.length - 1;
        }

        /** Whether its clip has played out (a new turn waits for it: no turn starts in the last one's tail). */
        public boolean over() {
            return ticks >= length;
        }

        public boolean toLeft() {
            return angle > 0.0;
        }

        public double angle() {
            return angle;
        }

        public double ticks() {
            return ticks;
        }
    }

    /**
     * Drawing only: the turn clip a screen draws for the server's turn (one per animal, asked from its clip handler each
     * frame). A new turn (its number changed, not 0) enters the clip made to start nearest where the drawn gait will be
     * once the blend into it is over; it is drawn until it has played out (it ends on the gait's first frame), or the
     * server's number goes to 0 (the turn was left).
     */
    public static final class Shown {
        private int seen;
        @Nullable
        private String clip;
        private boolean ended;

        /**
         * The turn clip to draw now, or null (draw as without turns).
         *
         * @param number    the server's turn number (0: none)
         * @param toLeft    the way it turns
         * @param gait      the turns of the gait it is on
         * @param gaitTicks the gait clip's length (ticks)
         * @param rate      the gait's play speed now
         * @param blendIn   the ticks it blends into a turn clip
         */
        @Nullable
        public String clip(int number, boolean toLeft, Gait gait, Clips clips, AnimationController<?> player, int gaitTicks,
                double rate, int blendIn) {
            ended = false;
            if (number != seen) {
                seen = number;
                clip = null;
                if (number != 0) {
                    double phase = drawnPhase(gait, player, gaitTicks);
                    clip = gait.nearest(toLeft, Double.isNaN(phase) ? 0.0 : phase + blendIn * rate / gaitTicks).clip();
                }
                return clip;
            }
            if (clip != null && player instanceof SteadyController<?> steady && player.getCurrentAnimation() != null
                    && player.getCurrentAnimation().animation().name().equals(clip)
                    && player.getAnimationState() != AnimationController.State.TRANSITIONING
                    && steady.clipTicks() >= clips.ticks(clip) - 0.5) {
                clip = null;
                ended = true;
            }
            return clip;
        }

        /** Whether the turn clip played out this frame (the gait goes on from its start: no blend needed, its pose is the same). */
        public boolean ended() {
            return ended;
        }

        /** Where the drawn gait is in its stride (0 to 1): on the gait's clip, or on one of its turn clips; NaN on any other. */
        static double drawnPhase(Gait gait, AnimationController<?> player, int gaitTicks) {
            var playing = player.getCurrentAnimation();
            if (playing == null || !(player instanceof SteadyController<?> steady) || gaitTicks <= 0
                    || player.getAnimationState() == AnimationController.State.TRANSITIONING) {
                return Double.NaN;
            }
            String name = playing.animation().name();
            double start = name.equals(gait.gait()) ? 0.0 : gait.phaseOf(name);
            if (start < 0.0) {
                return Double.NaN;
            }
            double p = (start + steady.clipTicks() / gaitTicks) % 1.0;
            return p < 0.0 ? p + 1.0 : p;
        }
    }
}

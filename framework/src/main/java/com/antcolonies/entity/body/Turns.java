package com.antcolonies.entity.body;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

import javax.annotation.Nullable;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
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
 * The server starts a turn when its route bends {@link #from} degrees or more, the tick a turn started then would come
 * out on the route's way on ({@link #bendOf}: the corner's own turn, its curve fitted to the corner; the review's R12-90),
 * and hands the animal the clip's share of the turn tick by tick, at the gait's play rate, scaled to that turn; its move
 * control pushes the box on along that heading as always, so the box goes round the clip's own curve (both by the
 * distance gone). Each screen draws the turn clip made to start nearest where its own drawn gait is ({@link Shown}): the
 * server cannot know a screen's stride, so a turn is made to be entered at several points of it. The clip ends on the
 * gait's first frame, so the gait goes on from its start.
 * <p>
 * Gentler turns (part 3, 2026-11-28) are steered ({@link #steer}): a walker aims a curve at a point of its route a
 * little way on and walks it, never tighter than its turn clip turns ({@link #steerReach}), instead of the move control
 * pivoting it up to 20 degrees a tick over feet the walk clip planted straight; each screen draws the curve with the turn
 * clips' own bow on the pieces no leg hangs from ({@link Bow}, {@link Bowed}).
 * <p>
 * Species-neutral: any animal whose body plan has a {@code turns} section. The plan's numbers: {@code from} (degrees),
 * per gait the angle its clips are made for and its clips each way with the share of the stride each starts at, and
 * {@code bow} (how far along the curve each piece of the turn clips looks).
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

    /**
     * How far on its route a walker steers for (blocks at its size; NaN for a clip that does not turn): a curve aimed at a
     * point {@code chord} blocks away and {@code off} degrees off the heading turns 2 sin(off) / chord radians a block
     * walked (pure pursuit), so aimed this far on it is at its tightest, the point straight to one side, exactly as tight
     * as the turn clip ever turns (its heading's top change a tick over {@code perTick}, the blocks it goes a tick). One
     * number from the clip, nothing new to tune: a gentle bend is walked as a curve the gait's own turn would walk.
     */
    public static double steerReach(float[] heading, double perTick) {
        double most = topChange(heading);
        return most <= 0.0 || perTick <= 0.0 ? Double.NaN : 2.0 * perTick / Math.toRadians(most);
    }

    /** A turn clip's heading's top change a tick (degrees). */
    private static double topChange(float[] heading) {
        double most = 0.0;
        for (int i = 1; i < heading.length; i++) {
            most = Math.max(most, Math.abs(heading[i] - heading[i - 1]));
        }
        return most;
    }

    /**
     * The turn (degrees, + left) of a walker that has gone {@code walked} blocks this tick, steering for a point
     * {@code off} degrees off its heading (+ left) {@code chord} blocks away: the curve that reaches the point (2 sin(off)
     * / chord radians a block; a point behind, the tightest), never turned past the point's own way. NaN when that curve
     * is tighter than the turn clip turns (the point nearer than {@code reach} times sin(off): a route bending back within
     * the reach, or its end).
     */
    public static double steerTurn(double off, double chord, double reach, double walked) {
        double a = Math.abs(off);
        double sin = a >= 90.0 ? 1.0 : Math.sin(Math.toRadians(a));
        if (chord <= 0.0 || chord < reach * sin - 1.0E-9) {
            return Double.NaN;
        }
        double turn = Math.toDegrees(2.0 * sin / chord * Math.max(0.0, walked));
        return Math.copySign(Math.min(turn, a), off);
    }

    /** The tightest turn (degrees, + left) a walker steered for its route makes over {@code walked} blocks: its turn clip's. */
    public static double tightest(double off, double reach, double walked) {
        return Math.copySign(Math.min(Math.toDegrees(2.0 / reach * Math.max(0.0, walked)), Math.abs(off)), off);
    }

    /**
     * A walker's heading this tick steered for its route {@code reach} blocks on ({@link #steerReach}), from its heading
     * before this tick's steering, having gone {@code walked} blocks a tick; or null (no route, or the point at its feet:
     * the move control steers, as before). Where its route bends tighter than its turn clip turns, it turns as tight as
     * the clip does and swings a little wide (the point it aims at runs on along the route, so it catches up), but at its
     * route's end, where a swing wide would circle the last point, the move control turns it, as before. Minecraft's yaw
     * goes down for a left turn.
     */
    @Nullable
    public static Float steer(Mob mob, float before, double reach, double walked) {
        double[] p = ahead(mob, reach, 0.0);
        if (p == null) {
            return null;
        }
        double dx = p[0] - mob.getX(), dz = p[1] - mob.getZ();
        double chord = Math.sqrt(dx * dx + dz * dz);
        if (chord < 0.01) {
            return null;
        }
        double off = offOf(before, dx, dz);
        double turn = steerTurn(off, chord, reach, walked);
        if (Double.isNaN(turn)) {
            if (p[2] > 0.0) {
                return null;                            // (its route's end: the move control's, as before)
            }
            turn = tightest(off, reach, walked);
        }
        return before - (float) turn;
    }

    /** A turn this sharp or sharper (degrees) is a move; gentler ones are steered. */
    private final double from;
    private final Map<String, Gait> byGait;
    @Nullable
    private final Bow bow;

    private Turns(double from, Map<String, Gait> byGait, @Nullable Bow bow) {
        this.from = from;
        this.byGait = Map.copyOf(byGait);
        this.bow = bow;
    }

    public double from() {
        return from;
    }

    /** How the turn clips bow the body round their curve, or null when the plan does not say. */
    @Nullable
    public Bow bow() {
        return bow;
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
            if (key.equals("about") || key.equals("from") || key.equals("bow")) {
                continue;
            }
            JsonObject g = turns.getAsJsonObject(key);
            gaits.put(key, new Gait(key, g.get("angle").getAsDouble(), entries(g, "left"), entries(g, "right")));
        }
        return new Turns(turns.get("from").getAsDouble(), gaits, turns.has("bow") ? Bow.read(plan, turns.getAsJsonObject("bow")) : null);
    }

    private static List<Entry> entries(JsonObject gait, String side) {
        List<Entry> out = new ArrayList<>();
        gait.getAsJsonObject(side).entrySet().forEach(e -> out.add(new Entry(e.getKey(), e.getValue().getAsDouble())));
        if (out.isEmpty()) {
            throw new IllegalStateException("a gait's turns need a clip each way");
        }
        return List.copyOf(out);
    }

    /** How far off a heading (yaw) a way (dx, dz) lies: degrees, + to the left. */
    static double offOf(float heading, double dx, double dz) {
        float want = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
        return -Mth.wrapDegrees(want - heading);
    }

    // --- the route read from where the walker is (the review's R12-90 and R12-91, 2026-11-28) ---------------------------

    /** The stretch of route its way on is read over (blocks; my pick: two blocks smooth the block grid's one-block zigzags). */
    static final double LEG = 2.0;

    /**
     * Drops the points of a walker's route it has already passed (server, each tick it walks with turns), so its
     * steering, its turns and Minecraft's own follower all go on from where it is. Minecraft takes a point only once the
     * walker is within half its width of it, or within 2 blocks and past it by a corner rule that for a body over a block
     * wide measures the point half a block off, so a walker steered round a curve could pass a point by and be drawn
     * back round it (the review's R12-91: a loop round a point never reached). {@code look}: how far on (blocks of route)
     * a stretch may be to count.
     */
    public static void keepUp(Mob mob, double look) {
        Path path = mob.getNavigation().getPath();
        if (path == null || path.isDone()) {
            return;
        }
        int next = path.getNextNodeIndex();
        int lo = Math.max(0, next - 1);
        List<double[]> pts = new ArrayList<>();
        for (int i = lo; i < path.getNodeCount(); i++) {
            Vec3 n = path.getEntityPosAtNode(mob, i);
            pts.add(new double[] {n.x, n.z});
        }
        int at = keptUpTo(mob.getX(), mob.getZ(), pts.toArray(new double[0][]), next - lo, look) + lo;
        if (at != next) {
            path.setNextNodeIndex(at);
        }
    }

    /**
     * The point (its index in {@code pts}) a walker at (x, z) goes for next, from {@code next}: the end of the stretch of
     * route nearest it, among the stretch into {@code next} (from the point before; on a route's first point, the point
     * itself) and those after it as far as {@code look} blocks on. A point stays until a later stretch is nearer: a walker
     * cutting a corner leaves it once it is on the stretch after it, and the near leg of a hairpin stays nearer than the
     * far one.
     */
    static int keptUpTo(double x, double z, double[][] pts, int next, double look) {
        if (next < 0 || next >= pts.length - 1) {
            return next;
        }
        double best = next > 0 ? toStretch(x, z, pts[next - 1], pts[next]) : Math.hypot(x - pts[next][0], z - pts[next][1]);
        int at = next;
        double along = 0.0;
        for (int j = next + 1; j < pts.length && along <= look; j++) {
            along += Math.hypot(pts[j][0] - pts[j - 1][0], pts[j][1] - pts[j - 1][1]);
            double d = toStretch(x, z, pts[j - 1], pts[j]);
            if (d < best - 1.0E-6) {
                best = d;
                at = j;
            }
        }
        return at;
    }

    /** How far (x, z) lies from the stretch a to b. */
    static double toStretch(double x, double z, double[] a, double[] b) {
        double dx = b[0] - a[0], dz = b[1] - a[1], len = dx * dx + dz * dz;
        double u = len < 1.0E-12 ? 0.0 : Mth.clamp(((x - a[0]) * dx + (z - a[1]) * dz) / len, 0.0, 1.0);
        return Math.hypot(x - a[0] - u * dx, z - a[1] - u * dz);
    }

    /**
     * A walker's route as a line from where it stands: its place, then its route's points from the next on (x, z); null:
     * no route, or less than {@code room} blocks of it (a turn near the route's end would circle its last point).
     */
    @Nullable
    static double[][] routeFrom(Mob mob, double room) {
        Path path = mob.getNavigation().getPath();
        if (path == null || path.isDone()) {
            return null;
        }
        List<double[]> line = new ArrayList<>();
        line.add(new double[] {mob.getX(), mob.getZ()});
        for (int i = path.getNextNodeIndex(); i < path.getNodeCount(); i++) {
            Vec3 n = path.getEntityPosAtNode(mob, i);
            line.add(new double[] {n.x, n.z});
        }
        double[][] out = line.toArray(new double[0][]);
        return length(out) < room ? null : out;
    }

    /** A line's length (blocks). */
    static double length(double[][] line) {
        double along = 0.0;
        for (int i = 1; i < line.length; i++) {
            along += Math.hypot(line[i][0] - line[i - 1][0], line[i][1] - line[i - 1][1]);
        }
        return along;
    }

    /** The point (x, z) {@code s} blocks along a line, and 1 for its end (s past it), 0 for a point before it. */
    static double[] pointAt(double[][] line, double s) {
        double left = Math.max(0.0, s);
        for (int i = 1; i < line.length; i++) {
            double d = Math.hypot(line[i][0] - line[i - 1][0], line[i][1] - line[i - 1][1]);
            if (d >= left && d > 0.0) {
                return new double[] {line[i - 1][0] + (line[i][0] - line[i - 1][0]) * left / d,
                        line[i - 1][1] + (line[i][1] - line[i - 1][1]) * left / d, 0.0};
            }
            left -= d;
        }
        double[] last = line[line.length - 1];
        return new double[] {last[0], last[1], 1.0};
    }

    /** How far along a line (blocks) its nearest point to (x, z) lies. */
    static double along(double[][] line, double x, double z) {
        double best = Double.MAX_VALUE, at = 0.0, along = 0.0;
        for (int i = 1; i < line.length; i++) {
            double[] a = line[i - 1], b = line[i];
            double dx = b[0] - a[0], dz = b[1] - a[1], len = Math.sqrt(dx * dx + dz * dz);
            double u = len < 1.0E-9 ? 0.0 : Mth.clamp(((x - a[0]) * dx + (z - a[1]) * dz) / (len * len), 0.0, 1.0);
            double d = Math.hypot(x - a[0] - u * dx, z - a[1] - u * dz);
            if (d < best) {
                best = d;
                at = along + u * len;
            }
            along += len;
        }
        return at;
    }

    /**
     * The point (x, z) of a walker's route {@code reach} blocks on from where it stands, along the route from its next
     * point (so the grid's zigzags are smoothed, and a corner is seen as the turn it is; the route's end when less is
     * left), and 1 for the route's end, 0 for a point before it; or null: no route, or less than {@code room} blocks of
     * it left.
     */
    @Nullable
    static double[] ahead(Mob mob, double reach, double room) {
        double[][] line = routeFrom(mob, room);
        return line == null || line.length < 2 ? null : pointAt(line, reach);
    }

    /** A sharp bend read from a route: the turn it wants (degrees, + left), and whether a turn clip started now comes out on the route's way on. */
    public record Bend(double angle, boolean now) {
    }

    /**
     * A walker's route's bend ({@link #bendOf}), or null where there is no route or too little of it ({@code room}).
     *
     * @param heading its heading before this tick's steering (yaw)
     */
    @Nullable
    public static Bend bend(Mob mob, float heading, float[] clip, double perTick, int lead, double most, double room) {
        double[][] line = routeFrom(mob, room);
        return line == null || line.length < 2 ? null : bendOf(line, heading, clip, perTick, lead, most);
    }

    /**
     * The bend of a route a walker at its line's first point, facing {@code heading} (yaw), meets (the review's R12-90,
     * 2026-11-28): the turn it wants is the route's own way ({@link #LEG} blocks of it) where a turn clip started now
     * would come out, and the clip starts the tick its curve would come out on that way's line or past it, so the turn is
     * the corner's own and its curve fits the corner. (Before, a clip started the first tick the way to one point 3.18
     * blocks on lay {@code from} degrees off and turned that much: on a smooth approach that reading rose through 60, so
     * every corner of 105 to 150 degrees got a 60 degree turn, stretched 1.5 times wider than made.) Read in two goes:
     * the way on as far on as the clip takes to turn, then where that turn's curve comes out. A route straight behind or
     * to one side (a new route) is a turn now. Null where too little route is left to read its way on.
     *
     * @param clip    the turn clip's heading a clip tick (its arc note)
     * @param perTick the blocks its gait goes a clip tick at its size
     * @param lead    the clip ticks the screens blend into the clip (walked straight first)
     * @param most    the most it turns (degrees)
     */
    @Nullable
    static Bend bendOf(double[][] line, float heading, float[] clip, double perTick, int lead, double most) {
        double s = Math.min(turnsOver(clip, perTick), length(line));
        double angle = 0.0;
        double[] a = null, b = null, end = null;
        for (int go = 0; go < 2; go++) {
            a = pointAt(line, s);
            b = pointAt(line, s + LEG);
            double dx = b[0] - a[0], dz = b[1] - a[1];
            if (dx * dx + dz * dz < LEG * LEG / 16.0) {
                return null;                            // (a quarter of the stretch, half a block, or less: the route's end)
            }
            double way = offOf(heading, dx, dz);
            angle = Math.copySign(Math.min(Math.abs(way), most), way);
            end = curveEnd(line[0][0], line[0][1], heading, angle, clip, perTick, lead);
            if (go == 0) {
                s = along(line, end[0], end[1]);
            }
        }
        // which side of the way on's line the walker is on, and its curve's end: the same side, the curve falls short
        double ux = b[0] - a[0], uz = b[1] - a[1];
        double mine = ux * (line[0][1] - a[1]) - uz * (line[0][0] - a[0]);
        double its = ux * (end[1] - a[1]) - uz * (end[0] - a[0]);
        return new Bend(angle, mine * its <= 0.0);
    }

    /**
     * Where a walker at (x, z) facing {@code heading} (yaw) is once a turn clip's turn of {@code angle} (+ left) is whole:
     * {@code lead} clip ticks straight on, then turned by the clip's share a clip tick, {@code perTick} blocks a clip tick
     * (as {@link Move} hands it and the move control pushes it).
     */
    static double[] curveEnd(double x, double z, float heading, double angle, float[] clip, double perTick, int lead) {
        float end = clip[clip.length - 1];
        int whole = wholeAt(clip);
        for (int t = 1 - lead; t <= whole; t++) {
            double share = t <= 0 || end == 0.0F ? 0.0 : clip[t] / end;
            double yaw = Math.toRadians(heading - angle * share);
            x -= Math.sin(yaw) * perTick;
            z += Math.cos(yaw) * perTick;
        }
        return new double[] {x, z};
    }

    /** The first clip tick a turn clip's heading is whole (within a hundredth of a degree of its end). */
    static int wholeAt(float[] clip) {
        float end = clip[clip.length - 1];
        for (int i = 0; i < clip.length; i++) {
            if (Math.abs(clip[i] - end) <= 0.01F) {
                return i;
            }
        }
        return clip.length - 1;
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
        private final int whole;
        private final int length;
        private double ticks;

        /**
         * @param heading the clip's heading a tick (its arc note), turning the gait's angle
         * @param length  the clip's whole length (ticks): the turn is over once the clip has played out
         * @param lead    the ticks the screens blend into the clip, which the heading waits for
         */
        public Move(float startYaw, double angle, float[] heading, int length, int lead) {
            this.startYaw = startYaw;
            this.angle = angle;
            this.heading = heading;
            this.whole = wholeAt(heading);
            this.length = length;
            this.ticks = -lead;
        }

        /** Plays on by the gait's play rate (clip ticks this tick); its heading now (Minecraft's yaw). */
        public float step(double rate) {
            ticks += rate;
            return yaw();
        }

        /** Its heading now: where it set off facing, turned the share of its turn its clip has turned (yaw down = left). */
        public float yaw() {
            return startYaw - (float) (angle * share(ticks));
        }

        /** The share of the clip's own turn at that clip time (0 before it, 1 once it is whole). */
        double share(double t) {
            float end = heading[heading.length - 1];
            if (t <= 0.0 || end == 0.0F) {
                return 0.0;
            }
            if (t >= whole) {
                return 1.0;
            }
            int k = (int) t;
            double f = t - k;
            return (heading[k] + (heading[k + 1] - heading[k]) * f) / end;
        }

        /**
         * Whether its whole turn has been handed: from the first tick its clip's heading is whole, not its clip's end (the
         * review's R12-93: the lioness's clips walk on straight about a block after their turn, where the server had held
         * her off her route); the way on is then steered. The clip may still walk on straight to its end.
         */
        public boolean turned() {
            return ticks >= whole;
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

    /**
     * How a turn clip bows the body round its curve (the plan's {@code turns.bow}, the clip maker's own numbers): how far
     * along the curve each piece of the chain looks (model px of the way, + ahead), so on a curve of k degrees a px it is
     * turned k times that from the root's heading (the head looks into the turn first, the hips and tail trail). The
     * game draws the same bow on a walk it steers round a gentle curve ({@link Bowed}), on the pieces no leg hangs from
     * only (a leg hung from a bowed piece swings its planted foot: the monitor's live bend, method M1, failed twice on
     * that); so the head and tail of a steered walk lie as the turn clips' do at the same curve.
     *
     * @param look   each piece's look along the curve (px, + ahead), by its role
     * @param parent each chain piece's parent piece (toward the forebody), by its role
     * @param legs   each leg's first bone, by the plan's legs
     */
    public record Bow(Map<String, Double> look, Map<String, String> parent, List<String> legs) {
        static Bow read(JsonObject plan, JsonObject bow) {
            Map<String, Double> look = new LinkedHashMap<>();
            for (Map.Entry<String, JsonElement> e : bow.entrySet()) {
                if (!e.getKey().equals("about")) {
                    look.put(e.getKey(), e.getValue().getAsDouble());
                }
            }
            Map<String, String> parent = new LinkedHashMap<>();
            if (plan.has("chain") && plan.has("forebody")) {
                List<String> chain = new ArrayList<>();
                plan.getAsJsonArray("chain").forEach(c -> chain.add(c.getAsString()));
                int fore = chain.indexOf(plan.get("forebody").getAsString());
                for (int i = 0; i < chain.size() && fore >= 0; i++) {
                    if (i != fore) {
                        parent.put(chain.get(i), chain.get(i < fore ? i + 1 : i - 1));
                    }
                }
            }
            List<String> legs = new ArrayList<>();
            if (plan.has("legs")) {
                for (Map.Entry<String, JsonElement> e : plan.getAsJsonObject("legs").entrySet()) {
                    legs.add(e.getValue().getAsJsonArray().get(0).getAsString());
                }
            }
            return new Bow(Map.copyOf(look), Map.copyOf(parent), List.copyOf(legs));
        }

        /**
         * Each drawn piece's own turn (degrees) a degree-a-px of curve: its look less its parent's as drawn (a piece a leg
         * hangs from is kept straight, so it is drawn looking 0). {@code carriesLeg}: whether a leg hangs from a piece
         * (its role), anywhere under it.
         */
        public Map<String, Double> gains(Predicate<String> carriesLeg) {
            Map<String, Double> out = new LinkedHashMap<>();
            for (Map.Entry<String, Double> e : look.entrySet()) {
                String role = e.getKey();
                if (carriesLeg.test(role)) {
                    continue;
                }
                String up = parent.get(role);
                double upLook = up == null || carriesLeg.test(up) ? 0.0 : look.getOrDefault(up, 0.0);
                out.put(role, e.getValue() - upLook);
            }
            return Map.copyOf(out);
        }
    }

    /**
     * Drawing only, one per animal: the curve its steered walk is drawn bowed round ({@link Bow}), degrees a model px
     * (+ left), eased on the game's clock ({@link DrawClock}). The curve is the drawn body's turn a tick over the ground it
     * went that tick (model px at its size), at most as tight as its turn clip turns; back to straight when it is not on
     * its gait's own loop (a turn clip bows itself) or barely moves.
     */
    public static final class Bowed {
        /** How quickly the drawn bow follows the curve (seconds; my pick: about a footfall at the lioness's walk). */
        static final double EASE = 0.25;
        /** Under this much ground a tick (model px) the curve is not read (a turn in place, a stop). */
        static final double STILL_PX = 0.05;
        private double curve;
        private long nanos;

        /**
         * The curve to draw now (degrees a px, + left).
         *
         * @param onLoop   whether the screen draws its gait's own loop (not a turn clip, not a doing)
         * @param sharpest the turn clip's tightest (degrees a px at size 1: its heading's top change a tick over its px a tick)
         * @param scale    the animal's drawn size
         */
        public double update(LivingEntity e, float partialTick, boolean onLoop, double sharpest, double scale) {
            double want = 0.0;
            double px = Math.hypot(e.getX() - e.xo, e.getZ() - e.zo) * 16.0 / Math.max(1.0E-3, scale);
            if (onLoop && px > STILL_PX && sharpest > 0.0) {
                double left = -Mth.wrapDegrees(e.yBodyRot - e.yBodyRotO);
                want = Mth.clamp(left / px, -sharpest, sharpest);
            }
            long now = DrawClock.nanos(e, partialTick);
            double dt = nanos == 0 ? 1.0 : Mth.clamp((now - nanos) / 1.0E9, 0.0, 0.5);
            nanos = now;
            curve += (want - curve) * (1.0 - Math.exp(-dt / EASE));
            return curve;
        }

        public double curve() {
            return curve;
        }
    }

    /**
     * The turn clip's tightest (degrees a model px at size 1): its heading's top change a tick over the px its gait goes a
     * tick ({@code perTickBlocks} at size 1); 0 for a clip that does not turn.
     */
    public static double sharpestPerPx(float[] heading, double perTickBlocks) {
        return perTickBlocks <= 0.0 ? 0.0 : topChange(heading) / (perTickBlocks * 16.0);
    }
}

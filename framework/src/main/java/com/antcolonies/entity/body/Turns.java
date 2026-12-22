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
 * The server starts a turn when the route's own way, within the clip's reach, lies {@link #from} degrees or more off the
 * heading ({@link #routeTurn}), and hands the animal the clip's share of the turn tick by tick, at the gait's play rate,
 * scaled to the turn it wants (the route's way once turned); its move control pushes the box on along that heading as
 * always, so the box goes round the clip's own curve (both by the distance gone). Each screen draws the turn clip made
 * to start nearest where its own drawn gait is ({@link Shown}): the server cannot know a screen's stride, so a turn is
 * made to be entered at several points of it; and it draws the heading from that clip's own time ({@link Hand#correction}),
 * not from the server's (which reaches it rounded and late). The clip ends on the gait's first frame, so the gait goes
 * on from its start.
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

    /** The gaits that have turns, in a fixed order (by name): a turn's gait is sent to the screens as its place here. */
    public List<String> gaitNames() {
        return byGait.keySet().stream().sorted().toList();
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

    /**
     * A walker's route turning (degrees off its heading, + to its left; Minecraft's yaw goes down for a left turn), or null
     * (no route, or less than {@code room} blocks of it left: a turn near the route's end would circle its last point).
     * {@code [0]}, whether to turn now: the route's own way between the points {@code reach}/2 and {@code reach} on (the
     * clip turns over {@code reach}); {@code [1]}, how far: its way between the points {@code reach} and twice that on
     * (once turned), unless that is the other way or less ({@code [0]} then). The route's own way, never the way from the
     * walker to a point of it: a new route's first points lie beside a wide animal (Minecraft sets a wide mob's route on
     * block corners), so a 110 degree change read 58 from where it stood (BUGS 528); a corner ahead now reads whole once it
     * is within the window, when a curve of the clip's would meet it ({@code [0]} reaches 60 about 0.68 reach before a
     * right angle; a tangent curve starts 0.64 before). NaN where the window is past the route's end.
     *
     * @param line the route as the walker will go it: its place, then each point to come (x, z, x, z, ...)
     */
    @Nullable
    static double[] routeTurn(double[] line, float heading, double reach, double room) {
        if (length(line) < room) {
            return null;
        }
        double[] a = along(line, reach * 0.5), b = along(line, reach), c = along(line, reach * 2.0);
        double now = wayOff(heading, a, b), far = wayOff(heading, b, c);
        double angle = !Double.isNaN(far) && far * now > 0.0 && Math.abs(far) > Math.abs(now) ? far : now;
        return new double[] {now, angle};
    }

    /** A walker's route as it will go it ({@link #routeTurn}): its place, then each point from its next on; null: none. */
    @Nullable
    static double[] line(Mob mob) {
        Path path = mob.getNavigation().getPath();
        if (path == null || path.isDone()) {
            return null;
        }
        int from = path.getNextNodeIndex(), n = path.getNodeCount() - from;
        double[] line = new double[2 * (n + 1)];
        line[0] = mob.getX();
        line[1] = mob.getZ();
        for (int i = 0; i < n; i++) {
            Vec3 p = path.getEntityPosAtNode(mob, from + i);
            line[2 * i + 2] = p.x;
            line[2 * i + 3] = p.z;
        }
        return line;
    }

    /** A line's length (blocks). */
    static double length(double[] line) {
        double len = 0.0;
        for (int i = 2; i + 1 < line.length; i += 2) {
            len += Math.hypot(line[i] - line[i - 2], line[i + 1] - line[i - 1]);
        }
        return len;
    }

    /** The point {@code d} blocks along a line from its first point (its last when it is shorter). */
    static double[] along(double[] line, double d) {
        double left = d;
        for (int i = 2; i + 1 < line.length; i += 2) {
            double seg = Math.hypot(line[i] - line[i - 2], line[i + 1] - line[i - 1]);
            if (seg >= left && seg > 0.0) {
                return new double[] {line[i - 2] + (line[i] - line[i - 2]) * left / seg, line[i - 1] + (line[i + 1] - line[i - 1]) * left / seg};
            }
            left -= seg;
        }
        return new double[] {line[line.length - 2], line[line.length - 1]};
    }

    /** How far off a heading the way from a to b lies (degrees, + left); NaN when they are the same point. */
    private static double wayOff(float heading, double[] a, double[] b) {
        double dx = b[0] - a[0], dz = b[1] - a[1];
        return dx * dx + dz * dz < 1.0E-6 ? Double.NaN : offOf(heading, dx, dz);
    }

    /** How far off a heading (yaw) a way (dx, dz) lies: degrees, + to the left. */
    static double offOf(float heading, double dx, double dz) {
        float want = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
        return -Mth.wrapDegrees(want - heading);
    }

    /**
     * The point (x, z) of a walker's route {@code reach} blocks on from where it stands, along the route from its next
     * point (so the grid's zigzags are smoothed, and a corner is seen as the turn it is; the route's end when less is
     * left), and 1 for the route's end, 0 for a point before it; or null: no route, or less than {@code room} blocks of
     * it left.
     */
    @Nullable
    public static double[] ahead(Mob mob, double reach, double room) {
        Path path = mob.getNavigation().getPath();
        if (path == null || path.isDone()) {
            return null;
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
            return null;
        }
        return Double.isNaN(ax) ? new double[] {px, pz, 1.0} : new double[] {ax, az, 0.0};
    }

    /**
     * Drops the points of a walker's route it has already passed (server, each tick it walks with turns), so its
     * steering, its turns and Minecraft's own follower all go on from where it is (the review's R12-91, 2026-11-28, built
     * 2026-12-08 on BUGS 528's route reading). Minecraft takes a point only once the walker is within half its width of
     * it, or past it by a corner rule that for a body over a block wide measures the point half a block off, so a walker
     * steered round a curve could pass a point by and be drawn back round it: a loop round a point never reached (a new
     * route's first point, set on a block corner beside or behind a wide animal, most of all). {@code look}: how far on
     * (blocks of route) a stretch may be to count.
     */
    public static void keepUp(Mob mob, double look) {
        Path path = mob.getNavigation().getPath();
        if (path == null || path.isDone()) {
            return;
        }
        int next = path.getNextNodeIndex();
        int lo = Math.max(0, next - 1);
        double[][] pts = new double[path.getNodeCount() - lo][];
        for (int i = lo; i < path.getNodeCount(); i++) {
            Vec3 n = path.getEntityPosAtNode(mob, i);
            pts[i - lo] = new double[] {n.x, n.y, n.z};
        }
        int at = keptUpTo(mob.getX(), mob.getY(), mob.getZ(), pts, next - lo, look) + lo;
        if (at != next) {
            path.setNextNodeIndex(at);
        }
    }

    /**
     * The point (its index in {@code pts}, each x, y, z) a walker at (x, y, z) goes for next, from {@code next}: the end
     * of the stretch of route nearest it, among the stretch into {@code next} (from the point before; on a route's first
     * point, the point itself) and those after it as far as {@code look} blocks on. A point stays until a later stretch is
     * nearer: a walker cutting a corner leaves it once it is on the stretch after it, and the near leg of a hairpin stays
     * nearer than the far one. Measured with the height (a route passing over or under itself, a stair's turn, is never
     * skipped to).
     */
    static int keptUpTo(double x, double y, double z, double[][] pts, int next, double look) {
        if (next < 0 || next >= pts.length - 1) {
            return next;
        }
        double best = next > 0 ? toStretch(x, y, z, pts[next - 1], pts[next])
                : Math.sqrt(sq(x - pts[next][0]) + sq(y - pts[next][1]) + sq(z - pts[next][2]));
        int at = next;
        double along = 0.0;
        for (int j = next + 1; j < pts.length && along <= look; j++) {
            along += Math.hypot(pts[j][0] - pts[j - 1][0], pts[j][2] - pts[j - 1][2]);
            double d = toStretch(x, y, z, pts[j - 1], pts[j]);
            if (d < best - 1.0E-6) {
                best = d;
                at = j;
            }
        }
        return at;
    }

    /** How far (x, y, z) lies from the stretch a to b (each x, y, z). */
    static double toStretch(double x, double y, double z, double[] a, double[] b) {
        double dx = b[0] - a[0], dy = b[1] - a[1], dz = b[2] - a[2], len = dx * dx + dy * dy + dz * dz;
        double u = len < 1.0E-12 ? 0.0 : Mth.clamp(((x - a[0]) * dx + (y - a[1]) * dy + (z - a[2]) * dz) / len, 0.0, 1.0);
        return Math.sqrt(sq(x - a[0] - u * dx) + sq(y - a[1] - u * dy) + sq(z - a[2] - u * dz));
    }

    private static double sq(double v) {
        return v * v;
    }

    /**
     * The first clip tick a turn clip's heading is whole (within a hundredth of a degree of its end): the server hands
     * the heading up to here and steers from here on, and the screens draw the clip's own heading up to here (the review's
     * R12-93: the lioness's clips are whole at row 55 of 74, the buffalo's walk at 70 of 73).
     */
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

        /** The share of the clip's own turn at that clip time (0 before it, 1 after). */
        double share(double t) {
            return Turns.share(heading, t);
        }

        /**
         * Whether its whole turn has been handed: its clip's heading is whole ({@link #wholeAt}); from here it is steered,
         * while the clip may still walk on straight to its end (the review's R12-93: handed on to the arc's last row, the
         * lioness walked about a block straight on whatever her route did).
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

    /** The share of a turn clip's own turn ({@code heading}, its arc note) at that clip time (0 before it, 1 after). */
    static double share(float[] heading, double t) {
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

        /**
         * How far into the turn clip the drawing is (its clip ticks: 0 while blending into it), or NaN: no turn clip drawn
         * (none, or played out: the server steers on from its end, so the drawn heading is its own again).
         */
        double drawnTicks(Clips clips, AnimationController<?> player) {
            if (seen == 0 || clip == null) {
                return Double.NaN;
            }
            var playing = player.getCurrentAnimation();
            if (playing == null || !playing.animation().name().equals(clip) || !(player instanceof SteadyController<?> steady)
                    || player.getAnimationState() == AnimationController.State.TRANSITIONING) {
                return 0.0;
            }
            return steady.clipTicks();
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
            double px = Math.abs(forward(e)) * 16.0 / Math.max(1.0E-3, scale);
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
     * How far it went along its heading this tick (blocks, + forward): its box's move laid on its body's heading halfway
     * through the tick. Its legs' own speed: an animal whose turns are handed is turned about its drawn model's origin,
     * its box swung sideways round that point (BUGS 528), a move its legs do not make, square to that heading and so left
     * out (as a shove from the side is); a straight walk reads as before, a turn on the spot 0.
     */
    public static double forward(LivingEntity e) {
        double mid = Math.toRadians(e.yBodyRotO + Mth.wrapDegrees(e.yBodyRot - e.yBodyRotO) * 0.5F);
        return (e.getZ() - e.zo) * Math.cos(mid) - (e.getX() - e.xo) * Math.sin(mid);
    }

    /**
     * The turn clip's tightest (degrees a model px at size 1): its heading's top change a tick over the px its gait goes a
     * tick ({@code perTickBlocks} at size 1); 0 for a clip that does not turn.
     */
    public static double sharpestPerPx(float[] heading, double perTickBlocks) {
        return perTickBlocks <= 0.0 ? 0.0 : topChange(heading) / (perTickBlocks * 16.0);
    }

    /**
     * One animal's turns as the game plays them (2026-11-29: moved out of the lioness, so the buffalo's walk and trot
     * turns play by the same rule; species-neutral). On the server ({@link #heading}): a turn starts when the animal is
     * on a gait with turn clips, free to turn (its own judge: no doing, on the ground, not carried), and its route turns
     * {@link #from} degrees or more within the clip's reach ({@link #routeTurn}), with room on the route; its heading is
     * handed from the clip's share of the turn (the route's way once turned, at most {@code most} degrees, in whole
     * degrees), at the gait's play rate, till the clip's heading is whole ({@link #wholeAt}); a new turn waits for the
     * last clip to play out (no circling); left when it changes gait or is no longer free. Every gentler bend, and its way
     * on once a turn's heading is whole, is steered ({@link #steer}). Each tick it walks so, the points of its route it
     * has passed are dropped ({@link #keepUp}). Off the ground it stays free up to {@link #AIR_HOLD} ticks
     * ({@link #footed}). The screens are told the turn's number, gait, way and
     * angle in one synced int; each draws the turn clip made to start nearest its own stride ({@link #drawn}), and the
     * heading from that clip's own time ({@link #correction}; BUGS 528: from the server's, rounded to 1.4 degrees and
     * eased in over 3 ticks, the drawn body fell 3 to 5.5 degrees behind its legs mid-turn and its feet slid 0.5 px a tick).
     */
    public static final class Hand {
        /** A screen blends into a turn clip over this many ticks (the server's heading waits for it); out of one, over one. */
        public static final int IN = 2, OUT = 1;
        /**
         * How long off the ground (ticks) a walk's turn and steering hold (my pick: a step down of a block takes about 4
         * in the air; the review's R12-92: any tick off the ground ended the turn, the move control pivoting it up to 20
         * degrees a tick and every screen snapping from mid-turn into the walk).
         */
        public static final int AIR_HOLD = 6;
        private final Mob mob;
        private final Turns turns;
        private final net.minecraft.network.syncher.EntityDataAccessor<Integer> number;
        private final double most;
        @Nullable
        private Move turn;
        @Nullable
        private String turnGait;
        private int started;
        private final Shown shown = new Shown();
        private int outTill = -100;
        /** Server: the last tick it stood on the ground. */
        private int groundTick = -100;
        /** Drawing: the turn whose heading is drawn from its clip (its number), the drawn heading it set off on, and the correction now. */
        private int drawnTurn;
        private float drawnFrom;
        private double correction;

        /**
         * @param number its synced int for the screens (0: no turn)
         * @param most   the most a turn clip is scaled to (degrees): further, the move control steers the rest
         */
        public Hand(Mob mob, Turns turns, net.minecraft.network.syncher.EntityDataAccessor<Integer> number, double most) {
            this.mob = mob;
            this.turns = turns;
            this.number = number;
            this.most = most;
        }

        public Turns turns() {
            return turns;
        }

        /**
         * Server, each tick it is asked whether it may turn: whether it stands on the ground, or has been off it no longer
         * than {@link #AIR_HOLD} ticks (a step down keeps its turn and steering; the review's R12-92).
         */
        public boolean footed() {
            if (mob.onGround()) {
                groundTick = mob.tickCount;
            }
            return mob.tickCount - groundTick <= AIR_HOLD;
        }

        /**
         * Server: its heading this tick, or null (the move control steers).
         *
         * @param gait   the gait it moves on now, as its size plays it (null: it may not turn now: standing, a doing, in
         *               the air or the water, carried); a gait with no turn clips (a calf's own) is steered by the move control
         * @param before its heading before this tick's steering (Minecraft's move control has already turned it)
         */
        @Nullable
        public Float heading(@Nullable Gaits.Gait gait, Clips clips, double scale, double stride, float before) {
            Gait g = gait == null ? null : turns.of(gait.clip());
            if (turn != null && (g == null || !gait.clip().equals(turnGait) || turn.over())) {
                turn = null;                                // left, or played out on every screen: the screens told
                turnGait = null;
                mob.getEntityData().set(number, 0);
            }
            if (g == null) {
                return null;
            }
            float[] probe = clips.arc(g.left().get(0).clip());
            if (probe == null) {
                return null;
            }
            double perTick = gait.madeFor() * scale;        // (blocks its gait goes a clip tick at its size)
            double reach = steerReach(probe, perTick);
            keepUp(mob, reach);                             // (its route from where it is: no loop round a passed point)
            if (turn == null) {
                double[] line = line(mob);
                double[] way = line == null ? null : routeTurn(line, before, turnsOver(probe, perTick), (probe.length - 1) * perTick);
                if (way != null && !Double.isNaN(way[0]) && Math.abs(way[0]) >= turns.from()) {
                    start(g, clips, way[1], before);
                }
            }
            if (turn != null) {
                boolean handing = !turn.turned();
                float yaw = turn.step(gait.rate(Gaits.perSize(stride, scale)));
                if (handing) {
                    return yaw;                             // (handed till its heading is whole, that tick too)
                }
            }
            return steer(mob, before, reach, stride);
        }

        /** A turn clip starts: the turn it wants ({@code off}, degrees + left, at most {@code most}), the screens told. */
        private void start(Gait g, Clips clips, double off, float before) {
            boolean left = off > 0.0;
            int angle = (int) Math.rint(Math.min(Math.abs(off), Math.min(most, 255.0)));   // (whole degrees: the screens are told it)
            int longest = 0;
            for (Entry e : left ? g.left() : g.right()) {
                longest = Math.max(longest, clips.ticks(e.clip()));
            }
            // its heading from the clip made to start with the stride (every one of a side turns alike); over once the
            // longest of them has played out on a screen that entered it, blend and a tick or two late included
            turn = new Move(before, left ? angle : -angle, clips.arc(g.nearest(left, 0.0).clip()), longest + IN + 2, IN);
            turnGait = g.gait();
            started = started % 100000 + 1;
            mob.getEntityData().set(number, ((started * 4 + turns.gaitNames().indexOf(g.gait())) * 256 + angle) * 2 + (left ? 1 : 0));
        }

        /** The turn playing (server), or null. */
        @Nullable
        public Move turn() {
            return turn;
        }

        /** The turn playing, for films and tests ("walk left 90 at 12.0": its gait, way, angle and clip tick), or null. */
        @Nullable
        public String fact() {
            return turn == null ? null : String.format(java.util.Locale.ROOT, "%s %s %.0f at %.1f", turnGait,
                    turn.toLeft() ? "left" : "right", Math.abs(turn.angle()), turn.ticks());
        }

        /**
         * Drawing: the turn clip to draw now for the server's turn (null: none, draw the gait), its blend set on the clip
         * player; drawn on the clips of the gait the server turned on.
         *
         * @param rate a gait's play speed now, by its name
         */
        @Nullable
        public String drawn(Clips clips, AnimationController<?> player, java.util.function.ToDoubleFunction<String> rate, int tick,
                float drawnYaw) {
            int n = mob.getEntityData().get(number);
            List<String> names = turns.gaitNames();
            String name = names.get(n == 0 ? 0 : Math.min((n >> 9) & 3, names.size() - 1));   // (the turn's own gait)
            boolean left = (n & 1) == 1;
            String clip = shown.clip(n, left, turns.of(name), clips, player, clips.ticks(name), rate.applyAsDouble(name), IN);
            // the heading drawn from the clip's own time: set off on the drawn heading it had, the angle the server turns
            if (n != drawnTurn) {
                drawnTurn = n;
                drawnFrom = drawnYaw;
            }
            double t = shown.drawnTicks(clips, player);
            float[] arc = n == 0 || Double.isNaN(t) ? null : clips.arc(turns.of(name).nearest(left, 0.0).clip());
            correction = arc == null || t >= wholeAt(arc) ? 0.0
                    : Mth.wrapDegrees(drawnFrom - (left ? 1 : -1) * ((n >> 1) & 255) * share(arc, t) - drawnYaw);
            if (clip != null) {
                player.transitionLength(IN);
                return clip;
            }
            if (shown.ended()) {
                outTill = tick + OUT;
                player.transitionLength(OUT);
            }
            return null;
        }

        /**
         * Drawing: how far to turn the drawn body from its drawn heading this frame (degrees, Minecraft's yaw: + right) so
         * it faces as its turn clip has turned it by the clip's own time (0: no turn clip drawn). Asked after {@link #drawn};
         * only over the part of the clip whose heading the server hands (till its heading is whole, {@link #wholeAt}: the
         * clip walks on straight after it, while the server already steers; held there, the correction would hide that
         * steering and jump by it at the end, 7 degrees after an 85 degree walking turn). At that point the drawn heading
         * is within about a degree of the clip's (the clips' last ticks before it turn 0.1 to 0.5 degrees a tick).
         */
        public double correction() {
            return correction;
        }

        /** Drawing, each frame before the clip is picked: no correction unless {@link #drawn} sets one this frame. */
        public void frame() {
            correction = 0.0;
        }

        /** The blend into the clip drawn now: out of a played-out turn its last pose is the gait's first (one tick). */
        public int blend(int tick, int blend) {
            return tick <= outTill ? OUT : blend;
        }
    }
}

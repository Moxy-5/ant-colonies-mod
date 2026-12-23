package com.antcolonies.nav;

import java.util.ArrayList;
import java.util.List;

import com.antcolonies.cubes.CubeGround;
import com.antcolonies.cubes.CutSoils;
import com.antcolonies.cubes.SpotLine;
import com.antcolonies.cubes.SpotPath;
import com.antcolonies.cubes.Spots;
import com.antcolonies.entity.AbstractAntEntity;

import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3d;
import org.joml.Quaterniond;
import org.joml.Vector3d;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * An insect's legs in a tunnel dug by cubes ({@code docs/plans/half-tunnels-walking.md}): it follows one smooth line
 * ({@link SpotLine}) from where it stands in front of the door, through the ways of its route, to where it stands outside
 * again (or to the spot it stops on). How far along the line it is is all there is to know: the place, which way the body
 * looks and where its back is, how the neck and the gaster bend, all follow from it. {@link AntNavigator} asks this one for
 * every step in, through or out of a way.
 *
 * <p>The line runs through the middle of the tunnel. The feet go over the soil under it ({@link #layFeet}): up each step
 * of a slope as it comes, and close round the corner at a shaft's foot, not along a smooth ramp in the air. The body lies
 * along the way its feet go.
 *
 * <p>Two that meet pass each other, each on its own right of the tunnel's middle ({@link #mind}). Every wait has an end of
 * its own that hangs on nobody else, so a tunnel full of insects cannot jam.
 */
public final class TunnelWalk {
    /** From the soil under the feet to the middle of the tunnel (blocks). */
    static final double FEET = 0.25;
    private static final double EPS = 0.002;
    /** The pace in a tunnel, as a share of the climbing pace (a pick: 10 pixels a second for a small Matabele ant). */
    private static final double PACE = 0.6;
    private static final double SLOWING = 0.4;
    /** How far (cubes) it may be from the spot it counts as being in, at most. */
    private static final double NEAR = 1.8;
    /** This far (blocks) from its place on the line it was moved by something else. */
    private static final double OFF = 0.5;
    /** How far (blocks) the walk's own place takes over from where the body stood, and back at the end. */
    private static final double BLEND = 0.25;
    /** How far outside a door the line starts to turn in and has turned out, and how far beside a hole it goes round. */
    private static final double APART = 0.3125;
    private static final double AWAY = 0.4;
    /** The line starts behind the body if it would have to turn more than this (its cosine: 100 degrees); then it turns round first. */
    private static final double TURN_ROUND = -0.17;
    private static final int LEAST_TURN_TICKS = 24;
    private static final int MOST_TURN_TICKS = 50;
    /** The most the body turns in a tick (radians, a pick). */
    private static final double MOST_TURN = 0.2;
    /** Where the chest, the head and the gaster are looked for on the line, in body lengths from the middle of the feet. */
    private static final double CHEST = 0.26, HEAD = 0.565, GASTER = 0.39;
    private static final double MOST_NECK = Math.toRadians(60), MOST_GASTER = Math.toRadians(75);

    /** The body as it is held now: two directions, one long and at right angles, and the bends (radians). */
    public record Pose(Vector3d forward, Vector3d up, float neckYaw, float neckPitch, float gasterYaw, float gasterPitch) {
    }

    // --- others in the tunnel (blocks and ticks; all picks) ---
    /** How far ahead along its line it feels for others, and how far off that line one is in another tunnel. */
    private static final double AHEAD = 0.75, OTHER_TUNNEL = 0.22;
    /** How wide it is with its legs out, in body lengths, and the gap it likes to its neighbour. */
    private static final double LEGS_WIDE = 0.76, GAP = 0.02;
    /** How fast it changes to a side when somebody comes, and back to the middle after. */
    private static final double TO_SIDE = 0.008, TO_MIDDLE = 0.003;
    /** Two that meet stand with their middles this far apart, in the length of both, when their feelers touch. */
    private static final double TOUCH = 0.38;
    /** From so much farther on they slow down, and the feelers go out. */
    private static final double BEFORE_TOUCH = 0.14;
    private static final double SLOW = 0.6;
    /** The same two do not greet again for so long. */
    private static final int KNOWN = 200;
    /** After so long held up by others it goes on whatever they do, for so long. */
    private static final int MOST_HELD = 60, PUSHES_ON = 40;

    private final AbstractAntEntity ant;
    /** How far to its own right of the tunnel's middle it is, and that as a way in the world, as its place has it now. */
    private double lane;
    private Vector3d aside = new Vector3d();
    /** What {@link #mind} made of the others: the side it wants to be on, and the most it may go this tick, as a share of its pace. */
    private double wantedLane, share;
    /** Its own pace this tick with nobody in the way. */
    private double climbNow;
    /** The one it greets now, how long it still stands before it, and until when at most. */
    @Nullable
    private AbstractAntEntity greets;
    /** The one that goes the same way close in front of it, whose pace it keeps to. */
    @Nullable
    private AbstractAntEntity follows;
    private int stands;
    private long greetsUntil;
    /** Whom it greeted last, and when. */
    private int knows = -1;
    private long knownAt;
    private int held, pushes;
    /** How far along its line it went this tick, and how fast its feet went over the soil: that is what the ones behind it go by. */
    private double linePace;
    @Nullable
    private Pose pose;
    // --- the line being walked (null: none; it may still hold a pose, standing still in a tunnel) ---
    @Nullable
    private Route route;
    private SpotLine line;
    private List<SpotPath.Step> path;
    /** For each step of the route from {@link #firstStep} on: how far along the line it is done. */
    private double[] stepDone;
    private int firstStep;
    /** The path's own marks on the line: spot {@code i} is reached at {@code reached[i]}. */
    private double[] reached;
    private double walked;
    private Vec3 startOff, endOff;
    /** Whether the line begins and ends outside the tunnel. */
    private boolean fromOutside, toOutside;
    /** How far under the line the feet are, every {@link #FEET_STEP} along it. */
    private double[] feet;
    /** The same where the body is now. */
    private double feetNow = FEET;
    private static final double FEET_STEP = 1.0 / 32;
    /**
     * How steeply the feet's way may leave the line to get up a step (blocks for one along it): a long body leans over the
     * step from farther off, a small one walks up to it and climbs. This over its length, within the two bounds.
     */
    private static final double FEET_STEEP = 0.35, FEET_LEAST_STEEP = 1, FEET_MOST_STEEP = 3;
    /** The farthest under the line the feet are looked for (a corner, the hollow before a step). */
    private static final double FEET_MOST = 0.5;
    // --- turning round before it sets off ---
    @Nullable
    private Pose turnFrom;
    private double turnBy;
    private int turnTicks, turnLength;

    TunnelWalk(AbstractAntEntity ant) {
        this.ant = ant;
    }

    /** How the body is held in the tunnel now; null outside. */
    @Nullable
    Pose pose() {
        return pose;
    }

    void restore(@Nullable Pose saved) {
        pose = saved;
        feetNow = FEET;
    }

    /** Out of the tunnel, or let go of: the usual legs and the game's own falling take over. */
    void end() {
        feetNow = FEET;
        lane = 0;
        aside = new Vector3d();
        greets = null;
        follows = null;
        pose = null;
        route = null;
        line = null;
        turnFrom = null;
    }

    /** Stops where it is; the pose is kept. */
    void rest() {
        follows = null;
        route = null;
        line = null;
        turnFrom = null;
        if (pose != null && (pose.neckYaw != 0 || pose.neckPitch != 0)) {
            pose = new Pose(pose.forward, pose.up, pose.neckYaw * 0.8F, pose.neckPitch * 0.8F, pose.gasterYaw, pose.gasterPitch);
        }
    }

    boolean isTurning() {
        return turnFrom != null;
    }

    boolean walks(Route r) {
        return route == r;
    }

    // --- where things are ------------------------------------------------------------------------------------------------

    /** Where the middle of the tunnel is over the feet, with the body held as it is now (on a floor's pose if none is). */
    Vector3d middle() {
        return middle(pose != null ? pose.up : new Vector3d(0, 1, 0));
    }

    private Vector3d middle(Vector3d up) {
        double half = ant.getBbHeight() / 2.0;
        return new Vector3d(up).mul(feetNow - half).add(ant.getX(), ant.getY() + half, ant.getZ()).sub(aside);
    }

    /** Which way its right is, {@code s} along the line. */
    private Vector3d right(double s) {
        Vector3d right = line.at(s + 0.05).sub(line.at(s - 0.05)).cross(line.up(s));
        return right.lengthSquared() < 1.0E-10 ? right.zero() : right.normalize(); // (where it turns straight back there is none)
    }

    /**
     * How far to its right it is {@code s} along. Only between the doors: over a door's lip, or rolling over in a shaft, its
     * right is no longer along the soil it stands on, and it would be pushed into it; so there it goes nearer to the middle.
     */
    private Vector3d aside(double s) {
        double much = lane * (fromOutside ? 1 - fade(s - reached[0]) : 1) * (toOutside ? 1 - fade(reached[reached.length - 1] - s) : 1);
        Vector3d right = right(s);
        if (much != 0) {
            CubeGround ground = CutSoils.ground(ant.level());
            Vector3d low = line.at(s).fma(ant.getBbHeight() / 2.0 - feet(s), line.up(s));
            while (Math.abs(much) > 0.005 && isSoil(ground, new Vector3d(low).fma(much + Math.copySign(ant.getBbWidth() / 2, much), right))) {
                much *= 0.8;
            }
        }
        return right.mul(much);
    }

    /** The insect's position {@code s} along the line. */
    private Vec3 position(double s) {
        Vector3d c = line.at(s).add(aside(s)), up = line.up(s);
        double half = ant.getBbHeight() / 2.0, down = feet(s) - half;
        return new Vec3(c.x - up.x * down, c.y - up.y * down - half, c.z - up.z * down);
    }

    private static Vector3d centre(int x, int y, int z) {
        return new Vector3d((x + 1) * 0.25, (y + 1) * 0.25, (z + 1) * 0.25);
    }

    /** The way the insect is in now: that of the free spot nearest to it ({@link #NEAR} at most), or null if it is in none. */
    @Nullable
    Foothold find(CellMap map) {
        Vector3d c = middle();
        int x0 = (int) Math.round(c.x * 4) - 1, y0 = (int) Math.round(c.y * 4) - 1, z0 = (int) Math.round(c.z * 4) - 1;
        // (Nearly always it is the nearest of all: one look, also for a hundred that rest.)
        long nearest = Spots.wayOf(map.ways(new BlockPos(x0 >> 2, y0 >> 2, z0 >> 2)), x0 & 3 | (z0 & 3) << 2 | (y0 & 3) << 4);
        if (nearest != 0) {
            return Foothold.way(new BlockPos(x0 >> 2, y0 >> 2, z0 >> 2), Spots.name(nearest));
        }
        Foothold best = null;
        double least = NEAR * NEAR / 16;
        for (int x = x0 - 1; x <= x0 + 1; x++) {
            for (int y = y0 - 1; y <= y0 + 1; y++) {
                for (int z = z0 - 1; z <= z0 + 1; z++) {
                    double far = centre(x, y, z).distanceSquared(c);
                    if (far < least) {
                        BlockPos cell = new BlockPos(x >> 2, y >> 2, z >> 2);
                        long way = Spots.wayOf(map.ways(cell), x & 3 | (z & 3) << 2 | (y & 3) << 4);
                        if (way != 0) {
                            least = far;
                            best = Foothold.way(cell, Spots.name(way));
                        }
                    }
                }
            }
        }
        return best;
    }

    /** Puts the insect in this way, at its spot nearest to where it is now. */
    static void putIn(CellMap map, Foothold way, AbstractAntEntity ant) {
        Vector3d c = new Vector3d(ant.getX(), ant.getY() + ant.getBbHeight() / 2.0, ant.getZ()), best = null;
        for (long left = Spots.named(map.ways(way.cell()), way.spot()); left != 0; left &= left - 1) {
            int spot = Long.numberOfTrailingZeros(left);
            Vector3d at = centre(4 * way.cell().getX() + (spot & 3), 4 * way.cell().getY() + (spot >> 4), 4 * way.cell().getZ() + (spot >> 2 & 3));
            if (best == null || at.distanceSquared(c) < best.distanceSquared(c)) {
                best = at;
            }
        }
        if (best != null) {
            ant.moveTo(best.x, best.y - FEET + EPS, best.z, ant.getYRot(), ant.getXRot());
        }
    }

    /** Lets go of the tunnel: the box goes to the tunnel's middle first, where it fits, so nothing holds it from falling. */
    void drop() {
        if (pose != null) {
            Vector3d c = middle();
            ant.setPos(c.x, c.y - ant.getBbHeight() / 2.0, c.z);
            ant.setOnGround(false);             // (without collision the game never looked: it is what it was outside)
        }
        end();
    }

    // --- laying the line -------------------------------------------------------------------------------------------------

    /**
     * Lays the line for the stretch of {@code r} that begins with step {@code next} (from the foothold {@code at}): on
     * through its ways, and out by its last door if the route goes on outside. False if there is none.
     */
    boolean begin(CellMap map, Route r, int next, Foothold at) {
        List<SpotPath.Stretch> stretches = new ArrayList<>();
        boolean inside = at.isWay();
        if (inside && !add(map, stretches, at)) {
            return false;
        }
        int i = next;
        while (i < r.size() && r.step(i).to().isWay()) {
            if (!add(map, stretches, r.step(i).to())) {
                return false;
            }
            i++;
        }
        int door = i;
        Foothold out = i < r.size() ? r.step(i).to() : null;
        // Out of a hole in a wall and on down it: head first over the hole's lower lip, into the cell below.
        if (out != null && out.isWall() && i + 1 < r.size() && r.step(i + 1).to().surface() == out.surface()
                && !r.step(i + 1).to().isChannel() && r.step(i + 1).to().cell().equals(out.cell().below())) {
            i++;
        }
        Foothold end = out == null ? null : r.step(i).to();
        if (stretches.isEmpty()) {
            return false;
        }
        CubeGround ground = CutSoils.ground(ant.level());
        Direction in = inside ? null : side(r.step(next).to().cell(), at.cell());
        Direction exit = out == null ? null : side((door > next ? r.step(door - 1).to() : at).cell(), out.cell());
        Vector3d normal = inside ? pose != null ? pose.up : new Vector3d(0, 1, 0) : back(at.surface());
        Vector3d start = inside ? middle() : onSurface(at.surface(), normal);
        List<SpotPath.Step> found = SpotPath.find(stretches,
                (x, y, z) -> in == null ? near(centre(x, y, z).distance(start) * 4) : door(ground, x, y, z, in) ? beyond(x, y, z, in).distance(start) * 4 : Double.POSITIVE_INFINITY,
                (x, y, z) -> exit == null || door(ground, x, y, z, exit) ? 0.0 : Double.POSITIVE_INFINITY);
        if (found == null) {
            return false;
        }
        List<SpotLine.Point> points = new ArrayList<>();
        points.add(new SpotLine.Point(start, inside ? null : normal));
        if (in != null) {
            SpotPath.Step first = found.get(0);
            goIn(points, at, normal, start, beyond(first.x(), first.y(), first.z(), in), in);
        }
        int skip = in == null && found.size() > 1 && centre(found.get(0)).distance(start) < 0.2 ? 1 : 0;
        int[] pointOf = new int[found.size()];
        for (int k = 0; k < found.size(); k++) {
            if (k >= skip) {
                to(points, centre(found.get(k)), null);
            }
            pointOf[k] = points.size() - 1;
        }
        if (exit != null) {
            SpotPath.Step last = found.getLast();
            goOut(points, out, end, r, i, beyond(last.x(), last.y(), last.z(), exit), exit);
        }
        if (points.size() < 2) {
            points.add(new SpotLine.Point(new Vector3d(start).fma(0.01, forwardNow()), null));
        }
        Vector3d looks = forwardNow();
        Vector3d first = new Vector3d();
        for (int k = 1; k < points.size() && first.lengthSquared() < 1.0E-8; k++) { // (it may stand on the first spot already)
            first.set(points.get(k).at()).sub(points.get(0).at());
        }
        if (pose == null) {
            pose = new Pose(new Vector3d(looks), new Vector3d(normal), 0, 0, 0, 0);
        }
        // The line goes off behind it: round on the spot first. (Along its own back or belly, up a shaft: no turn, it bends in.)
        turnFrom = null;
        if (first.lengthSquared() > 1.0E-8 && first.normalize().dot(looks) < TURN_ROUND && Math.abs(first.dot(normal)) < 0.7) {
            Vector3d flat = new Vector3d(first).fma(-first.dot(normal), normal).normalize();
            turnBy = Math.atan2(new Vector3d(looks).cross(flat).dot(normal), looks.dot(flat));
            turnTicks = 0;
            turnLength = Mth.clamp((int) Math.round(Math.abs(turnBy) / Math.PI * MOST_TURN_TICKS), LEAST_TURN_TICKS, MOST_TURN_TICKS);
            turnFrom = new Pose(looks, new Vector3d(normal), 0, 0, 0, 0);
            looks = flat;
        }
        line = new SpotLine(points, looks, normal);
        path = found;
        firstStep = next;
        reached = new double[found.size()];
        stepDone = new double[door - next + (out != null ? i - door + 1 : 0)];
        int before = inside ? 1 : 0;                               // (the first stretch is the one it is in already)
        for (int k = 0; k < found.size(); k++) {
            reached[k] = line.mark(pointOf[k]);
            int step = found.get(k).stretch() - before;
            if (step >= 0) {
                if (k == 0 || found.get(k - 1).stretch() != found.get(k).stretch()) {
                    stepDone[step] = reached[k];
                }
                if (out == null && step == stepDone.length - 1) {
                    stepDone[step] = line.length();
                }
            }
        }
        if (out != null) {
            java.util.Arrays.fill(stepDone, door - next, stepDone.length, line.length());
        }
        fromOutside = !inside;
        toOutside = out != null;
        layFeet(ground);
        walked = 0;
        lane = inside ? Mth.clamp(aside.dot(right(0)), -room(), room()) : 0;
        greets = null;
        follows = null;
        startOff = ant.position().subtract(position(0));
        endOff = out == null ? Vec3.ZERO : outside(end, position(line.length()));
        route = r;
        return true;
    }

    /**
     * How far the soil is under the line, measured from it toward the feet, and before a step less and less, so that the way
     * up it is no steeper than {@link #FEET_STEEP} says (so never more than there really is). Where there is none it is
     * {@link #FEET}, and so it comes to be toward an end outside.
     */
    private void layFeet(CubeGround ground) {
        int n = (int) Math.ceil(line.length() / FEET_STEP) + 1;
        double[] free = new double[n];
        for (int i = 0; i < n; i++) {
            Vector3d at = line.at(i * FEET_STEP), up = line.up(i * FEET_STEP);
            double d = 0.05;
            while (d < FEET_MOST && !isSoil(ground, new Vector3d(at).fma(-d, up))) {
                d += 0.05;
            }
            for (double back = 0.025; d < FEET_MOST && back > 0.005; back /= 2) { // (d: always in the soil)
                d -= isSoil(ground, new Vector3d(at).fma(back - d, up)) ? back : 0;
            }
            double end = Math.min(fromOutside ? i : n, toOutside ? n - 1 - i : n) * FEET_STEP;
            free[i] = d >= FEET_MOST ? FEET : Math.min(d - 0.006, FEET + Math.max(0, end - BLEND));
        }
        double steep = FEET_STEP * (ant.bodyLength() <= 0 ? FEET_LEAST_STEEP : Mth.clamp(FEET_STEEP / ant.bodyLength(), FEET_LEAST_STEEP, FEET_MOST_STEEP));
        for (int i = 1; i < n; i++) {
            free[i] = Math.min(free[i], free[i - 1] + steep);
        }
        for (int i = n - 2; i >= 0; i--) {
            free[i] = Math.min(free[i], free[i + 1] + steep);
        }
        feet = new double[n];
        for (int i = 0; i < n; i++) {
            // (The least of three: a step's edge may lie between two of these places.)
            feet[i] = Math.min(free[i], Math.min(free[Math.max(0, i - 1)], free[Math.min(n - 1, i + 1)]));
        }
    }

    private static boolean isSoil(CubeGround ground, Vector3d v) {
        return Spots.isSoil(ground, Mth.floor(v.x * 4), Mth.floor(v.y * 4), Mth.floor(v.z * 4));
    }

    private double feet(double s) {
        double i = Mth.clamp(s / FEET_STEP, 0, feet.length - 1.0);
        int low = Math.min(feet.length - 1, (int) i), high = Math.min(feet.length - 1, low + 1);
        return Mth.lerp(i - low, feet[low], feet[high]);
    }

    private static boolean add(CellMap map, List<SpotPath.Stretch> stretches, Foothold f) {
        long way = Spots.named(map.ways(f.cell()), f.spot());
        stretches.add(new SpotPath.Stretch(f.cell().getX(), f.cell().getY(), f.cell().getZ(), way));
        return way != 0;
    }

    private static double near(double cubes) {
        return cubes <= NEAR ? cubes : Double.POSITIVE_INFINITY;
    }

    private static Direction side(BlockPos block, BlockPos outside) {
        return Direction.getNearest(outside.getX() - block.getX(), outside.getY() - block.getY(), outside.getZ() - block.getZ());
    }

    private static boolean door(CubeGround ground, int x, int y, int z, Direction d) {
        int at = d.getAxis().choose(x, y, z) & 3;
        return at == (d.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 3 : 0)
                && Spots.isFree(ground, x + d.getStepX(), y + d.getStepY(), z + d.getStepZ());
    }

    /** A quarter block outside the face (a spot is named by its lowest corner: toward west, down and north that is two cubes on). */
    private static Vector3d beyond(int x, int y, int z, Direction d) {
        int far = d.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1 : 2;
        return centre(x + far * d.getStepX(), y + far * d.getStepY(), z + far * d.getStepZ());
    }

    private static Vector3d centre(SpotPath.Step s) {
        return centre(s.x(), s.y(), s.z());
    }

    private static Vector3d vector(Direction d) {
        return new Vector3d(d.getStepX(), d.getStepY(), d.getStepZ());
    }

    /** Which way the back points of a body on this surface. */
    private static Vector3d back(Direction surface) {
        return vector(surface.getOpposite());
    }

    /** The line's place over a body that stands outside on a surface. */
    private Vector3d onSurface(Direction surface, Vector3d normal) {
        double half = surface.getAxis().isVertical() ? ant.getBbHeight() / 2.0 : ant.getBbWidth() / 2.0;
        return new Vector3d(normal).mul(FEET - half).add(ant.getX(), ant.getY() + ant.getBbHeight() / 2.0, ant.getZ());
    }

    /** Which way the body looks now. */
    private Vector3d forwardNow() {
        if (pose != null) {
            return new Vector3d(pose.forward);
        }
        Direction surface = ant.getNavigator().getSurface();
        double heading = Math.toRadians(ant.getNavigator().getHeading());
        if (surface.getAxis().isHorizontal()) {
            return vector(surface.getCounterClockWise()).mul(Math.sin(heading)).add(0, Math.cos(heading), 0);
        }
        double yaw = Math.toRadians(ant.getYRot());
        return new Vector3d(-Math.sin(yaw), 0, Math.cos(yaw));
    }

    /** From the last point on to {@code end}, in pieces of about a cube. */
    private static void to(List<SpotLine.Point> points, Vector3d end, @Nullable Vector3d up) {
        Vector3d from = points.getLast().at();
        int pieces = Math.max(1, (int) Math.ceil(from.distance(end) / 0.25 - 0.5));
        for (int k = 1; k <= pieces; k++) {
            points.add(new SpotLine.Point(new Vector3d(from).lerp(end, (double) k / pieces), k == pieces && pieces > 1 ? null : up));
        }
    }

    /** From where it stands to {@code o}, the place just outside the door. */
    private static void goIn(List<SpotLine.Point> points, Foothold at, Vector3d normal, Vector3d start, Vector3d o, Direction side) {
        if (at.isFloor() && side.getAxis().isHorizontal() && o.y > start.y + 0.05) {
            to(points, new Vector3d(o.x, start.y, o.z), null);      // a hole higher up: to the wall's foot, and up it
        } else if (at.isWall() && start.y > o.y - 0.1) {
            // From above or beside: in from the side of the hole, never head first over its upper edge.
            Vector3d along = vector(at.surface().getClockWise());
            double across = new Vector3d(start).sub(o).dot(along);
            Vector3d beside = new Vector3d(o).fma(across < 0 ? -APART : APART, along);
            if (start.y > o.y + 0.1) {
                to(points, new Vector3d(beside.x, start.y, beside.z), normal);
            }
            to(points, beside, normal);
        }
        to(points, o, at.isWall() ? normal : null);
    }

    /** From {@code o}, just outside the door, to where it stands outside. */
    private void goOut(List<SpotLine.Point> points, Foothold out, Foothold end, Route r, int step, Vector3d o, Direction side) {
        to(points, o, null);
        BlockPos cell = out.cell();
        double half = ant.getBbWidth() / 2.0;
        if (out.isWall()) {
            Vector3d normal = back(out.surface());
            if (o.y - AWAY > end.cell().getY() + 0.02) {
                to(points, new Vector3d(o).add(0, -AWAY, 0), null); // over the lower lip, head first down
            } else {
                Direction along = roomier(cell, o, half, out.surface().getClockWise(), null);
                to(points, new Vector3d(o).fma(AWAY, vector(along)), normal);
                endLying(points, normal);
            }
            return;
        }
        if (side.getAxis().isHorizontal()) {
            double floor = cell.getY() + FEET;
            if (o.y > floor + 0.05) {
                to(points, new Vector3d(o.x, floor, o.z), null);
            }
            to(points, new Vector3d(o.x, floor, o.z).fma(0.25, vector(side)), null);
            return;
        }
        // Out of a hole in a floor or a ceiling: over its edge, the way it goes on if there is room.
        Direction onward = null;
        if (step + 1 < r.size()) {
            Direction d = side(cell, r.step(step + 1).to().cell());
            onward = d.getAxis().isHorizontal() ? d : null;
        }
        Direction away = roomier(cell, o, half, Direction.EAST, onward);
        Direction other = roomier(cell, o, half, Direction.SOUTH, onward);
        Direction best = onward != null && (away == onward || other == onward) ? onward : room(cell, o, away) >= room(cell, o, other) ? away : other;
        Vector3d down = side == Direction.DOWN ? new Vector3d(0, -1, 0) : null;
        to(points, new Vector3d(o).fma(AWAY, vector(best)), down);
        if (down != null) {
            endLying(points, down);
        }
    }

    /** The line ends with the back this way (a last point that says nothing would turn the back up again). */
    private static void endLying(List<SpotLine.Point> points, Vector3d up) {
        points.set(points.size() - 1, new SpotLine.Point(points.getLast().at(), up));
    }

    private static double room(BlockPos cell, Vector3d o, Direction d) {
        double at = d.getAxis().choose(o.x - cell.getX(), 0, o.z - cell.getZ());
        return d.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1 - at : at;
    }

    /** Of the two ways along an axis the wanted one if it has room to stand beside the hole, else the one with more room. */
    private static Direction roomier(BlockPos cell, Vector3d o, double half, Direction one, @Nullable Direction wanted) {
        if (wanted != null && wanted.getAxis() == one.getAxis() && room(cell, o, wanted) >= AWAY + half) {
            return wanted;
        }
        return room(cell, o, one) >= room(cell, o, one.getOpposite()) ? one : one.getOpposite();
    }

    /** From the line's end to where the usual legs hold the foothold outside, pressed against its surface. */
    private Vec3 outside(Foothold out, Vec3 end) {
        BlockPos cell = out.cell();
        double half = ant.getBbWidth() / 2.0;
        Vec3 stand = switch (out.surface()) {
            case DOWN -> new Vec3(end.x, cell.getY() + EPS, end.z);
            case UP -> new Vec3(end.x, cell.getY() + 1 - ant.getBbHeight() - EPS, end.z);
            default -> {
                double y = Mth.clamp(end.y, cell.getY(), cell.getY() + 1 - ant.getBbHeight() - EPS);
                double out1 = 0.5 - half - EPS;
                yield out.surface().getAxis() == Direction.Axis.X
                        ? new Vec3(cell.getX() + 0.5 + out.surface().getStepX() * out1, y, end.z)
                        : new Vec3(end.x, y, cell.getZ() + 0.5 + out.surface().getStepZ() * out1);
            }
        };
        return stand.subtract(end);
    }

    // --- walking it ------------------------------------------------------------------------------------------------------

    /** Whether the line is walked to its end. */
    boolean isDone() {
        return walked >= line.length() - 1.0E-6;
    }

    /** Whether the line goes on to the end of the route's step number {@code step}. */
    boolean covers(int step) {
        return step - firstStep < stepDone.length;
    }

    /** Whether the route's step number {@code step} is walked. */
    boolean isPast(int step) {
        return walked >= stepDone[step - firstStep] - 1.0E-6;
    }

    /** Whether the body is inside the tunnel now, not on the line's piece outside before or after it. */
    boolean isInside() {
        return walked >= reached[0] - 1.0E-6 && walked <= reached[reached.length - 1] + 1.0E-6;
    }

    /** Whether something else moved the insect away from the line. */
    boolean isOff() {
        return place(walked).distanceToSqr(ant.position()) > OFF * OFF;
    }

    /** The insect's position {@code s} along, with what is left of where it stood before and what there is already of where it goes. */
    private Vec3 place(double s) {
        return position(s).add(startOff.scale(fade(s))).add(endOff.scale(fade(line.length() - s)));
    }

    /** Null while the spots just in front of it (and the one it is in) are still free; else which one is not. */
    @Nullable
    String blocked() {
        CubeGround ground = CutSoils.ground(ant.level());
        double ahead = walked + 0.5 + ant.getBbWidth();
        for (int k = 0; k < path.size(); k++) {
            if (reached[k] >= walked - 0.13 && reached[k] <= ahead) {
                SpotPath.Step s = path.get(k);
                if (!Spots.isSpot(ground, s.x(), s.y(), s.z())) {
                    return "the tunnel at cube " + s.x() + ", " + s.y() + ", " + s.z();
                }
            }
        }
        return null;
    }

    /** One tick along the line at the insect's climbing pace {@code climb} (blocks a tick): the motion to make. */
    Vec3 tick(double climb) {
        double half = ant.getBbHeight() / 2.0;
        if (turnFrom != null) {
            turnTicks++;
            double share = (double) turnTicks / turnLength;
            double angle = turnBy * share * share * (3 - 2 * share);
            float lead = (float) (Math.sin(Math.PI * share) * Math.signum(turnBy));
            Vector3d up = turnFrom.up;
            pose = new Pose(new Vector3d(turnFrom.forward).rotateAxis(angle, up.x, up.y, up.z), up, 0.7F * lead, 0, -0.5F * lead, 0);
            if (turnTicks >= turnLength) {
                turnFrom = null;
            }
            linePace = 0;
            note(false);
            return Vec3.ZERO;
        }
        // (Before the door it slows down on the last bit, it does not brake where the line begins.)
        climbNow = climb * Mth.clampedLerp(PACE, 1.0, (reached[0] - walked) / SLOWING - 0.5);
        mind();
        double pace = share * climbNow;
        // The feet's pace is what is seen, and the line's middle is half a tunnel above them: over an edge they hardly
        // move while the body tips, in a corner they go the longer way round.
        double feet = low(walked + pace, half).distance(low(walked, half));
        double go = pace * Mth.clamp(pace / Math.max(1.0E-6, feet), 0.2, 1.3);
        while (go > 0.1 * pace && place(walked + go).distanceTo(place(walked)) > 1.3 * pace) {
            go *= 0.8;                          // (a sharp corner just past where that looked)
        }
        double s = Math.min(line.length(), walked + go);
        linePace = s - walked;                  // (over an edge she hardly goes on: the one behind must not climb into her)
        walked = s;
        double stepped = sidestep(pace > 0 ? Math.min(TO_SIDE, 0.6 * pace) : 0);
        double length = ant.bodyLength() > 0 ? ant.bodyLength() : ant.getBbWidth();
        Vector3d up = line.up(s);
        Vector3d here = low(s, half), front = low(s + CHEST * length, half);
        Vector3d chest = direction(here, front, s);
        Vector3d head = direction(front, low(s + HEAD * length, half), s + CHEST * length);
        Vector3d tail = direction(low(s - GASTER * length, half), here, s);
        if (stepped != 0) {                     // (it looks where it goes: a little to the side it changes to)
            chest.fma(stepped / Math.max(pace, 1.0E-6), right(s)).normalize();
        }
        up.fma(-up.dot(chest), chest);
        up = up.lengthSquared() < 1.0E-6 ? line.up(s) : up.normalize();
        // (A new line may set off another way than the body lies: it turns there in a few ticks, never in one.)
        Quaterniond was = frame(pose.forward, pose.up), now = frame(chest, up);
        double turn = 2 * Math.acos(Math.min(1.0, Math.abs(was.dot(now))));
        if (turn > MOST_TURN) {
            was.slerp(now, MOST_TURN / turn);
            chest = was.transform(new Vector3d(0, 0, 1));
            up = was.transform(new Vector3d(0, 1, 0));
        }
        Vector3d left = new Vector3d(up).cross(chest);
        pose = new Pose(chest, up, yaw(head, chest, left, MOST_NECK), pitch(head, up, MOST_NECK),
                yaw(tail, chest, left, MOST_GASTER), pitch(tail, up, MOST_GASTER));
        feetNow = feet(s);
        aside = aside(s);
        note(false);
        return place(s).subtract(ant.position());
    }

    // --- the others ------------------------------------------------------------------------------------------------------

    private double wide(AbstractAntEntity one) {
        return Math.max(one.getBbWidth(), LEGS_WIDE * one.bodyLength());
    }

    /** How far from the middle it can keep with its feet still off the walls. */
    private double room() {
        return room(ant);
    }

    private double room(AbstractAntEntity one) {
        return Math.max(0, FEET - wide(one) / 2);
    }

    /** How far to its side it goes for this one to pass: half of what both need, more where the other one has not the room. */
    private double sideFor(AbstractAntEntity other) {
        double need = (wide(ant) + wide(other)) / 2 + GAP;
        return Mth.clamp(need / 2, Math.min(room(), need - room(other)), room());
    }

    private void note(boolean rests) {
        TunnelCrowd.of(ant.level()).note(new TunnelCrowd.Body(this, ant, middle(), new Vector3d(pose.forward), new Vector3d(pose.up),
                linePace, lane, rests), ant.level().getGameTime());
    }

    /** A step to the side it wants to be on, {@code most} blocks at most; back to the middle it takes its time. */
    private double sidestep(double most) {
        double step = Mth.clamp(wantedLane - lane, -most, most);
        if (Math.abs(wantedLane) < Math.abs(lane)) {
            step = Mth.clamp(step, -TO_MIDDLE, TO_MIDDLE);
        }
        lane += step;
        return step;
    }

    /**
     * Looks at the others ahead of it and beside it on its line. One that comes toward it: each keeps to its own right, and
     * they greet in passing. One ahead that goes the same way: it stays behind. One that rests there: past it on the left,
     * once nobody comes.
     */
    private void mind() {
        long now = ant.level().getGameTime();
        wantedLane = 0;
        share = 1;
        follows = null;
        if (greets != null && now >= greetsUntil) {
            greets = null;
        }
        List<TunnelCrowd.Body> near = TunnelCrowd.of(ant.level()).near(ant, line.at(walked), AHEAD + 0.2, now);
        if (near.isEmpty()) {
            held = 0;
            return;
        }
        Vector3d up = line.up(walked), right = right(walked);
        double comes = Double.POSITIVE_INFINITY, resting = Double.POSITIVE_INFINITY, pass = 0;
        for (TunnelCrowd.Body other : near) {
            double both = (ant.bodyLength() + other.ant().bodyLength()) / 2;
            double at = along(other.middle(), both);
            if (Double.isNaN(at) || other.up().dot(line.up(walked + at)) < -0.5) {
                continue;                       // (in another tunnel, too far, or on the opposite wall of a shaft)
            }
            Vector3d ahead = line.at(walked + at + 0.05).sub(line.at(walked + at - 0.05)).normalize();
            if (other.forward().dot(ahead) < 0) {
                comes = at > 0 && !other.rests() ? Math.min(comes, at - both) : comes;
                boolean sameSide = new Vector3d(other.forward()).cross(other.up()).dot(right) > 0.3 && Math.abs(at) < both;
                double side = sideFor(other.ant());
                wantedLane = Math.max(wantedLane, side);
                if (sameSide && other.ant().getId() < ant.getId()) {
                    wantedLane = -side;         // (rolling over in a shaft their rights may be one side)
                }
                if (at > 0) {
                    if (!other.rests() && at < TOUCH * 2 * both + BEFORE_TOUCH) {
                        greet(other, near.size() == 1, now);
                    }
                    if (other.ant() == greets) {
                        boolean touching = at <= TOUCH * 2 * both;
                        share = Math.min(share, touching && stands > 0 ? 0 : SLOW);
                        stands -= touching ? 1 : 0;
                    }
                    if (other.lane() < -0.02 && at < both + 0.12) {
                        share = 0;              // (it is on its way past one that rests: it goes first)
                    }
                }
            } else if (other.rests()) {
                if (at > -both) {
                    resting = Math.min(resting, at - both);
                    pass = Math.max(pass, sideFor(other.ant()));
                }
            } else if (isBehind(other, at, both)) {
                double gap = at - both - GAP;
                if (gap < 0.06) {
                    follows = other.ant();
                    double own = Math.max(1.0E-6, climbNow);
                    share = Math.min(share, Math.max(0, (other.pace() + 0.25 * Math.min(gap, 0.06)) / own));
                }
            }
        }
        if (pass > 0) {
            if (resting < 0 || comes > AHEAD - 0.2) {
                wantedLane = -pass;
            } else if (resting < 0.08) {
                share = 0;                      // (somebody comes: behind the resting one until it is past)
            }
        }
        // No wait hangs on another's doing for ever: held up too long it goes on, whoever is in the way.
        held = share < 0.1 ? held + 1 : Math.max(0, held - 1);
        if (held > MOST_HELD) {
            pushes = PUSHES_ON;
            held = 0;
        }
        if (pushes > 0) {
            pushes--;
            share = 1;
        }
    }

    /**
     * Whether it is behind this one, which goes the same way {@code at} blocks further on. Side by side in a bend each may
     * have the other in front of it; then never both: the one that already waits for this one stays the one behind.
     */
    private boolean isBehind(TunnelCrowd.Body other, double at, double both) {
        TunnelWalk its = other.walk();
        if (its.follows == ant) {
            return false;
        }
        double me = its.line == null ? Double.NaN : its.along(line.at(walked), both);
        double ahead = Double.isNaN(me) ? at : (at - me) / 2;
        return ahead > 0.03 || ahead > -0.03 && other.ant().getId() < ant.getId();
    }

    /** How far along its line from here (behind: negative) this place is; NaN if it is not on it or not near. */
    private double along(Vector3d place, double behind) {
        double best = OTHER_TUNNEL * OTHER_TUNNEL * 2, at = Double.NaN;
        for (double d = -behind; d <= AHEAD; d += 0.125) {
            double far = line.at(walked + d).distanceSquared(place);
            if (far < best) {
                best = far;
                at = d;
            }
        }
        if (Double.isNaN(at)) {
            return at;
        }
        Vector3d on = line.at(walked + at);
        at += Mth.clamp(new Vector3d(place).sub(on).dot(line.at(walked + at + 0.05).sub(line.at(walked + at - 0.05)).normalize()), -0.125, 0.125);
        return line.at(walked + at).distance(place) > OTHER_TUNNEL ? Double.NaN : at;
    }

    /** The two of them greet, each as its kind does: with nobody else near they stop for it. Whoever feels the other first says so for both. */
    private void greet(TunnelCrowd.Body other, boolean quiet, long now) {
        TunnelWalk its = other.walk();
        if (greets != null || its.greets != null || its.line == null || its.pose == null
                || knows == other.ant().getId() && now - knownAt < KNOWN) {
            return;
        }
        quiet &= TunnelCrowd.of(ant.level()).near(other.ant(), other.middle(), AHEAD, now).size() <= 1;
        int stop = Math.min(ant.greetInPassing(other.ant(), quiet), other.ant().greetInPassing(ant, quiet));
        greetNow(other.ant(), quiet ? stop : 0, now);
        its.greetNow(ant, quiet ? stop : 0, now);
    }

    private void greetNow(AbstractAntEntity other, int stop, long now) {
        greets = other;
        stands = stop;
        greetsUntil = now + MOST_HELD;
        knows = other.getId();
        knownAt = now;
    }

    /** Resting in a tunnel: the motion that makes room for one that comes by, a few steps to its right. */
    Vec3 makeRoom() {
        linePace = 0;
        wantedLane = lane;                      // (nobody: it stays where it is)
        Vector3d here = middle(), right = new Vector3d(pose.forward).cross(pose.up);
        for (TunnelCrowd.Body other : TunnelCrowd.of(ant.level()).near(ant, here, AHEAD, ant.level().getGameTime())) {
            Vector3d to = new Vector3d(other.middle()).sub(here);
            if (other.up().dot(pose.up) < -0.5) {
                continue;
            }
            if (!other.rests()) {
                wantedLane = Math.max(wantedLane, sideFor(other.ant()));
            } else if (to.length() < (ant.bodyLength() + other.ant().bodyLength()) / 2 && other.ant().getId() < ant.getId()) {
                // Two that rest in one place: to the side the other one is not on.
                double its = other.lane() * new Vector3d(other.forward()).cross(other.up()).dot(right);
                wantedLane = its > 0 ? -sideFor(other.ant()) : sideFor(other.ant());
            }
        }
        double step = sidestep(TO_SIDE);
        // (After loading it takes where it lies for the middle: so it looks whether there is room.)
        Vector3d beside = new Vector3d(here).add(aside).fma(0.05 - feetNow, pose.up).fma(step + Math.copySign(ant.getBbWidth() / 2, step), right);
        if (step != 0 && isSoil(CutSoils.ground(ant.level()), beside)) {
            lane -= step;
            step = 0;
        }
        Vec3 motion = new Vec3(right.x * step, right.y * step, right.z * step);
        note(true);
        aside.add(motion.x, motion.y, motion.z);
        return motion;
    }

    private static Quaterniond frame(Vector3d forward, Vector3d up) {
        return new Quaterniond().setFromNormalized(new Matrix3d(new Vector3d(up).cross(forward), up, forward));
    }

    private static double fade(double from) {
        double x = Mth.clamp(from / BLEND, 0.0, 1.0);
        return 1 - x * x * (3 - 2 * x);
    }

    /** The middle of the body {@code s} along. */
    private Vector3d low(double s, double half) {
        return line.at(s).fma(half - feet(s), line.up(s));
    }

    private Vector3d direction(Vector3d from, Vector3d to, double s) {
        Vector3d d = new Vector3d(to).sub(from);
        return d.lengthSquared() > 1.0E-6 ? d.normalize() : line.at(s + 0.05).sub(line.at(s - 0.05)).normalize();
    }

    /** How far {@code v} points to the left of the chest (radians). */
    private static float yaw(Vector3d v, Vector3d chest, Vector3d left, double most) {
        return (float) Mth.clamp(Math.atan2(v.dot(left), v.dot(chest)), -most, most);
    }

    /** How far {@code v} points up from the chest's own level (radians). */
    private static float pitch(Vector3d v, Vector3d up, double most) {
        return (float) Mth.clamp(Math.asin(Mth.clamp(v.dot(up), -1.0, 1.0)), -most, most);
    }
}

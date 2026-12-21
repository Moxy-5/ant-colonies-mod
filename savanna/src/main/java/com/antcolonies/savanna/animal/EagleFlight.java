package com.antcolonies.savanna.animal;

import com.antcolonies.colony.LandReady;
import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The martial eagle's legs in the air (2026-11-29, {@code docs/plans/martial-eagle-game.md}): flight the game places, not
 * Minecraft's physics (no gravity, no pathfinder, no bumping), one place a tick from its velocity. Its mind says where to
 * go ({@link EagleMind}); this says how:
 * <ul>
 * <li><b>Free flight</b> ({@link #steer}): turned toward a point at most a few degrees a tick, its speed and its climb or
 * sink eased toward what is asked. Soaring in a thermal is free flight toward a point ahead on its circle. It looks
 * ahead as it goes (2026-12-21): with a block in its way it turns hard aside, or lifts, till its way is clear again.</li>
 * <li><b>A planned flight</b> ({@link #plan}, {@link #follow}): one smooth curve (a cubic Bezier) from where it is, going
 * its way, to where it must be, going the way it must go there, flown at a speed that speeds up from its own, holds its
 * cruise and slows to the end's ({@link #ACCEL}, {@link #BRAKE}); planned only when clear of blocks along its whole length
 * (leaves allowed near the end, for a perch in a crown) and turning no faster than {@link #MAX_TURN}. The stoop on a hare
 * and the glide in to land are planned flights: each ends exactly where and how its next part begins.</li>
 * <li><b>Pushed</b> ({@link #push}): a velocity set by its mind (a takeoff's spring, a landing's last settle).</li>
 * </ul>
 * Its heading follows its way over the ground. Every number my pick.
 */
final class EagleFlight {
    /** Along a planned flight it speeds up and slows down at most this much a tick (blocks a tick, each tick). */
    static final double ACCEL = 0.02, BRAKE = 0.012;
    /** A planned flight turns no faster than this (degrees a tick). */
    static final double MAX_TURN = 9.0;
    /** Free flight: its speed changes at most this much a tick, its climb and sink at most these, eased this much a tick. */
    static final double SPEED_STEP = 0.01, CLIMB = 0.09, SINK = 0.14, CLIMB_STEP = 0.008;
    /**
     * A plan's curve is measured in this many pieces, and checked clear at least this many points, and at most this far
     * apart (blocks; 2026-11-30: 40 points on a long curve were over a block apart, and a flight home past a crown slipped
     * a leaf's corner between two of them).
     */
    private static final int PIECES = 64, CHECKS = 40;
    private static final double CHECK_EVERY = 0.25;
    /** Near a plan's end leaves do not block it (blocks): a perch sits in a crown. */
    private static final double LEAVES_NEAR_END = 3.0;

    private final MartialEagleEntity e;
    private Vec3 velocity = Vec3.ZERO;
    @Nullable
    private Curve curve;
    private double along;
    /** The planned flight's step each tick (blocks), worked out when it is planned, and the next one's number. */
    private double[] steps = new double[0];
    private int step;

    EagleFlight(MartialEagleEntity e) {
        this.e = e;
    }

    Vec3 velocity() {
        return velocity;
    }

    /** Stopped where it is (perched, landed, placed by a duet): no velocity, no plan. */
    void stop() {
        velocity = Vec3.ZERO;
        curve = null;
        e.setDeltaMovement(Vec3.ZERO);
    }

    // --- free flight ----------------------------------------------------------------------------------------------------

    /**
     * Free flight looks this many ticks ahead of it (about 11 to 14 blocks; a whole hard circle), and dodges with turns of
     * this many degrees a tick (a circle about 4 blocks across), its climb changing this much a tick.
     */
    private static final int LOOK = 45;
    private static final double DODGE_TURN = 8.0, DODGE_CLIMB_STEP = 0.03;
    /** The side it last dodged to (-1 left, 1 right): it goes on round that side, not left and right by turns. */
    private int dodgeSide = 1;

    /** One tick of free flight toward a point: turned at most {@code turn} degrees, its speed eased toward {@code speed}. */
    void steer(Vec3 aim, double speed, double turn) {
        steer(aim, speed, turn, false);
    }

    /**
     * The same, {@code skims}: low over the ground on purpose (a strike), never sinking into it.
     * <p>
     * It looks where this way takes it over the next {@link #LOOK} ticks (BUGS 539, 682 and review R13-12, 2026-12-21: free
     * flight never looked, and flew through trunks, walls and slopes wherever its mind steered it low). Clear: it goes as
     * asked. A block in the way: of lifting over it and turning hard to either side (as it sinks or climbs, climbing, or
     * level) it takes the one clear the longest, and asks again next tick, so it goes round the thing and on. A hard circle
     * looked at whole and clear stays clear while it flies it, so with room to circle it never comes into a block.
     */
    void steer(Vec3 aim, double speed, double turn, boolean skims) {
        Step go = next(e.position(), velocity, e.getYRot(), aim, speed, turn, 0, Double.NaN, skims);
        if (clearFor(aim, speed, turn, 0, Double.NaN, skims) < LOOK && openAt(e.position())) {
            int best = -1;
            int[] sides = {0, dodgeSide, dodgeSide, dodgeSide, -dodgeSide, -dodgeSide, -dodgeSide};
            double[] climbs = {CLIMB, Double.NaN, CLIMB, 0.0, Double.NaN, CLIMB, 0.0};
            for (int i = 0; i < sides.length && best < LOOK; i++) {
                int clear = clearFor(aim, speed, turn, sides[i], climbs[i], skims);
                if (clear > best) {
                    best = clear;
                    go = next(e.position(), velocity, e.getYRot(), aim, speed, turn, sides[i], climbs[i], skims);
                    if (sides[i] != 0) {
                        dodgeSide = sides[i];
                    }
                }
            }
        }
        velocity = go.velocity;
        curve = null;
        move(go.yaw);
    }

    /** A tick of free flight: its velocity and its heading after it. */
    private record Step(Vec3 velocity, float yaw) {}

    /**
     * The next tick of free flight from {@code at}: toward the aim ({@code side} 0), or turning hard to a side; its climb
     * eased toward the aim's height ({@code climb} NaN) or, faster, toward the climb given.
     */
    private Step next(Vec3 at, Vec3 v, float yaw, Vec3 aim, double speed, double turn, int side, double climb, boolean skims) {
        double dx = aim.x - at.x, dz = aim.z - at.z;
        if (side != 0) {
            yaw += (float) (side * DODGE_TURN);
        } else if (dx * dx + dz * dz > 1.0E-4) {
            yaw = Mth.approachDegrees(yaw, yawOf(dx, dz), (float) turn);
        }
        double hs = Math.hypot(v.x, v.z);
        hs += Mth.clamp(speed - hs, -SPEED_STEP, SPEED_STEP);
        double vy;
        if (Double.isNaN(climb)) {
            double want = Mth.clamp((aim.y - at.y) * 0.06, -SINK, CLIMB);
            vy = v.y + Mth.clamp(want - v.y, -CLIMB_STEP, CLIMB_STEP);
        } else {
            vy = v.y + Mth.clamp(climb - v.y, -DODGE_CLIMB_STEP, DODGE_CLIMB_STEP);
        }
        if (skims && vy < 0.0) {
            vy = Math.min(0.0, Math.max(vy, floorUnder(at) + 0.05 - at.y));
        }
        float r = yaw * Mth.DEG_TO_RAD;
        return new Step(new Vec3(-Mth.sin(r) * hs, vy, Mth.cos(r) * hs), yaw);
    }

    /** How many ticks of this way of flying are clear of blocks, up to {@link #LOOK}. */
    private int clearFor(Vec3 aim, double speed, double turn, int side, double climb, boolean skims) {
        Vec3 at = e.position(), v = velocity;
        float yaw = e.getYRot();
        for (int i = 1; i <= LOOK; i++) {
            Step n = next(at, v, yaw, aim, speed, turn, side, climb, skims);
            v = n.velocity;
            yaw = n.yaw;
            at = at.add(v);
            if ((i <= 8 || i % 2 == 0 || v.lengthSqr() > 0.09) && !openAt(at)) {
                return i - 1;
            }
        }
        return LOOK;
    }

    /** Whether its box with its feet here is clear of blocks (over the land's highest things: at once; not loaded: yes). */
    private boolean openAt(Vec3 feet) {
        Level level = e.level();
        double w = e.getBbWidth() * 0.5;
        boolean over = true;
        for (int i = 0; i < 4; i++) {
            int x = Mth.floor(feet.x + (i % 2 == 0 ? -w : w)), z = Mth.floor(feet.z + (i < 2 ? -w : w));
            if (!LandReady.at(level, new BlockPos(x, Mth.floor(feet.y), z))) {
                return true;
            }
            over = over && feet.y >= level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) + 1;   // (a fence stands half a block over its own)
        }
        return over || clearAt(level, e, feet, false);
    }

    /** The top of the first thing that stops a body at or under these feet, within 8 blocks (else 8 under them). */
    double floorUnder(Vec3 feet) {
        Level level = e.level();
        BlockPos.MutableBlockPos p = BlockPos.containing(feet.x, feet.y + 0.02, feet.z).mutable();
        if (LandReady.at(level, p)) {
            for (int i = 0; i <= 8; i++) {
                VoxelShape shape = level.getBlockState(p).getCollisionShape(level, p);
                if (!shape.isEmpty()) {
                    return p.getY() + shape.max(net.minecraft.core.Direction.Axis.Y);
                }
                p.move(0, -1, 0);
            }
        }
        return feet.y - 8.0;
    }

    /**
     * The way nearest to {@code wish} (level) that a takeoff from here has clear before it: about 4 blocks out, rising
     * {@code rise}; the wish itself when none is.
     */
    Vec3 clearWay(Vec3 wish, double rise) {
        for (int i = 0; i < 12; i++) {
            Vec3 way = wish.yRot((i % 2 == 0 ? -1 : 1) * ((i + 1) / 2) * 30.0F * Mth.DEG_TO_RAD);
            boolean clear = true;
            for (double d = 0.5; d <= 4.0 && clear; d += 0.5) {
                clear = openAt(e.position().add(way.x * d, rise * d / 4.0, way.z * d));
            }
            if (clear) {
                return way;
            }
        }
        return wish;
    }

    /** One tick at a set velocity (its heading its way over the ground, or kept when it hardly moves across it). */
    void push(Vec3 v) {
        velocity = v;
        curve = null;
        move(v.x * v.x + v.z * v.z > 1.0E-5 ? yawOf(v.x, v.z) : e.getYRot());
    }

    /** Set at a place, facing its way (a landing's settle, a perch), its velocity what it moved. */
    void placeAt(Vec3 at, float yaw) {
        velocity = at.subtract(e.position());
        curve = null;
        e.setPos(at.x, at.y, at.z);
        face(yaw);
        e.setDeltaMovement(velocity);
    }

    // --- a planned flight -----------------------------------------------------------------------------------------------

    /**
     * Plans one smooth flight from where it is, going its way, to {@code end} going {@code endVelocity} (blocks a tick) there,
     * cruising at most {@code cruise}. False (and nothing planned) when the curve would cross blocks (leaves allowed near
     * its end when {@code leavesNearEnd}) or turn too fast.
     * <p>
     * Its speed is worked out tick by tick when it is planned ({@link #steps}): speeding up from its own, cruising, braking
     * to the end's, each tick's step the speed at that step's end; then every step is scaled alike (by a hair under 1) so
     * the steps add up to the curve's length exactly. So it reaches the end on a whole tick, going the end's speed, with no
     * short last step (the stoop flies into its duet at the duet's own speed).
     */
    boolean plan(Vec3 end, Vec3 endVelocity, double cruise, boolean leavesNearEnd) {
        Vec3 p0 = e.position();
        double gap = p0.distanceTo(end);
        if (gap < 0.5) {
            return false;
        }
        Vec3 d0 = velocity.lengthSqr() > 1.0E-4 ? velocity.normalize() : forward();
        double v0 = Math.max(velocity.length(), 0.05), v1 = endVelocity.length();
        Vec3 d1 = v1 > 1.0E-6 ? endVelocity.scale(1.0 / v1) : end.subtract(p0).normalize();
        Curve c = new Curve(p0, p0.add(d0.scale(gap / 3.0)), end.subtract(d1.scale(gap / 3.0)), end);
        double top = Math.max(cruise, Math.max(v0, v1));
        // turning no faster than MAX_TURN degrees a tick at the speed it flies each piece
        for (int i = 1; i < PIECES; i++) {
            double s = c.lengths[i];
            double v = speedAt(s, c.total, v0, top, v1);
            Vec3 a = c.tangent((i - 1) / (double) PIECES), b = c.tangent((i + 1) / (double) PIECES);
            double ds = c.lengths[i + 1] - c.lengths[i - 1];
            if (ds <= 1.0E-6) {
                continue;
            }
            double turn = Math.toDegrees(Math.acos(Mth.clamp(a.dot(b), -1.0, 1.0))) / ds * v;
            if (turn > MAX_TURN) {
                return false;
            }
        }
        int checks = Math.max(CHECKS, (int) Math.ceil(c.total / CHECK_EVERY));
        for (int i = 1; i <= checks; i++) {
            double s = c.total * i / checks;
            if (!clearAt(e.level(), e, c.at(s), leavesNearEnd && c.total - s < LEAVES_NEAR_END)) {
                return false;
            }
        }
        curve = c;
        along = 0.0;
        steps = steps(c.total, v0, top, v1);
        step = 0;
        return true;
    }

    /** A planned flight's steps (see {@link #plan}). */
    static double[] steps(double total, double v0, double cruise, double v1) {
        java.util.ArrayList<Double> list = new java.util.ArrayList<>();
        double s = 0.0, sum = 0.0;
        while (s < total - 1.0E-9) {
            double v = speedAt(s, total, v0, cruise, v1);
            v = speedAt(s + v, total, v0, cruise, v1);     // the speed at the step's end
            list.add(v);
            s += v;
            sum += v;
        }
        double k = sum > 0.0 ? total / sum : 1.0;
        double[] out = new double[list.size()];
        for (int i = 0; i < out.length; i++) {
            out[i] = list.get(i) * k;
        }
        return out;
    }

    boolean planned() {
        return curve != null;
    }

    /** How far it has left to fly on its plan (blocks; 0 with none). */
    double left() {
        return curve == null ? 0.0 : curve.total - along;
    }

    /** One tick of its planned flight: true once it is at the plan's end (the plan then over). */
    boolean follow() {
        Curve c = curve;
        if (c == null) {
            return true;
        }
        boolean last = step >= steps.length - 1;
        double next = last ? c.total : Math.min(c.total, along + steps[step]);
        step++;
        Vec3 from = c.at(along), to = c.at(next);
        along = next;
        velocity = to.subtract(from);
        e.setPos(to.x, to.y, to.z);
        if (velocity.x * velocity.x + velocity.z * velocity.z > 1.0E-6) {
            face(yawOf(velocity.x, velocity.z));
        }
        e.setDeltaMovement(velocity);
        if (along >= c.total - 1.0E-6) {
            curve = null;
            return true;
        }
        return false;
    }

    /** Its speed at s along a flight of this length: speeding up from v0, cruising, slowing to v1 at its end. */
    private static double speedAt(double s, double total, double v0, double cruise, double v1) {
        double up = Math.sqrt(v0 * v0 + 2.0 * ACCEL * s);
        double down = Math.sqrt(v1 * v1 + 2.0 * BRAKE * Math.max(0.0, total - s));
        return Math.max(0.02, Math.min(cruise, Math.min(up, down)));
    }

    // --- helpers --------------------------------------------------------------------------------------------------------

    private void move(float yaw) {
        e.setPos(e.getX() + velocity.x, e.getY() + velocity.y, e.getZ() + velocity.z);
        face(yaw);
        e.setDeltaMovement(velocity);
    }

    private void face(float yaw) {
        e.setYRot(yaw);
        e.yBodyRot = yaw;
        e.yHeadRot = yaw;
    }

    /** The way it faces, level. */
    Vec3 forward() {
        float r = e.getYRot() * Mth.DEG_TO_RAD;
        return new Vec3(-Mth.sin(r), 0.0, Mth.cos(r));
    }

    /** Minecraft's yaw for a way over the ground. */
    static float yawOf(double dx, double dz) {
        return (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
    }

    /**
     * Whether its box with its feet at this point is clear of blocks (in loaded land); leaves do not count when
     * {@code leavesOk}.
     */
    static boolean clearAt(Level level, MartialEagleEntity e, Vec3 feet, boolean leavesOk) {
        double w = e.getBbWidth() * 0.5 - 0.02, h = e.getBbHeight() - 0.02;
        AABB box = new AABB(feet.x - w, feet.y + 0.02, feet.z - w, feet.x + w, feet.y + h, feet.z + w);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = Mth.floor(box.minX); x <= Mth.floor(box.maxX); x++) {
            for (int y = Mth.floor(box.minY); y <= Mth.floor(box.maxY); y++) {
                for (int z = Mth.floor(box.minZ); z <= Mth.floor(box.maxZ); z++) {
                    p.set(x, y, z);
                    if (!LandReady.at(level, p)) {
                        return false;
                    }
                    BlockState state = level.getBlockState(p);
                    if (state.isAir() || leavesOk && EagleMind.leaves(state)) {
                        continue;
                    }
                    VoxelShape shape = state.getCollisionShape(level, p);
                    if (shape.isEmpty()) {
                        continue;
                    }
                    for (AABB part : shape.toAabbs()) {
                        if (part.move(x, y, z).intersects(box)) {
                            return false;
                        }
                    }
                }
            }
        }
        return true;
    }

    /** A cubic Bezier, measured along its length. */
    static final class Curve {
        final Vec3 p0, p1, p2, p3;
        final double[] lengths = new double[PIECES + 1];
        final double total;

        Curve(Vec3 p0, Vec3 p1, Vec3 p2, Vec3 p3) {
            this.p0 = p0;
            this.p1 = p1;
            this.p2 = p2;
            this.p3 = p3;
            Vec3 last = p0;
            double sum = 0.0;
            for (int i = 1; i <= PIECES; i++) {
                Vec3 q = point(i / (double) PIECES);
                sum += q.distanceTo(last);
                lengths[i] = sum;
                last = q;
            }
            total = sum;
        }

        Vec3 point(double t) {
            double u = 1.0 - t;
            double a = u * u * u, b = 3.0 * u * u * t, c = 3.0 * u * t * t, d = t * t * t;
            return new Vec3(a * p0.x + b * p1.x + c * p2.x + d * p3.x, a * p0.y + b * p1.y + c * p2.y + d * p3.y,
                    a * p0.z + b * p1.z + c * p2.z + d * p3.z);
        }

        /** Its way (a unit vector) at t. */
        Vec3 tangent(double t) {
            t = Mth.clamp(t, 0.0, 1.0);
            double u = 1.0 - t;
            Vec3 d = p1.subtract(p0).scale(3.0 * u * u).add(p2.subtract(p1).scale(6.0 * u * t)).add(p3.subtract(p2).scale(3.0 * t * t));
            return d.lengthSqr() < 1.0E-12 ? p3.subtract(p0).normalize() : d.normalize();
        }

        /** The point s blocks along it. */
        Vec3 at(double s) {
            if (s <= 0.0) {
                return p0;
            }
            if (s >= total) {
                return p3;
            }
            int lo = 0, hi = PIECES;
            while (hi - lo > 1) {
                int mid = (lo + hi) >>> 1;
                if (lengths[mid] <= s) {
                    lo = mid;
                } else {
                    hi = mid;
                }
            }
            double piece = lengths[hi] - lengths[lo];
            double f = piece <= 1.0E-9 ? 0.0 : (s - lengths[lo]) / piece;
            return point((lo + f) / PIECES);
        }
    }
}

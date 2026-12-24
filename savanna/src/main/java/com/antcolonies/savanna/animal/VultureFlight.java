package com.antcolonies.savanna.animal;

import java.util.Comparator;
import java.util.List;

import javax.annotation.Nullable;

import com.antcolonies.colony.LandReady;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The vulture in the air ({@code docs/plans/vulture.md}; every number my pick): its flock's kettle, and how it flies. One
 * place a tick, set by this class (no gravity, no pathfinder): it turns a few degrees a tick toward a point and eases its
 * speed and its climb. A few reads of Minecraft's height map a tick keep it over the land: it is never set lower than the
 * top of the column it flies into, and it turns back before land that is not loaded and ticking.
 * <p>
 * <b>The kettle:</b> of the vultures within {@link #FLOCK} blocks the one with the lowest entity id leads: it alone picks
 * the middle they all circle (a carcass when it knows one, else a place near home, a new one every minute or two) and looks
 * for carcasses; the others copy it. Each has its own ring and height by its place in the flock, so they never meet.
 */
final class VultureFlight {
    /** On its feet; crouching and springing up; circling; spiralling down over its spot; on its last curve in. */
    enum Phase { GROUND, TAKING_OFF, SOARING, COMING_DOWN, LANDING }

    /** Vultures this near are one flock, and a carcass is seen this far off (blocks). */
    static final double FLOCK = 72.0, CARCASS_REACH = 96.0;
    /** The kettle: the first bird's ring and height over the ground, and each next bird's more (blocks). */
    static final double RING = 12.0, RING_MORE = 2.0, HEIGHT = 28.0, HEIGHT_MORE = 2.5;
    /** Its speeds circling and on its way (blocks a tick: 5 and 6 a second), and its turn (degrees a tick). */
    static final double SOAR_SPEED = 0.25, GO_SPEED = 0.3;
    static final float TURN = 4.0F;
    private static final double SPEED_STEP = 0.01, CLIMB = 0.09, SINK = 0.14, CLIMB_STEP = 0.008;
    /** It looks this far ahead for land that is not there yet (blocks). */
    private static final double LOOK = 10.0;
    /** Over a carcass the first comes down after this long, each next bird this much later (ticks). */
    static final int WAIT = 300, WAIT_MORE = 120;
    /** Once a hunter has left its meal the others stay up this much longer (ticks): a starving one goes first. */
    static final int AFTER_KEPT = 150;
    /** A starving one waits this much farther off than it gives way to a hunter (blocks). */
    static final double WAIT_ROOM = 2.5;
    /** The takeoff's push (its clip's tick 6, after the blend); the landing clip starts this long before touchdown. */
    private static final int SPRING = VultureEntity.BLEND + 6, FLARE = VultureEntity.BLEND + 14;
    /** It starts its last curve in from about this high over its spot, circling it at this ring (blocks). */
    private static final double OVER_SPOT = 8.0, SPOT_RING = 11.0;

    private final VultureEntity v;
    private Phase phase = Phase.GROUND;
    private Vec3 velocity = Vec3.ZERO;
    /** Its turn, eased (degrees a tick, + to its right), and the heading it was turned from. */
    private double turning;
    private float lastYaw;
    /** At the edge of the loaded land it flies this way till then. */
    private float backYaw;
    private int backUntil;

    /** The kettle: its middle, the land's top there, which way round, and its own place in the flock. */
    @Nullable
    private Vec3 centre;
    private double centreTop;
    private int way = 1, rank;
    private int centreUntil;
    /** The flock's carcass, and since when it is circled (game time; -1: not over it yet). */
    @Nullable
    private RemainsEntity carcass;
    private long overSince = -1;
    /** The carcasses one of its flock found no way to, left out for a while (review R20-83). */
    private final GivenUp noWay = new GivenUp();
    /** In the air it comes down to perch after this (its tick). */
    int boutUntil;
    /** Whether someone it gives way to is at the carcass, as last looked at, and when it last was so (its ticks). */
    private boolean kept;
    private int keptLooked = -100, keptLast = -10000;

    /** A takeoff's way; a landing's spot, whether it is for a meal, and its last curve. */
    private Vec3 off = Vec3.ZERO;
    @Nullable
    private Vec3 landAt;
    private boolean forMeal;
    private int phaseSince, curveTicks;
    private Vec3 from = Vec3.ZERO, fromSpeed = Vec3.ZERO, endSpeed = Vec3.ZERO;

    VultureFlight(VultureEntity v) {
        this.v = v;
    }

    Phase phase() {
        return phase;
    }

    /** The carcass its flock knows of with meat left on it, or null. */
    @Nullable
    RemainsEntity carcass() {
        return good(carcass) ? carcass : null;
    }

    /** Whether someone it gives way to is at this carcass (looked at every half second). */
    boolean kept(RemainsEntity r) {
        if (v.tickCount - keptLooked >= 10) {
            keptLooked = v.tickCount;
            kept = v.threat(r.position()) != null;
            if (kept) {
                keptLast = v.tickCount;
            }
        }
        return kept;
    }

    private void to(Phase next) {
        phase = next;
        phaseSince = v.tickCount;
    }

    /** In the air from now on (loaded in flight, or put there by a test): circling. */
    void inTheAir() {
        v.setNoGravity(true);
        velocity = forward().scale(0.15);
        lastYaw = v.getYRot();
        boutUntil = v.tickCount + 2400 + v.getRandom().nextInt(2400);
        v.setDoing(VultureEntity.CLIMB);
        to(Phase.SOARING);
    }

    /** One tick in the air. */
    void tick() {
        turning += (Mth.wrapDegrees(v.getYRot() - lastYaw) - turning) * 0.2;
        lastYaw = v.getYRot();
        switch (phase) {
            case TAKING_OFF -> takingOff();
            case SOARING -> soaring();
            case COMING_DOWN -> comingDown();
            case LANDING -> landing();
            default -> {
            }
        }
    }

    // --- its flock ------------------------------------------------------------------------------------------------------

    /** Every two seconds, in the air and on its feet: who leads, and the kettle's middle and carcass (its own pick, or the leader's). */
    void flock() {
        if (centre != null && (v.tickCount + v.getId()) % 40 != 0) {
            return;
        }
        List<VultureEntity> all = v.level().getEntitiesOfClass(VultureEntity.class, v.getBoundingBox().inflate(FLOCK, 80.0, FLOCK),
                o -> o.isAlive() && !o.led);
        all.sort(Comparator.comparingInt(VultureEntity::getId));
        rank = Math.max(0, all.indexOf(v));
        VultureFlight first = all.isEmpty() ? this : all.get(0).flight;
        if (first != this && first.centre != null) {
            if (first.overSince < 0 && good(first.carcass) && flat(first.carcass.position()) < RING + 10.0) {
                first.overSince = v.level().getGameTime();   // (the first of them over it counts: the leader may sit full on a perch)
            }
            centre = first.centre;
            centreTop = first.centreTop;
            way = first.way;
            carcass = first.carcass;
            overSince = first.overSince;
            v.home = all.get(0).home;
            return;
        }
        if (!good(carcass)) {
            carcass = findCarcass();
            overSince = -1;
            centreUntil = 0;
        }
        if (carcass != null) {
            centre = carcass.position();
            if (overSince < 0 && flat(centre) < RING + 10.0) {
                overSince = v.level().getGameTime();
            }
        } else if (centre == null || v.tickCount >= centreUntil || !flies(centre.x, centre.z)) {
            newCentre();
        }
        centreTop = flies(centre.x, centre.z) ? top(centre.x, centre.z) : v.getY() - v.soarHeight;
    }

    private void newCentre() {
        RandomSource random = v.getRandom();
        BlockPos home = v.home == null ? v.blockPosition() : v.home;
        centre = v.position();                               // (no loaded land round home: where it is)
        for (int i = 0; i < 10; i++) {
            double a = random.nextDouble() * Math.PI * 2.0, r = Math.sqrt(random.nextDouble()) * v.range;
            double x = home.getX() + 0.5 + Math.cos(a) * r, z = home.getZ() + 0.5 + Math.sin(a) * r;
            if (flies(x, z)) {
                centre = new Vec3(x, 0.0, z);
                break;
            }
        }
        way = random.nextBoolean() ? 1 : -1;
        centreUntil = v.tickCount + 1200 + random.nextInt(1200);
    }

    private static boolean good(@Nullable RemainsEntity r) {
        return r != null && r.isAlive() && r.bitesLeft() > 0;
    }

    /** No way to this carcass on foot (a fence round it): its whole flock leaves it out for a while. */
    void leave(RemainsEntity r) {
        for (VultureEntity o : v.level().getEntitiesOfClass(VultureEntity.class, v.getBoundingBox().inflate(FLOCK, 80.0, FLOCK), VultureEntity::isAlive)) {
            VultureFlight f = o.flight;
            f.noWay.leave(r.getUUID(), o.tickCount, GivenUp.A_WHILE);
            if (f.carcass == r) {
                f.carcass = null;
                f.overSince = -1;
                f.centreUntil = 0;
            }
        }
    }

    /** The nearest carcass with meat on it, dry, under the open sky and not given up on, or null. */
    @Nullable
    private RemainsEntity findCarcass() {
        RemainsEntity best = null;
        double near = CARCASS_REACH * CARCASS_REACH;
        for (RemainsEntity r : v.level().getEntitiesOfClass(RemainsEntity.class, v.getBoundingBox().inflate(CARCASS_REACH, 64.0, CARCASS_REACH),
                r -> r.carcass() && good(r) && !r.isInWater() && !noWay.has(r.getUUID(), v.tickCount))) {
            double dx = r.getX() - v.getX(), dz = r.getZ() - v.getZ(), d = dx * dx + dz * dz;
            if (d < near && flies(r.getX(), r.getZ()) && top(r.getX(), r.getZ()) <= r.getY() + 1.5) {
                near = d;
                best = r;
            }
        }
        return best;
    }

    // --- off and up -----------------------------------------------------------------------------------------------------

    /** Off its feet, away from {@code scare} (null: the way it faces). False with a roof over it: it must walk out first. */
    boolean takeOff(@Nullable Vec3 scare) {
        if (phase != Phase.GROUND || !v.isInWater() && top(v.getX(), v.getZ()) > v.getY() + 1.5) {
            return false;
        }
        Vec3 want = scare == null ? forward() : new Vec3(v.getX() - scare.x, 0.0, v.getZ() - scare.z).normalize();
        off = want.lengthSqr() < 0.5 ? forward() : want;
        for (int i = 0; i < 8; i++) {                        // the clearest way nearest that one
            Vec3 d = off.yRot((float) (((i + 1) / 2) * (i % 2 == 0 ? 1 : -1) * Math.PI / 4.0));
            if (clearOut(d)) {
                off = d;
                break;
            }
        }
        v.getNavigation().stop();
        v.setDoing(VultureEntity.TAKEOFF);
        boutUntil = v.tickCount + 2400 + v.getRandom().nextInt(2400);
        to(Phase.TAKING_OFF);
        return true;
    }

    private boolean clearOut(Vec3 d) {
        for (int i = 1; i <= 14; i++) {
            double x = v.getX() + d.x * i, z = v.getZ() + d.z * i;
            if (!flies(x, z) || top(x, z) > v.getY() + 0.45 * i) {
                return false;
            }
        }
        return true;
    }

    private void takingOff() {
        int t = v.doingFor() - SPRING;
        if (t < 0) {                                         // crouched: it turns the way it goes
            v.face(Mth.approachDegrees(v.getYRot(), yawOf(off.x, off.z), 12.0F));
            return;
        }
        if (t == 0) {
            v.setNoGravity(true);
        }
        if (t % 10 == 0) {
            v.wingBeat();
        }
        double f = Math.min(1.0, t / 14.0);
        fly(yawOf(off.x, off.z), 0.06 + 0.16 * f, 0.06 + 0.08 * f);
        if (v.playedOut()) {
            v.setDoing(VultureEntity.CLIMB);
            to(Phase.SOARING);
        }
    }

    // --- circling -------------------------------------------------------------------------------------------------------

    private void soaring() {
        Vec3 c = centre;
        if (c == null) {
            return;                                          // (its flock not looked at yet)
        }
        double ring = RING + rank * RING_MORE, far = flat(c);
        boolean away = far > ring + 8.0;
        double y = Math.max(centreTop + v.soarHeight + rank * HEIGHT_MORE, topAhead(8.0) + 8.0);
        circle(c, ring, y, away ? GO_SPEED : SOAR_SPEED, away);
        flyingClip(y - v.getY(), away);
        if ((v.tickCount + v.getId()) % 10 == 0) {
            decide();
        }
    }

    /** One tick toward a ring round a place: straight at it from afar, then a point ahead on the ring. */
    private void circle(Vec3 c, double ring, double y, double speed, boolean away) {
        if (away) {
            steer(c.x, y, c.z, speed);
            return;
        }
        double a = Math.atan2(v.getZ() - c.z, v.getX() - c.x) + way * 0.6;
        steer(c.x + Math.cos(a) * ring, y, c.z + Math.sin(a) * ring, speed);
    }

    /**
     * Down to a carcass when it wants food and its turn has come (a starving one at once, and beside a hunter's meal to wait
     * there); down to a perch at night or after its bout.
     */
    private void decide() {
        RemainsEntity r = carcass();
        boolean night = v.roosting();
        if (!night && r != null && v.wantsFood()) {
            boolean starving = v.starving(), kept = kept(r);
            if (v.tickCount >= v.waryUntil && flat(r.position()) < RING + 20.0 && (starving || !kept && overSince >= 0
                    && v.level().getGameTime() >= overSince + WAIT + rank * WAIT_MORE && v.tickCount >= keptLast + AFTER_KEPT)) {
                comeDown(kept ? waitingPlace(r) : beside(r), true);
                if (phase == Phase.COMING_DOWN) {
                    com.antcolonies.savanna.watch.WildTally.note(v, "comes down to a carcass");
                }
            }
            return;                                          // (else it circles on over it, waiting its turn)
        }
        if ((night || v.tickCount >= boutUntil) && (v.tickCount + v.getId()) % 40 == 0) {
            comeDown(perch(), false);
        }
    }

    /**
     * Its wings: beating nose up while it has to climb, a few beats now and then on its way somewhere, else held out,
     * banked while it turns, and level again for a few seconds every twenty.
     */
    private void flyingClip(double rise, boolean away) {
        byte d = v.doing();
        if ((d == VultureEntity.CLIMB || d == VultureEntity.FLAP) && v.doingFor() % 22 == 12) {
            v.wingBeat();
        }
        if (d >= VultureEntity.CLIMB && d <= VultureEntity.BANK_RIGHT && v.doingFor() < VultureEntity.BLEND * 2) {
            return;                                          // (never left before it is blended in)
        }
        int beat = Math.floorMod(v.tickCount + v.getId() * 37, 400);
        boolean banked = d == VultureEntity.BANK_LEFT || d == VultureEntity.BANK_RIGHT;
        if (rise > 4.0 || d == VultureEntity.CLIMB && rise > 1.0) {
            v.setDoing(VultureEntity.CLIMB);
        } else if (away && beat % 140 < 44) {
            v.setDoing(VultureEntity.FLAP);
        } else if (beat >= 80 && Math.abs(turning) > (banked ? 0.35 : 0.7)) {
            v.setDoing(turning > 0.0 ? VultureEntity.BANK_RIGHT : VultureEntity.BANK_LEFT);
        } else {
            v.setDoing(VultureEntity.SOAR);
        }
    }

    // --- down -----------------------------------------------------------------------------------------------------------

    private void comeDown(@Nullable Vec3 spot, boolean meal) {
        if (spot != null) {
            landAt = spot;
            forMeal = meal;
            to(Phase.COMING_DOWN);
        }
    }

    /** A place to land 3 to 6 blocks from a carcass, on about its level, clear of the others', or null. */
    @Nullable
    private Vec3 beside(RemainsEntity r) {
        for (int i = 0; i < 16; i++) {
            double a = v.getRandom().nextDouble() * Math.PI * 2.0, d = 3.0 + v.getRandom().nextDouble() * 3.0;
            Vec3 at = standAt(r.getX() + Math.cos(a) * d, r.getZ() + Math.sin(a) * d);
            if (at != null && Math.abs(at.y - r.getY()) <= 1.5 && !taken(at)) {
                return at;
            }
        }
        return null;
    }

    /** The nearest place to a carcass that is far enough from whoever keeps it, to wait there on foot, or null. */
    @Nullable
    private Vec3 waitingPlace(RemainsEntity r) {
        for (double d = 5.0; d < VultureGoals.FeedGoal.WALK_REACH_STARVING - 1.0; d += 0.5) {
            double a = v.getRandom().nextDouble() * Math.PI * 2.0;
            Vec3 at = standAt(r.getX() + Math.cos(a) * d, r.getZ() + Math.sin(a) * d);
            if (at != null && Math.abs(at.y - r.getY()) <= 1.5 && !taken(at) && v.threat(at, WAIT_ROOM) == null) {
                return at;
            }
        }
        return null;
    }

    /** A perch: the highest of 160 spots looked at within 24 blocks of the kettle's middle (a tree's top, a boulder, else the ground). */
    @Nullable
    private Vec3 perch() {
        Vec3 c = centre == null ? v.position() : centre, best = null;
        double reach = Math.min(24.0, v.range + RING), bestScore = -1.0E9;
        for (int i = 0; i < 160; i++) {
            double x = c.x + (v.getRandom().nextDouble() * 2.0 - 1.0) * reach, z = c.z + (v.getRandom().nextDouble() * 2.0 - 1.0) * reach;
            if (!flies(x, z)) {
                continue;
            }
            double score = top(x, z) - 0.05 * Math.hypot(x - c.x, z - c.z);
            if (score > bestScore) {
                Vec3 at = standAt(x, z);
                if (at != null && !taken(at) && !v.scaredNear(at)) {
                    best = at;
                    bestScore = score;
                }
            }
        }
        return best != null && v.threat(best) == null ? best : null;
    }

    /** Whether another vulture stands on this place or is on its way down to it. */
    private boolean taken(Vec3 at) {
        return !v.level().getEntitiesOfClass(VultureEntity.class, new AABB(at, at).inflate(32.0),
                o -> o != v && o.isAlive() && (o.flight.landAt != null ? o.flight.landAt : o.position()).distanceToSqr(at) < 2.25).isEmpty();
    }

    private void comingDown() {
        Vec3 at = landAt;
        if (at == null || v.tickCount - phaseSince > 700 || forMeal && carcass() == null
                || (v.tickCount + v.getId()) % 10 == 0 && v.threat(at) != null) {
            landAt = null;
            to(Phase.SOARING);
            return;
        }
        double y = Math.max(at.y + OVER_SPOT, topAhead(6.0) + 3.0), d = flat(at);
        circle(at, SPOT_RING, y, SOAR_SPEED, d > SPOT_RING + 4.0);
        flyingClip(y - v.getY(), false);
        if (v.tickCount % 4 == 0 && d > 7.0 && d < 20.0 && v.getY() - at.y > 4.0 && v.getY() - at.y < 14.0 && planCurve(at)) {
            to(Phase.LANDING);
        }
    }

    /**
     * Its last curve in: from where it is, going its way, to its spot, nearly stopped there, slowing evenly. False when it
     * would pass under the top of a column on the way (a tree, a bank), or start with too sharp a turn.
     */
    private boolean planCurve(Vec3 at) {
        Vec3 dir = new Vec3(at.x - v.getX(), 0.0, at.z - v.getZ()).normalize();
        if (forward().dot(dir) < -0.35) {
            return false;
        }
        from = v.position();
        fromSpeed = velocity;
        endSpeed = dir.scale(0.05).add(0.0, -0.02, 0.0);
        curveTicks = Mth.clamp((int) (2.0 * from.distanceTo(at) / (velocity.length() + 0.055)), 40, 160);
        for (int i = 1; i <= 30; i++) {
            Vec3 p = curve(at, i / 30.0);
            if (!flies(p.x, p.z)) {
                return false;
            }
            double top = top(p.x, p.z);
            boolean there = Math.hypot(p.x - at.x, p.z - at.z) < 1.2;
            if (there ? top > at.y + 0.6 || p.y < at.y - 0.1 : p.y < top + 0.15) {
                return false;
            }
        }
        return true;
    }

    private Vec3 curve(Vec3 at, double u) {
        double u2 = u * u, u3 = u2 * u;
        return from.scale(2 * u3 - 3 * u2 + 1).add(fromSpeed.scale((u3 - 2 * u2 + u) * curveTicks))
                .add(at.scale(3 * u2 - 2 * u3)).add(endSpeed.scale((u3 - u2) * curveTicks));
    }

    private void landing() {
        Vec3 at = landAt;
        if (at == null) {
            to(Phase.SOARING);
            return;
        }
        int t = v.tickCount - phaseSince;
        if (t <= curveTicks) {
            Vec3 p = t == curveTicks ? at : curve(at, t / (double) curveTicks);
            velocity = p.subtract(v.position());
            v.setPos(p.x, p.y, p.z);
            v.setDeltaMovement(velocity);
            if (velocity.x * velocity.x + velocity.z * velocity.z > 1.0E-5) {
                v.face(Mth.approachDegrees(v.getYRot(), yawOf(velocity.x, velocity.z), 8.0F));
            }
            if (t < curveTicks - FLARE) {
                flyingClip(0.0, false);
            } else {
                v.setDoing(VultureEntity.LAND);
            }
            return;
        }
        v.setDeltaMovement(Vec3.ZERO);
        if (v.playedOut()) {                                 // its wings folded: on its feet
            landAt = null;
            velocity = Vec3.ZERO;
            v.setNoGravity(false);
            v.setDoing(forMeal ? VultureEntity.CALM : VultureEntity.PERCH);
            v.spellUntil = v.tickCount + (forMeal ? 200 : (900 + v.getRandom().nextInt(900)) * (v.wantsFood() ? 1 : 2));
            to(Phase.GROUND);
        }
    }

    // --- one tick of flight ---------------------------------------------------------------------------------------------

    /** Turned toward a place, its speed and its climb eased; back the way it came before land that is not loaded. */
    private void steer(double x, double y, double z, double speed) {
        float yaw = v.getYRot(), want = yawOf(x - v.getX(), z - v.getZ());
        Vec3 ahead = v.position().add(forward().scale(LOOK));
        if (v.tickCount >= backUntil && !flies(ahead.x, ahead.z)) {
            backYaw = yaw + 180.0F;
            backUntil = v.tickCount + 60;
        }
        yaw = Mth.approachDegrees(yaw, v.tickCount < backUntil ? backYaw : want, TURN);
        double hs = Math.hypot(velocity.x, velocity.z), up = Mth.clamp((y - v.getY()) * 0.06, -SINK, CLIMB);
        up = velocity.y + Mth.clamp(up - velocity.y, -CLIMB_STEP, CLIMB_STEP);
        if (topAhead(5.0) + 1.0 > v.getY()) {                // a tree or a hill close before it: slower, and up
            speed = 0.1;
            up = Math.min(0.2, velocity.y + 0.03);
        }
        fly(yaw, hs + Mth.clamp(speed - hs, -SPEED_STEP * 2.0, SPEED_STEP), up);
    }

    /** Moved one tick this way: never into the ground, a tree or land that is not there. */
    private void fly(float yaw, double speed, double up) {
        float r = yaw * Mth.DEG_TO_RAD;
        double x = v.getX() - Mth.sin(r) * speed, z = v.getZ() + Mth.cos(r) * speed, y = v.getY() + up;
        if (!flies(x, z)) {
            x = v.getX();
            z = v.getZ();
        } else {
            double w = v.getBbWidth() * 0.5;                 // (its box's four corners, so its side never enters a trunk)
            double floor = Math.max(Math.max(top(x - w, z - w), top(x + w, z - w)), Math.max(top(x - w, z + w), top(x + w, z + w))) + 0.05;
            if (y < floor) {
                y = Math.min(v.getY() + 0.2, floor);
                if (y < floor) {                             // too high to clear yet: straight up its side
                    x = v.getX();
                    z = v.getZ();
                }
            }
        }
        velocity = new Vec3(x - v.getX(), y - v.getY(), z - v.getZ());
        v.setPos(x, y, z);
        v.face(yaw);
        v.setDeltaMovement(velocity);
    }

    private Vec3 forward() {
        float r = v.getYRot() * Mth.DEG_TO_RAD;
        return new Vec3(-Mth.sin(r), 0.0, Mth.cos(r));
    }

    static float yawOf(double dx, double dz) {
        return (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
    }

    private double flat(Vec3 at) {
        return Math.hypot(v.getX() - at.x, v.getZ() - at.z);
    }

    // --- the land under it ----------------------------------------------------------------------------------------------

    /** Whether it may fly over this column: made, loaded, and its animals ticking (it would hang still in the air beyond). */
    private boolean flies(double x, double z) {
        BlockPos p = BlockPos.containing(x, v.getY(), z);
        return LandReady.at(v.level(), p) && v.level() instanceof ServerLevel server && server.isPositionEntityTicking(p);
    }

    /** The first free height over everything in a column, leaves and water too. */
    private double top(double x, double z) {
        return v.level().getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z));
    }

    /** The higher of the tops under it and this far ahead. */
    private double topAhead(double ahead) {
        Vec3 to = v.position().add(forward().scale(ahead));
        double here = top(v.getX(), v.getZ());
        return flies(to.x, to.z) ? Math.max(here, top(to.x, to.z)) : here;
    }

    /** Where its feet would stand on the top of the column at x, z (its block's middle), or null: water, or nothing to stand on. */
    @Nullable
    private Vec3 standAt(double x, double z) {
        if (!flies(x, z)) {
            return null;
        }
        Level level = v.level();
        BlockPos on = new BlockPos(Mth.floor(x), (int) top(x, z) - 1, Mth.floor(z));
        VoxelShape shape = level.getBlockState(on).getCollisionShape(level, on);
        if (shape.isEmpty() || !level.getFluidState(on).isEmpty()) {
            return null;
        }
        double top = shape.max(Direction.Axis.Y);
        for (AABB box : shape.toAabbs()) {
            if (box.maxY > top - 1.0E-6 && box.minX <= 0.5 && box.maxX >= 0.5 && box.minZ <= 0.5 && box.maxZ >= 0.5) {
                return new Vec3(on.getX() + 0.5, on.getY() + top, on.getZ() + 0.5);
            }
        }
        return null;
    }

    String about() {
        return phase + " for " + (v.tickCount - phaseSince) + ", place " + rank + ", middle " + (centre == null ? "-" : BlockPos.containing(centre).toShortString())
                + ", carcass " + (carcass == null ? "-" : carcass.bitesLeft() + " bites") + ", lands " + (landAt == null ? "-" : BlockPos.containing(landAt).toShortString());
    }
}

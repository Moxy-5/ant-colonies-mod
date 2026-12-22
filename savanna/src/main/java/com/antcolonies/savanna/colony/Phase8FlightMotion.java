package com.antcolonies.savanna.colony;

import java.util.Optional;
import java.util.SplittableRandom;
import java.util.function.Predicate;

import com.antcolonies.colony.LandReady;
import com.antcolonies.savanna.colony.Phase8FlightProgress.Course;
import com.antcolonies.savanna.colony.Phase8FlightProgress.Stage;
import com.antcolonies.savanna.entity.TermiteAlateEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Body-aware, read-before-move primitives for the opt-in Minecraft alate. The host owns all stamps and timers. */
public final class Phase8FlightMotion {
    private static final double SPEED = .24;
    private static final double TOUCH_DISTANCE = .09;
    private static final int LANDING_SAMPLES = 8;
    private static final int CRUISE_HEIGHT = 15;

    private Phase8FlightMotion() {}

    public record Planning(@Nullable Course course, String reason) {}

    /** Both the tentative choice and the final departure transaction run the identical live inspection. */
    public static Optional<Course> plan(ServerLevel level, TermiteAlateEntity body, BlockPos mound, BlockPos outlet,
            long spell, Predicate<AABB> allowed) {
        return Optional.ofNullable(inspectPlan(level, body, mound, outlet, spell, allowed).course());
    }

    /**
     * Preserve the original eight dispersal bearings. On a miss, sample eight distinct strips of the
     * nearer annulus. Each lies inside the narrow side of either authored mound; bounds, loaded land and
     * live terrain still decide. Never target a plot or another adult. No scan of the arena or retry clock.
     */
    public static Planning inspectPlan(ServerLevel level, TermiteAlateEntity body, BlockPos mound, BlockPos outlet,
            long spell, Predicate<AABB> allowed) {
        if (spell < 0 || body.level() != level || !body.isAlive() || body.isPassenger()
                || body.natal() == null || body.sex() == null || !level.getServer().isSameThread()
                || Math.abs((long) outlet.getX() - mound.getX()) != 8 || outlet.getY() != mound.getY()
                || outlet.getZ() != mound.getZ()) return new Planning(null, "invalid-outlet-or-member");
        var clear = emergence(level, body, outlet, allowed);
        if (clear != Clearance.CLEAR) return new Planning(null, "emergence-" + clear);
        var top = Vec3.atBottomCenterOf(outlet.above(CRUISE_HEIGHT));
        var rise = body.getBoundingBox().expandTowards(top.subtract(body.position()));
        var ascent = checkBox(level, body, rise, allowed);
        if (ascent != Clearance.CLEAR) return new Planning(null, "ascent-" + ascent);

        long seed = body.getUUID().getMostSignificantBits() ^ body.getUUID().getLeastSignificantBits()
                ^ body.natal().getLeastSignificantBits() ^ spell;
        var random = new SplittableRandom(seed);
        int side = outlet.getX() > mound.getX() ? 1 : -1;
        int inScope = 0, unknown = 0;
        for (int i = 0; i < LANDING_SAMPLES * 2; i++) {
            int dx, dz;
            if (i < LANDING_SAMPLES) {
                double angle = random.nextDouble(-1.4, 1.4);
                double radius = random.nextDouble(17, 47);
                dx = (int) Math.round(side * Math.cos(angle) * radius);
                dz = (int) Math.round(Math.sin(angle) * radius);
            } else {
                int strip = Math.floorMod((int) seed + 3 * i, LANDING_SAMPLES);
                dx = side * random.nextInt(16, 22);
                dz = 3 * strip - 12 + random.nextInt(3);
            }
            var column = mound.offset(dx, 4, dz);
            var end = Vec3.atBottomCenterOf(column.above(CRUISE_HEIGHT - 4));
            var highBox = body.getBoundingBox().move(end.subtract(body.position()));
            if (!allowed.test(highBox) || !level.getWorldBorder().isWithinBounds(highBox)) continue;
            inScope++;
            if (!LandReady.at(level, column)) { unknown++; continue; }
            var floor = landing(level, body, column, allowed);
            if (floor == null || checkBox(level, body,
                    highBox.expandTowards(0, floor.getY() - end.y, 0), allowed) != Clearance.CLEAR) continue;
            var route = cruise(level, body, top, end, allowed);
            if (route == Clearance.UNKNOWN) unknown++;
            if (route == Clearance.CLEAR)
                return new Planning(new Course(mound, outlet, floor, mound.getY() + CRUISE_HEIGHT),
                        i < LANDING_SAMPLES ? "bearing" : "nearer-bearing");
        }
        return new Planning(null, inScope == 0 ? "no-in-scope-column"
                : unknown > 0 ? "no-clear-course-land-unavailable" : "no-dry-clear-course");
    }

    /** Short swept boxes keep the clearance work linear in distance, not the diagonal's bounding area.
     * Actual movement still re-tests every step, including any later terrain or chunk change. */
    private static Clearance cruise(ServerLevel level, TermiteAlateEntity body, Vec3 top, Vec3 end,
            Predicate<AABB> allowed) {
        var line = end.subtract(top);
        int steps = Math.max(1, (int) Math.ceil(line.length() / 2));
        var delta = line.scale(1.0 / steps);
        for (int i = 0; i < steps; i++) {
            var from = top.add(delta.scale(i));
            var box = body.getBoundingBox().move(from.subtract(body.position())).expandTowards(delta);
            var result = checkBox(level, body, box, allowed);
            if (result != Clearance.CLEAR) return result;
        }
        return Clearance.CLEAR;
    }

    /** Positive collision/grounded aperture check shared by planning and the real-body control. */
    public static Clearance emergence(ServerLevel level, TermiteAlateEntity body, BlockPos outlet, Predicate<AABB> allowed) {
        if (!level.getServer().isSameThread() || body.level() != level || !body.onGround() || !inOutletColumn(body, outlet)) {
            return Clearance.OUTSIDE;
        }
        var feet = BlockPos.containing(body.getX(), body.getY() + .025, body.getZ());
        var floor = ground(level, body, feet, Vec3.ZERO, allowed);
        if (floor != Clearance.CLEAR) return floor;
        return checkBox(level, body, body.getBoundingBox().expandTowards(new Vec3(0,
                outlet.getY() + 1 - body.getY(), 0)), allowed);
    }

    /**
     * The vanilla navigator may finish a path one body-width short of a block boundary. After reaching the
     * exact last authored interior approach, take one short dry supported step into the actual outlet.
     * The caller supplies the two adjacent owned cells; this cannot join disjoint rooms or move a free seeker.
     */
    public static boolean finishApproach(ServerLevel level, TermiteAlateEntity body, BlockPos inside, BlockPos stand,
            Predicate<AABB> allowed) {
        BlockPos at = body.blockPosition();
        if (!level.getServer().isSameThread() || body.level() != level || !body.isAlive() || body.isPassenger()
                || level.getEntity(body.getUUID()) != body || !body.onGround() || inside.getY() != stand.getY()
                || inside.distManhattan(stand) != 1 || !at.equals(inside) && !at.equals(stand)
                || Math.abs(body.getY() - stand.getY()) > .025 || inOutletColumn(body, stand.above(2))) return false;
        AABB corridor = new AABB(inside).minmax(new AABB(stand));
        Predicate<AABB> exact = box -> allowed.test(box)
                && box.minX >= corridor.minX && box.maxX <= corridor.maxX
                && box.minY >= corridor.minY && box.maxY <= corridor.maxY
                && box.minZ >= corridor.minZ && box.maxZ <= corridor.maxZ;
        Vec3 goal = Vec3.atBottomCenterOf(stand);
        Vec3 delta = new Vec3(goal.x - body.getX(), 0, goal.z - body.getZ());
        double distance = delta.length();
        if (distance < 1.0e-5 || distance > 1.4) return false;
        var step = delta.scale(Math.min(1, .115 / distance));
        if (ground(level, body, at, Vec3.ZERO, exact) != Clearance.CLEAR
                || ground(level, body, stand, delta, exact) != Clearance.CLEAR
                || clearance(level, body, step, exact) != Clearance.CLEAR) return false;
        body.getNavigation().stop();
        body.move(MoverType.SELF, step);
        return true;
    }

    private static boolean inOutletColumn(TermiteAlateEntity body, BlockPos outlet) {
        // Vanilla navigation naturally stops before exact center. Accept the body's actual shape
        // fully inside this one opening, not a made-up center tolerance. The full vertical sweep
        // and every subsequent actual step independently test fluids and collisions.
        AABB bodyBox = body.getBoundingBox();
        double margin = .001;
        return bodyBox.minX >= outlet.getX() + margin && bodyBox.maxX <= outlet.getX() + 1 - margin
                && bodyBox.minZ >= outlet.getZ() + margin && bodyBox.maxZ <= outlet.getZ() + 1 - margin
                && body.getY() >= outlet.getY() - 2.1 && body.getY() <= outlet.getY() + .1;
    }

    public enum Clearance { CLEAR, BLOCKED, UNKNOWN, OUTSIDE }
    public enum Action { MOVE, ADVANCE, LANDED, BLOCKED, UNKNOWN, INACTIVE }
    public record Decision(Action action, Vec3 delta, @Nullable Phase8FlightProgress next) {}

    /**
     * Read one bounded physics decision for an exact saved body. No automatic failure or new opportunity is
     * inferred from a missing chunk. The owner separately commits an ADVANCE or LANDED row; never rerun shedding
     * after a positive recorded landing. Collision stops movement rather than bypassing it.
     */
    public static Decision inspect(ServerLevel level, TermiteAlateEntity body, Phase8FlightProgress progress,
            Predicate<AABB> allowed) {
        if (!owns(level, body, progress) || !progress.stage().airborne()) return stopped(Action.INACTIVE);
        var c = progress.course();
        if (Math.abs(body.getX() - c.mound().getX()) > 55 || Math.abs(body.getZ() - c.mound().getZ()) > 55
                || body.getY() < c.mound().getY() - 13 || body.getY() > c.cruiseY() + 1) return stopped(Action.INACTIVE);
        var target = switch (progress.stage()) {
            case ASCEND -> Vec3.atBottomCenterOf(c.outlet()).with(net.minecraft.core.Direction.Axis.Y, c.cruiseY());
            case CRUISE -> Vec3.atBottomCenterOf(c.landing()).with(net.minecraft.core.Direction.Axis.Y, c.cruiseY());
            case DESCEND -> Vec3.atBottomCenterOf(c.landing());
            default -> throw new IllegalStateException("Unexpected flight stage");
        };
        Vec3 difference = target.subtract(body.position());
        if (difference.lengthSqr() <= TOUCH_DISTANCE * TOUCH_DISTANCE) {
            Stage next = switch (progress.stage()) {
                case ASCEND -> Stage.CRUISE;
                case CRUISE -> Stage.DESCEND;
                case DESCEND -> Stage.GROUNDED;
                default -> throw new IllegalStateException("Unexpected flight stage");
            };
            if (next == Stage.GROUNDED) {
                var supported = ground(level, body, c.landing(), difference, allowed);
                if (supported == Clearance.UNKNOWN) return stopped(Action.UNKNOWN);
                if (supported != Clearance.CLEAR) return stopped(Action.BLOCKED);
                // Reach the actual floor first instead of recording contact while still hovering.
                if (difference.lengthSqr() > 1.0e-8) {
                    return new Decision(Action.MOVE, difference, null);
                }
            }
            return progress.advance(next, level.getGameTime())
                    .map(row -> new Decision(next == Stage.GROUNDED ? Action.LANDED : Action.ADVANCE, Vec3.ZERO, row))
                    .orElseGet(() -> stopped(Action.INACTIVE));
        }
        var delta = difference.scale(Math.min(1, SPEED / difference.length()));
        var route = clearance(level, body, delta, allowed);
        return switch (route) {
            case CLEAR -> new Decision(Action.MOVE, delta, null);
            case UNKNOWN -> stopped(Action.UNKNOWN);
            case BLOCKED, OUTSIDE -> stopped(Action.BLOCKED);
        };
    }

    /** Apply at most one fresh, bounded and collision-checked move. No position snapping or entity replacement. */
    public static boolean move(ServerLevel level, TermiteAlateEntity body, Phase8FlightProgress progress,
            Decision decision, Predicate<AABB> allowed) {
        if (decision.action() != Action.MOVE || !owns(level, body, progress) || !progress.stage().airborne()) return false;
        var fresh = inspect(level, body, progress, allowed);
        if (!fresh.equals(decision)) return false;
        body.getNavigation().stop();
        var before = body.position();
        // This fresh swept displacement is powered flight, not vanilla free fall. Entity.move
        // still accumulates distance on its downward steps even with NoGravity; the first later
        // grounded collision then charged the entire controlled descent (including after reload).
        // Clear it only around this exact authorized AIRBORNE move. All blocked/unknown/terminal
        // paths and ordinary gravity remain untouched.
        body.resetFallDistance();
        body.move(MoverType.SELF, decision.delta());
        body.resetFallDistance();
        return before.distanceToSqr(body.position()) > 1.0e-10;
    }

    static boolean owns(ServerLevel level, TermiteAlateEntity body, Phase8FlightProgress p) {
        return level.getServer().isSameThread() && body.level() == level && body.isAlive() && !body.isPassenger()
                && level.getEntity(body.getUUID()) == body && p.member().equals(body.getUUID())
                && p.natal().equals(body.natal()) && p.sex() == body.sex() && p.changedAt() <= level.getGameTime();
    }

    static boolean grounded(ServerLevel level, TermiteAlateEntity body, Predicate<AABB> allowed) {
        var feet = BlockPos.containing(body.getX(), body.getY() + .025, body.getZ());
        return body.onGround() && ground(level, body, feet, Vec3.ZERO, allowed) == Clearance.CLEAR;
    }

    /**
     * An observed close approach may straddle adjacent cells. Move the walker a fraction
     * of a block toward the actual feet, not a navigation goal that is already considered reached.
     */
    static boolean followClose(ServerLevel level, TermiteAlateEntity actor, TermiteAlateEntity leader,
            Predicate<AABB> allowed) {
        Vec3 difference = leader.position().subtract(actor.position());
        if (actor.isNoAi() || !actor.onGround() || Math.abs(difference.y) > .025
                || difference.lengthSqr() > 1 || difference.horizontalDistance() <= .30) return false;
        double distance = difference.horizontalDistance();
        var step = new Vec3(difference.x, 0, difference.z).scale(Math.min(.105, distance - .30) / distance);
        var next = BlockPos.containing(actor.position().add(step).add(0, .025, 0));
        if (ground(level, actor, next, step, allowed) != Clearance.CLEAR
                || clearance(level, actor, step, allowed) != Clearance.CLEAR
                || !level.noCollision(actor, actor.getBoundingBox().expandTowards(step))) return false;
        actor.getNavigation().stop();
        // A second downward collision here would consume vanilla's pending gravity, causing
        // alternating false airborne samples and stopping the leader every other tick. Follow
        // horizontally on the already checked floor; leave the next grounding to normal physics.
        var vertical = actor.getDeltaMovement().y;
        actor.move(MoverType.SELF, step);
        actor.setDeltaMovement(0, vertical, 0);
        return true;
    }

    /** Bounded dry landing envelope for known failed fliers, not part of route movement or pairing. */
    static boolean hasSafeFailedLanding(ServerLevel level, TermiteAlateEntity body, Predicate<AABB> allowed) {
        BlockPos feet = BlockPos.containing(body.getX(), body.getY() + .025, body.getZ());
        for (int drop = 0; drop <= 40; drop++) {
            BlockPos support = feet.below(drop + 1);
            if (!level.isInWorldBounds(support) || !LandReady.at(level, support) || !level.getFluidState(support).isEmpty()) return false;
            if (!level.getBlockState(support).isFaceSturdy(level, support, Direction.UP)) continue;
            double dy = support.getY() + 1 - body.getY();
            return dy <= 1.0e-5 && checkBox(level, body, body.getBoundingBox().expandTowards(0, dy, 0), allowed) == Clearance.CLEAR;
        }
        return false;
    }

    static Clearance clearance(ServerLevel level, TermiteAlateEntity body, Vec3 delta, Predicate<AABB> allowed) {
        if (!Double.isFinite(delta.x) || !Double.isFinite(delta.y) || !Double.isFinite(delta.z)
                || delta.lengthSqr() > .625 * .625) return Clearance.OUTSIDE;
        return checkBox(level, body, body.getBoundingBox().expandTowards(delta), allowed);
    }

    private static Clearance checkBox(ServerLevel level, TermiteAlateEntity body, AABB box, Predicate<AABB> allowed) {
        if (!allowed.test(box) || !level.getWorldBorder().isWithinBounds(box)) return Clearance.OUTSIDE;
        BlockPos low = BlockPos.containing(box.minX + 1.0e-7, box.minY + 1.0e-7, box.minZ + 1.0e-7);
        BlockPos high = BlockPos.containing(box.maxX - 1.0e-7, box.maxY - 1.0e-7, box.maxZ - 1.0e-7);
        if (!level.isInWorldBounds(low) || !level.isInWorldBounds(high)) return Clearance.OUTSIDE;
        if (!LandReady.box(level, low.getX(), low.getZ(), high.getX(), high.getZ())) return Clearance.UNKNOWN;
        for (BlockPos cell : BlockPos.betweenClosed(low, high)) {
            if (!level.getFluidState(cell).isEmpty()) return Clearance.BLOCKED;
        }
        return level.getBlockCollisions(body, box).iterator().hasNext() ? Clearance.BLOCKED : Clearance.CLEAR;
    }

    @Nullable
    private static BlockPos landing(ServerLevel level, TermiteAlateEntity body, BlockPos high, Predicate<AABB> allowed) {
        for (int dy = 0; dy <= 16; dy++) {
            BlockPos candidate = high.below(dy);
            var delta = Vec3.atBottomCenterOf(candidate).subtract(body.position());
            if (ground(level, body, candidate, delta, allowed) == Clearance.CLEAR) return candidate;
        }
        return null;
    }

    private static Clearance ground(ServerLevel level, TermiteAlateEntity body, BlockPos feet, Vec3 shift,
            Predicate<AABB> allowed) {
        BlockPos support = feet.below();
        if (!level.isInWorldBounds(support)) return Clearance.OUTSIDE;
        if (!LandReady.at(level, support)) return Clearance.UNKNOWN;
        if (!level.getFluidState(support).isEmpty() || !level.getBlockState(support).isFaceSturdy(level, support, Direction.UP)) {
            return Clearance.BLOCKED;
        }
        return checkBox(level, body, body.getBoundingBox().move(shift), allowed);
    }

    private static Decision stopped(Action action) {
        return new Decision(action, Vec3.ZERO, null);
    }
}

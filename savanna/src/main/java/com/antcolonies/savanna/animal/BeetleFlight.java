package com.antcolonies.savanna.animal;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A small flier's flight (the legs, 2026-12-03, the sun beetle; {@code docs/plans/tarantula-and-prey-game.md}; the locust's
 * leaps too, 2026-12-08, through {@link PreyFlier}): planned once
 * as a line from where it takes off to where it lands, up at about 45 degrees to its cruising height, level, and down at
 * about 45 degrees onto its landing spot. Its cruising height is {@link #CLEAR} over the highest ground or crown under the
 * line; each point of the line is checked for room for its box, and a line that hits a block is planned again a block
 * higher, up to {@link #MOST_HIGHER}. Flown at a steady speed, its box carried along the line tick by tick; anything that
 * stops it on the way (a block put there since) ends the flight where it is, and it drops.
 * <p>
 * Its mind only says where to land; the clips' takeoff and landing are its body's, played on the ground before and after.
 */
final class BeetleFlight {
    /** Its cruise over the ground under it (blocks), and how many blocks higher a blocked line is tried at most. */
    static final double CLEAR = 1.5;
    static final int MOST_HIGHER = 6;
    /** Each point checked for room this far apart along the line (blocks). */
    static final double CHECK_EVERY = 0.25;

    /** The line's corners (where it takes off, the top of its climb, the start of its descent, where it lands). */
    private final List<Vec3> corners;
    /** The line's length to each corner from its start. */
    private final double[] at;
    /** How far along it is (blocks), and how fast it flies (blocks a tick). */
    private double flown;
    private final double speed;

    private BeetleFlight(List<Vec3> corners, double speed) {
        this.corners = corners;
        this.speed = speed;
        at = new double[corners.size()];
        for (int i = 1; i < corners.size(); i++) {
            at[i] = at[i - 1] + corners.get(i).distanceTo(corners.get(i - 1));
        }
    }

    /** The line's whole length (blocks). */
    double length() {
        return at[at.length - 1];
    }

    /** Where it lands. */
    Vec3 end() {
        return corners.get(corners.size() - 1);
    }

    /** Whether it has flown the whole line. */
    boolean done() {
        return flown >= length() - 1.0E-6;
    }

    /** The point this far along the line. */
    Vec3 point(double along) {
        along = Mth.clamp(along, 0.0, length());
        for (int i = 1; i < corners.size(); i++) {
            if (along <= at[i] || i == corners.size() - 1) {
                double seg = at[i] - at[i - 1];
                double f = seg < 1.0E-9 ? 1.0 : (along - at[i - 1]) / seg;
                return corners.get(i - 1).lerp(corners.get(i), Mth.clamp(f, 0.0, 1.0));
            }
        }
        return end();
    }

    /** The next point to fly to this tick (and the flight moved on to it). */
    Vec3 next() {
        flown = Math.min(length(), flown + speed);
        return point(flown);
    }

    /** Whether the line just ahead goes down (its descent onto its landing spot: the locust glides it). */
    boolean descending() {
        return !done() && point(flown + 0.25).y < point(flown).y - 1.0E-4;
    }

    /** The heading it flies at now (degrees, Minecraft's way), from the line just ahead. */
    float heading() {
        Vec3 a = point(flown), b = point(flown + 0.5);
        double dx = b.x - a.x, dz = b.z - a.z;
        if (dx * dx + dz * dz < 1.0E-6) {
            Vec3 s = corners.get(0), e = end();
            dx = e.x - s.x;
            dz = e.z - s.z;
        }
        return (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
    }

    /**
     * Plans a flight for this flier from where it stands to {@code to} (its feet's place there), at {@code speed} blocks a
     * tick; null when no line up to {@link #MOST_HIGHER} blocks higher has room the whole way, or it is under a block off.
     */
    @Nullable
    static BeetleFlight plan(Mob flier, Vec3 to, double speed) {
        Level level = flier.level();
        Vec3 from = flier.position();
        double dx = to.x - from.x, dz = to.z - from.z, flat = Math.sqrt(dx * dx + dz * dz);
        if (flat < 1.0) {
            return null;
        }
        // the highest ground or crown under the line, every half block
        double top = Math.max(from.y, to.y);
        for (double s = 0.0; s <= flat; s += 0.5) {
            double x = from.x + dx * s / flat, z = from.z + dz * s / flat;
            BlockPos col = BlockPos.containing(x, 0, z);
            if (!level.isLoaded(col)) {
                return null;
            }
            top = Math.max(top, level.getHeight(Heightmap.Types.MOTION_BLOCKING, col.getX(), col.getZ()));
        }
        for (int higher = 0; higher <= MOST_HIGHER; higher++) {
            double cruise = top + CLEAR + higher;
            double climb = Math.min(cruise - from.y, flat / 2), fall = Math.min(cruise - to.y, flat / 2);
            List<Vec3> corners = new ArrayList<>();
            corners.add(from);
            Vec3 along = new Vec3(dx / flat, 0, dz / flat);
            Vec3 up = from.add(along.scale(climb)).add(0, Math.min(cruise - from.y, climb), 0);
            Vec3 down = to.subtract(along.scale(fall)).add(0, Math.min(cruise - to.y, fall), 0);
            corners.add(up);
            if (climb + fall < flat - 1.0E-6) {
                corners.add(down);
            }
            corners.add(to);
            BeetleFlight f = new BeetleFlight(corners, speed);
            if (roomAll(flier, f)) {
                return f;
            }
        }
        return null;
    }

    /** Whether its box has room at every point of the line (blocks only), the first and last half block left out (its feet on the ground there). */
    private static boolean roomAll(Mob flier, BeetleFlight f) {
        AABB box = flier.getBoundingBox().move(flier.position().scale(-1.0));
        for (double s = CHECK_EVERY; s < f.length() - CHECK_EVERY; s += CHECK_EVERY) {
            Vec3 p = f.point(s);
            if (!flier.level().noBlockCollision(flier, box.move(p).deflate(0.01))) {
                return false;
            }
        }
        return true;
    }
}

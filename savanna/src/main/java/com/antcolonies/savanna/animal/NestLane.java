package com.antcolonies.savanna.animal;

import javax.annotation.Nullable;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * A martial eagle nest's way in (2026-11-30, {@code docs/plans/eagle-nest.md}): the one rule that both the nest's placing
 * ({@code worldgen/EagleNests}, on a tree's shape) and the eagle flying in and out ({@link EagleMind}, on the world)
 * read, so a nest is put only where its eagle can get in. Of the eight ways round the nest, the one with the nearest
 * mouth along which the eagle's box (its width and a hair, sampled every quarter block) flies level through the two
 * cells over the nest's own row with nothing in its way, the nest's own row too for its last {@link #LOW_UNTIL} blocks
 * (where it settles onto the cup's floor and springs off it again); its mouth is where the sky has been open over it for
 * {@link #OPEN_RUN} blocks running (out from under the crown), and from there on for {@link #LINE_UP} blocks more it must
 * be open over and clear too: there the eagle lines up and glides in level.
 */
public final class NestLane {
    /** What the rule asks of the land: whether a cell holds anything a flying eagle would hit, and whether nothing is at this height or over it. */
    public interface Land {
        boolean solid(int x, int y, int z);

        boolean skyOver(int x, int y, int z);
    }

    /** A nest's way in: the way out from it (a unit step across the ground) and how far out its mouth is (blocks from the nest's middle). */
    public record Lane(double wayX, double wayZ, double mouth) {
        public Vec3 way() {
            return new Vec3(wayX, 0.0, wayZ);
        }
    }

    /** Half the eagle's box (its 0.7 width) and a hair. */
    static final double HALF = 0.36;
    /** Sampled every this much along each way, from {@link #FIRST} out to {@link #MOST} at most (blocks). */
    static final double STEP = 0.25, FIRST = 0.5, MOST = 32.0;
    /** The farthest the rule reads from the nest's own cell, across (blocks): its box's edge at {@link #MOST}. */
    public static final int REACH = (int) Math.ceil(0.5 + MOST + HALF);
    /** Within this of the nest's middle the nest's own row is checked too (blocks). */
    static final double LOW_UNTIL = 1.6;
    /** The sky open over the way this far running makes the mouth; the way goes on clear and open this far past it (blocks). */
    public static final double OPEN_RUN = 1.0, LINE_UP = 5.0;
    /** Its feet over the nest's block in the lane (blocks): its box (1.1 high) then in the two rows over the nest. */
    public static final double FLY_AT = 1.5;

    private NestLane() {
    }

    /** The nest at x0, y0, z0's way in, or null if it has none. */
    @Nullable
    public static Lane find(Land land, int x0, int y0, int z0) {
        Lane best = null;
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4.0;
            double dx = Math.cos(a), dz = Math.sin(a);
            if (Math.abs(dx) < 1.0E-9) {
                dx = 0.0;
            }
            if (Math.abs(dz) < 1.0E-9) {
                dz = 0.0;
            }
            double openFrom = -1.0, mouth = -1.0;
            boolean done = false;
            for (double d = FIRST; d <= MOST; d += STEP) {
                if (best != null && mouth < 0.0 && d > best.mouth) {
                    break;                                  // no nearer mouth this way
                }
                double px = x0 + 0.5 + dx * d, pz = z0 + 0.5 + dz * d;
                int bottom = d <= LOW_UNTIL ? y0 : y0 + 1;
                boolean blocked = false, open = true;
                for (int x = Mth.floor(px - HALF); x <= Mth.floor(px + HALF) && !blocked; x++) {
                    for (int z = Mth.floor(pz - HALF); z <= Mth.floor(pz + HALF) && !blocked; z++) {
                        if (x == x0 && z == z0) {
                            continue;                       // the nest's own column (its egg, its chick)
                        }
                        for (int y = bottom; y <= y0 + 2; y++) {
                            if (land.solid(x, y, z)) {
                                blocked = true;
                                break;
                            }
                        }
                        open = open && land.skyOver(x, y0 + 3, z);
                    }
                }
                if (blocked) {
                    break;
                }
                if (mouth < 0.0) {
                    if (!open) {
                        openFrom = -1.0;
                    } else if (openFrom < 0.0) {
                        openFrom = d;
                    } else if (d - openFrom >= OPEN_RUN - 1.0E-9) {
                        mouth = d;
                    }
                } else if (!open) {
                    break;                                  // its line-up stretch must be open over
                } else if (d >= mouth + LINE_UP - 1.0E-9) {
                    done = true;
                    break;
                }
            }
            if (done && (best == null || mouth < best.mouth)) {
                best = new Lane(dx, dz, mouth);
            }
        }
        return best;
    }

    /** Where it lines up to glide in: {@link #LINE_UP} past the mouth, at its lane's height. */
    public static Vec3 lineUp(net.minecraft.core.BlockPos nest, Lane lane) {
        double d = lane.mouth + LINE_UP;
        return new Vec3(nest.getX() + 0.5 + lane.wayX * d, nest.getY() + FLY_AT, nest.getZ() + 0.5 + lane.wayZ * d);
    }
}

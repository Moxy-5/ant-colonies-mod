package com.antcolonies.client;

import com.antcolonies.entity.AbstractAntEntity;

import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Whether an insect stands behind solid ground, so that drawing it would show nothing (2026-12-24). Minecraft leaves out
 * only what lies beside the picture: a nest's insects under the ground in front of you cost as much as if they stood in
 * the open ({@code docs/plans/driver-ants-game/bodies.md}, "Ants nobody can see").
 *
 * <p>It never says so of an insect that can be seen. A line of sight runs through blocks that are not solid, one beside
 * the next, all inside the narrow body spanned by the insect's box and the eye. So the open blocks in that body are
 * walked from the insect towards the eye: if they do not reach it, no line does. (Trying a few lines, as the living
 * curtain does, could miss a crack.) What costs too much to tell counts as seen.
 *
 * <p>"Hidden" holds until the insect, the eye or any block changes, so an insect is there on the frame its wall is gone,
 * and one at rest in its nest costs next to nothing; "seen" holds for a few ticks, as nothing is lost by it. {@code -Dantcolonies.hiddenInsects=draw} draws them all.
 */
public final class OutOfSight {
    private static final boolean DRAW_ALL = "draw".equals(System.getProperty("antcolonies.hiddenInsects"));
    /** Nearer than this (blocks) an insect is always drawn. */
    private static final double NEAR = 4.0;
    /** Its legs and feelers, and the lift of a climber, may reach this far out of its box; with a load in its jaws, this far. */
    private static final double REACH = 0.5, LOAD_REACH = 1.0;
    /** The eye is taken as a cube this far each way, and a "hidden" holds while it has moved less than the second. */
    static final double EYE = 0.5, EYE_MOVED = 0.4;
    /** The box asked about is this much wider than need be, so that the answer holds for an insect that shifts a little. */
    private static final double SHIFT = 0.2;
    /** A "hidden" holds this long at most (nothing should need it), a "seen" this many ticks. */
    private static final long HOLDS_MILLIS = 1000L;
    private static final int SEEN_TICKS = 4;
    /** More open blocks than this are not walked: it counts as seen. */
    private static final int MOST_BLOCKS = 500;
    /** Half a block's diagonal is 0.87: a block farther than this from the body holds none of it (the rest is for the body's slant). */
    private static final double BLOCK = 1.0;

    /** Whether a block hides all that is behind it. */
    @FunctionalInterface
    interface Ground {
        boolean solid(int x, int y, int z);
    }

    /** What was found for one insect ({@link PoseMemory} keeps it). */
    static final class Found {
        private boolean hidden;
        private long tick = Long.MIN_VALUE / 2;
        // what "hidden" was found for
        private long millis;
        private int blocks;
        private boolean throughGround;
        private double eyeX, eyeY, eyeZ;
        private AABB box;
    }

    /**
     * Counts the changes of blocks in the player's world ({@code mixin/BlocksChangedMixin}). While it is 0 nobody is left
     * out: were the mixin not in, a "hidden" could outlast its wall.
     */
    private static int blocksChanged;

    // (only the drawing thread comes here)
    private static final LongOpenHashSet WALKED = new LongOpenHashSet();
    private static final LongArrayList TO_WALK = new LongArrayList();
    private static final BlockPos.MutableBlockPos AT = new BlockPos.MutableBlockPos();

    private OutOfSight() {
    }

    /** Whether the insect, drawn now with the eye there, would be all behind solid blocks. */
    public static boolean hides(AbstractAntEntity insect, double eyeX, double eyeY, double eyeZ) {
        if (DRAW_ALL || insect.distanceToSqr(eyeX, eyeY, eyeZ) < NEAR * NEAR) {
            return false;
        }
        if (blocksChanged == 0 || shownThroughBlocks(insect)) {
            return false;
        }
        Level level = insect.level();
        Found found = PoseMemory.of(insect).sight;
        long tick = level.getGameTime();
        if (!found.hidden && tick >= found.tick && tick - found.tick < SEEN_TICKS) {
            return false;
        }
        // (drawn anywhere between where it was and where it is)
        AABB box = insect.getBoundingBoxForCulling();
        box = box.minmax(box.move(insect.xOld - insect.getX(), insect.yOld - insect.getY(), insect.zOld - insect.getZ()))
                .inflate(insect.getLoad().isEmpty() ? REACH : LOAD_REACH);
        Entity viewer = Minecraft.getInstance().getCameraEntity();
        boolean throughGround = viewer != null && (viewer.noPhysics || viewer.isSpectator());
        long millis = Util.getMillis();
        if (found.hidden && found.blocks == blocksChanged && found.throughGround == throughGround && millis - found.millis < HOLDS_MILLIS
                && Math.abs(eyeX - found.eyeX) < EYE_MOVED && Math.abs(eyeY - found.eyeY) < EYE_MOVED && Math.abs(eyeZ - found.eyeZ) < EYE_MOVED
                && holds(found.box, box)) {
            return true;
        }
        box = box.inflate(SHIFT);
        found.hidden = hidden((x, y, z) -> {
            AT.set(x, y, z);
            return level.getBlockState(AT).isSolidRender(level, AT);
        }, box, new Vec3(eyeX, eyeY, eyeZ), throughGround);
        found.tick = tick + (insect.getId() & 3) - 3; // (not all looked at again on one tick)
        found.millis = millis;
        found.blocks = blocksChanged;
        found.throughGround = throughGround;
        found.eyeX = eyeX;
        found.eyeY = eyeY;
        found.eyeZ = eyeZ;
        found.box = box;
        return found.hidden;
    }

    /** A block of the player's world changed. */
    public static void blockChanged() {
        if (++blocksChanged == 0) {
            blocksChanged = 1;
        }
    }

    private static boolean holds(AABB outer, AABB inner) {
        return outer.minX <= inner.minX && outer.minY <= inner.minY && outer.minZ <= inner.minZ
                && outer.maxX >= inner.maxX && outer.maxY >= inner.maxY && outer.maxZ >= inner.maxZ;
    }

    /** A glow and a name are drawn through the ground, and a lead runs out to who holds it. */
    private static boolean shownThroughBlocks(AbstractAntEntity insect) {
        return Minecraft.getInstance().shouldEntityAppearGlowing(insect) || insect.hasCustomName() || insect.isLeashed();
    }

    /**
     * Whether no open way leads from the box to the eye inside the body the two span. An eye in a solid block sees out of
     * it (one that can fly into the ground: also if it only nearly touches one).
     */
    static boolean hidden(Ground ground, AABB box, Vec3 eye, boolean throughGround) {
        int ex0 = Mth.floor(eye.x - EYE), ex1 = Mth.floor(eye.x + EYE);
        int ey0 = Mth.floor(eye.y - EYE), ey1 = Mth.floor(eye.y + EYE);
        int ez0 = Mth.floor(eye.z - EYE), ez1 = Mth.floor(eye.z + EYE);
        if (ground.solid(Mth.floor(eye.x), Mth.floor(eye.y), Mth.floor(eye.z))) {
            return false;
        }
        if (throughGround) {
            for (int x = ex0; x <= ex1; x++) {
                for (int y = ey0; y <= ey1; y++) {
                    for (int z = ez0; z <= ez1; z++) {
                        if (ground.solid(x, y, z)) {
                            return false;
                        }
                    }
                }
            }
        }
        Vec3 middle = box.getCenter();
        double wide = 0.5 * Math.sqrt(box.getXsize() * box.getXsize() + box.getYsize() * box.getYsize() + box.getZsize() * box.getZsize());
        double narrow = EYE * Math.sqrt(3.0);
        double wayX = eye.x - middle.x, wayY = eye.y - middle.y, wayZ = eye.z - middle.z;
        double way = wayX * wayX + wayY * wayY + wayZ * wayZ;
        if (way < Mth.square(2.0 * (wide + narrow))) {
            return false; // (so near that the body is hardly longer than wide)
        }
        WALKED.clear();
        TO_WALK.clear();
        for (int x = Mth.floor(box.minX); x <= Mth.floor(box.maxX); x++) {
            for (int y = Mth.floor(box.minY); y <= Mth.floor(box.maxY); y++) {
                for (int z = Mth.floor(box.minZ); z <= Mth.floor(box.maxZ); z++) {
                    long at = BlockPos.asLong(x, y, z);
                    if (WALKED.add(at) && !ground.solid(x, y, z)) {
                        TO_WALK.add(at);
                    }
                }
            }
        }
        // The steps away from the eye go onto the pile first, then those towards it, the longest leg last: that is walked first.
        double ax = Math.abs(wayX), ay = Math.abs(wayY), az = Math.abs(wayZ);
        int longest = ax >= ay && ax >= az ? 0 : ay >= az ? 1 : 2;
        int shortest = ax < ay && ax < az ? 0 : ay < az && ay <= ax ? 1 : 2;
        int between = 3 - longest - shortest;
        while (!TO_WALK.isEmpty()) {
            long at = TO_WALK.popLong();
            int x = BlockPos.getX(at), y = BlockPos.getY(at), z = BlockPos.getZ(at);
            if (x >= ex0 && x <= ex1 && y >= ey0 && y <= ey1 && z >= ez0 && z <= ez1 || WALKED.size() > MOST_BLOCKS) {
                return false;
            }
            for (int step = 0; step < 6; step++) {
                int axis = step % 3 == 0 ? shortest : step % 3 == 1 ? between : longest;
                boolean towards = step >= 3;
                int nx = x + (axis == 0 ? wayX < 0 == towards ? -1 : 1 : 0);
                int ny = y + (axis == 1 ? wayY < 0 == towards ? -1 : 1 : 0);
                int nz = z + (axis == 2 ? wayZ < 0 == towards ? -1 : 1 : 0);
                double px = nx + 0.5 - middle.x, py = ny + 0.5 - middle.y, pz = nz + 0.5 - middle.z;
                double along = Mth.clamp((px * wayX + py * wayY + pz * wayZ) / way, 0.0, 1.0);
                double off = Mth.square(px - along * wayX) + Mth.square(py - along * wayY) + Mth.square(pz - along * wayZ);
                if (off > Mth.square(Mth.lerp(along, wide, narrow) + BLOCK)) {
                    continue;
                }
                long next = BlockPos.asLong(nx, ny, nz);
                if (WALKED.add(next) && !ground.solid(nx, ny, nz)) {
                    TO_WALK.add(next);
                }
            }
        }
        return true;
    }
}

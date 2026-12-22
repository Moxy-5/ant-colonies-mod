package com.antcolonies.savanna.animal;

import java.util.List;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * One insect's climb up into a bush to its roost and back down (the legs of {@code block/bush/BushHides}; 2026-12-09, the
 * user: crickets "crawl up into the bush so there fully covered"). It walks the bush's climbing line point to point at its
 * walk's pace, set on its place each tick by the game ({@code Placement}: a bush has nothing to stand on, and the game's own
 * gravity and walking would pull it off): in under the crown on the ground, up a stem and out along a branch to the roost,
 * where it sits; and back down the same way head first. Its heading is the line's way across the ground (kept on a stem
 * straight up or down), turned at most {@link #TURN} a tick, and where the line bends more than {@link #WALK_TURNING} it
 * turns on the spot first; its body is drawn pitched to the line's slope ({@code SmallCreature.drawnPitch}).
 * <p>
 * Every number my pick. Never saved: an insect loaded in a bush falls out of it (a block at most) and climbs again.
 */
final class BushClimb {
    /** Its turn a tick (degrees), and the most it may be off its way and still walk on while it turns. */
    static final float TURN = 15.0F, WALK_TURNING = 45.0F;
    /** A stretch of its line this steep or more counts as straight up or down (the horizontal under 0.3 of its length). */
    private static final double STEEP = 0.3;

    enum Stage { UP, ROOSTED, DOWN, DONE }

    private final List<Vec3> line;
    /** The point of its line it walks to next (up: on up the line; down: back down it). */
    private int next = 1;
    private Vec3 at;
    private float yaw, pitch;
    private boolean moving;
    private Stage stage = Stage.UP;

    /** Sets off up the line (from the ground outside the crown to its roost, world blocks) from where it stands. */
    BushClimb(List<Vec3> line, Vec3 from, float yaw) {
        this.line = line;
        this.at = from;
        this.yaw = yaw;
    }

    /** One tick on: turned toward its way and, unless it turns on the spot, moved along its line by {@code step} blocks. */
    void tick(double step) {
        moving = false;
        if (stage == Stage.ROOSTED || stage == Stage.DONE) {
            return;
        }
        Vec3 to = line.get(next);
        Vec3 d = to.subtract(at);
        double len = d.length(), flat = Math.sqrt(d.x * d.x + d.z * d.z);
        if (len < 1.0E-4) {
            reached();
            return;
        }
        float way = flat > STEEP * len ? (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90.0F : yaw;
        pitch = (float) Math.toDegrees(Math.atan2(d.y, flat));
        float off = Mth.wrapDegrees(way - yaw);
        yaw = Mth.wrapDegrees(yaw + Mth.clamp(off, -TURN, TURN));
        if (Math.abs(off) > WALK_TURNING) {
            return;                                     // a sharp bend: it turns there first
        }
        moving = true;
        if (len <= step) {
            at = to;
            reached();
        } else {
            at = at.add(d.scale(step / len));
        }
    }

    private void reached() {
        if (stage == Stage.UP) {
            if (++next >= line.size()) {
                next = line.size() - 1;
                stage = Stage.ROOSTED;
            }
        } else if (--next < 0) {
            next = 0;
            stage = Stage.DONE;
        }
    }

    /** Back down from where it is (on its way up or at its roost), head first: it turns round where it is. */
    void down() {
        if (stage == Stage.UP || stage == Stage.ROOSTED) {
            stage = Stage.DOWN;
            next = Math.max(0, next - 1);               // (on its way up it is between this point and the next; roosted, on the last)
        }
    }

    Stage stage() {
        return stage;
    }

    Vec3 at() {
        return at;
    }

    float yaw() {
        return yaw;
    }

    /** Its body's slope (degrees, nose up). */
    float pitch() {
        return pitch;
    }

    /** Whether it stepped along its line this tick (its walk is played). */
    boolean moving() {
        return moving;
    }

    /** Its roost (its line's end). */
    Vec3 roost() {
        return line.getLast();
    }
}

package com.antcolonies.savanna.curtain;

/**
 * The open room round a living curtain, in the curtain's own coordinates (blocks; 0 0 0 the middle of its floor, z grows to the
 * player's side): where its walls are and which of the two holes at the back of the side walls are open.
 *
 * @param own whether it is {@link CurtainRoom}'s hollow, with its drifts of earth and the three walls that go up whole there; in any other room
 *            the ants climb the back wall
 */
public record CurtainSpace(float left, float right, float back, float front, boolean leftHole, boolean rightHole, boolean own) {
    /** {@link CurtainRoom}'s, with a niche of a block at each side. */
    public static final CurtainSpace USUAL = new CurtainSpace(-2.99F, 2.99F, -CurtainPlan.HALF_DEPTH, CurtainPlan.HALF_DEPTH, true, true, true);

    public CurtainSpace {
        left = Math.clamp(left, -8.0F, -0.8F);
        right = Math.clamp(right, 0.8F, 8.0F);
        back = Math.clamp(back, -8.0F, -0.5F);
        front = Math.clamp(front, 0.5F, 8.0F);
        if (!leftHole && !rightHole) {          // they must come from somewhere
            leftHole = rightHole = true;
        }
    }

    /** How far off the wall on one side is ({@code side} -1: left, 1: right). */
    float wall(float side) {
        return side < 0 ? -left : right;
    }

    /** The side by whose hole an ant at {@code x} comes and goes: her own, or the other where hers is shut. */
    float holeSide(float x) {
        float own = x < 0 ? -1.0F : 1.0F;
        return own < 0 && !leftHole || own > 0 && !rightHole ? -own : own;
    }

    /** The middle of the holes and how far to each side of it they walk. */
    float holeZ() {
        return own ? CurtainMotion.HOLE_Z : back + 0.5F;
    }

    float holeWide() {
        return own ? 0.25F : 0.2F;
    }

    /** On the floor, a little off the walls. */
    float insideX(float x) {
        return Math.clamp(x, left + 0.19F, right - 0.19F);
    }

    float insideZ(float z) {
        return Math.clamp(z, back + 0.12F, front - 0.12F);
    }

    boolean has(float x, float z) {
        return x > left + 0.1F && x < right - 0.1F && z > back + 0.05F && z < front - 0.05F;
    }
}

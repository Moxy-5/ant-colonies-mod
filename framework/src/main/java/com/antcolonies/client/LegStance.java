package com.antcolonies.client;

import com.antcolonies.entity.body.BodyPlans;
import com.antcolonies.entity.body.LostLegs;

/**
 * Client: how far in one insect stands with each of its six feet (the legs-in walk, {@code docs/plans/half-tunnels.md}
 * piece 1). 1: as its clip has it; 0.55: that much of the way out from its middle line. The rules:
 * <ul>
 * <li>A foot keeps the stance it was set down with for as long as it is on the ground, so it never slides. It changes
 * while it is in the air, to the stance of the place where it will come down. So the pairs change one after another,
 * the front one first, by themselves.
 * <li>Whether a foot is down, how far it swings and where it lands are read from the drawn legs themselves, so any walk
 * of any model does.
 * <li>Standing still, a foot that stands too wide or too narrow (a block was put there, it stopped early) takes one
 * little step, one foot after another.
 * <li>In a fight every leg goes out at once.
 * </ul>
 * Lengths are model pixels, times are ticks. {@code width} is how far apart its widest feet stand at rest: heights and
 * strides are shares of it, so a big model and a small one go by the same rules.
 */
public final class LegStance {
    /** A foot is on the ground below this height, a share of the width (a walking step rises to 0.085). */
    private static final double DOWN = 0.026;
    /** A foot lifted higher than a step (cleaning a feeler) goes back to the clip's own place, from here to twice it. */
    private static final double RAISED = 0.13;
    /** How far a foot goes from lifting to landing before a whole step was seen, and at least; shares of the width. */
    private static final double USUAL_STEP = 0.36;
    private static final double LEAST_STEP = 0.1;
    /** The part of a stride the body walks while a foot is in the air. */
    private static final double IN_THE_AIR = 0.45;
    /** Not drawn for this long, it starts anew. */
    private static final double FORGET = 10.0;
    /** The legs go out for a fight in this long, and stay out this long after the last blow. */
    private static final double OUT_TICKS = 3.0;
    private static final double FIGHT_TICKS = 40.0;
    /** A foot this long at one place under the body belongs to one that stands still; a little step of its own takes this long. */
    private static final double STILL_TICKS = 10.0;
    /** The ground carries a foot back under a walking body: more than this a tick, a share of the width. */
    private static final double STILL = 0.006;
    private static final double STEP_TICKS = 4.0;
    private static final double STEP_HEIGHT = 0.06;
    /** A foot takes a step of its own only when its stance is this far off. */
    private static final double STEP_FROM = 0.06;

    /** The stance a foot should have when it is set down this far behind the body's middle ({@code back}); NaN: cannot say. */
    public interface Room {
        double stance(int leg, double back);
    }

    private static final class Foot {
        boolean down;
        /** The stance now, the one it was lifted with, and the one it goes to. */
        double stance = 1.0;
        double from = 1.0;
        double to = 1.0;
        /** Where it was at the last frame, set down and lifted (x, z in the clip's pose). */
        double x;
        double z;
        double landX;
        double landZ;
        double liftX;
        double liftZ;
        /** How far it goes from where it is lifted to where it lands. */
        double step;
        double stillSince;
        /** When its own little step began (NaN: none), and how high it is in it. */
        double stepping = Double.NaN;
        double hop;
    }

    private final Foot[] feet = new Foot[6];
    private double last = Double.NaN;
    private double fightUntil = Double.NEGATIVE_INFINITY;
    private boolean seenOut;

    public LegStance() {
        for (int i = 0; i < 6; i++) {
            feet[i] = new Foot();
        }
    }

    /** The stance of a foot now (1: as the clip has it). */
    public double stance(int leg) {
        return feet[leg].stance;
    }

    /** How high the foot is lifted over the clip's, in a little step of its own (a share of the width). */
    public double hop(int leg) {
        return feet[leg].hop;
    }

    /**
     * How much of the clip's change is kept for a foot at this height: all of it up to a step's, none for a foot held high
     * (at its feelers).
     */
    static double share(double height, double width) {
        return 1.0 - smooth(height / (RAISED * width) - 1.0);
    }

    /**
     * The stance for the room there is ({@code left} and {@code right} of the middle line) and a width of the feet, all in
     * pixels of a block: narrow enough that a nestmate as big can come past, and never wider than the wall on that
     * foot's side; 1 where there is room for both with their legs out.
     */
    public static double forRoom(double left, double right, boolean leftSide, double width, BodyPlans.LegsIn rule) {
        double both = ((left + right) / 2.0 - rule.beside()) / width;
        double own = ((leftSide ? left : right) - WALL) / (width / 2.0);
        return Math.clamp(Math.min(both, own), rule.least(), 1.0);
    }

    /** Room between a foot's end and the wall beside it (pixels of a block: half the foot's thickness, and a little). */
    private static final double WALL = 0.4;

    /**
     * How far to look to each side for {@link #forRoom} (pixels of a block): with this much on both sides together the legs
     * are out.
     */
    static double reach(double width, BodyPlans.LegsIn rule) {
        return 2.0 * (width + rule.beside());
    }

    /**
     * One frame in which nothing is near and every leg stands as the clip has it (instead of {@link #frame}): when a wall
     * comes, its feet are known to stand wide, and step in one after another.
     */
    void allOut(double now) {
        last = now;
        seenOut = true;
    }

    /**
     * One frame.
     *
     * @param now the time (ticks and the part of one)
     * @param width how far apart its widest feet stand at rest
     * @param stride how far it walks in one play of its walk (NaN: it plays no walk)
     * @param fighting whether a blow is under way
     * @param lost the legs it has lost ({@link LostLegs})
     * @param ends where the ends of its feet are in the clip's pose: x, y, z for each leg
     * @param rest where they are at rest
     */
    public void frame(double now, double width, double stride, boolean fighting, int lost, double[] ends, double[] rest, Room room) {
        double passed = now - last;
        boolean anew = !(passed >= 0.0 && passed <= FORGET);
        boolean wasOut = seenOut && !anew;
        seenOut = false;
        last = now;
        if (anew) {
            fightUntil = Double.NEGATIVE_INFINITY;
            passed = 0.0;
        }
        if (fighting) {
            fightUntil = now + FIGHT_TICKS;
        }
        boolean out = now < fightUntil;
        boolean oneSteps = false;
        for (Foot foot : feet) {
            oneSteps |= !Double.isNaN(foot.stepping);
        }
        for (int i = 0; i < 6; i++) {
            Foot foot = feet[i];
            double x = ends[i * 3];
            double z = ends[i * 3 + 2];
            boolean down = ends[i * 3 + 1] < DOWN * width;
            foot.hop = 0.0;
            if (LostLegs.isGone(lost, i)) {
                continue;
            }
            if (anew || wasOut) {
                foot.step = USUAL_STEP * width;
                foot.landX = rest[i * 3];
                foot.landZ = rest[i * 3 + 2] - foot.step / 2.0;
                foot.liftX = x;
                foot.liftZ = z;
                foot.stillSince = now - STILL_TICKS;
                foot.stepping = Double.NaN;
                foot.to = out || wasOut ? 1.0 : known(room.stance(i, z), 1.0);
                foot.from = foot.to;
                foot.stance = foot.to;
            } else if (out) {
                foot.stance = Math.min(1.0, foot.stance + passed / OUT_TICKS);
                foot.from = foot.stance;
                foot.to = 1.0;
                foot.stepping = Double.NaN;
                foot.stillSince = now;
                foot.liftX = x;
                foot.liftZ = z;
            } else if (down) {
                onTheGround(foot, i, now, passed, x, z, width, stride, room, oneSteps);
                oneSteps |= !Double.isNaN(foot.stepping);
            } else {
                inTheAir(foot, i, x, z, rest[i * 3], rest[i * 3 + 2], width, stride, room);
            }
            foot.down = down;
            foot.x = x;
            foot.z = z;
        }
    }

    private static void onTheGround(Foot foot, int leg, double now, double passed, double x, double z, double width,
            double stride, Room room, boolean oneSteps) {
        // (at few pictures a second a whole swing can fall between two of them: the foot is suddenly far ahead)
        boolean swungUnseen = foot.down && foot.z - z > 0.2 * width;
        if (!foot.down || swungUnseen) {
            if (swungUnseen) {
                foot.to = known(room.stance(leg, z), foot.stance);
                foot.stance = foot.to;
            } else if (!Double.isNaN(stride) || Math.hypot(x - foot.liftX, z - foot.liftZ) > 0.5 * foot.step) {
                foot.stance = foot.to;                      // the last bit of its swing, between two pictures
            }
            foot.from = foot.stance;
            foot.landX = x;
            foot.landZ = z;
            foot.stillSince = now;
            foot.stepping = Double.NaN;
            return;
        }
        if (Math.hypot(x - foot.x, z - foot.z) > STILL * passed * width) {
            foot.stillSince = now;
        }
        if (!Double.isNaN(foot.stepping)) {
            double done = (now - foot.stepping) / STEP_TICKS;
            foot.stance = foot.from + (foot.to - foot.from) * smooth(done);
            foot.hop = done < 1.0 ? STEP_HEIGHT * Math.sin(Math.PI * done) : 0.0;
            if (done >= 1.0) {
                foot.stance = foot.to;
                foot.from = foot.to;
                foot.stepping = Double.NaN;
            }
        } else if (!oneSteps && now - foot.stillSince > STILL_TICKS) {
            double wanted = known(room.stance(leg, z), foot.stance);
            if (Math.abs(wanted - foot.stance) > STEP_FROM) {
                foot.from = foot.stance;
                foot.to = wanted;
                foot.stepping = now;
            }
        }
    }

    private static void inTheAir(Foot foot, int leg, double x, double z, double restX, double restZ, double width, double stride, Room room) {
        if (foot.down) {
            // Just lifted: it will land where it landed the last time. (But if the ground carried it less than a step of this
            // walk since, it was not set down in this walk: then half a step before its place at rest.)
            foot.liftX = foot.x;
            foot.liftZ = foot.z;
            double carried = (1.0 - IN_THE_AIR) * stride;
            if (Math.hypot(foot.x - foot.landX, foot.z - foot.landZ) < 0.6 * carried) {
                foot.landX = restX;
                foot.landZ = restZ - carried / 2.0;
            }
            foot.step = Math.max(LEAST_STEP * width, Math.hypot(foot.x - foot.landX, foot.z - foot.landZ));
            foot.from = foot.stance;
            foot.stepping = Double.NaN;
        }
        double done = Math.min(1.0, Math.hypot(x - foot.liftX, z - foot.liftZ) / foot.step);
        // The body goes on while the foot is in the air: it lands that much farther along than it looks from here.
        double walkedMeanwhile = Double.isNaN(stride) ? 0.0 : IN_THE_AIR * stride * (1.0 - done);
        foot.to = known(room.stance(leg, foot.landZ - walkedMeanwhile), foot.to);
        foot.stance = foot.from + (foot.to - foot.from) * smooth(done);
    }

    private static double known(double stance, double otherwise) {
        return Double.isNaN(stance) ? otherwise : stance;
    }

    static double smooth(double v) {
        double c = Math.clamp(v, 0.0, 1.0);
        return c * c * (3.0 - 2.0 * c);
    }
}

package com.antcolonies.savanna.animal;

import java.util.EnumSet;

import javax.annotation.Nullable;

import com.antcolonies.entity.body.Duets;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

/**
 * The king baboon spider's hunt (the hunt plan's part C, {@code docs/plans/spider-hunt.md}, "What a player sees"; 2026-12-04).
 * Animals are fun first: inspired by the real tarantula's night hunt, every number my pick.
 * <p>
 * Out of its burrow, at any hour, fed or not (2026-12-05, the user: it goes for prey "anytime the spider sees prey"; a
 * spider with no burrow, a pet's, too), it feels for prey ({@link #feel}): an insect within {@link #FEEL} blocks that one of its catches fits
 * (its duet table, {@link KingBaboonSpiderEntity#DUETS}: one for its kind and the two's sizes). Standing, it pivots round
 * to it in quick jerky steps ({@code sense_turn_left}, {@code _right}, about 30 degrees each), then walks toward it till
 * {@link #CREEP_OUTSIDE} outside what its prey notices on the move, then creeps ({@code creep}: low and slow, under the speed an insect notices,
 * {@link PreyInsect#SEEN_MOVING}), frozen whenever its prey moves. It comes to the catch's first spot beside its prey along
 * the catch's first heading, round its prey rather than past it, and plays the catch there, set on its prey where it
 * stands as it stands ({@link Duets.Stage#onB}), while its prey is unaware: chewing or resting still. It gives up on prey
 * gone past {@link #LOSE}, scared, taken by another, or still uncaught after {@link #GIVE_UP}.
 */
final class SpiderHunt {
    /** It feels prey this far off (blocks; the plan's). */
    static final double FEEL = 6.0;
    /**
     * It walks in to this much outside what its prey notices on the move ({@link PreyInsect#dangerReach}) and creeps the
     * rest (blocks; my pick): 2.5 blocks from a cricket or a shield bug (the plan's 2.5), 3 from a sun beetle, which minds
     * the spider walking within 2.5 (2026-12-08: walked in to 2.5, its last steps startled the beetle at 2.48 and it ran).
     */
    static final double CREEP_OUTSIDE = 0.5;
    /** It gives up on prey past this far (blocks), or after this long (ticks: 90 s). */
    static final double LOSE = 8.0;
    static final int GIVE_UP = 1800;
    /**
     * Its way bending more than this (degrees) and it pivots round to it (its quick stepping pivot clip, about 30): prey
     * felt round it before setting off, and in the creep a turn onto its last line or toward prey that moved.
     */
    static final float PIVOT_OVER = SmallCreature.PIVOT_OVER;
    /** It comes in to its first spot along its first heading from this far back (blocks at size 1). */
    static final double LEAD_IN = 0.5;
    /** On its way it keeps this much clear of its prey (blocks, past their two half widths). */
    static final double CLEAR = 0.1;
    /** A prey given up on is left alone this long (ticks: 30 s). */
    static final int LEAVE = 600;
    /**
     * Its turn in the creep, at most a tick (degrees), on its way and squaring up on its spot: its creep's legs step on
     * as it bends, so its feet slide only a little (0.3 to 0.4 model px a degree); a bigger bend is a pivot (the hunt's
     * film, 2026-12-04: turned by Minecraft's own steering, 10 to 20 degrees a tick, the creeping spider's feet slid
     * 3 to 4 px a tick).
     */
    static final float CREEP_TURN = 1.5F;
    /**
     * It begins the catch only this near its first spot (blocks at size 1: 0.9 model px) and turned onto its first
     * heading within this (degrees): the catch's first ticks ease it the rest of the way, and begun at the edge of the
     * duet's own allowance (0.2 blocks, 15 degrees) its feet slid 4.5 px a tick as it was pulled onto its spot (found in
     * the hunt's film, 2026-12-04). The duet's ease takes the 4 ticks of the catch's blend, smoothly, its quickest tick
     * 1.5 times the even pace: from 0.02 that is 0.0075 blocks a tick (0.34 px, its creep's own pace), where from 0.03 it
     * was 0.011 and the stalk test now and then took it for a pull (2026-12-04, C2's run).
     */
    static final double ON_SPOT = 0.02;
    static final float ON_HEADING = 2.0F;

    private SpiderHunt() {
    }

    /** Its drawn size (blocks a model px at size 1 times its size): what a duet's sizes are judged by. */
    static double drawn(SmallCreature c) {
        return c.modelScale() * c.getScale();
    }

    /** The catch for this prey: the table's duet with it as partner whose sizes it misses least, if any fits. */
    @Nullable
    static Duets.Duet duetFor(KingBaboonSpiderEntity s, SmallCreature prey) {
        Duets.Duet best = null;
        double miss = Double.MAX_VALUE;
        for (Duets.Duet d : KingBaboonSpiderEntity.DUETS.all()) {
            double m = d.sizeMiss(drawn(s), drawn(prey));
            if (d.partner().equals(prey.model()) && d.fitsSizes(drawn(s), drawn(prey)) && m < miss) {
                best = d;
                miss = m;
            }
        }
        return best;
    }

    /**
     * Whether it takes this as prey (2026-12-05, the user: "whatever bug is considered as prey"): an insect one of its
     * catches fits (its duet table says which kinds and sizes: a new prey is a new catch in it), alive, its own (not held,
     * in no duet, not led by a test or the film, not up in a bush out of its reach), not a kind it spat out tonight. One judge for the hunt, the strike at its
     * mouth and the footsteps that wake it.
     */
    static boolean isPrey(KingBaboonSpiderEntity s, SmallCreature c) {
        return c instanceof PreyInsect p && p.isAlive() && !p.isRemoved() && !p.held() && !p.duet().on() && !p.led && !p.inBush()
                && !s.shuns(p) && duetFor(s, p) != null;
    }

    /** Whether this prey may be stalked now: its prey, not running, not one it gave up on a moment ago. */
    static boolean huntable(KingBaboonSpiderEntity s, PreyInsect p) {
        return isPrey(s, p) && !p.fleeing() && !(p.getUUID().equals(s.leftPrey) && s.tickCount < s.leftUntil);
    }

    /** Whether this catch ends with its prey dead in its jaws (a {@code dead} beat); else it lets it go (the shield bug's stink). */
    static boolean kills(@Nullable Duets.Duet d) {
        return d == null || d.beats().stream().anyMatch(b -> b.name().equals("dead"));
    }

    /** The nearest prey it feels (within {@link #FEEL}), or null. */
    @Nullable
    static PreyInsect feel(KingBaboonSpiderEntity s) {
        PreyInsect best = null;
        double bestD = FEEL * FEEL;
        for (PreyInsect p : s.level().getEntitiesOfClass(PreyInsect.class, s.getBoundingBox().inflate(FEEL, 2.0, FEEL))) {
            double d = s.distanceToSqr(p);
            if (d < bestD && huntable(s, p)) {
                bestD = d;
                best = p;
            }
        }
        return best;
    }

    /** Whether its prey is unaware and still: chewing or resting, nothing near it, not moving. */
    static boolean unaware(PreyInsect p) {
        byte d = p.doing();
        return p.danger == null && !p.fleeing() && !PreyInsect.moving(p) && !p.walking() && (d == SmallCreature.CALM || d == p.feedDoing());
    }

    /**
     * Where it heads now on its way to its first spot: its lead-in point behind the spot (or the spot itself once on the
     * lead-in line), and round its prey by a point beside it while the straight way would pass it (worked out again every
     * tick, so the way bends round smoothly).
     */
    static Vec3 wayTo(KingBaboonSpiderEntity s, SmallCreature prey, Vec3 spot, float facing, double size) {
        double r = facing * Mth.DEG_TO_RAD;
        double fx = -Math.sin(r), fz = Math.cos(r), lead = LEAD_IN * size;
        double rx = s.getX() - spot.x, rz = s.getZ() - spot.z;
        double back = -(rx * fx + rz * fz), side = Math.abs(rx * fz - rz * fx);
        if (back >= -0.05 && back <= lead + 0.3 && side <= 0.12 || Math.hypot(rx, rz) <= Duets.READY * size) {
            return spot;                                // on its lead-in line, or all but there: straight in (the spot is
        }                                               // nearer its prey than it keeps clear on its way: no going round)
        Vec3 to = new Vec3(spot.x - fx * lead, spot.y, spot.z - fz * lead);
        double clear = 0.5 * (s.getBbWidth() + prey.getBbWidth()) + CLEAR;
        Vec3 c = prey.position();
        if (!passesNear(s.position(), to, c, clear)) {
            return to;
        }
        double a = Math.atan2(s.getZ() - c.z, s.getX() - c.x), b = Math.atan2(to.z - c.z, to.x - c.x);
        double mid = a + Mth.wrapDegrees(Math.toDegrees(b - a)) * Mth.DEG_TO_RAD / 2.0;
        double reach = Math.max(Math.hypot(to.x - c.x, to.z - c.z), clear * 1.5);
        return new Vec3(c.x + Math.cos(mid) * reach, to.y, c.z + Math.sin(mid) * reach);
    }

    /** Whether the straight way from p to q comes within r of c (over the ground). */
    static boolean passesNear(Vec3 p, Vec3 q, Vec3 c, double r) {
        double vx = q.x - p.x, vz = q.z - p.z, len2 = vx * vx + vz * vz;
        double t = len2 < 1.0E-6 ? 0.0 : Mth.clamp(((c.x - p.x) * vx + (c.z - p.z) * vz) / len2, 0.0, 1.0);
        double dx = p.x + vx * t - c.x, dz = p.z + vz * t - c.z;
        return dx * dx + dz * dz < r * r;
    }

    /** The stalk: the pivots, the walk in, the creep and the freezes, and the catch begun on its spot. */
    static final class HuntGoal extends Goal {
        private final KingBaboonSpiderEntity s;
        @Nullable
        private PreyInsect prey;
        private int since;
        private boolean pivoted;
        @Nullable
        private Vec3 routedTo;
        private int routedAt;

        HuntGoal(KingBaboonSpiderEntity s) {
            this.s = s;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        /** Its counts are in ticks: it runs every tick (Minecraft runs a goal every other tick unless it asks). */
        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public boolean canUse() {
            return s.mayHunt() && s.felt != null;
        }

        @Override
        public boolean canContinueToUse() {
            return s.mayHunt() && prey != null;
        }

        @Override
        public void start() {
            prey = s.felt;
            since = 0;
            pivoted = false;
            routedTo = null;
            s.halt();
            if (s.doing() != SmallCreature.CALM && !s.pivoting()) {
                s.setDoing(SmallCreature.CALM);
            }
        }

        @Override
        public void tick() {
            PreyInsect p = prey;
            Duets.Duet d = p == null ? null : duetFor(s, p);
            if (p == null || d == null || !huntable(s, p) || s.distanceTo(p) > LOSE || ++since > GIVE_UP) {
                giveUp();
                return;
            }
            if (s.pivoting()) {
                return;                                 // (its tick turns it as its pivot's clip steps round)
            }
            double size = d.stageSize(drawn(s), drawn(p));
            Duets.Stage st = Duets.Stage.onB(d, p.position(), p.yBodyRot, size);
            Vec3 spot = st.spot(d, false);
            float facing = st.firstFacing(d, false);
            if (!s.creeping()) {
                if (Math.hypot(p.getX() - s.getX(), p.getZ() - s.getZ()) > p.dangerReach(s) + CREEP_OUTSIDE) {
                    walkIn(p, spot, facing, size);
                    return;
                }
                s.halt();
                s.setCreeping(true);
            }
            if (s.doing() != SmallCreature.CALM) {
                s.setDoing(SmallCreature.CALM);
            }
            if (PreyInsect.moving(p) || p.walking()) {
                stand();                                // its prey moves: it freezes
                return;
            }
            if (Math.hypot(spot.x - s.getX(), spot.z - s.getZ()) <= ON_SPOT * size) {
                stand();
                float off = Mth.wrapDegrees(facing - s.getYRot());
                if (Math.abs(off) > PIVOT_OVER) {
                    s.pivot(off < 0.0F);
                    return;
                }
                if (Math.abs(off) > ON_HEADING) {
                    s.turnTo(facing, CREEP_TURN);       // squared up on its spot first
                    return;
                }
                if (st.ready(d, false, s) && unaware(p) && Duets.fits(d, st, s, p, e -> e instanceof PreyInsect o && o.free())) {
                    Duets.begin(d, st, s, p);
                    scatter(d, st, p);
                    prey = null;
                }
                return;
            }
            creepTo(wayTo(s, p, spot, facing, size));
        }

        /**
         * A creep's tick toward a place: turned toward it at most {@link #CREEP_TURN}, or pivoted when it lies more than
         * {@link #PIVOT_OVER} round, and pushed on straight ahead (Minecraft's move control, sent to a place ahead on its
         * heading, turns it no further).
         */
        private void creepTo(Vec3 to) {
            float want = (float) (Mth.atan2(to.z - s.getZ(), to.x - s.getX()) * Mth.RAD_TO_DEG) - 90.0F;
            float off = Mth.wrapDegrees(want - s.getYRot());
            if (Math.abs(off) > PIVOT_OVER) {
                stand();
                s.pivot(off < 0.0F);                    // (Minecraft's yaw down is a turn to the left)
                return;
            }
            s.turnTo(want, CREEP_TURN);
            double r = s.getYRot() * Mth.DEG_TO_RAD, ahead = Math.hypot(to.x - s.getX(), to.z - s.getZ());
            s.getNavigation().stop();
            s.getMoveControl().setWantedPosition(s.getX() - Math.sin(r) * ahead, s.getY(), s.getZ() + Math.cos(r) * ahead,
                    s.speedFor(s.pace("creep")));
        }

        /** Standing, it first pivots round to its prey; then it walks toward its way in, on a route. */
        private void walkIn(PreyInsect p, Vec3 spot, float facing, double size) {
            if (!pivoted) {
                if (s.onTheWay()) {
                    s.halt();
                }
                float want = (float) (Mth.atan2(p.getZ() - s.getZ(), p.getX() - s.getX()) * Mth.RAD_TO_DEG) - 90.0F;
                float off = Mth.wrapDegrees(want - s.getYRot());
                if (Math.abs(off) > PIVOT_OVER) {
                    s.pivot(off < 0.0F);                // (Minecraft's yaw down is a turn to the left)
                    return;
                }
                pivoted = true;
            }
            if (s.doing() != SmallCreature.CALM) {
                s.setDoing(SmallCreature.CALM);
            }
            Vec3 to = wayTo(s, p, spot, facing, size);
            if (routedTo == null || !s.onTheWay() || routedTo.distanceToSqr(to) > 0.75 * 0.75
                    || s.tickCount - routedAt > 40) {       // (off its feet go waits: BUGS 590)
                routedTo = to;
                routedAt = s.tickCount;
                if (!s.go(to.x, to.y, to.z, s.pace("walk"))) {
                    giveUp();                           // no way there
                }
            }
        }

        /**
         * The pounce sends every other insect on its stage running (BUGS 582): each answers as its kind does when
         * startled (the sun beetle flies off by day), else it runs from the spider. So none is in the way as the two
         * meet, and a second insect beside its prey no longer keeps the spider from striking.
         */
        private void scatter(Duets.Duet d, Duets.Stage st, PreyInsect p) {
            for (PreyInsect other : Duets.inRing(d, st, s, p, PreyInsect.class)) {
                if (other.free() && !other.held() && !other.startled(s)) {
                    other.flee(s.position());
                }
            }
        }

        /** Still where it is (frozen mid-creep). */
        private void stand() {
            s.halt();
            s.getMoveControl().setWantedPosition(s.getX(), s.getY(), s.getZ(), 0.0);
        }

        private void giveUp() {
            if (prey != null) {
                s.leftPrey = prey.getUUID();
                s.leftUntil = s.tickCount + LEAVE;
            }
            prey = null;
            s.felt = null;
        }

        @Override
        public void stop() {
            prey = null;
            s.setCreeping(false);
            if (!s.duet().on()) {
                s.halt();
            }
        }
    }
}

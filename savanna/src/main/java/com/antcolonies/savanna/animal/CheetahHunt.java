package com.antcolonies.savanna.animal;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

import javax.annotation.Nullable;

import com.antcolonies.entity.body.Duets;
import com.antcolonies.savanna.SavannaMod;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

/**
 * The cheetah's hunt ({@code docs/plans/cheetah.md}; every number my pick):
 * <ol>
 * <li><b>Up to the herd</b>: at a trot till {@link #CREEP_FROM} blocks off.</li>
 * <li><b>The stalk</b>: low and slow, frozen in mid step whenever the one it is after stands head up and faces it. With
 * its prey's head down it comes right up; else it bursts out from {@link #BURST} blocks, or when the herd notices it.</li>
 * <li><b>The chase</b>: its sprint builds up over {@link #RAMP_TICKS} and lasts {@link #SPRINT_TICKS}; then it is spent and
 * gives up. An impala runs a little slower but twists off its own way, so many get away.</li>
 * <li><b>The catch</b>: one of Neon's three duets by the gait it is in, set on the prey as it runs. A duet needs flat open
 * ground; where none fits, it leaps ({@code pounce}) and the impala falls where it was.</li>
 * </ol>
 * So the herds hold their numbers it takes only grown ones, from a herd with at least {@link #HERD_FLOOR} grown (never its
 * only ram), and after a kill none for {@link #FULL_TICKS}.
 */
final class CheetahHunt extends Goal {
    /** A herd with fewer grown impala than this is left alone. */
    static final int HERD_FLOOR = 6;
    /** It looks for prey this far off (blocks), creeps from here, bursts out from here, and has lost it past this. */
    static final double SIGHT = 48.0, CREEP_FROM = 32.0, BURST = 8.0, NOTICED_TOO_FAR = 22.0, LOST = 48.0;
    /** The stalk's longest, the sprint's build-up and length, the panting after a chase, after a kill (ticks). */
    static final int STALK_TICKS = 1800, RAMP_TICKS = 40, SPRINT_TICKS = 270, SPENT_TICKS = 600, PANT_TICKS = 300;
    /** The next try after one that failed (an eager one's sooner), and full after a kill: three days (ticks). */
    static final int TRY_AGAIN = 4000, TRY_AGAIN_EAGER = 1200, FULL_TICKS = 72000;
    /** Bites in its meal. */
    static final int MEAL = 8;
    /** This near its prey (blocks) with no duet fitting for this long (ticks), it leaps; the leap's clip lands at this tick. */
    static final double LEAP_NEAR = 2.6;
    static final int NO_ROOM_TICKS = 25, LEAP_LANDS = 14;

    private static final int NEAR_UP = 0, STALK = 1, CHASE = 2, CATCH = 3, OVER = 4;
    private final CheetahEntity c;
    private int step, since, close, looked;

    CheetahHunt(CheetahEntity c) {
        this.c = c;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (!c.free() || c.frightened() || !c.hungry() || c.tickCount < c.restUntil || c.panting() || !c.onGround() || c.isInWater()
                || c.lyingUp() && !c.eager || (c.tickCount + c.getId()) % 40 != 0) {
            return false;
        }
        c.prey = choose(c);
        return c.prey != null;
    }

    @Override
    public boolean canContinueToUse() {
        return c.free() && step != OVER && c.prey != null && (step == CATCH || !c.frightened());
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        com.antcolonies.savanna.watch.WildTally.note(c, "hunt begun");
        go(NEAR_UP);
    }

    @Override
    public void stop() {
        c.setHunt(0);
        c.prey = null;
        c.getNavigation().stop();
        if (c.doing() == CheetahEntity.LAUNCH || c.doing() == CheetahEntity.POUNCE) {
            c.setDoing(CheetahEntity.CALM);
        }
        if (c.meal <= 0 && c.nextTry < c.level().getGameTime()) {
            c.nextTry = c.level().getGameTime() + 400;        // scared off in the middle: a breath before the next
        }
    }

    private void go(int next) {
        step = next;
        since = c.tickCount;
        close = 0;
        c.setHunt(next == STALK ? 1 : next == CHASE ? 2 : 0);
    }

    /** The hunt has failed: spent from a sprint it brakes and lies panting; the next try waits. */
    private void giveUp(String why) {
        SavannaMod.LOGGER.info("[cheetah] {} gives up at {}: {}", c.getId(), c.blockPosition().toShortString(), why);
        com.antcolonies.savanna.watch.WildTally.note(c, "gives up: " + why.replaceAll("[0-9][0-9.]*", "n"));
        c.nextTry = c.level().getGameTime() + (c.eager ? TRY_AGAIN_EAGER : TRY_AGAIN);
        if (step == CHASE) {
            c.getNavigation().stop();
            c.setDoing(CheetahEntity.BRAKE);
            c.restUntil = c.tickCount + SPENT_TICKS;
            c.pantDue = true;
        }
        step = OVER;
    }

    // --- whom ---------------------------------------------------------------------------------------------------------

    /** The nearest impala it may take within {@link #SIGHT}, or null. */
    @Nullable
    static ImpalaEntity choose(CheetahEntity c) {
        List<ImpalaEntity> seen = new ArrayList<>(c.level().getEntitiesOfClass(ImpalaEntity.class, c.getBoundingBox().inflate(SIGHT, 12.0, SIGHT)));
        seen.sort(java.util.Comparator.comparingDouble(c::distanceToSqr));
        for (ImpalaEntity i : seen) {
            if (mayTake(i, c.eager)) {
                return i;
            }
        }
        return null;
    }

    /** Whether this impala may be hunted: grown, no player's own, on dry ground, of a herd that can spare it (an eager one's first hunt minds no herd). */
    static boolean mayTake(ImpalaEntity i, boolean eager) {
        if (!i.isAlive() || !i.grownUp() || i.caught() || i.isInWater() || com.antcolonies.animal.PlayersOwn.is(i)) {
            return false;
        }
        if (eager) {
            return true;
        }
        int grown = 1, rams = i.life().isMale() ? 1 : 0;
        for (ImpalaEntity m : i.herd()) {
            if (m != i && m.isAlive() && m.grownUp()) {
                grown++;
                rams += m.life().isMale() ? 1 : 0;
            }
        }
        return grown >= HERD_FLOOR && !(i.life().isMale() && rams == 1 && grown > rams);
    }

    // --- the hunt -----------------------------------------------------------------------------------------------------

    @Override
    public void tick() {
        ImpalaEntity prey = c.prey;
        if (step == OVER || prey == null) {
            return;                                          // (the game asks whether a goal goes on only every other tick)
        }
        if (step == CATCH) {
            if (!c.duet().on()) {
                if (c.meal <= 0) {
                    step = CHASE;                            // (the duet was cut: it was hurt, or its prey was)
                    giveUp("lost its hold");
                }
                step = OVER;
            }
            return;
        }
        double dist = c.distanceTo(prey);
        if (!prey.isAlive() || prey.isRemoved() || prey.isInWater() || dist > LOST) {
            giveUp(prey.isAlive() ? "its prey is off (" + Math.round(dist) + " blocks)" : "its prey is dead");
            return;
        }
        switch (step) {
            case NEAR_UP -> {
                if (!c.onFeet()) {
                    return;
                }
                if (dist < CREEP_FROM) {
                    go(STALK);
                } else if (c.tickCount - since > 1200) {
                    giveUp("no way to the herd");
                } else {
                    follow(prey.position(), CheetahEntity.TROT_PACE, 10);
                }
            }
            case STALK -> stalk(prey, dist);
            case CHASE -> chase(prey, dist);
            default -> {
            }
        }
    }

    private void stalk(ImpalaEntity prey, double dist) {
        if (prey.fleeing() || prey.wary == c) {
            if (dist < NOTICED_TOO_FAR) {
                go(CHASE);
                c.setDoing(CheetahEntity.LAUNCH);
            } else {
                giveUp("seen too soon");
            }
            return;
        }
        if (c.tickCount - since > STALK_TICKS) {
            giveUp("no way near unseen");
            return;
        }
        if (dist < 7.0 && strike(prey, 0.0)) {
            return;
        }
        if (dist < BURST && !prey.headDown()) {
            go(CHASE);                                       // its head up, near enough: now
            c.setDoing(CheetahEntity.LAUNCH);
            return;
        }
        if (dist < LEAP_NEAR) {
            if (++close > NO_ROOM_TICKS) {
                go(CHASE);                                   // right at it, but no room for a duet: the leap (chase)
            }
            return;
        }
        boolean watched = !prey.headDown() && !prey.walking() && !prey.down() && dist < 24.0 && facing(prey, c) < 50.0F;
        if (watched && (c.tickCount - since) % 100 < 70) {
            c.getNavigation().stop();                        // frozen in mid step (it creeps on a little even so)
            return;
        }
        // near, it comes round to where its leap begins, behind and beside its prey
        Duets.Duet d = CheetahEntity.DUETS.duet("cheetah_hunt_stalk");
        Vec3 to = dist < 7.0 && d != null ? stage(d, prey, 0).spot(d, false) : prey.position();
        follow(to, CheetahEntity.STALK_PACE, 10);
    }

    private void chase(ImpalaEntity prey, double dist) {
        int run = c.tickCount - since;
        double speed = c.stride() * 20.0;
        if (c.doing() == CheetahEntity.POUNCE) {
            leap(prey);
            return;
        }
        if (run > SPRINT_TICKS) {
            giveUp("its sprint ran out " + String.format("%.1f", dist) + " blocks short");
            return;
        }
        if (dist < 7.0 && strike(prey, speed)) {
            return;
        }
        if (dist < LEAP_NEAR && clearTo(prey) && ++close > NO_ROOM_TICKS) {
            c.setDoing(CheetahEntity.POUNCE);
            return;
        }
        // its sprint builds up; it cuts its prey's corners, running where it will be
        double pace = Mth.lerp(Mth.clamp((double) run / RAMP_TICKS, 0.0, 1.0), CheetahEntity.SPRINT_FROM, CheetahEntity.SPRINT_TOP);
        double ahead = Math.min(8.0, dist);
        Vec3 way = new Vec3(prey.getX() - prey.xo, 0, prey.getZ() - prey.zo);
        follow(prey.position().add(way.scale(ahead)), pace, 4);
        c.getNavigation().setSpeedModifier(c.speedFor(pace));
        if (c.getNavigation().isDone() && dist < 6.0) {
            c.getMoveControl().setWantedPosition(prey.getX(), prey.getY(), prey.getZ(), c.speedFor(pace));
        }
    }

    /** Whether nothing stands between it and its prey (a fence, a wall): its box slid over to its prey's place bumps into no block. */
    private boolean clearTo(ImpalaEntity prey) {
        double up = Math.max(c.getY(), prey.getY()) - c.getY();
        if (up > 1.2) {
            return false;
        }
        var box = c.getBoundingBox().deflate(0.2, 0.0, 0.2).move(0.0, up + 0.05, 0.0);
        for (int i = 1; i <= 6; i++) {
            if (!c.level().noBlockCollision(c, box.move((prey.getX() - c.getX()) * i / 6.0, 0.0, (prey.getZ() - c.getZ()) * i / 6.0))) {
                return false;
            }
        }
        return true;
    }

    /** The leap where no duet fits: at its prey, which falls where it was as the leap lands, if it is still in reach. */
    private void leap(ImpalaEntity prey) {
        c.getMoveControl().setWantedPosition(prey.getX(), prey.getY(), prey.getZ(), c.speedFor(CheetahEntity.SPRINT_TOP));
        c.getLookControl().setLookAt(prey);
        if (c.clipTick() < LEAP_LANDS) {
            return;
        }
        if (c.distanceTo(prey) > LEAP_NEAR || !clearTo(prey)) {
            c.setDoing(CheetahEntity.CALM);                  // it twisted away: on after it
            close = 0;
            return;
        }
        prey.preyOf();
        prey.hurt(c.damageSources().mobAttack(c), 1000.0F);
        c.playSound(SoundEvents.FOX_BITE, 1.0F, 0.7F);
        if (!prey.isAlive()) {
            SavannaMod.LOGGER.info("[cheetah] {} leapt on an impala at {}", c.getId(), prey.blockPosition().toShortString());
            c.killed();
        }
        step = OVER;
    }

    // --- the duet -----------------------------------------------------------------------------------------------------

    /** The stage of a duet set on its prey where it will be this many ticks on. */
    private Duets.Stage stage(Duets.Duet d, ImpalaEntity prey, int ticksOn) {
        Vec3 at = prey.position().add((prey.getX() - prey.xo) * ticksOn, 0, (prey.getZ() - prey.zo) * ticksOn);
        return Duets.Stage.onB(d, at, prey.yBodyRot, d.stageSize(c.drawnSize(), prey.getScale() * ImpalaEntity.MODEL_SCALE));
    }

    /**
     * Begins the duet of the gait it is in when it is near enough its spot for it and the ground has room: true once on. At
     * a sprint the sprint's, else the canter's; creeping up, the stalk's. The other impala on the stage scatter.
     */
    private boolean strike(ImpalaEntity prey, double speed) {
        if (!prey.onGround() || !c.onGround()) {
            return false;
        }
        String[] order = speed >= 4.5 ? new String[] {"cheetah_hunt_sprint", "cheetah_hunt_canter"}
                : speed > 1.6 ? new String[] {"cheetah_hunt_canter", "cheetah_hunt_sprint"} : new String[] {"cheetah_hunt_stalk"};
        for (String name : order) {
            Duets.Duet d = CheetahEntity.DUETS.duet(name);
            if (d == null || !d.fitsSizes(c.drawnSize(), prey.getScale() * ImpalaEntity.MODEL_SCALE)) {
                continue;
            }
            Duets.Stage st = stage(d, prey, d.lead());
            Vec3 spot = st.spot(d, false);
            // it is eased onto its spot over the lead, about as far as it runs in that time
            if (HomeGroup.flat(c.position(), spot.x, spot.z) > Math.max(0.9, speed / 20.0 * d.lead() * 1.5)
                    || Math.abs(Mth.wrapDegrees(c.yBodyRot - st.firstFacing(d, false))) > 75.0F
                    || Math.abs(c.getY() - prey.getY()) > 0.1) {
                continue;
            }
            java.util.function.Predicate<LivingEntity> scatters = e -> e instanceof ImpalaEntity;
            if (!Duets.fits(d, st, c, prey, scatters)) {
                if (c.tickCount - looked > 20) {
                    looked = c.tickCount;
                    SavannaMod.LOGGER.debug("[cheetah] {}: {} does not fit, {}", c.getId(), name, Duets.misfit(d, st, c, prey, scatters));
                }
                continue;
            }
            prey.flee(c, null);                              // the whole herd is off (its spar over, its head up) ...
            c.setDoing(CheetahEntity.CALM);
            c.getNavigation().stop();
            Duets.begin(d, st, c, prey);                     // ... but this one
            SavannaMod.LOGGER.info("[cheetah] {} takes an impala: {} after a {}", c.getId(), name, step == CHASE ? "chase of " + (c.tickCount - since) + " ticks" : "stalk");
            go(CATCH);
            return true;
        }
        return false;
    }

    /** The duet's touches heard: the leap's grunt, the fall, the bite. */
    static void beat(CheetahEntity c) {
        Duets.Beat beat = c.duet().beat();
        if (beat == null) {
            return;
        }
        switch (beat.name()) {
            case "leap_launch" -> c.playSound(SoundEvents.CAT_HISS, 0.7F, 0.6F);
            case "impala_down" -> c.playSound(SoundEvents.HORSE_LAND, 0.8F, 0.9F);
            case "throat_clamp" -> c.playSound(SoundEvents.FOX_BITE, 0.9F, 0.7F);
            default -> {
            }
        }
    }

    // --- small helps --------------------------------------------------------------------------------------------------

    /** Goes there, its route found anew every so many ticks. */
    private void follow(Vec3 to, double pace, int every) {
        if (c.getNavigation().isDone() || (c.tickCount - since) % every == 0) {
            c.getNavigation().moveTo(to.x, to.y, to.z, c.speedFor(pace));
        }
    }

    /** How far this one's body is turned from facing the other (degrees, 0 to 180). */
    private static float facing(LivingEntity one, LivingEntity other) {
        float to = (float) (Mth.atan2(other.getZ() - one.getZ(), other.getX() - one.getX()) * Mth.RAD_TO_DEG) - 90.0F;
        return Math.abs(Mth.wrapDegrees(to - one.yBodyRot));
    }
}

package com.antcolonies.savanna.animal;

import java.util.EnumSet;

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
 * <li><b>The stalk</b>: low and slow, frozen in mid step while any head near is up and turned to it ({@link #seenWithin});
 * watched for long it inches on, as the lioness does. With its prey's head down it comes right up; else it bursts out from
 * {@link #BURST} blocks. Seen from further off it does not run (it would never get there): it lies flat till they have
 * lost it again.</li>
 * <li><b>The chase</b>: its sprint builds up over {@link #RAMP_TICKS} and lasts {@link #SPRINT_TICKS}; then it is spent and
 * gives up. An impala runs a little slower but twists off its own way, so more than half get away.</li>
 * <li><b>The catch</b>: one of Neon's three duets by the gait it is in, set on the prey as it runs. A duet needs flat open
 * ground; where none fits, it leaps ({@code pounce}) and the impala falls where it was.</li>
 * </ol>
 * When it hunts, and how far off, is its stomach's say ({@link CheetahEntity#hunger}); it takes any grown impala, starving
 * a fawn too.
 */
final class CheetahHunt extends Goal {
    /**
     * It sees prey this far off (blocks), creeps from here (well outside the 32 at which a herd notices one upright: from 32
     * itself every other hunt was seen as it began, measured 2026-12-23), bursts out from here, runs at a herd that has
     * noticed it, or that runs already, only within these (it gains some 5 blocks in a sprint; from the 15 to 21 of before, where one
     * head turning set it off, the wild ones caught one in eight), and has lost prey that is past this (on its way up to
     * it, and in the chase).
     */
    static final double SIGHT = 48.0, CREEP_FROM = 40.0, BURST = 10.0, NOTICED_TOO_FAR = 10.5, RUNS_ALREADY = 13.0, LOST = 72.0, OUTRUN = 48.0;
    /** An impala with its head up and turned to it sees it creep from this far (blocks); one looking elsewhere, or while it lies still, from this. */
    static final double SEEN = 16.0, UNSEEN = 4.0;
    /** Prey in water for so long is safe (ticks): one that splashes through a puddle is not. */
    static final int WET_TICKS = 60;
    /** Prey it found no way to is left out this long (ticks). */
    static final int LEFT_FOR = 2400;
    /** Legs of its way to the herd that may fail before it has no way (each is walked round for a while). */
    static final int MISSES = 4;
    /** The stalk's longest, the sprint's build-up and length, the panting after a chase, after a kill (ticks). */
    static final int STALK_TICKS = 1800, RAMP_TICKS = 60, SPRINT_TICKS = 200, SPENT_TICKS = 600, PANT_TICKS = 300;
    /** The next try after a hunt (an eager one's sooner; ticks). */
    static final int TRY_AGAIN = 3500, TRY_AGAIN_EAGER = 1200;
    /** Bites in its meal. */
    static final int MEAL = 8;
    /** This near its prey (blocks) with no duet fitting for this long (ticks), it leaps; the leap's clip lands at this tick. */
    static final double LEAP_NEAR = 2.6;
    static final int NO_ROOM_TICKS = 25, LEAP_LANDS = 14;

    private static final int NEAR_UP = 0, STALK = 1, CHASE = 2, CATCH = 3, OVER = 4;
    private final CheetahEntity c;
    private final Trip trip = new Trip();
    private final GivenUp noWay = new GivenUp();
    private int step, since, close, looked, wet, missed, straightOn, frozenSince = -1;
    /** How far off its prey was as its sprint began, and why it began (for the log). */
    private String burst = "";

    CheetahHunt(CheetahEntity c) {
        this.c = c;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (!c.free() || c.frightened() || !c.hungry() || c.tickCount < c.restUntil || c.panting() || !c.onGround() || c.isInWater()
                || c.lyingUp() && !c.mood().searches() || (c.tickCount + c.getId()) % 40 != 0) {
            return false;
        }
        c.prey = choose();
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
        close = wet = missed = straightOn = 0;
        frozenSince = -1;
        trip.drop();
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

    /** The nearest impala it would take within {@link #SIGHT}, or null. */
    @Nullable
    private ImpalaEntity choose() {
        ImpalaEntity best = null;
        double nearest = SIGHT * SIGHT;
        for (ImpalaEntity i : c.level().getEntitiesOfClass(ImpalaEntity.class, c.getBoundingBox().inflate(SIGHT, 12.0, SIGHT))) {
            double d = c.distanceToSqr(i);
            if (d < nearest && wants(c, i) && !noWay.has(i.getUUID(), c.tickCount) && !LiveLand.tooNear(i)
                    && c.level() instanceof net.minecraft.server.level.ServerLevel level && level.isPositionEntityTicking(i.blockPosition())) {
                nearest = d;
                best = i;
            }
        }
        return best;
    }

    /** Whether this one would take it: a grown one, or starving a fawn too (never one lying hidden). */
    static boolean wants(CheetahEntity c, ImpalaEntity i) {
        return mayTake(i, c.eager) || c.mood() == Hunger.Mood.STARVING && !i.grownUp() && !i.hidden() && free(i);
    }

    /** Whether this impala may be hunted: grown, no player's own, on dry ground, in nobody's jaws ({@code eager} makes no difference any more). */
    static boolean mayTake(ImpalaEntity i, boolean eager) {
        return i.grownUp() && free(i);
    }

    private static boolean free(ImpalaEntity i) {
        return i.isAlive() && !i.caught() && !i.isInWater() && !com.antcolonies.animal.PlayersOwn.is(i);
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
        wet = prey.isInWater() ? wet + 1 : 0;
        if (!prey.isAlive() || prey.isRemoved() || prey.caught()) {
            giveUp("another has its prey");
            return;
        }
        if (wet > WET_TICKS || dist > (step == CHASE ? OUTRUN : LOST)) {
            giveUp(wet > 0 ? "its prey is in the water" : "its prey is off (" + Math.round(dist) + " blocks)");
            return;
        }
        switch (step) {
            case NEAR_UP -> {
                if (!c.onFeet()) {
                    return;
                }
                if ((c.tickCount - since) % 10 == 0) {
                    ImpalaEntity near = choose();            // (the herd grazes about: the nearest of them now)
                    if (near != null) {
                        c.prey = prey = near;
                        dist = c.distanceTo(prey);
                    }
                }
                if (dist < CREEP_FROM) {
                    go(STALK);
                } else if (c.tickCount - since > 1200 || !toward(prey, CheetahEntity.TROT_PACE)) {
                    noWay.leave(prey.getUUID(), c.tickCount, LEFT_FOR);
                    giveUp("no way to the herd");
                }
            }
            case STALK -> stalk(prey, dist);
            case CHASE -> chase(prey, dist);
            default -> {
            }
        }
    }

    private void stalk(ImpalaEntity prey, double dist) {
        if (c.tickCount - since > STALK_TICKS) {
            giveUp("no way near unseen");
            return;
        }
        if (prey.fleeing() || prey.wary == c) {
            if (dist < (prey.fleeing() ? RUNS_ALREADY : NOTICED_TOO_FAR)) {
                burst(dist, prey.fleeing() ? "they ran" : "seen");
            } else {
                c.getNavigation().stop();                    // seen from afar: flat and still till they have lost it again
                trip.drop();
            }
            return;
        }
        if (dist < 7.0 && strike(prey, 0.0)) {
            return;
        }
        if (dist < BURST && !prey.headDown()) {
            burst(dist, "near enough");                      // its head up, near enough: now
            return;
        }
        if (dist < LEAP_NEAR) {
            if (++close > NO_ROOM_TICKS) {
                burst = "from beside it";
                go(CHASE);                                   // right at it, but no room for a duet: the leap (chase)
            }
            return;
        }
        if (!watched()) {
            frozenSince = -1;
        } else {
            if (frozenSince < 0) {
                frozenSince = c.tickCount;
            }
            if ((c.tickCount - frozenSince) % (LionAmbush.FROZEN_FOR + LionAmbush.INCH) < LionAmbush.FROZEN_FOR) {
                c.getNavigation().stop();                    // frozen in mid step; then it inches on, too short a step to be seen
                return;
            }
        }
        if (dist > Trip.LEG) {
            if (!toward(prey, CheetahEntity.STALK_PACE)) {
                noWay.leave(prey.getUUID(), c.tickCount, LEFT_FOR);
                giveUp("no way to the herd");
            }
            return;
        }
        // near, it comes round to where its leap begins, behind and beside its prey
        Duets.Duet d = CheetahEntity.DUETS.duet("cheetah_hunt_stalk");
        Vec3 to = dist < 7.0 && d != null ? stage(d, prey, 0).spot(d, false) : prey.position();
        follow(to, CheetahEntity.STALK_PACE, 10);
    }

    /** Out of the grass and after it. */
    private void burst(double dist, String why) {
        burst = String.format(java.util.Locale.ROOT, "from %.1f, %s", dist, why);
        go(CHASE);
        c.setDoing(CheetahEntity.LAUNCH);
    }

    /**
     * How near an impala sees a cheetah creeping (blocks): only one with its head up and turned to it, and only once it has
     * crept on for {@link LionAmbush#INCH_SEEN} ticks without a stop. Else only from close by.
     */
    static double seenWithin(ImpalaEntity i, CheetahEntity c) {
        return c.creptFor() < LionAmbush.INCH_SEEN || !LionAmbush.eyesOn(i, c, LionAmbush.EYES) ? UNSEEN : SEEN;
    }

    /** Whether one near would see it creep now, or as good as (it stops a little before it would be seen). */
    private boolean watched() {
        return !c.level().getEntitiesOfClass(ImpalaEntity.class, c.getBoundingBox().inflate(SEEN + 1.0, 6.0, SEEN + 1.0),
                i -> i.isAlive() && i.distanceTo(c) < SEEN + 1.0 && LionAmbush.eyesOn(i, c, LionAmbush.EYES + 10.0F)).isEmpty();
    }

    private void chase(ImpalaEntity prey, double dist) {
        int run = c.tickCount - since;
        double speed = c.stride() * 20.0;
        if (c.doing() == CheetahEntity.POUNCE) {
            leap(prey);
            return;
        }
        if (run > SPRINT_TICKS) {
            giveUp("its sprint ran out " + String.format("%.1f", dist) + " blocks short (" + burst + ")");
            return;
        }
        if (run % 10 == 0 && LiveLand.leaving(c, LiveLand.BREAK_OFF)) {
            giveUp("the edge of the running land");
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
            SavannaMod.LOGGER.info("[cheetah] {} leapt on an impala at {} ({})", c.getId(), prey.blockPosition().toShortString(), burst);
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
            SavannaMod.LOGGER.info("[cheetah] {} takes an impala: {} after a {}", c.getId(), name, step == CHASE ? "chase of " + (c.tickCount - since) + " ticks (" + burst + ")" : "stalk");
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

    /** A tick on its way to prey far off, in legs ({@link Trip}), aimed anew as it moves; false when there is no way. */
    private boolean toward(ImpalaEntity prey, double pace) {
        if (c.tickCount < straightOn) {
            follow(prey.position(), pace, 20);
            return true;
        }
        if (trip.stand() == null || (c.tickCount - since) % 40 == 0 && HomeGroup.flat(prey.position(), trip.stand()) > 4.0) {
            trip.to(prey.blockPosition());
        }
        Trip.Step on = trip.step(c, c.speedFor(pace), 2.0, 4.0);
        if (on == Trip.Step.ARRIVED) {
            trip.to(prey.blockPosition());                   // (it has moved on since)
        }
        if (on == Trip.Step.CANNOT_REACH) {
            // one leg that ends in a thicket is not the end of it: Minecraft's own route toward its prey for a while, then legs again
            trip.drop();
            straightOn = c.tickCount + 80;
            return ++missed <= MISSES;
        }
        return true;
    }

    /** Goes there, its route found anew every so many ticks. */
    private void follow(Vec3 to, double pace, int every) {
        if (c.getNavigation().isDone() || (c.tickCount - since) % every == 0) {
            c.getNavigation().moveTo(to.x, to.y, to.z, c.speedFor(pace));
        }
    }
}

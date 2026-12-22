package com.antcolonies.savanna.animal;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;

import com.antcolonies.colony.Colony;
import com.antcolonies.entity.body.Duets;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.watch.WildTally;

import javax.annotation.Nullable;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * A lioness ambushes an impala ({@code docs/plans/lioness-hunts.md}): her own small hunt beside the pride's buffalo hunt
 * ({@link LionHunt}), for the hours the pride hunts and has no buffalo it may take.
 *
 * <ul>
 * <li>She trots up to {@link #CREEP_FROM} blocks, then creeps in crouched, freezing flat while a head near is up and turned
 * to her ({@link #seenWithin}); watched for long she inches on, a step at a time, between freezes.</li>
 * <li>She goes for the scene's own starting place, in front of an impala standing where the scene has room, lies there
 * frozen, and springs as its head comes up.</li>
 * <li>The scene ({@link #CATCH}) is a duet both play; at its end the impala is its own body, lying as it lay, and the pride
 * feeds on it as on a buffalo's. Cut in the middle, both are free and alive.</li>
 * <li>Seen twice, or the herd off: she has lost it, stands up and tries again later.</li>
 * </ul>
 *
 * <p>A second prey (the warthog) would come in at "whom" (what she may take), at {@link #CATCH} (its scene) and at
 * {@link #over} (its body); the creep asks only for a standing animal and its stage. All numbers are my picks.
 */
final class LionAmbush {
    /** The scene her hunt ends in ({@code duets/lioness.json}). */
    static final String CATCH = "lioness_impala_catch";
    /** She looks for impala this far off (blocks), and goes down into her creep from here (a standing lion is noticed at 32). */
    static final double SIGHT = 48.0, CREEP_FROM = 34.0;
    /** Her trot to the herd and her creep last this long at most (ticks). */
    static final int NEAR_TICKS = 1200, CREEP_TICKS = 3000;
    /** An impala with its head up sees her creep when she is within this many degrees of straight ahead of it. */
    static final float EYES = 60.0F;
    /** It sees her creep from this far (blocks), and from this far at night; with its eyes elsewhere only right beside it. */
    static final double SEEN_BY_DAY = 12.0, SEEN_BY_NIGHT = 7.0, UNSEEN = 1.5;
    /** Under their eyes she lies flat this long, then inches on this long (ticks: a step this short is never seen). */
    static final int FROZEN_FOR = 60, INCH = 14, INCH_SEEN = 20;
    /** On her spot she lies frozen this long at least, and waits this long for its head to come up (ticks). */
    static final int SET = 12, HEAD_UP_WAIT = 60;
    /** This near the scene's starting place (blocks) she is on it (the scene's first ticks ease her the rest of the way), and once
     * she lies there, till it has moved this far: its prey shifts a little as it looks about. */
    static final double ON_SPOT = 0.4, STAYS_ON = 0.7;
    /** Others of the herd this near her prey are as good to her: she takes the one whose starting place she is nearest. */
    static final double HERD_NEAR = 16.0;
    /** With no prey standing where the scene fits she waits, frozen, this far from it (blocks). */
    static final double WAITS_AT = 9.0;
    /** The next try after a lost one, a fresh one's sooner; cut short in the middle; and her panting after the kill (ticks). */
    static final int TRY_AGAIN = 4000, TRY_AGAIN_EAGER = 900, TRY_AGAIN_CUT = 1200, PANT_TICKS = 200;
    /** Her panting is that of a gallop this long (ticks). */
    private static final int HOT = 60;

    private LionAmbush() {
    }

    /** Where she is in it. */
    enum Step {
        NONE, NEAR, CREEP, CATCH, PANT
    }

    /** Her ambush (on the lion; that she is out on one, her next try and whether she is fresh are saved). */
    static final class State {
        /** One from a spawn egg or a summon, till her first kill: she minds neither the hour nor the herd's size. */
        boolean eager;
        /** No try before this game time. */
        long nextTry;
        Step step = Step.NONE;
        @Nullable
        ImpalaEntity prey;
        /** The scene has room for her prey as it stands (looked at every second). */
        private boolean fits, noticed;
        private int since, scares, frozenSince = -1, setSince = -1, repath;

        /** Whether she is out on an ambush now, till she has panted after the kill. */
        boolean on() {
            return step != Step.NONE;
        }

        boolean catching() {
            return step == Step.CATCH;
        }

        private boolean stalks() {
            return step == Step.NEAR || step == Step.CREEP;
        }

        private void to(Step next, int now) {
            step = next;
            since = now;
            frozenSince = -1;
            setSince = -1;
            repath = 0;
        }

        private void end() {
            step = Step.NONE;
            prey = null;
            fits = false;
            noticed = false;
            scares = 0;
        }

        void save(CompoundTag tag) {
            tag.putBoolean("Eager", eager);
            tag.putLong("NextAmbush", nextTry);
            tag.putBoolean("Ambush", stalks());
        }

        /** Out on an ambush when saved, she lies frozen where she was, and goes on from there. */
        void load(CompoundTag tag, LionEntity l) {
            eager = tag.getBoolean("Eager");
            nextTry = tag.getLong("NextAmbush");
            end();
            if (tag.getBoolean("Ambush")) {
                to(Step.CREEP, l.tickCount);
                l.setDoing(LionEntity.FREEZE);
            }
        }

        String about() {
            return step == Step.NONE ? "" : ", ambush " + step + " on " + (prey == null ? "none yet" : prey.getId() + (fits ? " (room)" : " (no room)"))
                    + ", scares " + scares;
        }
    }

    // --- whom ---------------------------------------------------------------------------------------------------------

    /** The nearest impala she may take within {@link #SIGHT} whose herd is not running, or null (the cheetah's own rule: never a small herd's, never its only ram). */
    @Nullable
    private static ImpalaEntity choose(LionEntity l) {
        return near(l, l.position(), SIGHT).stream().filter(i -> !runs(i)).min(Comparator.comparingDouble(l::distanceToSqr)).orElse(null);
    }

    private static List<ImpalaEntity> near(LionEntity l, Vec3 at, double reach) {
        ServerLevel level = (ServerLevel) l.level();
        return level.getEntitiesOfClass(ImpalaEntity.class, new net.minecraft.world.phys.AABB(at, at).inflate(reach, 12.0, reach),
                i -> CheetahHunt.mayTake(i, l.ambush.eager) && level.isPositionEntityTicking(i.blockPosition()));
    }

    /**
     * The one she goes for now: of the herd round the one she had, that whose starting place she is nearest, standing where
     * the scene has room (she keeps to the one she had unless another's is 2 blocks nearer); none such: the nearest.
     */
    private static void pick(LionEntity l) {
        State s = l.ambush;
        Duets.Duet d = LionEntity.HUNT_DUETS.duet(CATCH);
        List<ImpalaEntity> herd = s.prey == null ? near(l, l.position(), SIGHT) : near(l, s.prey.position(), HERD_NEAR);
        ImpalaEntity best = null, nearest = null;
        double least = Double.MAX_VALUE;
        for (ImpalaEntity i : herd) {
            if (nearest == null || l.distanceToSqr(i) < l.distanceToSqr(nearest)) {
                nearest = i;
            }
            if (d == null || !stands(i) || !room(l, i, d)) {
                continue;
            }
            Vec3 spot = stage(l, i, d).spot(d, false);
            double way = HomeGroup.flat(l.position(), spot.x, spot.z) - (i == s.prey ? 2.0 : 0.0);
            if (way < least) {
                least = way;
                best = i;
            }
        }
        s.fits = best != null;
        s.prey = best != null ? best : nearest;
    }

    /** Whether it stands on its feet, going nowhere. */
    private static boolean stands(ImpalaEntity i) {
        return i.isAlive() && i.onGround() && !i.isInWater() && !i.walking() && !i.down() && !i.fleeing() && !i.duet().on();
    }

    /** Whether its herd, or it, runs from something now. */
    private static boolean runs(ImpalaEntity prey) {
        for (ImpalaEntity i : prey.herd()) {
            if (i.fleeing()) {
                return true;
            }
        }
        return prey.fleeing();
    }

    // --- the stage ----------------------------------------------------------------------------------------------------

    /** The scene's stage, set where this impala stands. */
    private static Duets.Stage stage(LionEntity l, ImpalaEntity prey, Duets.Duet d) {
        return Duets.Stage.onB(d, prey.position(), prey.yBodyRot, d.stageSize(l.getScale(), prey.getScale() * ImpalaEntity.MODEL_SCALE));
    }

    /** Whether the scene has room there: flat open ground, nobody on it but impala, who scatter. */
    private static boolean room(LionEntity l, ImpalaEntity prey, Duets.Duet d) {
        return d.fitsSizes(l.getScale(), prey.getScale() * ImpalaEntity.MODEL_SCALE)
                && Duets.fits(d, stage(l, prey, d), l, prey, e -> e instanceof ImpalaEntity);
    }

    // --- being seen ---------------------------------------------------------------------------------------------------

    /**
     * How near an impala sees a lion creeping in its crouch (blocks): only one with its head up and turned to it, and only
     * once it has crept on for {@link #INCH_SEEN} ticks without a stop; at night from nearer. Else only right beside it.
     */
    static double seenWithin(ImpalaEntity i, LionEntity l) {
        return l.creptFor() < INCH_SEEN || !eyesOn(i, l, EYES) ? UNSEEN : i.nightTime() ? SEEN_BY_NIGHT : SEEN_BY_DAY;
    }

    /** Whether its head is up and turned to it, within this many degrees. */
    private static boolean eyesOn(ImpalaEntity i, Entity at, float within) {
        float to = (float) (Mth.atan2(at.getZ() - i.getZ(), at.getX() - i.getX()) * Mth.RAD_TO_DEG) - 90.0F;
        return !i.headDown() && Math.abs(Mth.wrapDegrees(to - i.yBodyRot)) < within;
    }

    /** Whether one near would see her creep now, or as good as (she stops a little before she would be seen). */
    private static boolean watched(LionEntity l) {
        for (ImpalaEntity i : l.level().getEntitiesOfClass(ImpalaEntity.class, l.getBoundingBox().inflate(SEEN_BY_DAY + 1.0, 6.0, SEEN_BY_DAY + 1.0),
                ImpalaEntity::isAlive)) {
            if (i.distanceTo(l) < (i.nightTime() ? SEEN_BY_NIGHT : SEEN_BY_DAY) + 1.0 && eyesOn(i, l, EYES + 10.0F)) {
                return true;
            }
        }
        return false;
    }

    // --- each tick, whatever goal runs ----------------------------------------------------------------------------------

    /**
     * The scene followed to its end (the server, each tick, after the duet's own): its touches heard and seen, the kill at its
     * last tick, and both let go when it was cut. Not in the goal: another may have her while the scene plays.
     */
    static void tick(LionEntity l, Duets.Step played) {
        State s = l.ambush;
        switch (s.step) {
            case CATCH -> {
                if (played == Duets.Step.ON) {
                    beat(l);
                } else if (played == Duets.Step.DONE && s.prey != null && s.prey.isAlive() && !s.prey.isRemoved()) {
                    over(l, s.prey);
                } else {
                    SavannaMod.LOGGER.info("[lioness] {} loses her hold at {}", l.getId(), l.blockPosition().toShortString());
                    WildTally.note(l, "ambush cut short");
                    s.nextTry = l.level().getGameTime() + TRY_AGAIN_CUT;
                    if (l.doing() == LionEntity.REST) {
                        l.setDoing(LionEntity.CALM);         // (she had it already: the end was a moment off)
                    }
                    s.end();                                 // (the impala is off by itself: ImpalaEntity.tick)
                }
            }
            case PANT -> {
                if (l.tickCount - s.since > PANT_TICKS) {
                    s.end();
                }
            }
            case NEAR, CREEP -> {
                if (l.hunt.stage != LionHunt.Stage.NONE) {
                    s.end();                                 // (the pride's hunt or a feast has her: that goes first)
                }
            }
            default -> {
            }
        }
    }

    /** The scene has played its end: the impala is its own body, her pride's to eat; she lies by it, panting. */
    private static void over(LionEntity l, ImpalaEntity prey) {
        State s = l.ambush;
        RemainsEntity body = prey.toCarcass(true);
        if (body != null) {
            body.setKilledBy(l.den());
        }
        SavannaMod.LOGGER.info("[lioness] {} has killed an impala at {}", l.getId(), l.blockPosition().toShortString());
        WildTally.note(l, "ambush: an impala killed");
        s.end();
        s.eager = false;
        s.to(Step.PANT, l.tickCount);
        l.hunt.killAt = body == null ? l.position() : body.position();   // her pride finds it by this, and she after her rest
        l.hunt.to(LionHunt.Stage.WAIT, l.tickCount);
        l.hunt.waitUntil = l.tickCount + PANT_TICKS + LionHunt.KILL_WAIT;
    }

    /** The scene's touches: the spring, the catch, both on the ground in dust, the throat (the game's own sounds, re-pitched). */
    private static void beat(LionEntity l) {
        Duets.Beat beat = l.duet().beat();
        ImpalaEntity prey = l.ambush.prey;
        if (beat == null || prey == null) {
            return;
        }
        switch (beat.name()) {
            case "she springs" -> l.playSound(SoundEvents.RAVAGER_ATTACK, 0.7F, 1.5F);
            case "caught in the air" -> {
                l.playSound(SoundEvents.FOX_BITE, 0.9F, 0.7F);
                prey.playSound(SoundEvents.GOAT_HURT, 1.0F, 1.1F);
            }
            case "her back on the ground, dust" -> {
                l.playSound(SoundEvents.HORSE_LAND, 0.9F, 0.7F);
                dust(l, 16);
            }
            case "it lands on its neck, dust" -> {
                prey.playSound(SoundEvents.HORSE_LAND, 0.9F, 0.9F);
                dust(prey, 20);
            }
            case "its rump lands, dust" -> dust(prey, 12);
            case "down again, dust" -> {
                prey.playSound(SoundEvents.HORSE_LAND, 0.6F, 1.0F);
                dust(prey, 14);
            }
            case "the throat" -> l.playSound(SoundEvents.FOX_BITE, 0.9F, 0.6F);
            case "she lets go" -> {
                l.playSound(SoundEvents.CAT_PURREOW, 0.8F, 0.6F);
                l.heated(HOT);                               // (she goes on lying and panting as the scene ends, with no step between)
                l.setDoing(LionEntity.REST);
            }
            default -> {
            }
        }
    }

    /** Bits of the ground it is on, thrown up. */
    private static void dust(LivingEntity at, int count) {
        BlockState ground = at.level().getBlockState(at.blockPosition().below());
        if (!(at.level() instanceof ServerLevel level) || ground.isAir() || !ground.getFluidState().isEmpty()) {
            return;
        }
        BlockState bits = ground.is(Blocks.GRASS_BLOCK) ? Blocks.DIRT.defaultBlockState() : ground;
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, bits), at.getX(), at.getY() + 0.1, at.getZ(), count, 0.5, 0.1, 0.5, 0.05);
    }

    // --- the goal -----------------------------------------------------------------------------------------------------

    /** The hunt itself, from the first look to the end of her rest by the kill (every lion has the goal, only a lioness uses it). */
    static final class AmbushGoal extends Goal {
        private final LionEntity l;

        AmbushGoal(LionEntity l) {
            this.l = l;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            State s = l.ambush;                              // (not in the constructor: goals are made before her fields)
            if (l.form() != LionEntity.Form.LIONESS || l.led || l.den() == null || !l.isAlive() || !(l.level() instanceof ServerLevel)) {
                return false;
            }
            if (s.on()) {
                return true;                                 // out on it already: a reload in the creep, or the scene goes on
            }
            if ((l.tickCount + l.getId()) % (s.eager ? 10 : 40) != 0 || !hungry()) {
                return false;
            }
            // (an impala first: the look for buffalo reaches much farther, and costs more)
            ImpalaEntity prey = !s.eager && !itsHour() ? null : choose(l);
            if (prey == null || buffaloFirst()) {
                return false;
            }
            s.prey = prey;
            return true;
        }

        /** Hungry, well, calm, on dry ground, in no other hunt, and none of her pride out hunting. */
        private boolean hungry() {
            LionHunt.State hunt = l.hunt;
            if (hunt.stage != LionHunt.Stage.NONE || hunt.sinceMeal < LionHunt.HUNGRY || !hunt.fit(l) || l.temper() != LionGoals.Temper.NONE
                    || !l.onGround() || l.isInWater() || l.duet().on() || l.level().getGameTime() < l.ambush.nextTry) {
                return false;
            }
            for (LionEntity m : l.mates()) {
                if (m.hunt.hunting() || m.ambush.on()) {
                    return false;
                }
            }
            return true;
        }

        /** The pride's hunting hour now (its try's number), or null: the buffalo hunt's own hours. */
        @Nullable
        private Long hour() {
            long time = Colony.dayTimeAt(l.level(), l.den());
            return LionHunt.tryAt(time, l.act() == LionGoals.Act.NIGHT && l.drankEvening() == LionGoals.eveningAt(time));
        }

        /** Whether it is hers to hunt now: she leads the pride's hunts, in their hours. */
        private boolean itsHour() {
            return LionHunt.leader(l) == l && hour() != null;
        }

        /** Whether the pride has a buffalo it may take, in the hours it would. */
        private boolean buffaloFirst() {
            return hour() != null && LionHunt.pickPrey(l) != null;
        }

        @Override
        public boolean canContinueToUse() {
            return l.ambush.on() && l.isAlive() && !l.led && l.den() != null;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            State s = l.ambush;
            if (!s.on()) {
                WildTally.note(l, "ambush begun");
                SavannaMod.LOGGER.info("[lioness] {} is after impala {} blocks off", l.getId(), Math.round(l.distanceTo(s.prey)));
                s.to(Step.NEAR, l.tickCount);
            }
        }

        @Override
        public void stop() {
            State s = l.ambush;
            if (s.catching() || s.step == Step.PANT) {
                return;                                      // the scene plays on: LionAmbush.tick sees it to its end
            }
            l.getNavigation().stop();
            up();
            if (s.on()) {
                s.end();                                     // called off in the middle: a breath before the next
                s.nextTry = Math.max(s.nextTry, l.level().getGameTime() + 400);
            }
        }

        @Override
        public void tick() {
            State s = l.ambush;
            switch (s.step) {
                case NEAR -> near(s);
                case CREEP -> creep(s);
                case PANT -> l.getNavigation().stop();
                default -> {
                }
            }
        }

        /** She has lost it: up she stands, in plain sight, and the herd is off if it is not already. */
        private void lost(State s, String why) {
            SavannaMod.LOGGER.info("[lioness] {} gives her ambush up at {}: {}", l.getId(), l.blockPosition().toShortString(), why);
            WildTally.note(l, "ambush given up: " + why);
            s.end();
            s.nextTry = l.level().getGameTime() + (s.eager ? TRY_AGAIN_EAGER : TRY_AGAIN);
            l.getNavigation().stop();
            up();
        }

        /** Out of her crouch, onto her feet. */
        private void up() {
            if (l.doing() == LionEntity.STALK || l.doing() == LionEntity.FREEZE) {
                l.setDoing(LionEntity.CALM);
            }
        }

        private void near(State s) {
            if (!l.upright()) {
                return;
            }
            if (s.prey == null || !s.prey.isAlive() || s.prey.isRemoved()) {
                lost(s, "her prey gone");
            } else if (l.distanceTo(s.prey) < CREEP_FROM) {
                s.to(Step.CREEP, l.tickCount);
            } else if (l.tickCount - s.since > NEAR_TICKS) {
                lost(s, "no way to the herd");
            } else {
                go(s, s.prey.position(), LionEntity.TROT);
            }
        }

        private void creep(State s) {
            int now = l.tickCount;
            if (!l.upright()) {
                return;
            }
            boolean gone = s.prey == null || !s.prey.isAlive() || s.prey.isRemoved();
            if (gone || (now + l.getId()) % 20 == 0) {
                if (gone) {
                    s.prey = null;
                }
                pick(l);
            }
            ImpalaEntity prey = s.prey;
            if (prey == null) {
                freeze(s);                                   // (just loaded: the herd may come a moment after her)
                if (now - s.since > 100) {
                    lost(s, "no impala near she may take");
                }
                return;
            }
            if (runs(prey)) {
                lost(s, "the herd ran");
                return;
            }
            if (now - s.since > CREEP_TICKS || l.distanceTo(prey) > SIGHT) {
                lost(s, "no way near unseen");
                return;
            }
            boolean noticed = noticed(prey);
            if (noticed && !s.noticed && ++s.scares > 1) {
                lost(s, "seen again");                       // once she lies flat till they settle; not twice
                return;
            }
            s.noticed = noticed;
            Duets.Duet d = LionEntity.HUNT_DUETS.duet(CATCH);
            boolean stands = d != null && s.fits && stands(prey);
            Duets.Stage st = stands ? stage(l, prey, d) : null;
            Vec3 to = stands ? st.spot(d, false) : prey.position();
            double off = HomeGroup.flat(l.position(), to.x, to.z);
            if (stands && off <= (s.setSince < 0 ? ON_SPOT : STAYS_ON)) {
                set(s, d, st, prey, now);
                return;
            }
            s.setSince = -1;
            if (noticed || !stands && off < WAITS_AT) {
                freeze(s);
                return;
            }
            if (!watched(l)) {
                s.frozenSince = -1;
            } else {
                if (s.frozenSince < 0) {
                    s.frozenSince = now;
                }
                if ((now - s.frozenSince) % (FROZEN_FOR + INCH) < FROZEN_FOR) {
                    freeze(s);
                    return;
                }
            }
            l.setDoing(LionEntity.STALK);
            go(s, to, LionHunt.STALK_PACE);
        }

        /** On the scene's starting place: turned its way, frozen, till the impala's head comes up; then she springs. */
        private void set(State s, Duets.Duet d, Duets.Stage st, ImpalaEntity prey, int now) {
            halt();
            float way = st.firstFacing(d, false);
            if (Math.abs(Mth.wrapDegrees(l.yBodyRot - way)) >= (s.setSince < 0 ? 3.0F : 12.0F)) {
                l.setDoing(LionEntity.STALK);
                l.faceYaw(way, 6.0F);
                return;
            }
            l.setDoing(LionEntity.FREEZE);
            if (s.setSince < 0) {
                s.setSince = now;
            }
            int lain = now - s.setSince;
            if (lain < SET || prey.headDown() && lain < HEAD_UP_WAIT || Math.abs(l.getY() - prey.getY()) > 0.1 || !l.onGround()) {
                return;
            }
            if (!room(l, prey, d)) {
                s.fits = false;                              // something has come onto the stage: she looks for another
                return;
            }
            List<ImpalaEntity> onStage = new ArrayList<>(Duets.inRing(d, st, l, prey, ImpalaEntity.class));
            prey.flee(l, null);                              // the whole herd is off (its spar over, its head up) ...
            for (ImpalaEntity i : onStage) {
                if (!i.fleeing() && i.free()) {
                    i.flee(l, null);                         // (another herd's)
                }
            }
            l.setDoing(LionEntity.CALM);
            Duets.begin(d, st, l, prey);                     // ... but this one
            SavannaMod.LOGGER.info("[lioness] {} springs at an impala at {}, {} ticks after she went down", l.getId(),
                    prey.blockPosition().toShortString(), now - s.since);
            s.to(Step.CATCH, now);
        }

        private void freeze(State s) {
            halt();
            l.setDoing(LionEntity.FREEZE);
            s.repath = 0;                                    // on again at once when the heads go down
        }

        private void halt() {
            l.getNavigation().stop();
            l.getMoveControl().setWantedPosition(l.getX(), l.getY(), l.getZ(), 0.0);
        }

        /** To a place: by a route while far, then straight onto it (a route ends on the place's block, not on the point). */
        private void go(State s, Vec3 to, double pace) {
            if (HomeGroup.flat(l.position(), to.x, to.z) <= LionHunt.STEP_IN) {
                l.getNavigation().stop();
                l.getMoveControl().setWantedPosition(to.x, l.getY(), to.z, pace);
            } else if (--s.repath <= 0) {
                s.repath = 10;
                l.getNavigation().moveTo(to.x, to.y, to.z, pace);
            }
        }

        /** Whether one of the herd has its eye on her near by: noticed, not just wary of a lion far off. */
        private boolean noticed(ImpalaEntity prey) {
            if (l.distanceTo(prey) > SEEN_BY_DAY + HERD_NEAR) {
                return false;
            }
            for (ImpalaEntity i : prey.herd()) {
                if (i.wary == l && i.distanceTo(l) < SEEN_BY_DAY + 1.0) {
                    return true;
                }
            }
            return prey.wary == l && prey.distanceTo(l) < SEEN_BY_DAY + 1.0;
        }
    }
}

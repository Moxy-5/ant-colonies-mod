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
 * ({@link LionHunt}, whose leader's stomach and rests it goes by), when the pride has no easy buffalo near.
 *
 * <ul>
 * <li>She trots up to {@link #CREEP_FROM} blocks, then creeps in crouched, freezing flat while a head near is up and turned
 * to her ({@link #seenWithin}); watched for long she inches on, a step at a time, between freezes.</li>
 * <li>She picks one at the herd's edge and a side of it ({@link #pick}), steals round the herd out of its sight to that side
 * ({@link #round}), and in to where the scene has her begin.</li>
 * <li>Lying so far from one, she makes the grass rustle: its head comes up, it turns to look, a little past her, and she
 * springs.</li>
 * <li>The scene ({@link #CATCH}) is a duet both play; at its end the impala is its own body, lying as it lay, and the pride
 * feeds on it as on a buffalo's. Cut in the middle, both are free and alive.</li>
 * <li><b>The rush</b> (2026-12-23, {@code docs/plans/real-hunger.md}): where the scene has no room, the wait by them grows
 * long, or they see her or run with her near ({@link #RUSH_FROM}), she is up and after the nearest: a sprint of
 * {@link #RUSH_TICKS} at most, a swat on the run that trips it ({@code gallop_swat}), a {@code bite} or a {@code pounce}
 * that kills. An impala runs as fast as she does, so she must catch it in its first bounds; most get away.</li>
 * <li>Seen twice or the herd off with her still far: she has lost it, stands up and tries again later.</li>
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
    static final int FROZEN_FOR = 35, INCH = 17, INCH_SEEN = 20;
    /** On her spot she lies frozen this long at least, and waits this long for its head to come up (ticks). */
    static final int SET = 12, HEAD_UP_WAIT = 60;
    /** This near the scene's starting place (blocks) she is on it (the scene's first ticks ease her the rest of the way), and once
     * she lies there, till it has moved this far: its prey shifts a little as it looks about. */
    static final double ON_SPOT = 0.4, STAYS_ON = 0.7;
    /** Others of the herd this near her prey are as good to her: she takes the one whose starting place she is nearest. */
    static final double HERD_NEAR = 16.0;
    /**
     * The way round (2026-12-23): she keeps this much farther from every one of the herd than it can see her (blocks), a step
     * of so many degrees round its middle at a time; from this near its side (degrees), or after so long (ticks), straight in.
     */
    static final double ROUND_BY = 1.5;
    static final float ROUND_STEP = 25.0F, STRAIGHT_IN = 30.0F;
    static final int ROUND_TICKS = 2200;
    /** Her crouched pace while no eye is on her (about 1.2 blocks a second, her stalk clip at 1.7 times its own), but for the last blocks. */
    static final double HURRY = 0.84, SLOW_FROM = 2.0;
    /** What else weighs beside blocks of way: each impala whose face her last blocks would cross, a degree her prey must turn, and leaving the one she had. */
    static final double EYES_COST = 4.0, TURN_COST = 0.02, KEEPS_TO = 20.0;
    /** The rustle: lying at the scene's gap from an impala (or this near it, blocks), it hears her and turns; so long she waits for that (ticks). */
    static final int RUSTLE = 80;
    static final double RUSTLE_GAP = 0.55;
    /** With no prey standing where the scene fits she waits, frozen, this far from it (blocks). */
    static final double WAITS_AT = 9.0;
    /** The next try after a lost one is the pride's rest ({@link LionHunt#REST_BETWEEN}), a fresh one's sooner; cut short in the middle; and her panting after the kill (ticks). */
    static final int TRY_AGAIN_EAGER = 900, TRY_AGAIN_CUT = 1200, PANT_TICKS = 200;
    /** This near them she waits so long with none standing where the scene has room (they graze on, walk by), and so long in all, then rushes (blocks; ticks). */
    static final double BY_THEM = 12.0;
    static final int WAIT_NO_ROOM = 240, WAIT_MOST = 1400;
    /** This near one of them (blocks) she waits no longer. */
    static final double RIGHT_BY = 4.0;
    /** Found out, she rushes from this near, else has lost it; past this in the rush it has got away (blocks). */
    static final double RUSH_FROM = 14.0, AWAY = 22.0;
    /** Her sprint (ticks), and how long a swat leaves an impala stumbling, at this share of its speed. */
    static final int RUSH_TICKS = 120, STUMBLES = 45;
    static final double STUMBLE = 0.2;
    /** Her panting is that of a gallop this long (ticks). */
    private static final int HOT = 60;

    private LionAmbush() {
    }

    /** Where she is in it. */
    enum Step {
        NONE, NEAR, CREEP, CATCH, PANT, RUSH, DOWN
    }

    /** Her ambush (on the lion; that she is creeping up on one and whether she is fresh are saved; out of a rush she loads calm). */
    static final class State {
        /** One from a spawn egg or a summon, till her first kill: she tries again sooner. */
        boolean eager;
        /** Her hunt has found impala for her: she looks at them now, not in a second or two. */
        boolean due;
        Step step = Step.NONE;
        @Nullable
        ImpalaEntity prey;
        /** The scene has room for her prey as it stands (looked at every second). */
        private boolean fits, noticed;
        private int since, scares, frozenSince = -1, setSince = -1, repath, byThemSince = -1, noRoomSince, stumblesUntil;
        /** The herd she goes round, its middle, the side of her prey she comes from (degrees), which way round, and when it heard her. */
        private final List<ImpalaEntity> herd = new ArrayList<>();
        private Vec3 middle = Vec3.ZERO;
        private float from;
        private int side, heardAt = -1000;
        /** The gap to her prey the tick before in a rush, and how fast it closes (blocks a tick, eased). */
        private double gap, closing;

        /** Whether she is out on an ambush now, till she has panted after the kill. */
        boolean on() {
            return step != Step.NONE;
        }

        boolean catching() {
            return step == Step.CATCH;
        }

        /** Out after one now (not yet panting by it), and whether she has sprung. */
        boolean hunts() {
            return on() && step != Step.PANT;
        }

        boolean sprung() {
            return step == Step.RUSH || step == Step.CATCH || step == Step.DOWN;
        }

        private boolean stalks() {
            return step == Step.NEAR || step == Step.CREEP;
        }

        private void to(Step next, int now) {
            step = next;
            since = now;
            frozenSince = -1;
            setSince = -1;
            byThemSince = -1;
            repath = 0;
            side = 0;
            heardAt = -1000;
        }

        private void end() {
            step = Step.NONE;
            prey = null;
            herd.clear();
            fits = false;
            noticed = false;
            scares = 0;
        }

        void save(CompoundTag tag) {
            tag.putBoolean("Eager", eager);
            tag.putBoolean("Ambush", stalks());
        }

        /** Out on an ambush when saved, she lies frozen where she was, and goes on from there. */
        void load(CompoundTag tag, LionEntity l) {
            eager = tag.getBoolean("Eager");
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

    /** Whether a lion may take this impala: grown, on dry ground, in no other's jaws, no player's own; no herd is spared. */
    static boolean mayTake(ImpalaEntity i) {
        return i.isAlive() && i.grownUp() && !i.caught() && !i.isInWater() && !com.antcolonies.animal.PlayersOwn.is(i);
    }

    /** The impala she could begin on now, or null: she is a lioness on her feet's ground, calm and well, with no duet on. */
    @Nullable
    static ImpalaEntity chance(LionEntity l) {
        return l.form() == LionEntity.Form.LIONESS && !l.ambush.on() && l.hunt.fit(l) && l.temper() == LionGoals.Temper.NONE
                && l.onGround() && !l.isInWater() && !l.duet().on() ? choose(l) : null;
    }

    /** The nearest impala she may take within {@link #SIGHT} whose herd is not running, or null. */
    @Nullable
    private static ImpalaEntity choose(LionEntity l) {
        return near(l, l.position(), SIGHT).stream().filter(i -> l.distanceTo(i) <= SIGHT && !runs(i) && !l.hunt.barred(l, i)).min(Comparator.comparingDouble(l::distanceToSqr)).orElse(null);
    }

    private static List<ImpalaEntity> near(LionEntity l, Vec3 at, double reach) {
        ServerLevel level = (ServerLevel) l.level();
        return level.getEntitiesOfClass(ImpalaEntity.class, new net.minecraft.world.phys.AABB(at, at).inflate(reach, 12.0, reach),
                i -> mayTake(i) && level.isPositionEntityTicking(i.blockPosition()));
    }

    /**
     * The one she goes for now, and the side she comes at it from: one at the herd's edge, a spot the scene's gap from it with
     * nobody else near nor between it and the open, that costs her the least way round the herd and the fewest eyes on her
     * last blocks, and the impala the least turn to face her. She keeps to the one she had unless another is much better.
     * None such: the nearest.
     */
    private static void pick(LionEntity l) {
        State s = l.ambush;
        Duets.Duet d = LionEntity.HUNT_DUETS.duet(CATCH);
        List<ImpalaEntity> herd = s.prey == null ? near(l, l.position(), SIGHT) : near(l, s.prey.position(), HERD_NEAR);
        ImpalaEntity nearest = herd.stream().min(Comparator.comparingDouble(l::distanceToSqr)).orElse(null);
        s.fits = false;
        s.herd.clear();
        if (nearest == null) {
            s.prey = null;
            return;
        }
        s.herd.addAll(l.level().getEntitiesOfClass(ImpalaEntity.class, nearest.getBoundingBox().inflate(HERD_NEAR, 8.0, HERD_NEAR), ImpalaEntity::isAlive));
        double x = 0.0, z = 0.0;
        for (ImpalaEntity i : s.herd) {
            x += i.getX() / s.herd.size();
            z += i.getZ() / s.herd.size();
        }
        s.middle = new Vec3(x, l.getY(), z);
        record Way(ImpalaEntity to, float from, double cost) {
        }
        List<Way> ways = new ArrayList<>();
        for (ImpalaEntity i : herd) {
            if (d == null || i.isInWater() || i.down() && !i.headDown() || i.fleeing() || i.duet().on()) {
                continue;
            }
            float out = yaw(s.middle, i.position());
            for (int k = -3; k <= 3; k++) {
                float from = Mth.wrapDegrees(out + 20.0F * k);
                double cost = cost(l, i, from, gap(l, i, d));
                if (cost < Double.MAX_VALUE) {
                    ways.add(new Way(i, from, cost - (i == s.prey ? KEEPS_TO : 0.0)));
                }
            }
        }
        ways.sort(Comparator.comparingDouble(Way::cost));
        for (Way w : ways) {
            if (room(l, w.to, d, facing(l, w.to, d, w.from))) {
                s.fits = true;
                s.prey = w.to;
                s.from = w.from;
                return;
            }
        }
        if (s.prey == null || !s.prey.isAlive() || l.distanceTo(nearest) < WAITS_AT) {
            s.prey = nearest;                                // (else she keeps the one she had: there is room by it again in a moment)
        }
    }

    /** What it costs her to come at this one from that side of it (blocks of way, and what counts as much), or none at all. */
    private static double cost(LionEntity l, ImpalaEntity prey, float from, double gap) {
        State s = l.ambush;
        Vec3 spot = off(prey.position(), from, gap), last = off(prey.position(), from, gap + 4.0);
        double cost = HomeGroup.flat(l.position(), spot.x, spot.z);
        float round = Math.abs(Mth.wrapDegrees(yaw(s.middle, spot) - yaw(s.middle, l.position())));
        if (round > STRAIGHT_IN) {
            cost = Math.max(cost, round * Mth.DEG_TO_RAD * outside(l, yaw(s.middle, spot)));
        }
        for (ImpalaEntity i : s.herd) {
            if (i != prey && (HomeGroup.flat(i.position(), spot.x, spot.z) < RIGHT_BY + 0.5 || HomeGroup.flat(i.position(), last.x, last.z) < RIGHT_BY)) {
                return Double.MAX_VALUE;
            }
            float to = Math.abs(Mth.wrapDegrees(yaw(i.position(), last) - i.yBodyRot));
            if (to < EYES + 10.0F && HomeGroup.flat(i.position(), last.x, last.z) < SEEN_BY_DAY) {
                cost += EYES_COST;
            }
        }
        return cost + Math.abs(Mth.wrapDegrees(from - prey.yBodyRot)) * TURN_COST;
    }

    /** The heading (Minecraft's degrees) from one place to another, and the place this far from one along a heading. */
    private static float yaw(Vec3 a, Vec3 b) {
        return (float) (Mth.atan2(b.z - a.z, b.x - a.x) * Mth.RAD_TO_DEG) - 90.0F;
    }

    private static Vec3 off(Vec3 at, float yaw, double far) {
        return at.add(-Mth.sin(yaw * Mth.DEG_TO_RAD) * far, 0.0, Mth.cos(yaw * Mth.DEG_TO_RAD) * far);
    }

    /** How far from the herd's middle, along that heading, she is out of the eyes of every one of it (blocks). */
    private static double outside(LionEntity l, float yaw) {
        State s = l.ambush;
        double keep = (l.level().isNight() ? SEEN_BY_NIGHT : SEEN_BY_DAY) + ROUND_BY, far = keep;
        Vec3 way = off(Vec3.ZERO, yaw, 1.0);
        for (ImpalaEntity i : s.herd) {
            double x = i.getX() - s.middle.x, z = i.getZ() - s.middle.z, along = x * way.x + z * way.z;
            double in = keep * keep - x * x - z * z + along * along;
            if (in > 0.0) {
                far = Math.max(far, along + Math.sqrt(in));
            }
        }
        return far;
    }

    /** Where she goes next toward that place: straight there from its own side of the herd, else on round the herd out of its eyes. */
    private static Vec3 round(LionEntity l, Vec3 to) {
        State s = l.ambush;
        float at = yaw(s.middle, l.position()), turn = Mth.wrapDegrees(yaw(s.middle, to) - at);
        if (Math.abs(turn) <= STRAIGHT_IN || l.tickCount - s.since > ROUND_TICKS) {
            return to;
        }
        if (s.side != 0 && Math.abs(turn) > 120.0F) {
            turn = s.side * Math.abs(turn);                  // (nearly opposite: on the way she began, not to and fro)
        }
        s.side = turn > 0.0F ? 1 : -1;
        float next = at + s.side * Math.min(Math.abs(turn), ROUND_STEP);
        return off(s.middle, next, outside(l, next));
    }

    /** Whether it stands on its feet, its head up, going nowhere. */
    private static boolean stands(ImpalaEntity i) {
        return still(i) && !i.down();
    }

    /** Whether it stands so, or grazes where it stands. */
    private static boolean still(ImpalaEntity i) {
        return i.isAlive() && i.onGround() && !i.isInWater() && !i.walking() && (!i.down() || i.headDown()) && !i.fleeing() && !i.duet().on();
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

    /** The scene's stage, set where this impala stands, turned that way. */
    private static Duets.Stage stage(LionEntity l, ImpalaEntity prey, Duets.Duet d, float facing) {
        return Duets.Stage.onB(d, prey.position(), facing, d.stageSize(l.getScale(), prey.getScale() * ImpalaEntity.MODEL_SCALE));
    }

    /** Whether the scene has room there, with the impala turned that way: flat open ground, nobody on it but impala, who scatter. */
    private static boolean room(LionEntity l, ImpalaEntity prey, Duets.Duet d, float facing) {
        return d.fitsSizes(l.getScale(), prey.getScale() * ImpalaEntity.MODEL_SCALE)
                && Duets.fits(d, stage(l, prey, d, facing), l, prey, e -> e instanceof ImpalaEntity);
    }

    /** How far from this impala the scene has her begin (blocks). */
    private static double gap(LionEntity l, ImpalaEntity prey, Duets.Duet d) {
        Vec3 spot = stage(l, prey, d, prey.yBodyRot).spot(d, false);
        return HomeGroup.flat(prey.position(), spot.x, spot.z);
    }

    /** How the impala must be turned for the scene to begin with her on that side of it: it looks past her, the wrong way (degrees). */
    private static float facing(LionEntity l, ImpalaEntity prey, Duets.Duet d, float from) {
        return Mth.wrapDegrees(from - yaw(prey.position(), stage(l, prey, d, 0.0F).spot(d, false)));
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
                    over(l, s.prey, true);
                } else {
                    SavannaMod.LOGGER.info("[lioness] {} loses her hold at {}", l.getId(), l.blockPosition().toShortString());
                    WildTally.note(l, "ambush cut short");
                    l.hunt.rest(l, TRY_AGAIN_CUT);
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
            case DOWN -> {
                ImpalaEntity prey = s.prey;
                if (prey == null || prey.isRemoved()) {
                    s.end();
                } else if (prey.deathTime >= ImpalaEntity.clips().ticks("death") + ImpalaEntity.BLEND - 2) {
                    over(l, prey, false);                    // (its fall played out, just before it leaves its body by itself: this one is her pride's)
                }
            }
            case NEAR, CREEP, RUSH -> {
                if (l.hunt.stage != LionHunt.Stage.NONE) {
                    s.end();                                 // (the pride's hunt or a feast has her: that goes first)
                }
            }
            default -> {
            }
        }
    }

    /**
     * The impala is dead, and now its own body, her pride's to eat: after the scene as the scene left it, and she lies by it,
     * panting; after a rush as its fall left it, and they feed at once.
     */
    private static void over(LionEntity l, ImpalaEntity prey, boolean scene) {
        State s = l.ambush;
        RemainsEntity body = prey.toCarcass(scene);
        if (body != null) {
            body.setKilledBy(l.den());
        }
        SavannaMod.LOGGER.info("[lioness] {} has killed an impala at {}", l.getId(), l.blockPosition().toShortString());
        WildTally.note(l, scene ? "ambush: an impala killed" : "ambush: an impala killed after a rush");
        s.end();
        s.eager = false;
        if (scene) {
            s.to(Step.PANT, l.tickCount);
        }
        l.hunt.killAt = body == null ? l.position() : body.position();   // her pride finds it by this, and she after her rest
        l.hunt.to(LionHunt.Stage.WAIT, l.tickCount);
        l.hunt.waitUntil = l.tickCount + (scene ? PANT_TICKS : 0) + LionHunt.KILL_WAIT;
        l.hunt.rest(l, LionHunt.REST_BETWEEN);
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
            boolean due = s.due;
            s.due = false;
            if (!due && (l.tickCount + l.getId()) % (s.eager ? 10 : 40) != 0 || !herTurn()) {
                return false;
            }
            // (an impala first: the look for buffalo reaches much farther, and costs more)
            ImpalaEntity prey = chance(l);
            if (prey == null || !due && easyBuffalo()) {
                return false;
            }
            s.prey = prey;
            return true;
        }

        /**
         * Whether it is hers to hunt now: she leads the pride's hunts, is hungry (peckish: in the pride's hunting hours),
         * has rested from her last try, is in no other hunt, and none of her pride is out hunting.
         */
        private boolean herTurn() {
            LionHunt.State hunt = l.hunt;
            Hunger.Mood mood = hunt.mood(l);
            if (hunt.stage != LionHunt.Stage.NONE || mood == Hunger.Mood.FULL || l.level().getGameTime() < hunt.nextTry
                    || !mood.searches() && !itsHour() || LionHunt.leader(l) != l) {
                return false;
            }
            for (LionEntity m : l.mates()) {
                if (m.hunt.hunting() || m.ambush.on()) {
                    return false;
                }
            }
            return true;
        }

        /** Whether it is the pride's hunting hours: the peckish pride's buffalo hunt's own. */
        private boolean itsHour() {
            long time = Colony.dayTimeAt(l.level(), l.den());
            return LionHunt.tryAt(time, l.act() == LionGoals.Act.NIGHT && l.drankEvening() == LionGoals.eveningAt(time)) != null;
        }

        /** Whether the pride has a calf or a weak buffalo to take: that goes before an impala, which goes before a healthy grown one. */
        private boolean easyBuffalo() {
            BuffaloEntity b = LionHunt.pickPrey(l);
            return b != null && LionHunt.easy(b);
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
            if (s.catching() || s.step == Step.PANT || s.step == Step.DOWN) {
                return;                                      // the scene, or its fall, plays on: LionAmbush.tick sees it to its end
            }
            l.getNavigation().stop();
            up();
            if (s.on()) {
                s.end();                                     // called off in the middle: a breath before the next
                l.hunt.rest(l, 400);
            }
        }

        @Override
        public void tick() {
            State s = l.ambush;
            switch (s.step) {
                case NEAR -> near(s);
                case CREEP -> creep(s);
                case RUSH -> rush(s);
                case PANT -> l.getNavigation().stop();
                case DOWN -> {
                    halt();
                    if (s.prey != null) {
                        l.face(s.prey.getX(), s.prey.getZ(), 10.0F);
                    }
                }
                default -> {
                }
            }
        }

        /** She has lost it: up she stands, in plain sight, and the herd is off if it is not already. */
        private void lost(State s, String why) {
            SavannaMod.LOGGER.info("[lioness] {} gives her ambush up at {}: {}", l.getId(), l.blockPosition().toShortString(), why);
            WildTally.note(l, "ambush given up: " + why);
            s.end();
            l.hunt.rest(l, s.eager ? TRY_AGAIN_EAGER : LionHunt.REST_BETWEEN);
            l.getNavigation().stop();
            up();
        }

        /** Out of a sprint with nothing: she lies down where she is, panting. */
        private void spent(State s, String why) {
            lost(s, why);
            l.hunt.killAt = null;
            l.hunt.to(LionHunt.Stage.WAIT, l.tickCount);
            l.hunt.waitUntil = l.tickCount + LionHunt.LIE_UP;
        }

        /** Found out: up and after them if she is near enough, else she has lost it. */
        private void foundOut(State s, String why) {
            ImpalaEntity near = s.prey == null ? null : nearest(s.prey);
            if (near == null || l.distanceTo(near) > RUSH_FROM) {
                lost(s, why);
                return;
            }
            SavannaMod.LOGGER.info("[lioness] {} rushes an impala {} blocks off at {}: {}", l.getId(), String.format("%.1f", l.distanceTo(near)),
                    l.blockPosition().toShortString(), why);
            WildTally.note(l, "ambush: she rushes, " + why);
            s.prey = near;
            s.to(Step.RUSH, l.tickCount);
            s.gap = l.headGap(near);
            s.closing = 0.0;
            s.stumblesUntil = 0;
            up();
        }

        /** The nearest to her of this one and those of the herd she may take. */
        private ImpalaEntity nearest(ImpalaEntity of) {
            return LionAmbush.near(l, of.position(), HERD_NEAR).stream().min(Comparator.comparingDouble(l::distanceToSqr)).orElse(of);
        }

        /** The rush: at a gallop, cutting its corners; a swat once she closes, then the bite; a leap at one that stands. */
        private void rush(State s) {
            int now = l.tickCount;
            ImpalaEntity prey = s.prey;
            if (prey == null || !mayTake(prey) || prey.isRemoved()) {
                spent(s, "her prey gone");
                return;
            }
            if (now < s.stumblesUntil) {
                prey.tire(STUMBLE);
            }
            double gap = l.headGap(prey);
            s.closing = Mth.lerp(0.3, s.closing, s.gap - gap);
            s.gap = gap;
            byte d = l.doing();
            if (d == LionEntity.GALLOP_SWAT || d == LionEntity.POUNCE || d == LionEntity.BITE) {
                int hit = LionGoals.TemperGoal.hitTick(d);
                if (l.clipTick() < hit) {
                    after(prey);                             // running on into it
                } else if (l.clipTick() == hit && touches(prey, LionGoals.HIT_SLACK)) {
                    lands(s, prey, d);
                }
                return;
            }
            if (now - s.since > RUSH_TICKS) {
                spent(s, "her sprint spent");
                return;
            }
            if (l.distanceTo(prey) > AWAY) {
                spent(s, "it got away");
                return;
            }
            if (!l.upright()) {
                return;
            }
            if (d != LionEntity.CALM) {
                l.setDoing(LionEntity.CALM);
            }
            boolean slow = now < s.stumblesUntil || prey.getDeltaMovement().horizontalDistance() < LionGoals.FLEEING;
            if (slow && touches(prey, LionGoals.STRIKE_REACH)) {
                l.setDoing(LionEntity.BITE);
            } else if (l.galloping() && gap <= LionGoals.SWAT_FROM
                    && gap - Math.max(0.0, s.closing) * (LionGoals.TemperGoal.hitTick(LionEntity.GALLOP_SWAT) + LionEntity.BLEND) <= LionGoals.HIT_SLACK) {
                l.setDoing(LionEntity.GALLOP_SWAT);
            } else if (l.galloping() && slow && gap <= LionGoals.POUNCE_FROM && gap > LionGoals.SWAT_FROM) {
                l.setDoing(LionEntity.POUNCE);
            }
            if (gap < 3.0) {
                l.getNavigation().stop();
                after(prey);
            } else if (--s.repath <= 0 || l.getNavigation().isDone()) {
                s.repath = 4;
                Vec3 on = new Vec3(prey.getX() - prey.xo, 0.0, prey.getZ() - prey.zo).scale(Math.min(8.0, gap));   // where it will be
                l.getNavigation().moveTo(prey.getX() + on.x, prey.getY(), prey.getZ() + on.z, LionEntity.GALLOP);
            }
        }

        private void after(ImpalaEntity prey) {
            l.getMoveControl().setWantedPosition(prey.getX(), prey.getY(), prey.getZ(), LionEntity.GALLOP);
        }

        private boolean touches(ImpalaEntity prey, double slack) {
            return l.headBox().inflate(slack).intersects(prey.getBoundingBox());
        }

        /** Her strike lands: a swat on the run hurts it and has it stumbling; a bite, or a leap onto it, is its end. */
        private void lands(State s, ImpalaEntity prey, byte strike) {
            prey.invulnerableTime = 0;
            if (strike == LionEntity.GALLOP_SWAT) {
                float hit = (float) l.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
                prey.hurt(l.damageSources().mobAttack(l), Math.max(0.0F, Math.min(hit, prey.getHealth() - 1.0F)));   // (never dead of it: the bite is)
                l.playSound(SoundEvents.RAVAGER_ATTACK, 0.8F, 1.3F);
                dust(prey, 10);
                s.stumblesUntil = l.tickCount + STUMBLES;
                return;
            }
            prey.preyOf();
            prey.hurt(l.damageSources().mobAttack(l), 1000.0F);
            l.playSound(SoundEvents.FOX_BITE, 0.9F, 0.6F);
            if (!prey.isAlive()) {
                dust(prey, 14);
                s.to(Step.DOWN, l.tickCount);
            }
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
                l.hunt.bar(l, s.prey);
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
            boolean heard = now - s.heardAt < RUSTLE;
            if (gone || !heard && (now + l.getId()) % 20 == 0) {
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
                foundOut(s, "the herd ran");
                return;
            }
            if (now - s.since > CREEP_TICKS || l.distanceTo(prey) > SIGHT) {
                foundOut(s, "no way near unseen");
                return;
            }
            if (l.distanceTo(prey) > BY_THEM) {
                s.byThemSince = -1;
            } else if (s.byThemSince < 0) {
                s.byThemSince = now;
                s.noRoomSince = now;
            } else {
                if (s.fits) {
                    s.noRoomSince = now;
                }
                if (now - s.noRoomSince > WAIT_NO_ROOM || now - s.byThemSince > WAIT_MOST) {
                    foundOut(s, s.fits ? "she has waited long enough" : "no room for the scene");
                    return;
                }
            }
            boolean noticed = noticed(prey);
            if (noticed && !s.noticed && ++s.scares > 1) {
                foundOut(s, "seen again");                   // once she lies flat till they settle; not twice
                return;
            }
            s.noticed = noticed;
            Duets.Duet d = LionEntity.HUNT_DUETS.duet(CATCH);
            boolean stands = d != null && s.fits && stands(prey);
            Duets.Stage st = stands ? stage(l, prey, d, prey.yBodyRot) : null;
            Vec3 start = stands ? st.spot(d, false) : null;
            if (stands && HomeGroup.flat(l.position(), start.x, start.z) <= (s.setSince < 0 && !heard ? ON_SPOT : STAYS_ON)) {
                set(s, d, st, prey, now);
                return;
            }
            if (heard) {
                freeze(s);                                   // (its head comes up and it turns)
                return;
            }
            if (d != null && now % 5 == 0 && rustles(s, d, now)) {
                freeze(s);
                return;
            }
            Vec3 to = d != null && s.fits ? off(prey.position(), s.from, gap(l, prey, d)) : prey.position();
            double off = HomeGroup.flat(l.position(), to.x, to.z);
            if (s.byThemSince >= 0 && (now + l.getId()) % 5 == 0 && l.distanceTo(nearest(prey)) < RIGHT_BY) {
                foundOut(s, "right by them");                // (one has come upon her where she lies: never through the herd)
                return;
            }
            s.setSince = -1;
            if (noticed || !s.fits && off < WAITS_AT) {
                freeze(s);
                return;
            }
            boolean watched = watched(l);
            if (!watched) {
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
            go(s, round(l, to), watched || off < SLOW_FROM ? LionHunt.STALK_PACE : HURRY);
        }

        /**
         * Whether one of them, standing the scene's gap from where she lies, with room there, hears her now: a stem snaps by
         * her, its head comes up and it turns to look, a little past her. The one that turns least.
         */
        private boolean rustles(State s, Duets.Duet d, int now) {
            ImpalaEntity best = null;
            float least = Float.MAX_VALUE;
            for (ImpalaEntity i : LionAmbush.near(l, l.position(), 7.0)) {
                float want = facing(l, i, d, yaw(i.position(), l.position())), turn = Math.abs(Mth.wrapDegrees(want - i.yBodyRot));
                if (turn < least && still(i) && Math.abs(HomeGroup.flat(l.position(), i.getX(), i.getZ()) - gap(l, i, d)) <= RUSTLE_GAP
                        && room(l, i, d, want)) {
                    best = i;
                    least = turn;
                }
            }
            if (best == null) {
                return false;
            }
            s.prey = best;
            s.fits = true;
            s.heardAt = now;
            s.from = yaw(best.position(), l.position());
            l.playSound(SoundEvents.GRASS_STEP, 0.7F, 0.8F);
            best.hears(off(best.position(), facing(l, best, d, s.from), 8.0), RUSTLE);
            return true;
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
            if (!room(l, prey, d, prey.yBodyRot)) {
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

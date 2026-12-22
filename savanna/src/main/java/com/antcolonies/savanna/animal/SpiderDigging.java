package com.antcolonies.savanna.animal;

import javax.annotation.Nullable;

import com.antcolonies.entity.body.Clips;
import com.antcolonies.savanna.SavannaMod;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * A king baboon spider digging its own burrow, clip by clip (the dig plan's step 4 part B, {@code docs/plans/spider-dig.md};
 * 2026-12-05): the 45 clips made offline ({@code tools/spider_dig_clips.py}) and approved on the page "The Spider Digs: the
 * Look", played in its den ({@link SpiderDen#DIG}) in the burrow's own frame as the burrow's clips are, one handed straight
 * on to the next ({@link SpiderDen#join}), the blocks changing at the clips' marks.
 * <p>
 * The order, as on the page: each trip N (0 to 12) is {@code dig_down_N} (head first to the face), on the first trip
 * {@code dig_pluck} where a tuft stands on the spot (it breaks at the {@code pluck} mark), {@code dig_bite_N} round and round
 * (twice in the mouth's loose topsoil, three times below; earth flying at each {@code bite_1} and {@code bite_2}),
 * {@code dig_up_N} (at its {@code take} mark the floor drops a quarter block, {@link SpiderDig#step}, the ball of soil in
 * its jaws: drawn there from the holds file), and a flick, straight, right, left in turn ({@code dig_toss_*}: the ball let
 * go at {@code flick}, flying to its {@code land} mark, where {@link SpiderDig#addBall} puts it on its spoil block,
 * {@link SpiderDig#spoilAt}). Then {@code line_mouth} (the mouth lined at its {@code lined} mark), {@code lay_threads} (a
 * thread at each {@code thread_1} to {@code thread_8}), and home by the burrow's own clips (down, round, up to sit), living
 * there from then on as any spider in its burrow. It goes out no more that night (a dig night is not a hunting night).
 * <p>
 * <b>The blocks are the dig's memory</b>: a spider put to dig starts at the stage its blocks show ({@link #begin}). Saved
 * mid-clip it comes back where it was in it (the den's own saving), its marks already passed not passed again. Its blocks
 * found not as its clip left them (broken: {@link SpiderDig#spoiled} fills them back), it stops and is out where it is,
 * living as one with no burrow (the dig's life, part D, gives it a new start).
 */
public final class SpiderDigging {
    static final String DOWN = "dig_down_", BITE = "dig_bite_", UP = "dig_up_", TOSS = "dig_toss_", PLUCK = "dig_pluck",
            LINE = "line_mouth", THREADS = "lay_threads";
    /** The flicks in the order they come round (ball 1 straight out, 2 to the right, 3 to the left, then again). */
    static final String[] TOSSES = {"dig_toss_straight", "dig_toss_right", "dig_toss_left"};
    /** The clips' marks. */
    static final String TAKE = "take", FLICK = "flick", LAND = "land", LINED = "lined", PLUCKED = "pluck";
    static final String[] BITES = {"bite_1", "bite_2"};
    static final int THREAD_MARKS = 8;
    /** Its blocks are looked over this often (ticks). */
    static final int CHECK_EVERY = 20;
    /** The ball's fall in flight (blocks a second squared: Minecraft's 0.04 blocks a tick squared, as the clips made it). */
    static final double BALL_FALL = 16.0;

    private final SpiderDen den;
    /** How fast its dig's clips play (1; the tests' quicker, so a whole dig fits a test). */
    float pace = 1.0F;
    /** How far into its clip it was at its last tick (server: each mark passed once; NaN just read back from a save). */
    private double lastT = Double.NaN;

    SpiderDigging(SpiderDen den) {
        this.den = den;
    }

    private KingBaboonSpiderEntity s() {
        return den.s;
    }

    /** How many times the bite plays on a trip: twice in the mouth's loose topsoil, three times below (my pick). */
    static int bitesOf(int trip) {
        return trip < 4 ? 2 : 3;
    }

    /** The trip a dig clip belongs to (its number), or -1. */
    static int tripOf(String name) {
        int u = name.lastIndexOf('_');
        if (u < 0 || !(name.startsWith(DOWN) || name.startsWith(BITE) || name.startsWith(UP))) {
            return -1;
        }
        try {
            return Integer.parseInt(name.substring(u + 1));
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /** The clip that goes on with a dig standing at this stage (null: the burrow is finished). */
    @Nullable
    static String clipFor(int stage) {
        if (stage < SpiderDig.TRIPS) {
            return DOWN + Math.max(0, stage);
        }
        return stage == SpiderDig.TRIPS ? LINE : stage == SpiderDig.LINED ? THREADS : null;
    }

    /** Whether this is one of the dig's clips. */
    static boolean isDigClip(String name) {
        return name.startsWith("dig_") || name.equals(LINE) || name.equals(THREADS);
    }

    /** How many times its clip plays before the next (the bite's loops, else once). */
    private static int plays(String name) {
        return name.startsWith(BITE) ? bitesOf(tripOf(name)) : 1;
    }

    // --- doing (server) ------------------------------------------------------------------------------------------------

    /**
     * Puts it to dig at this site from the stage its blocks show (false: the burrow there is finished, nothing to dig),
     * standing on the rim where each trip starts.
     */
    boolean begin(SpiderBurrow.Site site) {
        String first = clipFor(SpiderDig.stage(s().level(), site));
        if (first == null) {
            return false;
        }
        den.site = site;
        den.clip = SpiderDen.OUT;
        den.set(SpiderDen.DIG, first);
        den.rate = pace;
        lastT = Double.NEGATIVE_INFINITY;
        s().home = site.mouth().above();
        s().denChanged();
        return true;
    }

    /** Hands straight on to this clip of the dig (its first frame is the last one's last). */
    private void next(String name) {
        den.join(SpiderDen.DIG, name, pace);
        lastT = Double.NEGATIVE_INFINITY;
    }

    /**
     * Its tick while digging (the den's, with how far into its clip it is): the marks passed since the last tick, its
     * blocks looked over, the next clip when this one has played. False when it stopped digging and is out of its burrow.
     */
    boolean tick(double t) {
        String name = den.name;
        marks(name, t);
        Level level = s().level();
        if (s().tickCount % CHECK_EVERY == 0 && !asItsClipLeftThem(name, SpiderDig.stage(level, den.site))) {
            SavannaMod.LOGGER.info("[spider dig] its dig at {} is spoiled (stage {} under {}): it stops", den.site.mouth().toShortString(),
                    SpiderDig.stage(level, den.site), name);
            den.loseHere();
            return false;
        }
        if (t < (double) s().clips().ticks(name) * plays(name)) {
            return true;
        }
        int trip = tripOf(name);
        if (name.startsWith(DOWN)) {
            next(trip == 0 && plantOnSpot() ? PLUCK : BITE + trip);
        } else if (name.equals(PLUCK)) {
            next(BITE + 0);
        } else if (name.startsWith(BITE)) {
            next(UP + trip);
        } else if (name.startsWith(UP)) {
            next(TOSSES[trip % TOSSES.length]);
        } else if (name.startsWith(TOSS) || name.equals(LINE)) {
            String then = clipFor(SpiderDig.stage(level, den.site));
            if (then == null) {
                home();
            } else {
                next(then);
            }
        } else if (name.equals(THREADS)) {
            home();
        }
        return den.inside();
    }

    /** Whether its blocks stand at the stage its clip would have them (taken for spoiled when not). */
    private static boolean asItsClipLeftThem(String name, int stage) {
        int trip = tripOf(name);
        if (name.startsWith(DOWN) || name.startsWith(BITE) || name.equals(PLUCK)) {
            return stage == (name.equals(PLUCK) ? 0 : trip);
        }
        if (name.startsWith(UP)) {
            return stage == trip || stage == trip + 1;
        }
        if (name.startsWith(TOSS)) {
            return stage >= 1 && stage <= SpiderDig.TRIPS;
        }
        if (name.equals(LINE)) {
            return stage == SpiderDig.TRIPS || stage == SpiderDig.LINED;
        }
        return stage == SpiderDig.LINED || stage == SpiderDig.DONE;
    }

    /** The burrow dug: home by the burrow's own way (down head first, round in its chamber, up to sit), out no more tonight. */
    private void home() {
        if (!SpiderBurrow.whole(s().level(), den.site)) {
            den.loseHere();
            return;
        }
        den.searchedNight = den.night();
        den.join(SpiderDen.DOWN, SpiderDen.CLIPS[SpiderDen.DOWN], 1.0F);
        SavannaMod.LOGGER.info("[spider dig] the burrow at {} is dug: home", den.site.mouth().toShortString());
    }

    /** Whether a plant stands on the dig's spot (the tuft it plucks first). */
    private boolean plantOnSpot() {
        BlockState p = s().level().getBlockState(den.site.guardAt());
        return !p.isAir() && p.canBeReplaced() && p.getFluidState().isEmpty();
    }

    /** Each mark of its clip passed since its last tick, once (a bite loop's each time round). */
    private void marks(String name, double t) {
        double from = lastT;
        lastT = t;
        if (Double.isNaN(from) || t < 0.0) {
            return;                                      // (just read back: what it passed was done before it was saved)
        }
        Clips clips = s().clips();
        if (name.startsWith(BITE)) {
            int length = clips.ticks(name);
            for (String b : BITES) {
                Clips.Mark m = clips.mark(name, b);
                for (int k = 0; m != null && k < plays(name); k++) {
                    if (passed(m.tick() + (double) k * length, from, t)) {
                        bite(m);
                    }
                }
            }
            return;
        }
        if (name.startsWith(UP)) {
            if (passed(clips.mark(name, TAKE), from, t)) {
                SpiderDig.step(s().level(), den.site, tripOf(name) + 1);       // the floor a quarter block down, the soil in its jaws
            }
        } else if (name.equals(PLUCK)) {
            if (passed(clips.mark(name, PLUCKED), from, t) && plantOnSpot()) {
                s().level().destroyBlock(den.site.guardAt(), false);           // the tuft's own bits and sound
            }
        } else if (name.startsWith(TOSS)) {
            if (passed(clips.mark(name, LAND), from, t)) {
                land();
            }
        } else if (name.equals(LINE)) {
            if (passed(clips.mark(name, LINED), from, t)) {
                SpiderDig.step(s().level(), den.site, SpiderDig.LINED);
            }
        } else if (name.equals(THREADS)) {
            for (int i = 1; i <= THREAD_MARKS; i++) {
                Clips.Mark m = clips.mark(name, "thread_" + i);
                if (passed(m, from, t)) {
                    Vec3 v = den.markPoint(m, false);      // (its block round the mouth at the ground: the guard's layer)
                    SpiderDig.thread(s().level(), den.site, BlockPos.containing(v.x, den.site.guardAt().getY(), v.z));
                }
            }
        }
    }

    private static boolean passed(@Nullable Clips.Mark m, double from, double t) {
        return m != null && passed(m.tick(), from, t);
    }

    private static boolean passed(double at, double from, double t) {
        return from < at && at <= t;
    }

    /** The block a trip digs (the mouth, then the shaft, then the chamber's earth). */
    private BlockPos dugBlock(int trip) {
        return trip < 4 ? den.site.mouth() : trip < 9 ? den.site.shaft() : den.site.room();
    }

    /** A bite: bits of the dug earth at its jaws and a soft scrape (Minecraft's own: the rooted dirt's, pitched up). */
    private void bite(Clips.Mark m) {
        if (!(s().level() instanceof ServerLevel level)) {
            return;
        }
        Vec3 at = den.markPoint(m, true);
        BlockState dug = level.getBlockState(dugBlock(tripOf(den.name)));
        if (dug.isAir()) {
            dug = Blocks.DIRT.defaultBlockState();
        }
        int n = 2 + s().getRandom().nextInt(3);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, dug), at.x, at.y, at.z, n, 0.03, 0.02, 0.03, 0.04);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.ROOTED_DIRT_HIT, SoundSource.NEUTRAL, 0.25F,
                1.5F + s().getRandom().nextFloat() * 0.2F);
    }

    /** Its ball lands: one more on its spoil block (ball n of the dig on block n's turn), a puff of earth and a small tap. */
    private void land() {
        Level level = s().level();
        int n = SpiderDig.stage(level, den.site);         // (its take moved the dig on: the balls flicked, this one too)
        if (n < 1 || n > SpiderDig.TRIPS) {
            return;
        }
        BlockPos p = SpiderDig.spoilAt(den.site, n);
        SpiderDig.addBall(level, p);
        if (level instanceof ServerLevel server) {
            server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DIRT.defaultBlockState()), p.getX() + 0.5,
                    p.getY() + 0.05, p.getZ() + 0.5, 5, 0.06, 0.02, 0.06, 0.05);
            level.playSound(null, p.getX() + 0.5, p.getY(), p.getZ() + 0.5, SoundEvents.GRAVEL_HIT, SoundSource.NEUTRAL, 0.3F,
                    1.8F + s().getRandom().nextFloat() * 0.2F);
        }
    }

    // --- asking (both sides: the players' side draws the ball) ---------------------------------------------------------

    /** Whether it is digging (in its den on a dig clip). */
    public boolean digging() {
        return den.inside() && den.clip == SpiderDen.DIG;
    }

    /** Whether it holds a ball of soil in its jaws at this game time: from its haul's take till its flick lets it go. */
    public boolean holdsBall(double gameTime) {
        if (!digging()) {
            return false;
        }
        String name = den.name;
        double t = den.ticks(gameTime);
        if (name.startsWith(UP)) {
            Clips.Mark take = s().clips().mark(name, TAKE);
            return take == null || t >= take.tick();
        }
        if (name.startsWith(TOSS)) {
            Clips.Mark flick = s().clips().mark(name, FLICK);
            return flick != null && t < flick.tick();
        }
        return false;
    }

    /**
     * Where its ball of soil is in flight at this game time (blocks), or null: from where its flick let it go (the mark, at
     * its own size) to its landing (on its spoil block's middle), falling as Minecraft's things fall.
     */
    @Nullable
    public Vec3 ballFlying(double gameTime) {
        if (!digging() || !den.name.startsWith(TOSS)) {
            return null;
        }
        Clips clips = s().clips();
        Clips.Mark flick = clips.mark(den.name, FLICK), land = clips.mark(den.name, LAND);
        double t = den.ticks(gameTime);
        if (flick == null || land == null || t < flick.tick() || t >= land.tick() || land.tick() <= flick.tick()) {
            return null;
        }
        Vec3 from = den.markPoint(flick, true), to = den.markPoint(land, false);
        double u = (t - flick.tick()) / (land.tick() - flick.tick()), secs = (land.tick() - flick.tick()) / 20.0;
        return from.lerp(to, u).add(0.0, 0.5 * BALL_FALL * secs * secs * u * (1.0 - u), 0.0);
    }

    /**
     * Where a mark of one of the dig's clips lies in the world at its dig's site (blocks; {@code sized}: about its root at
     * its own size, as its ball and bites are, else as made), or null: no such mark. The tests' look at the clips' frame.
     */
    @Nullable
    public Vec3 markOf(String clip, String mark, boolean sized) {
        Clips.Mark m = den.site == null ? null : s().clips().mark(clip, mark);
        return m == null ? null : den.markPoint(clip, m, sized);
    }

    /** How far through its flight its ball is (0 to 1; its tumble's), or 0. */
    public float flightShare(double gameTime) {
        Clips.Mark flick = s().clips().mark(den.name, FLICK), land = s().clips().mark(den.name, LAND);
        if (flick == null || land == null || land.tick() <= flick.tick()) {
            return 0.0F;
        }
        return (float) Math.max(0.0, Math.min(1.0, (den.ticks(gameTime) - flick.tick()) / (land.tick() - flick.tick())));
    }
}

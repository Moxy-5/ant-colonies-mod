package com.antcolonies.entity.body;

import java.util.Map;
import java.util.Queue;

import javax.annotation.Nullable;

import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.animation.Animation;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.AnimationProcessor;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.animation.state.BoneSnapshot;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.GeoModel;

/**
 * The body only: a clip player whose play speed changes how fast its clip plays from now on, never where in the clip it
 * is (BUGS 232, 2026-11-19). GeckoLib's own player works out how far into a clip an animal is as "speed x time since the
 * clip started", so each change of {@link #setAnimationSpeed} rescales all the time already played and the clip jumps to
 * another moment; an animal whose walk follows its own speed (which wobbles every tick a position comes from the server
 * late or early) stuttered. This one moves the clip on by speed x time passed, frame by frame.
 * <p>
 * A clip may also be played on a clock of the animal's own ({@link #clock}): a move whose place in the world the game
 * works out from its start (the Nile monitor's climb, the Animal Maker Engine step 2) is drawn at the same moment of its
 * clip as its place, whenever the clip started playing on this player's screen.
 * <p>
 * A blend into a new clip runs on real time, whatever the clip's play speed (BUGS 372, 2026-11-25): GeckoLib's blend
 * clock ran at the play speed, so a clip asked for at speed 0 (a stalking lion still between steps) kept the clock at
 * exactly 0 for two frames, and GeckoLib, which takes the next clip off its queue on any frame the blend clock reads 0,
 * took twice and was left with no clip at all (the lioness drawn standing, gliding, until her next freeze). A blend is
 * the controller's transition length in ticks at any speed, as the offline checker ({@code tools/clip_check.py}) has
 * always played it.
 * <p>
 * The clip follows the animal's clock both ways (BUGS 380, 2026-11-25): it went on from where the clock went back, so a
 * frozen game stepped for the camera (which draws a frame at the end of a tick, then the tick's frames from its start)
 * counted each tick twice, and every frame film since BUGS 232 showed clips at twice their speed. In play the clock only
 * goes forward. A clock gone back over a tick has been reset: the clip carries on from there.
 * <p>
 * A loop played at a negative speed plays backwards (2026-12-03: a warthog backing into its burrow walks its walk
 * backwards until a clip of its own is made).
 * <p>
 * A gait ({@link #stride}, asked by {@link GaitShift}) is not blended into but stepped into (2026-12-25): it plays from
 * the first frame, entered where its stride matches the legs, the old pose fading out over it ({@link StrideFade}).
 * <p>
 * Species-neutral: any animal's clip player, made as GeckoLib's ({@code new SteadyController<>(this, "body", 4, this::animate)}).
 */
public class SteadyController<T extends GeoAnimatable> extends AnimationController<T> {
    /** A clip's own clock: how far into this clip the animal is (ticks of the clip), or below 0 to let it play on its own. */
    @FunctionalInterface
    public interface Clock<T> {
        double ticks(T animatable, String clip, double tick);
    }

    /** How far into the clip it is (ticks of the clip), and the animal's tick it was worked out at. */
    private double played, at = Double.NaN;
    private Clock<T> clock;
    /** The gait this frame's clip belongs to and the speed it is drawn at (null: not a gait), and the play speed last frame. */
    @Nullable
    private Gaits.Gait gait;
    private double gaitRate = 1.0, rate = 1.0;
    /** The old pose still fading out over a gait, and whether that gait is entered this frame. */
    @Nullable
    private StrideFade fade;
    private boolean entering;
    /** The bones as last drawn, while a frame is worked out. */
    @Nullable
    private Map<String, BoneSnapshot> drawn;

    public SteadyController(T animatable, String name, int transitionTicks, AnimationStateHandler<T> handler) {
        super(animatable, name, transitionTicks, handler);
    }

    /** Plays the clips this clock answers for at its time instead of their own. */
    public SteadyController<T> clock(Clock<T> clock) {
        this.clock = clock;
        return this;
    }

    private boolean loops() {
        Animation.LoopType type = currentAnimation.loopType();
        if (type == Animation.LoopType.DEFAULT) {
            type = currentAnimation.animation().loopType();
        }
        return type == Animation.LoopType.LOOP;
    }

    /** How far into its clip it is now (ticks of the clip; while it eases into a clip, the ticks of easing). */
    public double clipTicks() {
        return played;
    }

    /** The clip asked for next is this gait's, drawn at this speed (blocks a tick at size 1): changed into without a halt. */
    void stride(Gaits.Gait gait, double speed) {
        this.gait = gait;
        gaitRate = gait.rate(speed);
    }

    @Override
    public void process(GeoModel<T> model, AnimationState<T> state, Map<String, GeoBone> bones, Map<String, BoneSnapshot> snapshots,
                        double seekTime, boolean crashWhenCantFindBone) {
        drawn = snapshots;
        gait = null;
        super.process(model, state, bones, snapshots, seekTime, crashWhenCantFindBone);
        drawn = null;
        rate = animationSpeedModifier.apply(animatable);
        if (fade != null) {
            // (a clip that takes over with no blend starts in the pose the last one ended in: the old pose fades on over it)
            if (fade.over(seekTime) || animationState == State.STOPPED || animationState == State.TRANSITIONING && transitionLength > 0.0) {
                fade = null;                    // faded out, or another clip is blended into from here, from the pose as drawn
            } else {
                fade.draw(boneAnimationQueues, seekTime);
            }
        }
    }

    @Override
    public void setAnimation(RawAnimation next) {
        if (gait == null || !gait.loop().equals(next) || next.equals(currentRawAnimation) || !stepInto(next)) {
            super.setAnimation(next);
        }
    }

    /** Steps into a gait ({@link StrideFade}); false: GeckoLib's own change (nothing drawn yet, or one asked for with no blend). */
    private boolean stepInto(RawAnimation next) {
        if (lastModel == null || drawn == null || currentAnimation == null || needsAnimationReload || Double.isNaN(at)
                || animationState == State.STOPPED || transitionLength <= 1.0) {
            return false;
        }
        Queue<AnimationProcessor.QueuedAnimation> queue = lastModel.getAnimationProcessor().buildAnimationQueue(animatable, next);
        if (queue == null || queue.isEmpty() || queue.peek().animation().length() <= 0.0) {
            return false;
        }
        AnimationProcessor.QueuedAnimation fresh = queue.poll();
        boolean playing = animationState == State.RUNNING;
        fade = StrideFade.into(fresh.animation(), gait, gaitRate, playing ? currentAnimation.animation() : null, played, rate,
                fade, drawn, at);
        currentAnimation = fresh;
        animationQueue = queue;
        currentRawAnimation = next;
        animationState = State.RUNNING;
        entering = true;
        shouldResetTick = true;                 // (these two: GeckoLib asks for the clip's time again this frame)
        justStartedTransition = true;
        return true;
    }

    @Override
    protected double adjustTick(double tick) {
        if (entering) {                         // into a gait at its own moment, not its start
            entering = false;
            shouldResetTick = false;
            justStartedTransition = false;
            played = fade.entry;
            at = tick;
            return played;
        }
        // (a clip held on its last frame is "paused" between frames: still on its clock)
        if (clock != null && (animationState == State.RUNNING || animationState == State.PAUSED) && currentAnimation != null) {
            double fixed = clock.ticks(animatable, currentAnimation.animation().name(), tick);
            if (fixed >= 0) {                   // played on its own clock (GeckoLib's start bookkeeping done here)
                shouldResetTick = false;
                tickOffset = tick;
                played = fixed;
                at = tick;
                return fixed;
            }
        }
        if (shouldResetTick) {                  // a clip (or its turn) starts: GeckoLib's own start, at nothing played
            played = 0;
            at = tick;
            return super.adjustTick(tick);
        }
        if (Double.isNaN(at) || tick < at - 1.0) {  // first asked, or the clock reset (over a tick back): carry on from here
            at = tick;
        }
        // the clip follows the clock both ways (BUGS 380): a frozen game stepped for the camera draws one frame at the end
        // of the new tick, then the tick's own frames from its start, a tick back; going back carried on from there and
        // counted the tick twice, every frame film showing clips at twice their speed. A blend is a length of time; the
        // play speed is the clip's (BUGS 372)
        double rate = animationState == State.TRANSITIONING ? 1.0 : animationSpeedModifier.apply(animatable);
        played += rate * (tick - at);
        at = tick;
        // a loop going round keeps the bit past its end (code review R12-62, as the insects' player always did): GeckoLib
        // starts a loop again at exactly 0 and throws that bit away, each time round, so legs turned over a little
        // slower than the body moved and a long hold's drawn bites fell behind the server's, which counts whole rounds
        if (animationState == State.RUNNING && currentAnimation != null && loops()) {
            double length = currentAnimation.animation().length();
            if (length > 0.0 && played >= length) {
                played %= length;
            } else if (length > 0.0 && played < 0.0) {
                played = played % length + length;   // a loop played backwards (a negative play speed) goes round the other way
            }
        }
        // (a moment before a loop's start, drawn by such a frame just after it began again, is drawn at its start; never
        // while easing into a clip, where a clip time of exactly 0 at another clock reading makes GeckoLib take again)
        return animationState == State.RUNNING ? Math.max(0.0, played) : played;
    }
}

package com.antcolonies.entity.body;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.annotation.Nullable;

import com.google.common.collect.MapMaker;

import net.minecraft.core.Direction.Axis;
import net.minecraft.util.Mth;
import software.bernie.geckolib.animation.Animation;
import software.bernie.geckolib.animation.EasingType;
import software.bernie.geckolib.animation.keyframe.AnimationPoint;
import software.bernie.geckolib.animation.keyframe.AnimationPointQueue;
import software.bernie.geckolib.animation.keyframe.BoneAnimation;
import software.bernie.geckolib.animation.keyframe.BoneAnimationQueue;
import software.bernie.geckolib.animation.keyframe.Keyframe;
import software.bernie.geckolib.animation.keyframe.KeyframeStack;
import software.bernie.geckolib.animation.state.BoneSnapshot;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.loading.math.MathValue;
import software.bernie.geckolib.loading.math.value.Constant;

/**
 * A change into a gait whose legs never stop (2026-12-25). GeckoLib's blend slides the pose into the new clip's first
 * frame while that clip stands still: through a run-up (standing, walk, trot, gallop within a second) an animal's legs
 * froze for a fifth of a second at each change while its body slid on. Here the new clip plays from the first frame,
 * entered where its stride best matches the legs as they are ({@link #entry}), and only the difference from the old pose
 * fades out over it, starting at the speed the old pose was moving at, so nothing jumps and nothing halts.
 * <p>
 * Drawing only, made by {@link SteadyController} at a change of gait; species-neutral (the legs' names come from the body
 * plan, {@link Gaits.Gait#legs()}).
 */
final class StrideFade {
    /** How long the old pose takes to fade (ticks): from a gait to another, and from standing (its first step comes sooner). */
    static final double MOVING = 6.0, STANDING = 5.0;
    /** The moments of a gait's stride looked at for the one to enter at. */
    private static final int MOMENTS = 40;
    /** How much the legs' way of going counts beside where they are, in choosing that moment. */
    private static final double GOING = 1.2;
    /** Legs moving slower than this part of the new gait's own are standing. */
    private static final double STILL = 0.15;
    /** The ticks of the new stride whose swing is weighed when starting from standing: a foot should be on its way at once. */
    private static final double FIRST_STEP = 3.0;

    /** A bone's nine numbers: turned (radians, three), moved (three), sized (three). */
    private static final int ROT = 0, POS = 3, SIZE = 6, ALL = 9;

    /** One bone's difference from the new clip's pose at the change, and how fast it was changing (a tick). */
    private record Part(String bone, double[] off, double[] speed, boolean[] kinds) {
    }

    /** A gait's legs through its stride: each moment's leg turns, their change in the next tick, their swing in the first step. */
    private record Stride(double[][] at, double[][] going, double[] swing, double mean) {
    }

    /** Each clip's legs, worked out the first time it is entered (by the clip itself: reloaded clips are new ones). */
    private static final Map<Animation, Stride> STRIDES = new MapMaker().weakKeys().makeMap();

    /** Where in the clip it is entered (clip ticks). */
    final double entry;
    private final double since, length;
    private final List<Part> parts;

    private StrideFade(double entry, double since, double length, List<Part> parts) {
        this.entry = entry;
        this.since = since;
        this.length = length;
        this.parts = parts;
    }

    /**
     * The change into {@code gait}'s clip now.
     *
     * @param from      the clip drawn until now, {@code at} its moment and {@code rate} its play speed; null when what was
     *                  drawn is not one clip playing (still easing into one): then the pose is the last drawn one, standing still
     * @param before    the change before this one, if its old pose is still fading
     * @param drawn     the bones as last drawn
     * @param nextRate  the play speed the new clip starts at
     */
    static StrideFade into(Animation to, Gaits.Gait gait, double nextRate, @Nullable Animation from, double at, double rate,
                           @Nullable StrideFade before, Map<String, BoneSnapshot> drawn, double now) {
        Map<String, BoneAnimation> old = bones(from), fresh = bones(to);
        Set<String> names = new HashSet<>(old.keySet());
        names.addAll(fresh.keySet());
        Map<String, double[]> pose = new HashMap<>(), speed = new HashMap<>();
        for (String bone : names) {
            BoneAnimation o = old.get(bone);
            double[] p = lastDrawn(drawn.get(bone));
            double[] v = new double[ALL];
            if (o != null) {
                double back = from.loopType() == Animation.LoopType.LOOP ? wrap(at - rate, from.length()) : Math.max(0.0, at - rate);
                double[] here = sample(o, at), there = sample(o, back);
                for (int i = 0; i < ALL; i++) {
                    if (has(o, i)) {
                        p[i] = here[i];
                        v[i] = here[i] - there[i];
                    }
                }
            }
            pose.put(bone, p);
            speed.put(bone, v);
        }
        if (before != null && from != null) {
            before.add(pose, speed, old, now);
        }
        Stride stride = STRIDES.computeIfAbsent(to, c -> stride(c, gait.legs()));
        List<String> legs = legs(fresh, gait.legs());
        double[] legPose = flat(legs, pose), legSpeed = flat(legs, speed);
        boolean moving = sum(legSpeed) > STILL * stride.mean() * nextRate;
        double enter = entry(stride, legPose, legSpeed, moving) * to.length() / MOMENTS;

        List<Part> parts = new ArrayList<>();
        for (String bone : names) {
            BoneAnimation n = fresh.get(bone), o = old.get(bone);
            double[] target = n == null ? rest() : sample(n, enter);
            double[] earlier = n == null ? target : sample(n, wrap(enter - nextRate, to.length()));
            double[] p = pose.get(bone), v = speed.get(bone);
            double[] off = new double[ALL], drift = new double[ALL];
            boolean[] kinds = new boolean[3];
            for (int i = 0; i < ALL; i++) {
                if (!(n != null && has(n, i)) && !(o != null && has(o, i))) {
                    continue;                                   // moved by neither clip: not this change's
                }
                kinds[i / 3] = true;
                off[i] = p[i] - target[i];
                drift[i] = moving ? v[i] - (target[i] - earlier[i]) : 0.0;     // from standing: its first step at once
            }
            parts.add(new Part(bone, off, drift, kinds));
        }
        return new StrideFade(enter, now, moving ? MOVING : STANDING, parts);
    }

    /** The moment of the stride to enter at: its legs nearest these; going the same way, or from standing about to step. */
    private static int entry(Stride stride, double[] legs, double[] speed, boolean moving) {
        int best = 0;
        double least = Double.MAX_VALUE;
        for (int m = 0; m < MOMENTS; m++) {
            double cost = apart(legs, stride.at()[m])
                    + (moving ? GOING * apart(speed, stride.going()[m]) : -stride.swing()[m]);
            if (cost < least) {
                least = cost;
                best = m;
            }
        }
        return best;
    }

    boolean over(double now) {
        return now - since >= length;
    }

    /** What is left of a difference this long after the change: from {@code off}, moving at {@code speed}, to nothing, gently. */
    private double left(double off, double speed, double now) {
        double u = Mth.clamp((now - since) / length, 0.0, 1.0);
        double rest = (1.0 - u) * (1.0 - u);
        return off * (1.0 + 2.0 * u) * rest + speed * length * u * rest;
    }

    /**
     * Adds what is left of the old pose, and how fast it is going, to the pose of the clip under it (the bones that clip
     * leaves alone were taken as last drawn: it is in them already).
     */
    private void add(Map<String, double[]> pose, Map<String, double[]> speed, Map<String, BoneAnimation> under, double now) {
        for (Part part : parts) {
            double[] p = pose.get(part.bone()), v = speed.get(part.bone());
            BoneAnimation own = under.get(part.bone());
            for (int i = 0; i < ALL && own != null; i++) {
                if (!has(own, i)) {
                    continue;
                }
                double here = left(part.off()[i], part.speed()[i], now);
                p[i] += here;
                v[i] += here - left(part.off()[i], part.speed()[i], now - 1.0);
            }
        }
    }

    /** Puts what is left of the old pose over the clip's own pose, just worked out for this frame. */
    void draw(Map<String, BoneAnimationQueue> queues, double now) {
        for (Part part : parts) {
            BoneAnimationQueue q = queues.get(part.bone());
            if (q == null) {
                continue;
            }
            if (part.kinds()[0]) {
                over(q.rotationXQueue(), part, ROT, 0.0, now);
                over(q.rotationYQueue(), part, ROT + 1, 0.0, now);
                over(q.rotationZQueue(), part, ROT + 2, 0.0, now);
            }
            if (part.kinds()[1]) {
                over(q.positionXQueue(), part, POS, 0.0, now);
                over(q.positionYQueue(), part, POS + 1, 0.0, now);
                over(q.positionZQueue(), part, POS + 2, 0.0, now);
            }
            if (part.kinds()[2]) {
                over(q.scaleXQueue(), part, SIZE, 1.0, now);
                over(q.scaleYQueue(), part, SIZE + 1, 1.0, now);
                over(q.scaleZQueue(), part, SIZE + 2, 1.0, now);
            }
        }
    }

    private void over(AnimationPointQueue queue, Part part, int i, double rest, double now) {
        AnimationPoint own = queue.poll();
        double value = (own == null ? rest : EasingType.lerpWithOverride(own, null)) + left(part.off()[i], part.speed()[i], now);
        queue.add(new AnimationPoint(null, 1.0, 1.0, value, value));
    }

    // --- reading a clip -------------------------------------------------------------------------------------------

    private static Stride stride(Animation clip, Set<String> legNames) {
        Map<String, BoneAnimation> bones = bones(clip);
        List<String> legs = legs(bones, legNames);
        double step = clip.length() / MOMENTS;
        double[][] at = new double[MOMENTS][], going = new double[MOMENTS][];
        double[] swing = new double[MOMENTS];
        double mean = 0.0;
        for (int m = 0; m < MOMENTS; m++) {
            at[m] = legsAt(bones, legs, m * step);
            double[] next = legsAt(bones, legs, wrap(m * step + 1.0, clip.length()));
            going[m] = new double[next.length];
            for (int i = 0; i < next.length; i++) {
                going[m][i] = next[i] - at[m][i];
            }
            mean += sum(going[m]) / MOMENTS;
        }
        for (int m = 0; m < MOMENTS; m++) {
            double[] here = at[m];
            for (double t = 0.5; t <= FIRST_STEP; t += 0.5) {
                double[] next = legsAt(bones, legs, wrap(m * step + t, clip.length()));
                swing[m] += apart(here, next);
                here = next;
            }
        }
        return new Stride(at, going, swing, mean);
    }

    private static double[] legsAt(Map<String, BoneAnimation> bones, List<String> legs, double tick) {
        double[] out = new double[legs.size() * 3];
        for (int l = 0; l < legs.size(); l++) {
            System.arraycopy(sample(bones.get(legs.get(l)), tick), ROT, out, l * 3, 3);
        }
        return out;
    }

    /** The clip's leg bones, in its order (an animal without legs: all its bones). */
    private static List<String> legs(Map<String, BoneAnimation> bones, Set<String> legNames) {
        List<String> out = new ArrayList<>();
        for (String bone : bones.keySet()) {
            if (legNames.isEmpty() || legNames.contains(bone)) {
                out.add(bone);
            }
        }
        out.sort(null);
        return out;
    }

    private static Map<String, BoneAnimation> bones(@Nullable Animation clip) {
        Map<String, BoneAnimation> out = new HashMap<>();
        if (clip != null) {
            for (BoneAnimation b : clip.boneAnimations()) {
                out.put(b.boneName(), b);
            }
        }
        return out;
    }

    private static double[] flat(List<String> legs, Map<String, double[]> of) {
        double[] out = new double[legs.size() * 3];
        for (int l = 0; l < legs.size(); l++) {
            System.arraycopy(of.get(legs.get(l)), ROT, out, l * 3, 3);
        }
        return out;
    }

    private static double[] rest() {
        return new double[] {0, 0, 0, 0, 0, 0, 1, 1, 1};
    }

    /** A bone as last drawn, from its place at rest. */
    private static double[] lastDrawn(@Nullable BoneSnapshot s) {
        if (s == null) {
            return rest();
        }
        GeoBone bone = s.getBone();
        BoneSnapshot start = bone.getInitialSnapshot();
        return new double[] {s.getRotX() - start.getRotX(), s.getRotY() - start.getRotY(), s.getRotZ() - start.getRotZ(),
                s.getOffsetX(), s.getOffsetY(), s.getOffsetZ(), s.getScaleX(), s.getScaleY(), s.getScaleZ()};
    }

    private static KeyframeStack<Keyframe<MathValue>> stack(BoneAnimation bone, int i) {
        return i < POS ? bone.rotationKeyFrames() : i < SIZE ? bone.positionKeyFrames() : bone.scaleKeyFrames();
    }

    private static boolean has(BoneAnimation bone, int i) {
        return !stack(bone, i).xKeyframes().isEmpty();
    }

    /** A bone's nine numbers at a moment of its clip, as GeckoLib plays it (what the clip leaves alone: at rest). */
    private static double[] sample(BoneAnimation bone, double tick) {
        double[] out = rest();
        for (int i = 0; i < ALL; i += 3) {
            if (has(bone, i)) {
                KeyframeStack<Keyframe<MathValue>> keys = stack(bone, i);
                out[i] = value(keys.xKeyframes(), tick, i == ROT, Axis.X);
                out[i + 1] = value(keys.yKeyframes(), tick, i == ROT, Axis.Y);
                out[i + 2] = value(keys.zKeyframes(), tick, i == ROT, Axis.Z);
            }
        }
        return out;
    }

    /** (GeckoLib's own reading of its keys, AnimationController.getAnimationPointAtTick, which is private.) */
    private static double value(List<Keyframe<MathValue>> keys, double tick, boolean turn, Axis axis) {
        double end = 0.0;
        Keyframe<MathValue> key = keys.getLast();
        double into = tick;
        for (Keyframe<MathValue> k : keys) {
            end += k.length();
            if (end > tick) {
                key = k;
                into = tick - (end - k.length());
                break;
            }
        }
        return EasingType.lerpWithOverride(new AnimationPoint(key, into, key.length(), number(key.startValue(), turn, axis),
                number(key.endValue(), turn, axis)), null);
    }

    private static double number(MathValue value, boolean turn, Axis axis) {
        double v = value.get();
        if (turn && !(value instanceof Constant)) {
            v = Math.toRadians(v);
            return axis == Axis.Z ? v : -v;
        }
        return v;
    }

    private static double wrap(double tick, double length) {
        double m = tick % length;
        return m < 0.0 ? m + length : m;
    }

    private static double sum(double[] a) {
        double out = 0.0;
        for (double x : a) {
            out += Math.abs(x);
        }
        return out;
    }

    private static double apart(double[] a, double[] b) {
        double out = 0.0;
        for (int i = 0; i < a.length; i++) {
            out += Math.abs(a[i] - b[i]);
        }
        return out;
    }
}

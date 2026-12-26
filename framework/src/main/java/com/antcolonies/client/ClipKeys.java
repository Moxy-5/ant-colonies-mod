package com.antcolonies.client;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;

import it.unimi.dsi.fastutil.doubles.DoubleArrays;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenCustomHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.animation.Animation;
import software.bernie.geckolib.animation.EasingType;
import software.bernie.geckolib.animation.keyframe.BoneAnimation;
import software.bernie.geckolib.animation.keyframe.Keyframe;
import software.bernie.geckolib.animation.keyframe.KeyframeLocation;
import software.bernie.geckolib.animation.keyframe.KeyframeStack;
import software.bernie.geckolib.loading.math.MathValue;
import software.bernie.geckolib.loading.math.value.Constant;
import software.bernie.geckolib.loading.object.BakedAnimations;

/**
 * An animal's clips held lighter and found faster, every pose bit for bit the same (2026-12-22). The clips are keyed
 * every half tick on every bone and axis, 7 million keys in all, and GeckoLib finds the key of the moment by walking the
 * keys from the clip's start, for each axis of each bone, each frame. Two changes to a file's clips as GeckoLib reads it
 * ({@code mixin/ClipFileMixin}):
 * <ul>
 * <li>keys in a row that hold the same number (a bone that rests, an axis that never turns) become one key as long;</li>
 * <li>each axis's keys carry the moment each one ends, so the key of the moment is found by halving
 * ({@code mixin/ClipKeyMixin}) and not by walking.</li>
 * </ul>
 * Only the files a mod signs up; every other clip is read and played by GeckoLib's own code. That a pose is the same is
 * held by a test that plays every signed-up clip both ways ({@code ClipKeysTest} in the savanna mod).
 */
public final class ClipKeys {
    /** GeckoLib gives every key an empty list of its own; these share one. */
    private static final List<MathValue> NO_ARGUMENTS = new ObjectArrayList<>(0);
    private static final List<Predicate<ResourceLocation>> WANTED = new CopyOnWriteArrayList<>();

    private ClipKeys() {
    }

    /** Signs up clip files (by their place, as {@code antcolonies:animations/entity/lion.animation.json}); before the game's files are read. */
    public static void signUp(Predicate<ResourceLocation> files) {
        WANTED.add(files);
    }

    public static boolean wanted(ResourceLocation file) {
        for (Predicate<ResourceLocation> files : WANTED) {
            if (files.test(file)) {
                return true;
            }
        }
        return false;
    }

    /**
     * The moments (ticks from the clip's start) the keys of an axis end. Most axes of a clip share one such list, and an
     * insect asks for them all at one moment: the place last found is tried first.
     */
    private static final class Moments {
        private final double[] ends;
        /** Only a guess, checked each time (so it does no harm if two threads ask at once). */
        private int last;

        private Moments(double[] ends) {
            this.ends = ends;
        }

        /** The first key ending after this moment; the number of keys if none does. */
        private int at(double tick) {
            double[] ends = this.ends;
            int guess = last;
            if ((guess == ends.length || ends[guess] > tick) && (guess == 0 || ends[guess - 1] <= tick)) {
                return guess;
            }
            int low = 0, high = ends.length;
            while (low < high) {
                int middle = (low + high) >>> 1;
                if (ends[middle] > tick) {
                    high = middle;
                } else {
                    low = middle + 1;
                }
            }
            last = low;
            return low;
        }
    }

    /** One axis's keys, with the moment (ticks from the clip's start) each one ends, summed as GeckoLib sums them. */
    public static final class Timed extends ObjectArrayList<Keyframe<MathValue>> {
        private static final long serialVersionUID = 1L;
        private final transient Moments moments;

        private Timed(List<Keyframe<MathValue>> keys, Moments moments) {
            super(keys);
            this.moments = moments;
        }

        /** As GeckoLib's {@code AnimationController.getCurrentKeyFrameLocation}: the first key ending after this moment, else the last. */
        public KeyframeLocation<Keyframe<MathValue>> at(double tick) {
            double[] ends = moments.ends;
            int low = moments.at(tick);
            if (low == ends.length) {
                return new KeyframeLocation<>(get(low - 1), tick);
            }
            Keyframe<MathValue> key = get(low);
            return new KeyframeLocation<>(key, tick - (ends[low] - key.length()));
        }
    }

    /** A file's clips made light. */
    public static BakedAnimations lighten(BakedAnimations clips) {
        Map<String, Animation> out = new Object2ObjectOpenHashMap<>();
        clips.animations().forEach((name, clip) -> {
            // (most axes of a clip are keyed at the same moments: one list of moments for them all)
            Map<double[], Moments> moments = new Object2ObjectOpenCustomHashMap<>(DoubleArrays.HASH_STRATEGY);
            BoneAnimation[] bones = clip.boneAnimations().clone();
            for (int i = 0; i < bones.length; i++) {
                BoneAnimation b = bones[i];
                bones[i] = new BoneAnimation(b.boneName(), lighten(b.rotationKeyFrames(), moments),
                        lighten(b.positionKeyFrames(), moments), lighten(b.scaleKeyFrames(), moments));
            }
            out.put(name, new Animation(clip.name(), clip.length(), clip.loopType(), bones, clip.keyFrames()));
        });
        return new BakedAnimations(out);
    }

    private static KeyframeStack<Keyframe<MathValue>> lighten(KeyframeStack<Keyframe<MathValue>> stack,
            Map<double[], Moments> moments) {
        return new KeyframeStack<>(lighten(stack.xKeyframes(), moments), lighten(stack.yKeyframes(), moments), lighten(stack.zKeyframes(), moments));
    }

    private static List<Keyframe<MathValue>> lighten(List<Keyframe<MathValue>> keys, Map<double[], Moments> moments) {
        if (keys.isEmpty()) {
            return keys;
        }
        for (Keyframe<MathValue> key : keys) {
            if (!(key.length() >= 0.0)) {
                return keys;            // (keys out of order: left to GeckoLib)
            }
        }
        List<Keyframe<MathValue>> out = new ObjectArrayList<>();
        double from = 0.0;              // where this key starts, as GeckoLib sums it
        for (int i = 0; i < keys.size();) {
            Keyframe<MathValue> key = keys.get(i);
            double end = from + key.length();
            int next = i + 1;
            if (still(key)) {
                while (next < keys.size() && still(keys.get(next)) && same(keys.get(next).startValue(), key.startValue())) {
                    end += keys.get(next).length();
                    next++;
                }
            }
            double length = next == i + 1 ? key.length() : lengthTo(from, end);
            if (length >= 0.0) {
                out.add(key.easingArgs().isEmpty() ? new Keyframe<>(length, key.startValue(), key.endValue(), key.easingType(), NO_ARGUMENTS) : key);
            } else {
                out.addAll(keys.subList(i, next));
            }
            from = end;
            i = next;
        }
        double[] ends = new double[out.size()];
        double end = 0.0;
        for (int i = 0; i < ends.length; i++) {
            end += out.get(i).length();
            ends[i] = end;
        }
        return new Timed(out, moments.computeIfAbsent(ends, Moments::new));
    }

    /** A key that holds one number from its start to its end. */
    private static boolean still(Keyframe<MathValue> key) {
        return key.easingType() == EasingType.LINEAR && key.easingArgs().isEmpty() && same(key.startValue(), key.endValue());
    }

    private static boolean same(MathValue a, MathValue b) {
        return a instanceof Constant x && b instanceof Constant y
                && Double.doubleToRawLongBits(x.value()) == Double.doubleToRawLongBits(y.value()) && Double.isFinite(x.value());
    }

    /** The length that, added to {@code from}, gives exactly {@code end}, so every key after it starts where it did; below 0: none does. */
    private static double lengthTo(double from, double end) {
        double length = end - from;
        for (double l : new double[] {length, Math.nextUp(length), Math.nextDown(length)}) {
            if (l >= 0.0 && from + l == end) {
                return l;
            }
        }
        return -1.0;
    }
}

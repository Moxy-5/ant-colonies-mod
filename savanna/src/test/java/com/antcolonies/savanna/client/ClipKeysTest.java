package com.antcolonies.savanna.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.Reader;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.antcolonies.client.ClipKeys;
import com.antcolonies.savanna.SavannaMod;
import com.google.gson.JsonParser;

import net.minecraft.core.Direction.Axis;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.animation.Animation;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.EasingType;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.keyframe.AnimationPoint;
import software.bernie.geckolib.animation.keyframe.BoneAnimation;
import software.bernie.geckolib.animation.keyframe.Keyframe;
import software.bernie.geckolib.animation.keyframe.KeyframeStack;
import software.bernie.geckolib.loading.FileLoader;
import software.bernie.geckolib.loading.json.typeadapter.KeyFramesAdapter;
import software.bernie.geckolib.loading.math.MathValue;
import software.bernie.geckolib.loading.object.BakedAnimations;

/**
 * The clips held light ({@link ClipKeys}, 2026-12-22) draw every animal exactly as before: every axis of every bone of
 * every clip of every animal's file, played by GeckoLib's own clip player as the file says it and held light, gives the
 * same number to the last bit at moments all along the clip (at keys, a hair to each side, between them, and past the end).
 */
class ClipKeysTest {
    /** Moments tried along each axis (each at a key, a hair before and after it, and somewhere in it). */
    private static final int ALONG = 10;

    private final AnimationController<?> player = new AnimationController<>(null, "test", 0, state -> PlayState.CONTINUE);
    private final MethodHandle point;
    private long moments, keysBefore, keysAfter;

    ClipKeysTest() throws Exception {
        Method m = AnimationController.class.getDeclaredMethod("getAnimationPointAtTick", List.class, double.class, boolean.class, Axis.class);
        m.setAccessible(true);
        point = MethodHandles.lookup().unreflect(m);
    }

    @Test
    void everyPoseIsTheSameToTheLastBit() throws Throwable {
        assertTrue(java.util.Arrays.stream(AnimationController.class.getDeclaredMethods()).anyMatch(m -> m.getName().contains("byTime")),
                "GeckoLib's clip player does not find the keys by their time (mixin/ClipKeyMixin is not in)");
        assertTrue(java.util.Arrays.stream(FileLoader.class.getDeclaredMethods()).anyMatch(m -> m.getName().contains("lighten")),
                "GeckoLib's clip files are not held light as they are read (mixin/ClipFileMixin is not in)");
        Path folder = Path.of(ClipKeysTest.class.getResource("/assets/antcolonies/animations/entity").toURI());
        int files = 0;
        try (var all = Files.list(folder)) {
            for (Path file : all.sorted().toList()) {
                String name = file.getFileName().toString();
                boolean colony = name.startsWith("termite") || name.startsWith("matabele");
                assertEquals(!colony, ClipKeys.wanted(ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "animations/entity/" + name)), name);
                if (!colony) {
                    check(name, file);
                    files++;
                }
            }
        }
        System.out.println("[clip keys] " + files + " files, " + keysBefore + " keys held as " + keysAfter + ", " + moments + " moments the same");
        assertTrue(files > 30 && keysAfter < keysBefore, files + " files, " + keysBefore + " keys, " + keysAfter + " after");
    }

    private void check(String file, Path path) throws Throwable {
        BakedAnimations plain;
        try (Reader in = Files.newBufferedReader(path)) {
            plain = KeyFramesAdapter.GEO_GSON.fromJson(JsonParser.parseReader(in).getAsJsonObject().get("animations"), BakedAnimations.class);
        }
        BakedAnimations light = ClipKeys.lighten(plain);
        assertEquals(plain.animations().keySet(), light.animations().keySet(), file);
        for (Animation a : plain.animations().values()) {
            Animation b = light.getAnimation(a.name());
            assertEquals(a.length(), b.length(), a.name());
            assertEquals(a.loopType(), b.loopType(), a.name());
            assertEquals(a.keyFrames(), b.keyFrames(), a.name());
            assertEquals(a.boneAnimations().length, b.boneAnimations().length, a.name());
            for (int i = 0; i < a.boneAnimations().length; i++) {
                BoneAnimation x = a.boneAnimations()[i], y = b.boneAnimations()[i];
                assertEquals(x.boneName(), y.boneName());
                String where = file + " " + a.name() + " " + x.boneName();
                check(where + " turn", a.length(), x.rotationKeyFrames(), y.rotationKeyFrames(), true);
                check(where + " place", a.length(), x.positionKeyFrames(), y.positionKeyFrames(), false);
                check(where + " size", a.length(), x.scaleKeyFrames(), y.scaleKeyFrames(), false);
            }
        }
    }

    private void check(String where, double length, KeyframeStack<Keyframe<MathValue>> plain, KeyframeStack<Keyframe<MathValue>> light,
            boolean turn) throws Throwable {
        check(where, length, plain.xKeyframes(), light.xKeyframes(), turn, Axis.X);
        check(where, length, plain.yKeyframes(), light.yKeyframes(), turn, Axis.Y);
        check(where, length, plain.zKeyframes(), light.zKeyframes(), turn, Axis.Z);
    }

    private void check(String where, double length, List<Keyframe<MathValue>> plain, List<Keyframe<MathValue>> light, boolean turn, Axis axis)
            throws Throwable {
        assertEquals(plain.isEmpty(), light.isEmpty(), where);
        if (plain.isEmpty()) {
            return;
        }
        keysBefore += plain.size();
        keysAfter += light.size();
        assertFalse(light.size() > plain.size(), where);
        same(where, 0.0, plain, light, turn, axis);
        same(where, length, plain, light, turn, axis);
        same(where, length * 1.7 + 3.0, plain, light, turn, axis);
        int step = Math.max(1, plain.size() / ALONG);
        double at = 0.0;
        for (int i = 0; i < plain.size(); i++) {
            double key = plain.get(i).length();
            if (i % step == 0) {
                same(where, at + key * ((i * 0.6180339887) % 1.0), plain, light, turn, axis);
                same(where, Math.max(0.0, Math.nextDown(at + key)), plain, light, turn, axis);
                same(where, at + key, plain, light, turn, axis);
                same(where, Math.nextUp(at + key), plain, light, turn, axis);
            }
            at += key;
        }
    }

    private void same(String where, double tick, List<Keyframe<MathValue>> plain, List<Keyframe<MathValue>> light, boolean turn, Axis axis)
            throws Throwable {
        AnimationPoint a = (AnimationPoint) point.invoke(player, plain, tick, turn, axis);
        AnimationPoint b = (AnimationPoint) point.invoke(player, light, tick, turn, axis);
        float x = (float) EasingType.lerpWithOverride(a, null), y = (float) EasingType.lerpWithOverride(b, null);
        moments++;
        // (+ 0: a resting axis is written -0 and GeckoLib's sums give 0 or -0 for it from one moment to the next; no turn either way)
        if (Float.floatToRawIntBits(x + 0.0F) != Float.floatToRawIntBits(y + 0.0F)) {
            throw new AssertionError(where + " " + axis + " at " + tick + ": " + x + " as made, " + y + " held light");
        }
        // (a blend into the clip starts from its first moment's number)
        if (tick == 0.0 && Double.doubleToRawLongBits(a.animationStartValue()) != Double.doubleToRawLongBits(b.animationStartValue())) {
            throw new AssertionError(where + " " + axis + " starts at " + a.animationStartValue() + " as made, " + b.animationStartValue() + " held light");
        }
    }
}

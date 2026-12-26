package com.antcolonies.savanna.client;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Predicate;

import org.junit.jupiter.api.Test;

import com.antcolonies.client.ClipKeys;
import com.antcolonies.entity.body.AntAnimationController;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.Animation;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.loading.json.typeadapter.KeyFramesAdapter;
import software.bernie.geckolib.loading.object.BakedAnimations;
import software.bernie.geckolib.model.GeoModel;

/**
 * An insect's body and head players are shown only their own bones ({@link AntAnimationController#process}, 2026-12-24).
 * Every insect's bones, moved for a while through its clips, their changes and stops, stand as they did when each player
 * worked out every bone and let go of the others': the same to the last bit.
 */
@SuppressWarnings({"unchecked", "rawtypes"})
class OwnBonesTest {
    private static final int FRAMES = 1500;

    @Test
    void everyPoseIsTheSameToTheLastBit() throws Exception {
        Path assets = Path.of(OwnBonesTest.class.getResource("/assets/antcolonies/animations/entity").toURI());
        int insects = 0;
        try (var all = Files.list(assets)) {
            for (Path clips : all.sorted().toList()) {
                String name = clips.getFileName().toString().replace(".animation.json", "");
                Path shape = assets.resolve("../../geo/entity/" + name + ".geo.json").normalize();
                if ((name.startsWith("driver_ant") || name.startsWith("termite") || name.startsWith("matabele")) && Files.exists(shape)) {
                    check(name, clips, shape);
                    insects++;
                }
            }
        }
        System.out.println("[own bones] " + insects + " insects, " + FRAMES + " frames each the same");
        assertTrue(insects >= 4, insects + " insects");
    }

    private static void check(String name, Path clipFile, Path shape) throws Exception {
        BakedAnimations clips;
        try (Reader in = Files.newBufferedReader(clipFile)) {
            clips = KeyFramesAdapter.GEO_GSON.fromJson(JsonParser.parseReader(in).getAsJsonObject().get("animations"), BakedAnimations.class);
        }
        if (name.startsWith("driver_ant")) {
            clips = ClipKeys.lighten(clips);
        }
        Insect now = new Insect(clips, shape, false), before = new Insect(clips, shape, true);
        List<String> names = clips.animations().keySet().stream().sorted().toList();
        Random random = new Random(name.hashCode());
        double time = 10.0;
        int moved = 0;
        for (int frame = 0; frame < FRAMES; frame++) {
            for (int player = 0; player < 3; player++) {
                if (random.nextInt(25) == 0) {
                    RawAnimation next = random.nextInt(4) == 0 ? null : random.nextBoolean()
                            ? RawAnimation.begin().thenLoop(names.get(random.nextInt(names.size())))
                            : RawAnimation.begin().thenPlay(names.get(random.nextInt(names.size())));
                    now.plays[player] = next;
                    before.plays[player] = next;
                }
            }
            time += random.nextInt(8) == 0 ? 3.0 * random.nextDouble() : 0.35 * random.nextDouble();
            now.draw(time);
            before.draw(time);
            for (int i = 0; i < now.bones.size(); i++) {
                float[] a = numbers(now.bones.get(i)), b = numbers(before.bones.get(i));
                for (int k = 0; k < a.length; k++) {
                    if (Float.floatToRawIntBits(a[k]) != Float.floatToRawIntBits(b[k])) {
                        throw new AssertionError(name + " frame " + frame + " " + now.bones.get(i).getName() + " number " + k + ": " + b[k] + " before, " + a[k] + " now");
                    }
                    moved += a[k] != 0.0F && a[k] != 1.0F ? 1 : 0;
                }
            }
        }
        assertTrue(moved > FRAMES, name + " hardly moved");
    }

    private static float[] numbers(GeoBone b) {
        return new float[] {b.getRotX(), b.getRotY(), b.getRotZ(), b.getPosX(), b.getPosY(), b.getPosZ(), b.getScaleX(), b.getScaleY(), b.getScaleZ()};
    }

    /** One insect with its three players, as {@code AbstractAntEntity.registerControllers} makes them, or as they were before. */
    private static final class Insect implements GeoAnimatable {
        final RawAnimation[] plays = new RawAnimation[3];
        final List<GeoBone> bones = new ArrayList<>();
        private final GeoModel model;
        private final AnimatableManager manager;
        private final boolean before;

        Insect(BakedAnimations clips, Path shape, boolean before) throws Exception {
            this.before = before;
            model = new GeoModel() {
                @Override
                public ResourceLocation getModelResource(GeoAnimatable a) {
                    return null;
                }

                @Override
                public ResourceLocation getTextureResource(GeoAnimatable a) {
                    return null;
                }

                @Override
                public ResourceLocation getAnimationResource(GeoAnimatable a) {
                    return null;
                }

                @Override
                public Animation getAnimation(GeoAnimatable a, String clip) {
                    return clips.getAnimation(clip);
                }
            };
            JsonObject json;
            try (Reader in = Files.newBufferedReader(shape)) {
                json = JsonParser.parseReader(in).getAsJsonObject();
            }
            for (JsonElement e : json.getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones")) {
                GeoBone bone = new GeoBone(null, e.getAsJsonObject().get("name").getAsString(), false, 0.0, false, false);
                if (e.getAsJsonObject().has("rotation")) {
                    var turn = e.getAsJsonObject().getAsJsonArray("rotation");
                    bone.updateRotation((float) Math.toRadians(-turn.get(0).getAsDouble()), (float) Math.toRadians(-turn.get(1).getAsDouble()),
                            (float) Math.toRadians(turn.get(2).getAsDouble()));
                }
                bones.add(bone);
                model.getAnimationProcessor().registerGeoBone(bone);
            }
            manager = new AnimatableManager(this);
        }

        @Override
        public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
            controllers.add(player("body", 0, AntAnimationController.BODY_BONES));
            controllers.add(player("head", 1, AntAnimationController.HEAD_BONES));
            controllers.add(player("extra", 2, AntAnimationController.ALL_BONES));
        }

        private AnimationController player(String name, int which, Predicate<String> owns) {
            AnimationController.AnimationStateHandler plays = state -> this.plays[which] == null ? PlayState.STOP : state.setAndContinue(this.plays[which]);
            return !before ? new AntAnimationController(null, name, 3, plays, owns) : new AntAnimationController(null, name, 3, plays, AntAnimationController.ALL_BONES) {
                @Override
                public void process(GeoModel model, AnimationState state, Map bones, Map snapshots, double time, boolean crash) {
                    super.process(model, state, bones, snapshots, time, crash);
                    ((Map<String, ?>) getBoneAnimationQueues()).keySet().removeIf(owns.negate());
                }
            };
        }

        void draw(double time) {
            model.getAnimationProcessor().tickAnimation(this, model, manager, time, new AnimationState(this, 0, 0, 0, false), false);
        }

        @Override
        public AnimatableInstanceCache getAnimatableInstanceCache() {
            return null;
        }

        @Override
        public double getTick(Object o) {
            return 0;
        }
    }
}

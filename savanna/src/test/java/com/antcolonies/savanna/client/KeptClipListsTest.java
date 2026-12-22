package com.antcolonies.savanna.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;

import com.antcolonies.client.ClipKeys;
import com.antcolonies.entity.body.SteadyController;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;

import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.Animation;
import software.bernie.geckolib.animation.AnimationProcessor;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.loading.json.raw.Model;
import software.bernie.geckolib.loading.json.typeadapter.KeyFramesAdapter;
import software.bernie.geckolib.loading.object.BakedAnimations;
import software.bernie.geckolib.loading.object.BakedModelFactory;
import software.bernie.geckolib.loading.object.GeometryTree;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * An animal drawn by GeckoLib's own processor with its clip lists kept from frame to frame ({@code mixin/ClipQueueMixin})
 * and its clips held light ({@link ClipKeys}) stands in every frame, on every bone, exactly as one whose lists are made
 * new each frame and whose clips are as GeckoLib reads them: through walks, a rest, blends between them and a stop.
 */
class KeptClipListsTest {
    private static final Path ASSETS = assets();
    private static final String[] CLIPS = {"walk", "rest", "walk", null, "roar", "walk"};

    private static Path assets() {
        try {
            return Path.of(KeptClipListsTest.class.getResource("/assets/antcolonies").toURI());
        } catch (java.net.URISyntaxException e) {
            throw new IllegalStateException(e);
        }
    }

    private static final class Animal implements GeoAnimatable {
        private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
        private String clip;
        private SteadyController<Animal> player;

        @Override
        public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
            player = new SteadyController<>(this, "body", 4, state -> clip == null ? software.bernie.geckolib.animation.PlayState.STOP
                    : state.setAndContinue(RawAnimation.begin().thenLoop(clip)));
            player.setCustomInstructionKeyframeHandler(note -> {
            });
            controllers.add(player);
        }

        @Override
        public AnimatableInstanceCache getAnimatableInstanceCache() {
            return cache;
        }

        @Override
        public double getTick(Object animal) {
            return 0;
        }
    }

    /** One way of drawing: its own bones, clips and processor. */
    private static final class Drawing extends GeoModel<Animal> {
        private final BakedAnimations clips;
        private final AnimationProcessor<Animal> processor = new AnimationProcessor<>(this);
        private final Animal animal = new Animal();
        private final AnimatableManager<Animal> manager = new AnimatableManager<>(animal);

        private Drawing(BakedAnimations clips) throws Exception {
            this.clips = clips;
            processor.setActiveModel(BakedModelFactory.getForNamespace("antcolonies").constructGeoModel(
                    GeometryTree.fromModel(KeyFramesAdapter.GEO_GSON.fromJson(json("geo/entity/lion.geo.json"), Model.class))));
        }

        private void frame(String clip, double tick) {
            animal.clip = clip;
            processor.tickAnimation(animal, this, manager, tick, new AnimationState<>(animal, 0, 0, 0, false), false);
        }

        @Override
        public AnimationProcessor<Animal> getAnimationProcessor() {
            return processor;
        }

        @Override
        public Animation getAnimation(Animal animal, String name) {
            return clips.getAnimation(name);
        }

        @Override
        public ResourceLocation getModelResource(Animal animal) {
            return null;
        }

        @Override
        public ResourceLocation getTextureResource(Animal animal) {
            return null;
        }

        @Override
        public ResourceLocation getAnimationResource(Animal animal) {
            return null;
        }
    }

    private static JsonElement json(String file) throws Exception {
        try (Reader in = Files.newBufferedReader(ASSETS.resolve(file))) {
            return JsonParser.parseReader(in);
        }
    }

    @Test
    void anAnimalDrawnOnKeptListsStandsTheSame() throws Exception {
        BakedAnimations clips = KeyFramesAdapter.GEO_GSON.fromJson(
                json("animations/entity/lion.animation.json").getAsJsonObject().get("animations"), BakedAnimations.class);
        Drawing asMade = new Drawing(clips), kept = new Drawing(ClipKeys.lighten(clips));
        for (int frame = 0; frame < 3000; frame++) {
            String clip = CLIPS[frame / 220 % CLIPS.length];
            double tick = 5.0 + frame * 0.23;
            asMade.animal.player.getBoneAnimationQueues().clear();      // (a player with no lists makes them all new, as GeckoLib does)
            Object before = kept.animal.player.getBoneAnimationQueues().get("head");
            asMade.frame(clip, tick);
            kept.frame(clip, tick);
            if (frame > 0) {
                assertSame(before, kept.animal.player.getBoneAnimationQueues().get("head"), "the lists are made new (mixin/ClipQueueMixin is not in)");
                if (clip != null) {
                    assertNotSame(before, asMade.animal.player.getBoneAnimationQueues().get("head"));
                }
            }
            for (GeoBone a : asMade.processor.getRegisteredBones()) {
                GeoBone b = kept.processor.getBone(a.getName());
                assertEquals(stand(a), stand(b), "frame " + frame + ", " + clip + ", " + a.getName());
            }
        }
    }

    /** The bone's nine numbers (0 and -0 the same: + 0). */
    private static java.util.List<Float> stand(GeoBone b) {
        return java.util.List.of(b.getRotX() + 0.0F, b.getRotY() + 0.0F, b.getRotZ() + 0.0F, b.getPosX() + 0.0F, b.getPosY() + 0.0F,
                b.getPosZ() + 0.0F, b.getScaleX() + 0.0F, b.getScaleY() + 0.0F, b.getScaleZ() + 0.0F);
    }
}

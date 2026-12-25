package com.antcolonies.savanna.client;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import org.junit.jupiter.api.Test;

import com.antcolonies.entity.body.BodyPlans;
import com.antcolonies.entity.body.GaitShift;
import com.antcolonies.entity.body.Gaits;
import com.antcolonies.entity.body.SteadyController;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.Animation;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.loading.json.typeadapter.KeyFramesAdapter;
import software.bernie.geckolib.loading.object.BakedAnimations;
import software.bernie.geckolib.model.GeoModel;

/**
 * An animal's legs never stop while it builds up to its run or slows out of it (2026-12-25): every animal with two gaits
 * or more, its own clips played by the game's own clip player through a start, a run and a stop. GeckoLib's blend held the
 * legs still for a fifth of a second at each change of gait while the body slid on; the user saw it, stills did not.
 */
class StridesTest {
    /** Frames drawn a tick. */
    private static final int FRAMES = 3;

    /** The game's own clip player on an animal's own clips, with no world round it. */
    static final class Drawn implements GeoAnimatable {
        final Gaits gaits;
        final Set<String> legs = new HashSet<>();
        final List<GeoBone> bones = new ArrayList<>();
        final BakedAnimations clips;
        final String idle;
        private final GaitShift shift = new GaitShift();
        private final GeoModel<Drawn> model;
        private final AnimatableManager<Drawn> manager;
        private final AnimationState<Drawn> state = new AnimationState<>(this, 0, 0, 0, false);
        private double speed, stride, time;
        private int still = 9;
        Runnable each = () -> { };

        Drawn(String name) throws Exception {
            gaits = BodyPlans.gaitsOf(name);
            read("body_plans/" + name + ".json").getAsJsonObject("legs").entrySet()
                    .forEach(l -> l.getValue().getAsJsonArray().forEach(b -> legs.add(b.getAsString())));
            clips = KeyFramesAdapter.GEO_GSON.fromJson(read("animations/entity/" + name + ".animation.json").get("animations"), BakedAnimations.class);
            idle = clips.animations().containsKey("idle") ? "idle" : clips.animations().keySet().stream().filter(c -> c.contains("idle")).sorted().findFirst().orElseThrow();
            model = new GeoModel<>() {
                @Override
                public ResourceLocation getModelResource(Drawn d) {
                    return null;
                }

                @Override
                public ResourceLocation getTextureResource(Drawn d) {
                    return null;
                }

                @Override
                public ResourceLocation getAnimationResource(Drawn d) {
                    return null;
                }

                @Override
                public Animation getAnimation(Drawn d, String clip) {
                    return clips.getAnimation(clip);
                }
            };
            for (var b : read("geo/entity/" + name + ".geo.json").getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones")) {
                GeoBone bone = new GeoBone(null, b.getAsJsonObject().get("name").getAsString(), false, 0.0, false, false);
                bones.add(bone);
                model.getAnimationProcessor().registerGeoBone(bone);
            }
            manager = new AnimatableManager<>(this);
        }

        private static JsonObject read(String path) throws Exception {
            try (Reader in = Files.newBufferedReader(Path.of(StridesTest.class.getResource("/assets/antcolonies/" + path).toURI()))) {
                return JsonParser.parseReader(in).getAsJsonObject();
            }
        }

        private PlayState animate(AnimationState<Drawn> state) {
            var player = state.getController();
            player.setAnimationSpeed(1.0);
            if (still > 3) {
                return state.setAndContinue(RawAnimation.begin().thenLoop(idle));
            }
            Gaits.Gait gait = shift.shown(gaits.pick(stride), stride, player);
            player.setAnimationSpeed(gait.rate(stride));
            return state.setAndContinue(gait.loop());
        }

        /** Draws a tick at this speed (blocks a tick at size 1), its speed taken as the animals take theirs. */
        void tick(double speed) {
            if (speed > 0.004) {
                stride = still > 3 ? speed : stride + (speed - stride) * 0.5;
                still = 0;
            } else {
                still++;
            }
            for (int f = 0; f < FRAMES; f++) {
                time += 1.0 / FRAMES;
                model.getAnimationProcessor().tickAnimation(this, model, manager, time, state, true);
                each.run();
            }
        }

        String clip() {
            return manager.getAnimationControllers().get("body").getCurrentAnimation().animation().name();
        }

        double speed() {
            return stride;
        }

        /** Its legs as drawn (degrees). */
        double[] legs() {
            return bones.stream().filter(b -> legs.contains(b.getName()))
                    .flatMapToDouble(b -> java.util.stream.DoubleStream.of(b.getRotX(), b.getRotY(), b.getRotZ())).map(Math::toDegrees).toArray();
        }

        @Override
        public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
            controllers.add(new SteadyController<>(this, "body", 4, this::animate));
        }

        @Override
        public AnimatableInstanceCache getAnimatableInstanceCache() {
            return null;
        }

        @Override
        public double getTick(Object o) {
            return time;
        }
    }

    static double apart(double[] a, double[] b) {
        double out = 0.0;
        for (int i = 0; i < a.length; i++) {
            out += Math.abs(a[i] - b[i]);
        }
        return out;
    }

    /** How far each gait's legs go in a tick at its own speed, taken over its stride (degrees, every joint), by its clip. */
    private static Map<String, Double> usual(String name) throws Exception {
        Map<String, Double> out = new TreeMap<>();
        Drawn d = new Drawn(name);
        for (Gaits.Gait g : d.gaits.order()) {
            double sum = 0.0, speed = Math.max(g.madeFor(), g.from() * 1.05);
            for (int i = 0; i < 90; i++) {
                double[] was = d.legs();
                d.tick(speed);
                sum += i < 30 ? 0.0 : apart(was, d.legs()) / 60.0;
            }
            out.put(g.clip(), sum / g.rate(speed));
        }
        return out;
    }

    @Test
    void noAnimalsLegsStopWhileItBuildsUpOrSlowsDown() throws Exception {
        BodyPlans.signUp(com.antcolonies.savanna.SavannaMod.class, "/assets/antcolonies/body_plans/");
        Map<String, String> halts = new TreeMap<>();
        for (String name : List.of("lion", "lioness", "lion_cub", "cheetah", "spotted_hyena", "impala", "warthog", "honey_badger", "gemsbok",
                "buffalo", "african_elephant")) {
            Drawn d = new Drawn(name);
            Gaits.Gait walk = d.gaits.order().get(0), run = d.gaits.order().get(d.gaits.order().size() - 1);
            double top = Math.max(run.madeFor(), run.from() * 1.1);
            Map<String, Double> usual = usual(name);
            List<Double> speeds = new ArrayList<>();
            for (int i = 1; i <= 24; i++) {
                speeds.add(walk.madeFor() * 0.6 + (top - walk.madeFor() * 0.6) * i / 24.0);
            }
            speeds.addAll(java.util.Collections.nCopies(20, top));
            for (int i = 23; i >= 0; i--) {
                speeds.add(walk.madeFor() + (top - walk.madeFor()) * i / 24.0);
            }
            speeds.addAll(java.util.Collections.nCopies(10, walk.madeFor()));
            for (int i = 0; i < 10; i++) {
                d.tick(0.0);
            }
            StringBuilder told = new StringBuilder();
            int slow = 0, longest = 0;
            for (double speed : speeds) {
                double[] was = d.legs();
                d.tick(speed);
                double part = apart(was, d.legs()) / (usual.get(d.clip()) * d.gaits.of(d.clip()).rate(d.speed()));
                slow = part < 0.4 ? slow + 1 : 0;
                longest = Math.max(longest, slow);
                told.append(d.clip().replaceAll(".*\\.", ""), 0, 2).append(Math.round(part * 100)).append(' ');
            }
            if (longest >= 3) {
                halts.put(name, told.toString());
            }
        }
        assertTrue(halts.isEmpty(), "legs that all but stop for three ticks on end while the animal goes on: " + halts);
    }
}

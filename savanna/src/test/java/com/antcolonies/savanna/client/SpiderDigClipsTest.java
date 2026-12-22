package com.antcolonies.savanna.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import software.bernie.geckolib.animation.Animation;
import software.bernie.geckolib.loading.json.typeadapter.KeyFramesAdapter;
import software.bernie.geckolib.loading.object.BakedAnimations;

/**
 * The spider's dig clips as the game file holds them (the dig plan's step 4 part B, 2026-12-05; written by
 * {@code python tools/spider_dig_clips.py game}): all 45 there and read the way GeckoLib reads them, moving only bones the
 * spider's model has, each with its place note at its start (its path in the burrow), the bites looping and the rest held
 * on their last frame, and the marks {@code animal/SpiderDigging} plays the dig by. And how long GeckoLib takes to read
 * the whole clip file (the spider's file is the mod's biggest: printed, and held under a few seconds).
 */
class SpiderDigClipsTest {
    private static final String FILE = "/assets/antcolonies/animations/entity/king_baboon_spider.animation.json";
    private static final String GEO = "/assets/antcolonies/geo/entity/king_baboon_spider.geo.json";
    private static final int TRIPS = 13;

    private static JsonObject read(String path) throws Exception {
        try (InputStream in = SpiderDigClipsTest.class.getResourceAsStream(path)) {
            assertNotNull(in, "no file " + path);
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    /** The dig's 45 clips with the marks each must carry. */
    private static List<String[]> digClips() {
        List<String[]> out = new ArrayList<>();
        for (int trip = 0; trip < TRIPS; trip++) {
            out.add(new String[] {"dig_down_" + trip});
            out.add(new String[] {"dig_bite_" + trip, "bite_1", "bite_2"});
            out.add(new String[] {"dig_up_" + trip, "take"});
        }
        for (String kind : new String[] {"straight", "right", "left"}) {
            out.add(new String[] {"dig_toss_" + kind, "flick", "land"});
        }
        out.add(new String[] {"dig_pluck", "pluck"});
        out.add(new String[] {"line_mouth", "lined"});
        out.add(new String[] {"lay_threads", "thread_1", "thread_2", "thread_3", "thread_4", "thread_5", "thread_6", "thread_7",
                "thread_8"});
        return out;
    }

    @Test
    void theDigsClipsAreInTheFileAsTheGamePlaysThem() throws Exception {
        JsonObject clips = read(FILE).getAsJsonObject("animations");
        BakedAnimations baked = KeyFramesAdapter.GEO_GSON.fromJson(clips, BakedAnimations.class);
        Set<String> bones = new HashSet<>();
        JsonObject geometry = read(GEO).getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject();
        for (JsonElement b : geometry.getAsJsonArray("bones")) {
            bones.add(b.getAsJsonObject().get("name").getAsString());
        }
        List<String[]> dig = digClips();
        assertEquals(45, dig.size());
        for (String[] want : dig) {
            String name = want[0];
            JsonObject clip = clips.getAsJsonObject(name);
            assertNotNull(clip, "the file has no " + name);
            Animation a = baked.getAnimation(name);
            assertNotNull(a, "GeckoLib does not read " + name);
            for (var bone : a.boneAnimations()) {
                assertTrue(bones.contains(bone.boneName()), name + " moves a bone the spider does not have: " + bone.boneName());
            }
            boolean bite = name.startsWith("dig_bite_");
            JsonElement loop = clip.get("loop");
            assertTrue(bite ? loop != null && loop.isJsonPrimitive() && loop.getAsJsonPrimitive().isBoolean() && loop.getAsBoolean()
                    : loop != null && "hold_on_last_frame".equals(loop.getAsString()), name + "'s loop is " + loop);
            JsonObject timeline = clip.getAsJsonObject("timeline");
            assertNotNull(timeline, name + " has no timeline");
            assertTrue(timeline.has("0") && timeline.get("0").getAsString().startsWith("place "), name + " has no place note at its start");
            double length = clip.get("animation_length").getAsDouble();
            Set<String> marks = new HashSet<>();
            for (String key : timeline.keySet()) {
                String note = timeline.get(key).getAsString();
                if (note.startsWith("mark ")) {
                    String[] w = note.split(" ");
                    assertEquals(5, w.length, name + ": a mark is its name and a point, " + note);
                    assertTrue(marks.add(w[1]), name + " has two marks " + w[1]);
                    double at = Double.parseDouble(key);
                    assertTrue(at >= 0.0 && at <= length, name + "'s mark " + w[1] + " at " + at + " outside its " + length + " s");
                }
            }
            for (int i = 1; i < want.length; i++) {
                assertTrue(marks.contains(want[i]), name + " has no mark " + want[i] + " (has " + marks + ")");
            }
            assertEquals(want.length - 1, marks.size(), name + "'s marks " + marks);
        }
        // the flick before the landing, and the ball let go before the clip ends
        for (String kind : new String[] {"straight", "right", "left"}) {
            JsonObject timeline = clips.getAsJsonObject("dig_toss_" + kind).getAsJsonObject("timeline");
            double flick = -1, land = -1;
            for (String key : timeline.keySet()) {
                String note = timeline.get(key).getAsString();
                flick = note.startsWith("mark flick ") ? Double.parseDouble(key) : flick;
                land = note.startsWith("mark land ") ? Double.parseDouble(key) : land;
            }
            assertTrue(flick > 0.0 && land > flick, "dig_toss_" + kind + ": the flick at " + flick + ", the landing at " + land);
        }
    }

    /** How long GeckoLib takes to read the spider's whole clip file (its own two steps: the JSON, then its clips). */
    @Test
    void theSpidersClipFileLoadsQuickly() throws Exception {
        long best = Long.MAX_VALUE, parseBest = Long.MAX_VALUE;
        int clips = 0;
        for (int run = 0; run < 3; run++) {
            long t0 = System.nanoTime();
            JsonObject json = read(FILE);
            long t1 = System.nanoTime();
            BakedAnimations baked = KeyFramesAdapter.GEO_GSON.fromJson(json.getAsJsonObject("animations"), BakedAnimations.class);
            long t2 = System.nanoTime();
            clips = baked.animations().size();
            if (run > 0) {                                   // (the first run warms the reader up)
                best = Math.min(best, t2 - t0);
                parseBest = Math.min(parseBest, t1 - t0);
            }
        }
        System.out.printf("[spider clips] %d clips read in %.0f ms (the JSON %.0f ms, GeckoLib's clips %.0f ms)%n", clips,
                best / 1e6, parseBest / 1e6, (best - parseBest) / 1e6);
        assertFalse(clips < 45, "the file holds only " + clips + " clips");
        assertTrue(best < 5_000_000_000L, "the spider's clip file took " + best / 1e6 + " ms to read");
    }
}

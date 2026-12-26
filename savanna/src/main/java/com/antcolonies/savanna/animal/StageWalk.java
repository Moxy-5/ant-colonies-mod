package com.antcolonies.savanna.animal;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.util.Mth;

/**
 * How far back an elephant steps in a scene that walks it ({@code back} in {@code trunk/african_elephant.json}, made with the
 * clip by {@code tools/water_spray.py bake}): the clip plants its feet, the server moves its body by the same sum, so no foot slides.
 */
final class StageWalk {
    /** Ticks a player sees it later than it is: moved so much sooner. */
    private static final int LAG = 3;
    private static final Map<String, double[]> ALL = read();

    private StageWalk() {
    }

    /** Pixels (of the bull) it goes back in this tick of the clip ({@code clipTick}; below 0 while it is eased into); below 0: ahead. */
    static double step(String clip, int clipTick) {
        double[] back = ALL.get(clip);
        int i = clipTick + AfricanElephantEntity.BLEND + LAG;
        return back == null ? 0 : back[Mth.clamp(i + 1, 0, back.length - 1)] - back[Mth.clamp(i, 0, back.length - 1)];
    }

    /** The farthest it gets from where it stood (pixels of the bull; below 0: ahead). */
    static double farthest(String clip) {
        double far = 0;
        for (double b : ALL.getOrDefault(clip, new double[0])) {
            far = Math.abs(b) > Math.abs(far) ? b : far;
        }
        return far;
    }

    private static Map<String, double[]> read() {
        String path = "/assets/antcolonies/trunk/african_elephant.json";
        Map<String, double[]> out = new HashMap<>();
        try (InputStream in = StageWalk.class.getResourceAsStream(path)) {
            JsonObject all = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            for (Map.Entry<String, JsonElement> scene : all.entrySet()) {
                JsonArray back = scene.getValue().getAsJsonObject().getAsJsonArray("back");
                if (back != null) {
                    out.put(scene.getKey(), back.asList().stream().mapToDouble(JsonElement::getAsDouble).toArray());
                }
            }
        } catch (IOException e) {
            throw new IllegalStateException("cannot read " + path, e);
        }
        return out;
    }
}

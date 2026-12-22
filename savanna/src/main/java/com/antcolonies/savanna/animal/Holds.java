package com.antcolonies.savanna.animal;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import javax.annotation.Nullable;

import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.antcolonies.savanna.SavannaMod;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * How a hunter holds its prey, read once from its holds file {@code assets/antcolonies/holds/<animal>.json}, written by
 * the tool that worked the holds out offline (the spider's by {@code tools/spider_cricket_duet.py game}, the giant water
 * bug's by {@code tools/water_bug_holds.py write}), never by hand. Read on both sides from the mod's own jar: the
 * renderers draw the held prey from it, the water bug's mind reads which prey fit its claws ({@link Hold#length},
 * {@link Book#longest}).
 * <p>
 * Every point and turn is turned here from the file's geo frame (x to the animal's left) into GeckoLib's (x the other
 * way), where the renderers use them.
 */
public final class Holds {
    /**
     * One prey's hold in the hold bone's frame (GeckoLib's, model px at size 1): its grip point (prey px) at the hunter's
     * tips, turned by {@code turn}; and its drawn size: blocks a model px at size 1 and its length drawn at size 1 (both 0
     * when the file does not say).
     */
    public record Hold(Vector3f tips, Quaternionf turn, Vector3f grip, float bpx, float length) {
    }

    /**
     * A hunter's holds: the bone they are in, each prey's by its model's name, a point for a carried ball (the spider's
     * soil; null: none) and the longest prey it takes (blocks drawn; 0 when the file does not say).
     */
    public record Book(String bone, Map<String, Hold> prey, @Nullable Vector3f ball, float longest) {
        @Nullable
        public Hold get(String kind) {
            return prey.get(kind);
        }
    }

    private static final Map<String, Book> READ = new ConcurrentHashMap<>();

    private Holds() {
    }

    /** A hunter's holds (read once; an empty book, logged, when its file is missing or unreadable). */
    public static Book of(String animal) {
        return READ.computeIfAbsent(animal, Holds::read);
    }

    private static Book read(String animal) {
        String path = "/assets/" + SavannaMod.MODID + "/holds/" + animal + ".json";
        Map<String, Hold> out = new HashMap<>();
        String bone = "body";
        Vector3f ball = null;
        float longest = 0.0F;
        try (InputStream in = Holds.class.getResourceAsStream(path)) {
            if (in == null) {
                SavannaMod.LOGGER.warn("[holds] no holds file {}: its prey held nowhere", path);
                return new Book(bone, Map.of(), null, 0.0F);
            }
            JsonObject json = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            bone = json.get("bone").getAsString();
            if (json.has("longest")) {
                longest = json.get("longest").getAsFloat();
            }
            JsonObject prey = json.getAsJsonObject("prey");
            for (String kind : prey.keySet()) {
                JsonObject h = prey.getAsJsonObject(kind);
                float[] tips = floats(h.getAsJsonArray("tips")), grip = floats(h.getAsJsonArray("grip"));
                JsonArray rows = h.getAsJsonArray("turn");
                float[][] t = new float[3][];
                for (int r = 0; r < 3; r++) {
                    t[r] = floats(rows.get(r).getAsJsonArray());
                }
                // into GeckoLib's frame (x the other way): a point's x negated, a turn's x row and column negated
                float[][] g = new float[3][3];
                for (int r = 0; r < 3; r++) {
                    for (int c = 0; c < 3; c++) {
                        g[r][c] = (r == 0) != (c == 0) ? -t[r][c] : t[r][c];
                    }
                }
                Matrix3f m = new Matrix3f(g[0][0], g[1][0], g[2][0], g[0][1], g[1][1], g[2][1], g[0][2], g[1][2], g[2][2]);
                out.put(kind, new Hold(new Vector3f(-tips[0], tips[1], tips[2]), new Quaternionf().setFromNormalized(m),
                        new Vector3f(-grip[0], grip[1], grip[2]), h.has("bpx") ? h.get("bpx").getAsFloat() : 0.0F,
                        h.has("length") ? h.get("length").getAsFloat() : 0.0F));
            }
            if (json.has("ball")) {
                float[] b = floats(json.getAsJsonObject("ball").getAsJsonArray("at"));
                ball = new Vector3f(-b[0], b[1], b[2]);
            }
        } catch (Exception e) {
            SavannaMod.LOGGER.error("[holds] holds file {} unreadable", path, e);
            return new Book(bone, Map.of(), null, 0.0F);
        }
        return new Book(bone, Map.copyOf(out), ball, longest);
    }

    private static float[] floats(JsonArray a) {
        float[] out = new float[a.size()];
        for (int i = 0; i < out.length; i++) {
            out[i] = a.get(i).getAsFloat();
        }
        return out;
    }
}

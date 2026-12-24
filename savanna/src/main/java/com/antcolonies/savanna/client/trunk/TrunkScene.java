package com.antcolonies.savanna.client.trunk;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

/**
 * One thing a trunk does, as {@code tools/water_spray.py bake} wrote it: where its tip goes and when, how its skin bulges with
 * the water in it, and how hard it blows. Made for the bull; {@link TrunkPlay} fits it to each elephant's own body.
 */
final class TrunkScene {
    /** The columns of a key: the tip's place, its curl (degrees), its lean, the way out of the face, how long, how slack, whether the scene holds the trunk, on the head or in the world, at the water, which of its marks (from 1; 0: none) the place is counted from. */
    static final int TIME = 0, PLACE = 1, CURL = 4, SIDE = 5, LEAVE = 6, STRETCH = 9, BELLY = 10, HOLD = 11, ON_HEAD = 12, AT_WATER = 13, MARK = 14;

    double length, speed, tight;
    /** Where on the head the water goes in, or none. */
    double[] mouth;
    double[][] keys, swell;
    /** The live places its tip goes to, by name ({@link TrunkMarks}). */
    String[] marks;
    double[] hard;
    /** What it blows: "mud", or none for water; and where the lip is on the head (none: this scene does not show it). */
    String stuff;
    double[] lip;
    /** When its lip is at the water; from when to when its trunk floats on it, sucks at it, carries mud; when its chin drips: from, to, drops a second. */
    double[][] laps, drips, carries;
    double[] floats, sucks;

    /** Whether a moment is in one of these spans. */
    static boolean in(double[][] spans, double t) {
        return spans != null && java.util.Arrays.stream(spans).anyMatch(s -> t > s[0] && t < s[1]);
    }

    static final Map<String, TrunkScene> ALL = read();

    private static Map<String, TrunkScene> read() {
        String path = "/assets/antcolonies/trunk/african_elephant.json";
        try (InputStream in = TrunkScene.class.getResourceAsStream(path)) {
            return new Gson().fromJson(new InputStreamReader(in, StandardCharsets.UTF_8), new TypeToken<Map<String, TrunkScene>>() { }.getType());
        } catch (IOException e) {
            throw new IllegalStateException("cannot read " + path, e);
        }
    }

    /** How hard it blows (0 to 1; under 0.1 it only drips). */
    double hard(double t) {
        return between(t, hard);
    }

    double swell(double t, int bone) {
        double at = Math.max(0, Math.min(swell.length - 1.001, t * 20));
        int i = (int) at;
        return swell[i][bone] + (swell[i + 1][bone] - swell[i][bone]) * (at - i);
    }

    private static double between(double t, double[] of) {
        double at = Math.max(0, Math.min(of.length - 1.001, t * 20));
        int i = (int) at;
        return of[i] + (of[i + 1] - of[i]) * (at - i);
    }

    /** Whether the tip rests in the water (between its first and last key there that touch it). */
    boolean sucks(double t) {
        if (sucks != null) {
            return t > sucks[0] && t < sucks[1];
        }
        double from = -1, to = -1;
        for (double[] k : keys) {
            if (k[AT_WATER] > 0 && k[PLACE + 1] < 1.5) {
                from = from < 0 ? k[TIME] : from;
                to = k[TIME];
            }
        }
        return from >= 0 && t >= from && t <= to;
    }
}

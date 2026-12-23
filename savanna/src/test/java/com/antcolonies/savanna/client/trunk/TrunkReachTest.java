package com.antcolonies.savanna.client.trunk;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/** The elephant's trunk in the game bends as it does in the films: 36 reaches by {@code tools/water_spray.py bake}, on the bull, the cow and the tusker. */
class TrunkReachTest {
    @Test
    void itBendsAsInTheFilms() throws Exception {
        Gson gson = new Gson();
        Map<String, TrunkReach> trunks = new HashMap<>();
        for (JsonElement one : json("/trunk_reach.json").getAsJsonArray()) {
            JsonObject o = one.getAsJsonObject();
            String form = o.get("form").getAsString();
            if (!trunks.containsKey(form)) {
                trunks.put(form, new TrunkReach(pivots(form)));
            }
            TrunkReach trunk = trunks.get(form);
            JsonArray ask = o.getAsJsonArray("ask");
            double[] pose = trunk.reach(gson.fromJson(ask.get(0), double[].class), gson.fromJson(ask.get(1), double[].class), gson.fromJson(ask.get(2), double[].class),
                    ask.get(3).getAsDouble(), ask.get(4).getAsDouble());
            double[] tip = trunk.tip(pose)[0], filmTip = gson.fromJson(o.get("tip"), double[].class), film = gson.fromJson(o.get("pose"), double[].class);
            for (int i = 0; i < 3; i++) {
                assertEquals(filmTip[i], tip[i], 0.05, form + ": its tip is elsewhere, asked " + ask);
            }
            for (int i = 0; i < pose.length; i++) {
                assertEquals(0, Math.IEEEremainder(film[i] - pose[i], 360), 0.05, form + ": number " + i + " of its pose, asked " + ask);
            }
        }
        assertTrue(TrunkScene.ALL.keySet().containsAll(java.util.List.of("drink", "shower")));
    }

    private static double[][] pivots(String form) throws Exception {
        double[][] out = new double[7][];
        for (JsonElement b : json("/assets/antcolonies/geo/entity/" + form + ".geo.json").getAsJsonObject().getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones")) {
            String name = b.getAsJsonObject().get("name").getAsString();
            if (name.matches("trunk_[1-7]")) {
                out[name.charAt(6) - '1'] = new Gson().fromJson(b.getAsJsonObject().get("pivot"), double[].class);
            }
        }
        return out;
    }

    private static JsonElement json(String path) throws Exception {
        try (InputStreamReader in = new InputStreamReader(TrunkReachTest.class.getResourceAsStream(path), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(in);
        }
    }
}

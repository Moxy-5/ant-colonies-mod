package com.antcolonies.savanna.block;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.antcolonies.savanna.block.bush.BushHides;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * The bushes' roosts for crickets ({@code block/bush/BushHides}), chosen offline by {@code tools/bush_roosts.js} against each
 * bush's real leaves and written to {@code data/antcolonies/<bush>/roosts.json}: every grown bush form with climbing lines
 * has {@link BushHides#PLACES} of them, each on its line where the tool found it (so a bush remade by its maker with new
 * lines fails here until the tool is run again), at least up off the ground and a cricket's length apart.
 */
class BushRoostsTest {
    private static final String DATA = "/data/antcolonies/";

    private static JsonObject json(String path) throws Exception {
        try (InputStream in = BushRoostsTest.class.getResourceAsStream(path)) {
            assertNotNull(in, "no file " + path);
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    private static double[] point(JsonElement e) {
        JsonArray a = e.getAsJsonArray();
        return new double[] {a.get(0).getAsDouble(), a.get(1).getAsDouble(), a.get(2).getAsDouble()};
    }

    @Test
    void everyGrownBushHasItsRoostsOnItsLines() throws Exception {
        Path dir = Path.of(BushRoostsTest.class.getResource(DATA).toURI());
        int checked = 0;
        List<Path> folders = new ArrayList<>();
        try (var list = Files.list(dir)) {
            list.filter(Files::isDirectory).sorted().forEach(folders::add);
        }
        for (Path folder : folders) {
            String bush = folder.getFileName().toString();
            for (int form = 0; Files.exists(folder.resolve("grown_" + form + ".json")); form++) {
                JsonObject shape = json(DATA + bush + "/grown_" + form + ".json");
                if (!shape.has("climbs") || shape.getAsJsonArray("climbs").isEmpty()) {
                    continue;
                }
                String where = bush + " grown_" + form + " (run node tools/bush_roosts.js --write)";
                assertTrue(Files.exists(folder.resolve("roosts.json")), "no roosts for " + where);
                JsonObject all = json(DATA + bush + "/roosts.json");
                assertTrue(all.has("grown_" + form), "no roosts for " + where);
                JsonArray roosts = all.getAsJsonArray("grown_" + form), lines = shape.getAsJsonArray("climbs");
                assertEquals(BushHides.PLACES, roosts.size(), "not " + BushHides.PLACES + " roosts in " + where);
                List<double[]> ats = new ArrayList<>();
                for (JsonElement e : roosts) {
                    JsonObject r = e.getAsJsonObject();
                    int line = r.get("line").getAsInt(), point = r.get("point").getAsInt();
                    double frac = r.get("frac").getAsDouble();
                    assertTrue(line < lines.size(), "a roost on a line " + where + " no longer has");
                    JsonArray pts = lines.get(line).getAsJsonArray();
                    assertTrue(point >= 1 && frac >= 0.0 && frac < 1.0 && point + (frac > 0.0 ? 1 : 0) < pts.size(),
                            "a roost off the end of its line in " + where);
                    double[] a = point(pts.get(point)), b = frac > 0.0 ? point(pts.get(point + 1)) : a, at = point(r.get("at"));
                    for (int k = 0; k < 3; k++) {
                        assertEquals(a[k] + (b[k] - a[k]) * frac, at[k], 0.01, "a roost no longer on its line in " + where);
                    }
                    assertTrue(at[1] >= 6.0 - 0.01, "a roost not up off the ground in " + where);
                    for (double[] o : ats) {
                        assertTrue(Math.hypot(Math.hypot(at[0] - o[0], at[1] - o[1]), at[2] - o[2]) >= 5.0 - 0.01,
                                "two roosts nearer than a cricket's length in " + where);
                    }
                    ats.add(at);
                }
                checked++;
            }
        }
        assertTrue(checked >= 15, "only " + checked + " grown bush forms with roosts (five bushes, three forms each)");
    }
}

package com.antcolonies.savanna.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.antcolonies.client.BoneMesh;
import com.antcolonies.savanna.driver.hunt.PreyBug;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.loading.json.raw.Model;
import software.bernie.geckolib.loading.json.typeadapter.KeyFramesAdapter;
import software.bernie.geckolib.loading.object.BakedModelFactory;
import software.bernie.geckolib.loading.object.GeometryTree;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Every part of every bug, as the game draws it in an ant's jaws: where she has it is its end, and all of it is ahead of her. The faces go to
 * {@code savanna/build/bug_parts.txt}, to look at.
 */
class PartLookTest {
    private static final double PX = 1.0 / 16.0;

    static BakedGeoModel model(String name) throws Exception {
        try (var in = PartLookTest.class.getResourceAsStream("/assets/antcolonies/geo/entity/" + name + ".geo.json")) {
            Model raw = KeyFramesAdapter.GEO_GSON.fromJson(JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)), Model.class);
            return BakedModelFactory.getForNamespace("antcolonies").constructGeoModel(GeometryTree.fromModel(raw));
        }
    }

    @Test
    void everyPartIsHeldByItsEnd() throws Exception {
        List<String> out = new ArrayList<>(), wrong = new ArrayList<>();
        for (PreyBug bug : PreyBug.values()) {
            if (bug == PreyBug.RHINOCEROS_BEETLE) {
                continue;                                // (never cut up: it wins)
            }
            BakedGeoModel model = model("remains_" + bug.look);
            assertEquals(bug.legs.size(), bug.parts().stream().filter(part -> part.leg() >= 0).count(), bug + ": a leg is no part");
            for (PreyBug.Part part : bug.parts()) {
                float[] f = PartLook.made(model, bug, part).faces();
                assertTrue(f.length > 0, bug + " " + part.id() + " is not drawn");
                double front = Double.MAX_VALUE, back = -Double.MAX_VALUE, side = 0.0;
                for (int i = 0; i < f.length; i += BoneMesh.FACE) {
                    StringBuilder line = new StringBuilder(bug.look + " " + part.id());
                    for (int v = i + 4; v < i + BoneMesh.FACE; v += 5) {
                        front = Math.min(front, f[v + 2]);
                        back = Math.max(back, f[v + 2]);
                        side = Math.max(side, Math.abs(f[v]));
                        line.append(' ').append(f[v]).append(' ').append(f[v + 1]).append(' ').append(f[v + 2]);
                    }
                    out.add(line.toString());
                }
                // (a head's feelers trail back over her)
                boolean leg = part.leg() >= 0;
                if (!part.id().equals("piece_head") && -front < back * 2.0 || leg && (back > 0.6 * PX || side > Math.max(1.5 * PX, -0.12 * front))) {
                    wrong.add(bug + " " + part.id() + " lies from " + front / PX + " to " + back / PX + " px ahead, " + side / PX + " px to the side");
                }
            }
        }
        Files.createDirectories(Path.of("build")); // (in a new copy of the project it is not there yet)
        Files.write(Path.of("build/bug_parts.txt"), out);
        assertTrue(wrong.isEmpty(), String.join("\n", wrong));
    }
}

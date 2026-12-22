package com.antcolonies.savanna.animal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.google.gson.JsonParser;

import org.junit.jupiter.api.Test;

/** Neon's bodies' files fit each other: every piece's bones are in its model, and eaten bite by bite each is bared to the last piece. */
class CarcassPiecesTest {
    private static final List<String> ANIMALS = List.of("buffalo", "buffalo_calf", "impala", "impala_female", "impala_fawn", "warthog", "warthog_sow",
            "warthog_piglet", "gemsbok", "gemsbok_female", "gemsbok_baby");

    @Test
    void everyBodyIsEatenToTheLastPiece() {
        for (String animal : ANIMALS) {
            CarcassPieces meaty = CarcassPieces.of("remains_" + animal + "_meaty");
            int eaten = 0;
            for (int i = 1; i <= meaty.meatPieces(); i++) {
                eaten = meaty.eat(eaten, p -> -p.bit());          // the last bits first: the outer pieces still go before the inner
                assertEquals(i, meaty.meatGone(eaten), animal);
            }
            assertEquals(eaten, meaty.eat(eaten, p -> 0.0), animal);
            assertTrue(meaty.pieces().stream().allMatch(p -> p.bit() < RemainsEntity.BONES_BIT), animal);
            for (String part : List.of("_meaty", "_bones")) {
                Set<String> bones = bones("remains_" + animal + part);
                CarcassPieces.of("remains_" + animal + part).pieces()
                        .forEach(p -> assertTrue(bones.containsAll(p.bones()), animal + part + " has no " + p.bones()));
            }
        }
    }

    private static Set<String> bones(String model) {
        Set<String> names = new HashSet<>();
        var in = CarcassPiecesTest.class.getResourceAsStream("/assets/antcolonies/geo/entity/" + model + ".geo.json");
        JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonArray("minecraft:geometry").get(0)
                .getAsJsonObject().getAsJsonArray("bones").forEach(b -> names.add(b.getAsJsonObject().get("name").getAsString()));
        return names;
    }
}

package com.antcolonies.savanna.worldgen.kopje;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.junit.jupiter.api.Test;

/**
 * Verifies {@link KopjeCavernShape} matches {@code tools/kopje_caverns_shape.js} bit-for-bit across all
 * 12 golden FNV-1a parity samples in {@code data/antcolonies/rocky_steppe/kopje_caverns_layouts.json},
 * and confirms 30 generated cavern networks are 100% walkable with open skylights and solid mural backing.
 */
class KopjeCavernShapeTest {
    @Test
    void matchesJsGeneratorGoldenFingerprintsBitForBit() throws Exception {
        InputStream stream = getClass().getResourceAsStream("/data/antcolonies/rocky_steppe/kopje_caverns_layouts.json");
        assertNotNull(stream, "Missing kopje_caverns_layouts.json on test classpath");
        int checked = 0;
        try (var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
            for (JsonElement el : root.getAsJsonArray("golden_samples")) {
                JsonObject sample = el.getAsJsonObject();
                KopjeCavernShape.Archetype arch = KopjeCavernShape.Archetype.valueOf(sample.get("archetype").getAsString());
                int seed = sample.get("seed").getAsInt();
                KopjeCavernShape cavern = KopjeCavernShape.generate(arch, seed);
                String label = arch + " seed=" + seed;
                assertEquals(sample.get("rooms").getAsInt(), cavern.rooms.size(), label + " rooms");
                assertEquals(sample.get("skylights").getAsInt(), cavern.skylights.size(), label + " skylights");
                assertEquals(sample.get("salt_pillars").getAsInt(), cavern.saltPillars.size(), label + " salt_pillars");
                assertEquals(sample.get("murals").getAsInt(), cavern.murals.size(), label + " murals");
                assertEquals(sample.get("walkable_tiles").getAsInt(), cavern.reachableTiles, label + " walkable_tiles");
                assertEquals(sample.get("grid_fnv1a").getAsString(), cavern.gridFnv1a(), label + " grid_fnv1a");
                checked++;
            }
        }
        assertEquals(12, checked);
    }

    @Test
    void thirtyGeneratedCavernsAreWalkableWithOpenSkylightsAndSolidMurals() {
        int total = 0;
        for (KopjeCavernShape.Archetype arch : KopjeCavernShape.Archetype.values()) {
            for (int s = 1; s <= 10; s++) {
                int seed = s * 137 + arch.ordinal() * 997;
                KopjeCavernShape c = KopjeCavernShape.generate(arch, seed);
                String label = arch + " seed=" + seed;
                assertTrue(c.walkable(), label + ": reached " + c.roomsReached + "/" + c.rooms.size());
                assertTrue(c.saltPillars.size() >= 2, label + ": expected >= 2 salt pillars");
                for (KopjeCavernShape.Skylight sk : c.skylights) {
                    int sx = (int) Math.floor(sk.cx() + 0.5);
                    int sz = (int) Math.floor(sk.cz() + 0.5);
                    for (int y = sk.floorY() + 1; y < KopjeCavernShape.SY; y++) {
                        assertEquals(KopjeCavernShape.AIR, c.at(sx, y, sz), label + ": blocked skylight at y=" + y);
                    }
                }
                for (KopjeCavernShape.Mural m : c.murals) {
                    assertTrue(KopjeCavernShape.isSolidBlock(c.at(m.x(), m.y(), m.z() - 1)), label + ": floating mural");
                }
                total++;
            }
        }
        assertEquals(30, total);
    }
}

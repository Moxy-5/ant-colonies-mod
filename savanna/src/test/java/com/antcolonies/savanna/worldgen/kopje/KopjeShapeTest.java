package com.antcolonies.savanna.worldgen.kopje;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.zip.GZIPInputStream;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.junit.jupiter.api.Test;

/** The kopjes ({@link KopjeShape}) held to Neon's approved page block for block ({@code kopje_shapes_page.json.gz}, written by {@code node tools/kopje_golden.js}). */
class KopjeShapeTest {
    @Test
    void thePagesKopjesBlockForBlock() throws Exception {
        int kopjes = 0;
        try (var in = new InputStreamReader(new GZIPInputStream(getClass().getResourceAsStream("/kopje_shapes_page.json.gz")), StandardCharsets.UTF_8)) {
            for (JsonElement e : JsonParser.parseReader(in).getAsJsonArray()) {
                JsonObject page = e.getAsJsonObject();
                int seed = page.get("seed").getAsInt();
                KopjeShape here = KopjeShape.of(KopjeShape.Kind.valueOf(page.get("kind").getAsString()), seed);
                String which = here.kind + " of seed " + seed;
                assertEquals(page.get("rx").getAsInt(), here.rx, which);
                assertEquals(page.get("rz").getAsInt(), here.rz, which);
                assertEquals(page.get("tall").getAsInt(), here.tall, which);
                same(page.get("shape").getAsString(), here.shape, here, which + ": its shape");
                same(page.get("facing").getAsString(), here.facing, here, which + ": its stairs");
                same(page.get("rock").getAsString(), here.rock, here, which + ": its rock");
                kopjes++;
            }
        }
        assertEquals(5 * KopjeShape.Kind.values().length, kopjes);
    }

    private static void same(String page, byte[] here, KopjeShape k, String what) {
        assertEquals(page.length(), here.length, what);
        for (int i = 0; i < here.length; i++) {
            if (page.charAt(i) - 'A' != here[i]) {
                assertEquals(page.charAt(i) - 'A', here[i], what + " at " + (i % k.wide - k.rx) + ", " + i / (k.wide * k.deep) + ", " + (i / k.wide % k.deep - k.rz));
            }
        }
    }
}

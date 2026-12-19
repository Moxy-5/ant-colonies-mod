package com.antcolonies.savanna.worldgen;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.junit.jupiter.api.Test;

/** The highland's caves ({@link HighlandCaves}) held to the page's rule ({@code node tools/drylands/highland/golden.js}), block by block. */
class HighlandCavesTest {
    /** How much of the golden land is looked at: its edges are the page's own. */
    private static final int SIDE = 2560, EDGE = 48;
    private static final HighlandCaves.Around NOTHING = (x, z) -> (px, pz) -> false;

    private static HighlandCaves caves() {
        HighlandRivers.Land land = new HighlandRiversTest.Made();
        return new HighlandCaves(new HighlandRivers(land), land);
    }

    private static List<HighlandCaves.Cave> all(HighlandCaves caves) {
        List<HighlandCaves.Cave> out = new ArrayList<>();
        for (int a = 0; a < SIDE / 640; a++) {
            for (int b = 0; b < SIDE / 640; b++) {
                HighlandCaves.Cave big = caves.big(a * 640 + 5, b * 640 + 5, NOTHING);
                if (big != null) {
                    out.add(big);
                }
            }
        }
        for (int cx = 0; cx < SIDE / 16; cx++) {
            for (int cz = 0; cz < SIDE / 16; cz++) {
                out.addAll(caves.hollows(cx, cz, NOTHING));
            }
        }
        return out;
    }

    private static boolean inside(int x, int z) {
        return x >= EDGE && z >= EDGE && x < SIDE - EDGE && z < SIDE - EDGE;
    }

    @Test
    void thePagesCaves() throws Exception {
        JsonObject page;
        try (var in = new InputStreamReader(new GZIPInputStream(HighlandCavesTest.class.getResourceAsStream("/highland_caves_page.json.gz")), StandardCharsets.UTF_8)) {
            page = JsonParser.parseReader(in).getAsJsonObject();
        }
        List<HighlandCaves.Cave> all = all(caves());
        List<String> mine = new ArrayList<>(), theirs = new ArrayList<>();
        for (HighlandCaves.Cave c : all) {
            if (c.kind() == HighlandCaves.Kind.BIG) {
                mine.add(c.x() + " " + c.z() + " " + (c.floor() - 1) + " door " + c.door().x() + " " + c.door().z() + " rooms " + c.rooms().size() + " out " + (c.exit() != null) + " spring " + (c.out() != null));
            }
        }
        for (var e : page.getAsJsonArray("big")) {
            JsonObject b = e.getAsJsonObject();
            JsonArray door = b.getAsJsonArray("door");
            theirs.add(b.get("x").getAsInt() + " " + b.get("z").getAsInt() + " " + b.get("floor").getAsInt() + " door " + door.get(0).getAsInt() + " " + door.get(1).getAsInt() + " rooms " + b.get("rooms").getAsInt()
                    + " out " + !b.get("exit").isJsonNull() + " spring " + (b.get("spring").getAsInt() != 0));
        }
        assertEquals(theirs, mine);
        Map<Long, byte[]> cut = new HashMap<>();
        for (HighlandCaves.Cave c : all) {
            int[] r = c.runs();
            for (int i = 0; i < r.length; i += HighlandCaves.EACH) {
                int what = r[i + 4] == HighlandCaves.OPEN ? HighlandCaves.AIR : r[i + 4];
                for (int y = r[i + 2]; what <= HighlandCaves.FALL && y <= r[i + 3]; y++) {
                    byte[] column = cut.computeIfAbsent((long) r[i] << 32 | r[i + 1] & 0xFFFFFFFFL, k -> new byte[112]);
                    column[y - 21] = (byte) Math.max(column[y - 21], what);
                }
            }
        }
        int blocks = 0, off = 0;
        for (var e : page.getAsJsonArray("columns")) {
            JsonArray c = e.getAsJsonArray();
            int x = c.get(0).getAsInt(), z = c.get(1).getAsInt();
            String cells = c.get(2).getAsString();
            byte[] column = cut.remove((long) x << 32 | z & 0xFFFFFFFFL);
            for (int y = 0; y < cells.length() && inside(x, z); y++) {
                int there = cells.charAt(y) - '0', here = column == null ? 0 : column[y];
                blocks += there != 0 ? 1 : 0;
                off += there != here ? 1 : 0;
            }
        }
        for (var e : cut.entrySet()) { // what the page has not
            for (byte b : e.getValue()) {
                off += b != 0 && inside((int) (e.getKey() >> 32), e.getKey().intValue()) ? 1 : 0;
            }
        }
        assertTrue(blocks > 40000, blocks + " blocks cut");
        assertTrue(off <= blocks / 500, off + " of " + blocks + " blocks are not the page's");
    }

    /** Every cave comes out the same whichever chunk asks first. */
    @Test
    void theSameFromAnyChunk() {
        HighlandCaves whole = caves(), other = caves();
        List<HighlandCaves.Cave> first = all(whole);
        int hollows = 0;
        for (int i = first.size() - 1; i >= 0; i -= 7) {
            HighlandCaves.Cave c = first.get(i);
            HighlandCaves.Cave again = c.kind() == HighlandCaves.Kind.BIG ? other.big(c.x(), c.z(), NOTHING)
                    : other.hollows(c.x() >> 4, c.z() >> 4, NOTHING).stream().filter(o -> o.x() == c.x() && o.z() == c.z() && o.kind() == c.kind()).findFirst().orElseThrow();
            assertArrayEquals(c.runs(), again.runs(), c.kind() + " at " + c.x() + ", " + c.z());
            hollows++;
        }
        assertTrue(hollows > 10, hollows + " looked at");
    }
}

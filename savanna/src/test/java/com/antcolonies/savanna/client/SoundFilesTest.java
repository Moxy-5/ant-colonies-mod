package com.antcolonies.savanna.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * The mod's sounds are all there: each one signed up in {@code SavannaSounds} has its entry in {@code sounds.json}, each entry its files and its subtitle's words, each file one channel
 * (Minecraft plays a sound of two at full strength everywhere, never from a place) but the wind and a near fall all round the player ({@link #AROUND}), which is two, and each recording of the red thornveld and the falls its recorder's name in {@code credits.txt}.
 */
class SoundFilesTest {
    /** The sounds heard all round, the same in neither ear: two channels each. */
    private static final Set<String> AROUND = Set.of("wind_air.ogg", "wind_leaves.ogg", "falls_near.ogg");

    private static Path savanna() {
        Path root = Path.of("").toAbsolutePath();
        while (!Files.exists(root.resolve("settings.gradle"))) {
            root = root.getParent();
        }
        return root.resolve("savanna/src/main");
    }

    @Test
    void everySoundIsThereAndComesFromItsPlace() throws IOException {
        Path assets = savanna().resolve("resources/assets/antcolonies");
        JsonObject sounds = JsonParser.parseString(Files.readString(assets.resolve("sounds.json"))).getAsJsonObject(), words = JsonParser.parseString(Files.readString(assets.resolve("lang/en_us.json"))).getAsJsonObject();
        Matcher signed = Pattern.compile("(?:register|own)\\(\"([a-z_]+)\"").matcher(Files.readString(savanna().resolve("java/com/antcolonies/savanna/registry/SavannaSounds.java")));
        int events = 0;
        while (signed.find()) {
            events++;
            assertTrue(sounds.has(signed.group(1)), signed.group(1) + " has no entry in sounds.json");
        }
        assertEquals(sounds.size(), events, "sounds.json and SavannaSounds do not name the same sounds");
        Set<String> used = new HashSet<>();
        for (Map.Entry<String, JsonElement> sound : sounds.entrySet()) {
            String said = sound.getValue().getAsJsonObject().get("subtitle").getAsString();
            assertTrue(said.startsWith("subtitles.block.generic.") || words.has(said), said + " has no words");
            for (JsonElement one : sound.getValue().getAsJsonObject().getAsJsonArray("sounds")) {
                String name = (one.isJsonObject() ? one.getAsJsonObject().get("name") : one).getAsString();
                if (!name.startsWith("antcolonies:")) {
                    continue; // (Minecraft's own)
                }
                Path file = assets.resolve("sounds/" + name.substring("antcolonies:".length()) + ".ogg");
                assertTrue(Files.exists(file), file + " is not there");
                used.add(file.getFileName().toString());
                byte[] ogg = Files.readAllBytes(file);
                int head = new String(ogg, 0, 200, StandardCharsets.ISO_8859_1).indexOf("\u0001vorbis");
                assertTrue(head > 0, file + " is no Ogg Vorbis");
                assertEquals(AROUND.contains(file.getFileName().toString()) ? 2 : 1, ogg[head + 11], file + "'s channels");
            }
        }
        for (Map.Entry<String, Integer> folder : Map.of("thornveld", 8, "falls", 2).entrySet()) { // (its tool, and how many recordings that reads)
            Path here = assets.resolve("sounds/ambient/" + folder.getKey());
            try (Stream<Path> files = Files.list(here)) {
                files.map(f -> f.getFileName().toString()).forEach(f -> {
                    assertEquals(f.toLowerCase(Locale.ROOT), f, "Minecraft takes no capitals");
                    assertTrue(f.equals("credits.txt") || used.contains(f), f + " is played by nothing");
                });
            }
            Matcher who = Pattern.compile("\"(?:fs|in)_[^\"]+\", [\\w.]+ \\+ \"[^\"]+\", \"[^\"]+\", \"([^\"]+)\"")
                    .matcher(Files.readString(savanna().getParent().getParent().getParent().resolve("tools/" + folder.getKey() + "_sounds.py")));
            String credits = Files.readString(here.resolve("credits.txt"));
            int recordings = 0;
            while (who.find()) {
                recordings++;
                assertTrue(credits.contains("Recorded by " + who.group(1) + "."), who.group(1) + " is not thanked");
            }
            assertEquals(folder.getValue(), recordings, "recordings read from the tool of the " + folder.getKey());
        }
    }
}

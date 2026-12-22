package com.antcolonies.savanna.client;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

/**
 * Every item the savanna mod signs up by name ({@code ITEMS.register("name", ...)} in its registry classes) has its item
 * model ({@code assets/antcolonies/models/item/<name>.json}); without one the game draws it as the purple and black
 * missing-texture box (the warthog's spawn egg, 2026-12-03). Read from the source, as the game tests never draw items.
 */
class ItemModelsTest {
    private static final Pattern REGISTERED = Pattern.compile("ITEMS\\.register\\(\\s*\"([a-z0-9_]+)\"");

    /** The project's folder: the one holding both mods (the tests run in build/minecraft-junit). */
    private static Path project() {
        for (Path at = Path.of("").toAbsolutePath(); at != null; at = at.getParent()) {
            if (Files.isDirectory(at.resolve("savanna/src/main/java")) && Files.isDirectory(at.resolve("framework/src/main/java"))) {
                return at;
            }
        }
        throw new AssertionError("no project folder above " + Path.of("").toAbsolutePath());
    }

    @Test
    void everyNamedItemHasItsModel() throws Exception {
        Path savanna = project().resolve("savanna/src/main");
        Path registry = savanna.resolve("java/com/antcolonies/savanna/registry");
        Path models = savanna.resolve("resources/assets/antcolonies/models/item");
        List<String> named = new ArrayList<>(), missing = new ArrayList<>();
        try (Stream<Path> files = Files.list(registry)) {
            for (Path file : files.filter(f -> f.toString().endsWith(".java")).toList()) {
                Matcher m = REGISTERED.matcher(Files.readString(file, StandardCharsets.UTF_8));
                while (m.find()) {
                    named.add(m.group(1));
                    if (!Files.exists(models.resolve(m.group(1) + ".json"))) {
                        missing.add(m.group(1));
                    }
                }
            }
        }
        assertTrue(named.size() > 20, "found only " + named.size() + " items: is the registry folder moved?");
        assertTrue(missing.isEmpty(), "items with no item model (drawn as the missing-texture box): " + missing);
    }
}

package com.antcolonies.savanna;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

/**
 * A world that was closed is let go of (review R2-22, then BUGS 658, the same fault again in three newer classes): a list of animals kept for each world holds that
 * world in memory for as long as the game runs, a {@code WeakHashMap} or not, as each animal knows its world. So every class with such a list empties it when the server stops.
 */
class ClosedWorldsTest {
    private static final Pattern KEPT = Pattern.compile("static final (?:java\\.util\\.)?Map<(?:[\\w.]+\\.)?(?:Server)?Level, (.+)> \\w+ =");

    @Test
    void everyListKeptByWorldIsEmptiedWhenTheServerStops() throws IOException {
        Path root = Path.of("").toAbsolutePath();
        while (!Files.isDirectory(root.resolve("framework"))) {
            root = root.getParent();
        }
        int found = 0;
        for (String[] mod : new String[][] {{"framework/src/main/java/com/antcolonies", "ModEvents.java"}, {"savanna/src/main/java/com/antcolonies/savanna", "SavannaEvents.java"}}) {
            Path code = root.resolve(mod[0]);
            String events = Files.readString(code.resolve(mod[1])), stopped = events.substring(events.indexOf("void onServerStopped("));
            stopped = stopped.substring(0, stopped.indexOf("\n    }"));
            List<Path> files;
            try (Stream<Path> all = Files.walk(code)) {
                files = all.filter(f -> f.toString().endsWith(".java") && !f.startsWith(code.resolve("client"))).toList();
            }
            for (Path file : files) {
                Matcher kept = KEPT.matcher(Files.readString(file));
                while (kept.find()) {
                    found++;
                    String name = file.getFileName().toString().replace(".java", "");
                    assertTrue(stopped.contains("." + name + ".clear()"), name + " keeps \"" + kept.group(1) + "\" for each world and " + mod[1] + " does not empty it in onServerStopped");
                }
            }
        }
        assertTrue(found >= 8, "only " + found + " such lists found: the check no longer sees them");
    }
}

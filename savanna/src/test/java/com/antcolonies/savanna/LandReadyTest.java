package com.antcolonies.savanna;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

/**
 * Game code asks {@code colony/LandReady} whether land is made, never Minecraft's own check (savanna loading round 2, step
 * L4, then the same fault again in 45 newer classes, 2026-12-18): {@code isLoaded}, {@code hasChunkAt}, {@code hasChunk}
 * and {@code hasChunksAt} say yes for a chunk that is only wanted, and the read that follows freezes the server until that
 * chunk is made (the user's log: 3 s stocking cicadas, 1.2 s stocking tumbleweeds, 0.8 s a lion choosing where to lie),
 * which also holds back every chunk on its way to the player.
 */
class LandReadyTest {
    private static final Pattern MINECRAFTS = Pattern.compile("\\.(isLoaded|hasChunkAt|hasChunk|hasChunksAt)\\(");

    @Test
    void gameCodeAsksLandReadyWhetherLandIsMade() throws IOException {
        Path root = Path.of("").toAbsolutePath();
        while (!Files.isDirectory(root.resolve("framework"))) {
            root = root.getParent();
        }
        List<String> found = new ArrayList<>();
        int read = 0;
        for (String mod : new String[] {"framework/src/main/java", "savanna/src/main/java"}) {
            List<Path> files;
            try (Stream<Path> all = Files.walk(root.resolve(mod))) {
                files = all.filter(f -> f.toString().endsWith(".java") && !f.toString().contains("gametest") && !f.endsWith("LandReady.java")).toList();
            }
            for (Path file : files) {
                read++;
                String[] lines = Files.readString(file).split("\n");
                for (int i = 0; i < lines.length; i++) {
                    if (MINECRAFTS.matcher(lines[i]).find()) {
                        found.add(file.getFileName() + ":" + (i + 1));
                    }
                }
            }
        }
        assertTrue(read > 500, "only " + read + " files read: the check no longer sees the code");
        assertTrue(found.isEmpty(), "Minecraft's own loaded check (it freezes the server on land still being made); ask LandReady.at, chunk, box or round: " + found);
    }
}

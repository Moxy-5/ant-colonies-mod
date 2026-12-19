package com.antcolonies.worldgen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;

import org.junit.jupiter.api.Test;

import net.minecraft.server.level.GenerationChunkHolder;
import net.minecraft.util.StaticCache2D;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatusTasks;
import net.minecraft.world.level.chunk.status.ChunkStep;
import net.minecraft.world.level.chunk.status.WorldGenContext;

/**
 * The one change to Minecraft's own code ({@link SurfaceAside}, switched in by {@code mixin/SurfaceAsideMixin}) still has its
 * place to go: it is put in "if it fits" so that another mod remaking the step does not stop the game, which also means a
 * new Minecraft that renamed the step would drop it without a word and new land would be a third slower again. This fails the
 * build first. (That it runs in the game: the game test {@code newLandsSurfaceIsBuiltOnTheSpareThreads}, {@code worldgen}.)
 */
class SurfaceAsideTest {
    @Test
    void minecraftsSurfaceStepIsWhereTheChangeLooksForIt() throws NoSuchMethodException {
        Method step = ChunkStatusTasks.class.getDeclaredMethod("generateSurface", WorldGenContext.class, ChunkStep.class, StaticCache2D.class, ChunkAccess.class);
        assertTrue(Modifier.isStatic(step.getModifiers()), "generateSurface is no longer static: the change's handler must match it");
        assertEquals(CompletableFuture.class, step.getReturnType(), "generateSurface no longer answers with a future: it cannot be handed to a spare thread this way");
    }

    @Test
    void theChangeIsSignedUpWithTheMod() throws IOException {
        Path root = Path.of("").toAbsolutePath();
        while (!Files.isDirectory(root.resolve("framework"))) {
            root = root.getParent();
        }
        String list = Files.readString(root.resolve("framework/src/main/resources/colonyframework.mixins.json"));
        assertTrue(list.contains("\"SurfaceAsideMixin\"") && list.contains("\"com.antcolonies.mixin\""), "colonyframework.mixins.json does not list SurfaceAsideMixin");
        assertTrue(Files.exists(root.resolve("framework/src/main/java/com/antcolonies/mixin/SurfaceAsideMixin.java")), "SurfaceAsideMixin.java is gone");
        String mod = Files.readString(root.resolve("framework/src/main/templates/META-INF/neoforge.mods.toml"));
        assertTrue(mod.lines().anyMatch(l -> l.strip().equals("[[mixins]]")) && mod.contains("config=\"${framework_mod_id}.mixins.json\""),
                "the framework's neoforge.mods.toml does not name colonyframework.mixins.json: the game would never load the change");
    }
}

package com.antcolonies.savanna.client.driver;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.antcolonies.client.FilmDirector;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.command.DriverAntCommands;
import com.mojang.logging.LogUtils;

import org.slf4j.Logger;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/**
 * Draws the drawn-only driver ants (step 1 of {@code docs/plans/driver-ants.md}, a throwaway test) of every unseen
 * armor stand {@link DriverAntCommands} set down, through Minecraft's own entity drawing.
 *
 * <p>It also measures them: in a film scene whose name starts with {@code driver_} the window is made 1920 by 1080 and
 * the frame limit taken off (so a whole frame lasts as long as the slower of the processor and the graphics card), and the pass's own time goes to
 * {@code run-film/screenshots/driver_carpet.txt} ({@code tools/driver_carpet_scenes.py} makes the scenes and the table).
 */
@EventBusSubscriber(modid = SavannaMod.MODID, value = Dist.CLIENT)
public final class DriverCarpetRenderer {
    private static final Logger LOG = LogUtils.getLogger();
    /** Plain white: the ant's colours are on its corners. */
    private static final RenderType TYPE = RenderType.entityCutoutNoCull(ResourceLocation.withDefaultNamespace("textures/block/white_concrete.png"));
    private static final Map<Integer, DriverCarpet> CARPETS = new HashMap<>();
    private static List<ArmorStand> stands = List.of();
    private static ClientLevel lastLevel;

    private DriverCarpetRenderer() {
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level != lastLevel) {
            lastLevel = level;
            CARPETS.clear();
        }
        List<ArmorStand> found = new ArrayList<>();
        if (level != null) {
            for (Entity entity : level.entitiesForRendering()) {
                if (entity instanceof ArmorStand stand && DriverAntCommands.isCarpet(stand)) {
                    found.add(stand);
                }
            }
        }
        stands = found;
        if (level != null && !Minecraft.getInstance().isPaused() && level.tickRateManager().runsNormally()) {
            CARPETS.values().forEach(carpet -> carpet.ticks++);
        }
        CARPETS.keySet().removeIf(id -> found.stream().noneMatch(s -> s.getId() == id));
    }

    @SubscribeEvent
    public static void onRender(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        boolean measured = FilmDirector.active() && FilmDirector.sceneName().startsWith("driver_");
        if (measured) {
            mc.options.framerateLimit().set(260);
            if (mc.getWindow().getHeight() != 1080 && !sized) {
                sized = true;
                mc.getWindow().setWindowed(1920, 1080);
            }
        }
        if (mc.level == null || stands.isEmpty()) {
            passMs = 0;
            Arrays.fill(PASS, 0);
            return;
        }
        long start = System.nanoTime();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        int drawn = 0, off = 0, behind = 0, faces = 0;
        for (ArmorStand stand : stands) {
            // "driver carpet <ants> <front at the start> <game time at the start>"
            String[] w = stand.getCustomName().getString().split(" ");
            DriverCarpet carpet = CARPETS.computeIfAbsent(stand.getId(),
                    id -> {
                        DriverCarpet made = new DriverCarpet(Integer.parseInt(w[2]), stand.position(), stand.getYRot());
                        made.ticks = Math.max(0, mc.level.getGameTime() - Long.parseLong(w[4]));
                        return made;
                    });
            double time = (carpet.ticks + event.getPartialTick().getGameTimeDeltaPartialTick(false)) / 20.0;
            carpet.draw(mc.level, event.getCamera(), Math.abs(event.getProjectionMatrix().m00()), Math.abs(event.getProjectionMatrix().m11()),
                    mc.getWindow().getHeight(), Math.max(0, time), Float.parseFloat(w[3]), buffers.getBuffer(TYPE));
            drawn += carpet.drawn;
            off += carpet.offScreen;
            behind += carpet.behindGround;
            faces += carpet.faces;
        }
        buffers.endBatch(TYPE);
        passMs = (System.nanoTime() - start) / 1_000_000.0F;
        PASS[0] = drawn;
        PASS[1] = off;
        PASS[2] = behind;
        PASS[3] = faces;
    }

    // ---------------------------------------------------------------- the meter

    private static boolean sized;
    /** A scene is measured from this long after it began: its land, its insects and Java's own warming up are done. */
    private static final long SETTLED = 9_000_000_000L;
    /** The last pass: its time, and the ants drawn, off the screen, behind the ground, and the faces written. */
    private static float passMs;
    private static final int[] PASS = new int[4];
    private static String scene = "";
    private static long sceneStart, frameStart;
    /** Of each scene: each frame's own work, its whole time (to the next one's start) and its pass; and the pass's sums. */
    private static final Map<String, List<float[]>> TIMES = new LinkedHashMap<>();
    private static final Map<String, long[]> SUMS = new LinkedHashMap<>();
    private static float workMs;

    @SubscribeEvent
    public static void onFrameEnd(RenderFrameEvent.Post event) {
        workMs = (System.nanoTime() - frameStart) / 1_000_000.0F;
    }

    @SubscribeEvent
    public static void onFrameStart(RenderFrameEvent.Pre event) {
        long now = System.nanoTime(), before = frameStart;
        frameStart = now;
        if (!FilmDirector.active() || !FilmDirector.sceneName().startsWith("driver_")) {
            return;
        }
        if (!scene.equals(FilmDirector.sceneName())) {
            write();
            scene = FilmDirector.sceneName();
            sceneStart = now;
        }
        if (now - sceneStart < SETTLED || Minecraft.getInstance().level == null || Minecraft.getInstance().screen != null) {
            return;
        }
        List<float[]> times = TIMES.computeIfAbsent(scene, s -> new ArrayList<>());
        times.add(new float[] {workMs, (now - before) / 1_000_000.0F, passMs});
        long[] sums = SUMS.computeIfAbsent(scene, s -> new long[PASS.length]);
        for (int i = 0; i < PASS.length; i++) {
            sums[i] += PASS[i];
        }
        if (times.size() % 200 == 0) {
            write();
        }
    }

    private static float at(List<float[]> times, int which, double part) {
        float[] sorted = new float[times.size()];
        for (int i = 0; i < sorted.length; i++) {
            sorted[i] = times.get(i)[which];
        }
        Arrays.sort(sorted);
        return sorted[(int) ((sorted.length - 1) * part)];
    }

    private static void write() {
        if (TIMES.isEmpty()) {
            return;
        }
        List<String> lines = new ArrayList<>();
        lines.add("# scene frames work_ms whole_ms whole_1_in_20_ms pass_ms pass_1_in_20_ms drawn off_screen behind_ground faces picture_height"
                + " (middle times; work: the game's own on a frame; whole: a frame's start to the next one's, no frame limit; pass: the drawn ants"
                + " alone, placed, written and handed to the graphics card)");
        TIMES.forEach((name, times) -> {
            long[] s = SUMS.get(name);
            int n = times.size();
            lines.add(String.format(Locale.ROOT, "%s %d %.3f %.3f %.3f %.3f %.3f %d %d %d %d %d", name, n, at(times, 0, 0.5), at(times, 1, 0.5),
                    at(times, 1, 0.95), at(times, 2, 0.5), at(times, 2, 0.95), s[0] / n, s[1] / n, s[2] / n, s[3] / n,
                    Minecraft.getInstance().getWindow().getHeight()));
        });
        Path file = Minecraft.getInstance().gameDirectory.toPath().resolve("screenshots").resolve("driver_carpet.txt");
        try {
            Files.createDirectories(file.getParent());
            Files.write(file, lines);
        } catch (IOException e) {
            LOG.warn("Driver ants: cannot write {}", file, e);
        }
    }
}

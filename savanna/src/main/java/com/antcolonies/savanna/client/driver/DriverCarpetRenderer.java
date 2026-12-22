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
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/**
 * Draws the drawn-only driver ants (step 1 of {@code docs/plans/driver-ants.md}, a throwaway test) of every unseen
 * armor stand {@link DriverAntCommands} set down, through Minecraft's own entity drawing.
 *
 * <p>It also measures them: in a film scene whose name starts with {@code driver_} the window is made 1920 by 1080 and
 * the frame limit taken off (so the whole-frame time holds the graphics card's work), and the pass's own time goes to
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
            return;
        }
        long start = System.nanoTime();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        int drawn = 0, off = 0, behind = 0, faces = 0;
        for (ArmorStand stand : stands) {
            // "driver carpet <ants> <front at the start> <game time at the start>"
            String[] w = stand.getCustomName().getString().split(" ");
            DriverCarpet carpet = CARPETS.computeIfAbsent(stand.getId(),
                    id -> new DriverCarpet(Integer.parseInt(w[2]), stand.position(), stand.getYRot()));
            double time = (mc.level.getGameTime() - Long.parseLong(w[4]) + event.getPartialTick().getGameTimeDeltaPartialTick(false)) / 20.0;
            carpet.draw(mc.level, event.getCamera(), Math.abs(event.getProjectionMatrix().m00()), Math.abs(event.getProjectionMatrix().m11()),
                    mc.getWindow().getHeight(), Math.max(0, time), Float.parseFloat(w[3]), buffers.getBuffer(TYPE));
            drawn += carpet.drawn;
            off += carpet.offScreen;
            behind += carpet.behindGround;
            faces += carpet.faces;
        }
        buffers.endBatch(TYPE);
        if (measured) {
            note((System.nanoTime() - start) / 1_000_000.0F, drawn, off, behind, faces);
        }
    }

    // ---------------------------------------------------------------- the meter

    private static boolean sized;
    private static final Map<String, List<Float>> TIMES = new LinkedHashMap<>();
    private static final Map<String, long[]> SUMS = new LinkedHashMap<>();

    private static void note(float ms, int... counts) {
        String scene = FilmDirector.sceneName();
        List<Float> times = TIMES.computeIfAbsent(scene, s -> new ArrayList<>());
        times.add(ms);
        long[] sums = SUMS.computeIfAbsent(scene, s -> new long[counts.length]);
        for (int i = 0; i < counts.length; i++) {
            sums[i] += counts[i];
        }
        if (times.size() % 300 != 0) {
            return;
        }
        List<String> lines = new ArrayList<>();
        lines.add("# scene frames middle_ms slow_1_in_20_ms slowest_ms drawn off_screen behind_ground faces picture_height (the drawn ants' pass"
                + " alone: placing them, writing their corners and handing them to the graphics card)");
        TIMES.forEach((name, list) -> {
            float[] sorted = new float[list.size()];
            for (int i = 0; i < sorted.length; i++) {
                sorted[i] = list.get(i);
            }
            Arrays.sort(sorted);
            long[] s = SUMS.get(name);
            int n = sorted.length;
            lines.add(String.format(Locale.ROOT, "%s %d %.3f %.3f %.3f %d %d %d %d %d", name, n, sorted[n / 2], sorted[(int) (n * 0.95)], sorted[n - 1],
                    s[0] / n, s[1] / n, s[2] / n, s[3] / n, Minecraft.getInstance().getWindow().getHeight()));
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

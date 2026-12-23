package com.antcolonies.savanna.client.curtain;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import org.lwjgl.opengl.GL15C;
import org.lwjgl.opengl.GL33C;
import org.slf4j.Logger;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.curtain.LivingCurtain;
import com.mojang.logging.LogUtils;

import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * What the living curtain costs ({@code ./gradlew runFilm -PcurtainCost -PfilmScene=tools/film/curtain_cost.film}): goes through
 * numbers of drawn and of real ants by itself, each three times in turn, and writes the middle one of the three into
 * {@code run-film/screenshots/curtain_cost.txt}. Off in every other game.
 *
 * <p>Whole frame: from one frame's curtain to the next one's, the frame limit off. Pass: the processor's time in {@link CurtainRenderer};
 * card: the graphics card's own clock over the same draws. Ticks: the whole server tick and the whole client tick.
 */
@EventBusSubscriber(modid = SavannaMod.MODID, value = Dist.CLIENT)
final class CurtainMeter {
    static final boolean ON = Boolean.getBoolean("antcolonies.curtainCost");
    private static final Logger LOG = LogUtils.getLogger();
    private static final int[][] STEPS = {{0, 0}, {100, 0}, {250, 0}, {500, 0}, {1000, 0}, {2000, 0}, {1000, 25}, {1000, 50}, {1000, 100}, {1000, 150}, {150, 150}};
    private static final int ROUNDS = 3;
    private static final long SETTLE = 1_200_000_000L, LOOK = 2_000_000_000L;
    private static final String[] WHAT = {"frame", "pass", "card", "server tick", "client tick"};

    /** By step, round and kind: the middle value of that look. */
    private static final double[][][] FOUND = new double[STEPS.length][ROUNDS][WHAT.length];
    private static final int[] ANTS = new int[STEPS.length], FACES = new int[STEPS.length], HELD = new int[STEPS.length];
    private static final List<List<Double>> NOW = new ArrayList<>();
    private static int step = -1;
    private static long stepAt, frameAt, clientAt;
    private static volatile long serverAt, serverTook = -1;
    private static boolean done;
    private static final ArrayDeque<Integer> ASKED = new ArrayDeque<>(), FREE = new ArrayDeque<>();
    private static boolean asking;

    private CurtainMeter() {
    }

    /** Before a frame's curtains are drawn. */
    static void begin() {
        if (!ON || done) {
            return;
        }
        while (!ASKED.isEmpty() && GL15C.glGetQueryObjecti(ASKED.peek(), GL15C.GL_QUERY_RESULT_AVAILABLE) != 0) {
            int query = ASKED.poll();
            note(2, GL33C.glGetQueryObjectui64(query, GL15C.GL_QUERY_RESULT) / 1.0E6);
            FREE.add(query);
        }
        int query = FREE.isEmpty() ? GL15C.glGenQueries() : FREE.poll();
        GL15C.glBeginQuery(GL33C.GL_TIME_ELAPSED, query);
        ASKED.add(query);
        asking = true;
    }

    /** After them. */
    static void end(LivingCurtain curtain) {
        if (!asking) {
            return;
        }
        asking = false;
        GL15C.glEndQuery(GL33C.GL_TIME_ELAPSED);
        long now = System.nanoTime();
        note(0, (now - frameAt) / 1.0E6);
        note(1, CurtainRenderer.passMs);
        frameAt = now;
        Minecraft mc = Minecraft.getInstance();
        if (step < 0 || now - stepAt > SETTLE + LOOK) {
            if (step >= 0) {
                int at = step % STEPS.length;
                for (int k = 0; k < WHAT.length; k++) {
                    FOUND[at][step / STEPS.length][k] = middle(NOW.get(k));
                }
                ANTS[at] = CurtainRenderer.drawnAnts;
                FACES[at] = CurtainRenderer.drawnFaces;
                HELD[at] = (int) mc.level.getEntitiesOfClass(com.antcolonies.savanna.entity.DriverAntEntity.class, curtain.getBoundingBox().inflate(5),
                        a -> a.curtain() == curtain.getId()).size();
            }
            step++;
            if (step == STEPS.length * ROUNDS) {
                done = true;
                write();
                return;
            }
            NOW.clear();
            for (int k = 0; k < WHAT.length; k++) {
                NOW.add(new ArrayList<>());
            }
            stepAt = now;
            mc.options.framerateLimit().set(260);
            mc.options.enableVsync().set(false);
            int[] want = STEPS[step % STEPS.length];
            MinecraftServer server = mc.getSingleplayerServer();
            if (server != null) {
                server.execute(() -> {
                    for (ServerLevel level : server.getAllLevels()) {
                        if (level.getEntity(curtain.getUUID()) instanceof LivingCurtain own) {
                            own.setAtOnce(want[0], want[1]);
                        }
                    }
                });
            }
        }
    }

    private static void note(int kind, double ms) {
        if (step >= 0 && !done && System.nanoTime() - stepAt > SETTLE) {
            NOW.get(kind).add(ms);
        }
    }

    private static double middle(List<Double> of) {
        double[] v = of.stream().mapToDouble(Double::doubleValue).sorted().toArray();
        return v.length == 0 ? Double.NaN : v[v.length / 2];
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void clientBefore(ClientTickEvent.Pre event) {
        clientAt = System.nanoTime();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void clientAfter(ClientTickEvent.Post event) {
        if (ON) {
            note(4, (System.nanoTime() - clientAt) / 1.0E6);
            long took = serverTook;
            if (took >= 0) {
                serverTook = -1;
                note(3, took / 1.0E6);
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void serverBefore(ServerTickEvent.Pre event) {
        serverAt = System.nanoTime();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void serverAfter(ServerTickEvent.Post event) {
        if (ON) {
            serverTook = System.nanoTime() - serverAt;
        }
    }

    private static void write() {
        StringBuilder out = new StringBuilder("ants wanted, real ones | in milliseconds, the middle of three looks (lowest to highest): ");
        out.append(String.join(", ", WHAT)).append(" | ants drawn, faces, real ants there\n");
        for (int s = 0; s < STEPS.length; s++) {
            out.append(String.format(Locale.ROOT, "%5d %4d |", STEPS[s][0], STEPS[s][1]));
            for (int k = 0; k < WHAT.length; k++) {
                double[] v = new double[ROUNDS];
                for (int r = 0; r < ROUNDS; r++) {
                    v[r] = FOUND[s][r][k];
                }
                Arrays.sort(v);
                out.append(String.format(Locale.ROOT, "  %.3f (%.3f to %.3f)", v[ROUNDS / 2], v[0], v[ROUNDS - 1]));
            }
            out.append(String.format(Locale.ROOT, " | %d %d %d%n", ANTS[s], FACES[s], HELD[s]));
        }
        Minecraft mc = Minecraft.getInstance();
        out.append(String.format(Locale.ROOT, "%d x %d pixels, %s%n", mc.getWindow().getWidth(), mc.getWindow().getHeight(), GL15C.glGetString(GL15C.GL_RENDERER)));
        LOG.info("Living curtain costs:\n{}", out);
        try {
            Path file = mc.gameDirectory.toPath().resolve("screenshots/curtain_cost.txt");
            Files.createDirectories(file.getParent());
            Files.writeString(file, out);
        } catch (IOException e) {
            LOG.error("Living curtain: the costs could not be written", e);
        }
    }
}

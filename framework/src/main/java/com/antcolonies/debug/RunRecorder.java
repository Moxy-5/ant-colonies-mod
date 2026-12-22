package com.antcolonies.debug;

import java.io.IOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.ColonyFrameworkMod;
import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.google.gson.Gson;
import com.google.gson.JsonObject;

import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Writes one run down tick by tick, for {@code tools/run_report.py} (the lines are described there). Off unless the
 * environment variable {@code ANTCOLONIES_RECORD} names a folder, which the script's {@code record} does. It only reads:
 * nothing in the game goes differently for it. {@link Perf} keeps averages and worst ticks, from which nobody can work
 * out what 95 ticks in 100 stay under; this keeps every tick.
 */
@EventBusSubscriber(modid = ColonyFrameworkMod.MODID)
public final class RunRecorder {
    /** A species' own numbers of a colony (its food, say), beside the ones every colony has. */
    public interface Counter {
        void count(ServerLevel level, Colony colony, Map<String, Number> into);
    }

    /** The folder to write in; null: off. */
    @Nullable
    public static final Path FOLDER = System.getenv("ANTCOLONIES_RECORD") == null ? null : Path.of(System.getenv("ANTCOLONIES_RECORD"));
    /** Ticks a line holds. */
    private static final int LINE = 100;
    /** Ticks between two counts of the colonies: a minute. */
    private static final int COUNT_EVERY = 1200;
    private static final List<Counter> COUNTERS = new ArrayList<>();

    @Nullable
    private static File file;
    private static final long[] work = new long[LINE], gap = new long[LINE];
    private static int held;
    private static long started, before;
    private static boolean rained;

    private RunRecorder() {
    }

    /** Adds a species' numbers to each colony's line. */
    public static void alsoCount(Counter counter) {
        COUNTERS.add(counter);
    }

    /** Something happened now that may explain a slow tick (a raid, an alarm). Nothing while the recorder is off. */
    public static void note(MinecraftServer server, String what) {
        if (file != null && server.isSameThread()) {
            JsonObject o = new JsonObject();
            o.addProperty("k", "e");
            o.addProperty("at", server.getTickCount());
            o.addProperty("what", what);
            file.line(o.toString());
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onTickStart(ServerTickEvent.Pre event) {
        if (FOLDER != null) {
            started = System.nanoTime();
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onTickEnd(ServerTickEvent.Post event) {
        if (FOLDER == null) {
            return;
        }
        long now = System.nanoTime();
        MinecraftServer server = event.getServer();
        if (file == null) {
            file = File.open("server", server instanceof GameTestServer ? "test server" : server.isDedicatedServer() ? "dedicated" : "single player",
                    server.overworld().getSeed());
            before = started;
            return;                                 // (the first tick has none before it to be measured from)
        }
        work[held] = now - started;
        gap[held] = started - before;
        before = started;
        file.count++;
        int tick = server.getTickCount();
        if (++held == LINE) {
            writeTicks(tick);
        }
        boolean rains = server.overworld().isRaining();
        if (rains != rained) {
            rained = rains;
            note(server, rains ? "rain starts" : "rain stops");
        }
        if (file.count % COUNT_EVERY == 1) {
            countColonies(server, tick);
        }
        file.own += System.nanoTime() - now;
    }

    @SubscribeEvent
    public static void onSave(LevelEvent.Save event) {
        if (file != null && event.getLevel() instanceof ServerLevel level && level.dimension() == net.minecraft.world.level.Level.OVERWORLD) {
            note(level.getServer(), "save");
        }
    }

    @SubscribeEvent
    public static void onStopping(ServerStoppingEvent event) {
        if (file != null) {
            int tick = event.getServer().getTickCount();
            if (held > 0) {
                writeTicks(tick);
            }
            countColonies(event.getServer(), tick);
            file.end(tick);
            file = null;
        }
    }

    private static void writeTicks(int last) {
        StringBuilder s = new StringBuilder(LINE * 18).append("{\"k\":\"t\",\"at\":").append(last - held + 1).append(",\"work\":");
        numbers(s, work, held).append(",\"gap\":");
        numbers(s, gap, held).append('}');
        file.line(s.toString());
        held = 0;
    }

    private static void countColonies(MinecraftServer server, int tick) {
        for (ServerLevel level : server.getAllLevels()) {
            for (Colony colony : ColonyManager.get(level).getColonies()) {
                Map<String, Number> n = new TreeMap<>();
                colony.getCasteCounts().forEach((caste, count) -> {
                    n.put("all: " + caste, count);
                    n.put("bodies: " + caste, count - colony.population().inside(caste));
                });
                COUNTERS.forEach(c -> c.count(level, colony, n));
                JsonObject o = new JsonObject();
                o.addProperty("k", "c");
                o.addProperty("at", tick);
                o.addProperty("colony", colony.getId().toString().substring(0, 8));
                JsonObject counts = new JsonObject();
                n.forEach(counts::addProperty);
                o.add("n", counts);
                file.line(o.toString());
            }
        }
    }

    /** The first {@code count} numbers as a JSON list. */
    public static StringBuilder numbers(StringBuilder s, long[] from, int count) {
        s.append('[');
        for (int i = 0; i < count; i++) {
            if (i > 0) {
                s.append(',');
            }
            s.append(from[i]);
        }
        return s.append(']');
    }

    /** One file of the run: a head line, the lines given to it, an end line. A file that cannot be written ends quietly, in the log. */
    public static final class File {
        /** Ticks or frames measured, and the nanoseconds the recorder itself took. */
        public long count, own;
        @Nullable
        private Writer out;

        /** Starts {@code side.jsonl}. The seed is the one the run was asked for, or else the world's own ({@code null}: not known here). */
        public static File open(String side, String world, @Nullable Long seed) {
            File f = new File();
            JsonObject o = new JsonObject();
            o.addProperty("k", "head");
            o.addProperty("v", 1);
            o.addProperty("side", side);
            for (String name : new String[] {"scene", "seed", "viewers", "build", "assets"}) {
                String given = System.getenv("ANTCOLONIES_RECORD_" + name.toUpperCase(java.util.Locale.ROOT));
                o.addProperty(name, given == null && name.equals("seed") && seed != null ? Long.toString(seed) : given);
            }
            o.addProperty("world", world);
            JsonObject machine = new JsonObject();
            machine.addProperty("cores", Runtime.getRuntime().availableProcessors());
            machine.addProperty("java", System.getProperty("java.version"));
            machine.addProperty("memory MB", Runtime.getRuntime().maxMemory() >> 20);
            o.add("machine", machine);
            try {
                Files.createDirectories(FOLDER);
                f.out = Files.newBufferedWriter(FOLDER.resolve(side + ".jsonl"), StandardCharsets.UTF_8);
            } catch (IOException e) {
                ColonyFrameworkMod.LOGGER.error("[record] cannot write in {}", FOLDER, e);
            }
            f.line(new Gson().toJson(o));
            return f;
        }

        public void line(String text) {
            if (out == null) {
                return;
            }
            try {
                out.write(text);
                out.write('\n');
            } catch (IOException e) {
                ColonyFrameworkMod.LOGGER.error("[record] stopped writing", e);
                out = null;
            }
        }

        public void end(long at) {
            line("{\"k\":\"end\",\"at\":" + at + ",\"count\":" + count + ",\"own\":" + own + "}");
            if (out != null) {
                try {
                    out.close();
                } catch (IOException e) {
                    ColonyFrameworkMod.LOGGER.error("[record] could not finish its file", e);
                }
                out = null;
            }
        }
    }
}

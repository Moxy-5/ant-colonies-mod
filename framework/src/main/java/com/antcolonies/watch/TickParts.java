package com.antcolonies.watch;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

import net.minecraft.Util;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.profiling.ActiveProfiler;
import net.minecraft.util.profiling.ProfileResults;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.util.profiling.ProfilerPathEntry;
import net.minecraft.util.profiling.metrics.profiling.MetricsRecorder;


/**
 * What a server tick is made of (measuring only, {@code FLIGHT_PARTS=1 tools/flight.sh}): Minecraft marks every part of its
 * tick for its own {@code /perf} command (each kind of animal, the spawner, the ground's random ticks...), which runs for ten
 * seconds and gives shares only. This puts a recorder of ours in its place for as long as the measuring lasts and writes
 * each part's milliseconds a tick and how many times it ran. Nothing of it runs unless it is asked for.
 */
final class TickParts implements MetricsRecorder {
    private final MinecraftServer server;
    private final ActiveProfiler parts;
    private final int from;

    private TickParts(MinecraftServer server) {
        this.server = server;
        this.parts = new ActiveProfiler(Util::getNanos, server::getTickCount, false);
        this.from = server.getTickCount();
    }

    /** Starts at the next tick; null when Minecraft's recorder could not be replaced. */
    static TickParts start(MinecraftServer server) {
        try {
            TickParts mine = new TickParts(server);
            recorder().set(server, mine);
            return mine;
        } catch (ReflectiveOperationException e) {
            com.antcolonies.ColonyFrameworkMod.LOGGER.warn("[flight] the tick's parts could not be measured: {}", e.toString());
            return null;
        }
    }

    private static Field recorder() throws NoSuchFieldException {
        Field f = MinecraftServer.class.getDeclaredField("metricsRecorder");
        f.setAccessible(true);
        return f;
    }

    /** The parts as a tree, the dearest first; those under {@code least} ms a tick are left out. */
    List<String> report(double least) {
        List<String> out = new ArrayList<>();
        try {
            Field f = ActiveProfiler.class.getDeclaredField("entries");
            f.setAccessible(true);
            Map<?, ?> entries = (Map<?, ?>) f.get(parts);
            int ticks = Math.max(1, server.getTickCount() - from);
            out.add(String.format("The tick's parts over %d ticks (ms a tick with everything in it, times a tick):", ticks));
            lines(entries, "root", 0, ticks, least, out);
        } catch (ReflectiveOperationException e) {
            out.add("no parts: " + e);
        }
        return out;
    }

    private static void lines(Map<?, ?> entries, String under, int depth, int ticks, double least, List<String> out) {
        record Part(String path, ProfilerPathEntry entry) {}
        List<Part> mine = new ArrayList<>();
        String start = under + ProfileResults.PATH_SEPARATOR;
        entries.forEach((key, value) -> {
            String path = (String) key;
            if (path.startsWith(start) && path.indexOf(ProfileResults.PATH_SEPARATOR, start.length()) < 0) {
                mine.add(new Part(path, (ProfilerPathEntry) value));
            }
        });
        mine.sort(Comparator.comparingLong((Part p) -> -p.entry.getDuration()));
        for (Part p : mine) {
            double ms = p.entry.getDuration() / 1e6 / ticks;
            if (ms < least) {
                continue;
            }
            out.add(String.format("%s%7.3f ms  x%.1f  %s (longest %.1f)", "  ".repeat(depth), ms, p.entry.getCount() / (double) ticks,
                    p.path.substring(start.length()), p.entry.getMaxDuration() / 1e6));
            lines(entries, p.path, depth + 1, ticks, least, out);
        }
    }

    @Override
    public void end() {
    }

    @Override
    public void cancel() {
    }

    @Override
    public void startTick() {
        parts.startTick();
    }

    @Override
    public boolean isRecording() {
        return false;
    }

    @Override
    public ProfilerFiller getProfiler() {
        return parts;
    }

    @Override
    public void endTick() {
        parts.endTick();
    }
}

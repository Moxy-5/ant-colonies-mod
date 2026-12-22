package com.antcolonies.savanna.watch;

import com.antcolonies.colony.LandReady;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.RockPythonEntity;
import com.antcolonies.savanna.animal.WarthogBurrow;
import com.antcolonies.savanna.animal.WarthogEntity;
import com.antcolonies.savanna.registry.SavannaEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * The python hunt's soak ({@code docs/plans/python-hunt.md}, step 4; {@code tools/python_soak.sh}): a headless server
 * makes a new normal world, keeps a patch of new land loaded round the first of a few places east of the spawn with
 * warthog families in their burrows, puts a rock python down by its own spawn rule near each of the first few families
 * (no player stands there, so Minecraft spawns none), and runs the game flat out for {@code antcolonies.pythonSoak} game
 * days, counting the pythons' hunting (the hunt's own tally: evenings with young of a python's size near, evenings with
 * an ambush spot found, waits, strikes, meals, gave-ups) and the warthogs (families, piglets, teens, grown) each morning.
 *
 * <p>Its notes go into the game folder: {@code python-soak.txt} (one line a count), {@code python-soak-looks.txt} (each
 * thing worth a look), and at the end {@code python-soak-report.txt} and {@code python-soak-done}, then it stops.
 */
@EventBusSubscriber(modid = SavannaMod.MODID)
public final class PythonSoak {
    static final int DAYS = Integer.getInteger("antcolonies.pythonSoak", 0);
    /** The patch counted: so many chunks each way from the place's chunk (8: 17 by 17 chunks, 272 blocks; my pick), kept loaded with {@link #MARGIN} more. */
    static final int CHUNKS = 8;
    /**
     * Kept loaded so many chunks more round the patch (48 blocks, past a warthog's grazing range of 40 from home), so a
     * family living near the patch's edge never grazes out of the live land and stands still there (BUGS 646).
     */
    static final int MARGIN = 3;
    /** Places tried, east of the spawn this far apart (blocks), for one with warthog families. */
    static final int PLACES = 6, PLACE_STEP = 640;
    /** A place is taken with at least this many warthog families in their burrows. */
    static final int WANT_FAMILIES = 3;
    /** A python put down near each of the first this many families (nearest the place first). */
    static final int PYTHONS = 4;
    /** Put down this far from a family's burrow (blocks). */
    static final int NEAR = 16, FAR = 36;
    /** Game ticks the land is given to be made before it is looked at. */
    static final int SETTLE = 2400;
    static final float TICK_RATE = 1000.0F;
    /** The day's moments (day time, 0 is 06:00): the morning count, and the evening's after the hunt (19:00). */
    static final long MORNING = 0, EVENING = 13000;

    private static MinecraftServer server;
    private static boolean done, running;
    private static int place = -1, bestPlace = -1, bestFamilies = -1;
    private static boolean takeAnyway;
    private static BlockPos site;
    private static long loadingSince, start, end, last;
    private static RandomSource random;
    private static final List<String> lines = new ArrayList<>();
    private static final List<String> looks = new ArrayList<>();
    private static final List<RockPythonEntity> pythons = new ArrayList<>();
    /** Every warthog of the patch, followed: one that dies or is removed is a look saying why (BUGS 646). */
    private static final Map<UUID, WarthogEntity> followed = new HashMap<>();
    /** The warthogs noted standing still outside the live land (noted once each). */
    private static final Set<UUID> notedOut = new HashSet<>();
    private static double msSum;
    private static int msN;

    private PythonSoak() {
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        if (DAYS <= 0) {
            return;
        }
        server = event.getServer();
        ServerLevel level = server.overworld();
        random = RandomSource.create(level.getSeed() ^ 0x5A7EL);
        server.tickRateManager().setTickRate(TICK_RATE);
        level.getGameRules().getRule(GameRules.RULE_SPAWN_CHUNK_RADIUS).set(0, server);
        nextPlace(level);
    }

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (server == null || done || !(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) {
            return;
        }
        long now = level.getGameTime();
        if (now % 20 != 0) {
            return;
        }
        try {
            if (!running) {
                settle(level, now);
            } else {
                run(level);
            }
        } catch (RuntimeException e) {
            SavannaMod.LOGGER.error("[python-soak] failed", e);
            look(level, "the soak failed: " + e);
            finish(level);
        }
    }

    // ---------------------------------------------------------------- finding a place

    private static void nextPlace(ServerLevel level) {
        if (site != null) {
            hold(level, false);
        }
        place++;
        BlockPos spawn = level.getSharedSpawnPos();
        site = new BlockPos(spawn.getX() + place * PLACE_STEP, 64, spawn.getZ());
        loadingSince = level.getGameTime();
        hold(level, true);
        SavannaMod.LOGGER.info("[python-soak] place {}: {}, land loading", place + 1, site.toShortString());
    }

    private static void settle(ServerLevel level, long now) {
        if (now - loadingSince < SETTLE) {
            return;
        }
        Map<WarthogBurrow.Site, List<WarthogEntity>> families = families(level);
        SavannaMod.LOGGER.info("[python-soak] place {} at {}: {} warthog families in burrows", place + 1, site.toShortString(), families.size());
        if (families.size() > bestFamilies) {
            bestFamilies = families.size();
            bestPlace = place;
        }
        if (families.size() < WANT_FAMILIES && !takeAnyway) {
            if (place + 1 < PLACES) {
                nextPlace(level);
            } else {
                takeAnyway = true;
                place = bestPlace - 1;
                nextPlace(level);
            }
            return;
        }
        running = true;
        start = level.getGameTime();
        last = level.getDayTime();
        end = start + DAYS * 24000L;
        note(level, String.format(Locale.ROOT, "Place %d at %s, %d by %d chunks (%d blocks a side), %d warthog families in burrows; %d game days",
                place + 1, site.toShortString(), CHUNKS * 2 + 1, CHUNKS * 2 + 1, (CHUNKS * 2 + 1) * 16, families.size(), DAYS));
        putPythons(level, families);
        count(level, "start");
    }

    /** The warthog families in the patch, by burrow, nearest the place first. */
    private static Map<WarthogBurrow.Site, List<WarthogEntity>> families(ServerLevel level) {
        Map<WarthogBurrow.Site, List<WarthogEntity>> out = new LinkedHashMap<>();
        List<WarthogEntity> all = new ArrayList<>(warthogs(level));
        all.sort(Comparator.comparingDouble(w -> w.distanceToSqr(site.getX(), w.getY(), site.getZ())));
        for (WarthogEntity w : all) {
            if (w.burrow() != null) {
                out.computeIfAbsent(w.burrow(), k -> new ArrayList<>()).add(w);
            }
        }
        return out;
    }

    /** A python put down by its own spawn rule 16 to 36 blocks from each of the first few families' burrows. */
    private static void putPythons(ServerLevel level, Map<WarthogBurrow.Site, List<WarthogEntity>> families) {
        EntityType<RockPythonEntity> type = SavannaEntities.ROCK_PYTHON.get();
        for (WarthogBurrow.Site s : families.keySet()) {
            if (pythons.size() >= PYTHONS) {
                break;
            }
            BlockPos top = s.top();
            for (int tries = 0; tries < 200; tries++) {
                double a = random.nextDouble() * Math.PI * 2.0, r = NEAR + random.nextDouble() * (FAR - NEAR);
                int x = top.getX() + (int) Math.round(Math.cos(a) * r), z = top.getZ() + (int) Math.round(Math.sin(a) * r);
                BlockPos at = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
                if (!LandReady.at(level, at) || !RockPythonEntity.canSpawn(type, level, MobSpawnType.NATURAL, at, random)) {
                    continue;
                }
                RockPythonEntity p = type.spawn(level, at, MobSpawnType.NATURAL);
                if (p != null) {
                    p.setPersistenceRequired();
                    pythons.add(p);
                    note(level, String.format(Locale.ROOT, "  a python (size %.2f%s) put down at %s, %.0f blocks from the burrow at %s",
                            p.getScale(), p.life().isYoung() ? ", young" : "", at.toShortString(), Math.sqrt(at.distSqr(top)), top.toShortString()));
                    break;
                }
            }
        }
        if (pythons.isEmpty()) {
            look(level, "no python could be put down near a family");
        }
    }

    // ---------------------------------------------------------------- running

    private static void run(ServerLevel level) {
        long now = level.getDayTime();
        msSum += server.getAverageTickTimeNanos() / 1e6;
        msN++;
        follow(level);
        if (crossed(MORNING, now)) {
            count(level, "6:00");
        }
        if (crossed(EVENING, now)) {
            count(level, "19:00");
        }
        last = now;
        if (level.getGameTime() >= end) {
            count(level, "end");
            finish(level);
        }
    }

    private static boolean crossed(long at, long now) {
        return Math.floorDiv(now - at, 24000L) > Math.floorDiv(last - at, 24000L);
    }

    /**
     * The patch's warthogs: every one whose home lies in the patch (the chunks kept loaded), wherever it stands in loaded
     * land, and one with no home standing in it. (Counted by where they stood in a square that was not the patch, families
     * living near its edge and boars off on a visit went in and out of the count, BUGS 646.)
     */
    private static List<WarthogEntity> warthogs(ServerLevel level) {
        int cx = site.getX() >> 4, cz = site.getZ() >> 4, m = 64;
        AABB box = new AABB(((cx - CHUNKS) << 4) - m, level.getMinBuildHeight(), ((cz - CHUNKS) << 4) - m,
                ((cx + CHUNKS + 1) << 4) + m, level.getMaxBuildHeight(), ((cz + CHUNKS + 1) << 4) + m);
        return level.getEntities(EntityTypeTest.forClass(WarthogEntity.class), box,
                w -> w.isAlive() && inPatch(w.home() != null ? w.home() : w.blockPosition()));
    }

    /** Whether a spot lies in the patch: the chunks kept loaded round the place. */
    private static boolean inPatch(BlockPos p) {
        return Math.abs((p.getX() >> 4) - (site.getX() >> 4)) <= CHUNKS && Math.abs((p.getZ() >> 4) - (site.getZ() >> 4)) <= CHUNKS;
    }

    /**
     * Follows every warthog of the patch (once a second): one that dies or is removed is a look saying why (and of what),
     * and one standing outside the live land (the patch's ticking chunks: there it stands still till the land round it
     * is live again) is a look once, saying where.
     */
    private static void follow(ServerLevel level) {
        for (WarthogEntity w : warthogs(level)) {
            followed.putIfAbsent(w.getUUID(), w);
        }
        var it = followed.values().iterator();
        while (it.hasNext()) {
            WarthogEntity w = it.next();
            String who = (w.grownUp() ? (w.life().isMale() ? "a boar" : "a sow") : "a young one") + " of the home at "
                    + (w.home() == null ? "none" : w.home().toShortString());
            if (w.isRemoved() || !w.isAlive()) {
                var src = w.getLastDamageSource();
                look(level, String.format(Locale.ROOT, "warthog gone: %s, at %s, %s%s", who, w.blockPosition().toShortString(),
                        w.isRemoved() ? "removed (" + w.getRemovalReason() + ")" : "dead",
                        src == null ? "" : ", last hurt by " + src.getMsgId()));
                it.remove();
            } else if (!level.isPositionEntityTicking(w.blockPosition()) && notedOut.add(w.getUUID())) {
                look(level, String.format(Locale.ROOT, "warthog standing still outside the live land: %s, at %s", who,
                        w.blockPosition().toShortString()));
            }
        }
    }

    // ---------------------------------------------------------------- counting

    private static void count(ServerLevel level, String when) {
        int piglets = 0, teens = 0, grown = 0, still = 0;
        List<WarthogEntity> all = warthogs(level);
        for (WarthogEntity w : all) {
            if (!level.isPositionEntityTicking(w.blockPosition())) {
                still++;
            }
            if (w.grownUp()) {
                grown++;
            } else if (w.look() == WarthogEntity.Look.PIGLET) {
                piglets++;
            } else {
                teens++;
            }
        }
        StringBuilder snakes = new StringBuilder();
        for (RockPythonEntity p : pythons) {
            if (snakes.length() > 0) {
                snakes.append("; ");
            }
            if (!p.isAlive() || p.isRemoved()) {
                snakes.append("gone");
                continue;
            }
            snakes.append(String.format(Locale.ROOT, "%.2f %s", p.getScale(), p.huntAbout()));
        }
        double ms = msN == 0 ? 0.0 : msSum / msN;
        msSum = 0;
        msN = 0;
        note(level, String.format(Locale.ROOT, "%-6s warthogs %d (families %d; piglets %d, teens %d, grown %d; %d standing outside the live land); pythons: %s; %.1f ms a tick",
                when, all.size(), families(level).size(), piglets, teens, grown, still, snakes, ms));
        if (when.equals("6:00") || when.equals("end")) {
            StringBuilder young = new StringBuilder();
            for (WarthogEntity w : all) {
                if (!w.grownUp()) {                          // which python could take it: 0.88 to 1.12 of a piglet's size, 0.82 to 1.04 of a teen's
                    young.append(String.format(Locale.ROOT, " %s %.2f at %d %d;", w.look() == WarthogEntity.Look.PIGLET ? "piglet" : "teen",
                            w.drawnSize(), w.getBlockX(), w.getBlockZ()));
                }
            }
            note(level, "       the young:" + young);
            note(level, "       the hunt so far: " + RockPythonEntity.huntTally());
        }
    }

    // ---------------------------------------------------------------- the end

    private static void finish(ServerLevel level) {
        done = true;
        StringBuilder out = new StringBuilder("Python hunt soak, seed ").append(level.getSeed()).append('\n');
        for (String l : lines) {
            out.append(l).append('\n');
        }
        out.append("The hunt, all pythons:\n");
        RockPythonEntity.huntTally().forEach((k, v) -> out.append("  ").append(k).append(": ").append(v).append('\n'));
        out.append("Looks (").append(looks.size()).append("):\n");
        for (String l : looks) {
            out.append("  ").append(l).append('\n');
        }
        write("python-soak-report.txt", out.toString(), false);
        write("python-soak-done", "done\n", false);
        hold(level, false);
        SavannaMod.LOGGER.info("[python-soak] done");
        server.halt(false);
    }

    // ---------------------------------------------------------------- helpers

    private static void hold(ServerLevel level, boolean hold) {
        int cx = site.getX() >> 4, cz = site.getZ() >> 4, r = CHUNKS + MARGIN;
        for (int x = cx - r; x <= cx + r; x++) {
            for (int z = cz - r; z <= cz + r; z++) {
                level.setChunkForced(x, z, hold);
            }
        }
    }

    private static String when(ServerLevel level) {
        long ran = level.getGameTime() - start;
        long day = level.getDayTime();
        return String.format(Locale.ROOT, "[day %.2f, %02d:%02d]", ran / 24000.0, (int) ((day / 1000 + 6) % 24), (int) (day % 1000 * 60 / 1000));
    }

    private static void note(ServerLevel level, String row) {
        String l = (running ? when(level) + " " : "") + row;
        lines.add(l);
        write("python-soak.txt", l + System.lineSeparator(), true);
        SavannaMod.LOGGER.info("[python-soak] {}", l);
    }

    private static void look(ServerLevel level, String row) {
        String l = (running ? when(level) + " " : "") + row;
        looks.add(l);
        write("python-soak-looks.txt", l + System.lineSeparator(), true);
        SavannaMod.LOGGER.info("[python-soak] LOOK {}", l);
    }

    private static void write(String name, String text, boolean append) {
        try {
            Path file = server.getServerDirectory().resolve(name);
            if (append) {
                Files.writeString(file, text, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            } else {
                Files.writeString(file, text, StandardCharsets.UTF_8);
            }
        } catch (IOException e) {
            SavannaMod.LOGGER.error("[python-soak] {} could not be written", name, e);
        }
    }
}

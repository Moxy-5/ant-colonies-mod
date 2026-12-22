package com.antcolonies.savanna.watch;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.DeathsHeadHawkMothEntity;
import com.antcolonies.savanna.bee.Hive;
import com.antcolonies.savanna.bee.HiveBook;
import com.antcolonies.savanna.block.hive.CavityHiveBlock;
import com.antcolonies.savanna.block.hive.HiveBlock;
import com.antcolonies.savanna.block.hole.TreeHoleBlock;
import com.antcolonies.savanna.registry.SavannaEntities;
import com.antcolonies.savanna.tree.Forest;
import com.antcolonies.savanna.tree.TreeHoles;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * The tree holes' soak (the tree holes' plan {@code docs/plans/tree-holes.md}, step 6; {@code tools/hole_soak.sh}): a
 * headless server makes a new normal world, keeps a patch of new land round the savanna spawn loaded and running (the
 * first of a few places east of it with trees holding holes), and runs the game flat out for {@code antcolonies.holeSoak}
 * game days with no player, counting the tree holes, the hives in them and the death's-head hawk moths in them.
 *
 * <p>No player stands there, so Minecraft spawns nothing: the soak puts the moths down by the moth's own spawn rule
 * ({@link DeathsHeadHawkMothEntity#canSpawn}, spawned as the world spawns, {@link MobSpawnType#NATURAL}), at 19:00 up to
 * the night moths' cap scaled to the patch as Minecraft scales a cap to the chunks round players (4 a 17 by 17 chunks),
 * and two on tree bark at 10:00 (a day moth near a free hole is put in it). Each game day: the count at 12:00 (moths in
 * holes, on bark, and on bark with a free hole within their reach), at 01:00 (moths in holes at night: none should be),
 * the land let go at 14:00 for a game hour and loaded again (a moth saved in its hole is back in it) and counted again
 * at 16:00; every count checks the hole list and the hive book against the blocks (a listed hole or a booked hive with
 * no block is stale), two moths in one hole, a moth in a hole with no hole there.
 *
 * <p>Its notes go into the game folder: {@code hole-soak.txt} (one line a count), {@code hole-soak-looks.txt} (each
 * thing worth a look, with where), and at the end {@code hole-soak-report.txt} and {@code hole-soak-done}, then it stops.
 */
@EventBusSubscriber(modid = SavannaMod.MODID)
public final class HoleSoak {
    static final int DAYS = Integer.getInteger("antcolonies.holeSoak", 0);
    /** The patch kept loaded: so many chunks each way from the place's chunk (12: 25 by 25 chunks, 400 blocks; my pick). */
    static final int CHUNKS = Integer.getInteger("antcolonies.holeSoak.chunks", 12);
    /** Places tried, east of the spawn this far apart (blocks), for one with trees holding holes. */
    static final int PLACES = 4, PLACE_STEP = 640;
    /** A place is taken with at least this many trees with a hole or a hive in a hollow (my pick). */
    static final int WANT_HOLED = 4;
    /** Game ticks the land is given to be made before it is looked at, and at most this long in real time (s) after. */
    static final int SETTLE = 2400, SETTLE_REAL = 180;
    /** How fast it asks the game to run (as fast as it can). */
    static final float TICK_RATE = 1000.0F;
    /** The night moths' cap (their spawn group) for 17 by 17 chunks round a player. */
    static final int CAP = 4;
    /** The moth's reach for a hole (its own constant, {@code REACH_HOLE}). */
    static final int REACH = 128;

    // The day's moments (day time, 0 is 06:00).
    static final long DAY_SPAWN = 4000, NOON = 6000, LET_GO = 8000, BACK = 9000, AFTER = 10000, NIGHT_SPAWN = 13000, NIGHT = 19000;

    private static MinecraftServer server;
    private static boolean done;
    private static int place = -1;
    private static BlockPos site;
    private static long loadingSince;
    private static long settleRealSince;
    private static int bestPlace = -1, bestHoled = -1;
    private static boolean takeAnyway;
    private static boolean running;
    private static long start, end, last;
    private static RandomSource random;
    private static final List<String> lines = new ArrayList<>();
    private static final List<String> looks = new ArrayList<>();
    private static final Map<String, Integer> totals = new TreeMap<>();
    private static Set<UUID> noonMoths = new HashSet<>();
    private static int noonInHoles = -1;
    private static double msSum;
    private static int msN;

    private HoleSoak() {
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        if (DAYS <= 0) {
            return;
        }
        server = event.getServer();
        ServerLevel level = server.overworld();
        random = RandomSource.create(level.getSeed() ^ 0x401EL);
        server.tickRateManager().setTickRate(TICK_RATE);
        level.getGameRules().getRule(GameRules.RULE_SPAWN_CHUNK_RADIUS).set(0, server); // (the spawn's own land must go when let go)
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
            SavannaMod.LOGGER.error("[hole-soak] failed", e);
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
        settleRealSince = -1;
        hold(level, true);
        SavannaMod.LOGGER.info("[hole-soak] place {}: {}, land loading", place + 1, site.toShortString());
    }

    private static void settle(ServerLevel level, long now) {
        if (now - loadingSince < SETTLE) {
            return;
        }
        if (settleRealSince < 0) {
            settleRealSince = System.nanoTime();
        }
        boolean waiting = TreeHoles.get(level).pendingCount() > 0 || HiveBook.get(level).pendingCount() > 0;
        if (waiting && System.nanoTime() - settleRealSince < SETTLE_REAL * 1_000_000_000L) {
            return;
        }
        int holed = holedTrees(level);
        SavannaMod.LOGGER.info("[hole-soak] place {} at {}: {} trees with a hole or a hive in a hollow", place + 1, site.toShortString(), holed);
        if (holed > bestHoled) {
            bestHoled = holed;
            bestPlace = place;
        }
        if (holed < WANT_HOLED && !takeAnyway) {
            if (place + 1 < PLACES) {
                nextPlace(level);
            } else {
                takeAnyway = true;      // (none had enough: back to the best, taken whatever it holds now)
                place = bestPlace - 1;
                nextPlace(level);
            }
            return;
        }
        running = true;
        start = level.getGameTime();
        last = level.getDayTime();
        end = start + DAYS * 24000L;
        note(level, String.format(Locale.ROOT, "Place %d at %s, %d by %d chunks (%d blocks a side), %d trees with a hole or a hive in a hollow; "
                + "moths kept to %d; %d game days", place + 1, site.toShortString(), CHUNKS * 2 + 1, CHUNKS * 2 + 1, (CHUNKS * 2 + 1) * 16,
                holed, cap(), DAYS));
        count(level, "start");
    }

    private static int holedTrees(ServerLevel level) {
        Set<Long> feet = new HashSet<>();
        for (Forest.Tree t : Forest.get(level).near(site, CHUNKS * 16)) {
            if (inPatch(t.foot) && t.holes > 0) {
                feet.add(t.foot.asLong());
            }
        }
        int hollows = 0;
        for (Hive h : HiveBook.get(level).all()) {
            if (inPatch(h.pos) && level.getBlockState(h.pos).getBlock() instanceof CavityHiveBlock) {
                hollows++;
            }
        }
        return feet.size() + hollows;
    }

    // ---------------------------------------------------------------- running

    private static void run(ServerLevel level) {
        long now = level.getDayTime();
        msSum += server.getAverageTickTimeNanos() / 1e6;
        msN++;
        if (crossed(DAY_SPAWN, now)) {
            daySpawns(level);
        }
        if (crossed(NOON, now)) {
            count(level, "noon");
        }
        if (crossed(LET_GO, now)) {
            hold(level, false);
            note(level, "  the land let go (no one near: it unloads)");
        }
        if (crossed(BACK, now)) {
            hold(level, true);
            note(level, "  the land loaded again");
        }
        if (crossed(AFTER, now)) {
            count(level, "after");
        }
        if (crossed(NIGHT_SPAWN, now)) {
            nightSpawns(level);
        }
        if (crossed(NIGHT, now)) {
            count(level, "night");
        }
        last = now;
        if (level.getGameTime() >= end) {
            count(level, "end");
            finish(level);
        }
    }

    /** Whether the day time {@code at} came between the last look and now. */
    private static boolean crossed(long at, long now) {
        return Math.floorDiv(now - at, 24000L) > Math.floorDiv(last - at, 24000L);
    }

    private static int cap() {
        int chunks = (CHUNKS * 2 + 1) * (CHUNKS * 2 + 1);
        return Math.max(1, CAP * chunks / 289);
    }

    private static List<DeathsHeadHawkMothEntity> moths(ServerLevel level) {
        int r = CHUNKS * 16 + 8;
        AABB box = new AABB(site.getX() - r, level.getMinBuildHeight(), site.getZ() - r, site.getX() + r, level.getMaxBuildHeight(), site.getZ() + r);
        return level.getEntities(EntityTypeTest.forClass(DeathsHeadHawkMothEntity.class), box, m -> m.isAlive());
    }

    /** 19:00: moths put down in the air over the land up to the cap, by their own spawn rule. */
    private static void nightSpawns(ServerLevel level) {
        int want = cap() - moths(level).size();
        int put = 0;
        for (int tries = 0; put < want && tries < 400; tries++) {
            int r = CHUNKS * 16;
            int x = site.getX() - r + random.nextInt(2 * r);
            int z = site.getZ() - r + random.nextInt(2 * r);
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) + 1 + random.nextInt(4);
            if (spawn(level, new BlockPos(x, y, z))) {
                put++;
            }
        }
        add("night moths put down", put);
        note(level, "  19:00: " + put + " moths put down in the air (" + want + " wanted)");
    }

    /** 10:00: two moths put down on the bark of trees in the book, by their own spawn rule. */
    private static void daySpawns(ServerLevel level) {
        List<Forest.Tree> trees = new ArrayList<>();
        for (Forest.Tree t : Forest.get(level).near(site, CHUNKS * 16)) {
            if (inPatch(t.foot)) {
                trees.add(t);
            }
        }
        int put = 0, inHole = 0;
        for (int tries = 0; put < 2 && tries < 200 && !trees.isEmpty(); tries++) {
            Forest.Tree t = trees.get(random.nextInt(trees.size()));
            BlockPos at = t.foot.offset(random.nextInt(9) - 4, 1 + random.nextInt(3), random.nextInt(9) - 4);
            DeathsHeadHawkMothEntity m = spawnMoth(level, at);
            if (m != null) {
                put++;
                if (m.inHoleForTests()) {
                    inHole++;
                }
            }
        }
        add("day moths put down", put);
        add("day moths put straight into a hole", inHole);
        note(level, "  10:00: " + put + " moths put down on bark, " + inHole + " of them straight into a hole");
    }

    private static boolean spawn(ServerLevel level, BlockPos pos) {
        return spawnMoth(level, pos) != null;
    }

    private static DeathsHeadHawkMothEntity spawnMoth(ServerLevel level, BlockPos pos) {
        EntityType<DeathsHeadHawkMothEntity> type = SavannaEntities.DEATHS_HEAD_HAWK_MOTH.get();
        if (!level.isLoaded(pos) || !DeathsHeadHawkMothEntity.canSpawn(type, level, MobSpawnType.NATURAL, pos, random)) {
            return null;
        }
        return type.spawn(level, pos, MobSpawnType.NATURAL);
    }

    // ---------------------------------------------------------------- counting

    private static void count(ServerLevel level, String when) {
        // The trees.
        int trees = 0, big = 0, holed = 0;
        for (Forest.Tree t : Forest.get(level).near(site, CHUNKS * 16)) {
            if (!inPatch(t.foot)) {
                continue;
            }
            trees++;
            if (t.age >= 0.8) {
                big++;
            }
            if (t.holes > 0) {
                holed++;
            }
        }
        // The empty holes on the list, against the blocks.
        TreeHoles list = TreeHoles.get(level);
        List<BlockPos> holes = new ArrayList<>();
        int stale = 0;
        for (BlockPos upper : list.near(site, CHUNKS * 16 * 1.5)) {
            if (!inPatch(upper) || !level.isLoaded(upper)) {
                continue;
            }
            BlockState s = level.getBlockState(upper);
            Direction facing = list.at(upper);
            if (!TreeHoleBlock.is(s) || !TreeHoleBlock.upper(s) || s.getValue(TreeHoleBlock.FACING) != facing) {
                stale++;
                look(level, "a listed hole with no hole block at " + upper.toShortString() + " (" + s + ")");
            } else {
                holes.add(upper);
            }
        }
        // The hives in the book, against the blocks.
        int hives = 0, inHoles = 0, hanging = 0, staleHives = 0;
        for (Hive h : HiveBook.get(level).all()) {
            if (!inPatch(h.pos) || !level.isLoaded(h.pos)) {
                continue;
            }
            BlockState s = level.getBlockState(h.pos);
            if (!(s.getBlock() instanceof HiveBlock)) {
                staleHives++;
                look(level, "a booked hive with no hive block at " + h.pos.toShortString() + " (" + s + ")");
                continue;
            }
            hives++;
            if (s.getBlock() instanceof CavityHiveBlock) {
                inHoles++;
            } else {
                hanging++;
            }
        }
        int oldCombs = 0;
        for (BlockPos p : HiveBook.get(level).emptyHomes()) {
            if (inPatch(p)) {
                oldCombs++;
            }
        }
        // The moths.
        List<DeathsHeadHawkMothEntity> moths = moths(level);
        Map<Long, Integer> byHole = new HashMap<>();
        Map<String, Integer> phases = new TreeMap<>();
        int inHole = 0, onBark = 0, missed = 0, noHole = 0;
        Set<Long> taken = new HashSet<>();
        for (DeathsHeadHawkMothEntity m : moths) {
            BlockPos h = m.holeForTests();
            if (h != null) {
                taken.add(h.asLong());
            }
        }
        for (DeathsHeadHawkMothEntity m : moths) {
            BlockPos h = m.holeForTests();
            if (m.inHoleForTests() && h != null) {
                inHole++;
                byHole.merge(h.asLong(), 1, Integer::sum);
                if (!TreeHoleBlock.is(level.getBlockState(h))) {
                    noHole++;
                    look(level, "a moth in a hole with no hole block at " + h.toShortString() + " (moth at " + m.blockPosition().toShortString() + ")");
                }
            } else if (m.phaseForTests() == DeathsHeadHawkMothEntity.Phase.PERCHED) {
                onBark++;
                if (when.equals("noon") || when.equals("after")) {
                    BlockPos nearest = null;
                    for (BlockPos free : holes) {
                        if (!taken.contains(free.asLong()) && free.distToCenterSqr(m.position()) <= (double) REACH * REACH
                                && (nearest == null || free.distToCenterSqr(m.position()) < nearest.distToCenterSqr(m.position()))) {
                            nearest = free;
                        }
                    }
                    if (nearest != null) {
                        missed++;
                        look(level, when + ": a moth on bark at " + m.blockPosition().toShortString() + " with a free hole at "
                                + nearest.toShortString() + " (" + Math.round(Math.sqrt(nearest.distToCenterSqr(m.position()))) + " blocks): "
                                + m.roostWhyForTests(nearest) + " [" + m.stateForTests() + "]");
                    }
                }
            } else {
                phases.merge(m.phaseForTests().name(), 1, Integer::sum);
                if (m.phaseForTests() == DeathsHeadHawkMothEntity.Phase.HOLD && !when.equals("night")) {
                    BlockPos at = m.blockPosition();
                    int r = CHUNKS * 16;
                    int edge = r - Math.max(Math.abs(at.getX() - site.getX()), Math.abs(at.getZ() - site.getZ()));
                    look(level, when + ": a moth hovering at " + at.toShortString() + " (" + edge + " blocks in from the land's edge, "
                            + Math.max(0, at.getY() - level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX(), at.getZ()))
                            + " over the ground) [" + m.stateForTests() + "]");
                }
            }
        }
        int shared = 0;
        for (Map.Entry<Long, Integer> e : byHole.entrySet()) {
            if (e.getValue() > 1) {
                shared++;
                look(level, "two moths in one hole at " + BlockPos.of(e.getKey()).toShortString());
            }
        }
        int free = 0;
        for (BlockPos p : holes) {
            if (!taken.contains(p.asLong())) {
                free++;
            }
        }
        double ms = msN == 0 ? server.getAverageTickTimeNanos() / 1e6 : msSum / msN;
        note(level, String.format(Locale.ROOT, "%-6s trees %d (age 0.8 or more %d, with a hole %d); empty holes %d (%d free of moths, stale %d); "
                + "hives %d (in holes %d, hanging %d, stale %d), old combs %d; moths %d: in holes %d, on bark %d (%d with a free hole in reach)%s; "
                + "two in a hole %d, in no hole %d; %.1f ms a tick", when, trees, big, holed, holes.size(), free, stale, hives, inHoles, hanging,
                staleHives, oldCombs, moths.size(), inHole, onBark, missed, phases.isEmpty() ? "" : ", else " + phases, shared, noHole, ms));
        msSum = 0;
        msN = 0;
        add("counts " + when, 1);
        add("stale holes", stale);
        add("stale hives", staleHives);
        add("two moths in a hole", shared);
        add("moths in a hole with no hole", noHole);
        if (when.equals("noon")) {
            add("moths at noon", moths.size());
            add("moths in holes at noon", inHole);
            add("moths on bark at noon", onBark);
            add("moths on bark at noon with a free hole in reach", missed);
            add("empty holes at noon", holes.size());
            add("hives in holes at noon", inHoles);
            add("hives at noon", hives);
            int gone = 0;
            Set<UUID> now = new HashSet<>();
            for (DeathsHeadHawkMothEntity m : moths) {
                now.add(m.getUUID());
            }
            for (UUID id : noonMoths) {
                if (!now.contains(id)) {
                    gone++;
                }
            }
            add("moths gone since the noon before (stung, or out of the land)", gone);
            noonMoths = now;
            noonInHoles = inHole;
        } else if (when.equals("after")) {
            add("moths in holes after the land came back", inHole);
            add("moths in holes before the land went", Math.max(0, noonInHoles));
            if (noonInHoles >= 0 && inHole < noonInHoles) {
                look(level, "after the land came back " + inHole + " moths in holes, " + noonInHoles + " at noon");
            }
        } else if (when.equals("night")) {
            add("moths in holes at night", inHole);
            if (inHole > 0) {
                look(level, "night: " + inHole + " moths still in holes");
            }
        }
    }

    // ---------------------------------------------------------------- the end

    private static void finish(ServerLevel level) {
        done = true;
        StringBuilder out = new StringBuilder("Tree holes soak, seed ").append(level.getSeed()).append('\n');
        for (String l : lines) {
            out.append(l).append('\n');
        }
        out.append("Totals:\n");
        totals.forEach((k, v) -> out.append("  ").append(k).append(": ").append(v).append('\n'));
        int noonMothsTotal = totals.getOrDefault("moths at noon", 0);
        int inHolesTotal = totals.getOrDefault("moths in holes at noon", 0);
        out.append(String.format(Locale.ROOT, "  moths in holes at noon: %d of %d (%.0f%%)%n", inHolesTotal, noonMothsTotal,
                noonMothsTotal == 0 ? 0.0 : 100.0 * inHolesTotal / noonMothsTotal));
        out.append("Looks (").append(looks.size()).append("):\n");
        for (String l : looks) {
            out.append("  ").append(l).append('\n');
        }
        write("hole-soak-report.txt", out.toString(), false);
        write("hole-soak-done", "done\n", false);
        hold(level, false);
        SavannaMod.LOGGER.info("[hole-soak] done");
        server.halt(false);
    }

    // ---------------------------------------------------------------- helpers

    private static boolean inPatch(BlockPos p) {
        int r = CHUNKS * 16 + 8;
        return Math.abs(p.getX() - site.getX()) <= r && Math.abs(p.getZ() - site.getZ()) <= r;
    }

    private static void hold(ServerLevel level, boolean hold) {
        int cx = site.getX() >> 4, cz = site.getZ() >> 4;
        for (int x = cx - CHUNKS; x <= cx + CHUNKS; x++) {
            for (int z = cz - CHUNKS; z <= cz + CHUNKS; z++) {
                level.setChunkForced(x, z, hold);
            }
        }
    }

    private static void add(String key, int n) {
        totals.merge(key, n, Integer::sum);
    }

    private static String when(ServerLevel level) {
        long ran = level.getGameTime() - start;
        long day = level.getDayTime();
        return String.format(Locale.ROOT, "[day %.2f, %02d:%02d]", ran / 24000.0, (int) ((day / 1000 + 6) % 24), (int) (day % 1000 * 60 / 1000));
    }

    private static void note(ServerLevel level, String row) {
        String l = (running ? when(level) + " " : "") + row;
        lines.add(l);
        write("hole-soak.txt", l + System.lineSeparator(), true);
        SavannaMod.LOGGER.info("[hole-soak] {}", l);
    }

    private static void look(ServerLevel level, String row) {
        String l = (running ? when(level) + " " : "") + row;
        looks.add(l);
        write("hole-soak-looks.txt", l + System.lineSeparator(), true);
        SavannaMod.LOGGER.info("[hole-soak] LOOK {}", l);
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
            SavannaMod.LOGGER.error("[hole-soak] {} could not be written", name, e);
        }
    }
}

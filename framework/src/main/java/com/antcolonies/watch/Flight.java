package com.antcolonies.watch;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import com.antcolonies.ColonyFrameworkMod;
import com.antcolonies.debug.StallWatch;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The flight run (savanna loading, round 2, step L1, {@code docs/plans/savanna-loading-2.md}; {@code tools/flight.sh}): a
 * headless server makes a new normal world (the savanna spawn search and all), then a pretend player flies straight east
 * from the spawn at creative flying speed, loading land round it as a player at view distance {@code view} would, for
 * {@code antcolonies.flight} seconds of real time. It writes {@code flight-report.txt}: the stalls ({@link StallWatch}),
 * how much of the land in view was made by each second (the slow loading the user saw), and the server's tick time;
 * then it stops the server. The same seed gives the same land and flight, so two runs compare code before and after.
 */
@EventBusSubscriber(modid = ColonyFrameworkMod.MODID)
public final class Flight {
    /** Creative flying speed, blocks a second (not sprinting). */
    static final double SPEED = Double.parseDouble(System.getProperty("antcolonies.flight.speed", "10.9"));
    static final int VIEW = Integer.getInteger("antcolonies.flight.view", 12);
    static final int SECONDS = Integer.getInteger("antcolonies.flight", 0);
    /**
     * The stand (far colonies' speed, 2026-11-09, {@code tools/flight.sh ... stand}): in place of flying, the pretend
     * player waits at the spawn until the land in view is made, walks to the colony nearest the spawn and stands there
     * (counting as a watcher, {@link com.antcolonies.colony.Watchers#setPretend}); once that land is made and the far
     * colonies have had {@link #SETTLE} seconds to go over to numbers, the stopwatch's numbers are averaged for the
     * run's seconds and written to the report ({@link com.antcolonies.debug.Perf#sessionReport}).
     */
    static final boolean STAND = Boolean.getBoolean("antcolonies.flight.stand");
    /** The stand: seconds between the land round the colony being made and the measuring (the far rule's minute and a bit). */
    static final int SETTLE = Integer.getInteger("antcolonies.flight.settle", 100);
    /**
     * The stand with a real player ({@code FLIGHT_PLAYER=1}, {@link StandPlayer}): it stands at the spawn (or FLIGHT_FROM), so
     * Minecraft spawns animals round it, ticks the grass and sends it what it sees, as in a game.
     */
    static final boolean PLAYER = Boolean.getBoolean("antcolonies.flight.player");
    /** The stand: the report also says what the tick is made of ({@code FLIGHT_PARTS=1}, {@link TickParts}). */
    static final boolean PARTS = Boolean.getBoolean("antcolonies.flight.parts");
    /**
     * The stand: each speed-up of {@code com.antcolonies.speed} against Minecraft's own way in one and the same run
     * ({@code FLIGHT_AB=1}): every tick each is on or off by its own throw of a coin, and the report has the mean tick with it and
     * without it. (Two runs differ by more than one speed-up saves; so do two stretches of one run.) Ticks over {@link #AB_LONGEST}
     * are left out: a save or Java clearing its memory.
     */
    static final boolean AB = Boolean.getBoolean("antcolonies.flight.ab");
    private static final java.util.LinkedHashMap<String, java.util.function.Consumer<Boolean>> SWITCHES = new java.util.LinkedHashMap<>();
    static {
        SWITCHES.put("spawner's groups", v -> com.antcolonies.speed.SpawnReach.on = v);
        SWITCHES.put("search for changed chunks", v -> com.antcolonies.speed.SaveRound.on = v);
        SWITCHES.put("plain ground", v -> com.antcolonies.speed.PlainGround.on = v);
        SWITCHES.put("near sections", v -> com.antcolonies.speed.NearSections.on = v);
        SWITCHES.put("spawner's work", v -> com.antcolonies.speed.SpawnWork.on = v);
        SWITCHES.put("own cells", v -> com.antcolonies.speed.OwnCells.on = v);
        SWITCHES.put("outlines", v -> com.antcolonies.speed.Outlines.on = v);
    }
    private static final long AB_LONGEST = 40_000_000L;
    private static final long AB_WHOLE = 1L << 62;
    private static final java.util.Random COIN = new java.util.Random(1);
    /** Which were on in each of the last ticks (bits), and for each the time and number of ticks with it off and on; last: all off, all on. */
    private static final long[] abWays = new long[100];
    private static double[][] abNanos;
    private static long[][] abCount;
    private static StandPlayer real;
    private static TickParts parts;
    /** The stand: at most this long (seconds) is waited for land to be made before going on anyway. */
    static final int LAND_WAIT = 600;
    private static int standStage;
    private static double stageSince;
    private static BlockPos standAt;

    private static MinecraftServer server;
    private static BlockPos start;
    private static long startNanos;
    private static ChunkPos held;
    private static int lastSecond = -1;
    private static final List<String> seconds = new ArrayList<>();
    private static double shownSum;
    private static double shownLeast = 1;
    private static long tickNanosSum;
    private static long ticks;
    private static long worstTickNanos;
    private static boolean done;
    /** New chunks finished since the flight began (counted on the server thread as each is loaded for the first time), and that count at each second. */
    private static int made;
    private static final List<Integer> madeBy = new ArrayList<>();

    private Flight() {
    }

    @SubscribeEvent
    public static void onChunkLoad(net.neoforged.neoforge.event.level.ChunkEvent.Load event) {
        if (server != null && !done && event.isNewChunk() && event.getLevel() == server.overworld()) {
            made++;
        }
    }

    /**
     * A square of chunks off to the north-west of the start, each made only as far as its surface, and every block and biome of each
     * summed into one line of {@code surface-check.txt} (FLIGHT_SURFACE_CHECK=side in tools/flight.sh). Two runs' files are
     * compared to prove a change to how the surface is made (worldgen/SurfaceAside) leaves the land the same block for block;
     * a chunk whose biomes differ between two runs is Minecraft's own (a spot on the exact edge of two biomes may read as
     * either, BUGS 649), one whose blocks differ over the same biomes is a fault.
     */
    private static void surfaceCheck(ServerLevel level, int side) {
        StringBuilder out = new StringBuilder();
        int cx0 = (start.getX() >> 4) - 40 - side, cz0 = (start.getZ() >> 4) - 40 - side;
        for (int i = 0; i < side; i++) {
            for (int k = 0; k < side; k++) {
                net.minecraft.world.level.chunk.ChunkAccess chunk = level.getChunkSource().getChunk(cx0 + i, cz0 + k,
                        net.minecraft.world.level.chunk.status.ChunkStatus.SURFACE, true);
                long blocks = 1125899906842597L, biomes = 1125899906842597L;
                for (net.minecraft.world.level.chunk.LevelChunkSection section : chunk.getSections()) {
                    for (int y = 0; y < 16; y++) {
                        for (int z = 0; z < 16; z++) {
                            for (int x = 0; x < 16; x++) {
                                blocks = blocks * 31 + net.minecraft.world.level.block.Block.getId(section.getBlockState(x, y, z));
                            }
                        }
                    }
                    for (int y = 0; y < 4; y++) {
                        for (int z = 0; z < 4; z++) {
                            for (int x = 0; x < 4; x++) {
                                biomes = biomes * 31 + section.getNoiseBiome(x, y, z).unwrapKey().map(key -> key.location().hashCode()).orElse(0);
                            }
                        }
                    }
                }
                out.append(cx0 + i).append(' ').append(cz0 + k).append(' ').append(chunk.getPersistedStatus()).append(' ')
                        .append(Long.toHexString(blocks)).append(' ').append(Long.toHexString(biomes)).append('\n');
            }
        }
        try {
            java.nio.file.Files.writeString(java.nio.file.Path.of("surface-check.txt"), out);
        } catch (java.io.IOException e) {
            ColonyFrameworkMod.LOGGER.warn("[flight] the surface check was not written: {}", e.toString());
        }
        ColonyFrameworkMod.LOGGER.info("[flight] surface check: {} chunks summed into surface-check.txt", side * side);
    }

    /**
     * The land check (FLIGHT_LAND_CHECK=side in tools/flight.sh, from FLIGHT_FROM): a square of side by side chunks made
     * whole, their features one chunk after another in a fixed order (what a feature lays depends on which neighbour went
     * first), and everything the makers left in each summed into one line of {@code land-check.txt}: blocks, biomes, the
     * heights, the water left to flow, the mobs and block entities laid. Two runs' files compared prove a change to how
     * land is made leaves it the same block for block. The report says what a chunk cost, in processor time of the whole
     * game (every thread) and in waiting. (A chunk with a wild bee's nest may differ between two runs of the same code:
     * Minecraft picks its side of the tree with dice of its own, not the world's.) To see what differs in a chunk, write its
     * "x z" as a line of {@code land-dump-of.txt} beside the run's folder: its blocks are written out in {@code land-dump.txt}.
     */
    private static void landCheck(ServerLevel level, int side) {
        var source = level.getChunkSource();
        int cx0 = start.getX() >> 4, cz0 = start.getZ() >> 4; // (the spawn's own chunks made meanwhile may differ between two runs: which neighbour went first)
        var os = (com.sun.management.OperatingSystemMXBean) java.lang.management.ManagementFactory.getOperatingSystemMXBean();
        // A strip beside the square first, so that Java has compiled the code before the clock starts.
        for (int i = 0; i < 12 * side; i++) {
            source.getChunk(cx0 + i % side, cz0 - 40 - i / side, net.minecraft.world.level.chunk.status.ChunkStatus.FEATURES, true);
        }
        long cpu = os.getProcessCpuTime(), wall = System.nanoTime();
        for (int i = 0; i < side; i++) {
            for (int k = 0; k < side; k++) {
                source.getChunk(cx0 + i, cz0 + k, net.minecraft.world.level.chunk.status.ChunkStatus.FEATURES, true);
            }
        }
        cpu = os.getProcessCpuTime() - cpu;
        wall = System.nanoTime() - wall;
        StringBuilder out = new StringBuilder(), named = new StringBuilder(); // (named: the block entities by name, to tell what differs)
        java.util.TreeMap<String, Integer> lands = new java.util.TreeMap<>();
        for (int i = 0; i < side; i++) {
            for (int k = 0; k < side; k++) {
                var chunk = source.getChunk(cx0 + i, cz0 + k, net.minecraft.world.level.chunk.status.ChunkStatus.FEATURES, true);
                long blocks = 1125899906842597L, biomes = blocks, heights = blocks, flows = blocks, things = blocks;
                for (net.minecraft.world.level.chunk.LevelChunkSection section : chunk.getSections()) {
                    for (int at = 0; at < 4096; at++) {
                        blocks = blocks * 31 + net.minecraft.world.level.block.Block.getId(section.getBlockState(at & 15, at >> 8, at >> 4 & 15));
                    }
                    for (int at = 0; at < 64; at++) {
                        String biome = section.getNoiseBiome(at & 3, at >> 4, at >> 2 & 3).unwrapKey().map(key -> key.location().toString()).orElse("");
                        biomes = biomes * 31 + biome.hashCode();
                    }
                }
                for (var height : chunk.getHeightmaps()) {
                    for (long word : height.getValue().getRawData()) {
                        heights = heights * 31 + word;
                    }
                }
                for (var list : chunk.getPostProcessing()) {
                    flows = flows * 31 + (list == null ? 0 : list.hashCode());
                }
                for (BlockPos pos : new java.util.TreeSet<>(chunk.getBlockEntitiesPos())) {
                    things = things * 31 + pos.hashCode();
                    named.append(cx0 + i).append(' ').append(cz0 + k).append(' ').append(chunk.getBlockState(pos)).append(' ').append(pos.toShortString()).append('\n');
                }
                if (chunk instanceof net.minecraft.world.level.chunk.ProtoChunk proto) {
                    for (var mob : proto.getEntities()) {
                        things = things * 31 + mob.getString("id").hashCode();
                    }
                }
                lands.merge(level.getBiome(new BlockPos((cx0 + i) * 16 + 8, 400, (cz0 + k) * 16 + 8)).unwrapKey().map(key -> key.location().toString()).orElse("?"), 1, Integer::sum);
                out.append(cx0 + i).append(' ').append(cz0 + k);
                for (long sum : new long[] {blocks, biomes, heights, flows, things}) {
                    out.append(' ').append(Long.toHexString(sum));
                }
                out.append('\n');
            }
        }
        java.nio.file.Path wanted = java.nio.file.Path.of("..", "land-dump-of.txt");
        if (Files.exists(wanted)) {
            StringBuilder dump = new StringBuilder();
            try {
                for (String line : Files.readAllLines(wanted)) {
                    String[] xz = line.trim().split(" ");
                    var chunk = source.getChunk(Integer.parseInt(xz[0]), Integer.parseInt(xz[1]), net.minecraft.world.level.chunk.status.ChunkStatus.FEATURES, true);
                    BlockPos corner = chunk.getPos().getWorldPosition();
                    for (BlockPos pos : BlockPos.betweenClosed(corner.atY(level.getMinBuildHeight()), corner.offset(15, level.getMaxBuildHeight() - 1, 15))) {
                        dump.append(pos.toShortString()).append(' ').append(chunk.getBlockState(pos)).append('\n');
                    }
                }
                Files.writeString(java.nio.file.Path.of("land-dump.txt"), dump);
            } catch (IOException e) {
                ColonyFrameworkMod.LOGGER.warn("[flight] the blocks were not written out: {}", e.toString());
            }
        }
        String cost = String.format("[flight] land check: %d chunks from chunk %d %d, %.2f ms of processor time and %.2f ms of waiting a chunk; lands at the top %s",
                side * side, cx0, cz0, cpu / 1e6 / (side * side), wall / 1e6 / (side * side), lands);
        try {
            Files.writeString(java.nio.file.Path.of("land-check.txt"), out);
            Files.writeString(java.nio.file.Path.of("land-things.txt"), named);
        } catch (IOException e) {
            ColonyFrameworkMod.LOGGER.warn("[flight] the land check was not written: {}", e.toString());
        }
        ColonyFrameworkMod.LOGGER.info(cost);
    }

    /** A field by name, of the class or one it extends, opened. */
    private static java.lang.reflect.Field field(Class<?> type, String name) throws NoSuchFieldException {
        for (Class<?> c = type; c != null; c = c.getSuperclass()) {
            try {
                java.lang.reflect.Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                return f;
            } catch (NoSuchFieldException e) {
                // (look in the class it extends)
            }
        }
        throw new NoSuchFieldException(type.getName() + "." + name);
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        if (SECONDS <= 0) {
            return;
        }
        server = event.getServer();
        ServerLevel level = server.overworld();
        start = level.getSharedSpawnPos();
        String from = System.getProperty("antcolonies.flight.from"); // "x,z": fly from there (FLIGHT_FROM in tools/flight.sh)
        if (from != null && from.contains(",")) {
            String[] xz = from.split(",");
            start = new BlockPos(Integer.parseInt(xz[0].trim()), start.getY(), Integer.parseInt(xz[1].trim()));
        } else if (from != null && from.startsWith("#")) { // (or a tag of structures, as #minecraft:village: the nearest one)
            BlockPos found = level.findNearestMapStructure(net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.STRUCTURE,
                    net.minecraft.resources.ResourceLocation.parse(from.substring(1))), start, 100, false);
            if (found != null) {
                start = new BlockPos(found.getX() - 160, start.getY(), found.getZ() - 160);
            }
            ColonyFrameworkMod.LOGGER.info("[flight] the nearest {}: {}", from, found == null ? "none" : found.toShortString());
        } else if (from != null && from.contains(":")) { // (or a land's name: the nearest of it to the spawn)
            var land = net.minecraft.resources.ResourceLocation.parse(from);
            var found = level.findClosestBiome3d(b -> b.is(land), start, 6400, 32, 64);
            if (found != null) {
                start = new BlockPos(found.getFirst().getX(), start.getY(), found.getFirst().getZ());
            }
            ColonyFrameworkMod.LOGGER.info("[flight] the nearest {}: {}", from, found == null ? "none within 6400 blocks" : found.getFirst().toShortString());
        }
        int check = Integer.getInteger("antcolonies.flight.surfaceCheck", 0);
        if (check > 0) {
            surfaceCheck(level, check);
        }
        int land = Integer.getInteger("antcolonies.flight.landCheck", 0);
        if (land > 0) {
            String other = System.getProperty("antcolonies.flight.landOf"); // (another dimension's land, as minecraft:the_nether)
            landCheck(other == null ? level : server.getLevel(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,
                    net.minecraft.resources.ResourceLocation.parse(other))), land);
        }
        int tickets = Integer.getInteger("antcolonies.flight.tickets", 0);
        if (tickets > 0) {
            // A measuring switch (FLIGHT_TICKETS in tools/flight.sh): Minecraft lets a world have only 4 chunks of a player's
            // view "in the making" at once (DistanceManager's player ticket throttler); this many in their place, to see
            // how far that limit, and not the work, sets the pace of new land.
            try {
                Object map = level.getChunkSource().chunkMap;
                Object manager = field(map.getClass(), "distanceManager").get(map);
                Object sorter = field(manager.getClass(), "ticketThrottler").get(manager);
                for (Object queue : ((java.util.Map<?, ?>) field(sorter.getClass(), "queues").get(sorter)).values()) {
                    field(queue.getClass(), "maxTasks").setInt(queue, tickets);
                }
                ColonyFrameworkMod.LOGGER.info("[flight] chunks of a player's view in the making at once: {} (Minecraft's own: 4)", tickets);
            } catch (ReflectiveOperationException | RuntimeException e) {
                ColonyFrameworkMod.LOGGER.warn("[flight] the tickets switch did not take: {}", e.toString());
            }
        }
        startNanos = System.nanoTime();
        ColonyFrameworkMod.LOGGER.info("[flight] from {} east at {} blocks a second, view {}, for {} s", start.toShortString(), SPEED, VIEW, SECONDS);
    }

    @SubscribeEvent
    public static void onTick(ServerTickEvent.Post event) {
        if (server == null || done) {
            return;
        }
        long[] times = server.getTickTimesNanos();
        long last = times[Math.floorMod(server.getTickCount() - 1, times.length)];
        tickNanosSum += last;
        ticks++;
        worstTickNanos = Math.max(worstTickNanos, last);
        double t = (System.nanoTime() - startNanos) / 1e9;
        ServerLevel level = server.overworld();
        if (STAND) {
            stand(level, t);
            return;
        }
        // (With no real player a world stops ticking its animals and blocks after 15 s, and the flight then saw none of the
        // freezes they make at the edge of new land: BUGS 183 hid from it so.)
        level.resetEmptyTime();
        int x = start.getX() + (int) Math.round(SPEED * t);
        ChunkPos at = new ChunkPos(x >> 4, start.getZ() >> 4);
        if (!at.equals(held)) {
            if (held != null) {
                level.getChunkSource().removeRegionTicket(TicketType.PLAYER, held, VIEW, held);
            }
            level.getChunkSource().addRegionTicket(TicketType.PLAYER, at, VIEW, at);
            held = at;
        }
        int second = (int) t;
        if (second != lastSecond) {
            lastSecond = second;
            madeBy.add(made);
            double shown = shown(level, at);
            shownSum += shown;
            shownLeast = Math.min(shownLeast, shown);
            seconds.add(String.format("  %3d s: x %d, %.0f%% of the land in view made, stalls so far %d", second, x, shown * 100,
                    StallWatch.STALLS.get()));
        }
        if (t >= SECONDS) {
            finish(level, x);
        }
    }

    private static void hold(ServerLevel level, ChunkPos at) {
        if (!at.equals(held)) {
            if (held != null) {
                level.getChunkSource().removeRegionTicket(TicketType.PLAYER, held, VIEW, held);
            }
            level.getChunkSource().addRegionTicket(TicketType.PLAYER, at, VIEW, at);
            held = at;
        }
    }

    /** The stand's stages (see {@link #STAND}): 0 the spawn's land, 1 the colony's land, 2 settling, 3 measuring. */
    private static void stand(ServerLevel level, double t) {
        BlockPos at = standAt == null ? start : standAt;
        if (PLAYER) {
            if (real == null) {
                server.getPlayerList().setViewDistance(VIEW);
                server.getPlayerList().setSimulationDistance(Integer.getInteger("antcolonies.flight.simulation", 20));
                level.getChunk(start);
                start = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, start).above(2);
                standAt = start;
                real = new StandPlayer(server, start.getX() + 0.5, start.getY(), start.getZ() + 0.5, VIEW);
                standStage = 1;
                held = new ChunkPos(start);
            }
            real.tick();
        } else {
            hold(level, new ChunkPos(at));
        }
        level.resetEmptyTime(); // (a world with no real player stops ticking its mobs after 15 s: the insects must live here)
        // (Only asked while waiting for land: asked every tick it would be part of what is measured.)
        boolean made = standStage <= 1 && (shown(level, held) >= 1.0 || t - stageSince > LAND_WAIT);
        if (standStage == 0 && made) {
            com.antcolonies.colony.Colony nearest = null;
            for (com.antcolonies.colony.Colony colony : com.antcolonies.colony.ColonyManager.get(level).getColonies()) {
                if (nearest == null || colony.getCenter().distSqr(start) < nearest.getCenter().distSqr(start)) {
                    nearest = colony;
                }
            }
            if (nearest == null && t - stageSince < 60) {
                return; // (the new land's colonies are put in a moment after their land)
            }
            standAt = nearest == null ? start : nearest.getCenter();
            // Six blocks from the nest's middle, a little above the ground: a player standing by the mound.
            int px = standAt.getX() + 6;
            int pz = standAt.getZ();
            int py = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, px, pz) + 2;
            com.antcolonies.colony.Watchers.setPretend(List.of(new net.minecraft.world.phys.Vec3(px + 0.5, py, pz + 0.5)));
            ColonyFrameworkMod.LOGGER.info("[flight] stand: at the {} colony at {} ({} colonies known), after {} s",
                    nearest == null ? "no" : nearest.getSpecies(), standAt.toShortString(),
                    com.antcolonies.colony.ColonyManager.get(level).getColonies().size(), (int) t);
            standStage = 1;
            stageSince = t;
        } else if (standStage == 1 && made) {
            ColonyFrameworkMod.LOGGER.info("[flight] stand: the land in view is made after {} s; settling {} s", (int) t, SETTLE);
            standStage = 2;
            stageSince = t;
        } else if (standStage == 2 && t - stageSince >= SETTLE) {
            ColonyFrameworkMod.LOGGER.info("[flight] stand: measuring for {} s", SECONDS);
            com.antcolonies.debug.Perf.startSession();
            if (PARTS) {
                parts = TickParts.start(server);
            }
            tickNanosSum = 0;
            ticks = 0;
            worstTickNanos = 0;
            standStage = 3;
            stageSince = t;
        } else if (standStage == 3 && t - stageSince < SECONDS) {
            if (VISITS) {
                visit(t - stageSince);
            }
            if (AB) {
                ab();
            }
        } else if (standStage == 3) {
            done = true;
            List<String> out = new ArrayList<>();
            out.addAll(visits);
            out.add(String.format("Stand: %d s at the colony at %s, view %d; %d colonies known in the world", SECONDS,
                    standAt.toShortString(), VIEW, com.antcolonies.colony.ColonyManager.get(level).getColonies().size()));
            out.add(String.format("Server tick: %.2f ms on average, worst %.0f ms (%d ticks)", tickNanosSum / 1e6 / Math.max(1, ticks),
                    worstTickNanos / 1e6, ticks));
            if (real != null) {
                java.util.Map<String, Integer> kinds = new java.util.TreeMap<>();
                level.getAllEntities().forEach(e -> kinds.merge(net.minecraft.world.entity.EntityType.getKey(e.getType()).toString(), 1, Integer::sum));
                out.add("Animals and things loaded at the end: " + kinds.values().stream().mapToInt(Integer::intValue).sum() + " " + kinds);
                out.add("Chunks loaded: " + level.getChunkSource().getLoadedChunksCount() + ", packets sent to the player: " + real.packets);
            }
            if (AB) {
                List<String> names = new ArrayList<>(SWITCHES.keySet());
                names.add("all of them");
                for (int i = 0; i < names.size(); i++) {
                    double off = abNanos[i][0] / Math.max(1, abCount[i][0]) / 1e6, with = abNanos[i][1] / Math.max(1, abCount[i][1]) / 1e6;
                    out.add(String.format("  %-28s %6.2f ms a tick without, %6.2f with: %+.2f  (%d and %d ticks)", names.get(i), off, with, with - off,
                            abCount[i][0], abCount[i][1]));
                }
            }
            if (parts != null) {
                out.addAll(parts.report(0.01));
            }
            out.add(com.antcolonies.debug.Perf.sessionReport().replace("\n", System.lineSeparator()));
            write(out);
        }
    }

    /** One tick of {@link #AB} (at its end): the tick before is put down to what was on in it, and the coins are thrown for the next. */
    private static void ab() {
        int many = SWITCHES.size(), now = server.getTickCount();
        long all = (1L << many) - 1;
        if (abNanos == null) {
            abNanos = new double[many + 1][2];
            abCount = new long[many + 1][2];
            java.util.Arrays.fill(abWays, -1);
        }
        long was = abWays[Math.floorMod(now - 1, abWays.length)], took = server.getTickTimesNanos()[Math.floorMod(now - 1, 100)];
        if (was >= 0 && took < AB_LONGEST) {
            boolean whole = (was & AB_WHOLE) != 0;
            for (int i = whole ? many : 0; i < (whole ? many + 1 : many); i++) {
                int on = (int) (was >> i & 1);
                abNanos[i][on] += took;
                abCount[i][on]++;
            }
        }
        // (a tick in three is all on or all off, counted apart: the whole gain; the others are each by itself)
        long way = COIN.nextInt(3) > 0 ? COIN.nextLong() & all : AB_WHOLE | (COIN.nextBoolean() ? all | 1L << many : 0);
        abWays[Math.floorMod(now + 1, abWays.length)] = way;
        int i = 0;
        for (java.util.function.Consumer<Boolean> each : SWITCHES.values()) {
            each.accept((way >> i++ & 1) == 1);
        }
    }

    /**
     * The visits ({@code tools/flight.sh ... visits}; tick spikes, the coming-back tick): while measuring, the pretend
     * player is gone for {@link #VISIT_AWAY} s (the colony goes over to numbers) and back for {@link #VISIT_HERE} s, over
     * and over; each return's worst server tick in its first 5 s is noted, so the first return (code never run before)
     * can be told from the ones after.
     */
    static final boolean VISITS = Boolean.getBoolean("antcolonies.flight.visits");
    static final int VISIT_AWAY = 40;
    static final int VISIT_HERE = 20;
    private static final List<String> visits = new ArrayList<>();
    private static List<net.minecraft.world.phys.Vec3> visitEyes;
    private static boolean visitHere = true;
    private static double visitBackAt = -1;
    private static long visitWorst;
    private static int visitTicks;

    private static void visit(double since) {
        if (visitEyes == null) {
            visitEyes = com.antcolonies.colony.Watchers.pretend();
        }
        boolean here = since % (VISIT_AWAY + VISIT_HERE) >= VISIT_AWAY;
        if (here != visitHere) {
            visitHere = here;
            com.antcolonies.colony.Watchers.setPretend(here ? visitEyes : List.of());
            if (here) {
                visitBackAt = since;
                visitWorst = 0;
                visitTicks = 0;
            }
        }
        if (visitBackAt >= 0) {
            long[] times = server.getTickTimesNanos();
            visitWorst = Math.max(visitWorst, times[Math.floorMod(server.getTickCount() - 1, times.length)]);
            visitTicks++;
            if (since - visitBackAt >= 5) {
                String line = String.format("[flight] visit %d: back at %.0f s, worst tick of the next 5 s %.1f ms (%d ticks)",
                        visits.size() + 1, visitBackAt, visitWorst / 1e6, visitTicks);
                visits.add(line);
                ColonyFrameworkMod.LOGGER.info(line);
                visitBackAt = -1;
            }
        }
    }

    private static void write(List<String> out) {
        String text = String.join(System.lineSeparator(), out);
        ColonyFrameworkMod.LOGGER.info("[flight] done{}{}", System.lineSeparator(), text);
        try {
            Files.writeString(server.getServerDirectory().resolve("flight-report.txt"), text + System.lineSeparator(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            ColonyFrameworkMod.LOGGER.warn("[flight] could not write the report", e);
        }
        server.halt(false);
    }

    /** The share of the chunks in view (round the pretend player, as far as it sees) that are made and loaded. */
    private static double shown(ServerLevel level, ChunkPos at) {
        int all = 0;
        int made = 0;
        for (int dx = -VIEW; dx <= VIEW; dx++) {
            for (int dz = -VIEW; dz <= VIEW; dz++) {
                all++;
                if (com.antcolonies.colony.LandReady.chunk(level, at.x + dx, at.z + dz)) {
                    made++;
                }
            }
        }
        return made / (double) all;
    }

    private static void finish(ServerLevel level, int x) {
        done = true;
        List<String> out = new ArrayList<>();
        out.add(String.format("Flight: %d s east from %s at %.1f blocks a second, view %d: %d blocks flown",
                SECONDS, start.toShortString(), SPEED, VIEW, x - start.getX()));
        out.add(String.format("Land in view made: %.0f%% on average, %.0f%% at the least", shownSum / Math.max(1, seconds.size()) * 100,
                shownLeast * 100));
        out.add(String.format("Server tick: %.1f ms on average, worst %.0f ms (%d ticks; 50 ms is the game's own pace)",
                tickNanosSum / 1e6 / Math.max(1, ticks), worstTickNanos / 1e6, ticks));
        // How fast new land is made: the whole flight, and its second half alone (Java has warmed up by then)
        int half = madeBy.size() / 2;
        out.add(String.format("New chunks made: %d, %.1f a second; in the second half %.1f a second (surfaces built on the spare threads: " + com.antcolonies.worldgen.SurfaceAside.built() + ")", made, made / (double) Math.max(1, SECONDS),
                (made - (madeBy.isEmpty() ? 0 : madeBy.get(half))) / (double) Math.max(1, madeBy.size() - half)));
        out.add(String.format("Stalls (a tick over %d ms): %d, %d ms in all, longest %d ms", StallWatch.STALL_MS,
                StallWatch.STALLS.get(), StallWatch.STALL_TOTAL_MS.get(), StallWatch.STALL_LONGEST_MS.get()));
        synchronized (StallWatch.SEEN) {
            for (String s : StallWatch.SEEN) {
                out.add("  " + s);
            }
        }
        out.add("Each second:");
        out.addAll(seconds);
        String text = String.join(System.lineSeparator(), out);
        ColonyFrameworkMod.LOGGER.info("[flight] done{}{}", System.lineSeparator(), text);
        try {
            Files.writeString(server.getServerDirectory().resolve("flight-report.txt"), text + System.lineSeparator(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            ColonyFrameworkMod.LOGGER.warn("[flight] could not write the report", e);
        }
        server.halt(false);
    }
}

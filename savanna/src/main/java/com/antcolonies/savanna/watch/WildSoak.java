package com.antcolonies.savanna.watch;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;

import com.antcolonies.animal.HasLife;
import com.antcolonies.colony.LandReady;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.BuffaloEntity;
import com.antcolonies.savanna.animal.ImpalaEntity;
import com.antcolonies.savanna.animal.LandShares;
import com.antcolonies.savanna.animal.LionEntity;
import com.antcolonies.savanna.animal.RemainsEntity;
import com.antcolonies.savanna.animal.RockPythonEntity;
import com.antcolonies.savanna.animal.WarthogEntity;
import com.antcolonies.savanna.registry.SavannaEntities;
import com.antcolonies.savanna.worldgen.BigSavanna;
import com.antcolonies.savanna.worldgen.SiteBiomes;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * The wildlife count ({@code tools/wild_soak.sh}; the user, 2026-12-21: "start counting the hunts, kills, births and
 * deaths"): a headless server makes a new normal world, keeps a patch of one land loaded where lions, buffalo and impala
 * were laid (on the deadwood flats: impala), and runs the game flat out for {@code antcolonies.wildSoak} game days with no
 * player, counting every hunt, kill, birth and death of the big animals. The live land is {@link #SIDE} blocks a side, so a
 * hungry hunter within 96 blocks of the middle looks 200 blocks round it ({@code docs/plans/real-hunger.md}) over live land
 * alone, and few walk out of it (land round a player at Minecraft's usual distance: some 400 a side, so there are more prides
 * and herds here than one player has about him; the animals the spawner sends are one player's). Who hunted what is
 * {@link WildHunts}.
 *
 * <p>Minecraft spawns nothing where no player is, so the animals its spawner would keep round a player ({@link #SENT}) are
 * put down by their own spawn rules at the start and filled up to that number each morning; how many had to be sent is
 * counted, as those are not births.
 *
 * <p>In the game folder: {@code wild-soak.txt} (every event as it happens), {@code wild-soak-table.txt} (the summary so far,
 * new each morning, so a server that stops early has one too) and at the end {@code wild-soak-report.txt}, then it stops.
 */
@EventBusSubscriber(modid = SavannaMod.MODID)
public final class WildSoak {
    static final int DAYS = Integer.getInteger("antcolonies.wildSoak", 0);
    /** The land the patch is in. */
    private static final String LAND = System.getProperty("antcolonies.wildSoak.land", "antcolonies:dry_savanna");
    private static final boolean FLATS = LAND.equals("antcolonies:deadwood_flats");
    /** The patch animals are put down in: so many chunks each way (10: 21 by 21 chunks); the live land goes this many further. */
    static final int CHUNKS = 10, MARGIN = 8;
    /** The live land (its animals tick), blocks a side. */
    static final int SIDE = ((CHUNKS + MARGIN) * 2 + 1) * 16;
    /** Places looked at for one with a pride, a buffalo herd and an impala herd; game ticks a place is given to be made. */
    static final int PLACES = 8, SETTLE = 1200;
    /** So many are found first, and the {@link #PLACES} with the most of their land round them are looked at, the best first. */
    private static final int FOUND = 60;
    /** Places are looked for on this grid (blocks) out to here from the spawn, this far apart, wholly in their land this far round. */
    private static final int STEP = 96, LOOK = 9000, APART = 500, PURE = 104;
    static final float TICK_RATE = 1000.0F;

    /** The animals counted. */
    private static final Set<String> COUNTED = Set.of("buffalo", "lion", "lioness", "lion_cub", "impala", "warthog", "gemsbok", "scrub_hare",
            "cheetah", "spotted_hyena", "vulture", "african_rock_python", "martial_eagle", "martial_eagle_chick", "crocodile", "monitor",
            "hippo", "otter", "leopard_tortoise", "honey_badger");

    private static MinecraftServer server;
    private static boolean done, running, putting, takeAnyway, centred;
    private static final List<BlockPos> places = new ArrayList<>();
    private static int place = -1, best, bestScore = -1;
    private static BlockPos site;
    private static long loadingSince, start, end, last;
    private static RandomSource random;
    private static final List<String> lines = new ArrayList<>();
    /** Those that came into the world since the last look (their age is set by then), and those that died (gone for that reason). */
    private static final List<Mob> joined = new ArrayList<>();
    private static final Map<UUID, Boolean> died = new HashMap<>();
    private static double msSum;
    private static int msN;

    private WildSoak() {
    }

    static boolean running() {
        return running && !done;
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
        find(level);
        if (places.isEmpty()) {
            note(level, "no place in " + LAND + " found");
            finish(level);
            return;
        }
        nextPlace(level);
    }

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (server == null || done || !(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD
                || level.getGameTime() % 20 != 0) {
            return;
        }
        try {
            if (running) {
                run(level);
            } else {
                settle(level);
            }
        } catch (RuntimeException e) {
            SavannaMod.LOGGER.error("[wild-soak] failed", e);
            note(level, "THE COUNT FAILED: " + e);
            finish(level);
        }
    }

    // ---------------------------------------------------------------- finding a place

    private static void find(ServerLevel level) {
        BiomeSource biomes = level.getChunkSource().getGenerator().getBiomeSource();
        Climate.Sampler sampler = level.getChunkSource().randomState().sampler();
        BlockPos spawn = level.getSharedSpawnPos();
        for (int ring = 0; ring * STEP <= LOOK && places.size() < FOUND; ring++) {
            for (int dx = -ring; dx <= ring; dx++) {
                for (int dz = -ring; dz <= ring; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != ring || places.size() >= FOUND) {
                        continue;
                    }
                    int x = (spawn.getX() + dx * STEP) >> 4 << 4 | 8, z = (spawn.getZ() + dz * STEP) >> 4 << 4 | 8;
                    BlockPos at = new BlockPos(x, 64, z);
                    if (isLand(biomes, sampler, x, z) && places.stream().noneMatch(p -> p.closerThan(at, APART))
                            && isLand(biomes, sampler, x + PURE, z) && isLand(biomes, sampler, x - PURE, z)
                            && isLand(biomes, sampler, x, z + PURE) && isLand(biomes, sampler, x, z - PURE)
                            && BigSavanna.livesAt(biomes, sampler, x, z)) {
                        places.add(at);
                    }
                }
            }
        }
        Map<BlockPos, Integer> share = new HashMap<>();
        places.forEach(p -> share.put(p, share(biomes, sampler, p)));
        places.sort(java.util.Comparator.comparingInt((BlockPos p) -> -share.get(p)));
        if (places.size() > PLACES) {
            places.subList(PLACES, places.size()).clear();
        }
    }

    /** How much of the live land round a place is the land asked for, in 100. */
    private static int share(BiomeSource biomes, Climate.Sampler sampler, BlockPos at) {
        int mine = 0, looks = 0;
        for (int x = 8 - SIDE / 2; x < SIDE / 2; x += 32) {
            for (int z = 8 - SIDE / 2; z < SIDE / 2; z += 32) {
                looks++;
                mine += isLand(biomes, sampler, at.getX() + x, at.getZ() + z) ? 1 : 0;
            }
        }
        return mine * 100 / looks;
    }

    private static boolean isLand(BiomeSource biomes, Climate.Sampler sampler, int x, int z) {
        return SiteBiomes.at(biomes, sampler, x, z).unwrapKey().map(k -> k.location().toString().equals(LAND)).orElse(false);
    }

    private static void nextPlace(ServerLevel level) {
        if (site != null) {
            hold(level, false);
        }
        place++;
        site = places.get(place);
        loadingSince = level.getGameTime();
        hold(level, true);
        SavannaMod.LOGGER.info("[wild-soak] place {}: {}, land loading", place + 1, site.toShortString());
    }

    private static void settle(ServerLevel level) {
        if (level.getGameTime() - loadingSince < SETTLE) {
            return;
        }
        List<Mob> all = animals(level);
        int lions = count(all, "lioness"), buffalo = count(all, "buffalo"), impala = count(all, "impala");
        int score = FLATS ? impala >= 6 ? 14 : impala    // (no lions or buffalo live there)
                : Math.min(lions, 2) * 2 + Math.min(buffalo, 4) + Math.min(impala, 6);
        SavannaMod.LOGGER.info("[wild-soak] place {} at {}: {} lionesses, {} buffalo, {} impala", place + 1, site.toShortString(), lions, buffalo, impala);
        if (score > bestScore) {
            bestScore = score;
            best = place;
        }
        if (score < 14 && !takeAnyway && !centred) {
            if (place + 1 >= places.size()) {
                takeAnyway = true;
                place = best - 1;
            }
            nextPlace(level);
            return;
        }
        if (!centred) {
            // round a pride's den, or the lions walk out of the live land and stand still there (the first count, 2026-12-21:
            // three prides of six did, a day in)
            centred = true;
            BlockPos den = FLATS ? null : all.stream().filter(m -> m instanceof LionEntity l && l.den() != null).map(m -> ((LionEntity) m).den())
                    .min(java.util.Comparator.comparingDouble(d -> d.distSqr(site.atY(d.getY())))).orElse(null);
            if (den != null) {
                hold(level, false);
                site = new BlockPos(den.getX(), 64, den.getZ());
                loadingSince = level.getGameTime();
                hold(level, true);
                return;
            }
        }
        joined.clear();
        start = level.getGameTime();
        last = level.getDayTime();
        end = start + DAYS * 24000L;
        running = true;
        note(level, String.format(Locale.ROOT, "Place %d at %s, live land %d blocks a side, %d in 100 of it %s; %d game days", place + 1, site.toShortString(),
                SIDE, share(level.getChunkSource().getGenerator().getBiomeSource(), level.getChunkSource().randomState().sampler(), site), LAND, DAYS));
        send(level);
        WildHunts.start(animals(level));
        census(level, "start", true);
    }

    // ---------------------------------------------------------------- the spawner's part

    private record Sent(EntityType<? extends Mob> type, int most, int groupMin, int groupMax) {
    }

    /**
     * What the spawner keeps round a player, how many (their groups' caps) and how many come together (their spawn lists).
     * Which of them live in this land is {@link #livesHere}; one hyena brings her clan.
     */
    private static List<Sent> sent() {
        return List.of(new Sent(SavannaEntities.SCRUB_HARE.get(), 8, 1, 1), new Sent(SavannaEntities.CHEETAH.get(), 1, 1, 1),
                new Sent(SavannaEntities.ROCK_PYTHON.get(), 2, 1, 1), new Sent(SavannaEntities.CROCODILE.get(), 3, 1, 1),
                new Sent(SavannaEntities.GEMSBOK.get(), 6, 2, 4), new Sent(SavannaEntities.SPOTTED_HYENA.get(), 2, 1, 1),
                new Sent(SavannaEntities.VULTURE.get(), 2, 2, 4));
    }

    /** What the spawner's lists of each land say: it lives there, and there is room for one more by its land's share. */
    private static boolean livesHere(ServerLevel level, EntityType<?> type, BlockPos at) {
        String name = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(type).getPath();
        return !LandShares.kinds().contains(name) || LandShares.lives(type, level.getBiome(at)) && LandShares.room(type, level, at);
    }

    private static void send(ServerLevel level) {
        putting = true;
        int r = CHUNKS * 16;
        for (Sent s : sent()) {
            String name = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(s.type).getPath();
            int have = count(animals(level), name);
            BlockPos group = null;                           // where the group being put down stands, and how many are to come yet
            int more = 0;
            for (int tries = 0, near = 0; tries < 1500 && (have < s.most || more > 0); tries++) {
                if (more > 0 && ++near > 60) {
                    more = 0;                                // (no room for the rest of it there)
                    continue;
                }
                int x = more > 0 ? group.getX() + random.nextInt(11) - 5 : site.getX() + random.nextInt(2 * r + 1) - r;
                int z = more > 0 ? group.getZ() + random.nextInt(11) - 5 : site.getZ() + random.nextInt(2 * r + 1) - r;
                BlockPos at = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
                if (name.equals("crocodile")) {
                    at = at.below();
                }
                if (!LandReady.at(level, at) || !livesHere(level, s.type, at) || !SpawnPlacements.isSpawnPositionOk(s.type, level, at)
                        || !SpawnPlacements.checkSpawnRules(s.type, level, MobSpawnType.NATURAL, at, random)) {
                    continue;
                }
                if (s.type.spawn(level, at, MobSpawnType.NATURAL) != null) {
                    if (more > 0) {
                        more--;
                    } else {
                        group = at;
                        near = 0;
                        more = s.groupMin + random.nextInt(s.groupMax - s.groupMin + 1) - 1;
                    }
                    int now = count(animals(level), name);
                    WildTally.add(name + " | sent by the spawner", now - have);
                    have = now;
                }
            }
        }
        putting = false;
    }

    // ---------------------------------------------------------------- running

    private static void run(ServerLevel level) {
        long now = level.getDayTime();
        msSum += server.getAverageTickTimeNanos() / 1e6;
        msN++;
        for (Mob m : joined) {
            boolean young = m instanceof HasLife h && !h.life().stage().grown();
            WildTally.add(WildTally.name(m) + (young ? " | born" : " | came grown"), 1);
        }
        joined.clear();
        if (Math.floorDiv(now, 24000L) > Math.floorDiv(last, 24000L)) {
            census(level, "6:00", false);
            send(level);
            write("wild-soak-table.txt", summary(level), false);
        }
        last = now;
        if (level.getGameTime() >= end) {
            census(level, "end", true);
            finish(level);
        }
    }

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (DAYS > 0 && running() && !putting && !event.loadedFromDisk() && !event.getLevel().isClientSide
                && event.getEntity() instanceof Mob m && counted(m)) {
            joined.add(m);
        }
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (DAYS <= 0 || !running() || event.getEntity().level().isClientSide || !counted(event.getEntity())) {
            return;
        }
        LivingEntity dead = event.getEntity();
        if (died.put(dead.getUUID(), true) != null) {
            return;
        }
        DamageSource source = event.getSource();
        Entity by = source.getEntity() != null ? source.getEntity() : dead.getKillCredit();
        gone(dead, by, by != null ? "killed by " + WildTally.name(by) : "died of " + source.getMsgId());
    }

    /** One gone: counted, a line of its own, and a kill or a hunter lost for the summary. */
    private static void gone(LivingEntity e, Entity killer, String why) {
        WildTally.add(WildTally.name(e) + " | " + why, 1);
        WildHunts.gone(WildTally.name(e), killer == null ? null : WildTally.name(killer), why);
        note((ServerLevel) e.level(), "- " + who(e) + " " + why + " at " + e.blockPosition().toShortString());
    }

    /**
     * One that goes without dying: swallowed whole, carried off, or put away by the game; or killed in a two-animal scene,
     * which ends with its carcass in its place and no death told: then the hunter at it has killed it.
     */
    @SubscribeEvent
    public static void onLeave(EntityLeaveLevelEvent event) {
        Entity e = event.getEntity();
        if (DAYS <= 0 || !running() || event.getLevel().isClientSide || !counted(e) || died.containsKey(e.getUUID())
                || e.getRemovalReason() == null || !e.getRemovalReason().shouldDestroy()) {
            return;
        }
        died.put(e.getUUID(), true);
        LivingEntity gone = (LivingEntity) e;
        if (!e.level().getEntitiesOfClass(RemainsEntity.class, e.getBoundingBox().inflate(1.5), r -> r.carcass() && r.tickCount < 5).isEmpty()) {
            Entity hunter = e.level().getEntitiesOfClass(Mob.class, e.getBoundingBox().inflate(6.0), m -> m.isAlive() && WildHunts.HUNTERS.contains(WildTally.name(m)))
                    .stream().min(java.util.Comparator.comparingDouble(e::distanceToSqr)).orElse(null);
            if (hunter != null) {
                gone(gone, hunter, "killed by " + WildTally.name(hunter));
                return;
            }
        }
        if (!e.level().getEntitiesOfClass(RockPythonEntity.class, e.getBoundingBox().inflate(6.0), y -> y.duet().on()).isEmpty()) {
            gone(gone, null, "swallowed by a python");
            return;
        }
        Entity by = gone.getLastHurtByMob();
        gone(gone, null, "vanished" + (by == null ? "" : ", last hurt by " + WildTally.name(by)));
    }

    // ---------------------------------------------------------------- counting

    private static boolean counted(Entity e) {
        return e.getType().builtInRegistryHolder().key().location().getNamespace().equals(SavannaMod.MODID) && COUNTED.contains(WildTally.name(e));
    }

    private static List<Mob> animals(ServerLevel level) {
        List<Mob> out = new ArrayList<>();
        for (Entity e : level.getAllEntities()) {
            if (e instanceof Mob m && m.isAlive() && counted(m)) {
                out.add(m);
            }
        }
        return out;
    }

    /** Whether it stands in the live land. */
    static boolean live(Mob m) {
        return ((ServerLevel) m.level()).isPositionEntityTicking(m.blockPosition());
    }

    private static int count(List<Mob> all, String name) {
        return (int) all.stream().filter(m -> WildTally.name(m).equals(name)).count();
    }

    private static String who(Entity e) {
        return WildTally.name(e) + (e instanceof HasLife h ? " (" + h.life().stage().name().toLowerCase(Locale.ROOT)
                + (h.life().isMale() ? " male)" : " female)") : "");
    }

    /** One line of how many there are; {@code herds}: and one of whose home is where. */
    private static void census(ServerLevel level, String when, boolean withHerds) {
        Map<String, int[]> n = new TreeMap<>();
        Map<String, int[]> herds = new TreeMap<>();
        StringBuilder out = new StringBuilder();
        int still = 0;
        for (Mob m : animals(level)) {
            boolean grown = !(m instanceof HasLife h) || h.life().stage().grown();
            n.computeIfAbsent(WildTally.name(m), k -> new int[2])[grown ? 0 : 1]++;
            BlockPos home = m instanceof ImpalaEntity i ? i.home() : m instanceof BuffaloEntity b ? b.home() : m instanceof WarthogEntity w ? w.home() : null;
            if (home != null) {
                herds.computeIfAbsent(WildTally.name(m) + " " + home.toShortString(), k -> new int[2])[grown ? 0 : 1]++;
            }
            if (!live(m)) {
                still++;
                if (WildHunts.HUNTERS.contains(WildTally.name(m))) {
                    out.append(' ').append(WildTally.name(m));
                }
            }
        }
        StringBuilder row = new StringBuilder("CENSUS ").append(when).append(':');
        n.forEach((k, v) -> row.append(' ').append(k).append(' ').append(v[0]).append('+').append(v[1]).append(','));
        note(level, row + String.format(Locale.ROOT, " (grown+young); %d outside the live land (hunters standing still there:%s); %.1f ms a tick", still, out.isEmpty() ? " none" : out, msN == 0 ? 0.0 : msSum / msN));
        msSum = msN = 0;
        if (!withHerds) {
            return;
        }
        StringBuilder h = new StringBuilder("  herds:");
        herds.forEach((k, v) -> h.append(' ').append(k).append(" = ").append(v[0]).append('+').append(v[1]).append(';'));
        note(level, h.toString());
    }

    // ---------------------------------------------------------------- the end

    /** The table of who hunted and killed what so far. */
    private static String summary(ServerLevel level) {
        return WildHunts.table(LAND.substring(LAND.indexOf(':') + 1), running ? (level.getGameTime() - start) / 24000.0 : 0.0, DAYS, SIDE, animals(level));
    }

    private static void finish(ServerLevel level) {
        StringBuilder out = new StringBuilder("Wildlife count, seed ").append(level.getSeed()).append(", ").append(LAND).append('\n');
        for (String l : lines) {
            out.append(l).append('\n');
        }
        out.append("TOTALS\n");
        WildTally.COUNTS.forEach((k, v) -> out.append("  ").append(k).append(" | ").append(v).append('\n'));
        out.append("  python hunts: ").append(RockPythonEntity.huntTally()).append('\n');
        String table = summary(level);
        out.append("SUMMARY\n").append(table);
        done = true;
        write("wild-soak-table.txt", table, false);
        write("wild-soak-report.txt", out.toString(), false);
        if (site != null) {
            hold(level, false);
        }
        SavannaMod.LOGGER.info("[wild-soak] done");
        server.halt(false);
    }

    private static void hold(ServerLevel level, boolean hold) {
        int cx = site.getX() >> 4, cz = site.getZ() >> 4, r = CHUNKS + MARGIN;
        for (int x = cx - r; x <= cx + r; x++) {
            for (int z = cz - r; z <= cz + r; z++) {
                level.setChunkForced(x, z, hold);
            }
        }
    }

    static void note(ServerLevel level, String row) {
        long day = level.getDayTime();
        String l = (running ? String.format(Locale.ROOT, "[day %.2f, %02d:%02d] ", (level.getGameTime() - start) / 24000.0,
                (int) ((day / 1000 + 6) % 24), (int) (day % 1000 * 60 / 1000)) : "") + row;
        lines.add(l);
        write("wild-soak.txt", l + System.lineSeparator(), true);
        SavannaMod.LOGGER.info("[wild-soak] {}", l);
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
            SavannaMod.LOGGER.error("[wild-soak] {} could not be written", name, e);
        }
    }
}

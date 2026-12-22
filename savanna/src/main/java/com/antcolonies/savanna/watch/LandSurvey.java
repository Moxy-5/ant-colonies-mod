package com.antcolonies.savanna.watch;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

import com.antcolonies.colony.GroundTop;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.Grazing;
import com.antcolonies.savanna.bee.FlowerSurvey;
import com.antcolonies.savanna.bee.Hive;
import com.antcolonies.savanna.bee.HiveBook;
import com.antcolonies.savanna.block.DryGrassBlock;
import com.antcolonies.savanna.block.TallDryGrassBlock;
import com.antcolonies.savanna.block.ground.Turf;
import com.antcolonies.savanna.registry.SavannaEntities;
import com.antcolonies.savanna.registry.SavannaTags;
import com.antcolonies.savanna.tree.TreeHoles;
import com.antcolonies.savanna.worldgen.BigSavanna;
import com.antcolonies.savanna.worldgen.SiteBiomes;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * The land survey (the animal lands' plan, {@code docs/plans/animal-lands.md}, step 1; {@code tools/land_survey.sh}): a
 * measure, on with {@code -Dantcolonies.landSurvey=<patches a land>}. A headless server on a new normal world finds a few
 * patches of each savanna land from the biome noise alone (round the spawn, out to {@link #LOOK} blocks), makes each
 * patch's land ({@link #CHUNKS} chunks each way round its middle), counts what an animal needs there, and lets it go
 * again. Every column is counted for the land (the biome) it stands in, so a patch that holds two lands feeds both.
 *
 * <p>Counted for each land: its ground (water, turf, earth a land animal may spawn on), its grass (fresh, which grazers
 * eat, and gold, which they do not), cover, shade, the bees' flower points, fruit, rotting wood, mud; how far its land
 * lies from water; every structure start (the trees, mounds, kopjes); every animal laid with the land; the spots each
 * kind of the land spawner's would be let to spawn on (its own spawn rule, a column in nine); and round every tree start
 * and every hive the flower points within the bees' reach and how far off the next tree stands.
 *
 * <p>It writes {@code land-survey.tsv} in the server's folder, a row a number ({@code land, what, number}) or a list
 * ({@code land, what, a b c}); {@code tools/land_survey.py} adds the servers' files up into the tables.
 */
@EventBusSubscriber(modid = SavannaMod.MODID)
public final class LandSurvey {
    /** Patches a land (0: the survey is off). */
    static final int PATCHES = Integer.getInteger("antcolonies.landSurvey", 0);
    /** A patch reaches this many chunks each way from its middle chunk (17 by 17 chunks, 272 blocks a side). */
    static final int CHUNKS = 8;
    /** How far from the spawn patches are looked for, a look every {@link #STEP} blocks, and how far two patches of a land keep apart. */
    static final int LOOK = 9000, STEP = 96, APART = 700;
    /** A patch's middle and the eight spots this far round it must be the one land (else fewer of them, when a land has too few such places). */
    static final int PURE = 104;
    /** Game ticks a patch's land is left to settle once it is all made (animals in, the hive book's waiting list done), and the longest wait in real seconds. */
    static final int SETTLE = 100, SETTLE_REAL = 60;
    /** Land this many blocks inside a patch is asked how far its water is (so that water this far off is in the patch). */
    static final int WATER_FAR = 96;

    private static final String[] LANDS = {"minecraft:savanna", "antcolonies:open_woodland", "antcolonies:savanna_floodplain", "antcolonies:dry_savanna",
            "antcolonies:deadwood_flats", "antcolonies:red_thornveld", "antcolonies:rocky_steppe"};
    private static final TagKey<Block> ROTTING = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "rhinoceros_beetle_wood"));
    /** Structure starts that are a tree's place (for the bees: flowers round it, the next tree). */
    private static final List<String> TREES = List.of("big_savanna_tree", "lone_savanna_tree", "thornveld_tree", "steppe_baobab", "shepherds_tree", "floodplain_fig");

    private record Patch(String land, BlockPos middle) {
    }

    private static MinecraftServer server;
    private static boolean done;
    private static final List<Patch> patches = new ArrayList<>();
    private static int at = -1;
    private static long madeAt = -1, madeReal;
    private static final Map<String, Long> sums = new TreeMap<>();
    private static final Map<String, List<String>> lists = new TreeMap<>();

    private LandSurvey() {
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        if (PATCHES <= 0) {
            return;
        }
        server = event.getServer();
        ServerLevel level = server.overworld();
        level.getGameRules().getRule(GameRules.RULE_SPAWN_CHUNK_RADIUS).set(0, server);
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server); // (only what the land itself lays is counted)
        try {
            find(level);
        } catch (RuntimeException e) {
            SavannaMod.LOGGER.error("[land-survey] failed looking for patches", e);
        }
        next(level);
    }

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (server == null || done || !(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD
                || level.getGameTime() % 10 != 0 || at < 0 || at >= patches.size()) {
            return;
        }
        try {
            Patch p = patches.get(at);
            if (!made(level, p)) {
                return;
            }
            if (madeAt < 0) {
                madeAt = level.getGameTime();
                madeReal = System.nanoTime();
                return;
            }
            boolean waiting = TreeHoles.get(level).pendingCount() > 0 || HiveBook.get(level).pendingCount() > 0;
            if (level.getGameTime() - madeAt < SETTLE || waiting && System.nanoTime() - madeReal < SETTLE_REAL * 1_000_000_000L) {
                return;
            }
            count(level, p);
            hold(level, p, false);
            next(level);
        } catch (RuntimeException e) {
            SavannaMod.LOGGER.error("[land-survey] failed", e);
            finish();
        }
    }

    // ---------------------------------------------------------------- the patches

    private static void find(ServerLevel level) {
        BiomeSource biomes = level.getChunkSource().getGenerator().getBiomeSource();
        Climate.Sampler sampler = level.getChunkSource().randomState().sampler();
        BlockPos spawn = level.getSharedSpawnPos();
        for (int want = 9; want >= 5 && !full(); want -= 2) {
            // (rings out from the spawn, so the nearest places are taken first)
            for (int ring = 0; ring * STEP <= LOOK && !full(); ring++) {
                for (int dx = -ring; dx <= ring; dx++) {
                    for (int dz = -ring; dz <= ring; dz++) {
                        if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) {
                            continue;
                        }
                        int x = (spawn.getX() + dx * STEP) >> 4 << 4 | 8, z = (spawn.getZ() + dz * STEP) >> 4 << 4 | 8;
                        String land = name(SiteBiomes.at(biomes, sampler, x, z));
                        if (!Arrays.asList(LANDS).contains(land) || taken(land) >= PATCHES || near(land, x, z)) {
                            continue;
                        }
                        int same = 0;
                        for (int ox = -1; ox <= 1; ox++) {
                            for (int oz = -1; oz <= 1; oz++) {
                                same += name(SiteBiomes.at(biomes, sampler, x + ox * PURE, z + oz * PURE)).equals(land) ? 1 : 0;
                            }
                        }
                        // (a savanna too small to live in holds none of the animals: not what is asked about)
                        if (same >= want && BigSavanna.livesAt(biomes, sampler, x, z)) {
                            patches.add(new Patch(land, new BlockPos(x, 64, z)));
                        }
                    }
                }
            }
        }
        for (String land : LANDS) {
            add(land, "patches", taken(land));
        }
        SavannaMod.LOGGER.info("[land-survey] {} patches: {}", patches.size(), patches);
    }

    private static boolean full() {
        return patches.size() >= PATCHES * LANDS.length;
    }

    private static int taken(String land) {
        return (int) patches.stream().filter(p -> p.land.equals(land)).count();
    }

    private static boolean near(String land, int x, int z) {
        return patches.stream().anyMatch(p -> Math.max(Math.abs(p.middle.getX() - x), Math.abs(p.middle.getZ() - z)) < (p.land.equals(land) ? APART : CHUNKS * 32 + 48));
    }

    private static void next(ServerLevel level) {
        at++;
        madeAt = -1;
        if (at >= patches.size()) {
            finish();
            return;
        }
        hold(level, patches.get(at), true);
        SavannaMod.LOGGER.info("[land-survey] patch {} of {}: {}", at + 1, patches.size(), patches.get(at));
    }

    private static void hold(ServerLevel level, Patch p, boolean hold) {
        int cx = p.middle.getX() >> 4, cz = p.middle.getZ() >> 4;
        for (int x = cx - CHUNKS; x <= cx + CHUNKS; x++) {
            for (int z = cz - CHUNKS; z <= cz + CHUNKS; z++) {
                level.setChunkForced(x, z, hold);
            }
        }
    }

    private static boolean made(ServerLevel level, Patch p) {
        int cx = p.middle.getX() >> 4, cz = p.middle.getZ() >> 4;
        for (int x = cx - CHUNKS; x <= cx + CHUNKS; x++) {
            for (int z = cz - CHUNKS; z <= cz + CHUNKS; z++) {
                if (level.getChunkSource().getChunkNow(x, z) == null) {
                    return false;
                }
            }
        }
        return true;
    }

    // ---------------------------------------------------------------- counting

    private static void count(ServerLevel level, Patch p) {
        int side = (CHUNKS * 2 + 1) * 16, x0 = (p.middle.getX() >> 4) - CHUNKS << 4, z0 = (p.middle.getZ() >> 4) - CHUNKS << 4;
        String[][] lands = new String[side][side];
        boolean[][] water = new boolean[side][side];
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        List<EntityType<?>> kinds = List.of(SavannaEntities.SCRUB_HARE.get(), SavannaEntities.LEOPARD_TORTOISE.get(), SavannaEntities.HONEY_BADGER.get(),
                SavannaEntities.ROCK_PYTHON.get(), SavannaEntities.ARMORED_GROUND_CRICKET.get(), SavannaEntities.PICASSO_SHIELD_BUG.get(),
                SavannaEntities.SUN_BEETLE.get(), SavannaEntities.SAVANNA_LOCUST.get(), SavannaEntities.RHINOCEROS_BEETLE.get());
        for (int dx = 0; dx < side; dx++) {
            for (int dz = 0; dz < side; dz++) {
                int x = x0 + dx, z = z0 + dz, first = GroundTop.y(level, x, z) - 1, y = groundUnder(level, x, first, z);
                boolean wood = y < first || wood(level.getBlockState(q.set(x, first, z)));
                BlockState ground = level.getBlockState(q.set(x, y, z));
                String land = name(level.getBiome(q));
                lands[dx][dz] = land;
                add(land, "columns", 1);
                if (!level.getFluidState(q).isEmpty()) {
                    water[dx][dz] = level.getFluidState(q).is(FluidTags.WATER);
                    add(land, "water", water[dx][dz] ? 1 : 0);
                    continue;
                }
                add(land, "turf", Turf.is(ground) ? 1 : 0);
                boolean earth = ground.is(BlockTags.DIRT) && !ground.is(Blocks.MUD);
                add(land, "earth", earth ? 1 : 0);
                add(land, "mud", ground.is(Blocks.MUD) || BuiltInRegistries.BLOCK.getKey(ground.getBlock()).getPath().contains("mud") ? 1 : 0);
                add(land, "sand", ground.is(BlockTags.SAND) ? 1 : 0);
                add(land, "wood over the ground", wood ? 1 : 0);
                BlockState over = level.getBlockState(q.set(x, y + 1, z));
                boolean fresh = Grazing.edible(over) && !Grazing.fruit(over);
                boolean gold = (over.getBlock() instanceof DryGrassBlock || over.getBlock() instanceof TallDryGrassBlock) && over.getValue(DryGrassBlock.GROWTH).dead();
                add(land, "fresh grass", fresh ? 1 : 0);
                add(land, "gold grass", gold ? 1 : 0);
                add(land, "insect cover", fresh || gold || over.is(Blocks.DEAD_BUSH) || over.is(BlockTags.SMALL_FLOWERS) || over.getBlock() instanceof DoublePlantBlock ? 1 : 0);
                add(land, "hare cover", over.is(SavannaTags.HARE_COVER) ? 1 : 0);
                int roof = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) - 1, top = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
                // (anything four blocks or more over the ground)
                add(land, "shade", Math.max(roof, top - 1) >= y + 4 ? 1 : 0);
                for (int yy = y; yy <= top; yy++) {
                    BlockState s = yy == y ? ground : level.getBlockState(q.set(x, yy, z));
                    if (s.isAir()) {
                        continue;
                    }
                    add(land, "flower points", FlowerSurvey.points(s));
                    add(land, "fruit", Grazing.fruit(s) ? 1 : 0);
                    add(land, "rotting wood", s.is(ROTTING) ? 1 : 0);
                }
                if (earth && dx % 3 == 1 && dz % 3 == 1) {
                    add(land, "spots asked", 1);
                    q.set(x, y + 1, z);
                    for (EntityType<?> kind : kinds) {
                        boolean ok = false;
                        try {
                            ok = SpawnPlacements.isSpawnPositionOk(kind, level, q) && SpawnPlacements.checkSpawnRules(kind, level, MobSpawnType.NATURAL, q, level.random);
                        } catch (RuntimeException e) {
                            add(land, "spot errors", 1);
                        }
                        add(land, "spots: " + EntityType.getKey(kind).getPath(), ok ? 1 : 0);
                    }
                }
            }
        }
        waterWalk(lands, water, side);
        structures(level, p, lands, x0, z0, side);
        AABB box = new AABB(x0, level.getMinBuildHeight(), z0, x0 + side, level.getMaxBuildHeight(), z0 + side);
        for (Entity e : level.getEntities(EntityTypeTest.forClass(Entity.class), box, Entity::isAlive)) {
            ResourceLocation key = EntityType.getKey(e.getType());
            int dx = e.getBlockX() - x0, dz = e.getBlockZ() - z0;
            if (key.getNamespace().equals(SavannaMod.MODID) && dx >= 0 && dz >= 0 && dx < side && dz < side) {
                add(lands[dx][dz], "animal: " + key.getPath(), 1);
            }
        }
        for (Hive h : HiveBook.get(level).all()) {
            int dx = h.pos.getX() - x0, dz = h.pos.getZ() - z0;
            if (dx < 0 || dz < 0 || dx >= side || dz >= side) {
                continue;
            }
            add(lands[dx][dz], "hives", 1);
            if (inside(dx, dz, side, FlowerSurvey.REACH)) {
                list(lands[dx][dz], "hive flower points", FlowerSurvey.all(level, h.pos, FlowerSurvey.REACH).points());
            }
        }
        SavannaMod.LOGGER.info("[land-survey] patch {} counted", at + 1);
        write();
    }

    /**
     * The ground (or water) block's height in a column from {@code y} down: a tree's trunk and limbs passed through too, as
     * {@link GroundTop} passes its leaves, so that the land under a crown is counted and never the crown.
     */
    private static int groundUnder(ServerLevel level, int x, int y, int z) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, y, z);
        for (; p.getY() > level.getMinBuildHeight(); p.move(0, -1, 0)) {
            BlockState s = level.getBlockState(p);
            if (GroundTop.isGround(s) && !wood(s)) {
                return p.getY();
            }
        }
        return y;
    }

    private static boolean wood(BlockState s) {
        return s.is(BlockTags.LOGS) || s.is(com.antcolonies.savanna.registry.TreeBlocks.TREE_WOOD);
    }

    /** How far each column of land well inside the patch lies from water, by steps to the four sides: shares within 32, 64, 96 and further. */
    private static void waterWalk(String[][] lands, boolean[][] water, int side) {
        int[][] far = new int[side][side];
        ArrayDeque<int[]> open = new ArrayDeque<>();
        for (int x = 0; x < side; x++) {
            for (int z = 0; z < side; z++) {
                far[x][z] = water[x][z] ? 0 : Integer.MAX_VALUE;
                if (water[x][z]) {
                    open.add(new int[] {x, z});
                }
            }
        }
        int[][] ways = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        while (!open.isEmpty()) {
            int[] c = open.poll();
            for (int[] w : ways) {
                int x = c[0] + w[0], z = c[1] + w[1];
                if (x >= 0 && z >= 0 && x < side && z < side && far[x][z] == Integer.MAX_VALUE) {
                    far[x][z] = far[c[0]][c[1]] + 1;
                    open.add(new int[] {x, z});
                }
            }
        }
        for (int x = WATER_FAR; x < side - WATER_FAR; x++) {
            for (int z = WATER_FAR; z < side - WATER_FAR; z++) {
                if (!water[x][z]) {
                    int d = far[x][z];
                    add(lands[x][z], "water asked", 1);
                    add(lands[x][z], d <= 32 ? "water within 32" : d <= 64 ? "water within 64" : d <= WATER_FAR ? "water within 96" : "water further than 96", 1);
                }
            }
        }
    }

    private static void structures(ServerLevel level, Patch p, String[][] lands, int x0, int z0, int side) {
        int cx = p.middle.getX() >> 4, cz = p.middle.getZ() >> 4;
        var registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        List<int[]> trees = new ArrayList<>();
        List<String> treeNames = new ArrayList<>();
        for (int x = cx - CHUNKS; x <= cx + CHUNKS; x++) {
            for (int z = cz - CHUNKS; z <= cz + CHUNKS; z++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) {
                    continue;
                }
                for (var entry : chunk.getAllStarts().entrySet()) {
                    var start = entry.getValue();
                    ResourceLocation key = registry.getKey(entry.getKey());
                    if (key == null || !start.isValid() || start.getChunkPos().x != x || start.getChunkPos().z != z) {
                        continue;
                    }
                    BoundingBox b = start.getBoundingBox();
                    int mx = (b.minX() + b.maxX()) / 2 - x0, mz = (b.minZ() + b.maxZ()) / 2 - z0;
                    if (mx < 0 || mz < 0 || mx >= side || mz >= side) {
                        continue;
                    }
                    add(lands[mx][mz], "structure: " + key.getPath(), 1);
                    if (TREES.contains(key.getPath())) {
                        trees.add(new int[] {mx, mz});
                        treeNames.add(key.getPath());
                    }
                }
            }
        }
        for (int i = 0; i < trees.size(); i++) {
            int[] t = trees.get(i);
            String land = lands[t[0]][t[1]];
            if (inside(t[0], t[1], side, FlowerSurvey.REACH)) {
                BlockPos foot = new BlockPos(x0 + t[0], groundUnder(level, x0 + t[0], GroundTop.y(level, x0 + t[0], z0 + t[1]) - 1, z0 + t[1]) + 1, z0 + t[1]);
                list(land, "flower points round a " + treeNames.get(i), FlowerSurvey.all(level, foot, FlowerSurvey.REACH).points());
            }
            if (inside(t[0], t[1], side, 120)) {
                // (a swarm's new home lies 40 to 120 blocks off: the next tree's place, whatever stands on it; 999 none within 120)
                int next = 999;
                for (int j = 0; j < trees.size(); j++) {
                    int d = (int) Math.hypot(trees.get(j)[0] - t[0], trees.get(j)[1] - t[1]);
                    next = j != i && d <= 120 ? Math.min(next, d) : next;
                }
                list(land, "next tree from a " + treeNames.get(i), next);
            }
        }
    }

    private static boolean inside(int dx, int dz, int side, int margin) {
        return dx >= margin && dz >= margin && dx < side - margin && dz < side - margin;
    }

    // ---------------------------------------------------------------- the notes

    private static String name(Holder<Biome> biome) {
        return biome.unwrapKey().map(k -> k.location().toString()).orElse("?");
    }

    private static void add(String land, String what, long n) {
        sums.merge(land + "\t" + what, n, Long::sum);
    }

    private static void list(String land, String what, int value) {
        lists.computeIfAbsent(land + "\t" + what, k -> new ArrayList<>()).add(Integer.toString(value));
    }

    private static void write() {
        StringBuilder out = new StringBuilder();
        sums.forEach((k, v) -> out.append(k).append('\t').append(v).append('\n'));
        lists.forEach((k, v) -> out.append(k).append('\t').append(String.join(" ", v)).append('\n'));
        try {
            Files.writeString(server.getServerDirectory().resolve("land-survey.tsv"), out.toString(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            SavannaMod.LOGGER.error("[land-survey] could not write", e);
        }
    }

    private static void finish() {
        done = true;
        write();
        try {
            Files.writeString(server.getServerDirectory().resolve("land-survey-done"), String.format(Locale.ROOT, "%d patches%n", patches.size()), StandardCharsets.UTF_8);
        } catch (IOException e) {
            SavannaMod.LOGGER.error("[land-survey] could not write", e);
        }
        SavannaMod.LOGGER.info("[land-survey] done");
        server.halt(false);
    }
}

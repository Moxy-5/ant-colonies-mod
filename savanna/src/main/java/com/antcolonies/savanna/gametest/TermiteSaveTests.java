package com.antcolonies.savanna.gametest;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.antcolonies.colony.Caste;
import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.entity.AntEggEntity;
import com.antcolonies.gametest.TestScenes;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.SavannaSpecies;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.registry.SavannaEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** One fresh GameTest server per step. Run with tools/termite-phase1.ps1 on copies only. */
@EventBusSubscriber(modid = SavannaMod.MODID)
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public final class TermiteSaveTests {
    private static final UUID LEGACY = UUID.fromString("99750c60-5b49-4691-b1fb-6aa7f7a23eb4");
    private static final String STEP = System.getenv("TERMITE_SAVE_TEST");
    private static final Map<UUID, Long> loadedEggs = new HashMap<>();
    private static CompoundTag expected;
    private static UUID dormantQueen;
    private static int canceledTicks, liveTicks;

    private static void checkDormancy(net.neoforged.neoforge.event.tick.EntityTickEvent.Pre event) {
        if (dormantQueen != null && dormantQueen.equals(event.getEntity().getUUID())) {
            if (event.isCanceled()) canceledTicks++;
            else liveTicks++;
        }
    }

    private static void check(boolean ok, String message) {
        if (!ok) throw new IllegalStateException(message);
    }

    private static CompoundTag read(Path path) throws IOException {
        return NbtIo.readCompressed(path, NbtAccounter.unlimitedHeap());
    }

    private static CompoundTag record(CompoundTag data, UUID id) {
        for (Tag entry : data.getList("colonies", Tag.TAG_COMPOUND)) {
            var row = (CompoundTag) entry;
            if (id.equals(row.getUUID("id"))) return row;
        }
        throw new IllegalStateException("Missing record " + id);
    }

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (STEP != null && event.loadedFromDisk() && event.getEntity() instanceof AntEggEntity egg
                && event.getLevel().getServer() instanceof GameTestServer) {
            loadedEggs.put(egg.getUUID(), egg.getHatchAt());
        }
    }

    @SubscribeEvent
    public static void restoreClock(ServerStartedEvent event) throws IOException {
        if (STEP == null || !(event.getServer() instanceof GameTestServer server)) return;
        Path root = server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
        check(root.equals(Path.of("world").toAbsolutePath()), "requires disposable shard");
        expected = STEP.equals("seed") ? new CompoundTag() : read(root.resolve("expected.nbt"));
        if (expected.getBoolean("future")) {
            dormantQueen = expected.getCompound("trial").getUUID("queen");
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                    net.neoforged.bus.api.EventPriority.LOWEST, true,
                    net.neoforged.neoforge.event.tick.EntityTickEvent.Pre.class, TermiteSaveTests::checkDormancy);
        }
        long time = STEP.equals("seed") ? 4231 : expected.getLong("time");
        server.getWorldData().overworldData().setGameTime(time);
        var manager = ColonyManager.get(server.overworld());
        check(manager.getColony(LEGACY) != null, "missing Phase 0 colony");
        if (!STEP.equals("seed")) verifyRecords(manager, true);
        SavannaMod.LOGGER.info("[phase1] step={} time={} active={} unread={}", STEP, time,
                manager.getColonies().size(), manager.unreadCount());
    }

    private static void verifyRecords(ColonyManager manager, boolean beforeTicks) {
        boolean future = expected.getBoolean("future");
        check(manager.getColonies().size() == (future ? 2 : 3) && manager.unreadCount() == (future ? 1 : 0),
                "unexpected active or unread colonies");
        CompoundTag actual = manager.save(new CompoundTag(), null);
        check(actual.getList("colonies", Tag.TAG_COMPOUND).size() == 3, "duplicate or lost record");
        for (String key : List.of("legacy", "trial", "ant")) {
            CompoundTag saved = expected.getCompound(key);
            UUID id = saved.getUUID("id");
            CompoundTag now = record(actual, id);
            Colony c = manager.getColony(id);
            if (key.equals("trial") && future) {
                check(c == null && manager.inactiveVersion(id) && saved.equals(now), "future record changed");
                continue;
            }
            check(c != null && c.version() == (key.equals("trial") ? SavannaParts.TERMITE_TRIAL : 0), key + " version");
            check(now.contains(Colony.VERSION_KEY) == key.equals("trial"), key + " tag presence");
            for (String field : List.of("species", "queen", "center", "bornAt")) {
                check(java.util.Objects.equals(saved.get(field), now.get(field)), key + " " + field);
            }
            if (beforeTicks) {
                for (String field : List.of("castes", "ledger", "food", "seedsEaten")) {
                    check(saved.get(field).equals(now.get(field)), key + " " + field);
                }
            }
        }
    }

    private static long[] rooms(Colony c, ServerLevel level) {
        return c.nest().getPlannedChambers(level).stream().flatMap(room -> room.cells().stream())
                .mapToLong(BlockPos::asLong).sorted().toArray();
    }

    private static void seed(GameTestHelper h) {
        TestScenes.deepGround(h);
        var level = h.getLevel();
        var m = ColonyManager.get(level);
        MatabeleScenes.deadMound(h, 12, 12);
        var other = MatabeleScenes.colony(h, 21, 12, 2);
        var queen = h.spawn(SavannaEntities.TERMITE_QUEEN.get(), 5, 12, 5);
        var trial = m.createColony(SavannaSpecies.MACROTERMES, queen.getUUID(), queen.blockPosition());
        queen.comeOutOfNest(trial, level.getGameTime());
        TermiteScenes.digNestAtOnce(level, trial);
        check(trial.food().hasStoreRoom(level), "trial needs an empty receiving bed");

        expected.putUUID("trialId", trial.getId());
        expected.putUUID("antId", other.getId());
        for (Colony c : List.of(trial, other)) {
            var p = c.getCenter();
            if (c == trial) c.population().addNewMembers(Caste.WORKER, level.getGameTime(), 3);
            var egg = c.brood().spawnEgg(level, p.getX()+0.5, p.getY(), p.getZ()+0.5);
            egg.setPlaced(true);
            egg.setHatchAt(level.getGameTime()+1200);
            expected.putUUID(c == trial ? "trialEgg" : "antEgg", egg.getUUID());
        }
    }

    private static void snapshot(ServerLevel level, ColonyManager m, boolean future) throws IOException {
        var server = level.getServer();
        Path root = server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
        Path dest = Path.of(future ? "future" : "checkpoint").toAbsolutePath();
        check(server instanceof GameTestServer && root.equals(dest.resolveSibling("world")), "unexpected world");
        Files.createDirectory(dest);
        try (var paths = Files.walk(root)) {
            for (var src : paths.toList()) {
                if (src.equals(root) || src.getFileName().toString().equals("session.lock") || Files.isSymbolicLink(src)) continue;
                Files.copy(src, dest.resolve(root.relativize(src)));
            }
        }
        Path file = dest.resolve("data/antcolonies_colonies.dat");
        CompoundTag disk = read(file);
        CompoundTag data = disk.getCompound("data");
        CompoundTag manifest = expected.copy();
        manifest.putBoolean("future", future);
        manifest.putLong("time", level.getGameTime());
        check(read(dest.resolve("level.dat")).getCompound("Data").getLong("Time") == level.getGameTime(), "saved clock");
        if (STEP.equals("seed")) {
            // Explicit opt-in only in these disposable copies. The actual running colony stays unversioned.
            var row = record(data, expected.getUUID("trialId"));
            check(!row.contains(Colony.VERSION_KEY), "unexpected automatic opt-in");
            row.putInt(Colony.VERSION_KEY, future ? 999 : SavannaParts.TERMITE_TRIAL);
            row.getCompound("ledger").putInt("store", 1);
            row.putInt("food", 1);
            row.putBoolean("hadFood", true);
            if (future) row.putLongArray("futurePayload", new long[]{5, 8, 13});
            NbtIo.writeCompressed(disk, file);
        }
        CompoundTag eggs = new CompoundTag();
        for (String key : List.of("legacy", "trial", "ant")) {
            UUID id = key.equals("legacy") ? LEGACY : expected.getUUID(key+"Id");
            manifest.put(key, record(data, id));
            Colony c = m.getColony(id);
            if (c == null) {
                check(future && key.equals("trial") && expected.getCompound(key).equals(record(data,id)), "unread on disk");
                continue;
            }
            long[] layout = rooms(c, level);
            check(layout.length > 0, key + " empty rooms");
            manifest.putLongArray(key+"Rooms", layout);
            for (var egg : c.brood().getEggs(level)) eggs.putLong(egg.getUUID().toString(), egg.getHatchAt());
        }
        manifest.put("eggs", eggs);
        NbtIo.writeCompressed(manifest, dest.resolve("expected.nbt"));
        SavannaMod.LOGGER.info("[phase1] saved={} time={} deadlines={}", dest.getFileName(), level.getGameTime(), eggs);
    }

    @GameTest(template = "arena", timeoutTicks = 6000, skyAccess = true)
    public static void stressTermiteSaveCompatibility(GameTestHelper h) {
        if (STEP == null) {
            // A direct invocation without a checkpoint still exercises the ordinary record codec.
            var tag = new Colony(UUID.randomUUID(), SavannaSpecies.MACROTERMES, UUID.randomUUID(),
                    h.absolutePos(BlockPos.ZERO)).save();
            check(!tag.contains(Colony.VERSION_KEY), "default colony opted in");
            tag.putInt(Colony.VERSION_KEY, SavannaParts.TERMITE_TRIAL);
            check(Colony.load(tag).version() == SavannaParts.TERMITE_TRIAL, "trial version lost");
            h.succeed();
            return;
        }
        var level = h.getLevel();
        var m = ColonyManager.get(level);
        level.getServer().tickRateManager().setTickRate(2000);
        boolean first = STEP.equals("seed");
        boolean last = STEP.equals("verify");
        boolean future = expected.getBoolean("future");
        if (first) seed(h);
        // A hatched larva may already be an adult by the founding milestone.
        if (last) h.runAfterDelay(1400, () -> {
            for (String key : List.of("trial", "ant")) {
                if (future && key.equals("trial")) continue;
                var c = m.getColony(expected.getUUID(key+"Id"));
                check(level.getEntity(expected.getUUID(key+"Egg")) == null && c.brood().countLarvae(level) > 0,
                        key + " egg did not hatch");
                SavannaMod.LOGGER.info("[phase1] {} hatched at or before test tick 1400", key);
            }
        });
        h.runAfterDelay(first ? 20 : last ? 4700 : 200, () -> {
            if (!first) {
                verifyRecords(m, false);
                var eggs = expected.getCompound("eggs");
                for (String id : eggs.getAllKeys()) {
                    check(Long.valueOf(eggs.getLong(id)).equals(loadedEggs.get(UUID.fromString(id))), "egg deadline " + id);
                }
                for (String key : List.of("legacy", "trial", "ant")) {
                    CompoundTag saved = expected.getCompound(key);
                    var queen = level.getEntity(saved.getUUID("queen"));
                    check(queen != null, key + " queen missing");
                    if (future && key.equals("trial")) {
                        SavannaMod.LOGGER.info("[phase1] future queen ticks={} canceled={} live={} egg={}", queen.tickCount, canceledTicks, liveTicks, level.getEntity(expected.getUUID("trialEgg")));
                        check(canceledTicks > 0 && liveTicks == 0 && level.getEntity(expected.getUUID("trialEgg")) instanceof AntEggEntity,
                                "unsupported entities ran");
                        continue;
                    }
                    var c = m.getColony(saved.getUUID("id"));
                    check(queen.tickCount > 0 && queen.isAlive(), key + " queen not running");
                    check(java.util.Arrays.equals(rooms(c,level), expected.getLongArray(key+"Rooms")), key + " rooms");
                    SavannaMod.LOGGER.info("[phase1] {} version={} workers={} rooms={} larvae={} queenTicks={} pending={}",
                            key,c.version(),c.getCount(Caste.WORKER),rooms(c,level).length,c.brood().countLarvae(level),
                            queen.tickCount,c.ledger().store());
                    if (key.equals("trial")) {
                        int layers = c.nest().getFoodStoreCells(level).stream().map(level::getBlockState)
                                .filter(b -> b.is(com.antcolonies.savanna.registry.SavannaBlocks.FUNGUS_COMB.get()))
                                .mapToInt(com.antcolonies.savanna.block.FungusCombBlock::layers).sum();
                        SavannaMod.LOGGER.info("[phase1] trial layers={} food={} eaten={}", layers,
                                c.food().getFood(), c.food().getSeedsEaten());
                        if (!last) check(c.ledger().store() == 0 && layers == 1 && c.food().getFood() == 1,
                                "pending food did not settle exactly once");
                    }
                    if (last && key.equals("legacy")) check(c.getCount(Caste.WORKER) == 5, "founding did not resume");
                }
            }
            try {
                m.markChanged();
                level.getServer().saveEverything(true, true, true);
                if (first || !future) snapshot(level, m, false);
                if (first || future) snapshot(level, m, true);
            } catch (IOException ex) {
                throw new UncheckedIOException(ex);
            }
            h.succeed();
        });
    }
}

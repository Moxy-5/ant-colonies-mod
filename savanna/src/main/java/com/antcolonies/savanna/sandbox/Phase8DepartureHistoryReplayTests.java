package com.antcolonies.savanna.sandbox;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.LineageBrood.Sex;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.colony.Phase8DepartureHistoryTests;
import com.antcolonies.savanna.colony.Phase8Development;
import com.antcolonies.savanna.colony.Phase8FlightClock;
import com.antcolonies.savanna.entity.TermiteAlateEntity;
import com.antcolonies.savanna.registry.SavannaEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Four actual GameTestServer saves/boots; the deliberately injected departure histories are synthetic. */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
@EventBusSubscriber(modid = SavannaMod.MODID)
public final class Phase8DepartureHistoryReplayTests {
    private static final String STAGE = System.getenv("TERMITE_P8_HISTORY");
    private static final String TRACE = "p8-history-trace.nbt";
    private static final UUID BOOT = UUID.randomUUID();
    private static CompoundTag previous;

    private Phase8DepartureHistoryReplayTests() {}

    @SubscribeEvent
    public static void restoreSavedWorldTime(ServerStartedEvent event) throws IOException {
        if (!List.of("32", "33", "again").contains(STAGE == null ? "" : STAGE)) return;
        var server = event.getServer();
        if (!(server instanceof GameTestServer) || !disposable(server.getWorldPath(LevelResource.ROOT)))
            throw new IllegalStateException("History replay requires an isolated GameTest server");
        previous = NbtIo.readCompressed(Path.of(TRACE), NbtAccounter.unlimitedHeap());
        long saved = actualTick(Path.of("p8-history-previous-level.dat"));
        if (previous.getLong("time") != saved || BOOT.equals(previous.getUUID("boot")))
            throw new IllegalStateException("Not a fresh process or matching world clock");
        // The GameTest launcher may reset its clock; restore Time only from the last *actual* level.dat.
        var data = server.getWorldData().overworldData();
        long bootTime = data.getGameTime();
        if (saved != bootTime) data.setGameTime(saved);
        SavannaMod.LOGGER.info("[p8-history-disk] stage={} boot={} previous={} savedTime={} bootTime={}",
                STAGE, BOOT, previous.getUUID("boot"), saved, bootTime);
    }

    @GameTest(template = "arena", batch = "p8_history_replay", skyAccess = true, timeoutTicks = 51000)
    public static void stressPhase8DepartureHistoryAcrossRestart(GameTestHelper h) {
        var level = h.getLevel();
        var session = TermiteSandboxSession.get(level);
        if ("31".equals(STAGE)) {
            session.startLineage(level, h.absolutePos(new BlockPos(32, 30, 24)), TermiteSandboxSession.Kind.LINEAGE_FLIGHT);
            var parent = session.lineageColony(level, false);
            keepTicking(level, parent);
            h.runAtTickTime(25430, () -> addPressure(h, session, parent, 31));
            return;
        }
        if (previous == null) {
            h.fail("Use TERMITE_P8_HISTORY=31,32,33,again and a new process for every checkpoint");
            return;
        }
        var parent = session.lineageColony(level, false);
        int prior = "32".equals(STAGE) ? 31 : "33".equals(STAGE) ? 32 : 33;
        h.assertTrue(parent != null && previous.getUUID("natal").equals(parent.getId())
                && previous.getUUID("arena").equals(session.flightArenaFor(level, parent))
                && level.getGameTime() >= previous.getLong("time"), "Lost the saved owner, arena or clock");
        keepTicking(level, parent);
        var seen = observe(h, session, parent, prior);
        h.assertTrue(seen.equals(previous.getList("observed", Tag.TAG_COMPOUND)), "Changed receipt after disk reopen");
        SavannaMod.LOGGER.info("[p8-history-disk] stage={} before={} owner={} exactSavedRows={} active=0",
                STAGE, prior, parent.getId(), seen.size());
        if ("again".equals(STAGE)) lateBodies(h, session, parent);
        else addPressure(h, session, parent, prior + 1);
    }

    private static CompoundTag data(CompoundTag host) {
        return host.getCompound("foodCycleTrial").getCompound("lineageDevelopment");
    }

    private static void addPressure(GameTestHelper h, TermiteSandboxSession session, Colony parent, int n) {
        var level = h.getLevel();
        var id = session.flightArenaFor(level, parent);
        var flight = session.save(new CompoundTag(), level.registryAccess()).getCompound("flight");
        var sky = new Phase8SceneWeather(flight.getLong("beganAt"), flight.getLong("skyBase"));
        var before = observe(h, session, parent, n == 31 ? 0 : n - 1);
        var raw = data(parent.save()).getCompound("departures");
        long now = level.getGameTime();
        var clock = raw.getCompound("clock");
        long prior = clock.getLong("last"), first = clock.getLong("firstDeparture");
        if (n > 31 && (clock.getBoolean("interrupted") || prior < now - 1
                || first >= 0 && now + 1 - first >= Phase8FlightClock.BURST_TICKS)) {
            // A cold chunk can genuinely miss a sample during bootstrap. Do not reconstruct
            // that sample, revive a closed burst, retime any row or skip the native clock.
            long initial = sky.beganAt() + Phase8SceneWeather.CLEAR_AFTER;
            long next = initial + (Math.floorDiv(now - initial, Phase8SceneWeather.PERIOD) + 1)
                    * Phase8SceneWeather.PERIOD;
            SavannaMod.LOGGER.info("[p8-history-disk] n={} t={} lastSample={} interrupted={} first={} "
                    + "holding through private weather until new eligible spell={}", n, now, prior,
                    clock.getBoolean("interrupted"), first, next);
            h.runAfterDelay(next + 2 - now, () -> {
                var observed = data(parent.save()).getCompound("departures").getCompound("clock");
                h.assertTrue(session.lineageColony(level, false) == parent && !observed.getBoolean("interrupted")
                        && observed.getLong("spell") == next && observed.getLong("firstDeparture") == -1
                        && observed.getLong("last") >= level.getGameTime() - 1
                        && observe(h, session, parent, before.size()).equals(before),
                        "No fresh observed eligible spell, or earlier history changed while waiting: " + observed);
                SavannaMod.LOGGER.info("[p8-history-disk] new private spell={} t={} exactPrior={} untouched",
                        next, level.getGameTime(), before.size());
                addPressure(h, session, parent, n);
            });
            return;
        }
        BlockPos source = parent.nest().getGardenCells(level).getFirst();
        var pending = Phase8DepartureHistoryTests.pressureSchedule(raw, parent.getId(), id, parent.getCenter(),
                source, n, now, sky.beganAt(), t -> sky.at(t).sky(), t -> sky.at(t).raining());
        h.runAfterDelay(8, () -> {
            h.assertTrue(level.getGameTime() >= now + 8 && session.lineageColony(level, false) == parent
                    && observe(h, session, parent, before.size()).equals(before), "Concurrent authority changed");
            var snapshot = parent.save();
            var development = data(snapshot);
            h.assertTrue(development.getList("home", Tag.TAG_COMPOUND).isEmpty(), "Refuse to overwrite any HOME");
            development.putInt("format", 3);
            development.putLong("clock", level.getGameTime());
            development.put("departures", pending);
            var hosts = new ListTag();
            hosts.add(snapshot);
            var world = new CompoundTag();
            world.put("colonies", hosts);
            var checked = ColonyManager.loadForTests(world, level.getGameTime()).getColony(parent.getId());
            h.assertTrue(checked != null, "Quarantined synthetic pressure fixture");
            ColonyManager.get(level).replaceForTests(checked);
            var observed = observe(h, session, checked, n);
            for (int i = 0; i < before.size(); ++i)
                h.assertTrue(before.get(i).equals(observed.get(i)), "Earlier history changed on registration");
            checkpoint(h, checked.getId(), id, observed);
        });
    }

    private static ListTag observe(GameTestHelper h, TermiteSandboxSession session, Colony parent, int count) {
        var level = h.getLevel();
        var arena = session.flightArenaFor(level, parent);
        var all = Phase8Development.issuedDepartureMembers(level, parent, arena);
        var payload = data(parent.save()).getCompound("departures");
        var packed = payload.getList("archive", Tag.TAG_COMPOUND);
        h.assertTrue(all != null && all.size() == count && Phase8Development.departures(level, parent, arena).isEmpty()
                && Phase8Development.departureCapacity(level, parent, arena) == 32
                && packed.size() == Math.max(0, count - 32)
                && (packed.isEmpty() || packed.getCompound(0).getUUID("member").equals(Phase8DepartureHistoryTests.member(1))),
                "Incorrect working/history membership or capacity");
        var rows = new ListTag();
        for (int n = 1; n <= count; ++n) {
            var id = Phase8DepartureHistoryTests.member(n);
            var row = Phase8Development.departureFor(level, parent.getId(), id);
            boolean male = n % 2 == 0;
            h.assertTrue(row != null && row.seal() == null && !row.activeBody()
                    && all.get(id) == row.progress().sex() && (row.progress().sex() == Sex.MALE) == male
                    && (row.diedAt() >= 0) != male && (row.withdrawnAt() >= 0) == male && (row.starter() != null) == male,
                    "Lost death, withdrawal or starter " + n);
            var note = new CompoundTag();
            note.put("progress", row.progress().save());
            if (row.starter() != null) note.put("starter", row.starter().save());
            note.putLong("diedAt", row.diedAt());
            note.putLong("withdrawnAt", row.withdrawnAt());
            rows.add(note);
        }
        return rows;
    }

    private static void lateBodies(GameTestHelper h, TermiteSandboxSession session, Colony parent) {
        var level = h.getLevel();
        var site = parent.getCenter().above(5);
        var known = Phase8DepartureHistoryTests.member(1);
        var other = Phase8DepartureHistoryTests.member(2);
        boolean[] staged = {false};
        h.onEachTick(() -> {
            if (staged[0] || h.getTick() < 2 || !level.isPositionEntityTicking(site)) return;
            staged[0] = true;
            h.assertTrue(Phase8Development.seedHomeAdultForTests(level, parent, known, Sex.FEMALE, site) == null
                    && Phase8Development.seedHomeAdultForTests(level, parent, other, Sex.MALE, site) == null,
                    "Replay as a HOME was accepted");
            var fresh = Phase8Development.seedHomeAdultForTests(level, parent, UUID.randomUUID(), Sex.MALE, site.west());
            h.assertTrue(fresh != null && Phase8Development.ownsBody(level, fresh), "No unrelated admission control");
            var dead = add(level, parent, site, known, Sex.FEMALE);
            var withdrawn = add(level, parent, site.east(), other, Sex.MALE);
            var visitor = add(level, parent, site.east(2), UUID.randomUUID(), Sex.FEMALE);
            h.runAfterDelay(15, () -> {
                h.assertTrue(dead.isRemoved() && withdrawn.isRemoved() && visitor.isAlive()
                        && !Phase8Development.ownsBody(level, visitor) && Phase8Development.ownsBody(level, fresh)
                        && observe(h, session, parent, 33).equals(previous.getList("observed", Tag.TAG_COMPOUND)),
                        "Late bodies lost the wrong member, reactivated or overwrote a receipt");
                SavannaMod.LOGGER.info("[p8-history-disk] synthetic 33 retained after late body updates; archive={} "
                        + "deathRemoved={} withdrawnRemoved={} visitorAlive={} newHome={}", known, dead.isRemoved(),
                        withdrawn.isRemoved(), visitor.isAlive(), fresh.getUUID());
                h.succeed();
            });
        });
    }

    private static TermiteAlateEntity add(ServerLevel level, Colony parent, BlockPos pos, UUID id, Sex sex) {
        var body = SavannaEntities.TERMITE_ALATE.get().create(level);
        body.bind(id, parent.getId(), sex);
        body.moveTo(pos.getX() + .5, pos.getY(), pos.getZ() + .5);
        if (!level.addFreshEntity(body)) throw new IllegalStateException("Could not stage stale actor");
        return body;
    }

    private static void keepTicking(ServerLevel level, Colony parent) {
        var pos = parent.getCenter();
        for (int x = (pos.getX() >> 4) - 1; x <= (pos.getX() >> 4) + 1; ++x)
            for (int z = (pos.getZ() >> 4) - 1; z <= (pos.getZ() >> 4) + 1; ++z) level.setChunkForced(x, z, true);
    }

    private static boolean disposable(Path world) {
        return world.toAbsolutePath().normalize().equals(Path.of("world").toAbsolutePath().normalize());
    }

    private static long actualTick(Path file) throws IOException {
        var tag = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap()).getCompound("Data");
        if (!tag.contains("Time", Tag.TAG_LONG)) throw new IOException("Missing saved Time");
        return tag.getLong("Time");
    }

    private static void checkpoint(GameTestHelper h, UUID parent, UUID arena, ListTag observed) {
        var level = h.getLevel();
        var server = level.getServer();
        var world = server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
        try {
            if (!(server instanceof GameTestServer) || !disposable(world)) throw new IOException("Not an isolated game shard");
            ColonyManager.get(level).markChanged();
            server.saveEverything(true, true, true);
            var checkpoint = Files.createDirectory(Path.of("checkpoint").toAbsolutePath());
            try (var files = Files.walk(world)) {
                for (var file : files.toList()) {
                    if (file.equals(world) || file.getFileName().toString().equals("session.lock") || Files.isSymbolicLink(file)) continue;
                    Files.copy(file, checkpoint.resolve(world.relativize(file)));
                }
            }
            long tick = actualTick(checkpoint.resolve("level.dat"));
            if (tick != level.getGameTime()) throw new IOException("Actual saved clock differs from live time");
            var trace = new CompoundTag();
            trace.putLong("time", tick);
            trace.putUUID("boot", BOOT);
            trace.putUUID("natal", parent);
            trace.putUUID("arena", arena);
            trace.put("observed", observed);
            NbtIo.writeCompressed(trace, checkpoint.resolve(TRACE));
            SavannaMod.LOGGER.info("[p8-history-disk] synthetic injected={} savedTime={} owner={} boot={} working={} archive={}",
                    observed.size(), tick, parent, BOOT, Math.min(32, observed.size()), Math.max(0, observed.size() - 32));
            h.succeed();
        } catch (IOException failure) {
            h.fail("Cannot save pressure checkpoint: " + failure.getMessage());
        }
    }
}

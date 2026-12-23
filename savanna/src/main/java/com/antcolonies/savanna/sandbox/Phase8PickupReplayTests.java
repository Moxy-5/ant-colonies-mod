package com.antcolonies.savanna.sandbox;

import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.LandReady;
import com.antcolonies.colony.LineageBrood.Sex;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.colony.Phase8DepartureAuthority;
import com.antcolonies.savanna.colony.Phase8DepartureAuthority.StarterProof;
import com.antcolonies.savanna.colony.Phase8Development;
import com.antcolonies.savanna.colony.Phase8FlightClock;
import com.antcolonies.savanna.colony.Phase8FlightRuntime;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Same predeparture contact, two branches: physical unload now and a fresh JVM from the contact save. */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
@EventBusSubscriber(modid = SavannaMod.MODID)
public final class Phase8PickupReplayTests {
    private static final String STAGE = System.getenv("TERMITE_P8_PICKUP");
    private static final String TRACE = "p8-pickup-trace.nbt", PREVIOUS = "p8-pickup-previous-level.dat";
    private static final UUID BOOT = UUID.randomUUID();
    private static CompoundTag prior;

    private Phase8PickupReplayTests() {}

    // Lazily resolved only by this opt-in test. Observe the actual controller witness, not a
    // second call to observeStarter. No production accessor grants another caller a pickup.
    private static final class Reads {
        private static final Field RUNTIME = field(Phase8FlightScene.class, "runtime");
        private static final Field CACHE = field(Phase8FlightRuntime.class, "pickup");
        private static final Field PROOF = field(Arrays.stream(Phase8FlightRuntime.class.getDeclaredClasses())
                .filter(c -> c.getSimpleName().equals("PreparedStarter")).findFirst().orElseThrow(), "proof");

        static Field field(Class<?> type, String name) {
            try {
                var f = type.getDeclaredField(name);
                f.setAccessible(true);
                return f;
            } catch (ReflectiveOperationException ex) { throw new AssertionError(ex); }
        }

        static StarterProof proof(Phase8FlightScene host, UUID member) {
            try {
                var cached = ((Map<?, ?>) CACHE.get(RUNTIME.get(host))).get(member);
                return cached == null ? null : (StarterProof) PROOF.get(cached);
            } catch (IllegalAccessException ex) { throw new AssertionError(ex); }
        }
    }

    private static Path disposable(MinecraftServer server) {
        var world = server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
        if (!(server instanceof GameTestServer) || !world.equals(Path.of("world").toAbsolutePath().normalize())
                || Files.isSymbolicLink(world)) throw new IllegalStateException("Expected a disposable GameTest world");
        return world;
    }

    private static long diskTime(Path file) throws IOException {
        var data = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap()).getCompound("Data");
        if (!data.contains("Time", Tag.TAG_LONG)) throw new IOException("Missing level.dat Time");
        return data.getLong("Time");
    }

    @SubscribeEvent
    public static void restoreDiskClock(ServerStartedEvent event) throws IOException {
        if (!"reopen".equals(STAGE) || !(event.getServer() instanceof GameTestServer)) return;
        var server = event.getServer();
        disposable(server);
        prior = NbtIo.readCompressed(Path.of(TRACE), NbtAccounter.unlimitedHeap());
        long tick = diskTime(Path.of(PREVIOUS));
        if (tick <= 0 || !prior.hasUUID("boot") || BOOT.equals(prior.getUUID("boot"))
                || !prior.hasUUID("member") || !prior.hasUUID("parent") || !prior.contains("bed", Tag.TAG_LONG)
                || !prior.contains("tick", Tag.TAG_LONG) || tick != prior.getLong("tick"))
            throw new IOException("Different contact save, missing identity or reused JVM");
        var level = server.getWorldData().overworldData();
        long initial = level.getGameTime();
        if (initial != tick) level.setGameTime(tick); // Restore only the actual disk Time, never diagnostic data.
        SavannaMod.LOGGER.info("[p8-pickup] oldBoot={} newBoot={} initial={} disk={}",
                prior.getUUID("boot"), BOOT, initial, tick);
    }

    @GameTest(template = "arena", batch = "p8_pickup_replay", timeoutTicks = 32500, skyAccess = true)
    public static void stressPhase8PickupReplay(GameTestHelper h) {
        var l = h.getLevel();
        disposable(l.getServer());
        var session = TermiteSandboxSession.get(l);
        if ("reopen".equals(STAGE)) {
            h.assertTrue(prior != null && session.activeFlight() != null && session.scene() != null,
                    "Expected the exact saved flight scene");
            var parent = session.lineageColony(l, false);
            h.assertTrue(parent != null && prior.getUUID("parent").equals(parent.getId())
                    && l.getGameTime() >= prior.getLong("tick"), "Different saved parent or clock");
            var added = ticket(l, session.scene().origin());
            h.onEachTick(follow(h, parent, prior.getUUID("member"), added, 200));
            return;
        }
        h.assertTrue("save".equals(STAGE), "Run only in the dedicated save and reopen GameTest worlds");
        var origin = h.absolutePos(new BlockPos(536, 30, 536));
        var added = ticket(l, origin);
        Runnable[] stage = new Runnable[1];
        stage[0] = () -> {
            var lo = Phase8Arena.min(origin);
            var hi = Phase8Arena.max(origin);
            if (!LandReady.box(l, lo.getX(), lo.getZ(), hi.getX(), hi.getZ())
                    || !l.isPositionEntityTicking(Phase8Arena.parent(origin, false))) return;
            session.startLineage(l, origin, TermiteSandboxSession.Kind.LINEAGE_FLIGHT);
            session.prepareRetainedPair(l, false);
            session.prepareFlightWeather(l);
            var c = session.lineageColony(l, false);
            var male = Phase8Development.loadedHomeAdults(l, c).stream().filter(a -> a.sex() == Sex.MALE)
                    .findFirst().orElseThrow().getUUID();
            long start = l.getGameTime();
            SavannaMod.LOGGER.info("[p8-pickup] prepared start={} parent={} male={} tickets={}",
                    start, c.getId(), male, added.size());
            stage[0] = () -> {
                long now = l.getGameTime();
                if (now - start < 24000) return;
                if (now - start == 24000) Phase8LaunchObservationTests.stock(l, c);
                var host = session.activeFlight();
                var proof = Reads.proof(host, male);
                if (proof == null) return;
                var body = Phase8Development.loadedHomeAdult(l, c, male, Sex.MALE);
                h.assertTrue(body != null && Phase8Development.ownsBody(l, body), "No living issued HOME body");
                var receipt = Phase8DepartureAuthority.authorize(l, c, body, proof).orElseThrow().starter();
                h.assertTrue(receipt != null && now == receipt.observedAt() && host.getLaunch(male) == null,
                        "Expected first genuine contact, not an old witness or a departure");
                checkpoint(l, c, male, receipt.source());
                h.assertTrue(Reads.proof(host, male) == proof
                        && Phase8DepartureAuthority.authorize(l, c, body, proof).isPresent(),
                        "Contact was already invalid at ticket drop");
                SavannaMod.LOGGER.info("[p8-pickup] snapshot={} boot={} member={} feet={} bed={} token={} ageAtDrop={}",
                        now, BOOT, male, body.position(), receipt.source(), receipt.token(), now - receipt.observedAt());
                release(l, added);
                stage[0] = new Runnable() {
                    long absent = -1;
                    @Override public void run() {
                        long t = l.getGameTime();
                        checkHome(h, c, male);
                        boolean gone = !LandReady.at(l, c.getCenter()) && !LandReady.at(l, receipt.source())
                                && l.getEntity(male) == null;
                        if (!gone && absent < 0) return;
                        h.assertTrue(gone, "Unobserved portion of gap was interrupted");
                        if (absent < 0) {
                            absent = t;
                            SavannaMod.LOGGER.info("[p8-pickup] absent={} center=false bed=false body=null cached={}",
                                    t, Reads.proof(host, male) != null);
                        }
                        if (t - absent < 1260) return;
                        h.assertTrue(Reads.proof(host, male) == null, "Expired pickup retained during absence");
                        SavannaMod.LOGGER.info("[p8-pickup] reload={} absentFor={} cache=false", t, t - absent);
                        stage[0] = follow(h, c, male, ticket(l, origin), 80);
                    }
                };
            };
        };
        h.onEachTick(() -> stage[0].run());
    }

    private static void checkHome(GameTestHelper h, Colony parent, UUID member) {
        var l = h.getLevel();
        h.assertTrue(Phase8Development.issuedHomeMembers(l, parent).get(member) == Sex.MALE
                && Phase8Development.departureFor(l, parent.getId(), member) == null,
                "Male lost HOME or received an unobserved departure");
    }

    private static Runnable follow(GameTestHelper h, Colony parent, UUID member, List<ChunkPos> tickets, int ticks) {
        var l = h.getLevel();
        var host = TermiteSandboxSession.get(l).activeFlight();
        long[] seen = {-1};
        return () -> {
            checkHome(h, parent, member);
            h.assertTrue(Reads.proof(host, member) == null, "Stale contact replayed after interrupted rain");
            var body = Phase8Development.loadedHomeAdult(l, parent, member, Sex.MALE);
            if (body == null || !l.isPositionEntityTicking(parent.getCenter())) {
                h.assertTrue(seen[0] < 0, "Rejoined male disappeared again");
                return;
            }
            long now = l.getGameTime();
            if (seen[0] < 0) seen[0] = now;
            if (now - seen[0] < ticks) return;
            var clock = Phase8Development.flightClock(l, parent, host.id(),
                    new Phase8FlightClock.LaunchGates(true, true, true, false));
            h.assertTrue(body.isAlive() && Phase8Development.ownsBody(l, body) && clock != null
                    && !clock.mayDepart(), "Unseen rain was replayed or the living body changed owner");
            SavannaMod.LOGGER.info("[p8-pickup] stage={} first={} now={} member={} feet={} home=true cache=false departure=null clock={}",
                    STAGE, seen[0], now, member, body.position(), clock);
            release(l, tickets);
            h.succeed();
        };
    }

    private static List<ChunkPos> ticket(ServerLevel l, BlockPos origin) {
        var added = new ArrayList<ChunkPos>();
        var lo = Phase8Arena.min(origin);
        var hi = Phase8Arena.max(origin);
        for (int x = (lo.getX() >> 4) - 1; x <= (hi.getX() >> 4) + 1; x++)
            for (int z = (lo.getZ() >> 4) - 1; z <= (hi.getZ() >> 4) + 1; z++)
                if (l.setChunkForced(x, z, true)) added.add(new ChunkPos(x, z));
        return added;
    }

    private static void release(ServerLevel l, List<ChunkPos> added) {
        for (var pos : added) l.setChunkForced(pos.x, pos.z, false);
    }

    private static void checkpoint(ServerLevel l, Colony c, UUID male, BlockPos bed) {
        var server = l.getServer();
        try {
            var world = disposable(server);
            var copy = Path.of("checkpoint").toAbsolutePath();
            ColonyManager.get(l).markChanged();
            TermiteSandboxSession.get(l).setDirty();
            server.saveEverything(true, true, true);
            Files.createDirectory(copy);
            try (var files = Files.walk(world)) {
                for (var f : files.toList()) {
                    if (world.equals(f) || f.getFileName().toString().equals("session.lock") || Files.isSymbolicLink(f)) continue;
                    Files.copy(f, copy.resolve(world.relativize(f)));
                }
            }
            if (diskTime(copy.resolve("level.dat")) != l.getGameTime()) throw new IOException("Contact tick mismatch");
            var note = new CompoundTag();
            note.putUUID("boot", BOOT);
            note.putLong("tick", l.getGameTime());
            note.putUUID("parent", c.getId());
            note.putUUID("member", male);
            note.putLong("bed", bed.asLong());
            NbtIo.writeCompressed(note, copy.resolve(TRACE));
        } catch (IOException e) { throw new AssertionError(e); }
    }
}

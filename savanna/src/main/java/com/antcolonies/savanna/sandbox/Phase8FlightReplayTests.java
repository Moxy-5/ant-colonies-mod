package com.antcolonies.savanna.sandbox;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.LineageBrood.Sex;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.colony.Phase8Development;
import com.antcolonies.savanna.colony.Phase8FlightProgress;
import com.antcolonies.savanna.colony.Phase8FlightProgress.Stage;
import com.antcolonies.savanna.entity.TermiteAlateEntity;
import com.antcolonies.savanna.entity.TermiteAlateEntity.AdultLook;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Each stage has its own new JVM. The trace is only an observer expectation, never a ledger/entity input. */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
@EventBusSubscriber(modid = SavannaMod.MODID)
public final class Phase8FlightReplayTests {
    private static final String STAGE = System.getenv("TERMITE_P8_FLIGHT");
    private static final String TRACE = "p8-flight-trace.nbt";
    private static final long PID = ProcessHandle.current().pid();
    private static final UUID BOOT = UUID.randomUUID();
    private static Witness previous;

    private record Witness(long tick, UUID boot, long pid, Phase8FlightProgress progress, Vec3 position) {}

    @SubscribeEvent
    public static void restoreSavedWorldTime(ServerStartedEvent event) throws IOException {
        if (!List.of("land", "blocked-landing", "dawn").contains(STAGE == null ? "" : STAGE)) return;
        var server = event.getServer();
        if (!(server instanceof GameTestServer) || !isDisposable(server.getWorldPath(LevelResource.ROOT)))
            throw new IllegalStateException("Flight replay requires its isolated disposable GameTest world.");
        var t = NbtIo.readCompressed(Path.of(TRACE), NbtAccounter.unlimitedHeap());
        long saved = actualTick(Path.of("p8-flight-previous-level.dat"));
        if (t.getLong("time") != saved || t.getUUID("boot").equals(BOOT))
            throw new IllegalStateException("Not a fresh process and matching actual saved world clock.");
        var progress = Phase8FlightProgress.read(t.getCompound("observed"), saved).orElseThrow();
        var pos = new Vec3(t.getDouble("x"), t.getDouble("y"), t.getDouble("z"));
        previous = new Witness(saved, t.getUUID("boot"), t.getLong("pid"), progress, pos);
        long testBootTime = server.getWorldData().overworldData().getGameTime();
        // The GameTest shard may reset its clock. Restore Time only from the previous actual level.dat.
        // Native session, parents, body, coordinates, route, shed and withdrawal are never patched/re-synthesized.
        if (testBootTime != saved) server.getWorldData().overworldData().setGameTime(saved);
        SavannaMod.LOGGER.info("[p8-flight-replay] stage={} pid={} boot={} oldPid={} oldBoot={} savedTime={} testBootTime={} expectedStage={}",
                STAGE, PID, BOOT, previous.pid(), previous.boot(), saved, testBootTime, progress.stage());
    }

    @GameTest(template = "arena", batch = "p8_flight_replay", skyAccess = true, timeoutTicks = 34000)
    public static void phase8NativeFlightAcrossRestart(GameTestHelper h) {
        var level = h.getLevel();
        var session = TermiteSandboxSession.get(level);
        if ("flight".equals(STAGE)) {
            var scene = session.startLineage(level, h.absolutePos(new BlockPos(32, 30, 24)), TermiteSandboxSession.Kind.LINEAGE_FLIGHT);
            var parent = session.lineageColony(level, false);
            h.assertTrue(parent != null, "Exact 8B scene lacks its parent");
            session.prepareRetainedPair(level, false);
            UUID female = Phase8Development.loadedHomeAdults(level, parent).stream()
                    .filter(a -> a.sex() == Sex.FEMALE).map(TermiteAlateEntity::getUUID).findFirst().orElseThrow();
            session.prepareFlightWeather(level); // prepared adults/weather; no starter stock, partner, routes or movement injected
            h.onEachTick(() -> {
                var row = Phase8Development.departureFor(level, parent.getId(), female);
                if (row == null || row.progress().stage() != Stage.CRUISE) return;
                var p = row.progress();
                var body = observedBody(level, p);
                if (body == null || body.getY() < p.course().outlet().getY() + 5
                        || body.position().distanceToSqr(Vec3.atBottomCenterOf(p.course().outlet())
                                .with(net.minecraft.core.Direction.Axis.Y, p.course().cruiseY())) < 1) return;
                h.assertTrue(p.shedAt() == -1 && body.adultLook() == AdultLook.AIRBORNE && body.isNoGravity(),
                        "Checkpoint was not a native physical flight");
                observeExact(level, session, p.natal(), p.member(), "airborne-checkpoint");
                checkpoint(h, p, body);
            });
            return;
        }
        if (previous == null) {
            h.fail("Run the fresh-process 8B fixture with its recorded checkpoint.");
            return;
        }
        var original = previous.progress();
        var scene = session.scene();
        h.assertTrue(scene != null && scene.kind() == TermiteSandboxSession.Kind.LINEAGE_FLIGHT
                && scene.colonyId().equals(original.natal()) && session.activeFlight() != null
                && level.getGameTime() >= previous.tick(), "Restart did not open the original owner and scene");
        keepArenaTicking(level, scene); // controlled load envelope only; no chunk or shape is fabricated
        boolean blocked = "blocked-landing".equals(STAGE);
        boolean dawn = "dawn".equals(STAGE);
        boolean[] reObserved = {false};
        boolean[] progressed = {false};
        long[] lastExact = {-1};
        if (blocked) {
            var landing = original.course().landing();
            h.assertTrue(original.stage() == Stage.CRUISE && level.isEmptyBlock(landing)
                    && level.setBlock(landing, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE),
                    "Could not place the controlled dry obstacle at the saved landing cell");
            SavannaMod.LOGGER.info("[p8-flight-replay] controlled static blocker at {} for {}", landing, original.member());
        }
        h.onEachTick(() -> {
            long now = level.getGameTime();
            var row = Phase8Development.departureFor(level, original.natal(), original.member());
            if (row == null) {
                if (h.getTick() % 100 == 0) observeExact(level, session, original.natal(), original.member(), "owner-unavailable");
                return;
            }
            var p = row.progress();
            h.assertTrue(sameFlight(original, p) && p.changedAt() >= original.changedAt(),
                    "Original stable body, course, weather spell, generation or departure timestamp changed");
            var b = observedBody(level, p);
            if (b != null && b.isAlive() && level.isPositionEntityTicking(b.blockPosition())) {
                if (!reObserved[0]) {
                    h.assertTrue(dawn ? p.shedAt() == original.shedAt() && b.adultLook() == AdultLook.SHED
                                    : p.stage().airborne() && p.shedAt() == -1 && b.adultLook() == AdultLook.AIRBORNE,
                            "Saved live body did not re-enter with its authoritative flight/shed projection");
                    reObserved[0] = true;
                    observeExact(level, session, p.natal(), p.member(), "first-native-reentry");
                }
                progressed[0] |= b.position().distanceToSqr(previous.position()) > 1;
                lastExact[0] = now;
            }
            if (dawn) {
                if (reObserved[0] && (now - previous.tick() <= 120 || (now - previous.tick()) % 1000 == 0)
                        && h.getTick() % 20 == 0) {
                    observeExact(level, session, p.natal(), p.member(), "live-ground-after-reentry");
                }
                h.assertTrue(original.shedAt() >= 0 && original.shedAt() == p.shedAt(), "Wings re-shed or the original landing was lost");
                if (row.diedAt() >= 0) {
                    observeExact(level, session, p.natal(), p.member(), "confirmed-death-before-dawn");
                    h.fail("Exact known alate died; no alive dawn withdrawal proof.");
                }
                if (row.withdrawnAt() < 0) return;
                observeExact(level, session, p.natal(), p.member(), "terminal-after-dawn");
                h.assertTrue(reObserved[0] && lastExact[0] >= p.changedAt() - 2
                        && p.stage() == Stage.FAILED_GROUNDED && row.diedAt() == -1 && row.seal() == null,
                        "Unseen/interleaved removal is not a positively observed unpaired alive dawn");
                h.succeed();
                return;
            }
            if (row.diedAt() >= 0) {
                observeExact(level, session, p.natal(), p.member(), "confirmed-death-after-flight");
                h.fail("Exact flight ended in the real death journal before this proof completed.");
            }
            if (blocked) {
                if (p.stage() != Stage.FAILED) return;
                observeExact(level, session, p.natal(), p.member(), "observed-blocked-flight");
                h.assertTrue(reObserved[0] && progressed[0] && b != null && b.isAlive() && p.shedAt() == -1
                        && row.diedAt() == -1 && row.seal() == null
                        && level.getBlockState(p.course().landing()).is(Blocks.STONE),
                        "Blocked descent was skipped, inferred dead, or incorrectly shed");
                h.succeed();
                return;
            }
            if (p.stage() != Stage.GROUNDED || b == null || !b.isAlive()) return;
            h.assertTrue(reObserved[0] && progressed[0] && p.shedAt() == p.changedAt() && p.shedAt() > previous.tick()
                    && b.position().distanceToSqr(Vec3.atBottomCenterOf(p.course().landing())) < .01
                    && b.adultLook() == AdultLook.SHED && b.fallDistance == 0,
                    "Silent or synthetic resume/landing/wing-shed, or powered descent booked as a vanilla fall");
            observeExact(level, session, p.natal(), p.member(), "landed-after-process-reentry");
            checkpoint(h, p, b);
        });
    }

    private static boolean sameFlight(Phase8FlightProgress a, Phase8FlightProgress b) {
        return a.member().equals(b.member()) && a.natal().equals(b.natal()) && a.sex() == b.sex()
                && a.generation() == b.generation() && a.spell() == b.spell() && a.departedAt() == b.departedAt()
                && a.course().equals(b.course()) && java.util.Objects.equals(a.starter(), b.starter());
    }

    private static TermiteAlateEntity observedBody(ServerLevel level, Phase8FlightProgress p) {
        return level.getEntity(p.member()) instanceof TermiteAlateEntity b && p.natal().equals(b.natal())
                && p.sex() == b.sex() ? b : null;
    }

    @SubscribeEvent
    public static void traceExactNativeDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof TermiteAlateEntity body) || !(body.level() instanceof ServerLevel level)
                || !(level.getServer() instanceof GameTestServer) || body.natal() == null) return;
        var row = Phase8Development.departureFor(level, body.natal(), body.getUUID());
        if (row == null || row.progress().sex() != body.sex()) return;
        SavannaMod.LOGGER.info("[p8-exact-flight-death] t={} owner={} member={} stage={} shed={} receipt={} cause={} feet={} fall={}",
                level.getGameTime(), body.natal(), body.getUUID(), row.progress().stage(), row.progress().shedAt(),
                row.diedAt(), event.getSource().getMsgId(), body.position(), body.fallDistance);
    }

    /** Active-list absence is not physical loss, a terminal reason, or successful withdrawal. */
    static void observeExact(ServerLevel level, TermiteSandboxSession session, UUID natal, UUID member, String event) {
        var c = ColonyManager.get(level).getColony(natal);
        var actual = level.getEntity(member);
        var b = actual instanceof TermiteAlateEntity body && natal.equals(body.natal()) ? body : null;
        var row = Phase8Development.departureFor(level, natal, member);
        SavannaMod.LOGGER.info("[p8-exact-flight] event={} t={} owner={} member={} ownerLoaded={} scope={} stage={} departure={} "
                        + "shed={} death={} withdrawal={} seal={} tracked={} bodyMatches={} alive={} feet={} grounded={} health={} fall={} look={}",
                event, level.getGameTime(), natal, member, c != null, c == null ? null : session.flightArenaFor(level, c),
                row == null ? "unknown" : row.progress().stage(), row == null ? null : row.progress().departedAt(),
                row == null ? null : row.progress().shedAt(), row == null ? null : row.diedAt(),
                row == null ? null : row.withdrawnAt(), row == null ? null : row.seal(), actual != null, b != null,
                b == null ? null : b.isAlive(), b == null ? null : b.position(), b == null ? null : b.onGround(),
                b == null ? null : b.getHealth(), b == null ? null : b.fallDistance, b == null ? null : b.adultLook());
    }

    private static boolean isDisposable(Path world) {
        return world.toAbsolutePath().normalize().equals(Path.of("world").toAbsolutePath().normalize());
    }

    private static void keepArenaTicking(ServerLevel level, TermiteSandboxSession.Scene scene) {
        var min = scene.min();
        var max = scene.max();
        for (int x = (min.getX() >> 4) - 1; x <= (max.getX() >> 4) + 1; x++)
            for (int z = (min.getZ() >> 4) - 1; z <= (max.getZ() >> 4) + 1; z++)
                level.setChunkForced(x, z, true);
    }

    private static long actualTick(Path levelDat) throws IOException {
        var data = NbtIo.readCompressed(levelDat, NbtAccounter.unlimitedHeap()).getCompound("Data");
        if (!data.contains("Time", Tag.TAG_LONG)) throw new IllegalStateException("No native saved clock in level.dat");
        return data.getLong("Time");
    }

    private static void checkpoint(GameTestHelper h, Phase8FlightProgress progress, TermiteAlateEntity b) {
        var level = h.getLevel();
        var server = level.getServer();
        Path world = server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
        try {
            if (!(server instanceof GameTestServer) || !isDisposable(world)) throw new IOException("Not an isolated GameTest shard");
            ColonyManager.get(level).markChanged();
            server.saveEverything(true, true, true);
            Path snapshot = Files.createDirectory(Path.of("checkpoint").toAbsolutePath());
            try (var paths = Files.walk(world)) {
                for (var src : paths.toList()) {
                    if (src.equals(world) || src.getFileName().toString().equals("session.lock") || Files.isSymbolicLink(src)) continue;
                    Files.copy(src, snapshot.resolve(world.relativize(src)));
                }
            }
            long tick = actualTick(snapshot.resolve("level.dat"));
            if (tick != level.getGameTime()) throw new IOException("Saved clock and live clock disagree");
            var note = new CompoundTag();
            note.putLong("time", tick); note.putUUID("boot", BOOT); note.putLong("pid", PID);
            note.put("observed", progress.save());
            note.putDouble("x", b.getX()); note.putDouble("y", b.getY()); note.putDouble("z", b.getZ());
            NbtIo.writeCompressed(note, snapshot.resolve(TRACE));
            SavannaMod.LOGGER.info("[p8-flight-replay] stage={} savedTime={} pid={} boot={} owner={} member={} flightStage={} position={} shed={}",
                    STAGE, tick, PID, BOOT, progress.natal(), progress.member(), progress.stage(), b.position(), progress.shedAt());
            h.succeed();
        } catch (IOException e) {
            h.fail("Native flight checkpoint could not be written: " + e.getMessage());
        }
    }
}

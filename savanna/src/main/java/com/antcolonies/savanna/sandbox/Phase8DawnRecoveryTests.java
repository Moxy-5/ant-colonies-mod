package com.antcolonies.savanna.sandbox;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.LandReady;
import com.antcolonies.colony.LineageBrood.Sex;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.colony.Phase8Development;
import com.antcolonies.savanna.colony.Phase8FlightProgress;
import com.antcolonies.savanna.entity.TermiteAlateEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** F05. Synthetic ground histories, real chunk unload, private clock, contact, failure and live withdrawal.
 * Default: same process. TERMITE_P8_DAWN_WRAP=save then resume: separate disposable GameTest JVMs. */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
@EventBusSubscriber(modid = SavannaMod.MODID)
public final class Phase8DawnRecoveryTests {
    private static final String STAGE = System.getenv("TERMITE_P8_DAWN_WRAP");
    private static final String TRACE = "p8-dawn-trace.nbt";
    private static final UUID BOOT = UUID.randomUUID();
    private static Witness saved;

    private record Witness(long when, UUID parent, UUID pair, Phase8FlightProgress missing) {}

    @SubscribeEvent
    public static void restoreWorldClock(ServerStartedEvent event) throws IOException {
        if (!"resume".equals(STAGE) || !(event.getServer() instanceof GameTestServer server)) return;
        if (!disposable(server.getWorldPath(LevelResource.ROOT))) throw new IOException("Expected isolated GameTest world");
        var tag = NbtIo.readCompressed(Path.of(TRACE), NbtAccounter.unlimitedHeap());
        long tick = time(Path.of("p8-dawn-previous-level.dat"));
        if (tag.getLong("time") != tick || BOOT.equals(tag.getUUID("boot")) || tag.getInt("absent") != 1_000)
            throw new IOException("Not a new process or an entire real unloaded dawn");
        saved = new Witness(tick, tag.getUUID("parent"), tag.getUUID("pair"),
                Phase8FlightProgress.read(tag.getCompound("missing"), tick).orElseThrow());
        // Restore only the previous actual level.dat clock if the GameTest runner reset it.
        var data = server.getWorldData().overworldData();
        if (data.getGameTime() != tick) data.setGameTime(tick);
        SavannaMod.LOGGER.info("[p8-dawn-replay] priorBoot={} boot={} realSavedTick={} parent={} absent={}",
                tag.getUUID("boot"), BOOT, tick, saved.parent(), saved.missing().member());
    }

    @GameTest(template = "arena", skyAccess = true, timeoutTicks = 41_500, batch = "p8_dawn_wrap")
    public static void phase8DawnReturnsAfterWrap(GameTestHelper h) {
        var level = h.getLevel();
        var session = TermiteSandboxSession.get(level);
        if ("resume".equals(STAGE)) {
            h.assertTrue(saved != null && level.getGameTime() >= saved.when() && session.activeFlight() != null
                    && session.scene().colonyId().equals(saved.parent()), "Previous dawn scene not restored");
            checkReturn(h, saved, null);
            return;
        }
        var nearby = h.absolutePos(new BlockPos(560, 30, 560));
        var origin = new BlockPos((nearby.getX() >> 4) * 16 + 15, nearby.getY(), (nearby.getZ() >> 4) * 16 + 8);
        int cx = origin.getX() >> 4, cz = origin.getZ() >> 4;
        for (int x = cx - 3; x < cx; x++)
            for (int z = cz - 2; z <= cz + 2; z++) level.setChunkForced(x, z, true);
        east(level, origin, true);
        var remote = origin.offset(24, 0, -4);
        var loaded = origin.offset(-38, 0, -4);
        var gate = origin.offset(-36, 0, 9);
        var priorGate = origin.offset(-41, 0, 4);
        new Phase8EncounterFixture.BeforeHost(h) {
            long start = -1;
            int absent;
            Phase8EncounterFixture scene;
            TermiteAlateEntity missing, watch, f, m, priorF, priorM;
            UUID pair;
            @Override public void run() {
                long now = level.getGameTime();
                if (start < 0) {
                    if (now % 5 != 4 || !LandReady.round(level, origin, 42) || !level.isPositionEntityTicking(remote)
                            || !level.isPositionEntityTicking(loaded)) return;
                    session.startLineage(level, origin, TermiteSandboxSession.Kind.LINEAGE_FLIGHT);
                    start = now;
                    scene = new Phase8EncounterFixture(level, start);
                }
                long dt = now - start;
                if (dt < 34_200) return;
                if (dt == 34_200) {
                    missing = scene.add(false, Sex.FEMALE, 1, remote, 0, 0, true);
                    watch = scene.add(false, Sex.FEMALE, 2, loaded, 0, 0, true);
                    f = scene.add(false, Sex.FEMALE, 3, gate, -.25, 0, true);
                    m = scene.add(false, Sex.MALE, 4, gate, .25, 0, true);
                    priorF = scene.add(false, Sex.FEMALE, 5, priorGate, -.25, 0, true);
                    priorM = scene.add(false, Sex.MALE, 6, priorGate, .25, 0, true);
                    scene.install();
                    var history = scene.row(watch).progress();
                    var natal = session.lineageColony(level, false);
                    var offByOne = history.save();
                    offByOne.putLong("spell", history.spell() - 1);
                    var mismatched = Phase8FlightProgress.read(offByOne, now).orElseThrow();
                    h.assertTrue(scene.host.firstDawn(level, natal, history) == start + 36_201
                            && mismatched.dawnCutoff() == start + 36_200
                            && scene.host.firstDawn(level, natal, mismatched) == -1,
                            "The deadline ignored the persisted weather origin");
                    level.setBlockAndUpdate(gate, Blocks.GLASS_PANE.defaultBlockState());
                    level.setBlockAndUpdate(priorGate, Blocks.GLASS_PANE.defaultBlockState());
                    h.assertTrue(!scene.touch(f, m) && !scene.touch(priorF, priorM), "A pane permitted early contact");
                }
                if (dt == 34_800) east(level, origin, false);
                if (dt == 36_196) {
                    level.setBlockAndUpdate(priorGate, Blocks.AIR.defaultBlockState());
                    h.assertTrue(scene.touch(priorF, priorM) && !scene.touch(f, m), "No genuine pre-dawn opportunity");
                }
                if (dt == 36_201) {
                    var existing = scene.pair(priorF);
                    h.assertTrue(existing != null && existing.equals(scene.pair(priorM)) && existing.pairedAt() == now - 5
                            && scene.pair(f) == null && now % 5 == 0 && !scene.touch(f, m), "No distinct pre-cutoff contact");
                    pair = existing.id();
                    level.setBlockAndUpdate(gate, Blocks.AIR.defaultBlockState());
                    h.assertTrue(scene.touch(f, m), "Exact boundary control not physically eligible");
                    SavannaMod.LOGGER.info("[p8-dawn-replay] cutoff={} earlierPair={} physicalOpportunityAtCutoff=true", now, existing);
                }
                if (dt >= 36_201 && dt < 37_201) {
                    h.assertTrue(!LandReady.at(level, remote) && level.getEntity(missing.getUUID()) == null
                            && LandReady.at(level, loaded) && scene.row(missing).activeBody(),
                            "Did not isolate genuine full-band absence without loss");
                    absent++;
                }
                if (dt == 37_220) {
                    for (var loose : new TermiteAlateEntity[] {watch, f, m}) {
                        var row = scene.row(loose);
                        h.assertTrue(scene.pair(loose) == null && row.diedAt() == -1
                                && row.progress().stage() == Phase8FlightProgress.Stage.FAILED_GROUNDED
                                && row.progress().changedAt() == start + 36_201 && row.withdrawnAt() > row.progress().changedAt(),
                                "A loose live member was admitted at dawn or did not withdraw exactly once");
                    }
                    h.assertTrue(absent == 1_000 && scene.row(missing).activeBody() && scene.pair(priorF).id().equals(pair)
                            && scene.host.pairs().size() == 1, "Absence, dawn tie or committed pair was not preserved");
                    var witness = new Witness(now, missing.natal(), pair, scene.row(missing).progress());
                    SavannaMod.LOGGER.info("[p8-dawn-replay] fullBandAbsent={} liveWithdrawal={} persistedPair={} returnPending={}",
                            absent, scene.row(watch).withdrawnAt(), pair, witness.missing().member());
                    if ("save".equals(STAGE)) {
                        checkpoint(level, witness, absent);
                        done();
                    } else {
                        // Continue with the same level and same saved member, restoring only the east tickets.
                        checkReturn(h, witness, missing);
                        stop();
                    }
                }
            }
        };
    }

    private static void checkReturn(GameTestHelper h, Witness witness, TermiteAlateEntity earlier) {
        var level = h.getLevel();
        var host = TermiteSandboxSession.get(level).activeFlight();
        var p = witness.missing();
        var origin = TermiteSandboxSession.get(level).scene().origin();
        east(level, origin, true);
        new Phase8EncounterFixture.BeforeHost(h) {
            long returned = -1, withdrawal = -1;
            @Override public void run() {
                long now = level.getGameTime();
                if (returned < 0) {
                    if (!LandReady.at(level, p.course().landing()) || !(level.getEntity(p.member()) instanceof TermiteAlateEntity body)) return;
                    h.assertTrue(body != earlier && body.isAlive() && body.sex() == p.sex() && p.natal().equals(body.natal()),
                            "Missing or wrong physical identity after actual chunk return");
                    body.setNoAi(false);
                    returned = now;
                }
                var row = Phase8Development.departureFor(level, witness.parent(), p.member());
                h.assertTrue(row != null && row.diedAt() == -1 && row.seal() == null && row.progress().shedAt() == p.shedAt()
                        && row.progress().course().equals(p.course()) && host.pairs().size() == 1
                        && host.pairs().getFirst().id().equals(witness.pair()), "Re-entry changed a live identity or prior link");
                if (row.withdrawnAt() > 0 && withdrawal == -1) withdrawal = row.withdrawnAt();
                if (now - returned < 300) return;
                h.assertTrue(row.progress().stage() == Phase8FlightProgress.Stage.FAILED_GROUNDED
                        && row.progress().changedAt() == returned && withdrawal > returned && row.withdrawnAt() == withdrawal
                        && !row.activeBody() && level.getEntity(p.member()) == null, "A missed dawn renewed an opportunity");
                SavannaMod.LOGGER.info("[p8-dawn-replay] stage={} member={} reappeared={} failed={} withdrawal={} retainedShed={} death={} stableTicks=300",
                        STAGE, p.member(), returned, row.progress().changedAt(), withdrawal, p.shedAt(), row.diedAt());
                done();
            }
        };
    }

    private static void east(ServerLevel level, BlockPos origin, boolean load) {
        int cx = origin.getX() >> 4, cz = origin.getZ() >> 4;
        for (int x = cx; x <= cx + 4; x++)
            for (int z = cz - 2; z <= cz + 2; z++) level.setChunkForced(x, z, load);
    }

    private static boolean disposable(Path world) {
        return world.toAbsolutePath().normalize().equals(Path.of("world").toAbsolutePath().normalize());
    }

    private static long time(Path levelFile) throws IOException {
        var data = NbtIo.readCompressed(levelFile, NbtAccounter.unlimitedHeap()).getCompound("Data");
        if (!data.contains("Time", Tag.TAG_LONG)) throw new IOException("No actual saved clock");
        return data.getLong("Time");
    }

    private static void checkpoint(ServerLevel level, Witness witness, int absent) {
        var server = level.getServer();
        Path world = server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
        try {
            if (!(server instanceof GameTestServer) || !disposable(world)) throw new IOException("Not a disposable GameTest server");
            ColonyManager.get(level).markChanged();
            server.saveEverything(true, true, true);
            var snapshot = Files.createDirectory(Path.of("checkpoint").toAbsolutePath());
            try (var files = Files.walk(world)) {
                for (var file : files.toList()) {
                    if (file.equals(world) || file.getFileName().toString().equals("session.lock") || Files.isSymbolicLink(file)) continue;
                    Files.copy(file, snapshot.resolve(world.relativize(file)));
                }
            }
            if (time(snapshot.resolve("level.dat")) != witness.when()) throw new IOException("Actual saved clock mismatch");
            var tag = new CompoundTag();
            tag.putLong("time", witness.when());
            tag.putUUID("boot", BOOT);
            tag.putUUID("parent", witness.parent());
            tag.putUUID("pair", witness.pair());
            tag.putInt("absent", absent);
            tag.put("missing", witness.missing().save());
            NbtIo.writeCompressed(tag, snapshot.resolve(TRACE));
            SavannaMod.LOGGER.info("[p8-dawn-replay] stage=save boot={} clock={} missing={}", BOOT, witness.when(), witness.missing().member());
        } catch (IOException ex) {
            throw new IllegalStateException("Could not save the isolated dawn checkpoint", ex);
        }
    }
}

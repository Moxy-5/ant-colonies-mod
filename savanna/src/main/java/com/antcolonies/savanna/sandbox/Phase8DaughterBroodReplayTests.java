package com.antcolonies.savanna.sandbox;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.LandReady;
import com.antcolonies.colony.RoyalLineage;
import com.antcolonies.entity.AntEggEntity;
import com.antcolonies.savanna.SavannaMod;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** A separate disposable-world handoff proof; supported native carry/placement, never reconstructed state. */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
@EventBusSubscriber(modid = SavannaMod.MODID)
public final class Phase8DaughterBroodReplayTests {
    private static final String STAGE = System.getenv("TERMITE_P8_BROOD");
    private static final String NOTE = "p8-daughter-brood-trace.nbt";
    private static final UUID BOOT = UUID.randomUUID();
    private static final long PID = ProcessHandle.current().pid();
    private static CompoundTag trace;

    private Phase8DaughterBroodReplayTests() {}

    @SubscribeEvent public static void readActualWorldTime(ServerStartedEvent event) throws IOException {
        if (!"place".equals(STAGE) && !"hatch".equals(STAGE)) return;
        var server = event.getServer();
        world(server);
        trace = NbtIo.readCompressed(Path.of(NOTE), NbtAccounter.unlimitedHeap());
        String previous = "place".equals(STAGE) ? "carry" : "place";
        long savedAt = time(Path.of("p8-daughter-brood-previous-level.dat"));
        if (!previous.equals(trace.getString("stage")) || !trace.hasUUID("boot") || trace.getUUID("boot").equals(BOOT)
                || !trace.contains("pid", Tag.TAG_LONG) || trace.getLong("pid") == PID || trace.getLong("tick") != savedAt) {
            throw new IllegalStateException("Invalid daughter brood disk checkpoint, trace or fresh-process boundary");
        }
        // Some GameTest shards replace their test clock; restore the actual saved level.dat Time only.
        if (server.getWorldData().overworldData().getGameTime() != savedAt) server.getWorldData().overworldData().setGameTime(savedAt);
        SavannaMod.LOGGER.info("[p8-brood-replay] fresh phase={} now={} pid={} boot={} previousPid={} previousBoot={}",
                STAGE, savedAt, PID, BOOT, trace.getLong("pid"), trace.getUUID("boot"));
    }

    @GameTest(template = "arena", batch = "phase8_daughter_brood_replay", timeoutTicks = 29000, skyAccess = true)
    public static void phase8DaughterCarriedBroodAcrossRestart(GameTestHelper h) {
        var level = h.getLevel();
        if ("carry".equals(STAGE)) {
            Phase8LiveBindingFixture.startWithPublished(h, proof -> {
                var child = proof.child();
                long started = level.getGameTime();
                return () -> {
                    long now = level.getGameTime();
                    h.assertTrue(now - started < 2400, "no native committed daughter egg came within the exact live king's custody");
                    var king = child.getKing(level);
                    h.assertTrue(king != null && child.isFounding(), "native daughter king or founding state disappeared");
                    if (!king.isCarryingEgg()) {
                        var egg = child.brood().getEggs(level).stream().filter(e -> e.commitment() != null && e.getHatchAt() > now + 150
                                && e.distanceToSqr(king) <= 2.25).findFirst().orElse(null);
                        // Explicit bounded controlled pickup through the real native transfer; never synthesize eggs.
                        if (egg == null || !child.brood().gatherFoundingEgg(level, king, egg)) return;
                    }
                    king.setNoAi(true);
                    king.getNavigator().stop();
                    var current = census(h, child, proof.seal());
                    var held = current.young().stream().filter(w -> w.stage() == Phase8DaughterBroodProbe.Stage.CARRIED_EGG
                            && king.getUUID().equals(w.actor())).findFirst().orElseThrow();
                    h.assertTrue(held.clock() > 0 && current.owners(held.identity().id()).size() == 1,
                            "no exclusive saved daughter egg on the original physical king");
                    checkpoint(h, child, held, king.getUUID());
                };
            });
            return;
        }
        if (trace == null || !("place".equals(STAGE) || "hatch".equals(STAGE))) {
            h.fail("Run the isolated three-process daughter brood replay.");
            return;
        }
        var owner = trace.getCompound("birth");
        var child = ColonyManager.get(level).getColony(owner.getUUID("daughter"));
        h.assertTrue(child != null && birth(child).equals(owner), "different native daughter after process restart");
        var seal = actualSeal(level, child);
        var added = new ArrayList<ChunkPos>();
        var center = child.getCenter();
        for (int x = (center.getX() - 8) >> 4; x <= (center.getX() + 8) >> 4; x++) {
            for (int z = (center.getZ() - 10) >> 4; z <= (center.getZ() + 4) >> 4; z++) {
                if (level.setChunkForced(x, z, true)) added.add(new ChunkPos(x, z));
            }
        }
        Runnable release = () -> { added.forEach(c -> level.setChunkForced(c.x, c.z, false)); added.clear(); };
        UUID young = trace.getUUID("young");
        UUID carrier = trace.getUUID("carrier");
        if ("place".equals(STAGE)) {
            h.runAtTickTime(35, () -> {
                var king = child.getKing(level);
                var before = census(h, child, seal).owners(young);
                h.assertTrue(king != null && king.getUUID().equals(carrier) && king.isNoAi() && king.isCarryingEgg()
                        && before.size() == 1 && before.getFirst().stage() == Phase8DaughterBroodProbe.Stage.CARRIED_EGG
                        && before.getFirst().clock() == trace.getLong("clock") && before.getFirst().identity().path().name().equals(trace.getString("path")),
                        "held exact daughter, king, owner, path or paused hatch time did not persist across process");
                BlockPos spot = child.nest().getHomeRoomCells(level).stream().filter(level::isEmptyBlock)
                        .filter(p -> !p.equals(king.blockPosition()) && !child.brood().getBroodCells(level).contains(p)).findFirst().orElseThrow();
                // A controlled failed load-read then a genuine NeoForge add veto; neither may spend the original cargo.
                LandReady.pretendNotReadyForTests(spot, 0, true);
                try { h.assertTrue(!child.brood().placeEgg(level, spot, king), "unchecked daughter put-down in unavailable land"); }
                finally { LandReady.pretendNotReadyForTests(spot, 0, false); }
                var sawVeto = new boolean[]{false};
                Consumer<EntityJoinLevelEvent> veto = event -> {
                    if (event.getLevel() == level && event.getEntity() instanceof AntEggEntity egg
                            && child.getId().equals(egg.getColonyId()) && egg.commitment() != null && egg.commitment().id().equals(young)) {
                        sawVeto[0] = true;
                        event.setCanceled(true);
                    }
                };
                NeoForge.EVENT_BUS.addListener(veto);
                try { h.assertTrue(!child.brood().placeEgg(level, spot, king) && sawVeto[0], "real daughter body veto was not observed"); }
                finally { NeoForge.EVENT_BUS.unregister(veto); }
                h.assertTrue(census(h, child, seal).owners(young).equals(before) && king.isCarryingEgg(), "failed put-down spent exact pending cargo");
                long expectedHatch = level.getGameTime() + before.getFirst().clock();
                h.assertTrue(child.brood().placeEgg(level, spot, king), "valid exact placement refused after obstruction canceled");
                var after = census(h, child, seal).owners(young);
                h.assertTrue(after.size() == 1 && after.getFirst().stage() == Phase8DaughterBroodProbe.Stage.EGG
                        && after.getFirst().clock() == expectedHatch && !king.isCarryingEgg(), "body did not commit exactly one resumed hatch clock");
                release.run();
                checkpoint(h, child, after.getFirst(), carrier);
            });
            return;
        }
        final boolean[] checked = {false};
        h.onEachTick(() -> {
            if (h.getTick() < 12) return;
            var rows = census(h, child, seal).owners(young);
            var physical = rows.size() == 1 ? rows.getFirst() : null;
            h.assertTrue(physical != null && trace.getString("path").equals(physical.identity().path().name()), "duplicate, missing, or rewritten daughter young after real reboot");
            if (!checked[0]) {
                h.assertTrue(physical.stage() == Phase8DaughterBroodProbe.Stage.EGG && physical.actor().equals(trace.getUUID("actor"))
                        && physical.clock() == trace.getLong("clock"), "exact placed daughter body/deadline changed on restart");
                checked[0] = true;
            }
            if (physical.stage() != Phase8DaughterBroodProbe.Stage.LARVA) return;
            h.assertTrue(level.getGameTime() >= trace.getLong("clock") && !physical.actor().equals(trace.getUUID("actor")),
                    "same stable member did not naturally hatch at original time into one new physical body");
            SavannaMod.LOGGER.info("[p8-brood-replay] physical natural hatch t={} daughter={} young={} larva={} originalDeadline={} path={}",
                    level.getGameTime(), child.getId(), young, physical.actor(), trace.getLong("clock"), physical.identity().path());
            if (child.getKing(level) != null) child.getKing(level).setNoAi(false);
            release.run();
            h.succeed();
        });
    }

    private static Phase8Settlement.Seal actualSeal(ServerLevel level, Colony child) {
        var session = TermiteSandboxSession.get(level);
        var scene = session.scene();
        var plots = session.save(new CompoundTag(), level.registryAccess()).getCompound("flight").getCompound("plots");
        var state = Phase8Settlement.read(plots, scene.colonyId(), scene.origin(), Set.copyOf(session.lineageParents()), level.getGameTime());
        var seal = state.recordedChild(child.getId());
        if (seal == null || !state.bound(seal.pair()) || !session.matchesCommittedSeal(seal))
            throw new IllegalStateException("Missing real bound daughter seal from reopened session");
        return seal;
    }

    private static Phase8DaughterBroodProbe.Census census(GameTestHelper h, Colony child, Phase8Settlement.Seal seal) {
        var sample = Phase8DaughterBroodProbe.checkpoint(h.getLevel(), child, seal);
        h.assertTrue(sample != null, "No canonical real daughter census");
        return sample;
    }

    private static CompoundTag birth(Colony child) { return child.save().getCompound(RoyalLineage.KEY).getCompound("birth"); }

    private static void checkpoint(GameTestHelper h, Colony child, Phase8DaughterBroodProbe.Witness young, UUID carrier) {
        var level = h.getLevel();
        var server = level.getServer();
        try {
            Path sourceWorld = world(server), checkpoint = Path.of("checkpoint").toAbsolutePath();
            ColonyManager.get(level).markChanged();
            TermiteSandboxSession.get(level).setDirty();
            server.saveEverything(true, true, true);
            Files.createDirectory(checkpoint);
            try (var paths = Files.walk(sourceWorld)) {
                for (var source : paths.toList()) {
                    if (source.equals(sourceWorld) || source.getFileName().toString().equals("session.lock") || Files.isSymbolicLink(source)) continue;
                    Files.copy(source, checkpoint.resolve(sourceWorld.relativize(source)));
                }
            }
            long tick = time(checkpoint.resolve("level.dat"));
            if (tick != level.getGameTime()) throw new IllegalStateException("Actual daughter brood disk tick changed");
            var observation = new CompoundTag();
            observation.putString("stage", STAGE);
            observation.putLong("pid", PID);
            observation.putUUID("boot", BOOT);
            observation.putLong("tick", tick);
            observation.put("birth", birth(child));
            observation.putUUID("young", young.identity().id());
            observation.putString("path", young.identity().path().name());
            observation.putUUID("actor", young.actor());
            observation.putUUID("carrier", carrier);
            observation.putLong("clock", young.clock());
            NbtIo.writeCompressed(observation, checkpoint.resolve(NOTE));
            SavannaMod.LOGGER.info("[p8-brood-replay] saved phase={} t={} daughter={} member={} stage={} runtime={} nativeKing={} hatchOrLeft={} pid={} boot={}",
                    STAGE, tick, child.getId(), young.identity(), young.stage(), young.actor(), carrier, young.clock(), PID, BOOT);
            h.succeed();
        } catch (IOException problem) {
            h.fail("Could not save actual daughter cargo run: " + problem.getMessage());
        }
    }

    private static long time(Path path) throws IOException {
        var data = NbtIo.readCompressed(path, NbtAccounter.unlimitedHeap()).getCompound("Data");
        if (!data.contains("Time", Tag.TAG_LONG)) throw new IllegalStateException("No real level.dat Time for daughter brood world");
        return data.getLong("Time");
    }

    private static Path world(net.minecraft.server.MinecraftServer server) {
        var path = server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
        if (!(server instanceof GameTestServer) || !path.equals(Path.of("world").toAbsolutePath().normalize()))
            throw new IllegalStateException("Expected isolated daughter brood GameTest world");
        return path;
    }
}

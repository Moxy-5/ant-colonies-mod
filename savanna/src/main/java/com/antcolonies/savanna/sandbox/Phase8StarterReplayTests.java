package com.antcolonies.savanna.sandbox;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.UUID;

import com.antcolonies.colony.Caste;
import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.RoyalLineage;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.colony.Phase8StarterGarden;
import com.antcolonies.savanna.registry.SavannaBlocks;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Three actual disposable world processes. The diagnostic trace is never used to rebuild gameplay state. */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
@EventBusSubscriber(modid = SavannaMod.MODID)
public final class Phase8StarterReplayTests {
    private static final String STAGE = System.getenv("TERMITE_P8_COMB");
    private static final String TRACE = "p8-comb-trace.nbt", PREVIOUS = "p8-comb-previous-level.dat";
    private static final UUID BOOT = UUID.randomUUID();
    private static final long PID = ProcessHandle.current().pid();
    private static CompoundTag prior;
    private static long savedTick;

    private Phase8StarterReplayTests() {}

    @SubscribeEvent
    public static void restoreDiskClock(ServerStartedEvent event) throws IOException {
        if (!"pack".equals(STAGE) && !"again".equals(STAGE)) return;
        var server = event.getServer();
        disposable(server);
        prior = NbtIo.readCompressed(Path.of(TRACE), NbtAccounter.unlimitedHeap());
        savedTick = clock(Path.of(PREVIOUS));
        if (!prior.getString("stage").equals("pack".equals(STAGE) ? "dormant" : "pack")
                || !prior.hasUUID("boot") || BOOT.equals(prior.getUUID("boot"))
                || !prior.contains("pid", Tag.TAG_LONG) || savedTick != prior.getLong("tick"))
            throw new IllegalStateException("Wrong prior stage, repeated boot ID, or mismatched real saved world clock.");
        long initial = server.getWorldData().overworldData().getGameTime();
        // A GameTest shard can initialize an artificial clock. Restore only actual disk Time, not trace data.
        if (initial != savedTick) server.getWorldData().overworldData().setGameTime(savedTick);
        SavannaMod.LOGGER.info("[p8-comb-replay] fresh JVM phase={} boot={} pid={} oldBoot={} oldPid={} actualDiskTime={} initial={}",
                STAGE, BOOT, PID, prior.getUUID("boot"), prior.getLong("pid"), savedTick, initial);
    }

    @GameTest(template = "arena", batch = "p8_comb_replay", timeoutTicks = 104000, skyAccess = true)
    public static void phase8FirstCombAcrossRestart(GameTestHelper h) {
        var level = h.getLevel();
        if ("dormant".equals(STAGE)) {
            Phase8LiveBindingFixture.startWithPublished(h, publication -> {
                Phase8StarterGardenTests.removePlants(h, publication);
                return Phase8DaughterBroodTests.awaitFoundingSurvival(h, publication, clutch -> {
                    Phase8StarterGardenTests.requireDormant(h, clutch.child(), publication.starter().token());
                    h.assertTrue(!clutch.child().food().hasHadFood() && clutch.child().food().getFood() == 0,
                            "Fresh source save must contain no comb or other food");
                    save(h, clutch.child());
                    return null;
                });
            });
            return;
        }
        if (prior == null || !("pack".equals(STAGE) || "again".equals(STAGE))) {
            h.fail("Run the dedicated dormant → physical pack → fresh confirmation world runner");
            return;
        }

        var child = ColonyManager.get(level).getColony(prior.getCompound("birth").getUUID("daughter"));
        h.assertTrue(child != null && birthBytes(child).equals(prior.getCompound("birth"))
                && level.getGameTime() >= savedTick, "World did not load the actual same daughter, transfer and clock");
        var birth = child.royalLineage().orElseThrow().birth();
        h.assertTrue(TermiteSandboxSession.get(level).matchesBirthAnchor(birth)
                && TermiteSandboxSession.get(level).matchesCommittedSealPointer(
                        birth.arena(), birth.plot(), birth.pair(), birth.daughter(), birth.sealedAt()),
                "Exact C4 bound mirror missing from the reloaded dimension");
        var center = child.getCenter();
        var added = new ArrayList<ChunkPos>();
        // Temporary ticket only for this disposable fresh-process fixture's prior child; no reading into a real save.
        for (int x = (center.getX() - 12) >> 4; x <= (center.getX() + 12) >> 4; x++)
            for (int z = (center.getZ() - 12) >> 4; z <= (center.getZ() + 8) >> 4; z++)
                if (level.setChunkForced(x, z, true)) added.add(new ChunkPos(x, z));
        Runnable release = () -> {
            for (var chunk : added) level.setChunkForced(chunk.x, chunk.z, false);
            added.clear();
        };
        Runnable[] phase = new Runnable[1];
        phase[0] = () -> {
            if (h.getTick() < 30) return;
            if ("pack".equals(STAGE)) {
                Phase8StarterGardenTests.requireDormant(h, child, birth.starter());
                h.assertTrue(child.getCount(Caste.WORKER) == 5 && !child.food().hasHadFood()
                        && gardenBytes(child).isEmpty(), "Pre-crop world did not preserve all five native workers or dormant state");
                var crops = TermiteSandboxSession.get(level).activeFlight().foundingPlants(birth.plot());
                phase[0] = Phase8StarterGardenTests.startPaidTrace(h, child, birth.starter(), crops, first -> {
                    h.assertTrue(first.packedAt() > savedTick && first.starter().equals(birth.starter()),
                            "Did not observe the same starter packed after the fresh dormant world opened");
                    release.run();
                    save(h, child);
                });
                return;
            }
            var paid = Phase8StarterGarden.firstComb(level, child);
            var previous = prior.getCompound("garden").getCompound("comb");
            var actual = gardenBytes(child).getCompound("comb");
            h.assertTrue(paid != null && Phase8StarterGarden.status(level, child) == Phase8StarterGarden.Status.CONSUMED
                            && paid.starter().equals(birth.starter()) && paid.packedAt() == previous.getLong("packed")
                            && previous.getCompound("cut").equals(actual.getCompound("cut"))
                            && paid.bed().equals(BlockPos.of(previous.getLong("bed")))
                            && level.getBlockState(paid.bed()).is(SavannaBlocks.FUNGUS_COMB.get()),
                    "The same actual saved first comb, substrate, token or child did not reopen as already spent");
            if (h.getTick() < 120) return;
            release.run();
            log(h, child);
            h.succeed();
        };
        h.onEachTick(() -> phase[0].run());
    }

    private static CompoundTag birthBytes(Colony child) {
        return child.save().getCompound(RoyalLineage.KEY).getCompound("birth");
    }

    private static CompoundTag gardenBytes(Colony child) {
        return child.save().getCompound("foodCycleTrial").getCompound("firstComb");
    }

    private static Path disposable(MinecraftServer server) {
        var world = server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
        if (!(server instanceof GameTestServer) || !world.equals(Path.of("world").toAbsolutePath().normalize()))
            throw new IllegalStateException("Expected a fresh disposable GameTest world directory");
        return world;
    }

    private static long clock(Path file) throws IOException {
        var data = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap()).getCompound("Data");
        if (!data.contains("Time", Tag.TAG_LONG)) throw new IllegalStateException("No saved game tick in level.dat");
        return data.getLong("Time");
    }

    private static void save(GameTestHelper h, Colony child) {
        var level = h.getLevel();
        var server = level.getServer();
        try {
            Path world = disposable(server), copy = Path.of("checkpoint").toAbsolutePath();
            ColonyManager.get(level).markChanged();
            TermiteSandboxSession.get(level).setDirty();
            server.saveEverything(true, true, true);
            Files.createDirectory(copy);
            try (var paths = Files.walk(world)) {
                for (var source : paths.toList()) {
                    if (source.equals(world) || source.getFileName().toString().equals("session.lock") || Files.isSymbolicLink(source)) continue;
                    Files.copy(source, copy.resolve(world.relativize(source)));
                }
            }
            long tick = clock(copy.resolve("level.dat"));
            if (tick != level.getGameTime()) throw new IllegalStateException("Checkpoint did not contain current disk tick");
            var note = new CompoundTag();
            note.putString("stage", STAGE);
            note.putUUID("boot", BOOT);
            note.putLong("pid", PID);
            note.putLong("tick", tick);
            note.put("birth", birthBytes(child));
            note.put("garden", gardenBytes(child));
            NbtIo.writeCompressed(note, copy.resolve(TRACE));
            log(h, child);
            h.succeed();
        } catch (IOException e) {
            h.fail("Starter checkpoint could not be copied: " + e.getMessage());
        }
    }

    private static void log(GameTestHelper h, Colony child) {
        var level = h.getLevel();
        var birth = child.royalLineage().orElseThrow().birth();
        SavannaMod.LOGGER.info("[p8-comb-replay] stage={} boot={} pid={} tick={} daughter={} token={} status={} nativeReceipt={}",
                STAGE, BOOT, PID, level.getGameTime(), child.getId(), birth.starter(),
                Phase8StarterGarden.status(level, child), Phase8StarterGarden.firstComb(level, child));
    }
}

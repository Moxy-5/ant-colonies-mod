package com.antcolonies.savanna.sandbox;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Set;
import java.util.UUID;

import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.RoyalLineage;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.colony.Phase8DaughterBinding;
import com.antcolonies.savanna.colony.Phase8DaughterBinding.FounderAuthority;
import com.antcolonies.savanna.colony.Phase8Development;
import com.antcolonies.savanna.colony.Phase8Trial;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.registry.SavannaBlocks;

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
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Controlled grounded actors and physical seal only. The child, both parents and terrain come back from the world. */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
@EventBusSubscriber(modid = SavannaMod.MODID)
public final class Phase8DaughterReplayTests {
    private static final String STAGE = System.getenv("TERMITE_P8_DAUGHTER");
    private static final String NOTE = "p8-daughter-trace.nbt";
    private static final long PID = ProcessHandle.current().pid();
    private static final UUID BOOT = UUID.randomUUID();
    private static CompoundTag prior;
    private static long savedTick;

    private Phase8DaughterReplayTests() {}

    @SubscribeEvent
    public static void restoreSavedWorldTick(ServerStartedEvent event) throws IOException {
        if (!"king-loss".equals(STAGE) && !"confirm".equals(STAGE)) return;
        var server = event.getServer();
        requireDisposableWorld(server);
        prior = NbtIo.readCompressed(Path.of(NOTE), NbtAccounter.unlimitedHeap());
        String expected = "king-loss".equals(STAGE) ? "bind" : "king-loss";
        if (!expected.equals(prior.getString("stage")) || !prior.hasUUID("boot") || BOOT.equals(prior.getUUID("boot"))
                || !prior.contains("pid", Tag.TAG_LONG) || PID == prior.getLong("pid"))
            throw new IllegalStateException("Invalid daughter checkpoint stage or no fresh process.");
        savedTick = worldTick(Path.of("p8-daughter-previous-level.dat"));
        if (savedTick != prior.getLong("tick")) throw new IllegalStateException("Daughter trace disagrees with actual level.dat Time.");
        long gameTestTick = server.getWorldData().overworldData().getGameTime();
        // GameTest may initialize its own shard clock. Only reuse actual world Time, never copy the trace into gameplay.
        if (gameTestTick != savedTick) server.getWorldData().overworldData().setGameTime(savedTick);
        SavannaMod.LOGGER.info("[p8-daughter-replay] controlled fresh phase={} pid={} boot={} oldPid={} oldBoot={} worldTime={} initialBootTime={}",
                STAGE, PID, BOOT, prior.getLong("pid"), prior.getUUID("boot"), savedTick, gameTestTick);
    }

    @GameTest(template = "arena", batch = "p8_daughter_replay", timeoutTicks = 27000, skyAccess = true)
    public static void phase8NativeDaughterAcrossRestart(GameTestHelper h) {
        var level = h.getLevel();
        if ("bind".equals(STAGE)) {
            Phase8LiveBindingFixture.startWithPublished(h, publication -> {
                var child = publication.child();
                var seal = publication.seal();
                requireExact(h, child, seal, false);
                checkpoint(h, child);
                return null;
            });
            return;
        }
        if (prior == null || !("king-loss".equals(STAGE) || "confirm".equals(STAGE))) {
            h.fail("Run the three-process Phase 8 native daughter world replay.");
            return;
        }
        var expectedBirth = prior.getCompound("birth");
        var manager = ColonyManager.get(level);
        var child = manager.getColony(expectedBirth.getUUID("daughter"));
        h.assertTrue(child != null && level.getGameTime() >= savedTick && birthBytes(child).equals(expectedBirth),
                "Fresh JVM did not read the actual same native daughter ancestry and clock.");
        // Only replay fixtures may temporarily ticket the exact old native room. No actor or terrain is restored from trace.
        var added = new ArrayList<ChunkPos>();
        var center = child.getCenter();
        for (int x = (center.getX() - 8) >> 4; x <= (center.getX() + 8) >> 4; x++)
            for (int z = (center.getZ() - 10) >> 4; z <= (center.getZ() + 4) >> 4; z++)
                if (level.setChunkForced(x, z, true)) added.add(new ChunkPos(x, z));
        Runnable release = () -> {
            for (var chunk : added) level.setChunkForced(chunk.x, chunk.z, false);
            added.clear();
        };
        h.runAtTickTime(120, release);
        h.runAtTickTime("king-loss".equals(STAGE) ? 25 : 90, () -> {
            var seal = actualSeal(level, child);
            var before = requireExact(h, child, seal, "confirm".equals(STAGE));
            if ("king-loss".equals(STAGE)) {
                var king = child.getKing(level);
                long deathTick = level.getGameTime();
                h.assertTrue(king != null && king.getUUID().equals(before.birth().kingBody())
                        && king.hurt(level.damageSources().genericKill(), Float.MAX_VALUE),
                        "Did not apply actual native damage to the same loaded daughter king.");
                var after = requireExact(h, child, seal, true);
                h.assertTrue(after.kingDiedAt() == deathTick
                        && after.fertilityEndsAt() == deathTick + Phase8Trial.broodCycleTicks(child)
                        && birthBytes(child).equals(expectedBirth), "Actual loss changed immutable ancestry or renewed fertility more than once.");
            } else {
                h.assertTrue(before.kingDiedAt() == prior.getLong("kingDiedAt")
                        && before.fertilityEndsAt() == prior.getLong("fertilityEndsAt")
                        && level.getGameTime() > savedTick + 40 && birthBytes(child).equals(expectedBirth),
                        "Fresh re-observation reminted ancestry, loss, or the absolute deadline.");
            }
            release.run();
            if ("king-loss".equals(STAGE)) checkpoint(h, child);
            else {
                diary(level, child);
                h.succeed();
            }
        });
    }

    private static RoyalLineage requireExact(GameTestHelper h, Colony child, Phase8Settlement.Seal seal, boolean lost) {
        var level = h.getLevel();
        var manager = ColonyManager.get(level);
        var session = TermiteSandboxSession.get(level);
        var royal = child.royalLineage().orElseThrow();
        var birth = royal.birth();
        var female = Phase8Development.departureFor(level, birth.queenNatal(), birth.queenMember());
        var male = Phase8Development.departureFor(level, birth.kingNatal(), birth.kingMember());
        h.assertTrue(birth != null && child.getId().equals(seal.daughter()) && child.getCenter().equals(seal.center())
                        && session.matchesCommittedSeal(seal) && session.matchesBirthAnchor(birth)
                        && level.getBlockState(seal.center()).is(SavannaBlocks.TERMITE_MOUND.get())
                        && manager.getColonies().stream().filter(c -> c.royalLineage().map(RoyalLineage::birth)
                                .filter(b -> b.arena().equals(birth.arena()) && b.pair().equals(birth.pair())).isPresent()).count() == 1,
                "Native physical seal, immutable birth witness or unique registered child changed.");
        h.assertTrue(female != null && male != null && female.seal() != null && female.seal().equals(male.seal())
                        && female.seal().boundAt() == birth.boundAt() && female.seal().daughter().equals(child.getId())
                        && male.starter() != null && male.starter().token().equals(birth.starter())
                        && male.starter().source().asLong() == birth.starterSource()
                        && male.starter().observedAt() == birth.starterObservedAt()
                        && male.starter().key().departedAt() == birth.startDeparture()
                        && male.starter().key().generation() == birth.starterGeneration(),
                "An exact parent acknowledgement or immutable dormant starter was changed.");
        h.assertTrue(royal.generation() == 1 && royal.queenDiedAt() < 0 && royal.attempt() == null
                        && royal.queen().equals(birth.queenBody()) && royal.king().equals(birth.kingBody())
                        && child.getQueen(level) != null && child.getQueen(level).getUUID().equals(birth.queenBody())
                        && (lost ? royal.kingDiedAt() >= 0 && child.getKing(level) == null
                                : royal.kingDiedAt() < 0 && child.getKing(level) != null && child.getKing(level).getUUID().equals(birth.kingBody()))
                        && Phase8DaughterBinding.publishedFounderAuthority(level, seal)
                            == (lost ? FounderAuthority.CONFIRMED_LOSS : FounderAuthority.LIVE_PAIR),
                "A previous native birth, live royal body or positive confirmed loss did not survive.");
        var garden = child.part(SavannaParts.FUNGUS_GARDEN).orElseThrow();
        h.assertTrue(!child.food().hasHadFood() && child.food().getFood() == 0 && garden.getCombs(level).isEmpty(),
                "The dormant daughter starter became a comb or edible credit without actual incoming care.");
        h.assertTrue(Phase8Development.finishVerifiedSettlement(level, seal)
                        && female.equals(Phase8Development.departureFor(level, birth.queenNatal(), birth.queenMember()))
                        && male.equals(Phase8Development.departureFor(level, birth.kingNatal(), birth.kingMember())),
                "Idempotent settlement retry consumed or duplicated one founder, starter or acknowledgement.");
        return royal;
    }

    private static Phase8Settlement.Seal actualSeal(ServerLevel level, Colony child) {
        var session = TermiteSandboxSession.get(level);
        var scene = session.scene();
        var state = session.save(new CompoundTag(), level.registryAccess()).getCompound("flight").getCompound("plots");
        var canonical = Phase8Settlement.read(state, scene.colonyId(), scene.origin(),
                Set.copyOf(session.lineageParents()), level.getGameTime());
        var seal = canonical.recordedChild(child.getId());
        if (seal == null || !canonical.bound(seal.pair()) || !session.matchesCommittedSeal(seal))
            throw new IllegalStateException("No actual saved C4 BOUND seal in the reloaded session.");
        return seal;
    }

    private static CompoundTag birthBytes(Colony child) {
        return child.save().getCompound(RoyalLineage.KEY).getCompound("birth");
    }

    private static void checkpoint(GameTestHelper h, Colony child) {
        var level = h.getLevel();
        var server = level.getServer();
        try {
            Path world = requireDisposableWorld(server);
            Path checkpoint = Path.of("checkpoint").toAbsolutePath();
            ColonyManager.get(level).markChanged();
            TermiteSandboxSession.get(level).setDirty();
            server.saveEverything(true, true, true);
            Files.createDirectory(checkpoint);
            try (var paths = Files.walk(world)) {
                for (var source : paths.toList()) {
                    if (source.equals(world) || source.getFileName().toString().equals("session.lock") || Files.isSymbolicLink(source)) continue;
                    Files.copy(source, checkpoint.resolve(world.relativize(source)));
                }
            }
            long diskTick = worldTick(checkpoint.resolve("level.dat"));
            if (diskTick != level.getGameTime()) throw new IllegalStateException("Native daughter's real checkpoint tick was not saved.");
            var trace = new CompoundTag();
            var royal = child.royalLineage().orElseThrow();
            trace.putString("stage", STAGE);
            trace.putUUID("boot", BOOT);
            trace.putLong("pid", PID);
            trace.putLong("tick", diskTick);
            trace.put("birth", birthBytes(child));
            trace.putLong("kingDiedAt", royal.kingDiedAt());
            trace.putLong("fertilityEndsAt", royal.fertilityEndsAt());
            NbtIo.writeCompressed(trace, checkpoint.resolve(NOTE));
            diary(level, child);
            h.succeed();
        } catch (IOException e) {
            h.fail("Native daughter world checkpoint could not be read/written: " + e.getMessage());
        }
    }

    private static long worldTick(Path path) throws IOException {
        var data = NbtIo.readCompressed(path, NbtAccounter.unlimitedHeap()).getCompound("Data");
        if (!data.contains("Time", Tag.TAG_LONG)) throw new IllegalStateException("No actual saved level.dat Time.");
        return data.getLong("Time");
    }

    private static Path requireDisposableWorld(net.minecraft.server.MinecraftServer server) {
        Path world = server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
        if (!(server instanceof GameTestServer) || !world.equals(Path.of("world").toAbsolutePath().normalize()))
            throw new IllegalStateException("Expected an isolated native daughter GameTest replay world.");
        return world;
    }

    private static void diary(ServerLevel level, Colony child) {
        var royal = child.royalLineage().orElseThrow();
        var birth = royal.birth();
        SavannaMod.LOGGER.info("[p8-daughter-replay] controlled phase={} pid={} boot={} tick={} daughter={} queen={} king={} queenNatal={} queenMember={} kingNatal={} kingMember={} starter={} seal={} bound={} confirmedKingDeath={} absoluteFertility={} comb=0 edible=0 acks=2",
                STAGE, PID, BOOT, level.getGameTime(), child.getId(), birth.queenBody(), birth.kingBody(),
                birth.queenNatal(), birth.queenMember(), birth.kingNatal(), birth.kingMember(), birth.starter(),
                birth.sealedAt(), birth.boundAt(), royal.kingDiedAt(), royal.fertilityEndsAt());
    }
}

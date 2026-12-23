package com.antcolonies.savanna.sandbox;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.UUID;

import com.antcolonies.colony.ColonyManager;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.colony.Phase8DaughterBinding;
import com.antcolonies.savanna.colony.Phase8Development;
import com.antcolonies.savanna.colony.Phase8StarterGarden;
import com.antcolonies.savanna.entity.TermiteAlateEntity;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Staged grounded contact only. Cold native reservation and excavation, then three independent
 * reopens of that one partial dig. The witness is an expectation, never a gameplay input.
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
@EventBusSubscriber(modid = SavannaMod.MODID)
public final class Phase8ClaimReplayTests {
    private Phase8ClaimReplayTests() {}
    private static final String STAGE = System.getenv("TERMITE_P8_CLAIM");
    private static final String NOTE = "p8-claim-trace.nbt";
    private static final UUID BOOT = UUID.randomUUID();
    private static CompoundTag prior;

    private static long tick(Path path) throws IOException {
        var data = NbtIo.readCompressed(path, NbtAccounter.unlimitedHeap()).getCompound("Data");
        if (!data.contains("Time", Tag.TAG_LONG)) throw new IOException("No actual Time in level.dat");
        return data.getLong("Time");
    }

    private static boolean sandbox(Path path) {
        return path.toAbsolutePath().normalize().equals(Path.of("world").toAbsolutePath().normalize());
    }

    @SubscribeEvent
    public static void open(ServerStartedEvent e) throws IOException {
        if (STAGE == null || !Set.of("dig", "seal", "death", "replace").contains(STAGE)) return;
        var server = e.getServer();
        if (!(server instanceof GameTestServer) || !sandbox(server.getWorldPath(LevelResource.ROOT)))
            throw new IOException("A separate disposable GameTest shard is required");
        long saved = tick(Path.of("p8-claim-previous-level.dat"));
        prior = NbtIo.readCompressed(Path.of(NOTE), NbtAccounter.unlimitedHeap());
        if (prior.getUUID("boot").equals(BOOT) || prior.getLong("time") != saved
                || !prior.getString("stage").equals(STAGE.equals("dig") ? "contact" : "dig"))
            throw new IOException("Inconsistent prior boot or checkpoint");
        var data = server.getWorldData().overworldData();
        long before = data.getGameTime();
        if (before != saved) data.setGameTime(saved);
        SavannaMod.LOGGER.info("[p8-claim-replay] stage={} boot={} originalBootTime={} savedTime={} prior={}",
                STAGE, BOOT, before, saved, prior);
    }

    private static void checkpoint(GameTestHelper h, UUID id) {
        var level = h.getLevel();
        var host = TermiteSandboxSession.get(level).activeFlight();
        var contact = host.currentPair(level, id);
        var server = level.getServer();
        var world = server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
        h.assertTrue(server instanceof GameTestServer && sandbox(world) && contact != null,
                "Only a real current pair can enter the controlled checkpoint");
        var note = new CompoundTag();
        note.putUUID("boot", BOOT);
        note.putUUID("arena", host.id());
        note.putUUID("pair", id);
        note.putLong("pairedAt", contact.pairedAt());
        note.putUUID("female", contact.female().member());
        note.putUUID("male", contact.male().member());
        note.putUUID("mother", contact.female().natal());
        note.putUUID("father", contact.male().natal());
        note.putUUID("token", contact.starter().token());
        note.putLong("bed", contact.starter().source().asLong());
        note.putLong("observed", contact.starter().observedAt());
        note.putLong("time", level.getGameTime());
        note.putString("stage", STAGE);
        var plots = host.plots();
        if ("contact".equals(STAGE)) {
            h.assertTrue(plots.isEmpty(), "Initial staged contact has premature plot credit");
        } else {
            var p = plots.getFirst();
            h.assertTrue(plots.size() == 1 && p.stage().equals("DIGGING") && p.pair().equals(id)
                    && p.femaleDigs() > 0 && p.maleDigs() > 0, "Expected exactly one partial native dig");
            note.putUUID("child", p.reservedDaughter());
            note.putInt("plot", p.plot());
            note.putInt("hers", p.femaleDigs());
            note.putInt("his", p.maleDigs());
            note.putLong("started", p.started());
        }
        try {
            ColonyManager.get(level).markChanged();
            server.saveEverything(true, true, true);
            var target = Files.createDirectory(Path.of("checkpoint").toAbsolutePath());
            try (var paths = Files.walk(world)) {
                for (var src : paths.toList()) {
                    if (src.equals(world) || src.getFileName().toString().equals("session.lock")) continue;
                    if (Files.isSymbolicLink(src)) throw new IOException("Unexpected symlink inside test world");
                    Files.copy(src, target.resolve(world.relativize(src)));
                }
            }
            if (tick(target.resolve("level.dat")) != note.getLong("time")) throw new IOException("World clock changed");
            NbtIo.writeCompressed(note, target.resolve(NOTE));
            SavannaMod.LOGGER.info("[p8-claim-replay] saved={} controlledGrounded=true guidedAfterContact=false", note);
            h.succeed();
        } catch (IOException ex) {
            h.fail("Could not checkpoint the native claim: " + ex.getMessage());
        }
    }

    @GameTest(template = "arena", batch = "p8_claim_replay", timeoutTicks = 30_000, skyAccess = true)
    public static void stressPhase8ClaimAcrossRestart(GameTestHelper h) {
        if ("contact".equals(STAGE)) {
            Phase8LiveBindingFixture.checkpointContact(h, id -> checkpoint(h, id));
            return;
        }
        var level = h.getLevel();
        var session = TermiteSandboxSession.get(level);
        var scene = session.scene();
        var host = session.activeFlight();
        h.assertTrue(prior != null && scene != null && scene.kind() == TermiteSandboxSession.Kind.LINEAGE_FLIGHT_PAIR
                && host != null && host.id().equals(prior.getUUID("arena")), "Missing exact saved trial");
        // Same bounded load envelope as the flight restart control, in the disposable shard only.
        for (int x = (scene.min().getX() >> 4) - 1; x <= (scene.max().getX() >> 4) + 1; x++)
            for (int z = (scene.min().getZ() >> 4) - 1; z <= (scene.max().getZ() >> 4) + 1; z++)
                level.setChunkForced(x, z, true);
        UUID id = prior.getUUID("pair"), male = prior.getUUID("male"), female = prior.getUUID("female");
        var altered = Phase8Arena.plot(scene.origin(), prior.getInt("plot")).below(3).east();
        boolean dig = STAGE.equals("dig"), seal = STAGE.equals("seal"), death = STAGE.equals("death");
        long[] seen = {-1};
        h.onEachTick(() -> {
            long now = level.getGameTime();
            h.assertTrue(now - prior.getLong("time") < 3500, "No sealed or positively released native claim");
            var rows = host.plots();
            h.assertTrue(rows.size() <= 1, "One prior contact created multiple claim records");
            var row = rows.isEmpty() ? null : rows.getFirst();
            if (!dig) {
                h.assertTrue(row != null && row.pair().equals(id) && row.plot() == prior.getInt("plot")
                        && row.reservedDaughter().equals(prior.getUUID("child")) && row.started() == prior.getLong("started")
                        && row.femaleDigs() >= prior.getInt("hers") && row.maleDigs() >= prior.getInt("his"),
                        "Checkpoint identity, reservation, start time or positive work was rewritten");
            }
            if (seen[0] == -1) {
                var pair = host.currentPair(level, id);
                if (pair == null) return; // neither absence nor load delay is a death
                h.assertTrue(pair.pairedAt() == prior.getLong("pairedAt") && pair.female().member().equals(female)
                        && pair.male().member().equals(male) && pair.female().natal().equals(prior.getUUID("mother"))
                        && pair.male().natal().equals(prior.getUUID("father")) && pair.starter().token().equals(prior.getUUID("token"))
                        && pair.starter().observedAt() == prior.getLong("observed") && pair.starter().source().asLong() == prior.getLong("bed"),
                        "Restored different partners or starter");
                if (row != null) h.assertTrue(row.stage().equals("DIGGING")
                        && ColonyManager.get(level).getColony(row.reservedDaughter()) == null, "Premature child");
                if (death) {
                    h.assertTrue(level.getEntity(male) instanceof TermiteAlateEntity body
                            && body.hurt(level.damageSources().genericKill(), Float.MAX_VALUE) && !body.isAlive(),
                            "Expected actual male death during excavation");
                } else if ("replace".equals(STAGE)) {
                    h.assertTrue(level.getBlockState(altered).is(Blocks.STONE)
                            && level.setBlockAndUpdate(altered, Blocks.EMERALD_BLOCK.defaultBlockState()), "Cannot alter the actual guard rib");
                }
                seen[0] = now;
                SavannaMod.LOGGER.info("[p8-claim-replay] stage={} tick={} restored={} claim={} changedRib={}",
                        STAGE, now, pair, row, "replace".equals(STAGE) ? altered : null);
            }
            if (row == null) return;
            h.assertTrue(row.pair().equals(id), "Unexpected claimant");
            if (dig) {
                if (row.femaleDigs() > 0 && row.maleDigs() > 0) checkpoint(h, id);
                return;
            }
            var child = ColonyManager.get(level).getColony(row.reservedDaughter());
            var king = Phase8Development.departureFor(level, prior.getUUID("father"), male);
            var queen = Phase8Development.departureFor(level, prior.getUUID("mother"), female);
            h.assertTrue(king != null && queen != null && king.starter() != null && king.starter().token().equals(prior.getUUID("token")),
                    "Lost a historical receipt");
            if (seal) {
                if (!row.stage().equals("BOUND")) return;
                var receipt = host.recordedSeal(id);
                h.assertTrue(receipt != null && receipt.pair().equals(id) && receipt.starter().token().equals(king.starter().token())
                        && receipt.female().member().equals(female) && receipt.male().member().equals(male)
                        && king.seal() != null && king.seal().equals(queen.seal()) && king.seal().daughter().equals(row.reservedDaughter())
                        && child != null && Phase8DaughterBinding.isBoundChild(child, receipt)
                        && Phase8DaughterBinding.publishedFounderAuthority(level, receipt) == Phase8DaughterBinding.FounderAuthority.LIVE_PAIR
                        && Phase8StarterGarden.status(level, child) == Phase8StarterGarden.Status.DORMANT && child.food().getFood() == 0,
                        "No exact native founder receipt, live couple or unique dormant starter");
            } else {
                h.assertTrue(host.recordedSeal(id) == null && king.seal() == null && queen.seal() == null && child == null
                        && (death ? king.diedAt() == seen[0] : level.getBlockState(altered).is(Blocks.EMERALD_BLOCK)),
                        "Rewrote the obstruction, resurrected the king or published despite a failed dig");
                if (now - seen[0] < 100 || !"ABANDONED".equals(row.stage())) return;
                h.assertTrue(!host.settlementOwns(id) && host.pairs().stream().noneMatch(p -> p.id().equals(id)),
                        "An abandoned dig still occupies the plot or the original reciprocal pair");
            }
            SavannaMod.LOGGER.info("[p8-claim-replay] stage={} tick={} claim={} seal={} kingDeath={} observedSince={}",
                    STAGE, now, row, host.recordedSeal(id), king.diedAt(), seen[0]);
            h.succeed();
        });
    }
}

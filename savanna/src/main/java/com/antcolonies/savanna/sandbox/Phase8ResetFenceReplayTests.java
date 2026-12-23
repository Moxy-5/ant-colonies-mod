package com.antcolonies.savanna.sandbox;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.LandReady;
import com.antcolonies.colony.LineageBrood.Sex;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.colony.Phase8Development;
import com.antcolonies.savanna.entity.TermiteAlateEntity;
import com.antcolonies.savanna.registry.SavannaEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Controlled stale chunk in a fresh GameTest shard. Run TERMITE_P8_FENCE=save then restore in a fresh
 * process with a copy of that world. Only the expected IDs and remote chunk are read from the note.
 * A GameTest server is not the owner's single-player sandbox; the listener exercises the same retirement
 * predicate on real loadedFromDisk events, not the single-player launch/directory gate.
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public final class Phase8ResetFenceReplayTests {
    private static final UUID BOOT = UUID.randomUUID();
    private Phase8ResetFenceReplayTests() {}

    @GameTest(template = "arena", batch = "p8_fence_disk", timeoutTicks = 1200, skyAccess = true)
    public static void stressPhase8ResetFenceAcrossRestart(GameTestHelper h) throws IOException {
        var level = h.getLevel();
        var server = level.getServer();
        var world = server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
        var note = world.resolve("p8-fence-trace.nbt");
        h.assertTrue(server instanceof GameTestServer && world.equals(Path.of("world").toAbsolutePath().normalize()),
                "Only a disposable GameTest shard is permitted");
        String stage = System.getenv("TERMITE_P8_FENCE");
        if ("save".equals(stage) && !Files.exists(note)) save(h, note);
        else if ("restore".equals(stage) && Files.isRegularFile(note)) restore(h, NbtIo.readCompressed(note, NbtAccounter.unlimitedHeap()));
        else h.fail("Run the isolated save/restore chain in fresh processes");
    }

    private static void save(GameTestHelper h, Path note) {
        var level = h.getLevel();
        var session = TermiteSandboxSession.get(level);
        var origin = h.absolutePos(new BlockPos(32, 30, 24));
        session.startLineage(level, origin, TermiteSandboxSession.Kind.LINEAGE);
        var parent = session.lineageColony(level, false);
        session.prepareRetainedPair(level, false);
        var pair = Phase8Development.homeFeedingBodies(level, parent);
        var f = pair.stream().filter(a -> a.sex() == Sex.FEMALE).findFirst().orElseThrow();
        var m = pair.stream().filter(a -> a.sex() == Sex.MALE).findFirst().orElseThrow();
        var olderFemale = f.saveWithoutId(new CompoundTag());
        var olderMale = m.saveWithoutId(new CompoundTag());
        h.assertTrue(f.hurt(level.damageSources().genericKill(), Float.MAX_VALUE) && !f.isAlive(),
                "Exact retained female did not die in the control");
        f.discard();
        session.clearForReset(level);
        var chunk = new ChunkPos(origin.east(512));
        var site = chunk.getBlockAt(6, origin.getY(), 6);
        level.setChunkForced(chunk.x, chunk.z, true);
        h.onEachTick(() -> {
            if (!level.isPositionEntityTicking(site)) return;
            UUID foreign = UUID.randomUUID();
            var members = new UUID[]{f.getUUID(), m.getUUID(), foreign};
            for (int i = 0; i < members.length; i++) {
                // Reintroduce older body bytes into an isolated remote chunk only. No manager/receipt edits.
                var body = SavannaEntities.TERMITE_ALATE.get().create(level);
                body.load((i == 1 ? olderMale : olderFemale).copy());
                if (i == 2) body.setUUID(foreign);
                body.moveTo(site.east(i), 0, 0);
                h.assertTrue(body.getUUID().equals(members[i]) && body.isAlive() && level.addFreshEntity(body)
                        && !Phase8Development.ownsBody(level, body), "Staging stale outside body failed or granted ownership");
            }
            var expected = new CompoundTag();
            expected.putUUID("boot", BOOT);
            expected.putUUID("natal", parent.getId());
            expected.putUUID("dead", f.getUUID());
            expected.putUUID("issued", m.getUUID());
            expected.putUUID("foreign", foreign);
            expected.putLong("site", site.asLong());
            level.setChunkForced(chunk.x, chunk.z, false);
            try {
                NbtIo.writeCompressed(expected, note);
                level.getServer().saveEverything(true, true, true);
            } catch (IOException e) {
                h.fail("Cannot store observations: " + e.getMessage());
                return;
            }
            SavannaMod.LOGGER.info("[p8-fence-disk] controlled stage=save boot={} oldNatal={} dead={} issued={} foreign={} remote={}",
                    BOOT, parent.getId(), f.getUUID(), m.getUUID(), foreign, site);
            h.succeed();
        });
    }

    private static void restore(GameTestHelper h, CompoundTag expected) {
        var level = h.getLevel();
        var session = TermiteSandboxSession.get(level);
        var site = BlockPos.of(expected.getLong("site"));
        var chunk = new ChunkPos(site);
        UUID dead = expected.getUUID("dead"), issued = expected.getUUID("issued");
        UUID foreign = expected.getUUID("foreign"), natal = expected.getUUID("natal");
        var targets = Set.of(dead, issued, foreign);
        h.assertTrue(!BOOT.equals(expected.getUUID("boot")) && !LandReady.at(level, site)
                && targets.stream().allMatch(id -> level.getEntity(id) == null)
                && session.scene() == null && session.isRetired(natal)
                && ColonyManager.get(level).getColony(natal) == null, "Not a new boot with a delayed remote chunk");
        var seen = new HashSet<UUID>();
        var rejected = new HashSet<UUID>();
        Consumer<EntityJoinLevelEvent> observe = event -> {
            if (event.getLevel() != level || !event.loadedFromDisk() || !(event.getEntity() instanceof TermiteAlateEntity body)
                    || !targets.contains(body.getUUID()) || !natal.equals(body.natal())) return;
            seen.add(body.getUUID());
            if (session.rejectsRetiredEntity(body)) {
                rejected.add(body.getUUID());
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(observe);
        level.setChunkForced(chunk.x, chunk.z, true);
        h.onEachTick(() -> {
            if (!seen.equals(targets) && h.getTick() < 1000) return;
            NeoForge.EVENT_BUS.unregister(observe);
            level.setChunkForced(chunk.x, chunk.z, false);
            SavannaMod.LOGGER.info("[p8-fence-disk] stage=restore boot={} previous={} loadedFromDisk={} predicateRejected={} foreign={}",
                    BOOT, expected.getUUID("boot"), seen, rejected, foreign);
            h.assertTrue(seen.equals(targets) && rejected.equals(Set.of(dead, issued))
                    && level.getEntity(dead) == null && level.getEntity(issued) == null
                    && level.getEntity(foreign) instanceof TermiteAlateEntity body && body.isAlive()
                    && !Phase8Development.ownsBody(level, body) && !body.wantsFood(),
                    "Late terminal/issued bytes escaped, or an unrelated same-natal visitor was suppressed or authorized");
            h.succeed();
        });
    }
}

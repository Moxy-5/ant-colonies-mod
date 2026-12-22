package com.antcolonies.savanna.gametest;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import com.antcolonies.colony.Caste;
import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.LandReady;
import com.antcolonies.entity.AbstractAntEntity;
import com.antcolonies.gametest.TestClock;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.entity.TermiteWorkerEntity;
import com.antcolonies.savanna.block.FungusCombBlock;
import com.antcolonies.savanna.colony.Galleries;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.registry.SavannaBlocks;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Fresh servers only. See tools/termite-phase2.ps1. */
@EventBusSubscriber(modid = SavannaMod.MODID)
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class TermiteJourneyTests {
    private static final String STEP = System.getenv("TERMITE_JOURNEY");
    private static List<String> trip;
    private static boolean reloadDamage;

    @SubscribeEvent
    public static void traceJourneyDamage(net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent event) {
        if (STEP != null && event.getEntity() instanceof TermiteWorkerEntity worker
                && worker.level().getServer() instanceof GameTestServer) {
            if (worker.tickCount == 1 && event.getSource().is(net.minecraft.world.damagesource.DamageTypes.IN_WALL)
                    && worker.saveWithoutId(new net.minecraft.nbt.CompoundTag()).contains("WorkerForm")) reloadDamage = true;
            SavannaMod.LOGGER.info("[journey-damage] {} id={} tick={} at={} source={} amount={}", STEP,
                    worker.getUUID(), worker.tickCount, worker.position(), event.getSource().getMsgId(), event.getAmount());
        }
    }

    @SubscribeEvent
    public static void restore(ServerStartedEvent event) throws IOException {
        if (STEP == null || !(event.getServer() instanceof GameTestServer server)) return;
        if (!server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().equals(Path.of("world").toAbsolutePath()))
            throw new IllegalStateException("Requires a disposable shard");
        trip = Files.readAllLines(Path.of("trip.txt"));
        long time = NbtIo.readCompressed(Path.of("clock.dat"), NbtAccounter.unlimitedHeap()).getCompound("Data").getLong("Time");
        server.getWorldData().overworldData().setGameTime(time);
        var manager = ColonyManager.get(server.overworld());
        Colony c = manager.getColony(UUID.fromString(trip.get(1)));
        if (c == null || manager.unreadCount() != 0) throw new IllegalStateException("Missing colony");
        if (trip.get(0).equals("cut")) {
            if (c.version() != 0) throw new IllegalStateException("Expected Phase 0 cut");
            var tag = c.save();
            tag.putInt(Colony.VERSION_KEY, SavannaParts.TERMITE_TRIAL);
            c = Colony.load(tag);
            manager.replaceForTests(c);
        }
        if (c.version() != SavannaParts.TERMITE_TRIAL) throw new IllegalStateException("Trial version lost");
        if ((STEP.equals("land") || STEP.equals("grip")) && !c.away().isFrozen(UUID.fromString(trip.get(2))))
            throw new IllegalStateException("The saved carrier was not frozen");
        if (PRIVATE_STAGES.contains(STEP) || List.of("contact", "confirm", "deliver", "recruit", "pair", "harvested", "vanished").contains(STEP))
            c.population().setOnForTests(false);
        c.away().setOnForTests(true);
        c.away().setFarForTests(true);
        c.away().setWatcherForTests((STEP.equals("resume") || trip.get(0).equals("hidden")) ? c.getCenter().east(100) : c.getCenter());
        SavannaMod.LOGGER.info("[phase2] step={} time={} id={} away={}", STEP, time, c.getId(), c.away().isAway(server.overworld()));
    }

    private static void snapshot(ServerLevel level, AbstractAntEntity worker, String stage) throws IOException {
        var server = level.getServer();
        Path root = server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
        Path dest = Path.of("checkpoint").toAbsolutePath();
        if (!(server instanceof GameTestServer) || !root.equals(dest.resolveSibling("world"))) throw new IllegalStateException();
        if (worker != null) worker.setNoAi(true);
        saveCheckpoint(level, dest);
        trip.set(0, stage);
        if (worker != null) trip.set(5, Long.toString(worker.blockPosition().asLong()));
        Files.write(dest.resolve("trip.txt"), trip);
        SavannaMod.LOGGER.info("[phase2] saved={} time={} worker={}", stage, level.getGameTime(), trip.get(2));
    }

    static void saveCheckpoint(ServerLevel level, Path dest) throws IOException {
        var server = level.getServer();
        Path root = server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
        if (!(server instanceof GameTestServer) || !root.equals(dest.resolveSibling("world"))) throw new IllegalStateException();
        ColonyManager.get(level).markChanged();
        server.saveEverything(true, true, true);
        Files.createDirectory(dest);
        try (var paths = Files.walk(root)) {
            for (var src : paths.toList()) {
                if (src.equals(root) || src.getFileName().toString().equals("session.lock") || Files.isSymbolicLink(src)) continue;
                Files.copy(src, dest.resolve(root.relativize(src)));
            }
        }
    }

    private static int layers(ServerLevel level, Colony c) {
        return c.nest().getFoodStoreCells(level).stream().map(level::getBlockState)
                .filter(b -> b.is(SavannaBlocks.FUNGUS_COMB.get())).mapToInt(FungusCombBlock::layers).sum();
    }

    private static void force(ServerLevel level, ChunkPos home) {
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) level.setChunkForced(home.x + x, home.z + z, true);
    }

    // Reuse the original real cut. Inject a slowed trip along the interior of a dug tunnel
    // so a fresh server can open its roof before the worker reaches the far end.
    private static void hide(GameTestHelper h, Colony c, AbstractAntEntity w) {
        var level = h.getLevel();
        var hidden = c.part(SavannaParts.HIDDEN_TRIPS).orElseThrow();
        hidden.setOnForTests(true);
        hidden.ways(level);
        var run = new java.util.ArrayList<com.antcolonies.nav.Foothold>();
        for (var tunnel : c.foragingHoles().tunnels(level)) {
            var cells = tunnel.tunnel();
            run.clear();
            for (int i = cells.size() - 2; i >= 0; i--) {
                var cell = cells.get(i);
                if (!hidden.isHidden(cell) || !level.getBlockState(cell).isAir()) {
                    if (run.size() >= 4) break;
                    run.clear();
                    continue;
                }
                run.add(com.antcolonies.nav.Foothold.floor(cell));
            }
            if (run.size() >= 4) break;
        }
        h.assertTrue(run.size() >= 4, "no closed tunnel for carrier");
        BlockPos start = run.getFirst().cell();
        w.teleportTo(start.getX() + 0.5, start.getY(), start.getZ() + 0.5);
        h.assertTrue(hidden.goUnder(w, run, 400), "carrier refused hidden trip");
        SavannaMod.LOGGER.info("[phase2] hidden start={} end={} cells={} time={}", start,
                run.getLast().cell(), run.size(), level.getGameTime());
        try { snapshot(level, null, "hidden"); } catch (IOException e) { throw new java.io.UncheckedIOException(e); }
        h.succeed();
    }

    private static final class Breach {
        long opened = -1;
        BlockPos expected;
        BlockPos obstruction;
        final boolean sealed = STEP.equals("sealed");
        final boolean fill = STEP.equals("fill");

        boolean revealed(GameTestHelper h, Colony c, UUID id, AbstractAntEntity worker) {
            var level = h.getLevel();
            var hidden = c.part(SavannaParts.HIDDEN_TRIPS).orElseThrow();
            long now = level.getGameTime();
            h.assertTrue((c.away().isAway(level) || sealed && opened >= 0)
                    && c.food().getFood() == 0 && c.ledger().store() == 0, "premature return");
            if (opened < 0) {
                h.assertTrue(worker == null && hidden.isTravelling(id), "hidden ownership lost before breach");
                long[] times = hidden.timesOf(id);
                if (now - times[0] < 175 || !level.isPositionEntityTicking(c.getCenter())) return false;
                var run = hidden.runOf(id);
                h.assertTrue(run.size() == 6 && times[1] - times[0] == 400, "unexpected hidden fixture");
                if (sealed) {
                    if (now < times[1] + 40) return false;
                    expected = run.getLast();
                    c.away().setWatcherForTests(c.getCenter());
                } else {
                    // Five steps in 400 ticks. From tick 175 through 196 the worker is on step two.
                    h.assertTrue(now - times[0] < 210, "missed the middle of the trip");
                    expected = run.get(fill ? 1 : 2);
                    if (fill) {
                        obstruction = run.get(2);
                        level.setBlock(obstruction, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
                    } else {
                        BlockPos roof = run.get(4).above();
                        h.assertTrue(!level.getBlockState(roof).isAir(), "already open");
                        level.setBlock(roof, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                    }
                }
                opened = now;
                SavannaMod.LOGGER.info("[phase2] mode={} time={} expected={} start={} due={}", STEP, now, expected, times[0], times[1]);
            }
            h.assertTrue(now - opened <= 21, "carrier stayed hidden after a loaded breach");
            if (hidden.isTravelling(id)) {
                h.assertTrue(worker == null, "two owners during breach");
                return false;
            }
            h.assertTrue(worker != null && worker.isCarryingSeed() && worker.isNoAi()
                    && worker.blockPosition().equals(expected) && (sealed ? hidden.arrived() == 1 : hidden.brokenInto() == 1)
                    && c.getId().equals(worker.getColonyId()) && worker.getGrownUpAt() == Long.parseLong(trip.get(4)),
                    "incorrect emergence at " + (worker == null ? "missing" : worker.blockPosition()) + " expected " + expected);
            SavannaMod.LOGGER.info("[phase2] emerged time={} delay={} position={} cargo=true", now, now-opened, expected);
            if (fill) level.setBlock(obstruction, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            c.away().setWatcherForTests(c.getCenter());
            worker.setNoAi(false);
            return true;
        }
    }

    // Separate the two chunks as in the Phase 0 reload-order fixture.
    private static class Split {
        final BlockPos remote;
        final ChunkPos field;
        final boolean nestFirst;
        int stage;
        long since;

        Split(BlockPos plant, boolean nestFirst) {
            this.nestFirst = nestFirst;
            remote = plant.east(80);
            field = new ChunkPos(remote);
        }

        boolean restored(GameTestHelper h, Colony c, AbstractAntEntity worker, BlockPos plant, ChunkPos home) {
            var level = h.getLevel();
            long t = h.getTick();
            boolean nest = LandReady.at(level, c.getCenter());
            boolean out = LandReady.at(level, remote);
            switch (stage) {
                case 0 -> {
                    level.setChunkForced(field.x, field.z, true);
                    level.setBlock(remote.below(), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
                    for (var cell : List.of(remote, remote.above()))
                        level.setBlock(cell, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                }
                case 1 -> {
                    if (!level.isPositionEntityTicking(remote)) return false;
                    worker.teleportTo(remote.getX() + 0.5, remote.getY(), remote.getZ() + 0.5);
                }
                case 2 -> {
                    if (t-since < 40) return false;
                    h.assertTrue(worker != null && worker.blockPosition().equals(remote), "not in field");
                    release(level, home, true);
                }
                case 3 -> {
                    if (out || worker != null) return false;
                    h.assertTrue(nest, "nest unloaded with carrier");
                }
                case 4 -> {
                    h.assertTrue(nest && !out && worker == null, "field isolation lost");
                    if (t-since < 1250) return false;
                    level.setChunkForced(home.x, home.z, false);
                }
                case 5 -> {
                    if (nest || out || worker != null) return false;
                }
                case 6 -> {
                    h.assertTrue(!nest && !out && worker == null, "premature reload");
                    if (t-since < 1250 || !c.away().isAway(level)) return false;
                    var first = nestFirst ? home : field;
                    level.setChunkForced(first.x, first.z, true);
                }
                case 7 -> {
                    if (t-since < 80 || (nestFirst ? !nest : worker == null)) return false;
                    h.assertTrue(nest == nestFirst && out != nestFirst && (worker == null) == nestFirst, "not independent");
                    force(level, home);
                    level.setChunkForced(field.x, field.z, true);
                }
                case 8 -> {
                    if (worker == null || !level.isPositionEntityTicking(plant) || !level.isPositionEntityTicking(c.getCenter())) return false;
                    h.assertTrue(worker.isCarryingSeed() && worker.blockPosition().equals(remote)
                            && worker.getGrownUpAt() == Long.parseLong(trip.get(4)) && c.getId().equals(worker.getColonyId()), "changed worker");
                    worker.teleportTo(plant.getX() + 0.5, plant.getY(), plant.getZ() + 0.5);
                    return true;
                }
            }
            SavannaMod.LOGGER.info("[phase2] split stage={} tick={} nest={} field={} body={}", stage, t, nest, out, worker != null);
            since = t;
            stage++;
            return false;
        }
    }

    private static void release(ServerLevel level, ChunkPos home, boolean keepHome) {
        for (long packed : level.getForcedChunks().toLongArray()) {
            var chunk = new ChunkPos(packed);
            if (Math.abs(chunk.x-home.x) <= 6 && Math.abs(chunk.z-home.z) <= 6 && !(keepHome && chunk.equals(home)))
                level.setChunkForced(chunk.x, chunk.z, false);
        }
    }

    /** One active major at the feeding pocket. The original Phase 0 load stays on the same worker. */
    private static final class RaidTrip {
        BlockPos cover, start, target, gate;
        com.antcolonies.savanna.entity.MatabeleEntity major;
        AbstractAntEntity plugger;
        long opened = -1, stopped = -1;

        void interrupt(GameTestHelper h, Colony c, AbstractAntEntity w) {
            var level = h.getLevel();
            var defence = c.part(SavannaParts.RAID_DEFENCE).orElseThrow();
            h.assertTrue(w.isCarryingSeed() && layers(level, c) == 0 && c.food().getFood() == 0,
                    "unbalanced cargo at " + w.blockPosition() + " down=" + w.isDowned());
            if (cover == null) {
                var workers = level.getEntitiesOfClass(com.antcolonies.savanna.entity.TermiteWorkerEntity.class,
                        new net.minecraft.world.phys.AABB(c.getCenter()).inflate(48),
                        a -> c.getId().equals(a.getColonyId()) && a != w);
                h.assertTrue(!workers.isEmpty(), "no plugger");
                plugger = workers.getFirst();
                var cells = c.foragingHoles().tunnels(level).stream().map(t -> t.tunnel())
                        .max(java.util.Comparator.comparingInt(List::size)).orElseThrow();
                h.assertTrue(cells.size() >= 8, "tunnel too short for distinct work sites");
                int i = cells.size() - 2;
                level.setBlock(cells.getLast(), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
                start = cells.get(i);
                // Temporarily isolate the feeding pocket. Restore the route as soon as the major bites through.
                gate = cells.get(i - 4);
                level.setBlock(gate, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
                cover = start.above();
                var back = cells.get(i - 3);
                w.teleportTo(start.getX() + 0.5, start.getY(), start.getZ() + 0.5);
                plugger.setNoAi(true);
                plugger.teleportTo(back.getX() + 0.5, back.getY(), back.getZ() + 0.5);
                for (int y = 1; y <= 12; y++)
                    level.setBlock(cover.above(y), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                var crust = SavannaBlocks.MUD_CRUST.get();
                level.setBlock(cover, crust.withFace(crust.defaultBlockState(), net.minecraft.core.Direction.UP), 3);
                major = com.antcolonies.savanna.registry.SavannaEntities.MATABELE_MAJOR.get().create(level);
                major.moveTo(cover.getX() + 0.5, cover.getY() + 1, cover.getZ() + 0.5, 0, 0);
                major.keepOutOfColonies();
                h.assertTrue(c.nest().isInside(level, start), "carrier outside feeding tunnel");
                major.orderToFight(cover, level.getGameTime() + 6000);
                level.addFreshEntity(major);
                SavannaMod.LOGGER.info("[raid-trip] start={} plugger={} cover={}", start, back, cover);
                return;
            }
            if (opened < 0) {
                if (level.getBlockState(cover).is(SavannaBlocks.MUD_CRUST.get())) {
                    h.assertTrue(h.getTick() < 600, "no bite " + major.blockPosition() + " target " + major.holdsBreach());
                    return;
                }
                level.setBlock(gate, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                opened = h.getTick();
                target = defence.retreatFor(w.getUUID());
                SavannaMod.LOGGER.info("[raid-trip] bite={} target={} plugger={} seal={}", opened, target,
                        defence.retreatFor(plugger.getUUID()), defence.plannedSealNear(cover));
                h.assertTrue(target != null && defence.retreatFor(plugger.getUUID()) != null
                        && !target.equals(defence.retreatFor(plugger.getUUID())), "missing distinct assignments");
                // Isolate the interrupted retreat from a subsequent capture.
                major.discard();
                w.setNoAi(false);
                return;
            }
            if (stopped >= 0) {
                long elapsed = h.getTick() - stopped;
                h.assertTrue(defence.seals().isEmpty(), "packed while both workers still outside at " + elapsed);
                h.assertTrue(target.equals(defence.retreatFor(w.getUUID())), "retreat lost during pause");
                if (elapsed < 275) return;
                trip.add(plugger.getUUID().toString());
                trip.add(Long.toString(target.asLong()));
                try { snapshot(level, w, "retreat"); } catch (IOException e) { throw new java.io.UncheckedIOException(e); }
                h.succeed();
                return;
            }
            h.assertTrue(h.getTick() - opened < 100, "no retreat " + w.blockPosition());
            var running = w.goalSelector.getAvailableGoals().stream().filter(g -> g.isRunning()
                    && g.getGoal() instanceof com.antcolonies.savanna.entity.goal.RetreatGoal).findFirst();
            if (running.isEmpty() || start.equals(w.blockPosition())) return;
            h.assertTrue(!target.equals(w.blockPosition()) && defence.seals().isEmpty(), "too late to interrupt");
            running.get().stop();
            SavannaMod.LOGGER.info("[raid-trip] stopped={} at={} remaining={}", h.getTick(), w.blockPosition(),
                    defence.retreatFor(w.getUUID()));
            stopped = h.getTick();
            w.setNoAi(true);
        }
    }

    private static final class Beds {
        final java.util.Map<BlockPos, net.minecraft.world.level.block.state.BlockState> covered = new java.util.HashMap<>();
        long start = -1;
        boolean away;
        int cycles;

        boolean tick(GameTestHelper h, Colony c, AbstractAntEntity w) {
            var level = h.getLevel();
            if (start < 0) {
                start = h.getTick();
                c.away().setWatcherForTests(null);
                for (var cell : c.food().foodSpots(level, level.getRandom())) {
                    covered.put(cell, level.getBlockState(cell));
                    level.setBlock(cell, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
                }
                h.assertTrue(!covered.isEmpty() && c.food().foodSpots(level, level.getRandom()).isEmpty(), "beds still open");
            }
            long t = h.getTick() - start;
            long phase = t % 800;
            var near = c.getCenter().east(20).getCenter();
            var far = c.getCenter().east(140).getCenter();
            if (phase == 0) com.antcolonies.colony.Watchers.setPretend(List.of(near, far));
            if (phase == 100) com.antcolonies.colony.Watchers.setPretend(List.of(far));
            if (phase == 700) com.antcolonies.colony.Watchers.setPretend(List.of(near));
            h.assertTrue(!c.away().isAway(level) && w != null && w.isCarryingSeed() && c.ledger().store() == 0
                    && layers(level,c) == 0 && c.food().getFood() == 0, "early credit or lost load t=" + t);
            if (phase == 99) h.assertTrue(!c.away().isComingBack(), "second observer ignored");
            if (phase == 699) {
                away = c.away().isComingBack();
                h.assertTrue(away, "never left observation range");
            }
            if (phase == 799) {
                h.assertTrue(away && !c.away().isComingBack(), "did not settle after short absence");
                cycles++;
                away = false;
                SavannaMod.LOGGER.info("[phase2] short return={} t={} savedBytes={} cargo=true", cycles, t, c.save().sizeInBytes());
            }
            if (t == 2400) w.setNoAi(false);
            if (t < 2600) return false;
            h.assertTrue(c.food().foodSpots(level, level.getRandom()).isEmpty(), "bed opened early");
            covered.forEach((cell, state) -> level.setBlock(cell, state, 3));
            com.antcolonies.colony.Watchers.setPretend(List.of());
            c.away().setWatcherForTests(c.getCenter());
            SavannaMod.LOGGER.info("[phase2] reopened={} t={}", covered.size(), t);
            return true;
        }
    }

    private static final class Finder {
        UUID id;
        BlockPos hay, from;
        long started;
        boolean inside;

        void tick(GameTestHelper h, Colony c, AbstractAntEntity carrier, BlockPos plant) {
            var level = h.getLevel();
            boolean create = STEP.equals("discover");
            boolean verify = STEP.equals("reported");
            long tick = h.getTick();
            h.assertTrue(carrier.isCarryingSeed() && c.food().getFood() == 0 && layers(level,c) == 0
                    && c.ledger().store() == 0, "unrelated load changed");
            if (id == null) {
                if (create) {
                    var workers = level.getEntitiesOfClass(com.antcolonies.savanna.entity.TermiteWorkerEntity.class,
                            new net.minecraft.world.phys.AABB(c.getCenter()).inflate(48),
                            a -> c.getId().equals(a.getColonyId()) && a != carrier);
                    if (workers.isEmpty()) return;
                    var finder = workers.getFirst();
                    finder.restoreWorkerForm(c, false);
                    ((TermiteWorkerEntity) carrier).restoreWorkerForm(c, true);
                    id = finder.getUUID();
                    hay = plant.south(7);
                    from = hay.north();
                    level.setBlock(hay, net.minecraft.world.level.block.Blocks.HAY_BLOCK.defaultBlockState(), 3);
                    finder.setNoAi(true);
                    finder.teleportTo(from.getX() + 0.5, from.getY(), from.getZ() + 0.5);
                    c.food().rescanPlantsSoon();
                    trip.add(id.toString());
                    trip.add(Long.toString(hay.asLong()));
                } else {
                    id = UUID.fromString(trip.get(6));
                    hay = BlockPos.of(Long.parseLong(trip.get(7)));
                    from = BlockPos.of(Long.parseLong(trip.get(8)));
                }
                started = tick;
            }
            var finder = (AbstractAntEntity) level.getEntity(id);
            h.assertTrue(finder != null && finder.isAlive() && !finder.isCarrying() && c.getId().equals(finder.getColonyId()),
                    "empty finder changed");
            if (tick == started) {
                h.assertTrue(finder.blockPosition().equals(from), "moved during restart");
                // An absent form also reads as minor. Require the explicit saved value.
                var tag = finder.saveWithoutId(new net.minecraft.nbt.CompoundTag());
                h.assertTrue(tag.getString("WorkerForm").equals("MINOR")
                        && ((TermiteWorkerEntity) carrier).workerForm() == TermiteWorkerEntity.Form.MAJOR,
                        "lost finder or observer form");
            }
            inside |= c.nest().isInside(level, finder.blockPosition());
            var map = c.foodMap();
            boolean pending = map.pendingReturn(id, false);
            boolean known = map.isKnown(hay);
            boolean shared = map.knows(hay, carrier.getUUID());
            h.assertTrue(shared == known, "major learned early or missed the public report");
            if (tick == started || (known && !verify)) {
                SavannaMod.LOGGER.info("[phase3] {} minor={} major={} majorKnows={} inside={} pending={}",
                        STEP, id, carrier.getUUID(), shared, inside, pending);
            }
            if (verify) {
                h.assertTrue(known && !pending, "report lost or replayed");
                if (tick - started >= 200) h.succeed();
                return;
            }
            h.assertTrue(!known || inside, "public before entrance");
            if (create && !pending) {
                h.assertTrue(tick - started < 200, "no discovery");
                return;
            }
            h.assertTrue(known != pending && map.knows(hay, id), "lost or duplicated discovery");
            if (STEP.equals("report") && !known || STEP.equals("interrupt") && from.distManhattan(finder.blockPosition()) < 2) {
                finder.setNoAi(false);
                return;
            }
            h.assertTrue(known == STEP.equals("report"), "wrong report stage");
            finder.setNoAi(true);
            if (!create) trip.remove(8);
            trip.add(Long.toString(finder.blockPosition().asLong()));
            var records = c.save().getList("pendingFinds", 10);
            SavannaMod.LOGGER.info("[phase2] finder={} t={} at={} known={} rows={} savedBytes={}",
                    id, tick, finder.blockPosition(), known, records.size(), c.save().sizeInBytes());
            try { snapshot(level, carrier, STEP); } catch (IOException e) { throw new java.io.UncheckedIOException(e); }
            h.succeed();
        }
    }

    /** Two extra adults on the original cut save, first in the population and then as live bodies. */
    private static void forms(GameTestHelper h, Colony c, AbstractAntEntity carrier, BlockPos plant) {
        var level = h.getLevel();
        var pop = c.population();
        boolean seed = STEP.equals("forms");
        boolean bodies = STEP.equals("bodies");
        h.assertTrue(carrier.isCarryingSeed() && c.food().getPiecesCut(plant) == 1 && layers(level,c) == 0
                && c.ledger().store() == 0, "interfered with the original trip");
        h.assertTrue(c.getCount(Caste.WORKER) == (seed ? 4 : 6), "worker total changed");
        h.assertTrue(pop.inside(Caste.WORKER) == (seed || bodies ? 0 : 2), "wrong number inside");
        if (seed) {
            pop.addNewMembers(Caste.WORKER, -12000, 1);
            pop.addSecondWorkers(-120000, 1);
        }
        if (!bodies) h.assertTrue(pop.secondWorkersInside() == 1 && pop.insideTotal() == 2, "wrong split");
        var room = c.nest().getHomeChamber(level).room();
        var pair = new java.util.ArrayList<TermiteWorkerEntity>();
        for (int i = 0; i < 2; i++) {
            var worker = (TermiteWorkerEntity) (bodies ? level.getEntity(UUID.fromString(trip.get(6 + i)))
                    : pop.comeOutAt(level, Caste.WORKER, room.get(i)));
            h.assertTrue(worker != null && c.getId().equals(worker.getColonyId()), "missing worker");
            worker.setNoAi(true);
            boolean major = worker.workerForm() == TermiteWorkerEntity.Form.MAJOR;
            if (seed) {
                worker.setLastMeal(major ? -4800 : -2400);
                if (major) worker.comeOutWithLegsGone(1, -3600);
            }
            h.assertTrue(Math.floorDiv(worker.getGrownUpAt(), 1200) == (major ? -100 : -10)
                    && Math.floorDiv(worker.getLastMeal(), 1200) == (major ? -4 : -2)
                    && worker.lostLegs() == (major ? 1 : 0) && (!major || worker.lostLegAt() == -3600),
                    "form mismatch " + worker.workerForm() + " grew=" + worker.getGrownUpAt()
                            + " ate=" + worker.getLastMeal() + " lost=" + worker.lostLegs());
            pair.add(worker);
            SavannaMod.LOGGER.info("[phase3] {} {} id={} grew={} meal={} injury={}", STEP, worker.workerForm(),
                    worker.getUUID(), worker.getGrownUpAt(), worker.getLastMeal(), worker.lostLegs());
        }
        h.assertTrue(pair.getFirst().workerForm() != pair.getLast().workerForm()
                && pop.insideTotal() == 0 && c.getCount(Caste.WORKER) == 6, "duplicate or missing form");
        if (bodies) {
            h.succeed();
            return;
        }
        for (var worker : pair) {
            if (seed) c.away().foldInNow(level, worker);
            else trip.add(worker.getUUID().toString());
        }
        if (seed) h.assertTrue(pop.insideTotal() == 2 && pop.secondWorkersInside() == 1
                && pop.withLegsGoneInside(Caste.WORKER) == 1, "fold lost form or injury");
        try { snapshot(level, carrier, STEP); } catch (IOException e) { throw new java.io.UncheckedIOException(e); }
        h.succeed();
    }

    // Fork one real load into sealed and reopened copies of the same stopped server.
    private static final class BlockedReturn {
        private int ticks;
        private int delivered = -1;
        private boolean crossed;

        void tick(GameTestHelper h, Colony c, TermiteWorkerEntity w) {
            var level = h.getLevel();
            var origin = c.getCenter().east(10);
            var gate = origin.south(3);
            var side = gate.east(3);
            boolean settled = STEP.equals("settled");
            if (ticks == 0) {
                h.assertTrue(w.isNoAi() && w.blockPosition().asLong() == Long.parseLong(trip.get(5))
                        && w.isCarryingSeed() != settled, "wrong saved carrier state");
                if (STEP.equals("trap")) {
                    w.restoreWorkerForm(c, true);
                    // The original cut world has uneven terrain beyond its cleared patch.
                    for (int x = -4; x <= 4; x++) for (int z = 1; z <= 11; z++)
                        level.setBlock(origin.offset(x, -1, z), Blocks.STONE.defaultBlockState(), 3);
                    TermiteForkTests.buildLoop(level, origin);
                    level.setBlock(gate, Blocks.STONE.defaultBlockState(), 3);
                    var start = origin.south(10);
                    w.teleportTo(start.getX() + 0.5, start.getY(), start.getZ() + 0.5);
                }
                if (!settled) w.setNoAi(false);
            }
            h.assertTrue(w.isAlive() && c.getId().equals(w.getColonyId())
                    && w.getGrownUpAt() == Long.parseLong(trip.get(4))
                    && w.workerForm() == TermiteWorkerEntity.Form.MAJOR, "marked major changed");
            h.assertTrue(level.getBlockState(gate).is(Blocks.STONE) && c.ledger().store() == 0
                    && !c.away().isAway(level), "gate, pending credit or presence changed");
            boolean open = settled || (STEP.equals("divert") && ticks >= 1300);
            if (!settled && open && ticks == 1300) level.setBlock(side, Blocks.AIR.defaultBlockState(), 3);
            h.assertTrue(open ? level.isEmptyBlock(side) : level.getBlockState(side).is(Blocks.STONE), "wrong side gate");
            if (w.isCarryingSeed()) {
                h.assertTrue(!settled && delivered < 0 && layers(level, c) == 0 && c.food().getFood() == 0
                        && !w.isNoAi(), "duplicated or inactive load");
                var pos = w.blockPosition();
                if (!open) h.assertTrue(pos.getY() == origin.getY() && pos.getZ() >= origin.getZ() + 4
                        && pos.getZ() <= origin.getZ() + 10 && Math.abs(pos.getX() - origin.getX()) <= 3,
                        "escaped closed loop " + pos);
                if (pos.equals(side)) crossed = true;
            } else {
                h.assertTrue(open && (settled || crossed) && layers(level, c) == 1 && c.food().getFood() == 1,
                        "lost load or invalid delivery");
                if (delivered < 0) {
                    delivered = ticks;
                    w.setNoAi(true);
                }
            }
            if ((STEP.equals("trap") && ticks == 200) || (STEP.equals("closed") && ticks == 1400)
                    || (delivered >= 0 && ticks - delivered == 200)) {
                SavannaMod.LOGGER.info("[phase3] {} major={} ticks={} cargo={} sideCrossed={} delivered={} food={} layers={} pending=0",
                        STEP, w.getUUID(), ticks, w.isCarryingSeed(), crossed, delivered, c.food().getFood(), layers(level, c));
                if (STEP.equals("trap") || STEP.equals("divert")) {
                    try { snapshot(level, w, STEP); } catch (IOException e) { throw new java.io.UncheckedIOException(e); }
                }
                h.succeed();
            }
            ticks++;
        }
    }

    private static final List<String> PRIVATE_STAGES = List.of("soloCut", "soloHome", "soloStore", "soloLoss", "soloLost", "soloUnload", "soloFar", "soloFarLoss", "soloFarLost");

    // Two independent major finders. Only one moves. The minor and the original cargo stay paused.
    private static final class PrivateTrip {
        final BlockPos hay = BlockPos.of(Long.parseLong(trip.get(7)));
        final boolean farLoss = STEP.equals("soloFarLoss"), farLost = STEP.equals("soloFarLost");
        final boolean unload = STEP.equals("soloUnload"), distance = unload || STEP.equals("soloFar") || farLoss;
        final boolean cut = STEP.equals("soloCut"), home = distance || STEP.equals("soloHome");
        final boolean loss = STEP.equals("soloLoss") || farLoss, lost = STEP.equals("soloLost") || farLost;
        TermiteWorkerEntity first, other;
        int ticks, deposited = -1;

        long departure = -1, absent = -1, recall = -1;
        boolean resumed;

        // The private cut is already saved. Keep AI paused until both finders return from
        // actual chunk eviction or the loaded colony's distant simulation.
        boolean waiting(GameTestHelper h, Colony c, ChunkPos center, boolean ready, AbstractAntEntity carrier) {
            if (!distance || resumed) return false;
            var level = h.getLevel();
            var id = UUID.fromString(trip.get(9));
            var rival = UUID.fromString(trip.get(10));
            var worker = (TermiteWorkerEntity) level.getEntity(id);
            var second = (TermiteWorkerEntity) level.getEntity(rival);
            long t = h.getTick();
            var map = c.foodMap();
            boolean present = ready && carrier != null && worker != null && second != null
                    && level.isPositionEntityTicking(hay);
            if (departure < 0) {
                if (!present) {
                    h.assertTrue(t < 300, "private trip never loaded");
                    return true;
                }
                map.setTestArea(new net.minecraft.world.phys.AABB(hay));
                c.part(SavannaParts.FUNGUS_GARDEN).orElseThrow().setAgeingSpeedForTests(0);
                h.assertTrue(!c.away().isAway(level) && worker.isNoAi() && worker.isCarryingSeed()
                        && worker.secondWorkerForm() && second.isNoAi() && second.secondWorkerForm()
                        && !second.isCarryingSeed() && layers(level, c) == 0, "invalid departure");
                departure = t;
                if (unload) release(level, center, false);
                else c.away().setWatcherForTests(c.getCenter().east(100));
            }
            h.assertTrue(c.getCount(Caste.WORKER) == 6 && c.ledger().store() == 0 && c.food().getFood() == 0
                    && c.food().getPiecesCut(hay) == 1 && !map.isKnown(hay) && !map.confirmed(hay)
                    && map.knows(hay, id) && map.knows(hay, rival), "early credit or private state lost at " + t);
            if (!unload) h.assertTrue(present && worker.isCarryingSeed() && !second.isCarryingSeed()
                    && carrier.isCarryingSeed(), "loaded finder or cargo folded at " + t);
            if (recall < 0) {
                if (unload && (worker != null || second != null || carrier != null
                        || LandReady.at(level, hay) || LandReady.at(level, c.getCenter()))) {
                    h.assertTrue(absent < 0 && t - departure < 1200, "could not maintain real unload");
                    return true;
                }
                if (absent < 0) absent = t;
                if (t - absent < 1400) return true;
                h.assertTrue(c.away().isAway(level) && (!unload || c.away().isFrozen(id) && c.away().isFrozen(rival)),
                        "absence did not enter distant simulation");
                var rows = c.save().getList("trialInvestigations", 10);
                h.assertTrue(rows.size() == 1 && rows.getCompound(0).getLong("plant") == hay.asLong()
                        && rows.getCompound(0).hasUUID("cutter") && rows.getCompound(0).getUUID("cutter").equals(id),
                        "private reservation lost while away");
                recall = t;
                SavannaMod.LOGGER.info("[distance] {} id={} departure={} absent={} recall={} frozen={} inside={} food=0",
                        STEP, id, departure, absent, recall, c.away().isFrozen(id), c.population().inside(Caste.WORKER));
                // Leave the watcher distant for the death and its aftermath.
                if (farLoss) {
                    resumed = true;
                    return false;
                }
                if (unload) force(level, center);
                else c.away().setWatcherForTests(c.getCenter());
                return true;
            }
            if (!present || c.away().isComingBack() || c.away().isFrozen(id) || c.away().isFrozen(rival)) {
                h.assertTrue(t - recall < 600, "private finders did not return");
                return true;
            }
            h.assertTrue(!hay.equals(c.food().findGrass(level, second.blockPosition(), java.util.Set.of(), rival)),
                    "rival recruited before return");
            resumed = true;
            SavannaMod.LOGGER.info("[distance] {} restored={} position={} rivalBlocked=true", STEP, t, worker.blockPosition());
            return false;
        }

        TermiteWorkerEntity spawn(ServerLevel level, Colony c, BlockPos at) {
            var w = com.antcolonies.savanna.registry.SavannaEntities.TERMITE_WORKER.get().create(level);
            w.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
            w.restoreWorkerForm(c, true);
            w.joinColony(c);
            w.setGrownUpAt(level.getGameTime() - 250000);
            w.setLastAte(level.getGameTime());
            w.setNoAi(true);
            level.addFreshEntity(w);
            trip.add(w.getUUID().toString());
            return w;
        }

        void tick(GameTestHelper h, Colony c, AbstractAntEntity carrier) {
            var level = h.getLevel();
            var map = c.foodMap();
            if (ticks == 0) {
                map.setTestArea(new net.minecraft.world.phys.AABB(hay));
                c.part(SavannaParts.FUNGUS_GARDEN).orElseThrow().setAgeingSpeedForTests(0);
                if (cut) {
                    map.enableInvestigationsForTests();
                    first = spawn(level, c, hay.north());
                    other = spawn(level, c, hay.north(2));
                    // Register both ages so the older finder gets the foraging role.
                    first.setGrownUpAt(level.getGameTime() - 260000);
                    c.roleOf(level, other);
                    SavannaMod.LOGGER.info("[solo] finder={} role={} other={}", first.getUUID(), c.roleOf(level, first), other.getUUID());
                    trip.add("0");
                } else {
                    first = (TermiteWorkerEntity) level.getEntity(UUID.fromString(trip.get(9)));
                    other = (TermiteWorkerEntity) level.getEntity(UUID.fromString(trip.get(10)));
                    if (other == null || !lost && first == null) {
                        h.assertTrue(h.getTick() < 300, "missing finder");
                        return;
                    }
                    // A loose item can be in a different chunk from both surviving workers.
                    if (lost && trip.size() > 12 && level.getEntity(UUID.fromString(trip.get(12))) == null) {
                        h.assertTrue(h.getTick() < 300, "saved forage did not load");
                        return;
                    }
                    h.assertTrue(lost ? first == null : first.secondWorkerForm() && first.isCarryingSeed()
                            && first.isNoAi() && first.blockPosition().asLong() == Long.parseLong(trip.get(11)),
                            "wrong saved finder");
                }
            }
            ticks++;
            var id = UUID.fromString(trip.get(9));
            h.assertTrue(carrier.isCarryingSeed() && carrier.isNoAi() && c.ledger().store() == 0
                    && other.isAlive() && other.isNoAi() && other.secondWorkerForm() && !other.isCarryingSeed(),
                    "unrelated cargo or second finder changed");
            if (cut && (!map.knows(hay, id) || !map.knows(hay, other.getUUID()))) {
                h.assertTrue(ticks < 150, "no independent discoveries");
                return;
            }
            if (cut && first.isNoAi()) {
                h.assertTrue(c.isForagingTime(level), "outside foraging hours");
                first.setNoAi(false);
            }
            if (ticks % 100 == 0 && !lost && !loss) SavannaMod.LOGGER.info("[solo] {} tick={} at={} role={} cargo={}",
                    STEP, ticks, first.blockPosition().subtract(hay), c.roleOf(level, first), first.isCarryingSeed());
            if (ticks == 80) {
                if (loss) first.kill();
                else if (!cut && !lost) first.setNoAi(false);
            }
            boolean dead = lost || loss && ticks >= 80;
            int food = c.food().getFood(), returns = map.successfulReturns(hay);
            h.assertTrue(c.getCount(Caste.WORKER) == (dead ? 5 : 6), "wrong worker count");
            boolean loaded = !dead && first.isCarryingSeed();
            boolean available = hay.equals(c.food().findGrass(level, other.blockPosition(), java.util.Set.of(), other.getUUID()));
            h.assertTrue(layers(level, c) == food && c.food().getPiecesCut(hay) == food + (loaded || dead ? 1 : 0),
                    "private piece imbalance");
            h.assertTrue(map.knows(hay, other.getUUID()) && map.knows(hay, id) != dead
                    && map.isKnown(hay) == (returns == 1) && returns <= 1, "wrong private knowledge");
            if (farLoss || farLost) {
                h.assertTrue(!farLoss || c.away().isAway(level), "returned before distant death check");
                var workers = c.population().realMembers(level).stream().filter(TermiteWorkerEntity.class::isInstance)
                        .map(TermiteWorkerEntity.class::cast).toList();
                long majors = workers.stream().filter(TermiteWorkerEntity::secondWorkerForm).count()
                        + c.population().secondWorkersInside();
                int total = workers.size() + c.population().inside(Caste.WORKER);
                h.assertTrue(total == c.getCount(Caste.WORKER) && majors == (dead ? 2 : 3) && total - majors == 3,
                        "wrong specialist loss total=" + total + " majors=" + majors);
                if (ticks == 160) SavannaMod.LOGGER.info("[specialist] {} away={} minors={} majors={} pending={} otherEligible={}",
                        STEP, c.away().isAway(level), total - majors, majors, map.pendingReturn(id, false), available);
            }
            if (dead) {
                // An item can bounce off the edge of this raised patch and fall to the arena floor.
                var drops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                        new net.minecraft.world.phys.AABB(hay).inflate(16, level.getHeight(), 16),
                        item -> item.getItem().is(com.antcolonies.savanna.registry.SavannaItems.FORAGE.get()));
                h.assertTrue(available && returns == 0 && food == 0 && drops.size() == 1
                        && drops.getFirst().getItem().getCount() == 1 && (lost || !first.isAlive()),
                        "lost finder left claim, credit or wrong drop " + drops);
                var drop = drops.getFirst();
                if (loss && ticks == 80) {
                    h.assertTrue(drop.distanceToSqr(first) < 1, "drop did not start at finder");
                    trip.add(drop.getUUID().toString());
                }
                // Earlier soloLoss checkpoints predate the item ID.
                if (farLoss || farLost || trip.size() > 12) {
                    h.assertTrue(drop.getUUID().toString().equals(trip.get(12)), "changed drop identity");
                    if (ticks == 160) SavannaMod.LOGGER.info("[specialist] drop={} at={}", drop.getUUID(), drop.position());
                }
                if (ticks < 160) return;
            } else if (cut || home || loss) {
                h.assertTrue(food == 0 && (cut || loaded), "lost cargo before confirmation");
                if (returns == 0) {
                    if (loaded) h.assertTrue(!available, "private place reopened early");
                    if (!cut || !loaded) return;
                    h.assertTrue(first.blockPosition().distSqr(hay) <= 3, "remote cut");
                } else h.assertTrue(home && ticks >= 80 && c.nest().isInside(level, first.blockPosition()), "early confirmation");
            } else {
                h.assertTrue(returns == 1, "confirmation changed");
                if (loaded) return;
                if (deposited < 0) {
                    first.setNoAi(true);
                    deposited = ticks;
                }
                h.assertTrue(food == 1, "missing deposit");
                if (ticks - deposited < 160) return;
            }
            if (!dead) {
                first.setNoAi(true);
                trip.set(11, Long.toString(first.blockPosition().asLong()));
            }
            SavannaMod.LOGGER.info("[solo] {} id={} ticks={} loaded={} returns={} food={} otherEligible={} dead={}",
                    STEP, id, ticks, loaded, returns, food, available, dead);
            if (cut || home || loss) {
                try { snapshot(level, carrier, distance && !farLoss ? "soloHome" : STEP); } catch (IOException e) { throw new java.io.UncheckedIOException(e); }
            }
            h.succeed();
        }
    }

    /** Start at the private minor's interrupted walk. Keep the original unrelated load paused. */
    private static final class Recruitment {
        final BlockPos hay = BlockPos.of(Long.parseLong(trip.get(7)));
        final List<TermiteWorkerEntity> crew = new java.util.ArrayList<>();
        final boolean contact = STEP.equals("contact"), missing = STEP.equals("vanished");
        final boolean pair = STEP.equals("pair");
        final boolean recruit = STEP.equals("recruit"), verify = STEP.equals("harvested");
        final TestClock clock;
        TermiteWorkerEntity investigator;
        boolean started, released;
        int ticks, peak, finished = -1;

        Recruitment(TestClock clock) {
            this.clock = clock;
            // The restored colony is far outside the single disposable shard's arena.
            Colony.setTestTime((level, pos) -> clock.dayTime());
        }

        void save(GameTestHelper h, Colony c, AbstractAntEntity carrier) {
            investigator.setNoAi(true);
            crew.forEach(w -> w.setNoAi(true));
            if (contact) {
                trip.add(investigator.getUUID().toString());
                trip.add("0");
                trip.add(Long.toString(investigator.getGrownUpAt()));
                for (var w : crew) trip.add(w.getUUID().toString());
            }
            trip.set(10, Long.toString(investigator.blockPosition().asLong()));
            SavannaMod.LOGGER.info("[recruit] {} id={} ticks={} peak={} cuts={} returns={} food={} cargo={}",
                    STEP, investigator.getUUID(), ticks, peak, c.food().getPiecesCut(hay),
                    c.foodMap().successfulReturns(hay), c.food().getFood(), investigator.isCarryingSeed());
            if (!missing && !verify) {
                try { snapshot(h.getLevel(), carrier, STEP); } catch (IOException e) { throw new java.io.UncheckedIOException(e); }
            }
            h.succeed();
        }

        // Probe the selector on the final disposable copy, with all live workers paused.
        void checkCapacity(GameTestHelper h, Colony c) {
            var level = h.getLevel();
            var food = c.food();
            var held = new java.util.ArrayList<UUID>();
            while (food.hasStoreRoom(level)) {
                var id = UUID.randomUUID();
                h.assertTrue(held.size() < 1024 && food.claimStorePlace(level, id), "unbounded garden");
                held.add(id);
            }
            var first = crew.getFirst();
            var other = crew.getLast();
            java.util.function.Predicate<TermiteWorkerEntity> offered = w -> hay.equals(
                    food.findGrass(level, w.blockPosition(), java.util.Set.of(), w.getUUID()));
            h.assertTrue(held.size() >= 4 && !offered.test(first), "full garden recruited");
            food.releaseStorePlace(held.removeLast());
            h.assertTrue(offered.test(first), "one vacancy not offered");
            food.claimGrass(level, hay, first.getUUID());
            h.assertTrue(!offered.test(other), "two claims for one garden place");
            food.releaseGrass(first.getUUID());
            h.assertTrue(offered.test(other), "cancelled job held the vacancy");
            held.forEach(food::releaseStorePlace);
            for (int i = 0; i < 4; i++) {
                var w = crew.get(i);
                h.assertTrue(offered.test(w), "missing place " + i);
                food.claimGrass(level, hay, w.getUUID());
            }
            h.assertTrue(!offered.test(other), "fifth cutter bypassed hay limit");
            crew.forEach(w -> food.releaseGrass(w.getUUID()));
            SavannaMod.LOGGER.info("[recruit] garden full=0 lastVacancy=1 cancelled=reopened hayLimit=4");
        }

        void tick(GameTestHelper h, Colony c, AbstractAntEntity carrier) {
            var level = h.getLevel();
            var map = c.foodMap();
            var scout = (TermiteWorkerEntity) level.getEntity(UUID.fromString(trip.get(6)));
            if (scout == null && !started) { h.assertTrue(h.getTick() < 300, "missing scout"); return; }
            h.assertTrue(scout != null && scout.workerForm() == TermiteWorkerEntity.Form.MINOR && carrier.isCarryingSeed()
                    && carrier.isNoAi() && c.ledger().store() == 0, "changed scout or unrelated load");
            if (!started) {
                map.setTestArea(new net.minecraft.world.phys.AABB(hay));
                c.population().setOnForTests(false);
                c.part(SavannaParts.FUNGUS_GARDEN).orElseThrow().setAgeingSpeedForTests(0);
                if (contact) {
                    map.enableInvestigationsForTests();
                    h.assertTrue(!map.isKnown(hay) && map.knows(hay, scout.getUUID()), "missing private report");
                    scout.setNoAi(false);
                    for (int i = 0; i < 6; i++) {
                        var w = com.antcolonies.savanna.registry.SavannaEntities.TERMITE_WORKER.get().create(level);
                        var p = c.getCenter().offset(i % 3 - 1, 0, -2);
                        w.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, 0, 0);
                        w.restoreWorkerForm(c, true);
                        w.joinColony(c);
                        w.setGrownUpAt(level.getGameTime() - 250000 - i);
                        w.setLastAte(level.getGameTime());
                        w.setNoAi(true);
                        level.addFreshEntity(w);
                        crew.add(w);
                    }
                } else {
                    for (int i = 12; i < 18; i++) {
                        var w = (TermiteWorkerEntity) level.getEntity(UUID.fromString(trip.get(i)));
                        if (w == null) {
                            h.assertTrue(h.getTick() < 300, "missing crew member " + trip.get(i)
                                    + " inside=" + c.population().insideTotal());
                            crew.clear();
                            return;
                        }
                        crew.add(w);
                    }
                    investigator = (TermiteWorkerEntity) level.getEntity(UUID.fromString(trip.get(9)));
                    boolean loaded = pair ? Boolean.parseBoolean(trip.get(18 + crew.indexOf(investigator))) : !recruit && !verify;
                    h.assertTrue(crew.contains(investigator) && investigator.isNoAi()
                            && investigator.getGrownUpAt() == Long.parseLong(trip.get(11))
                            && investigator.blockPosition().asLong() == Long.parseLong(trip.get(10))
                            && investigator.isCarryingSeed() == loaded && map.isKnown(hay)
                            && map.successfulReturns(hay) == (verify ? 3 : STEP.equals("confirm") || missing ? 0 : 1),
                            "wrong restart state");
                    if (pair) {
                        for (int i = 0; i < crew.size(); i++)
                            h.assertTrue(crew.get(i).isCarryingSeed() == Boolean.parseBoolean(trip.get(18 + i)), "swapped loads");
                    }
                    if (missing) level.setBlock(hay, Blocks.AIR.defaultBlockState(), 3);
                }
                started = true;
            }
            ticks++;
            h.assertTrue(crew.size() == 6 && crew.stream().allMatch(w -> w.isAlive() && w.secondWorkerForm()
                    && c.getId().equals(w.getColonyId())), "crew changed");
            if (!map.isKnown(hay) && contact) return;
            if (!released && (contact || ticks >= 60)) {
                if (contact) {
                    h.assertTrue(c.nest().isInside(level, scout.blockPosition()), "early report");
                    scout.setNoAi(true);
                    clock.skipTo(0);
                }
                if (contact || recruit) {
                    crew.forEach(w -> c.roleOf(level, w));
                    h.assertTrue(c.isForagingTime(level), "restored colony still on daytime clock");
                    SavannaMod.LOGGER.info("[recruit] {} roles={} hay={} room={} at={}", STEP,
                            crew.stream().map(w -> c.roleOf(level, w)).toList(),
                            c.food().findGrass(level, c.getCenter(), java.util.Set.of(), crew.getFirst().getUUID()),
                            c.food().hasStoreRoom(level), c.timeOfDay(level));
                    crew.forEach(w -> w.setNoAi(false));
                } else if (pair) {
                    crew.forEach(w -> w.setNoAi(!w.isCarryingSeed()));
                } else if (!verify) investigator.setNoAi(false);
                released = true;
            }
            int claims = 0, loads = 0;
            for (var w : crew) {
                if (c.food().hasGrassClaimForTests(w.getUUID())) claims++;
                if (pair && !w.isCarryingSeed()) w.setNoAi(true);
                if (w.isCarryingSeed()) {
                    loads++;
                    if (contact) investigator = w;
                    if (!recruit && !pair) h.assertTrue(w == investigator, "different cutter");
                    if (recruit) w.setNoAi(true);
                }
            }
            int food = c.food().getFood();
            int returns = map.successfulReturns(hay);
            int cuts = c.food().getPiecesCut(hay);
            h.assertTrue(layers(level, c) == food && (missing ? 1 : cuts) == loads + food, "piece imbalance");
            peak = Math.max(peak, claims + loads);
            if (contact) {
                h.assertTrue(peak <= 1 && returns == 0 && food == 0, "early recruitment");
                if (loads == 1) {
                    h.assertTrue(investigator.blockPosition().distSqr(hay) <= 3, "cut away from source");
                    save(h, c, carrier);
                }
            } else if (STEP.equals("confirm")) {
                h.assertTrue(loads == 1 && food == 0, "deposit before return checkpoint");
                if (returns == 1) {
                    h.assertTrue(c.nest().isInside(level, investigator.blockPosition()), "confirmed outside");
                    save(h, c, carrier);
                }
            } else if (recruit) {
                h.assertTrue(returns == 1 && peak <= 2 && food == 1, "follow-up overflow");
                if (loads < 2) return;
                for (var w : crew) trip.add(Boolean.toString(w.isCarryingSeed()));
                save(h, c, carrier);
            } else if (pair) {
                h.assertTrue(cuts == 3 && claims == 0 && returns <= 3, "pair replayed");
                if (food == 3 && returns == 3) save(h, c, carrier);
            } else {
                h.assertTrue(returns == (missing ? 0 : verify ? 3 : 1), "confirmation replay or loss");
                if (loads > 0) return;
                h.assertTrue(food == (verify ? 3 : 1), "duplicate delivery");
                if (finished < 0) {
                    investigator.setNoAi(true);
                    finished = ticks;
                }
                if (ticks - finished >= 160) {
                    if (verify) checkCapacity(h, c);
                    if (missing) h.assertTrue(!map.isKnown(hay), "stale report");
                    save(h, c, carrier);
                }
            }
        }
    }

    @GameTest(template = "arena", timeoutTicks = 8000, skyAccess = true)
    public static void stressTermiteJourney(GameTestHelper h) {
        var level = h.getLevel();
        BlockedReturn blocked = List.of("trap", "closed", "divert", "settled").contains(STEP) ? new BlockedReturn() : null;
        var forms = List.of("forms", "restoreForms", "bodies");
        var stages = List.of("discover", "interrupt", "report", "reported");
        Finder finder = stages.contains(STEP) ? new Finder() : null;
        var trips = List.of("contact", "confirm", "deliver", "recruit", "pair", "harvested");
        var clock = TestClock.still(h, finder != null || STEP.equals("contact") ? 12 : 0);
        Recruitment recruitment = trips.contains(STEP) || STEP.equals("vanished") ? new Recruitment(clock) : null;
        var c = ColonyManager.get(level).getColony(UUID.fromString(trip.get(1)));
        var id = UUID.fromString(trip.get(2));
        var plant = BlockPos.of(Long.parseLong(trip.get(3)));
        var home = new ChunkPos(c.getCenter());
        Split split = STEP.equals("nest") || STEP.equals("field") ? new Split(plant, STEP.equals("nest")) : null;
        Beds beds = STEP.equals("beds") ? new Beds() : null;
        RaidTrip raid = STEP.equals("raid") ? new RaidTrip() : null;
        boolean expire = STEP.equals("expire");
        boolean retreat = STEP.equals("retreat") || expire;
        boolean[] arrived = {false};
        boolean hide = STEP.equals("hide");
        Breach breach = List.of("breach", "fill", "sealed").contains(STEP) ? new Breach() : null;
        boolean verify = STEP.equals("verify");
        boolean cling = STEP.equals("cling");
        boolean grip = STEP.equals("grip");
        boolean cliff = STEP.equals("cliff") || cling;
        boolean landing = STEP.equals("land") || grip;
        boolean detour = STEP.equals("detour");
        boolean walking = STEP.equals("walk") || cliff || detour;
        BlockPos[] barrier = {null}, stop = {null};
        boolean unload = STEP.equals("unload") || walking;
        BlockPos[] departure = {null};
        boolean resume = STEP.equals("resume");
        PrivateTrip solo = PRIVATE_STAGES.contains(STEP) ? new PrivateTrip() : null;
        if (solo != null) Colony.setTestTime((world, pos) -> clock.dayTime());
        var sequence = solo != null ? PRIVATE_STAGES : trips.contains(STEP) ? trips : forms.contains(STEP) ? forms : stages;
        String expectedStage = STEP.equals("soloLoss") || solo != null && solo.distance ? "soloCut"
                : STEP.equals("soloCut") || STEP.equals("contact") ? "interrupt"
                : STEP.equals("vanished") ? "contact"
                : STEP.equals("settled") ? "divert"
                : STEP.equals("closed") || STEP.equals("divert") ? "trap"
                : sequence.indexOf(STEP) > 0 ? sequence.get(sequence.indexOf(STEP) - 1)
                : retreat ? "retreat" : breach != null ? "hidden" : verify ? "deposited"
                : resume ? "away" : grip ? "cling" : landing ? "cliff" : "cut";
        h.assertTrue(trip.get(0).equals(expectedStage), "wrong input stage");
        h.assertTrue(h.absolutePos(BlockPos.ZERO).distSqr(c.getCenter()) > 256 * 256, "overlapping test worlds");
        force(level, home);
        c.setRainForTests(false);
        Galleries.of(c).setSwitchForTests(false);
        long[] began = {-1}, away = {-1}, released = {-1}, deposited = {-1}, missing = {-1};
        h.onEachTick(() -> {
            long t = h.getTick();
            boolean ready = level.isPositionEntityTicking(c.getCenter()) && level.isPositionEntityTicking(plant);
            var w = (AbstractAntEntity) level.getEntity(id);
            if (forms.contains(STEP)) {
                if (ready && w != null) forms(h, c, w, plant);
                return;
            }
            if (solo != null || recruitment != null) {
                h.assertTrue(!reloadDamage, "wall damage on first tick after reload");
                h.assertTrue(c.food().getPiecesCut(plant) == 1, "unrelated cut changed");
                if (solo != null && solo.waiting(h, c, home, ready, w)) return;
                if (ready && w != null) {
                    if (solo != null) solo.tick(h, c, w);
                    else recruitment.tick(h, c, w);
                } else h.assertTrue(t < 300, "carrier unavailable ready=" + ready + " body=" + (w != null));
                return;
            }
            h.assertTrue(c.getCount(Caste.WORKER) == 4 && c.food().getPiecesCut(plant) == 1, "cut or headcount changed");
            if (blocked != null) {
                if (ready && w != null) blocked.tick(h, c, (TermiteWorkerEntity) w);
                else h.assertTrue(blocked.ticks == 0, "lost loaded area or worker");
                return;
            }
            if (beds != null && released[0] < 0) {
                if (!ready || w == null && began[0] < 0) return;
                began[0] = t;
                if (!beds.tick(h, c, w)) return;
                released[0] = t;
            }
            if (finder != null) {
                if (ready && w != null) finder.tick(h, c, w, plant);
                return;
            }
            if (raid != null) {
                if (ready && w != null) raid.interrupt(h, c, w);
                return;
            }
            if (breach != null && began[0] < 0) {
                if (!breach.revealed(h, c, id, w)) return;
                began[0] = released[0] = t;
            }
            if (landing && began[0] < 0) {
                if (!ready || w == null || c.away().isFrozen(id)) return;
                BlockPos from = BlockPos.of(Long.parseLong(trip.get(5)));
                h.assertTrue(c.getId().equals(w.getColonyId()) && w.getGrownUpAt() == Long.parseLong(trip.get(4))
                        && w.isCarryingSeed() && c.food().getFood() == 0 && layers(level, c) == 0, "changed cliff carrier");
                SavannaMod.LOGGER.info("[phase2] landed tick={} from={} at={} cargo=true food=0", t, from, w.blockPosition());
                if (grip) {
                    h.assertTrue(w.blockPosition().distManhattan(from) <= 2 && level.noCollision(w),
                            "unsafe restart or unearned movement from wall");
                } else h.assertTrue(w.blockPosition().getY() == from.getY() - 2 && w.blockPosition().distManhattan(from) >= 4,
                        "did not complete the saved descent");
                began[0] = released[0] = t;
            }
            if (began[0] < 0) {
                if (!ready || w == null) return;
                h.assertTrue(w.isNoAi() && c.getId().equals(w.getColonyId()) && w.getGrownUpAt() == Long.parseLong(trip.get(4))
                        && w.blockPosition().asLong() == Long.parseLong(trip.get(5)), "worker changed on disk");
                h.assertTrue(w.isCarryingSeed() != verify && layers(level, c) == (verify ? 1 : 0), "cargo or bed changed");
                began[0] = t;
                SavannaMod.LOGGER.info("[phase2] loaded tick={} worker={} cargo={} food={} layers={} cuts=1 workers=4 away={}",
                        t, id, w.isCarryingSeed(), c.food().getFood(), layers(level,c), c.away().isAway(level));
                if (resume) h.assertTrue(c.away().isAway(level), "lost away clock");
                else h.assertTrue(!c.away().isAway(level), "unexpected initial absence");
                if (cliff) {
                    // Raise the departure point only. Leave the cut plant and nest untouched.
                    for (int dx = -2; dx <= 2; dx++) for (int dz = 2; dz <= 5; dz++)
                        for (int y = 0; y < 2; y++) level.setBlock(plant.offset(dx, y, dz),
                                net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
                    BlockPos top = plant.south(4).above(2);
                    w.teleportTo(top.getX() + 0.5, top.getY(), top.getZ() + 0.5);
                }
                if (retreat) {
                    var defence = c.part(SavannaParts.RAID_DEFENCE).orElseThrow();
                    AbstractAntEntity helper = (AbstractAntEntity) level.getEntity(UUID.fromString(trip.get(6)));
                    h.assertTrue(helper != null && defence.retreatFor(helper.getUUID()) != null
                            && BlockPos.of(Long.parseLong(trip.get(7))).equals(defence.retreatFor(id)), "lost retreat on disk");
                    if (!expire) {
                        helper.setNoAi(false);
                        w.setNoAi(false);
                        released[0] = t;
                    }
                } else if (walking) w.setNoAi(false);
                else if (unload) release(level, home, false);
                else if (!verify && split == null) c.away().setWatcherForTests(c.getCenter().east(100));
            }
            h.assertTrue(c.ledger().store() == 0, "unexpected pending credit at " + t);
            if (expire && released[0] < 0) {
                var defence = c.part(SavannaParts.RAID_DEFENCE).orElseThrow();
                h.assertTrue(w != null && w.isCarryingSeed() && w.blockPosition().asLong() == Long.parseLong(trip.get(5))
                        && defence.seals().isEmpty() && layers(level,c) == 0 && c.food().getFood() == 0, "false completion");
                if (defence.retreatFor(id) != null) return;
                h.assertTrue(t - began[0] > 200 && defence.retreatFor(UUID.fromString(trip.get(6))) == null,
                        "early or partial expiry");
                SavannaMod.LOGGER.info("[raid-trip] expired={} at={} cargo=true seals=0", t, w.blockPosition());
                released[0] = t;
                w.setNoAi(false);
            }
            if (retreat && !expire && !arrived[0]) {
                var defence = c.part(SavannaParts.RAID_DEFENCE).orElseThrow();
                h.assertTrue(w != null && w.isCarryingSeed() && layers(level,c) == 0, "lost grass during retreat");
                if (defence.retreatFor(id) == null) {
                    h.assertTrue(w.blockPosition().asLong() == Long.parseLong(trip.get(7)), "released before clearance");
                    arrived[0] = true;
                    SavannaMod.LOGGER.info("[raid-trip] arrived={} at={} carrying=true", t, w.blockPosition());
                }
            }
            if (verify) {
                h.assertTrue(w != null && !w.isCarryingSeed() && c.food().getFood() == 1 && layers(level,c) == 1, "replayed deposit");
                if (t - began[0] >= 200) {
                    SavannaMod.LOGGER.info("[phase2] stable after restart for 200 ticks");
                    h.succeed();
                }
                return;
            }
            if (released[0] < 0) {
                h.assertTrue(c.food().getFood() == 0 && !c.away().isFoldedIn(id), "early settlement at " + t);
                if (walking && departure[0] == null) {
                    h.assertTrue(w != null && w.isCarryingSeed(), "no active carrier");
                    var saved = w.saveWithoutId(new net.minecraft.nbt.CompoundTag());
                    long[] path = saved.getLongArray("ReturnWalk");
                    if (cling) {
                        if (!w.getSurface().getAxis().isHorizontal() || w.onGround()
                                || w.getY() >= plant.getY() + 1.8 || w.getY() <= plant.getY() + 0.5) return;
                        h.assertTrue(path.length == 0, "floor walk began on wall");
                        SavannaMod.LOGGER.info("[phase2] clinging face={} pos={}", w.getSurface(), w.position());
                    } else if (cliff && (!saved.contains("ReturnFaces") || path.length == 0
                            || BlockPos.of(path[path.length - 1]).getY() > plant.getY())) return;
                    if (!cling && path.length < 4) return;
                    if (detour) {
                        // Change the ground after planning. Keep the obstacle in place through delivery.
                        stop[0] = BlockPos.of(path[2]);
                        barrier[0] = BlockPos.of(path[3]);
                        h.assertTrue(level.getBlockState(barrier[0]).isAir() && stop[0].distManhattan(barrier[0]) == 1
                                && stop[0].distManhattan(w.blockPosition()) == 2, "unexpected approach to barrier");
                        level.setBlock(barrier[0], net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
                        SavannaMod.LOGGER.info("[phase2] barrier={} expected stop={}", barrier[0], stop[0]);
                    }
                    departure[0] = w.blockPosition();
                    SavannaMod.LOGGER.info("[phase2] walking tick={} start={} steps={}", t, departure[0], Math.max(0, path.length - 1));
                    release(level, home, false);
                }
                if (split != null && !split.restored(h, c, w, plant, home)) return;
                if (unload && w == null && !LandReady.at(level, plant) && !LandReady.at(level, c.getCenter())) {
                    if (missing[0] < 0) {
                        missing[0] = t;
                        SavannaMod.LOGGER.info("[phase2] unloaded tick={}", t);
                    }
                    if (away[0] < 0 && c.away().isAway(level) && t - missing[0] >= 1250) {
                        h.assertTrue(c.away().isFrozen(id), "carrier not frozen");
                        away[0] = t;
                        SavannaMod.LOGGER.info("[phase2] frozen through grace tick={} food=0", t);
                        if (cliff) {
                            trip.set(5, Long.toString(departure[0].asLong()));
                            try { snapshot(level, null, cling ? "cling" : "cliff"); } catch (IOException e) { throw new java.io.UncheckedIOException(e); }
                            h.succeed();
                            return;
                        }
                        force(level, home);
                    }
                    return;
                }
                if (unload && (away[0] < 0 || !ready || w == null)) return;
                if (walking) {
                    if (c.away().isFrozen(id)) return;
                    SavannaMod.LOGGER.info("[phase2] resumed tick={} at={} distance={}", t, w.blockPosition(),
                            w.blockPosition().distManhattan(departure[0]));
                    if (detour) h.assertTrue(w.blockPosition().equals(stop[0]) && level.noCollision(w),
                            "worker skipped or entered the obstruction");
                    h.assertTrue(w.blockPosition().distManhattan(departure[0]) >= 2, "no measured step progress after reload");
                }
                h.assertTrue(ready && w != null && w.isCarryingSeed() && layers(level,c) == 0, "lost cargo or early layer");
                if (!unload && split == null) {
                    if (!c.away().isAway(level)) return;
                    if (away[0] < 0) {
                        away[0] = t;
                        SavannaMod.LOGGER.info("[phase2] away tick={} elapsed={} cargo=true food=0 pending=0 layers=0", t, t-began[0]);
                        if (!resume) h.assertTrue(t-began[0] >= 1200, "short grace");
                    }
                    if (t-away[0] < 80) return;
                    if (hide) {
                        hide(h, c, w);
                        return;
                    }
                    if (!resume) {
                        h.assertTrue(c.population().inside(Caste.WORKER) == 3, "did not fold the other workers");
                        try { snapshot(level, w, "away"); } catch (IOException e) { throw new java.io.UncheckedIOException(e); }
                        h.succeed();
                        return;
                    }
                    c.away().setWatcherForTests(c.getCenter().east(70));
                    if (t-away[0] < 140) return;
                    c.away().setWatcherForTests(c.getCenter().east(60));
                }
                released[0] = t;
                SavannaMod.LOGGER.info("[phase2] return tick={} cargo=true food=0", t);
                w.setNoAi(false);
            }
            h.assertTrue(w != null, "carrier disappeared on return");
            if (detour) h.assertTrue(level.getBlockState(barrier[0]).is(net.minecraft.world.level.block.Blocks.STONE)
                    && !w.blockPosition().equals(barrier[0]), "barrier removed or entered");
            if (w.isCarryingSeed()) {
                h.assertTrue(deposited[0] < 0 && c.food().getFood() == 0 && layers(level,c) == 0, "overlapping ownership");
                return;
            }
            h.assertTrue(c.food().getFood() == 1 && layers(level,c) == 1 && !c.away().isComingBack(), "unbalanced deposit");
            if (deposited[0] < 0) {
                deposited[0] = t;
                w.setNoAi(true);
                SavannaMod.LOGGER.info("[phase2] delivered tick={} elapsed={} food=1 layers=1 pending=0", t, t-released[0]);
            }
            if (t-deposited[0] >= 200) {
                if (retreat) {
                    var seals = c.part(SavannaParts.RAID_DEFENCE).orElseThrow().seals();
                    SavannaMod.LOGGER.info("[raid-trip] seals={}", seals);
                    h.assertTrue(expire ? !arrived[0] && seals.isEmpty() : arrived[0] && seals.size() == 1,
                            "wrong retreat or seal outcome");
                }
                try { snapshot(level, w, "deposited"); } catch (IOException e) { throw new java.io.UncheckedIOException(e); }
                h.succeed();
            }
        });
    }
}

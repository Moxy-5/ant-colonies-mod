package com.antcolonies.savanna.sandbox;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;

import com.antcolonies.colony.Caste;
import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.FoodStore;
import com.antcolonies.gametest.TestClock;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.colony.Raid;
import com.antcolonies.savanna.colony.RaidDefence;
import com.antcolonies.savanna.colony.Phase7Trial;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.entity.MatabeleEntity;
import com.antcolonies.savanna.entity.MatabeleLoads;
import com.antcolonies.savanna.entity.TermiteSoldierEntity;
import com.antcolonies.savanna.entity.TermiteWorkerEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Ordinary scout and raid AI; a declared fixture isolates a prey specimen and the two restart cuts in time. */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
@EventBusSubscriber(modid = SavannaMod.MODID)
public final class Phase7RaidReplayTests {
    private static final String STEP = System.getenv("TERMITE_P7_PREY");
    private static final Path NOTE = Path.of("p7-prey-checkpoint.txt");
    private static List<String> record;

    @SubscribeEvent
    public static void restoreTime(ServerStartedEvent event) throws IOException {
        if (!("arrive".equals(STEP) || "again".equals(STEP)) || !(event.getServer() instanceof GameTestServer s)) return;
        if (!s.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().equals(Path.of("world").toAbsolutePath()))
            throw new IllegalStateException("Expected the disposable Phase 7 GameTest world.");
        record = Files.readAllLines(NOTE);
        if (record.size() != 8) throw new IllegalStateException("Wrong Phase 7 checkpoint format.");
        s.getWorldData().overworldData().setGameTime(Long.parseLong(record.get(0)));
    }

    // Only affects disposable GameTest worlds when a seed is explicitly requested.
    @SubscribeEvent
    public static void recoverySeed(net.neoforged.neoforge.event.server.ServerAboutToStartEvent event)
            throws ReflectiveOperationException {
        String seed = System.getenv("TERMITE_RECOVERY_SEED");
        if (seed == null || !(event.getServer() instanceof GameTestServer server)) return;
        var data = server.getWorldData();
        var options = net.minecraft.world.level.storage.PrimaryLevelData.class.getDeclaredField("worldOptions");
        options.setAccessible(true);
        options.set(data, data.worldGenOptions().withSeed(java.util.OptionalLong.of(Long.parseLong(seed))));
    }

    @GameTest(template = "arena", batch = "p7_free_raid", skyAccess = true, timeoutTicks = 165000)
    public static void phase7DefenseFreeRaidObservation(GameTestHelper h) {
        var level = h.getLevel();
        var session = TermiteSandboxSession.get(level);
        var origin = h.absolutePos(new BlockPos(32, 14, 18));
        var scene = session.build(level, origin, TermiteSandboxSession.Kind.DEFENSE);
        var c = session.colony(level);
        var ants = session.matabele(level);
        h.assertTrue(c != null && ants != null, "free scene pair missing");
        String seed = System.getenv("TERMITE_RECOVERY_SEED");
        boolean cycle = seed != null || "1".equals(System.getenv("TERMITE_P71_CYCLE"));
        if (seed != null) {
            h.assertTrue(level.getSeed() == Long.parseLong(seed), "wrong server seed");
            c.reseedDice(level.getSeed());
            ants.reseedDice(level.getSeed());
            SavannaMod.LOGGER.info("[recovery] world={} origin={} termite={} raider={}", level.getSeed(), origin, c.getId(), ants.getId());
        }
        if (cycle) TestClock.movingOver(h, scene.bounds(), 19000);
        else TestClock.still(h, 1.0);
        c.setRainForTests(false);
        ants.setRainForTests(false);
        var sample = cycle ? c.food().traceForageForTests() : c.food().sampleForTests();
        var defense = c.part(SavannaParts.RAID_DEFENCE).orElseThrow();
        long[] opened = {-1, -1};
        long[] sealed = {-1, -1};
        long[] reopened = {-1, -1};
        var previous = new RaidDefence.IncidentState[2];
        long[] torn = {-1, -1};
        long[] restored = {-1, -1};
        long[] lastReceipt = {-1};
        long[] delivered = {-1, -1};
        long[] lastCut = {-1, -1};
        String[] conditions = {"", ""};
        var now = ants.part(SavannaParts.RAIDS).orElseThrow();
        var seen = EnumSet.noneOf(Raid.Stage.class);
        var scoutSeen = new java.util.LinkedHashSet<UUID>();
        // At two server ticks per goal tick, allow three entire searches plus travel in a long observation.
        int observeUntil = seed != null ? 160000 : cycle || "1".equals(System.getenv("TERMITE_P7_LONG_SCOUT")) ? 34000 : 6200;
        if (!cycle) h.runAfterDelay(1600, () -> TestClock.still(h, 7.0)); // same clock change offered by the sandbox, not a raid command
        h.onEachTick(() -> {
            scoutSeen.addAll(now.scouts().scoutsOut());
            var column = now.column();
            if (column != null && seen.add(column.stage()))
                SavannaMod.LOGGER.info("[p7-free] seed={} t={} stage={} leader={} bodies={} spot={}", level.getSeed(),
                        h.getTick(), column.stage(), column.leader(), column.members().size(), column.find().at().subtract(origin));
            if (cycle) {
                long tick = level.getGameTime();
                for (var incident : defense.incidents()) {
                    int side = incident.plug().getX() > origin.getX() ? 0 : 1;
                    // A raider can bite its way out of a sealed branch. Do not join a later
                    // incident to the old seal, even when no worker reopening was observed.
                    if (incident.state() == RaidDefence.IncidentState.OPEN && previous[side] != incident.state()) {
                        opened[side] = tick;
                        delivered[side] = -1;
                        sealed[side] = reopened[side] = torn[side] = restored[side] = -1;
                    }
                    previous[side] = incident.state();
                    if (incident.state() == RaidDefence.IncidentState.SEALED && sealed[side] < 0) sealed[side] = tick;
                    if (incident.state() == RaidDefence.IncidentState.REOPENED && reopened[side] < 0
                            && level.isEmptyBlock(incident.plug())) reopened[side] = tick;
                }
                if (seed != null && h.getTick() % 10 == 0) {
                    for (int side = 0; side < 2; side++) {
                        boolean east = side == 0;
                        var hole = TermiteDefenseScene.hole(origin, east);
                        var plant = TermiteDefenseScene.patch(origin, east, 2);
                        var ways = c.nest().foodWays();
                        var runway = ways.runwayAt(hole);
                        boolean covered = runway != null && ways.isRunwayClosed(level, runway);
                        if (opened[side] >= 0 && !covered) {
                            if (torn[side] < 0) torn[side] = tick;
                            restored[side] = -1;
                        } else if (covered && torn[side] >= 0 && restored[side] < 0) {
                            restored[side] = tick;
                        }
                        if (h.getTick() % 100 != 0) continue;
                        var closed = c.part(SavannaParts.CLOSED_HOLES).orElseThrow();
                        String state = "runway=" + (runway != null) + " covered=" + covered
                                + " plates=" + level.isEmptyBlock(TermiteDefenseScene.cover(origin, east))
                                + "/" + level.isEmptyBlock(TermiteDefenseScene.sheeting(origin, east, 1))
                                + " hole=" + level.getBlockState(hole).getBlock() + " shut=" + c.isHoleKeptShut(level, hole)
                                + " abandoned=" + closed.isLeft(hole) + " avoid=" + c.keepsOff(level, plant)
                                + " alarm=" + c.isAlarmed(level, plant) + " food=" + level.getBlockState(plant).getBlock();
                        if (!state.equals(conditions[side]) || h.getTick() % 6000 == 0) {
                            conditions[side] = state;
                            SavannaMod.LOGGER.info("[recovery] t={} side={} {} danger={} lastCut={} reopened={} workers={}",
                                    tick, side, state, c.danger().dangerAt(level, plant), lastCut[side], reopened[side], c.getCount(Caste.WORKER));
                        }
                    }
                }
                long newest = lastReceipt[0];
                for (var proof : sample.receipts()) {
                    if (proof.tick() <= lastReceipt[0]) continue;
                    newest = proof.tick();
                    int side = proof.cut().plant().getX() > origin.getX() ? 0 : 1;
                    lastCut[side] = Math.max(lastCut[side], proof.cut().tick());
                    if (sealed[side] >= opened[side] && opened[side] >= 0 && reopened[side] > sealed[side]
                            && proof.cut().tick() > reopened[side] && delivered[side] < 0
                            && (seed == null || torn[side] >= opened[side] && restored[side] > torn[side]
                                && proof.cut().tick() > restored[side])) {
                        delivered[side] = proof.tick();
                        SavannaMod.LOGGER.info("[recovery] side={} breach={} seal={} reopened={} torn={} restored={} proof={}",
                                side, opened[side], sealed[side], reopened[side], torn[side], restored[side], proof);
                    }
                    SavannaMod.LOGGER.info("[p71-cycle] side={} opened={} sealed={} reopened={} otherOpen={} "
                                    + "coverAtReceipt={} proof={}", side, opened[side], sealed[side], reopened[side],
                            opened[1 - side], level.getBlockState(TermiteDefenseScene.cover(origin, side == 0)), proof);
                }
                lastReceipt[0] = newest;
            }
            if (seed != null) {
                boolean hit = opened[0] >= 0 || opened[1] >= 0;
                boolean recovered = hit && seen.contains(Raid.Stage.ATTACK);
                for (int side = 0; side < 2; side++) {
                    if (opened[side] >= 0 && (delivered[side] < 0 || lastCut[1-side] <= opened[side])) recovered = false;
                }
                if (h.getTick() < observeUntil && (hit || h.getTick() < 52000) && !recovered) return;
                SavannaMod.LOGGER.info("[recovery] finish seed={} breach={} bothProductive={} east={} west={}",
                        level.getSeed(), hit, recovered, delivered[0], delivered[1]);
                if (hit) h.assertTrue(recovered, "observed breach without a complete two-route recovery by cutoff");
            } else if (h.getTick() < observeUntil) return;
            var receipt = session.preyReceipt();
            SavannaMod.LOGGER.info("[p7-free] seed={} t={} realScouts={} stages={} cuts={} deposits={} physicalReceipt={}",
                    level.getSeed(), h.getTick(), scoutSeen, seen, sample.cuts, sample.deposits, receipt);
            h.assertTrue(!scoutSeen.isEmpty() && sample.cuts > 0 && sample.deposits > 0,
                    "free scene never found a scout and a real trip");
            // A run with an empty hunt is a real, useful observation, not asserted prey or closure.
            session.clearForReset(level);
            h.succeed();
        });
    }

    /** The south wall is 16 blocks from home. Even the shortest planned walk here is 24 blocks. */
    @GameTest(template = "arena", batch = "p7_wall_search", skyAccess = true, timeoutTicks = 3000)
    public static void phase7ScoutSearchesInsideWhenItsDestinationIsBeyondTheWall(GameTestHelper h) {
        var level = h.getLevel();
        var session = TermiteSandboxSession.get(level);
        var origin = h.absolutePos(new BlockPos(32, 14, 18));
        var scene = session.build(level, origin, TermiteSandboxSession.Kind.DEFENSE_EMPTY);
        var ants = session.matabele(level);
        ants.setRainForTests(false);
        TestClock.still(h, 7.0);
        for (var ant : level.getEntitiesOfClass(MatabeleEntity.class, scene.bounds(), MatabeleEntity::hasMajorBody)) {
            ant.scoutMemory().setHeading(Math.PI / 2);
            ant.scoutMemory().setReach(96);
        }
        var scouts = ants.part(SavannaParts.RAIDS).orElseThrow().scouts();
        h.onEachTick(() -> {
            for (var id : scouts.scoutsOut()) {
                if (!(level.getEntity(id) instanceof MatabeleEntity ant)) continue;
                h.assertTrue(scene.bounds().contains(ant.position()), "Scout escaped the plot");
                var goal = ant.scoutGoalForTests();
                if (goal == null || !goal.isSearchingForTests() || goal.searchStepsForTests().size() < 6) continue;
                h.assertTrue(ant.scoutMemory().reach(32) == 96 && ant.scoutMemory().heading() == Math.PI / 2,
                        "The forced outbound direction was lost");
                h.assertTrue(goal.searchStepsForTests().stream().distinct().count() >= 4, "Scout retraced a short loop");
                session.clearForReset(level);
                h.succeed();
                return;
            }
        });
    }

    /** Staged single branch and one known real plant; no load or quantity is supplied by the fixture. */
    @GameTest(template = "arena", batch = "p7_single_physical_recovery", skyAccess = true, timeoutTicks = 4200)
    public static void phase7NewFragmentAfterPhysicalReopen(GameTestHelper h) {
        var level = h.getLevel();
        var origin = h.absolutePos(new BlockPos(32, 14, 18));
        var termiteId = UUID.randomUUID();
        var antId = UUID.randomUUID();
        TermiteDefenseScene.start(level, origin, termiteId, antId, Phase7Trial.Layout.SINGLE_ROUTE);
        var manager = ColonyManager.get(level);
        var colony = manager.getColony(termiteId);
        var ants = manager.getColony(antId);
        h.assertTrue(colony != null && ants != null, "single-branch recovery pair missing");
        colony.setRainForTests(false);
        colony.population().setOnForTests(false);
        ants.setRainForTests(false);
        TestClock.still(h, 12.0); // observe the closure before allowing night recovery
        var bodies = level.getEntitiesOfClass(TermiteWorkerEntity.class, new AABB(origin).inflate(16),
                w -> termiteId.equals(w.getColonyId()) && w.isAlive());
        var inside = colony.nest().getHomeChamber(level).room().getFirst();
        bodies.forEach(w -> {
            w.setNoAi(true);
            w.getNavigator().stop();
            w.moveTo(inside.getX() + 0.5, inside.getY(), inside.getZ() + 0.5, 0, 0);
        });
        h.assertTrue(bodies.stream().noneMatch(TermiteWorkerEntity::isCarryingSeed), "fixture starts with cargo");
        level.getEntitiesOfClass(TermiteSoldierEntity.class, new AABB(origin).inflate(16),
                w -> termiteId.equals(w.getColonyId())).forEach(w -> w.setNoAi(true));
        var attackers = level.getEntitiesOfClass(MatabeleEntity.class, new AABB(ants.getCenter()).inflate(10),
                ant -> antId.equals(ant.getColonyId()) && ant.isAlive());
        attackers.forEach(ant -> ant.setNoAi(true));
        var stimulus = attackers.stream().filter(MatabeleEntity::hasMajorBody).findFirst().orElseThrow();
        var cover = TermiteDefenseScene.cover(origin, true);
        var savedCover = level.getBlockState(cover);
        var readyStand = origin.offset(3, -2, 0);
        var assistant = bodies.stream().filter(w -> !w.secondWorkerForm()).findFirst().orElseThrow();
        assistant.moveTo(readyStand.getX() + 0.5, readyStand.getY(), readyStand.getZ() + 0.5, 0, 0);
        assistant.setOnGround(true); // physically prepared grounded stand, not an arrival credit
        var defence = colony.part(SavannaParts.RAID_DEFENCE).orElseThrow();
        // Controlled boundary stimulus, not a free raid: the outer side plate is opened, and the actual
        // colony breach listener receives that open face and the prepared real foe. The plug is never edited here.
        level.setBlockAndUpdate(cover, Blocks.AIR.defaultBlockState());
        defence.brokenOpen(level, cover, stimulus);
        var plant = TermiteDefenseScene.patch(origin, true, 2);
        h.onEachTick(new Runnable() {
            long sealedAt = -1, openedAt = -1;
            UUID reopener;
            FoodStore.ForageSample sample;
            @Override public void run() {
                var incident = defence.incidents().stream().filter(i -> i.breach().equals(cover)).findFirst().orElse(null);
                if (incident == null && openedAt < 0) {
                    h.fail("designated physical incident disappeared without reopening");
                    return;
                }
                if (openedAt < 0 && incident != null && incident.helper() != null
                        && level.getEntity(incident.helper()) instanceof TermiteWorkerEntity w) {
                    if (incident.state() == RaidDefence.IncidentState.SEALED) reopener = w.getUUID();
                    w.setNoAi(false);
                }
                if (sealedAt < 0 && incident != null && incident.state() == RaidDefence.IncidentState.SEALED) {
                    h.assertTrue(!level.isEmptyBlock(incident.plug()), "expected a real closed block before recovery");
                    sealedAt = level.getGameTime();
                    // Hand-repair the outer observation plate only, representing a prepared covered crop.
                    // The native plug remains untouched, including throughout the quiet wait.
                    level.setBlockAndUpdate(cover, savedCover);
                    colony.nest().waysChanged();
                    TestClock.still(h, 1.0);
                    return;
                }
                if (openedAt < 0 && sealedAt >= 0 && incident != null && incident.state() == RaidDefence.IncidentState.REOPENED) {
                    h.assertTrue(reopener != null && level.getEntity(reopener) instanceof TermiteWorkerEntity w
                            && w.blockPosition().equals(incident.stand()) && level.isEmptyBlock(incident.plug()),
                            "a real worker did not clear its owned plug from the stand");
                    openedAt = level.getGameTime();
                    sample = colony.food().traceForageForTests();
                    colony.foodMap().knowForTests(plant); // address only; the plant, cut and delivery must all be real
                    TestClock.still(h, 7.0); // existing covered-forage schedule now that the passage is open
                    bodies.forEach(w -> w.setNoAi(false));
                    SavannaMod.LOGGER.info("[p7-recovery-fixture] native closure={} reopening={} worker={} stand={} plug={} guidedPlant={}",
                            sealedAt, openedAt, reopener, incident.stand().subtract(origin),
                            incident.plug().subtract(origin), plant.subtract(origin));
                }
                if (sample == null) return;
                var proof = sample.witnessed();
                if (proof == null) {
                    if (h.getTick() % 400 == 0) SavannaMod.LOGGER.info(
                            "[p7-recovery-fixture] wait t={} expectedPlant={} cuts={} deposits={}, foragers={}", h.getTick(),
                            plant.subtract(origin), sample.cuts, sample.deposits,
                            bodies.stream().filter(TermiteWorkerEntity::secondWorkerForm)
                                    .map(w -> w.blockPosition().subtract(origin) + ":" + w.runningGoals()).toList());
                    return;
                }
                h.assertTrue(proof.cut().tick() > openedAt && proof.cut().plant().getX() > origin.getX()
                        && colony.nest().getGardenCells(level).contains(proof.bed())
                        && proof.tick() > proof.cut().tick(), "not a new same-branch cut and physical garden deposit");
                SavannaMod.LOGGER.info("[p7-recovery-fixture] fragment={} worker={} reopenTick={} cutTick={} plant={} cutStand={} "
                                + "commitTick={} bed={} receiptStand={} cuts={} deposits={}",
                        proof.cut().fragment(), proof.cut().worker(), openedAt, proof.cut().tick(),
                        proof.cut().plant().subtract(origin), proof.cut().stand().subtract(origin), proof.tick(),
                        proof.bed().subtract(origin), proof.stand().subtract(origin), sample.cuts, sample.deposits);
                h.succeed();
            }
        });
    }

    /** Continue an already delivered prey checkpoint, without staging another raid or repairing blocks. */
    @GameTest(template = "arena", batch = "p7_recovery_checkpoint", skyAccess = true, timeoutTicks = 125000)
    public static void stressPhase7RecoveryCheckpoint(GameTestHelper h) {
        var level = h.getLevel();
        var session = TermiteSandboxSession.get(level);
        var scene = session.scene();
        var c = session.colony(level);
        var ants = session.matabele(level);
        h.assertTrue("again".equals(STEP) && record != null && c != null && ants != null
                && c.getId().toString().equals(record.get(1)) && ants.getId().toString().equals(record.get(2))
                && session.preyReceipt() != null, "requires an arrived prey checkpoint");
        var origin = scene.origin();
        var chunk = new ChunkPos(origin);
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 3; z++)
            level.setChunkForced(chunk.x + x, chunk.z + z, true);
        boolean east = session.preyReceipt().capture().at().getX() > origin.getX();
        var hole = TermiteDefenseScene.hole(origin, east);
        var plant = TermiteDefenseScene.patch(origin, east, 2);
        TestClock.movingOver(h, scene.bounds(), TermiteDefenseScene.MORNING + 3600);
        c.setRainForTests(false);
        ants.setRainForTests(false);
        boolean ageControl = "1".equals(System.getenv("TERMITE_RECOVERY_AGE_CONTROL"));
        var trace = c.food().traceForageForTests();
        h.onEachTick(new Runnable() {
            String last = "";
            boolean ready;
            @Override public void run() {
                if (!ready) {
                    if (c.getQueen(level) == null || !level.isPositionEntityTicking(hole)) return;
                    ready = true;
                    SavannaMod.LOGGER.info("[follow] t={} east={} initialDanger={} ageControl={}",
                            level.getGameTime(), east, c.danger().dangerAt(level, plant), ageControl);
                    if (ageControl) c.danger().ageForTests(120000);
                }
                if (h.getTick() % 100 != 0) return;
                var ways = c.nest().foodWays();
                var runway = ways.runwayAt(hole);
                String state = "covered=" + (runway != null && ways.isRunwayClosed(level, runway))
                        + " hole=" + level.getBlockState(hole).getBlock() + " shut=" + c.isHoleKeptShut(level, hole)
                        + " avoid=" + c.keepsOff(level, plant) + " alarm=" + c.isAlarmed(level, plant)
                        + " food=" + level.getBlockState(plant).getBlock() + " leaks=" + c.walls().getLeaks(level).size();
                if (!last.equals(state) || h.getTick() % 3000 == 0) {
                    last = state;
                    SavannaMod.LOGGER.info("[follow] t={} {} danger={} workers={} cuts={} deposits={}", level.getGameTime(),
                            state, c.danger().dangerAt(level, plant), c.getCount(Caste.WORKER), trace.cuts, trace.deposits);
                }
                for (var proof : trace.receipts()) {
                    if ((proof.cut().plant().getX() > origin.getX()) != east) continue;
                    SavannaMod.LOGGER.info("[follow] recovered ageControl={} proof={}", ageControl, proof);
                    h.succeed();
                    return;
                }
                if (h.getTick() >= 120000) h.fail("no attacked-side receipt within five days: " + state);
            }
        });
    }

    @GameTest(template = "arena", batch = "p7_prey_replay", skyAccess = true, timeoutTicks = 12000)
    public static void stressPhase7DefensePreyReturnsAcrossRestart(GameTestHelper h) {
        var level = h.getLevel();
        var session = TermiteSandboxSession.get(level);
        if ("outbound".equals(STEP)) {
            var origin = h.absolutePos(new BlockPos(32, 14, 18));
            session.build(level, origin, TermiteSandboxSession.Kind.DEFENSE);
            var c = session.colony(level);
            var ants = session.matabele(level);
            h.assertTrue(c != null && ants != null, "guided pair missing");
            TestClock.still(h, 7.0);
            c.setRainForTests(false);
            ants.setRainForTests(false);
            var raids = ants.part(SavannaParts.RAIDS).orElseThrow();
            // Declare three stationary real feeding bodies at the east bank. Nothing is stung or loaded by setup.
            var targets = level.getEntitiesOfClass(TermiteWorkerEntity.class, new AABB(origin).inflate(16),
                    w -> c.getId().equals(w.getColonyId())).stream().filter(TermiteWorkerEntity::secondWorkerForm).limit(3).toList();
            h.assertTrue(targets.size() == 3, "need three real adult bodies in the staged bank");
            for (int i = 0; i < 3; i++) {
                var w = targets.get(i);
                w.setNoAi(true);
                w.getNavigator().stop();
                var at = TermiteDefenseScene.runwayCell(origin, true, i == 0 ? 1 : 2);
                w.moveTo(at.getX() + (i == 2 ? 0.76 : 0.28), at.getY(), at.getZ() + 0.5, 0, 0);
            }
            // Hold the prepared guard bodies for a contact comparison, never grant a hunt result.
            level.getEntitiesOfClass(TermiteSoldierEntity.class, new AABB(origin).inflate(16),
                    s -> c.getId().equals(s.getColonyId())).forEach(s -> s.setNoAi(true));
            var home = ants.getCenter();
            var target = TermiteDefenseScene.runwayCell(origin, true, 1);
            double heading = Math.atan2(target.getZ() - home.getZ(), target.getX() - home.getX());
            var scouts = ants.population().realMembers(level).stream().filter(m -> m instanceof MatabeleEntity a && a.hasMajorBody())
                    .map(m -> (MatabeleEntity) m).toList();
            scouts.forEach(a -> a.scoutMemory().setHeading(heading));
            h.assertTrue(!scouts.isEmpty(), "no real scout for this guided trial");
            h.runAfterDelay(30, () -> h.assertTrue(raids.scouts().sendNow(level) != null || !raids.scouts().scoutsOut().isEmpty(),
                    "could not send a real scouting errand"));
            var seen = EnumSet.noneOf(Raid.Stage.class);
            Raid[] watched = {null};
            h.onEachTick(() -> {
                var raid = raids.column();
                if (raid == null) {
                    if (h.getTick() % 1200 == 0) SavannaMod.LOGGER.info("[p7-replay] waiting t={} scouts={} finds={} why={} stages={}",
                            h.getTick(), raids.scouts().scoutsOut(), raids.findsCount(), raids.whyNoRaid(), seen);
                    return;
                }
                if (watched[0] != raid) {
                    seen.clear();
                    watched[0] = raid;
                }
                if (seen.add(raid.stage())) SavannaMod.LOGGER.info("[p7-replay] t={} columnStarted={} stage={} leader={} halt={} carried={} rescue={}",
                        h.getTick(), raid.startedAt(), raid.stage(), raid.leader(), raid.haltingPlace().subtract(origin),
                        raid.carried(), raid.rescued());
                if (raid.stage() != Raid.Stage.MARCH_HOME) return;
                var carrier = level.getEntitiesOfClass(MatabeleEntity.class, new AABB(origin).inflate(42),
                        ant -> {
                            var capture = MatabeleLoads.witnessedPrey(ant.getLoad());
                            return ants.getId().equals(ant.getColonyId()) && raid.has(ant.getUUID())
                                    && capture != null && capture.tick() >= raid.startedAt();
                        })
                        .stream().findFirst().orElse(null);
                if (carrier == null) return;
                var trace = MatabeleLoads.witnessedPrey(carrier.getLoad());
                h.assertTrue(trace != null && trace.ant().equals(carrier.getUUID()) && trace.loss() == 1
                        && level.getEntity(trace.prey()) == null && session.preyReceipt() == null
                        && seen.containsAll(EnumSet.of(Raid.Stage.MUSTER, Raid.Stage.MARCH_OUT, Raid.Stage.HALT,
                            Raid.Stage.ATTACK, Raid.Stage.REGROUP, Raid.Stage.MARCH_HOME)), "no genuine scout to loaded march evidence");
                var pile = ants.part(SavannaParts.PREY_PILE).orElseThrow();
                save(h, c, ants, trace, carrier.getUUID(), pile.edibleTermites() + pile.looseTermites(), 0);
            });
            return;
        }

        h.assertTrue(record != null && record.size() == 8 && session.scene() != null,
                "run the exact three fresh processes using TERMITE_P7_PREY");
        var scene = session.scene();
        var c = session.colony(level);
        var ants = session.matabele(level);
        var actor = UUID.fromString(record.get(3));
        var prey = UUID.fromString(record.get(4));
        h.assertTrue(c != null && ants != null && record.get(1).equals(c.getId().toString())
                && record.get(2).equals(ants.getId().toString()), "not the saved paired trial: scene=" + scene
                + "; termites=" + (c == null ? "unavailable" : c.getId()) + "; ants=" + (ants == null ? "unavailable" : ants.getId()));
        c.setRainForTests(false);
        ants.setRainForTests(false);
        int sumBefore = Integer.parseInt(record.get(5));
        long expectedTick = Long.parseLong(record.get(6));
        int workers = Integer.parseInt(record.get(7));
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 3; z++) {
            var chunk = new ChunkPos(scene.origin());
            level.setChunkForced(chunk.x + x, chunk.z + z, true);
        }
        var area = new AABB(scene.origin()).inflate(45);
        TestClock.movingOver(h, area, TermiteDefenseScene.MORNING);
        boolean again = "again".equals(STEP);
        var pile = ants.part(SavannaParts.PREY_PILE).orElseThrow();
        h.onEachTick(new Runnable() {
            long loadedAt = -1;
            FoodStore.ForageSample recovery;
            long recoveryStarted = -1;
            final long[] reopened = {-1, -1};
            final FoodStore.ForageReceipt[] delivered = new FoodStore.ForageReceipt[2];
            boolean morning;
            @Override public void run() {
                if (loadedAt < 0) {
                    if (!(level.getEntity(actor) instanceof MatabeleEntity ant) || c.getQueen(level) == null) return;
                    loadedAt = h.getTick();
                    var carried = MatabeleLoads.witnessedPrey(ant.getLoad());
                    h.assertTrue(level.getEntity(prey) == null && c.getCount(Caste.WORKER) == workers
                            && (again ? carried == null && session.preyReceipt() != null
                                : carried != null && carried.prey().equals(prey) && carried.ant().equals(actor)
                                    && session.preyReceipt() == null && pile.edibleTermites() + pile.looseTermites() == sumBefore),
                            "saved worker loss, ant load, or receipt does not match at the cut");
                    SavannaMod.LOGGER.info("[p7-replay] open stage={} ant={} prey={} t={} bundle={} receipt={} stores={} workers={}",
                            STEP, actor, prey, h.getTick(), MatabeleLoads.termitesHeldBy(ant), session.preyReceipt(),
                            pile.edibleTermites() + pile.looseTermites(), workers);
                    if (again) TestClock.movingOver(h, area, TermiteDefenseScene.NIGHT);
                }
                var receipt = session.preyReceipt();
                if (again && h.getTick() - loadedAt >= 100) {
                    h.assertTrue(receipt != null && receipt.tick() == expectedTick && receipt.capture().prey().equals(prey)
                            && receipt.reconciles() && pile.broughtIn() == 0 && level.getEntity(prey) == null
                            && c.getCount(Caste.WORKER) == workers, "the same receipt reoccurred or prey identity was resurrected/lost");
                    SavannaMod.LOGGER.info("[p7-replay] stable +100, prey={} receiptTick={} freshReceipts={} workers={}",
                            prey, receipt.tick(), pile.broughtIn(), workers);
                    h.succeed();
                } else if (!again && receipt != null) {
                    h.assertTrue(receipt.reconciles() && receipt.capture().prey().equals(prey) && receipt.capture().ant().equals(actor),
                            "a different prey than the checkpoint's arrived first");
                    if (recovery == null) {
                        recovery = c.food().traceForageForTests();
                        recoveryStarted = h.getTick();
                        TestClock.movingOver(h, area, TermiteDefenseScene.NIGHT);
                        // Release the declared stationary feeding targets and guards for an ordinary recovery attempt.
                        level.getEntitiesOfClass(TermiteWorkerEntity.class, area,
                                w -> c.getId().equals(w.getColonyId())).forEach(w -> w.setNoAi(false));
                        level.getEntitiesOfClass(TermiteSoldierEntity.class, area,
                                w -> c.getId().equals(w.getColonyId())).forEach(w -> w.setNoAi(false));
                    }
                    var defense = c.part(SavannaParts.RAID_DEFENCE).orElseThrow();
                    for (var incident : defense.incidents()) {
                        if (incident.state() != RaidDefence.IncidentState.REOPENED || !level.isEmptyBlock(incident.plug())) continue;
                        BlockPos local = incident.plug().subtract(scene.origin());
                        if (local.getZ() == 0 && local.getX() != 0) {
                            int arm = local.getX() > 0 ? 0 : 1;
                            if (reopened[arm] < 0) reopened[arm] = level.getGameTime();
                        }
                    }
                    int attacked = receipt.capture().at().getX() > scene.origin().getX() ? 0 : 1;
                    for (var proof : recovery.receipts()) {
                        int arm = proof.cut().plant().getX() > scene.origin().getX() ? 0 : 1;
                        if (delivered[arm] != null || arm == attacked
                                && (reopened[arm] < 0 || proof.cut().tick() <= reopened[arm])) continue;
                        delivered[arm] = proof;
                        SavannaMod.LOGGER.info("[p7-recovery] arm={} attacked={} reopened={} proof={}",
                                arm, arm == attacked, reopened[arm], proof);
                    }
                    var sameFragment = delivered[attacked];
                    if (!morning && h.getTick() - recoveryStarted >= 2400) {
                        TestClock.movingOver(h, area, TermiteDefenseScene.MORNING);
                        morning = true; // existing covered-forage schedule after a recovery night
                    }
                    if (sameFragment != null && delivered[1 - attacked] != null || h.getTick() - recoveryStarted > 6000) {
                        if (sameFragment != null) {
                            var cut = sameFragment.cut();
                            BlockPos plant = cut.plant().subtract(scene.origin());
                            int cutArm = plant.getX() > 0 ? 0 : 1;
                            boolean reopenedBeforeCut = reopened[cutArm] >= 0 && reopened[cutArm] < cut.tick();
                            SavannaMod.LOGGER.info("[p7-recovery] same fragment={} worker={} cutTick={} plant={} cutStand={} "
                                            + "receiptTick={} bed={} receiptStand={} branchReopenedBeforeCut={} observedReopenTick={} "
                                            + "preyBranch={}", cut.fragment(), cut.worker(), cut.tick(), plant,
                                    cut.stand().subtract(scene.origin()), sameFragment.tick(), sameFragment.bed().subtract(scene.origin()),
                                    sameFragment.stand().subtract(scene.origin()), reopenedBeforeCut, reopened[cutArm],
                                    receipt.capture().at().getX() > scene.origin().getX() ? "east" : "west");
                        }
                        SavannaMod.LOGGER.info("[p7-replay] post-raid sample t={} cuts={} deposits={} sameFragment={} outstandingSeals={}",
                                h.getTick(), recovery.cuts, recovery.deposits,
                                sameFragment == null ? "unverified" : sameFragment.cut().fragment(),
                                c.part(SavannaParts.RAID_DEFENCE).orElseThrow().seals());
                        save(h, c, ants, receipt.capture(), actor, pile.edibleTermites() + pile.looseTermites(), receipt.tick());
                    }
                }
            }
        });
    }

    /** A GameTest shutdown can remove its colonies after success. Copy the verified disposable state first. */
    private static Path snapshot(ServerLevel level) throws IOException {
        var server = level.getServer();
        Path checkpoint = Path.of("checkpoint").toAbsolutePath().normalize();
        Path world = server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
        if (!(server instanceof GameTestServer) || !world.equals(checkpoint.resolveSibling("world")))
            throw new IllegalStateException("Expected a disposable Phase 7 GameTest shard.");
        ColonyManager.get(level).markChanged();
        server.saveEverything(true, true, true);
        Files.createDirectory(checkpoint);
        try (var paths = Files.walk(world)) {
            for (Path src : paths.toList()) {
                if (src.equals(world) || src.getFileName().toString().equals("session.lock") || Files.isSymbolicLink(src)) continue;
                Files.copy(src, checkpoint.resolve(world.relativize(src)));
            }
        }
        return checkpoint;
    }

    private static void save(GameTestHelper h, Colony c, Colony ants, Phase7PreyTrace.Capture trace, UUID actor,
            int stock, long receiptTick) {
        try {
            var level = h.getLevel();
            Path checkpoint = snapshot(level);
            Files.write(checkpoint.resolve(NOTE), List.of(Long.toString(level.getGameTime()), c.getId().toString(), ants.getId().toString(),
                    actor.toString(), trace.prey().toString(), Integer.toString(stock), Long.toString(receiptTick),
                    Integer.toString(c.getCount(Caste.WORKER))));
            SavannaMod.LOGGER.info("[p7-replay] save stage={} t={} prey={} ant={} stock={} receipt={}",
                    STEP, level.getGameTime(), trace.prey(), actor, stock, receiptTick);
            h.succeed();
        } catch (IOException failure) {
            h.fail("Could not write the disposable replay checkpoint: " + failure.getMessage());
        }
    }
}

package com.antcolonies.savanna.gametest;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import com.antcolonies.colony.Brood;
import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.LandReady;
import com.antcolonies.gametest.TestClock;
import com.antcolonies.entity.AntEggEntity;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.MoundSoil;
import com.antcolonies.savanna.colony.Phase7Trial;
import com.antcolonies.savanna.colony.RaidDefence;
import com.antcolonies.savanna.colony.RaidDefence.IncidentState;
import com.antcolonies.savanna.colony.RaidDefence.IncidentView;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.entity.TermiteSoldierEntity;
import com.antcolonies.savanna.entity.TermiteWorkerEntity;
import com.antcolonies.savanna.registry.SavannaEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Fresh-process proof on disposable copies only. Prepared carrier, escort, brood and breach; all physical work runs native. */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
@EventBusSubscriber(modid = SavannaMod.MODID)
public final class Phase7IncidentReplayTests {
    private static final String STAGE = System.getenv("TERMITE_P7_INCIDENT");
    private static final String NOTE = "p7-incident.txt";
    private static final int FIELDS = 18;
    private static List<String> saved;
    private static UUID trackedBrood;

    @SubscribeEvent
    public static void restore(ServerStartedEvent event) throws IOException {
        if (STAGE == null || "interrupt".equals(STAGE) || !(event.getServer() instanceof GameTestServer server)) return;
        if (!List.of("close", "reopen", "verify").contains(STAGE)
                || !server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().equals(Path.of("world").toAbsolutePath()))
            throw new IllegalStateException("Run Phase 7 replay only in a fresh disposable GameTest shard.");
        saved = Files.readAllLines(Path.of(NOTE));
        if (saved.size() != FIELDS) throw new IllegalArgumentException("Incorrect canary checkpoint");
        trackedBrood = id(17);
        server.getWorldData().overworldData().setGameTime(number(1));
        var manager = ColonyManager.get(server.overworld());
        var colony = manager.getColony(id(0));
        if (!Phase7Trial.active(colony)) throw new IllegalStateException("Lost the opted-in incident colony");
        colony.population().setOnForTests(false);
        colony.setRainForTests(false);
        colony.away().setWatcherForTests(colony.getCenter());
    }

    @GameTest(template = "arena", timeoutTicks = 4200, skyAccess = true)
    public static void stressPhase7IncidentRestart(GameTestHelper h) {
        if ("interrupt".equals(STAGE)) { interrupt(h); return; }
        if (saved == null) { h.fail("Set TERMITE_P7_INCIDENT and prepare the previous checkpoint."); return; }
        var level = h.getLevel();
        var colony = ColonyManager.get(level).getColony(id(0));
        var raid = colony.part(SavannaParts.RAID_DEFENCE).orElseThrow();
        boolean close = "close".equals(STAGE);
        boolean reopen = "reopen".equals(STAGE);
        TestClock.movingOver(h, new AABB(colony.getCenter()).inflate(27), close ? 6000 : 18000);
        force(level, colony.getCenter());
        var garden = colony.part(SavannaParts.FUNGUS_GARDEN).orElseThrow();
        int baseHarvest = (int) number(10);
        int[] started = {-1};
        boolean[] cleared = {false};
        h.onEachTick(() -> {
            if (!(level.getEntity(id(2)) instanceof TermiteWorkerEntity carrier)
                    || !(level.getEntity(id(5)) instanceof TermiteWorkerEntity helper)
                    || !(level.getEntity(id(6)) instanceof TermiteSoldierEntity escort)
                    || !(level.getEntity(trackedBrood) instanceof AntEggEntity brood)
                    || colony.getQueen(level) == null) return; // saved members may load on different ticks
            var west = find(raid, pos(8));
            var east = find(raid, pos(7));
            if (started[0] < 0) {
                started[0] = (int) h.getTick();
                SavannaMod.LOGGER.info("[p7-incident-replay] boot clock t={} saved={} expectedOwner={} carrierOwner={} escortOwner={} broodOwner={} brood={} marked={} expected={}",
                        level.getGameTime(), number(1), colony.getId(), carrier.getColonyId(), escort.getColonyId(),
                        brood.getColonyId(), colony.brood().countBrood(level), garden.harvestLayers(), baseHarvest);
                h.assertTrue(colony.getId().equals(carrier.getColonyId()), "carrier identity/owner changed at boot");
                h.assertTrue(colony.getId().equals(escort.getColonyId()), "escort identity/owner changed at boot");
                h.assertTrue(colony.getId().equals(brood.getColonyId()) && colony.brood().countBrood(level) >= 1,
                        "same egg did not restore as colony brood");
                h.assertTrue(garden.harvestLayers() == baseHarvest, "marked layer stock changed at boot");
                h.assertTrue(carrier.blockPosition().equals(pos(11)) && escort.blockPosition().equals(pos(12)),
                        "carrier or escort was moved across the plug on load");
                h.assertTrue(close || reopen ? raw(carrier, colony) : carrier.getCarriedSeed().isEmpty(),
                        "original jaw state changed at boot");
                if (close || reopen) {
                    h.assertTrue(east != null && west != null && east.due() == number(9) && east.lastFoe() == number(13)
                            && west.due() == number(14) && west.lastFoe() == number(15)
                            && east.workers().stream().anyMatch(w -> w.worker().equals(carrier.getUUID()))
                            && level.getBlockState(pos(7)).is(Blocks.BRICKS), "incident keys, clocks or blocked carrier lost");
                }
                if (close) {
                    h.assertTrue(west.state() == IncidentState.OPEN && id(4).equals(west.helper())
                            && level.getEntity(id(4)) == null && level.getBlockState(pos(8)).isAir(),
                            "phase 7 invented the absent helper, lost its saved lease, or moved the plug");
                    helper.setNoAi(false);
                } else if (reopen) {
                    h.assertTrue(west.state() == IncidentState.SEALED && west.soldiersOutside().contains(escort.getUUID())
                            && raid.keepsPhysical(escort.getUUID()) && level.getBlockState(pos(8)).getValue(MoundSoil.AGE) >= 1,
                            "lost the sealed/weathered face or exact living outside escort on boot");
                } else {
                    h.assertTrue(level.getBlockState(pos(8)).isAir() && level.getBlockState(pos(7)).isAir(),
                            "settled passages replayed or closed without a worker");
                }
                SavannaMod.LOGGER.info("[p7-incident-replay] loaded stage={} t={} colony={} worker={} signedJaw={} escort={} brood={} west={} east={}",
                        STAGE, level.getGameTime(), colony.getId(), carrier.getUUID(), raw(carrier, colony), escort.getUUID(),
                        colony.brood().countBrood(level), west, east);
            }
            if (close && west != null && west.state() == IncidentState.SEALED) {
                h.assertTrue(west.soldiersOutside().contains(escort.getUUID()) && helper.blockPosition().equals(west.stand())
                        && raw(carrier, colony) && level.getBlockState(pos(8)).is(colony.profile().nest().plugState().getBlock()),
                        "seal did not come from a replacement at the right stand, or moved the other cargo");
                var rng = RandomSource.create(42);
                for (int i = 0; i < 1000 && level.getBlockState(pos(8)).getValue(MoundSoil.AGE) < 1; i++)
                    MoundSoil.age(level.getBlockState(pos(8)), level, pos(8), rng);
                checkpoint(h, colony, carrier, helper, escort, id(4), east, west);
                return;
            }
            if (reopen && !cleared[0]) {
                if (west != null && west.helper() != null && west.helper().equals(helper.getUUID())) helper.setNoAi(false);
                if (west != null && west.state() == IncidentState.REOPENED) {
                    h.assertTrue(helper.blockPosition().equals(west.stand()) && level.getBlockState(pos(8)).isAir()
                            && raid.keepsPhysical(escort.getUUID()) && raw(carrier, colony), "remote reopen or lost other-side identity");
                    level.setBlockAndUpdate(pos(7), Blocks.AIR.defaultBlockState()); // remove the deliberately staged foreign gate
                    colony.nest().waysChanged();
                    carrier.setNoAi(false);
                    cleared[0] = true;
                    SavannaMod.LOGGER.info("[p7-incident-replay] native reopen t={} stand={} marked carrier released on other arm {}",
                            h.getTick(), west.stand(), carrier.getUUID());
                }
            }
            if (reopen && cleared[0] && !carrier.isCarryingSeed()) {
                h.assertTrue(garden.harvestLayers() == baseHarvest + 1, "carrier vanished or credited without one physical garden deposit");
                checkpoint(h, colony, carrier, helper, escort, id(4), east, west);
                return;
            }
            if ("verify".equals(STAGE) && h.getTick() - started[0] >= 100) {
                h.assertTrue(garden.harvestLayers() == baseHarvest && !carrier.isCarryingSeed()
                        && level.getBlockState(pos(7)).isAir() && level.getBlockState(pos(8)).isAir()
                        && colony.brood().countBrood(level) >= 1, "duplicate or lost load after recovery save");
                SavannaMod.LOGGER.info("[p7-incident-replay] verify stable for 100 ticks real carrier={} stock={} escort={} brood={}",
                        carrier.getUUID(), baseHarvest, escort.getUUID(), colony.brood().countBrood(level));
                h.succeed();
            }
        });
    }

    @GameTest(template = "arena", timeoutTicks = 120, skyAccess = true, batch = "phase7_incident_codec")
    public static void phase7IncidentCodecQuarantinesUnknownRecords(GameTestHelper h) {
        var f = Phase7PhysicalRetreatTests.fixture(h);
        var empty = f.colony().save();
        h.assertTrue(Colony.load(empty).part(SavannaParts.RAID_DEFENCE).orElseThrow().incidents().isEmpty(),
                "an explicit empty incident list must still load normally");
        var route = f.branches().getFirst();
        Phase7PhysicalRetreatTests.worker(h.getLevel(), f.colony(), route.outside(), true, true);
        for (var b : f.branches()) f.open(h, b);
        var known = f.colony().save();
        var restored = Colony.load(known).part(SavannaParts.RAID_DEFENCE).orElseThrow();
        h.assertTrue(restored.incidents().equals(f.raid().incidents()), "exact active keys/timers lost on NBT round trip");
        for (int k = 0; k < 17; k++) {
            var bad = known.copy();
            var rows = bad.getList("raidSeals", Tag.TAG_COMPOUND);
            var row = rows.getCompound(0);
            var state = row.getCompound("phase7");
            switch (k) {
                case 0 -> state.putInt("format", 77);
                case 1 -> state.putLong("route", f.colony().getCenter().east(1000).asLong());
                case 2 -> rows.add(row.copy());
                case 3 -> state.putUUID("owner", UUID.randomUUID());
                case 4 -> bad.remove(Colony.PHASE7_DEFENSE_KEY);
                case 5 -> state.putString("futureVersionMustNotBeLost", "witness");
                case 6 -> bad.remove("raidSeals");
                case 7 -> bad.putString("raidSeals", "not a list");
                case 8 -> state.putLong("helperUntil", Long.MAX_VALUE - 2);
                case 9 -> row.putLong("due", bad.getLong("phase7IncidentClock") + 24000);
                case 10 -> state.putLong("helperRetry", bad.getLong("phase7IncidentClock") + 5000);
                case 11 -> state.getList("workers", Tag.TAG_COMPOUND).getCompound(0)
                        .putLong("nextTry", bad.getLong("phase7IncidentClock") + 5000);
                case 12 -> bad.putLong("phase7IncidentClock", Long.MAX_VALUE / 2);
                case 13 -> row.putLong("lastFoe", bad.getLong("phase7IncidentClock") + 1);
                case 14 -> state.putByte("altered", (byte) 2);
                case 15 -> bad.remove("phase7IncidentClock");
                case 16 -> state.putLong("reopened", bad.getLong("phase7IncidentClock") + 1);
                default -> throw new AssertionError(k);
            }
            assertQuarantined(h, f.colony(), bad, "pending variant " + k);
        }
        SavannaMod.LOGGER.info("[p7-incident-replay] explicit empty and two active keys round-trip; 17 malformed pending records quarantined unchanged");
        h.succeed();
    }

    private static void assertQuarantined(GameTestHelper h, Colony colony, CompoundTag bad, String caseName) {
        var serverTag = new CompoundTag();
        var colonies = new ListTag();
        colonies.add(bad);
        serverTag.put("colonies", colonies);
        var manager = ColonyManager.loadForTests(serverTag);
        var encoded = manager.save(new CompoundTag(), h.getLevel().registryAccess()).getList("colonies", Tag.TAG_COMPOUND);
        h.assertTrue(manager.getColony(colony.getId()) == null && manager.unreadCount() == 1
                && encoded.size() == 1 && encoded.getCompound(0).equals(bad)
                && Arrays.equals(nbtBytes(bad), nbtBytes(encoded.getCompound(0))),
                "unsupported raw record was activated, silently discarded or mutated: " + caseName);
    }

    private static byte[] nbtBytes(CompoundTag tag) {
        try {
            var bytes = new ByteArrayOutputStream();
            NbtIo.write(tag, new DataOutputStream(bytes));
            return bytes.toByteArray();
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    @GameTest(template = "arena", timeoutTicks = 380, skyAccess = true, batch = "phase7_altered_seal")
    public static void phase7IncidentForeignReplacementRemainsBlocked(GameTestHelper h) {
        var f = Phase7PhysicalRetreatTests.fixture(h);
        var level = h.getLevel();
        var a = f.branches().getFirst();
        var helper = Phase7PhysicalRetreatTests.worker(level, f.colony(), a.stand(), false, false);
        f.open(h, a);
        final long[] changedAt = {-1};
        h.onEachTick(() -> {
            var incident = f.incident(h, a);
            if (changedAt[0] < 0) {
                if (incident.state() != IncidentState.SEALED) return;
                // Mutate copies of the actual owned and sealed face, not invented incident records.
                for (int k = 0; k < 4; k++) {
                    var invalid = f.colony().save().copy();
                    var entry = invalid.getList("raidSeals", Tag.TAG_COMPOUND).getCompound(0);
                    var extension = entry.getCompound("phase7");
                    switch (k) {
                        case 0 -> { entry.putBoolean("pending", true); entry.putBoolean("ours", false); extension.putBoolean("altered", true); }
                        case 1 -> extension.putLong("helperRetry", Long.MAX_VALUE / 2);
                        case 2 -> entry.putLong("due", Long.MAX_VALUE / 2);
                        case 3 -> invalid.remove("raidSeals");
                        default -> throw new AssertionError(k);
                    }
                    assertQuarantined(h, f.colony(), invalid, "actual sealed variant " + k);
                }
                level.setBlockAndUpdate(a.plug(), Blocks.BRICKS.defaultBlockState());
                changedAt[0] = h.getTick();
            } else if (h.getTick() - changedAt[0] >= 40) {
                var restored = Colony.load(f.colony().save()).part(SavannaParts.RAID_DEFENCE).orElseThrow();
                h.assertTrue(incident.state() == IncidentState.ALTERED
                        && restored.incidents().getFirst().state() == IncidentState.ALTERED
                        && level.getBlockState(a.plug()).is(Blocks.BRICKS) && incident.helper() == null,
                        "claimed fictitious worker reopening or removed a foreign solid block");
                SavannaMod.LOGGER.info("[p7-incident-replay] foreign replacement at {} preserves ALTERED state in reload, not native reopen",
                        a.plug());
                h.succeed();
            }
        });
    }

    @GameTest(template = "arena", timeoutTicks = 4500, skyAccess = true, batch = "phase7_actual_unload")
    public static void phase7IncidentActualChunkUnload(GameTestHelper h) {
        var level = h.getLevel();
        // Separate from the GameTest structure's own chunk tickets. This test toggles real Minecraft tickets.
        BlockPos origin = h.absolutePos(new BlockPos(524, 12, 524));
        force(level, origin);
        TestClock.movingOver(h, new AABB(origin).inflate(28), 6000);
        h.onEachTick(new Runnable() {
            Phase7PhysicalRetreatTests.Fixture fixture;
            Phase7PhysicalRetreatTests.Branch arm;
            UUID escortId;
            UUID broodCommitment;
            BlockPos escortAt;
            long removedAt = -1;
            long absentAt = -1;
            long restoredAt = -1;
            int soldiers;
            long clock;

            @Override public void run() {
                if (fixture == null) {
                    // Block readiness can precede entity registration in neighboring chunks.
                    ChunkPos center = new ChunkPos(origin);
                    for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
                        var chunk = new ChunkPos(center.x + x, center.z + z);
                        if (!level.areEntitiesLoaded(chunk.toLong())
                                || !level.isPositionEntityTicking(chunk.getWorldPosition())) return;
                    }
                    if (!LandReady.round(level, origin, 12)) return;
                    fixture = Phase7PhysicalRetreatTests.fixture(h, origin);
                    var colony = fixture.colony();
                    colony.away().setWatcherForTests(origin);
                    arm = fixture.branches().getFirst();
                    var worker = Phase7PhysicalRetreatTests.worker(level, colony, arm.stand(), false, false);
                    var escort = SavannaEntities.TERMITE_MINOR_SOLDIER.get().create(level);
                    if (escort == null) throw new IllegalStateException("fixture unavailable");
                    escort.joinColony(colony);
                    escort.setNoAi(true);
                    Phase7PhysicalRetreatTests.place(escort, arm.outside());
                    h.assertTrue(level.addFreshEntity(escort), "escort failed to join");
                    escortId = escort.getUUID();
                    escortAt = escort.blockPosition();
                    soldiers = colony.getCount(TermiteSoldierEntity.Rank.MINOR.caste());
                    var broodBed = colony.nest().getHomeChamber(level).center();
                    var brood = colony.brood().spawnEgg(level, broodBed.getX() + .5, broodBed.getY(), broodBed.getZ() + .5);
                    broodCommitment = UUID.randomUUID();
                    brood.setCommitment(new Brood.Commitment(broodCommitment, Brood.WorkerPath.FEMALE_FIRST));
                    brood.setHatchAt(level.getGameTime() + 24000);
                    fixture.open(h, arm);
                    return;
                }
                var colony = fixture.colony();
                var incident = fixture.incident(h, arm);
                if (removedAt < 0) {
                    if (incident.state() != IncidentState.SEALED) return;
                    h.assertTrue(incident.soldiersOutside().contains(escortId)
                            && level.getEntity(escortId) instanceof TermiteSoldierEntity,
                            "no live outside escort before real unload");
                    escortAt = level.getEntity(escortId).blockPosition();
                    soldiers = colony.getCount(TermiteSoldierEntity.Rank.MINOR.caste());
                    clock = incident.lastFoe();
                    removedAt = level.getGameTime();
                    tickets(level, origin, false);
                    return;
                }
                if (restoredAt < 0) {
                    boolean physicallyAbsent = !LandReady.at(level, escortAt) && !LandReady.at(level, origin)
                            && level.getEntity(escortId) == null;
                    if (physicallyAbsent && absentAt < 0) {
                        absentAt = level.getGameTime();
                        SavannaMod.LOGGER.info("[p7-incident-replay] t={} actual chunk unload proved loaded=false body={} absent",
                                absentAt, escortId);
                    }
                    if (absentAt >= 0 && level.getGameTime() - absentAt >= 1260) {
                        h.assertTrue(physicallyAbsent && fixture.raid().keepsPhysical(escortId, level.getGameTime())
                                && incident.lastFoe() == clock && colony.getCount(TermiteSoldierEntity.Rank.MINOR.caste()) == soldiers,
                                "during actual unload an outside UUID/clock/headcount changed");
                        force(level, origin);
                        restoredAt = level.getGameTime();
                    }
                    return;
                }
                if (!(level.getEntity(escortId) instanceof TermiteSoldierEntity escort) || !LandReady.at(level, origin)
                        || level.getGameTime() - restoredAt < 80) return;
                boolean sameYoung = colony.brood().getEggs(level).stream().anyMatch(e -> e.commitment() != null
                        && broodCommitment.equals(e.commitment().id()))
                        || colony.brood().youngInsideForTests().stream().anyMatch(e -> e.commitment() != null
                        && broodCommitment.equals(e.commitment().id()));
                h.assertTrue(escort.isAlive() && escort.blockPosition().equals(escortAt) && colony.getId().equals(escort.getColonyId()),
                        "real unload displaced escort: saved=" + escortAt + " actual=" + escort.blockPosition()
                                + " owner=" + escort.getColonyId() + " alive=" + escort.isAlive());
                h.assertTrue(incident.state() == IncidentState.SEALED && incident.soldiersOutside().contains(escortId)
                        && incident.lastFoe() == clock, "real unload changed ownership or local clock: " + incident);
                h.assertTrue(colony.getCount(TermiteSoldierEntity.Rank.MINOR.caste()) == soldiers, "soldier count changed");
                h.assertTrue(colony.brood().countBrood(level) >= 1 && sameYoung,
                        "prepared young or its commitment vanished: brood=" + colony.brood().countBrood(level)
                                + " identity=" + broodCommitment + " inside=" + colony.brood().youngInsideForTests());
                SavannaMod.LOGGER.info("[p7-incident-replay] actual reload t={} same outside UUID={} site={} elapsed={} heads={} brood={}",
                        level.getGameTime(), escortId, escortAt, restoredAt - absentAt, soldiers, colony.brood().countBrood(level));
                h.succeed();
            }
        });
    }

    private static void interrupt(GameTestHelper h) {
        var f = Phase7PhysicalRetreatTests.fixture(h);
        TestClock.still(h, 12);
        var level = h.getLevel();
        force(level, f.colony().getCenter());
        f.colony().away().setWatcherForTests(f.colony().getCenter());
        var bed = f.colony().nest().getHomeChamber(level).center();
        var brood = f.colony().brood().spawnEgg(level, bed.getX() + .5, bed.getY(), bed.getZ() + .5);
        brood.setCommitment(new Brood.Commitment(UUID.randomUUID(), Brood.WorkerPath.FEMALE_FIRST));
        brood.setHatchAt(level.getGameTime() + 24000);
        trackedBrood = brood.getUUID();
        var a = f.branches().get(0);
        var b = f.branches().get(1);
        var initial = Phase7PhysicalRetreatTests.worker(level, f.colony(), a.stand(), false, true);
        var helper = Phase7PhysicalRetreatTests.worker(level, f.colony(), a.deeper(), false, true);
        var carrier = Phase7PhysicalRetreatTests.worker(level, f.colony(), b.outside(), true, true);
        var escort = SavannaEntities.TERMITE_MINOR_SOLDIER.get().create(level);
        if (escort == null) throw new IllegalStateException("Escort fixture unavailable");
        escort.joinColony(f.colony());
        escort.setNoAi(true);
        Phase7PhysicalRetreatTests.place(escort, a.outside());
        h.assertTrue(level.addFreshEntity(escort), "escort failed to join");
        level.setBlockAndUpdate(b.plug(), Blocks.BRICKS.defaultBlockState());
        f.open(h, a);
        f.open(h, b);
        h.onEachTick(() -> {
            var west = f.incident(h, a);
            var east = f.incident(h, b);
            if (!initial.getUUID().equals(west.helper())) return;
            h.assertTrue(raw(carrier, f.colony()) && f.raid().keepsPhysical(carrier.getUUID())
                    && f.colony().brood().countBrood(level) >= 1, "missing staged jaw or brood before snapshot");
            initial.discard(); // known absence at save, not credited to any raid as casualty
            checkpoint(h, f.colony(), carrier, helper, escort, initial.getUUID(), east, west);
        });
    }

    private static boolean raw(TermiteWorkerEntity worker, Colony colony) {
        return worker.getCarriedSeed().getCount() == 1
                && ItemStack.isSameItemSameComponents(worker.getCarriedSeed(), colony.food().harvestedPiece());
    }

    private static IncidentView find(RaidDefence raid, BlockPos p) {
        return raid.incidents().stream().filter(v -> v.incident().equals(p)).findFirst().orElse(null);
    }

    private static void force(ServerLevel level, BlockPos at) { tickets(level, at, true); }

    private static void tickets(ServerLevel level, BlockPos at, boolean on) {
        ChunkPos center = new ChunkPos(at);
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++)
            level.setChunkForced(center.x + x, center.z + z, on);
    }

    private static void checkpoint(GameTestHelper h, Colony c, TermiteWorkerEntity worker, TermiteWorkerEntity helper,
            TermiteSoldierEntity escort, UUID original, IncidentView east, IncidentView west) {
        var level = h.getLevel();
        for (var actor : List.of(worker, helper, escort)) { actor.setNoAi(true); actor.getNavigator().stop(); }
        var path = Path.of("checkpoint").toAbsolutePath();
        try {
            TermiteJourneyTests.saveCheckpoint(level, path);
            var harvest = c.part(SavannaParts.FUNGUS_GARDEN).orElseThrow().harvestLayers();
            Files.write(path.resolve(NOTE), List.of(c.getId().toString(), Long.toString(level.getGameTime()),
                    worker.getUUID().toString(), STAGE, original.toString(), helper.getUUID().toString(), escort.getUUID().toString(),
                    Long.toString(east == null ? pos(7).asLong() : east.plug().asLong()), Long.toString(west.plug().asLong()),
                    Long.toString(east == null ? -1 : east.due()), Integer.toString(harvest),
                    Long.toString(worker.blockPosition().asLong()), Long.toString(escort.blockPosition().asLong()),
                    Long.toString(east == null ? -1 : east.lastFoe()), Long.toString(west.due()), Long.toString(west.lastFoe()),
                    Integer.toString(c.brood().countBrood(level)), trackedBrood.toString()));
            SavannaMod.LOGGER.info("[p7-incident-replay] saved stage={} t={} carrier={} signedJaw={} harvest={} west={} east={}", STAGE,
                    level.getGameTime(), worker.getUUID(), raw(worker, c), harvest, west, east);
            h.succeed();
        } catch (IOException e) {
            h.fail(e.toString());
        }
    }

    private static long number(int key) { return Long.parseLong(saved.get(key)); }
    private static UUID id(int key) { return UUID.fromString(saved.get(key)); }
    private static BlockPos pos(int key) { return BlockPos.of(number(key)); }
}

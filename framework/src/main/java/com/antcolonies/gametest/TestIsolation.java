package com.antcolonies.gametest;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.ColonyFrameworkMod;
import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.entity.AbstractAntEntity;
import com.antcolonies.entity.AntCorpseEntity;
import com.antcolonies.entity.AntEggEntity;
import com.antcolonies.entity.AntLarvaEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestTicker;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Keeps the game tests out of each other's way (the test health plan, 2026-10-16). The tests run side by side in one
 * world, and three things leaked from one test into another, so a test could pass alone and fail beside others:
 * <ol>
 * <li><b>Shared dice.</b> Every colony rolled the world's one random stream, so its luck changed with whatever the
 * neighbouring colonies rolled. Now each colony rolls its own ({@link Colony#random}), seeded here from its test's name
 * and its spot in the arena: a test rolls the same colony dice alone or in a crowd. (Each insect still has its own
 * dice, as every Minecraft mob does, so a test is not fully the same every run.)</li>
 * <li><b>Leftover colonies.</b> When a test passes, Minecraft removes only the creatures inside its box (not a forager
 * out searching), and when it fails nothing at all; the colony itself lived on in the colony list, "away", through all
 * the later tests. Now, when a test is done, every colony that was founded in its arena is removed, with every insect,
 * egg, larva and body of it, wherever it is.</li>
 * <li><b>Long trails</b> (2026-10-17): a trunk trail can reach 96 blocks and the arenas are about 45 apart, so each
 * colony's trails stop at its own arena's edge ({@code TrunkTrails.setTestFence}, signed up by the desert's tests).</li>
 * <li><b>Neighbours</b> (2026-10-18): termite galleries reach 50 blocks, so a colony met the next test's colony and walled
 * its galleries off; a colony only meets colonies of its own arena ({@code Neighbours.setTestFence}).</li>
 * <li><b>Ground round the arena</b> (2026-10-22): the test server runs only the chunks under a test's arena, but a
 * colony reaches past it (a termite nest 12 blocks from the arena's edge has gallery arms of 14 to 16 blocks). Where the
 * arena's edge fell near its chunk's edge (the test's random place in the world decides it, about 1 run in 3), the arm
 * ends lay in a chunk Minecraft keeps but does not run, and every worker walking there stood still for the rest of the
 * test. Now the chunks within {@link #GROUND_ROUND} blocks of each running arena run too, by a loading ticket of the
 * test's own, taken away when the test is done. A chunk two neighbouring tests share keeps running until the last of
 * them is done (2026-10-23, {@code docs/BUGS.md} 67: Minecraft folds equal tickets into one, so the first test done
 * stopped the other's shared ground).</li>
 * <li><b>Counting boxes</b> (in the tests themselves): a test that counts "the workers in my box" misses its own
 * foragers out searching past the box's edge and counts a neighbour's. Such checks count the colony's own insects
 * instead ({@link #insectsOf}).</li>
 * </ol>
 */
public final class TestIsolation {
    /** The tests running now, as the test server keeps them ({@code GameTestTicker.testInfos}). */
    @Nullable
    private static Collection<GameTestInfo> running;
    /** Each running test's box, read while it runs (its structure block may be gone once it is done). */
    private static final Map<GameTestInfo, AABB> ARENAS = new HashMap<>();
    /** Each colony and the test in whose arena it was founded. */
    private static final Map<UUID, GameTestInfo> OWNERS = new HashMap<>();
    /** Each species' own fences round a colony in its arena (the split, step S4: signed up by its tests, {@link #addFence}). */
    private static final List<BiConsumer<Colony, AABB>> FENCES = new ArrayList<>();
    /** How far past its arena's edge a test's ground runs (blocks; a colony's food radius is 24, its gallery arms 16). */
    static final int GROUND_ROUND = 32;
    /**
     * The loading ticket for the ground round the arenas, one per chunk. Minecraft keeps equal tickets as one and does not
     * count them, so a chunk two tests share holds a single ticket and {@link #GROUND_HOLDERS} counts its tests.
     */
    private static final TicketType<ChunkPos> GROUND = TicketType.create("antcolonies_test_ground", Comparator.comparingLong(ChunkPos::toLong));
    /** The chunks each running test keeps running. */
    private static final Map<GameTestInfo, List<ChunkPos>> GROUND_HELD = new HashMap<>();
    /** How many running tests hold each ground chunk (its ticket is taken by the first and given back by the last). */
    private static final Map<ChunkPos, Integer> GROUND_HOLDERS = new HashMap<>();
    /** The tests whose time is already written in the log (test revamp R1, {@link #logTimes}). */
    /** GameTestHelper's private field holding its test, found once. */
    private static Field helperTest;
    private static final java.util.Set<GameTestInfo> TIMED = new java.util.HashSet<>();
    /**
     * Each stand-in player and the tests running when it came in: one of them made it. A stand-in player left in the
     * world (a test failing before its own clean-up) makes Minecraft despawn far-off young that are not kept and fills
     * spawning caps for the tests after it (BUGS 227, 268, 311), so it goes once all of those tests are done.
     */
    private static final Map<UUID, List<GameTestInfo>> PLAYERS = new HashMap<>();

    private TestIsolation() {
    }

    /**
     * Where a world position lies from the test's corner: the plain offset, the opposite of {@code helper.absolutePos}
     * ({@code helper.absolutePos(relative(helper, p)) == p}). Use this, never Minecraft's {@code helper.relativePos}: in
     * 1.21.1 that one turns the position 180 degrees about the corner in an unturned test (ours), so it gives the negated
     * offset and anything placed or compared through it lands on the mirror point (BUGS 642).
     */
    public static BlockPos relative(GameTestHelper helper, BlockPos pos) {
        return pos.subtract(helper.absolutePos(BlockPos.ZERO));
    }

    /**
     * Whether two spots lie in the arenas of two different running tests (always false outside the test server): a check
     * that keeps things apart in the world, such as new land's mounds, never counts another test's colony (BUGS 152).
     */
    public static synchronized boolean inDifferentTests(BlockPos a, BlockPos b) {
        if (running == null) {
            return false;
        }
        GameTestInfo ta = testAt(a), tb = testAt(b);
        return ta != null && tb != null && ta != tb;
    }

    /** Called once when the test server starts. */
    @SuppressWarnings("unchecked")
    static void install() {
        try {
            Field field = GameTestTicker.class.getDeclaredField("testInfos");
            field.setAccessible(true);
            running = (Collection<GameTestInfo>) field.get(GameTestTicker.SINGLETON);
        } catch (ReflectiveOperationException e) {
            ColonyFrameworkMod.LOGGER.error("[test-isolation] could not see the running tests: the tests are not kept apart", e);
            return;
        }
        Colony.setTestSeeds(TestIsolation::seedAt);
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) -> tick(event.getServer().overworld()));
    }

    /** The seed of the dice of a colony at this spot: from its test's name and the spot in the test's arena. */
    @Nullable
    private static Long seedAt(BlockPos pos) {
        GameTestInfo test = testAt(pos);
        if (test == null) {
            return null;
        }
        AABB arena = ARENAS.get(test);
        long x = pos.getX() - (long) Math.floor(arena.minX);
        long z = pos.getZ() - (long) Math.floor(arena.minZ);
        return test.getTestName().hashCode() * 1_000_003L + x * 1009L + z;
    }

    /** The running test whose arena holds this spot, or null. */
    @Nullable
    private static GameTestInfo testAt(BlockPos pos) {
        readArenas();
        for (Map.Entry<GameTestInfo, AABB> entry : ARENAS.entrySet()) {
            AABB arena = entry.getValue();
            if (!entry.getKey().isDone() && arena.minX <= pos.getX() && pos.getX() < arena.maxX
                    && arena.minZ <= pos.getZ() && pos.getZ() < arena.maxZ) {
                return entry.getKey();
            }
        }
        return null;
    }

    /**
     * The running tests whose arenas come within so many blocks of this spot, with their arenas' corners, for a log line
     * when something from outside a test's arena seems to reach into it.
     */
    public static synchronized String describeTestsNear(BlockPos pos, int within) {
        readArenas();
        StringBuilder out = new StringBuilder();
        for (Map.Entry<GameTestInfo, AABB> entry : ARENAS.entrySet()) {
            AABB arena = entry.getValue();
            if (arena.inflate(within).contains(pos.getX() + 0.5, arena.minY + 0.5, pos.getZ() + 0.5)) {
                out.append(out.isEmpty() ? "" : "; ").append(entry.getKey().getTestName()).append(" from ")
                        .append((int) arena.minX - pos.getX()).append(", ").append((int) arena.minZ - pos.getZ())
                        .append(entry.getKey().isDone() ? " (done)" : "");
            }
        }
        return out.toString();
    }

    /** Keeps every chunk within {@link #GROUND_ROUND} blocks of this arena running while its test runs. */
    private static void holdGround(ServerLevel level, GameTestInfo test, AABB arena) {
        List<ChunkPos> held = new ArrayList<>();
        int minX = ((int) Math.floor(arena.minX) - GROUND_ROUND) >> 4;
        int maxX = ((int) Math.ceil(arena.maxX) + GROUND_ROUND) >> 4;
        int minZ = ((int) Math.floor(arena.minZ) - GROUND_ROUND) >> 4;
        int maxZ = ((int) Math.ceil(arena.maxZ) + GROUND_ROUND) >> 4;
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                ChunkPos chunk = new ChunkPos(x, z);
                if (GROUND_HOLDERS.merge(chunk, 1, Integer::sum) == 1) {
                    // distance 2 from level 33: ticket level 31, entities run in this very chunk
                    level.getChunkSource().addRegionTicket(GROUND, chunk, 2, chunk);
                }
                held.add(chunk);
            }
        }
        GROUND_HELD.put(test, held);
    }

    private static void letGroundGo(ServerLevel level, GameTestInfo test) {
        List<ChunkPos> held = GROUND_HELD.remove(test);
        if (held != null) {
            for (ChunkPos chunk : held) {
                // (a neighbouring test still running keeps its shared ground running)
                if (GROUND_HOLDERS.merge(chunk, -1, Integer::sum) == 0) {
                    GROUND_HOLDERS.remove(chunk);
                    level.getChunkSource().removeRegionTicket(GROUND, chunk, 2, chunk);
                }
            }
        }
    }

    /** A stand-in player goes once every test running when it came in is done (the test server has no real players). */
    private static void letStandInPlayersGo(ServerLevel level) {
        List<net.minecraft.server.level.ServerPlayer> players = List.copyOf(level.getServer().getPlayerList().getPlayers());
        PLAYERS.keySet().retainAll(players.stream().map(Entity::getUUID).toList());
        for (net.minecraft.server.level.ServerPlayer player : players) {
            List<GameTestInfo> tests = PLAYERS.computeIfAbsent(player.getUUID(),
                    id -> running.stream().filter(test -> !test.isDone()).toList());
            if (tests.stream().allMatch(GameTestInfo::isDone)) {
                PLAYERS.remove(player.getUUID());
                level.getServer().getPlayerList().remove(player);
                ColonyFrameworkMod.LOGGER.info("[test-isolation] a stand-in player left behind was taken out: {}", player.getName().getString());
            }
        }
    }

    private static void readArenas() {
        if (running == null) {
            return;
        }
        for (GameTestInfo test : running) {
            if (!test.isDone() && test.getStructureBlockPos() != null && !ARENAS.containsKey(test)) {
                try {
                    AABB arena = test.getStructureBounds();
                    ARENAS.put(test, arena);
                    holdGround(test.getLevel(), test, arena);
                } catch (IllegalStateException e) {
                    // the structure is not placed yet: next tick
                }
            }
        }
    }

    private static void tick(ServerLevel level) {
        if (running == null) {
            return;
        }
        readArenas(); // (each new test's ground starts running at once)
        ColonyManager manager = ColonyManager.get(level);
        claimColonies(manager);
        // The colonies of tests that are done go, with all of their insects.
        List<UUID> gone = new ArrayList<>();
        OWNERS.forEach((id, test) -> {
            if (test.isDone()) {
                gone.add(id);
            }
        });
        if (!gone.isEmpty()) {
            List<Entity> leftovers = new ArrayList<>();
            for (Entity entity : level.getAllEntities()) {
                UUID colonyId = colonyOf(entity);
                if (colonyId != null && gone.contains(colonyId)) {
                    leftovers.add(entity);
                }
            }
            leftovers.forEach(entity -> entity.remove(Entity.RemovalReason.DISCARDED));
            for (UUID id : gone) {
                manager.removeColony(id);
                OWNERS.remove(id);
            }
        }
        GROUND_HELD.keySet().stream().filter(GameTestInfo::isDone).toList().forEach(test -> letGroundGo(level, test));
        letStandInPlayersGo(level);
        logTimes();
        ARENAS.keySet().removeIf(test -> test.isDone() && !OWNERS.containsValue(test));
        TIMED.retainAll(ARENAS.keySet());
    }

    /** Which test each colony belongs to (a colony can be founded at any moment of its test): the test whose arena held its middle then. */
    private static void claimColonies(ColonyManager manager) {
        for (Colony colony : manager.getColonies()) {
            if (!OWNERS.containsKey(colony.getId())) {
                GameTestInfo test = testAt(colony.getCenter());
                if (test != null) {
                    OWNERS.put(colony.getId(), test);
                    FENCES.forEach(fence -> fence.accept(colony, ARENAS.get(test))); // (e.g. its trails stop at its own arena's edge)
                    colony.neighbours().setTestFence(ARENAS.get(test)); // (another test's colonies are not neighbours)
                }
            }
        }
    }

    /** The helper's own test (its private field, found by its type so a renamed field still works), or null. */
    @Nullable
    private static GameTestInfo testOf(GameTestHelper helper) {
        if (helperTest == null) {
            for (Field field : GameTestHelper.class.getDeclaredFields()) {
                if (field.getType() == GameTestInfo.class) {
                    field.setAccessible(true);
                    helperTest = field;
                }
            }
        }
        try {
            return helperTest == null ? null : (GameTestInfo) helperTest.get(helper);
        } catch (IllegalAccessException e) {
            return null;
        }
    }

    /**
     * Every colony this test made (test revamp R2): the colonies founded in its arena, wherever their middle is now
     * (up a dead mound's chimney, above the arena's box) and wherever their insects are, never one of another test, in
     * the colony list's order. A colony founded this very tick is given its owner on the spot. Outside the test server
     * (no running tests known) it falls back to the colonies whose middle lies in the arena's box.
     */
    public static synchronized List<Colony> coloniesOf(GameTestHelper helper) {
        ColonyManager manager = ColonyManager.get(helper.getLevel());
        GameTestInfo test = running == null ? null : testOf(helper);
        if (test == null) {
            AABB area = helper.getBounds();
            return manager.getColonies().stream().filter(c -> area.contains(net.minecraft.world.phys.Vec3.atCenterOf(c.getCenter()))).toList();
        }
        claimColonies(manager);
        return manager.getColonies().stream().filter(c -> OWNERS.get(c.getId()) == test).toList();
    }

    /** This test's colonies of this species with a living queen (in the colony list's order). */
    public static List<Colony> coloniesOf(GameTestHelper helper, ResourceLocation species) {
        return coloniesOf(helper).stream().filter(c -> c.getSpecies().equals(species) && c.getQueen(helper.getLevel()) != null).toList();
    }

    /** This test's colony of this species with a living queen, or null if there is none yet. */
    @Nullable
    public static Colony colonyOf(GameTestHelper helper, ResourceLocation species) {
        List<Colony> found = coloniesOf(helper, species);
        return found.isEmpty() ? null : found.get(0);
    }

    /** The colony of the queen with this id (a queen the test spawned), or null if she founded none yet. */
    @Nullable
    public static Colony colonyOfQueen(ServerLevel level, @Nullable UUID queenId) {
        if (queenId == null) {
            return null;
        }
        return ColonyManager.get(level).getColonies().stream().filter(c -> queenId.equals(c.getQueenId())).findFirst().orElse(null);
    }

    /**
     * Each test's own time, once, when it is done (test revamp R1): a line {@code [test-time] <name> passed|failed <ms> ms}
     * that {@code tools/run_game_tests.sh} reads to list the slowest tests (the game's own log only says when each batch
     * starts). Only tests whose arena was seen running are timed (every test with a structure, so all of ours).
     */
    private static void logTimes() {
        for (GameTestInfo test : ARENAS.keySet()) {
            if (test.isDone() && TIMED.add(test)) {
                ColonyFrameworkMod.LOGGER.info("[test-time] {} {} {} ms", test.getTestName(), test.hasSucceeded() ? "passed" : "failed",
                        test.getRunTime());
            }
        }
    }

    /** The colony an insect, egg, larva or body belongs to, or null. */
    @Nullable
    private static UUID colonyOf(Entity entity) {
        return ColonyManager.colonyOf(entity);
    }

    /**
     * This test's own insects of this kind (test revamp R2, in place of every insect in the arena's box): every insect,
     * egg, larva or body of one of the test's colonies wherever it is (a forager out past the edge counts), plus those of
     * no colony yet (or of a colony no test owns) inside the arena's box; never one of another test's colonies, even
     * inside this box (the leak of BUGS 32).
     */
    public static <T extends Entity> List<T> insectsOf(GameTestHelper helper, Class<T> kind) {
        return insectsOf(helper, 0, kind, entity -> true);
    }

    /** {@link #insectsOf(GameTestHelper, Class)}, only those that pass the check. */
    public static <T extends Entity> List<T> insectsOf(GameTestHelper helper, Class<T> kind, java.util.function.Predicate<? super T> check) {
        return insectsOf(helper, 0, kind, check);
    }

    /** {@link #insectsOf(GameTestHelper, Class)} with the box for insects of no colony widened by so many blocks. */
    public static <T extends Entity> List<T> insectsOf(GameTestHelper helper, double widen, Class<T> kind) {
        return insectsOf(helper, widen, kind, entity -> true);
    }

    /** {@link #insectsOf(GameTestHelper, Class)} with the box widened, only those that pass the check. */
    public static synchronized <T extends Entity> List<T> insectsOf(GameTestHelper helper, double widen, Class<T> kind,
            java.util.function.Predicate<? super T> check) {
        AABB box = helper.getBounds().inflate(widen);
        GameTestInfo test = running == null ? null : testOf(helper);
        if (test != null) {
            claimColonies(ColonyManager.get(helper.getLevel()));
        }
        List<T> found = new ArrayList<>();
        for (Entity entity : helper.getLevel().getAllEntities()) {
            if (!kind.isInstance(entity)) {
                continue;
            }
            UUID colonyId = colonyOf(entity);
            GameTestInfo owner = colonyId == null ? null : OWNERS.get(colonyId);
            boolean ours = test != null && owner == test;
            boolean inBoxAndFree = (owner == null || test == null) && box.intersects(entity.getBoundingBox());
            if ((ours || inBoxAndFree) && check.test(kind.cast(entity))) {
                found.add(kind.cast(entity));
            }
        }
        return found;
    }

    /**
     * Every insect of this kind that belongs to the colony, wherever it is in the world (a forager out searching can be
     * past the edge of its test's box, and a neighbour's forager inside it).
     */
    public static <T extends AbstractAntEntity> List<T> insectsOf(ServerLevel level, Colony colony, Class<T> kind) {
        List<T> found = new ArrayList<>();
        for (Entity entity : level.getAllEntities()) {
            if (kind.isInstance(entity) && colony.getId().equals(((AbstractAntEntity) entity).getColonyId())) {
                found.add(kind.cast(entity));
            }
        }
        return found;
    }
}

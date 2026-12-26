package com.antcolonies.savanna.driver.life;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicIntegerArray;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.colony.Caste;
import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.LandReady;
import com.antcolonies.gametest.TestIsolation;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.SavannaSpecies;
import com.antcolonies.savanna.driver.nest.DriverPlan;
import com.antcolonies.savanna.driver.nest.DriverSite;
import com.antcolonies.savanna.worldgen.BigSavanna;
import com.antcolonies.savanna.worldgen.MoundPlaces;
import com.antcolonies.savanna.worldgen.TermiteMoundStructure;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Driver ant colonies that new land has by itself (docs/plans/driver-ants-behaviour.md, step 6). A living tree of new land past its young years rolls one by a dice from
 * its foot; the place waits in this saved book till the land round it is made, and then a colony that has lived there for long is put in: the nest cut
 * under the tree, the heap, the queen in her room. Its ants are numbers till a player is near (the shared colony code), so a far colony costs next to nothing.
 *
 * <p>None where a termite mound belongs, made yet or not: the mounds keep {@code NewLandMounds.KEEP_APART} blocks from any colony, so a nest there would take
 * a mound away. Every number is my pick.
 */
public final class WildDriverNests extends SavedData {
    private static final String DATA_NAME = SavannaMod.MODID + "_wild_driver_nests";
    /** One tree in so many is tried, and two nests are at least this far apart (blocks): a raid goes up to 64 out. */
    static final int ONE_IN = 2, APART = 200;
    /** So many ants live there. */
    static final int FEWEST = 40, MOST = 150;
    /** The book is looked through every so many ticks; the land must be made this far round the tree (blocks): the look for a trunk and the nest's own reach. */
    private static final int EVERY = 10, LAND = DriverSite.REACH + 16;
    private static final long DICE = 0x71D67FFFEDA60000L;

    /** What became of the trees that rolled one (for the log, when the world is closed). */
    private enum Count { ROLLED, SMALL_SAVANNA, NEAR_ANOTHER, MOUND, NO_ROOM, MADE }

    private static final AtomicIntegerArray COUNTS = new AtomicIntegerArray(Count.values().length);

    /** Places from the threads that make land. Kept with their own world, as {@code NewLandMounds} does. */
    private static final ConcurrentLinkedQueue<Laid> LAID = new ConcurrentLinkedQueue<>();

    private record Laid(ServerLevel level, BlockPos foot) {
    }

    private final List<BlockPos> waiting = new ArrayList<>();

    public static WildDriverNests get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(WildDriverNests::new, WildDriverNests::load, null), DATA_NAME);
    }

    /** A living tree of new land stands here (any thread; once for each tree). */
    public static void treeLaid(ServerLevel level, BlockPos foot) {
        if (RandomSource.create(foot.asLong() ^ DICE).nextInt(ONE_IN) == 0) {
            lay(level, foot);
        }
    }

    /** A colony is to come under the tree here. */
    static void lay(ServerLevel level, BlockPos foot) {
        LAID.add(new Laid(level, foot.immutable()));
    }

    private static boolean takeLaid(ServerLevel level) {
        boolean any = false;
        for (Laid laid : LAID) {
            if (laid.level() == level && LAID.remove(laid)) {
                get(level).waiting.add(laid.foot());
                get(level).setDirty();
                any = true;
            }
        }
        return any;
    }

    public static void tick(ServerLevel level) {
        if (level.getGameTime() % EVERY != 7) {
            return;
        }
        takeLaid(level);
        WildDriverNests book = get(level);
        for (int i = 0; i < book.waiting.size(); i++) {
            BlockPos foot = book.waiting.get(i);
            if (LandReady.round(level, foot, LAND)) {
                book.waiting.remove(i);
                book.setDirty();
                settle(level, foot);
                return; // (one a look)
            }
        }
    }

    /** The colony under the tree here, if it may be there and fits. */
    @Nullable
    private static Colony settle(ServerLevel level, BlockPos foot) {
        long started = System.nanoTime();
        count(Count.ROLLED);
        if (!BigSavanna.livesInLand(level, foot)) {
            count(Count.SMALL_SAVANNA);
            return null;
        }
        if (ColonyManager.get(level).getColonies().stream().anyMatch(other -> !TestIsolation.inDifferentTests(other.getCenter(), foot)
                && flat(other.getCenter(), foot) < (other.getSpecies().equals(SavannaSpecies.DORYLUS) ? APART : DriverSite.APART))) {
            count(Count.NEAR_ANOTHER);
            return null;
        }
        long seed = foot.asLong() * 0x9E3779B97F4A7C15L ^ level.getSeed();
        DriverSite.Found found = DriverSite.near(level, foot, seed);
        DriverPlan plan = found.plan();
        if (plan == null) {
            count(Count.NO_ROOM);
            SavannaMod.LOGGER.debug("[driver ants] new land: no nest at the tree at {}: {}", foot.toShortString(), found.why());
            return null;
        }
        // (from the tree, and from where the queen waits: that is the colony's middle, which the mounds measure from)
        if (moundBelongsNear(level, plan.ground()) || moundBelongsNear(level, plan.waitPlace())) {
            count(Count.MOUND);
            return null;
        }
        int ants = Mth.nextInt(RandomSource.create(seed), FEWEST, MOST);
        Colony colony = DriverColonies.make(level, plan.queenPlace(), plan, ants, 0, true);
        if (colony != null) {
            count(Count.MADE);
            SavannaMod.LOGGER.info("[driver ants] new land: a colony of {} under the tree at {} in {}, put in within {} ms", colony.getCount(Caste.WORKER), plan.ground().toShortString(),
                    level.getBiome(plan.ground()).unwrapKey().map(key -> key.location().getPath()).orElse("?"),
                    (System.nanoTime() - started) / 1_000_000L);
        }
        return colony;
    }

    /** Whether new land has a termite mound, living or dead, this near: by the mounds' own pattern, so also one whose land is not made yet. */
    private static boolean moundBelongsNear(ServerLevel level, BlockPos nest) {
        if (!(level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(MoundPlaces.STRUCTURE) instanceof TermiteMoundStructure mounds)) {
            return false;
        }
        MoundPlaces.Land land = MoundPlaces.Land.of(level, mounds.biomes());
        MoundPlaces.Numbers numbers = mounds.numbers().places();
        return MoundPlaces.near(land.seed(), nest.getX(), nest.getZ(), DriverSite.APART, numbers).stream().anyMatch(place -> MoundPlaces.holds(land, place, numbers) != null);
    }

    private static double flat(BlockPos a, BlockPos b) {
        return Math.hypot(a.getX() - b.getX(), a.getZ() - b.getZ());
    }

    private static void count(Count what) {
        COUNTS.incrementAndGet(what.ordinal());
    }

    /** A world closes, after its last save: what was laid since the last look goes into the book, or it would be lost. */
    public static void closing(ServerLevel level) {
        if (takeLaid(level)) {
            level.getDataStorage().save();
        }
    }

    /** The server has stopped: nothing is kept for the next world. */
    public static void forgetAll() {
        LAID.clear();
        StringBuilder said = new StringBuilder();
        int any = 0;
        for (Count what : Count.values()) {
            int n = COUNTS.getAndSet(what.ordinal(), 0);
            any += n;
            said.append(' ').append(what.name().toLowerCase(java.util.Locale.ROOT)).append(' ').append(n);
        }
        if (any > 0) {
            SavannaMod.LOGGER.info("[driver ants] nests of new land:{}", said);
        }
    }

    boolean waitsFor(BlockPos foot) {
        return waiting.contains(foot);
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putLongArray("waiting", waiting.stream().mapToLong(BlockPos::asLong).toArray());
        return tag;
    }

    static WildDriverNests load(CompoundTag tag, HolderLookup.Provider registries) {
        WildDriverNests book = new WildDriverNests();
        for (long at : tag.getLongArray("waiting")) {
            book.waiting.add(BlockPos.of(at));
        }
        return book;
    }
}

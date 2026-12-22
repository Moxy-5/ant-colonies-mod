package com.antcolonies.colony;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.block.EatenInStages;
import com.antcolonies.block.FacedWall;
import com.antcolonies.block.FoodCast;
import com.antcolonies.block.SeedPileBlock;
import com.antcolonies.entity.AbstractAntEntity;
import com.antcolonies.registry.ModTags;
import com.antcolonies.species.SpeciesProfile;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

/**
 * The colony's raw food: what the workers fetch from the ground and cut off plants around the nest, kept as heaps in
 * the food store, and taken from there to be milled or eaten. What the food is comes from the species profile
 * ({@code colony.profile().food()}): seeds and grass tufts for the harvester ant (a seed store), dead plant material
 * for termites (forage). Counts how many pieces (and rich seeds) are stored. The methods and fields still say "seed"
 * and "grass", the harvester ant's food: read them as "a piece of food" and "a plant".
 */
public class FoodStore {
    // How far the workers look for food, what they gather and what one plant gives come from the species profile:
    // colony.profile().food().

    /** An ant that went for a seed keeps the others away from it this long (in ticks). */
    private static final int SEED_CLAIM_TICKS = 600;
    /** How long a place in the food store is kept for a seed on its way in (2 minutes, my pick; a long trip home fits). */
    private static final int STORE_PLACE_TICKS = 2400;
    /** A plant only one ant at a time cuts at is left alone this long after a cut (in ticks), so the ants don't all crowd one tuft. */
    private static final int GRASS_REST_TICKS = 200;
    /** The plants around the nest are looked up again after this many ticks (a scan of the whole area). */
    private static final int GRASS_SCAN_TICKS = 100;
    /** How far above or below the nest rich food (a fallen tree, a hay bale) is still seen (other plants: 4 up, 1 down). */
    private static final int RICH_HEIGHT = 24;

    private final Colony colony;

    /** Opt-in counters for one isolated colony, independent of food eaten or garden ageing. */
    public static final class ForageSample {
        public int selections, failures, cuts, deposits, scoutMisses, scoutSkips;
        public int arrivals, handoffs, processed;
        @Nullable private Map<UUID, ForageCut> tracing;
        @Nullable private ForageReceipt witnessed;

        /** The first same-worker receipt for a fragment cut after tracing started. */
        public @Nullable ForageReceipt witnessed() { return witnessed; }
    }

    public record ForageCut(UUID fragment, UUID worker, long tick, BlockPos plant, BlockPos stand) {}
    public record ForageReceipt(ForageCut cut, long tick, BlockPos bed, BlockPos stand) {}

    private static final int MAX_TRACED_CUTS = 16;
    private static final String TRACE_FRAGMENT = "antcolonies:trace_fragment";

    @Nullable
    private ForageSample sample;

    public ForageSample sampleForTests() {
        return sample = new ForageSample();
    }
    /** Optional bounded provenance for one server-side fixture only, never enabled by normal gameplay. */
    public ForageSample traceForageForTests() {
        var traced = sampleForTests();
        traced.tracing = new java.util.LinkedHashMap<>();
        return traced;
    }

    /** Optional species processing experiment. Neither reaching a bed nor offering cargo changes food. */
    public interface Processing {
        boolean active();
        boolean processing();
        boolean processor(AbstractAntEntity worker, boolean youngOnly);
        void layerChanged(BlockPos at, BlockState before, BlockState after, boolean cut);

        // Opt-in species transaction for an actual first layer. Default paths keep all old food behavior.
        default boolean needsPhysicalFirstLayer(ServerLevel level) { return false; }
        default @Nullable ForagingSky privateForagingSky(ServerLevel level) { return null; }
        default boolean witnessedFirstCut(ServerLevel level, BlockPos plant, AbstractAntEntity cutter, UUID fragment) { return false; }
        default void transferFirstCut(ServerLevel level, UUID fragment, UUID from, UUID to) {}
        default boolean positivelyInvalidFirstCut(ServerLevel level, @Nullable UUID fragment, AbstractAntEntity holder) { return false; }
        default boolean consumedFirstCut(ServerLevel level, UUID fragment) { return false; }
        default @Nullable FirstLayer beginFirstLayer(ServerLevel level, BlockPos bed, AbstractAntEntity packer,
                                                     UUID fragment, long chewedFor) { return null; }
    }

    public record ForagingSky(long dayTime, boolean raining) {}

    @FunctionalInterface
    public interface FirstLayer {
        boolean physicallyCreated(BlockState before, BlockState after);
    }

    @Nullable ForagingSky privateForagingSky(Level level) {
        var hook = processor();
        return hook != null && level instanceof ServerLevel server ? hook.privateForagingSky(server) : null;
    }

    public boolean needsPhysicalFirstLayer(Level level) {
        var hook = processor();
        return hook != null && level instanceof ServerLevel server && hook.needsPhysicalFirstLayer(server);
    }

    public static final ColonyHooks.Kind<Processing> PROCESSING = ColonyHooks.Kind.of("food_processing");

    @Nullable
    public Processing processor() {
        if (colony.version() != 1) return null;
        var hook = colony.hooks().first(PROCESSING);
        return hook != null && hook.active() ? hook : null;
    }

    // A short-lived invitation, never an owner or a saved reservation. The load stays on its carrier.
    public record Offer(UUID owner, BlockPos bed, long until) {}
    @Nullable private Offer waiting;

    public void offer(AbstractAntEntity carrier, BlockPos bed) {
        long now = carrier.level().getGameTime();
        if (waiting == null || waiting.until() < now || waiting.owner().equals(carrier.getUUID()))
            waiting = new Offer(carrier.getUUID(), bed.immutable(), now + 10);
    }

    public void withdrawOffer(UUID owner) {
        if (waiting != null && waiting.owner().equals(owner)) waiting = null;
    }

    @Nullable
    public Offer waiting(ServerLevel level) {
        if (waiting != null && waiting.until() < level.getGameTime()) waiting = null;
        return waiting;
    }

    public void arrived() {
        if (sample != null) sample.arrivals++;
    }

    /** Only two present workers at the same bed can trade a load. Recheck both on the level thread. */
    public boolean receive(ServerLevel level, AbstractAntEntity processor, Offer offer) {
        var live = waiting(level);
        if (live == null || !live.owner().equals(offer.owner()) || !live.bed().equals(offer.bed())
                || !(level.getEntity(offer.owner()) instanceof AbstractAntEntity carrier)
                || !carrier.isAlive() || !carrier.isCarryingSeed() || processor.hasFullMandibles()
                || !colony.getId().equals(carrier.getColonyId()) || !colony.getId().equals(processor.getColonyId())
                || carrier.distanceToSqr(processor) > 1.5 * 1.5 || !processor.hasLineOfSight(carrier)) return false;
        var load = carrier.getCarriedSeed();
        carrier.setCarriedSeed(ItemStack.EMPTY);
        processor.setCarriedSeed(load);
        var phase = processor();
        UUID fragment = eligibleFirstFragment(load);
        if (phase != null && fragment != null) phase.transferFirstCut(level, fragment, carrier.getUUID(), processor.getUUID());
        releaseStorePlace(carrier.getUUID());
        claimStorePlace(level, processor.getUUID());
        waiting = null;
        if (sample != null) sample.handoffs++;
        return true;
    }

    private final BlockPos center;

    /** Plants that rest after a cut: position -> game time until which nobody cuts at them. Not saved. */
    private final Claims<BlockPos> busyGrass = new Claims<>();
    @Nullable
    private FailedApproaches failedApproaches;
    /** Ants on their way to a plant or cutting at it: ant -> the plant and the game time when the claim runs out. Not saved. */
    private final Map<UUID, PlantClaim> plantClaims = new HashMap<>();
    /** The food plants found at the last scan, and when the next scan is due. Not saved. */
    private final List<BlockPos> grassTufts = new ArrayList<>();
    private long grassScanTime;
    /** How many pieces have been cut off each plant so far (only plants that were cut at least once). Saved. */
    private final Map<BlockPos, Integer> grassClips = new HashMap<>();
    /** Whether the store has ever held a piece (a young termite colony's workers only get hungry once it has). Saved. */
    private boolean hadFood;
    /** How many more layers the store's heaps could take the last second the nest was loaded (see {@link #watchRoom}). Saved. */
    private int seenRoom;
    /** Tests only: pretend the store has this much room (null: as seen). Not saved. */
    @org.jetbrains.annotations.Nullable
    private Integer roomForTests;

    private record PlantClaim(BlockPos plant, long until) {
    }

    /** How much food the colony has stored (one per piece in the food store). Saved. */
    private int food;
    /** How many of the seeds in the food store are rich ones (never more than {@link #food}). Saved. */
    private int richSeeds;
    /** How many seeds the workers have eaten in all. Saved. */
    private int seedsEaten;
    /** Seeds an ant is on its way to: item entity id -> game time when the claim runs out. Not saved. */
    private final Claims<Integer> claimedSeeds = new Claims<>();
    /**
     * Ants on their way in with a seed for the food store, each holding a place there (so two foragers never count on
     * the same last place, {@code docs/BUGS.md} 44). Not saved.
     */
    private final Claims<UUID> storeBound = new Claims<>();

    FoodStore(Colony colony) {
        this.colony = colony;
        this.center = colony.getCenter();
    }

    public int getFood() {
        return food;
    }

    public int getRichSeeds() {
        return Math.min(richSeeds, food);
    }

    public int getSeedsEaten() {
        return seedsEaten;
    }

    /** Seeds an ant carried but found no place for and dropped (not saved; for the tests, {@code docs/BUGS.md} 44). */
    private int seedsDropped;

    public void seedDropped() {
        seedsDropped++;
    }

    /** Whether the store has ever held a piece of food (for a termite colony: its first comb). */
    public boolean hasHadFood() {
        return hadFood || food > 0;
    }

    /** Pieces in the store were used up where they lie (the fungus garden's comb turned into nodules): the count goes down. */
    public void used(int pieces) {
        food = Math.max(0, food - pieces);
        richSeeds = Math.min(richSeeds, food);
    }

    /** A spot on the floor of the food store that can take one more seed (one of {@link #foodSpots}, at random), or null if the store is not ready or full. */
    @Nullable
    public BlockPos pickFoodSpot(Level level, RandomSource random) {
        List<BlockPos> spots = foodSpots(level, random);
        return spots.isEmpty() ? null : spots.get(random.nextInt(spots.size()));
    }

    /**
     * The spots on the floor of the food store that can take one more seed, empty if the store is not ready or full.
     * Most of the time they are the heaps that already exist (so the heaps grow, not a thin layer everywhere).
     */
    public List<BlockPos> foodSpots(Level level, RandomSource random) {
        List<BlockPos> growing = new ArrayList<>();
        List<BlockPos> empty = new ArrayList<>();
        Set<BlockPos> young = colony.brood().getBroodCells(level); // eggs and larvae may lie in the seed store where it is the queen's home (no nursery)
        SeedPileBlock pile = food().pileBlock();
        for (BlockPos pos : colony.nest().getFoodStoreCells(level)) {
            BlockState state = level.getBlockState(pos);
            if (state.isAir()) {
                if (!young.contains(pos) && holds(level, pos, pile)) {
                    empty.add(pos);
                }
            } else if (state.is(pile) && state.getValue(SeedPileBlock.LAYERS) < pile.maxLayers() && !young.contains(pos) && holds(level, pos, pile)) {
                growing.add(pos); // (never under an egg or a nymph lying on a fungus comb)
            }
        }
        // A heap that ages (fungus comb) is always built onto one with room first (the fungus only grows where the comb is thick enough).
        boolean growFirst = pile.ages() || random.nextFloat() < 0.75F;
        return !growing.isEmpty() && (empty.isEmpty() || growFirst) ? growing : empty;
    }

    /** Return choices for physical Phase 6 carriers. Ownership/counting uses structural cells separately. */
    public List<BlockPos> phase6FoodTargets(Level level, boolean preferCorners, AbstractAntEntity carrier) {
        Set<BlockPos> eligible = preferCorners ? colony.nest().phase6PreferredBeds(level) : colony.nest().phase6ReachableFloor(level);
        Set<BlockPos> young = colony.brood().getBroodCells(level);
        List<BlockPos> choices = new ArrayList<>();
        SeedPileBlock pile = food().pileBlock();
        for (BlockPos spot : colony.nest().phase6StructuralGardenCells(level)) {
            if (eligible.contains(spot) && !young.contains(spot) && phase6CanReceive(level, spot, carrier, pile)) {
                choices.add(spot);
            }
        }
        return choices;
    }

    public boolean phase6CanReceive(Level level, BlockPos spot, AbstractAntEntity carrier) {
        return colony.nest().phase6RouteStillClear(level, spot)
                && phase6CanReceive(level, spot, carrier, food().pileBlock());
    }

    private static boolean phase6CanReceive(Level level, BlockPos spot, AbstractAntEntity carrier, SeedPileBlock pile) {
        if (!LandReady.at(level, spot) || !holds(level, spot, pile)) return false;
        BlockState state = level.getBlockState(spot);
        return (state.isAir() || state.is(pile) && state.getValue(SeedPileBlock.LAYERS) < pile.maxLayers())
                && level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, new AABB(spot),
                        entity -> entity != carrier && entity.isAlive()).isEmpty();
    }

    /** The food numbers of this colony's species: what it gathers and where it keeps it. */
    private SpeciesProfile.FoodNumbers food() {
        return colony.profile().food();
    }

    /** Whether it is worth fetching a piece of food from outside: the food store has room for it. */
    public boolean wantsSeeds(ServerLevel level) {
        return hasStoreRoom(level);
    }

    /** Whether the food store has a place left that no seed on its way in is holding. */
    public boolean hasStoreRoom(Level level) {
        storeBound.prune(level.getGameTime());
        return roomInStore(level) > storeBound.size();
    }

    /**
     * A forager about to take a seed outside asks for a place in the food store: true (and the place is held for it
     * until it puts the seed down, drops it, or 2 minutes pass) if there is one left; an ant holding one keeps it.
     */
    public boolean claimStorePlace(Level level, UUID ant) {
        storeBound.prune(level.getGameTime());
        if (!storeBound.contains(ant) && roomInStore(level) <= storeBound.size()) {
            return false;
        }
        storeBound.put(ant, level.getGameTime() + STORE_PLACE_TICKS);
        return true;
    }

    /** The ant put its seed down (or lost it): its place in the store is free again. */
    public void releaseStorePlace(UUID ant) {
        storeBound.remove(ant);
        colony.foodMap().releaseCutter(ant);
    }

    /**
     * How many more seeds the food store takes right now, for the real foragers: its free layers ({@link #freeLayers})
     * less the layers the numbers have brought in and not put down yet (the ledger's; they fill it as soon as nobody
     * looks). 0 while its land is not loaded.
     */
    private int roomInStore(Level level) {
        return Math.max(0, freeLayers(level)) - Math.max(0, colony.ledger().store());
    }

    /**
     * The one count of the food store's room (review R1-13: the real foragers and the numbers each had a count, by
     * different rules, so the numbers cut plants for room that was not there and the pieces were dropped): the empty
     * layers of its heaps and its empty cells, not where a young one lies, and only where the floor holds a heap
     * (docs/BUGS.md 95). -1 while a cell's land is not loaded. What is on its way in is taken off by the two askers:
     * {@link #roomInStore} for the real foragers, {@link #roomKnown} for the numbers.
     */
    private int freeLayers(Level level) {
        Set<BlockPos> young = colony.brood().getBroodCells(level);
        SeedPileBlock pile = food().pileBlock();
        int room = 0;
        var cells = colony.nest().phase6Cathedral() ? colony.nest().phase6StructuralGardenCells(level)
                : colony.nest().getFoodStoreCells(level);
        var reached = colony.nest().phase6Cathedral() ? colony.nest().phase6ReachableFloor(level) : null;
        for (BlockPos pos : cells) {
            if (reached != null && !reached.contains(pos)) continue;
            if (!LandReady.at(level, pos)) {
                return -1;
            }
            if (young.contains(pos) || !holds(level, pos, pile)) {
                continue;
            }
            BlockState state = level.getBlockState(pos);
            if (state.isAir()) {
                room += pile.maxLayers();
            } else if (state.is(pile)) {
                room += Math.max(0, pile.maxLayers() - state.getValue(SeedPileBlock.LAYERS));
            }
        }
        return room;
    }

    /**
     * The seed (the species' food item) on the ground nearest to {@code near} that the ants should fetch, or null: only once the food store
     * has room (or the queen wants seeds), only on the surface (not what is already stored below), within the profile's food radius of the entrance,
     * and not one another ant is on its way to. {@code avoid}: item entity ids this ant could not reach. 
     */
    @Nullable
    public ItemEntity findSeed(Level level, BlockPos near, Set<Integer> avoid) {
        if (!(level instanceof ServerLevel serverLevel) || needsPhysicalFirstLayer(serverLevel) || !wantsSeeds(serverLevel)) {
            return null; // dormant first comb rejects loose pieces; otherwise requires store room
        }
        claimedSeeds.prune(level.getGameTime());
        int radius = colony.searchReach(); // (out to where a searcher may get: the trails' tips and its drift)
        var items = food().itemTag();
        AABB area = new AABB(center).inflate(radius, 0, radius).expandTowards(0, 8, 0);
        ItemEntity best = null;
        double bestDistance = Double.MAX_VALUE;
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, area)) {
            if (!item.isAlive() || !item.getItem().is(items) || item.getY() < center.getY() - 0.5
                    || claimedSeeds.contains(item.getId()) || avoid.contains(item.getId())
                    || !colony.mayForageAt(level, item.blockPosition())) { // (only where the patrollers came back from)
                continue;
            }
            double distance = item.distanceToSqr(near.getX() + 0.5, near.getY() + 0.5, near.getZ() + 0.5);
            if (distance < bestDistance) {

                best = item;
                bestDistance = distance;
            }
        }
        return best;
    }

    /** This ant is on its way to this item: no other ant goes for it for a while. */
    public void claimSeed(Level level, ItemEntity seed, UUID ant) {
        claimedSeeds.put(seed.getId(), level.getGameTime() + SEED_CLAIM_TICKS);
        colony.trails().visited(level, seed.blockPosition(), ant);
    }

    public void releaseSeed(ItemEntity seed) {
        claimedSeeds.remove(seed.getId());
    }

    /**
     * A food plant near the nest (the profile's {@code plants}: a tuft of short grass for the harvester ant, dead bushes,
     * dry grass, dying leaves and hay bales for termites) that an ant could cut a piece off, or null: only once the food
     * store is ready and not full. Only plants the colony knows of, or this ant found itself (see {@link FoodMap}; a
     * species without a find radius knows them all). The plant worth the most is taken ({@link #worth}: how much food
     * is left on it against how far it is from the way out), so a hay bale beats a tuft of grass nearer by. A plant
     * with as many ants on their way to it as may cut at it at once, or one resting after a cut, is skipped, and so is
     * one in {@code avoid} (this ant found no way to it).
     */
    @Nullable
    public BlockPos findGrass(Level level, BlockPos near, Set<BlockPos> avoid, @Nullable UUID ant) {
        return findGrass(level, near, avoid, ant, false);
    }

    /**
     * Like {@link #findGrass(Level, BlockPos, Set, UUID)}; {@code fromInside}: only food that can be eaten from inside
     * the nest (from a feeding gallery under it, see {@link #isFeedableFromInside}), for foragers by day.
     */
    @Nullable
    public BlockPos findGrass(Level level, BlockPos near, Set<BlockPos> avoid, @Nullable UUID ant, boolean fromInside) {
        if (!(level instanceof ServerLevel serverLevel) || !wantsSeeds(serverLevel)) {
            return null;
        }
        long now = level.getGameTime();
        if (sample != null) sample.selections++;
        busyGrass.prune(now);
        if (failedApproaches != null) failedApproaches.prune(now);
        plantClaims.values().removeIf(claim -> claim.until() <= now);
        // Each outbound cutter needs a future garden layer. A cut transfers that demand to storeBound.
        if (colony.foodMap().investigationsEnabled()
                && plantClaims.size() + storeBound.size() >= roomInStore(level)) return null;
        // (Review R1-12, the cost of one ask with thousands of plants: the claims are counted once, not walked through
        // for every plant; the tests that read nothing from the world come first; the ways out are asked for only
        // when a plant has passed them all.)
        Map<BlockPos, Integer> claimed = new HashMap<>();
        for (PlantClaim claim : plantClaims.values()) {
            claimed.merge(claim.plant(), 1, Integer::sum);
        }
        List<BlockPos> exits = null;
        // With galleries, outside only round the holes open to the foragers tonight, grass within the graze and rich food
        // as far as a runway runs (review R5-61, the numbers' own rule, FieldLife#grazedFrom); food eaten from inside is
        // the colony's at any hour.
        ColonyHooks.Underground web = fromInside ? null : colony.underground();
        List<BlockPos> tonight = web != null ? web.holesInTurn(level) : null;
        BlockPos best = null;
        double bestWorth = -1;
        for (BlockPos pos : plants(level)) {
            if (avoid.contains(pos) || busyGrass.contains(pos) || !colony.foodMap().knows(pos, ant)) {
                continue;
            }
            SpeciesProfile.PlantFood plant = LandReady.at(level, pos) ? food().plantFor(level.getBlockState(pos)) : null;
            // (a plant the numbers have used up out of sight still stands until it is out of every player's sight: skipped)
            if (plant == null) continue;
            int remaining = plant.pieces() - getPiecesCut(pos);
            int places = Math.max(1, plant.foragers());
            // All approaches to a trial patch share its remaining pieces.
            if (colony.version() == 1) places = Math.min(places, remaining);
            places = colony.foodMap().cutterPlaces(serverLevel, pos, ant, places);
            if (remaining <= 0 || claimed.getOrDefault(pos, 0) >= places
                    || fromInside && !isFeedableFromInside(level, pos)
                    || (fromInside ? colony.keepsOff(level, pos) : !colony.mayForageAt(level, pos)) // (only where the patrollers came back from, never where the colony keeps away for danger)
                    || colony.isAlarmed(level, pos)) { // (nor into a trouble felt now, review R5-65: asked here, no longer through "keep off")
                continue;
            }
            if (failedApproaches != null && failedApproaches.blocked(level, pos, near, fromInside)) continue;
            if (tonight != null && colony.field().grazedFrom(pos, plant, tonight) == null && !isFeedableFromInside(level, pos)) {
                continue; // no hole open near it tonight: it waits for a night its hole has its turn
            }
            if (exits == null) {
                exits = colony.foragingHoles().waysOut(level).stream().map(ForagingHoles.WayOut::mouth).toList();
            }
            double trip = tripLength(pos, exits.isEmpty() ? List.of(center) : exits);
            double worth = worth(remaining, trip, pos.distSqr(near));
            if (worth > bestWorth) {
                best = pos;
                bestWorth = worth;
            }
        }
        return best;
    }

    /**
     * A forager found no way to this plant: every forager of the colony leaves it alone for {@code ticks} (tick spikes,
     * 2026-11-10: each worker remembered only its own failed walks, so fifty workers each searched the whole land in
     * reach for the same dead wood nobody can get to, about 4 failed searches a second at a big termite colony).
     */
    public void noWayTo(Level level, BlockPos plant, int ticks) {
        busyGrass.put(plant.immutable(), level.getGameTime() + ticks);
    }

    /** Version 1 can limit a failure to a verified enclosure. Harvest rest stays global. */
    public void noWayTo(Level level, BlockPos plant, BlockPos start, boolean fromInside, int ticks) {
        if (sample != null) sample.failures++;
        if (colony.version() != 1) {
            noWayTo(level, plant, ticks);
            return;
        }
        if (failedApproaches == null) failedApproaches = new FailedApproaches();
        var source = LandReady.at(level, plant) ? food().plantFor(level.getBlockState(plant)) : null;
        failedApproaches.remember(level, plant, start, fromInside, ticks, source != null && source.foragers() <= 1);
    }

    public void missedScout(Level level, BlockPos start, BlockPos destination) {
        if (sample != null) sample.scoutMisses++;
        if (colony.version() != 1) return;
        if (failedApproaches == null) failedApproaches = new FailedApproaches();
        failedApproaches.missedScout(level, start, destination);
    }

    public boolean blocksScout(Level level, BlockPos start, BlockPos destination) {
        if (failedApproaches == null || !failedApproaches.blocksScout(level, start, destination)) return false;
        if (sample != null) sample.scoutSkips++;
        return true;
    }

    public int sharedFailuresForTests() {
        return failedApproaches == null ? 0 : failedApproaches.fallbacks();
    }

    /**
     * What a plant is worth going for: the food left on it (to the power 0.75: twice the food is worth a bit less than
     * twice the walk) against the walk from the way out, plus a few blocks every trip costs anyway. A full hay bale (48
     * pieces) is worth going about 28 blocks for rather than a tuft of grass (4 pieces) right by the hole, so within a
     * colony's food radius a hay bale always draws them; a hay bale nearly used up is worth no more than grass. On a tie
     * the plant nearer the ant ({@code fromAnt}, squared) wins. My pick.
     */
    public static double worth(int piecesLeft, double trip, double fromAnt) {
        return Math.pow(Math.max(1, piecesLeft), 0.75) / (trip + 4.0) - fromAnt * 1.0E-7;
    }

    /** How far (blocks, sideways) the plant is from the nearest of these ways out. */
    private static double tripLength(BlockPos plant, List<BlockPos> exits) {
        double best = Double.MAX_VALUE;
        for (BlockPos exit : exits) {
            double dx = exit.getX() - plant.getX();
            double dz = exit.getZ() - plant.getZ();
            best = Math.min(best, Math.sqrt(dx * dx + dz * dz));
        }
        return best;
    }

    /**
     * The food plants the colony's ants can come across (scanned again at most every few seconds: the top block of each
     * column, or the block under it for solid plants like a hay bale, and the food stacked under that: a log under a
     * stump). The list may hold plants that are gone since the last scan. A colony without trunk trails scans the whole
     * square out to its search reach; one with trails (long trails: up to 96 blocks out, too many columns to scan) scans
     * the square out to its young reach plus the stretch, a band along each trail out past its tip, and the ground round
     * each of its real workers out farther (where a searcher off any trail is).
     */
    public List<BlockPos> plants(Level level) {
        if (food().plants().isEmpty()) {
            // A species with no food plants (the Matabele ant: it hunts): nothing to scan for. (The shared parts asked
            // all the same, about 2,400 columns every 5 seconds for each colony, all thrown away; review R1-10.)
            return List.of();
        }
        long now = level.getGameTime();
        if (now >= grassScanTime || now + GRASS_SCAN_TICKS < grassScanTime) {
            grassScanTime = now + GRASS_SCAN_TICKS;
            grassTufts.clear();
            int radius = colony.searchReach(); // (out to where a searcher's drift may take it)
            int inner = Math.min(radius, food().radius());
            ColonyHooks.Underground web = colony.underground();
            boolean galleries = web != null && web.range() > 0;
            if (!galleries) {
                inner = radius;
            }
            for (int x = center.getX() - inner; x <= center.getX() + inner; x++) {
                for (int z = center.getZ() - inner; z <= center.getZ() + inner; z++) {
                    scanColumn(level, x, z, false);
                }
            }
            // With the galleries, along them always: a young web's range can be the food radius itself, and the known food
            // past it (out of the inner square) was then never scanned, so no piece was dug to it (docs/BUGS.md 51).
            if (inner < radius || galleries) {
                Set<Long> done = new HashSet<>();
                int side = BAND;
                if (galleries) {
                    // Termites underground step 4: past the nest's own ground only along the galleries (round the holes,
                    // the tips and the food the colony knows), and round the workers out (below).
                    side = food().findRadius() + 1;
                    for (int[] spot : web.scanSpots(level)) {
                        for (int dx = -spot[2]; dx <= spot[2]; dx++) {
                            for (int dz = -spot[2]; dz <= spot[2]; dz++) {
                                scanOuter(level, spot[0] + dx, spot[1] + dz, inner, done);
                            }
                        }
                    }
                }
                AABB out = new AABB(center).inflate(radius + 2, 16, radius + 2);
                for (com.antcolonies.entity.AbstractAntEntity ant : level.getEntitiesOfClass(com.antcolonies.entity.AbstractAntEntity.class, out,
                        ant -> ant.isAlive() && ant.isColonyWorker() && colony.getId().equals(ant.getColonyId()))) {
                    if (Math.abs(ant.getBlockX() - center.getX()) <= inner - side && Math.abs(ant.getBlockZ() - center.getZ()) <= inner - side) {
                        continue; // (all round it is scanned already)
                    }
                    for (int dx = -side; dx <= side; dx++) {
                        for (int dz = -side; dz <= side; dz++) {
                            scanOuter(level, ant.getBlockX() + dx, ant.getBlockZ() + dz, inner, done);
                        }
                    }
                }
            }
            // Forget the cuts of plants that are gone (eaten by something else, broken by a player), so a new tuft
            // growing in the same spot starts whole.
            grassClips.keySet().removeIf(pos -> LandReady.at(level, pos) && food().plantFor(level.getBlockState(pos)) == null);
        }
        return grassTufts;
    }

    /**
     * M8 step 3F, F3: the rich food (dead wood, hay) on the loaded ground within {@code radius} blocks of the nest, found
     * by a scan of its own (the plant list of {@link #plants} is left as it was). A colony new land puts in has fed round
     * its mound for years, so it knows the wood about it from the start (the caller teaches it to the food map).
     */
    public List<BlockPos> richFoodAround(Level level, int radius) {
        List<BlockPos> kept = new ArrayList<>(grassTufts);
        grassTufts.clear();
        for (int x = center.getX() - radius; x <= center.getX() + radius; x++) {
            for (int z = center.getZ() - radius; z <= center.getZ() + radius; z++) {
                int dx = x - center.getX(), dz = z - center.getZ();
                if (dx * dx + dz * dz <= radius * radius) {
                    scanColumn(level, x, z, true);
                }
            }
        }
        List<BlockPos> rich = new ArrayList<>();
        for (BlockPos pos : grassTufts) {
            SpeciesProfile.PlantFood plant = food().plantFor(level.getBlockState(pos));
            if (plant != null && plant.rich() && !rich.contains(pos)) {
                rich.add(pos.immutable());
            }
        }
        grassTufts.clear();
        grassTufts.addAll(kept);
        return rich;
    }

    /** A trail's band reaches this many blocks either side of its line (plus the searchers' wander). */
    private static final int BAND = 4;

    /** A column past the inner square (once only: {@code done}); within the square it was scanned already. */
    private void scanOuter(Level level, int x, int z, int inner, Set<Long> done) {
        if (Math.abs(x - center.getX()) <= inner && Math.abs(z - center.getZ()) <= inner
                || !done.add(((long) x << 32) ^ (z & 0xffffffffL))) {
            return;
        }
        scanColumn(level, x, z, true);
    }

    /**
     * The food in one column. {@code far}: out along a trail or by a worker far out, where the ground may be well above or
     * below the nest (long trails run over hills): any plant counts up to the rich food's height difference.
     */
    private void scanColumn(Level level, int x, int z, boolean far) {
        if (!LandReady.at(level, new BlockPos(x, center.getY(), z))) {
            return;
        }
        BlockPos top = new BlockPos(x, level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z), z);
        // The first air above any block (a thin branch over a gallery dug under it is no surface for MOTION_BLOCKING),
        // and mud plastered over food (a branch's casing, a log's top) does not hide it.
        while (FacedWall.isWall(level.getBlockState(top.below()))) {
            top = top.below();
        }
        boolean found = false;
        for (int down = 0; down < (found ? STACK_DEPTH : 2); down++) {
            BlockPos pos = top.below(down);
            SpeciesProfile.PlantFood plant = food().plantFor(level.getBlockState(pos));
            int dy = pos.getY() - center.getY();
            // Rich food (a fallen tree, a hay bale) counts up or down a slope too (the user's fallen tree on a
            // terrace above the nest was never seen, 2026-10-14); other plants only near the nest's height.
            if (plant != null && (dy >= -1 && dy <= 4 || (plant.rich() || far) && Math.abs(dy) <= RICH_HEIGHT)) {
                grassTufts.add(pos);
                if (!plant.rich()) {
                    break; // one plant a column (the two halves of tall grass are one plant)
                }
                found = true;
            } else if (found) {
                break;
            }
        }
        if (isTreeTop(level.getBlockState(top.below()))) {
            scanUnderCrown(level, top, far);
        }
    }

    /** A giant tree's crown or trunk (or any tree's): what lies on the ground under it is looked for too ({@link ModTags#TREE_CROWNS}). */
    private static boolean isTreeTop(BlockState state) {
        return state.is(ModTags.TREE_CROWNS);
    }

    /**
     * M7.5 step 6d: the food on the ground under a tree's crown or trunk (fallen branches it shed, a dead tree's foot
     * eaten from below), which the top block of the column hides. Down from the column's top (no higher than rich food
     * is counted) through the air, leaves and wood over the ground, to the ground; the food lying on it (and a dead
     * trunk's lowest blocks, up to {@link #STACK_DEPTH}) counts. A dead tree standing taller than the stack is seen
     * by its foot, where termites eat it.
     */
    private void scanUnderCrown(Level level, BlockPos top, boolean far) {
        int from = Math.min(top.getY() - 1, center.getY() + RICH_HEIGHT), to = center.getY() - RICH_HEIGHT;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(top.getX(), from, top.getZ());
        int run = 0; // food blocks in a row just over where the walk is now
        for (int y = from; y >= to; y--) {
            pos.setY(y);
            BlockState state = level.getBlockState(pos);
            SpeciesProfile.PlantFood plant = food().plantFor(state);
            if (plant != null) {
                run++;
                continue;
            }
            boolean passable = state.isAir() || FacedWall.isWall(state) || isTreeTop(state) || !state.blocksMotion();
            if (passable) {
                // Wood over the colony's own feeding gallery or a mud cast left of eaten wood counts too, as the ground
                // under it does: it is eaten from there, block after block up the trunk (the user's ask, 2026-10-19:
                // before, the wood over the gallery was never listed and they stopped after the first blocks).
                if (run > 0 && (FoodCast.isCast(state) || state.isAir() && colony.nest().isInside(level, pos))) {
                    listOver(level, y, run, top, far);
                }
                run = 0;
                continue;
            }
            // The ground: the food just over it counts (the lowest of a dead trunk, a fallen branch, a tuft).
            listOver(level, y, run, top, far);
            return;
        }
    }

    /** The food just over {@code y} in this column ({@code run} blocks of it, the lowest {@link #STACK_DEPTH} counted). */
    private void listOver(Level level, int y, int run, BlockPos top, boolean far) {
        for (int up = 1; up <= Math.min(run, STACK_DEPTH); up++) {
            BlockPos food = new BlockPos(top.getX(), y + up, top.getZ());
            SpeciesProfile.PlantFood p = food().plantFor(level.getBlockState(food));
            int dy = food.getY() - center.getY();
            if (p != null && (dy >= -1 && dy <= 4 || (p.rich() || far) && Math.abs(dy) <= RICH_HEIGHT)
                    && !grassTufts.subList(Math.max(0, grassTufts.size() - STACK_DEPTH), grassTufts.size()).contains(food)) {
                grassTufts.add(food);
            }
        }
    }

    /** Food stacked under the top food block of a column (a stump on a log, a stump 2 blocks tall) is seen this deep. */
    private static final int STACK_DEPTH = 4;

    /** The food plants round the nest are looked for again on the next ask (a test that has just put one down). */
    public void rescanPlantsSoon() {
        grassScanTime = Long.MIN_VALUE;
    }

    /** How many ants are on their way to this plant or cutting at it. */
    int foragersAt(BlockPos plant) {
        int count = 0;
        for (PlantClaim claim : plantClaims.values()) {
            if (claim.plant().equals(plant)) {
                count++;
            }
        }
        return count;
    }

    /**
     * Whether food at this spot can be eaten from inside the nest: a dug-out cell of the nest touches it (a feeding
     * gallery under a fallen log, see {@code FeedingGallery}), or a mud cast joined to one (the wood beside it eaten
     * away), so a termite can eat it by day without going out.
     */
    public boolean isFeedableFromInside(Level level, BlockPos food) {
        Set<BlockPos> nest = null;
        for (net.minecraft.core.Direction direction : net.minecraft.core.Direction.values()) {
            BlockPos next = food.relative(direction);
            if (!LandReady.at(level, next)) {
                continue; // (BUGS 316: land not loaded is never read)
            }
            if (colony.nest().isInside(level, next) && (Nest.isDugOut(level, next) || FoodCast.isCast(level.getBlockState(next)))) {
                if (nest == null) {
                    nest = colony.nest().nestCells(level);
                }
                if (colony.nest().foodWays().isGalleryClosed(level, colony.nest().galleryFor(level, next), nest)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Whether this block is one of the plants the colony cuts food off. */
    public boolean isFoodPlant(BlockState state) {
        return food().plantFor(state) != null;
    }

    /** This ant is on its way to this plant: no more ants than may cut at it at once go there for a while. */
    public void claimGrass(Level level, BlockPos grass, UUID ant) {
        plantClaims.put(ant, new PlantClaim(grass.immutable(), level.getGameTime() + SEED_CLAIM_TICKS));
        colony.trails().visited(level, grass, ant);
    }

    /** Read the current reservation without pruning, renewing or claiming a plant. */
    @Nullable
    public BlockPos claimedPlant(Level level, UUID worker) {
        PlantClaim claim = plantClaims.get(worker);
        return claim != null && claim.until() > level.getGameTime() ? claim.plant() : null;
    }

    /** The ant gave up on its plant, or is done with it. */
    public void releaseGrass(UUID ant) {
        plantClaims.remove(ant);
    }

    /**
     * The ant cut a piece off the plant and is done with it. A plant that takes one ant at a time rests for a moment;
     * after the profile's pieces for that plant it is used up and breaks (without dropping anything).
     */
    public void clippedGrass(Level level, BlockPos grass, UUID ant) {
        clippedGrass(level, grass, ant, null, null);
    }

    /** ClipGrassGoal reports the actual carried fragment, not a marked sample from setup. */
    public void clippedGrass(ServerLevel level, BlockPos grass, AbstractAntEntity worker, ItemStack piece) {
        clippedGrass(level, grass, worker.getUUID(), worker, piece);
    }

    private void clippedGrass(Level level, BlockPos grass, UUID ant, @Nullable AbstractAntEntity worker,
            @Nullable ItemStack piece) {
        BlockPos pos = grass.immutable();
        boolean claimedForCut = pos.equals(claimedPlant(level, ant));
        plantClaims.remove(ant);
        colony.trails().visited(level, pos, ant);
        BlockState before = level.getBlockState(pos);
        SpeciesProfile.PlantFood plant = food().plantFor(before);
        if (plant != null && before.getBlock() instanceof EatenInStages eaten) {
            grassClips.putIfAbsent(pos, eaten.eatenAlready(before, plant.pieces())); // already gnawed by someone else
        }
        if (sample != null) sample.cuts++;
        int clips = grassClips.merge(pos, 1, Integer::sum);
        if (plant != null && clips <= plant.pieces() && worker != null && piece != null) {
            witnessedCut(level, pos, worker, piece);
            if (claimedForCut && level instanceof ServerLevel server && piece.is(food().pieceItem())
                    && piece.getCount() == 1 && LandReady.at(level, pos)) {
                var hook = processor();
                if (hook != null && hook.needsPhysicalFirstLayer(server)) {
                    UUID fragment = UUID.randomUUID();
                    if (hook.witnessedFirstCut(server, pos, worker, fragment))
                        CustomData.update(DataComponents.CUSTOM_DATA, piece, tag -> tag.putUUID(FIRST_FRAGMENT, fragment));
                }
            }
        }
        if (plant != null && clips < plant.pieces()) colony.foodMap().cutForInvestigation(pos, ant);
        else colony.foodMap().endReport(pos);
        if (plant != null && clips < plant.pieces() && before.getBlock() instanceof EatenInStages eaten) {
            BlockState after = eaten.eatenTo(before, clips, plant.pieces());
            if (after != before) {
                level.setBlock(pos, after, 3); // it looks more eaten
            }
            plaster(level, pos, before);
        }
        if (plant == null || clips >= plant.pieces()) {
            grassClips.remove(pos);
            clearPlantWaits(pos);
            BlockState state = level.getBlockState(pos);
            if (plant != null) {
                SoundType sound = state.getSoundType();
                level.playSound(null, pos, sound.getBreakSound(), net.minecraft.sounds.SoundSource.BLOCKS, 0.5F, sound.getPitch() * 1.2F);
                eatAway(level, pos, state, level.getGameTime(), true);
            }
        } else if (plant.foragers() <= 1) {
            busyGrass.put(pos, level.getGameTime() + GRASS_REST_TICKS);
        }
    }

    /**
     * A plant eaten right down ({@code eatenAt}: when its last piece was cut): it leaves a mud cast where it touched
     * the nest (see {@link #castFor}), otherwise nothing, and grass grows back counted from {@code eatenAt}.
     * {@code loud}: with the crumbs of the last bite (a real forager); without, out of sight (the numbers, see {@link FieldLife}).
     */
    private void eatAway(Level level, BlockPos pos, BlockState state, long eatenAt, boolean loud) {
        BlockState lives = state.getBlock() instanceof EatenInStages eaten ? eaten.afterLastPiece(state) : null;
        if (lives != null) {
            level.setBlock(pos, lives, 3); // a plant that lives on (grama grass: its head cut bare dries off)
            return;
        }
        BlockState cast = castFor(level, pos, state);
        if (cast == null) {
            if (loud) {
                level.destroyBlock(pos, false);
            } else {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            }
            plantEaten(level, pos, state, eatenAt);
        } else {
            if (loud) {
                level.levelEvent(net.minecraft.world.level.block.LevelEvent.PARTICLES_DESTROY_BLOCK, pos,
                        net.minecraft.world.level.block.Block.getId(state));
            }
            level.setBlock(pos, cast, 3);
            // Eaten through, the wood behind it is in reach from the new cast: the colony knows it at once and eats on
            // into it, block after block up a dead trunk (the user's ask, 2026-10-19).
            for (net.minecraft.core.Direction side : net.minecraft.core.Direction.values()) {
                BlockPos beyond = pos.relative(side);
                if (LandReady.at(level, beyond) && isFoodPlant(level.getBlockState(beyond))) {
                    colony.foodMap().learn(beyond);
                }
            }
        }
    }

    // --- the numbers out foraging (see FieldLife) -------------------------------------------------------------------

    /**
     * One of the numbers cut a piece off this plant (maybe in unloaded land, so its block is not read unless loaded): one
     * more piece cut, the block catches up later, out of sight ({@link #showCuts}). Returns the pieces cut so far.
     */
    int cutByNumbers(Level level, BlockPos plant, SpeciesProfile.PlantFood food) {
        BlockPos pos = plant.immutable();
        if (!grassClips.containsKey(pos) && LandReady.at(level, pos) && level.getBlockState(pos).getBlock() instanceof EatenInStages eaten) {
            grassClips.put(pos, eaten.eatenAlready(level.getBlockState(pos), food.pieces())); // already gnawed by someone else
        }
        return grassClips.merge(pos, 1, Integer::sum);
    }

    /**
     * The plant at {@code pos} (loaded, out of every player's sight) is made to look as eaten as its pieces cut say: a
     * plant eaten in stages to its stage, a used-up one gone ({@code eatenAt}: when its last piece was cut).
     */
    void showCuts(Level level, BlockPos pos, long eatenAt) {
        BlockState state = level.getBlockState(pos);
        SpeciesProfile.PlantFood plant = food().plantFor(state);
        if (plant == null) {
            grassClips.remove(pos); // gone meanwhile (a player broke it, a real forager finished it)
            return;
        }
        int cut = grassClips.getOrDefault(pos, 0);
        if (state.getBlock() instanceof EatenInStages eaten) {
            cut = Math.max(cut, eaten.eatenAlready(state, plant.pieces()));
        }
        if (cut >= plant.pieces()) {
            grassClips.remove(pos);
            clearPlantWaits(pos);
            eatAway(level, pos, state, eatenAt, false);
        } else if (cut > 0) {
            grassClips.put(pos, cut);
            if (state.getBlock() instanceof EatenInStages eaten) {
                BlockState after = eaten.eatenTo(state, cut, plant.pieces());
                if (after != state) {
                    level.setBlock(pos, after, 3);
                }
            }
        }
    }

    /**
     * Once a second while the whole nest is loaded: the brain notes how many more layers the food store's heaps can
     * take (the empty floor and the heaps not full, not where a young one lies), for when it cannot look ({@link #roomKnown}).
     * And the blocks are the truth of what is stored (review R5-14): the count is set to the layers on the store's heaps
     * plus what the ledger still owes them. Only the colony's own doings changed the count, so a player breaking comb, a
     * comb losing its floor or a comb a player put in drifted it from the world for good: the colony list showed comb that
     * was gone, levels unlocked from food the colony no longer had, and away the workers starved beside comb.
     */
    void watchRoom(Level level) {
        int room = freeLayers(level);
        if (room >= 0) { // (else: keep what was seen last)
            seenRoom = room;
        }
        if (needsPhysicalFirstLayer(level)) return; // a disputed player's or replayed first comb cannot start hunger/numeric credit
        int stored = storedLayers(level);
        if (stored >= 0) {
            food = Math.max(0, stored + colony.ledger().store());
            richSeeds = Math.min(richSeeds, food);
            hadFood |= food > 0;
        }
    }

    /**
     * The layers on the food store's heaps, or -1 when it cannot be told: a cell's land not loaded, or no store cell
     * counted at all (the shaft or the way in shut for now: the count stays as it was rather than read as nothing).
     */
    private int storedLayers(Level level) {
        List<BlockPos> cells = colony.nest().phase6Cathedral() ? colony.nest().phase6StructuralGardenCells(level)
                : colony.nest().getFoodStoreCells(level);
        if (cells.isEmpty()) {
            return -1;
        }
        SeedPileBlock pile = food().pileBlock();
        int layers = 0;
        for (BlockPos pos : new java.util.LinkedHashSet<>(cells)) {
            if (!LandReady.at(level, pos)) {
                return -1;
            }
            BlockState state = level.getBlockState(pos);
            if (state.is(pile)) {
                layers += state.getValue(SeedPileBlock.LAYERS);
            }
        }
        return layers;
    }

    /**
     * While away, the brain counts the food store room as dug out (the builder numbers have had the time, see
     * {@link NestLife}): it can take as much as an empty room of that many floor cells, until the brain sees the real one.
     */
    void storeDugAway(int floorCells) {
        seenRoom = Math.max(seenRoom, floorCells * food().pileBlock().maxLayers());
    }

    /**
     * How many more pieces the food store can take as far as the brain knows, for the numbers: the room it last saw,
     * less what is owed to it, less the places real foragers on their way in hold.
     */
    public int roomKnown(long now) {
        storeBound.prune(now);
        return (roomForTests != null ? roomForTests : seenRoom) - colony.ledger().store() - storeBound.size();
    }

    /** Tests only: pretend the store had this much room the last time the brain looked (null: as seen). */
    public void setRoomForTests(@org.jetbrains.annotations.Nullable Integer room) {
        roomForTests = room;
    }

    /** Tells the colony a plant is gone (grass that grows back is remembered, {@link ColonyNews#PLANT_EATEN}). */
    private void plantEaten(Level level, BlockPos pos, BlockState state, long eatenAt) {
        if (level instanceof ServerLevel server) {
            colony.news().tell(server, ColonyNews.PLANT_EATEN, new ColonyNews.PlantEaten(pos.immutable(), state, eatenAt));
        }
    }

    /**
     * A food plant in the way of a wall or a runway is cut down by the builders: what is left of it (its pieces not cut
     * yet) is left lying on the spot as pieces for the foragers to carry in, so no food is lost, and the grass grows
     * back later like grass eaten.
     */
    public void cutAwayForTheForagers(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        SpeciesProfile.PlantFood plant = food().plantFor(state);
        if (plant == null) {
            return;
        }
        int cut = grassClips.getOrDefault(pos, state.getBlock() instanceof EatenInStages eaten ? eaten.eatenAlready(state, plant.pieces()) : 0);
        int left = Math.max(0, plant.pieces() - cut);
        grassClips.remove(pos);
        clearPlantWaits(pos);
        level.destroyBlock(pos, false);
        plantEaten(level, pos, state, level.getGameTime());
        if (left > 0) {
            ItemStack pieces = forDrop(cutPiece());
            pieces.setCount(left);
            BlockPos drop = dropSpotBeside(level, pos);
            ItemEntity item = new ItemEntity(level, drop.getX() + 0.5, drop.getY() + 0.1, drop.getZ() + 0.5, pieces);
            item.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            item.setUnlimitedLifetime(); // cut grass does not vanish: it lies until a forager carries it in
            level.addFreshEntity(item);
        }
    }

    /**
     * Where the pieces of a plant cut out of a wall's or a runway's way are left: an open spot beside it on the ground,
     * outside the nest and the runways (the plant's own spot gets the wall, and pieces in it could not be reached),
     * else the spot itself.
     */
    private BlockPos dropSpotBeside(Level level, BlockPos pos) {
        Set<BlockPos> nest = colony.nest().nestCells(level);
        for (net.minecraft.core.Direction side : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            BlockPos next = pos.relative(side);
            if (!LandReady.at(level, next) || nest.contains(next) || colony.nest().foodWays().getRunways().stream().anyMatch(r -> r.cells().contains(next))) {
                continue;
            }
            BlockState state = level.getBlockState(next);
            if (state.getCollisionShape(level, next).isEmpty() && state.getFluidState().isEmpty()
                    && level.getBlockState(next.below()).isFaceSturdy(level, next.below(), net.minecraft.core.Direction.UP)) {
                return next;
            }
        }
        return pos;
    }

    /**
     * What is left of a food block eaten away by a species that plasters mud over what it eats (the profile's
     * {@code nest.crust_walls}: termites), or null for nothing: a whole block of wood leaves a mud cast (the user's
     * choice, 2026-10-14; a {@link FoodCast} made by the feeding ways, {@link ColonyHooks.FeedingWays#castFor}), and so does a branch cased in mud over a feeding gallery. The cast's
     * channel opens toward the nest it was eaten from and joins the casts beside it.
     */
    @Nullable
    private BlockState castFor(Level level, BlockPos pos, BlockState food) {
        ColonyHooks.FeedingWays ways = colony.hooks().first(ColonyHooks.FEEDING_WAYS);
        if (!colony.profile().nest().crustWalls() || !(food.getBlock() instanceof EatenInStages) || ways == null) {
            return null;
        }
        List<net.minecraft.core.Direction> open = new java.util.ArrayList<>();
        for (net.minecraft.core.Direction side : net.minecraft.core.Direction.values()) {
            BlockPos next = pos.relative(side);
            if (colony.nest().isInside(level, next) && Nest.isDugOut(level, next)) {
                open.add(side);
            }
        }
        if (open.isEmpty() && !food.isCollisionShapeFullBlock(level, pos)) {
            return null; // a branch eaten out in the open leaves nothing
        }
        return ways.castFor(level, pos, open);
    }

    /**
     * Mud over the top of a block of wood being eaten (a species with {@code nest.crust_walls}): real termites plaster
     * the wood they eat, so they stay covered. The top gets a crust of mud if it is open air nobody stands in and not
     * one of the colony's own spaces; it crumbles away once the wood under it is a cast.
     */
    private void plaster(Level level, BlockPos wood, BlockState state) {
        BlockPos top = wood.above();
        if (!colony.profile().nest().crustWalls() || !state.isCollisionShapeFullBlock(level, wood) || !LandReady.at(level, top)) {
            return;
        }
        BlockState above = level.getBlockState(top);
        if (!above.isAir() && !FacedWall.isWall(above) || FacedWall.hasFace(above, net.minecraft.core.Direction.DOWN)
                || colony.nest().nestCells(level).contains(top) || colony.foragingHoles().isHole(level, top)
                || !level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, new net.minecraft.world.phys.AABB(top)).isEmpty()) {
            return;
        }
        level.setBlock(top, colony.hooks().first(ColonyHooks.CRUST).withFace(above, net.minecraft.core.Direction.DOWN), 3);
    }

    private void clearPlantWaits(BlockPos pos) {
        busyGrass.remove(pos);
        if (failedApproaches != null) failedApproaches.forget(pos);
    }

    /** Tests check that a failed clipping goal released its reservation before probing eligibility. */
    public boolean hasGrassClaimForTests(UUID worker) {
        return plantClaims.containsKey(worker);
    }

    /** Forgets the cuts made at this plant: it is counted by how eaten it looks again. For tests. */
    public void forgetCutsForTests(BlockPos plant) {
        grassClips.remove(plant);
    }

    /** Pretends this many pieces have been cut off the plant at this spot already. For tests. */
    public void setPiecesCutForTests(BlockPos plant, int pieces) {
        grassClips.put(plant.immutable(), pieces);
    }

    /** How many pieces have been cut off the plant at this spot so far (0 once it is used up and gone). For tests. */
    public int getPiecesCut(BlockPos plant) {
        return grassClips.getOrDefault(plant, 0);
    }

    /** How many pieces this plant gives in all (0 if it is not one of the colony's food plants). For tests. */
    public int piecesOf(BlockState state) {
        SpeciesProfile.PlantFood plant = food().plantFor(state);
        return plant == null ? 0 : plant.pieces();
    }

    /** What one piece cut off a plant is: a wheat seed for the harvester ant, forage for termites. */
    public ItemStack cutPiece() {
        return new ItemStack(food().pieceItem());
    }

    private static final String CUT_OWNER = "antcolonies:cut_owner";
    private static final String FIRST_FRAGMENT = "antcolonies:p8_first_fragment";
    private static final String FIRST_WAS_LOOSE = "antcolonies:p8_first_was_loose";

    private static @Nullable UUID firstFragment(ItemStack piece) {
        var data = piece.get(DataComponents.CUSTOM_DATA);
        if (data == null || !data.contains(FIRST_FRAGMENT)) return null;
        var tag = data.copyTag();
        return tag.hasUUID(FIRST_FRAGMENT) ? tag.getUUID(FIRST_FRAGMENT) : null;
    }

    private @Nullable UUID eligibleFirstFragment(ItemStack piece) {
        var custom = piece.get(DataComponents.CUSTOM_DATA);
        if (custom == null || !piece.is(food().pieceItem()) || piece.getCount() != 1) return null;
        var tag = custom.copyTag();
        return tag.hasUUID(CUT_OWNER) && colony.getId().equals(tag.getUUID(CUT_OWNER)) && !tag.contains(FIRST_WAS_LOOSE)
                && tag.hasUUID(FIRST_FRAGMENT) ? tag.getUUID(FIRST_FRAGMENT) : null;
    }

    /** Loose, forged, or positively expired cargo cannot block the jaws of a dormant daughter indefinitely. */
    public boolean rejectsHeldFirstPiece(ServerLevel level, AbstractAntEntity holder, ItemStack piece) {
        var hook = processor();
        if (hook == null || !hook.needsPhysicalFirstLayer(level)) return false;
        return hook.positivelyInvalidFirstCut(level, eligibleFirstFragment(piece), holder);
    }

    /** A stale copy of the first paid piece is not credited or dropped for new pickup. */
    public boolean spentFirstFragment(ServerLevel level, ItemStack piece) {
        var hook = processor();
        UUID id = firstFragment(piece);
        return hook != null && id != null && hook.consumedFirstCut(level, id);
    }

    /** Only ClipGrassGoal marks a newly cut fragment. Loose material, fallback meals and corpses are not cuts. */
    public ItemStack harvestedPiece() {
        var piece = cutPiece();
        if (processor() != null)
            CustomData.update(DataComponents.CUSTOM_DATA, piece, tag -> tag.putUUID(CUT_OWNER, colony.getId()));
        return piece;
    }

    /** Called only at the native clip goal's commit, after a place to store the piece is reserved. */
    public ItemStack harvestedPiece(ServerLevel level, BlockPos plant) {
        ItemStack piece = harvestedPiece();
        if (sample == null || sample.tracing == null || sample.witnessed != null || !LandReady.at(level, plant)
                || !isFoodPlant(level.getBlockState(plant))) return piece;
        CustomData.update(DataComponents.CUSTOM_DATA, piece, data -> data.putUUID(TRACE_FRAGMENT, UUID.randomUUID()));
        return piece;
    }

    private void witnessedCut(Level level, BlockPos plant, AbstractAntEntity worker, ItemStack piece) {
        if (sample == null || sample.tracing == null || sample.witnessed != null) return;
        UUID fragment = traceFragment(piece);
        if (fragment == null) return;
        var pending = sample.tracing;
        if (pending.size() >= MAX_TRACED_CUTS) pending.remove(pending.keySet().iterator().next());
        pending.put(fragment, new ForageCut(fragment, worker.getUUID(), level.getGameTime(),
                plant.immutable(), worker.blockPosition().immutable()));
    }

    /** Called only by StoreFoodGoal after the physical bed accepted this still-held fragment. */
    public void witnessedPhysicalDeposit(ServerLevel level, BlockPos bed, AbstractAntEntity worker, ItemStack piece) {
        if (sample == null || sample.tracing == null || sample.witnessed != null || piece.getCount() != 1) return;
        UUID fragment = traceFragment(piece);
        if (fragment == null) return;
        var cut = sample.tracing.get(fragment);
        if (cut == null || !cut.worker().equals(worker.getUUID()) || level.getGameTime() < cut.tick()
                || !colony.nest().getGardenCells(level).contains(bed)) return;
        sample.witnessed = new ForageReceipt(cut, level.getGameTime(), bed.immutable(), worker.blockPosition().immutable());
        sample.tracing.clear();
    }

    private static @Nullable UUID traceFragment(ItemStack piece) {
        var data = piece.get(DataComponents.CUSTOM_DATA);
        if (data == null || !data.contains(TRACE_FRAGMENT)) return null;
        var tag = data.copyTag();
        return tag.hasUUID(TRACE_FRAGMENT) ? tag.getUUID(TRACE_FRAGMENT) : null;
    }

    // Stack data survives chunk saves and prevents merging with a player's identical unmarked item.
    private static final String PLOT_OWNER = "antcolonies:plot_owner";

    public ItemStack forDrop(ItemStack load) {
        if (!load.is(food().pieceItem())) return load;
        if (processor() != null || traceFragment(load) != null || firstFragment(load) != null) {
            var loose = load.copy();
            CustomData.update(DataComponents.CUSTOM_DATA, loose, tag -> {
                tag.remove(CUT_OWNER);
                tag.remove(TRACE_FRAGMENT); // a dropped item is not a matched cut→same carrier→garden observation
                if (tag.hasUUID(FIRST_FRAGMENT)) tag.putBoolean(FIRST_WAS_LOOSE, true);
            });
            load = loose;
        }
        if (colony.foodMap().surveyRadius() == 0) return load;
        var drop = load.copy();
        CustomData.update(DataComponents.CUSTOM_DATA, drop, tag -> tag.putUUID(PLOT_OWNER, colony.getId()));
        return drop;
    }

    @Nullable
    public static UUID plotOwner(ItemStack stack) {
        var data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) return null;
        var tag = data.copyTag();
        return tag.hasUUID(PLOT_OWNER) ? tag.getUUID(PLOT_OWNER) : null;
    }

    /**
     * An ant puts its seed down at {@code spot} in the food store: the heap there grows by one layer (or a new heap
     * starts) and the colony counts one more food. False if that spot is full (the ant looks for another).
     */
    public boolean depositSeed(Level level, BlockPos spot) {
        return depositSeed(level, spot, false);
    }

    /** As above; {@code rich}: the seed is a rich one (pumpkin), which the mill keeps for the queen's rich bread. */
    public boolean depositSeed(Level level, BlockPos spot, boolean rich) {
        return deposit(level, spot, rich, false);
    }

    /** Receipt for one carried fragment. Direct depositSeed calls (including fresh bodies) remain unmarked. */
    public boolean depositCarried(Level level, BlockPos spot, ItemStack load) {
        return depositCarried(level, spot, load, null, 0);
    }

    /** The native goal keeps the real cargo until the supported physical write has succeeded. */
    public boolean depositCarried(Level level, BlockPos spot, ItemStack load, @Nullable AbstractAntEntity packer, long chewedFor) {
        Processing hook = processor();
        if (hook == null) return depositSeed(level, spot, load.is(ModTags.RICH_SEEDS));
        if (load.getCount() != 1 || (colony.nest().phase6Cathedral()
                ? !colony.nest().phase6RouteStillClear(level, spot)
                    || !colony.nest().phase6StructuralGardenCells(level).contains(spot)
                : !colony.nest().getFoodStoreCells(level).contains(spot))) return false;
        var data = load.get(DataComponents.CUSTOM_DATA);
        var tag = data == null ? null : data.copyTag();
        boolean cut = load.is(food().pieceItem()) && tag != null && tag.hasUUID(CUT_OWNER)
                && colony.getId().equals(tag.getUUID(CUT_OWNER));
        FirstLayer first = null;
        if (level instanceof ServerLevel server) {
            if (spentFirstFragment(server, load)) return false;
            if (hook.needsPhysicalFirstLayer(server)) {
                UUID fragment = eligibleFirstFragment(load);
                if (fragment == null || packer == null || chewedFor < 20 || !cut || !packer.isCarryingSeed()
                        || !ItemStack.isSameItemSameComponents(load, packer.getCarriedSeed())) return false;
                first = hook.beginFirstLayer(server, spot, packer, fragment, chewedFor);
                if (first == null) return false;
            }
        }
        boolean accepted = deposit(level, spot, load.is(ModTags.RICH_SEEDS), cut, first);
        if (accepted && hook.processing() && sample != null) sample.processed++;
        return accepted;
    }

    private boolean deposit(Level level, BlockPos spot, boolean rich, boolean cut) {
        return deposit(level, spot, rich, cut, null);
    }

    private boolean deposit(Level level, BlockPos spot, boolean rich, boolean cut, @Nullable FirstLayer first) {
        if (!addLayerAt(level, spot, cut, first)) {
            return false;
        }
        countIn(rich);
        if (sample != null) sample.deposits++;
        if (level instanceof net.minecraft.server.level.ServerLevel server) {
            food().pileBlock().laid(server, spot); // (fresh comb: a squelch and a few specks)
        }
        return true;
    }

    /**
     * One layer off the heap at {@code pile} (whose state is {@code state}): fungus comb off its bottom, an old one
     * first. A heap that ages eaten right down leaves no block, and what grew on it (fungus nodules) goes with it
     * ({@link ColonyNews#HEAP_GONE}).
     */
    private void takeOneLayer(Level level, BlockPos pile, BlockState state) {
        SeedPileBlock heap = (SeedPileBlock) state.getBlock();
        BlockState less = heap.oneLayerLess(state);
        level.setBlock(pile, less, 3);
        var hook = processor();
        if (hook != null) hook.layerChanged(pile, state, less, false);
        if (less.isAir() && heap.ages()) {
            if (level instanceof ServerLevel server) {
                colony.news().tell(server, ColonyNews.HEAP_GONE, new ColonyNews.HeapGone(pile, heap.growthOn(state)));
            }
        }
    }

    /**
     * The heap at {@code spot} grows by one layer (or a new one starts), without counting it: for a piece already
     * counted (see {@link NestLedger}). False if that spot is full, or an egg or a young one lies there. Anyone standing
     * in the cell is lifted onto the new layer, never left sunk in the heap (docs/BUGS.md 48).
     */
    boolean addLayerAt(Level level, BlockPos spot) {
        return addLayerAt(level, spot, false, null);
    }

    private boolean addLayerAt(Level level, BlockPos spot, boolean cut, @Nullable FirstLayer first) {
        if (first == null && needsPhysicalFirstLayer(level)) return false;
        BlockState state = level.getBlockState(spot);
        SeedPileBlock pile = food().pileBlock();
        if (colony.brood().getBroodCells(level).contains(spot)) {
            return false; // an egg or a young one was put there meanwhile: the heap would bury it
        }
        if (!holds(level, spot, pile)) {
            return false; // no floor that holds a heap (its floor dug away or never solid): a heap there falls apart at once (docs/BUGS.md 95)
        }
        if (state.isAir()) {
            // The first physical placement is the only opportunity to establish reset provenance.
            // Growth on an existing bed must never adopt a replacement under the same position.
            var structure = colony.getId().version() == 8 && colony.royalLineage().map(r -> r.birth() == null).orElse(false)
                    ? colony.hooks().first(ColonyHooks.STRUCTURE) : null;
            if (structure != null) {
                if (!structure.placeGardenBed(level, spot, pile.newHeap())) return false;
            } else level.setBlock(spot, pile.newHeap(), 3);
        } else if (state.is(pile) && state.getValue(SeedPileBlock.LAYERS) < pile.maxLayers()) {
            level.setBlock(spot, pile.oneLayerMore(state), 3); // (fungus comb: the new layer goes on top, fresh)
        } else {
            return false;
        }
        if (!level.getBlockState(spot).is(pile)) {
            return false; // the heap did not stay (a block update round it took it away): nothing was put down (docs/BUGS.md 95)
        }
        if (first != null && !first.physicallyCreated(state, level.getBlockState(spot))) {
            // Only the exact just-created fresh heap can be rolled back. Never touch a replacement or a prior heap.
            if (state.isAir() && level.getBlockState(spot) == pile.newHeap()) level.setBlock(spot, state, 3);
            return false;
        }
        var hook = processor();
        if (hook != null) hook.layerChanged(spot, state, level.getBlockState(spot), cut);
        double top = spot.getY() + level.getBlockState(spot).getCollisionShape(level, spot).max(net.minecraft.core.Direction.Axis.Y);
        for (net.minecraft.world.entity.LivingEntity living : level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, new AABB(spot))) {
            if (living.getBoundingBox().minY < top) {
                NestWalls.liftOnto(level, living, spot, top);
            }
        }
        return true;
    }

    /**
     * Whether a heap at {@code pos} would stand: the floor under it is solid on top. A heap on a floor that is not
     * (a cell whose floor was dug away by a block change that told nobody, or a half comb under it) is taken away by
     * the game at the next block update round it; laying on it crashed the game (docs/BUGS.md 95).
     */
    private static boolean holds(Level level, BlockPos pos, SeedPileBlock pile) {
        return pile.newHeap().canSurvive(level, pos);
    }

    /** One more piece in the store, counted now; its layer is put down later (see {@link NestLedger}). */
    void countIn(boolean rich) {
        food++;
        hadFood = true;
        if (rich) {
            richSeeds++;
        }
    }

    /**
     * The heaps a layer can be taken off without counting it (for a piece already taken out of the count, see
     * {@link NestLedger}): every seed heap; fungus comb only where it has an old layer (the old workers eat old comb,
     * from the bottom), and never under an egg or a nymph lying on it.
     */
    List<BlockPos> layersToTake(Level level) {
        List<BlockPos> heaps = new ArrayList<>();
        SeedPileBlock pile = food().pileBlock();
        boolean ages = pile.ages();
        Set<BlockPos> young = ages ? colony.brood().getBroodCells(level) : Set.of();
        for (BlockPos pos : colony.nest().getFoodStoreCells(level)) {
            BlockState state = level.getBlockState(pos);
            if (state.is(pile) && (!ages || pile.hasLayerToTake(state) && !young.contains(pos))) {
                heaps.add(pos);
            }
        }
        return heaps;
    }

    /** One layer comes off the heap at {@code pile}, without counting it (see {@link #layersToTake}). */
    boolean removeLayerAt(Level level, BlockPos pile) {
        BlockState state = level.getBlockState(pile);
        if (!state.is(food().pileBlock())) {
            return false;
        }
        takeOneLayer(level, pile, state);
        return true;
    }

    /**
     * A piece is taken out of the count (by the numbers: a meal, or a seed for the mill); its layer comes off a heap
     * later, out of sight ({@link NestLedger}). A rich seed if {@code wantRich} and there is one, or if only rich ones are
     * left. Returns whether it was a rich one. Call only while {@link #getFood} is above 0.
     */
    public boolean takeCounted(boolean wantRich) {
        richSeeds = Math.min(richSeeds, food);
        boolean rich = richSeeds > 0 && (wantRich || food <= richSeeds);
        food = Math.max(0, food - 1);
        if (rich) {
            richSeeds--;
        }
        colony.ledger().addStore(-1);
        return rich;
    }

    /** One of the colony's numbers eats a piece from the store (plain seeds first). False if the store is empty. */
    boolean eatForNumbers() {
        if (food <= 0) {
            return false;
        }
        takeCounted(false);
        seedsEaten++;
        return true;
    }

    /**
     * A worker takes one seed off the heap at {@code pile}: the heap gets a layer lower and the colony counts one food
     * less. Returns the seed (a pumpkin seed if it is a rich one, else the species' piece: a wheat seed), or an empty stack if the heap is
     * gone. A rich seed is taken if {@code wantRich} and the colony has one (or if every seed in the store is a rich one).
     */
    public ItemStack takeSeedAt(Level level, BlockPos pile, UUID ant, boolean wantRich) {
        BlockState state = level.getBlockState(pile);
        if (!state.is(food().pileBlock())) {
            return ItemStack.EMPTY;
        }
        takeOneLayer(level, pile, state);
        richSeeds = Math.min(richSeeds, food);
        boolean rich = richSeeds > 0 && (wantRich || food <= richSeeds);
        food = Math.max(0, food - 1);
        if (rich) {
            richSeeds--;
        }
        return rich ? new ItemStack(Items.PUMPKIN_SEEDS) : cutPiece();
    }

    /**
     * A heap a hungry worker can eat a piece of, or null if there is none: any seed heap; fungus comb only where it has
     * an old layer (see {@link #layersToTake}).
     */
    @Nullable
    public BlockPos findMealPile(Level level, RandomSource random) {
        List<BlockPos> piles = layersToTake(level);
        return piles.isEmpty() ? null : piles.get(random.nextInt(piles.size()));
    }

    /**
     * A hungry worker takes one raw seed off the heap at {@code pile} to eat it: plain seeds first (a rich one only if
     * nothing else is left); or a layer of old comb off the bottom of a comb. Returns the seed or piece, or an empty
     * stack if the heap is gone (or the comb has no old layer left).
     */
    public ItemStack eatSeedAt(Level level, BlockPos pile, UUID ant) {
        if (processor() != null && colony.ledger().storeTakenOff() > 0) return ItemStack.EMPTY;
        BlockState state = level.getBlockState(pile);
        if (state.getBlock() instanceof SeedPileBlock heap && heap.ages() && !heap.hasLayerToTake(state)) {
            return ItemStack.EMPTY;
        }
        ItemStack seed = takeSeedAt(level, pile, ant, false);
        if (!seed.isEmpty()) {
            seedsEaten++;
        }
        return seed;
    }

    void save(CompoundTag tag) {
        tag.putInt("food", food);
        tag.putInt("seedsEaten", seedsEaten);
        tag.putInt("richSeeds", richSeeds);
        tag.putBoolean("hadFood", hasHadFood());
        tag.putInt("seenRoom", seenRoom);
        CompoundTag clips = new CompoundTag();
        grassClips.forEach((pos, count) -> clips.putInt(Long.toString(pos.asLong()), count));
        tag.put("grassClips", clips);
    }

    void load(CompoundTag tag) {
        food = tag.getInt("food");
        seedsEaten = tag.getInt("seedsEaten");
        richSeeds = tag.getInt("richSeeds");
        hadFood = tag.contains("hadFood") ? tag.getBoolean("hadFood") : food > 0 || seedsEaten > 0; // (older saves)
        seenRoom = tag.getInt("seenRoom");
        CompoundTag clips = tag.getCompound("grassClips");
        for (String key : clips.getAllKeys()) {
            grassClips.put(BlockPos.of(Long.parseLong(key)), clips.getInt(key));
        }
    }
}

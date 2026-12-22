package com.antcolonies.colony;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.ColonyFrameworkMod;
import com.antcolonies.entity.AbstractAntEntity;
import com.antcolonies.species.SpeciesProfile;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/**
 * The food plants the colony knows of: a second small piece of the colony's food map (see "Smart foraging" in
 * CLAUDE.md; the first is {@link ForagingTrails}). Only for species whose profile has a {@code food.find_radius}
 * (termites); the others know every plant in their area at once, as before.
 *
 * <p>Once a second every worker of the colony looks round: a food plant within the find radius of a worker outside is
 * <b>found</b> by that worker. The finder itself may go for it at once, but the colony only <b>knows</b> it once the
 * finder is back inside the nest and has told the others (like real termites laying a trail home and recruiting
 * nestmates to a rich find). From then on any forager may go for it; foragers choose by worth (see
 * {@link FoodStore#findGrass}), so a hay bale draws a line of them. A plant that is used up or gone is forgotten. Known
 * plants are saved; trial colonies also save private discoveries by finder.
 *
 * <p>A species that searches alone ({@code food.search.alone}, the red harvester ant: real <i>Pogonomyrmex</i> do not
 * recruit nestmates to seeds) never tells: what a worker finds is its own, and it remembers it going inside (it goes
 * back out to cut it; its spot is kept apart, see {@link ForagerSpots}). The colony then knows no plant at all.
 */
public class FoodMap {
    /** How often (ticks) the workers look round. */
    private static final int LOOK_TICKS = 20;

    private final Colony colony;
    /** Plants the whole colony knows of. Saved. */
    private final Set<BlockPos> known = new HashSet<>();
    /** Plants a worker has found and not yet told the others of: worker -> plants. */
    private final Map<UUID, Set<BlockPos>> found = new HashMap<>();
    // Opt-in fork experiment. Outbound reservations remain temporary FoodStore claims.
    private static final int MAX_REPORTS = 32;
    private boolean investigations;
    private final Map<BlockPos, Set<UUID>> returning = new HashMap<>();
    private final Set<BlockPos> reports = new HashSet<>();
    private final Map<BlockPos, Integer> successes = new HashMap<>();

    // In a roofed observation plot the height map points at the player's viewing deck.
    // A positive radius selects the enclosure floor for scouting, not the deck or the world beyond.
    private int surveyRadius;

    public void enableInvestigationsForTests() {
        enableInvestigations();
    }

    private void enableInvestigations() {
        if (colony.version() != 1) throw new IllegalStateException("trial only");
        investigations = true;
    }

    public void enableTrialPlot(int radius) {
        if (radius <= 0 || radius > 32) throw new IllegalArgumentException("Invalid trial plot radius");
        enableInvestigations();
        surveyRadius = radius;
    }

    public int surveyRadius() {
        return surveyRadius;
    }

    public boolean investigating(BlockPos plant) {
        return investigations && reports.contains(plant) && !confirmed(plant);
    }

    public boolean hasPrivateDiscovery(UUID worker) {
        return found.containsKey(worker);
    }

    /** A non-cutter with news cannot collect it. Let the normal homeward goal take over, even on a fixed night. */
    public boolean needsToReport(AbstractAntEntity worker) {
        return surveyRadius > 0 && hasPrivateDiscovery(worker.getUUID()) && !worker.hasFullMandibles()
                && worker instanceof Population.WorkerForms forms && !forms.secondWorkerForm();
    }

    public boolean confirmed(BlockPos plant) {
        return successfulReturns(plant) > 0;
    }

    public int successfulReturns(BlockPos plant) {
        return successes.getOrDefault(plant, 0);
    }

    public boolean investigationsEnabled() {
        return investigations;
    }

    int cutterPlaces(ServerLevel level, BlockPos plant, @Nullable UUID worker, int places) {
        if (!investigations) return places;
        if (worker == null || !(level.getEntity(worker) instanceof Population.WorkerForms form)
                || !form.secondWorkerForm()) return 0;
        if (!reports.contains(plant)) {
            // Independent finders know only their own discovery. Share one outbound
            // place without telling the rest of the colony where the plant is.
            if (known.contains(plant)) return places;
            return reports.size() < MAX_REPORTS ? Math.min(places, 1) : 0;
        }
        // A loaded worker holds its place until it gets home, even after releasing the plant claim.
        int walkingHome = returning.getOrDefault(plant, Set.of()).size();
        return Math.min(places, 1 + successfulReturns(plant) - walkingHome);
    }

    void cutForInvestigation(BlockPos plant, UUID worker) {
        if (!investigations) return;
        if (!known.contains(plant) && found.getOrDefault(worker, Set.of()).contains(plant)
                && reports.size() < MAX_REPORTS) reports.add(plant.immutable());
        if (reports.contains(plant)) returning.computeIfAbsent(plant, key -> new HashSet<>()).add(worker);
    }

    void endReport(BlockPos plant) {
        if (!investigations) return;
        reports.remove(plant);
        returning.remove(plant);
        successes.remove(plant);
    }

    // A cut keeps the patch occupied until the actual cutter reaches the nest.
    public void checkReturn(ServerLevel level, AbstractAntEntity ant) {
        if (returning.isEmpty() || !colony.getId().equals(ant.getColonyId())) return;
        var it = returning.entrySet().iterator();
        while (it.hasNext()) {
            var entry = it.next();
            if (!entry.getValue().contains(ant.getUUID())) continue;
            if (ant.isCarryingSeed()) {
                if (!colony.nest().isInside(level, ant.blockPosition())) continue;
                var plant = entry.getKey();
                if (LandReady.at(level, plant) && colony.food().isFoodPlant(level.getBlockState(plant))
                        && ant instanceof Population.WorkerForms form && form.secondWorkerForm()) {
                    // StoreFoodGoal can observe arrival before the next colony scan.
                    // Publish only this source and leave unrelated discoveries private.
                    known.add(plant);
                    var news = found.get(ant.getUUID());
                    if (news != null && news.remove(plant) && news.isEmpty()) found.remove(ant.getUUID());
                    successes.merge(plant, 1, Integer::sum);
                }
            }
            entry.getValue().remove(ant.getUUID());
            if (entry.getValue().isEmpty()) it.remove();
            ColonyManager.get(level).markChanged();
        }
    }

    private long lookedAt = Long.MIN_VALUE;
    /** In the game tests: scouts only go to spots in this box (the test's arena), and only plants in it are gone for. */
    @Nullable
    private AABB testArea;

    FoodMap(Colony colony) {
        this.colony = colony;
    }

    private SpeciesProfile.FoodNumbers food() {
        return colony.profile().food();
    }

    /** Whether this colony finds its food by looking (its profile has a find radius); otherwise it knows every plant. */
    public boolean findsByLooking() {
        return food().findRadius() > 0;
    }

    /** Whether this worker may go for the plant: the colony knows it, or the worker found it itself. */
    public boolean knows(BlockPos plant, @Nullable UUID worker) {
        if (investigations && worker == null && reports.contains(plant) && !confirmed(plant)) return false;
        if (testArea != null && !testArea.contains(plant.getCenter())) {
            return false; // (a game test: only the food in its own arena, not the tests' next door)
        }
        if (!findsByLooking() || known.contains(plant)) {
            return true;
        }
        Set<BlockPos> own = worker == null ? null : found.get(worker);
        return own != null && own.contains(plant);
    }

    /** The colony now knows this plant (a forager came across it while the colony was away, termites underground step 4). */
    public void learn(BlockPos plant) {
        known.add(plant.immutable());
    }

    /** The plants the whole colony knows of (for the plant scan, which looks round them). */
    public java.util.Collection<BlockPos> knownPlants() {
        return java.util.Collections.unmodifiableSet(known);
    }

    /** How many plants the whole colony knows of. */
    public int knownCount() {
        return known.size();
    }

    /** Whether the whole colony knows this plant (not counting what a worker found and has not told yet). For tests. */
    public boolean isKnown(BlockPos plant) {
        return known.contains(plant);
    }

    /** Whether some worker has found this plant and not yet told the others. For tests. */
    public boolean isFoundButUntold(BlockPos plant) {
        return found.values().stream().anyMatch(plants -> plants.contains(plant));
    }

    /**
     * Once a second (called by the queen): every worker outside finds the food plants within the find radius, and every
     * worker inside tells the colony of the plants it found. Plants that are used up or gone are forgotten.
     */
    public void tick(ServerLevel level) {
        if (!findsByLooking()) {
            return;
        }
        long now = level.getGameTime();
        if (lookedAt != Long.MIN_VALUE && now - lookedAt < LOOK_TICKS && now >= lookedAt) {
            return;
        }
        lookedAt = now;
        List<BlockPos> plants = colony.food().plants(level);
        Set<BlockPos> stillPlants = new HashSet<>(plants);
        known.removeIf(plant -> LandReady.at(level, plant) && !stillPlants.contains(plant) && !colony.food().isFoodPlant(level.getBlockState(plant)));
        if (investigations) {
            // A privately discovered cut is tracked across saves but remains
            // unknown to the colony until its carrier actually comes home.
            reports.removeIf(plant -> !known.contains(plant) && (!returning.containsKey(plant)
                    || LandReady.at(level, plant) && !colony.food().isFoodPlant(level.getBlockState(plant))));
            returning.keySet().retainAll(reports);
            successes.keySet().retainAll(reports);
        }
        double see = food().findRadius();
        double reach = colony.searchReach() + 8.0;

        AABB area = new AABB(colony.getCenter()).inflate(reach, 24.0, reach);
        Set<UUID> seen = new HashSet<>();
        for (AbstractAntEntity ant : level.getEntitiesOfClass(AbstractAntEntity.class, area,
                ant -> ant.isAlive() && ant.isColonyWorker() && colony.getId().equals(ant.getColonyId()))) {
            UUID id = ant.getUUID();
            seen.add(id);
            if (investigations) checkReturn(level, ant);
            BlockPos at = ant.blockPosition();
            if (colony.nest().isInside(level, at)) {
                // Inside it feels the food it touches (the wood over a feeding gallery, round a mud cast) and tells of
                // it at once: real termites follow the wood from inside, block after block up a dead trunk (the user's
                // ask, 2026-10-19: before, they ate the first blocks and stopped, knowing of no more by day).
                // (in reach: the 26 cells round it, where it can nibble from where it stands)
                for (BlockPos touched : BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, 1, 1))) {
                    if (!known.contains(touched) && (testArea == null || testArea.contains(touched.getCenter()))
                            && colony.food().isFoodPlant(level.getBlockState(touched))) {
                        known.add(touched.immutable());
                    }
                }
                Set<BlockPos> news = found.remove(id);
                if (news != null) {
                    if (colony.version() == 1) {
                        ColonyManager.get(level).markChanged();
                    }
                    news.removeIf(plant -> LandReady.at(level, plant) && !colony.food().isFoodPlant(level.getBlockState(plant)));
                    if (!news.isEmpty()) {
                        publish(news);
                        ColonyFrameworkMod.LOGGER.debug("[food] {} told the colony of {} plants", id, news.size());
                    }
                }
                continue;
            }
            // Only the present finder can notice a source vanished. A missing chunk or
            // a scan elsewhere says nothing about what that worker has learned.
            Set<BlockPos> privatePlants = colony.version() == 1 ? found.get(id) : null;
            if (privatePlants != null && privatePlants.removeIf(plant -> plant.distSqr(at) <= see * see
                    && LandReady.at(level, plant) && !colony.food().isFoodPlant(level.getBlockState(plant)))) {
                if (privatePlants.isEmpty()) {
                    found.remove(id);
                }
                ColonyManager.get(level).markChanged();
            }
            for (BlockPos plant : plants) {
                // (The distance first: three subtractions, against a look-up in the known plants for each of some
                // thousands of plants for each worker outside, once a second; review R1-11.)
                if (plant.distSqr(at) <= see * see && !known.contains(plant)) {
                    // The five-second plant cache can still contain a harvested block.
                    if (colony.version() == 1 && ((privatePlants != null && privatePlants.contains(plant))
                            || !LandReady.at(level, plant)
                            || !colony.food().isFoodPlant(level.getBlockState(plant)))) {
                        continue;
                    }
                    if (found.computeIfAbsent(id, key -> new HashSet<>()).add(plant) && colony.version() == 1) {
                        ColonyManager.get(level).markChanged();
                    }
                }
            }
        }
        if (colony.version() != 1) {
            found.keySet().retainAll(seen);
        }
    }

    // A scan misses workers travelling underground or in unloaded chunks.
    public boolean pendingReturn(UUID worker, boolean carriesFood) {
        return colony.version() == 1 && (carriesFood || found.containsKey(worker));
    }

    public void lostFinder(UUID worker) {
        if (colony.version() == 1) {
            found.remove(worker);
            releaseCutter(worker);
        }
    }

    void releaseCutter(UUID worker) {
        if (!returning.isEmpty()) returning.values().removeIf(ids -> ids.remove(worker) && ids.isEmpty());
    }

    private void publish(Set<BlockPos> news) {
        if (!investigations) {
            known.addAll(news);
            return;
        }
        for (var plant : news) {
            if (reports.size() >= MAX_REPORTS) break;
            if (known.add(plant)) reports.add(plant);
        }
    }

    /** A worker went into the colony's numbers (it is home, see {@link Population}): it tells the colony of what it found. */
    void wentHome(UUID worker) {
        Set<BlockPos> news = found.remove(worker);
        if (news != null) publish(news);
        releaseCutter(worker);
    }

    /** The plant is used up (by the numbers, maybe in unloaded land): the colony forgets it. */
    void forget(BlockPos plant) {
        known.remove(plant);
        endReport(plant);
    }

    /** Whether a scout may go to this spot (always, except in a game test: only in its arena). */
    public boolean mayScout(BlockPos spot) {
        return testArea == null || testArea.contains(spot.getCenter());
    }

    /** The colony knows this plant at once, as if a worker had found it and told of it. For the game tests. */
    public void knowForTests(BlockPos plant) {
        known.add(plant.immutable());
    }

    /** Scouts of this colony only go to spots in this box, and its foragers only go for plants in it. For the game tests. */
    public void setTestArea(@Nullable AABB area) {
        testArea = area;
    }

    /** For the colony list: " | knows 12 food plants (3 found, not yet told)", or empty for a species that knows them all. */
    public String describe() {
        if (!findsByLooking()) {
            return "";
        }
        int untold = 0;

        for (Set<BlockPos> plants : found.values()) {
            untold += plants.size();
        }
        return " | knows " + known.size() + " food plants" + (untold > 0 ? " (" + untold + " found, not yet told)" : "");
    }

    void save(CompoundTag tag) {
        if (colony.version() == 1 && !found.isEmpty()) {
            ListTag pending = new ListTag();
            found.forEach((id, plants) -> {
                CompoundTag entry = new CompoundTag();
                entry.putUUID("finder", id);
                entry.putLongArray("plants", plants.stream().mapToLong(BlockPos::asLong).toArray());
                pending.add(entry);
            });
            tag.put("pendingFinds", pending);
        }
        if (investigations) {
            ListTag rows = new ListTag();
            for (var plant : reports) {
                CompoundTag row = new CompoundTag();
                row.putLong("plant", plant.asLong());
                if (confirmed(plant)) row.putInt("returns", successfulReturns(plant));
                if (returning.containsKey(plant)) {
                    var ids = returning.get(plant);
                    if (ids.size() == 1) row.putUUID("cutter", ids.iterator().next());
                    else {
                        ListTag cutters = new ListTag();
                        for (UUID id : ids) cutters.add(net.minecraft.nbt.NbtUtils.createUUID(id));
                        row.put("cutters", cutters);
                    }
                }
                rows.add(row);
            }
            tag.put("trialInvestigations", rows);
            if (surveyRadius > 0) tag.putInt("trialSurveyRadius", surveyRadius);
        }
        tag.put("knownFood", new LongArrayTag(known.stream().mapToLong(BlockPos::asLong).toArray()));
    }

    void load(CompoundTag tag) {
        known.clear();
        found.clear();
        reports.clear();
        returning.clear();
        successes.clear();
        investigations = colony.version() == 1 && tag.contains("trialInvestigations", Tag.TAG_LIST);
        int radius = tag.getInt("trialSurveyRadius");
        surveyRadius = investigations && radius > 0 && radius <= 32 ? radius : 0;
        if (investigations) {
            var rows = tag.getList("trialInvestigations", Tag.TAG_COMPOUND);
            for (int i = 0; i < rows.size(); i++) {
                var row = rows.getCompound(i);
                var plant = BlockPos.of(row.getLong("plant"));
                reports.add(plant);
                int count = row.getBoolean("confirmed") ? 1 : row.getInt("returns");
                if (count > 0) successes.put(plant, count);
                if (row.hasUUID("cutter")) cutForInvestigation(plant, row.getUUID("cutter"));
                for (var id : row.getList("cutters", Tag.TAG_INT_ARRAY))
                    cutForInvestigation(plant, net.minecraft.nbt.NbtUtils.loadUUID(id));
            }
        }
        if (colony.version() == 1) {
            ListTag pending = tag.getList("pendingFinds", Tag.TAG_COMPOUND);
            for (int i = 0; i < pending.size(); i++) {
                CompoundTag entry = pending.getCompound(i);
                UUID id = entry.getUUID("finder");
                for (long pos : entry.getLongArray("plants")) {
                    found.computeIfAbsent(id, key -> new HashSet<>()).add(BlockPos.of(pos));
                }
            }
        }
        if (tag.contains("knownFood", Tag.TAG_LONG_ARRAY)) {
            for (long pos : tag.getLongArray("knownFood")) {
                known.add(BlockPos.of(pos));
            }
        }
    }
}

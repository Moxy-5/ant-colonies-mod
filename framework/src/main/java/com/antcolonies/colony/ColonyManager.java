package com.antcolonies.colony;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;


import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Keeps every colony in one dimension. This is a SavedData, so Minecraft writes it into the
 * world save and loads it back automatically.
 */
public class ColonyManager extends SavedData {
    // The save file keeps its name from before the split (step S6, my pick 3 in docs/plans/mod-split.md).
    private static final String DATA_NAME = "antcolonies_colonies";

    private final Map<UUID, Colony> colonies = new LinkedHashMap<>();

    // Derived from immutable daughter anchors, including preserved unread outer records. A negative
    // capability only: a conflicting earlier parent cannot recycle a founder. Never authorizes deletion,
    // care or publication. No chunk reads, no scan at tick time, and no new independently saved history.
    private record Founder(UUID natal, UUID member) {}
    private final java.util.Set<Founder> publishedFounders = new java.util.HashSet<>();

    private void rememberBirth(@Nullable RoyalLineage.BirthOrigin birth) {
        if (birth == null) return;
        publishedFounders.add(new Founder(birth.queenNatal(), birth.queenMember()));
        publishedFounders.add(new Founder(birth.kingNatal(), birth.kingMember()));
    }

    public boolean recordsFounder(UUID natal, UUID member) {
        return !publishedFounders.isEmpty() && publishedFounders.contains(new Founder(natal, member));
    }

    /**
     * Saved colonies that could not be read when the world was opened (its species' mod gone, a word in its record this
     * version does not know), kept as they were and written back untouched, so nothing is lost and one bad record
     * never costs the others (review R1-30, R1-42: before, one throw emptied the whole list).
     */
    private final java.util.List<CompoundTag> unread = new java.util.ArrayList<>();
    /**
     * Review R5-24: the colonies that died out while away (saved). Their insects frozen in land not loaded (a starved
     * queen in her room, a worker folded into the numbers that died as one) leave the world when that land loads, rather
     * than waking up with no colony (a queen with none founds a new one).
     */
    private final java.util.Set<UUID> endedAway = new java.util.HashSet<>();

    // Keep invalid entries in their original positions; only independently valid, non-conflicting IDs act.
    private @Nullable Tag originalEndings, extraEndings;
    private final java.util.Set<UUID> loadedEndings = new java.util.HashSet<>();

    /** Only a negative capability. Even a future manager row with no loaded body reserves its known center. */
    public boolean unreadCenterWithin(net.minecraft.world.phys.AABB bounds) {
        return unread.stream().anyMatch(tag -> tag.contains("center", Tag.TAG_LONG)
                && bounds.contains(BlockPos.of(tag.getLong("center")).getCenter()));
    }

    /** Parent records can veto inferred retirement but cannot confer authority. Daughters have a separate
     * exact birth-anchor test, including for a malformed or foreign natal family. */
    public boolean hasParentRecord(UUID id) {
        var active = colonies.get(id);
        if (active != null) return active.royalLineage().map(r -> r.birth() == null).orElse(false);
        return unread.stream().anyMatch(t -> t.hasUUID("id") && id.equals(t.getUUID("id"))
                && !t.getCompound(RoyalLineage.KEY).contains("birth"));
    }

    public static ColonyManager get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(ColonyManager::new, (tag, registries) ->
                        ColonyManager.load(tag, registries, level.getGameTime()), null), DATA_NAME);
    }

    /** Create an isolated data object; no world registry, feeding, counts or colony tick can see it. */
    public @Nullable Colony stageSealedDaughter(ResourceLocation species, UUID id, UUID queen, BlockPos center, int version) {
        if (colonies.containsKey(id) || inactiveVersion(id) || endedAway(id)) return null;
        return Colony.newTrial(id, species, queen, center, version);
    }

    /** C1 has registered both inert founder bodies; C4's saved positive seal must still witness this birth. */
    public boolean publishSealedDaughter(ServerLevel level, Colony staged) {
        UUID id = staged.getId();
        var pair = staged.royalLineage().orElse(null);
        if (pair == null || pair.birth() == null || !level.getServer().isSameThread()
                || !staged.lineageClockValid(level.getGameTime()) || !staged.lineageBirthAllowed(level)
                || pair.birth().boundAt() != level.getGameTime() || colonies.containsKey(id)
                || inactiveVersion(id) || endedAway(id) || !level.isPositionEntityTicking(staged.getCenter())
                || !stagedRoyalExists(level, staged, pair.queen(), RoyalLineage.Role.QUEEN)
                || !stagedRoyalExists(level, staged, pair.king(), RoyalLineage.Role.KING)) return false;
        colonies.put(id, staged);
        rememberBirth(pair.birth());
        setDirty();
        return true;
    }

    private static boolean stagedRoyalExists(ServerLevel level, Colony colony, UUID id, RoyalLineage.Role role) {
        return level.getEntity(id) instanceof com.antcolonies.entity.AbstractAntEntity body
                && body.isAlive() && colony.getId().equals(body.getColonyId())
                && level.isPositionEntityTicking(body.blockPosition())
                && body instanceof RoyalLineage.Body stamped && stamped.servesRoyalHousehold(colony, role);
    }

    /** Explicitly opt in to a registered version at creation. Never replace an existing or unread colony. */
    public Colony createTrial(ResourceLocation species, UUID colonyId, UUID queenId, BlockPos center, int version) {
        if (colonies.containsKey(colonyId) || inactiveVersion(colonyId) || endedAway(colonyId)) {
            throw new IllegalArgumentException("Colony id already in use: " + colonyId);
        }
        Colony colony = Colony.newTrial(colonyId, species, queenId, center, version);
        colonies.put(colonyId, colony);
        setDirty();
        return colony;
    }

    public Colony createColony(ResourceLocation species, UUID queenId, BlockPos center) {
        return createColony(species, UUID.randomUUID(), queenId, center);
    }

    /** As above, with the colony's id chosen beforehand (a colony of new land whose nest was worked out ahead of it). */
    public Colony createColony(ResourceLocation species, UUID colonyId, UUID queenId, BlockPos center) {
        Colony colony = new Colony(colonyId, species, queenId, center);
        colonies.put(colony.getId(), colony);
        setDirty();
        return colony;
    }

    /**
     * A colony's queen has died. The colony carries on without her and dwindles (see {@link Colony#isQueenless}); if
     * nobody is left it ends at once.
     */
    public static void queenDied(ServerLevel level, UUID colonyId) {
        ColonyManager manager = get(level);
        Colony colony = manager.getColony(colonyId);
        if (colony == null || colony.royalLineage().isPresent()) {
            return; // the unkeyed legacy hook cannot report a Phase 8 death
        }
        if (colony.queenDied(level)) {
            manager.markChanged();
        } else {
            manager.colonyEnded(level, colony);
        }
    }

    /**
     * Once a second: every colony whose middle is loaded runs its own clock; a queenless one with nobody left is
     * abandoned. A colony whose middle is out of range lives on as numbers (the brain, part 2: {@link AwayLife#tickAway}).
     */
    public void tickColonies(ServerLevel level) {
        for (int slot = 0; slot < 20; slot++) {
            tickColonies(level, slot);
        }
    }

    /** Which of the second's 20 ticks this colony's brain runs on (spread by its id, the same every tick). */
    public static int tickSlot(Colony colony) {
        return Math.floorMod(colony.getId().hashCode(), 20);
    }

    /** The once-a-second tick of the colonies whose turn it is this tick of the second ({@link #tickSlot}). */
    public void tickColonies(ServerLevel level, int slot) {
        for (Colony colony : java.util.List.copyOf(colonies.values())) {
            if (!colony.lineageBirthAllowed(level)) continue;
            if (tickSlot(colony) != slot) {
                catchUpSlice(level, colony); // (the building owed from while away, a little every other tick)
                continue;
            }
            // (The stopwatch files each colony's brain time under where the colony is: far colonies' speed, 2026-11-09.)
            long started = System.nanoTime();
            if (!colony.away().isHere(level)) {
                String place = LandReady.at(level, colony.getCenter()) ? "far, land loaded" : "land not loaded";
                com.antcolonies.debug.Perf.colonyWhere(place);
                try {
                    colony.away().tickAway(level);
                } finally {
                    com.antcolonies.debug.Perf.colonyWhere(null);
                    com.antcolonies.debug.Perf.colony(place, System.nanoTime() - started);
                }
                if (colony.diedOutAway(level)) {
                    // Review R5-24 (and R1-27): ended now, not when a player next comes near: its dead nest is written
                    // down from the day it died, and nothing counts it as living meanwhile.
                    com.antcolonies.ColonyFrameworkMod.LOGGER.info("[colony] colony {} at {} has died out while away ({}); its nest is abandoned",
                            colony.getId(), colony.getCenter().toShortString(), place);
                    endedAway.add(colony.getId());
                    colonyEnded(level, colony);
                }
                continue;
            }
            if (colony.royalLineage().isEmpty() && !colony.isQueenless() && colony.getQueen(level) == null) {
                com.antcolonies.debug.Perf.colony("near, queen not loaded", System.nanoTime() - started);
                if (colony.queenLost(level)) {
                    com.antcolonies.ColonyFrameworkMod.LOGGER.info("[colony] colony {} at {}: its queen is nowhere in loaded land for {} ticks, she counts as dead",
                            colony.getId(), colony.getCenter().toShortString(), Colony.QUEEN_LOST_TICKS);
                    queenDied(level, colony.getId());
                }
                continue; // her part of the world is not loaded yet (or a game test has cleared her away)
            }
            colony.queenSeen();
            boolean lives;
            com.antcolonies.debug.Perf.colonyWhere("near");
            try {
                lives = colony.tick(level);
            } finally {
                com.antcolonies.debug.Perf.colonyWhere(null);
                com.antcolonies.debug.Perf.colony("near", System.nanoTime() - started);
            }
            if (!lives) {
                com.antcolonies.ColonyFrameworkMod.LOGGER.info("[colony] queenless colony {} at {} has died out; its nest is abandoned",
                        colony.getId(), colony.getCenter().toShortString());
                colonyEnded(level, colony);
            }
        }
    }

    /** A slice of a colony's catch-up after coming back ({@link AwayLife#catchUpSlice}), filed under its brain's away part. */
    private static void catchUpSlice(ServerLevel level, Colony colony) {
        if (!colony.away().catchingUp() || !colony.away().isHere(level) || !colony.isQueenless() && colony.getQueen(level) == null) {
            return;
        }
        long started = System.nanoTime();
        com.antcolonies.debug.Perf.colonyWhere("near");
        try {
            colony.away().catchUpSlice(level);
            com.antcolonies.debug.Perf.brainPart("away_life catch-up", System.nanoTime() - started);
        } finally {
            com.antcolonies.debug.Perf.colonyWhere(null);
            com.antcolonies.debug.Perf.colony("near", System.nanoTime() - started);
        }
    }

    /**
     * The colony has died out: its parts hear it first ({@link ColonyNews#COLONY_ENDED}, so a species can leave its
     * dead nest behind), then it is removed. Its nest stays in the ground.
     */
    public void colonyEnded(ServerLevel level, Colony colony) {
        if (colony.royalLineage().isPresent()) endedAway.add(colony.getId()); // a late stamped body cannot refound
        colony.news().tell(level, ColonyNews.COLONY_ENDED, new ColonyNews.ColonyEnded(colony.getId(), colony.getCenter()));
        removeColony(colony.getId());
    }

    /**
     * For testing (the command {@code /antcolonies kill}): the colony dies out at once, its insects, eggs, young and bodies
     * in loaded land gone (a real queenless colony dwindles over weeks).
     */
    public void kill(ServerLevel level, Colony colony) {
        java.util.List<net.minecraft.world.entity.Entity> members = new java.util.ArrayList<>();
        for (net.minecraft.world.entity.Entity entity : level.getAllEntities()) {
            if (colony.getId().equals(colonyOf(entity))) {
                members.add(entity);
            }
        }
        members.forEach(entity -> entity.remove(net.minecraft.world.entity.Entity.RemovalReason.DISCARDED));
        colonyEnded(level, colony);
    }

    /** The colony an insect, egg, larva or body belongs to, or null. */
    @Nullable
    public static UUID colonyOf(net.minecraft.world.entity.Entity entity) {
        if (entity instanceof com.antcolonies.entity.AbstractAntEntity ant) {
            return ant.getColonyId();
        } else if (entity instanceof com.antcolonies.entity.AntEggEntity egg) {
            return egg.getColonyId();
        } else if (entity instanceof com.antcolonies.entity.AntLarvaEntity larva) {
            return larva.getColonyId();
        } else if (entity instanceof com.antcolonies.entity.AntCorpseEntity corpse) {
            return corpse.getColonyId();
        }
        return null;
    }

    /**
     * Tests only: the game was saved and loaded again (the player quit and came back): this copy, loaded from the
     * colony's save, takes the place of the colony with its id.
     */
    public void replaceForTests(Colony copy) {
        colonies.put(copy.getId(), copy);
        copy.royalLineage().ifPresent(pair -> rememberBirth(pair.birth()));
        setDirty();
    }

    /** Review R5-24: whether the colony with this id died out while away (its insects frozen out there leave when they load). */
    public boolean endedAway(@Nullable UUID id) {
        return id != null && endedAway.contains(id);
    }

    public void removeColony(UUID id) {
        if (colonies.remove(id) != null) {
            setDirty();
        }
    }

    @Nullable
    public Colony getColony(UUID id) {
        return colonies.get(id);
    }

    /** The closest colony of this species whose center is within maxDistance blocks, or null. */
    @Nullable
    public Colony findNearest(BlockPos pos, double maxDistance, ResourceLocation species) {
        Colony best = null;
        double bestDist = maxDistance * maxDistance;
        for (Colony colony : colonies.values()) {
            if (!colony.getSpecies().equals(species) || colony.isQueenless()) {
                continue; // a new worker never joins a colony whose queen has died
            }
            double dist = colony.getCenter().distSqr(pos);
            if (dist <= bestDist) {
                bestDist = dist;
                best = colony;
            }
        }
        return best;
    }

    /** Call after changing a colony's numbers so the change gets saved. */
    public void markChanged() {
        setDirty();
    }

    public Collection<Colony> getColonies() {
        return Collections.unmodifiableCollection(colonies.values());
    }

    private static boolean endList(@Nullable Tag value) {
        return value instanceof ListTag list && (list.isEmpty() || list.getElementType() == Tag.TAG_INT_ARRAY);
    }

    /** The secondary storage can itself be malformed. Preserve it as opaque data on the first new
     * death, never interpret its payload as authority, and only append to our exact typed envelope. */
    private static boolean archivedEndings(@Nullable Tag value) {
        return value instanceof CompoundTag c && c.getAllKeys().equals(java.util.Set.of("version", "opaque", "ids"))
                && c.contains("version", Tag.TAG_INT) && c.getInt("version") == 1 && endList(c.get("ids"));
    }

    private static ListTag endRows(@Nullable Tag value, boolean extra) {
        if (extra && archivedEndings(value)) return ((CompoundTag) value).getList("ids", Tag.TAG_INT_ARRAY);
        return endList(value) ? (ListTag) value : new ListTag();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Colony colony : colonies.values()) {
            list.add(colony.save());
        }
        for (CompoundTag kept : unread) {
            list.add(kept.copy());
        }
        tag.put("colonies", list);
        boolean unsupported = originalEndings != null && !endList(originalEndings);
        Tag stored = unsupported ? extraEndings : originalEndings;
        ListTag previous = endRows(stored, unsupported);
        ListTag ended = previous.copy();
        for (UUID id : endedAway) {
            if (!loadedEndings.contains(id)) ended.add(net.minecraft.nbt.NbtUtils.createUUID(id));
        }
        if (unsupported) {
            tag.put("endedAway", originalEndings.copy());
            if (ended.size() == previous.size()) {
                if (stored != null) tag.put("endedAwayAdditional", stored.copy());
            } else if (stored == null || endList(stored)) {
                tag.put("endedAwayAdditional", ended);
            } else {
                CompoundTag archive = new CompoundTag();
                archive.putInt("version", 1);
                archive.put("opaque", archivedEndings(stored) ? ((CompoundTag) stored).get("opaque").copy() : stored.copy());
                archive.put("ids", ended);
                tag.put("endedAwayAdditional", archive);
            }
        } else {
            tag.put("endedAway", ended);
            if (extraEndings != null) tag.put("endedAwayAdditional", extraEndings.copy());
        }
        return tag;
    }

    private static ColonyManager load(CompoundTag tag, HolderLookup.Provider registries, long now) {
        ColonyManager manager = new ColonyManager();
        ListTag list = tag.getList("colonies", Tag.TAG_COMPOUND);
        // Reserve a claimed ID before constructing anything. A valid old duplicate must not claim a Phase 8
        // record's identity merely because it appeared first (or overwrite it because it appeared last).
        var occurrences = new java.util.HashMap<UUID, Integer>();
        var lineageIds = new java.util.HashSet<UUID>();
        for (int i = 0; i < list.size(); i++) {
            CompoundTag saved = list.getCompound(i);
            if (!saved.hasUUID("id")) continue;
            UUID id = saved.getUUID("id");
            occurrences.merge(id, 1, Integer::sum);
            if (claimsLineageIdentity(saved)) lineageIds.add(id);
            if (saved.contains(RoyalLineage.KEY, Tag.TAG_COMPOUND) && saved.contains("center", Tag.TAG_LONG)) {
                manager.rememberBirth(RoyalLineage.archivedBirth(saved.get(RoyalLineage.KEY), id, saved.getLong("center")));
            }
        }
        manager.originalEndings = tag.get("endedAway") == null ? null : tag.get("endedAway").copy();
        manager.extraEndings = tag.get("endedAwayAdditional") == null ? null : tag.get("endedAwayAdditional").copy();
        for (String key : java.util.List.of("endedAway", "endedAwayAdditional")) {
            for (Tag row : endRows(tag.get(key), key.equals("endedAwayAdditional"))) {
                if (!(row instanceof net.minecraft.nbt.IntArrayTag uuid) || uuid.size() != 4) continue;
                UUID id = net.minecraft.nbt.NbtUtils.loadUUID(uuid);
                manager.loadedEndings.add(id);
                if (!occurrences.containsKey(id)) manager.endedAway.add(id);
                else lineageIds.add(id);
            }
        }
        for (int i = 0; i < list.size(); i++) {
            CompoundTag saved = list.getCompound(i);
            if (saved.hasUUID("id")) {
                UUID id = saved.getUUID("id");
                if (manager.loadedEndings.contains(id) || lineageIds.contains(id) && occurrences.getOrDefault(id, 0) > 1) {
                    manager.unread.add(saved.copy());
                    continue;
                }
            }
            try {
                Colony colony = Colony.load(saved, now);
                manager.colonies.put(colony.getId(), colony);
            } catch (RuntimeException e) {
                manager.unread.add(saved.copy());
                com.antcolonies.ColonyFrameworkMod.LOGGER.error("[colony] a saved colony could not be read and is kept as it was (species {}, id {})",
                        saved.getString("species"), saved.hasUUID("id") ? saved.getUUID("id") : "?", e);
            }
        }
        return manager;
    }

    /** Tests only: a colony list read from a save, as when the world is opened. */
    public static ColonyManager loadForTests(CompoundTag tag) {
        return loadForTests(tag, Long.MAX_VALUE);
    }

    public static ColonyManager loadForTests(CompoundTag tag, long now) {
        return load(tag, null, now);
    }

    /** Exact immutable daughter identity for retaining a body, never for giving it a live colony. */
    public @Nullable RoyalLineage.BirthOrigin knownDaughterBirth(UUID id, ResourceLocation species, int version) {
        Colony current = colonies.get(id);
        if (current != null) return current.getSpecies().equals(species) && current.version() == version
                ? current.royalLineage().map(RoyalLineage::birth).orElse(null) : null;
        RoyalLineage.BirthOrigin result = null;
        for (CompoundTag raw : unread) {
            if (!raw.hasUUID("id") || !id.equals(raw.getUUID("id"))) continue;
            if (!raw.getString("species").equals(species.toString()) || !raw.contains(Colony.VERSION_KEY, Tag.TAG_INT)
                    || raw.getInt(Colony.VERSION_KEY) != version || !raw.contains("center", Tag.TAG_LONG)) return null;
            var exact = RoyalLineage.archivedBirth(raw.get(RoyalLineage.KEY), id, raw.getLong("center"));
            if (exact == null || result != null && !result.equals(exact)) return null;
            result = exact;
        }
        return result;
    }

    /** A valid preserved birth reserves its physical site, but cannot activate or issue new bodies. */
    public boolean hasUnreadDaughterAt(ResourceLocation species, int version, BlockPos site, @Nullable UUID except) {
        long pos = site.asLong();
        for (CompoundTag raw : unread) {
            if (!raw.hasUUID("id") || !raw.contains("center", Tag.TAG_LONG) || raw.getLong("center") != pos
                    || !raw.getString("species").equals(species.toString())
                    || !raw.contains(Colony.VERSION_KEY, Tag.TAG_INT) || raw.getInt(Colony.VERSION_KEY) != version) continue;
            var id = raw.getUUID("id");
            if (!id.equals(except) && RoyalLineage.archivedBirth(raw.get(RoyalLineage.KEY), id, pos) != null) return true;
        }
        return false;
    }

    /** A queen must not found a replacement for a colony whose version we cannot run. */
    public boolean inactiveVersion(UUID id) {
        if (id == null || unread.isEmpty() || colonies.containsKey(id)) {
            return false;
        }
        for (CompoundTag tag : unread) {
            if (tag.hasUUID("id") && id.equals(tag.getUUID("id"))
                    && (loadedEndings.contains(id) || tag.contains(Colony.VERSION_KEY) || Nest.hasPhase6Record(tag) || Colony.hasPhase6MoundState(tag)
                    || tag.contains(Colony.PHASE7_DEFENSE_KEY) || claimsLineageIdentity(tag))) {
                return true;
            }
        }
        return false;
    }

    private static boolean claimsLineageIdentity(CompoundTag tag) {
        return Colony.hasRoyalLineageState(tag)
                || hasProtectedLineageBrood(tag.getList("youngInside", Tag.TAG_COMPOUND))
                || hasProtectedLineageBrood(tag.getList("carriedEggs", Tag.TAG_COMPOUND))
                || hasProtectedLineageBrood(tag.getCompound("away").getList("frozen", Tag.TAG_COMPOUND));
    }

    /** A protected trial name in an actual brood store still reserves the unread colony's identity. */
    private static boolean hasProtectedLineageBrood(ListTag rows) {
        for (int i = 0; i < rows.size(); i++) {
            if (LineageBrood.isProtectedSaveName(rows.getCompound(i).getString("workerPath"))) return true;
        }
        return false;
    }

    /** How many saved colonies could not be read and are kept as they were. */
    public int unreadCount() {
        return unread.size();
    }
}

package com.antcolonies.savanna.sandbox;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.colony.AwayLife;
import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.FoodStore;
import com.antcolonies.colony.LandReady;
import com.antcolonies.colony.LineageIssue;
import com.antcolonies.colony.RoyalLineage;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.SavannaSpecies;
import com.antcolonies.savanna.colony.DeadMounds;
import com.antcolonies.savanna.colony.FoodCycle;
import com.antcolonies.savanna.colony.LarvalStage;
import com.antcolonies.savanna.colony.Phase7Trial;
import com.antcolonies.savanna.colony.Phase8Development;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.entity.MatabeleEntity;
import com.antcolonies.savanna.entity.TermiteSoldierEntity;
import com.antcolonies.savanna.entity.TermiteAlateEntity;
import com.antcolonies.savanna.entity.TermiteKingEntity;
import com.antcolonies.savanna.entity.TermiteQueenEntity;
import com.antcolonies.savanna.entity.TermiteWorkerEntity;
import com.antcolonies.savanna.registry.SavannaItems;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.Level;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * One experiment in this dimension's save. The manager, not this index, owns all
 * biological state. The layout is deterministic; bump FORMAT if the footprint changes.
 */
@EventBusSubscriber(modid = SavannaMod.MODID)
public final class TermiteSandboxSession extends SavedData {
    private static final int FORMAT = 2;
    private static final int GROWTH_FORMAT = 3;
    private static final int OLD_DEFENSE_FORMAT = 4, DEFENSE_FORMAT = 5;
    private static final Set<String> LINEAGE_KEYS = Set.of(
            "format", "family", "kind", "colony", "origin", "min", "max", "retired", "lineage");
    private static final Set<String> HOUSEHOLD_KEYS = Set.of(
            "format", "family", "kind", "colony", "origin", "min", "max", "retired", "lineage", "households");
    private static final Set<String> FLIGHT_KEYS = Set.of("format", "family", "kind", "colony", "origin", "min", "max",
            "retired", "lineage", "households", "flight");
    private static final String DATA_NAME = "antcolonies_termite_sandbox";
    private static final SavedData.Factory<TermiteSandboxSession> FACTORY =
            new SavedData.Factory<>(TermiteSandboxSession::new, TermiteSandboxSession::load, null);

    private @Nullable Scene scene;
    private @Nullable Phase8Arena.Ownership lineage;
    private @Nullable Phase8FlightScene flight;
    private List<Phase8Household> households = List.of();
    private @Nullable Phase7PreyTrace.Capture preyCapture;
    private @Nullable Phase7PreyTrace.Receipt preyReceipt;
    private @Nullable CompoundTag unread;
    // A member can be saved in a distant chunk. Do not force-load the world to find it.
    // Format 1 used unrelated random IDs. Keep those tombstones for old unloaded members.
    private final Set<UUID> retired = new java.util.LinkedHashSet<>();
    private static final int MAX_RESET_PARENTS = 4096;
    private final Phase8RetiredAlates retiredHomeBodies = new Phase8RetiredAlates();
    // New IDs are UUIDv8 with a per-save suffix and a random prefix. Only the active scene's registered IDs
    // are live. Never evict an old ID on a timer: a chunk can stay unloaded indefinitely.
    private long family = UUID.randomUUID().getLeastSignificantBits();

    UUID nextId() {
        long random = UUID.randomUUID().getMostSignificantBits();
        return new UUID((random & ~0xf000L) | 0x8000L, family);
    }

    private boolean inFamily(UUID id) {
        return id.version() == 8 && id.getLeastSignificantBits() == family;
    }

    boolean isRetired(UUID id) {
        return unread == null && (retired.contains(id)
                || inFamily(id) && !owns(id));
    }

    boolean owns(@Nullable UUID id) {
        return id != null && (lineage != null ? lineage.live(id) || flight != null && flight.recordedChild(id)
                : scene != null && scene.owns(id));
    }

    public java.util.List<UUID> lineageParents() {
        // Record getters only: opening an inspector must not run colony or encounter logic.
        if (lineage == null) return java.util.List.of();
        return lineage.secondParent == null ? java.util.List.of(lineage.firstParent)
                : java.util.List.of(lineage.firstParent, lineage.secondParent);
    }

    boolean lineageReserved(UUID id) { return lineage != null && lineage.reserved(id); }

    private static UUID owner(Entity entity, boolean includeDroppedPellets) {
        if (entity instanceof ItemEntity item) {
            if (item.getItem().is(SavannaItems.FORAGE.get())) return FoodStore.plotOwner(item.getItem());
            if (includeDroppedPellets) return AwayLife.phase6PelletOwner(item);
        }
        return ColonyManager.colonyOf(entity);
    }

    boolean rejectsRetiredEntity(Entity entity) {
        if (entity instanceof TermiteAlateEntity body)
            return unread == null && body.natal() != null && isRetired(body.natal()) && retiredHomeBodies.contains(body);
        UUID id = owner(entity, true);
        if (id == null || !isRetired(id)) return false;
        if (!inFamily(id)) return retired.contains(id);
        if (!(entity.level() instanceof ServerLevel level)) return false;
        var manager = ColonyManager.get(level);
        // Either save ordering is possible. An independent parent (even unread) is cause to hold,
        // not delete. matchesParent keeps it dormant until the exact arena is restored.
        if (manager.hasParentRecord(id)) return false;
        if (retired.contains(id)) {
            if (manager.knownDaughterBirth(id, SavannaSpecies.MACROTERMES, SavannaParts.TERMITE_TRIAL) != null)
                return true; // explicit historical daughter fence
            return entity instanceof ItemEntity || LineageIssue.matches(id, entity);
        }
        // Original daughter and pre-8 fences retain their separate positive controls.
        return !holdsTornDaughter(level, id);
    }

    private boolean holdsTornDaughter(ServerLevel level, UUID id) {
        if (!inFamily(id)) return false;
        var manager = ColonyManager.get(level);
        if (manager.endedAway(id)) return false;
        var birth = manager.knownDaughterBirth(id, SavannaSpecies.MACROTERMES, SavannaParts.TERMITE_TRIAL);
        if (birth == null || !birth.daughter().equals(id) || !inFamily(birth.arena())
                || !inFamily(birth.queenNatal()) || !inFamily(birth.kingNatal())
                || birth.plot() < 0 || birth.plot() >= Phase8Arena.PLOTS) return false;
        // If this file predates even the correct arena, it still has no authority to delete a
        // separately saved exact daughter. The existing birth-witness gate leaves it inactive.
        if (scene == null || !birth.arena().equals(scene.colonyId())) return true;
        return scene.kind().flight() && flight != null && lineage != null
                && birth.site() == Phase8Arena.plot(scene.origin(), birth.plot()).asLong()
                && lineageParents().contains(birth.queenNatal()) && lineageParents().contains(birth.kingNatal());
        // A temporarily newer saved clock is also an unresolved owner, not an instruction to discard its bodies.
    }

    TermiteSandboxSession() {}

    // Only newly created growth trials authorize a larger footprint and growth-format record.
    public enum Kind {
        FORK("fork", TermiteForkScene.ARM), FOUNDING("founding", TermiteFoundingScene.SURVEY),
        SHORTAGE("shortage", TermiteFoundingScene.SHORT_SURVEY),
        GROWTH_CONTROL("growth-control", TermiteGrowthScene.SURVEY),
        GROWTH_CATHEDRAL("growth-cathedral", TermiteGrowthScene.SURVEY),
        DEFENSE("defense", TermiteDefenseScene.SURVEY, Phase7Trial.Layout.TWO_ROUTE),
        DEFENSE_SINGLE("defense-single", TermiteDefenseScene.SURVEY, Phase7Trial.Layout.SINGLE_ROUTE),
        DEFENSE_EMPTY("defense-empty", TermiteDefenseScene.SURVEY, Phase7Trial.Layout.EMPTY_SITE),
        LINEAGE("lineage", 0), LINEAGE_PAIR("lineage-pair", 0),
        LINEAGE_FLIGHT("lineage-flight", 0), LINEAGE_FLIGHT_PAIR("lineage-flight-pair", 0);

        final String name;
        private final int survey;

        final @Nullable Phase7Trial.Layout defenseLayout;

        Kind(String name, int survey) {
            this(name, survey, null);
        }

        Kind(String name, int survey, @Nullable Phase7Trial.Layout defenseLayout) {
            this.name = name;
            this.survey = survey;
            this.defenseLayout = defenseLayout;
        }

        public boolean defense() { return defenseLayout != null; }
        public boolean lineage() { return this == LINEAGE || this == LINEAGE_PAIR || flight(); }
        public boolean flight() { return this == LINEAGE_FLIGHT || this == LINEAGE_FLIGHT_PAIR; }
        public boolean twoParents() { return this == LINEAGE_PAIR || this == LINEAGE_FLIGHT_PAIR; }
        public boolean growth() { return this == GROWTH_CONTROL || this == GROWTH_CATHEDRAL; }
    }

    public record Scene(UUID colonyId, BlockPos origin, Kind kind, @Nullable UUID matabeleId, boolean oldDefense) {
        public Scene(UUID colonyId, BlockPos origin, Kind kind, @Nullable UUID matabeleId) {
            this(colonyId, origin, kind, matabeleId, false);
        }

        public Scene(UUID colonyId, BlockPos origin, Kind kind) {
            this(colonyId, origin, kind, null);
        }

        public Scene(UUID colonyId, BlockPos origin) {
            this(colonyId, origin, Kind.FORK);
        }

        public Scene {
            origin = origin.immutable();
        }

        public BlockPos min() {
            if (kind.lineage()) return Phase8Arena.min(origin);
            if (oldDefense) return origin.offset(-12, -12, -12);
            return kind.defense() ? TermiteDefenseScene.min(origin)
                    : kind.growth() ? TermiteGrowthScene.min(origin) : TermiteForkScene.min(origin);
        }
        public BlockPos max() {
            if (kind.lineage()) return Phase8Arena.max(origin);
            if (oldDefense) return origin.offset(12, 5, 34);
            return kind.defense() ? TermiteDefenseScene.max(origin)
                    : kind.growth() ? TermiteGrowthScene.max(origin) : TermiteForkScene.max(origin);
        }
        public BlockPos observation() {
            if (kind.lineage()) return Phase8Arena.observation(origin);
            return kind.defense() ? TermiteDefenseScene.observation(origin)
                    : kind.growth() ? TermiteGrowthScene.observation(origin) : TermiteForkScene.observation(origin);
        }
        boolean owns(@Nullable UUID id) { return colonyId.equals(id) || matabeleId != null && matabeleId.equals(id); }
        public BlockPos patch(boolean left) { return TermiteForkScene.patch(origin, left); }
        public BlockPos route(boolean left) { return TermiteForkScene.route(origin, left); }
        public BlockPos alarm(boolean left) { return TermiteForkScene.alarm(origin, left); }

        AABB bounds() { return AABB.encapsulatingFullBlocks(min(), max()); }
    }

    public static TermiteSandboxSession get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, DATA_NAME);
    }

    public @Nullable Scene scene() {
        return scene;
    }

    private static boolean matches(Scene scene, Colony colony) {
        return scene.colonyId().equals(colony.getId()) && scene.origin().equals(colony.getCenter())
                && SavannaSpecies.MACROTERMES.equals(colony.getSpecies()) && colony.version() == SavannaParts.TERMITE_TRIAL
                && colony.foodMap().surveyRadius() == scene.kind().survey
                && (scene.kind().defense() ? Phase7Trial.layout(colony) == scene.kind().defenseLayout : !Phase7Trial.active(colony))
                && (scene.kind() != Kind.SHORTAGE || FoodCycle.active(colony))
                && (scene.kind().growth() ? colony.nest().phase6Active() && FoodCycle.active(colony)
                        && colony.nest().phase6Seed() == TermiteGrowthScene.SEED
                        && colony.nest().phase6Cathedral() == (scene.kind() == Kind.GROWTH_CATHEDRAL)
                        : !colony.nest().phase6Active());
    }

    public @Nullable Colony colony(ServerLevel level) {
        if (scene == null) return null;
        if (scene.kind().lineage()) return lineageColony(level, false);
        Colony colony = ColonyManager.get(level).getColony(scene.colonyId());
        return colony != null && matches(scene, colony) ? colony : null;
    }

    public @Nullable Colony lineageColony(ServerLevel level, boolean second) {
        if (scene == null || !scene.kind().lineage() || lineage == null || households.isEmpty()) return null;
        UUID id = second ? lineage.secondParent : lineage.firstParent;
        if (id == null) return null;
        Colony candidate = ColonyManager.get(level).getColony(id);
        int index = second ? 1 : 0;
        if (index >= households.size() || !Phase8Household.matches(candidate, id, Phase8Arena.parent(scene.origin(), second))
                || !FoodCycle.guardScopeMatches(candidate, scene.kind().flight() ? scene.colonyId() : null))
            return null;
        return candidate.part(SavannaParts.MOUND).filter(m -> households.get(index).masonry.sameSurface(m.masonry()))
                .isPresent() ? candidate : null;
    }

    public boolean matchesParent(ServerLevel level, Colony parent) {
        if (unread != null || lineage == null || !inFamily(parent.getId())) return false;
        boolean second = parent.getId().equals(lineage.secondParent);
        return (second || lineage.firstParent.equals(parent.getId())) && lineageColony(level, second) == parent;
    }

    @Nullable Phase8FlightScene activeFlight() { return unread == null ? flight : null; }

    public @Nullable UUID flightArenaFor(ServerLevel level, Colony parent) {
        return flight != null && flight.recognizes(level, parent) ? flight.id() : null;
    }

    /** An unread session is missing evidence, not an observation of an empty natal household. */
    public boolean hasNatalAuthority(ServerLevel level, Colony parent) {
        if (unread != null || isRetired(parent.getId())) return false;
        return flight == null || lineage == null
                || !lineage.firstParent.equals(parent.getId()) && !parent.getId().equals(lineage.secondParent)
                || flight.recognizes(level, parent);
    }

    /** Test the current independent arena, not just the possibly older natal manager snapshot. */
    public boolean permitsNatalHome(ServerLevel level, Colony parent, UUID member) {
        return hasNatalAuthority(level, parent) && (flight == null || !flight.recordsDeparture(member));
    }

    public static boolean currentFlightOutlet(ServerLevel level, Colony parent, BlockPos hole) {
        var existing = level.getDataStorage().get(FACTORY, DATA_NAME);
        return existing != null && existing.reservesFlightOutlet(level, parent, hole);
    }

    public boolean reservesFlightOutlet(ServerLevel level, Colony parent, BlockPos hole) {
        return flight != null && flight.reservesOutlet(level, parent, hole);
    }

    public boolean controlledFlightPrepared(ServerLevel level, Colony parent) {
        return flight != null && flight.controlledPrepared(level, parent);
    }

    public Predicate<AABB> flightBoundsFor(UUID arena) {
        return unread == null && flight != null && flight.id().equals(arena) ? flight.bounds() : bounds -> false;
    }

    public boolean isSettlementJournal(UUID arena, Phase8Settlement journal) {
        return unread == null && flight != null && flight.isJournal(arena, journal);
    }

    public boolean matchesCommittedSeal(Phase8Settlement.Seal seal) {
        return unread == null && flight != null && flight.committed(seal);
    }

    public boolean matchesCommittedSealPointer(UUID arena, int plot, UUID pair, UUID daughter, long sealedAt) {
        return unread == null && flight != null && flight.matchesPointer(arena, plot, pair, daughter, sealedAt);
    }

    /** Structural comparison for detached save checks only; not authority to run a daughter. */
    public boolean matchesBirthAnchor(RoyalLineage.BirthOrigin birth) {
        return unread == null && flight != null && flight.matchesBirth(birth);
    }

    /** The journal and the birth mirror cannot outvote contradictory natal history. */
    public boolean matchesBirthAnchor(ServerLevel level, RoyalLineage.BirthOrigin birth) {
        return matchesBirthAnchor(birth) && flight.current(level) && birth.boundAt() <= level.getGameTime()
                && Phase8Development.natalHistoryAgrees(level, birth);
    }

    /** The same saved 8B night/rain rule is available from the outset to each exact parent and bound daughter. */
    public static @Nullable com.antcolonies.colony.FoodStore.ForagingSky currentFlightForagingSky(
            ServerLevel level, Colony colony) {
        if (!level.getServer().isSameThread() || !colony.lineageClockValid(level.getGameTime())) return null;
        var existing = level.getDataStorage().get(FACTORY, DATA_NAME);
        var scope = existing == null ? null : existing.activeFlight();
        if (scope == null || !scope.current(level)) return null;
        if (!scope.recognizes(level, colony)) {
            var birth = colony.royalLineage().map(RoyalLineage::birth).orElse(null);
            if (birth == null || ColonyManager.get(level).getColony(colony.getId()) != colony
                    || !existing.matchesBirthAnchor(level, birth)
                    || !scope.matchesPointer(birth.arena(), birth.plot(), birth.pair(), birth.daughter(), birth.sealedAt()))
                return null;
        }
        var weather = scope.weather(level, colony);
        return new com.antcolonies.colony.FoodStore.ForagingSky(weather.skyTime(), weather.raining());
    }

    String prepareFlightWeather(ServerLevel level) {
        requireReadable();
        if (flight == null) throw new IllegalStateException("No exact 8B scene. Start lineage-flight first.");
        // Only the explicitly selected biological preparation changes; both modes use the same ongoing true-tick weather.
        flight.enableControlled(level);
        return "Controlled 8B only: prepared eligibility enabled. The same private dry/rain schedule continues. Both real royals, workers, a guard, route and starter contact still matter.";
    }

    @SubscribeEvent
    public static void onFlightTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level
                && (TermiteSandboxCommands.isSandbox(level) || level.getServer() instanceof GameTestServer)) {
            var active = get(level).activeFlight();
            if (active != null) active.tick(level);
        }
    }

    /** Explicit controlled loss. Stale, unloaded or foreign bodies cannot authorize a death. */
    String challengeRoyalLoss(ServerLevel level, boolean second, RoyalLineage.Role role) {
        var colony = lineageColony(level, second);
        if (colony == null) throw new IllegalStateException("No matching prepared 8A parent.");
        var before = colony.royalLineage().orElseThrow();
        boolean queen = role == RoyalLineage.Role.QUEEN;
        UUID id = queen ? before.queen() : before.king();
        if ((queen ? before.queenDiedAt() : before.kingDiedAt()) != RoyalLineage.NO_TIME)
            throw new IllegalStateException("This incumbent already has a confirmed loss.");
        // The colony accessor rechecks the incumbent stamp and absolute clock. A body matching
        // only the saved UUID, class and owner can be an intentionally inert future recording.
        var body = queen ? colony.getQueen(level) : colony.getKing(level);
        if (body == null || !id.equals(body.getUUID()) || level.getEntity(id) != body || !body.isAlive()
                || !(queen ? body instanceof TermiteQueenEntity : body instanceof TermiteKingEntity)
                || !colony.getId().equals(ColonyManager.colonyOf(body)))
            throw new IllegalStateException("This exact incumbent is not available. No loss was applied.");
        if (!body.hurt(level.damageSources().genericKill(), Float.MAX_VALUE))
            throw new IllegalStateException("The normal physical death stimulus was refused.");
        return "Controlled " + (queen ? "queen" : "king") + " loss stimulus to " + id
                + " in generation " + before.generation() + ". This is not a natural loss.";
    }

    /** Optional prepared adults for the fast controlled route; never used by visit, load, or hands-off play. */
    String prepareRetainedPair(ServerLevel level, boolean second) {
        var colony = lineageColony(level, second);
        if (colony == null) throw new IllegalStateException("No matching prepared 8A parent.");
        var h = households.get(second ? 1 : 0);
        var royal = colony.royalLineage().orElseThrow();
        if (h.preparedRetained() || royal.generation() != 1 || !royal.hasLivingPair()
                || colony.getQueen(level) == null || colony.getKing(level) == null)
            throw new IllegalStateException("Prepare only once, while both original incumbents are present.");
        if (!LandReady.round(level, colony.getCenter(), Phase8Household.SURVEY))
            throw new IllegalStateException("Visit and wait for the whole household to load.");
        var spaces = colony.nest().getHomeChamber(level).room().stream()
                .filter(pos -> level.isEmptyBlock(pos) && level.getBlockState(pos.below()).isSolidRender(level, pos.below()))
                .filter(pos -> level.getEntitiesOfClass(LivingEntity.class, new AABB(pos), Entity::isAlive).isEmpty())
                .limit(2).toList();
        if (spaces.size() != 2)
            throw new IllegalStateException("Wait until two distinct nursery cells have safe clearance.");
        UUID female = UUID.randomUUID(), male = UUID.randomUUID();
        if (!Phase8Development.seedHomePairForControlledTrial(level, colony, female, spaces.getFirst(), male, spaces.getLast()))
            throw new IllegalStateException("Could not prepare both retained adults; no trial credit was granted.");
        h.recordPreparedRetained();
        setDirty();
        return "Controlled route only: prepared two retained adults " + female + " (female) and " + male
                + " (male). They are not evidence of paid development. Use lineage-loss to test actual succession.";
    }

    private String describeHousehold(ServerLevel level, boolean second) {
        var colony = lineageColony(level, second);
        if (colony == null) return (second ? "second" : "first") + " parent unavailable";
        var royal = colony.royalLineage().orElseThrow();
        int remaining = flight == null ? Phase8Development.remainingHomeHistory(level, colony) : -1;
        return (second ? "second" : "first") + " parent " + colony.getId() + "; generation " + royal.generation()
                + "; queen " + royal.queen() + " loss tick " + royal.queenDiedAt()
                + "; king " + royal.king() + " loss tick " + royal.kingDiedAt()
                + "; fertility deadline " + royal.fertilityEndsAt() + "; eggs laid " + colony.queenCare().getEggsLaid()
                + "; workers " + colony.getCount(TermiteWorkerEntity.CASTE)
                + (households.get(second ? 1 : 0).preparedRetained() ? "; retained adults were prepared (controlled)" : "")
                + (remaining == 0 ? "; HOME history full: no new retained adults"
                        : remaining > 0 && remaining <= 16 ? "; HOME history slots left " + remaining : "")
                + (royal.attempt() == null ? "" : "; attempt " + royal.attempt().status()
                        + " (#" + royal.attempt().generation() + "); female candidate " + royal.attempt().female()
                        + "; male candidate " + royal.attempt().male() + "; due " + royal.attempt().dueAt());
    }

    private static boolean matchesRaider(Scene scene, Colony colony) {
        return scene.kind().defense() && colony.getId().equals(scene.matabeleId())
                && MatabeleEntity.SPECIES.equals(colony.getSpecies())
                && TermiteDefenseScene.home(scene.origin()).equals(colony.getCenter())
                && TermiteDefenseScene.MATABELE_SITE.equals(colony.nest().site())
                && colony.part(SavannaParts.PREY_PILE).isPresent() && colony.part(SavannaParts.RAIDS).isPresent();
    }

    public @Nullable Colony matabele(ServerLevel level) {
        if (scene == null || scene.matabeleId() == null) return null;
        Colony colony = ColonyManager.get(level).getColony(scene.matabeleId());
        return colony != null && matchesRaider(scene, colony) ? colony : null;
    }

    public @Nullable Phase7PreyTrace.Capture preyCapture() { return preyCapture; }
    public @Nullable Phase7PreyTrace.Receipt preyReceipt() { return preyReceipt; }

    boolean witnesses(ServerLevel level, UUID termites, UUID ants, BlockPos at) {
        return unread == null && scene != null && scene.kind().defense() && scene.colonyId().equals(termites)
                && ants.equals(scene.matabeleId()) && scene.bounds().contains(at.getCenter())
                && colony(level) != null && matabele(level) != null;
    }

    boolean mayObservePrey(long now) {
        if (preyReceipt != null) return false;
        if (preyCapture != null && now >= preyCapture.tick() && now - preyCapture.tick() >= 24_000) {
            preyCapture = null;
            setDirty();
        }
        return preyCapture == null;
    }

    void abandonCapture(Phase7PreyTrace.Capture capture) {
        if (preyReceipt == null && capture.equals(preyCapture)) {
            preyCapture = null;
            setDirty();
        }
    }

    boolean noteCapture(Phase7PreyTrace.Capture capture) {
        if (preyCapture != null || preyReceipt != null) return false;
        preyCapture = capture;
        setDirty();
        return true;
    }

    boolean notePrey(Phase7PreyTrace.Receipt receipt) {
        if (preyReceipt != null || !receipt.capture().equals(preyCapture)) return false;
        preyReceipt = receipt;
        setDirty();
        return true;
    }

    private void requireReadable() {
        if (unread != null) throw new IllegalStateException("Unrecognized sandbox save. The experiment was left untouched.");
    }

    Scene current() {
        requireReadable();
        if (scene == null) throw new IllegalStateException("No scene yet. Use /termites help to choose an experiment.");
        return scene;
    }

    public Scene visit(ServerLevel level, Kind requested) {
        Scene active = current();
        if (active.kind() != requested)
            throw new IllegalStateException("The " + active.kind().name + " scene is active. To discard it, use /termites trial reset confirm "
                    + requested.name + ". Otherwise use /termites trial visit.");
        if (!active.kind().lineage() && colony(level) == null) throw new IllegalStateException("No matching live trial. Check /termites trial status.");
        return active;
    }

    public String status(ServerLevel level) {
        Scene active = current();
        if (active.kind().flight() && flight != null) {
            return "Prepared 8B; no world rollout; tick " + level.getGameTime() + " | " + flight.status(level)
                    + " | " + describeHousehold(level, false)
                    + (active.kind().twoParents() ? " | " + describeHousehold(level, true) : "")
                    + flight.growthStatus(level);
        }
        if (active.kind().lineage() && !households.isEmpty()) {
            boolean frozen = !level.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DAYLIGHT);
            return "Prepared 8A; workers, chamber and initial unmarked food are staged; departures disabled; tick "
                    + level.getGameTime() + (frozen ? " | fixed world time: clear day blocks foraging; /termites trial time night sets sandbox night"
                            : " | world clock: foraging at night or in rain")
                    + " | " + describeHousehold(level, false)
                    + (active.kind().twoParents() ? " | " + describeHousehold(level, true) : "");
        }
        if (active.kind().lineage()) {
            return active.kind().name + " at " + active.origin().toShortString() + "; prepared layout only; parent slots "
                    + lineageParents() + "; plot markers " + Phase8Arena.PLOTS + ". No living founders were added.";
        }
        Colony c = colony(level);
        String identity = active.kind().name + " at " + active.origin().toShortString() + "; colony " + active.colonyId();
        if (c == null) return identity + " is not available or does not match the saved trial.";
        String counts = "; trial version " + c.version() + "; workers " + c.getCount(TermiteWorkerEntity.CASTE);
        if (active.kind().defense()) {
            var ant = matabele(level);
            counts += TermiteDefenseScene.counts(c) + "; Matabele colony " + active.matabeleId()
                    + (ant == null ? " unavailable" : "")
                    + c.part(SavannaParts.RAID_DEFENCE).orElseThrow().describe(level);
        }
        if (active.kind().growth()) counts += "; matched growth seed " + TermiteGrowthScene.SEED + "; "
                + TermiteGrowthScene.ringStatus(level, active.origin());
        if (active.kind() == Kind.FORK) return identity + counts + ". Fixed observation galleries. Hidden travel "
                + (c.part(SavannaParts.HIDDEN_TRIPS).orElseThrow().isOn() ? "on." : "off.");
        counts += "; eggs laid " + c.queenCare().getEggsLaid();
        if (!c.away().isHere(level)) return identity + counts + "; away. Visit to check the chamber.";
        if (FoodCycle.active(c)) {
            var garden = c.part(SavannaParts.FUNGUS_GARDEN).orElseThrow();
            long pale = c.brood().getLarvae(level).stream().filter(y -> LarvalStage.of(y) >= 4).count();
            counts += "; comb layers " + garden.countCombLayers(level) + "; available nodules " + garden.available(level)
                    + "; harvest meals eaten by brood " + FoodCycle.acceptedHarvestBroodMeals(c)
                    + "; visible presoldiers incl. hardening " + pale
                    + "; minor soldiers " + c.getCount(TermiteSoldierEntity.Rank.MINOR.caste());
        } else {
            counts += "; food trial off (older scene)";
        }
        return identity + counts + "; brood " + c.brood().countBrood(level) + " (visible eggs " + c.brood().countEggs(level)
                + ", larvae " + c.brood().countLarvae(level) + "); entrance cell "
                + (c.nest().isEntranceOpen(level) ? "clear" : "blocked") + "; nurse handoff "
                + (c.part(SavannaParts.KING_CARE).orElseThrow().nurseTookOver() ? "recorded." : "not recorded.");
    }

    public Scene build(ServerLevel level, BlockPos origin) {
        return build(level, origin, Kind.FORK);
    }

    /** Synchronous on the server thread; reserve before touching blocks or adding entities. */
    public Scene build(ServerLevel level, BlockPos origin, Kind kind) {
        requireReadable();
        if (scene != null) throw new IllegalStateException("An experiment already exists. Use /termites trial visit.");
        var manager = ColonyManager.get(level);
        UUID id = nextId();
        UUID raidId = kind.defense() ? nextId() : null;
        if (id.equals(raidId) || idInUse(manager, id) || raidId != null && idInUse(manager, raidId))
            throw new IllegalStateException("A reserved trial ID is already in use. Try again.");
        if (kind.lineage()) return buildLineage(level, origin, kind, id, manager, false);
        Scene planned = new Scene(id, origin, kind, raidId);
        checkFootprint(level, planned, true, null);
        scene = planned;
        setDirty();
        try {
            UUID made = switch (kind) {
                case FORK -> TermiteForkScene.start(level, origin, planned.colonyId());
                case FOUNDING, SHORTAGE -> TermiteFoundingScene.startFoodTrial(level, origin, planned.colonyId(),
                        kind == Kind.SHORTAGE);
                case GROWTH_CONTROL, GROWTH_CATHEDRAL -> TermiteGrowthScene.start(level, origin, planned.colonyId(),
                        kind == Kind.GROWTH_CATHEDRAL, TermiteGrowthScene.SEED);
                case DEFENSE, DEFENSE_SINGLE, DEFENSE_EMPTY -> TermiteDefenseScene.start(level, origin,
                        planned.colonyId(), planned.matabeleId(), kind.defenseLayout);
                case LINEAGE, LINEAGE_PAIR, LINEAGE_FLIGHT, LINEAGE_FLIGHT_PAIR -> throw new IllegalStateException("Lineage uses its own arena.");
            };
            if (!planned.colonyId().equals(made) || colony(level) == null || kind.defense() && matabele(level) == null)
                throw new IllegalStateException("The scene could not register its trial colony.");
            return planned;
        } catch (RuntimeException failure) {
            // The volume was entirely air, the UUID was freshly generated, and no server tick has elapsed.
            discard(level, planned);
            throw new IllegalStateException("Could not build the scene: " + failure.getMessage(), failure);
        }
    }

    /** Create a new living 8A scene; existing inert scenes are not silently upgraded. */
    Scene startLineage(ServerLevel level, BlockPos origin, Kind kind) {
        requireReadable();
        if (scene != null) throw new IllegalStateException("An experiment already exists. Use /termites trial visit.");
        if (!kind.lineage()) throw new IllegalArgumentException("Expected a lineage scene.");
        var manager = ColonyManager.get(level);
        UUID id = nextId();
        if (idInUse(manager, id)) throw new IllegalStateException("A parent ID is already in use. Try again.");
        return buildLineage(level, origin, kind, id, manager, true);
    }

    private Scene buildLineage(ServerLevel level, BlockPos origin, Kind kind, UUID first, ColonyManager manager,
            boolean living) {
        UUID second = kind.twoParents() ? nextId() : null;
        if (second != null && (second.equals(first) || idInUse(manager, second)))
            throw new IllegalStateException("A reserved parent ID is already in use. Try again.");
        var planned = new Scene(first, origin, kind);
        checkFootprint(level, planned, true, null);
        scene = planned;
        lineage = new Phase8Arena.Ownership(first, second);
        setDirty();
        try {
            Phase8Arena.prepare(level, planned);
            if (living) {
                var parents = new ArrayList<Phase8Household>();
                households = parents;
                for (UUID id : lineageParents()) {
                    boolean secondHome = !parents.isEmpty();
                    var prepared = new Phase8Household();
                    parents.add(prepared);
                    prepared.prepare(level, id, Phase8Arena.parent(origin, secondHome));
                }
                if (lineageColony(level, false) == null || second != null && lineageColony(level, true) == null)
                    throw new IllegalStateException("A prepared household did not register.");
                if (kind.flight()) {
                    flight = new Phase8FlightScene(this, planned, lineageParents());
                    flight.prepare(level);
                }
                parents.forEach(Phase8Household::launched);
                if (flight != null) flight.prepared();
                households = List.copyOf(parents);
                setDirty();
            }
            return planned;
        } catch (RuntimeException failure) {
            if (flight != null) flight.undo(level);
            flight = null;
            households.forEach(h -> h.undo(level));
            households = List.of();
            // A failed block edit is not permission to clear a different block installed during preparation.
            checkFootprint(level, planned, false, null);
            discard(level, planned);
            throw new IllegalStateException("Could not prepare the lineage arena: " + failure.getMessage(), failure);
        }
    }

    private static boolean idInUse(ColonyManager manager, UUID id) {
        return manager.getColony(id) != null || manager.inactiveVersion(id) || manager.endedAway(id);
    }

    /** Validate everything before discarding a single block or member. Never select a colony by distance. */
    public BlockPos clearForReset(ServerLevel level) {
        Scene old = validateReset(level, null);
        discard(level, old);
        return old.origin();
    }

    Scene validateReset(ServerLevel level, @Nullable LivingEntity operator) {
        Scene old = current();
        ColonyManager manager = ColonyManager.get(level);
        if (old.kind().lineage()) {
            if (old.kind().flight()) {
                if (flight == null || flight.hasClaims())
                    throw new IllegalStateException("An 8B flight, exit or settlement receipt is still owned. Keep this save and start a fresh arena.");
                for (var parent : flight.parents(level)) {
                    var issued = Phase8Development.issuedDepartureMembers(level, parent, flight.id());
                    if (issued == null || !issued.isEmpty())
                        throw new IllegalStateException("Departed identities cannot be safely erased. Keep this save and start a fresh arena.");
                }
            }
            if (lineage == null || !lineage.claims().isEmpty())
                throw new IllegalStateException("The lineage ownership does not match this prepared layout. Reset refused.");
            if (households.isEmpty()) {
                if (lineage.liveIds().stream().anyMatch(id -> idInUse(manager, id)))
                    throw new IllegalStateException("An inert arena has unexpected live owners. Reset refused.");
            } else {
                var ids = lineageParents();
                for (int i = 0; i < ids.size(); i++) {
                    UUID id = ids.get(i);
                    if (lineageColony(level, i == 1) != null) continue;
                    var ended = DeadMounds.get(level).get(id);
                    if (manager.inactiveVersion(id) || manager.getColony(id) != null || ended == null
                            || !ended.center.equals(Phase8Arena.parent(old.origin(), i == 1)))
                        throw new IllegalStateException("A lineage parent is neither exact nor proved gone. Reset refused.");
                }
            }
            if (!households.isEmpty() && retired.size() + households.size() > MAX_RESET_PARENTS)
                throw new IllegalStateException("The saved retirement list is full. Keep this world and start a fresh sandbox.");
            retiredHomeBodies.requireRoom(currentLineageBodies(level));
            checkFootprint(level, old, false, operator);
            return old;
        }
        Colony colony = manager.getColony(old.colonyId());
        if (manager.inactiveVersion(old.colonyId()) || colony != null && !matches(old, colony))
            throw new IllegalStateException("The saved colony does not match this trial. Reset refused.");
        // An ordinary dead mound does not prove trial ownership. Require a minted sandbox ID
        // as well as a recorded death at this exact site; an absent legacy colony fails closed.
        if (colony == null) {
            var mound = DeadMounds.get(level).get(old.colonyId());
            if (!inFamily(old.colonyId()) || mound == null || !old.origin().equals(mound.center))
                throw new IllegalStateException("No verified colony or death at this site. Reset refused.");
        }
        if (old.matabeleId() != null) {
            var ant = manager.getColony(old.matabeleId());
            if (manager.inactiveVersion(old.matabeleId()) || ant != null && !matchesRaider(old, ant))
                throw new IllegalStateException("The paired Matabele colony does not match this trial. Reset refused.");
        }
        checkFootprint(level, old, false, operator);
        return old;
    }

    /** Validate newly claimed space while the old colony and footprint are still intact. */
    void validateReplacement(ServerLevel level, Scene previous, Kind kind, @Nullable LivingEntity operator) {
        if ((previous.oldDefense() || kind != previous.kind()) && (kind.growth() || previous.kind().growth() || kind.defense() || previous.kind().defense()
                || kind.lineage() || previous.kind().lineage()))
            checkFootprint(level, new Scene(previous.colonyId(), previous.origin(), kind), true, operator, previous);
    }

    private void checkFootprint(ServerLevel level, Scene site, boolean creating, @Nullable LivingEntity operator) {
        checkFootprint(level, site, creating, operator, null);
    }

    private void checkFootprint(ServerLevel level, Scene site, boolean creating, @Nullable LivingEntity operator,
            @Nullable Scene previous) {
        for (BlockPos corner : java.util.List.of(site.min(), site.max())) {
            if (!level.isInWorldBounds(corner) || !level.getWorldBorder().isWithinBounds(corner))
                throw new IllegalStateException("The scene would cross the world boundary.");
        }
        if (!LandReady.box(level, site.min().getX(), site.min().getZ(), site.max().getX(), site.max().getZ()))
            throw new IllegalStateException("Wait for the whole site to load, then try again.");
        AABB bounds = site.bounds();
        AABB previousBounds = previous == null ? null : previous.bounds();
        if (ColonyManager.get(level).unreadCenterWithin(bounds))
            throw new IllegalStateException("An unread colony has a center inside this site. No blocks changed.");
        for (Colony other : ColonyManager.get(level).getColonies()) {
            if (!ownsFootprintMember(previous == null ? site : previous, other.getId())
                    && (bounds.contains(other.getCenter().getCenter()) || site.kind().lineage()
                            && bounds.intersects(other.nestArea())))
                throw new IllegalStateException("Another colony's nest overlaps this site. No blocks changed.");
        }
        for (BlockPos pos : BlockPos.betweenClosed(site.min(), site.max())) {
            var state = level.getBlockState(pos);
            if (creating && !state.isAir() && (previousBounds == null || !previousBounds.contains(pos.getCenter())))
                throw new IllegalStateException("The scene needs empty space. Check the block at " + pos.toShortString() + ".");
            if (!creating && site.kind().lineage() && !state.isAir() && state != preparedTerrain(site, pos)
                    && households.stream().noneMatch(h -> h.matchesCell(pos, state))
                    && !matchesPress(level, pos, state)
                    && (flight == null || !flight.matchesCell(pos, state)))
                throw new IllegalStateException("The lineage arena has an unrelated or changed block at "
                        + pos.toShortString() + ". Reset refused.");
            if (state.hasBlockEntity())
                throw new IllegalStateException("Move the block entity at " + pos.toShortString() + " before resetting.");
        }
        // A visitor must not be entombed when the solid floor is rebuilt.
        if (!level.getEntitiesOfClass(LivingEntity.class, bounds, mob ->
                mob != operator && mob.isAlive() && !ownsLivingFootprintMember(level, previous == null ? site : previous, mob)).isEmpty())
            throw new IllegalStateException("Move other creatures or players outside the site before rebuilding.");
    }

    BlockState preparedTerrain(Scene site, BlockPos pos) {
        var state = Phase8Arena.preparedState(site.origin(), pos, site.kind().twoParents());
        if (state.is(Blocks.GRASS_BLOCK)) {
            for (var home : households) if (home.masonry.stableSurfaceAt(pos)) return Blocks.COARSE_DIRT.defaultBlockState();
        }
        return state;
    }

    // One synchronous native press. If a neighbor callback takes the placed block back out,
    // its replacement is not ours even if its final state is identical.
    private final java.util.Map<BlockPos, BlockState> pressing = new java.util.HashMap<>();

    public static boolean press(Level world, Colony parent, BlockPos pos, BlockState expected) {
        if (!(world instanceof ServerLevel level) || parent.getId().version() != 8 || parent.royalLineage().map(r -> r.birth() != null).orElse(true))
            return world.setBlockAndUpdate(pos, expected);
        var session = get(level);
        if (!session.matchesParent(level, parent)) return false;
        var cell = pos.immutable();
        var prior = level.getBlockState(cell);
        var home = session.households.get(parent.getId().equals(session.lineage.secondParent) ? 1 : 0);
        var manager = parent.part(SavannaParts.MOUND).orElseThrow().masonry();
        if (expected.is(com.antcolonies.savanna.registry.SavannaBlocks.FUNGUS_COMB.get())
                && (!prior.isAir() || !home.preparedBed(cell)
                        && !parent.nest().phase6StructuralGardenCells(level).contains(cell)))
            return level.setBlockAndUpdate(cell, expected); // no receipt outside this parent's physical garden
        // Normal gameplay may shape pre-existing soil. Do not convert that into authority for reset.
        if (!prior.isAir() && !(home.masonry.matches(cell, prior) && manager.matches(cell, prior)))
            return level.setBlockAndUpdate(cell, expected);
        if (session.pressing.putIfAbsent(cell, expected) != null) return false;
        try {
            if (!level.setBlockAndUpdate(cell, expected)) return false;
            if (session.pressing.get(cell) == expected && level.getBlockState(cell) == expected
                    && get(level) == session && session.matchesParent(level, parent)
                    && home.masonry.note(parent.getCenter(), cell, expected)) {
                manager.note(parent.getCenter(), cell, expected);
                session.setDirty();
                ColonyManager.get(level).markChanged();
            }
            return true;
        } finally {
            session.pressing.remove(cell);
        }
    }

    /** Neither household reset nor a daughter's unfinished receipt may rely on coordinates alone. */
    public static void combRemoved(ServerLevel level, BlockPos pos) {
        var session = level.getDataStorage().get(FACTORY, DATA_NAME);
        if (session == null) return;
        if (session.flight != null) for (var plot : session.flight.plots()) {
            var child = ColonyManager.get(level).getColony(plot.reservedDaughter());
            if (child != null && com.antcolonies.savanna.colony.Phase8StarterGarden.revokeBed(child, pos))
                ColonyManager.get(level).markChanged();
        }
        moundRemoved(level, pos, com.antcolonies.savanna.registry.SavannaBlocks.FUNGUS_COMB.get().defaultBlockState());
    }

    /** Revocation is synchronous: breaking and replacing with the identical state is still a replacement. */
    public static void moundRemoved(ServerLevel level, BlockPos pos, BlockState removed) {
        var session = level.getDataStorage().get(FACTORY, DATA_NAME);
        if (session == null) return;
        var pending = session.pressing.get(pos);
        if (pending != null && removed.is(pending.getBlock())) session.pressing.remove(pos);
        for (int i = 0; i < session.households.size(); i++) {
            if (!session.households.get(i).masonry.forget(pos)) continue;
            session.setDirty();
            var parent = session.lineageColony(level, i == 1);
            if (parent != null && parent.part(SavannaParts.MOUND).orElseThrow().masonry().forget(pos))
                ColonyManager.get(level).markChanged();
        }
    }

    /** Exact receipts for a parent's tunnel and the unfinished soil immediately above it. No new authority. */
    public static boolean ownsWorkFace(Level world, Colony parent, BlockPos tunnel) {
        return workReceipts(world, parent, tunnel, true);
    }

    /** Restoration may close our own aperture even when somebody has replaced the soil above. */
    public static boolean ownsWorkWall(Level world, Colony parent, BlockPos tunnel) {
        return workReceipts(world, parent, tunnel, false);
    }

    private static boolean workReceipts(Level world, Colony parent, BlockPos tunnel, boolean requireSoil) {
        if (!(world instanceof ServerLevel level) || parent.getId().version() != 8) return false;
        var session = level.getDataStorage().get(FACTORY, DATA_NAME);
        if (session == null || !session.matchesParent(level, parent)) return false;
        var home = session.households.get(parent.getId().equals(session.lineage.secondParent) ? 1 : 0);
        if (!home.roomLayout()) return false; // old trials have no layout version
        var manager = parent.part(SavannaParts.MOUND).orElseThrow().masonry();
        var wall = level.getBlockState(tunnel);
        if (!wall.is(com.antcolonies.savanna.registry.SavannaBlocks.TERMITE_TUNNEL.get())
                || !home.masonry.matches(tunnel, wall) || !manager.matches(tunnel, wall)) return false;
        if (!requireSoil) return true;
        var top = tunnel.above();
        var soil = level.getBlockState(top);
        return soil.is(com.antcolonies.savanna.registry.SavannaBlocks.TERMITE_MOUND.get())
                && !com.antcolonies.savanna.block.TermiteMoundBlock.isFinished(soil)
                && home.masonry.matches(top, soil) && manager.matches(top, soil);
    }

    private boolean matchesPress(ServerLevel level, BlockPos pos, BlockState state) {
        for (int i = 0; i < households.size(); i++) {
            if (!households.get(i).masonry.matches(pos, state)) continue;
            var parent = lineageColony(level, i == 1);
            return parent != null && parent.part(SavannaParts.MOUND).orElseThrow().masonry().matches(pos, state)
                    && (!state.is(com.antcolonies.savanna.registry.SavannaBlocks.FUNGUS_COMB.get())
                            || households.get(i).preparedBed(pos) || parent.nest().phase6StructuralGardenCells(level).contains(pos));
        }
        return false;
    }

    private boolean ownsFootprintMember(Scene site, @Nullable UUID id) {
        return site == scene ? owns(id) : site.owns(id);
    }

    private boolean ownsLivingFootprintMember(ServerLevel level, Scene site, LivingEntity mob) {
        if (mob instanceof TermiteAlateEntity alate)
            return site == scene && site.kind().lineage() && owns(alate.natal()) && Phase8Development.ownsBody(level, alate);
        return site.kind().lineage() ? site == scene && issuedForReset(level, mob)
                : ownsFootprintMember(site, ColonyManager.colonyOf(mob));
    }

    private boolean issuedForReset(ServerLevel level, Entity entity) {
        UUID id = owner(entity, true);
        if (id == null || !owns(id)) return false;
        if (entity instanceof ItemEntity) return true; // existing individually marked cargo
        var parent = ColonyManager.get(level).getColony(id);
        if (parent == null || !matchesParent(level, parent) || level.getEntity(entity.getUUID()) != entity) return false;
        if (entity instanceof TermiteQueenEntity) return parent.getQueen(level) == entity;
        if (entity instanceof TermiteKingEntity) return parent.getKing(level) == entity;
        return LineageIssue.matches(id, entity);
    }

    private List<Phase8RetiredAlates.Member> currentLineageBodies(ServerLevel level) {
        if (households.isEmpty()) return List.of();
        var out = new ArrayList<Phase8RetiredAlates.Member>();
        var ids = lineageParents();
        for (int i = 0; i < ids.size(); i++) {
            var c = lineageColony(level, i == 1);
            var issued = c == null ? null : Phase8Development.resetHomeMembers(level, c);
            if (issued == null)
                throw new IllegalStateException("A retained-adult roster is unavailable. Reset refused rather than guessing ownership.");
            issued.forEach((id, sex) -> out.add(new Phase8RetiredAlates.Member(c.getId(), id, sex)));
        }
        return out;
    }

    private void discard(ServerLevel level, Scene old) {
        UUID id = old.colonyId();
        var retirement = old.kind().lineage() ? currentLineageBodies(level) : List.<Phase8RetiredAlates.Member>of();
        retiredHomeBodies.requireRoom(retirement);
        // Resolve the exact still-registered bodies from their verified 8A home roster before any block edits.
        // A body saved in an absent chunk is expected to be missing here; its exact identity is still fenced below.
        var members = new ArrayList<Entity>();
        for (var entry : retirement) {
            if (level.getEntity(entry.member()) instanceof TermiteAlateEntity body
                    && entry.natal().equals(body.natal()) && entry.sex() == body.sex()
                    && Phase8Development.ownsBody(level, body)) members.add(body);
        }
        // Keep the active record intact if a world edit is refused: it still authorizes
        // a retry in this footprint, but never a second scene.
        setDirty();
        int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
        for (BlockPos pos : BlockPos.betweenClosed(old.min(), old.max())) {
            if (!level.getBlockState(pos).isAir() && !level.setBlock(pos, Blocks.AIR.defaultBlockState(), flags))
                throw new IllegalStateException("Could not clear " + pos.toShortString() + ". Retry the reset.");
        }
        for (Entity entity : level.getAllEntities()) {
            if (!(entity instanceof TermiteAlateEntity) && (old.kind().lineage()
                    ? issuedForReset(level, entity) : owns(owner(entity, old.kind() == Kind.GROWTH_CATHEDRAL))))
                members.add(entity);
        }
        retiredHomeBodies.retire(retirement);
        members.forEach(Entity::discard);
        // kill()/colonyEnded() would schedule the old mound and garden to decay
        // over the replacement. Forget only this UUID, including its virtual trips.
        ColonyManager.get(level).removeColony(id);
        DeadMounds.get(level).forgetForTests(id);
        if (!inFamily(id)) retired.add(id);
        // Only positive, completed household resets create these v8 fences. The suffix alone is
        // not evidence that an owner-only visitor was part of the population.
        if (!households.isEmpty()) retired.addAll(lineageParents());
        if (old.matabeleId() != null) ColonyManager.get(level).removeColony(old.matabeleId());
        if (lineage != null) {
            for (UUID owned : lineage.liveIds()) {
                if (owned.equals(id)) continue;
                ColonyManager.get(level).removeColony(owned);
                DeadMounds.get(level).forgetForTests(owned);
            }
            lineage = null;
        }
        households = List.of();
        flight = null;
        scene = null;
        preyCapture = null;
        preyReceipt = null;
        setDirty();
    }

    /** Suppress stale royals as well as workers before any can found or join a replacement. */
    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)
                || !event.loadedFromDisk() && !(event.getEntity() instanceof ItemEntity)) return;
        // Also catch a previously collected trial forage stack or a delayed owned soil entity.
        // A player who picks up a soil pellet receives ordinary soil, with no owner on the stack.
        if (TermiteSandboxCommands.isSandbox(level) && get(level).rejectsRetiredEntity(event.getEntity()))
            event.setCanceled(true);
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        if (unread != null) return unread.copy();
        if (retiredHomeBodies.isEmpty()) return sceneRecord(tag);
        // Keep the scene and its retired body fence together in the same SavedData file.
        tag.putInt("format", Phase8RetiredAlates.WRAPPED_SESSION_FORMAT);
        tag.put("session", sceneRecord(new CompoundTag()));
        tag.put("retiredHomeBodies", retiredHomeBodies.save());
        return tag;
    }

    private CompoundTag sceneRecord(CompoundTag tag) {
        tag.putInt("format", scene == null ? FORMAT
                : flight != null ? Phase8FlightScene.SESSION_FORMAT
                : scene.kind().lineage() ? households.isEmpty() ? Phase8Arena.FORMAT : Phase8Household.FORMAT
                : scene.oldDefense() ? OLD_DEFENSE_FORMAT
                : scene.kind().defense() ? DEFENSE_FORMAT : scene.kind().growth() ? GROWTH_FORMAT : FORMAT);
        tag.putLong("family", family);
        tag.putString("kind", scene == null ? "empty" : scene.kind().name);
        if (scene != null) {
            tag.putUUID("colony", scene.colonyId());
            tag.putLong("origin", scene.origin().asLong());
            tag.putLong("min", scene.min().asLong());
            tag.putLong("max", scene.max().asLong());
            if (scene.kind().growth()) tag.putLong("growthSeed", TermiteGrowthScene.SEED);
            if (lineage != null) tag.put("lineage", lineage.save());
            if (!households.isEmpty()) {
                var list = new ListTag();
                households.forEach(h -> list.add(h.save()));
                tag.put("households", list);
            }
            if (flight != null) tag.put("flight", flight.save());
            if (scene.kind().defense()) {
                tag.putUUID("matabele", scene.matabeleId());
                tag.putLong("matabeleHome", TermiteDefenseScene.home(scene.origin()).asLong());
                if (preyCapture != null) tag.put("physicalPreyPickup", preyCapture.save());
                if (preyReceipt != null) tag.put("physicalPrey", preyReceipt.save());
            }
        }
        ListTag ids = new ListTag();
        for (UUID id : retired) ids.add(NbtUtils.createUUID(id));
        tag.put("retired", ids);
        return tag;
    }

    public static TermiteSandboxSession load(CompoundTag tag, HolderLookup.Provider registries) {
        var data = new TermiteSandboxSession();
        if (!data.readTopLevel(tag)) {
            // A partial or newer record is not permission to start over at a guessed site.
            data.retired.clear();
            data.lineage = null;
            data.flight = null;
            data.households = List.of();
            data.retiredHomeBodies.clear();
            data.scene = null;
            data.unread = tag.copy();
        }
        return data;
    }

    private boolean readTopLevel(CompoundTag tag) {
        if (!tag.contains("format", Tag.TAG_INT) || tag.getInt("format") != Phase8RetiredAlates.WRAPPED_SESSION_FORMAT)
            return readRecord(tag);
        if (!tag.getAllKeys().equals(Set.of("format", "session", "retiredHomeBodies"))
                || !tag.contains("session", Tag.TAG_COMPOUND) || !(tag.get("retiredHomeBodies") instanceof ListTag rows)
                || !readRecord(tag.getCompound("session"))) return false;
        return retiredHomeBodies.load(rows, natal -> inFamily(natal) && !owns(natal));
    }

    private boolean readRecord(CompoundTag tag) {
        if (tag.contains("retiredHomeBodies") || tag.contains("session") || !tag.contains("format", Tag.TAG_INT))
            return false;
        int format = tag.getInt("format");
        boolean defense = format == DEFENSE_FORMAT || format == OLD_DEFENSE_FORMAT;
        boolean flying = format == Phase8FlightScene.SESSION_FORMAT;
        boolean living = flying || format == Phase8Household.FORMAT;
        boolean lineageFormat = living || format == Phase8Arena.FORMAT;
        if (lineageFormat && !tag.getAllKeys().equals(flying ? FLIGHT_KEYS : living ? HOUSEHOLD_KEYS : LINEAGE_KEYS)) return false;
        if (!lineageFormat && tag.contains("households") || !flying && tag.contains("flight")) return false;
        if (format == FORMAT || format == GROWTH_FORMAT || defense || lineageFormat) {
            if (!tag.contains("family", Tag.TAG_LONG)) return false;
            family = tag.getLong("family");
        } else if (format != 1) return false;
        if (!(tag.get("retired") instanceof ListTag ids)) return false;
        for (Tag entry : ids) {
            if (!(entry instanceof IntArrayTag uuid) || uuid.size() != 4) return false;
            if (!retired.add(NbtUtils.loadUUID(uuid)) && lineageFormat) return false;
        }
        if (!defense && (tag.contains("matabele") || tag.contains("matabeleHome"))) return false;
        if (lineageFormat ? !tag.contains("lineage", Tag.TAG_COMPOUND) : tag.contains("lineage")) return false;
        if ("empty".equals(tag.getString("kind")))
            return format != GROWTH_FORMAT && !defense && !lineageFormat && !tag.contains("growthSeed")
                    && !tag.contains("colony") && !tag.contains("origin") && !tag.contains("min") && !tag.contains("max");
        Kind kind = switch (tag.getString("kind")) {
            case "fork" -> Kind.FORK;
            case "founding" -> Kind.FOUNDING;
            case "shortage" -> Kind.SHORTAGE;
            case "growth-control" -> Kind.GROWTH_CONTROL;
            case "growth-cathedral" -> Kind.GROWTH_CATHEDRAL;
            case "defense" -> Kind.DEFENSE;
            case "defense-single" -> Kind.DEFENSE_SINGLE;
            case "defense-empty" -> Kind.DEFENSE_EMPTY;
            case "lineage" -> Kind.LINEAGE;
            case "lineage-pair" -> Kind.LINEAGE_PAIR;
            case "lineage-flight" -> Kind.LINEAGE_FLIGHT;
            case "lineage-flight-pair" -> Kind.LINEAGE_FLIGHT_PAIR;
            default -> null;
        };
        if (kind == null || !tag.hasUUID("colony")
                || !tag.contains("origin", Tag.TAG_LONG) || !tag.contains("min", Tag.TAG_LONG)
                || !tag.contains("max", Tag.TAG_LONG)) return false;
        if (kind.defense() != defense || kind.lineage() != lineageFormat || kind.flight() != flying) return false;
        if (kind.defense() && (!tag.hasUUID("matabele") || !tag.contains("matabeleHome", Tag.TAG_LONG))) return false;
        Scene saved = new Scene(tag.getUUID("colony"), BlockPos.of(tag.getLong("origin")), kind,
                kind.defense() ? tag.getUUID("matabele") : null, format == OLD_DEFENSE_FORMAT);
        if (saved.matabeleId() != null && (!inFamily(saved.matabeleId()) || retired.contains(saved.matabeleId())
                || saved.colonyId().equals(saved.matabeleId())
                || tag.getLong("matabeleHome") != TermiteDefenseScene.home(saved.origin()).asLong())) return false;
        if (kind.growth() != (format == GROWTH_FORMAT)) return false;
        if (kind.growth() ? !tag.contains("growthSeed", Tag.TAG_LONG) || tag.getLong("growthSeed") != TermiteGrowthScene.SEED
                : tag.contains("growthSeed")) return false;
        if ((kind != Kind.FORK || saved.colonyId().version() == 8)
                && (format == 1 || !inFamily(saved.colonyId()))) return false;
        if (retired.contains(saved.colonyId()) || saved.min().asLong() != tag.getLong("min")
                || saved.max().asLong() != tag.getLong("max")) return false;
        if (lineageFormat) {
            lineage = Phase8Arena.Ownership.load(tag.getCompound("lineage"), saved.colonyId(), kind.twoParents(),
                    id -> inFamily(id) && !retired.contains(id));
            if (lineage == null) return false;
            if (living) {
                if (!(tag.get("households") instanceof ListTag rows) || rows.size() != (kind.twoParents() ? 2 : 1))
                    return false;
                var parsed = new ArrayList<Phase8Household>();
                for (Tag row : rows) {
                    if (!(row instanceof CompoundTag htag)) return false;
                    var h = Phase8Household.load(htag, Phase8Arena.parent(saved.origin(), !parsed.isEmpty()));
                    if (h == null) return false;
                    parsed.add(h);
                }
                households = List.copyOf(parsed);
            }
            if (flying) {
                if (!tag.contains("flight", Tag.TAG_COMPOUND)) return false;
                flight = Phase8FlightScene.read(tag.getCompound("flight"), this, saved, lineageParents());
                if (flight == null) return false;
            }
        }
        if (saved.kind().defense() && tag.contains("physicalPreyPickup", Tag.TAG_COMPOUND)) {
            var capture = Phase7PreyTrace.Capture.load(tag.getCompound("physicalPreyPickup"));
            if (capture != null && saved.colonyId().equals(capture.termiteColony())
                    && saved.matabeleId().equals(capture.antColony()) && saved.bounds().contains(capture.at().getCenter())) {
                preyCapture = capture;
                if (tag.contains("physicalPrey", Tag.TAG_COMPOUND)) {
                    var receipt = Phase7PreyTrace.Receipt.load(tag.getCompound("physicalPrey"));
                    if (receipt != null && receipt.capture().equals(capture) && saved.bounds().contains(receipt.pile().getCenter()))
                        preyReceipt = receipt;
                }
            }
        }
        scene = saved;
        return true;
    }
}

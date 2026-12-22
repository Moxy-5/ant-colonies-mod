package com.antcolonies.colony;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.block.GardenBed;
import com.antcolonies.entity.AntEggEntity;
import com.antcolonies.entity.AntLarvaEntity;
import com.antcolonies.entity.AbstractAntEntity;
import com.antcolonies.entity.ColonyBorn;
import com.antcolonies.registry.ModEntities;
import com.antcolonies.species.SpeciesBodies;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The colony's young: eggs (laid by the queen, carried to the nursery, hatching into larvae) and larvae (fed bread by
 * the nurses, growing into workers, starving without food). The eggs and larvae are real entities in the world; this
 * finds them, picks spots for them and keeps track of who is carrying or feeding which.
 */
public class Brood {
    // How long an egg takes to hatch, how much a larva eats, how long it lasts unfed and how many young there may be
    // come from the species profile: colony.profile().brood().

    /** How long (in ticks) a nurse on its way to a larva keeps the other nurses away from it. */
    public static final int LARVA_CLAIM_TICKS = 600;
    /** How long (in ticks) a worker on its way to an egg keeps the others away from it. */
    private static final int EGG_CLAIM_TICKS = 600;

    private final Colony colony;
    private final UUID id;

    /** The eggs a worker is on its way to: egg -> game time when the claim runs out. Not saved. */
    private final Claims<UUID> claimedEggs = new Claims<>();
    /**
     * Young that are numbers, not real entities: eggs and larvae that were frozen while the colony was away (see
     * {@link AwayLife}). They come back into the nursery as real ones once the nest is loaded and nobody can see. Saved.
     */
    private final List<Young> inside = new ArrayList<>();
    /** A join event can synchronously re-enter a cargo/young transfer. The current owner stays authoritative until success. */
    private final Set<UUID> insertingLineage = new HashSet<>();
    /** A carrier can die while its egg is in an admission callback. Synchronous only, never saved. */
    private final Set<UUID> deferredCarrierFolds = new HashSet<>();
    private static final String DAUGHTER_MOLT = "phase8DaughterMolt";
    private static final Set<String> DAUGHTER_MOLT_KEYS = Set.of("owner", "pair", "boundAt", "member", "path", "grownAt");
    static final String DAUGHTER_CLUTCH_MOLT_KEY = "daughterClutchMolt";
    private static final Set<String> DAUGHTER_CLUTCH_MOLT_FIELDS = Set.of("format", "owner", "pair", "boundAt", "mask");
    private static final int DAUGHTER_CLUTCH_ORDINALS = 7;
    private int daughterClutchMoltMask;
    /** False for a pre-feature nonvirgin birth save: absent receipts cannot be equated with absence of actual adults. */
    private boolean daughterClutchMoltKnown = true;
    @Nullable private RoyalLineage.BirthOrigin daughterOrdinalBirth;
    private Map<UUID, Integer> daughterOrdinalBits = Map.of();
    private long daughterMoltAliasesAt = Long.MIN_VALUE;
    private List<AbstractAntEntity> daughterMoltAliases = List.of();

    // A loose, uncommitted egg gets a stable ID on first pickup without choosing its caste.
    // New stream eggs have a sex at laying. Only FEMALE_OPEN may branch at hatch.
    // The original three save names (including legacy undecided young) never change meaning.
    public enum WorkerPath {
        UNDECIDED, FEMALE_FIRST, MALE_SECOND, FEMALE_OPEN, FEMALE_MINOR_SOLDIER, FEMALE_MAJOR_SOLDIER,
        LINEAGE_FEMALE_OPEN, LINEAGE_MALE_OPEN, LINEAGE_FEMALE_REPRODUCTIVE, LINEAGE_MALE_REPRODUCTIVE
    }

    /** Species-owned trial state, called only after the framework owner marker is validated. */
    public interface LineageCare {
        boolean recruit(ServerLevel level, UUID member, LineageBrood.Sex sex);
        boolean mature(ServerLevel level, Commitment member, @Nullable net.minecraft.world.phys.Vec3 physicalPosition);
        void lost(ServerLevel level, UUID member);
        boolean ownsMature(UUID member);
        default boolean hasHomeAdults() { return false; }
        default void kingCargo(UUID carrier, boolean held) {}
    }

    @Nullable
    LineageCare lineageCare() {
        if (colony.royalLineage().isEmpty()) return null;
        var castes = colony.hooks().first(ColonyHooks.CASTES);
        return castes == null ? null : castes.lineageCare();
    }

    /** An unloaded but authoritative retained adult still has home duties and hunger. */
    public boolean hasLivingLineageDependents() {
        var care = lineageCare();
        return care != null && care.hasHomeAdults();
    }

    boolean hasDaughterBirth() {
        return colony.royalLineage().map(RoyalLineage::birth).isPresent();
    }

    boolean isVerifiedDaughter(ServerLevel level) {
        return hasDaughterBirth() && level.getServer().isSameThread()
                && ColonyManager.get(level).getColony(id) == colony && colony.lineageClockValid(level.getGameTime())
                && level.isPositionEntityTicking(colony.getCenter()) && colony.lineageBirthAllowed(level);
    }

    /** A failed local entity search is not proof that a first clutch has been lost. No tickets or generation. */
    boolean hasCompleteDaughterNursery(ServerLevel level) {
        if (!isVerifiedDaughter(level)) return false;
        var area = colony.nestArea();
        int minX = net.minecraft.util.Mth.floor(area.minX), maxX = net.minecraft.util.Mth.floor(area.maxX);
        int minZ = net.minecraft.util.Mth.floor(area.minZ), maxZ = net.minecraft.util.Mth.floor(area.maxZ);
        if (!LandReady.box(level, minX, minZ, maxX, maxZ)) return false;
        var y = colony.getCenter().getY();
        for (int cx = minX >> 4; cx <= maxX >> 4; cx++) {
            for (int cz = minZ >> 4; cz <= maxZ >> 4; cz++) {
                if (!level.isPositionEntityTicking(new BlockPos(cx << 4, y, cz << 4))) return false;
            }
        }
        return true;
    }

    public boolean allowsEggCommitment(@Nullable Commitment value) {
        return !majorTrialSoldier(value) && (!LineageBrood.isProtected(value) || lineageCare() != null);
    }

    public static boolean committedWorker(@Nullable Commitment value) {
        return value != null && (value.path() == WorkerPath.FEMALE_FIRST || value.path() == WorkerPath.MALE_SECOND);
    }

    public static boolean trialSoldier(@Nullable Commitment value) {
        return value != null && (value.path() == WorkerPath.FEMALE_MINOR_SOLDIER
                || value.path() == WorkerPath.FEMALE_MAJOR_SOLDIER);
    }

    /** The only new saved developmental path in Phase 7; older commitments keep their rules. */
    public static boolean majorTrialSoldier(@Nullable Commitment value) {
        return value != null && value.path() == WorkerPath.FEMALE_MAJOR_SOLDIER;
    }

    /** A Phase 7 major path is known only to its opted-in species and exact larval caste. */
    public boolean allowsTrialCommitment(@Nullable Commitment value, @Nullable String larvalCaste) {
        if (LineageBrood.isProtected(value)) return lineageCare() != null && larvalCaste == null;
        if (!majorTrialSoldier(value)) return true;
        if (larvalCaste == null) return false;
        var castes = colony.hooks().first(ColonyHooks.CASTES);
        return castes != null && castes.trialSoldierPath(larvalCaste) == WorkerPath.FEMALE_MAJOR_SOLDIER;
    }

    // Provisional two-second final molt. No extra portion or separate persisted clock:
    // use elapsed time since the last accepted meal, including during simulation.
    public static final int HARDEN_TICKS = 40;

    boolean firstSoldierTrial() {
        var castes = colony.hooks().first(ColonyHooks.CASTES);
        return castes != null && castes.firstSoldierTrial();
    }

    @Nullable
    Commitment streamEgg(int ordinal) {
        var castes = colony.hooks().first(ColonyHooks.CASTES);
        WorkerPath path = castes == null ? null : castes.streamEggPath(ordinal);
        if (lineageCare() != null) {
            if (path == WorkerPath.MALE_SECOND) path = WorkerPath.LINEAGE_MALE_OPEN;
            else if (path == WorkerPath.FEMALE_OPEN) path = WorkerPath.LINEAGE_FEMALE_OPEN;
        }
        return path == null ? null : new Commitment(UUID.randomUUID(), path);
    }

    /** Single decision point for real eggs and numbers. Commit before considering the next sibling. */
    Young hatched(Level level, @Nullable Commitment egg) {
        if (LineageBrood.isProtected(egg)) {
            var care = lineageCare();
            if (care != null && level instanceof ServerLevel server && LineageBrood.isOpen(egg.path())
                    && care.recruit(server, egg.id(), LineageBrood.sex(egg))) {
                egg = LineageBrood.reproductiveChoice(egg, LineageBrood.CandidateStage.VIABLE_EGG, LineageBrood.sex(egg));
            }
            return Young.larva(0, 0, null).withCommitment(egg);
        }
        if (egg != null && egg.path() == WorkerPath.FEMALE_OPEN) {
            var castes = colony.hooks().first(ColonyHooks.CASTES);
            String rank = castes != null && castes.firstSoldierTrial() ? castes.wanted(level) : null;
            var path = rank == null ? WorkerPath.FEMALE_FIRST : castes.trialSoldierPath(rank);
            return Young.larva(0, 0, rank).withCommitment(new Commitment(egg.id(), path));
        }
        // No inferred sex for unidentified eggs in a trial. Outside it keep the old demand rules.
        String rank = committedWorker(egg) || firstSoldierTrial() ? null : soldierWanted(level);
        return Young.larva(0, 0, rank).withCommitment(egg);
    }

    // The carrier's load flag drives animation. The colony owns the single nursery slot
    // even while the carrier is unloaded. A carried egg is never also in "inside".
    private final Map<UUID, Young> carried = new LinkedHashMap<>();

    /** Stable across replacement entities and simulation. Ordinary brood has no commitment. */
    public record Commitment(UUID id, WorkerPath path) {
        public static void save(net.minecraft.nbt.CompoundTag tag, @Nullable Commitment value) {
            if (value == null) return;
            tag.putUUID("broodId", value.id());
            tag.putString("workerPath", value.path().name());
        }

        @Nullable
        public static Commitment load(net.minecraft.nbt.CompoundTag tag) {
            return tag.hasUUID("broodId") ? new Commitment(tag.getUUID("broodId"),
                    WorkerPath.valueOf(tag.getString("workerPath"))) : null;
        }
    }

    @Nullable
    Commitment foundingWorker(int ordinal, boolean recovery) {
        WorkerPath path = foundingWorkerPath(ordinal, recovery);
        return path == null ? null : new Commitment(UUID.randomUUID(), path);
    }

    @Nullable
    private WorkerPath foundingWorkerPath(int ordinal, boolean recovery) {
        if (colony.version() == 0) return null;
        for (ColonyHooks.Castes castes : colony.hooks().all(ColonyHooks.CASTES)) {
            WorkerPath path = castes.foundingWorker(colony, ordinal, recovery);
            if (path != null) return path;
        }
        return null;
    }

    /** One ordinal has one identity on any consistent snapshot of the same exact daughter's original clutch. */
    @Nullable
    Commitment daughterFoundingWorker(int withinBatchOrdinal, boolean recovery) {
        var birth = colony.royalLineage().map(RoyalLineage::birth).orElse(null);
        var found = colony.profile().founding().orElse(null);
        if (birth == null || found == null || withinBatchOrdinal < 1
                || withinBatchOrdinal > (recovery ? found.secondBatchEggs() : found.eggs())) return null;
        int absoluteOrdinal = withinBatchOrdinal + (recovery ? found.eggs() : 0);
        var path = foundingWorkerPath(withinBatchOrdinal, recovery);
        return path == null ? null : new Commitment(daughterClutchMember(birth, absoluteOrdinal), path);
    }

    static UUID daughterClutchMember(RoyalLineage.BirthOrigin birth, int absoluteOrdinal) {
        String immutableKey = "phase8-daughter-clutch/1/" + birth.arena() + '/' + birth.pair() + '/'
                + birth.daughter() + '/' + birth.boundAt() + '/' + absoluteOrdinal;
        return UUID.nameUUIDFromBytes(immutableKey.getBytes(StandardCharsets.UTF_8));
    }

    private int daughterClutchBit(UUID member) {
        var birth = colony.royalLineage().map(RoyalLineage::birth).orElse(null);
        if (birth == null) return 0;
        if (!birth.equals(daughterOrdinalBirth)) {
            var bits = new LinkedHashMap<UUID, Integer>();
            for (int i = 0; i < DAUGHTER_CLUTCH_ORDINALS; i++) bits.put(daughterClutchMember(birth, i + 1), 1 << i);
            daughterOrdinalBits = Map.copyOf(bits);
            daughterOrdinalBirth = birth;
        }
        return daughterOrdinalBits.getOrDefault(member, 0);
    }

    /** Mask absence on older nonvirgin daughter snapshots is uncertainty, not authority to repeat a physical birth. */
    private boolean durableDaughterMoltBlocks(UUID member) {
        return !daughterClutchMoltKnown || (daughterClutchMoltMask & daughterClutchBit(member)) != 0;
    }

    boolean requiresNativeDaughterClutchMolt(@Nullable Commitment member) {
        return member != null && hasDaughterBirth() && daughterClutchBit(member.id()) != 0;
    }

    private boolean exactFreshClutchMolt(Commitment member, int bit, String caste) {
        if (!daughterClutchMoltKnown || (daughterClutchMoltMask & bit) != 0) return false;
        if (bit == 0) return true; // later fed stream; not one of the original/rescue native ordinals
        int absolute = Integer.numberOfTrailingZeros(bit) + 1;
        int original = colony.profile().founding().orElseThrow().eggs();
        boolean rescue = absolute > original;
        return Caste.WORKER.equals(caste) && absolute <= colony.queenCare().getEggsLaid()
                && member.equals(daughterFoundingWorker(rescue ? absolute - original : absolute, rescue));
    }

    enum FoundingWitness { ABSENT, PRESENT_EXACT, PRESENT_ADULT, HOLD }

    /** Scoped unresolved bodies block both reissuance and an alleged empty original clutch. */
    boolean hasOpaqueDaughterYoung(ServerLevel level) {
        if (!isVerifiedDaughter(level)) return true;
        return !level.getEntitiesOfClass(AntEggEntity.class, colony.nestArea(), e -> e.isAlive() && id.equals(e.getColonyId())
                        && (e.inertLineage() || e.commitment() == null || !allowsEggCommitment(e.commitment())
                                || !coherentFoundingEgg(level, e))).isEmpty()
                || !level.getEntitiesOfClass(AntLarvaEntity.class, colony.nestArea(), l -> l.isAlive() && id.equals(l.getColonyId())
                        && (l.inertLineage() || l.commitment() == null || !allowsTrialCommitment(l.commitment(), l.getGrowsInto(colony))
                                || !coherentFoundingLarva(level, l))).isEmpty();
    }

    private boolean coherentFoundingEgg(ServerLevel level, AntEggEntity egg) {
        long now = level.getGameTime(), at = egg.getHatchAt();
        return at >= -1 && (at <= now || at - now <= colony.profile().brood().hatchTicks());
    }

    private boolean coherentFoundingLarva(ServerLevel level, AntLarvaEntity larva) {
        long at = larva.getLastFed();
        int fed = larva.getFed();
        return fed >= 0 && fed <= mealFor(larva.getGrowsInto(colony), larva.commitment())
                && (at == Colony.NOT_SET && fed == 0 || at >= 0 && at <= level.getGameTime());
    }

    /** One loaded current owner reconciles a torn older count without laying a replacement. Unknown is HOLD. */
    FoundingWitness daughterFoundingWitness(ServerLevel level, Commitment expected) {
        if (expected == null || !committedWorker(expected) || !hasCompleteDaughterNursery(level)
                || !insertingLineage.isEmpty() || hasOpaqueDaughterYoung(level)) return FoundingWitness.HOLD;
        var birth = colony.royalLineage().map(RoyalLineage::birth).orElseThrow();
        UUID member = expected.id();
        if (carried.values().stream().anyMatch(y -> sameMember(y.commitment(), member))
                || inside.stream().anyMatch(y -> sameMember(y.commitment(), member))
                || colony.away().hasUnfoldedYoungMember(member)
                || colony.away().isFrozen(daughterAdultBody(id, member))) return FoundingWitness.HOLD;
        // Inspect scoped raw physical identities including dormant/frozen bodies rather than assuming a
        // filtered getter returned every representation. A mismatching owner or future row is not an absence.
        var eggs = level.getEntitiesOfClass(AntEggEntity.class, colony.nestArea(), e -> e.isAlive()
                && (sameMember(e.commitment(), member) || member.equals(e.opaqueLineageMember())));
        var larvae = level.getEntitiesOfClass(AntLarvaEntity.class, colony.nestArea(), l -> l.isAlive()
                && (sameMember(l.commitment(), member) || member.equals(l.opaqueLineageMember())));
        int matching = 0;
        for (var e : eggs) {
            if (!id.equals(e.getColonyId()) || !expected.equals(e.commitment()) || !coherentFoundingEgg(level, e)
                    || e.inertLineage() || colony.away().isFrozen(e.getUUID()) || level.getEntity(e.getUUID()) != e
                    || !level.isPositionEntityTicking(e.blockPosition())) return FoundingWitness.HOLD;
            matching++;
        }
        for (var l : larvae) {
            if (!id.equals(l.getColonyId()) || !expected.equals(l.commitment()) || l.getGrowsInto(colony) != null
                    || !coherentFoundingLarva(level, l) || l.inertLineage() || colony.away().isFrozen(l.getUUID())
                    || level.getEntity(l.getUUID()) != l || !level.isPositionEntityTicking(l.blockPosition())) return FoundingWitness.HOLD;
            matching++;
        }
        var adults = new LinkedHashMap<UUID, AbstractAntEntity>();
        for (var adult : level.getEntitiesOfClass(AbstractAntEntity.class, colony.nestArea(), a -> a.isAlive() && a.nestCaste() != null
                && (id.equals(a.getColonyId()) || rememberMoltMember(a, member)))) adults.put(adult.getUUID(), adult);
        Entity direct = level.getEntity(daughterAdultBody(id, member));
        if (direct != null) {
            if (!(direct instanceof AbstractAntEntity adult) || !adult.isAlive()) return FoundingWitness.HOLD;
            adults.put(adult.getUUID(), adult);
        }
        int matchingAdults = 0, knownWorkers = 0;
        for (var adult : adults.values()) {
            var raw = adult.getPersistentData().get(DAUGHTER_MOLT);
            if (!(raw instanceof CompoundTag receipt) || !validDaughterMolt(level, birth, adult, receipt)) return FoundingWitness.HOLD;
            if (Caste.WORKER.equals(adult.nestCaste())) knownWorkers++;
            if (!receipt.getUUID("member").equals(member)) {
                if (adult == direct) return FoundingWitness.HOLD; // reserved runtime address with a foreign receipt
                continue;
            }
            if (!expected.path().name().equals(receipt.getString("path")) || !Caste.WORKER.equals(adult.nestCaste())
                    || !(adult instanceof Population.WorkerForms forms) || forms.secondWorkerForm() != (expected.path() == WorkerPath.MALE_SECOND))
                return FoundingWitness.HOLD;
            matchingAdults++;
        }
        if (matching + matchingAdults > 1) return FoundingWitness.HOLD;
        if (matchingAdults == 1) {
            // One mature body can be newer than the saved aggregate. Do not claim a count was published
            // just because its entity chunk survived; never repair/credit a population inside this probe.
            return colony.population().inside(Caste.WORKER) == 0 && colony.getCount(Caste.WORKER) == knownWorkers
                    && !colony.away().waitingWorker(false) && !colony.away().waitingWorker(true)
                    ? FoundingWitness.PRESENT_ADULT : FoundingWitness.HOLD;
        }
        if (durableDaughterMoltBlocks(member)) return FoundingWitness.HOLD;
        return matching == 1 ? FoundingWitness.PRESENT_EXACT : FoundingWitness.ABSENT;
    }

    private static boolean rememberMoltMember(AbstractAntEntity adult, UUID member) {
        var row = adult.getPersistentData().get(DAUGHTER_MOLT);
        return row instanceof CompoundTag value && value.hasUUID("member") && member.equals(value.getUUID("member"));
    }

    private boolean validDaughterMolt(ServerLevel level, RoyalLineage.BirthOrigin birth, AbstractAntEntity adult, CompoundTag receipt) {
        return receipt.getAllKeys().equals(DAUGHTER_MOLT_KEYS) && receipt.hasUUID("owner") && id.equals(receipt.getUUID("owner"))
                && id.equals(adult.getColonyId()) && receipt.hasUUID("pair") && birth.pair().equals(receipt.getUUID("pair"))
                && receipt.contains("boundAt", Tag.TAG_LONG) && birth.boundAt() == receipt.getLong("boundAt")
                && receipt.hasUUID("member") && receipt.contains("path", Tag.TAG_STRING)
                && validMoltPath(receipt.getString("path")) && receipt.contains("grownAt", Tag.TAG_LONG)
                && receipt.getLong("grownAt") == adult.getGrownUpAt() && receipt.getLong("grownAt") >= birth.boundAt()
                && receipt.getLong("grownAt") <= level.getGameTime() && level.getEntity(adult.getUUID()) == adult
                && !colony.away().isFrozen(adult.getUUID()) && level.isPositionEntityTicking(adult.blockPosition());
    }

    private static boolean validMoltPath(String name) {
        try {
            return switch (WorkerPath.valueOf(name)) {
                case FEMALE_FIRST, MALE_SECOND, FEMALE_MINOR_SOLDIER, FEMALE_MAJOR_SOLDIER -> true;
                default -> false;
            };
        } catch (IllegalArgumentException unsupported) {
            return false;
        }
    }

    private void recordDaughterMolt(AbstractAntEntity adult, Commitment commitment, long now) {
        var birth = colony.royalLineage().map(RoyalLineage::birth).orElseThrow();
        var receipt = new CompoundTag();
        receipt.putUUID("owner", id);
        receipt.putUUID("pair", birth.pair());
        receipt.putLong("boundAt", birth.boundAt());
        receipt.putUUID("member", commitment.id());
        receipt.putString("path", commitment.path().name());
        receipt.putLong("grownAt", now);
        adult.getPersistentData().put(DAUGHTER_MOLT, receipt);
    }

    /**
     * One young as a number. An egg: {@code left} = ticks until it hatches ({@code -1}: not put in its place yet, the
     * clock starts in the nursery). A larva (or nymph): {@code fed} pieces eaten so far, {@code left} = how long it had
     * gone hungry, and the caste it grows into besides a worker (a soldier; null: a worker). Their clocks go on while they
     * are numbers (step 2b, {@link NestLife}): eggs hatch, larvae are fed by the nurses that are numbers, grow up or starve.
     */
    public record Young(boolean isEgg, long left, int fed, @Nullable String growsInto, @Nullable Commitment commitment) {
        Young withCommitment(@Nullable Commitment value) {
            return new Young(isEgg, left, fed, growsInto, value);
        }

        public static Young egg(long hatchLeft) {
            return new Young(true, hatchLeft, 0, null, null);
        }

        public static Young larva(int fed, long hungry, @Nullable String growsInto) {
            return new Young(false, hungry, fed, growsInto, null);
        }
    }

    Brood(Colony colony) {
        this.colony = colony;
        this.id = colony.getId();
    }

    /** Puts an egg of this colony into the world. */
    public AntEggEntity spawnEgg(Level level, double x, double y, double z) {
        AntEggEntity egg = newEgg(level, x, y, z);
        level.addFreshEntity(egg);
        return egg;
    }

    private AntEggEntity newEgg(Level level, double x, double y, double z) {
        AntEggEntity egg = new AntEggEntity(ModEntities.ANT_EGG.get(), level);
        egg.setColonyId(id);
        LineageIssue.mark(colony, egg);
        egg.moveTo(x, y, z, colony.random().nextFloat() * 360.0F, 0.0F);
        return egg;
    }

    private boolean insertLineageBody(Level level, net.minecraft.world.entity.Entity body, Commitment member) {
        if (!insertingLineage.add(member.id())) return false;
        try {
            return level.addFreshEntity(body);
        } finally {
            insertingLineage.remove(member.id());
        }
    }

    /** Same owner fence for parent transfers. Daughter births still need their additional proof. */
    boolean verifiedLineageOwner(ServerLevel level) {
        return hasDaughterBirth() ? isVerifiedDaughter(level)
                : lineageCare() != null && level.getServer().isSameThread()
                && ColonyManager.get(level).getColony(id) == colony && colony.lineageClockValid(level.getGameTime())
                && colony.lineageBirthAllowed(level);
    }

    private long lineageOwners(ServerLevel level, UUID member) {
        if (hasDaughterBirth()) return daughterOwnerCount(level, member);
        var care = lineageCare();
        return admittedDaughterYoungCount(level, member)
                + (colony.away().hasUnfoldedYoungMember(member) ? 1 : 0)
                + (care != null && care.ownsMature(member) ? 1 : 0);
    }

    /** Stage an exact new lineage egg with identity and placement visible before the native insertion event. */
    boolean insertLineageEgg(ServerLevel level, double x, double y, double z, Commitment member, boolean placed,
                              BooleanSupplier commit) {
        if (!verifiedLineageOwner(level) || member == null || !allowsEggCommitment(member)
                || isFull(level) || lineageOwners(level, member.id()) != 0) return false;
        var egg = newEgg(level, x, y, z);
        egg.setCommitment(member);
        egg.setPlaced(placed);
        return stageLineageBody(level, egg, member, () -> member.equals(egg.commitment())
                && id.equals(egg.getColonyId()) && egg.isPlaced() == placed && egg.getHatchAt() == -1
                && lineageOwners(level, member.id()) == 1 && countBrood(level) <= colony.profile().brood().maxYoung()
                && commit.getAsBoolean());
    }

    /** The old owner stays live until the server registers this exact staged body and one commit wins. */
    private boolean insertDaughterBody(ServerLevel level, Entity body, Commitment member, BooleanSupplier commit) {
        return hasDaughterBirth() && stageLineageBody(level, body, member, commit);
    }

    private boolean stageLineageBody(ServerLevel level, Entity body, Commitment member, BooleanSupplier commit) {
        var at = body.position();
        var originalId = body.getUUID();
        if (!verifiedLineageOwner(level) || !colony.nestArea().contains(at)
                || !LandReady.at(level, body.blockPosition()) || !level.isPositionEntityTicking(body.blockPosition())
                || !insertingLineage.isEmpty() || !insertingLineage.add(member.id())) return false;
        boolean accepted = false;
        try {
            if (!level.addFreshEntity(body) || body.level() != level || level.getEntity(body.getUUID()) != body
                    || !body.isAlive() || body.position().distanceToSqr(at) > 1.0e-8
                    || !originalId.equals(body.getUUID()) || !level.isPositionEntityTicking(body.blockPosition())
                    || !verifiedLineageOwner(level)) return false;
            accepted = commit.getAsBoolean();
            return accepted;
        } finally {
            if (!accepted && level.getEntity(body.getUUID()) == body && !body.isRemoved()) body.discard();
            insertingLineage.remove(member.id());
        }
    }

    private long daughterOwnerCount(ServerLevel level, UUID member) {
        return daughterOwnerCount(level, member, null, false);
    }

    private long daughterOwnerCount(ServerLevel level, UUID member, @Nullable Entity ownStagedBody, boolean refreshMoltAliases) {
        return admittedDaughterYoungCount(level, member)
                + (colony.away().hasUnfoldedYoungMember(member) ? 1 : 0)
                + (durableDaughterMoltBlocks(member) || hasDaughterAdultOwner(level, member, ownStagedBody, refreshMoltAliases) ? 1 : 0);
    }

    private long admittedDaughterYoungCount(ServerLevel level, UUID member) {
        return getEggs(level).stream().filter(e -> sameMember(e.commitment(), member)).count()
                + getLarvae(level).stream().filter(l -> sameMember(l.commitment(), member)).count()
                + inside.stream().filter(y -> sameMember(y.commitment(), member)).count()
                + carried.values().stream().filter(y -> sameMember(y.commitment(), member)).count();
    }

    /** Runtime UUID differs from the stable young ID, but can be checked directly even after crossing chunks. */
    static UUID daughterAdultBody(UUID daughter, UUID member) {
        return UUID.nameUUIDFromBytes(("phase8-daughter-molt/1/" + daughter + '/' + member).getBytes(StandardCharsets.UTF_8));
    }

    private boolean hasDaughterAdultOwner(ServerLevel level, UUID member, @Nullable Entity ownStagedBody, boolean refresh) {
        UUID adultBody = daughterAdultBody(id, member);
        if (colony.away().isFrozen(adultBody)) return true; // positive known old owner, not proof it is still alive
        Entity loaded = level.getEntity(adultBody);
        if (loaded != null && loaded != ownStagedBody) return true; // malformed/conflicting direct address also blocks
        long now = level.getGameTime();
        if (refresh || daughterMoltAliasesAt != now) {
            daughterMoltAliasesAt = now;
            // Transitional PDC rows from a prior candidate have random native UUIDs. Index only the
            // bounded existing nest query once per tick, with a fresh scoped check at true molt CAS.
            daughterMoltAliases = level.getEntitiesOfClass(AbstractAntEntity.class, colony.nestArea(),
                    adult -> adult.getPersistentData().contains(DAUGHTER_MOLT));
        }
        return daughterMoltAliases.stream().anyMatch(adult -> adult != ownStagedBody && !adult.isRemoved()
                && rememberMoltMember(adult, member));
    }

    private static boolean sameMember(@Nullable Commitment identity, UUID member) {
        return identity != null && member.equals(identity.id());
    }

    /** All the eggs of this colony around the nest: in the nursery, lying where the queen laid them, or dropped on the way. */
    public List<AntEggEntity> getEggs(Level level) {
        boolean trial = firstSoldierTrial();
        return level.getEntitiesOfClass(AntEggEntity.class, colony.nestArea(), egg -> egg.isAlive()
                && id.equals(egg.getColonyId()) && !egg.inertLineage() && allowsEggCommitment(egg.commitment())
                && (!(level instanceof ServerLevel server) || egg.lineageClockCompatible(server, colony))
                && (!trial || !colony.away().isFrozen(egg.getUUID())));
    }

    public int countEggs(Level level) {
        return getEggs(level).size();
    }

    /** The eggs that no worker has put in its place yet (not in the nursery or a garden, and not set down by a worker). */
    public List<AntEggEntity> getLooseEggs(Level level) {
        Set<BlockPos> cells = new HashSet<>(colony.nest().getNurseryCells(level));
        cells.addAll(keptGardenCells(level));
        return getEggs(level).stream().filter(egg -> !egg.isPlaced() && !cells.contains(egg.blockPosition())).toList();
    }

    /** Whether this block is a floor cell of the nursery or a garden room (so an egg lying there is being kept and will hatch). */
    public boolean isInNursery(Level level, BlockPos pos) {
        return colony.nest().getNurseryCells(level).contains(pos) || keptGardenCells(level).contains(pos);
    }

    private List<BlockPos> keptGardenCells(Level level) {
        Nest nest = colony.nest();
        return nest.phase6Cathedral() ? nest.phase6StructuralGardenCells(level).stream()
                .filter(pos -> Nest.isDugOut(level, pos)).toList() : nest.getGardenCells(level);
    }

    /**
     * How much a larva (or nymph) growing into this caste (null: a worker) eats before it grows up: the profile's larva
     * meal, or the bigger meal of the soldier it is growing into (in a colony with soldiers, see {@link Soldiers#mealFor}).
     */
    public int mealFor(@Nullable String growsInto) {
        ColonyHooks.Castes castes = colony.hooks().first(ColonyHooks.CASTES);
        return castes == null ? colony.profile().brood().larvaMeal() : castes.mealFor(growsInto);
    }

    public int mealFor(@Nullable String growsInto, @Nullable Commitment commitment) {
        return LineageBrood.isReproductive(commitment) && lineageCare() != null
                ? LineageBrood.MEAL : mealFor(growsInto);
    }

    /** The first physical/counted serving fixes any still-open ordinary path. */
    Young chooseAtFirstServing(Level level, Young young) {
        var previous = young.commitment();
        if (previous == null || !LineageBrood.isOpen(previous.path()) || lineageCare() == null) return young;
        var mapped = LineageBrood.sex(previous) == LineageBrood.Sex.MALE ? WorkerPath.MALE_SECOND : WorkerPath.FEMALE_OPEN;
        Young normal = hatched(level, new Commitment(previous.id(), mapped));
        return Young.larva(young.fed(), young.left(), normal.growsInto()).withCommitment(normal.commitment());
    }

    public void chooseAtFirstServing(ServerLevel level, AntLarvaEntity larva) {
        var prior = larva.commitment();
        Young decision = chooseAtFirstServing(level, Young.larva(larva.getFed(), 0, null).withCommitment(prior));
        if (decision.commitment() == prior) return;
        larva.setCommitment(decision.commitment());
        larva.setGrowsInto(colony, decision.growsInto());
        larva.setMeal(mealFor(decision.growsInto(), decision.commitment()));
    }

    public record LineageYoung(Commitment commitment, boolean eligible) {}

    final LineageArrivals arrivals = new LineageArrivals();

    public boolean reconcileLineageArrivals(ServerLevel level) {
        return arrivals.reconcile(level, colony);
    }

    /** Terrain presence alone is not a census. The entity-region read must be finished, with
     * no refused registration, unknown body, or unfolded owner still outstanding. */
    public boolean completeLineageCensus(ServerLevel level) {
        if (lineageCare() == null || !insertingLineage.isEmpty() || colony.away().hasUnfoldedYoung()
                || !reconcileLineageArrivals(level)) return false;
        var area = colony.nestArea();
        var min = BlockPos.containing(area.minX, area.minY, area.minZ);
        var max = BlockPos.containing(area.maxX, area.maxY, area.maxZ);
        if (!level.hasChunksAt(min, max)) return false;
        for (int x = min.getX() >> 4; x <= max.getX() >> 4; x++) {
            for (int z = min.getZ() >> 4; z <= max.getZ() >> 4; z++) {
                if (!level.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.asLong(x, z))) return false;
            }
        }
        return level.getEntitiesOfClass(AntEggEntity.class, area, egg -> egg.isAlive() && id.equals(egg.getColonyId())
                        && !colony.away().isFoldedIn(egg.getUUID())
                        && (egg.inertLineage() || !allowsEggCommitment(egg.commitment()) || !egg.lineageClockCompatible(level, colony))).isEmpty()
                && level.getEntitiesOfClass(AntLarvaEntity.class, area, larva -> larva.isAlive() && id.equals(larva.getColonyId())
                        && !colony.away().isFoldedIn(larva.getUUID()) && (larva.inertLineage() || !larva.lineageClockCompatible(level)
                            || !allowsTrialCommitment(larva.commitment(), larva.getGrowsInto(colony)))).isEmpty();
    }

    /** Only positive authoritative forms. Frozen, never-folded rows remain unresolved until their owner joins. */
    public List<LineageYoung> lineageYoung(ServerLevel level) {
        if (lineageCare() == null) return List.of();
        var out = new ArrayList<LineageYoung>(12);
        for (AntEggEntity egg : getEggs(level)) addLineageYoung(out, egg.commitment(), true);
        for (AntLarvaEntity larva : getLarvae(level)) addLineageYoung(out, larva.commitment(), larva.getFed() < 2);
        for (Young young : inside) addLineageYoung(out, young.commitment(), young.isEgg() || young.fed() < 2);
        for (Young young : carried.values()) addLineageYoung(out, young.commitment(), true);
        return List.copyOf(out);
    }

    private static void addLineageYoung(List<LineageYoung> out, @Nullable Commitment commitment, boolean firstStage) {
        if (LineageBrood.isProtected(commitment)) {
            out.add(new LineageYoung(commitment, firstStage || LineageBrood.isReproductive(commitment)));
        }
    }

    public boolean uniqueLineageYoung(ServerLevel level, @Nullable Commitment commitment) {
        if (commitment != null && colony.royalLineage().isPresent() && !reconcileLineageArrivals(level)
                && arrivals.blocks(commitment.id())) return false;
        if (hasDaughterBirth()) {
            var care = lineageCare();
            if (!isVerifiedDaughter(level) || commitment == null || !insertingLineage.isEmpty() || care == null) return false;
            UUID member = commitment.id();
            return !care.ownsMature(member) && !durableDaughterMoltBlocks(member)
                    && !hasDaughterAdultOwner(level, member, null, false) && !colony.away().hasUnfoldedYoungMember(member)
                    && admittedDaughterYoungCount(level, member) == 1;
        }
        if (commitment == null || colony.royalLineage().isEmpty()) return true;
        // A worker or soldier commitment sharing the same member also owns it. Never count only
        // the still-convertible paths. A folded tombstone, unlike an unfolded row, is not an owner.
        var care = lineageCare();
        return care != null && !insertingLineage.contains(commitment.id()) && !care.ownsMature(commitment.id())
                && !colony.away().hasUnfoldedYoungMember(commitment.id())
                && admittedDaughterYoungCount(level, commitment.id()) == 1;
    }

    /** C1 owns the already-made reservation; compare-and-commit the one real representation. */
    public boolean prepareLineageYoung(ServerLevel level, UUID member, LineageBrood.Sex sex) {
        var matching = lineageYoung(level).stream().filter(x -> x.commitment().id().equals(member)).toList();
        if (matching.size() != 1 || !matching.getFirst().eligible() || LineageBrood.sex(matching.getFirst().commitment()) != sex) return false;
        var prior = matching.getFirst().commitment();
        if (!uniqueLineageYoung(level, prior)) return false;
        if (LineageBrood.isReproductive(prior)) return true;
        var selected = LineageBrood.reproductiveChoice(prior, LineageBrood.CandidateStage.VIABLE_FIRST_LARVA, sex);
        if (selected == null) return false;
        for (var egg : getEggs(level)) {
            if (prior.equals(egg.commitment())) {
                egg.setCommitment(selected);
                return true;
            }
        }
        for (var larva : getLarvae(level)) {
            if (prior.equals(larva.commitment())) {
                larva.setCommitment(selected);
                larva.setMeal(mealFor(null, selected));
                return true;
            }
        }
        for (int i = 0; i < inside.size(); i++) {
            if (prior.equals(inside.get(i).commitment())) {
                inside.set(i, inside.get(i).withCommitment(selected));
                return true;
            }
        }
        for (var slot : carried.entrySet()) {
            if (prior.equals(slot.getValue().commitment())) {
                slot.setValue(slot.getValue().withCommitment(selected));
                return true;
            }
        }
        return false;
    }

    boolean matureLineage(ServerLevel level, Commitment commitment, @Nullable net.minecraft.world.phys.Vec3 position) {
        var care = lineageCare();
        return care != null && LineageBrood.isReproductive(commitment) && care.mature(level, commitment, position);
    }

    void lineageLost(ServerLevel level, @Nullable Commitment commitment) {
        var care = lineageCare();
        if (care != null && LineageBrood.isProtected(commitment)) care.lost(level, commitment.id());
    }

    /** The caste a new nymph should grow into besides a worker, or null: soldiers enough, or a species without them (see {@link Soldiers#rankForNewNymph}). */
    @Nullable
    public String soldierWanted(Level level) {
        ColonyHooks.Castes castes = colony.hooks().first(ColonyHooks.CASTES);
        return castes == null ? null : castes.wanted(level);
    }

    /** What an egg of this colony hatches into (an ant larva, a termite nymph: the species' bodies, {@link SpeciesBodies}). */
    private EntityType<AntLarvaEntity> youngType() {
        return SpeciesBodies.of(colony.getSpecies()).young().get();
    }

    /**
     * The egg hatches: a larva (or nymph) takes its place (in the same spot). A termite colony short of soldiers makes
     * the nymph one that grows into a soldier (see {@link Soldiers#rankForNewNymph}).
     */
    public boolean hatchEgg(ServerLevel level, AntEggEntity egg) {
        if (!egg.isAlive() || !id.equals(egg.getColonyId()) || egg.inertLineage() || !allowsEggCommitment(egg.commitment()) || !uniqueLineageYoung(level, egg.commitment())) return false;
        Young hatch = hatched(level, egg.commitment());
        String growsInto = hatch.growsInto();
        AntLarvaEntity larva = new AntLarvaEntity(youngType(), level);
        larva.setColonyId(id);
        LineageIssue.mark(colony, larva);
        larva.setCommitment(hatch.commitment());
        larva.setGrowsInto(colony, growsInto);
        larva.setMeal(mealFor(growsInto, hatch.commitment()));
        larva.moveTo(egg.getX(), egg.getY(), egg.getZ(), egg.getYRot(), 0.0F);
        if (hasDaughterBirth()) {
            var prior = egg.commitment();
            return insertDaughterBody(level, larva, prior, () -> {
                if (level.getEntity(egg.getUUID()) != egg || !egg.isAlive() || !prior.equals(egg.commitment())
                        || !hatch.commitment().equals(larva.commitment()) || !id.equals(larva.getColonyId())
                        || daughterOwnerCount(level, prior.id()) != 2) return false;
                egg.discard();
                return true;
            });
        }
        if (LineageBrood.isProtected(egg.commitment()) ? !insertLineageBody(level, larva, egg.commitment())
                : !level.addFreshEntity(larva)) return false;
        egg.discard();
        return true;
    }

    /** Puts a larva of this colony into the world (used by the tests). */
    public AntLarvaEntity spawnLarva(Level level, double x, double y, double z) {
        AntLarvaEntity larva = newLarva(level, x, y, z);
        level.addFreshEntity(larva);
        return larva;
    }

    private AntLarvaEntity newLarva(Level level, double x, double y, double z) {
        AntLarvaEntity larva = new AntLarvaEntity(youngType(), level);
        larva.setColonyId(id);
        LineageIssue.mark(colony, larva);
        larva.setMeal(mealFor(null));
        larva.moveTo(x, y, z, colony.random().nextFloat() * 360.0F, 0.0F);
        return larva;
    }

    /** All the larvae of this colony around the nest. */
    public List<AntLarvaEntity> getLarvae(Level level) {
        boolean trial = firstSoldierTrial();
        return level.getEntitiesOfClass(AntLarvaEntity.class, colony.nestArea(), larva -> larva.isAlive()
                && id.equals(larva.getColonyId()) && (!trial || !colony.away().isFrozen(larva.getUUID()))
                && !larva.inertLineage()
                && (!(level instanceof ServerLevel server) || larva.lineageClockCompatible(server))
                && (!(LineageBrood.isProtected(larva.commitment()) || majorTrialSoldier(larva.commitment()))
                        || allowsTrialCommitment(larva.commitment(), larva.getGrowsInto(colony))));
    }

    public int countLarvae(Level level) {
        return getLarvae(level).size();
    }

    /** Eggs and larvae together (the real ones and the ones that are numbers). */
    public int countBrood(Level level) {
        return countEggs(level) + countLarvae(level) + inside.size() + carried.size()
                + (firstSoldierTrial() ? colony.away().waitingYoung(null) : 0);
    }

    // --- young as numbers (the brain, part 2) ----------------------------------------------------------------------

    /** A young one becomes a number (it was frozen while the colony went away, or laid while away). */
    void addInside(Young young) {
        inside.add(young);
    }

    /** Tests only: a young one that is a number, as if it had been frozen. */
    public void addInsideForTests(Young young) {
        addInside(young);
    }

    /** Tests only: the young that are numbers now (a copy). */
    public List<Young> youngInsideForTests() {
        return List.copyOf(inside);
    }

    /** How many young are numbers now. */
    public int insideCount() {
        return inside.size();
    }

    /** The young that are numbers (the list itself: {@link NestLife} moves their clocks on). */
    List<Young> young() {
        return inside;
    }

    /** How many of the larvae (nymphs) that are numbers grow into this caste (a soldier; null: a worker). */
    public int insideGrowingInto(@Nullable String caste) {
        int count = 0;
        for (Young young : inside) {
            if (!young.isEgg() && java.util.Objects.equals(young.growsInto(), caste)) {
                count++;
            }
        }
        return count;
    }

    /**
     * The larva that is a number and has eaten least so far, and is not full yet (index in {@link #young}), or -1: the
     * hungriest is fed first.
     */
    int hungriestInside() {
        return hungriestInside(null, true);
    }

    int hungriestInside(@Nullable ServerLevel level, boolean foundingFat) {
        int best = -1;
        for (int i = 0; i < inside.size(); i++) {
            Young young = inside.get(i);
            if (young.isEgg() || young.fed() >= mealFor(young.growsInto(), young.commitment())
                    || hasDaughterBirth() && (level == null || !uniqueLineageYoung(level, young.commitment()))
                    || LineageBrood.isProtected(young.commitment())
                            && (foundingFat || level == null || !uniqueLineageYoung(level, young.commitment()))) {
                continue;
            }
            if (best < 0 || young.fed() < inside.get(best).fed()
                    || young.fed() == inside.get(best).fed() && young.left() > inside.get(best).left()) {
                best = i;
            }
        }
        return best;
    }

    /** The larva that is a number at this index gets a piece of food: its hunger clock starts over. */
    void feedInside(int index) {
        Young young = inside.get(index);
        inside.set(index, Young.larva(young.fed() + 1, 0, young.growsInto()).withCommitment(young.commitment()));
    }

    /**
     * The young that are numbers come back as real eggs and larvae, each on a free spot of the nursery (or a garden, or
     * the queen's room) that no player can see, the clocks going on from where they stopped. Those with no such spot yet
     * wait. True if any came back.
     */
    public boolean comeOutForTests(ServerLevel level) {
        return comeOut(level, List.of());
    }

    boolean comeOut(ServerLevel level, List<net.minecraft.world.phys.Vec3> eyes) {
        if (hasDaughterBirth() && !insertingLineage.isEmpty()) return false;
        boolean changed = false;
        for (java.util.Iterator<Young> it = inside.iterator(); it.hasNext(); ) {
            Young young = it.next();
            boolean daughter = hasDaughterBirth();
            boolean protectedYoung = daughter || LineageBrood.isProtected(young.commitment());
            if (protectedYoung && !uniqueLineageYoung(level, young.commitment())) continue;
            BlockPos spot = pickEggSpot(level, colony.random());
            if (spot == null) {
                break; // no room: later
            }
            double height = restingHeight(level, spot);
            net.minecraft.world.phys.Vec3 at = net.minecraft.world.phys.Vec3.atBottomCenterOf(spot).add(0, Math.max(0, height), 0);
            if (height < 0 || !Population.outOfSight(level, at.add(0, 0.1, 0), eyes)) {
                continue; // a player can see that spot (or something lies there): try the next one, the rest later
            }
            long now = level.getGameTime();
            if (young.isEgg()) {
                AntEggEntity egg = protectedYoung ? newEgg(level, at.x, at.y, at.z) : spawnEgg(level, at.x, at.y, at.z);
                egg.setCommitment(young.commitment());
                egg.setPlaced(true);
                egg.setHatchAt(now + (young.left() < 0 ? colony.profile().brood().hatchTicks() : young.left()));
                if (daughter) {
                    if (!insertDaughterBody(level, egg, young.commitment(), () -> young.commitment().equals(egg.commitment())
                            && id.equals(egg.getColonyId()) && daughterOwnerCount(level, young.commitment().id()) == 2)) continue;
                } else if (protectedYoung && !insertLineageBody(level, egg, young.commitment())) continue;
            } else {
                AntLarvaEntity larva = protectedYoung ? newLarva(level, at.x, at.y, at.z) : spawnLarva(level, at.x, at.y, at.z);
                larva.setCommitment(young.commitment());
                larva.setGrowsInto(colony, young.growsInto());
                larva.setMeal(mealFor(young.growsInto(), young.commitment()));
                larva.setFed(young.fed());
                larva.setLastFed(protectedYoung ? Math.max(0, now - young.left()) : now - young.left());
                if (daughter) {
                    if (!insertDaughterBody(level, larva, young.commitment(), () -> young.commitment().equals(larva.commitment())
                            && id.equals(larva.getColonyId()) && daughterOwnerCount(level, young.commitment().id()) == 2)) continue;
                } else if (protectedYoung && !insertLineageBody(level, larva, young.commitment())) continue;
            }
            it.remove();
            changed = true;
        }
        return changed;
    }

    void save(net.minecraft.nbt.CompoundTag tag) {
        arrivals.save(tag, id);
        var birth = colony.royalLineage().map(RoyalLineage::birth).orElse(null);
        if (birth != null && daughterClutchMoltKnown) {
            var row = new CompoundTag();
            row.putInt("format", 1);
            row.putUUID("owner", id);
            row.putUUID("pair", birth.pair());
            row.putLong("boundAt", birth.boundAt());
            row.putInt("mask", daughterClutchMoltMask);
            tag.put(DAUGHTER_CLUTCH_MOLT_KEY, row);
        }
        net.minecraft.nbt.ListTag list = new net.minecraft.nbt.ListTag();
        for (Young young : inside) {
            net.minecraft.nbt.CompoundTag entry = new net.minecraft.nbt.CompoundTag();
            entry.putBoolean("egg", young.isEgg());
            entry.putLong("left", young.left());
            entry.putInt("fed", young.fed());
            if (young.growsInto() != null) {
                entry.putString("rank", savedAs(colony, young.growsInto()));
            }
            Commitment.save(entry, young.commitment());
            list.add(entry);
        }
        tag.put("youngInside", list);
        if (!carried.isEmpty()) {
            var loads = new net.minecraft.nbt.ListTag();
            carried.forEach((carrier, egg) -> {
                var entry = new net.minecraft.nbt.CompoundTag();
                entry.putUUID("carrier", carrier);
                entry.putLong("left", egg.left());
                Commitment.save(entry, egg.commitment());
                loads.add(entry);
            });
            tag.put("carriedEggs", loads);
        }
    }

    void load(net.minecraft.nbt.CompoundTag tag) {
        carried.clear();
        if (colony.version() != 0) {
            var loads = tag.getList("carriedEggs", net.minecraft.nbt.Tag.TAG_COMPOUND);
            for (int i = 0; i < loads.size(); i++) {
                var entry = loads.getCompound(i);
                var identity = java.util.Objects.requireNonNull(Commitment.load(entry), "Missing egg identity");
                if (carried.put(entry.getUUID("carrier"), Young.egg(entry.getLong("left")).withCommitment(identity)) != null)
                    throw new IllegalArgumentException("Two eggs for one carrier");
            }
        }
        inside.clear();
        net.minecraft.nbt.ListTag list = tag.getList("youngInside", net.minecraft.nbt.Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            net.minecraft.nbt.CompoundTag entry = list.getCompound(i);
            String growsInto = entry.contains("rank") ? fromSaved(colony, entry.getString("rank")) : null;
            inside.add(new Young(entry.getBoolean("egg"), entry.getLong("left"), entry.getInt("fed"), growsInto, colony.version() == 0 ? null : Commitment.load(entry)));
        }
    }

    /** Called after all colony parts read their markers. Raw rows also catch a new tag in an old-version save. */
    void validateLoadedTrialCommitments(net.minecraft.nbt.CompoundTag tag) {
        arrivals.load(tag, colony);
        loadDaughterClutchMolt(tag);
        Set<UUID> owners = new HashSet<>();
        Set<UUID> protectedBrood = new HashSet<>();
        var inside = tag.getList("youngInside", net.minecraft.nbt.Tag.TAG_COMPOUND);
        for (int i = 0; i < inside.size(); i++) {
            var entry = inside.getCompound(i);
            if (LineageBrood.isProtectedSaveName(entry.getString("workerPath"))) validateLineageRow(entry, Store.INSIDE);
            else validateLoadedTrialCommitment(entry, entry.contains("egg", net.minecraft.nbt.Tag.TAG_BYTE)
                    && !entry.getBoolean("egg"));
            claimLoadedTrialBroodOwner(entry, owners, protectedBrood);
        }
        var held = tag.getList("carriedEggs", net.minecraft.nbt.Tag.TAG_COMPOUND);
        for (int i = 0; i < held.size(); i++) {
            var entry = held.getCompound(i);
            if (LineageBrood.isProtectedSaveName(entry.getString("workerPath"))) validateLineageRow(entry, Store.CARRIED);
            else validateLoadedTrialCommitment(entry, false);
            claimLoadedTrialBroodOwner(entry, owners, protectedBrood);
        }
        var frozen = tag.getCompound("away").getList("frozen", net.minecraft.nbt.Tag.TAG_COMPOUND);
        for (int i = 0; i < frozen.size(); i++) {
            var entry = frozen.getCompound(i);
            // A folded row only tells an old body to disappear. Its existing commitment
            // has already moved into the colony, so it owns neither a meal nor a second birth.
            if (hasDaughterBirth() && !LineageBrood.isBoolean(entry, "folded"))
                throw new IllegalArgumentException("Malformed daughter frozen ownership marker");
            if (!entry.getBoolean("folded")) claimLoadedTrialBroodOwner(entry, owners, protectedBrood);
        }
    }

    private void loadDaughterClutchMolt(CompoundTag saved) {
        if (saved.getAllKeys().stream().anyMatch(key -> key.startsWith(DAUGHTER_CLUTCH_MOLT_KEY) && !key.equals(DAUGHTER_CLUTCH_MOLT_KEY)))
            throw new IllegalArgumentException("Unsupported daughter clutch molt companion");
        var raw = saved.get(DAUGHTER_CLUTCH_MOLT_KEY);
        var birth = colony.royalLineage().map(RoyalLineage::birth).orElse(null);
        daughterClutchMoltMask = 0;
        daughterClutchMoltKnown = raw != null || birth == null || colony.queenCare().getEggsLaid() == 0
                && colony.getCount(Caste.WORKER) == 0 && countSavedYoungForVirgin(saved) == 0;
        if (raw == null) return; // preserve an ambiguous missing pre-feature companion on future saves
        if (birth == null || !(raw instanceof CompoundTag row) || !row.getAllKeys().equals(DAUGHTER_CLUTCH_MOLT_FIELDS)
                || !row.contains("format", Tag.TAG_INT) || row.getInt("format") != 1
                || !row.hasUUID("owner") || !id.equals(row.getUUID("owner"))
                || !row.hasUUID("pair") || !birth.pair().equals(row.getUUID("pair"))
                || !row.contains("boundAt", Tag.TAG_LONG) || birth.boundAt() != row.getLong("boundAt")
                || !row.contains("mask", Tag.TAG_INT)) throw new IllegalArgumentException("Unsupported daughter clutch molt owner");
        int laid = colony.queenCare().getEggsLaid();
        int original = colony.profile().founding().orElseThrow().eggs();
        int limit = Math.min(laid, Math.min(DAUGHTER_CLUTCH_ORDINALS, saved.getBoolean("secondBatch") ? DAUGHTER_CLUTCH_ORDINALS : original));
        int mask = row.getInt("mask");
        if (limit < 0 || (mask & ~((1 << limit) - 1)) != 0)
            throw new IllegalArgumentException("Unsupported daughter clutch molt ordinal mask");
        daughterClutchMoltMask = mask;
    }

    private static int countSavedYoungForVirgin(CompoundTag saved) {
        return saved.getList("youngInside", Tag.TAG_COMPOUND).size() + saved.getList("carriedEggs", Tag.TAG_COMPOUND).size()
                + saved.getCompound("away").getList("frozen", Tag.TAG_COMPOUND).size();
    }

    /** Old colonies retain their existing paths; every stable live young of an exact daughter has one owner. */
    private void claimLoadedTrialBroodOwner(net.minecraft.nbt.CompoundTag entry, Set<UUID> owners, Set<UUID> protectedBrood) {
        if (!entry.hasUUID("broodId")) return;
        UUID broodId = entry.getUUID("broodId");
        String path = entry.getString("workerPath");
        boolean guarded = hasDaughterBirth() || WorkerPath.FEMALE_MAJOR_SOLDIER.name().equals(path) || LineageBrood.isProtectedSaveName(path);
        if (lineageCare() != null && lineageCare().ownsMature(broodId)) {
            throw new IllegalArgumentException("Home adult also recorded as young " + broodId);
        }
        if (!owners.add(broodId) && (guarded || protectedBrood.contains(broodId))) {
            throw new IllegalArgumentException("Duplicate protected trial brood " + broodId + " in colony " + id);
        }
        if (guarded) protectedBrood.add(broodId);
    }

    /** Also shared by the authoritative frozen-copy store. Never upgrade or flatten an unsupported tag. */
    public void validateLoadedTrialCommitment(net.minecraft.nbt.CompoundTag entry, boolean larva) {
        // The outer loader preserves raw data rather than activating even an unknown future path in a legacy save.
        if (LineageBrood.isProtectedSaveName(entry.getString("workerPath"))) {
            validateLineageRow(entry, Store.FROZEN);
            return;
        }
        if (!WorkerPath.FEMALE_MAJOR_SOLDIER.name().equals(entry.getString("workerPath"))) return;
        String caste = larva && entry.contains("rank", net.minecraft.nbt.Tag.TAG_STRING)
                ? fromSaved(colony, entry.getString("rank")) : null;
        if (!entry.hasUUID("broodId") || !allowsTrialCommitment(Commitment.load(entry), caste)) {
            throw new IllegalArgumentException("Unsupported trial major brood for colony " + id);
        }
    }

    private enum Store { INSIDE, CARRIED, FROZEN }

    private void validateLineageRow(net.minecraft.nbt.CompoundTag row, Store store) {
        final int number = net.minecraft.nbt.Tag.TAG_INT, ticks = net.minecraft.nbt.Tag.TAG_LONG;
        if (lineageCare() == null || !row.hasUUID("broodId") || row.contains("rank") || !row.contains("left", ticks))
            throw new IllegalArgumentException("Unsupported lineage brood for colony " + id);
        var member = Commitment.load(row);
        long left = row.getLong("left");
        boolean egg;
        switch (store) {
            case INSIDE -> {
                if (!row.getAllKeys().equals(Set.of("egg", "left", "fed", "broodId", "workerPath"))
                        || !LineageBrood.isBoolean(row, "egg") || !row.contains("fed", number))
                    throw new IllegalArgumentException("Malformed numeric lineage stage");
                egg = row.getBoolean("egg");
            }
            case CARRIED -> {
                if (!row.getAllKeys().equals(Set.of("carrier", "left", "broodId", "workerPath")) || !row.hasUUID("carrier"))
                    throw new IllegalArgumentException("Malformed carried lineage stage");
                egg = true;
            }
            case FROZEN -> {
                var kind = row.getString("kind");
                if (!row.getAllKeys().equals(Set.of("id", "kind", "caste", "grownUpAt", "load", "left", "fed",
                                "broodId", "workerPath", "frozenAt", "folded", "lastMeal"))
                        || !row.hasUUID("id") || !("EGG".equals(kind) || "LARVA".equals(kind))
                        || !row.contains("caste", net.minecraft.nbt.Tag.TAG_STRING) || !row.getString("caste").isEmpty()
                        || !row.contains("grownUpAt", ticks) || row.getLong("grownUpAt") != 0
                        || !"NONE".equals(row.getString("load")) || !row.contains("fed", number)
                        || !row.contains("frozenAt", ticks) || row.getLong("frozenAt") < 0 || row.getLong("frozenAt") == Long.MAX_VALUE
                        || !LineageBrood.isBoolean(row, "folded")
                        || !row.contains("lastMeal", ticks) || row.getLong("lastMeal") != Colony.NOT_SET)
                    throw new IllegalArgumentException("Malformed frozen lineage stage");
                egg = "EGG".equals(kind);
            }
            default -> throw new IllegalStateException();
        }
        int fed = row.getInt("fed");
        if (!LineageBrood.isProtected(member) || !LineageBrood.validPortions(member, fed)
                || (egg ? fed != 0 || left < -1 || left > colony.profile().brood().hatchTicks()
                        : left < 0 || left > Math.max((long) colony.profile().brood().larvaStarveTicks(), HARDEN_TICKS) + 20))
            throw new IllegalArgumentException("Invalid saved lineage stage or clock");
    }

    /** The word a young one's caste is saved under (the soldiers' "MINOR", "MAJOR", as before step 9c: old saves load). */
    public static String savedAs(Colony colony, String caste) {
        for (ColonyHooks.Castes castes : colony.hooks().all(ColonyHooks.CASTES)) {
            String word = castes.savedAs(caste);
            if (word != null) {
                return word;
            }
        }
        throw new IllegalStateException("no caste " + caste + " in " + colony.getSpecies());
    }

    /** The caste saved under this word ({@link #savedAs}). */
    public static String fromSaved(Colony colony, String word) {
        for (ColonyHooks.Castes castes : colony.hooks().all(ColonyHooks.CASTES)) {
            String caste = castes.fromSaved(word);
            if (caste != null) {
                return caste;
            }
        }
        throw new IllegalArgumentException("no caste saved as " + word + " in " + colony.getSpecies());
    }

    /** Whether there are as many young (eggs and larvae, in the nursery or lying about) as there may be: the queen is not fed then. */
    public boolean isFull(Level level) {
        return countBrood(level) >= colony.profile().brood().maxYoung();
    }

    /** The cells that eggs and larvae lie in (nothing else is put there). */
    public Set<BlockPos> getBroodCells(Level level) {
        Set<BlockPos> cells = new HashSet<>();
        for (AntEggEntity egg : getEggs(level)) {
            cells.add(egg.blockPosition());
        }
        for (AntLarvaEntity larva : getLarvae(level)) {
            cells.add(larva.blockPosition());
        }
        return cells;
    }

    /**
     * The larva has eaten enough: a new worker (or the soldier it was growing into) takes its place and joins the
     * colony (as one of the numbers inside the nest, see {@link Population#hatchesIntoNumbers}, when no more real ones are
     * wanted and nobody can see it). False (the larva stays) while the colony has as many workers as it may (the profile's max_workers); a
     * termite nymph waiting for that turns into one growing into a soldier if the colony is short of soldiers (it then
     * eats the soldier's bigger meal first). Soldiers are not held back by the workers' cap.
     */
    public boolean hatchLarva(ServerLevel level, AntLarvaEntity larva) {
        if (!larva.isAlive() || !id.equals(larva.getColonyId()) || !insertingLineage.isEmpty()) return false;
        String growsInto = larva.getGrowsInto(colony);
        if (larva.inertLineage() || !allowsTrialCommitment(larva.commitment(), growsInto)
                || !uniqueLineageYoung(level, larva.commitment())) return false;
        if (LineageBrood.isProtected(larva.commitment())) {
            if (!LineageBrood.isReproductive(larva.commitment()) || larva.getFed() < LineageBrood.MEAL
                    || larva.getLastFed() == Colony.NOT_SET || level.getGameTime() - larva.getLastFed() < HARDEN_TICKS
                    || !matureLineage(level, larva.commitment(), larva.position())) return false;
            larva.discard();
            return true;
        }
        if (trialSoldier(larva.commitment()) && (!larva.isFull() || growsInto == null
                || larva.getLastFed() == Colony.NOT_SET || level.getGameTime() - larva.getLastFed() < HARDEN_TICKS)) {
            return false;
        }
        if (growsInto != null) {
            return hatchSoldier(level, larva, growsInto);
        }
        if (colony.getCount(Caste.WORKER) >= colony.profile().colony().maxWorkers()) {
            if (committedWorker(larva.commitment()) || firstSoldierTrial()) return false;
            String wanted = soldierWanted(level);
            if (wanted != null) {
                larva.setGrowsInto(colony, wanted);
                larva.setMeal(mealFor(wanted));
            }
            return false;
        }
        var place = maturityPlace(level, Caste.WORKER, larva.position());
        if (place == Population.MaturityPlace.WAIT) return false;
        if (place == Population.MaturityPlace.NUMBERS) {
            if (requiresNativeDaughterClutchMolt(larva.commitment())) return false;
            // The colony has all the real workers it wants and nobody sees it: the new worker is one of the numbers.
            addAdult(Caste.WORKER, level.getGameTime(), larva.commitment());
            larva.discard();
            return true;
        }
        return growUp(level, larva, Caste.WORKER); // a young worker: a nurse first
    }

    void addAdult(String caste, long now, @Nullable Commitment commitment) {
        if (commitment != null && commitment.path() == WorkerPath.MALE_SECOND) {
            colony.population().addSecondWorkers(now, 1);
        } else {
            colony.population().addNewMembers(caste, now, 1);
        }
    }

    private Population.MaturityPlace maturityPlace(ServerLevel level, String caste, net.minecraft.world.phys.Vec3 at) {
        var castes = colony.hooks().first(ColonyHooks.CASTES);
        return colony.population().maturityPlace(level, caste, at, castes != null && castes.strictTrialBodyCap());
    }

    /** The nymph has eaten a soldier's meal: a soldier of this kind takes its place and joins the colony. */
    private boolean hatchSoldier(ServerLevel level, AntLarvaEntity larva, String caste) {
        var place = maturityPlace(level, caste, larva.position());
        if (place == Population.MaturityPlace.WAIT) return false;
        if (place == Population.MaturityPlace.NUMBERS) {
            colony.population().addNewMembers(caste, level.getGameTime(), 1);
            larva.discard();
            return true;
        }
        return growUp(level, larva, caste);
    }

    /** The real mob of this caste (the species' body, {@link SpeciesBodies}) takes the young one's place and joins the colony. */
    private boolean growUp(ServerLevel level, AntLarvaEntity larva, String caste) {
        EntityType<? extends AbstractAntEntity> type = SpeciesBodies.of(colony.getSpecies()).typeFor(caste, colony.random());
        AbstractAntEntity grown = type == null ? null : type.create(level);
        if (!(grown instanceof ColonyBorn born)) {
            return false;
        }
        grown.moveTo(larva.getX(), larva.getY(), larva.getZ(), larva.getYRot(), 0.0F);
        if (committedWorker(larva.commitment()) && grown instanceof Population.WorkerForms forms) {
            forms.restoreWorkerForm(colony, larva.commitment().path() == WorkerPath.MALE_SECOND);
        }
        if (hasDaughterBirth()) {
            var commitment = larva.commitment();
            int clutchBit = commitment == null ? 0 : daughterClutchBit(commitment.id());
            if (commitment == null || !exactFreshClutchMolt(commitment, clutchBit, caste)
                    || !larva.isFull() || !caste.equals(grown.nestCaste())
                    || level.getEntity(larva.getUUID()) != larva || !uniqueLineageYoung(level, commitment)
                    || daughterOwnerCount(level, commitment.id(), null, true) != 1
                    || level.getBlockCollisions(grown, grown.getBoundingBox()).iterator().hasNext()) return false;
            long now = level.getGameTime();
            grown.setUUID(daughterAdultBody(id, commitment.id()));
            // This body has no population owner yet. A synchronous join listener may hurt or
            // remove it; neither death accounting nor first-tick auto-join may reach a colony.
            grown.keepOutOfColonies();
            grown.setGrownUpAt(now);
            return insertDaughterBody(level, grown, commitment, () -> {
                if (grown.getColonyId() != null || grown.getGrownUpAt() != now || !caste.equals(grown.nestCaste())
                        || level.getEntity(larva.getUUID()) != larva || !larva.isAlive() || !larva.isFull()
                        || !commitment.equals(larva.commitment()) || !exactFreshClutchMolt(commitment, clutchBit, caste)
                        || daughterOwnerCount(level, commitment.id(), grown, true) != 1
                        || !grown.getUUID().equals(daughterAdultBody(id, commitment.id()))
                        || committedWorker(commitment) && grown instanceof Population.WorkerForms forms
                                && forms.secondWorkerForm() != (commitment.path() == WorkerPath.MALE_SECOND)
                        || Caste.WORKER.equals(caste) && colony.getCount(caste) >= colony.profile().colony().maxWorkers()
                        || level.getBlockCollisions(grown, grown.getBoundingBox()).iterator().hasNext()) return false;
                grown.comeOutOfNest(colony, now); // actual server entity exists; no callbacks between ownership and count
                born.lastMealAsYoung(now);
                recordDaughterMolt(grown, commitment, now);
                daughterClutchMoltMask |= clutchBit; // same SavedData mutation as the real registered body count
                colony.setCount(caste, colony.getCount(caste) + 1);
                larva.discard();
                ColonyManager.get(level).markChanged();
                return true;
            });
        }
        if (colony.royalLineage().isPresent()) {
            // A pre-join body has no authority to decrement this household on death. The
            // fully fed larva remains the only owner until the exact registered adult wins.
            var member = larva.commitment();
            if (member == null || !larva.isFull() || level.getEntity(larva.getUUID()) != larva
                    || lineageOwners(level, member.id()) != 1 || !caste.equals(grown.nestCaste())) return false;
            var source = larva.getUUID();
            long now = level.getGameTime();
            int fed = larva.getFed(), meal = larva.getMeal();
            grown.keepOutOfColonies();
            grown.setGrownUpAt(now);
            return stageLineageBody(level, grown, member, () -> {
                if (grown.getColonyId() != null || grown.getGrownUpAt() != now || !caste.equals(grown.nestCaste())
                        || level.getEntity(source) != larva || !larva.isAlive() || !id.equals(larva.getColonyId())
                        || !member.equals(larva.commitment()) || !larva.position().equals(grown.position())
                        || larva.getFed() != fed || larva.getMeal() != meal || !larva.isFull()
                        || !java.util.Objects.equals(larva.getGrowsInto(colony), Caste.WORKER.equals(caste) ? null : caste)
                        || lineageOwners(level, member.id()) != 1 || level.getGameTime() != now
                        || committedWorker(member) && grown instanceof Population.WorkerForms forms
                                && forms.secondWorkerForm() != (member.path() == WorkerPath.MALE_SECOND)
                        || Caste.WORKER.equals(caste) && colony.getCount(caste) >= colony.profile().colony().maxWorkers()
                        || maturityPlace(level, caste, larva.position()) != Population.MaturityPlace.BODY) return false;
                born.joinColony(colony);
                born.lastMealAsYoung(now);
                larva.discard();
                ColonyManager.get(level).markChanged();
                return true;
            });
        }
        born.joinColony(colony);
        grown.setGrownUpAt(level.getGameTime());
        born.lastMealAsYoung(level.getGameTime()); // (a soldier just had its last meal as a nymph)
        level.addFreshEntity(grown);
        larva.discard();
        return true;
    }

    /** A larva has starved: it dies and leaves a body, which the workers carry to the refuse chamber. */
    public void starveLarva(ServerLevel level, AntLarvaEntity larva) {
        lineageLost(level, larva.commitment());
        colony.refuse().spawnCorpse(level, larva.getX(), larva.getY(), larva.getZ());
        level.sendParticles(ParticleTypes.SMOKE, larva.getX(), larva.getY() + 0.1, larva.getZ(), 4, 0.05, 0.03, 0.05, 0.01);
        larva.discard();
    }

    /** A free spot for an egg (one of {@link #eggSpots}, at random), or null if there is none. */
    @Nullable
    public BlockPos pickEggSpot(Level level, RandomSource random) {
        List<BlockPos> spots = eggSpots(level);
        return spots.isEmpty() ? null : spots.get(random.nextInt(spots.size()));
    }

    /**
     * The free spots for an egg, empty if there is none: in the nursery if any of it is dug out, then in a garden room
     * (termites: on the fungus comb, or on the floor beside it), otherwise (or when those are full) on the floor of the
     * queen's room. The nursery and the gardens are the preferred places, not a must.
     */
    public List<BlockPos> eggSpots(Level level) {
        Set<BlockPos> taken = getBroodCells(level);
        Nest nest = colony.nest();
        List<BlockPos> possibleGardens = nest.phase6Cathedral() ? nest.phase6StructuralGardenCells(level).stream()
                .filter(nest.phase6ReachableFloor(level)::contains).toList() : nest.getGardenCells(level);
        for (List<BlockPos> cells : List.of(nest.getNurseryCells(level), possibleGardens, nest.getHomeRoomCells(level))) {
            List<BlockPos> free = new ArrayList<>();
            List<BlockPos> onBed = new ArrayList<>();
            for (BlockPos pos : cells) {
                if (taken.contains(pos)) {
                    continue;
                }
                BlockState state = level.getBlockState(pos);
                if (state.isAir()) {
                    free.add(pos);
                } else if (GardenBed.isBed(state)) {
                    onBed.add(pos);
                }
            }
            // On a garden bed first (the fungus comb), where the young will find their food.
            List<BlockPos> from = !onBed.isEmpty() ? onBed : free;
            if (!from.isEmpty()) {
                return from;
            }
        }
        return List.of();
    }

    /**
     * How high over the bottom of this cell an egg or a young one lies: on top of a garden bed (a fungus comb), otherwise
     * on the floor.
     * -1 if nothing can be put there (a block in the way).
     */
    public static double restingHeight(Level level, BlockPos spot) {
        BlockState state = level.getBlockState(spot);
        if (state.isAir()) {
            return 0.0;
        }
        return state.getBlock() instanceof GardenBed bed ? bed.restingHeight(state) : -1.0;
    }

    /** Transfer the actual egg. A second nurse arriving late cannot take it too. */
    public boolean pickUpEgg(ServerLevel level, AbstractAntEntity worker, AntEggEntity egg) {
        return !egg.isPlaced() && takeEgg(level, worker, egg);
    }

    /** The co-founder may gather an already incubating worker egg within the royal room. */
    public boolean gatherFoundingEgg(ServerLevel level, AbstractAntEntity founder, AntEggEntity egg) {
        return colony.version() != 0 && founder == colony.getKing(level) && committedWorker(egg.commitment())
                && colony.nest().getHomeRoomCells(level).contains(egg.blockPosition())
                && egg.isPlaced() && takeEgg(level, founder, egg);
    }

    private boolean takeEgg(ServerLevel level, AbstractAntEntity worker, AntEggEntity egg) {
        if (!egg.isAlive() || !id.equals(egg.getColonyId()) || !id.equals(worker.getColonyId())
                || egg.inertLineage() || !allowsEggCommitment(egg.commitment()) || !uniqueLineageYoung(level, egg.commitment()) || !worker.isAlive() || worker.hasFullMandibles() || carried.containsKey(worker.getUUID())) return false;
        if (colony.version() != 0) {
            var identity = egg.commitment() != null ? egg.commitment() : new Commitment(egg.getUUID(), WorkerPath.UNDECIDED);
            long left = egg.getHatchAt() < 0 ? -1 : Math.max(0, egg.getHatchAt() - level.getGameTime());
            var carrier = worker.getUUID();
            var load = Young.egg(left).withCommitment(identity);
            if (colony.royalLineage().isPresent()) {
                if (!verifiedLineageOwner(level) || level.getEntity(carrier) != worker
                        || level.getEntity(egg.getUUID()) != egg) return false;
                // Discard posts a synchronous leave event. All three owner witnesses must
                // agree before it can save, release the load, or kill the new carrier.
                carried.put(carrier, load);
                mirrorKingCargo(carrier, true);
                worker.setCarryingEgg(true);
                ColonyManager.get(level).markChanged();
                egg.discard();
                // A nested transition owns its result. Never rewrite a stale flag or tell
                // the founding goal to restore a king record after that king died.
                return carried.get(carrier) == load && level.getEntity(carrier) == worker
                        && worker.isAlive() && worker.isCarryingEgg() && id.equals(worker.getColonyId());
            }
            carried.put(carrier, load);
            ColonyManager.get(level).markChanged();
        }
        egg.discard();
        worker.setCarryingEgg(true);
        return true;
    }

    private void mirrorKingCargo(UUID carrier, boolean held) {
        var pair = colony.royalLineage().orElse(null);
        if (pair == null || !carrier.equals(pair.king())) return;
        var care = lineageCare();
        if (care != null) care.kingCargo(carrier, held);
    }

    public boolean holdsEgg(UUID carrier) {
        return carried.containsKey(carrier);
    }

    public boolean holdsProtectedEgg(UUID carrier) {
        Young held = carried.get(carrier);
        return held != null && (hasDaughterBirth() || LineageBrood.isProtected(held.commitment())
                || lineageCare() != null && committedWorker(held.commitment()));
    }

    public void foldCarriedEgg(UUID carrier) {
        Young held = carried.get(carrier);
        if (held != null && held.commitment() != null && insertingLineage.contains(held.commitment().id())) {
            deferredCarrierFolds.add(carrier);
            return;
        }
        if (held == null && colony.royalLineage().isPresent()) return; // no legacy flag-only credit
        Young egg = carried.remove(carrier);
        mirrorKingCargo(carrier, false);
        addInside(egg == null ? Young.egg(-1) : egg); // legacy flag-only load
    }

    private void releaseEggLoad(Level level, AbstractAntEntity worker, AntEggEntity egg) {
        Young load = carried.remove(worker.getUUID());
        if (load != null) {
            mirrorKingCargo(worker.getUUID(), false);
            egg.setCommitment(load.commitment());
            if (load.left() >= 0) egg.setHatchAt(level.getGameTime() + load.left());
            if (level instanceof ServerLevel server) ColonyManager.get(server).markChanged();
        }
        worker.setCarryingEgg(false);
    }

    private boolean putDownProtectedEgg(Level level, AbstractAntEntity worker, boolean placed, double x, double y, double z) {
        var load = carried.get(worker.getUUID());
        if (load == null || !(level instanceof ServerLevel server) || !allowsEggCommitment(load.commitment())
                || !uniqueLineageYoung(server, load.commitment())) return false;
        var egg = newEgg(server, x, y, z);
        egg.setCommitment(load.commitment());
        egg.setPlaced(placed);
        if (load.left() >= 0) egg.setHatchAt(level.getGameTime() + load.left());
        UUID carrier = worker.getUUID();
        long hatchAt = egg.getHatchAt();
        try {
            return stageLineageBody(server, egg, load.commitment(), () -> {
                if (carried.get(carrier) != load || server.getEntity(carrier) != worker || !carrier.equals(worker.getUUID())
                        || !worker.isCarryingEgg() || !id.equals(worker.getColonyId()) || !id.equals(egg.getColonyId())
                        || !load.commitment().equals(egg.commitment()) || egg.isPlaced() != placed || egg.getHatchAt() != hatchAt
                        || lineageOwners(server, load.commitment().id()) != 2) return false;
                releaseEggLoad(server, worker, egg);
                return true;
            });
        } finally {
            // A death nested inside the native join cannot fold the in-flight egg. Resolve
            // the exact surviving record only after the outer offer has committed or rolled back.
            if (!insertingLineage.contains(load.commitment().id()) && deferredCarrierFolds.remove(carrier)
                    && carried.get(carrier) == load) {
                foldCarriedEgg(carrier);
                worker.setCarryingEgg(false);
                ColonyManager.get(server).markChanged();
            }
        }
    }

    public void dropEgg(ServerLevel level, AbstractAntEntity worker) {
        if (worker.isCarryingEgg() && id.equals(worker.getColonyId())) {
            if (holdsProtectedEgg(worker.getUUID())) {
                putDownProtectedEgg(level, worker, false, worker.getX(), worker.getY(), worker.getZ());
            } else {
                releaseEggLoad(level, worker, spawnEgg(level, worker.getX(), worker.getY(), worker.getZ()));
            }
        }
    }

    /** A worker puts its egg down at {@code spot}. False if another egg lies there (the worker looks for another spot). */
    public boolean placeEgg(Level level, BlockPos spot) {
        return placeEgg(level, spot, null);
    }

    public boolean placeEgg(Level level, BlockPos spot, @Nullable AbstractAntEntity worker) {
        if (hasDaughterBirth() && (worker == null || !holdsProtectedEgg(worker.getUUID()))) return false;
        if (worker != null && (!worker.isCarryingEgg() || !id.equals(worker.getColonyId()))) return false;
        double height = restingHeight(level, spot);
        if (height < 0) {
            return false;
        }
        if (getBroodCells(level).contains(spot)) {
            return false;
        }
        if (worker != null && holdsProtectedEgg(worker.getUUID())) {
            return putDownProtectedEgg(level, worker, true, spot.getX() + 0.5, spot.getY() + height, spot.getZ() + 0.5);
        }
        var egg = spawnEgg(level, spot.getX() + 0.5, spot.getY() + height, spot.getZ() + 0.5);
        egg.setPlaced(true);
        if (worker != null) releaseEggLoad(level, worker, egg);
        return true;
    }

    /**
     * The egg nearest to {@code near} that a worker should carry to its place, or null: only when there is a free spot
     * for it, not one that already lies in its place, not one another worker is on its way to. {@code avoid}: eggs
     * this worker found no way to.
     */
    @Nullable
    public AntEggEntity findLooseEgg(Level level, BlockPos near, Set<UUID> avoid) {
        if (pickEggSpot(level, colony.random()) == null) {
            return null;
        }
        claimedEggs.prune(level.getGameTime());
        AntEggEntity best = null;
        double bestDistance = Double.MAX_VALUE;
        for (AntEggEntity egg : getLooseEggs(level)) {
            if (claimedEggs.contains(egg.getUUID()) || avoid.contains(egg.getUUID())) {
                continue;
            }
            double distance = egg.distanceToSqr(near.getX() + 0.5, near.getY() + 0.5, near.getZ() + 0.5);
            if (distance < bestDistance) {
                best = egg;
                bestDistance = distance;
            }
        }
        return best;
    }

    /** A worker is on its way to this egg: the others leave it alone for a while. */
    public void claimEgg(Level level, AntEggEntity egg) {
        claimedEggs.put(egg.getUUID(), level.getGameTime() + EGG_CLAIM_TICKS);
    }

    public void releaseEgg(AntEggEntity egg) {
        claimedEggs.remove(egg.getUUID());
    }
}

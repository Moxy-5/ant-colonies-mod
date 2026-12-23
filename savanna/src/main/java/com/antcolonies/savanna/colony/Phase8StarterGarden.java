package com.antcolonies.savanna.colony;

import java.util.LinkedHashMap;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.LineageBrood.Sex;
import com.antcolonies.colony.RoyalLineage;
import com.antcolonies.colony.RoyalLineage.BirthOrigin;
import com.antcolonies.savanna.sandbox.TermiteSandboxSession;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;

/**
 * Daughter-local provenance for one paid first comb. Not a food store and not the birth or starter-transfer authority.
 * In R4, only the native cut, close handoff, and completed physical pack may stand behind these detached transitions.
 */
public final class Phase8StarterGarden {
    private static final int FORMAT = 1;
    private static final long NONE = -1;
    static final int MAX_PENDING = 16;
    static final long CARGO_TICKS = 6_000;
    private static final Set<String> ROOT = Set.of("format", "origin", "clock", "pending");
    private static final Set<String> DONE_ROOT = Set.of("format", "origin", "clock", "pending", "comb");
    private static final Set<String> ORIGIN = Set.of("arena", "plot", "pair", "daughter", "site", "starter", "bound");
    private static final Set<String> CUT = Set.of("fragment", "cutter", "carrier", "plant", "cut", "arrived");
    private static final Set<String> COMB = Set.of("cut", "bed", "packed", "threads");
    private static final Set<String> TRACKING = Set.of("cut", "bed", "packed", "threads", "freshStack");

    public enum Status { DORMANT, CONSUMED, HELD }

    /** No garden companion or special behavior for ordinary parents or old saves. */
    static @Nullable BirthOrigin birth(Colony colony) {
        return colony.royalLineage().map(RoyalLineage::birth).orElse(null);
    }

    static @Nullable BirthOrigin exactBirth(ServerLevel level, Colony colony) {
        var birth = birth(colony);
        if (birth == null || !level.getServer().isSameThread() || !FoodCycle.processing(colony)
                || !colony.lineageClockValid(level.getGameTime()) || !birth.daughter().equals(colony.getId())
                || birth.site() != colony.getCenter().asLong()
                || ColonyManager.get(level).getColony(colony.getId()) != colony) return null;
        var scene = TermiteSandboxSession.get(level);
        return scene.matchesBirthAnchor(level, birth) && scene.matchesCommittedSealPointer(
                birth.arena(), birth.plot(), birth.pair(), birth.daughter(), birth.sealedAt()) ? birth : null;
    }

    public static @Nullable Status status(ServerLevel level, Colony colony) {
        if (birth(colony) == null) return null;
        var exact = exactBirth(level, colony);
        if (exact == null) return Status.HELD;
        var garden = FoodCycle.starterGarden(colony);
        var state = garden == null ? Status.DORMANT : garden.status(exact, level.getGameTime());
        if (state != Status.HELD && (state == Status.CONSUMED) != colony.food().hasHadFood()) return Status.HELD;
        return state;
    }

    public static @Nullable FirstComb firstComb(ServerLevel level, Colony colony) {
        var garden = FoodCycle.starterGarden(colony);
        return garden == null || !colony.food().hasHadFood() ? null
                : garden.firstComb(exactBirth(level, colony), level.getGameTime());
    }

    private record Owner(UUID arena, int plot, UUID pair, UUID daughter, BlockPos site, UUID starter, long boundAt) {
        Owner {
            Objects.requireNonNull(arena);
            Objects.requireNonNull(pair);
            Objects.requireNonNull(daughter);
            Objects.requireNonNull(starter);
            site = site.immutable();
            if (arena.equals(daughter) || pair.equals(daughter) || pair.equals(arena)
                    || starter.equals(daughter) || starter.equals(arena) || starter.equals(pair)
                    || plot < 0 || plot > 2 || boundAt < 0 || boundAt == Long.MAX_VALUE)
                throw new IllegalArgumentException("Malformed daughter garden owner");
        }

        static Owner of(BirthOrigin birth) {
            var male = new Phase8DepartureAuthority.Member(birth.kingNatal(), birth.kingMember(), Sex.MALE);
            if (!Phase8DepartureAuthority.starterToken(male).equals(birth.starter()))
                throw new IllegalArgumentException("Daughter garden has a noncanonical starter");
            return new Owner(birth.arena(), birth.plot(), birth.pair(), birth.daughter(),
                    BlockPos.of(birth.site()), birth.starter(), birth.boundAt());
        }
    }

    private record Cut(UUID fragment, UUID cutter, UUID carrier, BlockPos plant, long cutAt, long arrivedAt) {
        Cut {
            Objects.requireNonNull(fragment);
            Objects.requireNonNull(cutter);
            Objects.requireNonNull(carrier);
            plant = plant.immutable();
            if (cutAt < 0 || arrivedAt < cutAt || fragment.equals(cutter) || fragment.equals(carrier)
                    || arrivedAt - cutAt > CARGO_TICKS)
                throw new IllegalArgumentException("Invalid first-comb cargo");
        }
        Cut transfer(UUID next, long now) { return new Cut(fragment, cutter, next, plant, cutAt, now); }
    }

    /** What the first real plant created, not a credit for the starter. -1 threads means no attributable observation. */
    public record FirstComb(UUID starter, UUID fragment, UUID cutter, UUID processor, BlockPos plant, BlockPos bed,
                           long cutAt, long packedAt, long threadsAt) {}

    /** An in-thread check only. Not persisted and not a second cargo owner. */
    static final class Permit {
        private final Phase8StarterGarden ledger;
        private final Cut cut;
        private final BlockPos bed;
        private final long time;

        private Permit(Phase8StarterGarden ledger, Cut cut, BlockPos bed, long time) {
            this.ledger = ledger;
            this.cut = cut;
            this.bed = bed.immutable();
            this.time = time;
        }
    }

    private final Owner owner;
    private final LinkedHashMap<UUID, Cut> pending = new LinkedHashMap<>();
    private long clock;
    private @Nullable FirstComb comb;
    private @Nullable Cut packed;
    // Exact, continuously observed all-fresh stack containing the paid bottom layer.
    // Zero is conservative: broken continuity or a pre-tracking save. This NEVER gates food or growth.
    private int freshStack;

    private Phase8StarterGarden(Owner owner) {
        this.owner = owner;
        clock = owner.boundAt();
    }

    static Phase8StarterGarden dormant(BirthOrigin birth) {
        return new Phase8StarterGarden(Owner.of(birth));
    }

    Status status(@Nullable BirthOrigin exactBirth, long now) {
        if (!matches(exactBirth, now)) return Status.HELD;
        return comb == null ? Status.DORMANT : Status.CONSUMED;
    }

    @Nullable FirstComb firstComb(@Nullable BirthOrigin exactBirth, long now) {
        return status(exactBirth, now) == Status.CONSUMED ? comb : null;
    }

    private boolean matches(@Nullable BirthOrigin birth, long now) {
        if (birth == null || now < clock) return false;
        try { return owner.equals(Owner.of(birth)); }
        catch (IllegalArgumentException unsupported) { return false; }
    }

    private boolean validCut(Cut cut) {
        return cut.cutAt() >= owner.boundAt() && cut.arrivedAt() <= clock
                && !cut.fragment().equals(owner.starter()) && !cut.fragment().equals(owner.daughter())
                && !cut.cutter().equals(owner.daughter()) && !cut.carrier().equals(owner.daughter());
    }

    private boolean admissibleBed(BlockPos bed) {
        // Only a plausibility bound for the *first* room, not a permission to write a block. The physical adapter
        // must still prove the exact loaded owned garden cell, empty accepting surface, path and present actor.
        return Math.abs((long) bed.getX() - owner.site().getX()) <= 16
                && Math.abs((long) bed.getY() - owner.site().getY()) <= 16
                && Math.abs((long) bed.getZ() - owner.site().getZ()) <= 16;
    }

    boolean sawCut(BirthOrigin birth, UUID fragment, UUID cutter, BlockPos plant, long now) {
        if (status(birth, now) != Status.DORMANT || pending.containsKey(fragment)) return false;
        if (fragment.equals(owner.starter()) || fragment.equals(owner.daughter())
                || fragment.equals(cutter) || cutter.equals(owner.daughter())) return false;
        pending.values().removeIf(prior -> now - prior.cutAt() > CARGO_TICKS);
        if (pending.size() >= MAX_PENDING) return false;
        pending.put(fragment, new Cut(fragment, cutter, cutter, plant, now, now));
        clock = now;
        return true;
    }

    /** A supported native handoff updates the exact held owner, but does not copy the token or report a deposit. */
    boolean transferred(BirthOrigin birth, UUID fragment, UUID from, UUID to, long now) {
        if (status(birth, now) != Status.DORMANT || from.equals(to) || to.equals(owner.daughter()) || to.equals(fragment))
            return false;
        var cut = pending.get(fragment);
        if (cut == null || !cut.carrier().equals(from) || now - cut.cutAt() > CARGO_TICKS) return false;
        pending.put(fragment, cut.transfer(to, now));
        clock = now;
        return true;
    }

    /** Only a valid, loaded dormant authority may conclude this held fragment can no longer qualify. */
    boolean positivelyInvalidCut(BirthOrigin exact, UUID fragment, UUID holder, long now) {
        if (status(exact, now) != Status.DORMANT) return false;
        var cut = pending.get(fragment);
        return cut == null || !holder.equals(cut.carrier()) || now - cut.cutAt() > CARGO_TICKS;
    }

    /** Revocation is for a positively observed owner drop, never inferred by a chunk/body going missing. */
    boolean dropped(BirthOrigin birth, UUID fragment, UUID carrier, long now) {
        if (status(birth, now) != Status.DORMANT) return false;
        var cut = pending.get(fragment);
        if (cut == null || !cut.carrier().equals(carrier)) return false;
        pending.remove(fragment);
        clock = now;
        return true;
    }

    boolean wasPacked(BirthOrigin birth, UUID fragment, long now) {
        return status(birth, now) == Status.CONSUMED && comb.fragment().equals(fragment);
    }

    @Nullable Permit launchPacking(BirthOrigin birth, UUID fragment, UUID carrier, BlockPos bed, long now) {
        if (status(birth, now) != Status.DORMANT || !admissibleBed(bed)) return null;
        var cut = pending.get(fragment);
        if (cut == null || !cut.carrier().equals(carrier) || cut.plant().equals(bed)
                || now - cut.cutAt() > CARGO_TICKS) return null;
        return new Permit(this, cut, bed, now);
    }

    /**
     * The adapter invokes this only after the real block stayed at the owned bed, synchronously with its native substrate receipt.
     * It writes provenance only. No block, entity, starter stock, layer count, hunger, or meal is changed here.
     */
    boolean packed(BirthOrigin birth, Permit permit, long now, int priorLayers, int freshLayers, int edibleTips) {
        if (permit.ledger != this || permit.time != now || priorLayers != 0 || freshLayers != 1 || edibleTips != 0
                || status(birth, now) != Status.DORMANT || !permit.cut.equals(pending.get(permit.cut.fragment()))) return false;
        packed = permit.cut;
        comb = new FirstComb(owner.starter(), packed.fragment(), packed.cutter(), packed.carrier(),
                packed.plant(), permit.bed, packed.cutAt(), now, NONE);
        pending.clear();
        freshStack = 1;
        clock = now;
        return true;
    }

    /** A harvested or unmarked layer may go on top. A bottom withdrawal or unexplained change ends the proof. */
    void changedStack(BlockPos at, int before, int after, boolean initialPacking) {
        if (freshStack == 0 || comb == null || !comb.bed().equals(at)) return;
        if (initialPacking && before == 0 && freshStack == 1 && after == 1) return;
        freshStack = before == freshStack && after == before + 1
                && after <= com.antcolonies.savanna.block.FungusCombBlock.MAX_COMB_LAYERS ? after : 0;
    }

    /** A native block removal revokes only unfinished evidence. It cannot restore a starter or erase history. */
    public static boolean revokeBed(Colony child, BlockPos at) {
        var garden = FoodCycle.starterGarden(child);
        if (garden == null || garden.freshStack == 0 || garden.comb == null
                || !child.getId().equals(garden.owner.daughter()) || !garden.comb.bed().equals(at)) return false;
        garden.freshStack = 0;
        return true;
    }

    /** Native ripenOne changes the lowest fresh layer first, including when several ripen in one update. */
    boolean sawThreads(BirthOrigin birth, BlockPos at, long now, int beforeFresh, int afterRipe, int totalLayers) {
        var first = firstComb(birth, now);
        if (first == null || first.threadsAt() != NONE || !first.bed().equals(at) || now <= first.packedAt()
                || freshStack == 0 || freshStack != totalLayers || beforeFresh != totalLayers
                || afterRipe < 1 || afterRipe > beforeFresh) return false;
        freshStack = 0;
        comb = new FirstComb(first.starter(), first.fragment(), first.cutter(), first.processor(), first.plant(), first.bed(),
                first.cutAt(), first.packedAt(), now);
        clock = now;
        return true;
    }

    CompoundTag save() {
        var tag = new CompoundTag();
        tag.putInt("format", FORMAT);
        tag.put("origin", saveOwner(owner));
        tag.putLong("clock", clock);
        var rows = new ListTag();
        pending.values().forEach(cut -> rows.add(saveCut(cut)));
        tag.put("pending", rows);
        if (comb != null) {
            var result = new CompoundTag();
            result.put("cut", saveCut(Objects.requireNonNull(packed)));
            result.putLong("bed", comb.bed().asLong());
            result.putLong("packed", comb.packedAt());
            result.putLong("threads", comb.threadsAt());
            if (freshStack != 0) result.putInt("freshStack", freshStack);
            tag.put("comb", result);
        }
        return tag;
    }

    /** Unknown or malformed bytes must be kept by the caller; do not resume an undecodable garden as dormant. */
    static Phase8StarterGarden load(Tag raw) {
        if (!(raw instanceof CompoundTag tag) || !tag.getAllKeys().equals(tag.contains("comb") ? DONE_ROOT : ROOT)
                || !tag.contains("format", Tag.TAG_INT) || tag.getInt("format") != FORMAT
                || !tag.contains("origin", Tag.TAG_COMPOUND) || !tag.contains("clock", Tag.TAG_LONG)
                || !(tag.get("pending") instanceof ListTag rows) || rows.size() > MAX_PENDING)
            throw new IllegalArgumentException("Unsupported first-comb record");
        var result = new Phase8StarterGarden(loadOwner(tag.getCompound("origin")));
        result.clock = tag.getLong("clock");
        if (result.clock < result.owner.boundAt() || result.clock == Long.MAX_VALUE)
            throw new IllegalArgumentException("Impossible starter garden clock");
        for (Tag candidate : rows) {
            var cut = loadCut(candidate);
            if (!result.validCut(cut) || result.pending.putIfAbsent(cut.fragment(), cut) != null)
                throw new IllegalArgumentException("Invalid or duplicate first-comb cargo");
        }
        if (tag.contains("comb")) {
            if (!rows.isEmpty() || !tag.contains("comb", Tag.TAG_COMPOUND))
                throw new IllegalArgumentException("Consumed starter cannot also hold pending proof");
            var combTag = tag.getCompound("comb");
            boolean tracking = combTag.contains("freshStack");
            if (!combTag.getAllKeys().equals(tracking ? TRACKING : COMB) || !combTag.contains("bed", Tag.TAG_LONG)
                    || !combTag.contains("packed", Tag.TAG_LONG) || !combTag.contains("threads", Tag.TAG_LONG))
                throw new IllegalArgumentException("Unsupported first-comb evidence");
            var cut = loadCut(combTag.get("cut"));
            var bed = BlockPos.of(combTag.getLong("bed"));
            long packedAt = combTag.getLong("packed"), threads = combTag.getLong("threads");
            if (!result.validCut(cut) || !result.admissibleBed(bed) || bed.equals(cut.plant()) || packedAt < cut.arrivedAt()
                    || packedAt - cut.cutAt() > CARGO_TICKS || packedAt > result.clock
                    || threads != NONE && (threads <= packedAt || threads > result.clock)
                    || result.clock != (threads == NONE ? packedAt : threads))
                throw new IllegalArgumentException("Contradictory first-comb evidence");
            if (tracking) {
                int count = combTag.getInt("freshStack");
                if (!combTag.contains("freshStack", Tag.TAG_INT) || threads != NONE || count < 1
                        || count > com.antcolonies.savanna.block.FungusCombBlock.MAX_COMB_LAYERS)
                    throw new IllegalArgumentException("Invalid first bed continuity");
                result.freshStack = count;
            }
            result.packed = cut;
            result.comb = new FirstComb(result.owner.starter(), cut.fragment(), cut.cutter(), cut.carrier(), cut.plant(), bed,
                    cut.cutAt(), packedAt, threads);
        }
        return result;
    }

    private static CompoundTag saveOwner(Owner owner) {
        var tag = new CompoundTag();
        tag.putUUID("arena", owner.arena());
        tag.putInt("plot", owner.plot());
        tag.putUUID("pair", owner.pair());
        tag.putUUID("daughter", owner.daughter());
        tag.putLong("site", owner.site().asLong());
        tag.putUUID("starter", owner.starter());
        tag.putLong("bound", owner.boundAt());
        return tag;
    }

    private static Owner loadOwner(CompoundTag tag) {
        if (!tag.getAllKeys().equals(ORIGIN) || !tag.hasUUID("arena") || !tag.contains("plot", Tag.TAG_INT)
                || !tag.hasUUID("pair") || !tag.hasUUID("daughter") || !tag.contains("site", Tag.TAG_LONG)
                || !tag.hasUUID("starter") || !tag.contains("bound", Tag.TAG_LONG))
            throw new IllegalArgumentException("Unsupported starter garden owner");
        return new Owner(tag.getUUID("arena"), tag.getInt("plot"), tag.getUUID("pair"), tag.getUUID("daughter"),
                BlockPos.of(tag.getLong("site")), tag.getUUID("starter"), tag.getLong("bound"));
    }

    private static CompoundTag saveCut(Cut cut) {
        var tag = new CompoundTag();
        tag.putUUID("fragment", cut.fragment());
        tag.putUUID("cutter", cut.cutter());
        tag.putUUID("carrier", cut.carrier());
        tag.putLong("plant", cut.plant().asLong());
        tag.putLong("cut", cut.cutAt());
        tag.putLong("arrived", cut.arrivedAt());
        return tag;
    }

    private static Cut loadCut(@Nullable Tag raw) {
        if (!(raw instanceof CompoundTag tag) || !tag.getAllKeys().equals(CUT)
                || !tag.hasUUID("fragment") || !tag.hasUUID("cutter") || !tag.hasUUID("carrier")
                || !tag.contains("plant", Tag.TAG_LONG) || !tag.contains("cut", Tag.TAG_LONG)
                || !tag.contains("arrived", Tag.TAG_LONG))
            throw new IllegalArgumentException("Unsupported first-comb cargo");
        return new Cut(tag.getUUID("fragment"), tag.getUUID("cutter"), tag.getUUID("carrier"),
                BlockPos.of(tag.getLong("plant")), tag.getLong("cut"), tag.getLong("arrived"));
    }
}

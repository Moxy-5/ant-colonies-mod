package com.antcolonies.colony;

import java.util.UUID;
import java.util.Set;
import java.util.Objects;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import org.jetbrains.annotations.Nullable;

/**
 * The incumbent pair of an explicitly opted-in trial, independent of whether either entity is loaded.
 * Values are replaced, not edited: a caller can use the incumbent generation as a compare-and-set guard.
 */
public record RoyalLineage(long generation, UUID queen, UUID king, long queenDiedAt, long kingDiedAt,
                           long fertilityEndsAt, long clockAt, UUID queenMember, UUID kingMember,
                           @Nullable Attempt attempt, @Nullable PaidEgg firstPaidEgg, @Nullable BirthOrigin birth) {
    public static final String KEY = "phase8Royal";
    public static final long NO_TIME = -1L;
    private static final int FORMAT = 1;

    public enum Role { QUEEN, KING }

    /** Species-owned entity stamps participate in every framework royal lookup without a species dependency. */
    public interface Body {
        boolean servesRoyalHousehold(Colony colony, Role role);
    }

    public enum Status { WAITING, RAISING, FAILED, RESTORED }

    public record PaidEgg(UUID member, long at) {}

    /** One immutable in-child mirror of C4's exact seal. It cannot authorize a new or second birth. */
    public record BirthOrigin(UUID arena, int plot, UUID pair, UUID daughter, long site,
                              UUID queenNatal, UUID queenMember, UUID kingNatal, UUID kingMember,
                              UUID queenBody, UUID kingBody, UUID starter, long starterSource,
                              long starterGeneration, long starterObservedAt, long startDeparture, long sealedAt, long boundAt) {
        private static final Set<String> KEYS = Set.of("format", "arena", "plot", "pair", "daughter", "site",
                "queenNatal", "queenMember", "kingNatal", "kingMember", "queenBody", "kingBody",
                "starter", "starterSource", "starterGeneration", "starterObservedAt", "startDeparture", "sealedAt", "boundAt");

        public BirthOrigin {
            Objects.requireNonNull(arena);
            Objects.requireNonNull(pair);
            Objects.requireNonNull(daughter);
            Objects.requireNonNull(queenNatal);
            Objects.requireNonNull(queenMember);
            Objects.requireNonNull(kingNatal);
            Objects.requireNonNull(kingMember);
            Objects.requireNonNull(queenBody);
            Objects.requireNonNull(kingBody);
            Objects.requireNonNull(starter);
            if (plot < 0 || daughter.equals(arena) || daughter.equals(queenNatal) || daughter.equals(kingNatal)
                    || queenMember.equals(kingMember) || queenNatal.equals(queenMember) || kingNatal.equals(kingMember)
                    || queenBody.equals(kingBody) || queenBody.equals(queenMember) || queenBody.equals(kingMember)
                    || kingBody.equals(queenMember) || kingBody.equals(kingMember)
                    || starter.equals(queenMember) || starter.equals(kingMember) || starterGeneration <= 0
                    || starterGeneration == Long.MAX_VALUE || starterObservedAt < 0 || startDeparture < starterObservedAt
                    || startDeparture - starterObservedAt > 1_200 || sealedAt < startDeparture || boundAt < sealedAt || boundAt == Long.MAX_VALUE) {
                throw new IllegalArgumentException("Invalid daughter birth mirror");
            }
        }

        private CompoundTag save() {
            var tag = new CompoundTag();
            tag.putInt("format", 1);
            tag.putUUID("arena", arena);
            tag.putInt("plot", plot);
            tag.putUUID("pair", pair);
            tag.putUUID("daughter", daughter);
            tag.putLong("site", site);
            tag.putUUID("queenNatal", queenNatal);
            tag.putUUID("queenMember", queenMember);
            tag.putUUID("kingNatal", kingNatal);
            tag.putUUID("kingMember", kingMember);
            tag.putUUID("queenBody", queenBody);
            tag.putUUID("kingBody", kingBody);
            tag.putUUID("starter", starter);
            tag.putLong("starterSource", starterSource);
            tag.putLong("starterGeneration", starterGeneration);
            tag.putLong("starterObservedAt", starterObservedAt);
            tag.putLong("startDeparture", startDeparture);
            tag.putLong("sealedAt", sealedAt);
            tag.putLong("boundAt", boundAt);
            return tag;
        }

        private static BirthOrigin load(@Nullable Tag raw, UUID owner, long site) {
            if (!(raw instanceof CompoundTag tag) || !tag.getAllKeys().equals(KEYS)
                    || !tag.contains("format", Tag.TAG_INT) || tag.getInt("format") != 1
                    || !tag.contains("plot", Tag.TAG_INT) || !tag.hasUUID("daughter")
                    || !tag.getUUID("daughter").equals(owner) || !tag.contains("site", Tag.TAG_LONG)
                    || tag.getLong("site") != site) {
                throw new IllegalArgumentException("Unsupported daughter birth mirror");
            }
            for (String key : Set.of("arena", "pair", "queenNatal", "queenMember", "kingNatal", "kingMember",
                    "queenBody", "kingBody", "starter")) {
                if (!tag.hasUUID(key)) throw new IllegalArgumentException("Invalid daughter birth " + key);
            }
            for (String key : Set.of("starterSource", "starterGeneration", "starterObservedAt", "startDeparture", "sealedAt", "boundAt")) {
                if (!tag.contains(key, Tag.TAG_LONG)) throw new IllegalArgumentException("Invalid daughter birth " + key);
            }
            return new BirthOrigin(tag.getUUID("arena"), tag.getInt("plot"), tag.getUUID("pair"), owner, site,
                    tag.getUUID("queenNatal"), tag.getUUID("queenMember"), tag.getUUID("kingNatal"),
                    tag.getUUID("kingMember"), tag.getUUID("queenBody"), tag.getUUID("kingBody"),
                    tag.getUUID("starter"), tag.getLong("starterSource"), tag.getLong("starterGeneration"),
                    tag.getLong("starterObservedAt"), tag.getLong("startDeparture"), tag.getLong("sealedAt"), tag.getLong("boundAt"));
        }
    }

    /** Original 8A shape, including its pure test constructors. */
    public RoyalLineage(long generation, UUID queen, UUID king, long queenDiedAt, long kingDiedAt,
                        long fertilityEndsAt, long clockAt, UUID queenMember, UUID kingMember,
                        @Nullable Attempt attempt, @Nullable PaidEgg firstPaidEgg) {
        this(generation, queen, king, queenDiedAt, kingDiedAt, fertilityEndsAt, clockAt, queenMember, kingMember,
                attempt, firstPaidEgg, null);
    }

    /** One journal for the incumbent generation after both are lost. RESTORED receipts refer to the preceding pair. */
    public record Attempt(long generation, Status status, long startedAt, long dueAt,
                          @Nullable UUID female, @Nullable UUID male, long resolvedAt) {
        public Attempt {
            boolean reserves = female != null && male != null && !female.equals(male);
            boolean selecting = status == Status.WAITING || status == Status.RAISING;
            if (status == null || generation < 1 || startedAt < 0 || dueAt <= startedAt
                    || (selecting ? resolvedAt != NO_TIME : resolvedAt < startedAt)
                    || (status == Status.WAITING ? female != null || male != null
                        : status == Status.RAISING || status == Status.RESTORED ? !reserves
                        : !reserves && (female != null || male != null))) {
                throw new IllegalArgumentException("Invalid succession attempt");
            }
        }

        public boolean pending() { return status == Status.WAITING || status == Status.RAISING; }
        public boolean reserves(UUID member) { return status == Status.RAISING && (member.equals(female) || member.equals(male)); }

        private CompoundTag save() {
            var tag = new CompoundTag();
            tag.putLong("generation", generation);
            tag.putString("status", status.name());
            tag.putLong("startedAt", startedAt);
            tag.putLong("dueAt", dueAt);
            tag.putLong("resolvedAt", resolvedAt);
            if (female != null) tag.putUUID("female", female);
            if (male != null) tag.putUUID("male", male);
            return tag;
        }

        private static Attempt load(Tag raw) {
            if (!(raw instanceof CompoundTag tag) || !tag.contains("generation", Tag.TAG_LONG)
                    || !tag.contains("status", Tag.TAG_STRING) || !tag.contains("startedAt", Tag.TAG_LONG)
                    || !tag.contains("dueAt", Tag.TAG_LONG) || !tag.contains("resolvedAt", Tag.TAG_LONG)
                    || tag.contains("female") != tag.hasUUID("female") || tag.contains("male") != tag.hasUUID("male")
                    || tag.size() != 5 + (tag.hasUUID("female") ? 1 : 0) + (tag.hasUUID("male") ? 1 : 0)) {
                throw new IllegalArgumentException("Invalid saved succession attempt");
            }
            return new Attempt(tag.getLong("generation"), Status.valueOf(tag.getString("status")),
                    tag.getLong("startedAt"), tag.getLong("dueAt"),
                    tag.hasUUID("female") ? tag.getUUID("female") : null,
                    tag.hasUUID("male") ? tag.getUUID("male") : null, tag.getLong("resolvedAt"));
        }
    }

    public RoyalLineage {
        // A restoration supersedes the previous occupants. Same-tick receipts and deaths are legal;
        // the most recent surviving appointment (or the daughter's birth) is an inclusive lower bound.
        long bound = birth == null ? 0 : birth.boundAt;
        boolean restored = attempt != null && attempt.status == Status.RESTORED;
        long tenure = restored ? attempt.resolvedAt : bound;
        if (generation < 1 || generation == Long.MAX_VALUE || queen == null || king == null || queen.equals(king)
                || clockAt < 0 || !validEvent(queenDiedAt, clockAt) || !validEvent(kingDiedAt, clockAt)
                || queenMember == null || kingMember == null || queenMember.equals(kingMember)
                || generation == 1 && (firstPaidEgg != null || (birth == null
                        ? !queen.equals(queenMember) || !king.equals(kingMember)
                        : !queen.equals(birth.queenBody) || !king.equals(birth.kingBody)
                            || !queenMember.equals(birth.queenMember) || !kingMember.equals(birth.kingMember)))
                || bound > clockAt || attempt != null && attempt.startedAt < bound
                || queenDiedAt != NO_TIME && queenDiedAt < tenure || kingDiedAt != NO_TIME && kingDiedAt < tenure
                || (generation > 1 || birth != null) && (queen.equals(queenMember) || queen.equals(kingMember)
                        || king.equals(queenMember) || king.equals(kingMember))
                || firstPaidEgg != null && (firstPaidEgg.member == null || firstPaidEgg.at < tenure || firstPaidEgg.at > clockAt
                        || queenDiedAt != NO_TIME && firstPaidEgg.at > queenDiedAt
                        || kingDiedAt != NO_TIME && firstPaidEgg.at >= fertilityEndsAt
                        || firstPaidEgg.member.equals(queen) || firstPaidEgg.member.equals(king)
                        || firstPaidEgg.member.equals(queenMember) || firstPaidEgg.member.equals(kingMember))
                || attempt != null && (attempt.status == Status.RESTORED
                        ? attempt.generation != generation - 1 || !queenMember.equals(attempt.female)
                            || !kingMember.equals(attempt.male) || attempt.resolvedAt > clockAt || attempt.resolvedAt >= attempt.dueAt
                        : attempt.generation != generation || queenDiedAt == NO_TIME || kingDiedAt == NO_TIME
                            || attempt.startedAt != Math.max(queenDiedAt, kingDiedAt) || attempt.startedAt > clockAt
                            || attempt.resolvedAt > clockAt
                            || queen.equals(attempt.female) || queen.equals(attempt.male)
                            || king.equals(attempt.female) || king.equals(attempt.male)
                            || queenMember.equals(attempt.female) || queenMember.equals(attempt.male)
                            || kingMember.equals(attempt.female) || kingMember.equals(attempt.male))
                || generation > 1 && attempt == null
                || (kingDiedAt == NO_TIME ? fertilityEndsAt != NO_TIME : fertilityEndsAt <= kingDiedAt)) {
            throw new IllegalArgumentException("Invalid trial incumbent pair");
        }
    }

    static RoyalLineage newPair(UUID queen, UUID king) {
        return new RoyalLineage(1, queen, king, NO_TIME, NO_TIME, NO_TIME, 0, queen, king, null, null);
    }

    static RoyalLineage bornFrom(BirthOrigin birth) {
        return new RoyalLineage(1, birth.queenBody, birth.kingBody, NO_TIME, NO_TIME, NO_TIME, birth.boundAt,
                birth.queenMember, birth.kingMember, null, null, birth);
    }

    private static boolean validEvent(long event, long clockAt) {
        return event == NO_TIME || event >= 0 && event <= clockAt;
    }

    public boolean hasLivingPair() {
        return queenDiedAt == NO_TIME && kingDiedAt == NO_TIME;
    }

    /** An egg's viability is decided at laying, not retroactively at the hatch boundary. */
    public boolean canLayViable(long now) {
        return now >= clockAt && queenDiedAt == NO_TIME && (kingDiedAt == NO_TIME || now < fertilityEndsAt);
    }

    public boolean bothLost() {
        return queenDiedAt != NO_TIME && kingDiedAt != NO_TIME;
    }

    /** Only a confirmed loss of this occupant and generation can change the clock or the eligibility state. */
    RoyalLineage confirmLoss(Role role, UUID occupant, long expectedGeneration, long now, long broodCycleTicks) {
        if (expectedGeneration != generation || now < clockAt || broodCycleTicks <= 0) return this;
        if (role == Role.QUEEN && queen.equals(occupant) && queenDiedAt == NO_TIME) {
            return new RoyalLineage(generation, queen, king, now, kingDiedAt, fertilityEndsAt, now, queenMember, kingMember, attempt, firstPaidEgg, birth);
        }
        if (role == Role.KING && king.equals(occupant) && kingDiedAt == NO_TIME
                && now <= Long.MAX_VALUE - broodCycleTicks) {
            return new RoyalLineage(generation, queen, king, queenDiedAt, now, now + broodCycleTicks, now, queenMember, kingMember, attempt, firstPaidEgg, birth);
        }
        return this;
    }

    RoyalLineage openAttempt(long duration) {
        if (!bothLost() || attempt != null && attempt.generation == generation
                || duration <= 0 || clockAt > Long.MAX_VALUE - duration) return this;
        return withAttempt(new Attempt(generation, Status.WAITING, clockAt, clockAt + duration, null, null, NO_TIME), clockAt);
    }

    RoyalLineage reserve(long now, UUID female, UUID male) {
        if (attempt == null || attempt.status != Status.WAITING || now < clockAt || now >= attempt.dueAt
                || female == null || male == null || female.equals(male)
                || queen.equals(female) || king.equals(female) || queen.equals(male) || king.equals(male)
                || queenMember.equals(female) || kingMember.equals(male)
                || queenMember.equals(male) || kingMember.equals(female)) return this;
        return withAttempt(new Attempt(generation, Status.RAISING, attempt.startedAt, attempt.dueAt, female, male, NO_TIME), now);
    }

    RoyalLineage fail(long now) {
        if (attempt == null || !attempt.pending() || now < clockAt) return this;
        return withAttempt(new Attempt(generation, Status.FAILED, attempt.startedAt, attempt.dueAt,
                attempt.female, attempt.male, now), now);
    }

    RoyalLineage restored(long now, UUID femaleBody, UUID maleBody) {
        if (attempt == null || attempt.status != Status.RAISING || now < clockAt || now >= attempt.dueAt
                || femaleBody == null || maleBody == null || femaleBody.equals(maleBody)
                || femaleBody.equals(queen) || femaleBody.equals(king) || maleBody.equals(queen) || maleBody.equals(king)
                || attempt.reserves(femaleBody) || attempt.reserves(maleBody)
                || generation >= Long.MAX_VALUE - 1) return this;
        return new RoyalLineage(generation + 1, femaleBody, maleBody, NO_TIME, NO_TIME, NO_TIME, now,
                attempt.female, attempt.male, new Attempt(generation, Status.RESTORED, attempt.startedAt, attempt.dueAt,
                        attempt.female, attempt.male, now), null, birth);
    }

    RoyalLineage notePaidEgg(UUID member, long now) {
        if (generation == 1 || now < clockAt || firstPaidEgg != null || !canLayViable(now) || member == null
                || member.equals(queen) || member.equals(king) || member.equals(queenMember) || member.equals(kingMember)) return this;
        return new RoyalLineage(generation, queen, king, queenDiedAt, kingDiedAt, fertilityEndsAt, now,
                queenMember, kingMember, attempt, new PaidEgg(member, now), birth);
    }

    private RoyalLineage withAttempt(Attempt next, long now) {
        return new RoyalLineage(generation, queen, king, queenDiedAt, kingDiedAt, fertilityEndsAt, now,
                queenMember, kingMember, next, firstPaidEgg, birth);
    }

    CompoundTag save(UUID owner, long site) {
        var tag = new CompoundTag();
        tag.putInt("format", FORMAT);
        tag.putUUID("owner", owner);
        tag.putLong("site", site);
        tag.putLong("generation", generation);
        tag.putUUID("queen", queen);
        tag.putUUID("king", king);
        tag.putLong("queenDiedAt", queenDiedAt);
        tag.putLong("kingDiedAt", kingDiedAt);
        tag.putLong("fertilityEndsAt", fertilityEndsAt);
        tag.putLong("clockAt", clockAt);
        if (generation > 1 || birth != null) {
            tag.putUUID("queenMember", queenMember);
            tag.putUUID("kingMember", kingMember);
        }
        if (birth != null) tag.put("birth", birth.save());
        if (attempt != null) tag.put("attempt", attempt.save());
        if (firstPaidEgg != null) {
            var receipt = new CompoundTag();
            receipt.putUUID("member", firstPaidEgg.member);
            receipt.putLong("at", firstPaidEgg.at);
            tag.put("firstPaidEgg", receipt);
        }
        return tag;
    }

    /** Read only an exact supported immutable inner record for preservation, never for activation. */
    static @Nullable BirthOrigin archivedBirth(@Nullable Tag raw, UUID owner, long site) {
        if (!(raw instanceof CompoundTag tag) || !tag.hasUUID("owner") || !owner.equals(tag.getUUID("owner"))
                || !tag.contains("site", Tag.TAG_LONG) || site != tag.getLong("site") || !tag.contains("birth")) return null;
        try {
            return BirthOrigin.load(tag.get("birth"), owner, site);
        } catch (IllegalArgumentException unsupported) {
            return null;
        }
    }

    static RoyalLineage load(@Nullable Tag raw, UUID owner, long site, UUID queen) {
        if (!(raw instanceof CompoundTag tag) || !tag.contains("format", Tag.TAG_INT) || tag.getInt("format") != FORMAT
                || !tag.hasUUID("owner") || !tag.getUUID("owner").equals(owner)
                || !tag.contains("site", Tag.TAG_LONG) || tag.getLong("site") != site
                || !tag.hasUUID("queen") || !tag.getUUID("queen").equals(queen) || !tag.hasUUID("king")
                || !tag.contains("generation", Tag.TAG_LONG) || !tag.contains("queenDiedAt", Tag.TAG_LONG)
                || !tag.contains("kingDiedAt", Tag.TAG_LONG) || !tag.contains("fertilityEndsAt", Tag.TAG_LONG)
                || !tag.contains("clockAt", Tag.TAG_LONG)) {
            throw new IllegalArgumentException("Unsupported " + KEY + " for " + owner);
        }
        long generation = tag.getLong("generation");
        var birth = tag.contains("birth") ? BirthOrigin.load(tag.get("birth"), owner, site) : null;
        boolean savedMembers = generation > 1 || birth != null;
        if (savedMembers != tag.hasUUID("queenMember") || savedMembers != tag.hasUUID("kingMember")
                || tag.size() != 10 + (savedMembers ? 2 : 0) + (tag.contains("attempt") ? 1 : 0)
                    + (tag.contains("firstPaidEgg") ? 1 : 0) + (birth != null ? 1 : 0)) {
            throw new IllegalArgumentException("Invalid lineage generation or fields for " + owner);
        }
        PaidEgg first = null;
        if (tag.contains("firstPaidEgg")) {
            if (!(tag.get("firstPaidEgg") instanceof CompoundTag receipt) || receipt.size() != 2
                    || !receipt.hasUUID("member") || !receipt.contains("at", Tag.TAG_LONG)) {
                throw new IllegalArgumentException("Invalid first paid egg receipt for " + owner);
            }
            first = new PaidEgg(receipt.getUUID("member"), receipt.getLong("at"));
        }
        UUID king = tag.getUUID("king");
        return new RoyalLineage(generation, queen, king, tag.getLong("queenDiedAt"),
                tag.getLong("kingDiedAt"), tag.getLong("fertilityEndsAt"), tag.getLong("clockAt"),
                savedMembers ? tag.getUUID("queenMember") : queen, savedMembers ? tag.getUUID("kingMember") : king,
                tag.contains("attempt") ? Attempt.load(tag.get("attempt")) : null, first, birth);
    }
}

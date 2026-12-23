package com.antcolonies.savanna.colony;

import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.entity.AbstractAntEntity;
import com.antcolonies.colony.LineageBrood.Sex;
import com.antcolonies.colony.RoyalLineage;
import com.antcolonies.savanna.SavannaSpecies;
import com.antcolonies.savanna.entity.TermiteKingEntity;
import com.antcolonies.savanna.entity.TermiteQueenEntity;
import com.antcolonies.savanna.registry.SavannaEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

/** Explicit scene-local opt-in; earlier versions of the food and defense trials never gain lineage automatically. */
public final class Phase8Trial {
    public static final String ROYAL_BODY_KEY = "phase8Incumbency";
    private static final int ROYAL_BODY_FORMAT = 1;
    private Phase8Trial() {}

    public static boolean active(@Nullable Colony colony) {
        return colony != null && colony.royalLineage().isPresent();
    }

    public static void enable(Colony colony, UUID king) {
        if (!SavannaSpecies.MACROTERMES.equals(colony.getSpecies()) || colony.version() != SavannaParts.TERMITE_TRIAL
                || !FoodCycle.active(colony) || colony.getCount(TermiteKingEntity.CASTE) != 1) {
            throw new IllegalStateException("Phase 8 needs one bound king and a marked Macrotermes food trial");
        }
        colony.enableRoyalLineage(king);
    }

    /** Production scene setup: verify and stamp both exact bodies before a save can split body/owner registration. */
    public static void enable(ServerLevel level, Colony colony, UUID kingId) {
        if (!(level.getEntity(colony.getQueenId()) instanceof TermiteQueenEntity queen)
                || !(level.getEntity(kingId) instanceof TermiteKingEntity king)
                || !queen.isAlive() || !king.isAlive() || !colony.getId().equals(queen.getColonyId())
                || !colony.getId().equals(king.getColonyId())) {
            throw new IllegalStateException("Phase 8 must bind both registered bodies before enabling a scene");
        }
        enable(colony, kingId);
        queen.markLineageIncumbent(colony);
        king.markLineageIncumbent(colony);
        com.antcolonies.colony.LineageIssue.mark(colony, queen);
        com.antcolonies.colony.LineageIssue.mark(colony, king);
        ColonyManager.get(level).markChanged();
    }

    public static @Nullable CompoundTag royalBodyStamp(Colony colony) {
        var pair = colony.royalLineage().orElse(null);
        if (pair == null) return null;
        var tag = new CompoundTag();
        return royalBodyStamp(colony.getId(), pair.generation());
    }

    public static CompoundTag royalBodyStamp(UUID owner, long generation) {
        var tag = new CompoundTag();
        tag.putInt("format", ROYAL_BODY_FORMAT);
        tag.putUUID("owner", owner);
        tag.putLong("generation", generation);
        return tag;
    }

    // A production parent stamps both bodies before publication, for original and promoted pairs alike.
    // An unstamped same-ID stand-in must not acquire a fresh stamp by ticking. Preserve the separate
    // daughter witness and the legacy/unminted fixture that enables lineage without a level.
    private static boolean registeredIncumbent(ServerLevel level, Colony colony, RoyalLineage pair,
                                                AbstractAntEntity body, RoyalLineage.Role role, @Nullable Tag stamp) {
        if (colony.getId().version() != 8 || pair.birth() != null) return true;
        if (level.getEntity(body.getUUID()) != body || !matchesRoyalBodyStamp(stamp, colony.getId(), pair.generation()))
            return false;
        return role == RoyalLineage.Role.QUEEN
                ? body instanceof TermiteQueenEntity && body.getType() == SavannaEntities.TERMITE_QUEEN.get()
                : body instanceof TermiteKingEntity && body.getType() == SavannaEntities.TERMITE_KING.get();
    }

    /** Hold an unresolved stamped body instead of falling into legacy founding/pairing. */
    public static boolean beforeRoyalTick(ServerLevel level, AbstractAntEntity body, RoyalLineage.Role role,
                                          @Nullable Tag stamp, Consumer<Tag> bind) {
        var manager = ColonyManager.get(level);
        UUID id = body.getColonyId();
        if (manager.inactiveVersion(id)) return false;
        if (stamp != null && !supportedRoyalBodyStamp(stamp, id)) return false;
        var colony = id == null ? null : manager.getColony(id);
        if (!active(colony)) return stamp == null; // no corroborating generation, even if its ID was abandoned
        var pair = colony.royalLineage().orElseThrow();
        if (!colony.lineageClockValid(level.getGameTime()) || !colony.lineageBirthAllowed(level)) return false;
        if (!colony.isCurrentRoyal(role, body.getUUID())) {
            // Only a positively identified retired body is discarded; never flatten an unsupported/future record.
            UUID incumbent = role == RoyalLineage.Role.QUEEN ? pair.queen() : pair.king();
            if (stamp instanceof CompoundTag tag && (tag.getLong("generation") < pair.generation()
                    || tag.getLong("generation") == pair.generation() && incumbent.equals(body.getUUID()))) {
                body.discard();
            }
            return false;
        }
        if (!registeredIncumbent(level, colony, pair, body, role, stamp)) return false;
        if (stamp == null) {
            bind.accept(royalBodyStamp(colony));
            return true;
        }
        return matchesRoyalBodyStamp(stamp, id, pair.generation());
    }

    /** Resolve the authority before feeds, carried-egg release, reactions to injury, or a death callback. */
    public static @Nullable Colony royalOwner(@Nullable Colony colony, AbstractAntEntity body, RoyalLineage.Role role,
                                              @Nullable Tag stamp) {
        if (colony == null) return null;
        var pair = colony.royalLineage().orElse(null);
        if (pair == null) return stamp == null ? colony : null;
        if (!(body.level() instanceof ServerLevel level) || !colony.lineageBirthAllowed(level)
                || !colony.lineageClockValid(level.getGameTime()) || !colony.getId().equals(body.getColonyId())
                || !colony.isCurrentRoyal(role, body.getUUID())
                || !registeredIncumbent(level, colony, pair, body, role, stamp)) return null;
        return stamp == null || matchesRoyalBodyStamp(stamp, colony.getId(), pair.generation()) ? colony : null;
    }

    public static boolean matchesRoyalBodyStamp(@Nullable Tag stamp, UUID id, long generation) {
        return supportedRoyalBodyStamp(stamp, id) && ((CompoundTag) stamp).getLong("generation") == generation;
    }

    private static boolean supportedRoyalBodyStamp(@Nullable Tag stamp, @Nullable UUID id) {
        return id != null && stamp instanceof CompoundTag tag && tag.size() == 3
                && tag.contains("format", Tag.TAG_INT) && tag.getInt("format") == ROYAL_BODY_FORMAT
                && tag.hasUUID("owner") && id.equals(tag.getUUID("owner")) && tag.contains("generation", Tag.TAG_LONG)
                && tag.getLong("generation") > 0 && tag.getLong("generation") < Long.MAX_VALUE;
    }

    public static long broodCycleTicks(Colony colony) {
        return colony.lineageBroodCycleTicks();
    }

    public static Optional<RoyalLineage.Attempt> attempt(Colony colony) {
        return colony.royalLineage().map(RoyalLineage::attempt);
    }

    public static boolean isReservedHomeMember(Colony colony, UUID member) {
        return member != null && attempt(colony).map(a -> a.reserves(member)).orElse(false);
    }

    /** Published by the actual authority on a positive death, never on a missing entity or failed lookup. */
    public static void candidateLost(ServerLevel level, Colony colony, UUID member) {
        if (isReservedHomeMember(colony, member)) colony.failLineageAttempt(level);
    }

    static void tickSuccession(ServerLevel level, Colony colony, boolean away) {
        var pair = colony.royalLineage().orElse(null);
        if (pair == null || !colony.lineageClockValid(level.getGameTime())
                || pair.attempt() == null || !pair.attempt().pending()) return;
        var attempt = pair.attempt();
        long now = level.getGameTime();
        if (now >= attempt.dueAt()) {
            colony.failLineageAttempt(level);
            return;
        }
        // Never infer that an unobserved young individual or plot is gone. No world access when away.
        if (away || colony.away().isAway(level) || !level.isPositionEntityTicking(colony.getCenter())) return;
        if (attempt.status() == RoyalLineage.Status.WAITING) {
            // Query before reserving either sex. No partial reservation when the snapshot is incomplete.
            var females = Phase8Development.candidates(level, colony, Sex.FEMALE);
            var males = Phase8Development.candidates(level, colony, Sex.MALE);
            if (!females.complete() || !males.complete()) return;
            if (females.candidates().isEmpty() || males.candidates().isEmpty()) {
                colony.failLineageAttempt(level);
                return;
            }
            UUID female = females.candidates().getFirst().member();
            UUID male = males.candidates().getFirst().member();
            if (!Phase8Development.canPreparePair(level, colony, female, male)) return;
            if (!colony.reserveLineageCandidates(level, female, male)
                    || !Phase8Development.prepareCandidate(level, colony, female, Sex.FEMALE)
                    || !Phase8Development.prepareCandidate(level, colony, male, Sex.MALE)) {
                colony.failLineageAttempt(level);
            }
            return;
        }

        var female = Phase8Development.loadedHomeAdult(level, colony, attempt.female(), Sex.FEMALE);
        var male = Phase8Development.loadedHomeAdult(level, colony, attempt.male(), Sex.MALE);
        var court = colony.nest().getHomeChamber(level);
        if (female == null || male == null || court == null || !level.isPositionEntityTicking(court.center())
                || !withinRoom(female, court) || !withinRoom(male, court)) return;
        var state = FoodCycle.development(colony);
        if (state == null || state.stagingPromotion) return;
        state.stagingPromotion = true;
        try {
            promote(level, colony, pair, female, male);
        } finally {
            state.stagingPromotion = false;
        }
    }

    static boolean withinRoom(Entity body, com.antcolonies.colony.NestPlan.Chamber court) {
        return court.room().contains(body.blockPosition());
    }

    private static void promote(ServerLevel level, Colony colony, RoyalLineage pair, Entity female, Entity male) {
        var queen = SavannaEntities.TERMITE_QUEEN.get().create(level);
        var king = SavannaEntities.TERMITE_KING.get().create(level);
        if (queen == null || king == null || !colony.canInstallRoyalPromotion(level, queen.getUUID(), king.getUUID(), pair)) return;
        UUID queenId = queen.getUUID(), kingId = king.getUUID();
        queen.moveTo(female.getX(), female.getY(), female.getZ(), female.getYRot(), 0);
        king.moveTo(male.getX(), male.getY(), male.getZ(), male.getYRot(), 0);
        if (level.getBlockCollisions(queen, queen.getBoundingBox()).iterator().hasNext()
                || level.getBlockCollisions(king, king.getBoundingBox()).iterator().hasNext()
                || !level.addFreshEntity(queen)) return;
        if (!level.addFreshEntity(king)) {
            queen.discard(); // staging only; the originals are still the only owners
            return;
        }
        // Both join events can move or replace either original as well as the staged bodies.
        var court = colony.nest().getHomeChamber(level);
        if (!colony.canInstallRoyalPromotion(level, queenId, kingId, pair)
                || !queenId.equals(queen.getUUID()) || !kingId.equals(king.getUUID())
                || !queen.availableForPromotion() || !king.availableForPromotion()
                || Phase8Development.loadedHomeAdult(level, colony, pair.attempt().female(), Sex.FEMALE) != female
                || Phase8Development.loadedHomeAdult(level, colony, pair.attempt().male(), Sex.MALE) != male
                || level.getEntity(queen.getUUID()) != queen || level.getEntity(king.getUUID()) != king
                || court == null || !level.isPositionEntityTicking(court.center())
                || !withinRoom(female, court) || !withinRoom(male, court)
                || !level.isPositionEntityTicking(female.blockPosition()) || !level.isPositionEntityTicking(male.blockPosition())
                || !withinRoom(queen, court) || !withinRoom(king, court)
                || !level.isPositionEntityTicking(queen.blockPosition()) || !level.isPositionEntityTicking(king.blockPosition())
                || level.getBlockCollisions(queen, queen.getBoundingBox()).iterator().hasNext()
                || level.getBlockCollisions(king, king.getBoundingBox()).iterator().hasNext()
                || !Phase8Development.retireForPromotion(level, colony, pair.attempt().female(), pair.attempt().male())) {
            queen.discard();
            king.discard();
            return;
        }
        // Publish BOTH owners and the restored receipt before discarding either original:
        // discard synchronously invokes entity-leave listeners, which can save or damage the new pair.
        if (!colony.installRoyalPromotion(level, queen.getUUID(), king.getUUID(), pair)) {
            throw new IllegalStateException("Phase 8 promotion lost its checked, same-tick incumbent");
        }
        queen.becomeQueenOf(colony);
        king.becomeKingOf(level, colony);
        com.antcolonies.colony.LineageIssue.mark(colony, queen);
        com.antcolonies.colony.LineageIssue.mark(colony, king);
        try {
            female.discard();
        } finally {
            male.discard();
        }
        com.antcolonies.savanna.SavannaMod.LOGGER.info(
                "[phase8-succession] tick={} colony={} replacedGeneration={} queenMember={} kingMember={} queenBody={} kingBody={}",
                level.getGameTime(), colony.getId(), pair.generation(), pair.attempt().female(), pair.attempt().male(),
                queen.getUUID(), king.getUUID());
    }
}

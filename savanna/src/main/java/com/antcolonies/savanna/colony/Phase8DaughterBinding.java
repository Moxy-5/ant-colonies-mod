package com.antcolonies.savanna.colony;

import java.util.Objects;
import java.util.UUID;
import java.util.Set;
import java.util.function.BooleanSupplier;

import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.LineageBrood.Sex;
import com.antcolonies.colony.RoyalLineage;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.SavannaSpecies;
import com.antcolonies.savanna.entity.TermiteAlateEntity;
import com.antcolonies.savanna.registry.SavannaEntities;
import com.antcolonies.savanna.sandbox.Phase8Settlement;
import com.antcolonies.savanna.sandbox.TermiteSandboxSession;
import com.antcolonies.savanna.colony.Phase8DepartureAuthority.Member;
import com.antcolonies.savanna.colony.Phase8DepartureAuthority.StarterReceipt;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

/**
 * Bind a single native pair after C4's exact world-backed seal. A durable witness never authorizes
 * a second child after loss. The two C2 owned alates are untouched here; C4 validates the binding and
 * then asks the authoritative C2 owner to retire them.
 */
public final class Phase8DaughterBinding {
    private Phase8DaughterBinding() {}

    public enum Disposition {
        STAGE_ONCE, ALREADY_BOUND, BLOCKED
    }

    public record SealIdentity(UUID arena, int plot, UUID pair, UUID daughter, BlockPos center, Member female,
                               Member male, UUID maleStarter, long sealedAt) {
        public SealIdentity {
            Objects.requireNonNull(arena);
            Objects.requireNonNull(pair);
            Objects.requireNonNull(daughter);
            Objects.requireNonNull(center);
            Objects.requireNonNull(female);
            Objects.requireNonNull(male);
            Objects.requireNonNull(maleStarter);
            center = center.immutable();
            if (plot < 0 || female.sex() != Sex.FEMALE || male.sex() != Sex.MALE || female.id().equals(male.id())
                    || daughter.equals(female.natal()) || daughter.equals(male.natal())
                    || !maleStarter.equals(Phase8DepartureAuthority.starterToken(male))
                    || sealedAt < 0 || sealedAt == Long.MAX_VALUE) {
                throw new IllegalArgumentException("Seal is not an exact distinct pair and natal starter");
            }
        }

        /** Compare against the canonical C2 parent departure receipt, not a locally reminted token. */
        public boolean matchesStarter(StarterReceipt receipt, BlockPos source, long generation, long departedAt) {
            return receipt != null && receipt.token().equals(maleStarter) && receipt.key().member().equals(male)
                    && receipt.source().equals(source) && receipt.key().generation() == generation
                    && receipt.key().departedAt() == departedAt && departedAt <= sealedAt;
        }
    }

    /** Initial founder body IDs may later change by succession; the original birth receipt never does. */
    public record Birth(SealIdentity seal, UUID queenBody, UUID kingBody) {
        public Birth {
            Objects.requireNonNull(seal);
            Objects.requireNonNull(queenBody);
            Objects.requireNonNull(kingBody);
            if (queenBody.equals(kingBody) || queenBody.equals(seal.female.id()) || queenBody.equals(seal.male.id())
                    || kingBody.equals(seal.female.id()) || kingBody.equals(seal.male.id())) {
                throw new IllegalArgumentException("Alate-to-royal handoff requires two distinct newly staged runtime bodies");
            }
        }

        public Member queenMember() { return seal.female; }
        public Member kingMember() { return seal.male; }
    }

    /**
     * Read after validating the completed seal, world, both original participants and plot. Existing birth anchors
     * must be supplied from the child itself. A recorded birth with an absent child means missing/retired, not vacant.
     */
    public static Disposition disposition(SealIdentity exactSeal, @Nullable UUID occupant, @Nullable Birth recordedBirth) {
        Objects.requireNonNull(exactSeal);
        if (occupant == null) return recordedBirth == null ? Disposition.STAGE_ONCE : Disposition.BLOCKED;
        if (!occupant.equals(exactSeal.daughter) || recordedBirth == null || !exactSeal.equals(recordedBirth.seal)) {
            return Disposition.BLOCKED;
        }
        return Disposition.ALREADY_BOUND;
    }

    /**
     * The published child is returned only after both native founder entities have registered and matched the seal.
     * On a refused insert, an edited shell or mismatching parent rows, remove only the staged royals and leave the
     * actual original alates/starter untouched. Callers may retry the same seal, never invent a replacement.
     */
    public static @Nullable Colony bindSealed(ServerLevel level, Phase8Settlement journal, Phase8Settlement.Authority gate,
                                              Phase8Settlement.Seal seal, BlockPos queenCell, BlockPos kingCell) {
        if (seal == null || !level.getServer().isSameThread()) return null;
        var session = TermiteSandboxSession.get(level);
        if (!session.isSettlementJournal(seal.arena(), journal) || !session.matchesCommittedSeal(seal)) return null;
        var manager = ColonyManager.get(level);
        var existing = manager.getColony(seal.daughter());
        if (existing != null) {
            return isBoundChild(existing, seal) && existing.lineageBirthAllowed(level) ? existing : null;
        }
        if (manager.inactiveVersion(seal.daughter()) || manager.endedAway(seal.daughter())
                || !journal.hasExactSeal(level, gate, seal)) return null;
        var shape = journal.geometry(seal.plot());
        if (!shape.mouth().equals(seal.center()) || !shape.room().contains(queenCell) || !shape.room().contains(kingCell)
                || queenCell.equals(kingCell) || !safeFloor(level, queenCell) || !safeFloor(level, kingCell)
                || obstructed(level, seal, shape.bounds(), null, null)) return null;
        var held = exactDeparturePair(level, seal);
        if (held == null) return null;
        var queen = SavannaEntities.TERMITE_QUEEN.get().create(level);
        var king = SavannaEntities.TERMITE_KING.get().create(level);
        if (queen == null || king == null) return null;
        long now = level.getGameTime();
        var birth = new RoyalLineage.BirthOrigin(seal.arena(), seal.plot(), seal.pair(), seal.daughter(),
                seal.center().asLong(), seal.female().natal(), seal.female().member(), seal.male().natal(), seal.male().member(),
                queen.getUUID(), king.getUUID(), seal.starter().token(), seal.starter().source().asLong(),
                seal.starter().generation(), seal.starter().observedAt(), seal.starter().tick(), seal.sealedAt(), now);
        var staged = manager.stageSealedDaughter(SavannaSpecies.MACROTERMES, seal.daughter(), queen.getUUID(),
                seal.center(), SavannaParts.TERMITE_TRIAL);
        if (staged == null) return null;
        FoodCycle.enableProcessing(staged);
        staged.foodMap().enableTrialPlot(10); // the daughter surveys its own bounded, non-overlapping test garden plot
        staged.initializeSealedDaughter(birth);
        var room = staged.nest().getHomeChamber(level);
        if (room == null || !Set.copyOf(room.room()).equals(Set.copyOf(shape.room()))
                || !seal.center().below(3).equals(staged.nest().getShaftBottom(level))) return null;
        queen.stageLineageBody(seal.daughter());
        king.stageLineageBody(seal.daughter());
        place(queen, queenCell);
        place(king, kingCell);
        if (!publishAfterRoyalRegistration(level, queen, king, () ->
                queenCell.equals(queen.blockPosition()) && kingCell.equals(king.blockPosition())
                && safeFloor(level, queenCell) && safeFloor(level, kingCell)
                && !obstructed(level, seal, shape.bounds(), queen, king)
                && session.matchesCommittedSeal(seal) && journal.hasExactSeal(level, gate, seal)
                && held.equals(exactDeparturePair(level, seal)) && manager.publishSealedDaughter(level, staged))) return null;
        queen.becomeQueenOf(staged);
        king.becomeKingOf(level, staged);
        SavannaMod.LOGGER.info("[phase8-birth] tick={} arena={} plot={} pair={} daughter={} oldFemale={} oldMale={} queen={} king={} starter={}",
                now, seal.arena(), seal.plot(), seal.pair(), seal.daughter(), seal.female().member(), seal.male().member(),
                queen.getUUID(), king.getUUID(), seal.starter().token());
        return staged;
    }

    /**
     * Coordinate actual entity insertions. Never call the publication transaction after just one insertion.
     * Roll back only the two fresh staged objects (not the original alates, starter, outside visitors or plot).
     */
    static boolean publishAfterRoyalRegistration(ServerLevel level, LivingEntity queen, LivingEntity king,
                                                   BooleanSupplier publish) {
        boolean committed = false;
        try {
            if (level.getBlockCollisions(queen, queen.getBoundingBox()).iterator().hasNext()
                    || level.getBlockCollisions(king, king.getBoundingBox()).iterator().hasNext()
                    || !level.addFreshEntity(queen) || !level.addFreshEntity(king)
                    || level.getEntity(queen.getUUID()) != queen || !queen.isAlive()
                    || level.getEntity(king.getUUID()) != king || !king.isAlive()) return false;
            // Revalidate the same seal and parent entries in the requested transaction after callbacks.
            committed = publish.getAsBoolean();
            return committed;
        } finally {
            if (!committed) {
                queen.discard();
                king.discard();
            }
        }
    }

    private static void place(Entity body, BlockPos cell) {
        body.moveTo(cell.getX() + .5, cell.getY(), cell.getZ() + .5, 0, 0);
    }

    private static boolean safeFloor(ServerLevel level, BlockPos cell) {
        return level.isPositionEntityTicking(cell) && level.isEmptyBlock(cell)
                && level.getBlockState(cell.below()).isFaceSturdy(level, cell.below(), Direction.UP)
                && level.getFluidState(cell).isEmpty() && level.getFluidState(cell.below()).isEmpty();
    }

    private static boolean obstructed(ServerLevel level, Phase8Settlement.Seal seal, AABB box,
                                       @Nullable LivingEntity queen, @Nullable LivingEntity king) {
        return !level.getEntitiesOfClass(LivingEntity.class, box, e -> e.isAlive() && e != queen && e != king
                && !e.getUUID().equals(seal.female().member()) && !e.getUUID().equals(seal.male().member())).isEmpty();
    }

    private record ParentEvidence(TermiteAlateEntity female, TermiteAlateEntity male,
                                  Phase8DepartureLedger.Entry f, Phase8DepartureLedger.Entry m) {}

    private static @Nullable ParentEvidence exactDeparturePair(ServerLevel level, Phase8Settlement.Seal seal) {
        if (!(level.getEntity(seal.female().member()) instanceof TermiteAlateEntity female)
                || !(level.getEntity(seal.male().member()) instanceof TermiteAlateEntity male)
                || !female.isAlive() || !male.isAlive()
                || female.sex() != Sex.FEMALE || male.sex() != Sex.MALE
                || !seal.female().natal().equals(female.natal()) || !seal.male().natal().equals(male.natal())
                || !level.isPositionEntityTicking(female.blockPosition()) || !level.isPositionEntityTicking(male.blockPosition())) return null;
        var f = Phase8Development.departedBody(level, female);
        var m = Phase8Development.departedBody(level, male);
        if (f == null || m == null || !f.activeBody() || !m.activeBody() || !f.grounded() || !m.grounded()
                || f.progress().shedAt() > seal.sealedAt() || m.progress().shedAt() > seal.sealedAt()
                || f.starter() != null || m.starter() == null) return null;
        var key = seal.starter();
        var maleReceipt = m.starter();
        if (!key.natal().equals(maleReceipt.key().member().natal()) || !key.member().equals(maleReceipt.key().member().id())
                || !key.token().equals(maleReceipt.token()) || !key.source().equals(maleReceipt.source())
                || key.generation() != maleReceipt.key().generation() || key.tick() != maleReceipt.key().departedAt()
                || key.observedAt() != maleReceipt.observedAt()) return null;
        return new ParentEvidence(female, male, f, m);
    }

    public static boolean isBoundChild(Colony child, Phase8Settlement.Seal seal) {
        if (!child.getId().equals(seal.daughter()) || !child.getCenter().equals(seal.center())) return false;
        var anchor = child.royalLineage().map(RoyalLineage::birth).orElse(null);
        var token = seal.starter();
        return anchor != null && anchor.arena().equals(seal.arena()) && anchor.plot() == seal.plot()
                && anchor.pair().equals(seal.pair()) && anchor.sealedAt() == seal.sealedAt()
                && anchor.queenNatal().equals(seal.female().natal()) && anchor.queenMember().equals(seal.female().member())
                && anchor.kingNatal().equals(seal.male().natal()) && anchor.kingMember().equals(seal.male().member())
                && anchor.kingNatal().equals(token.natal()) && anchor.kingMember().equals(token.member())
                && anchor.starter().equals(token.token()) && anchor.starterSource() == token.source().asLong()
                && anchor.starterGeneration() == token.generation() && anchor.startDeparture() == token.tick()
                && anchor.starterObservedAt() == token.observedAt();
    }

    public enum FounderAuthority { LIVE_PAIR, CONFIRMED_LOSS, UNRESOLVED }

    /** Recovery of a positive published child is independent of the C3 pair/tandem row, but never of the C4 seal. */
    public static FounderAuthority publishedFounderAuthority(ServerLevel level, @Nullable Phase8Settlement.Seal seal) {
        if (seal == null || !level.getServer().isSameThread()
                || !TermiteSandboxSession.get(level).matchesCommittedSeal(seal)) return FounderAuthority.UNRESOLVED;
        Colony child = ColonyManager.get(level).getColony(seal.daughter());
        return child != null && isBoundChild(child, seal) ? currentFounderAuthority(level, child) : FounderAuthority.UNRESOLVED;
    }

    public static boolean hasPublishedBirth(ServerLevel level, Phase8Settlement.Seal seal) {
        return publishedFounderAuthority(level, seal) != FounderAuthority.UNRESOLVED;
    }

    /** Late departed-body retirement checks the full child anchor, not a parent pointer in isolation. */
    public static boolean hasPublishedBirthForPointer(ServerLevel level, UUID arena, int plot, UUID pair,
                                                       UUID daughter, long sealedAt) {
        if (!level.getServer().isSameThread()
                || !TermiteSandboxSession.get(level).matchesCommittedSealPointer(arena, plot, pair, daughter, sealedAt)) return false;
        Colony child = ColonyManager.get(level).getColony(daughter);
        var birth = child == null ? null : child.royalLineage().map(RoyalLineage::birth).orElse(null);
        return birth != null && birth.arena().equals(arena) && birth.plot() == plot && birth.pair().equals(pair)
                && birth.daughter().equals(daughter) && birth.sealedAt() == sealedAt
                && currentFounderAuthority(level, child) != FounderAuthority.UNRESOLVED;
    }

    private static FounderAuthority currentFounderAuthority(ServerLevel level, Colony child) {
        if (!child.lineageBirthAllowed(level) || !child.lineageClockValid(level.getGameTime())) return FounderAuthority.UNRESOLVED;
        var royals = child.royalLineage().orElse(null);
        if (royals == null || royals.birth() == null) return FounderAuthority.UNRESOLVED;
        // The saved child can be newer than the entity chunks. Metadata alone must not retire either old body.
        boolean queenLoss = royals.queenDiedAt() != RoyalLineage.NO_TIME;
        boolean kingLoss = royals.kingDiedAt() != RoyalLineage.NO_TIME;
        if (queenLoss && kingLoss) return FounderAuthority.CONFIRMED_LOSS;
        var home = child.nest().getHomeChamber(level);
        if ((!queenLoss && (home == null || !inRoom(level, child.getQueen(level), royals.queen(), home.room())))
                || (!kingLoss && (home == null || !inRoom(level, child.getKing(level), royals.king(), home.room())))) {
            return FounderAuthority.UNRESOLVED;
        }
        return queenLoss || kingLoss ? FounderAuthority.CONFIRMED_LOSS : FounderAuthority.LIVE_PAIR;
    }

    private static boolean inRoom(ServerLevel level, @Nullable Entity body, UUID id, java.util.List<BlockPos> room) {
        return body != null && body.getUUID().equals(id) && body.isAlive()
                && level.isPositionEntityTicking(body.blockPosition()) && room.contains(body.blockPosition());
    }
}

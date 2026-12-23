package com.antcolonies.savanna.colony;

import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.LineageBrood.Sex;
import com.antcolonies.colony.LandReady;
import com.antcolonies.colony.RoyalLineage;
import com.antcolonies.savanna.entity.TermiteAlateEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Read-only C1 part of the Phase 8B launch transaction. Neither a permit nor a starter proof owns an adult,
 * opens a launch window or writes a receipt. Those commits belong to the one C2 host that still owns HOME.
 */
public final class Phase8DepartureAuthority {
    /** Enough ticks to travel from a parent bed to a flank without turning an old bed visit into a permanent credit. */
    public static final long STARTER_PROOF_TICKS = 1_200;
    private static final int RECEIPT_FORMAT = 1;

    private Phase8DepartureAuthority() {}

    /** The current retained body's UUID is its stable member ID until the later royal body handoff. */
    public record Member(UUID natal, UUID id, Sex sex) {
        public Member {
            Objects.requireNonNull(natal);
            Objects.requireNonNull(id);
            Objects.requireNonNull(sex);
            if (natal.equals(id)) throw new IllegalArgumentException("Alate identity is not a colony ID");
        }
    }

    public record DepartureKey(Member member, long generation, long departedAt) {
        public DepartureKey {
            Objects.requireNonNull(member);
            if (generation < 1 || generation == Long.MAX_VALUE || departedAt < 0 || departedAt == Long.MAX_VALUE)
                throw new IllegalArgumentException("Unsupported departure time or generation");
        }
    }

    /** A typed immutable label from a physical garden contact, never a second food or starter balance. */
    public record StarterReceipt(UUID token, DepartureKey key, BlockPos source, long observedAt) {
        public StarterReceipt {
            Objects.requireNonNull(token);
            Objects.requireNonNull(key);
            Objects.requireNonNull(source);
            source = source.immutable();
            if (key.member.sex != Sex.MALE || !starterToken(key.member).equals(token)
                    || !freshContact(observedAt, key.departedAt))
                throw new IllegalArgumentException("Starter fails exact member, source clock or male role");
        }

        public CompoundTag save() {
            var tag = new CompoundTag();
            tag.putInt("format", RECEIPT_FORMAT);
            tag.putUUID("token", token);
            tag.putUUID("natal", key.member.natal);
            tag.putUUID("member", key.member.id);
            tag.putLong("generation", key.generation);
            tag.putLong("departedAt", key.departedAt);
            tag.putLong("source", source.asLong());
            tag.putLong("observedAt", observedAt);
            return tag;
        }

        public static StarterReceipt load(@Nullable Tag raw) {
            if (!(raw instanceof CompoundTag tag) || tag.size() != 8
                    || !tag.contains("format", Tag.TAG_INT) || tag.getInt("format") != RECEIPT_FORMAT
                    || !tag.hasUUID("token") || !tag.hasUUID("natal") || !tag.hasUUID("member")
                    || !tag.contains("generation", Tag.TAG_LONG) || !tag.contains("departedAt", Tag.TAG_LONG)
                    || !tag.contains("source", Tag.TAG_LONG) || !tag.contains("observedAt", Tag.TAG_LONG)) {
                throw new IllegalArgumentException("Unsupported lineage starter receipt");
            }
            var member = new Member(tag.getUUID("natal"), tag.getUUID("member"), Sex.MALE);
            return new StarterReceipt(tag.getUUID("token"), new DepartureKey(member,
                    tag.getLong("generation"), tag.getLong("departedAt")),
                    BlockPos.of(tag.getLong("source")), tag.getLong("observedAt"));
        }
    }

    public static UUID starterToken(Member member) {
        if (member.sex != Sex.MALE) throw new IllegalArgumentException("No starter token for a female");
        // Stable across retries and generations. A previously issued member cannot obtain a new token from a different bed.
        return UUID.nameUUIDFromBytes(("termites-phase8-starter:" + member.natal + ":" + member.id)
                .getBytes(StandardCharsets.UTF_8));
    }

    static boolean freshContact(long observedAt, long partedAt) {
        return observedAt >= 0 && partedAt >= observedAt && partedAt - observedAt <= STARTER_PROOF_TICKS;
    }

    public static final class StarterProof {
        private final Member member;
        private final long generation;
        private final BlockPos source;
        private final long observedAt;

        private StarterProof(Member member, long generation, BlockPos source, long observedAt) {
            this.member = member;
            this.generation = generation;
            this.source = source.immutable();
            this.observedAt = observedAt;
        }
    }

    public static final class DeparturePermit {
        private final DepartureKey key;
        private final UUID queen;
        private final UUID king;
        private final @Nullable StarterReceipt starter;

        private DeparturePermit(DepartureKey key, UUID queen, UUID king, @Nullable StarterReceipt starter) {
            this.key = key;
            this.queen = queen;
            this.king = king;
            this.starter = starter;
        }

        public DepartureKey key() { return key; }
        public @Nullable StarterReceipt starter() { return starter; }
    }

    /** Acquire a transient route witness after physical contact with a positively owned natal bed; never remove a tip. */
    public static Optional<StarterProof> observeStarter(ServerLevel level, Colony parent, TermiteAlateEntity body, BlockPos bed) {
        var member = memberOf(parent, body);
        var pair = member == null || member.sex != Sex.MALE ? null : eligibleParent(level, parent, body, member);
        if (pair == null || !starterSource(level, parent, bed)) return Optional.empty();
        var eye = body.getEyePosition();
        var source = Vec3.atCenterOf(bed);
        if (eye.distanceToSqr(source) > 2.25) return Optional.empty();
        var hit = level.clip(new ClipContext(eye, source, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, body));
        if (hit.getType() != HitResult.Type.MISS && !bed.equals(hit.getBlockPos())) return Optional.empty();
        return Optional.of(new StarterProof(member, pair.generation(), bed, level.getGameTime()));
    }

    enum Contact { VALID, WRONG_OWNER, EXPIRED, LOST_SOURCE }

    /** A recent visit is not a reservation. Normal consumption, a changed generation or an unusable
     * route requires a new physical visit before the controller may use this source. */
    static Contact checkStarter(ServerLevel level, Colony parent, TermiteAlateEntity body, StarterProof proof) {
        var member = memberOf(parent, body);
        var pair = member == null ? null : eligibleParent(level, parent, body, member);
        if (pair == null || !proof.member.equals(member) || proof.generation != pair.generation()) return Contact.WRONG_OWNER;
        if (!freshContact(proof.observedAt, level.getGameTime())) return Contact.EXPIRED;
        return starterSource(level, parent, proof.source) ? Contact.VALID : Contact.LOST_SOURCE;
    }

    /** Route, weather, established food support and the 8B arena opt-in still belong to the calling C2/C3 gate. */
    public static Optional<DeparturePermit> authorize(ServerLevel level, Colony parent, TermiteAlateEntity body,
                                                        @Nullable StarterProof proof) {
        var member = memberOf(parent, body);
        var pair = member == null ? null : eligibleParent(level, parent, body, member);
        if (pair == null) return Optional.empty();
        long now = level.getGameTime();
        var key = new DepartureKey(member, pair.generation(), now);
        if (member.sex == Sex.FEMALE) {
            return proof == null ? Optional.of(new DeparturePermit(key, pair.queen(), pair.king(), null)) : Optional.empty();
        }
        if (proof == null || !proof.member.equals(member) || proof.generation != pair.generation()
                || !freshContact(proof.observedAt, now) || !starterSource(level, parent, proof.source)) return Optional.empty();
        var receipt = new StarterReceipt(starterToken(member), key, proof.source, proof.observedAt);
        return Optional.of(new DeparturePermit(key, pair.queen(), pair.king(), receipt));
    }

    /** Call inside the synchronous C2 consume-HOME section, before inserting the departure record and stamp. */
    public static boolean recheck(ServerLevel level, Colony parent, TermiteAlateEntity body, DeparturePermit permit) {
        long now = level.getGameTime();
        var member = memberOf(parent, body);
        if (member == null || !member.equals(permit.key.member) || permit.key.departedAt != now) return false;
        var pair = eligibleParent(level, parent, body, member);
        if (pair == null || pair.generation() != permit.key.generation
                || !pair.queen().equals(permit.queen) || !pair.king().equals(permit.king)) return false;
        var receipt = permit.starter;
        return member.sex == Sex.FEMALE ? receipt == null
                : receipt != null && receipt.key.equals(permit.key) && starterSource(level, parent, receipt.source);
    }

    private static @Nullable Member memberOf(Colony parent, TermiteAlateEntity body) {
        return body.sex() == null || !parent.getId().equals(body.natal()) || parent.getId().equals(body.getUUID())
                ? null : new Member(body.natal(), body.getUUID(), body.sex());
    }

    private static @Nullable RoyalLineage eligibleParent(ServerLevel level, Colony parent, TermiteAlateEntity body, Member member) {
        if (ColonyManager.get(level).getColony(parent.getId()) != parent || !body.isAlive() || body.isPassenger()
                || !LandReady.at(level, body.blockPosition())
                || !level.isPositionEntityTicking(parent.getCenter()) || !level.isPositionEntityTicking(body.blockPosition())
                || parent.away().isAway(level)) return null;
        var pair = parent.royalLineage().orElse(null);
        return liveUnreservedPair(pair, level.getGameTime(),
                Phase8Trial.isReservedHomeMember(parent, member.id),
                Phase8Development.loadedHomeAdult(level, parent, member.id, member.sex) == body,
                parent.getQueen(level) != null, parent.getKing(level) != null) ? pair : null;
    }

    static boolean liveUnreservedPair(@Nullable RoyalLineage pair, long now, boolean reserved,
                                      boolean homeOwner, boolean queenRegistered, boolean kingRegistered) {
        return pair != null && pair.hasLivingPair() && now >= pair.clockAt()
                && !reserved && homeOwner && queenRegistered && kingRegistered;
    }

    private static boolean starterSource(ServerLevel level, Colony parent, BlockPos bed) {
        return LandReady.at(level, bed)
                && parent.part(SavannaParts.FUNGUS_GARDEN).map(garden -> garden.hasLineageStarterSource(level, bed)).orElse(false)
                && (!parent.nest().phase6Cathedral() || parent.nest().phase6RouteStillClear(level, bed));
    }
}

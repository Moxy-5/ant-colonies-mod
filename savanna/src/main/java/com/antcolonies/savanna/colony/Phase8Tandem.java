package com.antcolonies.savanna.colony;

import java.util.Objects;
import java.util.Optional;
import java.util.SplittableRandom;
import java.util.UUID;
import java.util.function.Predicate;

import com.antcolonies.colony.LandReady;
import com.antcolonies.colony.LineageBrood.Sex;
import com.antcolonies.savanna.entity.TermiteAlateEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.phys.Vec3;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import org.jetbrains.annotations.Nullable;

/** One reciprocal pair record hosted by the arena; neither body independently saves a partner. */
public final class Phase8Tandem {
    private static final int FORMAT = 1;
    static final double CONTACT = .65;
    private static final double LOCAL_SIGHT = 5;
    private static final double KEEP_IN_TOUCH = .95;
    private static final double LEAD_SPEED = .78;
    private static final long NOT_SET = -1;

    private Phase8Tandem() {}

    public record Member(UUID id, UUID natal, Sex sex) {
        public Member {
            Objects.requireNonNull(id);
            Objects.requireNonNull(natal);
            Objects.requireNonNull(sex);
            if (id.equals(natal)) throw new IllegalArgumentException("Invalid alate identity");
        }

        boolean matches(TermiteAlateEntity body) {
            return body != null && id.equals(body.getUUID()) && natal.equals(body.natal()) && sex == body.sex();
        }
    }

    public record Pair(UUID id, Member female, Member male, long pairedAt, long checkedAt, long separatedSince,
            BlockPos lastContact) {
        public Pair {
            Objects.requireNonNull(id);
            Objects.requireNonNull(female);
            Objects.requireNonNull(male);
            Objects.requireNonNull(lastContact);
            lastContact = lastContact.immutable();
            if (female.sex() != Sex.FEMALE || male.sex() != Sex.MALE || female.id().equals(male.id())
                    || id.equals(female.id()) || id.equals(male.id()) || pairedAt < 0 || checkedAt < pairedAt
                    || separatedSince != NOT_SET && (separatedSince <= pairedAt || separatedSince > checkedAt
                    || checkedAt - separatedSince >= Phase8FlightClock.CONTACT_TIMEOUT_TICKS)) {
                throw new IllegalArgumentException("Invalid reciprocal lineage pair");
            }
        }

        public CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putInt("v", FORMAT);
            tag.putUUID("id", id);
            tag.putUUID("female", female.id());
            tag.putUUID("femaleNatal", female.natal());
            tag.putUUID("male", male.id());
            tag.putUUID("maleNatal", male.natal());
            tag.putLong("pairedAt", pairedAt);
            tag.putLong("checkedAt", checkedAt);
            tag.putLong("separatedSince", separatedSince);
            tag.putLong("lastContact", lastContact.asLong());
            return tag;
        }

        public static Optional<Pair> read(CompoundTag tag, long now) {
            if (tag.size() != 10 || !tag.contains("v", Tag.TAG_INT) || tag.getInt("v") != FORMAT) return Optional.empty();
            for (String key : new String[] {"id", "female", "femaleNatal", "male", "maleNatal"}) {
                if (!tag.hasUUID(key)) return Optional.empty();
            }
            for (String key : new String[] {"pairedAt", "checkedAt", "separatedSince", "lastContact"}) {
                if (!tag.contains(key, Tag.TAG_LONG)) return Optional.empty();
            }
            if (tag.getLong("checkedAt") > now) return Optional.empty();
            try {
                return Optional.of(new Pair(tag.getUUID("id"), new Member(tag.getUUID("female"), tag.getUUID("femaleNatal"), Sex.FEMALE),
                        new Member(tag.getUUID("male"), tag.getUUID("maleNatal"), Sex.MALE), tag.getLong("pairedAt"),
                        tag.getLong("checkedAt"), tag.getLong("separatedSince"), BlockPos.of(tag.getLong("lastContact"))));
            } catch (IllegalArgumentException unsupported) {
                return Optional.empty();
            }
        }
    }

    /** Requires actual same-tick bodies & unobstructed close contact. Caller compares both as unpaired at commit. */
    public static Optional<Pair> tryPair(ServerLevel level, UUID pairId, TermiteAlateEntity female,
            Phase8FlightProgress her, TermiteAlateEntity male, Phase8FlightProgress his, Predicate<AABB> allowed) {
        if (her.stage() != Phase8FlightProgress.Stage.GROUNDED || his.stage() != Phase8FlightProgress.Stage.GROUNDED
                || her.sex() != Sex.FEMALE || his.sex() != Sex.MALE || her.member().equals(his.member())
                || pairId.equals(her.member()) || pairId.equals(his.member())
                || !Phase8FlightMotion.owns(level, female, her) || !Phase8FlightMotion.owns(level, male, his)
                || !visibleOnGround(level, female, male, CONTACT, allowed)) return Optional.empty();
        long now = level.getGameTime();
        return Optional.of(new Pair(pairId, new Member(her.member(), her.natal(), her.sex()),
                new Member(his.member(), his.natal(), his.sex()), now, now, NOT_SET, female.blockPosition()));
    }

    public enum Observation { CONTACT, SEPARATED, UNKNOWN, RELEASE, STALE }
    /** A RELEASE is a request to atomically remove the checked reciprocal pair, not an independent local unlink. */
    public record Sample(Observation observation, Pair current) {}

    public static Sample observe(ServerLevel level, Pair pair, @Nullable TermiteAlateEntity female,
            @Nullable TermiteAlateEntity male,
            Predicate<AABB> allowed) {
        long now = level.getGameTime();
        if (!level.getServer().isSameThread() || now <= pair.checkedAt()) return new Sample(Observation.STALE, pair);
        if (!available(level, pair.female(), female) || !available(level, pair.male(), male)) {
            return new Sample(Observation.UNKNOWN, with(pair, now, NOT_SET, pair.lastContact()));
        }
        if (visibleOnGround(level, female, male, KEEP_IN_TOUCH, allowed)) {
            return new Sample(Observation.CONTACT, with(pair, now, NOT_SET, female.blockPosition()));
        }
        if (!inspected(level, female.getBoundingBox(), allowed) || !inspected(level, male.getBoundingBox(), allowed)
                || female.distanceToSqr(male) <= KEEP_IN_TOUCH * KEEP_IN_TOUCH
                && !inspected(level, new AABB(female.getEyePosition(), male.getEyePosition()).inflate(.015), allowed)) {
            return new Sample(Observation.UNKNOWN, with(pair, now, NOT_SET, pair.lastContact()));
        }
        // Body observations are not death receipts. Only consecutive ticks of separately verified bodies qualify.
        long start = now - pair.checkedAt() == 1 && pair.separatedSince() >= 0 ? pair.separatedSince() : now;
        if (now - start >= Phase8FlightClock.CONTACT_TIMEOUT_TICKS) return new Sample(Observation.RELEASE, pair);
        return new Sample(Observation.SEPARATED, with(pair, now, start, pair.lastContact()));
    }

    /**
     * Offer a bounded native route step after the arena has chosen an eligible plot direction, never for an
     * unknown/missing pair or while another claim owns movement. Applies no pose or ownership state.
     * Invoke at most once per current pair each tick, after committing its matching observation.
     */
    public static void guide(ServerLevel level, Sample observation, @Nullable TermiteAlateEntity female,
            @Nullable TermiteAlateEntity male, @Nullable BlockPos target, Predicate<AABB> allowed) {
        Pair pair = observation.current();
        long now = level.getGameTime();
        if (!level.getServer().isSameThread()) return;
        boolean hasFemale = available(level, pair.female(), female);
        boolean hasMale = available(level, pair.male(), male);
        if (observation.observation() == Observation.UNKNOWN && pair.checkedAt() == now && (!hasFemale || !hasMale)) {
            // A partner becoming unavailable cannot let the previous walk keep advancing unobserved.
            if (hasFemale) female.getNavigation().stop();
            if (hasMale) male.getNavigation().stop();
            return;
        }
        if (pair.checkedAt() != now || !hasFemale || !hasMale) return;
        switch (observation.observation()) {
            case CONTACT -> {
                boolean planNow = now % 10 == Math.floorMod(pair.id().hashCode(), 10);
                double gap = female.distanceToSqr(male);
                if (target == null || gap > CONTACT * CONTACT) {
                    female.getNavigation().stop();
                } else if (planNow && !female.isNoAi() && female.getNavigation().isDone()) {
                    lead(level, female, target, allowed);
                }
                // Keep a real gap between bodies. Never aim the follower at the plot itself.
                if (gap > .305 * .305 && !male.isNoAi()
                        && !Phase8FlightMotion.followClose(level, male, female, allowed)
                        && planNow && male.getNavigation().isDone())
                    walkLocal(level, male, female.blockPosition(), .72, allowed);
            }
            case SEPARATED -> {
                female.getNavigation().stop();
                if (now % 10 != Math.floorMod(pair.id().hashCode(), 10)) return;
                BlockPos search = pair.lastContact();
                if (male.blockPosition().distSqr(search) <= 2) {
                    int turn = Math.floorMod(now / 10 + pair.id().hashCode(), 4);
                    search = search.relative(Direction.from2DDataValue(turn), 2);
                }
                walkLocal(level, male, search, .64, allowed);
            }
            case UNKNOWN, RELEASE, STALE -> {
                female.getNavigation().stop();
                male.getNavigation().stop();
            }
        }
    }

    /**
     * One short search decision per loose adult per second, staggered across matching slots. Only the
     * caller's small live, loose cohort is inspected. Notice a nearby visible adult, not their home,
     * plot or destination. Perception never grants a link: only tryPair at a later physical contact can.
     */
    static void seekLoose(ServerLevel level, TermiteAlateEntity actor, Iterable<TermiteAlateEntity> loose,
            Predicate<AABB> allowed) {
        var id = actor.getUUID();
        long individual = Long.rotateLeft(id.getMostSignificantBits(), 21) ^ id.getLeastSignificantBits();
        long now = level.getGameTime();
        if (actor.isNoAi() || now % 20 != Math.floorMod(individual, 4) * 5 || !actor.onGround()
                || !LandReady.round(level, actor.blockPosition(), 24)) return;
        TermiteAlateEntity nearest = null;
        double closest = LOCAL_SIGHT * LOCAL_SIGHT;
        for (var other : loose) {
            if (actor.sex() == other.sex()) continue;
            double gap = actor.distanceToSqr(other);
            if (gap < closest && visibleOnGround(level, actor, other, LOCAL_SIGHT, allowed)) {
                nearest = other;
                closest = gap;
            }
        }
        var nav = actor.getNavigation();
        if (nearest != null) {
            if (closest <= CONTACT * CONTACT) {
                nav.stop();
                return;
            }
            if (closest <= 1 && Phase8FlightMotion.followClose(level, actor, nearest, allowed)) return;
            var at = nearest.blockPosition();
            if (!nav.isDone() && at.equals(nav.getTargetPos()) || walkLocal(level, actor, at, .70, allowed)) return;
        }
        if (!nav.isDone()) return;
        // Equal hash residues used to lock two trajectories together for an entire observation.
        // Mix both UUID halves with the absolute search turn, independently of either natal record.
        var random = new SplittableRandom(individual ^ Long.rotateLeft(now / 20, 33));
        double bearing = random.nextDouble(2 * Math.PI);
        for (int i = 0; i < 3; i++, bearing += 2 * Math.PI / 3) {
            int radius = random.nextInt(3, 7);
            var to = actor.blockPosition().offset((int) Math.round(radius * Math.cos(bearing)), 0,
                    (int) Math.round(radius * Math.sin(bearing)));
            if (walkLocal(level, actor, to, .70, allowed)) return;
        }
    }

    /** At most four short native paths on a planning slot. A blocked intermediate point is not a
     * verdict about the whole route: try beyond it, then each shoulder. No writes or synthetic progress. */
    private static void lead(ServerLevel level, TermiteAlateEntity actor, BlockPos target, Predicate<AABB> allowed) {
        if (walkLocal(level, actor, target, LEAD_SPEED, allowed)) return;
        int dx = target.getX() - actor.blockPosition().getX();
        int dz = target.getZ() - actor.blockPosition().getZ();
        if (dx == 0 && dz == 0) return;
        int x = Math.abs(dx) > Math.abs(dz) ? Integer.signum(dx) : 0;
        int z = x == 0 ? Integer.signum(dz) : 0;
        if (walkLocal(level, actor, target.offset(x, 0, z), LEAD_SPEED, allowed)) return;
        if (walkLocal(level, actor, target.offset(-z, 0, x), LEAD_SPEED, allowed)) return;
        walkLocal(level, actor, target.offset(z, 0, -x), LEAD_SPEED, allowed);
    }

    private static boolean walkLocal(ServerLevel level, TermiteAlateEntity actor, BlockPos target, double speed,
            Predicate<AABB> allowed) {
        if (actor.isNoAi() || target.equals(actor.blockPosition()) || target.distSqr(actor.blockPosition()) > 64
                || !LandReady.round(level, actor.blockPosition(), 10) || !level.getWorldBorder().isWithinBounds(target)
                || !allowed.test(new AABB(target)) || !level.getFluidState(target).isEmpty()
                || !level.getBlockState(target).getCollisionShape(level, target).isEmpty()) return false;
        var nav = actor.getNavigation();
        var path = nav.createPath(target, 0);
        if (path == null || !path.canReach() || !target.equals(path.getTarget()) || path.getNodeCount() > 14) return false;
        for (int i = 0; i < path.getNodeCount(); i++) {
            var node = path.getNode(i).asBlockPos();
            var move = Vec3.atBottomCenterOf(node).subtract(actor.position());
            var box = actor.getBoundingBox().move(move);
            if (!inspected(level, box, allowed) || !level.getFluidState(node).isEmpty()
                    || !level.getFluidState(node.below()).isEmpty()) return false;
        }
        return nav.moveTo(path, speed);
    }

    private static boolean inspected(ServerLevel level, AABB box, Predicate<AABB> allowed) {
        return allowed.test(box) && level.getWorldBorder().isWithinBounds(box)
                && LandReady.box(level, (int) Math.floor(box.minX), (int) Math.floor(box.minZ),
                (int) Math.floor(box.maxX), (int) Math.floor(box.maxZ));
    }

    private static Pair with(Pair pair, long now, long apart, BlockPos lastContact) {
        return new Pair(pair.id(), pair.female(), pair.male(), pair.pairedAt(), now, apart, lastContact);
    }

    private static boolean available(ServerLevel level, Member owner, @Nullable TermiteAlateEntity body) {
        return owner.matches(body) && body.level() == level && body.isAlive() && !body.isPassenger()
                && level.getEntity(body.getUUID()) == body && LandReady.at(level, body.blockPosition());
    }

    private static boolean visibleOnGround(ServerLevel level, TermiteAlateEntity a, TermiteAlateEntity b,
            double radius, Predicate<AABB> allowed) {
        // The model has no antenna collider. The caller chooses the smaller contact or larger
        // perception radius. Both require real grounding and an inspected, unobstructed eye segment.
        if (a.distanceToSqr(b) > radius * radius || !Phase8FlightMotion.grounded(level, a, allowed)
                || !Phase8FlightMotion.grounded(level, b, allowed)) return false;
        var from = a.getEyePosition();
        var to = b.getEyePosition();
        AABB headSegment = new AABB(from, to).inflate(.015);
        if (!inspected(level, headSegment, allowed)) return false;
        return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, a))
                .getType() == HitResult.Type.MISS;
    }
}

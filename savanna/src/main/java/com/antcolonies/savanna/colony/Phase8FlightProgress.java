package com.antcolonies.savanna.colony;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import com.antcolonies.colony.LineageBrood.Sex;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import org.jetbrains.annotations.Nullable;

/** Immutable C3 flight state; C2 saves this with the same exact parent HOME/departure authority. */
public record Phase8FlightProgress(UUID member, UUID natal, Sex sex, long generation, long spell, long departedAt,
        Course course, Stage stage, long changedAt, long shedAt, @Nullable UUID starter) {
    static final long NOT_SET = -1;
    private static final int FORMAT = 1;

    public enum Stage {
        ASCEND, CRUISE, DESCEND, GROUNDED, FAILED, FAILED_GROUNDED;
        public boolean airborne() {
            return this == ASCEND || this == CRUISE || this == DESCEND;
        }
    }

    public record Course(BlockPos mound, BlockPos outlet, BlockPos landing, int cruiseY) {
        public Course {
            Objects.requireNonNull(mound);
            Objects.requireNonNull(outlet);
            Objects.requireNonNull(landing);
            mound = mound.immutable();
            outlet = outlet.immutable();
            landing = landing.immutable();
            long dx = (long) landing.getX() - mound.getX();
            long dz = (long) landing.getZ() - mound.getZ();
            long ox = (long) outlet.getX() - mound.getX();
            long oz = (long) outlet.getZ() - mound.getZ();
            if (Math.abs(dx) > 48 || Math.abs(dz) > 48 || dx * dx + dz * dz < 16L * 16 || dx * dx + dz * dz > 48L * 48
                    || !(Math.abs(ox) == 8 && oz == 0) || outlet.getY() != mound.getY()
                    || cruiseY < (long) mound.getY() + 15 || cruiseY > (long) mound.getY() + 24
                    || landing.getY() < (long) mound.getY() - 12 || landing.getY() >= cruiseY
                    || dx * ox + dz * oz <= 0) {
                throw new IllegalArgumentException("Unsupported lineage flight geometry");
            }
        }
    }

    public Phase8FlightProgress {
        Objects.requireNonNull(member);
        Objects.requireNonNull(natal);
        Objects.requireNonNull(sex);
        Objects.requireNonNull(course);
        Objects.requireNonNull(stage);
        if (member.equals(natal) || generation < 1 || spell < 0 || departedAt < spell || changedAt < departedAt
                || (sex == Sex.MALE) != (starter != null) || Objects.equals(starter, member) || Objects.equals(starter, natal)
                || (stage == Stage.ASCEND && changedAt != departedAt)
                || (stage == Stage.GROUNDED ? shedAt != changedAt
                        : stage == Stage.FAILED_GROUNDED ? shedAt < departedAt || shedAt >= changedAt : shedAt != NOT_SET)) {
            throw new IllegalArgumentException("Invalid protected flight state");
        }
    }

    public static Phase8FlightProgress departure(UUID member, UUID natal, Sex sex, long generation, long spell,
            long now, Course course, @Nullable UUID starter) {
        return new Phase8FlightProgress(member, natal, sex, generation, spell, now, course, Stage.ASCEND, now,
                NOT_SET, starter);
    }

    Optional<Phase8FlightProgress> advance(Stage next, long now) {
        if (now <= changedAt) return Optional.empty();
        if (stage == Stage.GROUNDED && next == Stage.FAILED_GROUNDED) {
            return Optional.of(new Phase8FlightProgress(member, natal, sex, generation, spell, departedAt, course, next,
                    now, shedAt, starter));
        }
        if (!stage.airborne()) return Optional.empty();
        boolean allowed = switch (stage) {
            case ASCEND -> next == Stage.CRUISE;
            case CRUISE -> next == Stage.DESCEND;
            case DESCEND -> next == Stage.GROUNDED;
            default -> false;
        };
        if (!allowed && next != Stage.FAILED) return Optional.empty();
        return Optional.of(new Phase8FlightProgress(member, natal, sex, generation, spell, departedAt, course, next,
                now, next == Stage.GROUNDED ? now : NOT_SET, starter));
    }

    /**
     * In the private 8B arena the saved spell is the first clear dusk. The saved departure tick
     * identifies its first or second opportunity; neither a later landing nor a reload renews it.
     * The host must also authenticate this spell against its own persisted private weather.
     * An impossible slot or overflowing deadline is unknown, not permission to pair or fail.
     */
    public long dawnCutoff() {
        long elapsed = departedAt - spell;
        long day = elapsed / Phase8FlightClock.DAY_TICKS;
        if (day >= Phase8FlightClock.MAX_WINDOWS
                || elapsed % Phase8FlightClock.DAY_TICKS >= Phase8FlightClock.DUSK_END - Phase8FlightClock.DUSK_START)
            return NOT_SET;
        long delay = day * Phase8FlightClock.DAY_TICKS + Phase8FlightClock.DAWN_START - Phase8FlightClock.DUSK_START;
        return spell > Long.MAX_VALUE - delay ? NOT_SET : spell + delay;
    }

    /** Only the active arena's positively witnessed unpaired dawn is allowed to request this. */
    public Optional<Phase8FlightProgress> failGrounded(long now) {
        return advance(Stage.FAILED_GROUNDED, now);
    }

    public CompoundTag save() {
        var tag = new CompoundTag();
        tag.putInt("v", FORMAT);
        tag.putUUID("member", member);
        tag.putUUID("natal", natal);
        tag.putString("sex", sex.name());
        tag.putLong("generation", generation);
        tag.putLong("spell", spell);
        tag.putLong("departedAt", departedAt);
        tag.putLong("mound", course.mound().asLong());
        tag.putLong("outlet", course.outlet().asLong());
        tag.putLong("landing", course.landing().asLong());
        tag.putInt("cruiseY", course.cruiseY());
        tag.putString("stage", stage.name());
        tag.putLong("changedAt", changedAt);
        tag.putLong("shedAt", shedAt);
        if (starter != null) tag.putUUID("starter", starter);
        return tag;
    }

    /** Unknown or malformed rows are for the host to preserve unchanged and hold inactive. */
    public static Optional<Phase8FlightProgress> read(CompoundTag tag, long now) {
        if (!tag.contains("v", Tag.TAG_INT) || tag.getInt("v") != FORMAT || !tag.contains("cruiseY", Tag.TAG_INT)
                || !tag.hasUUID("member") || !tag.hasUUID("natal") || !tag.contains("sex", Tag.TAG_STRING)
                || !tag.contains("stage", Tag.TAG_STRING)) {
            return Optional.empty();
        }
        for (String key : new String[] {"generation", "spell", "departedAt", "mound", "outlet", "landing", "changedAt", "shedAt"}) {
            if (!tag.contains(key, Tag.TAG_LONG)) return Optional.empty();
        }
        boolean starter = tag.contains("starter");
        if (tag.size() != (starter ? 15 : 14) || starter && !tag.hasUUID("starter") || tag.getLong("changedAt") > now) {
            return Optional.empty();
        }
        try {
            var course = new Course(BlockPos.of(tag.getLong("mound")), BlockPos.of(tag.getLong("outlet")),
                    BlockPos.of(tag.getLong("landing")), tag.getInt("cruiseY"));
            return Optional.of(new Phase8FlightProgress(tag.getUUID("member"), tag.getUUID("natal"),
                    Sex.valueOf(tag.getString("sex")), tag.getLong("generation"), tag.getLong("spell"),
                    tag.getLong("departedAt"), course, Stage.valueOf(tag.getString("stage")), tag.getLong("changedAt"),
                    tag.getLong("shedAt"), starter ? tag.getUUID("starter") : null));
        } catch (IllegalArgumentException unsupported) {
            return Optional.empty();
        }
    }
}

package com.antcolonies.savanna.colony;

import java.util.Set;
import java.util.UUID;

import com.antcolonies.colony.LineageBrood.Sex;
import com.antcolonies.savanna.colony.Phase8DepartureAuthority.DepartureKey;
import com.antcolonies.savanna.colony.Phase8DepartureAuthority.Member;
import com.antcolonies.savanna.colony.Phase8DepartureAuthority.StarterReceipt;
import com.antcolonies.savanna.colony.Phase8DepartureLedger.Entry;
import com.antcolonies.savanna.colony.Phase8FlightProgress.Course;
import com.antcolonies.savanna.colony.Phase8FlightProgress.Stage;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/**
 * Lossless v2 terminal certificate. Parent, mound and the map key are stored only once. No body,
 * seal or mutable stage slot lives here. Keep the actual starter token, not a re-minted substitute.
 * Words 0..9: generation, spell, departure, outlet, landing, cruiseY, last change, shed, death,
 * withdrawal. Male-only 10..13: token high/low, historical source, observed-at. Enum names, not ordinals.
 */
final class Phase8ArchivedDeparture {
    private static final Set<String> KEYS = Set.of("member", "sex", "stage", "words");
    private final Sex sex;
    private final Stage stage;
    private final long[] words;

    private Phase8ArchivedDeparture(Sex sex, Stage stage, long[] words) {
        if (words.length != (sex == Sex.MALE ? 14 : 10) || words[5] != (int) words[5])
            throw new IllegalArgumentException("Wrong terminal certificate length or altitude");
        this.sex = sex;
        this.stage = stage;
        this.words = words;
    }

    static boolean terminal(Entry row) {
        return row.seal() == null && (row.diedAt() >= 0 || row.withdrawnAt() >= 0);
    }

    static Phase8ArchivedDeparture pack(Entry row) {
        if (!terminal(row)) throw new IllegalArgumentException("Unresolved or sealed departure");
        var p = row.progress();
        var c = p.course();
        var s = row.starter();
        long[] words = new long[]{p.generation(), p.spell(), p.departedAt(), c.outlet().asLong(), c.landing().asLong(),
                c.cruiseY(), p.changedAt(), p.shedAt(), row.diedAt(), row.withdrawnAt()};
        if (s != null) {
            words = java.util.Arrays.copyOf(words, 14);
            words[10] = s.token().getMostSignificantBits();
            words[11] = s.token().getLeastSignificantBits();
            words[12] = s.source().asLong();
            words[13] = s.observedAt();
        }
        return new Phase8ArchivedDeparture(p.sex(), p.stage(), words);
    }

    Sex sex() { return sex; }

    boolean matchesHousehold(BlockPos mound, long generation) {
        return words[0] <= generation && (sex != Sex.MALE || Phase8DepartureLedger.natalGardenCell(mound, BlockPos.of(words[12])));
    }

    Entry unpack(UUID member, UUID natal, BlockPos mound) {
        var course = new Course(mound, BlockPos.of(words[3]), BlockPos.of(words[4]), (int) words[5]);
        var starter = sex == Sex.MALE ? new StarterReceipt(new UUID(words[10], words[11]),
                new DepartureKey(new Member(natal, member, sex), words[0], words[2]), BlockPos.of(words[12]), words[13]) : null;
        var progress = new Phase8FlightProgress(member, natal, sex, words[0], words[1], words[2], course,
                stage, words[6], words[7], starter == null ? null : starter.token());
        var row = new Entry(progress, starter, null, words[8], words[9]);
        if (!terminal(row)) throw new IllegalArgumentException("Nonterminal archive record");
        return row;
    }

    CompoundTag save(UUID member) {
        var tag = new CompoundTag();
        tag.putUUID("member", member);
        tag.putString("sex", sex.name());
        tag.putString("stage", stage.name());
        tag.putLongArray("words", words.clone());
        return tag;
    }

    static Phase8ArchivedDeparture read(CompoundTag tag) {
        if (!tag.getAllKeys().equals(KEYS) || !tag.hasUUID("member") || !tag.contains("sex", Tag.TAG_STRING)
                || !tag.contains("stage", Tag.TAG_STRING) || !tag.contains("words", Tag.TAG_LONG_ARRAY))
            throw new IllegalArgumentException("Malformed terminal certificate");
        return new Phase8ArchivedDeparture(Sex.valueOf(tag.getString("sex")), Stage.valueOf(tag.getString("stage")),
                tag.getLongArray("words").clone());
    }
}

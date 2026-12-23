package com.antcolonies.savanna.sandbox;

import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

import com.antcolonies.colony.LineageBrood.Sex;
import com.antcolonies.savanna.entity.TermiteAlateEntity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/** Exact retirement of formerly issued 8A home bodies, not inference from natal colony alone. */
final class Phase8RetiredAlates {
    static final int WRAPPED_SESSION_FORMAT = 8;
    private static final int MAX_MEMBERS = 4096;
    private final Set<Member> members = new HashSet<>();

    record Member(UUID natal, UUID member, Sex sex) {}

    boolean isEmpty() { return members.isEmpty(); }
    boolean contains(TermiteAlateEntity body) {
        return body.natal() != null && body.sex() != null
                && members.contains(new Member(body.natal(), body.getUUID(), body.sex()));
    }

    void requireRoom(Collection<Member> extra) {
        var count = new HashSet<>(members);
        count.addAll(extra);
        if (count.size() > MAX_MEMBERS)
            throw new IllegalStateException("Too many unresolved lineage body records. Keep this save and use a fresh sandbox.");
        var ids = new HashSet<UUID>();
        if (count.stream().anyMatch(member -> member.natal().equals(member.member()) || !ids.add(member.member())))
            throw new IllegalStateException("Conflicting retained-adult identity. Reset refused.");
    }

    void retire(Collection<Member> extra) {
        requireRoom(extra);
        members.addAll(extra);
    }

    ListTag save() {
        var rows = new ListTag();
        members.stream().sorted(Comparator.comparing(Member::natal).thenComparing(Member::member).thenComparing(Member::sex))
                .forEach(member -> {
                    var tag = new CompoundTag();
                    tag.putUUID("natal", member.natal());
                    tag.putUUID("member", member.member());
                    tag.putString("sex", member.sex().name());
                    rows.add(tag);
                });
        return rows;
    }

    boolean load(ListTag rows, Predicate<UUID> validRetiredOwner) {
        if (rows.isEmpty() || rows.size() > MAX_MEMBERS) return false;
        var seen = new HashSet<UUID>();
        for (Tag raw : rows) {
            if (!(raw instanceof CompoundTag row) || !row.getAllKeys().equals(Set.of("natal", "member", "sex"))
                    || !row.hasUUID("natal") || !row.hasUUID("member") || !row.contains("sex", Tag.TAG_STRING)) return false;
            UUID natal = row.getUUID("natal"), member = row.getUUID("member");
            if (!validRetiredOwner.test(natal) || natal.equals(member) || !seen.add(member)) return false;
            Sex sex;
            try { sex = Sex.valueOf(row.getString("sex")); }
            catch (IllegalArgumentException invalid) { return false; }
            members.add(new Member(natal, member, sex));
        }
        return true;
    }

    void clear() { members.clear(); }
}

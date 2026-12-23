package com.antcolonies.savanna.sandbox;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.antcolonies.colony.LineageBrood.Sex;
import com.antcolonies.savanna.colony.Phase8DepartureAuthority;
import com.antcolonies.savanna.colony.Phase8Tandem;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import org.junit.jupiter.api.Test;

class Phase8SettlementTest {
    private final UUID arena = UUID.fromString("fe5a6a44-aef3-8000-ad6d-110aa1230bfa");
    private final UUID daughter = UUID.fromString("fe5a6a44-aef3-8011-ad6d-110aa1230bfa");
    private final BlockPos origin = new BlockPos(16, 64, 32);

    @Test
    void typedExcavationIsBoundedAndUnsupportedDataSurvives() {
        var ledger = new Phase8Settlement(arena, origin, Set.of(arena));
        assertFalse(ledger.geometry(0).bounds().intersects(ledger.geometry(1).bounds()));
        assertEquals(3, ledger.requiredRibs(0).size());
        assertTrue(ledger.geometry(0).digCells().size() < Long.SIZE);
        var valid = ledger.save();
        var female = UUID.randomUUID();
        var male = UUID.randomUUID();
        var row = new CompoundTag();
        row.putUUID("pair", UUID.randomUUID());
        row.put("female", founder(female));
        row.put("male", founder(male));
        var token = founder(male);
        token.putUUID("token", starterToken(arena, male));
        token.putLong("source", origin.below(3).asLong());
        token.putLong("generation", 1);
        token.putLong("tick", 1);
        token.putLong("observedAt", 1);
        row.put("starter", token);
        row.putLong("pairedAt", 6);
        row.putUUID("daughter", daughter);
        row.putInt("plot", 0);
        row.putString("state", "DIGGING");
        row.putLong("started", 10);
        row.putLong("last", 26);
        row.putLong("mask", 3);
        row.putInt("f", 1);
        row.putInt("m", 1);
        row.putLong("sealed", -1);
        var rows = new ListTag();
        rows.add(row);
        valid.put("rows", rows);
        valid.putLong("clock", 26);
        var restored = Phase8Settlement.read(valid, arena, origin, Set.of(arena), 26);
        assertTrue(restored.operational());
        assertEquals(valid, restored.save());

        var exactFemale = new Phase8Tandem.Member(female, arena, Sex.FEMALE);
        var exactMale = new Phase8Tandem.Member(male, arena, Sex.MALE);
        var differentNatal = UUID.fromString("fe5a6a44-aef3-8044-ad6d-110aa1230bfa");
        assertTrue(restored.ownsMember(exactFemale));
        assertTrue(restored.ownsMember(exactMale));
        assertFalse(restored.ownsMember(new Phase8Tandem.Member(male, arena, Sex.FEMALE)));
        assertFalse(restored.ownsMember(new Phase8Tandem.Member(male, differentNatal, Sex.MALE)));
        assertFalse(restored.ownsMember(new Phase8Tandem.Member(UUID.randomUUID(), arena, Sex.MALE)));

        var abandoned = valid.copy();
        abandoned.getList("rows", 10).getCompound(0).putString("state", "ABANDONED");
        var released = Phase8Settlement.read(abandoned, arena, origin, Set.of(arena), 26);
        assertTrue(released.operational());
        assertFalse(released.ownsMember(exactMale));
        assertFalse(released.ownsMember(exactFemale));

        var unknown = valid.copy();
        unknown.getList("rows", 10).getCompound(0).putBoolean("future", true);
        var disconnected = valid.copy();
        disconnected.getList("rows", 10).getCompound(0).putLong("mask", 6);
        var otherChild = valid.copy();
        otherChild.getList("rows", 10).getCompound(0).putUUID("daughter", UUID.randomUUID());
        var wrongStarter = valid.copy();
        var foreignStarter = wrongStarter.getList("rows", 10).getCompound(0).getCompound("starter");
        foreignStarter.putUUID("member", female);
        foreignStarter.putUUID("token", starterToken(arena, female)); // canonical token for the wrong stable member
        var wrongNatal = valid.copy();
        var otherSource = wrongNatal.getList("rows", 10).getCompound(0).getCompound("starter");
        otherSource.putUUID("natal", differentNatal);
        otherSource.putUUID("token", starterToken(differentNatal, male)); // canonical token for the wrong parent
        var wrongToken = valid.copy();
        wrongToken.getList("rows", 10).getCompound(0).getCompound("starter").putUUID("token", UUID.randomUUID());
        var pairAliasesFounder = valid.copy();
        pairAliasesFounder.getList("rows", 10).getCompound(0).putUUID("pair", male);
        var lateContact = valid.copy();
        lateContact.getList("rows", 10).getCompound(0).putLong("pairedAt", 11); // after claim
        var earlyContact = valid.copy();
        earlyContact.getList("rows", 10).getCompound(0).putLong("pairedAt", 0); // before male departure
        var noContact = valid.copy();
        noContact.getList("rows", 10).getCompound(0).remove("pairedAt");
        var liveDuplicate = valid.copy();
        var alias = row.copy();
        alias.putUUID("pair", UUID.randomUUID());
        alias.putUUID("daughter", UUID.fromString("fe5a6a44-aef3-8022-ad6d-110aa1230bfa"));
        liveDuplicate.getList("rows", 10).add(alias);
        for (var invalid : List.of(unknown, disconnected, otherChild, wrongStarter, wrongNatal, wrongToken, pairAliasesFounder,
                lateContact, earlyContact, noContact, liveDuplicate)) {
            var held = Phase8Settlement.read(invalid, arena, origin, Set.of(arena), 26);
            assertFalse(held.operational());
            assertFalse(held.ownsMember(exactMale));
            assertEquals(invalid, held.save());
        }
        assertFalse(Phase8Settlement.read(valid, arena, origin, Set.of(arena), 25).operational());
    }

    private static UUID starterToken(UUID natal, UUID male) {
        return Phase8DepartureAuthority.starterToken(new Phase8DepartureAuthority.Member(natal, male, Sex.MALE));
    }

    private CompoundTag founder(UUID member) {
        var tag = new CompoundTag();
        tag.putUUID("natal", arena);
        tag.putUUID("member", member);
        return tag;
    }
}

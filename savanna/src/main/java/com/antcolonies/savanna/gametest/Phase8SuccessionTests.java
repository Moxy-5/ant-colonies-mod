package com.antcolonies.savanna.gametest;

import java.util.UUID;

import com.antcolonies.colony.Caste;
import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.RoyalLineage;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.SavannaSpecies;
import com.antcolonies.savanna.colony.FoodCycle;
import com.antcolonies.savanna.colony.Phase8Trial;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.entity.TermiteKingEntity;
import com.antcolonies.savanna.registry.SavannaEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public final class Phase8SuccessionTests {
    private Phase8SuccessionTests() {}

    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void phase8OnlyExactStampedKingCanReleaseCarriedEgg(GameTestHelper h) {
        var level = h.getLevel();
        var manager = ColonyManager.get(level);
        for (int variant = 0; variant < 4; variant++) {
            BlockPos at = h.absolutePos(new BlockPos(31 + variant * 2, 12, 32));
            var king = SavannaEntities.TERMITE_KING.get().create(level);
            UUID id = UUID.randomUUID();
            Colony trial = manager.createTrial(SavannaSpecies.MACROTERMES, id, UUID.randomUUID(), at, SavannaParts.TERMITE_TRIAL);
            UUID eggId = UUID.randomUUID();
            try {
                king.moveTo(at.getX() + .5, at.getY(), at.getZ() + .5, 0, 0);
                h.assertTrue(level.addFreshEntity(king), "could not register controlled king");
                king.becomeKingOf(level, trial);
                FoodCycle.enableProcessing(trial);
                Phase8Trial.enable(trial, king.getUUID());
                var egg = trial.brood().spawnEgg(level, king.getX(), king.getY(), king.getZ());
                egg.setCommitment(new com.antcolonies.colony.Brood.Commitment(
                        eggId, com.antcolonies.colony.Brood.WorkerPath.FEMALE_FIRST));
                h.assertTrue(trial.brood().pickUpEgg(level, king, egg), "could not obtain a real carried egg");
                trial.part(SavannaParts.KING_CARE).orElseThrow().pickedUp(king.getUUID());
                var stamp = Phase8Trial.royalBodyStamp(trial);
                if (variant == 1) stamp.putLong("generation", 2L);
                if (variant == 2) stamp.putString("generation", "future");
                if (variant == 3) stamp.putInt("format", 900);
                var body = new CompoundTag();
                king.addAdditionalSaveData(body);
                body.put(Phase8Trial.ROYAL_BODY_KEY, stamp.copy());
                king.readAdditionalSaveData(body);
                h.assertTrue((trial.getKing(level) == king) == (variant == 0), "unsupported stamp appeared in royal lookup");
                if (variant != 0) {
                    king.tick();
                    var kept = new CompoundTag();
                    king.addAdditionalSaveData(kept);
                    h.assertTrue(king.isAlive() && stamp.equals(kept.get(Phase8Trial.ROYAL_BODY_KEY)),
                            "unsupported or future body was discarded or normalized");
                }
                king.hurt(level.damageSources().genericKill(), Float.MAX_VALUE);
                long dropped = trial.brood().getEggs(level).stream().filter(e -> e.commitment() != null
                        && eggId.equals(e.commitment().id())).count();
                if (variant == 0) {
                    h.assertTrue(dropped == 1 && !trial.brood().holdsEgg(king.getUUID())
                            && !trial.save().hasUUID("kingWithEgg") && trial.getCount(TermiteKingEntity.CASTE) == 0,
                            "exact king failed to issue one paid identity-preserving cargo drop");
                } else {
                    h.assertTrue(dropped == 0 && trial.brood().holdsEgg(king.getUUID())
                            && trial.save().getUUID("kingWithEgg").equals(king.getUUID())
                            && trial.royalLineage().orElseThrow().hasLivingPair(),
                            "invalid king mutated the carry ledger or current royal state");
                }
            } finally {
                trial.brood().getEggs(level).forEach(net.minecraft.world.entity.Entity::discard);
                king.discard();
                manager.removeColony(id);
            }
        }
        h.succeed();
    }

    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void phase8StampedRoyalsCannotMutateLegacyOwner(GameTestHelper h) {
        var level = h.getLevel();
        var manager = ColonyManager.get(level);
        BlockPos at = h.absolutePos(new BlockPos(32, 12, 32));
        var queen = SavannaEntities.TERMITE_QUEEN.get().create(level);
        var king = SavannaEntities.TERMITE_KING.get().create(level);
        var id = UUID.randomUUID();
        var old = manager.createColony(SavannaSpecies.MACROTERMES, id, queen.getUUID(), at);
        old.setCount(Caste.WORKER, 6);
        try {
            queen.moveTo(at.getX() + .5, at.getY(), at.getZ() + .5, 0, 0);
            king.moveTo(at.getX() + 1.5, at.getY(), at.getZ() + .5, 0, 0);
            level.addFreshEntity(queen);
            level.addFreshEntity(king);
            queen.becomeQueenOf(old);
            king.becomeKingOf(level, old);
            for (var body : java.util.List.of(queen, king)) {
                var raw = new CompoundTag();
                body.addAdditionalSaveData(raw);
                var foreign = new CompoundTag();
                foreign.putInt("format", 1);
                foreign.putUUID("owner", UUID.randomUUID());
                foreign.putLong("generation", 1);
                raw.put(Phase8Trial.ROYAL_BODY_KEY, foreign);
                body.readAdditionalSaveData(raw);
                h.assertTrue(body.getColony() == null, "foreign protected body acquired legacy authority");
            }
            h.assertTrue(old.getQueen(level) == null && old.getKing(level) == null, "legacy service found a protected body");
            queen.hurt(level.damageSources().genericKill(), Float.MAX_VALUE);
            king.hurt(level.damageSources().genericKill(), Float.MAX_VALUE);
            h.assertTrue(manager.getColony(id) == old && !old.isQueenless() && old.getCount(TermiteKingEntity.CASTE) == 1,
                    "stamped orphan changed an unrelated legacy royal state");
            h.succeed();
        } finally {
            queen.discard();
            king.discard();
            manager.removeColony(id);
        }
    }

    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void phase8FutureLineageClockOrFertilityIsKeptUnread(GameTestHelper h) {
        var level = h.getLevel();
        var manager = ColonyManager.get(level);
        BlockPos at = h.absolutePos(new BlockPos(32, 12, 32));
        var id = UUID.randomUUID();
        var trial = manager.createTrial(SavannaSpecies.MACROTERMES, id, UUID.randomUUID(), at, SavannaParts.TERMITE_TRIAL);
        try {
            trial.setCount(TermiteKingEntity.CASTE, 1);
            FoodCycle.enableProcessing(trial);
            Phase8Trial.enable(trial, UUID.randomUUID());
            for (int variant = 0; variant < 3; variant++) {
                var record = trial.save();
                var pair = record.getCompound(RoyalLineage.KEY);
                record.getCompound("castes").putInt(TermiteKingEntity.CASTE, 0);
                long death = variant == 2 ? Long.MAX_VALUE - 5000 : 100;
                pair.putLong("clockAt", death);
                pair.putLong("kingDiedAt", death);
                pair.putLong("fertilityEndsAt", variant == 1 ? Long.MAX_VALUE : death + Phase8Trial.broodCycleTicks(trial));
                var rows = new ListTag();
                rows.add(record.copy());
                var wrapper = new CompoundTag();
                wrapper.put("colonies", rows);
                var loaded = ColonyManager.loadForTests(wrapper, 1000);
                if (variant == 0) {
                    h.assertTrue(loaded.getColony(id) != null && !loaded.inactiveVersion(id),
                            "plausible absolute widow window failed to load");
                } else {
                    h.assertTrue(loaded.getColony(id) == null && loaded.inactiveVersion(id)
                            && loaded.save(new CompoundTag(), level.registryAccess()).getList("colonies", Tag.TAG_COMPOUND)
                                .getCompound(0).equals(record), "invalid observed clock or duration activated or mutated");
                }
            }
            h.succeed();
        } finally {
            manager.removeColony(id);
        }
    }

    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void phase8FutureRetainedLedgerClockStaysUnread(GameTestHelper h) {
        var level = h.getLevel();
        var manager = ColonyManager.get(level);
        var id = UUID.randomUUID();
        var at = h.absolutePos(new BlockPos(32, 12, 32));
        var trial = manager.createTrial(SavannaSpecies.MACROTERMES, id, UUID.randomUUID(), at, SavannaParts.TERMITE_TRIAL);
        try {
            trial.setCount(TermiteKingEntity.CASTE, 1);
            FoodCycle.enableProcessing(trial);
            Phase8Trial.enable(trial, UUID.randomUUID());
            long stampedAt = level.getGameTime();
            for (int variant = 0; variant < 5; variant++) {
                var record = trial.save();
                var retained = record.getCompound("foodCycleTrial").getCompound("lineageDevelopment");
                h.assertTrue(retained.hasUUID("owner") && retained.getUUID("owner").equals(id),
                        "test requires an otherwise supported and matching retained owner");
                switch (variant) {
                    case 0 -> retained.putLong("clock", stampedAt);
                    case 1 -> retained.putLong("clock", stampedAt + 1);
                    case 2 -> retained.putLong("clock", Long.MAX_VALUE);
                    case 3 -> retained.putInt("clock", (int)Math.min(Integer.MAX_VALUE, stampedAt));
                    case 4 -> retained.putLong("clock", -1);
                }
                var rows = new ListTag();
                rows.add(record.copy());
                var wrapper = new CompoundTag();
                wrapper.put("colonies", rows);
                var loaded = ColonyManager.loadForTests(wrapper, stampedAt);
                if (variant == 0) {
                    h.assertTrue(loaded.getColony(id) != null && !loaded.inactiveVersion(id),
                            "a development clock exactly at the actual game tick failed to load");
                } else {
                    h.assertTrue(loaded.getColony(id) == null && loaded.inactiveVersion(id)
                            && loaded.save(new CompoundTag(), level.registryAccess()).getList("colonies", Tag.TAG_COMPOUND)
                                .getCompound(0).equals(record), "future, negative, or wrongly typed development clock was activated or changed");
                }
            }
            h.succeed();
        } finally {
            manager.removeColony(id);
        }
    }

    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void phase8DeclinedHouseholdKeepsItsLastRetainedAdult(GameTestHelper h) {
        var level = h.getLevel();
        var manager = ColonyManager.get(level);
        var home = h.absolutePos(new BlockPos(32, 12, 32));
        level.setBlockAndUpdate(home, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(home.above(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
        var id = UUID.randomUUID();
        var queen = UUID.randomUUID();
        var king = UUID.randomUUID();
        var trial = manager.createTrial(SavannaSpecies.MACROTERMES, id, queen, home, SavannaParts.TERMITE_TRIAL);
        com.antcolonies.savanna.entity.TermiteAlateEntity last = null;
        try {
            trial.setCount(TermiteKingEntity.CASTE, 1);
            FoodCycle.enableProcessing(trial);
            Phase8Trial.enable(trial, king);
            last = com.antcolonies.savanna.colony.Phase8Development.seedHomeAdultForTests(
                    level, trial, UUID.randomUUID(), com.antcolonies.colony.LineageBrood.Sex.FEMALE, home);
            h.assertTrue(last != null, "positive control: single prepared home adult did not register");
            h.assertTrue(trial.confirmRoyalLoss(level, RoyalLineage.Role.QUEEN, queen, 1)
                    && trial.confirmRoyalLoss(level, RoyalLineage.Role.KING, king, 1)
                    && trial.failLineageAttempt(level), "could not prepare an already declined household");
            h.assertTrue(trial.getMemberCount() == 0 && trial.brood().countBrood(level) == 0
                    && trial.royalLineage().orElseThrow().attempt().status() == RoyalLineage.Status.FAILED,
                    "test has another owner-retaining member or an open attempt");
            h.assertTrue(trial.tick(level) && manager.getColony(id) == trial && last.isAlive(),
                    "last authoritative home alate was abandoned after succession declined");
            last.hurt(level.damageSources().genericKill(), Float.MAX_VALUE);
            h.assertTrue(!last.isAlive() && !trial.tick(level), "confirmed loss of last home alate did not allow decline");
            h.succeed();
        } finally {
            if (last != null) last.discard();
            manager.removeColony(id);
        }
    }

    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void phase8PhysicalRoyalLossOrdersAndReplay(GameTestHelper h) {
        var level = h.getLevel();
        var manager = ColonyManager.get(level);
        for (boolean kingFirst : new boolean[] {true, false}) {
            BlockPos home = h.absolutePos(new BlockPos(32 + (kingFirst ? 0 : 4), 12, 32));
            var queen = SavannaEntities.TERMITE_QUEEN.get().create(level);
            var king = SavannaEntities.TERMITE_KING.get().create(level);
            var lateQueen = SavannaEntities.TERMITE_QUEEN.get().create(level);
            UUID id = UUID.randomUUID();
            var colony = manager.createTrial(SavannaSpecies.MACROTERMES, id, queen.getUUID(), home, SavannaParts.TERMITE_TRIAL);
            try {
                queen.moveTo(home.getX() + .5, home.getY(), home.getZ() + .5, 0, 0);
                king.moveTo(home.getX() + 1.5, home.getY(), home.getZ() + .5, 0, 0);
                lateQueen.moveTo(home.getX() + 2.5, home.getY(), home.getZ() + .5, 0, 0);
                queen.setNoAi(true);
                king.setNoAi(true);
                level.addFreshEntity(queen);
                level.addFreshEntity(king);
                level.addFreshEntity(lateQueen);
                queen.becomeQueenOf(colony);
                king.becomeKingOf(level, colony);
                colony.setCount(Caste.WORKER, 6);
                FoodCycle.enableProcessing(colony);
                Phase8Trial.enable(level, colony, king.getUUID());
                h.assertTrue(Phase8Trial.broodCycleTicks(colony) == 2200, "unexpected trial brood cycle");
                var stale = new CompoundTag();
                lateQueen.addAdditionalSaveData(stale);
                stale.putUUID("ColonyId", id);
                lateQueen.readAdditionalSaveData(stale);
                long now = level.getGameTime();
                lateQueen.hurt(level.damageSources().genericKill(), Float.MAX_VALUE);
                h.assertTrue(colony.royalLineage().orElseThrow().hasLivingPair(), "unkeyed or stale queen killed incumbent");
                var first = kingFirst ? king : queen;
                var second = kingFirst ? queen : king;
                first.hurt(level.damageSources().genericKill(), Float.MAX_VALUE);
                var survivor = Colony.load(colony.save()).royalLineage().orElseThrow();
                h.assertTrue(!survivor.bothLost() && survivor.attempt() == null, "attempt opened on first loss");
                if (kingFirst) {
                    h.assertTrue(survivor.kingDiedAt() == now && survivor.fertilityEndsAt() == now + 2200
                            && survivor.canLayViable(now + 2199) && !survivor.canLayViable(now + 2200),
                            "absolute widow fertility boundary changed on round trip");
                } else {
                    h.assertTrue(colony.getKing(level) == king && colony.coFounderCount() == 1
                            && survivor.queenDiedAt() == now && !survivor.canLayViable(now),
                            "widower abandoned, replaced or queen still viable");
                }
                second.hurt(level.damageSources().genericKill(), Float.MAX_VALUE);
                var both = Colony.load(colony.save()).royalLineage().orElseThrow();
                h.assertTrue(both.bothLost() && both.attempt() != null && both.attempt().startedAt() == now
                        && both.attempt().status() == RoyalLineage.Status.WAITING && colony.isQueenless()
                        && colony.getCount(TermiteKingEntity.CASTE) == 0, "second death did not open one keyed attempt");
                h.assertTrue(!colony.confirmRoyalLoss(level, RoyalLineage.Role.KING, king.getUUID(), 1)
                        && colony.royalLineage().orElseThrow().equals(both), "replayed callback rewrote dead pair");
            } finally {
                queen.discard();
                king.discard();
                lateQueen.discard();
                manager.removeColony(id);
            }
        }
        h.succeed();
    }

    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void phase8AwayStarvationNotAbsenceEndsSamePair(GameTestHelper h) {
        var level = h.getLevel();
        var manager = ColonyManager.get(level);
        var home = h.absolutePos(new BlockPos(32, 12, 32));
        var id = UUID.randomUUID();
        var first = manager.createTrial(SavannaSpecies.MACROTERMES, id, UUID.randomUUID(), home, SavannaParts.TERMITE_TRIAL);
        try {
            first.setCount(Caste.WORKER, 6);
            first.setCount(TermiteKingEntity.CASTE, 1);
            FoodCycle.enableProcessing(first);
            Phase8Trial.enable(first, UUID.randomUUID());
            var saved = first.save();
            saved.putBoolean("hadFood", true); // prepared established household, no meal supplied during the check
            var colony = Colony.load(saved);
            manager.replaceForTests(colony);
            colony.away().setOnForTests(true);
            colony.away().setAwayForTests(true);
            colony.away().setGraceForTests(0L);
            var care = colony.part(SavannaParts.KING_CARE).orElseThrow();
            long now = level.getGameTime();
            colony.queenCare().setQueenLastFed(now);
            care.setLastFed(now);
            manager.tickColonies(level, ColonyManager.tickSlot(colony));
            h.assertTrue(colony.getQueen(level) == null && colony.getKing(level) == null
                    && colony.royalLineage().orElseThrow().hasLivingPair(), "body absence was promoted to a death");
            long expired = now - colony.profile().queen().starveTicks() - colony.profile().worker().mealIntervalTicks() - 40;
            colony.queenCare().setQueenLastFed(expired);
            manager.tickColonies(level, ColonyManager.tickSlot(colony));
            var confirmed = colony.royalLineage().orElseThrow();
            h.assertTrue(confirmed.queenDiedAt() == now && confirmed.kingDiedAt() == RoyalLineage.NO_TIME,
                    "authoritative away queen starvation not recorded or affected the king");
            care.setLastFed(expired);
            manager.tickColonies(level, ColonyManager.tickSlot(colony));
            var pair = Colony.load(colony.save()).royalLineage().orElseThrow();
            h.assertTrue(pair.bothLost() && pair.kingDiedAt() == now && pair.attempt().startedAt() == now
                    && pair.generation() == 1, "away starvation did not produce the same single saved attempt");
            h.succeed();
        } finally {
            manager.removeColony(id);
        }
    }

    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void phase8ConflictingRawRowsQuarantineInEitherOrder(GameTestHelper h) {
        var level = h.getLevel();
        var manager = ColonyManager.get(level);
        var home = h.absolutePos(new BlockPos(32, 12, 32));
        var id = UUID.randomUUID();
        var trial = manager.createTrial(SavannaSpecies.MACROTERMES, id, UUID.randomUUID(), home, SavannaParts.TERMITE_TRIAL);
        try {
            trial.setCount(TermiteKingEntity.CASTE, 1);
            FoodCycle.enableProcessing(trial);
            Phase8Trial.enable(trial, UUID.randomUUID());
            var incompatible = trial.save();
            incompatible.getCompound(RoyalLineage.KEY).putInt("format", 3000);
            var orphan = trial.save();
            orphan.remove(RoyalLineage.KEY);
            h.assertTrue(orphan.getCompound("foodCycleTrial").contains("lineageDevelopment"),
                    "test requires the exact protected nested companion");
            var futureOrphan = orphan.copy();
            var futureFood = futureOrphan.getCompound("foodCycleTrial");
            futureFood.remove("lineageDevelopment");
            futureFood.putString("lineageDevelopmentFuture", "future data");
            var old = new Colony(id, SavannaSpecies.MACROTERMES, UUID.randomUUID(), home.east()).save();
            var otherId = UUID.randomUUID();
            var other = new Colony(otherId, SavannaSpecies.MACROTERMES, UUID.randomUUID(), home.west()).save();
            var incidentalId = UUID.randomUUID();
            var incidental = new Colony(incidentalId, SavannaSpecies.MACROTERMES, UUID.randomUUID(), home.west(2)).save();
            var differentNamespace = new CompoundTag();
            differentNamespace.putInt("lineageDevelopment", 7);
            differentNamespace.putString("lineageDevelopmentFuture", "unrelated namespace");
            incidental.put("userNotes", differentNamespace);
            for (var invalid : java.util.List.of(incompatible, orphan, futureOrphan)) for (boolean trialFirst : new boolean[] {true, false}) {
                var a = trialFirst ? invalid : old;
                var b = trialFirst ? old : invalid;
                var rows = new ListTag();
                rows.add(a.copy());
                rows.add(b.copy());
                rows.add(other.copy());
                rows.add(incidental.copy());
                var tag = new CompoundTag();
                tag.put("colonies", rows);
                var loaded = ColonyManager.loadForTests(tag);
                var returned = loaded.save(new CompoundTag(), level.registryAccess()).getList("colonies", Tag.TAG_COMPOUND);
                h.assertTrue(loaded.unreadCount() == 2 && loaded.getColony(id) == null && loaded.inactiveVersion(id)
                        && returned.contains(a) && returned.contains(b), "duplicate order activated or mutated an incompatible colony");
                h.assertTrue(loaded.getColony(otherId) != null && returned.contains(other)
                        && loaded.getColony(incidentalId) != null && !loaded.inactiveVersion(incidentalId),
                        "unrelated legacy profile or incidental key was misclassified");
            }
            h.succeed();
        } finally {
            manager.removeColony(id);
        }
    }
}

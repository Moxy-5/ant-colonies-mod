package com.antcolonies.savanna.gametest;

import java.util.UUID;

import com.antcolonies.colony.Brood;
import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.RoyalLineage;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.SavannaSpecies;
import com.antcolonies.savanna.colony.FoodCycle;
import com.antcolonies.savanna.colony.Phase7Trial;
import com.antcolonies.savanna.colony.Phase8Trial;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.entity.TermiteKingEntity;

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
public final class Phase8RoyalScopeTests {
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void phase8LegacyProtectedBroodSaveBlocksRefounding(GameTestHelper h) {
        var id = UUID.randomUUID();
        var home = h.absolutePos(new BlockPos(32, 12, 32));
        var legacy = new Colony(id, SavannaSpecies.MACROTERMES, UUID.randomUUID(), home);
        for (String store : new String[] {"youngInside", "carriedEggs", "frozen"}) {
            var bad = legacy.save();
            var row = new CompoundTag();
            row.putBoolean("egg", true);
            row.putLong("left", 1);
            row.putInt("fed", 0);
            row.putUUID("worker", UUID.randomUUID());
            row.putUUID("id", UUID.randomUUID());
            row.putUUID("broodId", UUID.randomUUID());
            row.putString("workerPath", "LINEAGE_MALE_OPEN");
            row.putString("kind", "EGG");
            row.putString("load", "NONE");
            var rows = new ListTag();
            rows.add(row);
            if ("frozen".equals(store)) bad.getCompound("away").put(store, rows);
            else bad.put(store, rows);
            var wrapper = new CompoundTag();
            var colonies = new ListTag();
            colonies.add(bad.copy());
            wrapper.put("colonies", colonies);
            var held = ColonyManager.loadForTests(wrapper);
            h.assertTrue(held.inactiveVersion(id) && held.getColony(id) == null
                    && held.save(new CompoundTag(), h.getLevel().registryAccess())
                        .getList("colonies", Tag.TAG_COMPOUND).getCompound(0).equals(bad),
                    "unread protected brood should preserve identity and block refounding for " + store);
        }
        h.succeed();
    }

    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void phase8ProtectedEggCannotPoisonLegacyFreeze(GameTestHelper h) {
        var level = h.getLevel();
        var home = h.absolutePos(new BlockPos(32, 12, 32));
        var manager = ColonyManager.get(level);
        var id = UUID.randomUUID();
        var colony = manager.createColony(SavannaSpecies.MACROTERMES, id, UUID.randomUUID(), home);
        var egg = colony.brood().spawnEgg(level, home.getX() + .5, home.getY(), home.getZ() + .5);
        var control = colony.brood().spawnEgg(level, home.getX() + .5, home.getY(), home.getZ() + .5);
        try {
            colony.away().setOnForTests(true);
            egg.setCommitment(new Brood.Commitment(UUID.randomUUID(), Brood.WorkerPath.LINEAGE_FEMALE_OPEN));
            var expected = egg.commitment();
            colony.away().freeze(level, egg);
            colony.away().freeze(level, control);
            var save = colony.save();
            var frozen = save.getCompound("away").getList("frozen", Tag.TAG_COMPOUND);
            h.assertTrue(frozen.size() == 1 && frozen.getCompound(0).getUUID("id").equals(control.getUUID()),
                    "a protected egg entered the legacy colony's saved away ledger or ordinary freezing regressed");
            h.assertTrue(egg.isAlive() && expected.equals(egg.commitment()), "unsupported body was mutated or removed");
            h.assertTrue(Colony.load(save).getId().equals(id), "legacy colony cannot be loaded after freeze");
            h.succeed();
        } finally {
            egg.discard();
            control.discard();
            manager.removeColony(id);
        }
    }

    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void phase8RoyalTrialMarkerKeepsUnsupportedRecords(GameTestHelper h) {
        var level = h.getLevel();
        var home = h.absolutePos(new BlockPos(32, 12, 32));
        var manager = ColonyManager.get(level);
        var id = UUID.randomUUID();
        var king = UUID.randomUUID();
        var queen = UUID.randomUUID();
        var trial = manager.createTrial(SavannaSpecies.MACROTERMES, id, queen, home, SavannaParts.TERMITE_TRIAL);
        try {
            var legacy = new Colony(UUID.randomUUID(), SavannaSpecies.MACROTERMES, UUID.randomUUID(), home);
            h.assertTrue(!Phase8Trial.active(Colony.load(legacy.save())), "legacy gained lineage");
            FoodCycle.enableProcessing(trial);
            h.assertTrue(!Phase8Trial.active(Colony.load(trial.save())), "older food trial gained lineage");
            Phase7Trial.enable(trial, Phase7Trial.Layout.TWO_ROUTE);
            h.assertTrue(!Phase8Trial.active(Colony.load(trial.save())), "older defense trial gained lineage");
            trial.setCount(TermiteKingEntity.CASTE, 1);
            Phase8Trial.enable(trial, king);
            var record = Colony.load(trial.save()).royalLineage().orElseThrow();
            h.assertTrue(record.queen().equals(queen) && record.king().equals(king)
                    && record.generation() == 1 && record.hasLivingPair(), "incumbent identity did not round trip");
            h.assertTrue(trial.getQueen(level) == null && trial.royalLineage().orElseThrow().hasLivingPair(),
                    "missing body acquired a confirmed lineage loss");
            for (int variant = 0; variant < 22; ++variant) {
                var bad = trial.save();
                var marker = bad.getCompound(RoyalLineage.KEY);
                switch (variant) {
                    case 0 -> marker.putInt("format", 2);
                    case 1 -> marker.putUUID("owner", UUID.randomUUID());
                    case 2 -> marker.putLong("site", home.east().asLong());
                    case 3 -> marker.putInt("generation", 1);
                    case 4 -> marker.putUUID("queen", UUID.randomUUID());
                    case 5 -> marker.putUUID("king", queen);
                    case 6 -> marker.putLong("queenDiedAt", 50);
                    case 7 -> marker.putLong("fertilityEndsAt", 999);
                    case 8 -> marker.putLong("clockAt", -1);
                    case 9 -> bad.putString(RoyalLineage.KEY, "not a marker");
                    case 10 -> bad.remove("foodCycleTrial");
                    case 11 -> bad.remove(Colony.VERSION_KEY);
                    case 12 -> {
                        bad.remove(Colony.VERSION_KEY);
                        bad.remove(RoyalLineage.KEY);
                        bad.putInt("phase8OnlyCompanion", 1);
                    }
                    case 13 -> bad.putInt("phase8Unrecognized", 1);
                    case 14 -> bad.putLong("queenDiedAt", 90);
                    case 15 -> bad.putString("queenDiedAt", "not a tick");
                    case 16 -> {
                        marker.putLong("clockAt", 50);
                        marker.putLong("queenDiedAt", 50);
                    }
                    case 17 -> bad.getCompound("castes").remove(TermiteKingEntity.CASTE);
                    case 18 -> bad.getCompound("castes").putLong(TermiteKingEntity.CASTE, 1);
                    case 19 -> bad.getCompound("castes").putInt(TermiteKingEntity.CASTE, 2);
                    case 20 -> {
                        marker.putLong("clockAt", 50);
                        marker.putLong("kingDiedAt", 50);
                        marker.putLong("fertilityEndsAt", 2250);
                    }
                    case 21 -> bad.getCompound("castes").putInt(TermiteKingEntity.CASTE, 0);
                }
                var worldRecord = new CompoundTag();
                var colonies = new ListTag();
                colonies.add(bad.copy());
                worldRecord.put("colonies", colonies);
                var held = ColonyManager.loadForTests(worldRecord);
                h.assertTrue(held.inactiveVersion(id) && held.getColony(id) == null
                        && held.save(new CompoundTag(), level.registryAccess())
                           .getList("colonies", Tag.TAG_COMPOUND).getCompound(0).equals(bad),
                        "invalid record activated or changed on derived save: " + variant);
            }
            h.succeed();
        } finally {
            manager.removeColony(id);
        }
    }
}

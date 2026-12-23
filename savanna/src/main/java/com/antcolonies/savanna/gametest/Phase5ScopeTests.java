package com.antcolonies.savanna.gametest;

import java.util.UUID;
import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyHooks;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.SavannaSpecies;
import com.antcolonies.savanna.colony.FoodCycle;
import com.antcolonies.savanna.colony.SavannaParts;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public final class Phase5ScopeTests {
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void phase5ScopeSavedOptInAndUnknown(GameTestHelper h) {
        var level = h.getLevel();
        var home = h.absolutePos(new BlockPos(32, 12, 32));
        var manager = ColonyManager.get(level);
        var id = UUID.randomUUID();
        var trial = manager.createTrial(SavannaSpecies.MACROTERMES, id, UUID.randomUUID(), home, SavannaParts.TERMITE_TRIAL);
        try {
            h.assertTrue(!trial.save().contains("foodCycleTrial") && !FoodCycle.active(Colony.load(trial.save())),
                    "old trial acquired a new opt-in automatically");
            FoodCycle.enableProcessing(trial);
            var copy = Colony.load(trial.save());
            h.assertTrue(FoodCycle.active(copy) && FoodCycle.processing(copy)
                    && FoodCycle.acceptedHarvestBroodMeals(copy) == 0, "lost processing opt-in or invented a meal");

            var unknown = trial.save();
            var future = new CompoundTag();
            future.putInt("format", 99);
            future.putString("payload", "future");
            unknown.put("foodCycleTrial", future);
            var garden = unknown.getCompound("gardenSeen");
            var extra = new CompoundTag();
            extra.putString("futureBedData", "must survive unchanged");
            garden.put("futureProvenance", extra);
            unknown.put("gardenSeen", garden);
            var worldRecord = new CompoundTag();
            var all = new net.minecraft.nbt.ListTag();
            all.add(unknown);
            worldRecord.put("colonies", all);
            var held = ColonyManager.loadForTests(worldRecord);
            h.assertTrue(held.inactiveVersion(id) && held.getColony(id) == null && held.unreadCount() == 1
                    && held.save(new CompoundTag(), level.registryAccess())
                    .getList("colonies", net.minecraft.nbt.Tag.TAG_COMPOUND).getCompound(0).equals(unknown),
                    "unknown trial must not tick, and the entire raw record must survive");

            for (int i = 0; i < 4; i++) {
                var bad = trial.save();
                var meals = bad.getCompound("foodCycleTrial");
                switch (i) {
                    case 0 -> meals.putString("harvestedBroodMeals", "bad");
                    case 1 -> meals.putInt("harvestedBroodMeals", 1);
                    case 2 -> meals.putInt("queenMeals", -1);
                    case 3 -> bad.getCompound("gardenSeen").putString("plantBeds", "bad");
                }
                var records = new net.minecraft.nbt.ListTag();
                records.add(bad.copy());
                worldRecord.put("colonies", records);
                var quarantined = ColonyManager.loadForTests(worldRecord);
                h.assertTrue(quarantined.inactiveVersion(id) && quarantined.getColony(id) == null
                        && quarantined.save(new CompoundTag(), level.registryAccess())
                        .getList("colonies", net.minecraft.nbt.Tag.TAG_COMPOUND).getCompound(0).equals(bad),
                        "malformed trial was activated or rewritten: " + i);
            }

            var ordinary = new Colony(UUID.randomUUID(), SavannaSpecies.MACROTERMES, UUID.randomUUID(), home);
            h.assertTrue(!FoodCycle.active(ordinary) && !ordinary.save().contains("foodCycleTrial")
                    && !ordinary.hooks().first(ColonyHooks.CASTES).firstSoldierTrial(), "ordinary new behavior");
            h.succeed();
        } finally {
            manager.removeColony(id);
        }
    }
}

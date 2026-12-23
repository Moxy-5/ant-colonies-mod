package com.antcolonies.savanna.gametest;

import java.util.UUID;

import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.SavannaSpecies;
import com.antcolonies.savanna.colony.FoodCycle;
import com.antcolonies.savanna.colony.Phase7Trial;
import com.antcolonies.savanna.colony.SavannaParts;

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
public final class Phase7ScopeTests {
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void phase7SavedMarkerMatchesSiteAndOwner(GameTestHelper h) {
        var level = h.getLevel();
        var home = h.absolutePos(new BlockPos(32, 12, 32));
        var manager = ColonyManager.get(level);
        var id = UUID.randomUUID();
        var trial = manager.createTrial(SavannaSpecies.MACROTERMES, id, UUID.randomUUID(), home, SavannaParts.TERMITE_TRIAL);
        try {
            var legacy = new Colony(UUID.randomUUID(), SavannaSpecies.MACROTERMES, UUID.randomUUID(), home);
            h.assertTrue(!Phase7Trial.active(Colony.load(legacy.save())), "legacy colony gained defense");
            FoodCycle.enableProcessing(trial);
            h.assertTrue(!Phase7Trial.active(Colony.load(trial.save())), "older food experiment gained defense");
            Phase7Trial.enable(trial, Phase7Trial.Layout.TWO_ROUTE);
            h.assertTrue(Phase7Trial.layout(Colony.load(trial.save())) == Phase7Trial.Layout.TWO_ROUTE, "marker was lost");
            for (int variant = 0; variant < 9; ++variant) {
                var bad = trial.save();
                var marker = bad.getCompound("phase7Defense");
                switch (variant) {
                    case 0 -> marker.putInt("format", 19);
                    case 1 -> marker.putUUID("owner", UUID.randomUUID());
                    case 2 -> marker.putLong("site", home.east().asLong());
                    case 3 -> marker.putString("layout", "foreign-scene");
                    case 4 -> bad.putString("phase7Defense", "not a marker");
                    case 5 -> bad.remove("foodCycleTrial");
                    case 6 -> bad.remove(Colony.VERSION_KEY);
                    case 7 -> {
                        bad.remove(Colony.VERSION_KEY);
                        bad.putString("phase7Defense", "not a marker");
                    }
                    case 8 -> {
                        bad.remove(Colony.VERSION_KEY);
                        bad.remove("foodCycleTrial");
                        bad.putString("species", com.antcolonies.savanna.entity.MatabeleEntity.SPECIES.toString());
                    }
                }
                var worldRecord = new CompoundTag();
                var colonies = new ListTag();
                colonies.add(bad.copy());
                worldRecord.put("colonies", colonies);
                var held = ColonyManager.loadForTests(worldRecord);
                h.assertTrue(held.inactiveVersion(id) && held.getColony(id) == null
                        && held.save(new CompoundTag(), level.registryAccess())
                           .getList("colonies", Tag.TAG_COMPOUND).getCompound(0).equals(bad),
                        "invalid record activated or changed: " + variant);
            }
            h.succeed();
        } finally {
            manager.removeColony(id);
        }
    }
}

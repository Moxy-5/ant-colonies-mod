package com.antcolonies.savanna.gametest;

import java.util.List;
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

/** Mixed manager round trip; not a claim of fresh-process or graphical play. */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public final class Phase7MixedScopeTests {
    @GameTest(template="arena", timeoutTicks=120, skyAccess=true)
    public static void phase7MixedLegacyAndTrialsStaySeparate(GameTestHelper h) {
        var level = h.getLevel();
        var home = h.absolutePos(new BlockPos(20, 12, 29));
        var manager = ColonyManager.get(level);
        var old = new Colony(UUID.randomUUID(), SavannaSpecies.MACROTERMES, UUID.randomUUID(), home);
        var ant = new Colony(UUID.randomUUID(), SavannaSpecies.MATABELE, UUID.randomUUID(), home.east(6));
        var p5 = trial(manager, home.east(10));
        var original = trial(manager, home.east(14));
        var cathedral = trial(manager, home.east(18));
        var defense = trial(manager, home.east(22));
        var owned = List.of(p5, original, cathedral, defense);
        try {
            for (var real : owned) FoodCycle.enable(real);
            original.nest().configurePhase6Trial(false, 42L);
            cathedral.nest().configurePhase6Trial(true, 42L);
            Phase7Trial.enable(defense, Phase7Trial.Layout.TWO_ROUTE);

            var row = defense.save().copy();
            var unknown = UUID.randomUUID();
            row.putUUID("id", unknown);
            row.getCompound(Colony.PHASE7_DEFENSE_KEY).putUUID("owner", unknown);
            row.getCompound(Colony.PHASE7_DEFENSE_KEY).putInt("format", 9901);
            row.putString("futurePayload", "keep whole compound");
            var list = new ListTag();
            var good = List.of(old, ant, p5, original, cathedral, defense);
            for (var c : good) list.add(c.save());
            list.add(row.copy());
            var saved = new CompoundTag();
            saved.put("colonies", list);
            var copy = ColonyManager.loadForTests(saved);
            var output = copy.save(new CompoundTag(), level.registryAccess()).getList("colonies", Tag.TAG_COMPOUND);
            h.assertTrue(copy.getColonies().size() == 6 && copy.inactiveVersion(unknown) && copy.unreadCount() == 1
                    && output.stream().anyMatch(row::equals), "wrong mixed live/unread identities");
            for (var c : good) {
                var again = copy.getColony(c.getId());
                h.assertTrue(again != null && again.version() == c.version()
                        && again.nest().phase6Active() == c.nest().phase6Active()
                        && again.nest().phase6Cathedral() == c.nest().phase6Cathedral()
                        && Phase7Trial.active(again) == (c == defense)
                        && FoodCycle.active(again) == FoodCycle.active(c), "mixed scene acquired or lost layout: " + c.getId());
            }
            h.succeed();
        } finally {
            for (var c : owned) manager.removeColony(c.getId());
        }
    }

    private static Colony trial(ColonyManager manager, BlockPos site) {
        return manager.createTrial(SavannaSpecies.MACROTERMES, UUID.randomUUID(), UUID.randomUUID(), site, SavannaParts.TERMITE_TRIAL);
    }
}

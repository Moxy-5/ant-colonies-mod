package com.antcolonies.savanna.gametest;

import java.util.UUID;
import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.Nest;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.SavannaSpecies;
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
public final class Phase6QuarantineTests {
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void phase6QuarantineDoesNotBecomeLegacy(GameTestHelper h) {
        var level = h.getLevel();
        var home = h.absolutePos(new BlockPos(24, 12, 24));
        var manager = ColonyManager.get(level);
        var id = UUID.randomUUID();
        var trial = manager.createTrial(SavannaSpecies.MACROTERMES, id, UUID.randomUUID(), home, SavannaParts.TERMITE_TRIAL);
        try {
            var old = trial.save();
            h.assertTrue(!Colony.load(old).nest().phase6Active(), "ordinary trial was silently upgraded");
            trial.nest().configurePhase6Trial(true, 42L);
            var known = trial.save();
            h.assertTrue(known.contains("phase6MoundSeed", Tag.TAG_LONG), "missing mound identity witness");
            var reopened = Colony.load(known);
            h.assertTrue(reopened.nest().phase6Cathedral() && reopened.nest().phase6Seed() == 42L,
                    "known trial lost shape identity");
            for (int variant = 0; variant < 7; ++variant) {
                var broken = known.copy();
                var extension = broken.getCompound(Nest.PHASE6_KEY);
                broken.putString("futureUnrelatedState", "preserve exactly");
                switch (variant) {
                    case 0 -> extension.putInt("format", 777);
                    case 1 -> extension.putInt("cathedral", 1);
                    case 2 -> broken.remove(Colony.VERSION_KEY);
                    case 3 -> broken.putString("species", SavannaSpecies.MATABELE.toString());
                    case 4 -> extension.putString("futureMoundGeometry", "preserve, do not run");
                    case 5 -> broken.remove(Nest.PHASE6_KEY);
                    case 6 -> {
                        broken.remove(Nest.PHASE6_KEY);
                        broken.remove(Colony.VERSION_KEY);
                    }
                    default -> throw new AssertionError(variant);
                }
                var world = new CompoundTag();
                var colonies = new ListTag();
                colonies.add(broken);
                world.put("colonies", colonies);
                var held = ColonyManager.loadForTests(world);
                var again = held.save(new CompoundTag(), level.registryAccess())
                        .getList("colonies", Tag.TAG_COMPOUND);
                h.assertTrue(held.getColony(id) == null && held.inactiveVersion(id)
                        && held.unreadCount() == 1 && again.size() == 1 && broken.equals(again.getCompound(0)),
                        "invalid Phase 6 record activated or changed: " + variant);
            }
            h.succeed();
        } finally {
            manager.removeColony(id);
        }
    }
}

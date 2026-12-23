package com.antcolonies.savanna.colony;

import java.util.List;
import java.util.UUID;

import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.LineageBrood.Sex;
import com.antcolonies.colony.RoyalLineage.BirthOrigin;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.SavannaSpecies;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Structural persisted codec checks using real species parts; never publishes a child to the world. */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public final class Phase8StarterCodecTests {
    private Phase8StarterCodecTests() {}

    @GameTest(template = "arena", timeoutTicks = 80, batch = "p8_starter_codec")
    public static void phase8FirstCombFutureAndOrphanReserveRawIdentity(GameTestHelper h) {
        var level = h.getLevel();
        var pos = h.absolutePos(new BlockPos(2, 1, 2));
        long now = level.getGameTime();
        UUID id = UUID.randomUUID(), arena = UUID.randomUUID(), queen = UUID.randomUUID(), male = UUID.randomUUID();
        var starter = Phase8DepartureAuthority.starterToken(new Phase8DepartureAuthority.Member(arena, male, Sex.MALE));
        var birth = new BirthOrigin(arena, 1, UUID.randomUUID(), id, pos.asLong(), arena, UUID.randomUUID(), arena,
                male, queen, UUID.randomUUID(), starter, pos.north().asLong(), 1, now, now, now, now);
        var staged = ColonyManager.get(level).stageSealedDaughter(
                SavannaSpecies.MACROTERMES, id, queen, pos, SavannaParts.TERMITE_TRIAL);
        h.assertTrue(staged != null, "No detached saved daughter for decoder");
        FoodCycle.enableProcessing(staged);
        staged.initializeSealedDaughter(birth);
        var known = staged.save();
        known.getCompound("foodCycleTrial").put(Colony.LINEAGE_FIRST_COMB_KEY, Phase8StarterGarden.dormant(birth).save());
        var supported = ColonyManager.loadForTests(table(known), now);
        h.assertTrue(supported.getColony(id) != null && !supported.inactiveVersion(id)
                && records(supported, h).contains(known), "The exact existing daughter companion did not round-trip");

        var future = known.copy();
        future.getCompound("foodCycleTrial").putString("firstCombFuture", "future typed record, do not erase");
        var futureOnly = future.copy();
        futureOnly.getCompound("foodCycleTrial").remove(Colony.LINEAGE_FIRST_COMB_KEY);
        var old = ordinary(id, pos.east());
        var unrelated = ordinary(UUID.randomUUID(), pos.west());
        var userData = new CompoundTag();
        userData.putString("firstCombFuture", "outside the food-cycle namespace");
        unrelated.put("userNotes", userData);
        var orphanKnown = old.copy();
        var orphanFuture = old.copy();
        var childCompanion = known.getCompound("foodCycleTrial").copy();
        childCompanion.remove("lineageDevelopment"); // classify solely from firstComb, not another protected key
        orphanKnown.put("foodCycleTrial", childCompanion);
        var extension = childCompanion.copy();
        extension.remove(Colony.LINEAGE_FIRST_COMB_KEY);
        extension.putInt("firstCombFuture", 28);
        orphanFuture.put("foodCycleTrial", extension);
        for (var bad : List.of(future, futureOnly, orphanKnown, orphanFuture)) {
            var one = ColonyManager.loadForTests(table(bad), now);
            h.assertTrue(one.getColony(id) == null && one.inactiveVersion(id) && records(one, h).contains(bad),
                    "Unknown/incompatible garden became live or lost data");
            for (boolean newFirst : new boolean[] {false, true}) {
                var loaded = ColonyManager.loadForTests(newFirst ? table(bad, old, unrelated) : table(old, bad, unrelated), now);
                var written = records(loaded, h);
                h.assertTrue(loaded.unreadCount() == 2 && loaded.getColony(id) == null && loaded.inactiveVersion(id)
                        && written.contains(old) && written.contains(bad),
                        "A duplicate ordering bypassed the reserved first-comb identity or rewrote bytes");
                h.assertTrue(loaded.getColony(unrelated.getUUID("id")) != null,
                        "An incidental namespaced legacy note was mistaken for a first-comb record");
            }
        }
        h.succeed();
    }

    private static CompoundTag ordinary(UUID id, BlockPos pos) {
        return new Colony(id, SavannaSpecies.MACROTERMES, UUID.randomUUID(), pos).save();
    }

    private static CompoundTag table(CompoundTag... rows) {
        var table = new CompoundTag();
        var list = new ListTag();
        for (var row : rows) list.add(row.copy());
        table.put("colonies", list);
        return table;
    }

    private static ListTag records(ColonyManager manager, GameTestHelper h) {
        return manager.save(new CompoundTag(), h.getLevel().registryAccess()).getList("colonies", Tag.TAG_COMPOUND);
    }
}

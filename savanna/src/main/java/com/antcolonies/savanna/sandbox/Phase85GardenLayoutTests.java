package com.antcolonies.savanna.sandbox;

import java.util.UUID;

import com.antcolonies.colony.Colony;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.FungusCombBlock;
import com.antcolonies.savanna.colony.FoodCycle;
import com.antcolonies.savanna.colony.SavannaParts;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Run separately in a fresh shard. A visible tip, a reachable tip and a harvested tip are different claims. */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public final class Phase85GardenLayoutTests {
    private Phase85GardenLayoutTests() {}

    @GameTest(template = "arena", batch = "p85_room_layout", timeoutTicks = 200, skyAccess = true)
    public static void phase85StarterBedsStayInsideGarden(GameTestHelper h) {
        var level = h.getLevel();
        var session = TermiteSandboxSession.get(level);
        var origin = h.absolutePos(new BlockPos(32, 30, 24));
        for (var kind : java.util.List.of(TermiteSandboxSession.Kind.LINEAGE, TermiteSandboxSession.Kind.LINEAGE_FLIGHT_PAIR)) {
            session.startLineage(level, origin, kind);
            var saved = session.save(new CompoundTag(), level.registryAccess());
            if (kind.flight()) {
                var text = session.status(level);
                h.assertTrue(text.contains("Private t+0 (normal rules)")
                        && text.contains("First: workers 12/150, guards minor/major 1/1, brood meals 0")
                        && text.contains("Second: workers 12/150, guards minor/major 1/1, brood meals 0")
                        && text.endsWith("/termites trial lookout parent")
                        && saved.equals(session.save(new CompoundTag(), level.registryAccess())),
                        "Missing passive growth summary: " + text);
            }
            var rows = saved.getList("households", Tag.TAG_COMPOUND);
            h.assertTrue(rows.size() == (kind.twoParents() ? 2 : 1), "Missing authored household");
            for (int i = 0; i < rows.size(); i++) {
                var parent = session.lineageColony(level, i == 1);
                guardScope(h, parent, kind.flight() ? session.scene().colonyId() : null);
                var chamber = parent.nest().getGardens(level).getFirst();
                var beds = parent.part(SavannaParts.FUNGUS_GARDEN).orElseThrow();
                var combs = beds.getCombs(level);
                var floor = parent.nest().phase6ReachableFloor(level);
                var row = rows.getCompound(i);
                var layout = Phase8Household.load(row, parent.getCenter());
                h.assertTrue(layout != null && row.getInt("gardenLayout") == 2
                        && !layout.preparedBed(chamber.cells().getFirst()) && level.isEmptyBlock(chamber.cells().getFirst())
                        && combs.stream().distinct().count() == 3 && combs.contains(chamber.center())
                        && combs.stream().allMatch(pos -> chamber.room().contains(pos) && floor.contains(pos)
                                && layout.preparedBed(pos) && level.getBlockState(pos).getValue(FungusCombBlock.NODULES) == 2)
                        && beds.available(level) == 6 && beds.harvestTips() == 0 && beds.harvestLayers() == 0,
                        "Expected three reachable, unmarked room beds and a clear doorway");
                var invalid = row.copy();
                invalid.remove("gardenLayout");
                h.assertTrue(Phase8Household.load(invalid, parent.getCenter()) == null, "Room beds accepted as R4 layout");
                invalid.putByte("gardenLayout", (byte) 2);
                h.assertTrue(Phase8Household.load(invalid, parent.getCenter()) == null, "Wrong layout type accepted");
                invalid.putInt("gardenLayout", 3);
                h.assertTrue(Phase8Household.load(invalid, parent.getCenter()) == null, "Unknown future layout accepted");
            }
            session.clearForReset(level);
        }
        h.succeed();
    }

    private static void guardScope(GameTestHelper h, Colony parent, @org.jetbrains.annotations.Nullable UUID arena) {
        var raw = parent.save();
        var cycle = raw.getCompound("foodCycleTrial");
        h.assertTrue(cycle.contains("phase8GuardDemand") == (arena != null), "Wrong household enrolled");
        if (arena == null) return;
        var saved = Colony.load(raw.copy());
        var wrong = new UUID(arena.getMostSignificantBits() ^ 1, arena.getLeastSignificantBits());
        h.assertTrue(FoodCycle.guardScopeMatches(saved, arena) && !FoodCycle.guardScopeMatches(saved, wrong)
                && !FoodCycle.guardScopeMatches(saved, null), "New parent accepted a foreign arena");
        var marker = cycle.getCompound("phase8GuardDemand");
        marker.putUUID("arena", new UUID(arena.getMostSignificantBits(), arena.getLeastSignificantBits() ^ 1));
        boolean refused = false;
        try { Colony.load(raw.copy()); }
        catch (IllegalArgumentException expected) { refused = true; }
        h.assertTrue(refused, "Pre-ledger guard from another save was accepted");
        cycle.remove("phase8GuardDemand");
        var old = Colony.load(raw.copy());
        h.assertTrue(!old.save().getCompound("foodCycleTrial").contains("phase8GuardDemand"),
                "Reading an unmarked household enrolled it");
    }
}

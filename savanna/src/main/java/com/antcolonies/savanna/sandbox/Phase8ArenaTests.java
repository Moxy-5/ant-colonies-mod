package com.antcolonies.savanna.sandbox;

import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.LandReady;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.sandbox.TermiteSandboxSession.Kind;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Actual block and entity refusals with inert layout; no live biology is being asserted. */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public final class Phase8ArenaTests {
    @GameTest(template = "arena", batch = "p8_arena_ownership", timeoutTicks = 200, skyAccess = true)
    public static void phase8InertArenaRefusesForeignChanges(GameTestHelper h) {
        var level = h.getLevel();
        var session = TermiteSandboxSession.get(level);
        var origin = h.absolutePos(new BlockPos(32, 30, 24));
        var marker = origin.north(8);
        var outside = Phase8Arena.max(origin).east();
        var foreign = Blocks.EMERALD_BLOCK.defaultBlockState();
        var air = Blocks.AIR.defaultBlockState();
        var visitor = EntityType.PIG.create(level);
        if (visitor == null) throw new AssertionError("Could not create visitor.");
        try {
            h.assertTrue(session.scene() == null, "Fixture requires a separate empty test world");
            level.setBlock(marker, foreign, 3);
            refused(h, () -> session.build(level, origin, Kind.LINEAGE_PAIR), "occupied creation should refuse");
            h.assertTrue(session.scene() == null && level.getBlockState(marker) == foreign, "Occupied creation wrote blocks");
            level.setBlock(marker, air, 3);

            LandReady.pretendNotReadyForTests(origin, 0, true);
            try {
                refused(h, () -> session.build(level, origin, Kind.LINEAGE_PAIR), "unready chunk should refuse");
                h.assertTrue(session.scene() == null && level.isEmptyBlock(Phase8Arena.observation(origin).below()),
                        "Unready creation changed block or session");
            } finally {
                LandReady.pretendNotReadyForTests(origin, 0, false);
            }
            var before = ColonyManager.get(level).getColonies().size();
            var scene = session.build(level, origin, Kind.LINEAGE_PAIR);
            var ids = session.lineageParents();
            var saved = session.save(new CompoundTag(), level.registryAccess());
            var restored = TermiteSandboxSession.load(saved, level.registryAccess());
            h.assertTrue(scene.equals(restored.scene()) && ids.size() == 2 && !ids.getFirst().equals(ids.getLast())
                    && ids.equals(restored.lineageParents()) && restored.owns(ids.getLast()), "Lost second parent on reload");
            h.assertTrue(ColonyManager.get(level).getColonies().size() == before && session.status(level).contains("prepared")
                    && saved.equals(session.save(new CompoundTag(), level.registryAccess())), "Observation activated gameplay");

            visitor.setPos(marker.getX() + .5, marker.getY(), marker.getZ() + .5);
            h.assertTrue(level.addFreshEntity(visitor), "Could not add foreign visitor");
            refused(h, () -> session.clearForReset(level), "visitor reset should refuse");
            h.assertTrue(visitor.isAlive() && session.scene() == scene, "Refused reset removed a visitor or scene");
            visitor.discard();
            var builtBlock = Phase8Arena.observation(origin).below();
            level.setBlock(builtBlock, foreign, 3);
            refused(h, () -> session.clearForReset(level), "replacement should refuse reset");
            h.assertTrue(level.getBlockState(builtBlock) == foreign && session.scene() == scene, "Reset erased a replacement");
            level.setBlock(builtBlock, Phase8Arena.preparedState(origin, builtBlock, true), 3);
            level.setBlock(marker, foreign, 3);
            refused(h, () -> session.clearForReset(level), "foreign build in empty site should refuse reset");
            level.setBlock(marker, air, 3);
            level.setBlock(outside, foreign, 3);
            session.clearForReset(level);
            h.assertTrue(session.scene() == null && ids.stream().allMatch(session::isRetired) && level.isEmptyBlock(builtBlock)
                    && level.getBlockState(outside) == foreign, "Reset failed to retire just its IDs and clear just its arena");
            h.succeed();
        } finally {
            visitor.discard();
            level.setBlock(marker, air, 3);
            level.setBlock(outside, air, 3);
        }
    }

    private static void refused(GameTestHelper h, Runnable attempt, String why) {
        boolean rejected = false;
        try { attempt.run(); } catch (IllegalStateException expected) { rejected = true; }
        h.assertTrue(rejected, why);
    }
}

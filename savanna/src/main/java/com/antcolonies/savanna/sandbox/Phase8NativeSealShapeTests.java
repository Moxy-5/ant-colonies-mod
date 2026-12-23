package com.antcolonies.savanna.sandbox;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.TermiteMoundBlock;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Controlled grounded pair; real native male seal and daughter. No worker dig or free flight claimed. */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public final class Phase8NativeSealShapeTests {
    private Phase8NativeSealShapeTests() {}

    @GameTest(template = "arena", batch = "p8_seal_shape", skyAccess = true, timeoutTicks = 27000)
    public static void phase8KingSealSurvivesNeighborUpdate(GameTestHelper h) {
        Phase8LiveBindingFixture.startWithPublished(h, proof -> {
            var level = h.getLevel();
            var mouth = proof.seal().center();
            var before = level.getBlockState(mouth);
            var profile = proof.child().profile().nest();
            h.assertTrue(profile.isPlug(before) && level.isEmptyBlock(mouth.below()) && level.isEmptyBlock(mouth.above()),
                    "Need an actual native seal over an empty shaft");
            // Touch the air above it, never the seal itself. A neighbor change must not open the shaft.
            h.assertTrue(level.setBlockAndUpdate(mouth.above(), Blocks.STONE.defaultBlockState())
                    && level.setBlockAndUpdate(mouth.above(), Blocks.AIR.defaultBlockState()), "Neighbor control failed");
            var after = level.getBlockState(mouth);
            SavannaMod.LOGGER.info("[p8-seal-shape] controlled daughter={} mouth={} before={} after={} nativePlug={}",
                    proof.child().getId(), mouth, before, after, profile.isPlug(after));
            h.assertTrue(before == after && profile.isPlug(after) && TermiteMoundBlock.isFinished(after)
                    && after.getValue(TermiteMoundBlock.AGE) == TermiteMoundBlock.OLDEST
                    && after.canSurvive(level, mouth) && proof.child().lineageBirthAllowed(level),
                    "Native shaft seal fell before any worker, lost its identity, or cannot be recognized for reopening");
            h.succeed();
            return null;
        });
    }
}

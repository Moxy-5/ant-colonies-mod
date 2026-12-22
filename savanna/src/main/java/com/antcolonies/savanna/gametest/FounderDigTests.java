package com.antcolonies.savanna.gametest;

import java.util.UUID;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.gametest.TestClock;
import com.antcolonies.gametest.TestIsolation;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.sandbox.TermiteFoundingScene;
import com.antcolonies.savanna.entity.TermiteKingEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import com.antcolonies.entity.AbstractAntEntity;

@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class FounderDigTests {
    @GameTest(template = "arena", timeoutTicks = 1800, skyAccess = true)
    public static void trialFirstDig(GameTestHelper h) {
        descent(h, 0);
    }

    @GameTest(template = "arena", timeoutTicks = 1800, skyAccess = true)
    public static void trialFirstDigDay(GameTestHelper h) {
        descent(h, 12);
    }

    private static void descent(GameTestHelper h, int hour) {
        var level = h.getLevel();
        TestClock.still(h, hour);
        var origin = h.absolutePos(new BlockPos(32, 12, 32));
        var id = TermiteFoundingScene.start(level, origin, UUID.randomUUID());
        var c = ColonyManager.get(level).getColony(id);
        var queen = c.getQueen(level);
        var king = TestIsolation.insectsOf(level, c, TermiteKingEntity.class).iterator().next();
        var room = c.nest().getPlannedChambers(level).getFirst();
        h.onEachTick(new Runnable() {
            boolean queenWall, kingWall;
            int together;
            long q = -1, k = -1, first = -1;
            public void run() {
                long t = h.getTick();
                if (queen.isClimbing() && queen.getY() < origin.getY() - .15 && queen.getY() > origin.getY() - .95)
                    queenWall = queen.getNavigator().getSurface() == net.minecraft.core.Direction.WEST;
                if (king.isClimbing() && king.getY() < origin.getY() - .15 && king.getY() > origin.getY() - .95)
                    kingWall = king.getNavigator().getSurface() == net.minecraft.core.Direction.EAST;
                if (queen.isClimbing() && king.isClimbing() && queen.getNavigator().getSurface() != king.getNavigator().getSurface())
                    together++;
                if (q < 0 && queen.getActivity() == AbstractAntEntity.ACTIVITY_DIG) q = t;
                if (k < 0 && king.getActivity() == AbstractAntEntity.ACTIVITY_DIG) k = t;
                if (first < 0 && level.isEmptyBlock(origin.below())) first = t;
                if (first < 0) for (var founder : java.util.List.of(queen, king)) {
                    if (founder.getActivity() != AbstractAntEntity.ACTIVITY_DIG) continue;
                    var offset = founder.position().subtract(net.minecraft.world.phys.Vec3.atBottomCenterOf(origin));
                    h.assertTrue(offset.horizontalDistanceSqr() <= .58 * .58, "Dug beyond surface reach " + offset);
                }
                if (q >= 0 && k >= 0 && first >= 0 && room.cells().stream().anyMatch(level::isEmptyBlock)) {
                    System.out.println("Founder dig ticks queen=" + q + " king=" + k + " open=" + first + " room=" + t);
                    h.assertTrue(queen.isAlive() && king.isAlive(), "Lost a founder during excavation");
                    h.assertTrue(Math.min(k, q) < first, "Block opened before either founder dug");
                    h.assertTrue(queenWall && kingWall && together > 0, "Expected both walls in the first descent, queen="
                            + queenWall + " king=" + kingWall + " shared ticks=" + together);
                    System.out.println("Opposite walls for " + together + " ticks");
                    h.succeed();
                }
            }
        });
    }
}

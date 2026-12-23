package com.antcolonies.savanna.gametest;

import com.antcolonies.command.TunnelBank;
import com.antcolonies.cubes.CutSoils;
import com.antcolonies.cubes.Spots;
import com.antcolonies.entity.AbstractAntEntity;
import com.antcolonies.gametest.TestAnts;
import com.antcolonies.nav.TunnelWalk;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.registry.SavannaEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Small insects in the tunnels dug by cubes, half a block wide (docs/plans/half-tunnels-walking.md). */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class SmallTunnelTests {
    private static final BlockPos FRONT = new BlockPos(4, 0, 8);

    private static AbstractAntEntity walker(GameTestHelper helper) {
        return TestAnts.lone(helper, SavannaEntities.MATABELE_MINOR.get(), FRONT.getX(), FRONT.getY(), FRONT.getZ());
    }

    /** What a walk through a tunnel looked like, tick by tick. */
    private static final class Watch {
        int inside, climbed, stood;
        double far, most;
        Vec3 last;
        TunnelWalk.Pose held;

        Watch(GameTestHelper helper, AbstractAntEntity ant, Vec3 origin) {
            helper.onEachTick(() -> {
                if (ant.isRemoved()) {
                    return;
                }
                Vec3 at = ant.position();
                TunnelWalk.Pose pose = ant.getNavigator().getTunnelPose();
                Vec3 middle = at.add(0, ant.getBbHeight() / 2, 0);
                String where = " at " + at.subtract(origin) + ", tick " + helper.getTick() + ", held " + pose + ", in " + ant.getNavigator().getFoothold();
                if (ant.getNavigator().isInChannel()) {
                    inside++;
                    helper.assertTrue(!Spots.isSoil(CutSoils.ground(helper.getLevel()), Mth.floor(middle.x * 4), Mth.floor(middle.y * 4), Mth.floor(middle.z * 4)),
                            "her middle is in the soil" + where);
                    if (last != null && Math.abs(at.y - last.y) > 0.5 * at.distanceTo(last) && at.distanceTo(last) > 0.005) {
                        climbed++;
                    }
                    if (last != null) {
                        far += at.distanceTo(last);
                        most = Math.max(most, at.distanceTo(last));
                        stood = at.distanceTo(last) < 0.001 ? stood + 1 : stood;
                        helper.assertTrue(at.distanceTo(last) < 0.09, "she jumped " + at.distanceTo(last) + where);
                    }
                }
                if (pose != null && held != null) {
                    helper.assertTrue(pose.up().angle(held.up()) < 0.45 && pose.forward().angle(held.forward()) < 0.45,
                            "her body snapped round from " + held + where);
                }
                held = pose;
                last = at;
            });
        }

        String said() {
            return String.format("%d ticks inside, %.2f blocks, %.1f px a second, at most %.3f a tick, stood %d ticks", inside, far, far * 16 * 20 / Math.max(1, inside), most, stood);
        }
    }

    private static boolean isThere(AbstractAntEntity ant, BlockPos goal) {
        return ant.getNavigator().isDone() && !ant.getNavigator().hasFailed() && ant.blockPosition().equals(goal);
    }

    /** In by a door, along, round a bend and out of the side again, and all the way back: at the game's pace, never in the soil, never snapping round. */
    @GameTest(template = "arena", timeoutTicks = 3000, skyAccess = true)
    public static void aSmallInsectWalksThroughASmallTunnelAndBack(GameTestHelper helper) {
        TunnelBank bank = TunnelBank.bend(helper.getLevel(), helper.absolutePos(FRONT), Direction.EAST);
        thereAndBack(helper, bank, 60);
    }

    private static void thereAndBack(GameTestHelper helper, TunnelBank bank, int least) {
        AbstractAntEntity ant = walker(helper);
        Watch watch = new Watch(helper, ant, Vec3.atLowerCornerOf(helper.absolutePos(BlockPos.ZERO)));
        BlockPos start = helper.absolutePos(FRONT);
        // (Only the way through the bank will do: over it is shorter to plan, so the tunnel's middle is on the way.)
        BlockPos inside = bank.at(4, 0, 0);
        int[] leg = {0};
        BlockPos[] stops = {inside, bank.end(), inside, start};
        helper.runAfterDelay(10, () -> helper.assertTrue(ant.getNavigator().moveTo(stops[0], 1.0), "no way in: " + ant.getNavigator().whyNoWay()));
        helper.succeedWhen(() -> {
            helper.assertTrue(helper.getTick() > 15, "not begun");
            boolean arrived = ant.getNavigator().isDone() && !ant.getNavigator().hasFailed() && (leg[0] % 2 == 0 ? ant.getNavigator().isInChannel() : isThere(ant, stops[leg[0]]));
            if (arrived && ++leg[0] < stops.length) {
                System.out.println("[small tunnel] leg " + leg[0] + " done, tick " + helper.getTick() + ": " + watch.said());
                helper.assertTrue(ant.getNavigator().moveTo(stops[leg[0]], 1.0), "no way on: " + ant.getNavigator().whyNoWay());
            }
            helper.assertTrue(leg[0] >= stops.length, "on leg " + leg[0] + " at " + ant.position() + ", " + ant.getNavigator().getFoothold() + ", failed "
                    + ant.getNavigator().hasFailed() + ", replans " + ant.getNavigator().getReplans());
            System.out.println("[small tunnel] box " + ant.getBbWidth() + " by " + ant.getBbHeight() + ", " + watch.said());
            helper.assertTrue(watch.inside > least, "she was not in the tunnel: " + watch.said());
        });
    }

    /** The same with a slope and a shaft, and a door high in the bank's face: up, out, down the wall, and back in and down. */
    @GameTest(template = "arena", timeoutTicks = 6000, skyAccess = true)
    public static void aSmallInsectWalksUpASlopeAndAShaftAndBackDown(GameTestHelper helper) {
        TunnelBank bank = TunnelBank.everything(helper.getLevel(), helper.absolutePos(FRONT), Direction.EAST);
        thereAndBack(helper, bank, 200);
    }
}

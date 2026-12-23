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
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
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
                        helper.assertTrue(at.distanceTo(last) < 0.06, "she jumped " + at.distanceTo(last) + where);
                    }
                }
                if (pose != null && held != null) {
                    helper.assertTrue(pose.up().angle(held.up()) < 0.25 && pose.forward().angle(held.forward()) < 0.25,
                            "her body snapped round from " + held + where);
                }
                if (pose == null && held != null) {
                    net.minecraft.core.Direction out = ant.getNavigator().getSurface().getOpposite();
                    helper.assertTrue(held.up().angle(new org.joml.Vector3d(out.getStepX(), out.getStepY(), out.getStepZ())) < 0.35,
                            "she came out lying wrong on the surface " + out.getOpposite() + ", held " + held + where);
                }
                held = pose;
                last = at;
            });
        }

        String said() {
            return String.format("%d ticks inside, %d climbing, %.2f blocks, %.1f px a second, at most %.3f a tick, stood %d ticks", inside, climbed, far, far * 16 * 20 / Math.max(1, inside), most, stood);
        }
    }

    private static boolean isThere(AbstractAntEntity ant, BlockPos goal) {
        return ant.getNavigator().isDone() && !ant.getNavigator().hasFailed() && ant.blockPosition().equals(goal);
    }

    /** In by a door, along, round a bend and out of the side again, and all the way back: at the game's pace, never in the soil, never snapping round. */
    @GameTest(template = "arena", timeoutTicks = 3000, skyAccess = true)
    public static void aSmallInsectWalksThroughASmallTunnelAndBack(GameTestHelper helper) {
        TunnelBank bank = TunnelBank.bend(helper.getLevel(), helper.absolutePos(FRONT), Direction.EAST);
        thereAndBack(helper, walker(helper), bank, bank.at(4, 2, 0), 0);
    }

    /** Only into the door's own block, looking in, and out by the same door: her line begins on the spot she stands on, straight back. */
    @GameTest(template = "arena", timeoutTicks = 1200, skyAccess = true)
    public static void anInsectInADoorwayGoesOutBackwards(GameTestHelper helper) {
        TunnelBank bank = TunnelBank.bend(helper.getLevel(), helper.absolutePos(FRONT), Direction.EAST);
        AbstractAntEntity ant = walker(helper);
        new Watch(helper, ant, Vec3.atLowerCornerOf(helper.absolutePos(BlockPos.ZERO)));
        boolean[] was = {false};
        helper.runAfterDelay(10, () -> helper.assertTrue(ant.getNavigator().moveTo(bank.at(2, 0, 0), 1.0, TunnelBank.THROUGH), "no way in"));
        helper.succeedWhen(() -> {
            helper.assertTrue(helper.getTick() > 15, "not begun");
            if (!was[0] && ant.getNavigator().isDone() && ant.getNavigator().isInChannel()) {
                was[0] = true;
                helper.assertTrue(ant.getNavigator().moveTo(helper.absolutePos(FRONT), 1.0, TunnelBank.THROUGH), "no way out");
            }
            helper.assertTrue(was[0] && isThere(ant, helper.absolutePos(FRONT)), "in " + was[0] + ", at " + ant.position() + " " + ant.getNavigator().getFoothold());
        });
    }

    private static void thereAndBack(GameTestHelper helper, AbstractAntEntity ant, TunnelBank bank, BlockPos inside, int leastClimb) {
        thereAndBack(helper, ant, bank, inside, leastClimb, helper.absolutePos(FRONT));
    }

    private static void thereAndBack(GameTestHelper helper, AbstractAntEntity ant, TunnelBank bank, BlockPos inside, int leastClimb, BlockPos start) {
        Watch watch = new Watch(helper, ant, Vec3.atLowerCornerOf(helper.absolutePos(BlockPos.ZERO)));
        int[] leg = {0};
        BlockPos[] stops = {inside, bank.end(), inside, start};
        helper.runAfterDelay(10, () -> helper.assertTrue(ant.getNavigator().moveTo(stops[0], 1.0, TunnelBank.THROUGH), "no way in: " + ant.getNavigator().whyNoWay()));
        helper.succeedWhen(() -> {
            helper.assertTrue(helper.getTick() > 15, "not begun");
            boolean arrived = ant.getNavigator().isDone() && !ant.getNavigator().hasFailed() && (leg[0] % 2 == 0 ? ant.getNavigator().isInChannel() : isThere(ant, stops[leg[0]]));
            if (arrived && ++leg[0] < stops.length) {
                helper.assertTrue(ant.getNavigator().moveTo(stops[leg[0]], 1.0, TunnelBank.THROUGH), "no way on: " + ant.getNavigator().whyNoWay());
            }
            helper.assertTrue(leg[0] >= stops.length, "on leg " + leg[0] + " at " + ant.position() + ", " + ant.getNavigator().getFoothold() + ", failed "
                    + ant.getNavigator().hasFailed() + ", replans " + ant.getNavigator().getReplans());
            helper.assertTrue(watch.inside > 200 && watch.climbed >= leastClimb, "she did not go all through the tunnel: climbed " + watch.climbed + " ticks, " + watch.said());
        });
    }

    /** The same with a slope and a shaft, and a door high in the bank's face: up, out, down the wall, and back in and down. */
    @GameTest(template = "arena", timeoutTicks = 6000, skyAccess = true)
    public static void aSmallInsectWalksUpASlopeAndAShaftAndBackDown(GameTestHelper helper) {
        TunnelBank bank = TunnelBank.everything(helper.getLevel(), helper.absolutePos(FRONT), Direction.EAST);
        thereAndBack(helper, walker(helper), bank, bank.at(8, 2, 2), 100);
    }

    /** The smallest body there will be, about half a pixel high: nothing in the walk may round it away. */
    @GameTest(template = "arena", timeoutTicks = 6000, skyAccess = true)
    public static void aTinyInsectWalksThroughASmallTunnelToo(GameTestHelper helper) {
        // (Laid toward the west: the high door is in a west face, and every door a mirror of the other tests'.)
        BlockPos front = new BlockPos(24, 0, 8);
        TunnelBank bank = TunnelBank.everything(helper.getLevel(), helper.absolutePos(front), Direction.WEST);
        AbstractAntEntity ant = TestAnts.lone(helper, SavannaEntities.MATABELE_MINOR.get(), front.getX(), front.getY(), front.getZ());
        helper.runAfterDelay(8, () -> {                             // (it takes its own size on its first tick)
            ant.getAttribute(Attributes.SCALE).setBaseValue(ant.getAttributeBaseValue(Attributes.SCALE) * 0.4);
            ant.refreshDimensions();
        });
        helper.runAfterDelay(12, () -> helper.assertTrue(ant.getBbHeight() < 0.055, "it is not tiny: " + ant.getBbHeight()));
        thereAndBack(helper, ant, bank, bank.at(8, 2, 2), 100, helper.absolutePos(front));
    }

    /** Saved and loaded half way up a shaft it is still there, held as it was, and goes on from there. */
    @GameTest(template = "arena", timeoutTicks = 3000, skyAccess = true)
    public static void anInsectInAShaftIsStillThereAfterAReload(GameTestHelper helper) {
        TunnelBank bank = TunnelBank.everything(helper.getLevel(), helper.absolutePos(FRONT), Direction.EAST);
        AbstractAntEntity ant = walker(helper);
        AbstractAntEntity[] copy = {null};
        Vec3[] saved = {null};
        TunnelWalk.Pose[] held = {null};
        long[] loadedAt = {0};
        helper.runAfterDelay(10, () -> helper.assertTrue(ant.getNavigator().moveTo(bank.end(), 1.0, TunnelBank.THROUGH), "no way through"));
        helper.onEachTick(() -> {
            if (copy[0] == null && ant.getY() > bank.at(0, 0, 2).getY() + 0.3) {
                saved[0] = ant.position();
                held[0] = ant.getNavigator().getTunnelPose();
                copy[0] = reloaded(helper, ant);
                loadedAt[0] = helper.getTick();
            } else if (copy[0] != null && helper.getTick() == loadedAt[0] + 40) {
                helper.assertTrue(copy[0].getNavigator().isInChannel() && copy[0].position().distanceTo(saved[0]) < 0.02,
                        "it is not where it was: " + copy[0].position() + ", saved at " + saved[0]);
                helper.assertTrue(copy[0].getNavigator().getTunnelPose().up().angle(held[0].up()) < 0.05, "it is held another way: " + copy[0].getNavigator().getTunnelPose());
                helper.assertTrue(copy[0].getNavigator().moveTo(bank.end(), 1.0, TunnelBank.THROUGH), "no way on");
            }
        });
        helper.succeedWhen(() -> helper.assertTrue(copy[0] != null && helper.getTick() > loadedAt[0] + 60 && isThere(copy[0], bank.end()), "not out yet"));
    }

    /** The tunnel filled in front of it: it turns round, comes out where it went in and goes over the bank. */
    @GameTest(template = "arena", timeoutTicks = 3000, skyAccess = true)
    public static void anInsectTurnsBackWhereItsTunnelIsFilled(GameTestHelper helper) {
        TunnelBank bank = TunnelBank.everything(helper.getLevel(), helper.absolutePos(FRONT), Direction.EAST);
        AbstractAntEntity ant = walker(helper);
        Watch watch = new Watch(helper, ant, Vec3.atLowerCornerOf(helper.absolutePos(BlockPos.ZERO)));
        boolean[] filled = {false};
        helper.runAfterDelay(10, () -> helper.assertTrue(ant.getNavigator().moveTo(bank.end(), 1.0, TunnelBank.THROUGH), "no way through"));
        helper.succeedWhen(() -> {
            if (!filled[0] && ant.blockPosition().equals(bank.at(5, 2, 0))) {
                helper.getLevel().setBlockAndUpdate(bank.at(6, 2, 0), Blocks.DIRT.defaultBlockState());
                filled[0] = true;
            }
            helper.assertTrue(filled[0] && isThere(ant, bank.end()), "not there yet, filled " + filled[0] + ", at " + ant.getNavigator().getFoothold()
                    + " " + ant.position() + ", failed " + ant.getNavigator().hasFailed() + " " + ant.getNavigator().whyNoWay() + ", " + watch.said());
        });
    }

    /** Let go of in a shaft (a blow, venom): it falls to the shaft's foot, not into the soil or onto the shaft's side, and then walks on through. */
    @GameTest(template = "arena", timeoutTicks = 3000, skyAccess = true)
    public static void anInsectKnockedDownAShaftGetsUpAndWalksOn(GameTestHelper helper) {
        TunnelBank bank = TunnelBank.everything(helper.getLevel(), helper.absolutePos(FRONT), Direction.EAST);
        AbstractAntEntity ant = walker(helper);
        long[] knocked = {0};
        double[] lowest = {Double.MAX_VALUE};
        helper.runAfterDelay(10, () -> helper.assertTrue(ant.getNavigator().moveTo(bank.end(), 1.0, TunnelBank.THROUGH), "no way through"));
        helper.onEachTick(() -> {
            if (knocked[0] == 0 && ant.getY() > bank.at(0, 0, 2).getY() + 0.3) {
                knocked[0] = helper.getTick();
                ant.getNavigator().letGo();
            } else if (knocked[0] != 0 && helper.getTick() < knocked[0] + 40) {
                lowest[0] = Math.min(lowest[0], ant.getY());
            }
        });
        helper.succeedWhen(() -> helper.assertTrue(knocked[0] != 0 && isThere(ant, bank.end()) && Math.abs(lowest[0] - bank.at(0, 0, 1).getY()) < 0.3
                        && ant.getNavigator().getReplans() < 3,
                "not out yet: at " + ant.position() + ", lowest " + lowest[0] + " of floor " + bank.at(0, 0, 1).getY() + ", " + ant.getNavigator().getFoothold()
                        + ", failed " + ant.getNavigator().hasFailed() + " " + ant.getNavigator().whyNoWay() + ", replans " + ant.getNavigator().getReplans()));
    }

    private static AbstractAntEntity reloaded(GameTestHelper helper, AbstractAntEntity ant) {
        CompoundTag tag = ant.saveWithoutId(new CompoundTag());
        tag.remove("UUID");
        ant.discard();
        AbstractAntEntity loaded = (AbstractAntEntity) ant.getType().create(helper.getLevel());
        loaded.load(tag);
        loaded.removeFreeWill();
        loaded.keepOutOfColonies();
        helper.getLevel().addFreshEntity(loaded);
        return loaded;
    }

    /** A tunnel that comes up through a floor: an insect that walks over that floor goes round the hole, and one that goes in by it does. */
    @GameTest(template = "arena", timeoutTicks = 1500, skyAccess = true)
    public static void aWalkerGoesRoundAHoleInTheFloorAndInByItWhenItMeansTo(GameTestHelper helper) {
        BlockPos hole = helper.absolutePos(new BlockPos(7, 1, 8));
        for (BlockPos p : BlockPos.betweenClosed(hole.offset(-4, -1, -1), hole.offset(4, 0, 1))) {
            helper.getLevel().setBlockAndUpdate(p, Blocks.DIRT.defaultBlockState());
        }
        com.antcolonies.cubes.CubeDig.dig(helper.getLevel(), null, hole, com.antcolonies.cubes.CubeMask.box(1, 0, 1, 3, 4, 3), null, null, com.antcolonies.cubes.CubeDig.NO_VERSION);
        AbstractAntEntity ant = TestAnts.lone(helper, SavannaEntities.MATABELE_MINOR.get(), 4, 2, 8);
        BlockPos far = hole.offset(3, 1, 0), near = hole.offset(-3, 1, 0);
        Watch watch = new Watch(helper, ant, Vec3.atLowerCornerOf(helper.absolutePos(BlockPos.ZERO)));
        int[] walks = {0};
        double[] lowest = {Double.MAX_VALUE};
        BlockPos[] stops = {far, near, far, near, hole, far};
        helper.onEachTick(() -> {
            if (helper.getTick() > 10 && walks[0] < 4) {
                lowest[0] = Math.min(lowest[0], ant.getY());
            }
        });
        helper.runAfterDelay(10, () -> helper.assertTrue(ant.getNavigator().moveTo(stops[0], 1.0), "no way over"));
        helper.succeedWhen(() -> {
            helper.assertTrue(walks[0] >= 4 || lowest[0] > hole.getY() + 0.9, "it fell into the hole on walk " + walks[0]);
            boolean there = helper.getTick() > 12 && ant.getNavigator().isDone() && !ant.getNavigator().hasFailed()
                    && (walks[0] == 4 ? ant.getNavigator().isInChannel() : ant.blockPosition().equals(stops[walks[0]]));
            if (there && ++walks[0] < stops.length) {
                helper.assertTrue(ant.getNavigator().moveTo(stops[walks[0]], 1.0), "no way on walk " + walks[0]);
            }
            helper.assertTrue(walks[0] >= stops.length, "on walk " + walks[0] + " at " + ant.position() + " " + ant.getNavigator().getFoothold() + ", " + watch.said());
        });
    }
}

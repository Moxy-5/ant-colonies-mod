package com.antcolonies.savanna.gametest;

import java.util.ArrayList;
import java.util.List;

import com.antcolonies.command.TunnelBank;
import com.antcolonies.cubes.CutSoils;
import com.antcolonies.cubes.Spots;
import com.antcolonies.entity.AbstractAntEntity;
import com.antcolonies.gametest.TestAnts;
import com.antcolonies.nav.TunnelWalk;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.entity.DriverAntEntity;
import com.antcolonies.savanna.entity.DriverAntEntity.Build;
import com.antcolonies.savanna.registry.SavannaEntities;
import com.antcolonies.savanna.species.InsectSizes;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Many insects in one small tunnel at once, seen from outside: it never jams; and one too big for it is not caught by it. */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class BusyTunnelTests {
    private static final BlockPos FRONT = new BlockPos(8, 0, 16);
    private static final int ANTS = 24;
    /** How often each ant goes all through the tunnel: there and back. */
    private static final int CROSSINGS = 2;
    /** Alone, there and back takes a small ant about 2400 ticks (13 blocks of tunnel at 5.7 pixels a second, 3 of wall, the floor outside); this is five times that. */
    private static final int TIME = 12000;
    /**
     * The longest an ant may stand in the tunnel (ticks): turning round takes 50 at most, a walk given up is asked for again within
     * 20, a meeting should take under 40, and one behind may wait for two of them. A jam stands for ever.
     */
    private static final int LONGEST_STAND = 200;
    /** Farther than this (blocks: one pixel) from where it stood it has moved on. */
    private static final double MOVED = 1.0 / 16;
    /** Two oncoming ants with their middles nearer than this (blocks: one pixel) go through each other. */
    private static final double OVERLAP = 1.0 / 16;
    /** For so many ticks, all pairs together, they may. A loose first pick: with no manners at all it would be some 600. */
    private static final int MOST_OVERLAP = 200;
    /** The bank's tunnel has its slope and first bends on one side of this block (counted ahead from the start), its shaft on the other. */
    private static final int HALF_WAY = 7;

    private static final class Traveller {
        final AbstractAntEntity ant;
        /** The end it was last at (-1 the start, 1 the far end), and whether it has been half way through since. */
        int end;
        boolean halfWay;
        int crossings;
        boolean inside;
        Vec3 last, stoodAt = Vec3.ZERO;
        int stood;

        Traveller(AbstractAntEntity ant) {
            this.ant = ant;
        }

        Vec3 middle() {
            return ant.position().add(0, ant.getBbHeight() / 2, 0);
        }
    }

    /** Everybody in the bank, tick by tick. */
    private static final class Traffic {
        final GameTestHelper helper;
        final TunnelBank bank;
        final List<Traveller> all;
        int longest, overlaps, round;
        long inside;
        double far;
        String longestWho = "nobody";

        Traffic(GameTestHelper helper, TunnelBank bank, List<? extends AbstractAntEntity> ants) {
            this.helper = helper;
            this.bank = bank;
            this.all = ants.stream().map(Traveller::new).toList();
        }

        void tick() {
            for (Traveller each : all) {
                look(each);
            }
            for (int i = 0; i < all.size(); i++) {
                for (int j = i + 1; j < all.size(); j++) {
                    overlaps += throughEachOther(all.get(i), all.get(j)) ? 1 : 0;
                }
            }
        }

        private void look(Traveller each) {
            AbstractAntEntity ant = each.ant;
            helper.assertTrue(ant.isAlive(), "gone or dead: " + ant);
            Vec3 middle = each.middle();
            if (Spots.isSoil(CutSoils.ground(helper.getLevel()), Mth.floor(middle.x * 4), Mth.floor(middle.y * 4), Mth.floor(middle.z * 4))) {
                helper.fail("her middle is in the soil: " + where(each));
            }
            // (The block too: in a tick in which she plans again her legs do not say that she is in a tunnel.)
            each.inside = ant.getNavigator().isInChannel() || inCutSoil(helper, ant);
            int ahead = bank.ahead(ant.blockPosition());
            if (!each.inside) {
                each.last = null;
                each.stood = 0;
                if (ahead <= 1 || ahead >= bank.ahead(bank.end()) - 1) {
                    arrive(each, ahead <= 1 ? -1 : 1);
                }
                return;
            }
            each.halfWay |= ahead == HALF_WAY;
            inside++;
            Vec3 at = ant.position();
            if (each.last == null || at.distanceTo(each.stoodAt) > MOVED) {
                each.stoodAt = at;
                each.stood = 0;
            } else if (++each.stood > longest) {
                longest = each.stood;
                longestWho = where(each);
            }
            far += each.last == null ? 0 : at.distanceTo(each.last);
            each.last = at;
            if (each.stood > LONGEST_STAND) {
                fail("the tunnel is jammed, she stands: " + where(each));
            }
        }

        private void arrive(Traveller each, int end) {
            if (each.end == -end) {
                if (each.halfWay) {
                    each.crossings++;
                } else {
                    round++;
                }
            }
            each.end = end;
            each.halfWay = false;
        }

        private static boolean throughEachOther(Traveller a, Traveller b) {
            TunnelWalk.Pose one = a.ant.getNavigator().getTunnelPose(), other = b.ant.getNavigator().getTunnelPose();
            return a.inside && b.inside && one != null && other != null && one.forward().dot(other.forward()) < 0
                    && a.middle().distanceToSqr(b.middle()) < OVERLAP * OVERLAP;
        }

        boolean allThrough() {
            return all.stream().allMatch(each -> each.crossings >= CROSSINGS);
        }

        void fail(String why) {
            SavannaMod.LOGGER.info("{}", said());
            helper.fail(why + "; " + said());
        }

        String said() {
            return String.format("busy tunnel: %d ants, %d crossings in %d ticks (the least of one ant %d, %d times round the bank instead), mean pace %.1f px a second, "
                            + "oncoming ants through each other for %d pair-ticks, longest stand %d ticks: %s", all.size(),
                    all.stream().mapToInt(each -> each.crossings).sum(), helper.getTick(), all.stream().mapToInt(each -> each.crossings).min().orElse(0), round,
                    far * 16 * 20 / Math.max(1, inside), overlaps, longest, longestWho);
        }

        String where(Traveller each) {
            AbstractAntEntity ant = each.ant;
            BlockPos start = bank.at(0, 0, 0);
            return String.format("%s %d, %.2f blocks long, at %s from the start, tick %d, %d crossings, stood %d, %s, walk %s, failed %s, replans %d", ant.getType().toShortString(),
                    all.indexOf(each), ant.bodyLength(), ant.position().subtract(Vec3.atLowerCornerOf(start)), helper.getTick(), each.crossings, each.stood,
                    ant.getNavigator().getFoothold(), ant.getNavigator().isDone() ? "over" : "on", ant.getNavigator().hasFailed(), ant.getNavigator().getReplans());
        }
    }

    private static boolean inCutSoil(GameTestHelper helper, AbstractAntEntity ant) {
        return helper.getLevel().getBlockState(ant.blockPosition()).is(CutSoils.BLOCK.get());
    }

    /** One driver ant; {@code share} is how far her length is from her build's shortest (0) to its longest (1). */
    private static DriverAntEntity driverAnt(GameTestHelper helper, Build build, float share) {
        EntityType<DriverAntEntity> type = switch (build) {
            case SMALL -> SavannaEntities.DRIVER_ANT_SMALL.get();
            case MEDIUM -> SavannaEntities.DRIVER_ANT_MEDIUM.get();
            case SOLDIER -> SavannaEntities.DRIVER_ANT_SOLDIER.get();
        };
        DriverAntEntity ant = TestAnts.lone(helper, type, FRONT.getX(), FRONT.getY(), FRONT.getZ());
        ant.setLengthMm(Mth.lerp(share, build.shortest, build.longest));
        return ant;
    }

    /** Four soldiers, eight medium and twelve small ones, half from each end, to and fro through bends, a slope and a shaft: all get through, there and back. */
    @GameTest(template = "arena", timeoutTicks = TIME, skyAccess = true)
    public static void aBusySmallTunnelNeverJams(GameTestHelper helper) {
        TunnelBank bank = TunnelBank.everything(helper.getLevel(), helper.absolutePos(FRONT), Direction.EAST);
        List<DriverAntEntity> ants = new ArrayList<>();
        for (int i = 0; i < ANTS; i++) {
            // Two of a kind each time, one for each end. The first two are the longest soldiers: they meet half way.
            int pair = i / 2;
            Build build = pair % 6 == 0 ? Build.SOLDIER : pair % 3 == 1 ? Build.MEDIUM : Build.SMALL;
            ants.add(driverAnt(helper, build, pair == 0 ? 1.0F : pair / (ANTS / 2.0F)));
        }
        helper.assertTrue(bank.sendAll(ants) == ANTS, "no room for them all to stand");
        Traffic traffic = new Traffic(helper, bank, ants);
        helper.onEachTick(() -> {
            traffic.tick();
            if (traffic.allThrough()) {
                SavannaMod.LOGGER.info("{}", traffic.said());
                helper.assertTrue(traffic.overlaps <= MOST_OVERLAP, "they walk through each other: " + traffic.said());
                helper.succeed();
            } else if (helper.getTick() >= TIME - 5) {
                StringBuilder late = new StringBuilder("not all through in time:");
                traffic.all.stream().filter(each -> each.crossings < CROSSINGS).forEach(each -> late.append(" [").append(traffic.where(each)).append(']'));
                traffic.fail(late.toString());
            }
        });
    }

    /** The queen, too big for a small tunnel, gets no way to a place inside it, and then goes to the bank's other end round or over it. */
    @GameTest(template = "arena", timeoutTicks = 5000, skyAccess = true)
    public static void theDriverAntQueenIsNotCaughtByASmallTunnel(GameTestHelper helper) {
        TunnelBank bank = TunnelBank.everything(helper.getLevel(), helper.absolutePos(FRONT), Direction.EAST);
        var queen = TestAnts.lone(helper, SavannaEntities.DRIVER_ANT_QUEEN.get(), FRONT.getX(), FRONT.getY(), FRONT.getZ());
        queen.setLengthMm(InsectSizes.DRIVER_ANT_QUEEN.realMm());
        BlockPos[] inside = {bank.at(2, 0, 0), bank.at(7, 2, 1), bank.at(8, 2, 2)};
        int[] refused = {0};
        boolean[] asked = {false};
        helper.onEachTick(() -> {
            var legs = queen.getNavigator();
            helper.assertTrue(!legs.isInChannel() && legs.getTunnelPose() == null && !inCutSoil(helper, queen), "she is in the tunnel, at " + queen.position());
            if (helper.getTick() < 10) {
                return;
            }
            if (refused[0] < inside.length) {
                if (!asked[0]) {
                    asked[0] = true;
                    if (legs.moveTo(inside[refused[0]], 1.0)) {
                        return;                             // (a way, she thinks: then the walk has to fail)
                    }
                } else if (!legs.isDone()) {
                    return;
                }
                helper.assertTrue(legs.hasFailed(), "her walk to " + inside[refused[0]] + " in the tunnel did not fail, she is at " + queen.position());
                asked[0] = false;
                if (++refused[0] == inside.length) {
                    helper.assertTrue(legs.moveTo(bank.end(), 1.0), "no way round the bank: " + legs.whyNoWay());
                }
            } else if (legs.isDone()) {
                helper.assertTrue(!legs.hasFailed() && queen.blockPosition().equals(bank.end()), "she did not get to the other end: at " + queen.position() + ", failed "
                        + legs.hasFailed() + " " + legs.whyNoWay());
                helper.succeed();
            } else if (helper.getTick() >= 4990) {
                helper.fail("still on her way at " + queen.position() + ", " + legs.getFoothold() + ", replans " + legs.getReplans());
            }
        });
    }
}

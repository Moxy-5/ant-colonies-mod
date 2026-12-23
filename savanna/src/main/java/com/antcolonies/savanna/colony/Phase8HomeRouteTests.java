package com.antcolonies.savanna.colony;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.antcolonies.colony.LandReady;
import com.antcolonies.entity.AbstractAntEntity;
import com.antcolonies.colony.LineageBrood.Sex;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.FungusCombBlock;
import com.antcolonies.savanna.colony.Phase8FlankTrial.Side;
import com.antcolonies.savanna.sandbox.Phase8LaunchRepairTests;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.pathfinder.PathType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Controlled locomotion test. No weather threshold, release, guard or biological outcome is staged or credited. */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public final class Phase8HomeRouteTests {
    public static boolean onDuty(AbstractAntEntity member) {
        return member.runsGoal(Phase8FlankDuty.class);
    }

    @GameTest(template = "arena", batch = "p8_home_walk", timeoutTicks = 2500, skyAccess = true)
    public static void phase8ActualCombReturnBothSides(GameTestHelper h) {
        var l = h.getLevel();
        var host = Phase8LaunchRepairTests.setup(h);
        var parent = host.parents(l).getFirst();
        var male = Phase8Development.loadedHomeAdults(l, parent).stream()
                .filter(a -> a.sex() == Sex.MALE).findFirst().orElseThrow();
        var id = male.getUUID();
        var garden = parent.part(SavannaParts.FUNGUS_GARDEN).orElseThrow();
        var bed = parent.nest().getFoodStoreCells(l).stream().filter(l::isEmptyBlock).findFirst().orElseThrow();
        for (int i = 0; i < 4; i++) {
            h.assertTrue(parent.food().depositCarried(l, bed, parent.food().harvestedPiece()), "Missing prepared layer");
        }
        garden.setAgeingSpeedForTests(100000);
        garden.grow(l);
        garden.setAgeingSpeedForTests(0);
        for (int i = 0; i < 10000 && garden.harvestTips() < 2; ++i) garden.grow(l);
        h.assertTrue(garden.hasLineageStarterSource(l, bed) && FungusCombBlock.layers(l.getBlockState(bed)) == 4,
                "No actual marked four-layer source");
        var west = Phase8FlankTrial.flank(parent.getCenter(), Side.WEST);
        var east = Phase8FlankTrial.flank(parent.getCenter(), Side.EAST);
        var stops = List.of(bed, west.worker(), bed, east.worker());
        int[] at = {0};
        long[] contactAt = {-1};
        UUID[] token = {null};
        Phase8HomeRoute[] walk = {null};
        Phase8DepartureAuthority.StarterProof[] proof = {null};
        h.onEachTick(() -> {
            if (h.getTick() < 4) return;
            long now = l.getGameTime();
            h.assertTrue(Phase8Development.loadedHomeAdult(l, parent, id, Sex.MALE) == male
                    && Phase8Development.issuedDepartureMembers(l, parent, host.id()).isEmpty(),
                    "A route test transferred or replaced a member");
            if (at[0] == stops.size()) {
                long age = now - contactAt[0];
                if (age < 1199) return;
                var permit = Phase8DepartureAuthority.authorize(l, parent, male, proof[0]);
                SavannaMod.LOGGER.info("[p8-bed-check] member={} exactAge={} authorized={} source={}",
                        id, age, permit.isPresent(), garden.hasLineageStarterSource(l, bed));
                h.assertTrue(permit.isPresent() == (age <= 1200) && garden.hasLineageStarterSource(l, bed),
                        "Incorrect proof expiry under intact supply: " + age);
                if (age == 1201) h.succeed();
                return;
            }
            var goal = stops.get(at[0]);
            if (walk[0] == null) {
                if (!male.onGround()) return;
                if (at[0] == 0) {
                    Phase8LaunchRepairTests.shadow(h, parent, male, 0);
                    for (int d : new int[]{-1, 1}) {
                        var shelf = parent.getCenter().offset(2 * d, -2, -1);
                        h.assertTrue(parent.nest().nestCells(l).contains(shelf) && l.isEmptyBlock(shelf)
                                && parent.walls().getLeaks(l).stream().noneMatch(g -> g.hole().equals(shelf)),
                                "Worker leak repair reclaimed the authored shelf: " + shelf);
                    }
                }
                walk[0] = Phase8HomeRoute.plan(l, parent, male, List.of(goal), host.bounds());
                h.assertTrue(walk[0] != null, "Unreachable controlled goal: " + male.position() + " -> " + goal);
            }
            var before = male.position();
            var result = walk[0].step(l, parent, male, host.bounds());
            h.assertTrue(result != Phase8HomeRoute.Step.BLOCKED, "Blocked: " + before + " -> " + goal);
            h.assertTrue(male.position().subtract(before).horizontalDistance() <= .111 && l.noCollision(male),
                    "Unsafe or over-length physical step");
            if (result != Phase8HomeRoute.Step.ARRIVED) return;
            h.assertTrue(male.blockPosition().equals(goal) && male.onGround(), "Path completion short of actual support");
            SavannaMod.LOGGER.info("[p8-bed-check] t={} member={} stop={} feet={} goal={}", now, id, at[0], male.position(), goal);
            if (goal.equals(bed)) {
                Phase8LaunchRepairTests.shadow(h, parent, male, 4);
                h.assertTrue(Math.abs(male.getY() - bed.getY() - .5) < .01, "Not on real half-block comb");
                var target = stops.get(at[0] + 1);
                var cold = new GroundPathNavigation(male, l).createPath(target, 0);
                h.assertTrue(cold != null && !cold.canReach() && cold.getNode(0).type == PathType.BLOCKED,
                        "Control did not reproduce the rounded start in the roof");
                proof[0] = Phase8DepartureAuthority.observeStarter(l, parent, male, bed).orElseThrow();
                contactAt[0] = now;
                var permit = Phase8DepartureAuthority.authorize(l, parent, male, proof[0]).orElseThrow();
                if (token[0] == null) token[0] = permit.starter().token();
                h.assertTrue(token[0].equals(permit.starter().token()), "Reacquisition minted another token");
                var prior = male.position();
                var barrier = target.relative(at[0] == 0 ? net.minecraft.core.Direction.EAST : net.minecraft.core.Direction.WEST);
                h.assertTrue(l.isEmptyBlock(barrier), "Unauthorized barrier fixture");
                for (var block : List.of(Blocks.STONE, Blocks.WATER)) {
                    l.setBlock(barrier, block.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                    h.assertTrue(Phase8HomeRoute.plan(l, parent, male, List.of(target), host.bounds()) == null
                            && Phase8DepartureAuthority.authorize(l, parent, male, proof[0]).isPresent(),
                            "Valid proof overcame an actual wall/fluid");
                    l.setBlock(barrier, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                }
                var connector = parent.getCenter().offset(at[0] == 0 ? -2 : 2, -2, -1);
                h.assertTrue(l.isEmptyBlock(connector), "Authored shelf already packed");
                var packed = parent.profile().nest().plugState();
                l.setBlock(connector, packed, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                h.assertTrue(Phase8HomeRoute.plan(l, parent, male, List.of(target), host.bounds()) == null
                        && l.getBlockState(connector) == packed, "Reopened or crossed a foreign or historical packed shelf");
                l.setBlock(connector, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                try {
                    LandReady.pretendNotReadyForTests(target, 0, true);
                    h.assertTrue(Phase8HomeRoute.plan(l, parent, male, List.of(target), host.bounds()) == null,
                            "Unavailable chunk used by route");
                } finally {
                    LandReady.pretendNotReadyForTests(target, 0, false);
                }
                h.assertTrue(prior.equals(male.position()), "A blocked probe moved the body");
            } else {
                Side side = goal.equals(west.worker()) ? Side.WEST : Side.EAST;
                var out = side == Side.WEST ? west.plug().above() : east.plug().above();
                h.assertTrue(Phase8FlightMotion.emergence(l, male, out, host.bounds()) == Phase8FlightMotion.Clearance.BLOCKED
                        && host.writeOutlet(l, parent, side, true)
                        && Phase8FlightMotion.emergence(l, male, out, host.bounds()) == Phase8FlightMotion.Clearance.CLEAR
                        && host.writeOutlet(l, parent, side, false), "Controlled opening or grounded clearance failed");
                if (side == Side.WEST) {
                    var pieces = new ArrayList<ItemStack>();
                    while (l.getBlockState(bed).getValue(FungusCombBlock.NODULES) > 0) {
                        var piece = garden.takeFoodAt(l, bed, false);
                        h.assertTrue(!piece.isEmpty(), "Could not make real withdrawal");
                        pieces.add(piece);
                    }
                    h.assertTrue(!pieces.isEmpty() && now - contactAt[0] < 1200
                            && Phase8DepartureAuthority.checkStarter(l, parent, male, proof[0]) == Phase8DepartureAuthority.Contact.LOST_SOURCE
                            && Phase8DepartureAuthority.authorize(l, parent, male, proof[0]).isEmpty(), "Fresh but depleted bed authorized");
                    SavannaMod.LOGGER.info("[p8-bed-check] member={} activeWitnessAge={} realWithdrawals={} auth=false",
                            id, now - contactAt[0], pieces.size());
                    for (var piece : pieces) h.assertTrue(garden.putBack(l, bed, false, piece), "Return of exact withdrawal failed");
                }
            }
            at[0]++;
            walk[0] = null;
        });
    }
}

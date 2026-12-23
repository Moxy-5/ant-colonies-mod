package com.antcolonies.savanna.sandbox;

import java.util.List;
import java.util.UUID;

import com.antcolonies.colony.LandReady;
import com.antcolonies.colony.LineageBrood.Sex;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.colony.Phase8FlightClock;
import com.antcolonies.savanna.colony.Phase8Tandem;
import com.antcolonies.savanna.entity.TermiteAlateEntity;
import com.antcolonies.savanna.registry.SavannaEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Staged GROUNDED starts, not flight or starter proofs. All links, routes, releases and reserves are native. */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public final class Phase8EncounterRepairTests {
    @GameTest(template = "arena", skyAccess = true, timeoutTicks = 28_000, batch = "p8_disjoint_contacts")
    public static void phase8DisjointReachableContactAndRelease(GameTestHelper h) {
        var level = h.getLevel();
        var session = TermiteSandboxSession.get(level);
        var origin = h.absolutePos(new BlockPos(32, 30, 24));
        session.startLineage(level, origin, TermiteSandboxSession.Kind.LINEAGE_FLIGHT_PAIR);
        var t = new Phase8EncounterFixture(level, level.getGameTime());
        var gate = origin.offset(0, 0, -9);
        var contest = origin.offset(11, 0, -10);
        var wall = origin.offset(-8, 0, -12);
        var edge = origin.offset(-9, 0, -6);
        new Phase8EncounterFixture.BeforeHost(h) {
            long began = -1, separatedAt = -1;
            TermiteAlateEntity f, visible, a, b, only, left, right, still, follower;
            double followerX;
            CompoundTag saved;
            UUID original;
            boolean released;

            @Override public void run() {
                long now = level.getGameTime();
                if (began < 0) {
                    if (now < t.spell + 400 || now % 5 != 0) return;
                    began = now;
                    f = t.add(false, Sex.FEMALE, 40, gate, -.21, 0, true);
                    var males = new TermiteAlateEntity[3];
                    for (int i = 0; i < males.length; i++)
                        males[i] = t.add(false, Sex.MALE, 41 + i, gate, .21 + i * .025, (i - 1) * .24, true);
                    visible = t.add(false, Sex.MALE, 44, gate.south(), -.21, -.39, true);
                    a = t.add(false, Sex.FEMALE, 25, contest, -.30, 0, true);
                    b = t.add(false, Sex.FEMALE, 26, contest, .30, 0, true);
                    only = t.add(false, Sex.MALE, 27, contest, 0, 0, true);
                    left = t.add(true, Sex.FEMALE, 50, wall, -.25, 0, true);
                    right = t.add(true, Sex.MALE, 51, wall, .25, 0, true);
                    still = t.add(true, Sex.FEMALE, 52, edge, .25, 0, true);
                    follower = t.add(true, Sex.MALE, 53, edge.east(), -.25, 0, true);
                    t.install();
                    for (int d = -1; d <= 1; d++) level.setBlockAndUpdate(gate.south(d), Blocks.GLASS_PANE.defaultBlockState());
                    var all = List.of(f, males[0], males[1], males[2], visible, a, b, only, left, right, still, follower);
                    double min = Double.POSITIVE_INFINITY;
                    for (var one : all) {
                        h.assertTrue(level.noCollision(one, one.getBoundingBox()), "Body overlaps a solid");
                        for (var other : all) if (one != other) {
                            h.assertTrue(!one.getBoundingBox().intersects(other.getBoundingBox()), "Actor boxes intersect");
                            min = Math.min(min, one.distanceTo(other));
                        }
                    }
                    for (var male : males) h.assertTrue(f.distanceToSqr(male) < f.distanceToSqr(visible)
                            && !t.touch(f, male), "Near male did not fail the physical pane test");
                    h.assertTrue(t.touch(f, visible) && t.touch(a, only) && t.touch(b, only) && t.touch(left, right),
                            "Missing positive contact or contest");
                    SavannaMod.LOGGER.info("[p8-disjoint] t={} minGap={} occluded=3 visibleGap={} dualContest=true",
                            now, min, f.distanceTo(visible));
                    return;
                }
                long dt = now - began;
                if (dt == 1) {
                    h.assertTrue(t.pair(f) != null && t.pair(f).equals(t.pair(visible)) && t.pair(f).pairedAt() == began,
                            "Visible fourth male was skipped in the actual first contact slot");
                    h.assertTrue(t.pair(only) != null && t.pair(only).equals(t.pair(a)) && t.pair(b) == null
                            && t.host.pairs().size() == 4, "One male must have one stable reciprocal owner");
                    h.assertTrue(t.pair(left) != null && t.pair(left).equals(t.pair(right)), "No actual peer to interrupt");
                    h.assertTrue(t.pair(still) != null && t.pair(still).equals(t.pair(follower)), "No subcell test pair");
                    // Controlled disturbance of a separate link across a block boundary, never of the detour pair.
                    follower.move(MoverType.SELF, new Vec3(.212, -.005, 0));
                    followerX = follower.getX();
                    follower.setNoAi(false);
                    h.assertTrue(still.distanceTo(follower) > .70 && still.distanceTo(follower) < .72
                            && !still.blockPosition().equals(follower.blockPosition()), "Failed to stage the adjacent-cell gap");
                    original = t.pair(left).id();
                    saved = right.saveWithoutId(new CompoundTag());
                    right.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK); // explicit single-peer absence, not a chunk test
                    SavannaMod.LOGGER.info("[p8-disjoint] t={} fourth={} contested={} missingPeer={}",
                            now, t.pair(f), t.pair(only), original);
                }
                if (dt == 10) {
                    h.assertTrue(t.pair(still).equals(t.pair(follower)) && t.touch(still, follower)
                            && followerX - follower.getX() > .08 && !still.getBoundingBox().intersects(follower.getBoundingBox()),
                            "An active follower did not close the subcell gap to the held female");
                    SavannaMod.LOGGER.info("[p8-disjoint] nudgedGap=.712 heldLeader=true followerWalking={} newGap={}",
                            followerX - follower.getX(), still.distanceTo(follower));
                }
                if (dt <= 216) {
                    h.assertTrue(t.pair(left) != null && original.equals(t.pair(left).id())
                            && t.pair(left).separatedSince() < 0, "Absent peer consumed the separation clock");
                    if (dt == 216) {
                        var restored = SavannaEntities.TERMITE_ALATE.get().create(level);
                        restored.load(saved);
                        h.assertTrue(restored.getUUID().equals(right.getUUID()) && level.addFreshEntity(restored),
                                "Failed to restore the exact held peer");
                        right = restored;
                    }
                    return;
                }
                if (dt == 220) {
                    h.assertTrue(t.touch(left, right), "No physical reunion after explicit peer re-entry");
                    level.setBlockAndUpdate(wall, Blocks.GLASS_PANE.defaultBlockState());
                    h.assertTrue(!t.touch(left, right), "Separation pane failed");
                    separatedAt = now;
                }
                if (separatedAt < 0) return;
                long elapsed = now - separatedAt;
                if (elapsed <= Phase8FlightClock.CONTACT_TIMEOUT_TICKS) {
                    h.assertTrue(t.pair(left) != null && original.equals(t.pair(left).id()), "Premature reciprocal release");
                } else if (!released) {
                    h.assertTrue(t.pair(left) == null && t.pair(right) == null, "Did not atomically release after known separation");
                    level.setBlockAndUpdate(wall, Blocks.AIR.defaultBlockState());
                    released = true;
                } else if (t.pair(left) != null) {
                    h.assertTrue(t.pair(left).equals(t.pair(right)) && !original.equals(t.pair(left).id())
                            && t.pair(f).equals(t.pair(visible)) && t.pair(only).equals(t.pair(a)) && t.pair(b) == null,
                            "Re-pair reused a lease or stole another partner");
                    SavannaMod.LOGGER.info("[p8-disjoint] missingTicks=215 firstKnown={} releasedBy={} newLink={}",
                            separatedAt, separatedAt + Phase8FlightClock.CONTACT_TIMEOUT_TICKS + 1, t.pair(left));
                    done();
                }
            }
        };
    }

    @GameTest(template = "arena", skyAccess = true, timeoutTicks = 31_000, batch = "p8_tandem_detour")
    public static void phase8TandemDetoursToPhysicalClaim(GameTestHelper h) {
        var level = h.getLevel();
        var session = TermiteSandboxSession.get(level);
        var origin = h.absolutePos(new BlockPos(32, 30, 24));
        session.startLineage(level, origin, TermiteSandboxSession.Kind.LINEAGE_FLIGHT_PAIR);
        var t = new Phase8EncounterFixture(level, level.getGameTime());
        var from = origin.offset(0, 0, -3);
        var rock = from.south(7);
        var trap = origin.offset(-12, 0, -7);
        new Phase8EncounterFixture.BeforeHost(h) {
            long began = -1;
            TermiteAlateEntity female, male, trappedF, trappedM;
            Vec3 previousF, previousM;
            Phase8Tandem.Pair pair;
            int acrossCells, alongRock;
            double firstX, maxDx;
            boolean removed;

            @Override public void run() {
                long now = level.getGameTime();
                if (began < 0) {
                    if (now < t.spell + 400 || now % 5 != 0 || !LandReady.round(level, from, 10)) return;
                    began = now;
                    female = t.add(false, Sex.FEMALE, 30, from, -.22, 0, false);
                    male = t.add(true, Sex.MALE, 31, from, .22, 0, false);
                    trappedF = t.add(true, Sex.FEMALE, 32, trap, -.22, 0, false);
                    trappedM = t.add(true, Sex.MALE, 33, trap, .22, 0, false);
                    for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) if (x != 0 || z != 0) {
                        for (int y = 0; y <= 1; y++)
                            level.setBlockAndUpdate(trap.offset(x, y, z), Blocks.STONE.defaultBlockState());
                    }
                    t.install();
                    firstX = from.getX() + .5;
                    previousF = female.position();
                    previousM = male.position();
                    level.setBlockAndUpdate(rock, Blocks.STONE.defaultBlockState());
                    level.setBlockAndUpdate(rock.above(), Blocks.STONE.defaultBlockState());
                    var probe = new GroundPathNavigation(female, level).createPath(rock.south(2), 0);
                    h.assertTrue(probe != null && probe.canReach() && t.touch(female, male), "Missing native contact or detour");
                    SavannaMod.LOGGER.info("[p8-detour] t={} rock={} nodes={} AIon=true pairInjected=false", now, rock, probe.getNodeCount());
                    return;
                }
                long dt = now - began;
                if (dt == 1) {
                    pair = t.pair(female);
                    h.assertTrue(pair != null && pair.equals(t.pair(male)) && !pair.female().natal().equals(pair.male().natal()),
                            "Native encounter did not link the mixed parents");
                }
                var blocked = t.pair(trappedF);
                h.assertTrue(blocked != null && blocked.equals(t.pair(trappedM))
                        && trappedF.blockPosition().equals(trap) && trappedM.blockPosition().equals(trap)
                        && t.host.plots().stream().noneMatch(p -> p.pair().equals(blocked.id())),
                        "A completely trapped linked control escaped, expired or reserved a distant plot");
                var claim = t.host.plots().stream().filter(p -> p.pair().equals(pair.id())).findFirst().orElse(null);
                if (claim == null) {
                    h.assertTrue(t.pair(female) != null && t.pair(male).id().equals(pair.id())
                            && t.pair(female).id().equals(pair.id()) && female.isAlive() && male.isAlive(),
                            "The exact in-contact reciprocal pair was lost before reservation");
                    h.assertTrue(previousF.distanceTo(female.position()) < .4 && previousM.distanceTo(male.position()) < .4
                            && t.host.bounds().test(female.getBoundingBox()) && t.host.bounds().test(male.getBoundingBox()),
                            "Oversized or out-of-bounds approach");
                    previousF = female.position();
                    previousM = male.position();
                    if (female.distanceTo(male) > .65 && female.distanceTo(male) <= .95
                            && !female.blockPosition().equals(male.blockPosition())) acrossCells++;
                    if (female.blockPosition().getZ() == rock.getZ() && !removed) alongRock++;
                    maxDx = Math.max(maxDx, Math.abs(female.getX() - firstX));
                }
                if (dt <= 15 || dt % 200 == 0 || claim != null) {
                    SavannaMod.LOGGER.info("[p8-detour] dt={} f={} m={} gap={} crossedGapFrames={} rockSideFrames={} maxDx={} "
                            + "onGround={}/{} nav={} apart={} trappedControlHeld=true claim={}",
                            dt, female.position(), male.position(), female.distanceTo(male), acrossCells, alongRock, maxDx,
                            female.onGround(), male.onGround(), female.getNavigation().getTargetPos(),
                            t.pair(female) == null ? null : t.pair(female).separatedSince(), claim);
                }
                if (claim != null) {
                    var target = Phase8Arena.plot(origin, claim.plot());
                    h.assertTrue(!removed && alongRock > 0 && maxDx > .5
                            && level.getBlockState(rock).is(Blocks.STONE) && level.getBlockState(rock.above()).is(Blocks.STONE)
                            && t.pair(female).id().equals(pair.id()) && t.pair(male).id().equals(pair.id())
                            && female.blockPosition().distSqr(target) <= 9 && male.blockPosition().distSqr(target) <= 9,
                            "A physical detour and reservation with the original two members were not established");
                    done();
                } else if (dt == 2_000) {
                    // Diagnostic on a failed route only. Removing terrain cannot make this test pass.
                    level.setBlockAndUpdate(rock.above(), Blocks.AIR.defaultBlockState());
                    level.setBlockAndUpdate(rock, Blocks.AIR.defaultBlockState());
                    removed = true;
                } else if (dt >= 4_000) {
                    h.fail("No claim after the observed rock and clear attempts; final gap " + female.distanceTo(male));
                }
            }
        };
    }
}

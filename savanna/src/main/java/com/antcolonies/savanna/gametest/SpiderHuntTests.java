package com.antcolonies.savanna.gametest;

import com.antcolonies.entity.body.Duets;
import com.antcolonies.gametest.TestClock;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.ArmoredGroundCricketEntity;
import com.antcolonies.savanna.animal.KingBaboonSpiderEntity;
import com.antcolonies.savanna.animal.PicassoShieldBugEntity;
import com.antcolonies.savanna.animal.RemainsEntity;
import com.antcolonies.savanna.animal.SpiderBurrow;
import com.antcolonies.savanna.animal.SpiderDen;
import com.antcolonies.savanna.animal.SunBeetleEntity;
import com.antcolonies.savanna.registry.SavannaEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The king baboon spider's hunt (the hunt plan's part C, {@code docs/plans/spider-hunt.md}; 2026-12-04): a grazing cricket
 * within its reach is stalked unnoticed, taken in the catch and carried home in its jaws, eaten down in its burrow (or
 * standing at its home with none); the catch cut short before the cricket went limp lets it go alive. Each test lays its
 * own deep field ({@link WarthogBurrowTests#deepField}) with sky access and a still clock.
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class SpiderHuntTests {
    static final int FEET = SpiderBurrowTests.FEET;

    /**
     * At night a hungry spider climbs out of its burrow; a cricket grazing within 6 blocks is felt and stalked: it walks
     * in, then creeps slower than an insect notices (the cricket never takes it for a danger), takes it in the catch begun
     * on its spot
     * (the cricket dies in its jaws and is held there), carries it home, goes down with it held ({@code carry_down}), eats
     * it in its chamber for {@link KingBaboonSpiderEntity#EAT_TICKS} (the cricket gone), turns round and comes up with the
     * bolus of its hard bits in its jaws, pushes it out onto the silk ({@code push_out}, the hunt plan's C3) and sits in
     * the mouth, fed: it goes out no more that night.
     */
    @GameTest(template = "arena", timeoutTicks = 6000, skyAccess = true)
    public static void aGrazingCricketIsStalkedTakenAndCarriedDown(GameTestHelper helper) {
        TestClock.still(helper, 19.5);
        SpiderBurrow.Site[] site = {null};
        KingBaboonSpiderEntity s = SpiderBurrowTests.spiderAtHome(helper, site, true);
        ArmoredGroundCricketEntity c = SmallCreatureTests.creature(helper, SavannaEntities.ARMORED_GROUND_CRICKET.get(), 11.5, FEET, 12.5);
        int[] tick = {0}, creptAt = {-1}, caughtAt = {-1}, carriedAt = {-1}, downAt = {-1}, eatAt = {-1}, eatenAt = {-1},
                pushAt = {-1}, satAt = {-1};
        double[] fastestCreep = {0.0}, sharpestCreepTurn = {0.0};
        boolean[] pivoted = {false};
        helper.onEachTick(() -> {
            tick[0]++;
            SpiderDen den = s.den();
            if (creptAt[0] < 0 && s.creeping()) {
                creptAt[0] = tick[0];
            }
            if (s.creeping() && !s.duet().on() && s.onGround() && s.distanceTo(c) < 2.0) {   // (within the cricket's sight of it)
                fastestCreep[0] = Math.max(fastestCreep[0], Math.hypot(s.getX() - s.xo, s.getZ() - s.zo));
            }
            if (s.creeping() && !s.duet().on() && !s.pivoting() && !pivoted[0]) {
                // (creeping it bends gently, its creep's legs stepping on; a sharper bend is a pivot, its legs stepping round)
                sharpestCreepTurn[0] = Math.max(sharpestCreepTurn[0], Math.abs(Mth.wrapDegrees(s.getYRot() - s.yRotO)));
            }
            pivoted[0] = s.pivoting();
            if (c.isAlive() && !c.duet().on()) {
                helper.assertTrue(c.dangerForTests() != s, "the cricket should never notice the spider stalking it, " + c.about() + "; " + s.about());
            }
            if (caughtAt[0] < 0 && s.duet().on()) {
                caughtAt[0] = tick[0];
                // (the world never takes away an insect in a catch, however far a player is: spiders-in-the-world step 1)
                helper.assertFalse(c.removeWhenFarAway(200 * 200), "a caught cricket should never be taken away, " + c.about());
            }
            if (caughtAt[0] > 0 && tick[0] > caughtAt[0] && tick[0] <= caughtAt[0] + 10) {
                // (before the pounce it stands on its spot: begun off it, the catch's first ticks pulled it on, feet sliding)
                helper.assertTrue(Math.hypot(s.getX() - s.xo, s.getZ() - s.zo) < 0.01,
                        "it should begin the catch on its spot, not be pulled onto it, " + s.about());
            }
            if (carriedAt[0] < 0 && s.carrying()) {
                carriedAt[0] = tick[0];
                helper.assertTrue(!c.isAlive() && c.held() && c.heldBy() == s, "the cricket should be dead in its jaws, " + c.about());
                helper.assertFalse(c.removeWhenFarAway(200 * 200), "a carried cricket should never be taken away, " + c.about());
            }
            if (carriedAt[0] > 0 && downAt[0] < 0 && (den.clip() == SpiderDen.DOWN || den.clip() == SpiderDen.CARRY_DOWN)) {
                downAt[0] = tick[0];
                helper.assertTrue(s.carrying() && den.clip() == SpiderDen.CARRY_DOWN,
                        "it should go down with its prey held, playing carry_down, " + s.about());
            }
            if (downAt[0] > 0 && eatAt[0] < 0 && den.clip() == SpiderDen.EAT) {
                eatAt[0] = tick[0];
                helper.assertTrue(s.carrying() && !c.isAlive() && !c.isRemoved(), "it should eat its prey on the chamber's floor, " + s.about());
            }
            if (downAt[0] > 0 && eatenAt[0] < 0 && c.isRemoved()) {
                eatenAt[0] = tick[0];
                helper.assertTrue(den.inside() && eatAt[0] > 0 && tick[0] - eatAt[0] >= KingBaboonSpiderEntity.EAT_TICKS,
                        "it should eat it down in its burrow, out of sight, for " + KingBaboonSpiderEntity.EAT_TICKS + " ticks, "
                                + (tick[0] - eatAt[0]) + ", " + s.about());
                helper.assertTrue(den.bolus() > 0.0F, "eaten, it should hold the bolus of its hard bits in its jaws, " + s.about());
            }
            if (eatenAt[0] > 0) {
                helper.assertTrue(den.inside() && den.clip() != SpiderDen.CLIMB_OUT, "fed, it should go out no more tonight, " + s.about());
                if (pushAt[0] < 0 && den.clip() == SpiderDen.PUSH_OUT) {
                    pushAt[0] = tick[0];
                    helper.assertTrue(den.bolus() > 0.0F, "it should come up with its bolus to push out, " + s.about());
                }
                if (satAt[0] < 0 && den.clip() == SpiderDen.SIT) {
                    satAt[0] = tick[0];
                    helper.assertTrue(pushAt[0] > 0 && den.bolus() == 0.0F, "it should push its bolus out before it sits, " + s.about());
                }
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(creptAt[0] > 0, "it should creep the last of the way, " + s.about());
            helper.assertTrue(fastestCreep[0] < 0.2 / 20.0, "creeping it should move slower than an insect notices, at most "
                    + fastestCreep[0] * 20.0 + " blocks a second");
            helper.assertTrue(sharpestCreepTurn[0] <= 1.5 + 0.01, "creeping it should turn at most 1.5 degrees a tick "
                    + "(SpiderHunt.CREEP_TURN; a sharper bend a pivot), not " + sharpestCreepTurn[0] + ": its feet slide");
            helper.assertTrue(caughtAt[0] > 0, "it should take the cricket, " + s.about() + "; " + c.about());
            helper.assertTrue(carriedAt[0] > 0 && downAt[0] > 0, "it should carry it home and down, " + s.about());
            helper.assertTrue(eatenAt[0] > 0, "and eat it in its chamber, " + s.about());
            helper.assertTrue(satAt[0] > 0 && tick[0] > satAt[0] + 100, "fed, it should come up and sit in the mouth, " + s.about());
            // its bolus on the silk in front of the mouth, just past the opening (a quarter block from the hole's middle)
            Vec3 mouth = s.den().anchor();
            var balls = helper.getLevel().getEntitiesOfClass(RemainsEntity.class, new AABB(mouth, mouth).inflate(3.0),
                    r -> r.kind() == RemainsEntity.Kind.BOLUS);
            helper.assertTrue(balls.size() == 1, "one bolus should lie by the mouth, " + balls.size());
            RemainsEntity ball = balls.get(0);
            double out = Math.hypot(ball.getX() - mouth.x, ball.getZ() - mouth.z);
            net.minecraft.core.Direction away = site[0].chamber().getOpposite();
            double ahead = (ball.getX() - mouth.x) * away.getStepX() + (ball.getZ() - mouth.z) * away.getStepZ();
            helper.assertTrue(out > 0.3 && out < 0.6 && ahead > 0.9 * out && Math.abs(ball.getY() - mouth.y) < 0.05,
                    "the bolus should lie on the silk just past the opening, in front of the mouth: " + String.format("%.2f", out)
                            + " out, " + String.format("%.2f", ahead) + " ahead, " + String.format("%.2f", ball.getY() - mouth.y) + " over the ground");
            SavannaMod.LOGGER.info("[spider hunt] crept at tick {}, caught at {}, carrying at {}, down at {}, eating at {}, eaten at {}, bolus pushed at {}, sat at {}; creep {} blocks a second and {} degrees a tick at most; the bolus {} blocks out",
                    creptAt[0], caughtAt[0], carriedAt[0], downAt[0], eatAt[0], eatenAt[0], pushAt[0], satAt[0],
                    String.format("%.3f", fastestCreep[0] * 20.0), String.format("%.2f", sharpestCreepTurn[0]), String.format("%.2f", out));
        });
    }

    /** A spider and a grazing cricket with the catch begun on it where it stands (the spider set on its first spot). */
    static KingBaboonSpiderEntity[] catchBegun(GameTestHelper helper, ArmoredGroundCricketEntity[] cricket) {
        WarthogBurrowTests.deepField(helper, 0, 0, 20, 20, 4);
        ArmoredGroundCricketEntity c = SmallCreatureTests.creature(helper, SavannaEntities.ARMORED_GROUND_CRICKET.get(), 10.5, FEET, 10.5);
        KingBaboonSpiderEntity s = SmallCreatureTests.creature(helper, SavannaEntities.KING_BABOON_SPIDER.get(), 6.5, FEET, 10.5);
        cricket[0] = c;
        return new KingBaboonSpiderEntity[] {s};
    }

    /** Puts the spider on the catch's first spot by its prey, turned its way, and begins it (the catch for its kind). */
    static boolean begin(KingBaboonSpiderEntity s, com.antcolonies.savanna.animal.SmallCreature c) {
        Duets.Duet d = null;
        for (Duets.Duet x : KingBaboonSpiderEntity.DUETS.all()) {
            if (x.partner().equals(c.model()) && x.fitsSizes(s.modelScale() * s.getScale(), c.modelScale() * c.getScale())) {
                d = x;
                break;
            }
        }
        if (d == null) {
            return false;
        }
        Duets.Stage st = Duets.Stage.onB(d, c.position(), c.yBodyRot,
                d.stageSize(s.modelScale() * s.getScale(), c.modelScale() * c.getScale()));
        Vec3 at = st.spot(d, false);
        float yaw = st.firstFacing(d, false);
        s.moveTo(at.x, at.y, at.z, yaw, 0.0F);
        s.yBodyRot = yaw;
        s.yHeadRot = yaw;
        Duets.begin(d, st, s, c);
        return true;
    }

    /**
     * The catch cut short (the spider hurt) before the cricket goes limp lets it go: alive, running from the spider, and
     * the spider carries nothing; cut after it went limp, the cricket dies in the spider's jaws all the same.
     */
    @GameTest(template = "arena", timeoutTicks = 400, skyAccess = true)
    public static void aCatchCutShortLetsALiveCricketGo(GameTestHelper helper) {
        TestClock.still(helper, 20.0);
        ArmoredGroundCricketEntity[] cr = {null};
        KingBaboonSpiderEntity s = catchBegun(helper, cr)[0];
        ArmoredGroundCricketEntity c = cr[0];
        int[] tick = {0}, cutAt = {-1};
        helper.onEachTick(() -> {
            tick[0]++;
            if (tick[0] == 5) {
                helper.assertTrue(begin(s, c), "a catch should fit these two, " + s.about());
            }
            if (cutAt[0] < 0 && s.duet().on() && s.duet().clipTick() == 30) {
                s.hurt(s.damageSources().generic(), 0.5F);
                cutAt[0] = tick[0];
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(cutAt[0] > 0 && tick[0] > cutAt[0] + 5, "the catch should be cut, " + s.about());
            helper.assertTrue(!s.duet().on() && !c.duet().on(), "both should be out of it, " + s.about() + "; " + c.about());
            helper.assertTrue(c.isAlive() && c.fleeing() && !c.held(), "let go before it went limp, the cricket should run alive, " + c.about());
            helper.assertTrue(!s.carrying(), "the spider should carry nothing, " + s.about());
        });
    }

    /**
     * The catch played out with a spider that has no burrow: the cricket dead in its jaws, carried to its home, eaten
     * there standing (after {@link KingBaboonSpiderEntity#EAT_TICKS}), gone, its bolus left at its jaws; another cricket
     * is left alone while it carries and eats. Fed, it still goes for prey (the user, 2026-12-05: "anytime the spider sees
     * prey", a pet spider given a bug): a cricket put 2 blocks from it is stalked.
     */
    @GameTest(template = "arena", timeoutTicks = 2000, skyAccess = true)
    public static void aSpiderWithNoBurrowEatsItsCatchAtHome(GameTestHelper helper) {
        TestClock.still(helper, 20.0);
        ArmoredGroundCricketEntity[] cr = {null};
        KingBaboonSpiderEntity s = catchBegun(helper, cr)[0];
        ArmoredGroundCricketEntity c = cr[0];
        ArmoredGroundCricketEntity other = SmallCreatureTests.creature(helper, SavannaEntities.ARMORED_GROUND_CRICKET.get(), 4.5, FEET, 14.5);
        ArmoredGroundCricketEntity[] next = {null};
        int[] tick = {0}, carriedAt = {-1}, eatenAt = {-1}, stalkedAt = {-1};
        helper.onEachTick(() -> {
            tick[0]++;
            if (tick[0] == 5) {
                helper.assertTrue(begin(s, c), "a catch should fit these two, " + s.about());
            }
            if (carriedAt[0] < 0 && s.carrying()) {
                carriedAt[0] = tick[0];
                helper.assertTrue(!c.isAlive() && c.held(), "the cricket should be dead in its jaws, " + c.about());
            }
            if (carriedAt[0] > 0 && eatenAt[0] < 0 && c.isRemoved()) {
                eatenAt[0] = tick[0];
                helper.assertTrue(s.blockPosition().distManhattan(s.home()) <= 1, "it should eat at its home, " + s.about());
                var balls = helper.getLevel().getEntitiesOfClass(RemainsEntity.class, s.getBoundingBox().inflate(0.5),
                        r -> r.kind() == RemainsEntity.Kind.BOLUS);
                helper.assertTrue(balls.size() == 1 && balls.get(0).distanceTo(s) < 0.4, "its bolus should be left at its jaws, " + balls);
            }
            if (carriedAt[0] > 0 && eatenAt[0] < 0) {
                helper.assertTrue(!other.duet().on(), "carrying and eating, it should leave the other cricket alone, " + s.about());
            }
            if (eatenAt[0] > 0 && tick[0] == eatenAt[0] + 20) {
                next[0] = SmallCreatureTests.creature(helper, SavannaEntities.ARMORED_GROUND_CRICKET.get(),
                        s.getX() - helper.absoluteVec(Vec3.ZERO).x + 2.0, FEET, s.getZ() - helper.absoluteVec(Vec3.ZERO).z);
            }
            if (next[0] != null && stalkedAt[0] < 0 && (s.creeping() || s.duet().on())) {
                stalkedAt[0] = tick[0];
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(carriedAt[0] > 0, "it should carry its catch, " + s.about());
            helper.assertTrue(eatenAt[0] > 0 && eatenAt[0] - carriedAt[0] >= KingBaboonSpiderEntity.EAT_TICKS,
                    "it should eat it standing at its home, " + s.about());
            helper.assertTrue(stalkedAt[0] > 0, "fed, it should still go for a cricket put by it, " + s.about());
        });
    }

    /**
     * A spider's bolus draws crickets (the hunt plan's C3): a cricket feeding 5 blocks off comes to it and eats at it, a
     * bite a meal, so the ball crumbles away a look at a time.
     */
    @GameTest(template = "arena", timeoutTicks = 1200, skyAccess = true)
    public static void aBolusDrawsACricket(GameTestHelper helper) {
        TestClock.still(helper, 20.0);
        WarthogBurrowTests.deepField(helper, 0, 0, 20, 20, 4);
        RemainsEntity ball = RemainsEntity.leave(helper.getLevel(), RemainsEntity.Kind.BOLUS,
                helper.absoluteVec(new Vec3(10.5, FEET, 10.5)), 0.0F, 1.0F);
        ArmoredGroundCricketEntity c = SmallCreatureTests.creature(helper, SavannaEntities.ARMORED_GROUND_CRICKET.get(), 5.5, FEET, 10.5);
        double[] nearest = {Double.MAX_VALUE};
        helper.onEachTick(() -> nearest[0] = Math.min(nearest[0], Math.hypot(c.getX() - ball.getX(), c.getZ() - ball.getZ())));
        helper.succeedWhen(() -> {
            helper.assertTrue(nearest[0] < 0.4, "the cricket should come to the bolus, at best " + String.format("%.2f", nearest[0])
                    + " off, " + c.about());
            helper.assertTrue(ball.bitesLeft() < RemainsEntity.Kind.BOLUS.bites, "and eat at it, " + ball.bitesLeft() + " bites left, " + c.about());
            helper.assertTrue(ball.stage() > 1, "the bolus should crumble as it is eaten, look " + ball.stage());
        });
    }

    /**
     * A spider with little cover round its burrow still searches it: only two tufts 5 blocks off, and out at 19:00 it
     * walks to them before it goes home. Found by the hunt's film (2026-12-04, BUGS 561): just out over the rim it was not
     * yet on the ground, Minecraft plans no route from the air, so its search took both tufts for out of reach and ended
     * its night at once (a cricket grazing there never hunted).
     */
    @GameTest(template = "arena", timeoutTicks = 1500, skyAccess = true)
    public static void aSpiderOnSparseGrassStillSearches(GameTestHelper helper) {
        TestClock.still(helper, 19.5);
        SpiderBurrow.Site[] site = {null};
        KingBaboonSpiderEntity s = SpiderBurrowTests.spiderAtHome(helper, site, false);
        helper.setBlock(new BlockPos(11, FEET, 12), Blocks.SHORT_GRASS);
        helper.setBlock(new BlockPos(12, FEET, 12), Blocks.SHORT_GRASS);
        BlockPos tuft = helper.absolutePos(new BlockPos(12, FEET, 12));
        boolean[] there = {false};
        helper.onEachTick(() -> {
            there[0] |= s.blockPosition().distManhattan(tuft) <= 2;
            helper.assertTrue(there[0] || s.den().clip() != SpiderDen.DOWN, "it should search the tufts before it goes home, " + s.about());
        });
        helper.succeedWhen(() -> helper.assertTrue(there[0], "it should walk to the tufts, " + s.about()));
    }

    /**
     * A spider with no burrow put down by day (as a spawn egg or {@code /summon} does) walks to the cover near its home: one
     * tuft 4 blocks off. Found filming the walk turns (2026-12-04, BUGS 575): its day goal picked its cover on its first
     * tick, before Minecraft had set it on the ground, no route is planned from the air, and it took the cover for out of
     * reach and stayed where it was put all day (the same slip as BUGS 561).
     */
    @GameTest(template = "arena", timeoutTicks = 600, skyAccess = true)
    public static void aSpiderWithNoBurrowWalksToCoverByDay(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        WarthogBurrowTests.deepField(helper, 0, 0, 20, 20, 4);
        helper.setBlock(new BlockPos(10, FEET, 14), Blocks.SHORT_GRASS);
        BlockPos tuft = helper.absolutePos(new BlockPos(10, FEET, 14));
        KingBaboonSpiderEntity s = SmallCreatureTests.creature(helper, SavannaEntities.KING_BABOON_SPIDER.get(), 10.5, FEET, 10.5);
        helper.succeedWhen(() -> helper.assertTrue(s.blockPosition().equals(tuft), "it should hide in the tuft, " + s.about()));
    }

    /**
     * A spider with no burrow (a spawn egg's, a pet's) searches at night as one with a burrow does (the user, 2026-12-05:
     * "Yes, night search"): hungry at 19:30 it walks to each of the two tufts 6 blocks from its home and stands at each
     * feeling for prey ({@code sense}); with nowhere left to search it goes home and lies low ({@code burrow_crouch}), and
     * stays there: one search a night.
     */
    @GameTest(template = "arena", timeoutTicks = 2400, skyAccess = true)
    public static void aSpiderWithNoBurrowSearchesAtNightAndComesHome(GameTestHelper helper) {
        TestClock.still(helper, 19.5);
        WarthogBurrowTests.deepField(helper, 0, 0, 20, 20, 4);
        BlockPos[] tufts = {new BlockPos(10, FEET, 16), new BlockPos(16, FEET, 10)};
        for (BlockPos t : tufts) {
            helper.setBlock(t, Blocks.SHORT_GRASS);
        }
        KingBaboonSpiderEntity s = SmallCreatureTests.creature(helper, SavannaEntities.KING_BABOON_SPIDER.get(), 10.5, FEET, 10.5);
        BlockPos home = helper.absolutePos(new BlockPos(10, FEET, 10));
        boolean[] sensed = {false, false};
        int[] tick = {0}, homeAt = {-1};
        helper.onEachTick(() -> {
            tick[0]++;
            for (int i = 0; i < tufts.length; i++) {
                if (s.doing() == KingBaboonSpiderEntity.SENSE && s.blockPosition().distManhattan(helper.absolutePos(tufts[i])) <= 1) {
                    sensed[i] = true;
                }
            }
            boolean atHome = s.blockPosition().distManhattan(home) <= 1;
            if (sensed[0] && sensed[1] && homeAt[0] < 0 && atHome && s.doing() == KingBaboonSpiderEntity.CROUCH) {
                homeAt[0] = tick[0];
            }
            if (homeAt[0] > 0) {
                helper.assertTrue(atHome, "searched, it should stay at its home tonight, " + s.about());
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(sensed[0] && sensed[1], "it should search both tufts, " + sensed[0] + " " + sensed[1] + ", " + s.about());
            helper.assertTrue(homeAt[0] > 0 && tick[0] >= homeAt[0] + 200, "then lie low at its home, " + s.about());
            SavannaMod.LOGGER.info("[spider hunt] no burrow: searched both tufts, home and low at {}", homeAt[0]);
        });
    }

    /**
     * A sun beetle asleep under its tuft at night is stalked and taken unnoticed (found 2026-12-08 from the user's report,
     * "the spider not actually eating the bugs I spawn in at night time while its wandering"): the spider walks in, then
     * creeps the rest, and the beetle never takes it for a danger. The beetle minds the spider on the move within 2.5
     * blocks, as near as the spider walked in before it began to creep, so its last walking steps could startle it off.
     */
    @GameTest(template = "arena", timeoutTicks = 1500, skyAccess = true)
    public static void aSunBeetleAsleepIsStalkedUnnoticed(GameTestHelper helper) {
        TestClock.still(helper, 20.0);
        WarthogBurrowTests.deepField(helper, 0, 0, 20, 20, 4);
        WarthogBurrowTests.tufts(helper, 2, 2, 18, 18);
        SunBeetleEntity b = SmallCreatureTests.creature(helper, SavannaEntities.SUN_BEETLE.get(), 10.5, FEET, 10.5);
        KingBaboonSpiderEntity s = SmallCreatureTests.creature(helper, SavannaEntities.KING_BABOON_SPIDER.get(), 5.5, FEET, 10.5);
        boolean[] caught = {false};
        helper.onEachTick(() -> {
            caught[0] |= b.duet().on();
            if (b.isAlive() && !b.duet().on()) {
                helper.assertTrue(b.dangerForTests() != s && !b.fleeing(), "the beetle should never notice the spider stalking it, "
                        + b.about() + "; " + s.about());
            }
        });
        helper.succeedWhen(() -> helper.assertTrue(caught[0] && s.carrying(), "it should take the beetle and carry it, " + s.about()
                + "; " + b.about()));
    }

    /**
     * Two insects asleep side by side do not shield each other (BUGS 582; the user's report of 2026-12-08, bugs put by a
     * spider out at night left uneaten): the spider stalks one, takes it, and the other runs from the pounce. It used to
     * creep up, stand on its spot and wait 90 s for the other to go (a catch's ring wanted no other animal in it), give
     * up, then try the other, the same.
     */
    @GameTest(template = "arena", timeoutTicks = 1500, skyAccess = true)
    public static void anInsectBesideItsPreyDoesNotStopTheCatch(GameTestHelper helper) {
        TestClock.still(helper, 20.0);
        WarthogBurrowTests.deepField(helper, 0, 0, 20, 20, 4);
        WarthogBurrowTests.tufts(helper, 2, 2, 18, 18);
        SunBeetleEntity one = SmallCreatureTests.creature(helper, SavannaEntities.SUN_BEETLE.get(), 10.5, FEET, 10.5);
        SunBeetleEntity two = SmallCreatureTests.creature(helper, SavannaEntities.SUN_BEETLE.get(), 10.5, FEET, 10.9);
        KingBaboonSpiderEntity s = SmallCreatureTests.creature(helper, SavannaEntities.KING_BABOON_SPIDER.get(), 5.5, FEET, 10.5);
        SunBeetleEntity[] taken = {null};
        boolean[] otherRan = {false};
        helper.onEachTick(() -> {
            if (taken[0] == null) {
                taken[0] = one.duet().on() ? one : two.duet().on() ? two : null;
            }
            if (taken[0] != null) {
                SunBeetleEntity other = taken[0] == one ? two : one;
                helper.assertFalse(other.duet().on(), "only one should be caught at a time, " + s.about());
                otherRan[0] |= other.fleeing();
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(taken[0] != null && s.carrying(), "it should take one of the two and carry it, " + s.about() + "; "
                    + one.about() + "; " + two.about());
            helper.assertTrue(otherRan[0], "the other should run from the pounce, " + (taken[0] == one ? two : one).about());
        });
    }

    // --- the clips plan's steps 3 and 4 in the game (2026-12-05) ---------------------------------------------------------

    /**
     * The shield bug's catch played out (the hunt plan's part D): its stink and the spider spits it out alive, flung on
     * its back; it rights itself ({@code right_itself}) and runs, while the spider wipes its fangs on the ground
     * ({@code wipe_fangs}) carrying nothing. It has learnt, for the night: another shield bug grazing nearer is left
     * alone, and it goes on to stalk a cricket. (Grass all over the field, so no insect crowds another's catch: one beside
     * it stops the catch, BUGS 582.)
     */
    @GameTest(template = "arena", timeoutTicks = 3000, skyAccess = true)
    public static void aShieldBugIsSpatOutAndLeftAloneTonight(GameTestHelper helper) {
        TestClock.still(helper, 20.0);
        WarthogBurrowTests.deepField(helper, 0, 0, 20, 20, 4);
        PicassoShieldBugEntity bug = SmallCreatureTests.creature(helper, SavannaEntities.PICASSO_SHIELD_BUG.get(), 10.5, FEET, 10.5);
        KingBaboonSpiderEntity s = SmallCreatureTests.creature(helper, SavannaEntities.KING_BABOON_SPIDER.get(), 6.5, FEET, 10.5);
        // (the other bug nearer than the cricket both to the catch and to the spider's home, where it walks back after its
        // wipe; grass everywhere, so each grazes where it is: on bare ground they wander off looking for food)
        WarthogBurrowTests.tufts(helper, 2, 2, 18, 18);
        PicassoShieldBugEntity other = SmallCreatureTests.creature(helper, SavannaEntities.PICASSO_SHIELD_BUG.get(), 8.5, FEET, 10.0);
        ArmoredGroundCricketEntity c = SmallCreatureTests.creature(helper, SavannaEntities.ARMORED_GROUND_CRICKET.get(), 8.5, FEET, 13.5);
        int[] tick = {0}, spatAt = {-1}, rightedAt = {-1}, ranAt = {-1}, stalkedAt = {-1};
        helper.onEachTick(() -> {
            tick[0]++;
            if (tick[0] == 5) {
                helper.assertTrue(begin(s, bug), "the shield bug's catch should fit these two, " + s.about());
            }
            if (tick[0] > 5 && spatAt[0] < 0 && !s.duet().on()) {
                spatAt[0] = tick[0];
                helper.assertTrue(bug.isAlive() && !bug.held() && !s.carrying(), "spat out, the bug should be alive and the spider carry nothing, "
                        + bug.about() + "; " + s.about());
                helper.assertTrue(s.wiping(), "spat out, the spider should wipe its fangs, " + s.about());
            }
            if (spatAt[0] > 0 && rightedAt[0] < 0 && bug.doing() == PicassoShieldBugEntity.RIGHT) {
                rightedAt[0] = tick[0];
            }
            if (rightedAt[0] > 0 && ranAt[0] < 0 && bug.fleeing()) {
                ranAt[0] = tick[0];
            }
            if (spatAt[0] > 0) {
                helper.assertTrue(!other.duet().on() && !(tick[0] > spatAt[0] + 1 && bug.duet().on()),
                        "it should leave shield bugs alone tonight, " + s.about());
            }
            if (spatAt[0] > 0 && stalkedAt[0] < 0 && (s.creeping() && s.distanceTo(c) < 3.0 || c.duet().on())) {
                stalkedAt[0] = tick[0];
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(spatAt[0] > 0, "the catch should play out, " + s.about());
            helper.assertTrue(rightedAt[0] > 0 && rightedAt[0] - spatAt[0] <= 2, "the bug should right itself at once, " + bug.about());
            helper.assertTrue(ranAt[0] > 0, "and run, " + bug.about());
            helper.assertTrue(stalkedAt[0] > 0, "the spider should go on to stalk the cricket, " + s.about() + "; " + c.about());
            SavannaMod.LOGGER.info("[spider hunt] the shield bug spat out at tick {}, righting itself at {}, running at {}; the cricket stalked at {}",
                    spatAt[0], rightedAt[0], ranAt[0], stalkedAt[0]);
        });
    }

    /**
     * The sun beetle's catch played out (the hunt plan's part E): the beetle dies in the spider's jaws and is carried in
     * them (held, its fangs' hold on it), eaten at the spider's home after {@link KingBaboonSpiderEntity#EAT_TICKS}, its
     * bolus left.
     */
    @GameTest(template = "arena", timeoutTicks = 2000, skyAccess = true)
    public static void aSunBeetleIsTakenCarriedAndEaten(GameTestHelper helper) {
        TestClock.still(helper, 20.0);
        WarthogBurrowTests.deepField(helper, 0, 0, 20, 20, 4);
        SunBeetleEntity b = SmallCreatureTests.creature(helper, SavannaEntities.SUN_BEETLE.get(), 10.5, FEET, 10.5);
        KingBaboonSpiderEntity s = SmallCreatureTests.creature(helper, SavannaEntities.KING_BABOON_SPIDER.get(), 6.5, FEET, 10.5);
        int[] tick = {0}, carriedAt = {-1}, eatenAt = {-1};
        helper.onEachTick(() -> {
            tick[0]++;
            if (tick[0] == 5) {
                helper.assertTrue(begin(s, b), "the sun beetle's catch should fit these two, " + s.about());
            }
            if (s.duet().on()) {
                helper.assertTrue(!b.flying(), "the beetle should never get away in its wings, " + b.about());
            }
            if (carriedAt[0] < 0 && s.carrying()) {
                carriedAt[0] = tick[0];
                helper.assertTrue(!b.isAlive() && b.held() && b.heldBy() == s, "the beetle should be dead in its jaws, " + b.about());
            }
            if (carriedAt[0] > 0 && eatenAt[0] < 0 && b.isRemoved()) {
                eatenAt[0] = tick[0];
                var balls = helper.getLevel().getEntitiesOfClass(RemainsEntity.class, s.getBoundingBox().inflate(0.5),
                        r -> r.kind() == RemainsEntity.Kind.BOLUS);
                helper.assertTrue(balls.size() == 1, "its bolus should be left at its jaws, " + balls);
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(carriedAt[0] > 0, "it should carry the beetle, " + s.about());
            helper.assertTrue(eatenAt[0] > 0 && eatenAt[0] - carriedAt[0] >= KingBaboonSpiderEntity.EAT_TICKS, "and eat it at its home, " + s.about());
        });
    }

    /**
     * The field cricket's catch played out (2026-12-18, the user: "make the spider catch the field cricket"): it is the
     * spider's prey, a singing male counts as unaware, it dies in the spider's jaws, is carried in them and eaten at the
     * spider's home, its bolus left.
     */
    @GameTest(template = "arena", timeoutTicks = 2000, skyAccess = true)
    public static void aFieldCricketIsTakenCarriedAndEaten(GameTestHelper helper) {
        TestClock.still(helper, 20.0);
        WarthogBurrowTests.deepField(helper, 0, 0, 20, 20, 4);
        com.antcolonies.savanna.animal.FieldCricketEntity c = SmallCreatureTests.creature(helper, SavannaEntities.FIELD_CRICKET.get(), 10.5, FEET, 10.5);
        KingBaboonSpiderEntity s = SmallCreatureTests.creature(helper, SavannaEntities.KING_BABOON_SPIDER.get(), 6.5, FEET, 10.5);
        int[] tick = {0}, carriedAt = {-1}, eatenAt = {-1};
        helper.onEachTick(() -> {
            tick[0]++;
            if (tick[0] == 5) {
                helper.assertTrue(begin(s, c), "the field cricket's catch should fit these two, " + s.about());
            }
            if (s.duet().on()) {
                helper.assertTrue(!c.singing(), "it should not sing in the spider's jaws, " + c.about());
            }
            if (carriedAt[0] < 0 && s.carrying()) {
                carriedAt[0] = tick[0];
                helper.assertTrue(!c.isAlive() && c.held() && c.heldBy() == s, "the cricket should be dead in its jaws, " + c.about());
            }
            if (carriedAt[0] > 0 && eatenAt[0] < 0 && c.isRemoved()) {
                eatenAt[0] = tick[0];
                var balls = helper.getLevel().getEntitiesOfClass(RemainsEntity.class, s.getBoundingBox().inflate(0.5),
                        r -> r.kind() == RemainsEntity.Kind.BOLUS);
                helper.assertTrue(balls.size() == 1, "its bolus should be left at its jaws, " + balls);
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(carriedAt[0] > 0, "it should carry the cricket, " + s.about());
            helper.assertTrue(eatenAt[0] > 0 && eatenAt[0] - carriedAt[0] >= KingBaboonSpiderEntity.EAT_TICKS, "and eat it at its home, " + s.about());
        });
    }
}

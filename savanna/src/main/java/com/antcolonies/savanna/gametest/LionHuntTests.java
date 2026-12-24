package com.antcolonies.savanna.gametest;

import java.util.ArrayList;
import java.util.List;

import com.antcolonies.animal.Sex;
import com.antcolonies.gametest.TestClock;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.BuffaloEntity;
import com.antcolonies.savanna.animal.BuffaloGoals;
import com.antcolonies.savanna.animal.HomeGroup;
import com.antcolonies.savanna.animal.LionEntity;
import com.antcolonies.savanna.animal.LionGoals;
import com.antcolonies.savanna.animal.LionHunt;
import com.antcolonies.savanna.animal.RemainsEntity;
import com.antcolonies.savanna.registry.SavannaEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Lion step 2, the hunt (2026-11-25, {@code docs/plans/lion-hunt.md}): buffalo calves, the carcass, the herd and lions, the
 * hunt and the feast. Category {@code land}.
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class LionHuntTests {
    static final int GROUND = 1, FEET = 2;

    // the scene kit is shared with the in-game camera (LionScenes, the Motion Studio, 2026-11-25)
    private static void field(GameTestHelper helper, int x0, int z0, int x1, int z1) {
        LionScenes.field(helper.getLevel(), helper.absolutePos(BlockPos.ZERO), x0, z0, x1, z1);
    }

    private static BuffaloEntity buffalo(GameTestHelper helper, double x, double z, float yaw, Sex sex, boolean young, BlockPos home) {
        return LionScenes.buffalo(helper.getLevel(), helper.absolutePos(BlockPos.ZERO), x, z, yaw, sex, young, home);
    }

    private static LionEntity lion(GameTestHelper helper, EntityType<LionEntity> type, double x, double z, BlockPos den, int sinceMeal) {
        return LionScenes.lion(helper.getLevel(), helper.absolutePos(BlockPos.ZERO), type, x, z, den, sinceMeal);
    }

    private static Vec3 rel(GameTestHelper helper, Vec3 abs) {
        return abs.subtract(helper.absoluteVec(Vec3.ZERO));
    }

    private static String at(GameTestHelper helper, net.minecraft.world.entity.Entity e) {
        Vec3 r = rel(helper, e.position());
        return String.format("(%.1f, %.1f, %.1f)", r.x, r.y, r.z);
    }

    @SuppressWarnings("unchecked")
    private static <T extends net.minecraft.world.entity.Entity> T reload(GameTestHelper helper, T e) {
        CompoundTag tag = e.saveWithoutId(new CompoundTag());
        T copy = (T) e.getType().create(helper.getLevel());
        copy.load(tag);
        return copy;
    }

    // --- calves --------------------------------------------------------------------------------------------------------

    /**
     * A grown cow with her herd's bull carries and gives birth: the calf is young, small, of her herd, at her side, its
     * health its size's share of a bull's; it keeps at her side as she walks.
     */
    @GameTest(template = "arena", timeoutTicks = 1400, skyAccess = true, batch = "lion_hunt_calf")
    public static void aCowWithHerBullCarriesAndHerCalfKeepsAtHerSide(GameTestHelper helper) {
        TestClock.still(helper, 8.0);
        field(helper, 0, 0, 64, 64);
        BlockPos home = helper.absolutePos(new BlockPos(32, GROUND, 32));
        BuffaloEntity bull = buffalo(helper, 28.5, 32.5, 0, Sex.MALE, false, home);
        BuffaloEntity cow = buffalo(helper, 34.5, 32.5, 0, Sex.FEMALE, false, home);
        BuffaloEntity[] calf = {null};
        boolean[] carried = {false};
        Vec3 walkTo = helper.absoluteVec(new Vec3(46.5, FEET, 44.5));
        helper.onEachTick(() -> {
            if (calf[0] != null) {
                cow.getMoveControl().setWantedPosition(walkTo.x, cow.getY(), walkTo.z, BuffaloEntity.TRAVEL);   // she walks off: it keeps at her side
            }
            if (calf[0] == null && cow.carrying() && cow.carryingLeft() > 40) {
                carried[0] = true;
                cow.setCarrying(40);                            // two game days are shortened to two seconds
            }
            if (calf[0] == null && carried[0] && !cow.carrying()) {
                for (BuffaloEntity b : helper.getLevel().getEntitiesOfClass(BuffaloEntity.class, cow.getBoundingBox().inflate(6.0), BuffaloEntity::isAlive)) {
                    if (cow.motherOf(b)) {
                        calf[0] = b;
                    }
                }
                helper.assertTrue(calf[0] != null, "no calf born; cow: " + cow.about() + "; bull: " + bull.about());
                helper.assertTrue(!calf[0].grownUp() && calf[0].getScale() < 0.5F && home.equals(calf[0].home()),
                        "the calf is not a small young one of her herd: " + calf[0].about());
                helper.assertTrue(Math.abs(calf[0].getMaxHealth() - 60.0 * calf[0].getScale()) < 1.0,
                        "the calf's health " + calf[0].getMaxHealth() + " is not its size's share (scale " + calf[0].getScale() + ")");
                cow.led = true;
            }
        });
        helper.runAtTickTime(1300, () -> {
            helper.assertTrue(calf[0] != null, "no calf born");
            double d = calf[0].distanceTo(cow);
            helper.assertTrue(HomeGroup.flat(cow.position(), walkTo.x, walkTo.z) < 3.0, "the cow did not walk off: at " + at(helper, cow));
            helper.assertTrue(d < 5.0, "the calf is " + String.format("%.1f", d) + " from its mother: " + calf[0].about()
                    + " at " + at(helper, calf[0]) + "; cow at " + at(helper, cow));
            helper.succeed();
        });
    }

    /** No breeding past the local limit: a cow among seven buffalo never carries. */
    @GameTest(template = "arena", timeoutTicks = 700, skyAccess = true, batch = "lion_hunt_calf")
    public static void aCowAmongSevenBuffaloNeverCarries(GameTestHelper helper) {
        TestClock.still(helper, 8.0);
        field(helper, 0, 0, 64, 64);
        BlockPos home = helper.absolutePos(new BlockPos(32, GROUND, 32));
        List<BuffaloEntity> herd = new ArrayList<>();
        herd.add(buffalo(helper, 32.5, 32.5, 0, Sex.MALE, false, home));
        for (int i = 0; i < 6; i++) {                       // all six cows within 16 of the bull: only the limit stops them
            double a = Math.toRadians(i * 60.0);
            herd.add(buffalo(helper, 32.5 + Math.cos(a) * 7.0, 32.5 + Math.sin(a) * 7.0, 0, Sex.FEMALE, false, home));
        }
        helper.runAtTickTime(650, () -> {
            for (BuffaloEntity b : herd) {
                helper.assertFalse(b.carrying(), "a cow carries with seven buffalo near: " + b.about());
            }
            helper.succeed();
        });
    }

    // --- the carcass ---------------------------------------------------------------------------------------------------

    /** A dead buffalo leaves a carcass of its size (38 bites times its size); bites eat it; it keeps through a save. */
    @GameTest(template = "arena", timeoutTicks = 200, skyAccess = true)
    public static void aDeadBuffaloLeavesACarcassEatenBiteByBite(GameTestHelper helper) {
        TestClock.still(helper, 8.0);
        field(helper, 0, 0, 24, 24);
        BlockPos home = helper.absolutePos(new BlockPos(12, GROUND, 12));
        BuffaloEntity cow = buffalo(helper, 12.5, 12.5, 0, Sex.FEMALE, false, home);
        cow.led = true;
        float size = cow.getScale();
        BlockPos den = helper.absolutePos(new BlockPos(2, GROUND, 2));
        LionEntity she = lion(helper, SavannaEntities.LIONESS.get(), 4.5, 4.5, den, 0);
        she.led = true;
        helper.runAtTickTime(5, () -> cow.hurt(helper.getLevel().damageSources().mobAttack(she), Float.MAX_VALUE));
        helper.runAtTickTime(80, () -> {
            List<RemainsEntity> found = helper.getLevel().getEntitiesOfClass(RemainsEntity.class, new AABB(helper.absolutePos(new BlockPos(12, GROUND, 12))).inflate(4),
                    r -> r.kind() == RemainsEntity.Kind.BUFFALO);
            helper.assertTrue(found.size() == 1, "no carcass (or " + found.size() + ")");
            RemainsEntity carcass = found.get(0);
            int full = Math.round(38 * size);
            helper.assertTrue(carcass.bitesLeft() == full && Math.abs(carcass.size() - size) < 0.01F && den.equals(carcass.killedBy()),
                    "the carcass has " + carcass.bitesLeft() + " bites (want " + full + "), size " + carcass.size() + ", killed by " + carcass.killedBy());
            carcass.bite(cow);
            carcass.bite(cow);
            helper.assertTrue(carcass.bitesLeft() == full - 2, "two bites took " + (full - carcass.bitesLeft()));
            RemainsEntity copy = reload(helper, carcass);
            helper.assertTrue(copy.kind() == RemainsEntity.Kind.BUFFALO && copy.bitesLeft() == full - 2 && den.equals(copy.killedBy()),
                    "the carcass did not keep through a save: " + copy.kind() + ", " + copy.bitesLeft() + ", " + copy.killedBy());
            helper.succeed();
        });
    }

    // --- the herd and lions --------------------------------------------------------------------------------------------

    /** A galloping lion sends a buffalo running away (FLEE), never at it; a hurt calf brings its mother's charge. */
    @GameTest(template = "arena", timeoutTicks = 400, skyAccess = true, batch = "lion_hunt_gallop")
    public static void aGallopingLionSendsTheHerdRunningAndAHurtCalfBringsItsMother(GameTestHelper helper) {
        TestClock.still(helper, 8.0);
        field(helper, 0, 0, 64, 64);
        BlockPos home = helper.absolutePos(new BlockPos(40, GROUND, 32));
        BuffaloEntity bull = buffalo(helper, 40.5, 40.5, 0, Sex.MALE, false, home);
        bull.led = true;
        BlockPos den = helper.absolutePos(new BlockPos(2, GROUND, 32));
        LionEntity she = lion(helper, SavannaEntities.LIONESS.get(), 20.5, 40.5, den, 0);
        she.led = true;
        double startX = bull.getX();
        boolean[] fled = {false}, panic = {false};
        helper.onEachTick(() -> {
            if (helper.getTick() < 60) {
                she.getMoveControl().setWantedPosition(bull.getX(), bull.getY(), bull.getZ(), LionEntity.GALLOP);
            }
            fled[0] |= bull.temper() == BuffaloGoals.Temper.FLEE && bull.temperOn() == she;
            // running from her it gallops on the flee clip (head high, ears back; Neon's batch 2), the screens told
            panic[0] |= bull.fleeing();
            if (helper.getTick() < 100) {
                helper.assertFalse(bull.temper() == BuffaloGoals.Temper.CHARGE, "the bull charged a lion it should run from: " + bull.about());
            }
        });
        helper.runAtTickTime(100, () -> {
            helper.assertTrue(fled[0] && bull.getX() - startX > 3.0, "the bull did not run from a galloping lion: moved "
                    + String.format("%.1f", bull.getX() - startX) + "; " + bull.about());
            helper.assertTrue(panic[0], "the bull ran from her without its flee clip: " + bull.about());
            // a hurt calf brings its mother's charge (another herd's: the bull far off)
            BlockPos home2 = helper.absolutePos(new BlockPos(50, GROUND, 8));
            BuffaloEntity cow = buffalo(helper, 50.5, 10.5, 0, Sex.FEMALE, false, home2);
            BuffaloEntity calf = buffalo(helper, 52.5, 10.5, 0, Sex.FEMALE, true, home2);
            cow.adopt(calf);
            cow.led = true;
            she.setPos(helper.absoluteVec(new Vec3(56.5, FEET, 10.5)));
            calf.hurt(helper.getLevel().damageSources().mobAttack(she), 1.0F);
            helper.runAfterDelay(40, () -> {
                helper.assertTrue(cow.temper() == BuffaloGoals.Temper.CHARGE && cow.temperOn() == she,
                        "the mother did not charge the lion that hurt her calf: " + cow.about());
                helper.succeed();
            });
        });
    }

    /**
     * A held cow pulls away from her holder and never turns on it (no spinning brawl), slowed; her herd's bull charges
     * the lioness; the lioness, hit by the bull, lets go.
     */
    @GameTest(template = "arena", timeoutTicks = 300, skyAccess = true, batch = "lion_hunt_gallop")
    public static void aHeldCowPullsAwayNeverAtHerHolderAndHerBullComes(GameTestHelper helper) {
        TestClock.still(helper, 8.0);
        field(helper, 0, 0, 64, 64);
        BlockPos home = helper.absolutePos(new BlockPos(32, GROUND, 32));
        BuffaloEntity bull = buffalo(helper, 24.5, 42.5, 0, Sex.MALE, false, home);
        BuffaloEntity cow = buffalo(helper, 32.5, 32.5, 0, Sex.FEMALE, false, home);
        cow.led = true;                                     // their days off: only their tempers
        bull.led = true;
        LionEntity she = lion(helper, SavannaEntities.LIONESS.get(), 32.5, 29.0, helper.absolutePos(new BlockPos(4, GROUND, 4)), 0);
        helper.runAtTickTime(2, () -> LionHunt.gripForTests(she, cow));
        int[] held = {0};
        boolean[] fled = {false}, bullCame = {false}, clung = {false};
        helper.onEachTick(() -> {
            if (helper.getTick() < 3) {
                return;
            }
            if (she.holding()) {
                held[0]++;
                // on a standing cow she rears on its haunch and clings (Neon's cling, 2026-11-29), never the old bite
                helper.assertFalse(she.doing() == LionEntity.BITE, "biting a standing cow, not clinging: " + she.about());
                clung[0] |= she.doing() == LionEntity.CLING;
                helper.assertFalse(cow.temper() == BuffaloGoals.Temper.CHARGE && cow.temperOn() == she,
                        "the held cow turned on her holder: " + cow.about());
                fled[0] |= cow.temper() == BuffaloGoals.Temper.FLEE;
                helper.assertTrue(she.distanceTo(cow) < 5.0, "holding from " + String.format("%.1f", she.distanceTo(cow)) + ": " + she.about());
            }
            bullCame[0] |= bull.temper() == BuffaloGoals.Temper.CHARGE && bull.temperOn() == she;
            if (held[0] >= 20 && fled[0] && bullCame[0] && clung[0]) {
                helper.succeed();
            }
        });
        helper.runAtTickTime(290, () -> helper.fail("held " + held[0] + " ticks, clung " + clung[0] + ", the cow pulled away " + fled[0]
                + ", the bull came " + bullCame[0] + "; she " + she.about() + "; cow " + cow.about() + "; bull " + bull.about()));
    }

    /**
     * A lioness hurt by a buffalo is never angry at it: she staggers on the spot ({@code hit_recoil}, 2026-11-29), then backs
     * off.
     */
    @GameTest(template = "arena", timeoutTicks = 200, skyAccess = true)
    public static void aLionessHurtByABuffaloBacksOffNeverAtIt(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        field(helper, 0, 0, 48, 48);
        BlockPos home = helper.absolutePos(new BlockPos(24, GROUND, 24));
        BuffaloEntity bull = buffalo(helper, 24.5, 24.5, 90, Sex.MALE, false, home);
        bull.led = true;
        BlockPos den = helper.absolutePos(new BlockPos(44, GROUND, 24));   // her den beyond the bull: her day takes her toward it
        LionEntity she = lion(helper, SavannaEntities.LIONESS.get(), 20.5, 24.5, den, 0);
        double startD = she.distanceTo(bull);
        Vec3[] hitAt = {null};
        helper.runAtTickTime(5, () -> {
            she.hurt(helper.getLevel().damageSources().mobAttack(bull), 2.0F);
            hitAt[0] = she.position();
            helper.assertTrue(she.doing() == LionEntity.HIT_RECOIL, "no stagger when horned: " + she.about());
        });
        helper.onEachTick(() -> {
            helper.assertFalse(she.temper() == LionGoals.Temper.ATTACK, "she turned on the buffalo: " + she.about());
            if (hitAt[0] != null && she.doing() == LionEntity.HIT_RECOIL) {
                // only the horn's knock moves her (Minecraft's push from the hit, about half a block), no run of her own
                double moved = Math.hypot(she.getX() - hitAt[0].x, she.getZ() - hitAt[0].z);
                helper.assertTrue(moved < 1.2, String.format("she ran %.2f while staggering (its clip in place): ", moved) + she.about());
            }
        });
        helper.runAtTickTime(60, () -> {
            helper.assertTrue(she.distanceTo(bull) > startD + 2.5, "she did not back off: " + String.format("%.1f", she.distanceTo(bull))
                    + " from it (was " + String.format("%.1f", startD) + "); " + she.about());
            helper.succeed();
        });
    }

    // --- the hold on the prey's body (the Motion Studio, phase 3, step 1) ---------------------------------------------

    /** A calf knocked down and lying, its days off, too tough to die in the test (the hold is what is looked at). */
    private static BuffaloEntity lyingCalf(GameTestHelper helper, double x, double z, float yaw) {
        BuffaloEntity calf = buffalo(helper, x, z, yaw, Sex.FEMALE, true, helper.absolutePos(new BlockPos((int) x, GROUND, (int) z)));
        calf.led = true;
        calf.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(400.0);
        calf.setHealth(400.0F);
        return calf;
    }

    /** Where a holder's jaw is at its bite (the world), from its spot table. */
    private static Vec3 jawAtBite(LionEntity she, BuffaloEntity prey) {
        var hold = LionHunt.holdOf(she, prey, she.holdSpot());
        return com.antcolonies.entity.body.Spots.world(new Vec3(hold.x(), hold.y(), hold.z()), she.position(), she.yBodyRot,
                she.getScale(), she.measures.drawAheadPx());
    }

    /**
     * A lioness holding a calf knocked down rides it on her spot (the Motion Studio, phase 3): every tick her jaw at her
     * pin's bite is on the calf's spot (flat), as the calf goes down and as it lies (BUGS 373: it was 0.4 to 1.0 blocks
     * off); her box is never pushed, so she keeps still while it lies still (BUGS 374: her feet skated); her pins bite.
     */
    @GameTest(template = "arena", timeoutTicks = 200, skyAccess = true)
    public static void aHolderRidesOnHerSpotHerJawOnItAndKeepsStill(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        field(helper, 0, 0, 48, 48);
        BuffaloEntity calf = lyingCalf(helper, 24.5, 24.5, 30.0F);
        LionEntity she = lion(helper, SavannaEntities.LIONESS.get(), 27.0, 22.0, helper.absolutePos(new BlockPos(4, GROUND, 4)), 0);
        int spot = BuffaloEntity.SPOTS.index("neck_left");
        helper.runAtTickTime(1, () -> calf.setDoing(BuffaloEntity.REST_DOWN));
        helper.runAtTickTime(2, () -> LionHunt.gripForTests(she, calf, "neck_left"));
        double[] worst = {0.0, 0.0};
        Vec3[] last = {null, null};
        float[] lastYaw = {0.0F};
        int[] still = {0};
        helper.onEachTick(() -> {
            if (helper.getTick() < 2 + 1 + LionEntity.BLEND + 2) {
                return;                                         // gripped, then settled over her blend
            }
            helper.assertTrue(she.getVehicle() == calf && she.holdSpot() == spot, "not riding the calf at its neck: " + she.about());
            helper.assertTrue(calf.held(), "the calf she rides does not count as held (it would be drawn turning its head and tilted)");
            Vec3 jaw = jawAtBite(she, calf), at = calf.spotAt(spot);
            worst[0] = Math.max(worst[0], Math.hypot(jaw.x - at.x, jaw.z - at.z));
            helper.assertTrue(worst[0] < 0.05, String.format("her jaw at her bite %.2f blocks off the calf's spot", worst[0]));
            if (calf.doing() == BuffaloEntity.REST && last[0] != null) {
                double calfMoved = calf.position().distanceTo(last[1]);
                float calfTurned = Math.abs(net.minecraft.util.Mth.wrapDegrees(calf.yBodyRot - lastYaw[0]));
                worst[1] = Math.max(worst[1], she.position().distanceTo(last[0]));
                still[0]++;
                helper.assertTrue(worst[1] < 0.01, String.format("she moved %.3f in a tick while the calf lay (the calf moved %.3f, "
                        + "turned %.1f degrees; her height %.2f, its %.2f)", worst[1], calfMoved, calfTurned,
                        she.getY() - last[0].y, calf.getY() - last[1].y));
            }
            last[0] = she.position();
            last[1] = calf.position();
            lastYaw[0] = calf.yBodyRot;
            if (still[0] >= 40 && calf.getHealth() < 400.0F - 13.0F) {
                helper.succeed();
            }
        });
        helper.runAtTickTime(190, () -> helper.fail("still " + still[0] + " ticks, the calf's health " + calf.getHealth() + "; she "
                + she.about() + "; calf " + calf.about()));
    }

    /**
     * A second lioness on a calf already held takes a free spot, not the first one's, and the two never stand in each
     * other (BUGS 377: three stood through each other round one calf).
     */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void aSecondHolderTakesAFreeSpotClearOfTheFirst(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        field(helper, 0, 0, 48, 48);
        BuffaloEntity calf = lyingCalf(helper, 24.5, 24.5, 0.0F);
        BlockPos den = helper.absolutePos(new BlockPos(4, GROUND, 4));
        LionEntity first = lion(helper, SavannaEntities.LIONESS.get(), 27.0, 26.0, den, 0);
        LionEntity second = lion(helper, SavannaEntities.LIONESS.get(), 27.5, 26.5, den, 0);   // nearest the same spot
        int taken = BuffaloEntity.SPOTS.index("neck_left");
        helper.runAtTickTime(1, () -> calf.setDoing(BuffaloEntity.REST));
        helper.runAtTickTime(2, () -> LionHunt.gripForTests(first, calf, "neck_left"));
        int[] got = {-1};
        helper.runAtTickTime(12, () -> {
            got[0] = LionHunt.freeSpot(second, calf);
            helper.assertTrue(got[0] >= 0 && got[0] != taken, "the second lioness's spot: " + got[0]);
            LionHunt.gripForTests(second, calf, BuffaloEntity.SPOTS.name(got[0]));
        });
        helper.runAtTickTime(30, () -> {
            helper.assertTrue(first.getVehicle() == calf && second.getVehicle() == calf && second.holdSpot() == got[0],
                    "not both holding: " + first.about() + "; " + second.about());
            helper.assertFalse(first.getBoundingBox().intersects(second.getBoundingBox()),
                    "the two holders stand in each other: " + at(helper, first) + " and " + at(helper, second));
            helper.succeed();
        });
    }

    // --- the strike carries itself (the Motion Studio, phase 3, step 4) --------------------------------------------------

    /** A calf standing, its days off, too tough to die in the test. */
    private static BuffaloEntity toughCalf(GameTestHelper helper, double x, double z, float yaw) {
        return lyingCalf(helper, x, z, yaw);                    // made standing; it lies only when knocked down
    }

    /** The most a strike's share of its travel grows in one tick (its fastest tick). */
    private static double fastestShare(com.antcolonies.entity.body.Spots.Strike strike) {
        double most = 0.0;
        for (int i = 1; i < strike.share().length; i++) {
            most = Math.max(most, strike.share()[i] - strike.share()[i - 1]);
        }
        return most;
    }

    /**
     * A leap from the stalk carries itself (BUGS 375: the move control slid her box 4 to 5 blocks while the clip leapt in
     * place): a lioness out of her leap's reach does not set off; one within it stands still through the coil, goes no
     * faster in a tick than her leap's own fastest tick, lands with her jaw on the calf's spot the tick the leap's travel
     * ends (having gone no farther than its reach), does not grip before the hit, and at the hit bites, knocks the calf
     * down and holds it, her jaw on its spot as it goes down.
     */
    @GameTest(template = "arena", timeoutTicks = 120, skyAccess = true)
    public static void aLeapCarriesItselfOntoItsSpotAndBites(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        field(helper, 0, 0, 48, 48);
        BuffaloEntity calf = toughCalf(helper, 24.5, 24.5, 0.0F);
        BlockPos den = helper.absolutePos(new BlockPos(4, GROUND, 4));
        LionEntity she = lion(helper, SavannaEntities.LIONESS.get(), 24.5, 21.0, den, 0);
        LionEntity far = lion(helper, SavannaEntities.LIONESS.get(), 31.5, 14.5, den, 0);
        var leap = she.spots().strike("stalk_leap_bite");
        double reach = leap.reach() * she.getScale() / 16.0;
        Vec3[] from = {null}, last = {null};
        int[] start = {-1};
        far.led = true;                                         // (its own hunt goal off: only the rule is asked)
        helper.runAtTickTime(2, () -> {
            helper.assertFalse(LionHunt.strikeForTests(far, calf, LionEntity.LEAP_BITE), "a leap set off from out of its reach: " + far.about());
            helper.assertTrue(LionHunt.strikeForTests(she, calf, LionEntity.LEAP_BITE), "no leap from within its reach: " + she.about());
            from[0] = she.position();
            last[0] = from[0];
            start[0] = (int) helper.getTick();
        });
        double fastest = fastestShare(leap) * reach + 0.01;
        helper.onEachTick(() -> {
            if (from[0] == null || helper.getTick() <= 2) {
                return;
            }
            int since = (int) helper.getTick() - start[0];      // ticks since it set off
            Vec3 now = she.position();
            double step = Math.hypot(now.x - last[0].x, now.z - last[0].z);
            last[0] = now;
            helper.assertTrue(she.getVehicle() == calf, "not on the calf through her strike: " + she.about());
            int hitAt = LionEntity.BLEND + leap.hit();
            if (since < LionEntity.BLEND + leap.ticks()) {
                helper.assertTrue(she.doing() == LionEntity.LEAP_BITE && she.clipTick() + LionEntity.BLEND == since,
                        "not in her leap on its clock " + since + " ticks after it set off: " + she.about());
            }
            if (since <= leap.setsOff()) {
                helper.assertTrue(step < 0.001, String.format("she moved %.3f in her coil (tick %d)", step, since));
            }
            helper.assertTrue(since > leap.landed() || step <= fastest,
                    String.format("she went %.3f in a tick, her leap's fastest %.3f (tick %d)", step, fastest, since));
            if (since < hitAt) {
                helper.assertTrue(calf.holders() == 0 && calf.getHealth() >= 400.0F, "gripped or bit before the hit: " + calf.about());
            }
            if (since >= leap.landed()) {
                Vec3 jaw = jawAtBite(she, calf), at = calf.spotAt(she.holdSpot());
                double off = Math.hypot(jaw.x - at.x, jaw.z - at.z);
                helper.assertTrue(off < 0.05, String.format("her jaw %.2f off the calf's spot %d ticks into her leap", off, since));
            }
            if (since == leap.landed()) {
                double gone = Math.hypot(now.x - from[0].x, now.z - from[0].z);
                helper.assertTrue(gone > 0.5 && gone <= reach + 0.01, String.format("she leapt %.2f, her reach %.2f", gone, reach));
                SavannaMod.LOGGER.info("[strike] the leap: {} blocks in {} ticks (its reach {}), landing {} ticks after it set off",
                        String.format("%.2f", gone), leap.landed() - leap.setsOff(), String.format("%.2f", reach), leap.landed());
            }
            if (since > hitAt) {
                helper.assertTrue(calf.getHealth() < 400.0F && calf.holders() == 1, "no bite or no grip at the hit: " + calf.about());
                helper.assertTrue(calf.doing() == BuffaloEntity.REST_DOWN || calf.doing() == BuffaloEntity.REST,
                        "the calf was not knocked down: " + calf.about());
            }
            if (since >= LionEntity.BLEND + leap.ticks()) {
                helper.succeed();
            }
        });
        helper.runAtTickTime(110, () -> helper.fail("the leap never played out: " + she.about() + "; calf " + calf.about()));
    }

    /**
     * A leap never steers in the air (the hunt film, 2026-11-26: one followed a fleeing calf for 5 blocks at twice its
     * clip's speed): the calf gone 3 blocks aside once she is off the ground, she lands where she aimed, no faster than
     * her clip, never bites, and lets go when her leap is over.
     */
    @GameTest(template = "arena", timeoutTicks = 120, skyAccess = true)
    public static void aLeapCannotSteerInTheAirAndMisses(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        field(helper, 0, 0, 48, 48);
        BuffaloEntity calf = toughCalf(helper, 24.5, 24.5, 0.0F);
        LionEntity she = lion(helper, SavannaEntities.LIONESS.get(), 24.5, 21.0, helper.absolutePos(new BlockPos(4, GROUND, 4)), 0);
        var leap = she.spots().strike("stalk_leap_bite");
        double reach = leap.reach() * she.getScale() / 16.0;
        double fastest = fastestShare(leap) * reach + 0.01;
        Vec3[] from = {null}, last = {null}, aimed = {null};
        int[] start = {-1};
        helper.runAtTickTime(2, () -> {
            helper.assertTrue(LionHunt.strikeForTests(she, calf, LionEntity.LEAP_BITE), "no leap from within its reach: " + she.about());
            from[0] = she.position();
            last[0] = from[0];
            start[0] = (int) helper.getTick();
        });
        helper.onEachTick(() -> {
            if (from[0] == null || helper.getTick() <= 2) {
                return;
            }
            int since = (int) helper.getTick() - start[0];
            Vec3 now = she.position();
            double step = Math.hypot(now.x - last[0].x, now.z - last[0].z);
            last[0] = now;
            if (since == leap.setsOff() + 2) {                  // off the ground: the calf is suddenly elsewhere
                aimed[0] = LionHunt.placeForTests(she, calf);
                calf.setPos(calf.getX() + 3.0, calf.getY(), calf.getZ());
            }
            if (since <= leap.landed()) {
                helper.assertTrue(step <= fastest, String.format("she went %.3f in a tick, her leap's fastest %.3f (tick %d)", step, fastest, since));
            }
            if (since == leap.landed()) {
                double off = Math.hypot(now.x - aimed[0].x, now.z - aimed[0].z);
                helper.assertTrue(off < 0.05, String.format("she landed %.2f from where she aimed, steering after the calf", off));
            }
            if (since < LionEntity.BLEND + leap.ticks()) {
                helper.assertTrue(calf.getHealth() >= 400.0F && she.doing() == LionEntity.LEAP_BITE,
                        "a bite or a hold from a leap that missed: " + she.about() + "; calf " + calf.about());
            } else {
                // her leap over: no pin (she let go; in her own fight she may well strike again at once, the calf still near)
                helper.assertTrue(she.doing() != LionEntity.PIN, "pinning after a miss: " + she.about());
                if (since >= LionEntity.BLEND + leap.ticks() + 3) {
                    helper.succeed();
                }
            }
        });
        helper.runAtTickTime(110, () -> helper.fail("the leap never played out: " + she.about() + "; calf " + calf.about()));
    }

    /**
     * The smack out of a gallop carries itself onto a cow walking away: on the move from its first tick (a running leap,
     * not a dead stop), never going back, it lands with her jaw on the cow's spot the tick its travel ends however far
     * the cow walked meanwhile, and grips from its hit.
     */
    @GameTest(template = "arena", timeoutTicks = 120, skyAccess = true)
    public static void aSmackOutOfAGallopLandsOnAWalkingCow(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        field(helper, 0, 0, 48, 48);
        BuffaloEntity cow = toughCow(helper, 24.5, 18.5, 0.0F);
        // (half a block nearer since the cling, 2026-11-29: its place at the haunch is 0.42 nearer the cow than the bite's)
        LionEntity she = lion(helper, SavannaEntities.LIONESS.get(), 24.5, 14.0, helper.absolutePos(new BlockPos(4, GROUND, 4)), 0);
        var smack = she.spots().strike("jump_smack");
        Vec3[] from = {null}, last = {null}, cowFrom = {null};
        int[] start = {-1};
        helper.onEachTick(() -> {
            if (cow.isAlive()) {
                cow.getMoveControl().setWantedPosition(cow.getX(), cow.getY(), cow.getZ() + 4.0, 1.0);   // walking on, south
            }
            int t = (int) helper.getTick();
            if (from[0] == null) {
                if (t >= 10 && LionHunt.strikeForTests(she, cow, LionEntity.JUMP_SMACK)) {
                    from[0] = she.position();
                    last[0] = from[0];
                    cowFrom[0] = cow.position();
                    start[0] = t;
                }
                helper.assertTrue(t < 40, "no smack set off on the walking cow: " + she.about() + " at " + at(helper, she)
                        + "; cow at " + at(helper, cow));
                return;
            }
            int since = t - start[0];
            Vec3 now = she.position();
            double dz = now.z - last[0].z;
            last[0] = now;
            helper.assertTrue(she.getVehicle() == cow, "not on the cow through her strike: " + she.about());
            int hitAt = LionEntity.BLEND + smack.hit();
            if (since < LionEntity.BLEND + smack.ticks()) {
                helper.assertTrue(she.doing() == LionEntity.JUMP_SMACK && she.clipTick() + LionEntity.BLEND == since,
                        "not in her smack on its clock " + since + " ticks after it set off: " + she.about());
            }
            if (since >= 1 && since <= LionEntity.BLEND) {
                helper.assertTrue(dz > 0.1, String.format("not on the move as it set off: %.3f a tick (tick %d)", dz, since));
            }
            helper.assertTrue(since > smack.landed() || dz > -0.01, String.format("she went back %.3f (tick %d)", dz, since));
            if (since < hitAt) {
                helper.assertTrue(cow.holders() == 0, "gripped before the hit: " + cow.about());
            }
            if (since >= smack.landed()) {
                Vec3 jaw = jawAtBite(she, cow), at = cow.spotAt(she.holdSpot());
                double off = Math.hypot(jaw.x - at.x, jaw.z - at.z);
                helper.assertTrue(off < 0.05, String.format("her jaw %.2f off the cow's spot %d ticks into her smack (the cow walked %.2f)",
                        off, since, cow.position().distanceTo(cowFrom[0])));
            }
            if (since > hitAt) {
                helper.assertTrue(cow.getHealth() < 400.0F && cow.holders() == 1, "no bite or no grip at the hit: " + cow.about());
            }
            if (since == smack.landed()) {
                SavannaMod.LOGGER.info("[strike] the smack: {} blocks in {} ticks, the cow walking {} meanwhile (its reach {})",
                        String.format("%.2f", Math.hypot(now.x - from[0].x, now.z - from[0].z)), smack.landed(),
                        String.format("%.2f", cow.position().distanceTo(cowFrom[0])), String.format("%.2f", smack.reach() * she.getScale() / 16.0));
            }
            if (since >= LionEntity.BLEND + smack.ticks()) {
                helper.assertTrue(cow.position().distanceTo(cowFrom[0]) > 0.5, "the cow never walked on: " + cow.about());
                helper.succeed();
            }
        });
        helper.runAtTickTime(110, () -> helper.fail("the smack never played out: " + she.about() + "; cow " + cow.about()));
    }

    // --- the cow brought down (the Motion Studio, phase 3, step 3) ------------------------------------------------------

    /** A grown cow, its days off, too tough to die in the test unless killed on purpose. */
    private static BuffaloEntity toughCow(GameTestHelper helper, double x, double z, float yaw) {
        BuffaloEntity cow = buffalo(helper, x, z, yaw, Sex.FEMALE, false, helper.absolutePos(new BlockPos((int) x, GROUND, (int) z)));
        cow.led = true;
        cow.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(400.0);
        cow.setHealth(400.0F);
        return cow;
    }

    /**
     * Two lionesses holding a cow bring it down: it goes down under them (held_sink, then held_down) and they go down with
     * it on its clock (hold_sink a tick ahead of its held_sink: their blends are 4 and 5 ticks), never moving from their
     * places (every hold keeps her jaw at the same reach), their jaws on its spots every tick; held down, their clamps
     * bite. One let go, it gets up (rest_up).
     */
    @GameTest(template = "arena", timeoutTicks = 260, skyAccess = true)
    public static void twoLionessesBringACowDownAndGoDownWithItOnItsClock(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        field(helper, 0, 0, 48, 48);
        BuffaloEntity cow = toughCow(helper, 24.5, 24.5, 30.0F);
        BlockPos den = helper.absolutePos(new BlockPos(4, GROUND, 4));
        LionEntity[] both = {lion(helper, SavannaEntities.LIONESS.get(), 25.0, 21.0, den, 0),
                lion(helper, SavannaEntities.LIONESS.get(), 27.5, 27.0, den, 0)};
        helper.runAtTickTime(2, () -> {
            LionHunt.gripForTests(both[0], cow, "rump");
            LionHunt.gripForTests(both[1], cow, "neck_left");
        });
        int lead = BuffaloEntity.BLEND - LionEntity.BLEND;
        Vec3[] placed = {null, null};
        double[] worst = {0.0, 0.0};
        int[] sink = {0}, down = {0}, freedAt = {-1};
        helper.onEachTick(() -> {
            int t = (int) helper.getTick();
            if (t < 12) {
                return;                                         // gripped, settled over her blend
            }
            byte d = cow.doing();
            if (freedAt[0] < 0) {
                for (int i = 0; i < 2; i++) {
                    LionEntity she = both[i];
                    helper.assertTrue(she.getVehicle() == cow, "not riding the cow: " + she.about());
                    Vec3 jaw = jawAtBite(she, cow), at = cow.spotAt(she.holdSpot());
                    worst[0] = Math.max(worst[0], Math.hypot(jaw.x - at.x, jaw.z - at.z));
                    helper.assertTrue(worst[0] < 0.05, String.format("her jaw at her bite %.2f blocks off its spot", worst[0]));
                    if (placed[i] == null) {
                        placed[i] = she.position();
                    }
                    worst[1] = Math.max(worst[1], Math.hypot(she.getX() - placed[i].x, she.getZ() - placed[i].z));
                    helper.assertTrue(worst[1] < 0.08, String.format("she moved %.3f blocks from her place while it went down: %s",
                            worst[1], she.about()));
                    if (d == BuffaloEntity.HELD_SINK) {
                        helper.assertTrue(she.doing() == LionEntity.HOLD_SINK && she.clipTick() == cow.clipTick() + lead,
                                "not on the cow's clock: her clip tick " + she.clipTick() + ", its " + cow.clipTick() + "; " + she.about());
                    } else if (d == BuffaloEntity.HELD_DOWN) {
                        helper.assertTrue(she.doing() == LionEntity.HOLD_DOWN, "not holding it down: " + she.about());
                    }
                }
                sink[0] += d == BuffaloEntity.HELD_SINK ? 1 : 0;
                down[0] += d == BuffaloEntity.HELD_DOWN ? 1 : 0;
                if (down[0] >= 60 && sink[0] >= 30 && cow.getHealth() < 400.0F - 13.0F) {
                    freedAt[0] = t;
                    LionHunt.letGoForTests(both[1]);
                }
            } else if (t > freedAt[0] + 2) {
                helper.assertFalse(both[1].isPassenger(), "the one let go still rides: " + both[1].about());
                if (d == BuffaloEntity.REST_UP) {
                    helper.succeed();
                }
            }
        });
        helper.runAtTickTime(250, () -> helper.fail("went down " + sink[0] + " ticks, held down " + down[0] + ", freed at " + freedAt[0]
                + ", its health " + cow.getHealth() + "; cow " + cow.about() + "; " + both[0].about() + "; " + both[1].about()));
    }

    /**
     * A cow held down that dies dies where it lies (death_down, not death: it does not stand up first) and its holders let
     * go as it dies (they are placed on its spots only while it lives). A pinned calf that dies dies lying down too.
     */
    @GameTest(template = "arena", timeoutTicks = 200, skyAccess = true)
    public static void aBuffaloHeldDownDiesWhereItLiesAndItsHoldersLetGo(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        field(helper, 0, 0, 48, 48);
        BuffaloEntity cow = toughCow(helper, 16.5, 24.5, 0.0F);
        BuffaloEntity calf = lyingCalf(helper, 34.5, 24.5, 0.0F);
        BlockPos den = helper.absolutePos(new BlockPos(4, GROUND, 4));
        LionEntity a = lion(helper, SavannaEntities.LIONESS.get(), 16.5, 21.0, den, 0);
        LionEntity b = lion(helper, SavannaEntities.LIONESS.get(), 19.5, 26.0, den, 0);
        LionEntity c = lion(helper, SavannaEntities.LIONESS.get(), 37.0, 24.5, den, 0);
        helper.runAtTickTime(1, () -> calf.setDoing(BuffaloEntity.REST_DOWN));
        helper.runAtTickTime(2, () -> {
            LionHunt.gripForTests(a, cow, "rump");
            LionHunt.gripForTests(b, cow, "flank_left");
            LionHunt.gripForTests(c, calf, "neck_left");
        });
        int[] killedAt = {-1};
        helper.onEachTick(() -> {
            int t = (int) helper.getTick();
            if (killedAt[0] < 0) {
                if (cow.doing() == BuffaloEntity.HELD_DOWN && calf.doing() == BuffaloEntity.REST && c.isPassenger()) {
                    killedAt[0] = t;
                    cow.hurt(cow.damageSources().generic(), 1000.0F);
                    calf.hurt(calf.damageSources().generic(), 1000.0F);
                }
                return;
            }
            helper.assertTrue(cow.isDeadOrDying() && "death_down".equals(cow.clipName()), "the cow dies standing up first: " + cow.clipName());
            helper.assertTrue(calf.isDeadOrDying() && "death_down".equals(calf.clipName()), "the calf dies standing up first: " + calf.clipName());
            if (t >= killedAt[0] + 2) {
                for (LionEntity she : new LionEntity[] {a, b, c}) {
                    helper.assertFalse(she.isPassenger(), "still riding its kill as it dies: " + she.about());
                }
                helper.succeed();
            }
        });
        helper.runAtTickTime(190, () -> helper.fail("never held down and pinned: cow " + cow.about() + "; calf " + calf.about()));
    }

    /**
     * The feast bench's scene ({@code LionScenes.feast}, filmed by {@code tools/film/feast_bench.film}; the Motion Studio,
     * the new phase 2): a hungry lioness goes to her feeding spot on a carcass and lies down straight into the feed
     * (never a rest or calm tick between: BUGS 376; only getting up may turn it back), and a cow leaning on her as she
     * feeds never shoves her off her place (the framework's {@code Placement}: a cow shoved a lying feeder 0.05 blocks a
     * tick before).
     */
    @GameTest(template = "arena", timeoutTicks = 700, skyAccess = true)
    public static void aLionessLiesDownIntoTheFeedAndALeaningCowNeverShovesHer(GameTestHelper helper) {
        TestClock.still(helper, 20.0);
        LionScenes.Feast scene = LionScenes.feast(helper.getLevel(), helper.absolutePos(BlockPos.ZERO));
        LionEntity she = scene.lioness();
        byte[] was = {LionEntity.CALM};
        int[] fed = {0};
        net.minecraft.world.entity.animal.Cow[] cow = {null};
        helper.onEachTick(() -> {
            byte d = she.doing();
            helper.assertFalse(was[0] == LionEntity.REST_DOWN && d != LionEntity.REST_DOWN && d != LionEntity.FEED && d != LionEntity.REST_UP,
                    "lying down at her spot went on into doing " + d + ", not the feed: " + she.about());
            was[0] = d;
            if (d != LionEntity.FEED) {
                return;
            }
            if (cow[0] == null) {
                cow[0] = EntityType.COW.create(helper.getLevel());
                cow[0].setNoAi(true);
                cow[0].moveTo(she.getX(), she.getY(), she.getZ(), 0.0F, 0.0F);
                helper.getLevel().addFreshEntity(cow[0]);
            }
            // the cow leans on her from her side, inside her box, every tick
            float yaw = she.yBodyRot * net.minecraft.util.Mth.DEG_TO_RAD;
            cow[0].setPos(she.getX() + net.minecraft.util.Mth.cos(yaw) * 0.6, she.getY(), she.getZ() + net.minecraft.util.Mth.sin(yaw) * 0.6);
            double off = LionHunt.feedOffForTests(she);
            helper.assertTrue(off >= 0 && off < 0.05, "feeding off her place by " + off + " (" + LionHunt.feedOffAbout(she)
                    + ") with the cow leaning on her: " + she.about());
            if (++fed[0] >= 60) {
                helper.succeed();
            }
        });
        helper.runAtTickTime(680, () -> helper.fail("she never fed 60 ticks: " + she.about() + " at " + at(helper, she)));
    }

    // --- the hunt rework (2026-11-28; the user's notes through Neon, docs/plans/lion-hunt.md, "The hunt rework") ----------

    /**
     * A buffalo's sight (the one rule, {@code BuffaloEntity.seesLion}): a lioness creeping in its view is seen within 12,
     * behind it never; in tall grass only within 6; one frozen flat right in front of its face on short grass is seen within
     * 6, behind it or in tall grass never; lying, it sees none.
     */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void aBuffaloSeesACrouchedLionOnlyInItsViewAndAFrozenOneOnlyNearInTheOpen(GameTestHelper helper) {
        TestClock.still(helper, 20.0);
        field(helper, 0, 0, 64, 64);
        BlockPos home = helper.absolutePos(new BlockPos(32, GROUND, 32));
        BuffaloEntity cow = buffalo(helper, 32.5, 32.5, 90, Sex.FEMALE, false, home);   // facing west (-x)
        cow.led = true;
        LionEntity she = lion(helper, SavannaEntities.LIONESS.get(), 20.5, 20.5, helper.absolutePos(new BlockPos(4, GROUND, 4)), 0);
        she.led = true;
        for (int[] c : new int[][] {{28, 33}, {22, 33}}) {          // tall grass 4 and 10 in front of her face
            BlockPos lower = helper.absolutePos(new BlockPos(c[0], FEET, c[1]));
            helper.getLevel().setBlock(lower, net.minecraft.world.level.block.Blocks.TALL_GRASS.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.DoublePlantBlock.HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER), 2);
            helper.getLevel().setBlock(lower.above(), net.minecraft.world.level.block.Blocks.TALL_GRASS.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.DoublePlantBlock.HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER), 2);
        }
        helper.runAtTickTime(5, () -> {
            Object[][] cases = {
                    // x, z, doing, seen, what
                    {27.5, 32.5, LionEntity.FREEZE, true, "frozen 5 in front on short grass"},
                    {37.5, 32.5, LionEntity.FREEZE, false, "frozen 5 behind"},
                    {28.5, 33.5, LionEntity.FREEZE, false, "frozen 4 in front in tall grass"},
                    {24.5, 32.5, LionEntity.FREEZE, false, "frozen 8 in front on short grass"},
                    {22.5, 32.5, LionEntity.STALK, true, "creeping 10 in front"},
                    {32.5, 22.5, LionEntity.STALK, true, "creeping 10 to her side"},
                    {42.5, 32.5, LionEntity.STALK, false, "creeping 10 behind"},
                    {22.5, 33.5, LionEntity.STALK, false, "creeping 10 in front in tall grass"},
                    {28.5, 33.5, LionEntity.STALK, true, "creeping 4 in front in tall grass"},
            };
            for (Object[] c : cases) {
                cow.setYRot(90.0F);
                cow.yBodyRot = 90.0F;
                cow.yHeadRot = 90.0F;
                cow.setDoing(BuffaloEntity.CALM);                   // her head up
                she.setPos(helper.absoluteVec(new Vec3((double) c[0], FEET, (double) c[1])));
                LionHunt.poseForTests(she, (byte) c[2]);
                boolean seen = cow.seesLion(she);
                helper.assertTrue(seen == (boolean) c[3], "a lioness " + c[4] + " is " + (seen ? "" : "not ") + "seen (in her view "
                        + cow.inView(she) + ", in cover " + BuffaloEntity.inCover(she) + ", " + String.format("%.1f", cow.distanceTo(she)) + " off)");
            }
            cow.setDoing(BuffaloEntity.REST);
            she.setPos(helper.absoluteVec(new Vec3(26.5, FEET, 32.5)));
            LionHunt.poseForTests(she, LionEntity.STALK);
            helper.assertFalse(cow.seesLion(she), "a lying buffalo saw a lioness creeping 6 in front");
            helper.succeed();
        });
    }

    /**
     * A lion on a calf (leaping onto it or holding it) brings its mother at once, before any bite (she stood and stared
     * through three seconds of leaps before); with the calf dead she never stands her ground among the lions: she trots
     * off till none is within 16.
     */
    @GameTest(template = "arena", timeoutTicks = 500, skyAccess = true)
    public static void aLionOnACalfBringsItsMotherAtOnceAndHerFightEndsInARetreat(GameTestHelper helper) {
        TestClock.still(helper, 20.0);
        field(helper, 0, 0, 64, 64);
        BlockPos home = helper.absolutePos(new BlockPos(32, GROUND, 32));
        BuffaloEntity cow = buffalo(helper, 32.5, 30.5, 90, Sex.FEMALE, false, home);
        cow.led = true;
        BuffaloEntity calf = buffalo(helper, 32.5, 32.5, 90, Sex.FEMALE, true, home);
        calf.led = true;
        cow.adopt(calf);
        LionEntity she = lion(helper, SavannaEntities.LIONESS.get(), 33.5, 34.5, helper.absolutePos(new BlockPos(4, GROUND, 4)), 0);
        she.led = true;
        boolean[] charged = {false}, retreated = {false}, lookedBack = {false};
        // the calf is drawn with its own model and held at its own spots (Neon's batch 2, 2026-11-29: hornless, long-legged)
        helper.assertTrue(BuffaloEntity.calfBody(calf.getScale()) && !BuffaloEntity.calfBody(cow.getScale())
                && BuffaloEntity.spotsFor(calf.getScale()) == BuffaloEntity.CALF_SPOTS
                && BuffaloEntity.spotsFor(cow.getScale()) == BuffaloEntity.SPOTS, "a calf of size " + calf.getScale()
                + " is not drawn and held as a calf, or its mother of size " + cow.getScale() + " is");
        helper.runAtTickTime(5, () -> {
            LionHunt.gripForTests(she, calf);
            helper.assertTrue(she.startRiding(calf, true), "the lioness could not get on the calf");
        });
        helper.onEachTick(() -> {
            long t = helper.getTick();
            if (t > 5 && t <= 15 && cow.temper() == BuffaloGoals.Temper.CHARGE && cow.temperOn() == she) {
                helper.assertTrue(calf.getHealth() >= calf.getMaxHealth(), "the calf was hurt before its mother came: " + calf.about());
                charged[0] = true;
            }
            if (t == 16) {
                helper.assertTrue(charged[0], "the mother did not charge within half a second of the lioness getting on her calf: " + cow.about());
                calf.kill();                                    // the calf dies under the lioness
            }
            if (t > 16) {
                helper.assertFalse(cow.temper() == BuffaloGoals.Temper.CALM, "the mother stood her ground among the lions: " + cow.about());
                retreated[0] |= cow.temper() == BuffaloGoals.Temper.RETREAT;
                lookedBack[0] |= cow.doing() == BuffaloEntity.RETREAT_LOOKBACK;     // a look back at her as she trots off
                if (retreated[0] && cow.temper() == BuffaloGoals.Temper.NONE) {
                    double off = HomeGroup.flat(cow.position(), she.getX(), she.getZ());
                    helper.assertTrue(off >= 15.0, "her retreat ended " + String.format("%.1f", off) + " from the lioness: " + cow.about());
                    helper.assertTrue(lookedBack[0], "she trotted off from the lioness without a look back: " + cow.about());
                    helper.succeed();
                }
            }
        });
        helper.runAtTickTime(480, () -> helper.fail("charged " + charged[0] + ", retreated " + retreated[0] + ", looked back " + lookedBack[0]
                + "; cow " + cow.about() + " at " + at(helper, cow)
                + "; lioness at " + at(helper, she)));
    }

    /**
     * No herd is spared, but horns are weighed (real hunger, 2026-12-23): of a herd of three healthy grown, one hungry
     * lioness alone takes none; two together, at noon, go for a cow, not the bull.
     */
    @GameTest(template = "arena", timeoutTicks = 700, skyAccess = true, batch = "lion_hunt_none")
    public static void aSmallHerdOfGrownIsHuntedByTwoNotByOne(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        field(helper, 0, 0, 64, 64);
        BlockPos den = helper.absolutePos(new BlockPos(6, GROUND, 20));
        BlockPos home = helper.absolutePos(new BlockPos(50, GROUND, 20));
        buffalo(helper, 50.5, 18.5, 90, Sex.MALE, false, home);
        buffalo(helper, 50.5, 22.5, 90, Sex.FEMALE, false, home);
        buffalo(helper, 46.5, 20.5, 90, Sex.FEMALE, false, home);
        LionEntity hungry = lion(helper, SavannaEntities.LIONESS.get(), 8.5, 20.5, den, LionHunt.HUNGRY);
        helper.onEachTick(() -> {
            if (helper.getTick() < 300) {
                helper.assertTrue(hungry.huntStage() == LionHunt.Stage.NONE, "alone she hunts a herd of three grown: " + hungry.about());
            } else if (helper.getTick() == 300) {
                lion(helper, SavannaEntities.LIONESS.get(), 8.5, 24.5, den, LionHunt.HUNGRY);
            }
            BuffaloEntity prey = hungry.huntPrey();
            if (prey != null) {
                helper.assertTrue(!prey.life().isMale(), "they are after the bull");
                helper.succeed();
            }
        });
        helper.runAtTickTime(650, () -> helper.fail("two never began a hunt: " + hungry.about()));
    }

    /**
     * Real hunger (2026-12-23): at noon, with nothing near, a hungry pride's lionesses set out for impala over 80 blocks off,
     * near enough for their own hunt; the male stays. A fed pride beside them never stirs.
     */
    @GameTest(template = "arena", timeoutTicks = 1600, skyAccess = true, batch = "lion_seek")
    public static void aHungryPrideAtNoonSetsOutForPreyFarOff(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        field(helper, 0, 0, 64, 64);
        BlockPos den = helper.absolutePos(new BlockPos(4, GROUND, 4));
        com.antcolonies.savanna.animal.ImpalaEntity far = ImpalaTests.impala(helper, 62.5, 62.5, Sex.FEMALE, false, new BlockPos(62, FEET, 62));
        far.led = true;                                         // (it stands)
        LionEntity she = lion(helper, SavannaEntities.LIONESS.get(), 3.5, 3.5, den, LionHunt.HUNGRY);
        LionEntity second = lion(helper, SavannaEntities.LIONESS.get(), 3.5, 6.5, den, LionHunt.HUNGRY);
        LionEntity male = lion(helper, SavannaEntities.LION.get(), 6.5, 3.5, den, LionHunt.HUNGRY);
        LionEntity fed = lion(helper, SavannaEntities.LIONESS.get(), 3.5, 20.5, helper.absolutePos(new BlockPos(4, GROUND, 20)), 100);
        helper.assertTrue(she.distanceTo(far) > 80.0, "only " + she.distanceTo(far) + " off");
        boolean[] out = {false, false, false};
        helper.onEachTick(() -> {
            out[0] |= she.seeksForTests() == far || second.seeksForTests() == far;
            out[1] |= she.huntStage() == LionHunt.Stage.SEEK && second.huntStage() == LionHunt.Stage.SEEK;
            out[2] |= (she.ambushCreepForTests() || second.ambushCreepForTests()) && she.distanceTo(second) < 30.0;
            helper.assertTrue(fed.huntStage() == LionHunt.Stage.NONE && male.huntStage() != LionHunt.Stage.SEEK,
                    "out too: " + fed.about() + "; " + male.about());
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(out[0] && out[1], "one leads " + out[0] + ", both out " + out[1] + "; " + she.about() + "; " + second.about());
            helper.assertTrue(out[2], "no hunt with the other near: " + she.about() + "; " + second.about());
        });
    }

    /** Its stomach, and the rest after a try, survive a save; a lion saved before the stomach is hungry, not starving. */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void aLionsHungerSurvivesASave(GameTestHelper helper) {
        field(helper, 0, 0, 12, 12);
        LionEntity she = lion(helper, SavannaEntities.LIONESS.get(), 6.5, 6.5, helper.absolutePos(new BlockPos(6, GROUND, 6)), 24000);
        helper.assertTrue(she.hunger() == com.antcolonies.savanna.animal.Hunger.Mood.PECKISH, "half full is not peckish: " + she.about());
        net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
        she.saveWithoutId(tag);
        LionEntity again = SavannaEntities.LIONESS.get().create(helper.getLevel());
        again.load(tag);
        helper.assertTrue(Math.abs(again.food() - she.food()) < 0.001F, "saved " + she.food() + ", loaded " + again.food());
        tag.remove("Food");
        tag.remove("FoodAt");
        tag.putInt("SinceMeal", 190000);
        LionEntity old = SavannaEntities.LIONESS.get().create(helper.getLevel());
        old.load(tag);
        helper.assertTrue(old.hunger() == com.antcolonies.savanna.animal.Hunger.Mood.HUNGRY, "one of before loads " + old.about());
        helper.succeed();
    }

    /**
     * BUGS 694: a hungry lioness passes over the near herd of three grown for the calf of a herd farther off, and her hunt,
     * begun just before 7:00, goes on past it to its own end. A fed one of another pride does not hunt the same herds.
     */
    @GameTest(template = "arena", timeoutTicks = 700, skyAccess = true, batch = "lion_hunt_late")
    public static void aHuntBegunAtDawnGoesOnPastSevenAtTheHerdWithACalf(GameTestHelper helper) {
        TestClock.moving(helper, 6.9);
        field(helper, 0, 0, 64, 64);
        BlockPos den = helper.absolutePos(new BlockPos(6, GROUND, 32));
        BlockPos near = helper.absolutePos(new BlockPos(28, GROUND, 8)), far = helper.absolutePos(new BlockPos(56, GROUND, 52));
        buffalo(helper, 28.5, 8.5, 90, Sex.MALE, false, near);
        buffalo(helper, 28.5, 12.5, 90, Sex.FEMALE, false, near);
        buffalo(helper, 24.5, 8.5, 90, Sex.FEMALE, false, near);
        BuffaloEntity cow = buffalo(helper, 56.5, 52.5, 90, Sex.FEMALE, false, far);
        BuffaloEntity calf = buffalo(helper, 56.5, 55.5, 90, Sex.FEMALE, true, far);
        cow.adopt(calf);
        LionEntity lioness = lion(helper, SavannaEntities.LIONESS.get(), 8.5, 32.5, den, LionHunt.HUNGRY);
        LionEntity fed = lion(helper, SavannaEntities.LIONESS.get(), 8.5, 58.5, helper.absolutePos(new BlockPos(6, GROUND, 58)), 100);
        helper.onEachTick(() -> helper.assertTrue(fed.huntStage() == LionHunt.Stage.NONE, "a fed lioness hunts: " + fed.about()));
        helper.runAtTickTime(60, () -> helper.assertTrue(lioness.huntPrey() == calf, "not after the calf: " + lioness.about()));
        helper.runAtTickTime(200, () -> {                       // 7:06
            helper.assertTrue(lioness.huntPrey() == calf && lioness.huntStage() != LionHunt.Stage.NONE && lioness.huntStage() != LionHunt.Stage.WAIT,
                    "her hunt ended with its hour: " + lioness.about());
            helper.succeed();
        });
    }

    /**
     * The wildlife count of 2026-12-21: a lioness half inside a raisin bush (leapt or knocked there), more bushes close by,
     * stood there for five days: its blocks are walls to routes, and she is two squares wide. She walks out.
     */
    @GameTest(template = "arena", timeoutTicks = 500, skyAccess = true)
    public static void aLionessKnockedIntoARaisinBushWalksOut(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        field(helper, 0, 0, 48, 48);
        for (int[] at : new int[][] {{22, 21}, {26, 22}, {25, 25}, {25, 29}}) {     // (as they stood round her in that world)
            com.antcolonies.savanna.block.bush.RaisinBushBlock.plant(helper.getLevel(), helper.absolutePos(new BlockPos(at[0], FEET, at[1])),
                    com.antcolonies.savanna.registry.RaisinBushBlocks.RAISIN_BUSH.get().defaultBlockState());
        }
        LionEntity she = lion(helper, SavannaEntities.LIONESS.get(), 24.8, 24.6, helper.absolutePos(new BlockPos(6, GROUND, 24)), 0);
        StringBuilder trace = new StringBuilder();
        she.led = true;
        Vec3 to = helper.absoluteVec(new Vec3(8.5, FEET, 24.5));
        helper.onEachTick(() -> {
            if (helper.getTick() % 20 == 0) {
                trace.append(at(helper, she)).append(she.getNavigation().isDone() ? "- " : " ");
            }
            if (she.getNavigation().isDone()) {
                she.getNavigation().moveTo(to.x, to.y, to.z, LionEntity.WALK);
            }
            if (HomeGroup.flat(she.position(), to.x, to.z) < 3.0) {
                helper.succeed();
            }
        });
        helper.runAtTickTime(490, () -> helper.fail("she never came out of the bush: second by second " + trace + "; " + she.about()));
    }

    /**
     * The wildlife count of 2026-12-21: four lionesses died on the horns in eight days, going back in after every hit. One
     * below half her health leaves the hunt, gets well away and begins no new one, though hungry, till she has mended.
     */
    @GameTest(template = "arena", timeoutTicks = 700, skyAccess = true, batch = "lion_hunt_hurt")
    public static void aBadlyHurtLionessLeavesTheHunt(GameTestHelper helper) {
        TestClock.still(helper, 20.0);
        field(helper, 0, 0, 64, 64);
        BlockPos den = helper.absolutePos(new BlockPos(6, GROUND, 32)), home = helper.absolutePos(new BlockPos(40, GROUND, 32));
        BuffaloEntity cow = buffalo(helper, 40.5, 32.5, 90, Sex.FEMALE, false, home);
        BuffaloEntity calf = buffalo(helper, 40.5, 35.5, 90, Sex.FEMALE, true, home);
        cow.adopt(calf);
        LionEntity she = lion(helper, SavannaEntities.LIONESS.get(), 24.5, 32.5, den, LionHunt.HUNGRY);
        int[] hurtAt = {-1};
        double[] far = {0};
        helper.onEachTick(() -> {
            int t = (int) helper.getTick();
            if (hurtAt[0] < 0) {
                if (she.huntPrey() == calf) {
                    she.setHealth(she.getMaxHealth() * 0.6F);
                    she.hurt(helper.getLevel().damageSources().mobAttack(cow), 8.0F);
                    hurtAt[0] = t;
                }
                return;
            }
            far[0] = Math.max(far[0], she.distanceTo(cow));
            if (t > hurtAt[0] + 5) {
                helper.assertTrue(she.huntPrey() == null, "badly hurt, she still hunts: " + she.about());
            }
            if (t > hurtAt[0] + 250) {
                helper.assertTrue(far[0] > 20.0, String.format("she only got %.1f away: ", far[0]) + she.about());
                helper.succeed();
            }
        });
        helper.runAtTickTime(690, () -> helper.fail("she never came to a hunt: " + she.about()));
    }

    /**
     * The wildlife count of 2026-12-21: a lioness suffocated in the walls of a narrow gully. At a calf below a bank two
     * blocks high she is never set into the bank and is unhurt, and she comes down to the calf and holds it.
     */
    @GameTest(template = "arena", timeoutTicks = 200, skyAccess = true)
    public static void aLionessAboveACalfIsNeverSetIntoTheBankAndComesDownToIt(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        field(helper, 0, 0, 48, 48);
        for (int x = 0; x <= 48; x++) {
            for (int z = 0; z <= 21; z++) {
                for (int y = FEET; y < FEET + 2; y++) {
                    helper.setBlock(new BlockPos(x, y, z), net.minecraft.world.level.block.Blocks.DIRT);
                }
            }
        }
        BuffaloEntity calf = toughCalf(helper, 24.5, 24.5, 0.0F);
        LionEntity she = lion(helper, SavannaEntities.LIONESS.get(), 24.5, 21.0, helper.absolutePos(new BlockPos(4, GROUND, 4)), 0);
        she.moveTo(she.getX(), she.getY() + 2.0, she.getZ(), 0.0F, 0.0F);
        StringBuilder trace = new StringBuilder();
        int[] held = {0};
        helper.runAtTickTime(2, () -> LionHunt.gripForTests(she, calf));     // (it settles onto her spot from up there)
        helper.onEachTick(() -> {
            if (helper.getTick() < 2) {
                return;
            }
            boolean clear = helper.getLevel().noBlockCollision(she, she.getBoundingBox().deflate(0.05));
            if (helper.getTick() % 5 == 0 || !clear) {
                trace.append(helper.getTick()).append(at(helper, she)).append(she.isPassenger() ? "r" : "").append(clear ? " " : "! ");
            }
            helper.assertTrue(clear && she.getHealth() >= she.getMaxHealth(), "set into the bank, her health " + she.getHealth() + ": " + trace);
            held[0] = she.isPassenger() && she.getY() < calf.getY() + 0.5 ? held[0] + 1 : 0;
            if (held[0] >= 40) {
                helper.succeed();
            }
        });
        helper.runAtTickTime(190, () -> helper.fail("she never held the calf: " + trace + "; " + she.about()));
    }
}

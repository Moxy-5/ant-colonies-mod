package com.antcolonies.savanna.gametest;

import java.util.ArrayList;
import java.util.List;

import com.antcolonies.animal.Sex;
import com.antcolonies.gametest.TestClock;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.RockPythonEntity;
import com.antcolonies.savanna.animal.WarthogBurrow;
import com.antcolonies.savanna.animal.WarthogEntity;
import com.antcolonies.savanna.registry.SavannaEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The rock python's hunt (2026-12-10, {@code docs/plans/python-hunt.md}, step 4): a hungry python by a warthog family's
 * way home lies in wait, takes a piglet walking home and is full; a giant takes a teen; a full python sleeps and never
 * hunts; hit before the young went limp it gets away hurt, after it dies where it lies; warthogs walk past a still python
 * and see a moving one; no flat ground on the way home and it keeps today's ambush. Each test lays its own deep field
 * ({@link WarthogBurrowTests#deepField}: grass at relative y 7, feet at y 8) with its own still clock.
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class PythonHuntTests {
    static final int FEET = WarthogBurrowTests.FEET;
    /** A piglet's age (days) when made: on its first day out of the burrow (it stays below its first 2). */
    static final double PIGLET_OUT = 2.5;
    /** A teen's age (days): an older teen, the giants' (young teens fit ordinary pythons). */
    static final double TEEN = 6.5;

    /** A grown python of this size lying at x, z (relative), heading this way, its own mind on. */
    static RockPythonEntity python(GameTestHelper helper, double x, double z, float yaw, float size) {
        ServerLevel level = helper.getLevel();
        RockPythonEntity p = SavannaEntities.ROCK_PYTHON.get().create(level);
        BlockPos at = helper.absolutePos(new BlockPos(Mth.floor(x), FEET, Mth.floor(z)));
        p.moveTo(at.getX() + x - Mth.floor(x), at.getY(), at.getZ() + z - Mth.floor(z), yaw, 0.0F);
        p.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.SPAWN_EGG, null);
        p.life().setUp(false, level.getRandom());
        p.life().setOwnSize(size);
        p.life().apply();
        p.grew();
        p.setHealth(p.getMaxHealth());
        p.setPersistenceRequired();
        level.addFreshEntity(p);
        return p;
    }

    /** A grown python of size 1 at this world place (absolute), its own mind on. */
    static RockPythonEntity pythonAt(GameTestHelper helper, Vec3 at, float yaw) {
        ServerLevel level = helper.getLevel();
        RockPythonEntity p = SavannaEntities.ROCK_PYTHON.get().create(level);
        p.moveTo(at.x, at.y, at.z, yaw, 0.0F);
        p.finalizeSpawn(level, level.getCurrentDifficultyAt(BlockPos.containing(at)), MobSpawnType.SPAWN_EGG, null);
        p.life().setUp(false, level.getRandom());
        p.life().setOwnSize(1.0F);
        p.life().apply();
        p.grew();
        p.setHealth(p.getMaxHealth());
        p.setPersistenceRequired();
        level.addFreshEntity(p);
        return p;
    }

    /**
     * A warthog at this world place (absolute; GameTestHelper's own way back from the world to the test's corner is not
     * to be trusted for entities), grown or young of this age (days), its home this world block.
     */
    static WarthogEntity warthogAt(GameTestHelper helper, Vec3 at, Sex sex, double youngDays, BlockPos home, WarthogEntity mother) {
        ServerLevel level = helper.getLevel();
        WarthogEntity w = SavannaEntities.WARTHOG.get().create(level);
        w.moveTo(at.x, at.y, at.z, 90.0F, 0.0F);
        w.finalizeSpawn(level, level.getCurrentDifficultyAt(BlockPos.containing(at)), MobSpawnType.SPAWN_EGG, null);
        w.life().setUp(youngDays >= 0, sex, level.getRandom());
        if (youngDays >= 0) {
            w.life().setOwnSize(middleSize(w));
            w.life().setAge((int) Math.round(youngDays * 24000.0));
        }
        w.life().apply();
        w.fitHealth();
        w.setHealth(w.getMaxHealth());
        w.setHome(home);
        if (mother != null) {
            w.setMother(mother.getUUID());
        }
        level.addFreshEntity(w);
        return w;
    }

    /** A young warthog at x, z (relative) of this age (days), its home there unless given. */
    static WarthogEntity young(GameTestHelper helper, int x, int z, double days, BlockPos home, WarthogEntity mother) {
        WarthogEntity w = WarthogBirthTests.warthog(helper, x, z, x % 2 == 0 ? Sex.MALE : Sex.FEMALE, true, home, null);
        w.life().setOwnSize(middleSize(w));
        w.life().setAge((int) Math.round(days * 24000.0));
        w.life().apply();
        w.fitHealth();
        w.setHealth(w.getMaxHealth());
        if (mother != null) {
            w.setMother(mother.getUUID());
        }
        return w;
    }

    /** The middle of its sex's grown sizes (a young one grows to it), so a test's sizes do not hang on a roll. */
    static float middleSize(WarthogEntity w) {
        float[] own = w.life().isMale() ? w.life().numbers().maleSize() : w.life().numbers().femaleSize();
        return 0.5F * (own[0] + own[1]);
    }

    private static double flat(Vec3 a, Entity e) {
        return Math.hypot(a.x - e.getX(), a.z - e.getZ());
    }

    // --- the sizes: every young out of its burrow fits some python ------------------------------------------------------

    /**
     * The balance check BUGS 643 asked for (2026-12-10; the soak found pythons in new land never hunting, the young out
     * of their burrows all too big for the piglet swallow): built from the real animals' life files, every young warthog
     * out of its burrow, of either sex, its own grown size the smallest, middle or largest of its sex, at every age from
     * its first day out ({@code WarthogBirths}: 2 days below) to half a day before grown (a teen then is a grown boar's
     * size: the biggest males' last hours are past even the biggest giant), fits one of the python's two swallows for
     * some python of the world's sizes (a growing young one's to its giants' largest), and a grown one's but for its first
     * day as a teen (2026-12-21: too small then for the bigger grown pythons, it grows through it in under a day); and every
     * ordinary grown python (not a giant) fits some young. Its table of who takes what is logged.
     */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void everyYoungOutOfItsBurrowFitsSomePython(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        RockPythonEntity p = SavannaEntities.ROCK_PYTHON.get().create(level);
        p.life().setUp(false, level.getRandom());
        var pn = p.life().numbers();
        float grown = Math.min(pn.maleSize()[0], pn.femaleSize()[0]), ordinary = Math.max(pn.maleSize()[1], pn.femaleSize()[1]);
        float lo = Math.max(0.5F, pn.youngSize() * grown);   // (a growing one hunts too; setOwnSize takes no less than 0.5)
        float hi = pn.maxSize();
        int steps = Math.round((hi - lo) / 0.01F);
        boolean[] fed = new boolean[steps + 1];
        WarthogEntity w = SavannaEntities.WARTHOG.get().create(level);
        List<String> misses = new ArrayList<>(), table = new ArrayList<>();
        for (Sex sex : new Sex[] {Sex.MALE, Sex.FEMALE}) {
            w.life().setUp(true, sex, level.getRandom());
            float[] own = sex == Sex.MALE ? w.life().numbers().maleSize() : w.life().numbers().femaleSize();
            for (float o : new float[] {own[0], 0.5F * (own[0] + own[1]), own[1]}) {
                for (double days = 2.0; ; days += 0.25) {
                    w.life().setUp(true, sex, level.getRandom());
                    w.life().setOwnSize(o);
                    w.life().setAge((int) Math.round(days * 24000.0));
                    w.life().apply();
                    if (w.grownUp()) {
                        break;
                    }
                    w.life().setAge((int) Math.round((days + 0.5) * 24000.0));
                    w.life().apply();
                    boolean lastHours = w.grownUp();             // half a day from grown: a grown one's size
                    w.life().setAge((int) Math.round(days * 24000.0));
                    w.life().apply();
                    float first = -1, last = -1;
                    for (int i = 0; i <= steps; i++) {
                        float s = lo + i * 0.01F;
                        p.life().setOwnSize(s);
                        p.life().apply();
                        if (p.takesForTests(w)) {
                            first = first < 0 ? s : first;
                            last = s;
                            fed[i] = true;
                        }
                    }
                    String row = String.format(java.util.Locale.ROOT, "%s own %.2f, %.2f days (%s, drawn %.2f): pythons %s", sex, o, days,
                            w.look(), w.drawnSize(), first < 0 ? "none" : String.format(java.util.Locale.ROOT, "%.2f to %.2f", first, last));
                    table.add(row);
                    double teenFrom = w.life().numbers().youngDays();
                    boolean newTeen = days >= teenFrom && days < teenFrom + 1.0;
                    if ((first < 0 || last < grown - 0.001F && !newTeen) && !lastHours) {
                        misses.add(row);
                    }
                }
            }
        }
        table.forEach(r -> SavannaMod.LOGGER.info("[python hunt test] sizes: {}", r));
        helper.assertTrue(misses.isEmpty(), "young out of the burrow no python can take: " + misses);
        for (int i = 0; i <= steps; i++) {
            float s = lo + i * 0.01F;
            helper.assertTrue(s < grown - 0.001F || s > ordinary + 0.001F || fed[i], "an ordinary python of size " + s + " fits no young warthog at any age");
        }
        helper.succeed();
    }

    // --- the hunt on a family's way home -----------------------------------------------------------------------------

    /**
     * At 16:00 a hungry python 27 blocks from a family grazing 38 blocks from their burrow picks a spot on their way home,
     * goes there and lies in wait (the family held where it grazes till it lies still); at 17:30 the family walks home, a
     * young comes by, is drawn onto its spot and taken; the young is gone (swallowed, not killed), the python full for its
     * days, lying on swollen; the rest of the family alive.
     */
    private static void takesOneWalkingHome(GameTestHelper helper, boolean giant) {
        TestClock clock = TestClock.still(helper, 16.0);
        WarthogBurrowTests.deepField(helper, 0, 0, 64, 64, 4);
        WarthogBurrow.Site site = new WarthogBurrow.Site(helper.absolutePos(new BlockPos(52, FEET, 32)), Direction.EAST);
        WarthogBurrow.digWhole(helper.getLevel(), site);
        WarthogEntity sow = WarthogBirthTests.warthog(helper, 12, 32, Sex.FEMALE, false, null, null);
        List<WarthogEntity> family = new ArrayList<>(List.of(sow));
        if (giant) {
            family.add(young(helper, 11, 30, TEEN, null, sow));
        } else {
            family.add(young(helper, 11, 30, PIGLET_OUT, null, sow));
            family.add(young(helper, 13, 34, PIGLET_OUT, null, sow));
        }
        for (WarthogEntity w : family) {
            w.setBurrow(site);
        }
        // the python sized to its young as the duet was made (piglet 1 to 1; teen 1.25 to 1.35), within its kind's sizes
        float size = giant ? (float) Mth.clamp(1.25 * family.get(1).drawnSize() / 1.35, 1.25, 1.5)
                : (float) Mth.clamp(family.get(1).drawnSize(), 0.7, 1.1);
        RockPythonEntity p = python(helper, 34.5, 58.5, 0.0F, size);
        for (WarthogEntity w : family.subList(1, family.size())) {
            helper.assertTrue(p.takesForTests(w), "the python (size " + p.getScale() + ") should take the young (drawn " + w.drawnSize() + ")");
        }
        Vec3[] held = family.stream().map(Entity::position).toArray(Vec3[]::new);
        Vec3[] planned = {null};
        WarthogEntity[] taken = {null};
        boolean[] released = {false};
        double[] layOff = {-1};
        helper.onEachTick(() -> {
            String phase = p.huntPhaseForTests();
            if (!released[0]) {
                if (planned[0] == null) {
                    planned[0] = p.ambushForTests();
                }
                if (phase.equals("waiting")) {
                    released[0] = true;                     // it lies still: the family walks home
                    layOff[0] = planned[0] == null ? -1 : flat(planned[0], p);
                    clock.skipTo(17.5);
                    return;
                }
                for (int i = 0; i < family.size(); i++) {   // (held where it grazes till the python lies in wait)
                    WarthogEntity w = family.get(i);
                    w.getNavigation().stop();
                    w.moveTo(held[i].x, held[i].y, held[i].z, w.getYRot(), 0.0F);
                }
                return;
            }
            for (WarthogEntity w : family) {
                if (taken[0] == null && w.duet().on()) {
                    taken[0] = w;
                }
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(planned[0] != null, "the python never picked a spot on the family's way home: " + p.about());
            helper.assertTrue(released[0], "the python never lay in wait: " + p.about());
            helper.assertTrue(taken[0] != null, "no young was taken: the python " + p.about() + ", the family "
                    + family.stream().map(WarthogEntity::about).toList());
            helper.assertTrue(p.eatenForTests() == 1, "the python has not eaten: " + p.about());
            helper.assertTrue(taken[0].isRemoved() && taken[0].getRemovalReason() == Entity.RemovalReason.DISCARDED,
                    "the young should be swallowed (gone, not killed): " + taken[0].getRemovalReason());
            helper.assertTrue(p.fullForTests(), "the python should be full: " + p.huntAbout());
            int days = giant ? 6 : 3;
            helper.assertTrue(Math.abs(p.fullDaysForTests() - days) < 0.05, "full " + days + " days: " + p.huntAbout());
            helper.assertTrue(p.doing() == (giant ? RockPythonEntity.FULL_TEEN : RockPythonEntity.FULL_PIGLET),
                    "it should lie on swollen: " + p.about());
            for (WarthogEntity w : family) {
                helper.assertTrue(w == taken[0] || w.isAlive(), "the rest of the family alive: " + w.about());
            }
            helper.assertTrue(layOff[0] >= 0 && layOff[0] < 1.6, "it lay " + layOff[0] + " blocks from its planned place");
            SavannaMod.LOGGER.info("[python hunt test] {}: lay {} off its place, took the {} young", giant ? "giant" : "python",
                    layOff[0], taken[0].look());
        });
    }

    @GameTest(template = "arena", timeoutTicks = 5000, skyAccess = true)
    public static void aPythonByAFamilysWayHomeTakesAPigletWalkingHome(GameTestHelper helper) {
        takesOneWalkingHome(helper, false);
    }

    @GameTest(template = "arena", timeoutTicks = 5000, skyAccess = true)
    public static void aGiantPythonByAFamilysWayHomeTakesATeen(GameTestHelper helper) {
        takesOneWalkingHome(helper, true);
    }

    /**
     * The python senses its prey (the user's call, 2026-12-21): it lies in wait on the way home of a family grazing west
     * of their burrow, and the family is now south of it instead. It leaves its spot for one on their new way and takes a
     * piglet there as they walk home.
     */
    @GameTest(template = "arena", timeoutTicks = 6000, skyAccess = true)
    public static void aPythonMovesWhenItsPreyWouldComeHomeAnotherWay(GameTestHelper helper) {
        TestClock clock = TestClock.still(helper, 16.0);
        WarthogBurrowTests.deepField(helper, 0, 0, 64, 64, 4);
        WarthogBurrow.Site site = new WarthogBurrow.Site(helper.absolutePos(new BlockPos(44, FEET, 20)), Direction.EAST);
        WarthogBurrow.digWhole(helper.getLevel(), site);
        rough(helper, 36, 12, 52, 28);                       // no spot right by the burrow
        WarthogEntity sow = WarthogBirthTests.warthog(helper, 8, 20, Sex.FEMALE, false, null, null);
        List<WarthogEntity> family = List.of(sow, young(helper, 7, 18, PIGLET_OUT, null, sow), young(helper, 9, 22, PIGLET_OUT, null, sow));
        family.forEach(w -> w.setBurrow(site));
        RockPythonEntity p = python(helper, 24.5, 40.5, 0.0F, (float) Mth.clamp(family.get(1).drawnSize(), 0.7, 1.1));
        Vec3[] held = family.stream().map(Entity::position).toArray(Vec3[]::new);
        Vec3[] first = {null}, second = {null};
        boolean[] released = {false};
        helper.onEachTick(() -> {
            if (released[0]) {
                return;
            }
            if (p.huntPhaseForTests().equals("waiting")) {
                if (first[0] == null) {
                    first[0] = p.ambushForTests();
                    for (int i = 0; i < held.length; i++) {  // the family grazes 38 blocks south of its burrow now
                        held[i] = held[i].add(36.0, 0.0, 38.0);
                    }
                } else if (p.ambushForTests().distanceTo(first[0]) > 1.0) {
                    second[0] = p.ambushForTests();
                    released[0] = true;
                    clock.skipTo(17.5);
                    return;
                }
            }
            for (int i = 0; i < held.length; i++) {
                family.get(i).getNavigation().stop();
                family.get(i).moveTo(held[i].x, held[i].y, held[i].z, family.get(i).getYRot(), 0.0F);
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(first[0] != null, "the python never lay in wait: " + p.about());
            helper.assertTrue(second[0] != null, "the python never moved with its prey: " + p.about());
            helper.assertTrue(p.eatenForTests() == 1, "it took no piglet at its new spot: " + p.about() + ", the family "
                    + family.stream().map(WarthogEntity::about).toList());
        });
    }

    /** Carpets on every other block here (relative, {@link #FEET} high): animals walk over them, no strike plays on them. */
    private static void rough(GameTestHelper helper, int x0, int z0, int x1, int z1) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0 + (x & 1); z <= z1; z += 2) {
                BlockPos at = helper.absolutePos(new BlockPos(x, FEET, z));
                if (helper.getLevel().isEmptyBlock(at) && helper.getLevel().getBlockState(at.below()).isFaceSturdy(helper.getLevel(), at.below(), net.minecraft.core.Direction.UP)) {
                    helper.getLevel().setBlock(at, Blocks.BROWN_CARPET.defaultBlockState(), 2);
                }
            }
        }
    }

    /**
     * Its second hunt of the day (2026-12-21): at 4:30 a hungry python goes to a sleeping family's burrow and lies right by
     * the way in; at 7:00 the family comes out and it takes a piglet.
     */
    @GameTest(template = "arena", timeoutTicks = 5000, skyAccess = true)
    public static void aPythonLiesByTheBurrowAndTakesAPigletComingOutInTheMorning(GameTestHelper helper) {
        TestClock clock = TestClock.still(helper, 4.6);
        WarthogBurrowTests.deepField(helper, 0, 0, 64, 64, 4);
        WarthogBurrow.Site site = new WarthogBurrow.Site(helper.absolutePos(new BlockPos(32, FEET, 32)), Direction.EAST);
        WarthogBurrow.digWhole(helper.getLevel(), site);
        WarthogEntity sow = WarthogBirthTests.warthog(helper, 24, 32, Sex.FEMALE, false, null, null);
        List<WarthogEntity> family = List.of(sow, young(helper, 23, 30, PIGLET_OUT, null, sow), young(helper, 25, 34, PIGLET_OUT, null, sow));
        family.forEach(w -> {
            w.setBurrow(site);
            w.denForTests().settle(w, site);
        });
        RockPythonEntity p = python(helper, 32.5, 60.5, 0.0F, (float) Mth.clamp(family.get(1).drawnSize(), 0.9, 1.15));
        boolean[] lay = {false};
        helper.onEachTick(() -> {
            if (!lay[0] && p.huntPhaseForTests().equals("waiting")) {
                lay[0] = true;                               // it lies still by the burrow: morning
                clock.skipTo(7.0);
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(lay[0], "the python never lay in wait by the burrow: " + p.about());
            helper.assertTrue(p.eatenForTests() == 1, "it took no piglet coming out: " + p.about() + ", the family "
                    + family.stream().map(WarthogEntity::about).toList());
        });
    }

    // --- full ----------------------------------------------------------------------------------------------------------

    /**
     * A full python at 16:30 with a family and its newborn piglet 20 blocks off: it never looks for a spot nor lies in
     * wait; it rests as at midday, asleep (Neon's sleep, the bun).
     */
    @GameTest(template = "arena", timeoutTicks = 2400, skyAccess = true)
    public static void aFullPythonSleepsAndDoesNotHunt(GameTestHelper helper) {
        TestClock.still(helper, 16.5);
        WarthogBurrowTests.deepField(helper, 0, 0, 64, 64, 4);
        WarthogBurrow.Site site = new WarthogBurrow.Site(helper.absolutePos(new BlockPos(52, FEET, 32)), Direction.EAST);
        WarthogBurrow.digWhole(helper.getLevel(), site);
        WarthogEntity sow = WarthogBirthTests.warthog(helper, 14, 32, Sex.FEMALE, false, null, null);
        WarthogEntity piglet = young(helper, 13, 30, PIGLET_OUT, null, sow);
        sow.setBurrow(site);
        piglet.setBurrow(site);
        RockPythonEntity p = python(helper, 32.5, 54.5, 0.0F, 1.0F);
        p.setFullDays(3.0);
        helper.onEachTick(() -> {
            helper.assertTrue(p.ambushForTests() == null && p.huntPhaseForTests().equals("none"),
                    "a full python should not hunt: " + p.about());
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(p.doing() == RockPythonEntity.SLEEP, "it should sleep: " + p.about());
            helper.assertTrue(p.fullForTests(), "still full");
        });
    }

    // --- a player stepping in ------------------------------------------------------------------------------------------

    /** A python taking a newborn piglet hit at this clip tick (the duet's own); the piglet and the python after. */
    private static void hitAt(GameTestHelper helper, int at, boolean limp) {
        TestClock.still(helper, 17.0);
        WarthogBurrowTests.deepField(helper, 0, 0, 40, 40, 4);
        WarthogEntity sow = WarthogBirthTests.warthog(helper, 8, 10, Sex.FEMALE, false, null, null);
        WarthogEntity piglet = young(helper, 20, 20, PIGLET_OUT, new BlockPos(8, FEET, 10), sow);
        RockPythonEntity p = python(helper, 26.5, 30.5, 0.0F, 1.0F);
        boolean[] struck = {false}, hit = {false};
        int[] hitTick = {-1};
        helper.runAtTickTime(3, () -> {
            piglet.setYRot(90.0F);
            struck[0] = p.strikeForTests(piglet);
            helper.assertTrue(struck[0], "the python should strike at the piglet: " + p.about());
        });
        helper.onEachTick(() -> {
            if (struck[0] && !hit[0] && p.duet().on() && p.duet().clipTick() >= at) {
                hit[0] = true;
                hitTick[0] = p.duet().clipTick();
                p.hurt(helper.getLevel().damageSources().generic(), 1.0F);
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(hit[0], "the python was never hit: " + p.about());
            helper.assertTrue(!p.duet().on() && !piglet.duet().on(), "the duet should be cut: " + p.about() + ", " + piglet.about());
            helper.assertTrue(!p.fullForTests() && p.eatenForTests() == 0, "the python should not be fed: " + p.huntAbout());
            helper.assertTrue(p.fleeingForTests(), "the python should let go and flee: " + p.about());
            if (limp) {
                helper.assertTrue(piglet.isDeadOrDying(), "after it went limp the piglet should die where it lies: " + piglet.about());
                helper.assertTrue(!piglet.isRemoved() || piglet.getRemovalReason() == Entity.RemovalReason.KILLED,
                        "it should lie dead, not be swallowed");
            } else {
                helper.assertTrue(piglet.isAlive(), "before it went limp the piglet should get away: " + piglet.about());
                float share = piglet.getHealth() / piglet.getMaxHealth();
                helper.assertTrue(share > 0.5F && share < 0.7F, "the piglet should get away hurt, its health " + share);
                helper.assertTrue(piglet.fleeing(), "the piglet should run: " + piglet.about());
            }
            SavannaMod.LOGGER.info("[python hunt test] hit at clip tick {}: the piglet {}", hitTick[0], piglet.about());
        });
    }

    /** Hit while the piglet still struggles (the duet's {@code piglet_limp} beat is at 155): it gets away hurt and runs. */
    @GameTest(template = "arena", timeoutTicks = 600, skyAccess = true)
    public static void hitBeforeTheLimpThePigletGetsAwayHurt(GameTestHelper helper) {
        hitAt(helper, 110, false);
    }

    /** Hit after the piglet went limp in the coils: the python lets go and flees, the piglet dies where it lies. */
    @GameTest(template = "arena", timeoutTicks = 600, skyAccess = true)
    public static void hitAfterTheLimpThePigletDiesWhereItLies(GameTestHelper helper) {
        hitAt(helper, 175, true);
    }

    // --- seen and unseen -----------------------------------------------------------------------------------------------

    /**
     * A full python asleep in the open at 17:30 (still): a sow and her piglet walk home past it 2.5 blocks off and never
     * notice it; then a python moving near them at home is seen and sends them running.
     */
    @GameTest(template = "arena", timeoutTicks = 3000, skyAccess = true)
    public static void warthogsWalkPastAStillPythonButSeeAMovingOne(GameTestHelper helper) {
        TestClock clock = TestClock.still(helper, 16.5);
        WarthogBurrowTests.deepField(helper, 0, 0, 64, 64, 4);
        RockPythonEntity p = python(helper, 32.5, 32.5, 0.0F, 1.0F);
        p.setFullDays(3.0);
        List<WarthogEntity> family = new ArrayList<>();
        Vec3[] home = {null};
        int[] stage = {0}, quiet = {0};
        RockPythonEntity[] mover = {null};
        boolean[] seen = {false};
        double[] passBy = {0}, nearest = {Double.MAX_VALUE};
        String[] stillFirst = {"?"};
        helper.onEachTick(() -> {
            switch (stage[0]) {
                case 0 -> {
                    if (p.doing() != RockPythonEntity.SLEEP || !p.still()) {
                        return;
                    }
                    BlockPos corner = helper.absolutePos(BlockPos.ZERO);
                    double x = Mth.clamp(p.getX(), corner.getX() + 12.5, corner.getX() + 52.5);
                    double z = Mth.clamp(p.getZ() + 2.5, corner.getZ() + 2.5, corner.getZ() + 62.5);
                    BlockPos to = BlockPos.containing(x + 10, p.getY(), z);
                    WarthogEntity sow = warthogAt(helper, new Vec3(x - 10, p.getY(), z), Sex.FEMALE, -1, to, null);
                    family.add(sow);
                    family.add(warthogAt(helper, new Vec3(x - 11, p.getY(), z), Sex.MALE, PIGLET_OUT, to, sow));
                    home[0] = Vec3.atBottomCenterOf(to);
                    passBy[0] = Math.abs(z - p.getZ());
                    clock.skipTo(17.5);
                    stage[0] = 1;
                }
                case 1 -> {
                    for (WarthogEntity w : family) {
                        helper.assertTrue(!w.fleeing() && w.waryForTests() != p,
                                "a warthog noticed the still python: " + w.about() + "; the python " + p.about());
                    }
                    helper.assertTrue(p.still(), "the python should lie still: " + p.about());
                    WarthogEntity sow = family.get(0);
                    if (flat(home[0], sow) < 2.5 && flat(p.position(), sow) > 6.0) {
                        quiet[0]++;
                    }
                    nearest[0] = Math.min(nearest[0], sow.distanceTo(p));
                    if (quiet[0] > 40) {
                        mover[0] = pythonAt(helper, sow.position().add(3.5, 0.0, 0.0), 90.0F);
                        stage[0] = 2;
                    }
                }
                default -> {
                    if (stillFirst[0].equals("?")) {
                        stillFirst[0] = mover[0].still() + " at tick " + mover[0].tickCount;
                    }
                    seen[0] |= family.get(0).waryForTests() == mover[0] || family.get(0).fleeing();
                }
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(stage[0] == 2, "stage " + stage[0] + ": the python " + p.about() + ", the family "
                    + family.stream().map(WarthogEntity::about).toList());
            WarthogEntity sow = family.get(0);
            helper.assertTrue(nearest[0] < 4.5, "the sow should have walked past the still python within 4.5 blocks, came " + nearest[0]);
            helper.assertTrue(sow.fleeing() || sow.waryForTests() == mover[0], "the sow should see the moving python: " + sow.about()
                    + "; the python " + String.format(java.util.Locale.ROOT, "%.1f", sow.distanceTo(mover[0])) + " off, " + mover[0].about()
                    + ", ever seen " + seen[0] + ", still at first " + stillFirst[0]);
        });
    }

    // --- no flat spot --------------------------------------------------------------------------------------------------

    /**
     * Broken ground (a carpet on every other block) by a family's burrow and all along the last 30 blocks of their way home: no strike fits there, so a hungry
     * python at 16:00 never lies in wait by them; it goes to an ambush spot of its own as before and rests there.
     */
    @GameTest(template = "arena", timeoutTicks = 3000, skyAccess = true)
    public static void noFlatSpotOnTheWayHomeMeansTodaysAmbush(GameTestHelper helper) {
        TestClock.still(helper, 16.0);
        WarthogBurrowTests.deepField(helper, 0, 0, 64, 64, 4);
        WarthogBurrow.Site site = new WarthogBurrow.Site(helper.absolutePos(new BlockPos(52, FEET, 32)), Direction.EAST);
        WarthogBurrow.digWhole(helper.getLevel(), site);
        rough(helper, 20, 14, 62, 50);
        WarthogEntity sow = WarthogBirthTests.warthog(helper, 13, 31, Sex.FEMALE, false, null, null);
        WarthogEntity piglet = young(helper, 14, 32, PIGLET_OUT, null, sow);
        sow.setBurrow(site);
        piglet.setBurrow(site);
        RockPythonEntity p = python(helper, 34.5, 58.5, 0.0F, 1.0F);
        helper.onEachTick(() -> {
            helper.assertTrue(p.ambushForTests() == null && p.huntPhaseForTests().equals("none"),
                    "no circle fits: it should not lie in wait by the family: " + p.about());
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(p.restingForTests() && !p.walking(), "it should rest at an ambush spot of its own: " + p.about());
        });
    }
}

package com.antcolonies.savanna.gametest;

import com.antcolonies.entity.body.Duets;
import com.antcolonies.gametest.TestClock;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.MartialEagleEntity;
import com.antcolonies.savanna.animal.ScrubHareEntity;
import com.antcolonies.savanna.registry.SavannaEntities;
import com.antcolonies.savanna.worldgen.EagleHomes;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The martial eagle (2026-11-29, {@code docs/plans/martial-eagle-game.md}): it comes home to its tree and perches on its
 * top, roosts there at night, flies off from a player too near, soars at its height over its range, and stoops on a
 * grazing hare to its duet's fly-in point, plays the duet {@code eagle_snatch} with it to its end and feeds on the kill;
 * a stoop the hare hears first ends in a strike at empty ground; one giant tree in four gets an eagle. Each test lays its
 * own flat grass field (stone at relative y 0, grass at y 1), keeps its own still clock, and keeps its eagle low and near
 * (its range 16 blocks, soaring 8 over the ground) so it stays over its own arena.
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class MartialEagleTests {
    /** The ground's top block (relative y), and where feet stand on it. */
    static final int GROUND = 1, FEET = 2;
    /** Its range and soaring height in the tests (blocks). */
    static final double RANGE = 16.0, SOAR = 8.0;

    private static void field(GameTestHelper helper, int x0, int z0, int x1, int z1) {
        field(helper.getLevel(), helper.absolutePos(BlockPos.ZERO), x0, z0, x1, z1);
    }

    /** The same from a scene's corner (the film's scenes: {@link #signUpFilms}). */
    static void field(ServerLevel level, BlockPos corner, int x0, int z0, int x1, int z1) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                level.setBlock(corner.offset(x, 0, z), Blocks.STONE.defaultBlockState(), 2);
                level.setBlock(corner.offset(x, GROUND, z), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
            }
        }
    }

    /** The camera's scenes, signed up at start (development use only; nothing is built unless the camera asks). */
    public static void signUpFilms() {
        // the hunt (17:30 by the film's own clock, set by the film): the same field, hare and eagle as the swoop's test
        com.antcolonies.debug.FilmStages.signUp("eagle_hunt", (level, corner) -> {
            field(level, corner, 0, 0, 64, 64);
            ScrubHareEntity h = grazingHare(level, corner, 36, 32, -90.0F);
            MartialEagleEntity e = eagle(level, corner, 18.5, 11.0, 32.5, corner.offset(32, FEET, 32), -90.0F);
            e.addTag("hunt.hit");
            h.setCustomName(net.minecraft.network.chat.Component.literal("film-hare"));
            e.setCustomName(net.minecraft.network.chat.Component.literal("film-eagle"));
            return null;
        });
        // soaring at noon (2026-11-29, Neon's flight set): up from low over the field, nose up, then circling, gliding fast
        // between thermals and doing things in its glide
        com.antcolonies.debug.FilmStages.signUp("eagle_soar", (level, corner) -> {
            field(level, corner, 0, 0, 64, 64);
            MartialEagleEntity e = eagle(level, corner, 32.5, 3.0, 32.5, corner.offset(32, FEET, 32), 0.0F);
            e.setCustomName(net.minecraft.network.chat.Component.literal("film-eagle"));
            return null;
        });
        // coming home to roost on a snag (19:00)
        com.antcolonies.debug.FilmStages.signUp("eagle_home", (level, corner) -> {
            field(level, corner, 0, 0, 64, 64);
            snag(level, corner, 32, 32);
            MartialEagleEntity e = eagle(level, corner, 32.5, 11.0, 12.5, corner.offset(32, FEET, 32), 0.0F);
            e.setCustomName(net.minecraft.network.chat.Component.literal("film-eagle"));
            return null;
        });
    }

    /** A bare snag 8 blocks tall at x, z (relative): a log pillar on the grass; its top log is the only perch round. */
    private static BlockPos snag(GameTestHelper helper, int x, int z) {
        return snag(helper.getLevel(), helper.absolutePos(BlockPos.ZERO), x, z);
    }

    static BlockPos snag(ServerLevel level, BlockPos corner, int x, int z) {
        for (int y = FEET; y < FEET + 8; y++) {
            level.setBlock(corner.offset(x, y, z), Blocks.OAK_LOG.defaultBlockState(), 2);
        }
        return corner.offset(x, FEET + 7, z);
    }

    /** A grown male eagle (size 1) at x, y, z (relative, blocks), as the land lays one: in the air, its tree at home. */
    private static MartialEagleEntity eagle(GameTestHelper helper, double x, double y, double z, BlockPos home, float yaw) {
        return eagle(helper.getLevel(), helper.absolutePos(BlockPos.ZERO), x, y, z, home, yaw);
    }

    static MartialEagleEntity eagle(ServerLevel level, BlockPos corner, double x, double y, double z, BlockPos home, float yaw) {
        MartialEagleEntity e = SavannaEntities.MARTIAL_EAGLE.get().create(level);
        Vec3 at = Vec3.atLowerCornerOf(corner).add(x, y, z);
        e.moveTo(at.x, at.y, at.z, yaw, 0.0F);
        e.finalizeSpawn(level, level.getCurrentDifficultyAt(BlockPos.containing(at)), MobSpawnType.SPAWN_EGG, null);
        e.life().setUp(false, com.antcolonies.animal.Sex.MALE, level.getRandom());
        e.life().setOwnSize(1.0F);
        e.life().apply();
        e.homeForTests(home, null);
        e.range = RANGE;
        e.soarHeight = SOAR;
        e.setNoGravity(true);
        e.addTag("diary");                                  // its phases in the log ("[eagle]")
        level.addFreshEntity(e);
        return e;
    }

    /** A grown hare (size 1) grazing at x, z (relative), facing that way, its own goals off (it grazes on). */
    private static ScrubHareEntity grazingHare(GameTestHelper helper, int x, int z, float yaw) {
        return grazingHare(helper.getLevel(), helper.absolutePos(BlockPos.ZERO), x, z, yaw);
    }

    static ScrubHareEntity grazingHare(ServerLevel level, BlockPos corner, int x, int z, float yaw) {
        ScrubHareEntity h = SavannaEntities.SCRUB_HARE.get().create(level);
        BlockPos at = corner.offset(x, FEET, z);
        h.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, yaw, 0.0F);
        h.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.SPAWN_EGG, null);
        h.life().setUp(false, level.getRandom());
        h.life().setOwnSize(1.0F);
        h.life().apply();
        h.yBodyRot = yaw;
        h.yHeadRot = yaw;
        h.led = true;
        h.setPersistenceRequired();                         // (a stand-in player another test left in the world must not despawn it)
        level.addFreshEntity(h);
        h.setDoing(ScrubHareEntity.GRAZE);
        return h;
    }

    /** Whether its box is in a block (in flight it is never). */
    private static boolean inBlock(MartialEagleEntity e) {
        return !e.level().noBlockCollision(e, e.getBoundingBox().deflate(0.05));
    }

    /**
     * Coming home to roost (19:00): an eagle in the air 20 blocks off its snag finds the snag's top as its perch, glides in
     * on one planned curve, flares onto it and sits there (perch_idle), never in a block on the way; it stays the night.
     */
    @GameTest(template = "arena", timeoutTicks = 1400, skyAccess = true)
    public static void anEagleComesHomeAndPerchesOnItsTreeAtNight(GameTestHelper helper) {
        TestClock.still(helper, 19.0);
        field(helper, 0, 0, 64, 64);
        BlockPos top = snag(helper, 32, 32);
        MartialEagleEntity e = eagle(helper, 32.5, 11.0, 12.5, helper.absolutePos(new BlockPos(32, FEET, 32)), 0.0F);
        int[] perchedAt = {-1};
        String[] bad = {""};
        helper.onEachTick(() -> {
            if (bad[0].isEmpty() && inBlock(e)) {
                bad[0] = "in a block at t" + helper.getTick() + ": " + e.about();
            }
            if (perchedAt[0] < 0 && "PERCHED".equals(e.phaseForTests())) {
                perchedAt[0] = (int) helper.getTick();
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(bad[0].isEmpty(), "the eagle flew " + bad[0]);
            helper.assertTrue(perchedAt[0] >= 0 && helper.getTick() >= perchedAt[0] + 200, "not perched 10 s yet: " + e.about());
            helper.assertTrue(top.equals(e.perchForTests()), "its perch is " + e.perchForTests() + ", not the snag's top " + top);
            Vec3 spot = new Vec3(top.getX() + 0.5, top.getY() + 1.0, top.getZ() + 0.5);
            helper.assertTrue(e.position().distanceTo(spot) < 0.05, "it sits " + e.position().distanceTo(spot) + " off the snag's top");
            helper.assertTrue(e.doing() == MartialEagleEntity.PERCH || e.doing() == MartialEagleEntity.PERCH_ALERT,
                    "perched at night it is " + e.about());
            SavannaMod.LOGGER.info("[eagle] home to roost: perched {} ticks in", perchedAt[0]);
        });
    }

    /**
     * Shy (noon): perched on its snag (8 blocks up), a player 14 blocks off across the ground is watched, not fled; walking
     * in, the player sends it off its perch when about 10 blocks from it (feet to feet), and it flies away from the player.
     */
    @GameTest(template = "arena", timeoutTicks = 600, skyAccess = true)
    public static void aPerchedEagleFliesOffFromAPlayerTooNear(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        field(helper, 0, 0, 64, 64);
        BlockPos top = snag(helper, 32, 32);
        MartialEagleEntity e = eagle(helper, 32.5, FEET + 8.0, 32.5, helper.absolutePos(new BlockPos(32, FEET, 32)), 0.0F);
        e.homeForTests(helper.absolutePos(new BlockPos(32, FEET, 32)), top);
        ServerPlayer p = helper.makeMockServerPlayerInLevel();
        Vec3 far = helper.absoluteVec(new Vec3(32.5 + 14.0, FEET, 32.5));
        p.moveTo(far.x, far.y, far.z, 90.0F, 0.0F);
        int[] leftAt = {-1};
        double[] gapWhenLeft = {-1};
        Vec3[] offAt = {null};
        helper.onEachTick(() -> {
            long t = helper.getTick();
            if (t < 120) {
                helper.assertTrue("PERCHED".equals(e.phaseForTests()) || t < 5, "with a player 14 blocks off it is " + e.about());
            } else if (leftAt[0] < 0 && p.getX() > helper.absoluteVec(new Vec3(32.5 + 2.0, 0, 0)).x) {
                p.moveTo(p.getX() - 0.15, p.getY(), p.getZ(), 90.0F, 0.0F);   // walking in at 3 blocks a second
            }
            if (leftAt[0] < 0 && t > 120 && !"PERCHED".equals(e.phaseForTests())) {
                leftAt[0] = (int) t;
                gapWhenLeft[0] = p.position().distanceTo(e.position());
            }
            if (offAt[0] == null && leftAt[0] > 0 && "CLIMBING".equals(e.phaseForTests())) {
                offAt[0] = e.position();                    // where its takeoff took it
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(leftAt[0] > 0, "it never left its perch: " + e.about());
            helper.assertTrue(gapWhenLeft[0] <= 10.3 && gapWhenLeft[0] > 7.0, "it left with the player " + gapWhenLeft[0] + " blocks off, not at 10");
            helper.assertTrue(helper.getTick() >= leftAt[0] + 60 && e.isNoGravity() && e.getY() > top.getY() + 1.5,
                    "not up and away 3 s after leaving: " + e.about());
            helper.assertTrue(offAt[0] != null, "its takeoff never ended: " + e.about());
            Vec3 way = offAt[0].subtract(top.getX() + 0.5, offAt[0].y, top.getZ() + 0.5);
            helper.assertTrue(way.x < -1.0, "its takeoff went " + way + " from its perch, not away from the player to its east");
            helper.getLevel().getServer().getPlayerList().remove(p);
        });
    }

    /**
     * Soaring (noon): over open grass it circles in thermals within its range, at its height over the ground (8 to 12, the
     * tests' picks), never in a block, banking into its turns, now and then doing something in its glide; its speed is the
     * soar's 5 blocks a second (its fast glide between thermals up to 6.4).
     */
    @GameTest(template = "arena", timeoutTicks = 900, skyAccess = true)
    public static void anEagleSoarsInThermalsAtItsHeight(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        field(helper, 0, 0, 64, 64);
        BlockPos home = helper.absolutePos(new BlockPos(32, FEET, 32));
        MartialEagleEntity e = eagle(helper, 32.5, 11.0, 32.5, home, 0.0F);
        double ground = home.getY();
        double[] lowest = {Double.MAX_VALUE}, highest = {-Double.MAX_VALUE}, farthest = {0}, fastest = {0}, slowest = {Double.MAX_VALUE};
        int[] banked = {0}, soared = {0}, fast = {0}, extras = {0};
        byte[] last = {-1};
        String[] bad = {""};
        helper.onEachTick(() -> {
            if (bad[0].isEmpty() && inBlock(e)) {
                bad[0] = "in a block at t" + helper.getTick() + ": " + e.about();
            }
            if (helper.getTick() < 200 || !"SOARING".equals(e.phaseForTests())) {
                return;
            }
            soared[0]++;
            lowest[0] = Math.min(lowest[0], e.getY() - ground);
            highest[0] = Math.max(highest[0], e.getY() - ground);
            farthest[0] = Math.max(farthest[0], Math.hypot(e.getX() - home.getX() - 0.5, e.getZ() - home.getZ() - 0.5));
            double v = Math.hypot(e.getX() - e.xo, e.getZ() - e.zo) * 20.0;
            fastest[0] = Math.max(fastest[0], v);
            slowest[0] = Math.min(slowest[0], v);
            if (e.doing() == MartialEagleEntity.BANK_LEFT || e.doing() == MartialEagleEntity.BANK_RIGHT) {
                banked[0]++;
            }
            if (e.doing() == MartialEagleEntity.GLIDE_FAST) {
                fast[0]++;
            }
            if (e.doing() != last[0] && e.doing() >= MartialEagleEntity.GLIDE_SCAN && e.doing() <= MartialEagleEntity.GLIDE_CALL) {
                extras[0]++;                                // something done in its glide (a look down, flaps, a gust, a call)
            }
            last[0] = e.doing();
        });
        helper.runAtTickTime(800, () -> {
            helper.assertTrue(bad[0].isEmpty(), "the eagle flew " + bad[0]);
            helper.assertTrue(soared[0] > 400, "it soared only " + soared[0] + " of 600 ticks: " + e.about());
            helper.assertTrue(lowest[0] > 6.0 && highest[0] < 14.0, "it soared " + lowest[0] + " to " + highest[0] + " over the ground, not 8 to 12");
            helper.assertTrue(farthest[0] < RANGE + 18.0, "it went " + farthest[0] + " blocks from home (range " + RANGE + ")");
            // circling about 5 blocks a second, on its fast glide between thermals up to the home cruise's 6.4 (2026-11-29)
            helper.assertTrue(fastest[0] < 7.0 && slowest[0] > 3.5, "its soaring speed ran " + slowest[0] + " to " + fastest[0] + " blocks a second, not 5 to 6.4");
            helper.assertTrue(banked[0] > 100, "it banked only " + banked[0] + " ticks while circling");
            helper.assertTrue(extras[0] >= 1, "it did nothing in its glide in " + soared[0] + " ticks of soaring (a look down, flaps, a gust, a call every 10 to 20 s)");
            SavannaMod.LOGGER.info("[eagle] soaring: {} to {} over the ground, {} from home, {} to {} blocks a second, banked {} of {},"
                    + " fast glide {}, {} things done in its glide", lowest[0], highest[0], farthest[0], slowest[0], fastest[0], banked[0],
                    soared[0], fast[0], extras[0]);
            helper.succeed();
        });
    }

    /**
     * The hunt (17:30, hares out): soaring over a grazing hare, the eagle stoops on it from behind on one smooth curve that
     * ends exactly at the duet's fly-in point, going the duet's own first step (within 15 percent); over the lead it flies
     * on to its first spot and down onto the stage; the duet plays to its end with both on their spots every tick (the
     * otters' check); the hare is dead in its feet (taken, no loot), the eagle mantles and feeds, then leaves the kill
     * eaten (the body gone). It is fed for the day. It was last fed on day 30 of a world whose clock has since been set
     * back to day 0 ({@code /time set}): it hunts all the same (review R13-4, 2026-12-03: it went hungry for 30 days).
     */
    @GameTest(template = "arena", timeoutTicks = 2600, skyAccess = true)
    public static void anEagleStoopsOnAGrazingHareAndTakesIt(GameTestHelper helper) {
        TestClock.still(helper, 17.5);
        field(helper, 0, 0, 64, 64);
        BlockPos home = helper.absolutePos(new BlockPos(32, FEET, 32));
        ScrubHareEntity h = grazingHare(helper, 36, 32, -90.0F);            // facing east (+x)
        MartialEagleEntity e = eagle(helper, 18.5, 11.0, 32.5, home, -90.0F);
        e.addTag("hunt.hit");
        e.fedOnDayForTests(30);                                             // (fed on day 30, the clock since set back to day 0)
        DuetWatch<MartialEagleEntity, ScrubHareEntity> watch = new DuetWatch<>(e, h);
        double[] entry = {-1, -1};
        String[] bad = {""};
        int[] doneAt = {-1}, fedFrom = {-1}, leftAt = {-1};
        helper.onEachTick(() -> {
            Vec3 stepNow = e.position().subtract(e.xo, e.yo, e.zo);   // (on the duet's first tick: the stoop's last step)
            watch.tick(helper);
            if (bad[0].isEmpty() && e.isNoGravity() && inBlock(e)) {
                bad[0] = "in a block at t" + helper.getTick() + ": " + e.about();
            }
            Duets.Show s = e.duet().show();
            if (s != null && entry[0] < 0) {
                Duets.Duet d = e.duet().duet();
                Vec3 in = s.stage().flyIn(d, false), v = s.stage().flyInVelocity(d, false);
                entry[0] = new Vec3(s.fromX(), s.fromY(), s.fromZ()).distanceTo(in);
                entry[1] = stepNow.length() / v.length();
            }
            if (doneAt[0] < 0 && watch.endedAt >= 0) {
                doneAt[0] = (int) helper.getTick();
            }
            if (fedFrom[0] < 0 && e.doing() == MartialEagleEntity.FEED) {
                fedFrom[0] = (int) helper.getTick();
            }
            if (leftAt[0] < 0 && doneAt[0] > 0 && "CLIMBING".equals(e.phaseForTests())) {
                leftAt[0] = (int) helper.getTick();
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(bad[0].isEmpty(), "the eagle flew " + bad[0]);
            helper.assertTrue(watch.duets == 1 && "eagle_snatch".equals(watch.name), "no swoop: " + e.about() + " / hare " + h.about());
            helper.assertTrue(entry[0] >= 0 && entry[0] < 0.05, "it began the duet " + entry[0] + " blocks off its fly-in point");
            helper.assertTrue(Math.abs(entry[1] - 1.0) < 0.15, "it came in at " + entry[1] + " of the duet's own speed");
            helper.assertTrue(watch.furthest >= watch.ticks, "the duet was cut at clip tick " + watch.furthest + " of " + watch.ticks);
            helper.assertTrue(watch.worstOff < 0.02, "a partner stood " + watch.worstOff + " blocks off its spot");
            helper.assertTrue(watch.inBlock.isEmpty(), "in a block in the duet: " + watch.inBlock);
            helper.assertTrue(doneAt[0] > 0 && h.taken(), "the hare was not taken: " + h.about());
            helper.assertTrue(fedFrom[0] > doneAt[0], "the eagle never fed: " + e.about());
            helper.assertTrue(leftAt[0] > fedFrom[0] + 700, "it left its kill " + (leftAt[0] - fedFrom[0]) + " ticks after it began to feed");
            helper.assertTrue(h.isRemoved(), "the kill was not eaten (the hare's body lies there)");
            helper.assertTrue(helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(BlockPos.ZERO)).inflate(64.0)).isEmpty(),
                    "a taken hare dropped loot");
            SavannaMod.LOGGER.info("[eagle] the swoop: fly-in {} blocks off, at {} of the duet's speed; duet {} to {}, fed from {}, left at {}",
                    entry[0], entry[1], watch.startedAt, doneAt[0], fedFrom[0], leftAt[0]);
        });
    }

    /**
     * A miss (17:30): with "hunt.miss" the hare hears the stoop first and bolts; the eagle strikes the empty ground
     * (stoop_strike) and climbs away; no duet, the hare alive, the eagle not fed.
     */
    @GameTest(template = "arena", timeoutTicks = 1200, skyAccess = true)
    public static void aStoopTheHareHearsEndsInAStrikeAtEmptyGround(GameTestHelper helper) {
        TestClock.still(helper, 17.5);
        field(helper, 0, 0, 64, 64);
        BlockPos home = helper.absolutePos(new BlockPos(32, FEET, 32));
        ScrubHareEntity h = grazingHare(helper, 36, 32, -90.0F);
        MartialEagleEntity e = eagle(helper, 18.5, 11.0, 32.5, home, -90.0F);
        e.addTag("hunt.miss");
        boolean[] stooped = {false}, struck = {false}, duet = {false};
        helper.onEachTick(() -> {
            if (h.bolting() && h.led) {
                h.led = false;                              // it heard the wings: its own legs take it away
            }
            stooped[0] |= e.doing() == MartialEagleEntity.STOOP;
            struck[0] |= e.doing() == MartialEagleEntity.STRIKE;
            duet[0] |= e.duet().on();
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(stooped[0] && struck[0], "no stoop and strike: " + e.about() + " / hare " + h.about());
            helper.assertTrue(!duet[0], "a duet began on a hare that heard it coming");
            helper.assertTrue("CLIMBING".equals(e.phaseForTests()) || "SOARING".equals(e.phaseForTests()), "after its strike it is " + e.about());
            helper.assertTrue(h.isAlive() && !h.taken(), "the hare is dead");
        });
    }

    /** One giant tree in four has an eagle (the dice from its foot): 20,000 feet, a quarter within a hundredth. */
    @GameTest(template = "arena", timeoutTicks = 100)
    public static void oneGiantTreeInFourHasAnEagle(GameTestHelper helper) {
        RandomSource r = RandomSource.create(42L);
        int with = 0, n = 20000;
        for (int i = 0; i < n; i++) {
            if (EagleHomes.hasEagle(new BlockPos(r.nextInt(200000) - 100000, 60 + r.nextInt(40), r.nextInt(200000) - 100000))) {
                with++;
            }
        }
        double share = with / (double) n;
        helper.assertTrue(Math.abs(share - 0.25) < 0.01, "a share of " + share + " of giant trees have an eagle, not a quarter");
        helper.succeed();
    }
}

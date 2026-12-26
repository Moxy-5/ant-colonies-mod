package com.antcolonies.savanna.driver.life;

import static com.antcolonies.gametest.TestScenes.SURFACE;

import org.jetbrains.annotations.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.antcolonies.colony.Caste;
import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.LandReady;
import com.antcolonies.entity.AbstractAntEntity;
import com.antcolonies.gametest.AwayKit;
import com.antcolonies.gametest.TestClock;
import com.antcolonies.gametest.TestIsolation;
import com.antcolonies.gametest.TestScenes;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.curtain.CurtainSpace;
import com.antcolonies.savanna.curtain.LivingCurtain;
import com.antcolonies.savanna.animal.FieldCricketEntity;
import com.antcolonies.savanna.registry.SavannaEntities;
import com.antcolonies.savanna.driver.DriverGround;
import com.antcolonies.savanna.driver.hunt.BugInPieces;
import com.antcolonies.savanna.driver.hunt.BugLoads;
import com.antcolonies.savanna.driver.nest.DriverHome;
import com.antcolonies.savanna.driver.nest.DriverPlan;
import com.antcolonies.savanna.driver.trail.SmellTrail;
import com.antcolonies.savanna.driver.trail.SmellTrails;
import com.antcolonies.savanna.entity.DriverAntEntity;
import com.antcolonies.savanna.entity.DriverAntQueenEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The driver ants' colony life (docs/plans/driver-ants-game/nest-plan.md, section 9): what could break unseen. */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class DriverLifeTests {
    private static final int ANTS = 20;
    /** Clock hours: the raid sets out at 17:00 (day time 11000) and heads home at 4:18 (22300). */
    private static final double BEFORE_DUSK = 16.8, DUSK = 17.0, FIRST_LIGHT = 4.3;
    /** The open cell on the ground over the room's middle, and how wide the ground is there: a raid has some 28 blocks before it. */
    private static final BlockPos GROUND = new BlockPos(32, SURFACE, 12);
    private static final int WIDE = 64;
    /** A raid of twenty ants goes 38 blocks out; so far it must get, and so many ants must be this far out at once. */
    private static final double LONG = 30.0, FAR_OUT = 25.0;
    private static final int THERE = 3;
    /** So long, and the last fight is over (ticks; the alarm smell lasts 200). */
    private static final int SETTLED = 400;
    private static final int BESIDE = 14;

    /** A queen and 20 workers are put down as one colony; saved and loaded it is the same colony, plan and food too. */
    @GameTest(template = "arena", timeoutTicks = 200, skyAccess = true)
    public static void aDriverAntColonyIsOneColonyAndSurvivesASave(GameTestHelper helper) {
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                helper.setBlock(x, 0, z, Blocks.DIRT);
            }
        }
        DriverPlan plan = new DriverPlan(helper.absolutePos(new BlockPos(8, 1, 8)), Direction.NORTH, 11L, true, 4, 4, helper.absolutePos(new BlockPos(8, 1, 7)));
        Colony colony = DriverColonies.make(helper.getLevel(), Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(8, 1, 4))), plan, 20, false);
        helper.assertTrue(colony != null, "no colony");
        DriverFood.of(colony).orElseThrow().add(5);
        helper.runAfterDelay(60, () -> {
            helper.assertTrue(colony.getCount(Caste.WORKER) == 20, colony.getCount(Caste.WORKER) + " workers counted, not 20");
            int real = colony.population().realMembers(helper.getLevel()).size();
            helper.assertTrue(real == 20, real + " real workers, not 20");
            helper.assertTrue(colony.getQueen(helper.getLevel()) instanceof DriverAntQueenEntity, "no queen");
            CompoundTag saved = colony.save();
            Colony back = Colony.load(saved);
            helper.assertTrue(plan.equals(DriverHome.of(back).orElseThrow().plan()), "the plan came back as " + DriverHome.of(back).orElseThrow().plan());
            helper.assertTrue(DriverFood.of(back).orElseThrow().count() == 65, "food came back as " + DriverFood.of(back).orElseThrow().count());
            helper.assertTrue(back.save().equals(saved), "a second save differs");
            ColonyManager.get(helper.getLevel()).kill(helper.getLevel(), colony);
            helper.succeed();
        });
    }

    /** The nurses feed the queen, she lays an egg by herself, and it is hatched and fed till it is a worker more. */
    @GameTest(template = "arena", timeoutTicks = 10000, skyAccess = true)
    public static void theDriverAntQueenLaysAnEggThatBecomesAWorker(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        level.getServer().tickRateManager().setTickRate(2000.0F);
        Colony[] colony = new Colony[1];
        helper.startSequence().thenIdle(20).thenExecute(() -> colony[0] = livingInItsNest(helper)).thenWaitUntil(() -> {
            // (an egg that lies in its place, its clock started, need not wait out its three minutes)
            colony[0].brood().getEggs(level).stream().filter(egg -> egg.getHatchAt() > level.getGameTime()).forEach(egg -> egg.setHatchAt(level.getGameTime()));
            helper.assertTrue(colony[0].getCount(Caste.WORKER) > ANTS, "no new worker; " + colony[0].brood().countEggs(level) + " eggs, "
                    + colony[0].brood().getLarvae(level).stream().map(grub -> "a grub fed " + grub.getFed()).toList());
        }).thenExecute(() -> end(helper, colony[0])).thenSucceed();
    }

    /**
     * One raid: nobody sets out before dusk; a cricket on their way is caught, and it is food only once its parts lie in the room; and at first light
     * everybody is home again.
     */
    @GameTest(template = "arena", timeoutTicks = 24000, skyAccess = true)
    public static void theDriverAntsRaidFromDuskAndCarryTheirCatchIntoTheRoom(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        level.getServer().tickRateManager().setTickRate(2000.0F);
        TestClock clock = TestClock.still(helper, BEFORE_DUSK);
        Colony[] colony = new Colony[1];
        List<UUID> ants = new ArrayList<>();
        List<FieldCricketEntity> crickets = new ArrayList<>();
        int[] food = new int[1], most = new int[1];
        String[] early = new String[1];
        boolean[] laid = new boolean[1]; // (a part laid down at home is eaten after a while, and its food stays)
        helper.startSequence().thenIdle(20).thenExecute(() -> {
            colony[0] = livingInItsNest(helper);
            ants.addAll(antsOf(helper, colony[0]));
            while (colony[0].queenCare().feedQueen(level, false)) {
                // (the queen has eaten: what she takes from the food now is one piece an egg, less than comes in)
            }
            DriverFood.of(colony[0]).orElseThrow().add(40); // (so well off that nothing but a catch counts, see DriverRaid.cameHome)
            food[0] = DriverFood.of(colony[0]).orElseThrow().count();
        }).thenIdle(100).thenExecute(() -> {
            helper.assertTrue(!raid(colony[0]).isOn(), "they raid before dusk");
            clock.skipTo(DUSK);
        }).thenWaitUntil(() -> helper.assertTrue(farOut(helper, colony[0], ants) != null, "nobody is out at dusk; " + raid(colony[0]).describe() + where(helper, colony[0], ants)))
                .thenExecute(() -> crickets.add(cricketBy(helper, farOut(helper, colony[0], ants))))
                .thenWaitUntil(() -> {
                    helper.assertTrue(crickets.getFirst().isRemoved(), "it is not caught; " + raid(colony[0]).describe() + "; at " + helper.relativeVec(crickets.getFirst().position()) + "; " + crickets.getFirst().about() + where(helper, colony[0], ants));
                    int now = DriverFood.of(colony[0]).orElseThrow().count();
                    most[0] = Math.max(most[0], now);
                    laid[0] |= helper.getEntities(SavannaEntities.BUG_IN_PIECES.get()).stream().anyMatch(BugInPieces::served);
                    if (early[0] == null && now > food[0] && !laid[0]) {
                        early[0] = now + " food, it was " + food[0] + ", none of it at home; " + bodies(helper) + "; near: " + level.getEntitiesOfClass(BugInPieces.class,
                                new AABB(helper.absolutePos(GROUND)).inflate(48.0)).stream().map(body -> body.look() + (body.served() ? " laid" : " free") + " at " + helper.relativePos(body.blockPosition()).toShortString()).toList();
                    }
                    // (not by the food alone: the young eat of it meanwhile)
                    helper.assertTrue(now > food[0] && nothingOut(helper, colony[0]), "not all of it is home: " + now + " food, it was " + food[0] + "; " + raid(colony[0]).describe() + "; " + bodies(helper) + loads(helper, colony[0]));
                }).thenExecute(() -> {
                    helper.assertTrue(early[0] == null, "it was food before any of it was home: " + early[0]);
                    helper.assertTrue(most[0] <= food[0] + 36, "one cricket was worth " + (most[0] - food[0]));
                }).thenExecute(() -> {
                    raid(colony[0]).wholeNightPlayedForTests();
                    clock.skipTo(FIRST_LIGHT);
                }).thenIdle(100).thenExecute(() -> helper.assertTrue(raid(colony[0]).begins(level) != null, "their trail is gone as soon as it is light"))
                .thenWaitUntil(() -> allAreHome(helper, colony[0], ants))
                .thenExecute(() -> {
                    helper.assertTrue(helper.getEntities(SavannaEntities.BUG_IN_PIECES.get()).stream().allMatch(BugInPieces::served), "they left some of their catch out there; " + bodies(helper));
                    end(helper, colony[0]);
                }).thenSucceed();
    }

    /**
     * No limit on the catch (the user, 24 December 2026): after more than five bugs a cricket that comes to the middle of the road is caught as the first was; and
     * though it is caught just before first light, every part of every bug comes home.
     */
    @GameTest(template = "arena", timeoutTicks = 24000, skyAccess = true)
    public static void theDriverAntsCatchWhateverCrossesTheirRoadAllNight(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        level.getServer().tickRateManager().setTickRate(2000.0F);
        TestClock clock = TestClock.still(helper, DUSK);
        Colony[] colony = new Colony[1];
        List<UUID> ants = new ArrayList<>();
        List<FieldCricketEntity> crickets = new ArrayList<>();
        int[] before = new int[1];
        helper.startSequence().thenIdle(20).thenExecute(() -> {
            colony[0] = beforeOpenLand(helper, (out, side) -> 0, false);
            ants.addAll(antsOf(helper, colony[0]));
        }).thenWaitUntil(() -> {
            cricketsBy(helper, colony[0], ants, crickets, 7.0, 60.0);
            helper.assertTrue(raid(colony[0]).caught() > 5, "with crickets round them all the while they caught only " + raid(colony[0]).caught() + "; " + raid(colony[0]).describe() + where(helper, colony[0], ants));
        }).thenExecute(() -> {
            crickets.forEach(Entity::discard);
            crickets.clear();
        }).thenIdle(SETTLED).thenExecute(() -> before[0] = raid(colony[0]).caught()).thenWaitUntil(() -> {
            cricketsBy(helper, colony[0], ants, crickets, 12.0, 25.0);
            helper.assertTrue(raid(colony[0]).caught() > before[0], "after " + before[0] + " bugs they leave a cricket on the middle of their road alone; " + where(helper, colony[0], ants));
        }).thenExecute(() -> {
            crickets.forEach(Entity::discard);
            clock.skipTo(FIRST_LIGHT);
        }).thenIdle(100).thenWaitUntil(() -> {
            helper.assertTrue(nothingOut(helper, colony[0]), "not all of their catch is home: " + raid(colony[0]).describe() + "; " + bodies(helper) + loads(helper, colony[0]));
            allAreHome(helper, colony[0], ants);
        }).thenExecute(() -> end(helper, colony[0])).thenSucceed();
    }

    /** Always three crickets beside those who are so far from the hole (blocks, from and to); one that got away to elsewhere is taken out. */
    private static void cricketsBy(GameTestHelper helper, Colony colony, List<UUID> ants, List<FieldCricketEntity> crickets, double from, double to) {
        BlockPos hole = raid(colony).begins(helper.getLevel());
        if (hole == null || helper.getTick() % 20 != 0) {
            return;
        }
        java.util.function.Predicate<Entity> there = one -> {
            double far = Math.hypot(one.getX() - hole.getX(), one.getZ() - hole.getZ());
            return far >= from - 3.0 && far <= to + 3.0;
        };
        crickets.stream().filter(one -> !there.test(one)).forEach(Entity::discard);
        crickets.removeIf(one -> !one.isAlive());
        List<Entity> by = ants.stream().map(helper.getLevel()::getEntity).filter(one -> one instanceof DriverAntEntity ant && raid(colony).isOut(ant) && ant.onGround()
                && !colony.nest().isInside(helper.getLevel(), ant.blockPosition()) // (the room lies as far from the hole as the middle of the road)
                && Math.hypot(ant.getX() - hole.getX(), ant.getZ() - hole.getZ()) >= from && Math.hypot(ant.getX() - hole.getX(), ant.getZ() - hole.getZ()) <= to).toList();
        if (crickets.size() < 3 && !by.isEmpty()) {
            crickets.add(cricketBy(helper, (DriverAntEntity) by.get(helper.getLevel().random.nextInt(by.size()))));
        }
    }

    /** Where those on the raid are and what they do. */
    private static String where(GameTestHelper helper, Colony colony, List<UUID> ants) {
        return ants.stream().map(helper.getLevel()::getEntity).filter(one -> one instanceof DriverAntEntity ant && raid(colony).isOut(ant)).limit(4)
                .map(one -> "; " + helper.relativePos(one.blockPosition()).toShortString() + " " + ((DriverAntEntity) one).runningGoals()).reduce("", String::concat);
    }

    private static DriverRaid raid(Colony colony) {
        return DriverRaid.of(colony).orElseThrow();
    }

    /** One who is a little way out on the raid. */
    @Nullable
    private static DriverAntEntity farOut(GameTestHelper helper, Colony colony, List<UUID> ants) {
        return ants.stream().map(helper.getLevel()::getEntity).filter(one -> one instanceof DriverAntEntity ant && raid(colony).isOut(ant)
                && ant.blockPosition().getY() == helper.absolutePos(GROUND).getY() && !ant.blockPosition().closerThan(helper.absolutePos(GROUND), 5.0)).map(DriverAntEntity.class::cast).findFirst().orElse(null);
    }

    private static FieldCricketEntity cricketBy(GameTestHelper helper, DriverAntEntity ant) {
        FieldCricketEntity cricket = SavannaEntities.FIELD_CRICKET.get().create(helper.getLevel());
        cricket.moveTo(ant.getX() + 0.2, ant.getY(), ant.getZ(), 0.0F, 0.0F);
        cricket.setPersistenceRequired();
        helper.getLevel().addFreshEntity(cricket);
        return cricket;
    }

    /** No part of any bug lies outside or is on its way. */
    private static boolean nothingOut(GameTestHelper helper, Colony colony) {
        return helper.getEntities(SavannaEntities.BUG_IN_PIECES.get()).stream().allMatch(BugInPieces::served) && loads(helper, colony).isEmpty();
    }

    /** Who has a part in her jaws, and what she does. */
    private static String loads(GameTestHelper helper, Colony colony) {
        return TestIsolation.insectsOf(helper.getLevel(), colony, DriverAntEntity.class).stream().filter(ant -> ant.isCarrying(BugLoads.PART))
                .map(ant -> "; a " + ant.build() + " with " + ant.getLoad().item() + " at " + helper.relativeVec(ant.position()) + " " + ant.acts() + " " + ant.runningGoals() + (raid(colony).isOut(ant) ? "" : " no trail")).reduce("", String::concat);
    }

    private static List<String> bodies(GameTestHelper helper) {
        return helper.getEntities(SavannaEntities.BUG_IN_PIECES.get()).stream().map(body -> Integer.toBinaryString(body.parts()) + (body.served() ? " laid" : " free") + " at "
                + helper.relativePos(body.blockPosition()).toShortString()).toList();
    }

    /**
     * Over ground with steps of one block the raid becomes one long road, out one way only; at first light a dead cricket lies by its far end, farther
     * beside it than they smell a fresh one, and every part of it is still fetched, and everybody comes home that long way.
     */
    @GameTest(template = "arena", timeoutTicks = 20000, skyAccess = true)
    public static void theDriverAntsRaidGoesFarOutOverStepsAndEverythingComesHome(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        level.getServer().tickRateManager().setTickRate(2000.0F);
        TestClock clock = TestClock.still(helper, DUSK);
        Colony[] colony = new Colony[1];
        List<UUID> ants = new ArrayList<>();
        BugInPieces[] cricket = new BugInPieces[1];
        helper.startSequence().thenIdle(20).thenExecute(() -> {
            colony[0] = beforeOpenLand(helper, (out, side) -> out < 8 ? 0 : 1 + (out - 8) / 10 % 2, false);
            ants.addAll(antsOf(helper, colony[0]));
        }).thenWaitUntil(() -> isLong(helper, colony[0], ants)).thenExecute(() -> {
            BlockPos hole = raid(colony[0]).begins(level);
            Entity farthest = ants.stream().map(level::getEntity).filter(java.util.Objects::nonNull)
                    .max(java.util.Comparator.comparingDouble(ant -> ant.blockPosition().distSqr(hole))).orElseThrow();
            BugInPieces body = SavannaEntities.BUG_IN_PIECES.get().create(level);
            CompoundTag tag = new CompoundTag();
            tag.putString("look", "field_cricket");
            tag.putFloat("size", 1.0F);
            tag.putInt("parts", 0b111111111);
            body.load(tag);
            Vec3 at = Vec3.atBottomCenterOf(farthest.blockPosition().relative(farthest.getZ() < helper.getBounds().getCenter().z ? Direction.SOUTH : Direction.NORTH, BESIDE)); // (as high as there)
            body.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
            level.addFreshEntity(body);
            cricket[0] = body;
            clock.skipTo(FIRST_LIGHT);
        }).thenIdle(100).thenWaitUntil(() -> {
            helper.assertTrue(cricket[0].isRemoved() && level.getEntitiesOfClass(BugInPieces.class, helper.getBounds()).stream().allMatch(BugInPieces::served)
                    && loads(helper, colony[0]).isEmpty(), "not all of the cricket is home: " + Integer.toBinaryString(cricket[0].parts()) + loads(helper, colony[0]) + "; " + raid(colony[0]).describe());
            allAreHome(helper, colony[0], ants);
        }).thenExecute(() -> end(helper, colony[0])).thenSucceed();
    }

    /** A lake lies right before the hole: the raid heads past it and gets as far out as over dry land. */
    @GameTest(template = "arena", timeoutTicks = 9000, skyAccess = true)
    public static void theDriverAntsRaidHeadsPastALake(GameTestHelper helper) {
        helper.getLevel().getServer().tickRateManager().setTickRate(2000.0F);
        TestClock.still(helper, DUSK);
        Colony[] colony = new Colony[1];
        List<UUID> ants = new ArrayList<>();
        helper.startSequence().thenIdle(20).thenExecute(() -> {
            colony[0] = beforeOpenLand(helper, (out, side) -> 0, true);
            ants.addAll(antsOf(helper, colony[0]));
        }).thenWaitUntil(() -> isLong(helper, colony[0], ants)).thenExecute(() -> {
            BlockPos hole = raid(colony[0]).begins(helper.getLevel());
            double heading = SmellTrails.get(helper.getLevel()).trail(helper.getLevel(), ants.stream().map(helper.getLevel()::getEntity)
                    .filter(one -> one instanceof DriverAntEntity ant && raid(colony[0]).isOut(ant)).map(one -> ((DriverAntEntity) one).trail()).findFirst().orElseThrow()).heading();
            helper.assertTrue(DriverGround.runs(helper.getLevel(), hole, heading, (int) LONG) == (int) LONG, "it heads into the lake, at " + Math.round(Math.toDegrees(heading)) + " degrees");
            end(helper, colony[0]);
        }).thenSucceed();
    }

    /** The raid's trail is long, some are far out on it, and nobody who is a good way out goes another way than it heads. */
    private static void isLong(GameTestHelper helper, Colony colony, List<UUID> ants) {
        SmellTrail trail = ants.stream().map(helper.getLevel()::getEntity).filter(one -> one instanceof DriverAntEntity ant && raid(colony).isOut(ant)).findFirst()
                .map(one -> SmellTrails.get(helper.getLevel()).trail(helper.getLevel(), ((DriverAntEntity) one).trail())).orElse(null);
        helper.assertTrue(trail != null, "nobody is out; " + raid(colony).describe());
        List<BlockPos> out = ants.stream().map(helper.getLevel()::getEntity).filter(java.util.Objects::nonNull).map(ant -> ant.blockPosition().subtract(trail.home())).toList();
        long far = out.stream().filter(at -> Math.hypot(at.getX(), at.getZ()) >= FAR_OUT).count();
        helper.assertTrue(trail.front() >= LONG && far >= THERE, "the trail is " + Math.round(trail.front()) + " blocks long, and " + far + " are far out; " + out);
        helper.assertTrue(out.stream().filter(at -> Math.hypot(at.getX(), at.getZ()) >= FAR_OUT)
                .allMatch(at -> at.getX() * Math.cos(trail.heading()) + at.getZ() * Math.sin(trail.heading()) > 0.5 * Math.hypot(at.getX(), at.getZ())),
                "some went another way than " + Math.round(Math.toDegrees(trail.heading())) + " degrees: " + out);
    }

    /** Their finished nest near one side of the arena, and the whole length of it before the hole; how high the land lies there goes by how far out and how far to a side. */
    private static Colony beforeOpenLand(GameTestHelper helper, java.util.function.IntBinaryOperator rise, boolean lake) {
        ServerLevel level = helper.getLevel(); // (all in the world's own numbers: GameTestHelper.relativePos turns them round, BUGS 642)
        AABB arena = helper.getBounds();
        BlockPos middle = BlockPos.containing(arena.getCenter()).atY(helper.absolutePos(GROUND).getY());
        Direction front = Direction.SOUTH;
        Direction out = plan(middle, front).outward(DriverPlan.LEFT);
        DriverPlan plan = plan(middle.relative(out, -20), front);
        BlockPos mouth = plan.mouth(DriverPlan.LEFT);
        for (int along = -24; along <= 60; along++) {
            for (int side = -31; side <= 31; side++) {
                BlockPos at = mouth.relative(out, along).relative(out.getClockWise(), side);
                if (!arena.contains(Vec3.atCenterOf(at))) {
                    continue;
                }
                int up = along < 6 ? 0 : rise.applyAsInt(along, side);
                boolean wet = lake && along >= 12 && along <= 24 && side >= -10;
                for (int y = -SURFACE + 1; y <= 4; y++) {
                    level.setBlock(at.above(y), (y >= up ? Blocks.AIR : wet && y >= -3 ? Blocks.WATER : y == up - 1 ? Blocks.GRASS_BLOCK : Blocks.DIRT).defaultBlockState(), 2);
                }
            }
        }
        Colony colony = DriverColonies.make(level, Vec3.atBottomCenterOf(plan.waitPlace()), plan, ANTS, true);
        helper.assertTrue(colony != null && DriverHome.of(colony).orElseThrow().roomReady(), "the nest was not cut");
        return colony;
    }

    private static DriverPlan plan(BlockPos ground, Direction front) {
        return new DriverPlan(ground, front, 11L, true, 4, 4, ground.relative(front));
    }

    /** The tree stands over their nest, as in the wild, so that only one side of the hole is open: the raid goes out there, and nobody queues on its steps. */
    @GameTest(template = "arena", timeoutTicks = 3000, skyAccess = true)
    public static void driverAntsGoStraightOutOfTheirHole(GameTestHelper helper) {
        helper.getLevel().getServer().tickRateManager().setTickRate(2000.0F);
        TestClock.still(helper, DUSK);
        Colony[] colony = new Colony[1];
        List<UUID> ants = new ArrayList<>();
        helper.startSequence().thenIdle(20).thenExecute(() -> {
            colony[0] = livingInItsNest(helper);
            DriverPlan plan = DriverHome.of(colony[0]).orElseThrow().plan();
            BlockPos mouth = plan.mouth(DriverPlan.LEFT); // (in the world's own numbers: GameTestHelper.relativePos turns them round, BUGS 642)
            Direction inward = plan.outward(DriverPlan.LEFT).getOpposite();
            for (int deep = 2; deep <= 8; deep++) {
                for (int side = -4; side <= 4; side++) {
                    for (int up = 0; up < 4; up++) {
                        if (deep >= 5 || side != 0) { // (not over the slope)
                            helper.getLevel().setBlock(mouth.relative(inward, deep).relative(inward.getClockWise(), side).above(up), Blocks.OAK_LOG.defaultBlockState(), 3);
                        }
                    }
                }
            }
            ants.addAll(antsOf(helper, colony[0]));
        }).thenIdle(1200).thenExecute(() -> {
            helper.assertTrue(outside(helper, colony[0], ants) >= 6, "a minute after dusk only " + outside(helper, colony[0], ants) + " are outside; " + raid(colony[0]).describe() + where(helper, colony[0], ants));
            end(helper, colony[0]);
        }).thenSucceed();
    }

    /** Dead crickets lie on the slope of their own hole, where nobody finds flat ground to stand on: every part of them comes into the room all the same. */
    @GameTest(template = "arena", timeoutTicks = 14000, skyAccess = true)
    public static void driverAntsTakeDeadBugsApartOnASlope(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        level.getServer().tickRateManager().setTickRate(2000.0F);
        TestClock.still(helper, DUSK);
        Colony[] colony = new Colony[1];
        List<BugInPieces> crickets = new ArrayList<>();
        helper.startSequence().thenIdle(20).thenExecute(() -> {
            colony[0] = livingInItsNest(helper);
            DriverPlan plan = DriverHome.of(colony[0]).orElseThrow().plan();
            for (int n = 0; n < 6; n++) { // (each somewhere else, turned another way)
                BugInPieces body = SavannaEntities.BUG_IN_PIECES.get().create(level);
                CompoundTag tag = new CompoundTag();
                tag.putString("look", "field_cricket");
                tag.putFloat("size", 1.0F);
                tag.putInt("parts", 0b111111111);
                body.load(tag);
                Vec3 at = Vec3.atBottomCenterOf(plan.ramp(DriverPlan.LEFT, 1 + n % 3).above());
                body.moveTo(at.x + (level.random.nextDouble() - 0.5) * 0.7, at.y, at.z + (level.random.nextDouble() - 0.5) * 0.7, level.random.nextFloat() * 360.0F, 0.0F);
                level.addFreshEntity(body);
                crickets.add(body);
            }
        }).thenWaitUntil(() -> helper.assertTrue(crickets.stream().allMatch(Entity::isRemoved) && helper.getEntities(SavannaEntities.BUG_IN_PIECES.get()).stream().allMatch(BugInPieces::served),
                "still there: " + crickets.stream().filter(one -> !one.isRemoved()).map(one -> Integer.toBinaryString(one.parts()) + " at " + helper.relativeVec(one.position())).toList() + "; " + bodies(helper) + loads(helper, colony[0])))
                .thenExecute(() -> end(helper, colony[0])).thenSucceed();
    }

    /** The game is saved and loaded with many of them out on the raid: they are still out on it, and everybody finds home, nobody is lost or counted twice. */
    @GameTest(template = "arena", timeoutTicks = 12000, skyAccess = true)
    public static void driverAntsLoadedInTheMiddleOfARaidAllComeHome(GameTestHelper helper) {
        helper.getLevel().getServer().tickRateManager().setTickRate(2000.0F);
        TestClock clock = TestClock.still(helper, DUSK);
        Colony[] colony = new Colony[1];
        List<UUID> ants = new ArrayList<>();
        helper.startSequence().thenIdle(20).thenExecute(() -> {
            colony[0] = livingInItsNest(helper);
            ants.addAll(antsOf(helper, colony[0]));
        }).thenWaitUntil(() -> helper.assertTrue(outside(helper, colony[0], ants) >= 6, "only " + outside(helper, colony[0], ants) + " ants outside; "
                + raid(colony[0]).describe() + where(helper, colony[0], ants))).thenExecute(() -> {
            colony[0] = savedAndLoaded(helper, colony[0]);
            helper.assertTrue(raid(colony[0]).goesOut(), "right after the load everybody is sent home");
        }).thenIdle(100).thenExecute(() -> helper.assertTrue(raid(colony[0]).isOn() && ants.stream().map(helper.getLevel()::getEntity).filter(one -> one instanceof DriverAntEntity ant
                && raid(colony[0]).isOut(ant)).count() >= 6, "after the load the raid is over; " + raid(colony[0]).describe()))
                .thenWaitUntil(() -> helper.assertTrue(outside(helper, colony[0], ants) >= 6, "after the load only " + outside(helper, colony[0], ants) + " are outside"))
                .thenExecute(() -> clock.skipTo(FIRST_LIGHT)).thenWaitUntil(() -> allAreHome(helper, colony[0], ants))
                .thenExecute(() -> end(helper, colony[0])).thenSucceed();
    }

    /** The room is dug: the queen walks in from the trunk by herself and lies down; one living curtain hangs over her, the same one after a save and load, none when the colony is gone. */
    @GameTest(template = "arena", timeoutTicks = 4000, skyAccess = true)
    public static void aDriverAntNestHasOneCurtainAlsoAfterASaveAndNoneWhenTheColonyEnds(GameTestHelper helper) {
        Colony[] colony = new Colony[1];
        UUID[] first = new UUID[1];
        helper.getLevel().getServer().tickRateManager().setTickRate(2000.0F);
        helper.startSequence().thenIdle(20).thenExecute(() -> {
            colony[0] = inItsNest(helper, false);
            DriverHome.of(colony[0]).orElseThrow().cutNow(helper.getLevel(), ANTS);
        }).thenWaitUntil(() -> helper.assertTrue(colony[0].getQueen(helper.getLevel()) instanceof DriverAntQueenEntity queen
                && DriverQueenGoal.liesAt(queen, DriverHome.of(colony[0]).orElseThrow().plan()), "she does not lie in her place; " + DriverLifeCommands.describe(helper.getLevel(), colony[0])))
                .thenWaitUntil(() -> helper.assertTrue(curtains(helper).size() == 1, curtains(helper).size() + " curtains over the queen, not 1"))
                .thenExecute(() -> knowsItsRoom(curtains(helper).get(0), helper))
                .thenExecute(() -> {
                    first[0] = curtains(helper).get(0).getUUID();
                    colony[0] = savedAndLoaded(helper, colony[0]);
                }).thenIdle(60).thenExecute(() -> {
                    helper.assertTrue(curtains(helper).size() == 1, curtains(helper).size() + " curtains after a save, not 1");
                    LivingCurtain known = DriverLife.of(colony[0]).orElseThrow().curtain(helper.getLevel());
                    helper.assertTrue(known != null && known.getUUID().equals(first[0]), "after a save the colony has another curtain");
                    knowsItsRoom(known, helper);
                    end(helper, colony[0]);
                }).thenIdle(2)
                .thenExecute(() -> helper.assertTrue(curtains(helper).isEmpty(), "a curtain still hangs, but the colony is gone")).thenSucceed();
    }

    /**
     * Under a tree of new land a colony appears by itself: not before the land round it is made, still after the world was closed in between, only one
     * though a second tree near it rolled one too; its queen lies in her room, and its ants come out of the numbers.
     */
    @GameTest(template = "arena", timeoutTicks = 1200, skyAccess = true, batch = "wild_driver_nests")
    public static void aDriverAntColonyAppearsUnderATreeOfNewLandByItself(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TestClock.still(helper, 10.0);
        BlockPos middle = new BlockPos(32, SURFACE, 32), foot = helper.absolutePos(middle), second = foot.east(12);
        TestScenes.shapeGround(helper, WIDE, (x, z) -> 0);
        for (int y = 0; y < 4; y++) {
            level.setBlockAndUpdate(foot.above(y), Blocks.ACACIA_LOG.defaultBlockState());
            level.setBlockAndUpdate(second.above(y), Blocks.ACACIA_LOG.defaultBlockState());
        }
        LandReady.pretendNotReadyForTests(foot, 1, true);
        WildDriverNests.lay(level, foot);
        WildDriverNests.closing(level); // (the world closes before the book was looked at)
        WildDriverNests.lay(level, second);
        helper.startSequence().thenIdle(40).thenExecute(() -> {
            LandReady.pretendNotReadyForTests(foot, 1, false);
            helper.assertTrue(wild(helper) == null, "a colony in land that is not made yet");
            WildDriverNests book = WildDriverNests.load(WildDriverNests.get(level).save(new CompoundTag(), level.registryAccess()), level.registryAccess());
            helper.assertTrue(book.waitsFor(foot) && book.waitsFor(second), "a place is lost when the world is saved");
        }).thenWaitUntil(() -> helper.assertTrue(wild(helper) != null && !WildDriverNests.get(level).waitsFor(second), "no colony under the tree")).thenExecute(() -> {
            Colony colony = wild(helper);
            int ants = colony.getCount(Caste.WORKER);
            helper.assertTrue(ants >= WildDriverNests.FEWEST && ants <= WildDriverNests.MOST, ants + " ants");
            helper.assertTrue(DriverHome.of(colony).orElseThrow().roomReady(), "its room is not dug");
            colony.population().setOnForTests(true); // (as in a game: the numbers come out as real ants)
        }).thenWaitUntil(() -> {
            Colony colony = wild(helper);
            helper.assertTrue(colony.getQueen(level) instanceof DriverAntQueenEntity queen && DriverQueenGoal.liesAt(queen, DriverHome.of(colony).orElseThrow().plan()), "the queen does not lie in her place");
            helper.assertTrue(antsOf(helper, colony).size() >= 10, antsOf(helper, colony).size() + " real ants came out");
        }).thenExecute(() -> {
            long colonies = ColonyManager.get(level).getColonies().stream().filter(one -> one.getCenter().closerThan(foot, 48)).count();
            helper.assertTrue(colonies == 1, colonies + " colonies, not 1");
            end(helper, wild(helper));
        }).thenSucceed();
    }

    @Nullable
    private static Colony wild(GameTestHelper helper) {
        BlockPos foot = helper.absolutePos(new BlockPos(32, SURFACE, 32));
        return ColonyManager.get(helper.getLevel()).getColonies().stream().filter(one -> one.getCenter().closerThan(foot, 30)).findFirst().orElse(null);
    }

    // --- what the tests share ---

    /** Deep soil, a finished nest in it that looks south, and a queen with her twenty at home. */
    private static Colony livingInItsNest(GameTestHelper helper) {
        return inItsNest(helper, true);
    }

    /** The same; {@code home} false: they stand before the trunk and nothing is dug. */
    private static Colony inItsNest(GameTestHelper helper, boolean home) {
        TestScenes.shapeGround(helper, WIDE, (x, z) -> 0);
        DriverPlan plan = new DriverPlan(helper.absolutePos(GROUND), Direction.SOUTH, 11L, true, 4, 4, helper.absolutePos(GROUND.south()));
        Colony colony = DriverColonies.make(helper.getLevel(), Vec3.atBottomCenterOf(plan.waitPlace()), plan, ANTS, home);
        helper.assertTrue(colony != null, "no colony");
        helper.assertTrue(!home || DriverHome.of(colony).orElseThrow().roomReady(), "the nest was not cut");
        helper.assertTrue(antsOf(helper, colony).size() == ANTS, antsOf(helper, colony).size() + " real ants, not " + ANTS);
        return colony;
    }

    private static List<UUID> antsOf(GameTestHelper helper, Colony colony) {
        return TestIsolation.insectsOf(helper.getLevel(), colony, DriverAntEntity.class).stream().map(Entity::getUUID).toList();
    }

    /** With twenty ants the front row and one side are still soil, and only the first hole, the left one, is dug. */
    private static void knowsItsRoom(LivingCurtain curtain, GameTestHelper helper) {
        CurtainSpace room = curtain.room();
        helper.assertTrue(room.leftHole() && !room.rightHole() && room.left() == -2.0F && room.right() == 1.0F && room.back() == -1.5F && room.front() == 0.5F,
                "the curtain takes the room for " + room);
    }

    private static List<LivingCurtain> curtains(GameTestHelper helper) {
        return helper.getLevel().getEntitiesOfClass(LivingCurtain.class, new AABB(helper.absolutePos(GROUND)).inflate(8.0));
    }

    private static long outside(GameTestHelper helper, Colony colony, List<UUID> ants) {
        return ants.stream().map(helper.getLevel()::getEntity).filter(ant -> ant != null && !colony.nest().isInside(helper.getLevel(), ant.blockPosition())).count();
    }

    /** Each of these ants lives and is in the nest, the raid is over, and the colony counts them all. */
    private static void allAreHome(GameTestHelper helper, Colony colony, List<UUID> ants) {
        for (UUID id : ants) {
            Entity ant = helper.getLevel().getEntity(id);
            helper.assertTrue(ant != null && ant.isAlive(), "an ant is lost");
            helper.assertTrue(colony.nest().isInside(helper.getLevel(), ant.blockPosition()), "an ant is not home, she is at " + helper.relativePos(ant.blockPosition()).toShortString()
                    + " doing " + ((DriverAntEntity) ant).runningGoals());
        }
        helper.assertTrue(!raid(colony).isOn(), "all are home and the raid is not over");
        int real = antsOf(helper, colony).size(), counted = colony.getCount(Caste.WORKER); // (a young one may have grown up meanwhile)
        helper.assertTrue(real == counted && counted >= ANTS, counted + " workers counted, " + real + " are there");
    }

    /** The colony, its queen, its ants and its curtain are written down, taken out of the world and read back, as when the player quits and comes again. */
    private static Colony savedAndLoaded(GameTestHelper helper, Colony colony) {
        ServerLevel level = helper.getLevel();
        List<Entity> all = new ArrayList<>(TestIsolation.insectsOf(level, colony, AbstractAntEntity.class));
        all.addAll(curtains(helper));
        List<CompoundTag> saved = new ArrayList<>();
        for (Entity one : all) {
            CompoundTag tag = new CompoundTag();
            helper.assertTrue(one.save(tag), one + " is not saved");
            saved.add(tag);
        }
        Colony back = Colony.load(colony.save());
        all.forEach(Entity::discard);
        ColonyManager.get(level).replaceForTests(back);
        saved.forEach(tag -> AwayKit.loadAgain(level, tag));
        return back;
    }

    private static void end(GameTestHelper helper, Colony colony) {
        ColonyManager.get(helper.getLevel()).kill(helper.getLevel(), colony);
    }
}

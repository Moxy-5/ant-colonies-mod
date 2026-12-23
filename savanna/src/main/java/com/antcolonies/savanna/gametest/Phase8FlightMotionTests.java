package com.antcolonies.savanna.gametest;

import java.util.UUID;
import java.util.function.Predicate;

import com.antcolonies.colony.LineageBrood.Sex;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.colony.Phase8FlightClock;
import com.antcolonies.savanna.colony.Phase8FlightMotion;
import com.antcolonies.savanna.colony.Phase8FlightMotion.Action;
import com.antcolonies.savanna.colony.Phase8FlightProgress;
import com.antcolonies.savanna.colony.Phase8FlightProgress.Course;
import com.antcolonies.savanna.colony.Phase8FlightProgress.Stage;
import com.antcolonies.savanna.colony.Phase8Tandem;
import com.antcolonies.savanna.colony.Phase8Tandem.Observation;
import com.antcolonies.savanna.entity.TermiteAlateEntity;
import com.antcolonies.savanna.registry.SavannaEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public final class Phase8FlightMotionTests {
    /**
     * Dormant physical helper proof: a prepared adult and prepared course, inert gameplay owner.
     * It proves the actual physics/guards only, not weather, launch authority or an unassisted flight.
     */
    @GameTest(template = "arena", skyAccess = true, timeoutTicks = 700)
    public static void phase8FlightMotionSweepsBlocksAndLandsOnce(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos mound = h.absolutePos(new BlockPos(18, 18, 24));
        BlockPos outlet = mound.east(8);
        BlockPos landing = mound.east(21);
        var space = new AABB(mound.offset(-2, -4, -5)).minmax(new AABB(mound.offset(25, 18, 5)));
        Predicate<AABB> allowed = box -> inside(space, box);
        var alate = spawn(h, UUID.randomUUID(), Sex.FEMALE,
                new Vec3(outlet.getX() + .1163, outlet.getY() - 1.99, outlet.getZ() + .4924));
        var id = alate.getUUID();
        var course = new Course(mound, outlet, landing, mound.getY() + 15);
        for (int dy = -2; dy <= 2; dy++) level.setBlockAndUpdate(outlet.above(dy), Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(outlet.below(3), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(landing, Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(landing.below(), Blocks.STONE.defaultBlockState());
        alate.move(MoverType.SELF, new Vec3(0, -.03, 0));
        h.assertTrue(alate.onGround() && Phase8FlightMotion.emergence(level, alate, outlet, allowed)
                == Phase8FlightMotion.Clearance.CLEAR, "native off-center feet with a fully contained body cannot take off");
        var straddler = spawn(h, UUID.randomUUID(), Sex.FEMALE,
                new Vec3(outlet.getX() + .04, outlet.getY() - 1.99, outlet.getZ() + .50));
        straddler.move(MoverType.SELF, new Vec3(0, -.03, 0));
        BlockPos adjacent = outlet.below(2).west();
        level.setBlockAndUpdate(adjacent, Blocks.STONE.defaultBlockState());
        h.assertTrue(straddler.onGround() && Phase8FlightMotion.emergence(level, straddler, outlet, allowed)
                == Phase8FlightMotion.Clearance.OUTSIDE, "straddling a solid boundary was accepted");
        straddler.discard();
        // For this first physical check touch the obstruction with the actual swept body volume.
        var solid = outlet.below();
        level.setBlockAndUpdate(solid, Blocks.STONE.defaultBlockState());
        h.assertTrue(Phase8FlightMotion.plan(level, alate, mound, outlet, level.getGameTime(), allowed).isEmpty(),
                "blocked emergence column planned a takeoff");
        level.setBlockAndUpdate(solid, Blocks.AIR.defaultBlockState());

        h.onEachTick(new Runnable() {
            Phase8FlightProgress row = Phase8FlightProgress.departure(id, alate.natal(), Sex.FEMALE, 1,
                    level.getGameTime(), level.getGameTime(), course, null);
            int moves;
            boolean checkedSolid;
            boolean checkedWater;
            int stages;
            long landedAt = -1;

            @Override public void run() {
                long now = level.getGameTime();
                h.assertTrue(level.getEntity(id) == alate && alate.isAlive(), "physical alate changed during controlled flight");
                if (row.stage() == Stage.GROUNDED) {
                    h.assertTrue(alate.blockPosition().equals(landing) && row.shedAt() == landedAt
                            && Phase8FlightMotion.inspect(level, alate, row, allowed).action() == Action.INACTIVE,
                            "grounded state tried to emit another flight/landing");
                    h.assertTrue(alate.onGround() && alate.getHealth() == alate.getMaxHealth(),
                            "The first ordinary floor contact charged flight descent as fall damage");
                    if (now - landedAt > 10) h.succeed();
                    return;
                }
                if (!checkedSolid && alate.getY() + alate.getBbHeight() + .24 > outlet.getY() - 1
                        && row.stage() == Stage.ASCEND) {
                    level.setBlockAndUpdate(solid, Blocks.STONE.defaultBlockState());
                    var blocked = Phase8FlightMotion.inspect(level, alate, row, allowed);
                    h.assertTrue(blocked.action() == Action.BLOCKED && blocked.next() == null, "swept solid did not stop flight");
                    level.setBlockAndUpdate(solid, Blocks.WATER.defaultBlockState());
                    h.assertTrue(Phase8FlightMotion.inspect(level, alate, row, allowed).action() == Action.BLOCKED,
                            "swept water did not stop flight");
                    level.setBlockAndUpdate(solid, Blocks.AIR.defaultBlockState());
                    checkedSolid = true;
                    checkedWater = true;
                }
                var step = Phase8FlightMotion.inspect(level, alate, row, allowed);
                if (step.action() == Action.MOVE) {
                    h.assertTrue(step.delta().lengthSqr() <= .24 * .24 + 1.0e-10
                            && Phase8FlightMotion.move(level, alate, row, step, allowed), "no native bounded step");
                    h.assertTrue(alate.fallDistance == 0, "A fresh powered flight step accumulated a free fall");
                    moves++;
                } else if (step.action() == Action.ADVANCE || step.action() == Action.LANDED) {
                    h.assertTrue(step.next() != null && step.next().member().equals(id), "one physical member was lost");
                    row = Phase8FlightProgress.read(step.next().save(), now).orElseThrow();
                    stages++;
                    SavannaMod.LOGGER.info("[p8-flight-controlled] t={} body={} stage={} moves={} pos={} shed={}",
                            now, alate.getUUID(), row.stage(), moves, alate.position(), row.shedAt());
                    if (step.action() == Action.LANDED) {
                        h.assertTrue(stages == 3 && checkedSolid && checkedWater && moves > 100,
                                "course skipped native movement, gates or stages");
                        landedAt = now;
                        // Inert motion fixture: reproduce the later vanilla gravity contact with
                        // native collision (no pose or damage override), then verify actual HP/touch.
                        alate.move(MoverType.SELF, new Vec3(0, -.08, 0));
                    }
                } else {
                    h.assertTrue(step.action() == Action.INACTIVE && now == row.departedAt(),
                            "unexpected bound on controlled open course: " + step.action() + " " + alate.position());
                }
            }
        });
    }

    @GameTest(template = "arena", skyAccess = true, timeoutTicks = 120)
    public static void phase8TandemRequiresRealContactAndMissingStaysUnknown(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos ground = h.absolutePos(new BlockPos(23, 18, 22));
        var space = new AABB(ground.offset(-2, -2, -2)).minmax(new AABB(ground.offset(8, 4, 2)));
        Predicate<AABB> allowed = box -> inside(space, box);
        var natal = UUID.randomUUID();
        var a = spawn(h, natal, Sex.FEMALE, new Vec3(ground.getX() + .20, ground.getY() + .01, ground.getZ() + .50));
        var b = spawn(h, natal, Sex.MALE, new Vec3(ground.getX() + .80, ground.getY() + .01, ground.getZ() + .50));
        level.setBlockAndUpdate(ground.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(ground, Blocks.AIR.defaultBlockState());
        // Real contact with the floor; no synthetic on-ground flag.
        a.move(MoverType.SELF, new Vec3(0, -.03, 0));
        b.move(MoverType.SELF, new Vec3(0, -.03, 0));
        var now = level.getGameTime();
        var c = new Course(ground.west(21), ground.west(13), ground, ground.getY() + 15);
        var her = new Phase8FlightProgress(a.getUUID(), a.natal(), a.sex(), 1, now - 3, now - 2,
                c, Stage.GROUNDED, now - 1, now - 1, null);
        var his = new Phase8FlightProgress(b.getUUID(), b.natal(), b.sex(), 1, now - 3, now - 2,
                c, Stage.GROUNDED, now - 1, now - 1, UUID.randomUUID());
        var pairId = UUID.randomUUID();
        level.setBlockAndUpdate(ground, Blocks.GLASS_PANE.defaultBlockState());
        h.assertTrue(Phase8Tandem.tryPair(level, pairId, a, her, b, his, allowed).isEmpty(),
                "pane between actual nearby bodies permitted contact");
        level.setBlockAndUpdate(ground, Blocks.AIR.defaultBlockState());
        var pair = Phase8Tandem.tryPair(level, pairId, a, her, b, his, allowed).orElseThrow();
        h.assertTrue(a.onGround() && b.onGround() && pair.female().natal().equals(pair.male().natal()),
                "actual same-mound contact not supported");
        h.runAfterDelay(2, () -> {
            var absent = Phase8Tandem.observe(level, pair, a, null, allowed);
            h.assertTrue(absent.observation() == Observation.UNKNOWN && absent.current().separatedSince() < 0
                    && absent.current().id().equals(pairId), "unavailable peer broke one reciprocal link");
            h.runAfterDelay(2, () -> {
                var present = Phase8Tandem.observe(level, absent.current(), a, b, allowed);
                h.assertTrue(present.observation() == Observation.CONTACT && present.current().id().equals(pairId),
                        "returning exact same loaded body did not rejoin reciprocal observation");
                SavannaMod.LOGGER.info("[p8-tandem-controlled] t={} pair={} female={} male={} natal={} wall rejected, absent unknown, contact returned",
                        level.getGameTime(), pairId, a.getUUID(), b.getUUID(), natal);
                h.succeed();
            });
        });
    }

    /** Prepared contact guard only: real tracked entities and real pane; no live departure or pair owner. */
    @GameTest(template = "arena", skyAccess = true, timeoutTicks = 540)
    public static void phase8TandemTimeoutRequiresConsecutiveKnownSeparation(GameTestHelper h) {
        var level = h.getLevel();
        var ground = h.absolutePos(new BlockPos(23, 18, 22));
        var space = new AABB(ground.offset(-3, -2, -3)).minmax(new AABB(ground.offset(8, 4, 3)));
        Predicate<AABB> allowed = box -> inside(space, box);
        level.setBlockAndUpdate(ground.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(ground, Blocks.AIR.defaultBlockState());
        var female = spawn(h, UUID.randomUUID(), Sex.FEMALE,
                new Vec3(ground.getX() + .20, ground.getY() + .01, ground.getZ() + .50));
        var male = spawn(h, UUID.randomUUID(), Sex.MALE,
                new Vec3(ground.getX() + .80, ground.getY() + .01, ground.getZ() + .50));
        female.setNoAi(true);
        male.setNoAi(true);
        male.move(MoverType.SELF, new Vec3(0, -.03, 0));
        female.move(MoverType.SELF, new Vec3(0, -.03, 0));
        long now = level.getGameTime();
        var course = new Course(ground.west(21), ground.west(13), ground, ground.getY() + 15);
        var f = new Phase8FlightProgress(female.getUUID(), female.natal(), female.sex(), 1,
                now - 3, now - 2, course, Stage.GROUNDED, now - 1, now - 1, null);
        var m = new Phase8FlightProgress(male.getUUID(), male.natal(), male.sex(), 1,
                now - 3, now - 2, course, Stage.GROUNDED, now - 1, now - 1, UUID.randomUUID());
        var pair = Phase8Tandem.tryPair(level, UUID.randomUUID(), female, f, male, m, allowed).orElseThrow();
        var saved = male.saveWithoutId(new CompoundTag());
        male.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
        var linked = new Phase8Tandem.Pair[]{pair};
        long[] separatedAt = {-1};
        final int wait = Phase8FlightClock.CONTACT_TIMEOUT_TICKS + 15;
        h.onEachTick(() -> {
            var tick = h.getTick();
            if (tick <= 0) return;
            if (tick <= wait) {
                h.assertTrue(level.getEntity(male.getUUID()) == null && female.isAlive(), "Missing control still tracked the male");
                var seen = Phase8Tandem.observe(level, linked[0], female, null, allowed);
                h.assertTrue(seen.observation() == Observation.UNKNOWN && seen.current().separatedSince() == -1
                        && seen.current().id().equals(pair.id()), "Time while the real male was unavailable released one link");
                linked[0] = seen.current();
                return;
            }
            if (tick == wait + 1) {
                var reopened = SavannaEntities.TERMITE_ALATE.get().create(level);
                reopened.load(saved);
                h.assertTrue(level.addFreshEntity(reopened) && reopened.getUUID().equals(male.getUUID()),
                        "Could not re-enter the same serialized prepared member");
                return;
            }
            var entity = level.getEntity(male.getUUID());
            h.assertTrue(entity instanceof TermiteAlateEntity && entity.isAlive(),
                    "Known separate period needs both live original identities tracked");
            var partner = (TermiteAlateEntity) entity;
            if (tick == wait + 2) {
                var seen = Phase8Tandem.observe(level, linked[0], female, partner, allowed);
                h.assertTrue(seen.observation() == Observation.CONTACT, "Returning same body did not resume real contact");
                linked[0] = seen.current();
                level.setBlockAndUpdate(ground, Blocks.GLASS_PANE.defaultBlockState());
                return;
            }
            var seen = Phase8Tandem.observe(level, linked[0], female, partner, allowed);
            long t = level.getGameTime();
            if (separatedAt[0] < 0) separatedAt[0] = t;
            if (t < separatedAt[0] + Phase8FlightClock.CONTACT_TIMEOUT_TICKS) {
                h.assertTrue(seen.observation() == Observation.SEPARATED && seen.current().separatedSince() == separatedAt[0]
                        && seen.current().id().equals(pair.id()), "Lost timing or separated early under actual known occlusion");
                linked[0] = seen.current();
                return;
            }
            h.assertTrue(seen.observation() == Observation.RELEASE && seen.current().id().equals(pair.id()),
                    "Known continuous separation never returned one reciprocal release request");
            SavannaMod.LOGGER.info("[p8-tandem-controlled] pair={} absentTicks={} firstKnownSeparation={} release={} liveFemale={} liveMale={}",
                    pair.id(), wait, separatedAt[0], t, female.getUUID(), partner.getUUID());
            h.succeed();
        });
    }

    private static boolean inside(AABB border, AABB box) {
        return box.minX >= border.minX && box.minY >= border.minY && box.minZ >= border.minZ
                && box.maxX <= border.maxX && box.maxY <= border.maxY && box.maxZ <= border.maxZ;
    }

    private static TermiteAlateEntity spawn(GameTestHelper h, UUID natal, Sex sex, Vec3 at) {
        ServerLevel level = h.getLevel();
        var body = SavannaEntities.TERMITE_ALATE.get().create(level);
        body.bind(UUID.randomUUID(), natal, sex);
        body.moveTo(at.x, at.y, at.z, 0, 0);
        h.assertTrue(level.addFreshEntity(body), "could not prepare the single intended inert physical alate");
        return body;
    }
}

package com.antcolonies.savanna.gametest;

import com.antcolonies.entity.load.CarriedLoad;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.FieldCricketEntity;
import com.antcolonies.savanna.driver.hunt.BugInPieces;
import com.antcolonies.savanna.driver.hunt.BugLoads;
import com.antcolonies.savanna.driver.hunt.Catch;
import com.antcolonies.savanna.driver.hunt.HelpCarryGoal;
import com.antcolonies.savanna.driver.hunt.PreyBug;
import com.antcolonies.savanna.driver.trail.PlainAnts;
import com.antcolonies.savanna.driver.trail.SmellTrail;
import com.antcolonies.savanna.driver.trail.SmellTrails;
import com.antcolonies.savanna.entity.DriverAntEntity;
import com.antcolonies.savanna.registry.SavannaEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.stream.IntStream;

/** Driver ants catch a cricket and carry it home (docs/plans/driver-ants-behaviour.md, steps 2 and 3). */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class CricketCatchTests {
    private static final BlockPos HOME = new BlockPos(32, 1, 32);

    private static void ground(GameTestHelper helper) {
        for (int x = 4; x < 61; x++) {
            for (int z = 4; z < 61; z++) {
                helper.setBlock(x, 0, z, Blocks.DIRT);
            }
        }
    }

    private static FieldCricketEntity cricketBy(GameTestHelper helper, DriverAntEntity ant) {
        FieldCricketEntity cricket = SavannaEntities.FIELD_CRICKET.get().create(helper.getLevel());
        cricket.moveTo(ant.getX() + 0.3, ant.getY(), ant.getZ(), 0.0F, 0.0F);
        cricket.setPersistenceRequired();
        helper.getLevel().addFreshEntity(cricket);
        return cricket;
    }

    private static boolean busyWithIt(DriverAntEntity ant) {
        return List.of("bite", "clamp_hold", "let_go").contains(ant.acts());
    }

    /**
     * One of them comes upon a cricket, the others come running, it is held down and dies in their jaws; there it becomes a body in pieces, they
     * pull it apart, every one of its nine parts is laid down at home, and they walk their trail again.
     */
    @GameTest(template = "arena", timeoutTicks = 9000, skyAccess = true)
    public static void driverAntsCatchACricketAndEveryPartGoesHome(GameTestHelper helper) {
        ground(helper);
        BlockPos home = helper.absolutePos(HOME);
        List<DriverAntEntity> ants = PlainAnts.make(helper.getLevel(), home, 14);
        FieldCricketEntity[] cricket = {null};
        int[] most = {0}, deadAt = {0}, openAt = {0}, handed = {0}, atHome = {0};
        Vec3[] diedAt = {null};
        double[] moved = {0.0};
        helper.onEachTick(() -> {
            if (cricket[0] == null) {
                if (SmellTrails.get(helper.getLevel()).trail(helper.getLevel(), ants.getFirst().trail()).longest() >= 5) {
                    cricket[0] = cricketBy(helper, ants.stream().filter(ant -> !ant.blockPosition().closerThan(home, 3.0)).findFirst().orElse(ants.getFirst()));
                }
                return;
            }
            most[0] = Math.max(most[0], Catch.holdersForTests(cricket[0]));
            if (deadAt[0] == 0 && cricket[0].isDeadOrDying()) {
                deadAt[0] = (int) helper.getTick();
                diedAt[0] = cricket[0].position();
            }
            if (diedAt[0] != null && !cricket[0].isRemoved()) {
                moved[0] = Math.max(moved[0], cricket[0].position().distanceTo(diedAt[0]));
            }
            for (BugInPieces body : bodies(helper)) {
                if (openAt[0] == 0) {
                    openAt[0] = (int) helper.getTick();
                    handed[0] = (int) IntStream.range(0, 6).filter(leg -> body.pulledBy(leg) != 0).count();
                    moved[0] = Math.max(moved[0], body.position().distanceTo(diedAt[0]));
                }
                if (body.served() && body.blockPosition().closerThan(home, 2.0)) {
                    atHome[0] |= body.parts();
                }
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(cricket[0] != null, "no trail yet");
            helper.assertTrue(deadAt[0] > 0, "the cricket lives; at most " + most[0] + " held it, it tore loose " + Catch.tearsForTests(cricket[0]) + " times");
            helper.assertTrue(most[0] >= 2, "only " + most[0] + " held it");
            helper.assertTrue(openAt[0] > 0 && cricket[0].isRemoved(), "it does not come apart");
            helper.assertTrue(moved[0] < 0.02, "dying it jumped " + moved[0] + " blocks");
            helper.assertTrue(handed[0] >= 2, "only " + handed[0] + " still have it by a leg as it comes apart");
            helper.assertTrue(atHome[0] == PreyBug.FIELD_CRICKET.all(), "at home are the parts " + Integer.toBinaryString(atHome[0]) + "; " + bodies(helper).stream()
                    .filter(body -> !body.served()).map(body -> Integer.toBinaryString(body.parts()) + " lies at " + helper.relativePos(body.blockPosition())).toList()
                    + "; carried: " + ants.stream().filter(DriverAntEntity::hasFullMandibles).map(ant -> BugLoads.heldBy(ant).part().id() + " at " + helper.relativePos(ant.blockPosition())).toList());
            helper.assertTrue(ants.stream().noneMatch(CricketCatchTests::busyWithIt), "some still hang on to it");
            SavannaMod.LOGGER.info("[catch] dead at {}, held by {}, apart at {} with {} at its legs, all home at {}", deadAt[0], most[0], openAt[0], handed[0], helper.getTick());
        });
    }

    private static List<BugInPieces> bodies(GameTestHelper helper) {
        return helper.getEntities(SavannaEntities.BUG_IN_PIECES.get());
    }

    private static CarriedLoad part(String id) {
        PreyBug bug = PreyBug.FIELD_CRICKET;
        return BugLoads.load(new BugLoads.Held(bug.look, bug, 0, 1.0F, bug.parts().stream().filter(part -> part.id().equals(id)).findFirst().orElseThrow()));
    }

    private static DriverAntEntity carrier(GameTestHelper helper, SmellTrail trail, double x, double z) {
        DriverAntEntity ant = SavannaEntities.DRIVER_ANT_SMALL.get().create(helper.getLevel());
        Vec3 at = helper.absoluteVec(new Vec3(x, 1.0, z));
        ant.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
        ant.keepOutOfColonies();
        ant.setTrail(trail.id);
        ant.setPersistenceRequired();
        helper.getLevel().addFreshEntity(ant);
        return ant;
    }

    /** A carrier is killed on the way: her part lies there, another finds it by its smell, and it still comes home. */
    @GameTest(template = "arena", timeoutTicks = 3000, skyAccess = true)
    public static void aPartWhoseCarrierDiesIsTakenUpAgain(GameTestHelper helper) {
        ground(helper);
        BlockPos home = helper.absolutePos(HOME);
        SmellTrail trail = SmellTrails.get(helper.getLevel()).begin(home);
        DriverAntEntity first = carrier(helper, trail, 38.5, 32.5);
        first.setLoad(part("piece_leg_l3"));
        carrier(helper, trail, 33.5, 32.5);
        helper.runAfterDelay(20, () -> first.hurt(helper.getLevel().damageSources().generic(), 1000.0F));
        boolean[] fell = {false};
        helper.onEachTick(() -> fell[0] |= bodies(helper).stream().anyMatch(body -> !body.served() && body.alone()));
        helper.succeedWhen(() -> {
            helper.assertTrue(fell[0], "it did not fall");
            helper.assertTrue(bodies(helper).stream().anyMatch(body -> body.served() && body.blockPosition().closerThan(home, 2.0)), "it is not at home");
            helper.assertTrue(bodies(helper).size() == 1, "there are " + bodies(helper).size() + " of it now");
        });
    }

    /** Two small ones with the chest, too heavy for one: the second goes along at its other side, and it comes home. */
    @GameTest(template = "arena", timeoutTicks = 3000, skyAccess = true)
    public static void twoDriverAntsCarryAHeavyPartTogether(GameTestHelper helper) {
        ground(helper);
        BlockPos home = helper.absolutePos(HOME);
        SmellTrail trail = SmellTrails.get(helper.getLevel()).begin(home);
        DriverAntEntity first = carrier(helper, trail, 42.5, 32.5), second = carrier(helper, trail, 41.5, 32.5);
        first.setLoad(part("piece_chest"));
        HelpCarryGoal.tookUp(first);
        double alone = first.loadPace();
        int[] together = {0};
        int[] ticksHome = {0};
        double[] helped = {0.0};
        helper.onEachTick(() -> {
            ticksHome[0] += first.hasFullMandibles() ? 1 : 0;
            if (second.goesWith()) {
                together[0]++;
                helped[0] = Math.max(helped[0], first.loadPace());
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(together[0] > 40, "they went together for " + together[0] + " ticks");
            helper.assertTrue(helped[0] > alone, "with help she is not faster");
            helper.assertTrue(ticksHome[0] < 800, "8 blocks took them " + ticksHome[0] + " ticks");
            helper.assertTrue(bodies(helper).stream().anyMatch(BugInPieces::served), "it is not at home; she is at " + helper.relativePos(first.blockPosition()));
            helper.assertTrue(!second.goesWith(), "she still goes along with nothing");
        });
    }

    /** A half taken bug and a part in an ant's jaws are the same after a save. */
    @GameTest(template = "arena")
    public static void aBugInPiecesAndACarriedPartAreSaved(GameTestHelper helper) {
        BugInPieces body = SavannaEntities.BUG_IN_PIECES.get().create(helper.getLevel());
        CompoundTag tag = new CompoundTag();
        tag.putString("look", "field_cricket_female");
        tag.putInt("coat", 1);
        tag.putFloat("size", 1.1F);
        tag.putInt("parts", 0b101100101);
        body.load(tag);
        BugInPieces again = SavannaEntities.BUG_IN_PIECES.get().create(helper.getLevel());
        again.load(body.saveWithoutId(new CompoundTag()));
        helper.assertTrue(again.look().equals("field_cricket_female") && again.coat() == 1 && again.size() == 1.1F && again.parts() == 0b101100101, "the body is another");
        DriverAntEntity ant = SavannaEntities.DRIVER_ANT_SMALL.get().create(helper.getLevel()), later = SavannaEntities.DRIVER_ANT_SMALL.get().create(helper.getLevel());
        ant.setLoad(part("piece_belly"));
        later.load(ant.saveWithoutId(new CompoundTag()));
        helper.assertTrue(BugLoads.heldBy(later) != null && BugLoads.heldBy(later).equals(BugLoads.heldBy(ant)), "she holds " + later.getLoad());
        helper.succeed();
    }

    /** One small ant alone is thrown off, gives up, and the cricket lives. One that vanishes in their jaws leaves nobody hanging on. */
    @GameTest(template = "arena", timeoutTicks = 3000, skyAccess = true)
    public static void oneDriverAntAloneCannotHoldACricket(GameTestHelper helper) {
        ground(helper);
        DriverAntEntity ant = SavannaEntities.DRIVER_ANT_SMALL.get().create(helper.getLevel());
        BlockPos at = helper.absolutePos(HOME);
        ant.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0.0F, 0.0F);
        ant.keepOutOfColonies();
        helper.getLevel().addFreshEntity(ant);
        FieldCricketEntity cricket = cricketBy(helper, ant);
        int[] thrown = {0};
        boolean[] held = {false}, gone = {false};
        helper.onEachTick(() -> {
            boolean now = Catch.holdersForTests(cricket) > 0;
            if (held[0] && !now && cricket.isAlive() && !gone[0]) {
                thrown[0]++;
            }
            held[0] = now;
            if (thrown[0] >= 2 && now && !gone[0]) {
                gone[0] = true;
                cricket.discard();
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(!cricket.isDeadOrDying() || gone[0], "she killed it alone");
            helper.assertTrue(gone[0], "thrown off " + thrown[0] + " times");
            helper.assertTrue(!busyWithIt(ant), "she hangs on to nothing");
        });
    }
}

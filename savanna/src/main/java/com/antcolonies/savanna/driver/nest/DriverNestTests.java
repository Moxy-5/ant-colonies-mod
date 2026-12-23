package com.antcolonies.savanna.driver.nest;

import java.util.function.Consumer;

import com.antcolonies.colony.Caste;
import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.driver.life.DriverColonies;
import com.antcolonies.savanna.driver.life.DriverQueenGoal;
import com.antcolonies.savanna.entity.DriverAntEntity;
import com.antcolonies.savanna.entity.DriverAntQueenEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The driver ants' nest and its digging (docs/plans/driver-ants-game/nest-plan.md, section 9): what could break unseen. A
 * box of soil with a tree on it stands in for the land; they dig {@link #PACE} times as quickly as in the game.
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class DriverNestTests {
    private static final int PACE = 6;
    private static final int MOST = 24000;

    /** A box of soil, a tree on its middle, and 20 driver ants with their queen that begin to dig there. */
    private static Colony arrive(GameTestHelper helper, long seed, int ants) {
        DriverHome.pace = PACE;
        for (int x = 12; x < 53; x++) {
            for (int z = 12; z < 53; z++) {
                for (int y = 1; y < 8; y++) {
                    helper.setBlock(x, y, z, y == 7 ? Blocks.GRASS_BLOCK : Blocks.DIRT);
                }
            }
        }
        for (int y = 8; y < 12; y++) {
            helper.setBlock(32, y, 32, Blocks.ACACIA_LOG);
        }
        ServerLevel level = helper.getLevel();
        DriverPlan plan = null;
        String why = "";
        for (int t = 0; t < 4 && plan == null; t++) {
            Direction front = Direction.from2DDataValue((int) (seed + t & 3));
            plan = DriverSite.at(level, helper.absolutePos(new BlockPos(32, 8, 32)), front, (seed & 1) == 0, seed);
            why = DriverSite.whyNot(level, helper.absolutePos(new BlockPos(32, 8, 32)), front, (seed & 1) == 0, seed);
        }
        helper.assertTrue(plan != null, "no nest fits: " + why);
        BlockPos from = plan.waitPlace().relative(plan.front(), 3);
        Colony colony = DriverColonies.make(level, new Vec3(from.getX() + 0.5, helper.absolutePos(new BlockPos(0, 8, 0)).getY(), from.getZ() + 0.5), plan, ants, false);
        helper.assertTrue(colony != null, "no colony");
        return colony;
    }

    private static DriverHome home(Colony colony) {
        return DriverHome.of(colony).orElseThrow();
    }

    private static boolean liesHome(GameTestHelper helper, Colony colony) {
        return home(colony).roomReady() && colony.getQueen(helper.getLevel()) instanceof DriverAntQueenEntity queen && DriverQueenGoal.liesAt(queen, home(colony).plan());
    }

    /** Every cube that was dug lies on a pile, on the heap, or is on its way there; and nobody is caught in the ground. */
    private static void nothingLost(GameTestHelper helper, Colony colony) {
        int[] soil = home(colony).soilCount();
        long carried = colony.population().realMembers(helper.getLevel()).stream().filter(a -> a instanceof DriverAntEntity ant && ant.getCarriedBlock() != null).count();
        int away = soil[0] - soil[1] - soil[2] - soil[3];
        helper.assertTrue(away >= 0 && away <= carried * DriverHome.LOAD * PACE, "dug " + soil[0] + " cubes, " + soil[1] + " on piles, " + soil[2] + " on the heap, " + soil[3]
                + " lost, and " + carried + " ants carry");
        helper.assertTrue(soil[3] <= soil[0] / 20, soil[3] + " of " + soil[0] + " cubes found no way to the heap");
        helper.assertTrue(home(colony).freed() == 0, home(colony).freed() + " ants were caught in the ground and had to be set free");
    }

    private static void end(GameTestHelper helper, Colony colony) {
        ColonyManager.get(helper.getLevel()).kill(helper.getLevel(), colony);
        helper.succeed();
    }

    private static void untilHome(GameTestHelper helper, Colony colony, Consumer<Colony> then) {
        boolean[] done = {false};
        helper.onEachTick(() -> {
            if (!done[0] && helper.getTick() % 20 == 0 && liesHome(helper, colony)) {
                done[0] = true;
                then.accept(colony);
            }
            if (!done[0] && helper.getTick() == MOST - 100) {
                helper.fail("no room yet: " + home(colony).describe(helper.getLevel()));
            }
        });
    }

    /** Twenty arrive, dig the first slope and the start of the room, and the queen lies down in it; the soil is on the heap. */
    @GameTest(template = "arena", timeoutTicks = MOST, skyAccess = true)
    public static void twentyDigTheFirstRoomAndTheQueenLiesInIt(GameTestHelper helper) {
        Colony colony = arrive(helper, 21L, 20);
        untilHome(helper, colony, c -> {
            nothingLost(helper, c);
            end(helper, c);
        });
    }

    /** Saved and loaded in the middle of a block, with soil on a pile: it goes on as before. */
    @GameTest(template = "arena", timeoutTicks = MOST, skyAccess = true)
    public static void theDiggingGoesOnAfterASaveInTheMiddleOfIt(GameTestHelper helper) {
        Colony colony = arrive(helper, 34L, 20);
        boolean[] saved = {false};
        helper.onEachTick(() -> {
            int[] soil = home(colony).soilCount();
            if (!saved[0] && soil[0] > 100 && soil[1] > 0) {
                saved[0] = true;
                CompoundTag tag = new CompoundTag();
                home(colony).save(tag);
                home(colony).load(tag);
                int[] back = home(colony).soilCount();
                helper.assertTrue(java.util.Arrays.equals(soil, back), "the soil came back as " + java.util.Arrays.toString(back) + ", not " + java.util.Arrays.toString(soil));
            }
        });
        untilHome(helper, colony, c -> {
            helper.assertTrue(saved[0], "never saved");
            nothingLost(helper, c);
            end(helper, c);
        });
    }

    /** The player goes away before the room is done: when somebody is back it is dug, its soil lies outside, and she lies in it. */
    @GameTest(template = "arena", timeoutTicks = 4000, skyAccess = true)
    public static void theRoomIsDoneWhenThePlayerComesBack(GameTestHelper helper) {
        Colony colony = arrive(helper, 55L, 20);
        helper.runAfterDelay(300, () -> home(colony).tickAway(helper.getLevel()));
        helper.runAfterDelay(400, () -> helper.assertTrue(home(colony).roomReady(), "not dug: " + home(colony).describe(helper.getLevel())));
        helper.runAfterDelay(500, () -> helper.succeedWhen(() -> {
            helper.assertTrue(liesHome(helper, colony), "the queen does not lie in her room: " + home(colony).describe(helper.getLevel()));
            helper.assertTrue(colony.getCount(Caste.WORKER) == 20, colony.getCount(Caste.WORKER) + " workers left of 20");
            ColonyManager.get(helper.getLevel()).kill(helper.getLevel(), colony);
        }));
    }

    /** A stone in the way of the room: they dig round it, she still gets her place, nobody is caught. */
    @GameTest(template = "arena", timeoutTicks = MOST, skyAccess = true)
    public static void aStoneInTheRoomStopsNobody(GameTestHelper helper) {
        Colony colony = arrive(helper, 8L, 20);
        DriverPlan plan = home(colony).plan();
        int far = plan.firstHole() == DriverPlan.LEFT ? DriverPlan.X1 : DriverPlan.X0;
        helper.getLevel().setBlockAndUpdate(plan.cell(far, DriverPlan.UPPER, DriverPlan.Z0), Blocks.STONE.defaultBlockState());
        untilHome(helper, colony, c -> {
            helper.assertTrue(home(c).freed() == 0, "ants were caught");
            end(helper, c);
        });
    }

    /** With a window in the front wall they grow from 20 to 110: the second hole opens and the columns behind the glass are dug. */
    @GameTest(template = "arena", timeoutTicks = MOST, skyAccess = true)
    public static void aGrowingColonyDigsTheRestBehindTheWindow(GameTestHelper helper) {
        Colony colony = arrive(helper, 13L, 20);
        home(colony).cutNow(helper.getLevel(), 20);
        DriverWindow.glass(helper.getLevel(), home(colony).plan());
        home(colony).glaze(helper.getLevel());
        colony.population().addNewMembers(Caste.WORKER, helper.getLevel().getGameTime() - colony.profile().worker().nurseUntilTicks(), 95);
        boolean[] done = {false};
        helper.onEachTick(() -> {
            if (done[0] || helper.getTick() % 40 != 0) {
                return;
            }
            DriverHome home = home(colony);
            if (home.holeOpen(1 - home.plan().firstHole()) && home.toDig(helper.getLevel()) == 0) {
                done[0] = true;
                helper.assertTrue(home.openRoom().getZsize() > 2.9 && home.openRoom().getXsize() > 3.9, "the room is only " + home.openRoom());
                helper.assertTrue(liesHome(helper, colony), "the queen lies in her place no more");
                nothingLost(helper, colony);
                end(helper, colony);
            } else if (helper.getTick() > MOST - 200) {
                helper.fail(home.describe(helper.getLevel()));
            }
        });
    }
}

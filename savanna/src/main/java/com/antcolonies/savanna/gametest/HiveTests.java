package com.antcolonies.savanna.gametest;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.bee.FlowerSurvey;
import com.antcolonies.savanna.bee.Hive;
import com.antcolonies.savanna.bee.HiveBook;
import com.antcolonies.savanna.bee.HiveLife;
import com.antcolonies.savanna.block.bush.RaisinBushBlock;
import com.antcolonies.savanna.block.bush.RaisinStage;
import com.antcolonies.savanna.block.plant.WoodlandFlowerBlock;
import com.antcolonies.savanna.block.plant.WoodlandPlant;
import com.antcolonies.savanna.block.hive.CavityHiveBlock;
import com.antcolonies.savanna.block.hive.HangingHiveBlock;
import com.antcolonies.savanna.block.hive.HiveBlock;
import com.antcolonies.savanna.block.hive.HiveStage;
import com.antcolonies.savanna.block.hive.HiveWall;
import com.antcolonies.savanna.registry.HiveBlocks;
import com.antcolonies.savanna.registry.RaisinBushBlocks;
import com.antcolonies.savanna.registry.WoodlandPlantBlocks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The honey bees' hives as blocks (the bees' plan {@code docs/plans/honey-bees-game.md}, stage 1): a hanging comb hangs
 * from wood reaching down to its block's underside and falls with it, takes its lower block from stage 3 on, the two
 * halves of a hive go together, a hollow-tree hive takes the place of two trunk blocks, and the command puts a hive
 * under the block the runner looks at. (The wall of bees is the client's picture: {@code HiveModelsTest} checks its
 * files, the film its look.)
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class HiveTests {
    private static final int FLOOR = 1;

    private static void floor(GameTestHelper helper) {
        for (int x = 0; x < 12; x++) {
            for (int z = 0; z < 12; z++) {
                helper.setBlock(new BlockPos(x, FLOOR, z), Blocks.GRASS_BLOCK);
            }
        }
    }

    private static boolean hive(ServerLevel level, BlockPos p, boolean upper) {
        BlockState s = level.getBlockState(p);
        return s.getBlock() instanceof HiveBlock && HiveBlock.upper(s) == upper;
    }

    @GameTest(template = "arena", timeoutTicks = 40, skyAccess = true)
    public static void aHangingCombHangsFromWoodAndFallsWithIt(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        HangingHiveBlock hanging = HiveBlocks.HANGING_HIVE.get();
        BlockPos log = helper.absolutePos(new BlockPos(3, 7, 3)), upper = log.below();
        level.setBlockAndUpdate(log, Blocks.ACACIA_LOG.defaultBlockState());
        String why = hanging.put(level, upper, HiveStage.STAGE_6, Direction.EAST, HiveWall.FULL, false);
        helper.assertTrue(why == null, "a mature comb under a log: " + why);
        helper.assertTrue(hive(level, upper, true) && hive(level, upper.below(), false), "the mature comb takes two blocks");
        BlockState top = level.getBlockState(upper);
        helper.assertTrue(top.getValue(HiveBlock.FACING) == Direction.EAST && top.getValue(HangingHiveBlock.STAGE) == HiveStage.STAGE_6,
                "its upper block is " + top);
        AABB outline = top.getShape(level, upper).bounds();
        helper.assertTrue(outline.maxY > 0.99 && outline.getXsize() > 0.5, "its upper block's outline reaches the log: " + outline);
        // smaller again: one block, the lower one gone; bigger again: two
        hanging.put(level, upper, HiveStage.STAGE_1, Direction.EAST, HiveWall.FULL, false);
        helper.assertTrue(hive(level, upper, true) && level.getBlockState(upper.below()).isAir(), "a stage 1 comb is one block");
        hanging.put(level, upper, HiveStage.STAGE_7, Direction.EAST, HiveWall.THINNED, false);
        helper.assertTrue(hive(level, upper.below(), false) && level.getBlockState(upper.below()).getValue(HiveBlock.WALL) == HiveWall.THINNED,
                "a swarming comb, thinned, takes two blocks with its wall on both");
        // the log gone, the comb falls (its colony too small to fly off to another test)
        com.antcolonies.savanna.bee.HiveBook.get(level).at(upper).bees = 0;
        level.destroyBlock(log, false);
        helper.assertTrue(level.getBlockState(upper).isAir() && level.getBlockState(upper.below()).isAir(),
                "the log broken left " + level.getBlockState(upper) + " and " + level.getBlockState(upper.below()));
        helper.succeed();
    }

    @GameTest(template = "arena", timeoutTicks = 40, skyAccess = true)
    public static void aCombHangsOnlyWhereWoodReachesTheUnderside(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        HangingHiveBlock hanging = HiveBlocks.HANGING_HIVE.get();
        Object[][] holds = {
                {Blocks.AIR.defaultBlockState(), false},
                {Blocks.ACACIA_LEAVES.defaultBlockState(), false},
                {Blocks.ACACIA_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP), false},
                {Blocks.ACACIA_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM), true},
                {Blocks.ACACIA_FENCE.defaultBlockState(), true},
                {Blocks.STONE.defaultBlockState(), true},
                {Blocks.ACACIA_LOG.defaultBlockState(), true}};
        int x = 1;
        for (Object[] h : holds) {
            BlockState above = (BlockState) h[0];
            BlockPos at = helper.absolutePos(new BlockPos(x, 7, 6)), upper = at.below();
            level.setBlockAndUpdate(at, above);
            String why = hanging.put(level, upper, HiveStage.STAGE_3, Direction.NORTH, HiveWall.FULL, false);
            boolean put = why == null;
            helper.assertTrue(put == (Boolean) h[1], "a comb under " + above + (put ? " was put" : " was refused: " + why));
            helper.assertTrue(put == hive(level, upper, true), "under " + above + ": the block is " + level.getBlockState(upper));
            x++;
        }
        // something in the way of the lower block: refused, nothing put
        BlockPos log = helper.absolutePos(new BlockPos(9, 7, 9));
        level.setBlockAndUpdate(log, Blocks.ACACIA_LOG.defaultBlockState());
        level.setBlockAndUpdate(log.below(2), Blocks.STONE.defaultBlockState());
        String why = hanging.put(level, log.below(), HiveStage.STAGE_6, Direction.NORTH, HiveWall.FULL, false);
        helper.assertTrue(why != null && level.getBlockState(log.below()).isAir(), "a mature comb over stone: " + why);
        helper.succeed();
    }

    @GameTest(template = "arena", timeoutTicks = 40, skyAccess = true)
    public static void aHivesTwoHalvesGoTogether(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        // a hanging comb broken at its lower block
        BlockPos log = helper.absolutePos(new BlockPos(2, 7, 2));
        level.setBlockAndUpdate(log, Blocks.ACACIA_LOG.defaultBlockState());
        HiveBlocks.HANGING_HIVE.get().put(level, log.below(), HiveStage.STAGE_5, Direction.SOUTH, HiveWall.FULL, false);
        level.destroyBlock(log.below(2), false);
        helper.assertTrue(level.getBlockState(log.below()).isAir(), "its lower block broken left " + level.getBlockState(log.below()));
        // a hollow-tree hive in a trunk of logs: two trunk blocks become the hive, opened
        CavityHiveBlock baobab = HiveBlocks.BAOBAB_CAVITY_HIVE.get();
        BlockPos foot = helper.absolutePos(new BlockPos(6, FLOOR + 1, 6));
        for (int y = 0; y < 5; y++) {
            level.setBlockAndUpdate(foot.above(y), Blocks.ACACIA_LOG.defaultBlockState());
        }
        BlockPos upper = foot.above(2);
        String why = baobab.put(level, upper, HiveStage.STAGE_7, Direction.WEST, HiveWall.PARTED, true);
        helper.assertTrue(why == null, "a hollow in the trunk: " + why);
        BlockState top = level.getBlockState(upper), bottom = level.getBlockState(upper.below());
        helper.assertTrue(top.is(baobab) && top.getValue(HiveBlock.HALF) == DoubleBlockHalf.UPPER && top.getValue(CavityHiveBlock.OPENED)
                && bottom.is(baobab) && bottom.getValue(HiveBlock.HALF) == DoubleBlockHalf.LOWER && bottom.getValue(CavityHiveBlock.OPENED)
                && top.getValue(CavityHiveBlock.STAGE) == HiveStage.STAGE_7 && top.getValue(HiveBlock.WALL) == HiveWall.PARTED,
                "the hollow is " + top + " over " + bottom);
        helper.assertTrue(level.getBlockState(upper.above()).is(Blocks.ACACIA_LOG) && level.getBlockState(upper.below(2)).is(Blocks.ACACIA_LOG),
                "the trunk above and below is still there");
        level.destroyBlock(upper, false);
        helper.assertTrue(level.getBlockState(upper.below()).isAir(), "its upper block broken left " + level.getBlockState(upper.below()));
        baobab.put(level, upper, HiveStage.STAGE_1, Direction.WEST, HiveWall.FULL, false);
        level.destroyBlock(upper.below(), false);
        helper.assertTrue(level.getBlockState(upper).isAir(), "its lower block broken left " + level.getBlockState(upper));
        helper.succeed();
    }

    @GameTest(template = "arena", timeoutTicks = 40, skyAccess = true)
    public static void theCommandHangsACombUnderTheBlockLookedAt(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        BlockPos log = helper.absolutePos(new BlockPos(5, 8, 5));
        level.setBlockAndUpdate(log, Blocks.ACACIA_LOG.defaultBlockState());
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.moveTo(log.getX() + 0.5, helper.absolutePos(new BlockPos(5, FLOOR + 1, 5)).getY(), log.getZ() + 0.5, 0, -90);
        level.getServer().getCommands().performPrefixedCommand(player.createCommandSourceStack().withSuppressedOutput().withPermission(2),
                "antcolonies hive hanging stage_4 north thinned");
        BlockState top = level.getBlockState(log.below());
        helper.assertTrue(top.is(HiveBlocks.HANGING_HIVE.get()) && top.getValue(HangingHiveBlock.STAGE) == HiveStage.STAGE_4
                && top.getValue(HiveBlock.FACING) == Direction.NORTH && top.getValue(HiveBlock.WALL) == HiveWall.THINNED
                && hive(level, log.below(2), false), "the command's comb: " + top + " over " + level.getBlockState(log.below(2)));
        // a hollow put where the player looks at a trunk block from the side, its entrance out of that face
        BlockPos trunk = helper.absolutePos(new BlockPos(9, FLOOR + 2, 5));
        level.setBlockAndUpdate(trunk, Blocks.ACACIA_LOG.defaultBlockState());
        level.setBlockAndUpdate(trunk.below(), Blocks.ACACIA_LOG.defaultBlockState());
        player.moveTo(trunk.getX() - 3 + 0.5, trunk.getY() - 1.62 + 0.5, trunk.getZ() + 0.5, -90, 0);   // eye level with it, looking east
        player.setYHeadRot(-90);                // a mob looks the way its head turns, not its body
        player.yHeadRotO = -90;
        level.getServer().getCommands().performPrefixedCommand(player.createCommandSourceStack().withSuppressedOutput().withPermission(2),
                "antcolonies hive acacia stage_6");
        BlockState hollow = level.getBlockState(trunk);
        helper.assertTrue(hollow.is(HiveBlocks.ACACIA_CAVITY_HIVE.get()) && hollow.getValue(HiveBlock.FACING) == Direction.WEST
                && !hollow.getValue(CavityHiveBlock.OPENED) && hive(level, trunk.below(), false),
                "the command's hollow: " + hollow + " over " + level.getBlockState(trunk.below()));
        helper.succeed();
    }

    // ---------------------------------------------------------------- stage 2: the hive book

    /** The woodland's flower points within a hive's reach (the plan's balance; {@code HiveLifeTest}). */
    private static final int WOODLAND = 52;

    private static Hive page(GameTestHelper helper, BlockPos upper) {
        return HiveBook.get(helper.getLevel()).at(upper);
    }

    private static HiveStage stage(ServerLevel level, BlockPos upper) {
        BlockState s = level.getBlockState(upper);
        return s.getBlock() instanceof HiveBlock hive ? hive.stage(s) : null;
    }

    /** A hanging comb put under a new log at (x, 8, z), its page fed on {@code flowers} points (no look of its own due). */
    private static Hive hanging(GameTestHelper helper, int x, int z, HiveStage stage, int flowers) {
        ServerLevel level = helper.getLevel();
        BlockPos log = helper.absolutePos(new BlockPos(x, 8, z));
        level.setBlockAndUpdate(log, Blocks.ACACIA_LOG.defaultBlockState());
        String why = HiveBlocks.HANGING_HIVE.get().put(level, log.below(), stage, Direction.NORTH, HiveWall.FULL, false);
        helper.assertTrue(why == null, "a comb under a log: " + why);
        Hive h = page(helper, log.below());
        helper.assertTrue(h != null, "a comb put down has no page in the hive book");
        h.flowers = flowers;
        h.lookedDay = Long.MAX_VALUE;      // no look round its land due (its land is other tests' too)
        return h;
    }

    @GameTest(template = "arena", timeoutTicks = 40, skyAccess = true)
    public static void aHivePutDownGetsAPageAndLosesItWhenTakenAway(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        BlockPos log = helper.absolutePos(new BlockPos(3, 8, 3)), upper = log.below();
        level.setBlockAndUpdate(log, Blocks.ACACIA_LOG.defaultBlockState());
        HiveBlocks.HANGING_HIVE.get().put(level, upper, HiveStage.STAGE_3, Direction.NORTH, HiveWall.THINNED, false);
        Hive h = page(helper, upper);
        helper.assertTrue(h != null && h.comb == 3 && Math.abs(h.bees - HiveLife.room(h) * 0.45) < 1,
                "a thinned stage 3 comb's page: " + (h == null ? "none" : "comb " + h.comb + ", bees " + h.bees));
        HiveBlocks.HANGING_HIVE.get().put(level, upper, HiveStage.STAGE_5, Direction.NORTH, HiveWall.FULL, false);
        Hive again = page(helper, upper);
        helper.assertTrue(again != null && again != h && again.comb == 5, "a comb put in its place has a new page");
        level.destroyBlock(upper.below(), false);
        helper.assertTrue(page(helper, upper) == null, "a broken comb kept its page");
        BlockPos empty = helper.absolutePos(new BlockPos(8, 8, 3));
        level.setBlockAndUpdate(empty, Blocks.ACACIA_LOG.defaultBlockState());
        HiveBlocks.HANGING_HIVE.get().put(level, empty.below(), HiveStage.ABANDONED, Direction.NORTH, HiveWall.FULL, false);
        helper.assertTrue(page(helper, empty.below()) == null, "an empty comb has a page");
        helper.succeed();
    }

    @GameTest(template = "arena", timeoutTicks = 40, skyAccess = true)
    public static void aFedCombGrowsToMatureAndTakesTheBlockUnderIt(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        HiveBook book = HiveBook.get(level);
        Hive h = hanging(helper, 3, 3, HiveStage.STAGE_0, WOODLAND);
        book.days(level, h, 2);
        helper.assertTrue(h.comb >= 1 && stage(level, h.pos) == HiveLife.stageFor(h.comb, false),
                "after 2 fed days a swarm should have its first comb and show it: comb " + h.comb + ", block " + stage(level, h.pos));
        book.days(level, h, 12);
        // (stage 6: a fed mature hive may be raising queen cups by now, stage 7, or have swarmed, its wall thinned)
        helper.assertTrue((stage(level, h.pos) == HiveStage.STAGE_6 || stage(level, h.pos) == HiveStage.STAGE_7) && hive(level, h.pos.below(), false)
                && (h.swarms > 0 || level.getBlockState(h.pos).getValue(HiveBlock.WALL) == HiveWall.FULL),
                "after 14 fed days: " + level.getBlockState(h.pos) + " over " + level.getBlockState(h.pos.below()));
        // a comb with a stone right under it cannot grow down: it stops at stage 2, one block
        Hive held = hanging(helper, 8, 3, HiveStage.STAGE_0, WOODLAND);
        level.setBlockAndUpdate(held.pos.below(), Blocks.STONE.defaultBlockState());
        book.days(level, held, 14);
        helper.assertTrue(held.comb == 2 && stage(level, held.pos) == HiveStage.STAGE_2 && level.getBlockState(held.pos.below()).is(Blocks.STONE),
                "a comb with no room under it: comb " + held.comb + ", block " + stage(level, held.pos));
        helper.succeed();
    }

    /**
     * With no flowers a hive eats its store and leaves (stage 6: it used to thin and die out, stage 2): its comb left
     * empty, a small hanging comb gone, a hollow empty. (Its swarm, unseen, looks for a home 40 to 120 blocks off.)
     */
    @GameTest(template = "arena", timeoutTicks = 40, skyAccess = true)
    public static void withNoFlowersAHiveLeavesItsCombEmpty(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        HiveBook book = HiveBook.get(level);
        Hive mature = hanging(helper, 3, 3, HiveStage.STAGE_6, 0);
        book.days(level, mature, 3);
        helper.assertTrue(page(helper, mature.pos) == mature && mature.honey > 0, "3 days with no flowers: eating its store: " + HiveLife.doing(mature));
        book.days(level, mature, 12);
        helper.assertTrue(page(helper, mature.pos) == null && stage(level, mature.pos) == HiveStage.ABANDONED
                && stage(level, mature.pos.below()) == HiveStage.ABANDONED, "its store gone, it left, its comb empty: " + level.getBlockState(mature.pos));
        helper.assertTrue(book.emptyHomes().contains(mature.pos), "an old home for a later swarm");
        Hive small = hanging(helper, 8, 3, HiveStage.STAGE_1, 0);
        book.days(level, small, 30);
        helper.assertTrue(page(helper, small.pos) == null && level.getBlockState(small.pos).isAir(), "a small comb left and is gone: "
                + level.getBlockState(small.pos));
        BlockPos trunk = helper.absolutePos(new BlockPos(6, FLOOR + 2, 9));
        HiveBlocks.BAOBAB_CAVITY_HIVE.get().put(level, trunk, HiveStage.STAGE_1, Direction.NORTH, HiveWall.FULL, false);
        Hive hollow = page(helper, trunk);
        hollow.flowers = 0;
        hollow.lookedDay = Long.MAX_VALUE;
        book.days(level, hollow, 30);
        helper.assertTrue(stage(level, trunk) == HiveStage.ABANDONED && hive(level, trunk.below(), false), "a hollow left empty: " + level.getBlockState(trunk));
        helper.succeed();
    }

    @GameTest(template = "arena", timeoutTicks = 200, skyAccess = true)
    public static void aHiveCatchesUpItsTimeAwayOnItsNextTurn(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        Hive h = hanging(helper, 3, 3, HiveStage.STAGE_1, WOODLAND);
        h.time -= 5 * 24000L;          // its land last loaded five days ago
        helper.succeedWhen(() -> helper.assertTrue(h.comb >= 3 && stage(level, h.pos) == HiveLife.stageFor(h.comb, false)
                && hive(level, h.pos.below(), false), "five days away, fed: comb " + h.comb + ", block " + stage(level, h.pos)));
    }

    /** {@code /time set day} in a world 30 days old: the hive's own clocks go back with the world's (review R15-1). */
    @GameTest(template = "arena", timeoutTicks = 200, skyAccess = true)
    public static void aHiveGoesOnAfterTheClockIsSetBack(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        Hive h = hanging(helper, 3, 3, HiveStage.STAGE_5, WOODLAND);
        long now = h.time, today = Math.floorDiv(now, 24000L);
        h.time = now + 30 * 24000L;
        h.settledAt = h.time - 3 * 24000L;      // founded three days ago
        h.lookedDay = today + 30;               // looked round today
        helper.succeedWhen(() -> {
            helper.assertTrue(h.time - h.settledAt >= 3 * 24000L, "founded " + (h.time - h.settledAt) / 24000.0 + " days ago after the clock went back, 3 wanted");
            helper.assertTrue(h.time < now + 24000L && h.lookedDay <= today, "its last look is on day " + h.lookedDay + ", today is " + today);
        });
    }

    @GameTest(template = "arena", timeoutTicks = 40, skyAccess = true)
    public static void theLookCountsThePlantsInFlower(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        WoodlandFlowerBlock daisy = (WoodlandFlowerBlock) WoodlandPlantBlocks.of(WoodlandPlant.SUN_DAISY).grown().get();
        int y = FLOOR + 1;
        level.setBlock(helper.absolutePos(new BlockPos(2, y, 5)), Blocks.POPPY.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(helper.absolutePos(new BlockPos(3, y, 5)), Blocks.DANDELION.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(helper.absolutePos(new BlockPos(4, y, 5)), Blocks.ROSE_BUSH.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(helper.absolutePos(new BlockPos(4, y + 1, 5)),
                Blocks.ROSE_BUSH.defaultBlockState().setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER), Block.UPDATE_CLIENTS);
        level.setBlock(helper.absolutePos(new BlockPos(5, y, 7)), daisy.at(daisy.defaultBlockState(), "flowering"), Block.UPDATE_CLIENTS);
        level.setBlock(helper.absolutePos(new BlockPos(6, y, 7)), daisy.at(daisy.defaultBlockState(), "leafy"), Block.UPDATE_CLIENTS);
        level.setBlock(helper.absolutePos(new BlockPos(8, y, 5)),
                RaisinBushBlocks.RAISIN_BUSH.get().defaultBlockState().setValue(RaisinBushBlock.STAGE, RaisinStage.FLOWERS), Block.UPDATE_CLIENTS);
        BlockPos middle = helper.absolutePos(new BlockPos(5, y, 5));
        FlowerSurvey.Look look = FlowerSurvey.all(level, middle, 5);
        // a poppy, a dandelion, a rose bush (once), a daisy in flower, a raisin bush in flower (3); the leafy daisy nothing
        helper.assertTrue(look.points() == 7, "flower points " + look.points() + ", plants " + look.spots());
        helper.assertTrue(look.spots().size() == 5 && look.spots().get(0).equals(helper.absolutePos(new BlockPos(4, y, 5))),
                "the plants in flower, nearest first: " + look.spots());
        // land not loaded is no land without flowers (review R15-5: a hive the player flew past starved on it)
        FlowerSurvey.Look away = FlowerSurvey.all(level, middle.offset(200000, 0, 200000), FlowerSurvey.REACH);
        helper.assertTrue(look.enough() && !away.enough(), "a look counts where it saw nothing: " + look.enough() + ", " + away.enough());
        helper.succeed();
    }

    @GameTest(template = "arena", timeoutTicks = 40, skyAccess = true)
    public static void theCommandsTellAndLiveTheHiveLookedAt(GameTestHelper helper) throws Exception {
        floor(helper);
        ServerLevel level = helper.getLevel();
        Hive h = hanging(helper, 5, 5, HiveStage.STAGE_1, WOODLAND);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.moveTo(h.pos.getX() + 0.5, helper.absolutePos(new BlockPos(5, FLOOR + 1, 5)).getY(), h.pos.getZ() + 0.5, 0, -90);
        var source = player.createCommandSourceStack().withSuppressedOutput().withPermission(2);
        var commands = level.getServer().getCommands().getDispatcher();
        helper.assertTrue(commands.execute("antcolonies hive info", source) == 1, "the info of the hive looked at");
        helper.assertTrue(commands.execute("antcolonies hive days 4", source) == 1 && h.comb >= 2,
                "4 days lived by the command: comb " + h.comb);
        helper.succeed();
    }
}

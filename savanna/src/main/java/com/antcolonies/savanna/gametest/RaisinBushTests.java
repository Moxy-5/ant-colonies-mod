package com.antcolonies.savanna.gametest;

import com.antcolonies.gametest.TestClock;
import com.antcolonies.season.Seasons;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.bush.RaisinBushBlock;
import com.antcolonies.savanna.block.bush.RaisinBushGuardBlock;
import com.antcolonies.savanna.block.bush.RaisinBushYoungBlock;
import com.antcolonies.savanna.block.bush.RaisinStage;
import com.antcolonies.savanna.registry.RaisinBushBlocks;
import com.antcolonies.savanna.registry.SavannaItems;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The raisin bush in the game (the plan's step 2, {@code docs/plans/raisin-bush.md}): a grown bush standing in its 18
 * blocks (its root and 17 guards, outlined as one, a wall to routes), put down by its command, broken whole from any of
 * them, gone with its soil; picking and eating its fruit; its round on random ticks (the dry season holding its flowers);
 * a sprout growing into a grown bush only when there is room; an animal walking round it. Each test lays its own field
 * ({@link WarthogBurrowTests#deepField}) with a still clock.
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class RaisinBushTests {
    static final int FEET = WarthogBurrowTests.FEET;

    private static BlockState bush(int shape, Direction facing, RaisinStage stage, int bites) {
        return RaisinBushBlocks.RAISIN_BUSH.get().defaultBlockState().setValue(RaisinBushBlock.SHAPE, shape)
                .setValue(RaisinBushBlock.FACING, facing).setValue(RaisinBushBlock.STAGE, stage).setValue(RaisinBushBlock.BITES, bites);
    }

    /** The bush's 18 blocks (as a box, in the world). */
    private static AABB cells(BlockPos root) {
        return new AABB(root.getX() - 1, root.getY(), root.getZ() - 1, root.getX() + 2, root.getY() + 2, root.getZ() + 2);
    }

    /** Whether the bush at root stands whole: its root and each guard pointing back at it. */
    private static String whole(ServerLevel level, BlockPos root) {
        if (!(level.getBlockState(root).getBlock() instanceof RaisinBushBlock)) {
            return "no bush at its root: " + level.getBlockState(root);
        }
        for (Vec3i o : RaisinBushBlock.AROUND) {
            BlockPos p = root.offset(o);
            BlockState g = level.getBlockState(p);
            if (!(g.getBlock() instanceof RaisinBushGuardBlock) || !RaisinBushGuardBlock.root(p, g).equals(root)) {
                return "no guard of it at " + o + ": " + g;
            }
        }
        return null;
    }

    /** Whether nothing of a bush is left in its 18 blocks. */
    private static boolean gone(ServerLevel level, BlockPos root) {
        for (int y = 0; y <= 1; y++) {
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    BlockState s = level.getBlockState(root.offset(x, y, z));
                    if (s.getBlock() instanceof RaisinBushBlock || s.getBlock() instanceof RaisinBushGuardBlock) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    private static boolean same(AABB a, AABB b) {
        return Math.abs(a.minX - b.minX) < 1e-6 && Math.abs(a.minY - b.minY) < 1e-6 && Math.abs(a.minZ - b.minZ) < 1e-6
                && Math.abs(a.maxX - b.maxX) < 1e-6 && Math.abs(a.maxY - b.maxY) < 1e-6 && Math.abs(a.maxZ - b.maxZ) < 1e-6;
    }

    /** The count of an item lying round a bush. */
    private static int lying(ServerLevel level, BlockPos root, Item item) {
        return level.getEntitiesOfClass(ItemEntity.class, cells(root).inflate(2)).stream().filter(e -> e.getItem().is(item))
                .mapToInt(e -> e.getItem().getCount()).sum();
    }

    private static void sweep(ServerLevel level, BlockPos root) {
        level.getEntitiesOfClass(ItemEntity.class, cells(root).inflate(2)).forEach(e -> e.discard());
    }

    /**
     * A grown bush put down by the command stands in its 18 blocks: its block state as asked, each guard pointing back at
     * its root, the whole bush's outline wherever it is pointed at (the same box from every block), every block a wall
     * to routes (two tall, so nothing reads the guards as ground). Breaking any guard breaks the whole bush (a stick or
     * two dropped, no fruit when leafy); a second bush whose soil is dug out goes too; and no bush goes where something
     * solid stands.
     */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void aGrownBushStandsInItsBlocksAndBreaksWhole(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        WarthogBurrowTests.deepField(helper, 0, 0, 24, 12, 4);
        WarthogBurrowTests.tufts(helper, 0, 0, 24, 12);
        ServerLevel level = helper.getLevel();
        BlockPos root = helper.absolutePos(new BlockPos(6, FEET, 6));
        var source = level.getServer().createCommandSourceStack().withLevel(level).withSuppressedOutput()
                .withPosition(Vec3.atBottomCenterOf(root));
        level.getServer().getCommands().performPrefixedCommand(source, "antcolonies bush raisin ripe_half 2 east");
        String broken = whole(level, root);
        helper.assertTrue(broken == null, "the command's bush: " + broken);
        BlockState b = level.getBlockState(root);
        helper.assertTrue(b.getValue(RaisinBushBlock.SHAPE) == 1 && b.getValue(RaisinBushBlock.FACING) == Direction.EAST
                && b.getValue(RaisinBushBlock.STAGE) == RaisinStage.RIPE && b.getValue(RaisinBushBlock.BITES) == RaisinStage.FULL / 2,
                "the command's bush is " + b);
        // one outline from every block of it, in the world
        AABB outline = b.getShape(level, root).bounds().move(root);
        helper.assertTrue(outline.getXsize() > 2.0 && outline.getYsize() > 1.2, "the outline is only " + outline);
        Cow cow = EntityType.COW.create(level);
        helper.assertTrue(cow != null, "no cow");
        cow.moveTo(Vec3.atBottomCenterOf(root.offset(-4, 0, 0)));
        for (Vec3i o : RaisinBushBlock.AROUND) {
            BlockPos p = root.offset(o);
            AABB seen = level.getBlockState(p).getShape(level, p).bounds().move(p);
            helper.assertTrue(same(seen, outline), "the guard at " + o + " outlines " + seen + ", the bush " + outline);
            PathType type = WalkNodeEvaluator.getPathTypeStatic(cow, p);
            helper.assertTrue(type == PathType.BLOCKED, "the guard at " + o + " is " + type + " to a route");
        }
        helper.assertTrue(WalkNodeEvaluator.getPathTypeStatic(cow, root) == PathType.BLOCKED, "the root is no wall to a route");
        // broken from a guard: the whole bush goes, its fruit and a stick or two dropped
        level.destroyBlock(root.offset(1, 1, -1), true);
        helper.assertTrue(gone(level, root), "a guard broken left the bush");
        int sticks = lying(level, root, Items.STICK), berries = lying(level, root, SavannaItems.RAISIN_BERRIES.get());
        helper.assertTrue(sticks >= 1 && sticks <= 2, "the broken bush dropped " + sticks + " sticks");
        helper.assertTrue(berries == 2, "a bush with 6 bites of berries dropped " + berries + " berries (2 wanted)");
        sweep(level, root);
        // a leafy bush whose soil is dug out goes whole, dropping no fruit
        BlockPos second = helper.absolutePos(new BlockPos(18, FEET, 6));
        RaisinBushBlock.plant(level, second, bush(2, Direction.SOUTH, RaisinStage.LEAFY, 0));
        helper.assertTrue(whole(level, second) == null, "the second bush: " + whole(level, second));
        level.destroyBlock(second.below(), false);
        helper.assertTrue(gone(level, second), "a bush with its soil dug out still stands");
        helper.assertTrue(lying(level, second, SavannaItems.RAISIN_BERRIES.get()) + lying(level, second, SavannaItems.RAISINS.get()) == 0,
                "a leafy bush dropped fruit");
        // no bush where something solid stands, nor on stone
        level.setBlock(second.offset(-1, 1, 1), Blocks.OAK_PLANKS.defaultBlockState(), Block.UPDATE_ALL);
        helper.assertTrue(RaisinBushBlock.unfit(level, second) != null, "a bush would fit over a plank");
        level.setBlock(second.offset(-1, 1, 1), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        helper.assertTrue(RaisinBushBlock.unfit(level, second) != null, "a bush would fit on its dug-out spot");
        level.setBlock(second.below(), Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
        helper.assertTrue(RaisinBushBlock.unfit(level, second) == null, "a bush does not fit on grass with only tufts round it: "
                + RaisinBushBlock.unfit(level, second));
        helper.succeed();
    }

    /**
     * Using a ripe bush from any of its blocks gives its berries (4 from a full bush) and leaves it leafy; a half-eaten
     * raisin bush gives 2 raisins; a leafy or flowering bush gives nothing. Bites taken one by one (as an insect or an
     * impala will) leave the rest; the berries left dry into as many raisins; the last bite leaves it leafy.
     */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void pickingABushGivesItsFruitAndLeavesItLeafy(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        WarthogBurrowTests.deepField(helper, 0, 0, 24, 12, 4);
        ServerLevel level = helper.getLevel();
        BlockPos root = helper.absolutePos(new BlockPos(6, FEET, 6));
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.moveTo(Vec3.atBottomCenterOf(root.offset(-3, 0, 0)));
        // a full ripe bush, used at a guard
        RaisinBushBlock.plant(level, root, bush(0, Direction.NORTH, RaisinStage.RIPE, RaisinStage.FULL));
        BlockPos guard = root.offset(-1, 1, 0);
        InteractionResult used = level.getBlockState(guard).useWithoutItem(level, player,
                new BlockHitResult(Vec3.atCenterOf(guard).add(-0.4, 0, 0), Direction.WEST, guard, false));
        helper.assertTrue(used.consumesAction(), "picking a ripe bush did nothing: " + used);
        int berries = lying(level, root, SavannaItems.RAISIN_BERRIES.get());
        helper.assertTrue(berries == 4, "a full ripe bush gave " + berries + " berries (4 wanted)");
        BlockState after = level.getBlockState(root);
        helper.assertTrue(after.getValue(RaisinBushBlock.STAGE) == RaisinStage.LEAFY && after.getValue(RaisinBushBlock.BITES) == 0,
                "a picked bush is " + after);
        helper.assertTrue(whole(level, root) == null, "picking broke the bush: " + whole(level, root));
        sweep(level, root);
        // nothing on a leafy or flowering bush
        for (RaisinStage stage : new RaisinStage[] {RaisinStage.LEAFY, RaisinStage.FLOWERS, RaisinStage.GREEN}) {
            level.setBlock(root, bush(0, Direction.NORTH, stage, 0), Block.UPDATE_CLIENTS);
            InteractionResult r = level.getBlockState(root).useWithoutItem(level, player,
                    new BlockHitResult(Vec3.atCenterOf(root), Direction.WEST, root, false));
            helper.assertTrue(!r.consumesAction() && lying(level, root, SavannaItems.RAISIN_BERRIES.get()) == 0,
                    "a " + stage.getSerializedName() + " bush was picked");
        }
        // half-eaten raisins: 2
        level.setBlock(root, bush(0, Direction.NORTH, RaisinStage.RAISINS, RaisinStage.FULL / 2), Block.UPDATE_CLIENTS);
        level.getBlockState(guard).useWithoutItem(level, player, new BlockHitResult(Vec3.atCenterOf(guard), Direction.WEST, guard, false));
        int raisins = lying(level, root, SavannaItems.RAISINS.get());
        helper.assertTrue(raisins == 2, "a half-eaten raisin bush gave " + raisins + " raisins (2 wanted)");
        // bites one by one: the rest left, dried into raisins, the last leaving it leafy
        level.setBlock(root, bush(0, Direction.NORTH, RaisinStage.RIPE, RaisinStage.FULL), Block.UPDATE_CLIENTS);
        helper.assertTrue(RaisinBushBlock.eat(level, root, 7) == 7, "7 bites not taken");
        helper.assertTrue(level.getBlockState(root).getValue(RaisinBushBlock.BITES) == 5, "7 bites of 12 left "
                + level.getBlockState(root).getValue(RaisinBushBlock.BITES));
        level.setBlock(root, RaisinBushBlock.moveOn(level.getBlockState(root)), Block.UPDATE_CLIENTS);
        BlockState dried = level.getBlockState(root);
        helper.assertTrue(dried.getValue(RaisinBushBlock.STAGE) == RaisinStage.RAISINS && dried.getValue(RaisinBushBlock.BITES) == 5,
                "5 berries left dried into " + dried);
        helper.assertTrue(RaisinBushBlock.eat(level, root, 10) == 5, "the last 5 bites not taken");
        helper.assertTrue(level.getBlockState(root).getValue(RaisinBushBlock.STAGE) == RaisinStage.LEAFY, "eaten bare, still "
                + level.getBlockState(root));
        helper.assertTrue(RaisinBushBlock.eat(level, root, 1) == 0, "a bite taken from a leafy bush");
        helper.succeed();
    }

    /**
     * A bush's round on Minecraft's random ticks (a fixed random, so the same every run): leafy, flowers, green, ripe (12
     * bites), raisins (12, none eaten), leafy, 200 rounds; each stage lasting its days on average (within 25%). In the dry
     * season a leafy bush does not flower, while a ripe one ripens on to raisins.
     */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void aBushGoesRoundItsStagesOnRandomTicks(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        WarthogBurrowTests.deepField(helper, 0, 0, 12, 12, 4);
        ServerLevel level = helper.getLevel();
        BlockPos root = helper.absolutePos(new BlockPos(6, FEET, 6));
        RaisinBushBlock.plant(level, root, bush(0, Direction.NORTH, RaisinStage.LEAFY, 0));
        RandomSource random = RandomSource.create(42);
        long[] ticks = new long[RaisinStage.values().length];
        int[] seen = new int[ticks.length];
        RaisinStage was = RaisinStage.LEAFY;
        int since = 0, rounds = 0;
        for (int i = 0; i < 1_000_000 && rounds < 200; i++) {
            level.getBlockState(root).randomTick(level, root, random);
            since++;
            BlockState now = level.getBlockState(root);
            RaisinStage stage = now.getValue(RaisinBushBlock.STAGE);
            if (stage == was) {
                continue;
            }
            helper.assertTrue(stage == was.next(), was.getSerializedName() + " went on to " + stage.getSerializedName());
            int want = stage.fruiting() ? RaisinStage.FULL : 0;
            helper.assertTrue(now.getValue(RaisinBushBlock.BITES) == want, stage.getSerializedName() + " came with "
                    + now.getValue(RaisinBushBlock.BITES) + " bites (" + want + " wanted)");
            ticks[was.ordinal()] += since;
            seen[was.ordinal()]++;
            since = 0;
            was = stage;
            if (stage == RaisinStage.LEAFY) {
                rounds++;
            }
        }
        helper.assertTrue(rounds == 200, "only " + rounds + " rounds");
        StringBuilder days = new StringBuilder();
        for (RaisinStage s : RaisinStage.values()) {
            double mean = ticks[s.ordinal()] / (double) seen[s.ordinal()] / RaisinBushBlock.TICKS_A_DAY;
            days.append(' ').append(s.getSerializedName()).append(String.format(" %.2f", mean));
            helper.assertTrue(Math.abs(mean - s.days) < 0.25 * s.days, s.getSerializedName() + " lasted " + mean + " days on average, "
                    + s.days + " wanted");
        }
        SavannaMod.LOGGER.info("[raisin bush] 200 rounds, the stages' mean days:{}", days);
        // the dry season holds the flowers, not the ripening
        level.setBlock(root, bush(0, Direction.NORTH, RaisinStage.LEAFY, 0), Block.UPDATE_CLIENTS);
        Seasons.setForTests(Seasons.Season.DRY);
        try {
            for (int i = 0; i < 3000; i++) {
                level.getBlockState(root).randomTick(level, root, random);
            }
            helper.assertTrue(level.getBlockState(root).getValue(RaisinBushBlock.STAGE) == RaisinStage.LEAFY,
                    "a leafy bush flowered in the dry season");
            level.setBlock(root, bush(0, Direction.NORTH, RaisinStage.RIPE, RaisinStage.FULL), Block.UPDATE_CLIENTS);
            for (int i = 0; i < 3000 && level.getBlockState(root).getValue(RaisinBushBlock.STAGE) == RaisinStage.RIPE; i++) {
                level.getBlockState(root).randomTick(level, root, random);
            }
            helper.assertTrue(level.getBlockState(root).getValue(RaisinBushBlock.STAGE) == RaisinStage.RAISINS,
                    "a ripe bush in the dry season is " + level.getBlockState(root));
        } finally {
            Seasons.setForTests(null);
        }
        helper.succeed();
    }

    /**
     * A sprout grows into a young bush, keeping its shape and turn; a young bush grows into a grown one only when the
     * grown bush's 17 other blocks give way (a tuft of grass does, a plank does not), its tufts cleared for its guards.
     */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void aSproutGrowsIntoAGrownBushOnlyWithRoom(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        WarthogBurrowTests.deepField(helper, 0, 0, 12, 12, 4);
        WarthogBurrowTests.tufts(helper, 0, 0, 12, 12);
        ServerLevel level = helper.getLevel();
        BlockPos root = helper.absolutePos(new BlockPos(6, FEET, 6));
        level.setBlock(root, RaisinBushBlocks.RAISIN_BUSH_SPROUT.get().defaultBlockState().setValue(RaisinBushYoungBlock.SHAPE, 2)
                .setValue(RaisinBushYoungBlock.FACING, Direction.EAST), Block.UPDATE_ALL);
        BlockState sprout = level.getBlockState(root);
        helper.assertTrue(((RaisinBushYoungBlock) sprout.getBlock()).grow(level, root, sprout), "the sprout did not grow");
        BlockState young = level.getBlockState(root);
        helper.assertTrue(young.is(RaisinBushBlocks.RAISIN_BUSH_YOUNG.get()) && young.getValue(RaisinBushYoungBlock.SHAPE) == 2
                && young.getValue(RaisinBushYoungBlock.FACING) == Direction.EAST, "the sprout grew into " + young);
        level.setBlock(root.offset(1, 1, -1), Blocks.OAK_PLANKS.defaultBlockState(), Block.UPDATE_ALL);
        helper.assertTrue(!((RaisinBushYoungBlock) young.getBlock()).grow(level, root, young), "the young bush grew over a plank");
        helper.assertTrue(level.getBlockState(root) == young, "the young bush is now " + level.getBlockState(root));
        level.setBlock(root.offset(1, 1, -1), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        helper.assertTrue(((RaisinBushYoungBlock) young.getBlock()).grow(level, root, young), "the young bush did not grow with room");
        BlockState grown = level.getBlockState(root);
        helper.assertTrue(whole(level, root) == null, "the grown bush: " + whole(level, root));
        helper.assertTrue(grown.getValue(RaisinBushBlock.SHAPE) == 2 && grown.getValue(RaisinBushBlock.FACING) == Direction.EAST
                && grown.getValue(RaisinBushBlock.STAGE) == RaisinStage.LEAFY, "it grew into " + grown);
        helper.succeed();
    }

    /** A cow sent past a grown bush walks round it: no step of its route in the bush's blocks, and it gets there. */
    @GameTest(template = "arena", timeoutTicks = 400, skyAccess = true)
    public static void anAnimalWalksRoundABush(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        WarthogBurrowTests.deepField(helper, 0, 0, 20, 20, 4);
        ServerLevel level = helper.getLevel();
        BlockPos root = helper.absolutePos(new BlockPos(10, FEET, 10));
        RaisinBushBlock.plant(level, root, bush(1, Direction.WEST, RaisinStage.RIPE, RaisinStage.FULL));
        Vec3 from = helper.absoluteVec(new Vec3(3.5, FEET, 10.5)), to = helper.absoluteVec(new Vec3(17.5, FEET, 10.5));
        Cow cow = EntityType.COW.create(level);
        helper.assertTrue(cow != null, "no cow");
        cow.moveTo(from.x, from.y, from.z, 270.0F, 0.0F);
        // a cow plans routes 16 blocks out, and its planner stops short of a goal 14 blocks off round anything (a partial
        // route, 2 blocks short, 2026-12-06): a longer reach here, so the whole way round is planned in one go
        var reach = cow.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.FOLLOW_RANGE);
        if (reach != null) {
            reach.setBaseValue(32.0);
        }
        level.addFreshEntity(cow);
        AABB bushCells = cells(root);
        boolean[] sent = {false}, through = {false};
        helper.onEachTick(() -> {
            if (!sent[0] && helper.getTick() >= 5) {
                sent[0] = true;
                Path path = cow.getNavigation().createPath(to.x, to.y, to.z, 0);
                helper.assertTrue(path != null && path.canReach(), "no whole route for the cow: " + path);
                StringBuilder nodes = new StringBuilder();
                for (int i = 0; i < path.getNodeCount(); i++) {
                    Node n = path.getNode(i);
                    nodes.append(' ').append(n.x - root.getX()).append(',').append(n.z - root.getZ());
                    if (bushCells.contains(n.x + 0.5, n.y + 0.5, n.z + 0.5)) {
                        through[0] = true;
                    }
                }
                SavannaMod.LOGGER.info("[raisin bush] the cow's route round it (from its root):{}", nodes);
                cow.getNavigation().moveTo(path, 1.0);
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(!through[0], "the cow's route went through the bush");
            helper.assertTrue(cow.position().distanceToSqr(to) < 1.5, "the cow is still on its way: " + cow.position());
        });
    }
}

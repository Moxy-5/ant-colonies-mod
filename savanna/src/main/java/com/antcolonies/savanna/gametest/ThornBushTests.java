package com.antcolonies.savanna.gametest;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.antcolonies.gametest.TestClock;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.BuffaloEntity;
import com.antcolonies.savanna.block.bush.BushHides;
import com.antcolonies.savanna.block.lily.GrownLilyBlock;
import com.antcolonies.savanna.block.lily.LilyRoom;
import com.antcolonies.savanna.block.lily.LilyShape;
import com.antcolonies.savanna.block.lily.LilyYoungBlock;
import com.antcolonies.savanna.block.plant.Blooming;
import com.antcolonies.savanna.block.plant.WoodlandFlowerBlock;
import com.antcolonies.savanna.block.plant.WoodlandPlant;
import com.antcolonies.savanna.registry.SavannaEntities;
import com.antcolonies.savanna.registry.WoodlandPlantBlocks;
import com.antcolonies.savanna.worldgen.DryGroundFeature;
import com.antcolonies.savanna.worldgen.Drylands;
import com.antcolonies.savanna.worldgen.GrassFields;
import com.antcolonies.savanna.worldgen.GrassFieldsFeature;
import com.antcolonies.savanna.worldgen.ThornThicketFeature;
import com.antcolonies.savanna.worldgen.ThornThickets;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The red thornveld's black thorn, sickle bush and flame lily ({@code docs/plans/red-thornveld.md}, step 3): what they do that the
 * woodland's plants do not (those are tested with every plant in {@link WoodlandPlantTests}), and the thickets new land lays.
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class ThornBushTests {
    private static final int FEET = WarthogBurrowTests.FEET, GRASS = WarthogBurrowTests.GRASS;

    private static GrownLilyBlock grown(WoodlandPlant plant) {
        return WoodlandPlantBlocks.of(plant).grown().get();
    }

    private static void command(ServerLevel level, BlockPos at, String command) {
        level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack().withLevel(level).withSuppressedOutput()
                .withPosition(Vec3.atBottomCenterOf(at)), command);
    }

    private static void bush(ServerLevel level, BlockPos root, WoodlandPlant plant, String stage) {
        grown(plant).plant(level, root, WoodlandPlantTests.at(plant, 1, Direction.NORTH, stage), Block.UPDATE_CLIENTS);
    }

    /**
     * A flame lily put down beside a living bush, on any side of it, takes its climbing form turned into the bush; by a wall it leans off the
     * wall; in the open and beside a burned bush it has any of its other forms, even where the climbing one is asked for.
     */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void aFlameLilyClimbsTheBushBesideIt(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        ServerLevel level = helper.getLevel();
        WarthogBurrowTests.deepField(helper, 0, 0, 30, 24, 4);
        int climber = LilyRoom.climbingForm("flame_lily");
        double toward = LilyShape.of("flame_lily", "grown", climber).climbsToward();
        int k = 0;
        for (WoodlandPlant host : List.of(WoodlandPlant.BLACK_THORN, WoodlandPlant.SICKLE_BUSH, WoodlandPlant.WOODLAND_BUSH)) {
            BlockPos root = helper.absolutePos(new BlockPos(5 + 9 * k++, FEET, 6));
            bush(level, root, host, "leafy");
            for (Direction side : Direction.Plane.HORIZONTAL) {
                BlockPos at = root.relative(side, 2).relative(side.getClockWise(), 1);
                command(level, at, "antcolonies bush flame_lily flowering");
                BlockState lily = level.getBlockState(at);
                helper.assertTrue(lily.getBlock() == grown(WoodlandPlant.FLAME_LILY) && lily.getValue(GrownLilyBlock.SHAPE) == climber,
                        "on the " + side + " of the " + host.id() + " stands " + lily);
                double way = Math.toRadians(toward + 90 * GrownLilyBlock.quarters(lily));
                Direction into = side.getOpposite();
                helper.assertTrue(Math.cos(way) * into.getStepX() + Math.sin(way) * into.getStepZ() > 0.99, "it climbs away from its bush: " + lily + " on its " + side);
                helper.assertTrue(WoodlandPlantTests.whole(level, at) == null, "the climber " + WoodlandPlantTests.whole(level, at));
                helper.assertTrue(WoodlandPlantTests.whole(level, root) == null, "its bush " + WoodlandPlantTests.whole(level, root));
            }
        }
        Set<Integer> forms = new HashSet<>();
        BlockPos burned = helper.absolutePos(new BlockPos(5, FEET, 17));
        bush(level, burned, WoodlandPlant.BLACK_THORN, WoodlandPlant.BURNED);
        for (BlockPos at : List.of(helper.absolutePos(new BlockPos(13, FEET, 17)), burned.east(2))) {
            for (int i = 0; i < 40; i++) {
                LilyRoom.Choice c = LilyRoom.chooseNew(level, at, grown(WoodlandPlant.FLAME_LILY), RandomSource.create(i));
                forms.add(c.form());
                helper.assertTrue(c.form() != climber, "with no living bush beside it, it climbs");
            }
            helper.assertTrue(LilyRoom.choose(level, at, grown(WoodlandPlant.FLAME_LILY), climber, Direction.NORTH, RandomSource.create(1)).form() != climber, "asked for, it climbs thin air");
        }
        helper.assertTrue(forms.size() == LilyShape.FORMS - 1, "in the open only the forms " + forms);
        BlockPos wall = helper.absolutePos(new BlockPos(22, FEET, 17));
        level.setBlock(wall, Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(wall.above(), Blocks.STONE.defaultBlockState(), 3);
        helper.assertTrue(LilyRoom.chooseNew(level, wall.east(), grown(WoodlandPlant.FLAME_LILY), RandomSource.create(3)).form() == LilyRoom.leaningForm("flame_lily"), "by a wall it does not lean off it");
        helper.succeed();
    }

    /** The black thorn's hooks hold whoever walks into it to under half their pace, the sickle bush no more than a woodland bush does; neither hurts. */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void aBlackThornHoldsWhoWalksIntoItAndHurtsNobody(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        ServerLevel level = helper.getLevel();
        WarthogBurrowTests.deepField(helper, 0, 0, 22, 8, 4);
        WoodlandPlant[] plants = {WoodlandPlant.BLACK_THORN, WoodlandPlant.SICKLE_BUSH, WoodlandPlant.WOODLAND_BUSH};
        double[] went = new double[plants.length];
        for (int k = 0; k < plants.length; k++) {
            BlockPos root = helper.absolutePos(new BlockPos(3 + 7 * k, FEET, 4));
            bush(level, root, plants[k], "leafy");
            Cow cow = helper.spawn(EntityType.COW, new BlockPos(3 + 7 * k, FEET, 4));
            cow.setNoAi(true);
            for (int step = 0; step < 4; step++) {
                double x = cow.getX();
                cow.move(MoverType.SELF, new Vec3(0.1, 0, 0));
                went[k] = Math.abs(cow.getX() - x);
            }
            helper.assertTrue(cow.getHealth() == cow.getMaxHealth(), "the " + plants[k].id() + " hurt a cow");
            int n = k;
            helper.runAfterDelay(60, () -> helper.assertTrue(cow.getHealth() == cow.getMaxHealth(), "standing in the " + plants[n].id() + " hurt a cow"));
        }
        SavannaMod.LOGGER.info("[thorn thickets] a step of 0.1 blocks in a black thorn goes {}, in a sickle bush {}, in a woodland bush {}", went[0], went[1], went[2]);
        helper.assertTrue(went[0] > 0.02 && went[0] < 0.05 && Math.abs(went[1] - went[2]) < 0.01 && went[1] > 0.07, "steps of " + went[0] + ", " + went[1] + ", " + went[2]);
        helper.runAfterDelay(62, helper::succeed);
    }

    /** All three feed the bees and the moth in flower: a flame lily's nectar runs out sip by sip, a bush covered in blossom has enough; out of flower there is none. */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void theThornveldsFlowersFeedBeesAndMoths(GameTestHelper helper) {
        TestClock.still(helper, 21.0);
        ServerLevel level = helper.getLevel();
        WarthogBurrowTests.deepField(helper, 0, 0, 22, 8, 4);
        int k = 0;
        for (WoodlandPlant plant : List.of(WoodlandPlant.BLACK_THORN, WoodlandPlant.SICKLE_BUSH, WoodlandPlant.FLAME_LILY)) {
            BlockPos root = helper.absolutePos(new BlockPos(3 + 7 * k++, FEET, 4));
            Blooming blooming = (Blooming) grown(plant);
            command(level, root, "antcolonies bush " + plant.id() + " flowering");
            BlockState open = level.getBlockState(root);
            helper.assertTrue(blooming.blooms(open) == (plant.bush() ? Blooming.BUSH : Blooming.FLOWER) && blooming.feedsMoths() && blooming.nightNectar(open)
                    && blooming.flowers(open).size() >= 2, plant.id() + " in flower feeds nobody: " + open + ", " + blooming.flowers(open).size() + " places to sip");
            int sips = 0;
            while (sips < 12 && Blooming.sip(level, root)) {
                sips++;
            }
            helper.assertTrue(plant.bush() ? sips == 12 && level.getBlockState(root) == open : sips > 0 && sips < 12, sips + " sips from a " + plant.id());
            command(level, root, "antcolonies bush " + plant.id() + " leafy");
            helper.assertTrue(level.getBlockState(root).getBlock() == grown(plant) && !Blooming.sip(level, root) && blooming.blooms(level.getBlockState(root)) == 0, "a leafy " + plant.id() + " has nectar");
        }
        BlockPos thorn = helper.absolutePos(new BlockPos(3, FEET, 4));
        helper.assertTrue(BushHides.leafyAt(level, thorn.east(), level.getBlockState(thorn.east())), "no cover for a hare in a black thorn");
        helper.succeed();
    }

    /**
     * New land's thickets over nine chunks of the thornveld: every bush the rule names stands whole, grown or young, on level ground, no more and no less;
     * every flame lily put climbs a grown bush; none on a trail, and no half of a tall grass left hanging. A buffalo, two blocks wide,
     * finds a way from each corner to the opposite one.
     */
    @GameTest(template = "arena", timeoutTicks = 200, skyAccess = true)
    public static void newLandLaysItsThornThicketsWithWaysBetween(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        ServerLevel level = helper.getLevel();
        WarthogBurrowTests.deepField(helper, 0, 0, 64, 64, 4);
        BlockPos a = helper.absolutePos(new BlockPos(0, FEET, 0)), b = helper.absolutePos(new BlockPos(64, FEET, 64));
        int x0 = (Math.min(a.getX(), b.getX()) + 15) & ~15, z0 = (Math.min(a.getZ(), b.getZ()) + 15) & ~15, y = a.getY(), most = 0;
        long seed = 0;
        for (long s = 1; s <= 60; s++) {                // the thickest of sixty pieces of land
            int bushes = 0;
            for (int c = 0; c < 9; c++) {
                bushes += (int) ThornThickets.in(s, x0 + 16 * (c % 3), z0 + 16 * (c / 3), (x, z) -> 64).stream().filter(p -> p.kind() != ThornThickets.Kind.FLAME_LILY).count();
            }
            if (bushes > most) {
                most = bushes;
                seed = s;
            }
        }
        int laid = 0, bushes = 0, young = 0, lilies = 0, flowering = 0, thorns = 0;
        Set<BlockPos> named = new HashSet<>(), lilyPlaces = new HashSet<>();
        for (int c = 0; c < 9; c++) {
            int cx = x0 + 16 * (c % 3), cz = z0 + 16 * (c / 3);
            DryGroundFeature.lay(level, cx, cz, seed, Drylands.Corners.all(1), Drylands.Corners.all(0), Drylands.Corners.all(64), true);
            GrassFieldsFeature.lay(level, cx, cz, seed, Drylands.Corners.all(1), Drylands.Corners.all(0), Drylands.Corners.all(64), true);
        }
        for (int c = 0; c < 9; c++) {
            int cx = x0 + 16 * (c % 3), cz = z0 + 16 * (c / 3);
            laid += ThornThicketFeature.lay(level, RandomSource.create(c), seed, cx, cz, (x, z) -> 64, (x, z) -> true, true);
            for (ThornThickets.Plant p : ThornThickets.in(seed, cx, cz, (x, z) -> 64)) {
                (p.kind() == ThornThickets.Kind.FLAME_LILY ? lilyPlaces : named).add(new BlockPos(p.x(), y, p.z()));
            }
        }
        for (int dx = 0; dx < 48; dx++) {
            for (int dz = 0; dz < 48; dz++) {
                BlockPos p = new BlockPos(x0 + dx, y, z0 + dz);
                BlockState s = level.getBlockState(p), up = level.getBlockState(p.above());
                for (BlockState half : new BlockState[] {s, up}) {
                    if (half.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) {
                        boolean upper = half.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER;
                        helper.assertTrue(upper == (half == up) && (upper ? s : up).is(half.getBlock()), "half a tall grass at " + helper.relativePos(p) + ": " + s + " under " + up);
                    }
                }
                GrownLilyBlock grown = s.getBlock() instanceof GrownLilyBlock g ? g : s.getBlock() instanceof LilyYoungBlock small ? small.grown() : null;
                if (grown == null) {
                    helper.assertTrue(!named.contains(p), "no bush at " + helper.relativePos(p) + ", where the rule has one: " + s);
                    continue;
                }
                String what = grown.species() + " at " + helper.relativePos(p);
                young += s.getBlock() instanceof LilyYoungBlock ? 1 : 0;
                helper.assertTrue(s.getBlock() instanceof LilyYoungBlock || WoodlandPlantTests.whole(level, p) == null, what + ": " + WoodlandPlantTests.whole(level, p));
                helper.assertTrue(GrassFields.fromTrail(seed, p.getX(), p.getZ(), 1) > 0, what + " stands on a trail");
                if (grown instanceof WoodlandFlowerBlock) {
                    lilies++;
                    helper.assertTrue(lilyPlaces.contains(p), what + ": the rule has none there");
                    boolean beside = false;
                    for (Direction d : Direction.Plane.HORIZONTAL) {
                        beside |= BushHides.leafyAt(level, p.relative(d), level.getBlockState(p.relative(d)));
                    }
                    helper.assertTrue(beside && s.getValue(grown.shapeProperty()) == LilyRoom.climbingForm("flame_lily"), what + " climbs nothing: " + s);
                } else {
                    bushes++;
                    helper.assertTrue(named.contains(p), what + ": the rule has none there");
                    if (s.getBlock() == grown(WoodlandPlant.BLACK_THORN)) {
                        thorns++;
                        flowering += s.getValue(WoodlandPlant.BLACK_THORN.stage()).equals("flowering") ? 1 : 0;
                    }
                }
            }
        }
        SavannaMod.LOGGER.info("[thorn thickets] nine chunks of seed {}: {} bushes ({} of {} grown black thorns in flower), {} flame lilies of {} the rule names, {} of all young", seed, bushes, flowering,
                thorns, lilies, lilyPlaces.size(), young);
        helper.assertTrue(bushes == named.size() && bushes >= 25 && laid == bushes + lilies && lilies > 0 && flowering > 0, "laid " + laid + ": " + bushes + " bushes of " + named.size() + ", " + lilies + " lilies, "
                + flowering + " in flower");
        BuffaloEntity buffalo = SavannaEntities.BUFFALO.get().create(level);
        helper.assertTrue(buffalo != null, "no buffalo");
        buffalo.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.FOLLOW_RANGE).setBaseValue(90);
        for (int turned = 0; turned < 2; turned++) {
            BlockPos from = room(level, buffalo, new BlockPos(x0 + 3, y, turned == 0 ? z0 + 3 : z0 + 44)), to = room(level, buffalo, new BlockPos(x0 + 44, y, turned == 0 ? z0 + 44 : z0 + 3));
            buffalo.moveTo(Vec3.atBottomCenterOf(from));
            buffalo.setOnGround(true);
            buffalo.getNavigation().setMaxVisitedNodesMultiplier(10);
            Path path = buffalo.getNavigation().createPath(to, 1);
            helper.assertTrue(path != null && path.canReach(), "no way for a buffalo from " + helper.relativePos(from) + " to " + helper.relativePos(to));
            SavannaMod.LOGGER.info("[thorn thickets] a buffalo's way over {} blocks is {} steps", Math.round(Math.sqrt(from.distSqr(to))), path.getNodeCount());
        }
        helper.succeed();
    }

    /** The nearest spot to at with room for a buffalo and none of a bush in it. */
    private static BlockPos room(ServerLevel level, BuffaloEntity buffalo, BlockPos at) {
        for (BlockPos p : BlockPos.withinManhattan(at, 6, 0, 6)) {
            boolean free = true;
            for (BlockPos q : BlockPos.betweenClosed(p.offset(-1, 0, -1), p.offset(1, 1, 1))) {
                free &= !BushHides.leafyAt(level, q, level.getBlockState(q));
            }
            if (free) {
                return p.immutable();
            }
        }
        return at;
    }
}

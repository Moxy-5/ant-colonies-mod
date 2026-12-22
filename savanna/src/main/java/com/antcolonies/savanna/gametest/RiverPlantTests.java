package com.antcolonies.savanna.gametest;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.HippoGrassBlock;
import com.antcolonies.savanna.block.HippoGrassClumpBlock;
import com.antcolonies.savanna.block.ReedBlock;
import com.antcolonies.savanna.registry.SavannaBlocks;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Reeds and hippo grass (2026-11-22, {@code docs/plans/papyrus-and-hippo-grass.md} step 2): where a reed column roots,
 * how tall it grows and that it falls with its foot; hippo grass mats going out from their clump, turning with it ring by
 * ring and dying back from the outside in.
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class RiverPlantTests {
    /**
     * A basin: stone floor (y 0), a silt bed (y 1), stone walls round {@code x0..x1, z0..z1}, water {@code deep} blocks
     * over the bed and air above it up to y 8.
     */
    private static void basin(GameTestHelper helper, int x0, int z0, int x1, int z1, int deep) {
        for (int x = x0 - 1; x <= x1 + 1; x++) {
            for (int z = z0 - 1; z <= z1 + 1; z++) {
                boolean wall = x < x0 || x > x1 || z < z0 || z > z1;
                helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
                helper.setBlock(new BlockPos(x, 1, z), wall ? Blocks.STONE : SavannaBlocks.SILT.get());
                for (int y = 2; y <= 8; y++) {
                    helper.setBlock(new BlockPos(x, y, z), wall && y < 2 + deep ? Blocks.STONE : !wall && y < 2 + deep ? Blocks.WATER : Blocks.AIR);
                }
            }
        }
    }

    private static boolean roots(GameTestHelper helper, BlockPos rel) {
        BlockPos pos = helper.absolutePos(rel);
        BlockState reed = SavannaBlocks.REEDS.get().defaultBlockState()
                .setValue(ReedBlock.WATERLOGGED, helper.getLevel().getFluidState(pos).isSource());
        return reed.canSurvive(helper.getLevel(), pos);
    }

    /**
     * Reeds root in water 1 or 2 deep and on the bed at the waterline (water beside it), never in water 3 deep, on dry
     * ground away from water, or on stone.
     */
    @GameTest(template = "arena", timeoutTicks = 40)
    public static void reedsRootInShallowWaterAndAtTheWaterline(GameTestHelper helper) {
        basin(helper, 2, 2, 4, 4, 1);
        basin(helper, 8, 2, 10, 4, 2);
        basin(helper, 14, 2, 16, 4, 3);
        helper.assertTrue(roots(helper, new BlockPos(3, 2, 3)), "reeds should root in water 1 deep");
        helper.assertTrue(roots(helper, new BlockPos(9, 2, 3)), "reeds should root in water 2 deep");
        helper.assertFalse(roots(helper, new BlockPos(15, 2, 3)), "reeds should not root in water 3 deep");
        // the waterline: a silt bank beside the 1-deep basin (its wall's top swapped for silt, level with the water), and
        // silt far from any water
        helper.setBlock(new BlockPos(5, 2, 3), SavannaBlocks.SILT.get());
        helper.assertTrue(roots(helper, new BlockPos(5, 3, 3)), "reeds should root on the bank with water beside it");
        for (int x = 2; x <= 6; x++) {
            helper.setBlock(new BlockPos(x, 0, 10), Blocks.STONE);
            helper.setBlock(new BlockPos(x, 1, 10), x == 6 ? Blocks.STONE : SavannaBlocks.SILT.get());
            helper.setBlock(new BlockPos(x, 2, 10), Blocks.AIR);
        }
        helper.assertFalse(roots(helper, new BlockPos(3, 2, 10)), "reeds should not root on dry ground away from water");
        helper.assertFalse(roots(helper, new BlockPos(6, 2, 10)), "reeds should not root on stone");
        helper.succeed();
    }

    /**
     * A reed column in water 1 deep grows a block at a time to its height (the water block and 2 or 3 over it), the top
     * block drawn with the plume, the one in the water waterlogged; broken at its foot, the whole column falls.
     */
    @GameTest(template = "arena", timeoutTicks = 60)
    public static void aReedColumnGrowsToItsHeightAndFallsWithItsFoot(GameTestHelper helper) {
        basin(helper, 2, 2, 4, 4, 1);
        ServerLevel level = helper.getLevel();
        ReedBlock reeds = SavannaBlocks.REEDS.get();
        BlockPos foot = helper.absolutePos(new BlockPos(3, 2, 3));
        level.setBlock(foot, reeds.defaultBlockState().setValue(ReedBlock.WATERLOGGED, true), Block.UPDATE_ALL);
        BlockPos top = foot;
        int grew = 0;
        while (reeds.grow(level, top) && grew < 10) {
            top = top.above();
            grew++;
        }
        int height = top.getY() - foot.getY() + 1, want = 1 + ReedBlock.aboveWater(foot);
        helper.assertTrue(height == want, "the column should stand " + want + " blocks (1 in the water), stands " + height);
        for (BlockPos at = foot; at.getY() <= top.getY(); at = at.above()) {
            BlockState s = level.getBlockState(at);
            helper.assertTrue(s.is(reeds), "a reed block missing at " + at);
            helper.assertTrue(s.getValue(ReedBlock.TOP) == at.equals(top), "only the top block should have the plume");
            helper.assertTrue(s.getValue(ReedBlock.WATERLOGGED) == at.equals(foot), "only the block in the water should hold water");
        }
        level.destroyBlock(foot, false);
        BlockPos last = top;
        helper.runAfterDelay(10, () -> {
            for (BlockPos at = foot; at.getY() <= last.getY(); at = at.above()) {
                helper.assertFalse(level.getBlockState(at).is(reeds), "the column should fall with its foot, still at " + at);
            }
            helper.succeed();
        });
    }

    /**
     * Pushing through reeds (step 3): a pushed column is marked pushed on every block (the client then draws it bent) and
     * stays so while a big body stands in it; once it is gone the column settles for the spring back, then is still. A
     * chicken is too small to push.
     */
    @GameTest(template = "arena", timeoutTicks = 120)
    public static void aPushedReedColumnStaysPushedWhileTouchedThenSettles(GameTestHelper helper) {
        basin(helper, 2, 2, 4, 4, 1);
        ServerLevel level = helper.getLevel();
        ReedBlock reeds = SavannaBlocks.REEDS.get();
        BlockPos foot = helper.absolutePos(new BlockPos(3, 2, 3));
        level.setBlock(foot, reeds.defaultBlockState().setValue(ReedBlock.WATERLOGGED, true), Block.UPDATE_ALL);
        BlockPos top = foot;
        while (reeds.grow(level, top)) {
            top = top.above();
        }
        BlockPos last = top;
        java.util.function.IntPredicate all = push -> {
            for (BlockPos at = foot; at.getY() <= last.getY(); at = at.above()) {
                if (level.getBlockState(at).getValue(com.antcolonies.savanna.block.PlantPush.PUSH) != push) {
                    return false;
                }
            }
            return true;
        };
        helper.assertFalse(com.antcolonies.savanna.block.PlantPush.pusher(helper.spawnWithNoFreeWill(net.minecraft.world.entity.EntityType.CHICKEN, 8.5F, 2, 8.5F)),
                "a chicken should be too small to push reeds");
        net.minecraft.world.entity.Mob husk = helper.spawnWithNoFreeWill(net.minecraft.world.entity.EntityType.HUSK, 3.5F, 2, 3.5F);
        reeds.push(level, last);
        helper.assertTrue(all.test(com.antcolonies.savanna.block.PlantPush.PUSHED), "the whole column should be marked pushed");
        helper.runAtTickTime(14, () -> {
            helper.assertTrue(all.test(com.antcolonies.savanna.block.PlantPush.PUSHED), "the column should stay pushed while the husk stands in it");
            husk.discard();
        });
        helper.runAtTickTime(26, () -> helper.assertTrue(all.test(com.antcolonies.savanna.block.PlantPush.SETTLING),
                "the column should settle once nothing touches it"));
        helper.runAtTickTime(60, () -> {
            helper.assertTrue(all.test(com.antcolonies.savanna.block.PlantPush.STILL), "the column should be still after settling");
            helper.succeed();
        });
    }

    /**
     * A hippo pushes plants with its whole body as drawn (5 blocks nose to rump), not only its square box (1.9 across):
     * the blocks 2 ahead of its middle and 2 behind lie under its body's hit boxes, 2 to the side and past its nose do not;
     * a husk's is just its box (the user, 2026-11-22: "the hippo is also missing the ones it should hit").
     */
    @GameTest(template = "arena", timeoutTicks = 20)
    public static void aHippoPushesPlantsWithItsWholeBodyNotOnlyItsBox(GameTestHelper helper) {
        for (int x = 2; x <= 20; x++) {
            for (int z = 2; z <= 20; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            }
        }
        ServerLevel level = helper.getLevel();
        net.minecraft.world.entity.Mob hippo = helper.spawnWithNoFreeWill(com.antcolonies.savanna.registry.SavannaEntities.HIPPO.get(), 10.5F, 2, 10.5F);
        hippo.setYRot(-90);                                   // facing +x
        hippo.setYBodyRot(-90);
        net.minecraft.world.entity.Mob husk = helper.spawnWithNoFreeWill(net.minecraft.world.entity.EntityType.HUSK, 15.5F, 2, 15.5F);
        helper.runAtTickTime(3, () -> {                       // its body's boxes are set on its tick
            BlockPos mid = helper.absolutePos(new BlockPos(10, 2, 10));
            double size = hippo.getScale();
            java.util.function.Predicate<BlockPos> under = pos -> com.antcolonies.savanna.block.PlantPush.touched(level, new net.minecraft.world.phys.AABB(pos));
            helper.assertTrue(under.test(mid.offset((int) Math.floor(2 * size), 0, 0)), "the block at its nose should lie under it");
            helper.assertTrue(under.test(mid.offset(-(int) Math.floor(2 * size), 0, 0)), "the block at its rump should lie under it");
            helper.assertFalse(under.test(mid.offset(0, 0, 2)), "a block 2 to its side should not");
            helper.assertFalse(under.test(mid.offset((int) Math.ceil(2.6 * size) + 1, 0, 0)), "a block past its nose should not");
            BlockPos at = helper.absolutePos(new BlockPos(15, 2, 15));
            helper.assertTrue(under.test(at) && !under.test(at.east()), "a husk should touch only its own block");
            helper.succeed();
        });
    }

    /**
     * A long animal's body hit boxes (2026-11-22, the user: "my hits aren't really that accurate, is there no way to sculpt
     * a hit box cleverly"): its boxes take the ids right after its own and the level finds them by id (so a player's swing
     * at one reaches the server), they lie along its body as it faces, and a hit on one (a crocodile's head, its tail's
     * tip) hurts the animal.
     */
    @GameTest(template = "arena", timeoutTicks = 20)
    public static void hitsOnALongAnimalsBodyLandOnIt(GameTestHelper helper) {
        for (int x = 2; x <= 20; x++) {
            for (int z = 2; z <= 20; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            }
        }
        ServerLevel level = helper.getLevel();
        net.minecraft.world.entity.Mob croc = helper.spawnWithNoFreeWill(com.antcolonies.savanna.registry.SavannaEntities.CROCODILE.get(), 10.5F, 2, 10.5F);
        croc.setYRot(0);                                      // facing +z
        croc.setYBodyRot(0);
        helper.runAtTickTime(3, () -> {
            net.neoforged.neoforge.entity.PartEntity<?>[] parts = croc.getParts();
            helper.assertTrue(croc.isMultipartEntity() && parts != null && parts.length > 2, "a crocodile should have body hit boxes");
            for (int i = 0; i < parts.length; i++) {
                helper.assertTrue(parts[i].getId() == croc.getId() + i + 1, "its boxes should take the ids after its own");
                helper.assertTrue(level.getEntityOrPart(parts[i].getId()) == parts[i], "the level should find box " + i + " by its id");
            }
            net.minecraft.world.entity.Entity head = parts[0], tip = parts[parts.length - 1];
            double size = croc.getScale();
            helper.assertTrue(head.getZ() - croc.getZ() > 2 * size, "its first box should lie on its snout, 2 to 2.8 ahead, was " + (head.getZ() - croc.getZ()));
            helper.assertTrue(croc.getZ() - tip.getZ() > 4 * size, "its last tail box should lie near its tail's tip, 4.7 behind, was " + (croc.getZ() - tip.getZ()));
            helper.assertTrue(Math.abs(tip.getX() - croc.getX()) < 0.01, "its tail should lie straight behind it");
            helper.assertTrue(level.getEntities((net.minecraft.world.entity.Entity) null, tip.getBoundingBox()).contains(tip),
                    "a swing or an arrow at the tail's tip should find the box there");
            helper.assertTrue(level.getEntities(croc.getType(), croc.getBoundingBox().inflate(8), e -> true).size() == 1,
                    "a search by the crocodile's type should find it once, never its body's boxes (they have their own type)");
            float before = croc.getHealth();
            helper.assertTrue(tip.hurt(level.damageSources().generic(), 3) && croc.getHealth() < before, "a hit on the tail's tip should hurt the crocodile");
            helper.succeed();
        });
    }

    /**
     * Hippo grass: a clump on a silt bank sends mats out over the water (young only 1 block out); the mats take the
     * clump's stage ring by ring; dying back they go from the outside in, the clump staying, which then comes round to
     * young again.
     */
    @GameTest(template = "arena", timeoutTicks = 40)
    public static void hippoGrassTurnsWithItsClumpAndDiesBackToTheBank(GameTestHelper helper) {
        basin(helper, 2, 3, 10, 8, 1);
        ServerLevel level = helper.getLevel();
        RandomSource random = RandomSource.create(5);
        for (int x = 2; x <= 10; x++) {                       // the bank: silt over the wall on the z 2 side
            helper.setBlock(new BlockPos(x, 2, 2), SavannaBlocks.SILT.get());
        }
        BlockPos clump = helper.absolutePos(new BlockPos(6, 3, 2));
        BlockPos r1 = clump.south(), r2 = r1.south(), r3 = r2.south();
        level.setBlock(clump, SavannaBlocks.HIPPO_GRASS_CLUMP.get().defaultBlockState().setValue(HippoGrassClumpBlock.STAGE, HippoGrassClumpBlock.YOUNG), Block.UPDATE_ALL);
        helper.assertTrue(level.getBlockState(clump).canSurvive(level, clump), "a clump should live on the bank by the water");
        helper.assertFalse(HippoGrassBlock.sendOut(level, r2, HippoGrassClumpBlock.YOUNG, 2), "young hippo grass should reach only 1 block out");
        helper.assertTrue(HippoGrassBlock.sendOut(level, r1, HippoGrassClumpBlock.YOUNG, 1), "a young clump should send a mat out beside it");
        helper.assertTrue(HippoGrassBlock.sendOut(level, r2, HippoGrassClumpBlock.GROWN, 2) == (HippoGrassBlock.mostReachAt(r2) >= 2),
                "a grown mat should reach 2 out only where the edge lets it");
        // the next two rings laid by hand whatever the ragged edge, to watch them turn and die back
        BlockState mat = SavannaBlocks.HIPPO_GRASS.get().defaultBlockState().setValue(HippoGrassBlock.STAGE, HippoGrassClumpBlock.YOUNG);
        level.setBlock(r2, mat.setValue(HippoGrassBlock.REACH, 2), Block.UPDATE_ALL);
        level.setBlock(r3, mat.setValue(HippoGrassBlock.REACH, 3), Block.UPDATE_ALL);
        level.setBlock(clump, level.getBlockState(clump).setValue(HippoGrassClumpBlock.STAGE, HippoGrassClumpBlock.FLOWERING), Block.UPDATE_ALL);
        level.getBlockState(r3).randomTick(level, r3, random);
        helper.assertTrue(level.getBlockState(r3).getValue(HippoGrassBlock.STAGE) == HippoGrassClumpBlock.YOUNG,
                "the outer mat should wait for the ring nearer the bank");
        for (BlockPos at : new BlockPos[] {r1, r2, r3}) {
            level.getBlockState(at).randomTick(level, at, random);
            helper.assertTrue(level.getBlockState(at).getValue(HippoGrassBlock.STAGE) == HippoGrassClumpBlock.FLOWERING,
                    "the mats should flower with their clump, ring by ring");
        }
        level.setBlock(clump, level.getBlockState(clump).setValue(HippoGrassClumpBlock.STAGE, HippoGrassClumpBlock.DYING), Block.UPDATE_ALL);
        for (BlockPos at : new BlockPos[] {r1, r2, r3}) {
            level.getBlockState(at).randomTick(level, at, random);
        }
        for (int i = 0; i < 40; i++) {                         // the inner mats hold on while one lies farther out
            level.getBlockState(r1).randomTick(level, r1, random);
            level.getBlockState(r2).randomTick(level, r2, random);
        }
        helper.assertTrue(level.getBlockState(r1).is(SavannaBlocks.HIPPO_GRASS.get()) && level.getBlockState(r2).is(SavannaBlocks.HIPPO_GRASS.get()),
                "dying back should go from the outside in");
        for (int i = 0; i < 40; i++) {
            for (BlockPos at : new BlockPos[] {r3, r2, r1}) {
                BlockState s = level.getBlockState(at);
                if (s.is(SavannaBlocks.HIPPO_GRASS.get())) {
                    s.randomTick(level, at, random);
                }
            }
        }
        for (BlockPos at : new BlockPos[] {r1, r2, r3}) {
            helper.assertTrue(level.getBlockState(at).isAir(), "every mat should be gone once died back, still at " + at);
        }
        helper.assertTrue(level.getBlockState(clump).is(SavannaBlocks.HIPPO_GRASS_CLUMP.get()), "the clump should live on");
        helper.assertTrue(HippoGrassClumpBlock.next(HippoGrassClumpBlock.DYING) == HippoGrassClumpBlock.YOUNG, "dying back should come round to young");
        helper.succeed();
    }

    /**
     * New land's river plants scene: a basin 3 deep (water top y 4), a silt bank flush with the water along z 2 to 4, a
     * shallow shelf 2 deep along z 5 to 7, the rest 3 deep, and a sand bar (red river sand, bank and bed) over x 14 to 17.
     * Returns the absolute water top.
     */
    private static int riverPlantsScene(GameTestHelper helper) {
        basin(helper, 2, 2, 17, 17, 3);
        for (int x = 2; x <= 17; x++) {
            for (int z = 2; z <= 7; z++) {
                BlockState ground = x >= 14 ? SavannaBlocks.RED_SAND.dry().get().defaultBlockState() : SavannaBlocks.SILT.get().defaultBlockState();
                int top = z <= 4 ? 4 : 2;                          // the bank's top level with the water; the shelf's bed under 2 of water
                for (int y = 2; y <= top; y++) {
                    helper.setBlock(new BlockPos(x, y, z), ground);
                }
            }
        }
        return helper.absolutePos(new BlockPos(0, 4, 0)).getY();
    }

    private static com.antcolonies.savanna.worldgen.RiverPlantsFeature.Plan plantsPlan(GameTestHelper helper, long seed, boolean reeds) {
        BlockPos a = helper.absolutePos(new BlockPos(2, 0, 2)), b = helper.absolutePos(new BlockPos(17, 0, 17));
        int ax = Math.min(a.getX(), b.getX()), bx = Math.max(a.getX(), b.getX()), az = Math.min(a.getZ(), b.getZ()), bz = Math.max(a.getZ(), b.getZ());
        var all = com.antcolonies.savanna.worldgen.RiverPlantsFeature.Patches.ALL;
        var none = com.antcolonies.savanna.worldgen.RiverPlantsFeature.Patches.NONE;
        return new com.antcolonies.savanna.worldgen.RiverPlantsFeature.Plan(seed,
                p -> p.getX() >= ax && p.getX() <= bx && p.getZ() >= az && p.getZ() <= bz, reeds ? all : none, reeds ? none : all);
    }

    private static int layPlants(GameTestHelper helper, int top, com.antcolonies.savanna.worldgen.RiverPlantsFeature.Plan plan) {
        BlockPos a = helper.absolutePos(new BlockPos(2, 0, 2)), b = helper.absolutePos(new BlockPos(17, 0, 17));
        return com.antcolonies.savanna.worldgen.RiverPlantsFeature.lay(helper.getLevel(), Math.min(a.getX(), b.getX()), Math.min(a.getZ(), b.getZ()),
                Math.abs(a.getX() - b.getX()) + 1, Math.abs(a.getZ() - b.getZ()) + 1, top, plan);
    }

    /**
     * New land's reed beds (reeds and hippo grass step 4): where the patches say, full-height columns in water 1 or 2 deep
     * and at the waterline, never in water 3 deep, back on the dry bank, or on or beside a sand bar.
     */
    @GameTest(template = "arena", timeoutTicks = 20)
    public static void newLandReedBedsStandInTheShallowsAndNeverOnSand(GameTestHelper helper) {
        int top = riverPlantsScene(helper);
        int laid = layPlants(helper, top, plantsPlan(helper, 1, true));
        ServerLevel level = helper.getLevel();
        int shelf = 0, waterline = 0;
        for (int x = 2; x <= 17; x++) {
            for (int z = 2; z <= 17; z++) {
                for (int y = 2; y <= 8; y++) {
                    BlockState state = level.getBlockState(helper.absolutePos(new BlockPos(x, y, z)));
                    if (!(state.getBlock() instanceof ReedBlock reed)) {
                        continue;
                    }
                    helper.assertTrue(x <= 12, "a reed on or beside the sand bar at x " + x + " z " + z);
                    helper.assertTrue(z >= 4 && z <= 7, "a reed back on the dry bank or in water 3 deep at z " + z);
                    BlockPos abs = helper.absolutePos(new BlockPos(x, y, z));
                    if (!level.getBlockState(abs.below()).is(reed)) {         // a column's foot
                        int height = 0;
                        while (level.getBlockState(abs.above(height)).is(reed)) {
                            height++;
                        }
                        helper.assertTrue(height == ReedBlock.fullHeight(level, abs) && level.getBlockState(abs.above(height - 1)).getValue(ReedBlock.TOP),
                                "a reed column at x " + x + " z " + z + " should stand full height with its plume on top (" + height + " tall)");
                        if (z == 4) {
                            waterline++;
                        } else {
                            shelf++;
                        }
                    }
                }
            }
        }
        helper.assertTrue(shelf == 11 * 3 && waterline == 11, "reeds should fill the shelf (33) and the waterline (11) away from the sand: " + shelf + ", " + waterline + " (laid " + laid + ")");
        helper.succeed();
    }

    /**
     * New land's hippo grass: clumps on the bank at the waterline, mats lying out over the water ring by ring (each mat
     * r out beside one r - 1 out, or the clump), at most 3 out and no farther than the spot's own reach, at the patch's
     * stage, never on or beside the sand bar.
     */
    @GameTest(template = "arena", timeoutTicks = 20)
    public static void newLandHippoGrassGrowsOutFromTheBankAndNeverOnSand(GameTestHelper helper) {
        int top = riverPlantsScene(helper);
        BlockPos mid = helper.absolutePos(new BlockPos(8, 0, 4));
        long seed = 0;
        while (com.antcolonies.savanna.worldgen.RiverPlantsFeature.stageAt(seed, mid.getX(), mid.getZ()) != HippoGrassClumpBlock.GROWN
                || com.antcolonies.savanna.worldgen.RiverPlantsFeature.stageAt(seed, mid.getX() + 8, mid.getZ() + 8) != HippoGrassClumpBlock.GROWN
                || com.antcolonies.savanna.worldgen.RiverPlantsFeature.stageAt(seed, mid.getX() - 8, mid.getZ() - 8) != HippoGrassClumpBlock.GROWN) {
            seed++;                                             // a seed whose patch here is grown, so its mats reach out
        }
        layPlants(helper, top, plantsPlan(helper, seed, false));
        ServerLevel level = helper.getLevel();
        int clumps = 0, mats = 0, farthest = 0;
        for (int x = 2; x <= 17; x++) {
            for (int z = 2; z <= 17; z++) {
                for (int y = 2; y <= 8; y++) {
                    BlockPos abs = helper.absolutePos(new BlockPos(x, y, z));
                    BlockState state = level.getBlockState(abs);
                    if (state.getBlock() instanceof HippoGrassClumpBlock) {
                        helper.assertTrue(z == 4 && y == 5 && x <= 12, "a clump off the waterline or by the sand at x " + x + " y " + y + " z " + z);
                        helper.assertTrue(state.getValue(HippoGrassClumpBlock.STAGE) == HippoGrassClumpBlock.GROWN, "the clump should be at its patch's stage");
                        clumps++;
                    } else if (state.getBlock() instanceof HippoGrassBlock) {
                        int reach = state.getValue(HippoGrassBlock.REACH);
                        helper.assertTrue(x <= 12 && y == 5 && reach == z - 4, "a mat at x " + x + " z " + z + " should lie " + (z - 4) + " out on the surface, not " + reach);
                        helper.assertTrue(reach <= HippoGrassBlock.mostReachAt(abs), "a mat farther out than its spot allows");
                        BlockState nearer = level.getBlockState(abs.north());
                        helper.assertTrue(reach == 1 ? nearer.getBlock() instanceof HippoGrassClumpBlock
                                : nearer.getBlock() instanceof HippoGrassBlock && nearer.getValue(HippoGrassBlock.REACH) == reach - 1,
                                "a mat " + reach + " out should lie beside the ring nearer the bank");
                        mats++;
                        farthest = Math.max(farthest, reach);
                    }
                }
            }
        }
        helper.assertTrue(clumps == 11 && mats >= 11 && farthest >= 2, "clumps all along the waterline away from the sand (11) and mats out from them: "
                + clumps + " clumps, " + mats + " mats, farthest " + farthest);
        helper.succeed();
    }
}

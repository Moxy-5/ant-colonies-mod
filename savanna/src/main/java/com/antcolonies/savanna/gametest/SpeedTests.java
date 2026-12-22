package com.antcolonies.savanna.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.registry.SavannaEntities;
import com.antcolonies.speed.DryGround;
import com.antcolonies.speed.NearSections;
import com.antcolonies.speed.Outlines;
import com.antcolonies.speed.PlainGround;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.AbortableIterationConsumer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.entity.EntitySectionStorage;
import net.minecraft.world.level.entity.Visibility;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.entity.PartEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The shortcuts of {@code com.antcolonies.speed} give the very answer Minecraft's own long way gives. */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class SpeedTests {
    /**
     * What stands in a mover's way and what it stands on, with {@link PlainGround} and without: the same blocks in the same
     * order, on plain blocks, then with fences, walls and shulker boxes put in after the land was already looked at as plain,
     * then with them taken away again.
     */
    @GameTest(template = "arena", timeoutTicks = 40)
    public static void plainGroundFindsTheSameBlocks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        RandomSource random = RandomSource.create(183);
        BlockState[] plain = {Blocks.STONE.defaultBlockState(), Blocks.OAK_SLAB.defaultBlockState(), Blocks.OAK_STAIRS.defaultBlockState(),
                Blocks.SHORT_GRASS.defaultBlockState(), Blocks.WATER_CAULDRON.defaultBlockState(), Blocks.AIR.defaultBlockState()};
        BlockState[] out = {Blocks.OAK_FENCE.defaultBlockState(), Blocks.COBBLESTONE_WALL.defaultBlockState(),
                Blocks.OAK_FENCE.defaultBlockState().setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(Direction.EAST), true), Blocks.SHULKER_BOX.defaultBlockState(),
                Blocks.OAK_STAIRS.defaultBlockState().setValue(net.minecraft.world.level.block.StairBlock.WATERLOGGED, true)};
        BlockPos corner = helper.absolutePos(new BlockPos(14, 12, 14));
        List<BlockPos> changed = new ArrayList<>();
        Mob mob = helper.spawnWithNoFreeWill(EntityType.CHICKEN, new BlockPos(2, 12, 2));
        int found = 0, foundOut = 0;
        boolean was = PlainGround.on;
        try {
            for (int i = 0; i < 700; i++) {
                put(level, corner, random, plain, changed);
            }
            found += compare(helper, level, mob, corner, random);
            for (int i = 0; i < 40; i++) {
                put(level, corner, random, out, changed);
            }
            foundOut += compare(helper, level, mob, corner, random);
            for (BlockPos at : changed) {
                if (level.getBlockState(at).hasLargeCollisionShape()) {
                    level.setBlock(at, Blocks.STONE.defaultBlockState(), 2 | 16);
                }
            }
            found += compare(helper, level, mob, corner, random);
        } finally {
            PlainGround.on = was;
            mob.discard();
        }
        helper.assertTrue(found > 1000 && foundOut > 500, "hardly any block in the way (" + found + ", " + foundOut + "): nothing was compared");
        helper.succeed();
    }

    /** Who is near a box, with {@link NearSections} and without: the same animals in the same order, on both sides of nought. */
    @GameTest(template = "arena", timeoutTicks = 40)
    public static void nearSectionsFindTheSameAnimals(GameTestHelper helper) {
        RandomSource random = RandomSource.create(183);
        EntitySectionStorage<Mob> land = new EntitySectionStorage<>(Mob.class, at -> random.nextInt(8) == 0 ? Visibility.HIDDEN : Visibility.TICKING);
        for (int i = 0; i < 400; i++) {
            Mob mob = EntityType.CHICKEN.create(helper.getLevel());
            mob.setPos(random.nextInt(160) - 80, random.nextInt(120) - 60, random.nextInt(160) - 80);
            land.getOrCreateSection(SectionPos.asLong(mob.blockPosition())).add(mob);
        }
        int found = 0;
        boolean was = NearSections.on;
        try {
            for (int i = 0; i < 1000; i++) {
                AABB box = new AABB(new BlockPos(random.nextInt(160) - 80, random.nextInt(120) - 60, random.nextInt(160) - 80)).inflate(random.nextDouble() * 24);
                List<List<Integer>> ways = new ArrayList<>();
                for (boolean on : new boolean[] {false, true}) {
                    NearSections.on = on;
                    List<Integer> near = new ArrayList<>();
                    int most = i % 5 == 0 ? 3 : Integer.MAX_VALUE;                  // (some looks end at the first few)
                    land.getEntities(box, mob -> {
                        near.add(mob.getId());
                        return near.size() >= most ? AbortableIterationConsumer.Continuation.ABORT : AbortableIterationConsumer.Continuation.CONTINUE;
                    });
                    ways.add(near);
                }
                helper.assertTrue(ways.get(0).equals(ways.get(1)), "other animals near " + box + " than Minecraft finds: " + ways);
                found += ways.get(0).size();
            }
        } finally {
            NearSections.on = was;
        }
        helper.assertTrue(found > 1000, "hardly any animal near (" + found + "): nothing was compared");
        helper.succeed();
    }

    /** Who is near a box among big animals of many hit boxes, with {@link Outlines} and without, as they move about, one goes and one comes. */
    @GameTest(template = "arena", timeoutTicks = 60)
    public static void outlinesFindTheSameHitBoxes(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        RandomSource random = RandomSource.create(183);
        List<Mob> animals = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            BlockPos at = new BlockPos(6 + i * 7, 12, 6 + i * 7);
            animals.add(i % 2 == 0 ? helper.spawnWithNoFreeWill(SavannaEntities.LION.get(), at) : helper.spawnWithNoFreeWill(SavannaEntities.ROCK_PYTHON.get(), at));
        }
        int[] found = {0};
        helper.onEachTick(() -> {
            if (found[0] < 0) {
                return;
            }
            Mob moved = animals.get(random.nextInt(animals.size()));
            moved.setPos(helper.absoluteVec(new net.minecraft.world.phys.Vec3(5 + random.nextInt(40), 12, 5 + random.nextInt(40))));
            boolean was = Outlines.on;
            try {
                for (int i = 0; i < 200; i++) {
                    AABB box = new AABB(helper.absolutePos(new BlockPos(random.nextInt(50), 10 + random.nextInt(6), random.nextInt(50)))).inflate(random.nextDouble() * 3);
                    Outlines.on = false;
                    List<Entity> own = level.getEntities((Entity) null, box, e -> true);
                    List<Mob> ownMobs = level.getEntitiesOfClass(Mob.class, box);
                    Outlines.on = true;
                    helper.assertTrue(own.equals(level.getEntities((Entity) null, box, e -> true)) && ownMobs.equals(level.getEntitiesOfClass(Mob.class, box)),
                            "others near " + box + " than Minecraft finds: " + own);
                    found[0] += (int) own.stream().filter(e -> e instanceof PartEntity<?>).count();
                }
            } finally {
                Outlines.on = was;
            }
        });
        helper.runAfterDelay(15, () -> animals.remove(0).discard());
        helper.runAfterDelay(20, () -> animals.add(helper.spawnWithNoFreeWill(SavannaEntities.LION.get(), new BlockPos(20, 12, 30))));
        helper.runAfterDelay(35, () -> {
            helper.assertTrue(found[0] > 200, "hardly any hit box near (" + found[0] + "): nothing was compared");
            found[0] = -1;
            helper.succeed();
        });
    }

    private static void put(ServerLevel level, BlockPos corner, RandomSource random, BlockState[] kinds, List<BlockPos> changed) {
        BlockPos at = corner.offset(random.nextInt(12), random.nextInt(12), random.nextInt(12));
        level.setBlock(at, kinds[random.nextInt(kinds.length)], 2 | 16);
        changed.add(at);
    }

    private static int compare(GameTestHelper helper, ServerLevel level, Mob mob, BlockPos corner, RandomSource random) {
        int found = 0;
        for (int i = 0; i < 2000; i++) {
            double x = corner.getX() + random.nextDouble() * 12, y = corner.getY() + random.nextDouble() * 12, z = corner.getZ() + random.nextDouble() * 12;
            if (i % 3 == 0) {
                y = Math.floor(y);                              // standing on a block's top
            }
            double wide = 0.2 + random.nextDouble() * 2;
            AABB box = new AABB(x, i % 2 == 0 ? y - 1.0E-6 : y - 0.08, z, x + wide, y + random.nextDouble() * 2, z + wide);
            mob.setPos(x + wide / 2, y, z + wide / 2);
            PlainGround.on = false;
            List<String> longWay = way(level, mob, box);
            Optional<BlockPos> under = level.findSupportingBlock(mob, box);
            PlainGround.on = true;
            helper.assertTrue(longWay.equals(way(level, mob, box)) && under.equals(level.findSupportingBlock(mob, box)),
                    "other blocks in the way of " + box + " than Minecraft finds: " + way(level, mob, box) + " for " + longWay);
            boolean fluid = BlockPos.betweenClosedStream(box.deflate(0.001)).anyMatch(at -> !level.getFluidState(at).isEmpty());
            boolean dry = DryGround.dry(level, box);             // (asked on dry land too: what it remembers there must go when water comes)
            helper.assertTrue(!fluid || !dry, "called dry, with a fluid in it: " + box);
            found += longWay.size();
        }
        return found;
    }

    private static List<String> way(ServerLevel level, Mob mob, AABB box) {
        List<String> shapes = new ArrayList<>();
        for (VoxelShape shape : level.getBlockCollisions(mob, box)) {
            shapes.add(shape.bounds().toString());
        }
        return shapes;
    }
}

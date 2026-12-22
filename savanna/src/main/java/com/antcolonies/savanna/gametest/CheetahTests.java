package com.antcolonies.savanna.gametest;

import com.antcolonies.animal.Sex;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.CheetahEntity;
import com.antcolonies.savanna.animal.ImpalaEntity;
import com.antcolonies.savanna.animal.RemainsEntity;
import com.antcolonies.savanna.registry.SavannaEntities;
import com.antcolonies.savanna.registry.SavannaMobCategories;
import com.antcolonies.savanna.worldgen.Drylands;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The cheetah ({@code docs/plans/cheetah.md}): what nobody sees by looking. It spawns by itself, only on the gold grass plains;
 * its coat and its hunger outlive a save; a hungry one takes an impala through Neon's duet and eats from its carcass; one
 * that cannot catch its prey gives up when its sprint runs out; a small herd is left alone.
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class CheetahTests {
    private static final int GROUND = LeopardTortoiseTests.GROUND, FEET = LeopardTortoiseTests.FEET;

    /** Its own spawn group, held by the gold plains' spawn list alone, one at a time; the world's own checks pass it at the ground's top only. */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void cheetahsSpawnByThemselvesOnlyOnTheGoldPlains(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var type = SavannaEntities.CHEETAH.get();
        helper.assertTrue(type.getCategory() == SavannaMobCategories.cheetah(), "the cheetah is in group " + type.getCategory().getName() + ", not its own");
        helper.assertTrue(type.getCategory().getMaxInstancesPerChunk() == 1, "more than one cheetah a player");
        int[] plains = {0};
        level.registryAccess().registryOrThrow(Registries.BIOME).holders().forEach(b -> {
            var list = b.value().getMobSettings().getMobs(SavannaMobCategories.cheetah()).unwrap();
            if (b.is(Drylands.DRY_SAVANNA)) {
                plains[0]++;
                helper.assertTrue(list.size() == 1 && list.get(0).type == type && list.get(0).maxCount == 1, "the gold plains' list: " + list);
            } else {
                helper.assertTrue(list.isEmpty(), "a cheetah would spawn in " + b.key().location());
            }
        });
        helper.assertTrue(plains[0] == 1, "the gold plains biome was not found");
        LeopardTortoiseTests.field(helper, 0, 0, 12, 12);
        level.setBlock(helper.absolutePos(new BlockPos(8, GROUND, 8)), Blocks.WATER.defaultBlockState(), 2);
        for (int y = GROUND - 1; y <= FEET + 3; y++) {
            boolean passes = RiverLifeTests.worldWouldSpawn(level, type, helper.absolutePos(new BlockPos(4, y, 4)));
            helper.assertTrue(passes == (y == FEET), "at height " + y + " the world " + (passes ? "would" : "would not") + " spawn a cheetah");
            helper.assertFalse(RiverLifeTests.worldWouldSpawn(level, type, helper.absolutePos(new BlockPos(8, y, 8))), "the world would spawn a cheetah over water at height " + y);
        }
        helper.succeed();
    }

    /** A king cheetah that has eaten loads as one, still full; one the world sends comes with a day's hunger to wait, one from an egg hungry. */
    @GameTest(template = "arena", timeoutTicks = 40)
    public static void aCheetahKeepsItsCoatAndHungerOverASaveAndLoad(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        CheetahEntity c = SavannaEntities.CHEETAH.get().create(level);
        BlockPos at = helper.absolutePos(new BlockPos(4, FEET, 4));
        c.moveTo(at.getX(), at.getY(), at.getZ(), 0, 0);
        c.finalizeSpawn(level, level.getCurrentDifficultyAt(at), net.minecraft.world.entity.MobSpawnType.SPAWN_EGG, null);
        helper.assertTrue(c.hungry(), "one from an egg is not hungry");
        c.finalizeSpawn(level, level.getCurrentDifficultyAt(at), net.minecraft.world.entity.MobSpawnType.NATURAL, null);
        helper.assertFalse(c.hungry(), "one the world sent hunts at once");
        c.setCoat(CheetahEntity.COAT_KING);
        CompoundTag saved = new CompoundTag();
        c.saveWithoutId(saved);
        CheetahEntity loaded = SavannaEntities.CHEETAH.get().create(level);
        loaded.load(saved);
        helper.assertTrue(loaded.coat() == CheetahEntity.COAT_KING, "the king's coat was lost");
        helper.assertFalse(loaded.hungry(), "it loaded hungry");
        helper.succeed();
    }

    /**
     * The whole hunt on flat ground: a wild hungry cheetah finds a herd of seven (led: they stand, so none runs off the
     * test's field), takes one in a duet, and eats its meal from the carcass left lying; it is full then, and no other
     * impala is touched.
     */
    @GameTest(template = "arena", timeoutTicks = 3600, skyAccess = true, batch = "cheetahhunt")
    public static void aHungryCheetahTakesAnImpalaAndEatsIt(GameTestHelper helper) {
        com.antcolonies.gametest.TestClock.still(helper, 8.0);
        LeopardTortoiseTests.field(helper, 0, 0, 46, 46);
        java.util.List<ImpalaEntity> herd = herd(helper, 23, 23, 7);
        herd.forEach(i -> i.led = true);
        CheetahEntity c = helper.spawn(SavannaEntities.CHEETAH.get(), new BlockPos(41, FEET, 23));   // behind them: they face west
        c.wildAndHungryForTests();
        boolean[] duet = {false};
        helper.onEachTick(() -> duet[0] |= c.duet().on());
        helper.succeedWhen(() -> {
            long left = herd.stream().filter(net.minecraft.world.entity.Entity::isAlive).count();
            helper.assertTrue(left == 6, left + " of 7 impala left; " + c.about());
            var carcasses = helper.getLevel().getEntitiesOfClass(RemainsEntity.class, c.getBoundingBox().inflate(48.0), r -> r.kind() == RemainsEntity.Kind.IMPALA);
            helper.assertTrue(carcasses.size() == 1, carcasses.size() + " carcasses; " + c.about());
            helper.assertTrue(carcasses.get(0).bitesLeft() <= carcasses.get(0).fullBites() - 8 && c.mealForTests() == 0,
                    carcasses.get(0).bitesLeft() + " bites left on it; " + c.about());
            helper.assertTrue(duet[0], "it killed without a duet, on flat ground");
            helper.assertFalse(c.hungry(), "it is hungry again");
        });
    }

    /** Calm in a pool, it comes out onto dry ground (it bobbed there for good: R20-2). */
    @GameTest(template = "arena", timeoutTicks = 800, skyAccess = true, batch = "cheetahpool")
    public static void aCalmCheetahComesOutOfAPool(GameTestHelper helper) {
        com.antcolonies.gametest.TestClock.still(helper, 8.0);
        LeopardTortoiseTests.field(helper, 0, 0, 24, 14);
        for (int x = 5; x <= 11; x++) {
            for (int z = 4; z <= 10; z++) {
                helper.getLevel().setBlock(helper.absolutePos(new BlockPos(x, GROUND, z)), Blocks.WATER.defaultBlockState(), 2);
            }
        }
        CheetahEntity c = helper.spawn(SavannaEntities.CHEETAH.get(), new BlockPos(8, GROUND, 7));
        boolean[] wet = {false};
        helper.onEachTick(() -> wet[0] |= c.isInWater());
        helper.succeedWhen(() -> {
            helper.assertTrue(wet[0], "it was never in the water");
            helper.assertTrue(!c.isInWater() && c.onGround(), "it is in the pool still; " + c.about());
        });
    }

    /** Its prey beyond its reach (it stands walled in on a block out of the way), it does not run for ever: it gives up, and rests. */
    @GameTest(template = "arena", timeoutTicks = 3200, skyAccess = true, batch = "cheetahspent")
    public static void aCheetahThatCannotCatchItsPreyGivesUp(GameTestHelper helper) {
        com.antcolonies.gametest.TestClock.still(helper, 8.0);
        LeopardTortoiseTests.field(helper, 0, 0, 30, 14);
        for (int x = 21; x <= 27; x++) {
            for (int z = 4; z <= 10; z++) {
                if (x == 21 || x == 27 || z == 4 || z == 10) {
                    for (int y = FEET; y < FEET + 3; y++) {
                        helper.setBlock(new BlockPos(x, y, z), Blocks.OAK_FENCE);
                    }
                }
            }
        }
        ImpalaEntity prey = ImpalaTests.impala(helper, 24.5, 7.5, Sex.FEMALE, false, new BlockPos(24, FEET, 7));
        CheetahEntity c = helper.spawn(SavannaEntities.CHEETAH.get(), new BlockPos(6, FEET, 7));
        helper.succeedWhen(() -> {
            helper.assertTrue(prey.isAlive(), "it caught the walled in impala");
            helper.assertTrue(c.nextTryForTests() > helper.getLevel().getGameTime() + 400, "it has not given up: " + c.about());
        });
    }

    /** Hungry in its hunting hours beside a herd of five, a wild cheetah leaves it alone: small herds are spared. */
    @GameTest(template = "arena", timeoutTicks = 400, skyAccess = true, batch = "cheetahspares")
    public static void aSmallHerdIsLeftAlone(GameTestHelper helper) {
        com.antcolonies.gametest.TestClock.still(helper, 8.0);
        LeopardTortoiseTests.field(helper, 0, 0, 40, 20);
        java.util.List<ImpalaEntity> herd = herd(helper, 28, 10, 5);
        CheetahEntity c = helper.spawn(SavannaEntities.CHEETAH.get(), new BlockPos(5, FEET, 10));
        c.wildAndHungryForTests();
        helper.onEachTick(() -> helper.assertFalse(c.stalking() || c.chasing() || c.duet().on(), "it hunts a herd of five: " + c.about()));
        helper.runAtTickTime(300, () -> {
            helper.assertTrue(c.hungry(), "it is not hungry: the test proves nothing");
            helper.assertTrue(herd.stream().allMatch(ImpalaEntity::isAlive), "one of the five is dead");
            helper.succeed();
        });
    }

    /** A herd of grown impala round a spot: a ram and ewes. */
    private static java.util.List<ImpalaEntity> herd(GameTestHelper helper, int x, int z, int count) {
        java.util.List<ImpalaEntity> all = new java.util.ArrayList<>();
        BlockPos home = new BlockPos(x, FEET, z);
        for (int n = 0; n < count; n++) {
            double a = n * Math.PI * 2.0 / count;
            all.add(ImpalaTests.impala(helper, x + 0.5 + Math.cos(a) * 4.0, z + 0.5 + Math.sin(a) * 4.0, n == 0 ? Sex.MALE : Sex.FEMALE, false, home));
        }
        return all;
    }
}

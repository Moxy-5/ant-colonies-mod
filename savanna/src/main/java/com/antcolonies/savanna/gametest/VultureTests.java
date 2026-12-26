package com.antcolonies.savanna.gametest;

import com.antcolonies.gametest.TestClock;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.LionEntity;
import com.antcolonies.savanna.animal.RemainsEntity;
import com.antcolonies.savanna.animal.VultureEntity;
import com.antcolonies.savanna.registry.GroundBlocks;
import com.antcolonies.savanna.registry.SavannaEntities;
import com.antcolonies.savanna.registry.SavannaMobCategories;
import com.antcolonies.savanna.worldgen.Drylands;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The vulture ({@code docs/plans/vulture.md}): what nobody sees by looking. It spawns by itself, only on the deadwood flats;
 * its coat, its hunger and its flight outlive a save; a flock circles at its height without hitting the land or flying off;
 * a hungry one comes down to a carcass and eats; one at its meal leaves for a lion and for a player. Vultures see each
 * other and carcasses from far, so each test with a flock runs alone (its own batch), low and close over its arena.
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class VultureTests {
    private static final int GROUND = LeopardTortoiseTests.GROUND, FEET = LeopardTortoiseTests.FEET;
    /** One spawned by a test has this much in its stomach (just grown hungry); a bite is 0.16. */
    private static final float HUNGRY = 0.35F;

    /** Its own spawn group, held by the deadwood flats' list alone; the world's checks pass it on cracked pans and stone at the ground's top, never over water. */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void vulturesSpawnByThemselvesOnlyOnTheDeadwoodFlats(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var type = SavannaEntities.VULTURE.get();
        helper.assertTrue(type.getCategory() == SavannaMobCategories.vulture(), "the vulture is in group " + type.getCategory().getName() + ", not its own");
        int[] flats = {0};
        level.registryAccess().registryOrThrow(Registries.BIOME).holders().forEach(b -> {
            var list = b.value().getMobSettings().getMobs(SavannaMobCategories.vulture()).unwrap();
            if (b.is(Drylands.DEADWOOD_FLATS)) {
                flats[0]++;
                helper.assertTrue(list.size() == 1 && list.get(0).type == type && list.get(0).minCount == 2 && list.get(0).maxCount == 4, "the flats' list: " + list);
            } else {
                helper.assertTrue(list.isEmpty(), "a vulture would spawn in " + b.key().location());
            }
        });
        helper.assertTrue(flats[0] == 1, "the deadwood flats biome was not found");
        LeopardTortoiseTests.field(helper, 0, 0, 12, 12);
        level.setBlock(helper.absolutePos(new BlockPos(4, GROUND, 4)), GroundBlocks.HARDPAN_CRACKED.get().defaultBlockState(), 2);
        level.setBlock(helper.absolutePos(new BlockPos(4, GROUND, 8)), Blocks.STONE.defaultBlockState(), 2);
        level.setBlock(helper.absolutePos(new BlockPos(8, GROUND, 8)), Blocks.WATER.defaultBlockState(), 2);
        for (int y = GROUND - 1; y <= FEET + 3; y++) {
            for (int z : new int[] {4, 8}) {
                boolean passes = RiverLifeTests.worldWouldSpawn(level, type, helper.absolutePos(new BlockPos(4, y, z)));
                helper.assertTrue(passes == (y == FEET), "at height " + y + " the world " + (passes ? "would" : "would not") + " spawn a vulture");
            }
            helper.assertFalse(RiverLifeTests.worldWouldSpawn(level, type, helper.absolutePos(new BlockPos(8, y, 8))), "the world would spawn a vulture over water at height " + y);
        }
        helper.succeed();
    }

    /** Its coat and its hunger outlive a save; one saved in flight loads in flight, one saved on its feet on its feet. */
    @GameTest(template = "arena", timeoutTicks = 40)
    public static void aVultureKeepsItsCoatHungerAndFlightOverASaveAndLoad(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        VultureEntity v = SavannaEntities.VULTURE.get().create(level);
        v.setCoat(VultureEntity.COAT_GRIFFON);
        v.foodForTests(0.8F, 0);
        VultureEntity stood = savedAndLoaded(level, v);
        helper.assertTrue(stood.coat() == VultureEntity.COAT_GRIFFON, "its coat was lost: " + stood.coat());
        helper.assertTrue(Math.abs(stood.foodForTests() - 0.8F) < 0.01F, "its meal was lost: " + stood.about());
        helper.assertTrue("GROUND".equals(stood.phaseForTests()) && !stood.isNoGravity(), "saved on its feet it loads " + stood.about());
        v.inTheAirForTests(1000);
        VultureEntity flew = savedAndLoaded(level, v);
        helper.assertTrue("SOARING".equals(flew.phaseForTests()) && flew.isNoGravity(), "saved in flight it loads " + flew.about());
        helper.succeed();
    }

    /** Its hunger falls with the world's time, outlives a save (an old one that knew only its hour too), and its bites fill it. */
    @GameTest(template = "arena", timeoutTicks = 3600, skyAccess = true, batch = "vulturehunger")
    public static void itsHungerFallsAndItsBitesFillIt(GameTestHelper helper) {
        TestClock.still(helper, 10.0);
        tidy(helper);
        LeopardTortoiseTests.field(helper, 0, 0, 64, 64);
        ServerLevel level = helper.getLevel();
        VultureEntity v = SavannaEntities.VULTURE.get().create(level);
        v.foodForTests(1.0F, 12000);
        helper.assertTrue(Math.abs(v.foodForTests() - 0.25F) < 0.01F, "three quarters of its time on it has " + v.foodForTests());
        helper.assertTrue(Math.abs(savedAndLoaded(level, v).foodForTests() - 0.25F) < 0.01F, "its hunger was lost in a save");
        CompoundTag old = new CompoundTag();
        v.saveWithoutId(old);
        old.remove("Food");
        old.remove("FoodAt");
        old.putLong("HungryAt", level.getGameTime() + 8000);
        VultureEntity fed = SavannaEntities.VULTURE.get().create(level);
        fed.load(old);
        helper.assertTrue(Math.abs(fed.foodForTests() - 0.85F) < 0.01F, "an old one hungry in 8000 ticks has " + fed.foodForTests());
        old.putLong("HungryAt", 0);
        fed.load(old);
        helper.assertTrue(Math.abs(fed.foodForTests() - HUNGRY) < 0.01F, "an old hungry one has " + fed.foodForTests());
        carcass(helper, 32, 32);
        VultureEntity eats = helper.spawn(SavannaEntities.VULTURE.get(), new BlockPos(35, FEET, 32));
        low(eats);
        helper.succeedWhen(() -> helper.assertTrue(eats.foodForTests() > 0.9F, "its bites have not filled it: " + eats.about()));
    }

    private static VultureEntity savedAndLoaded(ServerLevel level, VultureEntity one) {
        CompoundTag saved = new CompoundTag();
        one.saveWithoutId(saved);
        VultureEntity loaded = SavannaEntities.VULTURE.get().create(level);
        loaded.load(saved);
        return loaded;
    }

    /**
     * Three in the air at noon with nothing to eat, over a field with a tree-high pillar in it: for 600 ticks each stays at
     * its height, near the others and the field, and never in a block.
     */
    @GameTest(template = "arena", timeoutTicks = 1000, skyAccess = true, batch = "vulturekettle")
    public static void aFlockCirclesTogetherAtItsHeight(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        tidy(helper);
        LeopardTortoiseTests.field(helper, 0, 0, 64, 64);
        for (int y = FEET; y < FEET + 7; y++) {
            helper.setBlock(new BlockPos(40, y, 32), Blocks.OAK_LOG);
        }
        VultureEntity[] all = {flying(helper, 30, 8, 30), flying(helper, 34, 10, 36), flying(helper, 28, 12, 34)};
        double ground = helper.absolutePos(new BlockPos(0, FEET, 0)).getY();
        helper.onEachTick(() -> {
            if (helper.getTick() >= 900) {
                return;                                      // (passed at this tick: Minecraft may have cleared them away already)
            }
            for (VultureEntity v : all) {
                helper.assertTrue(v.isAlive() && v.level().noBlockCollision(v, v.getBoundingBox().deflate(0.05)), "in a block, or dead: " + v.about());
                if (helper.getTick() < 300) {
                    continue;                                // (climbing to its height first)
                }
                double up = v.getY() - ground;
                helper.assertTrue("SOARING".equals(v.phaseForTests()) && up > 6.0 && up < 24.0, up + " over the ground: " + v.about());
                Vec3 at = helper.relativeVec(v.position());
                helper.assertTrue(at.x > 0 && at.x < 65 && at.z > 0 && at.z < 65, "it flew off the field: " + v.about());
                helper.assertTrue(v.distanceTo(all[0]) < 45.0, "away from its flock: " + v.about());
            }
        });
        helper.runAtTickTime(900, helper::succeed);
    }

    /** Two hungry ones in the air over a carcass: they come down of themselves, walk up to it, and eat from it. */
    @GameTest(template = "arena", timeoutTicks = 3600, skyAccess = true, batch = "vulturefeed")
    public static void hungryVulturesComeDownToACarcassAndEat(GameTestHelper helper) {
        TestClock.still(helper, 10.0);
        tidy(helper);
        LeopardTortoiseTests.field(helper, 0, 0, 64, 64);
        RemainsEntity carcass = carcass(helper, 32, 32);
        VultureEntity a = flying(helper, 20, 12, 32), b = flying(helper, 44, 12, 32);
        helper.succeedWhen(() -> {
            helper.assertTrue(carcass.isAlive(), "the carcass is gone");
            helper.assertTrue(a.foodForTests() > HUNGRY + 0.1F, "the first has not eaten: " + a.about());
            helper.assertTrue(b.foodForTests() > HUNGRY + 0.1F, "the second has not eaten: " + b.about());
        });
    }

    /** At its meal, a lion standing up beside the carcass sends it off and up. */
    @GameTest(template = "arena", timeoutTicks = 1600, skyAccess = true, batch = "vulturelion")
    public static void aFeedingVultureLeavesForALion(GameTestHelper helper) {
        leavesItsMealFor(helper, () -> {
            LionEntity lion = helper.spawn(SavannaEntities.LION.get(), new BlockPos(37, FEET, 32));
            lion.setNoAi(true);
            return () -> {
            };
        });
    }

    /** At its meal, a player coming up to it sends it off and up. */
    @GameTest(template = "arena", timeoutTicks = 1600, skyAccess = true, batch = "vultureplayer")
    public static void aFeedingVultureLeavesForAPlayer(GameTestHelper helper) {
        leavesItsMealFor(helper, () -> {
            ServerPlayer p = MatabeleDefenceTests.survivalPlayer(helper);
            Vec3 at = helper.absoluteVec(new Vec3(37.5, FEET, 32.5));
            p.moveTo(at.x, at.y, at.z, 90.0F, 0.0F);
            return () -> helper.getLevel().getServer().getPlayerList().remove(p);
        });
    }

    /** One stands by a carcass and eats; {@code comes} puts someone 5 blocks from it (and gives what takes them away again). */
    private static void leavesItsMealFor(GameTestHelper helper, java.util.function.Supplier<Runnable> comes) {
        TestClock.still(helper, 10.0);
        tidy(helper);
        LeopardTortoiseTests.field(helper, 0, 0, 64, 64);
        carcass(helper, 32, 32);
        VultureEntity v = helper.spawn(SavannaEntities.VULTURE.get(), new BlockPos(35, FEET, 32));
        low(v);
        Runnable[] gone = {null};
        long[] since = {0};
        boolean[] sentAway = {false};
        helper.onEachTick(() -> {
            if (gone[0] == null && v.foodForTests() > HUNGRY + 0.1F) {
                gone[0] = comes.get();
                since[0] = helper.getTick();
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(gone[0] != null, "it has not eaten: " + v.about());
            boolean up = v.isNoGravity() && v.getY() > helper.absolutePos(new BlockPos(0, FEET, 0)).getY() + 3.0;
            if (!sentAway[0] && (up || helper.getTick() > since[0] + 200)) {
                sentAway[0] = true;
                gone[0].run();
            }
            helper.assertTrue(up, "it has not left: " + v.about());
            helper.assertTrue(helper.getTick() <= since[0] + 200, "it left only after " + (helper.getTick() - since[0]) + " ticks");
        });
    }

    /** Takes away the vultures and carcasses other tests left near: a flock would join them, or circle over them. */
    private static void tidy(GameTestHelper helper) {
        AABB near = new AABB(helper.absolutePos(new BlockPos(32, FEET, 32))).inflate(200.0, 100.0, 200.0);
        helper.getLevel().getEntitiesOfClass(Entity.class, near, e -> e instanceof VultureEntity || e instanceof RemainsEntity).forEach(Entity::discard);
    }

    private static RemainsEntity carcass(GameTestHelper helper, int x, int z) {
        Vec3 at = helper.absoluteVec(new Vec3(x + 0.5, FEET, z + 0.5));
        return RemainsEntity.leave(helper.getLevel(), RemainsEntity.Kind.IMPALA, at, 0.0F, 1.0F, 0);
    }

    /** One in the air at x, y, z (relative), kept low over the middle of its field, and up for the whole test. */
    private static VultureEntity flying(GameTestHelper helper, int x, int y, int z) {
        VultureEntity v = helper.spawn(SavannaEntities.VULTURE.get(), new BlockPos(x, y, z));
        low(v);
        v.setHomeForTests(helper.absolutePos(new BlockPos(32, FEET, 32)));
        v.inTheAirForTests(100000);
        return v;
    }

    private static void low(VultureEntity v) {
        v.setPersistenceRequired();                          // (a player another test left in the world must not despawn it)
        v.range = 4.0;
        v.soarHeight = 10.0;
    }
}

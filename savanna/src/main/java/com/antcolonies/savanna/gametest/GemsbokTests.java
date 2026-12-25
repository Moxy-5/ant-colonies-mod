package com.antcolonies.savanna.gametest;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.GemsbokEntity;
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
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The gemsbok: what nobody sees by looking. It spawns by itself, and only on the deadwood flats; it keeps what it is
 * (bull, cow or calf, carrying) over a save and load; a herd keeps together; a cow beside a bull has a calf that grows
 * up, and stays if she is a player's; now and then the flats take one of a big wild herd, and its body stays. Its clips, its day and its flight and fight are checked by eye in the game.
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class GemsbokTests {
    private static final int GROUND = LeopardTortoiseTests.GROUND, FEET = LeopardTortoiseTests.FEET;

    /**
     * Its own spawn group, held by the deadwood flats' spawn list and no other land's; the world's own checks pass it on
     * solid dry ground at the ground's top and nowhere else in the column, never over water.
     */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void gemsbokSpawnByThemselvesOnlyOnTheDeadwoodFlats(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var type = SavannaEntities.GEMSBOK.get();
        helper.assertTrue(type.getCategory() == SavannaMobCategories.gemsbok(), "the gemsbok is in group " + type.getCategory().getName() + ", not its own");
        int[] flats = {0};
        level.registryAccess().registryOrThrow(Registries.BIOME).holders().forEach(b -> {
            var list = b.value().getMobSettings().getMobs(SavannaMobCategories.gemsbok()).unwrap();
            helper.assertTrue(list.stream().allMatch(d -> d.type == type), b.key().location() + " spawns another kind in the gemsboks' group");
            if (b.is(Drylands.DEADWOOD_FLATS)) {
                flats[0]++;
                helper.assertTrue(!list.isEmpty(), "the deadwood flats have no gemsbok in their spawn list");
            } else {
                helper.assertTrue(list.isEmpty(), "a gemsbok would spawn in " + b.key().location() + ", not only on the deadwood flats");
            }
        });
        helper.assertTrue(flats[0] == 1, "the deadwood flats biome was not found");

        LeopardTortoiseTests.field(helper, 0, 0, 12, 12);
        level.setBlock(helper.absolutePos(new BlockPos(4, GROUND, 4)), GroundBlocks.HARDPAN_CRACKED.get().defaultBlockState(), 2);
        level.setBlock(helper.absolutePos(new BlockPos(8, GROUND, 8)), Blocks.WATER.defaultBlockState(), 2);
        for (int y = GROUND - 1; y <= FEET + 3; y++) {
            boolean passes = RiverLifeTests.worldWouldSpawn(level, type, helper.absolutePos(new BlockPos(4, y, 4)));
            helper.assertTrue(passes == (y == FEET), "on the cracked pan at height " + y + " the world " + (passes ? "would" : "would not") + " spawn a gemsbok");
            helper.assertFalse(RiverLifeTests.worldWouldSpawn(level, type, helper.absolutePos(new BlockPos(8, y, 8))), "the world would spawn a gemsbok over water at height " + y);
        }
        helper.succeed();
    }

    /** A calf saved and loaded is still a calf, with a calf's health and size; a carrying cow still carries. */
    @GameTest(template = "arena", timeoutTicks = 40)
    public static void aGemsbokStaysWhatItIsOverASaveAndLoad(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GemsbokEntity calf = SavannaEntities.GEMSBOK.get().create(level);
        calf.become(GemsbokEntity.Look.CALF);
        GemsbokEntity loaded = savedAndLoaded(level, calf);
        helper.assertTrue(loaded.look() == GemsbokEntity.Look.CALF, "a saved calf loaded as a " + loaded.look());
        helper.assertTrue(loaded.getMaxHealth() == (float) GemsbokEntity.Look.CALF.maxHealth, "the loaded calf has " + loaded.getMaxHealth() + " health");
        helper.assertTrue(loaded.getBbHeight() < 1.5F, "the loaded calf is " + loaded.getBbHeight() + " blocks tall, a grown one's box");
        GemsbokEntity cow = SavannaEntities.GEMSBOK.get().create(level);
        cow.become(GemsbokEntity.Look.COW);
        cow.setCarrying(777);
        GemsbokEntity cowLoaded = savedAndLoaded(level, cow);
        helper.assertTrue(cowLoaded.look() == GemsbokEntity.Look.COW, "a saved cow loaded as a " + cowLoaded.look());
        helper.assertTrue(cowLoaded.carryingLeft() == 777, "a carrying cow loaded carrying " + cowLoaded.carryingLeft());
        helper.succeed();
    }

    private static GemsbokEntity savedAndLoaded(ServerLevel level, GemsbokEntity one) {
        CompoundTag saved = new CompoundTag();
        one.saveWithoutId(saved);
        GemsbokEntity loaded = SavannaEntities.GEMSBOK.get().create(level);
        loaded.load(saved);
        return loaded;
    }

    /**
     * Births, which nobody waits days to see: a cow beside a bull comes to carry and a cow alone does not; due, she waits
     * for the midday rest and drops one calf there; the calf lies hidden, then grows up into a bull or a cow.
     */
    @GameTest(template = "arena", timeoutTicks = 900, skyAccess = true)
    public static void aCowBesideABullCarriesAndDropsACalfAtMidday(GameTestHelper helper) {
        LeopardTortoiseTests.field(helper, 0, 0, 30, 14);
        com.antcolonies.gametest.TestClock clock = com.antcolonies.gametest.TestClock.still(helper, 9.0);
        GemsbokEntity bull = helper.spawn(SavannaEntities.GEMSBOK.get(), new BlockPos(6, FEET, 7));
        GemsbokEntity cow = helper.spawn(SavannaEntities.GEMSBOK.get(), new BlockPos(9, FEET, 7));
        bull.become(GemsbokEntity.Look.BULL);
        cow.become(GemsbokEntity.Look.COW);
        bull.setNoAi(true);                                  // he stands; she lives her day beside him (a calf is born on the ground)
        GemsbokEntity[] calf = {null};
        helper.runAtTickTime(230, () -> {
            helper.assertTrue(cow.carryingLeft() > 0, "the cow beside her bull did not come to carry");
            helper.assertTrue(bull.carryingLeft() < 0, "the bull carries");
            cow.setCarrying(1);                              // due now, at 9:00
        });
        helper.runAtTickTime(300, () -> {
            helper.assertTrue(cow.carryingLeft() == 0, "a due cow should wait for midday, carrying " + cow.carryingLeft());
            helper.assertTrue(near(helper, cow).size() == 2, "a calf was born at 9:00");
            clock.skipTo(12.0);
        });
        helper.runAtTickTime(380, () -> {
            java.util.List<GemsbokEntity> all = near(helper, cow);
            helper.assertTrue(all.size() == 3, (all.size() - 2) + " calves born at midday, 1 wanted");
            calf[0] = all.stream().filter(g -> g != bull && g != cow).findFirst().orElseThrow();
            helper.assertTrue(cow.carryingLeft() < 0, "she still carries after the birth");
            helper.assertTrue(calf[0].isCalf() && calf[0].hiddenLeft() > 0, "the newborn is no hidden calf");
            helper.assertTrue(calf[0].isResting(), "the hidden newborn does not lie down");
            calf[0].life().setAge(calf[0].life().numbers().grownAge() - 2);
        });
        helper.runAtTickTime(400, () -> {
            helper.assertTrue(calf[0].grown() && !calf[0].isCalf(), "the calf did not grow up");
            helper.assertTrue(calf[0].getMaxHealth() == (float) calf[0].look().maxHealth, "the grown calf kept a calf's health");
            helper.assertTrue(calf[0].getBbHeight() > 1.7F, "the grown calf is only " + calf[0].getBbHeight() + " blocks tall");
            helper.succeed();
        });
    }

    /** Its idle moments, asked for by their tags on a grazing morning, play right through and let go of it; the nudge frees both. */
    @GameTest(template = "arena", timeoutTicks = 3000, skyAccess = true, batch = "gemsbokmoments")
    public static void aGemsboksIdleMomentsPlayToTheirEnd(GameTestHelper helper) {
        com.antcolonies.gametest.TestClock.still(helper, 8.0);
        LeopardTortoiseTests.field(helper, 0, 0, 40, 20);
        java.util.Map<String, GemsbokEntity> left = new java.util.TreeMap<>();
        java.util.Map<String, Integer> played = new java.util.HashMap<>();
        String[] names = {"flies", "shake", "scratch_horn", "nudge", "calf_play"};
        for (int i = 0; i < names.length; i++) {
            GemsbokEntity g = helper.spawn(SavannaEntities.GEMSBOK.get(), new BlockPos(8 + 5 * i, FEET, i % 2 == 0 ? 8 : 13));
            g.become(i == 4 ? GemsbokEntity.Look.CALF : i == 0 ? GemsbokEntity.Look.BULL : GemsbokEntity.Look.COW);
            g.addTag("idle." + names[i]);
            left.put(names[i], g);
        }
        helper.onEachTick(() -> left.entrySet().removeIf(e -> {
            GemsbokEntity g = e.getValue();
            int ticks = played.merge(e.getKey(), g.momentClip().equals("animation.gemsbok." + e.getKey()) ? 1 : 0, Integer::sum);
            if (g.inMomentForTests() || g.duet().on()) {
                return false;
            }
            if (ticks < g.momentTicks(e.getKey())) {
                played.put(e.getKey(), 0);                   // (broken off: it tries again)
                return false;
            }
            g.removeTag("idle." + e.getKey());
            return true;
        }));
        helper.succeedWhen(() -> helper.assertTrue(left.isEmpty(), "never played out: " + left.entrySet().stream()
                .map(e -> e.getKey() + " (doing " + e.getValue().doing() + ", " + e.getValue().momentClip() + ")").toList()));
    }

    /** The calf of a cow a player keeps is kept as she is, so it is still there when the player comes back; a wild one's is not. */
    @GameTest(template = "arena", timeoutTicks = 40)
    public static void aKeptCowsCalfIsKeptToo(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GemsbokEntity wild = stood(helper, 4, GemsbokEntity.Look.COW, false), kept = stood(helper, 9, GemsbokEntity.Look.COW, true);
        GemsbokEntity wildCalf = wild.giveBirth(level), keptCalf = kept.giveBirth(level);
        boolean wildMarked = wildCalf.isPersistenceRequired();
        wildCalf.discard();
        helper.assertTrue(!wildMarked, "a wild cow's calf is marked never to be removed");
        helper.assertTrue(keptCalf.removeWhenFarAway(200.0 * 200.0), "a calf is never removed far away: this test shows nothing");
        helper.assertTrue(keptCalf.isPersistenceRequired() && savedAndLoaded(level, keptCalf).isPersistenceRequired(),
                "a kept cow's calf is removed when the player goes far away");
        helper.succeed();
    }

    /**
     * The flats' toll, which comes over days and away from the player: on the deadwood flats a kept herd of four loses none
     * in ten mornings, nor does a wild herd of three in six; with a fourth, one that is not the leader dies on some morning
     * and its body lies there, and is a gemsbok's still after a save and load.
     */
    @GameTest(template = "arena", timeoutTicks = 4000, skyAccess = true, batch = "gemsboktoll")
    public static void theFlatsTakeOneOfABigHerdAndItsBodyStays(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        LeopardTortoiseTests.field(helper, 0, 0, 20, 20);
        net.minecraft.server.commands.FillBiomeCommand.fill(level, helper.absolutePos(new BlockPos(-4, FEET - 2, -4)), helper.absolutePos(new BlockPos(24, FEET + 6, 24)),
                level.registryAccess().registryOrThrow(Registries.BIOME).getHolderOrThrow(Drylands.DEADWOOD_FLATS));
        com.antcolonies.gametest.TestClock clock = com.antcolonies.gametest.TestClock.still(helper, 9.5);
        java.util.List<GemsbokEntity> herd = new java.util.ArrayList<>();
        for (int i = 0; i < 4; i++) {
            herd.add(stood(helper, 6 + 3 * i, i == 0 ? GemsbokEntity.Look.BULL : GemsbokEntity.Look.COW, true));
        }
        for (int morning = 1; morning <= 32; morning++) {
            int m = morning;
            helper.runAtTickTime(m * 120L, () -> {
                java.util.List<com.antcolonies.savanna.animal.RemainsEntity> bodies = level.getEntitiesOfClass(com.antcolonies.savanna.animal.RemainsEntity.class,
                        herd.get(0).getBoundingBox().inflate(24.0), r -> r.kind() == com.antcolonies.savanna.animal.RemainsEntity.Kind.GEMSBOK);
                if (m <= 16) {
                    helper.assertTrue(herd.stream().allMatch(GemsbokEntity::isAlive) && bodies.isEmpty(),
                            m <= 10 ? "a herd the player keeps lost one" : "a herd of three lost one");
                    if (m == 10) {                           // the player's four go, three wild ones come
                        herd.forEach(GemsbokEntity::discard);
                        herd.clear();
                        for (int i = 0; i < 3; i++) {
                            herd.add(stood(helper, 6 + 3 * i, i == 0 ? GemsbokEntity.Look.BULL : GemsbokEntity.Look.COW, false));
                        }
                    } else if (m == 16) {
                        herd.add(stood(helper, 15, GemsbokEntity.Look.COW, false));
                    }
                } else if (!bodies.isEmpty()) {
                    helper.assertTrue(herd.get(0).isAlive(), "it took the leader");
                    helper.assertTrue(herd.stream().filter(GemsbokEntity::isAlive).count() == 3 && bodies.size() == 1, bodies.size() + " bodies");
                    CompoundTag saved = new CompoundTag();
                    bodies.get(0).saveWithoutId(saved);
                    var loaded = SavannaEntities.REMAINS.get().create(level);
                    loaded.load(saved);
                    helper.assertTrue(loaded.carcass() && loaded.look() == GemsbokEntity.Look.COW.ordinal() && loaded.bitesLeft() > 20,
                            "the body loaded as " + loaded.kind() + ", look " + loaded.look() + ", " + loaded.bitesLeft() + " bites");
                    helper.succeed();
                    return;
                }
                clock.skipTo(9.0).skipTo(9.5);               // the next morning
            });
        }
    }

    /**
     * A grown one that only stands: kept (Minecraft's test kit marks every mob it spawns as never to be removed, the mark a
     * player's animal has), or wild, without that mark (and not removed here for a stand-in player far off in another test).
     */
    private static GemsbokEntity stood(GameTestHelper helper, int x, GemsbokEntity.Look look, boolean kept) {
        BlockPos at = new BlockPos(x, FEET, 10);
        GemsbokEntity g;
        if (kept) {
            g = helper.spawn(SavannaEntities.GEMSBOK.get(), at);
        } else {
            g = new GemsbokEntity(SavannaEntities.GEMSBOK.get(), helper.getLevel()) {
                @Override
                public boolean removeWhenFarAway(double distanceToClosestPlayer) {
                    return false;
                }
            };
            g.moveTo(helper.absoluteVec(net.minecraft.world.phys.Vec3.atBottomCenterOf(at)));
            helper.getLevel().addFreshEntity(g);
        }
        g.become(look);
        g.setNoAi(true);
        return g;
    }

    private static java.util.List<GemsbokEntity> near(GameTestHelper helper, GemsbokEntity one) {
        return helper.getLevel().getEntitiesOfClass(GemsbokEntity.class, one.getBoundingBox().inflate(12.0), GemsbokEntity::isAlive);
    }

    /** A lone gemsbok that finds itself calm in a pool walks out of it, and does not stand there for good. (Its own batch: it would follow a bull of the next arena.) */
    @GameTest(template = "arena", timeoutTicks = 600, skyAccess = true, batch = "gemsbokpool")
    public static void aCalmGemsbokWalksOutOfAPool(GameTestHelper helper) {
        LeopardTortoiseTests.field(helper, 0, 0, 24, 14);
        ServerLevel level = helper.getLevel();
        com.antcolonies.gametest.TestClock.still(helper, 9.0);
        for (int x = 5; x <= 11; x++) {
            for (int z = 4; z <= 10; z++) {
                level.setBlock(helper.absolutePos(new BlockPos(x, GROUND, z)), Blocks.WATER.defaultBlockState(), 2);
            }
        }
        GemsbokEntity bull = helper.spawn(SavannaEntities.GEMSBOK.get(), new BlockPos(8, GROUND, 7));
        bull.become(GemsbokEntity.Look.BULL);
        boolean[] wet = {false};
        helper.onEachTick(() -> wet[0] |= bull.isInWater());
        helper.succeedWhen(() -> {
            helper.assertTrue(wet[0], "it was never in the water");
            helper.assertTrue(!bull.isInWater() && bull.onGround(), "it stands in the pool still");
        });
    }

    /** A cow and a calf left 20 blocks from their bull walk back to him: the herd keeps together. */
    @GameTest(template = "arena", timeoutTicks = 800, skyAccess = true)
    public static void aStrayedCowAndCalfWalkBackToTheirBull(GameTestHelper helper) {
        LeopardTortoiseTests.field(helper, 0, 0, 30, 14);
        GemsbokEntity bull = helper.spawn(SavannaEntities.GEMSBOK.get(), new BlockPos(4, FEET, 7));
        GemsbokEntity cow = helper.spawn(SavannaEntities.GEMSBOK.get(), new BlockPos(24, FEET, 5));
        GemsbokEntity calf = helper.spawn(SavannaEntities.GEMSBOK.get(), new BlockPos(24, FEET, 9));
        bull.become(GemsbokEntity.Look.BULL);
        cow.become(GemsbokEntity.Look.COW);
        calf.become(GemsbokEntity.Look.CALF);
        bull.setNoAi(true); // he stands, so the test measures only the others coming to him
        helper.succeedWhen(() -> {
            helper.assertTrue(cow.leader() == bull && calf.leader() == bull, "the bull does not lead the cow and the calf");
            helper.assertTrue(cow.distanceTo(bull) < 9.0, "the cow is still " + cow.distanceTo(bull) + " blocks from the bull");
            helper.assertTrue(calf.distanceTo(bull) < 9.0, "the calf is still " + calf.distanceTo(bull) + " blocks from the bull");
        });
    }

    /** A calf in a pool whose edge stands a block above the water climbs out, though its bull stands far off (it bobbed there for good). */
    @GameTest(template = "arena", timeoutTicks = 400, skyAccess = true)
    public static void aCalfClimbsOutOfAWalledPool(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        com.antcolonies.gametest.TestClock.still(helper, 9.0);
        LeopardTortoiseTests.field(helper, 0, 0, 30, 14);
        for (int x = 0; x <= 30; x++) {
            for (int z = 0; z <= 14; z++) {
                boolean pool = x >= 5 && x <= 11 && z >= 4 && z <= 10;
                level.setBlock(helper.absolutePos(new BlockPos(x, GROUND, z)), (pool ? Blocks.WATER : Blocks.GRASS_BLOCK).defaultBlockState(), 2);
                level.setBlock(helper.absolutePos(new BlockPos(x, FEET, z)), (pool ? Blocks.AIR : Blocks.GRASS_BLOCK).defaultBlockState(), 2);
            }
        }
        GemsbokEntity calf = helper.spawn(SavannaEntities.GEMSBOK.get(), new BlockPos(8, GROUND, 7));
        calf.become(GemsbokEntity.Look.CALF);
        GemsbokEntity bull = helper.spawn(SavannaEntities.GEMSBOK.get(), new BlockPos(26, FEET + 1, 7));
        bull.become(GemsbokEntity.Look.BULL);
        bull.setNoAi(true);
        boolean[] wet = {false};
        helper.onEachTick(() -> wet[0] |= calf.isInWater());
        helper.succeedWhen(() -> {
            helper.assertTrue(wet[0], "it was never in the water");
            helper.assertTrue(!calf.isInWater() && calf.onGround(), "it is in the pool still");
        });
    }
}

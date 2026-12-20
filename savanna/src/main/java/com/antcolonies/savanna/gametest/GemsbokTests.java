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
 * The gemsbok: the two things nobody sees by looking. It spawns by itself, and only on the deadwood flats; it keeps
 * what it is (bull, cow or calf) over a save and load. Its clips and behaviour are checked by eye in the game.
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

    /** A calf saved and loaded is still a calf, with a calf's health and size. */
    @GameTest(template = "arena", timeoutTicks = 40)
    public static void aGemsbokStaysWhatItIsOverASaveAndLoad(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GemsbokEntity calf = SavannaEntities.GEMSBOK.get().create(level);
        calf.setLook(GemsbokEntity.Look.CALF);
        CompoundTag saved = new CompoundTag();
        calf.saveWithoutId(saved);
        GemsbokEntity loaded = SavannaEntities.GEMSBOK.get().create(level);
        loaded.load(saved);
        helper.assertTrue(loaded.look() == GemsbokEntity.Look.CALF, "a saved calf loaded as a " + loaded.look());
        helper.assertTrue(loaded.getMaxHealth() == (float) GemsbokEntity.Look.CALF.maxHealth, "the loaded calf has " + loaded.getMaxHealth() + " health");
        helper.assertTrue(loaded.getBbHeight() < 1.5F, "the loaded calf is " + loaded.getBbHeight() + " blocks tall, a grown one's box");
        helper.succeed();
    }

    /** A cow and a calf left 20 blocks from their bull walk back to him: the herd keeps together. */
    @GameTest(template = "arena", timeoutTicks = 800, skyAccess = true)
    public static void aStrayedCowAndCalfWalkBackToTheirBull(GameTestHelper helper) {
        LeopardTortoiseTests.field(helper, 0, 0, 30, 14);
        GemsbokEntity bull = helper.spawn(SavannaEntities.GEMSBOK.get(), new BlockPos(4, FEET, 7));
        GemsbokEntity cow = helper.spawn(SavannaEntities.GEMSBOK.get(), new BlockPos(24, FEET, 5));
        GemsbokEntity calf = helper.spawn(SavannaEntities.GEMSBOK.get(), new BlockPos(24, FEET, 9));
        bull.setLook(GemsbokEntity.Look.BULL);
        cow.setLook(GemsbokEntity.Look.COW);
        calf.setLook(GemsbokEntity.Look.CALF);
        bull.setNoAi(true); // he stands, so the test measures only the others coming to him
        helper.succeedWhen(() -> {
            helper.assertTrue(cow.leader() == bull && calf.leader() == bull, "the bull does not lead the cow and the calf");
            helper.assertTrue(cow.distanceTo(bull) < 9.0, "the cow is still " + cow.distanceTo(bull) + " blocks from the bull");
            helper.assertTrue(calf.distanceTo(bull) < 9.0, "the calf is still " + calf.distanceTo(bull) + " blocks from the bull");
        });
    }
}

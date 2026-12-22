package com.antcolonies.savanna.gametest;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.antcolonies.gametest.TestClock;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.LandShares;
import com.antcolonies.savanna.registry.SavannaEntities;
import com.antcolonies.savanna.worldgen.ImpalaHerds;
import com.antcolonies.savanna.worldgen.MudSites;
import com.antcolonies.savanna.worldgen.SavannaLands;
import com.antcolonies.savanna.worldgen.SavannaLands.Land;
import com.antcolonies.savanna.worldgen.SpiderBurrowFeature;
import com.antcolonies.savanna.worldgen.WarthogFamilyFeature;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Which animal lives in which savanna land ({@code animal/LandShares}, {@code docs/plans/animal-lands.md}). */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class LandSharesTests {
    private static final int GROUND = LeopardTortoiseTests.GROUND, FEET = LeopardTortoiseTests.FEET;

    /** The kinds the world's spawner sends. */
    private static List<EntityType<? extends Mob>> sent() {
        return List.of(SavannaEntities.SCRUB_HARE.get(), SavannaEntities.ROCK_PYTHON.get(), SavannaEntities.LEOPARD_TORTOISE.get(),
                SavannaEntities.HONEY_BADGER.get(), SavannaEntities.CHEETAH.get(), SavannaEntities.GEMSBOK.get(), SavannaEntities.SPOTTED_HYENA.get(),
                SavannaEntities.VULTURE.get(), SavannaEntities.ARMORED_GROUND_CRICKET.get(), SavannaEntities.PICASSO_SHIELD_BUG.get(),
                SavannaEntities.SUN_BEETLE.get(), SavannaEntities.SAVANNA_LOCUST.get(), SavannaEntities.RHINOCEROS_BEETLE.get(),
                SavannaEntities.DEATHS_HEAD_HAWK_MOTH.get());
    }

    /**
     * The table is what the world goes by: every biome's spawn list holds just the kinds its land has a share of, and the laid
     * animals' lands are the table's. And the table feeds its hunters: no cheetah and no hyena in a land without impala, no
     * lion without buffalo, no eagle without hares.
     */
    @GameTest(template = "arena", timeoutTicks = 100)
    public static void everyLandHasItsOwnCastAndEveryHunterItsPrey(GameTestHelper helper) {
        var grassyTag = TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "grassy_lands"));
        Set<Land> found = new HashSet<>();
        helper.getLevel().registryAccess().registryOrThrow(Registries.BIOME).holders().forEach(b -> {
            Land land = SavannaLands.of(b);
            found.add(land);
            for (var kind : sent()) {
                boolean listed = b.value().getMobSettings().getMobs(kind.getCategory()).unwrap().stream().anyMatch(d -> d.type == kind);
                helper.assertTrue(listed == LandShares.share(kind, land) > 0, b.key().location() + (listed ? " lists " : " does not list ") + kind.toShortString());
            }
            helper.assertTrue(WarthogFamilyFeature.land(b) == LandShares.share(SavannaEntities.WARTHOG.get(), land) > 0
                    && ImpalaHerds.land(b) == LandShares.share(SavannaEntities.IMPALA.get(), land) > 0
                    && SpiderBurrowFeature.land(b) == LandShares.share(SavannaEntities.KING_BABOON_SPIDER.get(), land) > 0,
                    b.key().location() + ": the laid animals do not go by the table");
            helper.assertTrue(b.is(grassyTag) == (MudSites.grassLand(b) || land == Land.FLOODPLAIN), b.key().location() + ": the tag grassy_lands is wrong");
        });
        helper.assertTrue(found.size() == Land.values().length, "lands with a biome: " + found);
        for (Land land : Land.values()) {
            eats(helper, land, SavannaEntities.CHEETAH.get(), SavannaEntities.IMPALA.get());
            eats(helper, land, SavannaEntities.SPOTTED_HYENA.get(), SavannaEntities.IMPALA.get());
            eats(helper, land, SavannaEntities.LION.get(), SavannaEntities.BUFFALO.get());
            eats(helper, land, SavannaEntities.MARTIAL_EAGLE.get(), SavannaEntities.SCRUB_HARE.get());
        }
        helper.succeed();
    }

    private static void eats(GameTestHelper helper, Land land, EntityType<?> hunter, EntityType<?> prey) {
        helper.assertTrue(LandShares.share(hunter, land) <= 0 || LandShares.share(prey, land) > 0,
                hunter.toShortString() + " in " + land + ", where no " + prey.toShortString() + " lives");
    }

    /**
     * The spawning check list, land by land: on one piece of ground (grass, a tuft, a fallen branch, at night) turned into each
     * land in turn, the world's own checks pass each kind where its land has a share of it and nowhere else. A share too small
     * for one animal in every square of land comes in some squares only: there the square's dice says which it must be.
     */
    @GameTest(template = "arena", timeoutTicks = 200, skyAccess = true, batch = "land_shares")
    public static void theWorldSendsEachAnimalToItsOwnLandsOnly(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TestClock.still(helper, 22.0);
        SmallCreatureTests.field(helper, 0, 0, 20, 20);
        RhinocerosBeetleTests.branch(helper, 10, 12, 4);
        level.setBlock(helper.absolutePos(new BlockPos(4, FEET, 4)), Blocks.SHORT_GRASS.defaultBlockState(), 2);
        BlockPos corner = helper.absolutePos(new BlockPos(0, GROUND - 1, 0)), far = helper.absolutePos(new BlockPos(20, FEET + 6, 20));
        level.getEntitiesOfClass(Mob.class, new AABB(corner).inflate(160), m -> sent().contains(m.getType())).forEach(Mob::discard); // (another test's, left over)
        StringBuilder report = new StringBuilder(), wrong = new StringBuilder();
        for (String name : List.of("minecraft:savanna", "antcolonies:open_woodland", "antcolonies:savanna_floodplain", "antcolonies:dry_savanna",
                "antcolonies:deadwood_flats", "antcolonies:red_thornveld", "antcolonies:rocky_steppe")) {
            level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack().withSuppressedOutput().withLevel(level),
                    "fillbiome " + corner.getX() + " " + corner.getY() + " " + corner.getZ() + " " + far.getX() + " " + far.getY() + " " + far.getZ() + " " + name);
            Land land = SavannaLands.of(level.getBiome(helper.absolutePos(new BlockPos(8, FEET, 8))));
            report.append("; ").append(name).append(':');
            for (var kind : sent()) {
                int spots = 0;
                for (int x = 2; x <= 14; x++) {
                    for (int z = 2; z <= 14; z++) {
                        for (int y = GROUND; y <= FEET + 4; y++) {
                            spots += RiverLifeTests.worldWouldSpawn(level, kind, helper.absolutePos(new BlockPos(x, y, z))) ? 1 : 0;
                        }
                    }
                }
                float share = LandShares.share(kind, land);
                BlockPos at = helper.absolutePos(new BlockPos(8, FEET, 8));
                boolean want = share >= 1 || share > 0 && LandShares.most(kind, share, level.getSeed(), at.getX(), at.getZ()) > 0;
                report.append(' ').append(EntityType.getKey(kind).getPath()).append(' ').append(spots);
                if (spots > 0 != want) {
                    wrong.append(' ').append(EntityType.getKey(kind).getPath()).append(" in ").append(name).append(": ").append(spots).append(" spots at a share of ").append(share);
                }
            }
        }
        SavannaMod.LOGGER.info("[land shares] spots by land{}", report);
        helper.assertTrue(wrong.isEmpty(), "wrong:" + wrong);
        helper.succeed();
    }

    /** The dice are fair: over many places each kind gets its land's share, whether laid (a place in so many) or sent (its part of its group's cap). */
    @GameTest(template = "arena", timeoutTicks = 100)
    public static void aShareIsThatPartOfAllTheLand(GameTestHelper helper) {
        int n = 100;
        for (Land land : Land.values()) {
            for (var kind : List.<EntityType<?>>of(SavannaEntities.WARTHOG.get(), SavannaEntities.KING_BABOON_SPIDER.get(), SavannaEntities.IMPALA.get(), SavannaEntities.BUFFALO.get())) {
                int laid = 0;
                for (int i = 0; i < n * n; i++) {
                    laid += LandShares.lays(kind, land, 42L, i % n - 50, i / n - 50) ? 1 : 0;
                }
                float share = LandShares.share(kind, land);
                helper.assertTrue(Math.abs(laid / (double) (n * n) - share) < 0.02, kind.toShortString() + " in " + land + " laid at " + laid + " of " + n * n + ", share " + share);
            }
            for (var kind : sent()) {
                float share = LandShares.share(kind, land);
                if (share <= 0 || share >= 1) {
                    continue;
                }
                long most = 0;
                for (int i = 0; i < n * n; i++) {
                    most += LandShares.most(kind, share, 42L, (i % n - 50) * 256, (i / n - 50) * 256);
                }
                double mean = most / (double) (n * n), want = share * kind.getCategory().getMaxInstancesPerChunk();
                helper.assertTrue(Math.abs(mean - want) < 0.03, kind.toShortString() + " in " + land + ": " + mean + " to a place, wanted " + want);
            }
        }
        helper.succeed();
    }
}

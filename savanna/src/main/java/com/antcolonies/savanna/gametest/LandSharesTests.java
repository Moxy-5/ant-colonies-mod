package com.antcolonies.savanna.gametest;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.registry.SavannaEntities;
import com.antcolonies.savanna.registry.SavannaMobCategories;
import com.antcolonies.savanna.worldgen.Drylands;
import com.antcolonies.savanna.worldgen.ImpalaHerds;
import com.antcolonies.savanna.worldgen.MudSites;
import com.antcolonies.savanna.worldgen.RiverZones;
import com.antcolonies.savanna.worldgen.SpiderBurrowFeature;
import com.antcolonies.savanna.worldgen.WarthogFamilyFeature;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.biome.Biome;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Which animal lives in which savanna land ({@code animal/LandShares}, {@code docs/plans/animal-lands.md}). */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class LandSharesTests {
    /**
     * Step 2 moved nothing: in every biome there is, each animal is in the spawn list, with the weight and group size, that
     * the old files gave it, and the laid ones' lands are the old rules'.
     */
    @GameTest(template = "arena", timeoutTicks = 100)
    public static void theOneTableLeavesEveryAnimalWhereItWas(GameTestHelper helper) {
        Map<EntityType<?>, int[]> butTheFlats = Map.of(SavannaEntities.SCRUB_HARE.get(), new int[] {10, 1, 1}, SavannaEntities.ROCK_PYTHON.get(), new int[] {10, 1, 1},
                SavannaEntities.LEOPARD_TORTOISE.get(), new int[] {10, 1, 1}, SavannaEntities.HONEY_BADGER.get(), new int[] {10, 1, 1},
                SavannaEntities.DEATHS_HEAD_HAWK_MOTH.get(), new int[] {10, 1, 1});
        Map<EntityType<?>, int[]> everywhere = Map.of(SavannaEntities.ARMORED_GROUND_CRICKET.get(), new int[] {50, 1, 3},
                SavannaEntities.PICASSO_SHIELD_BUG.get(), new int[] {30, 2, 4}, SavannaEntities.SUN_BEETLE.get(), new int[] {20, 1, 2},
                SavannaEntities.SAVANNA_LOCUST.get(), new int[] {25, 2, 4}, SavannaEntities.RHINOCEROS_BEETLE.get(), new int[] {10, 1, 2});
        Map<EntityType<?>, int[]> flats = Map.of(SavannaEntities.GEMSBOK.get(), new int[] {10, 2, 4}, SavannaEntities.SPOTTED_HYENA.get(), new int[] {10, 1, 1},
                SavannaEntities.VULTURE.get(), new int[] {10, 2, 4});
        var grassyTag = TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "grassy_lands"));
        List<Holder.Reference<Biome>> biomes = helper.getLevel().registryAccess().registryOrThrow(Registries.BIOME).holders().toList();
        int savannas = 0;
        for (var b : biomes) {
            boolean savanna = b.is(BiomeTags.IS_SAVANNA), bare = b.is(Drylands.DEADWOOD_FLATS);
            savannas += savanna ? 1 : 0;
            Map<String, String> was = new TreeMap<>(), is = new TreeMap<>();
            butTheFlats.forEach((k, n) -> { if (savanna && !bare) { put(was, k, n); } });
            everywhere.forEach((k, n) -> { if (savanna) { put(was, k, n); } });
            flats.forEach((k, n) -> { if (bare) { put(was, k, n); } });
            if (b.is(Drylands.DRY_SAVANNA)) {
                put(was, SavannaEntities.CHEETAH.get(), new int[] {10, 1, 1});
            }
            for (var group : List.of(SavannaMobCategories.scrubHare(), SavannaMobCategories.rockPython(), SavannaMobCategories.leopardTortoise(),
                    SavannaMobCategories.honeyBadger(), SavannaMobCategories.nightMoth(), SavannaMobCategories.savannaInsect(), SavannaMobCategories.rhinocerosBeetle(),
                    SavannaMobCategories.gemsbok(), SavannaMobCategories.spottedHyena(), SavannaMobCategories.vulture(), SavannaMobCategories.cheetah())) {
                for (var d : b.value().getMobSettings().getMobs(group).unwrap()) {
                    put(is, d.type, new int[] {d.getWeight().asInt(), d.minCount, d.maxCount});
                }
            }
            helper.assertTrue(was.equals(is), b.key().location() + " had " + was + ", has " + is);
            boolean herds = savanna && !b.is(RiverZones.RIVER) && !bare, open = herds && !b.is(MudSites.FLOODPLAIN);
            helper.assertTrue(WarthogFamilyFeature.land(b) == herds && ImpalaHerds.land(b) == herds, b.key().location() + ": the warthogs' or impala's land moved");
            helper.assertTrue(SpiderBurrowFeature.land(b) == open && MudSites.grassLand(b) == open, b.key().location() + ": the spiders' or the plants' land moved");
            helper.assertTrue(b.is(grassyTag) == herds, b.key().location() + ": the tag grassy_lands is wrong");
        }
        helper.assertTrue(savannas >= 7, "only " + savannas + " savanna lands found");
        helper.succeed();
    }

    private static void put(Map<String, String> list, EntityType<?> kind, int[] numbers) {
        list.put(EntityType.getKey(kind).getPath(), java.util.Arrays.toString(numbers));
    }
}

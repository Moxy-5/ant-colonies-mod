package com.antcolonies.savanna.registry;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.worldgen.FallenBranchFeature;
import com.antcolonies.savanna.worldgen.FallenTreeFeature;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The savanna's land: fallen branches and trees, rain, and the rivers' banks and pools (the split, step S4; rivers 2026-11-07). */
public class SavannaFeatures {
    public static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, SavannaMod.MODID);

    /** Lays a dead branch on the ground. Switched on for savannas by data/antcolonies/neoforge/biome_modifier/fallen_branch.json. */
    public static final DeferredHolder<Feature<?>, FallenBranchFeature> FALLEN_BRANCH =
            FEATURES.register("fallen_branch", () -> new FallenBranchFeature(NoneFeatureConfiguration.CODEC));

    /** Lays a fallen dead acacia (stump, trunk, branches). Switched on for savannas by .../biome_modifier/fallen_tree.json. */
    public static final DeferredHolder<Feature<?>, FallenTreeFeature> FALLEN_TREE =
            FEATURES.register("fallen_tree", () -> new FallenTreeFeature(NoneFeatureConfiguration.CODEC));

    /** The savanna rivers' low strip, silt bars and mud (data/antcolonies/neoforge/biome_modifier/river_banks.json). */
    public static final DeferredHolder<Feature<?>, com.antcolonies.savanna.worldgen.RiverBankFeature> RIVER_BANK =
            FEATURES.register("river_bank", () -> new com.antcolonies.savanna.worldgen.RiverBankFeature(NoneFeatureConfiguration.CODEC));

    /** River algae on the beds of the river, pans and oxbows (M9 river life; data/antcolonies/neoforge/biome_modifier/river_algae.json). */
    public static final DeferredHolder<Feature<?>, com.antcolonies.savanna.worldgen.RiverAlgaeFeature> RIVER_ALGAE =
            FEATURES.register("river_algae", () -> new com.antcolonies.savanna.worldgen.RiverAlgaeFeature(NoneFeatureConfiguration.CODEC));
    /** Reed beds and hippo grass along the slow rivers and round the oxbows (reeds and hippo grass step 4, 2026-11-22). */
    public static final DeferredHolder<Feature<?>, com.antcolonies.savanna.worldgen.RiverPlantsFeature> RIVER_PLANTS =
            FEATURES.register("river_plants", () -> new com.antcolonies.savanna.worldgen.RiverPlantsFeature(NoneFeatureConfiguration.CODEC));

    /** A few old fish remains on the beds of the savanna's waters (switched on with the algae, .../biome_modifier/river_algae.json). */
    public static final DeferredHolder<Feature<?>, com.antcolonies.savanna.worldgen.RiverRemainsFeature> RIVER_REMAINS =
            FEATURES.register("river_remains", () -> new com.antcolonies.savanna.worldgen.RiverRemainsFeature(NoneFeatureConfiguration.CODEC));

    /** New land's crocodile nests on the sand banks of nest sites (world eggs step 1; switched on with the algae, .../biome_modifier/river_algae.json). */
    public static final DeferredHolder<Feature<?>, com.antcolonies.savanna.worldgen.CrocodileNestFeature> CROCODILE_NESTS =
            FEATURES.register("crocodile_nests", () -> new com.antcolonies.savanna.worldgen.CrocodileNestFeature(NoneFeatureConfiguration.CODEC));

    /** New land's hippo pods in the pools of pod sites, kept for good (2026-11-21; switched on with the algae, .../biome_modifier/river_algae.json). */
    public static final DeferredHolder<Feature<?>, com.antcolonies.savanna.worldgen.HippoPodFeature> HIPPO_PODS =
            FEATURES.register("hippo_pods", () -> new com.antcolonies.savanna.worldgen.HippoPodFeature(NoneFeatureConfiguration.CODEC));

    /** New land's river mud areas at the waterline of mud sites (savanna mud step 3; .../biome_modifier/river_banks.json, after the banks). */
    public static final DeferredHolder<Feature<?>, com.antcolonies.savanna.worldgen.RiverMudFeature> RIVER_MUD =
            FEATURES.register("river_mud", () -> new com.antcolonies.savanna.worldgen.RiverMudFeature(NoneFeatureConfiguration.CODEC));

    /** New land's dry ground: straw turf and the bare earths by the dryness number (the drylands, step 2; .../biome_modifier/dry_ground.json). */
    public static final DeferredHolder<Feature<?>, com.antcolonies.savanna.worldgen.DryGroundFeature> DRY_GROUND =
            FEATURES.register("dry_ground", () -> new com.antcolonies.savanna.worldgen.DryGroundFeature(NoneFeatureConfiguration.CODEC));
    /** New land's grass in the dry savanna: fields and the trails between them (the drylands, step 2; .../biome_modifier/dry_grass_drylands.json). */
    public static final DeferredHolder<Feature<?>, com.antcolonies.savanna.worldgen.GrassFieldsFeature> GRASS_FIELDS =
            FEATURES.register("grass_fields", () -> new com.antcolonies.savanna.worldgen.GrassFieldsFeature(NoneFeatureConfiguration.CODEC));
    /** The red thornveld's thickets of black thorn and sickle bush, with their flame lilies (2026-12-14; .../biome_modifier/red_thorn_thickets.json). */
    public static final DeferredHolder<Feature<?>, com.antcolonies.savanna.worldgen.ThornThicketFeature> THORN_THICKETS =
            FEATURES.register("thorn_thickets", () -> new com.antcolonies.savanna.worldgen.ThornThicketFeature(NoneFeatureConfiguration.CODEC));
    /** The red thornveld's tsamma melons, devil's claws and truffles (2026-12-14; .../biome_modifier/red_thornveld_finds.json). */
    public static final DeferredHolder<Feature<?>, com.antcolonies.savanna.worldgen.ThornveldFindsFeature> THORNVELD_FINDS =
            FEATURES.register("thornveld_finds", () -> new com.antcolonies.savanna.worldgen.ThornveldFindsFeature(NoneFeatureConfiguration.CODEC));
    /** New land's boulders and loose stones in the dry savanna (Neon's kit, 2026-12-13; .../biome_modifier/dry_ground_boulders.json). */
    public static final DeferredHolder<Feature<?>, com.antcolonies.savanna.worldgen.BoulderFeature> BOULDERS =
            FEATURES.register("boulders", () -> new com.antcolonies.savanna.worldgen.BoulderFeature(NoneFeatureConfiguration.CODEC));
    /** The deadwood flats' dead forest, 1 to 3 leadwoods in every chunk (2026-12-14; .../biome_modifier/dry_ground_dead_forest.json). */
    public static final DeferredHolder<Feature<?>, com.antcolonies.savanna.worldgen.DeadForestFeature> DEAD_FOREST =
            FEATURES.register("dead_forest", () -> new com.antcolonies.savanna.worldgen.DeadForestFeature(NoneFeatureConfiguration.CODEC));
    /** The deadwood flats' old bones outside their dried pans, most of them by a rock or a dead tree (2026-12-13; .../biome_modifier/dry_ground_dead_remains.json). */
    public static final DeferredHolder<Feature<?>, com.antcolonies.savanna.worldgen.BonesFeature> BONES =
            FEATURES.register("bones", () -> new com.antcolonies.savanna.worldgen.BonesFeature(NoneFeatureConfiguration.CODEC));
    /** The deadwood flats' lone stumps and bark curls (2026-12-13; .../biome_modifier/dry_ground_dead_wood.json). */
    public static final DeferredHolder<Feature<?>, com.antcolonies.savanna.worldgen.OldWoodFeature> OLD_WOOD =
            FEATURES.register("old_wood", () -> new com.antcolonies.savanna.worldgen.OldWoodFeature(NoneFeatureConfiguration.CODEC));
    /** The deadwood flats' plants and pan finds, Neon's flora pack (2026-12-14; .../biome_modifier/dry_ground_flora.json). */
    public static final DeferredHolder<Feature<?>, com.antcolonies.savanna.worldgen.FlatsFloraFeature> FLATS_FLORA =
            FEATURES.register("flats_flora", () -> new com.antcolonies.savanna.worldgen.FlatsFloraFeature(NoneFeatureConfiguration.CODEC));
    /** The rocky steppe's plants and the kopjes' lichen (2026-12-15; .../biome_modifier/rocky_steppe_flora.json). */
    public static final DeferredHolder<Feature<?>, com.antcolonies.savanna.worldgen.SteppeFloraFeature> STEPPE_FLORA =
            FEATURES.register("steppe_flora", () -> new com.antcolonies.savanna.worldgen.SteppeFloraFeature(NoneFeatureConfiguration.CODEC));
    /** The deadwood flats' still dust piles, behind boulders, dead trunks and steps (2026-12-13; .../biome_modifier/dry_ground_dust.json). */
    public static final DeferredHolder<Feature<?>, com.antcolonies.savanna.worldgen.DustDriftFeature> DUST_DRIFTS =
            FEATURES.register("dust_drifts", () -> new com.antcolonies.savanna.worldgen.DustDriftFeature(NoneFeatureConfiguration.CODEC));
    /** New land's dry wallows on open savanna (savanna mud step 3; .../biome_modifier/dry_wallows.json). */
    public static final DeferredHolder<Feature<?>, com.antcolonies.savanna.worldgen.DryWallowFeature> DRY_WALLOWS =
            FEATURES.register("dry_wallows", () -> new com.antcolonies.savanna.worldgen.DryWallowFeature(NoneFeatureConfiguration.CODEC));

    /** New land's warthogs, a family or a lone boar on each warthog site (2026-12-03; .../biome_modifier/warthog_families.json). */
    public static final DeferredHolder<Feature<?>, com.antcolonies.savanna.worldgen.WarthogFamilyFeature> WARTHOG_FAMILIES =
            FEATURES.register("warthog_families", () -> new com.antcolonies.savanna.worldgen.WarthogFamilyFeature(NoneFeatureConfiguration.CODEC));

    /** New land's impala, a breeding or a bachelor herd on each impala site (2026-12-06; .../biome_modifier/impala_herds.json). */
    public static final DeferredHolder<Feature<?>, com.antcolonies.savanna.worldgen.ImpalaHerds> IMPALA_HERDS =
            FEATURES.register("impala_herds", () -> new com.antcolonies.savanna.worldgen.ImpalaHerds(NoneFeatureConfiguration.CODEC));

    /** New land's king baboon spiders, a burrow with its spider on each spider site (2026-12-05; .../biome_modifier/spider_burrows.json). */
    public static final DeferredHolder<Feature<?>, com.antcolonies.savanna.worldgen.SpiderBurrowFeature> SPIDER_BURROWS =
            FEATURES.register("spider_burrows", () -> new com.antcolonies.savanna.worldgen.SpiderBurrowFeature(NoneFeatureConfiguration.CODEC));

    /** New land's raisin bushes: clumps in open savanna, round termite mounds and at big trees (2026-12-06; .../biome_modifier/raisin_bushes.json). */
    public static final DeferredHolder<Feature<?>, com.antcolonies.savanna.worldgen.RaisinBushFeature> RAISIN_BUSHES =
            FEATURES.register("raisin_bushes", () -> new com.antcolonies.savanna.worldgen.RaisinBushFeature(NoneFeatureConfiguration.CODEC));

    /** New land's elephants, a herd or a lone bull on each elephant site (2026-12-21; .../biome_modifier/elephant_herds.json). */
    public static final DeferredHolder<Feature<?>, com.antcolonies.savanna.worldgen.ElephantHerds> ELEPHANT_HERDS =
            FEATURES.register("elephant_herds", () -> new com.antcolonies.savanna.worldgen.ElephantHerds(NoneFeatureConfiguration.CODEC));

    /** New land's woodland thickets and flower drifts, river lily patches and impala lilies (2026-12-07; .../biome_modifier/woodland_plants.json). */
    public static final DeferredHolder<Feature<?>, com.antcolonies.savanna.worldgen.WoodlandPlantFeature> WOODLAND_PLANTS =
            FEATURES.register("woodland_plants", () -> new com.antcolonies.savanna.worldgen.WoodlandPlantFeature(NoneFeatureConfiguration.CODEC));

    /** Oxbow lakes on the floodplain, 16 to 32 across (data/antcolonies/neoforge/biome_modifier/floodplain_pools.json; 2026-11-22). */
    public static final DeferredHolder<Feature<?>, com.antcolonies.savanna.worldgen.OxbowFeature> OXBOW =
            FEATURES.register("oxbow", () -> new com.antcolonies.savanna.worldgen.OxbowFeature(NoneFeatureConfiguration.CODEC));
    /** Pans on the open savanna, 16 to 32 across (data/antcolonies/neoforge/biome_modifier/savanna_pans.json; 2026-11-22). */
    public static final DeferredHolder<Feature<?>, com.antcolonies.savanna.worldgen.PanFeature> PAN =
            FEATURES.register("pan", () -> new com.antcolonies.savanna.worldgen.PanFeature(NoneFeatureConfiguration.CODEC));

    /** Our own kinds of biome modifier. */
    public static final DeferredRegister<com.mojang.serialization.MapCodec<? extends net.neoforged.neoforge.common.world.BiomeModifier>> BIOME_MODIFIERS =
            DeferredRegister.create(net.neoforged.neoforge.registries.NeoForgeRegistries.Keys.BIOME_MODIFIER_SERIALIZERS, SavannaMod.MODID);

    /** Lets it rain in savannas (data/antcolonies/neoforge/biome_modifier/savanna_rain.json). */
    public static final DeferredHolder<com.mojang.serialization.MapCodec<? extends net.neoforged.neoforge.common.world.BiomeModifier>,
            com.mojang.serialization.MapCodec<com.antcolonies.savanna.worldgen.RainModifier>> RAIN =
            BIOME_MODIFIERS.register("rain", () -> com.antcolonies.savanna.worldgen.RainModifier.CODEC);

    /** Land animals in the spawn lists of the lands they live in, by the one table ({@code animal/LandShares}). */
    public static final DeferredHolder<com.mojang.serialization.MapCodec<? extends net.neoforged.neoforge.common.world.BiomeModifier>,
            com.mojang.serialization.MapCodec<com.antcolonies.savanna.worldgen.LandAnimalsModifier>> LAND_ANIMALS =
            BIOME_MODIFIERS.register("land_animals", () -> com.antcolonies.savanna.worldgen.LandAnimalsModifier.CODEC);

    /** The savannas' murky green pool water (data/antcolonies/neoforge/biome_modifier/savanna_pool_water.json). */
    public static final DeferredHolder<com.mojang.serialization.MapCodec<? extends net.neoforged.neoforge.common.world.BiomeModifier>,
            com.mojang.serialization.MapCodec<com.antcolonies.savanna.worldgen.WaterColourModifier>> WATER_COLOUR =
            BIOME_MODIFIERS.register("water_colour", () -> com.antcolonies.savanna.worldgen.WaterColourModifier.CODEC);
}

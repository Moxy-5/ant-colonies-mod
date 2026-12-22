package com.antcolonies.savanna;

import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.species.SavannaNumbers;
import com.antcolonies.savanna.gametest.SavannaTests;
import com.antcolonies.savanna.registry.SavannaBlocks;
import com.antcolonies.savanna.registry.SavannaEntities;
import com.antcolonies.savanna.registry.SavannaFeatures;
import com.antcolonies.savanna.registry.SavannaItems;
import com.antcolonies.savanna.registry.SavannaStructures;
import com.antcolonies.savanna.registry.TreeBlocks;

import org.slf4j.Logger;

import com.antcolonies.entity.body.BodyPlans;
import com.mojang.logging.LogUtils;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;

/**
 * The savanna mod's start (the split, steps S3 to S6, {@code docs/plans/mod-split.md}): the termites, the giant trees
 * and (from M8) the Matabele ants sign up their parts, blocks, items, creatures and tests here. Its own mod since S6,
 * on top of the colony framework ({@code ColonyFrameworkMod}); until S7 it still holds the desert's start
 * ({@code DesertMod}) under the same mod name, and the loader runs both starts once.
 */
@Mod(SavannaMod.MODID)
public class SavannaMod {
    /** The savanna mod's name: every termite, mound, garden and tree thing keeps its saved name ({@code antcolonies:...}). */
    public static final String MODID = "antcolonies";
    public static final Logger LOGGER = LogUtils.getLogger();

    public SavannaMod(IEventBus modEventBus, net.neoforged.fml.ModContainer modContainer) {
        // the settings file (big savannas, 2026-11-06: spawn in the savanna)
        modContainer.registerConfig(net.neoforged.fml.config.ModConfig.Type.COMMON, SavannaConfig.SPEC);
        // The bodies' plans (bone names, spine, climbing numbers), read by the framework from this mod's files.
        BodyPlans.signUp(SavannaMod.class, "/assets/" + MODID + "/body_plans/");
        com.antcolonies.savanna.species.InsectSizes.signUp(); // real sizes, 2026-11-05
        SavannaBlocks.BLOCKS.register(modEventBus);
        // savanna mud on bodies (mud step 4): bits of the soil's mud fly off as a coat loses a step
        com.antcolonies.coat.MudCoat.onShed = com.antcolonies.savanna.block.SavannaMudBlock::shed;
        com.antcolonies.savanna.registry.SavannaBlockEntities.BLOCK_ENTITIES.register(modEventBus); // the doum's pieces (floodplain trees step 5)
        SavannaFeatures.FEATURES.register(modEventBus);
        SavannaFeatures.BIOME_MODIFIERS.register(modEventBus);
        SavannaStructures.STRUCTURE_TYPES.register(modEventBus);
        SavannaStructures.STRUCTURE_PIECES.register(modEventBus);
        com.antcolonies.savanna.worldgen.FlatSavanna.DENSITY_FUNCTION_TYPES.register(modEventBus); // flat savannas, 2026-11-07
        com.antcolonies.savanna.worldgen.CaveRoof.CARVERS.register(modEventBus); // no holes in the savanna, BUGS 660
        SavannaEntities.ENTITY_TYPES.register(modEventBus);
        SavannaItems.ITEMS.register(modEventBus);
        com.antcolonies.savanna.registry.SavannaSounds.SOUNDS.register(modEventBus); // M8 step 2e: the Matabele squeak
        com.antcolonies.savanna.registry.SavannaParticles.PARTICLE_TYPES.register(modEventBus); // blood mist, mud footprints (2026-11-23)
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(com.antcolonies.savanna.animal.BloodMist::onDeath);
        com.antcolonies.watch.Soak.signUp(new com.antcolonies.savanna.colony.RaidSoak()); // the raid test bench's soak runs (round 2, B4)
        SavannaNumbers.signUp(); // its own sections of the species files (Apex part 3, T1), before they load
        SavannaParts.signUp();
        com.antcolonies.savanna.colony.RaidRules.signUp(); // the raid test bench's raid rules (docs/plans/raid-test-bench.md)
        com.antcolonies.savanna.entity.MatabeleLoads.signUp(); // its own loads, before any save is read
        SavannaEvents.signUpCreativeTab();
        SavannaTests.signUp();
        com.antcolonies.savanna.gametest.LionScenes.signUpFilms(); // the in-game camera's lion scenes (the Motion Studio, phase 0)
        com.antcolonies.savanna.gametest.MartialEagleTests.signUpFilms(); // the martial eagle's hunt and its home (2026-11-29)
        com.antcolonies.savanna.gametest.EagleNestTests.signUpFilms(); // her sitting on her egg (2026-11-30 evening)
        com.antcolonies.savanna.animal.CrocodileFilmStage.signUp(); // a crocodile rolling an animal GeckoLib draws (review R4-26)
        // How the giant savanna trees' blocks burn (Minecraft's fire table is filled once, at start).
        modEventBus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(TreeBlocks::setFlammable));
        modEventBus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(SavannaItems::signUpDispensers));
        // The dry savanna's grounds carve into their own ramps (the drylands, step 2).
        modEventBus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(com.antcolonies.savanna.registry.GroundBlocks::signUpRamps));
        // Camel thorn and baobab signs use Minecraft's own sign block entities (and so its sign drawing and editing).
        modEventBus.addListener((net.neoforged.neoforge.event.BlockEntityTypeAddBlocksEvent event) -> {
            for (TreeBlocks.WoodSet set : TreeBlocks.WOOD_SETS) {
                event.modify(net.minecraft.world.level.block.entity.BlockEntityType.SIGN, set.sign().get(), set.wallSign().get());
                event.modify(net.minecraft.world.level.block.entity.BlockEntityType.HANGING_SIGN, set.hangingSign().get(), set.wallHangingSign().get());
            }
        });
        // Big savannas (2026-11-06): our own TerraBlender region, beside vanilla's and other mods'.
        modEventBus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(com.antcolonies.savanna.worldgen.SavannaRegion::signUp));
        // The animals' clip files, read before the first of each kind is met (the insects of the colonies keep no such table).
        modEventBus.addListener((FMLCommonSetupEvent event) -> com.antcolonies.entity.body.ReadAhead.start(SavannaMod.class, MODID,
                SavannaMod::isAnimalFile));
        // ... and their clips held light and found fast as GeckoLib plays them (every pose the same).
        com.antcolonies.client.ClipKeys.signUp(SavannaMod::isAnimalClips);
        // In-game tests: only loaded when the game is started in game-test mode.
        modEventBus.addListener((RegisterGameTestsEvent event) -> event.register(com.antcolonies.savanna.gametest.TermiteTests.class));
        modEventBus.addListener((FMLCommonSetupEvent event) -> readClipsEarly());
        LOGGER.info("Ant & Termite Colonies loaded");
    }

    /** The clip files the animals ask for ({@code Clips.of}), the big and the common first. One left out is read when its first animal asks, as all were. */
    private static final String[] CLIP_FILES = {"lion", "lioness", "lion_cub", "buffalo", "monitor", "king_baboon_spider", "martial_eagle", "african_rock_python",
            "impala", "cheetah", "warthog", "african_elephant", "scrub_hare", "spotted_hyena", "vulture", "honey_badger", "leopard_tortoise", "martial_eagle_hatchling",
            "honey_bee", "sun_beetle", "picasso_shield_bug", "field_cricket", "armored_ground_cricket", "giant_water_bug", "deaths_head_hawk_moth", "dragonfly", "cicada",
            "rhinoceros_beetle", "savanna_locust"};

    /**
     * Reads the clip files on a spare thread while the game starts: read when the first lion or buffalo asked, each stopped
     * the game about 0.1 s (50 times in the user's logs to 2026-12-19). Not while filming: its watch mode reads every file
     * read so far again after each change.
     */
    private static void readClipsEarly() {
        if (System.getProperty("antcolonies.film") != null) {
            return;
        }
        net.minecraft.Util.backgroundExecutor().execute(() -> {
            long from = System.nanoTime();
            for (String file : CLIP_FILES) {
                try {
                    com.antcolonies.entity.body.Clips.of(SavannaMod.class, MODID, file);
                } catch (RuntimeException e) {
                    LOGGER.error("[clips] {} could not be read early", file, e);
                }
            }
            LOGGER.info("[clips] {} clip files read early in {} ms", CLIP_FILES.length, (System.nanoTime() - from) / 1_000_000);
        });
    }

    /** Whether a file of this mod, by its name, is an animal's: not the termites' or the Matabele ants'. */
    public static boolean isAnimalFile(String name) {
        return !name.startsWith("termite") && !name.startsWith("matabele");
    }

    /** Whether this is an animal's clip file as GeckoLib names it. */
    public static boolean isAnimalClips(net.minecraft.resources.ResourceLocation file) {
        String path = file.getPath();
        return file.getNamespace().equals(MODID) && isAnimalFile(path.substring(path.lastIndexOf('/') + 1));
    }
}

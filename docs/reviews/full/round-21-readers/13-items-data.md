# Round 21, reader 13: the data and picture files against the code

**Checked by script, every file of both mods** (`savanna/src/main/resources`, `framework/src/main/resources`): all JSON files (they parse, no name twice, no bad file names); all blockstates, block and item models, their textures; the language file; `sounds.json` and the sound files; particle files; loot tables, tags, recipes, advancements, the furnace fuel map; biome modifiers, biomes, configured and placed features, density functions (their references); animation, geo, body plan (gaits and turns), block move and duet files.
**Read whole:** S/registry/ all `*Blocks.java`, `SavannaItems`, `SavannaBlockEntities`, `SavannaBoats`, `SavannaParticles`, `SavannaSounds`, `SavannaTags`, `SavannaStructures`, `SavannaFeatures`; `SavannaMod.java`; `sounds.json`, the 3 damage types, `enumextensions.json`, the access transformer; S/block/ `flats/FlatsPlantBlock`, `hive/CavityHiveBlock`, `plant/StageProperty`, `bone/BuffaloRibcageBlock`, `FallenBranchBlock`, `kopje/CaveSeepCurtainBlock`, `kopje/CaveRootBlock`, `TallDryGrassBlock`, `TallRosePlumeGrassBlock`; F/registry/ `ModEntities`, `ModTags`; F/block/`SoilRamps`; the printed texts of all recipes, tags, features, structures and structure sets, and of the loot tables grouped by likeness (a few long ones cut short in my print).
**Read in part:** S/`SavannaEvents.java` (395-720), S/registry/`SavannaEntities.java` (the registrations), the `getDrops` of 15 plant and tree blocks, S/block/bush/`RaisinBushYoungBlock` (60-95), `PlantGuardBlock` (top), S/tree/`TreeFall` (500-520), `Forest` (1578-1595), S/animal/`LionEntity` (1355-1400), `LionGoals` (1814-1828), `OtterEntity` (3320-3350), S/client/`SmallCreatureModel`, `dust/GroveVoices` (85-190), F/entity/body/`Clips` (top half), F/`ModEvents` (158-170), S/block/`RiverSand` (40-80).

### 1 (B, proven): the wood of the sycamore fig and the doum palm cannot be crafted into anything
**In play:** On the river plain a player in survival chops the biggest tree there is, a sycamore fig, or a doum palm, and gets fig wood or doum wood, block after block. The crafting table takes none of it: no planks, so no sticks, table, chest or door. (It does burn in a furnace and stands as a building block.) Every other living tree of the savanna gives planks. It is the same fault as R20-25 (the acacia's bleached logs, now fixed), left in two more trees.
**Where:** `savanna/src/main/resources/data/antcolonies/recipe/` (no file names `fig_log`, `fig_wood`, `doum_log` or `doum_wood`); the drops: `data/antcolonies/loot_table/blocks/fig_wood.json`, `doum_wood.json`, `fig_log.json`, `doum_log.json`; `tree/FigShape.java:255`, `tree/DoumShape.java:333` (the trunks are made of these blocks)
**Proof:** I listed all 57 recipes with what they take. Twelve make planks: umbrella thorn (with the bleached logs), camel thorn, baobab, shepherd's tree, corkwood, rock fig, the five river trees and mopane. The four items above stand in no recipe and in no item list a recipe uses; they stand only in Minecraft's list of logs that burn, and Minecraft's own plank recipes each take their own tree's list, never "any log". Each block drops itself, so every such tree felled gives only these.
**Tried to refute:** `docs/plans/floodplain-trees.md` and `docs/DESIGN.md` 526 to 528 say how these woods burn and look and never that they craft nothing; no open bug names it. The leadwood also crafts nothing, but there the plan chose it (`docs/plans/deadwood-flats.md:190`, a strong fuel), so it is not counted.
(Reader 11 found this too: `11-tree-placing.md` 6, there graded C.)
**Fix:** Two recipes: fig log or fig wood into 4 planks, doum log or doum wood into 4 planks. Which planks is a pick (Minecraft's jungle or oak, or the rock fig's for the fig). It changes play: river wood becomes usable.

### 2 (C, proven): shears and Silk Touch give nothing from the leaves of nine trees
**In play:** The player shears the leaves of a corkwood, rock fig, river willow, waterberry, wild olive, river bushwillow, fever tree, mopane or shepherd's tree, as in Minecraft, to build with them, and gets nothing (or a seedling or a stick by luck). The leaves of the acacias, the baobab and the sycamore fig do come off whole. Eight of the nine have a leaf item in the creative menu that survival can never get; the shepherd's tree has none at all.
**Where:** `savanna/src/main/resources/data/antcolonies/loot_table/blocks/` : `corkwood_leaves`, `rock_fig_leaves`, `river_willow_leaves`, `waterberry_leaves`, `wild_olive_leaves`, `river_bushwillow_leaves`, `fever_tree_leaves`, `mopane_leaves`, `shepherds_tree_leaves` (`.json`); compare `fig_leaves.json`
**Proof:** The first choice in `fig_leaves.json` is "shears or Silk Touch: the leaf block itself". The nine files begin at the second choice (seedling 1 in 20, then stick 1 in 50); none names shears or Silk Touch. A drop table is all these blocks have: their code gives no drops of its own, and no recipe makes a leaf block.
**Tried to refute:** No plan says these leaves are not to be had (searched all of `docs/plans` and `docs/DESIGN.md` for shears and silk touch).
(Reader 11 found this too: `11-tree-placing.md` 5.)
**Fix:** Put the same first choice into the eight files whose leaf has an item; give the shepherd's tree leaves an item too, or leave that one. It changes play only for who shears leaves.

### 3 (C, proven): being killed by a falling tree or branch soon after a fight shows a code name in the chat
**In play:** A lion or another player hits you, and within a few seconds a tree or a dead branch comes down and kills you. The death screen and the chat read "death.attack.antcolonies.falling_tree.player" and not a sentence. With no fight before it, the sentence is right.
**Where:** `savanna/src/main/resources/assets/antcolonies/lang/en_us.json:92-93`; `tree/TreeFall.java:510`, `tree/Forest.java:1583`
**Proof:** Both hits are made with no attacker. For such a hit Minecraft (`DamageSource.getLocalizedDeathMessage`, lines 80 to 85) looks whether the dead one was lately hurt by a player or a mob (`LivingEntity.getKillCredit`, 1814) and if so asks for the sentence's name with `.player` at the end. The language file has that second sentence for the thorns (line 118) but not for the tree and the branch.
**Tried to refute:** No other language file has it; Minecraft shows the bare name when a sentence is missing.
**Fix:** Two lines, such as "%1$s was crushed by a falling tree while fighting %2$s". Play does not change.

### 4 (C, proven): the recipe book never shows 33 of the mod's 57 recipes
**In play:** A player gathers corkwood logs, tsamma melons, truffles, savanna stone or a catfish and opens the green recipe book: nothing of the mod's is there, though Minecraft's own logs, stone and fish would have put their recipes in it. All twelve plank recipes are missing, so the book gives no sign that these logs can be used at all. Once the player has made a thing by hand it does appear. The camel thorn's and baobab's doors, stairs, boats and signs do show up by themselves.
**Where:** `savanna/src/main/resources/data/antcolonies/advancement/recipes/` (24 files, for the two old woods only)
**Proof:** Minecraft puts a recipe in the book when a hidden "advancement" whose reward is that recipe is met. I set the 24 such files against the 57 recipes: the other 33 have none (12 for planks, 2 for the savanna stone slab, 12 for cooking, 7 for melon slices, seeds, truffle slices and milkweed string). No code in the two mods hands recipes out.
**Tried to refute:** Making the thing once does unlock it (Minecraft hands the recipe over when the result is taken), and cooking works without the book, so nothing is lost for good.
**Fix:** One small file per recipe, as the 24, best written by a script. Play does not change.

### 5 (C, proven): the composter takes nothing of the mod's, and a dispenser throws its boats and fish bucket out as items
**In play:** A player with a chest full of savanna seeds, seedlings, leaves, dry grass, berries and melon slices holds them to a composter: nothing happens, where Minecraft's own seeds, leaves, grass, berries and slices make bone meal. And a dispenser facing water, loaded with a camel thorn or baobab boat, or a bucket of tilapia, spits out the item; with Minecraft's boats and fish buckets it sets the boat on the water and lets the fish swim.
**Where:** `savanna/src/main/resources/data/neoforge/data_maps/item/` (only `furnace_fuels.json`; no `compostables.json`); no `DispenserBlock` anywhere in the two mods' code
**Proof:** The composter reads its list only from the `compostables` data map (`ComposterBlock.getValue`, 488 to 492) and Minecraft's list names its own items one by one (lines 77 to 162), not by group. A dispenser looks the item up in a table and, not finding it, throws it (`DispenserBlock.java:51-53, 113`); Minecraft fills in its own boats and buckets one by one (`DispenseItemBehavior.java:208-250`), NeoForge fills in only spawn eggs (`DeferredSpawnEggItem.java:84`). Neither mod adds a line to either.
**Tried to refute:** No plan or decision mentions either; searched `docs` for both words.
**Fix:** One data file for the composter (leaves, seedlings, seeds, grasses, fruit), and four boats and one bucket signed up at start. Small, and it changes play only for who uses these machines.

### 6 (C, proven): a raisin bush can never be planted or placed, not even in creative
**In play:** The player likes the raisin bushes and wants one by the house. Picking one gives berries and raisins, breaking it gives sticks and the fruit, and neither the berries nor the raisins can be put in the ground. There is no seed, no bush in the creative menu, and the middle mouse button on a bush gives nothing. A bush that is dug away never comes back. Every other bush, flower and pan plant of the savanna has a seed, bulb or cutting that plants it.
**Where:** `S/registry/SavannaItems.java:281-284` (both fruits are plain food), `S/registry/RaisinBushBlocks.java:24-39` (three blocks, no item), `data/antcolonies/loot_table/blocks/raisin_bush.json` (sticks only), `S/block/bush/RaisinBushBlock.java:350-357` (adds the fruit)
**Proof:** I followed every use of the three blocks: new land (`worldgen/RaisinBushFeature.java:325, 333`), a young one growing up (`RaisinBushYoungBlock.java:80, 87`), a burned one sprouting again (`RaisinBushBlock.java:261`) and the test command. No item places one, and `getCloneItemStack` is not answered by any of the three, so Minecraft's own answer (the block's item, which it has not) is empty.
**Tried to refute:** `docs/plans/raisin-bush.md:224-228` says what breaking and picking give and that a sprout breaks to nothing; it never says a bush cannot be planted. The command can place one, which is no survival way.
**Fix:** Let the raisin berries plant a sprout on the ground a bush can stand on, as sweet berries do. It changes play: bushes can be farmed.

### 7 (C, proven): the swords and tridents made for insects and water animals do nothing more to the mod's
**In play:** A player hits a king baboon spider, a cricket or a bee with a Bane of Arthropods sword, or a crocodile, shark or catfish with an Impaling trident, and it hurts them no more than a plain one, though the same weapon does its work on Minecraft's spider and cod. Most of the insects have so little life that one blow kills them anyway; it shows on the spider (8 health), the catfish (12), the crocodile (40) and the shark (50).
**Where:** `savanna/src/main/resources/data/minecraft/tags/entity_type/` (only `can_breathe_under_water.json`)
**Proof:** Both enchantments ask whether the animal is on a list: `sensitive_to_bane_of_arthropods` (which is `arthropod`) and `sensitive_to_impaling` (which is `aquatic`). Minecraft's lists name its own animals; neither mod adds one, and no code asks for the enchantments.
**Tried to refute:** Searched both mods' code and lists and all of `docs` for the lists and the enchantments: nothing.
**Fix:** Two small list files, the insects and spider in `arthropod`, the fish, shark, tadpole, water bug (and, a pick, the crocodile) in `aquatic`. Play changes only with those weapons.

### 8 (C, proven): three items are missing from the creative menu
**In play:** In creative the player finds figs and doum nuts but not the green fig and green doum nut that come off an unripe bunch, and every kind of eggs and nests but the crocodile's.
**Where:** `S/SavannaEvents.java:414-690` (the menu's lists); `S/registry/SavannaItems.java:234, 276, 339`
**Proof:** I set all 232 named items against the lists: these three are the only ones in none.
**Tried to refute:** No comment or plan says they are left out on purpose. The green fruits are not food, but the plan makes them items (`docs/plans/floodplain-trees.md:73`). (The nest alone is also reader 3's finding 10.)
**Fix:** Three lines in the menu's lists. Play does not change.

## Sound
- **Looks:** all 382 blocks have a blockstate, and every state that can come up in play has a model. All models' parents and pictures exist, all 360 items have a model with its picture, and all have a name. The animals have names too; only three helper things that never show a name have none (the two bee swarms and the lost leg).
- **Sounds and particles:** every sound has its entry, file and subtitle. The three two-channel sounds (falls and wind) are meant to be all round the listener and are played so. All 16 particles have their pictures.
- **Drops:** no unknown item or block state. Both slabs of a pair drop, doors, tall grass and the hives drop once, layered piles count right. Every block without a drop file is a helper or has its drops in code, or was meant to give nothing.
- **Tools:** every block that needs the right tool to drop is on the pickaxe list. (Two are cut no faster by an axe than by hand: the charred wood with a fungus stain or wound, which are neither on the mod's axe list nor among Minecraft's logs. Too small to count. The framework's soil ramps are on no shovel list; only the ants' and termites' digging makes them, as far as I found, so I left them.)
- **Recipes:** all 57 are in 1.21.1's form, name real items, do not clash, and none makes more out of itself. The 24 recipe unlocks name real recipes.
- **Lists (tags):** every name exists, the folders are 1.21.1's. The swimmers left off Minecraft's "breathes under water" list answer for themselves in code or are fish, whose air is filled again each tick, so none drowns.
- **Minecraft's chickens and armadillos** still come in the savanna: meant so (`docs/DESIGN.md:339`).
- **Land files:** all biome, feature, structure and noise references exist, and each structure set names a real structure.
- **Animals:** every living kind has its life values and its drawing; every spawn egg meant to exist is in the menu (the bees' come only from hives). Every clip named in the code, gait, turn, block move and duet files is in the animation file, the lion's lists are guarded for the forms that lack a clip, all bones have parents, and models and pictures have the same size. The tilapia bucket keeps the fish's age and look.

## Not reached
- The numbers inside the density functions, and whether the custom structures' own settings do what they should (only that their names exist).
- The animals' own setting files (`animal_life`, `species`, `tree_kind`, plant shapes) were only checked to parse, not value by value.
- Clips put together from pieces of a name (the spider's den and digging, the bird's and water moves) were checked by the lists they come from, not one by one as they are played.
- Nothing was seen in the game: how a picture looks is not judged here.

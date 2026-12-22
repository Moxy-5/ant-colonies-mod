# Round 22, reader 3: the new changes in the land, trees, blocks and data, and small blocks nobody had read

(S = `savanna/src/main/java/com/antcolonies/savanna`, F = `framework/src/main/java/com/antcolonies`, D = `savanna/src/main/resources/data`. Reading only; nothing was run in the game. Two small scripts compared the data files with each other.)

**Read whole, as changes since round 21 (`git diff 05c180ee7 HEAD`):** S/block, S/registry, S/tree, S/worldgen, the top package, S/client, F/client; D: recipes, advancements, loot tables, tags, `compostables.json`, biome modifiers and elephant herd files, the name file. S/weather and S/bee have no changes.

**Read whole, as files:** S/block and subfolders `RockGongBlock`, `RockArtBlock`, `SaltPillarBlock`, `SaltCrustBlock`, `SaltVeinBlock`, `SeepCressBlock`, `GrottoFernBlock`, `DustDriftBlock`, `DustFill`, `LitterBlock`, `StrawTurfBlock`, `PanTracksBlock`, `BedrockPavementBlock`, `DoumPiece`, `DoumPieceBlock`, `DoumPlantBlock`, `DoumWoodBlock`, `DoumBlockEntity`, `HangingFruit`; S/registry `KopjeBlocks`, `GroundBlocks`; S/worldgen `DustDrifts`, `DustDriftFeature`, `FloodplainTreePiece`, `LandAnimalsModifier`, `LandShares`, `SavannaLands`, `KopjeCavernPiece`, `KopjeCavernPlacer`; F/block `DeepSoil`, `GardenBed`, `SoilRampBlock`, `SoilRamps`, `PlugBlock`; F/worldgen `DeepSoilFeature`; F/registry `ModDataSerializers`; S/client `SpottedHyenaModel`, `SpottedHyenaRenderer`, `CheetahModel`, `CheetahRenderer`, `ImpalaRenderer`, `DustAtFootModel`; the listed blocks' loot tables, tags, blockstates and models; `docs/plans/animal-lands.md`.

**Read in part:** S/worldgen `FloodplainTreeStructure` (40-375); S/tree `DoumShape` (268-300, 470-520, 630-712), `FigShape` (45-80, 864-925), `PalmPieces` (100-125, 308-325), `Forest`, `HeartRot`, `TreeFall` (440-480); S/animal `ImpalaEntity` (sizes only); Minecraft's `ShovelItem`, `Tool`, `Tier`, `Tiers`, `BlockBehaviour`, `DispenseItemBehavior`.

### 1 (B, proven): a shovel digs Deep Soil no faster than a bare hand, and Deep Soil lies 5 to 7 blocks thick under all the grass and dirt of the overworld
**In play:** the player digs down anywhere with an iron or diamond shovel. The dirt flies, then the shovel suddenly crawls: each block of Deep Soil takes 1.2 seconds, the same as with an empty hand, for the next 5 to 7 blocks. No other tool helps either. The same goes for the sloping floors of insects' tunnels (dirt, coarse dirt, rooted dirt, clay, mud, sand and red sand ramps).
**Where:** `F/block/DeepSoil.java:36` (hardness 0.8), `F/block/SoilRamps.java` (the seven ramps), `D/minecraft/tags/block/mineable/shovel.json` (neither is in it; the framework has no such file at all).
**Proof:** 1. A shovel is fast only on blocks in the list `mineable/shovel` (Minecraft's `ShovelItem.java:38`, `Tier.java:23`); on all others its speed is 1.0, a bare hand's (`Tool.getMiningSpeed`). 2. No file of either mod puts `deep_soil` or a `colonyframework` ramp in that list, or in a pickaxe's, axe's or hoe's. 3. Time for a block: 1.0 / 0.8 / 30 a tick = 24 ticks (`BlockBehaviour.getDestroyProgress`). Listed, an iron shovel would need 4. 4. It is laid under every dirt surface in every overworld land (`DeepSoilFeature`, `biome_modifier/deep_soil.json`), so every hole deeper than 3 or 4 blocks meets it.
**Tried to refute:** no Java code makes tags. The list's whole history in git never held Deep Soil. The savanna's own soils and their ramps are all in it, and a game test even checks that for them (`DryGroundTests.java:80`); the comment on Deep Soil says "it behaves like dirt". Not in the open bugs or the older rounds.
**Fix:** a `mineable/shovel` list in the framework with `deep_soil` and the seven ramps. Digging gets faster, as in dirt; nothing else changes. (It also stops a falling giant tree from smashing a ramp or bare Deep Soil: `TreeFall.smashes`, line 476, spares "what a shovel digs" by the same list.)

### 2 (B, the cause proven, how often an estimate): by the river, fallen fig trunks, fallen palm stems and dead fronds hang in the air where the ground steps down
**In play:** walking a river's floodplain in new land, the player comes to a dead fig or doum palm whose fallen trunk leaves the bank and floats a block or more over the lower ground or over the water; flat dead palm fronds float beside it. On the uphill side the same pieces are missing or run into the ground.
**Where:** `S/worldgen/FloodplainTreePiece.java:122-145` (`putDown`), `S/worldgen/FloodplainTreeStructure.java:322-352` (`foot`), `S/tree/FigShape.java:864-903`, `S/tree/DoumShape.java:281-289, 503-510, 630-707`
**Proof:** 1. These trees are worked out on flat ground, everything at a fixed height from the foot; a fallen fig's trunk and a fallen palm's stem lie at height 0, fronds at height 0. 2. `putDown` sets each block at foot + that height and never asks what the ground is there. 3. The foot is only checked at the trunk: five columns, one block apart for a palm and three for a fig. But a fallen fig reaches 18 blocks, a fallen palm stem 10 to 14 (the class's own numbers). 4. The floodplain is not one level: by the design it lies 1 block over the water for about 12 blocks, then 2 blocks at 16 to 24 (`docs/DESIGN.md`, savanna rivers). So a trunk lying toward the river crosses a step, or the bank itself. Where one is met: 1 palm in 8 is dead, 5 in 8 of those have stems on the ground, all of them fronds; 1 fig in 32 is a fallen one. With a grove of 2 to 5 palms about every 48 blocks I expect one such place every few hundred blocks of river; not counted.
**Tried to refute:** the frond's three tries (heights 0, 1, 2) look for a free place among the palm's own blocks, not at the land. The structure files ask for no levelling (`terrain_adaptation: none`). The dry trees do lay their logs on the real land (`TreePlacer.rest`), and a test holds them to the owner's rule that no log hangs over the ground; the floodplain trees have neither. These trees do not live on in play yet, so nothing puts it right later. Round 21's finding on leftover root steps is another matter.
**Fix:** let the pieces that lie on the ground (fallen trunk or stem, frond, sucker) follow the ground as the dry trees' logs do; or, smaller, plan a fallen tree only where the ground is level over its whole length, else pick a standing dead one. Looks only.

### 3 (C, proven): dig the ground away under a dead palm frond and it stays floating
**In play:** the player digs or levels the ground at a dead doum palm. The flat brown fronds stay hanging where the ground was. Each must be hit away by hand and gives nothing.
**Where:** `S/block/DoumPieceBlock.java` (the whole class: no rule about what it lies on), `D/antcolonies/loot_table/blocks/doum_fronds.json` (empty)
**Proof:** the class serves the crown, the nut bunch and the frond on the ground (`doum_fronds`). It has neither `canSurvive` nor `updateShape`, so a change under it does nothing.
**Tried to refute:** the other things on the same ground do drop: leaf litter, fallen fruit (`FallenFruitBlock` 70-77), the young palms. R7-31 (a cut palm keeps its crown) is known and is about the crown.
**Fix:** for the frond only: it goes when nothing firm is under it. No change to play.

### 4 (C, proven): an impala fawn still stands in a grown impala's shadow
**In play:** a new fawn, a bit over half the ewe's size, has a shadow as wide as a grown ram's, and just before it turns young adult a wider one than any grown impala's.
**Where:** `S/client/ImpalaRenderer.java:36-37`
**Proof:** the shadow is 0.45 x the animal's size / the model's share. For the fawn's model the share is 0.6 (`ImpalaEntity.java:111`) and a newborn's size is 0.6 (`impala.json`, `young_size`): 0.45, the same as a grown one. It grows to size 0.8: 0.6. The division is right for the body, whose fawn model is made small, but the shadow is not a model.
**Tried to refute:** round 21's fix (R21-71) gave the buffalo calf, lion cub and otter pup their own shadows and left the impala, whose comment says "a fawn's is a fawn's". The gemsbok and the new elephant multiply by size only and are right.
**Fix:** leave out the division. Looks only.

## Sound
- **Recipes and advancements:** 59 of each, one for one; every item and tag named exists; no two recipes clash. Compost list, leaf tables with shears, and all block and item tags name only things that exist.
- **The tree fixes** (a cut trunk counts only open places, root steps rot away, what lies on a log no longer saves it): right, and mud casts at a foot are still taken as soil.
- **The block fixes** (middle mouse button, reeds, rock pools, raisin berries, crocodile nest, dispensers with the fish bucket): right.
- **The land fixes** (boulders off burrows, oxbow and pan room, river spawners, rock pools, caverns' steps, elephant herds, the animal lands' shares): no fault found.
- **The drawing fixes** (buffalo, lion, otter shadows, mud on the unseen, insect voices, cave sunbeams): right.
- **The unread small blocks:** gong, rock art, the three salts, cress, fern, dust drift and how it meets a rock, straw turf, pan tracks, pavement: they need what they lie on, drop what they should, and have name, picture and tool. The hyena's and cheetah's models name bones and coats that exist.

## Not reached
- How often finding 2 is met: needs a count in new land.
- `CaveSunbeams`, `CaveBeamVolume` and `RemainsRenderer` were read as changes only; the elephant's model and renderer against its files was left to the elephant's reader.
- What sits deeper than the changed lines in `Forest`, `HeartRot`, `Oxbow` and `River` files was looked at only where a change touched it.
- Old worlds: judged from the code, not opened.

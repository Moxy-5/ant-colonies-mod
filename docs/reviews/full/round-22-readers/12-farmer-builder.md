# Round 22, reader 12: one player's ordinary survival week

**Files read whole.** S = `savanna/src/main/java/com/antcolonies/savanna`, F = `framework/src/main/java/com/antcolonies`.
S/tree: `Forest`, `TreeFall`, `TreeKind`. S/registry: `TreeBlocks`, `SavannaItems`, `GroundBlocks`. S/bee: `HiveHarvest`, `HiveSmoke`. S/animal: `RemainsEntity`. S/block: `hive/CavityHiveBlock`, `hive/HangingHiveBlock`, `TreeSeedlingBlock`, `DoumPlantBlock`, `RockSeedlingBlock`, `AcaciaTrunkBlock`, `AcaciaLimbBlock`, `ground/StrawTurfBlock`, `EagleNestBlock`, `ReedBlock`, `FallenFruitBlock`, `BracketFungusBlock`, `TilapiaNestBlock`, `steppe/BerryShrubBlock`, `plant/HornedMelonBlock`, `plant/WoodlandPlant`, `plant/WoodlandSeedItem`, `lily/LilyPlantItem`, `RiverSand`. F/animal: `PlayersOwn`, `RoomToBreed`, `HasLife`, `Carried`, `EggClutchBlock`, `EggClutchBlockEntity`, `AnimalLife`, `AnimalLives`, `HitChain`, `BodyPart`.

**Read in part.** S: `SavannaEvents` (nearly all); `worldgen/TreePlacer`, `worldgen/DryGroundFeature` (80-240), `worldgen/RiverBankFeature` (50-145), `worldgen/SandBanks` (the top half), `tree/acacia/AcaciaTree`, `tree/cube/CubeChop`, `block/hive/HiveBlock` (95-215), `block/SavannaMudBlock`, `block/DryGrassBlock`, `block/CrocodileNestBlock`, `block/FrogEggsBlock`, `block/bush/RaisinBushBlock`, `block/thornveld/CreepingPlantBlock`, `registry/SavannaMobCategories`, `registry/SavannaEntities`; in `animal/`: `Grazing`, `CrocodileEntity`, `GemsbokEntity`, `TilapiaEntity`, `TadpoleEntity`, `CrabEntity`, `MartialEagleEntity`, `MartialEagleChickEntity`, `LionEntity`, `AfricanElephantEntity`, `HippoEntity`, `WarthogBirths`, `KingBaboonSpiderEntity`, `InsectStock`, `TilapiaNestGoal`, `HoneyBadgerGoals`, `BullSharkEntity`; single methods in the other animals by search. F: `animal/SeekMateGoal`.

**Data.** All `minecraft/tags` lists, `compostables.json`, `furnace_fuels.json`, the recipes by name, all loot tables of blocks and animals (by script), 8 `animal_life` files, 3 damage types, the biome modifiers `no_savanna_minecraft_grass`, `no_vanilla_mobs`, `river_banks`, the savanna biomes' plant steps and spawners, `savanna_waters`, `tree_kind/umbrella_thorn_v2.json`. Minecraft's own code and data were looked up for each fact used in a proof.

### 1 (B, proven): an umbrella thorn or camel thorn chopped from the top down gives its whole trunk a second time
**In play:** the player builds a pillar of dirt beside a grown thorn tree and chops the trunk from the top down, as one does with Minecraft's big trees, putting every log in the bag. As the last wood at about 7 blocks over the ground is cut through, the tree creaks, the stub that is left tips over, and a complete fallen log lies on the ground: the whole trunk again, the part already in the bag too, ready to be chopped a second time.
**Where:** `savanna/.../tree/Forest.java:764-767` `withoutChopped` (only the drylands' trees are asked), `:1112-1141` `fellNow`, `:740` `brokenAt`, `:1740` `sawnThrough`; `tree/acacia/AcaciaTree.java:1031-1061`; `worldgen/TreePlacer.java` `growing`
**Proof:**
1. `brokenAt` looks at a thorn tree only for a chop up to 7 blocks over its foot (`up = 1 + BURIED`, BURIED = 6), and `cutThrough` / `sawnThrough` read only the foot and the layers 1 to 7. So everything over that can be taken with nothing happening, also at the next dawn.
2. The layer at 7 (or lower) with less than a fifth of its wood left makes `cutThrough` true, and `bring` calls `fellNow`.
3. `fellNow` works out the lying log from kind, seed and age alone (`TreePlacer.placed(..., FALLEN)`; its length is the tree's full trunk, `AcaciaTree.fallen`: `logLen = standH - stumpH + 0.5`), then asks `withoutChopped`, which gives a tree that does not fall by its boughs back unchanged ("another kind's shape as it is").
4. As it lands, `growing` puts every block of the log into open air whatever became of the wood it came from. The drawn fall does leave the chopped blocks out (`TreeFall.letGo`, "chopped off it before it fell"), so fall and log do not agree.
5. The log's blocks drop bleached logs, which make planks (`recipe`, since R20-25).
**Tried to refute:** R18-7 is this same fault and was fixed for the shepherd's tree, corkwood, figs, river trees, mopane and leadwood only; its text names only those. No plan says a thorn tree's log is meant to be whole.
**Fix:** before `topple`, shorten the log by the trunk layers that are gone (count the standing layers still there and leave out that share at its far end). Play changes only in that no wood comes twice.

### 2 (B, proven): breaking grass in the savanna never gives wheat seeds, so a new player there cannot start a field, bake bread or feed the chickens
**In play:** the player arrives (the game starts new worlds in this savanna) and punches grass for seeds, as everyone does on the first day. However much dry grass, tall dry grass, rose plume grass or wine grass is broken, nothing drops. The hoe works on the straw turf, but there is nothing to sow; the chickens that do live there cannot be led or bred.
**Where:** `savanna/src/main/resources/data/antcolonies/loot_table/blocks/dry_grass.json`, `tall_dry_grass.json`, `rose_plume_grass.json`, `wine_grass.json`; `savanna/src/main/resources/data/antcolonies/neoforge/biome_modifier/no_savanna_minecraft_grass.json`
**Proof:**
1. The biome modifier takes Minecraft's four grass patches out of every biome in `savanna_waters` that is not drylands; `is_savanna.json` puts all the mod's land biomes in that tag, and the four drylands biome files hold no grass patch of their own. So no Minecraft grass is laid anywhere in the savanna.
2. The mod's grasses that stand there instead have one line each in their drop lists: the grass itself, only with shears.
3. Minecraft's own `short_grass` list has a second line: wheat seeds, 1 in 8 (0.125), without shears (looked up in the 1.21.1 jar).
4. No file or class of the savanna mod names `wheat_seeds`, and it has no loot modifiers. It happens every time.
**Tried to refute:** bone meal on a Minecraft grass block still grows Minecraft's grass (`GrassBlock.performBonemeal`), which gives seeds, and grass blocks are left where the ground is not straw or bare earth: a way round, but nobody is told of it, and it needs a skeleton's bones or a full composter first. Villages are taken out on purpose, so no farm to take seeds from. Outside the savanna the usual grass stands. No plan or design note says seeds are meant to be missing.
**Fix:** the same 1 in 8 seeds line in the four grasses' drop lists. It changes play: farming works from the first day.

### 3 (C, proven): a calf born in the player's gemsbok pen vanishes when the player goes on a trip
**In play:** the player leads a gemsbok cow and a bull home on leads and fences them in. Those two stay for good, since a lead makes them the player's. Two days after they mate, a calf is born. The player walks more than 128 blocks off and comes back: the pair stands there, the calf is gone. So it goes with every calf, and the herd never grows. The same with tadpoles, crabs, snails, catfish and crocodiles hatched from animals the player led home or named.
**Where:** `savanna/src/main/java/com/antcolonies/savanna/animal/GemsbokEntity.java:793-812` (`giveBirth`), `:923` (who may go); the same gap in `block/FrogEggsBlock.java:127-147`, `block/CrocodileNestBlock.java:198-217`, `animal/CrabEntity.java:235-255`, `framework/.../animal/EggClutchBlock.java` `hatch`
**Proof:**
1. `SavannaEvents.onDespawnCheck` (234) marks an animal on a lead as kept for good (R20-28).
2. `giveBirth` makes the calf with its size, age and mother, and never asks whether the mother is kept.
3. `removeWhenFarAway` is true for a calf with no name more than 96 blocks away; the gemsbok's group goes at 128 (`SavannaMobCategories`), and Minecraft then takes it away at once (`Mob.checkDespawn`, 755). Every time, as long as the land is still ticking when the player is 128 blocks off (an ordinary setting of 10 or 12 chunks is 160 or more).
**Tried to refute:** R21-40 is the same fault and was fixed for tilapia only (`TilapiaEntity.java:480`). Impala, warthogs, buffalo, elephants and eagles are never taken away, so their young are safe. Leading or naming the calf saves it, but nobody is told.
**Fix:** at a birth, a kept mother's young is marked kept, as the tilapia's (one line in `giveBirth`; the crab's and the egg blocks' the same, the clutch remembering it). It changes play only for kept animals.

### 4 (B, proven): killing the savanna's land animals gives no experience at all
**In play:** the player hunts an impala, a buffalo or a warthog, or wins a hard fight with a lion, a crocodile or a hippo. Not one green orb comes out. Minecraft's cow gives 1 to 3 for a single kill. Since the savanna has no monsters by design, a player who lives there by hunting stays at level 0 and cannot enchant or repair with an anvil until they have mined or smelted enough.
**Where:** `savanna/src/main/java/com/antcolonies/savanna/animal/*Entity.java` (every one that `extends PathfinderMob`: elephant, buffalo, cheetah, crab, crocodile, gemsbok, hippo, honey badger, impala, tortoise, lion, eagle, monitor, otter, python, hare, snail, hyena, vulture, warthog); the one that does say a number is `BullSharkEntity.java:785`
**Proof:**
1. When a player kills something, Minecraft awards `getExperienceReward`, which starts from `getBaseExperienceReward` (`LivingEntity.java:1481`).
2. For a plain mob that is `xpReward` (`Mob.java:302-325`), which is 0 unless set. Only Minecraft's own `Animal` and `WaterAnimal` classes give 1 to 3 (`Animal.java:126`, `WaterAnimal.java:32`).
3. These twenty are built on `PathfinderMob`, not on `Animal`, and a search of the whole animal folder finds the number set only in the bull shark. So it is 0 every time. The fish and the bullfrog, which are built on Minecraft's animal classes, do give it.
**Tried to refute:** no plan, design note or earlier review says the land animals are meant to give none, and the shark was given its own on purpose, so it was thought of there and missed elsewhere. Ores, furnaces and fishing still give experience.
**Fix:** one shared line for the mod's animals (1 to 3 for a grazer or a small one, about 5 for a lion, crocodile or hippo; none for the young). It changes play only by the orbs.

### 5 (C, proven): an eagle chick the player has named loses its name when it leaves the nest, and later vanishes
**In play:** the player climbs to an eagle's nest and gives the chick a name tag. When it is grown enough to fly, a young eagle with no name stands in its place. Some days later that one flies off and is gone for good, though a named animal is kept for ever everywhere else in Minecraft.
**Where:** `savanna/src/main/java/com/antcolonies/savanna/animal/MartialEagleEntity.java:773-791` (`fledge`), `:375` and `:420` (a leaving one is taken out of the world)
**Proof:**
1. A grown chick is swapped for a new animal (`MartialEagleChickEntity.grew` calls `fledge`, which ends in `chick.discard()`). The new one is given its place, sex, nest and home, and nothing else: no name, no lead.
2. After its days at home it is marked as leaving. A leaving eagle is removed as soon as no player is near enough to see it, and is not let back in after a load. Neither place asks whether it has a name, so naming the young eagle again does not save it either.
3. It happens every time.
**Tried to refute:** R21-39 was this same fault for the tadpole that becomes a frog, and is fixed there only (`TadpoleEntity.java:220-233`). That unnamed eaglets leave is meant (so they do not pile up).
**Fix:** hand the name over in `fledge`, and let a named or leashed one stay round its nest instead of leaving. It changes play only for eagles a player has named.

### 6 (C, proven): the savanna's food plants cannot be planted on hoed soil, and bone meal does nothing to them
**In play:** the player hoes a bed beside water, as for any crop, and tries to sow what the savanna gave: tsamma melon or horned melon seeds, raisin berries, natal plum or kei apple seeds. Nothing happens on the hoed soil. Set on plain dirt they do take, but bone meal on them does nothing at all, and a horned melon needs about 12 days to its first fruit. Minecraft's own seeds want hoed soil, its sweet berries take it too, and both answer to bone meal.
**Where:** `savanna/src/main/java/com/antcolonies/savanna/block/plant/HornedMelonBlock.java:98`, `WoodlandBushBlock.java:101`, `WoodlandFlowerBlock.java:98`, `block/bush/RaisinBushBlock.java:132`, `block/thornveld/CreepingPlantBlock.java:98`; `block/plant/WoodlandSeedItem.java:37`
**Proof:**
1. Each of these asks only whether the block under it is in Minecraft's `dirt` group (the tsamma also `sand`). Farmland is not in that group (looked up in the 1.21.1 jar), and the mod's addition to the group does not add it.
2. Minecraft's own bushes and berries ask for that group or farmland (`BushBlock.java:22-24`).
3. Only the grasses, algae, mushrooms and fig and doum fruit answer to bone meal; none of the five classes above does, and the one bone meal event in the mod is for trees. It happens every time.
**Tried to refute:** the seed item's note says "on grass or dirt like a sapling", so plain dirt is meant to work; nothing says hoed soil is meant to be refused, and Minecraft's saplings take it too. No message tells the player why it fails.
**Fix:** let the soil questions also take farmland (one word in each), and let bone meal move a young plant on a stage. It changes play in the player's garden only.

### 7 (B, proven): a hit on the head or rump of the big animals loses the jump hit's bonus, the knockback and every fire or potion effect
**In play:** a lion comes at the player head on. The player jumps and strikes, as everyone does for a critical hit: no stars, no extra half of damage. A sprinting hit or a Knockback sword does not push it back, a Fire Aspect sword does not set it alight. From afar a Flame bow, a Punch bow and arrows of poison or slowness only do the plain arrow's damage. Strike the same lion in the flank and all of it works. The same goes for the buffalo, crocodile, hippo, monitor, python, otter, catfish and bull shark.
**Where:** `framework/src/main/java/com/antcolonies/animal/BodyPart.java:63-65` (`hurt`); the boxes are set up in `HitChain`, used by the nine animals above (`savanna/.../animal/LionEntity.java:302-307` and the like)
**Proof:**
1. These animals have a small box at their middle and extra boxes along the body: a lion's head box is 1.6 blocks ahead of its middle, so whoever faces it hits that box first.
2. Such a box is not a living creature to Minecraft. `Player.attack` allows a critical hit only when the thing struck is one (`Player.java:1259`), gives the push to the box instead of the animal (`:1294-1305`), and hands the after-hit enchantments the box (`:1381`).
3. An arrow sets fire to the box (`AbstractArrow.java:393`) and gives its push, its potion and its enchantments only to a living creature (`:401-411`).
4. `BodyPart.hurt` passes on the damage alone; nothing in either mod passes on the rest. It happens at every such hit.
**Tried to refute:** Minecraft's Ender Dragon has the same limits, since it is built the same way, but nobody expects a dragon to be pushed or burned. The plain push of any hit does reach the animal, since the damage does. Sharpness, Power and looting work. A sweeping sword finds the animal itself as a second target, but that hit falls into the moment it cannot be hurt again.
**Fix:** when a player's swing lands on a body box, let the attack go to the animal instead (the attack event, one place); for arrows, hand the hit on to the animal in the same way (the projectile hit event). It makes these fights a little easier, as the player expects them.

### 8 (B, proven): the savanna rivers' sand is no sand to Minecraft: it makes no glass, and there is no real sand to see at those rivers
**In play:** the player building a house goes to the river for windows. The bends have wide beaches of red, golden or pale river sand. A stack of it goes in the furnace: nothing. It makes no concrete powder and no TNT either. Real sand, which Minecraft lays in the beds of its own savanna rivers, is nowhere to be seen, and no clay on the bed either: the bed is silt from bank to bank. The player has to walk to a beach or another land for the first window.
**Where:** `savanna/src/main/resources/data/minecraft/tags/item/` (no `sand.json`, no `smelts_to_glass.json`); `savanna/src/main/resources/data/antcolonies/recipe/` (nothing takes river sand); `savanna/src/main/java/com/antcolonies/savanna/block/RiverSand.java:44-52`; `worldgen/RiverBankFeature.java:104-122` (`silt`)
**Proof:**
1. Minecraft's glass recipe takes only what is in its item tag `smelts_to_glass`: sand and red sand. No data file of either mod adds to that tag, or to the `sand` tags; the twelve river sand blocks appear only in loot, digging and plant-ground lists.
2. The river sand drops itself (`loot_table/blocks/golden_river_sand.json`), so the player holds something that no recipe takes.
3. `silt` turns every soft bed block under sea-level water of the savanna waters into silt or river sand in the step `local_modifications` (`biome_modifier/river_banks.json`). Minecraft's sand and clay patches come three steps later or more (`underground_ores`) and replace only dirt and grass (`disk_sand`) or dirt and clay (`disk_clay`).
Every time, in every savanna river.
**Tried to refute:** the patches still reach up to two blocks under the bed, so some sand and clay lie hidden below the silt, and pools above sea level can have sand; a player would have to know to dig there. `docs/plans/sand-banks.md` says nothing about glass either way, and earlier reviews did not name it.
**Fix:** put the dry, wet and rippled river sands and the slides in the item tag `smelts_to_glass`; if wished, a recipe that turns river sand into Minecraft's sand, for TNT and concrete. Not the block tag `sand`: that would change where plants and animals stand. Changes play only by making it work.

### 9 (C, proven): the deadwood flats' "age and thirst" also kills the gemsbok in the player's own pen
**In play:** the player lives on the deadwood flats and has led four or more grown gemsbok into a fenced yard. On about every second morning one lies dead in it for no reason to be seen, though nothing got in, until the herd is down to three. A name tag spares an animal, but nobody tells the player that.
**Where:** `savanna/src/main/java/com/antcolonies/savanna/animal/GemsbokEntity.java:816-835` (`toll`), `:842-850` (`weakest`)
**Proof:** once a morning the herd's leader draws a chance and picks the oldest grown one that is calm, under open sky and has no name (`:847-849`); a leash or having been led (what R21-40 made the sign of a player's animal) is not asked. It is then hurt by the greatest number there is (`:832`). It happens only in that one land, and only to herds of `TOLL_HERD` grown ones or more.
**Tried to refute:** the toll itself is planned, for wild herds, so that vultures have food; the plan's own spared list (leader, hidden calf, named) shows a player's named animal was thought of. A roof over the pen spares them too.
**Fix:** leave out of `weakest` any animal kept by a player (the same question the despawning asks). No change for wild herds.

## Sound

- **Name tags and leads:** an animal on a lead is marked as kept, a named one too; the mod's own right clicks come after Minecraft's.
- **Fish in a bucket:** a tilapia keeps its life and eggs; the fry in its mouth are let out, not doubled. Carried young come back whole.
- **Held by a crocodile:** the player cannot step off, but hitting it frees him, and so do its death, another world, creative and logging out; shield and armour count against every animal's bite (ordinary mob attacks, no damage type skips armour).
- **Plain damage on a body box** reaches the animal once, a right click too, and the boxes are never saved (what does not reach it is finding 7).
- **Breaking and picking blocks:** no loot table gives twice; impala lily, raisin bush, horned melon, tsamma and berry shrub give their fruit once, picked or broken.
- **A hive from the keeper's side:** shears and bottle take only what the store holds; a take the hive refuses costs no bottle and no wear; an old comb gives its wax once; smoke under a hanging comb follows Minecraft's rule, and before a hollow it is a fire within three blocks of its slit; a closed hollow opens at the first break and its page stays.
- **Mud:** sinks a player at most half a block and lifts what stands in it when it firms; no trap.
- **Animals changing blocks** (grazing, hippo, honey badger, elephant) ask the game rule for mobs' changes; elephants push over only young acacias with no hole and no eagle.
- **Carcasses** give nothing by design and rot away. Pistons break or stop at the helper blocks as each block says.
- Round 21's fixes for the composter, dispenser, boats, buckets and raisin planting are in place.

## Not reached

- Animals in a minecart, and through a Nether portal and back, animal by animal; boats only by search, not walked for each animal.
- Hoppers and comparators on the mod's few blocks that hold something (`SeedPileBlock`, `EggClutchBlock`), and `F/block`.
- The hive's anger, moving out and swarming seen from the keeper (`HiveDefence`, `HiveLife`, `HiveSwarming`).
- Fishing with a rod in the savanna's rivers, beyond seeing that the mod adds nothing to it.
- Animals that dig (spider, badger) right beside or under a house.
- The fig's and doum's fall piece by piece; stripping logs with an axe.

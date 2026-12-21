# Round 21, reader 5: bullfrog, tadpole, crab, snail, fly cloud, remains

Short names: `S` = `savanna/src/main/java/com/antcolonies/savanna`, `F` = `framework/src/main/java/com/antcolonies`,
`D` = `savanna/src/main/resources/data/antcolonies`, `MC` = Minecraft's own code.

**Read whole:** `S/animal/`: `BullfrogEntity`, `BullfrogGoals`, `BullfrogMoveControl`, `TadpoleEntity`, `TadpoleGrazeGoal`,
`CrabEntity`, `CrabPickGoal`, `CrabThreatGoal`, `SnailEntity`, `SnailGrazeGoal`, `SnailHideGoal`, `SnailLayGoal`,
`FlyCloudEntity`, `RemainsEntity`, `DungPickGoal`, `RiverBed`, `RiverCover`, `GivenUp`, `EggMeals`, `GrazeAlgaeGoal`;
`S/block/`: `FrogEggsBlock`, `SnailEggsBlock`, `CatfishEggsBlock`, `CrabShellBlock`, `AlgaeBlock`, `CrocDroppingsBlock`;
`S/worldgen/`: `RiverAlgaeFeature`, `RiverRemainsFeature`, `RiverZones`, `PanSites`; `S/client/`: `CrabRenderer`,
`CrabModel`, `SnailRenderer`, `TadpoleRenderer`; `F/animal/`: `AnimalLife`, `SeekMateGoal`, `RoomToBreed`,
`GuardPlaceGoal`, `EggClutchBlock`, `EggClutchBlockEntity`, `ClutchClock`, `GoExactly`; `D/animal_life/`: bullfrog, crab,
snail, catfish, tilapia; `D/neoforge/biome_modifier/`: the bullfrog, tadpole, crab, snail, fly cloud, tilapia, catfish
spawn files, `river_algae`, `savanna_pans`; `algae` loot table; `docs/reviews/full/round-10-river-small-life.md`.

**Read in part:** `S/block/ScrapsBlock` (to 220), `HippoGrassBlock` (from 60), `S/worldgen/PanFeature` (60-420),
`OxbowFeature` (`holdWater`), `S/animal/SmallCreature` (620-1184; none of my animals use it), `HippoEntity` (its dung,
722-800), `OtterEntity` and `MonitorEntity` (what they hunt), `S/client/BullfrogRenderer` (40-260), `FlyCloudRenderer`
(40-215), `SavannaEvents` (spawn rules, leads, creative list), `SavannaBlocks`, `SavannaEntities`, `LifeNumbers`, the
language file, plans `prey-fish-and-frogs.md`, `river-tie-up.md`, `oxbows-and-pans.md`, `LIVING-THINGS.md`,
`OPEN-BUGS.md`; MC `AgeableMob`, `Tadpole`, `LivingEntity`, `EntityGetter`, `BlockItem`, `NaturalSpawner`.

### 1 (B, proven): Snails almost never breed in the waters that suit them best, because the world's own spawning fills them past the number at which breeding stops
**In play:** In a pan or an oxbow you see grown snails and hardly ever pink egg patches or baby snails. An egg patch laid
earlier waits and then turns to empty shells. The user's wish ("breeding refills") does not happen for snails; new
snails simply appear grown. The crab is on the edge of the same thing.
**Where:** `S/worldgen/RiverZones.java:172-180` (the spawner's half), `D/animal_life/snail.json` (`local_limit` 10),
`F/animal/SeekMateGoal.java:52` and `F/animal/EggClutchBlock.java:57-67` (breeding and hatching stop at that limit).
**Proof:** The spawner stops at: zone share x 0.5 x the group's 24. For the snail (share 1 in near and mid river, oxbow
and pan) that is 12 snails within 64 blocks. Breeding asks for fewer than 10 within 48 blocks, hatching the same. A pan is
17 to 24 blocks across, so all 12 are inside the 48. In a pan crabs do not live, so nothing else takes the group's room.
12 is over 10: no mate is looked for and no egg hatches; after 10 days the clutch is shells. When a snail dies, the
spawner's 12 lets it put a grown one back at once. The crab: the spawner stops at 12 (mid and far river), breeding also at
12, so it is blocked whenever they all lie within 48 blocks. This is a half fix of R10-1: the "half" was taken of the
group's cap and not of the kind's own breeding limit. The catfish (another reader's animal) has the same root, by the
numbers more strongly: spawner about 23, breeding limit 6.
**Tried to refute:** On a long river the snails lie spread over up to 128 blocks, so some stretches have fewer than 10
and breeding does happen there; the still waters have no such room. Between a death and a new spawn there can be a short
gap, but it must fall from 12 to 9 first. The frog (2 against 4) and the tilapia (about 23 against 30) are fine. The game
test `theSpawnerLeavesHalfOfABreedingKindsCountToBreeding` compares only with the group's cap, so it cannot see this.
**Fix:** in `mostBySpawner`, for a kind that breeds, also stop at half of its life file's local limit (snail 5, crab 6,
catfish 3; frog stays 2). It changes play: fewer grown snails, crabs and catfish appear from nothing, and eggs and young
are seen instead. The owner should be told, as the river may look a little emptier at first.

### 2 (B, proven): Tadpole schools do not appear by themselves in pans that lie more than 6 blocks over the sea
**In play:** Most pans on the open plain have snails, frogs and flies but no black tadpole schools, unless frogs there
laid eggs that lived. The algae -> tadpole -> frog link is missing exactly where bullfrogs are at home.
**Where:** `S/animal/TadpoleEntity.java:331` (`sea + 6`); compare `RiverZones.HIGHEST_POOL` = 24 used by
`BullfrogEntity.java:581`, `RiverBed.java:55` and `FlyCloudEntity.java:386`.
**Proof:** The frog, snail and fly rules were raised to 24 over sea level on 2026-11-22 for the pans on the plain. The
tadpole's rule was written the day after with the river's old number, 6. Its own comment says it spawns in "the savanna's
pans, oxbows and river edges". A pan lies at the plain's own ground with no upper limit (`PanFeature.java:126`); in the
owner's last game log the two dried pans that name their height lie at 71, which is 8 over the sea, so water there would
be refused.
**Tried to refute:** The plan's line for pans names "snails, bullfrogs and fly clouds only", but it is one day older than
the tadpole, and the tadpole is not in the table of zone shares, so no rule keeps it out of low pans: they do get
schools, high ones do not. If "no schools in pans" was meant, low pans are wrong instead. Frogs' own eggs still give
tadpoles anywhere.
**Fix:** use `HIGHEST_POOL` in the tadpole's rule. It changes play a little: schools in all pans. (The barbs' 6 is right
as it is: no barbs live in pans.)

### 3 (C, proven): An otter, a monitor lizard and a crab kill crabs, snails and frogs the player has named
**In play:** You put a name tag on a pet snail, crab or bullfrog; it is gone some time later, eaten.
**Where:** `S/animal/CrabPickGoal.java:344-346` and `190` (crab takes any snail), `S/animal/MonitorEntity.java:1416`
(spares a named frog, not a named crab or snail), `S/animal/OtterEntity.java:1137, 1641` (no question about names at all:
crabs, frogs, barbs and tilapia).
**Proof:** These three lists of prey have no check for a name. The bullfrog (`BullfrogGoals.java:289-297`), the crocodile,
the catfish and the giant water bug all have it, for the same animals. A crab's catch removes the snail on the spot.
**Tried to refute:** Looked for a check in the damage or in a shared place: `hasCustomName` does not appear in
`OtterEntity` or `CrabPickGoal`, and in `MonitorEntity` only for the frog. Related to R20-50 (python), but other animals.
**Fix:** the same "not named" question in these three places (and for the crab also "not held by another animal").
Changes nothing for wild animals.

### 4 (C, proven): A fly cloud stops the player from placing a block where it hangs
**In play:** At a bank or a pan you click to place a block at about head height and nothing happens, with only a few flies
there. A step aside or a moment later it works.
**Where:** `S/animal/FlyCloudEntity.java:106-115` (the constructor), size 0.6 by 0.6 in `S/registry/SavannaEntities.java:157`.
**Proof:** Minecraft marks every living creature as one that blocks building (MC `LivingEntity:279`) and refuses a block
where such a creature's box is (MC `EntityGetter.isUnobstructed`, asked by `BlockItem.canPlace`). The cloud is passed
through by everything (`noPhysics`), but that mark is never taken off; the word `blocksBuilding` is nowhere in the mod. Up
to 18 clouds hang 1.7 to 3 blocks up along the water.
**Tried to refute:** Being passed through does not matter for this check; it looks only at the mark and the box. Blocks
without a solid shape (torches, plants) are not affected.
**Fix:** `blocksBuilding = false` in the cloud's constructor. Play is otherwise the same.

### 5 (C, proven): About 1 in 20 of the second frogs of a spawned pair is a hidden Minecraft "baby" for its first 20 minutes
**In play:** It looks like any grown frog, but its body for hitting and bumping is half size (arrows and swords pass
through its outer half), and killing it gives no experience.
**Where:** `S/animal/BullfrogEntity.java:555-557`; `D/neoforge/biome_modifier/bullfrog_spawns.json` (pairs).
**Proof:** The frog hands on to Minecraft's own first set-up, which makes every later animal of a group a baby with a 5 in
100 chance (MC `AgeableMob:35-37`); a baby has half the box (MC `LivingEntity:548-549, 3428`). The mod's own life kit says
"grown" for the same frog, and nothing in the mod looks at or undoes Minecraft's mark. The frog is the only one of these
animals built on Minecraft's farm-animal class.
**Tried to refute:** Searched the mod for `isBaby`, `setAge` on frogs and the group data: nothing. The drawing uses only
the mod's own size, so it cannot be seen by eye.
**Fix:** `setAge(0)` right after Minecraft's set-up. Does not change how the game plays.

### 6 (C, proven): A named tadpole loses its name when it becomes a froglet, or simply vanishes
**In play:** You name a tadpole. At the end of its third day it is a nameless froglet, or, with 4 bullfrogs near, it is
gone. A tadpole held on to with a name tag is the only kind a player would miss.
**Where:** `S/animal/TadpoleEntity.java:217-234`.
**Proof:** Only the "keep it" mark is copied to the froglet, not the name; and `discard()` runs whether or not there was
room for a frog. Minecraft's own tadpole copies its name (MC `Tadpole.java:238-241`).
**Tried to refute:** The "most do not make it" rule is meant for wild ones and stays; nothing excepts a named one. The
nameless froglet is still marked as kept, so it does not fade, but frogs, crocodiles and others now eat it.
**Fix:** copy the name; let a named or kept tadpole become a froglet even without room. No change for wild ones.

## Sound

- **The round 10 fixes hold:** a frog can no longer be left hanging with no gravity (`BullfrogEntity:468-476`); the tadpole
  keeps its age to itself and tells players only of its legs; crabs, snails and catfish grow up and breed again (their
  clocks run in one place); a crab's meal counts after one bite; a crab rests a minute after 20 seconds of threatening;
  routes are asked for at most twice a second.
- **The round 20 fixes hold:** food out of reach is left out for a while (crab, snail, frog, tilapia); an animal on a lead
  is kept from then on, for the frog, crab and snail too, as the check runs before the removal; a guarding frog does not
  load land.
- **Numbers over 100 days:** nothing runs away. Every birth is held to the kind's local limit when mating and again when
  hatching or letting go of young. Nothing dies out near a player, as the world refills. Algae spreads only in savanna
  waters and to 8 mats in 5 by 5. Shells, scraps, droppings, remains, old clutches all fade.
- **Save and load:** eggs, growing up, a father's school, a dug-in frog, babies on a mother crab, a climb cut off
  half-way, an eaten snail all come back right or put themselves right in a tick.
- **Dry pans:** pans dry only when land is made; no water dries during play. A frog whose water the player takes away
  walks about and does not freeze or search heavily.
- **Buckets:** a water bucket does nothing to a tadpole, on purpose. Eggs and algae broken or replaced leave water, not a
  hole. Algae needs shears or silk touch, as in its loot table.
- **Data:** every animal, egg and block of the slice has its name, item picture and spawn egg.
- **Drawing:** the crab's four looks, the frog's tongue and its fly, the shadow sizes: nothing found by reading.

## Not reached

- `BullfrogEntity.bankAhead` (290-316) does not check the spot where the climb ends, 0.4 past the one it checks. A straight
  climb always ends in the checked block; a slanted one past a corner might end in a wall. Not proven, so not a finding.
- `S/client/FlySwarm` and the last part of `BullfrogRenderer` (after 260); `RemainsRenderer`; `RiverPlantsFeature`,
  `RiverMudFeature`, `RiverBankFeature`, the rest of `OxbowFeature`; the animation and model files themselves.
- Nothing was run: the counts in finding 1 are worked out from the numbers, not measured in a world.

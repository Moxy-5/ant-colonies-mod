Read: the death's-head hawk moth, the giant water bug, their shared body (`SmallCreature`), `LightSense`, the shared flight planner `HoverFlight` and the renderers. Read in the code only; nothing was run, so no cost below is measured. S = `savanna/src/main/java/com/antcolonies/savanna`.

### 1 (B, path proven, size of the hitch likely): a flight with no way there costs a full route search, up to 12 in one tick, and some are asked again every few seconds
**In play:** short server hitches near a lit house at night, and in woodland at 4:30 each morning.
**Where:** `S/animal/HoverFlight.java:89, 366-411`; `S/animal/DeathsHeadHawkMothEntity.java:1538` (`toLight`), `:1049` (`goHole`), `:522` (`perched`); `S/animal/GiantWaterBugEntity.java:1051` (`nightFlight`), `:674` (`hanging`), `:1622` (`stalkTo`).
**Proof:** a search that finds no way looks at 4,000 cells, 26 neighbours each with their corner cells. This repo measured one failed vanilla search at about 20 ms (`round-02-legs.md:51`); I expect the same order here.
- Lamp behind a window: block light passes glass and `LightSense.find` climbs it to the lamp. `toLight` then tries 8 start points round it, each with its own search, all in one tick (once a night per moth and lamp: `done.add` comes first).
- Dawn: `outNow()` ends for every moth at the same tick (22500). Each one perched calls `goHole`, up to 3 searches; with the cap of 4 moths that is up to 12 in one tick. BUGS 639 found these flights usually fail in woodland; it does not name the cost.
- Water bug: `nightFlight` runs every 100 ticks from 20:00 to 2:00. When `leaveWater` fails, neither `leftOn` nor anything else is set, so the same shut-in lamp is searched for again, about 60 times a night for each bug.
- Water bug, rarer: slow prey within 3 blocks in water it cannot reach is searched for every 10 ticks (`hanging`, `stalkTo`).
**Fix:** `toLight` stops after its first failed search; the water bug remembers a lamp or prey it found no way to (for the night, or a minute); moths look for a hole at a moment of their own within a minute of dawn. No change in looks.

### 2 (B, proven): a moth that cannot reach the nearest open flower never tries any other food
**In play:** in woodland, or by a flower behind glass, moths wander and do not feed at the fruit bushes or acacias right beside them; each try also costs a search (finding 1).
**Where:** `S/animal/DeathsHeadHawkMothEntity.java:1264` (`toFood`), `:1313` (`lily`), `:693` (`next`), `:1517` (`remember`).
**Proof:** `toFood` takes the nearest flower with nectar within 48 blocks and looks at fruit and sap only when there is none. When `fly` finds no way it sets `food = null` and returns false; `remember` is called only in `afterFood`, so the flower is not passed over. `next` then roams 8 to 16 blocks, hovers 10 to 30 ticks and asks for the same flower again. It ends only if roaming brings it to a clear way or the flower closes or empties. BUGS 639 says long flights fail among trees, flowers included, but not that this blocks the other foods.
**Fix:** on a failed flight call `remember(f.block)`, then try fruit, then sap. Moths feed more often in woodland; nothing else changes.

### 3 (B, proven): a moth resting on a trunk stays hanging in the air when the trunk is cut
**In play:** chop or fell a tree with a moth on it by day, from more than 1.5 blocks off: the moth clings to nothing until dusk. A block put in its place leaves it inside the block.
**Where:** `S/animal/DeathsHeadHawkMothEntity.java:522` (`perched`), `:2023` (`watch`).
**Proof:** `perched` sets it on `perch.at` every tick and checks that the block is still there only for a tree hole (`inHole`, `holeKind`). `perch.on` is never read again for bark, a wall or the ground. By day `phaseFor` only runs out after its dusk. `watch` reacts only to a player within 1.5 blocks (0.8 crouching). It has no physics and no gravity, and vanilla's `isInWall` is false without physics (`Entity.java:1991`), so it neither falls nor is hurt. The perch is saved, so a reload keeps it there.
**Fix:** in `perched`, every 10 ticks or so when the land is ready: if `perch.on` no longer holds it (for a face, `facePerch` gives null; for the ground, no top there), fly off as from a broken hole.

### 4 (C, proven): a water bug whose water is taken away hangs in the air for good
**In play:** drain or fill the water where one hangs: it stays there in the air or inside the block until it is killed or the player goes 64 blocks away.
**Where:** `S/animal/GiantWaterBugEntity.java:674` (`hanging`), `:596` (`goToSpot`).
**Proof:** `hanging` sets it on `hang.at` every tick and never asks `wet()`. After 3 hungry minutes `goToSpot(level, hang, ..)` finds no spot, and with `from` not null it just hangs on. `nightFlight` fails with no top water. `watch` counts only players standing in water. The spot is saved, and `startHang` puts it back on load. A hit does not free it when no water is near: `flee` finds no bed to dart to, and `goToSpot` starts a hang where it is.
**Fix:** in `hanging`, every 10 ticks or so: `if (!wet()) settleWhereItIs(level)`, which already drops it onto land. No change otherwise.

### 5 (C, proven): setting the clock back stops the "once a night" things
**In play:** after `/time set night` in an older world, water bugs that have flown before may not go to lights again for many nights. Setting the same night again and again gives a moth one hive visit and one turn round each lamp in all.
**Where:** `S/animal/GiantWaterBugEntity.java:1051` (`nightFlight`); `S/animal/DeathsHeadHawkMothEntity.java:1690` (`toHive`), `:1528` (`lightsTonight`).
**Proof:** the night's number is `getDayTime() / 24000` (`Colony.dayTimeAt`), and `/time set` puts it back to 0. The bug needs `tonight - leftOn >= 4`; with `leftOn` 30 and tonight 0 that is false until night 34. `leftOn` and `raidNight` are saved. The moth compares for equality only, so it is stuck only while the number stays the same. `/time add` and sleeping are fine.
**Fix:** bug: treat `leftOn > tonight` as long ago. The moth can stay as it is. Mostly matters when testing with `/time set`.

## Checked and sound
- **No breeding, on purpose:** neither has eggs, larvae or brood (`breeds: false` in both `animal_life` files; the plans leave them for later). Numbers come from the spawner alone: own groups, cap 4 moths and 2 bugs round a player, removed past 64 blocks. They cannot pile up near a player or die out. With those caps "dozens" happens only with spawn eggs.
- **Spawn rules:** the drawn heights can meet both rules (the moth's 1 block over the ground through grass, slopes and trees). The custom groups never spawn in world making (vanilla uses only the creature group there), so `getLevel()` in `canSpawn` is not reached from a worldgen thread.
- **`removeWhenFarAway`** compares squared distances, as vanilla passes them.
- **Prey held by the bug:** saved as its rider with the meal's time; let go with its will and harm restored when the bug is hit or dies; discarded or freed when the bug is removed; left alone on chunk unload.
- **Searches in unloaded land:** the moth's look round reads only finished chunks; holes, hives, water, grounds and flight cells ask `LandReady` first. The few reads without it are at most a block or so past checked land, or of places seen up to 20 s ago; with both animals removed past 64 blocks I found no ordinary case that reaches unloaded land.
- **Tree holes:** claim, two moths at one hole, bees moving in, a broken hole and save and reload all have an answer.
- **Loops and random bounds:** all have an end; none can be 0.
- **Client:** the renderers handle a missing prey, hold or bone; no client class is used from the entities.
- **Spectators and creative:** spectators are ignored by both; creative players are never hurt.

## Read in full
`SmallCreature`, `DeathsHeadHawkMothEntity`, `GiantWaterBugEntity`, `LightSense`, `HoverFlight` (from line 45), `SmallCreatureModel`, `SmallCreatureRenderer`, `DeathsHeadHawkMothRenderer`, `GiantWaterBugRenderer`; also `LandReady`, `GoExactly`, `SavannaMobCategories`, both spawn files and both `animal_life` files. In part: `SavannaEvents`, `SavannaEntities`, `RiverZones`.

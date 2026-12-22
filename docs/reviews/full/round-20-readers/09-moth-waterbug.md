Read (code only, nothing was run): the death's-head hawk moth, the giant water bug, `SmallCreature`, `HoverFlight`, `LightSense`, `InsectStock`, `BushClimb`, their four drawing classes, both spawn files, both `animal_life` files, their groups, names and eggs, and the parts of the plans about these two animals. S = `savanna/src/main/java/com/antcolonies/savanna`; MOTH = `S/animal/DeathsHeadHawkMothEntity.java`; BUG = `S/animal/GiantWaterBugEntity.java`. Every finding below is about the moth; I found nothing new in the water bug.

### 1 (B, proven): a moth caught over open water by rain, or by the morning, hangs in the air on one spot until the rain or the day is over
**In play:** by a broad river on a rainy night, moths that wander out over the water stop there one by one and hover on the spot for the whole rain. One that is out over open water at 4:30 in the morning, with no tree near, hovers there all day. The plan says it rests on the nearest perch in rain and goes to a roost at dawn.

**Where:** MOTH:512 (`outNow`), :740-748 (`next`), :867-895 (`goRoost`, `restNear`), :712-737 (`hold`, `holding`), :787-797 (`roam`).

**Proof:**
- How it gets there: `roam` picks a point 8 to 16 blocks off, any way, and counts water as ground (`HoverFlight.ground`, :202-209), so its hops may end over water. Rivers here are 20 to 66 blocks wide (`S/worldgen/RiverBends.java:13`).
- In rain at night: `outNow()` is false, so `next` calls `restNear` (743). That looks for bark within 12 blocks (881) and for ground or a plant's top within 6 (885); `levelPerch` skips a column topped by water (972). With neither, and not sitting, it calls `hold(30)` (894).
- 30 ticks later `holding` calls `next` again (734), with the same answer. Nothing in this circle moves it: `roam` is reached only when `outNow()` is true (757).
- At dawn it is the same circle through `goRoost` (745): a tree hole it can fly to, bark within 32, else `restNear`. It lasts until its dusk.
- In the mod's lands rain falls only over the rivers: `savanna_river` and `steppe_river` have `has_precipitation: true`, the six land biomes `false`, and `Level.isRainingAt` (Level.java:1087) asks the biome. So a moth over land flies on in the rain, and each hop that ends over the river's open middle holds it there: they collect.
- By day there is a cost too: every 30 ticks it may try up to 3 tree holes within 128 blocks (`goHole`, 1096-1111). One failed search was measured at 7 to 11 ms (R16-4). The R16-4 fix spread this only for moths that sit.

**Tried to refute:** `watch` acts only on a sitting moth (2074); a hit does move it (2162); hippo grass mats and lotus pads do count as perches, so it needs open water round it. Flights already under way are not cut by rain, so only the ends of hops matter. How many moths are caught in one rain I did not measure.

**Fix:** in `restNear`, when nothing is found and it is in the air, fly on a hop (`roam`) instead of `hold`, best toward the nearest column that is not water. It then comes to a bank after a few hops. Changes play only in this case.

### 2 (C, proven): a moth goes on circling a lamp that has been taken away
**In play:** a moth circles your torch or lantern. Break it or carry it off: the moth goes on flying round the empty spot for up to 2 minutes, then rests 2 to 4 minutes beside where it was.

**Where:** MOTH:660-665 (`flying`), :1617-1628 (`startCircle`), :1643-1673 (`loop`), :1676-1688 (`endCircle`).

**Proof:** the light is looked at once, when it is sensed (1588). After that `light` is only a place: `loop` asks whether it is null (1644) and plans round it; `flying` ends the circling only when its time is up (1200 to 2400 ticks) or no loop has room. Nobody reads the block again. A light broken while the moth is still on its way to it is circled the same way (706, 1617).

**Tried to refute:** `light` is cleared only in `flyFrom` (a hit) and `endCircle`; no block event reaches the moth. The water bug does check its light (`LightSense.shines`, BUG:1327), and its plan names "its light broken or out", so the moth's missing check looks like an oversight.

**Fix:** in `flying`, before the next loop (660), and in `startCircle`: if `LightSense.shines(level, light)` is false (and the land is ready), set `light = null` and `hold`, so it goes on with its night. No other change.

### 3 (C, proven): hit while it crawls into or out of a hive, a moth walks on the spot there for good
**In play:** a moth is crawling in among a comb's bees or over a hollow's sill, and you punch it once, or your sword's sweep touches it as you fight the bees. If it lives, it stays there with its legs walking, day and night. It does not squeak, fly off or react to you.

**Where:** MOTH:2138-2155 (`hurtBy`), :532-546 (`perched`).

**Proof:**
- Crawling, its doing is `WALK` (`startCrawl` 1876, `walk` 1886, `nextLeg` 1910).
- `hurtBy` in that phase ends the raid and calls `setPhase(PERCHED, 1)` (2146) but leaves the doing at `WALK`. Then `doing() == CALM` is false (2149), so it only notes `alarmFrom` and returns.
- `perched` returns at once for any doing that is not calm (544), before its alarm, its perch check and its dusk. The clip `walk` loops in the animation file, so `SmallCreature.tick` (768) never ends it. `watch` wants calm too (2074).
- It has 3 health; a bare hand or a plain sweep does about 1, so it can live through it.
- The time it can happen: about 3 s on a comb (0.2 blocks at 0.061 a second), about 4 s in and 3 s out at a hollow, once a night for each moth. So it is rare.

**Tried to refute:** a second hit takes the same path; a hit on its way into its own day hole has its own branch (2132) and is right; a hit while it sits among the bees is right (its doing is calm). Only loading the world again (it is saved as sitting, and loads calm), its death, or leaving it 64 blocks behind frees it.

**Fix:** `setDoing(CALM)` beside line 2146. It then squeaks and flies off, as from any perch.

### 4 (C, proven): break the hive a moth is in, and the moth stays in the empty air for up to a minute
**In play:** at night you break a wild comb with a moth on it: the moth goes on sitting where the comb was. From a felled or broken hollow the moth is unseen; up to a minute later it appears in the air and walks a few steps on nothing. In 1 of 6 raids it drops dead there, "stung" by bees that are gone.

**Where:** MOTH:1994-2027 (`inHive`), :1915-1942 (`crawling`), :1922.

**Proof:** `inHive` sets it on its place every tick and asks only its two clocks (2000, 2004), never whether `raidHive` still has a hive. `crawling` checks the block only for its own tree hole (1922: ways `ROOST` and `LEAVE`), not for a raid. The fix of R16-6 (`perchHolds`) is asked only while it is `PERCHED` (558), so it helps only once the minute is over: the moth then does fly off.

**Tried to refute:** nothing in the hives' code knows of the moth (searched `S/bee` and `S/block` for it). `drinkHoney` handles a hive that is gone (2040), so there is no crash.

**Fix:** in `inHive`, and in `crawling` for the raid's ways, every 10 ticks or so when the land is ready: if the block at `raidHive` is no longer a `HiveBlock`, make it seen again, end the raid, clear its way and fly off as `perchGone` does.

## Sound
- **Today's fixes:**
  - R16-4: whole for sitting moths, for the lamp behind glass, and for the water bug's lamp and prey. The one gap is the hovering moth in finding 1.
  - R16-5: whole. A flower it cannot reach is passed over, and fruit and sap are tried in the same go.
  - R16-6: whole for bark, walls, ground and plants, saved perches too. The gap is the hive (finding 4).
  - R16-8 in `SmallCreature.go`: right as far as these two use it (only the bug's crawl on land).
- **The moth:** its day hole (the claim, two at one hole, bees moving in, broken on the way in or out, saved on the way); feeding with the plant closed, picked or felled under it; a hit in every other phase; loading in flight, at a feed and inside a hive (it comes back seen, and flies on).
- **The water bug:** the hang, swim, dart, stalk, strike, meal, playing dead, bite, crawl, take-off, flight and landing each have an end, also when hit, loaded or alarmed in the middle. What it holds is let go or eaten in every way it can die or be removed. It carries no eggs yet, as planned.
- **The water bug after you sleep:** a bug at your lamp when you sleep through to 6:00 stays on the ground there till 20:00, as it flies back only at night. The plan has it so.
- **Already on the list and still so:** R16-12 (its water taken away), R16-13 (the clock set back), 639, 651.
- **Data:** groups, spawn files, eggs, names, coats and the breathing tag are all there.
- **`InsectStock` and `BushClimb`:** counts are capped, the list is emptied, and nothing is put on land not loaded by the code read here.

## Not reached
- The cicada's and the field cricket's own classes, which `InsectStock` and `BushClimb` serve (other readers' animals).
- The inner side of what the moth and the bug call: the hive book, `HiveSlots`, `TreeHoles`, `Holds`, and each prey's own code while it is held. I read only the calls into them.
- Of the prey batch 2, tree hole and lily plans, only the parts about the moth.

Reader 7 of round 21: the martial eagle, the vulture and the carcasses.

S = `savanna/src/main/java/com/antcolonies/savanna`, F = `framework/src/main/java/com/antcolonies`.

**Read whole:** S/animal: `EagleMind`, `EagleFlight`, `MartialEagleEntity`, `MartialEagleChickEntity`, `GivenUp`, `NestLane`, `VultureEntity`, `VultureGoals`, `VultureFlight`, `RemainsEntity`, `Wariness` (the last four of these without their import lines).
S/worldgen: `EagleNests`, `EagleHomes`. S/block: `EagleEggBlock`, `EagleNestBlock`, `EagleStickBlock`. F: `animal/AnimalLife`, `animal/EggClutchBlock`, `animal/EggClutchBlockEntity`, `colony/LandReady`.
S/client: `VultureRenderer`, `MartialEagleChickRenderer`, `MartialEagleChickModel`.
Data: `animal_life/martial_eagle.json`, `animal_life/martial_eagle_chick.json`, the loot tables of the nest, the stick, the eagle and the vulture, `biome_modifier/vulture_spawns.json`. `docs/plans/vulture.md`.

**Read in part:** S/client: `MartialEagleRenderer`, `MartialEagleModel`, `VultureModel`, `RemainsRenderer` (all but their first lines). S/worldgen: `RiverRemainsFeature` (from line 30), `TreePlacer` (1290 to 1558). S/tree: `TreeLife` (1 to 130), `Forest` (455 to 480, 590 to 712, 815 to 900), `GroundSticks` (1 to 60, 105 to 175).
S/animal: `ScrubHareEntity` (215 to 300, 535 to 600, 655 to 712). F: `entity/body/Duets` (150 to 520). S/registry: `SavannaBlocks`, `SavannaEntities` (the eagle's, vulture's and remains' entries). The nest's, egg's and stick's blockstates (only that every model they name exists).
Plans `eagle-nest.md` and `martial-eagle-game.md` (most). `docs/reviews/full/round-13-eagle.md` (all, some long lines cut short), `round-20-second-read.md` (R20-83 and R20-84 only), `docs/OPEN-BUGS.md` (searched for these animals only).
Vanilla: `Mob.checkDespawn`, parts of `ServerLevel` and `LivingEntity`. Tests, looked at only to see what they cover: `MartialEagleTests`, `EagleTreeTests`, `VultureTests` (parts).

Nothing was built or run: every finding comes from reading.

### 1 (B, proven): an eagle whose perch disappears while it is in the air never looks for another one, and drops out of the air every time it comes home
**In play:** An eagle's branch goes while the bird is away: the tree falls, sheds the limb, burns, or the player cuts it. The eagle glides home, lands on nothing at the height of the old crown, and drops to the ground. By night it stays standing on the ground. By day it flies up again after 10 to 20 seconds and does the same on its next trip home, for good, also after leaving the game and coming back. It never moves to the next tree. (If instead something solid now stands over the old perch, such as a player's roof or a grown limb, it finds no way in and circles there, at night too.)
**Where:** `S/animal/EagleMind.java:1697`, `:1885-1890`, `:1716`, `:1790-1795`, `:285-296`, `:2389-2422`, `:2448-2456`
**Proof:**
1. The eagle forgets a lost perch in only one place: `perched()`, line 293, which runs only while it is standing on that perch. (Line 1623 also clears it, but only when it is beside its mate's.)
2. Coming home, `goingHome()` looks for a new perch only when it has none (1697). The old one is still remembered, so `lookForPerch()` is skipped, and with it the "move to another tree" of R13-13 (1653-1659).
3. `sitOn()` hands back the old place unchecked (1885-1890), and `flyTo` plans a landing there (1716). For an empty block `spot()` gives the top of the empty cell (2390, 2399, 2421), so the way in is clear.
4. At the end of the landing `stands(landOn)` is false, because air is neither wood nor leaves (2453). It goes to `ground()` (1793-1794), which turns its weight back on in mid-air. It takes no fall damage.
5. `onGround()` stays put at night (1833) and takes off by day when its spell is over (1845-1847). Nothing on this path clears the perch, so it starts again at step 2.
6. The perch is saved with the eagle, so a reload does not help.

It needs the perch to go while the bird is flying, or while its land is unloaded, since trees catch up on missed days when the land loads. It flies about 1200 to 2400 ticks at a time and perches 800 to 1600, so for a perch lost at a random moment that is the more likely case.
**Tried to refute:** I looked for every line that changes the perch (293, 1623, 1649, 1651, 1658, 2378, the test setter and loading); none is on this path. The game test `anEagleWhoseTreeIsGoneMovesToAnother` passes because it starts the eagle with no perch at all (`homeForTests(home, null)`), so it misses this case. A new crown top on exactly the same block would rescue it, by luck only.
**Fix:** In `goingHome()`, just before line 1697: if it has a perch and `perchStands` says no, forget it and let it look at once (`e.perch = null; nextPerchLook = 0`). `perchStands` already answers yes for land that is not loaded, so a perch far away is not forgotten by mistake. It does not change how the game plays otherwise. The test should start with a perch that has gone.

### 2 (C, proven): vultures still go back to a carcass they cannot reach, because its rotting is taken for another animal eating it (R20-83 is only half fixed)
**In play:** A carcass lies behind a fence. The vultures come down, stand about for half a minute, leave, and come back to the same one again and again, while a carcass they could reach lies near it.
**Where:** `S/animal/VultureGoals.java:85`, `:97-101`; `S/animal/RemainsEntity.java:331-335`; `S/animal/VultureFlight.java:152-156`
**Proof:**
1. On coming to a carcass the vulture notes how many bites are left (85). After 700 ticks without a bite it gives up, and leaves the carcass out only if no fewer bites are left than then (97-101).
2. A carcass also loses a bite by itself every 24000 / (its full bites) ticks (`RemainsEntity` 332).
3. A full-size buffalo has 38 bites, so it loses one every 631 ticks. That is always within the 700, so it is never left out. A gemsbok (28 bites, every 857 ticks) is missed in about 8 tries of 10, an impala (16 bites, every 1500 ticks) in about half.
4. The flock keeps its carcass as long as that has bites left (152), so nothing else makes it look at another.

**Tried to refute:** The other vultures of the flock each try too, and any one that is lucky leaves it out for all (`VultureFlight` 189-192), so an impala's carcass is usually left out in the end. A bull's never is, and a cow's (about 34 bites, one every 705 ticks) almost never. A vulture that cannot reach it also waits a minute before its next try (98).
**Fix:** Do not count the rot: let the carcass remember when it was last bitten (in `RemainsEntity.bite`), and leave it out if that was not since this vulture came. It changes nothing else in play.

### 3 (C, proven): a hare laid on an eagle's nest hangs in the air when the nest goes from under it
**In play:** The male has dropped a hare on the nest and it is not eaten yet. The player breaks the nest, or its tree falls. The dead hare stays floating high up where the nest was, for up to 5 minutes, then vanishes.
**Where:** `S/animal/ScrubHareEntity.java:283-297`, `:558-563`, `:110`
**Proof:** `dropOnNest` turns its weight off (285) and marks it as nest food (295). From then on its only ending is "eaten" or 6000 ticks gone by (558-562). Nothing looks whether a nest is still under it, and with the nest gone no eagle comes to eat it there.
**Tried to refute:** The nest itself now goes properly when its support does (R13-5), but the hare is a separate animal and is not told. `letFall()`, which gives it its weight back, is called only for a hare an eagle is carrying (554; `EagleMind` 1807, 1947, 2204; `MartialEagleEntity` 501).
**Fix:** In that branch, when the block it lies in is no eagle nest any more (and its land is loaded), stop treating it as nest food and call `letFall()`. It then falls and lies as any dead hare. No other change in play.

### 4 (C, proven): a vulture shut in under a roof never rests by day, but hops about without end
**In play:** The player keeps a vulture in a roofed pen, or one ends up in a closed cave. Once its first rest is over it hops from place to place all day, with no rest between; where it finds nowhere to walk to, it switches between two poses every tick.
**Where:** `S/animal/VultureGoals.java:264-282`; `S/animal/VultureEntity.java:297-305`, `:171-178`; `S/animal/VultureFlight.java:221`
**Proof:** When its rest is over (`spellUntil`, 280) it tries to fly up. Under a roof `takeOff` says no (221), so it walks up to 8 blocks instead (300-302). `spellUntil` is not set again, so the tick it arrives it tries again. With no place found, `up` sets it to calm (299) and the next tick sets it back to perching (268); each change starts a new clip (176-177).
**Tried to refute:** Walking out from under a roof is meant, and under a tree or an overhang it is soon out. Only a place closed all round keeps it going. Night, rain and the morning stop it (269-277).
**Fix:** When it could not fly up, give it a new rest (set `spellUntil` some 10 to 20 seconds on). It still walks out from under a tree, a little more slowly.

## Sound
- The earlier fixes read as right: the pair is joined before it enters the world (R13-1); an errand that fails ends cleanly (R13-2); a nest is not given up for land that is not loaded (R13-3); the day counts survive `/time set` (R13-4); nest and egg go with their support, and growing trees do not overwrite the nest (R13-5); landings and the steps between perch and nest (R13-7, 8); no landing beside a player (R13-10); looking ahead for obstacles (R13-12); young eagles leave out of sight (R13-14). R13-6 and R13-13 are right for an eagle that has no perch, but not for finding 1.
- R20-84 (a stick with no way down is left out for a day) holds.
- What an eagle carries, eats, claims and has built is saved and loaded; its waits for a mate, a hare or a player end.
- Block reads in the eagle's and vulture's flight ask first whether the land is loaded. Vultures turn back before land that does not tick. A vulture saved in flight goes on flying.
- The vulture leaves its meal for lions, hyenas and players; spectators are ignored. A carcass that is gone or eaten up ends the meal.
- Every model the nest, egg and stick blocks name exists.
- Rain, thunder, tall buildings, elytra flyers: nothing found in the code read.

## Not reached
- Nothing was tried in the game.
- An eagle that comes down in water: it has no swimming goal. I did not follow what then happens, so it is no finding.
- The world's height limit: only that heights are read from the height maps; no flight near the top was followed step by step.
- Fire reaching the nest block: not followed.
- `Duets` after line 520, the rest of `ScrubHareEntity`, and the part of `Forest` that fells trees and drops limbs.
- The round 14 review was not opened. A search of the review files finds the vulture only in round 20, so the round 14 fixes for it were not checked one by one.

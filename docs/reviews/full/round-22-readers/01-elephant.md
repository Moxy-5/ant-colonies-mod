# Round 22, reader 1: the African elephant (2026-12-21)

S = `savanna/src/main/java/com/antcolonies/savanna`, F = `framework/src/main/java/com/antcolonies`. By reading only; nothing was run in the game.
Two small sums on the model files (where the trunk's tip and the lying body are) were done with a throw-away script outside the repository.

**Read whole:** `S/animal/AfricanElephantEntity.java`, `S/animal/AfricanElephantGoals.java`, `S/worldgen/ElephantHerds.java`,
`S/client/AfricanElephantModel.java`, `S/client/AfricanElephantRenderer.java`, `S/animal/HomeGroup.java`, `Trip.java`, `SwimOutGoal.java`,
`WarnMemory.java`, `Wariness.java`, `Anger.java`, `HeavyTurn.java`, `Grazing.java`, `S/gametest/ElephantTests.java`, `S/block/TreeLeavesBlock.java`,
`AcaciaLeavesBlock.java`, `F/animal/AnimalLife.java`, `TrueFloors.java`, `F/entity/body/ClipMap.java`, `F/colony/WorldDays.java`, `GroundTop.java`,
`LandReady.java`; the elephant's data files (life, loot, biome modifier, features, body plan, block moves), `docs/plans/african-elephant.md`.
**In part:** `S/animal/RemainsEntity.java` (from line 40), `S/client/RemainsRenderer.java` (from 45), `S/tree/Forest.java` (555-600, 765-1322, 1460-1505),
`S/tree/TreeFall.java` (1-330), `F/entity/body/MoveRider.java` (1-420), `S/animal/WarthogGoals.java` (`bank`, `shade`),
`LionGoals.java` (`GiveWayGoal`), `SpottedHyenaGoals.java` (`FeedGoal`), `VultureGoals.java` (`stand`), `CrocodileEntity.java` (prey, `hurt`, floating),
`S/block/SavannaMudBlock.java` (60-256), `S/animal/SpiderDen.java` (880-900), `S/worldgen/RiverSites.java` (1-80), every other line that names the elephant;
Minecraft: `PathNavigation`, `MoveControl`, `Leashable`, `PathfinderMob`, `FloatGoal`, `Entity.isInWall`, the damage scaling.

### 1 (B, proven): a player who stands still at the elephant's warning is charged and tossed all the same: its "rush that stops short" stops inside its own charging distance
**In play:** you walk up to about 9 blocks, the elephant slaps its ears and stomps, you do the right thing and stand still. It rushes, stops
about 5 blocks off and trumpets. Under 4 seconds later it charges and throws you: 12 health points (6 hearts) on Normal, 18 on Hard. If you land
within 6 blocks (7 with calves) it goes again, and the second blow kills a player without armour. The warning only helps someone who is
already walking away. The same meets anyone busy digging, building or with a chest open.
**Where:** `S/animal/AfricanElephantGoals.java:119, 250-256, 261-265, 266-269`; `S/animal/AfricanElephantEntity.java:705-713`
**Proof:**
1. The warning starts under 9 blocks (11 with calves), `warnReach`.
2. The rush goes on until the player is nearer than `RUSH_STOP` = 5.0 (119, 250), or 12 blocks or 70 ticks are run. From 9 to 11 blocks off it has only 4 to 6 to run, so with a player who stands it ends at just under 5.
3. The trumpet (52 ticks and 8 of blending), then `HOLD`. After 15 ticks of `HOLD` anyone nearer than `chargeReach` is charged (268). That distance is 6, with calves 7 (710-713): more than the 5 it stopped at itself.
4. Nothing between asks whether the player came nearer. The ten seconds of keeping still (`Wariness`) are asked only in `watch()`, never once an elephant is defending, and it keeps its own alarm going (198).
5. After the blow it is back in `HOLD` (294), and 16 ticks later the same question is asked again.
**Tried to refute:** the plan says "whoever *then still comes* within 6 (7) is charged", and the goal's own comment "whoever comes on still": standing is not coming, so I do not think it is meant. Someone who backs off more than a block or two during the trumpet is let go, that part works. A crouching player (charging distance 4, 5 with calves) is spared, except by a herd with calves, where 5 is again just over where it stops. The tests only try a lion.
**Fix:** when `HOLD` starts, remember how far off the player is, and charge only if they have come at least a block nearer than that (and are within `chargeReach`). It changes play as the plan describes it: standing your ground works, stepping closer does not.

### 2 (B, proven): elephants drink from the grass, up to about 3 blocks short of the water
**In play:** follow a herd to the water at 10:00. On a grassy bank they stop well back, lower their trunks onto dry grass and "drink" there, drops falling from the trunk, three times each.
**Where:** `S/animal/AfricanElephantGoals.java:500, 526-535, 563-569`; `S/animal/Trip.java:80-90`
**Proof:**
1. `spot()` works out a stand from which the trunk just reaches: the trunk's reach less 0.4 blocks back from the water's block (532-534).
2. `walk()` asks for arrival "within 1.2, or within 3.5 with its last route done" (500).
3. In `Trip.step`, 4 blocks from the stand the route is stopped and forgotten, and it walks straight on. From then on "its last route is done" is always true, so the moment it is within 3.5 blocks it has arrived. The 1.2 is never reached by one that walked there.
4. `act()` then only turns it to face the water and plays the drink (563-569). Nobody asks whether the trunk reaches.
5. The sum for a cow coming from behind: stand 3.2 from the water block's middle, stopped up to 3.5 before it, so 6.7 off with a trunk that reaches 3.6 to 3.7 (I worked the clip out on her model: the tip comes down 3.7 ahead of her middle). About 3 blocks short; a bull the same.
**Tried to refute:** coming along the bank, not from behind, it ends about a block short. On a sand bank no grass stand is found, the bank block itself is the stand (534), and then the trunk about reaches: there it looks right. The buffalo uses the same walk with 2.0, not 3.5. No later step moves them on.
**Fix:** at the water ask for 1.2 both times (`trip.step(e, pace, 1.2, does == WATER ? 1.2 : 3.5)`), with a limit of some seconds on the last blocks so that two sent to one stand do not shove each other for the whole stay. Only looks change.

### 3 (B, proven): an elephant shot from where it cannot get at the archer stays there until it is dead
**In play:** stand on a pillar 6 blocks high (or a rock) and shoot one: it comes, stands at the foot and takes arrow after arrow until it dies, its herd staring beside it. Shoot from more than 40 blocks off and it does not even look up: it and the herd graze on until it falls.
**Where:** `S/animal/AfricanElephantGoals.java:129-136, 190, 275-286`; `S/animal/AfricanElephantEntity.java:798-823, 879-882`
**Proof:**
1. Every hit sets the anger anew for 300 ticks (`revenge`, 821-822).
2. In `CHARGE` it gives up after 120 ticks only if it is not "wronged" (278), and it is wronged as long as the last hit is under 300 ticks old (190). An arrow every 15 seconds holds it there for good. The plan promises the opposite: "one it cannot reach it leaves after six seconds".
3. Its tusks reach half a block over its own height (328): about 5.2 blocks for a bull. Above that nobody is ever hit.
4. From over 40 blocks: `threat()` asks for under 40 (130), so the guard goal never starts, and the alarm is dropped again (879-882). It has no goal of running away at all (39-50).
**Tried to refute:** someone who only stands out of reach is let be; commit 229906ac2 ("no endless charge") left the exception for one who hits it. No other goal, and nothing in `hurt`, moves it off. The hippo's like fault (R9-15, shot from afar it never answers) was taken as a bug and fixed in commit ec4568ee9.
**Fix:** count the time of a charge that does not reach, whether wronged or not; after the six seconds, or when hit from beyond 40 blocks, the herd makes off away from the shooter for some 30 blocks at its hurrying pace. This changes play (elephants can be driven off, and are no longer shot for free): worth a word to the owner.

### 4 (C, proven): elephants bog down in river mud, and do not shake the ground for the big spider
**In play:** on the soft mud at a river or a wallow an elephant goes at about half its pace, as a pig does, while buffalo, hippo and warthog walk through. And a king baboon spider beside whose burrow an elephant walks stays out, while a buffalo sends it down.
**Where:** `savanna/src/main/resources/data/antcolonies/tags/entity_type/mud_adapted.json`, `heavy_tread.json`; `S/block/SavannaMudBlock.java:215-241`; `S/animal/SpiderDen.java:889-900`
**Proof:** neither list has `antcolonies:african_elephant`. For whoever is not in the first, `entityInside` takes 32 percent off its movement every tick in soupy mud (a heavy body sinks 8 pixels, 4 percent a pixel). `heavyBeside` asks only the second list.
**Tried to refute:** `docs/plans/savanna-mud.md:42` names elephants among those to be added when they come. Nothing in the elephant's code undoes the drag.
**Fix:** add the elephant to both lists (two lines of data).

### 5 (C, likely): hyenas and vultures eat an elephant's body from inside it
**In play:** kill an elephant where hyenas or vultures are about. On the side its back lies, a vulture stands in the middle of the trunk of the body, unseen, and one of the six hyena places is inside the head, another has the muzzle deep in the back.
**Where:** `S/animal/RemainsEntity.java:107-109`; `S/animal/SpottedHyenaGoals.java` `placeAt`; `S/animal/VultureGoals.java` `stand`
**Proof:** the eaters stand round an oval 2.6 blocks long each way and half of that, 1.3, to each side, its middle where the elephant stood. Worked out from the bull's model in its `carcass` pose, the body is not round that middle: it lies over to one side, the trunk of the body from 0.85 on one side to 2.2 on the other and up to 3 blocks high, the head 1.6 to 3.9 blocks ahead and up to 2.5 to that same side. A vulture on that side stands 1.6 out (1.3 and its beak's 0.3): inside.
**Tried to refute:** the eaters' own code allows only the buffalo a shifted middle. What I could not settle by reading: how it looks on the screen, so a look in the game first (summon one, `/kill` it, hyenas beside).
**Fix:** for the elephant shift the oval's middle about 0.7 blocks to the side it lies on and 0.8 ahead, and widen it to about 1.7. Only looks change.

### 6 (C, proven): a tied elephant that lies asleep is dragged over the grass toward its post
**In play:** (creative, or a survival player it minds no more) tie an elephant to a fence 4 to 6 blocks off. At 20:00 it lies down, and slides, lying, up to the post; led by hand at night it slides after you the same way.
**Where:** `S/animal/AfricanElephantGoals.java:652-668`; Minecraft `PathfinderMob.closeRangeLeashBehaviour`, `Leashable.tickLeash`
**Proof:** within 6 blocks of whatever holds the lead Minecraft gives the animal a route to 2 blocks from it, every tick. The sleep never stops a route, and nothing in the elephant's `travel` keeps a lying one still (834-838).
**Tried to refute:** `shouldStayCloseToLeashHolder` is Minecraft's switch for this; no animal of ours overrides it. Once 2 blocks from the post it lies still.
**Fix:** override it in the elephant: `return !down()`.

## Sound
- **Laid with new land:** sites, spacing, the order (matriarch, calf, cows, calf, bull), stands inside the chunk, one home, saved; persistent, also in Peaceful; spawn egg, names, creative menu, loot table, attributes and renderer all there; every clip the code names exists in both suites, with the lengths the code expects.
- **Herd:** a leader dead, unloaded or over 64 blocks off is replaced within two seconds; the new one picks a place of its own; a calf whose mother is gone keeps by the matriarch, and calves alone still live their day.
- **The clock:** the day, the drink and the tree push use the day count that never goes back (`WorldDays`), so `/time set` and beds do no harm.
- **Save and load:** life, health, tusks, home, water, mother, a calf on the way, the next push. Whatever it was in the middle of starts anew, standing.
- **Tree push cut off** by an alarm, the time limit, a player coming near, the tree gone or land not loaded: each ends the goal; he tries again in 5 minutes, or 8 days after one that fell. The fall's shapes are worked out first. He stops about 4 blocks from the trunk's middle, and in the clip his forehead reaches 3.8: right.
- **Births:** the limit counts calves on the way; the newborn is put where it has room; a due cow waits for peace and day.
- **Danger:** two players (a nearer one takes over from one only stared at), someone dead, gone or in another dimension; creative and spectator; a herd does not take turns warning the same player.
- **Leaves** of our trees and the trees' limbs do not suffocate it, though its eyes are 3.8 blocks up.
- **Boats:** a calf is just too wide for one. **Crocodiles afloat** at rest count as under water, so they do not set off a herd at its drink.
- **Peaceful:** it still charges and does no harm, as the other animals (known, R3-45).
- **Cost:** mates are looked for every 2 seconds, danger every half second, routes after something that moves at most every 5 to 10 ticks, water at most once in 10 minutes. Nothing by the whole herd each tick. Every block read asks first whether its land is loaded.

## Not reached
- The rest of `MoveRider` and `BlockMoves` (the slow step up and down), the shared drawing (`BoneMeshRenderer`), `LandShares`, `BigSavanna` and the other site kinds the herds keep clear of, the second half of `TreeFall`.
- How impala, gemsbok, warthogs, cheetahs, hyenas and vultures make way was read only at the lines that name the elephant, not through their whole flight.

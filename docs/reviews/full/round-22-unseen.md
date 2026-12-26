# Round 22: what the last reads could not see (2026-12-21)

The plan and why these 15: `docs/plans/review-round-22.md`. Readers only read a frozen copy of `master` (2b866d887); nothing
was run. **The lead checked every A and B finding against the code; all of them held.** The C findings stand as the readers
traced them. Their own files, with what each found sound and did not reach: `round-22-readers/`.

**43 new findings: 1 A, 16 B, 26 C.** Where they came from is worth remembering:
- The two readers who followed a STORY across many files (the player's week, the animals meeting) brought 7 of the 16 B's.
- The elephant, never read before, brought 3. The five readers of the ants' shared code (about 30,000 lines) brought the A and 3 B's.
- The changes since round 21 held up: two readers found no fault in the land's and only two small leftovers in the animals'.
- The play logs: nothing lost and nothing broken; one small cause of pauses is left (reader 13's finding).

**The old findings** (readers 14 and 15) have one verdict each, with its place in today's code:
`round-22-readers/14-old-findings-1-to-5.md` (160) and `15-old-findings-6-on.md` (219), each with its ten most worth fixing.
108 of the 379 are in termite, mound or Matabele code that Astra redesigns.

S = `savanna/src/main/java/com/antcolonies/savanna`, F = `framework/src/main/java/com/antcolonies`, A = `S/animal`.

### R22-1 (A, proven): a torch left on the floor of a termite queen's room makes the colony count her as "not home", so nobody feeds her, she lays no more eggs, and she starves five game days later

**In play (2026-12-21):** A. Dig down into a grown mound to look at the queen, put a torch on the floor of her chamber to see her, and close it up or walk off. From that second no worker brings her food and no egg comes. After five game days without food she dies, and the colony dwindles and ends. The nest looks well all the while, and the workers may even close the ceiling over the torch, so nothing shows the cause. Any block that is not air on one of the room's nine floor blocks does it: a torch, a lantern, a carpet, a cobblestone. A queen still small enough to walk is less badly hit: she and the king leave for the little founding chamber and are fed there.
**Where:** `framework/src/main/java/com/antcolonies/colony/Nest.java:411-423` (`isFinished`, its second loop), `:383-408` (`getHomeChamber`), `:795-801` (`isDugOut`); `framework/src/main/java/com/antcolonies/colony/QueenCare.java:105-110, 116-120, 300, 454-464`.

**Proof:**
- The queen's room counts as her home only while `isFinished` is true, and that asks `isDugOut` of every block of the room: air, a heap or a soil ramp, nothing else. R6-20's fix (a torch in the chimney) loosened only the way in to the room (`isWayOpen`), not the room itself, so it is half a fix.
- With the torch there `getHomeChamber` falls through to the founding chamber. That lies on the other side of the shaft, its middle several blocks from hers.
- `isQueenHome` wants her within 2.5 blocks of the home room's middle: false.
- `needsFeeding` and `layInStream` both ask `isQueenHome`, so `FeedQueenGoal` never starts and no egg is laid. Away from the player the same answer, noted by `NestLife.watch`, stops the nurses there too (`wantsFoodAway`).
- `QueenToRoomGoal` would walk her to the founding chamber, but a termite queen past half size cannot move (`TermiteQueenEntity.isTooBigToWalk`, `too_big_to_walk_at` 0.5; full size is at 60 members).
- Her hunger clock runs while she wants food and gets none; `starve_ticks` is 120000, five days (`macrotermes.json:72`).

**Tried to refute:** I looked for anything that clears the torch. The diggers take only soil (`isSoil`), the sealers skip every planned nest block (`NestWalls.java:69`), and nothing in either mod's colony code removes a torch. Clocks that hold her hunger off (an egg on the way, a full nursery) run out once she stops laying. Taking the torch away sets everything right again, if it is done in time. The code path is proven; it was not played.

A Matabele nest is hit less: its queen can walk, so she moves to the next finished room. Only a nest with one room leaves her with no home.

**Fix:** in `isFinished`, ask `isWayOpen` of the room's blocks too. That covers everything the insects walk through. For a solid block, better still: once a room has been finished it stays the queen's home as long as its middle block and its way in are open. It changes nothing in an undisturbed nest.

**For Astra:** yes (Nest is shared; the player meets it with termites)

(Reader's file 04 no. 1.)

### R22-2 (B, proven): a player who stands still at the elephant's warning is charged and tossed all the same: its "rush that stops short" stops inside its own charging distance

**Status (2026-12-23): fixed: a warned player is charged only for coming nearer; whoever stops is let be after 3 seconds (`GuardGoal`, HOLD).**

**In play (2026-12-21):** B. you walk up to about 9 blocks, the elephant slaps its ears and stomps, you do the right thing and stand still. It rushes, stops about 5 blocks off and trumpets. Under 4 seconds later it charges and throws you: 12 health points (6 hearts) on Normal, 18 on Hard. If you land within 6 blocks (7 with calves) it goes again, and the second blow kills a player without armour. The warning only helps someone who is already walking away. The same meets anyone busy digging, building or with a chest open.
**Where:** `S/animal/AfricanElephantGoals.java:119, 250-256, 261-265, 266-269`; `S/animal/AfricanElephantEntity.java:705-713`
**Proof:**
1. The warning starts under 9 blocks (11 with calves), `warnReach`.
2. The rush goes on until the player is nearer than `RUSH_STOP` = 5.0 (119, 250), or 12 blocks or 70 ticks are run. From 9 to 11 blocks off it has only 4 to 6 to run, so with a player who stands it ends at just under 5.
3. The trumpet (52 ticks and 8 of blending), then `HOLD`. After 15 ticks of `HOLD` anyone nearer than `chargeReach` is charged (268). That distance is 6, with calves 7 (710-713): more than the 5 it stopped at itself.
4. Nothing between asks whether the player came nearer. The ten seconds of keeping still (`Wariness`) are asked only in `watch()`, never once an elephant is defending, and it keeps its own alarm going (198).
5. After the blow it is back in `HOLD` (294), and 16 ticks later the same question is asked again.
**Tried to refute:** the plan says "whoever *then still comes* within 6 (7) is charged", and the goal's own comment "whoever comes on still": standing is not coming, so I do not think it is meant. Someone who backs off more than a block or two during the trumpet is let go, that part works. A crouching player (charging distance 4, 5 with calves) is spared, except by a herd with calves, where 5 is again just over where it stops. The tests only try a lion.
**Fix:** when `HOLD` starts, remember how far off the player is, and charge only if they have come at least a block nearer than that (and are within `chargeReach`). It changes play as the plan describes it: standing your ground works, stepping closer does not.

(Reader's file 01 no. 1.)

### R22-3 (B, proven): elephants drink from the grass, up to about 3 blocks short of the water

**In play (2026-12-21):** B. follow a herd to the water at 10:00. On a grassy bank they stop well back, lower their trunks onto dry grass and "drink" there, drops falling from the trunk, three times each.
**Where:** `S/animal/AfricanElephantGoals.java:500, 526-535, 563-569`; `S/animal/Trip.java:80-90`
**Proof:**
1. `spot()` works out a stand from which the trunk just reaches: the trunk's reach less 0.4 blocks back from the water's block (532-534).
2. `walk()` asks for arrival "within 1.2, or within 3.5 with its last route done" (500).
3. In `Trip.step`, 4 blocks from the stand the route is stopped and forgotten, and it walks straight on. From then on "its last route is done" is always true, so the moment it is within 3.5 blocks it has arrived. The 1.2 is never reached by one that walked there.
4. `act()` then only turns it to face the water and plays the drink (563-569). Nobody asks whether the trunk reaches.
5. The sum for a cow coming from behind: stand 3.2 from the water block's middle, stopped up to 3.5 before it, so 6.7 off with a trunk that reaches 3.6 to 3.7 (I worked the clip out on her model: the tip comes down 3.7 ahead of her middle). About 3 blocks short; a bull the same.
**Tried to refute:** coming along the bank, not from behind, it ends about a block short. On a sand bank no grass stand is found, the bank block itself is the stand (534), and then the trunk about reaches: there it looks right. The buffalo uses the same walk with 2.0, not 3.5. No later step moves them on.
**Fix:** at the water ask for 1.2 both times (`trip.step(e, pace, 1.2, does == WATER ? 1.2 : 3.5)`), with a limit of some seconds on the last blocks so that two sent to one stand do not shove each other for the whole stay. Only looks change.

(Reader's file 01 no. 2.)

### R22-4 (B, proven): an elephant shot from where it cannot get at the archer stays there until it is dead

**Your call (2026-12-21):** should elephants be driven off by arrows? Today one shot from a pillar or from over 40 blocks away stands or grazes until it dies. My pick: yes; after six seconds of not reaching you the herd makes off about 30 blocks.

**In play (2026-12-21):** B. stand on a pillar 6 blocks high (or a rock) and shoot one: it comes, stands at the foot and takes arrow after arrow until it dies, its herd staring beside it. Shoot from more than 40 blocks off and it does not even look up: it and the herd graze on until it falls.
**Where:** `S/animal/AfricanElephantGoals.java:129-136, 190, 275-286`; `S/animal/AfricanElephantEntity.java:798-823, 879-882`
**Proof:**
1. Every hit sets the anger anew for 300 ticks (`revenge`, 821-822).
2. In `CHARGE` it gives up after 120 ticks only if it is not "wronged" (278), and it is wronged as long as the last hit is under 300 ticks old (190). An arrow every 15 seconds holds it there for good. The plan promises the opposite: "one it cannot reach it leaves after six seconds".
3. Its tusks reach half a block over its own height (328): about 5.2 blocks for a bull. Above that nobody is ever hit.
4. From over 40 blocks: `threat()` asks for under 40 (130), so the guard goal never starts, and the alarm is dropped again (879-882). It has no goal of running away at all (39-50).
**Tried to refute:** someone who only stands out of reach is let be; commit 229906ac2 ("no endless charge") left the exception for one who hits it. No other goal, and nothing in `hurt`, moves it off. The hippo's like fault (R9-15, shot from afar it never answers) was taken as a bug and fixed in commit ec4568ee9.
**Fix:** count the time of a charge that does not reach, whether wronged or not; after the six seconds, or when hit from beyond 40 blocks, the herd makes off away from the shooter for some 30 blocks at its hurrying pace. This changes play (elephants can be driven off, and are no longer shot for free): worth a word to the owner.

(Reader's file 01 no. 3.)

### R22-5 (B, proven): a shovel digs Deep Soil no faster than a bare hand, and Deep Soil lies 5 to 7 blocks thick under all the grass and dirt of the overworld

**Status (2026-12-21): fixed (d620ccb46): deep soil and the seven ramps are in the framework's own shovel list.**

**In play (2026-12-21):** B. the player digs down anywhere with an iron or diamond shovel. The dirt flies, then the shovel suddenly crawls: each block of Deep Soil takes 1.2 seconds, the same as with an empty hand, for the next 5 to 7 blocks. No other tool helps either. The same goes for the sloping floors of insects' tunnels (dirt, coarse dirt, rooted dirt, clay, mud, sand and red sand ramps).
**Where:** `F/block/DeepSoil.java:36` (hardness 0.8), `F/block/SoilRamps.java` (the seven ramps), `D/minecraft/tags/block/mineable/shovel.json` (neither is in it; the framework has no such file at all).
**Proof:** 1. A shovel is fast only on blocks in the list `mineable/shovel` (Minecraft's `ShovelItem.java:38`, `Tier.java:23`); on all others its speed is 1.0, a bare hand's (`Tool.getMiningSpeed`). 2. No file of either mod puts `deep_soil` or a `colonyframework` ramp in that list, or in a pickaxe's, axe's or hoe's. 3. Time for a block: 1.0 / 0.8 / 30 a tick = 24 ticks (`BlockBehaviour.getDestroyProgress`). Listed, an iron shovel would need 4. 4. It is laid under every dirt surface in every overworld land (`DeepSoilFeature`, `biome_modifier/deep_soil.json`), so every hole deeper than 3 or 4 blocks meets it.
**Tried to refute:** no Java code makes tags. The list's whole history in git never held Deep Soil. The savanna's own soils and their ramps are all in it, and a game test even checks that for them (`DryGroundTests.java:80`); the comment on Deep Soil says "it behaves like dirt". Not in the open bugs or the older rounds.
**Fix:** a `mineable/shovel` list in the framework with `deep_soil` and the seven ramps. Digging gets faster, as in dirt; nothing else changes. (It also stops a falling giant tree from smashing a ramp or bare Deep Soil: `TreeFall.smashes`, line 476, spares "what a shovel digs" by the same list.)

(Reader's file 03 no. 1.)

### R22-6 (B, the cause proven, how often an estimate): by the river, fallen fig trunks, fallen palm stems and dead fronds hang in the air where the ground steps down

**Status (2026-12-21): fixed (d620ccb46): what lies on the ground is laid on the land as it is, column by column, and never over water; a fallen fig is only planned on even, dry ground. New land only.**

**In play (2026-12-21):** B. walking a river's floodplain in new land, the player comes to a dead fig or doum palm whose fallen trunk leaves the bank and floats a block or more over the lower ground or over the water; flat dead palm fronds float beside it. On the uphill side the same pieces are missing or run into the ground.
**Where:** `S/worldgen/FloodplainTreePiece.java:122-145` (`putDown`), `S/worldgen/FloodplainTreeStructure.java:322-352` (`foot`), `S/tree/FigShape.java:864-903`, `S/tree/DoumShape.java:281-289, 503-510, 630-707`
**Proof:** 1. These trees are worked out on flat ground, everything at a fixed height from the foot; a fallen fig's trunk and a fallen palm's stem lie at height 0, fronds at height 0. 2. `putDown` sets each block at foot + that height and never asks what the ground is there. 3. The foot is only checked at the trunk: five columns, one block apart for a palm and three for a fig. But a fallen fig reaches 18 blocks, a fallen palm stem 10 to 14 (the class's own numbers). 4. The floodplain is not one level: by the design it lies 1 block over the water for about 12 blocks, then 2 blocks at 16 to 24 (`docs/DESIGN.md`, savanna rivers). So a trunk lying toward the river crosses a step, or the bank itself. Where one is met: 1 palm in 8 is dead, 5 in 8 of those have stems on the ground, all of them fronds; 1 fig in 32 is a fallen one. With a grove of 2 to 5 palms about every 48 blocks I expect one such place every few hundred blocks of river; not counted.
**Tried to refute:** the frond's three tries (heights 0, 1, 2) look for a free place among the palm's own blocks, not at the land. The structure files ask for no levelling (`terrain_adaptation: none`). The dry trees do lay their logs on the real land (`TreePlacer.rest`), and a test holds them to the owner's rule that no log hangs over the ground; the floodplain trees have neither. These trees do not live on in play yet, so nothing puts it right later. Round 21's finding on leftover root steps is another matter.
**Fix:** let the pieces that lie on the ground (fallen trunk or stem, frond, sucker) follow the ground as the dry trees' logs do; or, smaller, plan a fallen tree only where the ground is level over its whole length, else pick a standing dead one. Looks only.

(Reader's file 03 no. 2.)

### R22-7 (B, proven): a torch at the bottom of a termite nest's shaft stops all digging and makes the colony forget that its rooms are part of the nest

**In play (2026-12-21):** B. Dig down through the middle of a mound, land at the bottom of the shaft and put a torch there. The colony never digs another block: no new garden rooms, no longer galleries, and no soil from digging for the mound. By day the termites resting in the rooms think they are outdoors, so they walk out of them into the galleries. Breaking into a room raises no alarm, and a hole in a room's wall is no longer closed. It lasts until the torch is taken away.
**Where:** `framework/src/main/java/com/antcolonies/colony/Nest.java:263` and `:241` (digging), `:871` and `:876-878` (`isOpenAir`), `:892` and `:898` (`buildNestCells`).

**Proof:**
- These places still ask "is it air?" of the shaft's bottom block (or of the founding chamber's shaft block). `isWayOpen`, made for this case by R6-20's fix, is asked only in `isFinished`, `isShaftOpen` and `getRoomCells`.
- `findDigTarget` returns null at line 263, before any room, garden, gallery or mound tunnel is looked at. The catch-up digging while nobody watches (`BuildLife`) uses the same list, so it stops too.
- `buildNestCells` leaves out the whole layout and the mound's tunnels, so `isInside` is false in every room.
- From that: `GoInsideGoal` sends each termite in a room to a cell that does count; `AbstractAntEntity.mayBeAt` refuses the rooms by day; `NestWalls.getLeaks` starts from cells that no longer include the rooms; `Alarm.isBreakIn` (`Alarm.java:312-333`) says no for a room's wall.

**Tried to refute:** The queen is still fed, because `isShaftOpen` does use the new rule, and the night's foraging holes are opened by another list, so the colony does not starve. That is why this is B and not A. I also checked that the workers do not wall the rooms off as a "leak": they do not. Matabele nests take the other branch (line 896) and are not hit.

**Fix:** use `isWayOpen` in those five places. It does not change how the game plays otherwise.

(Reader's file 04 no. 2.)

### R22-8 (B, proven): a termite worker never runs from the first danger it feels

**Your call (2026-12-21):** termite workers were always meant to run from raiders, but never do at the first danger. Mending it makes raids catch fewer workers in the open, so raiding colonies bring less home. My pick: mend it together with Astra's Termites 2.0, whose branch already changes this file, and count a raid before and after.

**In play (2026-12-21):** B. Matabele ants raid a mound, or the player hits a termite worker among others. The workers out there go on cutting grass, carrying food and strolling beside the raiders, as if nothing were there. Only a worker that felt a danger before, had more than 2 seconds of quiet, and then feels one again runs home. Every worker that was just spawned, loaded with the land, or came out of the nest is one that never felt anything, so at a raid that is most of them.
**Where:** `F/entity/goal/FleeGoal.java:46,48` (the two clocks start at `Long.MIN_VALUE`), `:80-88` (the sum).
**Proof:** 1. The goal's `lastFelt` and `feltAt` begin at `Long.MIN_VALUE`, `startle` at 0. 2. On the first danger, `now - lastFelt > FORGET_TICKS` is asked. `now - Long.MIN_VALUE` is too big for a long and comes out hugely negative, so the answer is no: `feltAt` and `startle` are not set. 3. `lastFelt = now`. 4. `now - feltAt < startle` is hugely negative < 0: yes, so `canUse` says no. 5. It is asked again about every 10 ticks; the last danger is now fresh (less than 40 ticks old), so step 2 says no again, and step 4 says no again, for as long as the danger is felt without a gap of over 40 ticks. `hideUntil`, which keeps a frightened worker in for a while, is only called after that line, so it is not set either. Every time, for every fresh worker. In the code since commit 8fff36519.
**Tried to refute:** Every other clock in the framework that starts at `Long.MIN_VALUE` and is subtracted has a guard or starts at half of it; this one has not. `GoInsideGoal` (priority 4) does send workers in under an alarm, but at a walk, one ask in ten, and it cannot push out food gathering (3), storing (1), grass cutting or scouting (4, same rank). `RetreatGoal` runs only for members the raid defence names. No game test asks whether a worker runs, so none went red. The two older repairs of this goal (R3-30 and R5-56) are right in themselves but do nothing for a first danger.
**Fix:** start both clocks at `Long.MIN_VALUE / 2`, as elsewhere. It changes play: workers near raiders run in, so raids should catch fewer in the open. Worth looking at together with open bug 491 (the mound that lost half its workers); I have not measured that it is the cause.

(Reader's file 08 no. 1.)

### R22-9 (B, proven): the nurses round a termite queen still never clean themselves or each other (R3-12's repair does nothing)

**In play (2026-12-21):** B. the player opens the queen's room and watches: the nurses stand round her and only turn their heads. The cleaning that was meant to be seen most there never comes.
**Where:** `S/entity/TermiteWorkerEntity.java:122-126` (the repair: cleaning put before standing by the queen), `F/entity/goal/GroomGoal.java:37`, `F/entity/goal/AllogroomGoal.java:48,63`, `F/entity/AbstractAntEntity.java:622` and about `:2487` (what counts as idle).
**Proof:** 1. Both cleaning goals ask `isIdle()`, which is "5 seconds with nothing to do". 2. The once a second count of those seconds goes back to 0 while any goal runs but floating, strolling, looking about, napping, noticing and the two cleaning goals. `StandByQueenGoal` is not on that list. 3. A nurse with nothing to do starts it within about a second and it goes on for as long as she is a nurse and the queen is home. 4. So its idle seconds never pass 1, and the better rank of the cleaning goals never matters. She is not cleaned by others either: the mate must be idle or asleep.
**Tried to refute:** looked for another way a nurse at the queen becomes idle (the goal ending now and then): it has no time limit.
**Fix:** let the two cleaning goals count a nurse standing in her place by the queen as at rest. Not by calling her idle everywhere: idle also makes a worker take other jobs. Changes only what is seen.

(Reader's file 08 no. 2.)

### R22-10 (B, proven): buffalo, lions, hippos and warthogs strike a player through the wall of a house

**In play (2026-12-21):** B. hit a buffalo (or walk too near), run home and shut the door. The buffalo gallops to the outside of your wall and butts. If you stand within about a block of the wall inside, the hit lands through solid stone: 4 hearts, and you are thrown across the room. A lion's paw, a hippo's bite and a warthog's tusks do the same.
**Where:** `S/animal/BuffaloGoals.java:1522, 1536, 1543, 1572, 1589-1590`; `S/animal/BuffaloEntity.java:893-901`; `S/animal/LionGoals.java:1834, 1868, 1937, 1941-1942`; `S/animal/LionEntity.java:933-940`; `S/animal/HippoEntity.java:354-364, 843-849`; `S/animal/WarthogEntity.java:832-852`; `S/animal/WarthogGoals.java:375`
**Proof:**
- Buffalo: its own box is 1.6 wide (`S/registry/SavannaEntities.java:234`), so against a wall its middle is 0.8 from the stone. Its head's box reaches 2.55 ahead of its middle, which is 1.75 past its own box: through a wall one block thick and 0.75 into the room. The butt starts when that head box, made 0.2 bigger, meets the player's box (`BuffaloGoals.java:1543, 1572`), and lands when the box made 0.35 bigger meets it (`:1589-1590`). Then `hitLands` does 8 damage and the toss (`BuffaloEntity.java:893-901`).
- Lion: the same shape (`LionGoals.java:1868, 1937, 1941`). A lioness's head box ends about 0.3 inside the room, plus 0.25 to start and 0.45 to land.
- Hippo: its jaws close 2.3 ahead of its middle, 1.35 past its box, and take whatever is within 0.9 of that point (`HippoEntity.java:354-364`): 10 damage.
- Warthog: only the distance is asked (2.6 blocks from its middle to the player's near side, `WarthogEntity.java:842`), so the least of the four.
- None of the four asks whether anything stands between. A search for `hasLineOfSight` in the animals' code finds only the python, the badger, the bullfrog, the tilapia hunt and the elephant's first notice.
**Tried to refute:** Minecraft's own attack does ask (`MeleeAttackGoal.canPerformAttack`, line 167), but these animals have their own strikes and do not use it. R20-52 was the same fault in the python and the badger and was put right for those two only. The animal does come to the wall: a route that cannot reach you is still walked to its nearest point, and the buffalo keeps at it for 8 seconds after it was last hurt. A wall two blocks thick stops all but the hippo's longest reach; standing in the middle of the room is safe too.
**Fix:** ask `hasLineOfSight(target)` when the strike would start and again when it lands, as the python and the badger do now. No change in the open; over a fence their eyes still see you.

(Reader's file 09 no. 1.)

### R22-11 (B, proven): lions at their kill never get out of an elephant's way, and the elephant gores them to death one after another while they go on eating

**In play (2026-12-21):** B. in the woodland or the open wood a pride has pulled down a buffalo at dusk or dawn, and an elephant herd, feeding or on its way to the water, comes within about 12 blocks (10 for a lone bull). An elephant flares, rushes up and tosses the first lion. That lion does not get up, run or look round: it lies there chewing until it is dead, in about ten seconds. Then the elephant turns on the next one that is eating. A lioness has 40 health and a male 50; each blow is 12. The dead are not replaced (lions do not breed and are laid only with new land), so the pride can be gone after one evening. Lions that lie elsewhere do get up and trot off, as the plan says.
**Where:** `A/LionGoals.java:76` (`mayGo`), `A/LionHunt.java:1434`, `A/AfricanElephantGoals.java:249-300`, `A/AfricanElephantEntity.java:687-745`, `A/Anger.java` (`canBeFoe`).
**Proof:**
1. A lion's one answer to an elephant is `GiveWayGoal`. It may start only while `!l.placement.placed()` (`LionGoals:76-78`). Its comment means "anything but a hold on its prey".
2. A feeding lion is placed too: `feedLying` calls `l.placement.place(...)` every tick of the meal (`LionHunt:1434`), and `placed()` is true for a place set this tick or the last. So
   the goal cannot start for the whole meal: a bite every 200 ticks (`LionHunt:105`), 4 for a lioness and 6 for a male, 40 to 60 seconds.
3. The elephant minds every grown lion that is not frozen flat, eating or not (`AfricanElephantEntity:687`), warns at 10 blocks (12 with calves) and charges at 8 (9).
   Its rush ends 5 blocks from the lion (`RUSH_STOP`), so the next step, `HOLD`, is already inside the charge's reach: after 15 ticks it charges.
4. After a blow it goes back to `HOLD`, and 15 ticks later charges again. The 200 ticks after which it would let the lion be never run out while the lion stays. One round is the gore clip's 1.45 s and those
   15 ticks: a blow about every 2.3 s. A lioness is dead after 4, a male after 5 (their armour takes off about 2 in a hundred).
5. Being hit changes nothing for the lion: `Anger.canBeFoe` is false for an elephant, so neither it nor its mates get angry; the stagger is for buffalo only (`LionEntity.hurt`, 750); no line of the feast
   looks at a hurt; and the shove is undone, for its place is set again at the end of the tick (`Placement.afterTick`).
6. That lion dead, the elephant's next look finds the next grown lion within 18 blocks. Those not eating trot off, stand off 15 seconds and go back to the carcass, where the same can happen to them.
How often: not measured. They share both lands; an elephant site has water within 64 blocks and the elephants roam 56 round it, and prides live by the pans. An uncommon meeting, but it ends badly each time.
A lion holding on to a buffalo cannot leave either, but that one is meant and short.
**Tried to refute:** the elephants' test (`aHerdDrivesALionFromItsCalf`) shows a lion making off, but that lion has no kill. `HuntGoal.canUse` and `feastGoesOn` have no elephant or hurt in them (searched `LionHunt` for both).
Cubs are safe (`minds` leaves them out). Not in `OPEN-BUGS`.
**Fix:** in `GiveWayGoal.mayGo`, ask for a hold on prey (carried by it) instead of any placing, so a feeding lion gets up and gives way like the others; its hunt keeps the feast, so it comes back by itself. One line in
`LionGoals`; back at the carcass, `feast` clears `lyingAt` and looks for a spot anew, so nothing there needs to change. It changes play only in that lions leave a kill to elephants, as the plan has it.
`LionHunt` itself, which two sessions are changing, need not be touched.

(Reader's file 11 no. 1.)

### R22-12 (B, proven; how often is not measured): an elephant strolling by sets off a whole impala herd as if a lion had jumped out

**In play (2026-12-21):** B. stand in the woodland and watch elephants feed near impala. Each time an elephant's short walk takes it to within 4 blocks of one impala, every impala within 24 blocks of that one explodes: high bounds each its own way, a gallop, then the herd gathers 40 blocks on and stands watching for 20 seconds. The elephant did nothing but walk, or only turn round on the spot. The plan says the others "step off at 4 blocks from one that walks up", and the elephant's own code calls it "a step aside as it walks up". The hyenas and lions do just that. Warthogs do the same as the impala: the whole family within 16 blocks runs, up to 8 seconds, toward its burrow.
**Where:** `A/AfricanElephantEntity.java:682` (`scareReach`), `A/ImpalaEntity.java:790-796, 829, 857-885`, `A/ImpalaGoals.java:153`, `A/WarthogEntity.java:712-718, 745, 758`, `A/WarthogGoals.java:134`.
**Proof:**
1. `scareReach` is 4 for a calm elephant that walks (8 on its guard, 12 in a charge). `walking()` counts a turn on the spot too: the elephant's `tick` sets `movedTick` for a turn of over 1 degree.
2. The impala's `fleeReach` gives that number back, and `ImpalaGoals.look` calls `i.flee(runFrom, null)` for anything inside it, the same call as for a lion or a cheetah.
3. `flee` takes every herd mate within `EXPLODE_REACH` (24) along, sets `FLEE_TICKS` (600) and a meeting place `MEET_FAR` (40) beyond. There is no smaller answer for an elephant.
4. The distance is middle to middle and an elephant is 2.9 wide, so the impala is a good 2 blocks from its side: easily reached by a herd of 4 to 7 elephants walking to a new spot every minute or two in the impala's own pasture, or at the same pan at 10:00.
**Tried to refute:** looked for a gentler branch for elephants in `look`, `flee`, `startFleeing` and `FleeGoal`: none. No test covers it. The two share both of the elephant's lands at full share (`LandShares`), and an elephant site may even
share a chunk with an impala site (`ElephantHerds`, its class comment). The gemsbok has the same rule, but never shares a land with elephants.
**Fix:** for a calm elephant (`scareReach` of 4) only the impala or warthog that is too near walks 6 to 8 blocks aside and goes on grazing; the explosion and the run for the burrow stay for one on its guard or charging. A small new step in each, and
it changes how it looks: elephants and impala would graze side by side.

(Reader's file 11 no. 2.)

### R22-13 (B, proven): an umbrella thorn or camel thorn chopped from the top down gives its whole trunk a second time

**In play (2026-12-21):** B. the player builds a pillar of dirt beside a grown thorn tree and chops the trunk from the top down, as one does with Minecraft's big trees, putting every log in the bag. As the last wood at about 7 blocks over the ground is cut through, the tree creaks, the stub that is left tips over, and a complete fallen log lies on the ground: the whole trunk again, the part already in the bag too, ready to be chopped a second time.
**Where:** `savanna/.../tree/Forest.java:764-767` `withoutChopped` (only the drylands' trees are asked), `:1112-1141` `fellNow`, `:740` `brokenAt`, `:1740` `sawnThrough`; `tree/acacia/AcaciaTree.java:1031-1061`; `worldgen/TreePlacer.java` `growing`
**Proof:**
1. `brokenAt` looks at a thorn tree only for a chop up to 7 blocks over its foot (`up = 1 + BURIED`, BURIED = 6), and `cutThrough` / `sawnThrough` read only the foot and the layers 1 to 7. So everything over that can be taken with nothing happening, also at the next dawn.
2. The layer at 7 (or lower) with less than a fifth of its wood left makes `cutThrough` true, and `bring` calls `fellNow`.
3. `fellNow` works out the lying log from kind, seed and age alone (`TreePlacer.placed(..., FALLEN)`; its length is the tree's full trunk, `AcaciaTree.fallen`: `logLen = standH - stumpH + 0.5`), then asks `withoutChopped`, which gives a tree that does not fall by its boughs back unchanged ("another kind's shape as it is").
4. As it lands, `growing` puts every block of the log into open air whatever became of the wood it came from. The drawn fall does leave the chopped blocks out (`TreeFall.letGo`, "chopped off it before it fell"), so fall and log do not agree.
5. The log's blocks drop bleached logs, which make planks (`recipe`, since R20-25).
**Tried to refute:** R18-7 is this same fault and was fixed for the shepherd's tree, corkwood, figs, river trees, mopane and leadwood only; its text names only those. No plan says a thorn tree's log is meant to be whole.
**Fix:** before `topple`, shorten the log by the trunk layers that are gone (count the standing layers still there and leave out that share at its far end). Play changes only in that no wood comes twice.

(Reader's file 12 no. 1.)

### R22-14 (B, proven): breaking grass in the savanna never gives wheat seeds, so a new player there cannot start a field, bake bread or feed the chickens

**In play (2026-12-21):** B. the player arrives (the game starts new worlds in this savanna) and punches grass for seeds, as everyone does on the first day. However much dry grass, tall dry grass, rose plume grass or wine grass is broken, nothing drops. The hoe works on the straw turf, but there is nothing to sow; the chickens that do live there cannot be led or bred.
**Where:** `savanna/src/main/resources/data/antcolonies/loot_table/blocks/dry_grass.json`, `tall_dry_grass.json`, `rose_plume_grass.json`, `wine_grass.json`; `savanna/src/main/resources/data/antcolonies/neoforge/biome_modifier/no_savanna_minecraft_grass.json`
**Proof:**
1. The biome modifier takes Minecraft's four grass patches out of every biome in `savanna_waters` that is not drylands; `is_savanna.json` puts all the mod's land biomes in that tag, and the four drylands biome files hold no grass patch of their own. So no Minecraft grass is laid anywhere in the savanna.
2. The mod's grasses that stand there instead have one line each in their drop lists: the grass itself, only with shears.
3. Minecraft's own `short_grass` list has a second line: wheat seeds, 1 in 8 (0.125), without shears (looked up in the 1.21.1 jar).
4. No file or class of the savanna mod names `wheat_seeds`, and it has no loot modifiers. It happens every time.
**Tried to refute:** bone meal on a Minecraft grass block still grows Minecraft's grass (`GrassBlock.performBonemeal`), which gives seeds, and grass blocks are left where the ground is not straw or bare earth: a way round, but nobody is told of it, and it needs a skeleton's bones or a full composter first. Villages are taken out on purpose, so no farm to take seeds from. Outside the savanna the usual grass stands. No plan or design note says seeds are meant to be missing.
**Fix:** the same 1 in 8 seeds line in the four grasses' drop lists. It changes play: farming works from the first day.

(Reader's file 12 no. 2.)

### R22-15 (B, proven): killing the savanna's land animals gives no experience at all

**In play (2026-12-21):** B. the player hunts an impala, a buffalo or a warthog, or wins a hard fight with a lion, a crocodile or a hippo. Not one green orb comes out. Minecraft's cow gives 1 to 3 for a single kill. Since the savanna has no monsters by design, a player who lives there by hunting stays at level 0 and cannot enchant or repair with an anvil until they have mined or smelted enough.
**Where:** `savanna/src/main/java/com/antcolonies/savanna/animal/*Entity.java` (every one that `extends PathfinderMob`: elephant, buffalo, cheetah, crab, crocodile, gemsbok, hippo, honey badger, impala, tortoise, lion, eagle, monitor, otter, python, hare, snail, hyena, vulture, warthog); the one that does say a number is `BullSharkEntity.java:785`
**Proof:**
1. When a player kills something, Minecraft awards `getExperienceReward`, which starts from `getBaseExperienceReward` (`LivingEntity.java:1481`).
2. For a plain mob that is `xpReward` (`Mob.java:302-325`), which is 0 unless set. Only Minecraft's own `Animal` and `WaterAnimal` classes give 1 to 3 (`Animal.java:126`, `WaterAnimal.java:32`).
3. These twenty are built on `PathfinderMob`, not on `Animal`, and a search of the whole animal folder finds the number set only in the bull shark. So it is 0 every time. The fish and the bullfrog, which are built on Minecraft's animal classes, do give it.
**Tried to refute:** no plan, design note or earlier review says the land animals are meant to give none, and the shark was given its own on purpose, so it was thought of there and missed elsewhere. Ores, furnaces and fishing still give experience.
**Fix:** one shared line for the mod's animals (1 to 3 for a grazer or a small one, about 5 for a lion, crocodile or hippo; none for the young). It changes play only by the orbs.

(Reader's file 12 no. 4.)

### R22-16 (B, proven): a hit on the head or rump of the big animals loses the jump hit's bonus, the knockback and every fire or potion effect

**In play (2026-12-21):** B. a lion comes at the player head on. The player jumps and strikes, as everyone does for a critical hit: no stars, no extra half of damage. A sprinting hit or a Knockback sword does not push it back, a Fire Aspect sword does not set it alight. From afar a Flame bow, a Punch bow and arrows of poison or slowness only do the plain arrow's damage. Strike the same lion in the flank and all of it works. The same goes for the buffalo, crocodile, hippo, monitor, python, otter, catfish and bull shark.
**Where:** `framework/src/main/java/com/antcolonies/animal/BodyPart.java:63-65` (`hurt`); the boxes are set up in `HitChain`, used by the nine animals above (`savanna/.../animal/LionEntity.java:302-307` and the like)
**Proof:**
1. These animals have a small box at their middle and extra boxes along the body: a lion's head box is 1.6 blocks ahead of its middle, so whoever faces it hits that box first.
2. Such a box is not a living creature to Minecraft. `Player.attack` allows a critical hit only when the thing struck is one (`Player.java:1259`), gives the push to the box instead of the animal (`:1294-1305`), and hands the after-hit enchantments the box (`:1381`).
3. An arrow sets fire to the box (`AbstractArrow.java:393`) and gives its push, its potion and its enchantments only to a living creature (`:401-411`).
4. `BodyPart.hurt` passes on the damage alone; nothing in either mod passes on the rest. It happens at every such hit.
**Tried to refute:** Minecraft's Ender Dragon has the same limits, since it is built the same way, but nobody expects a dragon to be pushed or burned. The plain push of any hit does reach the animal, since the damage does. Sharpness, Power and looting work. A sweeping sword finds the animal itself as a second target, but that hit falls into the moment it cannot be hurt again.
**Fix:** when a player's swing lands on a body box, let the attack go to the animal instead (the attack event, one place); for arrows, hand the hit on to the animal in the same way (the projectile hit event). It makes these fights a little easier, as the player expects them.

(Reader's file 12 no. 7.)

### R22-17 (B, proven): the savanna rivers' sand is no sand to Minecraft: it makes no glass, and there is no real sand to see at those rivers

**In play (2026-12-21):** B. the player building a house goes to the river for windows. The bends have wide beaches of red, golden or pale river sand. A stack of it goes in the furnace: nothing. It makes no concrete powder and no TNT either. Real sand, which Minecraft lays in the beds of its own savanna rivers, is nowhere to be seen, and no clay on the bed either: the bed is silt from bank to bank. The player has to walk to a beach or another land for the first window.
**Where:** `savanna/src/main/resources/data/minecraft/tags/item/` (no `sand.json`, no `smelts_to_glass.json`); `savanna/src/main/resources/data/antcolonies/recipe/` (nothing takes river sand); `savanna/src/main/java/com/antcolonies/savanna/block/RiverSand.java:44-52`; `worldgen/RiverBankFeature.java:104-122` (`silt`)
**Proof:**
1. Minecraft's glass recipe takes only what is in its item tag `smelts_to_glass`: sand and red sand. No data file of either mod adds to that tag, or to the `sand` tags; the twelve river sand blocks appear only in loot, digging and plant-ground lists.
2. The river sand drops itself (`loot_table/blocks/golden_river_sand.json`), so the player holds something that no recipe takes.
3. `silt` turns every soft bed block under sea-level water of the savanna waters into silt or river sand in the step `local_modifications` (`biome_modifier/river_banks.json`). Minecraft's sand and clay patches come three steps later or more (`underground_ores`) and replace only dirt and grass (`disk_sand`) or dirt and clay (`disk_clay`).
Every time, in every savanna river.
**Tried to refute:** the patches still reach up to two blocks under the bed, so some sand and clay lie hidden below the silt, and pools above sea level can have sand; a player would have to know to dig there. `docs/plans/sand-banks.md` says nothing about glass either way, and earlier reviews did not name it.
**Fix:** put the dry, wet and rippled river sands and the slides in the item tag `smelts_to_glass`; if wished, a recipe that turns river sand into Minecraft's sand, for TNT and concrete. Not the block tag `sand`: that would change where plants and animals stand. Changes play only by making it work.

(Reader's file 12 no. 8.)

### R22-18 (C, proven): elephants bog down in river mud, and do not shake the ground for the big spider

**In play (2026-12-21):** C. on the soft mud at a river or a wallow an elephant goes at about half its pace, as a pig does, while buffalo, hippo and warthog walk through. And a king baboon spider beside whose burrow an elephant walks stays out, while a buffalo sends it down.
**Where:** `savanna/src/main/resources/data/antcolonies/tags/entity_type/mud_adapted.json`, `heavy_tread.json`; `S/block/SavannaMudBlock.java:215-241`; `S/animal/SpiderDen.java:889-900`
**Proof:** neither list has `antcolonies:african_elephant`. For whoever is not in the first, `entityInside` takes 32 percent off its movement every tick in soupy mud (a heavy body sinks 8 pixels, 4 percent a pixel). `heavyBeside` asks only the second list.
**Tried to refute:** `docs/plans/savanna-mud.md:42` names elephants among those to be added when they come. Nothing in the elephant's code undoes the drag.
**Fix:** add the elephant to both lists (two lines of data).

(Reader's file 01 no. 4.)

### R22-19 (C, likely): hyenas and vultures eat an elephant's body from inside it

**In play (2026-12-21):** C. kill an elephant where hyenas or vultures are about. On the side its back lies, a vulture stands in the middle of the trunk of the body, unseen, and one of the six hyena places is inside the head, another has the muzzle deep in the back.
**Where:** `S/animal/RemainsEntity.java:107-109`; `S/animal/SpottedHyenaGoals.java` `placeAt`; `S/animal/VultureGoals.java` `stand`
**Proof:** the eaters stand round an oval 2.6 blocks long each way and half of that, 1.3, to each side, its middle where the elephant stood. Worked out from the bull's model in its `carcass` pose, the body is not round that middle: it lies over to one side, the trunk of the body from 0.85 on one side to 2.2 on the other and up to 3 blocks high, the head 1.6 to 3.9 blocks ahead and up to 2.5 to that same side. A vulture on that side stands 1.6 out (1.3 and its beak's 0.3): inside.
**Tried to refute:** the eaters' own code allows only the buffalo a shifted middle. What I could not settle by reading: how it looks on the screen, so a look in the game first (summon one, `/kill` it, hyenas beside).
**Fix:** for the elephant shift the oval's middle about 0.7 blocks to the side it lies on and 0.8 ahead, and widen it to about 1.7. Only looks change.

(Reader's file 01 no. 5.)

### R22-20 (C, proven): a tied elephant that lies asleep is dragged over the grass toward its post

**In play (2026-12-21):** C. (creative, or a survival player it minds no more) tie an elephant to a fence 4 to 6 blocks off. At 20:00 it lies down, and slides, lying, up to the post; led by hand at night it slides after you the same way.
**Where:** `S/animal/AfricanElephantGoals.java:652-668`; Minecraft `PathfinderMob.closeRangeLeashBehaviour`, `Leashable.tickLeash`
**Proof:** within 6 blocks of whatever holds the lead Minecraft gives the animal a route to 2 blocks from it, every tick. The sleep never stops a route, and nothing in the elephant's `travel` keeps a lying one still (834-838).
**Tried to refute:** `shouldStayCloseToLeashHolder` is Minecraft's switch for this; no animal of ours overrides it. Once 2 blocks from the post it lies still.
**Fix:** override it in the elephant: `return !down()`.

(Reader's file 01 no. 6.)

### R22-21 (C, proven): a grown crocodile still eats a young crocodile the player has named or has on a lead

**Status (2026-12-21): fixed: `CrocodileEntity.isPrey` asks `PlayersOwn` first, for every kind of prey, so a hatchling with a name or on a lead is never hunted.**

**In play (2026-12-21):** C. the player names a hatchling at the river with a name tag (or leads it along the bank). When a grown crocodile other than its mother is hungry and the little one is in the water, it takes it and swallows it whole, name and all. Every other animal with a name is now left alone.
**Where:** `savanna/src/main/java/com/antcolonies/savanna/animal/CrocodileEntity.java:2712-2715`; the rule that is missed: `:2722`
**Proof:**
1. R21-11's status says there is "one shared rule for the player's own, `PlayersOwn`, which every hunter asks".
2. `isPrey` asks it for the tadpole (2702), the fish (2720, through `isFish`), the frog (2710) and for all land prey (2722).
3. But for a young crocodile the method returns earlier, at 2714: young, not its own mother's, in the water. No name, no lead is asked.
4. The hunt picks its prey with this method (2089) and small prey is swallowed: the little one is removed.
**Tried to refute:** the mother drives others off, but she is not there for a hatchling led away or grown past her care; nothing later in the hunt asks for a name. `docs/OPEN-BUGS.md` has the same gap for the python (R20-50, done) and the otter, monitor and crab (R21-36, done), none for this one.
**Fix:** `&& !PlayersOwn.is(young)` on line 2714. Only the player's own animals notice it.

(Reader's file 02 no. 1.)

### R22-22 (C, proven): a hippo still sinks out of sight under a player in a boat, again and again (R21-8 is fixed for swimmers only)

**Your call (2026-12-21):** should a hippo attack boats over deep water? Today it follows a boat, sinks out of sight under it and never does anything. My pick: it comes up beside the boat and gapes, but does not bite; a bite would make every hippo pool deadly to cross.

**In play (2026-12-21):** C. the player rows a boat over a hippo pool four or more blocks deep, the usual way to go down a river. The hippo yawns at them, then drops to the river bed below the boat, runs about there for up to 12 seconds, harmless, rests, and does it again. A hippo shot from a boat over deep water answers the same way, so it can be shot dead with no answer.
**Where:** `savanna/src/main/java/com/antcolonies/savanna/animal/HippoEntity.java:1549` (when it swims at them), `:724-729` (it swims, else it sinks), `:361` (its jaws' reach)
**Proof:**
1. The search for a player to warn and charge (`TerritoryGoal.canUse`) leaves out only creative and spectator players; one in a boat is charged as any other.
2. The new swimming charge is on only when `target.isInWater()`. For anyone sitting in a boat that floats, Minecraft sets that to no (`Entity.updateInWaterStateAndDoWaterCurrentPushing`, 1285-1287).
3. So `swimsAt` stays empty, and line 729 pushes the charging hippo down each tick to the bed: exactly the picture of R21-8.
**Tried to refute:** in shallow water its jaws do reach the boat's rider from the bed. Round 9 noted that boats are never attacked, but not as a decision, and the user's call of 2026-11-26 (R9-24) was that a hippo hit from a boat "charges".
**Fix:** let it swim at one in a boat too: `target.isInWater() || target.getVehicle() instanceof Boat`. That makes boats over hippo pools dangerous, which changes play (it is what hippos are known for). The other way: no charge at one in a boat over deep water, only the yawn.

(Reader's file 02 no. 2.)

### R22-23 (C, proven): dig the ground away under a dead palm frond and it stays floating

**Status (2026-12-21): fixed (d620ccb46): a flat dead frond comes away when the ground under it goes.**

**In play (2026-12-21):** C. the player digs or levels the ground at a dead doum palm. The flat brown fronds stay hanging where the ground was. Each must be hit away by hand and gives nothing.
**Where:** `S/block/DoumPieceBlock.java` (the whole class: no rule about what it lies on), `D/antcolonies/loot_table/blocks/doum_fronds.json` (empty)
**Proof:** the class serves the crown, the nut bunch and the frond on the ground (`doum_fronds`). It has neither `canSurvive` nor `updateShape`, so a change under it does nothing.
**Tried to refute:** the other things on the same ground do drop: leaf litter, fallen fruit (`FallenFruitBlock` 70-77), the young palms. R7-31 (a cut palm keeps its crown) is known and is about the crown.
**Fix:** for the frond only: it goes when nothing firm is under it. No change to play.

(Reader's file 03 no. 3.)

### R22-24 (C, proven): an impala fawn still stands in a grown impala's shadow

**In play (2026-12-21):** C. a new fawn, a bit over half the ewe's size, has a shadow as wide as a grown ram's, and just before it turns young adult a wider one than any grown impala's.
**Where:** `S/client/ImpalaRenderer.java:36-37`
**Proof:** the shadow is 0.45 x the animal's size / the model's share. For the fawn's model the share is 0.6 (`ImpalaEntity.java:111`) and a newborn's size is 0.6 (`impala.json`, `young_size`): 0.45, the same as a grown one. It grows to size 0.8: 0.6. The division is right for the body, whose fawn model is made small, but the shadow is not a model.
**Tried to refute:** round 21's fix (R21-71) gave the buffalo calf, lion cub and otter pup their own shadows and left the impala, whose comment says "a fawn's is a fawn's". The gemsbok and the new elephant multiply by size only and are right.
**Fix:** leave out the division. Looks only.

(Reader's file 03 no. 4.)

### R22-25 (C, likely): with the game frozen by `/tick freeze`, some colonies' brains go on running, up to 20 times too fast

**In play (2026-12-21):** C. Type `/tick freeze` to look at a scene. Everything stands still except the colonies' brains. One colony in twenty, by chance, has its once-a-second work done every tick: after a minute of frozen game its hidden young are 20 minutes older. The young a player cannot see hatch and grow, and a colony the player has just come back to goes on changing blocks out of sight.
**Where:** `framework/src/main/java/com/antcolonies/ModEvents.java:59-66`; `framework/src/main/java/com/antcolonies/colony/NestLife.java:234`; the same in `framework/src/main/java/com/antcolonies/block/WithheldTicks.java:57-70`, for a spectator.

**Proof:**
- Minecraft fires the level tick event also while frozen (`MinecraftServer.java:1049, 1058`), but moves the game time on only when not frozen (`ServerLevel.tick`: `tickTime()` stands under `runsNormally()`).
- `onLevelTick` picks the colonies whose turn it is by `gameTime % 20`. With the time standing still that is the same twentieth every tick.
- An egg's clock is counted down by 20 at each call (`one.left() - 20`), not read from the game time.
- For a spectator, `WithheldTicks` gives the same twentieth of the chunks a whole second of plant and block ageing every tick.

**Tried to refute:** Neither mod's server code asks whether the game is frozen; only the filming tools do. Clocks that compare game times do stand still, so hunger is not hit. "Likely" because it was not watched in the game.

**Fix:** leave `onLevelTick` at once when `!level.tickRateManager().runsNormally()`. It changes nothing else.

(Reader's file 04 no. 3.)

### R22-26 (C, proven): one block the termites cannot dig, put into a gallery that leads to food, stops every new tunnel to food for as long as that food stands

**In play (2026-12-21):** C. the player digs into a gallery to watch, leaves a cobblestone, a torch or water in it and covers the hole. If that gallery is on the way to a log or hay the colony has tunnelled to, the colony digs no new tunnel to any other food: hay or dead wood put down elsewhere by the mound is only visited over the ground. It lasts until the first food is eaten up; a big dead log lasts long. The galleries still spread, so it looks as if the termites just ignore the new food.
**Where:** `F/colony/ForagingHoles.java:501-502` and `513-515`, `224-231`; `F/colony/Nest.java:795-801`, `1147-1165`
**Proof:**
1. Every 10 seconds `ForagingHoles.tick` goes through the tunnels to food still in use and does `digging |= !dug` (502);
   with `digging` true it returns before looking for new food (513-515, "one new tunnel at a time").
2. `dug` is `isDug` (224-231): every block of the way from the shaft must be air, a food heap or a ramp
   (`Nest.isDugOut`, 795-801). The way holds the blocks of the galleries it branches from too, so the block may lie in an
   older gallery, and a tunnel finished long ago counts again as "being dug".
3. The diggers pass over anything that is not soil (`firstDiggable`, 1153-1155), so the block is never taken out.
4. Nothing drops a tunnel whose food still stands: it is only marked spent when the food is gone (489-494), and the
   filling-in leaves a way to live food alone (`S/colony/GalleryUpkeep.java:257-261`).

This is the same fault as R5-54, whose fix changed only the gate for the spreading (`GalleryWeb.diggingLeft`). R5-54's
note says no piece starts from behind the block; this second gate, which stops pieces from everywhere, is not named.
How often a player leaves such a block on a way to food is a guess; the path itself holds.
**Tried to refute:** the builder numbers' catch-up asks the same check (`GalleryCatchUp.growNow` ->
`checkNewHolesNow` -> `tick`), so it does not help; soil that falls in is dug again, so only other blocks and water do it.
**Fix:** let line 502 ask the diggers' own question, as `GalleryWeb.diggingLeft` does: "being dug" only while
`firstDiggable` still finds a block in the tunnel. Termites then tunnel to the next food; nothing else changes.

(Reader's file 05 no. 1.)

### R22-27 (C, proven): with the daylight cycle switched off, each time the player walks away the colony gets a whole night's harvest at once

**In play (2026-12-21):** C. in a world where the sun is held still (`/gamerule doDaylightCycle false`, handy for watching or building), the player goes more than 80 blocks from a termite nest and stays away over a minute. At that minute the colony is credited with one whole night of foraging in a single second: the comb store jumps up and the tufts round the open holes are eaten off. It happens again on every such trip.
**Where:** `F/colony/FieldLife.java:386-406`, `431-438`; `F/colony/AwayLife.java:426-446`
**Proof:**
1. For the first 1200 ticks away no part runs (`AwayLife.tickAway` calls `tickPartsAway` only once `isAway`, 443-444), so
   `FieldLife`'s last look at the clocks is then at least 1200 ticks old.
2. With the cycle off Minecraft's game time goes on and the time of day does not (`ServerLevel.tickTime`, 444-453).
3. `clockJump` works out where the time of day "should" be, last time + 1200, and finds it 1200 behind. Over 200 off
   counts as a jump, and a jump back is read as going forward round the day: `floorMod(-1200, 24000)` = 22,800 ticks.
4. From midday that span holds the whole night, so `forageSkippedNight` runs with all of it (398-405). The check that
   the clock stands still comes only after, at 407.
5. From the next second on the clocks are read each second, so it is once a trip. The same happens near the nest after
   any gap of 10 seconds in which the queen's land was not loaded (`ColonyManager.tickColonies`).
**Tried to refute:** the harvest is held to the room in the store, the plants near the open holes and the foragers there
are, so it is about a day's food too much each trip, not endless. The test (`TermiteAwayTests`, about 352-366) gives
`clockJump` only gaps of 20 ticks, or pretends the standing clock with no gap.
**Fix:** ask "did the clock stand still?" (`day == wasDay`) before asking for a jump; the gap is then foraged at the
night's share, as every other second of such a world is. Nothing changes in a normal world.

(Reader's file 05 no. 2.)

### R22-28 (C, likely): on a dedicated server stopped with a player at a nest, the workers that were out can all starve at once when somebody comes back much later

**In play (2026-12-21):** C. friends play on a server. It is stopped (or restarted) while somebody stands at a nest. It then runs an hour or more with nobody near that nest. The next visitor finds the workers and soldiers that were real mobs (up to 50 of 200) dropping dead in the first second, though there is comb in the store. Not in a single-player world: there no time passes between quitting and coming back. **For Astra:** yes
**Where:** `F/ModEvents.java:38-55`; `F/colony/AwayLife.java:542-549`; `F/entity/WorkerHunger.java:61-76`;
`S/entity/TermiteWorkerEntity.java:175-179`, `S/entity/TermiteSoldierEntity.java:448-452`
**Proof:**
1. A real insect is written down for the numbers only when it leaves the loaded land (`onLeaveLevel` -> `freeze`).
   Closing the world saves insects without that message (`ServerLevel.close` -> `PersistentEntitySectionManager.close`
   -> `saveAll`; the leave event is posted only in `onTrackingEnd`). Round 1 noted this as a fact, without what follows.
2. After the restart the nest's land is not loaded, so the colony lives as numbers; these insects are in the headcount
   but not among the numbers, and nobody feeds them. `foldLoaded` cannot take them either: it needs the land loaded.
3. A 1.21.1 server goes on counting time with nobody on (no pause for an empty server in this version's `MinecraftServer`).
4. When the land loads, `cameBack` finds no record and lets each carry on with its old last meal. Once a second the
   hunger clock compares it with now: 72,000 ticks (1 hour) or more and it dies at once, with no chance to eat.
   Hungry larvae go the same way (`AntLarvaEntity`, 48,000 ticks); eggs just hatch.
**Not settled:** seen on paper only; how many are real at the stop depends on the hour.
**Tried to refute:** a server stopped with nobody near is right (they were written down as the land unloaded). A nest in
the always-loaded land round the world's spawn is right too: `foldLoaded` takes them a minute after the start.
**Fix:** as the server stops, let every colony write its loaded insects down as `freeze` does. Coming back within the
minute of grace they carry on as today; after that they are numbers, fed like the rest.

(Reader's file 05 no. 3.)

### R22-29 (C, likely): the check for runways and new tunnels still reads plants without asking whether their land is loaded

**In play (2026-12-21):** C. with a view distance of about 8 chunks or less, the player walks away from a grown nest, still within 80 blocks of it: now and then a short hitch as the game loads a piece of land behind them that it had just put away.
**Where:** `F/colony/ForagingHoles.java:626-627`, `887-888`, `979-987`; the list: `F/colony/FoodStore.java:380-440`
**Proof:**
1. `FoodStore.plants()` is scanned at most every 100 ticks, so the list may hold plants whose land went out up to 5
   seconds ago.
2. `tickRunways` (627) and `pickFoods` (888) call `isRich` first on each plant, and `isRich` (984-987) reads the block
   with no `LandReady` before it. Reading a block of land not loaded makes the server load it there and then.
3. R1-47 named this very list ("a list up to 5 seconds old") and is marked fixed; `FieldLife` has its guard, these two not.
**Not settled:** how often a rich plant lies in the ring just unloaded. The nest counts as near up to 80 blocks and its
food reaches about 50 farther, so at the owner's view distance of 10 chunks (160 blocks) it should hardly ever happen.
**Tried to refute:** `isSmall` and the food's own checks at 489 and 601 are guarded, and the 10-second pace of the check
makes it rare; neither covers these two loops.
**Fix:** `isRich` answers "no" where `LandReady.at` does. The plant is looked at again 10 seconds later.

(Reader's file 05 no. 4.)

### R22-30 (C, proven): an ant or termite in wide water, more than 12 blocks from any bank, never moves again, and looks for a bank on every tick

**In play (2026-12-21):** C. the player uses an ant's spawn egg or `/summon` over a wide river, a lake or the sea (or one drops there from a bridge or a boat). It bobs on one spot for as long as it is watched. Near a bank it does what it should: it paddles ashore. While it bobs it also works the server for nothing, each tick, each insect.
**Where:** `F/nav/AntNavigator.java:812` (the reach, 12), `825-841` (`paddle`), `832` (the once-a-second rule), `845-864` (`bankCell`), called every tick from `hold` (about 1394).
**Proof:** With no walk, `hold` calls `paddle` every tick. Line 832 looks for a bank when `bank == null`, or when the last look is 20 ticks old. When a look finds nothing, `bank` stays null, so line 832 is true again on the next tick: the once-a-second rule only works when a bank WAS found. Each look goes through every water cell within 12 (up to 313) and asks each for a way out (`startsBeside`). It then answers "no bank", line 836 returns false, and nothing pushes the insect anywhere. A walk cannot save it: from open water `plan` has no start ("no start where it stands"), so every goal's `moveTo` fails too. This is review R2-38's repair (`paddle`) done by half: right near a bank, nothing beyond 12 blocks.
**Tried to refute:** vanilla's float goal only jumps, it does not move sideways; still water does not push. `Strays` folds a stuck insect into the colony's numbers after 3 minutes, but only one of a colony whose land is loaded, with a job it is trying to do, and only when no player sees it. The savanna's ordinary rivers are mostly narrow enough; only wide water does this, hence C.
**Fix:** let the once-a-second rule count from the last look, found or not (remember "none found"; drop `bank == null ||` from line 832). With no bank in reach, paddle on in one kept direction until a look finds one. Play changes only in that it swims out instead of bobbing.

(Reader's file 06 no. 1.)

### R22-31 (C, proven): a dirt path or farmland block with a drop on all sides is a trap: an ant on it never leaves, and none can climb up to it

**In play (2026-12-21):** C. the player uses a shovel or a hoe on a raised block (a one-block bump, the top of a dirt pillar, a raised garden bed with no higher rim) while an ant stands on it. The ant stays on that patch for good. In the same way a path laid up a hill in one-block steps is a wall at each step; ants go round over the grass beside it.
**Where:** `F/nav/AntPathFinder.java:472-514` (moves from a floor), `505-506`, `556-560` (over the top of a wall), `711-723` (`edgesMeet`); `F/nav/LevelCellMap.java:70` and `106-130` (`lowTop`); `F/nav/AntNavigator.java:688-703`.
**Proof:** A path's or farmland's top is 15 pixels high, so `lowTop` makes it a flat slope 15 high. To the ground beside it, a block lower: `edgesMeet` allows at most 8 pixels, the step is 15, no move. That branch has no second chance (over the edge, climbing down). With a deeper drop the over-the-edge move is refused as well, as line 506 allows it only when the edge is at most 4 pixels high. Going up: the side of a path block is not a full face, so there is no wall to climb; from a lower full block, over the top is refused for the same 4-pixel rule; from one path to the next, a block higher, is 16 pixels, no. So on a single such block the insect has no move at all, yet it has a valid start (it stands on a good floor), so the rescue for shut-in insects (`startsBeside`, 695-703) is never tried. A bottom slab with a drop of more than a block on all sides is the same trap (8 pixels is over the 4 allowed).
**Tried to refute:** if any block beside it is as high (grass, a log rim) it walks off over that, so ordinary fields and paths on flat ground are fine; that is why it is C. The standing shuffle uses the same moves. The unit tests cover part-blocks of 1, 4 and 8 pixels beside a wall, not 15 with a drop. BUGS 412 and 416 (R2-21) made these blocks ground and repaired the drop for the low ones only.
**Fix:** let the over-the-edge move (and over the top) be used from a flat part-block of any height; the code that moves the body there already reads the block's real top height. Smaller still: when the start has no move at all, use `startsBeside`, so it at least steps off. No other change in play.

(Reader's file 06 no. 2.)

### R22-32 (C, proven): an ant on top of leaves never walks again

**In play (2026-12-21):** C. the player uses a spawn egg or `/summon` on a tree's crown or on a hedge or roof of leaves. The ant stands there for good (only at the very rim, with ground within 12 blocks below, does it step off and drop).
**Where:** `F/nav/LevelCellMap.java:60-70` (`isSolidFace`), `106-130` (`lowTop`); `F/nav/AntPathFinder.java:445-460` (`landing`); `F/nav/AntNavigator.java:695-703`, `778-809`.
**Proof:** A floor must be a "sturdy" face. Vanilla's `LeavesBlock.getBlockSupportShape` returns an empty shape, so its top is never sturdy; and `lowTop` leaves out full cubes. So the ant has no floor under it and no start; `startsBeside` asks the cells beside it, which have leaves under them too, and finds none, on the level or a step up. Every `moveTo` then fails.
**Tried to refute:** ants never plan a walk onto leaves and the shuffle does not step onto them, so only the player puts one there: rare. The mod's own tree leaves (`TreeLeavesBlock`, `AcaciaLeavesBlock`) are not vanilla `LeavesBlock` and do not empty that shape: their full cubes ARE a floor and are sound. So this is about vanilla leaves only.
**Fix:** count the top of a full-cube block as a floor whether or not vanilla calls it sturdy (one line in `isSolidFace`, for the top face). Ants could then also walk over leaves.

(Reader's file 06 no. 3.)

### R22-33 (C, proven): an ant or termite the player named with a name tag, or put on a lead, vanishes into the colony's numbers, and the name, the tag and the lead are lost

**In play (2026-12-21):** C. The player names an ant with a name tag (or ties a termite to a fence), walks more than about 80 blocks away for a couple of minutes and comes back. The named ant is gone. No body, no message; the nest has a nameless ant instead, and the tag or lead is used up. Near the nest it can also happen, more rarely, when the colony has more real insects than it wants and the named one is out of sight.
**Where:** `F/entity/AbstractAntEntity.java:572-586` (`mayGoIntoNest`, `staysABody`), `F/colony/AwayLife.java:294` and `:327-342`, `F/colony/AwayLife.java:542-558`, `F/colony/Population.java:639-674` and `:729-756`.

**Proof:**
- A name tag works on every living thing: `NameTagItem` sets the name and "never despawn", and uses the tag up. A lead works on every mob that is not a monster (`Mob.canBeLeashed`). The insects override neither.
- `staysABody` keeps an insect real only while it is stung, held in jaws, has an open wound, or for a set time. `mayGoIntoNest` adds loads, riding and clamps. Neither asks about a name or a lead.
- Player away: once no watcher has been near for the grace minute, `AwayLife.foldLoaded` goes over every loaded insect of the colony, asks only `frozenOf` (which asks `staysABody`) and whether a player can see it, counts it in and calls `discard()`. Land unloading does the same through `freeze`, `foldIn` and `cameBack`.
- What is written down is caste, age, load, last meal and lost legs. `comeOut` makes a brand-new insect with no name.
- `discard()` drops nothing: Minecraft drops a lead from the mob's own tick or a player's click, and the removed mob gets no more ticks.
- So after any longer trip away it happens every time, to every named or tied member of a colony.

**Tried to refute:** Only `HiddenTrips.java:186` asks about a lead (a tied termite takes no hidden trip); nothing on the paths above does. The mod already has a rule for "the player's own" (`F/animal/PlayersOwn.java`), but only the hunters ask it. No plan or design note says named ants may go. The queen and king have no caste for the numbers and keep their names. It is not in the open list; R20-57 (bees) and R21-39 (tadpoles) are the same fault in other animals, both graded C, so this one is too.

**Fix:** `staysABody` also says yes for an insect that is the player's own (`PlayersOwn.is(this)`), leaving out the test bench's labels (`Labels.isLabelled`), which are names too. That covers all the paths at once. It changes play a little: a named or tied ant stays a real insect while its colony is far away (it stands in loaded land and ages and hungers as real ones do).

**For Astra:** yes (only if the check is put in `Population` or `AwayLife` instead)

(Reader's file 07 no. 1.)

### R22-34 (C, proven): a Matabele with a termite's jaws locked on its leg is whole again after the player walks away (R3-38 fixed by half)

**In play (2026-12-21):** C. After a raid an ant limps home with a termite soldier, or its dead head, locked on its leg. The player goes more than about 80 blocks away for a couple of minutes, before nestmates have taken it off, and comes back: the ant has nothing on its leg and walks at full speed. Nestmates never had to bite it off, and the leg that care would sometimes cost is never lost.
**Where:** `F/entity/AbstractAntEntity.java:572-586`, `F/colony/AwayLife.java:294`.

**Proof:**
- `mayGoIntoNest` asks `!clamp.isOn() && clampingOn == null`, so near a player a clamped ant stays real. `staysABody` does not ask either.
- `AwayLife.frozenOf:294` (player far, land unloading, stray) asks only `staysABody`. The clamped ant is therefore written down as a plain adult and discarded.
- `Frozen` keeps its lost legs but has no place for a clamp, and `comeOut` makes a new ant with none.
- R3-38's fix says a foe's jaws on it keep it a body. That holds for the pinning grip (`pinnedBy`), not for a clamp.
- It happens to every clamped ant that is still clamped when its colony goes far. An ant that also has an open wound is spared, as the wound keeps it real.

**Tried to refute:** The clamp is saved with the body (`Clamp.save`), so land that unloads for less than a minute loses nothing. A care job (`ClampCareGoal`) may have cleared it first, but only for an ant already at rest in the nest. The other half, the living soldier vanishing off the leg, is R6-4 and already open; this is the ant's side only.

**Fix:** move the two clamp questions from `mayGoIntoNest` into `staysABody` (`mayGoIntoNest` asks `staysABody` anyway). This also settles R6-4 for this path. No other change to play.

**For Astra:** yes (it touches how a clamped termite soldier folds)

(Reader's file 07 no. 2.)

### R22-35 (C, likely): the Matabele queen, "who never leaves her room", can be drawn out of it by the player she stings

**In play (2026-12-21):** C. in survival the player digs into a Matabele nest, comes within 3 blocks of the queen and backs away slowly, keeping near her. She comes after him, out of her room, for as long as he stays within 3 blocks. When he is gone she walks back.
**Where:** `F/fight/NestDefence.java:411-425`, `:447`, `F/entity/goal/FightGoal.java:386-390`, `S/entity/MatabeleQueenEntity.java` (goal table: fight 1, back to her room 2).
**Proof:** 1. Each second the defence orders her to fight round `queen.blockPosition()`, where she stands at that moment, not round her room. 2. "May she attack him" is also measured from where she stands. 3. Out of reach of her jaws, `fight` walks her to him. 4. The next order is centred on her new place, so the 3 blocks move along with her. 5. The goal that takes her back ranks below the fight, so it waits.
**Tried to refute:** she is slow and a player who simply walks off is out of her 3 blocks at once, which is why this is rare. Creative players are left out. I found no check of her room anywhere on this path.
**Fix:** centre her order on the middle of her finished room (where she stands only if she has none). She then stings who comes to her and stays in. A small change of play, towards what the comments say was decided.

(Reader's file 08 no. 3.)

### R22-36 (C, proven): one animal or armor stand beside a gallery stops all of a termite nest's digging

**In play (2026-12-21):** C. the player has a cellar, a pen or a tunnel where the termites want to dig past. An armor stand, a penned animal or a villager stands in the block next to the one they are opening. One or more workers bite that block for ever, it stays cracked, and nothing after it in the plan gets dug while the creature stands there. The same holds for as long as the player himself stands in that block to watch.
**Where:** `F/colony/NestWalls.java:301-336` (no plate, no bite), `:357-363` (not over a stranger), `F/entity/goal/DigGoal.java` (`tick`: `stuckTicks = 0`; `bite`: the last bite is held), `F/colony/Nest.java:1147-1165`.
**Proof:** 1. Before the last bite the open side is plastered with mud; `plate` refuses while any living thing not of the colony is in that cell (an armor stand counts as one in Minecraft's code: `ArmorStand extends LivingEntity`). 2. The bite is then held, and the digger stays in reach, where `stuckTicks` is set to 0 every tick, so its give-up never comes. 3. The block is still soil with a place to stand, so `firstDiggable` gives this same block to every other digger. The list has one order and no "skip this one".
**Tried to refute:** R5-54 (fixed) is about blocks that are not soil, which are passed over; this one is soil. Opening the night's holes is a separate job and goes on. A passing animal moves off and the digging goes on, so only something that stays does harm.
**Fix:** count the held last bites, and after about half a minute leave the block alone for a while; and let `findDigTarget` pass over blocks this digger leaves alone, or it is handed the same one. Nothing else changes in play.

(Reader's file 08 no. 4.)

### R22-37 (C, proven): a tilapia scooped out of an otter's jaws or a water bug's claws is frozen for good and cannot be killed

**Status (2026-12-21): fixed, another way than proposed: a held tilapia can still be scooped up, but it comes out of the bucket able to move and be hurt (`TilapiaEntity.loadFromBucketTag`), and one already hanging frozen in a saved world is let go when it loads (`onAddedToLevel`).**

**In play (2026-12-21):** C. an otter comes up with a tilapia crosswise in its mouth (or a giant water bug sits sucking a small one). Right-click the fish with a water bucket: you get a tilapia bucket. Empty it into your pond and the fish hangs dead still for ever. It never swims, eats or breeds, no sword hurts it, and it never goes away. Scooping it up again does not help.
**Where:** `S/animal/OtterEntity.java:1171-1174`; `S/animal/GiantWaterBugEntity.java:1699-1702`; `S/animal/TilapiaEntity.java:594-604`
**Proof:**
- The otter's and the bug's `grab` switch the prey's will off (`setNoAi(true)`) and make it unhurtable (`setInvulnerable(true)`) while it is held.
- The held fish can still be clicked: it sits 1.31 blocks ahead of the otter's middle, in front of the otter's own box (`OtterEntity.java:236, 1236-1239`), and the tilapia keeps Minecraft's bucket click (`AbstractFish.java:133-134`; unlike the barb and the others, which refuse it).
- `TilapiaEntity.saveToBucketTag` first calls Minecraft's, which writes `NoAI` and `Invulnerable` into the bucket when they are set (`Bucketable.saveDefaultDataToBucketTag`), and letting it out sets both again (`loadDefaultDataFromBucketTag`).
- Only the holder's `release` or `letGo` ever clears the two, and the fish has no holder now. A fish from a bucket never despawns (`AbstractFish.java:46-52`), and hunters leave it alone as the player's own.
**Tried to refute:** the otter does not run from a player who only comes near (only from a hurt or a danger), and it carries its catch to the bank and eats it there, so there is time. The bug does not keep watch while it feeds (`feeding` never calls `watch`), and takes tilapia up to 0.35 long, so young ones. Nothing in `TilapiaEntity` sets the two back. In creative mode a hit does remove it.
**Fix:** in `TilapiaEntity.mobInteract`, refuse the bucket while the fish rides something (as the barb always does). It changes play only for a fish in a hunter's hold.

(Reader's file 09 no. 2.)

### R22-38 (C, likely): very rarely part of a tree's crown floats beside a pan or an oxbow lake with no trunk under it

**Status (2026-12-21): fixed (d620ccb46): the outer bands of pans and oxbows leave the ground at a planned tree's foot alone, trees from farther chunks too. New land only.**

**In play (2026-12-21):** C. flying or walking into new woodland, the player finds a slice of a big tree's crown, cut straight along a chunk's edge, hanging in the air beside a pan. By my rough estimate (not measured) it is about one pan in a hundred or more in wooded land.
**Where:** `S/worldgen/PanFeature.java:267-283`, `S/worldgen/OxbowFeature.java:307-316`, `S/worldgen/GiantTreePiece.java:214-240` and `:270-272`.
**Proof:** a pan keeps 3 blocks off every planned tree's foot (`TREE_CLEAR`, `OxbowFeature.java:65`), but asks this only for its water, shore and trampled ring (`PanFeature.java:198`, `:367`). The last band, the land past the ring, is cut with no such question (`:267-283`). Its height right past the ring is the water's level plus 1 (`:277`), and ground up to 5 blocks over the water is cut (`:278`, `UNEVEN` is 3), so ground 3 or more over the water loses 2 blocks or more. The oxbow's outer band does the same (`OxbowFeature.java:307-316`: ground 3 over goes down to 1 over). Pans and oxbows are laid before trees (step `lakes`, then `surface_structures`). When the tree comes, `cutAway` finds two blocks of air under one trunk column, where the land's own height says there is ground, and leaves out the whole tree (`GiantTreePiece.java:234-236`). But each chunk asks this for itself, when it is made. A neighbour chunk made before the pan saw the ground whole and has already put in its share of the crown.
**Tried to refute:** a cut of only 1 block is harmless (`cutAway` wants two blocks of air, and the trunk fills down). The pan's look at what stands over the ground does not help: the trunk is not there yet. The neighbour also put the tree on the waiting list for the tree book, so the "trunk cut through" look at dawn (`Forest.java:912`) probably brings the leftover crown down. I read that path but did not prove it for this case, so the slice may last only until the next dawn. Not the same as R8-4 (holes cut in crowns whose trunk stands).
**Fix:** in both outer bands skip a column where `keepout.at(x, z)` is true, as the inner bands do. No change to how the game plays; the slope past the ring keeps a small step round such a tree.

(Reader's file 10 no. 1.)

### R22-39 (C, proven): a calf born in the player's gemsbok pen vanishes when the player goes on a trip

**Status (2026-12-21): half fixed: the young of a kept animal are marked kept too: a gemsbok's calf and a crab's babies from their mother, crocodile hatchlings from the mother guarding the nest near by, tadpoles from the father guarding the eggs near by. Left out: snail and catfish young, since their eggs do not know a parent and it would need new saved data.**

**In play (2026-12-21):** C. the player leads a gemsbok cow and a bull home on leads and fences them in. Those two stay for good, since a lead makes them the player's. Two days after they mate, a calf is born. The player walks more than 128 blocks off and comes back: the pair stands there, the calf is gone. So it goes with every calf, and the herd never grows. The same with tadpoles, crabs, snails, catfish and crocodiles hatched from animals the player led home or named.
**Where:** `savanna/src/main/java/com/antcolonies/savanna/animal/GemsbokEntity.java:793-812` (`giveBirth`), `:923` (who may go); the same gap in `block/FrogEggsBlock.java:127-147`, `block/CrocodileNestBlock.java:198-217`, `animal/CrabEntity.java:235-255`, `framework/.../animal/EggClutchBlock.java` `hatch`
**Proof:**
1. `SavannaEvents.onDespawnCheck` (234) marks an animal on a lead as kept for good (R20-28).
2. `giveBirth` makes the calf with its size, age and mother, and never asks whether the mother is kept.
3. `removeWhenFarAway` is true for a calf with no name more than 96 blocks away; the gemsbok's group goes at 128 (`SavannaMobCategories`), and Minecraft then takes it away at once (`Mob.checkDespawn`, 755). Every time, as long as the land is still ticking when the player is 128 blocks off (an ordinary setting of 10 or 12 chunks is 160 or more).
**Tried to refute:** R21-40 is the same fault and was fixed for tilapia only (`TilapiaEntity.java:480`). Impala, warthogs, buffalo, elephants and eagles are never taken away, so their young are safe. Leading or naming the calf saves it, but nobody is told.
**Fix:** at a birth, a kept mother's young is marked kept, as the tilapia's (one line in `giveBirth`; the crab's and the egg blocks' the same, the clutch remembering it). It changes play only for kept animals.

(Reader's file 12 no. 3.)

### R22-40 (C, proven): an eagle chick the player has named loses its name when it leaves the nest, and later vanishes

**Status (2026-12-21): fixed: the young eagle keeps the chick's name (a lead falls off as an item), and one with a name never leaves (a lead keeps it only while it is tied): its days at home over, it gives up the nest and lives on round the old tree (`MartialEagleEntity.settle`).**

**In play (2026-12-21):** C. the player climbs to an eagle's nest and gives the chick a name tag. When it is grown enough to fly, a young eagle with no name stands in its place. Some days later that one flies off and is gone for good, though a named animal is kept for ever everywhere else in Minecraft.
**Where:** `savanna/src/main/java/com/antcolonies/savanna/animal/MartialEagleEntity.java:773-791` (`fledge`), `:375` and `:420` (a leaving one is taken out of the world)
**Proof:**
1. A grown chick is swapped for a new animal (`MartialEagleChickEntity.grew` calls `fledge`, which ends in `chick.discard()`). The new one is given its place, sex, nest and home, and nothing else: no name, no lead.
2. After its days at home it is marked as leaving. A leaving eagle is removed as soon as no player is near enough to see it, and is not let back in after a load. Neither place asks whether it has a name, so naming the young eagle again does not save it either.
3. It happens every time.
**Tried to refute:** R21-39 was this same fault for the tadpole that becomes a frog, and is fixed there only (`TadpoleEntity.java:220-233`). That unnamed eaglets leave is meant (so they do not pile up).
**Fix:** hand the name over in `fledge`, and let a named or leashed one stay round its nest instead of leaving. It changes play only for eagles a player has named.

(Reader's file 12 no. 5.)

### R22-41 (C, proven): the savanna's food plants cannot be planted on hoed soil, and bone meal does nothing to them

**Status (2026-12-21): fixed (d620ccb46): the melons, raisin, natal plum and kei apple take hoed soil, and bone meal moves a young plant one stage on, up to grown, never to fruit.**

**In play (2026-12-21):** C. the player hoes a bed beside water, as for any crop, and tries to sow what the savanna gave: tsamma melon or horned melon seeds, raisin berries, natal plum or kei apple seeds. Nothing happens on the hoed soil. Set on plain dirt they do take, but bone meal on them does nothing at all, and a horned melon needs about 12 days to its first fruit. Minecraft's own seeds want hoed soil, its sweet berries take it too, and both answer to bone meal.
**Where:** `savanna/src/main/java/com/antcolonies/savanna/block/plant/HornedMelonBlock.java:98`, `WoodlandBushBlock.java:101`, `WoodlandFlowerBlock.java:98`, `block/bush/RaisinBushBlock.java:132`, `block/thornveld/CreepingPlantBlock.java:98`; `block/plant/WoodlandSeedItem.java:37`
**Proof:**
1. Each of these asks only whether the block under it is in Minecraft's `dirt` group (the tsamma also `sand`). Farmland is not in that group (looked up in the 1.21.1 jar), and the mod's addition to the group does not add it.
2. Minecraft's own bushes and berries ask for that group or farmland (`BushBlock.java:22-24`).
3. Only the grasses, algae, mushrooms and fig and doum fruit answer to bone meal; none of the five classes above does, and the one bone meal event in the mod is for trees. It happens every time.
**Tried to refute:** the seed item's note says "on grass or dirt like a sapling", so plain dirt is meant to work; nothing says hoed soil is meant to be refused, and Minecraft's saplings take it too. No message tells the player why it fails.
**Fix:** let the soil questions also take farmland (one word in each), and let bone meal move a young plant on a stage. It changes play in the player's garden only.

(Reader's file 12 no. 6.)

### R22-42 (C, proven): the deadwood flats' "age and thirst" also kills the gemsbok in the player's own pen

**Status (2026-12-21): fixed: the flats' toll (`GemsbokEntity.weakest`) skips every gemsbok marked as kept: named, once on a lead, or a kept cow's calf grown up.**

**In play (2026-12-21):** C. the player lives on the deadwood flats and has led four or more grown gemsbok into a fenced yard. On about every second morning one lies dead in it for no reason to be seen, though nothing got in, until the herd is down to three. A name tag spares an animal, but nobody tells the player that.
**Where:** `savanna/src/main/java/com/antcolonies/savanna/animal/GemsbokEntity.java:816-835` (`toll`), `:842-850` (`weakest`)
**Proof:** once a morning the herd's leader draws a chance and picks the oldest grown one that is calm, under open sky and has no name (`:847-849`); a leash or having been led (what R21-40 made the sign of a player's animal) is not asked. It is then hurt by the greatest number there is (`:832`). It happens only in that one land, and only to herds of `TOLL_HERD` grown ones or more.
**Tried to refute:** the toll itself is planned, for wild herds, so that vultures have food; the plan's own spared list (leader, hidden calf, named) shows a player's named animal was thought of. A roof over the pen spares them too.
**Fix:** leave out of `weakest` any animal kept by a player (the same question the despawning asks). No change for wild herds.

(Reader's file 12 no. 9.)

### R22-43 (C, proven): four animals' looks, and the tumbleweeds, can still stop the game for a quarter of a second to 1.6 seconds at the edge of new land

**Status (2026-12-21): half fixed: the crocodile's part is done: its looks for a sand bank and for a nest spot ask that the land round each spot is made too (`LandReady.round`, 3 and 6 blocks). The impala, the python and the tumbleweeds are not in this fix.**

**In play (2026-12-21):** C. the player flies or rides over land never seen before. Every animal and block stands still for a moment, then goes on. In the 26 logs these five places did it 12 times, 5.8 seconds in all, the longest 1.6 s: about one hiccup in every second session.
**Where** (all in `savanna/src/main/java/com/antcolonies/savanna`):
- `animal/ImpalaGoals.java:981-982`, an impala picking its place at the water: 5 times, 250 to 649 ms
- `animal/RockPythonMind.java:530-533`, a python picking where to go: 1,628 ms and, very likely, 260 ms (that log's stack is
  cut off before the animal's name)
- `weather/DrylandsWeather.java:226`, a tumbleweed put down: 309 and 337 ms
- `animal/CrocodileEntity.java:1458-1460` with `2018-2025`, a crocodile looking for a sand bank: 113 and 596 ms
- `animal/ImpalaGoals.java:1221-1231`, an impala looking for shade: 223 ms

**Proof:** the evening fix of 2026-12-18 made the game ask "is this land made yet" (`LandReady`) before reading a column.
These five ask it for the spot itself and then read the blocks **beside** it, which may lie in the next chunk, not made yet;
the server then waits for that chunk.
- Impala, water: `Grazing.bankStand` checks its own column (`Grazing.java:193`), then line 982 reads the water one block to
  the side, unchecked. The logs' stacks name this very read (`getFluidState` straight from `alongShore`), and `git` shows
  these lines are the same as when they were logged.
- Impala, shade: line 1226 reads the height of 49 columns up to 3 blocks round a checked one.
- Crocodile: line 1443 checks the spot, `waterBeside` then reads 3 blocks round it.
- Tumbleweed: `top` checks the spot (line 232), `noCollision` then looks at every block its body touches.
- Python: Minecraft's own `LandRandomPos` looks at a spot up to 32 blocks off and the blocks beside it
  (`GoalUtils.hasMalus`), with no check at all.

An animal only moves once the land within 2 chunks of it is made (`ChunkMap.prepareEntityTickingChunk:385`), so only looks
that reach past 32 blocks can meet this: the impala's water (64 and 8 more), its shade (32 and more), the crocodile's bank
(64), the python's walk (32 and the block beside). The tumbleweeds are put up to 72 blocks from the player.
**Tried to refute:** the build check `LandReadyTest` only catches the wrong question, not a missing one. The lion had this
same fault and was given the right check for its whole body (`LionGoals.java:717-722`); nobody did it for these five. The
elephant's look for water (72 blocks) checks every column it reads: sound.
**Fix:** ask `LandReady.box` / `LandReady.round` for the few blocks read, as the lion does; for the python, look at most
24 blocks off instead of 32. The only change in play: a python's walks out are a little shorter.

**Status (2026-12-21, `claude/fix-freezes-6883be`): half fixed: the impala's water and shade, the tumbleweed and the python. Open: the crocodile's two searches (fixed apart, by the session on the crocodile).**

# The other lines, one entry each (none is a new bug)

(Reader's file 13 no. 1.)

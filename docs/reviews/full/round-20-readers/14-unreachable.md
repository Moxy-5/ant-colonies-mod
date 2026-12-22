# Reader 14: animals that want a place they cannot reach

Read (by reading only, nothing run): vanilla `PathNavigation`, `Path`, `PathFinder`, `GoalSelector`, `Mob`, `MeleeAttackGoal`, `AvoidEntityGoal`,
`RandomStrollGoal`; `F/animal` `TrueFloors`, `SeekMateGoal`, `GuardPlaceGoal`, `GoExactly`; in `S/animal` every goal and mind of the land and river
animals, the fish, the insects, the bees' bodies, the moth, the vulture and the eagle; in `S/weather` the tumbleweed and the dust devil.

The vanilla facts all of this rests on (looked up): a mob may look at `follow range x 16` squares in one search (`PathNavigation` constructor). A goal
that cannot be reached uses up that whole allowance. `PathFinder.findPath` then gives the way to the nearest square and `moveTo` answers true for it.
Once the animal stands on that square the next search gives the same one-square way again, and only then does `moveTo` answer false (`PathNavigation:203-213`,
`Path.sameAs`), after doing the whole search. So "if `isDone()`, plan again" is a full search at every turn of the goal for as long as the goal lasts,
and only a goal that reads the answer finds out.

S = `savanna/src/main/java/com/antcolonies/savanna`, F = `framework/src/main/java/com/antcolonies`.

### 1 (B, proven): a piglet or a fawn that cannot get to its mother stands at the obstacle for good and searches ten times a second
**In play:** put a fence between a sow and her piglets (or an impala ewe and her fawn), or let one drop into a hole two deep, or put
the mother in a boat. The young one walks to the nearest point and stands there, day and night; it never grazes or lies down while she
is in reach of its search (48 blocks piglet, 64 fawn). Each such young one asks for a full route search every second tick, and a sow's
whole litter does it together.
**Where:** `S/animal/WarthogGoals.java:668-685`, `S/animal/ImpalaGoals.java:443-455`; the same line without the timer in the
watching goals, `WarthogGoals.java:444-448` and `ImpalaGoals.java:360-364`.
**Proof:** `if (--repath <= 0 || getNavigation().isDone()) { repath = 10; ... moveTo(...) }`. At the obstacle the way found is only the
square it stands on, so `isDone()` is true at the next turn and the timer of 10 never counts. The goal's `canContinueToUse`
(`ImpalaGoals.java:422-427`) only asks whether the mother lives. Nothing counts tries or time.
**Tried to refute:** whether `moveTo` answers false (its answer is not read here); whether the mother is dropped as "not reachable" (no,
chosen by distance and home only); whether the goal under it (its own day) could run (it holds the legs, and it never ends). A mother who
comes back to the obstacle within 2.5 blocks ends the search, not the parting.
**The otter pup too:** `S/animal/OtterEntity.java:1518-1584` (`FollowFamilyGoal`): cut off from the nearest grown otter (within 20 blocks) it stands at the
fence with no give-up, and never rests or swims about, as the goal stands above those. Its searches are on a half-second timer, so it costs little.
**Fix:** take `|| isDone()` out (one search a half second is plenty behind a walking mother), and let the goal step aside when it has come
no nearer for 10 s, for a minute, so the young one grazes and lies down where it is. The warthog has the piece already (`WarthogGoals.Nearing`,
"ticks since it last came a block nearer", R14-4); moved into a shared helper it also covers findings 2, 3, 4 and 9. Plays the same when she can be reached.

### 2 (B, proven): a hyena cut off from its clan's leader searches every single tick, and never drinks, wanders or lies down
**In play:** a hyena behind a fence, in a pit, or on the other side of water from its leader (10 to 32 blocks off) stands at the obstacle
staring. It does so all night, and all day too if it was on its feet when it got cut off.
**Where:** `S/animal/SpottedHyenaGoals.java:421-443`.
**Proof:** `tick()`: `if (h.onFeet() && (h.getNavigation().isDone() || h.tickCount % 10 == 0)) moveTo(leader)`. The hyena's goals run every tick,
so at the end of a route that falls short this is a search a tick, 896 squares each (follow range 56), the second dearest search of the land
animals. `canContinueToUse` (431-435) ends only when the leader is gone, fights, or is within 5 blocks. It stands above the day goal.
**Tried to refute:** `leader()` changes only when the leader dies or is out of the 32 blocks; `h.down() && restTime()` in `canUse` spares only one
already lying.
**Also found by reader 3** (`03-hunters.md`, 4): count it once.
**Fix:** as finding 1: drop `isDone() ||`, and step aside for a minute after 10 s no nearer.

### 3 (B, proven): a gemsbok cut off from its herd never grazes, drinks or lies down again
**In play:** lead one gemsbok into a pen, or fence off a piece of the plain: the one whose herd stands more than 10 blocks beyond the fence (a
calf 5) stands at the fence for as long as they are within 32 blocks. No tick cost worth naming (one search a second).
**Where:** `S/animal/GemsbokGoals.java:136-169`.
**Proof:** `canUse` asks only the distance to `anchor()`; `tick` sends it every 10 goal ticks; `canContinueToUse` ends only within 5 blocks, past 64, or
with the other one dead. The goal weighs more than the day goal that grazes, drinks and lies, both hold the legs, so the day goal never gets a turn.
**Tried to refute:** the anchor is its nearest leader by distance alone and is not asked whether it can be reached; `isResting()` spares only one
already lying.
**Fix:** as finding 1. (Same goal, rare: a cow more than 64 blocks from her hidden calf starts and drops this goal every other tick, because `canUse` has no
far limit and `canContinueToUse` has one; give `canUse` the same 64.)

### 4 (B, proven): a boar whose sow is behind a fence spends every afternoon at that fence, searching ten times a second
**In play:** a player who pens one sow sees the wild boar stand at the fence from about 14:00 until dusk, every day, neither grazing nor drinking.
**Where:** `S/animal/WarthogBirths.java:365-382`.
**Proof:** within 10 blocks: `if (tickCount >= until || isDone()) moveTo(sow)`; farther: `if (isDone() || ...)` a new random place toward her. At the fence both
are true at every goal turn: a search (512 squares) every second tick. There is no count of tries; the visit ends only when she is dead, not ready, or
his day is over (`stop`, 386-390), and he tries again the next day.
**Tried to refute:** the sow is picked by readiness and distance, not by a route; "one visit a day" limits the number of visits, not their length.
**Fix:** the same `Nearing` helper: no nearer for 15 s, given up till tomorrow (the log line for it is already written).

### 5 (C, proven): a herd ram goes for the same ewe he cannot reach over and over, all day
**In play:** one ewe of his herd shut in or fallen into a pit, more than a stray's distance from the herd: he trots to the obstacle, stands there 40 s, stops, and
sets off for her again half a second later. He does not graze or rest in the shade while she stays there. The same with a rival ram across a river.
**Where:** `S/animal/ImpalaRams.java:193` (chosen when `tickCount - herdedAt >= HERD_EVERY`) and `:301` (the only place `herdedAt` is set: when he has got round her).
**Proof:** a round that runs out of time leaves `herdedAt` as it was, so line 193 allows the next one at once.
**Tried to refute:** the goal's time limit does end each round (40 s, a chase 60 s), so it is not one endless walk; a rival he gets within 8 blocks of is remembered as seen off.
Searches are on a timer, so it costs little.
**Fix:** set `herdedAt` when a round ends without her too, and remember the rival for the day the same way.

### 6 (C, likely): "the last bit straight on" has a limit for the warthog and none for the tortoise and the hare
**In play:** a tortoise whose sleeping, basking or drinking spot lies just the other side of a fence walks on the spot against the fence, for the rest of the night or day
(never pulling in its head to sleep); a hare the same all day at its form.
**Where:** `S/animal/LeopardTortoiseGoals.java:200-203` and `:280-282`, `S/animal/ScrubHareGoals.java:241-244`. The warthog was given `STRAIGHT_MOST` for exactly this
(`WarthogGoals.java:64,791,890`).
**Proof:** route done and within 2 blocks: `setWantedPosition` every tick, and the branch that counts tries is never reached.
**Tried to refute:** the unsettled step is how often a route that falls short ends within 2.0: straight across a one-block fence the squares' middles are exactly 2.0 apart, so it
turns on which side of its square the animal stopped; at a corner post it is 1.4 and always happens.
**Fix:** the same count of 50 ticks, then the "out of reach" branch that is already there.

### 7 (C, proven): a buffalo or lion whose place is out of reach stands waiting for the whole part of the day
**In play:** a buffalo fenced in away from its herd's pan stands; it does not graze, drink or lie where it is, except when mates move. A lion the same: it does not lie down in the pen, it stands.
**Where:** `S/animal/BuffaloGoals.java:423-438`, `S/animal/LionGoals.java:516-533`.
**Proof:** `cannotReach` waits 600 ticks and then goes for the same `stand` again; only a new part of the day chooses another, round the same home, which is just as far out of reach.
`BuffaloGoals.java:425-430` shows the wanted answer for a small step ("it grazes, or lies, where it is"), but a trip does not get it.
**Tried to refute:** the wait itself is meant (its comment says so, R9-16) and costs nothing. What is not meant is that no grazing or lying follows, however often it fails.
**Fix:** after the second failure for the same place, take the ground it stands on as its place for this part of the day.

### 8 (C, proven): a buffalo calf within 10 blocks of its mother walks straight at her and never round anything
**In play:** a fence, a wall or a two-block ledge between a calf and its mother: it pushes against it for as long as she stays, though a gate stands open five blocks along.
**Where:** `S/animal/BuffaloGoals.java:880-888`.
**Proof:** `dist > CALF_ROUTE` (10) plans a route; nearer it stops its route and steers straight (`setWantedPosition`), every tick, with no look at whether it moves.
**Tried to refute:** `horizontalCollision` is not read there; steering does not jump a fence.
**Fix:** plan a route as well when it bumped (`horizontalCollision`) in the last second.

### 9 (C, proven): a mother crocodile more than 6 blocks from her nest, and shut off from it, stands at the obstacle for good
**In play:** build a wall or fence between a crocodile and her nest while she is off it, or lead her out: she presses at the nearest point day and night. She does not sun
herself or go to the water, and (as any guarding mother) does not hunt. If the nest is dug up meanwhile she goes on guarding the empty spot. The hatchlings kept from
their nursery place and the bullfrog father kept from his eggs stand the same way, only until their days of care are over.
**Where:** `F/animal/GuardPlaceGoal.java:41-64`; used at `S/animal/CrocodileEntity.java:342` and `:358`, `S/animal/BullfrogGoals.java:97`.
**Proof:** `canUse` and `canContinueToUse` ask only "too far from the place". `tick`: `if (tooFar && (isDone() || tickCount % 20 == 0)) moveTo(place)`: at the obstacle a search
every second tick (for her 64 x 16 = 1024 squares). It is her goal number 0 and holds the legs, so mothering, sunning and going to the water (1, 1, 2) get no turn. The
only place that forgets a nest that is gone is `CrocodileBreeding.java:273-276`, inside the mothering goal, which is then never asked.
**Tried to refute:** `guardPlace` (`CrocodileEntity.java:508-516`) drops the nest only while its land is not loaded (R9-10). R9-8 lists other crocodile walks, not this one. Within 6 blocks
she is free, but then the mothering goal takes a hatching nest she cannot get to again and again (`CrocodileBreeding.java:277-280`, `:302-323`: a minute's try, then at
once the next; only a nest *spot* is remembered as failed).
**Fix:** in `GuardPlaceGoal`: no `isDone() ||`, step aside for a minute after 10 s no nearer; and let `guardPlace` itself see that the nest block is gone. No change when she can get there.

### 10 (C, proven): a courting animal that cannot reach its nearest mate tries that same one for ever, and never one it could reach
**In play:** two crocodiles, monitors, bullfrogs, crabs, snails, catfish or tilapia with the nearest ready mate behind a fence or in the next pool: the suitor stands at the fence two minutes at a time, a
two-second pause between. A second mate beside it, a block farther than the first, is never asked, so the pair you expect does not breed. A male crocodile does not hunt meanwhile.
**Where:** `F/animal/SeekMateGoal.java:48`, `:54` (`GIVE_UP`), `:69-76`, `:118-136`.
**Proof:** `findMate` takes the nearest by distance. Giving up (1200 goal turns, two minutes) ends in `stop()`, which clears the partner and remembers nothing; at the next look the nearest is the same one. While it
lasts both are marked as each other's partner, and `findMate` passes over anyone with another partner, so a suitor inside the pen is refused too.
**Tried to refute:** R10-15's fix limited the searches (twice a second), and it is right; it did not give a memory. The try ends if one of the two is no longer ready to breed.
**Fix:** remember the mate given up on for five minutes and leave it out in `findMate`. One change covers all seven kinds. Pairs form more readily by fences; nothing else changes.

### 11 (C, proven): fish, crabs, snails, monitors, hyenas and vultures go back to the same food out of reach and pass over the food beside it
**In play:** a tilapia in a pond with a second pool of thick algae beside it swims at the bank between, waits 5 to 15 s and swims at it again: it never feeds on the thinner algae in its own pond. A crab, a snail, a monitor, a
bullfrog, a hyena or a flock of vultures does the same with food behind a fence or glass. None starves (hunger kills none of them); the player sees an animal busy at a wall.
**Where:** `S/animal/GrazeAlgaeGoal.java:68-75, 94-97, 160-181`; `S/animal/CrabPickGoal.java:93, 117`; `S/animal/SnailGrazeGoal.java:41-70`; `S/animal/MonitorEntity.java:1530-1535`; `S/animal/BullfrogGoals.java:383-390`;
`S/animal/SpottedHyenaGoals.java:395-397`; `S/animal/VultureGoals.java:94-95`.
**Proof:** each gives up its try (5 to 45 s), then only waits (5 s to a minute) and chooses by the same rule again: the nearest, for the tilapia the *thickest*. An unreachable mat is never eaten, so it stays the thickest.
**Tried to refute:** the waits are there on purpose ("so it never stays on prey it cannot reach", `MonitorEntity.java:1534`) and do bound it; but the next choice is the same one. If the animal strolls off in between, another may be nearer.
**Fix:** remember the one place or animal given up on for about five minutes and leave it out of the choice. The mod does this already in seven places to copy from: `PreyInsect.noWay`, the catfish's `tried`, the
otter's `gaveUpOn`, the eagle's `leftHare`, the spider's `leftPrey`, the moth's `remember`, the honey badger's prey.

### 12 (C, likely): an eagle fetching a stick it has no clear glide down to circles over it until dark, and picks the same one the next day
**In play:** a stick or dry tuft on the ground in a walled yard or a narrow gully near a nest being built: an eagle circles low over it for hours, does not hunt, and the nest is not finished while that stick lies there.
**Where:** `S/animal/EagleMind.java:1719-1752` (`flyTo`), `:1657-1664` and `:1682-1690`, `:669-721` (`searchForLoad`).
**Proof:** the load is the nearest one open to the sky; no one asks whether a glide down to it is clear. `flyTo` tries a planned flight every 10 ticks; with none it flies out 16 blocks and tries again, with no count.
The trip ends only when the load is gone, at night, or when its land is not loaded (1659-1664, 1683) or a player stands by it (1722). Nothing is remembered, and the search starts at the nearest again. While fetching it does not look for prey (1665 asks only on the way home).
**Tried to refute:** an open stick is always reachable, and as it circles it comes at it from other sides, so one wall or trunk does not matter: it needs blocks two or more high close on every side. How often a stick lies so is the step not settled. Its perch is
the highest top of its tree, open above, so the same loop on the way home needs a player's roof over the tree.
**Fix:** after 30 s without a clear way down drop the load, and leave that spot out for a day (as `leftHare` does for a hare).

### 13 (B, proven that it searches at every turn; what that costs was not measured): "plan again when the route is done" is in over thirty places, and one shared fix covers them all
**In play:** nothing to see by itself: a slower game for as long as an animal stands at a fence. Worst when several do at once: a cheetah after your penned impala (1024 squares, 20 times a second, for up to a minute and a half), a clan of
hyenas at a carcass behind a wall (896 each, 45 s), a sow's litter (finding 1).
**Where:** the line `isDone() || every so many ticks` followed by `moveTo`, in goals that run every tick: `S/animal/CheetahHunt.java:363`, `CheetahGoals.java:73, 170`; `SpottedHyenaGoals.java:125, 172, 227, 402, 439`; `VultureGoals.java:143`; `GemsbokGoals.java:74`; `BullfrogGoals.java:840`,
`BullfrogEntity.java:701`; `CrabPickGoal.java:148`; `CrocFlySnapGoal.java:140`; `CrocodileBreeding.java:433, 476, 513, 680`, `CrocodileEntity.java:2112, 2166, 2189, 2313` (these are R9-8); the fish: `BarbFeedGoal.java:171`, `DungPickGoal.java:145`, `DistichodusGrazeGoal.java:147`, `GrazeAlgaeGoal.java:110`,
`TadpoleGrazeGoal.java:124`, `HideInCoverGoal.java:124`, `TilapiaNestGoal.java:121, 169`, `CatfishEntity.java:225`, `CatfishScatterEggsGoal.java:105`. At every second tick: `ImpalaGoals.java:447`, `WarthogGoals.java:269, 672`, `WarthogBirths.java:369, 375`, `F/animal/GuardPlaceGoal.java:62`.
**Proof:** the vanilla facts at the top: at the nearest square `isDone()` is true at every turn, and the search is made before the answer is known. `PathNavigation.createPath:162` gives an old route back only while it is not done.
**Tried to refute:** most of these end by themselves (their time limits are right, see Sound), so this is cost, not a hang; when the way is open none of it happens. The repo's own measure of a failed search is 13 to 57 ms, but that is the termites' search on more squares; for an animal on open ground it should be less. To measure
before fixing: one cheetah, three penned impalas, F3's tick time.
**Fix (one place, all of them):** in the shared walking legs (`F/animal/TrueFloors.java`, `Ground` and `Amphibious`, `createPath`): remember the last search that fell short (from which square, to which square, when). Asked again from the same square for a target within a block of it inside half a second: answer "none" without
searching. The fish use Minecraft's own water legs and need the same few lines there. It is the cure R2-1 chose for the termites' legs, and it makes R9-8 cheap too. Play does not change: such an animal stands still either way.

## Found by other readers as well (count each once)
2 = `03-hunters.md` 4. 5 = `04-impala-gemsbok.md` 6. 6 = `05-warthog-tortoise.md` 3 (it holds that the fence case always comes within the 2 blocks; I leave that step open, as a route may
stop a little short of the last square's middle). 7 = the smaller form in `02-buffalo-hare.md` 1. 8 = `02-buffalo-hare.md` 2.
Two of this same fault that they found and I had passed over, both seen in the code since: `04-impala-gemsbok.md` 2 (impala kept from their home range never graze) and 7 (a newborn kept from its hiding place never lies down:
`ImpalaGoals.java:568-576` clears its own "given up" mark).

## The two shared fixes, and what each covers
1. **The legs remember a failed search for half a second** (finding 13): the cost in findings 1, 2, 4, 9 and all of 13, and most of R9-8.
2. **"Keeping with someone" steps aside when it comes no nearer** (the warthog's `Nearing`, moved into `F/animal`): piglet, fawn, otter pup (1), hyena (2), gemsbok (3), boar (4), guarding mother and father (9); its counter also fits impala kept from home (`04`, 2).
A smaller third: remember the one given up on, in the choice itself: 5, 10, 11, 12.

## Sound
Read and found to give up properly:
- **Old fixes checked and right:** R14-4 (warthog's flight home), R14-7 (tortoise's plant), R16-8 (crickets and beetles), R9-16 (hippo's way home), R9-28 and R9-32 (otter's catch and prey), R10-15 (snail's eggs, mates' searches), R16-5 (moth), R9-21 to R9-23 (bull shark).
- **Warthog:** flight, night and burrow, waiting for the leader, midday, drink, melons, tusks. **Tortoise:** grazing. **Hare:** bolt, foraging, form (but finding 6).
- **Impala:** regrouping, the ewe's visits, night, drink, midday, giving way, being herded, sparring. **Gemsbok:** its day, leaving water, horns.
- **Cheetah, hyena:** their day, carcass and hunt time limits. **Buffalo:** charge, bunching, drawing back, flight. **Lion:** stalk, fight, ring, hiding, greeting, play, its spot at a carcass, water given up at its hour (the walk to a carcass has no limit: `01-lion.md`, 4).
- **Honey badger:** hive, prey (left for a while), digging, drink, rest, fight. **Python:** its day, hunt, and flight (a second failed route ends it).
- **Vulture:** landing, carcass (35 s, then left a minute). **Eagle:** hunt and hares left alone, a nest with no way in given up, looking for a perch or a new tree.
- **Hippo:** way home, bank rest, nibbling, grazing (a lawn out of reach is dropped), pool, seeing off. **Crocodile:** going ashore (asks if it can be reached), half out, to water, keeping clear, plunge, snapping flies, nest spots remembered.
- **Monitor:** flight, hunt, watching, sunning. **Otter:** hunt, carrying, rest, swimming about, skitter. **Bull shark:** no routes; blocked, it turns. **Bullfrog:** escape, the hunt (it does give up when no route brings it nearer), clouds, wandering.
- **Fish, crab, snail:** each try has its limit (what they choose next: finding 11); fry follow their mother in open water.
- **Insects:** hiding, feeding and fleeing of the shared mind (a place with no way is remembered); field cricket's call, search and hiding; both ground crickets; spider's hunt and burrow (its fence case is R16-10); water bug's crawl; moth's flowers, lights and roost; honey bee (three tries, then home); cicada, dragonfly and beetles (a flight is planned clear or not flown, 5 to 8 tries).
- **Weather:** the tumbleweed and the dust devil go with the wind and want no place; a stuck tumbleweed is taken away.

## Not reached
- Nothing was run and no cost was measured. Boats and leads were followed in the goals only through each animal's "led or riding" checks, not in Minecraft's own boat code.
- The angry swarm and the travelling swarm (`AngryBeeSwarm`, `BeeSwarm`) were read only for how they end a chase or lose a landing spot, the locust's flight only through the shared beetle flight.
- Duets were not followed for this fault: they place the animals and plan no routes.

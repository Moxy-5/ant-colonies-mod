# Round 16: the spider and the small insects (reading round, 2026-12-21)

**What was read (about 17,000 lines):** the king baboon spider with its burrow, and the monster cap; the death's-head hawk
moth and the giant water bug with their shared body; the dragonfly, cicada, crickets, beetles, shield bug and locust.

**Two faults run through several animals,** worth one fix each in the shared code: a place that cannot be reached is never
given up (`SmallCreature.go`: Minecraft hands back the nearest partial route and calls it found), and a night or day number
that goes back with `/time set` (the hives had it too, R15-1).

**How it was read.** Opus readers side by side, each with its own files, read-only, every line; the brief they shared asked
for crashes, freezes, unloaded land, things lost on save, numbers that run away, animals stuck or unable to breed, server
code touching the screen's classes, and cost per tick. Vanilla facts were read in the NeoForge 21.1.256 sources. **The lead
(Claude) checked every grade A finding against the code itself; B and C findings stand as the readers traced them** (each
walked line by line where it says proven; nothing was run unless it says so).

S = `savanna/src/main/java/com/antcolonies/savanna`, F = `framework/src/main/java/com/antcolonies`. Grades: **A** breaks
play, **B** looks or plays wrong, **C** small or rare.

17 findings: 1 A, 7 B, 9 C. The readers' own files: `round-16-readers/`.

## Grade A

### R16-1 (A, proven, checked): A locust or beetle saved in mid-flight hangs in the air for good after the world is loaded

**Status (2026-12-21): fixed (992fd2d3f; test `aLocustSavedInTheAirComesDownAfterTheLoad`): loaded, it drops to the ground and goes on; the ones already hanging in old worlds too.**

**In play (2026-12-21):** A. quit by day while a locust or sun beetle (by night a rhinoceros beetle) is in the air. When you come back it hangs still above the ground and never lands, eats or flies again, until you go 64 blocks away. A locust flies to nearly every meal, so with a dozen round you one is often in the air when you quit.

**Where:** `A/PreyFlier.java:169`, `:207-219`, `:222-229`

**Proof:** carried on its flight it gets `setNoGravity(true)` (169). Minecraft saves that flag and reads it back (`Entity.java:1768-1769, 1878`). The flight itself and the doing are not saved (`SmallCreature.java:899-924`), so after the load `flight == null` and the doing is CALM. All three `setNoGravity(false)` (182, 215, 225) run only while `flight != null`. With no gravity it does not fall, so `footed()` is false: `go()` stops it and says true every time (`SmallCreature.java:530-534`). `standing()` is false too, so `goTo` and `flyAwayFrom` never take off (`PreyFlier.java:111, 138`). A hit does not free it either (223).

**Fix:** in `PreyFlier.readAdditionalSaveData`, after super: `setNoGravity(false)`. It then drops to the ground and goes on (no fall damage). This also frees the ones already stuck in old worlds. No change to play. (A `/summon` with `NoGravity:1b` would lose it.)

**Lead's check:** raised from B: it hangs there for good, by ordinary play (quit by day with locusts about).

## Grade B

### R16-2 (B, proven): one block or a little water over the hole for a second and the spider loses its burrow for good, by day shut in under the ground

**Status (2026-12-21): fixed (ab3fdeadb; test `aCarpetOverTheHoleNeverCostsTheSpiderItsBurrow`): only its mouth, shaft and chamber make a burrow whole; while something covers the hole the spider waits, and with its burrow truly broken it comes out beside it. A spider that lost its burrow before stays without.**

**In play (2026-12-21):** B. put a torch, a carpet or a bucket of water on a spider's hole and take it away again. The burrow still looks whole, but its spider never comes up again: by day it is walled in in its chamber for good, by night it is out and never uses the hole again. The burrow stays empty for ever, as new spiders come only with new land.

**Where:** `animal/SpiderDen.java:418-421`, `:1019-1033`; `animal/SpiderBurrow.java:135-142`; `registry/SpiderBurrowBlocks.java:39-42`

**Proof:** the invisible guard gives way to anything (`replaceable`, `noCollission`), so a placed block takes its place, and so does flowing water (`FlowingFluid.canHoldFluid`, line 407: anything that does not block motion). `SpiderBurrow.whole` asks for both guard blocks too (140-141). `SpiderDen.tick` asks it every 20 ticks and calls `loseHere`, which sets `site = null` (384-388), and nothing ever sets it again. The guard itself comes back when the air is empty (`SpiderBurrow.guard`), so the empty burrow is whole again. `loseHere` lifts the spider only out of a block it is in: in the chamber `up = 0` is already free (rest pose 1.9 blocks down, 0.95 to the side, inside the room block), so it stays there. Mouth, shaft and chamber are all `PathType.BLOCKED` to routes, so `DayGoal` (846) never gets it out. A mouth broken by a player while it rests leaves it in the chamber the same way (`end` leaves the shaft block standing).

**Fix:** count only mouth, shaft and chamber as "broken"; while something stands on the guard's place it waits in its chamber. And when a burrow is truly lost, put the spider on the ground over the mouth, not where its box is. Changes play only in these cases.

### R16-3 (B, proven): with `/time set`, the spider thinks it is still the same night and does not go out again

**Status (2026-12-21): fixed (6a086cbff; test `aHungrySpiderSearchesAtNightAndComesHome`): the clock gone back, it forgets which night it searched, fed or spat.**

**In play (2026-12-21):** B. `/time set night`, watch the spider go out to search; `/time set night` again (or `/time set day` and wait for the evening), and it only sits in its mouth all night. The same after a meal. Only with time commands; sleeping and normal days are right.

**Where:** `animal/SpiderDen.java:250-252`, `:266-269`, `:491`; `animal/KingBaboonSpiderEntity.java:277`, `:358-360`, `:917-925`

**Proof:** nights are numbered from the day time: `floorDiv(dayTime - 12000, 24000)`. Minecraft's `/time set` sets the whole day time, not the hour (`TimeCommand.setTime`, line 66: `setDayTime(time)`), so every `/time set 13000` is night 0 again. `goesOut` wants `searchedNight != n` and `fedNight != n`, and both are 0 from the first time and are saved. The kind it spat out (`spatNight`) is left alone again for the same reason. A burrowless spider's `searching()` uses the same numbers.

**Fix:** remember the game time (which never goes back) at which it went out, ate or spat, and forget them once its up time has ended (down in its chamber by day), instead of the night's number. No change in a normal game.

### R16-4 (B, path proven, size of the hitch likely): a flight with no way there costs a full route search, up to 12 in one tick, and some are asked again every few seconds

**Status (2026-12-21): fixed (4e459d1eb; measured: a search with no way took 48 ms, now 7 to 11): the search is lighter, and moths and the water bug ask for it far less often.**

**In play (2026-12-21):** B. short server hitches near a lit house at night, and in woodland at 4:30 each morning.

**Where:** `S/animal/HoverFlight.java:89, 366-411`; `S/animal/DeathsHeadHawkMothEntity.java:1538` (`toLight`), `:1049` (`goHole`), `:522` (`perched`); `S/animal/GiantWaterBugEntity.java:1051` (`nightFlight`), `:674` (`hanging`), `:1622` (`stalkTo`).

**Proof:** a search that finds no way looks at 4,000 cells, 26 neighbours each with their corner cells. This repo measured one failed vanilla search at about 20 ms (`round-02-legs.md:51`); I expect the same order here.
- Lamp behind a window: block light passes glass and `LightSense.find` climbs it to the lamp. `toLight` then tries 8 start points round it, each with its own search, all in one tick (once a night per moth and lamp: `done.add` comes first).
- Dawn: `outNow()` ends for every moth at the same tick (22500). Each one perched calls `goHole`, up to 3 searches; with the cap of 4 moths that is up to 12 in one tick. BUGS 639 found these flights usually fail in woodland; it does not name the cost.
- Water bug: `nightFlight` runs every 100 ticks from 20:00 to 2:00. When `leaveWater` fails, neither `leftOn` nor anything else is set, so the same shut-in lamp is searched for again, about 60 times a night for each bug.
- Water bug, rarer: slow prey within 3 blocks in water it cannot reach is searched for every 10 ticks (`hanging`, `stalkTo`).

**Fix:** `toLight` stops after its first failed search; the water bug remembers a lamp or prey it found no way to (for the night, or a minute); moths look for a hole at a moment of their own within a minute of dawn. No change in looks.

**Lead's check:** not measured. If one tick at dawn does pass 50 ms this is an A; measure it first (4 moths perched in woodland, clock at 22500).

### R16-5 (B, proven): a moth that cannot reach the nearest open flower never tries any other food

**Status (2026-12-21): fixed (bf47f3d17; test `aMothWithNoWayToAFlowerFeedsAtFruit`).**

**In play (2026-12-21):** B. in woodland, or by a flower behind glass, moths wander and do not feed at the fruit bushes or acacias right beside them; each try also costs a search (finding 1).

**Where:** `S/animal/DeathsHeadHawkMothEntity.java:1264` (`toFood`), `:1313` (`lily`), `:693` (`next`), `:1517` (`remember`).

**Proof:** `toFood` takes the nearest flower with nectar within 48 blocks and looks at fruit and sap only when there is none. When `fly` finds no way it sets `food = null` and returns false; `remember` is called only in `afterFood`, so the flower is not passed over. `next` then roams 8 to 16 blocks, hovers 10 to 30 ticks and asks for the same flower again. It ends only if roaming brings it to a clear way or the flower closes or empties. BUGS 639 says long flights fail among trees, flowers included, but not that this blocks the other foods.

**Fix:** on a failed flight call `remember(f.block)`, then try fruit, then sap. Moths feed more often in woodland; nothing else changes.

### R16-6 (B, proven): a moth resting on a trunk stays hanging in the air when the trunk is cut

**Status (2026-12-21): fixed (9b8103dc7; test `aMothRestsOnBarkByDayAndFliesAtDusk`): its perch gone or built on, it flies off.**

**In play (2026-12-21):** B. chop or fell a tree with a moth on it by day, from more than 1.5 blocks off: the moth clings to nothing until dusk. A block put in its place leaves it inside the block.

**Where:** `S/animal/DeathsHeadHawkMothEntity.java:522` (`perched`), `:2023` (`watch`).

**Proof:** `perched` sets it on `perch.at` every tick and checks that the block is still there only for a tree hole (`inHole`, `holeKind`). `perch.on` is never read again for bark, a wall or the ground. By day `phaseFor` only runs out after its dusk. `watch` reacts only to a player within 1.5 blocks (0.8 crouching). It has no physics and no gravity, and vanilla's `isInWall` is false without physics (`Entity.java:1991`), so it neither falls nor is hurt. The perch is saved, so a reload keeps it there.

**Fix:** in `perched`, every 10 ticks or so when the land is ready: if `perch.on` no longer holds it (for a face, `facePerch` gives null; for the ground, no top there), fly off as from a broken hole.

### R16-7 (B, proven): A locust or beetle killed as it crouches to take off flies away dead

**Status (2026-12-21): fixed (992fd2d3f): killed, its flight is over and it drops where it was.**

**In play (2026-12-21):** B. you walk up to a locust, it crouches, you hit it. The dying body then shoots off and glides up to about 5 blocks through the air in its death pose. The sun beetle and the rhinoceros beetle do the same from their takeoff, and one killed in flight flies on along its line.

**Where:** `A/PreyFlier.java:160-188`, `A/SmallCreature.java:749-751`, `:887`

**Proof:** a killing hit skips `hurtBy` (`SmallCreature.java:887` asks `isAlive()`), so `flight` stays set; no class here clears it in `die`. The body's `tick` goes on, and 749 moves a played-out one-shot on with no check for death: CHARGE to LAUNCH to FLY (`SavannaLocustEntity.java:92-94`). Minecraft still calls `travel` for a dead mob (`LivingEntity.java:2805-2821`), and `PreyFlier.travel` carries it along the line. Clip lengths: the crouch is 8 ticks plus 4 of blend, the body lies 15 + 4 + 20 = 39 ticks (`SmallCreature.java:848-850`), so it flies for 27 ticks or more at 0.175 blocks a tick.

**Fix:** override `die` in `PreyFlier`: after super, `flight = null; setNoGravity(false)`; and in `SmallCreature.tick` skip the played-out step when `isDeadOrDying()`. It then drops where it was killed, as the dragonfly and the cicada already do.

### R16-8 (B, loop proven, how often it is met likely): An insect whose nearest plant or bush cannot be reached stands there all day and plans a route every tick

**Status (2026-12-21): fixed (86349054b; test `aCricketGivesUpGrassOnALedgeAndEatsAnother`): a route that ends short of the plant, with the insect at that end, is no way there; the plant is left alone till the insect's hours end.**

**In play (2026-12-21):** B. a shield bug, cricket or beetle beside a fenced garden, or under a two-block ledge with grass on it, walks to the fence or the foot of the ledge and stands there till its hours end, not eating. Each one costs a full route search every tick, so a few of them make the server slower.

**Where:** `A/PreyInsect.java:806-816` (food), `:688-698` (its hiding place), `A/FieldCricketEntity.java:701` (his calling place), `A/SmallCreature.java:543-548`

**Proof:** the give-up branches run only when `go` says false. `go` asks `GoExactly.to`, but Minecraft returns the best partial route to a place it cannot reach (`PathFinder.findPath`, the `optional` at its end) and `moveTo` says true for any route with a step in it (`PathNavigation.java:203-225`). So "no way there" is almost never seen. At the partial route's end `customServerAiStep` clears `sentTo` (too far off, `SmallCreature.java:611`), `onTheWay()` is false, and the goal's next tick calls `go` again. The spot is never put in `ate`, so it stays the nearest one. An unreachable goal is also the dearest search: it uses up its whole allowance (16 nodes for each block of FOLLOW_RANGE: 192 to 320). A flier is caught too when the spot is nearer than its `walkUpTo`.

**Fix:** in `SmallCreature.go`, after a found route, look at `getNavigation().getPath().canReach()`. When it is false and the insect already stands at the route's end (one node, or its end is the block it is in), stop and return false. The give-up code already there then does the rest. Longer partial routes must stay allowed (a bush up to 16 blocks off with FOLLOW_RANGE 12 is walked to in parts). In play they only move on to other food.

**Lead's check:** the same cause as the spider's finding on places it cannot reach: one fix in `SmallCreature.go`'s callers cures both.

## Grade C

### R16-9 (C, proven): saved or unloaded while it eats in its chamber, its meal ends at once and leaves nothing

**Status (2026-12-21): fixed (1a526b6ef): its prey is found again before its meal looks for it.**

**In play (2026-12-21):** C. leave (or quit) in the 50 seconds a spider eats below ground; back again, the prey's body lies in the chamber some 10 seconds and is gone, and no ball of hard bits is pushed out that night.

**Where:** `animal/KingBaboonSpiderEntity.java:686-687`, `:1251`, `:265-278`; `animal/SpiderDen.java:482-487`

**Proof:** what it carries is saved only as `preyId`; `carrying()` reads the synced id, which is -1 after loading (230, 245). In its first tick `den.tick()` runs before `holdPrey()`, which would find the prey again. `EAT` sees `!s.carrying()` and calls `eat()`: `carried()` is null, `carry(null)` clears `preyId`, no bolus, fed tonight. The body, no longer held, waits 40 ticks and lies 200 (`SmallCreature.tickDeath`, 819-840). On the ways down (`CARRY_DOWN`, `BACK_DOWN`) it is found in time.

**Fix:** call `holdPrey()` before `den.tick()` on the first tick after loading (or let `EAT` wait while `preyId` is not null). Also a spider with no burrow saves none of its nights (`SpiderDen.save`, 1040-1042), so after a reload it searches a second time the same night; saving those numbers before the early return cures it. No other change.

### R16-10 (C, proven): a place it cannot reach is never given up; it stands there planning the same route again and again

**Status (2026-12-21): fixed (1a526b6ef): shut out for 30 seconds, it lives in the open for two minutes.**

**In play (2026-12-21):** C. a spider whose next plant is up a two-block ledge stands at its foot for the whole search (up to 3 game hours) and visits no other plant. One whose burrow is fenced off while it is out stands at the fence for good. An insect up on such a ledge holds it 90 s, then again after 30 s.

**Where:** `animal/SmallCreature.java:530-549`; `framework/.../animal/GoExactly.java` (`to`); users: `KingBaboonSpiderEntity.java:894`, `:1030`, `:1103`; `SpiderHunt.java:303`

**Proof:** `go` is said to be false "when no route was found", and all four callers wait for that false to give up. But Minecraft's `PathFinder.findPath` gives the route to the nearest spot it can get to when the goal is out of reach (its last branch, `reconstructPath(..., false)`), and `PathNavigation.moveTo` (203-226) says true for it. At that route's end `customServerAiStep` clears `sentTo` (611-613), `onTheWay()` is false, and the next tick plans it all over. `retryAt`, `visited.add` and `giveUp()` are never reached. Each one costs a route search every tick or two, so it is small for one spider. Every small creature that uses `go` shares it.

**Fix:** for the patch, the hide and the hunt: when a route has ended and it is still not there, count that as no way (next patch, stay, give up); for home, wait the 40 ticks before trying again. (Not simply false from `go`: a far home needs the part routes.)

### R16-11 (C, proven; only with the command `/antcolonies spider dig start`): a digging spider deletes a block the player puts on its half-dug hole

**Status (2026-12-21): fixed (1a526b6ef): the dig leaves a player's block alone.**

**In play (2026-12-21):** C. put a block on the hole while the spider digs, and at its next load of soil the block is gone, with no drop. (A chest spills what is in it, but is lost itself.)

**Where:** `animal/SpiderDig.java:206-227` (224-225), called from `animal/SpiderDigging.java:228`

**Proof:** `step` calls `blocks`, whose `clear` rightly leaves a solid block alone, but the next lines set the guard on both places whatever stands there. The dig's own look-over (`asItsClipLeftThem`) reads only mouth, shaft and chamber, so it does not stop for the block. Digging starts only by command today, so it matters when the dig's own life (part D) comes.

**Fix:** set the guard only where it is air or already the guard (as `SpiderBurrow.guard` does), or stop the dig when the hole is covered. No other change.

### R16-12 (C, proven): a water bug whose water is taken away hangs in the air for good

**Status (2026-12-21): fixed (126265189): it drops when its water is gone.**

**In play (2026-12-21):** C. drain or fill the water where one hangs: it stays there in the air or inside the block until it is killed or the player goes 64 blocks away.

**Where:** `S/animal/GiantWaterBugEntity.java:674` (`hanging`), `:596` (`goToSpot`).

**Proof:** `hanging` sets it on `hang.at` every tick and never asks `wet()`. After 3 hungry minutes `goToSpot(level, hang, ..)` finds no spot, and with `from` not null it just hangs on. `nightFlight` fails with no top water. `watch` counts only players standing in water. The spot is saved, and `startHang` puts it back on load. A hit does not free it when no water is near: `flee` finds no bed to dart to, and `goToSpot` starts a hang where it is.

**Fix:** in `hanging`, every 10 ticks or so: `if (!wet()) settleWhereItIs(level)`, which already drops it onto land. No change otherwise.

### R16-13 (C, proven): setting the clock back stops the "once a night" things

**Status (2026-12-21): fixed (126265189): with R20-3's count of days, which never goes back.**

**In play (2026-12-21):** C. after `/time set night` in an older world, water bugs that have flown before may not go to lights again for many nights. Setting the same night again and again gives a moth one hive visit and one turn round each lamp in all.

**Where:** `S/animal/GiantWaterBugEntity.java:1051` (`nightFlight`); `S/animal/DeathsHeadHawkMothEntity.java:1690` (`toHive`), `:1528` (`lightsTonight`).

**Proof:** the night's number is `getDayTime() / 24000` (`Colony.dayTimeAt`), and `/time set` puts it back to 0. The bug needs `tonight - leftOn >= 4`; with `leftOn` 30 and tonight 0 that is false until night 34. `leftOn` and `raidNight` are saved. The moth compares for equality only, so it is stuck only while the number stays the same. `/time add` and sleeping are fine.

**Fix:** bug: treat `leftOn > tonight` as long ago. The moth can stay as it is. Mostly matters when testing with `/time set`.

### R16-14 (C, proven): A cicada that is saved falls off its tree at every load

**Status (2026-12-21): fixed (182c841a6): its bark is kept over a load.**

**In play (2026-12-21):** C. a cicada from a spawn egg, or one you named, is on the ground at the foot of its tree each time you load the world, and flies to another tree two seconds later. The ones that come by themselves are never saved, so they are not touched.

**Where:** `A/CicadaEntity.java:784-801`, `:296-305`

**Proof:** it sits 0.01 off the bark (`CLING`). `settle` looks for bark from `position - 0.5 out`, and `barkAt` starts its line 0.45 out from there, so 0.05 blocks behind the cicada: 0.04 inside the wood. Minecraft answers a line that starts inside a shape with an "inside" hit (`VoxelShape.java:168-175`), which `feel` refuses (300). The look 0.3 higher starts inside the wood too, and the other three sides look past the trunk. `best` stays null: `fallOff()` puts it on the ground.

**Fix:** in `settle`, also try `barkAt(level(), position(), out)` for each side (its line then starts 0.45 out in the air). No other change.

### R16-15 (C, proven): A dragonfly goes on sitting on a perch that is gone

**Status (2026-12-21): fixed (182c841a6): it leaves a perch that is gone.**

**In play (2026-12-21):** C. break the grass, reed or lily under a resting dragonfly at dusk, at night or in rain, and it sits on nothing in mid-air until the morning or the end of the rain. By day it darts off from you first.

**Where:** `A/DragonflyEntity.java:349-365`

**Proof:** `perched` sets it on the saved `perch` every tick and never reads the block there; outside its hours 362-364 hold it with no end, and `watch` returns at once (931).

**Fix:** in `perched`, every 20 ticks, look whether there is still a plant top or firm ground under `perch` (the test `settleWhereItIs` makes). If not, `perch = null` and `hold(HOLD_SHORTEST)`: it then looks for another perch, at night too.

### R16-16 (C, proven): The field cricket's second and third hop are often lost while you stand near

**Status (2026-12-21): fixed (182c841a6): it makes all its hops.**

**In play (2026-12-21):** C. touched, it should hop away one to three times. With you still within 4 blocks it often hops once and lies flat beside you.

**Where:** `A/FieldCricketEntity.java:507-509`, `:346-357`, `:290`

**Proof:** `hopTo` is cleared at tick 19 of the hop, but the next hop is started by `after(HOP)` at the end of tick 20 (clip 16 + blend 4). In between, `busy()` is false, so on tick 20 `AlarmGoal` can start (goals are looked at every second tick, `Mob.java:779-794`) and `startled` sets HUSH over HOP.

**Fix:** let `busy()` also say true while `doing() == HOP && hopsLeft > 0`. It then hops as written.

### R16-17 (C, proven): A field cricket touched while slipping into its plant can later freeze flat for good

**Status (2026-12-21): fixed (182c841a6): it no longer stands frozen.**

**In play (2026-12-21):** C. rare: a cricket lies flat and silent in the open and never moves again until something comes near it.

**Where:** `A/FieldCricketEntity.java:374-385`, `:588`

**Proof:** touched or hit during SLIP_IN, `flee` starts a hop but leaves `slipTo` set, and `slipping()` clears it only while the doing is SLIP_IN (483, 526). If it next hushes with no plant within a block, `slipIn` returns early (364), and `HideGoal.tick` returns at `c.slipTo != null` on every tick. HUSH never ends by itself (297-299), and the goals below HideGoal never get their turn.

**Fix:** `slipTo = null` in `flee`. No change to play.

## Found sound (no finding)

From `1-spider.md`:

- New land: the burrow and its silk stay inside their own chunk (2 blocks in from the edge); the spider's den, size and health are all set BEFORE it is added to the world, so the R13-1 fault is not here; its biome and site questions use the noise, never far chunks. The site cache is cleared when a server stops. Boulders, bushes and plants keep out of a spider's chunk.
- The numbers over a long game: spiders are kept for good, do not age or breed and never come from the spawner, so they cannot pile up; a killed one is not replaced, which the plan says is meant (`docs/plans/spiders-in-the-world.md`). An empty burrow with its guard stays; it harms nothing. Boluses rot and crumble in two days.
- Saved in the middle of a move, down the shaft or mid-dig, it comes back where it was in the clip. (A dig's mark falling on the very tick after loading is skipped: too rare to matter.)
- A dig broken half way: the rest is filled back, the guard goes, and the spider is lifted out on top of the ground.
- Broken mouth or shaft: the chamber turns to plain air. A broken shaft leaves the mouth with its guard, as its test wants.
- Prey: held by its id and kept at the spider's place, so both are saved and unloaded together; the hunter dead or gone, the body falls and goes after 10 s; its loot is not doubled; a threat makes the spider drop it.
- Spectators are never threats; a creative player gets the display but no harm. The fangs' strike cannot be missed by a skipped tick.
- The spider's look round it by day is once a second or every 4 ticks in a small box; its plant searches test that land is loaded.
- Server and client code are kept apart (`Holds` reads the mod's own jar); the renderer copes with prey not known on the player's side.
- MonsterCap: the count, the per-player rule and the refusal match Minecraft's own; it reads only loaded chunks, about 200 every 10 s a player; away from savannas and in the Nether and the End Minecraft's 70 stands; world making and spawner blocks are not touched, and deep in a savanna the limit is 0 by design. (It holds for a structure's own monsters too, but savannas grow no pillager outposts, so nothing is lost there.)

From `2-moth-waterbug.md`:

- **No breeding, on purpose:** neither has eggs, larvae or brood (`breeds: false` in both `animal_life` files; the plans leave them for later). Numbers come from the spawner alone: own groups, cap 4 moths and 2 bugs round a player, removed past 64 blocks. They cannot pile up near a player or die out. With those caps "dozens" happens only with spawn eggs.
- **Spawn rules:** the drawn heights can meet both rules (the moth's 1 block over the ground through grass, slopes and trees). The custom groups never spawn in world making (vanilla uses only the creature group there), so `getLevel()` in `canSpawn` is not reached from a worldgen thread.
- **`removeWhenFarAway`** compares squared distances, as vanilla passes them.
- **Prey held by the bug:** saved as its rider with the meal's time; let go with its will and harm restored when the bug is hit or dies; discarded or freed when the bug is removed; left alone on chunk unload.
- **Searches in unloaded land:** the moth's look round reads only finished chunks; holes, hives, water, grounds and flight cells ask `LandReady` first. The few reads without it are at most a block or so past checked land, or of places seen up to 20 s ago; with both animals removed past 64 blocks I found no ordinary case that reaches unloaded land.
- **Tree holes:** claim, two moths at one hole, bees moving in, a broken hole and save and reload all have an answer.
- **Loops and random bounds:** all have an end; none can be 0.
- **Client:** the renderers handle a missing prey, hold or bone; no client class is used from the entities.
- **Spectators and creative:** spectators are ignored by both; creative players are never hurt.

From `3-insects.md`:

- Coming back over a long game: the locust, sun beetle, shield bug and armored cricket share one capped group (40), the rhinoceros beetle (4) and the dragonfly (1, sometimes with a mate) have their own. All go past 64 blocks, none breeds, none can pile up or run out.
- `InsectStock`: capped round each player, one of a kind a second at most, dropped past 48 blocks, never saved unless named, its list cleaned each second and forgotten at server stop; it reads only loaded land.
- No eggs, nymphs or larvae exist for these kinds yet; the dragonfly's laying is only a show, so nothing of that is lost on a save.
- `InsectVoices`: a voice stops when its insect stops, dies, goes, is too far off or the world is left; none plays twice, and voices come back after a sound reload.
- Crickets in bushes: a broken or burned bush drops them and they look for another place; at most one insect to a roost; a reload only drops them to the ground.
- A cicada whose bark is cut, dead or charred leaves within half a second, or drops to the ground when there is no other tree.
- Searches for food, water, perches, bark and bushes ask `LandReady` first; the dragonfly's darts stay within the next chunk, which is always loaded round a ticking animal.
- Rhinoceros beetle contests end when a rival dies, leaves, flies or is unloaded, and after 15 seconds at most.
- Dragonflies save and reload well, perched or in the air; spectators frighten nothing.

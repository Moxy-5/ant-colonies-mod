# Round 20, reader 8: the king baboon spider and its burrow (second read, 2026-12-21)

Read by eye only, nothing was run. In full: `animal/` KingBaboonSpiderEntity, SpiderDen, SpiderBurrow, SpiderDigging, SpiderDig,
SpiderHunt, SmallCreature, PreyInsect; `block/burrow/` the spider's seven files and BurrowAirBlock; `registry/SpiderBurrowBlocks`;
`worldgen/` SpiderBurrowFeature, MonsterCap; `client/` KingBaboonSpiderRenderer, SmallCreatureModel, SmallCreatureRenderer; its data
files; the framework's TrueFloors, GoExactly and the playing part of Duets; Minecraft's own code where a step rests on it.
Paths: `animal/`, `worldgen/` are under `savanna/src/main/java/com/antcolonies/savanna/`; `mc:` is Minecraft's source.

### 1 (B, proven): a spider killed at its burrow (or in its display) goes on for two seconds: the dead body turns, rises and rasps, and can still bite
**In play:** fight a spider at its hole, the usual way to kill one. After the killing blow its body, already playing its death
clip, keeps swinging round to face you or slides up out of the hole onto the rim, and it goes on rasping. Standing right at the hole
without creative mode, you can also be struck and poisoned by the dead spider. It then disappears.
**Where:** `animal/KingBaboonSpiderEntity.java:686-711`; `animal/SpiderDen.java:436-565`, `:642-647`, `:830`; `animal/SmallCreature.java:769`, `:856-869`
**Proof:**
- A dead body stays its death clip (19 ticks) + 4 + 20 = 43 ticks (`SmallCreature.liesDead`). Minecraft goes on ticking it, and
  stops only its goals (mc: `LivingEntity.aiStep` 2761, `isImmobile`).
- `KingBaboonSpiderEntity.tick` calls `den.tick()` (686) with no question whether it is alive, then `watch()`, which goes on finding the
  player as its threat. There is no such question in `SpiderDen.tick` either.
- Sitting, with a player within 3 blocks: `sit()` sets the pop up onto the rim. In the display (where it nearly always is when a player
  is near enough to hit it): `hold()` plays each rasp (642-647) and turns it 30 degrees at a time to its threat. The burrow clip
  places the drawn body even while the death clip plays, as `pinnedRoot` and `drawnRoot` ask only `inDen()`.
- The bite: a strike already begun lands at its mark (`strike`, 830), and a survival player within its fangs' reach for 20 ticks starts
  a new one (`watchMouth`), which lands 8 ticks later, inside the 43.
- Out of its burrow the same: `THREAT_HOLD` rasps on (703-711) and a `THREAT_BITE` begun before it died still lands (700-702).
The turning and rasping happen at almost every kill at the burrow; the bite only when the player stands at the hole's edge.
**Tried to refute:** `die()` only lets its prey go and cuts its duet; it does not leave the burrow or change what it is doing. `free()`
asks only "led" and "in a duet". The hurt handler is skipped for the killing blow, but nothing here needs it.
**Fix:** dead, it only keeps its place: in `KingBaboonSpiderEntity.tick`, return after the client's part when it is dead or dying (its
burrow clip held where it was, so it does not fall). No other change to play.

### 2 (B, proven): after its burrow is broken, a spider still calls the hole its home: it stands in the pit all night, never eats what it catches, or is trapped in it for good
**In play:** break the top block of a spider's burrow. The spider comes out (as the new fix wants) and lives on without one. But at
night it climbs down into the hole you left and stands there; it never crouches in ambush, and the first insect it catches it holds in
its jaws without end, hunting no more, until something scares it. Break the block under it too, as anyone digging the burrow out
does, and it walks into the two-deep pit that same night and cannot get out again.
**Where:** `animal/SpiderDen.java:357`, `:403-407`, `:1052-1074`; `animal/KingBaboonSpiderEntity.java:875-912`
**Proof:**
- Entering a burrow sets `s.home` to the air just over the mouth (357). `lose()` and `loseHere()` clear the burrow and leave `home` as it
  was, and nothing else sets it again (`SmallCreature.tick` 758 only when it is null). It is saved, so a reload does not help.
- With no burrow `DayGoal` runs: at night after its search, and whenever it carries prey, its spot is `home` (875-876).
- That spot is now air over a hole. Minecraft moves a goal in the air down to the floor under it (mc: `GroundPathNavigation.createPath`,
  first branch), and a walker may drop 3 blocks (mc: `LivingEntity.getComfortableFallDistance`), so the route goes into the pit.
- One block deep: its feet are exactly 1.0 under `home`, and "there" asks for less than 1.0 (890). So it is never there: it plans
  again tick after tick, and neither the crouch nor `++s.eatenFor` (907) is ever reached. Carrying, `mayHunt()` is false and it does
  not search, so it is locked with its prey until a threat makes it drop it.
- Two deep (mouth and shaft both gone): the route drops 2, and the way up is 2: more than it can step (1.0) or a route may climb
  (1.125, mc: `WalkNodeEvaluator.getMobJumpHeight`). It stays there for good.
**Tried to refute:** the plan (`spiders-in-the-world.md`, 104) means it to sit at its home spot "with no hole", so this is not meant, and its
digging a new burrow (`spider-dig.md`) is not built yet. Filling the hole again makes home good again, but a player who has dug it out seldom does. The new "comes out
beside it" (R16-2) moves only its box. Adult spiders do not fall down the shaft's own opening: too wide for it.
**Fix:** in `loseHere`, once it stands on the ground, make that place its home (`s.home = s.blockPosition()`), and let `DayGoal` count it
as home when it can get no nearer. Play changes only for a spider whose burrow was broken.

### 3 (B, proven; how much it is hurt: likely): one block placed on, or dug out of, the ground just behind the hole and the spider can never go home again
**In play:** put a block on the silk on the side away from the chamber (one of the eight squares round the hole; you cannot see
which). At 19:00 the spider climbs out into the inside of that block and is hurt; afterwards it climbs on top of the block and stands
there day and night. Dig that square out instead and it stands down in the dent. Its burrow is whole and empty beside it. What it
catches out there it carries without end.
**Where:** `animal/SpiderDen.java:511-518`, `:1038-1045`, `:307-309`; `animal/KingBaboonSpiderEntity.java:1017-1041`
**Proof:**
- The only way in and out is one spot: `rim()`, 30 model px = 0.66 blocks from the hole's middle, inside the square opposite the
  chamber. The silk there gives way to any block (`replaceable`).
- Out: `CLIMB_OUT` asks nothing about that square and `out()` sets it there. Leaving the burrow ends `noPhysics`, so in a full block it is
  "in a wall" on the next tick and hurt (mc: `LivingEntity.baseTick` 414-415), every evening again. Nothing heals it.
- Home: it must stand within 0.1 of `rim()` and within 0.5 of its height (1020). A route to a solid block is planned to the top of it
  (mc: `GroundPathNavigation.createPath`, last branch), one up, so it climbs on and is 1.0 too high; over a dug square it is 1.0 too
  low. `go` says yes both times, so not even the 2 second wait works; it plans again tick after tick.
- Nothing ends it: `covered()` looks only at the hole's own square and is asked only once it stands at the rim; `whole()` is asked only
  inside. While it has a burrow `DayGoal`, with its day cover, never runs, and `eatenFor` counts only at the rim.
Not the same as R16-10 (fenced off whole): here every other side is open.
**Not settled:** how fast it walks out of the block. At its walk (0.31 blocks a second) half a block or more takes about 2 seconds, at one
health a half second of its 8: so an evening or two may kill it.
**Tried to refute:** a carpet or a torch there does no harm (under half a block, or nothing to bump into). Minecraft's own nudge as a
box grows (`fudgePositionAfterSizeChange`) looks only a quarter block round and finds no room.
**Fix:** count that square as part of "covered" when it has no level floor or something solid on it, so it stays down. And a spider that
cannot get home for a while (this, a fence, a floor laid over the hole) lives as one with no burrow till it can: hides by day, eats
where it stands. That second half would close the rest of R16-10 for home as well.

### 4 (C, proven): `/time set` back to the same night: it goes out, but still passes over every plant it searched before
**In play:** the fix of R16-3 sends it out again after `/time set night`. Each time it skips the patches of the times before, going
further off, and when all within 12 blocks are used up (sooner where plants are few) it climbs out and goes straight home.
**Where:** `animal/KingBaboonSpiderEntity.java:1091-1095`; `animal/SpiderDen.java:260-271`
**Proof:** `Search.visited` is emptied only when the night's number changes (`if (n != night)`). `/time set night` gives the same number,
which is why R16-3 was a bug at all; `forgetNights()` clears the nights searched, fed and spat, not this list.
**Tried to refute:** `Search.reset()` clears only the patch it is at. A reload does empty the list. The new test looks only for the climb out.
**Fix:** have `forgetNights()` empty it too (a counter the search compares beside the night). No change in a normal game.

### 5 (C, proven): two insects it cannot reach hold it at a fence or a ledge, in turn, as long as they stay
**In play:** two crickets on the far side of a fence, or up a two-block ledge, within 6 blocks: the spider stands there turning from
one to the other, and neither searches on nor goes home, dawn or not.
**Where:** `animal/SpiderHunt.java:104`, `:303-304`, `:328-335`; `animal/KingBaboonSpiderEntity.java:154`
**Proof:** a prey given up on is to be left alone 30 seconds, but only one is remembered (`leftPrey`). Giving up A makes B the nearest
allowed; giving up B overwrites A, so A is allowed again 4 ticks later. The hunt comes before going home. Since the fix of R16-8 `go` says
no at once at the nearest point, so it now swaps every second or so.
**Tried to refute:** it ends when one insect wanders off or runs, so it is a matter of minutes; one insect alone is handled right.
**Fix:** remember each prey given up on with its time (a small map, emptied as times pass). No other change.

### 6 (C, proven): found in its chamber by digging in from the side, it lies still while it is killed
**In play:** dig down beside the hole and in from the side. The spider lies there and does not react to being hit.
**Where:** `animal/SpiderDen.java:417-427`, `:450-461`
**Proof:** opening the chamber's wall leaves the burrow "whole". A hit in the burrow only sets `hurtBad` or `strikeAt`, which are read only in the
sit, the display and the hiding place; `REST` (and the meal) look at neither, and `FleeGoal` and `ThreatGoal` do not run in the burrow.
**Tried to refute:** `woken()` counts only one near the mouth, within 1.5 blocks and two seconds, and never a hit.
**Fix:** hurt while resting by day, it comes up at once at its waking pace (which then dives, warns or strikes as ever). A small change
to play, for the better.

### 7 (C, proven): hit the spider in the last second of a catch and the dead insect vanishes for two seconds, then lies there
**In play:** hit it just before it picks its prey up: the prey is gone, and two seconds later its body is back on the ground.
**Where:** `animal/PreyInsect.java:445-448`; `animal/KingBaboonSpiderEntity.java`, `duetTick`; `animal/SmallCreature.java:847-854`; `client/SmallCreatureRenderer.java`, `shouldRender`
**Proof:** from the catch's `dead` beat (tick 72 of 88) a catch cut short still calls `killedBy(hunter)`, which marks the prey as held. The
spider takes it only on `DONE`, never on `CUT`, so it carries nothing. A held body is not drawn on its own, and it is let go only after 40
ticks unheld.
**Tried to refute:** `holdPrey` returns at once, as it has no prey id. A window of under a second in each catch, so rare.
**Fix:** on a cut after the dead beat, let the prey die where it lies (the branch below it) instead of in the jaws.

### 8 (C, proven): the monster limit counts the steppe's river as land where monsters may spawn, though none do
**In play:** at the edge of a savanna with a rocky steppe river near, the strip outside gets somewhat more monsters at night than
the rule means (each 4 chunks of river in reach allow about one more).
**Where:** `worldgen/MonsterCap.java`, `open`; `data/antcolonies/tags/worldgen/biome/savanna_waters.json`; `SavannaEvents.java:221`
**Proof:** `open` counts every biome outside the tag `savanna_waters`: all of `is_savanna`, and `savanna_river`. `steppe_river` is in neither, yet
its own biome file has no monsters at all. `SavannaEvents` 221 (the phantoms) already asks for it beside that tag.
**Tried to refute:** the limit is never above Minecraft's own 70, and with no other land in reach nothing spawns, so it only shows at an edge.
**Fix:** ask for the steppe river too in `open`, as `SavannaEvents` does. Slightly fewer monsters there.

## Sound
- **R16-2's fix:** a block, carpet or water on the hole no longer ends the burrow. In each state it does the right thing: resting it
  waits, on its way up it goes down again, in its display it sinks, hiding it stays, with prey it eats beside the hole. (Its gaps are 2 and 3.)
- **R16-3's fix:** the saved clock, old saves without one, and the clock set forward are right (its gap is 4).
- **R16-8's fix for the spider:** `go` now says no at the nearest point, so an unreachable plant is given up and a fenced-off home is tried
  every 2 seconds, not every tick.
- Unloading in each burrow clip: it comes back in the same clip at the same place, with its prey (saved in the same chunk) and its search time
  left. The meal is the known R16-9.
- Prey seized at the mouth, the shield bug's stink, and the bolus's whole way: right, by day and by night.
- No wrong turn can hang it in the mouth: its headings are always whole 30 degree steps, so each twist to the shaft ends.
- Peaceful mode, sleeping, the daylight cycle switched off: right. A lead or a boat cannot pull it out of its burrow.
- New land: all blocks inside their own chunk, only on flat grass; every block has a name, its drops and its tool.
- `MonsterCap`: with several players it refuses only when all are full, reads only loaded chunks, and leaves the Nether, the End and land away
  from savannas as Minecraft has them.

## Not reached
- The plans were read in part (the parts on its life, not the parts on how its clips were made). The dig (only by command today) was read once,
  not followed through every kind of damage.
- The model and clip files were read for their lengths and marks only, not looked at as pictures.

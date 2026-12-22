# Round 20, reader 3: the cheetah, the spotted hyena, the vulture (and the carcass)

Read in full: `CheetahEntity`, `CheetahGoals`, `CheetahHunt`, `SpottedHyenaEntity`, `SpottedHyenaGoals`, `VultureEntity`, `VultureFlight`,
`VultureGoals`, `RemainsEntity`, `CarcassBlock`, their models and renderers, spawn, loot, language, sound and body-plan files, the four plans.
In part: `ImpalaEntity`, `GemsbokEntity`, `Duets`, `RiverZones`, `SavannaEvents`. Minecraft's: `GoalSelector`, `Mob`, `NaturalSpawner`, `PathNavigation`, `PathFinder`, `FloatGoal`.
Nothing of this is in `docs/OPEN-BUGS.md`.

### 1 (A, proven): the game crashes when a hyena at (or on its way to) a carcass is frightened off it
**In play:** hyenas are eating a carcass, or walking to one. The player walks up to them (7 blocks for one or two hyenas, 3.5 for a
clan of three or more), or a lion comes near a lone hyena at a carcass. The world crashes ("Ticking entity") on the very next tick. Hitting a
hyena at its meal does it about every other time.
**Where:** `S/animal/SpottedHyenaGoals.java:344-351` (FeedGoal.tick), `:383-388` (walkUp), `:324-325` (middle), `:334-336` (placeAt);
`S/animal/SpottedHyenaEntity.java:421-429` (fright), `:450-492` (watch), `:547-557` (meet).
**Proof:**
1. `SpottedHyenaEntity.tick` runs Minecraft's own tick first (582, the goals run in there) and then `watch()` (604). `watch` acts
   only when `tickCount + getId()` divides by 10 (451), so always on an EVEN count.
2. A player in reach: `backOff` (490) -> `fright` (421) -> `food = null` (428). A lion with a lone hyena: `runFrom` (482), the same.
3. The next tick the count is odd. Minecraft's `Mob.serverAiStep` (Mob.java:779-786) then does NOT ask the goals whether they go on; it only
   ticks the running ones that want every tick (`GoalSelector.tickRunningGoals(false)`). FeedGoal wants every tick (58-60) and still
   counts as running.
4. `FeedGoal.tick` takes `RemainsEntity r = h.food` (345), now null, with no check. On its way there: `walkUp(null)` -> `placeAt(null, ..)` ->
   `r.bodyReach()` (336). Eating: `middle(null)` -> `r.kind()` (351, 325). Both are a null pointer crash.
   Step 1 fixes the count to an even one every time, so this is not a matter of luck: every such fright crashes.
5. Being hurt (`meet`, 554, or `fright`) clears `food` between ticks, so it crashes when the next count is odd: about half the time.
**Tried to refute:** no check of null in `tick`, `walkUp`, `middle` or `placeAt`; `canContinueToUse` (295) does check, but is only asked on even counts;
the other goals of the hyena (Flee, Snap, Stand) do check for null; the cheetah's hunt carries a comment on this very rule
(`CheetahHunt.java:152`). None of the hyena's six game tests frightens one at a carcass, so they pass.
**Fix:** at the top of `FeedGoal.tick`: if `h.food` is null, return. Does not change how the game plays.

### 2 (A, proven): a calm cheetah that gets into water never leaves it
**In play:** a cheetah wandering across a stream, or ending a run in one, stops at the first wet step and stays there, bobbing on the
spot day and night, never hunting, resting or drinking again.
**Where:** `S/animal/CheetahGoals.java:229-231` (DayGoal), `:31-37` (its goals), `S/animal/CheetahHunt.java:58`.
**Proof:**
1. Its only goals are Float, Flee, Hunt, Feed and Day (31-37).
2. DayGoal's `canUse` asks `!c.isInWater()` (230). It has no `canContinueToUse` of its own, so Minecraft asks `canUse` again while it runs: once wet it
   stops, and `stop()` ends the route (244-246). It cannot start again while wet.
3. The hunt refuses in water too (58). Flee needs a fright, Feed a meal.
4. What is left is Minecraft's FloatGoal, which only jumps (FloatGoal.java `tick`): up and down, never sideways. The lion and the buffalo have
   `SwimOutGoal` for this (LionGoals.java:45); the cheetah has not.
5. It does walk in: a wander never ENDS in water (`LandRandomPos`), but a route to a place across a stream runs through it (water only
   costs more, `PathType.WATER(8)`, and FloatGoal lets routes float).
**Tried to refute:** a current may carry it out. A fright (a player within 7 blocks) moves it, but in water deeper than 0.4 the
FloatGoal takes the "jump" part that Flee, Hunt and Feed also ask for, so the flight is cut off again and again (as R14-2). The hyena is
not caught: its DayGoal goes on in water. How often depends on how much water lies on the gold plains; not measured.
**Fix:** give it `SwimOutGoal` as the lion has, and take the water check out of DayGoal (shallow water it can stand in is not SwimOutGoal's). No change to
how it plays otherwise.

### 3 (B, proven): the world sends two or three cheetahs at once, and two or three hyena clans on one spot
**In play:** on the gold plains, often a pair or trio of cheetahs where the plan says one. On the deadwood flats, a crowd of up to about 20
hyenas in one place, where the plan says 3 to 5 grown and up to 2 cubs. They then stay as long as a player is near.
**Where:** `S/animal/CheetahEntity.java` and `S/animal/SpottedHyenaEntity.java` (neither has `getMaxSpawnClusterSize`), `SpottedHyenaEntity.java:680-683` (bringClan);
`biome_modifier/cheetah_spawns.json`, `spotted_hyena_spawns.json`; Minecraft's `NaturalSpawner.java:112, 153-215`, `Mob.java:893`.
**Proof:**
1. The group's cap (1 and 2) is asked once per chunk, before the spawner picks its spot (NaturalSpawner 112). It is not asked again inside.
2. At the spot Minecraft makes THREE groups (`for k < 3`, 153). "minCount 1, maxCount 1" is the size of each group, not of all three. Each group tries a place a
   few blocks off at the same height.
3. It stops early only when `getMaxSpawnClusterSize` is reached (203). Nobody sets that for these two, so it is Minecraft's 4 (Mob.java:893).
4. So on level ground one lucky spot gives up to three cheetahs. For hyenas each of the up to three calls `finalizeSpawn` with NATURAL, and each
   brings its own 2 to 4 grown and 0 to 2 cubs (683, 690): up to 21, all within 32 blocks, so one giant clan.
5. The project met this before: `DragonflyEntity.java:1138-1145` says "Minecraft's spawner makes three groups at each spot ... which put dragonflies
   down in threes and fours", and sets 1.
**Tried to refute:** `canSpawn` looks for no other of its kind near (CheetahEntity 535-542, SpottedHyenaEntity 721-725); `RiverZones.room` sets no limit for a kind it does not
list; the first one's clan can stand in the way of the second, but only on the very same place. On broken ground fewer come,
since all three tries keep the first one's height. The tests call `finalizeSpawn` once by hand, so they do not see it.
**Fix:** `getMaxSpawnClusterSize` returning 1 in both classes, as the dragonfly. Fewer animals than now, as planned. (The honey badger
and the leopard tortoise, "spawned alone", have no such line either; not in my slice.)

### 4 (B, proven): a hyena that cannot reach its leader plans a route every tick, without end
**In play:** fence in, pit or carry off by boat the leading female, or let her lie on a ledge or island the others cannot get to: the rest of the clan
press at the nearest point, never lie down, patrol or drink, and the game slows for as long as it lasts.
**Where:** `S/animal/SpottedHyenaGoals.java:431-443` (FollowGoal), `:45-46`.
**Proof:**
1. FollowGoal goes on while the leader is alive and more than 5 blocks off (432-435). No time limit, no give-up.
2. Each tick it asks for a new route if `getNavigation().isDone()` (439-441). With no way there Minecraft still gives a route, to the nearest point; at its end
   the route is "done", so the next tick searches again. Minecraft reuses a route only while it is not done (`PathNavigation.java:162`).
3. Such a search finds nothing, so it runs to its limit: the follow range times 16, here 56 x 16 = 896 squares, for each follower, 20 times a second.
4. FollowGoal stands above DayGoal (45-46), so by day they do not lie down either while it runs.
5. The same line is in the hyena's walk to a carcass (402, up to 45 seconds, tried again after a minute) and the cheetah's way to its prey (`CheetahHunt.java:363`, up to 60 to 90 seconds),
   but those give up.
**Tried to refute:** by day a hyena already lying does not start to follow (428), so it needs her more than 10 blocks off while they are up. A
leader who is free walks on and frees them; one shut in does not. The leader is chosen by sex and id, never by who can be reached (125, 267-272).
**Fix:** ask for a new route at most every 10 to 20 ticks, and give up for half a minute when the route ends without her nearer. No change in play otherwise.

## Sound
- The hunt: a duet cut by a hurt, a dead or lost prey, a sprint run out, a leap that misses: each has its end. Both dancers end on the same tick, whichever ticks first. Nothing of a duet is
  saved, so a load in the middle leaves two free animals. The herd floor of 6 grown and the 3 full days are asked as the plan says.
- The vulture in the air: every phase has a way on. Saved in flight it loads circling; saved crouched for takeoff it loads standing. It turns back before land that is not loaded, and its height reads never load
  land. A carcass or leader that goes is dropped. Its goals check it is still on its feet on the ticks Minecraft does not ask.
- The carcass: bites, rot and bones are saved and read back in the right order (kind and size before bites). It cannot stay for good. Eaten away under a cheetah or a vulture, both stop.
- Hunger runs on the world's age, not the day clock, so `/time set` does not break it. The hyena rests, drinks and gets up right with the clock moved either way.
- Creative, spectator and peaceful: no fight with a player who cannot be hurt, no removal in peaceful.
- Data: every clip, texture, sound, loot table, egg and name the code uses is there; the groups are signed up with the caps the notes say.
- The gemsbok's morning toll: one look a day for the whole herd, never the leader, never under four grown ones.

## Not reached
- `GemsbokEntity` and `GemsbokGoals`: only the toll, the death, the births and the hurt. `ImpalaEntity`: only its part as prey. `LionHunt`: not
  read; of lions at a carcass I checked only the hyena's and vulture's side.
- The shared body code (`MoveRider`, `Placement`, `Gaits`, `Attention`, the first half of `Duets`) was taken as working.
- The look of the clips and models: not judged. Nothing was run; the slowdown in 4 and the numbers in 3 are read from the code, not measured.

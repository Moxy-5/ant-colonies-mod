# Round 21, reader 1: the fixes for the land animals

`S` = `savanna/src/main/java/com/antcolonies/savanna`, `F` = `framework/src/main/java/com/antcolonies`. All by reading; nothing was built or run.

## Files read

Whole (the file): `S/animal/WarthogDen.java`, `WarthogBirths.java`, `WarthogGoals.java`, `SwimOutGoal.java`, `CheetahGoals.java`, `CheetahHunt.java`, `HomeGroup.java`, `GivenUp.java`, `F/animal/Nearing.java`, `F/colony/LandReady.java`.
Whole diffs `3f9778a79..HEAD`: every lion, buffalo, impala, gemsbok, warthog, tortoise, cheetah and hyena file in `S/animal` (the hare's have no change), `S/worldgen/ImpalaHerds.java`, `WarthogFamilyFeature.java`, and the tests `CheetahTests`, `ImpalaTests`, `SpottedHyenaTests`, `WarthogBirthTests`, `WarthogBurrowTests`.
In part: `WarthogBurrow.java` 40-623, `WarthogEntity.java` 230-1249, `ImpalaGoals.java` 28-1581, `ImpalaEntity.java` 395-1460, `ImpalaRams.java` 1-1015, `BuffaloGoals.java` 30-1010, `BuffaloEntity.java` 930-1215, `Trip.java`, `LionHunt.java` 150-330, 600-1000, 1195-1500, `LionEntity.java` 430-620, 985-1150, `CheetahEntity.java` 230-530, `GemsbokEntity.java` 235-300, 740-830, `GemsbokGoals.java` 25-220, `LeopardTortoiseGoals.java` 90-460, `SpottedHyenaGoals.java` 1-560, `WarthogFamilyFeature.java` 60-260, `SlowWalk.java`.

## Findings

### 1 (B, proven): in a pen, a grown young impala ram is now driven off by the herd ram again and again, all day
**In play:** you keep impala in a pen (or a herd lives where a river or cliff stops him). A ram born there grows up. The herd ram chases him off, he trots or gallops to the fence, stands there half a minute or more, then the herd ram comes for him again, and so on every one to three minutes by day. The herd ram hardly grazes either. Before the fix he was driven off once and then left alone.
**Where:** `S/animal/ImpalaEntity.java:1155-1172` (`settleHere`), `S/animal/ImpalaRams.java:389-390`, `:252`, `:590-598`, `:606-637`; `S/animal/ImpalaGoals.java` `onHome`.
**Proof:**
1. The herd ram sees off any grown ram within 16 blocks of him or his ewes. "Kept away today" protects a ram only when his home is another one: `o.keepAwayDay == today && !mine` (390, the same at 252).
2. Driven off, a son gets a home of his own 64 to 96 blocks away (`setUpAlone`). While that is his home he is not `mine`, so he has peace for the rest of the day.
3. New (R20-10): behind a fence, after 30 legs that bring him no nearer, `settleHere` runs. He has no mates of his new home, so it looks for a `host`: any impala within 32 blocks whose home is within 48 of him. In the pen that is the herd that drove him out, and he takes its home back.
4. Now he is `mine` again, so step 1 no longer spares him. The ram's next look (every 10 ticks) picks him, and it starts over. A leg takes 1 second or a few, so 30 of them are about half a minute to two minutes. `staysUntil` (3 days) is set, but only `leaveForBachelors` and `callRam` ask it; `rival`, `chase` and `setUpAlone` do not.
**Tried to refute:** it stops at night and while the ram is wary of something. In a big pen he could keep over 16 blocks from every ewe, but as one of the herd again he walks back to the leader's side. Nothing else ends it. R20-10's own text names this very pen.
**Fix:** in `rival`, pass over a ram of the same home while `o.day() < o.staysUntil` (he found no way out). They then live together in the pen, and he is driven off once every 3 days.

### 2 (C, proven): a buffalo calf within 3 blocks of its place still walks on the spot against a fence, never round it (R20-34 half fixed)
**In play:** the cow stands just beyond a fence, wall or wide trunk with an open way round. The calf pushes its face against it for 10 seconds, stands a minute, and pushes again, as long as she stays.
**Where:** `S/animal/BuffaloGoals.java:934-949`.
**Proof:**
1. After 20 bumps it sets `roundUntil` and `repath = 0`, so the route is asked for on the next tick. In that same tick the walk was stopped (`getNavigation().stop()`, the line before), so no route is on.
2. Next tick the new lines at 934-935 come first: before `roundUntil`, within 3 blocks, and the route "done" (there is none): `roundUntil = 0`. The route is never asked for, and it goes straight on again.
3. The place is at the cow's flank, so with her by the fence the distance is nearly always under 3 blocks.
Every time within 3 blocks; from 3 to 10 blocks the fix works.
**Tried to refute:** `Nearing` ends the pushing after 10 seconds, but only by standing aside for a minute. The calf gets free when she walks on.
**Fix:** cancel only once a route has been asked for: add `&& repath > 0` to the condition at 934. No change in how it plays.

### 3 (C, proven): a fence or wall 3 to 5 blocks before the burrow is still walked through (R20-49 half fixed)
**In play:** you fence the burrow in, but not right at its top. In the morning the sow and her piglets glide through the fence, or end their way inside it.
**Where:** `S/animal/WarthogBurrow.java:598-607`; `S/animal/WarthogDen.java:82`, `:279-282`, `:326-328`, `:381-387`.
**Proof:** `open` looks at one row of cells only: the middle column, from 2 blocks before the top on. The ways out run on without touching blocks: the sow's to 4.8 blocks before the top, the young's to spots 2.6 to 4.4 blocks out and up to 1.7 to the side. Nothing looks at those cells. (Behind such a fence they are then outside it, so it also does not hold them.)
**Tried to refute:** at the line's end `standOnGround` lifts one out of a low block, so none is hurt. The first 2 blocks, planks over the trench included, are fixed.
**Fix:** end the ways out about 2 blocks before the top and let them walk the rest as any animal. Only widening `open` would shut burrows on uneven ground, for the ground is only levelled to 3 blocks out. Play is the same.

### 4 (C, proven): a newborn piglet can be laid on the bed where an older one is already lying (R20-44 half fixed)
**In play:** only if you look into the chamber: when a second litter is born, one newborn lies inside a half grown one till morning.
**Where:** `S/animal/WarthogBirths.java:182-186`; `S/animal/WarthogDen.java:211-231`, `:742-750`.
**Proof:** a bed goes by the young one's place in the order of their ids, worked out afresh each time. A newborn's id is random. If it comes before an older one's that lay down as number 0, the newborn is number 0 now and is laid on that bed; the older one is not moved. With one older and three newborn that is 3 times in 4.
**Tried to refute:** the older ones do take their new beds, but only the next time they go in. The ways out are parted by the new order, so they do not come out as one.
**Fix:** in `giveBirth`, after the litter, settle again every young one that is inside and lying. No change in play.

### 5 (C, proven that it reads the land; seldom): the burrow's new look reads two blocks more than it checks are loaded (R14-6 partly back)
**In play:** small server stutters when a warthog is far from its burrow and the edge of the loaded land runs just before the hole.
**Where:** `S/animal/WarthogBurrow.java:592-599`; `S/animal/WarthogDen.java:246-247`.
**Proof:** `ready` asks for the land from the trench's top inward (0 to 11). `open`, run right after it, starts 2 blocks before the top (`z = -2`). If the chunk border lies between, that front chunk is not checked, and `getBlockState` on the server waits for it to be read from disk, once a second.
**Tried to refute:** needs the border on one of 2 lines (about 1 burrow in 8) and just that chunk unloaded while the other is loaded.
**Fix:** start the box in `ready` at -2: `site.at(0, 0, -2)`. No change in play.

### 6 (C, proven): penned bachelor impala still spend every afternoon walking at the fence (R20-10 half fixed)
**In play:** you keep one ram, or only rams, in a pen, and a herd with ewes lives within 200 blocks outside. From 15:00 to 18:30 (about 3 minutes) every day they push along the fence toward that herd and do not graze.
**Where:** `S/animal/ImpalaGoals.java:1398-1404`; `S/animal/ImpalaRams.java:693-737`, `:743-760`.
**Proof:**
1. In the afternoon the leader of a herd of rams (a lone grown ram too) is given a visit to the nearest ewe within 200 blocks. Nothing asks whether he can get there.
2. While that place is over 8 blocks off, `travelling` is true for him and his mates, and grazing turns straight into walking.
3. In `nextPatch` the visit is answered first and returns; the new count of legs that bring him no nearer (`onHome`) comes after it, so it never counts these.
**Tried to refute:** it ends at 18:30, or for that day once one of them has been seen off, which needs the herd ram to come within reach of the pen. The new minimum of a second a leg does take the cost out of it.
**Fix:** count those legs as `onHome` does, and after 30 with none nearer end the visit for the day (for instance `keepAwayDay = day()`). No change for rams that can walk there.

## Sound

Checked and found right, by reading:
- **Compiling:** no line found in the slice that would not compile (names, imports, access, argument lists of `ImpalaHerds.add`, `WarthogFamilyFeature.add`, `HomeGroup.bornBeside`, `nearestWithHome`, `TestIsolation.inDifferentTests`).
- **Warthog:** struck in the burrow the family runs out by the tunnel (R20-11), `rushing` always ends; one grown overnight follows the young's way out (R20-43); the sow leads before a boar and the one inside keeps the doorway (R20-46, R14-13); a sow sleeping out gives birth (R20-45); a dead one neither hooks nor glides (R20-87, R14-14); a killing blow alarms the mother (R20-14); the boar gives up his visit (R20-31); the mother is written down before the piglet is added (R20-12, R14-12). `open` cannot be false at a freshly dug burrow: that ground is levelled to 3 blocks out.
- **Impala:** meeting place on dry ground and out of the water (R20-9); home settles where they are (R20-10, but for 1 and 6); a ram on his way keeps to his new home (R20-38, R14-9); the lead ewe stays by her fawn (R20-39); the ram's rest (R20-40); the newborn hides where it stands (R20-41); death from its feet (R20-42); a spar ends with a partner dead or unloaded (R14-10).
- **Buffalo:** unloaded or unreachable land: it grazes, lies and tries again at the next part of the day (R20-8); no way for `waits`, `noWays` or `stays` to stick from one part to the next; a bull of another herd (R20-35, as far as it says).
- **Young ones born:** on a side with room (R20-37).
- **Lion:** the holding pose ends (R20-6); it gives a feast up after a minute (R20-33). **Gemsbok:** health kept as a share, its own day when cut off (R20-30, R14-11). **Cheetah:** out of deep and shallow water (R20-2). **Hyena:** no crash off its meal (R20-1), lets its leader be (R20-5), the next carcass (R20-83); one clan a spot (R20-4). **Tortoise:** paddles, gives up a rest or drink behind a fence, nothing when dead (R20-47).
- **`Nearing`:** a young one walking after a mother who walks on is never taken for cut off (the count starts anew once she has gone 6 blocks).
- **Tests:** `aFencedOffFawnGrazesOnItsOwn`, `aFamilyStruckInItsBurrowRunsOut`, `aPigletKilledAtOneBlowAlarmsItsMother`, `aPigletThatNeverKnewItsMotherTakesTheOnlySow`, `aCalmCheetahComesOutOfAPool` and `aHyenaFrightenedOffItsMealRuns` look fair and prove what they say; none found that should fail while the game is right. The older impala tests on fawns, the river, the explosion, sons, the empty herd and herding should still pass.

## Not reached

- The hare's files: no change since `3f9778a79`, so not read.
- `LionGoals.java` (order of the goals), `LionHunt.java` outside the parts named above, `BuffaloGoals.java` from line 1010 (its temper), `LeopardTortoiseEntity.java` outside its diff.
- `StepScene`, `clan` and `lion` helpers of the tests; the warthog, buffalo, lion and tortoise tests written before today were only looked through by name and for what the changes touch.
- How often 1 and 6 are seen, and all timings, were worked out from the numbers, not measured.

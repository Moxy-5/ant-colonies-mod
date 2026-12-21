# Reader 14: animals that want a place they cannot reach

Read so far: vanilla `PathNavigation`, `PathFinder`, `GoalSelector`, `Mob`, `MeleeAttackGoal`, `AvoidEntityGoal`, `RandomStrollGoal`;
`F/animal` `TrueFloors`, `SeekMateGoal`, `GuardPlaceGoal`, `GoExactly`; `S/animal` all goals of the warthog, tortoise, hare, impala,
gemsbok, cheetah, hyena, buffalo, lion and honey badger, the shared minds of the insects (`SmallCreature`, `PreyInsect`), the field cricket.

The vanilla facts all of this rests on (looked up): a mob may look at `follow range x 16` squares in one search
(`PathNavigation` constructor); a goal that cannot be reached always uses up that whole allowance; `PathFinder.findPath` then
gives the way to the nearest square and `moveTo` answers true for it, even when the animal already stands there; the next tick
`isDone()` is true. So "if `isDone()`, plan again" is a full search every tick or every second tick, for as long as it lasts.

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
**Fix:** take `|| isDone()` out (one search a half second is plenty behind a walking mother), and let the goal step aside when it has come
no nearer for 10 s, for a minute, so the young one grazes and lies down where it is. The warthog has the piece already (`WarthogGoals.Nearing`,
"ticks since it last came a block nearer", R14-4); moved into a shared helper it also covers findings 2, 3 and 4. Plays the same when she can be reached.

### 2 (B, proven): a hyena cut off from its clan's leader searches every single tick, and never drinks, wanders or lies down
**In play:** a hyena behind a fence, in a pit, or on the other side of water from its leader (10 to 32 blocks off) stands at the obstacle
staring. It does so all night, and all day too if it was on its feet when it got cut off.
**Where:** `S/animal/SpottedHyenaGoals.java:421-443`.
**Proof:** `tick()`: `if (h.onFeet() && (h.getNavigation().isDone() || h.tickCount % 10 == 0)) moveTo(leader)`. The hyena's goals run every tick,
so at the end of a route that falls short this is a search a tick, 896 squares each (follow range 56), the second dearest search of the land
animals. `canContinueToUse` (431-435) ends only when the leader is gone, fights, or is within 5 blocks. It stands above the day goal.
**Tried to refute:** `leader()` changes only when the leader dies or is out of the 32 blocks; `h.down() && restTime()` in `canUse` spares only one
already lying.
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

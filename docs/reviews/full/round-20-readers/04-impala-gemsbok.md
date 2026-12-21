Round 20, reader 4: the impala and the gemsbok, second read, 2026-12-21. Read only, nothing run.

Read in full: `ImpalaEntity`, `ImpalaGoals`, `ImpalaRams`, `GemsbokEntity`, `GemsbokGoals`, `HomeGroup`, `Grazing`, `Wariness`, `WarnMemory`, `HeavyTurn`, `CheetahHunt`, `ImpalaHerds` (without its opening numbers), `AnimalLife` (without its opening lines), `RoomToBreed`, `ClipMap`, `Duets.Player`'s tick, both renderers and models (`ImpalaModel` without its opening lines), both life files, loot tables and world files. In part: `CrocodileEntity` (its hold on an impala, whom it takes), `RemainsEntity`, `RemainsRenderer`, Minecraft's route code.

S = `savanna/src/main/java/com/antcolonies/savanna`, MC = Minecraft's own source.

### 1 (B, proven by reading; how often was not measured): a fleeing impala herd can choose the middle of a river as its meeting place, and then stays there
**In play:** you come at a herd from the land side, with a river behind it. The herd scatters, then gathers again in the open water: all of them bobbing, looking back for 20 seconds, then "grazing" on the water with heads down. If the bank is more than 6 blocks off they stay until the next drink (10:30), the night, or a new fright. That can be several minutes, in crocodile water. This is the half of R14-2 that its fix did not reach.
**Where:** `S/animal/ImpalaEntity.java:862` (the meeting place); `S/animal/ImpalaGoals.java:264-271` (going there), `:279` (the watch), `:1285` and `:1331` (the leader's next patch)
**Proof:**
- `flee` puts the meeting place 40 blocks past the herd's middle, straight away from the danger. Nothing asks whether that is dry land. (The gallop before it does ask: `clearAhead` wants `footing`.)
- In REGROUP each impala walks to its spot round that place with `Leg.step`. `FloatGoal` lets routes cross water, so the route is found. Within 2 blocks of the spot the flight ends (`fleeUntil = tickCount`).
- `FleeGoal.stop` sets a 400-tick watch, and `WatchGoal` stands still wherever it is, water or not.
- Then `GrazeGoal`: in water `bitesAtSnout` is 0, so it wants to walk. The leader asks `LandRandomPos.getPos(i, 6, 2)`, which only gives land (MC `LandRandomPos.movePosUpOutOfSolid`, `isStableDestination`). With no land within 6 it gives null, and `begin` answers "nowhere to go: this patch again": it plays the grazing clip on the water, then asks again, without end. Walking toward the nearest grass has the same 6-block limit. Its mates only go to spots round the leader, so they stay too.
- Rivers are wide enough: `docs/DESIGN.md:363` gives a median of 24 blocks, and herds are laid within about 64 to 72 blocks of water.
- The test `anImpalaFleesThroughARiver` has a river 9 wide and one ewe whose meeting place lies beyond it, so it passes.
**Tried to refute:** no other goal takes it out by day. The impala has no "leave the water" goal (the buffalo and lion have `SwimOutGoal`, the gemsbok now `LeaveWaterGoal`). It is rescued when the leader is over 48 blocks from home and land lies within 16 that way, at 10:30 if it has not drunk that day, and at night if there is open ground within 24. If there is none, `NightGoal` lies it down where it is.
**Fix:** in `flee`, if the meeting place is not dry ground, turn it to the nearest way that is (as `clearAhead` does). And give a calm impala in water a way out to the nearest bank, as the gemsbok has. Play is otherwise the same.

### 2 (B, proven by reading; only for impala that are fenced in or moved): an impala that cannot get back to its home range never grazes again, it walks at the fence all day
**In play:** you lead a few impala home and pen them more than 48 blocks from where they came from: every morning and afternoon the leader pushes along the side of the pen that faces its old home, and none of them settles to graze. It also happens in a pen built round a herd where it lives: each young ram, once a teen, takes a bachelor herd up to 160 blocks away as his home and spends his life at the fence.
**Where:** `S/animal/ImpalaGoals.java:1265`, `:1320`; `S/animal/ImpalaRams.java:669`, `:732-753`; `S/animal/ImpalaEntity.java:1127`
**Proof:**
- `headFor` gives the home whenever the leader is over `HOME_RANGE` (48) from it. `travelling` is then true for the leader and all its mates, and `begin(GRAZING)` turns straight into `begin(WALKING)`.
- `nextPatch` sends the leader up to 16 blocks toward home. A route Minecraft cannot finish goes to the nearest point, ends, and the next goal tick (every 2 ticks) starts the same again. There is no count of tries and nothing ever changes the home.
- At the fence that is a new route search up to about 10 times a second for each such animal (search limit: follow range 40 x 16 = 640 squares), so it also costs server time.
- `leaveForBachelors` and `callRam` change a ram's home without asking whether he can get there.
**Tried to refute:** on a lead tied to a fence it does stop (Minecraft limits its spots to 5 blocks round the knot), but not once let loose in the pen. Drinking, the midday rest, the night and births still work. A spawn-egg impala takes the place it stands as home, so it is not affected.
**Fix:** count legs that brought it no nearer home. After about 10, the leader takes the place where it is as its herd's home (the mates with it too). Changes nothing for a herd that can walk home.

### 3 (C, proven; how often was not measured): a newborn can be born inside the ground or a tree trunk
**In play:** on a slope or beside a trunk (they rest under trees at midday, when births come) the fawn appears inside the block at its mother's left. It is hurt at once, and the whole herd bolts with nothing there. The fawn's hidden first day is over before it began. A gemsbok calf beside a one-block step is not hurt, but lies sunk in the ground for its first 2.5 minutes; beside a trunk or a two-block step it can suffocate.
**Where:** `S/animal/ImpalaEntity.java:1073` (the place), `:896` (the hurt); `S/animal/GemsbokEntity.java:787`. The buffalo's `giveBirth` (`S/animal/BuffaloEntity.java:1061`) is written the same way.
**Proof:**
- The young is put 0.9 (gemsbok 1.2) blocks to the side at the mother's own height. Nothing looks at what is there.
- A newborn fawn's eyes are about 0.86 up, so inside a block one step up. MC `LivingEntity.java:414` hurts it for 1 (`isInWall`). `ImpalaEntity.hurt` then calls `endHiding()` and `flee(null, its own place)`, which takes every mate within 24 blocks along.
- The calf's eyes are about 1.15 up, over a one-block step, so it takes no hurt, and nothing lifts it out.
**Tried to refute:** Minecraft lets a mob walk out of a block it is inside, and the mother's own cell is free, so a fawn mostly gets out with 1 or 2 hurt (of about 7).
**Fix:** use the side spot only if the young's box is free there; else the other side, else the mother's own place (as the warthog does). No change in play.

### 4 (C, proven): two bachelor herds in reach keep a lone grown ram walking to and fro between them
**In play:** a grown son driven out by his father never joins anybody: he turns round every 10 seconds.
**Where:** `S/animal/ImpalaEntity.java:1102-1129` (`alone` at `:1105`)
**Proof:** `alone` is "grown and no mates within 64". He takes the nearest rams-only home other than his own. On the way his new mates are still over 64 off, so 200 ticks later he is `alone` again, and his new home is the one left out: he takes the second one, then the first again. At a trot (2.5 blocks a second) he covers at most 25 blocks between turns. Another lone son's home counts as a bachelor home too, so two are not rare.
**Tried to refute:** with only one such home in reach nothing else is found and he arrives. He also arrives if he comes within 64 of mates while their home is the one he has. R14-9 (open) is the same root, but its written fix only covers a ram sent by `callRam`.
**Fix:** widen R14-9's fix: any ram who has just taken a new home is not `alone` until he has been within 48 blocks of it.

### 5 (C, proven): when the lead ewe's own fawn lies hidden far from home, she pulls the herd back and forth
**In play:** for the fawn's first day (about 7 minutes of daylight) the herd walks toward home, back to the fawn, toward home again, and hardly grazes.
**Where:** `S/animal/ImpalaGoals.java:1265`, `:1313-1321`; `S/animal/ImpalaRams.java:732-753`
**Proof:** over 16 blocks from the fawn she goes back toward it; within 16 she falls through to the next rule, "over 48 from home: up to 16 blocks toward home". Over 48 from home `travelling` also forbids everybody to graze. It needs a birth more than 48 blocks from home, which can happen: water is looked for up to 64 blocks off and the midday shade up to 32 more.
**Tried to refute:** up to about 75 blocks from home part of the walk lies inside the 48, and there they do graze. It does not happen when another ewe is the mother.
**Fix:** while the leader has a hidden fawn, `headFor` gives no home and `nextPatch` skips the walk home.

### 6 (C, proven): a herd ram never gives up on a ewe he cannot reach
**In play:** a ewe in a pit or behind a fence, over 12 blocks from the lead ewe: the ram trots at the obstacle most of the morning and afternoon, every day, instead of grazing.
**Where:** `S/animal/ImpalaRams.java:193`, `:209`, `:301`
**Proof:** the 30-second rest between herdings counts from `herdedAt`, which is set only when he has got round behind her. If he never does, the goal runs out (`left`, 400) and may start again within 10 ticks.
**Tried to refute:** a ewe who can walk goes back to her spot by herself. He stops at night, while she lies down, and from 10:30 to 11:30.
**Fix:** set `herdedAt` when the goal stops as well.

### 7 (C, proven): a newborn that cannot reach its hiding place never lies down
**In play:** a fawn whose nearest tall grass is behind a fence stands and walks at it all day instead of lying hidden.
**Where:** `S/animal/ImpalaGoals.java:568-576`
**Proof:** when `leg.gaveUp()`, the code goes on to `leg.reset()` and `want(REST)`. On the next tick it is still over 0.6 from its bed and no longer "given up", so `onFeet()` turns the lying down back (`ClipMap.way`), and six more routes follow. The night's goal has the same shape without the reset and is right.
**Tried to refute:** the place is within 6 blocks and one step up or down, so in open land it is nearly always reached; this needs a fence, a wall or a ditch.
**Fix:** when it has given up, make the place where it stands its hiding place.

### 8 (C, proven): an impala killed by one blow while it grazes drops through its lying pose
**In play:** kill a grazing impala outright: in a quarter of a second it is on its belly, then rolls over, instead of falling from its feet. If you are within 8 blocks it may then switch to the standing death half way.
**Where:** `S/animal/ImpalaEntity.java:669`, `:1188`, `:1554`
**Proof:** `down()` is true for grazing as well as lying, and `animate` picks `death_down` by it. That clip starts with the body 10.4 px down (as `rest`); grazing it is 1.35 px down. The buffalo asks for lying only (`BuffaloEntity.java:509`). Then `tick()` goes on thinking while it dies: `look` finds the player, `flee` sets a grazing one to CALM, and the clip changes to `death`.
**Tried to refute:** a first hit that does not kill sends it running, and then the death is right; so only one-blow kills (a ewe has 12 health, a ram 14).
**Fix:** pick `death_down` only when lying, and leave `tick()` after the duet part when it is not alive.

## The first read's fixes
- **R14-1 (gemsbok in water):** whole. Its flight only aims at land within 16 blocks, so when it stops in water there is land within the new goal's 16.
- **R14-2 (impala in water):** right for what it changed (no impala or ram goal takes the jump any more), but not whole: finding 1.
- **R14-9 to R14-12:** still open in the code, as `OPEN-BUGS.md` says.

## Sound
- **Births against deaths:** a breeding herd stops at 11 with its ewes staying and its rams leaving, so rams do not pile up without end. The cheetah leaves herds under 6 grown and never takes the only ram; the crocodile spares small herds and the last ewe. The gemsbok's toll never touches a herd under 4 grown, and births and spawning stop at 6.
- **All ewes or all rams dead:** a herd of rams lives on as bachelors; a herd of ewes calls a ram, or waits for a son to grow up. No crash with an empty herd or no leader.
- **The mother dies or is unloaded:** a fawn takes the nearest ewe, and hiding ends by the game clock. A gemsbok calf falls back on the leader.
- **Hunted:** a cheetah's duet cut by a hit, a death or an unload frees the impala, and it runs. The mark "leaves a carcass, no drops" is set only in the moment of the kill, so an escaped impala still drops its loot. A crocodile's hold gives its mind back however it ends. Nothing in the python's, lion's or eagle's code takes an impala or gemsbok.
- **Sparring:** ends when either runs, is hurt or is caught (but for R14-10, open).
- **The clock:** days are compared as "the same day or not", so `/time set` and sleeping do no harm. With the daylight cycle off outside midday no young are born, which follows from the plan.
- **The gemsbok's fight** ends 12 seconds after the last hurt, also against a player it cannot reach.
- **Data:** names, spawn eggs, loot tables, spawn rules, pictures and every clip the code names are there.

## Not reached
- `Turns` past its first 200 lines: neither animal uses it (the impala's body plan has no turns).
- The rest of `F/animal` (`SeekMateGoal`, `HitChain`, `TrueFloors`, `Carried`, the egg clutches): neither animal uses them. `Attention` and `LifeNumbers` were not read.
- `MoveRider` and `Placement` (the shared block moves and duet placing) were read only where the impala calls them.
- The lion's, python's and eagle's hunts: only searched for these two animals, not read.

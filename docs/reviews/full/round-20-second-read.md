# Round 20: the second, slower read (reading round, 2026-12-21)

**What was read:** the lion, buffalo, scrub hare, cheetah, spotted hyena and vulture, which no round had read; the impala and
gemsbok, the warthog and tortoise, the python and badger, the bees, the spider, the moth and water bug, the small insects and
the trees a second time; and four faults followed through every animal: the clock set or skipped, saving and unloading,
places nobody can reach, water with unloaded land and sudden ends.

**How it was read.** 15 Opus readers side by side, read-only, each finding tried to be refuted by its own reader; nothing was
run. **The lead (Claude) checked every grade A finding against the code itself; B and C findings stand as the readers traced
them.** The brief and the readers' own files, with what each found sound and did not reach: `round-20-readers/`.

**Not read this time:** the making of new land, small plants and bushes, the drawing.

S = `savanna/src/main/java/com/antcolonies/savanna`, F = `framework/src/main/java/com/antcolonies`. Grades: **A** breaks
play, **B** looks or plays wrong, **C** small or rare.

87 findings: 3 A, 29 B, 55 C (7 more were found twice and are named under their twin).

## Grade A

### R20-1 (A, proven): the game crashes when a hyena at (or on its way to) a carcass is frightened off it

**Status (2026-12-21): fixed (bcf4516c3): a hyena frightened off its meal runs; test `aHyenaFrightenedOffItsMealRuns`.**

**In play (2026-12-21):** A. hyenas are eating a carcass, or walking to one. The player walks up to them (7 blocks for one or two hyenas, 3.5 for a clan of three or more), or a lion comes near a lone hyena at a carcass. The world crashes ("Ticking entity") on the very next tick. Hitting a hyena at its meal does it about every other time.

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

(Reader's file 03 no. 1.)

### R20-2 (A, proven): a calm cheetah that gets into water never leaves it

**Status (2026-12-21): fixed (bcf4516c3): a cheetah in water swims out; test `aCalmCheetahComesOutOfAPool`.**

**In play (2026-12-21):** A. a cheetah wandering across a stream, or ending a run in one, stops at the first wet step and stays there, bobbing on the spot day and night, never hunting, resting or drinking again.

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

(Reader's file 03 no. 2, also 15 no. 1.)

### R20-3 (A, proven): after `/time set day` in an older world, every thorn tree and baobab stops growing, ageing and dying for as many days as the world had run

**Status (2026-12-21): fixed (65d55963e): the days are counted on and never go back (`WorldDays`; its rule in `WorldDaysTest`), and a world already hit has its trees' days put right once as it loads.**

**In play (2026-12-21):** A. in a world on day 30 the owner types `/time set day`. Young trees stay the size they are, grown ones never age, die, or drop branches and sticks (termite food, the eagles' nest sticks), until the world's day number has passed 30 again. Someone who types `/time set day` each evening instead of sleeping keeps the world on day 0, and there no tree ever grows at all. Nothing in the game says so.


**Where:** `S/tree/Forest.java:685` (the question), `:898-900` (the mending that is never reached), `:440-442` (the day number).

**Proof:**
- Each tree keeps the last day it lived (`lastDay`, saved). Once a second each loaded tree is asked: `cut || t.lastDay < today || !t.upToDate() || dead and changing` (685). Only then is it brought up to date.
- After the clock went back, `lastDay` is 30 and `today` is 0. A living tree whose shape is the right one answers no to all four.
- There is a mending for just this, "the clock was set back" (`if (t.lastDay > today) t.lastDay = today`), but it is inside the work that 685 no longer starts.
- The status of R5-19 (`round-05-termites.md:437`) already says "Left: the trees count their days the same way, not changed here". It never came into `OPEN-BUGS.md`, and no later round took it up.

**Tried to refute:** a tree that is not up to date (waiting to be redrawn, just cut) does get mended, and so does one given bone meal (it is brought up to date first);
all others wait. Shepherd's trees, corkwoods, rock figs and mopanes past their young look never age anyway (`stays()`, 298-300), so they only lose their
growing. The umbrella thorn, the camel thorn and the baobab, which are the savanna's big and young trees (`GiantTreeStructure.java:53`), are all hit.

**Grade:** A because the same fault was made an A for the eagles (R13-4) and the hives (R15-1). It harms nothing that stands, so the lead may well call it a B.

**Fix:** the shared clock above. Alone: let the tree book save the last day clock it saw, and when the clock is behind it, move every stored day of the trees back by the
same whole days (`lastDay`, `died`, `rotFrom`, and the book's rain days, land squares, fire days and smouldering trunks), as `Hive.clockBack` does. Just adding
"or `lastDay` is later than today" to 685 mends this finding but not 2 and 4. Play changes only in that trees go on.

(Reader's file 12 no. 1.)

## Grade B

### R20-4 (B, proven): the world sends two or three cheetahs at once, and two or three hyena clans on one spot

**Status (2026-12-21): fixed (bcf4516c3): they spawn one group a spot.**

**In play (2026-12-21):** B. on the gold plains, often a pair or trio of cheetahs where the plan says one. On the deadwood flats, a crowd of up to about 20 hyenas in one place, where the plan says 3 to 5 grown and up to 2 cubs. They then stay as long as a player is near.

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

(Reader's file 03 no. 3.)

### R20-5 (B, proven): a hyena that cannot reach its leader plans a route every tick, without end

**Status (2026-12-21): fixed (bcf4516c3): it lets its leader be for 20 seconds after five ways that came no nearer.**

**In play (2026-12-21):** B. fence in, pit or carry off by boat the leading female, or let her lie on a ledge or island the others cannot get to: the rest of the clan press at the nearest point, never lie down, patrol or drink, and the game slows for as long as it lasts.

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

(Reader's file 03 no. 4, also 14 no. 2.)

### R20-6 (B, proven): a lioness who lets go of a grown (or half-grown) buffalo stays in her holding pose; she slides about in it, cannot fight back, and can stand frozen in it for hours

**Status (2026-12-21): fixed (c261704dc): it stands up when its hold is lost.**

**In play (2026-12-21):** B. (a) A pride pulls down a grown buffalo. When it dies the lionesses do not stand up: they keep clamping or pressing down on thin air, and then slide to the carcass in that pose until they lie down to eat. (b) You shoot the buffalo they are holding (or it dies in deep water): no carcass is theirs, and each lioness then stands rearing or crouched in her hold for the rest of the night: no walk, no drink, no roar. (c) You hit a lioness while she holds a buffalo: she lets go, turns to you, and never strikes; afterwards she is stuck as in (b).

**Where:** `S/animal/LionHunt.java:656-663, 918-923, 1187-1190, 776-786, 1314-1320`, `S/animal/LionEntity.java:501-505, 526-538`,
`S/animal/LionGoals.java:457-460, 478-480, 495-504, 391-394, 779-785`, `assets/antcolonies/animations/entity/lioness.animation.json`
(`cling`, `throat_hold`, `hold_down`: `"loop": true`)
**Proof:**
1. Holding, she is put on the hold's clip: `l.setDoing(clip)` (`LionHunt:1300`): CLING or THROAT_HOLD on a standing one, HOLD_DOWN on one brought
   down. These three clips loop, so they never play out (`LionEntity.playedOut`, 495-498, only for one-shots) and `endPlayedOut` never ends them.
2. Letting go only sets `holding = false` (`LionHunt:662`, 1267, `endHunt` 229). The places that clear a pose name others: `HuntGoal.stop` STALK and
   FREEZE (659), `standUp` STALK, FREEZE and two moods (920), `fight` STALK and FREEZE (1188), `endTry` and `lieDown` only start from CALM (780, 1317).
3. `upright()` does not clear it either: the clip map does not name these clips, so they count as standing (`ClipMap.way` returns null) and it
   answers "on her feet" with the pose still on.
4. (a) The prey dead: `decide` sends her to WAIT (703-709), then FEAST; `feast` walks her to her spot (1380) while `LionEntity.animate` (1477-1481)
   still draws the hold; only `toward(FEED)` (1391) ends it.
5. (b) No carcass of her den (`BuffaloEntity.die:1175` gives the body to nobody when a player kills it; in deep water none is left, 1156): after 5 s
   WAIT ends and her day takes over. `DayGoal.go` asks `getUp()`, which is true only for CALM (503): false every tick, for good. `chorus` (392)
   and `waking` (1068) are stopped the same way.
6. (c) `TemperGoal.attack` returns at `if (d != CALM) return` (1783) every tick, until her anger is over.
What ends it: a horn hit (`HIT_RECOIL`), the next hunt's stalk (at the earliest the next dusk or dawn, and only if there is prey), or a reload.
It happens at every kill of a grown buffalo. A calf is pinned with a clip that plays once, so small calves do not show it.
**Tried to refute:** searched for every use of the three poses: only their names, `has()` and tests. `Placement`, `stopRiding` and `LionEntity.tick` do
not touch the doing. The hunt tests check the hold itself, not what follows it.
**Fix:** when her hold is over (in `LionEntity.tick`, where she gets off the prey, 1041-1043), if her doing is CLING, THROAT_HOLD, HOLD_SINK or
HOLD_DOWN, set it to CALM. One place covers every way out. No change to how the game plays otherwise.

(Reader's file 01 no. 1.)

### R20-7 (B, proven that nothing heals a lion; how fast a pride shrinks is likely): a lion never gets back any health, so every horn hit of its life adds up until it dies, and nothing replaces it

**Status (2026-12-21): fixed (c261704dc): fed, it is whole again in about two days.**

**In play (2026-12-21):** B. a pride near you hunts every couple of days. The buffalo's bull and the calf's mother toss a lioness now and then. Each toss stays on her for good: after about six in her whole life she drops dead, however long ago the others were and however well she has eaten. Lions do not breed yet and are only laid in new land, so a pride you leave living beside you loses its lionesses one by one, and with the last of them it never hunts again. A lion you once hit is as weak a month later, and only a healing potion helps it.

**Where:** `S/animal/LionHunt.java:1417-1422` (a bite of the feast) and `1442-1449` (`eaten`), `S/animal/LionEntity.java:741-757`,
`S/animal/BuffaloEntity.java:653-654, 890-899`; compare `S/animal/CheetahGoals.java:192`, `SpottedHyenaGoals.java:361`, `VultureGoals.java:160`,
`HoneyBadgerGoals.java:786`, `OtterEntity.java:1210`
**Proof:**
1. In both mods nothing gives a lion health: no `heal` or `setHealth` in any lion class or in the shared animal classes (searched all of both).
   Minecraft does not heal a mob by itself (`LivingEntity.heal` is only called from outside it).
2. The cheetah, hyena, vulture, badger and otter each gain health as they eat. The lion's bite only counts the meat.
3. A buffalo's hit is 8; a lioness has 40 health and armour 2: the sixth hit kills. The bull and the calf's mother charge a lion that is on a herd
   mate (`BuffaloGoals:1118-1130`), at every hunt that gets that far; each pride is hungry again after two days (`LionHunt:64`).
4. The buffalo does not heal either, but a herd has calves. The lions' breeding is step 3 of the plan, not built.
**Tried to refute:** the plan gives the health and the hits and says nothing of healing, for or against; a hurt lioness backs off for 3 s but never stays
out of a hunt for being weak. Unsettled: how many hits a hunt really costs (not measured; I read only).
**Fix:** a lion gains a little with each bite of the feast (the hyena's one line, `heal(1.0F)`, or more: a lioness takes only 4 bites), and perhaps a
slow healing while it rests. It changes play a little: prides last. The amount is a pick.

(Reader's file 01 no. 2.)

### R20-8 (B, proven): a buffalo taken far from its pan stands like a statue for good

**Status (2026-12-21): fixed (f24ca8e50): it grazes and lies down where it is; it takes no new home there.**

**In play (2026-12-21):** B. lead a buffalo away to a pen at your base. Once its pan is far enough away not to be loaded, it never grazes, drinks or lies down again, day or night. It still warns, charges and runs. A smaller form: fenced in near its pan, it stands for the rest of that part of the day.

**Where:** `savanna/src/main/java/com/antcolonies/savanna/animal/BuffaloGoals.java:364-366`, `:456-485`, `:423-438`; `BuffaloEntity.java:960`.
**Proof:**
1. Every part of its day starts with choosing a stand round its home (its pan's middle), `chooseStand` 456-496.
2. If the land there is not loaded, that answers no (467-469 at midday, 483-485 otherwise), and it waits 2 seconds and asks again (364-366), without end.
3. Grazing and lying only happen once it is at a stand. The one exception, grazing on until its turn to set off (351-355), lasts only until its departure time.
4. Its home is set once, when it has none, and never changes, so nothing ends this while the pan stays unloaded.
5. The fenced form: the place is loaded but out of reach, so `cannotReach` waits 30 seconds and tries the same place again (423-438), until the next part of the day picks another.

Every time a buffalo is kept away from its pan. Buffalo can be led (vanilla `Mob.canBeLeashed`, `Mob.java:1405`, refuses only monsters).
**Tried to refute:** a buffalo from a spawn egg takes its home where it stands, so it is fine in a pen. The plan does say "Land not loaded: it waits"
(`docs/plans/buffalo.md:86-87`), so the waiting is meant; that it can last for ever does not seem to have been thought of. Not in `OPEN-BUGS.md`.
**Fix:** while it waits, let it graze or lie where it stands, as a small step it cannot make already does (425-430). Whether a buffalo kept far away for days
should also take a new home there is the owner's call: that changes how it plays. The first part does not.

(Reader's file 02 no. 1, also 14 no. 7.)

### R20-9 (B, proven by reading; how often was not measured): a fleeing impala herd can choose the middle of a river as its meeting place, and then stays there

**Status (2026-12-21): fixed (2aaa5784a): the herd meets on dry ground, and one left in water walks out.**

**In play (2026-12-21):** B. you come at a herd from the land side, with a river behind it. The herd scatters, then gathers again in the open water: all of them bobbing, looking back for 20 seconds, then "grazing" on the water with heads down. If the bank is more than 6 blocks off they stay until the next drink (10:30), the night, or a new fright. That can be several minutes, in crocodile water. This is the half of R14-2 that its fix did not reach.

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

(Reader's file 04 no. 1.)

### R20-10 (B, proven by reading; only for impala that are fenced in or moved): an impala that cannot get back to its home range never grazes again, it walks at the fence all day

**Status (2026-12-21): fixed (2aaa5784a): it makes its home where it is.**

**In play (2026-12-21):** B. you lead a few impala home and pen them more than 48 blocks from where they came from: every morning and afternoon the leader pushes along the side of the pen that faces its old home, and none of them settles to graze. It also happens in a pen built round a herd where it lives: each young ram, once a teen, takes a bachelor herd up to 160 blocks away as his home and spends his life at the fence.

**Where:** `S/animal/ImpalaGoals.java:1265`, `:1320`; `S/animal/ImpalaRams.java:669`, `:732-753`; `S/animal/ImpalaEntity.java:1127`
**Proof:**
- `headFor` gives the home whenever the leader is over `HOME_RANGE` (48) from it. `travelling` is then true for the leader and all its mates, and `begin(GRAZING)` turns straight into `begin(WALKING)`.
- `nextPatch` sends the leader up to 16 blocks toward home. A route Minecraft cannot finish goes to the nearest point, ends, and the next goal tick (every 2 ticks) starts the same again. There is no count of tries and nothing ever changes the home.
- At the fence that is a new route search up to about 10 times a second for each such animal (search limit: follow range 40 x 16 = 640 squares), so it also costs server time.
- `leaveForBachelors` and `callRam` change a ram's home without asking whether he can get there.
**Tried to refute:** on a lead tied to a fence it does stop (Minecraft limits its spots to 5 blocks round the knot), but not once let loose in the pen. Drinking, the midday rest, the night and births still work. A spawn-egg impala takes the place it stands as home, so it is not affected.
**Fix:** count legs that brought it no nearer home. After about 10, the leader takes the place where it is as its herd's home (the mates with it too). Changes nothing for a herd that can walk home.

(Reader's file 04 no. 2.)

### R20-11 (B, proven): a warthog struck in its burrow does nothing: it lies there till it is dead

**Status (2026-12-21): fixed (9deb83348): the whole family runs out; test `aFamilyStruckInItsBurrowRunsOut`.**

**In play (2026-12-21):** B. go down the hole at night (you have to crouch in the tunnel, so the sow never notices you), or dig down into the chamber, and hit them. No warthog wakes, runs or turns its tusks. You can kill the whole family one after another in their beds. By day the same goes for a family hiding after a flight.

**Where:** `S/animal/WarthogEntity.java:763` (with `:271-273`), `:838-844`; `S/animal/WarthogDen.java:357-391`, `:435`, `:448-451`, `:601`
**Proof:**
- `hurt` answers a blow only `if (hit && ... && free())` (763). `free()` needs `den() == OUT` (272). Inside, or on a line, nothing at all follows: no flight, no tusks, and no call to the mother (771-776 is inside the same `if`).
- `tick()` returns at 838-844 for one that is not free, so its watch (`WarthogGoals.look`) does not run either.
- Inside, the only watch is `dangerNear` at the mouth. At night it leaves out a crouching player (435). The tunnel is 1.5 blocks high at its top end (`WarthogBurrow.tunTop` 227-229 under the lip and the turf), so Minecraft makes a player there crouch.
- A player who stands up in the chamber may be noticed. Then the sow only walks up to the mouth and looks out: her charge needs the player in the open trench (frame z 0 to 5, 448-451 and 601). The piglets lie on.
- The chamber's roof is not looked at by `whole` (`WarthogBurrow.java:598-610` reads only the dug cells), so digging in through it wakes nobody either.
- Each blow also shifts the lying body: the knock is carried out once with no walls (`noPhysics`, vanilla `Entity.move` 620-621) before 362 stops it, and inside nothing puts it back on its bed.
**Tried to refute:** the plan's part D (a broken-in burrow, not built) covers waking when the roof is broken, not being hit. No other goal runs: every goal asks `free()`. The first read did not name it.
**Fix:** in `hurt`, when it is inside or on a line and its burrow is whole: the family wakes, each starts its line out (`followOut` / `outFromMouth`), and the grown one hooks at a survival player within reach first. The smallest version: `den.leave` for the whole family, then the usual flight or tusks. It changes play: a burrow can no longer be emptied for free.

(Reader's file 05 no. 1.)

### R20-12 (B, proven): the piglets laid with new land never know their mother, so about when they are grown the sow is mostly put out of her own burrow, and a son at its head stops the births

**Status (2026-12-21): half fixed (9deb83348): new land's young know their mothers, and in an older world a growing one takes the family's only sow (test `aPigletThatNeverKnewItsMotherTakesTheOnlySow`). Left: litters already grown in older worlds cannot be told.**

**In play (2026-12-21):** B. a week or so after you find a new family, its sow sleeps out on the grass at night while one of her grown children lies in the burrow. If that one is a son, no boar comes to the family any more, though the sow is alive and well.

**Where:** `S/worldgen/WarthogFamilyFeature.java:167-169`, `:243`; `S/animal/WarthogBirths.java:65-83`; `S/animal/WarthogDen.java:172-190`
**Proof:**
- `add` ends with `level.addFreshEntity(w)` (243). In world making that is `WorldGenRegion.addFreshEntity` (319-325), which calls `ProtoChunk.addEntity` (190-196): the piglet is written to NBT there and then. `piglet.setMother(sow.getUUID())` comes after (169) and changes an object that is thrown away. (R13-1's and R14-12's fault. The first read says the warthog is free of it; it is not.)
- So `motherId` is null for every laid piglet, and `underMother` is false for good (66-68).
- They are grown 6.7 to 8 days on (laid 0 to 1.3 days old, `LifeNumbers.spawnYoungAge`; 4 + 4 days). From then on `leader` takes the lowest id among the sow and all her grown children (177-183). With 2 to 4 children the sow stays leader only 1 time in 3 to 5.
- Not the leader, she does not go in (`sleepsIn`, 188-190) and is no `breeder` (82). A son at the head is no breeder either (79), so nobody in the family is. He leaves only if a boar home with room is loaded within 160 blocks (`leaveHome` 220-248).
- R14-13 needs the mother dead. This happens with her alive, in every laid family.
**Tried to refute:** `setMother` is called nowhere else for them. `mother()` falls back to the nearest grown female, which hides the fault while they are young. The game test `newLandDigsTheFamilysBurrow` lays into a living world (a `ServerLevel`), where the late `setMother` does work, so it cannot see this.
**Fix:** hand the mother's id to `add` and set it before `addFreshEntity`. Families already laid keep the fault; R14-13's fix (a grown female leads before any male) would mend most of it for them. It plays as the plan says.

(Reader's file 05 no. 2.)

### R20-13 (B, proven): a tortoise whose bed, shade or water lies just past a fence walks against the fence for hours

**Status (2026-12-21): fixed (9deb83348): it gives up a place just past a fence.**

**In play (2026-12-21):** B. pen a leopard tortoise in with tall grass or a bush right outside the fence. At dusk it walks up to the fence and goes on walking on the spot all night instead of pulling into its shell. The same happens at midday with a tree's shade just outside, and from 15:00 to 18:30 with water just outside. The same again next day.

**Where:** `S/animal/LeopardTortoiseGoals.java:200-203` (rests), `:280-282` (drink)
**Proof:**
- `findCover` (`ScrubHareGoals.java:294-318`), `shade` and `bank` pick the nearest spot by distance alone, with no thought of a way there.
- The route to a spot out of reach ends at the nearest point. Beyond a fence that is about 1.6 blocks from the spot's middle (half the post 0.125, half the tortoise about 0.45, and 1 block).
- Then `isDone()` is true and `within(t, spot, 2.0)` is true, so line 203 sends it straight on, every goal tick. This branch counts no tries and has no time limit; the way out (`++tries > 3`, 204) is on the branch it no longer reaches.
- It is never `within 0.4`, so `want(posture)` (191) never comes. The rest ends only when its hours do (`canContinueToUse` 170-172). The drink is the same: `drankDay` is not set, so it ends only at night (242).
- R14-7's fix gave the last bit straight on a limit (`STRAIGHT_ON`) in `GrazeGoal` only.
**Tried to refute:** a spot more than 2 blocks past the fence is given up after 3 tries, and in the open the route leads round. Minecraft's own stuck check watches routes only, not a wish handed to the move control. The warthog has the limit (`STRAIGHT_MOST`).
**Fix:** give both branches the grazing's limit: after `STRAIGHT_ON` ticks of straight on, the rest is taken where it is (`spot = null`) and the drink is given up for the day. No change for one that can get there.

(Reader's file 05 no. 3, also 14 no. 6.)

### R20-14 (B, proven): a piglet killed at one blow alarms nobody

**Status (2026-12-21): fixed (9deb83348): the family runs and the mother comes; test `aPigletKilledAtOneBlowAlarmsItsMother`.**

**In play (2026-12-21):** B. shoot a piglet dead with a full-drawn arrow from 15 blocks: its mother and the others graze on beside the body. Kill one with an iron sword: the sow never turns her tusks on you, she only runs because you stand near.

**Where:** `S/animal/WarthogEntity.java:763`, `:770-776`, `:484-495`
**Proof:**
- Everything a blow sets off (the family's flight at 769 and 778, the mother's tusks at 771-776) is under `if (hit && ... && isAlive() ...)` (763). A blow that kills leaves `isAlive()` false.
- A piglet has 16 x its size in health (489): 5 to 7 in its whole piglet time (sizes 0.33 to 0.44). An iron sword does 6, a full-drawn arrow 6 to 10.
- Nothing else tells the family: there is no `die` override, and `look` sees only dangers within their own reach (a player 7 blocks to run, 12 to notice).
**Tried to refute:** near the player `look` does send them running, so with a sword only the mother's charge is missing. From farther off nothing at all happens. A blow that only wounds works as planned.
**Fix:** ask `isAlive()` only for the struck one's own answer, and let the family's flight and the mother's tusks follow a killing blow too. This is what the plan says ("a sow whose piglet is hit").

(Reader's file 05 no. 4.)

### R20-15 (B, proven): a coiled or sleeping python that is hit snaps straight in about half a second instead of uncoiling

**Status (2026-12-21): fixed (c70431aa1): it unwinds, then flees; checked in `aPythonThatFledToWaterRestsAtANewSpot`.**

**In play (2026-12-21):** B. hit a python that lies basking, in its shade coil, or asleep after a meal. The whole snake goes from a coil to a straight line in about half a second (its head comes out 2.5 to 5.5 blocks away, by its size) and is off. It should unwind first with its uncoiling clip, which lasts 2 seconds. When it is only pressed, not hit, it does unwind properly.

**Where:** `S/animal/RockPythonEntity.java:713-714`, `:685-693`, `:437-446`, `:567-577`; `S/animal/RockPythonMind.java:185-191`
**Proof:** a hit on a coiled python always means flight (`hurt`, 713: `coilSpot() != null`). `flee` sets it to CALM at once
unless it is in the middle of a strike (690-691). `setDoing(CALM)` from a coiled doing calls `uncoil()` (444-445), which puts the box at
the head's place and clears the coil (570-573). The flight's own rule, "out of a coil it unwinds first (its coil_out)"
(Mind 186-187), asks whether it is still coiled, and by then it never is: every caller of `flee` goes through 691 first,
and a strike is no coil, so that line can never run. On the screen the coil's drawing is let go when the box arrives
(588-599), the rail is laid straight (829-831) and has the whole body within 6 ticks (850). The plan says this very jump was
found and cured (`docs/plans/rock-python-game.md:77`: "jumped 17.3 px at the tail: it unwinds with `coil_out` first"). The cure
was undone by line 691 from the first commit on (4e78d72cc has both). The offline checker lists `coil_out` to
`slither_fast`, not the change the game really makes.
**Tried to refute:** looked for a caller that keeps the coil: the retreat (Mind 285-289) unwinds before it calls `flee`,
the swimming case (116) is never coiled, the strike case (319) is never coiled. Only the hit is left, and it always snaps.
**Fix:** in `flee`, leave a coiled doing alone (`if (!coiledDoing(doing()) && (doing() != STRIKE || !busy()))`); the flight's own
line then unwinds it. It changes play a little: the snake needs 2 seconds (5 from its deep sleep) before it leaves, so it can be hit
once or twice more.

(Reader's file 06 no. 1.)

### R20-16 (B, proven): the python threatens and flees from people far above or below it

**Status (2026-12-21): fixed (c70431aa1): height counts in how far off it feels somebody.**

**In play (2026-12-21):** B. stand on a roof, a cliff or in a tree up to about 14 blocks over a python, fly over it in creative, or mine under it: it rears up and hisses at you as if you stood beside it, and after 10 seconds it leaves its rest and flees. Right above or below its coil it retreats almost at once. Beside a base with a cellar or a mine it gets no rest and its evening hunt is broken off.

**Where:** `S/animal/RockPythonMind.java:100-106`, `:249-255`, `:296-303`, `:318-320`; `S/animal/RockPythonEntity.java:624-630`
**Proof:** the watch takes everything in a box 14 blocks each way, up and down too (more for a giant: 14 times its size, line 100).
How near something is, is then measured along the ground only (`distanceFrom` uses x and z, 628-629). Someone 12 blocks
below and 2 aside counts as 2 blocks away: noticed (102), a foe (111), inside the warning reach of 5 (254), so the warning
goal starts; the fortress or the hiss (299, 322), and flight after 200 ticks (300-302 and 286-287, or 318-319). A warning also ends a hunt,
and three in an evening end the evening (`RockPythonHunt.java:636-642`, `:191`).
**Tried to refute:** no height or line-of-sight test on the way; only the strike itself asks for height (649). The warthog's
watch measures the true distance (`WarthogGoals.java:112`), so the python is the odd one out.
**Fix:** in `look`, skip anything more than about 4 blocks (my pick) above or below it, or count height in `distanceFrom`. On
level ground nothing changes.

(Reader's file 06 no. 2.)

### R20-17 (B, likely): a second cause of BUGS 643: the python picks its ambush for where the warthogs stand at 16:00, but they only walk home at 17:30

**Your call (2026-12-21):** should the python choose its ambush later, at 17:30 as the family sets off home, or look at its plan again while it waits? My pick: look again while it waits, every half minute.

**In play (2026-12-21):** B. even where the ground is flat enough, the family often comes home another way and walks past out of reach.

**Where:** `S/animal/RockPythonHunt.java:188-199`, `:232-234`, `:249-259`, `:448`; `S/animal/WarthogEntity.java:626`, `:635`;
`S/animal/WarthogGoals.java` (`GrazeGoal`)
**Proof:** from 16:00 (10000) the python looks every 5 seconds and keeps the first plan that fits (188-199); it lies on the line from
the leader's place at that moment to the burrow (232-234, 255-259), 5 to 14 blocks out. The plan is never looked at again while it
waits. The family grazes on till 17:30 (11500), 75 seconds later, in legs of 3 to 6 blocks with 10 to 20 seconds between, in
random directions: by my estimate about 10 blocks from where it was. A young one is taken only within 3 blocks of its spot (448). From
15 blocks out, a shift of 10 sideways turns the way home by about 34 degrees: at a spot 5 blocks out that is 2.8 blocks
aside (just in reach), at 8 out 4.5, at 14 out 7.8 (missed).
**Not settled:** how often it matters. The python's soaks never got as far as one ambush, so this cause has never been measured.
**The first cause, for the record:** the open bug's short text is out of date. It says the young are always too big; that was
cured on 2026-12-10 (`docs/BUGS.md`, the entry's last note). What is left is that the meal needs a flat, open circle about
10 to 20 blocks wide near a burrow (`Duets.misfit`, 513-538) and the soak tried about 800 spots and found none. Reading the code confirms that: one
step of one block, or one bush with a solid shape, anywhere in the circle refuses it.
**Tried to refute:** the spots nearest the door are tried first (256), which helps, and the line is tried turned up to 24 degrees, but only to
find flat ground, not to follow the family.
**Fix:** cure the flat circle first (the user's call, already asked). With it: while it waits, look again shortly
before 17:30 and move if the family has gone round, or only take spots within about 6 blocks of the door, where all ways
home meet. It makes hunts more frequent, nothing else.

(Reader's file 06 no. 3.)

### R20-18 (B, proven): take away what a hanging comb hangs from and the whole colony is gone in silence: no angry bees, no swarm, no wax

**Status (2026-12-21): fixed (85ce19360): the colony flies off to a new home; test `aCombWhoseLogIsChoppedSendsItsColonyOff`.**

**In play (2026-12-21):** B. you chop the log or limb over a hanging hive (or a piston or a blast takes it, or its tree falls). The comb pops, its bees fly up and are gone, and the colony is dead. Hitting the comb itself brings out up to 120 angry bees, so chopping one block higher is the safe way to be rid of any hanging hive. When a tree falls, a hive in its trunk sends its bees off as a swarm to a new home; one hanging from its bough simply dies.

**Where:** `S/block/hive/HiveBlock.java:96-111`, `:123-129`, `:165-181`; `S/bee/HiveBook.java:120-124`; `S/bee/HiveDefence.java:374-405`; `S/worldgen/TreePlacer.java:1270-1273`; `S/tree/TreeFall.java:300-315`
**Proof:** 1. The wood goes; the game tells the block under it, and `updateShape` (`HiveBlock:106`) answers "air", as nothing holds the comb. 2. The game then destroys the comb with no player in it (`Block.updateOrDestroy`), so `onDestroyedByPlayer`, the only place that drops wax, is not run, and the block has no loot table. 3. `onRemove` calls `HiveBook.removed`, which only drops the page: no swarm, no anger. 4. `HiveDefence.onHit` and `onBreak` look only at the block hit or broken: a log is no hive, so nothing is provoked. 5. In a falling tree the wood is set to air with neighbours told, so the same happens; `housedIn` knows only hollows and tree holes, so `HiveSwarming.felled` is never asked for a hanging comb. It happens every time.
**Tried to refute:** the plan says "take the wood away and the comb falls (it breaks; no drops yet, stage 5 brings honey and wax)", so the comb going is meant; but stage 5 gave wax only to a comb broken by hand, and nothing in the plan says the colony should die unseen. The blast event does anger hives near it, but a blast that takes only the log leaves the angry swarm without a home. Smoke, tempers and `HiveBook.work` do not come into it: the page is already gone. Round 15 mentions this chop only as the way to its finding R15-4, not as a fault.
**Fix:** when the upper block goes because its support went, let the colony leave as a felled hollow's does (`HiveSwarming.go` with `Why.FELLED`), and drop the comb's wax; if the wood was chopped by a player, provoke the hive at that player first. It changes play: chopping above a hive is no longer free.

(Reader's file 07 no. 1.)

### R20-19 (B, proven): a spider killed at its burrow (or in its display) goes on for two seconds: the dead body turns, rises and rasps, and can still bite

**Status (2026-12-21): fixed (1a526b6ef): a dead one does nothing more.**

**In play (2026-12-21):** B. fight a spider at its hole, the usual way to kill one. After the killing blow its body, already playing its death clip, keeps swinging round to face you or slides up out of the hole onto the rim, and it goes on rasping. Standing right at the hole without creative mode, you can also be struck and poisoned by the dead spider. It then disappears.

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

(Reader's file 08 no. 1.)

### R20-20 (B, proven): after its burrow is broken, a spider still calls the hole its home: it stands in the pit all night, never eats what it catches, or is trapped in it for good

**Status (2026-12-21): fixed (1a526b6ef): its home moves beside the hole; checked in `aCarpetOverTheHoleNeverCostsTheSpiderItsBurrow`.**

**In play (2026-12-21):** B. break the top block of a spider's burrow. The spider comes out (as the new fix wants) and lives on without one. But at night it climbs down into the hole you left and stands there; it never crouches in ambush, and the first insect it catches it holds in its jaws without end, hunting no more, until something scares it. Break the block under it too, as anyone digging the burrow out does, and it walks into the two-deep pit that same night and cannot get out again.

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

(Reader's file 08 no. 2.)

### R20-21 (B, proven; how much it is hurt: likely): one block placed on, or dug out of, the ground just behind the hole and the spider can never go home again

**Status (2026-12-21): fixed (1a526b6ef): it stays down while its way out is blocked.**

**In play (2026-12-21):** B. put a block on the silk on the side away from the chamber (one of the eight squares round the hole; you cannot see which). At 19:00 the spider climbs out into the inside of that block and is hurt; afterwards it climbs on top of the block and stands there day and night. Dig that square out instead and it stands down in the dent. Its burrow is whole and empty beside it. What it catches out there it carries without end.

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

(Reader's file 08 no. 3.)

### R20-22 (B, proven): a moth caught over open water by rain, or by the morning, hangs in the air on one spot until the rain or the day is over

**Status (2026-12-21): fixed (126265189): it hops on toward land.**

**In play (2026-12-21):** B. by a broad river on a rainy night, moths that wander out over the water stop there one by one and hover on the spot for the whole rain. One that is out over open water at 4:30 in the morning, with no tree near, hovers there all day. The plan says it rests on the nearest perch in rain and goes to a roost at dawn.


**Where:** MOTH:512 (`outNow`), :740-748 (`next`), :867-895 (`goRoost`, `restNear`), :712-737 (`hold`, `holding`), :787-797 (`roam`).

**Proof:**
- How it gets there: `roam` picks a point 8 to 16 blocks off, any way, and counts water as ground (`HoverFlight.ground`, :202-209), so its hops may end over water. Rivers here are 20 to 66 blocks wide (`S/worldgen/RiverBends.java:13`).
- In rain at night: `outNow()` is false, so `next` calls `restNear` (743). That looks for bark within 12 blocks (881) and for ground or a plant's top within 6 (885); `levelPerch` skips a column topped by water (972). With neither, and not sitting, it calls `hold(30)` (894).
- 30 ticks later `holding` calls `next` again (734), with the same answer. Nothing in this circle moves it: `roam` is reached only when `outNow()` is true (757).
- At dawn it is the same circle through `goRoost` (745): a tree hole it can fly to, bark within 32, else `restNear`. It lasts until its dusk.
- In the mod's lands rain falls only over the rivers: `savanna_river` and `steppe_river` have `has_precipitation: true`, the six land biomes `false`, and `Level.isRainingAt` (Level.java:1087) asks the biome. So a moth over land flies on in the rain, and each hop that ends over the river's open middle holds it there: they collect.
- By day there is a cost too: every 30 ticks it may try up to 3 tree holes within 128 blocks (`goHole`, 1096-1111). One failed search was measured at 7 to 11 ms (R16-4). The R16-4 fix spread this only for moths that sit.

**Tried to refute:** `watch` acts only on a sitting moth (2074); a hit does move it (2162); hippo grass mats and lotus pads do count as perches, so it needs open water round it. Flights already under way are not cut by rain, so only the ends of hops matter. How many moths are caught in one rain I did not measure.

**Fix:** in `restNear`, when nothing is found and it is in the air, fly on a hop (`roam`) instead of `hold`, best toward the nearest column that is not water. It then comes to a bank after a few hops. Changes play only in this case.

(Reader's file 09 no. 1.)

### R20-23 (B, proven): the player who fells a big acacia is hit for 15 hearts at its foot when it lands, even on the side away from the fall

**Status (2026-12-21): fixed (82a73fbd8): one standing clear of the falling log is not hit; one under it is.**

**In play (2026-12-21):** B. The player chops through the foot of a grown acacia. It creaks 2 seconds and swings over for 3, away from him. The moment it lands he dies (15 hearts of damage without armour) if he still stands on one of the low root steps round the trunk or in the notch he chopped, though nothing fell on him. An animal resting on the root steps dies the same way.

**Where:** `S/tree/TreeFall.java:395`, `:510-523`, `:62`; `S/tree/acacia/AcaciaPlacer.java:216-223`, `:270-287`; `S/tree/acacia/AcaciaTree.java:990-1010`; `S/tree/Forest.java:1423`
**Proof:** As the fall ends, `land()` calls `crushUnder(level, foot, to, hit)` (395). That puts every block of the lying shape at foot height or above in a set (512-516) and does 30 damage to anything alive whose own block, or the block over it, is in the set (518-522). The lying shape is not only the log: it holds the stump, which never moved, and the root steps on the ground (`AcaciaPlacer` 216-223; `lie()` marks both FIXED, 277-279). The root steps lie 2 to 4.6 blocks out from the trunk's middle, in several directions (`AcaciaTree` 997-1006), which is where one stands to chop. They are 3 to 9 pixels high (`AcaciaRootBlock` 24), so who stands on one is in its block. The set is built from the shape, not from the world, so a stump block the player chopped away and now stands in counts too. The swing itself (`sweep`, 362-384) does not hit him; only this last check does. Every big acacia with roots (age 0.60 and up), every time somebody stands on those blocks. The tree that falls out of sight (`Forest` 1423) does the same to animals.
**Tried to refute:** `hit` only leaves out who was hit already. The damage type has no exception for the feller. The game test for this puts its chicken 5 blocks or more out on the log's line, so it cannot see it. The 5 seconds of creaking are a warning, but the player has seen it go the other way. "Crush all" (the comment on `smashes`) is about what lies under the falling tree. The stump and the roots do not fall.
**Fix:** In `crushUnder` leave out the blocks the standing tree already had (`from`), as `clearWhereItLies` does with `own` just above it (484-494). What the log lands on is crushed as before.

(Reader's file 11 no. 1.)

### R20-24 (B, proven): a grown acacia or baobab cut right through above its lowest layer never falls: the whole tree hangs in the air for good

**Status (2026-12-21): fixed (82a73fbd8): sawn through up to 7 blocks over its foot it falls; test `aTreeSawnThroughOverItsFootFalls`.**

**In play (2026-12-21):** B. The player saws the trunk of an umbrella thorn, camel thorn or baobab right through at the height of his eyes, one block above the ground, and leaves the lowest layer. Trunk and crown stay in the air, and stay there for days. The shepherd's tree, fig, corkwood, river trees, leadwood and mopane do fall when cut at any height, so it looks like a mistake.

**Where:** `S/tree/Forest.java:1617-1657`, `:698-709`, `:869`; `S/tree/acacia/AcaciaPlacer.java:218`; `S/worldgen/TreePlacer.java:1423-1427`
**Proof:** A broken block up to 7 over the foot has the tree looked at within a second (`brokenAt` 702-707). The look, `cutThrough`, for these three kinds counts only blocks of the shape with height 0 that "hold" (1634); the trunk's blocks hold only at height 0 (`AcaciaPlacer` 218). Its height rises only where soil lies on the foot, on a slope (1641). With layer 0 whole, `there * 2 < foot` is false (1656) whatever is missing above. Nothing else looks for it, and a chop stays open for ever as the tree grows (`TreePlacer` 1423-1427), so the gap never closes either.
**Tried to refute:** The owner's call of 2026-11-26 (R7-31) is "yes, a tree cut through falls"; the fix that landed says "cut through at the foot". `docs/plans/acacia-remake.md:97` uses the same words, but no plan says a trunk cut higher should hang. Not in `OPEN-BUGS.md`. A player who chops both the bottom layer and the one above does get the fall, so not everybody meets it.
**Fix:** For these kinds also count the trunk layer by layer over the lowest few (the reach of a chop, up to `1 + BURIED`): fewer than half of a layer's trunk blocks left means cut through. The leaving-out of soil stays as it is. It changes play in the way the call of R7-31 already asked for.

(Reader's file 11 no. 2.)

### R20-25 (B, proven): a felled acacia gives bleached logs, and nothing can be crafted from them: no planks, no sticks, no doors

**Status (2026-12-21): fixed (82a73fbd8): they make acacia planks.**

**In play (2026-12-21):** B. The player chops through a camel thorn or umbrella thorn to get wood. The few trunk blocks he chops out of the foot give camel thorn or umbrella thorn logs. Then the tree falls, and the whole log, all the rest of its wood, gives "Bleached Log" and "Peeling Bleached Log". Put in a crafting table they make nothing. They burn in a furnace and make charcoal, no more. The same for every dead acacia of new land.

**Where:** `savanna/src/main/resources/data/antcolonies/recipe/` (57 recipes, none names a bleached log), `data/antcolonies/tags/item/camel_thorn_logs.json`, `umbrella_thorn_logs.json`; `loot_table/blocks/camel_thorn_dead_trunk.json`, `umbrella_thorn_dead_trunk.json`; `S/tree/Forest.java:1073-1099`; `S/block/AcaciaLimbBlock.java:113-118`
**Proof:** A cut living acacia is put into its dead, shed shape before it falls (`fellNow` 1075, 1093-1095), so its log is made of the dead trunk block. The loot tables that landed today for R18-1 give a bleached (or peeling) log for that block, and the limb blocks do the same (`AcaciaLimbBlock` 116). The planks recipes of the two acacias take only the item tags above: living log, wood and the two rot-marked woods. A search of all recipes and item tags finds the bleached logs only in `minecraft:logs_that_burn`. Every newer tree's planks recipe does take its dead wood (shepherd's tree, corkwood, rock fig, river trees, mopane), so the acacias are the ones left out.
**Tried to refute:** "Dead trunk gives a bleached log" is what the fix of R18-1 meant, and I do not call that wrong; only that the log is good for nothing. When the planks were made (2026-11-11) a cut tree did not fall and die yet, so the gap did not show. No plan or bug list says the bleached logs should make no planks. A patient player can take living logs from the boughs before he cuts the foot.
**Fix:** One recipe: bleached log, peeling bleached log and bleached wood into 4 planks. Which planks is a pick (Minecraft's acacia planks, as the umbrella thorn gives, is the simplest). It changes play: felling an acacia gives usable wood.

(Reader's file 11 no. 6.)

### R20-26 (B, proven): dead trees turn green again after `/time set day`, and die all over again weeks later

**Status (2026-12-21): fixed (65d55963e): dead trees keep their days dead, with R20-3's count.**

**In play (2026-12-21):** B. a bare dead thorn, one covered in mud, or a baobab fallen into a heap stands there as a full green tree after `/time set day`. A bare one can do it before the player's eyes; the others when nobody looks. It is still "dead" in the book, so it does not grow, and when the old day number comes round again it loses its leaves a second time.


**Where:** `S/tree/Forest.java:685`, `:797-818`, `:965-971`, `:1001-1002`, `:1027`; `S/tree/TreeLife.java:251-261`.

**Proof:**
- A dead tree keeps the day it died (`died`, saved). Its look is worked out from "now less `died`". It died on day 25, now it is day 0: minus 25 days.
- For fewer days than the first dead stage the answer is the living look (`deadStage` starts with LIVING and stops at once). That differs from the look it has, so 685 does start the work here.
- One stage back (bare to green) is not a "jump" (1001), so it is done in sight; two or more wait until it is out of sight. Then `place` puts the green shape there: `TreePlacer.growing`
  (1385 on) sets every block of the new shape where the place is open air, leaves too.
- New land does it as well: its dead trees are given a death day up to weeks before today (901-905), about 28 in 100 of the big groves' trees are dead (`GiantTreeStructure.java:64, 142`). Even going back one
  day moves some of them a stage back.

**Tried to refute:** a fallen log stays down (`fell`, 808-810, and `settled()`), and a dead leadwood, mopane, shepherd's tree, corkwood or rock fig stays as it is (`stays()`). Nothing else stops a stage from going back: line 965 takes the later of day and hour, both after
the clock was set. Finding 1's mending moves `lastDay` only, not `died`.

**Fix:** as in 1 (move `died` along with the clock). Smallest guard besides: a dead tree's stage may never go back.

(Reader's file 12 no. 2.)

### R20-27 (B, proven): with the same `/time set` typed again and again, animals never again do what they do once a day

**Status (2026-12-21): fixed (65d55963e): a clock set back is a new day to every animal, with R20-3's count.**

**In play (2026-12-21):** B. the owner types `/time set day` each evening, or `/time set 9000` three times to watch the eagle. The first time the eagle hunts, the python lies in wait, the lions hunt at dusk, the warthogs wallow. After that, none of them ever does it again, also after quitting and coming back, until the day number is another one.


**Where** (the question; all but the gemsbok's are saved with the animal):
- Martial eagle: hunts for itself `S/animal/EagleMind.java:1237` (set 1508, 2049); hares for its chick `:1922-1925`, `:1945-1949` (two, then none).
- Rock python: its hunt `S/animal/RockPythonHunt.java:160` (set 324, 434, 521, 537).
- Lions: their hunt `S/animal/LionHunt.java:736-737` (one try a dusk and one a dawn); their evening walk to drink `S/animal/LionGoals.java:309-321`.
- Warthog: the boar's visit, so no more young `S/animal/WarthogBirths.java:292, 333`; wallow `WarthogGoals.java:747`; drink `:844`.
- Impala: a ram once seen off stays away `S/animal/ImpalaRams.java:249, 387, 698-704`; sparring `:798`; drink `ImpalaGoals.java:763-834`.
- Drinking of the honey badger `HoneyBadgerGoals.java:559`, tortoise `LeopardTortoiseGoals.java:237`, cheetah `CheetahGoals.java:280`, hyena `SpottedHyenaGoals.java:546`, gemsbok `GemsbokGoals.java:335-399`.

**Proof:** each keeps the number of the day it last did it, and does it only if that number is not today's. `/time set` gives day 0 each time: "done on day 0" and "today is day 0" are the same, whether an hour or a month has gone by.
The python: hunts on day 0, `huntedDay = 0` (537), saved (588); next evening set back to morning, `huntedDay != day()` is false (160) until the number changes. The same shape was found in the spider (R16-3, a B) and mended there only.

**Tried to refute:** one single `/time set` from an old world does no harm: the numbers differ and each goes on once more (that is what R13-4's fix made sure of). Sleeping and `/time add` always change the number. Nobody starves of it.
The births that wait for midday, and all hunger that counts ticks (cheetah, hyena, vulture, crocodile), are not touched. The water bug's and the hawk moth's same fault is known (R16-13) and not counted here.

**Fix:** the shared clock above, asked by each animal's `day()`. Without it: the spider's way (`SpiderDen.watchClock`, 260) lifted into one shared helper that forgets the day numbers when the clock goes back. Play changes only after `/time set`.

(Reader's file 12 no. 3, also 01 no. 3.)

### R20-28 (B, proven): an animal of ours tied to a fence with a lead vanishes when the player walks about 130 blocks away

**Status (2026-12-21): fixed (65d55963e): an animal of ours on a lead is kept from then on, as with a name tag.**

**In play (2026-12-21):** B. the player puts a lead on a gemsbok, tortoise, otter, cheetah, hare, vulture, crocodile and so on, ties it to a fence at home and goes off. Beyond 128 blocks it is gone at once; between 96 and 128 blocks (64 for the insects) it goes within a minute or so. Only the knot is left on the fence. A cow or a horse stays. (A name tag does keep it.)


**Where:** `S/animal/GemsbokEntity.java:910`, `CheetahEntity.java:490`, `ScrubHareEntity.java:587`, `VultureEntity.java:431`,
`LeopardTortoiseEntity.java:512`, `HoneyBadgerEntity.java:525`, `SpottedHyenaEntity.java:651`, `RockPythonEntity.java:1031`,
`BullfrogEntity.java:614`, the crab 366, the snail 217, the monitor 1021, the otter 1096, the crocodile 1206, and the insects `PreyInsect.java:533`.

**Proof:**
- `Entity.interact` (2026) puts the lead on and does nothing else; it does not mark the animal as one to keep.
- `Mob.checkDespawn` (749-764): an animal not marked, and not riding, is removed past its group's distance if `removeWhenFarAway` says yes.
- Ours says yes past `KEEP_NEAR` (96) for anything without a name. None of them asks `isLeashed()` (the only use of it in the animals
  is what a crocodile hunts, `CrocodileEntity.java:2685`). Minecraft's own farm animals always say no there (`Animal.removeWhenFarAway`).
- It happens every time, as soon as the player is that far with the land still loaded.

**When it does not happen:** the land has to be loaded still at 128 blocks, so with a view distance under about 9 chunks it is saved with its land instead; and in another dimension nothing is
removed. With 12 chunks it goes every time the player walks past.

**Tried to refute:** the check runs for every entity the server ticks, before the "is this land ticking" question (`ServerLevel.java:409-411`),
so a small simulation distance does not save it; `requiresCustomPersistence` is only "is a passenger" (`Mob.java:736`); water animals
cannot be led at all (`WaterAnimal.java:61`), so fish and the shark are not touched. The plans say wild ones go when far; none speaks of a led one.

**Fix:** one shared rule where the animal is put on a lead by a player: mark it to be kept (`setPersistenceRequired()`), as a name tag does. Then it also
stays when the lead is taken off inside a pen. Changes play only as the player expects.

(Reader's file 13 no. 1.)

### R20-29 (B, proven): a piglet or a fawn that cannot get to its mother stands at the obstacle for good and searches ten times a second

**Status (2026-12-21): fixed (9deb83348): a young one cut off has its own day for a minute, then tries again (the fawn in 2aaa5784a with test `aFencedOffFawnGrazesOnItsOwn`, the otter pup in 14224ef38).**

**In play (2026-12-21):** B. put a fence between a sow and her piglets (or an impala ewe and her fawn), or let one drop into a hole two deep, or put the mother in a boat. The young one walks to the nearest point and stands there, day and night; it never grazes or lies down while she is in reach of its search (48 blocks piglet, 64 fawn). Each such young one asks for a full route search every second tick, and a sow's whole litter does it together.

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

(Reader's file 14 no. 1.)

### R20-30 (B, proven): a gemsbok cut off from its herd never grazes, drinks or lies down again

**Status (2026-12-21): fixed (2aaa5784a): it has its own day for a minute, then tries again.**

**In play (2026-12-21):** B. lead one gemsbok into a pen, or fence off a piece of the plain: the one whose herd stands more than 10 blocks beyond the fence (a calf 5) stands at the fence for as long as they are within 32 blocks. No tick cost worth naming (one search a second).

**Where:** `S/animal/GemsbokGoals.java:136-169`.
**Proof:** `canUse` asks only the distance to `anchor()`; `tick` sends it every 10 goal ticks; `canContinueToUse` ends only within 5 blocks, past 64, or
with the other one dead. The goal weighs more than the day goal that grazes, drinks and lies, both hold the legs, so the day goal never gets a turn.
**Tried to refute:** the anchor is its nearest leader by distance alone and is not asked whether it can be reached; `isResting()` spares only one
already lying.
**Fix:** as finding 1. (Same goal, rare: a cow more than 64 blocks from her hidden calf starts and drops this goal every other tick, because `canUse` has no
far limit and `canContinueToUse` has one; give `canUse` the same 64.)

(Reader's file 14 no. 3.)

### R20-31 (B, proven): a boar whose sow is behind a fence spends every afternoon at that fence, searching ten times a second

**Status (2026-12-21): fixed (9deb83348): he gives up till tomorrow.**

**In play (2026-12-21):** B. a player who pens one sow sees the wild boar stand at the fence from about 14:00 until dusk, every day, neither grazing nor drinking.

**Where:** `S/animal/WarthogBirths.java:365-382`.
**Proof:** within 10 blocks: `if (tickCount >= until || isDone()) moveTo(sow)`; farther: `if (isDone() || ...)` a new random place toward her. At the fence both
are true at every goal turn: a search (512 squares) every second tick. There is no count of tries; the visit ends only when she is dead, not ready, or
his day is over (`stop`, 386-390), and he tries again the next day.
**Tried to refute:** the sow is picked by readiness and distance, not by a route; "one visit a day" limits the number of visits, not their length.
**Fix:** the same `Nearing` helper: no nearer for 15 s, given up till tomorrow (the log line for it is already written).

(Reader's file 14 no. 4.)

### R20-32 (B, proven that it searches at every turn; what that costs was not measured): "plan again when the route is done" is in over thirty places, and one shared fix covers them all

**Status (2026-12-21): fixed (65d55963e): the shared walking legs and the fish's remember for half a second a search that led nowhere. The cost was not measured.**

**In play (2026-12-21):** B. nothing to see by itself: a slower game for as long as an animal stands at a fence. Worst when several do at once: a cheetah after your penned impala (1024 squares, 20 times a second, for up to a minute and a half), a clan of hyenas at a carcass behind a wall (896 each, 45 s), a sow's litter (finding 1).

**Where:** the line `isDone() || every so many ticks` followed by `moveTo`, in goals that run every tick: `S/animal/CheetahHunt.java:363`, `CheetahGoals.java:73, 170`; `SpottedHyenaGoals.java:125, 172, 227, 402, 439`; `VultureGoals.java:143`; `GemsbokGoals.java:74`; `BullfrogGoals.java:840`,
`BullfrogEntity.java:701`; `CrabPickGoal.java:148`; `CrocFlySnapGoal.java:140`; `CrocodileBreeding.java:433, 476, 513, 680`, `CrocodileEntity.java:2112, 2166, 2189, 2313` (these are R9-8); the fish: `BarbFeedGoal.java:171`, `DungPickGoal.java:145`, `DistichodusGrazeGoal.java:147`, `GrazeAlgaeGoal.java:110`,
`TadpoleGrazeGoal.java:124`, `HideInCoverGoal.java:124`, `TilapiaNestGoal.java:121, 169`, `CatfishEntity.java:225`, `CatfishScatterEggsGoal.java:105`. At every second tick: `ImpalaGoals.java:447`, `WarthogGoals.java:269, 672`, `WarthogBirths.java:369, 375`, `F/animal/GuardPlaceGoal.java:62`.
**Proof:** the vanilla facts at the top: at the nearest square `isDone()` is true at every turn, and the search is made before the answer is known. `PathNavigation.createPath:162` gives an old route back only while it is not done.
**Tried to refute:** most of these end by themselves (their time limits are right, see Sound), so this is cost, not a hang; when the way is open none of it happens. The repo's own measure of a failed search is 13 to 57 ms, but that is the termites' search on more squares; for an animal on open ground it should be less. To measure
before fixing: one cheetah, three penned impalas, F3's tick time.
**Fix (one place, all of them):** in the shared walking legs (`F/animal/TrueFloors.java`, `Ground` and `Amphibious`, `createPath`): remember the last search that fell short (from which square, to which square, when). Asked again from the same square for a target within a block of it inside half a second: answer "none" without
searching. The fish use Minecraft's own water legs and need the same few lines there. It is the cure R2-1 chose for the termites' legs, and it makes R9-8 cheap too. Play does not change: such an animal stands still either way.

(Reader's file 14 no. 13.)

## Grade C

### R20-33 (C, likely): lions called to a kill they cannot walk to keep trying for up to a day

**Status (2026-12-21): fixed (c261704dc): it gives that feast up after a minute.**

**In play (2026-12-21):** C. the lionesses kill across a pan's arm, a ravine or your fence from the den. The male and the cubs set off, stop at the nearest point on their side and stand there, facing the kill, through the night and the next day: no patrol, no drink, no resting, until the meat is gone.

**Where:** `S/animal/LionHunt.java:852-866, 1332-1333, 1369-1376, 1429-1436`
**Proof:** the feast holds a lion that is not full as long as there is meat (`feastGoesOn`). It is given a feeding spot, and with it a deadline
(`arriveBy`), only once it is `at` the carcass. Before that it calls `walkTo(carcass)` with no deadline and no count of tries, every 10 ticks;
Minecraft's route to a place out of reach ends at the nearest point it can get to, and there a new one is made each half second.
**Tried to refute:** a mate that eats all the meat ends it, and so does the carcass rotting (a day). A long way round is found in steps of 32 blocks if
the ground leads there. Unsettled: how often a kill really lies out of reach of the den (lions do swim, so mostly fences, walls and ravines).
**Fix:** give the walk to the carcass a deadline too (say a minute without getting nearer); past it the lion drops this feast and goes on with its night.

(Reader's file 01 no. 4.)

### R20-34 (C, proven): a calf goes straight at its mother and never round anything

**Status (2026-12-21): fixed (f24ca8e50): a big animal in deep water swims for a bank level with the water.**

**In play (2026-12-21):** C. put a fence or a wall between a calf and its mother, or let her stand behind a 2-high ledge or a wide trunk: the calf walks on the spot with its face against it for as long as she stays there, even with an open way round. If she is penned and it is not, that is until it grows up.

**Where:** `BuffaloGoals.java:880-888`.
**Proof:**
1. Its spot is at her side. More than 10 blocks from it, it takes a route (880-884).
2. Within 10 blocks any route is dropped (886) and it is steered in a straight line (887), every tick.
3. Nothing there notices that it is not getting nearer, and there is no time limit. A route round a wall that comes within 10 blocks of her is dropped too, and it goes back to the wall.

Needs something in the way within 10 blocks, so in open country it is seldom seen; at a fence it is every time.
**Tried to refute:** a 1-block step is jumped, and at a slant it slides along the wall and may get free. It frees itself when she walks on. The rescue at `BuffaloEntity.java:969` only works for a calf stuck inside blocks, not against them.
**Fix:** take the route whenever it has bumped into something for a moment (as `Trip` does), and go straight only for the last 3 blocks or so. Does not change how it plays.

(Reader's file 02 no. 2, also 14 no. 8.)

### R20-35 (C, proven): a herd that loses its bull never has calves again

**Status (2026-12-21): half fixed (f24ca8e50): a cow calves by a bull of another herd within 128 blocks. Left: with none that near the herd still dwindles.**

**In play (2026-12-21):** C. the bull is killed, by you or by lions. The cows live on but no calf is ever born, and the herd only gets smaller. New buffalo come only with new land.

**Where:** `BuffaloEntity.java:1035-1044` (breeding), `BuffaloGoals.java:1128-1131` (who charges).
**Proof:**
1. A cow breeds only with a grown bull of her own herd within 16 blocks (1038-1044).
2. A herd is laid with one bull, and no other bull ever joins: a herd is the buffalo with the same home, and homes never change.
3. The bull answers the call whenever any mate is hurt (1128-1131), while the cows bunch, so he is the one most often in a fight.
4. Buffalo are never spawned again in land already made.

Only a male calf already born, or one a cow is already carrying, can take his place.
**Tried to refute:** the plan does not say that a herd without a bull should die out. The same kind of fault was taken as real for another animal (R14-13, C).
**Fix:** let a cow with no bull in her herd breed with a grown bull of any herd within reach, or let the oldest bull of a neighbouring herd move in. This changes play a little: herds last.

(Reader's file 02 no. 3.)

### R20-36 (C, likely): a buffalo or lion in deep water can stay there, bobbing at a bank one block too high

**Status (2026-12-21): fixed (f24ca8e50): the calf goes round.**

**In play (2026-12-21):** C. it falls into a dug pool, or a river bend with a raised bank. It swims to the nearest bank, pushes against it and bobs there, though there is a low bank a few blocks along.

**Where:** `savanna/src/main/java/com/antcolonies/savanna/animal/SwimOutGoal.java:85-88`, `:93-117`.
**Proof:**
1. It picks the nearest dry ground, up to 3 blocks over its feet (106), and looks again each second from where it is (71-74), so against the bank it picks the same one.
2. Against the bank it is pushed up at 0.3 blocks a tick (85-88). The push stops counting once it is out of the water.
3. By my sums its feet get about 0.2 to 0.4 blocks short of the top of a bank one block higher than level with the water, and the game's own step up works only from the ground.

Not settled: the sums in step 3 were not tried in the game. Rare: the mod's pans, and most of its river banks, are cut level with the water, and there it gets out.
**Tried to refute:** `RiverBankFeature` leaves a high bank alone, so such banks do exist. If the low bank is the nearest one, it gets out.
**Fix:** prefer a bank level with the water, and take a higher one only if there is none in reach; or pass over a bank it has pushed against for 5 seconds. Does not change how it plays.

(Reader's file 02 no. 4.)

### R20-37 (C, proven; how often was not measured): a newborn can be born inside the ground or a tree trunk

**Status (2026-12-21): fixed (f24ca8e50): young are born on a side with room (the impala and gemsbok in 2aaa5784a).**

**In play (2026-12-21):** C. on a slope or beside a trunk (they rest under trees at midday, when births come) the fawn appears inside the block at its mother's left. It is hurt at once, and the whole herd bolts with nothing there. The fawn's hidden first day is over before it began. A gemsbok calf beside a one-block step is not hurt, but lies sunk in the ground for its first 2.5 minutes; beside a trunk or a two-block step it can suffocate.

**Where:** `S/animal/ImpalaEntity.java:1073` (the place), `:896` (the hurt); `S/animal/GemsbokEntity.java:787`. The buffalo's `giveBirth` (`S/animal/BuffaloEntity.java:1061`) is written the same way.
**Proof:**
- The young is put 0.9 (gemsbok 1.2) blocks to the side at the mother's own height. Nothing looks at what is there.
- A newborn fawn's eyes are about 0.86 up, so inside a block one step up. MC `LivingEntity.java:414` hurts it for 1 (`isInWall`). `ImpalaEntity.hurt` then calls `endHiding()` and `flee(null, its own place)`, which takes every mate within 24 blocks along.
- The calf's eyes are about 1.15 up, over a one-block step, so it takes no hurt, and nothing lifts it out.
**Tried to refute:** Minecraft lets a mob walk out of a block it is inside, and the mother's own cell is free, so a fawn mostly gets out with 1 or 2 hurt (of about 7).
**Fix:** use the side spot only if the young's box is free there; else the other side, else the mother's own place (as the warthog does). No change in play.

(Reader's file 04 no. 3.)

### R20-38 (C, proven): two bachelor herds in reach keep a lone grown ram walking to and fro between them

**Status (2026-12-21): fixed (2aaa5784a): a ram on his way to a new home keeps to it.**

**In play (2026-12-21):** C. a grown son driven out by his father never joins anybody: he turns round every 10 seconds.

**Where:** `S/animal/ImpalaEntity.java:1102-1129` (`alone` at `:1105`)
**Proof:** `alone` is "grown and no mates within 64". He takes the nearest rams-only home other than his own. On the way his new mates are still over 64 off, so 200 ticks later he is `alone` again, and his new home is the one left out: he takes the second one, then the first again. At a trot (2.5 blocks a second) he covers at most 25 blocks between turns. Another lone son's home counts as a bachelor home too, so two are not rare.
**Tried to refute:** with only one such home in reach nothing else is found and he arrives. He also arrives if he comes within 64 of mates while their home is the one he has. R14-9 (open) is the same root, but its written fix only covers a ram sent by `callRam`.
**Fix:** widen R14-9's fix: any ram who has just taken a new home is not `alone` until he has been within 48 blocks of it.

(Reader's file 04 no. 4.)

### R20-39 (C, proven): when the lead ewe's own fawn lies hidden far from home, she pulls the herd back and forth

**Status (2026-12-21): fixed (2aaa5784a): she stays near her hidden fawn.**

**In play (2026-12-21):** C. for the fawn's first day (about 7 minutes of daylight) the herd walks toward home, back to the fawn, toward home again, and hardly grazes.

**Where:** `S/animal/ImpalaGoals.java:1265`, `:1313-1321`; `S/animal/ImpalaRams.java:732-753`
**Proof:** over 16 blocks from the fawn she goes back toward it; within 16 she falls through to the next rule, "over 48 from home: up to 16 blocks toward home". Over 48 from home `travelling` also forbids everybody to graze. It needs a birth more than 48 blocks from home, which can happen: water is looked for up to 64 blocks off and the midday shade up to 32 more.
**Tried to refute:** up to about 75 blocks from home part of the walk lies inside the 48, and there they do graze. It does not happen when another ewe is the mother.
**Fix:** while the leader has a hidden fawn, `headFor` gives no home and `nextPatch` skips the walk home.

(Reader's file 04 no. 5.)

### R20-40 (C, proven): a herd ram never gives up on a ewe he cannot reach

**Status (2026-12-21): fixed (2aaa5784a): the ram rests between herdings.**

**In play (2026-12-21):** C. a ewe in a pit or behind a fence, over 12 blocks from the lead ewe: the ram trots at the obstacle most of the morning and afternoon, every day, instead of grazing.

**Where:** `S/animal/ImpalaRams.java:193`, `:209`, `:301`
**Proof:** the 30-second rest between herdings counts from `herdedAt`, which is set only when he has got round behind her. If he never does, the goal runs out (`left`, 400) and may start again within 10 ticks.
**Tried to refute:** a ewe who can walk goes back to her spot by herself. He stops at night, while she lies down, and from 10:30 to 11:30.
**Fix:** set `herdedAt` when the goal stops as well.

(Reader's file 04 no. 6, also 14 no. 5.)

### R20-41 (C, proven): a newborn that cannot reach its hiding place never lies down

**Status (2026-12-21): fixed (2aaa5784a): it hides where it is.**

**In play (2026-12-21):** C. a fawn whose nearest tall grass is behind a fence stands and walks at it all day instead of lying hidden.

**Where:** `S/animal/ImpalaGoals.java:568-576`
**Proof:** when `leg.gaveUp()`, the code goes on to `leg.reset()` and `want(REST)`. On the next tick it is still over 0.6 from its bed and no longer "given up", so `onFeet()` turns the lying down back (`ClipMap.way`), and six more routes follow. The night's goal has the same shape without the reset and is right.
**Tried to refute:** the place is within 6 blocks and one step up or down, so in open land it is nearly always reached; this needs a fence, a wall or a ditch.
**Fix:** when it has given up, make the place where it stands its hiding place.

(Reader's file 04 no. 7.)

### R20-42 (C, proven): an impala killed by one blow while it grazes drops through its lying pose

**Status (2026-12-21): fixed (2aaa5784a): it falls from its feet, and a dead one does nothing more.**

**In play (2026-12-21):** C. kill a grazing impala outright: in a quarter of a second it is on its belly, then rolls over, instead of falling from its feet. If you are within 8 blocks it may then switch to the standing death half way.

**Where:** `S/animal/ImpalaEntity.java:669`, `:1188`, `:1554`
**Proof:** `down()` is true for grazing as well as lying, and `animate` picks `death_down` by it. That clip starts with the body 10.4 px down (as `rest`); grazing it is 1.35 px down. The buffalo asks for lying only (`BuffaloEntity.java:509`). Then `tick()` goes on thinking while it dies: `look` finds the player, `flee` sets a grazing one to CALM, and the clip changes to `death`.
**Tried to refute:** a first hit that does not kill sends it running, and then the death is right; so only one-blow kills (a ewe has 12 health, a ram 14).
**Fix:** pick `death_down` only when lying, and leave `tick()` after the duet part when it is not alive.

(Reader's file 04 no. 8.)

### R20-43 (C, proven): warthogs that become grown while they sleep in the burrow walk out through the earth and over its roof

**Status (2026-12-21): fixed (9deb83348): those grown overnight come out by the tunnel.**

**In play (2026-12-21):** C. on the morning after a litter has grown up in the night, the young ones pop up on the grass over the burrow, walk a step or two there, drop back into the tunnel, and come out of the hole in one clump with their mother. The same happens that night if something comes to the mouth.

**Where:** `S/animal/WarthogDen.java:364-367`, `:382-387`, `:261-264`, `:205-206`, `:660`; `S/animal/WarthogBurrow.java:232-244`
**Proof:**
- Inside, the den asks only `w.grownUp()`, not who leads (364, 382). A young one grown since it lay down gets the leader's line `leadOut` (or `nightWatch`), made to start from the doorway: straight to (0.5, 6.0).
- From a piglet's bed that straight line leaves the chamber through its wall. For any point off the tunnel and before z 9 `floor` gives 0, the grass's height (243), and `place` puts it there (660), 4 blocks up.
- From the bed at (2.4, 9.7) that is 2.3 blocks, about 28 ticks at 1.6 blocks a second; from (2.45, 11.1) 23 ticks; from (1.5, 10.35) 11.
- Back down from a night watch, `bed(w)` is the sow's for every grown one (205), so they lie down inside each other.
- How often: once a litter, when its birthday falls between 17:30 and 7:00 (a little over half of them). A litter is one age, so all of it at once.
**Tried to refute:** `AnimalLife.tickEvery` counts age for every animal, asleep in the burrow too. Nothing moves a grown one out before morning.
**Fix:** in `tick`, take the leader's branch only for `leader(w) == w`; any other one inside takes `followOut`, and never the night watch.

(Reader's file 05 no. 5.)

### R20-44 (C, proven): with five or more young in a family, two of them share one bed and come out of the hole as one

**Status (2026-12-21): fixed (9deb83348): eight sleeping places, and they come out one by one.**

**In play (2026-12-21):** C. in the days when a first litter is half grown and a second one is born, two young warthogs come up the tunnel exactly inside each other and part only on the grass.

**Where:** `S/animal/WarthogDen.java:193-201`, `:317-332`, `:374-376`
**Proof:**
- `rank` is the place among ALL the family's young, modulo 4. The bed, the way out, the place in the queue and the wait (`r * OUT_APART`) all hang on it.
- Two whose places differ by 4 lie at one spot. Both see their mother set off in the same tick (374) and get the same line, so they are at the same point every tick to its end, with no pushing on the way (`isPushable`, `WarthogEntity.java:941-943`).
- A laid family of 2 to 4 piglets bred in its first days has 4 to 7 young from about day 4 to day 7.
**Tried to refute:** going in they start a second apart, so only the bed is shared then. The first read checked the modulo for array bounds only.
**Fix:** wait by the true place, not modulo 4 (`fullRank * OUT_APART`); and give a fifth to seventh young beds of their own, or a small shift.

(Reader's file 05 no. 6.)

### R20-45 (C, proven): a sow who loses the burrow's doorway while she carries never drops her litter, and can never be bred again

**Status (2026-12-21): fixed (9deb83348): a sow sleeping outside gives birth.**

**In play (2026-12-21):** C. nothing to see but a family that stays small: a sow the boar did visit never has piglets.

**Where:** `S/animal/WarthogBirths.java:124`, `:133-140`, `:90`, `:109`; `S/animal/WarthogDen.java:188-190`
**Proof:**
- With a whole burrow her birth needs `den() == INSIDE` (136). Only the leader goes in.
- If another grown one with a lower id comes to lead before her time (finding 2, or two sisters whose mother is dead), she sleeps out at the top. There `sleepsOut` stays false when she got home in 3 routes or fewer (`WarthogGoals.java:521-525`), so 135 still asks for the chamber.
- `carrying` stays 0 for good. `ready` needs it below 0 (90), so she is never bred again, even if she leads later without lying in; and she counts as two more against the family's room (109).
**Tried to refute:** if she comes to lead again, she goes in and gives birth. If she needed more than 3 routes home that night, she gives birth where she lies. Neither can be counted on.
**Fix:** in `lyingIn`, ask for the chamber only of one who sleeps in it (`WarthogDen.sleepsIn(w)`); any other gives birth lying at home, as a sow without a burrow does.

(Reader's file 05 no. 7.)

### R20-46 (C, proven): two boars of one home end up in one bed after a visit

**Status (2026-12-21): fixed (9deb83348): the one inside keeps the doorway.**

**In play (2026-12-21):** C. a boar who comes home late from a sow backs down into the burrow where his mate already lies, and in the morning the two come out as one.

**Where:** `S/animal/WarthogDen.java:172-190`, `:393-412`, `:256`; `S/animal/WarthogEntity.java:141`, `:393-399`
**Proof:**
- `leader` looks only among the family within 48 blocks. While one boar is off on a visit (up to 160 blocks), the other is the leader at home and goes in at 17:30.
- The late one comes within 48 blocks. If his id is the lower, he is the leader now, so `sleepsIn` is true. Nothing asks whether the doorway is taken. He waits at the top, finds no piglets, and backs in to the same `SOW_BED`.
- At 7:00 both are `grownUp` inside and start the same `leadOut` from the same spot in the same tick.
- Needs a home of two or three boars (a son has joined) and the one with the lower id out late.
**Tried to refute:** if the late one's id is the higher he sleeps out, as meant.
**Fix:** a grown one already inside stays the leader: in `leader`, prefer one whose `den() != OUT`.

(Reader's file 05 no. 8.)

### R20-47 (C, proven by the numbers, how often not settled): a tortoise afloat hardly moves

**Status (2026-12-21): fixed (9deb83348): it paddles.**

**In play (2026-12-21):** C. a leopard tortoise that has walked or been pushed into water over its depth floats there almost on the spot, a block in about half a minute, and may spend its night there.

**Where:** `S/animal/LeopardTortoiseEntity.java:104`, `:348-359`, `:504-508`; `S/animal/SlowWalk.java:19-26`
**Proof:**
- Its plod sets a forward push of about 0.074. In water Minecraft takes 0.02 of that (`LivingEntity.travel` 2232, 2248): 0.0014 blocks a tick.
- What is left of it next tick is under 0.003 and is dropped (`aiStep` 2747-2757), so it never adds up: 0.0014 a tick is 0.03 blocks a second.
- `SlowWalk.keep` puts dropped speed back only `onGround()` (21), so not afloat.
- It does go in: it swims (`FloatGoal`), water is only a dearer square to its routes, and `nextPlant` picks grass up to 6 columns off, across a stream too. At dusk or midday, 3 routes that got nowhere make it rest where it is, in the water (204-205).
**Tried to refute:** running water carries it along, and wading with its feet on the ground it does get on. The faster animals are over the limit.
**Fix:** a swimming pace of its own (in water the push its `WALK_PACE` needs there), or keep the carried speed in water too. It then gets out at a slow paddle.

(Reader's file 05 no. 9.)

### R20-48 (C, proven): a warthog on a lead is dragged through the earth while it sleeps in its burrow

**Status (2026-12-21): half fixed (9deb83348): it is put back on its bed each tick. Left: the lead still pulls, so it may twitch.**

**In play (2026-12-21):** C. tie a warthog to a fence post 7 to 10 blocks from its chamber, or stand at the mouth holding its lead at dusk: once it lies down inside it is pulled up through the ground and hangs there lying, asleep, till morning.

**Where:** `S/animal/WarthogDen.java:357-362`; `S/animal/WarthogEntity.java:315-319`
**Proof:**
- `runHome` and `NightGoal` never ask about a lead. A warthog can be leashed (`Mob.canBeLeashed`: all but monsters).
- Between 6 and 10 blocks the lead adds speed every tick (`Leashable` 141-143, 166-173), in the base tick, before travel. Inside it has `noPhysics` and no gravity, so travel carries it through the blocks.
- `den.tick` sets the speed to nothing only afterwards (362), and inside never puts it back on its bed (`place` runs on lines only).
**Tried to refute:** on a line `place` holds it. Past 10 blocks the lead breaks. Between, nothing stops it till it is within 6 blocks of the holder.
**Fix:** inside, set it at its bed's point each tick when it is off it (this also undoes finding 1's shifting); or drop the lead when it starts a line in.

(Reader's file 05 no. 10.)

### R20-49 (C, proven): a burrow covered over does not hold them: they walk out through the planks

**Status (2026-12-21): fixed (9deb83348): a covered burrow counts as gone.**

**In play (2026-12-21):** C. lay planks or a floor over the trench, or put a fence across its top, with the family inside. In the morning they come out through it.

**Where:** `S/animal/WarthogBurrow.java:296-306`, `:598-610`; `S/animal/WarthogDen.java:221-233`, `:659-667`
**Proof:** `whole` reads the trench's cells from one block under the grass down, never what stands on it or before it. The lines move by `setPos` with `noPhysics` and read no block. A block put INTO the trench does count, and puts the family out on the grass at once.
**Tried to refute:** at a line's end `standOnGround` lifts a warthog up to 2 blocks out of a block it stands in, so it is not smothered under a floor or by a low wall. In a wall 3 high at the very end of the line it would be.
**Fix:** before a line out starts, look whether the cells over the trench and before its top are open; if not, treat it as a burrow that is not whole. That changes play: they then stand out on top at once, as for a filled trench.

(Reader's file 05 no. 11.)

### R20-50 (C, proven): the python swallows a young warthog the player has named or has on a lead

**Status (2026-12-21): fixed (c70431aa1): named and led young are left alone.**

**In play (2026-12-21):** C. a piglet you gave a name tag, or lead about, is drawn off and swallowed whole: no drops, no death message.

**Where:** `S/animal/RockPythonHunt.java:176-179`; `S/animal/CrocodileEntity.java:2683-2687`
**Proof:** `prey()` asks alive, young, out, free, not running and the size; not the name or the lead. The young is then taken out of
the world (`F/entity/body/Duets.java:841`). The crocodile had the same fault (R9-5) and got a shared rule for it, `playersOwn`;
only the crocodile uses it.
**Tried to refute:** neither the lure nor the duet's start asks either. Hunts are very rare today (BUGS 643), hence C.
**Fix:** `&& !CrocodileEntity.playersOwn(w)` in `prey()`. Named and leashed young are then safe.

(Reader's file 06 no. 4.)

### R20-51 (C, proven): a fence or wall built round a coiled python does not hold it

**Status (2026-12-21): fixed (c70431aa1): a fence built round it holds it.**

**In play (2026-12-21):** C. build a pen close round a coiled python. When it uncoils, its head is put 2.5 to 5.5 blocks away (by its size), past the fence, or inside the wall, where it takes damage until it is out. Leaving the world while it lies coiled does the same.

**Where:** `S/animal/RockPythonEntity.java:567-573`, `:1151-1158`
**Proof:** coiled, its box stands on the coil's middle (556-563). `uncoil` sets it back at the head's old place with no look at what is
there now or between (571); the save writes that same place (1153-1158). Coiling does check for room (561), uncoiling does not.
**Tried to refute:** `setPos` in Minecraft moves without any collision. R14-16 names the missing check for a python that was
moved; here nobody moves it, and that finding's fix would not help.
**Fix:** in `uncoil`, go to the head's place only if the way there is free (a `move` or a clip test), else stay on the coil's
middle; the same place for the save. No change in the open.

(Reader's file 06 no. 5.)

### R20-52 (C, proven): the python and the badger bite through walls, doors and glass

**Status (2026-12-21): fixed (c70431aa1): the bite and its start need a line of sight.**

**In play (2026-12-21):** C. stand right against the inside of your one-block wall with a python facing you just outside: it hisses at you through the wall and bites you through it. The badger snarls and snaps the same way; through a door, a pane or a fence more easily still.

**Where:** `S/animal/RockPythonEntity.java:644-654`, `:664-682`; `S/animal/HoneyBadgerEntity.java:380-400`;
`S/animal/HoneyBadgerGoals.java:113-122`, `:277`
**Proof:** neither asks for a line of sight, neither when it notices someone nor when the bite lands. Python at size 1, both touching the
wall: from its middle to the player's near side 0.3 + 1 = 1.3 blocks; the strike starts within 1.9 (649) and its reach goes to 1.6
(670-674). Badger: 0.375 + 1 = 1.375, his bite lands within 1.45 (117, 388).
**Tried to refute:** Minecraft's own melee goal does ask (`MeleeAttackGoal.canPerformAttack`, 166-168); these animals do not use it.
**Fix:** `hasLineOfSight(target)` in the two bites and before a warning starts. No change in the open.

(Reader's file 06 no. 6.)

### R20-53 (C, proven): dig the ground away under a python lying stretched out, and its body stays hanging in the air

**Status (2026-12-21): fixed (c70431aa1): it looks at its ground again each second.**

**In play (2026-12-21):** C. dig under, or put a block into, the back half of a python lying uncoiled: the body does not sink or give way until the snake crawls off.

**Where:** `F/entity/body/SnakeRail.java:396`, `:441-445`, `:545-551`, `:587-593`, `:650`
**Proof:** the ground under each point of its track is read when the point is new (396, 413-424) and again only if the line itself
moved there (546). Everything more than about 1.5 blocks behind the head is held at the height it had (650, 445, 587-592).
The line is laid afresh only after growth, a jump of over 2 blocks or a clip that had the body (`RailedSnake.java:67-81`).
**Tried to refute:** the blocks are read anew each tick (`BlockColumns.around`), but the held points never ask for them. R14-16 has the same look for a
coiled snake, by another cause.
**Fix:** while it lies still, now and then (once a second) look whether the ground under the held points has changed, and if so lay those points again.

(Reader's file 06 no. 7.)

### R20-54 (C, proven): a python killed while it hisses goes on hissing dead

**Status (2026-12-21): fixed (c70431aa1): a dead one bites no more.**

**In play (2026-12-21):** C. kill it in its hiss or its coiled fortress: one or two more hisses come from the dead body.

**Where:** `S/animal/RockPythonEntity.java:764-767`, `:1022-1028`
**Proof:** the dead body ticks on for 88 ticks (death clip 36, blend 12, 40 more); nothing changes its doing at death, and the hiss is
played every round of the clip (56 ticks for the open hiss) with no look at whether it lives.
**Tried to refute:** its goals stop at death, so nothing calls it off. It is the same missing question as R14-18 (the dead bite).
**Fix:** one `isAlive()` over both the bite and the hiss, with R14-18.

(Reader's file 06 no. 8.)

### R20-55 (C, proven): a hive robbed six times without smoke sends its bees out twice, and the angry ones then go home into a dead comb

**Status (2026-12-21): fixed (85ce19360): the colony waits for its bees.**

**In play (2026-12-21):** C. hold the shears on a ripe hive for six or seven cuts, no fire under it. Its angry cloud pours out at you. Within two seconds (between 9:00 and 15:00, dry), while they chase you, the whole colony pours off the same comb a second time as a calm swarm, more bees than there were, and flies off; the comb turns old and empty. When you get away, the angry cloud flies back, settles on the empty comb and vanishes into it.

**Where:** `S/bee/HiveHarvest.java` (`take`: `h.robbed++`), `S/bee/HiveLife.java` (`due`: `robbed >= ROBBED`), `S/bee/HiveBook.java:378-399`, `S/bee/HiveSwarming.java:151-196`, `S/animal/AngryBeeSwarm.java` (`tick`, HOME and LAND), `S/client/bee/SwarmRenderer.java:176-180`
**Proof:** 1. Each cut takes 1 kg and adds one to the robbed count; a mature hive starts half full (7.5 kg), so six quick cuts work (seven, if its turn falls between them: the count falls a hair each turn), and the first one angers it. 2. On its next turn (at most 40 ticks) `due` answers "leave". `liveFor` asks only for a watcher and flying weather, never whether the hive is angry, and calls `go`. 3. `go` draws every slot of a hanging comb (`HiveSlots.all`), also those whose bees are already in the angry cloud. 4. `leaveEmpty` drops the page and leaves the block as an old comb. 5. The angry cloud asks only "is there a hive block at home", and an old comb is one, so it lands there; `HiveDefence.home` finds no page.
**Tried to refute:** `HiveDefence.holdsWall` keeps the wall during anger, but only in `show`, not in `go`. The hour matters: at other hours the leaving waits, usually until the anger is over. The bees in the hive book are right; only what is seen is wrong. The same path is open to a swarm or a fire during anger, much more rarely.
**Fix:** in `liveFor`, a hive that is angry (`HiveDefence.holdsWall`) and watched waits with its swarm or its leaving until its bees are home (it does so already for bad weather). It leaves a minute later; nothing else changes.

(Reader's file 07 no. 2.)

### R20-56 (C, proven): a hollow hive is wood, but an axe cuts it no faster than a bare hand

**Status (2026-12-21): fixed (85ce19360): an axe works on both.**

**In play (2026-12-21):** C. breaking into a hollow hive, and breaking it away once open, takes 3 seconds each with any tool, a diamond axe too, while the trunk round it and an empty tree hole go quickly.

**Where:** `savanna/src/main/resources/data/minecraft/tags/block/mineable/axe.json` (has `antcolonies:tree_hole`, not `antcolonies:cavity_beehive_acacia` or `antcolonies:cavity_beehive_baobab`); `S/registry/HiveBlocks.java` (strength 2, sound of wood)
**Proof:** Minecraft's axe is fast only on blocks in that tag (`Tool.getMiningSpeed`, `AxeItem` with `MINEABLE_WITH_AXE`), else speed 1. No file under either mod's `data` names the hives, and no code adds them.
**Tried to refute:** looked for the names in all data of both mods and for code adding to the tag: only a test of the acacias. The hanging comb is so soft (0.3) that it does not matter there.
**Fix:** add the two hollows to the axe tag. Breaking in gets quicker with an axe; unsmoked, the bees still come at the first hit.

(Reader's file 07 no. 3.)

### R20-57 (C, proven): a lead or a name tag used on a honey bee or the queen is lost

**Status (2026-12-21): fixed (85ce19360): bees take no lead, and a name is kept.**

**In play (2026-12-21):** C. right-click one of the real bees (or the queen in an opened hollow) with a lead or a named name tag. It takes it. A little later the bee goes into its hive, or you walk away, and the item is gone for good.

**Where:** `S/animal/HoneyBeeEntity.java` and `S/animal/HoneyBeeQueenEntity.java` (neither says it cannot be led or named); `S/bee/HiveBees.java` (`send`, `queens`: `discard`)
**Proof:** 1. Vanilla's `Mob.canBeLeashed` says yes to everything that is not an enemy, and `Entity.interact` then takes the lead; `NameTagItem` takes the tag on any living thing but a player. 2. The bees are never saved and end with `discard()`. 3. `discard` only removes the creature: the lead is dropped only by `Leashable.tickLeash`, which a removed creature no longer runs.
**Tried to refute:** a bee that flies more than 10 blocks from the holder does drop the lead, so a forager on a long trip gives it back; one that stays near does not, nor does the queen. The fly cloud already answers "no" to leads (`FlyCloudEntity.java:453`), so the bees look forgotten, not meant.
**Fix:** both bees answer no to a lead and pass a name tag by. No change to play otherwise.

(Reader's file 07 no. 4.)

### R20-58 (C, likely): changing the language or a resource pack beside a hive can, rarely, crash the game

**Status (2026-12-21): fixed (85ce19360): the ready poses are made anew from the new model.**

**In play (2026-12-21):** C. stand within 16 blocks of a hive (or near a flying swarm), change the language or a resource pack, or press F3+T. Nearly always fine; now and then the game stops with a crash report.

**Where:** `S/client/bee/BeeFaces.java` (`clear`, `ready`, `rest`), `S/client/bee/SwarmRenderer.java:66-86`, `S/client/bee/WallCrawlers.java:137,147,251`, `S/client/bee/BeeBatch.java` (`end`), `S/client/bee/BeeWall.java:43-46`
**Proof:** 1. `clear()` sets the resting pose to nothing in `ModifyBakingResult`. Vanilla's `ModelManager.reload` runs that step on a background thread (`loadModels` on `backgroundExecutor`). 2. The world goes on being drawn meanwhile (`GameRenderer.java:1028`). 3. A frame asks `ready()` once at its start, then takes `BeeFaces.rest()` for each bee, unguarded. If the clearing falls between, it gets nothing, `BeeBatch.add` keeps it, and `end` reads `faces.body` of nothing: a crash. `BeeWall.quads` has the same gap on the threads that draw land.
**Tried to refute:** `ready` and `clear` are each locked, but the lock is let go between `ready()` and `rest()`. The next frame makes the pose again, so only the one frame under way is at risk: a small share of a frame, once a reload. Not seen happening, hence "likely". R15-9 is about the same place but another fault (a wrong pose kept); one fix can serve both.
**Fix:** do not empty the poses in the background step: keep the old ones and swap in new ones on the drawing thread once GeckoLib holds another model. Looks and play unchanged.

(Reader's file 07 no. 5.)

### R20-59 (C, proven): `/time set` back to the same night: it goes out, but still passes over every plant it searched before

**Status (2026-12-21): fixed (65d55963e): a clock set back is a new night, so its search begins afresh, with R20-3's count.**

**In play (2026-12-21):** C. the fix of R16-3 sends it out again after `/time set night`. Each time it skips the patches of the times before, going further off, and when all within 12 blocks are used up (sooner where plants are few) it climbs out and goes straight home.

**Where:** `animal/KingBaboonSpiderEntity.java:1091-1095`; `animal/SpiderDen.java:260-271`
**Proof:** `Search.visited` is emptied only when the night's number changes (`if (n != night)`). `/time set night` gives the same number,
which is why R16-3 was a bug at all; `forgetNights()` clears the nights searched, fed and spat, not this list.
**Tried to refute:** `Search.reset()` clears only the patch it is at. A reload does empty the list. The new test looks only for the climb out.
**Fix:** have `forgetNights()` empty it too (a counter the search compares beside the night). No change in a normal game.

(Reader's file 08 no. 4.)

### R20-60 (C, proven): two insects it cannot reach hold it at a fence or a ledge, in turn, as long as they stay

**Status (2026-12-21): fixed (1a526b6ef): every prey given up on is remembered.**

**In play (2026-12-21):** C. two crickets on the far side of a fence, or up a two-block ledge, within 6 blocks: the spider stands there turning from one to the other, and neither searches on nor goes home, dawn or not.

**Where:** `animal/SpiderHunt.java:104`, `:303-304`, `:328-335`; `animal/KingBaboonSpiderEntity.java:154`
**Proof:** a prey given up on is to be left alone 30 seconds, but only one is remembered (`leftPrey`). Giving up A makes B the nearest
allowed; giving up B overwrites A, so A is allowed again 4 ticks later. The hunt comes before going home. Since the fix of R16-8 `go` says
no at once at the nearest point, so it now swaps every second or so.
**Tried to refute:** it ends when one insect wanders off or runs, so it is a matter of minutes; one insect alone is handled right.
**Fix:** remember each prey given up on with its time (a small map, emptied as times pass). No other change.

(Reader's file 08 no. 5.)

### R20-61 (C, proven): found in its chamber by digging in from the side, it lies still while it is killed

**Status (2026-12-21): fixed (1a526b6ef): dug in to, it comes up at once.**

**In play (2026-12-21):** C. dig down beside the hole and in from the side. The spider lies there and does not react to being hit.

**Where:** `animal/SpiderDen.java:417-427`, `:450-461`
**Proof:** opening the chamber's wall leaves the burrow "whole". A hit in the burrow only sets `hurtBad` or `strikeAt`, which are read only in the
sit, the display and the hiding place; `REST` (and the meal) look at neither, and `FleeGoal` and `ThreatGoal` do not run in the burrow.
**Tried to refute:** `woken()` counts only one near the mouth, within 1.5 blocks and two seconds, and never a hit.
**Fix:** hurt while resting by day, it comes up at once at its waking pace (which then dives, warns or strikes as ever). A small change
to play, for the better.

(Reader's file 08 no. 6.)

### R20-62 (C, proven): hit the spider in the last second of a catch and the dead insect vanishes for two seconds, then lies there

**Status (2026-12-21): fixed (1a526b6ef): a catch cut short leaves the prey dead where it lies.**

**In play (2026-12-21):** C. hit it just before it picks its prey up: the prey is gone, and two seconds later its body is back on the ground.

**Where:** `animal/PreyInsect.java:445-448`; `animal/KingBaboonSpiderEntity.java`, `duetTick`; `animal/SmallCreature.java:847-854`; `client/SmallCreatureRenderer.java`, `shouldRender`
**Proof:** from the catch's `dead` beat (tick 72 of 88) a catch cut short still calls `killedBy(hunter)`, which marks the prey as held. The
spider takes it only on `DONE`, never on `CUT`, so it carries nothing. A held body is not drawn on its own, and it is let go only after 40
ticks unheld.
**Tried to refute:** `holdPrey` returns at once, as it has no prey id. A window of under a second in each catch, so rare.
**Fix:** on a cut after the dead beat, let the prey die where it lies (the branch below it) instead of in the jaws.

(Reader's file 08 no. 7.)

### R20-63 (C, proven): the monster limit counts the steppe's river as land where monsters may spawn, though none do

**Status (2026-12-21): fixed (1a526b6ef): the steppe's river is left out of the monsters' land.**

**In play (2026-12-21):** C. at the edge of a savanna with a rocky steppe river near, the strip outside gets somewhat more monsters at night than the rule means (each 4 chunks of river in reach allow about one more).

**Where:** `worldgen/MonsterCap.java`, `open`; `data/antcolonies/tags/worldgen/biome/savanna_waters.json`; `SavannaEvents.java:221`
**Proof:** `open` counts every biome outside the tag `savanna_waters`: all of `is_savanna`, and `savanna_river`. `steppe_river` is in neither, yet
its own biome file has no monsters at all. `SavannaEvents` 221 (the phantoms) already asks for it beside that tag.
**Tried to refute:** the limit is never above Minecraft's own 70, and with no other land in reach nothing spawns, so it only shows at an edge.
**Fix:** ask for the steppe river too in `open`, as `SavannaEvents` does. Slightly fewer monsters there.

(Reader's file 08 no. 8.)

### R20-64 (C, proven): a moth goes on circling a lamp that has been taken away

**Status (2026-12-21): fixed (126265189): it leaves a lamp that is gone.**

**In play (2026-12-21):** C. a moth circles your torch or lantern. Break it or carry it off: the moth goes on flying round the empty spot for up to 2 minutes, then rests 2 to 4 minutes beside where it was.


**Where:** MOTH:660-665 (`flying`), :1617-1628 (`startCircle`), :1643-1673 (`loop`), :1676-1688 (`endCircle`).

**Proof:** the light is looked at once, when it is sensed (1588). After that `light` is only a place: `loop` asks whether it is null (1644) and plans round it; `flying` ends the circling only when its time is up (1200 to 2400 ticks) or no loop has room. Nobody reads the block again. A light broken while the moth is still on its way to it is circled the same way (706, 1617).

**Tried to refute:** `light` is cleared only in `flyFrom` (a hit) and `endCircle`; no block event reaches the moth. The water bug does check its light (`LightSense.shines`, BUG:1327), and its plan names "its light broken or out", so the moth's missing check looks like an oversight.

**Fix:** in `flying`, before the next loop (660), and in `startCircle`: if `LightSense.shines(level, light)` is false (and the land is ready), set `light = null` and `hold`, so it goes on with its night. No other change.

(Reader's file 09 no. 2.)

### R20-65 (C, proven): hit while it crawls into or out of a hive, a moth walks on the spot there for good

**Status (2026-12-21): fixed (126265189): it flies off.**

**In play (2026-12-21):** C. a moth is crawling in among a comb's bees or over a hollow's sill, and you punch it once, or your sword's sweep touches it as you fight the bees. If it lives, it stays there with its legs walking, day and night. It does not squeak, fly off or react to you.


**Where:** MOTH:2138-2155 (`hurtBy`), :532-546 (`perched`).

**Proof:**
- Crawling, its doing is `WALK` (`startCrawl` 1876, `walk` 1886, `nextLeg` 1910).
- `hurtBy` in that phase ends the raid and calls `setPhase(PERCHED, 1)` (2146) but leaves the doing at `WALK`. Then `doing() == CALM` is false (2149), so it only notes `alarmFrom` and returns.
- `perched` returns at once for any doing that is not calm (544), before its alarm, its perch check and its dusk. The clip `walk` loops in the animation file, so `SmallCreature.tick` (768) never ends it. `watch` wants calm too (2074).
- It has 3 health; a bare hand or a plain sweep does about 1, so it can live through it.
- The time it can happen: about 3 s on a comb (0.2 blocks at 0.061 a second), about 4 s in and 3 s out at a hollow, once a night for each moth. So it is rare.

**Tried to refute:** a second hit takes the same path; a hit on its way into its own day hole has its own branch (2132) and is right; a hit while it sits among the bees is right (its doing is calm). Only loading the world again (it is saved as sitting, and loads calm), its death, or leaving it 64 blocks behind frees it.

**Fix:** `setDoing(CALM)` beside line 2146. It then squeaks and flies off, as from any perch.

(Reader's file 09 no. 3.)

### R20-66 (C, proven): break the hive a moth is in, and the moth stays in the empty air for up to a minute

**Status (2026-12-21): fixed (126265189): it leaves a broken hive.**

**In play (2026-12-21):** C. at night you break a wild comb with a moth on it: the moth goes on sitting where the comb was. From a felled or broken hollow the moth is unseen; up to a minute later it appears in the air and walks a few steps on nothing. In 1 of 6 raids it drops dead there, "stung" by bees that are gone.


**Where:** MOTH:1994-2027 (`inHive`), :1915-1942 (`crawling`), :1922.

**Proof:** `inHive` sets it on its place every tick and asks only its two clocks (2000, 2004), never whether `raidHive` still has a hive. `crawling` checks the block only for its own tree hole (1922: ways `ROOST` and `LEAVE`), not for a raid. The fix of R16-6 (`perchHolds`) is asked only while it is `PERCHED` (558), so it helps only once the minute is over: the moth then does fly off.

**Tried to refute:** nothing in the hives' code knows of the moth (searched `S/bee` and `S/block` for it). `drinkHoney` handles a hive that is gone (2040), so there is no crash.

**Fix:** in `inHive`, and in `crawling` for the raid's ways, every 10 ticks or so when the land is ready: if the block at `raidHive` is no longer a `HiveBlock`, make it seen again, end the raid, clear its way and fly off as `perchGone` does.

(Reader's file 09 no. 4.)

### R20-67 (C, proven): a cicada with no other tree to fly to squawks again and again, about once a second, while you are at its trunk

**Status (2026-12-21): fixed (182c841a6): it squawks once and sidles round its trunk.**

**In play (2026-12-21):** C. you walk about or build round a lone tree (common in the open savanna). A cicada low on the trunk gives its frightened squawk, stays where it is, and squawks again about every 15 to 19 ticks (just under a second), until you step away or stand quite still for 10 seconds.

**Where:** `savanna/src/main/java/com/antcolonies/savanna/animal/CicadaEntity.java:252-260` (`after`), `:549-579` (`watch`),
`:661-669` (`burstOff`), `:700-722` (`flyTo`)
**Proof:** (1) `watch` runs every 4 ticks; a minded player within 1.2 blocks (0.5 crouching) goes to `burstOff(..., true)`.
(2) `burstOff` looks for bark 8 to 20 blocks off; with none, `flight` stays null, but the squawk is still played (volume
0.7) and the squawk clip started. (3) The clip played out (0.55 s and its blend), `after(SQUAWK)` gives calm as there is no
flight. (4) The next `watch` finds the same player at the same place: back to (1). Nothing remembers that it just squawked.
`Wariness` only lets the player be after 200 ticks within 0.3 blocks of one spot. It needs a cicada within 1.2 blocks of
your body, so one of the lowest of the 2 to 8 blocks up it sits at, and no living tree with a way to it 8 to 20 blocks off.
**Tried to refute:** the comment at 667 says it "squawks and stays" with nowhere to go, so one squawk is meant; no plan
speaks of repeating it. The other answer to a player (round the trunk, out of sight) is never reached, as it comes after
the 1.2-block test. The search itself is cheap (one look a column), so this is heard, not a slowdown.
**Fix:** when no flight was found, remember it for some seconds: in that time no squawk and no search, and it goes round
the trunk as it does at 2.5 blocks. Plays the same but for the repeats.

(Reader's file 10 no. 1.)

### R20-68 (C, likely): a cicada killed on its trunk goes into the wood instead of dropping to the ground

**Status (2026-12-21): fixed (182c841a6): it drops in front of the trunk.**

**In play (2026-12-21):** C. you hit a cicada on a trunk. Its body slides into the tree and is gone from sight, or (a trunk one block thick) comes out behind it; killed by something that does not push it, it lies on its back in the air at the bark, its half in the wood. It never drops at the foot of the tree in front of you, as the code means it to.

**Where:** `savanna/src/main/java/com/antcolonies/savanna/animal/CicadaEntity.java:424-428` (`die`), `:103` (`CLING`),
`:405-408` (`travel`); its box in `savanna/src/main/java/com/antcolonies/savanna/registry/SavannaEntities.java:530`
**Proof:** (1) It sits with its middle 0.01 off the bark and its box is 0.30 wide, so 0.14 of the box is in the trunk.
(2) `die` turns collision and gravity on where it is ("it drops where it died"). (3) Minecraft's collision
(`VoxelShape.collideX`) never stops a box by a block it is already inside, only by the next one. So sideways it moves freely
into the trunk, and down it is stopped by the top of the trunk block below. (4) A hit pushes it: `LivingEntity.hurt` gives
0.4 away from the attacker before it dies, and a player hitting it stands in front of the bark, so the push is into the
wood. (5) `CicadaRenderer` draws a dead one flat, as on the ground, for its death clip and a second more.
Every kill on bark goes this way; one killed in flight drops rightly.
**Tried to refute:** no knockback resistance, and nothing moves it off the bark first (`fallOff` and `bark.off()` are used
only by the living). Not proven in the game: a trunk whose collision shape is less than a full block may let it slip.
**Fix:** in `die`, when it is on bark, first set it at `bark.off()` (0.4 out, where its flights start) and clear its
sideways speed; then it falls down the front of the trunk. No change to how the game plays.

(Reader's file 10 no. 2.)

### R20-69 (C, proven; perhaps a choice): cicadas settle and sing on a house built of acacia logs

**Status (2026-12-21): half fixed (182c841a6): not on Minecraft's own acacia logs any more. Left: a house of the mod's own trunk blocks still counts.**

**In play (2026-12-21):** C. in the savanna by day, cicadas come to sit and sing on the log walls or pillars of a player's house, inside too where a log stands to the top of its column with a free side. The plan says "real bark of living trees only".

**Where:** `savanna/src/main/resources/data/antcolonies/tags/block/cicada_wood.json` (`minecraft:acacia_log`,
`minecraft:acacia_wood`); `savanna/src/main/java/com/antcolonies/savanna/animal/CicadaEntity.java:286-292` (`sapWood`),
`:351-386` (`inColumn`); `savanna/src/main/java/com/antcolonies/savanna/animal/InsectStock.java:80-103`
**Proof:** (1) `InsectStock` tries random columns round each player and asks `inColumn`, which goes down from the top
through air, leaves and listed wood to the first other solid block. (2) `sapWood` asks only for the tag, no char and no dead
limb; nothing asks whether the wood stands in a tree. (3) `onBlock` takes any side of the block with free space. So a log
wall with nothing but logs above it counts as bark.
**Tried to refute:** a plank or slab roof over the logs ends the column's search, so an ordinary roofed room is spared; what
is left is bare log walls, corner posts and pillars. The mod's own trees' wood used in a build does the same.
**Fix:** take the two Minecraft entries off the tag: the mod takes Minecraft's own acacias out of the savanna, so in the
wild nothing changes (an acacia a player grows from a sapling would lose its cicadas). Or leave it, if singers on a log
house are liked.

(Reader's file 10 no. 3.)

### R20-70 (C, likely): armored ground crickets walk into the river after a dead fish on its bed, and are then minutes in the water

**Status (2026-12-21): fixed (182c841a6): remains in water are left alone.**

**In play (2026-12-21):** C. in the evening or at night at a river bank with half-eaten fish on the shallow bed, an armored cricket leaves the grass, walks into the water and creeps along the top at about a block in 36 seconds. Over a fish one block down it "eats", floating above it; over one two blocks down it gives up there and creeps back out.

**Where:** `savanna/src/main/java/com/antcolonies/savanna/animal/ArmoredGroundCricketEntity.java:166-179` (`foodEntity`);
`savanna/src/main/java/com/antcolonies/savanna/animal/PreyInsect.java:785-830` (`FeedGoal.tick`), `:542` (it floats);
`savanna/src/main/java/com/antcolonies/savanna/worldgen/RiverRemainsFeature.java:29-32, 88-104`
**Proof:** (1) `foodEntity` takes any remains with meat within 8 blocks and 2 up or down, before any plant, and never asks
whether they lie in water. (2) New land lays fish remains on the bed in a fifth of the river's chunks (6 in 10 with meat
left), and catfish and crocodiles leave more. (3) Nothing on the small insects forbids water to their routes (Minecraft
only makes it dearer), and `FloatGoal` lets routes cross it: a fish a few blocks out is reached. (4) In water Minecraft
moves an animal by 0.02 times its speed setting (`LivingEntity.travel`), here 0.07, and drops what is carried on from tick
to tick below 0.003 (`aiStep`): 0.0014 blocks a tick. `SlowWalk` puts the lost speed back only on the ground. (5) One block
down, its height over the fish is under 1, so the meal starts at the surface; two down, `cannotGetNearer` gives it up only
once it floats above it. It needs a fish near enough to the bank, so it is seen now and then, not each night.
**Tried to refute:** the plan wants them at "remains at a kill", on land; crabs and the monitor are the fish's eaters. It
should get out again (Minecraft's own hop at the bank; read, not seen in the game), and tries a given-up place once a night only.
**Fix:** in `foodEntity`, leave out remains that lie in water (`!r.isInWater()`). Changes nothing on land.

(Reader's file 10 no. 4.)

### R20-71 (C, proven): leave the game in the 5 seconds a chopped acacia creaks and falls, and it never lands: no log, or a dead tree left hanging over its cut foot

**Status (2026-12-21): fixed (82a73fbd8): it is laid down whatever is left of its foot.**

**In play (2026-12-21):** C. The player chops an acacia through and quits (or dies and wakes far away) while it creaks or falls. Back in the world: if it was already swinging, the whole tree is gone and no log lies there; if it was still creaking, the bare dead tree hangs over its cut foot for good and no longer rots, falls or answers to the axe.

**Where:** `S/tree/Forest.java:869-874`, `:1617-1624`, `:1048-1053`, `:1092-1099`; `S/tree/TreeFall.java:240-245`, `:299-315`
**Proof:** `fellNow` sets the tree shed, `fell` true and `toppling` true, both saved (1092-1099, 1050, 348). Its standing wood is taken away as it lets go (`TreeFall` 299-315). After loading there is no running fall, so `bring` goes on past 856 to the cut check at 869, before it reaches the landing at 1015-1022. The chopped foot is still open (a chop is kept, `TreePlacer` 1423), so `cutThrough` answers yes; `t.fell` is true, so line 873-874 removes the record ("a log: the record ends"). Nothing lays the log. The guard for exactly this, `!t.toppling`, with the comment that the tree "is laid down now", stands only in the branch for trees that fall by boughs (1618-1623).
**Tried to refute:** A tree that falls by itself, of age or in a storm, keeps its foot, so it is laid down properly after loading; round 7 judged this sound for that reason, before cut trees fell. It needs leaving within 5 seconds, so it is rare, but the wood is lost for good.
**Fix:** `!t.toppling` in the condition at 869 (all kinds) instead of only inside the one branch.

(Reader's file 11 no. 3.)

### R20-72 (C, proven): boughs blown loose by a creeper stay hanging in the air on the drylands' and river trees

**Status (2026-12-21): fixed (82a73fbd8): it falls within about a second.**

**In play (2026-12-21):** C. A creeper goes off in or beside a shepherd's tree, corkwood, rock fig, river tree, fever tree or mopane and takes the middle of a bough: the outer half with its leaves stays in the air. Cut by hand it would come down within a second.

**Where:** `S/block/LeadwoodLimbBlock.java:38-43`; `S/SavannaEvents.java:274-281`; `S/tree/Forest.java:675-689`
**Proof:** Loose boughs are looked for only when the tree was noted by `brokenAt` (`cut`, 675 and 687). `brokenAt` is called from two places in the game: a player's break event and the leadwood limb's own explosion hook. The other trees' limb block (`GrownLimbBlock`) and the mopane's wood have no such hook. At dawn only the trunk is looked at (`cutThrough`), not the boughs. The next block anyone breaks on that tree does bring them down.
**Tried to refute:** The comment at `Forest` 696 says blasts are found at dawn; that is true of a trunk blown through, not of a bough. Not in `OPEN-BUGS.md`.
**Fix:** Move the hook from `LeadwoodLimbBlock` up to `CubeWoodBlock` (the forest's part of it), and the same line on the mopane's wood.

(Reader's file 11 no. 4.)

### R20-73 (C, likely): a crumbling log takes a neighbour tree's trunk, or a player's logs, with it

**Status (2026-12-21): fixed (82a73fbd8): it takes only its own kind of wood.**

**In play (2026-12-21):** C. A fallen log that lies against another giant tree crumbles after its time (days for a rotten one, some months for a sound one) and eats the lowest blocks of the living tree beside it, which may then fall. The same for a player's build of this mod's logs standing where the log's shape reaches.

**Where:** `S/tree/HeartRot.java:328-350`, `S/tree/Forest.java:1118-1134`
**Proof:** `crumble` goes column by column through the lying shape; `crumbleColumn` takes away every block that `crumbles()` in the column, from one over the log's top down to the ground, without asking whether it is this log's block. As a log lands it stops at a trunk already there (`TreePlacer` 1420), but that column is still in its shape, so the neighbour's trunk blocks in it go.
**Tried to refute:** Giant trees stand well apart and a log is about as long as the tree is high, so few logs meet a trunk; how often was not counted (the unsettled step).
**Fix:** In `crumbleColumn` take only blocks that are the lying shape's own (`TreePlacer.same` against the laid shape), plus the fungi, dust and mud on it.

(Reader's file 11 no. 5.)

### R20-74 (C, proven): a mopane grown up close beside another tree or under a roof topples by itself, though its trunk was never touched

**Status (2026-12-21): fixed (82a73fbd8): it topples no more by itself.**

**In play (2026-12-21):** C. The player plants a mopane seedling within about two blocks of another mopane, or under a ceiling 2 or 3 blocks up. Days later, as one gets its taller trunk, it falls over with a crash and lies there as a log.

**Where:** `S/tree/mopane/MopaneChop.java:27-35`, `:96-112`; `S/worldgen/TreePlacer.java:1420-1422`, `:1535-1537`; `S/tree/Forest.java:869-895`
**Proof:** A growing tree's new block goes only into open cells (`TreePlacer` 1420); another tree's leaf or a player's block is not open (1535), so the top block of the new trunk (2 or 3 over the foot) does not go in. The shape is counted as placed all the same. At the next look `through` asks whether the highest trunk block of the shape is there and joined to the ground. A foreign block counts as the tree's own only up to 1 over the foot (105), so the answer is "cut through", and `bring` fells it (a tree of age 0.45 and up falls, 885-895). A grown mopane's lowest leaves hang 2 and 3 blocks over the ground up to 2 blocks out (`MopaneShape`, the hanging leaves and the low form's disks), right where a neighbour's trunk top comes. The trees of cubes are safe: `CubeChop.there` counts any block in the way at any height.
**Tried to refute:** The groves of new land keep their trees 5.5 blocks apart or more, past the reach of the leaves, so wild ones are not hit. A seedling a player plants goes into the book wherever it stands (`addSeedling`, 490-498), with no distance asked.
**Fix:** In `joinedToGround` count a cell with something solid in it at any height, as `CubeChop.there` does; then only an open gap is a cut.

(Reader's file 11 no. 7.)

### R20-75 (C, proven): no seedlings come up after rain for as many days as the world had run

**Status (2026-12-21): fixed (65d55963e): rain days and land squares go by R20-3's count.**

**In play (2026-12-21):** C. after `/time set day` in an old world no young trees come up in land the player had already been to, however much it rains.


**Where:** `S/tree/Forest.java:1744-1747` (the square's day), `:588-592` (the rain days), `:1767` (the days asked for).

**Proof:** each square of land keeps the last day it got its seedlings (saved); `if (last >= today) continue` skips it until day 30 has passed. The rain of the days between is not made up for: a square asks only for
rain days from its own last day on.

**Tried to refute:** land visited for the first time after the change starts at the new number and works. Nothing else mends a square's day.

**Fix:** goes with 1 (move both lists along with the clock).

(Reader's file 12 no. 4.)

### R20-76 (C, proven): figs and doum nuts bear once and never again while the clock stays on one day or stands still

**Status (2026-12-21): fixed (65d55963e): the crops go by R20-3's count. With the daylight cycle off there are no days and so no crops, as the finding says.**

**In play (2026-12-21):** C. with `doDaylightCycle` off, or `/time set day` each evening, a picked or fallen bunch stays bare for good. After one `/time set` some trees may wait up to one round (10 days for figs, 30 for doum nuts).


**Where:** `S/block/HangingFruit.java:152-155`, `:183-190`.

**Proof:** a bare bunch bears only if the crop number from the calendar is another than the one it bore last. A clock that does not get on gives the same number for ever. Ripening itself goes by chance on random ticks, so the crop that hangs does ripen and fall.

**Tried to refute:** a clock set back mostly gives another number (counted round in fours), so mostly just one crop more. With the daylight cycle off one may well say "no days, no crops"; the evening `/time set day` is the case that matters.

**Fix:** the shared clock mends the evening case. No separate fix.

(Reader's file 12 no. 5.)

### R20-77 (C, proven): a python lying in wait stays there all day if the clock is set to the morning

**Status (2026-12-21): fixed (65d55963e): its wait ends too when it is earlier than its hour.**

**In play (2026-12-21):** C. the python waits by the warthogs' burrow in the late afternoon; the owner types `/time set day`. It lies there until 18:30 of the new day instead of living its day.


**Where:** `S/animal/RockPythonHunt.java:323`, `:612-615`, `:160`.

**Proof:** the hunt begins only between its two hours (160), but once begun it is ended only by "later than 18:30" (323); its goal's own check (612-615) does not ask the hour. At 7:00 neither ends it, and the family does not count as "in" before their hour (455).

**Tried to refute:** a flight, a warning or a hit ends it. Beds do not cause it: by sleeping time its evening is over.

**Fix:** end the wait too when it is earlier than the hour it may begin (`OUT_FROM`). No change to ordinary play.

(Reader's file 12 no. 6.)

### R20-78 (C, proven): trunks smoke for weeks, and trees are safe from fire, after `/time set day`

**Status (2026-12-21): fixed (65d55963e): smoke, fire days and crumbling go by R20-3's count.**

**In play (2026-12-21):** C. a hollow trunk killed by fire, which should smoke for a short while, smokes on until the old day number comes again. A tree that has once been through a fire is not touched by the next. Both end when the world is closed and opened, as neither is saved. A fallen log also waits that long with crumbling away, and that does not end with a restart.


**Where:** `S/tree/Forest.java:1238, 1380`; `:1231`; `:645, 1110` with `S/tree/HeartRot.java:289-296`.

**Proof:** all three keep a day in the future or the past as a number and wait for the clock to pass it.

**Tried to refute:** the smoke and the fire days are in memory only, so a restart clears them; the log's death day is saved.

**Fix:** goes with 1.

(Reader's file 12 no. 7.)

### R20-79 (C, proven): a giant water bug saved in the middle of its strike keeps its catch frozen on its claws

**Status (2026-12-21): fixed (126265189): the catch is let go after a load.**

**In play (2026-12-21):** C. quit in the half second to second between the bug's grab and its first sip, and come back: the tadpole or small fish hangs on it without moving, cannot be hurt, and is neither eaten nor freed until the bug hunts again, is hurt or dies. Rare.


**Where:** `S/animal/GiantWaterBugEntity.java:1689-1706` (the grab), `2097-2111` (the save), `546-568` (settling after a load).

**Proof:** the grab turns the catch's mind off and makes it unhurtable, and Minecraft saves both with the catch, which rides the bug (`Entity.java`
passengers, `Mob.java:443`). The bug writes its meal only when it is already feeding (2097). In the strike it is not, so on loading it settles as an idle bug; in
water `settleWhereItIs` sends it to its spot without letting go (on land it does, 560). Hanging and swimming (670-712) never look at what it holds.

**Tried to refute:** looked for a "holding while not feeding" check in the tick, as the otter and the crocodile have: none.

**Fix:** let go of any catch at the start of `settleWhereItIs`, in water too. No change to play.

(Reader's file 13 no. 2.)

### R20-80 (C, proven): a muddy player who quits and comes back sees clean arms for up to 20 to 40 seconds, then the mud jumps back

**Status (2026-12-21): fixed (631d79b30): each player is sent their own mud.**

**In play (2026-12-21):** C. wade through mud, quit with muddy arms and legs, open the world again: your own arms, your body in third person and your muddy footprints are clean, though the game (and other players) still has you muddy. When the mud next dries or washes a step it is suddenly all there again.


**Where:** `framework/src/main/java/com/antcolonies/coat/MudCoat.java:44-46` (saved, not sent by itself), `set` (sends only on a change), `startTracking` (sends only to others);
drawn from the player's own copy in `S/client/SavannaMudClient.java:129-133`, `MudPlayerLayer.java:37`, `MudFootprints.java:57`.

**Proof:** the coat is kept with the player on the server. The two places that send it are a change, and another player beginning to see him; a player never "begins to see" himself
(`ServerEntity.java:243-244` runs for those tracking an entity, and `ChunkMap` leaves the entity's own player out). Nothing is sent at login (the one login hook, `SavannaSpawn.onLogIn`, is a message).
Dry mud changes every 400 ticks, wholly dry mud every 800.

**Tried to refute:** NeoForge can send such data by itself, but only when the type asks for it (`.sync`), and this one does not.

**Fix:** send the player his own coat when he logs in, comes back from death or changes dimension. No change to play.

(Reader's file 13 no. 3.)

### R20-81 (C, proven): a mother crocodile more than 6 blocks from her nest, and shut off from it, stands at the obstacle for good

**Status (2026-12-21): fixed (14224ef38): the guard lets the place be for a minute, and a dug-up nest is guarded no more.**

**In play (2026-12-21):** C. build a wall or fence between a crocodile and her nest while she is off it, or lead her out: she presses at the nearest point day and night. She does not sun herself or go to the water, and (as any guarding mother) does not hunt. If the nest is dug up meanwhile she goes on guarding the empty spot. The hatchlings kept from their nursery place and the bullfrog father kept from his eggs stand the same way, only until their days of care are over.

**Where:** `F/animal/GuardPlaceGoal.java:41-64`; used at `S/animal/CrocodileEntity.java:342` and `:358`, `S/animal/BullfrogGoals.java:97`.
**Proof:** `canUse` and `canContinueToUse` ask only "too far from the place". `tick`: `if (tooFar && (isDone() || tickCount % 20 == 0)) moveTo(place)`: at the obstacle a search
every second tick (for her 64 x 16 = 1024 squares). It is her goal number 0 and holds the legs, so mothering, sunning and going to the water (1, 1, 2) get no turn. The
only place that forgets a nest that is gone is `CrocodileBreeding.java:273-276`, inside the mothering goal, which is then never asked.
**Tried to refute:** `guardPlace` (`CrocodileEntity.java:508-516`) drops the nest only while its land is not loaded (R9-10). R9-8 lists other crocodile walks, not this one. Within 6 blocks
she is free, but then the mothering goal takes a hatching nest she cannot get to again and again (`CrocodileBreeding.java:277-280`, `:302-323`: a minute's try, then at
once the next; only a nest *spot* is remembered as failed).
**Fix:** in `GuardPlaceGoal`: no `isDone() ||`, step aside for a minute after 10 s no nearer; and let `guardPlace` itself see that the nest block is gone. No change when she can get there.

(Reader's file 14 no. 9.)

### R20-82 (C, proven): a courting animal that cannot reach its nearest mate tries that same one for ever, and never one it could reach

**Status (2026-12-21): fixed (14224ef38): a mate out of reach is left out for five minutes.**

**In play (2026-12-21):** C. two crocodiles, monitors, bullfrogs, crabs, snails, catfish or tilapia with the nearest ready mate behind a fence or in the next pool: the suitor stands at the fence two minutes at a time, a two-second pause between. A second mate beside it, a block farther than the first, is never asked, so the pair you expect does not breed. A male crocodile does not hunt meanwhile.

**Where:** `F/animal/SeekMateGoal.java:48`, `:54` (`GIVE_UP`), `:69-76`, `:118-136`.
**Proof:** `findMate` takes the nearest by distance. Giving up (1200 goal turns, two minutes) ends in `stop()`, which clears the partner and remembers nothing; at the next look the nearest is the same one. While it
lasts both are marked as each other's partner, and `findMate` passes over anyone with another partner, so a suitor inside the pen is refused too.
**Tried to refute:** R10-15's fix limited the searches (twice a second), and it is right; it did not give a memory. The try ends if one of the two is no longer ready to breed.
**Fix:** remember the mate given up on for five minutes and leave it out in `findMate`. One change covers all seven kinds. Pairs form more readily by fences; nothing else changes.

(Reader's file 14 no. 10.)

### R20-83 (C, proven): fish, crabs, snails, monitors, hyenas and vultures go back to the same food out of reach and pass over the food beside it

**Status (2026-12-21): fixed (14224ef38): food out of reach is left out for a while (`GivenUp`; the hyena's a commit later).**

**In play (2026-12-21):** C. a tilapia in a pond with a second pool of thick algae beside it swims at the bank between, waits 5 to 15 s and swims at it again: it never feeds on the thinner algae in its own pond. A crab, a snail, a monitor, a bullfrog, a hyena or a flock of vultures does the same with food behind a fence or glass. None starves (hunger kills none of them); the player sees an animal busy at a wall.

**Where:** `S/animal/GrazeAlgaeGoal.java:68-75, 94-97, 160-181`; `S/animal/CrabPickGoal.java:93, 117`; `S/animal/SnailGrazeGoal.java:41-70`; `S/animal/MonitorEntity.java:1530-1535`; `S/animal/BullfrogGoals.java:383-390`;
`S/animal/SpottedHyenaGoals.java:395-397`; `S/animal/VultureGoals.java:94-95`.
**Proof:** each gives up its try (5 to 45 s), then only waits (5 s to a minute) and chooses by the same rule again: the nearest, for the tilapia the *thickest*. An unreachable mat is never eaten, so it stays the thickest.
**Tried to refute:** the waits are there on purpose ("so it never stays on prey it cannot reach", `MonitorEntity.java:1534`) and do bound it; but the next choice is the same one. If the animal strolls off in between, another may be nearer.
**Fix:** remember the one place or animal given up on for about five minutes and leave it out of the choice. The mod does this already in seven places to copy from: `PreyInsect.noWay`, the catfish's `tried`, the
otter's `gaveUpOn`, the eagle's `leftHare`, the spider's `leftPrey`, the moth's `remember`, the honey badger's prey.

(Reader's file 14 no. 11.)

### R20-84 (C, likely): an eagle fetching a stick it has no clear glide down to circles over it until dark, and picks the same one the next day

**Status (2026-12-21): fixed (14224ef38): that stick or tuft is left out for a day.**

**In play (2026-12-21):** C. a stick or dry tuft on the ground in a walled yard or a narrow gully near a nest being built: an eagle circles low over it for hours, does not hunt, and the nest is not finished while that stick lies there.

**Where:** `S/animal/EagleMind.java:1719-1752` (`flyTo`), `:1657-1664` and `:1682-1690`, `:669-721` (`searchForLoad`).
**Proof:** the load is the nearest one open to the sky; no one asks whether a glide down to it is clear. `flyTo` tries a planned flight every 10 ticks; with none it flies out 16 blocks and tries again, with no count.
The trip ends only when the load is gone, at night, or when its land is not loaded (1659-1664, 1683) or a player stands by it (1722). Nothing is remembered, and the search starts at the nearest again. While fetching it does not look for prey (1665 asks only on the way home).
**Tried to refute:** an open stick is always reachable, and as it circles it comes at it from other sides, so one wall or trunk does not matter: it needs blocks two or more high close on every side. How often a stick lies so is the step not settled. Its perch is
the highest top of its tree, open above, so the same loop on the way home needs a player's roof over the tree.
**Fix:** after 30 s without a clear way down drop the load, and leave that spot out for a day (as `leftHare` does for a hare).

(Reader's file 14 no. 12.)

### R20-85 (C, proven): a hippo whose pool is gone or left far behind never takes the water beside it as its new pool

**Status (2026-12-21): fixed (14224ef38): it takes water near it for its pool.**

**In play (2026-12-21):** C. (a) You drain or fill a hippo pool while the pod is out grazing at night. In the morning every hippo stands on the grass, even with a lake 15 blocks away, and never goes to water again; it only grazes by night. (b) You bring a hippo to your own lake far away (a lead, a boat, `/tp`). It never swims about there and never goes out to graze: it floats at one spot. If it is put down on land beside the lake it does not go in.

**Where:** `S/animal/HippoEntity.java:1565-1571` (its way home), `:1831-1833`, `:1970-1971` (the only places it takes a new pool), `:1980`, `:1835-1842`
**Proof:**
- By day out of the water only `HomeGoal` moves it to water. With a pool remembered (saved with it) it looks only within 6
  blocks of that pool; the 24-block search is only for a hippo that has no pool at all.
- The remembered pool is replaced only while the hippo is in water and the old pool is dry (`poolGone`), and the old pool counts as
  "not gone" while its land is not loaded (the fix of R9-17). It is never forgotten on land.
- So on land with the pool dried: no water found, no route, asked again for ever. In a new lake with the old pool's land away:
  each rest it looks for water round the old pool, finds none and stays; at night its lawns are the old ones, on land not loaded, so no grazing.
**Tried to refute:** R9-18 covers only hippos that are in water when the pool dries. A walk into other water by chance would cure
(a), but nothing by day walks it anywhere.
**Fix:** in `HomeGoal`, when nothing is found round the old pool, look within 24 blocks of itself, and take that as the
pool; in `PoolGoal`, a pool more than, say, 64 blocks away counts as left behind.

(Reader's file 15 no. 2.)

### R20-86 (C, proven): a frog father taken far from his eggs loads their land from disk every second, for good

**Status (2026-12-21): fixed (14224ef38): the eggs' land is no longer loaded.**

**In play (2026-12-21):** C. a male bullfrog that has laid with a female guards the eggs. Lead him, boat him or send him away (another base, the Nether) before they hatch: from then on the game loads the eggs' land on the spot once a second as long as he lives in loaded land, a small hitch each time; if that land was never made (the same numbers in the Nether), it is made.

**Where:** `S/animal/BullfrogEntity.java:783-785`, `:796-802` (`findGuardSpot`), `:914`, `:936` (saved)
**Proof:** every 20 ticks `findGuardSpot` reads the block at the remembered eggs with no loaded check; on the server that read
loads the chunk and waits for it. Eggs hatch only in ticking land, and that land is loaded only for the read, so they stay eggs, the memory stays, and it goes on after a reload too.
**Tried to refute:** in his own life he stays near the eggs, so it takes the player. It is the same fault as the
warthog's (R14-6, fixed) and the crocodile's nest (R9-10, fixed), in the one animal those fixes did not reach.
**Fix:** `LandReady.at(level(), guardAt)` first, and no guard spot while it is not loaded. No change to play.

(Reader's file 15 no. 3.)

### R20-87 (C, proven): a warthog killed as it hooks with its tusks still throws you, up to half a second after its death

**Status (2026-12-21): fixed (9deb83348): a dead one hooks and snaps no more.**

**In play (2026-12-21):** C. hit a grown warthog; it charges and hooks. Kill it in that moment and the dying body still takes two hearts and tosses you. The tortoise's snap has the same gap (half a heart), but only if your second blow kills it.

**Where:** `S/animal/WarthogEntity.java:809-850` (no "is it alive" anywhere in it), `:793-803`; `S/animal/WarthogDen.java:575-577` (the same hook
on its line out of the hole); `S/animal/LeopardTortoiseEntity.java:456-464`
**Proof:**
- The hook starts within reach (`WarthogGoals.java:374-378`) and lands 13 ticks later (blend 5 + clip tick 8).
- The body stays 46 ticks (death clip 21 + 5 + 20, `WarthogEntity.java:966`) and goes on ticking. Minecraft stops only its goals at death
  (`LivingEntity.aiStep`, `isImmobile`), without calling their `stop()`, so its doing (the hook) and its foe both stay set.
- `goreLands` asks only whether you are alive and in reach (2.6 blocks and half your width).
**Tried to refute:** the killing blow's shove may carry the body out of reach; a plain blow shoves it well under a block, and it hooks
from about 2 blocks. It is the fault of R14-18, which names only the python and the badger; fixing those two would leave this. The same missing
question lets a dead warthog go on along its line in the burrow (R14-14, open).
**Fix:** at the top of the server part of `WarthogEntity.tick`, return when it is not alive (this cures R14-14 too); the same question before the tortoise's
snap. No change in play. Best done in one go with R14-18 and the spider (`08-spider.md` 1).

(Reader's file 15 no. 4.)

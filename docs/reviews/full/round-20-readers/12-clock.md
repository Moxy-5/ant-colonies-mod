# Round 20, reader 12: time that jumps, stops or goes back

Read: every use of the day clock, the game's tick count, stored day numbers, "due" times and ages in `savanna` and in the framework's
`animal`, `season` and `entity/body`, found by search and then read where a time is kept. That is: the tree book, the bees' book, the
nests and burrows, all the animals' minds, the fruit, flowers and egg blocks, the weather, and the drawing and sounds on the player's side.
Termites, Matabele, mounds and raids left out, as asked. Nothing was run; every proof is from reading.

What Minecraft does (looked up, not remembered):
- `/time set day` sets the whole clock to 1000, so the day number goes back to 0, however old the world is (`TimeCommand.java:19, 64-71`).
  `/time add` adds. Sleeping goes forward to the next morning (`ServerLevel.java:348-353`).
- The day clock stands still with `doDaylightCycle` off; the tick count ("game time") always goes on by 1 and is never set back (`ServerLevel.java:444-453`).
- The Nether and the End answer with the overworld's two clocks (`DerivedLevelData`), so nothing goes wrong there that does not go wrong at home.

Two shapes of the fault are left. **"Not before that day number comes round again"**: stuck for as many days as the world had run (findings 1, 2, 4).
**"Not again while the number is the same"**: stuck for as long as the player keeps setting the same time (finding 3, 5).

**One fix for all of it (my advice):** one shared, saved "days gone by" for the animals and trees that never goes back. When the day clock drops, it adds
whole days, so that the hour is right and the day count goes on: `/time set day` then simply means "the next morning". Then each place below only asks
that clock for its day. It would replace the own mendings of the hives (`Hive.clockBack`) and the spider (`SpiderDen.watchClock`) in time. The termites' own
clock must stay as it is (Astra's).

### 1 (A, proven): after `/time set day` in an older world, every thorn tree and baobab stops growing, ageing and dying for as many days as the world had run

**In play:** in a world on day 30 the owner types `/time set day`. Young trees stay the size they are, grown ones never age, die, or drop branches
and sticks (termite food, the eagles' nest sticks), until the world's day number has passed 30 again. Someone who types `/time set day` each evening instead of
sleeping keeps the world on day 0, and there no tree ever grows at all. Nothing in the game says so.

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

### 2 (B, proven): dead trees turn green again after `/time set day`, and die all over again weeks later

**In play:** a bare dead thorn, one covered in mud, or a baobab fallen into a heap stands there as a full green tree after `/time set day`. A bare one can do it before the
player's eyes; the others when nobody looks. It is still "dead" in the book, so it does not grow, and when the old day number comes round again it loses its leaves a
second time.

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

### 3 (B, proven): with the same `/time set` typed again and again, animals never again do what they do once a day

**In play:** the owner types `/time set day` each evening, or `/time set 9000` three times to watch the eagle. The first time the eagle hunts, the python lies in wait, the lions hunt at dusk, the warthogs wallow. After that,
none of them ever does it again, also after quitting and coming back, until the day number is another one.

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

### 4 (C, proven): no seedlings come up after rain for as many days as the world had run

**In play:** after `/time set day` in an old world no young trees come up in land the player had already been to, however much it rains.

**Where:** `S/tree/Forest.java:1744-1747` (the square's day), `:588-592` (the rain days), `:1767` (the days asked for).

**Proof:** each square of land keeps the last day it got its seedlings (saved); `if (last >= today) continue` skips it until day 30 has passed. The rain of the days between is not made up for: a square asks only for
rain days from its own last day on.

**Tried to refute:** land visited for the first time after the change starts at the new number and works. Nothing else mends a square's day.

**Fix:** goes with 1 (move both lists along with the clock).

### 5 (C, proven): figs and doum nuts bear once and never again while the clock stays on one day or stands still

**In play:** with `doDaylightCycle` off, or `/time set day` each evening, a picked or fallen bunch stays bare for good. After one `/time set` some trees may wait up to one round (10 days for figs, 30 for doum nuts).

**Where:** `S/block/HangingFruit.java:152-155`, `:183-190`.

**Proof:** a bare bunch bears only if the crop number from the calendar is another than the one it bore last. A clock that does not get on gives the same number for ever. Ripening itself goes by chance on random ticks, so the crop that hangs does ripen and fall.

**Tried to refute:** a clock set back mostly gives another number (counted round in fours), so mostly just one crop more. With the daylight cycle off one may well say "no days, no crops"; the evening `/time set day` is the case that matters.

**Fix:** the shared clock mends the evening case. No separate fix.

### 6 (C, proven): a python lying in wait stays there all day if the clock is set to the morning

**In play:** the python waits by the warthogs' burrow in the late afternoon; the owner types `/time set day`. It lies there until 18:30 of the new day instead of living its day.

**Where:** `S/animal/RockPythonHunt.java:323`, `:612-615`, `:160`.

**Proof:** the hunt begins only between its two hours (160), but once begun it is ended only by "later than 18:30" (323); its goal's own check (612-615) does not ask the hour. At 7:00 neither ends it, and the family does not count as "in" before their hour (455).

**Tried to refute:** a flight, a warning or a hit ends it. Beds do not cause it: by sleeping time its evening is over.

**Fix:** end the wait too when it is earlier than the hour it may begin (`OUT_FROM`). No change to ordinary play.

### 7 (C, proven): trunks smoke for weeks, and trees are safe from fire, after `/time set day`

**In play:** a hollow trunk killed by fire, which should smoke for a short while, smokes on until the old day number comes again. A tree that has once been through a fire is not touched by the next. Both end when the world is closed and opened, as neither is saved. A
fallen log also waits that long with crumbling away, and that does not end with a restart.

**Where:** `S/tree/Forest.java:1238, 1380`; `:1231`; `:645, 1110` with `S/tree/HeartRot.java:289-296`.

**Proof:** all three keep a day in the future or the past as a number and wait for the clock to pass it.

**Tried to refute:** the smoke and the fire days are in memory only, so a restart clears them; the log's death day is saved.

**Fix:** goes with 1.

## Sound

Checked, and why each holds.

**Bees**
- The hive's clock, settling day, comb count since, last cut, leaving time and day looked: `Hive.clockBack` moves all of them when the clock goes back (`S/bee/Hive.java:120-139`); `/time set day` each evening still lets the hive live on. Going forward, also over 20 days unloaded, is lived in sums. A still clock is handled.
- Bees out, drones, hot hours: only the hour of the day. Tempers, warnings, the sending of bees: tick count, not saved.

**Animals: once a night or an evening**
- King baboon spider: nights fed, searched and quarrelled: forgotten when the clock goes back, the clock last seen is saved (`SpiderDen.java:260`, `KingBaboonSpiderEntity.java:1254-1267`). How far it is into its doing and its search time are saved as "ago" and "left".
- Gemsbok herd's morning toll (`tollDay`): not saved, and with the same number again the herd only is not asked to lose one: no harm.
- Lions' chorus and buffalo bouts: worked out from the hour each time, or "another number than last" with a short window; one lost at a jump, never stuck.
- The spider's day cover (`hideDay`): the same number again only means the same cover.

**Animals: counted in ticks (nothing that sets the day clock touches them)**
- Hunger and rest: cheetah, hyena, vulture (tick count, saved); shark, crocodile, otter, monitor, dragonfly and water bug (counted down, or saved as "ago" or "left"). The python's fullness and last meal: tick count.
- Ages, readiness to breed, carrying: counted while loaded (`AnimalLife`, tadpole, chick, impala, gemsbok). An unloaded animal does not age; that is the plan. Births that wait for midday come the next midday.
- Egg clutches and nests of all animals: tick count when laid (`ClutchClock`). After 20 days away the clutch hatches, or lies as shells if nobody is near, as planned.
- Impala hiding, warthog nest time, crocodile creche, tilapia brood, crab eggs, gemsbok flight and fight, the wariness memory: tick count.
- Remains, flesh and bones: counted down while loaded. Bones and carcasses do not rot in unloaded land.
- Cicada, cricket, bullfrog, barb, otter, monitor, hippo, hare, shark, crocodile day and night: the hour, asked live each time, so any jump is followed at the next look. The bullfrog digs itself out and the monitor gets up when their hours are not on.

**`tickCount` (starts again at 0 when an animal is loaded)**
- Searched every save in the animals for one written as it is: none. Dragonfly and water bug save the difference. All others are short waits that start anew.

**Blocks**
- Lotus: opens and shuts by the hour, looks again at least every so often (`LOOK_AGAIN`), so a jump is seen soon. River lily, resurrection bush, rain lily, raisin bush: random ticks and Minecraft's own scheduled ticks; these go by tick count and wait while unloaded.
- Seasons: fixed, no stored time.

**Weather and the player's side**
- Dust devils, tumbleweeds, wind: tick count and hour only. Sunbeams, cave beams, heat shimmer, midges, steam after rain, song loudness: the hour, or counters in memory that end with the world.
- Wall crawlers of the hives look again when the clock is behind (`WallCrawlers.java:87`). Looping sounds keep their birth in tick count and are replaced if Minecraft lost them; they are cleared with the world.
- Duets and block moves: tick count from their start; `/tick rate 100` runs them faster, never out of step with the day.

**Too big numbers:** the crocodile's roll and the impala's lowered head keep the tick count as a smaller number; it runs over only after years of play. Clutches, hunger and the hives use the big kind.

**`/tick rate 100`:** both clocks and all counters go faster together, so nothing falls apart. The tree book does its work by time budget a second and goes on where it stopped, so it only lags.

## Not reached

- Where a block's own code was not opened because the search showed no clock in it (fallen fruit, raisin bush, tree holes, burrow books), I trust the search.
- The unconnected smaller drawing code that only turns with the tick count (plants swaying, wings) was looked at by search, not line by line.
- Whether a mood or a walk looks odd in the very second of a jump (an animal half way to water at `/time set night`) was not followed for each animal.
- Nothing was tried in the game.

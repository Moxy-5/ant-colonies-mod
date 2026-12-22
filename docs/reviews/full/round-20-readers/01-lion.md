# Round 20, reader 1: the lions (2026-12-21)

**Read:** `LionEntity`, `LionGoals`, `LionHunt` (every line), with `HomeGroup`, `Anger`, `WarnMemory`, `HeavyTurn`, `Trip`, `Shore`, `Grazing`,
`SwimOutGoal`, `RemainsEntity`, `LionPrides`, `LionModel`, `LionRenderer`, `HitChain`, `Attention`, `Duets`, the buffalo's temper, calf goal, holding and
death, and the framework's `ClipMap`, `Placement`, `Strikes`. Lions hunt only buffalo in the code; the impala, gemsbok and warthog only run from them.
`HeldCatch` and `Holds` are not used by lions.

### 1 (B, proven): a lioness who lets go of a grown (or half-grown) buffalo stays in her holding pose; she slides about in it, cannot fight back, and can stand frozen in it for hours
**In play:** (a) A pride pulls down a grown buffalo. When it dies the lionesses do not stand up: they keep clamping or pressing down on thin air,
and then slide to the carcass in that pose until they lie down to eat. (b) You shoot the buffalo they are holding (or it dies in deep water): no
carcass is theirs, and each lioness then stands rearing or crouched in her hold for the rest of the night: no walk, no drink, no roar.
(c) You hit a lioness while she holds a buffalo: she lets go, turns to you, and never strikes; afterwards she is stuck as in (b).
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

### 2 (B, proven that nothing heals a lion; how fast a pride shrinks is likely): a lion never gets back any health, so every horn hit of its life adds up until it dies, and nothing replaces it
**In play:** a pride near you hunts every couple of days. The buffalo's bull and the calf's mother toss a lioness now and then. Each toss stays on her
for good: after about six in her whole life she drops dead, however long ago the others were and however well she has eaten. Lions do not breed yet and are
only laid in new land, so a pride you leave living beside you loses its lionesses one by one, and with the last of them it never hunts again. A lion you
once hit is as weak a month later, and only a healing potion helps it.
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

### 3 (C, proven): with the clock set back to the same evening, a pride does not drink or hunt a second time (nor always roar)
**In play:** you watch a hunt fail at dusk and type `/time set 12000` (or `/time set day`, then wait for dusk) to see another. The first
time it works; the second time the hungry pride does not go to its water and does not hunt; nor does it roar at 18:30 if that was the last roar it gave. It looks as if the lions were broken. Waiting for
the next real day cures it. A player who skips every night with `/time set day` never sees a dusk hunt after the first.
**Where:** `S/animal/LionHunt.java:241-250, 736-737, 198, 210`, `S/animal/LionGoals.java:95-97, 309-320, 375`, `S/animal/LionEntity.java:1226-1227`
**Proof:** the try, the drink and the roar are each remembered by a number made from the day's number on the world clock (`tryAt`, `eveningAt`,
`latestChorus`, all from `level.getDayTime()`), and each is done only if that number differs from the last one. `/time set` puts the clock at a time
of day 0, always the same one (Minecraft's `TimeCommand:66`), so from the second time on the numbers are the same as before. They are saved with the lion. (A dawn try, or a later
roar, in between makes the old number different again: then the hunt or the roar does come back; the drink never does.)
**Tried to refute:** a `/time set` to another day does count as new (the comment at `LionGoals:374` means that case), so the first one works. The open
list has the same kind of fault for water bugs and moths (R16-13), not for lions. Sleeping never does this: a bed only goes forward.
**Fix:** forget the three marks when the clock is seen to jump back (the day goal keeps the last time it saw; earlier than that: clear them). No change
to play without the command.

### 4 (C, likely): lions called to a kill they cannot walk to keep trying for up to a day
**In play:** the lionesses kill across a pan's arm, a ravine or your fence from the den. The male and the cubs set off, stop at the nearest point on
their side and stand there, facing the kill, through the night and the next day: no patrol, no drink, no resting, until the meat is gone.
**Where:** `S/animal/LionHunt.java:852-866, 1332-1333, 1369-1376, 1429-1436`
**Proof:** the feast holds a lion that is not full as long as there is meat (`feastGoesOn`). It is given a feeding spot, and with it a deadline
(`arriveBy`), only once it is `at` the carcass. Before that it calls `walkTo(carcass)` with no deadline and no count of tries, every 10 ticks;
Minecraft's route to a place out of reach ends at the nearest point it can get to, and there a new one is made each half second.
**Tried to refute:** a mate that eats all the meat ends it, and so does the carcass rotting (a day). A long way round is found in steps of 32 blocks if
the ground leads there. Unsettled: how often a kill really lies out of reach of the den (lions do swim, so mostly fences, walls and ravines).
**Fix:** give the walk to the carcass a deadline too (say a minute without getting nearer); past it the lion drops this feast and goes on with its night.

## Sound
- **The hunt's ends:** prey that dies, is removed or stands in land that no longer runs ends the hunt; a lion saved while gripping gets off after a
  reload. Every stage of the hunt has a deadline; a leader that dies or unloads leaves no lioness waiting for good.
- **The buffalo's side:** a grip counts only while it is renewed each tick, so a buffalo or calf let go of always frees itself and gets up. The
  mother's and bull's charge, the bunching and the trotting off all end, also when the lion dies.
- **The feast:** saved and found again after a reload; the carcass keeps its pride through a save; a player breaking the carcass ends the feast.
- **Tempers:** warnings are kept per player; creative and spectator players are left out; pride mates never turn on each other.
- **Cub play in pairs** ends when either cub is hurt, dies, unloads or leaves the ground; the two never wait for each other.
- **Unloaded land:** the shore, grazing, trip and swim-out searches ask first whether the land is there.
- **Prides in new land:** always a male and two lionesses or more, with den, water and hunger saved. Lions are never removed for being far away.
- **Drops, names, eggs:** lions drop nothing (planned, and no loot file is needed); all names are there; the three eggs are in the creative tab.
- **The impala, gemsbok and warthog** let go of a dead lion, and do not fear one lying frozen in ambush (meant so).
- Too rare to list: a lioness killed by one single blow while gripping is carried along by the buffalo for her 1.4 s death.

## Not reached
- `MoveRider` and `Turns`: only the parts a lion starts (its step up and down, the start of a turn), not every line.
- `AnimalLife` and `TrueFloors`, `StandTilt` and the bone drawing: not read this time.
- The hyena's, python's and vulture's side of meeting a lion: only the lines that name lions, not their goals.
- How many horn hits a real hunt costs (finding 2) and how often a kill is out of reach (finding 4) need a game to measure.

# Round 20, reader 1: the lions (2026-12-21)

**Read:** `LionEntity`, `LionGoals`, `LionHunt` (every line), with `HomeGroup`, `Anger`, `WarnMemory`, `HeavyTurn`, `Trip`, `Shore`, `Grazing`,
`SwimOutGoal`, `RemainsEntity`, the buffalo's temper, calf goal, holding and death, and the framework's `ClipMap`, `Placement`, `Strikes`.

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

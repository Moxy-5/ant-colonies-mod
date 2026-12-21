# Round 20, reader 3: the cheetah, the spotted hyena, the vulture (and the carcass)

Read: `CheetahEntity`, `CheetahGoals`, `CheetahHunt`, `SpottedHyenaEntity`, `SpottedHyenaGoals`, `RemainsEntity`, `CarcassBlock`,
their plans, and Minecraft's `GoalSelector`, `Mob`. (List completed at the end of the reading.)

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
**In play:** a cheetah wandering over a stream (or ending a run in one) stops at the first wet step and stays there for good, bobbing on the spot,
day and night, never hunting, resting or drinking, till something frightens or hurts it.
**Where:** `S/animal/CheetahGoals.java:229-231` (DayGoal), `:32-36` (its goals), `S/animal/CheetahHunt.java:58`.
**Proof:** its five goals are Float, Flee, Hunt, Feed, Day (32-36). DayGoal's `canUse` asks `!c.isInWater()` (230); it has no `canContinueToUse` of its own, so
Minecraft asks the same `canUse` while it runs: on the first wet tick the goal stops and `stop()` ends the route (244-246). The hunt also
refuses in water (58). Flee needs a fright, Feed a meal. What is left is Minecraft's FloatGoal, which only presses "jump" (FloatGoal.java, `tick`): up and
down, never sideways. The buffalo and the lion have `SwimOutGoal` for this; the cheetah has not. Its own wander goes there: `LandRandomPos` (297) never ends in
water, but the route to a place across a stream runs through it (Minecraft only makes water squares dearer, and FloatGoal's constructor allows floating).
**Tried to refute:** the plan's goal list says "out of the water" first, so it is not meant. Flowing water may carry it out; a player walking within 7 blocks frightens it out.
**Fix:** `SwimOutGoal` as its first goal, as the lion has, and drop the water check from DayGoal (shallow water it can stand in is not covered by SwimOutGoal).


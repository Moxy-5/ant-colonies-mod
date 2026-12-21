# Reader 15: water, land not loaded, sudden ends (across every animal)

Read so far: see `## Sound` and `## Not reached` at the end.

### 1 (A, proven): a calm cheetah that touches water stops there and never leaves it
**In play:** a cheetah crosses a pan, a stream or even a finger-deep run of water (or chases an impala through it, or is
pushed in). The moment its feet touch water it stops and stands there, or bobs if it is deep, day and night. It does not hunt, drink, lie down
or wander again, until something frightens it.
**Where:** `S/animal/CheetahGoals.java:41-45` (its goals), `:230` (its day), `S/animal/CheetahHunt.java:58` (its hunt)
**Proof:**
- Its goals are only: float, flee, hunt, feed, day (`CheetahGoals.register`). None of them is "leave the water".
- The day goal may run only with `!c.isInWater()`; it has no `canContinueToUse`, so Minecraft asks `canUse` again and stops it
  as soon as the cheetah touches water. Its `stop()` halts the route, so it does not even finish crossing.
- The hunt starts only with `!c.isInWater()`. The meal needs a fresh kill. Fleeing needs a fright.
- `Entity.isInWater()` is true for any touch of water, however shallow. The float goal only holds it up.
- Its routes may lead through water: its route finder is Minecraft's ground one, which allows water at a price, and the
  float goal's constructor switches floating on. The wander aim is dry (`LandRandomPos`), the way there need not be.
- In water over 0.4 deep a hunt or a flight is also thrown off by the float goal (priority 0, same `JUMP` flag), so a chase
  through a pan ends there too, with the cheetah left in it.
**Tried to refute:** the entity's own tick has nothing about water; no test puts one in water except the spawn rule's;
the gemsbok had this same fault (R14-1) and got a `LeaveWaterGoal`, the buffalo and lion have `SwimOutGoal`; the cheetah
has neither.
**Fix:** give it a leave-the-water goal like the gemsbok's (or let the day goal run in water and walk out first), and take
`JUMP` out of the flee, hunt and feed goals. No change to how it plays otherwise.

# Reader 15: water, land not loaded, sudden ends (across every animal)

Read: every animal in `S/animal` for these three faults only (not each file whole), `S/bee`, `S/block`, `S/tree`, `S/weather` and `S/worldgen` for the second,
the framework's `Duets` and `Placement`, and Minecraft's own code for each. Details in `## Sound` and `## Not reached` at the end.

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

### 2 (C, proven): a hippo whose pool is gone or left far behind never takes the water beside it as its new pool
**In play:** (a) You drain or fill a hippo pool while the pod is out grazing at night. In the morning every hippo stands on
the grass, even with a lake 15 blocks away, and never goes to water again; it only grazes by night. (b) You bring a hippo to
your own lake far away (a lead, a boat, `/tp`). It never swims about there and never goes out to graze: it floats at one
spot. If it is put down on land beside the lake it does not go in.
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

### 3 (C, proven): a frog father taken far from his eggs loads their land from disk every second, for good
**In play:** a male bullfrog that has laid with a female guards the eggs. Lead him, boat him or send him away (another
base, the Nether) before they hatch: from then on the game loads the eggs' land on the spot once a second as long as he lives in loaded land,
a small hitch each time; if that land was never made (the same numbers in the Nether), it is made.
**Where:** `S/animal/BullfrogEntity.java:783-785`, `:796-802` (`findGuardSpot`), `:914`, `:936` (saved)
**Proof:** every 20 ticks `findGuardSpot` reads the block at the remembered eggs with no loaded check; on the server that read
loads the chunk and waits for it. Eggs hatch only in ticking land, and that land is loaded only for the read, so they stay eggs, the memory stays, and it goes on after a reload too.
**Tried to refute:** in his own life he stays near the eggs, so it takes the player. It is the same fault as the
warthog's (R14-6, fixed) and the crocodile's nest (R9-10, fixed), in the one animal those fixes did not reach.
**Fix:** `LandReady.at(level(), guardAt)` first, and no guard spot while it is not loaded. No change to play.

### 4 (C, proven): a warthog killed as it hooks with its tusks still throws you, up to half a second after its death
**In play:** hit a grown warthog; it charges and hooks. Kill it in that moment and the dying body still takes two hearts and
tosses you. The tortoise's snap has the same gap (half a heart), but only if your second blow kills it.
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

## Sound
**Water**
- Of the land animals only the cheetah's own goals block the swimming one (finding 1). Hyena, badger, hare, tortoise, warthog, impala and the insects
  float and go on with their day; gemsbok, buffalo and lion have a goal that takes them out. The vulture flies up out of water; the python swims,
  climbs a bank and never rests afloat.
- Crab, snail, otter, crocodile, hippo, monitor, python, shark and bullfrog never drown. Fish and tadpoles flop and die ashore as Minecraft's own.
  A stranded shark thrashes toward water in reach. A water bug whose water goes walks or flies to other water (its known gap is R16-12).
- Prey held in a crocodile's jaws can drown (meant); prey held by an otter or a water bug cannot be hurt until let go.

**Land not loaded**
- Minecraft's own height, biome and collision questions do not load land; a plain block or water question does. All far ones in `S/animal`, `S/bee`, `S/block`,
  `S/tree`, `S/weather` and the spawn cap ask first, but finding 3 and the listed R15-10. (Trees only skimmed: reader 11.)
- Left out as too small: a lion's choice of a start spot by prey at the very edge of loaded land may load one piece, once a stalk.

**Sudden ends**
- Duets: each side cuts itself when it is hurt, riding or off the ground, or when its partner is dead, removed or gone, and places nothing after that.
- Holds: the otter's, water bug's and crocodile's prey gets its will and its harm back when the holder dies, is removed, or comes back from a save or
  portal; a frog clasp parts; tilapia young and crocodile hatchlings in a mouth are let out.
- Fliers killed in the air fall (bees, moth, dragonfly, cicada, locust, beetle, vulture, eagle); an eagle's hare falls with it, and one whose eagle never comes back
  falls after 2 seconds. A female eagle waiting for a mate who is killed goes back to her nest.
- Every remembered foe, mate, mother, leader, rival or prey I followed is dropped when dead, unloaded or in another dimension; Minecraft counts all three as "not alive".
- Left out as too small: a water bug's catch, if the world is closed in the moment between the strike and the meal, stays helpless in its claws until the next hunt.
- No animal of the mod is removed by peaceful mode. A lead that snaps only stops their walking for a moment.

## Not reached
- Nothing was run: all of this is from reading.
- An animal sent through a portal keeps its home, den or nest numbers from the old world; only the frog's and the hippo's were followed.
- Animals riding a boat or a minecart: that they ride on is right, but their goals run on there and I did not walk each one.
- Water poured into a warthog's or spider's burrow, or over young lying hidden, was not followed to the end.
- Trees (reader 11) and the bees' hive life (reader 7) only for unloaded land.

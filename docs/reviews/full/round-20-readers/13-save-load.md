# Round 20, reader 13: lost, doubled or stuck by saving, unloading or leaving at the wrong moment

Read: the saved and unsaved fields of every animal, weather thing and bee in `S/animal`, `S/weather`, `S/bee`; the hive book,
the tree holes, the tree book and a tree's fall, the block entities (acacia limb and trunk, doum, egg clutch), the insects'
stock, the closing of the queues in `SavannaEvents`; in Minecraft's sources: what an entity saves by itself, the order it is
read back, when an animal is removed for being far away, the lead, and how a player with a ride leaves.
Termites, Matabele, mounds and raids left out, as asked.

### 1 (B, proven): an animal of ours tied to a fence with a lead vanishes when the player walks about 130 blocks away

**In play:** the player puts a lead on a gemsbok, tortoise, otter, cheetah, hare, vulture, crocodile and so on, ties it to a fence at
home and goes off. Beyond 128 blocks it is gone at once; between 96 and 128 blocks (64 for the insects) it goes within a minute
or so. Only the knot is left on the fence. A cow or a horse stays. (A name tag does keep it.)

**Where:** `S/animal/GemsbokEntity.java:910`, `CheetahEntity.java:490`, `ScrubHareEntity.java:587`, `VultureEntity.java:431`,
`LeopardTortoiseEntity.java:512`, `HoneyBadgerEntity.java:525`, `SpottedHyenaEntity.java:651`, `RockPythonEntity.java:1031`,
`BullfrogEntity.java:614`, the crab 366, the snail 217, the monitor 1021, the otter 1096, the crocodile 1206, and the insects `PreyInsect.java:533`.

**Proof:**
- `Entity.interact` (2026) puts the lead on and does nothing else; it does not mark the animal as one to keep.
- `Mob.checkDespawn` (749-764): an animal not marked, and not riding, is removed past its group's distance if `removeWhenFarAway` says yes.
- Ours says yes past `KEEP_NEAR` (96) for anything without a name. None of them asks `isLeashed()` (the only use of it in the animals
  is what a crocodile hunts, `CrocodileEntity.java:2685`). Minecraft's own farm animals always say no there (`Animal.removeWhenFarAway`).
- It happens every time, as soon as the player is that far with the land still loaded.

**Tried to refute:** the check runs for every entity the server ticks, before the "is this land ticking" question (`ServerLevel.java:409-411`),
so a small simulation distance does not save it; `requiresCustomPersistence` is only "is a passenger" (`Mob.java:736`); water animals
cannot be led at all (`WaterAnimal.java:61`), so fish and the shark are not touched. The plans say wild ones go when far; none speaks of a led one.

**Fix:** one shared rule where the animal is put on a lead by a player: mark it to be kept (`setPersistenceRequired()`), as a name tag does. Then it also
stays when the lead is taken off inside a pen. Changes play only as the player expects.

### 2 (C, proven): a giant water bug saved in the middle of its strike keeps its catch frozen on its claws

**In play:** quit in the half second to second between the bug's grab and its first sip, and come back: the tadpole or small fish hangs on it
without moving, cannot be hurt, and is neither eaten nor freed until the bug hunts again, is hurt or dies. Rare.

**Where:** `S/animal/GiantWaterBugEntity.java:1689-1706` (the grab), `2097-2111` (the save), `546-568` (settling after a load).

**Proof:** the grab turns the catch's mind off and makes it unhurtable, and Minecraft saves both with the catch, which rides the bug (`Entity.java`
passengers, `Mob.java:443`). The bug writes its meal only when it is already feeding (2097). In the strike it is not, so on loading it settles as an idle bug; in
water `settleWhereItIs` sends it to its spot without letting go (on land it does, 560). Hanging and swimming (670-712) never look at what it holds.

**Tried to refute:** looked for a "holding while not feeding" check in the tick, as the otter and the crocodile have: none.

**Fix:** let go of any catch at the start of `settleWhereItIs`, in water too. No change to play.

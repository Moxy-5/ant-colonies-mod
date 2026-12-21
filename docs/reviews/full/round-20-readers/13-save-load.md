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

**When it does not happen:** the land has to be loaded still at 128 blocks, so with a view distance under about 9 chunks it is saved with its land instead; and in another dimension nothing is
removed. With 12 chunks it goes every time the player walks past.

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

### 3 (C, proven): a muddy player who quits and comes back sees clean arms for up to 20 to 40 seconds, then the mud jumps back

**In play:** wade through mud, quit with muddy arms and legs, open the world again: your own arms, your body in third person and your muddy footprints are
clean, though the game (and other players) still has you muddy. When the mud next dries or washes a step it is suddenly all there again.

**Where:** `framework/src/main/java/com/antcolonies/coat/MudCoat.java:44-46` (saved, not sent by itself), `set` (sends only on a change), `startTracking` (sends only to others);
drawn from the player's own copy in `S/client/SavannaMudClient.java:129-133`, `MudPlayerLayer.java:37`, `MudFootprints.java:57`.

**Proof:** the coat is kept with the player on the server. The two places that send it are a change, and another player beginning to see him; a player never "begins to see" himself
(`ServerEntity.java:243-244` runs for those tracking an entity, and `ChunkMap` leaves the entity's own player out). Nothing is sent at login (the one login hook, `SavannaSpawn.onLogIn`, is a message).
Dry mud changes every 400 ticks, wholly dry mud every 800.

**Tried to refute:** NeoForge can send such data by itself, but only when the type asks for it (`.sync`), and this one does not.

**Fix:** send the player his own coat when he logs in, comes back from death or changes dimension. No change to play.

## Sound

Checked and found right (where a list of saved fields was compared with the fields, each unsaved one was judged):
- **Flags left on:** no gravity is put right after a load for the fliers (R16-1), the bullfrog's climb (R10-8), the eagle and the vulture (they fly on), the moth, dragonfly, cicada and water bug. The warthog and
  the spider set "no physics" anew from their saved burrow, and a warthog saved half way in or out is put on its bed, or on top if its burrow is gone. The moth's "invisible" is not saved, so it cannot stay on.
- **Held prey:** the otter's, crocodile's and spider's catch, the lion on a buffalo's back, clasped frogs, the eagle's hare, the young in the tilapia's mouth and the crocodile's jaws, the crab's young. A player who quits in a crocodile's jaws is let go. A duet for two cut by a save leaves both free (the python's last seconds are R14-17).
- **Mother and young, herd and leader:** impala, buffalo and warthog find each other again by id or take the nearest; a buffalo whose mother is in unloaded land keeps her id. A gemsbok cow forgets her hidden calf if she ticks before its land has come in; I found no ordinary way for that to last, so it is not a finding.
- **A half dug spider burrow** goes on from its blocks and its clip; nothing is dug or dropped twice.
- **Books and queues:** the hive book, tree holes and tree book take in what is still waiting as a world closes, and are written once more. Everything in a hive's, a hole's and a tree's record is read back. The queues are emptied when the server stops.
- **Block entities:** acacia limb and trunk, doum, egg clutch: each field written and read, each change marked to be saved.
- **Weather and bees:** tumbleweeds, dust devils, bees and swarms are never saved, so none pile up. A swarm in land that stands still when the player quits is still lost: known, written in R15-6.
- **From one world to the next:** the lists kept for the whole game (server and client) are emptied or set anew; the client's air, sounds, dust and bees on a wall clear themselves when the world changes.
- **Animals laid with new land** are set before they are added (hippo, buffalo, lion, eagle, crocodile, spider). The impala's fawns are R14-12; the warthog's piglets have the same fault and are finding 2 of reader 5, so not counted here. A chopped tree left mid-fall is finding 3 of reader 11.
- **Never removed, never too many:** buffalo, lion, impala, warthog, hippo, eagle and spider stay for good. Warthog, gemsbok, buffalo, impala and frog births ask for room first; a young eagle that leaves is taken out, also across a save.
- **Too small to list:** the badger's fullness (at most 2 minutes) and the hunting insects' fullness are not saved.

## Not reached

- The hyena clan's, cheetah's, hippo's, monitor's and otter's own goals were read for what they save, not line by line for what a goal cut in the middle leaves behind; the same for a badger or a monitor saved half way up a tree (it may fall).
- `worldgen` lists were checked only for being emptied, not for what a crash (not a normal quit) loses.
- Whether lions and hippos can ever have young, and what limits it.
- That Minecraft removes nothing twice as a chunk unloads was taken from earlier rounds, not read again.
- Nothing was run in the game; all of it is from reading.

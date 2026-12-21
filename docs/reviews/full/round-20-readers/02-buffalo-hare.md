# Round 20, reader 2: the buffalo and the scrub hare

Read whole: `BuffaloEntity`, `BuffaloGoals`, `ScrubHareEntity`, `ScrubHareGoals`, `Anger`, `HomeGroup`, `HeavyTurn`, `Wariness`, `WarnMemory`,
`Grazing`, `SwimOutGoal`, `Trip`, `Shore`, `RemainsEntity`, the framework's `AnimalLife`, `LifeNumbers`, `RoomToBreed`, `AnimalLives`, `HasLife`,
`Carried`, `HitChain`, `BodyPart`, `Attention`, `TrueFloors`, `block/bone/*`, the two models and renderers, their loot, life, spawn, tag and language files,
the plans `buffalo.md` and `scrub-hare-game.md`. In part: `BuffaloHerds` (all but its constants), `LionHunt`, `EagleMind` (the catch), `CrocodileEntity` (the hold), `MoveRider`, `lion-hunt.md`, `babies-and-life-roundup.md`.
Nothing was run in the game: every finding is from reading.

Findings 1 and 2 meet findings 7 and 8 of `14-unreachable.md` (found apart from each other). Finding 1 adds a case that file does not have.

### 1 (B, proven): a buffalo taken far from its pan stands like a statue for good
**In play:** lead a buffalo away to a pen at your base. Once its pan is far enough away not to be loaded, it never grazes, drinks or lies down
again, day or night. It still warns, charges and runs. A smaller form: fenced in near its pan, it stands for the rest of that part of the day.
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

### 2 (C, proven): a calf goes straight at its mother and never round anything
**In play:** put a fence or a wall between a calf and its mother, or let her stand behind a 2-high ledge or a wide trunk: the calf walks on the
spot with its face against it for as long as she stays there, even with an open way round. If she is penned and it is not, that is until it grows up.
**Where:** `BuffaloGoals.java:880-888`.
**Proof:**
1. Its spot is at her side. More than 10 blocks from it, it takes a route (880-884).
2. Within 10 blocks any route is dropped (886) and it is steered in a straight line (887), every tick.
3. Nothing there notices that it is not getting nearer, and there is no time limit. A route round a wall that comes within 10 blocks of her is dropped too, and it goes back to the wall.

Needs something in the way within 10 blocks, so in open country it is seldom seen; at a fence it is every time.
**Tried to refute:** a 1-block step is jumped, and at a slant it slides along the wall and may get free. It frees itself when she walks on. The rescue at `BuffaloEntity.java:969` only works for a calf stuck inside blocks, not against them.
**Fix:** take the route whenever it has bumped into something for a moment (as `Trip` does), and go straight only for the last 3 blocks or so. Does not change how it plays.

### 3 (C, proven): a herd that loses its bull never has calves again
**In play:** the bull is killed, by you or by lions. The cows live on but no calf is ever born, and the herd only gets smaller. New buffalo come only with new land.
**Where:** `BuffaloEntity.java:1035-1044` (breeding), `BuffaloGoals.java:1128-1131` (who charges).
**Proof:**
1. A cow breeds only with a grown bull of her own herd within 16 blocks (1038-1044).
2. A herd is laid with one bull, and no other bull ever joins: a herd is the buffalo with the same home, and homes never change.
3. The bull answers the call whenever any mate is hurt (1128-1131), while the cows bunch, so he is the one most often in a fight.
4. Buffalo are never spawned again in land already made.

Only a male calf already born, or one a cow is already carrying, can take his place.
**Tried to refute:** the plan does not say that a herd without a bull should die out. The same kind of fault was taken as real for another animal (R14-13, C).
**Fix:** let a cow with no bull in her herd breed with a grown bull of any herd within reach, or let the oldest bull of a neighbouring herd move in. This changes play a little: herds last.

### 4 (C, likely): a buffalo or lion in deep water can stay there, bobbing at a bank one block too high
**In play:** it falls into a dug pool, or a river bend with a raised bank. It swims to the nearest bank, pushes against it and bobs there, though there is a low bank a few blocks along.
**Where:** `savanna/src/main/java/com/antcolonies/savanna/animal/SwimOutGoal.java:85-88`, `:93-117`.
**Proof:**
1. It picks the nearest dry ground, up to 3 blocks over its feet (106), and looks again each second from where it is (71-74), so against the bank it picks the same one.
2. Against the bank it is pushed up at 0.3 blocks a tick (85-88). The push stops counting once it is out of the water.
3. By my sums its feet get about 0.2 to 0.4 blocks short of the top of a bank one block higher than level with the water, and the game's own step up works only from the ground.

Not settled: the sums in step 3 were not tried in the game. Rare: the mod's pans, and most of its river banks, are cut level with the water, and there it gets out.
**Tried to refute:** `RiverBankFeature` leaves a high bank alone, so such banks do exist. If the low bank is the nearest one, it gets out.
**Fix:** prefer a bank level with the water, and take a higher one only if there is none in reach; or pass over a bank it has pushed against for 5 seconds. Does not change how it plays.

## Sound
- The hare's goals no longer hold the "jump" flag, so R14-2 is fixed for it; the buffalo's never did. Both can swim.
- Buffalo cannot run away in number: at most 7 within 48 blocks, with calves being carried counted. Growing up keeps a calf's share of health.
- Home, herd, mother, age, carried calf, the hare's form and its state in the eagle's grip are saved and read back.
- A buffalo let go by lions gets up again; a lion's hold ends by itself when the lion is gone. Every one-off clip leads back to standing or lying.
- A hare taken by the eagle: carried, eaten or let go without being left hanging. The carcass rots away in 2 days. Bone blocks, loot, names, eggs and the hare's spawning are all in place.

## Not reached
- `LionHunt` lines 800-1080 (reader 1 has the lion), most of `EagleMind` and `CrocodileEntity`, the first part and the end of `MoveRider`, `StandTilt`, `DrawnGround`.
- The clip and model files themselves (how the motion looks) were not judged, only that the names the code asks for exist.
- An orphan calf with no cow left stands still for good: already written down in `docs/plans/babies-and-life-roundup.md:84`, so not counted.

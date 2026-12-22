# Round 22, reader 7: the insect's body and its fights

Read by reading only; nothing was built, run or tested.

**Read whole** (F = `framework/src/main/java/com/antcolonies`, S = `savanna/src/main/java/com/antcolonies/savanna`):
`F/entity/`: AbstractAntEntity, AntCorpseEntity, AntEggEntity, AntLarvaEntity, Clamp, ColonyBorn, FedByNurses, LostLegEntity, SwellingQueen, WorkerHunger, Wounds. `F/entity/load/`: CarriedLoad, FrameworkLoads, LoadKind. `F/fight/`: Fights, FightDiary, HeldCells, NestDefence, Pain, FightNumbers (the first lines of a few of these, imports, skipped). `F/mixin/SurfaceAsideMixin`, `F/coat/MudCoat`, `F/animal/PlayersOwn`. `F/entity/body/`: LostLegs, BodySizes, AntAnimationController. `F/entity/goal/`: FightGoal, RescueGoal, ClampCareGoal, WoundCareGoal (without imports and class comments). `F/client/`: AntRenderer, InsectModel, CarriedLoadLayer, ClampedHeadLayer, YoungPaleLayer, LostLegRenderer, AntCorpseRenderer, AntEggRenderer, AntLarvaRenderer, LoadLooks, BodyLanguage, StingPainOverlay. `F/ModEvents` (from line 40).

**Read in part:** `F/fight/DefenceNumbers` (its middle, the file's field list, only partly), `F/colony/Population` (40-860), `F/colony/AwayLife` (60-560), `F/colony/Strays` (25-106), `F/nav/AntNavigator` (380-470, 600-690), `F/watch/Labels` (60-115), `S/entity/MatabeleEntity` (95-620), `S/entity/MatabeleLoads` (20-79), `S/entity/TermiteSoldierEntity` (60-420), `S/entity/TermiteWorkerEntity` (95-253), `S/colony/Soldiers` (571-616), parts of the two species files, `docs/reviews/full/round-03-insect-body.md` (in part), and in Minecraft's own code `NameTagItem`, `Leashable`, `Mob`, `Entity` where a finding needs them.

### 1 (C, proven): an ant or termite the player named with a name tag, or put on a lead, vanishes into the colony's numbers, and the name, the tag and the lead are lost

**In play:** The player names an ant with a name tag (or ties a termite to a fence), walks more than about 80 blocks away for a couple of minutes and comes back. The named ant is gone. No body, no message; the nest has a nameless ant instead, and the tag or lead is used up. Near the nest it can also happen, more rarely, when the colony has more real insects than it wants and the named one is out of sight.

**Where:** `F/entity/AbstractAntEntity.java:572-586` (`mayGoIntoNest`, `staysABody`), `F/colony/AwayLife.java:294` and `:327-342`, `F/colony/AwayLife.java:542-558`, `F/colony/Population.java:639-674` and `:729-756`.

**Proof:**
- A name tag works on every living thing: `NameTagItem` sets the name and "never despawn", and uses the tag up. A lead works on every mob that is not a monster (`Mob.canBeLeashed`). The insects override neither.
- `staysABody` keeps an insect real only while it is stung, held in jaws, has an open wound, or for a set time. `mayGoIntoNest` adds loads, riding and clamps. Neither asks about a name or a lead.
- Player away: once no watcher has been near for the grace minute, `AwayLife.foldLoaded` goes over every loaded insect of the colony, asks only `frozenOf` (which asks `staysABody`) and whether a player can see it, counts it in and calls `discard()`. Land unloading does the same through `freeze`, `foldIn` and `cameBack`.
- What is written down is caste, age, load, last meal and lost legs. `comeOut` makes a brand-new insect with no name.
- `discard()` drops nothing: Minecraft drops a lead from the mob's own tick or a player's click, and the removed mob gets no more ticks.
- So after any longer trip away it happens every time, to every named or tied member of a colony.

**Tried to refute:** Only `HiddenTrips.java:186` asks about a lead (a tied termite takes no hidden trip); nothing on the paths above does. The mod already has a rule for "the player's own" (`F/animal/PlayersOwn.java`), but only the hunters ask it. No plan or design note says named ants may go. The queen and king have no caste for the numbers and keep their names. It is not in the open list; R20-57 (bees) and R21-39 (tadpoles) are the same fault in other animals, both graded C, so this one is too.

**Fix:** `staysABody` also says yes for an insect that is the player's own (`PlayersOwn.is(this)`), leaving out the test bench's labels (`Labels.isLabelled`), which are names too. That covers all the paths at once. It changes play a little: a named or tied ant stays a real insect while its colony is far away (it stands in loaded land and ages and hungers as real ones do).

**For Astra:** yes (only if the check is put in `Population` or `AwayLife` instead)

### 2 (C, proven): a Matabele with a termite's jaws locked on its leg is whole again after the player walks away (R3-38 fixed by half)

**In play:** After a raid an ant limps home with a termite soldier, or its dead head, locked on its leg. The player goes more than about 80 blocks away for a couple of minutes, before nestmates have taken it off, and comes back: the ant has nothing on its leg and walks at full speed. Nestmates never had to bite it off, and the leg that care would sometimes cost is never lost.

**Where:** `F/entity/AbstractAntEntity.java:572-586`, `F/colony/AwayLife.java:294`.

**Proof:**
- `mayGoIntoNest` asks `!clamp.isOn() && clampingOn == null`, so near a player a clamped ant stays real. `staysABody` does not ask either.
- `AwayLife.frozenOf:294` (player far, land unloading, stray) asks only `staysABody`. The clamped ant is therefore written down as a plain adult and discarded.
- `Frozen` keeps its lost legs but has no place for a clamp, and `comeOut` makes a new ant with none.
- R3-38's fix says a foe's jaws on it keep it a body. That holds for the pinning grip (`pinnedBy`), not for a clamp.
- It happens to every clamped ant that is still clamped when its colony goes far. An ant that also has an open wound is spared, as the wound keeps it real.

**Tried to refute:** The clamp is saved with the body (`Clamp.save`), so land that unloads for less than a minute loses nothing. A care job (`ClampCareGoal`) may have cleared it first, but only for an ant already at rest in the nest. The other half, the living soldier vanishing off the leg, is R6-4 and already open; this is the ant's side only.

**Fix:** move the two clamp questions from `mayGoIntoNest` into `staysABody` (`mayGoIntoNest` asks `staysABody` anyway). This also settles R6-4 for this path. No other change to play.

**For Astra:** yes (it touches how a clamped termite soldier folds)

## Sound

- **Carrying a hurt mate:** carrier and rider are matched every tick, so when either dies, is hit or leaves the world the other is let go. A fight can push the carrying aside; the carrier takes it up again. Eating cannot: it needs empty jaws.
- **What a dying carrier holds:** an egg, a dead mate, nurse food, a seed and stung termites each go where they should. The drop asks for the colony's nurse food without checking it is there, but both species have one, so it cannot crash today.
- **Loads folding into numbers:** eggs, seeds, nurse food, bodies and the Matabele's stung termites are counted in; a meal in the jaws is eaten first.
- **Jaws and grips:** a grip ends when the holder dies, unloads or turns away. A clamp whose holder left the world ends after 100 ticks; a holder that dies leaves its head.
- **Fights with no end:** a chase ends after 200 goal ticks without a blow and that foe is left alone a while; the foe search is once a second (R3-10 holds).
- **The nest's defence against a player:** creative and spectator players, dying, logging off, jumping about and two players at once were all walked through.
- **Synced data:** the fields are set each tick but only sent when they change; nothing changes the carried item in place.
- **Fixes of round 3 checked again and right:** R3-10, R3-11, R3-18, R3-32, R3-35, R3-37, R3-39, and R3-38 for lost legs, venom, wounds and grips.
- **Drawing:** hidden legs, carried loads, the clamped head, the young's pale coat, eggs, larvae, bodies and lost legs: nothing new (R4-4 and R4-7 are known).
- **Mud coat and the mixin:** nothing found.

## Not reached

- The cost per ant per tick was judged by reading only, not measured.
- `F/client/BodyPlans`, `PoseMemory` and `BoneMeshRenderer`, which the insect's drawing leans on, were not read.
- The Matabele queen's own class, and the termite and Matabele classes beyond the parts named above.
- Not all of round 3's fixed findings were checked again, only the ones named under Sound.
- In the numbers code (`Population`, `AwayLife`) only the paths an insect's body takes in and out.

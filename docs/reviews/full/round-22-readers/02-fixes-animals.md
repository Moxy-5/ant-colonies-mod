# Round 22, reader 2: the animal changes since round 21

Read whole: every change `05c180ee7..HEAD` in `framework/.../animal`, `framework/.../entity`, `framework/.../colony/WorldDays.java` and `savanna/.../savanna/animal`, but for the elephant's own two files and the python's hunt; the changes in `animal_life/snail.json`, `block_moves`, `duets/lion_cub.json`, `body_plans` (buffalo, lion_cub, index), `en_us.json` and the new `aquatic` and `arthropod` lists. Of `spots` only the start of each file; of the clip files only the lengths of the new climbs and the buffalo's `mouth_grass`.
Read whole as files: `PlayersOwn`, `TrueFloors`, `SeekMateGoal`, `GuardPlaceGoal`, `WorldDays`, `RailedSnake` (its tick), `LandShares`.
Read in part (the changed methods, the code round them and what calls them): `CrocodileEntity`, `CrocodileBreeding`, `HippoEntity`, `LionEntity`, `LionGoals`, `BuffaloEntity`, `BuffaloGoals`, `ImpalaEntity`, `ImpalaGoals`, `ImpalaRams`, `OtterEntity`, `MonitorEntity`, `TilapiaEntity`, `CatfishEntity`, `DistichodusEntity`, `TadpoleEntity`, `ScrubHareEntity`, `VultureEntity`, `VultureGoals`, `VultureFlight`, `EagleMind`, `WarthogDen`, `WarthogEntity`, `WarthogBirths`, `WarthogBurrow`, `HoverFlight`, `DragonflyEntity`, `HuntTilapiaGoal`, `BullSharkEntity`, `HoneyBadgerGoals`, `HoneyBadgerEntity`, `MoveRider`, `SnakeRail`, `AnimalLife`, `SavannaEvents`, `EagleNestBlock`, the changes in `CrocodileNestBlock` and in the buffalo, lion and otter renderers.

### 1 (C, proven): a grown crocodile still eats a young crocodile the player has named or has on a lead
**In play:** the player names a hatchling at the river with a name tag (or leads it along the bank). When a grown crocodile other than its mother is hungry and the little one is in the water, it takes it and swallows it whole, name and all. Every other animal with a name is now left alone.
**Where:** `savanna/src/main/java/com/antcolonies/savanna/animal/CrocodileEntity.java:2712-2715`; the rule that is missed: `:2722`
**Proof:**
1. R21-11's status says there is "one shared rule for the player's own, `PlayersOwn`, which every hunter asks".
2. `isPrey` asks it for the tadpole (2702), the fish (2720, through `isFish`), the frog (2710) and for all land prey (2722).
3. But for a young crocodile the method returns earlier, at 2714: young, not its own mother's, in the water. No name, no lead is asked.
4. The hunt picks its prey with this method (2089) and small prey is swallowed: the little one is removed.
**Tried to refute:** the mother drives others off, but she is not there for a hatchling led away or grown past her care; nothing later in the hunt asks for a name. `docs/OPEN-BUGS.md` has the same gap for the python (R20-50, done) and the otter, monitor and crab (R21-36, done), none for this one.
**Fix:** `&& !PlayersOwn.is(young)` on line 2714. Only the player's own animals notice it.

### 2 (C, proven): a hippo still sinks out of sight under a player in a boat, again and again (R21-8 is fixed for swimmers only)
**In play:** the player rows a boat over a hippo pool four or more blocks deep, the usual way to go down a river. The hippo yawns at them, then drops to the river bed below the boat, runs about there for up to 12 seconds, harmless, rests, and does it again. A hippo shot from a boat over deep water answers the same way, so it can be shot dead with no answer.
**Where:** `savanna/src/main/java/com/antcolonies/savanna/animal/HippoEntity.java:1549` (when it swims at them), `:724-729` (it swims, else it sinks), `:361` (its jaws' reach)
**Proof:**
1. The search for a player to warn and charge (`TerritoryGoal.canUse`) leaves out only creative and spectator players; one in a boat is charged as any other.
2. The new swimming charge is on only when `target.isInWater()`. For anyone sitting in a boat that floats, Minecraft sets that to no (`Entity.updateInWaterStateAndDoWaterCurrentPushing`, 1285-1287).
3. So `swimsAt` stays empty, and line 729 pushes the charging hippo down each tick to the bed: exactly the picture of R21-8.
**Tried to refute:** in shallow water its jaws do reach the boat's rider from the bed. Round 9 noted that boats are never attacked, but not as a decision, and the user's call of 2026-11-26 (R9-24) was that a hippo hit from a boat "charges".
**Fix:** let it swim at one in a boat too: `target.isInWater() || target.getVehicle() instanceof Boat`. That makes boats over hippo pools dangerous, which changes play (it is what hippos are known for). The other way: no charge at one in a boat over deep water, only the yawn.

## Sound
- **The player's own (`PlayersOwn`)**: asked in all 12 places that pick live prey: crocodile (but for finding 1), catfish, bull shark (through the crocodile's fish rule), otter, monitor, crab, bullfrog, water bug, cheetah, eagle, python and baboon spider, and the lion's pick too. The honey badger asks only for a name, which is enough for insects. Hyena and vulture eat only what is dead.
- **Crocodile**: letting go on a teleport, pearl or change of mode, while sneaking still does not free; the mother guarding the empty pit till her young are in the water; the pair courting side by side; making off once the hunt has ended.
- **Hippo**: the charge's number works out at about 5 blocks a second in water; swimming at one in deep water, and the change to walking where it gets shallow; no wear by a step.
- **Buffalo and lion**: the climb with a glance runs on the plain climb's clock and path; chewing ends by itself, and its grass lies hidden inside the jaw in every other clip; the cub's hurried leap; lions giving way to an elephant, and going back to what they did.
- **Impala, gemsbok, warthog**: the ram's own home in a pen, the visit given up, the half second between a cornered gemsbok's ways, the stop at a fence on the way out of the burrow, older piglets given a new bed.
- **Fish and tadpole**: eggs through the bucket, kept young, the leap only over water, the catfish's push (it settles, it does not swing on), a kept tadpole's froglet.
- **Eagle, vulture, hare, otter**: the lost perch, bites counted without rot, the rest under a roof, the hare that falls with the nest, the otter's saved home.
- **Shared**: the clock set back inside a tick, the turn that began unseen, the python's line kept as it grows (a track too short is drawn straight on), the box measured at loading, the lands' shares.

## Not reached
- How anything looks in the game: the catfish at the female's tail, the new climbs, the chewing. Only the code and a few numbers in the clips were read.
- Whether a flier turning more slowly at a dart's speed (`HoverFlight.STEER_MOST`) clips the corner of a block: not worked out, only that it arrives.
- A hunter already after an animal when the player names or leads it: whether each hunt asks again was not followed.
- The files of `spots` past their first lines (numbers written by a script).

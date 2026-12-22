# Round 22, reader 9: what earlier animal readers did not reach (2026-12-21)

S = `savanna/src/main/java/com/antcolonies/savanna`, F = `framework/src/main/java/com/antcolonies`. By reading only, nothing was run.

**Read whole (all in `S/animal/`):** `LionGoals`, `LeopardTortoiseEntity`, `HoneyBadgerGoals`, `SpottedHyenaGoals`, `CheetahGoals`, `RockPythonMind`, `SpiderHunt`, `SpiderDig`, `SpiderDigging`, `AngryBeeSwarm`, `BeeSwarm`, `BullfrogMoveControl`, `HeldCatch`, `Holds`, `Anger`, `WarnMemory`, `Wariness`, `AirGulpGoal`, `BarbFeedGoal`, `CrabThreatGoal`, `TilapiaFryGoal`; `S/worldgen/PodSites`, `S/worldgen/RiverSites`; `F/animal/HitChain`, `F/entity/body/Placement`.
**Read in part:** `S/animal/`: `BuffaloGoals` 983-1735, `BuffaloEntity` 160-1513, `LionEntity` 200-330 and 860-1010, `HoneyBadgerEntity`, `SpottedHyenaEntity`, `CheetahEntity` and `GiantWaterBugEntity` (all but their imports), `KingBaboonSpiderEntity` 300-540 and 1235-1300, `PreyInsect` 395-560, `SmallCreature` 690-960, `CrocodileEntity` 725-860, 960-1005 and 2195-2790, `ImpalaEntity` 593-618, 700-960 and 1130-1480, `ImpalaGoals`, `WarthogGoals`, `WarthogDen` and `ScrubHareGoals` (where they ask whether the animal has its own mind), `WarthogEntity` 137-139 and 830-853, `ScrubHareEntity` 690-850, `BullfrogEntity` 195-480, `OtterEntity` 575-650, 855-885, 1036-1050, 1120-1250 and 1840-1995, `TilapiaEntity` 548-625, `HippoEntity` 350-366 and 836-852, `EagleMind` 1278-1300; `S/bee/HiveDefence` 40-460; `F/entity/body/Duets` (its `Player`), `F/animal/PlayersOwn`; `S/registry/SavannaEntities` (sizes).

### 1 (B, proven): buffalo, lions, hippos and warthogs strike a player through the wall of a house
**In play:** hit a buffalo (or walk too near), run home and shut the door. The buffalo gallops to the outside of your wall and butts. If you stand within about a block of the wall inside, the hit lands through solid stone: 4 hearts, and you are thrown across the room. A lion's paw, a hippo's bite and a warthog's tusks do the same.
**Where:** `S/animal/BuffaloGoals.java:1522, 1536, 1543, 1572, 1589-1590`; `S/animal/BuffaloEntity.java:893-901`; `S/animal/LionGoals.java:1834, 1868, 1937, 1941-1942`; `S/animal/LionEntity.java:933-940`; `S/animal/HippoEntity.java:354-364, 843-849`; `S/animal/WarthogEntity.java:832-852`; `S/animal/WarthogGoals.java:375`
**Proof:**
- Buffalo: its own box is 1.6 wide (`S/registry/SavannaEntities.java:234`), so against a wall its middle is 0.8 from the stone. Its head's box reaches 2.55 ahead of its middle, which is 1.75 past its own box: through a wall one block thick and 0.75 into the room. The butt starts when that head box, made 0.2 bigger, meets the player's box (`BuffaloGoals.java:1543, 1572`), and lands when the box made 0.35 bigger meets it (`:1589-1590`). Then `hitLands` does 8 damage and the toss (`BuffaloEntity.java:893-901`).
- Lion: the same shape (`LionGoals.java:1868, 1937, 1941`). A lioness's head box ends about 0.3 inside the room, plus 0.25 to start and 0.45 to land.
- Hippo: its jaws close 2.3 ahead of its middle, 1.35 past its box, and take whatever is within 0.9 of that point (`HippoEntity.java:354-364`): 10 damage.
- Warthog: only the distance is asked (2.6 blocks from its middle to the player's near side, `WarthogEntity.java:842`), so the least of the four.
- None of the four asks whether anything stands between. A search for `hasLineOfSight` in the animals' code finds only the python, the badger, the bullfrog, the tilapia hunt and the elephant's first notice.
**Tried to refute:** Minecraft's own attack does ask (`MeleeAttackGoal.canPerformAttack`, line 167), but these animals have their own strikes and do not use it. R20-52 was the same fault in the python and the badger and was put right for those two only. The animal does come to the wall: a route that cannot reach you is still walked to its nearest point, and the buffalo keeps at it for 8 seconds after it was last hurt. A wall two blocks thick stops all but the hippo's longest reach; standing in the middle of the room is safe too.
**Fix:** ask `hasLineOfSight(target)` when the strike would start and again when it lands, as the python and the badger do now. No change in the open; over a fence their eyes still see you.

### 2 (C, proven): a tilapia scooped out of an otter's jaws or a water bug's claws is frozen for good and cannot be killed
**In play:** an otter comes up with a tilapia crosswise in its mouth (or a giant water bug sits sucking a small one). Right-click the fish with a water bucket: you get a tilapia bucket. Empty it into your pond and the fish hangs dead still for ever. It never swims, eats or breeds, no sword hurts it, and it never goes away. Scooping it up again does not help.
**Where:** `S/animal/OtterEntity.java:1171-1174`; `S/animal/GiantWaterBugEntity.java:1699-1702`; `S/animal/TilapiaEntity.java:594-604`
**Proof:**
- The otter's and the bug's `grab` switch the prey's will off (`setNoAi(true)`) and make it unhurtable (`setInvulnerable(true)`) while it is held.
- The held fish can still be clicked: it sits 1.31 blocks ahead of the otter's middle, in front of the otter's own box (`OtterEntity.java:236, 1236-1239`), and the tilapia keeps Minecraft's bucket click (`AbstractFish.java:133-134`; unlike the barb and the others, which refuse it).
- `TilapiaEntity.saveToBucketTag` first calls Minecraft's, which writes `NoAI` and `Invulnerable` into the bucket when they are set (`Bucketable.saveDefaultDataToBucketTag`), and letting it out sets both again (`loadDefaultDataFromBucketTag`).
- Only the holder's `release` or `letGo` ever clears the two, and the fish has no holder now. A fish from a bucket never despawns (`AbstractFish.java:46-52`), and hunters leave it alone as the player's own.
**Tried to refute:** the otter does not run from a player who only comes near (only from a hurt or a danger), and it carries its catch to the bank and eats it there, so there is time. The bug does not keep watch while it feeds (`feeding` never calls `watch`), and takes tilapia up to 0.35 long, so young ones. Nothing in `TilapiaEntity` sets the two back. In creative mode a hit does remove it.
**Fix:** in `TilapiaEntity.mobInteract`, refuse the bucket while the fish rides something (as the barb always does). It changes play only for a fish in a hunter's hold.

## Sound

- The buffalo's temper: every stage has an end or a time limit, and each is left cleanly when it is cut short.
- The order of the lion's goals: float, out of the water, way for the elephant, temper, hunt and cubs' play, its day. Each leaves the lion free for the next.
- The leopard tortoise, the honey badger, the hyena and the cheetah, whole. Their block moves start only when calm on a route, and stop when they are hurt or do something else.
- The spider's two-body hunt: it ends on the same tick for both, and the prey is freed or dies when the spider is hurt, killed, unloaded or loaded again. The water bug does not use the shared duets: its prey rides it, and is let go right on a fright, a death and a load in mid-strike.
- An impala, warthog, hare or buffalo calf in a crocodile's jaws: its own mind is off, all its goals ask for that, and it comes back whatever ends the hold (torn loose, the crocodile dead, a load). A calf that grew up in the very minute it was held would keep its mind off; too rare for a finding. The "led" mark is otherwise only for tests and films.
- `BullfrogEntity.bankAhead` (the doubt of round 21): the climb starts as soon as its nose is over the bank's edge, so it ends about half a block onto the bank, its body clear of a wall one block further on. Only a climb slantwise past a corner could brush a wall, and it hops out of it.
- `RiverSites` and `PodSites`: the same sites whichever land is made first, always an end to the search, nothing kept from one world to the next.
- The python's day, warnings and flight; the spider's digging, spoiled or not; both bee swarms and what the hive does when a swarm is lost with its land.
- An eagle does not come down in water for a hare: it takes only a grazing one.

## Not reached

- `S/client/FlySwarm`, `BullfrogRenderer` after 260, `RemainsRenderer`.
- `CicadaEntity`, `FieldCricketEntity`, `ArmoredGroundCricketEntity` and the small song classes.
- Animals through a portal, in boats and in minecarts; water poured into a warthog's or spider's burrow or over hidden young; a badger or monitor saved half way up a tree.
- An eagle or vulture knocked into deep water by a player.
- Left out as too small: a honey badger snarls at a player standing still within 3 blocks behind a wall, for as long as they stand there.
- Nothing was run: how often a player stands near enough to the wall for finding 1 is a guess.

# Round 21: the slow read of what round 20 left out (2026-12-21)

The user, playing meanwhile: "how many different parts of the projects code can 15 sub agents review thorougly lets not rush it
I wanna really catch bugs". 15 readers, reading only: today's fixes (2), the river animals (4), the eagle and vulture, the shared
body, new land and trees (3), plants and blocks, items and data, drawing and sound, lag and two players. Their own files, with
what each found sound and did not reach: `round-21-readers/`. The lead checked both grade A findings against the code (real); the B and C findings stand as
the readers traced them. Two findings came twice and are listed once.

S = `savanna/src/main/java/com/antcolonies/savanna`, F = `framework/src/main/java/com/antcolonies`.

### R21-1 (A, proven): In a world whose clock was once set back, every living tree is marked dead for good the first time it is opened with today's fixes

**Status (2026-12-21): fixed (bb92f858b): only a dead tree's day of death is moved; test `TreeDaysTest`.**

**In play (2026-12-21):** A. in just the worlds the new day count was made for (someone once typed `/time set day` after some days), opening the world stops all its standing trees: they stay green and look normal, but never grow, age, shed sticks and branches, catch fire, or die again; bone meal does nothing to them; and because "how full is this wood" counts living trees only, new seedlings keep coming up between them as if the wood were empty. It is written into the save, so it never heals (before the fix the trees did live on once the old day came round again).
**Where:** `S/tree/Forest.java:439-449` (`backTo`), with `:133-135` (`ALIVE`), `:284-290` (`living`, `dead`), `:627-629`, `:951`.
**Proof:** a living tree's day of death is the marker `ALIVE = Long.MIN_VALUE` (:133). `backTo` runs once after each load (:2005 sets `justLoaded`, :627-629 calls it) and for each tree whose `lastDay` is past today (every tree, in a world set back from day 30 to day 1) does `if (t.died != DIED_UNKNOWN) t.died -= by` (:446-447). That leaves out only the other marker, not `ALIVE`. `Long.MIN_VALUE - 29` wraps round to an immense positive number. From then on `died == ALIVE` is false: `living()` false, `dead()` true (:284-290). Its days dead come out hugely negative, so `TreeLife.deadStage` (:251) answers LIVING and it goes on looking alive, while the day loop skips it (`if (t.dead() || t.stays())`, :951), and fire, lightning, bone meal, holes and crowding all ask `living()`. `setDirty()` saves it. Each tree in the book, each such world, the first opening.
**Tried to refute:** is `lastDay > today` never true, as the days are now counted on? The count starts at Minecraft's own when the world has no day book yet (`WorldDays.aheadAt`, `last == MIN_VALUE` adds nothing), so an old world set back earlier starts below its trees' days; that is the very case the method's own comment names. The marker for rot (`HeartRot.NONE`) is guarded there; `ALIVE` was forgotten.
**Fix:** shift the day only for a dead tree: `if (t.dead() && t.died != DIED_UNKNOWN)`. Play changes only back to what was meant. No world has run it yet, so nothing needs repair if it is mended before the merge.

(Reader's file 02 no. 1.)

### R21-2 (A, for what it does, but very rare; the way there proven, the odds not measured): making a new-land nest mother can crash the world

**Status (2026-12-21): fixed (b74dc3425): she rolls her own dice.**

**In play (2026-12-21):** A. you travel along a river through new land and the game crashes with "Accessing LegacyRandomSource from multiple threads" (or "Exception generating new chunk"). Most players will never meet it: it takes two threads in the same few billionths of a second, once for each mother made (about one per 300 blocks of new river).
**Where:** `S/animal/CrocodileEntity.java:325`; `S/worldgen/CrocodileNestFeature.java:157`.
**Proof:** 1. New land's nests are laid in the decoration step, which runs on the world-making threads (`ChunkMap.runGenerationTask` hands it to the worldgen mailbox, `ChunkStatusTasks.generateFeatures`). 2. At half the nests the feature makes a mother with `create(level.getLevel())` (`:157`). 3. Her constructor rolls
`level.random.nextInt(1200)` (`:325`): the live world's own dice, not hers. 4. Those dice are not made for two threads (`Level.java:107`, `RandomSource.create()`): when two threads roll at once, `LegacyRandomSource.next` throws. 5. The game's own thread rolls the same dice all the time (mob spawning, weather, random ticks). 6. The throw lands on either thread; both end in a crash report.
**Tried to refute:** the rest of her making uses her own dice or the region's (`AnimalLife` rolls with `mob.getRandom()`). I searched the other animals placed by new land (hippo, buffalo, lion, warthog, impala): none rolls `level.random` in its constructor. The fish, the bullfrog and the shark do, but they are never made by new land.
**Fix:** `sunIn = random.nextInt(1200)` (her own dice). One word; nothing changes in play.

(Reader's file 03 no. 4.)

### R21-3 (B, proven): in a pen, a grown young impala ram is now driven off by the herd ram again and again, all day

**Status (2026-12-21): fixed (e9350b22f): a grown ram no longer joins a herd that has a ram; he makes his own home where he stands (test `ImpalaTests.aPennedSonMakesHisOwnHome`).**

**In play (2026-12-21):** B. you keep impala in a pen (or a herd lives where a river or cliff stops him). A ram born there grows up. The herd ram chases him off, he trots or gallops to the fence, stands there half a minute or more, then the herd ram comes for him again, and so on every one to three minutes by day. The herd ram hardly grazes either. Before the fix he was driven off once and then left alone.
**Where:** `S/animal/ImpalaEntity.java:1155-1172` (`settleHere`), `S/animal/ImpalaRams.java:389-390`, `:252`, `:590-598`, `:606-637`; `S/animal/ImpalaGoals.java` `onHome`.
**Proof:**
1. The herd ram sees off any grown ram within 16 blocks of him or his ewes. "Kept away today" protects a ram only when his home is another one: `o.keepAwayDay == today && !mine` (390, the same at 252).
2. Driven off, a son gets a home of his own 64 to 96 blocks away (`setUpAlone`). While that is his home he is not `mine`, so he has peace for the rest of the day.
3. New (R20-10): behind a fence, after 30 legs that bring him no nearer, `settleHere` runs. He has no mates of his new home, so it looks for a `host`: any impala within 32 blocks whose home is within 48 of him. In the pen that is the herd that drove him out, and he takes its home back.
4. Now he is `mine` again, so step 1 no longer spares him. The ram's next look (every 10 ticks) picks him, and it starts over. A leg takes 1 second or a few, so 30 of them are about half a minute to two minutes. `staysUntil` (3 days) is set, but only `leaveForBachelors` and `callRam` ask it; `rival`, `chase` and `setUpAlone` do not.
**Tried to refute:** it stops at night and while the ram is wary of something. In a big pen he could keep over 16 blocks from every ewe, but as one of the herd again he walks back to the leader's side. Nothing else ends it. R20-10's own text names this very pen.
**Fix:** in `rival`, pass over a ram of the same home while `o.day() < o.staysUntil` (he found no way out). They then live together in the pen, and he is driven off once every 3 days.

(Reader's file 01 no. 1.)

### R21-4 (B, proven): a mother who has just dug out her young runs away from anyone standing within 6 blocks, and never carries them to the water

**Status (2026-12-21): fixed (afef2ca32): fetching her young she stands her ground.**

**In play (2026-12-21):** B. you stand by a crocodile's nest to watch it hatch (in creative, where she does not see you off; or in survival a few blocks outside the 5 she
guards). She guards it boldly, digs it open, the hatchlings crawl out, and at that moment she bolts into the water. Five seconds later she comes out, sees you, bolts again, and so on.
After a minute the hatchlings give up on her and go to the water alone: no carrying in the mouth, no nursery, nobody guarding them. It spoils the very scene a player waits four days for.
**Where:** `S/animal/CrocodileBreeding.java:401-407`; `S/animal/CrocodileEntity.java:508-516`, `:959-960`, `:1136-1147`, `:1062-1066`; `CrocodileBreeding.java:257`, `:303`.
**Proof:** 1. What keeps a mother from fleeing a player is only `guardPlace() == null` in the fright check (`CrocodileEntity:959`). 2. When the nest is dug open the mother goal sets `nestAt = null` (`CrocodileBreeding:404`) and
goes on to fetch the young (`:406`). 3. `guardPlace` answers her nest or her nursery (`CrocodileEntity:512-515`); the nursery is only made at her first delivery (`CrocodileBreeding:494-497`). So from the hatching to the first delivery it answers "nothing".
4. She is on land then, so within half a second `playerTooNear` (6 blocks, 2.5 if you crouch; a creative player counts, only a spectator does not, `:1138`) startles her. 5. Startled, the mother goal ends (`:303`)
and may not start (`:257`) for 100 ticks, and the rush to the water (`PlungeGoal`, priority 0) takes her in. 6. Back in the water the goal starts again (`hatchSite` is still set), she walks out, and step 4 repeats. 7. The young wait 1,200 ticks at most (`CrocodileBreeding:70`, `CrocodileEntity:984-985`).
Every time a player stands that near. A hit on her in that stretch does the same (`hurt`, `:1009`, `:1028`): she flees rather than turns.
**Tried to refute:** the nursery guard goal, `motherWork` and `busyMother` do know `hatchSite` and `carried`, but the fright check asks none of them. With nobody within 6 blocks all works. From the second trip on she has a nursery and stands firm.
**Fix:** in the fright check and in `hurt`, count a mother with `hatchSite` set or young in her mouth as guarding (she does not flee). Only this scene changes.

(Reader's file 03 no. 1.)

### R21-5 (B, proven): the courting male never comes to lie beside the female: the pair play their 21 second show with one body through the other

**Status (2026-12-21): fixed (afef2ca32): he is pushed gently to her side; not seen in the game.**

**In play (2026-12-21):** B. the courtship (head slaps, dancing water, the roll) is played with the two middles about 1.3 blocks or less apart, at whatever angle he arrived, so two bodies of 5.5 and 7.5 blocks lie through each other. The plan says he lies alongside, facing her way.
**Where:** `S/animal/CrocodileBreeding.java:109-126`; `F/animal/SeekMateGoal.java:95-118`; `S/animal/CrocodileEntity.java:322`.
**Proof:** 1. The kit starts the show once the middles are within `touch` = half of both widths + 0.5: for a 0.9 wide box at sizes about 1.02 and 0.78 that is 1.3 blocks (`SeekMateGoal:95`). 2. `alongside` wants him 1.87 x 1.11 x 0.9 = 1.9 blocks to her side. It stops his route
(`CrocodileBreeding:116`) and then gives his move control the spot (`:118`). 3. The crocodile's move control is Minecraft's `SmoothSwimmingMoveControl`; its `tick` moves only `if (operation == MOVE_TO && !mob.getNavigation().isDone())`, else it sets every speed to 0
(`net/minecraft/world/entity/ai/control/SmoothSwimmingMoveControl.java`, `tick`). With the route just stopped, `isDone()` is true, so the spot is never swum to. 4. The turn to her heading is only in the other branch, within 0.3 of the spot (`:119-125`), which he never reaches.
5. If he did reach it, the kit would send him back: 1.9 is over `touch`, so `SeekMateGoal:96-111` would swim him in again.
**Tried to refute:** Minecraft's own pushing apart acts only while the walking boxes overlap (about 0.8), and she is held still. The breeding film does have a live pair courting (`tools/film/crocodile_breeding_frames.film`, `live_court`), but I have seen no pictures from it. So I did not see it drawn; that the spot is never swum to is certain from the code.
**Fix:** move him by a gentle push toward the spot (as the bask's settling does, `CrocodileEntity:1468-1474`), turn him all the while, and let the kit count a pair as together out to the kind's own courting distance. Looks only.

(Reader's file 03 no. 2.)

### R21-6 (B, proven): once a crocodile has you, no command or item gets you out: not creative, not spectator, not /tp, an ender pearl or chorus fruit

**Status (2026-12-21): fixed (afef2ca32): a teleport, pearl, fruit, change of mode or world frees at once, sneaking does not (test `aTeleportTakesAPlayerOutOfACrocodilesJawsButSneakingDoesNot`).**

**In play (2026-12-21):** B. seized while testing or playing, you type `/gamemode creative`: nothing can hurt you any more, but you stay in the jaws and are rolled up to 12 times (about 42 seconds) unless you hit it hard enough. `/gamemode spectator` leaves you, a spectator, in the jaws.
`/tp` (your own, or a friend's to save you), an ender pearl (used up) and chorus fruit put you back in the mouth the next tick. A `/tp` to another dimension while held leaves you there at the crocodile's coordinates, inside rock or over lava, still held.
The same blind spot at the other end: switch to creative, spectator or Peaceful while it is creeping up on you (up to 30 seconds) and it still seizes you.
**Where:** `S/SavannaEvents.java:327-333`; `S/animal/CrocodileEntity.java:2152-2158` (`stalk`), `:2182`, `:2448-2464` (`grab`), `:2478-2520` (`roll`).
**Proof:** 1. The event refuses every way off while the crocodile holds a living player, whoever asks. 2. `Entity.removeVehicle` returns without letting go when it is refused (`Entity.java:2143-2150`). 3. `ServerPlayer.setGameMode` (spectator), `ServerPlayer.teleportTo`, the pearl and the fruit all
get you off by `stopRiding`/`unRide` and then only move you (`ServerPlayer.java` `teleportTo`, `setGameMode`; `ThrownEnderpearl.onHit`; `ChorusFruitItem.finishUsingItem`). 4. Next tick `positionRider` (`CrocodileEntity:793-805`) sets you back at its teeth. 5. `ServerPlayer.changeDimension` does not clear the ride
(`setRemoved` lets go only for a removal that destroys), and the world ticks a player as a passenger wherever he is (`ServerLevel.tickPassenger`). 6. The hold is ended only by 8 points of damage to it, your death, or 12 rolls (`:2513`). 7. Creative, spectator and Peaceful are asked only when prey is picked (`isPrey:2636-2639`), never in `stalk`, `charge`, `grab` or `roll`.
**Tried to refute:** `/kill` and leaving the game do get you out. A held player cannot use a portal (`Entity.canUsePortal(false)` is false for a passenger, `Entity.java:2274`, `:2781-2783`), so the other-dimension case needs a command.
**Fix:** refuse only the player's own step off (sneaking) while he is a fair catch: let it through when the player is creative, a spectator, or is being teleported; and have the hunt let go when a player prey stops being fair (one test in the hunt's `tick`). Being held in survival stays as it is.

(Reader's file 03 no. 3.)

### R21-7 (B, proven for the number): a charging hippo moves about ten times faster than it was meant to

**Status (2026-12-21): fixed (f98e2b07f): `CHARGE_SPEED` 1.7, about 5 blocks a second (test `aHippoChargesAtAboutFiveBlocksASecond`).**

**In play (2026-12-21):** B. you stay too near a hippo after its yawn, or shoot one, and it does not run at you: it is simply on you, two or three blocks per tick (the notes want 4 blocks a second; the setting gives about 50). Nobody can run away (a sprint is 5.6 blocks a second), so its "gives up past 16 blocks" never happens on foot. Shot from up to 32 blocks away it arrives in about a second, and it overshoots and jerks about on the way.
**Where:** `S/animal/HippoEntity.java:122-123` (the number and the wish), `:281` (its base speed), `:1518` (used), `:650-659` (its own movement in water); compare `S/animal/BuffaloEntity.java:207-214`.
**Proof:**
1. Line 122-123: "about 0.5 and 4 blocks a second", `STROLL = 0.8, CHARGE_SPEED = 6.0`. Base speed 0.2 (281), so the setting handed to the legs is 1.2.
2. Minecraft uses that number twice on land: as the push and as how far the "stick" is pressed (`Mob.setSpeed`, `LivingEntity.travel`), the second held to at most 1 (`Entity.getInputVector:1402-1407`). So each tick adds 1.2 blocks and ground drag keeps 0.546 of the last tick's: 1.2, then 1.86, settling at about 2.6 blocks a tick, 53 a second. In water its own code (0.9 push, 0.6 kept) comes to about the same.
3. The project has measured this law itself: the buffalo has the same base speed 0.2 and its charge pace **1.70** was measured in a game test at about 5 blocks a second ("push goes with the square of the speed"). The hippo's is 6.0. The buffalo came four days after the hippo and the hippo was not looked at again.
4. The one test of the charge (`aHippoYawnsAtAPlayerThenChargesAndBites`) asks only for the yawn and the bite, so it passes.
**Tried to refute:** looked for a slower path in water, a cap on its speed, or a smaller step in its own `travel`: none. Its stroll (0.8) is fine: about 1.1 blocks a second. The exact look in the game (how far it overshoots) is worked out, not seen.
**Fix:** `CHARGE_SPEED` about 1.5 (4 blocks a second) to 1.7 (5, as the buffalo). This changes play: a running player can then get away. Test it by measuring the pace, as the buffalo's test does.

(Reader's file 04 no. 1.)

### R21-8 (B, proven): a hippo cannot reach a swimmer in water four or more blocks deep: it sinks out of sight under them and never bites

**Status (2026-12-21): fixed (f98e2b07f): in deep water it swims at them and bites (test `aHippoBitesASwimmerInDeepWater`).**

**In play (2026-12-21):** B. you swim over a hippo pool. The hippo yawns at you, then drops to the river bed below you and stands there for up to 12 seconds, harmless, then rests and does it again. You can hit it or shoot it while it floats and it answers the same way. The river's most dangerous animal is safe to swim over exactly where it lives: a pod is laid in the deepest water of its chunk and the rivers near the coast are a median 7 deep.
**Where:** `S/animal/HippoEntity.java:706-711` (sinks while charging), `:277` (its routes run on the bed only), `:345-355` (where the jaws are and how far they reach), `:1500-1520` (the charge), `S/worldgen/HippoPodFeature.java` (`lay`: deepest first), `docs/plans/savanna-rivers.md:66` (median depth 7).
**Proof:**
1. While it charges, `going` is true, so every tick pushes it down until it stands on the bed; there is no line that lifts it.
2. Its routes may not float, so Minecraft starts them on the bed below it (`WalkNodeEvaluator.getStart`, the not-floating branch) and it only gets on along the route once it is within a block of the bed's height (`PathNavigation:271`).
3. The bite asks for the target within 0.9 blocks of a point 0.7 blocks over the hippo's feet (its size is 1.03 at most). So the target's feet must be under about 1.7 blocks above the bed. A player treading water has their feet about 1.4 under the surface, a player swimming flat about half a block: in water 4 deep that is 2.5 to 3.4 above the bed.
4. `TerritoryGoal.tick` has no other branch: it asks for the same route every 8 ticks until the charge's 240 ticks are over, then rests.
**Tried to refute:** a swimmer whose box touches the snout at the very moment the charge starts is bitten once, since the hippo is still at the surface then. The charge test uses shallow ground. Round 9 noted only that hippos leave boats alone, not this.
**Fix:** while it charges something in the water, hold it at its floating depth and swim it straight at the target instead of sinking it (its charge clip on the bed stays for shallow water). It makes deep hippo water dangerous, which is a change in play, and the one its notes describe. Do it together with finding 1.

(Reader's file 04 no. 2.)

### R21-9 (B, proven): Snails almost never breed in the waters that suit them best, because the world's own spawning fills them past the number at which breeding stops

**Status (2026-12-21): fixed (b98ce0cd4): the world's own spawning stops at two thirds of the number where breeding stops.**

**In play (2026-12-21):** B. In a pan or an oxbow you see grown snails and hardly ever pink egg patches or baby snails. An egg patch laid
earlier waits and then turns to empty shells. The user's wish ("breeding refills") does not happen for snails; new
snails simply appear grown. The crab is on the edge of the same thing.
**Where:** `S/worldgen/RiverZones.java:172-180` (the spawner's half), `D/animal_life/snail.json` (`local_limit` 10),
`F/animal/SeekMateGoal.java:52` and `F/animal/EggClutchBlock.java:57-67` (breeding and hatching stop at that limit).
**Proof:** The spawner stops at: zone share x 0.5 x the group's 24. For the snail (share 1 in near and mid river, oxbow
and pan) that is 12 snails within 64 blocks. Breeding asks for fewer than 10 within 48 blocks, hatching the same. A pan is
17 to 24 blocks across, so all 12 are inside the 48. In a pan crabs do not live, so nothing else takes the group's room.
12 is over 10: no mate is looked for and no egg hatches; after 10 days the clutch is shells. When a snail dies, the
spawner's 12 lets it put a grown one back at once. The crab: the spawner stops at 12 (mid and far river), breeding also at
12, so it is blocked whenever they all lie within 48 blocks. This is a half fix of R10-1: the "half" was taken of the
group's cap and not of the kind's own breeding limit. The catfish (another reader's animal) has the same root, by the
numbers more strongly: spawner about 23, breeding limit 6.
**Tried to refute:** On a long river the snails lie spread over up to 128 blocks, so some stretches have fewer than 10
and breeding does happen there; the still waters have no such room. Between a death and a new spawn there can be a short
gap, but it must fall from 12 to 9 first. The frog (2 against 4) and the tilapia (about 23 against 30) are fine. The game
test `theSpawnerLeavesHalfOfABreedingKindsCountToBreeding` compares only with the group's cap, so it cannot see this.
**Fix:** in `mostBySpawner`, for a kind that breeds, also stop at half of its life file's local limit (snail 5, crab 6,
catfish 3; frog stays 2). It changes play: fewer grown snails, crabs and catfish appear from nothing, and eggs and young
are seen instead. The owner should be told, as the river may look a little emptier at first.

(Reader's file 05 no. 1.)

### R21-10 (B, proven): Tadpole schools do not appear by themselves in pans that lie more than 6 blocks over the sea

**Status (2026-12-21): fixed (b98ce0cd4): they spawn up to the highest pans, as the bullfrog.**

**In play (2026-12-21):** B. Most pans on the open plain have snails, frogs and flies but no black tadpole schools, unless frogs there
laid eggs that lived. The algae -> tadpole -> frog link is missing exactly where bullfrogs are at home.
**Where:** `S/animal/TadpoleEntity.java:331` (`sea + 6`); compare `RiverZones.HIGHEST_POOL` = 24 used by
`BullfrogEntity.java:581`, `RiverBed.java:55` and `FlyCloudEntity.java:386`.
**Proof:** The frog, snail and fly rules were raised to 24 over sea level on 2026-11-22 for the pans on the plain. The
tadpole's rule was written the day after with the river's old number, 6. Its own comment says it spawns in "the savanna's
pans, oxbows and river edges". A pan lies at the plain's own ground with no upper limit (`PanFeature.java:126`); in the
owner's last game log the two dried pans that name their height lie at 71, which is 8 over the sea, so water there would
be refused.
**Tried to refute:** The plan's line for pans names "snails, bullfrogs and fly clouds only", but it is one day older than
the tadpole, and the tadpole is not in the table of zone shares, so no rule keeps it out of low pans: they do get
schools, high ones do not. If "no schools in pans" was meant, low pans are wrong instead. Frogs' own eggs still give
tadpoles anywhere.
**Fix:** use `HIGHEST_POOL` in the tadpole's rule. It changes play a little: schools in all pans. (The barbs' 6 is right
as it is: no barbs live in pans.)

(Reader's file 05 no. 2.)

### R21-11 (B, proven): an otter eats the player's own fish, the ones from a bucket or with a name tag

**Status (2026-12-21): fixed (96f7f4f33 and 67d8e72c6): one shared rule for the player's own, `PlayersOwn`, which every hunter asks.**

**In play (2026-12-21):** B. the player carries tilapia home in buckets, or names one, and lets them go in the river or a pool beside it. Crocodiles, catfish, bull sharks, frogs and water bugs leave them alone. The first otter within 12 blocks catches and eats them, with no drops. The same for a named barb, crab or bullfrog.
**Where:** `savanna/src/main/java/com/antcolonies/savanna/animal/OtterEntity.java:1136-1138` (what it hunts), `:1639-1640` (picking its prey), `:1200-1206` (the meal: the fish is removed).
**Proof:** `isPrey` asks only for the kind (crab, barb, tilapia, bullfrog). The search at 1640 adds: alive, not the one it gave up on, not held by another, not hidden in the reeds. Nothing asks for `fromBucket()` or a name. The catch is then made unable to be hurt, carried and removed. Every other hunter of fish has the rule: `CrocodileEntity.isFish` (2753-2757, which says "the player's own fish"; the shark uses it too, `BullSharkEntity.java:1001`), `HuntTilapiaGoal.java:244`, `BullfrogGoals.java:291-297`, `GiantWaterBugEntity.java:1467-1468`. A hungry otter looks about every half second and is full for 5 to 7.5 minutes after a meal (a third of that after a small fish), so one otter living near takes two or three a game day, or more when they are small.
**Tried to refute:** no later check in the hunt, the bite or `grab`; the otter's plans do not mention it; it is not in `OPEN-BUGS.md`. The monitor's named crabs and snails (round 9, "Name tags") are the same kind of gap but were written down; the otter was not.
**Fix:** in `isPrey`, leave out anything with a name and any fish `fromBucket()`. It changes play only for the player's own animals.

(Reader's file 06 no. 1.)

### R21-12 (B, proven): an eagle whose perch disappears while it is in the air never looks for another one, and drops out of the air every time it comes home

**Status (2026-12-21): fixed (62d471e4b): it looks for another perch as its trip home begins.**

**In play (2026-12-21):** B. An eagle's branch goes while the bird is away: the tree falls, sheds the limb, burns, or the player cuts it. The eagle glides home, lands on nothing at the height of the old crown, and drops to the ground. By night it stays standing on the ground. By day it flies up again after 10 to 20 seconds and does the same on its next trip home, for good, also after leaving the game and coming back. It never moves to the next tree. (If instead something solid now stands over the old perch, such as a player's roof or a grown limb, it finds no way in and circles there, at night too.)
**Where:** `S/animal/EagleMind.java:1697`, `:1885-1890`, `:1716`, `:1790-1795`, `:285-296`, `:2389-2422`, `:2448-2456`
**Proof:**
1. The eagle forgets a lost perch in only one place: `perched()`, line 293, which runs only while it is standing on that perch. (Line 1623 also clears it, but only when it is beside its mate's.)
2. Coming home, `goingHome()` looks for a new perch only when it has none (1697). The old one is still remembered, so `lookForPerch()` is skipped, and with it the "move to another tree" of R13-13 (1653-1659).
3. `sitOn()` hands back the old place unchecked (1885-1890), and `flyTo` plans a landing there (1716). For an empty block `spot()` gives the top of the empty cell (2390, 2399, 2421), so the way in is clear.
4. At the end of the landing `stands(landOn)` is false, because air is neither wood nor leaves (2453). It goes to `ground()` (1793-1794), which turns its weight back on in mid-air. It takes no fall damage.
5. `onGround()` stays put at night (1833) and takes off by day when its spell is over (1845-1847). Nothing on this path clears the perch, so it starts again at step 2.
6. The perch is saved with the eagle, so a reload does not help.

It needs the perch to go while the bird is flying, or while its land is unloaded, since trees catch up on missed days when the land loads. It flies about 1200 to 2400 ticks at a time and perches 800 to 1600, so for a perch lost at a random moment that is the more likely case.
**Tried to refute:** I looked for every line that changes the perch (293, 1623, 1649, 1651, 1658, 2378, the test setter and loading); none is on this path. The game test `anEagleWhoseTreeIsGoneMovesToAnother` passes because it starts the eagle with no perch at all (`homeForTests(home, null)`), so it misses this case. A new crown top on exactly the same block would rescue it, by luck only.
**Fix:** In `goingHome()`, just before line 1697: if it has a perch and `perchStands` says no, forget it and let it look at once (`e.perch = null; nextPerchLook = 0`). `perchStands` already answers yes for land that is not loaded, so a perch far away is not forgotten by mistake. It does not change how the game plays otherwise. The test should start with a perch that has gone.

(Reader's file 07 no. 1.)

### R21-13 (B, proven): a lioness or a grown buffalo you first look at in the middle of a sharp turn is drawn turned the wrong way, and then snaps round

**Status (2026-12-21): fixed (8c880c575): a turn that began unseen gets no turn clip.**

**In play (2026-12-21):** B. a lioness or a buffalo walks round a sharp corner of its way (60 degrees or more; about 3.5 seconds). You turn your view onto it, or it comes into sight, when the turn is already under way. Its body then turns too late: it goes sideways, up to about 40 degrees off the way it moves, and at the end jumps straight in one frame (a lioness up to 37 degrees, a buffalo up to 19).
**Where:** `framework/src/main/java/com/antcolonies/entity/body/Turns.java:542-549` (`Shown.clip`), `:868-879` (`Hand.drawn`), `:793-800` and `:826` (`Hand.heading`, `start`); used at `savanna/.../animal/LionEntity.java:1510-1516`, `BuffaloEntity.java:1455-1460`, drawn at `client/LionModel.java:92`, `client/BuffaloModel.java:84`.
**Proof:**
1. The server starts a turn and tells the screens one number: which turn, which gait, the whole angle, which way (`:826`). Nothing says when it started.
2. A screen works an animal's clips out only while it draws it (settled in R12-59). So a turn is "new" to the screen the first time that animal is drawn in it: `if (number != seen) { seen = number; ... clip = gait.nearest(...)`. The turn clip starts from its beginning, however far the server is.
3. In the same frame `if (n != drawnTurn) { drawnTurn = n; drawnFrom = drawnYaw; }`: "where the turn set off" is taken as the way the body faces now, already partly turned.
4. From then on the body is drawn at `drawnFrom - whole angle * share of the clip played`. While the server is turning fast the late clip still turns slowly, so the body lags; once the server is through, the clip turns on past the right heading.
5. It ends in a jump: the server sets the number to 0 when its own turn is over, and the correction goes to 0 from one frame to the next (`arc == null ... ? 0.0`).
6. The sums, done with the clips' own turning notes for a 90 degree turn: a lioness first seen 1 s into it is drawn up to 39 degrees off and jumps 20 at the end; seen at 2 s, 37 off and a jump of 37. A buffalo walking, seen at 1 to 1.5 s: up to 47 off, a jump of 13 to 18; trotting, up to 44 off, hardly a jump.
How often: each time the view falls on one inside about the first two and a half seconds of such a turn.
**Tried to refute:** (a) the clip might be entered further on: `nearest` picks only by the walk's own stride, never by how far the turn is; (b) the correction could fade: nothing eases it; (c) only these two have it: the male lion's plan has no turns, and the cheetah and the hyena have a plan for them but no code that uses it; (d) `docs/OPEN-BUGS.md` holds R12-90, 93, 95, 96, 101 and 105 about these turns, none of them this. R12-59 was the same fault in the block moves, mended there only.
**Fix:** when a turn is first seen and the screen did not draw the animal the moment before it began, draw no turn clip for it: the plain walk with correction 0 until the next turn. No change to how the game plays.

(Reader's file 08 no. 1.)

### R21-14 (B, proven by reading, how often it shows not measured): hippos wear away their own climbs: after a crossing or two of a step, they and every other animal pop up and down it in one jump

**Status (2026-12-21): fixed for hippos (d620ccb46, in place of 8c880c575): they wear the ground to coarse dirt, a full block, so no step is spoiled; **left:** trails already worn in old worlds (not repaired, on purpose), village paths and fields.**

**In play (2026-12-21):** B. a pod's hippo comes up its bank, or a step on its way to its lawn, with the big made climb (7 to 8 seconds, forelegs up first). Its feet leave path blocks behind. The next time it, or the next hippo in the same track, does not climb there any more: the whole 5 block body is a block higher in one tick, like a plain Minecraft mob. Path blocks never heal, so the oldest pools with the best worn trails show it most. Lions, buffalo and monitors crossing such a trail (or a village path, or a field) lose their climbs there too.
**Where:** `savanna/.../animal/HippoEntity.java:1170-1207` (`wearPath`, `wear`), `:518-528` (`roomUp`), `:556-568` (`roomDown`), `:438` (`floor`); the same rule for the others in `framework/.../entity/body/MoveRider.java:359` and `:421` (`floor`), `:538-552` (`roomLong`'s feet) and in `MonitorEntity.java` `startMove`, `roomToClimb`.
**Proof:**
1. A foot that comes onto a new block of grass or soil off the lawns makes it a path block one time in four (`PATH_WEAR = 1 / 4f`), so a step with both feet does it 44 times in 100. It does not wear while a move plays, but it does right up to the move's start and from its end on.
2. A path block is 15/16 high (`FarmBlock.SHAPE = Block.box(0, 0, 0, 16, 15, 16)`, used by `DirtPathBlock`), so `isCollisionShapeFullBlock` says no.
3. Going up asks for whole blocks under both feet at 0.5, 1.5 and 2.5 blocks past the face. The climb ends 42.5 pixels past the face (84.5 minus 42, `hippo.json`): 2.66 blocks, so its first step afterwards is on the very block "2.5 past" and may wear it. Going down starts 1 block before the edge, so on the way there it wears the block "1.5 past". Going down asks the lower ground 0.5 to 2.5 past the edge to be whole; walking up to the climb (which starts 2.6 blocks before the face) wears the last of those.
4. One worn block there and the room check says no; the animal then goes "the old way", Minecraft's own step (`STEP_HEIGHT` 1.0). Walking the step the old way it also wears the two blocks nearest the edge.
5. Once the trail is whole path under its box, nothing can start at all: its height is 15/16 over the block, so `floor` is the path block's own level, while Minecraft's route counts from the block above it (`WalkNodeEvaluator:68`, `getY() + 0.5`): `a.y != floor`, no move.
**Tried to refute:** (a) the lawns are left out of the wear, but the climbs are on the way to them; (b) `mobGriefing` off stops it, on is the usual; (c) sand or mud banks do not wear, turf, dirt and coarse dirt do; (d) R9-37 / BUGS 330 is about a monitor standing frozen before such a block, and R9-19's open question is whether paths should heal: neither says that the hippo's own path takes its climb away. Healing after some days would not cure it either, as the pod walks there every night.
**Fix:** a hippo does not wear a block within 4 blocks of a step up or down along its way (or simply: only a block whose ground is level for 4 blocks ahead of and behind it). The trail then has a few grass blocks at each step. No change to how the game plays. (Counting path blocks as whole in the moves would help village paths too, but the 1/16 of height then has to be handled in the shared moves: a bigger change.)

(Reader's file 08 no. 3.)

### R21-15 (B, proven): in most kopje caverns of two of the three kinds the salt gallery is a pit: one steps down into it, and cannot walk out again

**Status (2026-12-21): fixed (4e1c9bb52): new land only: steps at every ledge two blocks high, stepping stones in the pools, the collar open where the path comes up; of 4,500 caverns counted none has a shut gallery or no way out.**

**In play (2026-12-21):** B. the player goes down a cavern's path, past the rimstone pools, and drops into the salt gallery (the painted room at the far end). The way back is a pool rim one and a half or two blocks high all across the passage, so he has to dig or place a block. Any animal that goes in stays in. In about 1 cavern in 20 of the first kind the whole cavern is so: its spiral path ends under a rim two blocks high.
**Where:** `savanna/src/main/java/com/antcolonies/savanna/worldgen/kopje/KopjeCavernShape.java:497-534` (the pools' tiers), `:626-655` (the walk that is meant to prove it), `:384-390` with `:419-439` (rim and path top); nothing in `KopjeCavernStructure.plan` asks for a shape that can be walked out of
**Proof:** the lowest pool's rim is a block at height `ty` (:526) with rock under it (:524), and stands in the passage to the salt room, whose floor lies one lower: standing in the salt room is at 3, on the rim at 4.5 (half slab) or 5 (kind 1, number 1: every column between the two rooms is so). A player jumps 1.25. The shape's own walk lets one go DOWN two blocks (`dys` 1, 0, -1, -2 at :635) and only asks whether a room can be reached, never whether one can come back.
Counted with the project's own page script of the same shape (`tools/kopje_caverns_shape.js`, 150 numbers of each kind, flat land just at the rim): a part one can walk into and not out of in 85, 87 and 14 of 150 (kinds SUN, TWIN, GROTTO), nearly always the salt room; no way out at all in 9, 0 and 1 of 150. Every whole steppe has up to one of each kind, so most have such a pit.
**Tried to refute:** counted half slabs as half steps, water as swimmable with a climb of one out of it, and all plants and roots as passable: still closed. The fix of R17-2 (the land let down to the rim) is right and does not touch this: it is inside the shape. The hanging roots are only at the sinkholes, not here.
**Fix:** after the pools are laid, lower one or two rim columns on the far side to a step of one (or lay one step block at their foot in the lower room), and make the shape's walk go both ways, taking the next number when it fails. Changes a few blocks in each cavern; the page's script (and its golden file) must be changed with it.

(Reader's file 10 no. 2.)

### R21-16 (B, proven; how often is an estimate): a baobab of the rocky steppe that stands on a step in the granite dies by itself at its first dawn

**Status (2026-12-21): fixed (89a0b3f78): a tree on a rock step is not taken for cut (test `aTreeOnARockStepStandsTillItIsCut`).**

**In play (2026-12-21):** B. the player finds one of the great baobabs on the highland's bare rock. At the next morning it counts as sawn through: it dies, slumps and turns into a heap of fibre, with nobody near it, and its eagles, bees and holes go with it. Others stand for good, so it looks like chance.
**Where:** `S/tree/Forest.java:1665-1696` (`cutThrough`), `S/worldgen/GiantTreeStructure.java:343-359` (`foot`), `S/worldgen/DryGroundFeature.java:168-186` (`ledge`, `pave`), `S/worldgen/SteppeBaobabs.java:60-68`, `S/worldgen/TreePlacer.java:1046-1057`, `:1555`
**Proof:** 1. New land sets a big tree's foot on the lowest of five columns, the middle and one trunk's width to each side, with up to 6 blocks of difference allowed (`GiantTreeStructure` 343-359). A baobab's trunk is about 11 blocks across. 2. A steppe baobab is only put where the ground is granite pavement (`SteppeBaobabs` 60-68), and slope is not asked there. 3. The highland's ground step turns the grass and up to 5 blocks of dirt under it into `bedrock_pavement`, or at a ledge into andesite, dripstone or tuff (168-186). None of these is in the mod's dirt tag, so none is `isSoil` (1555). 4. The trunk goes only into open places (1057), so on the uphill side of a step the foot layer is rock, not wood. 5. At the first new day `bring` (909) asks `cutThrough`. For each foot place it climbs over soil and mound blocks only (1681). Rock is neither, so the place is counted as foot (1689) but not as wood that is there (1690). When more than half the foot is in the higher rock, `there * 2 < foot` says "cut", and a baobab is killed (925). This is BUGS 655 again (big trees falling at their first dawn); its fix climbs through soil only. The highland climbs about one block in 14 to 32, a block at a time, so roughly one steppe baobab in five should stand more than half in the higher side (my estimate, from the slope and the trunk's width).
**Tried to refute:** The order of making does not save it: the rock is laid after the structures, but the uphill cells were grass or dirt then and turn to rock before the first dawn. `sawnThrough` (1705) is safe because it counts anything solid as wood left. The test for BUGS 655 (`aTreeOnAStepStandsTillItIsCut`) uses a step of soil, and the steppe test looks only at where the baobabs are planned. Not in the open bugs.
**Fix:** in `cutThrough`, count a foot place as wood gone only when it is open (`isOpen`), as `sawnThrough` already does; anything solid that is not the tree's own is a place it never had. The same line cures finding 2. Play does not change otherwise: digging the foot out still fells the tree.

(Reader's file 11 no. 1.)

### R21-17 (B, proven): a thorn tree or baobab a player fences in close falls or disappears by itself once its trunk grows wider than one block

**Status (2026-12-21): half fixed (89a0b3f78): it stands in a close fence; **left:** taking away a fence its trunk widened against counts as wood gone.**

**In play (2026-12-21):** B. the player plants a camel thorn, umbrella thorn or baobab seedling and puts a ring of fence or a low wall right round it (the eight blocks beside it) to keep animals off, or plants it in a one-block hole in a paved yard. It grows well for days. Then one morning the camel thorn is simply gone, with a branch on the ground; an umbrella thorn comes down as a full log across whatever is beside it; a baobab slumps into a heap. Nobody touched it.
**Where:** `S/tree/Forest.java:1665-1696`, `:909-935`; `S/worldgen/TreePlacer.java:1435`; `S/tree/acacia/AcaciaTree.java:246-284`; `S/tree/BaobabShape.java:101-150`
**Proof:** 1. As the trunk widens, a place taken by a fence is not open, so no wood goes in (1435), which is right. 2. The shape still lists those places as foot, and at the next day `cutThrough` finds a fence there: not the tree's block, so wood gone (1689-1694). 3. A camel thorn's trunk is about 1.0 blocks in radius from a quarter grown: five foot blocks, four of them where the ring stands, so 1 of 5 is left and the tree counts as cut. Under age 0.45 a cut tree is taken away whole (`die`, 912-923). An umbrella thorn gets its wider foot after about a third of its growing (radius 1.38 at the foot when grown): it falls as a log. A baobab goes at 0.45 from a stem of one block to a foot of nine: 1 of 9 left, and it is killed (925). 4. The same for a torch, a path of stone slabs, or the trunk of another kind of tree beside it.
**Tried to refute:** Two trees of the same kind side by side are fine (the same block counts). The mopane had this and was put right (R20-74), and the trees of cubes (shepherd's tree, leadwood, steppe and river trees) count any block in the way as wood; only these three kinds were left out. No rule keeps a seedling from being fenced.
**Fix:** the same one as finding 1: a foot place counts as gone only if it is open.

(Reader's file 11 no. 2.)

### R21-18 (B, proven): when a dead thorn tree's log has crumbled away, the ring of root steps round its foot stays for good, round nothing

**Status (2026-12-21): fixed (89a0b3f78): a rotten log takes its root steps with it; those already left behind stay.**

**In play (2026-12-21):** B. a grown umbrella thorn or camel thorn dies of the rot (or falls and weathers away after some months). Its log turns to pulp and sinks into the soil, as meant. What is left is a star of up to 15 (umbrella) or 24 (camel thorn) low grey root pieces round an empty middle. They never go. In a world lived in for long they add up, one star for every big thorn tree that ever died.
**Where:** `S/tree/HeartRot.java:318-321` (`crumbles`), `:351-366`; `S/tree/acacia/AcaciaTree.java:766`, `:990-1009`; `S/tree/Forest.java:1179-1182`; `savanna/src/main/resources/data/antcolonies/tags/block/tree_wood.json`
**Proof:** 1. The shape of a fallen acacia holds the stump, the log and the root steps (766): 5 or 6 rays of 3 or 4 steps for a grown one (990-1009). 2. The crumbling goes column by column over that whole shape, root columns too, but takes only what `crumbles()` names: the `tree_wood` tag, old branch blocks, rotten wood, frass, brackets. The tag holds the fig's and the palm's roots, but not `umbrella_thorn_root` or `camel_thorn_root`. 3. So at a root column the scan meets a solid block that does not crumble and stops there as "the ground under the log" (365). 4. After the last column the tree's record is removed (1179), and nothing else ever looks at those blocks. The block itself has no rule for what it needs beside it (`AcaciaRootBlock`).
**Tried to refute:** The comment says the "buried roots stay": that is wood under the foot, not these steps on the grass. The plan of the acacias' step 5 and 7 says logs crumble away and names no roots left. The test `aRottenLogLyingUpASlopeCrumblesAwayWhole` counts only the `tree_wood` tag, so it cannot see them. Fire burns them and a player can break them (a stick each).
**Fix:** let `crumbles()` take the two root blocks as well (not by the tag: other code asks the tag for trunks). No change to how it plays.

(Reader's file 11 no. 3.)

### R21-19 (B, proven): the wood of the sycamore fig and the doum palm cannot be crafted into anything

**Status (2026-12-21): fixed (23c8dd1e4): fig wood makes jungle planks, doum wood oak planks.**

**In play (2026-12-21):** B. On the river plain a player in survival chops the biggest tree there is, a sycamore fig, or a doum palm, and gets fig wood or doum wood, block after block. The crafting table takes none of it: no planks, so no sticks, table, chest or door. (It does burn in a furnace and stands as a building block.) Every other living tree of the savanna gives planks. It is the same fault as R20-25 (the acacia's bleached logs, now fixed), left in two more trees.
**Where:** `savanna/src/main/resources/data/antcolonies/recipe/` (no file names `fig_log`, `fig_wood`, `doum_log` or `doum_wood`); the drops: `data/antcolonies/loot_table/blocks/fig_wood.json`, `doum_wood.json`, `fig_log.json`, `doum_log.json`; `tree/FigShape.java:255`, `tree/DoumShape.java:333` (the trunks are made of these blocks)
**Proof:** I listed all 57 recipes with what they take. Twelve make planks: umbrella thorn (with the bleached logs), camel thorn, baobab, shepherd's tree, corkwood, rock fig, the five river trees and mopane. The four items above stand in no recipe and in no item list a recipe uses; they stand only in Minecraft's list of logs that burn, and Minecraft's own plank recipes each take their own tree's list, never "any log". Each block drops itself, so every such tree felled gives only these.
**Tried to refute:** `docs/plans/floodplain-trees.md` and `docs/DESIGN.md` 526 to 528 say how these woods burn and look and never that they craft nothing; no open bug names it. The leadwood also crafts nothing, but there the plan chose it (`docs/plans/deadwood-flats.md:190`, a strong fuel), so it is not counted.
(Reader 11 found this too: `11-tree-placing.md` 6, there graded C.)
**Fix:** Two recipes: fig log or fig wood into 4 planks, doum log or doum wood into 4 planks. Which planks is a pick (Minecraft's jungle or oak, or the rock fig's for the fig). It changes play: river wood becomes usable.

(Reader's file 13 no. 1.)

### R21-20 (B, proven): a bull shark vanishes at the screen's edge while up to half of it is still in view

**Status (2026-12-21): fixed (b98ce0cd4): its whole body counts for being in view.**

**In play (2026-12-21):** B. the player watches a shark pass and turns the camera, or stands on a bank with the shark's middle just off the side of the screen: its whole head or tail, 1.4 to 2.4 blocks of it, still well in view, pops out of sight, and pops back when its middle comes back. The bigger the shark the more.
**Where:** `savanna/src/main/java/com/antcolonies/savanna/animal/BullSharkEntity.java` (no `getBoundingBoxForCulling`; only `shouldRenderAtSqrDistance` at `:770`; its hit chain at `:198`); its box `registry/SavannaEntities.java:201` (1.2 wide).
**Proof:** Minecraft draws an animal only if its culling box, half a block wider all round, is in sight (`EntityRenderer.shouldRender`), and that box is the walking box unless the animal says otherwise. The shark's reaches 1.1 blocks from its middle; I measured its model at 2.75 blocks each way at size 1 (5.5 long; the biggest are 7.5, so 3.75 against 1.3). It happens every time its middle leaves the picture sideways.
**Tried to refute:** this is R4-23, fixed for the crocodile, the monitor and the otter with `HitChain.cullingBox`; the python, lion, buffalo and hippo have it too. The shark was left out though it has a hit chain. Nothing sets `noCulling`, and the chain's own parts are never drawn. Next worst is the boar warthog, 0.4 block short, hardly to be seen.
**Fix:** the same one line as the others: `getBoundingBoxForCulling` returns `chain.cullingBox(...)`. No change to play.

(Reader's file 14 no. 4.)

### R21-21 (B, likely): the impala and the gemsbok were left out of the fix that keeps animals from being pinned against a tree's roots

**Status (2026-12-21): fixed (e9350b22f): both take the shared legs.**

**In play (2026-12-21):** B. An impala (or gemsbok) walking to the shade at midday, home, or fleeing past a big tree walks into a low root lying on a raised dirt block and presses against it, legs going, for about five seconds. Then it plans the same way again. An impala going to a spot of its own does this up to six times (about half a minute) before it gives up.
**Where:** `savanna/src/main/java/com/antcolonies/savanna/animal/ImpalaEntity.java:294-299` (no route finder of its own, step height 1), `GemsbokEntity.java:206-207` (the same, step height 1.1), `framework/src/main/java/com/antcolonies/animal/TrueFloors.java:66` (the fix they lack), `ImpalaGoals.java:1128-1163` (six routes, then it gives up).
**Proof:** The archived bug 567 measured it: a root 5 to 9 pixels high on a full block is 1.3 to 1.6 blocks up, Minecraft plans it as a climb of one block, and all 17 kinds tried were sent into it and none got up. The fix is a route finder each animal must take in `createNavigation`. Every other walking animal has that line (buffalo, lion, warthog, cheetah, hyena, hare, tortoise, badger, vulture, hippo, crab, snail, crocodile, monitor, otter, bullfrog, all small insects; the python has its own copy). The impala and the gemsbok have none, so they get Minecraft's own (`Mob.java:163`). The impala came into the game on another branch the same day as the fix (commit a871fc33d), which is how it was missed. Its legs are the lion's: steps one block, and Minecraft's move control only jumps when the next point of the route is higher than its step, which here reads exactly 1.0.
**Tried to refute:** The impala avoids no roots when choosing its spots (`openSpot`, `shade` look at the end only, not the way). Not measured in the game for these two kinds, so "likely".
**Fix:** Two one-line methods, `createNavigation` returning `TrueFloors.ground(this, level)`, as in the lion. This also gives both kinds the "remembered no way" of R20-32, which they lack too. No change to play but the pinning.

(Reader's file 15 no. 1.)

### R21-22 (C, proven): a buffalo calf within 3 blocks of its place still walks on the spot against a fence, never round it (R20-34 half fixed)

**Status (2026-12-21): fixed (8c880c575): near its place too it goes round.**

**In play (2026-12-21):** C. the cow stands just beyond a fence, wall or wide trunk with an open way round. The calf pushes its face against it for 10 seconds, stands a minute, and pushes again, as long as she stays.
**Where:** `S/animal/BuffaloGoals.java:934-949`.
**Proof:**
1. After 20 bumps it sets `roundUntil` and `repath = 0`, so the route is asked for on the next tick. In that same tick the walk was stopped (`getNavigation().stop()`, the line before), so no route is on.
2. Next tick the new lines at 934-935 come first: before `roundUntil`, within 3 blocks, and the route "done" (there is none): `roundUntil = 0`. The route is never asked for, and it goes straight on again.
3. The place is at the cow's flank, so with her by the fence the distance is nearly always under 3 blocks.
Every time within 3 blocks; from 3 to 10 blocks the fix works.
**Tried to refute:** `Nearing` ends the pushing after 10 seconds, but only by standing aside for a minute. The calf gets free when she walks on.
**Fix:** cancel only once a route has been asked for: add `&& repath > 0` to the condition at 934. No change in how it plays.

(Reader's file 01 no. 2.)

### R21-23 (C, proven): a fence or wall 3 to 5 blocks before the burrow is still walked through (R20-49 half fixed)

**Status (2026-12-21): fixed (8c880c575): it stops at a fence and walks on as any animal.**

**In play (2026-12-21):** C. you fence the burrow in, but not right at its top. In the morning the sow and her piglets glide through the fence, or end their way inside it.
**Where:** `S/animal/WarthogBurrow.java:598-607`; `S/animal/WarthogDen.java:82`, `:279-282`, `:326-328`, `:381-387`.
**Proof:** `open` looks at one row of cells only: the middle column, from 2 blocks before the top on. The ways out run on without touching blocks: the sow's to 4.8 blocks before the top, the young's to spots 2.6 to 4.4 blocks out and up to 1.7 to the side. Nothing looks at those cells. (Behind such a fence they are then outside it, so it also does not hold them.)
**Tried to refute:** at the line's end `standOnGround` lifts one out of a low block, so none is hurt. The first 2 blocks, planks over the trench included, are fixed.
**Fix:** end the ways out about 2 blocks before the top and let them walk the rest as any animal. Only widening `open` would shut burrows on uneven ground, for the ground is only levelled to 3 blocks out. Play is the same.

(Reader's file 01 no. 3.)

### R21-24 (C, proven): a newborn piglet can be laid on the bed where an older one is already lying (R20-44 half fixed)

**Status (2026-12-21): fixed (8c880c575): the older young get their places anew after a birth.**

**In play (2026-12-21):** C. only if you look into the chamber: when a second litter is born, one newborn lies inside a half grown one till morning.
**Where:** `S/animal/WarthogBirths.java:182-186`; `S/animal/WarthogDen.java:211-231`, `:742-750`.
**Proof:** a bed goes by the young one's place in the order of their ids, worked out afresh each time. A newborn's id is random. If it comes before an older one's that lay down as number 0, the newborn is number 0 now and is laid on that bed; the older one is not moved. With one older and three newborn that is 3 times in 4.
**Tried to refute:** the older ones do take their new beds, but only the next time they go in. The ways out are parted by the new order, so they do not come out as one.
**Fix:** in `giveBirth`, after the litter, settle again every young one that is inside and lying. No change in play.

(Reader's file 01 no. 4.)

### R21-25 (C, proven that it reads the land; seldom): the burrow's new look reads two blocks more than it checks are loaded (R14-6 partly back)

**Status (2026-12-21): fixed (8c880c575): the check takes in the two front blocks.**

**In play (2026-12-21):** C. small server stutters when a warthog is far from its burrow and the edge of the loaded land runs just before the hole.
**Where:** `S/animal/WarthogBurrow.java:592-599`; `S/animal/WarthogDen.java:246-247`.
**Proof:** `ready` asks for the land from the trench's top inward (0 to 11). `open`, run right after it, starts 2 blocks before the top (`z = -2`). If the chunk border lies between, that front chunk is not checked, and `getBlockState` on the server waits for it to be read from disk, once a second.
**Tried to refute:** needs the border on one of 2 lines (about 1 burrow in 8) and just that chunk unloaded while the other is loaded.
**Fix:** start the box in `ready` at -2: `site.at(0, 0, -2)`. No change in play.

(Reader's file 01 no. 5.)

### R21-26 (C, proven): penned bachelor impala still spend every afternoon walking at the fence (R20-10 half fixed)

**Status (2026-12-21): fixed (e9350b22f): the visit is given up for the day after 30 legs that bring them no nearer.**

**In play (2026-12-21):** C. you keep one ram, or only rams, in a pen, and a herd with ewes lives within 200 blocks outside. From 15:00 to 18:30 (about 3 minutes) every day they push along the fence toward that herd and do not graze.
**Where:** `S/animal/ImpalaGoals.java:1398-1404`; `S/animal/ImpalaRams.java:693-737`, `:743-760`.
**Proof:**
1. In the afternoon the leader of a herd of rams (a lone grown ram too) is given a visit to the nearest ewe within 200 blocks. Nothing asks whether he can get there.
2. While that place is over 8 blocks off, `travelling` is true for him and his mates, and grazing turns straight into walking.
3. In `nextPatch` the visit is answered first and returns; the new count of legs that bring him no nearer (`onHome`) comes after it, so it never counts these.
**Tried to refute:** it ends at 18:30, or for that day once one of them has been seen off, which needs the herd ram to come within reach of the pen. The new minimum of a second a leg does take the cost out of it.
**Fix:** count those legs as `onHome` does, and after 30 with none nearer end the visit for the day (for instance `keepAwayDay = day()`). No change for rams that can walk there.

(Reader's file 01 no. 6.)

### R21-27 (C, proven): after `/time set day` in the late afternoon, a python that was lying in wait skips the whole coming evening too

**Status (2026-12-21): fixed (bb92f858b): a morning come by the clock no longer counts as its evening.**

**In play (2026-12-21):** C. the python waits by the warthogs' burrow (16:00 to 18:30); you type `/time set day`. It gets up now, as R20-77 wanted, but when the evening of that new day comes it does not hunt: it "tries again tomorrow", one evening lost for nothing. The same after sleeping through an afternoon thunderstorm.
**Where:** `S/animal/RockPythonHunt.java:323-324`, `:160`, with `F/colony/WorldDays.java`.
**Proof:** the wait now also ends when the hour is earlier than `OUT_FROM` (323), and the next line writes `huntedDay = day()` (324): "its evening is over". But with the new day count a clock set back is already the NEXT day, so the day written down is the one just begun, whose evening has not been. At 16:00 `wants()` asks `huntedDay != day()` (160): the same number, so no hunt. Every time the clock is moved to a morning while one waits.
**Tried to refute:** a new day would have to be counted between the setting and the evening: it is not (6:00 of the counted day to 16:00 of the same). `huntedDay` is cleared only by a test's or command's call (:578).
**Fix:** write `huntedDay` only when the hour is past `WAIT_UNTIL`; in the other case just `end()`. The python then hunts that evening, as R20-77 meant.

(Reader's file 02 no. 2.)

### R21-28 (C, proven in the code; only with command blocks or data packs): a command block or data pack that sets the clock back can for one moment throw hives and dead trees many days back

**Status (2026-12-21): fixed (bb92f858b): a clock set back inside a tick is read at once.**

**In play (2026-12-21):** C. a button wired to a command block with `time set day`, in a world some weeks old. About once in 40 presses every hive in loaded land suddenly lives all the world's days at once (swarms, leaves, or starves on the spot), and about once in 20 the dead trees of the savanna turn green for a second. Typing the command in the chat is safe.
**Where:** `F/colony/WorldDays.java:45-47` and `:77-81` (the days to add are worked out only at the start of a server tick); `S/bee/HiveBook.java:338-342` and `:363`; `S/tree/Forest.java:723`; `S/SavannaEvents.java:267-272`.
**Proof:** a data pack's functions and command blocks run INSIDE the tick, after `ServerTickEvent.Pre` (`MinecraftServer:930`, then `tickChildren` `:1036` functions, `:1039` the worlds). From there to the next tick `clock()` is the new low raw time plus the old, too small, `added`: say day 1 in place of day 31. At the end of that same world tick the hives have their turn once in 40 ticks and the trees once in 20. The hive sees `now < h.time` and calls `clockBack`: its whole page goes 30 days back; one tick later the clock says day 31 again, and its next turn lives 30 days in one go. A dead tree counts its days dead as less than none and is swapped to its green stage, and back the second after.
**Tried to refute:** a typed command is carried out between two ticks, so `Pre` comes first. Trees' own days are safe (`lastDay < today` is simply false). The chance per press is small, but a hive's lost days are for good. A command that sets the clock back every tick to hold the sun moves it by less than 1,000 and is let through (`SMALL`).
**Fix:** in `clock()`, on the server's own thread, look again when the time read is more than `SMALL` below the last one seen, before answering. No change to play.

(Reader's file 02 no. 3.)

### R21-29 (C, proven): a mother's hiss can crash the game on the one tick her nursery days end

**Status (2026-12-21): fixed (b74dc3425): the place is asked for once and may be none.**

**In play (2026-12-21):** C. you stand in survival by a mother's nursery just as her two days of care run out; if that very tick is the last of her hiss, the server crashes. One tick in roughly 200, and only if you are there then.
**Where:** `S/animal/CrocodileBreeding.java:672`; `S/animal/CrocodileEntity.java:508-516`.
**Proof:** 1. At tick 30 of the hiss `tick()` asks `Vec3.atCenterOf(croc.guardPlace())` with no check for "nothing". 2. `guardPlace` answers null from the tick the game time reaches `crecheUntil` (`:515`). 3. The goal's own check (`canContinueToUse`, which does ask) runs only every second tick (`Mob.serverAiStep`); the hiss counts from 1 on a checked tick, so tick 30 always falls on an unchecked one. 4. A null there is a crash while ticking the animal.
**Tried to refute:** on tick 29 the check has passed, so it needs the care to end exactly on tick 30. Her nest cannot vanish from `nestAt` meanwhile (only the mother goal clears it, and that one is held off).
**Fix:** take the place once at the top of `tick` and stop if it is null.

(Reader's file 03 no. 5.)

### R21-30 (C, proven): hatchlings let out by a player's hit are strangers to their own mother: she does not fetch them, and may eat one

**Status (2026-12-21): fixed (afef2ca32): they are the young of the mother guarding that nest.**

**In play (2026-12-21):** C. you hit a nest whose eggs are calling, with the mother beside it. The young crawl out as planned, but she pays them no mind: no carrying, no nursery. Hungry from days of guarding, she hunts at once, and a hatchling in the water by her is fair prey. The same when a blast opens the nest, or when she had not come after three calls.
**Where:** `S/block/CrocodileNestBlock.java:175`, `:225`, `:240`; `S/animal/CrocodileEntity.java:472-477`, `:2632-2635`, `:2015-2016`.
**Proof:** 1. All three ways call `letOut(level, pos, null)`, so `hatchedBy(null)` leaves `motherId` empty. 2. Her fetching asks for young with her id (`CrocodileBreeding:414-415`): none. 3. With the nest gone her `nestAt` is cleared (`:275-276`), `guardPlace` is null and she may hunt; her hunger ran down while she guarded (`:935-937`). 4. `isPrey` spares only young whose `motherId` is hers. A hatchling feeds her half a day (`FED_SMALL`), so she takes one, not the clutch.
**Tried to refute:** she may pick you or a fish first if nearer. The design wants the young out "there and then"; it says nothing of her turning on them.
**Fix:** in `letOut` with no mother given, pass the one guarding this nest if she is within 32 blocks (`motherNear` already looks for her). She then gathers them as after her own digging.

(Reader's file 03 no. 6.)

### R21-31 (C, proven in the code; how often is for play to show): a mother starts her two days of care over again each time she meets one of her older young on a bank

**Status (2026-12-21): fixed (afef2ca32): an older young one on a bank does not start her days again; with it, the old pit is forgotten after the last trip.**

**In play (2026-12-21):** C. two days after the hatching her care should end. But the young stay hatchlings for four days more and go ashore to sun themselves; when she comes within 8 blocks of one lying there, she picks it up, carries it to the water and guards a new nursery there for two more days, attacking players and not hunting or mating. It can repeat until they are six days old.
**Where:** `S/animal/CrocodileBreeding.java:283-285`, `:412-416`, `:494-497`; `data/antcolonies/animal_life/crocodile.json` (`young_days` 6, `care_days` 2).
**Proof:** 1. `youngToFetch` takes any young of hers within 8 blocks that is out of the water with no nursery now. Nothing asks whether it has just hatched. With no hatching under way it looks round her own spot (`:413`). 2. After the care days `crecheAt()` is null for all of them. 3. Hatchlings bask like any crocodile (`AshoreGoal` and `BaskGoal` ask no age). 4. `deliver` then starts a new nursery of the full `careTicks`.
**Tried to refute:** she does not do it while she basks herself (the bask holds the same priority) or while a player frightens her. With no young ashore near her nothing happens.
**Fix:** fetch only while `hatchSite` is set, or young that still wait for her (`waitForMother > 0`). Her care then ends when the life file says.

(Reader's file 03 no. 7.)

### R21-32 (C, proven): shot while it is stalking, the crocodile sinks on the spot in place of making off

**Status (2026-12-21): fixed (afef2ca32): it makes off once the hunt has ended.**

**In play (2026-12-21):** C. you shoot, from the bank, the crocodile creeping up on you. It should dive and swim off out of reach (your call, R9-24). It does when it was idling. When it was hunting, it only goes under where it is for five seconds, an easy target, and then hunts you again.
**Where:** `S/animal/CrocodileEntity.java:1030-1036`, `:1041-1055`, `:2073`, `:2597-2600`.
**Proof:** 1. The hit startles it and plans the way off (`:1034-1035`). 2. Within two ticks the hunt's own check fails because it is startled (`:2073`), and the hunt's `stop` ends the route just made (`:2600`). In the tick between, the stalk may already plan its way back to the prey (`:2174-2175`). 3. Nothing plans the way off again. 4. No hunting pause is set (only an escape from its jaws sets one, `:1024`), so when the fright is over it hunts again at once.
**Tried to refute:** idle, basking or walking ashore, the route stands. With prey in its jaws this branch is not used, on purpose.
**Fix:** remember the place of danger and plan the way off once no hunt runs (or end the hunt first), with the usual hunting pause.

(Reader's file 03 no. 8.)

### R21-33 (C, likely): a mother with a hippo resting by her nest goes to and fro between the two

**Status (2026-12-21): fixed (afef2ca32): a guarding mother minds only a charging hippo.**

**In play (2026-12-21):** C. a pod's pool or resting bank lies within about 7 blocks of a nest: the mother swims off 12 blocks, comes back to within 6 of her nest, turns away again, for as long as the hippo stays; a bull bites her now and then (5 hearts, at most about once a minute). A female on her way to dig a nest there keeps setting off for the same spot.
**Where:** `S/animal/CrocodileEntity.java:342-349`, `:1586-1639`; `F/animal/GuardPlaceGoal.java:52-56`; `S/animal/CrocodileBreeding.java:293-298`, `:314-316`, `:545-584`.
**Proof:** 1. Keeping clear of hippos (priority -1) takes her over from guarding (0) and from the nest work (1) within 7 blocks of a hippo and ends 10 blocks off. 2. She is then over 6 blocks from her nest, so guarding walks her back into the 7. 3. R9-7 cured this for basking spots only: `nestSite` asks for no hippos. 4. The nest work, broken off, starts with no site and finds the same nearest one again; a spot counts as failed only when her minute runs out (`:314`), which it never does.
**The open step:** how often a hippo rests that near a nest. Nest sites and pod sites are picked without knowing of each other (`NestSites`, `HippoPodFeature`), but I did not work out how often they meet.
**Fix:** let `nestSite` pass by spots with a hippo near (`byHippo`, as the basking spots do), and a mother at her nest mind only a charging hippo.

(Reader's file 03 no. 9.)

### R21-34 (C, proven): the crocodile's nest is missing from the creative menu

**Status (2026-12-21): fixed (a2f9ec9d8): it is in the menu.**

**In play (2026-12-21):** C. you look for the nest in the creative menu to place one: it is not there, though the eggs of the snail, the catfish, the bullfrog and the eagle are. Only `/give` brings it.
**Where:** `S/registry/SavannaItems.java:234`; `S/SavannaEvents.java:574-581`.
**Proof:** the item exists, with a name and a picture, but `SavannaItems.CROCODILE_NEST` is written nowhere in `SavannaEvents`. I compared every plain block item in `SavannaItems` with that file: it is the only one missing.
**Tried to refute:** no comment, plan or commit text I found says it was left out on purpose.
**Fix:** one line beside the other clutches.

(Reader's file 03 no. 10.)

### R21-35 (C, likely): after a reload, and from its spawn until its first swim, nothing keeps an otter near its water (the monitor had this fault and was mended; the otter was not)

**Status (2026-12-21): fixed (b98ce0cd4): its water is known from its spawn and saved.**

**In play (2026-12-21):** C. now and then an otter well out in the grass with no river near, wandering for good. It cannot find its way back (it looks for water within 10 blocks only), finds nothing to eat, and since it is kept while a player is within 96 blocks it holds one of the two otter places round the player, so the river itself has one otter fewer.
**Where:** `S/animal/OtterEntity.java:936-938` (the only place its home is set: while it is in the water), `:1053-1065` (set down on the bank at spawn, no home), `:1100-1116` (what is saved: its life and its hunger, not its home), `:364` (the stroll), `:3135` on (`SwimAboutGoal`), `:3028` (the skitter asks "is it within my home" only if it has one). The mended twin: `S/animal/MonitorEntity.java:1044`, `:1080`, `:1090-1091`.
**Proof:**
1. The home spot is what holds its strolls within 14 blocks of the water. Minecraft does not save a mob's home spot (round 9, R9-40), and the otter's own save leaves it out.
2. An otter on land when the world is saved, or just spawned (always put on the bank), so has no home until it is next in the water.
3. On land it strolls about every 5 seconds, up to 10 blocks any way (`RandomStrollGoal`, 1 in 50 on every second tick), but thinks of swimming only about every 16 seconds (1 in 160), and only finds water within 10 blocks. So there are about three free strolls before the first swim; once they have taken it more than 10 blocks from the water nothing leads it back.
**Tried to refute:** most otters are at the water's edge and swim within half a minute, which sets the home again: hence C and "likely", the drift itself was not measured. A curious or playful otter skitters in short bursts instead of strolling, which drifts less. Neither round 9 (part 3) nor the open list has it for the otter.
**Fix:** the monitor's own three lines: set the home at spawn, save it, set it again on load. No other change to play.

(Reader's file 04 no. 3.)

### R21-36 (C, proven): An otter, a monitor lizard and a crab kill crabs, snails and frogs the player has named

**Status (2026-12-21): fixed (96f7f4f33): the same shared rule.**

**In play (2026-12-21):** C. You put a name tag on a pet snail, crab or bullfrog; it is gone some time later, eaten.
**Where:** `S/animal/CrabPickGoal.java:344-346` and `190` (crab takes any snail), `S/animal/MonitorEntity.java:1416`
(spares a named frog, not a named crab or snail), `S/animal/OtterEntity.java:1137, 1641` (no question about names at all:
crabs, frogs, barbs and tilapia).
**Proof:** These three lists of prey have no check for a name. The bullfrog (`BullfrogGoals.java:289-297`), the crocodile,
the catfish and the giant water bug all have it, for the same animals. A crab's catch removes the snail on the spot.
**Tried to refute:** Looked for a check in the damage or in a shared place: `hasCustomName` does not appear in
`OtterEntity` or `CrabPickGoal`, and in `MonitorEntity` only for the frog. Related to R20-50 (python), but other animals.
**Fix:** the same "not named" question in these three places (and for the crab also "not held by another animal").
Changes nothing for wild animals.

(Reader's file 05 no. 3.)

### R21-37 (C, proven): A fly cloud stops the player from placing a block where it hangs

**Status (2026-12-21): fixed (b98ce0cd4): a fly cloud stops no block.**

**In play (2026-12-21):** C. At a bank or a pan you click to place a block at about head height and nothing happens, with only a few flies
there. A step aside or a moment later it works.
**Where:** `S/animal/FlyCloudEntity.java:106-115` (the constructor), size 0.6 by 0.6 in `S/registry/SavannaEntities.java:157`.
**Proof:** Minecraft marks every living creature as one that blocks building (MC `LivingEntity:279`) and refuses a block
where such a creature's box is (MC `EntityGetter.isUnobstructed`, asked by `BlockItem.canPlace`). The cloud is passed
through by everything (`noPhysics`), but that mark is never taken off; the word `blocksBuilding` is nowhere in the mod. Up
to 18 clouds hang 1.7 to 3 blocks up along the water.
**Tried to refute:** Being passed through does not matter for this check; it looks only at the mark and the box. Blocks
without a solid shape (torches, plants) are not affected.
**Fix:** `blocksBuilding = false` in the cloud's constructor. Play is otherwise the same.

(Reader's file 05 no. 4.)

### R21-38 (C, proven): About 1 in 20 of the second frogs of a spawned pair is a hidden Minecraft "baby" for its first 20 minutes

**Status (2026-12-21): fixed (b98ce0cd4): never a hidden baby.**

**In play (2026-12-21):** C. It looks like any grown frog, but its body for hitting and bumping is half size (arrows and swords pass
through its outer half), and killing it gives no experience.
**Where:** `S/animal/BullfrogEntity.java:555-557`; `D/neoforge/biome_modifier/bullfrog_spawns.json` (pairs).
**Proof:** The frog hands on to Minecraft's own first set-up, which makes every later animal of a group a baby with a 5 in
100 chance (MC `AgeableMob:35-37`); a baby has half the box (MC `LivingEntity:548-549, 3428`). The mod's own life kit says
"grown" for the same frog, and nothing in the mod looks at or undoes Minecraft's mark. The frog is the only one of these
animals built on Minecraft's farm-animal class.
**Tried to refute:** Searched the mod for `isBaby`, `setAge` on frogs and the group data: nothing. The drawing uses only
the mod's own size, so it cannot be seen by eye.
**Fix:** `setAge(0)` right after Minecraft's set-up. Does not change how the game plays.

(Reader's file 05 no. 5.)

### R21-39 (C, proven): A named tadpole loses its name when it becomes a froglet, or simply vanishes

**Status (2026-12-21): fixed (b98ce0cd4): a kept one always becomes a froglet and keeps its name.**

**In play (2026-12-21):** C. You name a tadpole. At the end of its third day it is a nameless froglet, or, with 4 bullfrogs near, it is
gone. A tadpole held on to with a name tag is the only kind a player would miss.
**Where:** `S/animal/TadpoleEntity.java:217-234`.
**Proof:** Only the "keep it" mark is copied to the froglet, not the name; and `discard()` runs whether or not there was
room for a frog. Minecraft's own tadpole copies its name (MC `Tadpole.java:238-241`).
**Tried to refute:** The "most do not make it" rule is meant for wild ones and stays; nothing excepts a named one. The
nameless froglet is still marked as kept, so it does not fade, but frogs, crocodiles and others now eat it.
**Fix:** copy the name; let a named or kept tadpole become a froglet even without room. No change for wild ones.

(Reader's file 05 no. 6.)

### R21-40 (C, proven): young fish born in the player's own pond vanish as soon as the player goes on a trip

**Status (2026-12-21): fixed (b98ce0cd4): the fry of a kept mother are kept.**

**In play (2026-12-21):** C. the player lets two or more tilapia from buckets go in a pond at home. They dig a nest and breed, and the pond has young. The player walks more than 128 blocks away and comes back: every fish born there is gone, only the ones that came out of a bucket are left. The pond never fills.
**Where:** `savanna/src/main/java/com/antcolonies/savanna/animal/TilapiaEntity.java:469-483` (the young are made), `:630-633` (who may be removed).
**Proof:** a tilapia is kept only if it came from a bucket or has a name (`AbstractFish.java:45-52` and line 632). `letOutFry` makes each young fish with its size, age and mother, but never marks it as kept, whatever its mother is. So a fish born of two kept parents counts as wild: from 96 blocks it may go, past 128 it goes at once.
**Tried to refute:** the river's wild fish are meant to go, and must. But for the player's own animals the game's own rule is the other one: a baby axolotl born of bucket parents is kept (`Axolotl.java:267`), and our own tadpole already hands it on (`TadpoleEntity.java:224-226`: a kept tadpole's froglet is kept). The young of a kept fish can be scooped up again one by one to save them, but nothing tells the player so.
**Fix:** in `letOutFry`, if the mother is kept (from a bucket, named or marked), mark each young one as kept. The local limit of 30 within 48 blocks still holds the number down. It changes play only in stocked ponds.

(Reader's file 06 no. 2.)

### R21-41 (C, proven): a mother tilapia scooped into a bucket loses her eggs, and will not breed again for days

**Status (2026-12-21): fixed (b98ce0cd4): her eggs go through the bucket.**

**In play (2026-12-21):** C. a female with a swollen throat (eggs in her mouth) looks like the best one to take home. Let out of the bucket, her throat is flat, no young come, and she waits out the rest of her four days before she can breed again.
**Where:** `savanna/src/main/java/com/antcolonies/savanna/animal/TilapiaEntity.java:590-600`; what an ordinary save keeps besides: `:565-573`.
**Proof:** a bucket keeps the fish's "Life" (sex, age, size, wait to breed) and nothing else. Her eggs, when she got them and how long she cares for young are in other entries (`Eggs`, `EggsSince`, `CaringUntil`), written only by the ordinary save. The wait to breed is in "Life", so it stays. The young already hatched and in her mouth are not lost: they swim out as she is taken (`:485-492`).
**Tried to refute:** `Bucketable.bucketMobPickup` calls only `saveToBucketTag` and then removes the fish; nothing else carries the eggs over.
**Fix:** write and read those three entries for the bucket too. No other change to play.

(Reader's file 06 no. 3.)

### R21-42 (C, proven in the code; how it looks is not seen): the catfish male never takes his place at the female's tail while they court

**Status (2026-12-21): fixed (b98ce0cd4): he is pushed gently to his place; not seen in the game.**

**In play (2026-12-21):** C. on a rainy night she leads him to the shallows. The plan has him curled round her tail. He plays the curled clip wherever he happens to have stopped, up to about 1.3 blocks from her, then swims after her when she gets farther off, and stops again.
**Where:** `savanna/src/main/java/com/antcolonies/savanna/animal/CatfishEntity.java:237-240`; `framework/src/main/java/com/antcolonies/animal/SeekMateGoal.java:104-112`.
**Proof:** each turn he is told to go to a point beside her tail with `getMoveControl().setWantedPosition`. Minecraft's fish obey that only while they are following a route (`AbstractFish.java:181`: not when the route "is done"; else the speed is set to 0, line 198). The courtship itself stops his route as it begins (`SeekMateGoal.java:110-112`), and while he does have a route, chasing her, the route sets its own point over this one. So the line never moves him. The kit's "last bit straight in" (104-107) has no effect for a tilapia or catfish for the same reason. The other fish goals know this and push the fish by hand (`BarbFeedGoal`, `DungPickGoal`, `GrazeAlgaeGoal`).
**Tried to refute:** the catfish has no swimming control of its own. The breeding itself still works: as soon as he is out of touch he gets a new route, so the courtship runs to its end and the eggs come.
**Fix:** in his half of `courting`, push him gently toward the point and turn him to her heading, as `BarbFeedGoal` does. Only the look of the courtship changes.

(Reader's file 06 no. 4.)

### R21-43 (C, proven): a catfish eats a fish out of a crocodile's or otter's jaws, or out of a water bug's claws

**Status (2026-12-21): fixed (96f7f4f33): nobody takes what another holds.**

**In play (2026-12-21):** C. an otter swims to the bank with a tilapia, a crocodile is gulping one, or a water bug hangs feeding on a barb. A hungry catfish within 14 blocks heads for that same fish, snaps, and it is gone from the other's mouth.
**Where:** `savanna/src/main/java/com/antcolonies/savanna/animal/HuntTilapiaGoal.java:243-246` (which fish it may hunt), `:206-221` (the swallow removes the fish).
**Proof:** a held fish rides its holder and is still alive and in the water. The catfish's rule asks for the kind, alive, in water, wild, near and not hidden, but not whether it is held. The bull shark (`BullSharkEntity.java:1001`), the otter (`OtterEntity.java:1640`), the crocodile (`CrocodileEntity.java:2613`) and the water bug (`GiantWaterBugEntity.java:1467`) all leave a held one alone. Being "unable to be hurt" does not help the fish, as it is removed, not hurt. The water bug holds its catch longest, 40 seconds (`FEED_TICKS` 800), and starts over with nothing.
**Tried to refute:** no holder gets stuck: the otter lets go and hunts again, the crocodile finishes its gulp with nothing in its mouth, the water bug swims back to its spot. So it only looks wrong.
**Fix:** add "not held by another" (`!t.isPassenger()`) to `huntable`. No other change to play.

(Reader's file 06 no. 5.)

### R21-44 (C, likely): a distichodus frightened close to the bank throws itself onto land and can die there

**Status (2026-12-21): fixed (b98ce0cd4): it leaps only where water lies ahead.**

**In play (2026-12-21):** C. hit one, or watch a crocodile or catfish strike beside it, where the water meets a low bank: it leaps clear of the water, lands on the grass and flops. If it does not flop back in, it dies after about 20 seconds.
**Where:** `savanna/src/main/java/com/antcolonies/savanna/animal/DistichodusEntity.java:168-187`; called at `:201-206` (hit) and `HuntTilapiaGoal.java:183-188` (half the strikes near it).
**Proof:** the leap goes straight away from whatever frightened it, 0.3 sideways and 0.55 up a tick, which carries it about 2 blocks. Nothing looks whether there is water where it comes down. A hunter comes from the deep middle and the fish feeds by reeds and mats at the edge, so "away" is often toward the bank. On land Minecraft's fish hop on the spot, 0.05 sideways at random (`AbstractFish.java:118-128`), and lose 2 of their 6 health a second once 15 seconds of air are gone (`WaterAnimal.java:36-46`).
**Tried to refute:** the plan wants the leap and says nothing of land. Not settled: how often one is near enough to a bank no more than a block high; that needs watching in the game.
**Fix:** before it leaps, look 2 blocks along the way; with no water there, leap to the side where there is, or only bolt. The leap over water stays as it is.

(Reader's file 06 no. 6.)

### R21-45 (C, proven): vultures still go back to a carcass they cannot reach, because its rotting is taken for another animal eating it (R20-83 is only half fixed)

**Status (2026-12-21): fixed (bee3830c2): only bites eaten count, not rotting.**

**In play (2026-12-21):** C. A carcass lies behind a fence. The vultures come down, stand about for half a minute, leave, and come back to the same one again and again, while a carcass they could reach lies near it.
**Where:** `S/animal/VultureGoals.java:85`, `:97-101`; `S/animal/RemainsEntity.java:331-335`; `S/animal/VultureFlight.java:152-156`
**Proof:**
1. On coming to a carcass the vulture notes how many bites are left (85). After 700 ticks without a bite it gives up, and leaves the carcass out only if no fewer bites are left than then (97-101).
2. A carcass also loses a bite by itself every 24000 / (its full bites) ticks (`RemainsEntity` 332).
3. A full-size buffalo has 38 bites, so it loses one every 631 ticks. That is always within the 700, so it is never left out. A gemsbok (28 bites, every 857 ticks) is missed in about 8 tries of 10, an impala (16 bites, every 1500 ticks) in about half.
4. The flock keeps its carcass as long as that has bites left (152), so nothing else makes it look at another.

**Tried to refute:** The other vultures of the flock each try too, and any one that is lucky leaves it out for all (`VultureFlight` 189-192), so an impala's carcass is usually left out in the end. A bull's never is, and a cow's (about 34 bites, one every 705 ticks) almost never. A vulture that cannot reach it also waits a minute before its next try (98).
**Fix:** Do not count the rot: let the carcass remember when it was last bitten (in `RemainsEntity.bite`), and leave it out if that was not since this vulture came. It changes nothing else in play.

(Reader's file 07 no. 2.)

### R21-46 (C, proven): a hare laid on an eagle's nest hangs in the air when the nest goes from under it

**Status (2026-12-21): fixed (bee3830c2): it falls when the nest goes.**

**In play (2026-12-21):** C. The male has dropped a hare on the nest and it is not eaten yet. The player breaks the nest, or its tree falls. The dead hare stays floating high up where the nest was, for up to 5 minutes, then vanishes.
**Where:** `S/animal/ScrubHareEntity.java:283-297`, `:558-563`, `:110`
**Proof:** `dropOnNest` turns its weight off (285) and marks it as nest food (295). From then on its only ending is "eaten" or 6000 ticks gone by (558-562). Nothing looks whether a nest is still under it, and with the nest gone no eagle comes to eat it there.
**Tried to refute:** The nest itself now goes properly when its support does (R13-5), but the hare is a separate animal and is not told. `letFall()`, which gives it its weight back, is called only for a hare an eagle is carrying (554; `EagleMind` 1807, 1947, 2204; `MartialEagleEntity` 501).
**Fix:** In that branch, when the block it lies in is no eagle nest any more (and its land is loaded), stop treating it as nest food and call `letFall()`. It then falls and lies as any dead hare. No other change in play.

(Reader's file 07 no. 3.)

### R21-47 (C, proven): a vulture shut in under a roof never rests by day, but hops about without end

**Status (2026-12-21): fixed (bee3830c2): it rests between tries.**

**In play (2026-12-21):** C. The player keeps a vulture in a roofed pen, or one ends up in a closed cave. Once its first rest is over it hops from place to place all day, with no rest between; where it finds nowhere to walk to, it switches between two poses every tick.
**Where:** `S/animal/VultureGoals.java:264-282`; `S/animal/VultureEntity.java:297-305`, `:171-178`; `S/animal/VultureFlight.java:221`
**Proof:** When its rest is over (`spellUntil`, 280) it tries to fly up. Under a roof `takeOff` says no (221), so it walks up to 8 blocks instead (300-302). `spellUntil` is not set again, so the tick it arrives it tries again. With no place found, `up` sets it to calm (299) and the next tick sets it back to perching (268); each change starts a new clip (176-177).
**Tried to refute:** Walking out from under a roof is meant, and under a tree or an overhang it is soon out. Only a place closed all round keeps it going. Night, rain and the morning stop it (269-277).
**Fix:** When it could not fly up, give it a new rest (set `spellUntil` some 10 to 20 seconds on). It still walks out from under a tree, a little more slowly.

(Reader's file 07 no. 4.)

### R21-48 (C, proven): a python that is still growing jumps into another shape every two or three minutes

**Status (2026-12-21): fixed (c852fb567): its laid line is kept as it grows.**

**In play (2026-12-21):** C. you watch a young or half-grown rock python (about one in six pythons that come by themselves) crawl or lie stretched out round a bend. Once every two to three and a half minutes its whole body, all but the head, is somewhere else from one moment to the next: in a straight wavy line behind its head, through a bush, a wall or over a ledge if one is there, instead of along the way it came.
**Where:** `framework/.../entity/body/RailedSnake.java:70-84` and `:101-103`; `framework/.../animal/AnimalLife.java:137-153`; `RockPythonEntity.java:872-874`; `data/antcolonies/animal_life/african_rock_python.json`.
**Proof:**
1. A growing animal's size is set anew every 200 ticks, but only once it has changed by more than 0.005 (`AnimalLife:152`). A python goes from 0.5 to 0.7 of its size in 6 game days and to its full size in 6 more, so a step comes about every 4,000 ticks (200 s) as a young one and every 2,500 (125 s) as a teen.
2. Every step is over the limit of 0.001 in `RailedSnake:70`, which throws the laid line away and makes a new one.
3. The new line is laid by `rail.start(...)`: straight behind the head along its heading, in the "lying" wave from its own beginning. The way the head really came is lost.
4. `if (anew) System.arraycopy(now, before)`: the change is shown at once, with no easing.
**Tried to refute:** coiled, asleep or eating, the line is not used (`railed()`), so nothing is seen then; it needs the python to be lying out or on its way, which it is through the evening and the night. The weight that hands the body between clip and line (`railWeight`) stays at 1 through the step, so it does not hide it. `docs/plans/python-rail.md:162` and rounds 14 and 20 name "laid anew on growth" as a fact, but not that it shows; no open bug names it.
**Fix:** on a small change of size keep the line and only set its new size (`rules.scale`, and `SnakeRail`'s own `wide` and `thick`, set once at `SnakeRail.java:123-124`); lay it anew only for a big change (say over a tenth: an egg, a command). No change to how the game plays.

(Reader's file 08 no. 2.)

### R21-49 (C, likely): where a river bends tightly round an oxbow lake, the river's low strip is cut away right beside the lake, and its water stands open like a glass wall

**Status (2026-12-21): fixed (99f320450): an oxbow keeps 6.5 blocks from the river.**

**In play (2026-12-21):** C. a crescent lake with one to three blocks of its edge missing on the river side: a face of still water a block over the strip, nothing holding it. The first time anything changes beside it (the player digs or places a block, a plant grows) it starts to run over the strip into the river and keeps running.
**Where:** `savanna/src/main/java/com/antcolonies/savanna/worldgen/OxbowFeature.java:212`, `:280-300`, `:311`, `:395-413`; `savanna/src/main/java/com/antcolonies/savanna/worldgen/RiverBankFeature.java:150-166`, `:203-211`
**Proof:** The oxbow is laid first (step `lakes`), the river's bank after it (step `local_modifications`), in the same chunk and in every neighbour made later. The oxbow only keeps its LAKE columns more than 5 blocks from the river (`:212`, so from 5.1). The rim columns beside them are not checked (`:280-300`), and `holdWater` makes the sides solid only at that moment (`:311`). Then `bank` cuts every soft column nearer than `4 +- 0.21` from the river's edge, that is up to about 4.7 blocks from the river water, down to the river's own height (`:150-166`). A lake column 5.1 from the river (5 along, 1 across) has its neighbour at 4.1: that neighbour is cut to height 62 while the lake's water stands at 63 or higher. Minecraft gives water put down while land is made no first tick (`WorldGenRegion.setBlock` only marks blocks with `hasPostProcess`), so it hangs until a neighbour changes.
How often: I copied the two shape rules into a small script on a flat floodplain. 0 of 118 lakes opened on a straight river or a bend of radius 40 or more; 4 of 44 on a bend of radius 25. So it needs a hairpin, a side arm or a fork near the oxbow. On a wide sand bank (up to 10 blocks) the same thing reaches farther (`sandBank`, `:207-210`, takes the land down to 63), but only where the lake's water stands at 64 or 65, and the floodplain is nearly always 63 there.
**Tried to refute:** the lake's own columns are safe (water over the bed is not air, `:157`). A neighbour chunk made BEFORE the oxbow is safe too: its strip is already cut and `holdWater` raises it again. The oxbow's own bank box keeps 6 or more blocks along the line it was laid from, which is why straight rivers never show it. Not settled: how often the real rivers bend that tightly beside an oxbow site.
**Fix:** in `OxbowFeature.java:212` keep lake columns more than 6.5 blocks from the river (instead of 5), so the rim is always past the strip. A few lakes get one block narrower at the ends; nothing else changes.

(Reader's file 09 no. 1.)

### R21-50 (C, proven): dead river catfish and tilapia lie on the bottom of rain pans, which have no fish

**Status (2026-12-21): fixed (99f320450): no fish bones in rain pans.**

**In play (2026-12-21):** C. in a pan out on the open savanna the player finds a rotting or bitten catfish or tilapia on the mud, though no fish can live there.
**Where:** `savanna/src/main/java/com/antcolonies/savanna/worldgen/RiverRemainsFeature.java:53-54`, `:70-72`
**Proof:** the remains are laid in any column of the group `savanna_waters`, which holds the rivers, the floodplain AND all the dry savannas. The water is looked for from 6 blocks over sea level down (`:70`), so every pan whose water stands at height 68 or lower counts. The algae, laid by the same rule a moment before, was given a second check that leaves the open savanna out (`RiverAlgaeFeature.java:43-46`, "a pan lays its own thin algae"); the remains never got it. One chunk in five that has such water gets one or two. The plan says pans have "no catfish or crocodiles" (`docs/plans/oxbows-and-pans.md` step 5) and `RiverZones` calls them "the fishless pans" (line 84).
**Tried to refute:** looked for another gate: `BigSavanna.lives` only asks if the savanna is big; nothing else asks for the river. Pans higher than 68 are safe.
**Fix:** the same check as the algae's: `&& !MudSites.dryLand(biome)`. No change to the rivers and oxbows.

(Reader's file 09 no. 2.)

### R21-51 (C, proven): `/locate biome antcolonies:steppe_river` freezes the world for a while and then says there is none, even while you stand in it

**Status (2026-12-21): open (02b725ed5): needs a step into Minecraft's own biome search; `/locate structure antcolonies:river_groves` finds the river.**

**In play (2026-12-21):** C. the game offers the name when typing `/locate biome`, F3 shows it at the highland's rivers, but the command stops the server while it looks through the whole 6,400 block circle and then answers that it could not find one "within reasonable distance".
**Where:** `savanna/src/main/java/com/antcolonies/savanna/worldgen/SavannaRegion.java:119-126` (the entry "farther off than any climate")
**Proof:** the entry only makes the world KNOW the biome; no climate ever answers it (offset 100), and the river's carver paints it onto the finished chunk instead. Minecraft's `/locate biome` (`LocateCommand.locateBiome` -> `BiomeSource.findClosestBiome3d`) does not look at chunks, only at what the climate answers: the name is in `possibleBiomes()`, so it does not stop early, and then it asks 401 x 401 places at every 64 blocks of height, about a million climate questions on the server's own lane, and finds nothing.
**Tried to refute:** the other biomes of the mod (dry savanna, thornveld, flats, steppe, floodplain, savanna river) all come from the climate table and are found normally. Nothing in the mod steps into the command. How long the freeze is was not measured.
**Fix:** the smallest is to know it: use `/locate structure antcolonies:river_groves` or `/locate biome antcolonies:rocky_steppe`. A real fix is a small step into `findClosestBiome3d` that asks the highland's own river lines for this one name. No change to play.

(Reader's file 09 no. 3.)

### R21-52 (C, likely): a warthog burrow dug over a chunk's edge gets a tree or a boulder planted in it when the next chunk is made

**Status (2026-12-21): fixed (02b725ed5): a burrow keeps off planned trees and mounds, a boulder off a burrow; a thorn bush may still root on a burrow's roof.**

**In play (2026-12-21):** C. now and then a new family's burrow has a young tree growing out of its roof or its trench, or a rock lying across the way in; the family cannot use it.
**Where:** `savanna/src/main/java/com/antcolonies/savanna/worldgen/WarthogFamilyFeature.java:199-210`; `savanna/src/main/java/com/antcolonies/savanna/animal/WarthogBurrow.java:386-411`, `:419-461`; `savanna/src/main/java/com/antcolonies/savanna/worldgen/BoulderFeature.java:72`, `:137-143`; `savanna/src/main/java/com/antcolonies/savanna/worldgen/ThornThicketFeature.java:54`
**Proof:** the burrow's top lies 2 to 13 blocks into its own chunk (`EDGE`), and the burrow runs up to 12 blocks on from there, so more than half reach into the next chunk. The dig looks only at the blocks that are there now (`unfit`). If the next chunk is not finished yet, its trees and rocks are not there to see. When that chunk is made, the boulders and thorn thickets ask only about THEIR OWN chunk ("is something dug in this chunk", `dug(level, x0 >> 4, z0 >> 4)`), not the chunk beside, and the trees ask nothing: `GiantTreePiece.cutAway` stops a tree only where the hole under its trunk is 2 blocks of air deep, so over the tunnel's roof, the bank and the shallow end of the trench it stands. The mounds are the one thing the dig asks for ahead of time (`nearMound`).
How often (worked out, not measured): about 1 burrow in 40; young trees stand in about 1 chunk in 4 of the woodlands, boulders in 1 in 13 of the dry lands, and the chunk beside must be the later one.
**Tried to refute:** in its own chunk nothing goes wrong (the burrow is dug last, step `top_layer_modification`, on level free ground). A spider's burrow never leaves its chunk. Not settled: what the family does then; it may dig a second one by its own rule, which would leave only the odd look.
**Fix:** in `dig`, refuse a place near a tree that is planned but not up yet (`RaisinBushFeature.near(level, ...)` already gives the planned trees round a chunk), and let `BoulderFeature.dug` ask the 3 by 3 chunks for warthog sites. A few boulders fewer; nothing else changes.

(Reader's file 09 no. 4.)

### R21-53 (C, likely: the unchecked side is proven, a step just there is not measured): a wide rain pool in the steppe's flat granite is not checked on its outermost side, so its water can run out over a step

**Status (2026-12-21): fixed (99f320450): a wide pool is checked on every side.**

**In play (2026-12-21):** C. now and then a small rain pool in the bare granite has water running out of one side.
**Where:** `savanna/src/main/java/com/antcolonies/savanna/worldgen/RockPools.java:30-32`, `:45-57`
**Proof:** the half-width is `wide * longer`, at most 2.0 x 1.6 = 3.2 (:30, :32). The check walks only 3 columns out each way (:45-46). With a half-width of 3 or more the column 3 out is dug as pool (:54), and its rim 4 out, which the rule at :48 would count as rim ((4-1)/3.2 is under 1), is never looked at.
**Tried to refute:** a smaller pool (half-width under 3) is right: its rim is at most 3 out. Where the granite is flat 4 out nothing happens. About 1 pool in 100 is that wide (my sum), half are wet, and it needs a step just there: rare.
**Fix:** walk 4 columns out instead of 3. No change to play.

(Reader's file 10 no. 1.)

### R21-54 (C, likely: that it can is proven, how often is my rough sum): Minecraft's own water and lava springs still break out of the walls of the steppe's gorges, big caves and kopje caverns

**Status (2026-12-21): fixed (02b725ed5): no Minecraft springs in the rocky steppe and its river (its deep caves lose them too).**

**In play (2026-12-21):** C. now and then a stream of water pours out of a bare cavern wall and floods the room it was built for (washing off the ferns, the salt crust and the like), or lava runs out of a cave or gorge wall into the lake, the river or among the trees, which it can set alight.
**Where:** `savanna/src/main/resources/data/antcolonies/worldgen/biome/rocky_steppe.json` and `steppe_river.json` (both keep `minecraft:spring_water` and `minecraft:spring_lava` in their fluid springs step); no file in `neoforge/biome_modifier` takes them out, though `no_savanna_lava_pools.json` takes out the lava pools for the same lands
**Proof:** the springs come in the `fluid_springs` step, after the kopje caverns (`surface_structures`) and the big caves (`strongholds`) are laid. `SpringFeature.place` puts one wherever one side of a block is open and the block over it, under it and its other three sides are stone, andesite, tuff, calcite or dirt, and sets it running (`scheduleTick`). The highland's own bands are andesite, dripstone or tuff (`SteppeRiverCarver.java:84-87`; the skin of the big caves is the same, `HighlandCavePiece.java:112`), a kopje cavern's wall is mostly tuff (`KopjeCavernShape.java:277-287`). Minecraft tries 25 water springs in a chunk evenly up to height 192, and 20 of lava, most of them deep.
**Tried to refute:** in the flat savannas there are hardly any such walls, so it does not show there; here the walls are the point. Dripstone in the bands stops many: my sum is about 1 water spring in 7 big caves or caverns, so most steppes get one or two, and lava about a sixth as often. The dry ground laid after them (`dry_ground`) does not clear them.
**Fix:** a biome modifier that removes both springs from `rocky_steppe` and `steppe_river`. Takes Minecraft's springs out of the deep caves under these lands too; nothing else changes.

(Reader's file 10 no. 3.)

### R21-55 (C, proven; how often not counted): anything lying on a dead log keeps the wood under it from ever crumbling

**Status (2026-12-21): fixed (89a0b3f78): a log crumbles under what lies on it.**

**In play (2026-12-21):** C. a log crumbles to pulp, but here and there a piece of it 1 to 3 blocks high stays, with a fallen branch (or the player's torch or carpet) on top. Those pieces stay for good.
**Where:** `S/tree/HeartRot.java:346-367`; `S/tree/Forest.java:1172-1182`, `:1631-1644`; `S/tree/TreeFall.java:393-394`, `:456-458`; `S/registry/SavannaBlocks.java:134-136`
**Proof:** 1. The look at a column starts one block over the log's top. The first thing there that is not the log's own, not air and not replaceable ends the look ("the ground under the log", 365), before any wood was met. 2. The column still counts as done (1176), and at the end the record goes. 3. A fallen branch is such a block: it has a place of its own on any firm top, and is not `replaceable`. The game puts them there itself: as a tree lands, the log is laid first (393) and then each broken stub drops as a branch straight down onto the first solid thing under it (394, 458, 1636-1639), which near the log's end is the log; and a living tree beside a log sheds branches onto it for the 90 to 150 days a sound log lies.
**Tried to refute:** Only the mud of termites over the log has a rule (362). Termites eat branches, but only where a colony reaches. A branch needs 2 or 3 level full blocks in a row, so many stubs miss the log and lie beside it: this is why I do not say how often.
**Fix:** stop at "the ground" only after some wood of this column was met, or when the look is under the log's lowest block as laid; what lay on top drops by its own rule. No change to how it plays.

(Reader's file 11 no. 4.)

### R21-56 (C, proven): in creative, the middle mouse button on nearly any block of a thorn tree gives nothing

**Status (2026-12-21): fixed (9028d0287): it gives the wood, root or leaves.**

**In play (2026-12-21):** C. the player building in creative points at the trunk, a bough or the crown of an umbrella or camel thorn and presses the middle mouse button to get that wood or those leaves. Nothing comes to the hand. The same on every trunk and bough of the shepherd's tree, corkwood, rock fig, the river trees and the dead leadwood; only the newer trees' leaves (not the shepherd's tree's) and the baobab, fig, palm and mopane answer.
**Where:** `S/block/AcaciaTrunkBlock.java`, `AcaciaLimbBlock.java`, `CubeWoodBlock.java`, `AcaciaRootBlock.java`, `AcaciaHangingBlock.java`, `AcaciaLeavesBlock.java`; Minecraft's `Block.java:447-449`; compare `S/block/bush/PlantGuardBlock.java:157`
**Proof:** The button asks the block for its item (`getCloneItemStack`), and Minecraft's answer is "this block's own item". These blocks have no item (their logs and leaves are other blocks), so the answer is empty. Of all the mod's blocks only the bushes, the flats' plants and the giant mushroom give an answer of their own. The same fault was found on the bushes (R18-15).
**Tried to refute:** The blocks are left without items on purpose (a comment in `SavannaItems` says so), but the thing they stand for has one, and chopping them gives it.
**Fix:** answer with what chopping gives: the kind's log for trunk and boughs (bleached or charred where it is), its leaves for the crown.

(Reader's file 11 no. 7.)

### R21-57 (C, proven): a reed planted in water two blocks deep stays a stub under the water for good

**Status (2026-12-21): fixed (99f320450): it grows up through it (test `aReedInWaterTwoDeepGrowsUpThroughIt`).**

**In play (2026-12-21):** C. you plant papyrus/reeds in water 2 blocks deep, where the game lets you, and only one block stands on the bed under the surface. It never grows, though a reed planted at the water's edge or in water 1 deep grows 2 to 3 blocks over the water. A reed of new land standing in 2 deep water that you cut at its second block (still under water) never comes back either.
**Where:** `savanna/src/main/java/com/antcolonies/savanna/block/ReedBlock.java:94-101` (planted as one block), `:180-184` (`rootsHere` allows water 1 or 2 deep), `:213-219` (`fullHeight` counts the blocks under water), `:238-245` (`grow`).
**Proof:** `grow` asks `level.isEmptyBlock(up)`, which in Minecraft is `getBlockState(pos).isAir()` (`LevelReader.java:97-99`). Over the bottom block in 2 deep water stands WATER, not air, so `grow` returns false every time. Nothing else makes a column taller: only new land's `RiverPlantsFeature.reedColumn` puts blocks into water. Happens every time in water 2 deep.
**Tried to refute:** the note over the class and `DEEPEST` = 2 say 2 deep is meant; the water-filled state exists (`WATERLOGGED`), and new land uses it; no bone meal or other way in; the planting rule does not refuse the spot.
**Fix:** in `grow` also accept a still water source over the top and set `WATERLOGGED` true on the block put there. Play changes only in that such reeds grow as the rest do.

(Reader's file 12 no. 1.)

### R21-58 (C, proven by reading): animals smaller than their kind's full size drop through wet mud to the block's bottom each time the land is loaded

**Status (2026-12-21): fixed (c852fb567): its box has its own size from the first tick; a player crawling in wet mud is not covered.**

**In play (2026-12-21):** C. leave and come back (or reload the world) where a grown female crocodile, a buffalo calf or a half-grown warthog stands or lies in wet mud. It drops about two thirds of a block and is drawn deep in the ground, a small one or a lying crocodile nearly out of sight and out of reach of a hit, until it next walks and steps out. (Young born beside a mother are measured at once since R20-37, `HomeGroup.java:111`, so birth is fine; loading is not.)
**Where:** `savanna/src/main/java/com/antcolonies/savanna/block/SavannaMudBlock.java:128-170` (the mud's floor goes by the body's size: `weightSink`, `getCollisionShape`), `framework/src/main/java/com/antcolonies/animal/AnimalLife.java:145-156` (`apply` sets the size but does not have the body's box made anew) and its `load`.
**Proof:**
1. Minecraft makes every entity with its kind's full box (`Entity.java:253`) and gives it the scaled box only at the END of its first tick, after it has moved (`LivingEntity.java:2493` `aiStep`, then `2574-2578`).
2. So in the first tick the mud's floor is the big body's lower one. The crocodile's kind is 0.9 x 0.6: sinks 6 pixels. A grown female is 0.70 to 0.85 of that (`animal_life/crocodile.json`); from 0.76 up she sinks 5. Saved standing (her saved fall speed is Minecraft's usual -0.078), she moves down to the 6 pixel floor.
3. Then her box gets its right size and her floor is 1 pixel OVER her feet. A floor 11, 13 or 9 pixels high is one plain box in Minecraft (`Shapes.java:59-65`, no eighths), and `VoxelShape.collideX` (`:272-283`) looks only at parts of the shape under the part the feet are in: none. So nothing stops her before the bottom of the mud block.
4. The same sum: a buffalo calf (kind 1.6 x 1.9, sinks 8; a calf 0.35 to 0.45 of it sinks 5; in sticky mud 3 against 4 up to 0.51), a warthog of 0.45 to 0.51 of a boar's size. Those whose floor is 12 pixels high (the smallest young, small female crocodiles) stop 4 pixels too low instead of falling through.
**Tried to refute:** `liftOnto` only runs when the mud dries; `load` ends in `apply`, which only sets the attribute; of the animals only the hyena asks for its box at once on loading (`SpottedHyenaEntity.java:242`, its note says "not a tick after a load"), the impala and gemsbok by their look; the mud is not "suffocating" (its floor with no creature is not a whole block), so nothing pushes or hurts them; crocodile, buffalo and warthog step a full block, so they do come out when they next walk, hence C.
**Fix:** in `AnimalLife.apply`, after setting the size, call `mob.refreshDimensions()` (it reads the size straight away). No change to how the game plays. (A player who starts to crawl while standing in wet mud meets the same sum, 6 pixels against 5; a lift in the mud's `entityInside` for feet under one's own floor would cover both.)

(Reader's file 12 no. 2.)

### R21-59 (C, proven): when a rain pool on the granite dries up, a lily pad or lotus on it is left hanging in the air

**Status (2026-12-21): fixed (99f320450): they drop when the pool dries.**

**In play (2026-12-21):** C. you put a lily pad (or a blue Nile lotus) on a rain pool of a kopje or of the flat rock. After some dry days the pool empties at once and the pad stays a block over the bare rock, floating, until you break something beside it or rain fills the pool again.
**Where:** `savanna/src/main/java/com/antcolonies/savanna/block/ground/RockPoolBlock.java:47-58` (line 53).
**Proof:** the pool's water is changed to air with `UPDATE_CLIENTS` only and no neighbour is told. A lily pad (`WaterlilyBlock`, a `BushBlock`) and the lotus (`GrownLilyBlock.java:171-175`) look at the water under them only when a neighbour tells them of a change; neither asks on a random tick (`BlueNileLotusBlock.java:263-276`). The pool does dry with a pad on it: the water block under it is still plain water and `isRainingAt` two blocks up says no rain. Needs a player to plant one; new land lays neither there.
**Tried to refute:** the flag is chosen so the water does not run back in, but that holds only while part of the pool still has water; nothing else tells the pad. Things standing IN the pool's block (pebbles, eggs) are not plain water and stay as they are.
**Fix:** once the whole pool is empty, let each block over it check its footing (for a changed column, `updateShape` of the block over it, or drop it if it can no longer stand). No change to play.

(Reader's file 12 no. 3.)

### R21-60 (C, proven): shears and Silk Touch give nothing from the leaves of nine trees

**Status (2026-12-21): fixed (a2f9ec9d8): the leaves come whole.**

**In play (2026-12-21):** C. The player shears the leaves of a corkwood, rock fig, river willow, waterberry, wild olive, river bushwillow, fever tree, mopane or shepherd's tree, as in Minecraft, to build with them, and gets nothing (or a seedling or a stick by luck). The leaves of the acacias, the baobab and the sycamore fig do come off whole. Eight of the nine have a leaf item in the creative menu that survival can never get; the shepherd's tree has none at all.
**Where:** `savanna/src/main/resources/data/antcolonies/loot_table/blocks/` : `corkwood_leaves`, `rock_fig_leaves`, `river_willow_leaves`, `waterberry_leaves`, `wild_olive_leaves`, `river_bushwillow_leaves`, `fever_tree_leaves`, `mopane_leaves`, `shepherds_tree_leaves` (`.json`); compare `fig_leaves.json`
**Proof:** The first choice in `fig_leaves.json` is "shears or Silk Touch: the leaf block itself". The nine files begin at the second choice (seedling 1 in 20, then stick 1 in 50); none names shears or Silk Touch. A drop table is all these blocks have: their code gives no drops of its own, and no recipe makes a leaf block.
**Tried to refute:** No plan says these leaves are not to be had (searched all of `docs/plans` and `docs/DESIGN.md` for shears and silk touch).
(Reader 11 found this too: `11-tree-placing.md` 5.)
**Fix:** Put the same first choice into the eight files whose leaf has an item; give the shepherd's tree leaves an item too, or leave that one. It changes play only for who shears leaves.

(Reader's file 13 no. 2.)

### R21-61 (C, proven): being killed by a falling tree or branch soon after a fight shows a code name in the chat

**Status (2026-12-21): fixed (a2f9ec9d8): a whole sentence.**

**In play (2026-12-21):** C. A lion or another player hits you, and within a few seconds a tree or a dead branch comes down and kills you. The death screen and the chat read "death.attack.antcolonies.falling_tree.player" and not a sentence. With no fight before it, the sentence is right.
**Where:** `savanna/src/main/resources/assets/antcolonies/lang/en_us.json:92-93`; `tree/TreeFall.java:510`, `tree/Forest.java:1583`
**Proof:** Both hits are made with no attacker. For such a hit Minecraft (`DamageSource.getLocalizedDeathMessage`, lines 80 to 85) looks whether the dead one was lately hurt by a player or a mob (`LivingEntity.getKillCredit`, 1814) and if so asks for the sentence's name with `.player` at the end. The language file has that second sentence for the thorns (line 118) but not for the tree and the branch.
**Tried to refute:** No other language file has it; Minecraft shows the bare name when a sentence is missing.
**Fix:** Two lines, such as "%1$s was crushed by a falling tree while fighting %2$s". Play does not change.

(Reader's file 13 no. 3.)

### R21-62 (C, proven): the recipe book never shows 33 of the mod's 57 recipes

**Status (2026-12-21): fixed (23c8dd1e4): every recipe unlocks by having its main ingredient.**

**In play (2026-12-21):** C. A player gathers corkwood logs, tsamma melons, truffles, savanna stone or a catfish and opens the green recipe book: nothing of the mod's is there, though Minecraft's own logs, stone and fish would have put their recipes in it. All twelve plank recipes are missing, so the book gives no sign that these logs can be used at all. Once the player has made a thing by hand it does appear. The camel thorn's and baobab's doors, stairs, boats and signs do show up by themselves.
**Where:** `savanna/src/main/resources/data/antcolonies/advancement/recipes/` (24 files, for the two old woods only)
**Proof:** Minecraft puts a recipe in the book when a hidden "advancement" whose reward is that recipe is met. I set the 24 such files against the 57 recipes: the other 33 have none (12 for planks, 2 for the savanna stone slab, 12 for cooking, 7 for melon slices, seeds, truffle slices and milkweed string). No code in the two mods hands recipes out.
**Tried to refute:** Making the thing once does unlock it (Minecraft hands the recipe over when the result is taken), and cooking works without the book, so nothing is lost for good.
**Fix:** One small file per recipe, as the 24, best written by a script. Play does not change.

(Reader's file 13 no. 4.)

### R21-63 (C, proven): the composter takes nothing of the mod's, and a dispenser throws its boats and fish bucket out as items

**Status (2026-12-21): fixed (ed05788a7): the composter takes the savanna's plants, a dispenser launches its boats and empties its fish bucket.**

**In play (2026-12-21):** C. A player with a chest full of savanna seeds, seedlings, leaves, dry grass, berries and melon slices holds them to a composter: nothing happens, where Minecraft's own seeds, leaves, grass, berries and slices make bone meal. And a dispenser facing water, loaded with a camel thorn or baobab boat, or a bucket of tilapia, spits out the item; with Minecraft's boats and fish buckets it sets the boat on the water and lets the fish swim.
**Where:** `savanna/src/main/resources/data/neoforge/data_maps/item/` (only `furnace_fuels.json`; no `compostables.json`); no `DispenserBlock` anywhere in the two mods' code
**Proof:** The composter reads its list only from the `compostables` data map (`ComposterBlock.getValue`, 488 to 492) and Minecraft's list names its own items one by one (lines 77 to 162), not by group. A dispenser looks the item up in a table and, not finding it, throws it (`DispenserBlock.java:51-53, 113`); Minecraft fills in its own boats and buckets one by one (`DispenseItemBehavior.java:208-250`), NeoForge fills in only spawn eggs (`DeferredSpawnEggItem.java:84`). Neither mod adds a line to either.
**Tried to refute:** No plan or decision mentions either; searched `docs` for both words.
**Fix:** One data file for the composter (leaves, seedlings, seeds, grasses, fruit), and four boats and one bucket signed up at start. Small, and it changes play only for who uses these machines.

(Reader's file 13 no. 5.)

### R21-64 (C, proven): a raisin bush can never be planted or placed, not even in creative

**Status (2026-12-21): fixed (02b725ed5): raisin berries plant a sprout, as sweet berries do (test `aRaisinBerryPlantsASprout`).**

**In play (2026-12-21):** C. The player likes the raisin bushes and wants one by the house. Picking one gives berries and raisins, breaking it gives sticks and the fruit, and neither the berries nor the raisins can be put in the ground. There is no seed, no bush in the creative menu, and the middle mouse button on a bush gives nothing. A bush that is dug away never comes back. Every other bush, flower and pan plant of the savanna has a seed, bulb or cutting that plants it.
**Where:** `S/registry/SavannaItems.java:281-284` (both fruits are plain food), `S/registry/RaisinBushBlocks.java:24-39` (three blocks, no item), `data/antcolonies/loot_table/blocks/raisin_bush.json` (sticks only), `S/block/bush/RaisinBushBlock.java:350-357` (adds the fruit)
**Proof:** I followed every use of the three blocks: new land (`worldgen/RaisinBushFeature.java:325, 333`), a young one growing up (`RaisinBushYoungBlock.java:80, 87`), a burned one sprouting again (`RaisinBushBlock.java:261`) and the test command. No item places one, and `getCloneItemStack` is not answered by any of the three, so Minecraft's own answer (the block's item, which it has not) is empty.
**Tried to refute:** `docs/plans/raisin-bush.md:224-228` says what breaking and picking give and that a sprout breaks to nothing; it never says a bush cannot be planted. The command can place one, which is no survival way.
**Fix:** Let the raisin berries plant a sprout on the ground a bush can stand on, as sweet berries do. It changes play: bushes can be farmed.

(Reader's file 13 no. 6.)

### R21-65 (C, proven): the swords and tridents made for insects and water animals do nothing more to the mod's

**Status (2026-12-21): fixed (ed05788a7): entity tags; termites and Matabele left out.**

**In play (2026-12-21):** C. A player hits a king baboon spider, a cricket or a bee with a Bane of Arthropods sword, or a crocodile, shark or catfish with an Impaling trident, and it hurts them no more than a plain one, though the same weapon does its work on Minecraft's spider and cod. Most of the insects have so little life that one blow kills them anyway; it shows on the spider (8 health), the catfish (12), the crocodile (40) and the shark (50).
**Where:** `savanna/src/main/resources/data/minecraft/tags/entity_type/` (only `can_breathe_under_water.json`)
**Proof:** Both enchantments ask whether the animal is on a list: `sensitive_to_bane_of_arthropods` (which is `arthropod`) and `sensitive_to_impaling` (which is `aquatic`). Minecraft's lists name its own animals; neither mod adds one, and no code asks for the enchantments.
**Tried to refute:** Searched both mods' code and lists and all of `docs` for the lists and the enchantments: nothing.
**Fix:** Two small list files, the insects and spider in `arthropod`, the fish, shark, tadpole, water bug (and, a pick, the crocodile) in `aquatic`. Play changes only with those weapons.

(Reader's file 13 no. 7.)

### R21-66 (C, proven): three items are missing from the creative menu

**Status (2026-12-21): fixed (a2f9ec9d8): all three are in it.**

**In play (2026-12-21):** C. In creative the player finds figs and doum nuts but not the green fig and green doum nut that come off an unripe bunch, and every kind of eggs and nests but the crocodile's.
**Where:** `S/SavannaEvents.java:414-690` (the menu's lists); `S/registry/SavannaItems.java:234, 276, 339`
**Proof:** I set all 232 named items against the lists: these three are the only ones in none.
**Tried to refute:** No comment or plan says they are left out on purpose. The green fruits are not food, but the plan makes them items (`docs/plans/floodplain-trees.md:73`). (The nest alone is also reader 3's finding 10.)
**Fix:** Three lines in the menu's lists. Play does not change.

(Reader's file 13 no. 8.)

### R21-67 (C, proven): singing insects fall silent and stay silent after the Ambient slider has been at 0 for a while

**Status (2026-12-21): fixed (0d58e8471): the insects sing again; a dust devil already there when the Weather slider was at 0 stays silent for its last seconds: left, not worth a moving part.**

**In play (2026-12-21):** C. the player turns "Ambient/Environment" all the way down, plays on, and later turns it up again. The cicadas and crickets that were singing the whole time stay silent (up to three of each kind) until each stops its song or the player walks more than 31 blocks away; while they are "in the list" no other insect of that kind may take their place either, so the savanna is mute round him. The same with a dust devil and the Weather slider, but one lives only 16 to 24 seconds.
**Where:** `savanna/src/main/java/com/antcolonies/savanna/client/InsectVoices.java:59`, `:65`, `:111`; `client/dust/DustDevils.java:51` (its sound is started once, when it is first met).
**Proof:** Minecraft, with a slider at 0, drops the sound's channel but leaves it in its two other lists (`SoundEngine.java:326-328`: only `instanceToChannel` is cleaned), so `isActive` (`:400-407`) stays true for ever and the sound's `tick` still runs. `InsectVoices` line 59 drops a voice only if it `isStopped` or not `isActive`: neither happens. Line 65 then refuses that insect a new voice and counts it to the three.
**Tried to refute:** this is R19-4, which was fixed for the grove's voices, the falls, the flies and the swarms (each now ends itself while muted: `GroveVoices.muted`, `FlyBuzzSound.muted`). `InsectVoices` was left out. Turning the slider down and up inside one pause menu is harmless; it needs one tick of play at 0.
**Fix:** the same line as the others: in `onTick` start none, and in `Voice.tick` stop, while the Ambient slider is 0. No change to play otherwise.

(Reader's file 14 no. 1.)

### R21-68 (C, proven): far from the world's middle the cave light beams tremble as one walks

**Status (2026-12-21): fixed (0d58e8471): the beams keep exact places.**

**In play (2026-12-21):** C. past some hundred thousand blocks from the middle, the light shafts in caves and their pools of light on the floor jitter in small steps against the rock while the player moves (steps of 0.8 cm at 100,000 blocks, 3 cm at 500,000, 6 cm at 1,000,000). The dust motes in the same beam stand steady.
**Where:** `client/dust/CaveBeamVolume.java:145-155` (the shape is kept as `float` world places), `client/dust/CaveSunbeams.java:245`, `:456-463`, `:486-502`.
**Proof:** a `float` has 24 bits, so near 100,000 it can only hold steps of 1/128 block, and both the beam's corners and the eye (`(float) eye.x`, line 245) are rounded to that before they are taken from each other. The eye's rounding jumps as the player walks, and the whole beam with it.
**Tried to refute:** every other drawing in the dust folder, the bees and the falls takes the eye away in `double` first (motes: line 350). BUGS 611 was this same fault for the bees.
**Fix:** keep the arrays as places from the beam's own middle (small numbers) and take the eye from that middle in `double` once a beam.

(Reader's file 14 no. 2.)

### R21-69 (C, proven): mud never shows on the outer layer of a player's skin

**Status (2026-12-21): fixed (9fedf22b6 and c2e0fab9a): the outer layer carries the mud, the picture script paints it so.**

**In play (2026-12-21):** C. a player whose skin has a painted outer layer (jacket, sleeves, trouser legs, as most downloaded skins do) wades through mud and looks clean, or muddy only where the outer layer has holes, both to others and on his own arm in first person.
**Where:** `savanna/src/main/resources/assets/antcolonies/textures/entity/player_mud_full.png` and `player_mud_low.png`; drawn by `client/MudPlayerLayer.java` and `client/SavannaMudClient.java` (`onRenderArm`, only `rightArm`/`leftArm`).
**Proof:** I measured the pictures: the inner arm, body and leg areas are about 63% painted; the areas of the hat, jacket, both sleeves and both trouser legs are 0 pixels, all of them, in both pictures. The outer layer stands a quarter pixel off the body, so it covers the mud beneath.
**Tried to refute:** the third-person layer draws the whole player model with the mask, outer parts included, but those parts of the mask are empty. In first person the outer sleeve is drawn by Minecraft (`PlayerRenderer.java:217`) and the mask goes only on the inner arm.
**Fix:** copy each mask area onto its outer area in the two pictures, and draw the mask on the sleeve too in `onRenderArm`. The mud would then sit on the outer layer; where a skin has no outer layer it would be drawn a quarter pixel off the body, which can hardly be seen.

(Reader's file 14 no. 3.)

### R21-70 (C, proven): the mud on an invisible animal stays in sight

**Status (2026-12-21): fixed (9fedf22b6): no mud on an invisible animal.**

**In play (2026-12-21):** C. a muddy buffalo, hippo, warthog, crocodile, monitor, otter, bullfrog or crab hit by a splash potion of invisibility goes, but its coat of mud is still drawn, an empty muddy shell walking about.
**Where:** `framework/src/main/java/com/antcolonies/client/MudCoatLayer.java:33-60`; `MudCoatLook.shows` asks only for mud and distance.
**Proof:** GeckoLib runs the extra layers for an invisible animal as for any other (`GeoRenderer.defaultRender` in 4.9.3 calls `applyRenderLayers` with no question asked); it hides the body only by giving it no way to be drawn. The mud layer brings its own.
**Tried to refute:** the player's own mud does ask (`MudPlayerLayer.java:34`), so it is an oversight, not a wish. Rare: the player must throw the potion.
**Fix:** `if (animatable.isInvisible()) return;` at the top of `render`. No change to play.

(Reader's file 14 no. 5.)

### R21-71 (C, proven): a buffalo calf, a lion cub and an otter pup stand in a grown animal's shadow

**Status (2026-12-21): fixed (9fedf22b6): each has its own shadow.**

**In play (2026-12-21):** C. a new calf, 0.4 of a bull's size, stands in the middle of a round shadow two blocks wide, more than twice its share; a cub has the grown lion's shadow (1.6 blocks wide under a body 0.6 wide), an otter pup the grown otter's.
**Where:** `savanna/src/main/java/com/antcolonies/savanna/client/BuffaloRenderer.java:18`, `LionRenderer.java:15`, `OtterRenderer.java:60`: a fixed shadow, and no `getShadowRadius` of their own.
**Proof:** Minecraft's own animal renderers make the shadow follow the size (`LivingEntityRenderer.java:282`), but GeckoLib's renderer is not one of them: it takes the plain fixed number (`EntityRenderer.java:216`; GeckoLib 4.9.3's `GeoEntityRenderer` has no shadow code). That is why eighteen of the mod's renderers multiply by the size themselves. The calf starts at 0.4 of a bull (`animal_life/buffalo.json`), the pup at 0.55 (`otter.json`), and all lions share one renderer. Always so, for every young one within 16 blocks with shadows on.
**Tried to refute:** the shared `BoneMeshRenderer` does nothing about it. The same three renderers scale the body itself, so the body is right. Hippo, monitor, cheetah and vulture have the same fixed shadow, but no small young, so it cannot be seen there.
**Fix:** the same small method as the hyena's (`SpottedHyenaRenderer.java:23`); for the cub also its own smaller number. No change to play.

(Reader's file 14 no. 6.)

### R21-72 (C, proven that it still searches at every turn; the cost is reckoned, not measured): the fix for "plan again when the route is done" (R20-32) does not reach the impala, the gemsbok and the python

**Status (2026-12-21): fixed (e9350b22f): impala and python take the legs that remember "no way"; a cornered gemsbok waits half a second.**

**In play (2026-12-21):** C. Nothing to see by itself; a slower game while such an animal is cornered. Worst: you stand by a pen of impalas (or a cornered herd) and each one that flees plans its way again ten times a second.
**Where:** `savanna/src/main/java/com/antcolonies/savanna/animal/ImpalaGoals.java:308-315` (the flight), `GemsbokGoals.java:72-82`, `RockPythonMind.java:194-204`; the memory they lack is in `framework/src/main/java/com/antcolonies/animal/TrueFloors.java:120-180`.
**Proof:** R20-32's fix (commit 65d55963e) was put into the shared legs `TrueFloors`. The impala and the gemsbok do not use those legs (finding 1), and the python has its own copy (`PythonNavigation.java:22-32`) with no memory in it. The gemsbok's line is one of those R20-32 lists as cured. In all three the goal asks for a way whenever the last one is done, and at the nearest square an animal can reach the way is done at once, so every turn is a whole search. The impala's flight line was not in R20-32's list at all. Reckoned: 10 searches a second for an impala (its goal has a turn every second tick), 20 for a gemsbok or python; up to 640 squares each for an impala in open land, far fewer in a small pen; eight cornered impalas are 80 searches a second.
**Tried to refute:** The gemsbok and the python mostly get away: the gemsbok picks a new random spot at each ask, and the python's flight ends after 10 seconds. The impala's goes on for as long as you stay within 8 blocks. In a small pen each search is short, hence C.
**Fix:** Finding 1's two lines cover the impala and the gemsbok; `PythonNavigation` should be replaced by the shared `TrueFloors.amphibious` (it is the same thing, copied). No change to play.

(Reader's file 15 no. 2.)

### R21-73 (C, proven): with a friend in creative mode standing nearer, a crab and a bullfrog do not notice the survival player beside them

**Status (2026-12-21): fixed (b98ce0cd4 and 9fedf22b6): crab, bullfrog, otter and lion look for the nearest player they mind.**

**In play (2026-12-21):** C. two players in one world, one in creative mode. While the creative one is the nearer of the two, a crab does not raise its claws at the survival player who walks right up to it, and a bullfrog does not puff up at them, and may dig itself in beside them as if nobody were there. Alone, or with both in survival, it works.
**Where:** `savanna/.../animal/CrabThreatGoal.java:49-50`, `savanna/.../animal/BullfrogGoals.java:138-141` (used at `:741` and `:915`); the same pattern in `OtterEntity.java:1914-1915` (rests next to a survival player when a creative one is nearer) and `LionEntity.java:1019-1020` (a lying lion does not lift its head at them).
**Proof:** all four ask Minecraft for "the nearest player" and only then throw the answer away if that player is in creative mode. Minecraft's `getNearestPlayer(entity, distance)` leaves out spectators only, not creative players (`EntityGetter.java:102-109`: the last word is `false`, which picks `NO_SPECTATORS`). So a creative player who is nearer is the only one ever looked at, and the second player is never asked about. Every look, as long as the creative one is nearer.
**Tried to refute:** the crab has a second way in (it was hit by somebody, `:44-48`), and `CrabEntity.java:136` keeps it away from survival players rightly, so it does still walk off. The buffalo, the standing lion, the hippo, the fish's gulp and the hives pass the "not creative" test into the search itself and are right (`BuffaloGoals.java:1210`, `LionGoals.java:1429`, `HippoEntity.java:1417`, `AirGulpGoal.java:58`, `HiveDefence.java:446`). Not in the open list.
**Fix:** give the search the test, as the hippo does (`getNearestPlayer(x, y, z, distance, NO_CREATIVE_OR_SPECTATOR)`), in the four places. Changes nothing for one player.

(Reader's file 15 no. 3.)

### R21-74 (C, proven): with two players near the river, the bull shark's look out of the water only ever considers the first of them

**Status (2026-12-21): fixed (b98ce0cd4): it tries each player near in turn.**

**In play (2026-12-21):** C. two players, one standing on the bank back from the deep water, the other in a boat over it. If the one on the bank joined the world first, the shark never lifts its head to look at the one in the boat while the first stays there. With one player it is right.
**Where:** `savanna/.../animal/BullSharkGoals.java:932-945` (class `SpyHopGoal`).
**Proof:** the loop takes the first player in the world's list who stands on something or sits in a boat within 20 blocks, and stops there (`break`). Then it looks for deep water 3 to 6 blocks from that one player. When there is none, it gives up for this time, and at its next look (one every 40 seconds or so on average) it starts again with the same first player. The second player is never tried.
**Tried to refute:** the shark's other meeting (coming up to a swimmer, `:553-559`) does compare all players and takes the nearest, so only this one is wrong. It costs a pretty sight, not a danger, hence C.
**Fix:** try each player in turn until one has a lookout spot, instead of stopping at the first. No change for one player.

(Reader's file 15 no. 4.)

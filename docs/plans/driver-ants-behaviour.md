# Driver ants: behaviour from the ground up

Agreed with the user on 23 December 2026. The bodies, the walking, the digging, the nest and the curtain are kept. What was missing
is what lies between them: the ants sensed next to nothing, so the clips had no reason to play. The older films stay as inspiration.

## The rules every ant lives by

She is blind and nobody is in charge. Each ant only knows what her feelers tell her where she stands.

| She senses | She does | Step |
|---|---|---|
| smell on the ground | follows it | 1 |
| a sister | a touch of the feelers, walking on | 1 |
| a sister with a load | leaves her the middle | 1 |
| something new in her way, or the smell gone | stops, feels about, looks for it close by | 1 |
| prey or a foe | bites, holds on, gives off an alarm smell | 2 |
| an alarm smell | runs there and joins in | 2 |
| dead prey | cuts off a part or takes one up, and carries it home | 3 |

**A clip for the game** is short or a quiet loop, can be broken off at any moment, needs no partner on an exact spot, and looks right when a
hundred ants do it. Small idle moments may come by chance; the big things never do.

## The steps, each played by the user before the next

1. **Plain ants.** They walk, make and follow a trail, meet, and find their way again.
2. **One cricket.** Found, called for, piled on, held down. (Take in the "calls for help" of `claude/swipe-real-bits-8f1cf0`, do not build it twice.)
3. **Every part goes home**, alone or by two. Food counts when it arrives, not at the kill.
4. **The dusk raid** in place of `DriverHunt` and `DriverTrailGoal`, whose crumbs are made from nothing. A limit on the catch.
5. **The other bugs**, each with its own defence: locust, armored cricket, tarantula. The rhinoceros beetle wins.
6. **Into the normal game:** colonies that appear by themselves, the queen's guards and the scooping brought in (built, 25 December 2026); in `master` since then.

Later, a piece of its own: moving house. Beside this: soldiers round the waiting queen, `driver-ants-queen-guard`.

## Step 1, how it is built

- `driver/trail/SmellTrail`: smell by block. An ant leaves 1 in every block she comes through, at most 100 lie there, and half is gone in
  40 seconds. A block that is built over or dug away loses it. From the blocks that smell it is counted how far each is from home.
- `driver/trail/SmellTrailGoal`: one trip. Out as far as it smells, 2 to 4 blocks on into new land, home, a rest of 2 to 10 seconds.
  Nobody goes on from more than 24 blocks out. At a fork she mostly takes the stronger smell. So the trail grows and forks by itself.
  Turning back where it led nowhere she halves the smell of the last blocks instead of adding to it, or a dead end would call
  them for ever (Pharaoh's ants mark such a branch: Robinson and others, Nature 438, 2005; that driver ants do is not known to us).
  Cut by a wall or a hole, she looks once a trip for the way round to where it smells again. Far out with no smell left at all
  she heads straight for home. At home she stands and rests; only one who has given up looking strolls about.
- `AbstractAntEntity.lane`: an insect may say which side of its way it walks on. Driver ants on a trail keep to their right.
- Clips: `feel` and `feel_r` (1.4 s, for `look`, 3.6 s), `clean_l` and `clean_r` (2.5 s; one cleaning in five is still the long one, 5.7 s).
- `driver/trail/PlainAnts` and `/antcolonies driver plain [ants]`: ants with no nest, to watch.
- All numbers are Claude's picks. That a trail grows because each ant goes a little past its end and turns back is how army ant
  raids are described; that they keep to the right is a pick, for the look of two streams.
- Colonies with a nest use it for their raid since step 4.

## Step 2, how it is built

- `driver/hunt/CatchGoal`: an ant with no nest finds a field cricket with her feelers (0.35 blocks) or smells the alarm of those who bite one
  (10 blocks, gone after 10 seconds), runs there, takes the nearest free leg and hangs on (`bite`, `clamp_hold`, then `let_go`).
- `driver/hunt/Catch`: one cricket being caught. Six legs, six places; at most eight come. A small ant weighs 1, a medium 2, a soldier 4:
  under 5 it tears loose and hops off, later each time as it tires; from 5 on it can only struggle, and after 10 seconds it is dead.
  An ant thrown off four times has had enough for a while. Nothing of it is saved: after a load they find it anew.
- `FieldCricketEntity`: `grip()` and `pulledBy()` are said anew every tick, so nobody has to set it free. Clip `struggle` (1.2 s, loop), slower
  the longer they have it. Its body lies 60 seconds.
- **The legs are pulled** (after the user's first look: "quick, no stretching"): she takes the foot, and once her jaws are shut she backs off
  for 0.7 seconds till the leg is straight. The cricket knows which ant has which leg, and `client/HeldLegs` draws every held foot in that
  ant's own jaws, whatever its clip does (a soldier's jaws are three times as high up as a small one's, so no fixed clip can meet them all).
  Where the jaws are in her clips is a table: after a change of `bite`, `clamp_hold` or `let_go` run `python tools/driver_ant_jaws.py`.
- **It dies in their jaws:** `caughtBy` never uses a blow, since Minecraft throws whoever is struck up and back (the jump the user saw).
  They hang on 1 to 3.5 seconds more, each for herself, and a leg goes slack when its ant opens her jaws.
- Soldiers join the trail as the others do: with 20 of each size half were 3.5 blocks out after 21 seconds (small), 15 (medium) and
  20 (soldiers), measured once. They are only 1 in 10, so few are seen early.
- **The cricket's clips file is not only its script's:** `tools/field_cricket_anims.py` drops the three `duet_taken` clips (they come from
  `tools/spider_cricket_duet.py`). After running it, put only the changed clip into the committed file.
- **For step 3, Neon's bodies in pieces** (in `C:\Ant Mod\neon-studio`, not committed there on 23 December 2026): `remains_field_cricket`,
  `remains_field_cricket_female`, `remains_armored_ground_cricket` (geo, coats, `carcasses/*.json`): six legs, head, chest, belly, with pale
  meat where they are cut, and for each piece a `grip` point and who carries it (`small`, `medium`, `team`). A whole one is the cricket's own last
  death pose, so the dead cricket can turn into it without being seen to.
- The cricket is small beside them: 0.21 blocks, a soldier 0.37 (a real one is two to three times as long as a real soldier). The user's call.
- `/antcolonies driver cricket`: a cricket before the plain ant nearest to the player. All numbers are Claude's picks.

## Steps 3 to 5, the design (24 December 2026)

**Step 3, every part goes home. (Built, 24 December 2026.)** In `driver/hunt`:
- `BugInPieces`: a small saved thing on the ground: which bug, coat, size, and a bit for every part still there (Neon's lists,
  `carcasses/remains_<bug>.json`). When the death clip has played in their jaws the dead bug becomes one, and the held legs stay in the same jaws
  (`Catch.handOver`). A part that was dropped or laid down is one too, with one bit. Not a `RemainsEntity`: those rot, and vultures, crabs and
  armored crickets eat them. Which bug has which legs and parts, and what each is worth, is `PreyBug`.
- `BugLoads`: a load row of its own, so nurses never take it for bread. Which part it is stands in the item's data, the number of items is what
  it is worth: a small part 2, a medium one 4, one for two ants 8 (a cricket is 36).
- `CarryPartGoal`: whoever holds a leg tugs till it comes off, 3 to 8 seconds, each for herself. What lies free smells 10 blocks far, and a block farther for every 5 seconds it lies there, to 30 (else what ran off the road before it died was never found); others come for it:
  legs and head first, then the chest, then the belly. The way home is the trail's (`SmellTrailGoal`: with a part in her jaws she only goes home).
  On a slope there may be no flat ground to stand on beside it: then she creeps up as near as she gets, bites, and it is hers without the tugging.
- `LayPartGoal`: at home she lays it down; there it lies half a minute and is eaten. One who cannot get home lays it down where she is after two minutes.
- **By two** (`HelpCarryGoal`): the first has the load, always. A second with empty jaws takes the far side of it and goes along, set beside it by
  the first; up a wall or in a hole each is by herself again. Alone a small ant with a heavy part is half as fast.
- If a carrier dies it lies where she died, and the next one who smells it takes it.
- Drawn by `client/PartLook` (in the jaws, and alone on the ground) and `client/BugInPiecesRenderer` (a body with several parts).

**Step 4, the dusk raid. (Built, 24 December 2026.)** `driver/life/DriverRaid` for `DriverHunt`; `DriverTrailGoal` goes.
- At dusk a new trail of smell begins at one open hole, the next night at the next. Nobody plans it: they walk step 1's trail, and what
  they find is caught as in step 2 and carried as in step 3. No crumbs.
- **No limit on the catch** (the user, 24 December 2026: "they should be able to catch as many bugs as they want"). They bite whatever they come upon from dusk to first light,
  by the hole as at the front, however much they have. From first light (22300) they bite nothing new and only fetch what still lies out there, for three ways home at most.
  Until then there was a number a night with a share for the front: it made a whole raid walk past a cricket on its own road. If there is ever too much going on at once,
  slow down how fast bugs come back near a raid (`InsectStock`), never the catch.
- **The long road** (the user, 24 December 2026: "they just stick outside the area in front of the stairs"). The cause of the short trails was none of the trail's
  rules: `DriverAntEntity.mayGoOut` asked the shared foraging hours, driver ants have none (`forage_at: []`), and so `GoInsideGoal` took every ant on the raid home
  about once a second. Measured: 9 blocks before, 22 with that alone, on flat ground and over steps alike. Then, after the real ones:
  - An ant stays at the front for a turn of 25 to 65 seconds: on into new land, 2 to 6 blocks back along the smell, on again. She goes home with a load or when her turn is over.
  - The raid has one heading a night, more or less straight out of the hole, and is turned aside where water or a cliff would stop it (`DriverRaid.heads`).
    New land is only taken within 12 blocks of the farthest end and 6 to each side: one road with a fan at its end.
  - It reaches 40 blocks with 30 ants, 64 with 150 (`reaches`). The front starts at 10 and moves on one block in 6 seconds, so a road of 40 is there after 3 minutes, one of 64 after 5 and a half.
  - Where more than 4 lies on a block it is a road, and its smell lasts three times as long. From a dead end she goes back to the fork and halves the smell of the whole
    branch; at a fork a way that does not lead to the front counts for a fiftieth.
  - While a raid's trail is there the colony looks for its ants that far out (`ColonyHooks.REACH`): beyond 40 blocks it took them for lost, ended the smell under them and brought out others.
  - The last bite, the fetching and the end of the smell go by the way home (30 ticks a block; two, three and three ways home).
  - Ants with no nest (`PlainAnts`) keep step 1's short trips.
- `DriverSetOutGoal` brings her up to the hole's mouth.
  From there the first way is straight out of the hole, away from the nest, and nothing is laid on the slope (the user's first raid, 24 December 2026: they aimed back
  into the nest from the top step, and queued there).
- If somebody sleeps through the raid, what it would still have caught is put into the food.
- At first light (also when the player slept) they bite nothing new. While a part of a bug still lies no farther out than the raid reaches (and 8 blocks) they fetch it, for three ways home at most. Then nobody sets out any more, who is out goes home, who carries finishes, and a while later the smell is gone.
- 8 or 12 stay at home as before, four small ones among them for the young. Not nearer than 24 blocks to another colony.
- A part counts as food when it is laid down in a room of the nest.
- Saved: the trail, the catch and when it began. Whoever has the raid's trail is out on the raid, so a load changes nothing.

**Step 5, the other bugs. (Built, 24 December 2026.)** What the cricket got in step 2 is now `animal/JawGrip`, which every small creature has whose
`preyBug()` names a row of `driver/hunt/PreyBug`: its legs, the weight that holds it, how long till it dies, how many come. `Catch` runs the fight,
and the bug does its own part in `inJaws` and `breaksFree`. No bug notices an ant by itself: every defence starts with the first bite.
- **Locust:** one that sits still is felt only within 0.8 blocks (other bugs 2.5). The ants take the hind legs first, and only both hind legs hold it. With one of
  them free it kicks an ant away (`kick`), then leaps 4 to 7 blocks; it smells where it comes down, and they go after it.
- **Armored cricket:** squirts three times (full again after 5 minutes). Whoever has a front or middle leg lets go and wipes herself; the hind legs it cannot
  reach. It needs more weight than the field cricket (7 for 5; a small ant is 1, a medium 2, a soldier 4).
- **King baboon spider:** only in the open. It rears and strikes one ant off every two seconds, unhurt. Weight 9. **One with a burrow always gets
  home in the end and is left alone** (burrows come with new land and never fill again, so killing those would empty the land); only one without (egg,
  command) can be killed.
- **Rhinoceros beetle:** sits down, legs under it (`tuck_in`, `tuck_hold`, `tuck_out`), and the jaws slip off. Each ant gives up after three slips; after 14
  in all they leave that beetle alone for 5 minutes. It gets up and walks on. No food, nobody dead, nothing off the raid's limit.
- The locust's and the beetle's clips: `tools/driver_prey_clips.py`. The other two use clips they had.
- `/antcolonies driver locust`, `armored_cricket`, `spider`, `beetle`: one before the driver ant nearest to the player. Every number is Claude's pick.

## Step 6, colonies that appear by themselves, how it is built (25 December 2026)

- `driver/life/WildDriverNests`: every second living tree of new land past its young years rolls a nest (a dice from its foot, asked in `GiantTreePiece`). The place
  waits in a saved book till the land 32 blocks round it is made; then `DriverSite` looks whether a nest fits, and the nest is cut and lived in at once. Only new
  land: an old world gets them where nobody has been yet. The figs of the floodplain roll none.
- 40 to 150 ants, none nearer than 200 blocks to the next nest (a raid goes up to 64 out). They are numbers till a player is near, then real ants.
- **No termite mound is lost to them:** a mound keeps 40 blocks from any colony, so no nest goes within 48 of a place where new land has a mound, living or dead, its
  land made yet or not (`MoundPlaces`).
- The colonies are all grown ones. One that arrives and digs would be finished by the numbers before anybody came to see it.
- Measured in new worlds (`tools/flight.sh`): 7 nests along 990 blocks of dry savanna (seed 4242); 20 to 75 ms to put one in, the first of a game 130 to 340. It was 60 to 490 till
  `DriverHeap.lowest` kept what each column should bear, where it had worked it out anew some 300 times for each nest.
- `/antcolonies driver find` tells where the nearest colony is.

## Step 6, the queen's guards and the scooping brought in (25 December 2026)

- **Guards** (`DriverGuardGoal`, from `driver-ants-play`; how it works: `driver-ants-game/clips.md`, "The watch round the waiting queen"): only while a colony that has just arrived digs its first
  room. The colonies of new land have their room already, so no guards are seen there.
- **Scooping and calling** (`DriverScoop`, from `claude/swipe-real-bits-8f1cf0`; how it works: `driver-ants-game/nest-plan.md`, "Scooping"): wherever they dig, so also when a colony of new land grows.
- **A growing nest no longer stops being dug** (`DriverHeadway`): the way from the room to the second hole goes out by the first and over the soil heap, over 1000 ticks for a small one, and
  her walk was cut off after 900: she turned back, so did the next one, for ever. It was so before these two pieces came in (2 of 3 runs). Now a digger or carrier gives up only
  when she has come no nearer for 300 ticks. The test's nest is done after about 6000 ticks in 6 of 6 runs.

## Joined with the normal game (25 December 2026)

- **Termites and Matabele ants do not mind them.** `Fights.isFoe`: an insect of another species is a foe if it is listed, or if its own species has fight numbers; driver ants have none.
  Else a raid passing a mound at night raised its alarm till morning. A Matabele raid counts termites only (`Raid.isPrey`).
- **A part of a colony must change nothing in its constructor:** loading any colony makes one of every part for a moment (`Colony.skipUnused`). `DriverFood` turned the hunger off there, so
  it would have been off for every termite and Matabele colony after a load.
- A nest keeps 48 from mound places measured from the tree and from the queen's waiting place, for that is the colony's middle.

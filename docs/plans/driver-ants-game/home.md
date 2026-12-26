# The driver ants' home, on paper

Part 4 of `README.md` in this folder. Written 23 December 2026. **Nothing of this is in the game, and it waits for the user's yes.**
Pictures: `home-side.png`, `home-above.png`, `home-close.png`, `home-days.png`, beside this page. They, and every number here, come from one script:
`python tools/driver_ants_home.py` (`check`, `time`, `grow`); the pictures from `tools/driver_ants_home_pictures.py`. Change the nest there first, then this page.

Marks: **[read]** in a paper or in our code, **[sum]** worked out from numbers we have, **[pick]** Claude's choice, changeable.

## In short

A queen and 20 ants come to a big tree. The ants dig a wide sloping way in under the roots, then a first hall: about 14 minutes, so it is done within the first day. The queen goes in.
In the next day and a half they add a larder, small tunnels, two small doors, and deep under the far roots a hall for the queen. The soil piles up in a ring round the door. The whole nest is
2,664 cubes, or 42 blocks. The colony grows to about 110 ants in three weeks of game days.

## What real ones do, and what we take from it

**[read]** here: the source itself, or a paper that tells of it. Leroux's and Raignier and van Boven's own texts could not be opened by anybody. **Nobody describes a nest of *D. burmeisteri* by name**, so all of this comes from its near relatives.

| Real | Here |
|---|---|
| Most nests lie at the foot of a tree, more often a living one, no kind preferred; 27% in soil without roots (Gotwald 1982, telling of others) **[read]** | any big tree, alive or dead |
| *D. wilverthi*: one big hollow with everybody clustered in it, 1 to 2 m deep. "*D. nigricans*", then a name for several kinds: galleries and rooms, 2 to 4 m, the queen far down (the same). In the savanna the hollows are scattered (Berghoff, telling of Leroux) **[read]** | two halls, the queen in the deep one, and tunnels |
| Shallow ones are real too: Savage (1847) saw none deeper than about 60 cm; another had one hollow at 60 to 80 cm with the queen to one side (Gotwald) **[read]** | her floor is 6 blocks down, about 18 cm at the ants' scale: shallower than real, so that it is dug in days and fits our soft soil, 8 to 11 blocks deep |
| They build no stores and no brood rooms, they use the hollows there are (Savage, Gotwald) **[read]** | **Not real:** a hall for brood, a larder. So that a player can read the nest **[pick]** |
| As much as 20 kg of soil a day in the first week (Leroux, by Gotwald); about 35 kg a stay for *D. molestus* on Mount Kenya **[read]** | digging is the show of the first days, then it stops |
| Craters of dug soil, with bits of shell in it (*D. molestus*) **[read]**. An ant carries her grain to the top of the heap, opens her jaws, and it rolls down (Lang, in Wheeler 1922, *D. wilverthi*) **[read]** | the ring of soil, with bits of shell; the rolling crumbs come later (see "The heap") |
| Doors: "various entrances" (Savage). How many and how wide: **not found** | three **[pick]** |
| Pupae lie naked, no cocoons, all *Dorylus* (Borowiec 2016). Every age at once. How the brood lies: not found **[read]** | Astra's pupae show as they are; in heaps, sorted by age **[pick]** |
| Food: insects, spiders, earthworms, dead animals. Worms are about half the weight for *D. molestus*, very little for *D. wilverthi* **[read]**; for *D. burmeisteri* not found | see "What they eat" |
| Lamto's colonies moved about once a week (Lenoir on Leroux) **[read]** | they stay, until moving day is built |

## Where

**One tree, one nest.** Told by a command or a spawn egg at first: the nearest tree that fits within 16 blocks (more, and the walk there eats up the first day). In new land later, as a step of its own.

The place fits when all of this is true **[picks]**:
- The trunk is at least 2 blocks thick. Alive or dead does not matter. Wood is never dug. (A fig's wood goes one block into the ground **[read, `FigShape`]**; the halls start two blocks down. Other trees: not looked at.)
- Every cube of the plan is soil that can be cut (tag `cuttable`): no stone, no wood, nothing built by a player in it or on it, and **nothing that falls** (sand, river sand) in it or right above it. Soils without a ramp block of their own only where no ramp comes.
- No water or lava within 2 blocks of the plan, and the deepest floor at least 2 blocks above any open water within 12 blocks. So a fig right on the river bank often fails and a tree higher up passes.
- At least 48 blocks from a village, and 40 from a termite mound or a Matabele nest: they hunt 24 blocks out and a mound's soil reaches 13. Today every insect of another colony counts as a foe **[read, `Fights.isFoe`]**.
- 64 blocks from the next driver ant nest.

**Eight tries a tree.** The plan can be turned to four sides and mirrored. The first one that fits is taken, the side where the ground falls away from the trunk first, so rain-washed roots and a door in the slope go together.
**On a slope** the floors stay level and are counted from the ground at the door. Each hall needs a whole block of soil above it, else that side is out. The two small doors follow the ground: their slope runs on until it meets the air, up to 3 blocks more.
**Roots in the way:** the plan slides outward along its own line, up to 3 blocks, until the door is clear of wood.
**Nothing fits:** they say so (the command) or sit at the tree in a cluster and look again after a minute (a wild one).

## The nest

Whole blocks where the queen, the brood and the crowd go; half-size tunnels (8 by 8 pixels) for all else. x is along the plan's line, 0 the middle of the trunk; "deep" is the floor.

| | What | Size | Floor | Cubes | Loads |
|---|---|---|---|---|---|
| 1 | **The queen's way in**, a ramp of 45 degrees, then level | 1 block wide, 3 down | 1 to 3 | 312 | 24 |
| 2 | **The first hall**: brood, and the queen's first home | 3 by 2, 1 high | 3 | 384 | 30 |
| 3 | small tunnel to the larder | 8 by 8 px, 3 long | 3 | 48 | 4 |
| 4 | **The larder** | 2 by 2, 1 high | 3 | 256 | 20 |
| 5 | **The hunters' door**, small slope from the larder out beside the main door | 8 by 8 px, 6 long | 0 to 3 | 112 | 9 |
| 6 | the way down, again wide, going on under the tree | 1 wide, 3 down | 4 to 6 | 312 | 24 |
| 7 | **The queen's hall** | 4 by 3, 1 high | 6 | 768 | 60 |
| 8 | the first hall gets a third row | 3 by 3 then | 3 | 176 | 14 |
| 9 | **The back door**, small slope | 8 by 8 px, 7 long | 0 to 3 | 128 | 10 |
| 10 | small tunnel from the larder down to the queen's hall | 8 by 8 px, 9 long | 3 to 6 | 168 | 13 |
| | **all of it** | 16 blocks long, 14 across | 6 | **2,664 = 41.6 blocks** | **208** |

**Why like this**
- **The queen never has to turn in a tunnel.** Her way is one straight line: door, first hall, down, her hall. She is 22 pixels long and gets round no bend. As a stiff stick she still has 6 pixels over her back at the tightest spot of the ramp **[sum]**. She turns in the halls, which are 32 pixels and more across.
- **The ramp is one the game has** (`SoilRampBlock`, 45 degrees, walked by insects today). They dig it as steps of a cube, 40 cubes, and the last touch makes it smooth. Then the queen does not wait for the small-tunnel walking, which leaves out anybody wider than 4 pixels. **Deep Soil has no ramp block today, and the way down lies in it:** it needs one (see the table of changes).
- **Wide parts are dug one whole block at a time.** Today a block that has lost cubes on top is no floor to walk on (`LevelCellMap.isSolidFace` **[read]**). So a digger stands on a finished block and eats away the next one, and each ramp is made smooth at once. Nobody has to walk on loose steps.
- **The wide way is the main road,** 16 pixels wide: diggers' carriers in both directions, meeting by the rules that work on floors today. Meeting in small tunnels (part 3, step 6) is not there yet. The small tunnels carry light traffic: hunters to the larder, food to the queen.
- **Two ways to every room but the first day's**, so one filled block does not shut anybody in, but for the queen: she fits only through the wide way.
- **100 ants fit easily:** 25 blocks of hall floor.
- **It is an ants' home: a player does not fit in.** The halls are 1 block high. You see it by digging: into the side of a hall, or a hole in its roof. **Put glass in the hole and you have a window**; they leave glass alone. Later, for the living curtain, the halls can be dug one block higher (21 blocks of soil more), and then you can stand in them.

## The heap

Every cube dug is a cube on the heap. All of it is 42 blocks of soil: a horseshoe round the main door, open on the side they come and go, its crest 4 blocks from the door, about 4 wide and up to 1 and a half high; and a small crater of 2 blocks at each small door.
When the first hall is done it is 11 blocks of soil, about half a block high. Carriers walk to its foot and let go there; the cubes appear where the heap is lowest near her, never steeper than 45 degrees. (Climbing it and rolling crumbs down comes when walking on open cube steps works.) **From the first load on, all three doors and three blocks in front of each stay free**, also those not dug yet, and the wood, and plants taller than a block. Bits of shell and dead ants go on the same heap.
It is real soil: a player who digs it gets dirt, and no more of it than was dug. It holds still (no drying, no washing away). An old nest is found by its ring.

## Who digs, and how long it takes

**20 ants:** 8 small, 10 medium, 2 soldiers and the queen. **100:** 40, 50, 10 **[picks]**. Four small ones stay with the queen (20 when there are 100), a few medium ones stand by (5 of 50), soldiers stand guard at the door and only now and then crack out a chunk. So 14 of 20 work.
Walking: 0.65 blocks a second for a medium one, 0.47 for a small one, part 1's picks for the game (23 December), about three times the films' pace.

**At one wall.** A small tunnel has room for **one** digger. The wide way has two, side by side, each on her own half; the upper half of a block goes first. In a hall: one for each block of open wall, at most 3 to 5.
**The pile** lies 5 pixels behind the digger, as in the film, and is walked over.
- In the wide places it holds two loads, 26 cubes.
- **In a small tunnel one load, 13 cubes.** A block of small tunnel holds only 16 cubes, so more would plug it. It is drawn as a low heap of crumbs, no higher than 3 pixels, smaller than what it stands for, as in the film.
- **No carrier comes:** when the pile is full (after about a minute) the digger turns round, packs a load and carries it out herself, then digs on. No waiting, no blocked tunnel, and no planner that must count right.
- A pile belongs to its digging job and is saved with it as a number. When the ants leave, the pile stays. When a player breaks the block, those few cubes are lost.

**Carriers to one medium digger** (she loosens a load in 32 seconds; the trip there and back with 10 seconds for packing and letting go) **[sum]**:

| Way to the heap | 5 blocks | 9 | 13 | 19 |
|---|---|---|---|---|
| medium carriers | 1 | 1 to 2 | 2 | 2 |
| or small ones | 2 | 3 | 4 | 6 |

So the handoff's "one or two carriers" is right at the game's walking pace. At the films' pace it would be 2 at the door and 6 from the queen's hall.
**The colony shares itself out like this:** open as many digging places as the others can carry for, nearest the door first; everybody else carries, always from the fullest pile.

**When it is done** (minutes from the first bite, everybody at work three quarters of the time **[pick]**; a Minecraft day is 20):

| | 20 ants | 100 ants | 20 ants as slow as in the films |
|---|---|---|---|
| the way in | 9 | 9 | 9 |
| **the first hall: the queen goes in** | **14** | **14** | **16** |
| larder, with its tunnel | 21 | 21 | 26 |
| both small doors | 28 | 28 | 43 |
| the queen's hall | 40 | 31 | 79 |
| all of it | 50 = **2.5 days** | 41 = **2 days** | 92 = 4.6 days |

- **The aim holds: the first rooms are done within one day with 20 ants, 6 minutes to spare.** It breaks if they work less than about half the time, if a bite takes more than 7 seconds instead of 5, or if only one digger finds room in the first ramp (then 23 minutes).
- 100 ants are hardly faster: at most 6 find a place at a wall at once. That is real life at a wall, and good for the game: the rest are free to be seen.
- A helper worked this out again without seeing it. With the films' pace and everybody at work all the time: 13 and 62 minutes, which is 17 and 83 at three quarters. The two agree within about a sixth.
- Too slow or too fast in play: turn the share of time at work first, then the seconds between bites.

## The start

They come over the land in a short column, the queen in the middle **[read, Lenoir]**, to a tree. While the first hall is dug she sits against the trunk between two roots, and the ants without work press round her in a cluster.
Real: Savage (1847) saw a mass of them cover the foot of a tree up to about 1.2 m because the hollow under it was still too small; two hours later half of them were gone, below or hunting. Ropes of ants, thick as a thumb, hung from the tree to the ground **[read]**. Where the queen waits: not found, a pick.
After about 14 minutes she goes in, slowly, workers crowding round her, the cluster melting in behind her: the first thing worth waiting for. (Known *Dorylus* queens lack parts of their feet and may need help on a move, Borowiec 2016 **[read]**.)
There is no founding: the colony has its workers from the first second. `Colony.isFounding` is then false by itself **[read]**, and it brings 5 eggs along **[pick]**, lying in the cluster. No grubs: the shared code can carry loose eggs only (`CarryEggGoal`).

**How it fits the shared colony code** (all read in the code):
- `ColonyManager.createColony(species, queen, door)`, the species with `nest.dug: false` like the Matabele. The door is `Colony.center`.
- **`Nest.settle(site, rooms)` is for finished rooms only, and is called again each time one is finished**, with all rooms finished so far. It replaces the list, so that is allowed; it can start with an empty list. Rooms still to be dug are **not** given to it, because `Nest.findDigTarget` would hand their blocks to the shared digging, which takes whole blocks.
- What is still to be dug is in a part of the colony's own (`driver_home`, a `ColonyPart`): the plan's turn and side, each job (`CubeJob`) with its pile, the heap. `CubeJob.done` is asked before every piece of work, never the news alone. **Except a ramp:** a smooth ramp counts as an uncut block, 64 cubes full (`CutSoils.remaining`), so its job would never be done. A ramp is done when its ramp block stands there.
- The first hall is given as `NURSERY`, the queen's hall as `QUEEN`, the larder as `FOOD`. `Nest.getHomeChamber` then does the rest: she lives in the nursery until her own hall is finished, and moves down by herself. One hall of each kind: `NestLayout.of` finds only the first.
- **Trap 1: a small tunnel does not count as a way.** `Nest.isDugOut` wants air, and a block with a small tunnel is a block. A room whose `wayIn` goes through one would have no floor at all for the shared code. So **every** room's `wayIn` is only its own first block, the halls too: else one cobblestone in the wide way would close both halls for the shared code, no home, no food for the queen. The home part looks after the ways itself.
- **Trap 2: an ant in a small tunnel counts as outside** (`Nest.isInside`), so she would feel hot ground, danger, "go home". `ColonyHooks.Structure.addInside` with `isChannel` = cut soil can say otherwise without touching `Nest`. To be tried first.
- **Trap 3: no room yet, no way back.** Ants that became numbers come out of the numbers only onto a room's floor (`Population.hiddenRoomCells`). A player who walks off in the first 14 minutes would come back to an empty tree. Until the first hall is there, the home part brings them out beside the door (`Population.comeOutAt`).
- **Trap 4: the queen starves outside.** Go away before the hall is there, and the code keeps "queen not home" for the whole time (`NestLife.watch`): nobody feeds her, she lays nothing, and after her starving time she is dead. So she arrives with a full meal (a full queen's hunger clock stands still **[read, `QueenCare.hungerRunsOut`]**); she lays nothing until the player is back. Laying in that time needs a small change (table).
- The floor under a hall must stay whole: numbers come out only onto a full floor. No tunnel may run right under a hall. In this plan none does.

## Life in it

| | How long **[picks]** | Where |
|---|---|---|
| egg | half a day | first hall, in heaps by the wall |
| grub | 1 day, fed once | the same |
| pupa (new) | half a day, needs no food | the same, laid a little apart |
| pale new ant | half a day, slowly darkening; stays in, cleans and carries brood | the halls |
| grown | 30 days, then dies of age | |

Real: about 38 days to grow up (*D. wilverthi*, told by Kronauer) **[read]**; how long a worker lives is not agreed: 48 days or 20 to 25 weeks **[read]**. Ours grow up in 2.5 days, so that a player sees every stage in one evening.
- **The day:** small ones tend the queen and the brood. Medium ones dig, carry, hunt. Soldiers stand at the main door, one at each small one. From dusk until the middle of the morning, and all day when it rains or is cloudy, parties go hunting, as real ones do in the savanna **[read, `driver-ants.md`]**. In the hot hours the doors are quiet, but for the guards and an ant with a crumb of rubbish now and then; most rest in the halls in a loose cluster, cleaning each other.
- **Growth [sum]:** she lays one egg a day and one more for every 5 ants, at most 8. 20 ants, day 5: 26, day 10: 57, day 14: 86, day 20: 108. It stops at 110.
- A new ant is small, medium or a soldier by the same shares, her size rolled once.

**What they eat before there are raids.** "A bit" is one crumb of prey; one bit feeds 20 grown ants for a day, as with the Matabele; a grub needs one bit in its life. A grown colony wants about 15 bits a day **[picks]**. Real driver ants hunt in mass raids and keep food only a short while; small parties and a larder that lasts are ours, until the raid is there.
1. **Hunting parties,** dusk to mid-morning: 4 to 12 medium ants go out by the hunters' door, search the litter, grass and bark within 24 blocks, and bring bits home. No animal of the game is hunted for it. A spot that was searched gives nothing for a day, as a cut tuft of grass does for termites today.
2. **Dead animals** in reach: they bite off pieces (`RemainsEntity.bite` is there **[read]**). A carcass feeds them for days.
3. **Worms turned up while digging:** about one in 200 cubes, worth 3 bits. The first days' food, and a small surprise at the wall.
- Everything goes to the larder, a heap one can see. It keeps 3 days. Empty: the queen lays nothing. Four days without food: they starve, as Matabele do. The raid later takes the place of number 1.

**Away from the player.** Once the queen is in, the colony becomes numbers, as all do. Digging time is counted by the home part itself (the shared code counts only builders by age) and spent on return, out of sight, job by job in the plan's order, cubes and heap together: about 50 cubes a minute for 20 ants (the table above), never more than the plan has left. `ColonyHooks.AwayBuilder.after` is the place for it.
After days away: the nest is finished, the brood went on, the larder went down by what they ate and up by what the hunters bring on average. Save and load in the middle of a job: cubes are in the blocks, piles and jobs in the colony.

**A player digs into it** (what they do to the player is for later, with the user):
- The ants near the hole turn to it; soldiers come, rear up with open jaws and stand (real **[read, Savage]**, and we have the film). They do not bite **yet**: real ones pour out and attack, and at the nest they do not tire of it (Möbius 2008, three kinds, ours among them **[read]**).
- A hole in the roof is only looked at and guarded, so you can watch. Only when somebody comes **into** a hall do small ones carry the brood to the other one (eggs today; carrying grubs is new work).
- Once nobody has been within 8 blocks for half a minute, carriers bring soil back from the heap and close the hole cube by cube **[pick; real ones often leave for good after a bad attack]**. The same with a tunnel somebody filled: its job is open again, so it is dug again. Stone, planks or glass they leave: the small tunnels lead round it, but the queen stays where she is.
- **Water poured in: for now the nest dies of it.** Later: they float as a ball with the brood inside (told by Savage **[read]**), and move.
- The queen killed: no more eggs, the colony dies out in 30 days. (Real: they often join a neighbour colony within days, Kronauer **[read]**. For later.)

## Doors left open for later

- **Moving day.** `Colony.center` is final. So the home part counts everything from the door and nothing else stores places; a move is then a new home part at a new tree, plus one change in `Colony`, or a new colony that takes over the people. Old nests stay, with their ring, and can be moved into again (real **[read]**): the plan's jobs are then simply done already.
- **The raid.** The wide way lets a hundred out in a column four abreast. They can gather in the horseshoe.
- **The living curtain:** in the queen's hall, or across the wide door: a student saw one there, about 20 by 10 cm, mostly soldiers, gone at once when disturbed (Mahar 2016, *D. molestus* **[read in part]**). The ropes of ants at the trunk belong here too.
- **Many colonies in new land,** where, and how near to mounds: after the first nest is good.

## What needs a change in shared code

Nothing in `Nest`, `DigGoal`, `Mound` or `RaidDefence`.

| | What | Whose file |
|---|---|---|
| 1 | **Putting cubes down** (heap, closing holes): a public way in beside `CubeDig`. `CutSoils.put` can do it and was written with that in mind, but is private | the cube block, ours |
| 2 | **A pupa stage:** `Brood`, `AntLarvaEntity`, `NestLife` know egg and larva only. A number in the species file (0 = none) | shared; **Astra has changed all three** (`Brood` by over 1,000 lines). Agree with Astra first, or do it after the join |
| 3 | **Brood in heaps:** `Brood.eggSpots` gives each young one a floor block of its own. That allows 6 young in the first hall, 9 later, 21 with the queen's hall: just enough, so growth works (the sums above use it), but it looks scattered | the same file, same talk |
| 4 | **Size for life:** as numbers, only the caste and the age are kept; coming out, the size is rolled anew. Until that changes the home part keeps a tally of how many of each size there are, so the mix stays true though not each ant | `Population`, changed by Astra |
| 5 | **Two more shapes to dig:** a whole block, and the wide ramp. `CubeShape` has only the small tunnels, and four fifths of the nest are not that | the cube block, ours |
| 6 | **A ramp for Deep Soil,** a block and a line in `SoilRamps` | shared, not changed by Astra |
| 7 | Laying while away though the queen is not in yet: `NestLife.queenHome`. Can wait | shared; Astra has changed it |
| 8 | Grubs carried away from danger | shared, with the pupa |
| 9 | Moving: `Colony.center` | later |

## Building it, in pieces to try one at a time

Each ends with something the user can look at. One writer; none starts before parts 1 to 3 are joined.

1. **The empty nest.** `/antcolonies driver nest` cuts the finished nest and its heap under the nearest fitting tree at once. *Try:* walk round it, cut into the side of the halls, set the queen and a few ants down in it. **Look first at the queen on the ramp**: everything hangs on it.
2. **They dig.** 20 ants and the queen at a tree; the way in and the first hall, with piles, carriers, heap; the queen walks in. *Try:* watch one evening. *Measure:* minutes to the first hall, crumbs drawn, frame times.
3. **The rest of the nest,** and save, load, and away in the middle of it.
4. **Eggs to ants:** laying, feeding, pupa, pale ones, growing; the larder and the hunting parties.
5. **The player digs in:** guards, brood carried, holes closed.
6. **In new land by itself.**

Tests, category `driver_ants`, five: a band digs its first hall and the queen gets in; saved and loaded in the middle of a job; **away for five days from before the first hall is done**, then the nest is finished, the queen lives and nobody is missing; a filled tunnel is dug again; laid by the world itself (piece 6).

## Not known

- Whether the queen goes nicely over the top and the foot of a 45 degree ramp. Only a stiff stick was tried on paper. If not: a ramp half as steep, twice as long, 120 cubes more for the first one, and the first hall is done after about 17 minutes instead of 14.
- How much of the time ants really work. Three quarters is a guess and matters more than any other number.
- Whether the walking pace stays as part 1 picked it. At the films' pace all of it takes 4.6 days, the first hall still 16 minutes.
- How many crumbs can be drawn when six dig at once.
- Trees: only the fig's wood under the ground was looked at.

## Two questions for the user

1. **Is this the home?** Two halls, a larder, small tunnels, one wide way for the queen, and a ring of soil you can see from afar. It is ant-sized: you look in through a hole or a window, you do not walk in. *Recommended: yes, and build piece 1 first, the empty nest, so you can look at it.*
2. **What do they eat until there are raids?** *Recommended: small hunting parties, from dusk to mid-morning, that bring home crumbs from the grass, and dead animals; no living animal is hunted yet.* The other way: they need no food until the raids are there. Simpler, but then nothing goes on at the nest once it is dug.

## Sources

Gotwald 1982, "Army ants", in *Social Insects* (read in parts, through Exa: nest types, depth, 27%, 20 kg a day) · Savage 1847, "On the habits of the driver ants" ([BHL](https://biodiversitylibrary.org/item/100203)) · Lenoir on Leroux's thesis, dictionnaire-amoureux-des-fourmis.fr ·
Borowiec 2016 ([ZooKeys 608](https://pmc.ncbi.nlm.nih.gov/articles/PMC4982377/)) · Kronauer 2009 ([review](https://pmc.ncbi.nlm.nih.gov/articles/PMC2842746/)) · [ZooKeys 2026](https://pmc.ncbi.nlm.nih.gov/articles/PMC13535510/) (our species, *D. molestus*) · Berghoff's thesis ([Würzburg](https://opus.bibliothek.uni-wuerzburg.de/frontdoor/index/index/docId/422)) ·
Möbius 2008 ([defence](https://www.greencorridor.info/data/Mobius2008.pdf)) · Mahar 2016 ([curtain](https://digitalcollections.sit.edu/isp_collection/2349)) · Lang, in Wheeler 1922 ([soil](https://doi.org/10.5281/zenodo.6288901)) · Tercel and others 2026 ([review](https://ecoevorxiv.org/repository/view/15381/)) · the rest in `docs/research/driver-ants.md`. Google's search page asked for a robot check on 23 December, so nothing here is from Google.

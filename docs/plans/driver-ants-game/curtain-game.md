# The living curtain in the game

How it looks and moves is `curtain.md` (the look session's); this is how the game draws it, and the room to see it in.

## To try it
In a creative world, on flat ground with about 20 blocks free ahead (the room clears an oval of about 30 by 28 blocks, 18 high):

| Command | What it does |
|---|---|
| `/antcolonies curtain room` | a tree on a bank of red soil in front of you, and in it, behind glass, the hollow with queen, brood and curtain |
| `/antcolonies curtain ants <n>` | how many ants it has, 0 to 2,000 (as many as `curtain.json` has places); they climb in or out. 1,000 is a full nest, 2,000 the great one: down onto the queen's back |
| `/antcolonies curtain real <n>` | how many of those are real driver ants (0 to 150) |
| `/antcolonies curtain night` / `day` | about a third stays, the others climb out and leave; in the morning they come home |
| `/antcolonies curtain fright` | as if the window were broken |
| `/antcolonies curtain info`, `off` | what it is doing; the curtain taken away, the room stays |

Walk up to the glass: a shiver runs over it, from the ant nearest to you, and a smaller one every nine seconds while you stay. Break the glass or the roof: they let go, fall, run about, and hang up again after about half a minute.

## How it is built
- **One entity, `curtain/LivingCurtain`**, in the middle of the room's floor. It knows how many ants hang, since when, and what frightened them (`CurtainState`, about ten numbers). Only those are saved and sent.
- **`CurtainPlan`** reads `curtain.json` from the mod's jar. A missing or broken file: a curtain without ants, the reason in the log and in `curtain info`.
- **`CurtainMotion`** works out where every ant is at any moment from the plan, the state and the time alone. The server and every player's game do the same sums, so nothing about an ant's way is sent.
- **Real ants** are ordinary driver ants that the curtain puts in their places by the same sums. They do not think while they hang, are drawn with the others, are never saved, and are made anew. Struck, one lets go and is an ant like any other; her place stays empty until `real` or `ants` is given again.
- **Drawing (`client/curtain`)**: every pose of every size lies ready on the graphics card (`AntMesh`). A frame tells the card only which pose, where, and how light, once an ant; the card works out what lies between two pictures of a pose. Left out: a curtain behind you, behind solid blocks or past 64 blocks; ants off the screen; parts thinner than about a pixel. From 3.5 blocks (medium) and 5.5 (soldier) the simpler models.
- **Light**: the world's own at each ant's place, times the look session's `open` (how much light gets in to her), plus the shine of the armour, in our own small shader (`shaders/core/curtain_ant`). Without the shine the ants read as black hair. With a shader pack on, the ants go through Minecraft's creature shader so the pack lights them; that is slower (each ant is set up in full).
- **The room (`CurtainRoom`)** is built block by block in code. The window is our own **clear glass**: Minecraft's glass has a white frame that ran right across the queen.

## In a real nest
`LivingCurtain.setRoom(minX, maxX, minZ, maxZ, leftHole, rightHole)`: the open room in the curtain's own coordinates and which holes at the back of its side walls are open (`CurtainSpace`).
Saved and told to the players; may be called as often as one likes. Ants then use only the open holes (from the far side they go along behind the mass), run about only where it is
dug, and always climb the back wall. Who of the queen's court would stand in soil is left out. A change waits until a coming, going or fright is over; the few who are only passing through then vanish.
Without the call it is the test room.

The young beside the queen grow in number with the curtain, one by one: none at 0 ants, all from 1,000 on. Nothing to call for that.

## Choices (Claude's; the user was asleep)
- 2,000 ants to begin with, none of them real: the great curtain takes the queen in, as the user pictured it. With 1,000 it hangs free over her and one sees her whole.
- Night leaves 35 in 100. The change takes up to about 25 seconds; a new wish during it waits until it is done.
- One in 18 more is always on her way through: two of three over the curtain, the third down a wall to the queen and back. On each of the
  look session's climbing ways go two ants, half a round apart.
- They go up and down only where `CurtainRoom` has a whole wall from floor to roof: the back's middle, the left side's front, the right side's front
  (`CurtainMotion.climb`). In a nest: see below.
- Fright: down strand by strand in about a second and a half, home from 12 seconds on, all hanging after 40. Who stands on the queen's back scrambles off her. The queen's court of 14 stays with her.
- **They look at you.** Soldiers within 1.5 blocks of where the shiver begins stop, lift their heads and open their jaws for about three seconds (the look session's `stare`), and
  again with each smaller shiver. The game keeps ready clips for the way there and back, four for each pose.
- The shiver begins 3.6 blocks from the middle (about a block from the glass: nearer than 2.8 nobody can come). It trembles 2.2 times and draws in twice
  as hard as the look session's numbers, which could hardly be seen from the glass. Each strand also swings a little for itself.
- The queen lays three rounds, then rests one.
- Young ones (grubs) in the mass are carried by a medium one when they move. They are never real.
- The queen under a curtain is drawn by the curtain, so she has the same light; struck, she is drawn the usual way again.
- Nobody hangs under a roof block that is gone; mended, they come back. A block broken or mended while they are climbing home after a fright counts
  once all are home (up to 28 seconds later), so nobody vanishes on her way.
- The pale back wall stays: it is what makes black strands readable. A darker one was asked for only if cheap.
- The clear glass has no picture at all: every glint on it lay over the ants as a grey square.

## Looked at in the game's own pictures
Two judges who did not know the plan saw the films, one after the other: 7 and 7.5 of 10 for looks, 5.5 both times for life. Mended after the first: ants climbing up thin air,
turning round in one picture, walking through the raised earth, a neat oval on the floor, legs missing on the small ones, grey glints. After the second: the shiver, the court
that stood still, the crowd that ran in a ring, the fall as one block. What was mended after the second has not been judged again by anyone but Claude.

With Sodium 0.8.13 and Iris 1.8.14 the picture is the same as without. With a shader pack (Complementary Unbound) the ants are lit by the pack: darker, and without our shine, but
right in place and shape.

A second fault hunt found nine things, all mended: who comes and goes no longer blinks when night and day follow each other quickly, nobody walks upside down on the air of
a hole in the roof (they go round it), a mended roof block during a change, a fright from far away, the clock under heavy load.

## What it costs
`./gradlew runFilm -PcurtainCost -PfilmSize=1920x1080 -PfilmScene=tools/film/curtain_cost.film` (three rounds through all the numbers; the middle one of the three; `client/curtain/CurtainMeter`).
Milliseconds, from 3 blocks before the window, 23 December 2026, GeForce RTX 3080. 60 pictures a second leave 16.7 ms for a frame; a server tick may take 50.

| Drawn | of them real | Whole frame | the curtain's part, processor | the same, graphics card | Server tick |
|---|---|---|---|---|---|
| 0 | 0 | 0.57 | 0.18 | 0.04 | 0.46 |
| 100 | 0 | 0.67 | 0.28 | 0.07 | 0.43 |
| 250 | 0 | 0.77 | 0.37 | 0.10 | 0.45 |
| 500 | 0 | 0.92 | 0.53 | 0.16 | 0.44 |
| 1,000 | 0 | 1.26 | 0.86 | 0.29 | 0.42 |
| 2,000 | 0 | 1.91 | 1.50 | 0.48 | 0.43 |
| 2,000 | 25 | 1.99 | 1.53 | 0.54 | 0.47 |
| 2,000 | 50 | 1.94 | 1.51 | 0.53 | 0.48 |
| 2,000 | 80 | 1.92 | 1.50 | 0.53 | 0.50 |
| 2,000 | 100 | 1.93 | 1.50 | 0.49 | 0.50 |
| 2,000 | 150 | 1.93 | 1.50 | 0.54 | 0.54 |

Measured on a quiet computer (9% busy, nobody else at work), Minecraft's own drawing, no Sodium, no shaders. The three rounds lie within 0.1 of each other for the frame, within 0.4 for the tick.
So the great curtain costs the processor 1.3 ms a frame and the graphics card 0.4; 150 real ants add about 0.1 ms a tick and nothing one can see to the frame.
With Sodium and Iris (no shader pack; another game was at work for half of it): 0 ants 0.64 a frame, 1,000 1.32, 2,000 1.97, 2,000 with 150 real ones 2.31 (0.62 a tick). The same but for the other game.

**Not covered:** other computers (a weak one may need 3 to 5 times as long: a guess); the moments of a fright, a dusk or a dawn, when every ant is on her way; a shader pack (slower, not measured); several players;
real ants that have let go and walk about by themselves (about 0.02 ms each a tick, from the termites' measurements); and a whole colony round it (its own session measured about 3 ms a tick with 80 real ants).

**How many real ones (Claude's pick): 50.** A real one looks and moves like the drawn ones; all she adds is that she can be struck. With 50 in the great curtain the nearest real one is about 0.18 of a block from any
ant you aim at (nine times in ten within 0.35), 11 to 17 on each side; so a blow finds one mostly, not always, and a blow at a drawn ant does nothing. With 100 it is 0.13, with 150 0.10: little gained.
More cost little while they hang, but each is a full creature the moment she is struck loose, and those are better spent on the ants outside that dig, carry and raid.
Worked out from the places, not tried by a player with a sword. The room begins with none: `/antcolonies curtain real 50`.

## Weak points
- In a nest they go over the soil that is really there (`CurtainSoil`, cube by cube): along what hangs from the roof, into the bites in the walls, round what is not dug yet. Before, a nest was a plain box to them and they went through all of that. Strands whose place is still in soil are not there until it is dug. While somebody digs their ways are found anew every 3 seconds at most.
- Ants on the floor and the roof walk through each other; nobody makes way.
- On the back wall they climb without a shadow, so from the front it can look as if they hung in the air.
- `/tick rate` far over 20 makes them stutter.
- The queen herself does not start at a fright.
- A blow at a drawn ant goes through her.
- The film was made just before the look session's last small change (one ant moved, soldiers open their jaws a little slower, the sway fades out over a longer way).

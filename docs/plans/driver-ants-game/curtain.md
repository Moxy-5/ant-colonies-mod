# The living curtain: how it looks and moves

Made on the night of 23 December 2026 while the user slept. Only the look: no Java here. The game part is the session "Living curtain 2" (branch `driver-ants-curtain`).
What the user asked for: "make it look really good and realistic to the mod it doesnt have to be all real ants they can just be effects like the bees for now ... my goal is for it to look good in minecraft".

| Command | What it does |
|---|---|
| `python tools/driver_ants_curtain.py` | grows the curtain and writes `savanna/src/main/resources/assets/antcolonies/driver_ants/curtain.json` (twenty minutes or so: first a thousand, then the great one round them) |
| `... again` | the ants of the last run, with the poses, the light, the climbers and the numbers of the movement made anew (one to two minutes) |
| `... seeds FOLDER 1 2 3` | grows several great ones side by side round the same first thousand, to choose the best by eye; write its number into `WIDE` in the tool |
| `... check` | looks the file over: order, claws in empty air, bodies in each other |
| `... poses OUT.png` | every pose from her back and from her side |
| `python tools/driver_ants_curtain_film.py day` | a film (`day`, `thickness`, `close`) into `Blockbench/Driver-ant-films/films/` |
| `python tools/driver_ants_curtain_drop.py film`, `..._dusk.py film` | the two scenes: somebody breaks in; the evening, when most go out |
| `python tools/driver_ants_curtain_film.py still OUT.jpg [n]`, `... moments day OUT.jpg 0 5 12` | single pictures |

Never edit the file by hand.

## What is true and what is a pick

**Read** (Schneirla 1971 and Rettenmeyer 1963 in [Anderson, Theraulaz and Deneubourg 2002](https://www.carlanderson.ai/PAPERS/selfassemblages.pdf); [Bochynek and others 2021](https://arxiv.org/abs/2110.09017); all of *Eciton*, the American army ants, not of driver ants):
- They hook the claws of their feet into each other's legs and bodies, in chains side by side, which grow together into one mass, a cone.
- **Those on the outside mostly hang head down**: new ones come from the top, run down over the others and hook on at the lower end.
- Bigger workers are more on the outside, small ones and brood inside. A stretched ant goes stiff; only her feelers move.
- It grows from the outside. Disturbed, it comes apart at once.

**Seen** in Daniel Kronauer's film of a dug-up driver ant nest (youtube 34ohTc-wykk, 2:20 to 2:50): a black mass in streaks among pale hanging roots, red-brown soil, white brood in it. The pale roots and the brood are what makes the black readable, so both are here.

**Picks (Claude's):** the shape, the sizes in it (about 6 in 10 medium, 3 in 10 small, 8 in 100 soldiers), about 3 in 100 grubs, a few ants under the roof around the rim, the ants on the queen's back, the side bunches, every pose, all the numbers of the movement, the shiver.

## The file

| Key | What |
|---|---|
| `unit` | blocks in one pixel of the model file, for each size |
| `slots` | who hangs where, 2,000, **in the order to draw them**: the first n are always a whole curtain, and `holds` only names earlier ones. The first 1,000 are a young nest's: in the middle and high up, within about 1 block sideways and 0.45 to front and back (a few reach 1.3 and 0.6). After that it comes down to the queen, then spreads along the roof to 1.6 blocks each way |
| `poses` | `poses[size][pose]`: `seconds`, `loop`, `holds` (the claws that hold in this pose, her own left and right: `l1` is the bone `leg_r1`, the model has the names the other way round), `frames`: evenly spaced, `{bone: [rx, ry, rz, px, py, pz]}` as in a clip file; a bone that is not named has all zeros |
| `walks` | from 100, 175, 250, 375, 500, 625, 750, 875, 1,000, 1,250, 1,500, 1,750 and 2,000 ants on: those who climb about over the others (take the biggest number that is not above yours, and change over to another set only while nobody is looking: the climbers stand elsewhere in it). `path`: closed, evenly in time, `[x, y, z, qx, qy, qz, qw, step]`; `seconds` for one round. `step`: how many loops of the pose `climb` she has done up to there (0 to `steps` over the round). Take the pose's moment from it (`step * seconds of climb`), not from the clock: she slows down and stops now and then, and so her claws do not slide. Blend the turns the short way round (if the dot product of two neighbours is below 0, negate one): **from the last entry to the first the sign is always flipped**. Climber number i starts at `i * 0.37` of her round; her light is 0.95 |
| `roots` | the hanging roots they hang on, straight pieces: `from`, `to`, `thick` (blocks). **They sway with the ants** (the same `carried` for both ends), or the claws would slide on them |
| `roof` | the height the topmost ants hold on to: 2.0 |
| `motion` | the numbers of the movement (below) |
| `counts` | the numbers of ants that `open` is worked out for: 100, 250, 500, 1,000, 1,500, 2,000. In between: blend evenly; where the lower one is null take the higher one |
| `check` | where a few bones' turning points lie in the first frame of their pose, for a test |

A slot: `size` (`small`, `medium`, `soldier`, and `grub`: brood held in the mass), `pose`, `at`, `turn` (x, y, z, w), `holds` (empty: she holds the roof, a root or the queen), `layer` (`core`: the chains it is hung on, `skin`: those on them, `fringe`: the lower ends and the rim at the roof), `phase` (0 to 1, times the pose's `seconds`), and
`alone` (only some have it): `[pose, n]`: as long as there are no more than n ants, she hangs in this pose instead: the last of her chain, feeling about for the next one. And
`open`: how much light gets in to her (0 to 1), one number for each of `counts` (null: she is not there yet), and
`fallen`: `[x, y, z, yaw]`, where she lies after a fright: ragged, in clumps, heaped and thickest round the queen, some stragglers far out, nobody in the queen herself, and never much higher than her back (deep heaps settle into each other). The first 1,000 keep within x 1.36 and z 0.9. She stands upright; `yaw` turns about y, 0 is head towards -z.

**Where a point of the model goes:** `at + turn * (unit[size] * p)`, `p` in pixels as one sees the model (the exported `.geo.json`'s x with its sign turned round; the models are the `.bbmodel` files in `Blockbench/Driver-ant-films/models/`), y up, her head towards -z, feet at y = 0.
A looping pose goes from its last frame back to its first; one that does not loop (`let_go`, `land`, `hook_on`) ends on its last frame.

## How it is made

It **grows**, as a real one does. About fifteen "ropes" begin at the roof; the ones in the middle are the longest, and some end in a long thin chain. For each new ant the tool picks the rope that is the most behind, lets her slide in from outside until she touches
somebody, tries the poses, and keeps the place where the most claws find a hold. She must hold on with two claws at least, one of them above her. That is why any first n are a whole curtain, and why nothing looks like a grid.

**The great one** (from 1,000 on) grows on from there: the middle ropes get longer until they reach the queen's back, where they spread out like a foot; new ropes go down to the floor beside and behind her (in front stays open, so that one sees her);
and on each side a bunch of its own hangs on its own roots. About 90 ants lie on her back round the feet of the chains, most of them holding on to her and to another one, so that she and the mass are one. None of them is a soldier: she would stick out like a plank.
The tool takes her as a body at x 0, z 0.05, 1.2 long (her model is a little longer behind, x -0.63 to 0.75), 0.27 wide, 0.275 high, turned by 10 degrees: the same whichever way round she lies.

An evenly spread grid had been tried before and looked like beads on strings.

## Black on black

The ants keep the colours the user chose. Four things together make the mass readable, most important first:

1. **A shine that runs over the round body.** For the shine only, each corner of a box gets the direction it would have on a round body (out from the middle line of its part), not the flat one of its face. So every belly has a light streak along it and every head a soft spot.
   In the game without a new shader: the white overlay, per corner (`OverlayTexture`, the row that flashes white, in steps of 1/20). The formula is in `tools/driver_ants_curtain_page.html`, `antMat`. Legs get a quarter of it, thorax and head about 0.6. The numbers: gain 1, shine 0.92, depth 0.80.
2. **Depth.** Her light times `1 - 0.8 * (1 - open)`, and her shine times `0.05 + 0.95 * open`: the inside is black and without any shine, the outside clear. This is what makes strands out of the mass at two to three blocks; before it was made strong, the middle looked like noise.
3. **Pale roots and white brood** in it, and red-brown soil behind the gaps.
4. **Legs along the body.** With the legs out to the sides the mass looked like a tangle of sticks. Folded along the chains, it reads as strands.

## How it moves

All of it hangs from the roof, so everything is 0 there and grows with `h`, the distance below the roof. **And it is 0 again for whoever stands on the queen or on the floor**: sway, breath, lean and drawing-in are times `k*k*(3-2k)`, `k = (y - stands[0]) / (stands[1] - stands[0])`, kept within 0 and 1. The passage has to be long (0.25 to 1.15): with a short one the sway pulls the thin chains apart just above the floor. The exact lines are in `tools/driver_ants_curtain_acts.js` (`freeAt`, `carried`, `lean`, `shiver`, `pulled`).

| | Why | What |
|---|---|---|
| each ant | she holds on and is tired | her pose's quiet loop, begun at her `phase`: one claw takes a new grip, the feelers sweep, the belly breathes |
| sway | she hangs | `far * (h / 1.3)^1.6`, two slow waves that do not fit into each other, a little later from side to side |
| breath | hundreds breathe and shift | the mass gets wider and narrower by a few hundredths, the wave going down it |
| climbers | there is always somebody on her way | `walks`: slowly, with short stops, and never over a soldier's face |
| shiver | **somebody comes near or touches it** | from that place it runs out through the mass at `speed`: each trembles for `seconds` (neighbours together, and it begins softly), and the mass draws itself in a little and lets go again over `slow` seconds. Those at the roof do not move: the drawing in is times `min(1, h / 0.6)` |
| the stare | the same | every soldier within `stare.reach` of the place who is in one of the poses `guard`, `hug`, `hug_b` stops where she is, lifts her head and opens her jaws wide: her pose with `_stare` at its end (`guard_stare`, `hug_stare`, `hug_b_stare`), from `after` seconds after the shiver has come to her, blended `in`, held for `seconds`, blended `out`. This is what tells the player "they have seen me" |

**The climbers' ways.** The tool makes a landscape of the front of the mass and one of its back (how far out the highest body is at each place, with the small holes closed) and lays smooth closed loops over it, long and thin, mostly up and down, with round ends no tighter than half an ant. No way crosses another on the same side, nor a soldier's face.
Before, each way was felt out step by step round one rope, and the climbers flipped round on the spot at the top and bottom.

**Settling.** When all are there, each ant shifts about a little where she is and takes the pose in which the most of her claws have hold (`settle`). The first thousand in the file are the best-looking of sixteen that were grown, the great one round them the best of eight.

## Checked

`check` measures the written file. Now: nobody hangs on a later one; of the 11,485 claws that should hold, 458 are further than 0.02 blocks from anybody at every moment of their loop; three ants hold on with fewer than two claws; four bodies are a little deep in another
(it had been 266 of 1,000 until the tool looked along the slanting way she comes in by).
A helper measured the whole thing box by box. What it found and what was done: climbers flipping (new ways), roots standing still while the ants sway (they sway now), legs through heads, grubs and the roof (of the best places the one with the fewest is taken),
soldiers waving legs in the air (they must have hold with four claws at least), the last of a chain reaching for a next one who is not there (she gets the pose `tail` or `reach`).

Left as it is: in the thick of it legs still pass through legs and here and there through a body. Nobody can follow it there, and it would take a pose of her own for each of the thousand.
Climbers brush a leg through a neighbour now and then, and with fewer than 250 ants there are only one to three.

## The two scenes

`driver_ants_curtain_drop.js`: light breaks in, a shiver, the lowest let go first, they tumble (some hold on to each other), heap up round the queen, spread out with the soldiers outside; later they climb the walls and roots and hang again.
`driver_ants_curtain_dusk.js`: from the lower and outer ends inwards they climb up over the others, along the roof, down the walls and out in a column between soldiers; the queen comes into sight; the rest stays with her and the grubs.
Both have a `check` that measures, for every climber ten times a second, whether something is within a leg's reach. They are made to look at; the game does it with its own code and takes timing and order from here.

## How many

Claude's pick: a young nest 100 to 500, a grown one 1,000, the oldest and greatest 2,000. If 1,000 costs too much, 500 still looks good. At 500 one still reads single strands best; the 2,000 are what "the queen in a living curtain" looks like.

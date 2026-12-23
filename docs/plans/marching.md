# Marching: one stream for any size and any speed

How many bodies walk one way together. Made for the film of the driver ants moving house; no game code yet. The rules are in `tools/march.js` (plain sums, one step a game tick, no species in them), made to be carried over to Java line by line.

- `tools/march.js`: `Trail` (the way), `March` (who walks where and how fast), `Legs` (the feet).
- `tools/march_play.js`: draws a march on the film's stage. In the game this is the ant's own renderer.
- `tools/march_lab.js`: the test bench. `node tools/march_lab.js [places|springs|gaps] [flat|step_up|step_down|corner|narrow|hole|stop|queen]`, `... feet`, `... adapt`, and `... sweep [narrow|hole|corner|step_up|step_down]`: does everybody get through? Run the sweep after every change to `march.js`.
- `tools/moving_house.py film | test | cricket | moments`: the films. Shots and scenes: `tools/moving_house_story.js`. Land and drawing: `moving_house_world.js`, `moving_house_stage.js`.
- `tools/march_moments.py`, `tools/march_moments/*.py`: the little scenes made by hand.

## The idea

Nobody has a place. Each one only looks ahead, about a second of her own walking, and does three things:

1. **Where:** she weighs every lane she could walk in and takes the best one: how fast she could go there, how far it is, what is in it, whether something closes it further on.
2. **How fast:** she keeps a gap to the one ahead that grows with her own length and speed. No gap to anybody behind her.
3. **Legs:** her steps come from the ground she really covered. A foot that is down is a spot on the ground and stays there.

Rows, lanes, overtaking and closing up are nowhere written down. They come out of the three.

**The rule that keeps it from jamming:** everybody minds only those whose nose is ahead of her own. The first is always free to go, then the second, and so on, so no knot can last. This was the last thing found and the most important one.

## What a species has to say (data only)

| | small | medium | soldier | queen |
|---|---|---|---|---|
| long, blocks | .130 | .207 | .379 | 1.40 |
| wide (most of her leg span) | .062 | .102 | .170 | .42 |
| high | .028 | .045 | .080 | .27 |
| walks by herself, blocks a second (film) | .28 | .31 | .25 | .17 |
| ground a stride covers, blocks: slow, walk, hurry | .031 .044 .051 | .053 .079 .083 | .077 .108 .112 | .14 .17 .18 |

And: how high a foot comes, where the six feet stand, and any of these jobs: `first` (feels her way, nobody before her), `front` (what she carries sticks out that far ahead of her), `lane` (likes to walk there: the queen in the middle), `post` (leaves the stream there, turns outwards, stands), `keep` (stays at a place beside somebody: the queen's crowd).

The game's own paces are higher (.65, .90, .75, .35). The film uses the approved hurry walks, which look right at their own speed; at game speed the legs blur.

## The way

The ground is laid out as a strip: `s` along it, climbs counted as length, `d` to the left. A one-block step up or down is just more way, so the march does not know about hills. Each lane is laid over the ground by itself; a lane that is much higher or lower than the way (a stone, a hole) is closed there. From every closed place a slanting funnel is worked out backwards: far off she drifts over (0.30 blocks aside for a block ahead), close by the corner itself counts as closed, so nobody stands with her nose at a wall. A run of open lanes that ends blind (beside a log, between a stone and the edge) is closed too, unless the whole row ahead is closed. Something that falls on the way or is taken away: `block`, `open`; the funnel is worked out again round it.

## The numbers that matter (`RULES`)

| | value | what it does |
|---|---|---|
| near, headway | .10 of her length, .16 s | the gap: a little of her length and a sixth of a second of her walk |
| close | .45 s | how soon a wrong gap is made good |
| react | .16 s | how soon she takes on a new speed |
| far | .35 | how much she goes by the one two ahead: no wave runs back through the line |
| look | 1.1 s, at least .35 blocks | how far ahead she weighs lanes |
| think | every 4th tick | each at a tick of her own: a quarter of the work |
| aside, turn, spin | .55 of her speed, .22 s, 4 radians a second | how she changes lanes; longer bodies turn slower |
| over, patience | 1.6 times longer, .5 s | small ones climb over a big one who holds them up |
| slowest, owe | 1.6, .22 | slower walking takes shorter steps, not slow-motion ones; standing, all six feet come down |

No stop and go: the line stays calm as long as `headway` is not shorter than `react`. Make her react slower and the gap has to grow with it.

## What was tried, and measured

220 bodies, small, medium and soldiers mixed, on 14 blocks with a way .84 blocks wide.

| | the raid's march of today (*places*) | everybody pushes off everybody (*springs*) | the one chosen (*gaps*) |
|---|---|---|---|
| in each other, open ground | 18 % | 0 | 0 |
| step up, step down, corner | 18 to 20 % | 0 | 0 |
| gap one ant wide: in each other | 20 %, and through the stones | 34 % | 1.2 % |
| half the way a hole | walks over the hole | jams: 17 still stuck after 400 s | all through in 122 s, .4 % |
| everybody stopped for 6 s: flows again after | does not stop at the wall | 1.0 s | .8 s |
| queen in the stream: in each other | 14 % | .7 % | 0 |
| evenness (0 is perfectly even) | .49 | .25 | .39 |

- *Springs* is just as good on open ground, and even smoother. It fails where it counts: pushed from behind, the ones at a gap wedge each other.
- *Gaps*, the sweep: gap, hole, corner, step up and step down, at .2, .35, .5, .75, 1, 2 and 3 times the speed, small, mixed and only soldiers, three dice each. 315 runs, nobody left. In each other: 0 at the corner and the steps, at most .9 % at the hole, at most 4.2 % at the gap (mixed, twice as fast; only soldiers at most 1 %).
- Slower (.35) and faster (3 times), only small, mixed, only soldiers: 0 % in each other on open ground in all nine. Only soldiers through a gap one soldier wide is slow (36 to 60 % stand and wait); that is right, there is room for one.
- Feet: a foot that is down moves 0 at every speed and on every ground. 99 of 100 stand within the half step they should; at the gap, where they turn on the spot, up to twice that.
- Known weak spot: on the inside of a tight bend the way turns under her faster than she covers ground, and once a foot was left .14 blocks behind for a moment. In the game: let the bend of the way count for the beat of her legs, too, as her own turning already does.
- Cost: about 1 millisecond a tick for 290 walkers in JavaScript, 2 at the hole with 320.

The whole move (400 ants with queen, guards, bridge and step) with three dice: the last walker is home after 191 to 198 s; the 8 to 11 guards still at their posts stand there until they are called off, and then go home too (all 400 after 250 to 261 s). In the game somebody has to call them off. On the bridge, 3.5 to 4.3 % stand and 2 to 3 % touch somebody (more than a quarter of a body deep); in the block before it 27 to 30 % stand and 6 to 8 % touch: the squeeze is before the bridge, not on it. (The lead session measured it another way: .7 to 1.4 % and 2.0 to 2.5 % in each other.)

**The jam that an earlier version of this note denied.** It said "208 runs with other dice, nobody stuck". The dice of the bodies were always the same ones, and only two speeds were tried. With real dice, only soldiers, at .2 to .75 of the speed, 5 of 63 runs at the gap jammed for good. The cause: the first one at the gap chose a lane that ended at the stone, because two others stood beside the free one, and the fine adjustment that should then have brought her to the middle of the gap gave up after six small steps, .006 blocks short. She stood, and everybody behind her waited. Now the adjustment goes on until she fits. Tried and thrown out: not counting those behind her (the jam was gone, but soldiers in each other went from .3 % to 3 to 7 %), and counting a taken lane once instead of once for each neighbour (6 to 25 %): it is the adding up that keeps a crowd apart.

**Still open** (found by trying to jam it on other courses, about 1,000 runs; one gap anywhere on the way, a wall that falls while they walk, a queen among them and thicker crowds gave no jam):
- *Two gaps side by side* with stone between them: 7 of 90 runs jammed. She stands before the gap that is too small for her, or a little beside the right one, and wants the other; the slanting funnels of the two meet between them, and she takes the slant for a wall when she tries to go across. A trial mend cured it (one who is held up is stopped only by real stone) but adds a function and a condition, and then now and then somebody brushes the corner of a stone. Decide before the game version, where trees and stones make such places.
- *Two gaps one behind the other, offset, with long loads* (`front`): she used to choose her lane as if the load were not there. That is mended (mixed columns: 4 of 9 jammed, now none), but only soldiers with loads .12 long still jam in 4 of 9 runs when the walls are .8 blocks apart. Probably too little room to turn; not proven.
- A gap lets a body through that is a little wider than the gap (about a tenth), because her legs fold. One who is too big for the only gap stands before it and holds some of those behind her: the way has to be wide enough for the biggest.

Mistakes on the way, so that nobody makes them again: standing dead before a stone (no funnel yet); two at a gap each waiting for the other (before the nose rule); the biggest one behind shoving the first one off the gap (now whoever is at the gap is not pushed from behind).

And the ones that only showed up in the whole move: ants in a blind corner beside the bridge, stuck for ever (now such corners are closed, and somebody who is caught in one walks out); the queen and one of her crowd each waiting for the other (now whoever is ahead of her leader never stops for her); a guard carried past her post by the stream (she takes the next free one, or stands where she got to); a long body swinging its tail through its neighbours when it changes lanes (now it turns less, the longer it is).

## What the old marches took for granted

- **Each behind the one called before her:** that the order they are called in is the order they stand in. They stood waiting to be passed, and moved in jerks.
- **The ribbon (rows of three and two, fixed places):** that a place that is right on flat ground can be stood on. In the savanna places fell on one-block steps and beside holes; fifteen raiders piled up at one grass bump while the front went on for fifty blocks.
- **The raid's stream of today (`RaidMarch`):** one spacing for all sizes, counted from the front. One who is held up makes everybody after her hurry or dawdle, and it does not look ahead for how wide the way is.

What they have in common: a place was worked out for her, and she had to get there. Here there is no place to miss.

## Into the game, for any species

1. `Trail`, `March`, `Legs` into the `framework` mod as plain classes; the species gives the table above as data. The scout's trail of block positions is the middle line.
2. One `March` for each column on the server, one step a tick, 100 to 150 ants. Her place on the strip is a wish: the ant's own legs walk her there, so falling, water and being hit stay as they are. If she is more than half a block off (knocked away, fallen), she leaves the march and joins again where she is.
3. When the ground changes (a block placed or broken near the way), lay that stretch of the strip again. That is the dear part: a few blocks at a time.
4. The client draws the feet from the place and beat it is sent, as `march_play.js` does.
5. Not tried yet: two columns that cross, traffic both ways in one stream (now only in the scene `wrong_way`), a way that is laid while it is walked, chunks that are not loaded.

For the Matabele ants 2.0 nothing has to change but the table: their sizes, their speed, a narrower way.

## The driver ants' move: real, borrowed, invented

**Real, seen on driver ants (Dorylus):** they move at night and in cool hours, for one to three days, mostly every 10 to 20 days, about 90 to 230 metres (Schöning, Njagi and Franks 2005; Leroux on the Lamto savanna; Raignier and van Boven 1955 after Tercel and others 2026). The main line is about an inch wide without the soldiers, four to eight abreast. The brood is carried under the body, all sizes carry (Lang in Wheeler 1922; Savage in Wheeler 1910). Soldiers stand along both sides, across the way, heads up and jaws open (Perkins 1869, Santschi 1914, Gotwald 1995). They walk over one another. The queen walks in the middle in a thick crowd. After a disturbance they take the same way again (Mahar 2016). They bridge water on stems.

**Borrowed from the American army ants (Eciton):** the queen leaves after more than half have gone; the column gets wider and thicker round her; some ride on her; she slows at hard places (Schneirla 1944, Rettenmeyer and others 1978). The last ones run back a little, then after the rest.

**Invented:** the dropped grub, the climb over the soldier's head and the look-out on top, the tumble, the dance of two who cannot pass, waiting for a gap, the pale newborn who is pushed, the drumming at the new hole, the sleeper on the queen, the last egg.

**The field cricket.** Real: driver ants hunt mostly insects; the sting is not used; prey is cut into pieces that can be carried (Gotwald 1972, 1974); two carry one piece facing the same way, the big one in front, a small one behind; in Dorylus wilverthi 39 % of the prey pieces go home in teams (Franks and others 1999, 2001). Borrowed: holding the prey stretched by its legs (weaver ants, Eciton), a short tug against each other before they agree (wood ants, Sudd 1963). Invented: that so few are enough, the one who is thrown off and comes back to the same leg, the soldier who ends it with one bite, who cuts what and in which order, the run along the leg, all the timing.

**Smaller than real:** about 400 ants in the film, 150 in the game's nest, millions in a real one; 14 blocks instead of a hundred metres; one evening instead of days.

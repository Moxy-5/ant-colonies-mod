# The honey badger's hive raid (planned 2026-12-10)

**The user's ask (2026-12-10):** "making a duet animation of him climbing up a tree with his claws than he goes to the
branch of the beehive than leans off the side of it and swipes it taking a chunck of the beehive with his paws than
putting the chunk in his mouth while his paws are covered in honey he licks them than goes down the tree ... lets plan it
out thoroughly". **Claude makes the clips** (the user: "ill have you make them"). **Neon's model is not changed** without
the user's word (the user: "I spent alot of time on it"); the honey-amber eyes are Neon's own change, waiting for Neon
to save it on `neon/studio`. Animals are fun first, inspired by real life (CLAUDE.md).

## Step 0, the trees measured (done 2026-12-10, `claude/badger-tree-survey`)

`BadgerHiveReachTest` (`savanna/src/test/.../worldgen/`, a plain test, about 15 ms a tree) takes 1,000 big trees by new
land's own dice and 80 grown figs, puts each wild comb where new land hangs it (`WildHives.site`; trees with a hole take
a hollow instead and are left out), reads every tree at quarter-block size (the new acacias' limbs are quarter-block
cubes) and finds the cheapest way up for a badger: a point on the wood's surface with half a block clear of the bark,
standing on wood or clinging to its side, never hanging under it, walking costing half what clinging does. Leaves are
solid to him (they are in the game). Report: `savanna/build/minecraft-junit/build/badger_hive_reach.txt`. The page
`python tools/badger_way_up.py` draws 16 of the trees with their way (the artifact "The Badger's Way Up").

| What | Measured (481 acacia combs, leaves solid) |
|---|---|
| How high the comb hangs | its top 12.4 blocks up on average (5 to 18), 6.9 blocks out from the trunk's foot |
| What holds it | an acacia limb 424 (88%), a trunk lean 57; the wood over it about 1.2 blocks thick; on figs always the trunk |
| Standing on the limb beside it | 56% (87% if leaves were no bar): on the limb's step right beside the comb, his feet level with its top or up to half a block over it (0.25 or less 174, 0.5 87, 0.75 11) |
| Clinging to the bark beside it | 92% within half a block (100% through leaves); every fig comb |
| No way at all | 8% (leaves in every way) |
| The way up | about 16 blocks: about 7 straight up the trunk's bark, then about 5 walking up the limb, 130 of 160 limbs 30 to 45 degrees steep, 26 of them 15 to 30, level 4 |
| Twigs | never: the limbs he walks are broad |

What the measure does not know: his real body and its turns (a point with room round it), how the game will move him
(his box against whole-block trunks), the leaves he brushes past at the edge of the room.

## Step 1, the key poses (built 2026-12-11, `claude/badger-tree-survey`; the user: "yes start step 1")

`python tools/badger_raid_poses.py [out.html]` builds the page "The Badger's Raid: Key Poses" (the artifact of that
name); `--check` prints the checks only. 16 still poses on two surveyed trees (the survey's samples 0 and 8, both
umbrella thorns): A's 14 on tree 0 (its comb under a limb 12 to 13 blocks up), B's 2 on tree 8 (its comb against the
trunk's north face 8 to 10 blocks up). Each pose is posed grips first: the body's place on the real quarter-block wood,
then each paw's spot found on the bark, the limb's step or the comb's wax, the paw laid flat to it (along a slope's line
on the limb's quarter steps, lifted till no pad is in the wood), then Neon's rig solves the leg to put it there.
`tools/badger_pose_fit.py <pose>` then nudges the body's place and turn, the paws' spots and (with `--spine`) the chest,
neck and head inside their limits until every check passes; its best is copied into the pose. Neon's model untouched.

**The checks** (the jank table above, as lines on every paw; every pose passes all of them): the leg reaches its spot
(0.05 px); elbows and knees bend back or out, never forward, never past 150 degrees; wrists inside 90 up or down, 50
sideways, 55 rolled; a holding paw touches (0.5 px), pads no deeper than 0.1 px, claws no deeper than 0.9; no paw in
his own body (1 px); 3 paws hold (2 while the hind pair pushes or he lies); nothing of him but claws in the wood (0.3
px, a forearm 0.5); the paws holding the chunk on it (0.5 px); the chunk at his mouth, between jaw and snout (1 px; the
first check only asked that it touch his head, and a chunk against his cheek passed: tightened); the chunk never in the
wood (0.3 px); the tongue on the paw it licks (0.6 px); a raking paw's claws 0.2 to 1.2 px into the wax, its pads out.

**What the poses found:**
- **His reach, measured again.** The comb's wax fills its block across (step 0 took 0.41 of it). From where he stands,
  with his paw reaching half a block (my estimate of his reach from the model: the front leg and paw about 8 px), the
  comb is in reach: leaning from on top of the limb 33% of acacia combs, hanging off the limb's side by his hind claws
  56%, clinging to the bark beside it 93% (through leaves 70, 92, 100; umbrella thorns 37, 64, 94; camel thorns 22, 30,
  89; figs only by clinging, 100). So the user's picture as a pure lean fits a third of combs; with the hang (his chest
  over the side, hind claws dug in, as the swipe pose does) about half. **B is the raid most combs get.**
- **The limb's end is stepped.** The new acacias' limbs climb in quarter steps (about 45 degrees on tree 0); the flat at
  the comb limb's end is a block across and half a block deep, a step up ahead of it. The swipe lies flat along it, his
  right front claws hooked over the comb's top edge, his left front paw lifted clear of the step ahead.
- **Eating lying down** (my pick; the leaves are three quarters of a block over the limb): his chest on the flat, hind
  feet on the steps behind, head down to the chunk. **The chunk comes up in the claws that tore it** (my pick, changed
  from both paws: the end is narrow and stepped, so the other front paw stays braced on it).
- **A badger's wrist cannot turn its palm flat to a wall beside it** (the rip on B's bark needed a wrist bent 120
  degrees): **B's rip is a rake**, the paw in line with the forearm, the claws curled into the wax.
- **Licking lying down:** a paw lifted under his chin cannot meet his mouth (the mouth is 6.6 px ahead of the neck's
  joint, such a paw only 3 px from it; two tries failed on that idea): the paw reaches forward low with its pads turned
  up and the head comes down over it, turned to that side.
- **Looked at, not only measured:** every pose from behind and close at the head; one fix came from the look: the chunk was bigger than his head (0.29 of a block) and is now a fist-size piece (3.4 by 2.4 by 3 px), smaller after the first bite.
- **Tree 0's fork is a tangle of limbs,** so "over the top" stands on the trunk's bare north face at its top as a
  general haul over an edge; the real moves onto each tree's limb are fitted in step 2.

**Call made (2026-12-11, the user: "Yes, let him hang"):** for the swipe he may hang off the limb's side, his hind
claws dug into the limb and his chest over its edge, so raid A takes every comb in reach that way (56% of acacia
combs) and B the rest he can cling beside (another 37%, 93% in all).

## Step 2, the climbing loops offline (begun 2026-12-11, `claude/badger-tree-survey`; the user: "Yes, start step 2")

`python tools/badger_climb.py [out.html] [--trees=0:6,1:7.5]` builds the page "The Badger Climbs" (the artifact of
that name): each tree's climb played tick by tick (play, quarter speed, a slider; cameras on his side, his other side,
from below, his paws, the tree round him), every tick checked, the strip under the timeline red at a fault.

**How it was found (three starting ideas; the rule "two fails, then rethink" held twice):**
1. His body glided along a smooth line on the tree's way and each paw stepped to a hold near it: the legs' turns and
   reach were made up as it went; failed.
2. Footholds first, the legs guessed to reach them: the same; failed.
3. **The gaits made from step 1's key poses** (the user: "That sounds perfect"): on the bark the hitch (`climb_reach`,
   `climb_gather`: the front paws reach up in turn, both hind feet come up together, then they push him up the key
   poses' own stride, 4.4 px, 16 ticks a hitch: 0.34 blocks a second, a third of the 1 a second the balance check below took), on top of a limb the walk (`limb_walk`, one paw
   at a time, 14 ticks). Each paw keeps the turn, splay and hook of the key pose it lands in; his spine goes from the
   reach to the gather and back. **This one works up a trunk.**

**What makes it work** (each a rule written once, no per-tree numbers):
- **His own way** (`Way`): found for his whole body, not a point: from the open ground near the comb's tree (so he never
  starts on a root step), never in leaves, half a block clear behind his back, a quarter open each side of his middle.
  Smoothed into a line kept clear of the wood for his body's cross-section (`Rail.clear`).
- **The start is the rear key pose fitted to that tree's foot** (its paws on the real ground and bark), then both hind
  feet hop up onto the bark.
- **Every hold picked before he moves,** on the real quarters, on the line at the paw's own place along it (toes along
  it), chosen by his leg's comfort where it lands, halfway through the hold and where it lifts; a hold that would sit
  clear of the bark (lifted off a step's edge) is never taken.
- **A swinging paw** swings out round his side as far as the wood beside him leaves room, its leg neither in the wood
  nor folded past its line; across a corner (the ground to the bark) it goes straight, as lifting it off along both
  faces would put it into his body (his hind feet's hop first did: a knee folded 161 degrees).
- **His tail** lifts off the wood just as far as it must (low on the trunk it would be in the ground).

**Checked:** step 1's checks every tick, plus a swinging paw in the wood (0.3 px) and a holding paw sliding (0.15 px a
tick). Up the trunks of four surveyed trees (the page): tree 0's first 6 blocks, 7 ticks of 373 with a fault; tree 1's
7.5, 17 of 469; tree 4's 8, 7 of 485; tree 7's 10, 10 of 613. The faults: at the top of each push on the lower trunk
his right elbow is 0.31 px into the bark (the line 0.3: a hundredth of a pixel; a real badger's forearms press the
bark when it pushes; three tries at it changed nothing, so it is left showing, not hidden by moving the line); tree 7
has one stumble of a hind foot (5 ticks).

**The forks fail.** Where the trunk meets the limb his way twists round the trunk's corner and over onto the limb's top
in about a block and a half (tree 0: his back turns 120 degrees between two limbs' bases): his hips go 3.7 px into
the wood, paws land on odd quarter cubes, hardly a tick is clean (tree 0 from 7 to 9 blocks: 0 of 180 at first; after
the holds were laid on the line at each paw's own place, 19). Two tries on the same idea, so it stops there. **The
idea that failed:** he can flow through a fork on the same smooth line as up a straight trunk, the paws finding holds
round where the gait puts them. A real badger does not: at a fork it stops below the limb, reaches both front paws
onto its top, hauls itself over (back bent over the edge, hind feet pushing on the trunk), brings the hind feet up,
then walks; and it goes over where the limb's top meets the trunk square, not twisting round a corner.
**The new starting idea (my recommendation, waiting for the user):** the fork as its own piece fitted to the spot, as
the rear at the foot was (it made the start clean): step 1's "over the top" key pose is tried at every place on the
tree where a trunk face meets the top of the limb toward the comb; the place where it fits clean (every paw holding,
nothing in the wood) is picked, his way up the trunk is found to arrive square under it, and the hitch hands over to
the haul-over, then the hind feet come up, then the limb walk. (The user, 2026-12-11: "yes that sounds good".)

**The fitted edge, built (2026-12-11):** `Gaits.over_at` puts step 1's over key pose at any edge (kept as it stands to
its edge, as the rear is to its foot) with its paws on that tree's real top and face, and keeps it only where every
check passes (0.06 s a try; about 80 to 115 edges fit on each tree, many on low root ledges). `Way(fit=...)` goes from
a face onto a top in the tree **only by a haul**, at an edge where the pose fits, after a straight block of face under
it (`APPROACH`, 4 quarters, my pick); stepping from a top up onto a face rising from it, and the start at the ground,
are as before. `route_for` splits the way at each haul into its own rails. The ways now: tree 0 one straight face (35
quarters) and a haul onto the trunk's top at 9 blocks (its old way twisted 120 degrees round the trunk's corner and
stepped sideways down onto a limb); tree 7 a haul at 12 blocks; trees 1 and 4 cling up faces all the way to the comb
(raid B there: no fork).

**The haul failed twice (2026-12-11), so it stops for a new starting idea:**
1. His body blended from the over pose to standing on the top (frame, spine and elbows together), the paws stepping
   between: measured before building (`haulprobe.py`, his body a fifth of the way): every leg is out of reach at once
   (the front paws past their reach over the top, the hind feet past theirs on the face), and the hind feet can land on
   the top only once he is nearly over. A body cannot turn over an edge as one stiff piece.
2. His body bent round the edge on one rail laid exactly through the edge's corner (no rounding cut into the wood),
   his back turning over 6, 10 or 14 px, and each paw's elbow or knee taken from the over pose where it holds wood
   square to his back: tree 0, 1.5 blocks either side of the edge, 77 of 241 ticks clean (48 with the old rail on the
   same square way); the span of the bend changed nothing. At the edge the paws break: wrists turned 95 to 176 degrees,
   elbows and knees flipping forward, ankles 110 to 129; past it the limb walk's own faults (front reach, the elbow in
   the wood). Both taken out again; the trunk climb is as published (tree 0: the same 7 faulty ticks of 373).

**What both assumed:** that the haul is a move rules can make on their own: a blend, or a gait's rule for where the
paws go and how they turn, read from his body's state, once given the right corner. A real badger's haul is not a
gait: it is a short one-off chain of different moves (the front claws hooked over the top pull, the hind feet walk up
the face, one hind foot then the other steps over the edge, then he walks), each with its own way of holding the legs.
**The new starting idea (my recommendation, waiting for the user): the haul as a short chain of key poses, as step 1
made its poses.** The over pose and three new ones made at tree 0's edge and fitted clean with `badger_pose_fit.py`:
(a) the pull, his front paws a step further on the top and his body slid up and over; (b) the hind feet walked up to
the edge; (c) his first stand on the top, the hind feet just over the edge. Each is put at every tree's edge as the
over pose is (`kept`, `put`) and checked there, an edge kept only where all four fit; between two neighbours one paw
(or the hind pair) moves while his body eases a short way, so every tick is near a clean key pose. The same chain
backwards is the way down over the edge, and its first poses may serve the low root ledges.

**Simpler: the climb as ready-made clips (2026-12-11; the user asked whether this was overcomplicating it, and on my
yes: "yes simpler clips and show me in the viewer of the full animations").** Rules fitting every move to each tree
at play time had grown past what is needed. Now each move is made **once**, on a plain standard tree (a trunk two blocks
square, a limb three quarters of a block wide leaving its top at 30 degrees: the surveyed limbs slope 22 to 37 degrees,
mostly 3 or 4 quarters wide), and kept as a clip: each tick his body's place and turn in the shape's own frame, his
bones, and each paw (holding or not, its wrist, its turn). The game will lay the clips end to end along a tree's way.
`python tools/badger_clips.py [out.html]` (about 5 minutes; `--refit` fits every key again) makes them all, lays the whole climb on one standard tree, checks every tick
where it is laid (a paw sliding across a join too) and builds the page "The Badger's Climbing Clips" (the artifact of
that name): the whole climb and each clip alone, play, quarter speed, the joins named under the timeline. The fitted
key poses are kept in `tools/badger_clips_keys.json` (refitted only when what a key asks for changes); the gait
climbs are kept in `build/badger_clips/`.

The clips (ticks at 20 a second):
- `stand_to_rear` (50): standing at the foot, nose to the bark, he rears back on his hind legs (front paws off the
  ground), hops in to the trunk landing with his front paws low on the bark, steps each hind foot in, and slides each
  front paw up the bark into the rear. (Standing, his hind feet are a block behind the rear's and his front paws
  11 px short of the bark: a blend from standing failed, so he hops in, as a badger does.)
- `trunk_start` (48): reared, both hind feet hop up onto the bark and the hitch begins (the climb's own start).
- `trunk_up` (16, a loop): the hitch, 4.4 px a loop.
- `haul` (90): over the edge onto the limb, **a chain of fitted key poses** (the user's yes): a push and the front
  claws hooked over the edge (each paw lying across the corner), the hind feet brought up, the pull-up on the hooked
  claws, the front paws onto the top one at a time, the hind feet up under the edge, each front paw a step up the limb,
  both hind feet scrambling over the edge together, into the limb walk. Each key fitted till every check passes; one
  paw (or the hind pair) moves at a time while his body eases.
- `limb_up` (14, a loop): the careful limb walk, 2.55 px a loop; `limb_back`: the same played backward.
- `haul_down`: the haul played backward.
- `trunk_turn` (16): under the edge each paw re-gripped in turn, into the hitch down.
- `trunk_down` (16, a loop): tail first, hind feet one after the other, then the front paws.
- `hop_off` (23): low on the bark the front paws let go and push him off (step 1's hop off pose), he drops back
  turning level, his paws hanging loose, and lands on all four facing the trunk, each paw planted as he touches down.

**Checked:** step 1's checks every tick, plus a swinging paw in the wood and a holding paw sliding. A paw hanging loose
(off the wood, not swinging to a hold) is judged where its leg puts it: it has nothing to reach. The whole climb on the
standard tree (the limb 6.02 blocks up: 15 hitches up, the haul, 8 limb steps, a second's pause at the comb, back, the
haul down, the turn, 15 hitches down, the hop off): 1040 ticks, 52 seconds; 18 with a fault (15 of them the ankle below). Every clip alone is clean but
the rear (3 ticks of 50) and the hitch down (the ankle). The faults left: the right hind ankle on the way down, 41/50/-24 once a hitch (50.11 against a line of
50, a tenth of a degree; two tries changed nothing, so it shows red, not hidden by moving the line); and three single ticks of the rear: a hind foot 0.11 px off its swing path (the line
0.05), a front paw 0.06 px, and a front paw's toes in his chest for one tick as it slides up the bark (64, 18, then 8
points inside him over two tries; left showing).

**How the fixes went (each found by the checks, not guessed):** the haul's last moves failed while his body moved
before his paws (a hind foot out of reach by 4 px): one paw a move, the hind pair over the edge together, fixed it.
The rear failed twice as a blend from standing, so it became the hop in. The landing failed twice reaching for the
ground while his body was still above it; the new idea: his paws hang loose as he falls and plant as he touches down.
A front paw lifting off the bark while he is reared against it goes into his chest; a paw slid up the bark with its
claws close to it does not.

**Laid on real trees, grips first and body after (2026-12-11; the user: "grips first").** `python tools/badger_lay.py
[--trees=7,0,...] [--jobs=8] [out.html]` lays the whole climb on surveyed trees and builds the page "The Badger Climbs
Real Trees" (the artifact of that name; the clips page's viewer, the real tree drawn). About 16 minutes for all eight
trees with `--jobs=8` (2 to 16 a tree). For each tree the whole climb is laid on a standard tree sized to it
(`badger_clips.whole`), then laid on the real tree in this order:
1. **The bend, now only the guide.** A line through the standard tree's way and one through the real tree's; a point
   keeps its place along, across and out from its line (the lengths matched at the face's foot, the edge and the
   walk's end). His body's bent frame is only where his paws are looked for from.
2. **The grips.** Each hold of each paw (the ticks it holds still in the clip) gets one grip on the real wood. The
   spots tried: round where the clip's stride puts the paw against his body (the spot itself, 8 at 1.5 px, 8 at 3 px;
   8 at 4.5 and 6 only where none of those holds). Each is dropped onto the wood along the clip's wood's way out, and
   the paw seated flat on the quarter's face it lands on (if within 50 degrees, my pick) or laid along the clip's wood
   across an edge, lifted till no pad is in the wood. Each is scored by how far his leg is past the checks' lines, how
   far it moved and how far it was lifted.
3. **His body after.** Every tick his body is the bent frame carried by the rigid turn and shift that best fits his
   four paws (Horn's method, least squares):
   - a holding paw pulls toward its grip;
   - a swinging paw pulls toward its place eased from its last grip to its next against his body, so his body never
     jumps as a paw lifts or lands (a quarter as hard mid-swing);
   - each sole turns him a little square to its wood;
   - a leg stretched past 0.95 of its length pulls harder, up to five times over, till his body comes to it.
4. **Rounds.** Grips and body three rounds over, each round's grips looked for from the last body. Then the last
   grips are judged on his body at **every** tick of each hold, not three (a forearm is only 2.2 px long, so a paw a
   pixel and a half aside turned the wrist 30 degrees mid-hold: the hitch down's left wrist, 22 sampled faults on tree
   8). His body is fitted once more, and any hold his last body leaves uncomfortable is looked for again.
5. **The swings and the tail.** A paw between two holds swings as the clip swings it, the difference between its two
   grips eased in. It goes out round his side only as far as the wood beside him leaves room (all of the clip's swing,
   half, or none: an inside corner beside his way), and is lifted along its wood where it must be. His tail is lifted
   toward his back where it would be in the real wood (5-degree steps, at most 4 degrees a tick).

His ways now include the **face-only trees** (`real_way`): up the bark all the way to beside the comb (raid B's tree),
laid as a standard trunk with no limb, sized so his stop lands at the way's end.

**Checked:** the clips' checks every tick (slides and a swinging paw in the wood included). Ticks with a fault:

| Tree | Shape | With a fault | Before (the bend) |
|---|---|---|---|
| 8 | 11.5 blocks of face, 9.3 of limb | 154 of 2888 (5%) | 1136 |
| 1 | 8.5 of face, 11.2 of limb | 326 of 2900 (11%) | 1391 |
| 7 | 3.6 up the bark | 34 of 444 (8%) | not laid |
| 5 | 14.8 up the bark, round 1 corner | 263 of 1788 (15%) | not laid |
| 4 | 7.9 up the bark, round 1 corner | 227 of 988 (23%) | not laid |
| 12 | 16.7 up the bark, round 2 corners | 540 of 2012 (27%) | not laid |
| 2 | 11.8 up the bark, round 1 corner | 402 of 1436 (28%) | not laid |
| 6 | 18.9 up the bark, round 8 corners | 1014 of 2236 (45%) | not laid |

The standard tree has 18 of 1040.

**The faults left (each shows red on the page, no line moved):**
- **The haul over a real edge** (trees 8 and 1: 24 and 54 of its 90 ticks up, 35 and 59 down). The real tops past
  the edge run 0 to 45 degrees; the haul was made for 30. His hind upper legs press 0.1 to 1.2 px into the edge, and
  on tree 1 his head goes up into the limb's underside (up to 3.6 px).
- **Tree 1's limb.** It has two short steep stretches of whole-block steps where the walk's paws cannot reach the
  next tread (reach, a paw with no wood under it); his hips and the root of his tail touch the step behind him. These
  are most of its 96 faulty ticks each way.
- **The face-only trees climb the side of a sloping limb.** Above the trunk their ways go up the side of a sloping
  limb: a staircase of whole blocks at about 45 degrees, clinging. The hitch was made for a flat face, so his straight
  body rests on the steps' corners: his waist and upper legs 0.1 to 0.5 px past the allowance. This is most of those
  trees' faults; it is worst on tree 6 (8 corners). On the plain trunks below, the hitch is nearly clean (trees 8 and
  1: 6 and 5 of 576 and 400 ticks up).
- **The pause at the comb.** On tree 8 his head dips 1.1 px into a step; on tree 2 a front wrist is past its line.
  The raid's own clips will replace the pause.
- **Smaller:** a hind ankle once a hitch down (as on the standard tree); tree 7's rear at its foot (its neck and
  jaw near the bark, 34 ticks); the hop off's hind leg 0.1 px into the bark.

**Tried and taken out:** lifting his body along his back just till it was out of the wood, eased over the ticks. It
left his paws out of reach (tree 1 from 80 to 101 sampled faulty ticks, tree 8 from 38 to 49), because a head going
into wood ahead is not cleared by lifting. A second try at keeping his body off the wood would need a different
starting idea (the wood's own push in the body's fit, or a different clip for those shapes), so it stops here.

**Not laid yet:**
- Trees 3, 9 and 13 to 16 start with a root ledge at the foot. They need a haul over a low ledge before the trunk;
  `real_way` refuses them.
- Tree 10's way search runs past 25 minutes; tree 11 has no way.

**Next, for the user to pick:**
- The haul made at a few top slopes (0, 15, 30 and 45 degrees), the nearest one laid.
- A cling for sloping limbs: the hitch with his body bowed to a staircase. Or his ways kept off them: a way up a
  sloping limb's side is taken only by the walk on its top.
- The root-ledge start.

**First, his body (the user, 2026-12-11: stiff, jolting as his paws land, his middle cracking at the haul):** planned in
`docs/plans/soft-spine.md` (BUGS 652, 653): soft joints so his spine bends without cracking, his body's path solved for
the whole climb, his front and back halves fitted to their own paws, the climb's own spine motion.

## What a player sees (my picks inside the user's picture)

**A, from the limb (the user's picture; 56% of acacia combs):**
1. A hungry badger within smell of a comb with honey stops at the tree's foot, rears up against the trunk and sniffs up
   at it (the reason the clips play; no dice).
2. **Up the trunk:** claws hooked in the bark, belly to it, the front paws reaching up in turn and the hind feet pushing
   together (a hitching climb, my pick), about 7 blocks.
3. **Onto the limb:** at the fork he hauls himself over onto the limb's top.
4. **Up the limb:** a careful steep walk, 30 to 45 degrees, belly low, claws gripping, tail down for balance, about 5 blocks.
5. **The swipe:** he stops on the step beside the comb (it hangs at his shoulder, its top level with his feet or a little
   below), hangs off the limb's side by his hind claws, chest over its edge (the user's call, 2026-12-11), and hooks the comb with one front paw (Neon's `hive_raid_swipe` as the starting
   idea, its hit at tick 9), tearing a chunk off. The comb's block turns `raided` (the stage exists).
6. **Chunk to mouth:** braced on the limb by his hind claws, he brings the chunk up in the claws that tore it (step
   1's pick; it was both front paws) and chews it
   (Neon's `eat_honey` as the starting idea), the chunk smaller at each bite.
7. **Licks his paws:** one, then the other, the honey on them less with each lick (a layer, below).
8. **The bees:** the hive erupts at the swipe (the bees' stage 4); the swarm round him; he flinches and shakes his head
   but eats on (real honey badgers take many stings; fun first: they never kill him, my pick).
9. **Down:** he backs down the limb the way he came (turning round on a steep limb would look wrong), down the trunk
   tail first (my pick; unsure what real ones do most), a hop off the last block or so, then `shake_off` at the foot and
   away with the bees after him a little way.

**B, from the bark (for combs against a trunk or fork, and every fig; another 37%, 93% with A):** up the trunk as in A,
then up the bark beside the comb; hanging on by his hind claws and one front paw he rakes the comb with the other (claws curled into it) and
takes the chunk in his jaws; he climbs down with it in his mouth and eats it at the tree's foot, lying with it between
his paws, then licks his paws there.

**Not raided:** the 8% with leaves in every way: his way finder finds none, so he never sets out (fewer rules: no "give
up" behaviour).

## The Minecraft side

- **Every tree differs, so the climb is pieces, the raid is a duet.** His way is found on the real tree in the world
  (the survey's search) and short loops are strung along it, each placed tick by tick as the spider's burrow clips are
  (the framework's `Clips.place`): `trunk_start` (ground to bark), `trunk_up`, `trunk_corner` (where a leaning trunk
  steps out a block), `trunk_to_limb`, `limb_up`, then for the way back `limb_down_back`, `limb_to_trunk`,
  `trunk_down` (tail first), `trunk_hop_off`. The raid is baked offline as one duet of the badger and the chunk:
  `raid_limb` (hang, hook, tear, to mouth, chew, lick) at two or three heights (his feet 0, 0.25, 0.5 over the comb's
  top: the measure's spread), `raid_bark` (cling, rip, chunk in the jaws) with `eat_chunk_ground`.
- **Bark and box:** trunks are whole blocks, limbs quarter-block cubes; his box stays outside the wood, his body drawn
  flat to the bark.
- **Leaves:** solid to him; his way needs half a block clear (his model is 0.63 blocks tall: a fit to check in step 2).
- **The honey on his paws:** a layer drawn over the paws and muzzle, as the warthog's mud coat (`MudCoatLayer`), so
  Neon's model is untouched.
- **The chunk:** a small comb piece (about 0.3 blocks), its own little model, held at his paws and jaws.
- **The comb:** `raided` at the hit, and one cut in the hive book (robbed 6 times, the bees leave: the bees' stage 6).
- **Cost:** the way found once when he sets out (15 ms a tree measured, so spread over ticks or cached), never every tick.

## Keeping the paws right (the user's worry, 2026-12-10: "the paws can easily go weird janky and unnatural")

What jank is, each one a number with a line it must not cross, checked on every frame of every clip on every surveyed
tree before the user sees anything:

| Jank | The check (my picks for the lines) | Has it today? |
|---|---|---|
| A gripping paw slides on the bark | moves under 0.15 px a tick while it holds (the game's own line for a sliding foot, `recording.SLIDE_PX`) | on flat ground only: bark is new |
| A paw floats off the bark or sinks into it | its claw tips within 0.5 px of the bark's surface while holding, never deeper than the claws | the ground, steps, banks and a bird's perch only: the trunk and a sloped limb are new grounds |
| A paw asked to reach too far | no gripping paw out of its leg's reach | yes, for the ground |
| Elbows, wrists or knees bending the wrong way | every leg joint inside its own range (a new list in his body plan: the model's rest and a real badger's limbs) | no: new |
| Too few paws holding | on the bark at least 3 paws hold at any moment, 2 only while the hind pair pushes together | no: new |
| A paw popping between pieces | each paw where the next piece starts it, on every tree (the blend between clips checked as the game plays it) | yes |
| Snaps and jumps | no part faster than the clip's own swing in one tick | yes |
| Paws through each other, the body, the comb or the chunk | parts in each other flagged over 1 px | yes between two animals (duets); his own parts against each other is new |
| The chunk not in his paws, the tongue missing the paw | both paws touching the chunk while held, the tongue on the paw it licks | yes (a duet's contact beats) |

How it is made, so the paws are right by building, not by luck:
1. **Real paws first.** Real honey badger climbing footage, read frame by frame in the browser pane (muted, by time):
   which paw moves when, how the claws hook, how far up each front paw reaches, how the hind feet push. That gives a
   paw script before any pose is made.
2. **Grips before bodies.** Each paw's grip spot is picked on the real bark of the surveyed trees first, then the body
   is posed so each paw lands there (the way the spider's burrow climb was fixed after the user found it jerky:
   footholds first, each leg in its own lane, straight from hold to hold).
3. **One rule, offline and in the game.** How the pieces are laid along a tree is written once offline, then copied
   into the game with a test that the two agree to a fraction of a pixel (as the python's rail, `SnakeRailTest`), so
   a clip checked clean offline is clean on the same tree in the game.
4. **Every awkward tree.** The checks run on the surveyed trees picked for trouble: a leaning trunk's step-out corner,
   the steepest limb, the thinnest, a fig's thick trunk.
5. **Eyes after numbers.** Only clips with no red go on the page: a paw close-up camera, quarter speed, the faults
   drawn red, and a video beside the real footage, stride matched (`clip_check.py --video --ref`). Claude looks at
   every picture first; the user's OK comes last, on the still key poses (step 1) before any motion.
6. **In the game,** when the user says films may run: the paws close up from three sides, the recording read for any
   gripping paw that slides (`replay_strips.py`).
7. **Two fails, then rethink** (CLAUDE.md): if the climb fails twice, a new starting idea instead of a third patch.

What no check can promise: that a move with no measured fault looks natural. The footage beside it and the user's eye
judge that.

## How the numbers meet in play (the balancer's check)

- At my picks of 1 block a second climbing and 0.8 walking the limb, about 20 s up, 15 s for the raid, 12 s down: about
  50 s, long enough to be seen, short enough to watch whole.
- One raid a hive at most every 3 days (my pick): 6 raids and the bees leave, so a hive one badger works lasts about 18
  days; players' cuts add to the same count.
- Wild hives lie about one per 100 blocks (the bees' stage 6 soak); how far a badger roams and how many there are is the
  badger's game page's job (step 5).

## Steps (each ends at a page for the user's OK, as the model workshop's stages)

0. **The trees measured.** Done.
1. **Key poses**, done 2026-12-11 (16, above; about 14 planned: the rear at the foot, the climb's two holds, over onto the limb, the limb walk, the lean and
   hook, the tear, chunk to mouth, chewing, each paw licked, backing down, tail first down the trunk, the hop off; B's
   cling and rip, the chunk in the jaws), offline on surveyed trees: the user's OK; the call made: he hangs off the
   limb's side for the swipe.
2. **The climbing loops offline**, strung along about 10 surveyed trees' real ways on the page and checked
   (`clip_check.py`): the user's OK. The hard part: no mammal in the mod climbs bark yet (the monitor's step climb
   took two hours). Two fails, then a new starting idea.
3. **The raid duets offline**, A and B, with the chunk and the honey layer: the user's OK.
4. **The whole raid on the page**, up, raid and down on several trees, both ways: the user's OK.
5. **The honey badger into the game**, his own life first (its own plan page from Neon's card), so the raid has a
   badger to play on. **Begun 2026-12-12 (`claude/honey-badger-game`, `docs/plans/honey-badger-game.md`): his life on the
   ground is built; next his soft back in the game, then the climb.**
   The climb in the game is planned in `docs/plans/honey-badger-climb-game.md` (2026-12-12), with what it found for the
   raid: 6 in 10 wild hives are in tree holes, so a third raid (his arm in the hole) is recommended, and he should smell
   hives from about 160 blocks.
6. **The raid in the game:** he finds a comb, finds the way, plays the pieces, the comb is raided, the bees come;
   tests `bees` and `land`; films wait for the user's go.

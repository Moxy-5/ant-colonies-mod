# The badger's body: no jolts, and a spine that bends without cracking (planned 2026-12-11)

The user, looking at "The Badger Climbs Real Trees" (2026-12-11): "when hes climbing up the branch his model is very stiff
so he kind of just jolts around when his feet make contact and its also just kind of stiff in general and the middle of
the badger cracks in 2 on the animation of him getting to the top but this is also just a general issue lets plan this
out before fixing". BUGS 652 (the crack) and 653 (the jolts and the stiff body). Nothing built yet; offline only, no films.

## What was found (measured offline, tree 8; scripts in the session's scratchpad, numbers here)

1. **The jolts.** The laying's step 3 ("his body after", `tools/badger_lay.py`, `Layer.fit_body`) fits his body afresh
   every tick to his four paws, with no memory of the tick before. On the limb walk (700 ticks) his body's turn changes
   from one tick to the next by 1.8 degrees more or less than the tick before on average, 6.4 at the 95th in 100, 20.7 at
   worst; the guide line it is fitted from changes by 0.34, 0.9 and 3.3. Near a paw's landing it is 1.44 degrees against
   0.59 elsewhere. Taking out any one part of the fit (the reach pull, the soles, the swinging paws' lighter pull) still
   leaves 1.3 to 2.3 degrees: the cause is the starting assumption itself, that his body can be found each tick on its
   own from where his paws are. Smoothing the fitted body over time (2 ticks either side) takes it to 0.27 degrees on
   average and 2.0 at worst, but more holds go out of his legs' reach (42 ticks of 700, was 28; worst 1.98 px): one stiff
   body can't both glide and meet four paws on a limb's stairs.
2. **Stiff in general.** His spine never moves while he climbs. On the limb walk his chest stays at -3 degrees and his
   waist and hips at 0 for all 700 ticks: no side bend, no roll, no arch over a step. Up the trunk only the chest nods
   (-12 to -4). Neon's own clips bend it barely more (walk and trot 1 degree, run 2 to 3; only `rest` with 16 degrees
   sideways and `hive_raid_swipe` with 21 bend it far).
3. **The crack.** His middle is three bones of boxes (chest, waist, hips), and at the two joints the boxes overlap by
   only 0.3 to 0.75 px. Bent at a joint, his outline gets a V notch from about 9 to 13 degrees on (a slight dip at the
   hips from 3 to 8): 0.6 to 0.9 px deep at 15 degrees, 1.1 to 2.0 px at 31, about a quarter of his body's depth. The
   haul bends his chest 31 degrees against his waist (tree 8, tick 732: his back broken in two in the picture). Neon's
   `rest` and `death_down` (16 degrees sideways) and the raid swipe (21) notch his sides too, about 0.8 and 1.2 px.

**One root under all three:** a spine of two box joints that crack past about 10 degrees kept every clip's spine nearly
still (stiff); the one clip that has to bend, the haul, cracks; and with a spine that never bends, his whole body is one
board fitted to four paws on uneven wood, which jolts.

## The plan (my picks; each step checked offline, its pictures looked at, a page for the user)

**Step 1, soft joints (the crack; shared, for every animal).** At a joint the body plan names soft (the badger: the chest
and the hips against the waist), the drawing bends the boxes instead of hinging them. The boxes crossing the joint are
cut into thin slices along the body near it, and each slice's corners are moved by a blend of the two bones' turns, by
how far they are from the joint: half and half at the joint, wholly their own bone's at the end of a blend length (my
pick 1.2 px, so the legs' joints on the chest and hips, 1.45 and 1.95 px off, stay firm on their bone). His back then
curves round the joint like a hose. Neon's model file is not touched, and at rest nothing changes (both turns are the
same). Built in the shared offline viewer (`tools/viewer_common.js`, so every page shows it) and in the checks' points
(`tools/badger_raid_poses.py`, so the checks judge what is drawn). Done when: the notch at 31 and 45 degrees, every way,
is under 0.1 px; faces hidden inside the body today stay hidden; a page with the haul's tick 732 before and after, and his
middle swept through its bends.
- If it looks wrong: keep every joint under about 9 degrees (a stiffer badger, what the user did not want), or Neon adds
  joint covers to the model (it changes the model: the user's call).

**Step 1, as built (2026-12-11, the user: "start step 1").** `tools/soft_joints.py` (the rule, `SoftBody`: the slices,
each corner's share, `place`), `tools/viewer_common.js` (`buildModel` with `look.soft` or `opts.soft`, `softPose` called
by `Viewer.pose`; a model without soft joints is drawn exactly as before), the badger's `SOFT` (chest and hips, 1.2 px)
in `tools/badger_raid_poses.py`, whose `Badger.points` gives the checks his middle as drawn (each slice's corners within
a joint's blend: 621 body points where there were 279; `inside_any`, the paw-in-himself check, still takes his boxes
whole). Every badger page that bends him passes `SOFT` (`badger_clips`, `badger_lay`, `badger_climb`,
`badger_raid_poses`); the clips themselves are unchanged. The page "The Badger's Soft Middle" (`tools/badger_soft.py`,
`references/badger_soft_joints.html`) plays the same move on a hinged and a soft badger: the haul, Neon's lying curled
up, raid swipe and shake-off, and his chest and hips swept 40 degrees each way.
- Found on the way: blending the two bones' places (the usual skinning) sags the bend's corners toward the joint (0.12 px
  at 31 degrees, 0.25 at 45, a crease on the bend's inside); so a corner is placed on the parent and turned about the
  joint's pivot by its share of the joint's own turn, which keeps its distance from the joint.
- Measured on the quads the page draws, at 31 degrees: the crack on the bend's outside goes from 1.6 to 2.1 px hinged to
  0.00 to 0.04 soft (chest and hips, nod and side bend; at 45 degrees 1.3 to 1.5 px hinged, 0.00 to 0.11 soft, the most
  at the hips' top). The haul's most bent tick: 1.6 px to 0.00.
  On the bend's inside a dip of 0.17 to 0.38 px is left, the same hinged and soft but for the chest's nod (0.02 hinged,
  0.18 soft): the model's own small steps where chest, waist and hips meet (the chest's top 0.17 px below the waist's),
  turned. So the plan's "under 0.1 px every way" holds for the crack, not for those steps. Blend lengths 0.8 and 1.6 px
  measured the same within 0.05 px; 1.2 kept (the legs' joints stay wholly on their bone).
- Looked at (pictures, `references/viewer_shots/badger_soft_joints/`): the haul from the side, hinged his back broken in
  two with a V, soft one curve; his hips nodding 40 degrees, hinged the rump's plates fanned open, soft one curve; his
  chest bent sideways from above, hinged a stepped corner, soft round; lying curled, both close, soft smoother. No legs
  loose and no paint stretched where the slices bend. Not tried: the game's drawing (step 5).
- The pages built again with his middle as drawn: the made climb the same (1,040 ticks, 18 with a fault); on the real
  trees the trees with limbs the same (tree 8 154, tree 1 326, tree 7 34), the trunk climbs more (tree 2 402 to 406,
  4 227 to 236, 5 263 to 287, 6 1,014 to 1,112, 12 540 to 577 ticks): every new one his chest or waist past the bark's
  0.3 px, where his bent middle now fills what was the crack's empty V. Steps 2 and 3 place his body; they judge it on
  these points.

**Step 2, his body's path solved for the whole climb (the jolts).** Each tick's fit is pulled toward the path of the
round before, smoothed (a spring to the ticks either side), a few rounds over, so his body glides as the guide does and
still meets his paws. Done when: on every laid tree the turn's change from tick to tick is no worse than the guide's own
(tree 8's limb walk: under 0.4 degrees on average, 1.5 at worst) and no more holds are past reach than today.

**Step 3, his front and back halves (the spine bending to the real wood).** His chest follows his front paws and his hips
his hind paws (each half fitted to its own two paws and soles, smoothly as in step 2), the waist between them. The
difference between the halves becomes bends at the two soft joints, up to about 25 degrees (my pick). On a stepped limb
his shoulders tilt with his front paws and his hips with his hind paws, his back bending over a step instead of the whole
body tilting as a board, and his legs keep their reach. Steps 2 and 3 are one change to `Layer.fit_body`, built together
and measured apart. Done when: fewer holds past reach and no more body in the wood than today, on every tree.

**Steps 2 and 3, the first tries (2026-12-11, the user: "go to the next step"; `tools/badger_lay.py`'s `fit_half`,
`smoothed`, `stretched`, `fit_body`, `join`).** Each half of his body (front: chest and front paws; hind: hips and hind
paws) fitted every tick to its own paws (the other half's pulling 0.2 as hard), then four rounds over pulled toward its
last path smoothed (its difference from the guide on a Gauss curve 2 ticks wide), a stretched leg pulling harder; his
waist laid from the chest's joint to the hips' joint, the chest and hips bent at their soft joints by what is left (at
most 25 degrees). Measured on tree 8 (turn jolt: the change of his turn from tick to tick, degrees, mean/95th in
100/worst; reach: ticks with a holding paw past its leg's reach, the worst px):

| | the guide | today | try 1 (smooth path) | try 2 (+ reach spread, full swing pull) |
|---|---|---|---|---|
| limb walk, turn jolt | 0.34/0.93/3.26 | 1.81/6.43/20.70 | 0.85/3.27/18.76 | 0.67/2.25/6.95 |
| limb walk, reach | | 28 ticks, 1.73 | 15, 0.30 | 16, 0.26 |
| down the trunk, turn jolt | 0.09/0.52/1.86 | 0.83/2.62/5.90 | 0.31/0.94/2.75 | 0.25/0.78/3.15 |
| whole climb, reach | | 105 ticks, 1.73 | 58, 0.31 | 63, 0.42 |

- Try 1: the stretched-leg rule raised a paw's pull on one tick alone, and his body snapped to it (taken out, the limb
  walk's jolt fell to 0.52 mean, 3.6 worst, but 52 ticks out of reach). Try 2 spread that pull over the ticks round it
  and kept a swinging paw's pull full (it halved in one tick on a 3-tick swing): better on every number, still twice the
  guide's jolt on the limb walk, worst where a front paw lifts.
- Why it stops there: the two halves are fitted apart and disagree about where his waist lies, by 3.9 degrees on
  average, 11 at the 95th in 100, 19 at worst, and up to 2.2 px in its length; the join turns that into his waist's
  jolts (at tick 1125, 7 degrees where the halves turn 3.6 and 0.5).
- Two tries on one starting idea, so stopped (the rule). **The starting idea assumed** his body can be found tick by
  tick from where his paws already are, with smoothing added after. A real badger works the other way round: his body
  flows on, and each paw is put down where that body can reach.
- **A new starting idea, for the user's yes:** his body first, his paws after. His body's path a smooth curve by its
  making (the guide moved by a correction that is a smooth curve through the whole climb, with a knot about every 6
  ticks, fitted to all the grips at once), his chest's and hips' bends smooth curves too, fitted to what the front and
  hind paws still ask and turned about their joints on his waist (so the halves can never disagree about his waist);
  then each grip picked within reach of that body (the grips' search as today, judged on it), the rounds as today. No
  tick is fitted on its own, so no jolt can come from one.
- Kept in the tool meanwhile (better on every number than before, not yet used for the pages): try 2's settings.

**Steps 2 and 3, body first (2026-12-11 and 12, the user: "Yes, body first"; `tools/badger_lay.py`'s `fit_body`,
`solve_waist`, `solve_bend`, `solve_curve`, `kept`, `join`).** His body's place against the guide is a curve through
the whole climb (a cubic B-spline, a knot every `KNOT` 8 ticks, my pick: 6 and 4 measured worse), his waist's turn
and shift one curve, his chest's and hips' bends at their soft joints two more, all fitted at once to every paw's pull
and sole (least squares, one banded system, the turns linearised round the last answer, four rounds); the halves can
never disagree, since they are bends on the one waist. The bends kept straight by `W_BEND` 0.05, stiffer past
`BEND_MAX` 25 degrees; the stretched-leg weights and the two halves' paths gone.

- **Try 1, the curves alone.** The jolts are gone. On every tree his worst tick now matches the guide's own (the
  guide's own corners and over-the-edge moves), the average 0.1 to 0.3 degrees above it (tree 8 all 0.39/1.24/8.58
  against the guide's 0.31/1.14/8.70; its limb walk 0.42/1.03/3.39 against 0.34/0.93/3.26, today 1.81/6.43/20.70;
  tree 12 had one tick turned 178 degrees, tree 6 one 61, now 5.5 and 15.8, the guide 5.4 and 14.8). All eight trees:
  faulty ticks 3,132 to 2,852, body in the wood 2,781 to 2,529, wrist 589 to 424, paws not touching 82 to 17; but
  reach misses 294 to 318, and body in the wood up on trees 2 (399 to 426) and 5 (256 to 304): neither fit ever
  looked at the wood.
- **Try 2, the wood and the reach in the same solve** (`kept`: each of his body's points deeper in the wood than
  `WOOD_AIM` 0.1 px pushed out its shortest way, each holding leg past `STRETCH` of its length pulled toward its paw,
  each push kept once found, as hard as `W_KEEP` 4 paws). Trees 8, 2 and 5 (today / try 1 / try 2):

| | tree 8 | tree 2 | tree 5 |
|---|---|---|---|
| faulty ticks | 154 / 97 / 94 | 406 / 442 / 252 | 287 / 329 / 259 |
| body in the wood | 123 / 77 / 59 | 399 / 426 / 234 | 256 / 304 / 194 |
| reach misses | 21 / 25 / 27 | 9 / 26 / 13 | 4 / 18 / 28 |
| worst reach miss, px | 0.56 / 0.26 / 0.64 | 1.01 / - / 0.83 | 0.11 / - / 0.95 |

  The jolts as try 1 (tree 8's limb walk 0.42/0.99/3.36).
- Two tries on one starting idea and the reach line missed both times, so stopped (the rule). **The idea assumed** the
  grips can stay where they were picked while his body moves: moving him smooth and out of the bark never takes a paw
  out of his leg's reach. It does: lifted off a bulge of bark, his shoulder leaves a grip picked in the hollow beside it
  (tree 5: 4 misses to 28). A real badger does the other thing: his paw goes down where his leg reaches from where his
  body is, on the bulge if that is where it reaches.
- **A new starting idea, for the user's yes: the grips last.** His body as try 2 makes it (smooth, out of the wood);
  then each hold's grip looked for again around where that body's leg reaches, a grip past reach never taken (a wider
  ring if nothing near holds), and his body not moved again after, so nothing can undo it. `mend_grips` already looks
  again, but around the clip's stride spot and only to beat the old grip's score.
- Kept in the tool meanwhile: try 2. The pages still show today's fit.

**Grips last, as built (2026-12-12, the user: "Yes, grips last"; `tools/badger_lay.py`'s `last_grips`, `last_grip`,
`in_reach`, `free`; replaces `mend_grips`).** After the last body fit, each hold whose grip his leg cannot reach at
some tick of the hold (past `SOLVER_REACH` 0.985 of its length, the leg solver's limit, or folded shorter than its
shortest), or whose paw lies inside himself (the checks' own "in himself" test, every point of the paw), or that is
past the checks' lines somewhere, is looked for again: every half px round its grip and round the clip's stride spot
out to 4 px (`FINE`), then the wide ring; a grip out of reach or inside him is never taken, the rest scored as `grip`
scores them. His body is not moved after. Found on the way: on tree 5, 13 of its 15 holds past reach had wood in
reach for the whole hold within 2.5 px of its grip; the old search tried a coarse ring and swapped only for a better
score. Trying it: with reach alone his paws went into his chest (tree 2: 16 to 43 ticks); with the inside test too,
first on a quarter of the paw's points (it missed them), then on all.

All eight trees, today (step 1 only) / try 1 of body first / as built:

| | faulty ticks | reach | body in the wood | in himself | wrist | touching | slides |
|---|---|---|---|---|---|---|---|
| tree 8 | 154 / 97 / 117 | 21 / 25 / 12 | 123 / 77 / 68 | 26 / 9 / 2 | 11 / 10 / 53 | 2 / 0 / 0 | 2 / 4 / 4 |
| tree 1 | 326 / 298 / 151 | 104 / 70 / 46 | 264 / 239 / 118 | 40 / 23 / 6 | 75 / 46 / 44 | 48 / 8 / 5 | 32 / 18 / 26 |
| tree 2 | 406 / 442 / 221 | 9 / 26 / 6 | 399 / 426 / 203 | 16 / 19 / 8 | 80 / 33 / 40 | 0 / 0 / 0 | 3 / 14 / 3 |
| tree 4 | 236 / 230 / 190 | 15 / 14 / 10 | 221 / 207 / 112 | 21 / 17 / 8 | 56 / 43 / 55 | 0 / 1 / 0 | 6 / 5 / 4 |
| tree 5 | 287 / 329 / 260 | 4 / 18 / 16 | 256 / 304 / 196 | 8 / 19 / 19 | 36 / 51 / 67 | 0 / 0 / 0 | 0 / 16 / 5 |
| tree 6 | 1,112 / 994 / 863 | 84 / 125 / 57 | 988 / 885 / 701 | 47 / 97 / 56 | 211 / 206 / 206 | 13 / 5 / 0 | 27 / 68 / 27 |
| tree 7 | 34 / 6 / 2 | 1 / 4 / 0 | 19 / 0 / 0 | 6 / 1 / 1 | 20 / 1 / 1 | 0 / 0 / 0 | 2 / 0 / 0 |
| tree 12 | 577 / 456 / 368 | 56 / 36 / 11 | 511 / 391 / 282 | 31 / 35 / 8 | 100 / 34 / 122 | 19 / 3 / 2 | 32 / 15 / 7 |
| all | 3,132 / 2,852 / 2,172 | 294 / 318 / 158 | 2,781 / 2,529 / 1,680 | 195 / 220 / 108 | 589 / 424 / 588 | 82 / 17 / 7 | 104 / 140 / 76 |

The jolts (turn change a tick, degrees, mean/95th in 100/worst; the guide's own in brackets): tree 8 0.38/1.15/8.61
(0.31/1.14/8.70), tree 1 0.54/2.90/8.01 (0.45/2.81/7.87), tree 2 0.35/1.56/6.01 (0.27/1.74/6.01), tree 4
0.34/1.28/6.00 (0.24/1.45/6.01), tree 5 0.30/1.06/6.49 (0.21/1.02/6.93), tree 6 0.46/1.34/15.25 (0.32/1.16/14.83),
tree 7 0.33/2.04/5.11 (0.28/2.10/5.11), tree 12 0.36/1.27/5.43 (0.24/1.13/5.44); today's worst ticks were 20.7, 64.3,
18.4, 45.9, 16.0, 61.2, 11.7 and 177.8.

- **Against the done lines:** the jolts meet step 2's (every tree's worst tick the guide's own, the average 0.05 to
  0.14 degrees above it). Step 3's: body in the wood fewer on every tree; holds past reach fewer on every tree but tree
  5 (4 to 16, at most 0.95 px): there his body kept off the bark, his paws in reach and out of his chest cannot all be
  had with the clip's stride (today kept its 4 by leaving his body in the bark on 256 ticks). Wrist faults the same in
  all, more on trees 8, 5 and 12 (a grip in reach taken over one with a straighter wrist). Two tries on grips last;
  not tuned further.
- Pictures looked at (today beside new): tree 2 and 5 up and down the trunk, trees 8 and 1 on the limb; his chest
  bends over a step on the limb with his hips level, nothing broken or folded wrong. "The Badger Climbs Real Trees"
  republished (version 1797074071-3e9c).
- If more is wanted on tree 5: a stride that shortens where the bark will not let his legs reach (the clips' timing,
  which this plan does not change: the user's call).

**Step 4, the climb's own spine motion (the life).** The clips get the moves a climbing badger's back makes, real ideas
used for the look: each stride bends his spine to the side, shoulders and hips swinging opposite ways (my pick 6 degrees
at the chest and 5 at the hips on the limb walk); his shoulders roll toward the front paw that reaches (4 degrees); his
back arches a little as he pulls up each hitch on the trunk; his head stays steady while his body bobs (his neck takes
the bob); his tail follows his hips a few ticks late. Made in `tools/badger_clips.py` on the standard tree and checked
there, then laid again. Done when: the clips' own checks pass as today; a page beside the old clips.

**Step 4, as built (2026-12-12, `claude/badger-spine-motion-ce111b`, the user: "lets start step 4"; `tools/badger_life.py`,
called by `badger_clips.py`'s `make_clips`).** One rule reads his own paws and gives every clip its moves, so nothing is
keyed by hand: his chest turns with the front paw that steps and his hips with the hind foot that steps, a moment
apart (so shoulders and hips swing opposite ways through a stride); his chest rolls over the front paw that reaches; up
a trunk his back rounds off the bark as his hind feet come up under him and straightens in the push; his neck aims his
head back to where the clip had it (85 in 100 of it); his tail takes his hips' turn 2, 4 and 6 ticks late, each piece
wider. Each leg is then solved again to the same paw, so his holds and the clips' timing are untouched. Where two clips
meet their moves are brought to the same value over 8 ticks; a backward clip plays them backward.

- **The picks (`LIFE`), from the pictures:** on the limb chest 8.5 degrees, hips 7; on the trunk 8 and 7; the roll 4; the
  trunk's rounding a target, not an addition (chest to +4, hips to -6): the old gather pose *hollowed* his back (chest
  -12, hips +4) though its note says arched. Each move is smoothed over 1.6 ticks.
- **His neck is a soft joint too** (`SOFT`, 1.2 px against his chest): swinging his shoulders under a steady head bends it
  up to 17 degrees, where its plates fanned. The 16 key poses still have no fault.
- **Nothing pushed past a check:** where a move would fail a check the clip passes, it is eased off round that tick
  (`eased`). Kept, on average: the loops 100 in 100 but trunk_down 95, trunk_turn and hop_off 100, trunk_start 75, the
  haul and the rear 59 (nearly still in mid-haul, where his legs are at full stretch and his chest is bent 31 already).
- **On the standard tree:** the whole climb 18 ticks with a fault to 1 of 1,040 (the 15 known ankle ones of the way down
  gone: his hips now turn with the foot).
- **Laid on the eight trees, before / as built:**

| | faulty ticks | reach | body in the wood | in himself | wrist | ankle | slides |
|---|---|---|---|---|---|---|---|
| tree 8 | 117 / 96 | 12 / 8 | 68 / 63 | 2 / 1 | 53 / 31 | 2 / 0 | 4 / 4 |
| tree 1 | 151 / 136 | 46 / 28 | 118 / 101 | 6 / 6 | 44 / 51 | 15 / 22 | 26 / 14 |
| tree 2 | 221 / 192 | 6 / 1 | 203 / 173 | 8 / 3 | 40 / 39 | 11 / 10 | 3 / 1 |
| tree 4 | 190 / 136 | 10 / 0 | 112 / 84 | 8 / 5 | 55 / 60 | 36 / 3 | 4 / 0 |
| tree 5 | 260 / 211 | 16 / 8 | 196 / 169 | 19 / 15 | 67 / 53 | 29 / 20 | 5 / 6 |
| tree 6 | 863 / 783 | 57 / 57 | 701 / 525 | 56 / 40 | 206 / 274 | 91 / 100 | 27 / 30 |
| tree 7 | 2 / 2 | 0 / 0 | 0 / 0 | 1 / 2 | 1 / 0 | 0 / 0 | 0 / 0 |
| tree 12 | 368 / 266 | 11 / 8 | 282 / 183 | 8 / 11 | 122 / 81 | 45 / 22 | 7 / 4 |
| all | 2,172 / 1,822 | 158 / 110 | 1,680 / 1,298 | 108 / 83 | 588 / 589 | 229 / 177 | 76 / 59 |

- **Found by laying:** the first laying had the roll at 6 degrees and a bob of his body (a third of a pixel, the plan's
  "bobs") on the limb: tree 1 got worse (151 to 186, its reach misses 46 to 65). Both lift the shoulder of the front leg
  he stands on just as the other paw reaches, and that leg is already 0.92 of its length: with both it came to 0.99,
  without the bob and with the plan's 4 degrees 0.93. So there is no bob; nobody could see it.
- **The clip's bend and the fit's together** (`BEND_MAX` 25 on top of the clip's): over the eight trees at most 44 degrees
  at the chest (tree 1's haul, 39 before) and 31 at the hips (27 before), past 31 at the chest only in the two hauls; one
  curve in the pictures at both. The whole body's jolts as before (tree 8 0.37/1.14/6.53, was 0.38/1.15/8.61; every
  tree within 0.03 on average, its worst tick no higher).
- Pages: "The Badger's Back Comes Alive" (`python tools/badger_clips.py --beside`, his back still beside the life, the
  two views turning together), "The Badger Climbs Real Trees" and "The Badger's Climbing Clips" republished. Playing,
  they now move him smoothly between the ticks, as the game does; on a phone the view comes first.
- The user, on the two pages (2026-12-12): "Yes, looks good".
- Not tried: the game (step 5). Left as they were: the faults the wood makes (tree 6's eight corners, the two hauls).

**Step 5, the game's drawing (when the badger comes into the game, or sooner for another animal).** `client/BoneMesh`
draws soft joints from the body plan's list: the slices made once with the ready faces, a corner near a joint drawn with
both bones' matrices. Measured: a crowd's frame cost, unchanged within noise. Other animals: each box spine's notch
measured (the lion, buffalo, warthog, impala, otter and the rest), switched on only where it cracks in play, the user
looking at each.

**Step 5, as built (2026-12-12, `claude/honey-badger-game`, the user: "Great job start on his soft back").** The framework's new
`client/SoftMesh`, used by `BoneMesh` for a bone at a soft joint (every other bone and animal is drawn as before). Which joints: the
body plan's new `"soft"` (the badger's chest, hips and neck, 1.2 px), read by the game (`BodyPlans.Plan.soft`) and by the
tools (`badger_raid_poses.SOFT` is now read from it, one place). Cut once, at seven planes across the body in each blend, so
neighbouring slices share corners and only about 100 matrices are worked out a frame; buried slices and those turned from the eye
are left out (judged by their bent corners). `-PplainBoxes` draws the old hinged way, to compare.
- **Held to the offline rule:** `python tools/soft_joints_game.py golden` writes where the rule puts every corner in 23
  poses (his five most bent clip moments; each joint 31 degrees each way); `SoftMeshTest` (the build) draws them with the game's
  own code: worst 0.00009 px off; at rest the same surface as before; every slice left out for facing away really does. After a
  change to the model, the plan's `soft` or the rule: run `golden` again.
- **Looked at without filming:** `python tools/soft_joints_game.py look` (after a build) shows the very faces the game's code made,
  hinged beside soft, and measures the crack on them: at 31 degrees chest 1.1 to 2.1 px to 0.00 to 0.01, hips 0.8 to 1.9 to 0.00
  to 0.04. His raid swipe, shake-off and curled sleep: one smooth back where the plates fanned.
- **His neck** never cracked deep (its boxes sit 1.8 px into his chest): soft, its plates no longer fan, but the inside of a
  sharp bend creases a little more (0.8 px at 31 degrees to the side, 0.3 hinged); his clips and his looking about bend it 20 at
  most. Kept soft, as in the climb the user approved.
- **The rule made whole:** a box reaching right through a joint's blend used to spring back to its own bone past it; now it goes
  wholly with the bone it has reached. No badger box reaches that far, so no page changed.
- **Cost, measured** (the build's test machine, every badger bone written to a real buffer): about 80 microseconds a badger a frame
  where the hinged drawing took 35, half a percent of a frame at 60 a second, and one badger is all there ever is round a
  player. For a herd (20 impala would cost about 1 ms more a frame) draw far ones, and ones hardly bent, the firm way first.
- **Left:** the other animals (each spine's notch measured, switched on where it cracks in play, the user looking at
  each; the otter's waist, chest and neck are turned in the model at rest, which the rule does not know yet:
  `body_plan.py check` says so). Not seen in the running game yet: no films till the user says.

**Neon's clips** (walk, trot and run bend his spine 1 to 3 degrees): once soft joints are in, Neon may bend them more; a
note for Neon in `docs/HANDOFF.md`, not Claude's to change.

**Not changing:** Neon's model; the grips (the laying's grips-first step stays); the clips' timing.

**Order:** step 1 first, because steps 3 and 4 bend the joints past the 10 degrees that crack today; then steps 2 and 3
together; then step 4; step 5 when the badger goes into the game.

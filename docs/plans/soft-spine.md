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

**Step 4, the climb's own spine motion (the life).** The clips get the moves a climbing badger's back makes, real ideas
used for the look: each stride bends his spine to the side, shoulders and hips swinging opposite ways (my pick 6 degrees
at the chest and 5 at the hips on the limb walk); his shoulders roll toward the front paw that reaches (4 degrees); his
back arches a little as he pulls up each hitch on the trunk; his head stays steady while his body bobs (his neck takes
the bob); his tail follows his hips a few ticks late. Made in `tools/badger_clips.py` on the standard tree and checked
there, then laid again. Done when: the clips' own checks pass as today; a page beside the old clips.

**Step 5, the game's drawing (when the badger comes into the game, or sooner for another animal).** `client/BoneMesh`
draws soft joints from the body plan's list: the slices made once with the ready faces, a corner near a joint drawn with
both bones' matrices. Measured: a crowd's frame cost, unchanged within noise. Other animals: each box spine's notch
measured (the lion, buffalo, warthog, impala, otter and the rest), switched on only where it cracks in play, the user
looking at each.

**Neon's clips** (walk, trot and run bend his spine 1 to 3 degrees): once soft joints are in, Neon may bend them more; a
note for Neon in `docs/HANDOFF.md`, not Claude's to change.

**Not changing:** Neon's model; the grips (the laying's grips-first step stays); the clips' timing.

**Order:** step 1 first, because steps 3 and 4 bend the joints past the 10 degrees that crack today; then steps 2 and 3
together; then step 4; step 5 when the badger goes into the game.
